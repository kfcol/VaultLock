package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import com.example.VaultLockApp
import com.example.data.ContextTriggerActionKind
import com.example.data.ContextTriggerEntity
import com.example.data.ContextTriggerExitBehavior
import com.example.data.ContextTriggerType
import com.example.data.VaultLockRepository
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.LockEvaluator
import com.example.domain.PermissionStatusHelper
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.formatDurationHuman
import com.example.ui.widget.VaultLockWidgetUpdater
import java.util.Calendar
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object ContextTriggerMonitor {

  @Volatile private var lastContextEvalMillis: Long = 0L

  fun formatGeofenceKey(lat: Double, lng: Double, radiusMeters: Int = 200): String =
    String.format(Locale.US, "%.5f,%.5f,%d", lat, lng, radiusMeters.coerceIn(50, 10_000))

  @Suppress("DEPRECATION")
  fun readConnectedWifiSsid(context: Context): String? {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val activeCaps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
    if (activeCaps == null || !activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
      return null
    }
    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    val info = runCatching { wm?.connectionInfo }.getOrNull()
    val raw = info?.ssid?.trim()?.removePrefix("\"")?.removeSuffix("\"")
    return raw?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
  }

  @SuppressLint("MissingPermission")
  private fun readLastLocation(context: Context): Pair<Double, Double>? {
    if (!PermissionStatusHelper.hasLocationPermission(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val loc: Location =
      runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
        ?: runCatching { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
        ?: return null
    return loc.latitude to loc.longitude
  }

  private fun isInsideGeofence(triggerKey: String, lat: Double, lng: Double): Boolean {
    val parts = triggerKey.split(",")
    if (parts.size < 2) return false
    val targetLat = parts[0].trim().toDoubleOrNull() ?: return false
    val targetLng = parts[1].trim().toDoubleOrNull() ?: return false
    val radiusMeters = parts.getOrNull(2)?.trim()?.toDoubleOrNull()?.coerceIn(50.0, 20_000.0) ?: 200.0
    val distance = haversineMeters(lat, lng, targetLat, targetLng)
    return distance <= radiusMeters
  }

  private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    return r * 2.0 * atan2(sqrt(a), sqrt(1 - a))
  }

  fun isChargingBedtimeNow(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val isCharging =
      status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL ||
        plugged != 0
    if (!isCharging) return false
    val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
    return hour >= 21 || hour < 7
  }

  fun handleNfcOrQrTriggerPayload(
    context: Context,
    rawPayload: String,
    isNfc: Boolean,
    onResult: (String) -> Unit = {},
  ) {
    val app = context.applicationContext as? VaultLockApp ?: return
    val clean = rawPayload.trim()
    if (clean.isEmpty()) return

    CoroutineScope(Dispatchers.IO).launch {
      val triggers = app.expansionStore.contextTriggers.value
      val targetType = if (isNfc) ContextTriggerType.NFC_TAG else ContextTriggerType.QR_CODE
      val matched =
        triggers.firstOrNull {
          it.enabled && it.triggerType == targetType && it.triggerKey.equals(clean, ignoreCase = true)
        }
      if (matched == null) {
        onResult("No matching ${if (isNfc) "NFC" else "QR"} trigger found.")
        return@launch
      }
      val msg = executeTriggerAction(app, matched, fromContextEntry = true)
      onResult(msg)
    }
  }

  suspend fun evaluatePeriodicTriggersIfDue(
    context: Context,
    force: Boolean = false,
  ) {
    val now = System.currentTimeMillis()
    if (!force && now - lastContextEvalMillis < 25_000L) return
    lastContextEvalMillis = now

    val app = context.applicationContext as? VaultLockApp ?: return
    val triggers = app.expansionStore.contextTriggers.value.filter { it.enabled }
    if (triggers.isEmpty()) return

    val wifiSsid = if (triggers.any { it.triggerType == ContextTriggerType.WIFI_SSID }) {
      readConnectedWifiSsid(app)
    } else null
    val loc = if (triggers.any { it.triggerType == ContextTriggerType.GEOFENCE }) {
      readLastLocation(app)
    } else null
    val isChargingBedtime = if (triggers.any { it.triggerType == ContextTriggerType.CHARGING_BEDTIME }) {
      isChargingBedtimeNow(app, now)
    } else false

    for (trigger in triggers) {
      if (trigger.triggerType == ContextTriggerType.NFC_TAG || trigger.triggerType == ContextTriggerType.QR_CODE) {
        continue
      }
      val activeNow =
        when (trigger.triggerType) {
          ContextTriggerType.WIFI_SSID ->
            !wifiSsid.isNullOrBlank() && wifiSsid.equals(trigger.triggerKey.trim(), ignoreCase = true)
          ContextTriggerType.GEOFENCE ->
            loc != null && isInsideGeofence(trigger.triggerKey, loc.first, loc.second)
          ContextTriggerType.CHARGING_BEDTIME -> isChargingBedtime
          else -> false
        }

      val wasActive = app.expansionStore.isContextTriggerConditionActive(trigger.id)
      if (activeNow && !wasActive) {
        app.expansionStore.setContextTriggerConditionActive(trigger.id, true)
        executeTriggerAction(app, trigger, fromContextEntry = true)
      } else if (!activeNow && wasActive) {
        app.expansionStore.setContextTriggerConditionActive(trigger.id, false)
        if (
          trigger.exitBehavior == ContextTriggerExitBehavior.UNLOCK_ON_EXIT &&
            trigger.actionKind != ContextTriggerActionKind.UNLOCK_SESSION
        ) {
          val activeTriggerId = app.expansionStore.activeTriggerLockId.value
          if (activeTriggerId == trigger.id) {
            tryUnlockUnprotectedSession(app, "Context exited (${trigger.label})")
          }
        }
      }
    }
  }

  private suspend fun executeTriggerAction(
    app: VaultLockApp,
    trigger: ContextTriggerEntity,
    fromContextEntry: Boolean,
  ): String {
    val repo = app.repository
    val now = System.currentTimeMillis()
    val prefs = repo.getPreferences()
    val session = repo.getLockSession()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    val currentState =
      LockEvaluator.evaluateActiveLock(
        lockSession = session,
        schedules = schedules,
        nowMillis = now,
        separateAllowlists = prefs.separateAllowlists,
        lockNowFilterMode = prefs.lockNowFilterMode,
        appLists = appLists,
        lockNowSelectedListId = prefs.lockNowAppListId,
        defaultAppListId = prefs.defaultAppListId,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )

    val shouldUnlock =
      when (trigger.actionKind) {
        ContextTriggerActionKind.UNLOCK_SESSION -> true
        ContextTriggerActionKind.TOGGLE_LOCK -> currentState.isAnyLockActive
        else -> false
      }

    if (shouldUnlock) {
      return tryUnlockUnprotectedSession(app, "Trigger: ${trigger.label}")
    }

    if (!PermissionStatusHelper.inspect(app).canEnforceLock) {
      return "Enable Accessibility Service to activate trigger \"${trigger.label}\"."
    }

    if (trigger.appListId != null) {
      repo.setLockNowAppListId(trigger.appListId)
    }

    val maxMinutes =
      if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
      else STANDARD_MAX_DURATION_MINUTES
    val duration = trigger.lockDurationMinutes.coerceIn(5, maxMinutes)
    repo.startLockNowSession(durationMinutes = duration, nowMillis = now, maxDurationMinutes = maxMinutes)
    app.expansionStore.setActiveTriggerLockId(trigger.id)

    val newSession = repo.getLockSession()
    val newState =
      LockEvaluator.evaluateActiveLock(
        lockSession = newSession,
        schedules = schedules,
        nowMillis = now,
        separateAllowlists = prefs.separateAllowlists,
        lockNowFilterMode = prefs.lockNowFilterMode,
        appLists = appLists,
        lockNowSelectedListId = trigger.appListId ?: prefs.lockNowAppListId,
        defaultAppListId = prefs.defaultAppListId,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
    repo.ensureLockLogSessionActive(
      activeState = newState,
      lockSession = newSession,
      sourceEvent = VaultLockRepository.LOG_SOURCE_USER_ACTION,
      startDetail = "Started by ${trigger.label}",
      nowMillis = now,
    )
    NotificationMuteController.syncOnStateChange(app, newState, prefs, now)
    LockSessionForegroundService.ensureRunning(app)
    VaultLockAccessibilityService.requestFloatingButtonSync()
    VaultLockWidgetUpdater.refreshAllNow(app)
    if (!newState.isBlocklistMode) {
      ScreenLockController.triggerImmediateLock(
        context = app,
        preferDeviceAdmin = prefs.preferDeviceAdminLock,
        disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
        cooldownMillis = prefs.cooldownMillis,
        respectCooldown = false,
      )
    }
    return "Trigger \"${trigger.label}\" locked for ${formatDurationHuman(duration)}."
  }

  private suspend fun tryUnlockUnprotectedSession(app: VaultLockApp, reason: String): String {
    val repo = app.repository
    val now = System.currentTimeMillis()
    val prefs = repo.getPreferences()
    val session = repo.getLockSession()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    val currentState =
      LockEvaluator.evaluateActiveLock(
        lockSession = session,
        schedules = schedules,
        nowMillis = now,
        separateAllowlists = prefs.separateAllowlists,
        lockNowFilterMode = prefs.lockNowFilterMode,
        appLists = appLists,
        lockNowSelectedListId = prefs.lockNowAppListId,
        defaultAppListId = prefs.defaultAppListId,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )

    if (!currentState.isAnyLockActive) {
      app.expansionStore.setActiveTriggerLockId(null)
      return "No active lock to unlock."
    }
    if (currentState.isStrictNoCancel) {
      return "Cannot auto-unlock: Strict No-Cancel session is active."
    }
    val requiredPwd =
      AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
        prefs = prefs,
        schedules = schedules,
        activeScheduleIds = setOfNotNull(currentState.activeSchedule?.id),
      )
    if (requiredPwd != com.example.domain.RequiredPasswordKind.NONE) {
      return "Cannot auto-unlock: Password or Accountability Lock protection is enabled."
    }

    val result = repo.deactivateCurrentlyActiveLocksAndSchedules(endReason = reason, nowMillis = now)
    result.deactivatedScheduleIds.forEach { ScreenLockController.cancelScheduleAlarm(app, it) }
    ScreenLockController.syncScheduleAlarms(
      context = app,
      schedules = result.remainingEnabledSchedules,
      lockAtScheduleStart = prefs.lockAtScheduleStart,
      allowExtendedLockDuration = prefs.allowExtendedLockDuration,
      vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
    )
    NotificationMuteController.syncOnStateChange(app, com.example.domain.ActiveLockState(), prefs, now)
    app.expansionStore.setActiveTriggerLockId(null)
    LockSessionForegroundService.stop(app)
    VaultLockAccessibilityService.requestFloatingButtonSync()
    VaultLockWidgetUpdater.refreshAllNow(app)
    return "Session unlocked ($reason)."
  }
}

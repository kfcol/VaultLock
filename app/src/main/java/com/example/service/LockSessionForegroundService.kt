package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.VaultLockApp
import com.example.data.VaultLockRepository
import com.example.domain.ActiveLockState
import com.example.domain.LockEvaluator
import com.example.domain.formatRemainingMillis
import com.example.domain.resolveIs24Hour
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.widget.VaultLockWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LockSessionForegroundService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var tickerJob: Job? = null
  private var lastStatTickMillis: Long = 0L
  private var lastPostedChannelId: String? = null
  private var lastHourlyChimeHourKey: Long = -1L

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      stopSelfCleanly()
      return START_NOT_STICKY
    }

    isRunning = true
    lastStatTickMillis = System.currentTimeMillis()
    lastHourlyChimeHourKey = lastStatTickMillis / 3_600_000L
    val initialNotification =
      buildNotification(
        state = ActiveLockState(isLockNowActive = true),
        nowMillis = lastStatTickMillis,
        is24Hour = resolveIs24Hour(this, com.example.data.TimeFormatPreference.SYSTEM),
      )
    lastPostedChannelId = CHANNEL_ID
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        NOTIFICATION_ID,
        initialNotification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIFICATION_ID, initialNotification)
    }

    startTickerLoop()
    VaultLockWidgetUpdater.refreshAllAsync(this)
    return START_STICKY
  }

  private fun startTickerLoop() {
    if (tickerJob?.isActive == true) return
    val app = application as VaultLockApp
    val repo = app.repository
    val notificationManager = getSystemService(NotificationManager::class.java)
    var pendingAccumulatedMillis = 0L
    var previousWasLockNow = false
    var previousWasBlocklistMode = false
    var previousActiveScheduleId: Long? = null

    tickerJob =
      serviceScope.launch {
        while (isActive) {
          val now = System.currentTimeMillis()
          app.expansionStore.checkClockTamper(now)
          val session = repo.getLockSession()
          val schedules = repo.getEnabledSchedules()
          val appLists = repo.getAppLists()
          val prefs = repo.getPreferences()

          val completedExpiredLockNow =
            if (session != null && session.endTimeMillis <= now) {
              repo.completeExpiredLockNowSessionIfNeeded(now)
            } else {
              false
            }
          val activeSession = if (completedExpiredLockNow) null else session

          val activeState =
            LockEvaluator.evaluateActiveLock(
              lockSession = activeSession,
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

          NotificationMuteController.syncOnStateChange(
            context = this@LockSessionForegroundService,
            activeState = activeState,
            prefs = prefs,
            nowMillis = now,
          )

          ContextTriggerMonitor.evaluatePeriodicTriggersIfDue(
            context = this@LockSessionForegroundService,
          )

          if (activeState.isAnyLockActive) {
            repo.ensureLockLogSessionActive(
              activeState = activeState,
              lockSession = activeSession,
              sourceEvent = VaultLockRepository.LOG_SOURCE_SCHEDULE_ALARM,
              nowMillis = now,
            )
            val currentHourKey = now / 3_600_000L
            if (currentHourKey > lastHourlyChimeHourKey) {
              lastHourlyChimeHourKey = currentHourKey
              ScreenLockController.playFocusChimeIfEnabled(
                this@LockSessionForegroundService,
                prefs.focusChimesEnabled,
              )
            }
          }

          val currentScheduleId = activeState.activeSchedule?.id
          if (currentScheduleId != null && currentScheduleId != previousActiveScheduleId) {
            ScreenLockController.resetFloatingButtonTempHidden()
            VaultLockAccessibilityService.requestFloatingButtonSync()
          }

          if (
            previousWasLockNow &&
              !activeState.isLockNowActive &&
              activeState.activeSchedule != null
          ) {
            if (
              previousWasBlocklistMode &&
                activeState.isScreenLockModeActive &&
                prefs.lockAtScheduleStart &&
                activeState.activeSchedule.lockAtStart
            ) {
              if (prefs.delayScheduleLockUntilAppCloses && ScreenLockController.isMainActivityForeground) {
                ScreenLockController.setDeferredScheduleLockPending(true)
              } else if (!activeState.isLockNowActive) {
                val locked =
                  ScreenLockController.triggerImmediateLock(
                    context = this@LockSessionForegroundService,
                    preferDeviceAdmin = prefs.preferDeviceAdminLock,
                    disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
                    cooldownMillis = prefs.cooldownMillis,
                    respectCooldown = false,
                  )
                if (locked) {
                  repo.recordLockLogTrigger(
                    activeState = activeState,
                    lockSession = activeSession,
                    triggerKind = VaultLockRepository.LOG_TRIGGER_SCHEDULE_START,
                    sourceEvent = VaultLockRepository.LOG_SOURCE_SCHEDULE_ALARM,
                    enforcementAction = "Screen Locked",
                    detail = "Schedule started after Lock Now ended",
                    nowMillis = now,
                  )
                }
              }
            }
            VaultLockAccessibilityService.requestFloatingButtonSync()
            VaultLockWidgetUpdater.refreshAllAsync(this@LockSessionForegroundService)
          } else if (completedExpiredLockNow) {
            ScreenLockController.playFocusChimeIfEnabled(
              this@LockSessionForegroundService,
              prefs.focusChimesEnabled,
            )
            VaultLockAccessibilityService.requestFloatingButtonSync()
            VaultLockWidgetUpdater.refreshAllAsync(this@LockSessionForegroundService)
          }

          previousWasLockNow = activeState.isLockNowActive
          previousWasBlocklistMode = activeState.isBlocklistMode
          previousActiveScheduleId = currentScheduleId

          ScreenLockController.syncKeyguardBiometricRestriction(
            context = this@LockSessionForegroundService,
            lockActive = activeState.isScreenLockModeActive,
            disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
          )

          if (!activeState.isAnyLockActive) {
            repo.syncClosedLogSessionsIfIdle(
              activeState = activeState,
              endReason =
                if (completedExpiredLockNow) "Timer Expired" else "Schedule Window Ended",
              nowMillis = now,
            )
            if (pendingAccumulatedMillis > 0L) {
              repo.recordActiveLockMillis(pendingAccumulatedMillis, now)
              pendingAccumulatedMillis = 0L
            }
            app.expansionStore.setActiveTriggerLockId(null)
            stopSelfCleanly()
            break
          }

          val elapsedSinceLastTick = (now - lastStatTickMillis).coerceIn(0L, 60_000L)
          lastStatTickMillis = now
          pendingAccumulatedMillis += elapsedSinceLastTick
          if (pendingAccumulatedMillis >= 15_000L) {
            repo.recordActiveLockMillis(pendingAccumulatedMillis, now)
            pendingAccumulatedMillis = 0L
          }

          if (lastPostedChannelId != null && lastPostedChannelId != CHANNEL_ID) {
            notificationManager?.cancel(NOTIFICATION_ID)
          }
          lastPostedChannelId = CHANNEL_ID
          val is24Hour = resolveIs24Hour(this@LockSessionForegroundService, prefs.timeFormatPreference)
          notificationManager?.notify(
            NOTIFICATION_ID,
            buildNotification(activeState, now, is24Hour, prefs.vacationPauseUntilMillis),
          )
          delay(if (activeState.isLockNowActive) 1000L else 15_000L)
        }
      }
  }

  private fun buildNotification(
    state: ActiveLockState,
    nowMillis: Long,
    is24Hour: Boolean,
    vacationPauseUntilMillis: Long = 0L,
  ): Notification {
    val drawerIntent =
      Intent(this, AllowedLauncherActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
    val drawerPendingIntent =
      PendingIntent.getActivity(
        this,
        101,
        drawerIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val deactivateIntent =
      Intent(this, AllowedLauncherActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        putExtra(AllowedLauncherActivity.EXTRA_PROMPT_DEACTIVATE, true)
      }
    val deactivatePendingIntent =
      PendingIntent.getActivity(
        this,
        102,
        deactivateIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val title: String
    val subtitle: String
    if (state.isLockNowActive) {
      val strictSuffix = if (state.isStrictNoCancel) " (Strict)" else ""
      val untilExitLabel =
        (application as VaultLockApp).expansionStore.activeUntilExitTriggerLabel.value
      title =
        if (!untilExitLabel.isNullOrBlank()) {
          "Allagí Active$strictSuffix • Until leaving $untilExitLabel"
        } else {
          val remaining = (state.lockNowEndTimeMillis - nowMillis).coerceAtLeast(0L)
          "Allagí Active$strictSuffix • ${formatRemainingMillis(remaining)} left"
        }
      subtitle =
        if (state.isBlocklistMode) {
          "Specific App Blocking • Tap for blocked list"
        } else {
          "Tap for Allowed Apps"
        }
    } else if (state.activeSchedule != null) {
      val sched = state.activeSchedule
      val label = sched.label.ifBlank { "Scheduled Lock" }
      val untilText =
        LockEvaluator.formatScheduleActiveUntilLabel(
          schedule = sched,
          nowMillis = nowMillis,
          is24Hour = is24Hour,
          vacationPauseUntilMillis = vacationPauseUntilMillis,
        )
      title = "$label Active • $untilText"
      subtitle =
        if (state.isBlocklistMode) {
          "Specific App Blocking • Tap for blocked list"
        } else {
          "Tap for Allowed Apps or use Deactivate"
        }
    } else {
      title = "Allagí Guard Running"
      subtitle = "Tap to open Allowed Apps Drawer"
    }

    val builder =
      NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_lock_lock)
        .setContentTitle(title)
        .setContentText(subtitle)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setContentIntent(drawerPendingIntent)
        .addAction(
          android.R.drawable.ic_menu_view,
          if (state.isBlocklistMode) "Blocked List" else "Allowed Apps",
          drawerPendingIntent,
        )

    if (!state.isStrictNoCancel) {
      builder.addAction(
        android.R.drawable.ic_lock_idle_lock,
        "Deactivate",
        deactivatePendingIntent,
      )
    }

    return builder.build()
  }

  private fun stopSelfCleanly() {
    isRunning = false
    lastPostedChannelId = null
    tickerJob?.cancel()
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = this,
      lockActive = false,
      disableFaceUnlock = false,
    )
    CoroutineScope(Dispatchers.IO).launch {
      val app = application as? VaultLockApp ?: return@launch
      val prefs = app.repository.getPreferences()
      NotificationMuteController.syncOnStateChange(app, ActiveLockState(), prefs, System.currentTimeMillis())
    }
    VaultLockAccessibilityService.requestFloatingButtonSync()
    VaultLockWidgetUpdater.refreshAllAsync(this)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      stopForeground(STOP_FOREGROUND_REMOVE)
    } else {
      @Suppress("DEPRECATION")
      stopForeground(true)
    }
    stopSelf()
  }

  override fun onDestroy() {
    isRunning = false
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    const val CHANNEL_ID = "vaultlock_active_session"
    const val CHANNEL_ID_MINIMAL = "vaultlock_active_session_minimal"
    const val NOTIFICATION_ID = 7001
    private const val ACTION_STOP = "com.example.action.STOP_LOCK_SERVICE"

    @Volatile
    var isRunning: Boolean = false
      private set

    fun ensureRunning(context: Context) {
      val intent = Intent(context, LockSessionForegroundService::class.java)
      runCatching { ContextCompat.startForegroundService(context, intent) }
    }

    fun stop(context: Context) {
      if (!isRunning) return
      val intent =
        Intent(context, LockSessionForegroundService::class.java).apply { action = ACTION_STOP }
      runCatching { context.startService(intent) }
    }
  }
}

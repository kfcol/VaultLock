package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.example.VaultLockApp
import com.example.data.AppListEntity
import com.example.data.BlocklistBlockAction
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import com.example.data.VaultLockPreferences
import com.example.domain.AlwaysAllowedPackages
import com.example.domain.LockEvaluator
import com.example.receiver.VaultLockDeviceAdminReceiver
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.drawer.BlockedAppActivity
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class VaultLockAccessibilityService : AccessibilityService() {

  private var serviceScope: CoroutineScope? = null
  private val mainHandler = Handler(Looper.getMainLooper())
  private val isLockPending = AtomicBoolean(false)

  @Volatile private var cachedSession: LockSessionEntity? = null
  @Volatile private var cachedSchedules: List<ScheduleEntity> = emptyList()
  @Volatile private var cachedAppLists: List<AppListEntity> = emptyList()
  @Volatile private var cachedAllowedByScope: Map<String, Set<String>> = emptyMap()
  @Volatile private var cachedPrefs: VaultLockPreferences = VaultLockPreferences()
  @Volatile private var cachedAlwaysAllowed: Set<String> = emptySet()
  @Volatile private var cachedSettingsPackages: Set<String> = DEFAULT_SETTINGS_PACKAGES
  @Volatile private var lastAlwaysAllowedRefreshMs: Long = 0L
  @Volatile private var lastLockTriggerElapsedMs: Long = 0L
  @Volatile private var lastBlockedPopupPackage: String? = null
  @Volatile private var lastBlockedPopupElapsedMs: Long = 0L
  @Volatile private var dismissingRecentsUntilElapsedMs: Long = 0L
  @Volatile private var lastFaceRestrictState: Boolean? = null

  private val unlockReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_SCREEN_OFF) {
          val activeState =
            LockEvaluator.evaluateActiveLock(
              lockSession = cachedSession,
              schedules = cachedSchedules,
              nowMillis = System.currentTimeMillis(),
              separateAllowlists = cachedPrefs.separateAllowlists,
              lockNowFilterMode = cachedPrefs.lockNowFilterMode,
              appLists = cachedAppLists,
              lockNowSelectedListId = cachedPrefs.lockNowAppListId,
              defaultAppListId = cachedPrefs.defaultAppListId,
              allowExtendedLockDuration = cachedPrefs.allowExtendedLockDuration,
            )
          if (activeState.isAnyLockActive && cachedPrefs.disableFaceUnlockWhileLocked) {
            mainHandler.postDelayed(
              {
                val stillActive =
                  LockEvaluator.evaluateActiveLock(
                    lockSession = cachedSession,
                    schedules = cachedSchedules,
                    nowMillis = System.currentTimeMillis(),
                    separateAllowlists = cachedPrefs.separateAllowlists,
                    lockNowFilterMode = cachedPrefs.lockNowFilterMode,
                    appLists = cachedAppLists,
                    lockNowSelectedListId = cachedPrefs.lockNowAppListId,
                    defaultAppListId = cachedPrefs.defaultAppListId,
                    allowExtendedLockDuration = cachedPrefs.allowExtendedLockDuration,
                  ).isAnyLockActive
                if (stillActive && cachedPrefs.disableFaceUnlockWhileLocked) {
                  ScreenLockController.enforceStrongAuthOnScreenOff(
                    this@VaultLockAccessibilityService
                  )
                }
              },
              80L,
            )
          }
          return
        }
        if (action == Intent.ACTION_USER_PRESENT || action == Intent.ACTION_SCREEN_ON) {
          enforceIfNeeded(
            triggerPackageHint = null,
            triggerClassHint = null,
            bypassCooldown = true,
          )
          // Re-check briefly after keyguard dismissal animation settles
          mainHandler.postDelayed(
            {
              enforceIfNeeded(
                triggerPackageHint = null,
                triggerClassHint = null,
                bypassCooldown = true,
              )
            },
            180L,
          )
        }
      }
    }

  private var receiverRegistered = false

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    isRunning = true

    cachedSettingsPackages = resolveSettingsPackages()
    refreshAlwaysAllowedIfNeeded(force = true)

    if (!receiverRegistered) {
      val filter =
        IntentFilter().apply {
          addAction(Intent.ACTION_USER_PRESENT)
          addAction(Intent.ACTION_SCREEN_ON)
          addAction(Intent.ACTION_SCREEN_OFF)
        }
      registerReceiver(unlockReceiver, filter)
      receiverRegistered = true
    }

    serviceScope?.cancel()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    serviceScope = scope

    val repo = (application as VaultLockApp).repository
    scope.launch {
      repo.observeLockSession().collectLatest {
        cachedSession = it
        syncFaceUnlockWithCurrentState()
      }
    }
    scope.launch {
      repo.observeSchedules().collectLatest { all ->
        cachedSchedules = all.filter { it.enabled }
        syncFaceUnlockWithCurrentState()
      }
    }
    scope.launch {
      repo.observeAppLists().collectLatest { lists ->
        cachedAppLists = lists
        syncFaceUnlockWithCurrentState()
      }
    }
    scope.launch {
      repo.observeAllAllowedApps().collectLatest { rows ->
        cachedAllowedByScope =
          rows.groupBy({ it.scope }, { it.packageName }).mapValues { (_, pkgs) -> pkgs.toSet() }
      }
    }
    scope.launch {
      repo.preferencesFlow.collectLatest { prefs ->
        cachedPrefs = prefs
        refreshAlwaysAllowedIfNeeded(force = true)
        syncFaceUnlockWithCurrentState()
      }
    }
  }

  private fun syncFaceUnlockWithCurrentState() {
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = cachedSession,
        schedules = cachedSchedules,
        nowMillis = System.currentTimeMillis(),
        separateAllowlists = cachedPrefs.separateAllowlists,
        lockNowFilterMode = cachedPrefs.lockNowFilterMode,
        appLists = cachedAppLists,
        lockNowSelectedListId = cachedPrefs.lockNowAppListId,
        defaultAppListId = cachedPrefs.defaultAppListId,
        allowExtendedLockDuration = cachedPrefs.allowExtendedLockDuration,
      ).isAnyLockActive
    val shouldDisableFace = active && cachedPrefs.disableFaceUnlockWhileLocked
    if (lastFaceRestrictState != shouldDisableFace) {
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = this,
        lockActive = active,
        disableFaceUnlock = cachedPrefs.disableFaceUnlockWhileLocked,
      )
      lastFaceRestrictState = shouldDisableFace
    }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    val type = event.eventType
    if (
      type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
        type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
    ) {
      return
    }

    enforceIfNeeded(
      triggerPackageHint = event.packageName?.toString(),
      triggerClassHint = event.className?.toString(),
      bypassCooldown = false,
    )
  }

  private fun enforceIfNeeded(
    triggerPackageHint: String?,
    triggerClassHint: String?,
    bypassCooldown: Boolean,
  ) {
    val nowMillis = System.currentTimeMillis()
    val sessionSnapshot = cachedSession
    val activeState =
      LockEvaluator.evaluateActiveLock(
        lockSession = sessionSnapshot,
        schedules = cachedSchedules,
        nowMillis = nowMillis,
        separateAllowlists = cachedPrefs.separateAllowlists,
        lockNowFilterMode = cachedPrefs.lockNowFilterMode,
        appLists = cachedAppLists,
        lockNowSelectedListId = cachedPrefs.lockNowAppListId,
        defaultAppListId = cachedPrefs.defaultAppListId,
        allowExtendedLockDuration = cachedPrefs.allowExtendedLockDuration,
      )

    if (!activeState.isAnyLockActive) {
      if (lastFaceRestrictState == true) {
        ScreenLockController.syncKeyguardBiometricRestriction(
          context = this,
          lockActive = false,
          disableFaceUnlock = cachedPrefs.disableFaceUnlockWhileLocked,
        )
        lastFaceRestrictState = false
      }
      if (sessionSnapshot != null && sessionSnapshot.endTimeMillis <= nowMillis) {
        serviceScope?.launch {
          (application as VaultLockApp).repository.completeExpiredLockNowSessionIfNeeded(nowMillis)
        }
      }
      return
    }

    val shouldDisableFace = cachedPrefs.disableFaceUnlockWhileLocked
    if (lastFaceRestrictState != shouldDisableFace) {
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = this,
        lockActive = true,
        disableFaceUnlock = shouldDisableFace,
      )
      lastFaceRestrictState = shouldDisableFace
    }

    // Ensure the persistent Allowed Apps Drawer notification is visible during any active lock
    if (!LockSessionForegroundService.isRunning) {
      LockSessionForegroundService.ensureRunning(this)
    }

    // Never fire a lock or burn cooldown while screen is already off or keyguard is still locked
    val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
    val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    if (powerManager?.isInteractive == false || keyguardManager?.isKeyguardLocked == true) {
      return
    }

    if (SystemClock.elapsedRealtime() < dismissingRecentsUntilElapsedMs) {
      return
    }

    val candidatePackage = resolveActiveAppPackage(triggerPackageHint) ?: return

    if (ScreenLockController.isDeferredScheduleLockPending()) {
      if (activeState.activeSchedule == null || activeState.isBlocklistMode) {
        ScreenLockController.setDeferredScheduleLockPending(false)
      } else if (!activeState.isLockNowActive) {
        refreshAlwaysAllowedIfNeeded(force = false)
        val isMainStillActive =
          ScreenLockController.isMainActivityForeground ||
            candidatePackage == this.packageName ||
            hasVisiblePackageWindow(this.packageName) ||
            cachedAlwaysAllowed.contains(candidatePackage) ||
            ScreenLockController.isInDrawerLaunchGrace()
        if (isMainStillActive) {
          return
        } else {
          ScreenLockController.tryConsumeAndTriggerDeferredScheduleLock(
            context = this,
            preferDeviceAdmin = cachedPrefs.preferDeviceAdminLock,
            disableFaceUnlock = cachedPrefs.disableFaceUnlockWhileLocked,
            cooldownMillis = cachedPrefs.cooldownMillis,
          )
          return
        }
      }
    }

    // Always allow the notification-triggered Quick Allowed Apps Drawer and Blocked App popup,
    // while keeping Allagí's MainActivity governed by the user's filter rules.
    if (
      candidatePackage == this.packageName &&
        (AllowedLauncherActivity.isDrawerVisible ||
          BlockedAppActivity.isVisible ||
          triggerClassHint == AllowedLauncherActivity::class.java.name ||
          triggerClassHint == BlockedAppActivity::class.java.name)
    ) {
      return
    }

    val isGuardedSettingsPackage =
      cachedPrefs.guardAndroidSettings && cachedSettingsPackages.contains(candidatePackage)

    if (!isGuardedSettingsPackage) {
      if (ScreenLockController.isInDrawerLaunchGrace()) {
        return
      }

      refreshAlwaysAllowedIfNeeded(force = false)
      if (cachedAlwaysAllowed.contains(candidatePackage)) {
        return
      }

      val scopePackages = cachedAllowedByScope[activeState.effectiveAllowlistScopeKey].orEmpty()
      if (activeState.isBlocklistMode) {
        // Specific App Blocking (Negative lock): only apps in scopePackages are blocked
        if (!scopePackages.contains(candidatePackage)) {
          return
        }
      } else {
        // Standard Allowlist mode: only apps in scopePackages are allowed
        if (scopePackages.contains(candidatePackage)) {
          return
        }
      }
    }

    if (isLockPending.get()) {
      return
    }

    val nowElapsed = SystemClock.elapsedRealtime()
    if (activeState.isBlocklistMode && !isGuardedSettingsPackage) {
      if (
        cachedPrefs.blocklistBlockAction == BlocklistBlockAction.FULLSCREEN_POPUP &&
          BlockedAppActivity.isVisible &&
          BlockedAppActivity.currentBlockedPackage == candidatePackage
      ) {
        return
      }
      if (
        !bypassCooldown &&
          candidatePackage == lastBlockedPopupPackage &&
          nowElapsed - lastBlockedPopupElapsedMs < 600L
      ) {
        return
      }
      if (!isLockPending.compareAndSet(false, true)) {
        return
      }
      lastBlockedPopupPackage = candidatePackage
      lastBlockedPopupElapsedMs = nowElapsed
      serviceScope?.launch {
        (application as VaultLockApp).repository.recordBlockedAttempt(nowMillis)
      }
      when (cachedPrefs.blocklistBlockAction) {
        BlocklistBlockAction.FULLSCREEN_POPUP -> {
          try {
            startActivity(
              Intent(this, BlockedAppActivity::class.java).apply {
                addFlags(
                  Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(BlockedAppActivity.EXTRA_BLOCKED_PACKAGE, candidatePackage)
                putExtra(BlockedAppActivity.EXTRA_LIST_NAME, activeState.activeListName.orEmpty())
              }
            )
          } finally {
            isLockPending.set(false)
          }
        }
        BlocklistBlockAction.GO_HOME_AND_CLOSE -> {
          dismissBlockedAppFromRecentsAndGoHome()
        }
      }
      return
    }

    val cooldown = cachedPrefs.cooldownMillis
    if (!bypassCooldown && !isGuardedSettingsPackage && nowElapsed - lastLockTriggerElapsedMs < cooldown) {
      return
    }

    if (!isLockPending.compareAndSet(false, true)) {
      return
    }
    lastLockTriggerElapsedMs = nowElapsed

    serviceScope?.launch {
      (application as VaultLockApp).repository.recordBlockedAttempt(nowMillis)
    }

    // Navigate Home first, then lock after 120ms so Home settles before the screen turns off
    performHomeAction()
    mainHandler.postDelayed(
      {
        try {
          if (!isGuardedSettingsPackage && ScreenLockController.isInDrawerLaunchGrace()) {
            return@postDelayed
          }
          lockDeviceNow()
        } finally {
          isLockPending.set(false)
        }
      },
      120L,
    )
  }

  private fun dismissBlockedAppFromRecentsAndGoHome() {
    val homeCompleted = AtomicBoolean(false)
    val finishToHome = {
      if (homeCompleted.compareAndSet(false, true)) {
        try {
          performHomeAction()
        } finally {
          isLockPending.set(false)
        }
      }
    }

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
      finishToHome()
      return
    }

    dismissingRecentsUntilElapsedMs = SystemClock.elapsedRealtime() + 700L
    val openedRecents = runCatching { performGlobalAction(GLOBAL_ACTION_RECENTS) }.getOrDefault(false)
    if (!openedRecents) {
      dismissingRecentsUntilElapsedMs = 0L
      finishToHome()
      return
    }

    mainHandler.postDelayed(
      {
        val metrics = resources.displayMetrics
        val centerX = (metrics.widthPixels * 0.5f).coerceAtLeast(10f)
        val startY = (metrics.heightPixels * 0.58f).coerceAtLeast(20f)
        val endY = (metrics.heightPixels * 0.08f).coerceAtLeast(1f)
        val swipePath =
          Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
          }
        val stroke = GestureDescription.StrokeDescription(swipePath, 0L, 120L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched =
          runCatching {
            dispatchGesture(
              gesture,
              object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                  mainHandler.postDelayed({ finishToHome() }, 140L)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                  finishToHome()
                }
              },
              mainHandler,
            )
          }.getOrDefault(false)

        if (!dispatched) {
          finishToHome()
        } else {
          // Safety net in case callback doesn't fire on custom OEM ROMs
          mainHandler.postDelayed({ finishToHome() }, 420L)
        }
      },
      220L,
    )
  }

  private fun resolveSettingsPackages(): Set<String> {
    val pkgs = HashSet(DEFAULT_SETTINGS_PACKAGES)
    runCatching {
      packageManager
        .resolveActivity(Intent(Settings.ACTION_SETTINGS), PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo
        ?.packageName
        ?.takeIf { it.isNotBlank() }
        ?.let { pkgs.add(it) }
    }
    return pkgs
  }

  private fun hasVisiblePackageWindow(packageName: String): Boolean {
    return runCatching {
        windows?.any { window ->
          window.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
            window.root?.packageName?.toString() == packageName
        } == true
      }
      .getOrDefault(false)
  }

  private fun resolveActiveAppPackage(triggerPackageHint: String?): String? {
    val activeRoot = runCatching { rootInActiveWindow }.getOrNull()
    val activeRootType = runCatching { activeRoot?.window?.type }.getOrNull()
    val activeRootPkg = runCatching { activeRoot?.packageName?.toString() }.getOrNull()
    if (
      !activeRootPkg.isNullOrBlank() &&
        !isTransientSystemShell(activeRootPkg) &&
        activeRootType != AccessibilityWindowInfo.TYPE_INPUT_METHOD &&
        activeRootType != AccessibilityWindowInfo.TYPE_SYSTEM
    ) {
      return activeRootPkg
    }

    val topAppWindowPkg =
      runCatching {
          windows
            ?.asSequence()
            ?.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            ?.sortedByDescending { it.layer }
            ?.mapNotNull { window -> window.root?.packageName?.toString() }
            ?.firstOrNull { !it.isNullOrBlank() && !isTransientSystemShell(it) }
        }
        .getOrNull()
    if (!topAppWindowPkg.isNullOrBlank()) {
      return topAppWindowPkg
    }

    if (!triggerPackageHint.isNullOrBlank() && !isTransientSystemShell(triggerPackageHint)) {
      return triggerPackageHint
    }

    return null
  }

  private fun isTransientSystemShell(pkg: String): Boolean =
    pkg == "com.android.systemui" || pkg == "android"

  fun performHomeAction(): Boolean =
    runCatching { performGlobalAction(GLOBAL_ACTION_HOME) }.getOrDefault(false)

  fun performLockScreenAction(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      runCatching { performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }.getOrDefault(false)
    } else {
      false
    }
  }

  private fun lockDeviceNow() {
    val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
    val adminComponent = ComponentName(this, VaultLockDeviceAdminReceiver::class.java)
    val isAdminActive = dpm?.isAdminActive(adminComponent) == true
    val shouldUseDeviceAdmin =
      (cachedPrefs.preferDeviceAdminLock || cachedPrefs.disableFaceUnlockWhileLocked) &&
        isAdminActive

    if (shouldUseDeviceAdmin) {
      if (ScreenLockController.lockNowWithDeviceAdmin(this)) {
        return
      }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val ok = performLockScreenAction()
      if (!ok && isAdminActive) {
        ScreenLockController.lockNowWithDeviceAdmin(this)
      }
    } else if (isAdminActive) {
      ScreenLockController.lockNowWithDeviceAdmin(this)
    }
  }

  private fun refreshAlwaysAllowedIfNeeded(force: Boolean) {
    val nowElapsed = SystemClock.elapsedRealtime()
    if (force || nowElapsed - lastAlwaysAllowedRefreshMs > 60_000L) {
      cachedAlwaysAllowed =
        AlwaysAllowedPackages.resolveAlwaysAllowedPackages(
          context = this,
          includeEmergencyAndKeyboards = cachedPrefs.allowEmergencyAndKeyboards,
        )
      lastAlwaysAllowedRefreshMs = nowElapsed
    }
  }

  override fun onInterrupt() {
    // No ongoing speech/feedback to interrupt
  }

  override fun onDestroy() {
    isRunning = false
    if (instance === this) {
      instance = null
    }
    isLockPending.set(false)
    mainHandler.removeCallbacksAndMessages(null)
    if (receiverRegistered) {
      runCatching { unregisterReceiver(unlockReceiver) }
      receiverRegistered = false
    }
    serviceScope?.cancel()
    serviceScope = null
    super.onDestroy()
  }

  companion object {
    private val DEFAULT_SETTINGS_PACKAGES =
      setOf(
        "com.android.settings",
        "com.samsung.android.settings",
        "com.oneplus.settings",
        "com.oplus.settings",
      )

    @Volatile
    var instance: VaultLockAccessibilityService? = null
      private set

    @Volatile
    var isRunning: Boolean = false
      private set
  }
}

package com.example.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.ImageView
import com.example.R
import com.example.VaultLockApp
import com.example.data.AppListEntity
import com.example.data.BlocklistBlockAction
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import com.example.data.VaultLockPreferences
import com.example.data.VaultLockRepository
import com.example.domain.AlwaysAllowedPackages
import com.example.domain.LockEvaluator
import com.example.receiver.VaultLockDeviceAdminReceiver
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.drawer.BlockedAppActivity
import com.example.ui.widget.QuickLockMenuActivity
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.hypot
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
  @Volatile private var cachedHomePackages: Set<String> = emptySet()
  @Volatile private var lastAlwaysAllowedRefreshMs: Long = 0L
  @Volatile private var lastLockTriggerElapsedMs: Long = 0L
  @Volatile private var lastBlockedPopupPackage: String? = null
  @Volatile private var lastBlockedPopupElapsedMs: Long = 0L
  @Volatile private var lastFaceRestrictState: Boolean? = null
  @Volatile private var lastObservedLockNowStartMs: Long = 0L
  @Volatile private var lastObservedScheduleId: Long? = null
  @Volatile private var isDraggingFloatingButton: Boolean = false
  @Volatile private var floatingDragCooldownUntilElapsedMs: Long = 0L
  @Volatile private var pendingUnlockCheckRunnable: Runnable? = null
  @Volatile private var pendingWindowsConfirmRunnable: Runnable? = null

  private var floatingButtonView: ImageView? = null
  private var floatingButtonParams: WindowManager.LayoutParams? = null
  private var dismissTargetView: ImageView? = null
  private var dismissTargetDrawable: GradientDrawable? = null
  private var savedOverlayX: Int = Int.MIN_VALUE
  private var savedOverlayY: Int = Int.MIN_VALUE

  private val unlockReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_SCREEN_OFF) {
          pendingUnlockCheckRunnable?.let { mainHandler.removeCallbacks(it) }
          pendingUnlockCheckRunnable = null
          pendingWindowsConfirmRunnable?.let { mainHandler.removeCallbacks(it) }
          pendingWindowsConfirmRunnable = null
          postSyncFloatingButton()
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
          if (activeState.isScreenLockModeActive && cachedPrefs.disableFaceUnlockWhileLocked) {
            mainHandler.postDelayed(
              {
                val stillScreenLockActive =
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
                  ).isScreenLockModeActive
                if (stillScreenLockActive && cachedPrefs.disableFaceUnlockWhileLocked) {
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
        if (action == Intent.ACTION_SCREEN_ON) {
          // Only sync UI on wake; never trigger enforcement while keyguard/AOD is waking.
          postSyncFloatingButton()
          return
        }
        if (action == Intent.ACTION_USER_PRESENT) {
          postSyncFloatingButton()
          pendingUnlockCheckRunnable?.let { mainHandler.removeCallbacks(it) }
          val runnable =
            Runnable {
              pendingUnlockCheckRunnable = null
              postSyncFloatingButton()
              enforceIfNeeded(
                triggerPackageHint = null,
                triggerClassHint = null,
                sourceEvent = VaultLockRepository.LOG_SOURCE_USER_PRESENT,
                bypassCooldown = false,
              )
            }
          pendingUnlockCheckRunnable = runnable
          mainHandler.postDelayed(runnable, 280L)
        }
      }
    }

  private var receiverRegistered = false

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    isRunning = true

    cachedSettingsPackages = resolveSettingsPackages()
    cachedHomePackages = resolveHomeLauncherPackages()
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
        postSyncFloatingButton()
      }
    }
    scope.launch {
      repo.observeSchedules().collectLatest { all ->
        cachedSchedules = all.filter { it.enabled }
        syncFaceUnlockWithCurrentState()
        postSyncFloatingButton()
      }
    }
    scope.launch {
      repo.observeAppLists().collectLatest { lists ->
        cachedAppLists = lists
        syncFaceUnlockWithCurrentState()
        postSyncFloatingButton()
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
        postSyncFloatingButton()
      }
    }
    scope.launch {
      ScreenLockController.floatingButtonTempHiddenFlow.collectLatest {
        postSyncFloatingButton()
      }
    }
  }

  private fun syncFaceUnlockWithCurrentState() {
    val screenLockActive =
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
      ).isScreenLockModeActive
    val shouldDisableFace = screenLockActive && cachedPrefs.disableFaceUnlockWhileLocked
    if (lastFaceRestrictState != shouldDisableFace) {
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = this,
        lockActive = screenLockActive,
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

    val nowElapsed = SystemClock.elapsedRealtime()
    if (isDraggingFloatingButton || nowElapsed < floatingDragCooldownUntilElapsedMs) {
      return
    }

    val sourceEvent =
      if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
        VaultLockRepository.LOG_SOURCE_WINDOWS_CHANGED
      } else {
        VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED
      }

    enforceIfNeeded(
      triggerPackageHint = event.packageName?.toString(),
      triggerClassHint = event.className?.toString(),
      sourceEvent = sourceEvent,
      bypassCooldown = false,
      isWindowsChangedNoise = type == AccessibilityEvent.TYPE_WINDOWS_CHANGED,
    )
  }

  private fun enforceIfNeeded(
    triggerPackageHint: String?,
    triggerClassHint: String?,
    sourceEvent: String = VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED,
    bypassCooldown: Boolean,
    isWindowsChangedNoise: Boolean = false,
    isConfirmedRetry: Boolean = false,
  ) {
    val nowElapsedCheck = SystemClock.elapsedRealtime()
    if (isDraggingFloatingButton || nowElapsedCheck < floatingDragCooldownUntilElapsedMs) {
      return
    }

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

    if (sessionSnapshot != null && sessionSnapshot.endTimeMillis <= nowMillis) {
      serviceScope?.launch {
        (application as VaultLockApp).repository.completeExpiredLockNowSessionIfNeeded(nowMillis)
      }
    }

    if (!activeState.isAnyLockActive) {
      if (lastFaceRestrictState == true) {
        ScreenLockController.syncKeyguardBiometricRestriction(
          context = this,
          lockActive = false,
          disableFaceUnlock = cachedPrefs.disableFaceUnlockWhileLocked,
        )
        lastFaceRestrictState = false
      }
      if (floatingButtonView != null) {
        postSyncFloatingButton()
      }
      return
    }

    val screenLockActive = activeState.isScreenLockModeActive
    val shouldDisableFace = screenLockActive && cachedPrefs.disableFaceUnlockWhileLocked
    if (lastFaceRestrictState != shouldDisableFace) {
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = this,
        lockActive = screenLockActive,
        disableFaceUnlock = cachedPrefs.disableFaceUnlockWhileLocked,
      )
      lastFaceRestrictState = shouldDisableFace
    }

    resetTempHideOnNewActivationIfNeeded(sessionSnapshot, activeState)
    val shouldShowFloatingButton =
      screenLockActive &&
        cachedPrefs.floatingDrawerButtonEnabled &&
        !ScreenLockController.isFloatingButtonTempHidden()
    if (
      (shouldShowFloatingButton && floatingButtonView == null) ||
        (!shouldShowFloatingButton && floatingButtonView != null)
    ) {
      postSyncFloatingButton()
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

    val candidatePackage =
      resolveActiveAppPackage(
        triggerPackageHint = triggerPackageHint,
        isWindowsChangedNoise = isWindowsChangedNoise,
      ) ?: return

    val isMainOpen =
      ScreenLockController.isMainActivityForeground &&
        !AllowedLauncherActivity.isDrawerVisible &&
        !BlockedAppActivity.isVisible &&
        !QuickLockMenuActivity.isVisible
    val isDeferredPending = ScreenLockController.isDeferredScheduleLockPending()
    if (
      cachedPrefs.delayScheduleLockUntilAppCloses &&
        activeState.activeSchedule != null &&
        !activeState.isLockNowActive &&
        !activeState.isBlocklistMode
    ) {
      if (isMainOpen) {
        ScreenLockController.setDeferredScheduleLockPending(true)
        return
      }
      if (isDeferredPending) {
        refreshAlwaysAllowedIfNeeded(force = false)
        if (
          cachedAlwaysAllowed.contains(candidatePackage) ||
            ScreenLockController.isInDrawerLaunchGrace() ||
            ScreenLockController.isSelfPackageExemptFromEnforcement(
              ownPackageName = this.packageName,
              candidatePackage = candidatePackage,
              isMainActivityForeground = ScreenLockController.isMainActivityForeground,
              isDrawerVisible = AllowedLauncherActivity.isDrawerVisible,
              isBlockedPopupVisible = BlockedAppActivity.isVisible,
              isQuickLockMenuVisible = QuickLockMenuActivity.isVisible,
              triggerClassHint = triggerClassHint,
            )
        ) {
          return
        }
        val locked =
          ScreenLockController.tryConsumeAndTriggerDeferredScheduleLock(
            context = this,
            preferDeviceAdmin = cachedPrefs.preferDeviceAdminLock,
            disableFaceUnlock = cachedPrefs.disableFaceUnlockWhileLocked,
            cooldownMillis = cachedPrefs.cooldownMillis,
          )
        if (locked) {
          val repo = (application as VaultLockApp).repository
          val label = resolveTriggerAppLabel(candidatePackage)
          serviceScope?.launch {
            repo.recordLockLogTrigger(
              activeState = activeState,
              lockSession = sessionSnapshot,
              triggerKind = VaultLockRepository.LOG_TRIGGER_DEFERRED_CLOSE,
              sourceEvent = VaultLockRepository.LOG_SOURCE_APP_CLOSED,
              triggerPackage = candidatePackage,
              triggerAppLabel = label,
              enforcementAction = "Screen Locked",
              detail = "Deferred schedule locked after closing Allagí (opened $label)",
              nowMillis = nowMillis,
            )
          }
        }
        return
      }
    } else if (isDeferredPending) {
      ScreenLockController.setDeferredScheduleLockPending(false)
    }

    // Always allow the Quick Allowed Apps Drawer, Blocked App popup, Quick Lock popup, and
    // own-package windows when MainActivity isn't foreground, while keeping MainActivity governed
    // by the user's allowlist/blocklist rules.
    if (
      ScreenLockController.isSelfPackageExemptFromEnforcement(
        ownPackageName = this.packageName,
        candidatePackage = candidatePackage,
        isMainActivityForeground = ScreenLockController.isMainActivityForeground,
        isDrawerVisible = AllowedLauncherActivity.isDrawerVisible,
        isBlockedPopupVisible = BlockedAppActivity.isVisible,
        isQuickLockMenuVisible = QuickLockMenuActivity.isVisible,
        triggerClassHint = triggerClassHint,
      )
    ) {
      return
    }

    val isGuardedSettingsPackage =
      cachedPrefs.guardAndroidSettings && cachedSettingsPackages.contains(candidatePackage)

    if (!isGuardedSettingsPackage) {
      // Clear launch grace as soon as the launched target app renders visibly on screen
      if (ScreenLockController.consumeLaunchGraceIfTargetReached(candidatePackage)) {
        return
      }
      if (ScreenLockController.isInDrawerLaunchGrace()) {
        return
      }

      refreshAlwaysAllowedIfNeeded(force = false)
      if (cachedAlwaysAllowed.contains(candidatePackage)) {
        return
      }

      val scopePackages = cachedAllowedByScope[activeState.effectiveAllowlistScopeKey].orEmpty()
      val isShadeFocused = isNotificationShadeFocused(triggerPackageHint)
      if (
        ScreenLockController.shouldSuppressForNotificationShade(
          isNotificationShadeFocused = isShadeFocused,
          candidatePackage = candidatePackage,
          homePackages = cachedHomePackages,
          hasVisibleAllowedOrDrawerWindow =
            hasAnyVisibleAllowedOrDrawerWindow(scopePackages, activeState.isBlocklistMode),
        )
      ) {
        return
      }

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
        // Protect against transient system/OEM sidebars, notification banners, permission prompts,
        // and sharesheets popping up on top of an allowed app or drawer window.
        if (
          isTransientOverlayPackage(candidatePackage) &&
            hasAnyVisibleAllowedOrDrawerWindow(scopePackages, activeState.isBlocklistMode)
        ) {
          return
        }
      }
    }

    // When TYPE_WINDOWS_CHANGED fires without a confirmed retry (e.g. closing an overlay,
    // notification shade animation, or transient launcher switch frame), re-verify in 180ms
    // so transient animation frames never cause false locks while genuine Home Screen stays lock reliably.
    if (isWindowsChangedNoise && !isConfirmedRetry) {
      pendingWindowsConfirmRunnable?.let { mainHandler.removeCallbacks(it) }
      val confirmRunnable =
        Runnable {
          pendingWindowsConfirmRunnable = null
          enforceIfNeeded(
            triggerPackageHint = null,
            triggerClassHint = null,
            sourceEvent = VaultLockRepository.LOG_SOURCE_WINDOWS_CHANGED,
            bypassCooldown = bypassCooldown,
            isWindowsChangedNoise = true,
            isConfirmedRetry = true,
          )
        }
      pendingWindowsConfirmRunnable = confirmRunnable
      mainHandler.postDelayed(confirmRunnable, 180L)
      return
    }

    if (isLockPending.get()) {
      return
    }

    val nowElapsed = SystemClock.elapsedRealtime()
    val repo = (application as VaultLockApp).repository
    val resolvedLabel = resolveTriggerAppLabel(candidatePackage)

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
        repo.recordBlockedAttempt(nowMillis)
        val kind =
          if (cachedPrefs.blocklistBlockAction == BlocklistBlockAction.FULLSCREEN_POPUP) {
            VaultLockRepository.LOG_TRIGGER_BLOCKED_POPUP
          } else {
            VaultLockRepository.LOG_TRIGGER_BLOCKED_HOME
          }
        val actionLabel =
          if (cachedPrefs.blocklistBlockAction == BlocklistBlockAction.FULLSCREEN_POPUP) {
            "Blocked Popup Shown"
          } else {
            "Sent to Home Screen"
          }
        repo.recordLockLogTrigger(
          activeState = activeState,
          lockSession = sessionSnapshot,
          triggerKind = kind,
          sourceEvent = sourceEvent,
          triggerPackage = candidatePackage,
          triggerAppLabel = resolvedLabel,
          enforcementAction = actionLabel,
          detail = "Blocked app opened: $resolvedLabel",
          nowMillis = nowMillis,
        )
      }
      when (cachedPrefs.blocklistBlockAction) {
        BlocklistBlockAction.FULLSCREEN_POPUP -> {
          performHomeAction()
          mainHandler.postDelayed(
            {
              try {
                startActivity(
                  Intent(this, BlockedAppActivity::class.java).apply {
                    addFlags(
                      Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                    )
                    putExtra(BlockedAppActivity.EXTRA_BLOCKED_PACKAGE, candidatePackage)
                    putExtra(BlockedAppActivity.EXTRA_LIST_NAME, activeState.activeListName.orEmpty())
                  }
                )
              } finally {
                isLockPending.set(false)
              }
            },
            90L,
          )
        }
        BlocklistBlockAction.GO_HOME_AND_CLOSE -> {
          returnBlockedAppToHomeScreen()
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

    val isHomePackage = cachedHomePackages.contains(candidatePackage)
    val triggerKind =
      when {
        isGuardedSettingsPackage -> VaultLockRepository.LOG_TRIGGER_SETTINGS_GUARD
        isHomePackage -> VaultLockRepository.LOG_TRIGGER_HOME_SCREEN
        sourceEvent == VaultLockRepository.LOG_SOURCE_USER_PRESENT ->
          VaultLockRepository.LOG_TRIGGER_UNLOCK_CHECK
        else -> VaultLockRepository.LOG_TRIGGER_DISALLOWED_APP
      }
    val triggerDetail =
      when {
        isGuardedSettingsPackage -> "Guarded System Settings opened ($resolvedLabel)"
        isHomePackage -> "Navigated to or unlocked onto Home Screen ($resolvedLabel)"
        sourceEvent == VaultLockRepository.LOG_SOURCE_USER_PRESENT ->
          "Phone unlocked onto disallowed app: $resolvedLabel"
        else -> "Foreground app $resolvedLabel is not in allowlist"
      }

    serviceScope?.launch {
      repo.recordBlockedAttempt(nowMillis)
      repo.recordLockLogTrigger(
        activeState = activeState,
        lockSession = sessionSnapshot,
        triggerKind = triggerKind,
        sourceEvent = sourceEvent,
        triggerPackage = candidatePackage,
        triggerAppLabel = resolvedLabel,
        enforcementAction = "Screen Locked",
        detail = triggerDetail,
        nowMillis = nowMillis,
      )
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

  private fun returnBlockedAppToHomeScreen() {
    try {
      performHomeAction()
    } finally {
      isLockPending.set(false)
    }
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

  private fun resolveHomeLauncherPackages(): Set<String> {
    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val pkgs = HashSet<String>()
    runCatching { packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_ALL) }
      .getOrNull()
      ?.forEach { info ->
        info.activityInfo?.packageName?.takeIf { it.isNotBlank() }?.let { pkgs.add(it) }
      }
    runCatching {
      packageManager
        .resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo
        ?.packageName
        ?.takeIf { it.isNotBlank() }
        ?.let { pkgs.add(it) }
    }
    return pkgs
  }

  private fun resolveTriggerAppLabel(packageName: String): String {
    if (cachedHomePackages.contains(packageName)) {
      return "Home Screen"
    }
    if (cachedSettingsPackages.contains(packageName)) {
      return "System Settings"
    }
    return runCatching {
      val appInfo = packageManager.getApplicationInfo(packageName, 0)
      packageManager.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() }
    }.getOrNull() ?: packageName
  }

  private fun hasAnyVisibleAllowedOrDrawerWindow(
    scopePackages: Set<String>,
    isBlocklistMode: Boolean,
  ): Boolean {
    if (
      AllowedLauncherActivity.isDrawerVisible ||
        BlockedAppActivity.isVisible ||
        QuickLockMenuActivity.isVisible
    ) {
      return true
    }
    return runCatching {
        windows?.any { window ->
          if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) return@any false
          val pkg = window.root?.packageName?.toString() ?: return@any false
          if (pkg == this.packageName && !ScreenLockController.isMainActivityForeground) {
            return@any true
          }
          if (isBlocklistMode) !scopePackages.contains(pkg)
          else scopePackages.contains(pkg) || cachedAlwaysAllowed.contains(pkg)
        } == true
      }
      .getOrDefault(false)
  }

  private fun isNotificationShadeFocused(triggerPackageHint: String?): Boolean {
    val activeRoot = runCatching { rootInActiveWindow }.getOrNull()
    val activeRootPkg = runCatching { activeRoot?.packageName?.toString() }.getOrNull()
    if (!activeRootPkg.isNullOrBlank() && isTransientSystemShell(activeRootPkg)) {
      return true
    }
    val hasFocusedSystemWindow =
      runCatching {
          windows?.any { window ->
            (window.isFocused || window.isActive) &&
              isTransientSystemShell(window.root?.packageName?.toString().orEmpty())
          } == true
        }
        .getOrDefault(false)
    if (hasFocusedSystemWindow) {
      return true
    }
    return !triggerPackageHint.isNullOrBlank() &&
      isTransientSystemShell(triggerPackageHint) &&
      activeRootPkg == null
  }

  private fun resolveActiveAppPackage(
    triggerPackageHint: String?,
    isWindowsChangedNoise: Boolean = false,
  ): String? {
    val activeRoot = runCatching { rootInActiveWindow }.getOrNull()
    val activeRootType = runCatching { activeRoot?.window?.type }.getOrNull()
    val activeRootPkg = runCatching { activeRoot?.packageName?.toString() }.getOrNull()
    if (
      !activeRootPkg.isNullOrBlank() &&
        !isTransientSystemShell(activeRootPkg) &&
        activeRootType != AccessibilityWindowInfo.TYPE_INPUT_METHOD &&
        activeRootType != AccessibilityWindowInfo.TYPE_SYSTEM &&
        activeRootType != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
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

    if (
      !isWindowsChangedNoise &&
        !triggerPackageHint.isNullOrBlank() &&
        !isTransientSystemShell(triggerPackageHint)
    ) {
      return triggerPackageHint
    }

    return null
  }

  private fun isTransientSystemShell(pkg: String): Boolean =
    pkg == "com.android.systemui" ||
      pkg == "android" ||
      pkg == "com.oplus.systemui" ||
      pkg == "com.oplus.notificationmanager" ||
      pkg == "com.coloros.notificationmanager"

  private fun isTransientOverlayPackage(pkg: String): Boolean =
    TRANSIENT_OVERLAY_PACKAGES.contains(pkg)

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

  private fun resetTempHideOnNewActivationIfNeeded(
    session: LockSessionEntity?,
    activeState: com.example.domain.ActiveLockState,
  ) {
    val currentSessionStart = if (activeState.isLockNowActive) (session?.startedAtMillis ?: 0L) else 0L
    val currentSchedId = activeState.activeSchedule?.id
    val newLockNowStarted = currentSessionStart > 0L && currentSessionStart != lastObservedLockNowStartMs
    val newScheduleStarted = currentSchedId != null && currentSchedId != lastObservedScheduleId
    lastObservedLockNowStartMs = currentSessionStart
    lastObservedScheduleId = currentSchedId
    if (newLockNowStarted || newScheduleStarted) {
      ScreenLockController.resetFloatingButtonTempHidden()
    }
  }

  private fun postSyncFloatingButton() {
    mainHandler.post { syncFloatingButtonState() }
  }

  private fun syncFloatingButtonState() {
    val sessionSnapshot = cachedSession
    val activeState =
      LockEvaluator.evaluateActiveLock(
        lockSession = sessionSnapshot,
        schedules = cachedSchedules,
        nowMillis = System.currentTimeMillis(),
        separateAllowlists = cachedPrefs.separateAllowlists,
        lockNowFilterMode = cachedPrefs.lockNowFilterMode,
        appLists = cachedAppLists,
        lockNowSelectedListId = cachedPrefs.lockNowAppListId,
        defaultAppListId = cachedPrefs.defaultAppListId,
        allowExtendedLockDuration = cachedPrefs.allowExtendedLockDuration,
      )
    resetTempHideOnNewActivationIfNeeded(sessionSnapshot, activeState)
    val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
    val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    val screenReady =
      powerManager?.isInteractive != false && keyguardManager?.isKeyguardLocked != true
    val shouldShow =
      activeState.isScreenLockModeActive &&
        cachedPrefs.floatingDrawerButtonEnabled &&
        !ScreenLockController.isFloatingButtonTempHidden() &&
        screenReady &&
        !AllowedLauncherActivity.isDrawerVisible &&
        !BlockedAppActivity.isVisible

    if (shouldShow) {
      ensureFloatingButtonAdded()
    } else {
      removeFloatingButton()
    }
  }

  private fun dpToPx(dp: Float): Int =
    (dp * resources.displayMetrics.density).toInt().coerceAtLeast(1)

  private fun navigationBarInsetBottomPx(): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
      val insetBottom =
        runCatching {
          wm?.currentWindowMetrics
            ?.windowInsets
            ?.getInsets(android.view.WindowInsets.Type.navigationBars())
            ?.bottom ?: 0
        }.getOrDefault(0)
      if (insetBottom > 0) return insetBottom
    }
    val resId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
    return if (resId > 0) resources.getDimensionPixelSize(resId) else dpToPx(24f)
  }

  private fun dismissTargetCenter(dm: android.util.DisplayMetrics, targetSizePx: Int): Pair<Int, Int> {
    val bottomPadding = navigationBarInsetBottomPx() + dpToPx(28f)
    val targetX = ((dm.widthPixels - targetSizePx) / 2).coerceAtLeast(0)
    val targetY = (dm.heightPixels - bottomPadding - targetSizePx).coerceAtLeast(dpToPx(64f))
    return targetX to targetY
  }

  private fun showDismissTarget(): Pair<Int, Int>? {
    val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return null
    val dm = resources.displayMetrics
    val targetSizePx = dpToPx(58f)
    val (targetX, targetY) = dismissTargetCenter(dm, targetSizePx)

    val existing = dismissTargetView
    if (existing != null) {
      updateDismissTargetHighlight(false)
      return (targetX + targetSizePx / 2) to (targetY + targetSizePx / 2)
    }

    val drawable =
      GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(0xD91E293B.toInt())
        setStroke(dpToPx(2f), 0xCCFFFFFF.toInt())
      }
    val view =
      ImageView(this).apply {
        setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
        setColorFilter(0xFFFFFFFF.toInt())
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val pad = dpToPx(14f)
        setPadding(pad, pad, pad, pad)
        contentDescription = "Hide floating button for this session"
        elevation = dpToPx(10f).toFloat()
        background = drawable
      }
    val lp =
      WindowManager.LayoutParams(
        targetSizePx,
        targetSizePx,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = targetX
        y = targetY
      }
    val added =
      runCatching {
        wm.addView(view, lp)
        true
      }.getOrDefault(false)
    if (added) {
      dismissTargetView = view
      dismissTargetDrawable = drawable
      return (targetX + targetSizePx / 2) to (targetY + targetSizePx / 2)
    }
    return null
  }

  private fun updateDismissTargetHighlight(hovering: Boolean) {
    val view = dismissTargetView ?: return
    val drawable = dismissTargetDrawable ?: return
    if (hovering) {
      drawable.setColor(0xEBDC2626.toInt())
      drawable.setStroke(dpToPx(2.5f), 0xFFFFFFFF.toInt())
      view.scaleX = 1.15f
      view.scaleY = 1.15f
    } else {
      drawable.setColor(0xD91E293B.toInt())
      drawable.setStroke(dpToPx(2f), 0xCCFFFFFF.toInt())
      view.scaleX = 1.0f
      view.scaleY = 1.0f
    }
  }

  private fun removeDismissTarget() {
    val view = dismissTargetView ?: return
    val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    if (wm != null) {
      runCatching { wm.removeViewImmediate(view) }
    }
    dismissTargetView = null
    dismissTargetDrawable = null
  }

  private fun ensureFloatingButtonAdded() {
    if (floatingButtonView != null) {
      floatingButtonView?.visibility = View.VISIBLE
      return
    }
    val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
    val sizePx = dpToPx(50f)
    val paddingPx = dpToPx(12f)
    val metrics = resources.displayMetrics
    val defaultX = (metrics.widthPixels - sizePx - dpToPx(12f)).coerceAtLeast(0)
    val defaultY = (metrics.heightPixels * 0.38f).toInt().coerceAtLeast(dpToPx(48f))
    val startX =
      if (savedOverlayX != Int.MIN_VALUE) {
        savedOverlayX.coerceIn(0, (metrics.widthPixels - sizePx).coerceAtLeast(0))
      } else {
        defaultX
      }
    val startY =
      if (savedOverlayY != Int.MIN_VALUE) {
        savedOverlayY.coerceIn(dpToPx(24f), (metrics.heightPixels - sizePx - dpToPx(24f)).coerceAtLeast(dpToPx(24f)))
      } else {
        defaultY
      }

    val params =
      WindowManager.LayoutParams(
        sizePx,
        sizePx,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = startX
        y = startY
      }

    val buttonView =
      ImageView(this).apply {
        setImageResource(R.drawable.ic_floating_drawer)
        setColorFilter(0xFFFFFFFF.toInt())
        scaleType = ImageView.ScaleType.FIT_CENTER
        setPadding(paddingPx, paddingPx, paddingPx, paddingPx)
        contentDescription = "Open Allowed Apps Drawer"
        elevation = dpToPx(8f).toFloat()
        background =
          GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xE61E293B.toInt())
            setStroke(dpToPx(1.5f), 0xFF60A5FA.toInt())
          }
      }

    val touchSlop = ViewConfiguration.get(this).scaledTouchSlop.toFloat()
    val dismissThresholdPx = dpToPx(52f).toFloat()
    var downRawX = 0f
    var downRawY = 0f
    var initialX = 0
    var initialY = 0
    var isDragging = false
    var isHoveringDismiss = false
    var targetCenter: Pair<Int, Int>? = null

    buttonView.setOnTouchListener { v, event ->
      val lp = floatingButtonParams ?: return@setOnTouchListener false
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          downRawX = event.rawX
          downRawY = event.rawY
          initialX = lp.x
          initialY = lp.y
          isDragging = false
          isHoveringDismiss = false
          targetCenter = null
          v.alpha = 0.85f
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = event.rawX - downRawX
          val dy = event.rawY - downRawY
          if (!isDragging && hypot(dx.toDouble(), dy.toDouble()) > touchSlop) {
            isDragging = true
            isDraggingFloatingButton = true
            floatingDragCooldownUntilElapsedMs = SystemClock.elapsedRealtime() + 600L
            pendingWindowsConfirmRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingWindowsConfirmRunnable = null
            targetCenter = showDismissTarget()
          }
          if (isDragging) {
            floatingDragCooldownUntilElapsedMs = SystemClock.elapsedRealtime() + 600L
            val dm = resources.displayMetrics
            val maxX = (dm.widthPixels - sizePx).coerceAtLeast(0)
            val minY = dpToPx(24f)
            val maxY = (dm.heightPixels - sizePx - dpToPx(24f)).coerceAtLeast(minY)
            lp.x = (initialX + dx.toInt()).coerceIn(0, maxX)
            lp.y = (initialY + dy.toInt()).coerceIn(minY, maxY)
            runCatching { wm.updateViewLayout(v, lp) }
            val tc = targetCenter
            val nowHovering =
              if (tc != null) {
                val btnCenterX = lp.x + sizePx / 2f
                val btnCenterY = lp.y + sizePx / 2f
                hypot(
                  (btnCenterX - tc.first).toDouble(),
                  (btnCenterY - tc.second).toDouble(),
                ) <= dismissThresholdPx
              } else {
                false
              }
            if (nowHovering != isHoveringDismiss) {
              isHoveringDismiss = nowHovering
              updateDismissTargetHighlight(nowHovering)
            }
          }
          true
        }
        MotionEvent.ACTION_UP -> {
          v.alpha = 1f
          if (isDragging) {
            floatingDragCooldownUntilElapsedMs = SystemClock.elapsedRealtime() + 450L
          }
          isDraggingFloatingButton = false
          removeDismissTarget()
          if (isDragging && isHoveringDismiss) {
            savedOverlayX = initialX
            savedOverlayY = initialY
            ScreenLockController.setFloatingButtonTempHidden(true)
            removeFloatingButton()
          } else if (isDragging) {
            savedOverlayX = lp.x
            savedOverlayY = lp.y
          } else {
            v.performClick()
            openAllowedDrawerFromFloatingButton()
          }
          isDragging = false
          isHoveringDismiss = false
          targetCenter = null
          true
        }
        MotionEvent.ACTION_CANCEL -> {
          v.alpha = 1f
          if (isDragging) {
            floatingDragCooldownUntilElapsedMs = SystemClock.elapsedRealtime() + 450L
          }
          isDraggingFloatingButton = false
          removeDismissTarget()
          if (isDragging) {
            savedOverlayX = initialX
            savedOverlayY = initialY
          }
          isDragging = false
          isHoveringDismiss = false
          targetCenter = null
          true
        }
        else -> false
      }
    }

    val added =
      runCatching {
        wm.addView(buttonView, params)
        true
      }.getOrDefault(false)

    if (added) {
      floatingButtonView = buttonView
      floatingButtonParams = params
    }
  }

  private fun openAllowedDrawerFromFloatingButton() {
    ScreenLockController.beginDrawerLaunchGrace(targetPackage = null, durationMs = 1800L)
    runCatching {
      startActivity(
        Intent(this, AllowedLauncherActivity::class.java).apply {
          addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
              Intent.FLAG_ACTIVITY_CLEAR_TOP or
              Intent.FLAG_ACTIVITY_SINGLE_TOP
          )
        }
      )
    }
  }

  private fun removeFloatingButton() {
    removeDismissTarget()
    val view = floatingButtonView ?: return
    val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    if (wm != null) {
      runCatching { wm.removeViewImmediate(view) }
    }
    floatingButtonView = null
    floatingButtonParams = null
  }

  override fun onInterrupt() {
    // No ongoing speech/feedback to interrupt
  }

  override fun onDestroy() {
    isRunning = false
    isDraggingFloatingButton = false
    floatingDragCooldownUntilElapsedMs = 0L
    pendingUnlockCheckRunnable = null
    pendingWindowsConfirmRunnable = null
    if (instance === this) {
      instance = null
    }
    isLockPending.set(false)
    removeFloatingButton()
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

    private val TRANSIENT_OVERLAY_PACKAGES =
      setOf(
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.android.intentresolver",
        "com.google.android.intentresolver",
        "com.oplus.smartsidebar",
        "com.coloros.smartsidebar",
        "com.oplus.notificationmanager",
        "com.coloros.notificationmanager",
        "com.oplus.systemui",
        "com.samsung.android.app.cocktailbarservice",
        "com.google.android.gms",
      )

    @Volatile
    var instance: VaultLockAccessibilityService? = null
      private set

    @Volatile
    var isRunning: Boolean = false
      private set

    fun requestFloatingButtonSync() {
      instance?.postSyncFloatingButton()
    }
  }
}

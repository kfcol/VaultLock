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
import com.example.data.AllowlistEnforcementAction
import com.example.data.AppListEntity
import com.example.data.BlocklistBlockAction
import com.example.data.BudgetExceededAction
import com.example.data.ContentFilterRuleEntity
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import com.example.data.SecurityAuditSeverity
import com.example.data.SettingsPageBlockerScope
import com.example.data.VaultLockPreferences
import com.example.data.VaultLockRepository
import com.example.domain.AlwaysAllowedPackages
import com.example.domain.BlockedSettingsPageRule
import com.example.domain.LockEvaluator
import com.example.domain.SettingsPageMatcher
import com.example.domain.UsageBudgetEvaluator
import com.example.receiver.VaultLockDeviceAdminReceiver
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.drawer.BlockedAppActivity
import com.example.ui.drawer.PausePromptActivity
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
  @Volatile private var cachedContentFilterRules: List<ContentFilterRuleEntity> = emptyList()
  @Volatile private var cachedBlockedSettingsPages: List<BlockedSettingsPageRule> = emptyList()
  @Volatile private var cachedAlwaysAllowed: Set<String> = emptySet()
  @Volatile private var cachedSettingsPackages: Set<String> = DEFAULT_SETTINGS_PACKAGES
  @Volatile private var cachedHomePackages: Set<String> = emptySet()
  @Volatile private var lastAlwaysAllowedRefreshMs: Long = 0L
  @Volatile private var lastLockTriggerElapsedMs: Long = 0L
  @Volatile private var lastBlockedPopupPackage: String? = null
  @Volatile private var lastBlockedPopupElapsedMs: Long = 0L
  @Volatile private var lastBlockedSettingsRuleId: String? = null
  @Volatile private var lastBlockedSettingsElapsedMs: Long = 0L
  @Volatile private var lastSettingsClassHint: String? = null
  @Volatile private var lastSettingsInspectElapsedMs: Long = 0L
  @Volatile private var lastFaceRestrictState: Boolean? = null
  @Volatile private var lastObservedLockNowStartMs: Long = 0L
  @Volatile private var lastObservedScheduleId: Long? = null
  @Volatile private var isDraggingFloatingButton: Boolean = false
  @Volatile private var floatingDragCooldownUntilElapsedMs: Long = 0L
  @Volatile private var pendingUnlockCheckRunnable: Runnable? = null
  @Volatile private var pendingWindowsConfirmRunnable: Runnable? = null
  @Volatile private var trackedForegroundPackage: String? = null
  @Volatile private var trackedSessionStartElapsedMs: Long = 0L
  @Volatile private var lastUsageFlushElapsedMs: Long = 0L
  @Volatile private var lastContentInspectElapsedMs: Long = 0L
  @Volatile private var lastContextTriggerEvalElapsedMs: Long = 0L

  private var cachedPowerManager: PowerManager? = null
  private var cachedKeyguardManager: KeyguardManager? = null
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
              vacationPauseUntilMillis = cachedPrefs.vacationPauseUntilMillis,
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
                    vacationPauseUntilMillis = cachedPrefs.vacationPauseUntilMillis,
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

    cachedPowerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
    cachedKeyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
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

    val app = application as VaultLockApp
    val repo = app.repository
    cachedContentFilterRules = app.expansionStore.contentFilterRulesFlow.value
    cachedBlockedSettingsPages = app.expansionStore.blockedSettingsPagesFlow.value
    scope.launch {
      app.expansionStore.contentFilterRulesFlow.collectLatest { rules ->
        cachedContentFilterRules = rules
      }
    }
    scope.launch {
      app.expansionStore.blockedSettingsPagesFlow.collectLatest { rules ->
        cachedBlockedSettingsPages = rules
      }
    }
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
        vacationPauseUntilMillis = cachedPrefs.vacationPauseUntilMillis,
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

  private fun isInteractiveAndUnlocked(): Boolean {
    val pm =
      cachedPowerManager
        ?: (getSystemService(Context.POWER_SERVICE) as? PowerManager)?.also { cachedPowerManager = it }
    val km =
      cachedKeyguardManager
        ?: (getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.also {
          cachedKeyguardManager = it
        }
    return pm?.isInteractive != false && km?.isKeyguardLocked != true
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    val nowElapsed = SystemClock.elapsedRealtime()
    if (isDraggingFloatingButton || nowElapsed < floatingDragCooldownUntilElapsedMs) {
      return
    }
    val type = event.eventType
    val ownPkg = this.packageName
    val hintPkg = event.packageName?.toString()
    if (
      type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
        type == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
        type == AccessibilityEvent.TYPE_VIEW_CLICKED ||
        type == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
    ) {
      // Scrolling, tapping, or animating inside Allagí or system UI never triggers external blockers
      if (hintPkg == ownPkg || (!hintPkg.isNullOrBlank() && isTransientSystemShell(hintPkg))) {
        return
      }
      val hasSettingsRules =
        cachedPrefs.settingsPageBlockerEnabled && cachedBlockedSettingsPages.any { it.enabled }
      if (hasSettingsRules) {
        inspectSettingsPageBlockerFromEvent(
          event = event,
          hintPkg = hintPkg,
          forceImmediate = type == AccessibilityEvent.TYPE_VIEW_CLICKED,
        )
      }
      if (cachedContentFilterRules.any { it.enabled }) {
        inspectContentFiltersFromEvent(
          event = event,
          hintPkg = hintPkg,
          forceImmediate = type == AccessibilityEvent.TYPE_VIEW_CLICKED,
        )
      }
      return
    }
    if (
      type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
        type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
    ) {
      return
    }

    val sourceEvent =
      if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
        VaultLockRepository.LOG_SOURCE_WINDOWS_CHANGED
      } else {
        VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED
      }

    enforceIfNeeded(
      triggerPackageHint = hintPkg,
      triggerClassHint = event.className?.toString(),
      sourceEvent = sourceEvent,
      bypassCooldown = false,
      isWindowsChangedNoise = type == AccessibilityEvent.TYPE_WINDOWS_CHANGED,
    )
  }

  private fun inspectContentFiltersFromEvent(
    event: AccessibilityEvent,
    hintPkg: String?,
    forceImmediate: Boolean,
  ) {
    val nowElapsed = SystemClock.elapsedRealtime()
    if (!forceImmediate && nowElapsed - lastContentInspectElapsedMs < 280L) {
      return
    }
    if (!hintPkg.isNullOrBlank()) {
      if (
        hintPkg == this.packageName ||
          isTransientSystemShell(hintPkg) ||
          isGuardedExemptUtility(hintPkg)
      ) {
        return
      }
    }
    if (!isInteractiveAndUnlocked()) {
      return
    }
    val pkg =
      if (!hintPkg.isNullOrBlank() && !isTransientOverlayPackage(hintPkg)) {
        hintPkg
      } else {
        resolveActiveAppPackage(
          triggerPackageHint = hintPkg,
          isWindowsChangedNoise = true,
        ) ?: hintPkg ?: return
      }
    if (pkg == this.packageName || isGuardedExemptUtility(pkg)) {
      return
    }
    if (
      ScreenLockController.isSelfPackageExemptFromEnforcement(
        ownPackageName = this.packageName,
        candidatePackage = pkg,
        isMainActivityForeground = ScreenLockController.isMainActivityForeground,
        isDrawerVisible = AllowedLauncherActivity.isDrawerVisible,
        isBlockedPopupVisible = BlockedAppActivity.isVisible,
        isQuickLockMenuVisible = QuickLockMenuActivity.isVisible,
        triggerClassHint = event.className?.toString(),
      )
    ) {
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
        vacationPauseUntilMillis = cachedPrefs.vacationPauseUntilMillis,
      )

    if (activeState.isAnyLockActive) {
      val scopePackages = cachedAllowedByScope[activeState.effectiveAllowlistScopeKey].orEmpty()
      val allowedByList =
        if (activeState.isBlocklistMode) {
          !scopePackages.contains(pkg)
        } else {
          scopePackages.contains(pkg) || cachedAlwaysAllowed.contains(pkg)
        }
      if (!allowedByList) {
        return
      }
    }

    if (
      !ContentFilterInspector.mayApplyToPackage(
        packageName = pkg,
        rules = cachedContentFilterRules,
        isLockActive = activeState.isAnyLockActive,
        activeListId = activeState.activeListId,
      )
    ) {
      return
    }

    lastContentInspectElapsedMs = nowElapsed
    val root = findBestRootNodeForPackage(pkg) ?: runCatching { event.source }.getOrNull()
    val contentMatch =
      ContentFilterInspector.inspectActiveWindow(
        packageName = pkg,
        rootNode = root,
        rules = cachedContentFilterRules,
        isLockActive = activeState.isAnyLockActive,
        activeListId = activeState.activeListId,
      )
    if (contentMatch != null) {
      enforceContentFilterMatch(
        packageName = pkg,
        matchDetail = contentMatch.detail,
        activeState = activeState,
        session = sessionSnapshot,
        nowMillis = nowMillis,
      )
    }
  }

  private fun inspectSettingsPageBlockerFromEvent(
    event: AccessibilityEvent,
    hintPkg: String?,
    forceImmediate: Boolean,
  ) {
    val nowElapsed = SystemClock.elapsedRealtime()
    if (!forceImmediate && nowElapsed - lastSettingsInspectElapsedMs < 180L) {
      return
    }
    if (!hintPkg.isNullOrBlank()) {
      if (hintPkg == this.packageName || isTransientSystemShell(hintPkg)) {
        return
      }
      if (hintPkg !in cachedSettingsPackages && !isTransientOverlayPackage(hintPkg)) {
        lastSettingsClassHint = null
        return
      }
    }
    if (!isInteractiveAndUnlocked()) {
      return
    }
    val pkg =
      if (!hintPkg.isNullOrBlank() && hintPkg in cachedSettingsPackages) {
        hintPkg
      } else {
        resolveActiveAppPackage(
          triggerPackageHint = hintPkg,
          isWindowsChangedNoise = true,
        ) ?: hintPkg ?: return
      }
    if (pkg !in cachedSettingsPackages) {
      if (pkg != this.packageName && !isTransientOverlayPackage(pkg)) {
        lastSettingsClassHint = null
      }
      return
    }
    val sessionSnapshot = cachedSession
    val nowMillis = System.currentTimeMillis()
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
        vacationPauseUntilMillis = cachedPrefs.vacationPauseUntilMillis,
      )
    if (!shouldEnforceSettingsPageBlocker(activeState)) {
      return
    }
    if (activeState.isAnyLockActive && cachedPrefs.guardAndroidSettings) {
      return
    }
    lastSettingsInspectElapsedMs = nowElapsed
    inspectAndEnforceBlockedSettingsPage(
      packageName = pkg,
      eventClassHint = event.className?.toString(),
      activeState = activeState,
      session = sessionSnapshot,
      nowMillis = nowMillis,
    )
  }

  private fun findBestRootNodeForPackage(
    targetPackage: String,
  ): android.view.accessibility.AccessibilityNodeInfo? {
    val activeRoot = runCatching { rootInActiveWindow }.getOrNull()
    val activePkg = runCatching { activeRoot?.packageName?.toString() }.getOrNull()
    if (activeRoot != null && activePkg == targetPackage) {
      return activeRoot
    }
    val matchingWindowRoot =
      runCatching {
          windows
            ?.asSequence()
            ?.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            ?.sortedByDescending { it.layer }
            ?.mapNotNull { it.root }
            ?.firstOrNull { node ->
              runCatching { node.packageName?.toString() }.getOrNull() == targetPackage
            }
        }
        .getOrNull()
    return matchingWindowRoot ?: activeRoot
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

    val app = application as VaultLockApp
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
        vacationPauseUntilMillis = cachedPrefs.vacationPauseUntilMillis,
      )

    if (sessionSnapshot != null && sessionSnapshot.endTimeMillis <= nowMillis) {
      serviceScope?.launch {
        app.repository.completeExpiredLockNowSessionIfNeeded(nowMillis)
      }
    }

    NotificationMuteController.syncOnStateChange(this, activeState, cachedPrefs, nowMillis)
    if (nowElapsedCheck - lastContextTriggerEvalElapsedMs >= 10_000L) {
      lastContextTriggerEvalElapsedMs = nowElapsedCheck
      serviceScope?.launch {
        ContextTriggerMonitor.evaluatePeriodicTriggersIfDue(this@VaultLockAccessibilityService)
      }
    }

    val isInteractiveAndUnlockedLocal = isInteractiveAndUnlocked()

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
      if (!isInteractiveAndUnlockedLocal) return
      // Fast-path when Allagí's MainActivity is already the tracked foreground window and idle:
      // internal popups/menus/tooltips/dialogs should never trigger Binder window scans on main thread.
      val ownPkg = this.packageName
      if (
        triggerPackageHint == ownPkg &&
          trackedForegroundPackage == ownPkg &&
          ScreenLockController.isMainActivityForeground &&
          !AllowedLauncherActivity.isDrawerVisible &&
          !BlockedAppActivity.isVisible &&
          !QuickLockMenuActivity.isVisible &&
          !PausePromptActivity.isVisible
      ) {
        return
      }
      val idleCandidate =
        resolveActiveAppPackage(
          triggerPackageHint = triggerPackageHint,
          isWindowsChangedNoise = isWindowsChangedNoise,
        ) ?: return
      updateForegroundUsageTracking(idleCandidate, nowMillis, nowElapsedCheck, activeState)
      if (
        ScreenLockController.isSelfPackageExemptFromEnforcement(
          ownPackageName = ownPkg,
          candidatePackage = idleCandidate,
          isMainActivityForeground = ScreenLockController.isMainActivityForeground,
          isDrawerVisible = AllowedLauncherActivity.isDrawerVisible,
          isBlockedPopupVisible = BlockedAppActivity.isVisible,
          isQuickLockMenuVisible = QuickLockMenuActivity.isVisible,
          triggerClassHint = triggerClassHint,
        )
      ) {
        return
      }
      if (idleCandidate == ownPkg) {
        return
      }
      if (cachedSettingsPackages.contains(idleCandidate)) {
        if (sourceEvent == VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED && !triggerClassHint.isNullOrBlank()) {
          lastSettingsClassHint = triggerClassHint
        }
        if (shouldEnforceSettingsPageBlocker(activeState)) {
          inspectAndEnforceBlockedSettingsPage(
            packageName = idleCandidate,
            eventClassHint = triggerClassHint,
            activeState = activeState,
            session = sessionSnapshot,
            nowMillis = nowMillis,
          )
        }
        return
      }
      if (!isTransientOverlayPackage(idleCandidate)) {
        lastSettingsClassHint = null
      }
      if (!isGuardedExemptUtility(idleCandidate)) {
        if (
          cachedPrefs.autoBlockNewInstallsEnabled &&
            app.expansionStore.isPackageQuarantined(idleCandidate)
        ) {
          showBlockedAppPopupOverlay(
            packageName = idleCandidate,
            listName = "New-Install Quarantine",
            reasonSubtitle =
              "Newly installed app quarantined until reviewed in Security Audit.",
            showDrawerButton = false,
            activeState = activeState,
            session = sessionSnapshot,
            nowMillis = nowMillis,
          )
          return
        }
        if (
          ContentFilterInspector.mayApplyToPackage(
            packageName = idleCandidate,
            rules = cachedContentFilterRules,
            isLockActive = false,
            activeListId = null,
          )
        ) {
          val contentMatch =
            ContentFilterInspector.inspectActiveWindow(
              packageName = idleCandidate,
              rootNode = findBestRootNodeForPackage(idleCandidate),
              rules = cachedContentFilterRules,
              isLockActive = false,
              activeListId = null,
            )
          if (contentMatch != null) {
            enforceContentFilterMatch(
              packageName = idleCandidate,
              matchDetail = contentMatch.detail,
              activeState = activeState,
              session = sessionSnapshot,
              nowMillis = nowMillis,
            )
          }
        }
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
    if (!isInteractiveAndUnlockedLocal) {
      return
    }

    val candidatePackage =
      resolveActiveAppPackage(
        triggerPackageHint = triggerPackageHint,
        isWindowsChangedNoise = isWindowsChangedNoise,
      ) ?: return

    val enteredNewForeground =
      updateForegroundUsageTracking(candidatePackage, nowMillis, nowElapsedCheck, activeState)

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

    if (cachedSettingsPackages.contains(candidatePackage)) {
      if (sourceEvent == VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED && !triggerClassHint.isNullOrBlank()) {
        lastSettingsClassHint = triggerClassHint
      }
    } else if (!isTransientOverlayPackage(candidatePackage) && candidatePackage != this.packageName) {
      lastSettingsClassHint = null
    }

    val isGuardedSettingsPackage =
      cachedPrefs.guardAndroidSettings && cachedSettingsPackages.contains(candidatePackage)

    if (!isGuardedSettingsPackage) {
      // Check quarantine before allowing a newly installed app (#19)
      if (
        candidatePackage != this.packageName &&
          !isGuardedExemptUtility(candidatePackage) &&
          cachedPrefs.autoBlockNewInstallsEnabled &&
          app.expansionStore.isPackageQuarantined(candidatePackage)
      ) {
        showBlockedAppPopupOverlay(
          packageName = candidatePackage,
          listName = "New-Install Quarantine",
          reasonSubtitle =
            "Newly installed app quarantined until reviewed in Security Audit.",
          showDrawerButton = !activeState.isBlocklistMode,
          activeState = activeState,
          session = sessionSnapshot,
          nowMillis = nowMillis,
        )
        return
      }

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
      val packageAllowedByList =
        if (activeState.isBlocklistMode) {
          !scopePackages.contains(candidatePackage)
        } else {
          scopePackages.contains(candidatePackage)
        }

      if (!packageAllowedByList) {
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
      }

      if (packageAllowedByList) {
        val activeList = activeState.activeListId?.let { id -> cachedAppLists.firstOrNull { it.id == id } }
        if (
          activeList != null &&
            !activeList.isBlocklistMode &&
            scopePackages.contains(candidatePackage) &&
            !isGuardedExemptUtility(candidatePackage) &&
            candidatePackage != this.packageName
        ) {
          val dayKey =
            UsageBudgetEvaluator.budgetDayKey(nowMillis, cachedPrefs.dailyBudgetResetHour)
          val usageRecord = app.expansionStore.getDailyAppUsage(candidatePackage, dayKey)
          val pauseUntil = app.expansionStore.getPauseSessionGrantUntil(candidatePackage)
          val sessionElapsedMs =
            if (trackedForegroundPackage == candidatePackage && trackedSessionStartElapsedMs > 0L) {
              (nowElapsedCheck - trackedSessionStartElapsedMs).coerceAtLeast(0L)
            } else {
              0L
            }
          val budgetEval =
            UsageBudgetEvaluator.evaluatePackageForList(
              packageName = candidatePackage,
              list = activeList,
              isPackageInList = true,
              usageTodayMillis = usageRecord?.usedMillis ?: 0L,
              usageRecord = usageRecord,
              launchLimitsFeatureEnabled = cachedPrefs.dailyLaunchLimitsFeatureEnabled,
              nowMillis = nowMillis,
              pauseGrantedUntilMillis = pauseUntil,
              currentSessionLaunchDurationMillis = sessionElapsedMs,
            )
          if (budgetEval.isBlockedNow) {
            val reason =
              when {
                budgetEval.isBudgetExceeded ->
                  "Daily limit reached (${budgetEval.usedMinutesToday}m / ${budgetEval.budgetMinutes}m)"
                budgetEval.isLaunchLimitExceeded ->
                  "Daily open limit reached (${budgetEval.launchesToday} / ${budgetEval.launchLimit} opens)"
                else ->
                  "Single-session time limit reached (${activeList.maxMinutesPerLaunch}m max)"
              }
            when (activeList.resolvedBudgetAction()) {
              BudgetExceededAction.RETURN_HOME -> {
                ScreenLockController.performFeedback(this, cachedPrefs.hapticFeedbackMode)
                returnBlockedAppToHomeScreen()
              }
              BudgetExceededAction.PAUSE_PROMPT -> {
                launchPausePrompt(candidatePackage, activeList.id)
              }
              BudgetExceededAction.BLOCKLIST -> {
                showBlockedAppPopupOverlay(
                  packageName = candidatePackage,
                  listName = activeList.name,
                  reasonSubtitle = reason,
                  showDrawerButton = !activeState.isBlocklistMode,
                  activeState = activeState,
                  session = sessionSnapshot,
                  nowMillis = nowMillis,
                )
              }
            }
            return
          }
          if (budgetEval.isPauseRequired) {
            launchPausePrompt(candidatePackage, activeList.id)
            return
          }
          if (
            enteredNewForeground &&
              (usageRecord == null || nowMillis - usageRecord.lastLaunchEventMs > 5_000L)
          ) {
            app.expansionStore.recordDailyAppLaunch(candidatePackage, dayKey, nowMillis)
          }
        }

        // Blocked individual Android Settings pages (always or during lock when Settings is allowed)
        if (
          cachedSettingsPackages.contains(candidatePackage) &&
            shouldEnforceSettingsPageBlocker(activeState)
        ) {
          inspectAndEnforceBlockedSettingsPage(
            packageName = candidatePackage,
            eventClassHint = triggerClassHint,
            activeState = activeState,
            session = sessionSnapshot,
            nowMillis = nowMillis,
          )
          return
        }

        // Offline feed, domain & keyword blocking (#17 & #18) inside allowed apps
        if (
          candidatePackage != this.packageName &&
            !isGuardedExemptUtility(candidatePackage) &&
            ContentFilterInspector.mayApplyToPackage(
              packageName = candidatePackage,
              rules = cachedContentFilterRules,
              isLockActive = true,
              activeListId = activeState.activeListId,
            )
        ) {
          val contentMatch =
            ContentFilterInspector.inspectActiveWindow(
              packageName = candidatePackage,
              rootNode = findBestRootNodeForPackage(candidatePackage),
              rules = cachedContentFilterRules,
              isLockActive = true,
              activeListId = activeState.activeListId,
            )
          if (contentMatch != null) {
            enforceContentFilterMatch(
              packageName = candidatePackage,
              matchDetail = contentMatch.detail,
              activeState = activeState,
              session = sessionSnapshot,
              nowMillis = nowMillis,
            )
          }
        }
        return
      } else if (!activeState.isBlocklistMode) {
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

    val isHomePackage = cachedHomePackages.contains(candidatePackage)
    val enforcementAction =
      if (isGuardedSettingsPackage) {
        AllowlistEnforcementAction.LOCK_SCREEN
      } else {
        activeState.resolvedAllowlistAction(cachedPrefs.allowlistEnforcementAction)
      }

    if (
      enforcementAction == AllowlistEnforcementAction.LOCKED_POPUP_AND_DRAWER &&
        !isHomePackage &&
        BlockedAppActivity.isVisible &&
        BlockedAppActivity.currentBlockedPackage == candidatePackage
    ) {
      return
    }
    if (enforcementAction == AllowlistEnforcementAction.OPEN_DRAWER && AllowedLauncherActivity.isDrawerVisible) {
      return
    }

    if (!isLockPending.compareAndSet(false, true)) {
      return
    }
    lastLockTriggerElapsedMs = nowElapsed
    ScreenLockController.performFeedback(this, cachedPrefs.hapticFeedbackMode)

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
    val actionLabel =
      when (enforcementAction) {
        AllowlistEnforcementAction.LOCK_SCREEN -> "Screen Locked"
        AllowlistEnforcementAction.OPEN_DRAWER -> "Opened Allowed Drawer"
        AllowlistEnforcementAction.LOCKED_POPUP_AND_DRAWER ->
          if (isHomePackage) "Opened Allowed Drawer" else "Locked App Popup"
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
        enforcementAction = actionLabel,
        detail = triggerDetail,
        nowMillis = nowMillis,
      )
    }

    when (enforcementAction) {
      AllowlistEnforcementAction.OPEN_DRAWER -> {
        try {
          openAllowedDrawerFromFloatingButton()
        } finally {
          isLockPending.set(false)
        }
      }
      AllowlistEnforcementAction.LOCKED_POPUP_AND_DRAWER -> {
        if (isHomePackage) {
          try {
            openAllowedDrawerFromFloatingButton()
          } finally {
            isLockPending.set(false)
          }
        } else {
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
                    putExtra(BlockedAppActivity.EXTRA_SHOW_DRAWER_BUTTON, true)
                  }
                )
              } finally {
                isLockPending.set(false)
              }
            },
            90L,
          )
        }
      }
      AllowlistEnforcementAction.LOCK_SCREEN -> {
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
    }
  }

  private fun isGuardedExemptUtility(packageName: String): Boolean =
    cachedHomePackages.contains(packageName) ||
      cachedSettingsPackages.contains(packageName) ||
      isTransientOverlayPackage(packageName)

  private fun updateForegroundUsageTracking(
    candidatePackage: String,
    nowMillis: Long,
    nowElapsed: Long,
    activeState: com.example.domain.ActiveLockState,
  ): Boolean {
    val app = application as VaultLockApp
    val prevPkg = trackedForegroundPackage
    if (prevPkg != null && prevPkg != candidatePackage) {
      val delta = (nowElapsed - lastUsageFlushElapsedMs).coerceIn(0L, 600_000L)
      if (delta > 0L && prevPkg != this.packageName && !isGuardedExemptUtility(prevPkg)) {
        val dayKey = UsageBudgetEvaluator.budgetDayKey(nowMillis, cachedPrefs.dailyBudgetResetHour)
        app.expansionStore.incrementDailyAppUsedMillis(prevPkg, dayKey, delta)
      }
      trackedForegroundPackage = candidatePackage
      trackedSessionStartElapsedMs = nowElapsed
      lastUsageFlushElapsedMs = nowElapsed
      return true
    } else if (prevPkg == null) {
      trackedForegroundPackage = candidatePackage
      trackedSessionStartElapsedMs = nowElapsed
      lastUsageFlushElapsedMs = nowElapsed
      return true
    } else {
      val delta = (nowElapsed - lastUsageFlushElapsedMs).coerceIn(0L, 600_000L)
      if (delta >= 10_000L && candidatePackage != this.packageName && !isGuardedExemptUtility(candidatePackage)) {
        val dayKey = UsageBudgetEvaluator.budgetDayKey(nowMillis, cachedPrefs.dailyBudgetResetHour)
        app.expansionStore.incrementDailyAppUsedMillis(candidatePackage, dayKey, delta)
        lastUsageFlushElapsedMs = nowElapsed
      }
      return false
    }
  }

  private fun launchPausePrompt(packageName: String, listId: Long) {
    val nowElapsed = SystemClock.elapsedRealtime()
    if (PausePromptActivity.isVisible) return
    if (packageName == lastBlockedPopupPackage && nowElapsed - lastBlockedPopupElapsedMs < 900L) {
      return
    }
    lastBlockedPopupPackage = packageName
    lastBlockedPopupElapsedMs = nowElapsed
    ScreenLockController.performFeedback(this, cachedPrefs.hapticFeedbackMode)
    performHomeAction()
    mainHandler.postDelayed(
      {
        startActivity(
          Intent(this, PausePromptActivity::class.java).apply {
            addFlags(
              Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(PausePromptActivity.EXTRA_PACKAGE_NAME, packageName)
            putExtra(PausePromptActivity.EXTRA_LIST_ID, listId)
          }
        )
      },
      90L,
    )
  }

  private fun enforceContentFilterMatch(
    packageName: String,
    matchDetail: String,
    activeState: com.example.domain.ActiveLockState,
    session: LockSessionEntity?,
    nowMillis: Long,
  ) {
    val nowElapsed = SystemClock.elapsedRealtime()
    if (
      BlockedAppActivity.isVisible &&
        BlockedAppActivity.currentBlockedPackage == packageName
    ) {
      return
    }
    if (packageName == lastBlockedPopupPackage && nowElapsed - lastBlockedPopupElapsedMs < 1_000L) {
      return
    }
    lastBlockedPopupPackage = packageName
    lastBlockedPopupElapsedMs = nowElapsed
    ScreenLockController.performFeedback(this, cachedPrefs.hapticFeedbackMode)
    val repo = (application as VaultLockApp).repository
    val label = resolveTriggerAppLabel(packageName)
    serviceScope?.launch {
      repo.recordBlockedAttempt(nowMillis)
      repo.recordLockLogTrigger(
        activeState = activeState,
        lockSession = session,
        triggerKind = VaultLockRepository.LOG_TRIGGER_BLOCKED_POPUP,
        sourceEvent = VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED,
        triggerPackage = packageName,
        triggerAppLabel = label,
        enforcementAction = "Content Filter Blocked",
        detail = matchDetail,
        nowMillis = nowMillis,
      )
    }
    performGlobalAction(GLOBAL_ACTION_BACK)
    mainHandler.postDelayed(
      {
        startActivity(
          Intent(this, BlockedAppActivity::class.java).apply {
            addFlags(
              Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(BlockedAppActivity.EXTRA_BLOCKED_PACKAGE, packageName)
            putExtra(BlockedAppActivity.EXTRA_LIST_NAME, activeState.activeListName.orEmpty())
            putExtra(BlockedAppActivity.EXTRA_REASON_SUBTITLE, matchDetail)
            putExtra(BlockedAppActivity.EXTRA_SHOW_DRAWER_BUTTON, false)
          }
        )
      },
      90L,
    )
  }

  private fun shouldEnforceSettingsPageBlocker(
    activeState: com.example.domain.ActiveLockState,
  ): Boolean {
    if (!cachedPrefs.settingsPageBlockerEnabled) return false
    if (cachedBlockedSettingsPages.none { it.enabled }) return false
    return when (cachedPrefs.settingsPageBlockerScope) {
      SettingsPageBlockerScope.ALWAYS -> true
      SettingsPageBlockerScope.DURING_LOCK -> activeState.isAnyLockActive
    }
  }

  private fun inspectAndEnforceBlockedSettingsPage(
    packageName: String,
    eventClassHint: String?,
    activeState: com.example.domain.ActiveLockState,
    session: LockSessionEntity?,
    nowMillis: Long,
  ): Boolean {
    if (BlockedAppActivity.isVisible && BlockedAppActivity.currentBlockedPackage == packageName) {
      return false
    }
    val root = findBestRootNodeForPackage(packageName) ?: return false
    val match =
      SettingsPageMatcher.inspectSettingsWindow(
        rootNode = root,
        eventClassName = eventClassHint,
        lastActivityClassName = lastSettingsClassHint,
        rules = cachedBlockedSettingsPages,
      ) ?: return false

    val nowElapsed = SystemClock.elapsedRealtime()
    if (
      match.rule.id == lastBlockedSettingsRuleId &&
        nowElapsed - lastBlockedSettingsElapsedMs < 900L
    ) {
      return true
    }
    lastBlockedSettingsRuleId = match.rule.id
    lastBlockedSettingsElapsedMs = nowElapsed
    lastBlockedPopupPackage = packageName
    lastBlockedPopupElapsedMs = nowElapsed
    lastSettingsClassHint = null

    ScreenLockController.performFeedback(this, cachedPrefs.hapticFeedbackMode)
    val app = application as VaultLockApp
    val repo = app.repository
    val reasonSubtitle = "Blocked Settings Page: ${match.rule.title}"
    serviceScope?.launch {
      repo.recordBlockedAttempt(nowMillis)
      repo.recordLockLogTrigger(
        activeState = activeState,
        lockSession = session,
        triggerKind = VaultLockRepository.LOG_TRIGGER_SETTINGS_GUARD,
        sourceEvent = VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED,
        triggerPackage = packageName,
        triggerAppLabel = "System Settings",
        enforcementAction = "Settings Page Blocked",
        detail = "$reasonSubtitle (${match.matchedReason})",
        nowMillis = nowMillis,
      )
      app.expansionStore.recordSecurityAuditEvent(
        severity = SecurityAuditSeverity.ALERT,
        summary = reasonSubtitle,
        detail = match.matchedReason,
        occurredAtMillis = nowMillis,
      )
    }
    performGlobalAction(GLOBAL_ACTION_BACK)
    mainHandler.postDelayed(
      {
        startActivity(
          Intent(this, BlockedAppActivity::class.java).apply {
            addFlags(
              Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(BlockedAppActivity.EXTRA_BLOCKED_PACKAGE, packageName)
            putExtra(BlockedAppActivity.EXTRA_LIST_NAME, "Settings Page Blocker")
            putExtra(BlockedAppActivity.EXTRA_REASON_SUBTITLE, reasonSubtitle)
            putExtra(BlockedAppActivity.EXTRA_SHOW_DRAWER_BUTTON, false)
            putExtra(BlockedAppActivity.EXTRA_IS_SETTINGS_PAGE_BLOCK, true)
          }
        )
      },
      90L,
    )
    return true
  }

  private fun showBlockedAppPopupOverlay(
    packageName: String,
    listName: String?,
    reasonSubtitle: String,
    showDrawerButton: Boolean,
    activeState: com.example.domain.ActiveLockState,
    session: LockSessionEntity?,
    nowMillis: Long,
  ) {
    val nowElapsed = SystemClock.elapsedRealtime()
    if (BlockedAppActivity.isVisible && BlockedAppActivity.currentBlockedPackage == packageName) {
      return
    }
    if (packageName == lastBlockedPopupPackage && nowElapsed - lastBlockedPopupElapsedMs < 900L) {
      return
    }
    lastBlockedPopupPackage = packageName
    lastBlockedPopupElapsedMs = nowElapsed
    ScreenLockController.performFeedback(this, cachedPrefs.hapticFeedbackMode)
    val repo = (application as VaultLockApp).repository
    val label = resolveTriggerAppLabel(packageName)
    serviceScope?.launch {
      repo.recordBlockedAttempt(nowMillis)
      repo.recordLockLogTrigger(
        activeState = activeState,
        lockSession = session,
        triggerKind = VaultLockRepository.LOG_TRIGGER_BLOCKED_POPUP,
        sourceEvent = VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED,
        triggerPackage = packageName,
        triggerAppLabel = label,
        enforcementAction = "Blocked Popup Shown",
        detail = reasonSubtitle,
        nowMillis = nowMillis,
      )
    }
    performHomeAction()
    mainHandler.postDelayed(
      {
        startActivity(
          Intent(this, BlockedAppActivity::class.java).apply {
            addFlags(
              Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(BlockedAppActivity.EXTRA_BLOCKED_PACKAGE, packageName)
            putExtra(BlockedAppActivity.EXTRA_LIST_NAME, listName.orEmpty())
            putExtra(BlockedAppActivity.EXTRA_REASON_SUBTITLE, reasonSubtitle)
            putExtra(BlockedAppActivity.EXTRA_SHOW_DRAWER_BUTTON, showDrawerButton)
          }
        )
      },
      90L,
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
        vacationPauseUntilMillis = cachedPrefs.vacationPauseUntilMillis,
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

package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.VaultLockApp
import com.example.data.AllowlistScope
import com.example.data.AllowedAppEntity
import com.example.data.AppFilterMode
import com.example.data.AppListEntity
import com.example.data.DrawerAppConfigEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.InstalledAppInfo
import com.example.data.LockDayStatEntity
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import com.example.data.VaultLockPreferences
import com.example.domain.ActiveLockState
import com.example.domain.AlwaysAllowedPackages
import com.example.domain.AppThemeOption
import com.example.domain.BackupManager
import com.example.domain.DEFAULT_LOCK_DURATION_PRESETS
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.LockEvaluator
import com.example.domain.PermissionStatusHelper
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.SystemStatusSnapshot
import com.example.domain.UsageComparisonReport
import com.example.domain.UsageStatsTracker
import com.example.domain.formatDurationCompact
import com.example.service.LockSessionForegroundService
import com.example.service.ScreenLockController
import com.example.ui.widget.VaultLockWidgetUpdater
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class VaultLockUiState(
  val lockSession: LockSessionEntity? = null,
  val activeLockState: ActiveLockState = ActiveLockState(),
  val activeScheduleIds: Set<Long> = emptySet(),
  val schedules: List<ScheduleEntity> = emptyList(),
  val appLists: List<AppListEntity> = emptyList(),
  val defaultAppList: AppListEntity? = null,
  val lockNowAppList: AppListEntity? = null,
  val lockNowSelectedPackages: Set<String> = emptySet(),
  val allowedPackagesByScope: Map<String, Set<String>> = emptyMap(),
  val lockNowAllowedPackages: Set<String> = emptySet(),
  val lockNowBlockedPackages: Set<String> = emptySet(),
  val scheduledAllowedPackages: Set<String> = emptySet(),
  val scheduledBlockedPackages: Set<String> = emptySet(),
  val alwaysAllowedPackages: Set<String> = emptySet(),
  val installedApps: List<InstalledAppInfo> = emptyList(),
  val isLoadingApps: Boolean = true,
  val selectedDurationMinutes: Int = 30,
  val preLockCountdownSeconds: Int? = null,
  val preferences: VaultLockPreferences = VaultLockPreferences(),
  val preferencesLoaded: Boolean = false,
  val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
  val drawerFolders: List<DrawerFolderEntity> = emptyList(),
  val drawerAppConfigs: Map<String, DrawerAppConfigEntity> = emptyMap(),
  val lockDayStats: List<LockDayStatEntity> = emptyList(),
  val usageComparisonReport: UsageComparisonReport = UsageComparisonReport(),
  val appUsageMillisByPackage: Map<String, Long> = emptyMap(),
  val isLoadingUsageStats: Boolean = false,
)

private data class FilterState(
  val selectedDurationMinutes: Int = 30,
)

class VaultLockViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as VaultLockApp
  private val repo = app.repository
  private val appsRepo = app.installedAppsRepository

  private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
  private val isLoadingAppsFlow = MutableStateFlow(true)
  private val alwaysAllowedFlow = MutableStateFlow<Set<String>>(emptySet())
  private val systemStatusFlow = MutableStateFlow(PermissionStatusHelper.inspect(application))
  private val filterStateFlow = MutableStateFlow(FilterState())
  private val boundaryClockFlow = MutableStateFlow(System.currentTimeMillis())
  private val preLockCountdownFlow = MutableStateFlow<Int?>(null)
  private val usageReportFlow = MutableStateFlow(UsageComparisonReport())
  private val appUsageMillisFlow = MutableStateFlow<Map<String, Long>>(emptyMap())
  private val isLoadingUsageFlow = MutableStateFlow(false)
  private val usageRangeDaysFlow = MutableStateFlow(7)
  private var preLockCountdownJob: Job? = null

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val messages = _messages.asSharedFlow()

  private val coreDataFlow =
    combine(
      boundaryClockFlow,
      repo.observeLockSession(),
      repo.observeSchedules(),
      repo.observeAppLists(),
      repo.observeAllAllowedApps(),
      repo.preferencesFlow,
    ) { values ->
      val now = values[0] as Long
      val session = values[1] as LockSessionEntity?
      @Suppress("UNCHECKED_CAST")
      val schedules = values[2] as List<ScheduleEntity>
      @Suppress("UNCHECKED_CAST")
      val appLists = values[3] as List<AppListEntity>
      @Suppress("UNCHECKED_CAST")
      val allAllowedRows = values[4] as List<AllowedAppEntity>
      val prefs = values[5] as VaultLockPreferences

      val allowedByScope =
        allAllowedRows
          .groupBy({ it.scope }, { it.packageName })
          .mapValues { (_, pkgs) -> pkgs.toSet() }

      val activeState =
        LockEvaluator.evaluateActiveLock(
          lockSession = session,
          schedules = schedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = appLists,
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
        )
      val cal = Calendar.getInstance().apply { timeInMillis = now }
      val activeSchedIds =
        schedules.asSequence().filter { LockEvaluator.isScheduleActiveAt(it, cal) }.map { it.id }.toSet()

      CoreDataSnapshot(
        session = session,
        activeLockState = activeState,
        activeScheduleIds = activeSchedIds,
        schedules = schedules,
        appLists = appLists,
        allowedByScope = allowedByScope,
        prefs = prefs,
      )
    }

  private val drawerDataFlow =
    combine(
      repo.observeDrawerFolders(),
      repo.observeDrawerAppConfigs(),
      repo.observeLockDayStats(),
    ) { folders, configs, dayStats ->
      Triple(folders, configs.associateBy { it.packageName }, dayStats)
    }

  private val auxUiFlow =
    combine(
      installedAppsFlow,
      isLoadingAppsFlow,
      alwaysAllowedFlow,
      systemStatusFlow,
      filterStateFlow,
      preLockCountdownFlow,
    ) { values ->
      @Suppress("UNCHECKED_CAST")
      val apps = values[0] as List<InstalledAppInfo>
      val loadingApps = values[1] as Boolean
      @Suppress("UNCHECKED_CAST")
      val alwaysAllowed = values[2] as Set<String>
      val sysStatus = values[3] as SystemStatusSnapshot
      val filter = values[4] as FilterState
      val countdown = values[5] as Int?
      AuxUiSnapshot(apps, loadingApps, alwaysAllowed, sysStatus, filter, countdown)
    }

  private val statsFlow =
    combine(usageReportFlow, appUsageMillisFlow, isLoadingUsageFlow) { report, pkgUsage, loading ->
      Triple(report, pkgUsage, loading)
    }

  val uiState: StateFlow<VaultLockUiState> =
    combine(
      coreDataFlow,
      auxUiFlow,
      drawerDataFlow,
      statsFlow,
    ) { core, aux, drawer, stats ->
      val lockNowAllowed = core.allowedByScope[AllowlistScope.LOCK_NOW.storageKey].orEmpty()
      val lockNowBlocked = core.allowedByScope[AllowlistScope.LOCK_NOW_BLOCKED.storageKey].orEmpty()
      val scheduledAllowed = core.allowedByScope[AllowlistScope.SCHEDULED.storageKey].orEmpty()
      val scheduledBlocked = core.allowedByScope[AllowlistScope.SCHEDULED_BLOCKED.storageKey].orEmpty()

      val defaultList =
        core.prefs.defaultAppListId?.let { defId -> core.appLists.firstOrNull { it.id == defId } }
      val lockNowList = repo.resolveLockNowList(core.prefs, core.appLists)
      val lockNowSelected =
        if (lockNowList != null) {
          core.allowedByScope[AllowlistScope.listScopeKey(lockNowList.id)].orEmpty()
        } else if (core.prefs.lockNowFilterMode == AppFilterMode.BLOCKLIST) {
          lockNowBlocked
        } else {
          lockNowAllowed
        }

      VaultLockUiState(
        lockSession = core.session,
        activeLockState = core.activeLockState,
        activeScheduleIds = core.activeScheduleIds,
        schedules = core.schedules,
        appLists = core.appLists,
        defaultAppList = defaultList,
        lockNowAppList = lockNowList,
        lockNowSelectedPackages = lockNowSelected,
        allowedPackagesByScope = core.allowedByScope,
        lockNowAllowedPackages = lockNowAllowed,
        lockNowBlockedPackages = lockNowBlocked,
        scheduledAllowedPackages = scheduledAllowed,
        scheduledBlockedPackages = scheduledBlocked,
        alwaysAllowedPackages = aux.alwaysAllowed,
        installedApps = aux.apps,
        isLoadingApps = aux.loadingApps,
        selectedDurationMinutes = aux.filter.selectedDurationMinutes,
        preLockCountdownSeconds = aux.preLockCountdownSeconds,
        preferences = core.prefs,
        preferencesLoaded = true,
        systemStatus = aux.sysStatus,
        drawerFolders = drawer.first,
        drawerAppConfigs = drawer.second,
        lockDayStats = drawer.third,
        usageComparisonReport = stats.first,
        appUsageMillisByPackage = stats.second,
        isLoadingUsageStats = stats.third,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = VaultLockUiState(),
    )

  init {
    refreshInstalledApps()
    refreshSystemStatus(application)
    viewModelScope.launch {
      repo.preserveUpgradeOnboardingIfNeeded(app)
      val now = System.currentTimeMillis()
      repo.completeExpiredLockNowSessionIfNeeded(now)
      val session = repo.getLockSession()
      val schedules = repo.getEnabledSchedules()
      val appLists = repo.getAppLists()
      val prefs = repo.getPreferences()
      val active =
        LockEvaluator.evaluateActiveLock(
          lockSession = session,
          schedules = schedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = appLists,
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
        )
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = active.isAnyLockActive,
        disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
      )
      if (active.isAnyLockActive) {
        LockSessionForegroundService.ensureRunning(app)
      }
      ScreenLockController.syncScheduleAlarms(app, schedules, prefs.lockAtScheduleStart)
    }
    startBoundaryTicker()
  }

  private fun startBoundaryTicker() {
    viewModelScope.launch {
      while (isActive) {
        val now = System.currentTimeMillis()
        boundaryClockFlow.value = now
        val expiredCleared = repo.completeExpiredLockNowSessionIfNeeded(now)
        val session = if (expiredCleared) null else repo.getLockSession()
        if (expiredCleared) {
          val schedules = repo.getEnabledSchedules()
          val appLists = repo.getAppLists()
          val prefs = repo.getPreferences()
          val active =
            LockEvaluator.evaluateActiveLock(
              lockSession = null,
              schedules = schedules,
              nowMillis = now,
              separateAllowlists = prefs.separateAllowlists,
              lockNowFilterMode = prefs.lockNowFilterMode,
              appLists = appLists,
              lockNowSelectedListId = prefs.lockNowAppListId,
              defaultAppListId = prefs.defaultAppListId,
            )
          ScreenLockController.syncKeyguardBiometricRestriction(
            context = app,
            lockActive = active.isAnyLockActive,
            disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
          )
          VaultLockWidgetUpdater.refreshAllAsync(app)
        }

        val msUntilNextMinute = (60_000L - (now % 60_000L) + 150L).coerceIn(500L, 30_000L)
        val msUntilSessionEnd =
          if (session != null && session.endTimeMillis > now) {
            (session.endTimeMillis - now + 150L).coerceAtLeast(200L)
          } else {
            Long.MAX_VALUE
          }
        delay(minOf(msUntilNextMinute, msUntilSessionEnd))
      }
    }
  }

  private fun refreshBoundaryClock() {
    boundaryClockFlow.value = System.currentTimeMillis()
  }

  fun refreshSystemStatus(context: Context) {
    refreshBoundaryClock()
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val (status, alwaysAllowed) =
        withContext(Dispatchers.Default) {
          PermissionStatusHelper.inspect(context) to
            AlwaysAllowedPackages.resolveAlwaysAllowedPackages(
              context = context,
              includeEmergencyAndKeyboards = prefs.allowEmergencyAndKeyboards,
            )
        }
      systemStatusFlow.value = status
      alwaysAllowedFlow.value = alwaysAllowed
      if (status.isUsageAccessGranted) {
        refreshUsageStats(usageRangeDaysFlow.value)
      } else {
        usageReportFlow.value = UsageComparisonReport(selectedRangeDays = usageRangeDaysFlow.value)
        appUsageMillisFlow.value = emptyMap()
      }
    }
  }

  fun refreshUsageStats(rangeDays: Int = usageRangeDaysFlow.value) {
    usageRangeDaysFlow.value = rangeDays
    viewModelScope.launch {
      isLoadingUsageFlow.value = true
      val prefs = repo.getPreferences()
      val report =
        UsageStatsTracker.loadReport(
          context = app,
          rangeDays = rangeDays,
          preferences = prefs,
          onPersistBaseline = { dailyMs, recordedAt ->
            repo.setUsageBaseline(dailyMs, recordedAt)
          },
        )
      val packageUsage = UsageStatsTracker.loadPackageUsageMillis(context = app, rangeDays = 30)
      usageReportFlow.value = report
      appUsageMillisFlow.value = packageUsage
      isLoadingUsageFlow.value = false
    }
  }

  fun refreshInstalledApps() {
    viewModelScope.launch {
      isLoadingAppsFlow.value = true
      installedAppsFlow.value = appsRepo.loadLaunchableApps()
      isLoadingAppsFlow.value = false
    }
  }

  fun setDurationMinutes(minutes: Int) {
    val maxMinutes =
      if (uiState.value.preferences.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
      else STANDARD_MAX_DURATION_MINUTES
    filterStateFlow.value =
      filterStateFlow.value.copy(selectedDurationMinutes = minutes.coerceIn(1, maxMinutes))
  }

  fun setDisableFaceUnlockWhileLocked(enabled: Boolean) {
    viewModelScope.launch {
      repo.setDisableFaceUnlockWhileLocked(enabled)
      val activeNow = isAnyLockCurrentlyActive()
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = activeNow,
        disableFaceUnlock = enabled,
      )
    }
  }

  fun startLockNowSession() {
    val status = PermissionStatusHelper.inspect(app)
    systemStatusFlow.value = status

    if (!status.canEnforceLock) {
      val reason =
        if (!status.isAccessibilityEnabled) {
          "Enable Allagí Accessibility Service in Setup first."
        } else {
          "Android 8 or lower requires Device Admin enabled to lock the screen."
        }
      _messages.tryEmit(reason)
      return
    }

    if (uiState.value.activeLockState.isLockNowActive) {
      relockScreenNow()
      return
    }

    if (preLockCountdownJob?.isActive == true) {
      return
    }

    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val delaySeconds = prefs.preLockDelaySeconds.coerceIn(0, 60)
      if (delaySeconds <= 0) {
        activateLockNowImmediately()
      } else {
        startPreLockCountdown(delaySeconds)
      }
    }
  }

  private fun startPreLockCountdown(seconds: Int) {
    preLockCountdownJob?.cancel()
    preLockCountdownJob =
      viewModelScope.launch {
        for (remaining in seconds downTo 1) {
          preLockCountdownFlow.value = remaining
          delay(1000L)
        }
        preLockCountdownFlow.value = null
        activateLockNowImmediately()
      }
  }

  fun cancelPreLockCountdown() {
    preLockCountdownJob?.cancel()
    preLockCountdownJob = null
    if (preLockCountdownFlow.value != null) {
      preLockCountdownFlow.value = null
      _messages.tryEmit("Pre-lock countdown cancelled.")
    }
  }

  fun lockImmediatelySkipCountdown() {
    preLockCountdownJob?.cancel()
    preLockCountdownJob = null
    preLockCountdownFlow.value = null
    viewModelScope.launch { activateLockNowImmediately() }
  }

  fun relockScreenNow() {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val locked =
        ScreenLockController.triggerImmediateLock(
          context = app,
          preferDeviceAdmin = prefs.preferDeviceAdminLock,
          disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
          cooldownMillis = prefs.cooldownMillis,
          respectCooldown = false,
        )
      if (!locked) {
        _messages.tryEmit("Screen lock permission needs attention.")
      }
    }
  }

  private suspend fun activateLockNowImmediately() {
    val minutes = filterStateFlow.value.selectedDurationMinutes
    val prefs = repo.getPreferences()
    val maxMinutes =
      if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
      else STANDARD_MAX_DURATION_MINUTES
    repo.startLockNowSession(minutes, maxDurationMinutes = maxMinutes)
    refreshBoundaryClock()
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = true,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    LockSessionForegroundService.ensureRunning(app)
    VaultLockWidgetUpdater.refreshAllAsync(app)
    val locked =
      ScreenLockController.triggerImmediateLock(
        context = app,
        preferDeviceAdmin = prefs.preferDeviceAdminLock,
        disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
        cooldownMillis = prefs.cooldownMillis,
        respectCooldown = false,
      )
    if (!locked) {
      _messages.tryEmit("Session started, but screen lock permission needs attention.")
    }
  }

  fun extendActiveLockNow(additionalMinutes: Int) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val maxMinutes =
        if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
        else STANDARD_MAX_DURATION_MINUTES
      val currentEnd = uiState.value.lockSession?.endTimeMillis ?: 0L
      val updated =
        repo.extendLockNowSession(
          additionalMinutes = additionalMinutes,
          maxDurationMinutes = maxMinutes,
        )
      refreshBoundaryClock()
      VaultLockWidgetUpdater.refreshAllAsync(app)
      if (updated == null) {
        _messages.tryEmit("No active Lock Now session to extend.")
      } else if (updated.endTimeMillis > currentEnd) {
        _messages.tryEmit("Extended lock by +${formatDurationCompact(additionalMinutes)}.")
      } else {
        _messages.tryEmit(
          "Already at maximum lock cap (${formatDurationCompact(maxMinutes)})."
        )
      }
    }
  }

  fun confirmFirstLockAndStartLockNow() {
    viewModelScope.launch {
      repo.setHasConfirmedFirstLockWarning(true)
      startLockNowSession()
    }
  }

  fun markFirstLockConfirmed() {
    viewModelScope.launch {
      repo.setHasConfirmedFirstLockWarning(true)
    }
  }

  fun cancelLockNowSession() {
    viewModelScope.launch { cancelLockNowSessionInternal() }
  }

  fun verifyAndCancelLockNow(password: String?, onResult: (String?) -> Unit) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (prefs.hasDeactivationPassword && !repo.verifyDeactivationPassword(password.orEmpty())) {
        onResult("Incorrect deactivation password.")
        return@launch
      }
      cancelLockNowSessionInternal()
      onResult(null)
    }
  }

  private suspend fun cancelLockNowSessionInternal() {
    repo.clearLockNowSession()
    refreshBoundaryClock()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    val prefs = repo.getPreferences()
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = null,
        schedules = schedules,
        nowMillis = System.currentTimeMillis(),
        separateAllowlists = prefs.separateAllowlists,
        lockNowFilterMode = prefs.lockNowFilterMode,
        appLists = appLists,
        lockNowSelectedListId = prefs.lockNowAppListId,
        defaultAppListId = prefs.defaultAppListId,
      )
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = active.isAnyLockActive,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    if (!active.isAnyLockActive) {
      LockSessionForegroundService.stop(app)
    }
    if (active.activeSchedule == null) {
      ScreenLockController.setDeferredScheduleLockPending(false)
    }
    VaultLockWidgetUpdater.refreshAllAsync(app)
    _messages.tryEmit("Lock Now session ended.")
  }

  fun verifyAndDeactivateAll(password: String?, onResult: (String?) -> Unit) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (prefs.hasDeactivationPassword && !repo.verifyDeactivationPassword(password.orEmpty())) {
        onResult("Incorrect deactivation password.")
        return@launch
      }
      cancelPreLockCountdown()
      ScreenLockController.setDeferredScheduleLockPending(false)
      val enabledSchedules = repo.getEnabledSchedules()
      enabledSchedules.forEach { ScreenLockController.cancelScheduleAlarm(app, it.id) }
      repo.deactivateAllLocksAndSchedules()
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = false,
        disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
      )
      LockSessionForegroundService.stop(app)
      refreshBoundaryClock()
      VaultLockWidgetUpdater.refreshAllAsync(app)
      _messages.tryEmit("All active locks and schedules deactivated.")
      onResult(null)
    }
  }

  fun setOrChangeDeactivationPassword(
    currentPassword: String?,
    newPassword: String,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      if (isAnyLockCurrentlyActive()) {
        onResult("Cannot set or change password while a lock or active schedule is running.")
        return@launch
      }
      val prefs = repo.getPreferences()
      if (prefs.hasDeactivationPassword && !repo.verifyDeactivationPassword(currentPassword.orEmpty())) {
        onResult("Current password is incorrect.")
        return@launch
      }
      if (newPassword.length < 4) {
        onResult("Password must be at least 4 characters.")
        return@launch
      }
      repo.setDeactivationPassword(newPassword)
      _messages.tryEmit(
        if (prefs.hasDeactivationPassword) "Deactivation password updated."
        else "Deactivation password enabled."
      )
      onResult(null)
    }
  }

  fun disableDeactivationPassword(currentPassword: String, onResult: (String?) -> Unit) {
    viewModelScope.launch {
      if (isAnyLockCurrentlyActive()) {
        onResult("Cannot turn off password while a lock or active schedule is running.")
        return@launch
      }
      if (!repo.verifyDeactivationPassword(currentPassword)) {
        onResult("Incorrect password.")
        return@launch
      }
      repo.clearDeactivationPassword()
      _messages.tryEmit("Deactivation password turned off.")
      onResult(null)
    }
  }

  fun verifyPassword(candidate: String, onResult: (Boolean) -> Unit) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val ok = !prefs.hasDeactivationPassword || repo.verifyDeactivationPassword(candidate)
      onResult(ok)
    }
  }

  private suspend fun isAnyLockCurrentlyActive(): Boolean {
    val now = System.currentTimeMillis()
    val session = repo.getLockSession()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    val prefs = repo.getPreferences()
    return LockEvaluator.evaluateActiveLock(
      lockSession = session,
      schedules = schedules,
      nowMillis = now,
      separateAllowlists = prefs.separateAllowlists,
      lockNowFilterMode = prefs.lockNowFilterMode,
      appLists = appLists,
      lockNowSelectedListId = prefs.lockNowAppListId,
      defaultAppListId = prefs.defaultAppListId,
    ).isAnyLockActive
  }

  fun createAppList(
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean,
    assignToLockNow: Boolean = false,
    onCreated: ((Long) -> Unit)? = null,
  ) {
    viewModelScope.launch {
      val cleanName = name.trim().ifBlank { if (isBlocklistMode) "Blocklist" else "Allowlist" }
      val newId =
        repo.createAppList(
          name = cleanName,
          isBlocklistMode = isBlocklistMode,
          packages = packages,
          setAsDefault = setAsDefault,
        )
      val prefs = repo.getPreferences()
      if (assignToLockNow || prefs.lockNowAppListId == null) {
        repo.setLockNowAppListId(newId)
      }
      _messages.tryEmit("Created \"$cleanName\".")
      onCreated?.invoke(newId)
    }
  }

  fun verifyAndUpdateAppList(
    listId: Long,
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean?,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val activeState =
        LockEvaluator.evaluateActiveLock(
          lockSession = repo.getLockSession(),
          schedules = repo.getEnabledSchedules(),
          nowMillis = System.currentTimeMillis(),
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = repo.getAppLists(),
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
        )
      if (activeState.isAnyLockActive &&
        activeState.activeListId == listId &&
        prefs.hasDeactivationPassword &&
        !repo.verifyDeactivationPassword(password.orEmpty())
      ) {
        onResult("Incorrect deactivation password.")
        return@launch
      }
      val cleanName = name.trim().ifBlank { if (isBlocklistMode) "Blocklist" else "Allowlist" }
      repo.updateAppList(
        id = listId,
        name = cleanName,
        isBlocklistMode = isBlocklistMode,
        packages = packages,
        setAsDefault = setAsDefault,
      )
      _messages.tryEmit("Updated \"$cleanName\".")
      onResult(null)
    }
  }

  fun verifyAndDeleteAppList(
    listId: Long,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val activeState =
        LockEvaluator.evaluateActiveLock(
          lockSession = repo.getLockSession(),
          schedules = repo.getEnabledSchedules(),
          nowMillis = System.currentTimeMillis(),
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = repo.getAppLists(),
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
        )
      if (activeState.isAnyLockActive &&
        activeState.activeListId == listId &&
        prefs.hasDeactivationPassword &&
        !repo.verifyDeactivationPassword(password.orEmpty())
      ) {
        onResult("Incorrect deactivation password.")
        return@launch
      }
      repo.deleteAppList(listId)
      _messages.tryEmit("List deleted.")
      onResult(null)
    }
  }

  fun setDefaultAppListId(listId: Long?) {
    viewModelScope.launch {
      repo.setDefaultAppListId(listId)
      if (listId != null) {
        val listName = repo.getAppListById(listId)?.name
        _messages.tryEmit(if (listName != null) "Default list set to \"$listName\"." else "Default list updated.")
      } else {
        _messages.tryEmit("Default list cleared.")
      }
    }
  }

  fun setLockNowAppListId(listId: Long?) {
    viewModelScope.launch {
      repo.setLockNowAppListId(listId)
    }
  }

  fun saveSchedule(schedule: ScheduleEntity, copyCurrentAllowlist: Boolean = false) {
    viewModelScope.launch { saveScheduleInternal(schedule, copyCurrentAllowlist) }
  }

  fun verifyAndSaveSchedule(
    schedule: ScheduleEntity,
    password: String?,
    copyCurrentAllowlist: Boolean = false,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val existing = if (schedule.id != 0L) repo.getScheduleById(schedule.id) else null
      val isEditingActive =
        existing != null &&
          LockEvaluator.isScheduleActiveAt(existing, Calendar.getInstance())
      val prefs = repo.getPreferences()
      if (isEditingActive && prefs.hasDeactivationPassword) {
        if (!repo.verifyDeactivationPassword(password.orEmpty())) {
          onResult("Incorrect deactivation password.")
          return@launch
        }
      }
      saveScheduleInternal(schedule, copyCurrentAllowlist)
      onResult(null)
    }
  }

  private suspend fun saveScheduleInternal(
    schedule: ScheduleEntity,
    copyCurrentAllowlist: Boolean,
  ) {
    val resolvedList = schedule.appListId?.let { repo.getAppListById(it) }
    val normalizedSchedule =
      if (resolvedList != null) {
        schedule.copy(
          useCustomAllowlist = false,
          isBlocklistMode = resolvedList.isBlocklistMode,
        )
      } else {
        schedule
      }
    val savedId = repo.upsertSchedule(normalizedSchedule)
    val prefs = repo.getPreferences()
    if (normalizedSchedule.useCustomAllowlist && copyCurrentAllowlist) {
      val targetKey =
        if (normalizedSchedule.isBlocklistMode) AllowlistScope.scheduleBlockedScopeKey(savedId)
        else AllowlistScope.scheduleScopeKey(savedId)
      if (repo.getAllowedPackages(targetKey).isEmpty()) {
        val sourceKey =
          when {
            normalizedSchedule.isBlocklistMode && prefs.separateAllowlists ->
              AllowlistScope.SCHEDULED_BLOCKED.storageKey
            normalizedSchedule.isBlocklistMode -> AllowlistScope.LOCK_NOW_BLOCKED.storageKey
            prefs.separateAllowlists -> AllowlistScope.SCHEDULED.storageKey
            else -> AllowlistScope.LOCK_NOW.storageKey
          }
        repo.copyAllowlist(sourceKey, targetKey)
      }
    }
    refreshBoundaryClock()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    ScreenLockController.syncScheduleAlarms(app, schedules, prefs.lockAtScheduleStart)
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = repo.getLockSession(),
        schedules = schedules,
        nowMillis = System.currentTimeMillis(),
        separateAllowlists = prefs.separateAllowlists,
        lockNowFilterMode = prefs.lockNowFilterMode,
        appLists = appLists,
        lockNowSelectedListId = prefs.lockNowAppListId,
        defaultAppListId = prefs.defaultAppListId,
      )
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = active.isAnyLockActive,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    if (active.isAnyLockActive) {
      LockSessionForegroundService.ensureRunning(app)
    } else {
      LockSessionForegroundService.stop(app)
    }
    val savedSchedule = repo.getScheduleById(savedId) ?: schedule.copy(id = savedId)
    val shouldDeferLock =
      prefs.delayScheduleLockUntilAppCloses &&
        savedSchedule.enabled &&
        active.activeSchedule != null &&
        !active.isLockNowActive &&
        LockEvaluator.isScheduleActiveAt(savedSchedule, Calendar.getInstance()) &&
        ScreenLockController.isMainActivityForeground
    if (shouldDeferLock) {
      ScreenLockController.setDeferredScheduleLockPending(true)
    } else if (active.activeSchedule == null) {
      ScreenLockController.setDeferredScheduleLockPending(false)
    }
    VaultLockWidgetUpdater.refreshAllAsync(app)
    if (shouldDeferLock) {
      _messages.tryEmit("Schedule active — phone will lock once you close Allagí.")
    } else if (schedule.reminderMinutesBefore > 0 && !PermissionStatusHelper.areNotificationsGranted(app)) {
      _messages.tryEmit("Schedule saved. Enable Notifications in Setup to receive reminders.")
    } else {
      _messages.tryEmit("Schedule saved.")
    }
  }

  fun toggleScheduleEnabled(id: Long, enabled: Boolean) {
    viewModelScope.launch { toggleScheduleInternal(id, enabled) }
  }

  fun verifyAndToggleSchedule(
    schedule: ScheduleEntity,
    enabled: Boolean,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val currentlyActive = LockEvaluator.isScheduleActiveAt(schedule, Calendar.getInstance())
      val prefs = repo.getPreferences()
      if (!enabled && currentlyActive && prefs.hasDeactivationPassword) {
        if (!repo.verifyDeactivationPassword(password.orEmpty())) {
          onResult("Incorrect deactivation password.")
          return@launch
        }
      }
      toggleScheduleInternal(schedule.id, enabled)
      onResult(null)
    }
  }

  private suspend fun toggleScheduleInternal(id: Long, enabled: Boolean) {
    repo.setScheduleEnabled(id, enabled)
    refreshBoundaryClock()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    val prefs = repo.getPreferences()
    ScreenLockController.syncScheduleAlarms(app, schedules, prefs.lockAtScheduleStart)
    if (!enabled) {
      ScreenLockController.cancelScheduleAlarm(app, id)
    }
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = repo.getLockSession(),
        schedules = schedules,
        nowMillis = System.currentTimeMillis(),
        separateAllowlists = prefs.separateAllowlists,
        lockNowFilterMode = prefs.lockNowFilterMode,
        appLists = appLists,
        lockNowSelectedListId = prefs.lockNowAppListId,
        defaultAppListId = prefs.defaultAppListId,
      )
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = active.isAnyLockActive,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    if (active.isAnyLockActive) {
      LockSessionForegroundService.ensureRunning(app)
    } else {
      LockSessionForegroundService.stop(app)
    }
    val toggled = repo.getScheduleById(id)
    val shouldDeferLock =
      enabled &&
        prefs.delayScheduleLockUntilAppCloses &&
        toggled != null &&
        active.activeSchedule != null &&
        !active.isLockNowActive &&
        LockEvaluator.isScheduleActiveAt(toggled, Calendar.getInstance()) &&
        ScreenLockController.isMainActivityForeground
    if (shouldDeferLock) {
      ScreenLockController.setDeferredScheduleLockPending(true)
      _messages.tryEmit("Schedule active — phone will lock once you close Allagí.")
    } else if (active.activeSchedule == null) {
      ScreenLockController.setDeferredScheduleLockPending(false)
    }
    VaultLockWidgetUpdater.refreshAllAsync(app)
  }

  fun deleteSchedule(id: Long) {
    viewModelScope.launch { deleteScheduleInternal(id) }
  }

  fun verifyAndDeleteSchedule(
    schedule: ScheduleEntity,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val currentlyActive = LockEvaluator.isScheduleActiveAt(schedule, Calendar.getInstance())
      val prefs = repo.getPreferences()
      if (currentlyActive && prefs.hasDeactivationPassword) {
        if (!repo.verifyDeactivationPassword(password.orEmpty())) {
          onResult("Incorrect deactivation password.")
          return@launch
        }
      }
      deleteScheduleInternal(schedule.id)
      onResult(null)
    }
  }

  private suspend fun deleteScheduleInternal(id: Long) {
    repo.deleteSchedule(id)
    ScreenLockController.cancelScheduleAlarm(app, id)
    refreshBoundaryClock()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    val prefs = repo.getPreferences()
    ScreenLockController.syncScheduleAlarms(app, schedules, prefs.lockAtScheduleStart)
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = repo.getLockSession(),
        schedules = schedules,
        nowMillis = System.currentTimeMillis(),
        separateAllowlists = prefs.separateAllowlists,
        lockNowFilterMode = prefs.lockNowFilterMode,
        appLists = appLists,
        lockNowSelectedListId = prefs.lockNowAppListId,
        defaultAppListId = prefs.defaultAppListId,
      )
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = active.isAnyLockActive,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    if (!active.isAnyLockActive) {
      LockSessionForegroundService.stop(app)
    }
    if (active.activeSchedule == null) {
      ScreenLockController.setDeferredScheduleLockPending(false)
    }
    VaultLockWidgetUpdater.refreshAllAsync(app)
    _messages.tryEmit("Schedule deleted.")
  }

  fun setPreferDeviceAdminLock(enabled: Boolean) {
    viewModelScope.launch { repo.setPreferDeviceAdminLock(enabled) }
  }

  fun setLockAtScheduleStart(enabled: Boolean) {
    viewModelScope.launch {
      repo.setLockAtScheduleStart(enabled)
      val schedules = repo.getEnabledSchedules()
      ScreenLockController.syncScheduleAlarms(app, schedules, enabled)
    }
  }

  fun setDelayScheduleLockUntilAppCloses(enabled: Boolean) {
    viewModelScope.launch {
      repo.setDelayScheduleLockUntilAppCloses(enabled)
      if (!enabled) {
        ScreenLockController.setDeferredScheduleLockPending(false)
      }
    }
  }

  fun setCooldownMillis(millis: Long) {
    viewModelScope.launch { repo.setCooldownMillis(millis) }
  }

  fun setAllowEmergencyAndKeyboards(enabled: Boolean) {
    viewModelScope.launch {
      repo.setAllowEmergencyAndKeyboards(enabled)
      val resolved =
        withContext(Dispatchers.Default) {
          AlwaysAllowedPackages.resolveAlwaysAllowedPackages(app, enabled)
        }
      alwaysAllowedFlow.value = resolved
    }
  }

  fun verifyAndSetAllowEmergencyAndKeyboards(
    enabled: Boolean,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (enabled && isAnyLockCurrentlyActive() && prefs.hasDeactivationPassword) {
        if (!repo.verifyDeactivationPassword(password.orEmpty())) {
          onResult("Incorrect deactivation password.")
          return@launch
        }
      }
      repo.setAllowEmergencyAndKeyboards(enabled)
      val resolved =
        withContext(Dispatchers.Default) {
          AlwaysAllowedPackages.resolveAlwaysAllowedPackages(app, enabled)
        }
      alwaysAllowedFlow.value = resolved
      onResult(null)
    }
  }

  fun setGuardAndroidSettings(enabled: Boolean) {
    viewModelScope.launch { repo.setGuardAndroidSettings(enabled) }
  }

  fun setPreLockDelaySeconds(seconds: Int) {
    viewModelScope.launch { repo.setPreLockDelaySeconds(seconds) }
  }

  fun setWarnZeroAllowedApps(enabled: Boolean) {
    viewModelScope.launch { repo.setWarnZeroAllowedApps(enabled) }
  }

  fun addCustomDurationPreset(minutes: Int) {
    viewModelScope.launch {
      val current = uiState.value.preferences.customDurationPresets
      repo.setCustomDurationPresets(current + minutes)
    }
  }

  fun removeCustomDurationPreset(minutes: Int) {
    viewModelScope.launch {
      val current = uiState.value.preferences.customDurationPresets
      repo.setCustomDurationPresets(current.filterNot { it == minutes })
    }
  }

  fun resetCustomDurationPresets() {
    viewModelScope.launch {
      repo.setCustomDurationPresets(DEFAULT_LOCK_DURATION_PRESETS)
      _messages.tryEmit("Quick lock presets restored to defaults.")
    }
  }

  fun setDrawerSortMode(mode: DrawerSortMode) {
    viewModelScope.launch { repo.setDrawerSortMode(mode) }
  }

  fun createDrawerFolder(name: String) {
    viewModelScope.launch {
      repo.createDrawerFolder(name)
      _messages.tryEmit("Folder created.")
    }
  }

  fun renameDrawerFolder(folderId: Long, name: String) {
    viewModelScope.launch { repo.renameDrawerFolder(folderId, name) }
  }

  fun setDrawerFolderHidden(folderId: Long, hidden: Boolean) {
    viewModelScope.launch { repo.setDrawerFolderHidden(folderId, hidden) }
  }

  fun deleteDrawerFolder(folderId: Long) {
    viewModelScope.launch {
      repo.deleteDrawerFolder(folderId)
      _messages.tryEmit("Folder removed. Apps moved to top level.")
    }
  }

  fun moveDrawerFolder(folderId: Long, delta: Int) {
    viewModelScope.launch {
      repo.setDrawerSortMode(DrawerSortMode.CUSTOM)
      repo.moveDrawerFolder(folderId, delta)
    }
  }

  fun moveTopLevelDrawerItem(orderedTopKeys: List<String>, itemKey: String, delta: Int) {
    viewModelScope.launch {
      repo.setDrawerSortMode(DrawerSortMode.CUSTOM)
      repo.moveTopLevelDrawerItem(orderedTopKeys, itemKey, delta)
    }
  }

  fun setDrawerAppHidden(packageName: String, hidden: Boolean) {
    viewModelScope.launch { repo.setDrawerAppHidden(packageName, hidden) }
  }

  fun setDrawerAppFolder(packageName: String, folderId: Long?) {
    viewModelScope.launch { repo.setDrawerAppFolder(packageName, folderId) }
  }

  fun moveDrawerApp(orderedGroupPackages: List<String>, packageName: String, delta: Int) {
    viewModelScope.launch {
      repo.setDrawerSortMode(DrawerSortMode.CUSTOM)
      repo.moveDrawerApp(orderedGroupPackages, packageName, delta)
    }
  }

  fun setHasSeenTutorialPrompt(seen: Boolean) {
    viewModelScope.launch { repo.setHasSeenTutorialPrompt(seen) }
  }

  fun setHasDismissedNoPasswordNotice(dismissed: Boolean) {
    viewModelScope.launch { repo.setHasDismissedNoPasswordNotice(dismissed) }
  }

  fun markInitialEnforcementConfigured() {
    viewModelScope.launch { repo.setHasConfiguredInitialEnforcement(true) }
  }

  fun saveInitialLockSettings(
    allowEmergencyAndKeyboards: Boolean,
    disableFaceUnlockWhileLocked: Boolean,
    guardAndroidSettings: Boolean,
    lockAtScheduleStart: Boolean,
    delayScheduleLockUntilAppCloses: Boolean,
    warnZeroAllowedApps: Boolean,
    preLockDelaySeconds: Int,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val canSetEmergency =
        !(allowEmergencyAndKeyboards &&
          !prefs.allowEmergencyAndKeyboards &&
          isAnyLockCurrentlyActive() &&
          prefs.hasDeactivationPassword)
      if (canSetEmergency) {
        repo.setAllowEmergencyAndKeyboards(allowEmergencyAndKeyboards)
        alwaysAllowedFlow.value =
          withContext(Dispatchers.Default) {
            AlwaysAllowedPackages.resolveAlwaysAllowedPackages(
              app,
              allowEmergencyAndKeyboards,
            )
          }
      }
      repo.setDisableFaceUnlockWhileLocked(disableFaceUnlockWhileLocked)
      repo.setGuardAndroidSettings(guardAndroidSettings)
      repo.setLockAtScheduleStart(lockAtScheduleStart)
      repo.setDelayScheduleLockUntilAppCloses(delayScheduleLockUntilAppCloses)
      repo.setWarnZeroAllowedApps(warnZeroAllowedApps)
      repo.setPreLockDelaySeconds(preLockDelaySeconds)
      repo.setHasConfiguredInitialEnforcement(true)
      val schedules = repo.getEnabledSchedules()
      ScreenLockController.syncScheduleAlarms(app, schedules, lockAtScheduleStart)
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = isAnyLockCurrentlyActive(),
        disableFaceUnlock = disableFaceUnlockWhileLocked,
      )
      _messages.tryEmit("Lock settings saved.")
    }
  }

  fun setAllowExtendedLockDuration(enabled: Boolean) {
    viewModelScope.launch {
      repo.setAllowExtendedLockDuration(enabled)
      if (!enabled && filterStateFlow.value.selectedDurationMinutes > STANDARD_MAX_DURATION_MINUTES) {
        filterStateFlow.value =
          filterStateFlow.value.copy(selectedDurationMinutes = STANDARD_MAX_DURATION_MINUTES)
      }
    }
  }

  fun setAppTheme(theme: AppThemeOption) {
    viewModelScope.launch {
      repo.setAppTheme(theme)
      repo.setFollowSystemTheme(false)
    }
  }

  fun setFollowSystemTheme(enabled: Boolean) {
    viewModelScope.launch { repo.setFollowSystemTheme(enabled) }
  }

  fun exportBackupToUri(context: Context, uri: Uri) {
    viewModelScope.launch {
      val result =
        withContext(Dispatchers.IO) {
          runCatching {
            val snapshot = repo.exportBackupSnapshot()
            val json = BackupManager.serializeToJson(snapshot)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
              stream.write(json.toByteArray(Charsets.UTF_8))
              stream.flush()
            } ?: error("Could not open backup destination.")
            snapshot
          }
        }
      result
        .onSuccess { snapshot ->
          _messages.tryEmit(
            "Exported ${snapshot.schedules.size} schedules, ${snapshot.appLists.size} lists, ${snapshot.drawerFolders.size} folders & settings."
          )
        }
        .onFailure { err ->
          _messages.tryEmit("Backup export failed: ${err.message ?: "Unknown error"}")
        }
    }
  }

  fun importBackupFromUri(context: Context, uri: Uri) {
    viewModelScope.launch {
      if (isAnyLockCurrentlyActive()) {
        _messages.tryEmit("End any active lock or schedule before importing a backup.")
        return@launch
      }
      val result =
        withContext(Dispatchers.IO) {
          runCatching {
            val rawJson =
              context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
              } ?: error("Could not read selected backup file.")
            val parsed = BackupManager.parseFromJson(rawJson).getOrThrow()
            repo.restoreBackup(parsed)
            parsed
          }
        }
      result
        .onSuccess { restored ->
          refreshBoundaryClock()
          val enabledSchedules = repo.getEnabledSchedules()
          ScreenLockController.syncScheduleAlarms(
            app,
            enabledSchedules,
            restored.preferences.lockAtScheduleStart,
          )
          refreshSystemStatus(app)
          VaultLockWidgetUpdater.refreshAllAsync(app)
          _messages.tryEmit(
            "Imported ${restored.schedules.size} schedules, ${restored.drawerFolders.size} folders & settings."
          )
        }
        .onFailure { err ->
          _messages.tryEmit("Import failed: ${err.message ?: "Invalid backup file"}")
        }
    }
  }

  private data class CoreDataSnapshot(
    val session: LockSessionEntity?,
    val activeLockState: ActiveLockState,
    val activeScheduleIds: Set<Long>,
    val schedules: List<ScheduleEntity>,
    val appLists: List<AppListEntity>,
    val allowedByScope: Map<String, Set<String>>,
    val prefs: VaultLockPreferences,
  )

  private data class AuxUiSnapshot(
    val apps: List<InstalledAppInfo>,
    val loadingApps: Boolean,
    val alwaysAllowed: Set<String>,
    val sysStatus: SystemStatusSnapshot,
    val filter: FilterState,
    val preLockCountdownSeconds: Int?,
  )
}

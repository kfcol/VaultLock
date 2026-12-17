package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.VaultLockApp
import com.example.data.AllowlistScope
import com.example.data.AllowedAppEntity
import com.example.data.AppFilterMode
import com.example.data.AppListEntity
import com.example.data.AppListMode
import com.example.data.BlocklistBlockAction
import com.example.data.BudgetExceededAction
import com.example.data.DrawerAccessMode
import com.example.data.DrawerAppConfigEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.InstalledAppInfo
import com.example.data.LockDayStatEntity
import com.example.data.LockLogSessionWithEvents
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import com.example.data.TimeFormatPreference
import com.example.data.UserPreferencesRepository
import com.example.data.VaultLockPreferences
import com.example.data.VaultLockRepository
import com.example.domain.AccountabilityAttemptLimiter
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.AccountabilitySessionPartner
import com.example.domain.ActiveLockState
import com.example.domain.AlwaysAllowedPackages
import com.example.domain.AppIconManager
import com.example.domain.AppIconPreset
import com.example.domain.AppThemeOption
import com.example.domain.BackupManager
import com.example.domain.CustomThemePalette
import com.example.domain.RequiredPasswordKind
import com.example.domain.DEFAULT_LOCK_DURATION_PRESETS
import com.example.domain.DEFAULT_QUICK_LOCK_DURATION_MINUTES
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.LockEvaluator
import com.example.domain.MAX_ACCOUNTABILITY_PASSWORDS
import com.example.domain.MAX_SCHEDULE_EXTRA_DAYS
import com.example.domain.PermissionStatusHelper
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.SystemStatusSnapshot
import com.example.domain.UsageComparisonReport
import com.example.domain.UsageComparisonStatus
import com.example.domain.UsageStatsTracker
import com.example.domain.formatDurationCompact
import com.example.service.LockSessionForegroundService
import com.example.service.NotificationMuteController
import com.example.service.ScreenLockController
import com.example.service.VaultLockAccessibilityService
import com.example.ui.widget.VaultLockWidgetUpdater
import com.example.ui.widget.WidgetConfigStore
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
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
  val selectedDurationMinutes: Int = DEFAULT_QUICK_LOCK_DURATION_MINUTES,
  val preLockCountdownSeconds: Int? = null,
  val preferences: VaultLockPreferences = VaultLockPreferences(),
  val preferencesLoaded: Boolean = false,
  val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
  val drawerFolders: List<DrawerFolderEntity> = emptyList(),
  val drawerAppConfigs: Map<String, DrawerAppConfigEntity> = emptyMap(),
  val drawerFoldersByListId: Map<Long, List<DrawerFolderEntity>> = emptyMap(),
  val drawerAppConfigsByListId: Map<Long, Map<String, DrawerAppConfigEntity>> = emptyMap(),
  val lockDayStats: List<LockDayStatEntity> = emptyList(),
  val usageComparisonReport: UsageComparisonReport = UsageComparisonReport(),
  val appUsageMillisByPackage: Map<String, Long> = emptyMap(),
  val isLoadingUsageStats: Boolean = false,
  val lockLogSessions: List<LockLogSessionWithEvents> = emptyList(),
)

private data class FilterState(
  val selectedDurationMinutes: Int = DEFAULT_QUICK_LOCK_DURATION_MINUTES,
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
  private var usageStatsJob: Job? = null
  private var lastUsageRefreshElapsedMs: Long = 0L
  private var lastUsageRefreshRangeDays: Int = -1

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val messages = _messages.asSharedFlow()

  private val _activeLauncherIcon =
    MutableStateFlow(AppIconManager.getCurrentlyActivePreset(application))
  val activeLauncherIcon: StateFlow<AppIconPreset> = _activeLauncherIcon

  private val _iconRestartPromptPreset = MutableStateFlow<AppIconPreset?>(null)
  val iconRestartPromptPreset: StateFlow<AppIconPreset?> = _iconRestartPromptPreset

  fun notifySettingsSaved() {
    _messages.tryEmit("Settings saved")
  }

  private val _activeAccountabilitySession = MutableStateFlow<AccountabilitySessionPartner?>(null)
  val activeAccountabilitySession: StateFlow<AccountabilitySessionPartner?> =
    _activeAccountabilitySession

  fun setAccountabilitySession(partner: AccountabilitySessionPartner?) {
    _activeAccountabilitySession.value = partner
  }

  fun clearAccountabilitySession() {
    _activeAccountabilitySession.value = null
  }

  val expansion =
    ExpansionViewModelDelegate(
      app = app,
      scope = viewModelScope,
      onEmitMessage = { _messages.tryEmit(it) },
      onRefreshBoundaryClock = ::refreshBoundaryClock,
      getActiveAccountabilitySession = { _activeAccountabilitySession.value },
    )
  val expansionState: StateFlow<ExpansionUiState> = expansion.expansionState

  private val authorizedPartnerTokens = ConcurrentHashMap.newKeySet<String>()
  private val authorizedPartnerSessions =
    ConcurrentHashMap<String, AccountabilitySessionPartner>()
  private var pendingStrictNoCancel: Boolean = false

  fun authorizePartnerToken(
    rawToken: String,
    isNfc: Boolean,
    onResult: (String?, String?) -> Unit,
  ) {
    authorizePartnerTokenWithSession(rawToken, isNfc) { err, token, _ ->
      onResult(err, token)
    }
  }

  fun authorizePartnerTokenWithSession(
    rawToken: String,
    isNfc: Boolean,
    onResult: (String?, String?, AccountabilitySessionPartner?) -> Unit,
  ) {
    viewModelScope.launch {
      val (err, partner) = app.expansionStore.verifyAccountabilityNfcOrQrWithSlotCooldown(rawToken, isNfc)
      if (err == null) {
        val token = "partner_auth_${UUID.randomUUID()}"
        authorizedPartnerTokens.add(token)
        if (partner != null) {
          authorizedPartnerSessions[token] = partner
        }
        onResult(null, token, partner)
      } else {
        onResult(err, null, null)
      }
    }
  }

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
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      val cal = Calendar.getInstance().apply { timeInMillis = now }
      val activeSchedIds =
        schedules
          .asSequence()
          .filter {
            LockEvaluator.isScheduleActiveAt(
              schedule = it,
              calendar = cal,
              allowExtendedLockDuration = prefs.allowExtendedLockDuration,
              vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
            )
          }
          .map { it.id }
          .toSet()

      CoreDataSnapshot(
        session = session,
        activeLockState = activeState,
        activeScheduleIds = activeSchedIds,
        schedules = schedules,
        appLists = appLists,
        allowedByScope = allowedByScope,
        prefs = prefs,
      )
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

  private val drawerDataFlow =
    combine(
      repo.observeDrawerFolders(),
      repo.observeDrawerAppConfigs(),
      repo.observeLockDayStats(),
    ) { folders, configs, dayStats ->
      val foldersByList = folders.groupBy { it.appListId }
      val configsByList =
        configs.groupBy { it.appListId }.mapValues { (_, listConfigs) ->
          listConfigs.associateBy { it.packageName }
        }
      val aggregatedConfigs =
        configs.groupBy { it.packageName }.mapValues { (pkg, entries) ->
          DrawerAppConfigEntity(
            appListId = 0L,
            packageName = pkg,
            sortOrder = entries.minOfOrNull { it.sortOrder } ?: Int.MAX_VALUE,
            folderId = entries.firstOrNull { it.folderId != null }?.folderId,
            isHidden = entries.any { it.isHidden },
            launchCount = entries.sumOf { it.launchCount },
            lastLaunchedAtMillis = entries.maxOfOrNull { it.lastLaunchedAtMillis } ?: 0L,
          )
        }
      DrawerDataSnapshot(
        folders = folders,
        aggregatedConfigs = aggregatedConfigs,
        foldersByListId = foldersByList,
        configsByListId = configsByList,
        dayStats = dayStats,
      )
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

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
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

  private val statsFlow =
    combine(
      usageReportFlow,
      appUsageMillisFlow,
      isLoadingUsageFlow,
      repo.observeRecentLockLogSessions(),
    ) { report, pkgUsage, loading, lockLogs ->
      StatsAndLogSnapshot(report, pkgUsage, loading, lockLogs)
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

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
        drawerFolders = drawer.folders,
        drawerAppConfigs = drawer.aggregatedConfigs,
        drawerFoldersByListId = drawer.foldersByListId,
        drawerAppConfigsByListId = drawer.configsByListId,
        lockDayStats = drawer.dayStats,
        usageComparisonReport = stats.report,
        appUsageMillisByPackage = stats.appUsageMillisByPackage,
        isLoadingUsageStats = stats.isLoadingUsageStats,
        lockLogSessions = stats.lockLogSessions,
      )
    }.distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = VaultLockUiState(),
      )

  init {
    refreshInstalledApps()
    refreshSystemStatus(application)
    viewModelScope.launch {
      repo.preserveUpgradeOnboardingIfNeeded(app)
      app.expansionStore.syncSlotCredentialFlagsToPrefs()
      val now = System.currentTimeMillis()
      repo.completeExpiredLockNowSessionIfNeeded(now)
      val session = repo.getLockSession()
      val schedules = repo.getEnabledSchedules()
      val appLists = repo.getAppLists()
      val prefs = repo.getPreferences()
      usageRangeDaysFlow.value = prefs.statsUsageRangeDays
      if (usageReportFlow.value.appShares.isEmpty()) {
        usageReportFlow.value = UsageComparisonReport(selectedRangeDays = prefs.statsUsageRangeDays)
      }
      if (!prefs.allowExtendedLockDuration) {
        val sanitizedPresets =
          prefs.customDurationPresets
            .filter { it in 1..STANDARD_MAX_DURATION_MINUTES }
            .ifEmpty { DEFAULT_LOCK_DURATION_PRESETS }
        if (sanitizedPresets != prefs.customDurationPresets) {
          repo.setCustomDurationPresets(sanitizedPresets)
        }
        if (filterStateFlow.value.selectedDurationMinutes > STANDARD_MAX_DURATION_MINUTES) {
          filterStateFlow.value =
            filterStateFlow.value.copy(selectedDurationMinutes = DEFAULT_QUICK_LOCK_DURATION_MINUTES)
        }
        WidgetConfigStore.revertMultiDayConfigsToDefault(app)
      }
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
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = active.isScreenLockModeActive,
        disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
      )
      NotificationMuteController.syncOnStateChange(app, active, prefs, now)
      if (active.isAnyLockActive) {
        LockSessionForegroundService.ensureRunning(app)
      }
      ScreenLockController.syncScheduleAlarms(
        context = app,
        schedules = schedules,
        lockAtScheduleStart = prefs.lockAtScheduleStart,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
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
            allowExtendedLockDuration = prefs.allowExtendedLockDuration,
            vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
          )
        NotificationMuteController.syncOnStateChange(app, active, prefs, now)
        if (!active.isAnyLockActive) {
          repo.syncClosedLogSessionsIfIdle(
            activeState = active,
            endReason = if (expiredCleared) "Timer Expired" else "Schedule Window Ended",
            nowMillis = now,
          )
        }
        if (expiredCleared) {
          app.expansionStore.setActiveTriggerLockId(null)
          ScreenLockController.syncKeyguardBiometricRestriction(
            context = app,
            lockActive = active.isScreenLockModeActive,
            disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
          )
          ScreenLockController.performFeedback(app, prefs.hapticFeedbackMode)
          ScreenLockController.playFocusChimeIfEnabled(app, prefs.focusChimesEnabled)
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
      val persistedUsageRange = prefs.statsUsageRangeDays
      usageRangeDaysFlow.value = persistedUsageRange
      val (status, alwaysAllowed, currentIcon) =
        withContext(Dispatchers.Default) {
          Triple(
            PermissionStatusHelper.inspect(context),
            AlwaysAllowedPackages.resolveAlwaysAllowedPackages(
              context = context,
              includeEmergencyAndKeyboards = prefs.allowEmergencyAndKeyboards,
            ),
            AppIconManager.getCurrentlyActivePreset(app),
          )
        }
      systemStatusFlow.value = status
      alwaysAllowedFlow.value = alwaysAllowed
      _activeLauncherIcon.value = currentIcon
      if (status.isUsageAccessGranted) {
        refreshUsageStats(persistedUsageRange, force = false)
      } else {
        usageReportFlow.value = UsageComparisonReport(selectedRangeDays = persistedUsageRange)
        appUsageMillisFlow.value = emptyMap()
      }
    }
  }

  fun selectUsageRange(rangeDays: Int) {
    val sanitized = UserPreferencesRepository.sanitizeStatsUsageRangeDays(rangeDays)
    usageRangeDaysFlow.value = sanitized
    viewModelScope.launch {
      repo.setStatsUsageRangeDays(sanitized)
    }
    refreshUsageStats(sanitized, force = true)
  }

  fun setStatsChartDays(days: Int) {
    val sanitized = UserPreferencesRepository.sanitizeStatsChartDays(days)
    viewModelScope.launch {
      repo.setStatsChartDays(sanitized)
    }
  }

  fun refreshUsageStats(
    rangeDays: Int = usageRangeDaysFlow.value,
    force: Boolean = true,
  ) {
    val sanitized = UserPreferencesRepository.sanitizeStatsUsageRangeDays(rangeDays)
    usageRangeDaysFlow.value = sanitized
    val nowElapsed = SystemClock.elapsedRealtime()
    if (
      !force &&
        lastUsageRefreshElapsedMs > 0L &&
        sanitized == lastUsageRefreshRangeDays &&
        usageReportFlow.value.status != UsageComparisonStatus.PERMISSION_REQUIRED &&
        nowElapsed - lastUsageRefreshElapsedMs < 30_000L
    ) {
      return
    }
    usageStatsJob?.cancel()
    usageStatsJob =
      viewModelScope.launch {
        isLoadingUsageFlow.value = true
        try {
          val prefs = repo.getPreferences()
          val dayStats = repo.getLockDayStats()
          val (report, packageUsage) =
            withContext(Dispatchers.Default) {
              val rep =
                UsageStatsTracker.loadReport(
                  context = app,
                  rangeDays = sanitized,
                  preferences = prefs,
                  dayStats = dayStats,
                  onPersistBaseline = { dailyMs, recordedAt ->
                    repo.setUsageBaseline(dailyMs, recordedAt)
                  },
                )
              val pkg = UsageStatsTracker.loadPackageUsageMillis(context = app, rangeDays = 30)
              rep to pkg
            }
          usageReportFlow.value = report
          appUsageMillisFlow.value = packageUsage
          lastUsageRefreshElapsedMs = SystemClock.elapsedRealtime()
          lastUsageRefreshRangeDays = sanitized
        } finally {
          isLoadingUsageFlow.value = false
        }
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
      val screenLockActiveNow = isScreenLockCurrentlyActive()
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = screenLockActiveNow,
        disableFaceUnlock = enabled,
      )
    }
  }

  fun startLockNowSession(strictNoCancel: Boolean = false) {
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
      pendingStrictNoCancel = strictNoCancel && prefs.strictNoCancelFeatureEnabled
      val delaySeconds = prefs.preLockDelaySeconds.coerceIn(0, 60)
      if (delaySeconds <= 0) {
        activateLockNowImmediately(pendingStrictNoCancel)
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
        activateLockNowImmediately(pendingStrictNoCancel)
      }
  }

  fun cancelPreLockCountdown() {
    preLockCountdownJob?.cancel()
    preLockCountdownJob = null
    pendingStrictNoCancel = false
    if (preLockCountdownFlow.value != null) {
      preLockCountdownFlow.value = null
      _messages.tryEmit("Pre-lock countdown cancelled.")
    }
  }

  fun lockImmediatelySkipCountdown(strictNoCancel: Boolean = false) {
    preLockCountdownJob?.cancel()
    preLockCountdownJob = null
    preLockCountdownFlow.value = null
    val effectiveStrict = strictNoCancel || pendingStrictNoCancel
    pendingStrictNoCancel = false
    viewModelScope.launch { activateLockNowImmediately(effectiveStrict) }
  }

  fun clearLockLog() {
    viewModelScope.launch {
      repo.clearLockLog()
      _messages.tryEmit("Lock event log cleared.")
    }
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
      if (locked) {
        val now = System.currentTimeMillis()
        val session = repo.getLockSession()
        val active =
          LockEvaluator.evaluateActiveLock(
            lockSession = session,
            schedules = repo.getEnabledSchedules(),
            nowMillis = now,
            separateAllowlists = prefs.separateAllowlists,
            lockNowFilterMode = prefs.lockNowFilterMode,
            appLists = repo.getAppLists(),
            lockNowSelectedListId = prefs.lockNowAppListId,
            defaultAppListId = prefs.defaultAppListId,
            allowExtendedLockDuration = prefs.allowExtendedLockDuration,
            vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
          )
        repo.recordLockLogTrigger(
          activeState = active,
          lockSession = session,
          triggerKind = VaultLockRepository.LOG_TRIGGER_MANUAL_LOCK,
          sourceEvent = VaultLockRepository.LOG_SOURCE_USER_ACTION,
          enforcementAction = "Screen Locked",
          detail = "Locked manually using Lock Screen button",
          nowMillis = now,
        )
      } else {
        _messages.tryEmit("Screen lock permission needs attention.")
      }
    }
  }

  private suspend fun activateLockNowImmediately(strictNoCancel: Boolean = false) {
    val minutes = filterStateFlow.value.selectedDurationMinutes
    val prefs = repo.getPreferences()
    val appLists = repo.getAppLists()
    val resolvedList = repo.resolveLockNowList(prefs, appLists)
    val isBlocklist =
      resolvedList?.isBlocklistMode ?: (prefs.lockNowFilterMode == AppFilterMode.BLOCKLIST)
    val isStrict = strictNoCancel && prefs.strictNoCancelFeatureEnabled
    pendingStrictNoCancel = false
    val maxMinutes =
      if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
      else STANDARD_MAX_DURATION_MINUTES
    val now = System.currentTimeMillis()
    val startedSession =
      repo.startLockNowSession(
        durationMinutes = minutes,
        nowMillis = now,
        maxDurationMinutes = maxMinutes,
        isStrictNoCancel = isStrict,
      )
    val startedState =
      LockEvaluator.evaluateActiveLock(
        lockSession = startedSession,
        schedules = repo.getEnabledSchedules(),
        nowMillis = now,
        separateAllowlists = prefs.separateAllowlists,
        lockNowFilterMode = prefs.lockNowFilterMode,
        appLists = appLists,
        lockNowSelectedListId = prefs.lockNowAppListId,
        defaultAppListId = prefs.defaultAppListId,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
    repo.ensureLockLogSessionActive(
      activeState = startedState,
      lockSession = startedSession,
      sourceEvent = VaultLockRepository.LOG_SOURCE_USER_ACTION,
      startDetail =
        buildString {
          append("Started Lock Now (${formatDurationCompact(minutes)})")
          if (isStrict) append(" • Strict No-Cancel")
        },
      nowMillis = now,
    )
    ScreenLockController.resetFloatingButtonTempHidden()
    refreshBoundaryClock()
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = !isBlocklist,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    NotificationMuteController.syncOnStateChange(app, startedState, prefs, now)
    LockSessionForegroundService.ensureRunning(app)
    VaultLockAccessibilityService.requestFloatingButtonSync()
    VaultLockWidgetUpdater.refreshAllAsync(app)
    ScreenLockController.performFeedback(app, prefs.hapticFeedbackMode)
    ScreenLockController.playFocusChimeIfEnabled(app, prefs.focusChimesEnabled)
    if (isBlocklist) {
      _messages.tryEmit("Specific app blocking started (screen stays unlocked).")
    } else {
      val locked =
        ScreenLockController.triggerImmediateLock(
          context = app,
          preferDeviceAdmin = prefs.preferDeviceAdminLock,
          disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
          cooldownMillis = prefs.cooldownMillis,
          respectCooldown = false,
        )
      if (locked) {
        repo.recordLockLogTrigger(
          activeState = startedState,
          lockSession = startedSession,
          triggerKind = VaultLockRepository.LOG_TRIGGER_MANUAL_LOCK,
          sourceEvent = VaultLockRepository.LOG_SOURCE_USER_ACTION,
          enforcementAction = "Screen Locked",
          detail = "Locked immediately on Lock Now start",
          nowMillis = now,
        )
      } else {
        _messages.tryEmit("Session started, but screen lock permission needs attention.")
      }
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

  fun confirmFirstLockAndStartLockNow(strictNoCancel: Boolean = false) {
    viewModelScope.launch {
      repo.setHasConfirmedFirstLockWarning(true)
      startLockNowSession(strictNoCancel)
    }
  }

  fun markFirstLockConfirmed() {
    viewModelScope.launch {
      repo.setHasConfirmedFirstLockWarning(true)
    }
  }

  fun cancelLockNowSession() {
    viewModelScope.launch {
      val curSession = repo.getLockSession()
      if (
        curSession != null &&
          curSession.isStrictNoCancel &&
          curSession.endTimeMillis > System.currentTimeMillis()
      ) {
        _messages.tryEmit("Strict No-Cancel Lock cannot be ended until the timer finishes.")
        return@launch
      }
      cancelLockNowSessionInternal()
    }
  }

  private suspend fun verifyRequiredPassword(
    kind: RequiredPasswordKind,
    candidate: String?,
  ): String? {
    return when (kind) {
      RequiredPasswordKind.NONE -> null
      RequiredPasswordKind.DEACTIVATION -> {
        if (repo.verifyDeactivationPassword(candidate.orEmpty())) null
        else "Incorrect deactivation password."
      }
      RequiredPasswordKind.ACCOUNTABILITY -> {
        if (!candidate.isNullOrBlank() && authorizedPartnerTokens.remove(candidate)) {
          authorizedPartnerSessions.remove(candidate)
          return null
        }
        repo.verifyAccountabilityPasswordWithCooldown(candidate.orEmpty())
      }
    }
  }

  private fun computeActiveScheduleIds(
    schedules: List<ScheduleEntity>,
    allowExtendedLockDuration: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
    vacationPauseUntilMillis: Long = 0L,
  ): Set<Long> {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    return schedules
      .asSequence()
      .filter {
        LockEvaluator.isScheduleActiveAt(
          schedule = it,
          calendar = cal,
          allowExtendedLockDuration = allowExtendedLockDuration,
          vacationPauseUntilMillis = vacationPauseUntilMillis,
        )
      }
      .map { it.id }
      .toSet()
  }

  fun verifyAndCancelLockNow(password: String?, onResult: (String?) -> Unit) {
    viewModelScope.launch {
      val curSession = repo.getLockSession()
      if (
        curSession != null &&
          curSession.isStrictNoCancel &&
          curSession.endTimeMillis > System.currentTimeMillis()
      ) {
        onResult("Strict No-Cancel Lock cannot be ended until the timer finishes.")
        return@launch
      }
      val prefs = repo.getPreferences()
      val required = AccountabilityLockPolicy.requiredPasswordForCancelLockNow(prefs)
      val error = verifyRequiredPassword(required, password)
      if (error != null) {
        onResult(error)
        return@launch
      }
      cancelLockNowSessionInternal()
      onResult(null)
    }
  }

  private suspend fun cancelLockNowSessionInternal() {
    val now = System.currentTimeMillis()
    repo.clearLockNowSession(nowMillis = now)
    app.expansionStore.setActiveTriggerLockId(null)
    refreshBoundaryClock()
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
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = active.isScreenLockModeActive,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    NotificationMuteController.syncOnStateChange(app, active, prefs, now)
    if (!active.isAnyLockActive) {
      LockSessionForegroundService.stop(app)
    }
    if (active.activeSchedule == null) {
      ScreenLockController.setDeferredScheduleLockPending(false)
    }
    ScreenLockController.performFeedback(app, prefs.hapticFeedbackMode)
    ScreenLockController.playFocusChimeIfEnabled(app, prefs.focusChimesEnabled)
    VaultLockWidgetUpdater.refreshAllAsync(app)
    _messages.tryEmit("Lock Now session ended.")
  }

  fun verifyAndDeactivateAll(password: String?, onResult: (String?) -> Unit) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val prefs = repo.getPreferences()
      val enabledSchedules = repo.getEnabledSchedules()
      val activeIds =
        computeActiveScheduleIds(
          schedules = enabledSchedules,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          nowMillis = now,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      val curSession = repo.getLockSession()
      val strictActiveNow = curSession != null && curSession.isStrictNoCancel && curSession.endTimeMillis > now
      if (strictActiveNow && activeIds.isEmpty()) {
        onResult("Strict No-Cancel Lock cannot be ended until the timer finishes.")
        return@launch
      }
      val required =
        AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
          prefs = prefs,
          schedules = enabledSchedules,
          activeScheduleIds = activeIds,
        )
      val error = verifyRequiredPassword(required, password)
      if (error != null) {
        onResult(error)
        return@launch
      }
      if (strictActiveNow) {
        activeIds.forEach { schedId ->
          repo.setScheduleEnabled(schedId, false)
          ScreenLockController.cancelScheduleAlarm(app, schedId)
        }
        val remaining = repo.getEnabledSchedules()
        ScreenLockController.syncScheduleAlarms(
          context = app,
          schedules = remaining,
          lockAtScheduleStart = prefs.lockAtScheduleStart,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
        refreshBoundaryClock()
        VaultLockWidgetUpdater.refreshAllAsync(app)
        _messages.tryEmit("Active schedules turned off. Strict No-Cancel Lock continues until timer ends.")
        onResult(null)
        return@launch
      }

      cancelPreLockCountdown()
      ScreenLockController.setDeferredScheduleLockPending(false)
      app.expansionStore.setActiveTriggerLockId(null)
      val result =
        repo.deactivateCurrentlyActiveLocksAndSchedules(
          endReason =
            when (required) {
              RequiredPasswordKind.ACCOUNTABILITY -> "Deactivated Active with Accountability Password"
              RequiredPasswordKind.DEACTIVATION -> "Deactivated Active with Password"
              RequiredPasswordKind.NONE -> "Deactivated Active"
            }
        )
      result.deactivatedScheduleIds.forEach { ScreenLockController.cancelScheduleAlarm(app, it) }
      ScreenLockController.syncScheduleAlarms(
        context = app,
        schedules = result.remainingEnabledSchedules,
        lockAtScheduleStart = prefs.lockAtScheduleStart,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = false,
        disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
      )
      NotificationMuteController.syncOnStateChange(app, ActiveLockState(), prefs, now)
      LockSessionForegroundService.stop(app)
      VaultLockAccessibilityService.requestFloatingButtonSync()
      refreshBoundaryClock()
      ScreenLockController.performFeedback(app, prefs.hapticFeedbackMode)
      ScreenLockController.playFocusChimeIfEnabled(app, prefs.focusChimesEnabled)
      VaultLockWidgetUpdater.refreshAllAsync(app)
      _messages.tryEmit(
        if (result.remainingEnabledSchedules.isNotEmpty()) {
          "Active lock turned off. Upcoming schedules remain enabled."
        } else {
          "Active locks deactivated."
        }
      )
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

  private fun isNonAdminSessionLocked(prefs: VaultLockPreferences): Boolean =
    AccountabilityLockPolicy.isAccountabilityActive(prefs) &&
      _activeAccountabilitySession.value?.isAdmin == false

  fun verifyAccountabilityPassword(candidate: String, onResult: (String?) -> Unit) {
    verifyAccountabilityPasswordWithSession(candidate) { err, _ -> onResult(err) }
  }

  fun verifyAccountabilityPasswordWithSession(
    candidate: String,
    onResult: (String?, AccountabilitySessionPartner?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (!AccountabilityLockPolicy.isAccountabilityActive(prefs)) {
        onResult(null, _activeAccountabilitySession.value)
        return@launch
      }
      if (candidate.isNotBlank() && authorizedPartnerTokens.remove(candidate)) {
        val partner = authorizedPartnerSessions.remove(candidate)
        onResult(null, partner)
        return@launch
      }
      val (err, partner) = repo.verifyAccountabilityPasswordWithSlotWithCooldown(candidate)
      onResult(err, partner)
    }
  }

  fun setAccountabilityLockEnabled(enabled: Boolean) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        _messages.tryEmit("Admin Accountability Partner access is required to change this setting.")
        return@launch
      }
      if (!enabled && AccountabilityLockPolicy.isAccountabilityActive(prefs)) {
        _messages.tryEmit("Verify Admin password to turn off Accountability Lock.")
        return@launch
      }
      repo.setAccountabilityLockEnabled(enabled)
      _messages.tryEmit(
        if (enabled) "Accountability Lock enabled. Tap the card to configure settings."
        else "Accountability Lock turned off."
      )
    }
  }

  fun verifyAndDisableAccountabilityLock(candidate: String, onResult: (String?) -> Unit) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        onResult("Only the Admin Accountability Partner can turn off Accountability Lock.")
        return@launch
      }
      if (AccountabilityLockPolicy.requiresAccountabilityForAccountabilityPage(prefs)) {
        val err = repo.verifyAdminAccountabilityPasswordWithCooldown(candidate)
        if (err != null) {
          onResult(err)
          return@launch
        }
      }
      repo.setAccountabilityLockEnabled(false)
      _messages.tryEmit("Accountability Lock turned off.")
      onResult(null)
    }
  }

  fun setAccountabilityCooldownConfig(config: com.example.domain.AccountabilityCooldownConfig) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        _messages.tryEmit("Admin Accountability Partner access is required for cooldown settings.")
        return@launch
      }
      repo.setAccountabilityCooldownConfig(config.sanitized())
    }
  }

  fun setAppAccountabilityLockEnabled(enabled: Boolean) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        _messages.tryEmit("Admin Accountability Partner access is required for Accountability Lock modes.")
        return@launch
      }
      if (enabled && (!prefs.accountabilityLockEnabled || !prefs.hasAccountabilityPassword)) {
        _messages.tryEmit("Set an Accountability Password first.")
        return@launch
      }
      repo.setAppAccountabilityLockEnabled(enabled)
    }
  }

  fun setScheduleAccountabilityLockEnabled(enabled: Boolean) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        _messages.tryEmit("Admin Accountability Partner access is required for Accountability Lock modes.")
        return@launch
      }
      if (enabled && (!prefs.accountabilityLockEnabled || !prefs.hasAccountabilityPassword)) {
        _messages.tryEmit("Set an Accountability Password first.")
        return@launch
      }
      repo.setScheduleAccountabilityLockEnabled(enabled)
    }
  }

  fun setPauseDeactivationPasswordForAppLock(enabled: Boolean) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        _messages.tryEmit("Admin Accountability Partner access is required for this setting.")
        return@launch
      }
      repo.setPauseDeactivationPasswordForAppLock(enabled)
    }
  }

  fun setBlockDeactivationPasswordForSchedules(enabled: Boolean) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        _messages.tryEmit("Admin Accountability Partner access is required for this setting.")
        return@launch
      }
      repo.setBlockDeactivationPasswordForSchedules(enabled)
    }
  }

  fun checkMatchesDeactivationPassword(candidate: String, onResult: (Boolean) -> Unit) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val matches =
        prefs.hasDeactivationPassword &&
          candidate.isNotEmpty() &&
          repo.verifyDeactivationPassword(candidate)
      onResult(matches)
    }
  }

  fun setOrChangeAccountabilityPassword(
    currentPassword: String?,
    newPassword: String,
    label: String = "Primary",
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val session = _activeAccountabilitySession.value
      if (AccountabilityLockPolicy.isAccountabilityActive(prefs) && session != null && !session.isAdmin) {
        onResult("Only the Admin partner can edit Slot 1.")
        return@launch
      }
      val cleanLabel = label.trim()
      if (cleanLabel.isEmpty()) {
        onResult("Give this accountability password a name.")
        return@launch
      }
      if (prefs.hasAccountabilityPassword) {
        val error =
          repo.verifySpecificAccountabilitySlotWithCooldown(1, currentPassword.orEmpty())
        if (error != null) {
          onResult(error)
          return@launch
        }
      }
      if (newPassword.length < 4) {
        onResult("Accountability password must be at least 4 characters.")
        return@launch
      }
      val duplicateLabel = repo.findMatchingAccountabilitySlotLabel(newPassword, excludingSlotIndex = 1)
      if (duplicateLabel != null) {
        onResult("This password is already used for \"$duplicateLabel\". Choose a different password.")
        return@launch
      }
      val hadPasswordBefore = prefs.hasAccountabilityPassword
      repo.setAccountabilityPassword(newPassword, cleanLabel)
      AccountabilityAttemptLimiter.recordSuccess()
      if (!hadPasswordBefore || session?.slotIndex == 1) {
        _activeAccountabilitySession.value =
          AccountabilitySessionPartner(slotIndex = 1, label = cleanLabel, isAdmin = true)
      }
      _messages.tryEmit(
        if (hadPasswordBefore) "Admin accountability password updated."
        else "Admin accountability partner \"$cleanLabel\" saved."
      )
      onResult(null)
    }
  }

  fun removeAccountabilityPassword(currentPassword: String, onResult: (String?) -> Unit) {
    removeAccountabilityPasswordSlot(slotIndex = 1, currentPassword = currentPassword, onResult = onResult)
  }

  fun setMultiAccountabilityPasswordsEnabled(
    enabled: Boolean,
    authPassword: String? = null,
    onResult: (String?) -> Unit = {},
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        val msg = "Only the Admin Accountability Partner can change Multi-Partner mode."
        _messages.tryEmit(msg)
        onResult(msg)
        return@launch
      }
      if (!enabled && AccountabilityLockPolicy.isAccountabilityActive(prefs) && prefs.accountabilityPasswordSlots.size > 1) {
        val err = repo.verifyAdminAccountabilityPasswordWithCooldown(authPassword.orEmpty())
        if (err != null) {
          onResult(err)
          return@launch
        }
      }
      repo.setMultiAccountabilityPasswordsEnabled(enabled)
      _messages.tryEmit(
        if (enabled) "Multiple accountability partners enabled (up to 5)."
        else "Multiple accountability partners turned off."
      )
      onResult(null)
    }
  }

  fun addAccountabilityPasswordSlot(
    label: String,
    newPassword: String,
    authorizingPassword: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        onResult("Only the Admin Accountability Partner can add new partners.")
        return@launch
      }
      val cleanLabel = label.trim()
      if (cleanLabel.isEmpty()) {
        onResult("Give this accountability partner a name.")
        return@launch
      }
      if (newPassword.length < 4) {
        onResult("Accountability password must be at least 4 characters.")
        return@launch
      }
      if (prefs.hasAccountabilityPassword && AccountabilityLockPolicy.isAccountabilityActive(prefs)) {
        val authErr = repo.verifyAdminAccountabilityPasswordWithCooldown(authorizingPassword.orEmpty())
        if (authErr != null) {
          onResult(authErr)
          return@launch
        }
      }
      val saveErr = repo.addAccountabilityPasswordSlot(cleanLabel, newPassword)
      if (saveErr != null) {
        onResult(saveErr)
        return@launch
      }
      AccountabilityAttemptLimiter.recordSuccess()
      _messages.tryEmit("Added accountability partner \"$cleanLabel\".")
      onResult(null)
    }
  }

  fun updateAccountabilityPasswordSlot(
    slotIndex: Int,
    currentSlotPassword: String,
    newLabel: String,
    newPassword: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val session = _activeAccountabilitySession.value
      if (isNonAdminSessionLocked(prefs) && session?.slotIndex != slotIndex) {
        onResult("Only the Admin partner or the slot owner can modify this slot.")
        return@launch
      }
      val slotSummary = prefs.accountabilityPasswordSlots.firstOrNull { it.slotIndex == slotIndex }
      if (slotSummary?.disabledByAdmin == true && session?.isAdmin != true) {
        onResult("This partner is disabled by the Admin partner.")
        return@launch
      }
      val cleanLabel = newLabel.trim()
      if (cleanLabel.isEmpty()) {
        onResult("Give this accountability password a name.")
        return@launch
      }
      val verifyErr =
        repo.verifySpecificAccountabilitySlotWithCooldown(slotIndex, currentSlotPassword)
      if (verifyErr != null) {
        onResult(verifyErr)
        return@launch
      }
      val cleanNew = newPassword?.takeIf { it.isNotEmpty() }
      if (cleanNew != null && cleanNew.length < 4) {
        onResult("Accountability password must be at least 4 characters.")
        return@launch
      }
      val saveErr = repo.saveUpdatedAccountabilityPasswordSlot(slotIndex, cleanLabel, cleanNew)
      if (saveErr != null) {
        onResult(saveErr)
        return@launch
      }
      if (session?.slotIndex == slotIndex) {
        _activeAccountabilitySession.value = session.copy(label = cleanLabel)
      }
      AccountabilityAttemptLimiter.recordSuccess()
      _messages.tryEmit(
        if (cleanNew != null) "Updated \"$cleanLabel\" password."
        else "Renamed partner to \"$cleanLabel\"."
      )
      onResult(null)
    }
  }

  fun setAccountabilityPasswordSlotEnabled(
    slotIndex: Int,
    enabled: Boolean,
    verifyingPassword: String? = null,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      if (slotIndex !in 2..MAX_ACCOUNTABILITY_PASSWORDS) {
        onResult("The Admin partner slot cannot be disabled.")
        return@launch
      }
      val prefs = repo.getPreferences()
      val session = _activeAccountabilitySession.value
      val target = prefs.accountabilityPasswordSlots.firstOrNull { it.slotIndex == slotIndex }
      if (target == null) {
        onResult("Partner slot not found.")
        return@launch
      }
      if (session != null && !session.isAdmin && session.slotIndex != slotIndex) {
        onResult("Only the Admin Accountability Partner can disable or enable other partners.")
        return@launch
      }
      if (enabled && target.disabledByAdmin) {
        if (session?.isAdmin == false) {
          onResult("Disabled by Admin — only the Admin partner can re-enable this partner.")
          return@launch
        }
        if (session == null && prefs.hasAccountabilityPassword) {
          val adminErr =
            repo.verifyAdminAccountabilityPasswordWithCooldown(verifyingPassword.orEmpty())
          if (adminErr != null) {
            onResult(adminErr)
            return@launch
          }
        }
      } else if (session == null && prefs.hasAccountabilityPassword) {
        val err = repo.verifyOwnerOrAdminSlotWithCooldown(slotIndex, verifyingPassword.orEmpty())
        if (err != null) {
          onResult(err)
          return@launch
        }
      }
      val disabledByAdminFlag = if (!enabled && session?.isAdmin != false && session?.slotIndex != slotIndex) true else false
      val updated = repo.setAccountabilityPasswordSlotEnabled(slotIndex, enabled, disabledByAdminFlag)
      if (!updated) {
        onResult("Could not update partner status.")
        return@launch
      }
      _messages.tryEmit(
        if (enabled) "${target.label} re-enabled."
        else "${target.label} paused."
      )
      onResult(null)
    }
  }

  fun removeAccountabilityPasswordSlot(
    slotIndex: Int,
    currentPassword: String,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val session = _activeAccountabilitySession.value
      if (session != null && !session.isAdmin && session.slotIndex != slotIndex) {
        onResult("Only the Admin Accountability Partner can remove other partners.")
        return@launch
      }
      val verifyErr = repo.verifyOwnerOrAdminSlotWithCooldown(slotIndex, currentPassword)
      if (verifyErr != null) {
        onResult(verifyErr)
        return@launch
      }
      app.expansionStore.clearSlotCredentials(slotIndex)
      val hasRemaining = repo.deleteAccountabilityPasswordSlot(slotIndex)
      if (session?.slotIndex == slotIndex) {
        _activeAccountabilitySession.value = null
      }
      AccountabilityAttemptLimiter.recordSuccess()
      _messages.tryEmit(
        if (hasRemaining) "Partner removed."
        else "All accountability partners removed. Accountability Lock turned off."
      )
      onResult(null)
    }
  }

  fun verifyAdminPassword(candidate: String, onResult: (String?) -> Unit) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        onResult("Only the Admin Accountability Partner can remove Admin.")
        return@launch
      }
      onResult(repo.verifyAdminAccountabilityPasswordWithCooldown(candidate))
    }
  }

  fun removeAdminDeleteAllPartners(adminPassword: String, onResult: (String?) -> Unit) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        onResult("Only the Admin Accountability Partner can remove all partners.")
        return@launch
      }
      val verifyErr = repo.verifyAdminAccountabilityPasswordWithCooldown(adminPassword)
      if (verifyErr != null) {
        onResult(verifyErr)
        return@launch
      }
      app.expansionStore.clearAllSlotAccountabilityCredentials()
      repo.deleteAllAccountabilityPartnersAndTurnOff()
      _activeAccountabilitySession.value = null
      AccountabilityAttemptLimiter.recordSuccess()
      _messages.tryEmit("All accountability partners deleted and Accountability Lock turned off.")
      onResult(null)
    }
  }

  fun removeAdminPromotePartner(
    adminPassword: String,
    targetSlotIndex: Int,
    targetPartnerPassword: String,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (isNonAdminSessionLocked(prefs)) {
        onResult("Only the Admin Accountability Partner can promote another partner.")
        return@launch
      }
      val adminErr = repo.verifyAdminAccountabilityPasswordWithCooldown(adminPassword)
      if (adminErr != null) {
        onResult(adminErr)
        return@launch
      }
      if (targetSlotIndex !in 2..MAX_ACCOUNTABILITY_PASSWORDS) {
        onResult("Select a valid partner to promote to Admin.")
        return@launch
      }
      val targetSummary =
        prefs.accountabilityPasswordSlots.firstOrNull { it.slotIndex == targetSlotIndex }
      if (targetSummary == null) {
        onResult("Selected partner was not found.")
        return@launch
      }
      val targetErr =
        repo.verifySpecificAccountabilitySlotWithCooldown(targetSlotIndex, targetPartnerPassword)
      if (targetErr != null) {
        onResult(targetErr)
        return@launch
      }
      app.expansionStore.promoteSlotCredentialsToAdmin(targetSlotIndex)
      val ok = repo.promoteAccountabilitySlotToAdmin(targetSlotIndex)
      if (!ok) {
        onResult("Could not promote partner to Admin.")
        return@launch
      }
      _activeAccountabilitySession.value =
        AccountabilitySessionPartner(slotIndex = 1, label = targetSummary.label, isAdmin = true)
      AccountabilityAttemptLimiter.recordSuccess()
      _messages.tryEmit("\"${targetSummary.label}\" promoted to Admin Accountability Partner.")
      onResult(null)
    }
  }

  fun checkDuplicateAccountabilityPassword(
    candidate: String,
    excludingSlotIndex: Int?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      onResult(repo.findMatchingAccountabilitySlotLabel(candidate, excludingSlotIndex))
    }
  }

  fun setSettingsPageBlockerEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repo.setSettingsPageBlockerEnabled(enabled)
    }
  }

  fun setSettingsPageBlockerScope(scope: com.example.data.SettingsPageBlockerScope) {
    viewModelScope.launch {
      repo.setSettingsPageBlockerScope(scope)
    }
  }

  fun setSettingsPageBlockerReturnToSettings(enabled: Boolean) {
    viewModelScope.launch {
      repo.setSettingsPageBlockerReturnToSettings(enabled)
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
      allowExtendedLockDuration = prefs.allowExtendedLockDuration,
      vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
    ).isAnyLockActive
  }

  private suspend fun isScreenLockCurrentlyActive(): Boolean {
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
      allowExtendedLockDuration = prefs.allowExtendedLockDuration,
      vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
    ).isScreenLockModeActive
  }

  fun createAppList(
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean,
    assignToLockNow: Boolean = false,
    onCreated: ((Long) -> Unit)? = null,
    listMode: AppListMode = if (isBlocklistMode) AppListMode.BLOCKLIST else AppListMode.ALLOWLIST,
    dailyBudgetMinutes: Int = 0,
    budgetAction: BudgetExceededAction = BudgetExceededAction.BLOCKLIST,
    dailyLaunchLimit: Int = 0,
    maxMinutesPerLaunch: Int = 0,
    pauseBeforeOpenSeconds: Int = 10,
    pauseDurationChoices: String = "5,15,30",
    pauseCustomMessage: String = "",
    colorTagKey: String? = null,
    iconTagKey: String? = null,
  ) {
    viewModelScope.launch {
      val resolvedBlocklist = listMode == AppListMode.BLOCKLIST || isBlocklistMode
      val cleanName = name.trim().ifBlank { if (resolvedBlocklist) "Blocklist" else "Allowlist" }
      val newId =
        repo.createAppList(
          name = cleanName,
          isBlocklistMode = resolvedBlocklist,
          packages = packages,
          setAsDefault = setAsDefault,
          listMode = listMode,
          dailyBudgetMinutes = dailyBudgetMinutes,
          budgetAction = budgetAction,
          dailyLaunchLimit = dailyLaunchLimit,
          maxMinutesPerLaunch = maxMinutesPerLaunch,
          pauseBeforeOpenSeconds = pauseBeforeOpenSeconds,
          pauseDurationChoices = pauseDurationChoices,
          pauseCustomMessage = pauseCustomMessage,
          colorTagKey = colorTagKey,
          iconTagKey = iconTagKey,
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
    listMode: AppListMode? = null,
    dailyBudgetMinutes: Int? = null,
    budgetAction: BudgetExceededAction? = null,
    dailyLaunchLimit: Int? = null,
    maxMinutesPerLaunch: Int? = null,
    pauseBeforeOpenSeconds: Int? = null,
    pauseDurationChoices: String? = null,
    pauseCustomMessage: String? = null,
    colorTagKey: String? = null,
    iconTagKey: String? = null,
    updateTagsAndLimits: Boolean = false,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val allSchedules = repo.getAllSchedules()
      val enabledSchedules = allSchedules.filter { it.enabled }
      val now = System.currentTimeMillis()
      val activeIds =
        computeActiveScheduleIds(
          schedules = enabledSchedules,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          nowMillis = now,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      val activeState =
        LockEvaluator.evaluateActiveLock(
          lockSession = repo.getLockSession(),
          schedules = enabledSchedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = repo.getAppLists(),
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      val listRequired =
        AccountabilityLockPolicy.requiredPasswordForAppListMutation(
          prefs = prefs,
          listId = listId,
          schedules = allSchedules,
          activeState = activeState,
          activeScheduleIds = activeIds,
        )
      val changingDefault =
        setAsDefault != null &&
          ((setAsDefault && prefs.defaultAppListId != listId) ||
            (!setAsDefault && prefs.defaultAppListId == listId))
      val defaultRequired =
        if (changingDefault) {
          AccountabilityLockPolicy.requiredPasswordForSetDefaultAppList(
            prefs = prefs,
            schedules = allSchedules,
            activeState = activeState,
            activeScheduleIds = activeIds,
          )
        } else {
          RequiredPasswordKind.NONE
        }
      val required =
        when {
          listRequired == RequiredPasswordKind.ACCOUNTABILITY ||
            defaultRequired == RequiredPasswordKind.ACCOUNTABILITY ->
            RequiredPasswordKind.ACCOUNTABILITY
          listRequired == RequiredPasswordKind.DEACTIVATION ||
            defaultRequired == RequiredPasswordKind.DEACTIVATION ->
            RequiredPasswordKind.DEACTIVATION
          else -> RequiredPasswordKind.NONE
        }
      val error = verifyRequiredPassword(required, password)
      if (error != null) {
        onResult(error)
        return@launch
      }
      val resolvedBlocklist = listMode == AppListMode.BLOCKLIST || isBlocklistMode
      val cleanName = name.trim().ifBlank { if (resolvedBlocklist) "Blocklist" else "Allowlist" }
      repo.updateAppList(
        id = listId,
        name = cleanName,
        isBlocklistMode = resolvedBlocklist,
        packages = packages,
        setAsDefault = setAsDefault,
        listMode = listMode,
        dailyBudgetMinutes = dailyBudgetMinutes,
        budgetAction = budgetAction,
        dailyLaunchLimit = dailyLaunchLimit,
        maxMinutesPerLaunch = maxMinutesPerLaunch,
        pauseBeforeOpenSeconds = pauseBeforeOpenSeconds,
        pauseDurationChoices = pauseDurationChoices,
        pauseCustomMessage = pauseCustomMessage,
        colorTagKey = colorTagKey,
        iconTagKey = iconTagKey,
        updateTagsAndLimits = updateTagsAndLimits,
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
      val allSchedules = repo.getAllSchedules()
      val enabledSchedules = allSchedules.filter { it.enabled }
      val now = System.currentTimeMillis()
      val activeIds =
        computeActiveScheduleIds(
          schedules = enabledSchedules,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          nowMillis = now,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      val activeState =
        LockEvaluator.evaluateActiveLock(
          lockSession = repo.getLockSession(),
          schedules = enabledSchedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = repo.getAppLists(),
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      val required =
        AccountabilityLockPolicy.requiredPasswordForAppListMutation(
          prefs = prefs,
          listId = listId,
          schedules = allSchedules,
          activeState = activeState,
          activeScheduleIds = activeIds,
        )
      val error = verifyRequiredPassword(required, password)
      if (error != null) {
        onResult(error)
        return@launch
      }
      repo.deleteAppList(listId)
      _messages.tryEmit("List deleted.")
      onResult(null)
    }
  }

  fun reorderAppLists(orderedIds: List<Long>) {
    if (orderedIds.isEmpty()) return
    viewModelScope.launch {
      repo.reorderAppLists(orderedIds)
    }
  }

  fun verifyAndDeleteAppLists(
    listIds: Collection<Long>,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    val distinctIds = listIds.distinct()
    if (distinctIds.isEmpty()) {
      onResult(null)
      return
    }
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val allSchedules = repo.getAllSchedules()
      val enabledSchedules = allSchedules.filter { it.enabled }
      val now = System.currentTimeMillis()
      val activeIds =
        computeActiveScheduleIds(
          schedules = enabledSchedules,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          nowMillis = now,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      val activeState =
        LockEvaluator.evaluateActiveLock(
          lockSession = repo.getLockSession(),
          schedules = enabledSchedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = repo.getAppLists(),
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      var strongest = RequiredPasswordKind.NONE
      for (id in distinctIds) {
        val kind =
          AccountabilityLockPolicy.requiredPasswordForAppListMutation(
            prefs = prefs,
            listId = id,
            schedules = allSchedules,
            activeState = activeState,
            activeScheduleIds = activeIds,
          )
        if (kind == RequiredPasswordKind.ACCOUNTABILITY) {
          strongest = RequiredPasswordKind.ACCOUNTABILITY
          break
        } else if (kind == RequiredPasswordKind.DEACTIVATION) {
          strongest = RequiredPasswordKind.DEACTIVATION
        }
      }
      val error = verifyRequiredPassword(strongest, password)
      if (error != null) {
        onResult(error)
        return@launch
      }
      repo.deleteAppLists(distinctIds)
      VaultLockWidgetUpdater.refreshAllAsync(app)
      val count = distinctIds.size
      _messages.tryEmit(if (count == 1) "List deleted." else "Deleted $count lists.")
      onResult(null)
    }
  }

  fun setDefaultAppListId(listId: Long?) {
    verifyAndSetDefaultAppListId(listId = listId, password = null) { err ->
      if (err != null) _messages.tryEmit(err)
    }
  }

  fun verifyAndSetDefaultAppListId(
    listId: Long?,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val allSchedules = repo.getAllSchedules()
      val enabledSchedules = allSchedules.filter { it.enabled }
      val now = System.currentTimeMillis()
      val activeIds =
        computeActiveScheduleIds(
          schedules = enabledSchedules,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          nowMillis = now,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      val activeState =
        LockEvaluator.evaluateActiveLock(
          lockSession = repo.getLockSession(),
          schedules = enabledSchedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = repo.getAppLists(),
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      val required =
        AccountabilityLockPolicy.requiredPasswordForSetDefaultAppList(
          prefs = prefs,
          schedules = allSchedules,
          activeState = activeState,
          activeScheduleIds = activeIds,
        )
      val error = verifyRequiredPassword(required, password)
      if (error != null) {
        onResult(error)
        return@launch
      }
      repo.setDefaultAppListId(listId)
      if (listId != null) {
        val listName = repo.getAppListById(listId)?.name
        _messages.tryEmit(
          if (listName != null) "Default list set to \"$listName\"." else "Default list updated."
        )
      } else {
        _messages.tryEmit("Default list cleared.")
      }
      onResult(null)
    }
  }

  fun setLockNowAppListId(listId: Long?) {
    viewModelScope.launch {
      repo.setLockNowAppListId(listId)
    }
  }

  fun saveSchedule(schedule: ScheduleEntity, copyCurrentAllowlist: Boolean = false) {
    verifyAndSaveSchedule(schedule, password = null, copyCurrentAllowlist = copyCurrentAllowlist) { err ->
      if (err != null) _messages.tryEmit(err)
    }
  }

  fun verifyAndSaveSchedule(
    schedule: ScheduleEntity,
    password: String?,
    copyCurrentAllowlist: Boolean = false,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val existing = if (schedule.id != 0L) repo.getScheduleById(schedule.id) else null
      val isEditingActive =
        existing != null &&
          LockEvaluator.isScheduleActiveAt(
            existing,
            Calendar.getInstance(),
            prefs.allowExtendedLockDuration,
            prefs.vacationPauseUntilMillis,
          )
      val required =
        AccountabilityLockPolicy.requiredPasswordForScheduleEdit(
          prefs = prefs,
          existingSchedule = existing,
          isCurrentlyActive = isEditingActive,
        )
      val error = verifyRequiredPassword(required, password)
      if (error != null) {
        onResult(error)
        return@launch
      }
      saveScheduleInternal(schedule, copyCurrentAllowlist)
      onResult(null)
    }
  }

  private suspend fun saveScheduleInternal(
    schedule: ScheduleEntity,
    copyCurrentAllowlist: Boolean,
  ) {
    val prefs = repo.getPreferences()
    val safeExtraDays =
      if (prefs.allowExtendedLockDuration) {
        schedule.extraDays.coerceIn(0, MAX_SCHEDULE_EXTRA_DAYS)
      } else {
        0
      }
    val resolvedList = schedule.appListId?.let { repo.getAppListById(it) }
    val uniqueLabel =
      LockEvaluator.resolveUniqueScheduleName(
        rawName = schedule.label,
        existingSchedules = repo.getAllSchedules(),
        excludeScheduleId = schedule.id,
      )
    val normalizedSchedule =
      if (resolvedList != null) {
        schedule.copy(
          label = uniqueLabel,
          extraDays = safeExtraDays,
          useCustomAllowlist = false,
          isBlocklistMode = resolvedList.isBlocklistMode,
        )
      } else {
        schedule.copy(
          label = uniqueLabel,
          extraDays = safeExtraDays,
        )
      }
    val savedId = repo.upsertSchedule(normalizedSchedule)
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
    val now = System.currentTimeMillis()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    ScreenLockController.syncScheduleAlarms(
      context = app,
      schedules = schedules,
      lockAtScheduleStart = prefs.lockAtScheduleStart,
      allowExtendedLockDuration = prefs.allowExtendedLockDuration,
      vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
    )
    val currentSession = repo.getLockSession()
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = currentSession,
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
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = active.isScreenLockModeActive,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    NotificationMuteController.syncOnStateChange(app, active, prefs, now)
    val savedSchedule = repo.getScheduleById(savedId) ?: normalizedSchedule.copy(id = savedId)
    if (savedSchedule.enabled && active.activeSchedule?.id == savedId) {
      ScreenLockController.resetFloatingButtonTempHidden()
    }
    if (active.isAnyLockActive) {
      repo.ensureLockLogSessionActive(
        activeState = active,
        lockSession = currentSession,
        sourceEvent = VaultLockRepository.LOG_SOURCE_USER_ACTION,
        startDetail = "Schedule saved while active",
      )
      LockSessionForegroundService.ensureRunning(app)
    } else {
      repo.syncClosedLogSessionsIfIdle(active, endReason = "Schedule Ended")
      LockSessionForegroundService.stop(app)
    }
    VaultLockAccessibilityService.requestFloatingButtonSync()
    val shouldDeferLock =
      prefs.delayScheduleLockUntilAppCloses &&
        savedSchedule.enabled &&
        active.activeSchedule != null &&
        !active.isLockNowActive &&
        !active.isBlocklistMode &&
        LockEvaluator.isScheduleActiveAt(
          savedSchedule,
          Calendar.getInstance(),
          prefs.allowExtendedLockDuration,
          prefs.vacationPauseUntilMillis,
        ) &&
        ScreenLockController.isMainActivityForeground
    if (shouldDeferLock) {
      ScreenLockController.setDeferredScheduleLockPending(true)
    } else if (active.activeSchedule == null || active.isBlocklistMode) {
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
    viewModelScope.launch {
      val existing = repo.getScheduleById(id) ?: return@launch
      val prefs = repo.getPreferences()
      val currentlyActive =
        LockEvaluator.isScheduleActiveAt(
          existing,
          Calendar.getInstance(),
          prefs.allowExtendedLockDuration,
          prefs.vacationPauseUntilMillis,
        )
      val required =
        AccountabilityLockPolicy.requiredPasswordForScheduleToggle(
          prefs = prefs,
          schedule = existing,
          newEnabled = enabled,
          isCurrentlyActive = currentlyActive,
        )
      if (required != RequiredPasswordKind.NONE) {
        _messages.tryEmit(
          if (required == RequiredPasswordKind.ACCOUNTABILITY) {
            "Accountability password required to turn off this schedule."
          } else {
            "Deactivation password required to turn off an active schedule."
          }
        )
        return@launch
      }
      toggleScheduleInternal(id, enabled)
    }
  }

  fun verifyAndToggleSchedule(
    schedule: ScheduleEntity,
    enabled: Boolean,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val existing = repo.getScheduleById(schedule.id) ?: schedule
      if (enabled && existing.isMultiDay && !prefs.allowExtendedLockDuration) {
        onResult("Enable multi-day locks in Advanced Settings first.")
        return@launch
      }
      val currentlyActive =
        LockEvaluator.isScheduleActiveAt(
          existing,
          Calendar.getInstance(),
          prefs.allowExtendedLockDuration,
          prefs.vacationPauseUntilMillis,
        )
      val required =
        AccountabilityLockPolicy.requiredPasswordForScheduleToggle(
          prefs = prefs,
          schedule = existing,
          newEnabled = enabled,
          isCurrentlyActive = currentlyActive,
        )
      val error = verifyRequiredPassword(required, password)
      if (error != null) {
        onResult(error)
        return@launch
      }
      toggleScheduleInternal(existing.id, enabled)
      onResult(null)
    }
  }

  private suspend fun toggleScheduleInternal(id: Long, enabled: Boolean) {
    val prefs = repo.getPreferences()
    val target = repo.getScheduleById(id)
    if (enabled && target?.isMultiDay == true && !prefs.allowExtendedLockDuration) {
      _messages.tryEmit("Enable multi-day locks in Advanced Settings first.")
      return
    }
    repo.setScheduleEnabled(id, enabled)
    refreshBoundaryClock()
    val now = System.currentTimeMillis()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    ScreenLockController.syncScheduleAlarms(
      context = app,
      schedules = schedules,
      lockAtScheduleStart = prefs.lockAtScheduleStart,
      allowExtendedLockDuration = prefs.allowExtendedLockDuration,
      vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
    )
    if (!enabled) {
      ScreenLockController.cancelScheduleAlarm(app, id)
    }
    val currentSession = repo.getLockSession()
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = currentSession,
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
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = active.isScreenLockModeActive,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    NotificationMuteController.syncOnStateChange(app, active, prefs, now)
    val toggled = repo.getScheduleById(id)
    if (
      enabled &&
        toggled != null &&
        LockEvaluator.isScheduleActiveAt(
          toggled,
          Calendar.getInstance(),
          prefs.allowExtendedLockDuration,
          prefs.vacationPauseUntilMillis,
        )
    ) {
      ScreenLockController.resetFloatingButtonTempHidden()
    }
    if (active.isAnyLockActive) {
      repo.ensureLockLogSessionActive(
        activeState = active,
        lockSession = currentSession,
        sourceEvent = VaultLockRepository.LOG_SOURCE_USER_ACTION,
        startDetail = "Schedule enabled during active window",
      )
      LockSessionForegroundService.ensureRunning(app)
    } else {
      repo.syncClosedLogSessionsIfIdle(active, endReason = "Schedule Disabled")
      LockSessionForegroundService.stop(app)
    }
    VaultLockAccessibilityService.requestFloatingButtonSync()
    val shouldDeferLock =
      enabled &&
        prefs.delayScheduleLockUntilAppCloses &&
        toggled != null &&
        active.activeSchedule != null &&
        !active.isLockNowActive &&
        !active.isBlocklistMode &&
        LockEvaluator.isScheduleActiveAt(
          toggled,
          Calendar.getInstance(),
          prefs.allowExtendedLockDuration,
          prefs.vacationPauseUntilMillis,
        ) &&
        ScreenLockController.isMainActivityForeground
    if (shouldDeferLock) {
      ScreenLockController.setDeferredScheduleLockPending(true)
      _messages.tryEmit("Schedule active — phone will lock once you close Allagí.")
    } else if (active.activeSchedule == null || active.isBlocklistMode) {
      ScreenLockController.setDeferredScheduleLockPending(false)
    }
    VaultLockWidgetUpdater.refreshAllAsync(app)
  }

  fun deleteSchedule(id: Long) {
    viewModelScope.launch {
      val existing = repo.getScheduleById(id) ?: return@launch
      val prefs = repo.getPreferences()
      if (
        AccountabilityLockPolicy.requiredPasswordForScheduleDelete(prefs, existing) ==
          RequiredPasswordKind.ACCOUNTABILITY
      ) {
        _messages.tryEmit("Accountability password required to delete this schedule.")
        return@launch
      }
      deleteScheduleInternal(id)
    }
  }

  fun verifyAndDeleteSchedule(
    schedule: ScheduleEntity,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val existing = repo.getScheduleById(schedule.id) ?: schedule
      val currentlyActive =
        LockEvaluator.isScheduleActiveAt(
          existing,
          Calendar.getInstance(),
          prefs.allowExtendedLockDuration,
          prefs.vacationPauseUntilMillis,
        )
      if (currentlyActive) {
        onResult("Turn off an active schedule before deleting it.")
        return@launch
      }
      val required = AccountabilityLockPolicy.requiredPasswordForScheduleDelete(prefs, existing)
      val error = verifyRequiredPassword(required, password)
      if (error != null) {
        onResult(error)
        return@launch
      }
      deleteScheduleInternal(existing.id)
      onResult(null)
    }
  }

  fun reorderSchedules(orderedIds: List<Long>) {
    if (orderedIds.isEmpty()) return
    viewModelScope.launch {
      repo.reorderSchedules(orderedIds)
    }
  }

  fun verifyAndDeleteSchedules(
    scheduleIds: Collection<Long>,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    val distinctIds = scheduleIds.distinct()
    if (distinctIds.isEmpty()) {
      onResult(null)
      return
    }
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val nowCal = Calendar.getInstance()
      val allExisting = distinctIds.mapNotNull { repo.getScheduleById(it) }
      if (allExisting.isEmpty()) {
        onResult(null)
        return@launch
      }
      val (activeList, deletableList) =
        allExisting.partition {
          LockEvaluator.isScheduleActiveAt(
            it,
            nowCal,
            prefs.allowExtendedLockDuration,
            prefs.vacationPauseUntilMillis,
          )
        }
      if (deletableList.isEmpty()) {
        onResult("Turn off active schedules before deleting them.")
        return@launch
      }
      val needsAccountability =
        deletableList.any {
          AccountabilityLockPolicy.requiredPasswordForScheduleDelete(prefs, it) ==
            RequiredPasswordKind.ACCOUNTABILITY
        }
      val required =
        if (needsAccountability) RequiredPasswordKind.ACCOUNTABILITY
        else RequiredPasswordKind.NONE
      val error = verifyRequiredPassword(required, password)
      if (error != null) {
        onResult(error)
        return@launch
      }
      val deleteIds = deletableList.map { it.id }
      repo.deleteSchedules(deleteIds)
      deleteIds.forEach { ScreenLockController.cancelScheduleAlarm(app, it) }
      refreshBoundaryClock()
      val now = System.currentTimeMillis()
      val schedules = repo.getEnabledSchedules()
      val appLists = repo.getAppLists()
      ScreenLockController.syncScheduleAlarms(
        context = app,
        schedules = schedules,
        lockAtScheduleStart = prefs.lockAtScheduleStart,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
      val active =
        LockEvaluator.evaluateActiveLock(
          lockSession = repo.getLockSession(),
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
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = active.isScreenLockModeActive,
        disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
      )
      NotificationMuteController.syncOnStateChange(app, active, prefs, now)
      if (!active.isAnyLockActive) {
        LockSessionForegroundService.stop(app)
      }
      if (active.activeSchedule == null) {
        ScreenLockController.setDeferredScheduleLockPending(false)
      }
      VaultLockWidgetUpdater.refreshAllAsync(app)
      val deletedCount = deleteIds.size
      val skippedCount = activeList.size
      val summary =
        when {
          skippedCount > 0 ->
            "Deleted $deletedCount ${if (deletedCount == 1) "schedule" else "schedules"} ($skippedCount active skipped)."
          deletedCount == 1 -> "Schedule deleted."
          else -> "Deleted $deletedCount schedules."
        }
      _messages.tryEmit(summary)
      onResult(null)
    }
  }

  private suspend fun deleteScheduleInternal(id: Long) {
    val prefs = repo.getPreferences()
    val existing = repo.getScheduleById(id)
    if (
      existing != null &&
        LockEvaluator.isScheduleActiveAt(
          existing,
          Calendar.getInstance(),
          prefs.allowExtendedLockDuration,
          prefs.vacationPauseUntilMillis,
        )
    ) {
      _messages.tryEmit("Turn off an active schedule before deleting it.")
      return
    }
    repo.deleteSchedule(id)
    ScreenLockController.cancelScheduleAlarm(app, id)
    refreshBoundaryClock()
    val now = System.currentTimeMillis()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    ScreenLockController.syncScheduleAlarms(
      context = app,
      schedules = schedules,
      lockAtScheduleStart = prefs.lockAtScheduleStart,
      allowExtendedLockDuration = prefs.allowExtendedLockDuration,
      vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
    )
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = repo.getLockSession(),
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
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = active.isScreenLockModeActive,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    NotificationMuteController.syncOnStateChange(app, active, prefs, now)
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
    viewModelScope.launch {
      repo.setPreferDeviceAdminLock(enabled)
    }
  }

  fun setLockAtScheduleStart(enabled: Boolean) {
    viewModelScope.launch {
      repo.setLockAtScheduleStart(enabled)
      val schedules = repo.getEnabledSchedules()
      val prefs = repo.getPreferences()
      ScreenLockController.syncScheduleAlarms(
        context = app,
        schedules = schedules,
        lockAtScheduleStart = enabled,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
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

  fun setRequirePasswordToDisableActiveSchedule(enabled: Boolean) {
    viewModelScope.launch {
      repo.setRequirePasswordToDisableActiveSchedule(enabled)
    }
  }

  fun verifyAndSetRequirePasswordToDisableActiveSchedule(
    enabled: Boolean,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (!enabled && isAnyLockCurrentlyActive() && prefs.hasDeactivationPassword) {
        if (!repo.verifyDeactivationPassword(password.orEmpty())) {
          onResult("Incorrect deactivation password.")
          return@launch
        }
      }
      repo.setRequirePasswordToDisableActiveSchedule(enabled)
      onResult(null)
    }
  }

  fun setCooldownMillis(millis: Long) {
    viewModelScope.launch {
      repo.setCooldownMillis(millis)
    }
  }

  fun setBlocklistBlockAction(action: BlocklistBlockAction) {
    viewModelScope.launch {
      repo.setBlocklistBlockAction(action)
    }
  }

  fun setAllowUnprotectedBlockedPopupDeactivate(enabled: Boolean) {
    viewModelScope.launch {
      repo.setAllowUnprotectedBlockedPopupDeactivate(enabled)
    }
  }

  fun setTimeFormatPreference(preference: TimeFormatPreference) {
    viewModelScope.launch {
      repo.setTimeFormatPreference(preference)
      VaultLockWidgetUpdater.refreshAllAsync(app)
      if (isAnyLockCurrentlyActive()) {
        LockSessionForegroundService.ensureRunning(app)
      }
    }
  }

  fun setUsageBaselineWindowDays(days: Int) {
    viewModelScope.launch {
      repo.setUsageBaselineWindowDays(days)
      repo.setUsageBaseline(-1L, 0L)
      refreshUsageStats(usageRangeDaysFlow.value)
    }
  }

  fun resetUsageTracking() {
    viewModelScope.launch {
      repo.resetUsageTracking()
      refreshUsageStats(usageRangeDaysFlow.value)
      _messages.tryEmit("Screen time tracking reset.")
    }
  }

  fun setStatsAppIncluded(packageName: String, included: Boolean) {
    viewModelScope.launch {
      repo.setStatsAppExcluded(packageName = packageName, excluded = !included)
      refreshUsageStats(usageRangeDaysFlow.value)
    }
  }

  fun resetStatsExcludedApps() {
    viewModelScope.launch {
      repo.setStatsExcludedPackages(emptySet())
      refreshUsageStats(usageRangeDaysFlow.value)
    }
  }

  fun setFloatingDrawerButtonEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repo.setFloatingDrawerButtonEnabled(enabled)
      if (enabled) {
        ScreenLockController.resetFloatingButtonTempHidden()
      }
      VaultLockAccessibilityService.requestFloatingButtonSync()
    }
  }

  fun setDrawerAccessMode(mode: DrawerAccessMode) {
    viewModelScope.launch {
      repo.setDrawerAccessMode(mode)
    }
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
    viewModelScope.launch {
      repo.setGuardAndroidSettings(enabled)
    }
  }

  fun setPreLockDelaySeconds(seconds: Int) {
    viewModelScope.launch {
      repo.setPreLockDelaySeconds(seconds)
    }
  }

  fun setWarnZeroAllowedApps(enabled: Boolean) {
    viewModelScope.launch {
      repo.setWarnZeroAllowedApps(enabled)
    }
  }

  fun addCustomDurationPreset(minutes: Int) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val maxMinutes =
        if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
        else STANDARD_MAX_DURATION_MINUTES
      val clamped = minutes.coerceIn(1, maxMinutes)
      repo.setCustomDurationPresets(prefs.customDurationPresets + clamped)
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
    viewModelScope.launch {
      repo.setDrawerSortMode(mode)
    }
  }

  fun setAppListDrawerSortMode(appListId: Long, mode: DrawerSortMode) {
    viewModelScope.launch {
      repo.setAppListDrawerSortMode(appListId, mode)
    }
  }

  fun createDrawerFolder(appListId: Long, name: String) {
    viewModelScope.launch {
      repo.createDrawerFolder(appListId, name)
      _messages.tryEmit("Folder created.")
    }
  }

  fun renameDrawerFolder(folderId: Long, name: String) {
    viewModelScope.launch {
      repo.renameDrawerFolder(folderId, name)
    }
  }

  fun setDrawerFolderHidden(folderId: Long, hidden: Boolean) {
    viewModelScope.launch {
      repo.setDrawerFolderHidden(folderId, hidden)
    }
  }

  fun deleteDrawerFolder(folderId: Long) {
    viewModelScope.launch {
      repo.deleteDrawerFolder(folderId)
      _messages.tryEmit("Folder removed. Apps moved to top level.")
    }
  }

  fun moveDrawerFolder(appListId: Long, folderId: Long, delta: Int) {
    viewModelScope.launch {
      repo.setAppListDrawerSortMode(appListId, DrawerSortMode.CUSTOM)
      repo.moveDrawerFolder(appListId, folderId, delta)
    }
  }

  fun moveTopLevelDrawerItem(
    appListId: Long,
    orderedTopKeys: List<String>,
    itemKey: String,
    delta: Int,
  ) {
    viewModelScope.launch {
      repo.setAppListDrawerSortMode(appListId, DrawerSortMode.CUSTOM)
      repo.moveTopLevelDrawerItem(appListId, orderedTopKeys, itemKey, delta)
    }
  }

  fun setDrawerAppHidden(appListId: Long, packageName: String, hidden: Boolean) {
    viewModelScope.launch {
      repo.setDrawerAppHidden(appListId, packageName, hidden)
    }
  }

  fun setDrawerAppFolder(appListId: Long, packageName: String, folderId: Long?) {
    viewModelScope.launch {
      repo.setDrawerAppFolder(appListId, packageName, folderId)
    }
  }

  fun moveDrawerApp(
    appListId: Long,
    orderedGroupPackages: List<String>,
    packageName: String,
    delta: Int,
  ) {
    viewModelScope.launch {
      repo.setAppListDrawerSortMode(appListId, DrawerSortMode.CUSTOM)
      repo.moveDrawerApp(appListId, orderedGroupPackages, packageName, delta)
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
      ScreenLockController.syncScheduleAlarms(
        context = app,
        schedules = schedules,
        lockAtScheduleStart = lockAtScheduleStart,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = isScreenLockCurrentlyActive(),
        disableFaceUnlock = disableFaceUnlockWhileLocked,
      )
      _messages.tryEmit("Lock settings saved.")
    }
  }

  fun setAllowExtendedLockDuration(enabled: Boolean) {
    viewModelScope.launch {
      applyAllowExtendedLockDuration(enabled)
    }
  }

  fun verifyAndDisableExtendedLockDuration(password: String?, onResult: (String?) -> Unit) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val hasActiveMultiDaySchedule =
        uiState.value.schedules.any { it.isMultiDay && uiState.value.activeScheduleIds.contains(it.id) }
      if (
        hasActiveMultiDaySchedule &&
          prefs.hasDeactivationPassword &&
          prefs.requirePasswordToDisableActiveSchedule
      ) {
        if (!repo.verifyDeactivationPassword(password.orEmpty())) {
          onResult("Incorrect deactivation password.")
          return@launch
        }
      }
      applyAllowExtendedLockDuration(false)
      onResult(null)
    }
  }

  private suspend fun applyAllowExtendedLockDuration(enabled: Boolean) {
    val prefs = repo.getPreferences()
    repo.setAllowExtendedLockDuration(enabled)
    if (!enabled) {
      if (filterStateFlow.value.selectedDurationMinutes > STANDARD_MAX_DURATION_MINUTES) {
        filterStateFlow.value =
          filterStateFlow.value.copy(selectedDurationMinutes = DEFAULT_QUICK_LOCK_DURATION_MINUTES)
      }
      val sanitizedPresets =
        prefs.customDurationPresets
          .filter { it in 1..STANDARD_MAX_DURATION_MINUTES }
          .ifEmpty { DEFAULT_LOCK_DURATION_PRESETS }
      if (sanitizedPresets != prefs.customDurationPresets) {
        repo.setCustomDurationPresets(sanitizedPresets)
      }
      WidgetConfigStore.revertMultiDayConfigsToDefault(app)
    }
    refreshBoundaryClock()
    val now = System.currentTimeMillis()
    val updatedPrefs = repo.getPreferences()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    val session = repo.getLockSession()
    ScreenLockController.syncScheduleAlarms(
      context = app,
      schedules = schedules,
      lockAtScheduleStart = updatedPrefs.lockAtScheduleStart,
      allowExtendedLockDuration = updatedPrefs.allowExtendedLockDuration,
      vacationPauseUntilMillis = updatedPrefs.vacationPauseUntilMillis,
    )
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = session,
        schedules = schedules,
        nowMillis = now,
        separateAllowlists = updatedPrefs.separateAllowlists,
        lockNowFilterMode = updatedPrefs.lockNowFilterMode,
        appLists = appLists,
        lockNowSelectedListId = updatedPrefs.lockNowAppListId,
        defaultAppListId = updatedPrefs.defaultAppListId,
        allowExtendedLockDuration = updatedPrefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = updatedPrefs.vacationPauseUntilMillis,
      )
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = active.isScreenLockModeActive,
      disableFaceUnlock = updatedPrefs.disableFaceUnlockWhileLocked,
    )
    NotificationMuteController.syncOnStateChange(app, active, updatedPrefs, now)
    if (active.isAnyLockActive) {
      LockSessionForegroundService.ensureRunning(app)
    } else {
      LockSessionForegroundService.stop(app)
    }
    if (active.activeSchedule == null || active.isBlocklistMode) {
      ScreenLockController.setDeferredScheduleLockPending(false)
    }
    VaultLockWidgetUpdater.refreshAllAsync(app)
  }

  fun setAppTheme(theme: AppThemeOption, systemInDarkTheme: Boolean = AppIconManager.isSystemInDarkMode(app)) {
    viewModelScope.launch {
      repo.setAppTheme(theme)
      repo.setFollowSystemTheme(false)
      evaluatePendingIconPrompt(systemInDarkTheme)
    }
  }

  fun setFollowSystemTheme(
    enabled: Boolean,
    systemInDarkTheme: Boolean = AppIconManager.isSystemInDarkMode(app),
  ) {
    viewModelScope.launch {
      repo.setFollowSystemTheme(enabled)
      evaluatePendingIconPrompt(systemInDarkTheme)
    }
  }

  fun setCustomThemePalette(
    palette: CustomThemePalette,
    activateCustomTheme: Boolean = true,
    systemInDarkTheme: Boolean = AppIconManager.isSystemInDarkMode(app),
  ) {
    viewModelScope.launch {
      repo.setCustomThemePalette(palette.sanitized())
      if (activateCustomTheme) {
        repo.setAppTheme(AppThemeOption.CUSTOM)
        repo.setFollowSystemTheme(false)
      }
      evaluatePendingIconPrompt(systemInDarkTheme)
    }
  }

  fun setThemedAppIconEnabled(enabled: Boolean, systemInDarkTheme: Boolean) {
    viewModelScope.launch {
      repo.setThemedAppIconEnabled(enabled)
      evaluatePendingIconPrompt(systemInDarkTheme)
    }
  }

  fun setCustomAppIconKey(iconKey: String?, systemInDarkTheme: Boolean) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (!prefs.themedAppIconEnabled) {
        repo.setThemedAppIconEnabled(true)
      }
      repo.setCustomAppIconKey(iconKey)
      evaluatePendingIconPrompt(systemInDarkTheme)
    }
  }

  fun dismissIconRestartPrompt() {
    _iconRestartPromptPreset.value = null
  }

  fun applyPendingIconNowAndRestart(
    activity: Activity,
    systemInDarkTheme: Boolean,
    returnCosmeticsScrollTo: String? = AppIconManager.DEFAULT_RETURN_COSMETICS_SCROLL_TO,
  ) {
    _iconRestartPromptPreset.value = null
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      val target =
        AppIconPreset.resolveActivePreset(
          themedIconEnabled = prefs.themedAppIconEnabled,
          appTheme = prefs.appTheme,
          followSystemTheme = prefs.followSystemTheme,
          systemInDarkTheme = systemInDarkTheme,
          customPalette = prefs.customThemePalette,
          customAppIconKey = prefs.customAppIconKey,
        )
      AppIconManager.applyLauncherIconAndRestart(
        activity = activity,
        target = target,
        returnCosmeticsScrollTo = returnCosmeticsScrollTo,
      )
    }
  }

  private suspend fun evaluatePendingIconPrompt(systemInDarkTheme: Boolean) {
    val prefs = repo.getPreferences()
    val desired =
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = prefs.themedAppIconEnabled,
        appTheme = prefs.appTheme,
        followSystemTheme = prefs.followSystemTheme,
        systemInDarkTheme = systemInDarkTheme,
        customPalette = prefs.customThemePalette,
        customAppIconKey = prefs.customAppIconKey,
      )
    val (currentActive, needsUpdate) =
      withContext(Dispatchers.Default) {
        AppIconManager.getCurrentlyActivePreset(app) to
          AppIconManager.needsLauncherIconUpdate(app, desired)
      }
    _activeLauncherIcon.value = currentActive
    _iconRestartPromptPreset.value = if (needsUpdate) desired else null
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
    verifyAndImportBackupFromUri(context = context, uri = uri, password = null) { err ->
      if (err != null) _messages.tryEmit(err)
    }
  }

  fun verifyAndImportBackupFromUri(
    context: Context,
    uri: Uri,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    viewModelScope.launch {
      if (isAnyLockCurrentlyActive()) {
        val msg = "End any active lock or schedule before importing a backup."
        _messages.tryEmit(msg)
        onResult(msg)
        return@launch
      }
      val prefs = repo.getPreferences()
      if (AccountabilityLockPolicy.requiresAccountabilityForBackupImport(prefs)) {
        val error = verifyRequiredPassword(RequiredPasswordKind.ACCOUNTABILITY, password)
        if (error != null) {
          onResult(error)
          return@launch
        }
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
          if (!restored.preferences.allowExtendedLockDuration) {
            if (filterStateFlow.value.selectedDurationMinutes > STANDARD_MAX_DURATION_MINUTES) {
              filterStateFlow.value =
                filterStateFlow.value.copy(selectedDurationMinutes = DEFAULT_QUICK_LOCK_DURATION_MINUTES)
            }
            WidgetConfigStore.revertMultiDayConfigsToDefault(app)
          }
          refreshBoundaryClock()
          val enabledSchedules = repo.getEnabledSchedules()
          ScreenLockController.syncScheduleAlarms(
            context = app,
            schedules = enabledSchedules,
            lockAtScheduleStart = restored.preferences.lockAtScheduleStart,
            allowExtendedLockDuration = restored.preferences.allowExtendedLockDuration,
            vacationPauseUntilMillis = restored.preferences.vacationPauseUntilMillis,
          )
          NotificationMuteController.syncOnStateChange(
            app,
            ActiveLockState(),
            restored.preferences,
          )
          refreshSystemStatus(app)
          VaultLockWidgetUpdater.refreshAllAsync(app)
          evaluatePendingIconPrompt(AppIconManager.isSystemInDarkMode(app))
          _messages.tryEmit(
            "Imported ${restored.schedules.size} schedules, ${restored.drawerFolders.size} folders & settings."
          )
          onResult(null)
        }
        .onFailure { err ->
          val msg = "Import failed: ${err.message ?: "Invalid backup file"}"
          _messages.tryEmit(msg)
          onResult(msg)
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

  private data class DrawerDataSnapshot(
    val folders: List<DrawerFolderEntity>,
    val aggregatedConfigs: Map<String, DrawerAppConfigEntity>,
    val foldersByListId: Map<Long, List<DrawerFolderEntity>>,
    val configsByListId: Map<Long, Map<String, DrawerAppConfigEntity>>,
    val dayStats: List<LockDayStatEntity>,
  )

  private data class StatsAndLogSnapshot(
    val report: UsageComparisonReport,
    val appUsageMillisByPackage: Map<String, Long>,
    val isLoadingUsageStats: Boolean,
    val lockLogSessions: List<LockLogSessionWithEvents>,
  )
}

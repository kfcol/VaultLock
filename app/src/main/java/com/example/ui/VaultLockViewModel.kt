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
import com.example.data.DrawerAppConfigEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.InstalledAppInfo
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
  val allowedPackagesByScope: Map<String, Set<String>> = emptyMap(),
  val lockNowAllowedPackages: Set<String> = emptySet(),
  val scheduledAllowedPackages: Set<String> = emptySet(),
  val alwaysAllowedPackages: Set<String> = emptySet(),
  val installedApps: List<InstalledAppInfo> = emptyList(),
  val isLoadingApps: Boolean = true,
  val selectedAllowlistScopeKey: String = AllowlistScope.LOCK_NOW.storageKey,
  val allowlistSearchQuery: String = "",
  val showSystemAppsInAllowlist: Boolean = false,
  val showOnlyAllowedInAllowlist: Boolean = false,
  val selectedDurationMinutes: Int = 30,
  val preLockCountdownSeconds: Int? = null,
  val preferences: VaultLockPreferences = VaultLockPreferences(),
  val preferencesLoaded: Boolean = false,
  val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
  val drawerFolders: List<DrawerFolderEntity> = emptyList(),
  val drawerAppConfigs: Map<String, DrawerAppConfigEntity> = emptyMap(),
)

private data class FilterState(
  val scopeKey: String = AllowlistScope.LOCK_NOW.storageKey,
  val query: String = "",
  val showSystem: Boolean = false,
  val onlyAllowed: Boolean = false,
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
  private var preLockCountdownJob: Job? = null

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val messages = _messages.asSharedFlow()

  private val coreDataFlow =
    combine(
      boundaryClockFlow,
      repo.observeLockSession(),
      repo.observeSchedules(),
      repo.observeAllAllowedApps(),
      repo.preferencesFlow,
    ) { values ->
      val now = values[0] as Long
      val session = values[1] as LockSessionEntity?
      @Suppress("UNCHECKED_CAST")
      val schedules = values[2] as List<ScheduleEntity>
      @Suppress("UNCHECKED_CAST")
      val allAllowedRows = values[3] as List<AllowedAppEntity>
      val prefs = values[4] as VaultLockPreferences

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
        )
      val cal = Calendar.getInstance().apply { timeInMillis = now }
      val activeSchedIds =
        schedules.asSequence().filter { LockEvaluator.isScheduleActiveAt(it, cal) }.map { it.id }.toSet()

      CoreDataSnapshot(
        session = session,
        activeLockState = activeState,
        activeScheduleIds = activeSchedIds,
        schedules = schedules,
        allowedByScope = allowedByScope,
        prefs = prefs,
      )
    }

  private val drawerDataFlow =
    combine(
      repo.observeDrawerFolders(),
      repo.observeDrawerAppConfigs(),
    ) { folders, configs ->
      folders to configs.associateBy { it.packageName }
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

  val uiState: StateFlow<VaultLockUiState> =
    combine(
      coreDataFlow,
      auxUiFlow,
      drawerDataFlow,
    ) { core, aux, drawer ->
      val lockNowAllowed = core.allowedByScope[AllowlistScope.LOCK_NOW.storageKey].orEmpty()
      val scheduledAllowed = core.allowedByScope[AllowlistScope.SCHEDULED.storageKey].orEmpty()
      val validScheduleKeys =
        core.schedules
          .filter { it.useCustomAllowlist }
          .map { AllowlistScope.scheduleScopeKey(it.id) }
          .toSet()

      val resolvedScopeKey =
        when {
          aux.filter.scopeKey == AllowlistScope.LOCK_NOW.storageKey -> AllowlistScope.LOCK_NOW.storageKey
          aux.filter.scopeKey == AllowlistScope.SCHEDULED.storageKey && core.prefs.separateAllowlists ->
            AllowlistScope.SCHEDULED.storageKey
          aux.filter.scopeKey in validScheduleKeys -> aux.filter.scopeKey
          else -> AllowlistScope.LOCK_NOW.storageKey
        }

      VaultLockUiState(
        lockSession = core.session,
        activeLockState = core.activeLockState,
        activeScheduleIds = core.activeScheduleIds,
        schedules = core.schedules,
        allowedPackagesByScope = core.allowedByScope,
        lockNowAllowedPackages = lockNowAllowed,
        scheduledAllowedPackages = scheduledAllowed,
        alwaysAllowedPackages = aux.alwaysAllowed,
        installedApps = aux.apps,
        isLoadingApps = aux.loadingApps,
        selectedAllowlistScopeKey = resolvedScopeKey,
        allowlistSearchQuery = aux.filter.query,
        showSystemAppsInAllowlist = aux.filter.showSystem,
        showOnlyAllowedInAllowlist = aux.filter.onlyAllowed,
        selectedDurationMinutes = aux.filter.selectedDurationMinutes,
        preLockCountdownSeconds = aux.preLockCountdownSeconds,
        preferences = core.prefs,
        preferencesLoaded = true,
        systemStatus = aux.sysStatus,
        drawerFolders = drawer.first,
        drawerAppConfigs = drawer.second,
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
      val now = System.currentTimeMillis()
      val session = repo.getLockSession()
      val schedules = repo.getEnabledSchedules()
      val prefs = repo.getPreferences()
      if (session != null && session.endTimeMillis <= now) {
        repo.clearLockNowSession()
      }
      val active =
        LockEvaluator.evaluateActiveLock(session, schedules, now, prefs.separateAllowlists)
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
        val session = repo.getLockSession()
        if (session != null && session.endTimeMillis <= now) {
          repo.clearLockNowSession()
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
    LockSessionForegroundService.ensureRunning(app)
    VaultLockWidgetUpdater.refreshAllAsync(app)
    val locked =
      ScreenLockController.triggerImmediateLock(
        context = app,
        preferDeviceAdmin = prefs.preferDeviceAdminLock,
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
    val prefs = repo.getPreferences()
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = null,
        schedules = schedules,
        nowMillis = System.currentTimeMillis(),
        separateAllowlists = prefs.separateAllowlists,
      )
    if (!active.isAnyLockActive) {
      LockSessionForegroundService.stop(app)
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
      val enabledSchedules = repo.getEnabledSchedules()
      enabledSchedules.forEach { ScreenLockController.cancelScheduleAlarm(app, it.id) }
      repo.deactivateAllLocksAndSchedules()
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
    val prefs = repo.getPreferences()
    return LockEvaluator.evaluateActiveLock(
      lockSession = session,
      schedules = schedules,
      nowMillis = now,
      separateAllowlists = prefs.separateAllowlists,
    ).isAnyLockActive
  }

  fun setAllowlistScopeKey(scopeKey: String) {
    filterStateFlow.value = filterStateFlow.value.copy(scopeKey = scopeKey)
  }

  fun setAllowlistSearchQuery(query: String) {
    filterStateFlow.value = filterStateFlow.value.copy(query = query)
  }

  fun setShowSystemApps(show: Boolean) {
    filterStateFlow.value = filterStateFlow.value.copy(showSystem = show)
  }

  fun setShowOnlyAllowed(onlyAllowed: Boolean) {
    filterStateFlow.value = filterStateFlow.value.copy(onlyAllowed = onlyAllowed)
  }

  fun toggleAppAllowed(packageName: String, scopeKey: String, allowed: Boolean) {
    viewModelScope.launch { repo.setAppAllowed(packageName, scopeKey, allowed) }
  }

  fun selectAllFilteredApps(packageNames: List<String>, scopeKey: String, scopeLabel: String) {
    viewModelScope.launch {
      repo.selectAllApps(packageNames, scopeKey)
      _messages.tryEmit("Allowed ${packageNames.size} apps for $scopeLabel.")
    }
  }

  fun selectNoApps(scopeKey: String, scopeLabel: String) {
    viewModelScope.launch {
      repo.selectNoApps(scopeKey)
      _messages.tryEmit("Cleared $scopeLabel allowlist.")
    }
  }

  fun copyAllowlist(
    fromScopeKey: String,
    toScopeKey: String,
    fromLabel: String,
    toLabel: String,
  ) {
    viewModelScope.launch {
      repo.copyAllowlist(fromScopeKey, toScopeKey)
      _messages.tryEmit("Copied $fromLabel allowlist to $toLabel.")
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
    val savedId = repo.upsertSchedule(schedule)
    val prefs = repo.getPreferences()
    if (schedule.useCustomAllowlist && copyCurrentAllowlist) {
      val targetKey = AllowlistScope.scheduleScopeKey(savedId)
      if (repo.getAllowedPackages(targetKey).isEmpty()) {
        val sourceKey =
          if (prefs.separateAllowlists) AllowlistScope.SCHEDULED.storageKey
          else AllowlistScope.LOCK_NOW.storageKey
        repo.copyAllowlist(sourceKey, targetKey)
      }
    }
    refreshBoundaryClock()
    val schedules = repo.getEnabledSchedules()
    ScreenLockController.syncScheduleAlarms(app, schedules, prefs.lockAtScheduleStart)
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = repo.getLockSession(),
        schedules = schedules,
        nowMillis = System.currentTimeMillis(),
        separateAllowlists = prefs.separateAllowlists,
      )
    if (active.isAnyLockActive) {
      LockSessionForegroundService.ensureRunning(app)
    }
    VaultLockWidgetUpdater.refreshAllAsync(app)
    if (schedule.reminderMinutesBefore > 0 && !PermissionStatusHelper.areNotificationsGranted(app)) {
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
      )
    if (active.isAnyLockActive) {
      LockSessionForegroundService.ensureRunning(app)
    } else {
      LockSessionForegroundService.stop(app)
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
    val prefs = repo.getPreferences()
    ScreenLockController.syncScheduleAlarms(app, schedules, prefs.lockAtScheduleStart)
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = repo.getLockSession(),
        schedules = schedules,
        nowMillis = System.currentTimeMillis(),
        separateAllowlists = prefs.separateAllowlists,
      )
    if (!active.isAnyLockActive) {
      LockSessionForegroundService.stop(app)
    }
    VaultLockWidgetUpdater.refreshAllAsync(app)
    _messages.tryEmit("Schedule deleted.")
  }

  fun setSeparateAllowlists(enabled: Boolean) {
    viewModelScope.launch { repo.setSeparateAllowlists(enabled) }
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

  fun deleteDrawerFolder(folderId: Long) {
    viewModelScope.launch {
      repo.deleteDrawerFolder(folderId)
      _messages.tryEmit("Folder removed. Apps moved to top level.")
    }
  }

  fun moveDrawerFolder(folderId: Long, delta: Int) {
    viewModelScope.launch { repo.moveDrawerFolder(folderId, delta) }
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
            "Exported ${snapshot.schedules.size} schedules, ${snapshot.drawerFolders.size} folders & settings."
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

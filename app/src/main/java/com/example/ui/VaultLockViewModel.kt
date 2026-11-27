package com.example.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.VaultLockApp
import com.example.data.AllowlistScope
import com.example.data.DrawerAppConfigEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.InstalledAppInfo
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import com.example.data.VaultLockPreferences
import com.example.domain.ActiveLockState
import com.example.domain.AlwaysAllowedPackages
import com.example.domain.LockEvaluator
import com.example.domain.PermissionStatusHelper
import com.example.domain.SystemStatusSnapshot
import com.example.service.LockSessionForegroundService
import com.example.service.ScreenLockController
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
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
  val lockNowAllowedPackages: Set<String> = emptySet(),
  val scheduledAllowedPackages: Set<String> = emptySet(),
  val alwaysAllowedPackages: Set<String> = emptySet(),
  val installedApps: List<InstalledAppInfo> = emptyList(),
  val isLoadingApps: Boolean = true,
  val activeAllowlistTab: AllowlistScope = AllowlistScope.LOCK_NOW,
  val allowlistSearchQuery: String = "",
  val showSystemAppsInAllowlist: Boolean = false,
  val showOnlyAllowedInAllowlist: Boolean = false,
  val selectedDurationMinutes: Int = 30,
  val preferences: VaultLockPreferences = VaultLockPreferences(),
  val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
  val drawerFolders: List<DrawerFolderEntity> = emptyList(),
  val drawerAppConfigs: Map<String, DrawerAppConfigEntity> = emptyMap(),
)

private data class FilterState(
  val tab: AllowlistScope = AllowlistScope.LOCK_NOW,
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

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val messages = _messages.asSharedFlow()

  private val coreDataFlow =
    combine(
      boundaryClockFlow,
      repo.observeLockSession(),
      repo.observeSchedules(),
      repo.observeAllowedPackages(AllowlistScope.LOCK_NOW),
      repo.observeAllowedPackages(AllowlistScope.SCHEDULED),
      repo.preferencesFlow,
    ) { values ->
      val now = values[0] as Long
      val session = values[1] as LockSessionEntity?
      @Suppress("UNCHECKED_CAST")
      val schedules = values[2] as List<ScheduleEntity>
      @Suppress("UNCHECKED_CAST")
      val lockNowAllowed = values[3] as Set<String>
      @Suppress("UNCHECKED_CAST")
      val scheduledAllowed = values[4] as Set<String>
      val prefs = values[5] as VaultLockPreferences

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
        lockNowAllowed = lockNowAllowed,
        scheduledAllowed = scheduledAllowed,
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
    ) { values ->
      @Suppress("UNCHECKED_CAST")
      val apps = values[0] as List<InstalledAppInfo>
      val loadingApps = values[1] as Boolean
      @Suppress("UNCHECKED_CAST")
      val alwaysAllowed = values[2] as Set<String>
      val sysStatus = values[3] as SystemStatusSnapshot
      val filter = values[4] as FilterState
      AuxUiSnapshot(apps, loadingApps, alwaysAllowed, sysStatus, filter)
    }

  val uiState: StateFlow<VaultLockUiState> =
    combine(
      coreDataFlow,
      auxUiFlow,
      drawerDataFlow,
    ) { core, aux, drawer ->
      VaultLockUiState(
        lockSession = core.session,
        activeLockState = core.activeLockState,
        activeScheduleIds = core.activeScheduleIds,
        schedules = core.schedules,
        lockNowAllowedPackages = core.lockNowAllowed,
        scheduledAllowedPackages = core.scheduledAllowed,
        alwaysAllowedPackages = aux.alwaysAllowed,
        installedApps = aux.apps,
        isLoadingApps = aux.loadingApps,
        activeAllowlistTab = aux.filter.tab,
        allowlistSearchQuery = aux.filter.query,
        showSystemAppsInAllowlist = aux.filter.showSystem,
        showOnlyAllowedInAllowlist = aux.filter.onlyAllowed,
        selectedDurationMinutes = aux.filter.selectedDurationMinutes,
        preferences = core.prefs,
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
    filterStateFlow.value =
      filterStateFlow.value.copy(selectedDurationMinutes = minutes.coerceIn(1, 24 * 60))
  }

  fun startLockNowSession() {
    val minutes = filterStateFlow.value.selectedDurationMinutes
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

    viewModelScope.launch {
      val prefs = repo.getPreferences()
      repo.startLockNowSession(minutes)
      refreshBoundaryClock()
      LockSessionForegroundService.ensureRunning(app)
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
    _messages.tryEmit("Lock Now session ended.")
  }

  fun verifyAndDeactivateAll(password: String?, onResult: (String?) -> Unit) {
    viewModelScope.launch {
      val prefs = repo.getPreferences()
      if (prefs.hasDeactivationPassword && !repo.verifyDeactivationPassword(password.orEmpty())) {
        onResult("Incorrect deactivation password.")
        return@launch
      }
      val enabledSchedules = repo.getEnabledSchedules()
      enabledSchedules.forEach { ScreenLockController.cancelScheduleAlarm(app, it.id) }
      repo.deactivateAllLocksAndSchedules()
      LockSessionForegroundService.stop(app)
      refreshBoundaryClock()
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

  fun setAllowlistTab(scope: AllowlistScope) {
    filterStateFlow.value = filterStateFlow.value.copy(tab = scope)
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

  fun toggleAppAllowed(packageName: String, scope: AllowlistScope, allowed: Boolean) {
    viewModelScope.launch { repo.setAppAllowed(packageName, scope, allowed) }
  }

  fun selectAllFilteredApps(packageNames: List<String>, scope: AllowlistScope) {
    viewModelScope.launch {
      repo.selectAllApps(packageNames, scope)
      _messages.tryEmit("Allowed ${packageNames.size} apps for ${scope.displayTitle}.")
    }
  }

  fun selectNoApps(scope: AllowlistScope) {
    viewModelScope.launch {
      repo.selectNoApps(scope)
      _messages.tryEmit("Cleared ${scope.displayTitle} allowlist.")
    }
  }

  fun copyAllowlist(from: AllowlistScope, to: AllowlistScope) {
    viewModelScope.launch {
      repo.copyAllowlist(from, to)
      _messages.tryEmit("Copied ${from.displayTitle} allowlist to ${to.displayTitle}.")
    }
  }

  fun saveSchedule(schedule: ScheduleEntity) {
    viewModelScope.launch { saveScheduleInternal(schedule) }
  }

  fun verifyAndSaveSchedule(
    schedule: ScheduleEntity,
    password: String?,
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
      saveScheduleInternal(schedule)
      onResult(null)
    }
  }

  private suspend fun saveScheduleInternal(schedule: ScheduleEntity) {
    repo.upsertSchedule(schedule)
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
    if (active.isAnyLockActive) {
      LockSessionForegroundService.ensureRunning(app)
    }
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

  private data class CoreDataSnapshot(
    val session: LockSessionEntity?,
    val activeLockState: ActiveLockState,
    val activeScheduleIds: Set<Long>,
    val schedules: List<ScheduleEntity>,
    val lockNowAllowed: Set<String>,
    val scheduledAllowed: Set<String>,
    val prefs: VaultLockPreferences,
  )

  private data class AuxUiSnapshot(
    val apps: List<InstalledAppInfo>,
    val loadingApps: Boolean,
    val alwaysAllowed: Set<String>,
    val sysStatus: SystemStatusSnapshot,
    val filter: FilterState,
  )
}

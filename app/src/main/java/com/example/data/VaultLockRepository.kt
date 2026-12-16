package com.example.data

import android.content.Context
import com.example.domain.ActiveLockState
import com.example.domain.AppThemeOption
import com.example.domain.CustomThemePalette
import com.example.domain.FocusStatsCalculator
import com.example.domain.LockEvaluator
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.VaultLockBackupData
import com.example.domain.formatDurationHuman
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DeactivateActiveResult(
  val clearedLockNow: Boolean,
  val deactivatedScheduleIds: List<Long>,
  val remainingEnabledSchedules: List<ScheduleEntity>,
)

class VaultLockRepository(
  private val dao: VaultLockDao,
  private val prefsRepo: UserPreferencesRepository,
) {
  private val lockLogMutex = Mutex()
  val preferencesFlow: Flow<VaultLockPreferences> = prefsRepo.preferencesFlow

  fun observeAllowedPackages(scope: AllowlistScope): Flow<Set<String>> =
    dao.observeAllowedPackages(scope.storageKey).map { it.toSet() }

  fun observeAllAllowedApps(): Flow<List<AllowedAppEntity>> = dao.observeAllAllowedApps()

  fun observeAppLists(): Flow<List<AppListEntity>> = dao.observeAppLists()

  fun observeSchedules(): Flow<List<ScheduleEntity>> = dao.observeSchedules()

  fun observeLockSession(): Flow<LockSessionEntity?> = dao.observeLockSession()

  fun observeDrawerFolders(): Flow<List<DrawerFolderEntity>> = dao.observeDrawerFolders()

  fun observeDrawerFoldersForList(appListId: Long): Flow<List<DrawerFolderEntity>> =
    dao.observeDrawerFoldersForList(appListId)

  fun observeDrawerAppConfigs(): Flow<List<DrawerAppConfigEntity>> = dao.observeDrawerAppConfigs()

  fun observeDrawerAppConfigsForList(appListId: Long): Flow<List<DrawerAppConfigEntity>> =
    dao.observeDrawerAppConfigsForList(appListId)

  fun observeLockDayStats(): Flow<List<LockDayStatEntity>> = dao.observeLockDayStats()

  @OptIn(ExperimentalCoroutinesApi::class)
  fun observeRecentLockLogSessions(): Flow<List<LockLogSessionWithEvents>> =
    prefsRepo.preferencesFlow
      .map { it.lockEventLogLimit }
      .distinctUntilChanged()
      .flatMapLatest { limit ->
        if (limit <= 0) dao.observeAllLockLogSessions()
        else dao.observeRecentLockLogSessions(limit)
      }

  suspend fun clearLockLog() {
    lockLogMutex.withLock {
      dao.clearAllLockLogSessions()
    }
  }

  suspend fun getLockSession(): LockSessionEntity? = dao.getLockSession()

  suspend fun getAllSchedules(): List<ScheduleEntity> = dao.getAllSchedules()

  suspend fun getEnabledSchedules(): List<ScheduleEntity> = dao.getEnabledSchedules()

  suspend fun getScheduleById(id: Long): ScheduleEntity? = dao.getScheduleById(id)

  suspend fun getAppLists(): List<AppListEntity> = dao.getAllAppLists()

  suspend fun getAppListById(id: Long): AppListEntity? = dao.getAppListById(id)

  suspend fun getAllowedPackages(scope: AllowlistScope): Set<String> =
    dao.getAllowedPackages(scope.storageKey).toSet()

  suspend fun getAllowedPackages(scopeKey: String): Set<String> =
    dao.getAllowedPackages(scopeKey).toSet()

  suspend fun getDrawerFolders(): List<DrawerFolderEntity> = dao.getDrawerFolders()

  suspend fun getDrawerAppConfigs(): List<DrawerAppConfigEntity> = dao.getDrawerAppConfigs()

  suspend fun getLockDayStats(): List<LockDayStatEntity> = dao.getLockDayStats()

  suspend fun getPreferences(): VaultLockPreferences = prefsRepo.preferencesFlow.first()

  suspend fun setAppAllowed(packageName: String, scope: AllowlistScope, allowed: Boolean) {
    setAppAllowed(packageName, scope.storageKey, allowed)
  }

  suspend fun setAppAllowed(packageName: String, scopeKey: String, allowed: Boolean) {
    if (allowed) {
      dao.insertAllowedApp(AllowedAppEntity(packageName = packageName, scope = scopeKey))
    } else {
      dao.deleteAllowedApp(packageName = packageName, scope = scopeKey)
    }
  }

  suspend fun selectAllApps(packageNames: List<String>, scope: AllowlistScope) {
    selectAllApps(packageNames, scope.storageKey)
  }

  suspend fun selectAllApps(packageNames: List<String>, scopeKey: String) {
    if (packageNames.isEmpty()) return
    val now = System.currentTimeMillis()
    val entities =
      packageNames.map { pkg ->
        AllowedAppEntity(packageName = pkg, scope = scopeKey, addedAtMillis = now)
      }
    dao.insertAllowedApps(entities)
  }

  suspend fun selectNoApps(scope: AllowlistScope) {
    selectNoApps(scope.storageKey)
  }

  suspend fun selectNoApps(scopeKey: String) {
    dao.deleteAllAllowedApps(scopeKey)
  }

  suspend fun copyAllowlist(from: AllowlistScope, to: AllowlistScope) {
    copyAllowlist(from.storageKey, to.storageKey)
  }

  suspend fun copyAllowlist(fromScopeKey: String, toScopeKey: String) {
    val sourcePackages = dao.getAllowedPackages(fromScopeKey)
    dao.deleteAllAllowedApps(toScopeKey)
    selectAllApps(sourcePackages, toScopeKey)
  }

  suspend fun createAppList(
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean = false,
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
  ): Long {
    val resolvedBlocklist = listMode == AppListMode.BLOCKLIST || isBlocklistMode
    val cleanName =
      name.trim().ifBlank { if (resolvedBlocklist) "Blocklist" else "Allowlist" }
    val existingLists = dao.getAllAppLists()
    val nextSort =
      (existingLists
        .filter { it.sortOrder != Int.MAX_VALUE }
        .maxOfOrNull { it.sortOrder } ?: (existingLists.size - 1)) + 1
    val newId =
      dao.insertAppList(
        AppListEntity(
          name = cleanName,
          isBlocklistMode = resolvedBlocklist,
          createdAtMillis = System.currentTimeMillis(),
          sortOrder = nextSort,
          listMode = listMode.storageKey,
          dailyBudgetMinutes = dailyBudgetMinutes.coerceAtLeast(0),
          budgetAction = budgetAction.storageKey,
          dailyLaunchLimit = dailyLaunchLimit.coerceAtLeast(0),
          maxMinutesPerLaunch = maxMinutesPerLaunch.coerceAtLeast(0),
          pauseBeforeOpenSeconds = pauseBeforeOpenSeconds.coerceIn(3, 60),
          pauseDurationChoices = pauseDurationChoices.trim().ifBlank { "5,15,30" },
          pauseCustomMessage = pauseCustomMessage.trim(),
          colorTagKey = colorTagKey?.takeIf { it.isNotBlank() },
          iconTagKey = iconTagKey?.takeIf { it.isNotBlank() },
        )
      )
    val scopeKey = AllowlistScope.listScopeKey(newId)
    if (packages.isNotEmpty()) {
      selectAllApps(packages.toList(), scopeKey)
    }
    if (setAsDefault) {
      prefsRepo.setDefaultAppListId(newId)
    }
    return newId
  }

  suspend fun updateAppList(
    id: Long,
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean? = null,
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
    val existing = dao.getAppListById(id) ?: return
    val resolvedMode =
      listMode ?: if (isBlocklistMode) AppListMode.BLOCKLIST else AppListMode.ALLOWLIST
    val resolvedBlocklist = resolvedMode == AppListMode.BLOCKLIST || isBlocklistMode
    val cleanName =
      name.trim().ifBlank { if (resolvedBlocklist) "Blocklist" else "Allowlist" }
    val updatedEntity =
      if (updateTagsAndLimits) {
        existing.copy(
          name = cleanName,
          isBlocklistMode = resolvedBlocklist,
          listMode = resolvedMode.storageKey,
          dailyBudgetMinutes = (dailyBudgetMinutes ?: existing.dailyBudgetMinutes).coerceAtLeast(0),
          budgetAction = (budgetAction ?: existing.resolvedBudgetAction()).storageKey,
          dailyLaunchLimit = (dailyLaunchLimit ?: existing.dailyLaunchLimit).coerceAtLeast(0),
          maxMinutesPerLaunch =
            (maxMinutesPerLaunch ?: existing.maxMinutesPerLaunch).coerceAtLeast(0),
          pauseBeforeOpenSeconds =
            (pauseBeforeOpenSeconds ?: existing.pauseBeforeOpenSeconds).coerceIn(3, 60),
          pauseDurationChoices =
            (pauseDurationChoices ?: existing.pauseDurationChoices).trim().ifBlank { "5,15,30" },
          pauseCustomMessage = (pauseCustomMessage ?: existing.pauseCustomMessage).trim(),
          colorTagKey = colorTagKey?.takeIf { it.isNotBlank() },
          iconTagKey = iconTagKey?.takeIf { it.isNotBlank() },
        )
      } else {
        existing.copy(
          name = cleanName,
          isBlocklistMode = resolvedBlocklist,
          listMode = listMode?.storageKey ?: resolvedMode.storageKey,
        )
      }
    dao.updateAppList(updatedEntity)
    val scopeKey = AllowlistScope.listScopeKey(id)
    dao.deleteAllAllowedApps(scopeKey)
    if (packages.isNotEmpty()) {
      selectAllApps(packages.toList(), scopeKey)
    }
    if (setAsDefault == true) {
      prefsRepo.setDefaultAppListId(id)
    } else if (setAsDefault == false && getPreferences().defaultAppListId == id) {
      prefsRepo.setDefaultAppListId(null)
    }
  }

  suspend fun deleteAppList(id: Long) {
    dao.clearScheduleAppListReferences(id)
    dao.deleteAllAllowedApps(AllowlistScope.listScopeKey(id))
    dao.deleteDrawerAppConfigsForList(id)
    dao.deleteDrawerFoldersForList(id)
    dao.deleteAppListById(id)
    val prefs = getPreferences()
    if (prefs.defaultAppListId == id) {
      prefsRepo.setDefaultAppListId(null)
    }
    if (prefs.lockNowAppListId == id) {
      prefsRepo.setLockNowAppListId(null)
    }
  }

  suspend fun deleteAppLists(ids: Collection<Long>) {
    ids.distinct().forEach { deleteAppList(it) }
  }

  suspend fun reorderAppLists(orderedIds: List<Long>) {
    val existing = dao.getAllAppLists().map { it.id }
    val seen = HashSet<Long>(orderedIds.size + existing.size)
    val merged = ArrayList<Long>(existing.size)
    orderedIds.forEach { id ->
      if (id in existing && seen.add(id)) merged.add(id)
    }
    existing.forEach { id ->
      if (seen.add(id)) merged.add(id)
    }
    if (merged.isNotEmpty()) {
      dao.updateAppListSortOrders(merged)
    }
  }

  suspend fun setDefaultAppListId(listId: Long?) = prefsRepo.setDefaultAppListId(listId)

  suspend fun setLockNowAppListId(listId: Long?) = prefsRepo.setLockNowAppListId(listId)

  suspend fun setBlocklistBlockAction(action: BlocklistBlockAction) =
    prefsRepo.setBlocklistBlockAction(action)

  suspend fun setDrawerAccessMode(mode: DrawerAccessMode) =
    prefsRepo.setDrawerAccessMode(mode)

  suspend fun setFloatingDrawerButtonEnabled(enabled: Boolean) =
    prefsRepo.setFloatingDrawerButtonEnabled(enabled)

  suspend fun setAllowUnprotectedBlockedPopupDeactivate(enabled: Boolean) =
    prefsRepo.setAllowUnprotectedBlockedPopupDeactivate(enabled)

  suspend fun setTimeFormatPreference(preference: TimeFormatPreference) =
    prefsRepo.setTimeFormatPreference(preference)

  suspend fun setUsageBaselineWindowDays(days: Int) =
    prefsRepo.setUsageBaselineWindowDays(days)

  suspend fun resetUsageTracking(nowMillis: Long = System.currentTimeMillis()) =
    prefsRepo.resetUsageTracking(nowMillis)

  suspend fun setStatsExcludedPackages(packages: Set<String>) =
    prefsRepo.setStatsExcludedPackages(packages)

  suspend fun setStatsAppExcluded(packageName: String, excluded: Boolean) =
    prefsRepo.setStatsAppExcluded(packageName, excluded)

  suspend fun setStatsUsageRangeDays(days: Int) = prefsRepo.setStatsUsageRangeDays(days)

  suspend fun setStatsChartDays(days: Int) = prefsRepo.setStatsChartDays(days)

  fun resolveLockNowList(prefs: VaultLockPreferences, lists: List<AppListEntity>): AppListEntity? {
    val byId = lists.associateBy { it.id }
    return prefs.lockNowAppListId?.let { byId[it] }
      ?: prefs.defaultAppListId?.let { byId[it] }
      ?: lists.firstOrNull()
  }

  fun resolveScheduleList(
    schedule: ScheduleEntity,
    prefs: VaultLockPreferences,
    lists: List<AppListEntity>,
  ): AppListEntity? {
    val byId = lists.associateBy { it.id }
    return schedule.appListId?.let { byId[it] } ?: prefs.defaultAppListId?.let { byId[it] }
  }

  suspend fun startLockNowSession(
    durationMinutes: Int,
    nowMillis: Long = System.currentTimeMillis(),
    maxDurationMinutes: Int = STANDARD_MAX_DURATION_MINUTES,
    isStrictNoCancel: Boolean = false,
  ): LockSessionEntity {
    val safeMinutes = durationMinutes.coerceIn(1, maxDurationMinutes)
    val endTime = nowMillis + safeMinutes * 60_000L
    val session =
      LockSessionEntity(
        id = LockSessionEntity.SINGLETON_ID,
        endTimeMillis = endTime,
        startedAtMillis = nowMillis,
        durationMinutes = safeMinutes,
        isStrictNoCancel = isStrictNoCancel,
      )
    dao.upsertLockSession(session)
    return session
  }

  suspend fun renewActiveTriggerLeaseIfNeeded(
    nowMillis: Long = System.currentTimeMillis(),
    minRemainingMillis: Long = 6L * 3_600_000L,
    leaseMinutes: Int = 720,
  ): Boolean {
    val existing = dao.getLockSession() ?: return false
    if (existing.endTimeMillis - nowMillis >= minRemainingMillis) return false
    val updatedEnd = nowMillis + leaseMinutes.coerceAtLeast(60) * 60_000L
    if (updatedEnd <= existing.endTimeMillis) return false
    dao.upsertLockSession(existing.copy(endTimeMillis = updatedEnd))
    return true
  }

  suspend fun extendLockNowSession(
    additionalMinutes: Int,
    nowMillis: Long = System.currentTimeMillis(),
    maxDurationMinutes: Int = STANDARD_MAX_DURATION_MINUTES,
  ): LockSessionEntity? {
    val existing = dao.getLockSession() ?: return null
    if (existing.endTimeMillis <= nowMillis) return null

    val safeAddMinutes = additionalMinutes.coerceAtLeast(1)
    val maxAllowedEnd = nowMillis + maxDurationMinutes * 60_000L
    val targetEnd = (existing.endTimeMillis + safeAddMinutes * 60_000L).coerceAtMost(maxAllowedEnd)
    if (targetEnd <= existing.endTimeMillis) {
      return existing
    }
    val updatedDurationMinutes =
      ((targetEnd - existing.startedAtMillis) / 60_000L).toInt().coerceAtLeast(existing.durationMinutes)
    val updated =
      existing.copy(
        endTimeMillis = targetEnd,
        durationMinutes = updatedDurationMinutes,
      )
    dao.upsertLockSession(updated)
    lockLogMutex.withLock {
      dao.getLatestOpenLockLogSessionByType(LockLogSessionEntity.TYPE_LOCK_NOW)?.let { logSession ->
        dao.updateLockLogSession(logSession.copy(plannedEndAtMillis = targetEnd))
        dao.insertLockLogEvent(
          LockLogEventEntity(
            sessionId = logSession.id,
            occurredAtMillis = nowMillis,
            triggerKind = LOG_TRIGGER_LOCK_EXTENDED,
            sourceEvent = LOG_SOURCE_USER_ACTION,
            enforcementAction = "Session Extended",
            detail = "Added +${formatDurationHuman(safeAddMinutes)}",
          )
        )
      }
    }
    return updated
  }

  suspend fun clearLockNowSession(
    endReason: String = "Ended Early",
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    dao.clearLockSession()
    closeOpenLogSessionsLocked(
      sessionType = LockLogSessionEntity.TYPE_LOCK_NOW,
      scheduleId = null,
      endReason = endReason,
      sourceEvent = LOG_SOURCE_USER_ACTION,
      nowMillis = nowMillis,
    )
  }

  suspend fun completeExpiredLockNowSessionIfNeeded(
    nowMillis: Long = System.currentTimeMillis()
  ): Boolean {
    val existing = dao.getLockSession() ?: return false
    if (existing.endTimeMillis > nowMillis) return false
    dao.clearLockSession()
    closeOpenLogSessionsLocked(
      sessionType = LockLogSessionEntity.TYPE_LOCK_NOW,
      scheduleId = null,
      endReason = "Timer Expired",
      sourceEvent = LOG_SOURCE_TIMER_EXPIRED,
      nowMillis = nowMillis,
    )
    val dayKey = FocusStatsCalculator.dayKeyForMillis(existing.endTimeMillis)
    val prev = dao.getLockDayStat(dayKey) ?: LockDayStatEntity(dayKey = dayKey)
    dao.upsertLockDayStat(
      prev.copy(
        completedSessions = prev.completedSessions + 1,
        hadLockSuccess = true,
      )
    )
    return true
  }

  suspend fun recordActiveLockMillis(deltaMillis: Long, nowMillis: Long = System.currentTimeMillis()) {
    if (deltaMillis <= 0L) return
    val dayKey = FocusStatsCalculator.dayKeyForMillis(nowMillis)
    val prev = dao.getLockDayStat(dayKey) ?: LockDayStatEntity(dayKey = dayKey)
    val updatedLocked = prev.lockedMillis + deltaMillis
    dao.upsertLockDayStat(
      prev.copy(
        lockedMillis = updatedLocked,
        hadLockSuccess = prev.hadLockSuccess || updatedLocked >= 60_000L,
      )
    )
  }

  suspend fun recordBlockedAttempt(nowMillis: Long = System.currentTimeMillis()) {
    val dayKey = FocusStatsCalculator.dayKeyForMillis(nowMillis)
    val prev = dao.getLockDayStat(dayKey) ?: LockDayStatEntity(dayKey = dayKey)
    dao.upsertLockDayStat(
      prev.copy(blockedAttempts = prev.blockedAttempts + 1)
    )
  }

  suspend fun upsertSchedule(schedule: ScheduleEntity): Long {
    val now = System.currentTimeMillis()
    val normalized =
      if (schedule.id == 0L) {
        val nextSort =
          if (schedule.sortOrder != Int.MAX_VALUE) {
            schedule.sortOrder
          } else {
            val existingSchedules = dao.getAllSchedules()
            (existingSchedules
              .filter { it.sortOrder != Int.MAX_VALUE }
              .maxOfOrNull { it.sortOrder } ?: (existingSchedules.size - 1)) + 1
          }
        schedule.copy(
          enabledSinceMillis = if (schedule.enabled) now else 0L,
          sortOrder = nextSort,
        )
      } else {
        val existing = dao.getScheduleById(schedule.id)
        val newSince =
          when {
            !schedule.enabled -> 0L
            existing != null && existing.enabled && existing.enabledSinceMillis > 0L ->
              existing.enabledSinceMillis
            else -> now
          }
        val preservedSort =
          if (schedule.sortOrder != Int.MAX_VALUE) schedule.sortOrder
          else existing?.sortOrder ?: Int.MAX_VALUE
        schedule.copy(enabledSinceMillis = newSince, sortOrder = preservedSort)
      }
    return if (normalized.id == 0L) {
      dao.insertSchedule(normalized)
    } else {
      dao.updateSchedule(normalized)
      normalized.id
    }
  }

  suspend fun deleteSchedule(id: Long) {
    dao.deleteScheduleById(id)
    dao.deleteAllAllowedApps(AllowlistScope.scheduleScopeKey(id))
    dao.deleteAllAllowedApps(AllowlistScope.scheduleBlockedScopeKey(id))
  }

  suspend fun deleteSchedules(ids: Collection<Long>) {
    ids.distinct().forEach { deleteSchedule(it) }
  }

  suspend fun reorderSchedules(orderedIds: List<Long>) {
    val existing = dao.getAllSchedules().map { it.id }
    val seen = HashSet<Long>(orderedIds.size + existing.size)
    val merged = ArrayList<Long>(existing.size)
    orderedIds.forEach { id ->
      if (id in existing && seen.add(id)) merged.add(id)
    }
    existing.forEach { id ->
      if (seen.add(id)) merged.add(id)
    }
    if (merged.isNotEmpty()) {
      dao.updateScheduleSortOrders(merged)
    }
  }

  suspend fun setScheduleEnabled(id: Long, enabled: Boolean) {
    val existing = dao.getScheduleById(id)
    val since =
      if (enabled) {
        if (existing != null && existing.enabled && existing.enabledSinceMillis > 0L) {
          existing.enabledSinceMillis
        } else {
          System.currentTimeMillis()
        }
      } else {
        0L
      }
    dao.setScheduleEnabled(id, enabled, since)
    if (!enabled) {
      closeOpenLogSessionsLocked(
        sessionType = LockLogSessionEntity.TYPE_SCHEDULED,
        scheduleId = id,
        endReason = "Schedule Disabled",
        sourceEvent = LOG_SOURCE_USER_ACTION,
        nowMillis = System.currentTimeMillis(),
      )
    }
  }

  suspend fun deactivateAllLocksAndSchedules(
    endReason: String = "Deactivated All",
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    dao.clearLockSession()
    dao.disableAllSchedules()
    closeOpenLogSessionsLocked(
      sessionType = null,
      scheduleId = null,
      endReason = endReason,
      sourceEvent = LOG_SOURCE_USER_ACTION,
      nowMillis = nowMillis,
    )
  }

  suspend fun deactivateCurrentlyActiveLocksAndSchedules(
    endReason: String = "Deactivated Active",
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
  ): DeactivateActiveResult {
    val prefs = getPreferences()
    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
    val enabledSchedules = dao.getEnabledSchedules()
    val activeSchedules =
      enabledSchedules.filter { sched ->
        LockEvaluator.isScheduleActiveAt(
          schedule = sched,
          calendar = cal,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      }
    val activeIds = activeSchedules.map { it.id }.toSet()
    val remainingEnabled = enabledSchedules.filterNot { activeIds.contains(it.id) }

    val hadLockNow = dao.getLockSession() != null
    if (hadLockNow) {
      dao.clearLockSession()
      closeOpenLogSessionsLocked(
        sessionType = LockLogSessionEntity.TYPE_LOCK_NOW,
        scheduleId = null,
        endReason = endReason,
        sourceEvent = LOG_SOURCE_USER_ACTION,
        nowMillis = nowMillis,
      )
    }

    activeSchedules.forEach { sched ->
      dao.setScheduleEnabled(sched.id, false, 0L)
      closeOpenLogSessionsLocked(
        sessionType = LockLogSessionEntity.TYPE_SCHEDULED,
        scheduleId = sched.id,
        endReason = endReason,
        sourceEvent = LOG_SOURCE_USER_ACTION,
        nowMillis = nowMillis,
      )
    }

    // Close any remaining stale open sessions since no lock/schedule is currently active now
    closeOpenLogSessionsLocked(
      sessionType = null,
      scheduleId = null,
      endReason = endReason,
      sourceEvent = LOG_SOURCE_USER_ACTION,
      nowMillis = nowMillis,
    )

    return DeactivateActiveResult(
      clearedLockNow = hadLockNow,
      deactivatedScheduleIds = activeSchedules.map { it.id },
      remainingEnabledSchedules = remainingEnabled,
    )
  }

  suspend fun ensureLockLogSessionActive(
    activeState: ActiveLockState,
    lockSession: LockSessionEntity?,
    sourceEvent: String,
    startDetail: String = "",
    nowMillis: Long = System.currentTimeMillis(),
  ): Long? =
    lockLogMutex.withLock {
      ensureLockLogSessionLocked(
        activeState = activeState,
        lockSession = lockSession,
        sourceEvent = sourceEvent,
        startDetail = startDetail,
        nowMillis = nowMillis,
      )
    }

  suspend fun recordLockLogTrigger(
    activeState: ActiveLockState,
    lockSession: LockSessionEntity?,
    triggerKind: String,
    sourceEvent: String,
    triggerPackage: String? = null,
    triggerAppLabel: String? = null,
    enforcementAction: String,
    detail: String = "",
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    lockLogMutex.withLock {
      val sessionId =
        ensureLockLogSessionLocked(
          activeState = activeState,
          lockSession = lockSession,
          sourceEvent = sourceEvent,
          startDetail = "",
          nowMillis = nowMillis,
        ) ?: return@withLock
      dao.insertLockLogEvent(
        LockLogEventEntity(
          sessionId = sessionId,
          occurredAtMillis = nowMillis,
          triggerKind = triggerKind,
          sourceEvent = sourceEvent,
          triggerPackage = triggerPackage?.takeIf { it.isNotBlank() },
          triggerAppLabel = triggerAppLabel?.takeIf { it.isNotBlank() },
          enforcementAction = enforcementAction,
          detail = detail,
        )
      )
    }
  }

  suspend fun syncClosedLogSessionsIfIdle(
    activeState: ActiveLockState,
    endReason: String = "Schedule Window Ended",
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    if (activeState.isAnyLockActive) return
    closeOpenLogSessionsLocked(
      sessionType = null,
      scheduleId = null,
      endReason = endReason,
      sourceEvent = LOG_SOURCE_TIMER_EXPIRED,
      nowMillis = nowMillis,
    )
  }

  private suspend fun closeOpenLogSessionsLocked(
    sessionType: String?,
    scheduleId: Long?,
    endReason: String,
    sourceEvent: String,
    nowMillis: Long,
  ) {
    lockLogMutex.withLock {
      closeOpenLogSessionsAlreadyLocked(
        sessionType = sessionType,
        scheduleId = scheduleId,
        endReason = endReason,
        sourceEvent = sourceEvent,
        nowMillis = nowMillis,
      )
    }
  }

  private suspend fun closeOpenLogSessionsAlreadyLocked(
    sessionType: String?,
    scheduleId: Long?,
    endReason: String,
    sourceEvent: String,
    nowMillis: Long,
  ) {
    val openSessions = dao.getOpenLockLogSessions()
    for (open in openSessions) {
      val typeMatches = sessionType == null || open.sessionType == sessionType
      val schedMatches = scheduleId == null || open.scheduleId == scheduleId
      if (typeMatches && schedMatches) {
        val safeEnd = maxOf(nowMillis, open.startedAtMillis)
        dao.updateLockLogSession(
          open.copy(
            endedAtMillis = safeEnd,
            endReason = endReason,
          )
        )
        dao.insertLockLogEvent(
          LockLogEventEntity(
            sessionId = open.id,
            occurredAtMillis = safeEnd,
            triggerKind = LOG_TRIGGER_SESSION_ENDED,
            sourceEvent = sourceEvent,
            enforcementAction = "Session Ended",
            detail = endReason,
          )
        )
      }
    }
  }

  private suspend fun ensureLockLogSessionLocked(
    activeState: ActiveLockState,
    lockSession: LockSessionEntity?,
    sourceEvent: String,
    startDetail: String,
    nowMillis: Long,
  ): Long? {
    if (!activeState.isAnyLockActive) {
      closeOpenLogSessionsAlreadyLocked(
        sessionType = null,
        scheduleId = null,
        endReason = "Session Ended",
        sourceEvent = sourceEvent,
        nowMillis = nowMillis,
      )
      return null
    }

    if (activeState.isLockNowActive) {
      closeOpenLogSessionsAlreadyLocked(
        sessionType = LockLogSessionEntity.TYPE_SCHEDULED,
        scheduleId = null,
        endReason = "Superseded by Lock Now",
        sourceEvent = sourceEvent,
        nowMillis = nowMillis,
      )
      val existing = dao.getLatestOpenLockLogSessionByType(LockLogSessionEntity.TYPE_LOCK_NOW)
      val sessionStart = lockSession?.startedAtMillis ?: nowMillis
      val plannedEnd = lockSession?.endTimeMillis ?: activeState.lockNowEndTimeMillis
      if (existing != null && kotlin.math.abs(existing.startedAtMillis - sessionStart) <= 3_000L) {
        if (existing.plannedEndAtMillis != plannedEnd) {
          dao.updateLockLogSession(existing.copy(plannedEndAtMillis = plannedEnd))
        }
        return existing.id
      }
      if (existing != null) {
        closeOpenLogSessionsAlreadyLocked(
          sessionType = LockLogSessionEntity.TYPE_LOCK_NOW,
          scheduleId = null,
          endReason = "Replaced by New Lock Now",
          sourceEvent = sourceEvent,
          nowMillis = nowMillis,
        )
      }
      val durMinutes = lockSession?.durationMinutes ?: 0
      val title =
        if (durMinutes > 0) "Lock Now (${formatDurationHuman(durMinutes)})"
        else "Lock Now Session"
      val newId =
        dao.insertLockLogSession(
          LockLogSessionEntity(
            sessionType = LockLogSessionEntity.TYPE_LOCK_NOW,
            sessionTitle = title,
            scheduleId = null,
            listName = activeState.activeListName.orEmpty(),
            isBlocklistMode = activeState.isBlocklistMode,
            startedAtMillis = sessionStart,
            plannedEndAtMillis = plannedEnd.takeIf { it > 0L },
          )
        )
      dao.insertLockLogEvent(
        LockLogEventEntity(
          sessionId = newId,
          occurredAtMillis = nowMillis,
          triggerKind = LOG_TRIGGER_SESSION_STARTED,
          sourceEvent = sourceEvent,
          enforcementAction =
            if (activeState.isBlocklistMode) "Specific App Blocking Active"
            else "Allowlist Lock Active",
          detail =
            startDetail.ifBlank {
              val modeLabel = if (activeState.isBlocklistMode) "Blocklist" else "Allowlist"
              val listSuffix =
                activeState.activeListName?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
              "$modeLabel mode$listSuffix"
            },
        )
      )
      val limit = getPreferences().lockEventLogLimit
      if (limit > 0) {
        dao.pruneOldLockLogSessions(limit)
      }
      return newId
    }

    val sched = activeState.activeSchedule ?: return null
    closeOpenLogSessionsAlreadyLocked(
      sessionType = LockLogSessionEntity.TYPE_LOCK_NOW,
      scheduleId = null,
      endReason = "Timer Expired",
      sourceEvent = LOG_SOURCE_TIMER_EXPIRED,
      nowMillis = nowMillis,
    )
    val openAll = dao.getOpenLockLogSessions()
    openAll
      .filter { it.sessionType == LockLogSessionEntity.TYPE_SCHEDULED && it.scheduleId != sched.id }
      .forEach { stale ->
        val safeEnd = maxOf(nowMillis, stale.startedAtMillis)
        dao.updateLockLogSession(stale.copy(endedAtMillis = safeEnd, endReason = "Schedule Ended"))
        dao.insertLockLogEvent(
          LockLogEventEntity(
            sessionId = stale.id,
            occurredAtMillis = safeEnd,
            triggerKind = LOG_TRIGGER_SESSION_ENDED,
            sourceEvent = LOG_SOURCE_TIMER_EXPIRED,
            enforcementAction = "Schedule Ended",
            detail = "Schedule window completed",
          )
        )
      }

    val existingSched = dao.getOpenScheduledLogSession(sched.id)
    if (existingSched != null) {
      return existingSched.id
    }

    val newId =
      dao.insertLockLogSession(
        LockLogSessionEntity(
          sessionType = LockLogSessionEntity.TYPE_SCHEDULED,
          sessionTitle = sched.label.ifBlank { "Scheduled Lock" },
          scheduleId = sched.id,
          listName = activeState.activeListName.orEmpty(),
          isBlocklistMode = activeState.isBlocklistMode,
          startedAtMillis = nowMillis,
          plannedEndAtMillis = null,
        )
      )
    dao.insertLockLogEvent(
      LockLogEventEntity(
        sessionId = newId,
        occurredAtMillis = nowMillis,
        triggerKind = LOG_TRIGGER_SESSION_STARTED,
        sourceEvent = sourceEvent,
        enforcementAction =
          if (activeState.isBlocklistMode) "Scheduled Blocking Active"
          else "Scheduled Lock Active",
        detail =
          startDetail.ifBlank {
            val modeLabel = if (activeState.isBlocklistMode) "Blocklist" else "Allowlist"
            val listSuffix =
              activeState.activeListName?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            "$modeLabel mode$listSuffix"
          },
      )
    )
    val limit = getPreferences().lockEventLogLimit
    if (limit > 0) {
      dao.pruneOldLockLogSessions(limit)
    }
    return newId
  }

  // Backup & Restore
  suspend fun exportBackupSnapshot(): VaultLockBackupData {
    return VaultLockBackupData(
      backupVersion = VaultLockBackupData.CURRENT_BACKUP_VERSION,
      exportedAtMillis = System.currentTimeMillis(),
      preferences = getPreferences(),
      schedules = dao.getAllSchedules(),
      allowedApps = dao.getAllAllowedApps(),
      drawerFolders = dao.getDrawerFolders(),
      drawerAppConfigs = dao.getDrawerAppConfigs(),
      lockDayStats = dao.getLockDayStats(),
      appLists = dao.getAllAppLists(),
    )
  }

  suspend fun restoreBackup(backup: VaultLockBackupData) {
    val listIdMap =
      dao.restoreBackupTransaction(
        schedules = backup.schedules,
        allowedApps = backup.allowedApps,
        drawerFolders = backup.drawerFolders,
        drawerAppConfigs = backup.drawerAppConfigs,
        lockDayStats = backup.lockDayStats,
        appLists = backup.appLists,
      )
    val allRestoredLists = dao.getAllAppLists()
    val remappedDefaultId =
      backup.preferences.defaultAppListId?.let { listIdMap[it] }
        ?: if (backup.appLists.isEmpty()) {
          allRestoredLists
            .firstOrNull {
              it.isBlocklistMode == (backup.preferences.lockNowFilterMode == AppFilterMode.BLOCKLIST)
            }
            ?.id ?: allRestoredLists.firstOrNull()?.id
        } else {
          null
        }
    val remappedLockNowId =
      backup.preferences.lockNowAppListId?.let { listIdMap[it] } ?: remappedDefaultId
    prefsRepo.applyRestoredPreferences(
      backup.preferences.copy(
        defaultAppListId = remappedDefaultId,
        lockNowAppListId = remappedLockNowId,
      )
    )
  }

  // Drawer customization operations (per-allowlist profile)
  suspend fun setAppListDrawerSortMode(appListId: Long, mode: DrawerSortMode) {
    if (appListId > 0L) {
      dao.setAppListDrawerSortMode(appListId, mode.storageKey)
    } else {
      prefsRepo.setDrawerSortMode(mode)
    }
  }

  suspend fun createDrawerFolder(appListId: Long, name: String): Long {
    val trimmed = name.trim().ifBlank { "Folder" }
    val existingFolders = dao.getDrawerFoldersForList(appListId)
    val existingConfigs = dao.getDrawerAppConfigsForList(appListId)
    val maxFolderSort = existingFolders.maxOfOrNull { it.sortOrder } ?: -1
    val maxAppSort =
      existingConfigs
        .filter { it.sortOrder != Int.MAX_VALUE }
        .maxOfOrNull { it.sortOrder } ?: -1
    val nextSort = maxOf(maxFolderSort, maxAppSort) + 1
    return dao.insertDrawerFolder(
      DrawerFolderEntity(appListId = appListId, name = trimmed, sortOrder = nextSort)
    )
  }

  suspend fun renameDrawerFolder(folderId: Long, name: String) {
    val trimmed = name.trim()
    if (trimmed.isNotEmpty()) {
      dao.renameDrawerFolder(folderId, trimmed)
    }
  }

  suspend fun setDrawerFolderHidden(folderId: Long, hidden: Boolean) {
    dao.setDrawerFolderHidden(folderId, hidden)
  }

  suspend fun deleteDrawerFolder(folderId: Long) {
    dao.clearFolderAssignment(folderId)
    dao.deleteDrawerFolderById(folderId)
  }

  suspend fun moveDrawerFolder(appListId: Long, folderId: Long, delta: Int) {
    val folders = dao.getDrawerFoldersForList(appListId).toMutableList()
    val idx = folders.indexOfFirst { it.id == folderId }
    val targetIdx = idx + delta
    if (idx < 0 || targetIdx !in folders.indices) return
    val item = folders.removeAt(idx)
    folders.add(targetIdx, item)
    dao.updateDrawerFolders(folders.mapIndexed { index, f -> f.copy(sortOrder = index) })
  }

  suspend fun moveTopLevelDrawerItem(
    appListId: Long,
    orderedTopItemKeys: List<String>,
    itemKey: String,
    delta: Int,
  ) {
    val mutable = orderedTopItemKeys.toMutableList()
    val idx = mutable.indexOf(itemKey)
    val targetIdx = idx + delta
    if (idx < 0 || targetIdx !in mutable.indices) return
    val moved = mutable.removeAt(idx)
    mutable.add(targetIdx, moved)

    val existingFolders = dao.getDrawerFoldersForList(appListId).associateBy { it.id }
    val existingConfigs = dao.getDrawerAppConfigsForList(appListId).associateBy { it.packageName }

    val updatedFolders = ArrayList<DrawerFolderEntity>()
    val updatedApps = ArrayList<DrawerAppConfigEntity>()

    mutable.forEachIndexed { index, key ->
      when {
        key.startsWith(TOP_KEY_FOLDER_PREFIX) -> {
          val folderId = key.removePrefix(TOP_KEY_FOLDER_PREFIX).toLongOrNull() ?: return@forEachIndexed
          existingFolders[folderId]?.let { folder ->
            updatedFolders.add(folder.copy(sortOrder = index))
          }
        }
        key.startsWith(TOP_KEY_APP_PREFIX) -> {
          val pkg = key.removePrefix(TOP_KEY_APP_PREFIX)
          val base =
            existingConfigs[pkg] ?: DrawerAppConfigEntity(appListId = appListId, packageName = pkg)
          updatedApps.add(base.copy(sortOrder = index))
        }
      }
    }

    if (updatedFolders.isNotEmpty()) {
      dao.updateDrawerFolders(updatedFolders)
    }
    if (updatedApps.isNotEmpty()) {
      dao.upsertDrawerAppConfigs(updatedApps)
    }
  }

  suspend fun setDrawerAppHidden(appListId: Long, packageName: String, hidden: Boolean) {
    val current =
      dao.getDrawerAppConfig(appListId, packageName)
        ?: DrawerAppConfigEntity(appListId = appListId, packageName = packageName)
    dao.upsertDrawerAppConfig(current.copy(isHidden = hidden))
  }

  suspend fun setDrawerAppFolder(appListId: Long, packageName: String, folderId: Long?) {
    val current =
      dao.getDrawerAppConfig(appListId, packageName)
        ?: DrawerAppConfigEntity(appListId = appListId, packageName = packageName)
    dao.upsertDrawerAppConfig(current.copy(folderId = folderId))
  }

  suspend fun moveDrawerApp(
    appListId: Long,
    orderedGroupPackages: List<String>,
    packageName: String,
    delta: Int,
  ) {
    val mutable = orderedGroupPackages.toMutableList()
    val idx = mutable.indexOf(packageName)
    val targetIdx = idx + delta
    if (idx < 0 || targetIdx !in mutable.indices) return
    val moved = mutable.removeAt(idx)
    mutable.add(targetIdx, moved)

    val existingMap = dao.getDrawerAppConfigsForList(appListId).associateBy { it.packageName }
    val updated =
      mutable.mapIndexed { index, pkg ->
        val base =
          existingMap[pkg] ?: DrawerAppConfigEntity(appListId = appListId, packageName = pkg)
        base.copy(sortOrder = index)
      }
    dao.upsertDrawerAppConfigs(updated)
  }

  suspend fun recordDrawerAppLaunch(
    appListId: Long,
    packageName: String,
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    val current =
      dao.getDrawerAppConfig(appListId, packageName)
        ?: DrawerAppConfigEntity(appListId = appListId, packageName = packageName)
    dao.upsertDrawerAppConfig(
      current.copy(
        launchCount = current.launchCount + 1,
        lastLaunchedAtMillis = nowMillis,
      )
    )
  }

  suspend fun setSeparateAllowlists(enabled: Boolean) = prefsRepo.setSeparateAllowlists(enabled)

  suspend fun setPreferDeviceAdminLock(enabled: Boolean) = prefsRepo.setPreferDeviceAdminLock(enabled)

  suspend fun setCooldownMillis(millis: Long) = prefsRepo.setCooldownMillis(millis)

  suspend fun setLockAtScheduleStart(enabled: Boolean) = prefsRepo.setLockAtScheduleStart(enabled)

  suspend fun setAllowEmergencyAndKeyboards(enabled: Boolean) =
    prefsRepo.setAllowEmergencyAndKeyboards(enabled)

  suspend fun setHasConfirmedFirstLockWarning(confirmed: Boolean) =
    prefsRepo.setHasConfirmedFirstLockWarning(confirmed)

  suspend fun setDrawerSortMode(mode: DrawerSortMode) = prefsRepo.setDrawerSortMode(mode)

  suspend fun setHasSeenTutorialPrompt(seen: Boolean) = prefsRepo.setHasSeenTutorialPrompt(seen)

  suspend fun setAllowExtendedLockDuration(enabled: Boolean) =
    prefsRepo.setAllowExtendedLockDuration(enabled)

  suspend fun setAppTheme(theme: AppThemeOption) = prefsRepo.setAppTheme(theme)

  suspend fun setFollowSystemTheme(enabled: Boolean) = prefsRepo.setFollowSystemTheme(enabled)

  suspend fun setCustomThemePalette(palette: CustomThemePalette) =
    prefsRepo.setCustomThemePalette(palette)

  suspend fun setThemedAppIconEnabled(enabled: Boolean) =
    prefsRepo.setThemedAppIconEnabled(enabled)

  suspend fun setCustomAppIconKey(key: String?) = prefsRepo.setCustomAppIconKey(key)

  suspend fun setGuardAndroidSettings(enabled: Boolean) = prefsRepo.setGuardAndroidSettings(enabled)

  suspend fun setPreLockDelaySeconds(seconds: Int) = prefsRepo.setPreLockDelaySeconds(seconds)

  suspend fun setCustomDurationPresets(presets: List<Int>) =
    prefsRepo.setCustomDurationPresets(presets)

  suspend fun setWarnZeroAllowedApps(enabled: Boolean) =
    prefsRepo.setWarnZeroAllowedApps(enabled)

  suspend fun setLockNowFilterMode(mode: AppFilterMode) = prefsRepo.setLockNowFilterMode(mode)

  suspend fun setDisableFaceUnlockWhileLocked(enabled: Boolean) =
    prefsRepo.setDisableFaceUnlockWhileLocked(enabled)

  suspend fun setUsageBaseline(dailyUsageMillis: Long, recordedAtMillis: Long) =
    prefsRepo.setUsageBaseline(dailyUsageMillis, recordedAtMillis)

  suspend fun setHasDismissedNoPasswordNotice(dismissed: Boolean) =
    prefsRepo.setHasDismissedNoPasswordNotice(dismissed)

  suspend fun setHasConfiguredInitialEnforcement(configured: Boolean) =
    prefsRepo.setHasConfiguredInitialEnforcement(configured)

  suspend fun setDelayScheduleLockUntilAppCloses(enabled: Boolean) =
    prefsRepo.setDelayScheduleLockUntilAppCloses(enabled)

  suspend fun setRequirePasswordToDisableActiveSchedule(enabled: Boolean) =
    prefsRepo.setRequirePasswordToDisableActiveSchedule(enabled)

  suspend fun setDeactivationPassword(password: String) =
    prefsRepo.setDeactivationPassword(password)

  suspend fun clearDeactivationPassword() = prefsRepo.clearDeactivationPassword()

  suspend fun preserveUpgradeOnboardingIfNeeded(
    context: Context,
    isPackageUpdatedBroadcast: Boolean = false,
  ) {
    val prefs = getPreferences()
    if (
      prefs.hasSeenTutorialPrompt &&
        prefs.hasConfiguredInitialEnforcement &&
        prefs.hasConfirmedFirstLockWarning
    ) {
      return
    }
    val packageUpdated =
      isPackageUpdatedBroadcast ||
        runCatching {
          val info = context.packageManager.getPackageInfo(context.packageName, 0)
          info.lastUpdateTime > info.firstInstallTime
        }.getOrDefault(false)

    val schedules = dao.getAllSchedules()
    val allowedApps = dao.getAllAllowedApps()
    val appLists = dao.getAllAppLists()
    val stats = dao.getLockDayStats()
    val session = dao.getLockSession()
    val hasDbHistory =
      schedules.isNotEmpty() ||
        allowedApps.isNotEmpty() ||
        appLists.isNotEmpty() ||
        stats.isNotEmpty() ||
        session != null ||
        dao.getDrawerFolders().isNotEmpty() ||
        dao.getDrawerAppConfigs().isNotEmpty()

    val now = System.currentTimeMillis()
    schedules
      .filter { it.enabled && it.enabledSinceMillis <= 0L }
      .forEach { sched -> dao.setScheduleEnabled(sched.id, true, now) }

    if (prefs.defaultAppListId == null && appLists.isNotEmpty()) {
      val preferredMode = prefs.lockNowFilterMode == AppFilterMode.BLOCKLIST
      val matchingList =
        appLists.firstOrNull { it.isBlocklistMode == preferredMode } ?: appLists.first()
      prefsRepo.setDefaultAppListId(matchingList.id)
      if (prefs.lockNowAppListId == null) {
        prefsRepo.setLockNowAppListId(matchingList.id)
      }
    }

    if (packageUpdated || hasDbHistory || prefs.hasDeactivationPassword) {
      val hasPriorLockUsage =
        session != null || stats.isNotEmpty() || schedules.any { it.enabled } || prefs.hasDeactivationPassword
      prefsRepo.markUpgradeOnboardingPreserved(
        markTutorialSeen = true,
        markEnforcementConfigured = true,
        markFirstLockConfirmed = hasPriorLockUsage,
      )
    }
  }

  suspend fun verifyDeactivationPassword(candidate: String): Boolean =
    prefsRepo.verifyDeactivationPassword(candidate)

  suspend fun setAccountabilityLockEnabled(enabled: Boolean) =
    prefsRepo.setAccountabilityLockEnabled(enabled)

  suspend fun setAppAccountabilityLockEnabled(enabled: Boolean) =
    prefsRepo.setAppAccountabilityLockEnabled(enabled)

  suspend fun setScheduleAccountabilityLockEnabled(enabled: Boolean) =
    prefsRepo.setScheduleAccountabilityLockEnabled(enabled)

  suspend fun setPauseDeactivationPasswordForAppLock(enabled: Boolean) =
    prefsRepo.setPauseDeactivationPasswordForAppLock(enabled)

  suspend fun setBlockDeactivationPasswordForSchedules(enabled: Boolean) =
    prefsRepo.setBlockDeactivationPasswordForSchedules(enabled)

  suspend fun setAccountabilityPassword(password: String, label: String = "Primary") =
    prefsRepo.setAccountabilityPassword(password, label)

  suspend fun clearAccountabilityPassword() = prefsRepo.clearAccountabilityPassword()

  suspend fun deleteAllAccountabilityPartnersAndTurnOff() =
    prefsRepo.deleteAllAccountabilityPartnersAndTurnOff()

  suspend fun setMultiAccountabilityPasswordsEnabled(enabled: Boolean) =
    prefsRepo.setMultiAccountabilityPasswordsEnabled(enabled)

  suspend fun findMatchingAccountabilitySlotLabel(
    candidate: String,
    excludingSlotIndex: Int? = null,
  ): String? = prefsRepo.findMatchingAccountabilitySlotLabel(candidate, excludingSlotIndex)

  suspend fun addAccountabilityPasswordSlot(label: String, password: String): String? =
    prefsRepo.addAccountabilityPasswordSlot(label, password)

  suspend fun saveUpdatedAccountabilityPasswordSlot(
    slotIndex: Int,
    newLabel: String,
    newPassword: String?,
  ): String? = prefsRepo.saveUpdatedAccountabilityPasswordSlot(slotIndex, newLabel, newPassword)

  suspend fun deleteAccountabilityPasswordSlot(slotIndex: Int): Boolean =
    prefsRepo.deleteAccountabilityPasswordSlot(slotIndex)

  suspend fun setAccountabilityPasswordSlotEnabled(
    slotIndex: Int,
    enabled: Boolean,
    disabledByAdmin: Boolean,
  ): Boolean = prefsRepo.setAccountabilityPasswordSlotEnabled(slotIndex, enabled, disabledByAdmin)

  suspend fun promoteAccountabilitySlotToAdmin(targetSlotIndex: Int): Boolean =
    prefsRepo.promoteAccountabilitySlotToAdmin(targetSlotIndex)

  suspend fun verifySpecificAccountabilitySlotWithCooldown(
    slotIndex: Int,
    candidate: String,
  ): String? = prefsRepo.verifySpecificAccountabilitySlotWithCooldown(slotIndex, candidate)

  suspend fun verifyAdminAccountabilityPasswordWithCooldown(candidate: String): String? =
    prefsRepo.verifyAdminAccountabilityPasswordWithCooldown(candidate)

  suspend fun verifyOwnerOrAdminSlotWithCooldown(
    slotIndex: Int,
    candidate: String,
  ): String? = prefsRepo.verifyOwnerOrAdminSlotWithCooldown(slotIndex, candidate)

  suspend fun setSettingsPageBlockerEnabled(enabled: Boolean) =
    prefsRepo.setSettingsPageBlockerEnabled(enabled)

  suspend fun setSettingsPageBlockerScope(scope: SettingsPageBlockerScope) =
    prefsRepo.setSettingsPageBlockerScope(scope)

  suspend fun setSettingsPageBlockerReturnToSettings(enabled: Boolean) =
    prefsRepo.setSettingsPageBlockerReturnToSettings(enabled)

  suspend fun setAccountabilityCooldownConfig(
    config: com.example.domain.AccountabilityCooldownConfig
  ) = prefsRepo.setAccountabilityCooldownConfig(config)

  suspend fun verifyAccountabilityPassword(candidate: String): Boolean =
    prefsRepo.verifyAccountabilityPassword(candidate)

  suspend fun verifyAccountabilityPasswordWithCooldown(candidate: String): String? =
    prefsRepo.verifyAccountabilityPasswordWithCooldown(candidate)

  suspend fun verifyAccountabilityPasswordWithSlotWithCooldown(candidate: String) =
    prefsRepo.verifyAccountabilityPasswordWithSlotWithCooldown(candidate)

  suspend fun verifyPartnerTokenHashWithCooldown(
    candidate: String,
    expectedSalt: String,
    expectedHash: String,
    isNfc: Boolean = false,
  ): String? =
    prefsRepo.verifyPartnerTokenHashWithCooldown(
      candidate = candidate,
      salt = expectedSalt,
      hash = expectedHash,
      isNfc = isNfc,
    )

  suspend fun setAllowlistEnforcementAction(action: AllowlistEnforcementAction) =
    prefsRepo.setAllowlistEnforcementAction(action)

  suspend fun setExtendActiveLockEnabled(enabled: Boolean) =
    prefsRepo.setExtendActiveLockEnabled(enabled)

  suspend fun setExtendActiveLockRequireUnlocked(requireUnlocked: Boolean) =
    prefsRepo.setExtendActiveLockRequireUnlocked(requireUnlocked)

  suspend fun setStrictNoCancelFeatureEnabled(enabled: Boolean) =
    prefsRepo.setStrictNoCancelFeatureEnabled(enabled)

  suspend fun setDailyLaunchLimitsFeatureEnabled(enabled: Boolean) =
    prefsRepo.setDailyLaunchLimitsFeatureEnabled(enabled)

  suspend fun setAutoBlockNewInstalls(enabled: Boolean, mode: AutoBlockNewInstallsMode) =
    prefsRepo.setAutoBlockNewInstalls(enabled, mode)

  suspend fun setAppOpenBiometricLock(enabled: Boolean, timeoutSeconds: Int) =
    prefsRepo.setAppOpenBiometricLock(enabled, timeoutSeconds)

  suspend fun setHapticFeedbackMode(mode: HapticFeedbackMode) =
    prefsRepo.setHapticFeedbackMode(mode)

  suspend fun setFocusChimesEnabled(enabled: Boolean) =
    prefsRepo.setFocusChimesEnabled(enabled)

  suspend fun setLockEventLogLimit(limit: Int) {
    prefsRepo.setLockEventLogLimit(limit)
    val sanitized = UserPreferencesRepository.sanitizeLockEventLogLimit(limit)
    if (sanitized > 0) {
      lockLogMutex.withLock {
        dao.pruneOldLockLogSessions(sanitized)
      }
    }
  }

  suspend fun setDrawerHeaderOptions(
    showClockBattery: Boolean,
    showCountdown: Boolean,
    showTorchToggle: Boolean,
    pinnedDialNumbers: String,
  ) =
    prefsRepo.setDrawerHeaderOptions(
      showClockBattery = showClockBattery,
      showCountdown = showCountdown,
      showTorchToggle = showTorchToggle,
      pinnedDialNumbers = pinnedDialNumbers,
    )

  suspend fun setBlockedPopupCustomization(
    title: String,
    message: String,
    showAttempts: Boolean,
  ) =
    prefsRepo.setBlockedPopupCustomization(
      title = title,
      message = message,
      showAttempts = showAttempts,
    )

  suspend fun setCardDensityCompact(compact: Boolean) = prefsRepo.setCardDensityCompact(compact)

  suspend fun setNotificationMuteMode(mode: NotificationMuteMode) =
    prefsRepo.setNotificationMuteMode(mode)

  suspend fun setDailyBudgetResetHour(hour: Int) = prefsRepo.setDailyBudgetResetHour(hour)

  suspend fun setExternalAutomation(enabled: Boolean, secret: String) =
    prefsRepo.setExternalAutomation(enabled, secret)

  suspend fun setVacationPauseUntilMillis(untilMillis: Long) =
    prefsRepo.setVacationPauseUntilMillis(untilMillis)

  companion object {
    const val TOP_KEY_FOLDER_PREFIX = "F_"
    const val TOP_KEY_APP_PREFIX = "A_"

    const val LOG_TRIGGER_SESSION_STARTED = "SESSION_STARTED"
    const val LOG_TRIGGER_SESSION_ENDED = "SESSION_ENDED"
    const val LOG_TRIGGER_LOCK_EXTENDED = "LOCK_EXTENDED"
    const val LOG_TRIGGER_DISALLOWED_APP = "DISALLOWED_APP"
    const val LOG_TRIGGER_HOME_SCREEN = "HOME_SCREEN"
    const val LOG_TRIGGER_SETTINGS_GUARD = "SETTINGS_GUARD"
    const val LOG_TRIGGER_UNLOCK_CHECK = "UNLOCK_CHECK"
    const val LOG_TRIGGER_DEFERRED_CLOSE = "DEFERRED_CLOSE"
    const val LOG_TRIGGER_MANUAL_LOCK = "MANUAL_LOCK"
    const val LOG_TRIGGER_SCHEDULE_START = "SCHEDULE_START"
    const val LOG_TRIGGER_BOOT_RESUME = "BOOT_RESUME"
    const val LOG_TRIGGER_BLOCKED_POPUP = "BLOCKED_POPUP"
    const val LOG_TRIGGER_BLOCKED_HOME = "BLOCKED_HOME"

    const val LOG_SOURCE_WINDOW_STATE_CHANGED = "WINDOW_STATE_CHANGED"
    const val LOG_SOURCE_WINDOWS_CHANGED = "WINDOWS_CHANGED"
    const val LOG_SOURCE_USER_PRESENT = "USER_PRESENT"
    const val LOG_SOURCE_APP_CLOSED = "APP_CLOSED"
    const val LOG_SOURCE_USER_ACTION = "USER_ACTION"
    const val LOG_SOURCE_WIDGET_OR_TILE = "WIDGET_OR_TILE"
    const val LOG_SOURCE_SCHEDULE_ALARM = "SCHEDULE_ALARM"
    const val LOG_SOURCE_BOOT = "DEVICE_BOOT"
    const val LOG_SOURCE_TIMER_EXPIRED = "TIMER_EXPIRED"
  }
}

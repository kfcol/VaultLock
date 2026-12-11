package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultLockDao {

  @Query("SELECT packageName FROM allowed_apps WHERE scope = :scope")
  fun observeAllowedPackages(scope: String): Flow<List<String>>

  @Query("SELECT * FROM allowed_apps")
  fun observeAllAllowedApps(): Flow<List<AllowedAppEntity>>

  @Query("SELECT * FROM allowed_apps")
  suspend fun getAllAllowedApps(): List<AllowedAppEntity>

  @Query("SELECT packageName FROM allowed_apps WHERE scope = :scope")
  suspend fun getAllowedPackages(scope: String): List<String>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAllowedApp(entity: AllowedAppEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAllowedApps(entities: List<AllowedAppEntity>)

  @Query("DELETE FROM allowed_apps WHERE packageName = :packageName AND scope = :scope")
  suspend fun deleteAllowedApp(packageName: String, scope: String)

  @Query("DELETE FROM allowed_apps WHERE scope = :scope")
  suspend fun deleteAllAllowedApps(scope: String)

  @Query("DELETE FROM allowed_apps")
  suspend fun deleteAllAllowedAppsEverywhere()

  // Named App Lists (Allowlists & Blocklists)
  @Query("SELECT * FROM app_lists ORDER BY sortOrder ASC, createdAtMillis ASC, id ASC")
  fun observeAppLists(): Flow<List<AppListEntity>>

  @Query("SELECT * FROM app_lists ORDER BY sortOrder ASC, createdAtMillis ASC, id ASC")
  suspend fun getAllAppLists(): List<AppListEntity>

  @Query("SELECT * FROM app_lists WHERE id = :id LIMIT 1")
  suspend fun getAppListById(id: Long): AppListEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAppList(list: AppListEntity): Long

  @Update
  suspend fun updateAppList(list: AppListEntity)

  @Query("UPDATE app_lists SET drawerSortMode = :sortMode WHERE id = :listId")
  suspend fun setAppListDrawerSortMode(listId: Long, sortMode: String)

  @Query("UPDATE app_lists SET sortOrder = :sortOrder WHERE id = :id")
  suspend fun setAppListSortOrder(id: Long, sortOrder: Int)

  @Transaction
  suspend fun updateAppListSortOrders(orderedIds: List<Long>) {
    orderedIds.forEachIndexed { index, id ->
      setAppListSortOrder(id = id, sortOrder = index)
    }
  }

  @Query("DELETE FROM app_lists WHERE id = :id")
  suspend fun deleteAppListById(id: Long)

  @Query("DELETE FROM app_lists")
  suspend fun deleteAllAppLists()

  @Query("UPDATE schedules SET appListId = NULL WHERE appListId = :listId")
  suspend fun clearScheduleAppListReferences(listId: Long)

  @Query("SELECT * FROM schedules ORDER BY sortOrder ASC, startMinutes ASC, id ASC")
  fun observeSchedules(): Flow<List<ScheduleEntity>>

  @Query("SELECT * FROM schedules ORDER BY sortOrder ASC, startMinutes ASC, id ASC")
  suspend fun getAllSchedules(): List<ScheduleEntity>

  @Query("SELECT * FROM schedules WHERE enabled = 1")
  suspend fun getEnabledSchedules(): List<ScheduleEntity>

  @Query("SELECT * FROM schedules WHERE id = :id LIMIT 1")
  suspend fun getScheduleById(id: Long): ScheduleEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSchedule(schedule: ScheduleEntity): Long

  @Update
  suspend fun updateSchedule(schedule: ScheduleEntity)

  @Query("UPDATE schedules SET sortOrder = :sortOrder WHERE id = :id")
  suspend fun setScheduleSortOrder(id: Long, sortOrder: Int)

  @Transaction
  suspend fun updateScheduleSortOrders(orderedIds: List<Long>) {
    orderedIds.forEachIndexed { index, id ->
      setScheduleSortOrder(id = id, sortOrder = index)
    }
  }

  @Query("DELETE FROM schedules WHERE id = :id")
  suspend fun deleteScheduleById(id: Long)

  @Query("DELETE FROM schedules")
  suspend fun deleteAllSchedules()

  @Query("UPDATE schedules SET enabled = :enabled, enabledSinceMillis = :enabledSinceMillis WHERE id = :id")
  suspend fun setScheduleEnabled(id: Long, enabled: Boolean, enabledSinceMillis: Long)

  @Query("UPDATE schedules SET enabled = 0, enabledSinceMillis = 0 WHERE enabled = 1")
  suspend fun disableAllSchedules()

  @Query("SELECT * FROM lock_session WHERE id = 1 LIMIT 1")
  fun observeLockSession(): Flow<LockSessionEntity?>

  @Query("SELECT * FROM lock_session WHERE id = 1 LIMIT 1")
  suspend fun getLockSession(): LockSessionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertLockSession(session: LockSessionEntity)

  @Query("DELETE FROM lock_session")
  suspend fun clearLockSession()

  // Drawer customization: Folders & App Configs (per-allowlist profiles)
  @Query("SELECT * FROM drawer_folders ORDER BY sortOrder ASC, id ASC")
  fun observeDrawerFolders(): Flow<List<DrawerFolderEntity>>

  @Query("SELECT * FROM drawer_folders WHERE appListId = :appListId ORDER BY sortOrder ASC, id ASC")
  fun observeDrawerFoldersForList(appListId: Long): Flow<List<DrawerFolderEntity>>

  @Query("SELECT * FROM drawer_folders ORDER BY sortOrder ASC, id ASC")
  suspend fun getDrawerFolders(): List<DrawerFolderEntity>

  @Query("SELECT * FROM drawer_folders WHERE appListId = :appListId ORDER BY sortOrder ASC, id ASC")
  suspend fun getDrawerFoldersForList(appListId: Long): List<DrawerFolderEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDrawerFolder(folder: DrawerFolderEntity): Long

  @Update
  suspend fun updateDrawerFolders(folders: List<DrawerFolderEntity>)

  @Query("UPDATE drawer_folders SET name = :name WHERE id = :folderId")
  suspend fun renameDrawerFolder(folderId: Long, name: String)

  @Query("UPDATE drawer_folders SET isHidden = :hidden WHERE id = :folderId")
  suspend fun setDrawerFolderHidden(folderId: Long, hidden: Boolean)

  @Query("DELETE FROM drawer_folders WHERE id = :folderId")
  suspend fun deleteDrawerFolderById(folderId: Long)

  @Query("DELETE FROM drawer_folders WHERE appListId = :appListId")
  suspend fun deleteDrawerFoldersForList(appListId: Long)

  @Query("DELETE FROM drawer_folders")
  suspend fun deleteAllDrawerFolders()

  @Query("UPDATE drawer_app_configs SET folderId = NULL WHERE folderId = :folderId")
  suspend fun clearFolderAssignment(folderId: Long)

  @Query("SELECT * FROM drawer_app_configs")
  fun observeDrawerAppConfigs(): Flow<List<DrawerAppConfigEntity>>

  @Query("SELECT * FROM drawer_app_configs WHERE appListId = :appListId")
  fun observeDrawerAppConfigsForList(appListId: Long): Flow<List<DrawerAppConfigEntity>>

  @Query("SELECT * FROM drawer_app_configs")
  suspend fun getDrawerAppConfigs(): List<DrawerAppConfigEntity>

  @Query("SELECT * FROM drawer_app_configs WHERE appListId = :appListId")
  suspend fun getDrawerAppConfigsForList(appListId: Long): List<DrawerAppConfigEntity>

  @Query(
    "SELECT * FROM drawer_app_configs WHERE appListId = :appListId AND packageName = :packageName LIMIT 1"
  )
  suspend fun getDrawerAppConfig(appListId: Long, packageName: String): DrawerAppConfigEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDrawerAppConfig(config: DrawerAppConfigEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDrawerAppConfigs(configs: List<DrawerAppConfigEntity>)

  @Query("DELETE FROM drawer_app_configs WHERE appListId = :appListId")
  suspend fun deleteDrawerAppConfigsForList(appListId: Long)

  @Query("DELETE FROM drawer_app_configs")
  suspend fun deleteAllDrawerAppConfigs()

  // Lock Stats & Consistency
  @Query("SELECT * FROM lock_day_stats ORDER BY dayKey ASC")
  fun observeLockDayStats(): Flow<List<LockDayStatEntity>>

  @Query("SELECT * FROM lock_day_stats ORDER BY dayKey ASC")
  suspend fun getLockDayStats(): List<LockDayStatEntity>

  @Query("SELECT * FROM lock_day_stats WHERE dayKey = :dayKey LIMIT 1")
  suspend fun getLockDayStat(dayKey: String): LockDayStatEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertLockDayStat(stat: LockDayStatEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAllLockDayStats(stats: List<LockDayStatEntity>)

  @Query("DELETE FROM lock_day_stats")
  suspend fun deleteAllLockDayStats()

  // Lock Event Log (configurable rolling cap, 10 by default, 0/<=0 = unlimited)
  @Transaction
  @Query("SELECT * FROM lock_log_sessions ORDER BY startedAtMillis DESC, id DESC LIMIT :limit")
  fun observeRecentLockLogSessions(limit: Int = 10): Flow<List<LockLogSessionWithEvents>>

  @Transaction
  @Query("SELECT * FROM lock_log_sessions ORDER BY startedAtMillis DESC, id DESC")
  fun observeAllLockLogSessions(): Flow<List<LockLogSessionWithEvents>>

  @Query("SELECT * FROM lock_log_sessions WHERE endedAtMillis IS NULL ORDER BY startedAtMillis DESC, id DESC")
  suspend fun getOpenLockLogSessions(): List<LockLogSessionEntity>

  @Query(
    "SELECT * FROM lock_log_sessions WHERE sessionType = :sessionType AND endedAtMillis IS NULL ORDER BY startedAtMillis DESC, id DESC LIMIT 1"
  )
  suspend fun getLatestOpenLockLogSessionByType(sessionType: String): LockLogSessionEntity?

  @Query(
    "SELECT * FROM lock_log_sessions WHERE sessionType = 'SCHEDULED' AND scheduleId = :scheduleId AND endedAtMillis IS NULL ORDER BY startedAtMillis DESC, id DESC LIMIT 1"
  )
  suspend fun getOpenScheduledLogSession(scheduleId: Long): LockLogSessionEntity?

  @Insert
  suspend fun insertLockLogSession(session: LockLogSessionEntity): Long

  @Update
  suspend fun updateLockLogSession(session: LockLogSessionEntity)

  @Insert
  suspend fun insertLockLogEvent(event: LockLogEventEntity): Long

  @Query(
    "DELETE FROM lock_log_sessions WHERE id NOT IN (SELECT id FROM lock_log_sessions ORDER BY startedAtMillis DESC, id DESC LIMIT :keepLimit)"
  )
  suspend fun pruneOldLockLogSessions(keepLimit: Int = 10)

  @Query("DELETE FROM lock_log_sessions")
  suspend fun clearAllLockLogSessions()

  @Transaction
  suspend fun restoreBackupTransaction(
    schedules: List<ScheduleEntity>,
    allowedApps: List<AllowedAppEntity>,
    drawerFolders: List<DrawerFolderEntity>,
    drawerAppConfigs: List<DrawerAppConfigEntity>,
    lockDayStats: List<LockDayStatEntity>,
    appLists: List<AppListEntity> = emptyList(),
  ): Map<Long, Long> {
    deleteAllDrawerAppConfigs()
    deleteAllDrawerFolders()
    deleteAllAllowedAppsEverywhere()
    deleteAllSchedules()
    deleteAllAppLists()
    deleteAllLockDayStats()

    val listIdMap = HashMap<Long, Long>()
    for (appList in appLists) {
      val newId = insertAppList(appList.copy(id = 0L))
      listIdMap[appList.id] = newId
    }

    // Also support restoring legacy backups that didn't have appLists
    val legacyScopeToNewListId = HashMap<String, Long>()
    if (appLists.isEmpty()) {
      val nonEmptyLegacyScopes = allowedApps.map { it.scope }.distinct()
      suspend fun ensureLegacyList(scope: String, name: String, isBlock: Boolean): Long? {
        if (scope !in nonEmptyLegacyScopes) return null
        return legacyScopeToNewListId.getOrPut(scope) {
          insertAppList(AppListEntity(name = name, isBlocklistMode = isBlock))
        }
      }
      ensureLegacyList(AllowlistScope.LOCK_NOW.storageKey, "Lock Now Allowlist", false)
      ensureLegacyList(AllowlistScope.LOCK_NOW_BLOCKED.storageKey, "Lock Now Blocklist", true)
      ensureLegacyList(AllowlistScope.SCHEDULED.storageKey, "Scheduled Allowlist", false)
      ensureLegacyList(AllowlistScope.SCHEDULED_BLOCKED.storageKey, "Scheduled Blocklist", true)
    }

    val scheduleIdMap = HashMap<Long, Long>()
    var firstLegacyCustomAllowListId: Long? = null
    for (schedule in schedules) {
      val remappedListId = schedule.appListId?.let { oldListId -> listIdMap[oldListId] }
      val newId =
        insertSchedule(
          schedule.copy(
            id = 0L,
            appListId = remappedListId,
          )
        )
      scheduleIdMap[schedule.id] = newId

      if (appLists.isEmpty()) {
        val customAllowScope = AllowlistScope.scheduleScopeKey(schedule.id)
        val customBlockScope = AllowlistScope.scheduleBlockedScopeKey(schedule.id)
        val hasCustomAllow = allowedApps.any { it.scope == customAllowScope }
        val hasCustomBlock = allowedApps.any { it.scope == customBlockScope }
        val baseLabel = schedule.label.ifBlank { "Schedule #$newId" }
        val assignedListId =
          when {
            schedule.useCustomAllowlist && schedule.isBlocklistMode && hasCustomBlock ->
              legacyScopeToNewListId.getOrPut(customBlockScope) {
                insertAppList(AppListEntity(name = "$baseLabel Blocklist", isBlocklistMode = true))
              }
            schedule.useCustomAllowlist && !schedule.isBlocklistMode && hasCustomAllow ->
              legacyScopeToNewListId.getOrPut(customAllowScope) {
                insertAppList(AppListEntity(name = "$baseLabel Allowlist", isBlocklistMode = false))
              }.also { if (firstLegacyCustomAllowListId == null) firstLegacyCustomAllowListId = it }
            schedule.isBlocklistMode ->
              legacyScopeToNewListId[AllowlistScope.SCHEDULED_BLOCKED.storageKey]
                ?: legacyScopeToNewListId[AllowlistScope.LOCK_NOW_BLOCKED.storageKey]
            else ->
              legacyScopeToNewListId[AllowlistScope.SCHEDULED.storageKey]
                ?: legacyScopeToNewListId[AllowlistScope.LOCK_NOW.storageKey]
          }
        if (assignedListId != null) {
          updateSchedule(
            schedule.copy(
              id = newId,
              appListId = assignedListId,
            )
          )
        }
      }
    }

    val fallbackAllowListId =
      appLists.firstOrNull { !it.isBlocklistMode }?.id?.let { listIdMap[it] }
        ?: legacyScopeToNewListId[AllowlistScope.LOCK_NOW.storageKey]
        ?: legacyScopeToNewListId[AllowlistScope.SCHEDULED.storageKey]
        ?: firstLegacyCustomAllowListId
        ?: 0L

    val folderIdMap = HashMap<Long, Long>()
    for (folder in drawerFolders) {
      val mappedListId =
        if (folder.appListId > 0L) (listIdMap[folder.appListId] ?: fallbackAllowListId)
        else fallbackAllowListId
      val newId = insertDrawerFolder(folder.copy(id = 0L, appListId = mappedListId))
      folderIdMap[folder.id] = newId
    }

    val remappedConfigs =
      drawerAppConfigs.map { cfg ->
        val mappedListId =
          if (cfg.appListId > 0L) (listIdMap[cfg.appListId] ?: fallbackAllowListId)
          else fallbackAllowListId
        cfg.copy(
          appListId = mappedListId,
          folderId = cfg.folderId?.let { oldId -> folderIdMap[oldId] },
        )
      }
    if (remappedConfigs.isNotEmpty()) {
      upsertDrawerAppConfigs(remappedConfigs)
    }

    val remappedAllowedApps =
      allowedApps.mapNotNull { entry ->
        val parsedListId = AllowlistScope.parseListId(entry.scope)
        val parsedAllowedId = AllowlistScope.parseScheduleId(entry.scope)
        val parsedBlockedId = AllowlistScope.parseBlockedScheduleId(entry.scope)
        when {
          parsedListId != null -> {
            val newListId = listIdMap[parsedListId] ?: return@mapNotNull null
            entry.copy(scope = AllowlistScope.listScopeKey(newListId))
          }
          legacyScopeToNewListId.containsKey(entry.scope) -> {
            val newListId = legacyScopeToNewListId.getValue(entry.scope)
            entry.copy(scope = AllowlistScope.listScopeKey(newListId))
          }
          parsedAllowedId != null -> {
            val newScheduleId = scheduleIdMap[parsedAllowedId] ?: return@mapNotNull null
            entry.copy(scope = AllowlistScope.scheduleScopeKey(newScheduleId))
          }
          parsedBlockedId != null -> {
            val newScheduleId = scheduleIdMap[parsedBlockedId] ?: return@mapNotNull null
            entry.copy(scope = AllowlistScope.scheduleBlockedScopeKey(newScheduleId))
          }
          else -> entry
        }
      }
    if (remappedAllowedApps.isNotEmpty()) {
      insertAllowedApps(remappedAllowedApps)
    }

    if (lockDayStats.isNotEmpty()) {
      insertAllLockDayStats(lockDayStats)
    }
    return listIdMap
  }
}

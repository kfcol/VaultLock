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

  @Query("SELECT * FROM schedules ORDER BY startMinutes ASC, id ASC")
  fun observeSchedules(): Flow<List<ScheduleEntity>>

  @Query("SELECT * FROM schedules ORDER BY startMinutes ASC, id ASC")
  suspend fun getAllSchedules(): List<ScheduleEntity>

  @Query("SELECT * FROM schedules WHERE enabled = 1")
  suspend fun getEnabledSchedules(): List<ScheduleEntity>

  @Query("SELECT * FROM schedules WHERE id = :id LIMIT 1")
  suspend fun getScheduleById(id: Long): ScheduleEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSchedule(schedule: ScheduleEntity): Long

  @Update
  suspend fun updateSchedule(schedule: ScheduleEntity)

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

  // Drawer customization: Folders & App Configs
  @Query("SELECT * FROM drawer_folders ORDER BY sortOrder ASC, id ASC")
  fun observeDrawerFolders(): Flow<List<DrawerFolderEntity>>

  @Query("SELECT * FROM drawer_folders ORDER BY sortOrder ASC, id ASC")
  suspend fun getDrawerFolders(): List<DrawerFolderEntity>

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

  @Query("DELETE FROM drawer_folders")
  suspend fun deleteAllDrawerFolders()

  @Query("UPDATE drawer_app_configs SET folderId = NULL WHERE folderId = :folderId")
  suspend fun clearFolderAssignment(folderId: Long)

  @Query("SELECT * FROM drawer_app_configs")
  fun observeDrawerAppConfigs(): Flow<List<DrawerAppConfigEntity>>

  @Query("SELECT * FROM drawer_app_configs")
  suspend fun getDrawerAppConfigs(): List<DrawerAppConfigEntity>

  @Query("SELECT * FROM drawer_app_configs WHERE packageName = :packageName LIMIT 1")
  suspend fun getDrawerAppConfig(packageName: String): DrawerAppConfigEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDrawerAppConfig(config: DrawerAppConfigEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDrawerAppConfigs(configs: List<DrawerAppConfigEntity>)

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

  @Transaction
  suspend fun restoreBackupTransaction(
    schedules: List<ScheduleEntity>,
    allowedApps: List<AllowedAppEntity>,
    drawerFolders: List<DrawerFolderEntity>,
    drawerAppConfigs: List<DrawerAppConfigEntity>,
    lockDayStats: List<LockDayStatEntity>,
  ) {
    deleteAllDrawerAppConfigs()
    deleteAllDrawerFolders()
    deleteAllAllowedAppsEverywhere()
    deleteAllSchedules()
    deleteAllLockDayStats()

    val folderIdMap = HashMap<Long, Long>()
    for (folder in drawerFolders) {
      val newId = insertDrawerFolder(folder.copy(id = 0L))
      folderIdMap[folder.id] = newId
    }

    val remappedConfigs =
      drawerAppConfigs.map { cfg ->
        cfg.copy(folderId = cfg.folderId?.let { oldId -> folderIdMap[oldId] })
      }
    if (remappedConfigs.isNotEmpty()) {
      upsertDrawerAppConfigs(remappedConfigs)
    }

    val scheduleIdMap = HashMap<Long, Long>()
    for (schedule in schedules) {
      val newId = insertSchedule(schedule.copy(id = 0L))
      scheduleIdMap[schedule.id] = newId
    }

    val remappedAllowedApps =
      allowedApps.mapNotNull { entry ->
        val parsedAllowedId = AllowlistScope.parseScheduleId(entry.scope)
        val parsedBlockedId = AllowlistScope.parseBlockedScheduleId(entry.scope)
        when {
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
  }
}

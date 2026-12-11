package com.example.data

import android.content.ContentValues
import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    AllowedAppEntity::class,
    AppListEntity::class,
    ScheduleEntity::class,
    LockSessionEntity::class,
    DrawerFolderEntity::class,
    DrawerAppConfigEntity::class,
    LockDayStatEntity::class,
    LockLogSessionEntity::class,
    LockLogEventEntity::class,
  ],
  version = 12,
  exportSchema = false,
)
abstract class VaultLockDatabase : RoomDatabase() {
  abstract fun vaultLockDao(): VaultLockDao

  companion object {
    @Volatile private var instance: VaultLockDatabase? = null

    private fun hasColumn(db: SupportSQLiteDatabase, tableName: String, columnName: String): Boolean {
      db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
        val nameIdx = cursor.getColumnIndex("name")
        if (nameIdx < 0) return false
        while (cursor.moveToNext()) {
          if (cursor.getString(nameIdx) == columnName) {
            return true
          }
        }
      }
      return false
    }

    private fun addColumnIfMissing(
      db: SupportSQLiteDatabase,
      tableName: String,
      columnName: String,
      columnDefinition: String,
    ) {
      if (!hasColumn(db, tableName, columnName)) {
        db.execSQL("ALTER TABLE `$tableName` ADD COLUMN `$columnName` $columnDefinition")
      }
    }

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "reminderMinutesBefore",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `drawer_folders` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `name` TEXT NOT NULL,
              `sortOrder` INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `drawer_app_configs` (
              `packageName` TEXT NOT NULL,
              `sortOrder` INTEGER NOT NULL DEFAULT 2147483647,
              `folderId` INTEGER,
              `isHidden` INTEGER NOT NULL DEFAULT 0,
              `launchCount` INTEGER NOT NULL DEFAULT 0,
              `lastLaunchedAtMillis` INTEGER NOT NULL DEFAULT 0,
              PRIMARY KEY(`packageName`)
            )
            """.trimIndent()
          )
        }
      }

    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "useCustomAllowlist",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
        }
      }

    val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          addColumnIfMissing(
            db = db,
            tableName = "drawer_folders",
            columnName = "isHidden",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "isBlocklistMode",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "enabledSinceMillis",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
          db.execSQL(
            "UPDATE schedules SET enabledSinceMillis = (strftime('%s','now') * 1000) WHERE enabled = 1 AND enabledSinceMillis = 0"
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `lock_day_stats` (
              `dayKey` TEXT NOT NULL,
              `lockedMillis` INTEGER NOT NULL DEFAULT 0,
              `completedSessions` INTEGER NOT NULL DEFAULT 0,
              `blockedAttempts` INTEGER NOT NULL DEFAULT 0,
              `hadLockSuccess` INTEGER NOT NULL DEFAULT 0,
              PRIMARY KEY(`dayKey`)
            )
            """.trimIndent()
          )
        }
      }

    val MIGRATION_5_6 =
      object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `app_lists` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `name` TEXT NOT NULL,
              `isBlocklistMode` INTEGER NOT NULL DEFAULT 0,
              `createdAtMillis` INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
          )
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "appListId",
            columnDefinition = "INTEGER",
          )

          val now = System.currentTimeMillis()
          fun migrateScopeToList(oldScope: String, listName: String, isBlocklist: Boolean): Long? {
            var count = 0
            db.query("SELECT COUNT(*) FROM allowed_apps WHERE scope = ?", arrayOf(oldScope)).use { c ->
              if (c.moveToFirst()) count = c.getInt(0)
            }
            if (count <= 0) return null
            val values =
              ContentValues().apply {
                put("name", listName)
                put("isBlocklistMode", if (isBlocklist) 1 else 0)
                put("createdAtMillis", now)
              }
            val newId = db.insert("app_lists", 0, values)
            if (newId > 0L) {
              db.execSQL(
                "UPDATE allowed_apps SET scope = ? WHERE scope = ?",
                arrayOf("${AllowlistScope.CUSTOM_LIST_PREFIX}$newId", oldScope),
              )
              return newId
            }
            return null
          }

          val lockNowAllowId = migrateScopeToList(AllowlistScope.LOCK_NOW.storageKey, "Lock Now Allowlist", false)
          val lockNowBlockId = migrateScopeToList(AllowlistScope.LOCK_NOW_BLOCKED.storageKey, "Lock Now Blocklist", true)
          val schedAllowId = migrateScopeToList(AllowlistScope.SCHEDULED.storageKey, "Scheduled Allowlist", false)
          val schedBlockId = migrateScopeToList(AllowlistScope.SCHEDULED_BLOCKED.storageKey, "Scheduled Blocklist", true)

          // Migrate schedule-specific custom scopes and link schedules
          val scheduleRows = mutableListOf<Triple<Long, String, Int>>() // id, label, isBlocklistMode
          val scheduleCustomFlags = mutableMapOf<Long, Boolean>()
          db.query("SELECT id, label, isBlocklistMode, useCustomAllowlist FROM schedules").use { cursor ->
            while (cursor.moveToNext()) {
              val id = cursor.getLong(0)
              val label = cursor.getString(1).orEmpty().ifBlank { "Schedule #$id" }
              val isBlock = cursor.getInt(2)
              val useCustom = cursor.getInt(3) == 1
              scheduleRows.add(Triple(id, label, isBlock))
              scheduleCustomFlags[id] = useCustom
            }
          }

          for ((schedId, label, isBlock) in scheduleRows) {
            val customAllowScope = AllowlistScope.scheduleScopeKey(schedId)
            val customBlockScope = AllowlistScope.scheduleBlockedScopeKey(schedId)
            val targetCustomScope = if (isBlock == 1) customBlockScope else customAllowScope
            val migratedCustomId =
              if (scheduleCustomFlags[schedId] == true) {
                migrateScopeToList(
                  targetCustomScope,
                  if (isBlock == 1) "$label Blocklist" else "$label Allowlist",
                  isBlock == 1,
                )
              } else {
                null
              }
            val linkedListId =
              migratedCustomId
                ?: if (isBlock == 1) (schedBlockId ?: lockNowBlockId)
                else (schedAllowId ?: lockNowAllowId)
            if (linkedListId != null) {
              db.execSQL(
                "UPDATE schedules SET appListId = ? WHERE id = ?",
                arrayOf(linkedListId, schedId),
              )
            }
          }
        }
      }

    val MIGRATION_6_7 =
      object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "drawerSortMode",
            columnDefinition = "TEXT NOT NULL DEFAULT 'CUSTOM'",
          )

          // Pick the first allowlist (or 0L if none exist) to inherit pre-v7 drawer customization
          var targetAllowListId = 0L
          db.query(
            "SELECT id FROM app_lists WHERE isBlocklistMode = 0 ORDER BY createdAtMillis ASC, id ASC LIMIT 1"
          ).use { cursor ->
            if (cursor.moveToFirst()) {
              targetAllowListId = cursor.getLong(0)
            }
          }

          addColumnIfMissing(
            db = db,
            tableName = "drawer_folders",
            columnName = "appListId",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
          if (targetAllowListId > 0L) {
            db.execSQL(
              "UPDATE drawer_folders SET appListId = ? WHERE appListId = 0",
              arrayOf(targetAllowListId),
            )
          }

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `drawer_app_configs_new` (
              `appListId` INTEGER NOT NULL DEFAULT 0,
              `packageName` TEXT NOT NULL,
              `sortOrder` INTEGER NOT NULL DEFAULT 2147483647,
              `folderId` INTEGER,
              `isHidden` INTEGER NOT NULL DEFAULT 0,
              `launchCount` INTEGER NOT NULL DEFAULT 0,
              `lastLaunchedAtMillis` INTEGER NOT NULL DEFAULT 0,
              PRIMARY KEY(`appListId`, `packageName`)
            )
            """.trimIndent()
          )
          if (hasColumn(db, "drawer_app_configs", "appListId")) {
            db.execSQL(
              """
              INSERT OR REPLACE INTO `drawer_app_configs_new`
                (`appListId`, `packageName`, `sortOrder`, `folderId`, `isHidden`, `launchCount`, `lastLaunchedAtMillis`)
              SELECT
                CASE WHEN `appListId` = 0 THEN $targetAllowListId ELSE `appListId` END,
                `packageName`, `sortOrder`, `folderId`, `isHidden`, `launchCount`, `lastLaunchedAtMillis`
              FROM `drawer_app_configs`
              """.trimIndent()
            )
          } else {
            db.execSQL(
              """
              INSERT OR REPLACE INTO `drawer_app_configs_new`
                (`appListId`, `packageName`, `sortOrder`, `folderId`, `isHidden`, `launchCount`, `lastLaunchedAtMillis`)
              SELECT
                $targetAllowListId,
                `packageName`, `sortOrder`, `folderId`, `isHidden`, `launchCount`, `lastLaunchedAtMillis`
              FROM `drawer_app_configs`
              """.trimIndent()
            )
          }
          db.execSQL("DROP TABLE `drawer_app_configs`")
          db.execSQL("ALTER TABLE `drawer_app_configs_new` RENAME TO `drawer_app_configs`")
        }
      }

    val MIGRATION_7_8 =
      object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "extraDays",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
        }
      }

    val MIGRATION_8_9 =
      object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `lock_log_sessions` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `sessionType` TEXT NOT NULL,
              `sessionTitle` TEXT NOT NULL,
              `scheduleId` INTEGER,
              `listName` TEXT NOT NULL DEFAULT '',
              `isBlocklistMode` INTEGER NOT NULL DEFAULT 0,
              `startedAtMillis` INTEGER NOT NULL,
              `plannedEndAtMillis` INTEGER,
              `endedAtMillis` INTEGER,
              `endReason` TEXT
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `lock_log_events` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `sessionId` INTEGER NOT NULL,
              `occurredAtMillis` INTEGER NOT NULL,
              `triggerKind` TEXT NOT NULL,
              `sourceEvent` TEXT NOT NULL,
              `triggerPackage` TEXT,
              `triggerAppLabel` TEXT,
              `enforcementAction` TEXT NOT NULL,
              `detail` TEXT NOT NULL DEFAULT '',
              FOREIGN KEY(`sessionId`) REFERENCES `lock_log_sessions`(`id`) ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_lock_log_events_sessionId` ON `lock_log_events` (`sessionId`)"
          )
        }
      }

    val MIGRATION_9_10 =
      object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "requireAccountabilityPassword",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
        }
      }

    val MIGRATION_10_11 =
      object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "sortOrder",
            columnDefinition = "INTEGER NOT NULL DEFAULT 2147483647",
          )
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "sortOrder",
            columnDefinition = "INTEGER NOT NULL DEFAULT 2147483647",
          )

          // Backfill existing rows in their previous natural order (no window functions for API 24 compatibility).
          val scheduleIds = mutableListOf<Long>()
          db.query("SELECT `id` FROM `schedules` ORDER BY `startMinutes` ASC, `id` ASC").use { cursor ->
            while (cursor.moveToNext()) {
              scheduleIds.add(cursor.getLong(0))
            }
          }
          scheduleIds.forEachIndexed { index, id ->
            db.execSQL("UPDATE `schedules` SET `sortOrder` = ? WHERE `id` = ?", arrayOf<Any>(index, id))
          }

          val listIds = mutableListOf<Long>()
          db.query("SELECT `id` FROM `app_lists` ORDER BY `createdAtMillis` ASC, `id` ASC").use { cursor ->
            while (cursor.moveToNext()) {
              listIds.add(cursor.getLong(0))
            }
          }
          listIds.forEachIndexed { index, id ->
            db.execSQL("UPDATE `app_lists` SET `sortOrder` = ? WHERE `id` = ?", arrayOf<Any>(index, id))
          }
        }
      }

    val MIGRATION_11_12 =
      object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "listMode",
            columnDefinition = "TEXT NOT NULL DEFAULT 'ALLOWLIST'",
          )
          db.execSQL(
            "UPDATE `app_lists` SET `listMode` = 'BLOCKLIST' WHERE `isBlocklistMode` = 1 AND `listMode` = 'ALLOWLIST'"
          )
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "dailyBudgetMinutes",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "budgetAction",
            columnDefinition = "TEXT NOT NULL DEFAULT 'BLOCKLIST'",
          )
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "dailyLaunchLimit",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "maxMinutesPerLaunch",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "pauseBeforeOpenSeconds",
            columnDefinition = "INTEGER NOT NULL DEFAULT 10",
          )
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "pauseDurationChoices",
            columnDefinition = "TEXT NOT NULL DEFAULT '2,5,10,15'",
          )
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "pauseCustomMessage",
            columnDefinition = "TEXT NOT NULL DEFAULT ''",
          )
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "colorTagKey",
            columnDefinition = "TEXT",
          )
          addColumnIfMissing(
            db = db,
            tableName = "app_lists",
            columnName = "iconTagKey",
            columnDefinition = "TEXT",
          )

          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "startDateEpochDay",
            columnDefinition = "INTEGER",
          )
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "endDateEpochDay",
            columnDefinition = "INTEGER",
          )
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "skipUntilMillis",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "allowlistActionOverride",
            columnDefinition = "TEXT",
          )
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "colorTagKey",
            columnDefinition = "TEXT",
          )
          addColumnIfMissing(
            db = db,
            tableName = "schedules",
            columnName = "iconTagKey",
            columnDefinition = "TEXT",
          )

          addColumnIfMissing(
            db = db,
            tableName = "lock_session",
            columnName = "isStrictNoCancel",
            columnDefinition = "INTEGER NOT NULL DEFAULT 0",
          )
        }
      }

    fun getInstance(context: Context): VaultLockDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                VaultLockDatabase::class.java,
                "vaultlock.db",
              )
              .setJournalMode(JournalMode.TRUNCATE)
              .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
              )
              .build()
              .also { instance = it }
        }
  }
}

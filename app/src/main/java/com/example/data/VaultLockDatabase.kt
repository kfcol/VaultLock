package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    AllowedAppEntity::class,
    ScheduleEntity::class,
    LockSessionEntity::class,
    DrawerFolderEntity::class,
    DrawerAppConfigEntity::class,
    LockDayStatEntity::class,
  ],
  version = 5,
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

    fun getInstance(context: Context): VaultLockDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                VaultLockDatabase::class.java,
                "vaultlock.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
              .build()
              .also { instance = it }
        }
  }
}

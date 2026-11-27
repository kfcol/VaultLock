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
  ],
  version = 4,
  exportSchema = false,
)
abstract class VaultLockDatabase : RoomDatabase() {
  abstract fun vaultLockDao(): VaultLockDao

  companion object {
    @Volatile private var instance: VaultLockDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE schedules ADD COLUMN reminderMinutesBefore INTEGER NOT NULL DEFAULT 0"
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
          db.execSQL(
            "ALTER TABLE schedules ADD COLUMN useCustomAllowlist INTEGER NOT NULL DEFAULT 0"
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
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
              .build()
              .also { instance = it }
        }
  }
}

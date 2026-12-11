package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AllowlistScope
import com.example.data.DrawerSortMode
import com.example.data.ScheduleEntity
import com.example.data.UserPreferencesRepository
import com.example.data.VaultLockDatabase
import com.example.data.VaultLockRepository
import com.example.domain.Weekday
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpgradePreservationTest {

  @Test
  fun `migrating Room database from v1 to v6 preserves schedules and converts allowlists cleanly`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val dbName = "upgrade_v1_test_${System.nanoTime()}.db"
      val helper =
        object : SQLiteOpenHelper(context, dbName, null, 1) {
          override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `allowed_apps` (
                `packageName` TEXT NOT NULL,
                `scope` TEXT NOT NULL,
                `addedAtMillis` INTEGER NOT NULL,
                PRIMARY KEY(`packageName`, `scope`)
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `schedules` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `label` TEXT NOT NULL,
                `daysMask` INTEGER NOT NULL,
                `startMinutes` INTEGER NOT NULL,
                `endMinutes` INTEGER NOT NULL,
                `enabled` INTEGER NOT NULL,
                `lockAtStart` INTEGER NOT NULL
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `lock_session` (
                `id` INTEGER NOT NULL,
                `endTimeMillis` INTEGER NOT NULL,
                `startedAtMillis` INTEGER NOT NULL,
                `durationMinutes` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
              )
              """.trimIndent()
            )
            db.execSQL(
              "INSERT INTO `allowed_apps` (`packageName`, `scope`, `addedAtMillis`) VALUES ('com.example.dialer', '${AllowlistScope.LOCK_NOW.storageKey}', 1000)"
            )
            db.execSQL(
              "INSERT INTO `schedules` (`id`, `label`, `daysMask`, `startMinutes`, `endMinutes`, `enabled`, `lockAtStart`) VALUES (1, 'Work Focus', 31, 540, 1020, 1, 1)"
            )
          }

          override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
      helper.writableDatabase.close()

      val migratedDb =
        Room.databaseBuilder(context, VaultLockDatabase::class.java, dbName)
          .addMigrations(
            VaultLockDatabase.MIGRATION_1_2,
            VaultLockDatabase.MIGRATION_2_3,
            VaultLockDatabase.MIGRATION_3_4,
            VaultLockDatabase.MIGRATION_4_5,
            VaultLockDatabase.MIGRATION_5_6,
            VaultLockDatabase.MIGRATION_6_7,
            VaultLockDatabase.MIGRATION_7_8,
            VaultLockDatabase.MIGRATION_8_9,
            VaultLockDatabase.MIGRATION_9_10,
            VaultLockDatabase.MIGRATION_10_11,
            VaultLockDatabase.MIGRATION_11_12,
          )
          .allowMainThreadQueries()
          .build()

      try {
        val dao = migratedDb.vaultLockDao()
        val appLists = dao.getAllAppLists()
        val allowed = dao.getAllAllowedApps()
        val schedules = dao.getAllSchedules()
        assertEquals(1, appLists.size)
        val migratedList = appLists.first()
        assertEquals("Lock Now Allowlist", migratedList.name)
        assertFalse(migratedList.isBlocklistMode)
        assertEquals(1, allowed.size)
        assertEquals("com.example.dialer", allowed.first().packageName)
        assertEquals(AllowlistScope.listScopeKey(migratedList.id), allowed.first().scope)
        assertEquals(1, schedules.size)
        assertEquals("Work Focus", schedules.first().label)
        assertEquals(0, schedules.first().extraDays)
        assertTrue(schedules.first().enabledSinceMillis > 0L)
        assertFalse(schedules.first().isBlocklistMode)
        assertFalse(schedules.first().requireAccountabilityPassword)
        assertEquals(migratedList.id, schedules.first().appListId)
      } finally {
        migratedDb.close()
        context.deleteDatabase(dbName)
      }
    }

  @Test
  fun `existing preferences and DB history prevent onboarding reconfiguration after update`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val prefsRepo = UserPreferencesRepository(context)
      val db =
        Room.inMemoryDatabaseBuilder(context, VaultLockDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      try {
        val repo = VaultLockRepository(db.vaultLockDao(), prefsRepo)
        // Simulate an existing user who customized settings BEFORE enforcement-setup existed
        prefsRepo.setAllowEmergencyAndKeyboards(false)
        prefsRepo.setAppTheme(com.example.domain.AppThemeOption.DARK)
        repo.setAppAllowed("com.example.notes", AllowlistScope.LOCK_NOW, true)

        repo.preserveUpgradeOnboardingIfNeeded(context, isPackageUpdatedBroadcast = false)

        val updatedPrefs = prefsRepo.preferencesFlow.first()
        assertFalse(updatedPrefs.allowEmergencyAndKeyboards)
        assertEquals(com.example.domain.AppThemeOption.DARK, updatedPrefs.appTheme)
        assertTrue(updatedPrefs.hasSeenTutorialPrompt)
        assertTrue(updatedPrefs.hasConfiguredInitialEnforcement)
      } finally {
        prefsRepo.setAllowEmergencyAndKeyboards(true)
        db.close()
      }
    }

  @Test
  fun `migrating Room database from v6 to v7 scopes existing drawer folders and configs to primary allowlist`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val dbName = "upgrade_v6_test_${System.nanoTime()}.db"
      val helper =
        object : SQLiteOpenHelper(context, dbName, null, 6) {
          override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `allowed_apps` (
                `packageName` TEXT NOT NULL,
                `scope` TEXT NOT NULL,
                `addedAtMillis` INTEGER NOT NULL,
                PRIMARY KEY(`packageName`, `scope`)
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `schedules` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `label` TEXT NOT NULL,
                `daysMask` INTEGER NOT NULL,
                `startMinutes` INTEGER NOT NULL,
                `endMinutes` INTEGER NOT NULL,
                `enabled` INTEGER NOT NULL,
                `lockAtStart` INTEGER NOT NULL,
                `reminderMinutesBefore` INTEGER NOT NULL DEFAULT 0,
                `useCustomAllowlist` INTEGER NOT NULL DEFAULT 0,
                `isBlocklistMode` INTEGER NOT NULL DEFAULT 0,
                `enabledSinceMillis` INTEGER NOT NULL DEFAULT 0,
                `appListId` INTEGER
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `lock_session` (
                `id` INTEGER NOT NULL,
                `endTimeMillis` INTEGER NOT NULL,
                `startedAtMillis` INTEGER NOT NULL,
                `durationMinutes` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `drawer_folders` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `isHidden` INTEGER NOT NULL DEFAULT 0
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `drawer_app_configs` (
                `packageName` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `folderId` INTEGER,
                `isHidden` INTEGER NOT NULL,
                `launchCount` INTEGER NOT NULL,
                `lastLaunchedAtMillis` INTEGER NOT NULL,
                PRIMARY KEY(`packageName`)
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `lock_day_stats` (
                `dayKey` TEXT NOT NULL,
                `lockedMillis` INTEGER NOT NULL,
                `completedSessions` INTEGER NOT NULL,
                `blockedAttempts` INTEGER NOT NULL,
                `hadLockSuccess` INTEGER NOT NULL,
                PRIMARY KEY(`dayKey`)
              )
              """.trimIndent()
            )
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
            db.execSQL(
              "INSERT INTO `app_lists` (`id`, `name`, `isBlocklistMode`, `createdAtMillis`) VALUES (5, 'Work', 0, 1000)"
            )
            db.execSQL(
              "INSERT INTO `drawer_folders` (`id`, `name`, `sortOrder`, `isHidden`) VALUES (1, 'Tools', 0, 0)"
            )
            db.execSQL(
              "INSERT INTO `drawer_app_configs` (`packageName`, `sortOrder`, `folderId`, `isHidden`, `launchCount`, `lastLaunchedAtMillis`) VALUES ('com.example.notes', 0, 1, 0, 3, 2000)"
            )
          }

          override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
      helper.writableDatabase.close()

      val migratedDb =
        Room.databaseBuilder(context, VaultLockDatabase::class.java, dbName)
          .addMigrations(
            VaultLockDatabase.MIGRATION_6_7,
            VaultLockDatabase.MIGRATION_7_8,
            VaultLockDatabase.MIGRATION_8_9,
            VaultLockDatabase.MIGRATION_9_10,
            VaultLockDatabase.MIGRATION_10_11,
            VaultLockDatabase.MIGRATION_11_12,
          )
          .allowMainThreadQueries()
          .build()

      try {
        val dao = migratedDb.vaultLockDao()
        val lists = dao.getAllAppLists()
        val folders = dao.getDrawerFolders()
        val configs = dao.getDrawerAppConfigs()
        assertEquals(1, lists.size)
        assertEquals(DrawerSortMode.CUSTOM, lists.first().resolvedDrawerSortMode())
        assertEquals(1, folders.size)
        assertEquals(5L, folders.first().appListId)
        assertEquals(1, configs.size)
        assertEquals(5L, configs.first().appListId)
        assertEquals(1L, configs.first().folderId)
      } finally {
        migratedDb.close()
        context.deleteDatabase(dbName)
      }
    }

  @Test
  fun `package update preserves existing schedule enabled states and custom names`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val prefsRepo = UserPreferencesRepository(context)
      val db =
        Room.inMemoryDatabaseBuilder(context, VaultLockDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      try {
        val repo = VaultLockRepository(db.vaultLockDao(), prefsRepo)
        val firstId =
          repo.upsertSchedule(
            ScheduleEntity(
              label = "Sleep Vault",
              daysMask = Weekday.ALL_DAYS_MASK,
              startMinutes = 22 * 60,
              endMinutes = 7 * 60,
              enabled = true,
            )
          )
        val secondId =
          repo.upsertSchedule(
            ScheduleEntity(
              label = "Deep Work",
              daysMask = Weekday.WEEKDAYS_MASK,
              startMinutes = 9 * 60,
              endMinutes = 12 * 60,
              enabled = false,
            )
          )

        repo.preserveUpgradeOnboardingIfNeeded(context, isPackageUpdatedBroadcast = true)

        val schedules = repo.getAllSchedules().associateBy { it.id }
        assertEquals("Sleep Vault", schedules[firstId]?.label)
        assertEquals(true, schedules[firstId]?.enabled)
        assertEquals("Deep Work", schedules[secondId]?.label)
        assertEquals(false, schedules[secondId]?.enabled)
      } finally {
        db.close()
      }
    }
}

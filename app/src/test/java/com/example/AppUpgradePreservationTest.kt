package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AllowlistScope
import com.example.data.UserPreferencesRepository
import com.example.data.VaultLockDatabase
import com.example.data.VaultLockRepository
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
        assertTrue(schedules.first().enabledSinceMillis > 0L)
        assertFalse(schedules.first().isBlocklistMode)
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
        prefsRepo.setAppTheme(com.example.domain.AppThemeOption.AMOLED)
        repo.setAppAllowed("com.example.notes", AllowlistScope.LOCK_NOW, true)

        repo.preserveUpgradeOnboardingIfNeeded(context, isPackageUpdatedBroadcast = false)

        val updatedPrefs = prefsRepo.preferencesFlow.first()
        assertFalse(updatedPrefs.allowEmergencyAndKeyboards)
        assertEquals(com.example.domain.AppThemeOption.AMOLED, updatedPrefs.appTheme)
        assertTrue(updatedPrefs.hasSeenTutorialPrompt)
        assertTrue(updatedPrefs.hasConfiguredInitialEnforcement)
      } finally {
        prefsRepo.setAllowEmergencyAndKeyboards(true)
        db.close()
      }
    }
}

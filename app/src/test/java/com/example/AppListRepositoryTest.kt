package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AllowlistScope
import com.example.data.AllowedAppEntity
import com.example.data.AppFilterMode
import com.example.data.AppListEntity
import com.example.data.DrawerSortMode
import com.example.data.ScheduleEntity
import com.example.data.UserPreferencesRepository
import com.example.data.VaultLockDatabase
import com.example.data.VaultLockPreferences
import com.example.data.VaultLockRepository
import com.example.domain.VaultLockBackupData
import com.example.domain.Weekday
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppListRepositoryTest {

  @Test
  fun `create update default assignment and delete app list clean up all references`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, VaultLockDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val prefsRepo = UserPreferencesRepository(context)
      val repo = VaultLockRepository(db.vaultLockDao(), prefsRepo)

      try {
        val essentialsId =
          repo.createAppList(
            name = "Essentials",
            isBlocklistMode = false,
            packages = setOf("com.example.notes", "com.example.calendar"),
            setAsDefault = true,
          )
        assertEquals(essentialsId, repo.getPreferences().defaultAppListId)
        assertEquals(
          setOf("com.example.notes", "com.example.calendar"),
          repo.getAllowedPackages(AllowlistScope.listScopeKey(essentialsId)),
        )

        val distractionsId =
          repo.createAppList(
            name = "Socials",
            isBlocklistMode = true,
            packages = setOf("com.example.social"),
            setAsDefault = false,
          )
        repo.setLockNowAppListId(distractionsId)
        val schedId =
          repo.upsertSchedule(
            ScheduleEntity(
              label = "Evening",
              daysMask = Weekday.ALL_DAYS_MASK,
              startMinutes = 20 * 60,
              endMinutes = 22 * 60,
              enabled = true,
              appListId = distractionsId,
              isBlocklistMode = true,
            )
          )

        // Toggle list mode from blocklist to allowlist and replace apps
        repo.updateAppList(
          id = distractionsId,
          name = "Evening Allow",
          isBlocklistMode = false,
          packages = setOf("com.example.reader"),
          setAsDefault = true,
        )
        val updated = repo.getAppListById(distractionsId)
        assertNotNull(updated)
        assertEquals("Evening Allow", updated!!.name)
        assertFalse(updated.isBlocklistMode)
        assertEquals(distractionsId, repo.getPreferences().defaultAppListId)
        assertEquals(
          setOf("com.example.reader"),
          repo.getAllowedPackages(AllowlistScope.listScopeKey(distractionsId)),
        )

        // Deleting the list clears defaultAppListId, lockNowAppListId, schedule.appListId, and allowed apps
        repo.deleteAppList(distractionsId)
        assertNull(repo.getAppListById(distractionsId))
        assertNull(repo.getPreferences().defaultAppListId)
        assertNull(repo.getPreferences().lockNowAppListId)
        assertNull(repo.getScheduleById(schedId)?.appListId)
        assertTrue(repo.getAllowedPackages(AllowlistScope.listScopeKey(distractionsId)).isEmpty())

        // Resolving Lock Now list falls back cleanly to remaining list
        val fallbackList = repo.resolveLockNowList(repo.getPreferences(), repo.getAppLists())
        assertEquals(essentialsId, fallbackList?.id)
      } finally {
        prefsRepo.setDefaultAppListId(null)
        prefsRepo.setLockNowAppListId(null)
        db.close()
      }
    }

  @Test
  fun `restoreBackup converts legacy v2 scopes into named AppListEntity rows and remaps v3 ids`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, VaultLockDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val prefsRepo = UserPreferencesRepository(context)
      val repo = VaultLockRepository(db.vaultLockDao(), prefsRepo)

      try {
        // 1. Legacy v2 restore without appLists
        val v2Backup =
          VaultLockBackupData(
            backupVersion = 2,
            preferences =
              VaultLockPreferences(
                lockNowFilterMode = AppFilterMode.BLOCKLIST,
                separateAllowlists = false,
              ),
            schedules =
              listOf(
                ScheduleEntity(
                  id = 5L,
                  label = "Work",
                  daysMask = Weekday.WEEKDAYS_MASK,
                  startMinutes = 9 * 60,
                  endMinutes = 17 * 60,
                  enabled = true,
                  useCustomAllowlist = true,
                  isBlocklistMode = false,
                )
              ),
            allowedApps =
              listOf(
                AllowedAppEntity("com.example.game", AllowlistScope.LOCK_NOW_BLOCKED.storageKey, 10L),
                AllowedAppEntity(
                  "com.example.docs",
                  AllowlistScope.scheduleScopeKey(5L),
                  20L,
                ),
              ),
            drawerFolders = emptyList(),
            drawerAppConfigs = emptyList(),
            lockDayStats = emptyList(),
            appLists = emptyList(),
          )
        repo.restoreBackup(v2Backup)
        val restoredV2Lists = repo.getAppLists()
        assertEquals(2, restoredV2Lists.size)
        val blockedList = restoredV2Lists.first { it.isBlocklistMode }
        val customAllowList = restoredV2Lists.first { !it.isBlocklistMode }
        assertEquals(
          setOf("com.example.game"),
          repo.getAllowedPackages(AllowlistScope.listScopeKey(blockedList.id)),
        )
        assertEquals(
          setOf("com.example.docs"),
          repo.getAllowedPackages(AllowlistScope.listScopeKey(customAllowList.id)),
        )
        val restoredSched = repo.observeSchedules().let { repo.getEnabledSchedules().first() }
        assertEquals(customAllowList.id, restoredSched.appListId)
        assertEquals(blockedList.id, repo.getPreferences().defaultAppListId)

        // 2. V3 restore with explicit appLists remaps old IDs cleanly
        val v3Backup =
          VaultLockBackupData(
            backupVersion = 3,
            preferences =
              VaultLockPreferences(
                defaultAppListId = 44L,
                lockNowAppListId = 55L,
              ),
            appLists =
              listOf(
                AppListEntity(id = 44L, name = "Focus A", isBlocklistMode = false, createdAtMillis = 1L),
                AppListEntity(id = 55L, name = "Block B", isBlocklistMode = true, createdAtMillis = 2L),
              ),
            schedules =
              listOf(
                ScheduleEntity(
                  id = 9L,
                  label = "Night",
                  daysMask = Weekday.ALL_DAYS_MASK,
                  startMinutes = 22 * 60,
                  endMinutes = 7 * 60,
                  enabled = true,
                  appListId = 55L,
                  isBlocklistMode = true,
                )
              ),
            allowedApps =
              listOf(
                AllowedAppEntity("com.example.mail", AllowlistScope.listScopeKey(44L), 100L),
                AllowedAppEntity("com.example.video", AllowlistScope.listScopeKey(55L), 200L),
              ),
            drawerFolders = emptyList(),
            drawerAppConfigs = emptyList(),
          )
        repo.restoreBackup(v3Backup)
        val v3Lists = repo.getAppLists()
        assertEquals(2, v3Lists.size)
        val newFocusA = v3Lists.first { it.name == "Focus A" }
        val newBlockB = v3Lists.first { it.name == "Block B" }
        assertEquals(newFocusA.id, repo.getPreferences().defaultAppListId)
        assertEquals(newBlockB.id, repo.getPreferences().lockNowAppListId)
        assertEquals(newBlockB.id, repo.getEnabledSchedules().first().appListId)
        assertEquals(
          setOf("com.example.mail"),
          repo.getAllowedPackages(AllowlistScope.listScopeKey(newFocusA.id)),
        )
        assertEquals(
          setOf("com.example.video"),
          repo.getAllowedPackages(AllowlistScope.listScopeKey(newBlockB.id)),
        )
      } finally {
        prefsRepo.setDefaultAppListId(null)
        prefsRepo.setLockNowAppListId(null)
        db.close()
      }
    }

  @Test
  fun `drawer profiles stay isolated per allowlist and clean up when allowlist is deleted`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, VaultLockDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val prefsRepo = UserPreferencesRepository(context)
      val repo = VaultLockRepository(db.vaultLockDao(), prefsRepo)

      try {
        val workId = repo.createAppList("Work", false, setOf("com.example.docs"))
        val studyId = repo.createAppList("Study", false, setOf("com.example.docs"))

        repo.setAppListDrawerSortMode(workId, DrawerSortMode.MOST_USED)
        repo.setAppListDrawerSortMode(studyId, DrawerSortMode.ALPHABETICAL)
        val workFolderId = repo.createDrawerFolder(workId, "Docs")
        repo.setDrawerAppFolder(workId, "com.example.docs", workFolderId)
        repo.recordDrawerAppLaunch(workId, "com.example.docs", 5000L)

        assertEquals(DrawerSortMode.MOST_USED, repo.getAppListById(workId)?.resolvedDrawerSortMode())
        assertEquals(DrawerSortMode.ALPHABETICAL, repo.getAppListById(studyId)?.resolvedDrawerSortMode())
        assertEquals(1, db.vaultLockDao().getDrawerFoldersForList(workId).size)
        assertTrue(db.vaultLockDao().getDrawerFoldersForList(studyId).isEmpty())
        assertEquals(1, db.vaultLockDao().getDrawerAppConfigsForList(workId).first().launchCount)
        assertTrue(db.vaultLockDao().getDrawerAppConfigsForList(studyId).isEmpty())

        repo.deleteAppList(workId)
        assertTrue(db.vaultLockDao().getDrawerFoldersForList(workId).isEmpty())
        assertTrue(db.vaultLockDao().getDrawerAppConfigsForList(workId).isEmpty())
      } finally {
        db.close()
      }
    }
}

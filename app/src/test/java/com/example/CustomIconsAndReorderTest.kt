package com.example

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppListEntity
import com.example.data.ScheduleEntity
import com.example.data.UserPreferencesRepository
import com.example.data.VaultLockDatabase
import com.example.data.VaultLockPreferences
import com.example.data.VaultLockRepository
import com.example.domain.AppIconManager
import com.example.domain.AppIconPreset
import com.example.domain.AppThemeOption
import com.example.domain.BackupManager
import com.example.domain.CustomThemePalette
import com.example.domain.VaultLockBackupData
import com.example.domain.Weekday
import com.example.ui.components.ReorderableSelectionState
import com.example.ui.components.moveListItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomIconsAndReorderTest {

  @Test
  fun `explicit customAppIconKey overrides all built-in themes and followSystem when enabled`() {
    val palette = CustomThemePalette()
    val overrideKey = AppIconPreset.HOT_PINK.storageKey

    for (theme in AppThemeOption.entries) {
      val resolved =
        AppIconPreset.resolveActivePreset(
          themedIconEnabled = true,
          appTheme = theme,
          followSystemTheme = false,
          systemInDarkTheme = false,
          customPalette = palette,
          customAppIconKey = overrideKey,
        )
      assertEquals("Expected override for theme $theme", AppIconPreset.HOT_PINK, resolved)
    }

    assertEquals(
      AppIconPreset.MINT_GLOW,
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = true,
        appTheme = AppThemeOption.DEFAULT,
        followSystemTheme = true,
        systemInDarkTheme = true,
        customPalette = palette,
        customAppIconKey = AppIconPreset.MINT_GLOW.storageKey,
      ),
    )

    assertEquals(
      AppIconPreset.DEFAULT,
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = false,
        appTheme = AppThemeOption.RED_BLACK,
        followSystemTheme = false,
        systemInDarkTheme = true,
        customPalette = palette,
        customAppIconKey = overrideKey,
      ),
    )

    // Null override delegates to resolveThemeAutoPreset
    assertEquals(
      AppIconPreset.resolveThemeAutoPreset(
        appTheme = AppThemeOption.WARM_BEDTIME,
        followSystemTheme = false,
        systemInDarkTheme = false,
        customPalette = palette,
      ),
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = true,
        appTheme = AppThemeOption.WARM_BEDTIME,
        followSystemTheme = false,
        systemInDarkTheme = false,
        customPalette = palette,
        customAppIconKey = null,
      ),
    )
    assertEquals(
      AppIconPreset.DARK,
      AppIconPreset.resolveThemeAutoPreset(
        appTheme = AppThemeOption.LIGHT,
        followSystemTheme = true,
        systemInDarkTheme = true,
        customPalette = palette,
      ),
    )
    assertEquals(
      AppIconPreset.LIGHT,
      AppIconPreset.resolveThemeAutoPreset(
        appTheme = AppThemeOption.DARK,
        followSystemTheme = true,
        systemInDarkTheme = false,
        customPalette = palette,
      ),
    )
  }

  @Test
  fun `consumePendingCosmeticsReturn prefers intent extra clears one-shot marker and enforces TTL`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val baseNow = 1_800_000_000_000L

    // Clear any leftover marker
    AppIconManager.consumePendingCosmeticsReturn(context, null, baseNow)

    // Fresh preference marker returns target once, then clears
    AppIconManager.savePendingCosmeticsReturn(context, "themed_app_icon", baseNow)
    assertEquals(
      "themed_app_icon",
      AppIconManager.consumePendingCosmeticsReturn(context, null, baseNow + 4_000L),
    )
    assertNull(AppIconManager.consumePendingCosmeticsReturn(context, null, baseNow + 4_100L))

    // Expired marker returns null and clears
    AppIconManager.savePendingCosmeticsReturn(context, "themed_app_icon", baseNow)
    assertNull(
      AppIconManager.consumePendingCosmeticsReturn(
        context,
        null,
        baseNow + AppIconManager.RETURN_MARKER_TTL_MILLIS + 1L,
      )
    )

    // Negative clock skew also returns null
    AppIconManager.savePendingCosmeticsReturn(context, "themed_app_icon", baseNow)
    assertNull(AppIconManager.consumePendingCosmeticsReturn(context, null, baseNow - 500L))

    // Intent extra takes precedence, strips extra from Intent, and clears preference marker too
    AppIconManager.savePendingCosmeticsReturn(context, "app_theme", baseNow)
    val intent =
      Intent().putExtra(AppIconManager.EXTRA_RETURN_COSMETICS_SCROLL_TO, "themed_app_icon")
    assertEquals(
      "themed_app_icon",
      AppIconManager.consumePendingCosmeticsReturn(context, intent, baseNow + 1_000L),
    )
    assertFalse(intent.hasExtra(AppIconManager.EXTRA_RETURN_COSMETICS_SCROLL_TO))
    assertNull(AppIconManager.consumePendingCosmeticsReturn(context, null, baseNow + 1_200L))
  }

  @Test
  fun `moveListItem and ReorderableSelectionState handle selection and optimistic ordering`() {
    assertEquals(listOf("b", "c", "a"), moveListItem(listOf("a", "b", "c"), 0, 2))
    assertEquals(listOf("c", "a", "b"), moveListItem(listOf("a", "b", "c"), 2, 0))
    assertEquals(listOf("a", "b"), moveListItem(listOf("a", "b"), 1, 1))
    assertEquals(listOf("a", "b"), moveListItem(listOf("a", "b"), -1, 1))
    assertEquals(listOf("a", "b"), moveListItem(listOf("a", "b"), 0, 5))
    assertEquals(emptyList<String>(), moveListItem(emptyList<String>(), 0, 0))

    val state = ReorderableSelectionState()
    assertFalse(state.isSelectionMode)
    state.toggleSelection(10L)
    state.toggleSelection(20L)
    assertTrue(state.isSelectionMode)
    assertEquals(2, state.selectedCount)
    assertTrue(state.isSelected(10L))
    state.toggleSelection(10L)
    assertFalse(state.isSelected(10L))
    assertEquals(1, state.selectedCount)

    state.selectAll(listOf(10L, 20L, 30L))
    assertEquals(setOf(10L, 20L, 30L), state.selectedIds)
    state.retainExisting(setOf(10L, 30L))
    assertEquals(setOf(10L, 30L), state.selectedIds)
    state.clearSelection()
    assertFalse(state.isSelectionMode)

    // Optimistic ordering preserves newly inserted item and clears once source catches up
    val source = listOf(1L to "A", 2L to "B", 3L to "C")
    state.pendingCommittedOrder = listOf(3L, 1L, 2L)
    assertEquals(listOf(3L, 1L, 2L), state.orderedItems(source) { it.first }.map { it.first })
    val sourceWithExtra = source + (4L to "D")
    assertEquals(
      listOf(3L, 1L, 2L, 4L),
      state.orderedItems(sourceWithExtra) { it.first }.map { it.first },
    )
    state.syncWithSourceIds(listOf(3L, 1L, 2L))
    assertNull(state.pendingCommittedOrder)

    // Active drag workingOrder takes priority over pendingCommittedOrder
    state.draggingId = 2L
    state.workingOrder = listOf(2L, 3L, 1L)
    state.pendingCommittedOrder = listOf(1L, 2L, 3L)
    assertEquals(listOf(2L, 3L, 1L), state.orderedItems(source) { it.first }.map { it.first })
  }

  @Test
  fun `BackupManager round-trips sortOrder and falls back to array index for legacy JSON`() {
    val backup =
      VaultLockBackupData(
        exportedAtMillis = 1_800_000_000_000L,
        preferences = VaultLockPreferences(),
        appLists =
          listOf(
            AppListEntity(id = 1L, name = "Second", isBlocklistMode = false, sortOrder = 5),
            AppListEntity(id = 2L, name = "First", isBlocklistMode = true, sortOrder = 1),
          ),
        schedules =
          listOf(
            ScheduleEntity(
              id = 10L,
              label = "Late",
              daysMask = Weekday.ALL_DAYS_MASK,
              startMinutes = 22 * 60,
              endMinutes = 6 * 60,
              sortOrder = 9,
            ),
            ScheduleEntity(
              id = 11L,
              label = "Early",
              daysMask = Weekday.WEEKDAYS_MASK,
              startMinutes = 8 * 60,
              endMinutes = 12 * 60,
              sortOrder = 2,
            ),
          ),
        allowedApps = emptyList(),
        drawerFolders = emptyList(),
        drawerAppConfigs = emptyList(),
      )

    val parsed = BackupManager.parseFromJson(BackupManager.serializeToJson(backup)).getOrThrow()
    assertEquals(listOf(5, 1), parsed.appLists.map { it.sortOrder })
    assertEquals(listOf(9, 2), parsed.schedules.map { it.sortOrder })

    val legacyJson =
      """
      {
        "backupVersion": ${VaultLockBackupData.CURRENT_BACKUP_VERSION},
        "exportedAtMillis": 1800000000000,
        "preferences": {},
        "appLists": [
          {"id": 1, "name": "Alpha", "isBlocklistMode": false},
          {"id": 2, "name": "Beta", "isBlocklistMode": true}
        ],
        "schedules": [
          {"id": 10, "label": "First", "daysMask": 127, "startMinutes": 540, "endMinutes": 600, "enabled": true},
          {"id": 11, "label": "Second", "daysMask": 127, "startMinutes": 60, "endMinutes": 120, "enabled": false}
        ]
      }
      """.trimIndent()
    val parsedLegacy = BackupManager.parseFromJson(legacyJson).getOrThrow()
    assertEquals(listOf(0, 1), parsedLegacy.appLists.map { it.sortOrder })
    assertEquals(listOf(0, 1), parsedLegacy.schedules.map { it.sortOrder })
  }

  @Test
  fun `MIGRATION_10_11 backfills sortOrder and repository reorder and batch delete persist`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val dbName = "migration_10_11_test_${System.nanoTime()}.db"
      val helper =
        object : SQLiteOpenHelper(context, dbName, null, 10) {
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
                `extraDays` INTEGER NOT NULL DEFAULT 0,
                `enabled` INTEGER NOT NULL,
                `lockAtStart` INTEGER NOT NULL,
                `reminderMinutesBefore` INTEGER NOT NULL DEFAULT 0,
                `useCustomAllowlist` INTEGER NOT NULL DEFAULT 0,
                `isBlocklistMode` INTEGER NOT NULL DEFAULT 0,
                `enabledSinceMillis` INTEGER NOT NULL DEFAULT 0,
                `appListId` INTEGER,
                `requireAccountabilityPassword` INTEGER NOT NULL DEFAULT 0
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
                `appListId` INTEGER NOT NULL DEFAULT 0,
                `name` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `isHidden` INTEGER NOT NULL DEFAULT 0
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `drawer_app_configs` (
                `appListId` INTEGER NOT NULL DEFAULT 0,
                `packageName` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `folderId` INTEGER,
                `isHidden` INTEGER NOT NULL,
                `launchCount` INTEGER NOT NULL,
                `lastLaunchedAtMillis` INTEGER NOT NULL,
                PRIMARY KEY(`appListId`, `packageName`)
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
                `createdAtMillis` INTEGER NOT NULL DEFAULT 0,
                `drawerSortMode` TEXT NOT NULL DEFAULT 'custom'
              )
              """.trimIndent()
            )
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
            db.execSQL(
              "INSERT INTO `app_lists` (`id`, `name`, `isBlocklistMode`, `createdAtMillis`, `drawerSortMode`) VALUES (1, 'Newer', 0, 3000, 'custom')"
            )
            db.execSQL(
              "INSERT INTO `app_lists` (`id`, `name`, `isBlocklistMode`, `createdAtMillis`, `drawerSortMode`) VALUES (2, 'Older', 1, 1000, 'custom')"
            )
            db.execSQL(
              "INSERT INTO `schedules` (`id`, `label`, `daysMask`, `startMinutes`, `endMinutes`, `enabled`, `lockAtStart`) VALUES (1, 'Evening', 127, 1200, 1320, 1, 1)"
            )
            db.execSQL(
              "INSERT INTO `schedules` (`id`, `label`, `daysMask`, `startMinutes`, `endMinutes`, `enabled`, `lockAtStart`) VALUES (2, 'Morning', 127, 480, 600, 1, 1)"
            )
          }

          override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
      helper.writableDatabase.close()

      val db =
        Room.databaseBuilder(context, VaultLockDatabase::class.java, dbName)
          .addMigrations(VaultLockDatabase.MIGRATION_10_11, VaultLockDatabase.MIGRATION_11_12)
          .allowMainThreadQueries()
          .build()
      val prefsRepo = UserPreferencesRepository(context)
      val repo = VaultLockRepository(db.vaultLockDao(), prefsRepo)

      try {
        // Backfill preserved legacy ordering: app_lists by createdAtMillis ASC, schedules by startMinutes ASC
        assertEquals(listOf("Older", "Newer"), repo.getAppLists().map { it.name })
        assertEquals(listOf(0, 1), repo.getAppLists().map { it.sortOrder })
        assertEquals(listOf("Morning", "Evening"), repo.getAllSchedules().map { it.label })
        assertEquals(listOf(0, 1), repo.getAllSchedules().map { it.sortOrder })

        // Reorder lists & schedules and add a new item (should append at end)
        val thirdListId = repo.createAppList("Third", false, emptySet(), false)
        assertEquals(listOf(2L, 1L, thirdListId), repo.getAppLists().map { it.id })
        repo.reorderAppLists(listOf(thirdListId, 1L, 2L))
        assertEquals(listOf(thirdListId, 1L, 2L), repo.getAppLists().map { it.id })

        val thirdSchedId =
          repo.upsertSchedule(
            ScheduleEntity(
              label = "Midday",
              daysMask = Weekday.ALL_DAYS_MASK,
              startMinutes = 720,
              endMinutes = 780,
            )
          )
        repo.reorderSchedules(listOf(thirdSchedId, 1L, 2L))
        assertEquals(listOf(thirdSchedId, 1L, 2L), repo.getAllSchedules().map { it.id })

        // Editing an existing schedule keeps its custom sortOrder
        val midday = repo.getScheduleById(thirdSchedId)!!
        repo.upsertSchedule(midday.copy(label = "Midday Edited"))
        assertEquals(listOf(thirdSchedId, 1L, 2L), repo.getAllSchedules().map { it.id })

        // Batch delete removes multiple items cleanly
        repo.deleteAppLists(listOf(1L, thirdListId))
        assertEquals(listOf(2L), repo.getAppLists().map { it.id })

        repo.deleteSchedules(listOf(1L, thirdSchedId))
        assertEquals(listOf(2L), repo.getAllSchedules().map { it.id })
      } finally {
        db.close()
        context.deleteDatabase(dbName)
      }
    }
}

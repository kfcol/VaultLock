package com.example

import com.example.data.AllowlistScope
import com.example.data.AllowedAppEntity
import com.example.data.DrawerAppConfigEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.ScheduleEntity
import com.example.data.VaultLockPreferences
import com.example.domain.AppThemeOption
import com.example.domain.BackupManager
import com.example.domain.VaultLockBackupData
import com.example.domain.Weekday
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
class BackupManagerTest {

  @Test
  fun `serializeToJson and parseFromJson preserve all preferences schedules allowlists and folders`() {
    val original =
      VaultLockBackupData(
        exportedAtMillis = 1_795_000_000_000L,
        preferences =
          VaultLockPreferences(
            separateAllowlists = true,
            preferDeviceAdminLock = true,
            cooldownMillis = 2000L,
            lockAtScheduleStart = false,
            allowEmergencyAndKeyboards = false,
            drawerSortMode = DrawerSortMode.ALPHABETICAL,
            allowExtendedLockDuration = true,
            appTheme = AppThemeOption.WARM_BEDTIME,
            followSystemTheme = false,
            guardAndroidSettings = true,
            preLockDelaySeconds = 15,
            customDurationPresets = listOf(10, 25, 90, 2880),
            warnZeroAllowedApps = false,
          ),
        schedules =
          listOf(
            ScheduleEntity(
              id = 7L,
              label = "Sleep Vault",
              daysMask = Weekday.WEEKDAYS_MASK,
              startMinutes = 22 * 60,
              endMinutes = 6 * 60 + 30,
              enabled = true,
              lockAtStart = false,
              reminderMinutesBefore = 20,
              useCustomAllowlist = true,
            )
          ),
        allowedApps =
          listOf(
            AllowedAppEntity("com.example.notes", AllowlistScope.LOCK_NOW.storageKey, 100L),
            AllowedAppEntity("com.example.alarm", AllowlistScope.scheduleScopeKey(7L), 200L),
          ),
        drawerFolders =
          listOf(
            DrawerFolderEntity(id = 3L, name = "Utilities", sortOrder = 0)
          ),
        drawerAppConfigs =
          listOf(
            DrawerAppConfigEntity(
              packageName = "com.example.notes",
              sortOrder = 0,
              folderId = 3L,
              isHidden = false,
              launchCount = 12,
              lastLaunchedAtMillis = 9999L,
            ),
            DrawerAppConfigEntity(
              packageName = "com.example.alarm",
              sortOrder = 1,
              folderId = null,
              isHidden = true,
              launchCount = 1,
              lastLaunchedAtMillis = 555L,
            ),
          ),
      )

    val json = BackupManager.serializeToJson(original)
    val parsed = BackupManager.parseFromJson(json).getOrThrow()

    assertEquals(original.preferences.separateAllowlists, parsed.preferences.separateAllowlists)
    assertEquals(original.preferences.preferDeviceAdminLock, parsed.preferences.preferDeviceAdminLock)
    assertEquals(original.preferences.cooldownMillis, parsed.preferences.cooldownMillis)
    assertEquals(original.preferences.lockAtScheduleStart, parsed.preferences.lockAtScheduleStart)
    assertEquals(
      original.preferences.allowEmergencyAndKeyboards,
      parsed.preferences.allowEmergencyAndKeyboards,
    )
    assertEquals(original.preferences.drawerSortMode, parsed.preferences.drawerSortMode)
    assertEquals(
      original.preferences.allowExtendedLockDuration,
      parsed.preferences.allowExtendedLockDuration,
    )
    assertEquals(original.preferences.appTheme, parsed.preferences.appTheme)
    assertEquals(original.preferences.followSystemTheme, parsed.preferences.followSystemTheme)
    assertEquals(original.preferences.guardAndroidSettings, parsed.preferences.guardAndroidSettings)
    assertEquals(original.preferences.preLockDelaySeconds, parsed.preferences.preLockDelaySeconds)
    assertEquals(
      original.preferences.customDurationPresets,
      parsed.preferences.customDurationPresets,
    )
    assertFalse(parsed.preferences.warnZeroAllowedApps)

    assertEquals(1, parsed.schedules.size)
    assertEquals("Sleep Vault", parsed.schedules[0].label)
    assertTrue(parsed.schedules[0].useCustomAllowlist)
    assertEquals(20, parsed.schedules[0].reminderMinutesBefore)

    assertEquals(2, parsed.allowedApps.size)
    assertEquals(AllowlistScope.scheduleScopeKey(7L), parsed.allowedApps[1].scope)

    assertEquals(1, parsed.drawerFolders.size)
    assertEquals("Utilities", parsed.drawerFolders[0].name)

    assertEquals(2, parsed.drawerAppConfigs.size)
    assertEquals(3L, parsed.drawerAppConfigs[0].folderId)
    assertNull(parsed.drawerAppConfigs[1].folderId)
    assertTrue(parsed.drawerAppConfigs[1].isHidden)
  }

  @Test
  fun `parseFromJson rejects unsupported backup version and malformed input`() {
    assertTrue(BackupManager.parseFromJson("{not-json").isFailure)
    assertTrue(BackupManager.parseFromJson("""{"backupVersion": 999}""").isFailure)
  }
}

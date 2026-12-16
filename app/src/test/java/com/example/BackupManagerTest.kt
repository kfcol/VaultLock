package com.example

import com.example.data.AllowlistEnforcementAction
import com.example.data.AllowlistScope
import com.example.data.AllowedAppEntity
import com.example.data.AppFilterMode
import com.example.data.AppListEntity
import com.example.data.AutoBlockNewInstallsMode
import com.example.data.BlocklistBlockAction
import com.example.data.DrawerAccessMode
import com.example.data.DrawerAppConfigEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.HapticFeedbackMode
import com.example.data.LockDayStatEntity
import com.example.data.NotificationMuteMode
import com.example.data.ScheduleEntity
import com.example.data.TimeFormatPreference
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
  fun `serializeToJson and parseFromJson preserve all preferences appLists schedules folders and stats`() {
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
            lockNowFilterMode = AppFilterMode.BLOCKLIST,
            disableFaceUnlockWhileLocked = true,
            baselineDailyUsageMillis = 12_345_000L,
            baselineRecordedAtMillis = 1_794_000_000_000L,
            delayScheduleLockUntilAppCloses = true,
            requirePasswordToDisableActiveSchedule = false,
            defaultAppListId = 10L,
            lockNowAppListId = 11L,
            blocklistBlockAction = BlocklistBlockAction.GO_HOME_AND_CLOSE,
            drawerAccessMode = DrawerAccessMode.BOTH,
            floatingDrawerButtonEnabled = true,
            allowUnprotectedBlockedPopupDeactivate = true,
            timeFormatPreference = TimeFormatPreference.H24,
            usageBaselineWindowDays = 7,
            usageTrackingResetAtMillis = 1_794_500_000_000L,
            statsExcludedPackages = setOf("com.aistudio.vaultlock.kpxwrm", "com.example.chess"),
            statsUsageRangeDays = 30,
            statsChartDays = 14,
            themedAppIconEnabled = true,
            customAppIconKey = "black_white",
            allowlistEnforcementAction = AllowlistEnforcementAction.LOCKED_POPUP_AND_DRAWER,
            extendActiveLockEnabled = false,
            extendActiveLockRequireUnlocked = false,
            strictNoCancelFeatureEnabled = false,
            dailyLaunchLimitsFeatureEnabled = true,
            autoBlockNewInstallsEnabled = true,
            autoBlockNewInstallsMode = AutoBlockNewInstallsMode.ADD_TO_BLOCKLIST,
            appOpenBiometricLockEnabled = true,
            appOpenBiometricTimeoutSeconds = 60,
            hapticFeedbackMode = HapticFeedbackMode.STRONG,
            focusChimesEnabled = true,
            lockEventLogLimit = 50,
            drawerShowClockBattery = false,
            drawerShowCountdown = false,
            drawerShowTorchToggle = true,
            drawerPinnedDialNumbers = "911,555-0100",
            blockedPopupTitle = "Stay Sharp",
            blockedPopupMessage = "Keep going.",
            blockedPopupShowAttempts = false,
            cardDensityCompact = true,
            notificationMuteMode = NotificationMuteMode.MUTE_AND_HOLD,
            dailyBudgetResetHour = 5,
            externalAutomationEnabled = true,
            externalAutomationSecret = "should-never-export",
            settingsPageBlockerEnabled = true,
            settingsPageBlockerReturnToSettings = false,
          ),
        appLists =
          listOf(
            AppListEntity(
              id = 10L,
              name = "Essentials",
              isBlocklistMode = false,
              createdAtMillis = 111L,
              drawerSortMode = DrawerSortMode.MOST_USED.storageKey,
            ),
            AppListEntity(id = 11L, name = "Distractions", isBlocklistMode = true, createdAtMillis = 222L),
          ),
        schedules =
          listOf(
            ScheduleEntity(
              id = 7L,
              label = "Sleep Vault",
              daysMask = Weekday.WEEKDAYS_MASK,
              startMinutes = 22 * 60,
              endMinutes = 6 * 60 + 30,
              extraDays = 2,
              enabled = true,
              lockAtStart = false,
              reminderMinutesBefore = 20,
              useCustomAllowlist = false,
              isBlocklistMode = true,
              enabledSinceMillis = 1_793_000_000_000L,
              appListId = 11L,
            )
          ),
        allowedApps =
          listOf(
            AllowedAppEntity("com.example.notes", AllowlistScope.listScopeKey(10L), 100L),
            AllowedAppEntity("com.example.social", AllowlistScope.listScopeKey(11L), 200L),
          ),
        drawerFolders =
          listOf(
            DrawerFolderEntity(id = 3L, appListId = 10L, name = "Utilities", sortOrder = 0, isHidden = true)
          ),
        drawerAppConfigs =
          listOf(
            DrawerAppConfigEntity(
              appListId = 10L,
              packageName = "com.example.notes",
              sortOrder = 0,
              folderId = 3L,
              isHidden = false,
              launchCount = 12,
              lastLaunchedAtMillis = 9999L,
            ),
            DrawerAppConfigEntity(
              appListId = 10L,
              packageName = "com.example.alarm",
              sortOrder = 1,
              folderId = null,
              isHidden = true,
              launchCount = 1,
              lastLaunchedAtMillis = 555L,
            ),
          ),
        lockDayStats =
          listOf(
            LockDayStatEntity(
              dayKey = "2026-11-27",
              lockedMillis = 5_400_000L,
              completedSessions = 2,
              blockedAttempts = 9,
              hadLockSuccess = true,
            )
          ),
      )

    val json = BackupManager.serializeToJson(original)
    val parsed = BackupManager.parseFromJson(json).getOrThrow()

    assertEquals(VaultLockBackupData.CURRENT_BACKUP_VERSION, parsed.backupVersion)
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
    assertEquals(AppFilterMode.BLOCKLIST, parsed.preferences.lockNowFilterMode)
    assertTrue(parsed.preferences.disableFaceUnlockWhileLocked)
    assertEquals(12_345_000L, parsed.preferences.baselineDailyUsageMillis)
    assertEquals(1_794_000_000_000L, parsed.preferences.baselineRecordedAtMillis)
    assertTrue(parsed.preferences.delayScheduleLockUntilAppCloses)
    assertFalse(parsed.preferences.requirePasswordToDisableActiveSchedule)
    assertEquals(10L, parsed.preferences.defaultAppListId)
    assertEquals(11L, parsed.preferences.lockNowAppListId)
    assertEquals(BlocklistBlockAction.GO_HOME_AND_CLOSE, parsed.preferences.blocklistBlockAction)
    assertEquals(DrawerAccessMode.BOTH, parsed.preferences.drawerAccessMode)
    assertTrue(parsed.preferences.floatingDrawerButtonEnabled)
    assertTrue(parsed.preferences.allowUnprotectedBlockedPopupDeactivate)
    assertEquals(TimeFormatPreference.H24, parsed.preferences.timeFormatPreference)
    assertEquals(7, parsed.preferences.usageBaselineWindowDays)
    assertEquals(1_794_500_000_000L, parsed.preferences.usageTrackingResetAtMillis)
    assertEquals(
      setOf("com.aistudio.vaultlock.kpxwrm", "com.example.chess"),
      parsed.preferences.statsExcludedPackages,
    )
    assertEquals(30, parsed.preferences.statsUsageRangeDays)
    assertEquals(14, parsed.preferences.statsChartDays)
    assertTrue(parsed.preferences.themedAppIconEnabled)
    assertEquals("black_white", parsed.preferences.customAppIconKey)
    assertEquals(
      AllowlistEnforcementAction.LOCKED_POPUP_AND_DRAWER,
      parsed.preferences.allowlistEnforcementAction,
    )
    assertFalse(parsed.preferences.extendActiveLockEnabled)
    assertFalse(parsed.preferences.extendActiveLockRequireUnlocked)
    assertFalse(parsed.preferences.strictNoCancelFeatureEnabled)
    assertTrue(parsed.preferences.dailyLaunchLimitsFeatureEnabled)
    assertTrue(parsed.preferences.autoBlockNewInstallsEnabled)
    assertEquals(
      AutoBlockNewInstallsMode.ADD_TO_BLOCKLIST,
      parsed.preferences.autoBlockNewInstallsMode,
    )
    assertTrue(parsed.preferences.appOpenBiometricLockEnabled)
    assertEquals(60, parsed.preferences.appOpenBiometricTimeoutSeconds)
    assertEquals(HapticFeedbackMode.STRONG, parsed.preferences.hapticFeedbackMode)
    assertTrue(parsed.preferences.focusChimesEnabled)
    assertEquals(50, parsed.preferences.lockEventLogLimit)
    assertFalse(parsed.preferences.drawerShowClockBattery)
    assertFalse(parsed.preferences.drawerShowCountdown)
    assertTrue(parsed.preferences.drawerShowTorchToggle)
    assertEquals("911,555-0100", parsed.preferences.drawerPinnedDialNumbers)
    assertEquals("Stay Sharp", parsed.preferences.blockedPopupTitle)
    assertEquals("Keep going.", parsed.preferences.blockedPopupMessage)
    assertFalse(parsed.preferences.blockedPopupShowAttempts)
    assertTrue(parsed.preferences.cardDensityCompact)
    assertEquals(NotificationMuteMode.MUTE_AND_HOLD, parsed.preferences.notificationMuteMode)
    assertEquals(5, parsed.preferences.dailyBudgetResetHour)
    assertTrue(parsed.preferences.externalAutomationEnabled)
    assertEquals("", parsed.preferences.externalAutomationSecret)
    assertTrue(parsed.preferences.settingsPageBlockerEnabled)
    assertFalse(parsed.preferences.settingsPageBlockerReturnToSettings)
    assertFalse(json.contains("should-never-export"))

    assertEquals(2, parsed.appLists.size)
    assertEquals("Essentials", parsed.appLists[0].name)
    assertFalse(parsed.appLists[0].isBlocklistMode)
    assertEquals(DrawerSortMode.MOST_USED, parsed.appLists[0].resolvedDrawerSortMode())
    assertEquals("Distractions", parsed.appLists[1].name)
    assertTrue(parsed.appLists[1].isBlocklistMode)

    assertEquals(1, parsed.schedules.size)
    assertEquals("Sleep Vault", parsed.schedules[0].label)
    assertEquals(2, parsed.schedules[0].extraDays)
    assertTrue(parsed.schedules[0].isBlocklistMode)
    assertEquals(11L, parsed.schedules[0].appListId)
    assertEquals(1_793_000_000_000L, parsed.schedules[0].enabledSinceMillis)
    assertEquals(20, parsed.schedules[0].reminderMinutesBefore)

    assertEquals(2, parsed.allowedApps.size)
    assertEquals(AllowlistScope.listScopeKey(11L), parsed.allowedApps[1].scope)

    assertEquals(1, parsed.drawerFolders.size)
    assertEquals(10L, parsed.drawerFolders[0].appListId)
    assertEquals("Utilities", parsed.drawerFolders[0].name)
    assertTrue(parsed.drawerFolders[0].isHidden)

    assertEquals(2, parsed.drawerAppConfigs.size)
    assertEquals(10L, parsed.drawerAppConfigs[0].appListId)
    assertEquals(3L, parsed.drawerAppConfigs[0].folderId)
    assertNull(parsed.drawerAppConfigs[1].folderId)
    assertTrue(parsed.drawerAppConfigs[1].isHidden)

    assertEquals(1, parsed.lockDayStats.size)
    assertEquals("2026-11-27", parsed.lockDayStats[0].dayKey)
    assertEquals(5_400_000L, parsed.lockDayStats[0].lockedMillis)
    assertEquals(9, parsed.lockDayStats[0].blockedAttempts)
    assertTrue(parsed.lockDayStats[0].hadLockSuccess)
  }

  @Test
  fun `parseFromJson supports legacy v2 backups and rejects unsupported versions`() {
    val legacyV2Json =
      """
      {
        "backupVersion": 2,
        "exportedAtMillis": 1794000000000,
        "preferences": { "lockNowFilterMode": "allowlist" },
        "schedules": [],
        "allowedApps": [{"packageName": "com.example.notes", "scope": "lock_now", "addedAtMillis": 100}]
      }
      """.trimIndent()
    val v2Result = BackupManager.parseFromJson(legacyV2Json).getOrThrow()
    assertEquals(2, v2Result.backupVersion)
    assertTrue(v2Result.appLists.isEmpty())
    assertEquals(1, v2Result.allowedApps.size)
    assertTrue(v2Result.preferences.requirePasswordToDisableActiveSchedule)
    assertEquals(BlocklistBlockAction.FULLSCREEN_POPUP, v2Result.preferences.blocklistBlockAction)
    assertEquals(DrawerAccessMode.NOTIFICATION_ONLY, v2Result.preferences.drawerAccessMode)
    assertFalse(v2Result.preferences.floatingDrawerButtonEnabled)
    assertFalse(v2Result.preferences.allowUnprotectedBlockedPopupDeactivate)
    assertEquals(TimeFormatPreference.SYSTEM, v2Result.preferences.timeFormatPreference)
    assertEquals(14, v2Result.preferences.usageBaselineWindowDays)
    assertEquals(0L, v2Result.preferences.usageTrackingResetAtMillis)
    assertTrue(v2Result.preferences.statsExcludedPackages.isEmpty())
    assertEquals(7, v2Result.preferences.statsUsageRangeDays)
    assertEquals(7, v2Result.preferences.statsChartDays)
    assertFalse(v2Result.preferences.themedAppIconEnabled)
    assertNull(v2Result.preferences.customAppIconKey)
    assertTrue(v2Result.preferences.settingsPageBlockerReturnToSettings)

    assertTrue(BackupManager.parseFromJson("{not-json").isFailure)
    assertTrue(BackupManager.parseFromJson("""{"backupVersion": 999}""").isFailure)
  }

  @Test
  fun `backups never export accountability lock settings passwords or per-schedule tags and strip them on import`() {
    val withAccountability =
      VaultLockBackupData(
        exportedAtMillis = 1_796_000_000_000L,
        preferences =
          VaultLockPreferences(
            hasDeactivationPassword = true,
            accountabilityLockEnabled = true,
            hasAccountabilityPassword = true,
            appAccountabilityLockEnabled = false,
            scheduleAccountabilityLockEnabled = true,
            pauseDeactivationPasswordForAppLock = true,
            blockDeactivationPasswordForSchedules = true,
          ),
        schedules =
          listOf(
            ScheduleEntity(
              id = 9L,
              label = "Strict Bedtime",
              daysMask = Weekday.ALL_DAYS_MASK,
              startMinutes = 22 * 60,
              endMinutes = 6 * 60,
              enabled = true,
              requireAccountabilityPassword = true,
            )
          ),
        allowedApps = emptyList(),
        drawerFolders = emptyList(),
        drawerAppConfigs = emptyList(),
      )

    val exportedJson = BackupManager.serializeToJson(withAccountability)
    assertFalse(exportedJson.contains("accountability", ignoreCase = true))
    assertFalse(exportedJson.contains("pbkdf2", ignoreCase = true))
    assertFalse(exportedJson.contains("requireAccountabilityPassword"))

    val parsedFromExport = BackupManager.parseFromJson(exportedJson).getOrThrow()
    assertFalse(parsedFromExport.preferences.accountabilityLockEnabled)
    assertFalse(parsedFromExport.preferences.hasAccountabilityPassword)
    assertFalse(parsedFromExport.preferences.appAccountabilityLockEnabled)
    assertFalse(parsedFromExport.preferences.scheduleAccountabilityLockEnabled)
    assertEquals(1, parsedFromExport.schedules.size)
    assertFalse(parsedFromExport.schedules[0].requireAccountabilityPassword)

    // Even if a raw JSON file injects requireAccountabilityPassword = true, import resets it to false
    val tamperedJson =
      """
      {
        "backupVersion": ${VaultLockBackupData.CURRENT_BACKUP_VERSION},
        "exportedAtMillis": 1796000000000,
        "preferences": {
          "accountabilityLockEnabled": true,
          "hasAccountabilityPassword": true,
          "appAccountabilityLockEnabled": true,
          "scheduleAccountabilityLockEnabled": true
        },
        "schedules": [
          {
            "id": 9,
            "label": "Tampered",
            "daysMask": 127,
            "startMinutes": 60,
            "endMinutes": 120,
            "enabled": true,
            "requireAccountabilityPassword": true
          }
        ]
      }
      """.trimIndent()
    val parsedTampered = BackupManager.parseFromJson(tamperedJson).getOrThrow()
    assertFalse(parsedTampered.preferences.accountabilityLockEnabled)
    assertFalse(parsedTampered.preferences.hasAccountabilityPassword)
    assertFalse(parsedTampered.schedules[0].requireAccountabilityPassword)
  }
}

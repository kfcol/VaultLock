package com.example.domain

import com.example.data.AllowlistEnforcementAction
import com.example.data.AllowlistScope
import com.example.data.AllowedAppEntity
import com.example.data.AppFilterMode
import com.example.data.AppListEntity
import com.example.data.AppListMode
import com.example.data.AutoBlockNewInstallsMode
import com.example.data.BlocklistBlockAction
import com.example.data.BudgetExceededAction
import com.example.data.DrawerAccessMode
import com.example.data.DrawerAppConfigEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.HapticFeedbackMode
import com.example.data.LockDayStatEntity
import com.example.data.NotificationMuteMode
import com.example.data.ScheduleEntity
import com.example.data.SettingsPageBlockerScope
import com.example.data.TimeFormatPreference
import com.example.data.UserPreferencesRepository
import com.example.data.VaultLockPreferences
import org.json.JSONArray
import org.json.JSONObject

data class VaultLockBackupData(
  val backupVersion: Int = CURRENT_BACKUP_VERSION,
  val exportedAtMillis: Long = System.currentTimeMillis(),
  val preferences: VaultLockPreferences,
  val schedules: List<ScheduleEntity>,
  val allowedApps: List<AllowedAppEntity>,
  val drawerFolders: List<DrawerFolderEntity>,
  val drawerAppConfigs: List<DrawerAppConfigEntity>,
  val lockDayStats: List<LockDayStatEntity> = emptyList(),
  val appLists: List<AppListEntity> = emptyList(),
) {
  companion object {
    const val CURRENT_BACKUP_VERSION = 5
  }
}

object BackupManager {

  fun serializeToJson(data: VaultLockBackupData): String {
    val root = JSONObject()
    root.put("backupVersion", data.backupVersion)
    root.put("exportedAtMillis", data.exportedAtMillis)

    val prefsObj =
      JSONObject().apply {
        put("separateAllowlists", data.preferences.separateAllowlists)
        put("preferDeviceAdminLock", data.preferences.preferDeviceAdminLock)
        put("cooldownMillis", data.preferences.cooldownMillis)
        put("lockAtScheduleStart", data.preferences.lockAtScheduleStart)
        put("allowEmergencyAndKeyboards", data.preferences.allowEmergencyAndKeyboards)
        put("drawerSortMode", data.preferences.drawerSortMode.storageKey)
        put("allowExtendedLockDuration", data.preferences.allowExtendedLockDuration)
        put("appTheme", data.preferences.appTheme.storageKey)
        put("followSystemTheme", data.preferences.followSystemTheme)
        put("customThemePalette", data.preferences.customThemePalette.toStorageString())
        put("guardAndroidSettings", data.preferences.guardAndroidSettings)
        put("preLockDelaySeconds", data.preferences.preLockDelaySeconds)
        put("warnZeroAllowedApps", data.preferences.warnZeroAllowedApps)
        put("lockNowFilterMode", data.preferences.lockNowFilterMode.storageKey)
        put("disableFaceUnlockWhileLocked", data.preferences.disableFaceUnlockWhileLocked)
        put("baselineDailyUsageMillis", data.preferences.baselineDailyUsageMillis)
        put("baselineRecordedAtMillis", data.preferences.baselineRecordedAtMillis)
        put(
          "delayScheduleLockUntilAppCloses",
          data.preferences.delayScheduleLockUntilAppCloses,
        )
        put(
          "requirePasswordToDisableActiveSchedule",
          data.preferences.requirePasswordToDisableActiveSchedule,
        )
        if (data.preferences.defaultAppListId != null) {
          put("defaultAppListId", data.preferences.defaultAppListId)
        } else {
          put("defaultAppListId", JSONObject.NULL)
        }
        if (data.preferences.lockNowAppListId != null) {
          put("lockNowAppListId", data.preferences.lockNowAppListId)
        } else {
          put("lockNowAppListId", JSONObject.NULL)
        }
        put("blocklistBlockAction", data.preferences.blocklistBlockAction.storageKey)
        put("drawerAccessMode", data.preferences.drawerAccessMode.storageKey)
        put("floatingDrawerButtonEnabled", data.preferences.floatingDrawerButtonEnabled)
        put(
          "allowUnprotectedBlockedPopupDeactivate",
          data.preferences.allowUnprotectedBlockedPopupDeactivate,
        )
        put("timeFormatPreference", data.preferences.timeFormatPreference.storageKey)
        put("usageBaselineWindowDays", data.preferences.usageBaselineWindowDays)
        put("usageTrackingResetAtMillis", data.preferences.usageTrackingResetAtMillis)
        val presetsArr = JSONArray()
        data.preferences.customDurationPresets.forEach { presetsArr.put(it) }
        put("customDurationPresets", presetsArr)
        val excludedStatsArr = JSONArray()
        UserPreferencesRepository.sanitizePackageSet(data.preferences.statsExcludedPackages)
          .sorted()
          .forEach { excludedStatsArr.put(it) }
        put("statsExcludedPackages", excludedStatsArr)
        put(
          "statsUsageRangeDays",
          UserPreferencesRepository.sanitizeStatsUsageRangeDays(data.preferences.statsUsageRangeDays),
        )
        put(
          "statsChartDays",
          UserPreferencesRepository.sanitizeStatsChartDays(data.preferences.statsChartDays),
        )
        put("themedAppIconEnabled", data.preferences.themedAppIconEnabled)
        val iconKey = UserPreferencesRepository.sanitizeCustomAppIconKey(data.preferences.customAppIconKey)
        if (iconKey != null) {
          put("customAppIconKey", iconKey)
        } else {
          put("customAppIconKey", JSONObject.NULL)
        }
        put("allowlistEnforcementAction", data.preferences.allowlistEnforcementAction.storageKey)
        put("extendActiveLockEnabled", data.preferences.extendActiveLockEnabled)
        put("extendActiveLockRequireUnlocked", data.preferences.extendActiveLockRequireUnlocked)
        put("strictNoCancelFeatureEnabled", data.preferences.strictNoCancelFeatureEnabled)
        put("dailyLaunchLimitsFeatureEnabled", data.preferences.dailyLaunchLimitsFeatureEnabled)
        put("autoBlockNewInstallsEnabled", data.preferences.autoBlockNewInstallsEnabled)
        put("autoBlockNewInstallsMode", data.preferences.autoBlockNewInstallsMode.storageKey)
        put("appOpenBiometricLockEnabled", data.preferences.appOpenBiometricLockEnabled)
        put("appOpenBiometricTimeoutSeconds", data.preferences.appOpenBiometricTimeoutSeconds)
        put("hapticFeedbackMode", data.preferences.hapticFeedbackMode.storageKey)
        put("focusChimesEnabled", data.preferences.focusChimesEnabled)
        put("lockEventLogLimit", data.preferences.lockEventLogLimit)
        put("drawerShowClockBattery", data.preferences.drawerShowClockBattery)
        put("drawerShowCountdown", data.preferences.drawerShowCountdown)
        put("drawerShowTorchToggle", data.preferences.drawerShowTorchToggle)
        put("drawerPinnedDialNumbers", data.preferences.drawerPinnedDialNumbers)
        put("blockedPopupTitle", data.preferences.blockedPopupTitle)
        put("blockedPopupMessage", data.preferences.blockedPopupMessage)
        put("blockedPopupShowAttempts", data.preferences.blockedPopupShowAttempts)
        put("cardDensityCompact", data.preferences.cardDensityCompact)
        put("notificationMuteMode", data.preferences.notificationMuteMode.storageKey)
        put("dailyBudgetResetHour", data.preferences.dailyBudgetResetHour)
        put("externalAutomationEnabled", data.preferences.externalAutomationEnabled)
        put("settingsPageBlockerEnabled", data.preferences.settingsPageBlockerEnabled)
        put("settingsPageBlockerScope", data.preferences.settingsPageBlockerScope.storageKey)
        put(
          "settingsPageBlockerReturnToSettings",
          data.preferences.settingsPageBlockerReturnToSettings,
        )
        // Intentionally never export externalAutomationSecret or accountability lock settings / hashes / NFC / QR secrets.
      }
    root.put("preferences", prefsObj)

    val appListsArr = JSONArray()
    for (list in data.appLists) {
      appListsArr.put(
        JSONObject().apply {
          put("id", list.id)
          put("name", list.name)
          put("isBlocklistMode", list.isBlocklistMode)
          put("createdAtMillis", list.createdAtMillis)
          put("drawerSortMode", list.drawerSortMode)
          put("sortOrder", list.sortOrder)
          put("listMode", list.listMode)
          put("dailyBudgetMinutes", list.dailyBudgetMinutes)
          put("budgetAction", list.budgetAction)
          put("dailyLaunchLimit", list.dailyLaunchLimit)
          put("maxMinutesPerLaunch", list.maxMinutesPerLaunch)
          put("pauseBeforeOpenSeconds", list.pauseBeforeOpenSeconds)
          put("pauseDurationChoices", list.pauseDurationChoices)
          put("pauseCustomMessage", list.pauseCustomMessage)
          put("colorTagKey", list.colorTagKey ?: JSONObject.NULL)
          put("iconTagKey", list.iconTagKey ?: JSONObject.NULL)
        }
      )
    }
    root.put("appLists", appListsArr)

    val schedulesArr = JSONArray()
    for (s in data.schedules) {
      schedulesArr.put(
        JSONObject().apply {
          put("id", s.id)
          put("label", s.label)
          put("daysMask", s.daysMask)
          put("startMinutes", s.startMinutes)
          put("endMinutes", s.endMinutes)
          put("enabled", s.enabled)
          put("lockAtStart", s.lockAtStart)
          put("reminderMinutesBefore", s.reminderMinutesBefore)
          put("useCustomAllowlist", s.useCustomAllowlist)
          put("isBlocklistMode", s.isBlocklistMode)
          put("enabledSinceMillis", s.enabledSinceMillis)
          put("extraDays", s.extraDays)
          put("sortOrder", s.sortOrder)
          if (s.appListId != null) {
            put("appListId", s.appListId)
          } else {
            put("appListId", JSONObject.NULL)
          }
          put("startDateEpochDay", s.startDateEpochDay ?: JSONObject.NULL)
          put("endDateEpochDay", s.endDateEpochDay ?: JSONObject.NULL)
          put("allowlistActionOverride", s.allowlistActionOverride ?: JSONObject.NULL)
          put("colorTagKey", s.colorTagKey ?: JSONObject.NULL)
          put("iconTagKey", s.iconTagKey ?: JSONObject.NULL)
        }
      )
    }
    root.put("schedules", schedulesArr)

    val allowedArr = JSONArray()
    for (a in data.allowedApps) {
      allowedArr.put(
        JSONObject().apply {
          put("packageName", a.packageName)
          put("scope", a.scope)
          put("addedAtMillis", a.addedAtMillis)
        }
      )
    }
    root.put("allowedApps", allowedArr)

    val foldersArr = JSONArray()
    for (f in data.drawerFolders) {
      foldersArr.put(
        JSONObject().apply {
          put("id", f.id)
          put("appListId", f.appListId)
          put("name", f.name)
          put("sortOrder", f.sortOrder)
          put("isHidden", f.isHidden)
        }
      )
    }
    root.put("drawerFolders", foldersArr)

    val configsArr = JSONArray()
    for (c in data.drawerAppConfigs) {
      configsArr.put(
        JSONObject().apply {
          put("appListId", c.appListId)
          put("packageName", c.packageName)
          put("sortOrder", c.sortOrder)
          if (c.folderId != null) {
            put("folderId", c.folderId)
          } else {
            put("folderId", JSONObject.NULL)
          }
          put("isHidden", c.isHidden)
          put("launchCount", c.launchCount)
          put("lastLaunchedAtMillis", c.lastLaunchedAtMillis)
        }
      )
    }
    root.put("drawerAppConfigs", configsArr)

    val statsArr = JSONArray()
    for (st in data.lockDayStats) {
      statsArr.put(
        JSONObject().apply {
          put("dayKey", st.dayKey)
          put("lockedMillis", st.lockedMillis)
          put("completedSessions", st.completedSessions)
          put("blockedAttempts", st.blockedAttempts)
          put("hadLockSuccess", st.hadLockSuccess)
        }
      )
    }
    root.put("lockDayStats", statsArr)

    return root.toString(2)
  }

  fun parseFromJson(json: String): Result<VaultLockBackupData> = runCatching {
    val root = JSONObject(json)
    val version = root.optInt("backupVersion", -1)
    require(version in 1..VaultLockBackupData.CURRENT_BACKUP_VERSION) {
      "Unsupported backup version."
    }

    val exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis())
    val prefsObj = root.optJSONObject("preferences") ?: JSONObject()
    val presetsJson = prefsObj.optJSONArray("customDurationPresets")
    val parsedPresets =
      if (presetsJson == null) {
        DEFAULT_LOCK_DURATION_PRESETS
      } else {
        val rawList = ArrayList<Int>(presetsJson.length())
        for (i in 0 until presetsJson.length()) {
          rawList.add(presetsJson.optInt(i, -1))
        }
        UserPreferencesRepository.sanitizePresets(rawList)
      }
    val excludedStatsJson = prefsObj.optJSONArray("statsExcludedPackages")
    val parsedExcludedStats =
      if (excludedStatsJson == null) {
        emptySet()
      } else {
        val rawPkgs = ArrayList<String>(excludedStatsJson.length())
        for (i in 0 until excludedStatsJson.length()) {
          val pkg = excludedStatsJson.optString(i, "")
          if (pkg.isNotBlank()) rawPkgs.add(pkg)
        }
        UserPreferencesRepository.sanitizePackageSet(rawPkgs)
      }

    val prefs =
      VaultLockPreferences(
        separateAllowlists = prefsObj.optBoolean("separateAllowlists", false),
        preferDeviceAdminLock = prefsObj.optBoolean("preferDeviceAdminLock", false),
        cooldownMillis = prefsObj.optLong("cooldownMillis", 1500L).coerceIn(1000L, 5000L),
        lockAtScheduleStart = prefsObj.optBoolean("lockAtScheduleStart", true),
        allowEmergencyAndKeyboards = prefsObj.optBoolean("allowEmergencyAndKeyboards", true),
        drawerSortMode =
          DrawerSortMode.fromStorageKey(
            if (prefsObj.has("drawerSortMode")) prefsObj.optString("drawerSortMode") else null
          ),
        allowExtendedLockDuration = prefsObj.optBoolean("allowExtendedLockDuration", false),
        appTheme =
          AppThemeOption.fromStorageKey(
            if (prefsObj.has("appTheme")) prefsObj.optString("appTheme") else null
          ),
        followSystemTheme = prefsObj.optBoolean("followSystemTheme", true),
        customThemePalette =
          CustomThemePalette.fromStorageString(
            if (prefsObj.has("customThemePalette")) prefsObj.optString("customThemePalette")
            else null
          ),
        guardAndroidSettings = prefsObj.optBoolean("guardAndroidSettings", false),
        preLockDelaySeconds = prefsObj.optInt("preLockDelaySeconds", 10).coerceIn(0, 60),
        customDurationPresets = parsedPresets,
        warnZeroAllowedApps = prefsObj.optBoolean("warnZeroAllowedApps", true),
        lockNowFilterMode =
          AppFilterMode.fromStorageKey(
            if (prefsObj.has("lockNowFilterMode")) prefsObj.optString("lockNowFilterMode") else null
          ),
        disableFaceUnlockWhileLocked =
          prefsObj.optBoolean("disableFaceUnlockWhileLocked", true),
        baselineDailyUsageMillis = prefsObj.optLong("baselineDailyUsageMillis", -1L),
        baselineRecordedAtMillis = prefsObj.optLong("baselineRecordedAtMillis", 0L),
        delayScheduleLockUntilAppCloses =
          prefsObj.optBoolean("delayScheduleLockUntilAppCloses", false),
        requirePasswordToDisableActiveSchedule =
          prefsObj.optBoolean("requirePasswordToDisableActiveSchedule", true),
        defaultAppListId =
          if (prefsObj.isNull("defaultAppListId") || !prefsObj.has("defaultAppListId")) null
          else prefsObj.optLong("defaultAppListId").takeIf { it > 0L },
        lockNowAppListId =
          if (prefsObj.isNull("lockNowAppListId") || !prefsObj.has("lockNowAppListId")) null
          else prefsObj.optLong("lockNowAppListId").takeIf { it > 0L },
        blocklistBlockAction =
          BlocklistBlockAction.fromStorageKey(
            if (prefsObj.has("blocklistBlockAction")) prefsObj.optString("blocklistBlockAction")
            else null
          ),
        drawerAccessMode =
          DrawerAccessMode.fromStorageKey(
            if (prefsObj.has("drawerAccessMode")) prefsObj.optString("drawerAccessMode")
            else null
          ),
        floatingDrawerButtonEnabled =
          if (prefsObj.has("floatingDrawerButtonEnabled")) {
            prefsObj.optBoolean("floatingDrawerButtonEnabled", false)
          } else {
            DrawerAccessMode.fromStorageKey(
              if (prefsObj.has("drawerAccessMode")) prefsObj.optString("drawerAccessMode")
              else null
            ).showsFloatingButton
          },
        allowUnprotectedBlockedPopupDeactivate =
          prefsObj.optBoolean("allowUnprotectedBlockedPopupDeactivate", false),
        timeFormatPreference =
          TimeFormatPreference.fromStorageKey(
            if (prefsObj.has("timeFormatPreference")) prefsObj.optString("timeFormatPreference")
            else null
          ),
        usageBaselineWindowDays = prefsObj.optInt("usageBaselineWindowDays", 14).coerceIn(1, 30),
        usageTrackingResetAtMillis =
          prefsObj.optLong("usageTrackingResetAtMillis", 0L).coerceAtLeast(0L),
        statsExcludedPackages = parsedExcludedStats,
        statsUsageRangeDays =
          UserPreferencesRepository.sanitizeStatsUsageRangeDays(
            prefsObj.optInt("statsUsageRangeDays", 7)
          ),
        statsChartDays =
          UserPreferencesRepository.sanitizeStatsChartDays(
            prefsObj.optInt("statsChartDays", 7)
          ),
        themedAppIconEnabled = prefsObj.optBoolean("themedAppIconEnabled", false),
        customAppIconKey =
          if (prefsObj.isNull("customAppIconKey") || !prefsObj.has("customAppIconKey")) null
          else UserPreferencesRepository.sanitizeCustomAppIconKey(prefsObj.optString("customAppIconKey")),
        allowlistEnforcementAction =
          AllowlistEnforcementAction.fromStorageKey(
            if (prefsObj.has("allowlistEnforcementAction")) prefsObj.optString("allowlistEnforcementAction")
            else null
          ),
        extendActiveLockEnabled = prefsObj.optBoolean("extendActiveLockEnabled", true),
        extendActiveLockRequireUnlocked =
          prefsObj.optBoolean("extendActiveLockRequireUnlocked", true),
        strictNoCancelFeatureEnabled =
          prefsObj.optBoolean("strictNoCancelFeatureEnabled", true),
        dailyLaunchLimitsFeatureEnabled =
          prefsObj.optBoolean("dailyLaunchLimitsFeatureEnabled", false),
        autoBlockNewInstallsEnabled = prefsObj.optBoolean("autoBlockNewInstallsEnabled", false),
        autoBlockNewInstallsMode =
          AutoBlockNewInstallsMode.fromStorageKey(
            if (prefsObj.has("autoBlockNewInstallsMode")) prefsObj.optString("autoBlockNewInstallsMode")
            else null
          ),
        appOpenBiometricLockEnabled = prefsObj.optBoolean("appOpenBiometricLockEnabled", false),
        appOpenBiometricTimeoutSeconds =
          prefsObj.optInt("appOpenBiometricTimeoutSeconds", 30).coerceIn(0, 3600),
        hapticFeedbackMode =
          HapticFeedbackMode.fromStorageKey(
            if (prefsObj.has("hapticFeedbackMode")) prefsObj.optString("hapticFeedbackMode")
            else null
          ),
        focusChimesEnabled = prefsObj.optBoolean("focusChimesEnabled", false),
        lockEventLogLimit =
          UserPreferencesRepository.sanitizeLockEventLogLimit(
            prefsObj.optInt("lockEventLogLimit", 10)
          ),
        drawerShowClockBattery = prefsObj.optBoolean("drawerShowClockBattery", true),
        drawerShowCountdown = prefsObj.optBoolean("drawerShowCountdown", true),
        drawerShowTorchToggle = prefsObj.optBoolean("drawerShowTorchToggle", true),
        drawerPinnedDialNumbers = prefsObj.optString("drawerPinnedDialNumbers", ""),
        blockedPopupTitle = prefsObj.optString("blockedPopupTitle", ""),
        blockedPopupMessage = prefsObj.optString("blockedPopupMessage", ""),
        blockedPopupShowAttempts = prefsObj.optBoolean("blockedPopupShowAttempts", true),
        cardDensityCompact = prefsObj.optBoolean("cardDensityCompact", false),
        notificationMuteMode =
          NotificationMuteMode.fromStorageKey(
            if (prefsObj.has("notificationMuteMode")) prefsObj.optString("notificationMuteMode")
            else null
          ),
        dailyBudgetResetHour = prefsObj.optInt("dailyBudgetResetHour", 4).coerceIn(0, 23),
        externalAutomationEnabled = prefsObj.optBoolean("externalAutomationEnabled", false),
        settingsPageBlockerEnabled = prefsObj.optBoolean("settingsPageBlockerEnabled", false),
        settingsPageBlockerScope =
          SettingsPageBlockerScope.fromStorageKey(
            if (prefsObj.has("settingsPageBlockerScope")) {
              prefsObj.optString("settingsPageBlockerScope")
            } else null
          ),
        settingsPageBlockerReturnToSettings =
          prefsObj.optBoolean("settingsPageBlockerReturnToSettings", true),
      )

    val appListsArr = root.optJSONArray("appLists") ?: JSONArray()
    val appLists =
      (0 until appListsArr.length()).map { i ->
        val obj = appListsArr.getJSONObject(i)
        val isBlock = obj.optBoolean("isBlocklistMode", false)
        val parsedListMode =
          if (obj.has("listMode")) {
            AppListMode.fromStorageKey(obj.optString("listMode")).storageKey
          } else {
            if (isBlock) AppListMode.BLOCKLIST.storageKey else AppListMode.ALLOWLIST.storageKey
          }
        val parsedBudgetAction =
          if (obj.has("budgetAction")) {
            BudgetExceededAction.fromStorageKey(obj.optString("budgetAction")).storageKey
          } else {
            BudgetExceededAction.BLOCKLIST.storageKey
          }
        AppListEntity(
          id = obj.optLong("id", 0L),
          name =
            obj.optString("name", "")
              .trim()
              .ifBlank { if (isBlock) "Blocklist" else "Allowlist" },
          isBlocklistMode = isBlock,
          createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
          drawerSortMode =
            DrawerSortMode.fromStorageKey(
              if (obj.has("drawerSortMode")) obj.optString("drawerSortMode") else null
            ).storageKey,
          sortOrder = obj.optInt("sortOrder", i),
          listMode = parsedListMode,
          dailyBudgetMinutes = obj.optInt("dailyBudgetMinutes", 0).coerceAtLeast(0),
          budgetAction = parsedBudgetAction,
          dailyLaunchLimit = obj.optInt("dailyLaunchLimit", 0).coerceAtLeast(0),
          maxMinutesPerLaunch = obj.optInt("maxMinutesPerLaunch", 0).coerceAtLeast(0),
          pauseBeforeOpenSeconds = obj.optInt("pauseBeforeOpenSeconds", 10).coerceIn(3, 60),
          pauseDurationChoices =
            obj.optString("pauseDurationChoices", "5,15,30").trim().ifBlank { "5,15,30" },
          pauseCustomMessage = obj.optString("pauseCustomMessage", "").trim(),
          colorTagKey =
            if (obj.isNull("colorTagKey") || !obj.has("colorTagKey")) null
            else obj.optString("colorTagKey").takeIf { it.isNotBlank() },
          iconTagKey =
            if (obj.isNull("iconTagKey") || !obj.has("iconTagKey")) null
            else obj.optString("iconTagKey").takeIf { it.isNotBlank() },
        )
      }

    val schedulesArr = root.optJSONArray("schedules") ?: JSONArray()
    val schedules =
      (0 until schedulesArr.length()).map { i ->
        val obj = schedulesArr.getJSONObject(i)
        val appListId =
          if (obj.isNull("appListId") || !obj.has("appListId")) null
          else obj.optLong("appListId").takeIf { it > 0L }
        ScheduleEntity(
          id = obj.optLong("id", 0L),
          label = obj.optString("label", "Schedule"),
          daysMask = obj.optInt("daysMask", Weekday.ALL_DAYS_MASK),
          startMinutes = obj.optInt("startMinutes", 22 * 60).coerceIn(0, 1439),
          endMinutes = obj.optInt("endMinutes", 7 * 60).coerceIn(0, 1439),
          enabled = obj.optBoolean("enabled", true),
          lockAtStart = obj.optBoolean("lockAtStart", true),
          reminderMinutesBefore = obj.optInt("reminderMinutesBefore", 0).coerceIn(0, 120),
          useCustomAllowlist = obj.optBoolean("useCustomAllowlist", false),
          isBlocklistMode = obj.optBoolean("isBlocklistMode", false),
          enabledSinceMillis = obj.optLong("enabledSinceMillis", 0L).coerceAtLeast(0L),
          appListId = appListId,
          extraDays = obj.optInt("extraDays", 0).coerceIn(0, MAX_SCHEDULE_EXTRA_DAYS),
          // Accountability Lock passwords, settings, and per-schedule tags are intentionally never exported or imported.
          requireAccountabilityPassword = false,
          sortOrder = obj.optInt("sortOrder", i),
          startDateEpochDay =
            if (obj.isNull("startDateEpochDay") || !obj.has("startDateEpochDay")) null
            else obj.optLong("startDateEpochDay"),
          endDateEpochDay =
            if (obj.isNull("endDateEpochDay") || !obj.has("endDateEpochDay")) null
            else obj.optLong("endDateEpochDay"),
          allowlistActionOverride =
            if (obj.isNull("allowlistActionOverride") || !obj.has("allowlistActionOverride")) null
            else obj.optString("allowlistActionOverride").takeIf { it.isNotBlank() },
          colorTagKey =
            if (obj.isNull("colorTagKey") || !obj.has("colorTagKey")) null
            else obj.optString("colorTagKey").takeIf { it.isNotBlank() },
          iconTagKey =
            if (obj.isNull("iconTagKey") || !obj.has("iconTagKey")) null
            else obj.optString("iconTagKey").takeIf { it.isNotBlank() },
        )
      }

    val allowedArr = root.optJSONArray("allowedApps") ?: JSONArray()
    val allowedApps =
      (0 until allowedArr.length()).mapNotNull { i ->
        val obj = allowedArr.getJSONObject(i)
        val pkg = obj.optString("packageName", "").trim()
        if (pkg.isBlank()) return@mapNotNull null
        val scope = obj.optString("scope", AllowlistScope.LOCK_NOW.storageKey).trim()
        AllowedAppEntity(
          packageName = pkg,
          scope = scope.ifBlank { AllowlistScope.LOCK_NOW.storageKey },
          addedAtMillis = obj.optLong("addedAtMillis", System.currentTimeMillis()),
        )
      }

    val foldersArr = root.optJSONArray("drawerFolders") ?: JSONArray()
    val folders =
      (0 until foldersArr.length()).map { i ->
        val obj = foldersArr.getJSONObject(i)
        DrawerFolderEntity(
          id = obj.optLong("id", 0L),
          appListId = obj.optLong("appListId", 0L).coerceAtLeast(0L),
          name = obj.optString("name", "Folder").trim().ifBlank { "Folder" },
          sortOrder = obj.optInt("sortOrder", i),
          isHidden = obj.optBoolean("isHidden", false),
        )
      }

    val configsArr = root.optJSONArray("drawerAppConfigs") ?: JSONArray()
    val configs =
      (0 until configsArr.length()).mapNotNull { i ->
        val obj = configsArr.getJSONObject(i)
        val pkg = obj.optString("packageName", "").trim()
        if (pkg.isBlank()) return@mapNotNull null
        val folderId =
          if (obj.isNull("folderId") || !obj.has("folderId")) null
          else obj.optLong("folderId")
        DrawerAppConfigEntity(
          appListId = obj.optLong("appListId", 0L).coerceAtLeast(0L),
          packageName = pkg,
          sortOrder = obj.optInt("sortOrder", Int.MAX_VALUE),
          folderId = folderId,
          isHidden = obj.optBoolean("isHidden", false),
          launchCount = obj.optInt("launchCount", 0).coerceAtLeast(0),
          lastLaunchedAtMillis = obj.optLong("lastLaunchedAtMillis", 0L).coerceAtLeast(0L),
        )
      }

    val statsArr = root.optJSONArray("lockDayStats") ?: JSONArray()
    val dayStats =
      (0 until statsArr.length()).mapNotNull { i ->
        val obj = statsArr.getJSONObject(i)
        val dayKey = obj.optString("dayKey", "").trim()
        if (dayKey.isBlank()) return@mapNotNull null
        LockDayStatEntity(
          dayKey = dayKey,
          lockedMillis = obj.optLong("lockedMillis", 0L).coerceAtLeast(0L),
          completedSessions = obj.optInt("completedSessions", 0).coerceAtLeast(0),
          blockedAttempts = obj.optInt("blockedAttempts", 0).coerceAtLeast(0),
          hadLockSuccess = obj.optBoolean("hadLockSuccess", false),
        )
      }

    VaultLockBackupData(
      backupVersion = version,
      exportedAtMillis = exportedAtMillis,
      preferences = prefs,
      schedules = schedules,
      allowedApps = allowedApps,
      drawerFolders = folders,
      drawerAppConfigs = configs,
      lockDayStats = dayStats,
      appLists = appLists,
    )
  }
}

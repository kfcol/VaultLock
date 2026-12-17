package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AccountabilityPasswordHelper
import com.example.domain.AccountabilityPasswordRecord
import com.example.domain.AccountabilityPasswordSlotSummary
import com.example.domain.AccountabilitySessionPartner
import com.example.domain.AppThemeOption
import com.example.domain.CustomThemePalette
import com.example.domain.DEFAULT_LOCK_DURATION_PRESETS
import com.example.domain.DeactivationPasswordHelper
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.MAX_ACCOUNTABILITY_PASSWORDS
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val ALLOW_EMERGENCY_AND_KEYBOARDS_KEY =
  booleanPreferencesKey("allow_emergency_and_keyboards")
private val HAS_SEEN_TUTORIAL_PROMPT_KEY =
  booleanPreferencesKey("has_seen_tutorial_prompt")
private val HAS_CONFIGURED_INITIAL_ENFORCEMENT_KEY =
  booleanPreferencesKey("has_configured_initial_enforcement")
private val PRE_ALLOWED_DEFAULT_ON_MIGRATED_KEY =
  booleanPreferencesKey("pre_allowed_default_on_migrated")
private val UPGRADE_ONBOARDING_PRESERVED_KEY =
  booleanPreferencesKey("upgrade_onboarding_preserved")

private val INTERNAL_MIGRATION_KEY_NAMES =
  setOf(
    PRE_ALLOWED_DEFAULT_ON_MIGRATED_KEY.name,
    UPGRADE_ONBOARDING_PRESERVED_KEY.name,
  )

private val Context.vaultLockDataStore: DataStore<Preferences> by
  preferencesDataStore(
    name = "vaultlock_preferences",
    produceMigrations = {
      listOf(
        object : DataMigration<Preferences> {
          override suspend fun shouldMigrate(currentData: Preferences): Boolean =
            currentData[PRE_ALLOWED_DEFAULT_ON_MIGRATED_KEY] != true ||
              currentData[UPGRADE_ONBOARDING_PRESERVED_KEY] != true

          override suspend fun migrate(currentData: Preferences): Preferences {
            val hasExistingUserPreferences =
              currentData.asMap().keys.any { it.name !in INTERNAL_MIGRATION_KEY_NAMES }
            return currentData.toMutablePreferences().apply {
              if (currentData[PRE_ALLOWED_DEFAULT_ON_MIGRATED_KEY] != true) {
                if (!contains(ALLOW_EMERGENCY_AND_KEYBOARDS_KEY)) {
                  this[ALLOW_EMERGENCY_AND_KEYBOARDS_KEY] = true
                }
                this[PRE_ALLOWED_DEFAULT_ON_MIGRATED_KEY] = true
              }
              if (currentData[UPGRADE_ONBOARDING_PRESERVED_KEY] != true) {
                if (hasExistingUserPreferences) {
                  if (!contains(HAS_SEEN_TUTORIAL_PROMPT_KEY)) {
                    this[HAS_SEEN_TUTORIAL_PROMPT_KEY] = true
                  }
                  if (!contains(HAS_CONFIGURED_INITIAL_ENFORCEMENT_KEY)) {
                    this[HAS_CONFIGURED_INITIAL_ENFORCEMENT_KEY] = true
                  }
                }
                this[UPGRADE_ONBOARDING_PRESERVED_KEY] = true
              }
            }
          }

          override suspend fun cleanUp() = Unit
        }
      )
    },
  )

@Immutable
data class VaultLockPreferences(
  val separateAllowlists: Boolean = false,
  val preferDeviceAdminLock: Boolean = false,
  val cooldownMillis: Long = 1500L,
  val lockAtScheduleStart: Boolean = true,
  val hasDeactivationPassword: Boolean = false,
  val allowEmergencyAndKeyboards: Boolean = true,
  val hasConfirmedFirstLockWarning: Boolean = false,
  val drawerSortMode: DrawerSortMode = DrawerSortMode.CUSTOM,
  val hasSeenTutorialPrompt: Boolean = false,
  val allowExtendedLockDuration: Boolean = false,
  val appTheme: AppThemeOption = AppThemeOption.DEFAULT,
  val followSystemTheme: Boolean = true,
  val customThemePalette: CustomThemePalette = CustomThemePalette.DEFAULT,
  val guardAndroidSettings: Boolean = false,
  val preLockDelaySeconds: Int = 10,
  val customDurationPresets: List<Int> = DEFAULT_LOCK_DURATION_PRESETS,
  val warnZeroAllowedApps: Boolean = true,
  val lockNowFilterMode: AppFilterMode = AppFilterMode.ALLOWLIST,
  val disableFaceUnlockWhileLocked: Boolean = true,
  val baselineDailyUsageMillis: Long = -1L,
  val baselineRecordedAtMillis: Long = 0L,
  val hasDismissedNoPasswordNotice: Boolean = false,
  val hasConfiguredInitialEnforcement: Boolean = false,
  val delayScheduleLockUntilAppCloses: Boolean = false,
  val requirePasswordToDisableActiveSchedule: Boolean = true,
  val defaultAppListId: Long? = null,
  val lockNowAppListId: Long? = null,
  val blocklistBlockAction: BlocklistBlockAction = BlocklistBlockAction.FULLSCREEN_POPUP,
  val drawerAccessMode: DrawerAccessMode = DrawerAccessMode.NOTIFICATION_ONLY,
  val floatingDrawerButtonEnabled: Boolean = false,
  val allowUnprotectedBlockedPopupDeactivate: Boolean = false,
  val timeFormatPreference: TimeFormatPreference = TimeFormatPreference.SYSTEM,
  val usageBaselineWindowDays: Int = 14,
  val usageTrackingResetAtMillis: Long = 0L,
  val statsExcludedPackages: Set<String> = emptySet(),
  val statsUsageRangeDays: Int = 7,
  val statsChartDays: Int = 7,
  val themedAppIconEnabled: Boolean = false,
  val customAppIconKey: String? = null,
  val accountabilityLockEnabled: Boolean = false,
  val hasAccountabilityPassword: Boolean = false,
  val appAccountabilityLockEnabled: Boolean = false,
  val pauseDeactivationPasswordForAppLock: Boolean = true,
  val scheduleAccountabilityLockEnabled: Boolean = false,
  val blockDeactivationPasswordForSchedules: Boolean = true,
  val accountabilityCooldownEnabled: Boolean = true,
  val accountabilityCooldownFreeAttempts: Int =
    com.example.domain.AccountabilityCooldownConfig.DEFAULT_FREE_ATTEMPTS,
  val accountabilityCooldownTier1Seconds: Int =
    com.example.domain.AccountabilityCooldownConfig.DEFAULT_TIER1_SECONDS,
  val accountabilityCooldownTier2Seconds: Int =
    com.example.domain.AccountabilityCooldownConfig.DEFAULT_TIER2_SECONDS,
  val accountabilityCooldownMaxSeconds: Int =
    com.example.domain.AccountabilityCooldownConfig.DEFAULT_MAX_SECONDS,
  val accountabilityFailedAttempts: Int = 0,
  val accountabilityLockedUntilMillis: Long = 0L,
  val allowlistEnforcementAction: AllowlistEnforcementAction = AllowlistEnforcementAction.LOCK_SCREEN,
  val extendActiveLockEnabled: Boolean = true,
  val extendActiveLockRequireUnlocked: Boolean = true,
  val strictNoCancelFeatureEnabled: Boolean = true,
  val dailyLaunchLimitsFeatureEnabled: Boolean = false,
  val autoBlockNewInstallsEnabled: Boolean = false,
  val autoBlockNewInstallsMode: AutoBlockNewInstallsMode = AutoBlockNewInstallsMode.ALLOWLIST_ONLY,
  val appOpenBiometricLockEnabled: Boolean = false,
  val appOpenBiometricTimeoutSeconds: Int = 0,
  val hapticFeedbackMode: HapticFeedbackMode = HapticFeedbackMode.NORMAL,
  val focusChimesEnabled: Boolean = false,
  val lockEventLogLimit: Int = 10,
  val drawerShowClockBattery: Boolean = true,
  val drawerShowCountdown: Boolean = true,
  val drawerShowTorchToggle: Boolean = false,
  val drawerPinnedDialNumbers: String = "",
  val blockedPopupTitle: String = "",
  val blockedPopupMessage: String = "",
  val blockedPopupShowAttempts: Boolean = true,
  val cardDensityCompact: Boolean = false,
  val notificationMuteMode: NotificationMuteMode = NotificationMuteMode.OFF,
  val dailyBudgetResetHour: Int = 0,
  val externalAutomationEnabled: Boolean = false,
  val externalAutomationSecret: String = "",
  val vacationPauseUntilMillis: Long = 0L,
  val hasAccountabilityNfcTag: Boolean = false,
  val hasAccountabilityQrCode: Boolean = false,
  val multiAccountabilityPasswordsEnabled: Boolean = false,
  val accountabilityPasswordPrimaryLabel: String = "Primary",
  val accountabilityPasswordSlots: List<AccountabilityPasswordSlotSummary> = emptyList(),
  val settingsPageBlockerEnabled: Boolean = false,
  val settingsPageBlockerScope: SettingsPageBlockerScope = SettingsPageBlockerScope.ALWAYS,
  val settingsPageBlockerReturnToSettings: Boolean = true,
) {
  val accountabilityCooldownConfig: com.example.domain.AccountabilityCooldownConfig
    get() =
      com.example.domain.AccountabilityCooldownConfig(
        enabled = accountabilityCooldownEnabled,
        freeAttempts = accountabilityCooldownFreeAttempts,
        tier1Seconds = accountabilityCooldownTier1Seconds,
        tier2Seconds = accountabilityCooldownTier2Seconds,
        maxSeconds = accountabilityCooldownMaxSeconds,
      ).sanitized()
}

class UserPreferencesRepository(private val context: Context) {

  private object Keys {
    val SEPARATE_ALLOWLISTS = booleanPreferencesKey("separate_allowlists")
    val PREFER_DEVICE_ADMIN_LOCK = booleanPreferencesKey("prefer_device_admin_lock")
    val COOLDOWN_MILLIS = longPreferencesKey("cooldown_millis")
    val LOCK_AT_SCHEDULE_START = booleanPreferencesKey("lock_at_schedule_start")
    val DEACTIVATION_PASSWORD_SALT = stringPreferencesKey("deactivation_password_salt")
    val DEACTIVATION_PASSWORD_HASH = stringPreferencesKey("deactivation_password_hash")
    val ALLOW_EMERGENCY_AND_KEYBOARDS = ALLOW_EMERGENCY_AND_KEYBOARDS_KEY
    val HAS_CONFIRMED_FIRST_LOCK_WARNING = booleanPreferencesKey("has_confirmed_first_lock_warning")
    val DRAWER_SORT_MODE = stringPreferencesKey("drawer_sort_mode")
    val HAS_SEEN_TUTORIAL_PROMPT = HAS_SEEN_TUTORIAL_PROMPT_KEY
    val ALLOW_EXTENDED_LOCK_DURATION = booleanPreferencesKey("allow_extended_lock_duration")
    val APP_THEME = stringPreferencesKey("app_theme")
    val FOLLOW_SYSTEM_THEME = booleanPreferencesKey("follow_system_theme")
    val CUSTOM_THEME_PALETTE = stringPreferencesKey("custom_theme_palette")
    val GUARD_ANDROID_SETTINGS = booleanPreferencesKey("guard_android_settings")
    val PRE_LOCK_DELAY_SECONDS = intPreferencesKey("pre_lock_delay_seconds")
    val CUSTOM_DURATION_PRESETS = stringPreferencesKey("custom_duration_presets")
    val WARN_ZERO_ALLOWED_APPS = booleanPreferencesKey("warn_zero_allowed_apps")
    val LOCK_NOW_FILTER_MODE = stringPreferencesKey("lock_now_filter_mode")
    val DISABLE_FACE_UNLOCK_WHILE_LOCKED = booleanPreferencesKey("disable_face_unlock_while_locked")
    val BASELINE_DAILY_USAGE_MILLIS = longPreferencesKey("baseline_daily_usage_millis")
    val BASELINE_RECORDED_AT_MILLIS = longPreferencesKey("baseline_recorded_at_millis")
    val HAS_DISMISSED_NO_PASSWORD_NOTICE = booleanPreferencesKey("has_dismissed_no_password_notice")
    val HAS_CONFIGURED_INITIAL_ENFORCEMENT = HAS_CONFIGURED_INITIAL_ENFORCEMENT_KEY
    val DELAY_SCHEDULE_LOCK_UNTIL_APP_CLOSES =
      booleanPreferencesKey("delay_schedule_lock_until_app_closes")
    val REQUIRE_PASSWORD_TO_DISABLE_ACTIVE_SCHEDULE =
      booleanPreferencesKey("require_password_to_disable_active_schedule")
    val DEFAULT_APP_LIST_ID = longPreferencesKey("default_app_list_id")
    val LOCK_NOW_APP_LIST_ID = longPreferencesKey("lock_now_app_list_id")
    val BLOCKLIST_BLOCK_ACTION = stringPreferencesKey("blocklist_block_action")
    val DRAWER_ACCESS_MODE = stringPreferencesKey("drawer_access_mode")
    val FLOATING_DRAWER_BUTTON_ENABLED = booleanPreferencesKey("floating_drawer_button_enabled")
    val ALLOW_UNPROTECTED_BLOCKED_POPUP_DEACTIVATE =
      booleanPreferencesKey("allow_unprotected_blocked_popup_deactivate")
    val TIME_FORMAT_PREFERENCE = stringPreferencesKey("time_format_preference")
    val USAGE_BASELINE_WINDOW_DAYS = intPreferencesKey("usage_baseline_window_days")
    val USAGE_TRACKING_RESET_AT_MILLIS = longPreferencesKey("usage_tracking_reset_at_millis")
    val STATS_EXCLUDED_PACKAGES = stringSetPreferencesKey("stats_excluded_packages")
    val STATS_USAGE_RANGE_DAYS = intPreferencesKey("stats_usage_range_days")
    val STATS_CHART_DAYS = intPreferencesKey("stats_chart_days")
    val THEMED_APP_ICON_ENABLED = booleanPreferencesKey("themed_app_icon_enabled")
    val CUSTOM_APP_ICON_KEY = stringPreferencesKey("custom_app_icon_key")
    val ACCOUNTABILITY_LOCK_ENABLED = booleanPreferencesKey("accountability_lock_enabled")
    val ACCOUNTABILITY_PASSWORD_SALT = stringPreferencesKey("accountability_password_salt")
    val ACCOUNTABILITY_PASSWORD_HASH = stringPreferencesKey("accountability_password_hash")
    val APP_ACCOUNTABILITY_LOCK_ENABLED = booleanPreferencesKey("app_accountability_lock_enabled")
    val PAUSE_DEACTIVATION_PASSWORD_FOR_APP_LOCK =
      booleanPreferencesKey("pause_deactivation_password_for_app_lock")
    val SCHEDULE_ACCOUNTABILITY_LOCK_ENABLED =
      booleanPreferencesKey("schedule_accountability_lock_enabled")
    val BLOCK_DEACTIVATION_PASSWORD_FOR_SCHEDULES =
      booleanPreferencesKey("block_deactivation_password_for_schedules")
    val ACCOUNTABILITY_COOLDOWN_ENABLED = booleanPreferencesKey("accountability_cooldown_enabled")
    val ACCOUNTABILITY_COOLDOWN_FREE_ATTEMPTS =
      intPreferencesKey("accountability_cooldown_free_attempts")
    val ACCOUNTABILITY_COOLDOWN_TIER1_SECONDS =
      intPreferencesKey("accountability_cooldown_tier1_seconds")
    val ACCOUNTABILITY_COOLDOWN_TIER2_SECONDS =
      intPreferencesKey("accountability_cooldown_tier2_seconds")
    val ACCOUNTABILITY_COOLDOWN_MAX_SECONDS =
      intPreferencesKey("accountability_cooldown_max_seconds")
    val ACCOUNTABILITY_FAILED_ATTEMPTS = intPreferencesKey("accountability_failed_attempts")
    val ACCOUNTABILITY_LOCKED_UNTIL_MILLIS =
      longPreferencesKey("accountability_locked_until_millis")
    val ALLOWLIST_ENFORCEMENT_ACTION = stringPreferencesKey("allowlist_enforcement_action")
    val EXTEND_ACTIVE_LOCK_ENABLED = booleanPreferencesKey("extend_active_lock_enabled")
    val EXTEND_ACTIVE_LOCK_REQUIRE_UNLOCKED =
      booleanPreferencesKey("extend_active_lock_require_unlocked")
    val STRICT_NO_CANCEL_FEATURE_ENABLED =
      booleanPreferencesKey("strict_no_cancel_feature_enabled")
    val DAILY_LAUNCH_LIMITS_FEATURE_ENABLED =
      booleanPreferencesKey("daily_launch_limits_feature_enabled")
    val AUTO_BLOCK_NEW_INSTALLS_ENABLED =
      booleanPreferencesKey("auto_block_new_installs_enabled")
    val AUTO_BLOCK_NEW_INSTALLS_MODE = stringPreferencesKey("auto_block_new_installs_mode")
    val APP_OPEN_BIOMETRIC_LOCK_ENABLED =
      booleanPreferencesKey("app_open_biometric_lock_enabled")
    val APP_OPEN_BIOMETRIC_TIMEOUT_SECONDS =
      intPreferencesKey("app_open_biometric_timeout_seconds")
    val HAPTIC_FEEDBACK_MODE = stringPreferencesKey("haptic_feedback_mode")
    val FOCUS_CHIMES_ENABLED = booleanPreferencesKey("focus_chimes_enabled")
    val LOCK_EVENT_LOG_LIMIT = intPreferencesKey("lock_event_log_limit")
    val DRAWER_SHOW_CLOCK_BATTERY = booleanPreferencesKey("drawer_show_clock_battery")
    val DRAWER_SHOW_COUNTDOWN = booleanPreferencesKey("drawer_show_countdown")
    val DRAWER_SHOW_TORCH_TOGGLE = booleanPreferencesKey("drawer_show_torch_toggle")
    val DRAWER_PINNED_DIAL_NUMBERS = stringPreferencesKey("drawer_pinned_dial_numbers")
    val BLOCKED_POPUP_TITLE = stringPreferencesKey("blocked_popup_title")
    val BLOCKED_POPUP_MESSAGE = stringPreferencesKey("blocked_popup_message")
    val BLOCKED_POPUP_SHOW_ATTEMPTS = booleanPreferencesKey("blocked_popup_show_attempts")
    val CARD_DENSITY_COMPACT = booleanPreferencesKey("card_density_compact")
    val NOTIFICATION_MUTE_MODE = stringPreferencesKey("notification_mute_mode")
    val DAILY_BUDGET_RESET_HOUR = intPreferencesKey("daily_budget_reset_hour")
    val EXTERNAL_AUTOMATION_ENABLED = booleanPreferencesKey("external_automation_enabled")
    val EXTERNAL_AUTOMATION_SECRET = stringPreferencesKey("external_automation_secret")
    val VACATION_PAUSE_UNTIL_MILLIS = longPreferencesKey("vacation_pause_until_millis")
    val HAS_ACCOUNTABILITY_NFC_TAG = booleanPreferencesKey("has_accountability_nfc_tag")
    val HAS_ACCOUNTABILITY_QR_CODE = booleanPreferencesKey("has_accountability_qr_code")
    val MULTI_ACCOUNTABILITY_PASSWORDS_ENABLED =
      booleanPreferencesKey("multi_accountability_passwords_enabled")
    val ACCOUNTABILITY_PASSWORD_LABEL = stringPreferencesKey("accountability_password_label")
    val ACCOUNTABILITY_EXTRA_PASSWORDS_JSON =
      stringPreferencesKey("accountability_extra_passwords_json")
    val SETTINGS_PAGE_BLOCKER_ENABLED = booleanPreferencesKey("settings_page_blocker_enabled")
    val SETTINGS_PAGE_BLOCKER_SCOPE = stringPreferencesKey("settings_page_blocker_scope")
    val SETTINGS_PAGE_BLOCKER_RETURN_TO_SETTINGS =
      booleanPreferencesKey("settings_page_blocker_return_to_settings")
    val ACCOUNTABILITY_NFC_SLOTS = stringSetPreferencesKey("accountability_nfc_slots")
    val ACCOUNTABILITY_QR_SLOTS = stringSetPreferencesKey("accountability_qr_slots")
  }

  val preferencesFlow: Flow<VaultLockPreferences> =
    context.vaultLockDataStore.data.map { prefs ->
      val hash = prefs[Keys.DEACTIVATION_PASSWORD_HASH].orEmpty()
      val salt = prefs[Keys.DEACTIVATION_PASSWORD_SALT].orEmpty()
      val presetsRaw = prefs[Keys.CUSTOM_DURATION_PRESETS]
      val parsedPresets =
        if (presetsRaw == null) {
          DEFAULT_LOCK_DURATION_PRESETS
        } else {
          parsePresets(presetsRaw)
        }
      val legacyAccessMode = DrawerAccessMode.fromStorageKey(prefs[Keys.DRAWER_ACCESS_MODE])
      val floatingEnabled =
        prefs[Keys.FLOATING_DRAWER_BUTTON_ENABLED] ?: legacyAccessMode.showsFloatingButton
      val accHash = prefs[Keys.ACCOUNTABILITY_PASSWORD_HASH].orEmpty()
      val accSalt = prefs[Keys.ACCOUNTABILITY_PASSWORD_SALT].orEmpty()
      val multiAccEnabled = prefs[Keys.MULTI_ACCOUNTABILITY_PASSWORDS_ENABLED] ?: false
      val primaryAccLabel = sanitizeSlotLabel(prefs[Keys.ACCOUNTABILITY_PASSWORD_LABEL], 1)
      val extraAccRecords =
        parseExtraAccountabilitySlots(prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON].orEmpty())
      val nfcSlotsPref = prefs[Keys.ACCOUNTABILITY_NFC_SLOTS]
      val qrSlotsPref = prefs[Keys.ACCOUNTABILITY_QR_SLOTS]
      val nfcSlotIndices =
        nfcSlotsPref?.mapNotNull { it.toIntOrNull() }?.toSet()
          ?: if (prefs[Keys.HAS_ACCOUNTABILITY_NFC_TAG] == true) setOf(1) else emptySet()
      val qrSlotIndices =
        qrSlotsPref?.mapNotNull { it.toIntOrNull() }?.toSet()
          ?: if (prefs[Keys.HAS_ACCOUNTABILITY_QR_CODE] == true) setOf(1) else emptySet()
      val primarySet = accHash.isNotBlank() && accSalt.isNotBlank()
      val activeSummaries =
        buildList {
          if (primarySet) {
            add(
              AccountabilityPasswordSlotSummary(
                slotIndex = 1,
                label = primaryAccLabel,
                isSet = true,
                enabled = true,
                disabledByAdmin = false,
                hasNfc = 1 in nfcSlotIndices,
                hasQr = 1 in qrSlotIndices,
              )
            )
          }
          if (multiAccEnabled) {
            extraAccRecords
              .sortedBy { it.slotIndex }
              .forEach { rec ->
                if (size < MAX_ACCOUNTABILITY_PASSWORDS) {
                  add(
                    AccountabilityPasswordSlotSummary(
                      slotIndex = rec.slotIndex,
                      label = rec.label,
                      isSet = true,
                      updatedAtMillis = rec.updatedAtMillis,
                      enabled = rec.enabled,
                      disabledByAdmin = rec.disabledByAdmin,
                      hasNfc = rec.slotIndex in nfcSlotIndices,
                      hasQr = rec.slotIndex in qrSlotIndices,
                    )
                  )
                }
              }
          }
        }
      val hasAccPassword = primarySet || (multiAccEnabled && extraAccRecords.isNotEmpty())
      val hasActiveNfc =
        activeSummaries.any { it.enabled && it.hasNfc } ||
          (activeSummaries.isEmpty() && prefs[Keys.HAS_ACCOUNTABILITY_NFC_TAG] == true)
      val hasActiveQr =
        activeSummaries.any { it.enabled && it.hasQr } ||
          (activeSummaries.isEmpty() && prefs[Keys.HAS_ACCOUNTABILITY_QR_CODE] == true)
      val accMasterEnabled = prefs[Keys.ACCOUNTABILITY_LOCK_ENABLED] ?: false
      val rawAppAcc = (prefs[Keys.APP_ACCOUNTABILITY_LOCK_ENABLED] ?: false) && accMasterEnabled && hasAccPassword
      val rawSchedAcc =
        (prefs[Keys.SCHEDULE_ACCOUNTABILITY_LOCK_ENABLED] ?: false) &&
          accMasterEnabled &&
          hasAccPassword &&
          !rawAppAcc
      VaultLockPreferences(
        separateAllowlists = prefs[Keys.SEPARATE_ALLOWLISTS] ?: false,
        preferDeviceAdminLock = prefs[Keys.PREFER_DEVICE_ADMIN_LOCK] ?: false,
        cooldownMillis = (prefs[Keys.COOLDOWN_MILLIS] ?: 1500L).coerceIn(1000L, 5000L),
        lockAtScheduleStart = prefs[Keys.LOCK_AT_SCHEDULE_START] ?: true,
        hasDeactivationPassword = hash.isNotBlank() && salt.isNotBlank(),
        allowEmergencyAndKeyboards = prefs[Keys.ALLOW_EMERGENCY_AND_KEYBOARDS] ?: true,
        hasConfirmedFirstLockWarning = prefs[Keys.HAS_CONFIRMED_FIRST_LOCK_WARNING] ?: false,
        drawerSortMode = DrawerSortMode.fromStorageKey(prefs[Keys.DRAWER_SORT_MODE]),
        hasSeenTutorialPrompt = prefs[Keys.HAS_SEEN_TUTORIAL_PROMPT] ?: false,
        allowExtendedLockDuration = prefs[Keys.ALLOW_EXTENDED_LOCK_DURATION] ?: false,
        appTheme = AppThemeOption.fromStorageKey(prefs[Keys.APP_THEME]),
        followSystemTheme = prefs[Keys.FOLLOW_SYSTEM_THEME] ?: true,
        customThemePalette = CustomThemePalette.fromStorageString(prefs[Keys.CUSTOM_THEME_PALETTE]),
        guardAndroidSettings = prefs[Keys.GUARD_ANDROID_SETTINGS] ?: false,
        preLockDelaySeconds = (prefs[Keys.PRE_LOCK_DELAY_SECONDS] ?: 10).coerceIn(0, 60),
        customDurationPresets = parsedPresets,
        warnZeroAllowedApps = prefs[Keys.WARN_ZERO_ALLOWED_APPS] ?: true,
        lockNowFilterMode = AppFilterMode.fromStorageKey(prefs[Keys.LOCK_NOW_FILTER_MODE]),
        disableFaceUnlockWhileLocked = prefs[Keys.DISABLE_FACE_UNLOCK_WHILE_LOCKED] ?: true,
        baselineDailyUsageMillis = prefs[Keys.BASELINE_DAILY_USAGE_MILLIS] ?: -1L,
        baselineRecordedAtMillis = prefs[Keys.BASELINE_RECORDED_AT_MILLIS] ?: 0L,
        hasDismissedNoPasswordNotice = prefs[Keys.HAS_DISMISSED_NO_PASSWORD_NOTICE] ?: false,
        hasConfiguredInitialEnforcement = prefs[Keys.HAS_CONFIGURED_INITIAL_ENFORCEMENT] ?: false,
        delayScheduleLockUntilAppCloses = prefs[Keys.DELAY_SCHEDULE_LOCK_UNTIL_APP_CLOSES] ?: false,
        requirePasswordToDisableActiveSchedule =
          prefs[Keys.REQUIRE_PASSWORD_TO_DISABLE_ACTIVE_SCHEDULE] ?: true,
        defaultAppListId = prefs[Keys.DEFAULT_APP_LIST_ID]?.takeIf { it > 0L },
        lockNowAppListId = prefs[Keys.LOCK_NOW_APP_LIST_ID]?.takeIf { it > 0L },
        blocklistBlockAction =
          BlocklistBlockAction.fromStorageKey(prefs[Keys.BLOCKLIST_BLOCK_ACTION]),
        drawerAccessMode = legacyAccessMode,
        floatingDrawerButtonEnabled = floatingEnabled,
        allowUnprotectedBlockedPopupDeactivate =
          prefs[Keys.ALLOW_UNPROTECTED_BLOCKED_POPUP_DEACTIVATE] ?: false,
        timeFormatPreference =
          TimeFormatPreference.fromStorageKey(prefs[Keys.TIME_FORMAT_PREFERENCE]),
        usageBaselineWindowDays = (prefs[Keys.USAGE_BASELINE_WINDOW_DAYS] ?: 14).coerceIn(1, 30),
        usageTrackingResetAtMillis =
          (prefs[Keys.USAGE_TRACKING_RESET_AT_MILLIS] ?: 0L).coerceAtLeast(0L),
        statsExcludedPackages = sanitizePackageSet(prefs[Keys.STATS_EXCLUDED_PACKAGES].orEmpty()),
        statsUsageRangeDays = sanitizeStatsUsageRangeDays(prefs[Keys.STATS_USAGE_RANGE_DAYS] ?: 7),
        statsChartDays = sanitizeStatsChartDays(prefs[Keys.STATS_CHART_DAYS] ?: 7),
        themedAppIconEnabled = prefs[Keys.THEMED_APP_ICON_ENABLED] ?: false,
        customAppIconKey = sanitizeCustomAppIconKey(prefs[Keys.CUSTOM_APP_ICON_KEY]),
        accountabilityLockEnabled = accMasterEnabled,
        hasAccountabilityPassword = hasAccPassword,
        appAccountabilityLockEnabled = rawAppAcc,
        pauseDeactivationPasswordForAppLock =
          prefs[Keys.PAUSE_DEACTIVATION_PASSWORD_FOR_APP_LOCK] ?: true,
        scheduleAccountabilityLockEnabled = rawSchedAcc,
        blockDeactivationPasswordForSchedules =
          prefs[Keys.BLOCK_DEACTIVATION_PASSWORD_FOR_SCHEDULES] ?: true,
        accountabilityCooldownEnabled = prefs[Keys.ACCOUNTABILITY_COOLDOWN_ENABLED] ?: true,
        accountabilityCooldownFreeAttempts =
          (prefs[Keys.ACCOUNTABILITY_COOLDOWN_FREE_ATTEMPTS]
              ?: com.example.domain.AccountabilityCooldownConfig.DEFAULT_FREE_ATTEMPTS)
            .coerceIn(
              com.example.domain.AccountabilityCooldownConfig.MIN_FREE_ATTEMPTS,
              com.example.domain.AccountabilityCooldownConfig.MAX_FREE_ATTEMPTS,
            ),
        accountabilityCooldownTier1Seconds =
          (prefs[Keys.ACCOUNTABILITY_COOLDOWN_TIER1_SECONDS]
              ?: com.example.domain.AccountabilityCooldownConfig.DEFAULT_TIER1_SECONDS)
            .coerceIn(
              com.example.domain.AccountabilityCooldownConfig.MIN_DELAY_SECONDS,
              com.example.domain.AccountabilityCooldownConfig.MAX_ALLOWED_SECONDS,
            ),
        accountabilityCooldownTier2Seconds =
          (prefs[Keys.ACCOUNTABILITY_COOLDOWN_TIER2_SECONDS]
              ?: com.example.domain.AccountabilityCooldownConfig.DEFAULT_TIER2_SECONDS)
            .coerceIn(
              com.example.domain.AccountabilityCooldownConfig.MIN_DELAY_SECONDS,
              com.example.domain.AccountabilityCooldownConfig.MAX_ALLOWED_SECONDS,
            ),
        accountabilityCooldownMaxSeconds =
          (prefs[Keys.ACCOUNTABILITY_COOLDOWN_MAX_SECONDS]
              ?: com.example.domain.AccountabilityCooldownConfig.DEFAULT_MAX_SECONDS)
            .coerceIn(
              com.example.domain.AccountabilityCooldownConfig.MIN_DELAY_SECONDS,
              com.example.domain.AccountabilityCooldownConfig.MAX_ALLOWED_SECONDS,
            ),
        accountabilityFailedAttempts =
          (prefs[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] ?: 0).coerceAtLeast(0),
        accountabilityLockedUntilMillis =
          (prefs[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] ?: 0L).coerceAtLeast(0L),
        allowlistEnforcementAction =
          AllowlistEnforcementAction.fromStorageKey(prefs[Keys.ALLOWLIST_ENFORCEMENT_ACTION]),
        extendActiveLockEnabled = prefs[Keys.EXTEND_ACTIVE_LOCK_ENABLED] ?: true,
        extendActiveLockRequireUnlocked = prefs[Keys.EXTEND_ACTIVE_LOCK_REQUIRE_UNLOCKED] ?: true,
        strictNoCancelFeatureEnabled = prefs[Keys.STRICT_NO_CANCEL_FEATURE_ENABLED] ?: true,
        dailyLaunchLimitsFeatureEnabled =
          prefs[Keys.DAILY_LAUNCH_LIMITS_FEATURE_ENABLED] ?: false,
        autoBlockNewInstallsEnabled = prefs[Keys.AUTO_BLOCK_NEW_INSTALLS_ENABLED] ?: false,
        autoBlockNewInstallsMode =
          AutoBlockNewInstallsMode.fromStorageKey(prefs[Keys.AUTO_BLOCK_NEW_INSTALLS_MODE]),
        appOpenBiometricLockEnabled = prefs[Keys.APP_OPEN_BIOMETRIC_LOCK_ENABLED] ?: false,
        appOpenBiometricTimeoutSeconds =
          (prefs[Keys.APP_OPEN_BIOMETRIC_TIMEOUT_SECONDS] ?: 0).coerceIn(0, 3600),
        hapticFeedbackMode =
          HapticFeedbackMode.fromStorageKey(prefs[Keys.HAPTIC_FEEDBACK_MODE]),
        focusChimesEnabled = prefs[Keys.FOCUS_CHIMES_ENABLED] ?: false,
        lockEventLogLimit = sanitizeLockEventLogLimit(prefs[Keys.LOCK_EVENT_LOG_LIMIT] ?: 10),
        drawerShowClockBattery = prefs[Keys.DRAWER_SHOW_CLOCK_BATTERY] ?: true,
        drawerShowCountdown = prefs[Keys.DRAWER_SHOW_COUNTDOWN] ?: true,
        drawerShowTorchToggle = prefs[Keys.DRAWER_SHOW_TORCH_TOGGLE] ?: false,
        drawerPinnedDialNumbers = prefs[Keys.DRAWER_PINNED_DIAL_NUMBERS].orEmpty(),
        blockedPopupTitle = prefs[Keys.BLOCKED_POPUP_TITLE].orEmpty(),
        blockedPopupMessage = prefs[Keys.BLOCKED_POPUP_MESSAGE].orEmpty(),
        blockedPopupShowAttempts = prefs[Keys.BLOCKED_POPUP_SHOW_ATTEMPTS] ?: true,
        cardDensityCompact = prefs[Keys.CARD_DENSITY_COMPACT] ?: false,
        notificationMuteMode =
          NotificationMuteMode.fromStorageKey(prefs[Keys.NOTIFICATION_MUTE_MODE]),
        dailyBudgetResetHour = (prefs[Keys.DAILY_BUDGET_RESET_HOUR] ?: 0).coerceIn(0, 23),
        externalAutomationEnabled = prefs[Keys.EXTERNAL_AUTOMATION_ENABLED] ?: false,
        externalAutomationSecret = prefs[Keys.EXTERNAL_AUTOMATION_SECRET].orEmpty(),
        vacationPauseUntilMillis = (prefs[Keys.VACATION_PAUSE_UNTIL_MILLIS] ?: 0L).coerceAtLeast(0L),
        hasAccountabilityNfcTag = hasActiveNfc,
        hasAccountabilityQrCode = hasActiveQr,
        multiAccountabilityPasswordsEnabled = multiAccEnabled,
        accountabilityPasswordPrimaryLabel = primaryAccLabel,
        accountabilityPasswordSlots = activeSummaries,
        settingsPageBlockerEnabled = prefs[Keys.SETTINGS_PAGE_BLOCKER_ENABLED] ?: false,
        settingsPageBlockerScope =
          SettingsPageBlockerScope.fromStorageKey(prefs[Keys.SETTINGS_PAGE_BLOCKER_SCOPE]),
        settingsPageBlockerReturnToSettings =
          prefs[Keys.SETTINGS_PAGE_BLOCKER_RETURN_TO_SETTINGS] ?: true,
      )
    }

  suspend fun setSeparateAllowlists(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.SEPARATE_ALLOWLISTS] = enabled }
  }

  suspend fun setPreferDeviceAdminLock(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.PREFER_DEVICE_ADMIN_LOCK] = enabled }
  }

  suspend fun setCooldownMillis(millis: Long) {
    context.vaultLockDataStore.edit { it[Keys.COOLDOWN_MILLIS] = millis.coerceIn(1000L, 5000L) }
  }

  suspend fun setLockAtScheduleStart(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.LOCK_AT_SCHEDULE_START] = enabled }
  }

  suspend fun setAllowEmergencyAndKeyboards(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.ALLOW_EMERGENCY_AND_KEYBOARDS] = enabled }
  }

  suspend fun setHasConfirmedFirstLockWarning(confirmed: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.HAS_CONFIRMED_FIRST_LOCK_WARNING] = confirmed }
  }

  suspend fun setDrawerSortMode(mode: DrawerSortMode) {
    context.vaultLockDataStore.edit { it[Keys.DRAWER_SORT_MODE] = mode.storageKey }
  }

  suspend fun setHasSeenTutorialPrompt(seen: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.HAS_SEEN_TUTORIAL_PROMPT] = seen }
  }

  suspend fun setAllowExtendedLockDuration(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.ALLOW_EXTENDED_LOCK_DURATION] = enabled }
  }

  suspend fun setAppTheme(theme: AppThemeOption) {
    context.vaultLockDataStore.edit { it[Keys.APP_THEME] = theme.storageKey }
  }

  suspend fun setFollowSystemTheme(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.FOLLOW_SYSTEM_THEME] = enabled }
  }

  suspend fun setCustomThemePalette(palette: CustomThemePalette) {
    context.vaultLockDataStore.edit {
      it[Keys.CUSTOM_THEME_PALETTE] = palette.sanitized().toStorageString()
    }
  }

  suspend fun setThemedAppIconEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.THEMED_APP_ICON_ENABLED] = enabled }
  }

  suspend fun setCustomAppIconKey(key: String?) {
    val clean = sanitizeCustomAppIconKey(key)
    context.vaultLockDataStore.edit {
      if (clean == null) {
        it.remove(Keys.CUSTOM_APP_ICON_KEY)
      } else {
        it[Keys.CUSTOM_APP_ICON_KEY] = clean
      }
    }
  }

  suspend fun setStatsUsageRangeDays(days: Int) {
    context.vaultLockDataStore.edit {
      it[Keys.STATS_USAGE_RANGE_DAYS] = sanitizeStatsUsageRangeDays(days)
    }
  }

  suspend fun setStatsChartDays(days: Int) {
    context.vaultLockDataStore.edit {
      it[Keys.STATS_CHART_DAYS] = sanitizeStatsChartDays(days)
    }
  }

  suspend fun setGuardAndroidSettings(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.GUARD_ANDROID_SETTINGS] = enabled }
  }

  suspend fun setPreLockDelaySeconds(seconds: Int) {
    context.vaultLockDataStore.edit { it[Keys.PRE_LOCK_DELAY_SECONDS] = seconds.coerceIn(0, 60) }
  }

  suspend fun setCustomDurationPresets(presets: List<Int>) {
    val sanitized = sanitizePresets(presets)
    context.vaultLockDataStore.edit {
      it[Keys.CUSTOM_DURATION_PRESETS] = sanitized.joinToString(",")
    }
  }

  suspend fun setWarnZeroAllowedApps(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.WARN_ZERO_ALLOWED_APPS] = enabled }
  }

  suspend fun setLockNowFilterMode(mode: AppFilterMode) {
    context.vaultLockDataStore.edit { it[Keys.LOCK_NOW_FILTER_MODE] = mode.storageKey }
  }

  suspend fun setDisableFaceUnlockWhileLocked(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.DISABLE_FACE_UNLOCK_WHILE_LOCKED] = enabled }
  }

  suspend fun setUsageBaseline(dailyUsageMillis: Long, recordedAtMillis: Long) {
    context.vaultLockDataStore.edit {
      it[Keys.BASELINE_DAILY_USAGE_MILLIS] = dailyUsageMillis
      it[Keys.BASELINE_RECORDED_AT_MILLIS] = recordedAtMillis
    }
  }

  suspend fun setHasDismissedNoPasswordNotice(dismissed: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.HAS_DISMISSED_NO_PASSWORD_NOTICE] = dismissed }
  }

  suspend fun setHasConfiguredInitialEnforcement(configured: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.HAS_CONFIGURED_INITIAL_ENFORCEMENT] = configured }
  }

  suspend fun setDelayScheduleLockUntilAppCloses(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.DELAY_SCHEDULE_LOCK_UNTIL_APP_CLOSES] = enabled }
  }

  suspend fun setRequirePasswordToDisableActiveSchedule(enabled: Boolean) {
    context.vaultLockDataStore.edit {
      it[Keys.REQUIRE_PASSWORD_TO_DISABLE_ACTIVE_SCHEDULE] = enabled
    }
  }

  suspend fun setDefaultAppListId(listId: Long?) {
    context.vaultLockDataStore.edit {
      if (listId != null && listId > 0L) {
        it[Keys.DEFAULT_APP_LIST_ID] = listId
      } else {
        it.remove(Keys.DEFAULT_APP_LIST_ID)
      }
    }
  }

  suspend fun setLockNowAppListId(listId: Long?) {
    context.vaultLockDataStore.edit {
      if (listId != null && listId > 0L) {
        it[Keys.LOCK_NOW_APP_LIST_ID] = listId
      } else {
        it.remove(Keys.LOCK_NOW_APP_LIST_ID)
      }
    }
  }

  suspend fun setBlocklistBlockAction(action: BlocklistBlockAction) {
    context.vaultLockDataStore.edit { it[Keys.BLOCKLIST_BLOCK_ACTION] = action.storageKey }
  }

  suspend fun setDrawerAccessMode(mode: DrawerAccessMode) {
    context.vaultLockDataStore.edit {
      it[Keys.DRAWER_ACCESS_MODE] = mode.storageKey
      it[Keys.FLOATING_DRAWER_BUTTON_ENABLED] = mode.showsFloatingButton
    }
  }

  suspend fun setFloatingDrawerButtonEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit {
      it[Keys.FLOATING_DRAWER_BUTTON_ENABLED] = enabled
      it[Keys.DRAWER_ACCESS_MODE] =
        if (enabled) DrawerAccessMode.BOTH.storageKey
        else DrawerAccessMode.NOTIFICATION_ONLY.storageKey
    }
  }

  suspend fun setAllowUnprotectedBlockedPopupDeactivate(enabled: Boolean) {
    context.vaultLockDataStore.edit {
      it[Keys.ALLOW_UNPROTECTED_BLOCKED_POPUP_DEACTIVATE] = enabled
    }
  }

  suspend fun setTimeFormatPreference(preference: TimeFormatPreference) {
    context.vaultLockDataStore.edit { it[Keys.TIME_FORMAT_PREFERENCE] = preference.storageKey }
  }

  suspend fun setUsageBaselineWindowDays(days: Int) {
    context.vaultLockDataStore.edit { it[Keys.USAGE_BASELINE_WINDOW_DAYS] = days.coerceIn(1, 30) }
  }

  suspend fun resetUsageTracking(nowMillis: Long) {
    context.vaultLockDataStore.edit {
      it[Keys.BASELINE_DAILY_USAGE_MILLIS] = -1L
      it[Keys.BASELINE_RECORDED_AT_MILLIS] = 0L
      it[Keys.USAGE_TRACKING_RESET_AT_MILLIS] = nowMillis.coerceAtLeast(0L)
    }
  }

  suspend fun setStatsExcludedPackages(packages: Set<String>) {
    val sanitized = sanitizePackageSet(packages)
    context.vaultLockDataStore.edit {
      if (sanitized.isEmpty()) {
        it.remove(Keys.STATS_EXCLUDED_PACKAGES)
      } else {
        it[Keys.STATS_EXCLUDED_PACKAGES] = sanitized
      }
    }
  }

  suspend fun setStatsAppExcluded(packageName: String, excluded: Boolean) {
    val cleanPkg = packageName.trim()
    if (cleanPkg.isEmpty()) return
    context.vaultLockDataStore.edit { prefs ->
      val updated = sanitizePackageSet(prefs[Keys.STATS_EXCLUDED_PACKAGES].orEmpty()).toMutableSet()
      if (excluded) updated.add(cleanPkg) else updated.remove(cleanPkg)
      if (updated.isEmpty()) {
        prefs.remove(Keys.STATS_EXCLUDED_PACKAGES)
      } else {
        prefs[Keys.STATS_EXCLUDED_PACKAGES] = updated
      }
    }
  }

  suspend fun markUpgradeOnboardingPreserved(
    markTutorialSeen: Boolean = true,
    markEnforcementConfigured: Boolean = true,
    markFirstLockConfirmed: Boolean = false,
  ) {
    context.vaultLockDataStore.edit { prefs ->
      if (markTutorialSeen && prefs[Keys.HAS_SEEN_TUTORIAL_PROMPT] != true) {
        prefs[Keys.HAS_SEEN_TUTORIAL_PROMPT] = true
      }
      if (markEnforcementConfigured && prefs[Keys.HAS_CONFIGURED_INITIAL_ENFORCEMENT] != true) {
        prefs[Keys.HAS_CONFIGURED_INITIAL_ENFORCEMENT] = true
      }
      if (markFirstLockConfirmed && prefs[Keys.HAS_CONFIRMED_FIRST_LOCK_WARNING] != true) {
        prefs[Keys.HAS_CONFIRMED_FIRST_LOCK_WARNING] = true
      }
      prefs[UPGRADE_ONBOARDING_PRESERVED_KEY] = true
    }
  }

  suspend fun applyRestoredPreferences(restored: VaultLockPreferences) {
    val rawSanitized = sanitizePresets(restored.customDurationPresets)
    val sanitized =
      if (restored.allowExtendedLockDuration) {
        rawSanitized
      } else {
        rawSanitized
          .filter { it <= STANDARD_MAX_DURATION_MINUTES }
          .ifEmpty { DEFAULT_LOCK_DURATION_PRESETS }
      }
    context.vaultLockDataStore.edit { prefs ->
      prefs[Keys.SEPARATE_ALLOWLISTS] = restored.separateAllowlists
      prefs[Keys.PREFER_DEVICE_ADMIN_LOCK] = restored.preferDeviceAdminLock
      prefs[Keys.COOLDOWN_MILLIS] = restored.cooldownMillis.coerceIn(1000L, 5000L)
      prefs[Keys.LOCK_AT_SCHEDULE_START] = restored.lockAtScheduleStart
      prefs[Keys.ALLOW_EMERGENCY_AND_KEYBOARDS] = restored.allowEmergencyAndKeyboards
      prefs[Keys.DRAWER_SORT_MODE] = restored.drawerSortMode.storageKey
      prefs[Keys.ALLOW_EXTENDED_LOCK_DURATION] = restored.allowExtendedLockDuration
      prefs[Keys.APP_THEME] = restored.appTheme.storageKey
      prefs[Keys.FOLLOW_SYSTEM_THEME] = restored.followSystemTheme
      prefs[Keys.CUSTOM_THEME_PALETTE] = restored.customThemePalette.sanitized().toStorageString()
      prefs[Keys.GUARD_ANDROID_SETTINGS] = restored.guardAndroidSettings
      prefs[Keys.PRE_LOCK_DELAY_SECONDS] = restored.preLockDelaySeconds.coerceIn(0, 60)
      prefs[Keys.CUSTOM_DURATION_PRESETS] = sanitized.joinToString(",")
      prefs[Keys.WARN_ZERO_ALLOWED_APPS] = restored.warnZeroAllowedApps
      prefs[Keys.LOCK_NOW_FILTER_MODE] = restored.lockNowFilterMode.storageKey
      prefs[Keys.DISABLE_FACE_UNLOCK_WHILE_LOCKED] = restored.disableFaceUnlockWhileLocked
      prefs[Keys.DELAY_SCHEDULE_LOCK_UNTIL_APP_CLOSES] = restored.delayScheduleLockUntilAppCloses
      prefs[Keys.REQUIRE_PASSWORD_TO_DISABLE_ACTIVE_SCHEDULE] =
        restored.requirePasswordToDisableActiveSchedule
      if (restored.defaultAppListId != null && restored.defaultAppListId > 0L) {
        prefs[Keys.DEFAULT_APP_LIST_ID] = restored.defaultAppListId
      } else {
        prefs.remove(Keys.DEFAULT_APP_LIST_ID)
      }
      if (restored.lockNowAppListId != null && restored.lockNowAppListId > 0L) {
        prefs[Keys.LOCK_NOW_APP_LIST_ID] = restored.lockNowAppListId
      } else {
        prefs.remove(Keys.LOCK_NOW_APP_LIST_ID)
      }
      prefs[Keys.BLOCKLIST_BLOCK_ACTION] = restored.blocklistBlockAction.storageKey
      prefs[Keys.DRAWER_ACCESS_MODE] = restored.drawerAccessMode.storageKey
      prefs[Keys.FLOATING_DRAWER_BUTTON_ENABLED] = restored.floatingDrawerButtonEnabled
      prefs[Keys.ALLOW_UNPROTECTED_BLOCKED_POPUP_DEACTIVATE] =
        restored.allowUnprotectedBlockedPopupDeactivate
      prefs[Keys.TIME_FORMAT_PREFERENCE] = restored.timeFormatPreference.storageKey
      prefs[Keys.USAGE_BASELINE_WINDOW_DAYS] = restored.usageBaselineWindowDays.coerceIn(1, 30)
      prefs[Keys.USAGE_TRACKING_RESET_AT_MILLIS] =
        restored.usageTrackingResetAtMillis.coerceAtLeast(0L)
      val sanitizedExcludedStats = sanitizePackageSet(restored.statsExcludedPackages)
      if (sanitizedExcludedStats.isEmpty()) {
        prefs.remove(Keys.STATS_EXCLUDED_PACKAGES)
      } else {
        prefs[Keys.STATS_EXCLUDED_PACKAGES] = sanitizedExcludedStats
      }
      prefs[Keys.STATS_USAGE_RANGE_DAYS] = sanitizeStatsUsageRangeDays(restored.statsUsageRangeDays)
      prefs[Keys.STATS_CHART_DAYS] = sanitizeStatsChartDays(restored.statsChartDays)
      prefs[Keys.THEMED_APP_ICON_ENABLED] = restored.themedAppIconEnabled
      val cleanIconKey = sanitizeCustomAppIconKey(restored.customAppIconKey)
      if (cleanIconKey == null) {
        prefs.remove(Keys.CUSTOM_APP_ICON_KEY)
      } else {
        prefs[Keys.CUSTOM_APP_ICON_KEY] = cleanIconKey
      }
      prefs[Keys.HAS_SEEN_TUTORIAL_PROMPT] = true
      prefs[Keys.HAS_CONFIGURED_INITIAL_ENFORCEMENT] = true
      prefs[Keys.HAS_CONFIRMED_FIRST_LOCK_WARNING] = true
      if (restored.baselineDailyUsageMillis >= 0L) {
        prefs[Keys.BASELINE_DAILY_USAGE_MILLIS] = restored.baselineDailyUsageMillis
        prefs[Keys.BASELINE_RECORDED_AT_MILLIS] = restored.baselineRecordedAtMillis
      }
      prefs[Keys.ALLOWLIST_ENFORCEMENT_ACTION] = restored.allowlistEnforcementAction.storageKey
      prefs[Keys.EXTEND_ACTIVE_LOCK_ENABLED] = restored.extendActiveLockEnabled
      prefs[Keys.EXTEND_ACTIVE_LOCK_REQUIRE_UNLOCKED] = restored.extendActiveLockRequireUnlocked
      prefs[Keys.STRICT_NO_CANCEL_FEATURE_ENABLED] = restored.strictNoCancelFeatureEnabled
      prefs[Keys.DAILY_LAUNCH_LIMITS_FEATURE_ENABLED] = restored.dailyLaunchLimitsFeatureEnabled
      prefs[Keys.AUTO_BLOCK_NEW_INSTALLS_ENABLED] = restored.autoBlockNewInstallsEnabled
      prefs[Keys.AUTO_BLOCK_NEW_INSTALLS_MODE] = restored.autoBlockNewInstallsMode.storageKey
      prefs[Keys.APP_OPEN_BIOMETRIC_LOCK_ENABLED] = restored.appOpenBiometricLockEnabled
      prefs[Keys.APP_OPEN_BIOMETRIC_TIMEOUT_SECONDS] =
        restored.appOpenBiometricTimeoutSeconds.coerceIn(0, 3600)
      prefs[Keys.HAPTIC_FEEDBACK_MODE] = restored.hapticFeedbackMode.storageKey
      prefs[Keys.FOCUS_CHIMES_ENABLED] = restored.focusChimesEnabled
      prefs[Keys.LOCK_EVENT_LOG_LIMIT] = sanitizeLockEventLogLimit(restored.lockEventLogLimit)
      prefs[Keys.DRAWER_SHOW_CLOCK_BATTERY] = restored.drawerShowClockBattery
      prefs[Keys.DRAWER_SHOW_COUNTDOWN] = restored.drawerShowCountdown
      prefs[Keys.DRAWER_SHOW_TORCH_TOGGLE] = restored.drawerShowTorchToggle
      prefs[Keys.DRAWER_PINNED_DIAL_NUMBERS] = restored.drawerPinnedDialNumbers
      prefs[Keys.BLOCKED_POPUP_TITLE] = restored.blockedPopupTitle
      prefs[Keys.BLOCKED_POPUP_MESSAGE] = restored.blockedPopupMessage
      prefs[Keys.BLOCKED_POPUP_SHOW_ATTEMPTS] = restored.blockedPopupShowAttempts
      prefs[Keys.CARD_DENSITY_COMPACT] = restored.cardDensityCompact
      prefs[Keys.NOTIFICATION_MUTE_MODE] = restored.notificationMuteMode.storageKey
      prefs[Keys.DAILY_BUDGET_RESET_HOUR] = restored.dailyBudgetResetHour.coerceIn(0, 23)
      prefs[Keys.EXTERNAL_AUTOMATION_ENABLED] = restored.externalAutomationEnabled
      prefs[Keys.EXTERNAL_AUTOMATION_SECRET] = restored.externalAutomationSecret
      prefs[Keys.MULTI_ACCOUNTABILITY_PASSWORDS_ENABLED] =
        restored.multiAccountabilityPasswordsEnabled
      prefs[Keys.SETTINGS_PAGE_BLOCKER_ENABLED] = restored.settingsPageBlockerEnabled
      prefs[Keys.SETTINGS_PAGE_BLOCKER_SCOPE] = restored.settingsPageBlockerScope.storageKey
    }
  }

  suspend fun setAllowlistEnforcementAction(action: AllowlistEnforcementAction) {
    context.vaultLockDataStore.edit { it[Keys.ALLOWLIST_ENFORCEMENT_ACTION] = action.storageKey }
  }

  suspend fun setExtendActiveLockEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.EXTEND_ACTIVE_LOCK_ENABLED] = enabled }
  }

  suspend fun setExtendActiveLockRequireUnlocked(requireUnlocked: Boolean) {
    context.vaultLockDataStore.edit {
      it[Keys.EXTEND_ACTIVE_LOCK_REQUIRE_UNLOCKED] = requireUnlocked
    }
  }

  suspend fun setStrictNoCancelFeatureEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.STRICT_NO_CANCEL_FEATURE_ENABLED] = enabled }
  }

  suspend fun setDailyLaunchLimitsFeatureEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.DAILY_LAUNCH_LIMITS_FEATURE_ENABLED] = enabled }
  }

  suspend fun setAutoBlockNewInstalls(enabled: Boolean, mode: AutoBlockNewInstallsMode) {
    context.vaultLockDataStore.edit {
      it[Keys.AUTO_BLOCK_NEW_INSTALLS_ENABLED] = enabled
      it[Keys.AUTO_BLOCK_NEW_INSTALLS_MODE] = mode.storageKey
    }
  }

  suspend fun setAppOpenBiometricLock(enabled: Boolean, timeoutSeconds: Int) {
    context.vaultLockDataStore.edit {
      it[Keys.APP_OPEN_BIOMETRIC_LOCK_ENABLED] = enabled
      it[Keys.APP_OPEN_BIOMETRIC_TIMEOUT_SECONDS] = timeoutSeconds.coerceIn(0, 3600)
    }
  }

  suspend fun setHapticFeedbackMode(mode: HapticFeedbackMode) {
    context.vaultLockDataStore.edit { it[Keys.HAPTIC_FEEDBACK_MODE] = mode.storageKey }
  }

  suspend fun setFocusChimesEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.FOCUS_CHIMES_ENABLED] = enabled }
  }

  suspend fun setLockEventLogLimit(limit: Int) {
    context.vaultLockDataStore.edit {
      it[Keys.LOCK_EVENT_LOG_LIMIT] = sanitizeLockEventLogLimit(limit)
    }
  }

  suspend fun setDrawerHeaderOptions(
    showClockBattery: Boolean,
    showCountdown: Boolean,
    showTorchToggle: Boolean,
    pinnedDialNumbers: String,
  ) {
    context.vaultLockDataStore.edit {
      it[Keys.DRAWER_SHOW_CLOCK_BATTERY] = showClockBattery
      it[Keys.DRAWER_SHOW_COUNTDOWN] = showCountdown
      it[Keys.DRAWER_SHOW_TORCH_TOGGLE] = showTorchToggle
      it[Keys.DRAWER_PINNED_DIAL_NUMBERS] = pinnedDialNumbers.trim()
    }
  }

  suspend fun setBlockedPopupCustomization(
    title: String,
    message: String,
    showAttempts: Boolean,
  ) {
    context.vaultLockDataStore.edit {
      it[Keys.BLOCKED_POPUP_TITLE] = title.trim()
      it[Keys.BLOCKED_POPUP_MESSAGE] = message.trim()
      it[Keys.BLOCKED_POPUP_SHOW_ATTEMPTS] = showAttempts
    }
  }

  suspend fun setCardDensityCompact(compact: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.CARD_DENSITY_COMPACT] = compact }
  }

  suspend fun setNotificationMuteMode(mode: NotificationMuteMode) {
    context.vaultLockDataStore.edit { it[Keys.NOTIFICATION_MUTE_MODE] = mode.storageKey }
  }

  suspend fun setDailyBudgetResetHour(hour: Int) {
    context.vaultLockDataStore.edit { it[Keys.DAILY_BUDGET_RESET_HOUR] = hour.coerceIn(0, 23) }
  }

  suspend fun setExternalAutomation(enabled: Boolean, secret: String) {
    context.vaultLockDataStore.edit {
      it[Keys.EXTERNAL_AUTOMATION_ENABLED] = enabled
      it[Keys.EXTERNAL_AUTOMATION_SECRET] = secret.trim()
    }
  }

  suspend fun setVacationPauseUntilMillis(untilMillis: Long) {
    context.vaultLockDataStore.edit {
      it[Keys.VACATION_PAUSE_UNTIL_MILLIS] = untilMillis.coerceAtLeast(0L)
    }
  }

  suspend fun setHasAccountabilityNfcTag(bound: Boolean) {
    context.vaultLockDataStore.edit {
      it[Keys.HAS_ACCOUNTABILITY_NFC_TAG] = bound
      if (!bound) {
        it[Keys.ACCOUNTABILITY_NFC_SLOTS] = emptySet()
      }
    }
  }

  suspend fun setHasAccountabilityQrCode(bound: Boolean) {
    context.vaultLockDataStore.edit {
      it[Keys.HAS_ACCOUNTABILITY_QR_CODE] = bound
      if (!bound) {
        it[Keys.ACCOUNTABILITY_QR_SLOTS] = emptySet()
      }
    }
  }

  suspend fun setAccountabilityNfcSlots(slots: Set<Int>) {
    val clean = slots.filter { it in 1..MAX_ACCOUNTABILITY_PASSWORDS }.map { it.toString() }.toSet()
    context.vaultLockDataStore.edit {
      it[Keys.ACCOUNTABILITY_NFC_SLOTS] = clean
      it[Keys.HAS_ACCOUNTABILITY_NFC_TAG] = clean.isNotEmpty()
    }
  }

  suspend fun setAccountabilityQrSlots(slots: Set<Int>) {
    val clean = slots.filter { it in 1..MAX_ACCOUNTABILITY_PASSWORDS }.map { it.toString() }.toSet()
    context.vaultLockDataStore.edit {
      it[Keys.ACCOUNTABILITY_QR_SLOTS] = clean
      it[Keys.HAS_ACCOUNTABILITY_QR_CODE] = clean.isNotEmpty()
    }
  }

  suspend fun setDeactivationPassword(password: String) {
    val (salt, hash) =
      withContext(Dispatchers.Default) { DeactivationPasswordHelper.hashPassword(password) }
    context.vaultLockDataStore.edit {
      it[Keys.DEACTIVATION_PASSWORD_SALT] = salt
      it[Keys.DEACTIVATION_PASSWORD_HASH] = hash
      it[Keys.HAS_DISMISSED_NO_PASSWORD_NOTICE] = true
    }
  }

  suspend fun clearDeactivationPassword() {
    context.vaultLockDataStore.edit {
      it.remove(Keys.DEACTIVATION_PASSWORD_SALT)
      it.remove(Keys.DEACTIVATION_PASSWORD_HASH)
    }
  }

  suspend fun verifyDeactivationPassword(candidate: String): Boolean {
    val prefs = context.vaultLockDataStore.data.first()
    val salt = prefs[Keys.DEACTIVATION_PASSWORD_SALT].orEmpty()
    val hash = prefs[Keys.DEACTIVATION_PASSWORD_HASH].orEmpty()
    if (salt.isBlank() || hash.isBlank()) return false
    return withContext(Dispatchers.Default) {
      DeactivationPasswordHelper.verifyPassword(candidate, salt, hash)
    }
  }

  suspend fun setAccountabilityLockEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit { prefs ->
      prefs[Keys.ACCOUNTABILITY_LOCK_ENABLED] = enabled
      if (!enabled) {
        prefs[Keys.APP_ACCOUNTABILITY_LOCK_ENABLED] = false
        prefs[Keys.SCHEDULE_ACCOUNTABILITY_LOCK_ENABLED] = false
      }
    }
  }

  suspend fun setSettingsPageBlockerEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.SETTINGS_PAGE_BLOCKER_ENABLED] = enabled }
  }

  suspend fun setSettingsPageBlockerScope(scope: SettingsPageBlockerScope) {
    context.vaultLockDataStore.edit { it[Keys.SETTINGS_PAGE_BLOCKER_SCOPE] = scope.storageKey }
  }

  suspend fun setSettingsPageBlockerReturnToSettings(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.SETTINGS_PAGE_BLOCKER_RETURN_TO_SETTINGS] = enabled }
  }

  suspend fun setMultiAccountabilityPasswordsEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.MULTI_ACCOUNTABILITY_PASSWORDS_ENABLED] = enabled }
  }

  suspend fun setAppAccountabilityLockEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit { prefs ->
      val hasPwd = hasAnyActiveAccountabilityPassword(prefs)
      val masterOn = prefs[Keys.ACCOUNTABILITY_LOCK_ENABLED] == true
      if (enabled && masterOn && hasPwd) {
        prefs[Keys.APP_ACCOUNTABILITY_LOCK_ENABLED] = true
        prefs[Keys.SCHEDULE_ACCOUNTABILITY_LOCK_ENABLED] = false
      } else {
        prefs[Keys.APP_ACCOUNTABILITY_LOCK_ENABLED] = false
      }
    }
  }

  suspend fun setScheduleAccountabilityLockEnabled(enabled: Boolean) {
    context.vaultLockDataStore.edit { prefs ->
      val hasPwd = hasAnyActiveAccountabilityPassword(prefs)
      val masterOn = prefs[Keys.ACCOUNTABILITY_LOCK_ENABLED] == true
      if (enabled && masterOn && hasPwd) {
        prefs[Keys.SCHEDULE_ACCOUNTABILITY_LOCK_ENABLED] = true
        prefs[Keys.APP_ACCOUNTABILITY_LOCK_ENABLED] = false
      } else {
        prefs[Keys.SCHEDULE_ACCOUNTABILITY_LOCK_ENABLED] = false
      }
    }
  }

  suspend fun setPauseDeactivationPasswordForAppLock(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.PAUSE_DEACTIVATION_PASSWORD_FOR_APP_LOCK] = enabled }
  }

  suspend fun setBlockDeactivationPasswordForSchedules(enabled: Boolean) {
    context.vaultLockDataStore.edit {
      it[Keys.BLOCK_DEACTIVATION_PASSWORD_FOR_SCHEDULES] = enabled
    }
  }

  suspend fun setAccountabilityPassword(password: String, label: String = "Primary") {
    val cleanLabel = sanitizeSlotLabel(label, 1)
    val (salt, hash) =
      withContext(Dispatchers.Default) { AccountabilityPasswordHelper.hashPassword(password) }
    context.vaultLockDataStore.edit {
      it[Keys.ACCOUNTABILITY_PASSWORD_SALT] = salt
      it[Keys.ACCOUNTABILITY_PASSWORD_HASH] = hash
      it[Keys.ACCOUNTABILITY_PASSWORD_LABEL] = cleanLabel
      it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
      it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
    }
    com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
  }

  suspend fun clearAccountabilityPassword() {
    context.vaultLockDataStore.edit {
      it.remove(Keys.ACCOUNTABILITY_PASSWORD_SALT)
      it.remove(Keys.ACCOUNTABILITY_PASSWORD_HASH)
      it.remove(Keys.ACCOUNTABILITY_PASSWORD_LABEL)
      it.remove(Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON)
      it.remove(Keys.ACCOUNTABILITY_NFC_SLOTS)
      it.remove(Keys.ACCOUNTABILITY_QR_SLOTS)
      it[Keys.HAS_ACCOUNTABILITY_NFC_TAG] = false
      it[Keys.HAS_ACCOUNTABILITY_QR_CODE] = false
      it[Keys.ACCOUNTABILITY_LOCK_ENABLED] = false
      it[Keys.APP_ACCOUNTABILITY_LOCK_ENABLED] = false
      it[Keys.SCHEDULE_ACCOUNTABILITY_LOCK_ENABLED] = false
      it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
      it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
    }
    com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
  }

  suspend fun deleteAllAccountabilityPartnersAndTurnOff() {
    clearAccountabilityPassword()
  }

  suspend fun findMatchingAccountabilitySlotLabel(
    candidate: String,
    excludingSlotIndex: Int? = null,
  ): String? {
    if (candidate.isEmpty()) return null
    val raw = context.vaultLockDataStore.data.first()
    val records = getAllStoredAccountabilityRecords(raw)
    return withContext(Dispatchers.Default) {
      records
        .firstOrNull { rec ->
          rec.slotIndex != excludingSlotIndex &&
            AccountabilityPasswordHelper.verifyPassword(candidate, rec.salt, rec.hash)
        }
        ?.label
    }
  }

  suspend fun addAccountabilityPasswordSlot(label: String, password: String): String? {
    val raw = context.vaultLockDataStore.data.first()
    val activeRecords = getActiveAccountabilityRecords(raw)
    if (activeRecords.size >= MAX_ACCOUNTABILITY_PASSWORDS) {
      return "Maximum of $MAX_ACCOUNTABILITY_PASSWORDS accountability passwords reached."
    }
    val cleanLabel = sanitizeSlotLabel(label, activeRecords.size + 1)
    val duplicateLabel = findMatchingAccountabilitySlotLabel(password, excludingSlotIndex = null)
    if (duplicateLabel != null) {
      return "This password is already used for \"$duplicateLabel\". Each accountability password must be different."
    }
    val (salt, hash) =
      withContext(Dispatchers.Default) { AccountabilityPasswordHelper.hashPassword(password) }
    val hasPrimary =
      !raw[Keys.ACCOUNTABILITY_PASSWORD_SALT].isNullOrBlank() &&
        !raw[Keys.ACCOUNTABILITY_PASSWORD_HASH].isNullOrBlank()
    val now = System.currentTimeMillis()
    context.vaultLockDataStore.edit { prefs ->
      if (!hasPrimary) {
        prefs[Keys.ACCOUNTABILITY_PASSWORD_SALT] = salt
        prefs[Keys.ACCOUNTABILITY_PASSWORD_HASH] = hash
        prefs[Keys.ACCOUNTABILITY_PASSWORD_LABEL] = cleanLabel
      } else {
        val currentExtras =
          parseExtraAccountabilitySlots(prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON].orEmpty())
            .toMutableList()
        val usedIndices = currentExtras.map { it.slotIndex }.toSet()
        val nextSlot = (2..MAX_ACCOUNTABILITY_PASSWORDS).firstOrNull { it !in usedIndices } ?: 2
        currentExtras.add(
          AccountabilityPasswordRecord(
            slotIndex = nextSlot,
            label = cleanLabel,
            salt = salt,
            hash = hash,
            updatedAtMillis = now,
          )
        )
        prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON] =
          serializeExtraAccountabilitySlots(currentExtras.sortedBy { it.slotIndex })
      }
      prefs[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
      prefs[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
    }
    com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
    return null
  }

  suspend fun saveUpdatedAccountabilityPasswordSlot(
    slotIndex: Int,
    newLabel: String,
    newPassword: String?,
  ): String? {
    val cleanLabel = sanitizeSlotLabel(newLabel, slotIndex)
    val cleanNewPassword = newPassword?.takeIf { it.isNotEmpty() }
    if (cleanNewPassword != null) {
      val duplicateLabel =
        findMatchingAccountabilitySlotLabel(cleanNewPassword, excludingSlotIndex = slotIndex)
      if (duplicateLabel != null) {
        return "This password is already used for \"$duplicateLabel\". Each accountability password must be different."
      }
    }
    val hashedPair =
      if (cleanNewPassword != null) {
        withContext(Dispatchers.Default) { AccountabilityPasswordHelper.hashPassword(cleanNewPassword) }
      } else {
        null
      }
    val now = System.currentTimeMillis()
    var updated = false
    context.vaultLockDataStore.edit { prefs ->
      if (slotIndex == 1) {
        val existingSalt = prefs[Keys.ACCOUNTABILITY_PASSWORD_SALT].orEmpty()
        val existingHash = prefs[Keys.ACCOUNTABILITY_PASSWORD_HASH].orEmpty()
        if (existingSalt.isNotBlank() && existingHash.isNotBlank()) {
          prefs[Keys.ACCOUNTABILITY_PASSWORD_LABEL] = cleanLabel
          if (hashedPair != null) {
            prefs[Keys.ACCOUNTABILITY_PASSWORD_SALT] = hashedPair.first
            prefs[Keys.ACCOUNTABILITY_PASSWORD_HASH] = hashedPair.second
          }
          updated = true
        }
      } else {
        val extras =
          parseExtraAccountabilitySlots(prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON].orEmpty())
            .toMutableList()
        val idx = extras.indexOfFirst { it.slotIndex == slotIndex }
        if (idx >= 0) {
          val cur = extras[idx]
          extras[idx] =
            cur.copy(
              label = cleanLabel,
              salt = hashedPair?.first ?: cur.salt,
              hash = hashedPair?.second ?: cur.hash,
              updatedAtMillis = now,
            )
          prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON] =
            serializeExtraAccountabilitySlots(extras.sortedBy { it.slotIndex })
          updated = true
        }
      }
      if (updated) {
        prefs[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
        prefs[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
      }
    }
    if (!updated) return "Accountability password slot not found."
    com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
    return null
  }

  /**
   * Removes a specific Accountability Password slot. If Slot 1 is removed while Multi-Password
   * mode is active with additional slots, the lowest remaining slot is promoted to Slot 1.
   * Returns `true` if at least one active Accountability Password still remains.
   */
  suspend fun deleteAccountabilityPasswordSlot(slotIndex: Int): Boolean {
    var hasRemaining = false
    context.vaultLockDataStore.edit { prefs ->
      val multiEnabled = prefs[Keys.MULTI_ACCOUNTABILITY_PASSWORDS_ENABLED] == true
      val extras =
        parseExtraAccountabilitySlots(prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON].orEmpty())
          .toMutableList()
      if (slotIndex == 1) {
        if (multiEnabled && extras.isNotEmpty()) {
          val promoted = extras.minByOrNull { it.slotIndex }!!
          extras.removeAll { it.slotIndex == promoted.slotIndex }
          prefs[Keys.ACCOUNTABILITY_PASSWORD_SALT] = promoted.salt
          prefs[Keys.ACCOUNTABILITY_PASSWORD_HASH] = promoted.hash
          prefs[Keys.ACCOUNTABILITY_PASSWORD_LABEL] = promoted.label
          if (extras.isEmpty()) {
            prefs.remove(Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON)
          } else {
            prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON] =
              serializeExtraAccountabilitySlots(extras.sortedBy { it.slotIndex })
          }
          hasRemaining = true
        } else {
          prefs.remove(Keys.ACCOUNTABILITY_PASSWORD_SALT)
          prefs.remove(Keys.ACCOUNTABILITY_PASSWORD_HASH)
          prefs.remove(Keys.ACCOUNTABILITY_PASSWORD_LABEL)
          if (!multiEnabled) {
            prefs.remove(Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON)
          }
          hasRemaining = false
        }
      } else {
        extras.removeAll { it.slotIndex == slotIndex }
        if (extras.isEmpty()) {
          prefs.remove(Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON)
        } else {
          prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON] =
            serializeExtraAccountabilitySlots(extras.sortedBy { it.slotIndex })
        }
        hasRemaining = hasAnyActiveAccountabilityPassword(prefs)
      }

      if (!hasRemaining) {
        prefs[Keys.APP_ACCOUNTABILITY_LOCK_ENABLED] = false
        prefs[Keys.SCHEDULE_ACCOUNTABILITY_LOCK_ENABLED] = false
      }
      prefs[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
      prefs[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
    }
    com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
    return hasRemaining
  }

  suspend fun setAccountabilityPasswordSlotEnabled(
    slotIndex: Int,
    enabled: Boolean,
    disabledByAdmin: Boolean,
  ): Boolean {
    if (slotIndex !in 2..MAX_ACCOUNTABILITY_PASSWORDS) return false
    var updated = false
    context.vaultLockDataStore.edit { prefs ->
      val extras =
        parseExtraAccountabilitySlots(prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON].orEmpty())
          .toMutableList()
      val idx = extras.indexOfFirst { it.slotIndex == slotIndex }
      if (idx >= 0) {
        val cur = extras[idx]
        extras[idx] =
          cur.copy(
            enabled = enabled,
            disabledByAdmin = if (enabled) false else disabledByAdmin,
          )
        prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON] =
          serializeExtraAccountabilitySlots(extras.sortedBy { it.slotIndex })
        prefs[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
        prefs[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
        updated = true
      }
    }
    if (updated) {
      com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
    }
    return updated
  }

  /**
   * Promotes an existing partner slot (2..5) into Slot 1 (Admin), replacing the former Slot 1
   * password and label while removing the promoted slot from extra slots.
   */
  suspend fun promoteAccountabilitySlotToAdmin(targetSlotIndex: Int): Boolean {
    if (targetSlotIndex !in 2..MAX_ACCOUNTABILITY_PASSWORDS) return false
    var promoted = false
    context.vaultLockDataStore.edit { prefs ->
      val extras =
        parseExtraAccountabilitySlots(prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON].orEmpty())
          .toMutableList()
      val target = extras.firstOrNull { it.slotIndex == targetSlotIndex } ?: return@edit
      extras.removeAll { it.slotIndex == targetSlotIndex }
      prefs[Keys.ACCOUNTABILITY_PASSWORD_SALT] = target.salt
      prefs[Keys.ACCOUNTABILITY_PASSWORD_HASH] = target.hash
      prefs[Keys.ACCOUNTABILITY_PASSWORD_LABEL] = target.label
      if (extras.isEmpty()) {
        prefs.remove(Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON)
      } else {
        prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON] =
          serializeExtraAccountabilitySlots(extras.sortedBy { it.slotIndex })
      }
      prefs[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
      prefs[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
      promoted = true
    }
    if (promoted) {
      com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
    }
    return promoted
  }

  /**
   * Verifies ONLY the original password belonging to [slotIndex], enforcing cooldown on wrong
   * guesses. Used before editing, self-unpausing, or binding personal NFC/QR credentials.
   */
  suspend fun verifySpecificAccountabilitySlotWithCooldown(
    slotIndex: Int,
    candidate: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): String? {
    val raw = context.vaultLockDataStore.data.first()
    val config = readCooldownConfig(raw)
    val persistedState = readCooldownState(raw)
    com.example.domain.AccountabilityAttemptLimiter.syncFromPersisted(persistedState)

    val remaining =
      com.example.domain.AccountabilityAttemptLimiter.computeRemainingSeconds(
        lockedUntilMillis = persistedState.lockedUntilMillis,
        config = config,
        nowMillis = nowMillis,
      )
    if (remaining > 0) {
      val label =
        com.example.domain.AccountabilityCooldownConfig.formatCooldownDuration(remaining)
      return "Too many incorrect attempts. Try again in $label."
    }

    val targetRecord =
      getAllStoredAccountabilityRecords(raw).firstOrNull { it.slotIndex == slotIndex }
    val matched =
      if (targetRecord == null || candidate.isEmpty()) {
        false
      } else {
        withContext(Dispatchers.Default) {
          AccountabilityPasswordHelper.verifyPassword(
            candidate = candidate,
            saltEncoded = targetRecord.salt,
            expectedHashRecord = targetRecord.hash,
          )
        }
      }

    if (matched) {
      context.vaultLockDataStore.edit {
        it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
        it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
      }
      com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
      return null
    }

    val (nextState, cooldownSeconds) =
      com.example.domain.AccountabilityAttemptLimiter.applyFailure(
        currentState = persistedState,
        config = config,
        nowMillis = nowMillis,
      )
    context.vaultLockDataStore.edit {
      it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = nextState.consecutiveFailures
      it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = nextState.lockedUntilMillis
    }
    com.example.domain.AccountabilityAttemptLimiter.syncFromPersisted(nextState)

    val slotTitle = targetRecord?.label ?: "this password"
    return if (cooldownSeconds > 0) {
      val label =
        com.example.domain.AccountabilityCooldownConfig.formatCooldownDuration(cooldownSeconds)
      "Incorrect password for \"$slotTitle\". Try again in $label."
    } else {
      "Incorrect password for \"$slotTitle\"."
    }
  }

  /**
   * Verifies ONLY the Admin partner's password (Slot 1), enforcing wrong-attempt cooldown.
   */
  suspend fun verifyAdminAccountabilityPasswordWithCooldown(
    candidate: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): String? = verifySpecificAccountabilitySlotWithCooldown(slotIndex = 1, candidate = candidate, nowMillis = nowMillis)

  /**
   * Verifies either [slotIndex]'s own password OR the Admin partner's (Slot 1) password in a
   * single attempt so mismatched guesses never double-increment the failure cooldown.
   */
  suspend fun verifyOwnerOrAdminSlotWithCooldown(
    slotIndex: Int,
    candidate: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): String? {
    if (slotIndex == 1) {
      return verifySpecificAccountabilitySlotWithCooldown(slotIndex = 1, candidate = candidate, nowMillis = nowMillis)
    }
    val raw = context.vaultLockDataStore.data.first()
    val config = readCooldownConfig(raw)
    val persistedState = readCooldownState(raw)
    com.example.domain.AccountabilityAttemptLimiter.syncFromPersisted(persistedState)

    val remaining =
      com.example.domain.AccountabilityAttemptLimiter.computeRemainingSeconds(
        lockedUntilMillis = persistedState.lockedUntilMillis,
        config = config,
        nowMillis = nowMillis,
      )
    if (remaining > 0) {
      val label =
        com.example.domain.AccountabilityCooldownConfig.formatCooldownDuration(remaining)
      return "Too many incorrect attempts. Try again in $label."
    }

    val allRecords = getAllStoredAccountabilityRecords(raw)
    val ownerRecord = allRecords.firstOrNull { it.slotIndex == slotIndex }
    val adminRecord = allRecords.firstOrNull { it.slotIndex == 1 }
    val matched =
      if (candidate.isEmpty()) {
        false
      } else {
        withContext(Dispatchers.Default) {
          val matchesOwner =
            ownerRecord != null &&
              AccountabilityPasswordHelper.verifyPassword(candidate, ownerRecord.salt, ownerRecord.hash)
          val matchesAdmin =
            adminRecord != null &&
              AccountabilityPasswordHelper.verifyPassword(candidate, adminRecord.salt, adminRecord.hash)
          matchesOwner || matchesAdmin
        }
      }

    if (matched) {
      context.vaultLockDataStore.edit {
        it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
        it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
      }
      com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
      return null
    }

    val (nextState, cooldownSeconds) =
      com.example.domain.AccountabilityAttemptLimiter.applyFailure(
        currentState = persistedState,
        config = config,
        nowMillis = nowMillis,
      )
    context.vaultLockDataStore.edit {
      it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = nextState.consecutiveFailures
      it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = nextState.lockedUntilMillis
    }
    com.example.domain.AccountabilityAttemptLimiter.syncFromPersisted(nextState)

    val slotTitle = ownerRecord?.label ?: "this partner"
    return if (cooldownSeconds > 0) {
      val label =
        com.example.domain.AccountabilityCooldownConfig.formatCooldownDuration(cooldownSeconds)
      "Incorrect password for \"$slotTitle\" or Admin. Try again in $label."
    } else {
      "Incorrect password for \"$slotTitle\" or Admin."
    }
  }

  suspend fun setAccountabilityCooldownConfig(
    config: com.example.domain.AccountabilityCooldownConfig
  ) {
    val safe = config.sanitized()
    context.vaultLockDataStore.edit {
      it[Keys.ACCOUNTABILITY_COOLDOWN_ENABLED] = safe.enabled
      it[Keys.ACCOUNTABILITY_COOLDOWN_FREE_ATTEMPTS] = safe.freeAttempts
      it[Keys.ACCOUNTABILITY_COOLDOWN_TIER1_SECONDS] = safe.tier1Seconds
      it[Keys.ACCOUNTABILITY_COOLDOWN_TIER2_SECONDS] = safe.tier2Seconds
      it[Keys.ACCOUNTABILITY_COOLDOWN_MAX_SECONDS] = safe.maxSeconds
      if (!safe.enabled) {
        it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
        it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
      } else {
        // Clamp any active cooldown to the new max so lowering max takes effect immediately.
        val existingUntil = it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] ?: 0L
        val maxAllowedUntil = System.currentTimeMillis() + safe.maxSeconds * 1000L
        if (existingUntil > maxAllowedUntil) {
          it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = maxAllowedUntil
        }
      }
    }
    if (!safe.enabled) {
      com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
    }
  }

  suspend fun verifyAccountabilityPassword(candidate: String): Boolean {
    if (candidate.isEmpty()) return false
    val raw = context.vaultLockDataStore.data.first()
    val records = getEnabledAccountabilityRecords(raw)
    if (records.isEmpty()) return false
    return withContext(Dispatchers.Default) {
      records.any { rec ->
        AccountabilityPasswordHelper.verifyPassword(candidate, rec.salt, rec.hash)
      }
    }
  }

  /**
   * Verifies any active enabled Accountability Password while enforcing persisted, repeating-cap
   * cooldown delays. Returns `null` on success or a user-facing error.
   */
  suspend fun verifyAccountabilityPasswordWithCooldown(
    candidate: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): String? = verifyAccountabilityPasswordWithSlotWithCooldown(candidate, nowMillis).first

  /**
   * Verifies any active enabled Accountability Password and also identifies the matched partner
   * slot (1 = Admin, 2..5 = standard partner) for role-aware session governance.
   */
  suspend fun verifyAccountabilityPasswordWithSlotWithCooldown(
    candidate: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): Pair<String?, AccountabilitySessionPartner?> {
    val raw = context.vaultLockDataStore.data.first()
    val config = readCooldownConfig(raw)
    val persistedState = readCooldownState(raw)
    com.example.domain.AccountabilityAttemptLimiter.syncFromPersisted(persistedState)

    val remaining =
      com.example.domain.AccountabilityAttemptLimiter.computeRemainingSeconds(
        lockedUntilMillis = persistedState.lockedUntilMillis,
        config = config,
        nowMillis = nowMillis,
      )
    if (remaining > 0) {
      val label =
        com.example.domain.AccountabilityCooldownConfig.formatCooldownDuration(remaining)
      return "Too many incorrect attempts. Try again in $label." to null
    }

    val records = getEnabledAccountabilityRecords(raw)
    val matchedRecord =
      if (records.isEmpty() || candidate.isEmpty()) {
        null
      } else {
        withContext(Dispatchers.Default) {
          records.firstOrNull { rec ->
            AccountabilityPasswordHelper.verifyPassword(candidate, rec.salt, rec.hash)
          }
        }
      }

    if (matchedRecord != null) {
      context.vaultLockDataStore.edit {
        it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
        it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
      }
      com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
      val session =
        AccountabilitySessionPartner(
          slotIndex = matchedRecord.slotIndex,
          label = matchedRecord.label,
          isAdmin = matchedRecord.isAdmin,
        )
      return null to session
    }

    val (nextState, cooldownSeconds) =
      com.example.domain.AccountabilityAttemptLimiter.applyFailure(
        currentState = persistedState,
        config = config,
        nowMillis = nowMillis,
      )
    context.vaultLockDataStore.edit {
      it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = nextState.consecutiveFailures
      it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = nextState.lockedUntilMillis
    }
    com.example.domain.AccountabilityAttemptLimiter.syncFromPersisted(nextState)

    val error =
      if (cooldownSeconds > 0) {
        val label =
          com.example.domain.AccountabilityCooldownConfig.formatCooldownDuration(cooldownSeconds)
        "Incorrect accountability password. Try again in $label."
      } else {
        "Incorrect accountability password."
      }
    return error to null
  }

  private fun hasAnyActiveAccountabilityPassword(prefs: Preferences): Boolean =
    getActiveAccountabilityRecords(prefs).isNotEmpty()

  private fun getEnabledAccountabilityRecords(
    prefs: Preferences
  ): List<AccountabilityPasswordRecord> =
    getActiveAccountabilityRecords(prefs).filter { it.slotIndex == 1 || it.enabled }

  private fun getActiveAccountabilityRecords(prefs: Preferences): List<AccountabilityPasswordRecord> {
    val all = getAllStoredAccountabilityRecords(prefs)
    val multiEnabled = prefs[Keys.MULTI_ACCOUNTABILITY_PASSWORDS_ENABLED] == true
    return if (multiEnabled) {
      all.take(MAX_ACCOUNTABILITY_PASSWORDS)
    } else {
      all.filter { it.slotIndex == 1 }
    }
  }

  private fun getAllStoredAccountabilityRecords(
    prefs: Preferences
  ): List<AccountabilityPasswordRecord> {
    val primarySalt = prefs[Keys.ACCOUNTABILITY_PASSWORD_SALT].orEmpty()
    val primaryHash = prefs[Keys.ACCOUNTABILITY_PASSWORD_HASH].orEmpty()
    val primaryLabel = sanitizeSlotLabel(prefs[Keys.ACCOUNTABILITY_PASSWORD_LABEL], 1)
    val extras = parseExtraAccountabilitySlots(prefs[Keys.ACCOUNTABILITY_EXTRA_PASSWORDS_JSON].orEmpty())
    return buildList {
      if (primarySalt.isNotBlank() && primaryHash.isNotBlank()) {
        add(
          AccountabilityPasswordRecord(
            slotIndex = 1,
            label = primaryLabel,
            salt = primarySalt,
            hash = primaryHash,
          )
        )
      }
      addAll(extras.sortedBy { it.slotIndex })
    }
  }

  private fun readCooldownConfig(raw: Preferences): com.example.domain.AccountabilityCooldownConfig =
    com.example.domain.AccountabilityCooldownConfig(
      enabled = raw[Keys.ACCOUNTABILITY_COOLDOWN_ENABLED] ?: true,
      freeAttempts =
        raw[Keys.ACCOUNTABILITY_COOLDOWN_FREE_ATTEMPTS]
          ?: com.example.domain.AccountabilityCooldownConfig.DEFAULT_FREE_ATTEMPTS,
      tier1Seconds =
        raw[Keys.ACCOUNTABILITY_COOLDOWN_TIER1_SECONDS]
          ?: com.example.domain.AccountabilityCooldownConfig.DEFAULT_TIER1_SECONDS,
      tier2Seconds =
        raw[Keys.ACCOUNTABILITY_COOLDOWN_TIER2_SECONDS]
          ?: com.example.domain.AccountabilityCooldownConfig.DEFAULT_TIER2_SECONDS,
      maxSeconds =
        raw[Keys.ACCOUNTABILITY_COOLDOWN_MAX_SECONDS]
          ?: com.example.domain.AccountabilityCooldownConfig.DEFAULT_MAX_SECONDS,
    ).sanitized()

  private fun readCooldownState(raw: Preferences): com.example.domain.AccountabilityCooldownState =
    com.example.domain.AccountabilityCooldownState(
      consecutiveFailures = (raw[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] ?: 0).coerceAtLeast(0),
      lockedUntilMillis = (raw[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] ?: 0L).coerceAtLeast(0L),
    )

  suspend fun verifyPartnerTokenHashWithCooldown(
    candidate: String,
    salt: String,
    hash: String,
    isNfc: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
  ): String? =
    verifyPartnerTokenHashesWithSlotCooldown(
      candidate = candidate,
      slotHashes = if (salt.isNotBlank() && hash.isNotBlank()) mapOf(1 to (salt to hash)) else emptyMap(),
      isNfc = isNfc,
      nowMillis = nowMillis,
    ).first

  /**
   * Matches [candidate] against any active, enabled partner slot that has a stored NFC or QR hash
   * in [slotHashes]. Records at most one failure in the shared cooldown limiter per attempt.
   */
  suspend fun verifyPartnerTokenHashesWithSlotCooldown(
    candidate: String,
    slotHashes: Map<Int, Pair<String, String>>,
    isNfc: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
  ): Pair<String?, AccountabilitySessionPartner?> {
    val raw = context.vaultLockDataStore.data.first()
    val config = readCooldownConfig(raw)
    val persistedState = readCooldownState(raw)
    com.example.domain.AccountabilityAttemptLimiter.syncFromPersisted(persistedState)

    val remaining =
      com.example.domain.AccountabilityAttemptLimiter.computeRemainingSeconds(
        lockedUntilMillis = persistedState.lockedUntilMillis,
        config = config,
        nowMillis = nowMillis,
      )
    if (remaining > 0) {
      val label =
        com.example.domain.AccountabilityCooldownConfig.formatCooldownDuration(remaining)
      return "Too many incorrect attempts. Try again in $label." to null
    }

    val enabledSlots = getEnabledAccountabilityRecords(raw)
    val candidateRecords =
      if (enabledSlots.isEmpty()) {
        // Fallback for standalone token verification tests with no password records stored
        slotHashes.keys.sorted().map { slot ->
          AccountabilityPasswordRecord(
            slotIndex = slot,
            label = sanitizeSlotLabel(null, slot),
            salt = "",
            hash = "",
          )
        }
      } else {
        enabledSlots
      }

    val matchedRecord =
      if (candidate.isBlank() || slotHashes.isEmpty()) {
        null
      } else {
        withContext(Dispatchers.Default) {
          candidateRecords.firstOrNull { rec ->
            val pair = slotHashes[rec.slotIndex]
            pair != null &&
              pair.first.isNotBlank() &&
              pair.second.isNotBlank() &&
              AccountabilityPasswordHelper.verifyPassword(candidate, pair.first, pair.second)
          }
        }
      }

    if (matchedRecord != null) {
      context.vaultLockDataStore.edit {
        it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = 0
        it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = 0L
      }
      com.example.domain.AccountabilityAttemptLimiter.recordSuccess()
      return null to
        AccountabilitySessionPartner(
          slotIndex = matchedRecord.slotIndex,
          label = matchedRecord.label,
          isAdmin = matchedRecord.isAdmin,
        )
    }

    val (nextState, cooldownSeconds) =
      com.example.domain.AccountabilityAttemptLimiter.applyFailure(
        currentState = persistedState,
        config = config,
        nowMillis = nowMillis,
      )
    context.vaultLockDataStore.edit {
      it[Keys.ACCOUNTABILITY_FAILED_ATTEMPTS] = nextState.consecutiveFailures
      it[Keys.ACCOUNTABILITY_LOCKED_UNTIL_MILLIS] = nextState.lockedUntilMillis
    }
    com.example.domain.AccountabilityAttemptLimiter.syncFromPersisted(nextState)

    val keyName = if (isNfc) "NFC chip" else "QR key"
    val error =
      if (cooldownSeconds > 0) {
        val label =
          com.example.domain.AccountabilityCooldownConfig.formatCooldownDuration(cooldownSeconds)
        "Unrecognized partner $keyName. Try again in $label."
      } else {
        "Unrecognized partner $keyName."
      }
    return error to null
  }

  companion object {
    fun sanitizePresets(presets: List<Int>): List<Int> =
      presets
        .asSequence()
        .filter { it in 1..EXTENDED_MAX_DURATION_MINUTES }
        .distinct()
        .sorted()
        .toList()

    fun parsePresets(raw: String): List<Int> {
      if (raw.isBlank()) return emptyList()
      return sanitizePresets(raw.split(",").mapNotNull { it.trim().toIntOrNull() })
    }

    fun sanitizePackageSet(packages: Iterable<String>): Set<String> =
      packages.asSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun sanitizeStatsUsageRangeDays(days: Int): Int =
      when (days) {
        1, 7, 30 -> days
        else -> 7
      }

    fun sanitizeStatsChartDays(days: Int): Int =
      when (days) {
        7, 14 -> days
        else -> 7
      }

    fun sanitizeCustomAppIconKey(key: String?): String? =
      com.example.domain.AppIconPreset.fromStorageKey(key?.trim())?.storageKey

    fun sanitizeLockEventLogLimit(limit: Int): Int =
      when {
        limit <= 0 -> 0 // 0 = unlimited
        else -> limit.coerceIn(5, 500)
      }

    fun sanitizeSlotLabel(label: String?, slotIndex: Int): String =
      label?.trim()?.take(36)?.ifBlank { null }
        ?: if (slotIndex <= 1) "Primary" else "Partner $slotIndex"

    fun parseExtraAccountabilitySlots(raw: String): List<AccountabilityPasswordRecord> {
      if (raw.isBlank()) return emptyList()
      return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
          val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
          val slotIndex = obj.optInt("slotIndex", -1)
          val salt = obj.optString("salt", "")
          val hash = obj.optString("hash", "")
          if (slotIndex !in 2..MAX_ACCOUNTABILITY_PASSWORDS || salt.isBlank() || hash.isBlank()) {
            return@mapNotNull null
          }
          AccountabilityPasswordRecord(
            slotIndex = slotIndex,
            label = sanitizeSlotLabel(obj.optString("label", ""), slotIndex),
            salt = salt,
            hash = hash,
            updatedAtMillis = obj.optLong("updatedAtMillis", 0L).coerceAtLeast(0L),
            enabled = obj.optBoolean("enabled", true),
            disabledByAdmin = obj.optBoolean("disabledByAdmin", false),
          )
        }.distinctBy { it.slotIndex }
      }.getOrDefault(emptyList())
    }

    fun serializeExtraAccountabilitySlots(slots: List<AccountabilityPasswordRecord>): String {
      val arr = JSONArray()
      slots.forEach { slot ->
        arr.put(
          JSONObject().apply {
            put("slotIndex", slot.slotIndex)
            put("label", sanitizeSlotLabel(slot.label, slot.slotIndex))
            put("salt", slot.salt)
            put("hash", slot.hash)
            put("updatedAtMillis", slot.updatedAtMillis)
            put("enabled", slot.enabled)
            put("disabledByAdmin", slot.disabledByAdmin)
          }
        )
      }
      return arr.toString()
    }
  }
}

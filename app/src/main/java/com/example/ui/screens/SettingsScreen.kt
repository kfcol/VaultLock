package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsPaused
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.ChangelogCatalog
import com.example.domain.SearchMatchEngine
import com.example.ui.VaultLockUiState
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.UnifiedSearchBar
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.components.activeRangeForField
import com.example.ui.components.buildHighlightedText
import com.example.ui.components.rememberSearchHighlightColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class SettingsSearchDestination {
  PREFERENCES,
  COSMETICS,
  DRAWER_LAYOUT,
  ADVANCED,
  BLOCKED_SETTINGS_PAGES,
  ACCOUNTABILITY,
  CONTENT_FILTERS,
  CONTEXT_TRIGGERS,
  SECURITY_AUDIT,
  SETUP,
  BACKUP_SECTION,
  UPDATES_SECTION,
  CHANGELOG,
  WIKI,
  PRIVACY_POLICY,
}

private data class SettingsSearchEntry(
  val id: String,
  val title: String,
  val locationLabel: String,
  val description: String,
  val keywords: String,
  val icon: ImageVector,
  val destination: SettingsSearchDestination,
)

private val SETTINGS_SEARCH_INDEX =
  listOf(
    SettingsSearchEntry(
      id = "deactivation_password",
      title = "Deactivation Password",
      locationLabel = "Advanced Settings",
      description = "Set, change, or turn off your early-unlock & protection code",
      keywords = "password pin lock deactivate code protection unlock",
      icon = Icons.Filled.Key,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "accountability_lock",
      title = "Accountability Lock (App & Per-Schedule)",
      locationLabel = "Advanced Settings → Accountability Lock",
      description = "Dedicated page for separate hashed Accountability Passwords, App vs. Schedule lock modes & Device Setup lock",
      keywords = "accountability lock partner password app lock schedule lock strict gate pbkdf2",
      icon = Icons.Filled.AdminPanelSettings,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "password",
      title = "Multiple Accountability Passwords (Up to 5)",
      locationLabel = "Accountability Lock",
      description = "Allow up to 5 different named passwords for multiple accountability partners (off by default)",
      keywords = "multiple accountability passwords 5 partners named slots edit delete original password",
      icon = Icons.Filled.AdminPanelSettings,
      destination = SettingsSearchDestination.ACCOUNTABILITY,
    ),
    SettingsSearchEntry(
      id = "cooldown",
      title = "Wrong-Attempt Cooldown (Accountability)",
      locationLabel = "Accountability Lock",
      description = "Customize free tries, delay presets & repeating max cap (up to 5m)",
      keywords = "accountability cooldown delay wrong password attempts repeating cap retry timer brute force",
      icon = Icons.Filled.AdminPanelSettings,
      destination = SettingsSearchDestination.ACCOUNTABILITY,
    ),
    SettingsSearchEntry(
      id = "extended_duration",
      title = "Extended Lock Duration (Multi-Day)",
      locationLabel = "Advanced Settings",
      description = "Allow one-time locks longer than 24 hours (up to 30 days)",
      keywords = "multi day 24h 30 days cap custom duration",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "blocked_settings_pages",
      title = "Individual Settings Page Blocker (Multiple Users / Profiles)",
      locationLabel = "Advanced Settings → Settings Page Blocker",
      description = "Browse Android Settings pages and block Multiple Users / adding another profile (off by default)",
      keywords = "settings page blocker multiple users other user profile guest add user developer options admin off",
      icon = Icons.Filled.AdminPanelSettings,
      destination = SettingsSearchDestination.BLOCKED_SETTINGS_PAGES,
    ),
    SettingsSearchEntry(
      id = "pre_allowed_exemptions",
      title = "Pre-Allowed Exemptions & Packages",
      locationLabel = "Advanced Settings",
      description = "Allow emergency calls & keyboards automatically and inspect rules",
      keywords = "emergency dialer keyboard ime exemptions packages always allowed",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "quick_lock_presets",
      title = "Quick Lock Presets",
      locationLabel = "Preferences",
      description = "Customize quick-select duration buttons on Lock, Widgets & Quick Menu",
      keywords = "presets duration buttons quick lock custom minutes hours",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "face_unlock_guard",
      title = "Disable Face Unlock While Locked",
      locationLabel = "Advanced Settings",
      description = "Stop Face Unlock auto-skipping on the lock screen during locks",
      keywords = "face unlock biometric guard keyguard device admin",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "guard_android_settings",
      title = "Guard Android Settings During Lock",
      locationLabel = "Advanced Settings",
      description = "Strictly block Android System Settings while a lock is active",
      keywords = "guard system settings block tamper",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "pre_lock_delay",
      title = "Pre-Lock Countdown Delay",
      locationLabel = "Preferences",
      description = "Set grace countdown before Lock Now starts (0s–30s)",
      keywords = "delay grace countdown cancel seconds",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "warn_zero_allowed",
      title = "Warn on Zero Allowed Apps",
      locationLabel = "Preferences",
      description = "Confirm before locking when 0 user-selected apps are set",
      keywords = "zero allowed warning popup dialog confirm",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "extend_active_lock",
      title = "Extend Active Lock & Phone Unlock Requirement",
      locationLabel = "Preferences",
      description = "Allow adding +15m/+30m/+1h to active locks and require phone unlocked by default",
      keywords = "extend add time active lock unlocked keyguard security",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "strict_no_cancel",
      title = "Strict No-Cancel Lock Option",
      locationLabel = "Preferences",
      description = "Show toggle on Lock Now so a session cannot be cancelled until finished",
      keywords = "strict no cancel commitment lock timer irreversible",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "allowlist_enforcement_action",
      title = "Default Action Outside Allowed Apps",
      locationLabel = "Preferences",
      description = "Choose Lock Phone Screen (default), Open Allowed Drawer, or Locked Popup + Drawer",
      keywords = "allowlist action drawer redirect popup locked screen",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "daily_launch_limits",
      title = "Daily App Launch Limits",
      locationLabel = "Preferences",
      description = "Off by default — enable per-list daily app open caps and session timers",
      keywords = "daily launch limit opens count budget cap",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "auto_block_new_installs",
      title = "Auto-Block Newly Installed Apps",
      locationLabel = "Preferences",
      description = "Off by default — quarantine or add new Play Store/APK installs mid-lock",
      keywords = "new install play store apk quarantine auto block workaround",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "app_open_biometric",
      title = "App-Open Biometric / Device PIN Lock",
      locationLabel = "Preferences",
      description = "Off by default — require fingerprint, face, or PIN when opening Allagí",
      keywords = "biometric fingerprint face pin app lock privacy timeout",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "haptic_feedback",
      title = "Haptic Feedback & Focus Chimes",
      locationLabel = "Preferences",
      description = "Configure vibration intensity and subtle focus start/end chimes",
      keywords = "haptic vibration chime sound focus bells",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "lock_event_log_limit",
      title = "Lock Event Log History Cap",
      locationLabel = "Preferences",
      description = "Rolling 10 sessions by default, or raise to 25 / 50 / 100 / Unlimited",
      keywords = "event log cap rolling 10 history sessions retention",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "schedule_auto_lock",
      title = "Lock at Schedule Start",
      locationLabel = "Advanced Settings",
      description = "Immediately lock the screen when a scheduled window begins",
      keywords = "schedule start auto lock immediate",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "delay_schedule_lock_until_close",
      title = "Wait to Lock Until App Closes",
      locationLabel = "Preferences",
      description = "Delay locking until you close Allagí when activating an active schedule",
      keywords = "delay schedule lock wait close exit app active defer",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "require_password_disable_active_schedule",
      title = "Require Password to Disable Active Schedules",
      locationLabel = "Advanced Settings",
      description = "Require your deactivation password before turning off running schedules in Allagí",
      keywords = "password active schedule disable turn off protection",
      icon = Icons.Filled.Key,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "blocklist_block_action",
      title = "Specific App Blocking Behavior",
      locationLabel = "Advanced Settings",
      description = "Close blocked apps in the background with a Fullscreen Popup (default) or Return to Home Screen",
      keywords = "blocklist blocked app popup fullscreen return home screen kill close background recents",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "blocked_popup_early_deactivate",
      title = "Blocked Screen Early Deactivation (No Password)",
      locationLabel = "Advanced Settings",
      description = "Show or hide Hold-to-Deactivate on the blocked app popup when no password is set",
      keywords = "blocked popup deactivate early hold button unprotected password",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "time_format",
      title = "Time Format (Phone / 12h / 24h Military)",
      locationLabel = "Preferences",
      description = "Use your phone's default clock format, 12-hour AM/PM, or 24-hour Military time",
      keywords = "time format military 24 hour 12 hour am pm clock phone setting",
      icon = Icons.Filled.Tune,
      destination = SettingsSearchDestination.PREFERENCES,
    ),
    SettingsSearchEntry(
      id = "notification_mute",
      title = "Notification Muting & DND Sync",
      locationLabel = "Advanced Settings",
      description = "Sync Do Not Disturb or snooze notifications so they pop up natively when the lock ends",
      keywords = "notification mute dnd do not disturb snooze silence popup after",
      icon = Icons.Filled.NotificationsPaused,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "daily_budget_reset",
      title = "Daily App Budget Reset Hour",
      locationLabel = "Advanced Settings",
      description = "Set the clock hour when daily app time budgets and launch limits reset",
      keywords = "daily budget reset hour midnight rollover time",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "lock_engine",
      title = "Device Admin Lock & Cooldown Timing",
      locationLabel = "Advanced Settings",
      description = "Prefer DevicePolicyManager lockNow() and configure lock event cooldown",
      keywords = "device admin cooldown locknow timing engine",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "external_automation",
      title = "Tasker & External Intent Control",
      locationLabel = "Advanced Settings",
      description = "Allow Tasker or MacroDroid broadcasts with an optional shared secret",
      keywords = "tasker macrodroid automation broadcast intent script",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "content_filters",
      title = "Short-Form Feeds & Web Filters",
      locationLabel = "Advanced Settings → Content Filters",
      description = "Block YouTube Shorts, IG/FB Reels, TikTok, websites & keyword URLs offline",
      keywords = "shorts reels tiktok spotlight feed website url domain keyword filter block",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.CONTENT_FILTERS,
    ),
    SettingsSearchEntry(
      id = "context_triggers",
      title = "Automated Context Triggers",
      locationLabel = "Advanced Settings → Context Triggers",
      description = "Trigger focus locks via Wi-Fi networks, GPS zones, NFC chips, QR codes & bedtime charging",
      keywords = "wifi ssid gps geofence location nfc qr code charging bedtime trigger auto lock",
      icon = Icons.Filled.SettingsSuggest,
      destination = SettingsSearchDestination.CONTEXT_TRIGGERS,
    ),
    SettingsSearchEntry(
      id = "security_audit",
      title = "Security & Tamper Audit",
      locationLabel = "Advanced Settings → Security Audit",
      description = "Inspect failed password tries, clock jumps, quarantined new installs & guard checks",
      keywords = "security audit tamper clock jump failed password quarantine diagnostics",
      icon = Icons.Filled.Security,
      destination = SettingsSearchDestination.SECURITY_AUDIT,
    ),
    SettingsSearchEntry(
      id = "partner_nfc_qr",
      title = "Partner NFC Chip & QR Code Binding",
      locationLabel = "Accountability Lock",
      description = "Bind an NFC tag or QR key so your accountability partner can unlock without typing",
      keywords = "partner nfc qr code accountability unlock chip scan bind",
      icon = Icons.Filled.AdminPanelSettings,
      destination = SettingsSearchDestination.ACCOUNTABILITY,
    ),
    SettingsSearchEntry(
      id = "lock_event_log",
      title = "Lock Event Log & CSV Export",
      locationLabel = "Advanced Settings",
      description = "Inspect recent sessions, filter events & export Lock Event Log as CSV",
      keywords = "lock event log history trigger forensic csv export sessions",
      icon = Icons.Filled.History,
      destination = SettingsSearchDestination.ADVANCED,
    ),
    SettingsSearchEntry(
      id = "floating_drawer_button",
      title = "Floating Drawer Button",
      locationLabel = "Cosmetics",
      description = "Show a draggable floating Allowed Apps button during allowlist locks (off by default)",
      keywords = "floating button bubble overlay drawer access drag close",
      icon = Icons.Filled.Palette,
      destination = SettingsSearchDestination.COSMETICS,
    ),
    SettingsSearchEntry(
      id = "drawer_header_options",
      title = "Drawer Header HUD & Speed Dial",
      locationLabel = "Cosmetics",
      description = "Show live clock, battery %, countdown, flashlight toggle & pinned dial numbers",
      keywords = "drawer header clock battery torch flashlight countdown speed dial numbers",
      icon = Icons.Filled.Palette,
      destination = SettingsSearchDestination.COSMETICS,
    ),
    SettingsSearchEntry(
      id = "drawer_layout",
      title = "Notification Drawer Layout & Folders",
      locationLabel = "Cosmetics",
      description = "Create folders, reorder, hide apps, add/remove apps & customize drawer profiles",
      keywords = "drawer folders hidden apps unhide sort custom most used alphabetical layout",
      icon = Icons.Filled.Palette,
      destination = SettingsSearchDestination.DRAWER_LAYOUT,
    ),
    SettingsSearchEntry(
      id = "app_theme",
      title = "App Theme (Sith, Warm, Custom Palette & More)",
      locationLabel = "Cosmetics",
      description = "Switch between 6 themes including Sith, Warm, and Custom color palette, or follow system",
      keywords = "theme dark light warm bedtime red black sith crimson custom palette color picker auto switch colors",
      icon = Icons.Filled.Palette,
      destination = SettingsSearchDestination.COSMETICS,
    ),
    SettingsSearchEntry(
      id = "themed_app_icon",
      title = "Custom Icons",
      locationLabel = "Cosmetics",
      description = "Tap the preview icon to pick any of 22 bundled icon colors or auto-match your active theme",
      keywords = "app icon launcher icon home screen icon themed icon badge color match custom icon custom icons",
      icon = Icons.Filled.Palette,
      destination = SettingsSearchDestination.COSMETICS,
    ),
    SettingsSearchEntry(
      id = "quick_tile_widgets",
      title = "Quick Settings Tile & 5 Home Widgets",
      locationLabel = "Cosmetics",
      description = "Add the Quick Tile and 1×1, 3×1, 2×2 Status, 4×1 Presets & 2×2 Streak widgets",
      keywords = "quick tile widget 1x1 3x1 2x2 4x1 status streak presets home screen shortcut",
      icon = Icons.Filled.Palette,
      destination = SettingsSearchDestination.COSMETICS,
    ),
    SettingsSearchEntry(
      id = "card_density",
      title = "Compact Card Density",
      locationLabel = "Cosmetics",
      description = "Tighten vertical padding on Schedule and List cards",
      keywords = "compact density spacing slim cards cosmetics",
      icon = Icons.Filled.Palette,
      destination = SettingsSearchDestination.COSMETICS,
    ),
    SettingsSearchEntry(
      id = "blocked_popup_customization",
      title = "Custom Blocked Screen Message & Counter",
      locationLabel = "Cosmetics",
      description = "Customize the blocked overlay headline, message, and today's attempt counter",
      keywords = "blocked message popup custom headline motivational quote attempts counter",
      icon = Icons.Filled.Palette,
      destination = SettingsSearchDestination.COSMETICS,
    ),
    SettingsSearchEntry(
      id = "backup_restore",
      title = "Backup & Restore (JSON)",
      locationLabel = "Settings",
      description = "Export or import schedules, app lists, folders, stats & settings",
      keywords = "backup export import json file restore",
      icon = Icons.Filled.Backup,
      destination = SettingsSearchDestination.BACKUP_SECTION,
    ),
    SettingsSearchEntry(
      id = "device_setup",
      title = "Device Setup & Permissions",
      locationLabel = "Device Setup",
      description = "Accessibility, Device Admin, Notifications, DND, Location, Camera & Usage Access",
      keywords = "setup permissions accessibility device admin notifications dnd usage stats battery alarms",
      icon = Icons.Filled.Build,
      destination = SettingsSearchDestination.SETUP,
    ),
    SettingsSearchEntry(
      id = "changelog",
      title = "Change Log",
      locationLabel = "Updates & Guide",
      description = "View recent updates and release notes",
      keywords = "changelog updates what is new release notes history",
      icon = Icons.Filled.History,
      destination = SettingsSearchDestination.CHANGELOG,
    ),
    SettingsSearchEntry(
      id = "app_wiki",
      title = "App Wiki & Feature Guide",
      locationLabel = "Updates & Guide",
      description = "Detailed offline manual with how-to steps, tips, FAQ & direct setting links",
      keywords = "wiki guide manual help tutorial documentation faq troubleshooting how to reference",
      icon = Icons.Filled.MenuBook,
      destination = SettingsSearchDestination.WIKI,
    ),
    SettingsSearchEntry(
      id = "privacy_policy",
      title = "Privacy Policy & Permission Disclosures",
      locationLabel = "Privacy & Legal",
      description = "100% offline processing, zero tracking, Accessibility & Usage disclosures",
      keywords = "privacy policy data collection offline accessibility usage stats permissions disclosure",
      icon = Icons.Filled.PrivacyTip,
      destination = SettingsSearchDestination.PRIVACY_POLICY,
    ),
    SettingsSearchEntry(
      id = "terms_of_use",
      title = "Terms of Use & Legal Info",
      locationLabel = "Privacy & Legal",
      description = "Self-lock safety notice, emergency dialer rules & version details",
      keywords = "terms of use conditions legal safety disclaimer license version about",
      icon = Icons.Filled.PrivacyTip,
      destination = SettingsSearchDestination.PRIVACY_POLICY,
    ),
  )

@Composable
fun SettingsScreen(
  uiState: VaultLockUiState,
  onOpenPreferences: (String?) -> Unit = {},
  onOpenCosmetics: (String?) -> Unit,
  onOpenDrawerOrganizer: (Long?, String?) -> Unit,
  onOpenAdvancedSettings: (String?) -> Unit,
  onOpenBlockedSettingsPages: () -> Unit = {},
  onOpenAccountabilitySettings: (String?) -> Unit = {},
  onOpenContentFilters: () -> Unit = {},
  onOpenContextTriggers: () -> Unit = {},
  onOpenSecurityAudit: () -> Unit = {},
  onExportBackup: (Uri) -> Unit,
  onImportBackup: (Uri) -> Unit,
  onVerifyAndImportBackup: (Uri, String?, (String?) -> Unit) -> Unit = { uri, _, cb ->
    onImportBackup(uri)
    cb(null)
  },
  onShowMessage: (String) -> Unit,
  onOpenSetup: () -> Unit,
  onOpenChangelog: () -> Unit,
  onOpenPrivacyPolicy: () -> Unit,
  onOpenWiki: () -> Unit,
  initialHighlightCardKey: String? = null,
  onConsumeInitialHighlight: () -> Unit = {},
  scrollResetToken: Int = 0,
  modifier: Modifier = Modifier,
) {
  val isAnyLockActive = uiState.activeLockState.isAnyLockActive
  val hasPassword = uiState.preferences.hasDeactivationPassword
  val isAccountabilityActive = AccountabilityLockPolicy.isAccountabilityActive(uiState.preferences)
  val allowEmergency = uiState.preferences.allowEmergencyAndKeyboards
  val allowExtendedDuration = uiState.preferences.allowExtendedLockDuration
  val preLockDelaySeconds = uiState.preferences.preLockDelaySeconds
  val canEnforceLock = uiState.systemStatus.canEnforceLock
  val folderCount = uiState.drawerFolders.size
  val activeThemeLabel =
    if (uiState.preferences.followSystemTheme) "Auto"
    else uiState.preferences.appTheme.displayLabel

  var isSearchOpen by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var highlightedCardKey by remember { mutableStateOf<String?>(null) }
  val searchFocusRequester = remember { FocusRequester() }
  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  var lastAppliedResetToken by rememberSaveable { mutableStateOf(scrollResetToken) }

  LaunchedEffect(scrollResetToken) {
    if (scrollResetToken != lastAppliedResetToken) {
      lastAppliedResetToken = scrollResetToken
      if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
        listState.scrollToItem(0)
      }
    }
  }

  LaunchedEffect(highlightedCardKey) {
    if (highlightedCardKey != null) {
      delay(1600L)
      highlightedCardKey = null
    }
  }

  LaunchedEffect(isSearchOpen) {
    if (isSearchOpen) {
      runCatching { searchFocusRequester.requestFocus() }
    }
  }

  LaunchedEffect(initialHighlightCardKey) {
    if (!initialHighlightCardKey.isNullOrBlank()) {
      isSearchOpen = false
      searchQuery = ""
      delay(60L)
      val targetIndex =
        when (initialHighlightCardKey) {
          "backup_card" -> if (canEnforceLock) 3 else 4
          "changelog_card" -> 5
          else -> 0
        }
      listState.animateScrollToItem(targetIndex)
      highlightedCardKey = initialHighlightCardKey
      onConsumeInitialHighlight()
    }
  }

  val searchTokens = remember(searchQuery) { SearchMatchEngine.tokenize(searchQuery) }
  val filteredSearchEntries =
    remember(searchTokens) {
      if (searchTokens.isEmpty()) {
        emptyList()
      } else {
        SETTINGS_SEARCH_INDEX.filter { entry ->
          val haystack =
            "${entry.title} ${entry.locationLabel} ${entry.description} ${entry.keywords}".lowercase()
          searchTokens.all { haystack.contains(it) }
        }
      }
    }

  val searchMatches =
    remember(filteredSearchEntries, searchQuery) {
      SearchMatchEngine.indexMatches(
        items = filteredSearchEntries,
        query = searchQuery,
        itemKey = { it.id },
        itemFields = { entry ->
          listOf(
            "title" to entry.title,
            "description" to entry.description,
            "location" to "In ${entry.locationLabel}",
          )
        },
        includeFallbackWhenNoFieldMatches = true,
      )
    }

  var activeMatchIndex by remember { mutableIntStateOf(-1) }
  var immediateScrollToken by remember { mutableIntStateOf(0) }
  var lastScrolledQuery by remember { mutableStateOf("") }

  LaunchedEffect(searchQuery, searchMatches.size) {
    activeMatchIndex = if (searchMatches.isEmpty()) -1 else 0
  }

  LaunchedEffect(isSearchOpen, searchQuery, searchMatches) {
    if (!isSearchOpen || searchQuery.isBlank() || searchMatches.isEmpty()) {
      lastScrolledQuery = searchQuery
      return@LaunchedEffect
    }
    if (searchQuery != lastScrolledQuery) {
      delay(120L)
      lastScrolledQuery = searchQuery
      listState.animateScrollToItem(searchMatches[0].itemListIndex)
    }
  }

  LaunchedEffect(immediateScrollToken) {
    if (immediateScrollToken == 0) return@LaunchedEffect
    val target = searchMatches.getOrNull(activeMatchIndex) ?: return@LaunchedEffect
    listState.animateScrollToItem(target.itemListIndex)
  }

  val stepMatch: (Int) -> Unit = { delta ->
    if (searchMatches.isNotEmpty()) {
      activeMatchIndex = SearchMatchEngine.stepIndex(activeMatchIndex, searchMatches.size, delta)
      immediateScrollToken++
    }
  }

  val activeMatch = searchMatches.getOrNull(activeMatchIndex)
  val highlightColors = rememberSearchHighlightColors()

  BackHandler(enabled = isSearchOpen) {
    isSearchOpen = false
    searchQuery = ""
    activeMatchIndex = -1
  }

  val exportBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        onExportBackup(uri)
      }
    }

  var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
  var importPasswordError by remember { mutableStateOf<String?>(null) }
  var isVerifyingImport by remember { mutableStateOf(false) }

  val importBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        if (AccountabilityLockPolicy.requiresAccountabilityForBackupImport(uiState.preferences)) {
          importPasswordError = null
          pendingImportUri = uri
        } else {
          onImportBackup(uri)
        }
      }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      // Pinned top header + expandable search bar so ▲/▼ arrows stay reachable while scrolling
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Top,
        ) {
          Column(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "App Settings",
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Preferences, cosmetics, security rules, backups, and permissions.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = {
              if (isSearchOpen) {
                isSearchOpen = false
                searchQuery = ""
                activeMatchIndex = -1
              } else {
                isSearchOpen = true
              }
            },
            modifier = Modifier.testTag("settings_search_toggle_button"),
          ) {
            Icon(
              imageVector = if (isSearchOpen) Icons.Filled.Close else Icons.Filled.Search,
              contentDescription = if (isSearchOpen) "Close settings search" else "Search settings",
              tint =
                if (isSearchOpen) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        AnimatedVisibility(
          visible = isSearchOpen,
          enter =
            expandVertically(
              animationSpec = tween(220, easing = FastOutSlowInEasing),
              expandFrom = Alignment.Top,
              clip = true,
            ) + fadeIn(tween(170)),
          exit =
            shrinkVertically(
              animationSpec = tween(190, easing = FastOutSlowInEasing),
              shrinkTowards = Alignment.Top,
              clip = true,
            ) + fadeOut(tween(130)),
        ) {
          UnifiedSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search settings",
            matchCount = searchMatches.size,
            activeMatchIndex = activeMatchIndex,
            secondaryStatusLabel =
              if (filteredSearchEntries.isNotEmpty()) {
                "${filteredSearchEntries.size} ${if (filteredSearchEntries.size == 1) "setting" else "settings"}"
              } else {
                null
              },
            onPreviousMatch = { stepMatch(-1) },
            onNextMatch = { stepMatch(+1) },
            focusRequester = searchFocusRequester,
            inputTestTag = "settings_search_input",
            clearTestTag = "settings_search_clear_button",
            prevTestTag = "settings_search_prev_button",
            nextTestTag = "settings_search_next_button",
            countTestTag = "settings_search_match_count",
          )
        }
      }

      if (isSearchOpen || listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
      }

      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
      if (isSearchOpen && searchQuery.isNotBlank()) {
        if (filteredSearchEntries.isEmpty()) {
          item(key = "search_empty", contentType = "search_empty") {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "No settings match \"${searchQuery.trim()}\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(filteredSearchEntries, key = { "search_${it.id}" }) { entry ->
            val locationText = "In ${entry.locationLabel}"
            SettingsNavigationCard(
              icon = entry.icon,
              iconTint = MaterialTheme.colorScheme.primary,
              title = entry.title,
              subtitle = entry.description,
              summary = locationText,
              highlightedTitle =
                buildHighlightedText(
                  text = entry.title,
                  tokens = searchTokens,
                  colors = highlightColors,
                  activeRange = activeRangeForField(activeMatch, entry.id, "title"),
                ),
              highlightedSubtitle =
                buildHighlightedText(
                  text = entry.description,
                  tokens = searchTokens,
                  colors = highlightColors,
                  activeRange = activeRangeForField(activeMatch, entry.id, "description"),
                ),
              highlightedSummary =
                buildHighlightedText(
                  text = locationText,
                  tokens = searchTokens,
                  colors = highlightColors,
                  activeRange = activeRangeForField(activeMatch, entry.id, "location"),
                ),
              isActiveMatch = activeMatch?.itemKey == entry.id,
              testTag = "settings_search_result_${entry.id}",
              onClick = {
                when (entry.destination) {
                  SettingsSearchDestination.PREFERENCES -> onOpenPreferences(entry.id)
                  SettingsSearchDestination.COSMETICS -> onOpenCosmetics(entry.id)
                  SettingsSearchDestination.DRAWER_LAYOUT -> onOpenDrawerOrganizer(null, entry.id)
                  SettingsSearchDestination.ADVANCED -> onOpenAdvancedSettings(entry.id)
                  SettingsSearchDestination.BLOCKED_SETTINGS_PAGES -> onOpenBlockedSettingsPages()
                  SettingsSearchDestination.ACCOUNTABILITY ->
                    if (uiState.preferences.accountabilityLockEnabled) {
                      onOpenAccountabilitySettings(entry.id)
                    } else {
                      onOpenAdvancedSettings("accountability_lock")
                    }
                  SettingsSearchDestination.CONTENT_FILTERS -> onOpenContentFilters()
                  SettingsSearchDestination.CONTEXT_TRIGGERS -> onOpenContextTriggers()
                  SettingsSearchDestination.SECURITY_AUDIT -> onOpenSecurityAudit()
                  SettingsSearchDestination.SETUP -> onOpenSetup()
                  SettingsSearchDestination.CHANGELOG -> onOpenChangelog()
                  SettingsSearchDestination.PRIVACY_POLICY -> onOpenPrivacyPolicy()
                  SettingsSearchDestination.WIKI -> onOpenWiki()
                  SettingsSearchDestination.BACKUP_SECTION -> {
                    isSearchOpen = false
                    searchQuery = ""
                    coroutineScope.launch {
                      delay(50L)
                      val idx = if (canEnforceLock) 3 else 4
                      listState.animateScrollToItem(idx)
                      highlightedCardKey = "backup_card"
                    }
                  }
                  SettingsSearchDestination.UPDATES_SECTION -> {
                    isSearchOpen = false
                    searchQuery = ""
                    coroutineScope.launch {
                      delay(50L)
                      listState.animateScrollToItem(5)
                      highlightedCardKey = "changelog_card"
                    }
                  }
                }
              },
              modifier = Modifier.animateItem(),
            )
          }
        }
      } else {
        if (!canEnforceLock) {
          item(key = "device_setup_card", contentType = "device_setup_card") {
            DeviceSetupCard(
              canEnforceLock = false,
              onOpenSetup = onOpenSetup,
              modifier = Modifier.animateItem(),
            )
          }
        }

        // 0. Preferences Navigation Button Card (Convenience, Presets, Limits, Chimes, Biometrics & Log Cap)
        item(key = "preferences_nav_card", contentType = "preferences_nav_card") {
          SettingsNavigationCard(
            icon = Icons.Filled.Tune,
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Preferences",
            subtitle = "Time format, quick presets, lock extensions, drawer defaults, chimes, biometrics & log cap",
            summary =
              buildString {
                append("${uiState.preferences.customDurationPresets.size} presets • ")
                append("Delay: ${if (preLockDelaySeconds == 0) "Off" else "${preLockDelaySeconds}s"} • ")
                append(uiState.preferences.allowlistEnforcementAction.displayLabel)
                if (uiState.preferences.appOpenBiometricLockEnabled) append(" • Bio Lock")
              },
            testTag = "open_preferences_settings_button",
            onClick = { onOpenPreferences(null) },
            modifier = Modifier.animateItem(),
          )
        }

        // 1. Cosmetics Navigation Button Card (Drawer Layout, Theme, Icons, Widgets & Blocked Screen)
        item(key = "cosmetics_nav_card", contentType = "cosmetics_nav_card") {
          SettingsNavigationCard(
            icon = Icons.Filled.Palette,
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Cosmetics",
            subtitle = "Themes, custom icons, drawer HUD, blocked screen style, Tile & 5 widgets",
            summary = "Theme: $activeThemeLabel • $folderCount ${if (folderCount == 1) "folder" else "folders"}${if (uiState.preferences.cardDensityCompact) " • Compact" else ""}",
            testTag = "open_cosmetics_settings_button",
            onClick = { onOpenCosmetics(null) },
            modifier = Modifier.animateItem(),
          )
        }

        // 2. Advanced Settings Navigation Button Card (Password, Accountability, Exemptions, DND, Filters & Security)
        item(key = "advanced_nav_card", contentType = "advanced_nav_card") {
          SettingsNavigationCard(
            icon = Icons.Filled.SettingsSuggest,
            iconTint =
              when {
                isAccountabilityActive -> MaterialTheme.colorScheme.error
                allowExtendedDuration || uiState.preferences.guardAndroidSettings ->
                  MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.primary
              },
            title = "Advanced Settings",
            subtitle =
              "Passwords, Accountability Lock, DND notification snoozing, web filters, triggers & audit",
            summary =
              buildString {
                if (isAccountabilityActive) {
                  val mode =
                    when {
                      AccountabilityLockPolicy.isAppLockActive(uiState.preferences) -> "App"
                      AccountabilityLockPolicy.isScheduleLockActive(uiState.preferences) -> "Schedule"
                      else -> "Armed"
                    }
                  append("Accountability: $mode • ")
                }
                append("Password: ${if (hasPassword) "On" else "Off"} • ")
                append("${if (allowExtendedDuration) "Up to 30d" else "24h cap"} • ")
                append("Exemptions: ${if (allowEmergency) "${uiState.alwaysAllowedPackages.size}" else "Off"}")
              },
            testTag = "open_advanced_settings_button",
            onClick = { onOpenAdvancedSettings(null) },
            modifier = Modifier.animateItem(),
          )
        }

        // 3. Backup & Restore Card
        item(key = "backup_card", contentType = "backup_card") {
          val backupBorderColor by
            animateColorAsState(
              targetValue =
                if (highlightedCardKey == "backup_card") MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
              animationSpec = tween(220),
              label = "backup_card_border",
            )
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border =
              BorderStroke(
                if (highlightedCardKey == "backup_card") 2.dp else 1.dp,
                backupBorderColor,
              ),
            modifier = Modifier.fillMaxWidth().animateItem(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Backup,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Backup & Restore",
                  style = MaterialTheme.typography.titleMedium,
                )
              }

              Text(
                text =
                  "Save all settings, schedules, allowlists, blocklists, drawer folders, and stats to a JSON file so you can restore anytime after reinstalling. Exported files never include passwords or Accountability Lock tags.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              AdaptiveButtonRow(
                first = { btnMod ->
                  FilledTonalButton(
                    onClick = {
                      val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                      exportBackupLauncher.launch("allagi-backup-$stamp.json")
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = btnMod.testTag("export_backup_button"),
                  ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    SingleLineFitText(text = "Export")
                  }
                },
                second = { btnMod ->
                  OutlinedButton(
                    onClick = {
                      if (isAnyLockActive) {
                        onShowMessage("End any active lock or schedule before importing a backup.")
                      } else {
                        importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                      }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = btnMod.testTag("import_backup_button"),
                  ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    SingleLineFitText(text = "Import")
                  }
                },
              )
            }
          }
        }

        // 4. Device Setup & Permissions Card (at normal position once completed)
        if (canEnforceLock) {
          item(key = "device_setup_card", contentType = "device_setup_card") {
            DeviceSetupCard(
              canEnforceLock = true,
              onOpenSetup = onOpenSetup,
              modifier = Modifier.animateItem(),
            )
          }
        }

        // 5. Change Log & Tutorial Card
        item(key = "changelog_card", contentType = "changelog_card") {
          val latest = ChangelogCatalog.entries.firstOrNull()
          val changelogBorderColor by
            animateColorAsState(
              targetValue =
                if (highlightedCardKey == "changelog_card") MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
              animationSpec = tween(220),
              label = "changelog_card_border",
            )
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border =
              BorderStroke(
                if (highlightedCardKey == "changelog_card") 2.dp else 1.dp,
                changelogBorderColor,
              ),
            modifier = Modifier.fillMaxWidth().animateItem(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = "Updates & Guide",
                    style = MaterialTheme.typography.titleMedium,
                  )
                }
                if (latest != null) {
                  StatusPill(
                    text = latest.versionLabel.uppercase(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }

              if (latest != null) {
                Text(
                  text = "Latest: ${latest.title}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              AdaptiveButtonRow(
                first = { btnMod ->
                  FilledTonalButton(
                    onClick = onOpenWiki,
                    shape = RoundedCornerShape(12.dp),
                    modifier = btnMod.testTag("open_wiki_button"),
                  ) {
                    Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    SingleLineFitText(text = "App Wiki")
                  }
                },
                second = { btnMod ->
                  OutlinedButton(
                    onClick = onOpenChangelog,
                    shape = RoundedCornerShape(12.dp),
                    modifier = btnMod.testTag("open_changelog_button"),
                  ) {
                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    SingleLineFitText(text = "Change Log")
                  }
                },
              )
            }
          }
        }
        // 6. Privacy Policy & Legal Card
        item(key = "privacy_legal_card", contentType = "privacy_legal_card") {
          SettingsNavigationCard(
            icon = Icons.Filled.PrivacyTip,
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "Privacy & Legal",
            subtitle = "Privacy Policy, Accessibility & permission disclosures, data deletion & Terms",
            summary = "100% offline • Zero ads, analytics, or external data sharing",
            testTag = "open_privacy_policy_button",
            onClick = onOpenPrivacyPolicy,
            modifier = Modifier.animateItem(),
          )
        }
      }

      item(key = "spacer", contentType = "spacer") { Spacer(Modifier.height(16.dp)) }
      }
    }
  }

  val targetImportUri = pendingImportUri
  if (targetImportUri != null) {
    VerifyPasswordDialog(
      title = "Import Backup",
      subtitle =
        "Accountability Lock is active. Enter your Accountability Password to restore settings and schedules from this backup file.",
      confirmLabel = "Verify & Import",
      isDestructive = true,
      isAccountabilityPassword = true,
      errorMessage = importPasswordError,
      isVerifying = isVerifyingImport,
      onDismiss = {
        pendingImportUri = null
        importPasswordError = null
      },
      onConfirm = { candidate ->
        isVerifyingImport = true
        onVerifyAndImportBackup(targetImportUri, candidate) { err ->
          isVerifyingImport = false
          if (err == null) {
            pendingImportUri = null
            importPasswordError = null
          } else {
            importPasswordError = err
          }
        }
      },
    )
  }
}

@Composable
private fun DeviceSetupCard(
  canEnforceLock: Boolean,
  onOpenSetup: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border =
      BorderStroke(
        1.dp,
        if (!canEnforceLock) MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Filled.Build,
            contentDescription = null,
            tint =
              if (canEnforceLock) MaterialTheme.colorScheme.secondary
              else MaterialTheme.colorScheme.error,
          )
          Text(
            text = "Device Setup & Permissions",
            style = MaterialTheme.typography.titleMedium,
          )
        }
        StatusPill(
          text = if (canEnforceLock) "READY" else "ACTION NEEDED",
          containerColor =
            if (canEnforceLock) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.errorContainer,
          contentColor =
            if (canEnforceLock) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onErrorContainer,
          dotColor =
            if (canEnforceLock) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.error,
        )
      }

      Text(
        text =
          if (canEnforceLock) {
            "Required locking permissions are active. Review Accessibility, Device Admin, Notifications, Usage Access, or Battery settings here anytime."
          } else {
            "Required system permissions are not complete yet. Open Setup to grant Accessibility access."
          },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      OutlinedButton(
        onClick = onOpenSetup,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_open_setup_button"),
      ) {
        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        SingleLineFitText(text = "Open Device Setup")
      }
    }
  }
}

@Composable
private fun SettingsNavigationCard(
  icon: ImageVector,
  iconTint: Color,
  title: String,
  subtitle: String,
  summary: String,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  highlightedTitle: AnnotatedString? = null,
  highlightedSubtitle: AnnotatedString? = null,
  highlightedSummary: AnnotatedString? = null,
  isActiveMatch: Boolean = false,
) {
  val borderColor by
    animateColorAsState(
      targetValue =
        if (isActiveMatch) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
      animationSpec = tween(180),
      label = "settings_nav_card_border",
    )
  Surface(
    onClick = onClick,
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(if (isActiveMatch) 1.5.dp else 1.dp, borderColor),
    modifier = modifier.fillMaxWidth().testTag(testTag),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
          )
          Text(
            text = highlightedTitle ?: AnnotatedString(title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = "Open $title",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Text(
        text = highlightedSubtitle ?: AnnotatedString(subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Text(
        text = highlightedSummary ?: AnnotatedString(summary),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}

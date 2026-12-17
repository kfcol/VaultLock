package com.example.domain

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.Immutable
import java.util.Locale

enum class SettingsPageCategory(val label: String) {
  USERS_AND_ACCOUNTS("Users & Profiles"),
  PRIVACY_AND_SECURITY("Privacy & Security"),
  SYSTEM_AND_DEVELOPER("System & Developer"),
  APPS_AND_PERMISSIONS("Apps & Permissions"),
  NETWORK_AND_BATTERY("Network & Battery"),
  ON_THIS_DEVICE("On This Device"),
  CUSTOM("Custom Pages"),
}

@Immutable
data class BlockedSettingsPageRule(
  val id: String,
  val title: String,
  val description: String,
  val category: SettingsPageCategory,
  val classNameHints: List<String> = emptyList(),
  val titleKeywords: List<String> = emptyList(),
  val bodyMarkerKeywords: List<String> = emptyList(),
  val isCustom: Boolean = false,
  val isDeviceDiscovered: Boolean = false,
  val enabled: Boolean = false,
  val isFeatured: Boolean = false,
)

data class StoredSettingsPageOverride(
  val id: String,
  val enabled: Boolean,
  val isCustom: Boolean = false,
  val title: String = "",
  val description: String = "",
  val category: SettingsPageCategory = SettingsPageCategory.CUSTOM,
  val classNameHints: List<String> = emptyList(),
  val titleKeywords: List<String> = emptyList(),
  val bodyMarkerKeywords: List<String> = emptyList(),
)

data class SettingsPageMatch(
  val rule: BlockedSettingsPageRule,
  val matchedReason: String,
)

object SettingsPageBlockerCatalog {

  const val MULTIPLE_USERS_RULE_ID = "users_and_profiles"

  val PRESET_SETTINGS_PAGES: List<BlockedSettingsPageRule> =
    listOf(
      BlockedSettingsPageRule(
        id = MULTIPLE_USERS_RULE_ID,
        title = "Multiple Users / Other Profiles",
        description =
          "Blocks Multiple Users, Guest, and Secondary User creation pages so no extra user or profile can be added.",
        category = SettingsPageCategory.USERS_AND_ACCOUNTS,
        classNameHints =
          listOf(
            "UserSettings",
            "UserDetailsSettings",
            "MultipleUsers",
            "MultiUser",
            "AddUserSettings",
            "UsersSettingsActivity",
          ),
        titleKeywords =
          listOf(
            "multiple users",
            "other users",
            "secondary users",
            "user profiles",
            "guest user",
            "manage users",
            "users",
          ),
        bodyMarkerKeywords =
          listOf(
            "add user",
            "add guest",
            "allow multiple users",
            "add user or profile",
            "switch to guest",
            "create new user",
            "remove user",
            "restart in guest mode",
          ),
        isFeatured = true,
      ),
      BlockedSettingsPageRule(
        id = "private_space_and_profiles",
        title = "Private Space, Work Profile & Dual Apps",
        description =
          "Blocks Private Space, Samsung Secure Folder, Xiaomi Second Space, and Dual/Cloned app profiles.",
        category = SettingsPageCategory.USERS_AND_ACCOUNTS,
        classNameHints =
          listOf(
            "PrivateSpace",
            "ManagedProfile",
            "WorkProfile",
            "DualApp",
            "AppCloner",
            "AppTwin",
            "SecondSpace",
            "SecureFolder",
          ),
        titleKeywords =
          listOf(
            "private space",
            "secure folder",
            "second space",
            "work profile",
            "dual apps",
            "app cloner",
            "app twin",
            "parallel apps",
          ),
        bodyMarkerKeywords =
          listOf(
            "set up private space",
            "create private space",
            "turn on second space",
            "delete private space",
          ),
      ),
      BlockedSettingsPageRule(
        id = "accounts_and_add_account",
        title = "Accounts & Add Account",
        description =
          "Blocks Passwords & Accounts pages and adding new Google or device accounts.",
        category = SettingsPageCategory.USERS_AND_ACCOUNTS,
        classNameHints =
          listOf(
            "AccountDashboard",
            "AccountSettings",
            "ManageAccounts",
            "AddAccountSettings",
            "ChooseAccountActivity",
          ),
        titleKeywords =
          listOf(
            "passwords & accounts",
            "passwords, passkeys & accounts",
            "accounts",
            "manage accounts",
            "add account",
          ),
        bodyMarkerKeywords =
          listOf(
            "add account",
            "automatically sync app data",
            "accounts for owner",
          ),
      ),
      BlockedSettingsPageRule(
        id = "developer_options",
        title = "Developer Options",
        description = "Blocks USB debugging, OEM unlocking, and developer override settings.",
        category = SettingsPageCategory.SYSTEM_AND_DEVELOPER,
        classNameHints = listOf("DevelopmentSettingsDashboard", "DevelopmentSettings"),
        titleKeywords = listOf("developer options"),
        bodyMarkerKeywords =
          listOf("usb debugging", "oem unlocking", "stay awake", "running services"),
      ),
      BlockedSettingsPageRule(
        id = "device_admin_apps",
        title = "Device Admin Apps",
        description = "Blocks Device Administrator lists where protections could be deactivated.",
        category = SettingsPageCategory.PRIVACY_AND_SECURITY,
        classNameHints = listOf("DeviceAdminSettings", "DeviceAdminAdd"),
        titleKeywords =
          listOf("device admin apps", "device administrators", "phone administrators"),
        bodyMarkerKeywords =
          listOf("deactivate this device admin", "activate this device admin app"),
      ),
      BlockedSettingsPageRule(
        id = "accessibility_settings",
        title = "Accessibility Settings",
        description =
          "Blocks Android Accessibility Settings to prevent pausing Allagí's enforcement service.",
        category = SettingsPageCategory.PRIVACY_AND_SECURITY,
        classNameHints =
          listOf("AccessibilitySettings", "ToggleAccessibilityServicePreferenceFragment"),
        titleKeywords = listOf("accessibility"),
        bodyMarkerKeywords =
          listOf("accessibility shortcut", "downloaded apps", "downloaded services"),
      ),
      BlockedSettingsPageRule(
        id = "date_and_time",
        title = "Date & Time",
        description = "Blocks changing the system clock, date, or time zone manually.",
        category = SettingsPageCategory.SYSTEM_AND_DEVELOPER,
        classNameHints = listOf("DateTimeSettings", "ZonePicker"),
        titleKeywords = listOf("date & time", "date and time"),
        bodyMarkerKeywords =
          listOf(
            "set time automatically",
            "use network-provided time",
            "automatic date and time",
          ),
      ),
      BlockedSettingsPageRule(
        id = "reset_and_factory_reset",
        title = "Reset Options & Factory Reset",
        description = "Blocks Reset Options, Erase All Data, and App Preference Reset pages.",
        category = SettingsPageCategory.SYSTEM_AND_DEVELOPER,
        classNameHints = listOf("ResetDashboard", "MasterClear", "FactoryReset"),
        titleKeywords = listOf("reset options", "factory data reset", "erase all data"),
        bodyMarkerKeywords =
          listOf(
            "erase all data (factory reset)",
            "reset app preferences",
            "reset wi-fi, mobile & bluetooth",
          ),
      ),
      BlockedSettingsPageRule(
        id = "app_info_and_force_stop",
        title = "App Info & Force Stop",
        description = "Blocks App Info detail screens containing Force Stop, Uninstall, and Clear Data.",
        category = SettingsPageCategory.APPS_AND_PERMISSIONS,
        classNameHints = listOf("InstalledAppDetails", "AppInfoDashboard"),
        titleKeywords = listOf("app info", "application info"),
        bodyMarkerKeywords = listOf("force stop", "clear storage", "clear data"),
      ),
      BlockedSettingsPageRule(
        id = "special_app_access",
        title = "Special App Access (Overlay, Usage, Alarms)",
        description =
          "Blocks Display Over Other Apps, Usage Access, and Alarms & Reminders permission pages.",
        category = SettingsPageCategory.APPS_AND_PERMISSIONS,
        classNameHints =
          listOf(
            "SpecialAccessSettings",
            "DrawOverlayDetails",
            "UsageAccessDetails",
            "AlarmsAndReminders",
          ),
        titleKeywords =
          listOf(
            "special app access",
            "display over other apps",
            "appear on top",
            "usage data access",
            "alarms & reminders",
          ),
        bodyMarkerKeywords =
          listOf(
            "allow display over other apps",
            "permit usage access",
            "allow setting alarms and reminders",
          ),
      ),
      BlockedSettingsPageRule(
        id = "security_and_biometrics",
        title = "Security, Screen Lock & Biometrics",
        description =
          "Blocks changing the device PIN/password, adding fingerprints, or adding face unlock.",
        category = SettingsPageCategory.PRIVACY_AND_SECURITY,
        classNameHints =
          listOf(
            "SecurityDashboard",
            "ChooseLockGeneric",
            "FingerprintSettings",
            "FaceSettings",
            "BiometricSettings",
          ),
        titleKeywords =
          listOf(
            "security & privacy",
            "screen lock",
            "face & fingerprint unlock",
            "biometrics and security",
          ),
        bodyMarkerKeywords =
          listOf("add fingerprint", "face unlock", "change screen lock"),
      ),
      BlockedSettingsPageRule(
        id = "notifications_and_dnd_access",
        title = "Notification & Do Not Disturb Access",
        description = "Blocks Notification Access and Do Not Disturb Access system permission pages.",
        category = SettingsPageCategory.PRIVACY_AND_SECURITY,
        classNameHints =
          listOf(
            "NotificationAccessSettings",
            "ZenAccessSettings",
            "ConfigureNotificationSettings",
          ),
        titleKeywords =
          listOf(
            "device & app notifications",
            "notification access",
            "do not disturb access",
          ),
        bodyMarkerKeywords =
          listOf("allow notification access", "allow do not disturb access"),
      ),
      BlockedSettingsPageRule(
        id = "vpn_and_private_dns",
        title = "VPN & Private DNS",
        description = "Blocks VPN configuration and Private DNS hostname screens.",
        category = SettingsPageCategory.NETWORK_AND_BATTERY,
        classNameHints = listOf("VpnSettings", "PrivateDnsSettings"),
        titleKeywords = listOf("vpn", "private dns"),
        bodyMarkerKeywords = listOf("private dns provider hostname", "add vpn profile"),
      ),
      BlockedSettingsPageRule(
        id = "battery_optimization",
        title = "Battery Optimization & Background Limits",
        description = "Blocks App Battery Usage and Unrestricted Battery Optimization screens.",
        category = SettingsPageCategory.NETWORK_AND_BATTERY,
        classNameHints =
          listOf("HighPowerApplications", "AppBatteryUsage", "PowerUsageSummary"),
        titleKeywords =
          listOf("battery usage", "app battery usage", "battery optimization"),
        bodyMarkerKeywords =
          listOf("allow background usage", "not optimized", "battery optimization"),
      ),
    )

  fun mergeWithOverrides(
    presets: List<BlockedSettingsPageRule>,
    discovered: List<BlockedSettingsPageRule>,
    overrides: List<StoredSettingsPageOverride>,
  ): List<BlockedSettingsPageRule> {
    val overrideById = overrides.associateBy { it.id }
    val seenIds = HashSet<String>()
    val merged = ArrayList<BlockedSettingsPageRule>(presets.size + discovered.size + overrides.size)

    for (preset in presets) {
      seenIds.add(preset.id)
      val ov = overrideById[preset.id]
      merged.add(
        if (ov != null) preset.copy(enabled = ov.enabled) else preset
      )
    }

    for (deviceRule in discovered) {
      if (deviceRule.id in seenIds) continue
      seenIds.add(deviceRule.id)
      val ov = overrideById[deviceRule.id]
      merged.add(
        if (ov != null) deviceRule.copy(enabled = ov.enabled) else deviceRule
      )
    }

    for (ov in overrides) {
      if (ov.isCustom && ov.id !in seenIds) {
        seenIds.add(ov.id)
        merged.add(
          BlockedSettingsPageRule(
            id = ov.id,
            title = ov.title.ifBlank { "Custom Settings Page" },
            description =
              ov.description.ifBlank {
                "Matches page title or markers: ${(ov.titleKeywords + ov.classNameHints).joinToString(", ")}"
              },
            category = SettingsPageCategory.CUSTOM,
            classNameHints = ov.classNameHints,
            titleKeywords = ov.titleKeywords,
            bodyMarkerKeywords = ov.bodyMarkerKeywords,
            isCustom = true,
            enabled = ov.enabled,
          )
        )
      }
    }

    return merged
  }

  private val SETTINGS_PROBE_ACTIONS: List<Pair<String, String>> =
    listOf(
      "android.settings.USER_SETTINGS" to "Multiple Users",
      Settings.ACTION_SECURITY_SETTINGS to "Security",
      Settings.ACTION_PRIVACY_SETTINGS to "Privacy",
      Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS to "Developer Options",
      Settings.ACTION_ACCESSIBILITY_SETTINGS to "Accessibility",
      Settings.ACTION_DATE_SETTINGS to "Date & Time",
      Settings.ACTION_SYNC_SETTINGS to "Accounts & Sync",
      Settings.ACTION_ADD_ACCOUNT to "Add Account",
      Settings.ACTION_DISPLAY_SETTINGS to "Display",
      Settings.ACTION_SOUND_SETTINGS to "Sound & Vibration",
      Settings.ACTION_NETWORK_OPERATOR_SETTINGS to "Network & Internet",
      Settings.ACTION_WIFI_SETTINGS to "Wi-Fi",
      Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth",
      Settings.ACTION_BATTERY_SAVER_SETTINGS to "Battery Saver",
      Settings.ACTION_INTERNAL_STORAGE_SETTINGS to "Storage",
      Settings.ACTION_LOCALE_SETTINGS to "Languages",
      Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS to "All Apps",
      Settings.ACTION_USAGE_ACCESS_SETTINGS to "Usage Access",
      Settings.ACTION_MANAGE_OVERLAY_PERMISSION to "Display Over Other Apps",
      Settings.ACTION_VPN_SETTINGS to "VPN",
      Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS to "Do Not Disturb Access",
      Settings.ACTION_BIOMETRIC_ENROLL to "Biometric Enroll",
    )

  private val EXCLUDED_DISCOVERED_CLASSES =
    setOf(
      "Settings",
      "SettingsHomepageActivity",
      "SubSettings",
      "SettingsActivity",
      "FallbackHome",
      "TrampolineActivity",
      "DeepLinkHomepageActivity",
      "SettingsSearchActivity",
    )

  /**
   * Discovers real Settings activities exported on this device so users can browse and block
   * OEM-specific screens alongside the cross-OEM presets.
   */
  fun discoverDeviceSettingsPages(
    context: Context,
    existingPresets: List<BlockedSettingsPageRule> = PRESET_SETTINGS_PAGES,
  ): List<BlockedSettingsPageRule> {
    val pm = context.packageManager
    val presetClassHints =
      existingPresets.flatMap { it.classNameHints }.map { it.lowercase(Locale.ROOT) }.toSet()
    val presetTitles = existingPresets.map { it.title.lowercase(Locale.ROOT) }.toSet()
    val found = LinkedHashMap<String, BlockedSettingsPageRule>()

    fun recordCandidate(simpleClassName: String, rawLabel: String, fullActivityName: String) {
      val cleanLabel = rawLabel.trim()
      if (cleanLabel.isBlank() || cleanLabel.equals("Settings", ignoreCase = true)) return
      if (simpleClassName.isBlank() || simpleClassName in EXCLUDED_DISCOVERED_CLASSES) return
      val cleanSimple =
        simpleClassName
          .removePrefix("Settings$")
          .substringAfter('$')
          .ifBlank { simpleClassName }
      val lowerClass = cleanSimple.lowercase(Locale.ROOT)
      val lowerLabel = cleanLabel.lowercase(Locale.ROOT)
      // Skip if already represented by a curated preset
      val alreadyInPreset =
        presetClassHints.any { hint -> lowerClass.contains(hint) || hint.contains(lowerClass) } ||
          presetTitles.any { presetTitle -> presetTitle == lowerLabel }
      if (alreadyInPreset) return

      val ruleId =
        "device_${cleanSimple.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_")}"
      if (!found.containsKey(ruleId)) {
        found[ruleId] =
          BlockedSettingsPageRule(
            id = ruleId,
            title = cleanLabel,
            description = "Detected on this device ($fullActivityName).",
            category = SettingsPageCategory.ON_THIS_DEVICE,
            classNameHints = listOf(cleanSimple, fullActivityName.substringAfterLast('.')),
            titleKeywords = listOf(lowerLabel),
            isDeviceDiscovered = true,
          )
      }
    }

    // 1. Probe standard Settings actions
    for ((action, _) in SETTINGS_PROBE_ACTIONS) {
      val resolved =
        runCatching {
          pm.queryIntentActivities(Intent(action), PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())
      for (info in resolved) {
        val ai = info.activityInfo ?: continue
        val label = runCatching { info.loadLabel(pm)?.toString() }.getOrNull().orEmpty()
        val simpleClass = ai.name.substringAfterLast('.')
        recordCandidate(simpleClass, label, ai.name)
      }
    }

    // 2. Inspect exported activities in resolved System Settings packages
    val settingsLauncherPkg =
      runCatching {
        pm.resolveActivity(Intent(Settings.ACTION_SETTINGS), PackageManager.MATCH_DEFAULT_ONLY)
          ?.activityInfo
          ?.packageName
      }.getOrNull()
    val candidatePkgs =
      buildSet {
        if (!settingsLauncherPkg.isNullOrBlank()) add(settingsLauncherPkg)
        add("com.android.settings")
        add("com.samsung.android.settings")
        add("com.oplus.settings")
        add("com.oneplus.settings")
      }

    for (pkg in candidatePkgs) {
      @Suppress("DEPRECATION")
      val pkgInfo =
        runCatching {
          pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
        }.getOrNull() ?: continue
      val activities = pkgInfo.activities ?: continue
      for (ai in activities) {
        if (!ai.exported && !ai.enabled) continue
        val label = runCatching { ai.loadLabel(pm)?.toString() }.getOrNull().orEmpty()
        val simpleClass = ai.name.substringAfterLast('.')
        recordCandidate(simpleClass, label, ai.name)
      }
    }

    return found.values.sortedBy { it.title.lowercase(Locale.ROOT) }.take(80)
  }
}

object SettingsPageMatcher {

  private val GENERIC_SETTINGS_CONTAINER_CLASSES =
    setOf(
      "subsettings",
      "settingsactivity",
      "settings",
      "framelayout",
      "linearlayout",
      "relativelayout",
      "coordinatorlayout",
      "recyclerview",
      "listview",
      "viewgroup",
      "scrollview",
      "nestedscrollview",
      "composeview",
    )

  private val SETTINGS_HOME_CLASSES =
    setOf(
      "settingshomepageactivity",
      "toplevelsettings",
      "homepageactivity",
    )

  private val HEADER_VIEW_ID_HINTS =
    listOf(
      "action_bar",
      "toolbar",
      "collapsing_toolbar",
      "entity_header_title",
      "title_template",
      "header_title",
      "sesl_action_bar",
      "miuix_action_bar",
      "oplus_toolbar",
    )

  private data class SettingsUiSnapshot(
    val headerTitles: List<String>,
    val bodyTexts: List<String>,
    val hasSearchInput: Boolean,
  )

  fun inspectSettingsWindow(
    rootNode: AccessibilityNodeInfo?,
    eventClassName: String?,
    lastActivityClassName: String?,
    rules: List<BlockedSettingsPageRule>,
  ): SettingsPageMatch? {
    val activeRules = rules.filter { it.enabled }
    if (rootNode == null || activeRules.isEmpty()) return null

    val snapshot = collectSettingsSnapshot(rootNode)
    val eventSimpleClass = eventClassName.orEmpty().substringAfterLast('.').lowercase(Locale.ROOT)
    val activitySimpleClass =
      lastActivityClassName.orEmpty().substringAfterLast('.').lowercase(Locale.ROOT)

    val isExplicitHomeClass =
      eventSimpleClass in SETTINGS_HOME_CLASSES || activitySimpleClass in SETTINGS_HOME_CLASSES
    val hasGenericSettingsTitle =
      snapshot.headerTitles.any {
        it.equals("Settings", ignoreCase = true) ||
          it.equals("Search settings", ignoreCase = true)
      }
    val hasSubPageTitle =
      snapshot.headerTitles.any { title ->
        !title.equals("Settings", ignoreCase = true) &&
          !title.equals("Search settings", ignoreCase = true) &&
          title.length >= 3
      }
    val isSettingsHomeOrSearch =
      (isExplicitHomeClass && !hasSubPageTitle) ||
        (hasGenericSettingsTitle && !hasSubPageTitle) ||
        (snapshot.hasSearchInput && !hasSubPageTitle)

    val usableEventClass =
      eventSimpleClass.takeIf { it.isNotBlank() && it !in GENERIC_SETTINGS_CONTAINER_CLASSES }
    val usableActivityClass =
      activitySimpleClass.takeIf { it.isNotBlank() && it !in GENERIC_SETTINGS_CONTAINER_CLASSES }

    // 1. Direct Activity / Fragment class name hint match (when not on Settings Home)
    if (!isExplicitHomeClass) {
      for (rule in activeRules) {
        val matchedHint =
          rule.classNameHints.firstOrNull { hint ->
            val h = hint.trim().lowercase(Locale.ROOT)
            h.length >= 4 &&
              ((usableEventClass != null && usableEventClass.contains(h)) ||
                (usableActivityClass != null && usableActivityClass.contains(h)))
          }
        if (matchedHint != null) {
          return SettingsPageMatch(rule, "Matched Settings screen ($matchedHint)")
        }
      }
    }

    // Never match menu rows on Settings Home or Settings Search result lists
    if (isSettingsHomeOrSearch) return null

    // 2. Toolbar / Page Header title match
    if (snapshot.headerTitles.isNotEmpty()) {
      for (rule in activeRules) {
        val matchedHeader =
          snapshot.headerTitles.firstOrNull { header ->
            val normalizedHeader = header.trim().lowercase(Locale.ROOT)
            rule.titleKeywords.any { kw ->
              val cleanKw = kw.trim().lowercase(Locale.ROOT)
              cleanKw.length >= 3 &&
                (normalizedHeader == cleanKw ||
                  normalizedHeader.startsWith("$cleanKw ") ||
                  normalizedHeader.contains(cleanKw))
            }
          }
        if (matchedHeader != null) {
          return SettingsPageMatch(rule, "Matched header \"$matchedHeader\"")
        }
      }
    }

    // 3. Distinctive sub-page body controls / markers (e.g. "Add user", "Allow multiple users")
    if (snapshot.bodyTexts.isNotEmpty()) {
      for (rule in activeRules) {
        val matchedMarker =
          rule.bodyMarkerKeywords.firstOrNull { marker ->
            val cleanMarker = marker.trim().lowercase(Locale.ROOT)
            cleanMarker.length >= 5 &&
              snapshot.bodyTexts.any { txt ->
                val lowerTxt = txt.lowercase(Locale.ROOT)
                lowerTxt == cleanMarker || lowerTxt.contains(cleanMarker)
              }
          }
        if (matchedMarker != null) {
          return SettingsPageMatch(rule, "Matched control \"$matchedMarker\"")
        }
      }
    }

    return null
  }

  private fun collectSettingsSnapshot(root: AccessibilityNodeInfo): SettingsUiSnapshot {
    val headerTitles = ArrayList<String>(8)
    val bodyTexts = ArrayList<String>(160)
    var hasSearchInput = false

    val rootBounds = Rect()
    runCatching { root.getBoundsInScreen(rootBounds) }
    val headerBottomCutoff =
      if (rootBounds.height() > 0) rootBounds.top + (rootBounds.height() * 0.28f).toInt()
      else Int.MAX_VALUE

    val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
    queue.add(root to 0)
    var visited = 0

    while (queue.isNotEmpty() && visited < 320) {
      val (node, depth) = queue.removeFirst()
      visited++

      val viewId = runCatching { node.viewIdResourceName }.getOrNull().orEmpty().lowercase(Locale.ROOT)
      val className = runCatching { node.className?.toString() }.getOrNull().orEmpty()
      val isEditable = runCatching { node.isEditable }.getOrDefault(false)
      if (isEditable || className.endsWith("EditText")) {
        hasSearchInput = true
      }

      val txt = runCatching { node.text?.toString() }.getOrNull().orEmpty().trim()
      val desc = runCatching { node.contentDescription?.toString() }.getOrNull().orEmpty().trim()
      val isHeaderViewId = HEADER_VIEW_ID_HINTS.any { hint -> viewId.contains(hint) }
      val bounds = Rect()
      runCatching { node.getBoundsInScreen(bounds) }
      val inTopBand = bounds.top in 0..headerBottomCutoff && bounds.height() in 1..400

      if (txt.isNotBlank() && txt.length <= 120) {
        if ((isHeaderViewId || (inTopBand && depth <= 7 && !isEditable)) &&
          !txt.equals("Navigate up", ignoreCase = true) &&
          !txt.equals("Back", ignoreCase = true)
        ) {
          if (txt !in headerTitles) headerTitles.add(txt)
        }
        bodyTexts.add(txt)
      }
      if (desc.isNotBlank() && desc != txt && desc.length <= 120) {
        if (isHeaderViewId &&
          !desc.equals("Navigate up", ignoreCase = true) &&
          !desc.equals("Back", ignoreCase = true)
        ) {
          if (desc !in headerTitles) headerTitles.add(desc)
        }
        bodyTexts.add(desc)
      }

      if (depth < 20) {
        val count = runCatching { node.childCount }.getOrDefault(0).coerceAtMost(40)
        for (i in 0 until count) {
          val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
          queue.add(child to (depth + 1))
        }
      }
    }

    return SettingsUiSnapshot(
      headerTitles = headerTitles,
      bodyTexts = bodyTexts,
      hasSearchInput = hasSearchInput,
    )
  }
}

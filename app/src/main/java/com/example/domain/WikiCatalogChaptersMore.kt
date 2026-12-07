package com.example.domain

/**
 * Chapters 8–13 of the built-in offline [WikiCatalog]: Security, Accountability Lock,
 * Cosmetics & Themed App Icons, Advanced Rules & Lock Event Log, Backups/Privacy, and FAQ.
 */
internal fun securityAndReferenceWikiChapters(): List<WikiChapter> =
  listOf(
    WikiChapter(
      id = "deactivation_password",
      number = 8,
      title = "Deactivation Password",
      shortChipLabel = "Password",
      categoryTag = "SECURITY",
      summary = "Standard early-unlock protection code for active locks & schedules",
      iconKey = WikiIconKey.PASSWORD,
      sections =
        listOf(
          WikiSection(
            id = "dp_setup",
            heading = "Protecting Active Locks & Schedules",
            body =
              "The Deactivation Password adds friction against impulse unlocking. When enabled, stopping an active Lock Now session, disabling a running schedule, or editing an actively enforcing app list requires your password.",
            steps =
              listOf(
                "Go to Settings → Advanced Settings → Deactivation Password.",
                "Set a password (minimum 4 characters) and confirm it.",
                "You can change or remove the password anytime by verifying your current password first.",
              ),
            links =
              listOf(
                WikiActionLink("Deactivation Password", WikiDestination.AdvancedSettings("deactivation_password")),
                WikiActionLink("Active Schedule Password Rule", WikiDestination.AdvancedSettings("require_password_disable_active_schedule")),
              ),
            tip = "Want a separate code managed by a friend or partner that also locks Settings and schedules anytime—even when not currently running? Use Accountability Lock (Chapter 9).",
          ),
          WikiSection(
            id = "dp_interaction",
            heading = "How It Works With Accountability Lock",
            body =
              "Accountability Lock uses its own separate password and can optionally pause or override the regular Deactivation Password (both toggles are on by default when enabled) so you aren't prompted for two different codes.",
            links =
              listOf(
                WikiActionLink("Accountability Lock Settings", WikiDestination.AccountabilityLock()),
              ),
          ),
        ),
    ),
    WikiChapter(
      id = "accountability_lock",
      number = 9,
      title = "Accountability Lock",
      shortChipLabel = "Accountability",
      categoryTag = "STRICT",
      summary = "Salted PBKDF2 password, App vs. Schedule lock & 24h custom cooldowns",
      iconKey = WikiIconKey.ACCOUNTABILITY,
      sections =
        listOf(
          WikiSection(
            id = "acc_overview",
            heading = "App Lock vs. Schedule Lock (Mutually Exclusive)",
            body =
              "Accountability Lock is Allagí's strictest self-control or partner-held protection layer, secured with a one-way salted PBKDF2 password hash stored exclusively on your device. Choose one of two modes:",
            steps =
              listOf(
                "App Accountability Lock: Locks the entire Allagí app and all of Advanced Settings whenever opened. Ideal when an accountability partner holds the password.",
                "Schedule Accountability Lock: Protects only schedules you tag (and their linked app lists) anytime—whether currently active or off—so you cannot disable, edit, or delete them without the password. Safe preferences stay accessible while bypassable toggles require the password.",
              ),
            links =
              listOf(
                WikiActionLink("Accountability Toggle", WikiDestination.AdvancedSettings("accountability_lock")),
                WikiActionLink("App Lock Mode", WikiDestination.AccountabilityLock("app_lock")),
                WikiActionLink("Schedule Lock Mode", WikiDestination.AccountabilityLock("schedule_lock")),
              ),
            warning = "Passwords are one-way hashed and CANNOT be recovered by Allagí. Device Setup and JSON backup imports are gated while Accountability Lock is active. Store your password with someone you trust or in a safe place.",
          ),
          WikiSection(
            id = "acc_password",
            heading = "Managing Your Accountability Password (Even While Off)",
            body =
              "You can open the Accountability Lock settings page even when the main toggle is OFF to set up, change, or delete your password in advance. Other lock options remain grayed out until you turn Accountability Lock on.",
            steps =
              listOf(
                "Open Advanced Settings → tap the Accountability Lock card.",
                "Under Password Setup, enter and confirm at least 4 matching characters—the Save button enables only once both fields match (plus your current password when editing an existing one).",
                "Tap the ? icon next to the toggle in Advanced Settings for a quick summary of App vs. Schedule Lock before enabling.",
              ),
            links =
              listOf(
                WikiActionLink("Accountability Password", WikiDestination.AccountabilityLock("password")),
              ),
          ),
          WikiSection(
            id = "acc_protected",
            heading = "What Stays Protected Under Schedule Lock",
            body =
              "Even in Schedule Lock mode, turning off security rules that could bypass a protected schedule always requires your Accountability Password: Multi-Day off, Guard Settings off, Face Unlock guard off, Auto-Lock at start off, Wait-until-close on, Emergency/Keyboards on, Lock Event Log clearing, Device Setup, and JSON backup imports.",
            links =
              listOf(
                WikiActionLink("Accountability Page", WikiDestination.AccountabilityLock()),
                WikiActionLink("Advanced Settings", WikiDestination.AdvancedSettings()),
              ),
          ),
          WikiSection(
            id = "acc_cooldown",
            heading = "Wrong-Attempt Cooldowns (Up to 24 Hours)",
            body =
              "Stop brute-force guessing with escalating retry timers that persist across app restarts. Pick a built-in delay preset (default 15s / 30s / 60s) or switch to Custom to type any duration per tier with a Sec / Min / Hr selector, capped at a 24-hour repeating maximum delay.",
            steps =
              listOf(
                "Open Accountability Lock → Wrong-Attempt Cooldown.",
                "Set how many free attempts are allowed before delays start.",
                "Choose a preset or select Custom, type a number for each tier, and pick Sec, Min, or Hr (up to 24h max).",
              ),
            links =
              listOf(
                WikiActionLink("Wrong-Attempt Cooldowns", WikiDestination.AccountabilityLock("cooldown")),
              ),
          ),
        ),
    ),
    WikiChapter(
      id = "cosmetics_themes",
      number = 10,
      title = "Cosmetics, Themes & App Icons",
      shortChipLabel = "Themes",
      categoryTag = "PERSONALIZE",
      summary = "6 themes, 5-slot Custom palette editor & 22 adaptive launcher icons",
      iconKey = WikiIconKey.COSMETICS,
      sections =
        listOf(
          WikiSection(
            id = "ct_themes",
            heading = "Built-In Themes & Custom Palette Editor",
            body =
              "Allagí includes 6 themes: Default, Light, Dark, Warm (cozy low-blue amber tone), Sith (crisp red-and-black contrast), and Custom. Enable Follow System to switch automatically between Light and Dark with Android.",
            steps =
              listOf(
                "Open Settings → Cosmetics → expand the App Theme drawer.",
                "Tap any theme swatch for an instant live preview.",
                "Choose Custom to edit all 5 color slots (Background, Surface, Primary Accent, Secondary Accent, Text) using hex codes, sliders, or 8 built-in starter presets.",
              ),
            links =
              listOf(
                WikiActionLink("App Theme Settings", WikiDestination.Cosmetics("app_theme")),
              ),
            tip = "Collapsible sections inside Cosmetics and Drawer Layout start collapsed each time you visit so the page stays tidy and easy to scan.",
          ),
          WikiSection(
            id = "ct_icons",
            heading = "Match App Icon to Theme (22 Bundled Icons)",
            body =
              "Turn on Match App Icon to Theme (off by default) to update the actual Allagí padlock icon on your phone's home screen to match your active theme. Includes 22 bundled adaptive icons covering every built-in theme, all 8 Custom starter presets, classic Black & White and White & Black, Onyx Blue, and extra color combos.",
            steps =
              listOf(
                "Open Cosmetics → App Theme → toggle on Match App Icon to Theme.",
                "For Custom themes, Allagí automatically picks the nearest-color icon—or you can manually choose any of the 22 icons.",
                "When you change your icon, a popup asks if you want to Restart now or apply Later.",
                "Choosing Restart applies the icon immediately. Choosing Later keeps you inside Allagí and swaps the icon automatically the next time you leave/close the app.",
              ),
            links =
              listOf(
                WikiActionLink("Themed App Icon", WikiDestination.Cosmetics("themed_app_icon")),
              ),
            tip = "Because Android switches launcher icons via manifest activity aliases, changing the icon may briefly refresh your home screen launcher.",
          ),
        ),
    ),
    WikiChapter(
      id = "advanced_rules",
      number = 11,
      title = "Advanced Rules & Lock Event Log",
      shortChipLabel = "Advanced",
      categoryTag = "RULES",
      summary = "System guards, Face Unlock block, engine options & forensic timeline",
      iconKey = WikiIconKey.ADVANCED_RULES,
      sections =
        listOf(
          WikiSection(
            id = "ar_guards",
            heading = "System Guards & Safety Rules",
            body =
              "Fine-tune how strictly Allagí locks down your device during active sessions:",
            steps =
              listOf(
                "Guard Android Settings: Blocks opening System Settings while locked so Accessibility or alarms cannot be revoked mid-session.",
                "Disable Face Unlock while locked: Requires your PIN, pattern, or password instead of Face Unlock while locked (requires Device Admin enabled in Setup).",
                "Allow Emergency Calls & Keyboards: Exempts emergency dialers and active keyboards so you can always place urgent calls and type inside allowed apps.",
                "Warn on zero allowed apps: Prompts before starting an Allowlist lock with 0 selected apps.",
                "Lock Engine Preference & Cooldown: Switch fallback behavior and tune enforcement cooldown timing.",
              ),
            links =
              listOf(
                WikiActionLink("Guard Android Settings", WikiDestination.AdvancedSettings("guard_android_settings")),
                WikiActionLink("Face Unlock Guard", WikiDestination.AdvancedSettings("face_unlock_guard")),
                WikiActionLink("Zero Allowed Warning", WikiDestination.AdvancedSettings("warn_zero_allowed")),
                WikiActionLink("Lock Engine Options", WikiDestination.AdvancedSettings("lock_engine")),
              ),
          ),
          WikiSection(
            id = "ar_event_log",
            heading = "Lock Event Log (Forensic Timeline)",
            body =
              "Wondering why your screen locked at a specific minute or which background app fired a block? The Lock Event Log records your last 10 lock sessions with exact timestamps, session source (Lock Now or Schedule), end reason, and a per-trigger timeline of every blocked app or system event.",
            steps =
              listOf(
                "Open Settings → Advanced Settings → Lock Event Log.",
                "Tap any session card to expand its full trigger timeline.",
                "Tap Clear Log to wipe history (requires your Accountability Password when Accountability Lock is enabled).",
              ),
            links =
              listOf(
                WikiActionLink("Open Lock Event Log", WikiDestination.LockEventLog),
              ),
          ),
        ),
    ),
    WikiChapter(
      id = "backups_privacy",
      number = 12,
      title = "Backups, Updates & Privacy",
      shortChipLabel = "Backups",
      categoryTag = "DATA",
      summary = "JSON export/import, clean upgrade preservation & 100% offline design",
      iconKey = WikiIconKey.BACKUP_PRIVACY,
      sections =
        listOf(
          WikiSection(
            id = "bp_backup",
            heading = "Exporting & Importing JSON Backups",
            body =
              "Back up your app lists, schedules, drawer folder layouts, theme palette, Stats timeframe preferences, and lock rules to a portable JSON file anywhere on your phone or cloud drive.",
            steps =
              listOf(
                "Open the Settings tab and scroll to Backup & Restore.",
                "Tap Export to save a timestamped .json snapshot.",
                "Tap Import to restore a saved snapshot (any active lock or schedule must finish first).",
              ),
            links =
              listOf(
                WikiActionLink("Settings → Backup & Restore", WikiDestination.MainTab("settings", "backup_card")),
              ),
            tip = "For your safety, exported backups stay clean and never expose raw passwords or Accountability Lock secrets. Importing while Accountability Lock is on requires your Accountability Password.",
          ),
          WikiSection(
            id = "bp_upgrades",
            heading = "Seamless App Updates & History",
            body =
              "Allagí uses TRUNCATE database journaling and stable record keys so your schedules, lists, streaks, and settings carry over intact whenever you install a newer APK signed with the same key. Legacy preferences (like removed presets) migrate automatically.",
            links =
              listOf(
                WikiActionLink("View Full Change Log", WikiDestination.Changelog),
              ),
          ),
          WikiSection(
            id = "bp_privacy",
            heading = "100% Offline Privacy Guarantee",
            body =
              "Allagí requests zero analytics, zero ads, zero crash trackers, and zero cloud accounts. Every accessibility event, app usage figure, password hash, and schedule stays strictly inside private on-device storage.",
            links =
              listOf(
                WikiActionLink("Privacy Policy & Terms", WikiDestination.PrivacyPolicy),
              ),
          ),
        ),
    ),
    WikiChapter(
      id = "troubleshooting",
      number = 13,
      title = "Troubleshooting & FAQ",
      shortChipLabel = "FAQ",
      categoryTag = "HELP",
      summary = "Quick fixes for Accessibility, Face Unlock, icons, stats & search tips",
      iconKey = WikiIconKey.TROUBLESHOOTING,
      sections =
        listOf(
          WikiSection(
            id = "faq_accessibility",
            heading = "Accessibility turns off or schedules fire late",
            body =
              "This almost always means Android battery optimization killed Allagí in the background. Set Battery to Unrestricted and follow the OEM checklist for Samsung, Xiaomi/POCO, or OnePlus/OPPO/Realme.",
            links = listOf(WikiActionLink("Open Device Setup", WikiDestination.Setup)),
          ),
          WikiSection(
            id = "faq_face_unlock",
            heading = "Face Unlock still unlocks during a lock",
            body =
              "Disabling Face Unlock requires BOTH the toggle in Advanced Settings AND Device Admin enabled inside Device Setup. Some custom Android skins override biometric restrictions on specific firmware versions.",
            links =
              listOf(
                WikiActionLink("Face Unlock Guard", WikiDestination.AdvancedSettings("face_unlock_guard")),
                WikiActionLink("Enable Device Admin", WikiDestination.Setup),
              ),
          ),
          WikiSection(
            id = "faq_stats_empty",
            heading = "Screen Time stats or donut chart are empty",
            body =
              "Make sure Usage Access permission is granted in Device Setup, then switch back to the Stats tab. Also verify you haven't accidentally excluded your most-used apps inside Tracked Apps.",
            links =
              listOf(
                WikiActionLink("Device Setup", WikiDestination.Setup),
                WikiActionLink("Tracked Apps Filter", WikiDestination.StatsAppFilter),
              ),
          ),
          WikiSection(
            id = "faq_icon_delay",
            heading = "App icon didn't change immediately",
            body =
              "If you tapped Later on the restart prompt, Allagí intentionally waits until you leave or close the app before applying the icon so your session isn't interrupted. Open Cosmetics → App Theme to tap Apply & Restart now, or simply switch away from Allagí.",
            links = listOf(WikiActionLink("Themed App Icon", WikiDestination.Cosmetics("themed_app_icon"))),
          ),
          WikiSection(
            id = "faq_search_tips",
            heading = "Using Unified Search & Match Arrows",
            body =
              "All search bars across Allagí (App Wiki, Change Log, Settings, App List Editor, Tracked Apps, and the Allowed Apps Drawer) support multi-word search, highlight every match (bold accent for the active match), auto-scroll straight to it, and include up/down arrows with wrap-around navigation. Press Search on your keyboard to jump to the next match.",
            links =
              listOf(
                WikiActionLink("Try Change Log Search", WikiDestination.Changelog),
              ),
          ),
        ),
    ),
  )

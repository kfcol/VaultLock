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
            heading = "App Lock vs. Schedule Lock & Admin Partner Hierarchy",
            body =
              "Accountability Lock is Allagí's strictest self-control or partner-held protection layer, secured with one-way salted PBKDF2 password hashes (up to 5 named partner slots) stored exclusively on your device. Partner #1 is the Admin Accountability Partner; Partners #2–#5 are Standard Partners. A status bubble at the top of Accountability Settings always shows who is logged in and what permissions they hold.",
            steps =
              listOf(
                "App Accountability Lock: Locks the entire Allagí app and all of Advanced Settings whenever opened.",
                "Schedule Accountability Lock: Protects tagged schedules (and their linked app lists) plus bypassable settings anytime.",
                "Admin Partner (#1): Full control over all Accountability modes, policies, adding new partners, pausing/re-enabling Standard Partners, and deleting any partner's password or NFC/QR keys.",
                "Standard Partners (#2–#5): Can unlock prompts, turn off protected schedules, edit/pause/delete their own slot, and manage their own NFC/QR keys, while global Accountability settings remain locked (Admin only).",
                "Removing Admin (#1): Verifies the Admin password and lets you either Delete All Partners & Turn Off Accountability Lock or Promote Partner #2–#5 to Admin (confirmed by the promoted partner's password).",
              ),
            links =
              listOf(
                WikiActionLink("Accountability Toggle", WikiDestination.AdvancedSettings("accountability_lock")),
                WikiActionLink("App Lock Mode", WikiDestination.AccountabilityLock("app_lock")),
                WikiActionLink("Schedule Lock Mode", WikiDestination.AccountabilityLock("schedule_lock")),
              ),
            warning = "Passwords are one-way hashed and CANNOT be recovered offline by Allagí. Only enable Accountability Mode if you trust your Admin/partner to remain reachable and hold the password (or bound NFC/QR key) when you need it.",
          ),
          WikiSection(
            id = "acc_password",
            heading = "Per-Partner Passwords, NFC Chips & QR Keys",
            body =
              "You can open Accountability Lock settings anytime to configure up to 5 named partner slots. Each partner can bind their own physical NFC chip and/or printable QR key right inside their slot card. Binding requires the partner's own password; deleting an NFC/QR key requires either the owner's or Admin's password (NFC/QR keys are delete-only and cannot be disabled). Enabling NFC binding checks that NFC is turned on, and QR key scanning checks Camera permission.",
            steps =
              listOf(
                "Open Advanced Settings → tap the Accountability Lock card and unlock with any partner password, NFC chip, or QR key.",
                "Check the top Logged-In Role Bubble to see whether you are signed in as ADMIN (#1) or PARTNER (#2–#5).",
                "Inside each partner card, use Bind NFC Chip or Generate QR Key to attach credentials exclusive to that partner.",
                "On any Accountability password prompt, tap any active partner's bound NFC chip or tap Scan Partner QR Key to unlock.",
              ),
            links =
              listOf(
                WikiActionLink("Accountability Password", WikiDestination.AccountabilityLock("password")),
                WikiActionLink("Partner NFC & QR Keys", WikiDestination.AccountabilityLock("partner_nfc_qr")),
              ),
          ),
          WikiSection(
            id = "acc_protected",
            heading = "What Stays Protected Under Schedule Lock",
            body =
              "Even in Schedule Lock mode, turning off security rules that could bypass a protected schedule always requires your Accountability Password (or partner key): Multi-Day off, Guard Settings off, Face Unlock guard off, Auto-Lock at start off, Wait-until-close on, Emergency/Keyboards on, Lock Event Log clearing, Device Setup, and JSON backup imports.",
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
            heading = "Custom Icons (22 Bundled Adaptive Icons)",
            body =
              "Turn on Custom Icons (off by default) to swap Allagí's home screen padlock icon on any app theme—not just Custom themes. Tap the mini icon badge next to the toggle to pick from 22 bundled adaptive color icons (covering every built-in theme, all 8 Custom starter presets, classic Black & White and White & Black, Onyx Blue, and 6 extra color combos) or choose Match Active Theme.",
            steps =
              listOf(
                "Open Cosmetics → App Theme and toggle on Custom Icons—or tap the mini icon preview right next to the toggle (even while off) to open the picker.",
                "Choose any of the 22 bundled color icons to use with your current theme, or tap Match Active Theme to follow your theme automatically.",
                "When your selected icon changes, a popup asks if you want to Restart now or apply Later.",
                "Choosing Restart applies the icon immediately and brings you right back to Cosmetics with the App Theme section already open. Choosing Later applies the icon the next time you leave or close the app.",
              ),
            links =
              listOf(
                WikiActionLink("Custom Icons", WikiDestination.Cosmetics("themed_app_icon")),
                WikiActionLink("Compact Card Density", WikiDestination.Cosmetics("card_density")),
                WikiActionLink("Blocked Screen Style", WikiDestination.Cosmetics("blocked_popup_customization")),
              ),
            tip = "Turning Custom Icons off restores the classic blue Allagí emblem while remembering your chosen color for the next time you turn it back on.",
          ),
        ),
    ),
    WikiChapter(
      id = "advanced_rules",
      number = 11,
      title = "Preferences, Automation & Filters",
      shortChipLabel = "Prefs & Rules",
      categoryTag = "RULES",
      summary = "Preferences page, Notification Muting, Web Filters, Triggers & Audit Log",
      iconKey = WikiIconKey.ADVANCED_RULES,
      sections =
        listOf(
          WikiSection(
            id = "ar_preferences",
            heading = "Preferences (Everyday Convenience Settings)",
            body =
              "Settings are split cleanly into Preferences (presets, time format, Strict No-Cancel, Extend Active Lock, app-open biometrics, haptics/chimes, new-install quarantine, and rolling Lock Event Log cap), Cosmetics, and Advanced Settings.",
            links =
              listOf(
                WikiActionLink("Open Preferences", WikiDestination.Preferences()),
                WikiActionLink("Zero Allowed Warning", WikiDestination.Preferences("warn_zero_allowed")),
                WikiActionLink("Biometric App Lock", WikiDestination.Preferences("app_open_biometric")),
                WikiActionLink("Auto-Block New Installs", WikiDestination.Preferences("auto_block_new_installs")),
              ),
          ),
          WikiSection(
            id = "ar_guards",
            heading = "System Guards, Notification Muting, Filters & Triggers",
            body =
              "Harden active sessions and automate focus across contexts offline:",
            steps =
              listOf(
                "Notification Muting & DND: Hold incoming alerts silently while locked and automatically re-post them natively once the lock finishes (or sync system DND).",
                "Short-Form Feeds & Web Filters: Block YouTube Shorts, IG/FB Reels, TikTok, Snapchat Spotlight, popular distracting site presets, custom domains/paths, and keywords directly in browsers and social apps, with full rule editing.",
                "Automated Context Triggers: Trigger locks on Wi-Fi networks, GPS zones, NFC chips, QR codes, or bedtime charging with any custom lock duration or \"Stay Locked Until Leaving\" mode for Wi-Fi and Geofences.",
                "Settings Page Blocker & Guard Android Settings: Block sensitive Android Settings subpages (such as Multiple Users) with \"Go Back to Settings\" mode ON by default so blocked subpages step back to main Settings instead of closing out to Home.",
                "Permission-Gated Controls: Enabling any permission-dependent feature (Accessibility, Device Admin, NFC, Camera, Location, Notification Access, DND, or Screen Lock) prompts you with a direct link to grant it first.",
              ),
            links =
              listOf(
                WikiActionLink("Notification Muting", WikiDestination.AdvancedSettings("notification_mute")),
                WikiActionLink("Short-Form & Web Filters", WikiDestination.ContentFilters),
                WikiActionLink("Automated Context Triggers", WikiDestination.ContextTriggers),
                WikiActionLink("Security & Tamper Audit", WikiDestination.SecurityAudit),
                WikiActionLink("Guard Android Settings", WikiDestination.AdvancedSettings("guard_android_settings")),
                WikiActionLink("Face Unlock Guard", WikiDestination.AdvancedSettings("face_unlock_guard")),
                WikiActionLink("Daily Reset Hour (0–23)", WikiDestination.AdvancedSettings("daily_budget_reset")),
                WikiActionLink("Lock Engine Options", WikiDestination.AdvancedSettings("lock_engine")),
              ),
          ),
          WikiSection(
            id = "ar_event_log",
            heading = "Lock Event Log, Filter, CSV Export & Retention Cap",
            body =
              "Inspect recent lock sessions (10 by default, configurable to 25, 50, 100, or Unlimited in Preferences) with exact timestamps, event source filters, trigger timelines, and one-tap CSV export.",
            steps =
              listOf(
                "Open Settings → Advanced Settings → Lock Event Log.",
                "Tap any session card to expand its full trigger timeline or filter by trigger type.",
                "Tap Export CSV to save your session history, or adjust retention cap in Preferences.",
              ),
            links =
              listOf(
                WikiActionLink("Open Lock Event Log", WikiDestination.LockEventLog),
                WikiActionLink("Log Retention Cap", WikiDestination.Preferences("lock_event_log_limit")),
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
              "If you tapped Later on the restart prompt, Allagí intentionally waits until you leave or close the app before applying the icon so your session isn't interrupted. Open Cosmetics → App Theme to tap Restart (which returns you right back to Cosmetics), or simply switch away from Allagí.",
            links = listOf(WikiActionLink("Custom Icons", WikiDestination.Cosmetics("themed_app_icon"))),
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

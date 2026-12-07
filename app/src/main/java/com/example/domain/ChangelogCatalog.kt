package com.example.domain

data class ChangelogEntry(
  val versionLabel: String,
  val dateLabel: String,
  val title: String,
  val highlights: List<String>,
  val isLatest: Boolean = false,
)

object ChangelogCatalog {
  val entries: List<ChangelogEntry> =
    listOf(
      ChangelogEntry(
        versionLabel = "v2.0.0",
        dateLabel = "Dec 6, 2026",
        title = "Accountability Lock, Custom Themes, Swipe Navigation & Stats Filtering",
        isLatest = true,
        highlights =
          listOf(
            "Added Accountability Lock (off by default as a compact toggle card in Advanced Settings that opens a dedicated password-gated screen — no dropdown) with full-disclosure checkbox warnings, a separate one-way salted PBKDF2-hashed password, and customizable wrong-attempt cooldowns (default 15s / 30s / 60s, persisted across restarts) capped at a repeating maximum delay (hard 5-minute ceiling).",
            "Choose between mutually exclusive App Accountability Lock (locks the entire app and all of Advanced Settings whenever opened) or Schedule Accountability Lock (protects tagged schedules and their linked app lists anytime to turn off, edit, or delete), with default-on toggles to pause/override the regular Deactivation Password.",
            "Under Schedule Accountability Lock, Advanced Settings stays accessible for safe preferences while the dedicated Accountability Lock page and any bypassable toggle (Multi-Day off, Guard Settings off, Face Unlock off, Auto-Lock off, Wait-until-close on, Emergency/Keyboards on) require the Accountability Password anytime. Device Setup and JSON backup imports require the password in both modes, and exported backups stay clean.",
            "Added swipeable sideways navigation across all 5 main tabs (with bottom bar tap fallback) that automatically resets off-screen pages to the top when switching, plus Back-to-Top arrows in Cosmetics and Advanced Settings and collapsible Notification Drawer & App Theme sections.",
            "Included Allagí itself in Screen Time & Apps stats with a new Tracked Apps filter screen to exclude specific apps (all included by default), event-accurate usage tracking, Red & Black theme, 5-slot Custom Theme palette editor with starter presets, in-app Privacy Policy & Legal screen, List Types help guide, schedule delete confirmation, and a fix for curved-corner text clipping in settings rows.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 17",
        dateLabel = "Dec 1, 2026",
        title = "UI Polish, Floating Button Controls & Update Preservation",
        isLatest = false,
        highlights =
          listOf(
            "Floating Drawer Button is now off by default under Cosmetics (replacing the 3-way notification/both selector); drag it onto the bottom × target or toggle it inside the drawer to hide it temporarily until the next lock or schedule.",
            "Hidden unprotected emergency deactivation from the blocked-app popup by default unless enabled in Advanced Settings.",
            "Preserved schedule states, names, and settings reliably across updates (using TRUNCATE Room journaling and stable editor keys), and changed default schedule naming to \"Schedule\" with Windows-style numbering for any duplicate names.",
            "Added direct Settings search scroll-and-highlight navigation, a single \"Settings saved\" confirmation when exiting modified settings, fixed Schedules & Lists top spacing, shortened the Settings search hint, and updated the home subtitle to \"True Software Lockout\".",
            "Added collapsible sections and in-place Add/Remove Apps inside Drawer Layout, added Edit Drawer Layout directly when creating or editing allowlists, reworked the Stats Screen Time tracker (round donut graph & multi-interval UsageStats fallback for 7-day and 30-day totals, plus clickable lock-activity bars), and added Phone Setting / 12-Hour / 24-Hour Time Format options.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 16",
        dateLabel = "Dec 1, 2026",
        title = "Blocklist Floating Button Fix, Active Schedule Guard & Popup Background Stop",
        isLatest = false,
        highlights =
          listOf(
            "Hid the floating Allowed Apps Drawer button during Specific App Blocking (blocklist) sessions so it only appears during allowlist locks.",
            "Fixed the bug allowing active schedules to be deleted directly while running — schedules must now be turned off first before deleting.",
            "Updated Fullscreen Popup blocking to navigate Home first before displaying the popup and retry silent background process termination so blocked apps do not stay running behind the popup.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 15",
        dateLabel = "Dec 1, 2026",
        title = "Silent Blocklist Kill, Floating Drawer Button & Schedule Handover",
        isLatest = false,
        highlights =
          listOf(
            "Both Specific App Blocking actions (Fullscreen Popup and Return to Home Screen) now close the blocked app silently in the background, and Fullscreen Popup is excluded from Recent Apps.",
            "Set pre-schedule reminders to Off by default when creating new schedules.",
            "Fixed \"Wait to lock until app closes\" so opening deactivation or confirmation popups inside Allagí while an allowlist schedule activates no longer locks the screen prematurely.",
            "Added a Drawer Access selector in Cosmetics (Notification Only, Floating Button Only, or Both) featuring a draggable floating button overlay to open your Allowed Apps Drawer.",
            "Improved Lock Now and Schedule concurrency so expiring Lock Now sessions seamlessly hand over to any overlapping active Schedule (including blocklist-to-allowlist transitions) with clear status feedback.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 14",
        dateLabel = "Nov 30, 2026",
        title = "Blocklist Popup Default & Simple Home Return",
        isLatest = false,
        highlights =
          listOf(
            "Made Fullscreen Popup the default blocking behavior in Advanced Settings when a blocked app is opened.",
            "Simplified the alternative Specific App Blocking option to simply Return to Home Screen.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 13",
        dateLabel = "Nov 30, 2026",
        title = "Silent Blocklist Mode, Multi-Day Schedules & Biometric Fix",
        isLatest = false,
        highlights =
          listOf(
            "Changed Blocklist background blocking to quietly return Home without visibly opening Recent Apps.",
            "Fixed Blocklist sessions forcing PIN-only unlock so Fingerprint and Face Unlock remain available while blocking specific apps.",
            "Added multi-day schedule windows (+1d to +29d in Schedule Editor); turning Multi-Day Locks off reverts multi-day Quick Locks to 30m and pauses/grays out multi-day schedules with a tap prompt to re-enable.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 12",
        dateLabel = "Nov 29, 2026",
        title = "Drawer Stability, Active Schedule Password & Per-List Layouts",
        isLatest = false,
        highlights =
          listOf(
            "Added a brief drawer-launch grace pause so opening allowed apps from the Notification Drawer never blinks or locks prematurely, plus faster app loading with a progress indicator.",
            "Added \"Require password to disable active schedules\" (on by default in Advanced Settings) and fixed password prompts on active schedules from locking mid-entry.",
            "Gave each Allowlist its own Notification Drawer layout profile with a \"Preview Drawer\" button, synced the Lock tab drawer test button to your selected list, and expanded app picker scrolling with an A–Z / Most Used sort toggle.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 11",
        dateLabel = "Nov 29, 2026",
        title = "Named Allowlists & Blocklists, Default List & Setup Rules",
        isLatest = false,
        highlights =
          listOf(
            "Reworked the Apps tab into the new Lists tab: view all your Allowlists (green outline) and Blocklists (red outline) on one screen, create new ones with the + button, toggle Allowlist vs. Blocklist, and star any list as your Default.",
            "Schedules and Lock Now now let you pick any existing Allowlist/Blocklist or create a brand-new list directly while setting up a lock.",
            "Replaced preset enforcement levels in initial setup with direct settings controls, fixed Face Unlock locking enforcement, and cleaned up legacy list toggles and tutorial steps.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 10",
        dateLabel = "Nov 28, 2026",
        title = "Seamless Updates & Deferred Schedule Lock",
        isLatest = false,
        highlights =
          listOf(
            "Added \"Wait to lock until app closes\" in Advanced Settings (off by default) so activating a schedule whose window is already active keeps Allagí open until you leave or close it.",
            "Preserved existing settings, lock stats, schedules, folders, and allowlists across app updates without triggering reconfiguration prompts.",
            "Enforced consistent APK signing and incremented app versionCode so GitHub Actions updates install cleanly in place.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 9",
        dateLabel = "Nov 28, 2026",
        title = "Stats Tracker, Specific App Blocking & Face Unlock Guard",
        isLatest = false,
        highlights =
          listOf(
            "Added the new Stats tab with daily lock streaks, weekly focus charts, unbroken schedule consistency milestones, real Usage Stats app breakdowns, and Before-vs-After daily usage comparisons.",
            "Added Specific App Blocking (negative lock mode) to both Lock Now and Schedules so everything works except specifically blocked apps.",
            "Upgraded Notification Drawer Layout with hidden folders, unified ordering of folders above/between/under apps, and moved drawer unhiding strictly into app Settings.",
            "Reorganized Settings with dedicated Cosmetics (Drawer Layout, Themes, Widgets/Tile) and Advanced Settings sub-pages instead of inline dropdowns.",
            "Added Disable Face Unlock while locked (via Device Admin), automatic persistence across phone shutdowns/reboots, and adaptive text & button sizing across narrow and wide screens.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 8",
        dateLabel = "Nov 27, 2026",
        title = "Widgets, Quick Tile, Safety Warnings & Backups",
        isLatest = false,
        highlights =
          listOf(
            "Added Android Quick Settings tile and 1×1 Compact & 3×1 Bar Home Screen Widgets that support either one-tap preset durations or a quick popup menu.",
            "Added Zero Allowed Apps confirmation warning (with 'Do not show again' checkbox & Settings toggle) that ignores pre-allowed exemptions and warns when Emergency Calls & Keyboards is off.",
            "Pre-Allowed Emergency Calls & Keyboards is now ON by default and cleanly integrated into Advanced Settings; removed the persistent allowlist warning popup.",
            "Added Pre-Lock Countdown Delay (10s default), Extend Active Lock (+15m / +1h / +1d), Guard Android Settings toggle, Per-Schedule App Profiles, customizable Quick Lock Presets, clickable Advanced Settings shortcut in Custom duration, Warm Bedtime & AMOLED themes, smooth transitions, and full JSON Backup & Restore.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 7",
        dateLabel = "Nov 27, 2026",
        title = "Custom Duration Picker & App Themes",
        isLatest = false,
        highlights =
          listOf(
            "Streamlined Lock Duration on the Lock screen to clean preset chips (5m, 10m, 15m, 30m, 45m, 1h, 2h, 8h) plus a dedicated Custom button for exact Hours and Minutes.",
            "Enabling multi-day locks in Advanced Settings now unlocks Days directly inside the Custom duration picker instead of adding an extra tab.",
            "Added an App Theme section in Settings with Default, Light, and Dark themes plus an Auto-switch Light / Dark toggle that follows your phone's system settings.",
            "Changed Separate Lock Now & Scheduled allowlists to default to Off on fresh installs and clarified multi-day lock copy in Advanced Settings.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 6",
        dateLabel = "Nov 27, 2026",
        title = "Advanced Settings, Multi-Day Locks & Package Inspector",
        isLatest = false,
        highlights =
          listOf(
            "Added a collapsible Advanced Settings section in Settings housing Multi-Day Locks, Pre-Allowed Exemptions, and Enforcement Behavior.",
            "Added an optional multi-day one-time lock setting (up to 30 days) beyond the default 24-hour safety cap.",
            "Added a clickable package counter inside Pre-Allowed Exemptions so you can inspect the exact package names, categories, and install status of automatically exempted apps.",
            "Updated the welcome tutorial intro to keep Allagí branding clean.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 5",
        dateLabel = "Nov 27, 2026",
        title = "Custom Duration Input, Smarter Setup & Tutorial",
        highlights =
          listOf(
            "Tap either the large lock duration number or the fine-adjustment number between + and - on the Lock screen to type any exact duration directly.",
            "On the Allowed Apps screen, the Zero Pre-Allowed Apps notice now appears only when Emergency Calls & Keyboards is off, and tapping it jumps directly to that setting.",
            "Removed the persistent Setup tab from the bottom navigation bar: incomplete required setup now appears clearly on Lock and Schedules, while completed Device Setup remains accessible inside Settings.",
            "Added an optional welcome overview and step-by-step app tutorial on first launch, with a Replay Tutorial button available in Settings and Setup.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 4",
        dateLabel = "Nov 26, 2026",
        title = "Notification Drawer Customization",
        highlights =
          listOf(
            "Rearrange the display order of allowed apps in Settings -> Notification Drawer Layout.",
            "Added Auto-sort by most used to automatically bring your most frequently opened drawer apps to the top, alongside Custom Order and A–Z sorting.",
            "Create, rename, reorder, and delete custom folders to group allowed apps inside the notification drawer.",
            "Hide infrequent apps from the main drawer list while keeping them accessible via an out-of-the-way \"Unhide apps\" button at the bottom.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 3",
        dateLabel = "Nov 2026",
        title = "First-Lock Safety Review",
        highlights =
          listOf(
            "Added a mandatory safety confirmation dialog the very first time you activate Lock Now or enable a schedule.",
            "Displays a complete summary of allowlist size, pre-allowed exemption status, enforcement settings, and whether a Deactivation Password is set.",
            "Requires checking the acknowledgment box and confirming Yes or No to prevent accidental lockouts.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 2",
        dateLabel = "Nov 2026",
        title = "Zero Pre-Allowed Defaults & Separate Setup Tab",
        highlights =
          listOf(
            "Removed all pre-allowed system exceptions on fresh install so zero apps are bypassed automatically.",
            "Added an optional \"Allow Emergency Calls & Keyboards\" toggle in Settings if you want quick dialer and keyboard exemptions.",
            "Split initial permission Setup and App Settings into dedicated tabs and removed the idle password tip from the main Lock screen.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "Update 1",
        dateLabel = "Nov 2026",
        title = "Allagí Rebrand & Deactivation Password",
        highlights =
          listOf(
            "Renamed the app to Allagí with a cleaner minimalist electric-blue padlock launcher icon.",
            "Added a Deactivation Password option to disable all active locks and schedules from the notification drawer or app.",
            "Protected active locks and schedules from being turned off or having password settings altered without entering the password.",
            "Improved menu smoothness and screen-unlock lock enforcement reliability.",
          ),
      ),
    )
}

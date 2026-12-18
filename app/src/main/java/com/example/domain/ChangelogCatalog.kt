package com.example.domain

data class ChangelogEntry(
  val versionLabel: String,
  val dateLabel: String,
  val title: String,
  val highlights: List<String>,
  val isLatest: Boolean = false,
)

/**
 * MAINTENANCE NOTE: Keep [ChangelogCatalog], [WikiCatalog], and `TUTORIAL_STEPS`
 * (TutorialDialogs.kt) updated together whenever features or settings change. Group closely-timed
 * changes from the same day under one semantic release rather than creating tiny version bumps.
 */
object ChangelogCatalog {
  val entries: List<ChangelogEntry> =
    listOf(
      ChangelogEntry(
        versionLabel = "v3.3.0-pre",
        dateLabel = "Dec 18, 2026",
        title = "UI/UX Overhaul, Compact Editors & Stats Clarity",
        isLatest = true,
        highlights =
          listOf(
            "Fixed invisible back arrows across Accountability Lock and every settings sub-screen by restoring proper surface content colors.",
            "Streamlined Accountability Lock with a compact logged-in user pill, single-line header, concise copy, admin-only Multiple Partners visibility, and a clean partner list opening dedicated detail pages.",
            "Required Accountability password verification to pause or skip schedules when locked, and redesigned the Edit Schedule sheet with compact spacing, icon-only tag buttons, and preset reminder chips (Off, 5m, 10m, 15m, 30m, + Custom).",
            "Removed Strict No-Cancel Mode from Lock Now, settings, search, and documentation.",
            "Compacted the Test Drawer with a collapsible Quick Controls section so allowed apps appear right at the top.",
            "Fixed Stats truncation and wrapping across the 14-day chart date axis, 12-week heat map helper line, Personal Records header, and Locked Time KPI card.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v3.2.3-pre",
        dateLabel = "Dec 17, 2026",
        title = "Instant Tab Jumps & Clean Sub-Screen Transitions",
        isLatest = false,
        highlights =
          listOf(
            "Made tapping tabs in the bottom navigation bar or side navigation rail jump directly to the selected section with zero slide animation, keeping sliding strictly for sideways swipes.",
            "Fixed visual glitches and leftover screen fragments when opening or returning from Settings sub-screens by keeping the bottom bar scoped to the main tabs container, giving every sub-screen an opaque full-bleed background, and using clean full-width clipped transitions.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v3.2.2-pre",
        dateLabel = "Dec 17, 2026",
        title = "Accessibility Fast-Path, Async I/O & UI Jitter Elimination",
        isLatest = false,
        highlights =
          listOf(
            "Eliminated main-thread lag inside the Accessibility Service by gating content-filter and settings-blocker inspection on target packages first, caching system services, throttling context-trigger scans, and adding a zero-IPC fast-path while browsing Allagí.",
            "Moved 14-day daily app-usage JSON serialization off the main thread onto a coalesced background I/O dispatcher and eliminated redundant DND Binder IPC calls on window changes.",
            "Isolated root layout width measurement and bottom navigation bar/rail updates from NavHost recompositions, switched screen transitions to crisp non-blended slides, and anchored navigation effects on settled tabs.",
            "Removed hero card layout-size spring animations, cached radial glow brushes, added tabular numerals to live countdowns, removed idle per-card border color coroutines across settings screens, simplified SingleLineFitText layout measurement, and debounced redundant on-resume UsageStats scans.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v3.2.1-pre",
        dateLabel = "Dec 16, 2026",
        title = "UI Smoothness, Scroll Responsiveness & Transition Performance Fix",
        isLatest = false,
        highlights =
          listOf(
            "Fixed per-pixel scroll recompositions and removed outer container layout animations on the Lock Now and Settings screens so scrolling stays smooth.",
            "Reworked SingleLineFitText to calculate size adjustments in a single pass without hidden first-frame draw delays or multi-pass layout thrashing across navigation tabs, pills, and cards.",
            "Moved ViewModel state combine calculations and QR preview bitmap generation off the main UI thread, added distinctUntilChanged filtering, and throttled concurrent app-icon decoding during fast flings.",
            "Eliminated idle per-card color/elevation animations inside Schedules, App Lists, Settings, and App Picker lists, stabilized tab callbacks, and smoothed screen & tab transitions.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v3.2.0-pre",
        dateLabel = "Dec 16, 2026",
        title = "Admin Accountability Hierarchy, Per-Partner NFC/QR Keys, Settings Blocker Return & Permission Gates",
        isLatest = false,
        highlights =
          listOf(
            "Promoted Partner #1 to Admin Accountability Partner with exclusive authority to change global Accountability Lock rules, add partners, or pause/delete any other partner's password and NFC/QR keys.",
            "Added a live Logged-In Partner & Permissions bubble at the top of Accountability Lock Settings showing who unlocked the screen (Admin vs. Standard Partner #2–#5) and what actions their role allows (Standard Partners can manage their own slot & NFC/QR credentials and turn off schedules, while global settings stay Admin-only).",
            "Upgraded Partner NFC Chips & QR Keys to per-partner credentials inside each partner's card (Slots 1–5): binding/replacing requires the slot owner's password, and NFC/QR keys are delete-only (removable by the creator or Admin) with no disable toggle.",
            "Replaced silent Slot 1 deletion with a 2-step Admin Removal dialog (requires Admin password) letting you either Delete All Partners & Turn Off Accountability Lock or Promote Partner #2–#5 to Admin (confirmed by that partner's password, preserving their NFC/QR credentials).",
            "Added \"Go Back to Settings\" mode on the Settings Page Blocker (ON by default, protected alongside the Settings Page Blocker under Accountability Lock) so blocked Settings subpages return you directly to Android's main Settings menu instead of exiting to Home.",
            "Added permission-granted enforcement with clear setup/Android Settings dialogs across Accountability NFC/QR keys, Settings Page Blocker, Device Admin & Accessibility guards, Notification Access & System DND muting, Auto-block New Installs, App-Open Privacy Lock, Floating Drawer Button, Short-Form/Web Filters, and Wi-Fi/Geofence/NFC/QR Context Triggers.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v3.0.0",
        dateLabel = "Dec 12, 2026",
        title = "Live Feed/Web Filter Engine, Website Editing & Presets, 24h Reset & Until-Exit Triggers",
        isLatest = false,
        highlights =
          listOf(
            "Rebuilt the Short-Form Feed, Website & Keyword blocking engine to listen to live scrolling, clicks, typing, and window content changes with deep UI tree traversal, multi-window browser inspection, and host-boundary + path matching (YouTube Shorts, Instagram/Facebook Reels, TikTok, Snapchat Spotlight, browser domains & page keywords).",
            "Made all Website & Keyword Filter rules directly editable (tap any card or its Edit button) and added 1-tap Quick Distracting Site Presets (YouTube, YouTube Shorts, Reddit, TikTok, Instagram, IG Reels, X, Facebook, Twitch, Netflix, Snapchat, Threads, Pinterest, Discord) inside both the filters screen and rule editor.",
            "Upgraded Context Triggers so you can edit existing triggers, pick any custom lock duration down to 1 minute (using days/hours/minutes steppers), or select \"Stay Locked Until Leaving\" for Wi-Fi SSID and Geofence triggers (continuously locked in range and unlocked automatically when leaving).",
            "Removed the ambiguous \"Current\" app list option in Context Triggers so every trigger clearly selects from the actual lists you've created.",
            "Made Daily App Budget Reset Hour customizable across all 24 hours (0–23) with -/+ steppers and a full 24-hour picker dialog in Advanced Settings.",
            "Cleaned up the Lock Event Log History Cap \"10\" option label in Preferences Settings.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v2.4.0",
        dateLabel = "Dec 11, 2026",
        title = "Preferences Suite, Budgets & Pause Mode, Partner NFC/QR Keys, Filters & Triggers",
        isLatest = false,
        highlights =
          listOf(
            "Added a dedicated Preferences section in Settings for everyday convenience settings (Time Format, Quick Lock Presets, Pre-Lock Delay, Extend Active Lock with unlock check, Strict No-Cancel, Default Action Outside Allowed Apps, Wait-to-Lock-Until-Closes, Daily Launch Limits toggle, Auto-Block New Installs, App-Open Biometric/PIN lock, Haptics & Focus Chimes, and rolling Lock Event Log retention cap).",
            "Fixed pre-schedule reminder alarm timing to fire strictly at the configured lead time (e.g. exact 15m before start) using Android exact alarms, and added Vacation Pause, per-schedule Start/End dates, Skip Next Occurrence, and per-schedule actions outside allowed apps (Lock Screen, Open Drawer, or Locked Popup + Drawer).",
            "Upgraded Lock Now with Strict No-Cancel commitment sessions, one-tap Focus Presets (Deep Work, Study, Sleep, Social Detox), optional session tags, and active-lock time extensions (+15m / +30m / +1h) guarded by phone unlock state by default.",
            "Added Partner NFC Chip and QR Code key binding inside Accountability Lock so a trusted partner can authorize unlocks without typing a password every time.",
            "Upgraded App Lists with Pause-to-Open mode (breathing countdown), Daily Usage Budgets, Daily Launch Limits (off by default in Preferences), Session Timers, and custom color/icon card badges.",
            "Added Notification Muting & DND Sync in Advanced Settings that holds captured notifications silently during active locks and automatically pops them back up normally once the lock ends.",
            "Added Short-Form Feed & Web Filters (YouTube Shorts, IG/FB Reels, TikTok, domains & keywords), Automated Context Triggers (Wi-Fi, GPS, NFC, QR, bedtime charging), Tasker/Intent automation, Security & Tamper Audit, New-Install Quarantine, 3 new home widgets (2×2 Status, 4×1 Presets, 2×2 Streak), Drawer HUD & Speed Dial, Compact Card Density, Custom Blocked Screen Copy, CSV Lock Event Log export, and an expandable Stats Heat Map & Personal Records view.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v2.3.0",
        dateLabel = "Dec 7, 2026",
        title = "Custom Icons Picker, Restart Return to Cosmetics & Schedules/Lists Multi-Select + Drag Reorder",
        isLatest = false,
        highlights =
          listOf(
            "Renamed \"Match App Icon to Theme\" to \"Custom Icons\" and made the mini icon badge next to the toggle clickable on every theme (not just Custom themes) — tap it to pick any of the 22 bundled adaptive icon colors or select \"Match Active Theme\".",
            "Tapping the icon badge while Custom Icons is off opens the picker and automatically turns Custom Icons on when you pick a color; toggling Custom Icons off returns to the classic blue emblem while remembering your selected color.",
            "Restarting the app to apply an icon change now returns you straight back to the Cosmetics page with the App Theme section already expanded and scrolled to Custom Icons (and pressing Back returns cleanly to Settings).",
            "Restored long-press multi-select batch deletion on both the Schedules tab and the Lists tab: hold and release any card to enter selection mode, tap other cards (or Select All), and delete them together via the pinned contextual action bar — while safely skipping active running schedules and asking for your Accountability or Deactivation password only once per batch when protected items are included.",
            "Restored long-press drag-to-reorder on both the Schedules tab and the Lists tab: hold and drag any card vertically with haptic feedback, smooth elevation, live swap animations, edge auto-scrolling, and temporary horizontal pager locking so you can pin favorite schedules or lists at the top.",
            "Persisted custom schedule and app list ordering in local storage (database schema v11 with automatic backfill preserving existing order) and included sort order in JSON backup exports and imports.",
            "Updated Settings Search, the 13-chapter In-App Wiki, the first-launch Start Tutorial, and the GitHub README to match.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v2.2.0",
        dateLabel = "Dec 7, 2026",
        title = "In-App Wiki, Unified Search & Highlight Navigation, Modernized Tutorial & UX Polish",
        isLatest = false,
        highlights =
          listOf(
            "Added a comprehensive, 100% offline 13-chapter In-App Wiki covering every feature, permission, security mode, theme option, and troubleshooting tip — replacing all \"Replay Tutorial\" buttons in Settings, Device Setup, and Settings Search.",
            "Every Wiki section includes clickable deep-link pills that jump directly to the referenced setting (auto-scrolling, highlighting, and respecting Accountability Lock gates) or top-level tab, while pressing Back returns right to your exact spot in the Wiki with scroll, expanded chapters, and active search preserved.",
            "Modernized the first-launch Start Tutorial to 7 concise steps covering today's features (Allowlists vs. Blocklists, Schedules, Allowed Apps Drawer & Profiles, Stats, Accountability Lock, and Themes/Icons), with an optional \"Open Full App Wiki\" button on the final step.",
            "Upgraded all 6 search bars (Change Log, In-App Wiki, Settings, App List Editor, Tracked Apps, and Allowed Apps Drawer) with short single-line placeholders that never wrap, pinned controls while searching, two-tier theme-aware match highlighting, active card/row borders, auto-scroll to exact matches (down to individual Change Log bullets and auto-expanded Wiki chapters), wrap-around Previous/Next arrows with X of Y counters, and a clear (×) button in the Allowed Apps Drawer.",
            "Preserved all entries in place (Ctrl+F style) when searching the Change Log and In-App Wiki, while keeping live list filtering in Settings, App List Editor, Tracked Apps, and the Allowed Apps Drawer.",
            "Stopped changing the launcher icon from immediately force-closing the app; a popup now informs you a restart is needed with \"Restart\" or \"Later\" buttons so the new icon applies cleanly when you close the app next.",
            "Made tapping bottom navigation bar or navigation rail tabs jump directly to the chosen tab, keeping the sliding scroll motion exclusively for sideways swipes.",
            "Removed the AMOLED theme preset (existing AMOLED users automatically fall back to Dark while preserving the Onyx Blue adaptive launcher icon).",
            "Added a GitHub repository homepage README covering features, APK downloads, permissions, OEM battery tips, and local build instructions.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v2.1.0",
        dateLabel = "Dec 6, 2026",
        title = "Themed App Icons, Custom 24h Cooldowns, Change Log Search & UX Polish",
        isLatest = false,
        highlights =
          listOf(
            "Added \"Match App Icon to Theme\" inside Cosmetics → App Theme (off by default) with 22 bundled adaptive launcher icons covering all built-in themes, all 8 Custom starter presets, high-contrast Black & White / White & Black classics, and 6 extra color combos — plus automatic nearest-color matching when using a Custom palette.",
            "Renamed the \"Warm Bedtime\" theme to \"Warm\" and \"Red & Black\" to \"Sith\" (existing theme choices are preserved automatically).",
            "Upgraded Accountability Lock: Save/Update Password now stays disabled until both password entries match and meet the 4-character minimum (plus the current password when editing an existing one). The settings card is now clickable even while Accountability Lock is off so you can set, change, or remove your password anytime while other controls remain grayed out.",
            "Replaced preset-only chips under Custom cooldown delays with typed numeric inputs plus a Sec / Min / Hr selector per tier, capped at a 24-hour repeating maximum delay.",
            "Streamlined the Accountability Lock enable warning dialog to focus strictly on lockout risks, and added a concise ? help button explaining how App Lock and Schedule Lock work.",
            "Fixed protruding sharp right-side corners on the home screen \"Ready to Enforce\" hero card so the radial glow clips cleanly inside its rounded outline.",
            "Made Stats timeframe selections (Today / 7 Days / 30 Days screen time window and 7d / 14d daily lock activity chart) persist across app restarts and backups.",
            "Defaulted collapsible drawers in Cosmetics and Drawer Layout to start collapsed on every visit with smoother height & rotating-chevron animations and zero header height jitter.",
            "Upgraded the Change Log with a search bar, floating Scroll-to-Top button, retroactive semantic version numbers from v0.1.0 through v2.1.0, full pre-rebrand history, and release dates.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v2.0.0",
        dateLabel = "Dec 6, 2026",
        title = "Accountability Lock, Custom Themes, Swipe Navigation & Stats Filtering",
        isLatest = false,
        highlights =
          listOf(
            "Added Accountability Lock (off by default as a compact toggle card in Advanced Settings that opens a dedicated password-gated screen — no dropdown) with full-disclosure checkbox warnings, a separate one-way salted PBKDF2-hashed password, and customizable wrong-attempt cooldowns (default 15s / 30s / 60s, persisted across restarts) capped at a repeating maximum delay.",
            "Choose between mutually exclusive App Accountability Lock (locks the entire app and all of Advanced Settings whenever opened) or Schedule Accountability Lock (protects tagged schedules and their linked app lists anytime to turn off, edit, or delete), with default-on toggles to pause/override the regular Deactivation Password.",
            "Under Schedule Accountability Lock, Advanced Settings stays accessible for safe preferences while the dedicated Accountability Lock page and any bypassable toggle (Multi-Day off, Guard Settings off, Face Unlock off, Auto-Lock off, Wait-until-close on, Emergency/Keyboards on) require the Accountability Password anytime. Device Setup and JSON backup imports require the password in both modes, and exported backups stay clean.",
            "Added swipeable sideways navigation across all 5 main tabs (with bottom bar tap fallback) that automatically resets off-screen pages to the top when switching, plus Back-to-Top arrows in Cosmetics and Advanced Settings and collapsible Notification Drawer & App Theme sections.",
            "Included Allagí itself in Screen Time & Apps stats with a new Tracked Apps filter screen to exclude specific apps (all included by default), event-accurate usage tracking, Sith (originally Red & Black) theme, 5-slot Custom Theme palette editor with starter presets, in-app Privacy Policy & Legal screen, List Types help guide, schedule delete confirmation, and a fix for curved-corner text clipping in settings rows.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v1.13.0",
        dateLabel = "Dec 2026",
        title = "Lock Event Log & Trigger Timeline",
        isLatest = false,
        highlights =
          listOf(
            "Added the Lock Event Log inside Advanced Settings recording the last 10 lock sessions with exact timestamps and a per-trigger forensic timeline.",
            "Logs which app or system action triggered each screen lock or app block, along with enforcement action, schedule/Lock Now source, and session end reason.",
            "Added expandable session details and one-tap log clearing (protected when Accountability Lock is enabled in later releases).",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v1.12.0",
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
        versionLabel = "v1.11.1",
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
        versionLabel = "v1.11.0",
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
        versionLabel = "v1.10.1",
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
        versionLabel = "v1.10.0",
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
        versionLabel = "v1.9.0",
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
        versionLabel = "v1.8.0",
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
        versionLabel = "v1.7.1",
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
        versionLabel = "v1.7.0",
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
        versionLabel = "v1.6.0",
        dateLabel = "Nov 27, 2026",
        title = "Widgets, Quick Tile, Safety Warnings & Backups",
        isLatest = false,
        highlights =
          listOf(
            "Added Android Quick Settings tile and 1×1 Compact & 3×1 Bar Home Screen Widgets that support either one-tap preset durations or a quick popup menu.",
            "Added Zero Allowed Apps confirmation warning (with 'Do not show again' checkbox & Settings toggle) that ignores pre-allowed exemptions and warns when Emergency Calls & Keyboards is off.",
            "Pre-Allowed Emergency Calls & Keyboards is now ON by default and cleanly integrated into Advanced Settings; removed the persistent allowlist warning popup.",
            "Added Pre-Lock Countdown Delay (10s default), Extend Active Lock (+15m / +1h / +1d), Guard Android Settings toggle, Per-Schedule App Profiles, customizable Quick Lock Presets, clickable Advanced Settings shortcut in Custom duration, Warm (originally Warm Bedtime) & AMOLED themes, smooth transitions, and full JSON Backup & Restore.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v1.5.0",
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
        versionLabel = "v1.4.0",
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
        versionLabel = "v1.3.0",
        dateLabel = "Nov 27, 2026",
        title = "Custom Duration Input, Smarter Setup & Tutorial",
        isLatest = false,
        highlights =
          listOf(
            "Tap either the large lock duration number or the fine-adjustment number between + and - on the Lock screen to type any exact duration directly.",
            "On the Allowed Apps screen, the Zero Pre-Allowed Apps notice now appears only when Emergency Calls & Keyboards is off, and tapping it jumps directly to that setting.",
            "Removed the persistent Setup tab from the bottom navigation bar: incomplete required setup now appears clearly on Lock and Schedules, while completed Device Setup remains accessible inside Settings.",
            "Added an optional welcome overview and step-by-step app tutorial on first launch, with a Replay Tutorial button available in Settings and Setup.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v1.2.0",
        dateLabel = "Nov 26, 2026",
        title = "Notification Drawer Customization",
        isLatest = false,
        highlights =
          listOf(
            "Rearrange the display order of allowed apps in Settings -> Notification Drawer Layout.",
            "Added Auto-sort by most used to automatically bring your most frequently opened drawer apps to the top, alongside Custom Order and A–Z sorting.",
            "Create, rename, reorder, and delete custom folders to group allowed apps inside the notification drawer.",
            "Hide infrequent apps from the main drawer list while keeping them accessible via an out-of-the-way \"Unhide apps\" button at the bottom.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v1.1.1",
        dateLabel = "Nov 2026",
        title = "First-Lock Safety Review",
        isLatest = false,
        highlights =
          listOf(
            "Added a mandatory safety confirmation dialog the very first time you activate Lock Now or enable a schedule.",
            "Displays a complete summary of allowlist size, pre-allowed exemption status, enforcement settings, and whether a Deactivation Password is set.",
            "Requires checking the acknowledgment box and confirming Yes or No to prevent accidental lockouts.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v1.1.0",
        dateLabel = "Nov 2026",
        title = "Zero Pre-Allowed Defaults & Separate Setup Tab",
        isLatest = false,
        highlights =
          listOf(
            "Removed all pre-allowed system exceptions on fresh install so zero apps are bypassed automatically.",
            "Added an optional \"Allow Emergency Calls & Keyboards\" toggle in Settings if you want quick dialer and keyboard exemptions.",
            "Split initial permission Setup and App Settings into dedicated tabs and removed the idle password tip from the main Lock screen.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v1.0.0",
        dateLabel = "Nov 2026",
        title = "Allagí Rebrand & Deactivation Password",
        isLatest = false,
        highlights =
          listOf(
            "Renamed the app from VaultLock to Allagí with a cleaner minimalist electric-blue padlock launcher icon.",
            "Added a Deactivation Password option to disable all active locks and schedules from the notification drawer or app.",
            "Protected active locks and schedules from being turned off or having password settings altered without entering the password.",
            "Improved menu smoothness and screen-unlock lock enforcement reliability.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v0.2.0",
        dateLabel = "Nov 2026",
        title = "Pre-Schedule Reminder Notifications",
        isLatest = false,
        highlights =
          listOf(
            "Added optional pre-schedule reminder notifications (Room DB v2) to warn you minutes before a recurring lock window begins.",
            "Scheduled reminder alarms automatically alongside schedule start and end boundaries.",
          ),
      ),
      ChangelogEntry(
        versionLabel = "v0.1.0",
        dateLabel = "Nov 2026",
        title = "Initial VaultLock Build",
        isLatest = false,
        highlights =
          listOf(
            "Built the core offline screen-locking engine using Android Accessibility Service and Device Admin fallback (with Home-first screen locking).",
            "Added one-time Lock Now countdown sessions, hold-to-cancel emergency stop, and recurring weekday & overnight schedules.",
            "Added the Allowed Apps picker so only chosen apps stay accessible during a lock, backed by a persistent Room database (DB v1) and DataStore preferences.",
            "Added the foreground countdown notification, Allowed Apps quick-launch drawer, and automatic lock recovery after device reboot.",
          ),
      ),
    )

  /**
   * Filters [entries] case-insensitively across version label, date, title, and highlight bullets.
   * Multiple whitespace-separated terms must all appear somewhere in an entry to match.
   */
  fun filterEntries(query: String): List<ChangelogEntry> {
    val trimmed = query.trim().lowercase()
    if (trimmed.isEmpty()) return entries
    val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return entries
    return entries.filter { entry ->
      val searchable =
        buildString {
          append(entry.versionLabel.lowercase())
          append(' ')
          append(entry.dateLabel.lowercase())
          append(' ')
          append(entry.title.lowercase())
          entry.highlights.forEach { bullet ->
            append(' ')
            append(bullet.lowercase())
          }
        }
      tokens.all { token -> searchable.contains(token) }
    }
  }
}

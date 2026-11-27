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
        versionLabel = "Update 8",
        dateLabel = "Nov 27, 2026",
        title = "Widgets, Quick Tile, Safety Warnings & Backups",
        isLatest = true,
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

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
        versionLabel = "Update 4",
        dateLabel = "Nov 26, 2026",
        title = "Notification Drawer Customization",
        isLatest = true,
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

package com.example.domain

/**
 * MAINTENANCE NOTE: Keep [WikiCatalog], `TUTORIAL_STEPS` (TutorialDialogs.kt), and
 * [ChangelogCatalog] updated together whenever features, permissions, or settings locations change.
 */

/** Type-safe in-app destinations reachable directly from clickable Wiki deep-link pills. */
sealed interface WikiDestination {
  /** Opens Device Setup & Permissions (pushes on top of Wiki). */
  data object Setup : WikiDestination

  /** Opens Cosmetics settings and optionally auto-expands, scrolls to, and highlights [scrollTo]. */
  data class Cosmetics(val scrollTo: String? = null) : WikiDestination

  /** Opens the Allowed Apps Drawer Layout Organizer with optional [scrollTo] highlight. */
  data class DrawerOrganizer(val scrollTo: String? = null) : WikiDestination

  /** Opens Advanced Settings and scrolls to/highlights [scrollTo] (respecting Accountability Lock). */
  data class AdvancedSettings(val scrollTo: String? = null) : WikiDestination

  /** Opens Accountability Lock settings and scrolls to/highlights [scrollTo] (gated when active). */
  data class AccountabilityLock(val scrollTo: String? = null) : WikiDestination

  /** Opens the forensic 10-session Lock Event Log. */
  data object LockEventLog : WikiDestination

  /** Opens the Stats Tracked Apps filter screen. */
  data object StatsAppFilter : WikiDestination

  /** Opens the full searchable Change Log screen. */
  data object Changelog : WikiDestination

  /** Opens Privacy Policy, Permission Disclosures & Terms of Use. */
  data object PrivacyPolicy : WikiDestination

  /**
   * Switches to a top-level pager tab (`"lock_now"`, `"allowlist"`, `"schedules"`, `"stats"`,
   * `"settings"`) and shows a "← Back to Wiki" bar + Back override so users return seamlessly.
   */
  data class MainTab(
    val routeKey: String,
    val highlightCardKey: String? = null,
  ) : WikiDestination
}

/** Semantic icon key mapped to Material icons inside `WikiScreen`. */
enum class WikiIconKey {
  SETUP,
  LOCK_NOW,
  APP_LISTS,
  SCHEDULES,
  DRAWER,
  WIDGETS,
  STATS,
  PASSWORD,
  ACCOUNTABILITY,
  COSMETICS,
  ADVANCED_RULES,
  BACKUP_PRIVACY,
  TROUBLESHOOTING,
}

data class WikiActionLink(
  val label: String,
  val destination: WikiDestination,
)

data class WikiSection(
  val id: String,
  val heading: String,
  val body: String,
  val steps: List<String> = emptyList(),
  val links: List<WikiActionLink> = emptyList(),
  val tip: String? = null,
  val warning: String? = null,
)

data class WikiChapter(
  val id: String,
  val number: Int,
  val title: String,
  val shortChipLabel: String,
  val categoryTag: String,
  val summary: String,
  val iconKey: WikiIconKey,
  val sections: List<WikiSection>,
)

/**
 * Full 100% offline, 13-chapter reference guide built directly into Allagí.
 * Every referenced setting includes a clickable [WikiActionLink] that jumps directly to it.
 */
object WikiCatalog {
  val chapters: List<WikiChapter> = coreWikiChapters() + securityAndReferenceWikiChapters()

  val totalSectionCount: Int
    get() = chapters.sumOf { it.sections.size }

  /**
   * Produces ordered `(fieldKey, text)` pairs for a chapter so [SearchMatchEngine] highlights and
   * steps across every visible line in reading order.
   */
  fun chapterSearchFields(chapter: WikiChapter): List<Pair<String, String>> =
    buildList {
      add("ch_title" to chapter.title)
      add("ch_tag" to chapter.categoryTag)
      add("ch_summary" to chapter.summary)
      chapter.sections.forEachIndexed { sIdx, section ->
        add("sec_${sIdx}_heading" to section.heading)
        add("sec_${sIdx}_body" to section.body)
        section.steps.forEachIndexed { stIdx, step ->
          add("sec_${sIdx}_step_${stIdx}" to step)
        }
        section.links.forEachIndexed { lIdx, link ->
          add("sec_${sIdx}_link_${lIdx}" to link.label)
        }
        section.tip?.let { add("sec_${sIdx}_tip" to it) }
        section.warning?.let { add("sec_${sIdx}_warning" to it) }
      }
    }
}

private fun coreWikiChapters(): List<WikiChapter> =
  listOf(
    WikiChapter(
      id = "getting_started",
      number = 1,
      title = "Getting Started & Permissions",
      shortChipLabel = "Setup",
      categoryTag = "ESSENTIALS",
      summary = "Required & optional Android permissions, restricted settings & battery tips",
      iconKey = WikiIconKey.SETUP,
      sections =
        listOf(
          WikiSection(
            id = "gs_permissions",
            heading = "Understanding Allagí Permissions",
            body =
              "Allagí enforces focus locks 100% locally on your phone with zero internet servers. Only Accessibility is strictly required for enforcement; the other permissions unlock notifications, Face Unlock blocking, screen time charts, and the floating drawer button.",
            steps =
              listOf(
                "Accessibility Service (Required): Detects which app is in the foreground during an active lock and locks the screen or closes blocked apps.",
                "Notifications (Recommended): Displays your live countdown timer, quick-launch Allowed Apps Drawer button, and optional pre-schedule reminders.",
                "Device Admin (Optional): Lets Allagí disable Face Unlock while a lock is active and provides screen-lock support on Android 7–8.",
                "Usage Access (Optional): Powers screen time totals, donut charts, before-vs-after daily average comparisons, and Most Used app sorting.",
                "Battery Unrestricted (Recommended): Prevents Android or manufacturer power savers from killing your active lock or missing schedule start alarms.",
              ),
            links =
              listOf(
                WikiActionLink("Device Setup & Permissions", WikiDestination.Setup),
                WikiActionLink("Privacy & Disclosures", WikiDestination.PrivacyPolicy),
              ),
            tip = "Open Device Setup anytime to see live green/red status indicators and one-tap shortcuts to each Android system setting.",
          ),
          WikiSection(
            id = "gs_restricted",
            heading = "Android 13+ \"Restricted Settings\" Fix",
            body =
              "When installing an APK outside Google Play, Android 13, 14, 15, and 16 initially gray out the Accessibility Service toggle for sideloaded apps as a safety check.",
            steps =
              listOf(
                "Tap the grayed-out Allagí Accessibility option once so Android registers the request.",
                "Open Android System Settings → Apps → Allagí (App Info).",
                "Tap the 3-dot overflow menu in the top-right corner.",
                "Choose \"Allow restricted settings\" and verify with your phone PIN or fingerprint.",
                "Return to Allagí Device Setup and toggle Accessibility Service on.",
              ),
            links = listOf(WikiActionLink("Open Device Setup", WikiDestination.Setup)),
          ),
          WikiSection(
            id = "gs_oem",
            heading = "Manufacturer Background Survival",
            body =
              "Some phone brands aggressively freeze background services overnight, which can interrupt Accessibility or delay recurring schedules.",
            steps =
              listOf(
                "Samsung (One UI): App Info → Battery → Unrestricted, and remove Allagí from Sleeping apps and Deep sleeping apps in Device Care.",
                "Xiaomi / POCO (HyperOS / MIUI): Security → Permissions → Autostart → enable Allagí, and set Battery Saver to No restrictions.",
                "OnePlus / OPPO / Realme: App Info → Battery usage → enable Allow background activity and Allow auto launch; optionally lock Allagí in Recents.",
              ),
            links = listOf(WikiActionLink("View Setup OEM Guide", WikiDestination.Setup)),
          ),
        ),
    ),
    WikiChapter(
      id = "quick_lock",
      number = 2,
      title = "Quick Lock (Lock Now)",
      shortChipLabel = "Lock Now",
      categoryTag = "CORE",
      summary = "One-time countdowns, multi-day locks, presets, extending & navigation",
      iconKey = WikiIconKey.LOCK_NOW,
      sections =
        listOf(
          WikiSection(
            id = "ql_start",
            heading = "Starting a One-Time Lock",
            body =
              "Use Lock Now whenever you want immediate distraction-free focus without creating a recurring schedule. You can lock for anywhere from 1 minute up to 24 hours by default—or up to 30 days with Extended Lock Duration enabled.",
            steps =
              listOf(
                "Open the Lock tab (home screen).",
                "Choose an Allowlist or Blocklist (your starred Default list is pre-selected).",
                "Tap a quick duration preset chip or type any custom duration.",
                "Tap Start Lock. If a Pre-Lock Delay is configured, a brief grace countdown lets you cancel before enforcement begins.",
              ),
            links =
              listOf(
                WikiActionLink("Open Lock Tab", WikiDestination.MainTab("lock_now")),
                WikiActionLink("Customize Duration Presets", WikiDestination.Cosmetics("quick_lock_presets")),
                WikiActionLink("Pre-Lock Countdown Delay", WikiDestination.AdvancedSettings("pre_lock_delay")),
              ),
          ),
          WikiSection(
            id = "ql_multiday",
            heading = "Multi-Day Extended Locks (Up to 30 Days)",
            body =
              "For long focus retreats or phone resets, Extended Lock Duration raises the Lock Now cap from 24 hours to 30 days.",
            steps =
              listOf(
                "Go to Settings → Advanced Settings → Extended Lock Duration.",
                "Toggle it on and confirm you understand the multi-day cap.",
                "Return to the Lock tab to pick or enter durations longer than 24 hours.",
              ),
            links =
              listOf(
                WikiActionLink("Extended Lock Duration", WikiDestination.AdvancedSettings("extended_duration")),
              ),
            warning = "Combine multi-day locks with your Allowed Apps carefully. If you enable a Deactivation Password or Accountability Lock, make sure your password is stored safely.",
          ),
          WikiSection(
            id = "ql_active_controls",
            heading = "Extending or Stopping an Active Lock",
            body =
              "While Lock Now is running, you can add extra time right from the Lock tab or the Allowed Apps Drawer (+15m or +1h, up to your active cap). Stopping early requires either holding the stop button (if no password is set) or entering your Deactivation / Accountability Password.",
            links =
              listOf(
                WikiActionLink("Deactivation Password", WikiDestination.AdvancedSettings("deactivation_password")),
                WikiActionLink("Open Lock Tab", WikiDestination.MainTab("lock_now")),
              ),
            tip = "Swipe sideways across the 5 main tabs for smooth paging, or tap any bottom bar button to jump immediately without scrolling through intermediate tabs.",
          ),
        ),
    ),
    WikiChapter(
      id = "app_lists",
      number = 3,
      title = "App Lists: Allowlists vs. Blocklists",
      shortChipLabel = "Lists",
      categoryTag = "CORE",
      summary = "Strict allowlist lockouts, specific app blocking, defaults & sort tools",
      iconKey = WikiIconKey.APP_LISTS,
      sections =
        listOf(
          WikiSection(
            id = "al_modes",
            heading = "Allowlist Mode vs. Blocklist Mode",
            body =
              "Allagí supports two distinct locking styles. You can build as many lists of either type as you want and switch between them per Lock Now session or per Schedule.",
            steps =
              listOf(
                "Allowlist Mode (Strict Lockout): ONLY switched-on apps stay usable. Opening any other app immediately returns Home and locks the screen. Launch your allowed apps from the Allowed Apps Drawer.",
                "Blocklist Mode (Specific App Blocking): ALL normal apps on your phone stay usable EXCEPT the switched-on blocked apps. Opening a blocked app closes it silently in the background and either returns Home or shows a fullscreen blocked popup.",
              ),
            links =
              listOf(
                WikiActionLink("Open Lists Tab", WikiDestination.MainTab("allowlist")),
                WikiActionLink("Blocklist Block Action", WikiDestination.AdvancedSettings("blocklist_block_action")),
              ),
          ),
          WikiSection(
            id = "al_editor",
            heading = "Creating, Editing & Starring Default Lists",
            body =
              "Every list can be named, switched between Allowlist and Blocklist mode, and optionally starred as your Default list (automatically selected for Lock Now, widgets, and quick schedules).",
            steps =
              listOf(
                "Open the Lists tab and tap + to create a new list (or tap any existing card to edit).",
                "Use the pinned Search apps bar to jump straight to apps by name or package ID with highlighted matches and up/down arrows.",
                "Tap the A–Z / Most Used button beside search to sort alphabetically or by screen time.",
                "Toggle Allowed/Blocked Only or System Apps chips to narrow the picker, or use Select All / Select None for fast bulk edits.",
                "For Allowlists, tap Edit Drawer Layout directly inside the editor to organize folders and hide apps for that specific list.",
              ),
            links =
              listOf(
                WikiActionLink("Open Lists Tab", WikiDestination.MainTab("allowlist")),
                WikiActionLink("Drawer Layout Organizer", WikiDestination.DrawerOrganizer()),
              ),
            tip = "If a list is currently enforcing an active lock and you have a Deactivation Password, saving edits requires your password.",
          ),
          WikiSection(
            id = "al_block_actions",
            heading = "Blocklist Enforcement Actions & Exemptions",
            body =
              "Choose between Return to Home Screen (quietly exits and stops the blocked app) or Fullscreen Popup (returns Home first, stops the blocked app, and shows a clear locked notice excluded from Recent Apps). Unprotected emergency deactivation inside that popup is hidden by default.",
            links =
              listOf(
                WikiActionLink("Blocklist Action Setting", WikiDestination.AdvancedSettings("blocklist_block_action")),
                WikiActionLink("Popup Early Deactivate", WikiDestination.AdvancedSettings("blocked_popup_early_deactivate")),
                WikiActionLink("Emergency & Keyboard Exemptions", WikiDestination.AdvancedSettings("pre_allowed_exemptions")),
              ),
          ),
        ),
    ),
    WikiChapter(
      id = "schedules",
      number = 4,
      title = "Schedules & Automation",
      shortChipLabel = "Schedules",
      categoryTag = "CORE",
      summary = "Weekday & overnight windows, handover, reminders & reboot recovery",
      iconKey = WikiIconKey.SCHEDULES,
      sections =
        listOf(
          WikiSection(
            id = "sc_create",
            heading = "Setting Up Recurring Schedules",
            body =
              "Automate bedtime lockouts, study blocks, or workday app limits. Schedules support any combination of weekdays and overnight windows that cross midnight (for example, 10:30 PM to 6:30 AM).",
            steps =
              listOf(
                "Open the Schedules tab and tap + to add a schedule.",
                "Enter a name (leaving it blank assigns \"Schedule\" with automatic numbering for duplicates).",
                "Pick your start and end times plus the active days of the week.",
                "Attach an existing Allowlist or Blocklist—or create a brand-new list inline.",
                "Optionally enable a pre-schedule reminder (off by default) to get a heads-up notification before locking starts.",
              ),
            links =
              listOf(
                WikiActionLink("Open Schedules Tab", WikiDestination.MainTab("schedules")),
                WikiActionLink("Time Format (12h / 24h)", WikiDestination.AdvancedSettings("time_format")),
              ),
          ),
          WikiSection(
            id = "sc_behavior",
            heading = "Start Timing, Handover & Reboot Survival",
            body =
              "Allagí handles real-world overlaps and restarts automatically so focus windows stay reliable.",
            steps =
              listOf(
                "Lock right at schedule start: Locks the screen the moment a schedule begins (toggleable in Advanced Settings).",
                "Wait to lock until app closes: If you turn on a schedule that is already in its time window, Allagí waits until you leave Allagí (or finish a popup dialog) before locking.",
                "Seamless Handover: If a one-time Lock Now expires while a Schedule is active, enforcement smoothly hands over (including blocklist-to-allowlist switches).",
                "Reboot Recovery: Active schedules and Lock Now sessions automatically re-arm after your phone restarts.",
                "Active Delete Guard: A running schedule must be turned off before it can be deleted.",
              ),
            links =
              listOf(
                WikiActionLink("Auto-Lock at Start", WikiDestination.AdvancedSettings("schedule_auto_lock")),
                WikiActionLink("Wait Until App Closes", WikiDestination.AdvancedSettings("delay_schedule_lock_until_close")),
                WikiActionLink("Active Schedule Password", WikiDestination.AdvancedSettings("require_password_disable_active_schedule")),
              ),
          ),
        ),
    ),
    WikiChapter(
      id = "drawer",
      number = 5,
      title = "Allowed Apps Drawer & Layout",
      shortChipLabel = "Drawer",
      categoryTag = "ACCESS",
      summary = "Notification & floating button access, folders, hidden items & sorting",
      iconKey = WikiIconKey.DRAWER,
      sections =
        listOf(
          WikiSection(
            id = "dr_open",
            heading = "Opening Your Allowed Apps While Locked",
            body =
              "During an Allowlist lock, Allagí keeps distracting home screen apps locked behind the screen lock. Your Allowed Apps Drawer gives clean, distraction-free access to only the apps on your active list.",
            steps =
              listOf(
                "Notification Drawer (Always Available): Swipe down your notification shade and tap the persistent Allagí lock notification.",
                "Floating Drawer Button (Optional, off by default): Enable under Cosmetics → Notification & Floating Drawer to show a draggable shortcut bubble on screen during Allowlist locks.",
                "Temporary Hide: Drag the floating button onto the bottom × target—or toggle it inside the drawer—to hide it for the current session only. It returns automatically on your next lock or schedule.",
              ),
            links =
              listOf(
                WikiActionLink("Drawer Access Settings", WikiDestination.Cosmetics("drawer_layout")),
                WikiActionLink("Floating Drawer Button", WikiDestination.Cosmetics("floating_drawer_button")),
              ),
            tip = "The floating button automatically hides during Specific App Blocking (blocklist) sessions since your normal home screen stays open.",
          ),
          WikiSection(
            id = "dr_organize",
            heading = "Folders, Hidden Items, Sorting & Search",
            body =
              "Each Allowlist supports its own custom drawer layout profile. Group essential tools into folders, tuck rarely used utility apps into Hidden, and add or remove apps right inside the organizer.",
            steps =
              listOf(
                "Open Cosmetics → Drawer Layout Organizer (or tap Edit Drawer Layout inside any Allowlist).",
                "Select which Allowlist layout profile you want to customize.",
                "Create folders, move apps in or out, reorder items, or mark items as Hidden (still reachable via the subtle Hidden button at the bottom of the drawer).",
                "When your drawer has more than 6 allowed apps, a pinned Search apps bar with match highlighting and up/down arrows appears automatically.",
              ),
            links =
              listOf(
                WikiActionLink("Drawer Layout Organizer", WikiDestination.DrawerOrganizer()),
                WikiActionLink("Layout Profiles", WikiDestination.DrawerOrganizer("drawer_profiles")),
              ),
          ),
        ),
    ),
    WikiChapter(
      id = "widgets_tile",
      number = 6,
      title = "Widgets & Quick Settings Tile",
      shortChipLabel = "Widgets",
      categoryTag = "ACCESS",
      summary = "One-tap home screen widgets, quick lock menu & Android Quick Tile",
      iconKey = WikiIconKey.WIDGETS,
      sections =
        listOf(
          WikiSection(
            id = "wt_widgets",
            heading = "Home Screen Widgets & Quick Lock Menu",
            body =
              "Start focus sessions directly from your Android home screen without opening Allagí first. Configurable widgets let you pick a specific app list and duration or open a compact Quick Lock menu.",
            steps =
              listOf(
                "Long-press an empty space on your phone's home screen and tap Widgets.",
                "Scroll to Allagí and drag your preferred widget onto the home screen.",
                "Pick the target duration and app list in the widget setup screen.",
                "Tap the widget anytime to start locking immediately or view live status.",
              ),
            links =
              listOf(
                WikiActionLink("Quick Tile & Widgets", WikiDestination.Cosmetics("quick_tile_widgets")),
                WikiActionLink("Quick Lock Presets", WikiDestination.Cosmetics("quick_lock_presets")),
              ),
          ),
          WikiSection(
            id = "wt_tile",
            heading = "Android Quick Settings Tile",
            body =
              "Add the Allagí tile to your phone's pull-down Quick Settings panel for instant one-swipe locking from anywhere on your device.",
            steps =
              listOf(
                "Swipe down twice from the top of your screen to expand Quick Settings.",
                "Tap the pencil / Edit button.",
                "Find the Allagí tile in the inactive list and drag it into your active tiles.",
              ),
            links = listOf(WikiActionLink("Quick Tile Info in Cosmetics", WikiDestination.Cosmetics("quick_tile_widgets"))),
          ),
        ),
    ),
    WikiChapter(
      id = "stats",
      number = 7,
      title = "Stats & Screen Time",
      shortChipLabel = "Stats",
      categoryTag = "INSIGHTS",
      summary = "Streaks, persistent timeframes, donut chart, baseline & Tracked Apps",
      iconKey = WikiIconKey.STATS,
      sections =
        listOf(
          WikiSection(
            id = "st_overview",
            heading = "Lock Streaks, Activity Bars & Donut Breakdown",
            body =
              "The Stats tab tracks your consistency and shows how much phone time you've reclaimed. Allagí remembers your chosen screen time window (Today / 7 Days / 30 Days) and lock activity chart span (7d / 14d) across app restarts and JSON backups.",
            steps =
              listOf(
                "Open the Stats tab to view active focus streak, blocked-app interceptions, and total locked hours.",
                "Tap any bar in the 7d / 14d lock activity chart to inspect that exact day's lock totals.",
                "Grant Usage Access to unlock the round Screen Time donut chart, event-accurate per-app rankings, and your before-vs-after daily average comparison.",
              ),
            links =
              listOf(
                WikiActionLink("Open Stats Tab", WikiDestination.MainTab("stats")),
                WikiActionLink("Grant Usage Access", WikiDestination.Setup),
              ),
          ),
          WikiSection(
            id = "st_tracked_apps",
            heading = "Tracked Apps Filter (Excluding Apps)",
            body =
              "Every installed app—including Allagí itself—is included in Screen Time totals by default. Exclude always-on background tools, GPS navigation, or specific apps so your donut chart reflects the screen time you care about.",
            steps =
              listOf(
                "Open Stats → Tracked Apps (or tap the link below).",
                "Use the pinned Search apps bar, sort by Most used or A–Z, or toggle All system / Excluded chips.",
                "Switch off any app to exclude it immediately, or tap Turn All On to reset.",
              ),
            links =
              listOf(
                WikiActionLink("Tracked Apps Filter", WikiDestination.StatsAppFilter),
              ),
            tip = "You can also reset your usage baseline window inside Stats anytime you want a fresh before-vs-after starting point.",
          ),
        ),
    ),
  )

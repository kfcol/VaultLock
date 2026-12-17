package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AppFilterMode(val storageKey: String, val displayLabel: String) {
  ALLOWLIST("ALLOWLIST", "Allow Only Selected"),
  BLOCKLIST("BLOCKLIST", "Specific App Blocking");

  companion object {
    fun fromStorageKey(key: String?): AppFilterMode =
      entries.firstOrNull { it.storageKey == key } ?: ALLOWLIST
  }
}

enum class BlocklistBlockAction(val storageKey: String, val displayLabel: String) {
  FULLSCREEN_POPUP("FULLSCREEN_POPUP", "Fullscreen Popup"),
  GO_HOME_AND_CLOSE("GO_HOME_AND_CLOSE", "Return to Home Screen");

  companion object {
    fun fromStorageKey(key: String?): BlocklistBlockAction =
      entries.firstOrNull { it.storageKey == key } ?: FULLSCREEN_POPUP
  }
}

enum class SettingsPageBlockerScope(val storageKey: String, val displayLabel: String) {
  ALWAYS("ALWAYS", "Always (24/7)"),
  DURING_LOCK("DURING_LOCK", "During Active Lock Only");

  companion object {
    fun fromStorageKey(key: String?): SettingsPageBlockerScope =
      entries.firstOrNull { it.storageKey == key } ?: ALWAYS
  }
}

enum class TimeFormatPreference(val storageKey: String, val displayLabel: String) {
  SYSTEM("SYSTEM", "Phone Setting"),
  H12("H12", "12-Hour (AM/PM)"),
  H24("H24", "24-Hour (Military)");

  companion object {
    fun fromStorageKey(key: String?): TimeFormatPreference =
      entries.firstOrNull { it.storageKey == key } ?: SYSTEM
  }
}

enum class DrawerAccessMode(val storageKey: String, val displayLabel: String) {
  NOTIFICATION_ONLY("NOTIFICATION_ONLY", "Notification Only"),
  FLOATING_BUTTON_ONLY("FLOATING_BUTTON_ONLY", "Floating Button Only"),
  BOTH("BOTH", "Both");

  val showsFloatingButton: Boolean
    get() = this == FLOATING_BUTTON_ONLY || this == BOTH

  val showsNotificationDrawerShortcut: Boolean
    get() = this == NOTIFICATION_ONLY || this == BOTH

  companion object {
    fun fromStorageKey(key: String?): DrawerAccessMode =
      entries.firstOrNull { it.storageKey == key } ?: NOTIFICATION_ONLY
  }
}

enum class AllowlistScope(val storageKey: String, val displayTitle: String) {
  LOCK_NOW("LOCK_NOW", "Lock Now"),
  SCHEDULED("SCHEDULED", "Scheduled"),
  LOCK_NOW_BLOCKED("LOCK_NOW_BLOCKED", "Lock Now Blocked"),
  SCHEDULED_BLOCKED("SCHEDULED_BLOCKED", "Scheduled Blocked");

  companion object {
    const val CUSTOM_SCHEDULE_PREFIX = "SCHEDULE_"
    const val CUSTOM_SCHEDULE_BLOCKED_PREFIX = "SCHEDULE_BLOCKED_"
    const val CUSTOM_LIST_PREFIX = "LIST_"

    fun listScopeKey(listId: Long): String = "$CUSTOM_LIST_PREFIX$listId"

    fun parseListId(scopeKey: String): Long? =
      scopeKey
        .takeIf { it.startsWith(CUSTOM_LIST_PREFIX) }
        ?.removePrefix(CUSTOM_LIST_PREFIX)
        ?.toLongOrNull()

    fun scheduleScopeKey(scheduleId: Long): String = "$CUSTOM_SCHEDULE_PREFIX$scheduleId"

    fun scheduleBlockedScopeKey(scheduleId: Long): String =
      "$CUSTOM_SCHEDULE_BLOCKED_PREFIX$scheduleId"

    fun parseScheduleId(scopeKey: String): Long? =
      when {
        scopeKey.startsWith(CUSTOM_SCHEDULE_BLOCKED_PREFIX) -> null
        scopeKey.startsWith(CUSTOM_SCHEDULE_PREFIX) ->
          scopeKey.removePrefix(CUSTOM_SCHEDULE_PREFIX).toLongOrNull()
        else -> null
      }

    fun parseBlockedScheduleId(scopeKey: String): Long? =
      scopeKey
        .takeIf { it.startsWith(CUSTOM_SCHEDULE_BLOCKED_PREFIX) }
        ?.removePrefix(CUSTOM_SCHEDULE_BLOCKED_PREFIX)
        ?.toLongOrNull()

    fun isBlockedScope(scopeKey: String): Boolean =
      scopeKey == LOCK_NOW_BLOCKED.storageKey ||
        scopeKey == SCHEDULED_BLOCKED.storageKey ||
        scopeKey.startsWith(CUSTOM_SCHEDULE_BLOCKED_PREFIX)
  }
}

enum class AppListMode(val storageKey: String, val displayLabel: String) {
  ALLOWLIST("ALLOWLIST", "Allow Only Selected"),
  BLOCKLIST("BLOCKLIST", "Specific App Blocking"),
  PAUSE_TO_OPEN("PAUSE_TO_OPEN", "Pause-to-Open");

  companion object {
    fun fromStorageKey(key: String?): AppListMode =
      entries.firstOrNull { it.storageKey == key } ?: ALLOWLIST
  }
}

enum class BudgetExceededAction(val storageKey: String, val displayLabel: String) {
  BLOCKLIST("BLOCKLIST", "Block Until Reset"),
  PAUSE_PROMPT("PAUSE_PROMPT", "Mindful Pause"),
  RETURN_HOME("RETURN_HOME", "Go Home");

  companion object {
    fun fromStorageKey(key: String?): BudgetExceededAction =
      entries.firstOrNull { it.storageKey == key } ?: BLOCKLIST
  }
}

enum class AllowlistEnforcementAction(val storageKey: String, val displayLabel: String) {
  LOCK_SCREEN("LOCK_SCREEN", "Lock Screen"),
  OPEN_DRAWER("OPEN_DRAWER", "Open App Drawer"),
  LOCKED_POPUP_AND_DRAWER("LOCKED_POPUP_AND_DRAWER", "Locked Popup + Drawer");

  companion object {
    fun fromStorageKey(key: String?): AllowlistEnforcementAction =
      entries.firstOrNull { it.storageKey == key } ?: LOCK_SCREEN
  }
}

enum class AutoBlockNewInstallsMode(val storageKey: String, val displayLabel: String) {
  ALLOWLIST_ONLY("ALLOWLIST_ONLY", "Quarantine Until Released"),
  ADD_TO_BLOCKLIST("ADD_TO_BLOCKLIST", "Add to Active Blocklist"),
  REQUIRE_UNLOCK("REQUIRE_UNLOCK", "Require Unlock");

  companion object {
    fun fromStorageKey(key: String?): AutoBlockNewInstallsMode =
      entries.firstOrNull { it.storageKey == key } ?: ALLOWLIST_ONLY
  }
}

enum class HapticFeedbackMode(val storageKey: String, val displayLabel: String) {
  OFF("OFF", "Off"),
  SUBTLE("SUBTLE", "Subtle"),
  NORMAL("NORMAL", "Normal"),
  STRONG("STRONG", "Strong");

  companion object {
    fun fromStorageKey(key: String?): HapticFeedbackMode =
      entries.firstOrNull { it.storageKey == key } ?: NORMAL
  }
}

enum class NotificationMuteMode(val storageKey: String, val displayLabel: String) {
  OFF("OFF", "Off"),
  MUTE_AND_HOLD("MUTE_AND_HOLD", "Mute & Release After Lock"),
  SYSTEM_DND("SYSTEM_DND", "System DND Sync");

  companion object {
    fun fromStorageKey(key: String?): NotificationMuteMode =
      entries.firstOrNull { it.storageKey == key } ?: OFF
  }
}

enum class CardTagColorOption(val storageKey: String, val label: String, val colorHex: Long) {
  BLUE("BLUE", "Cobalt", 0xFF2563EB),
  INDIGO("INDIGO", "Indigo", 0xFF4F46E5),
  TEAL("TEAL", "Teal", 0xFF0D9488),
  EMERALD("EMERALD", "Emerald", 0xFF059669),
  AMBER("AMBER", "Amber", 0xFFD97706),
  CORAL("CORAL", "Coral", 0xFFEA580C),
  CRIMSON("CRIMSON", "Crimson", 0xFFDC2626),
  VIOLET("VIOLET", "Violet", 0xFF7C3AED);

  companion object {
    fun fromStorageKey(key: String?): CardTagColorOption? =
      entries.firstOrNull { it.storageKey == key }
  }
}

enum class CardTagIconOption(val storageKey: String, val label: String) {
  WORK("WORK", "Work"),
  STUDY("STUDY", "Study"),
  SLEEP("SLEEP", "Sleep"),
  GYM("GYM", "Gym"),
  SOCIAL("SOCIAL", "Social"),
  GAMING("GAMING", "Gaming"),
  SHIELD("SHIELD", "Shield"),
  STAR("STAR", "Star");

  companion object {
    fun fromStorageKey(key: String?): CardTagIconOption? =
      entries.firstOrNull { it.storageKey == key }
  }
}

@Immutable
@Entity(tableName = "app_lists")
data class AppListEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val isBlocklistMode: Boolean = false,
  val createdAtMillis: Long = System.currentTimeMillis(),
  val drawerSortMode: String = DrawerSortMode.CUSTOM.storageKey,
  val sortOrder: Int = Int.MAX_VALUE,
  val listMode: String = AppListMode.ALLOWLIST.storageKey,
  val dailyBudgetMinutes: Int = 0,
  val budgetAction: String = BudgetExceededAction.BLOCKLIST.storageKey,
  val dailyLaunchLimit: Int = 0,
  val maxMinutesPerLaunch: Int = 0,
  val pauseBeforeOpenSeconds: Int = 10,
  val pauseDurationChoices: String = "2,5,10,15",
  val pauseCustomMessage: String = "",
  val colorTagKey: String? = null,
  val iconTagKey: String? = null,
) {
  fun resolvedDrawerSortMode(): DrawerSortMode = DrawerSortMode.fromStorageKey(drawerSortMode)

  fun resolvedListMode(): AppListMode =
    when {
      listMode == AppListMode.PAUSE_TO_OPEN.storageKey -> AppListMode.PAUSE_TO_OPEN
      isBlocklistMode || listMode == AppListMode.BLOCKLIST.storageKey -> AppListMode.BLOCKLIST
      else -> AppListMode.fromStorageKey(listMode)
    }

  fun resolvedBudgetAction(): BudgetExceededAction =
    BudgetExceededAction.fromStorageKey(budgetAction)
}

@Immutable
@Entity(tableName = "allowed_apps", primaryKeys = ["packageName", "scope"])
data class AllowedAppEntity(
  val packageName: String,
  val scope: String = AllowlistScope.LOCK_NOW.storageKey,
  val addedAtMillis: Long = System.currentTimeMillis(),
)

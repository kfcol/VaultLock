package com.example.data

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

@Entity(tableName = "app_lists")
data class AppListEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val isBlocklistMode: Boolean = false,
  val createdAtMillis: Long = System.currentTimeMillis(),
  val drawerSortMode: String = DrawerSortMode.CUSTOM.storageKey,
) {
  fun resolvedDrawerSortMode(): DrawerSortMode = DrawerSortMode.fromStorageKey(drawerSortMode)
}

@Entity(tableName = "allowed_apps", primaryKeys = ["packageName", "scope"])
data class AllowedAppEntity(
  val packageName: String,
  val scope: String = AllowlistScope.LOCK_NOW.storageKey,
  val addedAtMillis: Long = System.currentTimeMillis(),
)

package com.example.data

import androidx.room.Entity

enum class AppFilterMode(val storageKey: String, val displayLabel: String) {
  ALLOWLIST("ALLOWLIST", "Allow Only Selected"),
  BLOCKLIST("BLOCKLIST", "Specific App Blocking");

  companion object {
    fun fromStorageKey(key: String?): AppFilterMode =
      entries.firstOrNull { it.storageKey == key } ?: ALLOWLIST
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

@Entity(tableName = "allowed_apps", primaryKeys = ["packageName", "scope"])
data class AllowedAppEntity(
  val packageName: String,
  val scope: String = AllowlistScope.LOCK_NOW.storageKey,
  val addedAtMillis: Long = System.currentTimeMillis(),
)

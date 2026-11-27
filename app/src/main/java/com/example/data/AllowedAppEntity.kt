package com.example.data

import androidx.room.Entity

enum class AllowlistScope(val storageKey: String, val displayTitle: String) {
  LOCK_NOW("LOCK_NOW", "Lock Now"),
  SCHEDULED("SCHEDULED", "Scheduled");

  companion object {
    const val CUSTOM_SCHEDULE_PREFIX = "SCHEDULE_"

    fun scheduleScopeKey(scheduleId: Long): String = "$CUSTOM_SCHEDULE_PREFIX$scheduleId"

    fun parseScheduleId(scopeKey: String): Long? =
      scopeKey.removePrefix(CUSTOM_SCHEDULE_PREFIX)
        .takeIf { scopeKey.startsWith(CUSTOM_SCHEDULE_PREFIX) }
        ?.toLongOrNull()
  }
}

@Entity(tableName = "allowed_apps", primaryKeys = ["packageName", "scope"])
data class AllowedAppEntity(
  val packageName: String,
  val scope: String = AllowlistScope.LOCK_NOW.storageKey,
  val addedAtMillis: Long = System.currentTimeMillis(),
)

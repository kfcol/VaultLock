package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "schedules")
data class ScheduleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val label: String,
  val daysMask: Int,
  val startMinutes: Int,
  val endMinutes: Int,
  val enabled: Boolean = true,
  val lockAtStart: Boolean = true,
  val reminderMinutesBefore: Int = 0,
  val useCustomAllowlist: Boolean = false,
  val isBlocklistMode: Boolean = false,
  val enabledSinceMillis: Long = 0L,
  val appListId: Long? = null,
  val extraDays: Int = 0,
) {
  val crossesMidnight: Boolean
    get() = startMinutes > endMinutes

  val isMultiDay: Boolean
    get() = extraDays > 0
}

@Entity(tableName = "lock_session")
data class LockSessionEntity(
  @PrimaryKey val id: Int = SINGLETON_ID,
  val endTimeMillis: Long,
  val startedAtMillis: Long,
  val durationMinutes: Int,
) {
  companion object {
    const val SINGLETON_ID = 1
  }
}

@Entity(tableName = "lock_day_stats")
data class LockDayStatEntity(
  @PrimaryKey val dayKey: String, // YYYY-MM-DD in local timezone
  val lockedMillis: Long = 0L,
  val completedSessions: Int = 0,
  val blockedAttempts: Int = 0,
  val hadLockSuccess: Boolean = false,
)

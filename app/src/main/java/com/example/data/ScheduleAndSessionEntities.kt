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
  val requireAccountabilityPassword: Boolean = false,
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

@Entity(tableName = "lock_log_sessions")
data class LockLogSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val sessionType: String, // LOCK_NOW or SCHEDULED
  val sessionTitle: String,
  val scheduleId: Long? = null,
  val listName: String = "",
  val isBlocklistMode: Boolean = false,
  val startedAtMillis: Long,
  val plannedEndAtMillis: Long? = null,
  val endedAtMillis: Long? = null,
  val endReason: String? = null,
) {
  companion object {
    const val TYPE_LOCK_NOW = "LOCK_NOW"
    const val TYPE_SCHEDULED = "SCHEDULED"
  }
}

@Entity(
  tableName = "lock_log_events",
  foreignKeys = [
    androidx.room.ForeignKey(
      entity = LockLogSessionEntity::class,
      parentColumns = ["id"],
      childColumns = ["sessionId"],
      onDelete = androidx.room.ForeignKey.CASCADE,
    )
  ],
  indices = [androidx.room.Index(value = ["sessionId"])],
)
data class LockLogEventEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val sessionId: Long,
  val occurredAtMillis: Long,
  val triggerKind: String,
  val sourceEvent: String,
  val triggerPackage: String? = null,
  val triggerAppLabel: String? = null,
  val enforcementAction: String,
  val detail: String = "",
)

data class LockLogSessionWithEvents(
  @androidx.room.Embedded val session: LockLogSessionEntity,
  @androidx.room.Relation(
    parentColumn = "id",
    entityColumn = "sessionId",
  )
  val events: List<LockLogEventEntity>,
)


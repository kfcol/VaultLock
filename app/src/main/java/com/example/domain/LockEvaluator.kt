package com.example.domain

import com.example.data.AllowlistScope
import com.example.data.AppFilterMode
import com.example.data.AppListEntity
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import java.util.Calendar

data class ActiveLockState(
  val isLockNowActive: Boolean = false,
  val lockNowEndTimeMillis: Long = 0L,
  val activeSchedule: ScheduleEntity? = null,
  val effectiveAllowlistScope: AllowlistScope = AllowlistScope.LOCK_NOW,
  val effectiveAllowlistScopeKey: String = AllowlistScope.LOCK_NOW.storageKey,
  val isBlocklistMode: Boolean = false,
  val activeListId: Long? = null,
  val activeListName: String? = null,
) {
  val isAnyLockActive: Boolean
    get() = isLockNowActive || activeSchedule != null
}

object LockEvaluator {

  fun isScheduleActiveAt(schedule: ScheduleEntity, calendar: Calendar): Boolean {
    if (!schedule.enabled || schedule.daysMask == 0) return false

    val today = Weekday.fromCalendarDay(calendar.get(Calendar.DAY_OF_WEEK))
    val yesterday = Weekday.previousDay(today)
    val currentMinutes =
      calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)

    val start = schedule.startMinutes
    val end = schedule.endMinutes

    return when {
      start == end -> Weekday.isDaySelected(schedule.daysMask, today)
      start < end -> {
        Weekday.isDaySelected(schedule.daysMask, today) &&
          currentMinutes >= start &&
          currentMinutes < end
      }
      else -> {
        // Window crosses midnight (e.g., 22:00 -> 07:00)
        val activeFromTodayStart =
          Weekday.isDaySelected(schedule.daysMask, today) && currentMinutes >= start
        val activeFromYesterdayWrap =
          Weekday.isDaySelected(schedule.daysMask, yesterday) && currentMinutes < end
        activeFromTodayStart || activeFromYesterdayWrap
      }
    }
  }

  fun evaluateActiveLock(
    lockSession: LockSessionEntity?,
    schedules: List<ScheduleEntity>,
    nowMillis: Long,
    separateAllowlists: Boolean = false,
    lockNowFilterMode: AppFilterMode = AppFilterMode.ALLOWLIST,
    appLists: List<AppListEntity> = emptyList(),
    lockNowSelectedListId: Long? = null,
    defaultAppListId: Long? = null,
  ): ActiveLockState {
    val isLockNow = lockSession != null && lockSession.endTimeMillis > nowMillis
    val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val activeSchedule = schedules.firstOrNull { isScheduleActiveAt(it, calendar) }

    val listsById = appLists.associateBy { it.id }

    if (isLockNow) {
      val resolvedList =
        lockNowSelectedListId?.let { listsById[it] }
          ?: defaultAppListId?.let { listsById[it] }
          ?: appLists.firstOrNull()
      if (resolvedList != null) {
        return ActiveLockState(
          isLockNowActive = true,
          lockNowEndTimeMillis = lockSession!!.endTimeMillis,
          activeSchedule = activeSchedule,
          effectiveAllowlistScope =
            if (resolvedList.isBlocklistMode) AllowlistScope.LOCK_NOW_BLOCKED
            else AllowlistScope.LOCK_NOW,
          effectiveAllowlistScopeKey = AllowlistScope.listScopeKey(resolvedList.id),
          isBlocklistMode = resolvedList.isBlocklistMode,
          activeListId = resolvedList.id,
          activeListName = resolvedList.name,
        )
      }
    } else if (activeSchedule != null) {
      val resolvedList =
        activeSchedule.appListId?.let { listsById[it] }
          ?: defaultAppListId?.let { listsById[it] }
      if (resolvedList != null) {
        return ActiveLockState(
          isLockNowActive = false,
          lockNowEndTimeMillis = 0L,
          activeSchedule = activeSchedule,
          effectiveAllowlistScope =
            if (resolvedList.isBlocklistMode) AllowlistScope.SCHEDULED_BLOCKED
            else AllowlistScope.SCHEDULED,
          effectiveAllowlistScopeKey = AllowlistScope.listScopeKey(resolvedList.id),
          isBlocklistMode = resolvedList.isBlocklistMode,
          activeListId = resolvedList.id,
          activeListName = resolvedList.name,
        )
      }
    }

    val isBlocklistMode =
      when {
        isLockNow -> lockNowFilterMode == AppFilterMode.BLOCKLIST
        activeSchedule != null -> activeSchedule.isBlocklistMode
        else -> false
      }

    val effectiveScope =
      when {
        isLockNow && isBlocklistMode -> AllowlistScope.LOCK_NOW_BLOCKED
        isLockNow -> AllowlistScope.LOCK_NOW
        activeSchedule != null && (separateAllowlists || activeSchedule.useCustomAllowlist) && isBlocklistMode ->
          AllowlistScope.SCHEDULED_BLOCKED
        activeSchedule != null && (separateAllowlists || activeSchedule.useCustomAllowlist) ->
          AllowlistScope.SCHEDULED
        isBlocklistMode -> AllowlistScope.LOCK_NOW_BLOCKED
        else -> AllowlistScope.LOCK_NOW
      }

    val effectiveScopeKey =
      when {
        isLockNow && isBlocklistMode -> AllowlistScope.LOCK_NOW_BLOCKED.storageKey
        isLockNow -> AllowlistScope.LOCK_NOW.storageKey
        activeSchedule != null && activeSchedule.useCustomAllowlist && isBlocklistMode ->
          AllowlistScope.scheduleBlockedScopeKey(activeSchedule.id)
        activeSchedule != null && activeSchedule.useCustomAllowlist ->
          AllowlistScope.scheduleScopeKey(activeSchedule.id)
        activeSchedule != null && separateAllowlists && isBlocklistMode ->
          AllowlistScope.SCHEDULED_BLOCKED.storageKey
        activeSchedule != null && separateAllowlists -> AllowlistScope.SCHEDULED.storageKey
        isBlocklistMode -> AllowlistScope.LOCK_NOW_BLOCKED.storageKey
        else -> AllowlistScope.LOCK_NOW.storageKey
      }

    return ActiveLockState(
      isLockNowActive = isLockNow,
      lockNowEndTimeMillis = if (isLockNow) lockSession!!.endTimeMillis else 0L,
      activeSchedule = activeSchedule,
      effectiveAllowlistScope = effectiveScope,
      effectiveAllowlistScopeKey = effectiveScopeKey,
      isBlocklistMode = isBlocklistMode,
    )
  }

  fun computeNextStartTimeMillis(schedule: ScheduleEntity, nowMillis: Long): Long? {
    if (!schedule.enabled || schedule.daysMask == 0) return null
    val startHour = schedule.startMinutes / 60
    val startMin = schedule.startMinutes % 60

    val probe =
      Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        set(Calendar.HOUR_OF_DAY, startHour)
        set(Calendar.MINUTE, startMin)
      }

    for (dayOffset in 0..7) {
      val candidate =
        (probe.clone() as Calendar).apply {
          if (dayOffset > 0) add(Calendar.DAY_OF_YEAR, dayOffset)
        }
      val weekday = Weekday.fromCalendarDay(candidate.get(Calendar.DAY_OF_WEEK))
      if (
        Weekday.isDaySelected(schedule.daysMask, weekday) &&
          candidate.timeInMillis > nowMillis + 1_000L
      ) {
        return candidate.timeInMillis
      }
    }
    return null
  }

  fun computeNextReminderTimeMillis(schedule: ScheduleEntity, nowMillis: Long): Long? {
    if (!schedule.enabled || schedule.daysMask == 0 || schedule.reminderMinutesBefore <= 0) {
      return null
    }
    val reminderOffsetMillis = schedule.reminderMinutesBefore * 60_000L
    val startHour = schedule.startMinutes / 60
    val startMin = schedule.startMinutes % 60

    val probe =
      Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        set(Calendar.HOUR_OF_DAY, startHour)
        set(Calendar.MINUTE, startMin)
      }

    for (dayOffset in 0..8) {
      val startCandidate =
        (probe.clone() as Calendar).apply {
          if (dayOffset > 0) add(Calendar.DAY_OF_YEAR, dayOffset)
        }
      val weekday = Weekday.fromCalendarDay(startCandidate.get(Calendar.DAY_OF_WEEK))
      val reminderTriggerMillis = startCandidate.timeInMillis - reminderOffsetMillis
      if (
        Weekday.isDaySelected(schedule.daysMask, weekday) &&
          reminderTriggerMillis > nowMillis + 1_000L
      ) {
        return reminderTriggerMillis
      }
    }
    return null
  }
}

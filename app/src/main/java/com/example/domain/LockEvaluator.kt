package com.example.domain

import com.example.data.AllowlistScope
import com.example.data.AppFilterMode
import com.example.data.AppListEntity
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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

  val isScreenLockModeActive: Boolean
    get() = isAnyLockActive && !isBlocklistMode
}

object LockEvaluator {

  fun baseWindowMinutes(startMinutes: Int, endMinutes: Int): Int =
    when {
      startMinutes == endMinutes -> STANDARD_MAX_DURATION_MINUTES
      startMinutes < endMinutes -> endMinutes - startMinutes
      else -> (STANDARD_MAX_DURATION_MINUTES - startMinutes) + endMinutes
    }

  fun totalDurationMinutes(schedule: ScheduleEntity): Int {
    val extra = schedule.extraDays.coerceIn(0, MAX_SCHEDULE_EXTRA_DAYS)
    return extra * STANDARD_MAX_DURATION_MINUTES +
      baseWindowMinutes(schedule.startMinutes, schedule.endMinutes)
  }

  fun isScheduleActiveAt(
    schedule: ScheduleEntity,
    calendar: Calendar,
    allowExtendedLockDuration: Boolean = true,
  ): Boolean {
    if (!schedule.enabled || schedule.daysMask == 0) return false
    if (!allowExtendedLockDuration && schedule.isMultiDay) return false

    val today = Weekday.fromCalendarDay(calendar.get(Calendar.DAY_OF_WEEK))
    val currentMinutes =
      calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    val start = schedule.startMinutes
    val end = schedule.endMinutes

    if (!schedule.isMultiDay) {
      val yesterday = Weekday.previousDay(today)
      return when {
        start == end -> Weekday.isDaySelected(schedule.daysMask, today)
        start < end -> {
          Weekday.isDaySelected(schedule.daysMask, today) &&
            currentMinutes >= start &&
            currentMinutes < end
        }
        else -> {
          val activeFromTodayStart =
            Weekday.isDaySelected(schedule.daysMask, today) && currentMinutes >= start
          val activeFromYesterdayWrap =
            Weekday.isDaySelected(schedule.daysMask, yesterday) && currentMinutes < end
          activeFromTodayStart || activeFromYesterdayWrap
        }
      }
    }

    val totalDuration = totalDurationMinutes(schedule)
    val maxLookbackDays = (totalDuration / STANDARD_MAX_DURATION_MINUTES) + 1
    for (dayLookback in 0..maxLookbackDays) {
      val candidateCal =
        (calendar.clone() as Calendar).apply {
          if (dayLookback > 0) add(Calendar.DAY_OF_YEAR, -dayLookback)
        }
      val startWeekday = Weekday.fromCalendarDay(candidateCal.get(Calendar.DAY_OF_WEEK))
      if (Weekday.isDaySelected(schedule.daysMask, startWeekday)) {
        val elapsedMinutes = dayLookback * STANDARD_MAX_DURATION_MINUTES + currentMinutes - start
        if (elapsedMinutes in 0 until totalDuration) {
          return true
        }
      }
    }
    return false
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
    allowExtendedLockDuration: Boolean = true,
  ): ActiveLockState {
    val isLockNow = lockSession != null && lockSession.endTimeMillis > nowMillis
    val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val activeSchedule =
      schedules.firstOrNull { isScheduleActiveAt(it, calendar, allowExtendedLockDuration) }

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

  fun computeNextStartTimeMillis(
    schedule: ScheduleEntity,
    nowMillis: Long,
    allowExtendedLockDuration: Boolean = true,
  ): Long? {
    if (!schedule.enabled || schedule.daysMask == 0) return null
    if (!allowExtendedLockDuration && schedule.isMultiDay) return null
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

  fun computeNextReminderTimeMillis(
    schedule: ScheduleEntity,
    nowMillis: Long,
    allowExtendedLockDuration: Boolean = true,
  ): Long? {
    if (!schedule.enabled || schedule.daysMask == 0 || schedule.reminderMinutesBefore <= 0) {
      return null
    }
    if (!allowExtendedLockDuration && schedule.isMultiDay) return null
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

  fun computeActiveScheduleEndTimeMillis(
    schedule: ScheduleEntity,
    nowMillis: Long,
    allowExtendedLockDuration: Boolean = true,
  ): Long? {
    val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
    if (!isScheduleActiveAt(schedule, calendar, allowExtendedLockDuration)) return null
    val currentMinutes =
      calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    val start = schedule.startMinutes
    val end = schedule.endMinutes

    if (!schedule.isMultiDay) {
      val endCalendar =
        (calendar.clone() as Calendar).apply {
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
          when {
            start == end -> {
              add(Calendar.DAY_OF_YEAR, 1)
              set(Calendar.HOUR_OF_DAY, end / 60)
              set(Calendar.MINUTE, end % 60)
            }
            start < end -> {
              set(Calendar.HOUR_OF_DAY, end / 60)
              set(Calendar.MINUTE, end % 60)
            }
            currentMinutes >= start -> {
              add(Calendar.DAY_OF_YEAR, 1)
              set(Calendar.HOUR_OF_DAY, end / 60)
              set(Calendar.MINUTE, end % 60)
            }
            else -> {
              set(Calendar.HOUR_OF_DAY, end / 60)
              set(Calendar.MINUTE, end % 60)
            }
          }
        }
      return endCalendar.timeInMillis
    }

    val extraDays = schedule.extraDays.coerceIn(0, MAX_SCHEDULE_EXTRA_DAYS)
    val totalDuration = totalDurationMinutes(schedule)
    val maxLookbackDays = (totalDuration / STANDARD_MAX_DURATION_MINUTES) + 1
    val endOffsetFromStartDay = extraDays + (if (start >= end) 1 else 0)
    var latestEndMillis: Long? = null

    for (dayLookback in 0..maxLookbackDays) {
      val startDateCal =
        (calendar.clone() as Calendar).apply {
          if (dayLookback > 0) add(Calendar.DAY_OF_YEAR, -dayLookback)
        }
      val startWeekday = Weekday.fromCalendarDay(startDateCal.get(Calendar.DAY_OF_WEEK))
      if (!Weekday.isDaySelected(schedule.daysMask, startWeekday)) continue
      val elapsedMinutes = dayLookback * STANDARD_MAX_DURATION_MINUTES + currentMinutes - start
      if (elapsedMinutes in 0 until totalDuration) {
        val candidateEnd =
          (startDateCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, endOffsetFromStartDay)
            set(Calendar.HOUR_OF_DAY, end / 60)
            set(Calendar.MINUTE, end % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
          }
        val endMillis = candidateEnd.timeInMillis
        if (latestEndMillis == null || endMillis > latestEndMillis) {
          latestEndMillis = endMillis
        }
      }
    }
    return latestEndMillis
  }

  fun computeActiveScheduleRemainingMillis(
    schedule: ScheduleEntity,
    nowMillis: Long,
    allowExtendedLockDuration: Boolean = true,
  ): Long {
    val endMillis =
      computeActiveScheduleEndTimeMillis(schedule, nowMillis, allowExtendedLockDuration)
        ?: return 0L
    return (endMillis - nowMillis).coerceAtLeast(0L)
  }

  fun resolveUniqueScheduleName(
    rawName: String,
    existingSchedules: List<ScheduleEntity>,
    excludeScheduleId: Long = 0L,
  ): String {
    val base = rawName.trim().ifBlank { "Schedule" }
    val takenLower =
      existingSchedules
        .asSequence()
        .filter { excludeScheduleId == 0L || it.id != excludeScheduleId }
        .map { it.label.trim().ifBlank { "Schedule" }.lowercase(Locale.ROOT) }
        .toSet()

    if (!takenLower.contains(base.lowercase(Locale.ROOT))) {
      return base
    }
    var counter = 2
    while (takenLower.contains("$base ($counter)".lowercase(Locale.ROOT))) {
      counter++
    }
    return "$base ($counter)"
  }

  fun formatScheduleActiveUntilLabel(
    schedule: ScheduleEntity,
    nowMillis: Long = System.currentTimeMillis(),
    allowExtendedLockDuration: Boolean = true,
    is24Hour: Boolean = false,
  ): String {
    if (!schedule.isMultiDay) {
      return "Until ${formatMinutesAsTime(schedule.endMinutes, is24Hour)}"
    }
    val endMillis =
      computeActiveScheduleEndTimeMillis(schedule, nowMillis, allowExtendedLockDuration)
        ?: return "Until ${formatMinutesAsTime(schedule.endMinutes, is24Hour)}"
    val remainingDays = (endMillis - nowMillis).coerceAtLeast(0L) / 86_400_000L
    val fmt =
      if (remainingDays >= 7L) {
        SimpleDateFormat(if (is24Hour) "MMM d, HH:mm" else "MMM d, h:mm a", Locale.getDefault())
      } else {
        SimpleDateFormat(if (is24Hour) "EEE, HH:mm" else "EEE, h:mm a", Locale.getDefault())
      }
    return "Until ${fmt.format(Date(endMillis))}"
  }
}

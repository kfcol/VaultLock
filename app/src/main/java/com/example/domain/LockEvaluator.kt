package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.data.AllowlistEnforcementAction
import com.example.data.AllowlistScope
import com.example.data.AppFilterMode
import com.example.data.AppListEntity
import com.example.data.AppListMode
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Immutable
data class ActiveLockState(
  val isLockNowActive: Boolean = false,
  val lockNowEndTimeMillis: Long = 0L,
  val isStrictNoCancel: Boolean = false,
  val activeSchedule: ScheduleEntity? = null,
  val effectiveAllowlistScope: AllowlistScope = AllowlistScope.LOCK_NOW,
  val effectiveAllowlistScopeKey: String = AllowlistScope.LOCK_NOW.storageKey,
  val isBlocklistMode: Boolean = false,
  val activeListId: Long? = null,
  val activeListName: String? = null,
  val activeListMode: AppListMode = if (isBlocklistMode) AppListMode.BLOCKLIST else AppListMode.ALLOWLIST,
) {
  val isAnyLockActive: Boolean
    get() = isLockNowActive || activeSchedule != null

  val isPauseToOpenModeActive: Boolean
    get() = isAnyLockActive && activeListMode == AppListMode.PAUSE_TO_OPEN

  val isScreenLockModeActive: Boolean
    get() = isAnyLockActive && !isBlocklistMode

  fun resolvedAllowlistAction(defaultAction: AllowlistEnforcementAction): AllowlistEnforcementAction =
    activeSchedule?.resolvedAllowlistAction(defaultAction) ?: defaultAction
}

data class ScheduleReminderOccurrence(
  val startMillis: Long,
  val reminderMillis: Long,
)

object LockEvaluator {

  private const val ONE_DAY_MILLIS = 86_400_000L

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

  /** Civil local epoch day (days since 1970-01-01 in [timeZone]). */
  fun epochDayForMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
    return civilToEpochDay(
      year = cal.get(Calendar.YEAR),
      month1Based = cal.get(Calendar.MONTH) + 1,
      dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
    )
  }

  fun epochDayStartMillis(epochDay: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
    val (year, month1Based, day) = epochDayToCivil(epochDay)
    return Calendar.getInstance(timeZone).run {
      clear()
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month1Based - 1)
      set(Calendar.DAY_OF_MONTH, day)
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      timeInMillis
    }
  }

  fun formatEpochDay(
    epochDay: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): String {
    val startMillis = epochDayStartMillis(epochDay, timeZone)
    val fmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).apply { this.timeZone = timeZone }
    return fmt.format(Date(startMillis))
  }

  fun computeTargetMillisForClockTime(
    hour: Int,
    minute: Int,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
  ): Long {
    val safeHour = hour.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    val cal =
      Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, safeHour)
        set(Calendar.MINUTE, safeMinute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    if (cal.timeInMillis <= nowMillis + 60_000L) {
      cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return cal.timeInMillis
  }

  private fun isStartDayWithinBounds(schedule: ScheduleEntity, startEpochDay: Long): Boolean {
    val minDay = schedule.startDateEpochDay
    val maxDay = schedule.endDateEpochDay
    if (minDay != null && startEpochDay < minDay) return false
    if (maxDay != null && startEpochDay > maxDay) return false
    return true
  }

  private fun isOccurrenceSkipped(
    schedule: ScheduleEntity,
    occurrenceStartMillis: Long,
    nowMillis: Long,
  ): Boolean {
    val skipUntil = schedule.skipUntilMillis
    if (skipUntil <= 0L) return false
    return nowMillis < skipUntil && occurrenceStartMillis <= skipUntil
  }

  fun isScheduleActiveAt(
    schedule: ScheduleEntity,
    calendar: Calendar,
    allowExtendedLockDuration: Boolean = true,
    vacationPauseUntilMillis: Long = 0L,
  ): Boolean {
    if (!schedule.enabled || schedule.daysMask == 0) return false
    if (!allowExtendedLockDuration && schedule.isMultiDay) return false
    val nowMillis = calendar.timeInMillis
    if (vacationPauseUntilMillis > nowMillis) return false

    val today = Weekday.fromCalendarDay(calendar.get(Calendar.DAY_OF_WEEK))
    val currentMinutes =
      calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    val start = schedule.startMinutes
    val end = schedule.endMinutes
    val startHour = start / 60
    val startMinute = start % 60
    val tz = calendar.timeZone

    if (!schedule.isMultiDay) {
      val yesterday = Weekday.previousDay(today)
      val activeFromToday =
        when {
          start == end -> Weekday.isDaySelected(schedule.daysMask, today)
          start < end ->
            Weekday.isDaySelected(schedule.daysMask, today) &&
              currentMinutes >= start &&
              currentMinutes < end
          else -> Weekday.isDaySelected(schedule.daysMask, today) && currentMinutes >= start
        }
      if (activeFromToday) {
        val startCal =
          (calendar.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, startHour)
            set(Calendar.MINUTE, startMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
          }
        val startDay = epochDayForMillis(startCal.timeInMillis, tz)
        if (
          isStartDayWithinBounds(schedule, startDay) &&
            !isOccurrenceSkipped(schedule, startCal.timeInMillis, nowMillis)
        ) {
          return true
        }
      }
      val activeFromYesterdayWrap =
        start > end &&
          Weekday.isDaySelected(schedule.daysMask, yesterday) &&
          currentMinutes < end
      if (activeFromYesterdayWrap) {
        val startCal =
          (calendar.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, startHour)
            set(Calendar.MINUTE, startMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
          }
        val startDay = epochDayForMillis(startCal.timeInMillis, tz)
        if (
          isStartDayWithinBounds(schedule, startDay) &&
            !isOccurrenceSkipped(schedule, startCal.timeInMillis, nowMillis)
        ) {
          return true
        }
      }
      return false
    }

    val totalDuration = totalDurationMinutes(schedule)
    val maxLookbackDays = (totalDuration / STANDARD_MAX_DURATION_MINUTES) + 1
    for (dayLookback in 0..maxLookbackDays) {
      val candidateCal =
        (calendar.clone() as Calendar).apply {
          if (dayLookback > 0) add(Calendar.DAY_OF_YEAR, -dayLookback)
          set(Calendar.HOUR_OF_DAY, startHour)
          set(Calendar.MINUTE, startMinute)
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
        }
      val startWeekday = Weekday.fromCalendarDay(candidateCal.get(Calendar.DAY_OF_WEEK))
      if (Weekday.isDaySelected(schedule.daysMask, startWeekday)) {
        val elapsedMinutes = dayLookback * STANDARD_MAX_DURATION_MINUTES + currentMinutes - start
        val startDay = epochDayForMillis(candidateCal.timeInMillis, tz)
        if (
          elapsedMinutes in 0 until totalDuration &&
            isStartDayWithinBounds(schedule, startDay) &&
            !isOccurrenceSkipped(schedule, candidateCal.timeInMillis, nowMillis)
        ) {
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
    vacationPauseUntilMillis: Long = 0L,
  ): ActiveLockState {
    val isLockNow = lockSession != null && lockSession.endTimeMillis > nowMillis
    val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val activeSchedule =
      schedules.firstOrNull {
        isScheduleActiveAt(
          schedule = it,
          calendar = calendar,
          allowExtendedLockDuration = allowExtendedLockDuration,
          vacationPauseUntilMillis = vacationPauseUntilMillis,
        )
      }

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
          isStrictNoCancel = lockSession.isStrictNoCancel,
          activeSchedule = activeSchedule,
          effectiveAllowlistScope =
            if (resolvedList.isBlocklistMode) AllowlistScope.LOCK_NOW_BLOCKED
            else AllowlistScope.LOCK_NOW,
          effectiveAllowlistScopeKey = AllowlistScope.listScopeKey(resolvedList.id),
          isBlocklistMode = resolvedList.isBlocklistMode,
          activeListId = resolvedList.id,
          activeListName = resolvedList.name,
          activeListMode = resolvedList.resolvedListMode(),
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
          isStrictNoCancel = false,
          activeSchedule = activeSchedule,
          effectiveAllowlistScope =
            if (resolvedList.isBlocklistMode) AllowlistScope.SCHEDULED_BLOCKED
            else AllowlistScope.SCHEDULED,
          effectiveAllowlistScopeKey = AllowlistScope.listScopeKey(resolvedList.id),
          isBlocklistMode = resolvedList.isBlocklistMode,
          activeListId = resolvedList.id,
          activeListName = resolvedList.name,
          activeListMode = resolvedList.resolvedListMode(),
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
      isStrictNoCancel = isLockNow && lockSession?.isStrictNoCancel == true,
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
    vacationPauseUntilMillis: Long = 0L,
  ): Long? {
    if (!schedule.enabled || schedule.daysMask == 0) return null
    if (!allowExtendedLockDuration && schedule.isMultiDay) return null
    val startHour = schedule.startMinutes / 60
    val startMin = schedule.startMinutes % 60
    val tz = TimeZone.getDefault()
    val effectiveEarliest = maxOf(nowMillis + 1_000L, vacationPauseUntilMillis, schedule.skipUntilMillis)
    val maxLookaheadDays =
      if (schedule.startDateEpochDay != null || schedule.endDateEpochDay != null) 366 else 14

    val probe =
      Calendar.getInstance(tz).apply {
        timeInMillis = nowMillis
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        set(Calendar.HOUR_OF_DAY, startHour)
        set(Calendar.MINUTE, startMin)
      }

    for (dayOffset in 0..maxLookaheadDays) {
      val candidate =
        (probe.clone() as Calendar).apply {
          if (dayOffset > 0) add(Calendar.DAY_OF_YEAR, dayOffset)
        }
      val weekday = Weekday.fromCalendarDay(candidate.get(Calendar.DAY_OF_WEEK))
      val startEpochDay = epochDayForMillis(candidate.timeInMillis, tz)
      val maxBound = schedule.endDateEpochDay
      if (maxBound != null && startEpochDay > maxBound) break
      if (
        Weekday.isDaySelected(schedule.daysMask, weekday) &&
          isStartDayWithinBounds(schedule, startEpochDay) &&
          candidate.timeInMillis >= effectiveEarliest
      ) {
        return candidate.timeInMillis
      }
    }
    return null
  }

  fun computeNextReminderOccurrence(
    schedule: ScheduleEntity,
    nowMillis: Long,
    allowExtendedLockDuration: Boolean = true,
    vacationPauseUntilMillis: Long = 0L,
  ): ScheduleReminderOccurrence? {
    if (!schedule.enabled || schedule.daysMask == 0 || schedule.reminderMinutesBefore <= 0) {
      return null
    }
    if (!allowExtendedLockDuration && schedule.isMultiDay) return null
    val reminderOffsetMillis = schedule.reminderMinutesBefore * 60_000L
    val startHour = schedule.startMinutes / 60
    val startMin = schedule.startMinutes % 60
    val tz = TimeZone.getDefault()
    val effectiveStartFloor = maxOf(vacationPauseUntilMillis, schedule.skipUntilMillis)
    val maxLookaheadDays =
      if (schedule.startDateEpochDay != null || schedule.endDateEpochDay != null) 366 else 14

    val probe =
      Calendar.getInstance(tz).apply {
        timeInMillis = nowMillis
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        set(Calendar.HOUR_OF_DAY, startHour)
        set(Calendar.MINUTE, startMin)
      }

    for (dayOffset in 0..maxLookaheadDays) {
      val startCandidate =
        (probe.clone() as Calendar).apply {
          if (dayOffset > 0) add(Calendar.DAY_OF_YEAR, dayOffset)
        }
      val weekday = Weekday.fromCalendarDay(startCandidate.get(Calendar.DAY_OF_WEEK))
      val startMillis = startCandidate.timeInMillis
      val reminderTriggerMillis = startMillis - reminderOffsetMillis
      val startEpochDay = epochDayForMillis(startMillis, tz)
      val maxBound = schedule.endDateEpochDay
      if (maxBound != null && startEpochDay > maxBound) break
      if (
        Weekday.isDaySelected(schedule.daysMask, weekday) &&
          isStartDayWithinBounds(schedule, startEpochDay) &&
          startMillis >= effectiveStartFloor &&
          reminderTriggerMillis > nowMillis + 1_000L
      ) {
        return ScheduleReminderOccurrence(
          startMillis = startMillis,
          reminderMillis = reminderTriggerMillis,
        )
      }
    }
    return null
  }

  fun computeNextReminderTimeMillis(
    schedule: ScheduleEntity,
    nowMillis: Long,
    allowExtendedLockDuration: Boolean = true,
    vacationPauseUntilMillis: Long = 0L,
  ): Long? =
    computeNextReminderOccurrence(
      schedule = schedule,
      nowMillis = nowMillis,
      allowExtendedLockDuration = allowExtendedLockDuration,
      vacationPauseUntilMillis = vacationPauseUntilMillis,
    )?.reminderMillis

  fun computeActiveScheduleEndTimeMillis(
    schedule: ScheduleEntity,
    nowMillis: Long,
    allowExtendedLockDuration: Boolean = true,
    vacationPauseUntilMillis: Long = 0L,
  ): Long? {
    val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
    if (
      !isScheduleActiveAt(
        schedule = schedule,
        calendar = calendar,
        allowExtendedLockDuration = allowExtendedLockDuration,
        vacationPauseUntilMillis = vacationPauseUntilMillis,
      )
    ) {
      return null
    }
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
      val startEpochDay = epochDayForMillis(startDateCal.timeInMillis, calendar.timeZone)
      if (!isStartDayWithinBounds(schedule, startEpochDay)) continue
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
    vacationPauseUntilMillis: Long = 0L,
  ): Long {
    val endMillis =
      computeActiveScheduleEndTimeMillis(
        schedule = schedule,
        nowMillis = nowMillis,
        allowExtendedLockDuration = allowExtendedLockDuration,
        vacationPauseUntilMillis = vacationPauseUntilMillis,
      ) ?: return 0L
    return (endMillis - nowMillis).coerceAtLeast(0L)
  }

  fun findOverlappingSchedulePairs(schedules: List<ScheduleEntity>): Map<Long, List<String>> {
    val enabled = schedules.filter { it.enabled && it.daysMask != 0 }
    if (enabled.size < 2) return emptyMap()
    val result = HashMap<Long, MutableList<String>>()
    for (i in enabled.indices) {
      val a = enabled[i]
      for (j in (i + 1) until enabled.size) {
        val b = enabled[j]
        if (schedulesOverlap(a, b)) {
          val aLabel = a.label.ifBlank { "Schedule ${a.id}" }
          val bLabel = b.label.ifBlank { "Schedule ${b.id}" }
          result.getOrPut(a.id) { mutableListOf() }.add(bLabel)
          result.getOrPut(b.id) { mutableListOf() }.add(aLabel)
        }
      }
    }
    return result
  }

  private fun schedulesOverlap(a: ScheduleEntity, b: ScheduleEntity): Boolean {
    val aMin = a.startDateEpochDay ?: Long.MIN_VALUE
    val aMax = a.endDateEpochDay ?: Long.MAX_VALUE
    val bMin = b.startDateEpochDay ?: Long.MIN_VALUE
    val bMax = b.endDateEpochDay ?: Long.MAX_VALUE
    if (aMax < bMin || bMax < aMin) return false

    val aWeekMask = weeklyMinuteIntervals(a)
    val bWeekMask = weeklyMinuteIntervals(b)
    for ((aStart, aEnd) in aWeekMask) {
      for ((bStart, bEnd) in bWeekMask) {
        if (aStart < bEnd && bStart < aEnd) return true
      }
    }
    return false
  }

  private fun weeklyMinuteIntervals(schedule: ScheduleEntity): List<Pair<Int, Int>> {
    val weekMinutes = 7 * STANDARD_MAX_DURATION_MINUTES
    val duration = totalDurationMinutes(schedule).coerceAtLeast(1)
    val intervals = ArrayList<Pair<Int, Int>>()
    Weekday.entries.forEachIndexed { dayIndex, weekday ->
      if (Weekday.isDaySelected(schedule.daysMask, weekday)) {
        val startOffset = dayIndex * STANDARD_MAX_DURATION_MINUTES + schedule.startMinutes
        val endOffset = startOffset + duration
        if (endOffset <= weekMinutes) {
          intervals.add(startOffset to endOffset)
        } else {
          intervals.add(startOffset to weekMinutes)
          intervals.add(0 to (endOffset - weekMinutes).coerceAtMost(weekMinutes))
        }
      }
    }
    return intervals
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
    vacationPauseUntilMillis: Long = 0L,
  ): String {
    if (!schedule.isMultiDay) {
      return "Until ${formatMinutesAsTime(schedule.endMinutes, is24Hour)}"
    }
    val endMillis =
      computeActiveScheduleEndTimeMillis(
        schedule = schedule,
        nowMillis = nowMillis,
        allowExtendedLockDuration = allowExtendedLockDuration,
        vacationPauseUntilMillis = vacationPauseUntilMillis,
      ) ?: return "Until ${formatMinutesAsTime(schedule.endMinutes, is24Hour)}"
    val remainingDays = (endMillis - nowMillis).coerceAtLeast(0L) / ONE_DAY_MILLIS
    val fmt =
      if (remainingDays >= 7L) {
        SimpleDateFormat(if (is24Hour) "MMM d, HH:mm" else "MMM d, h:mm a", Locale.getDefault())
      } else {
        SimpleDateFormat(if (is24Hour) "EEE, HH:mm" else "EEE, h:mm a", Locale.getDefault())
      }
    return "Until ${fmt.format(Date(endMillis))}"
  }

  private fun civilToEpochDay(year: Int, month1Based: Int, dayOfMonth: Int): Long {
    val y = year - (if (month1Based <= 2) 1 else 0)
    val era = (if (y >= 0) y else y - 399) / 400
    val yoe = y - era * 400
    val m = month1Based
    val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + dayOfMonth - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097L + doe - 719468L
  }

  private fun epochDayToCivil(epochDay: Long): Triple<Int, Int, Int> {
    val z = epochDay + 719468L
    val era = (if (z >= 0L) z else z - 146096L) / 146097L
    val doe = z - era * 146097L
    val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
    val y = yoe + era * 400L
    val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
    val mp = (5L * doy + 2L) / 153L
    val d = doy - (153L * mp + 2L) / 5L + 1L
    val m = mp + (if (mp < 10L) 3L else -9L)
    val year = y + (if (m <= 2L) 1L else 0L)
    return Triple(year.toInt(), m.toInt(), d.toInt())
  }
}

package com.example.domain

import com.example.data.LockDayStatEntity
import com.example.data.ScheduleEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class DayStatBar(
  val dayKey: String,
  val shortLabel: String,
  val lockedMinutes: Float,
  val hadLockSuccess: Boolean,
  val blockedAttempts: Int,
)

data class ScheduleConsistencySummary(
  val scheduleId: Long,
  val label: String,
  val daysConsistent: Int,
  val durationText: String,
  val milestoneTitle: String?,
  val congratulationMessage: String?,
  val nextMilestoneDays: Int = 3,
  val nextMilestoneTitle: String = "3-Day Milestone",
)

data class FocusStatsSummary(
  val currentStreakDays: Int = 0,
  val bestStreakDays: Int = 0,
  val totalLockDays: Int = 0,
  val totalLockedMillis: Long = 0L,
  val totalCompletedSessions: Int = 0,
  val totalBlockedAttempts: Int = 0,
  val recentBars: List<DayStatBar> = emptyList(),
  val scheduleConsistencies: List<ScheduleConsistencySummary> = emptyList(),
  val headlineCongratulation: String? = null,
)

object FocusStatsCalculator {

  private const val ONE_DAY_MILLIS = 86_400_000L

  fun dayKeyForMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
    val fmt =
      SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        this.timeZone = timeZone
      }
    return fmt.format(millis)
  }

  fun parseDayKeyStartMillis(
    dayKey: String,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): Long? {
    val parts = dayKey.split("-")
    if (parts.size != 3) return null
    val year = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    val day = parts[2].toIntOrNull() ?: return null
    return Calendar.getInstance(timeZone).run {
      clear()
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month - 1)
      set(Calendar.DAY_OF_MONTH, day)
      timeInMillis
    }
  }

  fun computeSummary(
    dayStats: List<LockDayStatEntity>,
    schedules: List<ScheduleEntity>,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
    chartDays: Int = 7,
  ): FocusStatsSummary {
    val statsByDay = dayStats.associateBy { it.dayKey }
    val successDays = dayStats.filter { it.hadLockSuccess }.map { it.dayKey }.toSet()

    val todayKey = dayKeyForMillis(nowMillis, timeZone)
    val yesterdayCal =
      Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, -1)
      }
    val yesterdayKey = dayKeyForMillis(yesterdayCal.timeInMillis, timeZone)

    // Current streak ending today (or yesterday if today hasn't locked yet)
    var currentStreak = 0
    val streakStartKey =
      when {
        successDays.contains(todayKey) -> todayKey
        successDays.contains(yesterdayKey) -> yesterdayKey
        else -> null
      }
    if (streakStartKey != null) {
      val cursor =
        Calendar.getInstance(timeZone).apply {
          timeInMillis = parseDayKeyStartMillis(streakStartKey, timeZone) ?: nowMillis
        }
      while (successDays.contains(dayKeyForMillis(cursor.timeInMillis, timeZone))) {
        currentStreak++
        cursor.add(Calendar.DAY_OF_YEAR, -1)
      }
    }

    // Best streak across recorded history
    val sortedSuccessEpochDays =
      successDays
        .mapNotNull { key ->
          val cal =
            Calendar.getInstance(timeZone).apply {
              timeInMillis = parseDayKeyStartMillis(key, timeZone) ?: return@mapNotNull null
            }
          val utcDay =
            (cal.get(Calendar.YEAR) * 372) +
              (cal.get(Calendar.MONTH) * 31) +
              cal.get(Calendar.DAY_OF_MONTH)
          key to utcDay
        }
        .sortedBy { it.first }
        .map { it.first }

    var bestStreak = 0
    var running = 0
    var prevKey: String? = null
    for (key in sortedSuccessEpochDays) {
      if (prevKey == null) {
        running = 1
      } else {
        val prevCal =
          Calendar.getInstance(timeZone).apply {
            timeInMillis = parseDayKeyStartMillis(prevKey!!, timeZone) ?: 0L
            add(Calendar.DAY_OF_YEAR, 1)
          }
        val expectedNext = dayKeyForMillis(prevCal.timeInMillis, timeZone)
        running = if (expectedNext == key) running + 1 else 1
      }
      if (running > bestStreak) bestStreak = running
      prevKey = key
    }
    bestStreak = maxOf(bestStreak, currentStreak)

    // Chart bars for last N days
    val dayLabelFmt = SimpleDateFormat("EEE", Locale.getDefault()).apply { this.timeZone = timeZone }
    val bars = ArrayList<DayStatBar>(chartDays)
    for (offset in (chartDays - 1) downTo 0) {
      val cal =
        Calendar.getInstance(timeZone).apply {
          timeInMillis = nowMillis
          add(Calendar.DAY_OF_YEAR, -offset)
        }
      val key = dayKeyForMillis(cal.timeInMillis, timeZone)
      val entity = statsByDay[key]
      val label =
        if (chartDays <= 7) dayLabelFmt.format(cal.timeInMillis).take(2)
        else "${cal.get(Calendar.MONTH) + 1}/${cal.get(Calendar.DAY_OF_MONTH)}"
      bars.add(
        DayStatBar(
          dayKey = key,
          shortLabel = label,
          lockedMinutes = ((entity?.lockedMillis ?: 0L) / 60_000f),
          hadLockSuccess = entity?.hadLockSuccess == true,
          blockedAttempts = entity?.blockedAttempts ?: 0,
        )
      )
    }

    // Schedule consistency milestones
    val consistencies =
      schedules
        .filter { it.enabled }
        .map { sched ->
          val effectiveSince =
            if (sched.enabledSinceMillis > 0L) sched.enabledSinceMillis else nowMillis
          val elapsedMs = (nowMillis - effectiveSince).coerceAtLeast(0L)
          val days = (elapsedMs / ONE_DAY_MILLIS).toInt()
          val durationText = formatUnbrokenDuration(days)
          val milestone = resolveScheduleMilestone(days, sched.label)
          val (nextDays, nextTitle) = resolveNextMilestone(days)
          ScheduleConsistencySummary(
            scheduleId = sched.id,
            label = sched.label.ifBlank { "Schedule" },
            daysConsistent = days,
            durationText = durationText,
            milestoneTitle = milestone?.first,
            congratulationMessage = milestone?.second,
            nextMilestoneDays = nextDays,
            nextMilestoneTitle = nextTitle,
          )
        }
        .sortedByDescending { it.daysConsistent }

    val topScheduleCongrats = consistencies.firstNotNullOfOrNull { it.congratulationMessage }
    val streakCongrats =
      when {
        currentStreak >= 30 ->
          "Incredible $currentStreak-day lock streak! A full month of disciplined screen habits."
        currentStreak >= 14 ->
          "$currentStreak days in a row locked! Your focus routine is rock solid."
        currentStreak >= 7 ->
          "7-day streak achieved! One full week of sticking to your locks."
        currentStreak >= 3 ->
          "$currentStreak days locked in a row — great momentum!"
        else -> null
      }

    val totalLockedMillis = dayStats.sumOf { it.lockedMillis }
    val totalCompletedSessions = dayStats.sumOf { it.completedSessions }
    val totalBlockedAttempts = dayStats.sumOf { it.blockedAttempts }

    return FocusStatsSummary(
      currentStreakDays = currentStreak,
      bestStreakDays = bestStreak,
      totalLockDays = successDays.size,
      totalLockedMillis = totalLockedMillis,
      totalCompletedSessions = totalCompletedSessions,
      totalBlockedAttempts = totalBlockedAttempts,
      recentBars = bars,
      scheduleConsistencies = consistencies,
      headlineCongratulation = topScheduleCongrats ?: streakCongrats,
    )
  }

  fun formatUnbrokenDuration(days: Int): String =
    when {
      days <= 0 -> "Active since today"
      days == 1 -> "1 day unbroken"
      days < 30 -> "$days days unbroken"
      days < 60 -> {
        val rem = days - 30
        if (rem == 0) "1 month unbroken" else "1 month, $rem days unbroken"
      }
      days < 365 -> {
        val months = days / 30
        "$months months unbroken"
      }
      else -> {
        val years = days / 365
        if (years == 1) "1 year unbroken" else "$years years unbroken"
      }
    }

  private fun resolveNextMilestone(days: Int): Pair<Int, String> =
    when {
      days < 3 -> 3 to "3-Day Start"
      days < 7 -> 7 to "1-Week Milestone"
      days < 14 -> 14 to "2-Week Milestone"
      days < 30 -> 30 to "1-Month Milestone"
      days < 90 -> 90 to "3-Month Milestone"
      days < 180 -> 180 to "6-Month Milestone"
      days < 365 -> 365 to "1-Year Milestone"
      else -> (days + 30) to "Ongoing Streak"
    }

  private fun resolveScheduleMilestone(days: Int, label: String): Pair<String, String>? {
    val cleanLabel = label.ifBlank { "your schedule" }
    return when {
      days >= 365 ->
        "1+ Year Unbroken" to
          "Congratulations! You kept \"$cleanLabel\" active for ${days / 365}+ year without disabling it!"
      days >= 180 ->
        "6 Months Unbroken" to
          "Amazing consistency! You've kept \"$cleanLabel\" active for ${days / 30} months straight!"
      days >= 90 ->
        "3 Months Unbroken" to
          "Congratulations! \"$cleanLabel\" has stayed active for ${days / 30} months without being turned off!"
      days >= 30 ->
        "${days / 30} Month${if (days / 30 > 1) "s" else ""} Unbroken" to
          "Way to go! You stayed consistent with \"$cleanLabel\" for over a month without disabling it."
      days >= 14 ->
        "2 Weeks Unbroken" to
          "Great discipline! \"$cleanLabel\" has been running uninterrupted for $days days."
      days >= 7 ->
        "1 Week Unbroken" to
          "Nice job keeping \"$cleanLabel\" active all week ($days days straight)!"
      days >= 3 ->
        "3+ Days Strong" to
          "Great start — \"$cleanLabel\" has been running smoothly for $days days."
      else -> null
    }
  }
}

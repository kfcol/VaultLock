package com.example.domain

import com.example.data.LockDayStatEntity
import com.example.data.LockLogSessionEntity
import com.example.data.LockLogSessionWithEvents
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class LockLogFilterType(val label: String) {
  ALL("All"),
  LOCK_NOW("Lock Now"),
  SCHEDULED("Scheduled"),
  BLOCKS("Blocked Attempts"),
}

data class PersonalRecordsSummary(
  val totalFocusHours: Float = 0f,
  val longestSingleDayMinutes: Long = 0L,
  val longestStreakDays: Int = 0,
  val nextMilestoneLabel: String = "First Focus Day",
  val unlockedMilestones: List<String> = emptyList(),
)

data class HeatMapCell(
  val dayKey: String,
  val lockedMinutes: Long,
  val intensityLevel: Int,
  val isFuture: Boolean,
)

object FocusStatsExpansion {

  fun computePersonalRecords(
    dayStats: List<LockDayStatEntity>,
    summary: FocusStatsSummary,
  ): PersonalRecordsSummary {
    val totalFocusHours = (summary.totalLockedMillis / 3_600_000f)
    val longestDayMinutes =
      (dayStats.maxOfOrNull { it.lockedMillis } ?: 0L).coerceAtLeast(0L) / 60_000L
    val bestStreak = summary.bestStreakDays

    val unlocked = buildList {
      if (summary.totalLockDays >= 1) add("First Lock Day")
      if (totalFocusHours >= 5f) add("5h Deep Focus")
      if (totalFocusHours >= 25f) add("25h Focus Keeper")
      if (totalFocusHours >= 100f) add("100h Mastery")
      if (bestStreak >= 3) add("3-Day Streak")
      if (bestStreak >= 7) add("7-Day Week")
      if (bestStreak >= 30) add("30-Day Legend")
      if (longestDayMinutes >= 240L) add("4h Single Day")
      if (summary.totalBlockedAttempts >= 25) add("25 Distractions Blocked")
      if (summary.totalCompletedSessions >= 10) add("10 Sessions Completed")
    }

    val nextMilestone =
      when {
        summary.totalLockDays < 1 -> "Complete 1st Lock Day"
        bestStreak < 3 -> "Reach 3-Day Streak"
        totalFocusHours < 5f -> "Reach 5h Total Focus"
        bestStreak < 7 -> "Reach 7-Day Streak"
        totalFocusHours < 25f -> "Reach 25h Total Focus"
        bestStreak < 30 -> "Reach 30-Day Streak"
        totalFocusHours < 100f -> "Reach 100h Total Focus"
        else -> "Keep Streak Alive!"
      }

    return PersonalRecordsSummary(
      totalFocusHours = totalFocusHours,
      longestSingleDayMinutes = longestDayMinutes,
      longestStreakDays = bestStreak,
      nextMilestoneLabel = nextMilestone,
      unlockedMilestones = unlocked,
    )
  }

  fun buildRollingHeatMapWeeks(
    dayStats: List<LockDayStatEntity>,
    weeks: Int = 12,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
  ): List<List<HeatMapCell>> {
    val safeWeeks = weeks.coerceIn(1, 52)
    val statsByDay = dayStats.associateBy { it.dayKey }
    val todayStartCal =
      Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    val todayKey = FocusStatsCalculator.dayKeyForMillis(todayStartCal.timeInMillis, timeZone)
    val todayMillis = todayStartCal.timeInMillis

    // Align current week's Monday (Monday = 0 .. Sunday = 6)
    val dayOfWeek = todayStartCal.get(Calendar.DAY_OF_WEEK)
    val mondayOffset =
      when (dayOfWeek) {
        Calendar.MONDAY -> 0
        Calendar.TUESDAY -> 1
        Calendar.WEDNESDAY -> 2
        Calendar.THURSDAY -> 3
        Calendar.FRIDAY -> 4
        Calendar.SATURDAY -> 5
        else -> 6
      }

    val gridStartCal =
      (todayStartCal.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, -mondayOffset - ((safeWeeks - 1) * 7))
      }

    val result = ArrayList<List<HeatMapCell>>(safeWeeks)
    for (w in 0 until safeWeeks) {
      val col = ArrayList<HeatMapCell>(7)
      for (d in 0 until 7) {
        val cellMillis = gridStartCal.timeInMillis
        val key = FocusStatsCalculator.dayKeyForMillis(cellMillis, timeZone)
        val isFuture = cellMillis > todayMillis && key != todayKey
        val lockedMinutes =
          if (isFuture) 0L else ((statsByDay[key]?.lockedMillis ?: 0L) / 60_000L).coerceAtLeast(0L)
        val level =
          when {
            isFuture || lockedMinutes <= 0L -> 0
            lockedMinutes < 30L -> 1
            lockedMinutes < 120L -> 2
            else -> 3
          }
        col.add(
          HeatMapCell(
            dayKey = key,
            lockedMinutes = lockedMinutes,
            intensityLevel = level,
            isFuture = isFuture,
          )
        )
        gridStartCal.add(Calendar.DAY_OF_YEAR, 1)
      }
      result.add(col)
    }
    return result
  }

  fun filterLogSessions(
    sessions: List<LockLogSessionWithEvents>,
    query: String,
    filterType: LockLogFilterType,
  ): List<LockLogSessionWithEvents> {
    val cleanQuery = query.trim().lowercase(Locale.ROOT)
    return sessions.filter { item ->
      val typeMatch =
        when (filterType) {
          LockLogFilterType.ALL -> true
          LockLogFilterType.LOCK_NOW ->
            item.session.sessionType == LockLogSessionEntity.TYPE_LOCK_NOW
          LockLogFilterType.SCHEDULED ->
            item.session.sessionType == LockLogSessionEntity.TYPE_SCHEDULED
          LockLogFilterType.BLOCKS ->
            item.events.any { !it.triggerPackage.isNullOrBlank() || !it.triggerAppLabel.isNullOrBlank() }
        }
      if (!typeMatch) return@filter false
      if (cleanQuery.isEmpty()) return@filter true

      val matchesHeader =
        item.session.sessionTitle.lowercase(Locale.ROOT).contains(cleanQuery) ||
          item.session.listName.lowercase(Locale.ROOT).contains(cleanQuery) ||
          item.session.endReason.orEmpty().lowercase(Locale.ROOT).contains(cleanQuery)
      if (matchesHeader) return@filter true

      item.events.any { ev ->
        ev.triggerAppLabel.orEmpty().lowercase(Locale.ROOT).contains(cleanQuery) ||
          ev.triggerPackage.orEmpty().lowercase(Locale.ROOT).contains(cleanQuery) ||
          ev.enforcementAction.lowercase(Locale.ROOT).contains(cleanQuery) ||
          ev.detail.lowercase(Locale.ROOT).contains(cleanQuery)
      }
    }
  }
}

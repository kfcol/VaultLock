package com.example

import com.example.data.LockDayStatEntity
import com.example.data.ScheduleEntity
import com.example.domain.FocusStatsCalculator
import com.example.domain.Weekday
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusStatsCalculatorTest {

  private fun utcMillis(year: Int, month: Int, day: Int, hour: Int = 12): Long =
    Calendar.getInstance(TimeZone.getTimeZone("UTC")).run {
      clear()
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month)
      set(Calendar.DAY_OF_MONTH, day)
      set(Calendar.HOUR_OF_DAY, hour)
      timeInMillis
    }

  @Test
  fun `computeSummary calculates current streak, best streak, totals, and bars accurately`() {
    val utc = TimeZone.getTimeZone("UTC")
    val now = utcMillis(2026, Calendar.NOVEMBER, 28)

    val stats =
      listOf(
        // Historical 4-day streak (Nov 10..13)
        LockDayStatEntity("2026-11-10", lockedMillis = 1_800_000L, completedSessions = 1, blockedAttempts = 2, hadLockSuccess = true),
        LockDayStatEntity("2026-11-11", lockedMillis = 1_800_000L, completedSessions = 1, blockedAttempts = 1, hadLockSuccess = true),
        LockDayStatEntity("2026-11-12", lockedMillis = 1_800_000L, completedSessions = 1, blockedAttempts = 0, hadLockSuccess = true),
        LockDayStatEntity("2026-11-13", lockedMillis = 1_800_000L, completedSessions = 1, blockedAttempts = 4, hadLockSuccess = true),
        // Gap on Nov 14..25, then active 3-day streak ending today (Nov 26..28)
        LockDayStatEntity("2026-11-26", lockedMillis = 3_600_000L, completedSessions = 1, blockedAttempts = 3, hadLockSuccess = true),
        LockDayStatEntity("2026-11-27", lockedMillis = 3_600_000L, completedSessions = 1, blockedAttempts = 5, hadLockSuccess = true),
        LockDayStatEntity("2026-11-28", lockedMillis = 1_200_000L, completedSessions = 0, blockedAttempts = 1, hadLockSuccess = true),
      )

    val summary =
      FocusStatsCalculator.computeSummary(
        dayStats = stats,
        schedules = emptyList(),
        nowMillis = now,
        timeZone = utc,
        chartDays = 7,
      )

    assertEquals(3, summary.currentStreakDays)
    assertEquals(4, summary.bestStreakDays)
    assertEquals(7, summary.totalLockDays)
    assertEquals(15_600_000L, summary.totalLockedMillis)
    assertEquals(6, summary.totalCompletedSessions)
    assertEquals(16, summary.totalBlockedAttempts)
    assertEquals(7, summary.recentBars.size)
    assertEquals("2026-11-28", summary.recentBars.last().dayKey)
    assertNotNull(summary.headlineCongratulation)
  }

  @Test
  fun `computeSummary resets current streak when both today and yesterday missed`() {
    val utc = TimeZone.getTimeZone("UTC")
    val now = utcMillis(2026, Calendar.NOVEMBER, 28)
    val stats =
      listOf(
        LockDayStatEntity("2026-11-25", lockedMillis = 1_800_000L, hadLockSuccess = true),
        LockDayStatEntity("2026-11-26", lockedMillis = 1_800_000L, hadLockSuccess = true),
      )

    val summary =
      FocusStatsCalculator.computeSummary(
        dayStats = stats,
        schedules = emptyList(),
        nowMillis = now,
        timeZone = utc,
      )

    assertEquals(0, summary.currentStreakDays)
    assertEquals(2, summary.bestStreakDays)
    assertNull(summary.headlineCongratulation)
  }

  @Test
  fun `schedule consistency produces congratulatory milestones for long unbroken schedules`() {
    val utc = TimeZone.getTimeZone("UTC")
    val now = utcMillis(2026, Calendar.NOVEMBER, 28)
    val sixtyFiveDaysAgo = now - (65L * 86_400_000L)
    val twoDaysAgo = now - (2L * 86_400_000L)

    val schedules =
      listOf(
        ScheduleEntity(
          id = 1L,
          label = "Sleep Vault",
          daysMask = Weekday.ALL_DAYS_MASK,
          startMinutes = 22 * 60,
          endMinutes = 7 * 60,
          enabled = true,
          enabledSinceMillis = sixtyFiveDaysAgo,
        ),
        ScheduleEntity(
          id = 2L,
          label = "Disabled One",
          daysMask = Weekday.ALL_DAYS_MASK,
          startMinutes = 9 * 60,
          endMinutes = 17 * 60,
          enabled = false,
          enabledSinceMillis = sixtyFiveDaysAgo,
        ),
        ScheduleEntity(
          id = 3L,
          label = "New Routine",
          daysMask = Weekday.WEEKDAYS_MASK,
          startMinutes = 13 * 60,
          endMinutes = 15 * 60,
          enabled = true,
          enabledSinceMillis = twoDaysAgo,
        ),
      )

    val summary =
      FocusStatsCalculator.computeSummary(
        dayStats = emptyList(),
        schedules = schedules,
        nowMillis = now,
        timeZone = utc,
      )

    assertEquals(2, summary.scheduleConsistencies.size)
    val sleep = summary.scheduleConsistencies.first()
    assertEquals("Sleep Vault", sleep.label)
    assertEquals(65, sleep.daysConsistent)
    assertEquals("2 Months Unbroken", sleep.milestoneTitle)
    assertEquals(90, sleep.nextMilestoneDays)
    assertEquals("3-Month Milestone", sleep.nextMilestoneTitle)
    assertTrue(sleep.congratulationMessage?.contains("over a month") == true)
    assertNotNull(summary.headlineCongratulation)
  }

  @Test
  fun `computeUsageFromEvents tracks exact foreground intervals, excludes launcher, and splits across midnight`() {
    val utc = TimeZone.getTimeZone("UTC")
    val day1Midnight = utcMillis(2026, Calendar.NOVEMBER, 28, hour = 0)
    val day2Midnight = utcMillis(2026, Calendar.NOVEMBER, 29, hour = 0)
    val day2End = day2Midnight + 2 * 3_600_000L

    val events =
      listOf(
        // Instagram opened at 23:30 Day 1 and stays open past midnight until 00:30 Day 2 (60m total)
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = day2Midnight - 30 * 60_000L,
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_BACKGROUND,
          timeStamp = day2Midnight + 30 * 60_000L,
        ),
        // Home launcher opens at 00:30 and YouTube opens at 00:40 until screen turns off at 01:00
        com.example.domain.UsageEventRecord(
          packageName = "com.android.launcher",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = day2Midnight + 30 * 60_000L,
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.google.android.youtube",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = day2Midnight + 40 * 60_000L,
        ),
        com.example.domain.UsageEventRecord(
          packageName = "android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_SCREEN_NON_INTERACTIVE,
          timeStamp = day2Midnight + 60 * 60_000L,
        ),
      )

    val agg =
      com.example.domain.UsageStatsTracker.computeUsageFromEvents(
        events = events,
        windowStart = day1Midnight,
        windowEnd = day2End,
        excludedPackages = setOf("android"),
        launcherPackages = setOf("com.android.launcher"),
        timeZone = utc,
      )

    assertEquals(60 * 60_000L, agg.packageUsageMillis["com.instagram.android"])
    assertEquals(20 * 60_000L, agg.packageUsageMillis["com.google.android.youtube"])
    assertNull(agg.packageUsageMillis["com.android.launcher"])
    assertEquals(30 * 60_000L, agg.dailyTotalsMillis["2026-11-28"])
    assertEquals(50 * 60_000L, agg.dailyTotalsMillis["2026-11-29"])
  }

  @Test
  fun `mergeMultiDayUsage combines truncated events with daily, weekly, and aggregated fallback for 30-day screen time`() {
    val utc = TimeZone.getTimeZone("UTC")
    val oneDay = 86_400_000L
    val todayMidnight = utcMillis(2026, Calendar.DECEMBER, 1, hour = 0)
    val now = todayMidnight + 14 * 3_600_000L
    val rangeStart = todayMidnight - 29 * oneDay

    // UsageEvents only retained 35 minutes today
    val events =
      listOf(
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = now - 35 * 60_000L,
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_BACKGROUND,
          timeStamp = now,
        ),
      )
    val eventAgg =
      com.example.domain.UsageStatsTracker.computeUsageFromEvents(
        events = events,
        windowStart = todayMidnight - 6 * oneDay,
        windowEnd = now,
        timeZone = utc,
      )

    // INTERVAL_DAILY has Nov 29 & Nov 30 (2h each)
    val dailyBuckets =
      listOf(
        com.example.domain.UsageBucketRecord(
          packageName = "com.instagram.android",
          firstTimeStamp = todayMidnight - oneDay,
          lastTimeStamp = todayMidnight,
          lastTimeUsed = todayMidnight - 3_600_000L,
          totalTimeInForeground = 2 * 3_600_000L,
        ),
        com.example.domain.UsageBucketRecord(
          packageName = "com.google.android.youtube",
          firstTimeStamp = todayMidnight - 2 * oneDay,
          lastTimeStamp = todayMidnight - oneDay,
          lastTimeUsed = todayMidnight - oneDay - 3_600_000L,
          totalTimeInForeground = 2 * 3_600_000L,
        ),
      )

    // INTERVAL_WEEKLY has a 7-day bucket earlier in the month
    val weeklyStart = todayMidnight - 14 * oneDay
    val weeklyEnd = todayMidnight - 7 * oneDay
    val weeklyBuckets =
      listOf(
        com.example.domain.UsageBucketRecord(
          packageName = "com.google.android.youtube",
          firstTimeStamp = weeklyStart,
          lastTimeStamp = weeklyEnd,
          lastTimeUsed = weeklyEnd - 3_600_000L,
          totalTimeInForeground = 5 * 3_600_000L,
        )
      )

    val merged =
      com.example.domain.UsageStatsTracker.mergeMultiDayUsage(
        rangeStart = rangeStart,
        windowEnd = now,
        rangeDays = 30,
        eventAgg = eventAgg,
        dailyBuckets = dailyBuckets,
        weeklyBuckets = weeklyBuckets,
        monthlyBuckets = emptyList(),
        aggregatedFallback = emptyMap(),
        timeZone = utc,
      )

    assertEquals(2 * 3_600_000L + 35 * 60_000L, merged["com.instagram.android"])
    assertEquals(7 * 3_600_000L, merged["com.google.android.youtube"])

    // When OEM drops interval buckets and only queryAndAggregateUsageStats returns 20h, fallback rescues it
    val fallbackMerged =
      com.example.domain.UsageStatsTracker.mergeMultiDayUsage(
        rangeStart = rangeStart,
        windowEnd = now,
        rangeDays = 30,
        eventAgg = eventAgg,
        dailyBuckets = emptyList(),
        weeklyBuckets = emptyList(),
        monthlyBuckets = emptyList(),
        aggregatedFallback = mapOf("com.instagram.android" to 20 * 3_600_000L),
        timeZone = utc,
      )
    assertEquals(20 * 3_600_000L, fallbackMerged["com.instagram.android"])
  }

  @Test
  fun `computeUsageFromEvents preserves intra-app multi-activity sessions and closes on keyguard or excluded apps`() {
    val utc = TimeZone.getTimeZone("UTC")
    val dayStart = utcMillis(2026, Calendar.DECEMBER, 1, hour = 0)
    val dayEnd = dayStart + 4 * 3_600_000L

    val events =
      listOf(
        // Instagram Main -> Reels -> Main paused/stopped -> DM -> Keyguard shown (25m continuous)
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = dayStart + 1_000_000L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = dayStart + 1_060_000L,
          className = "ReelsActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_BACKGROUND,
          timeStamp = dayStart + 1_060_015L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_ACTIVITY_STOPPED,
          timeStamp = dayStart + 1_060_500L,
          className = "MainActivity",
        ),
        // Nested same-class navigation in Instagram
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = dayStart + 1_500_000L,
          className = "ReelsActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_BACKGROUND,
          timeStamp = dayStart + 1_500_020L,
          className = "ReelsActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_ACTIVITY_STOPPED,
          timeStamp = dayStart + 1_500_500L,
          className = "ReelsActivity",
        ),
        // Lock phone via KEYGUARD_SHOWN at +25m
        com.example.domain.UsageEventRecord(
          packageName = "android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_KEYGUARD_SHOWN,
          timeStamp = dayStart + 1_000_000L + 25 * 60_000L,
        ),
        // Chrome opens for 10m, then excluded SystemUI Recents opens and closes Chrome
        com.example.domain.UsageEventRecord(
          packageName = "com.android.chrome",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = dayStart + 3_000_000L,
          className = "ChromeTabbedActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.android.systemui",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = dayStart + 3_000_000L + 10 * 60_000L,
          className = "RecentsActivity",
        ),
      )

    val agg =
      com.example.domain.UsageStatsTracker.computeUsageFromEvents(
        events = events,
        windowStart = dayStart,
        windowEnd = dayEnd,
        excludedPackages = setOf("android", "com.android.systemui"),
        timeZone = utc,
      )

    assertEquals(25 * 60_000L, agg.packageUsageMillis["com.instagram.android"])
    assertEquals(10 * 60_000L, agg.packageUsageMillis["com.android.chrome"])
    assertNull(agg.packageUsageMillis["com.android.systemui"])
  }

  @Test
  fun `mergeMultiDayUsage trusts full 7-day UsageEvents without double counting shifted buckets or unclipped weekly fallback`() {
    val utc = TimeZone.getTimeZone("UTC")
    val oneDay = 86_400_000L
    val todayMidnight = utcMillis(2026, Calendar.DECEMBER, 1, hour = 0)
    val now = todayMidnight + 14 * 3_600_000L
    val rangeStart = todayMidnight - 6 * oneDay

    // UsageEvents pre-buffer has event before rangeStart, plus 3h Instagram inside 7-day range
    val events =
      listOf(
        com.example.domain.UsageEventRecord(
          packageName = "com.android.systemui",
          eventType = com.example.domain.UsageStatsTracker.EVENT_SCREEN_NON_INTERACTIVE,
          timeStamp = rangeStart - 2 * 3_600_000L,
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = rangeStart + 18 * 3_600_000L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.instagram.android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_BACKGROUND,
          timeStamp = rangeStart + 21 * 3_600_000L,
          className = "MainActivity",
        ),
      )
    val eventAgg =
      com.example.domain.UsageStatsTracker.computeUsageFromEvents(
        events = events,
        windowStart = rangeStart,
        windowEnd = now,
        excludedPackages = setOf("com.android.systemui"),
        timeZone = utc,
      )

    // Shifted daily bucket includes extra pre-range hours, and aggregatedFallback has 14 days (9h)
    val shiftedDaily =
      listOf(
        com.example.domain.UsageBucketRecord(
          packageName = "com.instagram.android",
          firstTimeStamp = rangeStart - 8 * 3_600_000L,
          lastTimeStamp = rangeStart + 16 * 3_600_000L,
          lastTimeUsed = rangeStart + 15 * 3_600_000L,
          totalTimeInForeground = 5 * 3_600_000L,
        )
      )

    val merged7d =
      com.example.domain.UsageStatsTracker.mergeMultiDayUsage(
        rangeStart = rangeStart,
        windowEnd = now,
        rangeDays = 7,
        eventAgg = eventAgg,
        dailyBuckets = shiftedDaily,
        weeklyBuckets = emptyList(),
        monthlyBuckets = emptyList(),
        aggregatedFallback = mapOf("com.instagram.android" to 9 * 3_600_000L),
        timeZone = utc,
      )

    assertEquals(3 * 3_600_000L, merged7d["com.instagram.android"])
  }

  @Test
  fun `computeUsageFromEvents tracks concurrent visible PiP or split sessions via ACTIVITY_STOPPED and merges screen total`() {
    val utc = TimeZone.getTimeZone("UTC")
    val dayStart = utcMillis(2026, Calendar.DECEMBER, 3, hour = 0)
    val dayEnd = dayStart + 4 * 3_600_000L

    // YouTube starts at +10m, enters PiP (ACTIVITY_PAUSED / MOVE_TO_BACKGROUND without ACTIVITY_STOPPED) at +20m
    // while Chess opens at +20m and runs until +50m (30m). Both close on SCREEN_NON_INTERACTIVE at +50m.
    val events =
      listOf(
        com.example.domain.UsageEventRecord(
          packageName = "com.google.android.youtube",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = dayStart + 10 * 60_000L,
          className = "WatchActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.google.android.youtube",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_BACKGROUND,
          timeStamp = dayStart + 20 * 60_000L,
          className = "WatchActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.chess",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = dayStart + 20 * 60_000L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.chess",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_BACKGROUND,
          timeStamp = dayStart + 50 * 60_000L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.chess",
          eventType = com.example.domain.UsageStatsTracker.EVENT_ACTIVITY_STOPPED,
          timeStamp = dayStart + 50 * 60_000L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.google.android.youtube",
          eventType = com.example.domain.UsageStatsTracker.EVENT_ACTIVITY_STOPPED,
          timeStamp = dayStart + 50 * 60_000L,
          className = "WatchActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "android",
          eventType = com.example.domain.UsageStatsTracker.EVENT_SCREEN_NON_INTERACTIVE,
          timeStamp = dayStart + 50 * 60_000L,
        ),
      )

    val agg =
      com.example.domain.UsageStatsTracker.computeUsageFromEvents(
        events = events,
        windowStart = dayStart,
        windowEnd = dayEnd,
        excludedPackages = setOf("android"),
        timeZone = utc,
      )

    assertEquals(40 * 60_000L, agg.packageUsageMillis["com.google.android.youtube"])
    assertEquals(30 * 60_000L, agg.packageUsageMillis["com.chess"])
    // Wall-clock active screen total is 40m (non-overlapping union [10m..50m]), NOT 40m + 30m = 70m
    assertEquals(40 * 60_000L, agg.mergedTotalMillis)
    assertEquals(40 * 60_000L, agg.dailyTotalsMillis["2026-12-03"])
  }

  @Test
  fun `computeUsageFromEvents includes self app by default and omits user excluded packages`() {
    val utc = java.util.TimeZone.getTimeZone("UTC")
    val cal =
      java.util.Calendar.getInstance(utc).apply {
        set(2026, java.util.Calendar.DECEMBER, 6, 0, 0, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }
    val dayStart = cal.timeInMillis
    val dayEnd = dayStart + 24 * 60 * 60_000L
    val selfPkg = "com.aistudio.vaultlock.kpxwrm"

    val events =
      listOf(
        com.example.domain.UsageEventRecord(
          packageName = selfPkg,
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = dayStart + 5 * 60_000L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = selfPkg,
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_BACKGROUND,
          timeStamp = dayStart + 15 * 60_000L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = selfPkg,
          eventType = com.example.domain.UsageStatsTracker.EVENT_ACTIVITY_STOPPED,
          timeStamp = dayStart + 15 * 60_000L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.chess",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_FOREGROUND,
          timeStamp = dayStart + 15 * 60_000L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.chess",
          eventType = com.example.domain.UsageStatsTracker.EVENT_MOVE_TO_BACKGROUND,
          timeStamp = dayStart + 35 * 60_000L,
          className = "MainActivity",
        ),
        com.example.domain.UsageEventRecord(
          packageName = "com.chess",
          eventType = com.example.domain.UsageStatsTracker.EVENT_ACTIVITY_STOPPED,
          timeStamp = dayStart + 35 * 60_000L,
          className = "MainActivity",
        ),
      )

    val allIncluded =
      com.example.domain.UsageStatsTracker.computeUsageFromEvents(
        events = events,
        windowStart = dayStart,
        windowEnd = dayEnd,
        excludedPackages = setOf("android"),
        timeZone = utc,
      )
    assertEquals(10 * 60_000L, allIncluded.packageUsageMillis[selfPkg])
    assertEquals(20 * 60_000L, allIncluded.packageUsageMillis["com.chess"])
    assertEquals(30 * 60_000L, allIncluded.mergedTotalMillis)

    val chessExcluded =
      com.example.domain.UsageStatsTracker.computeUsageFromEvents(
        events = events,
        windowStart = dayStart,
        windowEnd = dayEnd,
        excludedPackages = setOf("android", "com.chess"),
        timeZone = utc,
      )
    assertEquals(10 * 60_000L, chessExcluded.packageUsageMillis[selfPkg])
    assertEquals(null, chessExcluded.packageUsageMillis["com.chess"])
    assertEquals(10 * 60_000L, chessExcluded.mergedTotalMillis)
  }
}

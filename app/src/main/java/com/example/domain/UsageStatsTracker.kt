package com.example.domain

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.LockDayStatEntity
import com.example.data.VaultLockPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppUsageShare(
  val packageName: String,
  val label: String,
  val foregroundMillis: Long,
  val percentage: Float,
)

data class DailyScreenTimeBar(
  val dayKey: String,
  val shortLabel: String,
  val screenMillis: Long,
  val lockedMillis: Long,
  val isLockedDay: Boolean,
)

enum class UsageComparisonStatus {
  PERMISSION_REQUIRED,
  COMPARISON_READY,
  INSUFFICIENT_PRE_INSTALL_DATA,
}

enum class UsageComparisonMode {
  PRE_INSTALL_BASELINE,
  PRE_RESET_BASELINE,
  LOCKED_VS_UNLOCKED_DAYS,
  ACTIVE_WINDOW_SUMMARY,
}

data class UsageComparisonReport(
  val status: UsageComparisonStatus = UsageComparisonStatus.PERMISSION_REQUIRED,
  val comparisonMode: UsageComparisonMode = UsageComparisonMode.ACTIVE_WINDOW_SUMMARY,
  val selectedRangeDays: Int = 7,
  val baselineWindowDays: Int = 14,
  val trackingResetAtMillis: Long = 0L,
  val totalRangeUsageMillis: Long = 0L,
  val appShares: List<AppUsageShare> = emptyList(),
  val beforeDailyAverageMillis: Long? = null,
  val afterDailyAverageMillis: Long? = null,
  val dailySavedMillis: Long = 0L,
  val estimatedTotalSavedMillis: Long = 0L,
  val daysSinceInstall: Int = 0,
  val installTimeMillis: Long = 0L,
  val dailyScreenTimeBars: List<DailyScreenTimeBar> = emptyList(),
  val lockedDaysScreenAvgMillis: Long? = null,
  val unlockedDaysScreenAvgMillis: Long? = null,
  val activeTrackedDays: Int = 0,
)

data class UsageEventRecord(
  val packageName: String,
  val eventType: Int,
  val timeStamp: Long,
)

data class EventUsageAggregation(
  val packageUsageMillis: Map<String, Long>,
  val dailyTotalsMillis: Map<String, Long>,
  val earliestTimestampMillis: Long?,
)

object UsageStatsTracker {

  private const val ONE_DAY_MILLIS = 86_400_000L
  private const val SIX_HOURS_MILLIS = 6L * 3_600_000L
  private const val MAX_OPEN_SESSION_TRAILING_MILLIS = 3L * 3_600_000L

  // Matches android.app.usage.UsageEvents.Event constants directly so unit tests run cleanly on JVM.
  internal const val EVENT_MOVE_TO_FOREGROUND = 1
  internal const val EVENT_MOVE_TO_BACKGROUND = 2
  internal const val EVENT_ACTIVITY_STOPPED = 23
  internal const val EVENT_SCREEN_NON_INTERACTIVE = 16
  internal const val EVENT_DEVICE_SHUTDOWN = 26

  private val SYSTEM_NOISE_PACKAGES =
    setOf(
      "android",
      "com.android.systemui",
      "com.android.permissioncontroller",
      "com.google.android.permissioncontroller",
    )

  suspend fun loadPackageUsageMillis(
    context: Context,
    rangeDays: Int = 30,
  ): Map<String, Long> =
    withContext(Dispatchers.IO) {
      if (!PermissionStatusHelper.hasUsageAccess(context)) {
        return@withContext emptyMap()
      }
      val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        ?: return@withContext emptyMap()
      val now = System.currentTimeMillis()
      val pm = context.packageManager
      val launchers = resolveLauncherPackages(pm)
      val windowStart = localMidnightMillis(now) - (rangeDays.coerceAtLeast(1) - 1) * ONE_DAY_MILLIS
      val excluded = SYSTEM_NOISE_PACKAGES + context.packageName
      val eventAgg =
        aggregateFromUsageEvents(
          usm = usm,
          windowStart = windowStart,
          windowEnd = now,
          excludedPackages = excluded,
          launcherPackages = launchers,
          pm = pm,
        )
      if (rangeDays <= 7 && eventAgg.packageUsageMillis.isNotEmpty()) {
        return@withContext eventAgg.packageUsageMillis
      }
      val merged = HashMap(eventAgg.packageUsageMillis)
      val earliestEvent = eventAgg.earliestTimestampMillis
      val bucketEnd = earliestEvent?.let { minOf(now, localMidnightMillis(it)) } ?: now
      if (bucketEnd > windowStart) {
        val dailyStats =
          runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, windowStart, bucketEnd)
          }.getOrNull().orEmpty()
        for (stat in dailyStats) {
          val pkg = stat.packageName ?: continue
          if (stat.firstTimeStamp >= bucketEnd || stat.lastTimeStamp <= windowStart) continue
          if (pkg in excluded || pkg in launchers) continue
          if (!isUserFacingApp(pm, pkg)) continue
          val fg = stat.totalTimeInForeground.coerceIn(0L, ONE_DAY_MILLIS)
          if (fg > 0L) {
            merged[pkg] = (merged[pkg] ?: 0L) + fg
          }
        }
      }
      merged
    }

  suspend fun loadReport(
    context: Context,
    rangeDays: Int,
    preferences: VaultLockPreferences,
    dayStats: List<LockDayStatEntity> = emptyList(),
    onPersistBaseline: suspend (dailyUsageMillis: Long, recordedAtMillis: Long) -> Unit,
  ): UsageComparisonReport =
    withContext(Dispatchers.IO) {
      val baselineWindowDays = preferences.usageBaselineWindowDays.coerceIn(1, 30)
      val resetAtMillis = preferences.usageTrackingResetAtMillis.coerceAtLeast(0L)
      if (!PermissionStatusHelper.hasUsageAccess(context)) {
        return@withContext UsageComparisonReport(
          status = UsageComparisonStatus.PERMISSION_REQUIRED,
          selectedRangeDays = rangeDays,
          baselineWindowDays = baselineWindowDays,
          trackingResetAtMillis = resetAtMillis,
        )
      }

      val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        ?: return@withContext UsageComparisonReport(
          status = UsageComparisonStatus.PERMISSION_REQUIRED,
          selectedRangeDays = rangeDays,
          baselineWindowDays = baselineWindowDays,
          trackingResetAtMillis = resetAtMillis,
        )

      val now = System.currentTimeMillis()
      val pm = context.packageManager
      val launchers = resolveLauncherPackages(pm)
      val excluded = SYSTEM_NOISE_PACKAGES + context.packageName
      val installTime =
        runCatching {
          pm.getPackageInfo(context.packageName, 0).firstInstallTime
        }.getOrDefault(now)
      val trackingAnchorMillis = maxOf(installTime, resetAtMillis)

      // 1. Selected Range Window ([rangeStart, now])
      val todayMidnight = localMidnightMillis(now)
      val rawRangeStart =
        if (rangeDays <= 1) todayMidnight
        else todayMidnight - (rangeDays - 1) * ONE_DAY_MILLIS
      val rangeStart =
        if (resetAtMillis > 0L) maxOf(rawRangeStart, resetAtMillis) else rawRangeStart

      // Query events across at least 7 days (or selected range if longer) so both App Breakdown and 7-day Screen Time chart are accurate
      val eventWindowStart =
        if (resetAtMillis > 0L) maxOf(minOf(rangeStart, todayMidnight - 6L * ONE_DAY_MILLIS), resetAtMillis)
        else minOf(rangeStart, todayMidnight - 6L * ONE_DAY_MILLIS)

      val fullEventAgg =
        aggregateFromUsageEvents(
          usm = usm,
          windowStart = eventWindowStart,
          windowEnd = now,
          excludedPackages = excluded,
          launcherPackages = launchers,
          pm = pm,
        )

      val rangeEventAgg =
        if (rangeStart == eventWindowStart) {
          fullEventAgg
        } else {
          aggregateFromUsageEvents(
            usm = usm,
            windowStart = rangeStart,
            windowEnd = now,
            excludedPackages = excluded,
            launcherPackages = launchers,
            pm = pm,
          )
        }

      // Supplement older days (>7d) from INTERVAL_DAILY for 30d view when events don't cover that far back
      val packageTotals = HashMap(rangeEventAgg.packageUsageMillis)
      val dailyScreenByDay = HashMap(fullEventAgg.dailyTotalsMillis)
      val earliestEventDayStart =
        rangeEventAgg.earliestTimestampMillis?.let { localMidnightMillis(it) }
      if (rangeDays > 7 && (earliestEventDayStart == null || earliestEventDayStart > rangeStart)) {
        val historicalEnd = earliestEventDayStart ?: now
        val historicalStart = rangeStart
        val dailyBuckets =
          runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, historicalStart, historicalEnd)
          }.getOrNull().orEmpty()

        val perDayBucketPkgTotals = HashMap<String, MutableMap<String, Long>>()
        for (bucket in dailyBuckets) {
          val pkg = bucket.packageName ?: continue
          if (bucket.firstTimeStamp >= historicalEnd || bucket.lastTimeStamp <= historicalStart) continue
          if (bucket.firstTimeStamp < resetAtMillis) continue
          if (pkg in excluded || pkg in launchers) continue
          if (bucket.totalTimeInForeground <= 0L) continue
          if (!isUserFacingApp(pm, pkg)) continue
          val key = FocusStatsCalculator.dayKeyForMillis(bucket.firstTimeStamp)
          val perPkg = perDayBucketPkgTotals.getOrPut(key) { HashMap() }
          val existing = perPkg[pkg] ?: 0L
          perPkg[pkg] = maxOf(existing, bucket.totalTimeInForeground.coerceAtMost(ONE_DAY_MILLIS))
        }
        for ((dayKey, pkgMap) in perDayBucketPkgTotals) {
          if (!dailyScreenByDay.containsKey(dayKey)) {
            dailyScreenByDay[dayKey] = pkgMap.values.sum().coerceAtMost(ONE_DAY_MILLIS)
          }
          for ((pkg, fgMs) in pkgMap) {
            packageTotals[pkg] = (packageTotals[pkg] ?: 0L) + fgMs
          }
        }
      }

      val rawApps =
        packageTotals.entries
          .asSequence()
          .filter { (_, fgMs) -> fgMs >= 1000L }
          .map { (pkg, fgMs) ->
            Triple(pkg, resolveAppLabel(pm, pkg), fgMs)
          }
          .sortedByDescending { it.third }
          .toList()

      val totalRangeUsage = rawApps.sumOf { it.third }
      val shares =
        if (totalRangeUsage > 0L) {
          rawApps.map { (pkg, label, fgMs) ->
            AppUsageShare(
              packageName = pkg,
              label = label,
              foregroundMillis = fgMs,
              percentage = (fgMs.toFloat() / totalRangeUsage.toFloat()) * 100f,
            )
          }
        } else {
          emptyList()
        }

      // 2. Build 7-day Screen Time vs Lock Day chart bars
      val statsByDay = dayStats.associateBy { it.dayKey }
      val dayLabelFmt = SimpleDateFormat("EEE", Locale.getDefault())
      val sevenDayBars = ArrayList<DailyScreenTimeBar>(7)
      val lockDayTotals = ArrayList<Long>()
      val unlockedDayTotals = ArrayList<Long>()

      for (offset in 6 downTo 0) {
        val dayStartMs = todayMidnight - offset * ONE_DAY_MILLIS
        val key = FocusStatsCalculator.dayKeyForMillis(dayStartMs)
        val screenMs = dailyScreenByDay[key] ?: 0L
        val lockStat = statsByDay[key]
        val lockedMs = lockStat?.lockedMillis ?: 0L
        val isLockedDay = lockStat?.hadLockSuccess == true || lockedMs >= 60_000L
        if (dayStartMs >= resetAtMillis && screenMs >= 60_000L) {
          if (isLockedDay) lockDayTotals.add(screenMs) else unlockedDayTotals.add(screenMs)
        }
        sevenDayBars.add(
          DailyScreenTimeBar(
            dayKey = key,
            shortLabel = dayLabelFmt.format(dayStartMs).take(2),
            screenMillis = screenMs,
            lockedMillis = lockedMs,
            isLockedDay = isLockedDay,
          )
        )
      }

      // 3. Before vs After / Baseline Comparison
      val daysSinceAnchor = ((now - trackingAnchorMillis).coerceAtLeast(0L) / ONE_DAY_MILLIS).toInt()
      var baselineDailyMs: Long? = preferences.baselineDailyUsageMillis.takeIf { it > 0L }
      if (baselineDailyMs == null && trackingAnchorMillis > 0L) {
        baselineDailyMs =
          computePreAnchorDailyAverage(
            usm = usm,
            pm = pm,
            preAnchorEnd = trackingAnchorMillis,
            windowDays = baselineWindowDays,
            excluded = excluded,
            launchers = launchers,
          )
        if (baselineDailyMs != null && baselineDailyMs > 0L) {
          onPersistBaseline(baselineDailyMs, now)
        }
      }

      // Compute post-anchor current daily average cleanly (including today if usage exists)
      val postEventStart = maxOf(trackingAnchorMillis, todayMidnight - 13L * ONE_DAY_MILLIS)
      val postEventsAgg =
        if (postEventStart == eventWindowStart) fullEventAgg
        else
          aggregateFromUsageEvents(
            usm = usm,
            windowStart = postEventStart,
            windowEnd = now,
            excludedPackages = excluded,
            launcherPackages = launchers,
            pm = pm,
          )

      val postDaysMap = HashMap(postEventsAgg.dailyTotalsMillis)
      val postEarliestDayStart =
        postEventsAgg.earliestTimestampMillis?.let { localMidnightMillis(it) }
      if (postEarliestDayStart != null && postEarliestDayStart > postEventStart) {
        val oldBuckets =
          runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, postEventStart, postEarliestDayStart)
          }.getOrNull().orEmpty()
        val tempByDay = HashMap<String, MutableMap<String, Long>>()
        for (bucket in oldBuckets) {
          val pkg = bucket.packageName ?: continue
          if (bucket.firstTimeStamp < postEventStart || bucket.firstTimeStamp >= postEarliestDayStart) continue
          if (pkg in excluded || pkg in launchers || bucket.totalTimeInForeground <= 0L) continue
          if (!isUserFacingApp(pm, pkg)) continue
          val key = FocusStatsCalculator.dayKeyForMillis(bucket.firstTimeStamp)
          val map = tempByDay.getOrPut(key) { HashMap() }
          map[pkg] = maxOf(map[pkg] ?: 0L, bucket.totalTimeInForeground.coerceAtMost(ONE_DAY_MILLIS))
        }
        for ((key, pkgMap) in tempByDay) {
          if (!postDaysMap.containsKey(key)) {
            postDaysMap[key] = pkgMap.values.sum().coerceAtMost(ONE_DAY_MILLIS)
          }
        }
      }

      val activePostTotals = postDaysMap.values.filter { it >= 60_000L }
      val afterDailyMs =
        when {
          activePostTotals.isNotEmpty() -> activePostTotals.sum() / activePostTotals.size
          totalRangeUsage > 0L && rangeDays <= 1 -> totalRangeUsage
          else -> null
        }

      val lockedAvg = lockDayTotals.takeIf { it.isNotEmpty() }?.let { it.sum() / it.size }
      val unlockedAvg = unlockedDayTotals.takeIf { it.isNotEmpty() }?.let { it.sum() / it.size }

      val (mode, effectiveBefore, effectiveAfter, status) =
        when {
          baselineDailyMs != null && afterDailyMs != null ->
            Quad(
              if (resetAtMillis > installTime) UsageComparisonMode.PRE_RESET_BASELINE
              else UsageComparisonMode.PRE_INSTALL_BASELINE,
              baselineDailyMs,
              afterDailyMs,
              UsageComparisonStatus.COMPARISON_READY,
            )
          unlockedAvg != null && lockedAvg != null ->
            Quad(
              UsageComparisonMode.LOCKED_VS_UNLOCKED_DAYS,
              unlockedAvg,
              lockedAvg,
              UsageComparisonStatus.COMPARISON_READY,
            )
          else ->
            Quad(
              UsageComparisonMode.ACTIVE_WINDOW_SUMMARY,
              baselineDailyMs,
              afterDailyMs,
              UsageComparisonStatus.INSUFFICIENT_PRE_INSTALL_DATA,
            )
        }

      val dailySaved =
        if (effectiveBefore != null && effectiveAfter != null) effectiveBefore - effectiveAfter else 0L
      val totalSaved = dailySaved * maxOf(1, daysSinceAnchor)

      UsageComparisonReport(
        status = status,
        comparisonMode = mode,
        selectedRangeDays = rangeDays,
        baselineWindowDays = baselineWindowDays,
        trackingResetAtMillis = resetAtMillis,
        totalRangeUsageMillis = totalRangeUsage,
        appShares = shares,
        beforeDailyAverageMillis = effectiveBefore,
        afterDailyAverageMillis = effectiveAfter,
        dailySavedMillis = dailySaved,
        estimatedTotalSavedMillis = totalSaved,
        daysSinceInstall = daysSinceAnchor,
        installTimeMillis = trackingAnchorMillis,
        dailyScreenTimeBars = sevenDayBars,
        lockedDaysScreenAvgMillis = lockedAvg,
        unlockedDaysScreenAvgMillis = unlockedAvg,
        activeTrackedDays = activePostTotals.size.coerceAtLeast(if (totalRangeUsage > 0L) 1 else 0),
      )
    }

  private fun computePreAnchorDailyAverage(
    usm: UsageStatsManager,
    pm: PackageManager,
    preAnchorEnd: Long,
    windowDays: Int,
    excluded: Set<String>,
    launchers: Set<String>,
  ): Long? {
    val preAnchorStart = preAnchorEnd - windowDays.toLong() * ONE_DAY_MILLIS
    val now = System.currentTimeMillis()
    // 1. If preAnchorEnd is recent (within 8 days of now), UsageEvents gives ultra-clean pre-anchor usage!
    if (now - preAnchorEnd <= 7L * ONE_DAY_MILLIS) {
      val eventStart = maxOf(preAnchorStart, now - 8L * ONE_DAY_MILLIS)
      val agg =
        aggregateFromUsageEvents(
          usm = usm,
          windowStart = eventStart,
          windowEnd = preAnchorEnd,
          excludedPackages = excluded,
          launcherPackages = launchers,
          pm = pm,
        )
      val validEventDays = agg.dailyTotalsMillis.values.filter { it >= 60_000L }
      if (validEventDays.isNotEmpty() && windowDays <= 7) {
        return validEventDays.sum() / validEventDays.size
      }
    }

    // 2. Query INTERVAL_DAILY buckets before preAnchorEnd
    val preDailyBuckets =
      runCatching {
        usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, preAnchorStart, preAnchorEnd)
      }.getOrNull().orEmpty()

    val byDayAndPkg = HashMap<String, MutableMap<String, Long>>()
    for (bucket in preDailyBuckets) {
      val pkg = bucket.packageName ?: continue
      if (bucket.firstTimeStamp >= preAnchorEnd || bucket.lastTimeStamp <= preAnchorStart) continue
      if (bucket.totalTimeInForeground <= 0L) continue
      if (pkg in excluded || pkg in launchers) continue
      if (!isUserFacingApp(pm, pkg)) continue
      val key = FocusStatsCalculator.dayKeyForMillis(bucket.firstTimeStamp)
      val pkgMap = byDayAndPkg.getOrPut(key) { HashMap() }
      pkgMap[pkg] = maxOf(pkgMap[pkg] ?: 0L, bucket.totalTimeInForeground.coerceAtMost(ONE_DAY_MILLIS))
    }
    val validDays = byDayAndPkg.values.map { it.values.sum().coerceAtMost(ONE_DAY_MILLIS) }.filter { it >= 60_000L }
    if (validDays.isNotEmpty()) {
      return validDays.sum() / validDays.size
    }

    // 3. Fallback to INTERVAL_WEEKLY if daily buckets aged out for longer windows
    val weeklyBuckets =
      runCatching {
        usm.queryUsageStats(UsageStatsManager.INTERVAL_WEEKLY, preAnchorStart, preAnchorEnd)
      }.getOrNull().orEmpty()
    val weekTotals = HashMap<Long, Long>()
    for (bucket in weeklyBuckets) {
      val pkg = bucket.packageName ?: continue
      if (bucket.firstTimeStamp >= preAnchorEnd || bucket.lastTimeStamp <= preAnchorStart) continue
      if (bucket.totalTimeInForeground <= 0L) continue
      if (pkg in excluded || pkg in launchers) continue
      if (!isUserFacingApp(pm, pkg)) continue
      val weekStart = bucket.firstTimeStamp
      weekTotals[weekStart] = (weekTotals[weekStart] ?: 0L) + bucket.totalTimeInForeground
    }
    val weeklyDayAvgs =
      weekTotals.values.filter { it >= 7 * 60_000L }.map { (it / 7L).coerceAtMost(ONE_DAY_MILLIS) }
    if (weeklyDayAvgs.isNotEmpty()) {
      return weeklyDayAvgs.sum() / weeklyDayAvgs.size
    }
    return null
  }

  private fun aggregateFromUsageEvents(
    usm: UsageStatsManager,
    windowStart: Long,
    windowEnd: Long,
    excludedPackages: Set<String>,
    launcherPackages: Set<String>,
    pm: PackageManager,
  ): EventUsageAggregation {
    if (windowEnd <= windowStart) {
      return EventUsageAggregation(emptyMap(), emptyMap(), null)
    }
    val queryStart = windowStart - SIX_HOURS_MILLIS
    val usageEvents = runCatching { usm.queryEvents(queryStart, windowEnd) }.getOrNull()
      ?: return EventUsageAggregation(emptyMap(), emptyMap(), null)

    val records = ArrayList<UsageEventRecord>(256)
    val event = UsageEvents.Event()
    while (usageEvents.hasNextEvent()) {
      usageEvents.getNextEvent(event)
      val type = event.eventType
      if (
        type == EVENT_MOVE_TO_FOREGROUND ||
          type == EVENT_MOVE_TO_BACKGROUND ||
          type == EVENT_ACTIVITY_STOPPED ||
          type == EVENT_SCREEN_NON_INTERACTIVE ||
          type == EVENT_DEVICE_SHUTDOWN
      ) {
        records.add(
          UsageEventRecord(
            packageName = event.packageName.orEmpty(),
            eventType = type,
            timeStamp = event.timeStamp,
          )
        )
      }
    }

    val userFacingCache = HashMap<String, Boolean>()
    val filteredRecords =
      records.filter { rec ->
        if (rec.eventType == EVENT_SCREEN_NON_INTERACTIVE || rec.eventType == EVENT_DEVICE_SHUTDOWN) {
          true
        } else {
          val pkg = rec.packageName
          if (pkg.isBlank() || pkg in excludedPackages) {
            false
          } else if (pkg in launcherPackages) {
            // Keep launcher foreground events ONLY so they close previous app sessions!
            true
          } else {
            userFacingCache.getOrPut(pkg) { isUserFacingApp(pm, pkg) }
          }
        }
      }

    return computeUsageFromEvents(
      events = filteredRecords,
      windowStart = windowStart,
      windowEnd = windowEnd,
      excludedPackages = excludedPackages,
      launcherPackages = launcherPackages,
    )
  }

  fun computeUsageFromEvents(
    events: List<UsageEventRecord>,
    windowStart: Long,
    windowEnd: Long,
    excludedPackages: Set<String> = emptySet(),
    launcherPackages: Set<String> = emptySet(),
    timeZone: TimeZone = TimeZone.getDefault(),
  ): EventUsageAggregation {
    if (windowEnd <= windowStart || events.isEmpty()) {
      return EventUsageAggregation(emptyMap(), emptyMap(), null)
    }

    val sorted = events.sortedBy { it.timeStamp }
    val packageTotals = HashMap<String, Long>()
    val dailyTotals = HashMap<String, Long>()
    var earliestTimestamp: Long? = null

    var activePackage: String? = null
    var activeStartMs = 0L

    fun creditInterval(pkg: String, rawStart: Long, rawEnd: Long) {
      if (pkg in excludedPackages || pkg in launcherPackages) return
      val start = maxOf(rawStart, windowStart)
      val end = minOf(rawEnd, windowEnd)
      if (end <= start) return
      val delta = end - start
      packageTotals[pkg] = (packageTotals[pkg] ?: 0L) + delta

      // Attribute across local calendar days accurately
      var cursor = start
      while (cursor < end) {
        val nextMidnight = nextMidnightMillis(cursor, timeZone)
        val segEnd = minOf(end, nextMidnight)
        val segDelta = segEnd - cursor
        if (segDelta > 0L) {
          val dayKey = FocusStatsCalculator.dayKeyForMillis(cursor, timeZone)
          dailyTotals[dayKey] = (dailyTotals[dayKey] ?: 0L) + segDelta
        }
        cursor = segEnd
      }
    }

    for (ev in sorted) {
      if (ev.timeStamp > windowEnd) break
      if (ev.timeStamp >= windowStart && (earliestTimestamp == null || ev.timeStamp < earliestTimestamp)) {
        earliestTimestamp = ev.timeStamp
      }
      when (ev.eventType) {
        EVENT_MOVE_TO_FOREGROUND -> {
          val current = activePackage
          if (current != null && current != ev.packageName) {
            creditInterval(current, activeStartMs, ev.timeStamp)
            activePackage = null
          }
          if (ev.packageName.isNotBlank() && activePackage == null) {
            activePackage = ev.packageName
            activeStartMs = ev.timeStamp
          }
        }
        EVENT_MOVE_TO_BACKGROUND, EVENT_ACTIVITY_STOPPED -> {
          if (activePackage == ev.packageName) {
            creditInterval(ev.packageName, activeStartMs, ev.timeStamp)
            activePackage = null
          }
        }
        EVENT_SCREEN_NON_INTERACTIVE, EVENT_DEVICE_SHUTDOWN -> {
          val current = activePackage
          if (current != null) {
            creditInterval(current, activeStartMs, ev.timeStamp)
            activePackage = null
          }
        }
      }
    }

    // Close still-open foreground session cleanly if reasonably recent
    val trailingPkg = activePackage
    if (trailingPkg != null) {
      val cappedEnd = minOf(windowEnd, activeStartMs + MAX_OPEN_SESSION_TRAILING_MILLIS)
      creditInterval(trailingPkg, activeStartMs, cappedEnd)
    }

    return EventUsageAggregation(
      packageUsageMillis = packageTotals,
      dailyTotalsMillis = dailyTotals,
      earliestTimestampMillis = earliestTimestamp,
    )
  }

  private fun localMidnightMillis(
    timeMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): Long =
    Calendar.getInstance(timeZone).run {
      timeInMillis = timeMillis
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      timeInMillis
    }

  private fun nextMidnightMillis(
    timeMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): Long =
    Calendar.getInstance(timeZone).run {
      timeInMillis = timeMillis
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      add(Calendar.DAY_OF_YEAR, 1)
      timeInMillis
    }

  private fun resolveLauncherPackages(pm: PackageManager): Set<String> {
    val homeIntent =
      Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
      }
    val resolved =
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.queryIntentActivities(homeIntent, 0)
        }
      }.getOrNull().orEmpty()
    return resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
  }

  private fun isUserFacingApp(pm: PackageManager, packageName: String): Boolean {
    if (pm.getLaunchIntentForPackage(packageName) != null) return true
    val info = runCatching { pm.getApplicationInfo(packageName, 0) }.getOrNull() ?: return false
    val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    return !isSystem
  }

  private fun resolveAppLabel(pm: PackageManager, packageName: String): String {
    return runCatching {
      val info = pm.getApplicationInfo(packageName, 0)
      pm.getApplicationLabel(info).toString().ifBlank { packageName }
    }.getOrDefault(packageName)
  }

  private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
  )
}

package com.example.domain

import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.LockDayStatEntity
import com.example.data.VaultLockPreferences
import java.util.Calendar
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

data class UsageBucketRecord(
  val packageName: String,
  val firstTimeStamp: Long,
  val lastTimeStamp: Long,
  val lastTimeUsed: Long,
  val totalTimeInForeground: Long,
)

data class EventUsageAggregation(
  val packageUsageMillis: Map<String, Long>,
  val dailyTotalsMillis: Map<String, Long>,
  val dailyPackageUsageMillis: Map<String, Map<String, Long>>,
  val earliestTimestampMillis: Long?,
)

object UsageStatsTracker {

  private const val ONE_DAY_MILLIS = 86_400_000L
  private const val TWO_HOURS_MILLIS = 2L * 3_600_000L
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
      val excluded = SYSTEM_NOISE_PACKAGES + context.packageName
      computeRangeUsageByPackage(
        usm = usm,
        pm = pm,
        rangeDays = rangeDays,
        now = now,
        excludedPackages = excluded,
        launcherPackages = launchers,
      )
    }

  suspend fun loadReport(
    context: Context,
    rangeDays: Int,
    preferences: VaultLockPreferences,
    dayStats: List<LockDayStatEntity> = emptyList(),
    onPersistBaseline: suspend (dailyUsageMillis: Long, recordedAtMillis: Long) -> Unit = { _, _ -> },
  ): UsageComparisonReport =
    withContext(Dispatchers.IO) {
      val baselineWindowDays = preferences.usageBaselineWindowDays.coerceIn(1, 30)
      if (!PermissionStatusHelper.hasUsageAccess(context)) {
        return@withContext UsageComparisonReport(
          status = UsageComparisonStatus.PERMISSION_REQUIRED,
          selectedRangeDays = rangeDays,
          baselineWindowDays = baselineWindowDays,
        )
      }

      val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        ?: return@withContext UsageComparisonReport(
          status = UsageComparisonStatus.PERMISSION_REQUIRED,
          selectedRangeDays = rangeDays,
          baselineWindowDays = baselineWindowDays,
        )

      val now = System.currentTimeMillis()
      val pm = context.packageManager
      val launchers = resolveLauncherPackages(pm)
      val excluded = SYSTEM_NOISE_PACKAGES + context.packageName

      val packageTotals =
        computeRangeUsageByPackage(
          usm = usm,
          pm = pm,
          rangeDays = rangeDays,
          now = now,
          excludedPackages = excluded,
          launcherPackages = launchers,
        )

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

      UsageComparisonReport(
        status = UsageComparisonStatus.COMPARISON_READY,
        comparisonMode = UsageComparisonMode.ACTIVE_WINDOW_SUMMARY,
        selectedRangeDays = rangeDays,
        baselineWindowDays = baselineWindowDays,
        totalRangeUsageMillis = totalRangeUsage,
        appShares = shares,
      )
    }

  private fun computeRangeUsageByPackage(
    usm: UsageStatsManager,
    pm: PackageManager,
    rangeDays: Int,
    now: Long,
    excludedPackages: Set<String>,
    launcherPackages: Set<String>,
  ): Map<String, Long> {
    val safeDays = rangeDays.coerceAtLeast(1)
    val todayMidnight = localMidnightMillis(now)
    val rangeStart =
      if (safeDays <= 1) todayMidnight
      else todayMidnight - (safeDays - 1) * ONE_DAY_MILLIS

    // Query raw UsageEvents up to 7 days back (OS event log retention window).
    val eventWindowStart =
      if (safeDays <= 1) todayMidnight
      else maxOf(rangeStart, todayMidnight - 6L * ONE_DAY_MILLIS)

    val eventAgg =
      aggregateFromUsageEvents(
        usm = usm,
        windowStart = eventWindowStart,
        windowEnd = now,
        excludedPackages = excludedPackages,
        launcherPackages = launcherPackages,
        pm = pm,
      )

    val userFacingCache = HashMap<String, Boolean>()
    fun isAllowedApp(pkg: String): Boolean {
      if (pkg.isBlank() || pkg in excludedPackages || pkg in launcherPackages) return false
      return userFacingCache.getOrPut(pkg) { isUserFacingApp(pm, pkg) }
    }

    val dailyRaw =
      runCatching {
        usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, rangeStart, now)
      }.getOrNull().orEmpty()
    val dailyBuckets =
      dailyRaw.mapNotNull { stat ->
        val pkg = stat.packageName ?: return@mapNotNull null
        if (!isAllowedApp(pkg) || stat.totalTimeInForeground <= 0L) return@mapNotNull null
        stat.toBucketRecord(pkg)
      }

    if (safeDays <= 1) {
      val strictTodayBuckets =
        dailyBuckets.filter { b ->
          b.firstTimeStamp >= todayMidnight - 60_000L && b.lastTimeUsed >= todayMidnight
        }
      val strictTodayMap = HashMap<String, Long>()
      for (b in strictTodayBuckets) {
        strictTodayMap[b.packageName] =
          ((strictTodayMap[b.packageName] ?: 0L) + b.totalTimeInForeground)
            .coerceAtMost(ONE_DAY_MILLIS)
      }
      val eventTotal = eventAgg.packageUsageMillis.values.sum()
      val strictTodayTotal = strictTodayMap.values.sum()
      return when {
        eventTotal == 0L && strictTodayTotal > 0L -> strictTodayMap
        eventAgg.earliestTimestampMillis != null &&
          eventAgg.earliestTimestampMillis > todayMidnight + TWO_HOURS_MILLIS &&
          strictTodayTotal > eventTotal -> {
          val merged = HashMap(eventAgg.packageUsageMillis)
          for ((pkg, ms) in strictTodayMap) {
            merged[pkg] = maxOf(merged[pkg] ?: 0L, ms)
          }
          merged
        }
        else -> eventAgg.packageUsageMillis
      }
    }

    // Multi-day (7d / 30d): combine UsageEvents + INTERVAL_DAILY + INTERVAL_WEEKLY + INTERVAL_MONTHLY.
    val weeklyRaw =
      runCatching {
        usm.queryUsageStats(UsageStatsManager.INTERVAL_WEEKLY, rangeStart, now)
      }.getOrNull().orEmpty()
    val weeklyBuckets =
      weeklyRaw.mapNotNull { stat ->
        val pkg = stat.packageName ?: return@mapNotNull null
        if (!isAllowedApp(pkg) || stat.totalTimeInForeground <= 0L) return@mapNotNull null
        stat.toBucketRecord(pkg)
      }

    val monthlyRaw =
      if (safeDays > 7) {
        runCatching {
          usm.queryUsageStats(UsageStatsManager.INTERVAL_MONTHLY, rangeStart, now)
        }.getOrNull().orEmpty()
      } else {
        emptyList()
      }
    val monthlyBuckets =
      monthlyRaw.mapNotNull { stat ->
        val pkg = stat.packageName ?: return@mapNotNull null
        if (!isAllowedApp(pkg) || stat.totalTimeInForeground <= 0L) return@mapNotNull null
        stat.toBucketRecord(pkg)
      }

    val aggregatedMap =
      runCatching {
        usm.queryAndAggregateUsageStats(rangeStart, now)
      }.getOrNull().orEmpty()
        .asSequence()
        .filter { (pkg, stat) ->
          isAllowedApp(pkg) &&
            stat.totalTimeInForeground > 0L &&
            stat.lastTimeUsed >= rangeStart
        }
        .associate { (pkg, stat) -> pkg to stat.totalTimeInForeground }

    return mergeMultiDayUsage(
      rangeStart = rangeStart,
      windowEnd = now,
      rangeDays = safeDays,
      eventAgg = eventAgg,
      dailyBuckets = dailyBuckets,
      weeklyBuckets = weeklyBuckets,
      monthlyBuckets = monthlyBuckets,
      aggregatedFallback = aggregatedMap,
    )
  }

  internal fun mergeMultiDayUsage(
    rangeStart: Long,
    windowEnd: Long,
    rangeDays: Int,
    eventAgg: EventUsageAggregation,
    dailyBuckets: List<UsageBucketRecord>,
    weeklyBuckets: List<UsageBucketRecord>,
    monthlyBuckets: List<UsageBucketRecord>,
    aggregatedFallback: Map<String, Long> = emptyMap(),
    timeZone: TimeZone = TimeZone.getDefault(),
  ): Map<String, Long> {
    if (windowEnd <= rangeStart) return emptyMap()
    val todayMidnight = localMidnightMillis(windowEnd, timeZone)
    val todayKey = FocusStatsCalculator.dayKeyForMillis(todayMidnight, timeZone)
    val startKey = FocusStatsCalculator.dayKeyForMillis(rangeStart, timeZone)

    // Attribute each daily bucket to the local day containing its midpoint.
    val dailyByDayAndPkg = HashMap<String, MutableMap<String, Long>>()
    for (bucket in dailyBuckets) {
      if (bucket.totalTimeInForeground <= 0L) continue
      if (bucket.lastTimeStamp <= rangeStart || bucket.firstTimeStamp >= windowEnd) continue
      if (bucket.lastTimeUsed in 1 until rangeStart) continue
      val boundedEnd = minOf(bucket.lastTimeStamp, windowEnd)
      val boundedStart = maxOf(bucket.firstTimeStamp, rangeStart - SIX_HOURS_MILLIS)
      val midMillis = boundedStart + ((boundedEnd - boundedStart).coerceAtLeast(0L) / 2L)
      val dayKey = FocusStatsCalculator.dayKeyForMillis(midMillis, timeZone)
      if (dayKey < startKey || dayKey > todayKey) continue
      // Avoid dragging yesterday's partial bucket onto today unless it started on today.
      if (dayKey == todayKey && bucket.firstTimeStamp < todayMidnight - 60_000L) continue
      val perPkg = dailyByDayAndPkg.getOrPut(dayKey) { HashMap() }
      perPkg[bucket.packageName] =
        ((perPkg[bucket.packageName] ?: 0L) + bucket.totalTimeInForeground)
          .coerceAtMost(ONE_DAY_MILLIS)
    }

    val mergedTotals = HashMap<String, Long>()
    val allRecentKeys = (eventAgg.dailyPackageUsageMillis.keys + dailyByDayAndPkg.keys).toSortedSet()
    var earliestCoveredDayStart = windowEnd

    for (dayKey in allRecentKeys) {
      val dayStart = FocusStatsCalculator.parseDayKeyStartMillis(dayKey, timeZone) ?: continue
      if (dayStart < rangeStart || dayStart >= windowEnd) continue
      val eventPkgs = eventAgg.dailyPackageUsageMillis[dayKey].orEmpty()
      val bucketPkgs = dailyByDayAndPkg[dayKey].orEmpty()
      val dayPkgs = eventPkgs.keys + bucketPkgs.keys
      var daySum = 0L
      for (pkg in dayPkgs) {
        val ms = maxOf(eventPkgs[pkg] ?: 0L, bucketPkgs[pkg] ?: 0L)
        if (ms > 0L) {
          mergedTotals[pkg] = (mergedTotals[pkg] ?: 0L) + ms
          daySum += ms
        }
      }
      if (daySum > 0L && dayStart < earliestCoveredDayStart) {
        earliestCoveredDayStart = dayStart
      }
    }

    // Fill older days before earliestCoveredDayStart from INTERVAL_WEEKLY, then INTERVAL_MONTHLY.
    if (earliestCoveredDayStart > rangeStart && rangeDays > 1) {
      var weeklyCoveredFrom = earliestCoveredDayStart
      for (bucket in weeklyBuckets) {
        val overlapMs =
          computeProratedOverlapMillis(
            bucket = bucket,
            windowStart = rangeStart,
            windowEnd = earliestCoveredDayStart,
          )
        if (overlapMs > 0L) {
          mergedTotals[bucket.packageName] =
            (mergedTotals[bucket.packageName] ?: 0L) + overlapMs
          val coveredStart = maxOf(bucket.firstTimeStamp, rangeStart)
          if (coveredStart < weeklyCoveredFrom) {
            weeklyCoveredFrom = coveredStart
          }
        }
      }

      if (weeklyCoveredFrom > rangeStart + ONE_DAY_MILLIS && monthlyBuckets.isNotEmpty()) {
        for (bucket in monthlyBuckets) {
          val overlapMs =
            computeProratedOverlapMillis(
              bucket = bucket,
              windowStart = rangeStart,
              windowEnd = weeklyCoveredFrom,
            )
          if (overlapMs > 0L) {
            mergedTotals[bucket.packageName] =
              (mergedTotals[bucket.packageName] ?: 0L) + overlapMs
          }
        }
      }
    }

    // Sanity floor when OEM interval retention gaps cause merged buckets to severely undercount.
    val mergedSum = mergedTotals.values.sum()
    val aggSum = aggregatedFallback.values.sum()
    if (rangeDays >= 7 && aggSum > 0L && (mergedSum == 0L || mergedSum < (aggSum * 0.65).toLong())) {
      for ((pkg, aggMs) in aggregatedFallback) {
        mergedTotals[pkg] = maxOf(mergedTotals[pkg] ?: 0L, aggMs)
      }
    }

    return mergedTotals
  }

  internal fun computeProratedOverlapMillis(
    bucket: UsageBucketRecord,
    windowStart: Long,
    windowEnd: Long,
  ): Long {
    if (bucket.totalTimeInForeground <= 0L || windowEnd <= windowStart) return 0L
    if (bucket.lastTimeStamp <= windowStart || bucket.firstTimeStamp >= windowEnd) return 0L
    if (bucket.lastTimeUsed in 1 until windowStart) return 0L

    val maxPossible = (windowEnd - windowStart).coerceAtLeast(0L)
    if (bucket.firstTimeStamp >= windowStart && bucket.lastTimeStamp <= windowEnd) {
      return bucket.totalTimeInForeground.coerceAtMost(maxPossible)
    }

    val bucketSpan = (bucket.lastTimeStamp - bucket.firstTimeStamp).coerceAtLeast(1L)
    val overlapStart = maxOf(bucket.firstTimeStamp, windowStart)
    val overlapEnd = minOf(bucket.lastTimeStamp, windowEnd)
    if (overlapEnd <= overlapStart) return 0L
    val overlapSpan = overlapEnd - overlapStart
    val prorated =
      ((bucket.totalTimeInForeground.toDouble() * overlapSpan.toDouble()) / bucketSpan.toDouble())
        .toLong()
    return prorated.coerceIn(0L, minOf(bucket.totalTimeInForeground, overlapSpan))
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
      return EventUsageAggregation(emptyMap(), emptyMap(), emptyMap(), null)
    }
    val queryStart = windowStart - SIX_HOURS_MILLIS
    val usageEvents = runCatching { usm.queryEvents(queryStart, windowEnd) }.getOrNull()
      ?: return EventUsageAggregation(emptyMap(), emptyMap(), emptyMap(), null)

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
      return EventUsageAggregation(emptyMap(), emptyMap(), emptyMap(), null)
    }

    val sorted = events.sortedBy { it.timeStamp }
    val packageTotals = HashMap<String, Long>()
    val dailyTotals = HashMap<String, Long>()
    val dailyPackageTotals = HashMap<String, MutableMap<String, Long>>()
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

      var cursor = start
      while (cursor < end) {
        val nextMidnight = nextMidnightMillis(cursor, timeZone)
        val segEnd = minOf(end, nextMidnight)
        val segDelta = segEnd - cursor
        if (segDelta > 0L) {
          val dayKey = FocusStatsCalculator.dayKeyForMillis(cursor, timeZone)
          dailyTotals[dayKey] = (dailyTotals[dayKey] ?: 0L) + segDelta
          val dayPkgMap = dailyPackageTotals.getOrPut(dayKey) { HashMap() }
          dayPkgMap[pkg] = (dayPkgMap[pkg] ?: 0L) + segDelta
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

    val trailingPkg = activePackage
    if (trailingPkg != null) {
      val cappedEnd = minOf(windowEnd, activeStartMs + MAX_OPEN_SESSION_TRAILING_MILLIS)
      creditInterval(trailingPkg, activeStartMs, cappedEnd)
    }

    return EventUsageAggregation(
      packageUsageMillis = packageTotals,
      dailyTotalsMillis = dailyTotals,
      dailyPackageUsageMillis = dailyPackageTotals,
      earliestTimestampMillis = earliestTimestamp,
    )
  }

  private fun UsageStats.toBucketRecord(pkg: String): UsageBucketRecord =
    UsageBucketRecord(
      packageName = pkg,
      firstTimeStamp = firstTimeStamp,
      lastTimeStamp = lastTimeStamp,
      lastTimeUsed = lastTimeUsed,
      totalTimeInForeground = totalTimeInForeground,
    )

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
}

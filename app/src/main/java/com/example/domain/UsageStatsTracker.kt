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
  val className: String = "",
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
  val earliestRawEventMillis: Long? = earliestTimestampMillis,
)

object UsageStatsTracker {

  private const val ONE_DAY_MILLIS = 86_400_000L
  private const val TWO_HOURS_MILLIS = 2L * 3_600_000L
  private const val MAX_EVENT_QUERY_DAYS = 14L
  private const val MAX_OPEN_SESSION_TRAILING_MILLIS = 3L * 3_600_000L
  private const val DEFAULT_CLASS_KEY = "__default_activity__"

  // Matches android.app.usage.UsageEvents.Event constants directly so unit tests run cleanly on JVM.
  internal const val EVENT_MOVE_TO_FOREGROUND = 1
  internal const val EVENT_MOVE_TO_BACKGROUND = 2
  internal const val EVENT_SCREEN_INTERACTIVE = 15
  internal const val EVENT_SCREEN_NON_INTERACTIVE = 16
  internal const val EVENT_KEYGUARD_SHOWN = 17
  internal const val EVENT_KEYGUARD_HIDDEN = 18
  internal const val EVENT_ACTIVITY_STOPPED = 23
  internal const val EVENT_ACTIVITY_DESTROYED = 24
  internal const val EVENT_DEVICE_SHUTDOWN = 26
  internal const val EVENT_DEVICE_STARTUP = 27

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

    // Query raw UsageEvents up to 14 days back (OS event log retention window varies by device).
    val eventWindowStart =
      if (safeDays <= 1) todayMidnight
      else maxOf(rangeStart, todayMidnight - (MAX_EVENT_QUERY_DAYS - 1L) * ONE_DAY_MILLIS)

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
    val dailyRetentionStart =
      dailyRaw
        .asSequence()
        .filter { it.lastTimeStamp > rangeStart && it.firstTimeStamp < now && it.totalTimeInForeground > 0L }
        .minOfOrNull { maxOf(it.firstTimeStamp, rangeStart) }

    if (safeDays <= 1) {
      val rawEarliest = eventAgg.earliestRawEventMillis
      val eventsVerifiedAcrossMidnight =
        rawEarliest != null && rawEarliest <= todayMidnight + 60_000L
      val eventTotal = eventAgg.packageUsageMillis.values.sum()
      val strictTodayBuckets =
        dailyBuckets.filter { b ->
          b.firstTimeStamp >= todayMidnight - 60_000L && b.lastTimeUsed >= todayMidnight
        }
      if (eventsVerifiedAcrossMidnight && (eventTotal > 0L || strictTodayBuckets.isEmpty())) {
        return eventAgg.packageUsageMillis
      }
      val todayBucketMap = HashMap<String, Long>()
      if (strictTodayBuckets.isNotEmpty()) {
        for (b in strictTodayBuckets) {
          todayBucketMap[b.packageName] =
            ((todayBucketMap[b.packageName] ?: 0L) + b.totalTimeInForeground)
              .coerceAtMost(ONE_DAY_MILLIS)
        }
      } else {
        for (b in dailyBuckets) {
          val overlapMs =
            computeProratedOverlapMillis(
              bucket = b,
              windowStart = todayMidnight,
              windowEnd = now,
            )
          if (overlapMs > 0L) {
            todayBucketMap[b.packageName] =
              ((todayBucketMap[b.packageName] ?: 0L) + overlapMs)
                .coerceAtMost(ONE_DAY_MILLIS)
          }
        }
      }

      val bucketTotal = todayBucketMap.values.sum()
      return when {
        eventTotal == 0L && bucketTotal > 0L -> todayBucketMap
        rawEarliest == null && bucketTotal > 0L -> todayBucketMap
        rawEarliest != null && rawEarliest > todayMidnight + TWO_HOURS_MILLIS && bucketTotal > eventTotal -> {
          val merged = HashMap(eventAgg.packageUsageMillis)
          for ((pkg, ms) in todayBucketMap) {
            merged[pkg] = maxOf(merged[pkg] ?: 0L, ms)
          }
          merged
        }
        else -> eventAgg.packageUsageMillis
      }
    }

    // Multi-day (7d / 30d): layer exact UsageEvents + disjoint INTERVAL_DAILY / WEEKLY / MONTHLY.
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
    val weeklyRetentionStart =
      weeklyRaw
        .asSequence()
        .filter { it.lastTimeStamp > rangeStart && it.firstTimeStamp < now && it.totalTimeInForeground > 0L }
        .minOfOrNull { maxOf(it.firstTimeStamp, rangeStart) }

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
    val monthlyRetentionStart =
      monthlyRaw
        .asSequence()
        .filter { it.lastTimeStamp > rangeStart && it.firstTimeStamp < now && it.totalTimeInForeground > 0L }
        .minOfOrNull { maxOf(it.firstTimeStamp, rangeStart) }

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
      dailyRetentionStart = dailyRetentionStart,
      weeklyRetentionStart = weeklyRetentionStart,
      monthlyRetentionStart = monthlyRetentionStart,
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
    dailyRetentionStart: Long? = null,
    weeklyRetentionStart: Long? = null,
    monthlyRetentionStart: Long? = null,
  ): Map<String, Long> {
    if (windowEnd <= rangeStart) return emptyMap()
    val todayMidnight = localMidnightMillis(windowEnd, timeZone)
    val mergedTotals = HashMap<String, Long>()

    // Layer 1: Exact local-day UsageEvents for every day continuously covered by the event log.
    val rawEarliest = eventAgg.earliestRawEventMillis ?: eventAgg.earliestTimestampMillis
    val eventsTrustedFrom: Long =
      when {
        rawEarliest == null -> windowEnd
        rawEarliest <= rangeStart + TWO_HOURS_MILLIS -> rangeStart
        else -> {
          val rawDayStart = localMidnightMillis(rawEarliest, timeZone)
          when {
            rawEarliest - rawDayStart <= TWO_HOURS_MILLIS -> maxOf(rangeStart, rawDayStart)
            rawDayStart == todayMidnight -> todayMidnight
            else -> minOf(windowEnd, nextMidnightMillis(rawEarliest, timeZone))
          }
        }
      }

    var coveredFrom = windowEnd
    if (eventsTrustedFrom < windowEnd) {
      for ((dayKey, pkgMap) in eventAgg.dailyPackageUsageMillis) {
        val dayStart = FocusStatsCalculator.parseDayKeyStartMillis(dayKey, timeZone) ?: continue
        if (dayStart < eventsTrustedFrom || dayStart >= windowEnd) continue
        for ((pkg, ms) in pkgMap) {
          if (ms > 0L) {
            mergedTotals[pkg] = (mergedTotals[pkg] ?: 0L) + ms
          }
        }
      }
      if (mergedTotals.isNotEmpty() || eventAgg.packageUsageMillis.isNotEmpty()) {
        coveredFrom = eventsTrustedFrom
      }
    }

    // Layer 2: Disjoint INTERVAL_DAILY buckets strictly before eventsTrustedFrom.
    if (coveredFrom > rangeStart && dailyBuckets.isNotEmpty()) {
      val layer2End = coveredFrom
      val inferredDailyStart =
        dailyRetentionStart
          ?: dailyBuckets
            .asSequence()
            .filter { it.lastTimeStamp > rangeStart && it.firstTimeStamp < layer2End }
            .minOfOrNull { maxOf(it.firstTimeStamp, rangeStart) }
      val layer2Start = maxOf(rangeStart, inferredDailyStart ?: layer2End)
      if (layer2Start < layer2End) {
        var dailyAdded = false
        for (bucket in dailyBuckets) {
          val overlapMs =
            computeProratedOverlapMillis(
              bucket = bucket,
              windowStart = layer2Start,
              windowEnd = layer2End,
            )
          if (overlapMs > 0L) {
            mergedTotals[bucket.packageName] = (mergedTotals[bucket.packageName] ?: 0L) + overlapMs
            dailyAdded = true
          }
        }
        if (dailyAdded || dailyRetentionStart != null) {
          coveredFrom = layer2Start
        }
      }
    }

    // Layer 3: Disjoint INTERVAL_WEEKLY buckets strictly before Layer 2.
    if (coveredFrom > rangeStart && rangeDays > 1 && weeklyBuckets.isNotEmpty()) {
      val layer3End = coveredFrom
      val inferredWeeklyStart =
        weeklyRetentionStart
          ?: weeklyBuckets
            .asSequence()
            .filter { it.lastTimeStamp > rangeStart && it.firstTimeStamp < layer3End }
            .minOfOrNull { maxOf(it.firstTimeStamp, rangeStart) }
      val layer3Start = maxOf(rangeStart, inferredWeeklyStart ?: layer3End)
      if (layer3Start < layer3End) {
        var weeklyAdded = false
        for (bucket in weeklyBuckets) {
          val overlapMs =
            computeProratedOverlapMillis(
              bucket = bucket,
              windowStart = layer3Start,
              windowEnd = layer3End,
            )
          if (overlapMs > 0L) {
            mergedTotals[bucket.packageName] = (mergedTotals[bucket.packageName] ?: 0L) + overlapMs
            weeklyAdded = true
          }
        }
        if (weeklyAdded || weeklyRetentionStart != null) {
          coveredFrom = layer3Start
        }
      }
    }

    // Layer 4: Disjoint INTERVAL_MONTHLY buckets strictly before Layer 3.
    if (coveredFrom > rangeStart && rangeDays > 7 && monthlyBuckets.isNotEmpty()) {
      val layer4End = coveredFrom
      val inferredMonthlyStart =
        monthlyRetentionStart
          ?: monthlyBuckets
            .asSequence()
            .filter { it.lastTimeStamp > rangeStart && it.firstTimeStamp < layer4End }
            .minOfOrNull { maxOf(it.firstTimeStamp, rangeStart) }
      val layer4Start = maxOf(rangeStart, inferredMonthlyStart ?: layer4End)
      if (layer4Start < layer4End) {
        var monthlyAdded = false
        for (bucket in monthlyBuckets) {
          val overlapMs =
            computeProratedOverlapMillis(
              bucket = bucket,
              windowStart = layer4Start,
              windowEnd = layer4End,
            )
          if (overlapMs > 0L) {
            mergedTotals[bucket.packageName] = (mergedTotals[bucket.packageName] ?: 0L) + overlapMs
            monthlyAdded = true
          }
        }
        if (monthlyAdded || monthlyRetentionStart != null) {
          coveredFrom = layer4Start
        }
      }
    }

    // Only invoke queryAndAggregateUsageStats fallback when OEM interval retention drops most of the range.
    val totalWindowSpan = (windowEnd - rangeStart).coerceAtLeast(1L)
    val coveredSpan = (windowEnd - coveredFrom).coerceAtLeast(0L)
    val hasSufficientCoverage = coveredSpan >= (totalWindowSpan / 2L)
    val mergedSum = mergedTotals.values.sum()
    val aggSum = aggregatedFallback.values.sum()
    if (
      rangeDays >= 7 &&
        aggSum > 0L &&
        (mergedSum == 0L || (!hasSufficientCoverage && mergedSum < (aggSum * 0.50).toLong()))
    ) {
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
      return EventUsageAggregation(emptyMap(), emptyMap(), emptyMap(), null, null)
    }
    // 24h pre-buffer captures active overnight sessions and proves event log retention depth.
    val queryStart = windowStart - ONE_DAY_MILLIS
    val usageEvents = runCatching { usm.queryEvents(queryStart, windowEnd) }.getOrNull()
      ?: return EventUsageAggregation(emptyMap(), emptyMap(), emptyMap(), null, null)

    val records = ArrayList<UsageEventRecord>(512)
    var earliestRawEventMillis: Long? = null
    val event = UsageEvents.Event()
    while (usageEvents.hasNextEvent()) {
      usageEvents.getNextEvent(event)
      if (earliestRawEventMillis == null || event.timeStamp < earliestRawEventMillis) {
        earliestRawEventMillis = event.timeStamp
      }
      val type = event.eventType
      if (
        type == EVENT_MOVE_TO_FOREGROUND ||
          type == EVENT_MOVE_TO_BACKGROUND ||
          type == EVENT_ACTIVITY_STOPPED ||
          type == EVENT_ACTIVITY_DESTROYED ||
          type == EVENT_SCREEN_NON_INTERACTIVE ||
          type == EVENT_KEYGUARD_SHOWN ||
          type == EVENT_DEVICE_SHUTDOWN ||
          type == EVENT_DEVICE_STARTUP
      ) {
        records.add(
          UsageEventRecord(
            packageName = event.packageName.orEmpty(),
            eventType = type,
            timeStamp = event.timeStamp,
            className = event.className.orEmpty(),
          )
        )
      }
    }

    val userFacingCache = HashMap<String, Boolean>()
    fun shouldCreditPackage(pkg: String): Boolean {
      if (pkg.isBlank() || pkg in excludedPackages || pkg in launcherPackages) return false
      return userFacingCache.getOrPut(pkg) { isUserFacingApp(pm, pkg) }
    }

    val agg =
      computeUsageFromEvents(
        events = records,
        windowStart = windowStart,
        windowEnd = windowEnd,
        excludedPackages = excludedPackages,
        launcherPackages = launcherPackages,
        shouldCreditPackage = ::shouldCreditPackage,
      )
    return agg.copy(
      earliestRawEventMillis = earliestRawEventMillis ?: agg.earliestRawEventMillis,
    )
  }

  fun computeUsageFromEvents(
    events: List<UsageEventRecord>,
    windowStart: Long,
    windowEnd: Long,
    excludedPackages: Set<String> = emptySet(),
    launcherPackages: Set<String> = emptySet(),
    timeZone: TimeZone = TimeZone.getDefault(),
    shouldCreditPackage: (String) -> Boolean = { pkg ->
      pkg.isNotBlank() && pkg !in excludedPackages && pkg !in launcherPackages
    },
  ): EventUsageAggregation {
    if (windowEnd <= windowStart || events.isEmpty()) {
      return EventUsageAggregation(emptyMap(), emptyMap(), emptyMap(), null, null)
    }

    val sorted = events.sortedBy { it.timeStamp }
    val packageTotals = HashMap<String, Long>()
    val dailyTotals = HashMap<String, Long>()
    val dailyPackageTotals = HashMap<String, MutableMap<String, Long>>()
    var earliestInWindowTimestamp: Long? = null
    var earliestRawTimestamp: Long? = null

    var activePackage: String? = null
    var activeStartMs = 0L
    val activeClasses = ArrayList<String>(4)
    val unstoppedPauses = HashMap<String, Int>(4)

    fun creditInterval(pkg: String, rawStart: Long, rawEnd: Long) {
      if (!shouldCreditPackage(pkg)) return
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

    fun closeActiveSession(endTime: Long) {
      val current = activePackage ?: return
      creditInterval(current, activeStartMs, endTime)
      activePackage = null
      activeClasses.clear()
      unstoppedPauses.clear()
    }

    for (ev in sorted) {
      if (ev.timeStamp > windowEnd) break
      if (earliestRawTimestamp == null || ev.timeStamp < earliestRawTimestamp) {
        earliestRawTimestamp = ev.timeStamp
      }
      if (
        ev.timeStamp >= windowStart &&
          (earliestInWindowTimestamp == null || ev.timeStamp < earliestInWindowTimestamp)
      ) {
        earliestInWindowTimestamp = ev.timeStamp
      }
      val clsKey = ev.className.ifBlank { DEFAULT_CLASS_KEY }
      when (ev.eventType) {
        EVENT_MOVE_TO_FOREGROUND -> {
          val pkg = ev.packageName
          if (pkg.isBlank()) continue
          if (activePackage != null && activePackage != pkg) {
            closeActiveSession(ev.timeStamp)
          }
          if (activePackage == null) {
            activePackage = pkg
            activeStartMs = ev.timeStamp
            activeClasses.clear()
            unstoppedPauses.clear()
          }
          activeClasses.add(clsKey)
        }
        EVENT_MOVE_TO_BACKGROUND -> {
          if (activePackage == ev.packageName) {
            val removed = activeClasses.remove(clsKey)
            if (removed) {
              unstoppedPauses[clsKey] = (unstoppedPauses[clsKey] ?: 0) + 1
            } else if (clsKey == DEFAULT_CLASS_KEY && activeClasses.isNotEmpty()) {
              activeClasses.removeAt(0)
            }
            if (activeClasses.isEmpty()) {
              closeActiveSession(ev.timeStamp)
            }
          }
        }
        EVENT_ACTIVITY_STOPPED, EVENT_ACTIVITY_DESTROYED -> {
          if (activePackage == ev.packageName) {
            val pausedCount = unstoppedPauses[clsKey] ?: 0
            if (pausedCount > 0) {
              if (ev.eventType == EVENT_ACTIVITY_STOPPED) {
                unstoppedPauses[clsKey] = pausedCount - 1
              }
            } else {
              activeClasses.remove(clsKey)
              if (activeClasses.isEmpty()) {
                closeActiveSession(ev.timeStamp)
              }
            }
          }
        }
        EVENT_SCREEN_NON_INTERACTIVE,
        EVENT_KEYGUARD_SHOWN,
        EVENT_DEVICE_SHUTDOWN,
        EVENT_DEVICE_STARTUP -> {
          closeActiveSession(ev.timeStamp)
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
      earliestTimestampMillis = earliestInWindowTimestamp,
      earliestRawEventMillis = earliestRawTimestamp,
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

package com.example.domain

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import com.example.data.VaultLockPreferences
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppUsageShare(
  val packageName: String,
  val label: String,
  val foregroundMillis: Long,
  val percentage: Float,
)

enum class UsageComparisonStatus {
  PERMISSION_REQUIRED,
  COMPARISON_READY,
  INSUFFICIENT_PRE_INSTALL_DATA,
}

data class UsageComparisonReport(
  val status: UsageComparisonStatus = UsageComparisonStatus.PERMISSION_REQUIRED,
  val selectedRangeDays: Int = 7,
  val totalRangeUsageMillis: Long = 0L,
  val appShares: List<AppUsageShare> = emptyList(),
  val beforeDailyAverageMillis: Long? = null,
  val afterDailyAverageMillis: Long? = null,
  val dailySavedMillis: Long = 0L,
  val estimatedTotalSavedMillis: Long = 0L,
  val daysSinceInstall: Int = 0,
  val installTimeMillis: Long = 0L,
)

object UsageStatsTracker {

  private const val ONE_DAY_MILLIS = 86_400_000L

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
      val start = now - rangeDays.coerceAtLeast(1) * ONE_DAY_MILLIS
      val aggregatedMap =
        runCatching { usm.queryAndAggregateUsageStats(start, now) }.getOrNull().orEmpty()
      buildMap(aggregatedMap.size) {
        for ((pkg, stat) in aggregatedMap) {
          val fg = stat.totalTimeInForeground
          if (fg > 0L) {
            put(pkg, fg)
          }
        }
      }
    }

  suspend fun loadReport(
    context: Context,
    rangeDays: Int,
    preferences: VaultLockPreferences,
    onPersistBaseline: suspend (dailyUsageMillis: Long, recordedAtMillis: Long) -> Unit,
  ): UsageComparisonReport =
    withContext(Dispatchers.IO) {
      if (!PermissionStatusHelper.hasUsageAccess(context)) {
        return@withContext UsageComparisonReport(
          status = UsageComparisonStatus.PERMISSION_REQUIRED,
          selectedRangeDays = rangeDays,
        )
      }

      val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        ?: return@withContext UsageComparisonReport(
          status = UsageComparisonStatus.PERMISSION_REQUIRED,
          selectedRangeDays = rangeDays,
        )

      val now = System.currentTimeMillis()
      val pm = context.packageManager
      val installTime =
        runCatching {
          pm.getPackageInfo(context.packageName, 0).firstInstallTime
        }.getOrDefault(now)

      // 1. App breakdown for selected range (1 = since local midnight, 7 = last 7d, 30 = last 30d)
      val rangeStart =
        if (rangeDays <= 1) {
          Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
          }.timeInMillis
        } else {
          now - rangeDays * ONE_DAY_MILLIS
        }

      val aggregatedMap =
        runCatching { usm.queryAndAggregateUsageStats(rangeStart, now) }.getOrNull().orEmpty()

      val rawApps =
        aggregatedMap.values
          .asSequence()
          .filter { stat ->
            stat.totalTimeInForeground >= 1000L &&
              stat.packageName != context.packageName &&
              isUserFacingApp(pm, stat.packageName)
          }
          .map { stat ->
            val label = resolveAppLabel(pm, stat.packageName)
            Triple(stat.packageName, label, stat.totalTimeInForeground)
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

      // 2. Before Allagí vs After Allagí comparison
      var baselineDailyMs: Long? =
        preferences.baselineDailyUsageMillis.takeIf { it > 0L }

      if (baselineDailyMs == null && installTime < now) {
        val preInstallEnd = installTime
        val preInstallStart = preInstallEnd - (14L * ONE_DAY_MILLIS)
        val preDailyBuckets =
          runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, preInstallStart, preInstallEnd)
          }.getOrNull().orEmpty()

        val activePreDays = HashMap<String, Long>()
        for (bucket in preDailyBuckets) {
          if (bucket.lastTimeStamp > preInstallEnd || bucket.totalTimeInForeground <= 0L) continue
          if (bucket.packageName == context.packageName) continue
          if (!isUserFacingApp(pm, bucket.packageName)) continue
          val key = FocusStatsCalculator.dayKeyForMillis(bucket.firstTimeStamp)
          activePreDays[key] = (activePreDays[key] ?: 0L) + bucket.totalTimeInForeground
        }

        val validDays = activePreDays.values.filter { it >= 60_000L }
        if (validDays.isNotEmpty()) {
          val avg = validDays.sum() / validDays.size
          baselineDailyMs = avg
          onPersistBaseline(avg, now)
        }
      }

      // Compute post-install daily usage average (up to last 14 days since install)
      val daysSinceInstall = ((now - installTime).coerceAtLeast(0L) / ONE_DAY_MILLIS).toInt()
      val postStart = maxOf(installTime, now - (14L * ONE_DAY_MILLIS))
      val postBuckets =
        runCatching {
          usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, postStart, now)
        }.getOrNull().orEmpty()

      val activePostDays = HashMap<String, Long>()
      for (bucket in postBuckets) {
        if (bucket.firstTimeStamp < installTime || bucket.totalTimeInForeground <= 0L) continue
        if (bucket.packageName == context.packageName) continue
        if (!isUserFacingApp(pm, bucket.packageName)) continue
        val key = FocusStatsCalculator.dayKeyForMillis(bucket.firstTimeStamp)
        activePostDays[key] = (activePostDays[key] ?: 0L) + bucket.totalTimeInForeground
      }

      val postValidDays = activePostDays.values.filter { it >= 60_000L }
      val afterDailyMs =
        if (postValidDays.isNotEmpty()) {
          postValidDays.sum() / postValidDays.size
        } else if (totalRangeUsage > 0L && rangeDays <= 1) {
          totalRangeUsage
        } else {
          null
        }

      if (baselineDailyMs != null && afterDailyMs != null) {
        val dailySaved = baselineDailyMs - afterDailyMs
        val effectiveDays = maxOf(1, daysSinceInstall)
        val totalSaved = dailySaved * effectiveDays
        UsageComparisonReport(
          status = UsageComparisonStatus.COMPARISON_READY,
          selectedRangeDays = rangeDays,
          totalRangeUsageMillis = totalRangeUsage,
          appShares = shares,
          beforeDailyAverageMillis = baselineDailyMs,
          afterDailyAverageMillis = afterDailyMs,
          dailySavedMillis = dailySaved,
          estimatedTotalSavedMillis = totalSaved,
          daysSinceInstall = daysSinceInstall,
          installTimeMillis = installTime,
        )
      } else {
        UsageComparisonReport(
          status = UsageComparisonStatus.INSUFFICIENT_PRE_INSTALL_DATA,
          selectedRangeDays = rangeDays,
          totalRangeUsageMillis = totalRangeUsage,
          appShares = shares,
          beforeDailyAverageMillis = baselineDailyMs,
          afterDailyAverageMillis = afterDailyMs,
          daysSinceInstall = daysSinceInstall,
          installTimeMillis = installTime,
        )
      }
    }

  private fun isUserFacingApp(pm: PackageManager, packageName: String): Boolean {
    if (pm.getLaunchIntentForPackage(packageName) != null) return true
    val info = runCatching { pm.getApplicationInfo(packageName, 0) }.getOrNull() ?: return false
    val isSystem = (info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
    return !isSystem
  }

  private fun resolveAppLabel(pm: PackageManager, packageName: String): String {
    return runCatching {
      val info = pm.getApplicationInfo(packageName, 0)
      pm.getApplicationLabel(info).toString().ifBlank { packageName }
    }.getOrDefault(packageName)
  }
}

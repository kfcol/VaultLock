package com.example.domain

import com.example.data.AppListEntity
import com.example.data.AppListMode
import com.example.data.DailyAppUsageEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class PackageBudgetEvaluation(
  val isBlockedNow: Boolean = false,
  val isLaunchLimitExceeded: Boolean = false,
  val isBudgetExceeded: Boolean = false,
  val isPerLaunchExceeded: Boolean = false,
  val launchesToday: Int = 0,
  val launchLimit: Int = 0,
  val usedMinutesToday: Int = 0,
  val budgetMinutes: Int = 0,
  val isPauseRequired: Boolean = false,
)

object UsageBudgetEvaluator {

  fun budgetDayKey(
    nowMillis: Long,
    resetHour: Int,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): String {
    val safeReset = resetHour.coerceIn(0, 23)
    val cal =
      Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
        if (get(Calendar.HOUR_OF_DAY) < safeReset) {
          add(Calendar.DAY_OF_YEAR, -1)
        }
      }
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
    return fmt.format(cal.time)
  }

  fun parsePauseDurationChoices(rawChoices: String): List<Int> {
    val parsed =
      rawChoices
        .split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 1..240 }
        .distinct()
        .sorted()
    return parsed.ifEmpty { listOf(5, 15, 30) }
  }

  fun evaluatePackageForList(
    packageName: String,
    list: AppListEntity,
    isPackageInList: Boolean,
    usageTodayMillis: Long,
    usageRecord: DailyAppUsageEntity?,
    launchLimitsFeatureEnabled: Boolean,
    nowMillis: Long,
    pauseGrantedUntilMillis: Long = 0L,
    currentSessionLaunchDurationMillis: Long = 0L,
  ): PackageBudgetEvaluation {
    if (!isPackageInList) {
      return PackageBudgetEvaluation()
    }
    val effectiveUsedMillis = maxOf(usageTodayMillis, usageRecord?.usedMillis ?: 0L).coerceAtLeast(0L)
    val usedMinutes = (effectiveUsedMillis / 60_000L).toInt()
    val launchesToday = usageRecord?.launchCount ?: 0
    val resolvedMode = list.resolvedListMode()

    val budgetMinutes = list.dailyBudgetMinutes.coerceAtLeast(0)
    val budgetExceeded = budgetMinutes > 0 && effectiveUsedMillis >= budgetMinutes * 60_000L

    val launchLimit = if (launchLimitsFeatureEnabled) list.dailyLaunchLimit.coerceAtLeast(0) else 0
    val launchLimitExceeded = launchLimit > 0 && launchesToday >= launchLimit

    val maxPerLaunch = list.maxMinutesPerLaunch.coerceAtLeast(0)
    val perLaunchExceeded =
      maxPerLaunch > 0 && currentSessionLaunchDurationMillis >= maxPerLaunch * 60_000L

    val blockedNow = budgetExceeded || launchLimitExceeded || perLaunchExceeded
    val pauseRequired =
      !blockedNow &&
        resolvedMode == AppListMode.PAUSE_TO_OPEN &&
        pauseGrantedUntilMillis <= nowMillis

    return PackageBudgetEvaluation(
      isBlockedNow = blockedNow,
      isLaunchLimitExceeded = launchLimitExceeded,
      isBudgetExceeded = budgetExceeded,
      isPerLaunchExceeded = perLaunchExceeded,
      launchesToday = launchesToday,
      launchLimit = launchLimit,
      usedMinutesToday = usedMinutes,
      budgetMinutes = budgetMinutes,
      isPauseRequired = pauseRequired,
    )
  }
}

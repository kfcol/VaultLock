package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllowlistScope
import com.example.domain.DayStatBar
import com.example.domain.FocusStatsCalculator
import com.example.domain.FocusStatsExpansion
import com.example.domain.HeatMapCell
import com.example.domain.PersonalRecordsSummary
import com.example.domain.formatDurationCompact
import com.example.ui.VaultLockUiState
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import java.util.Locale

private val CHART_SLICE_COLORS =
  listOf(
    Color(0xFF4F8DFD),
    Color(0xFF22C55E),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFF8B5CF6),
    Color(0xFF14B8A6),
  )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
  uiState: VaultLockUiState,
  onSelectUsageRange: (Int) -> Unit,
  onSelectChartDays: (Int) -> Unit = {},
  onSetUsageBaselineWindowDays: (Int) -> Unit = {},
  onResetUsageTracking: () -> Unit = {},
  onOpenStatsAppFilter: () -> Unit = {},
  scrollResetToken: Int = 0,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val chartDays = uiState.preferences.statsChartDays
  val activeUsageRangeDays = uiState.preferences.statsUsageRangeDays
  var showAllApps by remember { mutableStateOf(false) }
  var showHeatMap by rememberSaveable { mutableStateOf(false) }
  val listState = rememberLazyListState()
  var lastAppliedResetToken by rememberSaveable { mutableIntStateOf(scrollResetToken) }

  LaunchedEffect(scrollResetToken) {
    if (scrollResetToken != lastAppliedResetToken) {
      lastAppliedResetToken = scrollResetToken
      if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
        listState.scrollToItem(0)
      }
    }
  }

  val summary =
    remember(uiState.lockDayStats, uiState.schedules, chartDays) {
      FocusStatsCalculator.computeSummary(
        dayStats = uiState.lockDayStats,
        schedules = uiState.schedules,
        chartDays = chartDays,
      )
    }
  val personalRecords =
    remember(uiState.lockDayStats, summary) {
      FocusStatsExpansion.computePersonalRecords(
        dayStats = uiState.lockDayStats,
        summary = summary,
      )
    }
  val heatMapWeeks =
    remember(uiState.lockDayStats) {
      FocusStatsExpansion.buildRollingHeatMapWeeks(
        dayStats = uiState.lockDayStats,
        weeks = 12,
      )
    }

  val defaultOrLockNowList = uiState.lockNowAppList ?: uiState.defaultAppList
  val defaultListPackages =
    remember(defaultOrLockNowList, uiState.allowedPackagesByScope) {
      defaultOrLockNowList?.let {
        uiState.allowedPackagesByScope[AllowlistScope.listScopeKey(it.id)].orEmpty()
      }.orEmpty()
    }
  val defaultListIsBlocklist = defaultOrLockNowList?.isBlocklistMode == true

  val report = uiState.usageComparisonReport
  val totalLockedMinutes = (summary.totalLockedMillis / 60_000L).toInt()
  val lockedTimeValue =
    if (summary.totalLockedMillis in 1L..59_999L) "<1m"
    else if (totalLockedMinutes == 0) "0m"
    else formatDurationCompact(totalLockedMinutes)

  val excludedStatsCount = uiState.preferences.statsExcludedPackages.size

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      state = listState,
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(contentType = "header") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Focus Stats",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Lock streaks, schedule consistency milestones, and screen time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Celebratory Milestone Banner (Kept from screenshot)
      val headlineCongrats = summary.headlineCongratulation
      if (headlineCongrats != null) {
        item(contentType = "congrats_banner") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("stats_congratulations_banner"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(30.dp),
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Consistency Milestone",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                  text = headlineCongrats,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
          }
        }
      }

      // 2x2 KPI Grid (Kept from screenshot)
      item(contentType = "kpi_grid") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StatKpiCard(
              icon = Icons.Filled.LocalFireDepartment,
              label = "Current Streak",
              value = "${summary.currentStreakDays} ${if (summary.currentStreakDays == 1) "day" else "days"}",
              tint = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.weight(1f).testTag("stat_current_streak"),
            )
            StatKpiCard(
              icon = Icons.Filled.EmojiEvents,
              label = "Best Streak",
              value = "${summary.bestStreakDays} ${if (summary.bestStreakDays == 1) "day" else "days"}",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f).testTag("stat_best_streak"),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StatKpiCard(
              icon = Icons.Filled.LockClock,
              label = "Locked Time",
              value = lockedTimeValue,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.weight(1f).testTag("stat_locked_time"),
            )
            StatKpiCard(
              icon = Icons.Filled.Shield,
              label = "Blocked Taps",
              value = "${summary.totalBlockedAttempts}",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.weight(1f).testTag("stat_blocked_attempts"),
            )
          }
        }
      }

      // Daily Lock Chart Card (Kept from screenshot)
      item(contentType = "lock_chart_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.BarChart,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                SingleLineFitText(
                  text = "Daily Locked Activity",
                  style = MaterialTheme.typography.titleMedium,
                  minFontSizeRatio = 0.7f,
                )
              }
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                listOf(7, 14).forEach { days ->
                  FilterChip(
                    selected = chartDays == days,
                    onClick = { onSelectChartDays(days) },
                    label = { SingleLineFitText(text = "${days}d") },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                    modifier = Modifier.testTag("chart_range_${days}d"),
                  )
                }
                IconButton(
                  onClick = { showHeatMap = !showHeatMap },
                  modifier = Modifier.testTag("toggle_stats_heatmap_button"),
                ) {
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color =
                      if (showHeatMap) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border =
                      BorderStroke(
                        1.dp,
                        if (showHeatMap) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant,
                      ),
                    modifier = Modifier.size(32.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription =
                          if (showHeatMap) "Hide 12-week consistency heat map"
                          else "Show 12-week consistency heat map",
                        tint =
                          if (showHeatMap) MaterialTheme.colorScheme.onPrimaryContainer
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }

            LockActivityBarChart(
              bars = summary.recentBars,
              modifier = Modifier.fillMaxWidth(),
            )

            Text(
              text =
                "${summary.totalLockDays} successful lock ${if (summary.totalLockDays == 1) "day" else "days"} • ${summary.totalCompletedSessions} completed Lock Now ${if (summary.totalCompletedSessions == 1) "session" else "sessions"}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            AnimatedVisibility(visible = showHeatMap) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalDivider()
                MonthlyConsistencyHeatMap(weeks = heatMapWeeks)
              }
            }
          }
        }
      }

      // Personal Records & Milestones (#30)
      item(contentType = "personal_records_card") {
        PersonalRecordsCard(records = personalRecords)
      }

      // Reworked Section 1: Schedule Consistency with live milestone progress
      item(contentType = "schedule_consistency_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.Schedule,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                )
                SingleLineFitText(
                  text = "Schedule Consistency",
                  style = MaterialTheme.typography.titleMedium,
                  minFontSizeRatio = 0.7f,
                )
              }
              StatusPill(
                text = "${summary.scheduleConsistencies.size} ACTIVE",
                containerColor =
                  if (summary.scheduleConsistencies.isNotEmpty())
                    MaterialTheme.colorScheme.secondaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor =
                  if (summary.scheduleConsistencies.isNotEmpty())
                    MaterialTheme.colorScheme.onSecondaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            if (summary.scheduleConsistencies.isEmpty()) {
              Text(
                text =
                  "Enable a recurring schedule in Schedules to track unbroken streaks toward 3-day, 1-week, and 1-month milestones.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              summary.scheduleConsistencies.forEach { item ->
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceContainerHigh,
                  border =
                    BorderStroke(
                      1.dp,
                      if (item.milestoneTitle != null) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                      } else {
                        MaterialTheme.colorScheme.outlineVariant
                      },
                    ),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                      )
                      StatusPill(
                        text = item.milestoneTitle ?: item.durationText,
                        containerColor =
                          if (item.milestoneTitle != null) MaterialTheme.colorScheme.secondaryContainer
                          else MaterialTheme.colorScheme.primaryContainer,
                        contentColor =
                          if (item.milestoneTitle != null) MaterialTheme.colorScheme.onSecondaryContainer
                          else MaterialTheme.colorScheme.onPrimaryContainer,
                      )
                    }
                    Text(
                      text = item.congratulationMessage ?: "${item.durationText} — keep it going!",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Reworked Section 2: Screen Time & App Breakdown (Event-accurate + interactive)
      item(contentType = "usage_comparison_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.QueryStats,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Screen Time & Apps",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (uiState.systemStatus.isUsageAccessGranted) {
                  IconButton(
                    onClick = { onSelectUsageRange(activeUsageRangeDays) },
                    modifier = Modifier.testTag("refresh_usage_stats_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Refresh,
                      contentDescription = "Refresh Screen Time",
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                StatusPill(
                  text = if (uiState.systemStatus.isUsageAccessGranted) "LIVE" else "ACCESS NEEDED",
                  containerColor =
                    if (uiState.systemStatus.isUsageAccessGranted) {
                      MaterialTheme.colorScheme.secondaryContainer
                    } else {
                      MaterialTheme.colorScheme.tertiaryContainer
                    },
                  contentColor =
                    if (uiState.systemStatus.isUsageAccessGranted) {
                      MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                      MaterialTheme.colorScheme.onTertiaryContainer
                    },
                )
              }
            }

            if (!uiState.systemStatus.isUsageAccessGranted) {
              Text(
                text =
                  "Grant Android Usage Access so Allagí can measure accurate foreground app time and break down your top apps.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(
                onClick = {
                  context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("stats_grant_usage_access_button"),
              ) {
                SingleLineFitText(text = "Grant Usage Access")
              }
            } else {
              // Range selector + compact app exclusion filter button
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                FlowRow(
                  modifier = Modifier.weight(1f),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  listOf(1 to "Today", 7 to "7 Days", 30 to "30 Days").forEach { (days, label) ->
                    FilterChip(
                      selected = activeUsageRangeDays == days,
                      onClick = { onSelectUsageRange(days) },
                      label = { SingleLineFitText(text = label) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                          selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                      modifier = Modifier.testTag("usage_range_${days}d"),
                    )
                  }
                }
                IconButton(
                  onClick = onOpenStatsAppFilter,
                  modifier = Modifier.testTag("stats_filter_apps_button"),
                ) {
                  BadgedBox(
                    badge = {
                      if (excludedStatsCount > 0) {
                        Badge(
                          containerColor = MaterialTheme.colorScheme.primary,
                          contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) {
                          Text(
                            text = if (excludedStatsCount > 99) "99+" else "$excludedStatsCount",
                            style = MaterialTheme.typography.labelSmall,
                          )
                        }
                      }
                    }
                  ) {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color =
                        if (excludedStatsCount > 0) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                      border =
                        BorderStroke(
                          width = 1.dp,
                          color =
                            if (excludedStatsCount > 0)
                              MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                      modifier = Modifier.size(34.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Filled.Tune,
                          contentDescription = "Choose tracked apps",
                          tint =
                            if (excludedStatsCount > 0)
                              MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                    }
                  }
                }
              }

              if (excludedStatsCount > 0) {
                Surface(
                  onClick = onOpenStatsAppFilter,
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceContainerLow,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.testTag("stats_excluded_summary_chip"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.VisibilityOff,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(14.dp),
                    )
                    Text(
                      text =
                        "$excludedStatsCount ${if (excludedStatsCount == 1) "app" else "apps"} excluded • Tap to manage",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }

              if (uiState.isLoadingUsageStats) {
                LinearProgressIndicator(
                  modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                )
              }

              // Donut chart + Top Apps Percentage List
              if (report.appShares.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text =
                      if (excludedStatsCount > 0) {
                        "No foreground usage recorded for included apps in this window."
                      } else {
                        "No foreground app usage recorded for this window yet."
                      },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  if (excludedStatsCount > 0) {
                    TextButton(
                      onClick = onOpenStatsAppFilter,
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                      modifier = Modifier.testTag("stats_empty_manage_excluded_button"),
                    ) {
                      SingleLineFitText(text = "Manage Tracked Apps")
                    }
                  }
                }
              } else {
                val topSlices = report.appShares.take(5)
                val otherPct =
                  (100f - topSlices.sumOf { it.percentage.toDouble() }.toFloat()).coerceAtLeast(0f)

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                  UsageDonutChart(
                    percentages =
                      buildList {
                        topSlices.forEach { add(it.percentage) }
                        if (otherPct > 0.5f) add(otherPct)
                      },
                    modifier = Modifier.size(116.dp),
                  )
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.PieChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                      )
                      SingleLineFitText(
                        text = "Total: ${formatMillisDuration(report.totalRangeUsageMillis)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                    topSlices.forEachIndexed { idx, appShare ->
                      val sliceColor = CHART_SLICE_COLORS[idx % CHART_SLICE_COLORS.size]
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Box(
                          modifier = Modifier.size(8.dp).clip(CircleShape).background(sliceColor)
                        )
                        Text(
                          text = appShare.label,
                          style = MaterialTheme.typography.labelMedium,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f),
                        )
                        SingleLineFitText(
                          text = String.format(Locale.US, "%.0f%%", appShare.percentage),
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }

                val visibleShares =
                  if (showAllApps) report.appShares.take(15) else report.appShares.take(5)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  visibleShares.forEachIndexed { idx, share ->
                    val barColor =
                      if (idx < 5) CHART_SLICE_COLORS[idx % CHART_SLICE_COLORS.size]
                      else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    val inDefaultList = share.packageName in defaultListPackages
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      AppIconThumbnail(
                        packageName = share.packageName,
                        contentDescription = share.label,
                        size = 34.dp,
                      )
                      Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                          ) {
                            Text(
                              text = share.label,
                              style = MaterialTheme.typography.titleSmall,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                              modifier = Modifier.weight(1f, fill = false),
                            )
                            if (inDefaultList) {
                              StatusPill(
                                text = if (defaultListIsBlocklist) "BLOCKED" else "ALLOWED",
                                containerColor =
                                  if (defaultListIsBlocklist)
                                    MaterialTheme.colorScheme.errorContainer
                                  else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor =
                                  if (defaultListIsBlocklist)
                                    MaterialTheme.colorScheme.onErrorContainer
                                  else MaterialTheme.colorScheme.onSecondaryContainer,
                              )
                            }
                          }
                          SingleLineFitText(
                            text =
                              "${formatMillisDuration(share.foregroundMillis)} • ${String.format(Locale.US, "%.1f%%", share.percentage)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                        LinearProgressIndicator(
                          progress = { (share.percentage / 100f).coerceIn(0.02f, 1f) },
                          color = barColor,
                          trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                          modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        )
                      }
                    }
                  }

                  if (report.appShares.size > 5) {
                    TextButton(
                      onClick = { showAllApps = !showAllApps },
                      modifier = Modifier.align(Alignment.CenterHorizontally).testTag("toggle_all_apps_usage"),
                    ) {
                      Text(
                        if (showAllApps) "Show Top 5"
                        else "Show Top ${minOf(15, report.appShares.size)} Apps"
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      item(contentType = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
    }
  }
}

@Composable
private fun StatKpiCard(
  icon: ImageVector,
  label: String,
  value: String,
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(18.dp),
        )
        SingleLineFitText(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      SingleLineFitText(
        text = value,
        style =
          if (value.length >= 9) MaterialTheme.typography.titleLarge
          else MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        minFontSizeRatio = 0.55f,
      )
    }
  }
}

@Composable
private fun LockActivityBarChart(
  bars: List<DayStatBar>,
  modifier: Modifier = Modifier,
) {
  val primaryColor = MaterialTheme.colorScheme.primary
  val successColor = MaterialTheme.colorScheme.secondary
  val emptyTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
  val maxMinutes = remember(bars) { (bars.maxOfOrNull { it.lockedMinutes } ?: 0f).coerceAtLeast(30f) }
  var selectedIndex by remember(bars) { mutableStateOf<Int?>(null) }
  val selectedBar = selectedIndex?.let { idx -> bars.getOrNull(idx) }

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (selectedBar != null) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
          modifier = Modifier.testTag("selected_bar_hours_callout"),
        ) {
          Text(
            text = "${selectedBar.shortLabel}: ${formatBarHoursVerbose(selectedBar.lockedMinutes)} locked",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      } else {
        Text(
          text = "Tap any bar to inspect hours locked",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.Bottom,
    ) {
      bars.forEachIndexed { index, bar ->
        val isSelected = selectedIndex == index
        val fraction =
          when {
            bar.lockedMinutes > 0f -> (bar.lockedMinutes / maxMinutes).coerceIn(0.12f, 1f)
            bar.hadLockSuccess -> 0.14f
            else -> 0f
          }
        val barFillColor =
          when {
            isSelected && bar.hadLockSuccess -> successColor
            isSelected -> primaryColor
            bar.hadLockSuccess -> successColor.copy(alpha = 0.85f)
            else -> primaryColor.copy(alpha = 0.85f)
          }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier =
            Modifier.weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .clickable {
                selectedIndex = if (isSelected) null else index
              }
              .padding(vertical = 2.dp)
              .testTag("activity_bar_$index"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.height(20.dp),
          ) {
            if (isSelected) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                modifier = Modifier.testTag("activity_bar_popup_$index"),
              ) {
                SingleLineFitText(
                  text = formatBarHoursShort(bar.lockedMinutes),
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.inverseOnSurface,
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
              }
            }
          }

          Box(
            contentAlignment = Alignment.BottomCenter,
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 2.dp)
                .height(96.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(emptyTrackColor)
                .then(
                  if (isSelected) {
                    Modifier.border(
                      1.5.dp,
                      MaterialTheme.colorScheme.primary,
                      RoundedCornerShape(6.dp),
                    )
                  } else {
                    Modifier
                  }
                ),
          ) {
            if (fraction > 0f) {
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .height((96f * fraction).dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(barFillColor)
              )
            }
          }

          if (bars.size <= 7) {
            SingleLineFitText(
              text = bar.shortLabel,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
              color =
                when {
                  isSelected -> MaterialTheme.colorScheme.primary
                  bar.hadLockSuccess -> MaterialTheme.colorScheme.secondary
                  else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
          }
        }
      }
    }

    if (bars.size > 7) {
      val labelIndices =
        remember(bars.size) {
          val last = bars.lastIndex
          listOf(0, last / 3, (last * 2) / 3, last).distinct()
        }
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        labelIndices.forEach { idx ->
          val bar = bars[idx]
          val isSelected = selectedIndex == idx
          Text(
            text = bar.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color =
              when {
                isSelected -> MaterialTheme.colorScheme.primary
                bar.hadLockSuccess -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
            maxLines = 1,
          )
        }
      }
    }
  }
}

private fun formatBarHoursShort(lockedMinutes: Float): String {
  val hours = (lockedMinutes / 60f).coerceAtLeast(0f)
  return when {
    hours <= 0f -> "0h"
    hours < 0.1f -> "<0.1h"
    else -> {
      val roundedTenths = (hours * 10f).toInt() / 10f
      if (roundedTenths % 1f == 0f) "${roundedTenths.toInt()}h"
      else String.format(Locale.US, "%.1fh", hours)
    }
  }
}

private fun formatBarHoursVerbose(lockedMinutes: Float): String {
  val hours = (lockedMinutes / 60f).coerceAtLeast(0f)
  val totalMins = lockedMinutes.toInt().coerceAtLeast(0)
  return when {
    totalMins == 0 -> "0h"
    hours < 0.1f -> "${totalMins}m (${String.format(Locale.US, "%.2fh", hours)})"
    else -> "${String.format(Locale.US, "%.1f", hours)}h (${formatDurationCompact(totalMins)})"
  }
}

@Composable
private fun UsageDonutChart(
  percentages: List<Float>,
  modifier: Modifier = Modifier,
) {
  val emptyTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
  Canvas(modifier = modifier) {
    val strokeWidth = 18.dp.toPx()
    val inset = strokeWidth / 2f
    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
    val topLeft = Offset(inset, inset)
    if (percentages.isEmpty()) {
      drawArc(
        color = emptyTrackColor,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth),
      )
      return@Canvas
    }

    var startAngle = -90f
    val gap = if (percentages.size > 1) 3f else 0f
    percentages.forEachIndexed { idx, pct ->
      val sweep = ((pct / 100f) * 360f - gap).coerceAtLeast(2f)
      val color =
        if (idx < CHART_SLICE_COLORS.size) CHART_SLICE_COLORS[idx]
        else emptyTrackColor
      drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
      )
      startAngle += sweep + gap
    }
  }
}

private fun formatMillisDuration(millis: Long): String {
  val totalMinutes = (millis / 60_000L).toInt()
  if (totalMinutes <= 0) {
    val secs = (millis / 1000L).toInt().coerceAtLeast(0)
    return "${secs}s"
  }
  return formatDurationCompact(totalMinutes)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonalRecordsCard(records: PersonalRecordsSummary) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().testTag("personal_records_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.MilitaryTech,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(20.dp),
          )
          SingleLineFitText(
            text = "Personal Records & Badges",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.weight(1f),
          )
        }
        StatusPill(
          text = records.nextMilestoneLabel,
          containerColor = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        RecordMetricMiniBox(
          label = "Total Focus",
          value =
            if (records.totalFocusHours in 0.01f..0.99f) "<1h"
            else String.format(Locale.US, "%.1fh", records.totalFocusHours),
          modifier = Modifier.weight(1f),
        )
        RecordMetricMiniBox(
          label = "Best Day",
          value =
            if (records.longestSingleDayMinutes <= 0L) "0m"
            else formatDurationCompact(records.longestSingleDayMinutes.toInt()),
          modifier = Modifier.weight(1f),
        )
        RecordMetricMiniBox(
          label = "Best Streak",
          value = "${records.longestStreakDays}d",
          modifier = Modifier.weight(1f),
        )
      }

      if (records.unlockedMilestones.isEmpty()) {
        Text(
          text = "Complete your first lock day to start unlocking milestone badges.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          records.unlockedMilestones.forEach { badge ->
            StatusPill(
              text = badge,
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RecordMetricMiniBox(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      SingleLineFitText(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun MonthlyConsistencyHeatMap(weeks: List<List<HeatMapCell>>) {
  var selectedCell by remember(weeks) { mutableStateOf<HeatMapCell?>(null) }
  val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest
  val level1Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
  val level2Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
  val level3Color = MaterialTheme.colorScheme.primary

  Column(
    modifier = Modifier.fillMaxWidth().testTag("monthly_consistency_heatmap"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      SingleLineFitText(
        text = "12-Week Consistency Heat Map",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
      )
      selectedCell?.let { cell ->
        StatusPill(
          text = "${cell.dayKey}: ${formatDurationCompact(cell.lockedMinutes.toInt())}",
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      } ?: SingleLineFitText(
        text = "Tap a square to inspect",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(end = 4.dp),
      ) {
        listOf("M", "", "W", "", "F", "", "S").forEach { dayLbl ->
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.height(14.dp).width(14.dp),
          ) {
            if (dayLbl.isNotEmpty()) {
              Text(
                text = dayLbl,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      weeks.forEach { weekCol ->
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          weekCol.forEach { cell ->
            val cellColor =
              when {
                cell.isFuture -> emptyColor.copy(alpha = 0.45f)
                cell.intensityLevel >= 3 -> level3Color
                cell.intensityLevel == 2 -> level2Color
                cell.intensityLevel == 1 -> level1Color
                else -> emptyColor
              }
            val isSelected = selectedCell?.dayKey == cell.dayKey
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(14.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(cellColor)
                  .then(
                    if (isSelected) {
                      Modifier.border(
                        1.5.dp,
                        MaterialTheme.colorScheme.onSurface,
                        RoundedCornerShape(4.dp),
                      )
                    } else {
                      Modifier
                    }
                  )
                  .clickable(enabled = !cell.isFuture) {
                    selectedCell = if (isSelected) null else cell
                  }
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Less",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(end = 4.dp),
      )
      listOf(emptyColor, level1Color, level2Color, level3Color).forEach { swatch ->
        Box(
          modifier =
            Modifier.padding(horizontal = 2.dp)
              .size(10.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(swatch)
        )
      }
      Text(
        text = "More",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp),
      )
    }
  }
}

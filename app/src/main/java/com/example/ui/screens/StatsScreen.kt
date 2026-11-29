package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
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
import com.example.domain.DayStatBar
import com.example.domain.FocusStatsCalculator
import com.example.domain.UsageComparisonStatus
import com.example.domain.formatDurationCompact
import com.example.ui.VaultLockUiState
import com.example.ui.components.AdaptiveButtonRow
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
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var chartDays by remember { mutableIntStateOf(7) }

  val summary =
    remember(uiState.lockDayStats, uiState.schedules, chartDays) {
      FocusStatsCalculator.computeSummary(
        dayStats = uiState.lockDayStats,
        schedules = uiState.schedules,
        chartDays = chartDays,
      )
    }

  val report = uiState.usageComparisonReport
  val totalLockedMinutes = (summary.totalLockedMillis / 60_000L).toInt()
  val lockedTimeValue =
    if (summary.totalLockedMillis in 1L..59_999L) "<1m"
    else if (totalLockedMinutes == 0) "0m"
    else formatDurationCompact(totalLockedMinutes)

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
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
            text = "Lock streaks, schedule consistency milestones, and before-vs-after screen time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Celebratory Milestone Banner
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

      // 2x2 KPI Grid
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
              label = "Total Locked Time",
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

      // Daily Lock Chart Card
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
                Text(
                  text = "Daily Locked Activity",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 14).forEach { days ->
                  FilterChip(
                    selected = chartDays == days,
                    onClick = { chartDays = days },
                    label = { SingleLineFitText(text = "${days}d") },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                    modifier = Modifier.testTag("chart_range_${days}d"),
                  )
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
          }
        }
      }

      // Schedule Consistency & Milestones Card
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
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Text(
                text = "Schedule Consistency",
                style = MaterialTheme.typography.titleMedium,
              )
            }

            if (summary.scheduleConsistencies.isEmpty()) {
              Text(
                text =
                  "Enable a recurring schedule in Schedules to track how many days or months you keep it running without disabling it.",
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

      // Usage Tracking & Before-vs-After Comparison Card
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
                  text = "Screen Time & App Breakdown",
                  style = MaterialTheme.typography.titleMedium,
                )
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

            if (!uiState.systemStatus.isUsageAccessGranted) {
              Text(
                text =
                  "Grant Android Usage Access so Allagí can calculate your real per-app percentages and compare your daily screen time before vs. after installing Allagí.",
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
              // Range selector
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(1 to "Today", 7 to "7 Days", 30 to "30 Days").forEach { (days, label) ->
                  FilterChip(
                    selected = report.selectedRangeDays == days,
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

              if (uiState.isLoadingUsageStats) {
                LinearProgressIndicator(
                  modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                )
              }

              // Before Allagí vs After Allagí Comparison
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.secondary,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = "Before vs. After Allagí",
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }

                  val beforeMs = report.beforeDailyAverageMillis
                  val afterMs = report.afterDailyAverageMillis
                  if (
                    report.status == UsageComparisonStatus.COMPARISON_READY &&
                      beforeMs != null &&
                      afterMs != null
                  ) {
                    AdaptiveButtonRow(
                      stackBreakpoint = 280.dp,
                      first = { cardMod ->
                        Surface(
                          shape = RoundedCornerShape(10.dp),
                          color = MaterialTheme.colorScheme.surfaceContainerLow,
                          modifier = cardMod,
                        ) {
                          Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                          ) {
                            SingleLineFitText(
                              text = "Before (Daily Avg)",
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SingleLineFitText(
                              text = formatMillisDuration(beforeMs),
                              style = MaterialTheme.typography.titleMedium,
                              fontWeight = FontWeight.Bold,
                            )
                          }
                        }
                      },
                      second = { cardMod ->
                        Surface(
                          shape = RoundedCornerShape(10.dp),
                          color = MaterialTheme.colorScheme.surfaceContainerLow,
                          modifier = cardMod,
                        ) {
                          Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                          ) {
                            SingleLineFitText(
                              text = "After (Daily Avg)",
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SingleLineFitText(
                              text = formatMillisDuration(afterMs),
                              style = MaterialTheme.typography.titleMedium,
                              fontWeight = FontWeight.Bold,
                              color = MaterialTheme.colorScheme.primary,
                            )
                          }
                        }
                      },
                    )

                    val savedToday = report.dailySavedMillis
                    val totalSaved = report.estimatedTotalSavedMillis
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color =
                        if (savedToday > 0L) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text(
                        text =
                          if (savedToday > 0L) {
                            "Saved ~${formatMillisDuration(savedToday)}/day (${formatMillisDuration(totalSaved)} est. total over ${maxOf(1, report.daysSinceInstall)}d)"
                          } else {
                            "Daily usage currently ${formatMillisDuration(-savedToday)}/day higher than pre-install average."
                          },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color =
                          if (savedToday > 0L) MaterialTheme.colorScheme.onSecondaryContainer
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp),
                      )
                    }
                  } else {
                    Text(
                      text =
                        if (afterMs != null) {
                          "Current daily average since install: ${formatMillisDuration(afterMs)}/day. Pre-install daily baseline wasn't retained by Android on this device yet."
                        } else {
                          "Collecting your daily usage baseline after installing Allagí (day ${report.daysSinceInstall}). Keep Usage Access enabled to build before-vs-after insights."
                        },
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }

              // Donut chart + Top Apps Percentage List
              if (report.appShares.isEmpty()) {
                Text(
                  text = "No foreground app usage recorded for this window yet.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  report.appShares.take(15).forEachIndexed { idx, share ->
                    val barColor =
                      if (idx < 5) CHART_SLICE_COLORS[idx % CHART_SLICE_COLORS.size]
                      else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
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
                          Text(
                            text = share.label,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                          )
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
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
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

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
      if (bars.isEmpty()) return@Canvas
      val count = bars.size
      val spacing = 8.dp.toPx()
      val totalSpacing = spacing * (count - 1).coerceAtLeast(0)
      val barWidth = ((size.width - totalSpacing) / count).coerceAtLeast(4f)
      val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

      bars.forEachIndexed { index, bar ->
        val x = index * (barWidth + spacing)
        drawRoundRect(
          color = emptyTrackColor,
          topLeft = Offset(x, 0f),
          size = Size(barWidth, size.height),
          cornerRadius = corner,
        )
        val fraction =
          when {
            bar.lockedMinutes > 0f -> (bar.lockedMinutes / maxMinutes).coerceIn(0.12f, 1f)
            bar.hadLockSuccess -> 0.14f
            else -> 0f
          }
        if (fraction > 0f) {
          val h = size.height * fraction
          drawRoundRect(
            color = if (bar.hadLockSuccess) successColor else primaryColor,
            topLeft = Offset(x, size.height - h),
            size = Size(barWidth, h),
            cornerRadius = corner,
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      bars.forEach { bar ->
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.weight(1f),
        ) {
          SingleLineFitText(
            text = bar.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            color =
              if (bar.hadLockSuccess) MaterialTheme.colorScheme.secondary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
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

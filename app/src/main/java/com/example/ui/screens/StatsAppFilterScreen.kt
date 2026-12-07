package com.example.ui.screens

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.SearchMatchEngine
import com.example.domain.formatDurationCompact
import com.example.ui.VaultLockUiState
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.BackToTopButton
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.UnifiedSearchBar
import com.example.ui.components.activeRangeForField
import com.example.ui.components.buildHighlightedText
import com.example.ui.components.rememberSearchHighlightColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class StatsFilterAppEntry(
  val packageName: String,
  val label: String,
  val isSystemApp: Boolean,
  val usageMillis: Long,
  val isOwnApp: Boolean,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsAppFilterScreen(
  uiState: VaultLockUiState,
  onBack: () -> Unit,
  onSetAppIncluded: (packageName: String, included: Boolean) -> Unit,
  onResetAllIncluded: () -> Unit,
  onNotifySettingsSaved: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val ownPackage = context.packageName
  val excludedPackages = uiState.preferences.statsExcludedPackages
  val reportShares = uiState.usageComparisonReport.appShares

  var searchQuery by rememberSaveable { mutableStateOf("") }
  var sortByMostUsed by rememberSaveable { mutableStateOf(true) }
  var showExcludedOnly by rememberSaveable { mutableStateOf(false) }
  var showSystemApps by rememberSaveable { mutableStateOf(false) }
  var modified by remember { mutableStateOf(false) }

  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val showBackToTop by remember {
    derivedStateOf {
      listState.firstVisibleItemIndex >= 4 ||
        (listState.firstVisibleItemIndex >= 2 && listState.firstVisibleItemScrollOffset > 180)
    }
  }

  val handleBack = {
    if (modified) {
      modified = false
      onNotifySettingsSaved()
    }
    onBack()
  }

  BackHandler(onBack = handleBack)

  val allEntries =
    remember(
      uiState.installedApps,
      uiState.appUsageMillisByPackage,
      reportShares,
      excludedPackages,
      ownPackage,
    ) {
      val pm = context.packageManager
      val shareMillisByPkg = reportShares.associate { it.packageName to it.foregroundMillis }
      val shareLabelByPkg = reportShares.associate { it.packageName to it.label }
      val byPackage = LinkedHashMap<String, StatsFilterAppEntry>()

      fun resolvedUsage(pkg: String): Long =
        maxOf(uiState.appUsageMillisByPackage[pkg] ?: 0L, shareMillisByPkg[pkg] ?: 0L)

      fun buildFallbackEntry(pkg: String): StatsFilterAppEntry {
        val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
        val label =
          shareLabelByPkg[pkg]
            ?: appInfo?.let {
              runCatching { pm.getApplicationLabel(it).toString().trim() }
                .getOrNull()
                ?.takeIf(String::isNotBlank)
            }
            ?: pkg
        val isSys =
          if (pkg == ownPackage) {
            false
          } else {
            appInfo != null &&
              ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)
          }
        return StatsFilterAppEntry(
          packageName = pkg,
          label = label,
          isSystemApp = isSys,
          usageMillis = resolvedUsage(pkg),
          isOwnApp = pkg == ownPackage,
        )
      }

      for (app in uiState.installedApps) {
        byPackage[app.packageName] =
          StatsFilterAppEntry(
            packageName = app.packageName,
            label = app.label,
            isSystemApp = app.isSystemApp && app.packageName != ownPackage,
            usageMillis = resolvedUsage(app.packageName),
            isOwnApp = app.packageName == ownPackage,
          )
      }

      if (ownPackage !in byPackage) {
        byPackage[ownPackage] = buildFallbackEntry(ownPackage)
      }

      for ((pkg, ms) in uiState.appUsageMillisByPackage) {
        if (ms >= 1000L && pkg !in byPackage) {
          byPackage[pkg] = buildFallbackEntry(pkg)
        }
      }
      for (share in reportShares) {
        if (share.packageName !in byPackage) {
          byPackage[share.packageName] = buildFallbackEntry(share.packageName)
        }
      }
      for (pkg in excludedPackages) {
        if (pkg !in byPackage) {
          byPackage[pkg] = buildFallbackEntry(pkg)
        }
      }

      byPackage.values.toList()
    }

  val normalizedQuery = searchQuery.trim().lowercase()
  val searchTokens = remember(searchQuery) { SearchMatchEngine.tokenize(searchQuery) }
  val visibleEntries =
    remember(
      allEntries,
      excludedPackages,
      searchTokens,
      sortByMostUsed,
      showExcludedOnly,
      showSystemApps,
    ) {
      val filtered =
        allEntries.filter { entry ->
          val isExcluded = entry.packageName in excludedPackages
          if (showExcludedOnly && !isExcluded) return@filter false
          val keepSystem =
            showSystemApps || !entry.isSystemApp || entry.usageMillis >= 1000L || isExcluded
          if (!keepSystem) return@filter false
          if (searchTokens.isNotEmpty()) {
            val haystack = "${entry.label} ${entry.packageName}".lowercase()
            searchTokens.all { haystack.contains(it) }
          } else {
            true
          }
        }
      if (sortByMostUsed) {
        filtered.sortedWith(
          compareByDescending<StatsFilterAppEntry> { it.usageMillis }
            .thenBy { it.label.lowercase() }
        )
      } else {
        filtered.sortedBy { it.label.lowercase() }
      }
    }

  val matches =
    remember(visibleEntries, searchQuery) {
      SearchMatchEngine.indexMatches(
        items = visibleEntries,
        query = searchQuery,
        itemKey = { it.packageName },
        itemFields = { entry -> listOf("label" to entry.label) },
        includeFallbackWhenNoFieldMatches = true,
      )
    }

  var activeMatchIndex by remember { mutableIntStateOf(-1) }
  var immediateScrollToken by remember { mutableIntStateOf(0) }
  var lastQueryForReset by remember { mutableStateOf("") }
  var lastScrolledQuery by remember { mutableStateOf("") }

  LaunchedEffect(searchQuery, matches.size) {
    activeMatchIndex =
      if (searchQuery != lastQueryForReset) {
        lastQueryForReset = searchQuery
        if (matches.isEmpty()) -1 else 0
      } else {
        SearchMatchEngine.clampIndex(activeMatchIndex, matches.size)
      }
  }

  // LazyColumn items before app rows: 0 = summary_bar, 1 = filter_chips
  val appRowBaseIndex = 2

  LaunchedEffect(searchQuery, matches) {
    if (searchQuery.isBlank() || matches.isEmpty()) {
      lastScrolledQuery = searchQuery
      return@LaunchedEffect
    }
    if (searchQuery != lastScrolledQuery) {
      delay(120L)
      lastScrolledQuery = searchQuery
      listState.animateScrollToItem(appRowBaseIndex + matches[0].itemListIndex)
    }
  }

  LaunchedEffect(immediateScrollToken) {
    if (immediateScrollToken == 0) return@LaunchedEffect
    val target = matches.getOrNull(activeMatchIndex) ?: return@LaunchedEffect
    listState.animateScrollToItem(appRowBaseIndex + target.itemListIndex)
  }

  val stepMatch: (Int) -> Unit = { delta ->
    if (matches.isNotEmpty()) {
      activeMatchIndex = SearchMatchEngine.stepIndex(activeMatchIndex, matches.size, delta)
      immediateScrollToken++
    }
  }

  val activeMatch = matches.getOrNull(activeMatchIndex)
  val highlightColors = rememberSearchHighlightColors()

  val excludedCount = excludedPackages.size
  val totalVisibleBaseCount = allEntries.size
  val includedCount = (totalVisibleBaseCount - excludedCount).coerceAtLeast(0)

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = handleBack,
            modifier = Modifier.testTag("stats_filter_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Stats",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Tracked Apps",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text =
                "All apps are on by default. Turn off apps to exclude them from screen time totals and charts.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        UnifiedSearchBar(
          query = searchQuery,
          onQueryChange = { searchQuery = it },
          placeholder = "Search apps",
          matchCount = matches.size,
          activeMatchIndex = activeMatchIndex,
          onPreviousMatch = { stepMatch(-1) },
          onNextMatch = { stepMatch(+1) },
          inputTestTag = "stats_filter_search_input",
          clearTestTag = "stats_filter_clear_search_button",
          prevTestTag = "stats_filter_search_prev_button",
          nextTestTag = "stats_filter_search_next_button",
          countTestTag = "stats_filter_search_match_count",
        )
      }

      if (searchQuery.isNotBlank() || listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
      }

      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {

      item(key = "summary_bar", contentType = "summary_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StatusPill(
            text =
              if (excludedCount == 0) "ALL $totalVisibleBaseCount INCLUDED"
              else "$includedCount OF $totalVisibleBaseCount INCLUDED",
            containerColor =
              if (excludedCount == 0) MaterialTheme.colorScheme.secondaryContainer
              else MaterialTheme.colorScheme.primaryContainer,
            contentColor =
              if (excludedCount == 0) MaterialTheme.colorScheme.onSecondaryContainer
              else MaterialTheme.colorScheme.onPrimaryContainer,
          )

          if (excludedCount > 0) {
            TextButton(
              onClick = {
                modified = true
                showExcludedOnly = false
                onResetAllIncluded()
              },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier.testTag("stats_filter_reset_all_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.size(4.dp))
              SingleLineFitText(
                text = "Turn All On",
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }

      item(key = "filter_chips", contentType = "filter_chips") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            FilterChip(
              selected = sortByMostUsed,
              onClick = { sortByMostUsed = true },
              label = { SingleLineFitText("Most used") },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
              modifier = Modifier.testTag("stats_filter_sort_most_used"),
            )
            FilterChip(
              selected = !sortByMostUsed,
              onClick = { sortByMostUsed = false },
              label = { SingleLineFitText("A–Z") },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
              modifier = Modifier.testTag("stats_filter_sort_az"),
            )
            if (excludedCount > 0 || showExcludedOnly) {
              FilterChip(
                selected = showExcludedOnly,
                onClick = { showExcludedOnly = !showExcludedOnly },
                label = { SingleLineFitText("Excluded ($excludedCount)") },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                  ),
                modifier = Modifier.testTag("stats_filter_excluded_only"),
              )
            }
            FilterChip(
              selected = showSystemApps,
              onClick = { showSystemApps = !showSystemApps },
              label = { SingleLineFitText("All system") },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
              modifier = Modifier.testTag("stats_filter_show_system"),
            )
          }
      }

      if (visibleEntries.isEmpty()) {
        item(key = "empty_state", contentType = "empty_state") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text =
                  when {
                    showExcludedOnly -> "No excluded apps"
                    normalizedQuery.isNotEmpty() -> "No apps match \"$searchQuery\""
                    else -> "No apps available"
                  },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  when {
                    showExcludedOnly -> "All apps are currently included in your screen time stats."
                    normalizedQuery.isNotEmpty() ->
                      "Try a different name or toggle All system to see hidden system apps."
                    else -> "Installed apps will appear here once loaded."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(
          items = visibleEntries,
          key = { it.packageName },
          contentType = { "stats_filter_app_row" },
        ) { entry ->
          val isIncluded = entry.packageName !in excludedPackages
          val isActiveMatch = activeMatch?.itemKey == entry.packageName
          val rowBorderColor by
            animateColorAsState(
              targetValue =
                when {
                  isActiveMatch -> MaterialTheme.colorScheme.primary
                  isIncluded -> MaterialTheme.colorScheme.outlineVariant
                  else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                },
              animationSpec = tween(180),
              label = "stats_filter_row_border",
            )
          Surface(
            shape = RoundedCornerShape(16.dp),
            color =
              if (isIncluded) MaterialTheme.colorScheme.surfaceContainer
              else MaterialTheme.colorScheme.surfaceContainerLow,
            border =
              BorderStroke(
                width = if (isActiveMatch) 1.5.dp else 1.dp,
                color = rowBorderColor,
              ),
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  modified = true
                  onSetAppIncluded(entry.packageName, !isIncluded)
                }
                .testTag("stats_filter_row_${entry.packageName}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              AppIconThumbnail(
                packageName = entry.packageName,
                contentDescription = entry.label,
                size = 38.dp,
                modifier = Modifier.alpha(if (isIncluded) 1f else 0.45f),
              )
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text =
                      buildHighlightedText(
                        text = entry.label,
                        tokens = searchTokens,
                        colors = highlightColors,
                        activeRange = activeRangeForField(activeMatch, entry.packageName, "label"),
                      ),
                    style = MaterialTheme.typography.titleSmall,
                    color =
                      if (isIncluded) MaterialTheme.colorScheme.onSurface
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  if (entry.isOwnApp) {
                    StatusPill(
                      text = "THIS APP",
                      containerColor = MaterialTheme.colorScheme.primaryContainer,
                      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
                Text(
                  text =
                    when {
                      !isIncluded && entry.usageMillis >= 1000L ->
                        "Excluded • ${formatStatsFilterDuration(entry.usageMillis)} in last 30d"
                      !isIncluded -> "Excluded from stats"
                      entry.usageMillis >= 1000L ->
                        "${formatStatsFilterDuration(entry.usageMillis)} in last 30d"
                      else -> "No usage in last 30d"
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Switch(
                checked = isIncluded,
                onCheckedChange = { checked ->
                  modified = true
                  onSetAppIncluded(entry.packageName, checked)
                },
                modifier = Modifier.testTag("stats_filter_switch_${entry.packageName}"),
              )
            }
          }
        }
      }

      item(key = "bottom_spacer", contentType = "bottom_spacer") {
        Spacer(Modifier.height(52.dp))
      }
      }
    }

    BackToTopButton(
      visible = showBackToTop,
      onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
    )
  }
}

private fun formatStatsFilterDuration(millis: Long): String {
  val totalMinutes = (millis / 60_000L).toInt()
  if (totalMinutes <= 0) {
    val secs = (millis / 1000L).toInt().coerceAtLeast(1)
    return "${secs}s"
  }
  return formatDurationCompact(totalMinutes)
}

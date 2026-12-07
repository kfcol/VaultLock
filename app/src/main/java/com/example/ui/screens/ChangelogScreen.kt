package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ChangelogCatalog
import com.example.domain.ChangelogEntry
import com.example.domain.SearchMatchEngine
import com.example.domain.SearchMatchOccurrence
import com.example.ui.components.BackToTopButton
import com.example.ui.components.SearchHighlightColors
import com.example.ui.components.StatusPill
import com.example.ui.components.UnifiedSearchBar
import com.example.ui.components.activeRangeForField
import com.example.ui.components.buildHighlightedText
import com.example.ui.components.rememberSearchHighlightColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val FIELD_VERSION = "version"
private const val FIELD_DATE = "date"
private const val FIELD_TITLE = "title"

private fun bulletFieldKey(index: Int): String = "bullet_$index"

@Composable
fun ChangelogScreen(
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val allEntries = ChangelogCatalog.entries
  val totalCount = allEntries.size
  var isSearchOpen by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  val searchFocusRequester = remember { FocusRequester() }
  val searchTokens = remember(searchQuery) { SearchMatchEngine.tokenize(searchQuery) }

  // Keep ALL entries visible in Change Log (in-place Ctrl+F) and index every individual hit.
  val matches =
    remember(searchQuery) {
      SearchMatchEngine.indexMatches(
        items = allEntries,
        query = searchQuery,
        itemKey = { it.versionLabel },
        itemFields = { entry ->
          buildList {
            add(FIELD_VERSION to entry.versionLabel)
            add(FIELD_DATE to entry.dateLabel)
            add(FIELD_TITLE to entry.title)
            entry.highlights.forEachIndexed { idx, bullet ->
              add(bulletFieldKey(idx) to bullet)
            }
          }
        },
        includeFallbackWhenNoFieldMatches = false,
      )
    }

  val matchedReleaseCount =
    remember(matches) { matches.asSequence().map { it.itemKey }.distinct().count() }

  var activeMatchIndex by remember { mutableIntStateOf(-1) }
  var immediateScrollToken by remember { mutableIntStateOf(0) }
  var lastScrolledQuery by remember { mutableStateOf("") }

  // Relative Y offsets (px from top of each card) for sub-card bullet scrolling
  val fieldOffsetsPx = remember { mutableStateMapOf<String, Int>() }
  val density = LocalDensity.current
  val topComfortBufferPx = with(density) { 48.dp.roundToPx() }

  // Reset active match to first result whenever the query changes
  LaunchedEffect(searchQuery, matches.size) {
    activeMatchIndex = if (matches.isEmpty()) -1 else 0
  }

  val activeMatch: SearchMatchOccurrence? =
    matches.getOrNull(activeMatchIndex)

  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val showBackToTop by remember {
    derivedStateOf {
      listState.firstVisibleItemIndex >= 2 ||
        (listState.firstVisibleItemIndex >= 1 && listState.firstVisibleItemScrollOffset > 180)
    }
  }

  LaunchedEffect(isSearchOpen) {
    if (isSearchOpen) {
      runCatching { searchFocusRequester.requestFocus() }
    }
  }

  suspend fun scrollToMatch(target: SearchMatchOccurrence) {
    val compositeKey = "${target.itemKey}::${target.fieldKey}"
    val knownOffset = fieldOffsetsPx[compositeKey]
    if (knownOffset != null) {
      listState.animateScrollToItem(
        index = target.itemListIndex,
        scrollOffset = (knownOffset - topComfortBufferPx).coerceAtLeast(0),
      )
    } else {
      listState.animateScrollToItem(index = target.itemListIndex)
      withFrameNanos { }
      val measuredOffset = fieldOffsetsPx[compositeKey]
      if (measuredOffset != null && measuredOffset > topComfortBufferPx) {
        listState.animateScrollToItem(
          index = target.itemListIndex,
          scrollOffset = (measuredOffset - topComfortBufferPx).coerceAtLeast(0),
        )
      }
    }
  }

  // Debounced auto-scroll while typing
  LaunchedEffect(searchQuery, matches) {
    if (searchQuery.isBlank() || matches.isEmpty()) {
      lastScrolledQuery = searchQuery
      return@LaunchedEffect
    }
    if (searchQuery != lastScrolledQuery) {
      delay(120L)
      lastScrolledQuery = searchQuery
      scrollToMatch(matches[0])
    }
  }

  // Immediate smooth scroll when pressing ▲ / ▼ or IME Search
  LaunchedEffect(immediateScrollToken) {
    if (immediateScrollToken == 0) return@LaunchedEffect
    val target = matches.getOrNull(activeMatchIndex) ?: return@LaunchedEffect
    scrollToMatch(target)
  }

  val stepMatch: (Int) -> Unit = { delta ->
    if (matches.isNotEmpty()) {
      activeMatchIndex = SearchMatchEngine.stepIndex(activeMatchIndex, matches.size, delta)
      immediateScrollToken++
    }
  }

  val closeSearch = {
    searchQuery = ""
    activeMatchIndex = -1
    isSearchOpen = false
  }

  BackHandler(enabled = isSearchOpen) { closeSearch() }

  val highlightColors = rememberSearchHighlightColors()

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      // Pinned top header & expandable search bar so ▲/▼ arrows stay reachable while scrolling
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
            onClick = { if (isSearchOpen) closeSearch() else onBack() },
            modifier = Modifier.testTag("changelog_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = if (isSearchOpen) "Close search" else "Back to Settings",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Change Log",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Icon(
                imageVector = Icons.Filled.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
            }
            Text(
              text =
                if (searchQuery.isNotBlank()) {
                  if (matches.isEmpty()) {
                    "No matches across $totalCount releases"
                  } else {
                    val releaseWord = if (matchedReleaseCount == 1) "release" else "releases"
                    "${matches.size} ${if (matches.size == 1) "match" else "matches"} in $matchedReleaseCount $releaseWord"
                  }
                } else {
                  "$totalCount releases • Full history from v0.1.0 to ${allEntries.first().versionLabel}"
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = { if (isSearchOpen) closeSearch() else isSearchOpen = true },
            modifier = Modifier.testTag("changelog_search_toggle_button"),
          ) {
            Icon(
              imageVector = if (isSearchOpen) Icons.Filled.Close else Icons.Filled.Search,
              contentDescription =
                if (isSearchOpen) "Close change log search" else "Search change log",
              tint =
                if (isSearchOpen) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        AnimatedVisibility(
          visible = isSearchOpen,
          enter =
            expandVertically(
              animationSpec = tween(220, easing = FastOutSlowInEasing),
              expandFrom = Alignment.Top,
              clip = true,
            ) + fadeIn(tween(170)),
          exit =
            shrinkVertically(
              animationSpec = tween(190, easing = FastOutSlowInEasing),
              shrinkTowards = Alignment.Top,
              clip = true,
            ) + fadeOut(tween(130)),
        ) {
          UnifiedSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search log",
            matchCount = matches.size,
            activeMatchIndex = activeMatchIndex,
            secondaryStatusLabel =
              if (matchedReleaseCount > 0) {
                "in $matchedReleaseCount ${if (matchedReleaseCount == 1) "release" else "releases"}"
              } else {
                null
              },
            onPreviousMatch = { stepMatch(-1) },
            onNextMatch = { stepMatch(+1) },
            focusRequester = searchFocusRequester,
            inputTestTag = "changelog_search_input",
            clearTestTag = "changelog_search_clear_button",
            prevTestTag = "changelog_search_prev_button",
            nextTestTag = "changelog_search_next_button",
            countTestTag = "changelog_search_match_count",
          )
        }
      }

      if (isSearchOpen || listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
      }

      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(
          items = allEntries,
          key = { it.versionLabel },
          contentType = { "changelog_entry_card" },
        ) { entry ->
          ChangelogCard(
            entry = entry,
            searchTokens = searchTokens,
            activeMatch = activeMatch,
            highlightColors = highlightColors,
            onRecordFieldOffset = { fieldKey, offsetPx ->
              val key = "${entry.versionLabel}::$fieldKey"
              if (fieldOffsetsPx[key] != offsetPx) {
                fieldOffsetsPx[key] = offsetPx
              }
            },
          )
        }

        item(key = "bottom_spacer", contentType = "bottom_spacer") {
          Spacer(Modifier.height(64.dp))
        }
      }
    }

    BackToTopButton(
      visible = showBackToTop,
      onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(end = 16.dp, bottom = 16.dp)
          .testTag("changelog_back_to_top_button"),
    )
  }
}

@Composable
private fun ChangelogCard(
  entry: ChangelogEntry,
  searchTokens: List<String>,
  activeMatch: SearchMatchOccurrence?,
  highlightColors: SearchHighlightColors,
  onRecordFieldOffset: (fieldKey: String, relativeTopPx: Int) -> Unit,
) {
  val isCardActive = activeMatch?.itemKey == entry.versionLabel
  var cardTopInRoot by remember { mutableFloatStateOf(0f) }

  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          isCardActive -> MaterialTheme.colorScheme.primary
          entry.isLatest -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
          else -> MaterialTheme.colorScheme.outlineVariant
        },
      animationSpec = tween(180),
      label = "changelog_card_border",
    )

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(if (isCardActive) 1.5.dp else 1.dp, borderColor),
    modifier =
      Modifier.fillMaxWidth()
        .onGloballyPositioned { coords -> cardTopInRoot = coords.positionInRoot().y }
        .testTag("changelog_card_${entry.versionLabel}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth().onGloballyPositioned { coords ->
            val rel = (coords.positionInRoot().y - cardTopInRoot).roundToInt().coerceAtLeast(0)
            onRecordFieldOffset(FIELD_VERSION, rel)
            onRecordFieldOffset(FIELD_DATE, rel)
          },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val versionHighlighted =
            buildHighlightedText(
              text = entry.versionLabel,
              tokens = searchTokens,
              colors = highlightColors,
              activeRange = activeRangeForField(activeMatch, entry.versionLabel, FIELD_VERSION),
            )
          Surface(
            shape = RoundedCornerShape(999.dp),
            color =
              if (entry.isLatest) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh,
          ) {
            Text(
              text = versionHighlighted,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color =
                if (entry.isLatest) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
          Text(
            text =
              buildHighlightedText(
                text = entry.dateLabel,
                tokens = searchTokens,
                colors = highlightColors,
                activeRange = activeRangeForField(activeMatch, entry.versionLabel, FIELD_DATE),
              ),
            style = MaterialTheme.typography.labelLarge,
            color =
              if (entry.isLatest) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (entry.isLatest) {
          StatusPill(
            text = "LATEST",
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            dotColor = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Text(
        text =
          buildHighlightedText(
            text = entry.title,
            tokens = searchTokens,
            colors = highlightColors,
            activeRange = activeRangeForField(activeMatch, entry.versionLabel, FIELD_TITLE),
          ),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        modifier =
          Modifier.onGloballyPositioned { coords ->
            val rel = (coords.positionInRoot().y - cardTopInRoot).roundToInt().coerceAtLeast(0)
            onRecordFieldOffset(FIELD_TITLE, rel)
          },
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entry.highlights.forEachIndexed { idx, bullet ->
          val fieldKey = bulletFieldKey(idx)
          Row(
            modifier =
              Modifier.fillMaxWidth().onGloballyPositioned { coords ->
                val rel = (coords.positionInRoot().y - cardTopInRoot).roundToInt().coerceAtLeast(0)
                onRecordFieldOffset(fieldKey, rel)
              },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Box(
              modifier =
                Modifier.padding(top = 7.dp)
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(
                    if (activeMatch?.itemKey == entry.versionLabel && activeMatch.fieldKey == fieldKey) {
                      MaterialTheme.colorScheme.primary
                    } else if (entry.isLatest) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    }
                  )
            )
            Text(
              text =
                buildHighlightedText(
                  text = bullet,
                  tokens = searchTokens,
                  colors = highlightColors,
                  activeRange = activeRangeForField(activeMatch, entry.versionLabel, fieldKey),
                ),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
  }
}

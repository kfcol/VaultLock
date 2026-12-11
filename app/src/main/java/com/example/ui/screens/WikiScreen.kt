package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.SearchMatchEngine
import com.example.domain.SearchMatchOccurrence
import com.example.domain.WikiActionLink
import com.example.domain.WikiCatalog
import com.example.domain.WikiChapter
import com.example.domain.WikiDestination
import com.example.domain.WikiIconKey
import com.example.domain.WikiSection
import com.example.ui.components.BackToTopButton
import com.example.ui.components.SearchHighlightColors
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.UnifiedSearchBar
import com.example.ui.components.activeRangeForField
import com.example.ui.components.buildHighlightedText
import com.example.ui.components.rememberSearchHighlightColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Full 100% offline, searchable in-app Wiki with 13 collapsible chapters, quick-jump chips,
 * pinned Ctrl+F match highlighting + auto-expand + prev/next arrows, and clickable setting/tab
 * deep-links whose round-trip back navigation restores your exact scroll & search spot.
 */
@Composable
fun WikiScreen(
  onBack: () -> Unit,
  onNavigateDestination: (WikiDestination) -> Unit,
  modifier: Modifier = Modifier,
) {
  val chapters = WikiCatalog.chapters
  val totalChapters = chapters.size
  val totalSections = WikiCatalog.totalSectionCount

  // Saveable state so jumping to a deep-linked setting and pressing Back restores exact spot
  var expandedSerialized by rememberSaveable { mutableStateOf(chapters.first().id) }
  val expandedIds =
    remember(expandedSerialized) {
      if (expandedSerialized.isBlank()) emptySet()
      else expandedSerialized.split(',').filter { it.isNotBlank() }.toSet()
    }
  val setExpandedIds: (Set<String>) -> Unit = { updated ->
    expandedSerialized = updated.joinToString(",")
  }
  val allExpanded = expandedIds.size >= totalChapters

  var isSearchOpen by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var activeMatchIndex by rememberSaveable { mutableIntStateOf(-1) }
  var lastQueryForReset by rememberSaveable { mutableStateOf("") }
  var lastScrolledQuery by rememberSaveable { mutableStateOf("") }
  var immediateScrollToken by remember { mutableIntStateOf(0) }
  val searchFocusRequester = remember { FocusRequester() }

  val searchTokens = remember(searchQuery) { SearchMatchEngine.tokenize(searchQuery) }
  val matches =
    remember(searchQuery) {
      SearchMatchEngine.indexMatches(
        items = chapters,
        query = searchQuery,
        itemKey = { it.id },
        itemFields = { WikiCatalog.chapterSearchFields(it) },
        includeFallbackWhenNoFieldMatches = false,
      )
    }

  val matchCountByChapter =
    remember(matches) { matches.groupingBy { it.itemKey }.eachCount() }
  val matchedChapterCount = matchCountByChapter.size

  LaunchedEffect(searchQuery, matches.size) {
    if (searchQuery != lastQueryForReset) {
      lastQueryForReset = searchQuery
      activeMatchIndex = if (matches.isEmpty()) -1 else 0
    } else {
      activeMatchIndex = SearchMatchEngine.clampIndex(activeMatchIndex, matches.size)
    }
  }

  val activeMatch = matches.getOrNull(activeMatchIndex)
  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val fieldOffsetsPx = remember { mutableStateMapOf<String, Int>() }
  val density = LocalDensity.current
  val topComfortBufferPx = with(density) { 48.dp.roundToPx() }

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

  suspend fun revealAndScrollToMatch(target: SearchMatchOccurrence) {
    val wasCollapsed = target.itemKey !in expandedIds
    if (wasCollapsed) {
      setExpandedIds(expandedIds + target.itemKey)
    }
    val compositeKey = "${target.itemKey}::${target.fieldKey}"
    if (wasCollapsed) {
      listState.animateScrollToItem(target.itemListIndex)
      delay(240L)
      withFrameNanos { }
    }
    val knownOffset = fieldOffsetsPx[compositeKey]
    if (knownOffset != null) {
      listState.animateScrollToItem(
        index = target.itemListIndex,
        scrollOffset = (knownOffset - topComfortBufferPx).coerceAtLeast(0),
      )
    } else {
      listState.animateScrollToItem(target.itemListIndex)
      withFrameNanos { }
      val measured = fieldOffsetsPx[compositeKey]
      if (measured != null && measured > topComfortBufferPx) {
        listState.animateScrollToItem(
          index = target.itemListIndex,
          scrollOffset = (measured - topComfortBufferPx).coerceAtLeast(0),
        )
      }
    }
  }

  LaunchedEffect(searchQuery, matches) {
    if (searchQuery.isBlank() || matches.isEmpty()) {
      lastScrolledQuery = searchQuery
      return@LaunchedEffect
    }
    if (searchQuery != lastScrolledQuery) {
      delay(120L)
      lastScrolledQuery = searchQuery
      revealAndScrollToMatch(matches[0])
    }
  }

  LaunchedEffect(immediateScrollToken) {
    if (immediateScrollToken == 0) return@LaunchedEffect
    val target = matches.getOrNull(activeMatchIndex) ?: return@LaunchedEffect
    revealAndScrollToMatch(target)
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
      // Pinned top header, expandable Ctrl+F search bar & quick-jump chips
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(
            onClick = { if (isSearchOpen) closeSearch() else onBack() },
            modifier = Modifier.testTag("wiki_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = if (isSearchOpen) "Close wiki search" else "Back",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "App Wiki",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Icon(
                imageVector = Icons.Filled.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
            }
            Text(
              text =
                if (searchQuery.isNotBlank()) {
                  if (matches.isEmpty()) {
                    "No matches across $totalChapters chapters"
                  } else {
                    val chWord = if (matchedChapterCount == 1) "chapter" else "chapters"
                    "${matches.size} ${if (matches.size == 1) "match" else "matches"} in $matchedChapterCount $chWord"
                  }
                } else {
                  "$totalChapters chapters • $totalSections guides • Tap any pill to open setting"
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = {
              if (allExpanded) {
                setExpandedIds(emptySet())
              } else {
                setExpandedIds(chapters.map { it.id }.toSet())
              }
            },
            modifier = Modifier.testTag("wiki_expand_collapse_all_button"),
          ) {
            Icon(
              imageVector = if (allExpanded) Icons.Filled.UnfoldLess else Icons.Filled.UnfoldMore,
              contentDescription = if (allExpanded) "Collapse all chapters" else "Expand all chapters",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = { if (isSearchOpen) closeSearch() else isSearchOpen = true },
            modifier = Modifier.testTag("wiki_search_toggle_button"),
          ) {
            Icon(
              imageVector = if (isSearchOpen) Icons.Filled.Close else Icons.Filled.Search,
              contentDescription = if (isSearchOpen) "Close wiki search" else "Search wiki",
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
            placeholder = "Search wiki",
            matchCount = matches.size,
            activeMatchIndex = activeMatchIndex,
            secondaryStatusLabel =
              if (matchedChapterCount > 0) {
                "in $matchedChapterCount ${if (matchedChapterCount == 1) "chapter" else "chapters"}"
              } else {
                null
              },
            onPreviousMatch = { stepMatch(-1) },
            onNextMatch = { stepMatch(+1) },
            focusRequester = searchFocusRequester,
            inputTestTag = "wiki_search_input",
            clearTestTag = "wiki_search_clear_button",
            prevTestTag = "wiki_search_prev_button",
            nextTestTag = "wiki_search_next_button",
            countTestTag = "wiki_search_match_count",
          )
        }
      }

      // Quick-jump chapter chip bar
      LazyRow(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(items = chapters, key = { "chip_${it.id}" }) { chapter ->
          val chapterIdx = chapter.number - 1
          val isExpanded = chapter.id in expandedIds
          val chapterHits = matchCountByChapter[chapter.id] ?: 0
          val isActiveChip = activeMatch?.itemKey == chapter.id
          FilterChip(
            selected = isActiveChip || (activeMatch == null && isExpanded),
            onClick = {
              if (!isExpanded) {
                setExpandedIds(expandedIds + chapter.id)
              }
              coroutineScope.launch {
                listState.animateScrollToItem(chapterIdx)
              }
            },
            label = {
              SingleLineFitText(
                text =
                  if (searchQuery.isNotBlank() && chapterHits > 0) {
                    "${chapter.shortChipLabel} ($chapterHits)"
                  } else {
                    chapter.shortChipLabel
                  },
                style = MaterialTheme.typography.labelMedium,
              )
            },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            modifier = Modifier.testTag("wiki_chip_${chapter.id}"),
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(
          items = chapters,
          key = { it.id },
          contentType = { "wiki_chapter_card" },
        ) { chapter ->
          val isExpanded = chapter.id in expandedIds
          WikiChapterCard(
            chapter = chapter,
            expanded = isExpanded,
            onToggleExpanded = {
              if (isExpanded) {
                setExpandedIds(expandedIds - chapter.id)
              } else {
                setExpandedIds(expandedIds + chapter.id)
              }
            },
            chapterMatchCount = matchCountByChapter[chapter.id] ?: 0,
            hasActiveSearch = searchQuery.isNotBlank(),
            searchTokens = searchTokens,
            activeMatch = activeMatch,
            highlightColors = highlightColors,
            onRecordFieldOffset = { fieldKey, relTopPx ->
              val key = "${chapter.id}::$fieldKey"
              if (fieldOffsetsPx[key] != relTopPx) {
                fieldOffsetsPx[key] = relTopPx
              }
            },
            onNavigateDestination = onNavigateDestination,
          )
        }

        item(key = "wiki_bottom_spacer", contentType = "bottom_spacer") {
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
          .testTag("wiki_back_to_top_button"),
    )
  }
}

@Composable
private fun WikiChapterCard(
  chapter: WikiChapter,
  expanded: Boolean,
  onToggleExpanded: () -> Unit,
  chapterMatchCount: Int,
  hasActiveSearch: Boolean,
  searchTokens: List<String>,
  activeMatch: SearchMatchOccurrence?,
  highlightColors: SearchHighlightColors,
  onRecordFieldOffset: (fieldKey: String, relativeTopPx: Int) -> Unit,
  onNavigateDestination: (WikiDestination) -> Unit,
) {
  val isCardActive = activeMatch?.itemKey == chapter.id
  var cardTopInRoot by remember { mutableFloatStateOf(0f) }

  val chevronRotation by
    animateFloatAsState(
      targetValue = if (expanded) 180f else 0f,
      animationSpec = tween(220, easing = FastOutSlowInEasing),
      label = "wiki_chevron_${chapter.id}",
    )

  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          isCardActive -> MaterialTheme.colorScheme.primary
          hasActiveSearch && chapterMatchCount > 0 ->
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
          else -> MaterialTheme.colorScheme.outlineVariant
        },
      animationSpec = tween(180),
      label = "wiki_card_border_${chapter.id}",
    )

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(if (isCardActive) 1.5.dp else 1.dp, borderColor),
    modifier =
      Modifier.fillMaxWidth()
        .onGloballyPositioned { coords -> cardTopInRoot = coords.positionInRoot().y }
        .testTag("wiki_chapter_${chapter.id}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Stable clickable header row (min 48dp touch height, 1-line summary for zero jitter)
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onToggleExpanded)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .onGloballyPositioned { coords ->
              val rel = (coords.positionInRoot().y - cardTopInRoot).roundToInt().coerceAtLeast(0)
              onRecordFieldOffset("ch_title", rel)
              onRecordFieldOffset("ch_tag", rel)
              onRecordFieldOffset("ch_summary", rel)
            }
            .testTag("wiki_chapter_header_${chapter.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(40.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(
                if (isCardActive || expanded) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
              ),
        ) {
          Icon(
            imageVector = wikiIconFor(chapter.iconKey),
            contentDescription = null,
            tint =
              if (isCardActive || expanded) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
          )
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "${chapter.number}.",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
              Text(
                text =
                  buildHighlightedText(
                    text = chapter.categoryTag,
                    tokens = searchTokens,
                    colors = highlightColors,
                    activeRange = activeRangeForField(activeMatch, chapter.id, "ch_tag"),
                  ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
              )
            }
            if (hasActiveSearch && chapterMatchCount > 0) {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Text(
                  text = "$chapterMatchCount ${if (chapterMatchCount == 1) "hit" else "hits"}",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                )
              }
            }
          }
          Text(
            text =
              buildHighlightedText(
                text = chapter.title,
                tokens = searchTokens,
                colors = highlightColors,
                activeRange = activeRangeForField(activeMatch, chapter.id, "ch_title"),
              ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              buildHighlightedText(
                text = chapter.summary,
                tokens = searchTokens,
                colors = highlightColors,
                activeRange = activeRangeForField(activeMatch, chapter.id, "ch_summary"),
              ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Icon(
          imageVector = Icons.Filled.ExpandMore,
          contentDescription = if (expanded) "Collapse ${chapter.title}" else "Expand ${chapter.title}",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.rotate(chevronRotation),
        )
      }

      AnimatedVisibility(
        visible = expanded,
        enter =
          expandVertically(
            animationSpec = tween(240, easing = FastOutSlowInEasing),
            expandFrom = Alignment.Top,
            clip = true,
          ) + fadeIn(tween(180)),
        exit =
          shrinkVertically(
            animationSpec = tween(200, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.Top,
            clip = true,
          ) + fadeOut(tween(140)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

          chapter.sections.forEachIndexed { sIdx, section ->
            if (sIdx > 0) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            }
            WikiSectionBlock(
              chapterId = chapter.id,
              sectionIndex = sIdx,
              section = section,
              cardTopInRoot = cardTopInRoot,
              searchTokens = searchTokens,
              activeMatch = activeMatch,
              highlightColors = highlightColors,
              onRecordFieldOffset = onRecordFieldOffset,
              onNavigateDestination = onNavigateDestination,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WikiSectionBlock(
  chapterId: String,
  sectionIndex: Int,
  section: WikiSection,
  cardTopInRoot: Float,
  searchTokens: List<String>,
  activeMatch: SearchMatchOccurrence?,
  highlightColors: SearchHighlightColors,
  onRecordFieldOffset: (fieldKey: String, relativeTopPx: Int) -> Unit,
  onNavigateDestination: (WikiDestination) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    val headingKey = "sec_${sectionIndex}_heading"
    Text(
      text =
        buildHighlightedText(
          text = section.heading,
          tokens = searchTokens,
          colors = highlightColors,
          activeRange = activeRangeForField(activeMatch, chapterId, headingKey),
        ),
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
      modifier =
        Modifier.onGloballyPositioned { coords ->
          val rel = (coords.positionInRoot().y - cardTopInRoot).roundToInt().coerceAtLeast(0)
          onRecordFieldOffset(headingKey, rel)
        },
    )

    val bodyKey = "sec_${sectionIndex}_body"
    Text(
      text =
        buildHighlightedText(
          text = section.body,
          tokens = searchTokens,
          colors = highlightColors,
          activeRange = activeRangeForField(activeMatch, chapterId, bodyKey),
        ),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier =
        Modifier.onGloballyPositioned { coords ->
          val rel = (coords.positionInRoot().y - cardTopInRoot).roundToInt().coerceAtLeast(0)
          onRecordFieldOffset(bodyKey, rel)
        },
    )

    if (section.steps.isNotEmpty()) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          section.steps.forEachIndexed { stIdx, step ->
            val stepKey = "sec_${sectionIndex}_step_${stIdx}"
            val isStepActive = activeMatch?.itemKey == chapterId && activeMatch.fieldKey == stepKey
            Row(
              modifier =
                Modifier.fillMaxWidth().onGloballyPositioned { coords ->
                  val rel = (coords.positionInRoot().y - cardTopInRoot).roundToInt().coerceAtLeast(0)
                  onRecordFieldOffset(stepKey, rel)
                },
              horizontalArrangement = Arrangement.spacedBy(9.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.padding(top = 1.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                      if (isStepActive) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.primaryContainer
                    ),
              ) {
                Text(
                  text = "${stIdx + 1}",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color =
                    if (isStepActive) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
              Text(
                text =
                  buildHighlightedText(
                    text = step,
                    tokens = searchTokens,
                    colors = highlightColors,
                    activeRange = activeRangeForField(activeMatch, chapterId, stepKey),
                  ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }

    section.tip?.let { tipText ->
      val tipKey = "sec_${sectionIndex}_tip"
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
        modifier =
          Modifier.fillMaxWidth().onGloballyPositioned { coords ->
            val rel = (coords.positionInRoot().y - cardTopInRoot).roundToInt().coerceAtLeast(0)
            onRecordFieldOffset(tipKey, rel)
          },
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Filled.Lightbulb,
            contentDescription = "Tip",
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(top = 1.dp).size(16.dp),
          )
          Text(
            text =
              buildHighlightedText(
                text = tipText,
                tokens = searchTokens,
                colors = highlightColors,
                activeRange = activeRangeForField(activeMatch, chapterId, tipKey),
              ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    section.warning?.let { warningText ->
      val warningKey = "sec_${sectionIndex}_warning"
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        modifier =
          Modifier.fillMaxWidth().onGloballyPositioned { coords ->
            val rel = (coords.positionInRoot().y - cardTopInRoot).roundToInt().coerceAtLeast(0)
            onRecordFieldOffset(warningKey, rel)
          },
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = "Warning",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 1.dp).size(16.dp),
          )
          Text(
            text =
              buildHighlightedText(
                text = warningText,
                tokens = searchTokens,
                colors = highlightColors,
                activeRange = activeRangeForField(activeMatch, chapterId, warningKey),
              ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    if (section.links.isNotEmpty()) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        section.links.forEachIndexed { lIdx, link ->
          val linkKey = "sec_${sectionIndex}_link_${lIdx}"
          WikiDeepLinkPill(
            link = link,
            chapterId = chapterId,
            linkFieldKey = linkKey,
            cardTopInRoot = cardTopInRoot,
            searchTokens = searchTokens,
            activeMatch = activeMatch,
            highlightColors = highlightColors,
            onRecordFieldOffset = onRecordFieldOffset,
            onClick = { onNavigateDestination(link.destination) },
          )
        }
      }
    }
  }
}

@Composable
private fun WikiDeepLinkPill(
  link: WikiActionLink,
  chapterId: String,
  linkFieldKey: String,
  cardTopInRoot: Float,
  searchTokens: List<String>,
  activeMatch: SearchMatchOccurrence?,
  highlightColors: SearchHighlightColors,
  onRecordFieldOffset: (fieldKey: String, relativeTopPx: Int) -> Unit,
  onClick: () -> Unit,
) {
  val isActive = activeMatch?.itemKey == chapterId && activeMatch.fieldKey == linkFieldKey
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(999.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
    border =
      BorderStroke(
        width = if (isActive) 1.5.dp else 1.dp,
        color =
          if (isActive) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
      ),
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .onGloballyPositioned { coords ->
          val rel = (coords.positionInRoot().y - cardTopInRoot).roundToInt().coerceAtLeast(0)
          onRecordFieldOffset(linkFieldKey, rel)
        }
        .testTag("wiki_link_${chapterId}_${linkFieldKey}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text =
          buildHighlightedText(
            text = link.label,
            tokens = searchTokens,
            colors = highlightColors,
            activeRange = activeRangeForField(activeMatch, chapterId, linkFieldKey),
          ),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
        contentDescription = "Open ${link.label}",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(14.dp),
      )
    }
  }
}

private fun wikiIconFor(key: WikiIconKey): ImageVector =
  when (key) {
    WikiIconKey.SETUP -> Icons.Filled.Build
    WikiIconKey.LOCK_NOW -> Icons.Filled.Lock
    WikiIconKey.APP_LISTS -> Icons.AutoMirrored.Filled.FormatListBulleted
    WikiIconKey.SCHEDULES -> Icons.Filled.Schedule
    WikiIconKey.DRAWER -> Icons.Filled.ViewList
    WikiIconKey.WIDGETS -> Icons.Filled.Widgets
    WikiIconKey.STATS -> Icons.Filled.QueryStats
    WikiIconKey.PASSWORD -> Icons.Filled.Key
    WikiIconKey.ACCOUNTABILITY -> Icons.Filled.AdminPanelSettings
    WikiIconKey.PREFERENCES -> Icons.Filled.Tune
    WikiIconKey.COSMETICS -> Icons.Filled.Palette
    WikiIconKey.ADVANCED_RULES -> Icons.Filled.SettingsSuggest
    WikiIconKey.BACKUP_PRIVACY -> Icons.Filled.Backup
    WikiIconKey.TROUBLESHOOTING -> Icons.AutoMirrored.Filled.HelpOutline
  }

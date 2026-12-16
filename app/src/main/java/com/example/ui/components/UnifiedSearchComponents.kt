package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.SearchMatchEngine
import com.example.domain.SearchMatchOccurrence

/**
 * Semantic two-tier highlight color palette derived strictly from [MaterialTheme.colorScheme]
 * so highlights stay crisp across Default, Light, Dark, Warm, Sith, and Custom themes.
 */
@Immutable
data class SearchHighlightColors(
  val activeBackground: Color,
  val activeContent: Color,
  val passiveBackground: Color,
  val passiveContent: Color,
)

@Composable
fun rememberSearchHighlightColors(): SearchHighlightColors {
  val scheme = MaterialTheme.colorScheme
  return remember(scheme) {
    SearchHighlightColors(
      activeBackground = scheme.primary,
      activeContent = scheme.onPrimary,
      passiveBackground = scheme.tertiaryContainer.copy(alpha = 0.82f),
      passiveContent = scheme.onTertiaryContainer,
    )
  }
}

/**
 * Builds an [AnnotatedString] for [text] highlighting all ranges matching [tokens], with the
 * optional [activeRange] styled in bold high-contrast [SearchHighlightColors.activeBackground].
 */
fun buildHighlightedText(
  text: String,
  tokens: List<String>,
  colors: SearchHighlightColors,
  activeRange: IntRange? = null,
): AnnotatedString {
  if (text.isEmpty() || tokens.isEmpty()) return AnnotatedString(text)
  val ranges = SearchMatchEngine.findRanges(text, tokens)
  if (ranges.isEmpty()) return AnnotatedString(text)
  return buildAnnotatedString {
    append(text)
    for (range in ranges) {
      val safeStart = range.first.coerceIn(0, text.length)
      val safeEnd = (range.last + 1).coerceIn(safeStart, text.length)
      if (safeStart >= safeEnd) continue
      val isActive = activeRange != null && activeRange == range
      addStyle(
        style =
          if (isActive) {
            SpanStyle(
              background = colors.activeBackground,
              color = colors.activeContent,
              fontWeight = FontWeight.Bold,
            )
          } else {
            SpanStyle(
              background = colors.passiveBackground,
              color = colors.passiveContent,
              fontWeight = FontWeight.Medium,
            )
          },
        start = safeStart,
        end = safeEnd,
      )
    }
  }
}

/**
 * Helper to return the active [IntRange] only when [activeMatch] targets ([itemKey], [fieldKey]).
 */
fun activeRangeForField(
  activeMatch: SearchMatchOccurrence?,
  itemKey: String,
  fieldKey: String,
): IntRange? {
  if (activeMatch == null) return null
  return if (activeMatch.itemKey == itemKey && activeMatch.fieldKey == fieldKey) {
    activeMatch.range
  } else {
    null
  }
}

/**
 * Reusable single-line search text field paired with an expandable compact match navigator strip
 * (`X of Y` counter + Previous `▲` / Next `▼` 48dp touch-target arrows).
 *
 * The placeholder strictly uses `maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis`
 * so search bars never wrap awkwardly or grow vertically even on narrow screens or large fonts.
 */
@Composable
fun UnifiedSearchBar(
  query: String,
  onQueryChange: (String) -> Unit,
  placeholder: String,
  matchCount: Int,
  activeMatchIndex: Int,
  onPreviousMatch: () -> Unit,
  onNextMatch: () -> Unit,
  modifier: Modifier = Modifier,
  secondaryStatusLabel: String? = null,
  focusRequester: FocusRequester? = null,
  showNavigatorStrip: Boolean = true,
  inputTestTag: String = "search_input",
  clearTestTag: String = "search_clear_button",
  prevTestTag: String = "search_prev_match_button",
  nextTestTag: String = "search_next_match_button",
  countTestTag: String = "search_match_count",
  trailingSlot: (@Composable () -> Unit)? = null,
) {
  val hasActiveQuery = query.isNotBlank()
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val fieldModifier =
        Modifier.weight(1f)
          .let { base -> if (focusRequester != null) base.focusRequester(focusRequester) else base }
          .testTag(inputTestTag)

      OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
          Text(
            text = placeholder,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(
              onClick = { onQueryChange("") },
              modifier = Modifier.minimumInteractiveComponentSize().testTag(clearTestTag),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Clear search",
              )
            }
          }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions =
          KeyboardActions(
            onSearch = {
              if (matchCount > 0) onNextMatch()
            }
          ),
        shape = RoundedCornerShape(14.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
          ),
        modifier = fieldModifier,
      )

      if (trailingSlot != null) {
        trailingSlot()
      }
    }

    if (showNavigatorStrip) {
      SearchMatchNavigatorStrip(
        visible = hasActiveQuery,
        matchCount = matchCount,
        activeMatchIndex = activeMatchIndex,
        secondaryStatusLabel = secondaryStatusLabel,
        onPreviousMatch = onPreviousMatch,
        onNextMatch = onNextMatch,
        prevTestTag = prevTestTag,
        nextTestTag = nextTestTag,
        countTestTag = countTestTag,
      )
    }
  }
}

/**
 * Compact match counter & wrap-around previous/next arrow strip displayed beneath an active search
 * bar. Enforces full 48dp accessible touch targets on both navigation arrows without crowding typed
 * query text.
 */
@Composable
fun SearchMatchNavigatorStrip(
  visible: Boolean,
  matchCount: Int,
  activeMatchIndex: Int,
  onPreviousMatch: () -> Unit,
  onNextMatch: () -> Unit,
  modifier: Modifier = Modifier,
  secondaryStatusLabel: String? = null,
  prevTestTag: String = "search_prev_match_button",
  nextTestTag: String = "search_next_match_button",
  countTestTag: String = "search_match_count",
) {
  AnimatedVisibility(
    visible = visible,
    enter =
      expandVertically(
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        expandFrom = Alignment.Top,
        clip = true,
      ) + fadeIn(tween(150)),
    exit =
      shrinkVertically(
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        shrinkTowards = Alignment.Top,
        clip = true,
      ) + fadeOut(tween(120)),
    modifier = modifier.fillMaxWidth(),
  ) {
    val hasMatches = matchCount > 0
    val displayIndex =
      if (hasMatches) (activeMatchIndex.coerceIn(0, matchCount - 1) + 1) else 0

    Surface(
      shape = RoundedCornerShape(12.dp),
      color =
        if (hasMatches) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
      border =
        BorderStroke(
          1.dp,
          if (hasMatches) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
          else MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
        ),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text =
              if (hasMatches) {
                "$displayIndex of $matchCount"
              } else {
                "No matches"
              },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color =
              if (hasMatches) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.error,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(countTestTag),
          )
          if (hasMatches && !secondaryStatusLabel.isNullOrBlank()) {
            Text(
              text = "• $secondaryStatusLabel",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onPreviousMatch,
            enabled = hasMatches,
            modifier = Modifier.minimumInteractiveComponentSize().testTag(prevTestTag),
          ) {
            Icon(
              imageVector = Icons.Filled.KeyboardArrowUp,
              contentDescription = "Previous match",
              modifier = Modifier.size(22.dp),
              tint =
                if (hasMatches) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
            )
          }
          IconButton(
            onClick = onNextMatch,
            enabled = hasMatches,
            modifier = Modifier.minimumInteractiveComponentSize().testTag(nextTestTag),
          ) {
            Icon(
              imageVector = Icons.Filled.KeyboardArrowDown,
              contentDescription = "Next match",
              modifier = Modifier.size(22.dp),
              tint =
                if (hasMatches) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
            )
          }
        }
      }
    }
  }
}

package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Pure helper returning a new list with the element at [fromIndex] moved to [toIndex].
 * Exposed for unit testing.
 */
fun <T> moveListItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
  if (items.isEmpty() || fromIndex == toIndex) return items
  if (fromIndex !in items.indices || toIndex !in items.indices) return items
  val mutable = items.toMutableList()
  val moved = mutable.removeAt(fromIndex)
  mutable.add(toIndex, moved)
  return mutable
}

/**
 * Shared state holder driving both long-press multi-select deletion and long-press drag-to-reorder
 * inside a `LazyColumn` (used by Schedules and App Lists tabs).
 */
@Stable
class ReorderableSelectionState {
  var selectedIds by mutableStateOf<Set<Long>>(emptySet())
    private set

  /** Item currently held right after long-press fires, before the user either drags or releases. */
  var armedId by mutableStateOf<Long?>(null)
    internal set

  /** Item actively being dragged vertically. */
  var draggingId by mutableStateOf<Long?>(null)
    internal set

  /** Visual vertical translation delta (px) applied to [draggingId] via `graphicsLayer`. */
  var dragOffsetY by mutableFloatStateOf(0f)
    internal set

  /** Live in-flight ID order while dragging. */
  internal var workingOrder by mutableStateOf<List<Long>>(emptyList())

  /**
   * Brief optimistic order kept after drop until Room emits the persisted order, preventing a
   * single-frame visual snap-back.
   */
  internal var pendingCommittedOrder by mutableStateOf<List<Long>?>(null)

  /** Auto-scroll velocity in px/sec when dragging near top or bottom viewport edges. */
  internal var edgeScrollVelocityPxPerSec by mutableFloatStateOf(0f)

  val isSelectionMode: Boolean
    get() = selectedIds.isNotEmpty()

  val isDragging: Boolean
    get() = draggingId != null

  val selectedCount: Int
    get() = selectedIds.size

  fun isSelected(id: Long): Boolean = id in selectedIds

  fun toggleSelection(id: Long) {
    selectedIds =
      if (id in selectedIds) selectedIds - id
      else selectedIds + id
  }

  fun selectAll(ids: Collection<Long>) {
    selectedIds = ids.toSet()
  }

  fun clearSelection() {
    if (selectedIds.isNotEmpty()) {
      selectedIds = emptySet()
    }
  }

  /** Removes any selected IDs that no longer exist after external deletions or restores. */
  fun retainExisting(validIds: Set<Long>) {
    val filtered = selectedIds.filterTo(LinkedHashSet()) { it in validIds }
    if (filtered.size != selectedIds.size) {
      selectedIds = filtered
    }
  }

  /** Clears optimistic post-drop ordering once the live source list matches (or changes size). */
  fun syncWithSourceIds(sourceIds: List<Long>) {
    val pending = pendingCommittedOrder
    if (pending != null) {
      if (sourceIds == pending || sourceIds.size != pending.size) {
        pendingCommittedOrder = null
      }
    }
    retainExisting(sourceIds.toSet())
  }

  /**
   * Maps [source] into the active display order (live drag order → optimistic drop order → Room
   * source order), ensuring any newly added item is never dropped.
   */
  fun <T> orderedItems(source: List<T>, idOf: (T) -> Long): List<T> {
    val activeOrder =
      when {
        draggingId != null && workingOrder.isNotEmpty() -> workingOrder
        pendingCommittedOrder != null -> pendingCommittedOrder!!
        else -> return source
      }
    val byId = source.associateBy(idOf)
    val result = ArrayList<T>(source.size)
    val seen = HashSet<Long>(source.size)
    for (id in activeOrder) {
      val item = byId[id]
      if (item != null && seen.add(id)) {
        result.add(item)
      }
    }
    for (item in source) {
      val id = idOf(item)
      if (seen.add(id)) {
        result.add(item)
      }
    }
    return result
  }

  internal fun checkAndSwapNeighbors(
    lazyListState: LazyListState,
    haptic: HapticFeedback,
  ) {
    val activeId = draggingId ?: return
    val currentOrder = workingOrder
    val fromIdx = currentOrder.indexOf(activeId)
    if (fromIdx < 0) return

    val visibleItems = lazyListState.layoutInfo.visibleItemsInfo
    val draggedInfo = visibleItems.firstOrNull { it.key == activeId } ?: return
    val draggedVisualTop = draggedInfo.offset + dragOffsetY
    val draggedCenter = draggedVisualTop + draggedInfo.size / 2f

    // Moving down across next neighbor midpoint
    if (fromIdx < currentOrder.lastIndex) {
      val belowId = currentOrder[fromIdx + 1]
      val belowInfo = visibleItems.firstOrNull { it.key == belowId }
      if (belowInfo != null && draggedCenter > belowInfo.offset + belowInfo.size / 2f) {
        workingOrder = moveListItem(currentOrder, fromIdx, fromIdx + 1)
        val expectedNewOffset = belowInfo.offset + belowInfo.size - draggedInfo.size
        dragOffsetY = draggedVisualTop - expectedNewOffset
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        return
      }
    }

    // Moving up across previous neighbor midpoint
    if (fromIdx > 0) {
      val aboveId = currentOrder[fromIdx - 1]
      val aboveInfo = visibleItems.firstOrNull { it.key == aboveId }
      if (aboveInfo != null && draggedCenter < aboveInfo.offset + aboveInfo.size / 2f) {
        workingOrder = moveListItem(currentOrder, fromIdx, fromIdx - 1)
        dragOffsetY = draggedVisualTop - aboveInfo.offset
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      }
    }
  }
}

@Composable
fun rememberReorderableSelectionState(
  sourceIds: List<Long>,
  lazyListState: LazyListState,
  onDraggingChanged: (Boolean) -> Unit = {},
): ReorderableSelectionState {
  val state = remember { ReorderableSelectionState() }
  val haptic = LocalHapticFeedback.current
  val currentOnDraggingChanged by rememberUpdatedState(onDraggingChanged)

  LaunchedEffect(sourceIds) {
    state.syncWithSourceIds(sourceIds)
  }

  // Fallback timeout clearing optimistic drop order if Room rejects or produces no change
  LaunchedEffect(state.pendingCommittedOrder) {
    if (state.pendingCommittedOrder != null) {
      delay(800L)
      state.pendingCommittedOrder = null
    }
  }

  LaunchedEffect(state.isDragging) {
    currentOnDraggingChanged(state.isDragging)
  }

  // Edge auto-scroll loop while actively dragging near the top or bottom edge of the LazyColumn
  LaunchedEffect(state.draggingId) {
    if (state.draggingId == null) {
      state.edgeScrollVelocityPxPerSec = 0f
      return@LaunchedEffect
    }
    var lastFrameMs = withFrameMillis { it }
    while (state.draggingId != null) {
      val nowMs = withFrameMillis { it }
      val dtSec = ((nowMs - lastFrameMs).coerceIn(0L, 64L)) / 1000f
      lastFrameMs = nowMs
      val velocity = state.edgeScrollVelocityPxPerSec
      if (velocity != 0f && dtSec > 0f) {
        val delta = velocity * dtSec
        val consumed = lazyListState.scrollBy(delta)
        if (consumed != 0f) {
          state.dragOffsetY += consumed
          state.checkAndSwapNeighbors(lazyListState, haptic)
        }
      }
    }
  }

  return state
}

/**
 * Container-level pointer modifier attached directly to the `LazyColumn` so pointer coordinates
 * stay monotonic and immune to item index swaps during drag-to-reorder.
 *
 * - Normal taps, inner switches/buttons, list scrolling, and horizontal tab swiping pass through
 *   untouched unless a long-press threshold fires on a draggable `Long`-keyed card.
 * - Releasing after a long-press without dragging toggles that item in Multi-Select Mode.
 * - Dragging vertically after a long-press lifts and reorders the card, saving on drop.
 */
@Composable
fun Modifier.longPressSelectAndReorder(
  lazyListState: LazyListState,
  state: ReorderableSelectionState,
  sourceIds: List<Long>,
  onCommitReorder: (List<Long>) -> Unit,
): Modifier {
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val dragSlopPx = remember(density) { with(density) { 10.dp.toPx() } }
  val edgeZonePx = remember(density) { with(density) { 72.dp.toPx() } }
  val maxScrollPxPerSec = remember(density) { with(density) { 640.dp.toPx() } }

  val currentSourceIds by rememberUpdatedState(sourceIds)
  val currentOnCommit by rememberUpdatedState(onCommitReorder)

  return this.pointerInput(lazyListState, state) {
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      val idsSnapshot = currentSourceIds
      if (idsSnapshot.isEmpty()) return@awaitEachGesture

      val idSet = idsSnapshot.toHashSet()
      val layoutInfo = lazyListState.layoutInfo
      val contentY = down.position.y - layoutInfo.beforeContentPadding
      val hitItem =
        layoutInfo.visibleItemsInfo.firstOrNull { info ->
          val keyId = info.key as? Long ?: return@firstOrNull false
          keyId in idSet && contentY >= info.offset && contentY <= info.offset + info.size
        } ?: return@awaitEachGesture
      val targetId = hitItem.key as Long

      val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
      longPress.consume()
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)

      state.armedId = targetId
      var lastY = longPress.position.y
      var accumulatedY = 0f
      var didDrag = false
      val canReorder = currentSourceIds.size >= 2
      val initialOrder = currentSourceIds.toList()
      var wasCancelled = false

      try {
        while (true) {
          val event = awaitPointerEvent()
          val change = event.changes.firstOrNull { it.id == down.id }
          if (change == null) {
            wasCancelled = true
            break
          }
          if (!change.pressed) {
            change.consume()
            break
          }
          val dy = change.position.y - lastY
          lastY = change.position.y
          change.consume()

          if (!didDrag && canReorder) {
            accumulatedY += dy
            if (abs(accumulatedY) >= dragSlopPx) {
              didDrag = true
              state.workingOrder = initialOrder
              state.draggingId = targetId
              state.dragOffsetY = accumulatedY
            }
          } else if (didDrag) {
            state.dragOffsetY += dy
            val viewportHeight = size.height.toFloat().coerceAtLeast(1f)
            val pointerY = change.position.y
            state.edgeScrollVelocityPxPerSec =
              when {
                pointerY < edgeZonePx -> {
                  val ratio = ((edgeZonePx - pointerY) / edgeZonePx).coerceIn(0f, 1f)
                  -maxScrollPxPerSec * ratio
                }
                pointerY > viewportHeight - edgeZonePx -> {
                  val ratio = ((pointerY - (viewportHeight - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f)
                  maxScrollPxPerSec * ratio
                }
                else -> 0f
              }
            state.checkAndSwapNeighbors(lazyListState, haptic)
          }
        }
      } finally {
        state.edgeScrollVelocityPxPerSec = 0f
        state.armedId = null
        if (didDrag) {
          val finalOrder = state.workingOrder
          state.draggingId = null
          state.dragOffsetY = 0f
          state.workingOrder = emptyList()
          if (finalOrder.isNotEmpty() && finalOrder != initialOrder) {
            state.pendingCommittedOrder = finalOrder
            currentOnCommit(finalOrder)
          }
        } else if (!wasCancelled) {
          state.toggleSelection(targetId)
        }
      }
    }
  }
}

/**
 * Pinned contextual action bar displayed at the top of Schedules and App Lists when one or more
 * cards are selected for batch deletion.
 */
@Composable
fun ContextualSelectionBar(
  visible: Boolean,
  selectedCount: Int,
  totalCount: Int,
  tagPrefix: String,
  onClearSelection: () -> Unit,
  onToggleSelectAll: () -> Unit,
  onDeleteSelected: () -> Unit,
  modifier: Modifier = Modifier,
  extraActions: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null,
) {
  val allSelected = totalCount > 0 && selectedCount >= totalCount
  AnimatedVisibility(
    visible = visible,
    enter =
      expandVertically(
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        expandFrom = Alignment.Top,
      ) + fadeIn(tween(160)),
    exit =
      shrinkVertically(
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        shrinkTowards = Alignment.Top,
      ) + fadeOut(tween(130)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Box(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        tonalElevation = 2.dp,
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().testTag("${tagPrefix}_selection_bar"),
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .defaultMinSize(minHeight = 56.dp)
              .padding(horizontal = 6.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(
            onClick = onClearSelection,
            modifier = Modifier.testTag("${tagPrefix}_selection_close"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "Exit selection mode",
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
          ) {
            Text(
              text = "$selectedCount selected",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (totalCount >= 2) "Tap to select • Hold & drag to reorder"
                else "Tap to toggle selection",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (extraActions != null) {
            extraActions()
          }
          IconButton(
            onClick = onToggleSelectAll,
            enabled = totalCount > 0,
            modifier = Modifier.testTag("${tagPrefix}_selection_select_all"),
          ) {
            Icon(
              imageVector = if (allSelected) Icons.Filled.Deselect else Icons.Filled.SelectAll,
              contentDescription = if (allSelected) "Deselect all" else "Select all",
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
          FilledTonalIconButton(
            onClick = onDeleteSelected,
            enabled = selectedCount > 0,
            colors =
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
              ),
            modifier = Modifier.size(44.dp).testTag("${tagPrefix}_selection_delete"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "Delete selected items",
            )
          }
        }
      }
    }
  }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.AllowlistScope
import com.example.data.AppListEntity
import com.example.data.AppListMode
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.RequiredPasswordKind
import com.example.domain.formatDurationCompact
import com.example.ui.VaultLockUiState
import com.example.ui.components.AppListEditorDialog
import com.example.ui.components.AppListEditorResult
import com.example.ui.components.BackToTopButton
import com.example.ui.components.ContextualSelectionBar
import com.example.ui.components.ListTypesHelpDialog
import com.example.ui.components.ListTypesHelpIconButton
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.components.longPressSelectAndReorder
import com.example.ui.components.rememberReorderableSelectionState
import com.example.ui.components.resolveCardTagColor
import com.example.ui.components.resolveCardTagIcon
import kotlinx.coroutines.launch

private enum class ListFilterMode(val label: String) {
  ALL("All"),
  ALLOWLIST("Allowlist"),
  BLOCKLIST("Blocklist"),
  PAUSE_TO_OPEN("Pause-to-Open"),
}

private sealed interface ListsPasswordGate {
  val isAccountability: Boolean

  data class UpdateList(
    val listId: Long,
    val name: String,
    val isBlocklistMode: Boolean,
    val packages: Set<String>,
    val setAsDefault: Boolean,
    override val isAccountability: Boolean,
    val protectedBySchedule: Boolean,
    val extendedResult: AppListEditorResult? = null,
  ) : ListsPasswordGate

  data class DeleteList(
    val list: AppListEntity,
    override val isAccountability: Boolean,
    val protectedBySchedule: Boolean,
  ) : ListsPasswordGate

  data class DeleteMultipleLists(
    val listIds: List<Long>,
    val protectedCount: Int,
    val enforcingCount: Int,
    override val isAccountability: Boolean,
  ) : ListsPasswordGate

  data class SetDefaultList(
    val listId: Long?,
    val listName: String?,
    override val isAccountability: Boolean,
  ) : ListsPasswordGate
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllowlistScreen(
  uiState: VaultLockUiState,
  onCreateList: (
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean,
    onCreated: (Long) -> Unit,
  ) -> Unit,
  onVerifyAndUpdateList: (
    listId: Long,
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean?,
    password: String?,
    onResult: (String?) -> Unit,
  ) -> Unit,
  onVerifyAndDeleteList: (listId: Long, password: String?, onResult: (String?) -> Unit) -> Unit,
  onSetDefaultList: (Long?) -> Unit,
  onVerifyAndSetDefaultList: (Long?, String?, (String?) -> Unit) -> Unit = { id, _, cb ->
    onSetDefaultList(id)
    cb(null)
  },
  onOpenDrawerOrganizer: (Long) -> Unit = {},
  onReorderLists: (List<Long>) -> Unit = {},
  onVerifyAndDeleteLists: (Collection<Long>, String?, (String?) -> Unit) -> Unit = { _, _, cb ->
    cb(null)
  },
  onDraggingChanged: (Boolean) -> Unit = {},
  onCreateListExtended: ((AppListEditorResult, (Long) -> Unit) -> Unit)? = null,
  onVerifyAndUpdateListExtended: ((Long, AppListEditorResult, String?, (String?) -> Unit) -> Unit)? = null,
  onDuplicateList: (Long) -> Unit = {},
  onOpenContentFilters: () -> Unit = {},
  onVerifyPartnerToken: ((String, Boolean, (String?, String?) -> Unit) -> Unit)? = null,
  scrollResetToken: Int = 0,
  modifier: Modifier = Modifier,
) {
  var showCreateDialog by remember { mutableStateOf(false) }
  var showListTypesHelp by remember { mutableStateOf(false) }
  var editingList by remember { mutableStateOf<AppListEntity?>(null) }
  var pendingDeleteConfirm by remember { mutableStateOf<AppListEntity?>(null) }
  var pendingBatchDeleteIds by remember { mutableStateOf<List<Long>?>(null) }
  var passwordGate by remember { mutableStateOf<ListsPasswordGate?>(null) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  var showSearchBar by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedModeFilter by rememberSaveable { mutableStateOf(ListFilterMode.ALL) }

  val hasPassword = uiState.preferences.hasDeactivationPassword
  val appLabelByPackage =
    remember(uiState.installedApps) {
      uiState.installedApps.associate { it.packageName to it.label }
    }

  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val isFiltered = searchQuery.isNotBlank() || selectedModeFilter != ListFilterMode.ALL
  val sourceListIds = remember(uiState.appLists) { uiState.appLists.map { it.id } }
  val selectionState =
    rememberReorderableSelectionState(
      sourceIds = sourceListIds,
      lazyListState = listState,
      onDraggingChanged = onDraggingChanged,
    )
  val orderedLists by
    remember(uiState.appLists) {
      derivedStateOf { selectionState.orderedItems(uiState.appLists) { it.id } }
    }
  val displayedLists by
    remember(orderedLists, searchQuery, selectedModeFilter) {
      derivedStateOf {
        val q = searchQuery.trim().lowercase()
        orderedLists.filter { list ->
          val mode = list.resolvedListMode()
          val matchesMode =
            when (selectedModeFilter) {
              ListFilterMode.ALL -> true
              ListFilterMode.ALLOWLIST -> mode == AppListMode.ALLOWLIST
              ListFilterMode.BLOCKLIST -> mode == AppListMode.BLOCKLIST
              ListFilterMode.PAUSE_TO_OPEN -> mode == AppListMode.PAUSE_TO_OPEN
            }
          val matchesQuery = q.isEmpty() || list.name.lowercase().contains(q)
          matchesMode && matchesQuery
        }
      }
    }

  BackHandler(enabled = selectionState.isSelectionMode) {
    selectionState.clearSelection()
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    floatingActionButton = {
      if (!selectionState.isSelectionMode) {
        FloatingActionButton(
          onClick = { showCreateDialog = true },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("create_list_fab"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = "Create new list")
        }
      }
    },
  ) { innerPadding ->
    var lastAppliedResetToken by rememberSaveable { mutableIntStateOf(scrollResetToken) }

    LaunchedEffect(scrollResetToken) {
      if (scrollResetToken != lastAppliedResetToken) {
        lastAppliedResetToken = scrollResetToken
        selectionState.clearSelection()
        if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
          listState.scrollToItem(0)
        }
      }
    }
    val showBackToTop by remember(uiState.appLists.size) {
      derivedStateOf {
        uiState.appLists.size >= 5 &&
          (listState.firstVisibleItemIndex >= 2 ||
            (listState.firstVisibleItemIndex >= 1 && listState.firstVisibleItemScrollOffset > 220))
      }
    }

    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      ContextualSelectionBar(
        visible = selectionState.isSelectionMode,
        selectedCount = selectionState.selectedCount,
        totalCount = uiState.appLists.size,
        tagPrefix = "lists",
        onClearSelection = { selectionState.clearSelection() },
        onToggleSelectAll = {
          if (selectionState.selectedCount >= uiState.appLists.size) {
            selectionState.clearSelection()
          } else {
            selectionState.selectAll(sourceListIds)
          }
        },
        onDeleteSelected = {
          if (selectionState.selectedIds.isNotEmpty()) {
            pendingBatchDeleteIds = selectionState.selectedIds.toList()
          }
        },
      )

      Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
      ) {
        LazyColumn(
          state = listState,
          userScrollEnabled = !selectionState.isDragging,
          modifier =
            Modifier.widthIn(max = 600.dp)
              .fillMaxSize()
              .longPressSelectAndReorder(
                lazyListState = listState,
                state = selectionState,
                sourceIds = if (isFiltered) emptyList() else sourceListIds,
                onCommitReorder = onReorderLists,
              ),
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(if (uiState.preferences.cardDensityCompact) 8.dp else 12.dp),
        ) {
          item(contentType = "header") {
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Lists",
                  style = MaterialTheme.typography.displaySmall,
                  color = MaterialTheme.colorScheme.onBackground,
                  modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  StatusPill(
                    text =
                      "${uiState.appLists.size} ${if (uiState.appLists.size == 1) "list" else "lists"}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                  IconButton(
                    onClick = { showSearchBar = !showSearchBar },
                    modifier = Modifier.testTag("lists_search_toggle_button"),
                  ) {
                    Icon(
                      imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                      contentDescription = if (showSearchBar) "Close search" else "Search lists",
                      tint =
                        if (showSearchBar || isFiltered) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  ListTypesHelpIconButton(
                    onClick = { showListTypesHelp = true },
                    testTag = "lists_help_button",
                  )
                }
              }
              Text(
                text =
                  "Create reusable Allowlists, Blocklists, and Pause-to-Open lists with optional daily budgets and launch limits.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (uiState.appLists.isNotEmpty() && !selectionState.isSelectionMode && !isFiltered) {
                Text(
                  text =
                    if (uiState.appLists.size >= 2) {
                      "Hold a list to select multiple or drag it to reorder."
                    } else {
                      "Hold a list to select for batch actions."
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
              }
              if (showSearchBar || isFiltered) {
                OutlinedTextField(
                  value = searchQuery,
                  onValueChange = { searchQuery = it },
                  placeholder = { Text("Search lists…") },
                  leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                  trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                      IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                      }
                    }
                  },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("lists_search_input"),
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  for (chip in ListFilterMode.entries) {
                    FilterChip(
                      selected = selectedModeFilter == chip,
                      onClick = { selectedModeFilter = chip },
                      label = { SingleLineFitText(chip.label) },
                    )
                  }
                  FilterChip(
                    selected = false,
                    onClick = onOpenContentFilters,
                    leadingIcon = {
                      Icon(
                        imageVector = Icons.Filled.FilterAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    },
                    label = { SingleLineFitText("Feeds & Sites") },
                  )
                }
              }
            }
          }

          if (uiState.appLists.isEmpty()) {
            item(contentType = "empty") {
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Checklist,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                  )
                  Text(
                    text = "No lists created yet",
                    style = MaterialTheme.typography.titleLarge,
                  )
                  Text(
                    text =
                      "Tap + to create an Allowlist, Blocklist, or Pause-to-Open list. You can assign any list to Lock Now or Schedules and set one as your default.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("empty_create_list_button"),
                  ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    SingleLineFitText(text = "Create First List")
                  }
                }
              }
            }
          } else if (displayedLists.isEmpty()) {
            item(contentType = "filtered_empty") {
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text("No matching lists", style = MaterialTheme.typography.titleMedium)
                  TextButton(
                    onClick = {
                      searchQuery = ""
                      selectedModeFilter = ListFilterMode.ALL
                    }
                  ) {
                    Text("Clear filters")
                  }
                }
              }
            }
          } else {
          items(
            items = displayedLists,
            key = { it.id },
            contentType = { "app_list_card" },
          ) { list ->
            val isDefault = uiState.defaultAppList?.id == list.id
            val isEnforcing =
              uiState.activeLockState.isAnyLockActive && uiState.activeLockState.activeListId == list.id
            val packages = uiState.allowedPackagesByScope[AllowlistScope.listScopeKey(list.id)].orEmpty()
            val previewNames =
              remember(packages, appLabelByPackage) {
                packages
                  .mapNotNull { pkg -> appLabelByPackage[pkg] }
                  .sorted()
                  .take(4)
              }
            val isDraggingCard = selectionState.draggingId == list.id
            val isArmedCard = selectionState.armedId == list.id
            val isSelectedCard = selectionState.isSelected(list.id)
            val isEmphasized = isSelectedCard || isDraggingCard || isArmedCard
            val dragScale by
              animateFloatAsState(
                targetValue =
                  when {
                    isDraggingCard -> 1.02f
                    isArmedCard -> 1.01f
                    else -> 1f
                  },
                animationSpec = tween(140),
                label = "list_drag_scale",
              )
            val dragElevation by
              animateDpAsState(
                targetValue =
                  when {
                    isDraggingCard -> 10.dp
                    isArmedCard -> 4.dp
                    else -> 0.dp
                  },
                animationSpec = tween(140),
                label = "list_drag_elevation",
              )
            val resolvedMode = list.resolvedListMode()
            val tagColor = resolveCardTagColor(list.colorTagKey)
            val tagIcon = resolveCardTagIcon(list.iconTagKey)
            val accentColor by
              animateColorAsState(
                targetValue =
                  when {
                    tagColor != null -> tagColor
                    resolvedMode == AppListMode.BLOCKLIST -> MaterialTheme.colorScheme.error
                    resolvedMode == AppListMode.PAUSE_TO_OPEN -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.secondary
                  },
                animationSpec = tween(220),
                label = "list_card_outline",
              )
            val cardBorderColor by
              animateColorAsState(
                targetValue =
                  if (isEmphasized) MaterialTheme.colorScheme.primary
                  else accentColor.copy(alpha = 0.82f),
                animationSpec = tween(180),
                label = "list_card_border",
              )
            val cardContainerColor by
              animateColorAsState(
                targetValue =
                  when {
                    isDraggingCard -> MaterialTheme.colorScheme.surfaceContainerHigh
                    isSelectedCard -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
                    else -> MaterialTheme.colorScheme.surfaceContainer
                  },
                animationSpec = tween(180),
                label = "list_card_container",
              )

            Surface(
              onClick = {
                if (selectionState.isSelectionMode) {
                  selectionState.toggleSelection(list.id)
                } else {
                  editingList = list
                }
              },
              shape = MaterialTheme.shapes.large,
              color = cardContainerColor,
              shadowElevation = dragElevation,
              border = BorderStroke(width = if (isEmphasized) 2.25.dp else 1.75.dp, color = cardBorderColor),
              modifier =
                Modifier.fillMaxWidth()
                  .then(if (isDraggingCard) Modifier else Modifier.animateItem())
                  .zIndex(if (isDraggingCard) 1f else 0f)
                  .graphicsLayer {
                    translationY = if (isDraggingCard) selectionState.dragOffsetY else 0f
                    scaleX = dragScale
                    scaleY = dragScale
                  }
                  .testTag("app_list_card_${list.id}"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(if (uiState.preferences.cardDensityCompact) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (uiState.preferences.cardDensityCompact) 6.dp else 10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.Top,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(
                      imageVector =
                        tagIcon
                          ?: when (resolvedMode) {
                            AppListMode.BLOCKLIST -> Icons.Filled.Block
                            AppListMode.PAUSE_TO_OPEN -> Icons.Filled.HourglassTop
                            AppListMode.ALLOWLIST -> Icons.Filled.CheckCircle
                          },
                      contentDescription = null,
                      tint = accentColor,
                      modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Text(
                        text = list.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        StatusPill(
                          text =
                            when (resolvedMode) {
                              AppListMode.BLOCKLIST -> "BLOCKLIST"
                              AppListMode.PAUSE_TO_OPEN -> "PAUSE TO OPEN"
                              AppListMode.ALLOWLIST -> "ALLOWLIST"
                            },
                          containerColor =
                            when (resolvedMode) {
                              AppListMode.BLOCKLIST -> MaterialTheme.colorScheme.errorContainer
                              AppListMode.PAUSE_TO_OPEN -> MaterialTheme.colorScheme.tertiaryContainer
                              AppListMode.ALLOWLIST -> MaterialTheme.colorScheme.secondaryContainer
                            },
                          contentColor =
                            when (resolvedMode) {
                              AppListMode.BLOCKLIST -> MaterialTheme.colorScheme.onErrorContainer
                              AppListMode.PAUSE_TO_OPEN -> MaterialTheme.colorScheme.onTertiaryContainer
                              AppListMode.ALLOWLIST -> MaterialTheme.colorScheme.onSecondaryContainer
                            },
                          dotColor = accentColor,
                        )
                        if (isDefault) {
                          StatusPill(
                            text = "DEFAULT",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                          )
                        }
                        if (isEnforcing) {
                          StatusPill(
                            text = "ENFORCING",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            dotColor = MaterialTheme.colorScheme.tertiary,
                          )
                        }
                        if (list.dailyBudgetMinutes > 0) {
                          StatusPill(
                            text = "Budget ${formatDurationCompact(list.dailyBudgetMinutes)}/d",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                        if (list.dailyLaunchLimit > 0) {
                          StatusPill(
                            text = "${list.dailyLaunchLimit}x/day",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                        if (list.maxMinutesPerLaunch > 0) {
                          StatusPill(
                            text = "Max ${list.maxMinutesPerLaunch}m/open",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                        if (resolvedMode == AppListMode.PAUSE_TO_OPEN) {
                          StatusPill(
                            text = "Pause ${list.pauseBeforeOpenSeconds}s",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                        if (
                          AccountabilityLockPolicy.isAppListProtectedBySchedule(
                            prefs = uiState.preferences,
                            listId = list.id,
                            schedules = uiState.schedules,
                          )
                        ) {
                          StatusPill(
                            text = "ACCOUNTABILITY",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            dotColor = MaterialTheme.colorScheme.error,
                          )
                        }
                      }
                    }
                  }

                  if (selectionState.isSelectionMode || isDraggingCard) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                    ) {
                      if (!isFiltered && uiState.appLists.size >= 2) {
                        Icon(
                          imageVector = Icons.Filled.DragHandle,
                          contentDescription = "Hold and drag to reorder",
                          tint = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.size(22.dp),
                        )
                      }
                      if (selectionState.isSelectionMode) {
                        Box(
                          contentAlignment = Alignment.Center,
                          modifier =
                            Modifier.size(26.dp)
                              .clip(CircleShape)
                              .background(
                                if (isSelectedCard) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface
                              )
                              .border(
                                width = 2.dp,
                                color =
                                  if (isSelectedCard) MaterialTheme.colorScheme.primary
                                  else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                              )
                              .testTag("app_list_select_badge_${list.id}"),
                        ) {
                          if (isSelectedCard) {
                            Icon(
                              imageVector = Icons.Filled.Check,
                              contentDescription = "Selected",
                              tint = MaterialTheme.colorScheme.onPrimary,
                              modifier = Modifier.size(16.dp),
                            )
                          }
                        }
                      }
                    }
                  } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      IconButton(
                        onClick = { onDuplicateList(list.id) },
                        modifier = Modifier.testTag("duplicate_list_${list.id}"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.ContentCopy,
                          contentDescription = "Duplicate ${list.name}",
                          tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      IconButton(
                        onClick = { pendingDeleteConfirm = list },
                        modifier = Modifier.testTag("delete_list_${list.id}"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.DeleteOutline,
                          contentDescription = "Delete ${list.name}",
                          tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }

                val countText =
                  when (resolvedMode) {
                    AppListMode.BLOCKLIST ->
                      "${packages.size} blocked ${if (packages.size == 1) "app" else "apps"}"
                    AppListMode.PAUSE_TO_OPEN ->
                      "${packages.size} paused ${if (packages.size == 1) "app" else "apps"}"
                    AppListMode.ALLOWLIST ->
                      "${packages.size} allowed ${if (packages.size == 1) "app" else "apps"}"
                  }
                val previewSuffix =
                  when {
                    previewNames.isEmpty() -> ""
                    packages.size > previewNames.size -> " • ${previewNames.joinToString(", ")}, +${packages.size - previewNames.size}"
                    else -> " • ${previewNames.joinToString(", ")}"
                  }

                Text(
                  text = "$countText$previewSuffix",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  val requestDefaultChange: (Long?, String?) -> Unit = { targetId, targetName ->
                    val defaultKind =
                      AccountabilityLockPolicy.requiredPasswordForSetDefaultAppList(
                        prefs = uiState.preferences,
                        schedules = uiState.schedules,
                        activeState = uiState.activeLockState,
                        activeScheduleIds = uiState.activeScheduleIds,
                      )
                    if (defaultKind != RequiredPasswordKind.NONE) {
                      passwordError = null
                      passwordGate =
                        ListsPasswordGate.SetDefaultList(
                          listId = targetId,
                          listName = targetName,
                          isAccountability = defaultKind == RequiredPasswordKind.ACCOUNTABILITY,
                        )
                    } else {
                      onSetDefaultList(targetId)
                    }
                  }
                  if (isDefault) {
                    FilledTonalButton(
                      onClick = {
                        if (selectionState.isSelectionMode) {
                          selectionState.toggleSelection(list.id)
                        } else {
                          requestDefaultChange(null, list.name)
                        }
                      },
                      enabled = !selectionState.isSelectionMode,
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.weight(1f).testTag("set_default_list_${list.id}"),
                    ) {
                      Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.size(6.dp))
                      SingleLineFitText(text = "Default ✓")
                    }
                  } else {
                    OutlinedButton(
                      onClick = {
                        if (selectionState.isSelectionMode) {
                          selectionState.toggleSelection(list.id)
                        } else {
                          requestDefaultChange(list.id, list.name)
                        }
                      },
                      enabled = !selectionState.isSelectionMode,
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.weight(1f).testTag("set_default_list_${list.id}"),
                    ) {
                      Icon(
                        Icons.Outlined.StarOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(Modifier.size(6.dp))
                      SingleLineFitText(text = "Set Default")
                    }
                  }

                  OutlinedButton(
                    onClick = {
                      if (selectionState.isSelectionMode) {
                        selectionState.toggleSelection(list.id)
                      } else {
                        editingList = list
                      }
                    },
                    enabled = !selectionState.isSelectionMode,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("edit_list_${list.id}"),
                  ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    SingleLineFitText(text = "Edit Apps")
                  }
                }
              }
            }
          }
        }

        item(contentType = "bottom_spacer") { Spacer(Modifier.height(72.dp)) }
      }

      BackToTopButton(
        visible = showBackToTop && !selectionState.isDragging,
        onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
      )
      }
    }
  }

  if (showListTypesHelp) {
    ListTypesHelpDialog(onDismiss = { showListTypesHelp = false })
  }

  if (showCreateDialog) {
    AppListEditorDialog(
      initialList = null,
      initialPackages = emptySet(),
      isInitiallyDefault = uiState.appLists.isEmpty(),
      isFirstListEver = uiState.appLists.isEmpty(),
      installedApps = uiState.installedApps,
      alwaysAllowedPackages = uiState.alwaysAllowedPackages,
      guardAndroidSettings = uiState.preferences.guardAndroidSettings,
      requiresPasswordToSave = false,
      usageMillisByPackage = uiState.appUsageMillisByPackage,
      drawerAppConfigs = uiState.drawerAppConfigs,
      hasUsageAccess = uiState.systemStatus.isUsageAccessGranted,
      dailyLaunchLimitsFeatureEnabled = uiState.preferences.dailyLaunchLimitsFeatureEnabled,
      dailyBudgetResetHour = uiState.preferences.dailyBudgetResetHour,
      onCreateAndEditDrawerLayout = { name, isBlocklistMode, selectedPackages, setAsDefault ->
        showCreateDialog = false
        onCreateList(name, isBlocklistMode, selectedPackages, setAsDefault) { newId ->
          onOpenDrawerOrganizer(newId)
        }
      },
      onDismiss = { showCreateDialog = false },
      onSaveExtended = onCreateListExtended?.let { creator ->
        { res ->
          creator(res) {}
          showCreateDialog = false
        }
      },
      onSave = { name, isBlocklistMode, selectedPackages, setAsDefault ->
        onCreateList(name, isBlocklistMode, selectedPackages, setAsDefault) {}
        showCreateDialog = false
      },
    )
  }

  val targetEdit = editingList
  if (targetEdit != null) {
    val editKind =
      AccountabilityLockPolicy.requiredPasswordForAppListMutation(
        prefs = uiState.preferences,
        listId = targetEdit.id,
        schedules = uiState.schedules,
        activeState = uiState.activeLockState,
        activeScheduleIds = uiState.activeScheduleIds,
      )
    val isProtectedBySchedule =
      AccountabilityLockPolicy.isAppListProtectedBySchedule(
        prefs = uiState.preferences,
        listId = targetEdit.id,
        schedules = uiState.schedules,
      )
    val initialPkgs =
      uiState.allowedPackagesByScope[AllowlistScope.listScopeKey(targetEdit.id)].orEmpty()

    val submitListUpdate: (String, Boolean, Set<String>, Boolean, AppListEditorResult?) -> Unit =
      { name, isBlocklistMode, selectedPackages, setAsDefault, ext ->
        editingList = null
        val defaultChangeKind =
          if (setAsDefault != (uiState.defaultAppList?.id == targetEdit.id)) {
            AccountabilityLockPolicy.requiredPasswordForSetDefaultAppList(
              prefs = uiState.preferences,
              schedules = uiState.schedules,
              activeState = uiState.activeLockState,
              activeScheduleIds = uiState.activeScheduleIds,
            )
          } else {
            RequiredPasswordKind.NONE
          }
        val effectiveKind =
          when {
            editKind == RequiredPasswordKind.ACCOUNTABILITY ||
              defaultChangeKind == RequiredPasswordKind.ACCOUNTABILITY ->
              RequiredPasswordKind.ACCOUNTABILITY
            editKind == RequiredPasswordKind.DEACTIVATION ||
              defaultChangeKind == RequiredPasswordKind.DEACTIVATION ->
              RequiredPasswordKind.DEACTIVATION
            else -> RequiredPasswordKind.NONE
          }
        if (effectiveKind != RequiredPasswordKind.NONE) {
          passwordError = null
          passwordGate =
            ListsPasswordGate.UpdateList(
              listId = targetEdit.id,
              name = name,
              isBlocklistMode = isBlocklistMode,
              packages = selectedPackages,
              setAsDefault = setAsDefault,
              isAccountability = effectiveKind == RequiredPasswordKind.ACCOUNTABILITY,
              protectedBySchedule =
                isProtectedBySchedule ||
                  defaultChangeKind == RequiredPasswordKind.ACCOUNTABILITY,
              extendedResult = ext,
            )
        } else if (ext != null && onVerifyAndUpdateListExtended != null) {
          onVerifyAndUpdateListExtended(targetEdit.id, ext, null) {}
        } else {
          onVerifyAndUpdateList(
            targetEdit.id,
            name,
            isBlocklistMode,
            selectedPackages,
            setAsDefault,
            null,
          ) {}
        }
      }

    AppListEditorDialog(
      initialList = targetEdit,
      initialPackages = initialPkgs,
      isInitiallyDefault = uiState.defaultAppList?.id == targetEdit.id,
      isFirstListEver = false,
      installedApps = uiState.installedApps,
      alwaysAllowedPackages = uiState.alwaysAllowedPackages,
      guardAndroidSettings = uiState.preferences.guardAndroidSettings,
      requiresPasswordToSave = editKind != RequiredPasswordKind.NONE,
      usageMillisByPackage = uiState.appUsageMillisByPackage,
      drawerAppConfigs = uiState.drawerAppConfigs,
      hasUsageAccess = uiState.systemStatus.isUsageAccessGranted,
      dailyLaunchLimitsFeatureEnabled = uiState.preferences.dailyLaunchLimitsFeatureEnabled,
      dailyBudgetResetHour = uiState.preferences.dailyBudgetResetHour,
      onEditDrawerLayout = { listId -> onOpenDrawerOrganizer(listId) },
      onDismiss = { editingList = null },
      onSaveExtended = { res ->
        submitListUpdate(
          res.name,
          res.isBlocklistMode,
          res.selectedPackages,
          res.setAsDefault,
          res,
        )
      },
      onSave = { name, isBlocklistMode, selectedPackages, setAsDefault ->
        submitListUpdate(name, isBlocklistMode, selectedPackages, setAsDefault, null)
      },
    )
  }

  val deleteTarget = pendingDeleteConfirm
  if (deleteTarget != null) {
    val linkedScheduleCount = uiState.schedules.count { it.appListId == deleteTarget.id }
    val deleteKind =
      AccountabilityLockPolicy.requiredPasswordForAppListMutation(
        prefs = uiState.preferences,
        listId = deleteTarget.id,
        schedules = uiState.schedules,
        activeState = uiState.activeLockState,
        activeScheduleIds = uiState.activeScheduleIds,
      )
    val isProtectedBySchedule =
      AccountabilityLockPolicy.isAppListProtectedBySchedule(
        prefs = uiState.preferences,
        listId = deleteTarget.id,
        schedules = uiState.schedules,
      )
    AlertDialog(
      onDismissRequest = { pendingDeleteConfirm = null },
      title = { Text("Delete \"${deleteTarget.name}\"?") },
      text = {
        Text(
          text =
            buildString {
              append("This will remove \"${deleteTarget.name}\" permanently.")
              if (linkedScheduleCount > 0) {
                append(
                  " $linkedScheduleCount ${if (linkedScheduleCount == 1) "schedule uses" else "schedules use"} it and will fall back to your default list."
                )
              }
              if (uiState.defaultAppList?.id == deleteTarget.id) {
                append(" Another remaining list (if any) will become your fallback.")
              }
              if (isProtectedBySchedule) {
                append(" Because an enabled Accountability Lock schedule uses this list, your Accountability Password is required.")
              }
            }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            pendingDeleteConfirm = null
            if (deleteKind != RequiredPasswordKind.NONE) {
              passwordError = null
              passwordGate =
                ListsPasswordGate.DeleteList(
                  list = deleteTarget,
                  isAccountability = deleteKind == RequiredPasswordKind.ACCOUNTABILITY,
                  protectedBySchedule = isProtectedBySchedule,
                )
            } else {
              onVerifyAndDeleteList(deleteTarget.id, null) {}
            }
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("confirm_delete_list_button"),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteConfirm = null }) { Text("Cancel") }
      },
    )
  }

  val batchDeleteTargetIds = pendingBatchDeleteIds
  if (batchDeleteTargetIds != null) {
    val selectedLists = uiState.appLists.filter { it.id in batchDeleteTargetIds }
    if (selectedLists.isEmpty()) {
      pendingBatchDeleteIds = null
    } else {
      val selectedIdSet = selectedLists.map { it.id }.toSet()
      val linkedSchedulesCount = uiState.schedules.count { it.appListId in selectedIdSet }
      val includesDefault = uiState.defaultAppList?.id in selectedIdSet
      val protectedCount =
        selectedLists.count { list ->
          AccountabilityLockPolicy.isAppListProtectedBySchedule(
            prefs = uiState.preferences,
            listId = list.id,
            schedules = uiState.schedules,
          )
        }
      val enforcingCount =
        selectedLists.count { list ->
          uiState.activeLockState.isAnyLockActive && uiState.activeLockState.activeListId == list.id
        }
      var strongestKind = RequiredPasswordKind.NONE
      for (list in selectedLists) {
        val kind =
          AccountabilityLockPolicy.requiredPasswordForAppListMutation(
            prefs = uiState.preferences,
            listId = list.id,
            schedules = uiState.schedules,
            activeState = uiState.activeLockState,
            activeScheduleIds = uiState.activeScheduleIds,
          )
        if (kind == RequiredPasswordKind.ACCOUNTABILITY) {
          strongestKind = RequiredPasswordKind.ACCOUNTABILITY
          break
        } else if (kind == RequiredPasswordKind.DEACTIVATION) {
          strongestKind = RequiredPasswordKind.DEACTIVATION
        }
      }
      val previewNames = selectedLists.take(4).joinToString(", ") { "\"${it.name}\"" }
      val extraSuffix = if (selectedLists.size > 4) ", +${selectedLists.size - 4} more" else ""

      AlertDialog(
        onDismissRequest = { pendingBatchDeleteIds = null },
        modifier = Modifier.testTag("confirm_batch_delete_lists_dialog"),
        icon = {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
          )
        },
        title = {
          Text(
            if (selectedLists.size == 1) "Delete 1 list?"
            else "Delete ${selectedLists.size} lists?"
          )
        },
        text = {
          Text(
            buildString {
              append("This will permanently remove $previewNames$extraSuffix.")
              if (linkedSchedulesCount > 0) {
                append(
                  " $linkedSchedulesCount ${if (linkedSchedulesCount == 1) "schedule uses" else "schedules use"} them and will fall back to your default list."
                )
              }
              if (includesDefault) {
                append(" Includes your current Default list.")
              }
              when (strongestKind) {
                RequiredPasswordKind.ACCOUNTABILITY ->
                  append("\n\nYour Accountability Password will be required once before deleting.")
                RequiredPasswordKind.DEACTIVATION ->
                  append("\n\nYour deactivation password will be required once because a selected list is actively enforcing.")
                RequiredPasswordKind.NONE -> Unit
              }
            }
          )
        },
        confirmButton = {
          Button(
            onClick = {
              val ids = selectedLists.map { it.id }
              pendingBatchDeleteIds = null
              if (strongestKind != RequiredPasswordKind.NONE) {
                passwordError = null
                passwordGate =
                  ListsPasswordGate.DeleteMultipleLists(
                    listIds = ids,
                    protectedCount = protectedCount,
                    enforcingCount = enforcingCount,
                    isAccountability = strongestKind == RequiredPasswordKind.ACCOUNTABILITY,
                  )
              } else {
                onVerifyAndDeleteLists(ids, null) { err ->
                  if (err == null) selectionState.clearSelection()
                }
              }
            },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
            modifier = Modifier.testTag("confirm_batch_delete_lists_button"),
          ) {
            Text(if (selectedLists.size == 1) "Delete 1" else "Delete ${selectedLists.size}")
          }
        },
        dismissButton = {
          TextButton(onClick = { pendingBatchDeleteIds = null }) { Text("Cancel") }
        },
      )
    }
  }

  val gate = passwordGate
  if (gate != null) {
    val isAcc = gate.isAccountability
    val pwdPhrase = if (isAcc) "Accountability Password" else "deactivation password"
    val (title, subtitle, confirmLabel) =
      when (gate) {
        is ListsPasswordGate.UpdateList ->
          Triple(
            if (gate.protectedBySchedule) "Modify Protected List" else "Modify Active List",
            if (gate.protectedBySchedule) {
              "\"${gate.name}\" is used by an enabled Accountability Lock schedule. Enter your Accountability Password to save changes."
            } else {
              "\"${gate.name}\" is currently enforcing an active lock. Enter your $pwdPhrase to save changes."
            },
            "Save List",
          )
        is ListsPasswordGate.DeleteList ->
          Triple(
            if (gate.protectedBySchedule) "Delete Protected List" else "Delete Active List",
            if (gate.protectedBySchedule) {
              "\"${gate.list.name}\" is used by an enabled Accountability Lock schedule. Enter your Accountability Password to delete it."
            } else {
              "\"${gate.list.name}\" is currently enforcing an active lock. Enter your $pwdPhrase to delete it."
            },
            "Delete",
          )
        is ListsPasswordGate.DeleteMultipleLists ->
          Triple(
            if (gate.protectedCount > 0) "Delete Protected Lists" else "Delete Active Lists",
            if (gate.protectedCount > 0) {
              "${gate.protectedCount} of ${gate.listIds.size} selected ${if (gate.listIds.size == 1) "list is" else "lists are"} used by an enabled Accountability Lock schedule. Enter your Accountability Password once to delete them."
            } else {
              "A selected list is currently enforcing an active lock. Enter your $pwdPhrase once to delete ${gate.listIds.size} ${if (gate.listIds.size == 1) "list" else "lists"}."
            },
            "Delete ${gate.listIds.size}",
          )
        is ListsPasswordGate.SetDefaultList ->
          Triple(
            if (gate.listId == null) "Clear Default List" else "Change Default List",
            if (isAcc) {
              "An enabled Accountability Lock schedule inherits your Default List. Enter your Accountability Password to update it."
            } else {
              "An active schedule inherits your Default List. Enter your deactivation password to update it."
            },
            if (gate.listId == null) "Clear Default" else "Set Default",
          )
      }

    VerifyPasswordDialog(
      title = title,
      subtitle = subtitle,
      confirmLabel = confirmLabel,
      isDestructive =
        gate is ListsPasswordGate.DeleteList ||
          gate is ListsPasswordGate.DeleteMultipleLists ||
          gate is ListsPasswordGate.SetDefaultList,
      isAccountabilityPassword = isAcc,
      errorMessage = passwordError,
      isVerifying = isVerifying,
      hasBoundNfc = uiState.preferences.hasAccountabilityNfcTag,
      hasBoundQr = uiState.preferences.hasAccountabilityQrCode,
      onVerifyPartnerToken = onVerifyPartnerToken,
      onDismiss = {
        passwordGate = null
        passwordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        val callback: (String?) -> Unit = { error ->
          isVerifying = false
          if (error == null) {
            passwordGate = null
            passwordError = null
          } else {
            passwordError = error
          }
        }
        when (gate) {
          is ListsPasswordGate.UpdateList ->
            if (gate.extendedResult != null && onVerifyAndUpdateListExtended != null) {
              onVerifyAndUpdateListExtended(gate.listId, gate.extendedResult, candidate, callback)
            } else {
              onVerifyAndUpdateList(
                gate.listId,
                gate.name,
                gate.isBlocklistMode,
                gate.packages,
                gate.setAsDefault,
                candidate,
                callback,
              )
            }
          is ListsPasswordGate.DeleteList ->
            onVerifyAndDeleteList(gate.list.id, candidate, callback)
          is ListsPasswordGate.DeleteMultipleLists ->
            onVerifyAndDeleteLists(gate.listIds, candidate) { err ->
              if (err == null) selectionState.clearSelection()
              callback(err)
            }
          is ListsPasswordGate.SetDefaultList ->
            onVerifyAndSetDefaultList(gate.listId, candidate, callback)
        }
      },
    )
  }
}

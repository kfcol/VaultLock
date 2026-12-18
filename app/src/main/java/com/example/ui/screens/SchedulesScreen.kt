package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.AllowlistEnforcementAction
import com.example.data.AllowlistScope
import com.example.data.AppListEntity
import com.example.data.AppListMode
import com.example.data.InstalledAppInfo
import com.example.data.ScheduleEntity
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.LockEvaluator
import com.example.domain.MAX_SCHEDULE_EXTRA_DAYS
import com.example.domain.RequiredPasswordKind
import com.example.domain.Weekday
import com.example.domain.formatDurationCompact
import com.example.domain.formatDurationHuman
import com.example.domain.formatMinutesAsTime
import com.example.domain.resolveIs24Hour
import com.example.ui.VaultLockUiState
import com.example.ui.components.AccountabilityWarningDialog
import com.example.ui.components.AppListEditorDialog
import com.example.ui.components.AppListEditorResult
import com.example.ui.components.AppListPickerDialog
import com.example.ui.components.BackToTopButton
import com.example.ui.components.CardTagPickerSection
import com.example.ui.components.ContextualSelectionBar
import com.example.ui.components.FirstLockSafetyDialog
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.components.ZeroAllowedAppsWarningDialog
import com.example.ui.components.longPressSelectAndReorder
import com.example.ui.components.rememberReorderableSelectionState
import com.example.ui.components.resolveCardTagColor
import com.example.ui.components.resolveCardTagIcon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private sealed interface PendingFirstScheduleAction {
  data class Save(val schedule: ScheduleEntity) : PendingFirstScheduleAction
  data class Enable(val id: Long) : PendingFirstScheduleAction
}

private sealed interface SchedulePasswordGate {
  val isAccountability: Boolean

  data class ToggleOff(
    val schedule: ScheduleEntity,
    override val isAccountability: Boolean,
    val protectedBySchedule: Boolean,
  ) : SchedulePasswordGate

  data class SaveEdit(
    val updated: ScheduleEntity,
    override val isAccountability: Boolean,
    val protectedBySchedule: Boolean,
  ) : SchedulePasswordGate

  data class DeleteSchedule(
    val schedule: ScheduleEntity,
    override val isAccountability: Boolean,
  ) : SchedulePasswordGate

  data class DeleteMultipleSchedules(
    val scheduleIds: List<Long>,
    val protectedCount: Int,
    val activeSkippedCount: Int,
    override val isAccountability: Boolean = true,
  ) : SchedulePasswordGate

  data class UpdateList(
    val listId: Long,
    val name: String,
    val isBlocklistMode: Boolean,
    val packages: Set<String>,
    val setAsDefault: Boolean,
    override val isAccountability: Boolean,
    val protectedBySchedule: Boolean,
    val extendedResult: AppListEditorResult? = null,
  ) : SchedulePasswordGate

  data class DeactivateAll(override val isAccountability: Boolean) : SchedulePasswordGate

  data class VacationPause(
    val hours: Int,
    override val isAccountability: Boolean = true,
  ) : SchedulePasswordGate

  data class SkipNext(
    val schedule: ScheduleEntity,
    override val isAccountability: Boolean = true,
  ) : SchedulePasswordGate
}

private enum class ScheduleFilterChip(val label: String) {
  ALL("All"),
  ACTIVE("Active"),
  RECURRING("Recurring"),
  ONE_TIME("One-Time"),
}

private data class ResolvedScheduleListInfo(
  val list: AppListEntity?,
  val listMode: AppListMode,
  val isBlocklistMode: Boolean,
  val appCount: Int,
  val isUsingDefaultFallback: Boolean,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchedulesScreen(
  uiState: VaultLockUiState,
  onSaveSchedule: (ScheduleEntity, Boolean) -> Unit,
  onToggleSchedule: (Long, Boolean) -> Unit,
  onDeleteSchedule: (Long) -> Unit,
  onVerifyAndToggleSchedule: (ScheduleEntity, Boolean, String?, (String?) -> Unit) -> Unit,
  onVerifyAndSaveSchedule: (ScheduleEntity, String?, Boolean, (String?) -> Unit) -> Unit,
  onVerifyAndDeleteSchedule: (ScheduleEntity, String?, (String?) -> Unit) -> Unit,
  onVerifyAndDeactivateAll: (String?, (String?) -> Unit) -> Unit,
  onCreateAppList: (String, Boolean, Set<String>, Boolean, (Long) -> Unit) -> Unit,
  onVerifyAndUpdateAppList: (
    Long,
    String,
    Boolean,
    Set<String>,
    Boolean?,
    String?,
    (String?) -> Unit,
  ) -> Unit,
  onMarkFirstLockConfirmed: () -> Unit,
  onSetWarnZeroAllowedApps: (Boolean) -> Unit,
  onOpenSetup: () -> Unit,
  onOpenAdvancedSettings: () -> Unit,
  onOpenDrawerOrganizer: (Long) -> Unit = {},
  onReorderSchedules: (List<Long>) -> Unit = {},
  onVerifyAndDeleteSchedules: (Collection<Long>, String?, (String?) -> Unit) -> Unit = { _, _, cb ->
    cb(null)
  },
  onDraggingChanged: (Boolean) -> Unit = {},
  onDuplicateSchedule: (Long) -> Unit = {},
  onSkipNextOccurrence: (Long) -> Unit = {},
  onClearScheduleSkip: (Long) -> Unit = {},
  onBulkSetSchedulesEnabled: (Collection<Long>, Boolean) -> Unit = { _, _ -> },
  onSetVacationPauseHours: (Int) -> Unit = {},
  onOpenContextTriggers: () -> Unit = {},
  onCreateAppListExtended: ((AppListEditorResult, (Long) -> Unit) -> Unit)? = null,
  onVerifyAndUpdateAppListExtended: ((Long, AppListEditorResult, String?, (String?) -> Unit) -> Unit)? = null,
  onVerifyPartnerToken: ((String, Boolean, (String?, String?) -> Unit) -> Unit)? = null,
  onVerifyAccountabilityPassword: ((String, (String?) -> Unit) -> Unit)? = null,
  scrollResetToken: Int = 0,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val is24Hour = resolveIs24Hour(context, uiState.preferences.timeFormatPreference)
  var editingSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }
  var showEditor by remember { mutableStateOf(false) }
  var showEnableMultiDayDialog by remember { mutableStateOf(false) }
  var activeScheduleBlockedDelete by remember { mutableStateOf<ScheduleEntity?>(null) }
  var pendingDeleteSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }
  var pendingBatchDeleteIds by remember { mutableStateOf<List<Long>?>(null) }

  val hasPassword = uiState.preferences.hasDeactivationPassword
  val requiresPasswordForActiveSchedule =
    hasPassword && uiState.preferences.requirePasswordToDisableActiveSchedule
  var passwordGate by remember { mutableStateOf<SchedulePasswordGate?>(null) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }
  var pendingFirstLockAction by remember { mutableStateOf<PendingFirstScheduleAction?>(null) }
  var pendingZeroWarningAction by remember { mutableStateOf<PendingFirstScheduleAction?>(null) }

  var showSearchBar by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedFilter by rememberSaveable { mutableStateOf(ScheduleFilterChip.ALL) }
  var showTimeline by rememberSaveable { mutableStateOf(false) }
  var showVacationPauseDialog by remember { mutableStateOf(false) }

  val scheduleListState = rememberLazyListState()
  val scheduleScope = rememberCoroutineScope()
  val isFiltered = searchQuery.isNotBlank() || selectedFilter != ScheduleFilterChip.ALL
  val sourceScheduleIds = remember(uiState.schedules) { uiState.schedules.map { it.id } }
  val selectionState =
    rememberReorderableSelectionState(
      sourceIds = sourceScheduleIds,
      lazyListState = scheduleListState,
      onDraggingChanged = onDraggingChanged,
    )
  val orderedSchedules by
    remember(uiState.schedules) {
      derivedStateOf { selectionState.orderedItems(uiState.schedules) { it.id } }
    }
  val displayedSchedules by
    remember(orderedSchedules, searchQuery, selectedFilter, uiState.activeScheduleIds, uiState.appLists) {
      derivedStateOf {
        val q = searchQuery.trim().lowercase()
        val listsById = uiState.appLists.associateBy { it.id }
        orderedSchedules.filter { sched ->
          val matchesChip =
            when (selectedFilter) {
              ScheduleFilterChip.ALL -> true
              ScheduleFilterChip.ACTIVE -> uiState.activeScheduleIds.contains(sched.id)
              ScheduleFilterChip.RECURRING -> !sched.isOneTime
              ScheduleFilterChip.ONE_TIME -> sched.isOneTime
            }
          val listName = sched.appListId?.let { listsById[it]?.name.orEmpty() }.orEmpty()
          val matchesSearch =
            q.isEmpty() ||
              sched.label.lowercase().contains(q) ||
              listName.lowercase().contains(q)
          matchesChip && matchesSearch
        }
      }
    }
  val overlapNamesById =
    remember(uiState.schedules) { LockEvaluator.findOverlappingSchedulePairs(uiState.schedules) }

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
          onClick = {
            val defaultLabel =
              LockEvaluator.resolveUniqueScheduleName(
                rawName = "Schedule",
                existingSchedules = uiState.schedules,
              )
            editingSchedule =
              ScheduleEntity(
                label = defaultLabel,
                daysMask = Weekday.ALL_DAYS_MASK,
                startMinutes = 22 * 60,
                endMinutes = 7 * 60,
                enabled = true,
                lockAtStart = true,
                reminderMinutesBefore = 0,
                useCustomAllowlist = false,
                isBlocklistMode = uiState.defaultAppList?.isBlocklistMode ?: false,
                appListId = null,
              )
            showEditor = true
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("add_schedule_fab"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = "Add schedule")
        }
      }
    },
  ) { innerPadding ->
    var lastAppliedResetToken by rememberSaveable { mutableIntStateOf(scrollResetToken) }

    LaunchedEffect(scrollResetToken) {
      if (scrollResetToken != lastAppliedResetToken) {
        lastAppliedResetToken = scrollResetToken
        selectionState.clearSelection()
        if (
          scheduleListState.firstVisibleItemIndex != 0 ||
            scheduleListState.firstVisibleItemScrollOffset != 0
        ) {
          scheduleListState.scrollToItem(0)
        }
      }
    }
    val showBackToTop by remember(uiState.schedules.size) {
      derivedStateOf {
        uiState.schedules.size >= 5 &&
          (scheduleListState.firstVisibleItemIndex >= 2 ||
            (scheduleListState.firstVisibleItemIndex >= 1 &&
              scheduleListState.firstVisibleItemScrollOffset > 220))
      }
    }

    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      ContextualSelectionBar(
        visible = selectionState.isSelectionMode,
        selectedCount = selectionState.selectedCount,
        totalCount = uiState.schedules.size,
        tagPrefix = "schedules",
        onClearSelection = { selectionState.clearSelection() },
        onToggleSelectAll = {
          if (selectionState.selectedCount >= uiState.schedules.size) {
            selectionState.clearSelection()
          } else {
            selectionState.selectAll(sourceScheduleIds)
          }
        },
        extraActions = {
          IconButton(
            onClick = {
              val ids = selectionState.selectedIds.toList()
              if (ids.isNotEmpty()) {
                onBulkSetSchedulesEnabled(ids, true)
                selectionState.clearSelection()
              }
            },
            enabled = selectionState.selectedCount > 0,
            modifier = Modifier.testTag("schedules_bulk_enable_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = "Enable selected schedules",
              tint = MaterialTheme.colorScheme.secondary,
            )
          }
          IconButton(
            onClick = {
              val ids = selectionState.selectedIds.toList()
              if (ids.isNotEmpty()) {
                onBulkSetSchedulesEnabled(ids, false)
                selectionState.clearSelection()
              }
            },
            enabled = selectionState.selectedCount > 0,
            modifier = Modifier.testTag("schedules_bulk_disable_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Block,
              contentDescription = "Disable selected schedules",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
          state = scheduleListState,
          userScrollEnabled = !selectionState.isDragging,
          modifier =
            Modifier.widthIn(max = 600.dp)
              .fillMaxSize()
              .longPressSelectAndReorder(
                lazyListState = scheduleListState,
                state = selectionState,
                sourceIds = if (isFiltered) emptyList() else sourceScheduleIds,
                onCommitReorder = onReorderSchedules,
              ),
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(if (uiState.preferences.cardDensityCompact) 8.dp else 12.dp),
        ) {
          item(contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Schedules",
                  style = MaterialTheme.typography.displaySmall,
                  color = MaterialTheme.colorScheme.onBackground,
                  modifier = Modifier.weight(1f),
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  IconButton(
                    onClick = { showTimeline = !showTimeline },
                    modifier = Modifier.testTag("toggle_schedule_timeline_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.ViewTimeline,
                      contentDescription =
                        if (showTimeline) "Hide weekly timeline" else "Show weekly timeline",
                      tint =
                        if (showTimeline) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(
                    onClick = { showVacationPauseDialog = true },
                    modifier = Modifier.testTag("schedules_vacation_pause_button"),
                  ) {
                    val paused = uiState.preferences.vacationPauseUntilMillis > System.currentTimeMillis()
                    Icon(
                      imageVector = Icons.Filled.PauseCircleOutline,
                      contentDescription = "Vacation pause",
                      tint =
                        if (paused) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(
                    onClick = { showSearchBar = !showSearchBar },
                    modifier = Modifier.testTag("schedules_search_toggle_button"),
                  ) {
                    Icon(
                      imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                      contentDescription = if (showSearchBar) "Close search" else "Search schedules",
                      tint =
                        if (showSearchBar || isFiltered) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
              Text(
                text =
                  "Recurring or one-time focus windows evaluated live. Attach any Allowlist, Blocklist, or Pause-to-Open list.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (uiState.schedules.isNotEmpty() && !selectionState.isSelectionMode && !isFiltered) {
                Text(
                  text =
                    if (uiState.schedules.size >= 2) {
                      "Hold a schedule to select multiple or drag it to reorder."
                    } else {
                      "Hold a schedule to select for batch actions."
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
              }
              if (showSearchBar || isFiltered) {
                OutlinedTextField(
                  value = searchQuery,
                  onValueChange = { searchQuery = it },
                  placeholder = { Text("Search schedules or lists…") },
                  leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                  trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                      IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                      }
                    }
                  },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("schedules_search_input"),
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  for (chip in ScheduleFilterChip.entries) {
                    FilterChip(
                      selected = selectedFilter == chip,
                      onClick = { selectedFilter = chip },
                      label = { SingleLineFitText(chip.label) },
                    )
                  }
                  FilterChip(
                    selected = false,
                    onClick = onOpenContextTriggers,
                    leadingIcon = {
                      Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    },
                    label = { SingleLineFitText("Auto Triggers") },
                  )
                }
              }
            }
          }

          if (showTimeline) {
            item(contentType = "weekly_timeline") {
              WeeklyScheduleTimelineCard(
                schedules = uiState.schedules,
                is24Hour = is24Hour,
                onHide = { showTimeline = false },
              )
            }
          }

          val pauseUntil = uiState.preferences.vacationPauseUntilMillis
          if (pauseUntil > System.currentTimeMillis()) {
            item(contentType = "vacation_pause_banner") {
              val fmt =
                remember(is24Hour) {
                  SimpleDateFormat(if (is24Hour) "EEE MMM d, HH:mm" else "EEE MMM d, h:mm a", Locale.getDefault())
                }
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().testTag("vacation_pause_banner"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                      text = "Schedules Paused",
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Text(
                      text = "Auto-resumes ${fmt.format(Date(pauseUntil))}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f),
                    )
                  }
                  Button(
                    onClick = { onSetVacationPauseHours(0) },
                    modifier = Modifier.testTag("resume_vacation_pause_button"),
                  ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Resume")
                  }
                }
              }
            }
          }

          if (!uiState.systemStatus.canEnforceLock) {
            item(contentType = "setup_required_banner") {
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Text(
                    text = "Setup Required Before Schedules Lock",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                  Text(
                    text =
                      "Enable the required Accessibility Service in Setup so your active schedules can enforce locks.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f),
                  )
                  Button(
                    onClick = onOpenSetup,
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                      ),
                    shape = RoundedCornerShape(12.dp),
                    modifier =
                      Modifier.fillMaxWidth().testTag("schedules_complete_setup_button"),
                  ) {
                    Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    SingleLineFitText(text = "Complete Setup Settings")
                  }
                }
              }
            }
          }

          if (!uiState.systemStatus.canScheduleExactAlarms &&
            uiState.schedules.any { it.enabled && it.reminderMinutesBefore > 0 }
          ) {
            item(contentType = "exact_alarm_reminder_banner") {
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("exact_alarm_reminder_banner"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Alarm,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.secondary,
                    )
                    Column {
                      Text(
                        text = "Reminders may arrive early",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                      )
                      Text(
                        text =
                          "Grant Exact Alarms permission in Setup so pre-lock reminders fire at the exact minute instead of several minutes early.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f),
                      )
                    }
                  }
                  TextButton(onClick = onOpenSetup) {
                    Text("Setup")
                  }
                }
              }
            }
          }

          val deactivateBannerKind =
            if (uiState.activeLockState.isAnyLockActive) {
              AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
                prefs = uiState.preferences,
                schedules = uiState.schedules,
                activeScheduleIds = uiState.activeScheduleIds,
              )
            } else {
              RequiredPasswordKind.NONE
            }
          if (deactivateBannerKind != RequiredPasswordKind.NONE) {
            val isAccDeactivate = deactivateBannerKind == RequiredPasswordKind.ACCOUNTABILITY
            item(contentType = "deactivate_banner") {
              OutlinedButton(
                onClick = {
                  passwordError = null
                  passwordGate = SchedulePasswordGate.DeactivateAll(isAccDeactivate)
                },
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                  ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier.fillMaxWidth().height(48.dp).testTag("schedules_deactivate_all_button"),
              ) {
                Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                SingleLineFitText(
                  text =
                    if (isAccDeactivate) "Deactivate Active Locks (Accountability)"
                    else "Deactivate Active Locks (Password)"
                )
              }
            }
          }

          if (uiState.schedules.isEmpty()) {
            item(contentType = "empty") {
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                  )
                  Text(
                    text = "No schedules yet",
                    style = MaterialTheme.typography.titleLarge,
                  )
                  Text(
                    text =
                      "Tap + to add a daily bedtime lock, deep work block, or focus window with an allowlist or blocklist.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else if (displayedSchedules.isEmpty()) {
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
                  Text("No matching schedules", style = MaterialTheme.typography.titleMedium)
                  TextButton(
                    onClick = {
                      searchQuery = ""
                      selectedFilter = ScheduleFilterChip.ALL
                    }
                  ) {
                    Text("Clear filters")
                  }
                }
              }
            }
          } else {
          items(
            items = displayedSchedules,
            key = { it.id },
            contentType = { "schedule_card" },
          ) { schedule ->
            val isMultiDayDisabled =
              schedule.isMultiDay && !uiState.preferences.allowExtendedLockDuration
            val isActiveNow =
              !isMultiDayDisabled && uiState.activeScheduleIds.contains(schedule.id)
            val resolvedInfo =
              remember(
                schedule,
                uiState.appLists,
                uiState.defaultAppList,
                uiState.allowedPackagesByScope,
                uiState.preferences.separateAllowlists,
                uiState.scheduledBlockedPackages,
                uiState.lockNowBlockedPackages,
                uiState.scheduledAllowedPackages,
                uiState.lockNowAllowedPackages,
              ) {
                resolveScheduleListInfo(schedule, uiState)
              }
            val isAccountabilityProtected =
              remember(uiState.preferences, schedule) {
                AccountabilityLockPolicy.isScheduleProtected(uiState.preferences, schedule)
              }
            val isDraggingCard = selectionState.draggingId == schedule.id
            val isArmedCard = selectionState.armedId == schedule.id
            val isSelectedCard = selectionState.isSelected(schedule.id)
            val dragScale =
              when {
                isDraggingCard -> 1.02f
                isArmedCard -> 1.01f
                else -> 1f
              }
            val dragElevation =
              when {
                isDraggingCard -> 10.dp
                isArmedCard -> 4.dp
                else -> 0.dp
              }
            ScheduleCard(
              schedule = schedule,
              isActiveNow = isActiveNow,
              isMultiDayDisabled = isMultiDayDisabled,
              isAccountabilityProtected = isAccountabilityProtected,
              resolvedListInfo = resolvedInfo,
              is24Hour = is24Hour,
              compactDensity = uiState.preferences.cardDensityCompact,
              overlappingNames = overlapNamesById[schedule.id].orEmpty(),
              allowlistDefaultAction = uiState.preferences.allowlistEnforcementAction,
              isSelectionMode = selectionState.isSelectionMode,
              isSelected = isSelectedCard,
              isDragging = isDraggingCard,
              isArmed = isArmedCard,
              canReorder = !isFiltered && uiState.schedules.size >= 2,
              shadowElevation = dragElevation,
              onDuplicate = { onDuplicateSchedule(schedule.id) },
              onSkipNext = {
                val requiresAccForSkip =
                  AccountabilityLockPolicy.isAccountabilityActive(uiState.preferences) &&
                    (uiState.preferences.appAccountabilityLockEnabled || isAccountabilityProtected)
                if (requiresAccForSkip) {
                  passwordError = null
                  passwordGate = SchedulePasswordGate.SkipNext(schedule = schedule)
                } else {
                  onSkipNextOccurrence(schedule.id)
                }
              },
              onClearSkip = { onClearScheduleSkip(schedule.id) },
              onClick = {
                if (selectionState.isSelectionMode) {
                  selectionState.toggleSelection(schedule.id)
                } else if (isMultiDayDisabled) {
                  showEnableMultiDayDialog = true
                } else {
                  editingSchedule = schedule
                  showEditor = true
                }
              },
              onToggle = { enabled ->
                if (selectionState.isSelectionMode) {
                  selectionState.toggleSelection(schedule.id)
                } else if (isMultiDayDisabled) {
                  showEnableMultiDayDialog = true
                } else {
                  val toggleKind =
                    AccountabilityLockPolicy.requiredPasswordForScheduleToggle(
                      prefs = uiState.preferences,
                      schedule = schedule,
                      newEnabled = enabled,
                      isCurrentlyActive = isActiveNow,
                    )
                  when {
                    toggleKind != RequiredPasswordKind.NONE -> {
                      passwordError = null
                      passwordGate =
                        SchedulePasswordGate.ToggleOff(
                          schedule = schedule,
                          isAccountability = toggleKind == RequiredPasswordKind.ACCOUNTABILITY,
                          protectedBySchedule = isAccountabilityProtected,
                        )
                    }
                    enabled &&
                      uiState.preferences.warnZeroAllowedApps &&
                      resolvedInfo.appCount == 0 -> {
                      pendingZeroWarningAction = PendingFirstScheduleAction.Enable(schedule.id)
                    }
                    enabled && !uiState.preferences.hasConfirmedFirstLockWarning -> {
                      pendingFirstLockAction = PendingFirstScheduleAction.Enable(schedule.id)
                    }
                    else -> {
                      onToggleSchedule(schedule.id, enabled)
                    }
                  }
                }
              },
              onDelete = {
                if (selectionState.isSelectionMode) {
                  selectionState.toggleSelection(schedule.id)
                } else if (isActiveNow) {
                  activeScheduleBlockedDelete = schedule
                } else {
                  pendingDeleteSchedule = schedule
                }
              },
              modifier =
                (if (selectionState.draggingId != null && !isDraggingCard) Modifier.animateItem() else Modifier)
                  .zIndex(if (isDraggingCard) 1f else 0f)
                  .graphicsLayer {
                    translationY = if (isDraggingCard) selectionState.dragOffsetY else 0f
                    scaleX = dragScale
                    scaleY = dragScale
                  },
            )
          }
        }

        item(contentType = "spacer") { Spacer(Modifier.height(72.dp)) }
      }

      BackToTopButton(
        visible = showBackToTop && !selectionState.isDragging,
        onClick = { scheduleScope.launch { scheduleListState.animateScrollToItem(0) } },
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
      )
      }
    }
  }

  if (showEnableMultiDayDialog) {
    AlertDialog(
      onDismissRequest = { showEnableMultiDayDialog = false },
      modifier = Modifier.testTag("enable_multiday_locks_dialog"),
      title = { Text("Enable multi-day locks") },
      text = {
        Text(
          "This schedule spans more than 24 hours. Multi-day locks are currently turned off in Advanced Settings, so this schedule is paused and grayed out.\n\nTurn on \"Allow multi-day locks (over 24 hours)\" to re-enable it."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showEnableMultiDayDialog = false
            onOpenAdvancedSettings()
          },
          modifier = Modifier.testTag("enable_multiday_open_settings_button"),
        ) {
          Text("Open Settings")
        }
      },
      dismissButton = {
        TextButton(onClick = { showEnableMultiDayDialog = false }) { Text("Cancel") }
      },
    )
  }

  val blockedDeleteTarget = activeScheduleBlockedDelete
  if (blockedDeleteTarget != null) {
    AlertDialog(
      onDismissRequest = { activeScheduleBlockedDelete = null },
      modifier = Modifier.testTag("cannot_delete_active_schedule_dialog"),
      title = { Text("Active Schedule Locked") },
      text = {
        Text(
          "\"${blockedDeleteTarget.label.ifBlank { "Schedule" }}\" is currently active and cannot be deleted while running.\n\nTurn the schedule off first, then delete it."
        )
      },
      confirmButton = {
        Button(onClick = { activeScheduleBlockedDelete = null }) {
          Text("OK")
        }
      },
    )
  }

  val deleteTarget = pendingDeleteSchedule
  if (deleteTarget != null) {
    val scheduleName = deleteTarget.label.ifBlank { "Schedule" }
    val windowLabel =
      "${formatMinutesAsTime(deleteTarget.startMinutes, is24Hour)} → ${formatMinutesAsTime(deleteTarget.endMinutes, is24Hour)}"
    val summaryDetail =
      if (deleteTarget.isMultiDay) {
        "$windowLabel • ${formatDurationCompact(LockEvaluator.totalDurationMinutes(deleteTarget))}"
      } else {
        windowLabel
      }
    AlertDialog(
      onDismissRequest = { pendingDeleteSchedule = null },
      modifier = Modifier.testTag("confirm_delete_schedule_dialog"),
      icon = {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
      },
      title = { Text("Delete \"$scheduleName\"?") },
      text = {
        val requiresAccDelete =
          AccountabilityLockPolicy.requiredPasswordForScheduleDelete(
            uiState.preferences,
            deleteTarget,
          ) == RequiredPasswordKind.ACCOUNTABILITY
        Text(
          if (requiresAccDelete) {
            "This will permanently delete \"$scheduleName\" ($summaryDetail) and cancel any upcoming alarms for it. Your Accountability Password will be required."
          } else {
            "This will permanently delete \"$scheduleName\" ($summaryDetail) and cancel any upcoming alarms for it."
          }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            pendingDeleteSchedule = null
            val isTargetMultiDayDisabled =
              deleteTarget.isMultiDay && !uiState.preferences.allowExtendedLockDuration
            val becameActive =
              !isTargetMultiDayDisabled && uiState.activeScheduleIds.contains(deleteTarget.id)
            val deleteKind =
              AccountabilityLockPolicy.requiredPasswordForScheduleDelete(
                uiState.preferences,
                deleteTarget,
              )
            when {
              becameActive -> activeScheduleBlockedDelete = deleteTarget
              deleteKind != RequiredPasswordKind.NONE -> {
                passwordError = null
                passwordGate =
                  SchedulePasswordGate.DeleteSchedule(
                    schedule = deleteTarget,
                    isAccountability = deleteKind == RequiredPasswordKind.ACCOUNTABILITY,
                  )
              }
              else -> onDeleteSchedule(deleteTarget.id)
            }
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("confirm_delete_schedule_button"),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingDeleteSchedule = null },
          modifier = Modifier.testTag("cancel_delete_schedule_button"),
        ) {
          Text("Cancel")
        }
      },
    )
  }

  val batchDeleteTargetIds = pendingBatchDeleteIds
  if (batchDeleteTargetIds != null) {
    val selectedSchedules =
      uiState.schedules.filter { it.id in batchDeleteTargetIds }
    val (activeSelected, deletableSelected) =
      selectedSchedules.partition { s ->
        val multiDayOff = s.isMultiDay && !uiState.preferences.allowExtendedLockDuration
        !multiDayOff && uiState.activeScheduleIds.contains(s.id)
      }
    val protectedCount =
      deletableSelected.count {
        AccountabilityLockPolicy.requiredPasswordForScheduleDelete(uiState.preferences, it) ==
          RequiredPasswordKind.ACCOUNTABILITY
      }
    if (deletableSelected.isEmpty()) {
      AlertDialog(
        onDismissRequest = { pendingBatchDeleteIds = null },
        modifier = Modifier.testTag("cannot_batch_delete_active_schedules_dialog"),
        title = { Text("Active Schedules Locked") },
        text = {
          Text(
            if (activeSelected.size == 1) {
              "The selected schedule is currently active and cannot be deleted while running. Turn it off first."
            } else {
              "All ${activeSelected.size} selected schedules are currently active and cannot be deleted while running. Turn them off first."
            }
          )
        },
        confirmButton = {
          Button(onClick = { pendingBatchDeleteIds = null }) { Text("OK") }
        },
      )
    } else {
      val previewNames =
        deletableSelected.take(4).joinToString(", ") { "\"${it.label.ifBlank { "Schedule" }}\"" }
      val extraSuffix =
        if (deletableSelected.size > 4) ", +${deletableSelected.size - 4} more" else ""
      AlertDialog(
        onDismissRequest = { pendingBatchDeleteIds = null },
        modifier = Modifier.testTag("confirm_batch_delete_schedules_dialog"),
        icon = {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
          )
        },
        title = {
          Text(
            if (deletableSelected.size == 1) "Delete 1 schedule?"
            else "Delete ${deletableSelected.size} schedules?"
          )
        },
        text = {
          Text(
            buildString {
              append("This will permanently delete $previewNames$extraSuffix and cancel any upcoming alarms.")
              if (activeSelected.isNotEmpty()) {
                append(
                  "\n\n${activeSelected.size} currently active ${if (activeSelected.size == 1) "schedule" else "schedules"} will be skipped until turned off."
                )
              }
              if (protectedCount > 0) {
                append(
                  "\n\nYour Accountability Password will be required once because $protectedCount selected ${if (protectedCount == 1) "schedule is" else "schedules are"} protected."
                )
              }
            }
          )
        },
        confirmButton = {
          Button(
            onClick = {
              val idsToDelete = deletableSelected.map { it.id }
              pendingBatchDeleteIds = null
              if (protectedCount > 0) {
                passwordError = null
                passwordGate =
                  SchedulePasswordGate.DeleteMultipleSchedules(
                    scheduleIds = idsToDelete,
                    protectedCount = protectedCount,
                    activeSkippedCount = activeSelected.size,
                    isAccountability = true,
                  )
              } else {
                onVerifyAndDeleteSchedules(idsToDelete, null) { err ->
                  if (err == null) selectionState.clearSelection()
                }
              }
            },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
            modifier = Modifier.testTag("confirm_batch_delete_schedules_button"),
          ) {
            Text(
              if (deletableSelected.size == 1) "Delete 1"
              else "Delete ${deletableSelected.size}"
            )
          }
        },
        dismissButton = {
          TextButton(onClick = { pendingBatchDeleteIds = null }) { Text("Cancel") }
        },
      )
    }
  }

  if (showEditor && editingSchedule != null) {
    val currentInitial = editingSchedule!!
    val isEditingActive =
      currentInitial.id != 0L && uiState.activeScheduleIds.contains(currentInitial.id)
    val editKind =
      AccountabilityLockPolicy.requiredPasswordForScheduleEdit(
        prefs = uiState.preferences,
        existingSchedule = currentInitial.takeIf { it.id != 0L },
        isCurrentlyActive = isEditingActive,
      )
    val isProtectedExisting =
      currentInitial.id != 0L &&
        AccountabilityLockPolicy.isScheduleProtected(uiState.preferences, currentInitial)
    val showAccountabilityOption =
      AccountabilityLockPolicy.isScheduleLockActive(uiState.preferences)

    ScheduleEditorDialog(
      initial = currentInitial,
      appLists = uiState.appLists,
      defaultAppList = uiState.defaultAppList,
      allowedPackagesByScope = uiState.allowedPackagesByScope,
      installedApps = uiState.installedApps,
      alwaysAllowedPackages = uiState.alwaysAllowedPackages,
      guardAndroidSettings = uiState.preferences.guardAndroidSettings,
      activeEnforcingListId =
        if (uiState.activeLockState.isAnyLockActive) uiState.activeLockState.activeListId else null,
      hasDeactivationPassword = hasPassword,
      notificationsGranted = uiState.systemStatus.isNotificationsGranted,
      usageMillisByPackage = uiState.appUsageMillisByPackage,
      drawerAppConfigs = uiState.drawerAppConfigs,
      hasUsageAccess = uiState.systemStatus.isUsageAccessGranted,
      allowExtendedLockDuration = uiState.preferences.allowExtendedLockDuration,
      dailyLaunchLimitsFeatureEnabled = uiState.preferences.dailyLaunchLimitsFeatureEnabled,
      dailyBudgetResetHour = uiState.preferences.dailyBudgetResetHour,
      defaultAllowlistAction = uiState.preferences.allowlistEnforcementAction,
      is24Hour = is24Hour,
      requiresPasswordToSave = editKind != RequiredPasswordKind.NONE,
      savePasswordNotice =
        when {
          isProtectedExisting ->
            "Protected by Accountability Lock — saving edits requires your Accountability Password."
          editKind == RequiredPasswordKind.ACCOUNTABILITY ->
            "This schedule is currently active — saving edits requires your Accountability Password."
          editKind == RequiredPasswordKind.DEACTIVATION ->
            "This schedule is currently active — saving edits will require your deactivation password."
          else -> null
        },
      showAccountabilityLockOption = showAccountabilityOption,
      blockDeactivationForSchedules = uiState.preferences.blockDeactivationPasswordForSchedules,
      onCheckListRequiresPassword = { listId ->
        AccountabilityLockPolicy.requiredPasswordForAppListMutation(
          prefs = uiState.preferences,
          listId = listId,
          schedules = uiState.schedules,
          activeState = uiState.activeLockState,
          activeScheduleIds = uiState.activeScheduleIds,
        ) != RequiredPasswordKind.NONE
      },
      onOpenSettings = onOpenAdvancedSettings,
      onOpenDrawerOrganizer = { listId ->
        showEditor = false
        onOpenDrawerOrganizer(listId)
      },
      onCreateAppList = onCreateAppList,
      onCreateAppListExtended = onCreateAppListExtended,
      onRequestListUpdate = { listId, name, isBlocklistMode, packages, setAsDefault, _, ext ->
        val listKind =
          AccountabilityLockPolicy.requiredPasswordForAppListMutation(
            prefs = uiState.preferences,
            listId = listId,
            schedules = uiState.schedules,
            activeState = uiState.activeLockState,
            activeScheduleIds = uiState.activeScheduleIds,
          )
        val defaultChangeKind =
          if (setAsDefault != (uiState.defaultAppList?.id == listId)) {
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
            listKind == RequiredPasswordKind.ACCOUNTABILITY ||
              defaultChangeKind == RequiredPasswordKind.ACCOUNTABILITY ->
              RequiredPasswordKind.ACCOUNTABILITY
            listKind == RequiredPasswordKind.DEACTIVATION ||
              defaultChangeKind == RequiredPasswordKind.DEACTIVATION ->
              RequiredPasswordKind.DEACTIVATION
            else -> RequiredPasswordKind.NONE
          }
        if (effectiveKind != RequiredPasswordKind.NONE) {
          passwordError = null
          passwordGate =
            SchedulePasswordGate.UpdateList(
              listId = listId,
              name = name,
              isBlocklistMode = isBlocklistMode,
              packages = packages,
              setAsDefault = setAsDefault,
              isAccountability = effectiveKind == RequiredPasswordKind.ACCOUNTABILITY,
              protectedBySchedule =
                AccountabilityLockPolicy.isAppListProtectedBySchedule(
                  prefs = uiState.preferences,
                  listId = listId,
                  schedules = uiState.schedules,
                ) || defaultChangeKind == RequiredPasswordKind.ACCOUNTABILITY,
              extendedResult = ext,
            )
        } else if (ext != null && onVerifyAndUpdateAppListExtended != null) {
          onVerifyAndUpdateAppListExtended(listId, ext, null) {}
        } else {
          onVerifyAndUpdateAppList(
            listId,
            name,
            isBlocklistMode,
            packages,
            setAsDefault,
            null,
          ) {}
        }
      },
      onDismiss = { showEditor = false },
      onSave = { updated ->
        val resolvedInfo = resolveScheduleListInfo(updated, uiState)
        if (editKind != RequiredPasswordKind.NONE) {
          showEditor = false
          passwordError = null
          passwordGate =
            SchedulePasswordGate.SaveEdit(
              updated = updated,
              isAccountability = editKind == RequiredPasswordKind.ACCOUNTABILITY,
              protectedBySchedule = isProtectedExisting,
            )
        } else if (updated.enabled &&
          uiState.preferences.warnZeroAllowedApps &&
          resolvedInfo.appCount == 0
        ) {
          showEditor = false
          pendingZeroWarningAction = PendingFirstScheduleAction.Save(updated)
        } else if (updated.enabled && !uiState.preferences.hasConfirmedFirstLockWarning) {
          showEditor = false
          pendingFirstLockAction = PendingFirstScheduleAction.Save(updated)
        } else {
          onSaveSchedule(updated, false)
          showEditor = false
        }
      },
    )
  }

  if (showVacationPauseDialog) {
    val requiresAccForPause = AccountabilityLockPolicy.isAccountabilityActive(uiState.preferences)
    VacationPauseDialog(
      currentPauseUntilMillis = uiState.preferences.vacationPauseUntilMillis,
      requiresAccountabilityPassword = requiresAccForPause,
      is24Hour = is24Hour,
      onSelectHours = { hrs ->
        showVacationPauseDialog = false
        if (hrs > 0 && requiresAccForPause) {
          passwordError = null
          passwordGate = SchedulePasswordGate.VacationPause(hours = hrs)
        } else {
          onSetVacationPauseHours(hrs)
        }
      },
      onDismiss = { showVacationPauseDialog = false },
    )
  }

  val gate = passwordGate
  if (gate != null) {
    val isAcc = gate.isAccountability
    val pwdPhrase = if (isAcc) "Accountability Password" else "deactivation password"
    val (title, subtitle, confirmLabel) =
      when (gate) {
        is SchedulePasswordGate.ToggleOff ->
          Triple(
            if (gate.protectedBySchedule) "Turn Off Protected Schedule"
            else "Turn Off Active Schedule",
            if (gate.protectedBySchedule) {
              "\"${gate.schedule.label.ifBlank { "Schedule" }}\" is protected by Accountability Lock. Enter your Accountability Password to turn it off."
            } else {
              "\"${gate.schedule.label.ifBlank { "Schedule" }}\" is currently active. Enter your $pwdPhrase to turn it off."
            },
            "Turn Off",
          )
        is SchedulePasswordGate.SaveEdit ->
          Triple(
            if (gate.protectedBySchedule) "Modify Protected Schedule"
            else "Modify Active Schedule",
            if (gate.protectedBySchedule) {
              "\"${gate.updated.label.ifBlank { "Schedule" }}\" is protected by Accountability Lock. Enter your Accountability Password to save changes."
            } else {
              "\"${gate.updated.label.ifBlank { "Schedule" }}\" is currently active. Enter your $pwdPhrase to save changes."
            },
            "Save Changes",
          )
        is SchedulePasswordGate.DeleteSchedule ->
          Triple(
            "Delete Protected Schedule",
            "\"${gate.schedule.label.ifBlank { "Schedule" }}\" is protected by Accountability Lock. Enter your Accountability Password to permanently delete it.",
            "Delete Schedule",
          )
        is SchedulePasswordGate.DeleteMultipleSchedules ->
          Triple(
            "Delete Protected Schedules",
            buildString {
              append(
                "${gate.protectedCount} of ${gate.scheduleIds.size} selected ${if (gate.scheduleIds.size == 1) "schedule is" else "schedules are"} protected by Accountability Lock. Enter your Accountability Password once to delete them."
              )
              if (gate.activeSkippedCount > 0) {
                append(
                  " (${gate.activeSkippedCount} active ${if (gate.activeSkippedCount == 1) "schedule" else "schedules"} will be skipped.)"
                )
              }
            },
            "Delete ${gate.scheduleIds.size}",
          )
        is SchedulePasswordGate.UpdateList ->
          Triple(
            if (gate.protectedBySchedule) "Modify Protected List" else "Modify Active List",
            if (gate.protectedBySchedule) {
              "\"${gate.name}\" is used by an enabled Accountability Lock schedule. Enter your Accountability Password to save changes."
            } else {
              "\"${gate.name}\" is currently enforcing an active lock. Enter your $pwdPhrase to save changes."
            },
            "Save List",
          )
        is SchedulePasswordGate.DeactivateAll ->
          Triple(
            "Deactivate Active Locks",
            "Enter your $pwdPhrase to stop the current Lock Now session and any currently active schedules. Upcoming schedules stay enabled.",
            "Deactivate Active",
          )
        is SchedulePasswordGate.VacationPause ->
          Triple(
            "Pause All Schedules",
            "Enter your Accountability Password to pause schedules for ${formatDurationHuman(gate.hours * 60)}.",
            "Pause",
          )
        is SchedulePasswordGate.SkipNext ->
          Triple(
            "Skip Next Occurrence",
            "Enter your Accountability Password to skip the next run of \"${gate.schedule.label.ifBlank { "Schedule" }}\".",
            "Skip",
          )
      }

    VerifyPasswordDialog(
      title = title,
      subtitle = subtitle,
      confirmLabel = confirmLabel,
      isDestructive = true,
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
          is SchedulePasswordGate.ToggleOff ->
            onVerifyAndToggleSchedule(gate.schedule, false, candidate, callback)
          is SchedulePasswordGate.SaveEdit ->
            onVerifyAndSaveSchedule(gate.updated, candidate, false, callback)
          is SchedulePasswordGate.DeleteSchedule ->
            onVerifyAndDeleteSchedule(gate.schedule, candidate, callback)
          is SchedulePasswordGate.DeleteMultipleSchedules ->
            onVerifyAndDeleteSchedules(gate.scheduleIds, candidate) { err ->
              if (err == null) selectionState.clearSelection()
              callback(err)
            }
          is SchedulePasswordGate.UpdateList ->
            if (gate.extendedResult != null && onVerifyAndUpdateAppListExtended != null) {
              onVerifyAndUpdateAppListExtended(gate.listId, gate.extendedResult, candidate, callback)
            } else {
              onVerifyAndUpdateAppList(
                gate.listId,
                gate.name,
                gate.isBlocklistMode,
                gate.packages,
                gate.setAsDefault,
                candidate,
                callback,
              )
            }
          is SchedulePasswordGate.DeactivateAll -> onVerifyAndDeactivateAll(candidate, callback)
          is SchedulePasswordGate.VacationPause -> {
            val verify = onVerifyAccountabilityPassword
            if (verify != null) {
              verify(candidate.orEmpty()) { err ->
                if (err == null) {
                  onSetVacationPauseHours(gate.hours)
                }
                callback(err)
              }
            } else {
              callback("Unable to verify Accountability Password.")
            }
          }
          is SchedulePasswordGate.SkipNext -> {
            val verify = onVerifyAccountabilityPassword
            if (verify != null) {
              verify(candidate.orEmpty()) { err ->
                if (err == null) {
                  onSkipNextOccurrence(gate.schedule.id)
                }
                callback(err)
              }
            } else {
              callback("Unable to verify Accountability Password.")
            }
          }
        }
      },
    )
  }

  val zeroWarningAction = pendingZeroWarningAction
  if (zeroWarningAction != null) {
    val targetSchedule =
      when (zeroWarningAction) {
        is PendingFirstScheduleAction.Save -> zeroWarningAction.schedule
        is PendingFirstScheduleAction.Enable ->
          uiState.schedules.find { it.id == zeroWarningAction.id }
      }
    val resolvedTargetInfo = targetSchedule?.let { resolveScheduleListInfo(it, uiState) }
    ZeroAllowedAppsWarningDialog(
      allowEmergencyAndKeyboards = uiState.preferences.allowEmergencyAndKeyboards,
      isBlocklistMode = resolvedTargetInfo?.isBlocklistMode ?: false,
      onProceed = { doNotShowAgain ->
        pendingZeroWarningAction = null
        if (doNotShowAgain) {
          onSetWarnZeroAllowedApps(false)
        }
        if (!uiState.preferences.hasConfirmedFirstLockWarning) {
          pendingFirstLockAction = zeroWarningAction
        } else {
          when (zeroWarningAction) {
            is PendingFirstScheduleAction.Save ->
              onSaveSchedule(zeroWarningAction.schedule, false)
            is PendingFirstScheduleAction.Enable ->
              onToggleSchedule(zeroWarningAction.id, true)
          }
        }
      },
      onDismiss = { pendingZeroWarningAction = null },
    )
  }

  val firstAction = pendingFirstLockAction
  if (firstAction != null) {
    val targetSchedule =
      when (firstAction) {
        is PendingFirstScheduleAction.Save -> firstAction.schedule
        is PendingFirstScheduleAction.Enable ->
          uiState.schedules.find { it.id == firstAction.id }
      }
    val resolvedInfo = targetSchedule?.let { resolveScheduleListInfo(it, uiState) }
    FirstLockSafetyDialog(
      actionSummary =
        when (firstAction) {
          is PendingFirstScheduleAction.Save ->
            "Activate schedule \"${firstAction.schedule.label.ifBlank { "Schedule" }}\""
          is PendingFirstScheduleAction.Enable -> "Enable Lock Schedule"
        },
      allowedCount = resolvedInfo?.appCount ?: 0,
      allowEmergencyAndKeyboards = uiState.preferences.allowEmergencyAndKeyboards,
      emergencyAndKeyboardCount = uiState.alwaysAllowedPackages.size,
      hasDeactivationPassword = uiState.preferences.hasDeactivationPassword,
      lockAtScheduleStart = uiState.preferences.lockAtScheduleStart,
      preferDeviceAdminLock = uiState.preferences.preferDeviceAdminLock,
      isBlocklistMode = resolvedInfo?.isBlocklistMode ?: false,
      activeListName = resolvedInfo?.list?.name,
      onConfirmYes = {
        onMarkFirstLockConfirmed()
        when (firstAction) {
          is PendingFirstScheduleAction.Save ->
            onSaveSchedule(firstAction.schedule, false)
          is PendingFirstScheduleAction.Enable -> onToggleSchedule(firstAction.id, true)
        }
        pendingFirstLockAction = null
      },
      onDismissNo = { pendingFirstLockAction = null },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleCard(
  schedule: ScheduleEntity,
  isActiveNow: Boolean,
  isMultiDayDisabled: Boolean,
  isAccountabilityProtected: Boolean,
  resolvedListInfo: ResolvedScheduleListInfo,
  is24Hour: Boolean,
  compactDensity: Boolean = false,
  overlappingNames: List<String> = emptyList(),
  allowlistDefaultAction: AllowlistEnforcementAction = AllowlistEnforcementAction.LOCK_SCREEN,
  isSelectionMode: Boolean = false,
  isSelected: Boolean = false,
  isDragging: Boolean = false,
  isArmed: Boolean = false,
  canReorder: Boolean = false,
  shadowElevation: androidx.compose.ui.unit.Dp = 0.dp,
  onDuplicate: () -> Unit = {},
  onSkipNext: () -> Unit = {},
  onClearSkip: () -> Unit = {},
  onClick: () -> Unit,
  onToggle: (Boolean) -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showCardMenu by remember { mutableStateOf(false) }
  val tagColor = resolveCardTagColor(schedule.colorTagKey)
  val tagIcon = resolveCardTagIcon(schedule.iconTagKey)
  val isSkipped = schedule.skipUntilMillis > System.currentTimeMillis()
  val isEmphasized = isSelected || isDragging || isArmed
  val borderColor =
    when {
      isEmphasized -> MaterialTheme.colorScheme.primary
      isMultiDayDisabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
      isActiveNow -> MaterialTheme.colorScheme.tertiary
      isAccountabilityProtected -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
      tagColor != null -> tagColor.copy(alpha = 0.72f)
      else -> MaterialTheme.colorScheme.outlineVariant
    }
  val cardContainerColor =
    when {
      isDragging -> MaterialTheme.colorScheme.surfaceContainerHigh
      isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
      isMultiDayDisabled -> MaterialTheme.colorScheme.surfaceContainerLow
      else -> MaterialTheme.colorScheme.surfaceContainer
    }
  val effectivelyEnabled = schedule.enabled && !isMultiDayDisabled
  val contentAlpha = if (isMultiDayDisabled && !isSelected) 0.48f else 1f

  Surface(
    shape = MaterialTheme.shapes.medium,
    color = cardContainerColor,
    shadowElevation = shadowElevation,
    border = BorderStroke(if (isEmphasized) 2.dp else 1.dp, borderColor),
    modifier =
      modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick)
        .testTag("schedule_card_${schedule.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(if (compactDensity) 12.dp else 16.dp),
      verticalArrangement = Arrangement.spacedBy(if (compactDensity) 6.dp else 10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier.weight(1f).alpha(contentAlpha),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (tagColor != null && tagIcon == null) {
              Box(
                modifier = Modifier.size(10.dp).clip(CircleShape).background(tagColor)
              )
            }
            if (tagIcon != null) {
              Icon(
                imageVector = tagIcon,
                contentDescription = null,
                tint = tagColor ?: MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
            Text(
              text = schedule.label.ifBlank { "Schedule" },
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (isMultiDayDisabled) {
              StatusPill(
                text = "MULTI-DAY OFF",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                dotColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("schedule_multiday_off_pill_${schedule.id}"),
              )
            } else if (isActiveNow) {
              StatusPill(
                text = "ACTIVE",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                dotColor = MaterialTheme.colorScheme.tertiary,
              )
            }
            if (schedule.isOneTime) {
              val sEpoch = schedule.startDateEpochDay ?: 0L
              val eEpoch = schedule.endDateEpochDay ?: sEpoch
              val dateLabel =
                if (eEpoch == sEpoch) LockEvaluator.formatEpochDay(sEpoch)
                else "${LockEvaluator.formatEpochDay(sEpoch)} – ${LockEvaluator.formatEpochDay(eEpoch)}"
              StatusPill(
                text = dateLabel,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            if (isSkipped) {
              StatusPill(
                text = "SKIPPING NEXT",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                dotColor = MaterialTheme.colorScheme.tertiary,
              )
            }
            if (schedule.isMultiDay) {
              StatusPill(
                text = formatDurationCompact(LockEvaluator.totalDurationMinutes(schedule)),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f),
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                dotColor = if (isMultiDayDisabled) null else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.testTag("schedule_duration_pill_${schedule.id}"),
              )
            }
            if (resolvedListInfo.list != null || schedule.isBlocklistMode) {
              val modeLabel =
                when (resolvedListInfo.listMode) {
                  AppListMode.BLOCKLIST -> "BLOCKLIST"
                  AppListMode.PAUSE_TO_OPEN -> "PAUSE TO OPEN"
                  AppListMode.ALLOWLIST -> "ALLOWLIST"
                }
              StatusPill(
                text = modeLabel,
                containerColor =
                  when (resolvedListInfo.listMode) {
                    AppListMode.BLOCKLIST -> MaterialTheme.colorScheme.errorContainer
                    AppListMode.PAUSE_TO_OPEN -> MaterialTheme.colorScheme.tertiaryContainer
                    AppListMode.ALLOWLIST -> MaterialTheme.colorScheme.secondaryContainer
                  },
                contentColor =
                  when (resolvedListInfo.listMode) {
                    AppListMode.BLOCKLIST -> MaterialTheme.colorScheme.onErrorContainer
                    AppListMode.PAUSE_TO_OPEN -> MaterialTheme.colorScheme.onTertiaryContainer
                    AppListMode.ALLOWLIST -> MaterialTheme.colorScheme.onSecondaryContainer
                  },
                dotColor =
                  when (resolvedListInfo.listMode) {
                    AppListMode.BLOCKLIST -> MaterialTheme.colorScheme.error
                    AppListMode.PAUSE_TO_OPEN -> MaterialTheme.colorScheme.tertiary
                    AppListMode.ALLOWLIST -> MaterialTheme.colorScheme.secondary
                  },
              )
            }
            if (overlappingNames.isNotEmpty()) {
              StatusPill(
                text = "OVERLAPS: ${overlappingNames.first()}",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
            if (!resolvedListInfo.isBlocklistMode && schedule.allowlistActionOverride != null) {
              StatusPill(
                text = schedule.resolvedAllowlistAction(allowlistDefaultAction).displayLabel,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (isAccountabilityProtected) {
              StatusPill(
                text = "ACCOUNTABILITY",
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                dotColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("schedule_accountability_pill_${schedule.id}"),
              )
            }
          }
        }

        if (isSelectionMode || isDragging) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 8.dp),
          ) {
            if (canReorder) {
              Icon(
                imageVector = Icons.Filled.DragHandle,
                contentDescription = "Hold and drag to reorder",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
              )
            }
            if (isSelectionMode) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(26.dp)
                    .clip(CircleShape)
                    .background(
                      if (isSelected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.surface
                    )
                    .border(
                      width = 2.dp,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                      shape = CircleShape,
                    )
                    .testTag("schedule_select_badge_${schedule.id}"),
              ) {
                if (isSelected) {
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
            Box {
              IconButton(
                onClick = { showCardMenu = true },
                modifier = Modifier.testTag("schedule_more_${schedule.id}"),
              ) {
                Icon(
                  imageVector = Icons.Filled.MoreVert,
                  contentDescription = "Schedule options",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              DropdownMenu(
                expanded = showCardMenu,
                onDismissRequest = { showCardMenu = false },
              ) {
                DropdownMenuItem(
                  text = { Text("Duplicate schedule") },
                  leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                  onClick = {
                    showCardMenu = false
                    onDuplicate()
                  },
                )
                if (isSkipped) {
                  DropdownMenuItem(
                    text = { Text("Cancel skip next occurrence") },
                    leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                    onClick = {
                      showCardMenu = false
                      onClearSkip()
                    },
                  )
                } else if (schedule.enabled && !isMultiDayDisabled) {
                  DropdownMenuItem(
                    text = { Text("Skip next occurrence") },
                    leadingIcon = { Icon(Icons.Filled.SkipNext, contentDescription = null) },
                    onClick = {
                      showCardMenu = false
                      onSkipNext()
                    },
                  )
                }
              }
            }
            IconButton(
              onClick = onDelete,
              modifier = Modifier.testTag("delete_schedule_${schedule.id}"),
            ) {
              Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription =
                  if (isActiveNow) "Active schedule cannot be deleted while running"
                  else "Delete schedule",
                tint =
                  if (isActiveNow) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Box {
              Switch(
                checked = if (isMultiDayDisabled) false else schedule.enabled,
                onCheckedChange = if (isMultiDayDisabled) ({}) else onToggle,
                enabled = !isMultiDayDisabled,
                modifier = Modifier.testTag("toggle_schedule_${schedule.id}"),
              )
              if (isMultiDayDisabled) {
                Box(
                  modifier =
                    Modifier.matchParentSize()
                      .clickable(
                        onClickLabel = "Enable multi-day locks",
                        onClick = onClick,
                      )
                      .testTag("disabled_multiday_switch_overlay_${schedule.id}")
                )
              }
            }
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.alpha(contentAlpha),
      ) {
        SingleLineFitText(
          text =
            "${formatMinutesAsTime(schedule.startMinutes, is24Hour)} → ${formatMinutesAsTime(schedule.endMinutes, is24Hour)}",
          style = MaterialTheme.typography.titleLarge,
          color =
            if (effectivelyEnabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (schedule.isMultiDay) {
          Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
            shape = RoundedCornerShape(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.NightsStay,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(13.dp),
              )
              SingleLineFitText(
                text = "+${schedule.extraDays}d",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
          }
        } else if (schedule.crossesMidnight) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.NightsStay,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(13.dp),
              )
              SingleLineFitText(
                text = "Next day",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      // Responsive 7-day pill row
      Row(
        modifier = Modifier.fillMaxWidth().alpha(contentAlpha),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        for (day in Weekday.entries) {
          val selected = Weekday.isDaySelected(schedule.daysMask, day)
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.weight(1f),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.widthIn(max = 32.dp)
                  .fillMaxWidth()
                  .aspectRatio(1f)
                  .clip(CircleShape)
                  .background(
                    if (selected && effectivelyEnabled) MaterialTheme.colorScheme.primary
                    else if (selected) MaterialTheme.colorScheme.surfaceContainerHigh
                    else MaterialTheme.colorScheme.surface
                  ),
            ) {
              SingleLineFitText(
                text = day.singleChar,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color =
                  if (selected && effectivelyEnabled) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Attached Allowlist / Blocklist Badge
      val chipAccent =
        when {
          resolvedListInfo.list == null -> MaterialTheme.colorScheme.outlineVariant
          resolvedListInfo.isBlocklistMode -> MaterialTheme.colorScheme.error
          else -> MaterialTheme.colorScheme.secondary
        }
      val chipContainer =
        when {
          resolvedListInfo.list == null -> MaterialTheme.colorScheme.surfaceContainerHigh
          resolvedListInfo.isBlocklistMode ->
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
          else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
        }
      val chipContentColor =
        when {
          resolvedListInfo.list == null -> MaterialTheme.colorScheme.onSurfaceVariant
          resolvedListInfo.isBlocklistMode -> MaterialTheme.colorScheme.onErrorContainer
          else -> MaterialTheme.colorScheme.onSecondaryContainer
        }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = chipContainer,
        border = BorderStroke(1.dp, chipAccent.copy(alpha = 0.7f)),
        modifier = Modifier.alpha(contentAlpha).testTag("schedule_list_badge_${schedule.id}"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Icon(
            imageVector =
              when {
                resolvedListInfo.list == null -> Icons.Filled.Checklist
                resolvedListInfo.isBlocklistMode -> Icons.Filled.Block
                else -> Icons.Filled.CheckCircle
              },
            contentDescription = null,
            tint = chipContentColor,
            modifier = Modifier.size(15.dp),
          )
          SingleLineFitText(
            text =
              when {
                resolvedListInfo.list != null && resolvedListInfo.isUsingDefaultFallback -> {
                  val noun = if (resolvedListInfo.isBlocklistMode) "blocked" else "allowed"
                  "Default: ${resolvedListInfo.list.name} (${resolvedListInfo.appCount} $noun)"
                }
                resolvedListInfo.list != null -> {
                  val noun = if (resolvedListInfo.isBlocklistMode) "blocked" else "allowed"
                  "${resolvedListInfo.list.name} (${resolvedListInfo.appCount} $noun)"
                }
                else -> "No list selected • Tap to assign"
              },
            style = MaterialTheme.typography.labelMedium,
            color = chipContentColor,
          )
        }
      }

      if (schedule.reminderMinutesBefore > 0) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.alpha(contentAlpha),
        ) {
          Icon(
            imageVector = Icons.Filled.NotificationsActive,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = "Reminder ${formatReminderLabel(schedule.reminderMinutesBefore)} before lock",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleEditorDialog(
  initial: ScheduleEntity,
  appLists: List<AppListEntity>,
  defaultAppList: AppListEntity?,
  allowedPackagesByScope: Map<String, Set<String>>,
  installedApps: List<InstalledAppInfo>,
  alwaysAllowedPackages: Set<String>,
  guardAndroidSettings: Boolean,
  activeEnforcingListId: Long?,
  hasDeactivationPassword: Boolean,
  notificationsGranted: Boolean,
  usageMillisByPackage: Map<String, Long>,
  drawerAppConfigs: Map<String, com.example.data.DrawerAppConfigEntity>,
  hasUsageAccess: Boolean,
  allowExtendedLockDuration: Boolean,
  dailyLaunchLimitsFeatureEnabled: Boolean = false,
  dailyBudgetResetHour: Int = 0,
  defaultAllowlistAction: AllowlistEnforcementAction = AllowlistEnforcementAction.LOCK_SCREEN,
  is24Hour: Boolean,
  requiresPasswordToSave: Boolean,
  savePasswordNotice: String? = null,
  showAccountabilityLockOption: Boolean = false,
  blockDeactivationForSchedules: Boolean = true,
  onCheckListRequiresPassword: (Long) -> Boolean = { false },
  onOpenSettings: () -> Unit,
  onOpenDrawerOrganizer: (Long) -> Unit,
  onCreateAppList: (String, Boolean, Set<String>, Boolean, (Long) -> Unit) -> Unit,
  onCreateAppListExtended: ((AppListEditorResult, (Long) -> Unit) -> Unit)? = null,
  onRequestListUpdate: (Long, String, Boolean, Set<String>, Boolean, Boolean, AppListEditorResult?) -> Unit,
  onDismiss: () -> Unit,
  onSave: (ScheduleEntity) -> Unit,
) {
  var label by remember(initial.id) { mutableStateOf(initial.label) }
  var isOneTime by remember(initial.id) { mutableStateOf(initial.startDateEpochDay != null) }
  val todayEpoch = remember { LockEvaluator.epochDayForMillis(System.currentTimeMillis()) }
  var startDateEpochDay by remember(initial.id) {
    mutableStateOf(initial.startDateEpochDay ?: todayEpoch)
  }
  var endDateEpochDay by remember(initial.id) {
    mutableStateOf(initial.endDateEpochDay ?: initial.startDateEpochDay ?: todayEpoch)
  }
  var daysMask by remember(initial.id) { mutableIntStateOf(initial.daysMask) }
  var startMinutes by remember(initial.id) { mutableIntStateOf(initial.startMinutes) }
  var endMinutes by remember(initial.id) { mutableIntStateOf(initial.endMinutes) }
  var extraDays by remember(initial.id) {
    mutableIntStateOf(
      if (allowExtendedLockDuration) initial.extraDays.coerceIn(0, MAX_SCHEDULE_EXTRA_DAYS)
      else 0
    )
  }
  var lockAtStart by remember(initial.id) { mutableStateOf(initial.lockAtStart) }
  var allowlistActionOverride by remember(initial.id) {
    mutableStateOf(initial.allowlistActionOverride)
  }
  var colorTagKey by remember(initial.id) { mutableStateOf(initial.colorTagKey) }
  var iconTagKey by remember(initial.id) { mutableStateOf(initial.iconTagKey) }
  var showTagPicker by remember(initial.id) {
    mutableStateOf(initial.colorTagKey != null || initial.iconTagKey != null)
  }
  var requireAccountabilityPassword by
    remember(initial.id) { mutableStateOf(initial.requireAccountabilityPassword) }
  var showEnableScheduleAccWarning by remember { mutableStateOf(false) }
  var reminderMinutesBefore by remember(initial.id) {
    mutableIntStateOf(initial.reminderMinutesBefore.coerceIn(0, 120))
  }
  var selectedListId by remember(initial.id) { mutableStateOf(initial.appListId) }
  var pickingStart by remember { mutableStateOf<Boolean?>(null) }

  var showListPicker by remember { mutableStateOf(false) }
  var showCreateListEditor by remember { mutableStateOf(false) }
  var editingList by remember { mutableStateOf<AppListEntity?>(null) }

  val resolvedList =
    selectedListId?.let { id -> appLists.firstOrNull { it.id == id } } ?: defaultAppList
  val isUsingDefault = selectedListId == null && defaultAppList != null
  val resolvedAccent =
    when {
      resolvedList == null -> MaterialTheme.colorScheme.outlineVariant
      resolvedList.isBlocklistMode -> MaterialTheme.colorScheme.error
      else -> MaterialTheme.colorScheme.secondary
    }
  val resolvedCount =
    resolvedList?.let { list ->
      allowedPackagesByScope[AllowlistScope.listScopeKey(list.id)]?.size ?: 0
    } ?: 0

  var showCustomReminderDialog by remember { mutableStateOf(false) }
  val reminderPresets = listOf(5, 10, 15, 30)
  val isCustomReminder =
    reminderMinutesBefore > 0 && reminderMinutesBefore !in reminderPresets

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (initial.id == 0L) "New Schedule" else "Edit Schedule",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (requiresPasswordToSave) {
          Text(
            text = savePasswordNotice ?: "Active — password required to save.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        OutlinedTextField(
          value = label,
          onValueChange = { label = it },
          label = { Text("Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("schedule_label_input"),
        )

        // Compact Start / End time row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = { pickingStart = true },
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            shape = RoundedCornerShape(10.dp),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              SingleLineFitText("Start", style = MaterialTheme.typography.labelSmall)
              SingleLineFitText(
                formatMinutesAsTime(startMinutes, is24Hour),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
          OutlinedButton(
            onClick = { pickingStart = false },
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            shape = RoundedCornerShape(10.dp),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              SingleLineFitText("End", style = MaterialTheme.typography.labelSmall)
              SingleLineFitText(
                formatMinutesAsTime(endMinutes, is24Hour),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }

        val previewTotalMinutes =
          extraDays * 1440 + LockEvaluator.baseWindowMinutes(startMinutes, endMinutes)
        if (startMinutes > endMinutes && extraDays == 0) {
          Text(
            text = "Ends next day at ${formatMinutesAsTime(endMinutes, is24Hour)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        if (allowExtendedLockDuration) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border =
              BorderStroke(
                1.dp,
                if (extraDays > 0) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
              ),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Extra Days", style = MaterialTheme.typography.labelLarge)
                Text(
                  text = formatDurationHuman(previewTotalMinutes),
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (extraDays > 0) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.testTag("schedule_total_duration_text"),
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = { extraDays = (extraDays - 1).coerceAtLeast(0) },
                  enabled = extraDays > 0,
                  modifier = Modifier.testTag("schedule_extra_days_minus"),
                ) {
                  Icon(Icons.Filled.Remove, contentDescription = "Decrease extra days")
                }
                Text(
                  text = "+${extraDays}d",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color =
                    if (extraDays > 0) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.testTag("schedule_extra_days_value"),
                )
                IconButton(
                  onClick = {
                    extraDays = (extraDays + 1).coerceAtMost(MAX_SCHEDULE_EXTRA_DAYS)
                  },
                  enabled = extraDays < MAX_SCHEDULE_EXTRA_DAYS,
                  modifier = Modifier.testTag("schedule_extra_days_plus"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = "Increase extra days")
                }
              }
            }
          }
        }

        // Schedule type + days
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = !isOneTime,
              onClick = { isOneTime = false },
              label = { SingleLineFitText("Recurring") },
              modifier = Modifier.weight(1f).testTag("schedule_type_recurring_chip"),
            )
            FilterChip(
              selected = isOneTime,
              onClick = { isOneTime = true },
              label = { SingleLineFitText("One-Time") },
              modifier = Modifier.weight(1f).testTag("schedule_type_onetime_chip"),
            )
          }

          if (isOneTime) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("From", style = MaterialTheme.typography.labelLarge)
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { startDateEpochDay -= 1L }) {
                      Icon(Icons.Filled.Remove, contentDescription = "Previous start day")
                    }
                    Text(
                      text = LockEvaluator.formatEpochDay(startDateEpochDay),
                      style = MaterialTheme.typography.labelMedium,
                    )
                    IconButton(onClick = {
                      startDateEpochDay += 1L
                      if (endDateEpochDay < startDateEpochDay) endDateEpochDay = startDateEpochDay
                    }) {
                      Icon(Icons.Filled.Add, contentDescription = "Next start day")
                    }
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("To", style = MaterialTheme.typography.labelLarge)
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                      onClick = {
                        if (endDateEpochDay > startDateEpochDay) endDateEpochDay -= 1L
                      },
                      enabled = endDateEpochDay > startDateEpochDay,
                    ) {
                      Icon(Icons.Filled.Remove, contentDescription = "Previous end day")
                    }
                    Text(
                      text = LockEvaluator.formatEpochDay(endDateEpochDay),
                      style = MaterialTheme.typography.labelMedium,
                    )
                    IconButton(onClick = { endDateEpochDay += 1L }) {
                      Icon(Icons.Filled.Add, contentDescription = "Next end day")
                    }
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  TextButton(
                    onClick = {
                      startDateEpochDay = todayEpoch
                      endDateEpochDay = todayEpoch
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                  ) { SingleLineFitText("Today") }
                  TextButton(
                    onClick = {
                      startDateEpochDay = todayEpoch + 1L
                      endDateEpochDay = todayEpoch + 1L
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                  ) { SingleLineFitText("Tomorrow") }
                  TextButton(
                    onClick = {
                      startDateEpochDay = todayEpoch
                      endDateEpochDay = todayEpoch + 6L
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                  ) { SingleLineFitText("7 Days") }
                }
              }
            }
          } else {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              TextButton(
                onClick = { daysMask = Weekday.ALL_DAYS_MASK },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
              ) { SingleLineFitText("All", style = MaterialTheme.typography.labelMedium) }
              TextButton(
                onClick = { daysMask = Weekday.WEEKDAYS_MASK },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
              ) { SingleLineFitText("Weekdays", style = MaterialTheme.typography.labelMedium) }
              TextButton(
                onClick = { daysMask = Weekday.WEEKENDS_MASK },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
              ) { SingleLineFitText("Weekends", style = MaterialTheme.typography.labelMedium) }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              for (day in Weekday.entries) {
                val selected = Weekday.isDaySelected(daysMask, day)
                FilterChip(
                  selected = selected,
                  onClick = { daysMask = Weekday.toggleDay(daysMask, day) },
                  label = { SingleLineFitText(day.shortName) },
                )
              }
            }
          }
        }

        // Compact App List Card
        Surface(
          onClick = { showListPicker = true },
          shape = RoundedCornerShape(12.dp),
          color =
            when {
              resolvedList == null -> MaterialTheme.colorScheme.surfaceContainerHigh
              resolvedList.isBlocklistMode ->
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
              else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
            },
          border = BorderStroke(1.dp, resolvedAccent.copy(alpha = 0.75f)),
          modifier = Modifier.fillMaxWidth().testTag("schedule_select_list_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector =
                when {
                  resolvedList == null -> Icons.Filled.Checklist
                  resolvedList.isBlocklistMode -> Icons.Filled.Block
                  else -> Icons.Filled.CheckCircle
                },
              contentDescription = null,
              tint =
                if (resolvedList == null) MaterialTheme.colorScheme.primary else resolvedAccent,
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = resolvedList?.name ?: "Choose App List",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (resolvedList != null) {
                val modeTag = if (resolvedList.isBlocklistMode) "Blocklist" else "Allowlist"
                val defaultTag = if (isUsingDefault) " • Default" else ""
                Text(
                  text = "$modeTag • $resolvedCount apps$defaultTag",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
              contentDescription = "Choose list",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Pre-Lock Reminder (presets only: 5, 10, 15, 30, + Custom, plus Off)
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.NotificationsActive,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(16.dp),
                )
                Text("Pre-Lock Reminder", style = MaterialTheme.typography.titleSmall)
              }
              Text(
                text =
                  if (reminderMinutesBefore == 0) "Off"
                  else formatReminderLabel(reminderMinutesBefore),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.testTag("reminder_value_text"),
              )
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              FilterChip(
                selected = reminderMinutesBefore == 0,
                onClick = { reminderMinutesBefore = 0 },
                label = { SingleLineFitText("Off") },
                modifier = Modifier.testTag("reminder_preset_0"),
              )
              for (preset in reminderPresets) {
                FilterChip(
                  selected = reminderMinutesBefore == preset,
                  onClick = { reminderMinutesBefore = preset },
                  label = { SingleLineFitText("${preset}m") },
                  modifier = Modifier.testTag("reminder_preset_$preset"),
                )
              }
              FilterChip(
                selected = isCustomReminder,
                onClick = { showCustomReminderDialog = true },
                label = {
                  SingleLineFitText(
                    if (isCustomReminder) formatReminderLabel(reminderMinutesBefore)
                    else "+ Custom"
                  )
                },
                modifier = Modifier.testTag("reminder_preset_custom"),
              )
            }

            if (reminderMinutesBefore > 0 && !notificationsGranted) {
              Text(
                text = "Notifications disabled — enable in Setup.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        // Compact Toggle Row: Lock at start
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Lock right at start time",
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Switch(checked = lockAtStart, onCheckedChange = { lockAtStart = it })
          }
        }

        if (resolvedList?.resolvedListMode() != AppListMode.BLOCKLIST) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("When Blocked App Opens", style = MaterialTheme.typography.titleSmall)
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                FilterChip(
                  selected = allowlistActionOverride == null,
                  onClick = { allowlistActionOverride = null },
                  label = { SingleLineFitText("Default") },
                )
                for (action in AllowlistEnforcementAction.entries) {
                  FilterChip(
                    selected = allowlistActionOverride == action.storageKey,
                    onClick = { allowlistActionOverride = action.storageKey },
                    label = { SingleLineFitText(action.displayLabel) },
                  )
                }
              }
            }
          }
        }

        // Collapsible Color & Icon Tag (icon-only picker)
        Surface(
          onClick = { showTagPicker = !showTagPicker },
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Color & Icon", style = MaterialTheme.typography.titleSmall)
              Text(
                text = if (showTagPicker) "Hide" else "Edit",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            if (showTagPicker) {
              CardTagPickerSection(
                selectedColorKey = colorTagKey,
                selectedIconKey = iconTagKey,
                onSelectColorKey = { colorTagKey = it },
                onSelectIconKey = { iconTagKey = it },
              )
            }
          }
        }

        if (showAccountabilityLockOption) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color =
              if (requireAccountabilityPassword) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
              } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
              },
            border =
              BorderStroke(
                1.dp,
                if (requireAccountabilityPassword) {
                  MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                } else {
                  MaterialTheme.colorScheme.outlineVariant
                },
              ),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text("Accountability Lock", style = MaterialTheme.typography.titleSmall)
                Text(
                  text = "Require partner password to change or pause.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = requireAccountabilityPassword,
                onCheckedChange = { checked ->
                  if (checked) {
                    showEnableScheduleAccWarning = true
                  } else {
                    requireAccountabilityPassword = false
                  }
                },
                modifier = Modifier.testTag("schedule_accountability_switch"),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val normalizedStartEpoch = if (isOneTime) minOf(startDateEpochDay, endDateEpochDay) else null
          val normalizedEndEpoch = if (isOneTime) maxOf(startDateEpochDay, endDateEpochDay) else null
          onSave(
            initial.copy(
              label = label.trim().ifBlank { "Schedule" },
              daysMask = if (daysMask == 0) Weekday.ALL_DAYS_MASK else daysMask,
              startMinutes = startMinutes,
              endMinutes = endMinutes,
              extraDays =
                if (allowExtendedLockDuration) extraDays.coerceIn(0, MAX_SCHEDULE_EXTRA_DAYS)
                else 0,
              lockAtStart = lockAtStart,
              reminderMinutesBefore = reminderMinutesBefore.coerceIn(0, 120),
              useCustomAllowlist = if (selectedListId != null) false else initial.useCustomAllowlist,
              isBlocklistMode = resolvedList?.isBlocklistMode ?: initial.isBlocklistMode,
              appListId = selectedListId,
              requireAccountabilityPassword = requireAccountabilityPassword,
              startDateEpochDay = normalizedStartEpoch,
              endDateEpochDay = normalizedEndEpoch,
              allowlistActionOverride = allowlistActionOverride,
              colorTagKey = colorTagKey,
              iconTagKey = iconTagKey,
            )
          )
        },
        modifier = Modifier.testTag("save_schedule_button"),
      ) {
        SingleLineFitText(text = "Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )

  if (showCustomReminderDialog) {
    var customInput by remember(reminderMinutesBefore) {
      mutableStateOf(if (reminderMinutesBefore > 0) reminderMinutesBefore.toString() else "20")
    }
    val parsed = customInput.toIntOrNull()
    val isValid = parsed != null && parsed in 1..120
    AlertDialog(
      onDismissRequest = { showCustomReminderDialog = false },
      title = { Text("Custom Reminder") },
      text = {
        OutlinedTextField(
          value = customInput,
          onValueChange = { raw -> customInput = raw.filter { it.isDigit() }.take(3) },
          label = { Text("Minutes before (1–120)") },
          singleLine = true,
          isError = customInput.isNotEmpty() && !isValid,
          keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
          modifier = Modifier.fillMaxWidth().testTag("custom_reminder_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (isValid && parsed != null) {
              reminderMinutesBefore = parsed
              showCustomReminderDialog = false
            }
          },
          enabled = isValid,
          modifier = Modifier.testTag("custom_reminder_save_button"),
        ) {
          Text("Set")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCustomReminderDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showEnableScheduleAccWarning) {
    AccountabilityWarningDialog(
      title = "Protect Schedule with Accountability Lock?",
      intro =
        "Once saved with Accountability Lock enabled, this schedule is strictly locked at all times:",
      bulletPoints =
        buildList {
          add(
            "Turning off, editing, or deleting this schedule will require your Accountability Password anytime — even when the schedule is not currently running."
          )
          add(
            "The app list used by this schedule (or changing the Default List if inherited) will also require your Accountability Password to edit or delete while this schedule is enabled."
          )
          if (blockDeactivationForSchedules) {
            add(
              "While this schedule is running, your regular Deactivation Password will not stop it — the Accountability Password is required instead."
            )
          }
          add(
            "Note: exported JSON backups never include this Accountability Lock tag."
          )
        },
      checkboxLabel =
        "I understand this schedule cannot be turned off, edited, or deleted without the Accountability Password.",
      confirmLabel = "Enable on Schedule",
      testTagPrefix = "schedule_acc_warning",
      onDismiss = { showEnableScheduleAccWarning = false },
      onConfirm = {
        showEnableScheduleAccWarning = false
        requireAccountabilityPassword = true
      },
    )
  }

  if (showListPicker) {
    AppListPickerDialog(
      title = "Schedule App List",
      appLists = appLists,
      defaultAppListId = defaultAppList?.id,
      selectedListId = selectedListId,
      allowUseDefaultOption = true,
      allowedPackagesByScope = allowedPackagesByScope,
      onSelectList = { listId ->
        selectedListId = listId
        showListPicker = false
      },
      onCreateNewList = {
        showListPicker = false
        showCreateListEditor = true
      },
      onEditList = { list ->
        showListPicker = false
        editingList = list
      },
      onDismiss = { showListPicker = false },
    )
  }

  if (showCreateListEditor) {
    AppListEditorDialog(
      initialList = null,
      initialPackages = emptySet(),
      isInitiallyDefault = appLists.isEmpty(),
      isFirstListEver = appLists.isEmpty(),
      installedApps = installedApps,
      alwaysAllowedPackages = alwaysAllowedPackages,
      guardAndroidSettings = guardAndroidSettings,
      requiresPasswordToSave = false,
      usageMillisByPackage = usageMillisByPackage,
      drawerAppConfigs = drawerAppConfigs,
      hasUsageAccess = hasUsageAccess,
      dailyLaunchLimitsFeatureEnabled = dailyLaunchLimitsFeatureEnabled,
      dailyBudgetResetHour = dailyBudgetResetHour,
      onCreateAndEditDrawerLayout = { name, isBlocklistMode, packages, setAsDefault ->
        showCreateListEditor = false
        onCreateAppList(name, isBlocklistMode, packages, setAsDefault) { newId ->
          selectedListId = newId
          onOpenDrawerOrganizer(newId)
        }
      },
      onDismiss = { showCreateListEditor = false },
      onSaveExtended = onCreateAppListExtended?.let { creator ->
        { result ->
          showCreateListEditor = false
          creator(result) { newId ->
            selectedListId = newId
          }
        }
      },
      onSave = { name, isBlocklistMode, packages, setAsDefault ->
        showCreateListEditor = false
        onCreateAppList(name, isBlocklistMode, packages, setAsDefault) { newId ->
          selectedListId = newId
        }
      },
    )
  }

  val targetEditList = editingList
  if (targetEditList != null) {
    val isEnforcing = activeEnforcingListId == targetEditList.id
    val needsPwd = (isEnforcing && hasDeactivationPassword) || onCheckListRequiresPassword(targetEditList.id)
    val initialPkgs =
      allowedPackagesByScope[AllowlistScope.listScopeKey(targetEditList.id)].orEmpty()
    AppListEditorDialog(
      initialList = targetEditList,
      initialPackages = initialPkgs,
      isInitiallyDefault = defaultAppList?.id == targetEditList.id,
      isFirstListEver = false,
      installedApps = installedApps,
      alwaysAllowedPackages = alwaysAllowedPackages,
      guardAndroidSettings = guardAndroidSettings,
      requiresPasswordToSave = needsPwd,
      usageMillisByPackage = usageMillisByPackage,
      drawerAppConfigs = drawerAppConfigs,
      hasUsageAccess = hasUsageAccess,
      dailyLaunchLimitsFeatureEnabled = dailyLaunchLimitsFeatureEnabled,
      dailyBudgetResetHour = dailyBudgetResetHour,
      onEditDrawerLayout = { listId ->
        editingList = null
        onOpenDrawerOrganizer(listId)
      },
      onDismiss = { editingList = null },
      onSaveExtended = { res ->
        editingList = null
        onRequestListUpdate(
          targetEditList.id,
          res.name,
          res.isBlocklistMode,
          res.selectedPackages,
          res.setAsDefault,
          needsPwd,
          res,
        )
      },
      onSave = { name, isBlocklistMode, packages, setAsDefault ->
        editingList = null
        onRequestListUpdate(
          targetEditList.id,
          name,
          isBlocklistMode,
          packages,
          setAsDefault,
          needsPwd,
          null,
        )
      },
    )
  }

  val isPickingStart = pickingStart
  if (isPickingStart != null) {
    val initialMin = if (isPickingStart) startMinutes else endMinutes
    val timeState =
      rememberTimePickerState(
        initialHour = initialMin / 60,
        initialMinute = initialMin % 60,
        is24Hour = is24Hour,
      )
    AlertDialog(
      onDismissRequest = { pickingStart = null },
      title = { Text(if (isPickingStart) "Select Start Time" else "Select End Time") },
      text = { TimePicker(state = timeState) },
      confirmButton = {
        Button(
          onClick = {
            val total = timeState.hour * 60 + timeState.minute
            if (isPickingStart) startMinutes = total else endMinutes = total
            pickingStart = null
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { pickingStart = null }) { Text("Cancel") }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyScheduleTimelineCard(
  schedules: List<ScheduleEntity>,
  is24Hour: Boolean,
  onHide: () -> Unit,
) {
  val enabled = schedules.filter { it.enabled && (it.isOneTime || it.daysMask != 0) }
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().testTag("weekly_schedule_timeline_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Weekly Timeline",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        TextButton(onClick = onHide) { Text("Hide") }
      }
      if (enabled.isEmpty()) {
        Text(
          text = "No enabled schedules to preview.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        for (day in Weekday.entries) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = day.shortName,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.width(30.dp),
            )
            Box(
              modifier =
                Modifier.weight(1f)
                  .height(14.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
              Row(modifier = Modifier.fillMaxSize()) {
                for (slot in 0 until 48) {
                  val slotMin = slot * 30
                  val covering =
                    enabled.firstOrNull { sched ->
                      val dayMatch = sched.isOneTime || Weekday.isDaySelected(sched.daysMask, day)
                      if (!dayMatch) false
                      else if (sched.startMinutes == sched.endMinutes) true
                      else if (sched.startMinutes < sched.endMinutes) {
                        slotMin in sched.startMinutes until sched.endMinutes
                      } else {
                        slotMin >= sched.startMinutes || slotMin < sched.endMinutes
                      }
                    }
                  val blockColor =
                    when {
                      covering == null -> androidx.compose.ui.graphics.Color.Transparent
                      covering.colorTagKey != null ->
                        resolveCardTagColor(covering.colorTagKey) ?: MaterialTheme.colorScheme.primary
                      covering.isBlocklistMode -> MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                      else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    }
                  Box(
                    modifier = Modifier.weight(1f).height(14.dp).background(blockColor)
                  )
                }
              }
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 38.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          val axis =
            if (is24Hour) listOf("00:00", "06:00", "12:00", "18:00", "24:00")
            else listOf("12a", "6a", "12p", "6p", "12a")
          for (label in axis) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VacationPauseDialog(
  currentPauseUntilMillis: Long,
  requiresAccountabilityPassword: Boolean,
  is24Hour: Boolean,
  onSelectHours: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val isPaused = currentPauseUntilMillis > System.currentTimeMillis()
  val fmt = remember(is24Hour) {
    SimpleDateFormat(if (is24Hour) "EEE MMM d, HH:mm" else "EEE MMM d, h:mm a", Locale.getDefault())
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Pause All Schedules") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            when {
              isPaused -> "Paused until ${fmt.format(Date(currentPauseUntilMillis))}."
              requiresAccountabilityPassword ->
                "Accountability password required to pause schedules."
              else -> "Temporarily pause all recurring schedules."
            },
          style = MaterialTheme.typography.bodyMedium,
          color =
            if (requiresAccountabilityPassword && !isPaused) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          for (hrs in listOf(1, 4, 12, 24, 72, 168)) {
            OutlinedButton(onClick = { onSelectHours(hrs) }) {
              Text(if (hrs >= 24) "${hrs / 24}d" else "${hrs}h")
            }
          }
        }
      }
    },
    confirmButton = {
      if (isPaused) {
        Button(onClick = { onSelectHours(0) }) {
          Text("Resume Now")
        }
      } else {
        TextButton(onClick = onDismiss) { Text("Close") }
      }
    },
    dismissButton = {
      if (isPaused) {
        TextButton(onClick = onDismiss) { Text("Close") }
      }
    },
  )
}

private fun formatReminderLabel(minutes: Int): String {
  val hrs = minutes / 60
  val mins = minutes % 60
  return when {
    hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
    hrs > 0 -> "${hrs}h"
    else -> "${mins}m"
  }
}

private fun resolveScheduleListInfo(
  schedule: ScheduleEntity,
  uiState: VaultLockUiState,
): ResolvedScheduleListInfo {
  val explicitList = schedule.appListId?.let { id -> uiState.appLists.firstOrNull { it.id == id } }
  val resolvedList = explicitList ?: uiState.defaultAppList
  if (resolvedList != null) {
    val count = uiState.allowedPackagesByScope[AllowlistScope.listScopeKey(resolvedList.id)]?.size ?: 0
    val mode = resolvedList.resolvedListMode()
    return ResolvedScheduleListInfo(
      list = resolvedList,
      listMode = mode,
      isBlocklistMode = mode == AppListMode.BLOCKLIST,
      appCount = count,
      isUsingDefaultFallback = explicitList == null,
    )
  }
  val legacyCount =
    when {
      schedule.useCustomAllowlist && schedule.id != 0L -> {
        val customKey =
          if (schedule.isBlocklistMode) AllowlistScope.scheduleBlockedScopeKey(schedule.id)
          else AllowlistScope.scheduleScopeKey(schedule.id)
        uiState.allowedPackagesByScope[customKey]?.size ?: 0
      }
      schedule.isBlocklistMode && uiState.preferences.separateAllowlists ->
        uiState.scheduledBlockedPackages.size
      schedule.isBlocklistMode -> uiState.lockNowBlockedPackages.size
      uiState.preferences.separateAllowlists -> uiState.scheduledAllowedPackages.size
      else -> uiState.lockNowAllowedPackages.size
    }
  val fallbackMode = if (schedule.isBlocklistMode) AppListMode.BLOCKLIST else AppListMode.ALLOWLIST
  return ResolvedScheduleListInfo(
    list = null,
    listMode = fallbackMode,
    isBlocklistMode = schedule.isBlocklistMode,
    appCount = legacyCount,
    isUsingDefaultFallback = false,
  )
}

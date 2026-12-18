package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LockLogEventEntity
import com.example.data.LockLogSessionEntity
import com.example.data.LockLogSessionWithEvents
import com.example.data.VaultLockRepository
import com.example.domain.FocusStatsExpansion
import com.example.domain.LockLogFilterType
import com.example.domain.resolveIs24Hour
import com.example.ui.VaultLockUiState
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.BackToTopButton
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun LockEventLogScreen(
  uiState: VaultLockUiState,
  onBack: () -> Unit,
  onClearLog: () -> Unit,
  onExportCsvToUri: (Uri, List<LockLogSessionWithEvents>) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val is24Hour = resolveIs24Hour(context, uiState.preferences.timeFormatPreference)
  val sessions = uiState.lockLogSessions
  val retentionLimit = uiState.preferences.lockEventLogLimit

  var selectedSessionId by rememberSaveable { mutableStateOf<Long?>(null) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedFilter by rememberSaveable { mutableStateOf(LockLogFilterType.ALL) }

  val filteredSessions =
    remember(sessions, searchQuery, selectedFilter) {
      FocusStatsExpansion.filterLogSessions(
        sessions = sessions,
        query = searchQuery,
        filterType = selectedFilter,
      )
    }

  val exportCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) {
        onExportCsvToUri(uri, filteredSessions)
      }
    }

  val selectedSession =
    remember(sessions, selectedSessionId) {
      selectedSessionId?.let { id -> sessions.firstOrNull { it.session.id == id } }
    }

  BackHandler(enabled = selectedSession != null) {
    selectedSessionId = null
  }

  AnimatedContent(
    targetState = selectedSession,
    transitionSpec = {
      fadeIn(tween(200, easing = FastOutSlowInEasing)) togetherWith
        fadeOut(tween(150, easing = FastOutSlowInEasing))
    },
    label = "lock_log_navigation",
    modifier = modifier.fillMaxSize(),
  ) { activeDetail ->
    if (activeDetail == null) {
      LockEventLogSessionListView(
        allSessionsEmpty = sessions.isEmpty(),
        sessions = filteredSessions,
        retentionLimit = retentionLimit,
        searchQuery = searchQuery,
        onSearchQueryChange = { searchQuery = it },
        selectedFilter = selectedFilter,
        onSelectFilter = { selectedFilter = it },
        is24Hour = is24Hour,
        onBack = onBack,
        onSelectSession = { selectedSessionId = it },
        onExportCsv = {
          val dateSlug = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
          exportCsvLauncher.launch("allagi_lock_log_$dateSlug.csv")
        },
        onRequestClear = { showClearConfirm = true },
      )
    } else {
      LockEventLogDetailView(
        sessionWithEvents = activeDetail,
        context = context,
        is24Hour = is24Hour,
        onBack = { selectedSessionId = null },
      )
    }
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
      },
      title = { Text("Clear Lock Event Log?") },
      text = {
        Text(
          "This permanently deletes the recorded history of your recent lock sessions and trigger timestamps.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showClearConfirm = false
            selectedSessionId = null
            onClearLog()
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("confirm_clear_lock_log_button"),
        ) {
          Text("Clear")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockEventLogSessionListView(
  allSessionsEmpty: Boolean,
  sessions: List<LockLogSessionWithEvents>,
  retentionLimit: Int,
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  selectedFilter: LockLogFilterType,
  onSelectFilter: (LockLogFilterType) -> Unit,
  is24Hour: Boolean,
  onBack: () -> Unit,
  onSelectSession: (Long) -> Unit,
  onExportCsv: () -> Unit,
  onRequestClear: () -> Unit,
) {
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 2 } }
  val retentionText =
    if (retentionLimit <= 0) "Keeping unlimited lock sessions locally."
    else "Rolling $retentionLimit most recent sessions (oldest replaced)."

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      state = listState,
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "top_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("lock_log_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            SingleLineFitText(
              text = "Lock Event Log",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground,
              minFontSizeRatio = 0.72f,
            )
            Text(
              text = retentionText,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (!allSessionsEmpty) {
            IconButton(
              onClick = onExportCsv,
              modifier = Modifier.testTag("export_lock_log_csv_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = "Export CSV",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            IconButton(
              onClick = onRequestClear,
              modifier = Modifier.testTag("clear_lock_log_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Clear Lock Event Log",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }

      if (!allSessionsEmpty) {
        item(key = "log_filters") {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = onSearchQueryChange,
              placeholder = { Text("Search sessions, apps, or actions") },
              leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
              trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                  IconButton(onClick = { onSearchQueryChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                  }
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("lock_log_search_input"),
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              LockLogFilterType.entries.forEach { filterType ->
                FilterChip(
                  selected = selectedFilter == filterType,
                  onClick = { onSelectFilter(filterType) },
                  label = { Text(filterType.label) },
                  modifier = Modifier.testTag("lock_log_filter_${filterType.name.lowercase()}"),
                )
              }
            }
          }
        }
      }

      if (allSessionsEmpty) {
        item(key = "empty_log") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("lock_log_empty_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
              )
              Text(
                text = "No Lock Sessions Recorded Yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  "Whenever you run Lock Now or a Scheduled lock starts, every screen lock or blocked app launch is recorded here with exact timestamps and the foreground app or action that triggered it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else if (sessions.isEmpty()) {
        item(key = "empty_filtered_log") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No recorded sessions match your current search or filter.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(18.dp),
            )
          }
        }
      } else {
        items(sessions, key = { "session_${it.session.id}" }) { entry ->
          val session = entry.session
          val triggerCount =
            entry.events.count {
              it.triggerKind != VaultLockRepository.LOG_TRIGGER_SESSION_STARTED &&
                it.triggerKind != VaultLockRepository.LOG_TRIGGER_SESSION_ENDED
            }
          val isScheduled = session.sessionType == LockLogSessionEntity.TYPE_SCHEDULED
          val isActive = session.endedAtMillis == null
          val timeSpan =
            buildString {
              append(formatLogDateTimeShort(session.startedAtMillis, is24Hour))
              val endMs = session.endedAtMillis
              if (endMs != null) {
                append(" → ")
                append(formatLogTimeOnly(endMs, is24Hour, includeSeconds = false))
              } else {
                append(" → Ongoing")
              }
            }

          Surface(
            onClick = { onSelectSession(session.id) },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border =
              BorderStroke(
                1.dp,
                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier =
              Modifier.fillMaxWidth()
                .animateItem()
                .testTag("lock_log_session_${session.id}"),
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
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.weight(1f).padding(end = 8.dp),
                ) {
                  StatusPill(
                    text = if (isScheduled) "SCHEDULED" else "LOCK NOW",
                    containerColor =
                      if (isScheduled) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor =
                      if (isScheduled) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                  StatusPill(
                    text =
                      if (isActive) "ACTIVE"
                      else session.endReason.orEmpty().ifBlank { "ENDED" }.uppercase(),
                    containerColor =
                      if (isActive) MaterialTheme.colorScheme.errorContainer
                      else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor =
                      if (isActive) MaterialTheme.colorScheme.onErrorContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    dotColor = if (isActive) MaterialTheme.colorScheme.error else null,
                  )
                }
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = "Inspect session triggers",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text = session.sessionTitle,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = timeSpan,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val modeLabel = if (session.isBlocklistMode) "Blocklist" else "Allowlist"
                val listText =
                  if (session.listName.isNotBlank()) "$modeLabel • ${session.listName}"
                  else modeLabel
                Text(
                  text = listText,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                  text =
                    if (triggerCount == 1) "1 lock trigger"
                    else "$triggerCount lock triggers",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  color =
                    if (triggerCount > 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
    }

    BackToTopButton(
      visible = showBackToTop,
      onClick = { scope.launch { listState.animateScrollToItem(0) } },
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockEventLogDetailView(
  sessionWithEvents: LockLogSessionWithEvents,
  context: Context,
  is24Hour: Boolean,
  onBack: () -> Unit,
) {
  val session = sessionWithEvents.session
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 3 } }
  var newestFirst by rememberSaveable(session.id) { mutableStateOf(true) }

  val orderedEvents =
    remember(sessionWithEvents.events, newestFirst) {
      if (newestFirst) {
        sessionWithEvents.events.sortedWith(
          compareByDescending<LockLogEventEntity> { it.occurredAtMillis }
            .thenByDescending { it.id }
        )
      } else {
        sessionWithEvents.events.sortedWith(
          compareBy<LockLogEventEntity> { it.occurredAtMillis }.thenBy { it.id }
        )
      }
    }

  val triggerCount =
    remember(sessionWithEvents.events) {
      sessionWithEvents.events.count {
        it.triggerKind != VaultLockRepository.LOG_TRIGGER_SESSION_STARTED &&
          it.triggerKind != VaultLockRepository.LOG_TRIGGER_SESSION_ENDED
      }
    }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      state = listState,
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item(key = "detail_top_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("lock_log_detail_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Lock Event Log",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = session.sessionTitle,
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text =
                if (session.sessionType == LockLogSessionEntity.TYPE_SCHEDULED) {
                  "Scheduled Session • Exact lock & block timeline"
                } else {
                  "Lock Now Session • Exact lock & block timeline"
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item(key = "session_summary_card") {
        val isActive = session.endedAtMillis == null
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Session Details",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
              )
              StatusPill(
                text =
                  if (isActive) "ACTIVE"
                  else session.endReason.orEmpty().ifBlank { "ENDED" }.uppercase(),
                containerColor =
                  if (isActive) MaterialTheme.colorScheme.errorContainer
                  else MaterialTheme.colorScheme.secondaryContainer,
                contentColor =
                  if (isActive) MaterialTheme.colorScheme.onErrorContainer
                  else MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
            DetailMetaRow(
              label = "Started",
              value = formatLogDateTimeFull(session.startedAtMillis, is24Hour),
            )
            DetailMetaRow(
              label = if (isActive) "Scheduled End" else "Ended",
              value =
                when {
                  session.endedAtMillis != null ->
                    formatLogDateTimeFull(session.endedAtMillis, is24Hour)
                  session.plannedEndAtMillis != null ->
                    "${formatLogDateTimeFull(session.plannedEndAtMillis, is24Hour)} (Planned)"
                  else -> "When schedule window finishes"
                },
            )
            DetailMetaRow(
              label = "Filter List",
              value =
                buildString {
                  append(if (session.isBlocklistMode) "Specific App Blocking (Blocklist)" else "Allowlist")
                  if (session.listName.isNotBlank()) {
                    append(" • ")
                    append(session.listName)
                  }
                },
            )
            DetailMetaRow(
              label = "Triggers Logged",
              value = "$triggerCount lock / block ${if (triggerCount == 1) "event" else "events"}",
            )
          }
        }
      }

      item(key = "sort_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Event Timeline (${orderedEvents.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          FilterChip(
            selected = newestFirst,
            onClick = { newestFirst = !newestFirst },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.SwapVert,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = { Text(if (newestFirst) "Newest first" else "Chronological") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            modifier = Modifier.testTag("lock_log_sort_chip"),
          )
        }
      }

      items(orderedEvents, key = { "event_${it.id}" }) { event ->
        LockLogEventCard(
          event = event,
          context = context,
          is24Hour = is24Hour,
          modifier = Modifier.animateItem(),
        )
      }

      item(key = "detail_bottom_spacer") { Spacer(Modifier.height(16.dp)) }
    }

    BackToTopButton(
      visible = showBackToTop,
      onClick = { scope.launch { listState.animateScrollToItem(0) } },
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockLogEventCard(
  event: LockLogEventEntity,
  context: Context,
  is24Hour: Boolean,
  modifier: Modifier = Modifier,
) {
  val style = remember(event.triggerKind) { resolveTriggerVisual(event.triggerKind) }
  val sourceLabel = remember(event.sourceEvent) { formatSourceLabel(event.sourceEvent) }
  val resolvedAppName =
    remember(event.triggerPackage, event.triggerAppLabel) {
      when {
        !event.triggerAppLabel.isNullOrBlank() -> event.triggerAppLabel
        !event.triggerPackage.isNullOrBlank() ->
          runCatching {
            val info = context.packageManager.getApplicationInfo(event.triggerPackage, 0)
            context.packageManager.getApplicationLabel(info).toString()
          }.getOrNull() ?: event.triggerPackage
        else -> null
      }
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("lock_log_event_${event.id}"),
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
        Surface(
          shape = RoundedCornerShape(50),
          color = style.containerColor(MaterialTheme.colorScheme),
          contentColor = style.contentColor(MaterialTheme.colorScheme),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Icon(
              imageVector = style.icon,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = style.label,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
        Text(
          text = formatLogTimeOnly(event.occurredAtMillis, is24Hour, includeSeconds = true),
          style = MaterialTheme.typography.labelLarge,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      if (!event.triggerPackage.isNullOrBlank()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AppIconThumbnail(
            packageName = event.triggerPackage,
            contentDescription = resolvedAppName ?: event.triggerPackage,
            size = 36.dp,
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
              text = resolvedAppName ?: event.triggerPackage,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = event.triggerPackage,
              style = MaterialTheme.typography.bodySmall,
              fontFamily = FontFamily.Monospace,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = event.enforcementAction,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
          Text(
            text = sourceLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
        Text(
          text = formatLogDateOnly(event.occurredAtMillis),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.align(Alignment.CenterVertically),
        )
      }

      if (event.detail.isNotBlank()) {
        Text(
          text = event.detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun DetailMetaRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(end = 12.dp),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

private enum class TriggerBadgeTone {
  ERROR,
  PRIMARY,
  SECONDARY,
  TERTIARY,
  NEUTRAL,
}

private data class TriggerVisual(
  val label: String,
  val icon: ImageVector,
  val tone: TriggerBadgeTone,
) {
  fun containerColor(scheme: androidx.compose.material3.ColorScheme): Color =
    when (tone) {
      TriggerBadgeTone.ERROR -> scheme.errorContainer
      TriggerBadgeTone.PRIMARY -> scheme.primaryContainer
      TriggerBadgeTone.SECONDARY -> scheme.secondaryContainer
      TriggerBadgeTone.TERTIARY -> scheme.tertiaryContainer
      TriggerBadgeTone.NEUTRAL -> scheme.surfaceContainerHigh
    }

  fun contentColor(scheme: androidx.compose.material3.ColorScheme): Color =
    when (tone) {
      TriggerBadgeTone.ERROR -> scheme.onErrorContainer
      TriggerBadgeTone.PRIMARY -> scheme.onPrimaryContainer
      TriggerBadgeTone.SECONDARY -> scheme.onSecondaryContainer
      TriggerBadgeTone.TERTIARY -> scheme.onTertiaryContainer
      TriggerBadgeTone.NEUTRAL -> scheme.onSurfaceVariant
    }
}

private fun resolveTriggerVisual(triggerKind: String): TriggerVisual =
  when (triggerKind) {
    VaultLockRepository.LOG_TRIGGER_SESSION_STARTED ->
      TriggerVisual("Session Started", Icons.Filled.PlayArrow, TriggerBadgeTone.SECONDARY)
    VaultLockRepository.LOG_TRIGGER_SESSION_ENDED ->
      TriggerVisual("Session Ended", Icons.Filled.Stop, TriggerBadgeTone.NEUTRAL)
    VaultLockRepository.LOG_TRIGGER_LOCK_EXTENDED ->
      TriggerVisual("Duration Extended", Icons.Filled.Schedule, TriggerBadgeTone.SECONDARY)
    VaultLockRepository.LOG_TRIGGER_HOME_SCREEN ->
      TriggerVisual("Home Screen Entered", Icons.Filled.Home, TriggerBadgeTone.ERROR)
    VaultLockRepository.LOG_TRIGGER_DISALLOWED_APP ->
      TriggerVisual("Disallowed App Opened", Icons.Filled.Lock, TriggerBadgeTone.ERROR)
    VaultLockRepository.LOG_TRIGGER_SETTINGS_GUARD ->
      TriggerVisual("Android Settings Guarded", Icons.Filled.Shield, TriggerBadgeTone.TERTIARY)
    VaultLockRepository.LOG_TRIGGER_UNLOCK_CHECK ->
      TriggerVisual("Phone Unlocked", Icons.Filled.Lock, TriggerBadgeTone.ERROR)
    VaultLockRepository.LOG_TRIGGER_DEFERRED_CLOSE ->
      TriggerVisual("Locked on App Exit", Icons.Filled.Lock, TriggerBadgeTone.PRIMARY)
    VaultLockRepository.LOG_TRIGGER_MANUAL_LOCK ->
      TriggerVisual("Manual Screen Lock", Icons.Filled.Lock, TriggerBadgeTone.PRIMARY)
    VaultLockRepository.LOG_TRIGGER_SCHEDULE_START ->
      TriggerVisual("Schedule Window Started", Icons.Filled.Schedule, TriggerBadgeTone.PRIMARY)
    VaultLockRepository.LOG_TRIGGER_BOOT_RESUME ->
      TriggerVisual("Resumed After Boot", Icons.Filled.Lock, TriggerBadgeTone.TERTIARY)
    VaultLockRepository.LOG_TRIGGER_BLOCKED_POPUP ->
      TriggerVisual("Blocked App Popup", Icons.Filled.Shield, TriggerBadgeTone.TERTIARY)
    VaultLockRepository.LOG_TRIGGER_BLOCKED_HOME ->
      TriggerVisual("Blocked (Home Return)", Icons.Filled.Home, TriggerBadgeTone.TERTIARY)
    else ->
      TriggerVisual(triggerKind, Icons.Filled.History, TriggerBadgeTone.NEUTRAL)
  }

private fun formatSourceLabel(sourceEvent: String): String =
  when (sourceEvent) {
    VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED -> "Window Switch Event"
    VaultLockRepository.LOG_SOURCE_WINDOWS_CHANGED -> "Window Focus Change"
    VaultLockRepository.LOG_SOURCE_USER_PRESENT -> "Phone Unlock Event"
    VaultLockRepository.LOG_SOURCE_APP_CLOSED -> "App Exit Event"
    VaultLockRepository.LOG_SOURCE_USER_ACTION -> "User Action"
    VaultLockRepository.LOG_SOURCE_WIDGET_OR_TILE -> "Widget / Quick Menu"
    VaultLockRepository.LOG_SOURCE_SCHEDULE_ALARM -> "Schedule Alarm"
    VaultLockRepository.LOG_SOURCE_BOOT -> "Device Boot / Update"
    VaultLockRepository.LOG_SOURCE_TIMER_EXPIRED -> "Timer Expired"
    else -> sourceEvent
  }

private fun formatLogTimeOnly(
  millis: Long,
  is24Hour: Boolean,
  includeSeconds: Boolean,
): String {
  val pattern =
    when {
      is24Hour && includeSeconds -> "HH:mm:ss"
      is24Hour -> "HH:mm"
      includeSeconds -> "h:mm:ss a"
      else -> "h:mm a"
    }
  return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
}

private fun formatLogDateOnly(millis: Long): String =
  SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))

private fun formatLogDateTimeShort(millis: Long, is24Hour: Boolean): String {
  val pattern = if (is24Hour) "MMM d • HH:mm" else "MMM d • h:mm a"
  return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
}

private fun formatLogDateTimeFull(millis: Long, is24Hour: Boolean): String {
  val pattern = if (is24Hour) "MMM d, yyyy • HH:mm:ss" else "MMM d, yyyy • h:mm:ss a"
  return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
}

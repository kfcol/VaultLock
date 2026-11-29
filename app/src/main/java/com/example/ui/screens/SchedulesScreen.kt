package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllowlistScope
import com.example.data.ScheduleEntity
import com.example.domain.Weekday
import com.example.domain.formatMinutesAsTime
import com.example.ui.VaultLockUiState
import com.example.ui.components.FirstLockSafetyDialog
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.components.ZeroAllowedAppsWarningDialog
import kotlin.math.roundToInt

private sealed interface PendingFirstScheduleAction {
  data class Save(val schedule: ScheduleEntity, val copyAllowlist: Boolean) :
    PendingFirstScheduleAction

  data class Enable(val id: Long) : PendingFirstScheduleAction
}

private sealed interface SchedulePasswordGate {
  data class ToggleOff(val schedule: ScheduleEntity) : SchedulePasswordGate
  data class Delete(val schedule: ScheduleEntity) : SchedulePasswordGate
  data class SaveEdit(val updated: ScheduleEntity, val copyAllowlist: Boolean) :
    SchedulePasswordGate

  data object DeactivateAll : SchedulePasswordGate
}

private fun effectiveScheduleScopeKey(schedule: ScheduleEntity): String =
  if (schedule.isBlocklistMode) AllowlistScope.scheduleBlockedScopeKey(schedule.id)
  else AllowlistScope.scheduleScopeKey(schedule.id)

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
  onMarkFirstLockConfirmed: () -> Unit,
  onSetWarnZeroAllowedApps: (Boolean) -> Unit,
  onOpenSetup: () -> Unit,
  onOpenScheduleAllowlist: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var editingSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }
  var showEditor by remember { mutableStateOf(false) }

  val hasPassword = uiState.preferences.hasDeactivationPassword
  var passwordGate by remember { mutableStateOf<SchedulePasswordGate?>(null) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }
  var pendingFirstLockAction by remember { mutableStateOf<PendingFirstScheduleAction?>(null) }
  var pendingZeroWarningAction by remember { mutableStateOf<PendingFirstScheduleAction?>(null) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingSchedule =
            ScheduleEntity(
              label = "Sleep Vault",
              daysMask = Weekday.ALL_DAYS_MASK,
              startMinutes = 22 * 60,
              endMinutes = 7 * 60,
              enabled = true,
              lockAtStart = true,
              reminderMinutesBefore = 10,
              useCustomAllowlist = false,
              isBlocklistMode = false,
            )
          showEditor = true
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_schedule_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "Add schedule")
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(contentType = "header") {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Schedules",
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text =
                "Recurring windows evaluated live by the Accessibility Service. Choose Allowlist or Specific App Blocking per schedule.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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

        if (uiState.activeLockState.isAnyLockActive && hasPassword) {
          item(contentType = "deactivate_banner") {
            OutlinedButton(
              onClick = {
                passwordError = null
                passwordGate = SchedulePasswordGate.DeactivateAll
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
              SingleLineFitText(text = "Deactivate All Active Locks (Password)")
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
                    "Tap + to add a daily bedtime lock, deep work block, or specific app blocking window.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(
            items = uiState.schedules,
            key = { it.id },
            contentType = { "schedule_card" },
          ) { schedule ->
            val isActiveNow = uiState.activeScheduleIds.contains(schedule.id)
            val customKey = effectiveScheduleScopeKey(schedule)
            val customAppCount = uiState.allowedPackagesByScope[customKey]?.size ?: 0
            ScheduleCard(
              schedule = schedule,
              isActiveNow = isActiveNow,
              customProfileAppCount = customAppCount,
              onClick = {
                editingSchedule = schedule
                showEditor = true
              },
              onOpenCustomAllowlist = {
                onOpenScheduleAllowlist(customKey)
              },
              onToggle = { enabled ->
                if (!enabled && isActiveNow && hasPassword) {
                  passwordError = null
                  passwordGate = SchedulePasswordGate.ToggleOff(schedule)
                } else if (enabled &&
                  uiState.preferences.warnZeroAllowedApps &&
                  resolveScheduleAppCount(schedule, copyAllowlist = false, uiState = uiState) == 0
                ) {
                  pendingZeroWarningAction = PendingFirstScheduleAction.Enable(schedule.id)
                } else if (enabled && !uiState.preferences.hasConfirmedFirstLockWarning) {
                  pendingFirstLockAction = PendingFirstScheduleAction.Enable(schedule.id)
                } else {
                  onToggleSchedule(schedule.id, enabled)
                }
              },
              onDelete = {
                if (isActiveNow && hasPassword) {
                  passwordError = null
                  passwordGate = SchedulePasswordGate.Delete(schedule)
                } else {
                  onDeleteSchedule(schedule.id)
                }
              },
              modifier = Modifier.animateItem(),
            )
          }
        }

        item(contentType = "spacer") { Spacer(Modifier.height(72.dp)) }
      }
    }
  }

  if (showEditor && editingSchedule != null) {
    val currentInitial = editingSchedule!!
    val isEditingActive =
      currentInitial.id != 0L && uiState.activeScheduleIds.contains(currentInitial.id)
    val customAllowedCount =
      if (currentInitial.id != 0L) {
        uiState.allowedPackagesByScope[AllowlistScope.scheduleScopeKey(currentInitial.id)]?.size ?: 0
      } else {
        0
      }
    val customBlockedCount =
      if (currentInitial.id != 0L) {
        uiState.allowedPackagesByScope[AllowlistScope.scheduleBlockedScopeKey(currentInitial.id)]?.size
          ?: 0
      } else {
        0
      }

    ScheduleEditorDialog(
      initial = currentInitial,
      customAllowedCount = customAllowedCount,
      customBlockedCount = customBlockedCount,
      notificationsGranted = uiState.systemStatus.isNotificationsGranted,
      requiresPasswordToSave = isEditingActive && hasPassword,
      onOpenCustomAllowlist =
        if (currentInitial.id != 0L) {
          { blocklistMode ->
            showEditor = false
            val targetKey =
              if (blocklistMode) AllowlistScope.scheduleBlockedScopeKey(currentInitial.id)
              else AllowlistScope.scheduleScopeKey(currentInitial.id)
            onOpenScheduleAllowlist(targetKey)
          }
        } else {
          null
        },
      onDismiss = { showEditor = false },
      onSave = { updated, copyAllowlist ->
        if (isEditingActive && hasPassword) {
          showEditor = false
          passwordError = null
          passwordGate = SchedulePasswordGate.SaveEdit(updated, copyAllowlist)
        } else if (updated.enabled &&
          uiState.preferences.warnZeroAllowedApps &&
          resolveScheduleAppCount(updated, copyAllowlist = copyAllowlist, uiState = uiState) == 0
        ) {
          showEditor = false
          pendingZeroWarningAction = PendingFirstScheduleAction.Save(updated, copyAllowlist)
        } else if (updated.enabled && !uiState.preferences.hasConfirmedFirstLockWarning) {
          showEditor = false
          pendingFirstLockAction = PendingFirstScheduleAction.Save(updated, copyAllowlist)
        } else {
          onSaveSchedule(updated, copyAllowlist)
          showEditor = false
        }
      },
    )
  }

  val gate = passwordGate
  if (gate != null) {
    val (title, subtitle, confirmLabel) =
      when (gate) {
        is SchedulePasswordGate.ToggleOff ->
          Triple(
            "Turn Off Active Schedule",
            "\"${gate.schedule.label.ifBlank { "Focus Schedule" }}\" is currently active. Enter your deactivation password to turn it off.",
            "Turn Off",
          )
        is SchedulePasswordGate.Delete ->
          Triple(
            "Delete Active Schedule",
            "\"${gate.schedule.label.ifBlank { "Focus Schedule" }}\" is currently active. Enter your deactivation password to delete it.",
            "Delete",
          )
        is SchedulePasswordGate.SaveEdit ->
          Triple(
            "Modify Active Schedule",
            "\"${gate.updated.label.ifBlank { "Focus Schedule" }}\" is currently active. Enter your deactivation password to save changes.",
            "Save Changes",
          )
        SchedulePasswordGate.DeactivateAll ->
          Triple(
            "Deactivate All Locks",
            "Enter your deactivation password to stop all active Lock Now sessions and disable all active schedules.",
            "Deactivate All",
          )
      }

    VerifyPasswordDialog(
      title = title,
      subtitle = subtitle,
      confirmLabel = confirmLabel,
      isDestructive = true,
      errorMessage = passwordError,
      isVerifying = isVerifying,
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
          is SchedulePasswordGate.Delete ->
            onVerifyAndDeleteSchedule(gate.schedule, candidate, callback)
          is SchedulePasswordGate.SaveEdit ->
            onVerifyAndSaveSchedule(gate.updated, candidate, gate.copyAllowlist, callback)
          SchedulePasswordGate.DeactivateAll -> onVerifyAndDeactivateAll(candidate, callback)
        }
      },
    )
  }

  val zeroWarningAction = pendingZeroWarningAction
  if (zeroWarningAction != null) {
    val targetIsBlocklist =
      when (zeroWarningAction) {
        is PendingFirstScheduleAction.Save -> zeroWarningAction.schedule.isBlocklistMode
        is PendingFirstScheduleAction.Enable ->
          uiState.schedules.find { it.id == zeroWarningAction.id }?.isBlocklistMode == true
      }
    ZeroAllowedAppsWarningDialog(
      allowEmergencyAndKeyboards = uiState.preferences.allowEmergencyAndKeyboards,
      isBlocklistMode = targetIsBlocklist,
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
              onSaveSchedule(zeroWarningAction.schedule, zeroWarningAction.copyAllowlist)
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
    val (allowedForScheduleCount, isBlocklist) =
      when (firstAction) {
        is PendingFirstScheduleAction.Save ->
          resolveScheduleAppCount(firstAction.schedule, firstAction.copyAllowlist, uiState) to
            firstAction.schedule.isBlocklistMode
        is PendingFirstScheduleAction.Enable -> {
          val target = uiState.schedules.find { it.id == firstAction.id }
          if (target != null) {
            resolveScheduleAppCount(target, false, uiState) to target.isBlocklistMode
          } else {
            val count =
              if (uiState.preferences.separateAllowlists) uiState.scheduledAllowedPackages.size
              else uiState.lockNowAllowedPackages.size
            count to false
          }
        }
      }
    FirstLockSafetyDialog(
      actionSummary =
        when (firstAction) {
          is PendingFirstScheduleAction.Save ->
            "Activate schedule \"${firstAction.schedule.label.ifBlank { "Focus Schedule" }}\""
          is PendingFirstScheduleAction.Enable -> "Enable Lock Schedule"
        },
      allowedCount = allowedForScheduleCount,
      allowEmergencyAndKeyboards = uiState.preferences.allowEmergencyAndKeyboards,
      emergencyAndKeyboardCount = uiState.alwaysAllowedPackages.size,
      hasDeactivationPassword = uiState.preferences.hasDeactivationPassword,
      separateAllowlists = uiState.preferences.separateAllowlists,
      lockAtScheduleStart = uiState.preferences.lockAtScheduleStart,
      preferDeviceAdminLock = uiState.preferences.preferDeviceAdminLock,
      isBlocklistMode = isBlocklist,
      onConfirmYes = {
        onMarkFirstLockConfirmed()
        when (firstAction) {
          is PendingFirstScheduleAction.Save ->
            onSaveSchedule(firstAction.schedule, firstAction.copyAllowlist)
          is PendingFirstScheduleAction.Enable -> onToggleSchedule(firstAction.id, true)
        }
        pendingFirstLockAction = null
      },
      onDismissNo = { pendingFirstLockAction = null },
    )
  }
}

@Composable
private fun ScheduleCard(
  schedule: ScheduleEntity,
  isActiveNow: Boolean,
  customProfileAppCount: Int,
  onClick: () -> Unit,
  onOpenCustomAllowlist: () -> Unit,
  onToggle: (Boolean) -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor by
    animateColorAsState(
      targetValue =
        if (isActiveNow) MaterialTheme.colorScheme.tertiary
        else MaterialTheme.colorScheme.outlineVariant,
      animationSpec = tween(220),
      label = "schedule_card_border",
    )

  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick)
        .testTag("schedule_card_${schedule.id}"),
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
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = schedule.label.ifBlank { "Focus Schedule" },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isActiveNow) {
            StatusPill(
              text = "ACTIVE",
              containerColor = MaterialTheme.colorScheme.tertiaryContainer,
              contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
              dotColor = MaterialTheme.colorScheme.tertiary,
            )
          }
          if (schedule.isBlocklistMode) {
            StatusPill(
              text = "BLOCKLIST",
              containerColor = MaterialTheme.colorScheme.errorContainer,
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
              dotColor = MaterialTheme.colorScheme.error,
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_schedule_${schedule.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "Delete schedule",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = schedule.enabled,
            onCheckedChange = onToggle,
            modifier = Modifier.testTag("toggle_schedule_${schedule.id}"),
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SingleLineFitText(
          text =
            "${formatMinutesAsTime(schedule.startMinutes)} → ${formatMinutesAsTime(schedule.endMinutes)}",
          style = MaterialTheme.typography.titleLarge,
          color =
            if (schedule.enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (schedule.crossesMidnight) {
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
        modifier = Modifier.fillMaxWidth(),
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
                    if (selected && schedule.enabled) MaterialTheme.colorScheme.primary
                    else if (selected) MaterialTheme.colorScheme.surfaceContainerHigh
                    else MaterialTheme.colorScheme.surface
                  ),
            ) {
              SingleLineFitText(
                text = day.singleChar,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color =
                  if (selected && schedule.enabled) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      if (schedule.useCustomAllowlist) {
        Surface(
          onClick = onOpenCustomAllowlist,
          shape = RoundedCornerShape(10.dp),
          color =
            if (schedule.isBlocklistMode) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
          modifier = Modifier.testTag("schedule_custom_profile_chip_${schedule.id}"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Icon(
              imageVector = if (schedule.isBlocklistMode) Icons.Filled.Block else Icons.Filled.Apps,
              contentDescription = null,
              tint =
                if (schedule.isBlocklistMode) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(15.dp),
            )
            SingleLineFitText(
              text =
                if (schedule.isBlocklistMode) {
                  "Blocked Apps Profile ($customProfileAppCount) • Edit"
                } else {
                  "Custom App Profile ($customProfileAppCount apps) • Edit"
                },
              style = MaterialTheme.typography.labelMedium,
              color =
                if (schedule.isBlocklistMode) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      if (schedule.reminderMinutesBefore > 0) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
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
  customAllowedCount: Int,
  customBlockedCount: Int,
  notificationsGranted: Boolean,
  requiresPasswordToSave: Boolean,
  onOpenCustomAllowlist: ((isBlocklistMode: Boolean) -> Unit)?,
  onDismiss: () -> Unit,
  onSave: (ScheduleEntity, Boolean) -> Unit,
) {
  var label by remember { mutableStateOf(initial.label) }
  var daysMask by remember { mutableIntStateOf(initial.daysMask) }
  var startMinutes by remember { mutableIntStateOf(initial.startMinutes) }
  var endMinutes by remember { mutableIntStateOf(initial.endMinutes) }
  var lockAtStart by remember { mutableStateOf(initial.lockAtStart) }
  var reminderMinutesBefore by remember { mutableIntStateOf(initial.reminderMinutesBefore.coerceIn(0, 120)) }
  var isBlocklistMode by remember { mutableStateOf(initial.isBlocklistMode) }
  var useCustomAllowlist by remember { mutableStateOf(initial.useCustomAllowlist) }
  val activeCustomCount = if (isBlocklistMode) customBlockedCount else customAllowedCount
  var copyCurrentOnEnable by remember(isBlocklistMode) { mutableStateOf(activeCustomCount == 0) }
  var pickingStart by remember { mutableStateOf<Boolean?>(null) }

  val reminderPresets = listOf(0, 5, 10, 15, 30, 60)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (initial.id == 0L) "New Lock Schedule" else "Edit Lock Schedule",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        if (requiresPasswordToSave) {
          Text(
            text = "This schedule is currently active — saving edits will require your deactivation password.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
          )
        }

        OutlinedTextField(
          value = label,
          onValueChange = { label = it },
          label = { Text("Schedule Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("schedule_label_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = { pickingStart = true },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              SingleLineFitText("Start", style = MaterialTheme.typography.labelSmall)
              SingleLineFitText(
                formatMinutesAsTime(startMinutes),
                style = MaterialTheme.typography.titleMedium,
              )
            }
          }
          OutlinedButton(
            onClick = { pickingStart = false },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              SingleLineFitText("End", style = MaterialTheme.typography.labelSmall)
              SingleLineFitText(
                formatMinutesAsTime(endMinutes),
                style = MaterialTheme.typography.titleMedium,
              )
            }
          }
        }

        if (startMinutes > endMinutes) {
          Text(
            text = "Crosses midnight: active until ${formatMinutesAsTime(endMinutes)} the following morning.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            TextButton(onClick = { daysMask = Weekday.ALL_DAYS_MASK }) {
              SingleLineFitText("Every day")
            }
            TextButton(onClick = { daysMask = Weekday.WEEKDAYS_MASK }) {
              SingleLineFitText("Weekdays")
            }
            TextButton(onClick = { daysMask = Weekday.WEEKENDS_MASK }) {
              SingleLineFitText("Weekends")
            }
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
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

        // Locking Mode Selector (Allowlist vs Specific App Blocking)
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("Locking Mode", style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              SegmentedButton(
                selected = !isBlocklistMode,
                onClick = { isBlocklistMode = false },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                label = { SingleLineFitText("Allowlist") },
                modifier = Modifier.testTag("schedule_mode_allowlist"),
              )
              SegmentedButton(
                selected = isBlocklistMode,
                onClick = { isBlocklistMode = true },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                label = { SingleLineFitText("Block Specific") },
                modifier = Modifier.testTag("schedule_mode_blocklist"),
              )
            }
            Text(
              text =
                if (isBlocklistMode) {
                  "Specific App Blocking: use your entire phone like normal except the specific apps on this schedule's blocklist."
                } else {
                  "Allowlist: only allowed apps work during this schedule; all others lock the screen."
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Per-Schedule App Profile configuration
        Surface(
          shape = RoundedCornerShape(14.dp),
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
              Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = if (isBlocklistMode) Icons.Filled.Block else Icons.Filled.Apps,
                    contentDescription = null,
                    tint =
                      if (isBlocklistMode) MaterialTheme.colorScheme.error
                      else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text("Custom App Profile", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                  text =
                    when {
                      useCustomAllowlist && isBlocklistMode ->
                        "This schedule uses its own dedicated blocked apps list."
                      useCustomAllowlist ->
                        "This schedule uses its own dedicated allowlist."
                      isBlocklistMode ->
                        "Uses your shared Scheduled Blocked list."
                      else ->
                        "Uses your shared or global Scheduled allowlist."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = useCustomAllowlist,
                onCheckedChange = { useCustomAllowlist = it },
                modifier = Modifier.testTag("schedule_custom_profile_switch"),
              )
            }

            AnimatedVisibility(
              visible = useCustomAllowlist,
              enter = fadeIn() + expandVertically(),
              exit = fadeOut() + shrinkVertically(),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (activeCustomCount == 0) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                      Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { copyCurrentOnEnable = !copyCurrentOnEnable },
                  ) {
                    Checkbox(
                      checked = copyCurrentOnEnable,
                      onCheckedChange = { copyCurrentOnEnable = it },
                    )
                    Text(
                      text =
                        if (isBlocklistMode) "Copy currently blocked apps into this profile"
                        else "Copy currently allowed apps into this profile",
                      style = MaterialTheme.typography.bodySmall,
                    )
                  }
                }
                if (onOpenCustomAllowlist != null &&
                  initial.useCustomAllowlist &&
                  initial.isBlocklistMode == isBlocklistMode
                ) {
                  OutlinedButton(
                    onClick = { onOpenCustomAllowlist(isBlocklistMode) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("schedule_edit_custom_apps_button"),
                  ) {
                    Icon(
                      imageVector = if (isBlocklistMode) Icons.Filled.Block else Icons.Filled.Apps,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    SingleLineFitText(
                      text =
                        if (isBlocklistMode) "Edit Blocked Apps ($activeCustomCount)"
                        else "Edit Custom Apps ($activeCustomCount)"
                    )
                  }
                } else {
                  Text(
                    text = "After saving, configure this schedule's apps in the Apps tab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }

        // Pre-Lockdown Reminder configuration
        Surface(
          shape = RoundedCornerShape(14.dp),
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
                  modifier = Modifier.size(18.dp),
                )
                Text("Pre-Lock Reminder", style = MaterialTheme.typography.titleMedium)
              }
              Text(
                text =
                  if (reminderMinutesBefore == 0) "Off"
                  else "${formatReminderLabel(reminderMinutesBefore)} before",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.testTag("reminder_value_text"),
              )
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              for (preset in reminderPresets) {
                FilterChip(
                  selected = reminderMinutesBefore == preset,
                  onClick = { reminderMinutesBefore = preset },
                  label = { Text(if (preset == 0) "Off" else formatReminderLabel(preset)) },
                  modifier = Modifier.testTag("reminder_preset_$preset"),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              IconButton(
                onClick = { reminderMinutesBefore = (reminderMinutesBefore - 1).coerceAtLeast(0) },
                modifier = Modifier.testTag("reminder_decrease_button"),
              ) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease reminder by 1 minute")
              }
              Slider(
                value = reminderMinutesBefore.toFloat(),
                onValueChange = { reminderMinutesBefore = it.roundToInt().coerceIn(0, 120) },
                valueRange = 0f..120f,
                modifier = Modifier.weight(1f),
              )
              IconButton(
                onClick = { reminderMinutesBefore = (reminderMinutesBefore + 1).coerceAtMost(120) },
                modifier = Modifier.testTag("reminder_increase_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = "Increase reminder by 1 minute")
              }
            }

            if (reminderMinutesBefore > 0 && !notificationsGranted) {
              Text(
                text = "Notifications are currently disabled — grant permission in Setup to receive alerts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Lock right at start time", style = MaterialTheme.typography.bodyLarge)
            Text(
              "Uses AlarmManager to lock immediately even if screen is already open.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = lockAtStart, onCheckedChange = { lockAtStart = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            initial.copy(
              label = label.trim().ifBlank { "Focus Schedule" },
              daysMask = if (daysMask == 0) Weekday.ALL_DAYS_MASK else daysMask,
              startMinutes = startMinutes,
              endMinutes = endMinutes,
              lockAtStart = lockAtStart,
              reminderMinutesBefore = reminderMinutesBefore.coerceIn(0, 120),
              useCustomAllowlist = useCustomAllowlist,
              isBlocklistMode = isBlocklistMode,
            ),
            useCustomAllowlist && activeCustomCount == 0 && copyCurrentOnEnable,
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

  val isPickingStart = pickingStart
  if (isPickingStart != null) {
    val initialMin = if (isPickingStart) startMinutes else endMinutes
    val timeState =
      rememberTimePickerState(
        initialHour = initialMin / 60,
        initialMinute = initialMin % 60,
        is24Hour = false,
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

private fun formatReminderLabel(minutes: Int): String {
  val hrs = minutes / 60
  val mins = minutes % 60
  return when {
    hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
    hrs > 0 -> "${hrs}h"
    else -> "${mins}m"
  }
}

private fun resolveScheduleAppCount(
  schedule: ScheduleEntity,
  copyAllowlist: Boolean,
  uiState: VaultLockUiState,
): Int {
  val sharedOrScheduledCount =
    when {
      schedule.isBlocklistMode && uiState.preferences.separateAllowlists ->
        uiState.scheduledBlockedPackages.size
      schedule.isBlocklistMode -> uiState.lockNowBlockedPackages.size
      uiState.preferences.separateAllowlists -> uiState.scheduledAllowedPackages.size
      else -> uiState.lockNowAllowedPackages.size
    }
  val customKey = effectiveScheduleScopeKey(schedule)
  return when {
    schedule.useCustomAllowlist && copyAllowlist -> sharedOrScheduledCount
    schedule.useCustomAllowlist && schedule.id != 0L ->
      uiState.allowedPackagesByScope[customKey]?.size ?: 0
    schedule.useCustomAllowlist -> 0
    else -> sharedOrScheduledCount
  }
}

package com.example.ui.screens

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllowlistScope
import com.example.data.AppListEntity
import com.example.data.InstalledAppInfo
import com.example.data.ScheduleEntity
import com.example.domain.LockEvaluator
import com.example.domain.MAX_SCHEDULE_EXTRA_DAYS
import com.example.domain.Weekday
import com.example.domain.formatDurationCompact
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.RequiredPasswordKind
import com.example.domain.formatDurationHuman
import com.example.domain.formatMinutesAsTime
import com.example.domain.resolveIs24Hour
import com.example.ui.VaultLockUiState
import com.example.ui.components.AccountabilityWarningDialog
import com.example.ui.components.AppListEditorDialog
import com.example.ui.components.AppListPickerDialog
import com.example.ui.components.BackToTopButton
import com.example.ui.components.FirstLockSafetyDialog
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.components.ZeroAllowedAppsWarningDialog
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

  data class UpdateList(
    val listId: Long,
    val name: String,
    val isBlocklistMode: Boolean,
    val packages: Set<String>,
    val setAsDefault: Boolean,
    override val isAccountability: Boolean,
    val protectedBySchedule: Boolean,
  ) : SchedulePasswordGate

  data class DeactivateAll(override val isAccountability: Boolean) : SchedulePasswordGate
}

private data class ResolvedScheduleListInfo(
  val list: AppListEntity?,
  val isBlocklistMode: Boolean,
  val appCount: Int,
  val isUsingDefaultFallback: Boolean,
)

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

  val hasPassword = uiState.preferences.hasDeactivationPassword
  val requiresPasswordForActiveSchedule =
    hasPassword && uiState.preferences.requirePasswordToDisableActiveSchedule
  var passwordGate by remember { mutableStateOf<SchedulePasswordGate?>(null) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }
  var pendingFirstLockAction by remember { mutableStateOf<PendingFirstScheduleAction?>(null) }
  var pendingZeroWarningAction by remember { mutableStateOf<PendingFirstScheduleAction?>(null) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    floatingActionButton = {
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
    },
  ) { innerPadding ->
    val scheduleListState = rememberLazyListState()
    val scheduleScope = rememberCoroutineScope()
    var lastAppliedResetToken by rememberSaveable { mutableIntStateOf(scrollResetToken) }

    LaunchedEffect(scrollResetToken) {
      if (scrollResetToken != lastAppliedResetToken) {
        lastAppliedResetToken = scrollResetToken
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

    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        state = scheduleListState,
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
                "Recurring windows evaluated live by the Accessibility Service. Attach an Allowlist or Blocklist to each schedule.",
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
        } else {
          items(
            items = uiState.schedules,
            key = { it.id },
            contentType = { "schedule_card" },
          ) { schedule ->
            val isMultiDayDisabled =
              schedule.isMultiDay && !uiState.preferences.allowExtendedLockDuration
            val isActiveNow =
              !isMultiDayDisabled && uiState.activeScheduleIds.contains(schedule.id)
            val resolvedInfo = resolveScheduleListInfo(schedule, uiState)
            val isAccountabilityProtected =
              AccountabilityLockPolicy.isScheduleProtected(uiState.preferences, schedule)
            ScheduleCard(
              schedule = schedule,
              isActiveNow = isActiveNow,
              isMultiDayDisabled = isMultiDayDisabled,
              isAccountabilityProtected = isAccountabilityProtected,
              resolvedListInfo = resolvedInfo,
              is24Hour = is24Hour,
              onClick = {
                if (isMultiDayDisabled) {
                  showEnableMultiDayDialog = true
                } else {
                  editingSchedule = schedule
                  showEditor = true
                }
              },
              onToggle = { enabled ->
                if (isMultiDayDisabled) {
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
                if (isActiveNow) {
                  activeScheduleBlockedDelete = schedule
                } else {
                  pendingDeleteSchedule = schedule
                }
              },
              modifier = Modifier.animateItem(),
            )
          }
        }

        item(contentType = "spacer") { Spacer(Modifier.height(72.dp)) }
      }

      BackToTopButton(
        visible = showBackToTop,
        onClick = { scheduleScope.launch { scheduleListState.animateScrollToItem(0) } },
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
      )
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
      onRequestListUpdate = { listId, name, isBlocklistMode, packages, setAsDefault, _ ->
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
            )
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
      }

    VerifyPasswordDialog(
      title = title,
      subtitle = subtitle,
      confirmLabel = confirmLabel,
      isDestructive = true,
      isAccountabilityPassword = isAcc,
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
          is SchedulePasswordGate.SaveEdit ->
            onVerifyAndSaveSchedule(gate.updated, candidate, false, callback)
          is SchedulePasswordGate.DeleteSchedule ->
            onVerifyAndDeleteSchedule(gate.schedule, candidate, callback)
          is SchedulePasswordGate.UpdateList ->
            onVerifyAndUpdateAppList(
              gate.listId,
              gate.name,
              gate.isBlocklistMode,
              gate.packages,
              gate.setAsDefault,
              candidate,
              callback,
            )
          is SchedulePasswordGate.DeactivateAll -> onVerifyAndDeactivateAll(candidate, callback)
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
  onClick: () -> Unit,
  onToggle: (Boolean) -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          isMultiDayDisabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
          isActiveNow -> MaterialTheme.colorScheme.tertiary
          isAccountabilityProtected -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
          else -> MaterialTheme.colorScheme.outlineVariant
        },
      animationSpec = tween(220),
      label = "schedule_card_border",
    )
  val effectivelyEnabled = schedule.enabled && !isMultiDayDisabled
  val contentAlpha = if (isMultiDayDisabled) 0.48f else 1f

  Surface(
    shape = MaterialTheme.shapes.medium,
    color =
      if (isMultiDayDisabled) MaterialTheme.colorScheme.surfaceContainerLow
      else MaterialTheme.colorScheme.surfaceContainer,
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
        Column(
          modifier = Modifier.weight(1f).alpha(contentAlpha),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = schedule.label.ifBlank { "Schedule" },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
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
              StatusPill(
                text = if (resolvedListInfo.isBlocklistMode) "BLOCKLIST" else "ALLOWLIST",
                containerColor =
                  if (resolvedListInfo.isBlocklistMode) MaterialTheme.colorScheme.errorContainer
                  else MaterialTheme.colorScheme.secondaryContainer,
                contentColor =
                  if (resolvedListInfo.isBlocklistMode) MaterialTheme.colorScheme.onErrorContainer
                  else MaterialTheme.colorScheme.onSecondaryContainer,
                dotColor =
                  if (resolvedListInfo.isBlocklistMode) MaterialTheme.colorScheme.error
                  else MaterialTheme.colorScheme.secondary,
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

        Row(verticalAlignment = Alignment.CenterVertically) {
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
  is24Hour: Boolean,
  requiresPasswordToSave: Boolean,
  savePasswordNotice: String? = null,
  showAccountabilityLockOption: Boolean = false,
  blockDeactivationForSchedules: Boolean = true,
  onCheckListRequiresPassword: (Long) -> Boolean = { false },
  onOpenSettings: () -> Unit,
  onOpenDrawerOrganizer: (Long) -> Unit,
  onCreateAppList: (String, Boolean, Set<String>, Boolean, (Long) -> Unit) -> Unit,
  onRequestListUpdate: (Long, String, Boolean, Set<String>, Boolean, Boolean) -> Unit,
  onDismiss: () -> Unit,
  onSave: (ScheduleEntity) -> Unit,
) {
  var label by remember(initial.id) { mutableStateOf(initial.label) }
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
            text =
              savePasswordNotice
                ?: "This schedule is currently active — saving edits will require your deactivation password.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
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
                formatMinutesAsTime(startMinutes, is24Hour),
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
                formatMinutesAsTime(endMinutes, is24Hour),
                style = MaterialTheme.typography.titleMedium,
              )
            }
          }
        }

        if (startMinutes > endMinutes && extraDays == 0) {
          Text(
            text =
              "Crosses midnight: active until ${formatMinutesAsTime(endMinutes, is24Hour)} the following morning.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        val previewTotalMinutes =
          extraDays * 1440 + LockEvaluator.baseWindowMinutes(startMinutes, endMinutes)
        if (allowExtendedLockDuration) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border =
              BorderStroke(
                1.dp,
                if (extraDays > 0) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
              ),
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
                Column(modifier = Modifier.weight(1f)) {
                  Text("Multi-Day Window", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text =
                      if (extraDays > 0) {
                        "Extends past the end time by +$extraDays day${if (extraDays == 1) "" else "s"}."
                      } else {
                        "Add extra days to span more than 24 hours."
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = "Total: ${formatDurationHuman(previewTotalMinutes)}",
                  style = MaterialTheme.typography.labelLarge,
                  color =
                    if (extraDays > 0) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.testTag("schedule_total_duration_text"),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(
                  onClick = { extraDays = (extraDays - 1).coerceAtLeast(0) },
                  enabled = extraDays > 0,
                  modifier = Modifier.testTag("schedule_extra_days_minus"),
                ) {
                  Icon(Icons.Filled.Remove, contentDescription = "Decrease extra days")
                }
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color =
                    if (extraDays > 0) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                ) {
                  Text(
                    text = "+${extraDays}d",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color =
                      if (extraDays > 0) MaterialTheme.colorScheme.onTertiaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                      Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                        .testTag("schedule_extra_days_value"),
                  )
                }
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
        } else {
          Surface(
            onClick = {
              onDismiss()
              onOpenSettings()
            },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier =
              Modifier.fillMaxWidth().testTag("schedule_editor_enable_multiday_link"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Multi-day schedules (over 24h) • Enable in Advanced Settings",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
              )
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Advanced Settings",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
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

        // Allowlist / Blocklist Assignment Card
        Surface(
          onClick = { showListPicker = true },
          shape = RoundedCornerShape(14.dp),
          color =
            when {
              resolvedList == null -> MaterialTheme.colorScheme.surfaceContainerHigh
              resolvedList.isBlocklistMode ->
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f)
              else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
            },
          border = BorderStroke(1.5.dp, resolvedAccent.copy(alpha = 0.8f)),
          modifier = Modifier.fillMaxWidth().testTag("schedule_select_list_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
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
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Allowlist / Blocklist",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = resolvedList?.name ?: "Add Allowlist or Blocklist",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (resolvedList != null) {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  StatusPill(
                    text = if (resolvedList.isBlocklistMode) "BLOCKLIST" else "ALLOWLIST",
                    containerColor =
                      if (resolvedList.isBlocklistMode) MaterialTheme.colorScheme.errorContainer
                      else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor =
                      if (resolvedList.isBlocklistMode) MaterialTheme.colorScheme.onErrorContainer
                      else MaterialTheme.colorScheme.onSecondaryContainer,
                    dotColor = resolvedAccent,
                  )
                  if (isUsingDefault) {
                    StatusPill(
                      text = "DEFAULT",
                      containerColor = MaterialTheme.colorScheme.primaryContainer,
                      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
                Text(
                  text =
                    if (resolvedList.isBlocklistMode) "$resolvedCount blocked • Tap to switch or create"
                    else "$resolvedCount allowed • Tap to switch or create",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                Text(
                  text = "Create a new allowlist/blocklist or choose an existing one.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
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
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                  text = "Accountability Lock",
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text =
                    "Require your Accountability Password anytime to turn off, edit, or delete this schedule (and its linked app list).",
                  style = MaterialTheme.typography.bodySmall,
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
      onCreateAndEditDrawerLayout = { name, isBlocklistMode, packages, setAsDefault ->
        showCreateListEditor = false
        onCreateAppList(name, isBlocklistMode, packages, setAsDefault) { newId ->
          selectedListId = newId
          onOpenDrawerOrganizer(newId)
        }
      },
      onDismiss = { showCreateListEditor = false },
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
      onEditDrawerLayout = { listId ->
        editingList = null
        onOpenDrawerOrganizer(listId)
      },
      onDismiss = { editingList = null },
      onSave = { name, isBlocklistMode, packages, setAsDefault ->
        editingList = null
        onRequestListUpdate(
          targetEditList.id,
          name,
          isBlocklistMode,
          packages,
          setAsDefault,
          needsPwd,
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
    return ResolvedScheduleListInfo(
      list = resolvedList,
      isBlocklistMode = resolvedList.isBlocklistMode,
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
  return ResolvedScheduleListInfo(
    list = null,
    isBlocklistMode = schedule.isBlocklistMode,
    appCount = legacyCount,
    isUsingDefaultFallback = false,
  )
}

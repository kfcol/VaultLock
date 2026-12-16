package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FaceRetouchingOff
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsPaused
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BlocklistBlockAction
import com.example.data.NotificationMuteMode
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.AlwaysAllowedPackages
import com.example.domain.PermissionStatusHelper
import com.example.domain.formatClockHour
import com.example.domain.resolveIs24Hour
import com.example.ui.VaultLockUiState
import com.example.ui.components.AccountabilityLockSettingsCard
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.BackToTopButton
import com.example.ui.components.ConfigurePasswordDialog
import com.example.ui.components.PermissionRequirementDialog
import com.example.ui.components.PermissionRequirementKind
import com.example.ui.components.PermissionRequirementRequest
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvancedSettingsScreen(
  uiState: VaultLockUiState,
  onBack: () -> Unit,
  onOpenSetup: () -> Unit,
  onSetAllowExtendedLockDuration: (Boolean) -> Unit,
  onVerifyAndDisableExtendedLockDuration: (String, (String?) -> Unit) -> Unit,
  onSetAllowEmergencyAndKeyboards: (Boolean) -> Unit,
  onVerifyAndEnableEmergencyAndKeyboards: (String, (String?) -> Unit) -> Unit,
  onSetDisableFaceUnlockWhileLocked: (Boolean) -> Unit,
  onSetGuardAndroidSettings: (Boolean) -> Unit,
  onSetLockAtScheduleStart: (Boolean) -> Unit,
  onSetRequirePasswordToDisableActiveSchedule: (Boolean) -> Unit,
  onVerifyAndDisableActiveSchedulePassword: (String, (String?) -> Unit) -> Unit,
  onSetPreferDeviceAdminLock: (Boolean) -> Unit,
  onSetCooldownMillis: (Long) -> Unit,
  onSetBlocklistBlockAction: (BlocklistBlockAction) -> Unit,
  onSetAllowUnprotectedBlockedPopupDeactivate: (Boolean) -> Unit,
  onSetOrChangeDeactivationPassword: (String?, String, (String?) -> Unit) -> Unit,
  onDisableDeactivationPassword: (String, (String?) -> Unit) -> Unit,
  onSetNotificationMuteMode: (NotificationMuteMode) -> Unit = {},
  onSetDailyBudgetResetHour: (Int) -> Unit = {},
  onSetExternalAutomation: (Boolean, String) -> Unit = { _, _ -> },
  onOpenContentFilters: () -> Unit = {},
  onOpenContextTriggers: () -> Unit = {},
  onOpenSecurityAudit: () -> Unit = {},
  blockedSettingsPagesCount: Int = 0,
  onOpenBlockedSettingsPages: () -> Unit = {},
  isAdvancedUnlockedViaAppLockGate: Boolean = false,
  onOpenAccountabilitySettings: () -> Unit = {},
  onSetAccountabilityLockEnabled: (Boolean) -> Unit = {},
  onVerifyAndDisableAccountabilityLock: (String, (String?) -> Unit) -> Unit = { _, cb -> cb(null) },
  onVerifyAccountabilityPassword: (String, (String?) -> Unit) -> Unit = { _, cb -> cb(null) },
  onVerifyAccountabilityToken: ((String, Boolean, (String?, String?) -> Unit) -> Unit)? = null,
  onShowMessage: (String) -> Unit = {},
  scrollTo: String? = null,
  onNotifySettingsSaved: () -> Unit = {},
  onOpenLockEventLog: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isAnyLockActive = uiState.activeLockState.isAnyLockActive
  val hasPassword = uiState.preferences.hasDeactivationPassword
  val isDeactivationPaused = AccountabilityLockPolicy.isDeactivationPasswordPaused(uiState.preferences)
  val allowExtendedDuration = uiState.preferences.allowExtendedLockDuration
  val hasActiveMultiDaySchedule =
    uiState.schedules.any { it.isMultiDay && uiState.activeScheduleIds.contains(it.id) }
  val allowEmergency = uiState.preferences.allowEmergencyAndKeyboards
  val disableFaceUnlock = uiState.preferences.disableFaceUnlockWhileLocked
  val guardSettings = uiState.preferences.guardAndroidSettings

  var showConfigurePasswordDialog by remember { mutableStateOf(false) }
  var configurePasswordError by remember { mutableStateOf<String?>(null) }
  var isSavingPassword by remember { mutableStateOf(false) }
  var showDisablePasswordDialog by remember { mutableStateOf(false) }
  var showPreAllowedPackagesDialog by remember { mutableStateOf(false) }
  var showVerifyEmergencyEnable by remember { mutableStateOf(false) }
  var showVerifyDisableSchedulePassword by remember { mutableStateOf(false) }
  var showVerifyDisableExtendedDuration by remember { mutableStateOf(false) }
  var verifyPasswordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }
  var pendingAccountabilityGate by remember { mutableStateOf<PendingAccountabilityGate?>(null) }
  var accGateError by remember { mutableStateOf<String?>(null) }
  var isAccGateVerifying by remember { mutableStateOf(false) }
  var pendingPermissionRequest by remember { mutableStateOf<PermissionRequirementRequest?>(null) }
  var modifiedSettings by remember { mutableStateOf(false) }

  val prefs = uiState.preferences
  var automationSecretInput by remember(prefs.externalAutomationSecret) {
    mutableStateOf(prefs.externalAutomationSecret)
  }
  val is24Hour = resolveIs24Hour(context, prefs.timeFormatPreference)
  val lockDisableExtended =
    allowExtendedDuration &&
      AccountabilityLockPolicy.requiresAccountabilityToDisableExtendedDuration(prefs)
  val lockEnableEmergency =
    !allowEmergency &&
      AccountabilityLockPolicy.requiresAccountabilityToEnableEmergencyAndKeyboards(prefs)
  val lockDisableFaceUnlock =
    disableFaceUnlock &&
      AccountabilityLockPolicy.requiresAccountabilityToDisableFaceUnlockGuard(prefs)
  val lockDisableSettingsGuard =
    guardSettings && AccountabilityLockPolicy.requiresAccountabilityToDisableSettingsGuard(prefs)
  val lockDisableLockAtStart =
    prefs.lockAtScheduleStart &&
      AccountabilityLockPolicy.requiresAccountabilityToDisableLockAtScheduleStart(prefs)
  val lockDeactivationControls =
    AccountabilityLockPolicy.requiresAccountabilityForDeactivationPasswordChange(prefs)
  val lockDisableActiveSchedPwd =
    prefs.requirePasswordToDisableActiveSchedule &&
      AccountabilityLockPolicy.requiresAccountabilityToDisableActiveSchedulePassword(prefs)
  val lockEnableUnprotectedPopup =
    !prefs.allowUnprotectedBlockedPopupDeactivate &&
      AccountabilityLockPolicy.requiresAccountabilityToEnableUnprotectedBlockedPopup(prefs)

  fun requestAccountabilityApproval(
    title: String,
    subtitle: String,
    confirmLabel: String = "Confirm",
    isDestructive: Boolean = true,
    onApproved: () -> Unit,
  ) {
    accGateError = null
    isAccGateVerifying = false
    pendingAccountabilityGate =
      PendingAccountabilityGate(
        title = title,
        subtitle = subtitle,
        confirmLabel = confirmLabel,
        isDestructive = isDestructive,
        onApproved = onApproved,
      )
  }
  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val showBackToTop by remember {
    derivedStateOf {
      listState.firstVisibleItemIndex >= 2 ||
        (listState.firstVisibleItemIndex >= 1 && listState.firstVisibleItemScrollOffset > 180)
    }
  }
  var highlightedId by remember { mutableStateOf<String?>(null) }

  val handleBack = {
    if (modifiedSettings) {
      modifiedSettings = false
      onNotifySettingsSaved()
    }
    onBack()
  }

  BackHandler(onBack = handleBack)

  val scrollTarget =
    remember(scrollTo) {
      when (scrollTo) {
        "deactivation_password" -> 1 to 0
        "accountability_lock" -> 2 to 0
        "extended_duration" -> 3 to 0
        "pre_allowed_exemptions" -> 4 to 0
        "face_unlock_guard" -> 5 to 0
        "guard_android_settings" -> 5 to 220
        "blocked_settings_pages" -> 5 to 360
        "schedule_auto_lock" -> 6 to 0
        "require_password_disable_active_schedule" -> 6 to 180
        "blocklist_block_action" -> 7 to 0
        "blocked_popup_early_deactivate" -> 7 to 260
        "notification_mute" -> 8 to 0
        "daily_budget_reset" -> 9 to 0
        "lock_engine" -> 10 to 0
        "external_automation" -> 11 to 0
        "content_filters" -> 12 to 0
        "context_triggers" -> 13 to 0
        "security_audit" -> 14 to 0
        "lock_event_log" -> 15 to 0
        else -> null
      }
    }

  LaunchedEffect(scrollTarget) {
    if (scrollTarget != null) {
      listState.animateScrollToItem(scrollTarget.first, scrollTarget.second)
      highlightedId = scrollTo
    }
  }

  LaunchedEffect(highlightedId) {
    if (highlightedId != null) {
      delay(1600L)
      highlightedId = null
    }
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      state = listState,
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "top_bar", contentType = "top_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = handleBack,
            modifier = Modifier.testTag("advanced_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Settings",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Advanced Settings",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Passwords, Accountability Lock, DND notification snoozing, web filters, triggers & audit.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // 0. Deactivation Password
      item(key = "deactivation_password", contentType = "deactivation_password_card") {
        val isHighlighted = highlightedId == "deactivation_password"
        val cardBorder by
          animateColorAsState(
            targetValue =
              when {
                isHighlighted -> MaterialTheme.colorScheme.primary
                hasPassword -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant
              },
            animationSpec = tween(220),
            label = "password_card_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth(),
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.Key,
                  contentDescription = null,
                  tint =
                    if (hasPassword) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "Deactivation Password",
                  style = MaterialTheme.typography.titleMedium,
                )
              }

              StatusPill(
                text =
                  when {
                    isDeactivationPaused && hasPassword -> "PAUSED"
                    isAnyLockActive && hasPassword -> "LOCKED"
                    hasPassword -> "ENABLED"
                    else -> "OFF"
                  },
                containerColor =
                  when {
                    isDeactivationPaused && hasPassword -> MaterialTheme.colorScheme.tertiaryContainer
                    isAnyLockActive && hasPassword -> MaterialTheme.colorScheme.errorContainer
                    hasPassword -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                  },
                contentColor =
                  when {
                    isDeactivationPaused && hasPassword -> MaterialTheme.colorScheme.onTertiaryContainer
                    isAnyLockActive && hasPassword -> MaterialTheme.colorScheme.onErrorContainer
                    hasPassword -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  },
                dotColor =
                  when {
                    isDeactivationPaused && hasPassword -> MaterialTheme.colorScheme.tertiary
                    isAnyLockActive && hasPassword -> MaterialTheme.colorScheme.error
                    hasPassword -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  },
              )
            }

            Text(
              text =
                "Allows deactivating all active locks and schedules from the notification drawer or inside Allagí, and blocks turning off active locks or schedules without the password.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (isDeactivationPaused) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth().testTag("deactivation_password_paused_banner"),
              ) {
                Text(
                  text =
                    if (hasPassword) {
                      "Temporarily paused by App Accountability Lock. Your saved password is preserved and will automatically resume when App Accountability Lock (or its pause toggle) is turned off."
                    } else {
                      "App Accountability Lock is currently pausing Deactivation Password checks and requiring your Accountability Password instead."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }

            if (isAnyLockActive) {
              Text(
                text =
                  "Locked while an active lock session or schedule is running. You cannot set, change, or turn off the password right now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("password_locked_notice"),
              )
            }

            if (lockDeactivationControls) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text =
                      "Protected by Schedule Accountability Lock because \"Block Deactivation Password on protected schedules\" is turned off. Editing requires your Accountability Password.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                }
              }
            }

            if (hasPassword) {
              AdaptiveButtonRow(
                first = { btnMod ->
                  OutlinedButton(
                    onClick = {
                      if (lockDeactivationControls) {
                        requestAccountabilityApproval(
                          title = "Change Deactivation Password",
                          subtitle =
                            "Schedule Accountability Lock requires your Accountability Password before modifying the Deactivation Password.",
                          confirmLabel = "Continue",
                          isDestructive = false,
                        ) {
                          configurePasswordError = null
                          showConfigurePasswordDialog = true
                        }
                      } else {
                        configurePasswordError = null
                        showConfigurePasswordDialog = true
                      }
                    },
                    enabled = !isAnyLockActive,
                    shape = RoundedCornerShape(12.dp),
                    modifier = btnMod.testTag("change_password_button"),
                  ) {
                    SingleLineFitText(text = "Change Password")
                  }
                },
                second = { btnMod ->
                  OutlinedButton(
                    onClick = {
                      if (lockDeactivationControls) {
                        requestAccountabilityApproval(
                          title = "Turn Off Deactivation Password",
                          subtitle =
                            "Schedule Accountability Lock requires your Accountability Password before turning off the Deactivation Password.",
                          confirmLabel = "Continue",
                          isDestructive = true,
                        ) {
                          verifyPasswordError = null
                          showDisablePasswordDialog = true
                        }
                      } else {
                        verifyPasswordError = null
                        showDisablePasswordDialog = true
                      }
                    },
                    enabled = !isAnyLockActive,
                    colors =
                      ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                      ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = btnMod.testTag("disable_password_button"),
                  ) {
                    SingleLineFitText(text = "Turn Off")
                  }
                },
              )
            } else {
              Button(
                onClick = {
                  if (lockDeactivationControls) {
                    requestAccountabilityApproval(
                      title = "Enable Deactivation Password",
                      subtitle =
                        "Schedule Accountability Lock requires your Accountability Password before enabling a Deactivation Password while schedule override blocking is off.",
                      confirmLabel = "Continue",
                      isDestructive = false,
                    ) {
                      configurePasswordError = null
                      showConfigurePasswordDialog = true
                    }
                  } else {
                    configurePasswordError = null
                    showConfigurePasswordDialog = true
                  }
                },
                enabled = !isAnyLockActive,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("set_password_button"),
              ) {
                SingleLineFitText(text = "Enable & Set Password")
              }
            }
          }
        }
      }

      // 0b. Accountability Lock (compact navigation card — opens dedicated screen)
      item(key = "accountability_lock", contentType = "accountability_lock_card") {
        AccountabilityLockSettingsCard(
          preferences = uiState.preferences,
          isHighlighted = highlightedId == "accountability_lock",
          isAdvancedAlreadyUnlocked = isAdvancedUnlockedViaAppLockGate,
          onOpenAccountabilitySettings = onOpenAccountabilitySettings,
          onModified = { modifiedSettings = true },
          onSetAccountabilityLockEnabled = onSetAccountabilityLockEnabled,
          onVerifyAndDisableAccountabilityLock = onVerifyAndDisableAccountabilityLock,
        )
      }

      // A. Extended Lock Duration
      item(key = "extended_duration", contentType = "extended_duration_card") {
        val isHighlighted = highlightedId == "extended_duration"
        val borderColor by
          animateColorAsState(
            targetValue =
              when {
                isHighlighted -> MaterialTheme.colorScheme.primary
                allowExtendedDuration -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant
              },
            animationSpec = tween(220),
            label = "extended_border_color",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, borderColor),
          modifier = Modifier.fillMaxWidth(),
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
              Text(
                text = "Extended Lock Duration",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              StatusPill(
                text = if (allowExtendedDuration) "EXTENDED" else "24H CAP",
                containerColor =
                  if (allowExtendedDuration) MaterialTheme.colorScheme.tertiaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor =
                  if (allowExtendedDuration) MaterialTheme.colorScheme.onTertiaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                dotColor =
                  if (allowExtendedDuration) MaterialTheme.colorScheme.tertiary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            SettingsToggleRow(
              title = "Allow multi-day locks (over 24 hours)",
              subtitle =
                if (allowExtendedDuration) {
                  "Unlocked up to 30 days for Quick Locks and Schedules. Turning this off reverts multi-day Quick Locks to 30m and grays out multi-day schedules."
                } else {
                  "Safety cap active (24h max). Multi-day Quick Locks revert to 30m and multi-day schedules stay paused and grayed out."
                },
              checked = allowExtendedDuration,
              lockedByAccountability = lockDisableExtended,
              testTag = "toggle_extended_lock_duration",
              onCheckedChange = { enable ->
                if (!enable && AccountabilityLockPolicy.requiresAccountabilityToDisableExtendedDuration(prefs)) {
                  requestAccountabilityApproval(
                    title = "Disable Multi-Day Locks",
                    subtitle =
                      "Turning off multi-day locks immediately pauses and grays out multi-day schedules. Enter your Accountability Password to continue.",
                    confirmLabel = "Disable",
                  ) {
                    modifiedSettings = true
                    onSetAllowExtendedLockDuration(false)
                  }
                } else if (
                  !enable &&
                    hasActiveMultiDaySchedule &&
                    hasPassword &&
                    uiState.preferences.requirePasswordToDisableActiveSchedule
                ) {
                  verifyPasswordError = null
                  showVerifyDisableExtendedDuration = true
                } else {
                  modifiedSettings = true
                  onSetAllowExtendedLockDuration(enable)
                }
              },
            )

            if (allowExtendedDuration) {
              Text(
                text =
                  "Double-check your allowed apps and Deactivation Password before starting a multi-day lock.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
              )
            }
          }
        }
      }

      // B. Pre-Allowed Exemptions
      item(key = "pre_allowed_exemptions", contentType = "pre_allowed_card") {
        val isHighlighted = highlightedId == "pre_allowed_exemptions"
        val exemptionsBorder by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "exemptions_card_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, exemptionsBorder),
          modifier = Modifier.fillMaxWidth(),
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
              Text(
                text = "Pre-Allowed Exemptions",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              StatusPill(
                text = if (allowEmergency) "ON" else "NONE",
                containerColor =
                  if (allowEmergency) MaterialTheme.colorScheme.secondaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor =
                  if (allowEmergency) MaterialTheme.colorScheme.onSecondaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                dotColor =
                  if (allowEmergency) MaterialTheme.colorScheme.secondary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            SettingsToggleRow(
              title = "Allow Emergency Calls & Keyboards",
              subtitle =
                if (allowEmergency) {
                  "On by default — emergency calls, dialer apps, and enabled keyboards are automatically allowed."
                } else {
                  "Off — zero system packages are pre-allowed. Turn on to exempt Emergency Calls, Dialer, and Keyboards."
                },
              checked = allowEmergency,
              lockedByAccountability = lockEnableEmergency,
              testTag = "toggle_emergency_keyboards",
              onCheckedChange = { enable ->
                if (enable && AccountabilityLockPolicy.requiresAccountabilityToEnableEmergencyAndKeyboards(prefs)) {
                  requestAccountabilityApproval(
                    title = "Enable Emergency & Keyboard Exemptions",
                    subtitle =
                      "Adding pre-allowed packages exempts dialers and keyboards during strict Allowlist schedules. Enter your Accountability Password to enable.",
                    confirmLabel = "Enable",
                    isDestructive = false,
                  ) {
                    modifiedSettings = true
                    onSetAllowEmergencyAndKeyboards(true)
                  }
                } else if (enable && isAnyLockActive && hasPassword) {
                  verifyPasswordError = null
                  showVerifyEmergencyEnable = true
                } else {
                  modifiedSettings = true
                  onSetAllowEmergencyAndKeyboards(enable)
                }
              },
            )

            Surface(
              onClick = { showPreAllowedPackagesDialog = true },
              shape = RoundedCornerShape(10.dp),
              color =
                if (allowEmergency) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainerHigh,
              border =
                BorderStroke(
                  1.dp,
                  if (allowEmergency) MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                  else MaterialTheme.colorScheme.outlineVariant,
                ),
              modifier = Modifier.fillMaxWidth().testTag("view_pre_allowed_packages_button"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint =
                      if (allowEmergency) MaterialTheme.colorScheme.onSecondaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text =
                      if (allowEmergency) {
                        "(${uiState.alwaysAllowedPackages.size} packages) • Tap to view list"
                      } else {
                        "(0 active) • Tap to preview packages"
                      },
                    style = MaterialTheme.typography.labelLarge,
                    color =
                      if (allowEmergency) MaterialTheme.colorScheme.onSecondaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = "Inspect",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      // C. Security & System Guard
      item(key = "security_guard", contentType = "security_guard_card") {
        val guardCount =
          (if (disableFaceUnlock) 1 else 0) +
            (if (guardSettings) 1 else 0) +
            (if (prefs.settingsPageBlockerEnabled && blockedSettingsPagesCount > 0) 1 else 0)
        val isCardHighlighted =
          highlightedId == "face_unlock_guard" ||
            highlightedId == "guard_android_settings" ||
            highlightedId == "blocked_settings_pages"
        val guardBorder by
          animateColorAsState(
            targetValue =
              if (isCardHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "guard_card_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isCardHighlighted) 2.dp else 1.dp, guardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.FaceRetouchingOff,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Lockscreen & System Guard",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              StatusPill(
                text = if (guardCount == 0) "OFF" else "$guardCount/3 ON",
                containerColor =
                  if (guardCount > 0) MaterialTheme.colorScheme.secondaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor =
                  if (guardCount > 0) MaterialTheme.colorScheme.onSecondaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                dotColor =
                  if (guardCount > 0) MaterialTheme.colorScheme.secondary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            SettingsToggleRow(
              title = "Disable Face Unlock while locked",
              subtitle =
                "Uses Device Guard when locking so your phone requires PIN, pattern, or password instead of Face Unlock.",
              checked = disableFaceUnlock,
              lockedByAccountability = lockDisableFaceUnlock,
              testTag = "toggle_disable_face_unlock",
              highlight = highlightedId == "face_unlock_guard",
              onCheckedChange = { enable ->
                if (!enable && AccountabilityLockPolicy.requiresAccountabilityToDisableFaceUnlockGuard(prefs)) {
                  requestAccountabilityApproval(
                    title = "Allow Face Unlock While Locked",
                    subtitle =
                      "Turning off Face Unlock guard weakens lockscreen protection during Allowlist schedules. Enter your Accountability Password to turn it off.",
                    confirmLabel = "Turn Off",
                  ) {
                    modifiedSettings = true
                    onSetDisableFaceUnlockWhileLocked(false)
                  }
                } else if (enable && !PermissionStatusHelper.isDeviceAdminActive(context)) {
                  pendingPermissionRequest =
                    PermissionRequirementRequest(
                      kind = PermissionRequirementKind.DEVICE_ADMIN,
                      featureName = "Disable Face Unlock while locked",
                      detail =
                        "Device Admin access is required so Allagí can enforce lockNow() and require your PIN, pattern, or password instead of Face Unlock.",
                    )
                } else {
                  modifiedSettings = true
                  onSetDisableFaceUnlockWhileLocked(enable)
                }
              },
            )

            if (disableFaceUnlock && !uiState.systemStatus.isDeviceAdminEnabled) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "Requires Device Admin enabled in Setup to disable Face Unlock.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedButton(
                    onClick = onOpenSetup,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  ) {
                    SingleLineFitText(text = "Setup", style = MaterialTheme.typography.labelMedium)
                  }
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Guard Android Settings during lock",
              subtitle =
                "Strictly blocks Android System Settings during active locks to prevent tampering.",
              checked = guardSettings,
              lockedByAccountability = lockDisableSettingsGuard,
              testTag = "toggle_guard_android_settings",
              highlight = highlightedId == "guard_android_settings",
              onCheckedChange = { enable ->
                if (!enable && AccountabilityLockPolicy.requiresAccountabilityToDisableSettingsGuard(prefs)) {
                  requestAccountabilityApproval(
                    title = "Disable Android Settings Guard",
                    subtitle =
                      "Allowing Android System Settings during active locks could let you bypass a protected schedule. Enter your Accountability Password to turn it off.",
                    confirmLabel = "Turn Off",
                  ) {
                    modifiedSettings = true
                    onSetGuardAndroidSettings(false)
                  }
                } else if (enable && !PermissionStatusHelper.isAccessibilityServiceEnabled(context)) {
                  pendingPermissionRequest =
                    PermissionRequirementRequest(
                      kind = PermissionRequirementKind.ACCESSIBILITY,
                      featureName = "Guard Android Settings during lock",
                      detail =
                        "Allagí's Accessibility Service must be enabled to detect and block Android System Settings during active locks.",
                    )
                } else {
                  modifiedSettings = true
                  onSetGuardAndroidSettings(enable)
                }
              },
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            val settingsPageBlockerOn = prefs.settingsPageBlockerEnabled && blockedSettingsPagesCount > 0
            Surface(
              onClick = onOpenBlockedSettingsPages,
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border =
                BorderStroke(
                  1.dp,
                  if (highlightedId == "blocked_settings_pages") MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant,
                ),
              modifier = Modifier.fillMaxWidth().testTag("open_blocked_settings_pages_button"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "Block Individual Settings Pages",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text =
                      "Browse Settings screens and block specific pages like Multiple Users / Other Profiles without locking all of Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                StatusPill(
                  text =
                    when {
                      !prefs.settingsPageBlockerEnabled -> "OFF"
                      blockedSettingsPagesCount == 0 -> "0 SELECTED"
                      else -> "$blockedSettingsPagesCount BLOCKED"
                    },
                  containerColor =
                    if (settingsPageBlockerOn) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                  contentColor =
                    if (settingsPageBlockerOn) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = "Open Settings Page Blocker",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // D. Schedule Locking Behavior
      item(key = "schedule_locking", contentType = "schedule_locking_card") {
        val isScheduleHighlighted =
          highlightedId == "schedule_auto_lock" ||
            highlightedId == "require_password_disable_active_schedule"
        val scheduleBorder by
          animateColorAsState(
            targetValue =
              if (isScheduleHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "schedule_card_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isScheduleHighlighted) 2.dp else 1.dp, scheduleBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Schedule Locking Behavior",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              StatusPill(
                text = if (uiState.preferences.lockAtScheduleStart) "AUTO-LOCK" else "PASSIVE",
                containerColor =
                  if (uiState.preferences.lockAtScheduleStart) MaterialTheme.colorScheme.secondaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor =
                  if (uiState.preferences.lockAtScheduleStart) MaterialTheme.colorScheme.onSecondaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            SettingsToggleRow(
              title = "Lock right at schedule start time",
              subtitle = "Immediately lock the screen when a scheduled window begins.",
              checked = uiState.preferences.lockAtScheduleStart,
              lockedByAccountability = lockDisableLockAtStart,
              highlight = highlightedId == "schedule_auto_lock",
              onCheckedChange = { enable ->
                if (!enable && AccountabilityLockPolicy.requiresAccountabilityToDisableLockAtScheduleStart(prefs)) {
                  requestAccountabilityApproval(
                    title = "Disable Schedule Auto-Lock",
                    subtitle =
                      "Turning this off stops schedules from automatically locking the screen when their window begins. Enter your Accountability Password to turn it off.",
                    confirmLabel = "Turn Off",
                  ) {
                    modifiedSettings = true
                    onSetLockAtScheduleStart(false)
                  }
                } else {
                  modifiedSettings = true
                  onSetLockAtScheduleStart(enable)
                }
              },
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Require password to disable active schedules",
              subtitle =
                if (hasPassword) {
                  "Ask for your deactivation password before turning off, editing, or deleting a running schedule in Allagí."
                } else {
                  "On by default — set a Deactivation Password above for this protection to take effect."
                },
              checked = uiState.preferences.requirePasswordToDisableActiveSchedule,
              lockedByAccountability = lockDisableActiveSchedPwd,
              testTag = "toggle_require_password_disable_active_schedule",
              highlight = highlightedId == "require_password_disable_active_schedule",
              onCheckedChange = { enable ->
                if (!enable && AccountabilityLockPolicy.requiresAccountabilityToDisableActiveSchedulePassword(prefs)) {
                  requestAccountabilityApproval(
                    title = "Allow Disabling Active Schedules",
                    subtitle =
                      "Schedule override blocking is off, so disabling active-schedule password protection requires your Accountability Password.",
                    confirmLabel = "Turn Off",
                  ) {
                    modifiedSettings = true
                    onSetRequirePasswordToDisableActiveSchedule(false)
                  }
                } else if (!enable && isAnyLockActive && hasPassword) {
                  verifyPasswordError = null
                  showVerifyDisableSchedulePassword = true
                } else {
                  modifiedSettings = true
                  onSetRequirePasswordToDisableActiveSchedule(enable)
                }
              },
            )
          }
        }
      }

      // F. Specific App Blocking (Blocklist) Behavior
      item(key = "blocklist_behavior", contentType = "blocklist_behavior_card") {
        val currentAction = uiState.preferences.blocklistBlockAction
        val isBlocklistHighlighted =
          highlightedId == "blocklist_block_action" ||
            highlightedId == "blocked_popup_early_deactivate"
        val blocklistBorder by
          animateColorAsState(
            targetValue =
              if (isBlocklistHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "blocklist_card_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isBlocklistHighlighted) 2.dp else 1.dp, blocklistBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Specific App Blocking",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              StatusPill(
                text =
                  if (currentAction == BlocklistBlockAction.FULLSCREEN_POPUP) "FULLSCREEN"
                  else "HOME SCREEN",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "When a blocked app is opened",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text =
                  if (currentAction == BlocklistBlockAction.FULLSCREEN_POPUP) {
                    "Closes the blocked app silently in the background and shows a fullscreen blocked screen with remaining duration without staying in Recent Apps (default)."
                  } else {
                    "Returns you to the home screen and closes the blocked app silently in the background instead of showing a popup or locking your phone."
                  },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                BlocklistBlockAction.entries.forEach { action ->
                  FilterChip(
                    selected = currentAction == action,
                    onClick = {
                      modifiedSettings = true
                      onSetBlocklistBlockAction(action)
                    },
                    label = { Text(action.displayLabel) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                    modifier = Modifier.testTag("blocklist_action_${action.storageKey}_chip"),
                  )
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Allow unprotected deactivation on blocked screen",
              subtitle =
                if (hasPassword) {
                  "Currently your Deactivation Password always protects deactivation. When no password is set, off hides the hold-to-deactivate button on the blocked screen."
                } else {
                  "Off by default — when no password is set, turning off an app block must be done inside Allagí unless you enable this toggle."
                },
              checked = uiState.preferences.allowUnprotectedBlockedPopupDeactivate,
              lockedByAccountability = lockEnableUnprotectedPopup,
              testTag = "toggle_unprotected_blocked_popup_deactivate",
              highlight = highlightedId == "blocked_popup_early_deactivate",
              onCheckedChange = { enable ->
                if (enable && AccountabilityLockPolicy.requiresAccountabilityToEnableUnprotectedBlockedPopup(prefs)) {
                  requestAccountabilityApproval(
                    title = "Allow Unprotected Popup Deactivation",
                    subtitle =
                      "Because schedule override blocking is off, enabling unprotected popup deactivation requires your Accountability Password.",
                    confirmLabel = "Enable",
                  ) {
                    modifiedSettings = true
                    onSetAllowUnprotectedBlockedPopupDeactivate(true)
                  }
                } else {
                  modifiedSettings = true
                  onSetAllowUnprotectedBlockedPopupDeactivate(enable)
                }
              },
            )
          }
        }
      }

      // F. Notification Muting & DND Sync
      item(key = "notification_mute", contentType = "notification_mute_card") {
        val currentMuteMode = prefs.notificationMuteMode
        val isHighlighted = highlightedId == "notification_mute"
        val muteBorder by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "notification_mute_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, muteBorder),
          modifier = Modifier.fillMaxWidth(),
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.NotificationsPaused,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Notification Muting & DND",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              StatusPill(
                text = currentMuteMode.displayLabel.uppercase(),
                containerColor =
                  if (currentMuteMode == NotificationMuteMode.OFF) MaterialTheme.colorScheme.surfaceContainerHigh
                  else MaterialTheme.colorScheme.secondaryContainer,
                contentColor =
                  if (currentMuteMode == NotificationMuteMode.OFF) MaterialTheme.colorScheme.onSurfaceVariant
                  else MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }

            Text(
              text =
                when (currentMuteMode) {
                  NotificationMuteMode.OFF ->
                    "Allagí does not mute incoming notifications during focus locks."
                  NotificationMuteMode.MUTE_AND_HOLD ->
                    "Captures and silences non-exempt app notifications while a lock is active, then automatically releases and pops them up normally once your lock or schedule ends."
                  NotificationMuteMode.SYSTEM_DND ->
                    "Enables Android Do Not Disturb during active locks (and holds notifications when Notification Access is granted), automatically restoring prior DND state when unlocked."
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              NotificationMuteMode.entries.forEach { mode ->
                FilterChip(
                  selected = currentMuteMode == mode,
                  onClick = {
                    if (
                      mode == NotificationMuteMode.MUTE_AND_HOLD &&
                        !PermissionStatusHelper.isNotificationListenerEnabled(context)
                    ) {
                      pendingPermissionRequest =
                        PermissionRequirementRequest(
                          kind = PermissionRequirementKind.NOTIFICATION_ACCESS,
                          featureName = "Mute & Hold Notifications",
                          detail =
                            "Notification Access is required so Allagí can intercept, silence, and hold incoming notifications until your focus lock ends.",
                        )
                    } else if (
                      mode == NotificationMuteMode.SYSTEM_DND &&
                        !PermissionStatusHelper.isDndPolicyAccessGranted(context)
                    ) {
                      pendingPermissionRequest =
                        PermissionRequirementRequest(
                          kind = PermissionRequirementKind.DND_ACCESS,
                          featureName = "System Do Not Disturb",
                          detail =
                            "Do Not Disturb Access is required so Allagí can automatically enable Android Do Not Disturb during active locks.",
                        )
                    } else {
                      modifiedSettings = true
                      onSetNotificationMuteMode(mode)
                    }
                  },
                  label = { Text(mode.displayLabel) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  modifier = Modifier.testTag("notification_mute_${mode.storageKey}_chip"),
                )
              }
            }

            if (
              currentMuteMode == NotificationMuteMode.MUTE_AND_HOLD &&
                !uiState.systemStatus.isNotificationListenerEnabled
            ) {
              OutlinedButton(
                onClick = {
                  runCatching {
                    context.startActivity(
                      Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                  }.onFailure { onOpenSetup() }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("grant_notification_listener_button"),
              ) {
                SingleLineFitText(text = "Grant Notification Access (Required to Hold & Release)")
              }
            } else if (
              currentMuteMode == NotificationMuteMode.SYSTEM_DND &&
                !uiState.systemStatus.isDndPolicyAccessGranted
            ) {
              OutlinedButton(
                onClick = {
                  runCatching {
                    context.startActivity(
                      Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                  }.onFailure { onOpenSetup() }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("grant_dnd_policy_button"),
              ) {
                SingleLineFitText(text = "Grant Do Not Disturb Access")
              }
            }
          }
        }
      }

      // G. Daily App Budget Reset Hour
      item(key = "daily_budget_reset", contentType = "daily_budget_reset_card") {
        val isHighlighted = highlightedId == "daily_budget_reset"
        val resetBorder by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "budget_reset_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, resetBorder),
          modifier = Modifier.fillMaxWidth(),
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Schedule,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Daily App Budget Reset Hour",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              StatusPill(
                text = formatClockHour(prefs.dailyBudgetResetHour, is24Hour).uppercase(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }

            Text(
              text =
                "Sets the hour of day when per-list daily app usage budgets and daily launch counters reset back to zero.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            var showAllResetHoursDialog by remember { mutableStateOf(false) }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedButton(
                onClick = {
                  modifiedSettings = true
                  onSetDailyBudgetResetHour((prefs.dailyBudgetResetHour + 23) % 24)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(48.dp).testTag("budget_reset_hour_minus"),
                contentPadding = PaddingValues(0.dp),
              ) {
                Icon(Icons.Filled.Remove, contentDescription = "Previous hour")
              }
              OutlinedButton(
                onClick = { showAllResetHoursDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("budget_reset_custom_hour_button"),
              ) {
                SingleLineFitText("Choose Any Hour (${formatClockHour(prefs.dailyBudgetResetHour, is24Hour)})")
              }
              OutlinedButton(
                onClick = {
                  modifiedSettings = true
                  onSetDailyBudgetResetHour((prefs.dailyBudgetResetHour + 1) % 24)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(48.dp).testTag("budget_reset_hour_plus"),
                contentPadding = PaddingValues(0.dp),
              ) {
                Icon(Icons.Filled.Add, contentDescription = "Next hour")
              }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              listOf(0, 3, 4, 5, 6).forEach { hour ->
                FilterChip(
                  selected = prefs.dailyBudgetResetHour == hour,
                  onClick = {
                    modifiedSettings = true
                    onSetDailyBudgetResetHour(hour)
                  },
                  label = { Text(formatClockHour(hour, is24Hour)) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  modifier = Modifier.testTag("budget_reset_hour_${hour}_chip"),
                )
              }
            }

            if (showAllResetHoursDialog) {
              AlertDialog(
                onDismissRequest = { showAllResetHoursDialog = false },
                icon = {
                  Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                },
                title = { Text("Choose Daily Reset Hour") },
                text = {
                  Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      (0..23).forEach { hour ->
                        FilterChip(
                          selected = prefs.dailyBudgetResetHour == hour,
                          onClick = {
                            modifiedSettings = true
                            onSetDailyBudgetResetHour(hour)
                            showAllResetHoursDialog = false
                          },
                          label = { Text(formatClockHour(hour, is24Hour)) },
                          colors =
                            FilterChipDefaults.filterChipColors(
                              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                          modifier = Modifier.testTag("budget_reset_hour_option_$hour"),
                        )
                      }
                    }
                  }
                },
                confirmButton = {
                  TextButton(onClick = { showAllResetHoursDialog = false }) {
                    Text("Close")
                  }
                },
              )
            }
          }
        }
      }

      // H. Lock Engine & Timing
      item(key = "lock_engine", contentType = "lock_engine_card") {
        val isEngineHighlighted = highlightedId == "lock_engine"
        val engineBorder by
          animateColorAsState(
            targetValue =
              if (isEngineHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "lock_engine_card_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isEngineHighlighted) 2.dp else 1.dp, engineBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Lock Engine & Timing",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              StatusPill(
                text = if (uiState.preferences.preferDeviceAdminLock) "ADMIN" else "ACCESSIBILITY",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            SettingsToggleRow(
              title = "Prefer Device Admin lockNow()",
              subtitle = "Use DevicePolicyManager instead of Accessibility lock action when Admin is enabled.",
              checked = uiState.preferences.preferDeviceAdminLock,
              highlight = isEngineHighlighted,
              onCheckedChange = { enabled ->
                if (enabled && !PermissionStatusHelper.isDeviceAdminActive(context)) {
                  pendingPermissionRequest =
                    PermissionRequirementRequest(
                      kind = PermissionRequirementKind.DEVICE_ADMIN,
                      featureName = "Prefer Device Admin lockNow()",
                      detail =
                        "Device Admin access must be enabled before Allagí can enforce screen locks via DevicePolicyManager.lockNow().",
                    )
                } else {
                  modifiedSettings = true
                  onSetPreferDeviceAdminLock(enabled)
                }
              },
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Lock Event Cooldown",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Prevents duplicate locks from rapid window transitions.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(1000L to "1.0s", 1500L to "1.5s", 2000L to "2.0s").forEach { (ms, label) ->
                  FilterChip(
                    selected = uiState.preferences.cooldownMillis == ms,
                    onClick = {
                      modifiedSettings = true
                      onSetCooldownMillis(ms)
                    },
                    label = { Text(label) },
                  )
                }
              }
            }
          }
        }
      }

      // I. Tasker & External Intent Control
      item(key = "external_automation", contentType = "external_automation_card") {
        val isHighlighted = highlightedId == "external_automation"
        val autoBorder by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "external_automation_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, autoBorder),
          modifier = Modifier.fillMaxWidth(),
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Bolt,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Tasker & Intent Automation",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              StatusPill(
                text = if (prefs.externalAutomationEnabled) "ON" else "OFF",
                containerColor =
                  if (prefs.externalAutomationEnabled) MaterialTheme.colorScheme.secondaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor =
                  if (prefs.externalAutomationEnabled) MaterialTheme.colorScheme.onSecondaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            SettingsToggleRow(
              title = "Allow external automation intents",
              subtitle =
                "Lets Tasker, MacroDroid, or ADB scripts send com.example.ACTION_AUTOMATION (command: start_lock, stop_lock, extend_lock).",
              checked = prefs.externalAutomationEnabled,
              testTag = "toggle_external_automation",
              highlight = isHighlighted,
              onCheckedChange = { enabled ->
                modifiedSettings = true
                onSetExternalAutomation(enabled, automationSecretInput.trim())
              },
            )

            AnimatedVisibility(visible = prefs.externalAutomationEnabled) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = automationSecretInput,
                  onValueChange = { automationSecretInput = it },
                  label = { Text("Shared Secret (Recommended)") },
                  placeholder = { Text("Pass via extra \"secret\"") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("external_automation_secret_input"),
                )
                FilledTonalButton(
                  onClick = {
                    modifiedSettings = true
                    onSetExternalAutomation(true, automationSecretInput.trim())
                    onShowMessage("Automation secret saved.")
                  },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth().testTag("save_automation_secret_button"),
                ) {
                  SingleLineFitText(text = "Save Automation Secret")
                }
              }
            }
          }
        }
      }

      // J. Short-Form Feeds & Web Filters
      item(key = "content_filters", contentType = "content_filters_nav_card") {
        val isHighlighted = highlightedId == "content_filters"
        val filterBorder by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "content_filters_border",
          )
        Surface(
          onClick = onOpenContentFilters,
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, filterBorder),
          modifier = Modifier.fillMaxWidth().testTag("open_content_filters_button"),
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
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.FilterAlt,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Short-Form Feeds & Web Filters",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Content Filters",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text =
                "Block YouTube Shorts, Instagram/Facebook Reels, TikTok feeds, domains, or keyword URLs offline.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // K. Automated Context Triggers
      item(key = "context_triggers", contentType = "context_triggers_nav_card") {
        val isHighlighted = highlightedId == "context_triggers"
        val triggerBorder by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "context_triggers_border",
          )
        Surface(
          onClick = onOpenContextTriggers,
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, triggerBorder),
          modifier = Modifier.fillMaxWidth().testTag("open_context_triggers_button"),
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
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.LocationOn,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Automated Context Triggers",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Context Triggers",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text =
                "Auto-start locks via Wi-Fi networks, GPS geofence zones, NFC tags, QR codes, or bedtime charging.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // L. Security & Tamper Audit
      item(key = "security_audit", contentType = "security_audit_nav_card") {
        val isHighlighted = highlightedId == "security_audit"
        val auditBorder by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "security_audit_border",
          )
        Surface(
          onClick = onOpenSecurityAudit,
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, auditBorder),
          modifier = Modifier.fillMaxWidth().testTag("open_security_audit_button"),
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
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Security,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Security & Tamper Audit",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Security Audit",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text =
                "Review failed password attempts, system clock jump detection, quarantined new installs & guard diagnostics.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // M. Lock Event Log
      item(key = "lock_event_log", contentType = "lock_event_log_card") {
        val isLogHighlighted = highlightedId == "lock_event_log"
        val logCount = uiState.lockLogSessions.size
        val logLimit = prefs.lockEventLogLimit
        val logBorder by
          animateColorAsState(
            targetValue =
              if (isLogHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "lock_log_card_border",
          )
        Surface(
          onClick = onOpenLockEventLog,
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isLogHighlighted) 2.dp else 1.dp, logBorder),
          modifier = Modifier.fillMaxWidth().testTag("open_lock_event_log_button"),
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.History,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Lock Event Log",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                StatusPill(
                  text =
                    if (logLimit <= 0) "$logCount SESSIONS"
                    else "$logCount/$logLimit SESSIONS",
                  containerColor =
                    if (logCount > 0) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                  contentColor =
                    if (logCount > 0) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = "Open Lock Event Log",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Text(
              text =
                if (logLimit <= 0) {
                  "Inspect unlimited Lock Now and Scheduled sessions with trigger timelines and export to CSV."
                } else {
                  "Inspect up to $logLimit recent Lock Now and Scheduled sessions (rolling history) with trigger timelines and export to CSV."
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item(key = "bottom_spacer", contentType = "bottom_spacer") { Spacer(Modifier.height(52.dp)) }
    }

    BackToTopButton(
      visible = showBackToTop,
      onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
    )
  }

  if (showVerifyDisableExtendedDuration) {
    VerifyPasswordDialog(
      title = "Disable Multi-Day Locks",
      subtitle =
        "A multi-day schedule is currently active. Enter your deactivation password to turn off multi-day locks and pause multi-day schedules.",
      confirmLabel = "Disable",
      isDestructive = true,
      errorMessage = verifyPasswordError,
      isVerifying = isVerifying,
      onDismiss = {
        showVerifyDisableExtendedDuration = false
        verifyPasswordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        onVerifyAndDisableExtendedLockDuration(candidate) { error ->
          isVerifying = false
          if (error == null) {
            modifiedSettings = true
            showVerifyDisableExtendedDuration = false
            verifyPasswordError = null
          } else {
            verifyPasswordError = error
          }
        }
      },
    )
  }

  if (showVerifyDisableSchedulePassword) {
    VerifyPasswordDialog(
      title = "Allow Disabling Active Schedules",
      subtitle =
        "A lock or schedule is currently active. Enter your deactivation password to turn off password protection for active schedules in Allagí.",
      confirmLabel = "Turn Off",
      isDestructive = true,
      errorMessage = verifyPasswordError,
      isVerifying = isVerifying,
      onDismiss = {
        showVerifyDisableSchedulePassword = false
        verifyPasswordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        onVerifyAndDisableActiveSchedulePassword(candidate) { error ->
          isVerifying = false
          if (error == null) {
            modifiedSettings = true
            showVerifyDisableSchedulePassword = false
            verifyPasswordError = null
          } else {
            verifyPasswordError = error
          }
        }
      },
    )
  }

  if (showVerifyEmergencyEnable) {
    VerifyPasswordDialog(
      title = "Allow Emergency & Keyboards",
      subtitle =
        "A lock is currently active. Enter your deactivation password to pre-allow Emergency Calls and Keyboards.",
      confirmLabel = "Enable",
      isDestructive = false,
      errorMessage = verifyPasswordError,
      isVerifying = isVerifying,
      onDismiss = {
        showVerifyEmergencyEnable = false
        verifyPasswordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        onVerifyAndEnableEmergencyAndKeyboards(candidate) { error ->
          isVerifying = false
          if (error == null) {
            modifiedSettings = true
            showVerifyEmergencyEnable = false
            verifyPasswordError = null
          } else {
            verifyPasswordError = error
          }
        }
      },
    )
  }

  if (showPreAllowedPackagesDialog) {
    PreAllowedPackagesDialog(
      isEnabled = allowEmergency,
      activePackageCount = uiState.alwaysAllowedPackages.size,
      onDismiss = { showPreAllowedPackagesDialog = false },
    )
  }

  if (showConfigurePasswordDialog) {
    ConfigurePasswordDialog(
      hasExistingPassword = hasPassword,
      externalError = configurePasswordError,
      isSaving = isSavingPassword,
      onDismiss = {
        showConfigurePasswordDialog = false
        configurePasswordError = null
      },
      onSubmit = { currentPwd, newPwd ->
        isSavingPassword = true
        onSetOrChangeDeactivationPassword(
          if (hasPassword) currentPwd else null,
          newPwd,
        ) { error ->
          isSavingPassword = false
          if (error == null) {
            modifiedSettings = true
            showConfigurePasswordDialog = false
            configurePasswordError = null
          } else {
            configurePasswordError = error
          }
        }
      },
    )
  }

  if (showDisablePasswordDialog) {
    VerifyPasswordDialog(
      title = "Turn Off Deactivation Password",
      subtitle = "Enter your current deactivation password to remove password protection.",
      confirmLabel = "Turn Off",
      isDestructive = true,
      errorMessage = verifyPasswordError,
      isVerifying = isVerifying,
      onDismiss = {
        showDisablePasswordDialog = false
        verifyPasswordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        onDisableDeactivationPassword(candidate) { error ->
          isVerifying = false
          if (error == null) {
            modifiedSettings = true
            showDisablePasswordDialog = false
            verifyPasswordError = null
          } else {
            verifyPasswordError = error
          }
        }
      },
    )
  }

  pendingAccountabilityGate?.let { gate ->
    VerifyPasswordDialog(
      title = gate.title,
      subtitle = gate.subtitle,
      confirmLabel = gate.confirmLabel,
      isDestructive = gate.isDestructive,
      isAccountabilityPassword = true,
      hasBoundNfc = prefs.hasAccountabilityNfcTag,
      hasBoundQr = prefs.hasAccountabilityQrCode,
      onVerifyPartnerToken = onVerifyAccountabilityToken,
      errorMessage = accGateError,
      isVerifying = isAccGateVerifying,
      onDismiss = {
        pendingAccountabilityGate = null
        accGateError = null
      },
      onConfirm = { candidate ->
        isAccGateVerifying = true
        onVerifyAccountabilityPassword(candidate) { error ->
          isAccGateVerifying = false
          if (error == null) {
            val approvedAction = gate.onApproved
            pendingAccountabilityGate = null
            accGateError = null
            approvedAction()
          } else {
            accGateError = error
          }
        }
      },
    )
  }

  PermissionRequirementDialog(
    request = pendingPermissionRequest,
    onDismiss = { pendingPermissionRequest = null },
    onOpenSetup = onOpenSetup,
  )
}

private data class PendingAccountabilityGate(
  val title: String,
  val subtitle: String,
  val confirmLabel: String,
  val isDestructive: Boolean,
  val onApproved: () -> Unit,
)

@Composable
internal fun SettingsToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String? = null,
  highlight: Boolean = false,
  enabled: Boolean = true,
  lockedByAccountability: Boolean = false,
) {
  val highlightBg by
    animateColorAsState(
      targetValue =
        if (highlight) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else Color.Transparent,
      animationSpec = tween(220),
      label = "toggle_row_highlight",
    )
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(highlightBg, RoundedCornerShape(12.dp))
        .padding(horizontal = if (highlight) 8.dp else 0.dp, vertical = if (highlight) 6.dp else 0.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      modifier = Modifier.weight(1f).padding(end = 12.dp).alpha(if (enabled) 1f else 0.5f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      if (lockedByAccountability) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
          modifier = Modifier.padding(bottom = 2.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = "Protected by Accountability Password",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(11.dp),
            )
            Text(
              text = "ACCOUNTABILITY LOCKED",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }
      Text(text = title, style = MaterialTheme.typography.titleMedium)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}

@Composable
private fun PreAllowedPackagesDialog(
  isEnabled: Boolean,
  activePackageCount: Int,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val packageDetails = remember(activePackageCount, isEnabled) {
    AlwaysAllowedPackages.resolvePackageDetails(context)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.LocalHospital,
        contentDescription = null,
        tint = if (isEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = "Pre-Allowed Packages",
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text =
            if (isEnabled) {
              "Currently ON — $activePackageCount packages are automatically allowed during active locks:"
            } else {
              "Currently OFF (0 active). Turning on Emergency Calls & Keyboards would automatically allow these ${packageDetails.size} packages:"
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(packageDetails, key = { it.packageName }) { detail ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                  Text(
                    text = detail.appLabel ?: detail.packageName,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  )
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color =
                      if (detail.isInstalled) MaterialTheme.colorScheme.secondaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerHigh,
                  ) {
                    Text(
                      text = if (detail.isInstalled) "Installed" else "Standby Rule",
                      style = MaterialTheme.typography.labelSmall,
                      color =
                        if (detail.isInstalled) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
                Text(
                  text = detail.packageName,
                  style = MaterialTheme.typography.bodySmall,
                  fontFamily = FontFamily.Monospace,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = detail.category,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("close_pre_allowed_packages_dialog"),
      ) {
        Text("Close")
      }
    },
  )
}

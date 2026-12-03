package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FaceRetouchingOff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BlocklistBlockAction
import com.example.data.TimeFormatPreference
import com.example.domain.AlwaysAllowedPackages
import com.example.ui.VaultLockUiState
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.ConfigurePasswordDialog
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import kotlinx.coroutines.delay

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
  onSetPreLockDelaySeconds: (Int) -> Unit,
  onSetWarnZeroAllowedApps: (Boolean) -> Unit,
  onSetLockAtScheduleStart: (Boolean) -> Unit,
  onSetDelayScheduleLockUntilAppCloses: (Boolean) -> Unit,
  onSetRequirePasswordToDisableActiveSchedule: (Boolean) -> Unit,
  onVerifyAndDisableActiveSchedulePassword: (String, (String?) -> Unit) -> Unit,
  onSetPreferDeviceAdminLock: (Boolean) -> Unit,
  onSetCooldownMillis: (Long) -> Unit,
  onSetBlocklistBlockAction: (BlocklistBlockAction) -> Unit,
  onSetAllowUnprotectedBlockedPopupDeactivate: (Boolean) -> Unit,
  onSetTimeFormatPreference: (TimeFormatPreference) -> Unit,
  onSetOrChangeDeactivationPassword: (String?, String, (String?) -> Unit) -> Unit,
  onDisableDeactivationPassword: (String, (String?) -> Unit) -> Unit,
  scrollTo: String? = null,
  onNotifySettingsSaved: () -> Unit = {},
  onOpenLockEventLog: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val isAnyLockActive = uiState.activeLockState.isAnyLockActive
  val hasPassword = uiState.preferences.hasDeactivationPassword
  val allowExtendedDuration = uiState.preferences.allowExtendedLockDuration
  val hasActiveMultiDaySchedule =
    uiState.schedules.any { it.isMultiDay && uiState.activeScheduleIds.contains(it.id) }
  val allowEmergency = uiState.preferences.allowEmergencyAndKeyboards
  val disableFaceUnlock = uiState.preferences.disableFaceUnlockWhileLocked
  val guardSettings = uiState.preferences.guardAndroidSettings
  val preLockDelaySeconds = uiState.preferences.preLockDelaySeconds
  val warnZeroAllowed = uiState.preferences.warnZeroAllowedApps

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
  var modifiedSettings by remember { mutableStateOf(false) }
  val listState = rememberLazyListState()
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
        "extended_duration" -> 2 to 0
        "pre_allowed_exemptions" -> 3 to 0
        "face_unlock_guard" -> 4 to 0
        "guard_android_settings" -> 4 to 220
        "pre_lock_delay" -> 5 to 0
        "warn_zero_allowed" -> 5 to 220
        "schedule_auto_lock" -> 6 to 0
        "delay_schedule_lock_until_close" -> 6 to 180
        "require_password_disable_active_schedule" -> 6 to 340
        "blocklist_block_action" -> 7 to 0
        "blocked_popup_early_deactivate" -> 7 to 260
        "time_format" -> 8 to 0
        "lock_engine" -> 9 to 0
        "lock_event_log" -> 10 to 0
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
              text = "Deactivation password, multi-day caps, exemptions, time format & Face Unlock.",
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
                    isAnyLockActive && hasPassword -> "LOCKED"
                    hasPassword -> "ENABLED"
                    else -> "OFF"
                  },
                containerColor =
                  when {
                    isAnyLockActive && hasPassword -> MaterialTheme.colorScheme.errorContainer
                    hasPassword -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                  },
                contentColor =
                  when {
                    isAnyLockActive && hasPassword -> MaterialTheme.colorScheme.onErrorContainer
                    hasPassword -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  },
                dotColor =
                  when {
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

            if (isAnyLockActive) {
              Text(
                text =
                  "Locked while an active lock session or schedule is running. You cannot set, change, or turn off the password right now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("password_locked_notice"),
              )
            }

            if (hasPassword) {
              AdaptiveButtonRow(
                first = { btnMod ->
                  OutlinedButton(
                    onClick = {
                      configurePasswordError = null
                      showConfigurePasswordDialog = true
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
                      verifyPasswordError = null
                      showDisablePasswordDialog = true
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
                  configurePasswordError = null
                  showConfigurePasswordDialog = true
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
              testTag = "toggle_extended_lock_duration",
              onCheckedChange = { enable ->
                if (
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
              testTag = "toggle_emergency_keyboards",
              onCheckedChange = { enable ->
                if (enable && isAnyLockActive && hasPassword) {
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
        val guardCount = (if (disableFaceUnlock) 1 else 0) + (if (guardSettings) 1 else 0)
        val isCardHighlighted =
          highlightedId == "face_unlock_guard" || highlightedId == "guard_android_settings"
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
                text = if (guardCount == 0) "OFF" else "$guardCount/2 ON",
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
              testTag = "toggle_disable_face_unlock",
              highlight = highlightedId == "face_unlock_guard",
              onCheckedChange = {
                modifiedSettings = true
                onSetDisableFaceUnlockWhileLocked(it)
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
              testTag = "toggle_guard_android_settings",
              highlight = highlightedId == "guard_android_settings",
              onCheckedChange = {
                modifiedSettings = true
                onSetGuardAndroidSettings(it)
              },
            )
          }
        }
      }

      // D. Confirmation & Delays
      item(key = "confirmation_delays", contentType = "confirmation_delays_card") {
        val isDelaysHighlighted =
          highlightedId == "pre_lock_delay" || highlightedId == "warn_zero_allowed"
        val delaysBorder by
          animateColorAsState(
            targetValue =
              if (isDelaysHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "delays_card_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isDelaysHighlighted) 2.dp else 1.dp, delaysBorder),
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
                text = "Confirmation & Delays",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              StatusPill(
                text = if (preLockDelaySeconds == 0) "INSTANT" else "${preLockDelaySeconds}S DELAY",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Pre-Lock Countdown Delay",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text =
                  "Brief grace timer before Lock Now starts so you can cancel accidental taps.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(0, 5, 10, 15, 30).forEach { seconds ->
                  FilterChip(
                    selected = preLockDelaySeconds == seconds,
                    onClick = {
                      modifiedSettings = true
                      onSetPreLockDelaySeconds(seconds)
                    },
                    label = { Text(if (seconds == 0) "Off" else "${seconds}s") },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                    modifier = Modifier.testTag("pre_lock_delay_${seconds}s_chip"),
                  )
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Warn on zero allowed apps",
              subtitle =
                "Confirm before starting a lock or schedule when 0 user-selected apps are chosen.",
              checked = warnZeroAllowed,
              testTag = "toggle_warn_zero_allowed_apps",
              highlight = highlightedId == "warn_zero_allowed",
              onCheckedChange = {
                modifiedSettings = true
                onSetWarnZeroAllowedApps(it)
              },
            )
          }
        }
      }

      // E. Schedule Locking Behavior
      item(key = "schedule_locking", contentType = "schedule_locking_card") {
        val isScheduleHighlighted =
          highlightedId == "schedule_auto_lock" ||
            highlightedId == "delay_schedule_lock_until_close" ||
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
              highlight = highlightedId == "schedule_auto_lock",
              onCheckedChange = {
                modifiedSettings = true
                onSetLockAtScheduleStart(it)
              },
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Wait to lock until app closes",
              subtitle =
                "If saving or enabling a currently active schedule, keep Allagí open until you leave or close it.",
              checked = uiState.preferences.delayScheduleLockUntilAppCloses,
              testTag = "toggle_delay_schedule_lock_until_close",
              highlight = highlightedId == "delay_schedule_lock_until_close",
              onCheckedChange = {
                modifiedSettings = true
                onSetDelayScheduleLockUntilAppCloses(it)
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
              testTag = "toggle_require_password_disable_active_schedule",
              highlight = highlightedId == "require_password_disable_active_schedule",
              onCheckedChange = { enable ->
                if (!enable && isAnyLockActive && hasPassword) {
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
              testTag = "toggle_unprotected_blocked_popup_deactivate",
              highlight = highlightedId == "blocked_popup_early_deactivate",
              onCheckedChange = {
                modifiedSettings = true
                onSetAllowUnprotectedBlockedPopupDeactivate(it)
              },
            )
          }
        }
      }

      // G. Time Format Preference
      item(key = "time_format", contentType = "time_format_card") {
        val currentFormat = uiState.preferences.timeFormatPreference
        val isTimeHighlighted = highlightedId == "time_format"
        val timeBorder by
          animateColorAsState(
            targetValue =
              if (isTimeHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "time_format_card_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isTimeHighlighted) 2.dp else 1.dp, timeBorder),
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
                text = "Time Format",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              StatusPill(
                text = currentFormat.displayLabel.uppercase(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }

            Text(
              text =
                "Choose how schedule times and lock end times appear across Allagí.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              TimeFormatPreference.entries.forEach { option ->
                FilterChip(
                  selected = currentFormat == option,
                  onClick = {
                    modifiedSettings = true
                    onSetTimeFormatPreference(option)
                  },
                  label = { Text(option.displayLabel) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  modifier = Modifier.testTag("time_format_${option.storageKey}_chip"),
                )
              }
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
              onCheckedChange = {
                modifiedSettings = true
                onSetPreferDeviceAdminLock(it)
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

      // I. Lock Event Log
      item(key = "lock_event_log", contentType = "lock_event_log_card") {
        val isLogHighlighted = highlightedId == "lock_event_log"
        val logCount = uiState.lockLogSessions.size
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
                  text = "$logCount/10 SESSIONS",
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
                "Inspect up to 10 recent Lock Now and Scheduled sessions to see exact timestamps and which app or action triggered every screen lock.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item(key = "bottom_spacer", contentType = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
    }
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
}

@Composable
internal fun SettingsToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String? = null,
  highlight: Boolean = false,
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
        .clip(RoundedCornerShape(12.dp))
        .background(highlightBg)
        .padding(horizontal = if (highlight) 8.dp else 0.dp, vertical = if (highlight) 6.dp else 0.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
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

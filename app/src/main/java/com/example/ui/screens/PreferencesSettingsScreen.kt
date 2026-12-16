package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AllowlistEnforcementAction
import com.example.data.AutoBlockNewInstallsMode
import com.example.data.HapticFeedbackMode
import com.example.data.TimeFormatPreference
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.PermissionStatusHelper
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.formatDurationCompact
import com.example.domain.formatDurationHuman
import com.example.ui.VaultLockUiState
import com.example.ui.components.BackToTopButton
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
fun PreferencesSettingsScreen(
  uiState: VaultLockUiState,
  onBack: () -> Unit,
  onSetTimeFormatPreference: (TimeFormatPreference) -> Unit,
  onSetPreLockDelaySeconds: (Int) -> Unit,
  onSetWarnZeroAllowedApps: (Boolean) -> Unit,
  onAddCustomDurationPreset: (Int) -> Unit,
  onRemoveCustomDurationPreset: (Int) -> Unit,
  onResetCustomDurationPresets: () -> Unit,
  onSetExtendActiveLockEnabled: (Boolean) -> Unit,
  onSetExtendActiveLockRequireUnlocked: (Boolean) -> Unit,
  onSetStrictNoCancelFeatureEnabled: (Boolean) -> Unit,
  onSetAllowlistEnforcementAction: (AllowlistEnforcementAction) -> Unit,
  onSetDailyLaunchLimitsFeatureEnabled: (Boolean) -> Unit,
  onSetAutoBlockNewInstalls: (Boolean, AutoBlockNewInstallsMode) -> Unit,
  onSetDelayScheduleLockUntilAppCloses: (Boolean) -> Unit,
  onSetAppOpenBiometricLock: (Boolean, Int) -> Unit,
  onSetHapticFeedbackMode: (HapticFeedbackMode) -> Unit,
  onSetFocusChimesEnabled: (Boolean) -> Unit,
  onSetLockEventLogLimit: (Int) -> Unit,
  onVerifyAccountabilityPassword: (String, (String?) -> Unit) -> Unit = { _, cb -> cb(null) },
  onVerifyAccountabilityToken: ((String, Boolean, (String?, String?) -> Unit) -> Unit)? = null,
  onOpenSetup: (() -> Unit)? = null,
  scrollTo: String? = null,
  onNotifySettingsSaved: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val prefs = uiState.preferences
  val allowExtendedDuration = prefs.allowExtendedLockDuration
  val maxDuration =
    if (allowExtendedDuration) EXTENDED_MAX_DURATION_MINUTES else STANDARD_MAX_DURATION_MINUTES
  val customPresets =
    remember(prefs.customDurationPresets, maxDuration) {
      prefs.customDurationPresets.filter { it in 1..maxDuration }
    }

  val lockEnableDelayUntilClose =
    !prefs.delayScheduleLockUntilAppCloses &&
      AccountabilityLockPolicy.requiresAccountabilityToEnableDelayUntilAppCloses(prefs)

  var showAddPresetDialog by remember { mutableStateOf(false) }
  var pendingDelayUntilCloseApproval by remember { mutableStateOf(false) }
  var pendingPermissionRequest by remember { mutableStateOf<PermissionRequirementRequest?>(null) }
  var accGateError by remember { mutableStateOf<String?>(null) }
  var isAccGateVerifying by remember { mutableStateOf(false) }
  var modifiedSettings by remember { mutableStateOf(false) }
  var highlightedId by remember { mutableStateOf<String?>(null) }

  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val showBackToTop by remember {
    derivedStateOf {
      listState.firstVisibleItemIndex >= 2 ||
        (listState.firstVisibleItemIndex >= 1 && listState.firstVisibleItemScrollOffset > 180)
    }
  }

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
        "quick_lock_presets" -> 1 to 0
        "pre_lock_delay" -> 2 to 0
        "warn_zero_allowed" -> 2 to 180
        "extend_active_lock" -> 2 to 320
        "strict_no_cancel" -> 2 to 500
        "allowlist_enforcement_action" -> 3 to 0
        "delay_schedule_lock_until_close" -> 3 to 220
        "daily_launch_limits" -> 3 to 360
        "auto_block_new_installs" -> 3 to 480
        "app_open_biometric" -> 4 to 0
        "haptic_feedback" -> 5 to 0
        "lock_event_log_limit" -> 5 to 260
        "time_format" -> 6 to 0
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
      // 0. Top bar
      item(key = "top_bar", contentType = "top_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = handleBack,
            modifier = Modifier.testTag("preferences_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Settings",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Preferences",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Everyday convenience, quick presets, drawer actions, chimes & lock history.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // 1. Quick Lock Presets
      item(key = "quick_lock_presets", contentType = "quick_presets_card") {
        val isHighlighted = highlightedId == "quick_lock_presets"
        val borderColor by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "prefs_presets_border",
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
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.Timer,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Quick Lock Presets",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              TextButton(
                onClick = {
                  modifiedSettings = true
                  onResetCustomDurationPresets()
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("reset_presets_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.size(4.dp))
                SingleLineFitText(
                  text = "Reset Defaults",
                  style = MaterialTheme.typography.labelMedium,
                )
              }
            }

            Text(
              text =
                "Add or remove quick-select duration buttons shown on the Lock screen, Quick Menu, and 4×1 Presets widget.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              customPresets.forEach { presetMins ->
                InputChip(
                  selected = false,
                  onClick = {
                    modifiedSettings = true
                    onRemoveCustomDurationPreset(presetMins)
                  },
                  label = { Text(formatDurationCompact(presetMins)) },
                  trailingIcon = {
                    Icon(
                      imageVector = Icons.Filled.Close,
                      contentDescription = "Remove ${formatDurationCompact(presetMins)}",
                      modifier = Modifier.size(15.dp),
                    )
                  },
                  modifier = Modifier.testTag("settings_preset_chip_${presetMins}m"),
                )
              }

              FilledTonalButton(
                onClick = { showAddPresetDialog = true },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("add_custom_preset_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                SingleLineFitText(
                  text = "Add Preset",
                  style = MaterialTheme.typography.labelMedium,
                )
              }
            }
          }
        }
      }

      // 2. Quick Lock & Session Controls
      item(key = "confirmation_delays", contentType = "confirmation_delays_card") {
        val isHighlighted =
          highlightedId == "pre_lock_delay" ||
            highlightedId == "warn_zero_allowed" ||
            highlightedId == "extend_active_lock" ||
            highlightedId == "strict_no_cancel"
        val borderColor by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "prefs_session_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, borderColor),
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
                  imageVector = Icons.Filled.Tune,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Quick Lock & Session Controls",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              StatusPill(
                text = if (prefs.preLockDelaySeconds == 0) "INSTANT" else "${prefs.preLockDelaySeconds}S DELAY",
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
                    selected = prefs.preLockDelaySeconds == seconds,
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
              checked = prefs.warnZeroAllowedApps,
              testTag = "toggle_warn_zero_allowed_apps",
              highlight = highlightedId == "warn_zero_allowed",
              onCheckedChange = {
                modifiedSettings = true
                onSetWarnZeroAllowedApps(it)
              },
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Allow extending active locks",
              subtitle =
                "Show quick +15m, +30m, and +1h buttons while a Lock Now session is running.",
              checked = prefs.extendActiveLockEnabled,
              testTag = "toggle_extend_active_lock",
              highlight = highlightedId == "extend_active_lock",
              onCheckedChange = {
                modifiedSettings = true
                onSetExtendActiveLockEnabled(it)
              },
            )

            AnimatedVisibility(visible = prefs.extendActiveLockEnabled) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Box(modifier = Modifier.padding(12.dp)) {
                  SettingsToggleRow(
                    title = "Require phone unlocked to extend",
                    subtitle =
                      "On by default — prevents anyone from adding extra time to your active lock while your phone is still locked.",
                    checked = prefs.extendActiveLockRequireUnlocked,
                    testTag = "toggle_extend_require_unlocked",
                    onCheckedChange = {
                      modifiedSettings = true
                      onSetExtendActiveLockRequireUnlocked(it)
                    },
                  )
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Strict No-Cancel lock toggle",
              subtitle =
                "Show a one-tap Strict No-Cancel option on Lock Now for commitment sessions that cannot be cancelled early until finished.",
              checked = prefs.strictNoCancelFeatureEnabled,
              testTag = "toggle_strict_no_cancel_feature",
              highlight = highlightedId == "strict_no_cancel",
              onCheckedChange = {
                modifiedSettings = true
                onSetStrictNoCancelFeatureEnabled(it)
              },
            )
          }
        }
      }

      // 3. Enforcement, Lists & App Installs
      item(key = "enforcement_defaults", contentType = "enforcement_defaults_card") {
        val isHighlighted =
          highlightedId == "allowlist_enforcement_action" ||
            highlightedId == "delay_schedule_lock_until_close" ||
            highlightedId == "daily_launch_limits" ||
            highlightedId == "auto_block_new_installs"
        val borderColor by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "prefs_enforcement_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, borderColor),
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
                  imageVector = Icons.Filled.PhonelinkLock,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "App Behavior & List Defaults",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              StatusPill(
                text = prefs.allowlistEnforcementAction.displayLabel.uppercase(),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "When leaving allowed apps during Allowlist lock",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text =
                  when (prefs.allowlistEnforcementAction) {
                    AllowlistEnforcementAction.LOCK_SCREEN ->
                      "Default — returns Home and immediately locks the phone screen whenever an unlisted app or launcher opens. Schedules can also override this individually."
                    AllowlistEnforcementAction.OPEN_DRAWER ->
                      "Redirects straight to your Allowed Apps Drawer instead of locking the phone screen (soft focus mode)."
                    AllowlistEnforcementAction.LOCKED_POPUP_AND_DRAWER ->
                      "Shows a friendly focus-locked notice with a large button to open your Allowed Apps Drawer."
                  },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                AllowlistEnforcementAction.entries.forEach { action ->
                  FilterChip(
                    selected = prefs.allowlistEnforcementAction == action,
                    onClick = {
                      modifiedSettings = true
                      onSetAllowlistEnforcementAction(action)
                    },
                    label = { Text(action.displayLabel) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                    modifier = Modifier.testTag("allowlist_action_${action.storageKey}_chip"),
                  )
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Wait to lock until app closes",
              subtitle =
                "If saving or enabling a currently active schedule, keep Allagí open until you leave or close it.",
              checked = prefs.delayScheduleLockUntilAppCloses,
              lockedByAccountability = lockEnableDelayUntilClose,
              testTag = "toggle_delay_schedule_lock_until_close",
              highlight = highlightedId == "delay_schedule_lock_until_close",
              onCheckedChange = { enable ->
                if (enable && lockEnableDelayUntilClose) {
                  accGateError = null
                  isAccGateVerifying = false
                  pendingDelayUntilCloseApproval = true
                } else {
                  modifiedSettings = true
                  onSetDelayScheduleLockUntilAppCloses(enable)
                }
              },
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Enable daily app launch limits",
              subtitle =
                "Off by default — turns on per-list caps for daily app opens and maximum minutes per session inside the Lists editor.",
              checked = prefs.dailyLaunchLimitsFeatureEnabled,
              testTag = "toggle_daily_launch_limits_feature",
              highlight = highlightedId == "daily_launch_limits",
              onCheckedChange = {
                modifiedSettings = true
                onSetDailyLaunchLimitsFeatureEnabled(it)
              },
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Auto-block newly installed apps during locks",
              subtitle =
                "Off by default — automatically blocks or quarantines newly installed Play Store or APK apps while a lock is active so installs can't bypass focus.",
              checked = prefs.autoBlockNewInstallsEnabled,
              testTag = "toggle_auto_block_new_installs",
              highlight = highlightedId == "auto_block_new_installs",
              onCheckedChange = { enabled ->
                if (enabled && !PermissionStatusHelper.isAccessibilityServiceEnabled(context)) {
                  pendingPermissionRequest =
                    PermissionRequirementRequest(
                      kind = PermissionRequirementKind.ACCESSIBILITY,
                      featureName = "Auto-block newly installed apps",
                      detail =
                        "Allagí's Accessibility Service must be enabled to detect and automatically block newly installed apps while a lock is active.",
                    )
                } else {
                  modifiedSettings = true
                  onSetAutoBlockNewInstalls(enabled, prefs.autoBlockNewInstallsMode)
                }
              },
            )

            AnimatedVisibility(visible = prefs.autoBlockNewInstallsEnabled) {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = "Action for new installs",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  AutoBlockNewInstallsMode.entries.forEach { mode ->
                    FilterChip(
                      selected = prefs.autoBlockNewInstallsMode == mode,
                      onClick = {
                        modifiedSettings = true
                        onSetAutoBlockNewInstalls(true, mode)
                      },
                      label = { Text(mode.displayLabel) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                          selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                      modifier = Modifier.testTag("auto_block_mode_${mode.storageKey}_chip"),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 4. App-Open Privacy Lock (Biometrics / PIN)
      item(key = "security_and_privacy", contentType = "biometric_lock_card") {
        val isHighlighted = highlightedId == "app_open_biometric"
        val borderColor by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "prefs_bio_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, borderColor),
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
                  imageVector = Icons.Filled.Fingerprint,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "App-Open Privacy Lock",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              StatusPill(
                text = if (prefs.appOpenBiometricLockEnabled) "ON" else "OFF",
                containerColor =
                  if (prefs.appOpenBiometricLockEnabled) MaterialTheme.colorScheme.secondaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor =
                  if (prefs.appOpenBiometricLockEnabled) MaterialTheme.colorScheme.onSecondaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            SettingsToggleRow(
              title = "Require biometrics or device PIN on open",
              subtitle =
                "Off by default — asks for your fingerprint, face, or phone screen lock PIN before displaying Allagí (separate from Accountability Lock).",
              checked = prefs.appOpenBiometricLockEnabled,
              testTag = "toggle_app_open_biometric_lock",
              highlight = isHighlighted,
              onCheckedChange = { enabled ->
                if (enabled && !PermissionStatusHelper.isDeviceSecure(context)) {
                  pendingPermissionRequest =
                    PermissionRequirementRequest(
                      kind = PermissionRequirementKind.DEVICE_SCREEN_LOCK,
                      featureName = "App-Open Privacy Lock",
                      detail =
                        "Your device needs a PIN, pattern, password, or biometric screen lock set up in Android Security Settings before App-Open Privacy Lock can protect Allagí.",
                    )
                } else {
                  modifiedSettings = true
                  onSetAppOpenBiometricLock(enabled, prefs.appOpenBiometricTimeoutSeconds)
                }
              },
            )

            AnimatedVisibility(visible = prefs.appOpenBiometricLockEnabled) {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = "Re-lock timeout after leaving Allagí",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  listOf(
                    0 to "Immediate",
                    15 to "15s",
                    30 to "30s",
                    60 to "1m",
                    300 to "5m",
                  ).forEach { (secs, label) ->
                    FilterChip(
                      selected = prefs.appOpenBiometricTimeoutSeconds == secs,
                      onClick = {
                        modifiedSettings = true
                        onSetAppOpenBiometricLock(true, secs)
                      },
                      label = { Text(label) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                          selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                      modifier = Modifier.testTag("biometric_timeout_${secs}s_chip"),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 5. Feedback, Chimes & Event Log Cap
      item(key = "feedback_and_logs", contentType = "feedback_logs_card") {
        val isHighlighted =
          highlightedId == "haptic_feedback" || highlightedId == "lock_event_log_limit"
        val borderColor by
          animateColorAsState(
            targetValue =
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "prefs_feedback_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, borderColor),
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
                  imageVector = Icons.Filled.NotificationsActive,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Haptics, Chimes & History",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              StatusPill(
                text = prefs.hapticFeedbackMode.displayLabel.uppercase(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Haptic Feedback Intensity",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Tactile vibration strength when starting, extending, or stopping locks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                HapticFeedbackMode.entries.forEach { mode ->
                  FilterChip(
                    selected = prefs.hapticFeedbackMode == mode,
                    onClick = {
                      modifiedSettings = true
                      onSetHapticFeedbackMode(mode)
                    },
                    label = { Text(mode.displayLabel) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                    modifier = Modifier.testTag("haptic_mode_${mode.storageKey}_chip"),
                  )
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            SettingsToggleRow(
              title = "Focus start & finish chimes",
              subtitle =
                "Play a gentle subtle tone when a lock session begins or finishes (respects phone silent mode).",
              checked = prefs.focusChimesEnabled,
              testTag = "toggle_focus_chimes",
              highlight = highlightedId == "haptic_feedback",
              onCheckedChange = {
                modifiedSettings = true
                onSetFocusChimesEnabled(it)
              },
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Lock Event Log History Cap",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text =
                  "Keeps a rolling buffer of recent lock sessions (10 by default). Each new session deletes the oldest entry once the cap is reached.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(
                  10 to "10",
                  25 to "25",
                  50 to "50",
                  100 to "100",
                  0 to "Unlimited",
                ).forEach { (limit, label) ->
                  FilterChip(
                    selected = prefs.lockEventLogLimit == limit,
                    onClick = {
                      modifiedSettings = true
                      onSetLockEventLogLimit(limit)
                    },
                    label = { Text(label) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                    modifier = Modifier.testTag("event_log_limit_${limit}_chip"),
                  )
                }
              }
            }
          }
        }
      }

      // 6. Time Format Preference
      item(key = "time_format", contentType = "time_format_card") {
        val currentFormat = prefs.timeFormatPreference
        val isTimeHighlighted = highlightedId == "time_format"
        val timeBorder by
          animateColorAsState(
            targetValue =
              if (isTimeHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "prefs_time_format_border",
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
                  text = "Time Format",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              StatusPill(
                text = currentFormat.displayLabel.uppercase(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }

            Text(
              text = "Choose how schedule times and lock end times appear across Allagí.",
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

      item(key = "bottom_spacer", contentType = "bottom_spacer") { Spacer(Modifier.height(52.dp)) }
    }

    BackToTopButton(
      visible = showBackToTop,
      onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
    )
  }

  if (showAddPresetDialog) {
    AddPresetDurationDialog(
      allowExtendedDays = allowExtendedDuration,
      onDismiss = { showAddPresetDialog = false },
      onAdd = { mins ->
        modifiedSettings = true
        onAddCustomDurationPreset(mins)
        showAddPresetDialog = false
      },
    )
  }

  if (pendingDelayUntilCloseApproval) {
    VerifyPasswordDialog(
      title = "Enable Deferred Schedule Lock",
      subtitle =
        "This delays locking while Allagí remains open when an active schedule starts. Enter your Accountability Password or partner key to enable.",
      confirmLabel = "Enable",
      isDestructive = false,
      isAccountabilityPassword = true,
      hasBoundNfc = prefs.hasAccountabilityNfcTag,
      hasBoundQr = prefs.hasAccountabilityQrCode,
      onVerifyPartnerToken = onVerifyAccountabilityToken,
      errorMessage = accGateError,
      isVerifying = isAccGateVerifying,
      onDismiss = {
        pendingDelayUntilCloseApproval = false
        accGateError = null
      },
      onConfirm = { candidate ->
        isAccGateVerifying = true
        onVerifyAccountabilityPassword(candidate) { error ->
          isAccGateVerifying = false
          if (error == null) {
            modifiedSettings = true
            pendingDelayUntilCloseApproval = false
            accGateError = null
            onSetDelayScheduleLockUntilAppCloses(true)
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

@Composable
internal fun AddPresetDurationDialog(
  allowExtendedDays: Boolean,
  onDismiss: () -> Unit,
  onAdd: (Int) -> Unit,
) {
  val maxDuration =
    if (allowExtendedDays) EXTENDED_MAX_DURATION_MINUTES else STANDARD_MAX_DURATION_MINUTES
  var days by remember { mutableIntStateOf(0) }
  var hours by remember { mutableIntStateOf(0) }
  var minutes by remember { mutableIntStateOf(25) }

  val rawTotal =
    (if (allowExtendedDays) days * STANDARD_MAX_DURATION_MINUTES else 0) + hours * 60 + minutes
  val clampedTotal = rawTotal.coerceIn(0, maxDuration)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Quick Lock Preset") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Create a custom quick-select button for the Lock screen.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (allowExtendedDays) {
            DurationUnitStepper(
              label = "Days",
              value = days,
              maxValue = 30,
              onValueChange = { days = it },
              testTagPrefix = "preset_add_days",
              modifier = Modifier.weight(1f),
            )
          }
          DurationUnitStepper(
            label = "Hours",
            value = hours,
            maxValue = if (allowExtendedDays) 23 else 24,
            onValueChange = { hours = it },
            testTagPrefix = "preset_add_hours",
            modifier = Modifier.weight(1f),
          )
          DurationUnitStepper(
            label = "Minutes",
            value = minutes,
            maxValue = 59,
            onValueChange = { minutes = it },
            testTagPrefix = "preset_add_minutes",
            modifier = Modifier.weight(1f),
          )
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color =
            if (clampedTotal == 0) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text =
              if (clampedTotal == 0) "Enter at least 1 minute"
              else "Preset button: ${formatDurationHuman(clampedTotal)}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color =
              if (clampedTotal == 0) MaterialTheme.colorScheme.onErrorContainer
              else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onAdd(clampedTotal.coerceAtLeast(1)) },
        enabled = clampedTotal >= 1,
        modifier = Modifier.testTag("confirm_add_preset_button"),
      ) {
        SingleLineFitText(text = "Add Button")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

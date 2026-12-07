package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.VaultLockPreferences
import com.example.domain.AccountabilityCooldownConfig
import com.example.domain.AccountabilityLockPolicy
import com.example.ui.components.ACCOUNTABILITY_FULL_DISCLOSURE_BULLETS
import com.example.ui.components.AccountabilityCooldownCard
import com.example.ui.components.AccountabilityFeaturesHelpDialog
import com.example.ui.components.AccountabilityWarningDialog
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.BackToTopButton
import com.example.ui.components.ConfigureAccountabilityPasswordDialog
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Dedicated full-screen settings page for Accountability Lock (opened from the compact card in
 * Advanced Settings or Settings search). Protected by an Accountability Password gate whenever a
 * password is set and re-locks immediately when exited.
 */
@Composable
fun AccountabilityLockScreen(
  preferences: VaultLockPreferences,
  onBack: () -> Unit,
  onSetAccountabilityLockEnabled: (Boolean) -> Unit,
  onSetAppAccountabilityLockEnabled: (Boolean) -> Unit,
  onSetScheduleAccountabilityLockEnabled: (Boolean) -> Unit,
  onSetPauseDeactivationPasswordForAppLock: (Boolean) -> Unit,
  onSetBlockDeactivationPasswordForSchedules: (Boolean) -> Unit,
  onSetAccountabilityCooldownConfig: (AccountabilityCooldownConfig) -> Unit,
  onCheckMatchesDeactivationPassword: (String, (Boolean) -> Unit) -> Unit,
  onSetOrChangeAccountabilityPassword: (String?, String, (String?) -> Unit) -> Unit,
  onRemoveAccountabilityPassword: (String, (String?) -> Unit) -> Unit,
  scrollTo: String? = null,
  onNotifySettingsSaved: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val enabled = preferences.accountabilityLockEnabled
  val hasAccPassword = preferences.hasAccountabilityPassword
  val isAppLockOn = preferences.appAccountabilityLockEnabled
  val isScheduleLockOn = preferences.scheduleAccountabilityLockEnabled && !isAppLockOn
  val isActive = AccountabilityLockPolicy.isAccountabilityActive(preferences)
  val subControlsEnabled = enabled && hasAccPassword

  var showEnableMasterWarning by remember { mutableStateOf(false) }
  var showDisableMasterConfirm by remember { mutableStateOf(false) }
  var showEnableAppLockWarning by remember { mutableStateOf(false) }
  var showEnableScheduleLockWarning by remember { mutableStateOf(false) }
  var showConfigurePasswordDialog by remember { mutableStateOf(false) }
  var configureError by remember { mutableStateOf<String?>(null) }
  var isSavingPassword by remember { mutableStateOf(false) }
  var showRemovePasswordDialog by remember { mutableStateOf(false) }
  var removeError by remember { mutableStateOf<String?>(null) }
  var isRemovingPassword by remember { mutableStateOf(false) }
  var showDisclosuresDialog by remember { mutableStateOf(false) }
  var showFeaturesHelpDialog by remember { mutableStateOf(false) }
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
        "password" -> 2 to 0
        "app_lock" -> 3 to 0
        "schedule_lock" -> 3 to 220
        "cooldown" -> 4 to 0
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
            modifier = Modifier.testTag("accountability_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Advanced Settings",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Accountability Lock",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Separate password, lock mode & repeating cooldowns.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = { showFeaturesHelpDialog = true },
            modifier = Modifier.testTag("accountability_page_help_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.HelpOutline,
              contentDescription = "How Accountability Lock works",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          StatusPill(
            text =
              when {
                isActive && isAppLockOn -> "APP"
                isActive && isScheduleLockOn -> "SCHEDULE"
                isActive -> "ARMED"
                enabled -> "SETUP"
                else -> "OFF"
              },
            containerColor =
              when {
                isActive -> MaterialTheme.colorScheme.errorContainer
                enabled -> MaterialTheme.colorScheme.tertiaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
              },
            contentColor =
              when {
                isActive -> MaterialTheme.colorScheme.onErrorContainer
                enabled -> MaterialTheme.colorScheme.onTertiaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
            dotColor =
              when {
                isActive -> MaterialTheme.colorScheme.error
                enabled -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
          )
        }
      }

      // 1. Active Status & Master Toggle
      item(key = "status_master", contentType = "status_master_card") {
        val statusBorder by
          animateColorAsState(
            targetValue =
              when {
                isActive -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                enabled -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant
              },
            animationSpec = tween(220),
            label = "acc_status_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, statusBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SettingsToggleRow(
              title = "Accountability Lock Active",
              subtitle =
                when {
                  isActive && isAppLockOn ->
                    "Full app lock is active. Opening Allagí and all of Advanced Settings require your Accountability Password. Re-locks immediately when you exit."
                  isActive && isScheduleLockOn ->
                    "Per-schedule lock is active. Advanced Settings stays open, while this page, Device Setup, backup imports, and bypassable settings require your password."
                  isActive ->
                    "Password saved. Pick App Accountability Lock or Schedule Accountability Lock below to enforce protection."
                  enabled ->
                    "Enabled — complete Step 1 below to set your separate Accountability Password."
                  else ->
                    "Currently off. Turn on to activate Accountability Lock after acknowledging disclosures."
                },
              checked = enabled,
              testTag = "accountability_page_master_switch",
              onCheckedChange = { checked ->
                if (checked) showEnableMasterWarning = true else showDisableMasterConfirm = true
              },
            )
          }
        }
      }

      // 2. Accountability Password
      item(key = "password", contentType = "password_card") {
        val isHighlighted = highlightedId == "password"
        Surface(
          shape = MaterialTheme.shapes.large,
          color =
            if (hasAccPassword) MaterialTheme.colorScheme.surfaceContainer
            else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
          border =
            BorderStroke(
              if (isHighlighted) 2.dp else 1.dp,
              when {
                isHighlighted -> MaterialTheme.colorScheme.primary
                hasAccPassword -> MaterialTheme.colorScheme.outlineVariant
                else -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
              },
            ),
          modifier = Modifier.fillMaxWidth().testTag("accountability_password_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = if (hasAccPassword) Icons.Filled.Lock else Icons.Filled.Warning,
                contentDescription = null,
                tint =
                  if (hasAccPassword) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    if (hasAccPassword) "Accountability Password Set"
                    else "Step 1: Set Accountability Password",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text =
                    when {
                      hasAccPassword && !enabled ->
                        "Saved while Accountability Lock is off. Changing or removing it still requires entering your current password."
                      hasAccPassword ->
                        "Separate from your Deactivation Password. Stored locally as a one-way salted PBKDF2 hash and never exported in backups."
                      !enabled ->
                        "You can set a password now even while Accountability Lock is off. Modes and cooldown options below activate once turned on."
                      else ->
                        "Lock modes and cooldown controls below stay locked until you create a separate Accountability Password."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (hasAccPassword) {
              AdaptiveButtonRow(
                first = { btnMod ->
                  OutlinedButton(
                    onClick = {
                      configureError = null
                      showConfigurePasswordDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = btnMod.testTag("change_accountability_password_button"),
                  ) {
                    SingleLineFitText(text = "Change Password")
                  }
                },
                second = { btnMod ->
                  OutlinedButton(
                    onClick = {
                      removeError = null
                      showRemovePasswordDialog = true
                    },
                    colors =
                      ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                      ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = btnMod.testTag("remove_accountability_password_button"),
                  ) {
                    SingleLineFitText(text = "Remove Password")
                  }
                },
              )
            } else {
              Button(
                onClick = {
                  configureError = null
                  showConfigurePasswordDialog = true
                },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                  ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("set_accountability_password_button"),
              ) {
                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                SingleLineFitText(text = "Set Accountability Password")
              }
            }
          }
        }
      }

      // 3. Lock Modes (Mutually Exclusive)
      item(key = "modes", contentType = "modes_card") {
        val isModesHighlighted = highlightedId == "app_lock" || highlightedId == "schedule_lock"
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              if (isModesHighlighted) 2.dp else 1.dp,
              if (isModesHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(16.dp)
                .alpha(if (subControlsEnabled) 1f else 0.55f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Lock Mode (Choose One)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }

            Text(
              text =
                "App Accountability Lock and Schedule Accountability Lock are mutually exclusive — turning one on automatically switches the other off.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Mode 1: App Accountability Lock
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border =
                BorderStroke(
                  1.dp,
                  when {
                    highlightedId == "app_lock" -> MaterialTheme.colorScheme.primary
                    isAppLockOn && subControlsEnabled ->
                      MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                  },
                ),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                SettingsToggleRow(
                  title = "App Accountability Lock",
                  subtitle =
                    "Locks the entire Allagí app whenever opened and places a full password bar over all of Advanced Settings and Device Setup.",
                  checked = isAppLockOn,
                  enabled = subControlsEnabled,
                  testTag = "app_accountability_lock_switch",
                  onCheckedChange = { checked ->
                    if (checked) {
                      showEnableAppLockWarning = true
                    } else {
                      modifiedSettings = true
                      onSetAppAccountabilityLockEnabled(false)
                    }
                  },
                )

                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceContainer,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier =
                      Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                      Text(
                        text = "Pause Deactivation Password",
                        style = MaterialTheme.typography.titleSmall,
                      )
                      Text(
                        text =
                          "On by default. While App Accountability Lock is active, your regular Deactivation Password is temporarily paused (not erased) and the Accountability Password is required instead.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Switch(
                      checked = preferences.pauseDeactivationPasswordForAppLock,
                      enabled = subControlsEnabled,
                      onCheckedChange = { checked ->
                        modifiedSettings = true
                        onSetPauseDeactivationPasswordForAppLock(checked)
                      },
                      modifier = Modifier.testTag("pause_deactivation_for_app_lock_switch"),
                    )
                  }
                }
              }
            }

            // Mode 2: Schedule Accountability Lock
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border =
                BorderStroke(
                  1.dp,
                  when {
                    highlightedId == "schedule_lock" -> MaterialTheme.colorScheme.primary
                    isScheduleLockOn && subControlsEnabled ->
                      MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                  },
                ),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                SettingsToggleRow(
                  title = "Schedule Accountability Lock",
                  subtitle =
                    "Adds a per-schedule Accountability Lock switch. Keeps Advanced Settings accessible for safe options while requiring your password anytime for tagged schedules, linked lists, Device Setup, and bypassable settings.",
                  checked = isScheduleLockOn,
                  enabled = subControlsEnabled,
                  testTag = "schedule_accountability_lock_switch",
                  onCheckedChange = { checked ->
                    if (checked) {
                      showEnableScheduleLockWarning = true
                    } else {
                      modifiedSettings = true
                      onSetScheduleAccountabilityLockEnabled(false)
                    }
                  },
                )

                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceContainer,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier =
                      Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                      Text(
                        text = "Block Deactivation Password on protected schedules",
                        style = MaterialTheme.typography.titleSmall,
                      )
                      Text(
                        text =
                          "On by default. While a protected schedule is running, your regular Deactivation Password will not stop it — the Accountability Password is required instead. Turning this off also locks Deactivation Password edits behind your Accountability Password.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Switch(
                      checked = preferences.blockDeactivationPasswordForSchedules,
                      enabled = subControlsEnabled,
                      onCheckedChange = { checked ->
                        modifiedSettings = true
                        onSetBlockDeactivationPasswordForSchedules(checked)
                      },
                      modifier = Modifier.testTag("block_deactivation_for_schedules_switch"),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 4. Customizable Wrong-Attempt Cooldown (with repeating max cap)
      item(key = "cooldown", contentType = "cooldown_card") {
        AccountabilityCooldownCard(
          config = preferences.accountabilityCooldownConfig,
          controlsEnabled = subControlsEnabled,
          isHighlighted = highlightedId == "cooldown",
          onUpdateConfig = { updated ->
            modifiedSettings = true
            onSetAccountabilityCooldownConfig(updated)
          },
        )
      }

      // 5. Backup rules & full disclosures review
      item(key = "disclosures", contentType = "disclosures_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Backup Rules & Disclosures",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Text(
              text =
                "Exported JSON backups never include your Accountability Password, Accountability settings, cooldown preferences, or per-schedule accountability tags. Importing a backup requires your Accountability Password while active.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = { showDisclosuresDialog = true },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("review_accountability_disclosures_button"),
            ) {
              SingleLineFitText(text = "Review Full Disclosures")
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

  // --- Dialogs ---

  if (showFeaturesHelpDialog) {
    AccountabilityFeaturesHelpDialog(onDismiss = { showFeaturesHelpDialog = false })
  }

  if (showEnableMasterWarning) {
    AccountabilityWarningDialog(
      title = "Enable Accountability Lock?",
      intro =
        "Warning: once a password is set, you can lose access to the following without it:",
      bulletPoints = ACCOUNTABILITY_FULL_DISCLOSURE_BULLETS,
      checkboxLabel =
        "I understand what gets locked behind this password and that there is no offline recovery if I forget it.",
      confirmLabel = "Enable Accountability Lock",
      testTagPrefix = "acc_master_warning",
      onDismiss = { showEnableMasterWarning = false },
      onConfirm = {
        showEnableMasterWarning = false
        modifiedSettings = true
        onSetAccountabilityLockEnabled(true)
      },
    )
  }

  if (showDisableMasterConfirm) {
    AlertDialog(
      onDismissRequest = { showDisableMasterConfirm = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.AdminPanelSettings,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text("Turn Off Accountability Lock?") },
      text = {
        Text(
          "This will stop gating Allagí, Advanced Settings, Device Setup, backup imports, and protected schedules. Your saved Accountability Password stays stored unless you also tap Remove Password. If your regular Deactivation Password was paused, it will resume automatically."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDisableMasterConfirm = false
            modifiedSettings = true
            onSetAccountabilityLockEnabled(false)
          },
          modifier = Modifier.testTag("confirm_disable_accountability_button"),
        ) {
          Text("Turn Off")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDisableMasterConfirm = false }) { Text("Cancel") }
      },
    )
  }

  if (showEnableAppLockWarning) {
    val switchingFromSchedule = isScheduleLockOn
    AccountabilityWarningDialog(
      title = "Enable App Accountability Lock?",
      intro =
        "Once turned on, Allagí cannot be used without first entering your Accountability Password.",
      bulletPoints =
        buildList {
          add(
            "Opening Allagí requires entering your Accountability Password before any screen can be viewed or changed."
          )
          add(
            "All of Advanced Settings and Device Setup require your Accountability Password and re-lock immediately on exit."
          )
          add(
            "Screen rotation will not force you to re-enter the password, and you can finish configuring settings during this visit."
          )
          if (preferences.pauseDeactivationPasswordForAppLock) {
            add(
              "Because \"Pause Deactivation Password\" is ON, your regular Deactivation Password will be temporarily paused (not deleted) and unlocking early requires the Accountability Password."
            )
          }
          if (switchingFromSchedule) {
            add(
              "Schedule Accountability Lock is currently ON and will be turned OFF automatically because the two modes are mutually exclusive."
            )
          }
        },
      checkboxLabel =
        "I have saved my Accountability Password and understand Allagí and Advanced Settings will lock behind it.",
      confirmLabel = "Enable App Lock",
      testTagPrefix = "acc_app_lock_warning",
      onDismiss = { showEnableAppLockWarning = false },
      onConfirm = {
        showEnableAppLockWarning = false
        modifiedSettings = true
        onSetAppAccountabilityLockEnabled(true)
      },
    )
  }

  if (showEnableScheduleLockWarning) {
    val switchingFromApp = isAppLockOn
    AccountabilityWarningDialog(
      title = "Enable Schedule Accountability Lock?",
      intro =
        "This enables an Accountability Lock switch inside each schedule in the Schedules tab.",
      bulletPoints =
        buildList {
          add(
            "Any schedule you tag with Accountability Lock requires the Accountability Password to turn off, edit, or delete at any time — whether active or inactive."
          )
          add(
            "App lists linked to an enabled protected schedule (and changing the Default List if inherited) also require the Accountability Password at any time."
          )
          add(
            "Advanced Settings stays accessible for safe preferences, while this page, Device Setup, and bypassable settings (Multi-Day off, Guard Settings off, Face Unlock off, Auto-Lock off, Wait-until-close on, Emergency/Keyboards on) require the Accountability Password anytime."
          )
          if (preferences.blockDeactivationPasswordForSchedules) {
            add(
              "While a protected schedule is active, your regular Deactivation Password will not stop it — the Accountability Password is required instead."
            )
          }
          if (switchingFromApp) {
            add(
              "App Accountability Lock is currently ON and will be turned OFF automatically because the two modes are mutually exclusive."
            )
          }
        },
      checkboxLabel =
        "I understand protected schedules, linked app lists, and bypassable settings cannot be weakened without my Accountability Password.",
      confirmLabel = "Enable Schedule Lock",
      testTagPrefix = "acc_schedule_lock_warning",
      onDismiss = { showEnableScheduleLockWarning = false },
      onConfirm = {
        showEnableScheduleLockWarning = false
        modifiedSettings = true
        onSetScheduleAccountabilityLockEnabled(true)
      },
    )
  }

  if (showConfigurePasswordDialog) {
    ConfigureAccountabilityPasswordDialog(
      hasExistingPassword = hasAccPassword,
      hasDeactivationPassword = preferences.hasDeactivationPassword,
      externalError = configureError,
      isSaving = isSavingPassword,
      onCheckMatchesDeactivation = onCheckMatchesDeactivationPassword,
      onDismiss = {
        showConfigurePasswordDialog = false
        configureError = null
      },
      onSubmit = { currentPwd, newPwd ->
        isSavingPassword = true
        onSetOrChangeAccountabilityPassword(
          if (hasAccPassword) currentPwd else null,
          newPwd,
        ) { err ->
          isSavingPassword = false
          if (err == null) {
            modifiedSettings = true
            showConfigurePasswordDialog = false
            configureError = null
          } else {
            configureError = err
          }
        }
      },
    )
  }

  if (showRemovePasswordDialog) {
    VerifyPasswordDialog(
      title = "Remove Accountability Password",
      subtitle =
        "Enter your current Accountability Password to remove it. Removing it turns off App and Schedule Accountability Lock modes until you set a new password.",
      confirmLabel = "Remove Password",
      isDestructive = true,
      isAccountabilityPassword = true,
      errorMessage = removeError,
      isVerifying = isRemovingPassword,
      onDismiss = {
        showRemovePasswordDialog = false
        removeError = null
      },
      onConfirm = { candidate ->
        isRemovingPassword = true
        onRemoveAccountabilityPassword(candidate) { err ->
          isRemovingPassword = false
          if (err == null) {
            modifiedSettings = true
            showRemovePasswordDialog = false
            removeError = null
          } else {
            removeError = err
          }
        }
      },
    )
  }

  if (showDisclosuresDialog) {
    AlertDialog(
      onDismissRequest = { showDisclosuresDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.AdminPanelSettings,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text("Accountability Lock Disclosures") },
      text = {
        LazyColumn(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(ACCOUNTABILITY_FULL_DISCLOSURE_BULLETS.size) { index ->
            Text(
              text = "• ${ACCOUNTABILITY_FULL_DISCLOSURE_BULLETS[index]}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showDisclosuresDialog = false }) { Text("Close") }
      },
    )
  }
}

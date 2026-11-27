package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DrawerSortMode
import com.example.domain.ChangelogCatalog
import com.example.ui.VaultLockUiState
import com.example.ui.components.ConfigurePasswordDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog

private enum class SettingsVerifyAction {
  DISABLE_PASSWORD,
  ENABLE_EMERGENCY_AND_KEYBOARDS,
}

@Composable
fun SettingsScreen(
  uiState: VaultLockUiState,
  onSetSeparateAllowlists: (Boolean) -> Unit,
  onSetLockAtScheduleStart: (Boolean) -> Unit,
  onSetPreferDeviceAdminLock: (Boolean) -> Unit,
  onSetCooldownMillis: (Long) -> Unit,
  onSetAllowEmergencyAndKeyboards: (Boolean) -> Unit,
  onVerifyAndEnableEmergencyAndKeyboards: (String, (String?) -> Unit) -> Unit,
  onSetOrChangeDeactivationPassword: (String?, String, (String?) -> Unit) -> Unit,
  onDisableDeactivationPassword: (String, (String?) -> Unit) -> Unit,
  onSetDrawerSortMode: (DrawerSortMode) -> Unit,
  onOpenDrawerOrganizer: () -> Unit,
  onOpenChangelog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isAnyLockActive = uiState.activeLockState.isAnyLockActive
  val hasPassword = uiState.preferences.hasDeactivationPassword
  val allowEmergency = uiState.preferences.allowEmergencyAndKeyboards
  val sortMode = uiState.preferences.drawerSortMode
  val folderCount = uiState.drawerFolders.size
  val hiddenCount = uiState.drawerAppConfigs.values.count { it.isHidden }

  var showConfigurePasswordDialog by remember { mutableStateOf(false) }
  var configurePasswordError by remember { mutableStateOf<String?>(null) }
  var isSavingPassword by remember { mutableStateOf(false) }

  var pendingVerifyAction by remember { mutableStateOf<SettingsVerifyAction?>(null) }
  var verifyPasswordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(contentType = "header") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "App Settings",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Configure deactivation password, safety exemptions, and enforcement behavior.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // 1. Deactivation Password Card
      item(contentType = "password_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              1.dp,
              if (hasPassword) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
              else MaterialTheme.colorScheme.outlineVariant,
            ),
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
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = {
                    configurePasswordError = null
                    showConfigurePasswordDialog = true
                  },
                  enabled = !isAnyLockActive,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("change_password_button"),
                ) {
                  Text("Change Password")
                }

                OutlinedButton(
                  onClick = {
                    verifyPasswordError = null
                    pendingVerifyAction = SettingsVerifyAction.DISABLE_PASSWORD
                  },
                  enabled = !isAnyLockActive,
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      contentColor = MaterialTheme.colorScheme.error
                    ),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("disable_password_button"),
                ) {
                  Text("Turn Off")
                }
              }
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
                Text("Enable & Set Password")
              }
            }
          }
        }
      }

      // 2. Optional Safety Exemptions (Pre-Allowed Emergency & Keyboards)
      item(contentType = "safety_exemptions_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              1.dp,
              if (allowEmergency) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
              else MaterialTheme.colorScheme.outlineVariant,
            ),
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
                  imageVector = Icons.Filled.LocalHospital,
                  contentDescription = null,
                  tint =
                    if (allowEmergency) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "Pre-Allowed Exemptions",
                  style = MaterialTheme.typography.titleMedium,
                )
              }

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
                  "Emergency calls, dialer apps, and enabled keyboards (${uiState.alwaysAllowedPackages.size} packages) are automatically allowed."
                } else {
                  "Off by default — zero apps are pre-allowed on install. Turn on to automatically exempt Emergency Calls, Dialer, and Keyboards."
                },
              checked = allowEmergency,
              testTag = "toggle_emergency_keyboards",
              onCheckedChange = { enable ->
                if (enable && isAnyLockActive && hasPassword) {
                  verifyPasswordError = null
                  pendingVerifyAction = SettingsVerifyAction.ENABLE_EMERGENCY_AND_KEYBOARDS
                } else {
                  onSetAllowEmergencyAndKeyboards(enable)
                }
              },
            )
          }
        }
      }

      // 3. Notification Drawer Customization Card
      item(contentType = "drawer_customization_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.Tune,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Notification Drawer Layout",
                  style = MaterialTheme.typography.titleMedium,
                )
              }

              StatusPill(
                text = sortMode.displayLabel.uppercase(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }

            SettingsToggleRow(
              title = "Auto-sort by most used",
              subtitle =
                "Rank your most frequently launched apps first inside the notification drawer.",
              checked = sortMode == DrawerSortMode.MOST_USED,
              testTag = "settings_auto_sort_drawer_switch",
              onCheckedChange = { enabled ->
                onSetDrawerSortMode(if (enabled) DrawerSortMode.MOST_USED else DrawerSortMode.CUSTOM)
              },
            )

            Text(
              text = "$folderCount ${if (folderCount == 1) "folder" else "folders"} • $hiddenCount hidden ${if (hiddenCount == 1) "app" else "apps"}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FilledTonalButton(
              onClick = onOpenDrawerOrganizer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("open_drawer_organizer_button"),
            ) {
              Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text("Customize Order, Folders & Hidden Apps")
            }
          }
        }
      }

      // 4. Behavior Preferences
      item(contentType = "preferences_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text(
              text = "Enforcement Behavior",
              style = MaterialTheme.typography.titleLarge,
            )

            SettingsToggleRow(
              title = "Separate Lock Now & Scheduled allowlists",
              subtitle = "Keep different allowed app lists for instant locks vs recurring schedules.",
              checked = uiState.preferences.separateAllowlists,
              onCheckedChange = onSetSeparateAllowlists,
            )

            SettingsToggleRow(
              title = "Lock right at schedule start time",
              subtitle = "Trigger an immediate screen lock when a schedule window opens.",
              checked = uiState.preferences.lockAtScheduleStart,
              onCheckedChange = onSetLockAtScheduleStart,
            )

            SettingsToggleRow(
              title = "Prefer Device Admin lockNow()",
              subtitle = "Use DevicePolicyManager instead of Accessibility lock action when Admin is enabled.",
              checked = uiState.preferences.preferDeviceAdminLock,
              onCheckedChange = onSetPreferDeviceAdminLock,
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
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1000L to "1.0s", 1500L to "1.5s", 2000L to "2.0s").forEach { (ms, label) ->
                  FilterChip(
                    selected = uiState.preferences.cooldownMillis == ms,
                    onClick = { onSetCooldownMillis(ms) },
                    label = { Text(label) },
                  )
                }
              }
            }
          }
        }
      }

      // 5. Change Log Card
      item(contentType = "changelog_card") {
        val latest = ChangelogCatalog.entries.firstOrNull()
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
                  imageVector = Icons.Filled.History,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Updates & Change Log",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              if (latest != null) {
                StatusPill(
                  text = latest.versionLabel.uppercase(),
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }

            if (latest != null) {
              Text(
                text = "Latest: ${latest.title}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            OutlinedButton(
              onClick = onOpenChangelog,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("open_changelog_button"),
            ) {
              Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text("View Change Log")
            }
          }
        }
      }

      item(contentType = "spacer") { Spacer(Modifier.height(16.dp)) }
    }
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
            showConfigurePasswordDialog = false
            configurePasswordError = null
          } else {
            configurePasswordError = error
          }
        }
      },
    )
  }

  val verifyAction = pendingVerifyAction
  if (verifyAction != null) {
    val (title, subtitle, confirmLabel) =
      when (verifyAction) {
        SettingsVerifyAction.DISABLE_PASSWORD ->
          Triple(
            "Turn Off Deactivation Password",
            "Enter your current deactivation password to remove password protection.",
            "Turn Off",
          )
        SettingsVerifyAction.ENABLE_EMERGENCY_AND_KEYBOARDS ->
          Triple(
            "Allow Emergency & Keyboards",
            "A lock is currently active. Enter your deactivation password to pre-allow Emergency Calls and Keyboards.",
            "Enable",
          )
      }

    VerifyPasswordDialog(
      title = title,
      subtitle = subtitle,
      confirmLabel = confirmLabel,
      isDestructive = verifyAction == SettingsVerifyAction.DISABLE_PASSWORD,
      errorMessage = verifyPasswordError,
      isVerifying = isVerifying,
      onDismiss = {
        pendingVerifyAction = null
        verifyPasswordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        val cb: (String?) -> Unit = { error ->
          isVerifying = false
          if (error == null) {
            pendingVerifyAction = null
            verifyPasswordError = null
          } else {
            verifyPasswordError = error
          }
        }
        when (verifyAction) {
          SettingsVerifyAction.DISABLE_PASSWORD -> onDisableDeactivationPassword(candidate, cb)
          SettingsVerifyAction.ENABLE_EMERGENCY_AND_KEYBOARDS ->
            onVerifyAndEnableEmergencyAndKeyboards(candidate, cb)
        }
      },
    )
  }
}

@Composable
private fun SettingsToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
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

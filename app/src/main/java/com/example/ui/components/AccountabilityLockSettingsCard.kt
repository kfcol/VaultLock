package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.VaultLockPreferences
import com.example.domain.AccountabilityLockPolicy
import com.example.ui.screens.SettingsToggleRow

/** Concise lockout-risk checklist shown when enabling Accountability Lock. */
internal val ACCOUNTABILITY_FULL_DISCLOSURE_BULLETS =
  listOf(
    "No password recovery: your Accountability Password is stored as a one-way salted hash. If forgotten, Allagí cannot recover or reset it.",
    "Turning off or changing protection: once a password is set, turning Accountability Lock off, opening its settings page, or changing/removing the password requires it.",
    "Device Setup & permissions: opening Device Setup (including Device Admin controls) is locked behind the password whenever active.",
    "Backup restores: importing any JSON backup requires the Accountability Password while active.",
    "Protected locks & bypass toggles: active protected sessions, linked lists, and settings that could weaken locks cannot be changed without the password.",
    "Emergency access: keep Emergency Calls & Keyboards enabled if you want phone/dialer access during strict locks.",
  )

/**
 * Compact Accountability Lock card rendered inside Advanced Settings right below Deactivation
 * Password. Replaces the old inline dropdown: flip the master switch here, then tap the card to
 * open the dedicated Accountability Lock screen.
 */
@Composable
fun AccountabilityLockSettingsCard(
  preferences: VaultLockPreferences,
  isHighlighted: Boolean,
  isAdvancedAlreadyUnlocked: Boolean,
  onOpenAccountabilitySettings: () -> Unit,
  onModified: () -> Unit,
  onSetAccountabilityLockEnabled: (Boolean) -> Unit,
  onVerifyAndDisableAccountabilityLock: (String, (String?) -> Unit) -> Unit,
  modifier: Modifier = Modifier,
) {
  val enabled = preferences.accountabilityLockEnabled
  val hasAccPassword = preferences.hasAccountabilityPassword
  val isAppLockOn = preferences.appAccountabilityLockEnabled
  val isScheduleLockOn = preferences.scheduleAccountabilityLockEnabled && !isAppLockOn
  val isActive = AccountabilityLockPolicy.isAccountabilityActive(preferences)
  val needsPasswordToDisableHere =
    AccountabilityLockPolicy.requiresAccountabilityForAccountabilityPage(preferences) &&
      !isAdvancedAlreadyUnlocked

  var showEnableMasterWarning by remember { mutableStateOf(false) }
  var showDisableMasterConfirm by remember { mutableStateOf(false) }
  var showVerifyDisableDialog by remember { mutableStateOf(false) }
  var showFeaturesHelpDialog by remember { mutableStateOf(false) }
  var verifyError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  val cardBorder by
    animateColorAsState(
      targetValue =
        when {
          isHighlighted -> MaterialTheme.colorScheme.primary
          isActive -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
          enabled -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
          else -> MaterialTheme.colorScheme.outlineVariant
        },
      animationSpec = tween(220),
      label = "accountability_card_border",
    )

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, cardBorder),
    modifier = modifier.fillMaxWidth().testTag("accountability_lock_card"),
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
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.AdminPanelSettings,
            contentDescription = null,
            tint =
              when {
                isActive -> MaterialTheme.colorScheme.error
                enabled -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
          )
          Text(
            text = "Accountability Lock",
            style = MaterialTheme.typography.titleMedium,
          )
          IconButton(
            onClick = { showFeaturesHelpDialog = true },
            modifier = Modifier.size(36.dp).testTag("accountability_help_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.HelpOutline,
              contentDescription = "How Accountability Lock works",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(19.dp),
            )
          }
        }

        StatusPill(
          text =
            when {
              isActive && isAppLockOn -> "APP LOCK"
              isActive && isScheduleLockOn -> "SCHEDULE LOCK"
              isActive -> "ARMED"
              enabled -> "SETUP NEEDED"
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

      Text(
        text =
          when {
            isActive && isAppLockOn ->
              "Full app lockout is active — Allagí, Advanced Settings, Device Setup, and backup imports require your Accountability Password."
            isActive && isScheduleLockOn ->
              "Per-schedule mode is active — tagged schedules, linked lists, Device Setup, backup imports, and bypassable settings below require your Accountability Password."
            isActive ->
              "Password set. Open Accountability Lock settings to pick App Lock or Schedule Lock and customize cooldown delays."
            enabled ->
              "Enabled — open the Accountability Lock page below to set your separate password and unlock all options."
            else ->
              "High-strictness lock designed for a separate password (such as one held by an accountability partner). Off by default."
          },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      SettingsToggleRow(
        title = "Enable Accountability Lock",
        subtitle =
          if (enabled) {
            if (needsPasswordToDisableHere) {
              "Turning off requires the Admin (Slot 1) Accountability Password."
            } else {
              "Turn off to disable Accountability Lock protection."
            }
          } else {
            "Requires reviewing and acknowledging full lockout disclosures."
          },
        checked = enabled,
        lockedByAccountability = enabled && needsPasswordToDisableHere,
        testTag = "accountability_master_switch",
        onCheckedChange = { checked ->
          if (checked) {
            showEnableMasterWarning = true
          } else if (needsPasswordToDisableHere) {
            verifyError = null
            showVerifyDisableDialog = true
          } else {
            showDisableMasterConfirm = true
          }
        },
      )

      val actionContainer =
        when {
          !enabled -> MaterialTheme.colorScheme.surfaceContainerLow
          hasAccPassword -> MaterialTheme.colorScheme.surfaceContainerHigh
          else -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
        }
      val actionBorder =
        when {
          !enabled -> MaterialTheme.colorScheme.outlineVariant
          hasAccPassword -> MaterialTheme.colorScheme.outlineVariant
          else -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
        }
      val actionContentColor =
        when {
          !enabled -> MaterialTheme.colorScheme.onSurface
          hasAccPassword -> MaterialTheme.colorScheme.onSurface
          else -> MaterialTheme.colorScheme.onTertiaryContainer
        }

      Surface(
        onClick = onOpenAccountabilitySettings,
        shape = RoundedCornerShape(12.dp),
        color = actionContainer,
        border = BorderStroke(1.dp, actionBorder),
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("open_accountability_settings_button"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          ) {
            Icon(
              imageVector =
                when {
                  !enabled -> Icons.Filled.Key
                  hasAccPassword -> Icons.Filled.Lock
                  else -> Icons.Filled.Warning
                },
              contentDescription = null,
              tint =
                when {
                  !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                  hasAccPassword -> MaterialTheme.colorScheme.error
                  else -> MaterialTheme.colorScheme.tertiary
                },
              modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text =
                  when {
                    !enabled -> "Accountability Lock Settings"
                    hasAccPassword -> "Open Accountability Lock Settings"
                    else -> "Finish Setup: Set Password & Mode"
                  },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = actionContentColor,
              )
              Text(
                text =
                  when {
                    !enabled && hasAccPassword ->
                      "Off • Change or delete saved password (other options grayed out)"
                    !enabled ->
                      "Off • Set a password ahead of time (other options grayed out)"
                    hasAccPassword && isAdvancedAlreadyUnlocked ->
                      "Password, lock mode, deactivation pause & cooldown delays"
                    hasAccPassword ->
                      "Password required • Mode, deactivation pause & cooldown delays"
                    else ->
                      "Tap to open the dedicated setup page"
                  },
                style = MaterialTheme.typography.bodySmall,
                color =
                  if (!enabled || hasAccPassword) MaterialTheme.colorScheme.onSurfaceVariant
                  else MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
              )
            }
          }
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open Accountability Lock Settings",
            tint = actionContentColor,
          )
        }
      }
    }
  }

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
        onModified()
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
          "This will stop gating Allagí, protected settings, Device Setup, backup imports, and protected schedules. Your saved Accountability Password stays stored unless you also remove it inside the Accountability Lock page. If your regular Deactivation Password was paused, it will resume automatically."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDisableMasterConfirm = false
            onModified()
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

  if (showVerifyDisableDialog) {
    VerifyPasswordDialog(
      title = "Turn Off Accountability Lock",
      subtitle =
        "Enter the Admin (Slot 1) Accountability Password to turn off Accountability Lock protection across Allagí.",
      passwordLabel = "Admin (Slot 1) Password",
      confirmLabel = "Turn Off",
      isDestructive = true,
      isAccountabilityPassword = true,
      errorMessage = verifyError,
      isVerifying = isVerifying,
      onDismiss = {
        showVerifyDisableDialog = false
        verifyError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        onVerifyAndDisableAccountabilityLock(candidate) { err ->
          isVerifying = false
          if (err == null) {
            onModified()
            showVerifyDisableDialog = false
            verifyError = null
          } else {
            verifyError = err
          }
        }
      },
    )
  }
}

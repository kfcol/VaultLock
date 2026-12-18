package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import com.example.data.QuarantinedAppEntity
import com.example.data.SecurityAuditEventEntity
import com.example.data.SecurityAuditSeverity
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.resolveIs24Hour
import com.example.ui.ExpansionUiState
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
fun SecurityAuditScreen(
  uiState: VaultLockUiState,
  expansionState: ExpansionUiState,
  onBack: () -> Unit,
  onOpenSetup: () -> Unit,
  onReleaseQuarantinedApp: (String) -> Unit,
  onClearQuarantinedApps: () -> Unit,
  onClearAuditEvents: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val is24Hour = resolveIs24Hour(context, uiState.preferences.timeFormatPreference)
  val prefs = uiState.preferences
  val status = uiState.systemStatus
  val events = expansionState.securityAuditEvents
  val quarantined = expansionState.quarantinedApps
  var showClearConfirm by remember { mutableStateOf(false) }

  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 2 } }

  BackHandler(onBack = onBack)

  val isHealthy = status.canEnforceLock && status.canScheduleExactAlarms

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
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
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("security_audit_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            SingleLineFitText(
              text = "Security & Tamper Audit",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground,
              minFontSizeRatio = 0.65f,
            )
            Text(
              text = "Guard health, quarantined installs & tamper alerts.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          StatusPill(
            text = if (isHealthy) "HEALTHY" else "CHECK SETUP",
            containerColor =
              if (isHealthy) MaterialTheme.colorScheme.secondaryContainer
              else MaterialTheme.colorScheme.errorContainer,
            contentColor =
              if (isHealthy) MaterialTheme.colorScheme.onSecondaryContainer
              else MaterialTheme.colorScheme.onErrorContainer,
          )
        }
      }

      // 1. System Guard Health Card
      item(key = "guard_health") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("security_health_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "System Guard Health",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }

            AuditHealthRow("Accessibility Enforcement", status.isAccessibilityEnabled)
            AuditHealthRow("Exact Schedule Alarms", status.canScheduleExactAlarms)
            AuditHealthRow("Device Admin Standby", status.isDeviceAdminEnabled)
            AuditHealthRow("Android Settings Guard", prefs.guardAndroidSettings)
            val blockedSettingsCount = expansionState.blockedSettingsPages.count { it.enabled }
            AuditHealthRow(
              "Settings Page Blocker",
              prefs.settingsPageBlockerEnabled && blockedSettingsCount > 0,
              detail =
                if (prefs.settingsPageBlockerEnabled) "$blockedSettingsCount blocked (${prefs.settingsPageBlockerScope.displayLabel})"
                else "Off",
            )
            AuditHealthRow("Lockscreen Biometric Guard", prefs.disableFaceUnlockWhileLocked)
            AuditHealthRow(
              "Auto-Block New Installs",
              prefs.autoBlockNewInstallsEnabled,
              detail =
                if (prefs.autoBlockNewInstallsEnabled) prefs.autoBlockNewInstallsMode.displayLabel
                else "Off",
            )
            AuditHealthRow(
              "Accountability Protection",
              AccountabilityLockPolicy.isAccountabilityActive(prefs),
            )

            if (!status.canEnforceLock || !status.canScheduleExactAlarms) {
              OutlinedButton(
                onClick = onOpenSetup,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("security_audit_open_setup_button"),
              ) {
                Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                SingleLineFitText("Fix Permissions in Device Setup")
              }
            }
          }
        }
      }

      // 2. Quarantined New Installs
      if (quarantined.isNotEmpty()) {
        item(key = "quarantine_header") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("quarantined_apps_card"),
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
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Quarantined New Apps (${quarantined.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Installed during an active lock while Auto-Block New Installs was ON.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                TextButton(onClick = onClearQuarantinedApps) { Text("Release All") }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              quarantined.forEach { appRow ->
                QuarantinedAppRow(
                  app = appRow,
                  onRelease = { onReleaseQuarantinedApp(appRow.packageName) },
                )
              }
            }
          }
        }
      }

      // 3. Tamper & Security Events Header
      item(key = "events_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Recent Security Events (${events.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          if (events.isNotEmpty()) {
            OutlinedButton(
              onClick = { showClearConfirm = true },
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  contentColor = MaterialTheme.colorScheme.error
                ),
              modifier = Modifier.testTag("clear_security_audit_button"),
            ) {
              SingleLineFitText("Clear")
            }
          }
        }
      }

      if (events.isEmpty()) {
        item(key = "empty_events") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(22.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(34.dp),
              )
              Text(
                text = "No Tamper or Guard Events Recorded",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text =
                  "Clock manipulation warnings, failed password attempts, Settings Guard blocks, and Accessibility pauses appear here automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(events, key = { "audit_${it.id}" }) { ev ->
          AuditEventCard(event = ev, is24Hour = is24Hour)
        }
      }

      item(key = "bottom_spacer") { Spacer(Modifier.height(48.dp)) }
    }

    BackToTopButton(
      visible = showBackToTop,
      onClick = { scope.launch { listState.animateScrollToItem(0) } },
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
    )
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
      title = { Text("Clear Security Audit Events?") },
      text = {
        Text(
          "This clears recorded security and tamper events. Active lock protections remain unaffected."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showClearConfirm = false
            onClearAuditEvents()
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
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

@Composable
private fun AuditHealthRow(
  label: String,
  active: Boolean,
  detail: String? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = detail ?: if (active) "Active" else "Off",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color =
          if (active) MaterialTheme.colorScheme.secondary
          else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Icon(
        imageVector = if (active) Icons.Filled.CheckCircle else Icons.Filled.Warning,
        contentDescription = null,
        tint =
          if (active) MaterialTheme.colorScheme.secondary
          else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
private fun QuarantinedAppRow(
  app: QuarantinedAppEntity,
  onRelease: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    AppIconThumbnail(
      packageName = app.packageName,
      contentDescription = app.appLabel.ifBlank { app.packageName },
      size = 34.dp,
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = app.appLabel.ifBlank { app.packageName },
        style = MaterialTheme.typography.titleSmall,
      )
      Text(
        text = app.packageName,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    OutlinedButton(onClick = onRelease, shape = RoundedCornerShape(10.dp)) {
      Text("Release")
    }
  }
}

@Composable
private fun AuditEventCard(
  event: SecurityAuditEventEntity,
  is24Hour: Boolean,
) {
  val fmt = remember(is24Hour) {
    SimpleDateFormat(
      if (is24Hour) "MMM d • HH:mm:ss" else "MMM d • h:mm:ss a",
      Locale.getDefault(),
    )
  }
  val isAlert = event.severity == SecurityAuditSeverity.ALERT
  val isWarn = event.severity == SecurityAuditSeverity.WARNING
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border =
      BorderStroke(
        1.dp,
        when {
          isAlert -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
          isWarn -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
          else -> MaterialTheme.colorScheme.outlineVariant
        },
      ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StatusPill(
          text = event.severity,
          containerColor =
            when {
              isAlert -> MaterialTheme.colorScheme.errorContainer
              isWarn -> MaterialTheme.colorScheme.tertiaryContainer
              else -> MaterialTheme.colorScheme.surfaceContainerHigh
            },
          contentColor =
            when {
              isAlert -> MaterialTheme.colorScheme.onErrorContainer
              isWarn -> MaterialTheme.colorScheme.onTertiaryContainer
              else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
          text = fmt.format(Date(event.occurredAtMillis)),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = event.summary,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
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

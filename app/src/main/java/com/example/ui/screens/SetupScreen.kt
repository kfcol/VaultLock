package com.example.ui.screens

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsPaused
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.receiver.VaultLockDeviceAdminReceiver
import com.example.ui.VaultLockUiState
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog

@Composable
fun SetupScreen(
  uiState: VaultLockUiState,
  onBack: () -> Unit,
  onRefreshStatus: () -> Unit,
  onVerifyPassword: (String, (Boolean) -> Unit) -> Unit,
  onOpenWiki: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val status = uiState.systemStatus
  val isAnyLockActive = uiState.activeLockState.isAnyLockActive
  val hasPassword = uiState.preferences.hasDeactivationPassword

  var showBatteryGuide by remember { mutableStateOf(false) }
  var showDeactivateAdminPrompt by remember { mutableStateOf(false) }
  var showAccessibilityDisclosureDialog by remember { mutableStateOf(false) }
  var verifyPasswordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshStatus()
    }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshStatus()
    }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshStatus()
    }

  val deviceAdminLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      onRefreshStatus()
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(contentType = "header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("setup_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Device Setup",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Grant required Android permissions so Allagí can protect your focus.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // 1. Accessibility Service
      item(contentType = "permission_card") {
        PermissionCard(
          icon = Icons.Filled.AccessibilityNew,
          title = "Accessibility Service",
          badge = if (status.isAccessibilityEnabled) "ENABLED" else "REQUIRED",
          isGranted = status.isAccessibilityEnabled,
          description =
            "Inspects foreground window transitions locally during active locks to enforce Allowlists (lock on disallowed app or Home) and Specific App Blocking (block overlay or Home return), with zero data collected.",
          actionLabel = if (status.isAccessibilityEnabled) "Manage" else "Enable Service",
          testTag = "setup_accessibility_button",
          onAction = {
            if (status.isAccessibilityEnabled) {
              context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } else {
              showAccessibilityDisclosureDialog = true
            }
          },
        )
      }

      // 2. Device Admin
      item(contentType = "permission_card") {
        PermissionCard(
          icon = Icons.Filled.AdminPanelSettings,
          title = "Device Admin (Device Guard)",
          badge =
            when {
              status.isDeviceAdminEnabled -> "ENABLED"
              !status.supportsGlobalLockAction -> "REQUIRED (API < 28)"
              else -> "OPTIONAL"
            },
          isGranted = status.isDeviceAdminEnabled,
          description =
            "Disables Face Unlock while locked so auto-unlock loops don't skip your drawer, and provides lockNow() support on Android 7–8.",
          actionLabel = if (status.isDeviceAdminEnabled) "Deactivate" else "Enable Admin",
          testTag = "setup_device_admin_button",
          onAction = {
            val adminComponent = ComponentName(context, VaultLockDeviceAdminReceiver::class.java)
            if (status.isDeviceAdminEnabled) {
              if (isAnyLockActive && hasPassword) {
                verifyPasswordError = null
                showDeactivateAdminPrompt = true
              } else {
                val dpm = context.getSystemService(DevicePolicyManager::class.java)
                runCatching { dpm?.removeActiveAdmin(adminComponent) }
                onRefreshStatus()
              }
            } else {
              val intent =
                Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                  putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                  putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Optional device guard to disable Face Unlock while locked and lock the screen on Android 8 and below.",
                  )
                }
              deviceAdminLauncher.launch(intent)
            }
          },
        )
      }

      // 3. Notifications
      item(contentType = "permission_card") {
        PermissionCard(
          icon = Icons.Filled.Notifications,
          title = "Notifications",
          badge = if (status.isNotificationsGranted) "ENABLED" else "REQUIRED",
          isGranted = status.isNotificationsGranted,
          description =
            "Shows the live Lock Now countdown, upcoming schedule reminders, and one-tap access to Allowed Apps and Deactivate Active.",
          actionLabel = if (status.isNotificationsGranted) "Settings" else "Grant Permission",
          testTag = "setup_notifications_button",
          onAction = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !status.isNotificationsGranted) {
              notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
              val intent =
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                  putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
              context.startActivity(intent)
            }
          },
        )
      }

      // 4. Usage Access (Stats & Before/After Tracking)
      item(contentType = "permission_card") {
        PermissionCard(
          icon = Icons.Filled.QueryStats,
          title = "Usage Access (Focus Stats)",
          badge = if (status.isUsageAccessGranted) "GRANTED" else "OPTIONAL",
          isGranted = status.isUsageAccessGranted,
          description =
            "Enables per-app screen time breakdowns, usage percentages, and before-vs-after daily savings comparisons in the Stats tab.",
          actionLabel = if (status.isUsageAccessGranted) "Manage Access" else "Grant Usage Access",
          testTag = "setup_usage_access_button",
          onAction = {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
          },
        )
      }

      // 5. Battery Optimization Settings
      item(contentType = "permission_card") {
        PermissionCard(
          icon = Icons.Filled.BatteryChargingFull,
          title = "Unrestricted Battery",
          badge = if (status.isIgnoringBatteryOptimizations) "UNRESTRICTED" else "SETTINGS",
          isGranted = status.isIgnoringBatteryOptimizations,
          description =
            "Opens Android Battery settings so you can set Allagí to Unrestricted and prevent Doze from pausing countdown timers or Accessibility enforcement.",
          actionLabel =
            if (status.isIgnoringBatteryOptimizations) "Battery Settings" else "Open Battery Settings",
          testTag = "setup_battery_button",
          onAction = {
            runCatching {
              context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }.onFailure {
              val appDetailsIntent =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                  data = Uri.parse("package:${context.packageName}")
                }
              runCatching { context.startActivity(appDetailsIntent) }
            }
          },
        )
      }

      // 6. Exact Alarms (Android 12+)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        item(contentType = "permission_card") {
          PermissionCard(
            icon = Icons.Filled.Alarm,
            title = "Exact Schedule Alarms",
            badge = if (status.canScheduleExactAlarms) "ALLOWED" else "OPTIONAL",
            isGranted = status.canScheduleExactAlarms,
            description =
              "Locks the phone right when a scheduled window begins instead of waiting for your next app open.",
            actionLabel = if (status.canScheduleExactAlarms) "Alarm Settings" else "Allow Exact Alarms",
            testTag = "setup_alarm_button",
            onAction = {
              val intent =
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                  data = Uri.parse("package:${context.packageName}")
                }
              runCatching { context.startActivity(intent) }
            },
          )
        }
      }

      // 7. Screen lock security check
      item(contentType = "permission_card") {
        PermissionCard(
          icon = Icons.Filled.Lock,
          title = "Secure Screen Lock (PIN / Biometric)",
          badge = if (status.isDeviceLockSecure) "SECURE" else "ACTION NEEDED",
          isGranted = status.isDeviceLockSecure,
          description =
            if (status.isDeviceLockSecure) {
              "Your device uses a PIN, pattern, password, or biometric lock. Locking truly blocks access."
            } else {
              "Swipe or None screen lock is active! Locking the screen will still allow swiping back in — set a PIN or fingerprint in Security Settings."
            },
          actionLabel = "Security Settings",
          testTag = "setup_security_button",
          onAction = {
            context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
          },
        )
      }

      // 8. Do Not Disturb Access (Notification Mute)
      item(contentType = "permission_card") {
        PermissionCard(
          icon = Icons.Filled.DoNotDisturbOn,
          title = "Do Not Disturb Access",
          badge = if (status.hasDndPolicyAccess) "GRANTED" else "OPTIONAL",
          isGranted = status.hasDndPolicyAccess,
          description =
            "Allows Allagí to toggle Do Not Disturb automatically during focus locks and restore it afterward.",
          actionLabel = if (status.hasDndPolicyAccess) "Manage Access" else "Grant DND Access",
          testTag = "setup_dnd_button",
          onAction = {
            runCatching {
              context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
          },
        )
      }

      // 9. Notification Listener (Mute & Pop Up After)
      item(contentType = "permission_card") {
        PermissionCard(
          icon = Icons.Filled.NotificationsPaused,
          title = "Notification Listener (Mute & Pop Up)",
          badge = if (status.isNotificationListenerEnabled) "ENABLED" else "OPTIONAL",
          isGranted = status.isNotificationListenerEnabled,
          description =
            "Optional for \"Mute & Pop Up After\": uses Android's notification snooze API to hold incoming alerts and restore them natively when your timer ends.",
          actionLabel =
            if (status.isNotificationListenerEnabled) "Listener Settings" else "Enable Listener",
          testTag = "setup_notification_listener_button",
          onAction = {
            runCatching {
              context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
          },
        )
      }

      // 10. Location (Wi-Fi SSID & Geofence Triggers)
      item(contentType = "permission_card") {
        PermissionCard(
          icon = Icons.Filled.LocationOn,
          title = "Location (Wi-Fi & Geofence Triggers)",
          badge = if (status.hasLocationPermission) "GRANTED" else "OPTIONAL",
          isGranted = status.hasLocationPermission,
          description =
            "Required by Android to read your connected Wi-Fi network name or GPS zone for Automated Context Triggers.",
          actionLabel = if (status.hasLocationPermission) "Granted" else "Allow Location",
          testTag = "setup_location_button",
          onAction = {
            if (!status.hasLocationPermission) {
              locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            } else {
              val intent =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                  data = Uri.parse("package:${context.packageName}")
                }
              runCatching { context.startActivity(intent) }
            }
          },
        )
      }

      // 11. Camera (Partner & Trigger QR Scanner)
      item(contentType = "permission_card") {
        PermissionCard(
          icon = Icons.Filled.CameraAlt,
          title = "Camera (QR Code Scanner)",
          badge = if (status.hasCameraPermission) "GRANTED" else "OPTIONAL",
          isGranted = status.hasCameraPermission,
          description =
            "Lets you scan Partner Accountability QR keys or QR Context Triggers with your camera (or import from the Photo Picker without Camera).",
          actionLabel = if (status.hasCameraPermission) "Granted" else "Allow Camera",
          testTag = "setup_camera_button",
          onAction = {
            if (!status.hasCameraPermission) {
              cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            } else {
              val intent =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                  data = Uri.parse("package:${context.packageName}")
                }
              runCatching { context.startActivity(intent) }
            }
          },
        )
      }

      // OEM Battery & Sideload Guide
      item(contentType = "guide_card") {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.medium)
              .clickable { showBatteryGuide = !showBatteryGuide },
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "OEM Battery & Sideload Guide",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Tips for Android 13+ Restricted Settings & aggressive task killers",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Icon(
                imageVector =
                  if (showBatteryGuide) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = "Toggle guide",
              )
            }

            AnimatedVisibility(visible = showBatteryGuide) {
              Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                GuideParagraph(
                  title = "Sideloaded APK & Restricted Settings (Android 13+)",
                  body =
                    "If Android grays out the Accessibility toggle, open System Settings → Apps → Allagí → tap the 3-dot menu in the top right → 'Allow restricted settings'.",
                )
                GuideParagraph(
                  title = "Samsung (One UI)",
                  body =
                    "Settings → Apps → Allagí → Battery → Unrestricted. Also remove Allagí from 'Sleeping apps' and 'Deep sleeping apps' under Device Care.",
                )
                GuideParagraph(
                  title = "Xiaomi / POCO (HyperOS / MIUI)",
                  body =
                    "Enable Autostart for Allagí in Security → Permissions → Autostart, and set Battery Saver to 'No restrictions'.",
                )
                GuideParagraph(
                  title = "OnePlus / OPPO / Realme",
                  body =
                    "App Info → Battery usage → Allow background activity + Allow auto launch. Lock the app in Recents if needed.",
                )
              }
            }
          }
        }
      }

      item(contentType = "open_wiki_card") {
        FilledTonalButton(
          onClick = onOpenWiki,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("setup_open_wiki_button"),
        ) {
          Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          SingleLineFitText(text = "Open App Wiki")
        }
      }

      item(contentType = "spacer") { Spacer(Modifier.height(16.dp)) }
    }
  }

  if (showAccessibilityDisclosureDialog) {
    AlertDialog(
      onDismissRequest = { showAccessibilityDisclosureDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.AccessibilityNew,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text("Accessibility Service Disclosure") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text =
              "Allagí uses Android's AccessibilityService API locally on your device to power distraction locks while a Lock Now or Scheduled session is active:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          GuideParagraph(
            title = "What is inspected",
            body =
              "Foreground window package transitions (including split-screen and Home Screen navigation) strictly to tell whether the active window is allowed, blocked, or your Home launcher.",
          )
          GuideParagraph(
            title = "Blocking behaviors",
            body =
              "In Allowlist mode, navigating Home or opening a disallowed app returns Home and locks the screen. In Specific App Blocking mode, blocked apps show the fullscreen block overlay or return you to the Home Screen.",
          )
          GuideParagraph(
            title = "Privacy guarantee",
            body =
              "Allagí never reads, collects, stores, or transmits screen text, keystrokes, passwords, notifications, or personal data. All checks run 100% offline on-device.",
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showAccessibilityDisclosureDialog = false
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
          },
          modifier = Modifier.testTag("accessibility_disclosure_continue_button"),
        ) {
          Text("Continue to Settings")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showAccessibilityDisclosureDialog = false },
          modifier = Modifier.testTag("accessibility_disclosure_cancel_button"),
        ) {
          Text("Cancel")
        }
      },
    )
  }

  if (showDeactivateAdminPrompt) {
    VerifyPasswordDialog(
      title = "Deactivate Device Admin",
      subtitle = "A lock or schedule is active. Enter your deactivation password to turn off Device Guard.",
      confirmLabel = "Deactivate",
      isDestructive = true,
      errorMessage = verifyPasswordError,
      isVerifying = isVerifying,
      onDismiss = {
        showDeactivateAdminPrompt = false
        verifyPasswordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        onVerifyPassword(candidate) { ok ->
          isVerifying = false
          if (ok) {
            val adminComponent = ComponentName(context, VaultLockDeviceAdminReceiver::class.java)
            val dpm = context.getSystemService(DevicePolicyManager::class.java)
            runCatching { dpm?.removeActiveAdmin(adminComponent) }
            onRefreshStatus()
            showDeactivateAdminPrompt = false
            verifyPasswordError = null
          } else {
            verifyPasswordError = "Incorrect deactivation password."
          }
        }
      },
    )
  }
}

@Composable
private fun PermissionCard(
  icon: ImageVector,
  title: String,
  badge: String,
  isGranted: Boolean,
  description: String,
  actionLabel: String,
  testTag: String,
  onAction: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border =
      BorderStroke(
        1.dp,
        if (isGranted) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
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
            imageVector = if (isGranted) Icons.Filled.CheckCircle else icon,
            contentDescription = null,
            tint =
              if (isGranted) MaterialTheme.colorScheme.secondary
              else MaterialTheme.colorScheme.primary,
          )
          Text(text = title, style = MaterialTheme.typography.titleMedium)
        }

        StatusPill(
          text = badge,
          containerColor =
            if (isGranted) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.tertiaryContainer,
          contentColor =
            if (isGranted) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onTertiaryContainer,
          dotColor =
            if (isGranted) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.tertiary,
        )
      }

      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (isGranted) {
        OutlinedButton(
          onClick = onAction,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag(testTag),
        ) {
          SingleLineFitText(text = actionLabel)
        }
      } else {
        Button(
          onClick = onAction,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag(testTag),
        ) {
          Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
          SingleLineFitText(text = actionLabel)
        }
      }
    }
  }
}

@Composable
private fun GuideParagraph(title: String, body: String) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(text = title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

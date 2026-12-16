package com.example.ui.components

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.NotificationsPaused
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.receiver.VaultLockDeviceAdminReceiver

enum class PermissionRequirementKind {
  ACCESSIBILITY,
  DEVICE_ADMIN,
  NFC_ENABLED,
  NFC_UNSUPPORTED,
  CAMERA_PERMISSION,
  LOCATION_PERMISSION,
  NOTIFICATION_ACCESS,
  DND_ACCESS,
  DEVICE_SCREEN_LOCK,
}

data class PermissionRequirementRequest(
  val kind: PermissionRequirementKind,
  val featureName: String,
  val detail: String,
  val onRuntimeGranted: (() -> Unit)? = null,
)

@Composable
fun PermissionRequirementDialog(
  request: PermissionRequirementRequest?,
  onDismiss: () -> Unit,
  onOpenSetup: (() -> Unit)? = null,
) {
  if (request == null) return
  val context = LocalContext.current
  var runtimeDeniedNeedsSettings by remember(request) { mutableStateOf(false) }

  val runtimePermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        val callback = request.onRuntimeGranted
        onDismiss()
        callback?.invoke()
      } else {
        runtimeDeniedNeedsSettings = true
      }
    }

  val openAppDetailsSettings = {
    runCatching {
      context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
          data = Uri.fromParts("package", context.packageName, null)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
    }
    onDismiss()
  }

  val icon: ImageVector
  val title: String
  val primaryLabel: String
  when (request.kind) {
    PermissionRequirementKind.ACCESSIBILITY -> {
      icon = Icons.Filled.AccessibilityNew
      title = "Accessibility Service Required"
      primaryLabel = "Open Accessibility Settings"
    }
    PermissionRequirementKind.DEVICE_ADMIN -> {
      icon = Icons.Filled.AdminPanelSettings
      title = "Device Admin Required"
      primaryLabel = "Enable Device Admin"
    }
    PermissionRequirementKind.NFC_ENABLED -> {
      icon = Icons.Filled.Nfc
      title = "Turn On NFC"
      primaryLabel = "Open NFC Settings"
    }
    PermissionRequirementKind.NFC_UNSUPPORTED -> {
      icon = Icons.Filled.Nfc
      title = "NFC Unavailable"
      primaryLabel = "OK"
    }
    PermissionRequirementKind.CAMERA_PERMISSION -> {
      icon = Icons.Filled.CameraAlt
      title = "Camera Permission Required"
      primaryLabel = if (runtimeDeniedNeedsSettings) "Open App Settings" else "Grant Camera"
    }
    PermissionRequirementKind.LOCATION_PERMISSION -> {
      icon = Icons.Filled.LocationOn
      title = "Location Permission Required"
      primaryLabel = if (runtimeDeniedNeedsSettings) "Open App Settings" else "Grant Location"
    }
    PermissionRequirementKind.NOTIFICATION_ACCESS -> {
      icon = Icons.Filled.NotificationsPaused
      title = "Notification Access Required"
      primaryLabel = "Open Notification Access"
    }
    PermissionRequirementKind.DND_ACCESS -> {
      icon = Icons.Filled.DoNotDisturbOn
      title = "Do Not Disturb Access Required"
      primaryLabel = "Open DND Access"
    }
    PermissionRequirementKind.DEVICE_SCREEN_LOCK -> {
      icon = Icons.Filled.Security
      title = "Screen Lock Required"
      primaryLabel = "Open Security Settings"
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "\"${request.featureName}\" cannot be enabled until this permission is granted.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text =
            if (runtimeDeniedNeedsSettings) {
              "${request.detail}\n\nPermission was declined. Open Allagí's App Settings to enable it manually."
            } else {
              request.detail
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (
          onOpenSetup != null &&
            request.kind != PermissionRequirementKind.NFC_UNSUPPORTED &&
            request.kind != PermissionRequirementKind.NFC_ENABLED &&
            request.kind != PermissionRequirementKind.DEVICE_SCREEN_LOCK
        ) {
          TextButton(
            onClick = {
              onDismiss()
              onOpenSetup()
            },
            modifier = Modifier.testTag("permission_requirement_setup_button"),
          ) {
            Text("Open Device Setup Checklist")
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          when (request.kind) {
            PermissionRequirementKind.ACCESSIBILITY -> {
              val opened =
                runCatching {
                  context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                  true
                }.getOrDefault(false)
              onDismiss()
              if (!opened) onOpenSetup?.invoke()
            }
            PermissionRequirementKind.DEVICE_ADMIN -> {
              val adminComponent = ComponentName(context, VaultLockDeviceAdminReceiver::class.java)
              val intent =
                Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                  putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                  putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Required for \"${request.featureName}\" and lockscreen enforcement.",
                  )
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
              val opened =
                runCatching {
                  context.startActivity(intent)
                  true
                }.getOrDefault(false)
              onDismiss()
              if (!opened) onOpenSetup?.invoke()
            }
            PermissionRequirementKind.NFC_ENABLED -> {
              runCatching {
                context.startActivity(
                  Intent(Settings.ACTION_NFC_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
              }.onFailure {
                runCatching {
                  context.startActivity(
                    Intent(Settings.ACTION_WIRELESS_SETTINGS)
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                }.onFailure {
                  runCatching {
                    context.startActivity(
                      Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                  }
                }
              }
              onDismiss()
            }
            PermissionRequirementKind.NFC_UNSUPPORTED -> {
              onDismiss()
            }
            PermissionRequirementKind.CAMERA_PERMISSION -> {
              if (runtimeDeniedNeedsSettings) {
                openAppDetailsSettings()
              } else {
                runtimePermissionLauncher.launch(Manifest.permission.CAMERA)
              }
            }
            PermissionRequirementKind.LOCATION_PERMISSION -> {
              if (runtimeDeniedNeedsSettings) {
                openAppDetailsSettings()
              } else {
                runtimePermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
              }
            }
            PermissionRequirementKind.NOTIFICATION_ACCESS -> {
              val opened =
                runCatching {
                  context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                  true
                }.getOrDefault(false)
              onDismiss()
              if (!opened) onOpenSetup?.invoke()
            }
            PermissionRequirementKind.DND_ACCESS -> {
              val opened =
                runCatching {
                  context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                  true
                }.getOrDefault(false)
              onDismiss()
              if (!opened) onOpenSetup?.invoke()
            }
            PermissionRequirementKind.DEVICE_SCREEN_LOCK -> {
              runCatching {
                context.startActivity(
                  Intent(Settings.ACTION_SECURITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
              }.onFailure {
                runCatching {
                  context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                }
              }
              onDismiss()
            }
          }
        },
        modifier = Modifier.testTag("permission_requirement_confirm_button"),
      ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text(primaryLabel)
      }
    },
    dismissButton = {
      if (request.kind != PermissionRequirementKind.NFC_UNSUPPORTED) {
        TextButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("permission_requirement_cancel_button"),
        ) {
          Text("Cancel")
        }
      }
    },
  )
}

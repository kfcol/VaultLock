package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.DisposableEffect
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
import com.example.data.AppListEntity
import com.example.data.ContextTriggerActionKind
import com.example.data.ContextTriggerEntity
import com.example.data.ContextTriggerExitBehavior
import com.example.data.ContextTriggerType
import com.example.domain.AccountabilityTokenCoordinator
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.PermissionStatusHelper
import com.example.domain.QrCodeCodec
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.formatDurationCompact
import com.example.domain.formatDurationHuman
import com.example.service.ContextTriggerMonitor
import com.example.ui.ExpansionUiState
import com.example.ui.VaultLockUiState
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.BackToTopButton
import com.example.ui.components.PermissionRequirementDialog
import com.example.ui.components.PermissionRequirementKind
import com.example.ui.components.PermissionRequirementRequest
import com.example.ui.components.QrCodePreviewBox
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import kotlinx.coroutines.launch

@Composable
fun ContextTriggersScreen(
  uiState: VaultLockUiState,
  expansionState: ExpansionUiState,
  onBack: () -> Unit,
  onSaveTrigger: (ContextTriggerEntity) -> Unit,
  onToggleTrigger: (Long, Boolean) -> Unit,
  onDeleteTrigger: (Long) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val triggers = expansionState.contextTriggers
  var showTriggerDialog by remember { mutableStateOf(false) }
  var editingTrigger by remember { mutableStateOf<ContextTriggerEntity?>(null) }
  var previewQrTrigger by remember { mutableStateOf<ContextTriggerEntity?>(null) }
  var pendingPermissionRequest by remember { mutableStateOf<PermissionRequirementRequest?>(null) }

  fun checkTriggerPermission(
    triggerType: String,
    featureLabel: String,
    onGrantedAction: () -> Unit,
  ): Boolean {
    return when (triggerType) {
      ContextTriggerType.WIFI_SSID,
      ContextTriggerType.GEOFENCE -> {
        if (PermissionStatusHelper.hasLocationPermission(context)) {
          true
        } else {
          pendingPermissionRequest =
            PermissionRequirementRequest(
              kind = PermissionRequirementKind.LOCATION_PERMISSION,
              featureName = featureLabel,
              detail =
                if (triggerType == ContextTriggerType.WIFI_SSID) {
                  "Location permission is required on Android to detect the connected Wi-Fi network SSID."
                } else {
                  "Location permission is required on Android to monitor geofence entry and exit triggers."
                },
              onRuntimeGranted = onGrantedAction,
            )
          false
        }
      }
      ContextTriggerType.NFC_TAG -> {
        val snap = PermissionStatusHelper.inspect(context)
        if (!snap.hasNfcHardware) {
          pendingPermissionRequest =
            PermissionRequirementRequest(
              kind = PermissionRequirementKind.NFC_UNSUPPORTED,
              featureName = featureLabel,
              detail = "This device does not appear to have NFC hardware.",
            )
          false
        } else if (!snap.isNfcEnabled) {
          pendingPermissionRequest =
            PermissionRequirementRequest(
              kind = PermissionRequirementKind.NFC_ENABLED,
              featureName = featureLabel,
              detail = "Turn on NFC in Android Settings before enabling an NFC Chip trigger.",
            )
          false
        } else {
          true
        }
      }
      else -> true
    }
  }

  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 2 } }

  BackHandler(onBack = onBack)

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
            modifier = Modifier.testTag("context_triggers_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            SingleLineFitText(
              text = "Context & NFC/QR Triggers",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground,
              minFontSizeRatio = 0.65f,
            )
            Text(
              text = "Wi-Fi, Geofence, Bedtime Charging, NFC & QR automation.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          FilledTonalButton(
            onClick = {
              editingTrigger = null
              showTriggerDialog = true
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("add_context_trigger_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            SingleLineFitText("Add")
          }
        }
      }

      if (triggers.isEmpty()) {
        item(key = "empty_triggers") {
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
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
              )
              Text(
                text = "No Context Triggers Yet",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text =
                  "Automatically start or toggle focus locks when joining office/campus Wi-Fi, entering a geofence, plugging in at bedtime, tapping an NFC chip, or scanning a QR trigger.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(triggers, key = { "trigger_${it.id}" }) { trigger ->
          val listName =
            trigger.appListId?.let { id -> uiState.appLists.firstOrNull { it.id == id }?.name }
          ContextTriggerCard(
            trigger = trigger,
            listName = listName,
            onEdit = {
              editingTrigger = trigger
              showTriggerDialog = true
            },
            onToggle = { enabled ->
              if (
                !enabled ||
                  checkTriggerPermission(trigger.triggerType, trigger.label) {
                    onToggleTrigger(trigger.id, true)
                  }
              ) {
                onToggleTrigger(trigger.id, enabled)
              }
            },
            onDelete = { onDeleteTrigger(trigger.id) },
            onPreviewQr = { previewQrTrigger = trigger },
          )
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

  if (showTriggerDialog) {
    AddOrEditContextTriggerDialog(
      existingTrigger = editingTrigger,
      appLists = uiState.appLists,
      defaultAppListId = uiState.preferences.defaultAppListId,
      allowExtendedDuration = uiState.preferences.allowExtendedLockDuration,
      onShowMessage = onShowMessage,
      onDismiss = {
        showTriggerDialog = false
        editingTrigger = null
      },
      onSave = { trigger ->
        if (
          !trigger.enabled ||
            checkTriggerPermission(trigger.triggerType, trigger.label) {
              showTriggerDialog = false
              editingTrigger = null
              onSaveTrigger(trigger)
            }
        ) {
          showTriggerDialog = false
          editingTrigger = null
          onSaveTrigger(trigger)
        }
      },
      onRequestCameraPermission = { onGranted ->
        pendingPermissionRequest =
          PermissionRequirementRequest(
            kind = PermissionRequirementKind.CAMERA_PERMISSION,
            featureName = "Scan Trigger QR",
            detail = "Camera permission is needed to scan an existing QR code for this trigger.",
            onRuntimeGranted = onGranted,
          )
      },
    )
  }

  val qrTrig = previewQrTrigger
  if (qrTrig != null) {
    AlertDialog(
      onDismissRequest = { previewQrTrigger = null },
      icon = {
        Icon(
          imageVector = Icons.Filled.QrCode2,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text(qrTrig.label) },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          QrCodePreviewBox(payload = qrTrig.triggerKey, size = 200.dp)
          Text(
            text = qrTrig.triggerKey,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            QrCodeCodec.shareQrBitmap(context, qrTrig.triggerKey, "Trigger QR: ${qrTrig.label}")
          }
        ) {
          Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(6.dp))
          Text("Share PNG")
        }
      },
      dismissButton = {
        TextButton(onClick = { previewQrTrigger = null }) { Text("Close") }
      },
    )
  }

  PermissionRequirementDialog(
    request = pendingPermissionRequest,
    onDismiss = { pendingPermissionRequest = null },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContextTriggerCard(
  trigger: ContextTriggerEntity,
  listName: String?,
  onEdit: () -> Unit,
  onToggle: (Boolean) -> Unit,
  onDelete: () -> Unit,
  onPreviewQr: () -> Unit,
) {
  val (typeIcon, typeLabel) =
    when (trigger.triggerType) {
      ContextTriggerType.WIFI_SSID -> Icons.Filled.Wifi to "Wi-Fi"
      ContextTriggerType.GEOFENCE -> Icons.Filled.LocationOn to "Geofence"
      ContextTriggerType.NFC_TAG -> Icons.Filled.Nfc to "NFC Tag"
      ContextTriggerType.QR_CODE -> Icons.Filled.QrCode2 to "QR Code"
      else -> Icons.Filled.BatteryChargingFull to "Bedtime Charge"
    }
  val isUntilExit =
    (trigger.triggerType == ContextTriggerType.WIFI_SSID ||
      trigger.triggerType == ContextTriggerType.GEOFENCE) &&
      trigger.exitBehavior == ContextTriggerExitBehavior.LOCK_UNTIL_EXIT &&
      trigger.actionKind != ContextTriggerActionKind.UNLOCK_SESSION
  val actionLabel =
    when {
      trigger.actionKind == ContextTriggerActionKind.UNLOCK_SESSION -> "Unlock"
      isUntilExit -> "Until Exit"
      trigger.actionKind == ContextTriggerActionKind.TOGGLE_LOCK ->
        "Toggle (${formatDurationCompact(trigger.lockDurationMinutes)})"
      else -> "Start ${formatDurationCompact(trigger.lockDurationMinutes)}"
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onEdit)
        .testTag("context_trigger_${trigger.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        ) {
          StatusPill(
            text = typeLabel,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          StatusPill(
            text = actionLabel,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (!listName.isNullOrBlank()) {
            StatusPill(
              text = listName,
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Switch(checked = trigger.enabled, onCheckedChange = onToggle)
          IconButton(
            onClick = onEdit,
            modifier = Modifier.testTag("edit_context_trigger_${trigger.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.Edit,
              contentDescription = "Edit trigger",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(onClick = onDelete) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "Delete trigger",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = typeIcon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(text = trigger.label, style = MaterialTheme.typography.titleMedium)
          if (trigger.triggerKey.isNotBlank()) {
            Text(
              text = trigger.triggerKey,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      if (trigger.triggerType == ContextTriggerType.QR_CODE && trigger.triggerKey.isNotBlank()) {
        OutlinedButton(onClick = onPreviewQr, shape = RoundedCornerShape(10.dp)) {
          Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(6.dp))
          Text("Show / Share Trigger QR")
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddOrEditContextTriggerDialog(
  existingTrigger: ContextTriggerEntity?,
  appLists: List<AppListEntity>,
  defaultAppListId: Long?,
  allowExtendedDuration: Boolean,
  onShowMessage: (String) -> Unit,
  onDismiss: () -> Unit,
  onSave: (ContextTriggerEntity) -> Unit,
  onRequestCameraPermission: ((() -> Unit) -> Unit)? = null,
) {
  val context = LocalContext.current
  val initialListId =
    existingTrigger?.appListId?.takeIf { id -> appLists.any { it.id == id } }
      ?: defaultAppListId?.takeIf { id -> appLists.any { it.id == id } }
      ?: appLists.firstOrNull()?.id

  var label by remember(existingTrigger) { mutableStateOf(existingTrigger?.label.orEmpty()) }
  var triggerType by remember(existingTrigger) {
    mutableStateOf(existingTrigger?.triggerType ?: ContextTriggerType.WIFI_SSID)
  }
  var triggerKey by remember(existingTrigger) {
    mutableStateOf(existingTrigger?.triggerKey.orEmpty())
  }
  var actionKind by remember(existingTrigger) {
    mutableStateOf(existingTrigger?.actionKind ?: ContextTriggerActionKind.START_LOCK)
  }
  var exitBehavior by remember(existingTrigger) {
    mutableStateOf(existingTrigger?.exitBehavior ?: ContextTriggerExitBehavior.UNLOCK_ON_EXIT)
  }
  var durationMins by remember(existingTrigger) {
    mutableIntStateOf(existingTrigger?.lockDurationMinutes ?: 60)
  }
  var selectedListId by remember(existingTrigger, appLists) { mutableStateOf(initialListId) }
  var showQrScanner by remember { mutableStateOf(false) }
  var showCustomDurationDialog by remember { mutableStateOf(false) }

  val maxDurationMinutes =
    if (allowExtendedDuration) EXTENDED_MAX_DURATION_MINUTES else STANDARD_MAX_DURATION_MINUTES
  val presetDurations = remember { listOf(15, 30, 60, 120, 240) }
  val supportsExitBehavior =
    triggerType == ContextTriggerType.WIFI_SSID || triggerType == ContextTriggerType.GEOFENCE
  val isUntilExitSelected =
    supportsExitBehavior &&
      exitBehavior == ContextTriggerExitBehavior.LOCK_UNTIL_EXIT &&
      actionKind != ContextTriggerActionKind.UNLOCK_SESSION
  val isEditing = existingTrigger != null

  val locationPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        if (triggerType == ContextTriggerType.WIFI_SSID) {
          val ssid = ContextTriggerMonitor.readConnectedWifiSsid(context)
          if (!ssid.isNullOrBlank()) triggerKey = ssid
          else onShowMessage("Connect to a Wi-Fi network first or type the SSID.")
        } else if (triggerType == ContextTriggerType.GEOFENCE) {
          val loc = readLastLocation(context)
          if (loc != null) triggerKey = ContextTriggerMonitor.formatGeofenceKey(loc.first, loc.second, 200)
          else onShowMessage("Location unavailable right now. Enter lat,lng,radius manually.")
        }
      } else {
        onShowMessage("Location permission is needed to detect Wi-Fi SSID or GPS coordinates.")
      }
    }

  if (triggerType == ContextTriggerType.NFC_TAG) {
    DisposableEffect(triggerType) {
      AccountabilityTokenCoordinator.registerCaptureConsumer()
      onDispose { AccountabilityTokenCoordinator.unregisterCaptureConsumer() }
    }
    LaunchedEffect(triggerType) {
      AccountabilityTokenCoordinator.scannedNfcUid.collect { uid ->
        triggerKey = uid
      }
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (isEditing) "Edit Context Trigger" else "Add Context Trigger") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = label,
          onValueChange = { label = it },
          label = { Text("Trigger Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("trigger_label_input"),
        )

        Text("Trigger Type", style = MaterialTheme.typography.labelLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(
            ContextTriggerType.WIFI_SSID to "Wi-Fi SSID",
            ContextTriggerType.GEOFENCE to "Geofence",
            ContextTriggerType.NFC_TAG to "NFC Chip",
            ContextTriggerType.QR_CODE to "QR Code",
            ContextTriggerType.CHARGING_BEDTIME to "Bedtime Charge",
          ).forEach { (type, textLabel) ->
            FilterChip(
              selected = triggerType == type,
              onClick = {
                triggerType = type
                if (
                  type != ContextTriggerType.WIFI_SSID &&
                    type != ContextTriggerType.GEOFENCE &&
                    exitBehavior == ContextTriggerExitBehavior.LOCK_UNTIL_EXIT
                ) {
                  exitBehavior = ContextTriggerExitBehavior.UNLOCK_ON_EXIT
                }
                if (!isEditing || type != existingTrigger?.triggerType) {
                  triggerKey =
                    if (type == ContextTriggerType.QR_CODE) {
                      QrCodeCodec.generateTriggerKey(label.ifBlank { "focus" })
                    } else {
                      ""
                    }
                }
              },
              label = { Text(textLabel) },
            )
          }
        }

        if (triggerType != ContextTriggerType.CHARGING_BEDTIME) {
          OutlinedTextField(
            value = triggerKey,
            onValueChange = { triggerKey = it },
            label = {
              Text(
                when (triggerType) {
                  ContextTriggerType.WIFI_SSID -> "Wi-Fi Name (SSID)"
                  ContextTriggerType.GEOFENCE -> "lat,lng,radiusMeters"
                  ContextTriggerType.NFC_TAG -> "NFC Tag UID (tap chip to fill)"
                  else -> "QR Code Payload"
                }
              )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("trigger_key_input"),
          )
        }

        when (triggerType) {
          ContextTriggerType.WIFI_SSID -> {
            OutlinedButton(
              onClick = {
                if (PermissionStatusHelper.hasLocationPermission(context)) {
                  val ssid = ContextTriggerMonitor.readConnectedWifiSsid(context)
                  if (!ssid.isNullOrBlank()) triggerKey = ssid
                  else onShowMessage("No active Wi-Fi SSID found.")
                } else {
                  locationPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.size(6.dp))
              Text("Use Current Wi-Fi")
            }
          }
          ContextTriggerType.GEOFENCE -> {
            OutlinedButton(
              onClick = {
                if (PermissionStatusHelper.hasLocationPermission(context)) {
                  val loc = readLastLocation(context)
                  if (loc != null) triggerKey = ContextTriggerMonitor.formatGeofenceKey(loc.first, loc.second, 200)
                  else onShowMessage("GPS fix unavailable yet. Enter lat,lng,radius manually or open Maps briefly.")
                } else {
                  locationPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.size(6.dp))
              Text("Use Current Location (200m)")
            }
          }
          ContextTriggerType.NFC_TAG -> {
            Text(
              text = "Hold an NFC chip near your device right now to fill its UID automatically.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          ContextTriggerType.QR_CODE -> {
            AdaptiveButtonRow(
              first = { m ->
                OutlinedButton(
                  onClick = { triggerKey = QrCodeCodec.generateTriggerKey(label.ifBlank { "focus" }) },
                  modifier = m,
                ) {
                  SingleLineFitText("Generate Key")
                }
              },
              second = { m ->
                OutlinedButton(
                  onClick = {
                    if (PermissionStatusHelper.hasCameraPermission(context) || onRequestCameraPermission == null) {
                      showQrScanner = true
                    } else {
                      onRequestCameraPermission { showQrScanner = true }
                    }
                  },
                  modifier = m,
                ) {
                  SingleLineFitText("Scan Existing")
                }
              },
            )
          }
          else -> {
            Text(
              text = "Automatically triggers if the phone starts charging between 9:00 PM and 7:00 AM.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Text("Action", style = MaterialTheme.typography.labelLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(
            ContextTriggerActionKind.START_LOCK to "Start Lock",
            ContextTriggerActionKind.TOGGLE_LOCK to "Toggle Lock",
            ContextTriggerActionKind.UNLOCK_SESSION to "Unlock",
          ).forEach { (kind, actionName) ->
            FilterChip(
              selected = actionKind == kind,
              onClick = { actionKind = kind },
              label = { Text(actionName) },
            )
          }
        }

        if (supportsExitBehavior && actionKind != ContextTriggerActionKind.UNLOCK_SESSION) {
          Text("While Connected / Leaving Wi-Fi or Zone", style = MaterialTheme.typography.labelLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(
              ContextTriggerExitBehavior.LOCK_UNTIL_EXIT to "Stay Locked Until Leaving",
              ContextTriggerExitBehavior.UNLOCK_ON_EXIT to "Fixed Timer + Unlock on Exit",
              ContextTriggerExitBehavior.STAY_LOCKED to "Keep Lock Timer Running",
            ).forEach { (beh, behLabel) ->
              FilterChip(
                selected = exitBehavior == beh,
                onClick = { exitBehavior = beh },
                label = { Text(behLabel) },
                modifier = Modifier.testTag("trigger_exit_behavior_${beh.lowercase()}"),
              )
            }
          }
        }

        if (actionKind != ContextTriggerActionKind.UNLOCK_SESSION && !isUntilExitSelected) {
          Text("Lock Duration", style = MaterialTheme.typography.labelLarge)
          val isCustomDuration = durationMins !in presetDurations
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            presetDurations.forEach { mins ->
              FilterChip(
                selected = durationMins == mins,
                onClick = { durationMins = mins },
                label = { Text(formatDurationCompact(mins)) },
                modifier = Modifier.testTag("trigger_duration_${mins}_chip"),
              )
            }
            FilterChip(
              selected = isCustomDuration,
              onClick = { showCustomDurationDialog = true },
              label = {
                Text(
                  if (isCustomDuration) "Custom (${formatDurationCompact(durationMins)})"
                  else "Custom..."
                )
              },
              modifier = Modifier.testTag("trigger_custom_duration_chip"),
            )
          }
        } else if (isUntilExitSelected) {
          Text(
            text = "Stays continuously locked while on this network or inside this zone, then unlocks automatically when you leave.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        Text("App List", style = MaterialTheme.typography.labelLarge)
        if (appLists.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            appLists.forEach { list ->
              FilterChip(
                selected = selectedListId == list.id,
                onClick = { selectedListId = list.id },
                label = { Text(list.name) },
                modifier = Modifier.testTag("trigger_list_${list.id}_chip"),
              )
            }
          }
        } else {
          Text(
            text = "No lists created yet — create an Allowed or Blocked list in the Lists tab first.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    confirmButton = {
      val needsKey = triggerType != ContextTriggerType.CHARGING_BEDTIME
      Button(
        onClick = {
          onSave(
            ContextTriggerEntity(
              id = existingTrigger?.id ?: 0L,
              label = label.trim().ifBlank { triggerType },
              triggerType = triggerType,
              enabled = existingTrigger?.enabled ?: true,
              appListId = selectedListId,
              triggerKey = triggerKey.trim(),
              exitBehavior = exitBehavior,
              lockDurationMinutes = durationMins.coerceIn(1, maxDurationMinutes),
              actionKind = actionKind,
            )
          )
        },
        enabled = !needsKey || triggerKey.trim().isNotEmpty(),
        modifier = Modifier.testTag("save_context_trigger_button"),
      ) {
        Text(if (isEditing) "Update Trigger" else "Save Trigger")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )

  if (showQrScanner) {
    QrScannerDialog(
      title = "Scan Trigger QR",
      subtitle = "Scan any QR code to bind it to this automation trigger.",
      onDismiss = { showQrScanner = false },
      onScanned = { scanned ->
        showQrScanner = false
        triggerKey = scanned
      },
    )
  }

  if (showCustomDurationDialog) {
    CustomTriggerDurationDialog(
      initialMinutes = durationMins,
      allowExtendedDays = allowExtendedDuration,
      maxDurationMinutes = maxDurationMinutes,
      onDismiss = { showCustomDurationDialog = false },
      onConfirm = { pickedMins ->
        durationMins = pickedMins
        showCustomDurationDialog = false
      },
    )
  }
}

@Composable
private fun CustomTriggerDurationDialog(
  initialMinutes: Int,
  allowExtendedDays: Boolean,
  maxDurationMinutes: Int,
  onDismiss: () -> Unit,
  onConfirm: (Int) -> Unit,
) {
  val initialDays =
    if (allowExtendedDays) (initialMinutes / STANDARD_MAX_DURATION_MINUTES).coerceIn(0, 30) else 0
  val remainingAfterDays =
    if (allowExtendedDays) initialMinutes % STANDARD_MAX_DURATION_MINUTES else initialMinutes
  val initialHours =
    if (allowExtendedDays) (remainingAfterDays / 60).coerceIn(0, 23)
    else (remainingAfterDays / 60).coerceIn(0, 24)
  val initialMins = (remainingAfterDays % 60).coerceIn(0, 59)

  var days by remember { mutableIntStateOf(initialDays) }
  var hours by remember { mutableIntStateOf(initialHours) }
  var minutes by remember { mutableIntStateOf(initialMins) }

  val rawTotalMinutes =
    (if (allowExtendedDays) days * STANDARD_MAX_DURATION_MINUTES else 0) + hours * 60 + minutes
  val clampedTotalMinutes = rawTotalMinutes.coerceIn(0, maxDurationMinutes)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Custom Trigger Duration") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text =
            if (allowExtendedDays) "Choose days, hours, and minutes (up to 30 days)."
            else "Choose exact hours and minutes (up to 24 hours).",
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
              testTagPrefix = "trigger_custom_days",
              modifier = Modifier.weight(1f),
            )
          }
          DurationUnitStepper(
            label = "Hours",
            value = hours,
            maxValue = if (allowExtendedDays) 23 else 24,
            onValueChange = { hours = it },
            testTagPrefix = "trigger_custom_hours",
            modifier = Modifier.weight(1f),
          )
          DurationUnitStepper(
            label = "Minutes",
            value = minutes,
            maxValue = 59,
            onValueChange = { minutes = it },
            testTagPrefix = "trigger_custom_minutes",
            modifier = Modifier.weight(1f),
          )
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color =
            if (rawTotalMinutes == 0) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text =
              if (rawTotalMinutes == 0) "Enter at least 1 minute"
              else "Duration: ${formatDurationHuman(clampedTotalMinutes)}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color =
              if (rawTotalMinutes == 0) MaterialTheme.colorScheme.onErrorContainer
              else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(clampedTotalMinutes.coerceAtLeast(1)) },
        enabled = clampedTotalMinutes >= 1,
        modifier = Modifier.testTag("confirm_trigger_custom_duration_button"),
      ) {
        Text("Set Duration")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@SuppressLint("MissingPermission")
private fun readLastLocation(context: Context): Pair<Double, Double>? {
  if (!PermissionStatusHelper.hasLocationPermission(context)) return null
  val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
  val providers = buildList {
    add(LocationManager.GPS_PROVIDER)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      add(LocationManager.FUSED_PROVIDER)
    }
    add(LocationManager.NETWORK_PROVIDER)
    add(LocationManager.PASSIVE_PROVIDER)
  }
  var bestLoc: Location? = null
  for (provider in providers) {
    val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
    if (loc != null && (bestLoc == null || loc.time > bestLoc.time)) {
      bestLoc = loc
    }
  }
  val resolved = bestLoc ?: return null
  return resolved.latitude to resolved.longitude
}

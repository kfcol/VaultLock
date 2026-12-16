package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupervisorAccount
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.VaultLockPreferences
import com.example.domain.AccountabilityCooldownConfig
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.AccountabilityPasswordSlotSummary
import com.example.domain.AccountabilitySessionPartner
import com.example.domain.AccountabilityTokenCoordinator
import com.example.domain.MAX_ACCOUNTABILITY_PASSWORDS
import com.example.domain.QrCodeCodec
import com.example.ui.components.ACCOUNTABILITY_FULL_DISCLOSURE_BULLETS
import com.example.ui.components.AccountabilityCooldownCard
import com.example.ui.components.AccountabilityFeaturesHelpDialog
import com.example.ui.components.AccountabilityWarningDialog
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.AdminRemoveDecisionDialog
import com.example.ui.components.BackToTopButton
import com.example.ui.components.ConfigureAccountabilityPasswordDialog
import com.example.ui.components.PermissionRequirementDialog
import com.example.ui.components.PermissionRequirementKind
import com.example.ui.components.PermissionRequirementRequest
import com.example.ui.components.QrCodePreviewBox
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PartnerCredentialKind {
  NFC_BIND,
  NFC_DELETE,
  QR_GENERATE,
  QR_DELETE,
}

private data class PendingPartnerCredentialAuth(
  val slot: AccountabilityPasswordSlotSummary,
  val kind: PartnerCredentialKind,
  val capturedNfcUid: String? = null,
)

/**
 * Dedicated full-screen settings page for Accountability Lock (opened from the compact card in
 * Advanced Settings or Settings search). Protected by an Accountability Password gate whenever a
 * password is set and enforces Admin (Slot 1) vs Standard Partner (#2–#5) governance permissions.
 */
@Composable
fun AccountabilityLockScreen(
  preferences: VaultLockPreferences,
  activeSession: AccountabilitySessionPartner? = null,
  onBack: () -> Unit,
  onSetAccountabilityLockEnabled: (Boolean) -> Unit,
  onSetAppAccountabilityLockEnabled: (Boolean) -> Unit,
  onSetScheduleAccountabilityLockEnabled: (Boolean) -> Unit,
  onSetPauseDeactivationPasswordForAppLock: (Boolean) -> Unit,
  onSetBlockDeactivationPasswordForSchedules: (Boolean) -> Unit,
  onSetAccountabilityCooldownConfig: (AccountabilityCooldownConfig) -> Unit,
  onCheckMatchesDeactivationPassword: (String, (Boolean) -> Unit) -> Unit,
  onSetOrChangeAccountabilityPassword: (String?, String, String, (String?) -> Unit) -> Unit,
  onRemoveAccountabilityPassword: (String, (String?) -> Unit) -> Unit,
  onSetMultiAccountabilityPasswordsEnabled: (Boolean, String?, (String?) -> Unit) -> Unit =
    { _, _, cb -> cb(null) },
  onAddAccountabilityPasswordSlot: (String, String, String?, (String?) -> Unit) -> Unit =
    { _, _, _, cb -> cb(null) },
  onUpdateAccountabilityPasswordSlot: (Int, String, String, String?, (String?) -> Unit) -> Unit =
    { _, _, _, _, cb -> cb(null) },
  onSetSlotEnabled: (Int, Boolean, String?, (String?) -> Unit) -> Unit =
    { _, _, _, cb -> cb(null) },
  onRemoveAccountabilityPasswordSlot: (Int, String, (String?) -> Unit) -> Unit =
    { _, _, cb -> cb(null) },
  onVerifyAdminPassword: (String, (String?) -> Unit) -> Unit = { _, cb -> cb(null) },
  onRemoveAdminDeleteAll: (String, (String?) -> Unit) -> Unit = { _, cb -> cb(null) },
  onRemoveAdminPromotePartner: (String, Int, String, (String?) -> Unit) -> Unit =
    { _, _, _, cb -> cb(null) },
  onCheckDuplicateAccountabilityPassword: (String, Int?, (String?) -> Unit) -> Unit =
    { _, _, cb -> cb(null) },
  hasNfcHardware: Boolean = false,
  isNfcEnabled: Boolean = false,
  onBindNfcTagForSlot: (Int, String, String, String?, (String?) -> Unit) -> Unit =
    { _, _, _, _, cb -> cb(null) },
  onUnbindNfcTagForSlot: (Int, String, String?, (String?) -> Unit) -> Unit =
    { _, _, _, cb -> cb(null) },
  onGenerateQrTokenForSlot: (Int, String, String?, (String?, String?) -> Unit) -> Unit =
    { _, _, _, cb -> cb(null, null) },
  onRevokeQrTokenForSlot: (Int, String, String?, (String?) -> Unit) -> Unit =
    { _, _, _, cb -> cb(null) },
  onVerifyPartnerToken: ((String, Boolean, (String?, String?) -> Unit) -> Unit)? = null,
  scrollTo: String? = null,
  onNotifySettingsSaved: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val enabled = preferences.accountabilityLockEnabled
  val hasAccPassword = preferences.hasAccountabilityPassword
  val multiEnabled = preferences.multiAccountabilityPasswordsEnabled
  val slots = preferences.accountabilityPasswordSlots
  val isAppLockOn = preferences.appAccountabilityLockEnabled
  val isScheduleLockOn = preferences.scheduleAccountabilityLockEnabled && !isAppLockOn
  val isActive = AccountabilityLockPolicy.isAccountabilityActive(preferences)
  val subControlsEnabled = enabled && hasAccPassword

  // Governance role resolution
  val isAdminSession = !isActive || (activeSession?.isAdmin != false)
  val isStandardPartnerSession = isActive && activeSession != null && !activeSession.isAdmin
  val adminSubControlsEnabled = subControlsEnabled && isAdminSession

  var showEnableMasterWarning by remember { mutableStateOf(false) }
  var showDisableMasterConfirm by remember { mutableStateOf(false) }
  var showEnableAppLockWarning by remember { mutableStateOf(false) }
  var showEnableScheduleLockWarning by remember { mutableStateOf(false) }
  var showConfigurePasswordDialog by remember { mutableStateOf(false) }
  var isAddingSlotDialog by remember { mutableStateOf(false) }
  var editingSlot by remember { mutableStateOf<AccountabilityPasswordSlotSummary?>(null) }
  var configureError by remember { mutableStateOf<String?>(null) }
  var isSavingPassword by remember { mutableStateOf(false) }

  // Non-admin slot removal
  var removingStandardSlot by remember { mutableStateOf<AccountabilityPasswordSlotSummary?>(null) }
  var removeError by remember { mutableStateOf<String?>(null) }
  var isRemovingPassword by remember { mutableStateOf(false) }

  // Admin removal 2-step flow
  var showAdminVerifyForRemoval by remember { mutableStateOf(false) }
  var verifiedAdminPasswordForRemoval by remember { mutableStateOf<String?>(null) }
  var adminRemoveError by remember { mutableStateOf<String?>(null) }
  var isAdminRemoveBusy by remember { mutableStateOf(false) }

  // Multi-password disable dialog
  var showVerifyDisableMultiDialog by remember { mutableStateOf(false) }
  var disableMultiError by remember { mutableStateOf<String?>(null) }
  var isDisablingMulti by remember { mutableStateOf(false) }

  var showDisclosuresDialog by remember { mutableStateOf(false) }
  var showFeaturesHelpDialog by remember { mutableStateOf(false) }

  // Per-partner NFC & QR dialogs
  var nfcCaptureSlot by remember { mutableStateOf<AccountabilityPasswordSlotSummary?>(null) }
  var capturedNfcUid by remember { mutableStateOf<String?>(null) }
  var pendingCredentialAuth by remember { mutableStateOf<PendingPartnerCredentialAuth?>(null) }
  var credentialAuthError by remember { mutableStateOf<String?>(null) }
  var isCredentialBusy by remember { mutableStateOf(false) }
  var generatedQrResult by remember { mutableStateOf<Pair<String, String>?>(null) } // label to payload

  // Permission requirement popup
  var pendingPermissionRequest by remember { mutableStateOf<PermissionRequirementRequest?>(null) }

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
        "password",
        "partner_nfc_qr" -> 3 to 0
        "app_lock" -> 4 to 0
        "schedule_lock" -> 4 to 220
        "cooldown" -> 5 to 0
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

  val startNfcBindForSlot = { slot: AccountabilityPasswordSlotSummary ->
    if (!hasNfcHardware) {
      pendingPermissionRequest =
        PermissionRequirementRequest(
          kind = PermissionRequirementKind.NFC_UNSUPPORTED,
          featureName = "Bind Partner NFC Chip",
          detail = "This device does not have NFC hardware available.",
        )
    } else if (!isNfcEnabled) {
      pendingPermissionRequest =
        PermissionRequirementRequest(
          kind = PermissionRequirementKind.NFC_ENABLED,
          featureName = "Bind Partner NFC Chip",
          detail =
            "Turn on NFC in Android system settings before binding a partner's NFC chip.",
        )
    } else {
      capturedNfcUid = null
      credentialAuthError = null
      nfcCaptureSlot = slot
    }
  }

  val startQrGenerateForSlot = { slot: AccountabilityPasswordSlotSummary ->
    val cameraGranted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    if (!cameraGranted) {
      pendingPermissionRequest =
        PermissionRequirementRequest(
          kind = PermissionRequirementKind.CAMERA_PERMISSION,
          featureName = "Partner QR Key",
          detail =
            "Grant Camera permission so QR keys can be scanned cleanly when unlocking Accountability Lock.",
          onRuntimeGranted = {
            credentialAuthError = null
            pendingCredentialAuth =
              PendingPartnerCredentialAuth(slot = slot, kind = PartnerCredentialKind.QR_GENERATE)
          },
        )
    } else {
      credentialAuthError = null
      pendingCredentialAuth =
        PendingPartnerCredentialAuth(slot = slot, kind = PartnerCredentialKind.QR_GENERATE)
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
              text = "Admin & partner roles, per-partner NFC/QR keys & cooldowns.",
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

      // 1. Logged-In Partner Role Bubble
      item(key = "role_bubble", contentType = "role_bubble") {
        val bubbleContainer =
          when {
            !hasAccPassword -> MaterialTheme.colorScheme.surfaceContainerHigh
            isStandardPartnerSession -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
          }
        val bubbleBorder =
          when {
            !hasAccPassword -> MaterialTheme.colorScheme.outlineVariant
            isStandardPartnerSession -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
          }
        val bubbleContent =
          when {
            !hasAccPassword -> MaterialTheme.colorScheme.onSurface
            isStandardPartnerSession -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onPrimaryContainer
          }

        Surface(
          shape = RoundedCornerShape(18.dp),
          color = bubbleContainer,
          border = BorderStroke(1.dp, bubbleBorder),
          modifier = Modifier.fillMaxWidth().testTag("accountability_logged_in_role_bubble"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector =
                when {
                  isStandardPartnerSession -> Icons.Filled.Person
                  else -> Icons.Filled.SupervisorAccount
                },
              contentDescription = null,
              tint = bubbleContent,
              modifier = Modifier.size(26.dp),
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text =
                    when {
                      !hasAccPassword -> "Admin Slot Ready"
                      activeSession != null -> "Logged in as ${activeSession.label}"
                      !isActive -> "Unlocked (Lock Inactive)"
                      else -> "Logged in as ${preferences.accountabilityPasswordPrimaryLabel}"
                    },
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = bubbleContent,
                  modifier = Modifier.weight(1f, fill = false),
                )
                StatusPill(
                  text =
                    when {
                      !hasAccPassword -> "ADMIN SETUP"
                      isStandardPartnerSession -> "PARTNER #${activeSession?.slotIndex}"
                      else -> "ADMIN"
                    },
                  containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                  contentColor = MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                text =
                  when {
                    !hasAccPassword ->
                      "The first partner password you create becomes the Admin Accountability Partner (Slot 1) with full governance access."
                    isStandardPartnerSession ->
                      "Standard Partner permissions: you can edit or delete your own slot, manage your own NFC/QR keys, and turn off schedules. Global settings and other partners are Admin-only."
                    !isActive ->
                      "Accountability Lock is currently turned off. Slot 1 (${preferences.accountabilityPasswordPrimaryLabel}) holds Admin authority when active."
                    else ->
                      "Full Admin permissions: change Accountability settings, add/pause/delete any partner, delete other partners' NFC/QR keys, and configure cooldowns."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = bubbleContent.copy(alpha = 0.9f),
              )
            }
          }
        }
      }

      // 2. Active Status & Master Toggle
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
            modifier = Modifier.fillMaxWidth().padding(16.dp).alpha(if (isAdminSession) 1f else 0.6f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SettingsToggleRow(
              title = "Accountability Lock Active",
              subtitle =
                when {
                  !isAdminSession ->
                    "Admin only — only the Admin Accountability Partner can turn Accountability Lock off or change global controls."
                  isActive && isAppLockOn ->
                    "Full app lock is active. Opening Allagí and all of Advanced Settings require an Accountability Password or partner key."
                  isActive && isScheduleLockOn ->
                    "Per-schedule lock is active. Tagged schedules, linked lists, Device Setup, and bypassable settings require a partner password or key."
                  isActive ->
                    "Password saved. Pick App Accountability Lock or Schedule Accountability Lock below to enforce protection."
                  enabled ->
                    "Enabled — complete Step 1 below to create the Admin Accountability Password."
                  else ->
                    "Currently off. Turn on to activate Accountability Lock after acknowledging disclosures."
                },
              checked = enabled,
              enabled = isAdminSession,
              lockedByAccountability = !isAdminSession,
              testTag = "accountability_page_master_switch",
              onCheckedChange = { checked ->
                if (checked) showEnableMasterWarning = true else showDisableMasterConfirm = true
              },
            )
          }
        }
      }

      // 3. Accountability Partners & Per-Partner NFC/QR Credentials
      item(key = "password", contentType = "password_card") {
        val isHighlighted = highlightedId == "password" || highlightedId == "partner_nfc_qr"
        val primarySlot =
          slots.firstOrNull { it.isAdmin }
            ?: AccountabilityPasswordSlotSummary(
              slotIndex = 1,
              label = preferences.accountabilityPasswordPrimaryLabel,
              isSet = hasAccPassword,
              hasNfc = preferences.hasAccountabilityNfcTag,
              hasQr = preferences.hasAccountabilityQrCode,
            )
        val visibleSlots =
          when {
            !hasAccPassword -> emptyList()
            multiEnabled -> slots
            else -> listOf(primarySlot)
          }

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
                    when {
                      !hasAccPassword -> "Step 1: Set Admin Accountability Password"
                      multiEnabled ->
                        "Accountability Partners (${slots.size}/$MAX_ACCOUNTABILITY_PASSWORDS)"
                      else -> "Admin Partner & Credentials"
                    },
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text =
                    when {
                      hasAccPassword && multiEnabled ->
                        "Slot 1 is Admin. Each partner manages their own password, NFC chip, and QR key (creating/editing NFC & QR requires that partner's own password; Admin can pause or delete other partners' keys)."
                      hasAccPassword && !enabled ->
                        "Admin \"${preferences.accountabilityPasswordPrimaryLabel}\" is saved while Accountability Lock is off."
                      hasAccPassword ->
                        "Manage the Admin partner password and bind its personal NFC chip or QR key below."
                      !enabled ->
                        "Create the first partner password (Admin) now even while Accountability Lock is off."
                      else ->
                        "Lock modes and cooldowns below stay locked until you create the Admin Accountability Password."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (hasAccPassword) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                visibleSlots.forEach { slot ->
                  val isCurrentUserSlot = activeSession?.slotIndex == slot.slotIndex
                  val canEditSlot =
                    if (slot.isAdmin) isAdminSession
                    else (isAdminSession || isCurrentUserSlot) && (!slot.disabledByAdmin || isAdminSession)
                  val canDeleteSlot =
                    if (slot.isAdmin) isAdminSession
                    else isAdminSession || isCurrentUserSlot
                  val canToggleEnabled =
                    !slot.isAdmin &&
                      (isAdminSession || (isCurrentUserSlot && !slot.disabledByAdmin))
                  val canCreateOrReplaceCreds =
                    (!slot.disabledByAdmin || isAdminSession) &&
                      (isAdminSession || isCurrentUserSlot)
                  val canDeleteCreds = isAdminSession || isCurrentUserSlot

                  PartnerSlotCredentialCard(
                    slot = slot,
                    isCurrentUserSlot = isCurrentUserSlot,
                    isAdminSession = isAdminSession,
                    canEditSlot = canEditSlot,
                    canDeleteSlot = canDeleteSlot,
                    canToggleEnabled = canToggleEnabled,
                    canCreateOrReplaceCreds = canCreateOrReplaceCreds,
                    canDeleteCreds = canDeleteCreds,
                    hasNfcHardware = hasNfcHardware,
                    isNfcEnabled = isNfcEnabled,
                    onEdit = {
                      configureError = null
                      isAddingSlotDialog = false
                      editingSlot = slot
                      showConfigurePasswordDialog = true
                    },
                    onDelete = {
                      if (slot.isAdmin) {
                        adminRemoveError = null
                        verifiedAdminPasswordForRemoval = null
                        showAdminVerifyForRemoval = true
                      } else {
                        removeError = null
                        removingStandardSlot = slot
                      }
                    },
                    onToggleEnabled = { nextEnabled ->
                      onSetSlotEnabled(slot.slotIndex, nextEnabled, null) { err ->
                        if (err == null) {
                          modifiedSettings = true
                        }
                      }
                    },
                    onBindOrReplaceNfc = { startNfcBindForSlot(slot) },
                    onDeleteNfc = {
                      credentialAuthError = null
                      pendingCredentialAuth =
                        PendingPartnerCredentialAuth(
                          slot = slot,
                          kind = PartnerCredentialKind.NFC_DELETE,
                        )
                    },
                    onGenerateOrRotateQr = { startQrGenerateForSlot(slot) },
                    onDeleteQr = {
                      credentialAuthError = null
                      pendingCredentialAuth =
                        PendingPartnerCredentialAuth(
                          slot = slot,
                          kind = PartnerCredentialKind.QR_DELETE,
                        )
                    },
                  )
                }

                if (multiEnabled && slots.size < MAX_ACCOUNTABILITY_PASSWORDS) {
                  OutlinedButton(
                    onClick = {
                      configureError = null
                      editingSlot = null
                      isAddingSlotDialog = true
                      showConfigurePasswordDialog = true
                    },
                    enabled = isAdminSession,
                    shape = RoundedCornerShape(12.dp),
                    modifier =
                      Modifier.fillMaxWidth().testTag("add_accountability_password_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.GroupAdd,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    SingleLineFitText(
                      text =
                        if (isAdminSession) {
                          "Add Partner (${slots.size}/$MAX_ACCOUNTABILITY_PASSWORDS)"
                        } else {
                          "Add Partner (Admin Only)"
                        }
                    )
                  }
                }
              }
            } else {
              Button(
                onClick = {
                  configureError = null
                  isAddingSlotDialog = false
                  editingSlot = null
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
                SingleLineFitText(text = "Set Admin Accountability Password")
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsToggleRow(
              title = "Multiple Accountability Partners (Up to 5)",
              subtitle =
                when {
                  !isAdminSession ->
                    "Admin only — only the Admin partner can turn Multi-Partner mode on or off."
                  multiEnabled ->
                    "On — up to $MAX_ACCOUNTABILITY_PASSWORDS distinct partner passwords, each with their own NFC chip and QR key."
                  else ->
                    "Off by default. Turn on to allow up to $MAX_ACCOUNTABILITY_PASSWORDS accountability partners."
                },
              checked = multiEnabled,
              enabled = isAdminSession,
              lockedByAccountability = !isAdminSession,
              testTag = "multi_accountability_passwords_switch",
              onCheckedChange = { checked ->
                if (checked) {
                  modifiedSettings = true
                  onSetMultiAccountabilityPasswordsEnabled(true, null) {}
                } else if (isActive && slots.size > 1) {
                  disableMultiError = null
                  showVerifyDisableMultiDialog = true
                } else {
                  modifiedSettings = true
                  onSetMultiAccountabilityPasswordsEnabled(false, null) {}
                }
              },
            )
          }
        }
      }

      // 4. Lock Modes (Mutually Exclusive — Admin Only)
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
                .alpha(if (adminSubControlsEnabled) 1f else 0.55f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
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
              if (isStandardPartnerSession) {
                StatusPill(
                  text = "ADMIN ONLY",
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Text(
              text =
                if (isStandardPartnerSession) {
                  "Only the Admin Accountability Partner can switch lock modes or pause rules."
                } else {
                  "App Accountability Lock and Schedule Accountability Lock are mutually exclusive — turning one on automatically switches the other off."
                },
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
                    isAppLockOn && adminSubControlsEnabled ->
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
                  enabled = adminSubControlsEnabled,
                  lockedByAccountability = isStandardPartnerSession,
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
                          "On by default. While App Accountability Lock is active, your regular Deactivation Password is temporarily paused (not erased).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Switch(
                      checked = preferences.pauseDeactivationPasswordForAppLock,
                      enabled = adminSubControlsEnabled,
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
                    isScheduleLockOn && adminSubControlsEnabled ->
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
                    "Adds a per-schedule Accountability Lock switch. Keeps Advanced Settings open for safe options while requiring a partner password or key for tagged schedules and bypassable toggles.",
                  checked = isScheduleLockOn,
                  enabled = adminSubControlsEnabled,
                  lockedByAccountability = isStandardPartnerSession,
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
                          "On by default. While a protected schedule is running, your regular Deactivation Password will not stop it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Switch(
                      checked = preferences.blockDeactivationPasswordForSchedules,
                      enabled = adminSubControlsEnabled,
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

      // 5. Customizable Wrong-Attempt Cooldown (Admin Only)
      item(key = "cooldown", contentType = "cooldown_card") {
        AccountabilityCooldownCard(
          config = preferences.accountabilityCooldownConfig,
          controlsEnabled = adminSubControlsEnabled,
          isHighlighted = highlightedId == "cooldown",
          onUpdateConfig = { updated ->
            modifiedSettings = true
            onSetAccountabilityCooldownConfig(updated)
          },
        )
      }

      // 6. Backup rules & Disclosures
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
                text = "Partner Trust Policy & Disclosures",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  "No Offline Recovery Codes: Do not enable Accountability Mode unless you can reliably reach your accountability partner and trust them to hold your password, NFC chip, or QR key. There is intentionally no master reset or emergency bypass code.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(10.dp),
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Text(
              text =
                "Exported JSON backups never include your Accountability Password, partner NFC/QR hashes, or accountability settings. Importing a backup requires an Accountability Password or partner key while active.",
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

  PermissionRequirementDialog(
    request = pendingPermissionRequest,
    onDismiss = { pendingPermissionRequest = null },
  )

  if (showFeaturesHelpDialog) {
    AccountabilityFeaturesHelpDialog(onDismiss = { showFeaturesHelpDialog = false })
  }

  val activeCaptureSlot = nfcCaptureSlot
  if (activeCaptureSlot != null) {
    DisposableEffect(activeCaptureSlot.slotIndex) {
      AccountabilityTokenCoordinator.registerCaptureConsumer()
      onDispose { AccountabilityTokenCoordinator.unregisterCaptureConsumer() }
    }
    LaunchedEffect(activeCaptureSlot.slotIndex) {
      AccountabilityTokenCoordinator.scannedNfcUid.collect { uid ->
        capturedNfcUid = uid
      }
    }
    AlertDialog(
      onDismissRequest = { nfcCaptureSlot = null },
      icon = {
        Icon(
          imageVector = Icons.Filled.Nfc,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text("Tap NFC Chip for ${activeCaptureSlot.label}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text =
              if (capturedNfcUid == null) {
                "Hold ${activeCaptureSlot.label}'s NFC tag, sticker, or keycard against the back of your phone."
              } else {
                "NFC chip detected (${capturedNfcUid?.take(4)}••••)! Next, enter ${activeCaptureSlot.label}'s own password to bind it."
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val uid = capturedNfcUid.orEmpty()
            nfcCaptureSlot = null
            credentialAuthError = null
            pendingCredentialAuth =
              PendingPartnerCredentialAuth(
                slot = activeCaptureSlot,
                kind = PartnerCredentialKind.NFC_BIND,
                capturedNfcUid = uid,
              )
          },
          enabled = !capturedNfcUid.isNullOrBlank(),
          modifier = Modifier.testTag("confirm_nfc_chip_captured_button"),
        ) {
          Text("Continue Binding")
        }
      },
      dismissButton = {
        TextButton(onClick = { nfcCaptureSlot = null }) { Text("Cancel") }
      },
    )
  }

  val credAuth = pendingCredentialAuth
  if (credAuth != null) {
    val slot = credAuth.slot
    val isDelete =
      credAuth.kind == PartnerCredentialKind.NFC_DELETE ||
        credAuth.kind == PartnerCredentialKind.QR_DELETE
    val dialogTitle =
      when (credAuth.kind) {
        PartnerCredentialKind.NFC_BIND ->
          if (slot.hasNfc) "Replace NFC Chip (${slot.label})" else "Bind NFC Chip (${slot.label})"
        PartnerCredentialKind.NFC_DELETE -> "Delete NFC Chip (${slot.label})"
        PartnerCredentialKind.QR_GENERATE ->
          if (slot.hasQr) "Rotate QR Key (${slot.label})" else "Generate QR Key (${slot.label})"
        PartnerCredentialKind.QR_DELETE -> "Delete QR Key (${slot.label})"
      }
    val dialogSubtitle =
      when (credAuth.kind) {
        PartnerCredentialKind.NFC_BIND ->
          "Enter the original password set up for \"${slot.label}\" to bind this NFC chip."
        PartnerCredentialKind.NFC_DELETE ->
          if (slot.isAdmin) {
            "Enter the Admin password for \"${slot.label}\" to permanently delete its bound NFC chip."
          } else {
            "Enter \"${slot.label}\"'s password or the Admin password to delete this NFC chip."
          }
        PartnerCredentialKind.QR_GENERATE ->
          "Enter the original password set up for \"${slot.label}\" to generate a personal printable/shareable QR key."
        PartnerCredentialKind.QR_DELETE ->
          if (slot.isAdmin) {
            "Enter the Admin password for \"${slot.label}\" to permanently delete its QR key."
          } else {
            "Enter \"${slot.label}\"'s password or the Admin password to delete this QR key."
          }
      }
    val confirmLabel =
      when (credAuth.kind) {
        PartnerCredentialKind.NFC_BIND -> "Bind Chip"
        PartnerCredentialKind.NFC_DELETE -> "Delete NFC"
        PartnerCredentialKind.QR_GENERATE -> "Generate QR"
        PartnerCredentialKind.QR_DELETE -> "Delete QR"
      }

    VerifyPasswordDialog(
      title = dialogTitle,
      subtitle = dialogSubtitle,
      passwordLabel =
        if (isDelete && !slot.isAdmin) "${slot.label} or Admin Password"
        else "${slot.label}'s Password",
      confirmLabel = confirmLabel,
      isDestructive = isDelete,
      isAccountabilityPassword = true,
      errorMessage = credentialAuthError,
      isVerifying = isCredentialBusy,
      onDismiss = {
        pendingCredentialAuth = null
        credentialAuthError = null
      },
      onConfirm = { candidate ->
        isCredentialBusy = true
        when (credAuth.kind) {
          PartnerCredentialKind.NFC_BIND -> {
            onBindNfcTagForSlot(
              slot.slotIndex,
              slot.label,
              credAuth.capturedNfcUid.orEmpty(),
              candidate,
            ) { err ->
              isCredentialBusy = false
              if (err == null) {
                modifiedSettings = true
                pendingCredentialAuth = null
                credentialAuthError = null
              } else {
                credentialAuthError = err
              }
            }
          }
          PartnerCredentialKind.NFC_DELETE -> {
            onUnbindNfcTagForSlot(slot.slotIndex, slot.label, candidate) { err ->
              isCredentialBusy = false
              if (err == null) {
                modifiedSettings = true
                pendingCredentialAuth = null
                credentialAuthError = null
              } else {
                credentialAuthError = err
              }
            }
          }
          PartnerCredentialKind.QR_GENERATE -> {
            onGenerateQrTokenForSlot(slot.slotIndex, slot.label, candidate) { err, rawToken ->
              isCredentialBusy = false
              if (err == null && rawToken != null) {
                modifiedSettings = true
                pendingCredentialAuth = null
                credentialAuthError = null
                generatedQrResult = slot.label to rawToken
              } else {
                credentialAuthError = err ?: "Could not generate QR key."
              }
            }
          }
          PartnerCredentialKind.QR_DELETE -> {
            onRevokeQrTokenForSlot(slot.slotIndex, slot.label, candidate) { err ->
              isCredentialBusy = false
              if (err == null) {
                modifiedSettings = true
                pendingCredentialAuth = null
                credentialAuthError = null
              } else {
                credentialAuthError = err
              }
            }
          }
        }
      },
    )
  }

  val activeQrPair = generatedQrResult
  if (activeQrPair != null) {
    val (qrOwnerLabel, activeQrPayload) = activeQrPair
    AlertDialog(
      onDismissRequest = { generatedQrResult = null },
      icon = {
        Icon(
          imageVector = Icons.Filled.QrCode2,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text("$qrOwnerLabel's QR Key Ready") },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          QrCodePreviewBox(payload = activeQrPayload, size = 210.dp)
          Text(
            text =
              "Have $qrOwnerLabel photograph, scan, or save this QR PNG. Once closed, the plain key is not stored—only a salted hash remains.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            QrCodeCodec.shareQrBitmap(
              context,
              activeQrPayload,
              "Allagi $qrOwnerLabel QR Key",
            )
          },
          modifier = Modifier.testTag("share_partner_qr_button"),
        ) {
          Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(6.dp))
          Text("Share PNG")
        }
      },
      dismissButton = {
        TextButton(onClick = { generatedQrResult = null }) { Text("Done") }
      },
    )
  }

  if (showEnableMasterWarning) {
    AccountabilityWarningDialog(
      title = "Enable Accountability Lock?",
      intro =
        "Warning: once a password is set, you can lose access to the following without your partner:",
      bulletPoints = ACCOUNTABILITY_FULL_DISCLOSURE_BULLETS,
      checkboxLabel =
        "I understand what gets locked and that I should only enable Accountability Mode with a partner I can reach and trust.",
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
          "This will stop gating Allagí, Advanced Settings, Device Setup, backup imports, and protected schedules. Your saved partner passwords and NFC/QR keys stay stored unless deleted. If your regular Deactivation Password was paused, it will resume automatically."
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
        "Once turned on, Allagí cannot be used without first verifying an Accountability Password or bound partner NFC/QR key.",
      bulletPoints =
        buildList {
          add(
            "Opening Allagí requires entering an Accountability Password (or tapping/scanning a bound partner NFC/QR key) before any screen can be viewed or changed."
          )
          add(
            "All of Advanced Settings and Device Setup require accountability verification and re-lock immediately on exit."
          )
          add(
            "Screen rotation will not force re-entry, and you can finish configuring settings during this visit."
          )
          if (preferences.pauseDeactivationPasswordForAppLock) {
            add(
              "Because \"Pause Deactivation Password\" is ON, your regular Deactivation Password will be temporarily paused (not deleted)."
            )
          }
          if (switchingFromSchedule) {
            add(
              "Schedule Accountability Lock is currently ON and will be turned OFF automatically because the two modes are mutually exclusive."
            )
          }
        },
      checkboxLabel =
        "I have shared a password or partner NFC/QR key safely and understand Allagí will lock behind it.",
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
            "Any schedule you tag with Accountability Lock requires an Accountability Password or partner key to turn off, edit, or delete at any time."
          )
          add(
            "App lists linked to an enabled protected schedule (and changing the Default List if inherited) also require accountability verification."
          )
          add(
            "Advanced Settings stays accessible for safe preferences, while this page, Device Setup, and bypassable settings require verification."
          )
          if (preferences.blockDeactivationPasswordForSchedules) {
            add(
              "While a protected schedule is active, your regular Deactivation Password will not stop it."
            )
          }
          if (switchingFromApp) {
            add(
              "App Accountability Lock is currently ON and will be turned OFF automatically because the two modes are mutually exclusive."
            )
          }
        },
      checkboxLabel =
        "I understand protected schedules, linked app lists, and bypassable settings cannot be weakened without an accountability partner.",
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
    val activeEditSlot = editingSlot
    ConfigureAccountabilityPasswordDialog(
      hasExistingPassword = !isAddingSlotDialog && activeEditSlot != null,
      hasDeactivationPassword = preferences.hasDeactivationPassword,
      externalError = configureError,
      isSaving = isSavingPassword,
      initialLabel =
        when {
          isAddingSlotDialog -> "Partner ${slots.size + 1}"
          activeEditSlot != null -> activeEditSlot.label
          else -> "Primary"
        },
      editingSlotIndex = activeEditSlot?.slotIndex,
      isAddingSlot = isAddingSlotDialog,
      requiresAuthorizingPassword = isAddingSlotDialog && hasAccPassword && isActive,
      slotNumberForDisplay = (slots.size + 1).coerceAtMost(MAX_ACCOUNTABILITY_PASSWORDS),
      maxSlots = MAX_ACCOUNTABILITY_PASSWORDS,
      onCheckMatchesDeactivation = onCheckMatchesDeactivationPassword,
      onCheckDuplicatePassword = onCheckDuplicateAccountabilityPassword,
      onDismiss = {
        showConfigurePasswordDialog = false
        isAddingSlotDialog = false
        editingSlot = null
        configureError = null
      },
      onSubmitNamed = { currentOrAuthPwd, chosenLabel, newPwd ->
        isSavingPassword = true
        when {
          isAddingSlotDialog -> {
            onAddAccountabilityPasswordSlot(
              chosenLabel,
              newPwd,
              if (hasAccPassword && isActive) currentOrAuthPwd else null,
            ) { err ->
              isSavingPassword = false
              if (err == null) {
                modifiedSettings = true
                showConfigurePasswordDialog = false
                isAddingSlotDialog = false
                configureError = null
              } else {
                configureError = err
              }
            }
          }
          activeEditSlot != null -> {
            onUpdateAccountabilityPasswordSlot(
              activeEditSlot.slotIndex,
              currentOrAuthPwd,
              chosenLabel,
              newPwd.takeIf { it.isNotEmpty() },
            ) { err ->
              isSavingPassword = false
              if (err == null) {
                modifiedSettings = true
                showConfigurePasswordDialog = false
                editingSlot = null
                configureError = null
              } else {
                configureError = err
              }
            }
          }
          else -> {
            onSetOrChangeAccountabilityPassword(null, newPwd, chosenLabel) { err ->
              isSavingPassword = false
              if (err == null) {
                modifiedSettings = true
                showConfigurePasswordDialog = false
                configureError = null
              } else {
                configureError = err
              }
            }
          }
        }
      },
    )
  }

  // Step 1 of removing Admin (Slot 1): Verify Admin password
  if (showAdminVerifyForRemoval) {
    val otherSlotsCount = slots.count { !it.isAdmin }
    VerifyPasswordDialog(
      title = "Verify Admin Password",
      subtitle =
        if (otherSlotsCount > 0) {
          "Enter the Admin (Slot 1) password for \"${preferences.accountabilityPasswordPrimaryLabel}\" first. Next, you'll choose whether to delete all partners or promote another partner to Admin."
        } else {
          "Enter the Admin password for \"${preferences.accountabilityPasswordPrimaryLabel}\" to delete it and turn off Accountability Lock."
        },
      passwordLabel = "Admin (Slot 1) Password",
      confirmLabel = if (otherSlotsCount > 0) "Continue" else "Remove Admin",
      isDestructive = true,
      isAccountabilityPassword = true,
      errorMessage = adminRemoveError,
      isVerifying = isAdminRemoveBusy,
      onDismiss = {
        showAdminVerifyForRemoval = false
        adminRemoveError = null
      },
      onConfirm = { adminPwd ->
        isAdminRemoveBusy = true
        if (otherSlotsCount == 0) {
          onRemoveAccountabilityPasswordSlot(1, adminPwd) { err ->
            isAdminRemoveBusy = false
            if (err == null) {
              modifiedSettings = true
              showAdminVerifyForRemoval = false
              adminRemoveError = null
            } else {
              adminRemoveError = err
            }
          }
        } else {
          onVerifyAdminPassword(adminPwd) { err ->
            isAdminRemoveBusy = false
            if (err == null) {
              showAdminVerifyForRemoval = false
              adminRemoveError = null
              verifiedAdminPasswordForRemoval = adminPwd
            } else {
              adminRemoveError = err
            }
          }
        }
      },
    )
  }

  // Step 2 of removing Admin when Slots 2..5 exist: Delete All vs Promote
  val verifiedAdminPwd = verifiedAdminPasswordForRemoval
  if (verifiedAdminPwd != null) {
    AdminRemoveDecisionDialog(
      adminLabel = preferences.accountabilityPasswordPrimaryLabel,
      otherSlots = slots.filter { !it.isAdmin },
      externalError = adminRemoveError,
      isBusy = isAdminRemoveBusy,
      onDismiss = {
        verifiedAdminPasswordForRemoval = null
        adminRemoveError = null
      },
      onDeleteAllPartners = {
        isAdminRemoveBusy = true
        onRemoveAdminDeleteAll(verifiedAdminPwd) { err ->
          isAdminRemoveBusy = false
          if (err == null) {
            modifiedSettings = true
            verifiedAdminPasswordForRemoval = null
            adminRemoveError = null
          } else {
            adminRemoveError = err
          }
        }
      },
      onPromotePartner = { targetSlotIdx, targetPwd ->
        isAdminRemoveBusy = true
        onRemoveAdminPromotePartner(verifiedAdminPwd, targetSlotIdx, targetPwd) { err ->
          isAdminRemoveBusy = false
          if (err == null) {
            modifiedSettings = true
            verifiedAdminPasswordForRemoval = null
            adminRemoveError = null
          } else {
            adminRemoveError = err
          }
        }
      },
    )
  }

  val activeRemovingSlot = removingStandardSlot
  if (activeRemovingSlot != null) {
    VerifyPasswordDialog(
      title = "Remove \"${activeRemovingSlot.label}\"",
      subtitle =
        "Enter \"${activeRemovingSlot.label}\"'s original password or the Admin (Slot 1) password to delete this partner and clear its NFC/QR keys.",
      passwordLabel = "${activeRemovingSlot.label} or Admin Password",
      confirmLabel = "Remove Partner",
      isDestructive = true,
      isAccountabilityPassword = true,
      errorMessage = removeError,
      isVerifying = isRemovingPassword,
      onDismiss = {
        removingStandardSlot = null
        removeError = null
      },
      onConfirm = { candidate ->
        isRemovingPassword = true
        onRemoveAccountabilityPasswordSlot(activeRemovingSlot.slotIndex, candidate) { err ->
          isRemovingPassword = false
          if (err == null) {
            modifiedSettings = true
            removingStandardSlot = null
            removeError = null
          } else {
            removeError = err
          }
        }
      },
    )
  }

  if (showVerifyDisableMultiDialog) {
    VerifyPasswordDialog(
      title = "Turn Off Multiple Partners?",
      subtitle =
        "Enter the Admin (Slot 1) password to turn off Multi-Partner mode. Only \"${preferences.accountabilityPasswordPrimaryLabel}\" will remain active.",
      passwordLabel = "Admin (Slot 1) Password",
      confirmLabel = "Turn Off",
      isDestructive = true,
      isAccountabilityPassword = true,
      errorMessage = disableMultiError,
      isVerifying = isDisablingMulti,
      onDismiss = {
        showVerifyDisableMultiDialog = false
        disableMultiError = null
      },
      onConfirm = { candidate ->
        isDisablingMulti = true
        onSetMultiAccountabilityPasswordsEnabled(false, candidate) { err ->
          isDisablingMulti = false
          if (err == null) {
            modifiedSettings = true
            showVerifyDisableMultiDialog = false
            disableMultiError = null
          } else {
            disableMultiError = err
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

@Composable
private fun PartnerSlotCredentialCard(
  slot: AccountabilityPasswordSlotSummary,
  isCurrentUserSlot: Boolean,
  isAdminSession: Boolean,
  canEditSlot: Boolean,
  canDeleteSlot: Boolean,
  canToggleEnabled: Boolean,
  canCreateOrReplaceCreds: Boolean,
  canDeleteCreds: Boolean,
  hasNfcHardware: Boolean,
  isNfcEnabled: Boolean,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onToggleEnabled: (Boolean) -> Unit,
  onBindOrReplaceNfc: () -> Unit,
  onDeleteNfc: () -> Unit,
  onGenerateOrRotateQr: () -> Unit,
  onDeleteQr: () -> Unit,
) {
  val cardBorderColor =
    when {
      isCurrentUserSlot -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
      slot.isAdmin -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
      !slot.enabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
      else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      if (slot.enabled) MaterialTheme.colorScheme.surfaceContainerLow
      else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f),
    border = BorderStroke(if (isCurrentUserSlot) 1.5.dp else 1.dp, cardBorderColor),
    modifier = Modifier.fillMaxWidth().testTag("acc_slot_card_${slot.slotIndex}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Slot Header + Edit / Delete
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = slot.label,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            StatusPill(
              text = if (slot.isAdmin) "ADMIN" else "#${slot.slotIndex}",
              containerColor =
                if (slot.isAdmin) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.secondaryContainer,
              contentColor =
                if (slot.isAdmin) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (isCurrentUserSlot) {
              StatusPill(
                text = "YOU",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
          }
          if (!slot.enabled) {
            Text(
              text =
                if (slot.disabledByAdmin) "Disabled by Admin — only Admin can re-enable"
                else "Paused — password, NFC, and QR won't unlock locks",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.error,
            )
          } else {
            Text(
              text =
                if (slot.isAdmin) "Full Admin • Editing or removing requires Admin password."
                else "Editing or binding NFC/QR requires ${slot.label}'s own password.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(
          onClick = onEdit,
          enabled = canEditSlot,
          modifier = Modifier.testTag("edit_acc_slot_${slot.slotIndex}_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = "Edit ${slot.label}",
            tint =
              if (canEditSlot) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
          )
        }
        IconButton(
          onClick = onDelete,
          enabled = canDeleteSlot,
          modifier = Modifier.testTag("delete_acc_slot_${slot.slotIndex}_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Delete ${slot.label}",
            tint =
              if (canDeleteSlot) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
          )
        }
      }

      // Active / Paused Switch (Slots 2..5 only; Admin Slot 1 cannot be disabled)
      if (!slot.isAdmin) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(
                text = if (slot.enabled) "Partner Password Enabled" else "Partner Password Paused",
                style = MaterialTheme.typography.labelLarge,
              )
              Text(
                text =
                  when {
                    slot.disabledByAdmin && !isAdminSession ->
                      "Locked by Admin — only Admin can re-enable."
                    !canToggleEnabled -> "Locked — only this partner or Admin can pause."
                    else -> "Pause temporarily without deleting this partner."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = slot.enabled,
              enabled = canToggleEnabled,
              onCheckedChange = onToggleEnabled,
              modifier = Modifier.testTag("toggle_acc_slot_${slot.slotIndex}_enabled"),
            )
          }
        }
      }

      // Embedded Per-Partner NFC & QR Credentials (Delete-only — NO disable toggle)
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

      // NFC Row
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Filled.Nfc,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "${slot.label}'s NFC Chip",
              style = MaterialTheme.typography.labelLarge,
            )
          }
          StatusPill(
            text = if (slot.hasNfc) "BOUND" else "UNSET",
            containerColor =
              if (slot.hasNfc) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor =
              if (slot.hasNfc) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (slot.hasNfc) {
          AdaptiveButtonRow(
            first = { btnMod ->
              OutlinedButton(
                onClick = onBindOrReplaceNfc,
                enabled = canCreateOrReplaceCreds,
                shape = RoundedCornerShape(10.dp),
                modifier = btnMod.testTag("replace_slot_${slot.slotIndex}_nfc_button"),
              ) {
                SingleLineFitText("Replace NFC")
              }
            },
            second = { btnMod ->
              OutlinedButton(
                onClick = onDeleteNfc,
                enabled = canDeleteCreds,
                colors =
                  ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(10.dp),
                modifier = btnMod.testTag("delete_slot_${slot.slotIndex}_nfc_button"),
              ) {
                SingleLineFitText("Delete NFC")
              }
            },
          )
        } else {
          OutlinedButton(
            onClick = onBindOrReplaceNfc,
            enabled = canCreateOrReplaceCreds,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("bind_slot_${slot.slotIndex}_nfc_button"),
          ) {
            Icon(Icons.Filled.Nfc, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            SingleLineFitText(
              when {
                !hasNfcHardware -> "Bind NFC (No Hardware)"
                !isNfcEnabled -> "Bind NFC (Turn On NFC)"
                else -> "Bind NFC Chip"
              }
            )
          }
        }
      }

      // QR Key Row
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Filled.QrCode2,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "${slot.label}'s QR Key",
              style = MaterialTheme.typography.labelLarge,
            )
          }
          StatusPill(
            text = if (slot.hasQr) "ACTIVE" else "UNSET",
            containerColor =
              if (slot.hasQr) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor =
              if (slot.hasQr) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (slot.hasQr) {
          AdaptiveButtonRow(
            first = { btnMod ->
              OutlinedButton(
                onClick = onGenerateOrRotateQr,
                enabled = canCreateOrReplaceCreds,
                shape = RoundedCornerShape(10.dp),
                modifier = btnMod.testTag("rotate_slot_${slot.slotIndex}_qr_button"),
              ) {
                SingleLineFitText("New QR Key")
              }
            },
            second = { btnMod ->
              OutlinedButton(
                onClick = onDeleteQr,
                enabled = canDeleteCreds,
                colors =
                  ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(10.dp),
                modifier = btnMod.testTag("delete_slot_${slot.slotIndex}_qr_button"),
              ) {
                SingleLineFitText("Delete QR")
              }
            },
          )
        } else {
          OutlinedButton(
            onClick = onGenerateOrRotateQr,
            enabled = canCreateOrReplaceCreds,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("generate_slot_${slot.slotIndex}_qr_button"),
          ) {
            Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            SingleLineFitText("Generate QR Key")
          }
        }
      }
    }
  }
}

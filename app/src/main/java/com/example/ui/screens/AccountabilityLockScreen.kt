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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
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
import com.example.data.VaultLockPreferences
import com.example.domain.AccountabilityCooldownConfig
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.AccountabilityPasswordSlotSummary
import com.example.domain.AccountabilityTokenCoordinator
import com.example.domain.MAX_ACCOUNTABILITY_PASSWORDS
import com.example.domain.QrCodeCodec
import com.example.ui.components.ACCOUNTABILITY_FULL_DISCLOSURE_BULLETS
import com.example.ui.components.AccountabilityCooldownCard
import com.example.ui.components.AccountabilityFeaturesHelpDialog
import com.example.ui.components.AccountabilityWarningDialog
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.BackToTopButton
import com.example.ui.components.ConfigureAccountabilityPasswordDialog
import com.example.ui.components.QrCodePreviewBox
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
  onSetOrChangeAccountabilityPassword: (String?, String, String, (String?) -> Unit) -> Unit,
  onRemoveAccountabilityPassword: (String, (String?) -> Unit) -> Unit,
  onSetMultiAccountabilityPasswordsEnabled: (Boolean, String?, (String?) -> Unit) -> Unit =
    { _, _, cb -> cb(null) },
  onAddAccountabilityPasswordSlot: (String, String, String?, (String?) -> Unit) -> Unit =
    { _, _, _, cb -> cb(null) },
  onUpdateAccountabilityPasswordSlot: (Int, String, String, String?, (String?) -> Unit) -> Unit =
    { _, _, _, _, cb -> cb(null) },
  onRemoveAccountabilityPasswordSlot: (Int, String, (String?) -> Unit) -> Unit =
    { _, _, cb -> cb(null) },
  onCheckDuplicateAccountabilityPassword: (String, Int?, (String?) -> Unit) -> Unit =
    { _, _, cb -> cb(null) },
  hasNfcHardware: Boolean = false,
  isNfcEnabled: Boolean = false,
  onBindNfcTag: (String, String?, (String?) -> Unit) -> Unit = { _, _, cb -> cb(null) },
  onUnbindNfcTag: (String?, (String?) -> Unit) -> Unit = { _, cb -> cb(null) },
  onGenerateQrToken: (String?, (String?, String?) -> Unit) -> Unit = { _, cb -> cb(null, null) },
  onRevokeQrToken: (String?, (String?) -> Unit) -> Unit = { _, cb -> cb(null) },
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

  var showEnableMasterWarning by remember { mutableStateOf(false) }
  var showDisableMasterConfirm by remember { mutableStateOf(false) }
  var showEnableAppLockWarning by remember { mutableStateOf(false) }
  var showEnableScheduleLockWarning by remember { mutableStateOf(false) }
  var showConfigurePasswordDialog by remember { mutableStateOf(false) }
  var isAddingSlotDialog by remember { mutableStateOf(false) }
  var editingSlot by remember { mutableStateOf<AccountabilityPasswordSlotSummary?>(null) }
  var configureError by remember { mutableStateOf<String?>(null) }
  var isSavingPassword by remember { mutableStateOf(false) }
  var removingSlot by remember { mutableStateOf<AccountabilityPasswordSlotSummary?>(null) }
  var removeError by remember { mutableStateOf<String?>(null) }
  var isRemovingPassword by remember { mutableStateOf(false) }
  var showVerifyDisableMultiDialog by remember { mutableStateOf(false) }
  var disableMultiError by remember { mutableStateOf<String?>(null) }
  var isDisablingMulti by remember { mutableStateOf(false) }
  var showDisclosuresDialog by remember { mutableStateOf(false) }
  var showFeaturesHelpDialog by remember { mutableStateOf(false) }

  // Partner NFC & QR Binding UI state
  var showBindNfcDialog by remember { mutableStateOf(false) }
  var capturedNfcUid by remember { mutableStateOf<String?>(null) }
  var showVerifyNfcBindPwd by remember { mutableStateOf(false) }
  var pendingNfcBindActionIsUnbind by remember { mutableStateOf(false) }
  var partnerAuthError by remember { mutableStateOf<String?>(null) }
  var isPartnerBusy by remember { mutableStateOf(false) }
  var showVerifyQrAction by remember { mutableStateOf<String?>(null) } // "generate" | "revoke"
  var generatedQrToken by remember { mutableStateOf<String?>(null) }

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
        "partner_nfc_qr" -> 5 to 0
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
              text = "Separate password, partner NFC/QR keys & cooldowns.",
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
                    "Full app lock is active. Opening Allagí and all of Advanced Settings require your Accountability Password or partner key. Re-locks immediately when you exit."
                  isActive && isScheduleLockOn ->
                    "Per-schedule lock is active. Advanced Settings stays open, while this page, Device Setup, backup imports, and bypassable settings require your password or partner key."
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
                    when {
                      !hasAccPassword -> "Step 1: Set Accountability Password"
                      multiEnabled ->
                        "Accountability Passwords (${slots.size}/$MAX_ACCOUNTABILITY_PASSWORDS)"
                      else -> "Accountability Password Set"
                    },
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text =
                    when {
                      hasAccPassword && multiEnabled ->
                        "All ${slots.size} named passwords work interchangeably for unlocks. Editing or deleting a specific password always requires that password's original code."
                      hasAccPassword && !enabled ->
                        "Saved as \"${preferences.accountabilityPasswordPrimaryLabel}\" while Accountability Lock is off. Changing or removing it still requires entering its original password."
                      hasAccPassword ->
                        "Named \"${preferences.accountabilityPasswordPrimaryLabel}\". Separate from your Deactivation Password and stored locally as a salted PBKDF2 hash."
                      !enabled ->
                        "You can set a named password now even while Accountability Lock is off. Modes, partner NFC/QR binding, and cooldown options below activate once turned on."
                      else ->
                        "Lock modes and partner binding below stay locked until you create a separate Accountability Password."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (hasAccPassword) {
              if (multiEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  slots.forEach { slot ->
                    Surface(
                      shape = RoundedCornerShape(12.dp),
                      color = MaterialTheme.colorScheme.surfaceContainerLow,
                      border =
                        BorderStroke(
                          1.dp,
                          MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        ),
                      modifier = Modifier.fillMaxWidth().testTag("acc_slot_card_${slot.slotIndex}"),
                    ) {
                      Row(
                        modifier =
                          Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                          ) {
                            Text(
                              text = slot.label,
                              style = MaterialTheme.typography.titleSmall,
                              fontWeight = FontWeight.SemiBold,
                            )
                            StatusPill(
                              text = if (slot.slotIndex == 1) "PRIMARY" else "#${slot.slotIndex}",
                              containerColor = MaterialTheme.colorScheme.primaryContainer,
                              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                          }
                          Text(
                            text = "Edit or remove requires this slot's original password.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                        IconButton(
                          onClick = {
                            configureError = null
                            isAddingSlotDialog = false
                            editingSlot = slot
                            showConfigurePasswordDialog = true
                          },
                          modifier = Modifier.testTag("edit_acc_slot_${slot.slotIndex}_button"),
                        ) {
                          Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit ${slot.label}",
                            tint = MaterialTheme.colorScheme.primary,
                          )
                        }
                        IconButton(
                          onClick = {
                            removeError = null
                            removingSlot = slot
                          },
                          modifier = Modifier.testTag("delete_acc_slot_${slot.slotIndex}_button"),
                        ) {
                          Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove ${slot.label}",
                            tint = MaterialTheme.colorScheme.error,
                          )
                        }
                      }
                    }
                  }

                  if (slots.size < MAX_ACCOUNTABILITY_PASSWORDS) {
                    OutlinedButton(
                      onClick = {
                        configureError = null
                        editingSlot = null
                        isAddingSlotDialog = true
                        showConfigurePasswordDialog = true
                      },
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
                          "Add Partner Password (${slots.size}/$MAX_ACCOUNTABILITY_PASSWORDS)"
                      )
                    }
                  }
                }
              } else {
                val primarySlot =
                  slots.firstOrNull()
                    ?: AccountabilityPasswordSlotSummary(
                      slotIndex = 1,
                      label = preferences.accountabilityPasswordPrimaryLabel,
                      isSet = true,
                    )
                AdaptiveButtonRow(
                  first = { btnMod ->
                    OutlinedButton(
                      onClick = {
                        configureError = null
                        isAddingSlotDialog = false
                        editingSlot = primarySlot
                        showConfigurePasswordDialog = true
                      },
                      shape = RoundedCornerShape(12.dp),
                      modifier = btnMod.testTag("change_accountability_password_button"),
                    ) {
                      SingleLineFitText(text = "Edit / Rename")
                    }
                  },
                  second = { btnMod ->
                    OutlinedButton(
                      onClick = {
                        removeError = null
                        removingSlot = primarySlot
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
                SingleLineFitText(text = "Set Accountability Password")
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsToggleRow(
              title = "Multiple Accountability Passwords (Up to 5)",
              subtitle =
                if (multiEnabled) {
                  "On — add up to $MAX_ACCOUNTABILITY_PASSWORDS differently named passwords for multiple accountability partners."
                } else {
                  "Off by default. Turn on to allow up to $MAX_ACCOUNTABILITY_PASSWORDS distinct accountability partner passwords."
                },
              checked = multiEnabled,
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
                          "On by default. While App Accountability Lock is active, your regular Deactivation Password is temporarily paused (not erased) and the Accountability Password or partner key is required instead.",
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
                    "Adds a per-schedule Accountability Lock switch. Keeps Advanced Settings accessible for safe options while requiring your password or partner key anytime for tagged schedules, linked lists, Device Setup, and bypassable settings.",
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
                          "On by default. While a protected schedule is running, your regular Deactivation Password will not stop it — the Accountability Password or partner key is required instead.",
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

      // 5. Partner NFC Chip & QR Code Binding
      item(key = "partner_nfc_qr", contentType = "partner_nfc_qr_card") {
        val isHighlighted = highlightedId == "partner_nfc_qr"
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              if (isHighlighted) 2.dp else 1.dp,
              if (isHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            ),
          modifier = Modifier.fillMaxWidth().testTag("partner_nfc_qr_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp).alpha(if (hasAccPassword) 1f else 0.55f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Nfc,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Partner NFC Chip & QR Key Binding",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Text(
              text =
                "Bind an NFC chip or printable QR code to your Accountability Password so a parent or accountability partner can authorize unlocks instantly by tapping the chip or showing the QR key instead of typing.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Partner NFC Binding row
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text =
                        if (preferences.hasAccountabilityNfcTag) "Partner NFC Chip Bound"
                        else "Bind Partner NFC Chip",
                      style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                      text =
                        when {
                          !hasAccPassword -> "Set an Accountability Password first."
                          !hasNfcHardware -> "NFC hardware not detected on this device."
                          !isNfcEnabled -> "Turn on NFC in Android system settings to scan a chip."
                          preferences.hasAccountabilityNfcTag ->
                            "Only a salted hash of your partner's NFC tag UID is stored."
                          else -> "Tap any NFC tag or keycard to bind it to your accountability lock."
                        },
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  StatusPill(
                    text = if (preferences.hasAccountabilityNfcTag) "BOUND" else "UNSET",
                    containerColor =
                      if (preferences.hasAccountabilityNfcTag) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor =
                      if (preferences.hasAccountabilityNfcTag) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                if (preferences.hasAccountabilityNfcTag) {
                  AdaptiveButtonRow(
                    first = { btnMod ->
                      OutlinedButton(
                        onClick = {
                          capturedNfcUid = null
                          partnerAuthError = null
                          showBindNfcDialog = true
                        },
                        enabled = hasAccPassword && hasNfcHardware,
                        shape = RoundedCornerShape(10.dp),
                        modifier = btnMod.testTag("replace_partner_nfc_button"),
                      ) {
                        SingleLineFitText("Replace Chip")
                      }
                    },
                    second = { btnMod ->
                      OutlinedButton(
                        onClick = {
                          partnerAuthError = null
                          pendingNfcBindActionIsUnbind = true
                          showVerifyNfcBindPwd = true
                        },
                        enabled = hasAccPassword,
                        colors =
                          ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                          ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = btnMod.testTag("unbind_partner_nfc_button"),
                      ) {
                        SingleLineFitText("Unbind Chip")
                      }
                    },
                  )
                } else {
                  OutlinedButton(
                    onClick = {
                      capturedNfcUid = null
                      partnerAuthError = null
                      showBindNfcDialog = true
                    },
                    enabled = hasAccPassword && hasNfcHardware,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("bind_partner_nfc_button"),
                  ) {
                    Icon(Icons.Filled.Nfc, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    SingleLineFitText("Bind NFC Chip")
                  }
                }
              }
            }

            // Partner QR Key row
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text =
                        if (preferences.hasAccountabilityQrCode) "Partner QR Key Active"
                        else "Bind Partner QR Key",
                      style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                      text =
                        if (preferences.hasAccountabilityQrCode) {
                          "Share or print the generated QR image for your partner. Regenerating replaces the old QR key immediately."
                        } else {
                          "Generates a unique encrypted QR key that your partner can hold on their phone or print out."
                        },
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  StatusPill(
                    text = if (preferences.hasAccountabilityQrCode) "ACTIVE" else "UNSET",
                    containerColor =
                      if (preferences.hasAccountabilityQrCode) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor =
                      if (preferences.hasAccountabilityQrCode) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                if (preferences.hasAccountabilityQrCode) {
                  AdaptiveButtonRow(
                    first = { btnMod ->
                      OutlinedButton(
                        onClick = {
                          partnerAuthError = null
                          showVerifyQrAction = "generate"
                        },
                        enabled = hasAccPassword,
                        shape = RoundedCornerShape(10.dp),
                        modifier = btnMod.testTag("regenerate_partner_qr_button"),
                      ) {
                        SingleLineFitText("New QR Key")
                      }
                    },
                    second = { btnMod ->
                      OutlinedButton(
                        onClick = {
                          partnerAuthError = null
                          showVerifyQrAction = "revoke"
                        },
                        enabled = hasAccPassword,
                        colors =
                          ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                          ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = btnMod.testTag("revoke_partner_qr_button"),
                      ) {
                        SingleLineFitText("Revoke QR")
                      }
                    },
                  )
                } else {
                  OutlinedButton(
                    onClick = {
                      partnerAuthError = null
                      showVerifyQrAction = "generate"
                    },
                    enabled = hasAccPassword,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("generate_partner_qr_button"),
                  ) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    SingleLineFitText("Generate Partner QR Key")
                  }
                }
              }
            }
          }
        }
      }

      // 6. Backup rules, Partner Trust Policy (#28) & full disclosures review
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
                "Exported JSON backups never include your Accountability Password, partner NFC/QR hashes, or accountability settings. Importing a backup requires your Accountability Password or partner key while active.",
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

  if (showBindNfcDialog) {
    DisposableEffect(Unit) {
      AccountabilityTokenCoordinator.registerCaptureConsumer()
      onDispose { AccountabilityTokenCoordinator.unregisterCaptureConsumer() }
    }
    LaunchedEffect(Unit) {
      AccountabilityTokenCoordinator.scannedNfcUid.collect { uid ->
        capturedNfcUid = uid
      }
    }
    AlertDialog(
      onDismissRequest = { showBindNfcDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.Nfc,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text("Tap Partner NFC Chip") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text =
              if (capturedNfcUid == null) {
                "Hold the partner's NFC tag, sticker, or keycard against the back of your phone."
              } else {
                "NFC chip detected (${capturedNfcUid?.take(4)}••••)! Confirm with your Accountability Password to bind it."
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showBindNfcDialog = false
            pendingNfcBindActionIsUnbind = false
            partnerAuthError = null
            showVerifyNfcBindPwd = true
          },
          enabled = !capturedNfcUid.isNullOrBlank(),
          modifier = Modifier.testTag("confirm_nfc_chip_captured_button"),
        ) {
          Text("Continue Binding")
        }
      },
      dismissButton = {
        TextButton(onClick = { showBindNfcDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showVerifyNfcBindPwd) {
    VerifyPasswordDialog(
      title =
        if (pendingNfcBindActionIsUnbind) "Unbind Partner NFC Chip" else "Bind Partner NFC Chip",
      subtitle =
        if (pendingNfcBindActionIsUnbind) {
          "Verify your Accountability Password to remove the bound NFC chip."
        } else {
          "Verify your Accountability Password to finish binding this NFC chip."
        },
      confirmLabel = if (pendingNfcBindActionIsUnbind) "Unbind" else "Bind Chip",
      isDestructive = pendingNfcBindActionIsUnbind,
      isAccountabilityPassword = true,
      errorMessage = partnerAuthError,
      isVerifying = isPartnerBusy,
      onDismiss = {
        showVerifyNfcBindPwd = false
        partnerAuthError = null
      },
      onConfirm = { candidate ->
        isPartnerBusy = true
        if (pendingNfcBindActionIsUnbind) {
          onUnbindNfcTag(candidate) { err ->
            isPartnerBusy = false
            if (err == null) {
              modifiedSettings = true
              showVerifyNfcBindPwd = false
            } else {
              partnerAuthError = err
            }
          }
        } else {
          onBindNfcTag(capturedNfcUid.orEmpty(), candidate) { err ->
            isPartnerBusy = false
            if (err == null) {
              modifiedSettings = true
              showVerifyNfcBindPwd = false
            } else {
              partnerAuthError = err
            }
          }
        }
      },
    )
  }

  val qrAction = showVerifyQrAction
  if (qrAction != null) {
    VerifyPasswordDialog(
      title = if (qrAction == "revoke") "Revoke Partner QR Key" else "Generate Partner QR Key",
      subtitle =
        if (qrAction == "revoke") {
          "Enter your Accountability Password to revoke the active partner QR key."
        } else {
          "Enter your Accountability Password to generate a printable/shareable partner QR key."
        },
      confirmLabel = if (qrAction == "revoke") "Revoke" else "Generate Key",
      isDestructive = qrAction == "revoke",
      isAccountabilityPassword = true,
      errorMessage = partnerAuthError,
      isVerifying = isPartnerBusy,
      onDismiss = {
        showVerifyQrAction = null
        partnerAuthError = null
      },
      onConfirm = { candidate ->
        isPartnerBusy = true
        if (qrAction == "revoke") {
          onRevokeQrToken(candidate) { err ->
            isPartnerBusy = false
            if (err == null) {
              modifiedSettings = true
              showVerifyQrAction = null
            } else {
              partnerAuthError = err
            }
          }
        } else {
          onGenerateQrToken(candidate) { err, rawToken ->
            isPartnerBusy = false
            if (err == null && rawToken != null) {
              modifiedSettings = true
              showVerifyQrAction = null
              generatedQrToken = rawToken
            } else {
              partnerAuthError = err ?: "Could not generate QR key."
            }
          }
        }
      },
    )
  }

  val activeQrPayload = generatedQrToken
  if (activeQrPayload != null) {
    AlertDialog(
      onDismissRequest = { generatedQrToken = null },
      icon = {
        Icon(
          imageVector = Icons.Filled.QrCode2,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text("Partner QR Key Ready") },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          QrCodePreviewBox(payload = activeQrPayload, size = 210.dp)
          Text(
            text =
              "Have your accountability partner photograph, scan, or save this QR PNG. Once closed, the plain key is not stored—only a secure hash remains.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            QrCodeCodec.shareQrBitmap(context, activeQrPayload, "Allagi Partner QR Key")
          },
          modifier = Modifier.testTag("share_partner_qr_button"),
        ) {
          Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(6.dp))
          Text("Share PNG")
        }
      },
      dismissButton = {
        TextButton(onClick = { generatedQrToken = null }) { Text("Done") }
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
          "This will stop gating Allagí, Advanced Settings, Device Setup, backup imports, and protected schedules. Your saved Accountability Password and bound partner NFC/QR stay stored unless removed. If your regular Deactivation Password was paused, it will resume automatically."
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
        "Once turned on, Allagí cannot be used without first verifying your Accountability Password or bound partner NFC/QR key.",
      bulletPoints =
        buildList {
          add(
            "Opening Allagí requires entering your Accountability Password (or tapping/scanning the bound partner NFC/QR key) before any screen can be viewed or changed."
          )
          add(
            "All of Advanced Settings and Device Setup require accountability verification and re-lock immediately on exit."
          )
          add(
            "Screen rotation will not force you to re-enter the password, and you can finish configuring settings during this visit."
          )
          if (preferences.pauseDeactivationPasswordForAppLock) {
            add(
              "Because \"Pause Deactivation Password\" is ON, your regular Deactivation Password will be temporarily paused (not deleted) and unlocking early requires the Accountability Password or partner key."
            )
          }
          if (switchingFromSchedule) {
            add(
              "Schedule Accountability Lock is currently ON and will be turned OFF automatically because the two modes are mutually exclusive."
            )
          }
        },
      checkboxLabel =
        "I have shared my password or partner NFC/QR key safely and understand Allagí will lock behind it.",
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
            "Any schedule you tag with Accountability Lock requires the Accountability Password or partner key to turn off, edit, or delete at any time — whether active or inactive."
          )
          add(
            "App lists linked to an enabled protected schedule (and changing the Default List if inherited) also require the Accountability Password or partner key anytime."
          )
          add(
            "Advanced Settings stays accessible for safe preferences, while this page, Device Setup, and bypassable settings require accountability verification anytime."
          )
          if (preferences.blockDeactivationPasswordForSchedules) {
            add(
              "While a protected schedule is active, your regular Deactivation Password will not stop it — the Accountability Password or partner key is required instead."
            )
          }
          if (switchingFromApp) {
            add(
              "App Accountability Lock is currently ON and will be turned OFF automatically because the two modes are mutually exclusive."
            )
          }
        },
      checkboxLabel =
        "I understand protected schedules, linked app lists, and bypassable settings cannot be weakened without my partner.",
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

  val activeRemovingSlot = removingSlot
  if (activeRemovingSlot != null) {
    VerifyPasswordDialog(
      title = "Remove \"${activeRemovingSlot.label}\"",
      subtitle =
        if (multiEnabled && slots.size > 1) {
          "Enter the original password that was set up for \"${activeRemovingSlot.label}\" to remove it. Other partner passwords cannot authorize removing this slot."
        } else {
          "Enter the original password that was set up for \"${activeRemovingSlot.label}\" to remove it. Removing your last password turns off App and Schedule Accountability Lock modes."
        },
      confirmLabel = "Remove Password",
      isDestructive = true,
      isAccountabilityPassword = true,
      errorMessage = removeError,
      isVerifying = isRemovingPassword,
      hasBoundNfc = false,
      hasBoundQr = false,
      onVerifyPartnerToken = null,
      onDismiss = {
        removingSlot = null
        removeError = null
      },
      onConfirm = { candidate ->
        isRemovingPassword = true
        onRemoveAccountabilityPasswordSlot(activeRemovingSlot.slotIndex, candidate) { err ->
          isRemovingPassword = false
          if (err == null) {
            modifiedSettings = true
            removingSlot = null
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
      title = "Turn Off Multiple Passwords?",
      subtitle =
        "Verify any active Accountability Password (or partner NFC/QR key) to turn off Multi-Password mode. Only \"${preferences.accountabilityPasswordPrimaryLabel}\" will remain active.",
      confirmLabel = "Turn Off",
      isDestructive = true,
      isAccountabilityPassword = true,
      errorMessage = disableMultiError,
      isVerifying = isDisablingMulti,
      hasBoundNfc = preferences.hasAccountabilityNfcTag,
      hasBoundQr = preferences.hasAccountabilityQrCode,
      onVerifyPartnerToken = onVerifyPartnerToken,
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

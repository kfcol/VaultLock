package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.AccountabilityTokenCoordinator

/**
 * Full-screen Accountability Password gate used for:
 * - App Accountability Lock (when opening Allagí)
 * - Advanced Settings screen (re-locks on exit)
 * - Device Setup screen (re-locks on exit)
 */
@Composable
fun AccountabilityPasswordGateScreen(
  title: String,
  subtitle: String,
  badgeText: String = "ACCOUNTABILITY LOCK",
  confirmLabel: String = "Unlock",
  showBackButton: Boolean,
  onBack: () -> Unit,
  onVerifyPassword: (candidate: String, onResult: (String?) -> Unit) -> Unit,
  onUnlocked: () -> Unit,
  hasBoundNfc: Boolean = false,
  hasBoundQr: Boolean = false,
  onVerifyPartnerToken: ((String, Boolean, (String?, String?) -> Unit) -> Unit)? = null,
  testTagPrefix: String = "accountability_gate",
  modifier: Modifier = Modifier,
) {
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }
  var showQrScanner by remember { mutableStateOf(false) }

  val partnerAuthEnabled = onVerifyPartnerToken != null && (hasBoundNfc || hasBoundQr)

  if (partnerAuthEnabled && hasBoundNfc) {
    DisposableEffect(Unit) {
      AccountabilityTokenCoordinator.registerCaptureConsumer()
      onDispose { AccountabilityTokenCoordinator.unregisterCaptureConsumer() }
    }
    LaunchedEffect(Unit) {
      AccountabilityTokenCoordinator.scannedNfcUid.collect { uid ->
        if (!isVerifying) {
          isVerifying = true
          errorMessage = null
          onVerifyPartnerToken?.invoke(uid, true) { err, _ ->
            isVerifying = false
            if (err == null) {
              password = ""
              onUnlocked()
            } else {
              errorMessage = err
            }
          }
        }
      }
    }
  }

  BackHandler(enabled = true) {
    if (!isVerifying) onBack()
  }

  val submit = {
    if (!isVerifying && password.isNotEmpty()) {
      isVerifying = true
      errorMessage = null
      onVerifyPassword(password) { err ->
        isVerifying = false
        if (err == null) {
          password = ""
          onUnlocked()
        } else {
          errorMessage = err
        }
      }
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = modifier.fillMaxSize().testTag("${testTagPrefix}_screen"),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      if (showBackButton) {
        IconButton(
          onClick = { if (!isVerifying) onBack() },
          modifier =
            Modifier.align(Alignment.TopStart)
              .padding(horizontal = 12.dp, vertical = 12.dp)
              .testTag("${testTagPrefix}_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
          )
        }
      }

      Column(
        modifier =
          Modifier.align(Alignment.Center)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(72.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.errorContainer),
        ) {
          Icon(
            imageVector = Icons.Filled.AdminPanelSettings,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.size(36.dp),
          )
        }

        StatusPill(
          text = badgeText,
          containerColor = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
          dotColor = MaterialTheme.colorScheme.error,
        )

        Text(
          text = title,
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          color = MaterialTheme.colorScheme.onBackground,
        )

        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          textAlign = TextAlign.Center,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            OutlinedTextField(
              value = password,
              onValueChange = {
                password = it
                errorMessage = null
              },
              label = { Text("Accountability Password") },
              singleLine = true,
              isError = errorMessage != null,
              visualTransformation =
                if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Done,
                ),
              keyboardActions = KeyboardActions(onDone = { submit() }),
              trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                  Icon(
                    imageVector =
                      if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (showPassword) "Hide password" else "Show password",
                  )
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("${testTagPrefix}_password_input"),
            )

            if (errorMessage != null) {
              Text(
                text = errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("${testTagPrefix}_error"),
              )
            }

            Button(
              onClick = submit,
              enabled = !isVerifying && password.isNotEmpty(),
              shape = RoundedCornerShape(12.dp),
              modifier =
                Modifier.fillMaxWidth().height(48.dp).testTag("${testTagPrefix}_unlock_button"),
            ) {
              Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text(if (isVerifying) "Verifying..." else confirmLabel)
            }

            if (partnerAuthEnabled) {
              if (hasBoundNfc) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Nfc,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.secondary,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = "Tap partner's bound NFC chip to unlock without typing",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  }
                }
              }
              if (hasBoundQr) {
                OutlinedButton(
                  onClick = { showQrScanner = true },
                  enabled = !isVerifying,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().testTag("${testTagPrefix}_scan_qr_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(Modifier.size(8.dp))
                  Text("Scan Partner QR Key")
                }
              }
            }
          }
        }

        Text(
          text =
            "Your regular Deactivation Password will not open this lock. There is no recovery code — only use Accountability Mode with a trusted friend or partner.",
          style = MaterialTheme.typography.labelSmall,
          textAlign = TextAlign.Center,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }

  if (showQrScanner && onVerifyPartnerToken != null) {
    QrScannerDialog(
      title = "Scan Partner QR Key",
      subtitle = "Scan or pick your accountability partner's QR key to unlock.",
      onDismiss = { showQrScanner = false },
      onScanned = { raw ->
        showQrScanner = false
        isVerifying = true
        errorMessage = null
        onVerifyPartnerToken(raw, false) { err, _ ->
          isVerifying = false
          if (err == null) {
            password = ""
            onUnlocked()
          } else {
            errorMessage = err
          }
        }
      },
    )
  }
}

/**
 * Full disclosure & checkbox acknowledgment warning dialog shown before enabling Accountability
 * Lock, App Accountability Lock, Schedule Accountability Lock, or a per-schedule tag.
 */
@Composable
fun AccountabilityWarningDialog(
  title: String,
  intro: String,
  bulletPoints: List<String>,
  checkboxLabel: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
  testTagPrefix: String = "accountability_warning",
) {
  var acknowledged by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.Warning,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
      )
    },
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = intro,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            bulletPoints.forEach { bullet ->
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Text(
                  text = "•",
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.error,
                )
                Text(
                  text = bullet,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }

        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable { acknowledged = !acknowledged }
              .padding(vertical = 4.dp, horizontal = 2.dp)
              .testTag("${testTagPrefix}_checkbox_row"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Checkbox(
            checked = acknowledged,
            onCheckedChange = { acknowledged = it },
            modifier = Modifier.testTag("${testTagPrefix}_checkbox"),
          )
          Text(
            text = checkboxLabel,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = acknowledged,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        modifier = Modifier.testTag("${testTagPrefix}_confirm_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("${testTagPrefix}_cancel_button"),
      ) {
        Text("Cancel")
      }
    },
  )
}

/**
 * Dialog for creating, adding, or editing a named Accountability Password slot (up to 5 distinct
 * partner passwords). Editing an existing slot strictly requires that slot's original password.
 */
@Composable
fun ConfigureAccountabilityPasswordDialog(
  hasExistingPassword: Boolean,
  hasDeactivationPassword: Boolean,
  externalError: String?,
  isSaving: Boolean,
  onCheckMatchesDeactivation: (String, (Boolean) -> Unit) -> Unit,
  onDismiss: () -> Unit,
  onSubmit: (currentPassword: String, newPassword: String) -> Unit = { _, _ -> },
  initialLabel: String = "Primary",
  editingSlotIndex: Int? = null,
  isAddingSlot: Boolean = false,
  requiresAuthorizingPassword: Boolean = false,
  slotNumberForDisplay: Int = 1,
  maxSlots: Int = com.example.domain.MAX_ACCOUNTABILITY_PASSWORDS,
  onCheckDuplicatePassword: ((candidate: String, excludingSlotIndex: Int?, (String?) -> Unit) -> Unit)? = null,
  onSubmitNamed:
    ((currentOrAuthPassword: String, label: String, newPassword: String) -> Unit)? =
    null,
) {
  val isEditingExisting = !isAddingSlot && hasExistingPassword
  var label by remember(initialLabel, isAddingSlot, editingSlotIndex) {
    mutableStateOf(
      when {
        isAddingSlot && initialLabel.isBlank() -> "Partner $slotNumberForDisplay"
        initialLabel.isBlank() -> "Primary"
        else -> initialLabel
      }
    )
  }
  var currentPassword by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var showPasswords by remember { mutableStateOf(false) }
  var localError by remember { mutableStateOf<String?>(null) }
  var sameAsDeactivationWarningConfirmed by remember { mutableStateOf(false) }
  var matchesDeactivation by remember { mutableStateOf(false) }

  val cleanLabel = label.trim()
  val isRenameOnly = isEditingExisting && newPassword.isEmpty() && confirmPassword.isEmpty()
  val displayedError = externalError ?: localError
  val meetsMinLength = isRenameOnly || newPassword.length >= 4
  val passwordsMatch = newPassword == confirmPassword
  val needsCurrentOrAuth =
    isEditingExisting || (isAddingSlot && requiresAuthorizingPassword)
  val hasCurrentIfNeeded = !needsCurrentOrAuth || currentPassword.isNotEmpty()
  val hasValidLabel = cleanLabel.isNotEmpty()
  val canSave = !isSaving && hasValidLabel && hasCurrentIfNeeded && meetsMinLength && passwordsMatch
  val inlineHint =
    when {
      displayedError != null -> null
      !hasValidLabel -> "Enter a name so you can identify this partner password."
      isEditingExisting && isRenameOnly ->
        "Leave new password blank to rename only, or enter a new password (min 4 chars)."
      newPassword.isNotEmpty() && !meetsMinLength -> "At least 4 characters required."
      confirmPassword.isNotEmpty() && !passwordsMatch -> "Passwords do not match yet."
      else -> null
    }

  val dispatchSave = {
    if (onSubmitNamed != null) {
      onSubmitNamed(currentPassword, cleanLabel, newPassword)
    } else {
      onSubmit(currentPassword, newPassword)
    }
  }

  val continueAfterDuplicateCheck = {
    if (!isRenameOnly && hasDeactivationPassword && !sameAsDeactivationWarningConfirmed) {
      localError = null
      onCheckMatchesDeactivation(newPassword) { isSame ->
        if (isSame) {
          matchesDeactivation = true
          sameAsDeactivationWarningConfirmed = true
        } else {
          dispatchSave()
        }
      }
    } else {
      localError = null
      dispatchSave()
    }
  }

  val attemptSave = {
    when {
      cleanLabel.isEmpty() -> {
        localError = "Give this accountability password a name."
      }
      isEditingExisting && currentPassword.isEmpty() -> {
        localError = "Enter the original password set up for \"$cleanLabel\"."
      }
      isAddingSlot && requiresAuthorizingPassword && currentPassword.isEmpty() -> {
        localError = "Enter an active Accountability Password to authorize adding a partner."
      }
      !isRenameOnly && newPassword.length < 4 -> {
        localError = "Accountability password must be at least 4 characters."
      }
      !isRenameOnly && newPassword != confirmPassword -> {
        localError = "New passwords do not match."
      }
      !isRenameOnly && onCheckDuplicatePassword != null -> {
        localError = null
        val excludeIdx = if (isEditingExisting) (editingSlotIndex ?: 1) else null
        onCheckDuplicatePassword(newPassword, excludeIdx) { dupLabel ->
          if (dupLabel != null) {
            localError =
              "This password matches \"$dupLabel\". Each accountability password must be different."
          } else {
            continueAfterDuplicateCheck()
          }
        }
      }
      else -> continueAfterDuplicateCheck()
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    icon = {
      Icon(
        imageVector = Icons.Filled.Shield,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
      )
    },
    title = {
      Text(
        text =
          when {
            isAddingSlot -> "Add Partner Password ($slotNumberForDisplay/$maxSlots)"
            isEditingExisting -> "Edit \"${initialLabel.ifBlank { "Password" }}\""
            else -> "Set Accountability Password"
          },
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text =
            when {
              isAddingSlot ->
                "Give this partner password a clear name and unique password. All active accountability passwords work interchangeably for locks, and editing or removing this slot later will require its own original password."
              isEditingExisting ->
                "Editing or deleting this password strictly requires the original password that was set up for this slot."
              else ->
                "Give this password a name so you know whose it is. Stored as a one-way salted PBKDF2 hash — never saved in plain text or exported in backups."
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
          value = label,
          onValueChange = {
            if (it.length <= 36) label = it
            localError = null
          },
          label = { Text("Password / Partner Name (Required)") },
          placeholder = { Text("e.g. Mom, Alex, Partner 2") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          modifier = Modifier.fillMaxWidth().testTag("acc_password_label_input"),
        )

        if (needsCurrentOrAuth) {
          OutlinedTextField(
            value = currentPassword,
            onValueChange = {
              currentPassword = it
              localError = null
            },
            label = {
              Text(
                if (isAddingSlot) "Authorize With Any Active Password"
                else "Original Password for \"${initialLabel.ifBlank { "This Slot" }}\""
              )
            },
            singleLine = true,
            visualTransformation =
              if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions =
              KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().testTag("acc_current_password_input"),
          )
        }

        OutlinedTextField(
          value = newPassword,
          onValueChange = {
            newPassword = it
            localError = null
            matchesDeactivation = false
            sameAsDeactivationWarningConfirmed = false
          },
          label = {
            Text(
              if (isEditingExisting) "New Password (optional to rename only)"
              else "New Password (min 4 chars)"
            )
          },
          singleLine = true,
          visualTransformation =
            if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
          trailingIcon = {
            IconButton(onClick = { showPasswords = !showPasswords }) {
              Icon(
                imageVector =
                  if (showPasswords) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = if (showPasswords) "Hide passwords" else "Show passwords",
              )
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("acc_new_password_input"),
        )

        OutlinedTextField(
          value = confirmPassword,
          onValueChange = {
            confirmPassword = it
            localError = null
          },
          label = {
            Text(
              if (isEditingExisting) "Confirm New Password"
              else "Confirm Password"
            )
          },
          singleLine = true,
          visualTransformation =
            if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { if (canSave) attemptSave() }),
          isError = confirmPassword.isNotEmpty() && !passwordsMatch,
          modifier = Modifier.fillMaxWidth().testTag("acc_confirm_password_input"),
        )

        if (matchesDeactivation) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text =
                "Heads up: this matches your regular Deactivation Password. For stronger accountability, choose a different password — or tap Save Anyway to keep it.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        if (inlineHint != null) {
          Text(
            text = inlineHint,
            style = MaterialTheme.typography.bodySmall,
            color =
              if (confirmPassword.isNotEmpty() && !passwordsMatch) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("acc_configure_password_hint"),
          )
        }

        if (displayedError != null) {
          Text(
            text = displayedError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("acc_configure_password_error"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = attemptSave,
        enabled = canSave,
        modifier = Modifier.testTag("acc_save_password_button"),
      ) {
        Text(
          when {
            isSaving -> "Saving..."
            matchesDeactivation -> "Save Anyway"
            isAddingSlot -> "Add Password"
            isEditingExisting -> "Save Changes"
            else -> "Save Password"
          }
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
    },
  )
}

/**
 * Concise, scannable help dialog explaining what Accountability Lock's features do.
 * Opened from the `?` button on the Accountability Lock tile and page header.
 */
@Composable
fun AccountabilityFeaturesHelpDialog(
  onDismiss: () -> Unit,
) {
  val items =
    remember {
      listOf(
        "App Lock" to
          "Locks the entire Allagí app and all Advanced Settings behind your Accountability Password.",
        "Schedule Lock" to
          "Protects only the schedules you tag (plus their linked lists and bypassable toggles), leaving safe settings open.",
        "Separate Password" to
          "Independent from your regular Deactivation Password, which you can optionally pause or override.",
        "Repeating Cooldowns" to
          "Slows wrong guesses using presets or custom typed delays (up to 24h) that repeat at your cap instead of growing forever.",
        "Clean Backups" to
          "Your Accountability Password and settings are never exported into JSON backup files.",
      )
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.AdminPanelSettings,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text("How Accountability Lock Works") },
    text = {
      Column(
        modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text =
            "Designed for a separate password (such as one kept by a friend or partner) when you want stricter locks. Choose one mode at a time:",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        items.forEach { (heading, summary) ->
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = heading,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = summary,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("accountability_help_close_button"),
      ) {
        Text("Got It")
      }
    },
  )
}


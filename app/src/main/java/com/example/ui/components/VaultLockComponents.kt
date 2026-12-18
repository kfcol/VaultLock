package com.example.ui.components

import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.FilterChip
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.CardTagColorOption
import com.example.data.CardTagIconOption
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.core.graphics.drawable.toBitmap
import com.example.domain.AccountabilityTokenCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Single-line auto-fitting text that prevents wrapping or awkward truncation on narrow
 * displays (320–360dp) and enlarged system font sizes by scaling down cleanly to [minFontSizeRatio].
 */
@Composable
fun SingleLineFitText(
  text: String,
  modifier: Modifier = Modifier,
  style: TextStyle = LocalTextStyle.current,
  color: Color = Color.Unspecified,
  fontWeight: FontWeight? = null,
  textAlign: TextAlign? = null,
  minFontSizeRatio: Float = 0.58f,
) {
  val baseFontSize =
    if (style.fontSize.isSpecified) style.fontSize else MaterialTheme.typography.labelLarge.fontSize
  var multiplier by remember(baseFontSize, fontWeight) { mutableFloatStateOf(1f) }
  var lastTextLength by remember(baseFontSize, fontWeight) { mutableIntStateOf(text.length) }
  if (multiplier < 1f && text.length + 2 < lastTextLength) {
    multiplier = 1f
  }
  lastTextLength = text.length

  val resolvedStyle =
    remember(style, baseFontSize, fontWeight, multiplier) {
      style.copy(
        fontSize = baseFontSize * multiplier,
        fontWeight = fontWeight ?: style.fontWeight,
      )
    }

  Text(
    text = text,
    style = resolvedStyle,
    color = color,
    textAlign = textAlign,
    maxLines = 1,
    softWrap = false,
    overflow = TextOverflow.Ellipsis,
    onTextLayout = { result ->
      if (result.didOverflowWidth && multiplier > minFontSizeRatio && result.size.width > 0) {
        val scaledIntrinsic = result.multiParagraph.maxIntrinsicWidth
        val unscaledIntrinsic =
          if (multiplier > 0.1f) scaledIntrinsic / multiplier else scaledIntrinsic
        val nextMultiplier =
          if (unscaledIntrinsic > result.size.width) {
            ((result.size.width.toFloat() / unscaledIntrinsic) * 0.97f).coerceIn(
              minFontSizeRatio,
              1f,
            )
          } else {
            minFontSizeRatio
          }
        if (nextMultiplier < multiplier - 0.01f) {
          multiplier = nextMultiplier
        } else if (multiplier > minFontSizeRatio) {
          multiplier = minFontSizeRatio
        }
      }
    },
    modifier = modifier,
  )
}

/**
 * Places two actions side by side when horizontal space allows, or stacks them cleanly
 * on narrow phones (< 350.dp) so button labels never wrap awkwardly.
 */
@Composable
fun AdaptiveButtonRow(
  modifier: Modifier = Modifier,
  horizontalSpacing: Dp = 10.dp,
  verticalSpacing: Dp = 8.dp,
  stackBreakpoint: Dp = 330.dp,
  first: @Composable (Modifier) -> Unit,
  second: @Composable (Modifier) -> Unit,
) {
  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    if (maxWidth < stackBreakpoint) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
      ) {
        first(Modifier.fillMaxWidth())
        second(Modifier.fillMaxWidth())
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        first(Modifier.weight(1f))
        second(Modifier.weight(1f))
      }
    }
  }
}

private object AppIconCache {
  private val cache = LruCache<String, ImageBitmap>(250)
  val decodeSemaphore = Semaphore(permits = 4)

  fun get(packageName: String): ImageBitmap? = synchronized(cache) { cache.get(packageName) }

  fun put(packageName: String, bitmap: ImageBitmap) {
    synchronized(cache) { cache.put(packageName, bitmap) }
  }
}

@Composable
fun AppIconThumbnail(
  packageName: String,
  contentDescription: String?,
  modifier: Modifier = Modifier,
  size: Dp = 42.dp,
) {
  val context = LocalContext.current
  var bitmap by remember(packageName) { mutableStateOf(AppIconCache.get(packageName)) }

  LaunchedEffect(packageName) {
    if (bitmap == null) {
      val loaded =
        AppIconCache.decodeSemaphore.withPermit {
          AppIconCache.get(packageName)
            ?: withContext(Dispatchers.IO) {
              runCatching {
                  context.packageManager
                    .getApplicationIcon(packageName)
                    .toBitmap(96, 96)
                    .asImageBitmap()
                }
                .getOrNull()
            }
        }
      if (loaded != null) {
        AppIconCache.put(packageName, loaded)
        bitmap = loaded
      }
    }
  }

  val currentBitmap = bitmap
  if (currentBitmap != null) {
    Image(
      bitmap = currentBitmap,
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      modifier = modifier.size(size).clip(RoundedCornerShape(12.dp)),
    )
  } else {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        modifier
          .size(size)
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      Icon(
        imageVector = Icons.Filled.Apps,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(size * 0.55f),
      )
    }
  }
}

@Composable
fun StatusPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
  dotColor: Color? = null,
) {
  Surface(
    color = containerColor,
    contentColor = contentColor,
    shape = RoundedCornerShape(50),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      if (dotColor != null) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
      }
      SingleLineFitText(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@Composable
fun BackToTopButton(
  visible: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f, animationSpec = tween(180)),
    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.85f, animationSpec = tween(150)),
    modifier = modifier,
  ) {
    IconButton(
      onClick = onClick,
      modifier = Modifier.size(48.dp).testTag("back_to_top_button"),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
        tonalElevation = 2.dp,
        shadowElevation = 3.dp,
        modifier = Modifier.size(36.dp),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Icon(
            imageVector = Icons.Filled.ArrowUpward,
            contentDescription = "Back to top",
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
fun HoldToActionButton(
  idleText: String,
  holdingText: String,
  holdDurationMillis: Long = 2400L,
  onCompleted: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isPressed by remember { mutableStateOf(false) }
  var rawProgress by remember { mutableFloatStateOf(0f) }
  val animatedProgress by animateFloatAsState(targetValue = rawProgress, label = "hold_progress")

  LaunchedEffect(isPressed) {
    if (isPressed) {
      val stepMs = 40L
      val steps = (holdDurationMillis / stepMs).coerceAtLeast(1)
      for (i in 1..steps) {
        if (!isPressed) break
        rawProgress = i.toFloat() / steps.toFloat()
        delay(stepMs)
      }
      if (isPressed) {
        rawProgress = 0f
        isPressed = false
        onCompleted()
      }
    } else {
      rawProgress = 0f
    }
  }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier =
      modifier
        .fillMaxWidth()
        .height(54.dp)
        .clip(RoundedCornerShape(16.dp))
        .pointerInput(Unit) {
          detectTapGestures(
            onPress = {
              isPressed = true
              tryAwaitRelease()
              isPressed = false
            }
          )
        },
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier =
          Modifier.fillMaxHeight()
            .fillMaxWidth(animatedProgress)
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.28f))
      )
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 16.dp),
      ) {
        SingleLineFitText(
          text = if (isPressed) holdingText else idleText,
          style = MaterialTheme.typography.labelLarge,
          color =
            if (isPressed) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun VerifyPasswordDialog(
  title: String,
  subtitle: String,
  confirmLabel: String = "Confirm",
  isDestructive: Boolean = false,
  isAccountabilityPassword: Boolean = false,
  passwordLabel: String =
    if (isAccountabilityPassword) "Accountability Password" else "Deactivation Password",
  errorMessage: String?,
  isVerifying: Boolean = false,
  hasBoundNfc: Boolean = false,
  hasBoundQr: Boolean = false,
  onVerifyPartnerToken: ((String, Boolean, (String?, String?) -> Unit) -> Unit)? = null,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var showQrScanner by remember { mutableStateOf(false) }
  var partnerTokenError by remember { mutableStateOf<String?>(null) }
  var partnerVerifying by remember { mutableStateOf(false) }

  val partnerAuthEnabled =
    isAccountabilityPassword && onVerifyPartnerToken != null && (hasBoundNfc || hasBoundQr)

  if (partnerAuthEnabled && hasBoundNfc) {
    DisposableEffect(Unit) {
      AccountabilityTokenCoordinator.registerCaptureConsumer()
      onDispose { AccountabilityTokenCoordinator.unregisterCaptureConsumer() }
    }
    LaunchedEffect(Unit) {
      AccountabilityTokenCoordinator.scannedNfcUid.collect { uid ->
        if (!partnerVerifying && !isVerifying) {
          partnerVerifying = true
          partnerTokenError = null
          onVerifyPartnerToken?.invoke(uid, true) { err, verifiedToken ->
            partnerVerifying = false
            if (err == null && verifiedToken != null) {
              onConfirm(verifiedToken)
            } else {
              partnerTokenError = err ?: "Unrecognized NFC chip."
            }
          }
        }
      }
    }
  }

  val combinedError = errorMessage ?: partnerTokenError
  val busy = isVerifying || partnerVerifying

  AlertDialog(
    onDismissRequest = { if (!busy) onDismiss() },
    icon = {
      Icon(
        imageVector = Icons.Filled.Lock,
        contentDescription = null,
        tint =
          when {
            isDestructive || isAccountabilityPassword -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.primary
          },
      )
    },
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isAccountabilityPassword) {
          StatusPill(
            text = "ACCOUNTABILITY LOCK",
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            dotColor = MaterialTheme.colorScheme.error,
          )
        }
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = password,
          onValueChange = {
            password = it
            partnerTokenError = null
          },
          label = { Text(passwordLabel) },
          singleLine = true,
          isError = combinedError != null,
          visualTransformation =
            if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions =
            KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Done,
            ),
          keyboardActions =
            KeyboardActions(
              onDone = {
                if (!busy && password.isNotEmpty()) {
                  onConfirm(password)
                }
              }
            ),
          trailingIcon = {
            IconButton(onClick = { showPassword = !showPassword }) {
              Icon(
                imageVector =
                  if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = if (showPassword) "Hide password" else "Show password",
              )
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("verify_password_input"),
        )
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
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Nfc,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text =
                    if (partnerVerifying) "Verifying partner NFC chip..."
                    else "Tap your partner's bound NFC chip to unlock",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
          }
          if (hasBoundQr) {
            OutlinedButton(
              onClick = { showQrScanner = true },
              enabled = !busy,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().testTag("verify_scan_partner_qr_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.QrCodeScanner,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
              Text("Scan Partner QR Key")
            }
          }
        }
        if (combinedError != null) {
          Text(
            text = combinedError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("verify_password_error"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(password) },
        enabled = !busy && password.isNotEmpty(),
        colors =
          if (isDestructive) {
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            )
          } else {
            ButtonDefaults.buttonColors()
          },
        modifier = Modifier.testTag("verify_password_confirm_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
    },
  )

  if (showQrScanner && onVerifyPartnerToken != null) {
    QrScannerDialog(
      title = "Scan Partner QR Key",
      subtitle = "Scan or pick your accountability partner's bound QR key.",
      onDismiss = { showQrScanner = false },
      onScanned = { raw ->
        showQrScanner = false
        partnerVerifying = true
        partnerTokenError = null
        onVerifyPartnerToken(raw, false) { err, verifiedToken ->
          partnerVerifying = false
          if (err == null && verifiedToken != null) {
            onConfirm(verifiedToken)
          } else {
            partnerTokenError = err ?: "Unrecognized partner QR key."
          }
        }
      },
    )
  }
}

@Composable
fun ConfigurePasswordDialog(
  hasExistingPassword: Boolean,
  externalError: String?,
  isSaving: Boolean = false,
  onDismiss: () -> Unit,
  onSubmit: (currentPassword: String, newPassword: String) -> Unit,
) {
  var currentPassword by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var showPasswords by remember { mutableStateOf(false) }
  var localError by remember { mutableStateOf<String?>(null) }

  val displayedError = externalError ?: localError

  val attemptSave = {
    when {
      hasExistingPassword && currentPassword.isEmpty() -> {
        localError = "Enter your current deactivation password."
      }
      newPassword.length < 4 -> {
        localError = "New password must be at least 4 characters."
      }
      newPassword != confirmPassword -> {
        localError = "New passwords do not match."
      }
      else -> {
        localError = null
        onSubmit(currentPassword, newPassword)
      }
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    icon = {
      Icon(
        imageVector = Icons.Filled.Lock,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = if (hasExistingPassword) "Change Deactivation Password" else "Set Deactivation Password",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            if (hasExistingPassword) {
              "Enter your current password and choose a new one. You cannot change it while any lock or schedule is active."
            } else {
              "This password lets you deactivate all locks and schedules from the notification drawer and protects active locks inside Allagí."
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (hasExistingPassword) {
          OutlinedTextField(
            value = currentPassword,
            onValueChange = {
              currentPassword = it
              localError = null
            },
            label = { Text("Current Password") },
            singleLine = true,
            visualTransformation =
              if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions =
              KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next,
              ),
            modifier = Modifier.fillMaxWidth().testTag("configure_current_password_input"),
          )
        }

        OutlinedTextField(
          value = newPassword,
          onValueChange = {
            newPassword = it
            localError = null
          },
          label = { Text("New Password (min 4 chars)") },
          singleLine = true,
          visualTransformation =
            if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions =
            KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Next,
            ),
          trailingIcon = {
            IconButton(onClick = { showPasswords = !showPasswords }) {
              Icon(
                imageVector =
                  if (showPasswords) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = if (showPasswords) "Hide passwords" else "Show passwords",
              )
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("configure_new_password_input"),
        )

        OutlinedTextField(
          value = confirmPassword,
          onValueChange = {
            confirmPassword = it
            localError = null
          },
          label = { Text("Confirm New Password") },
          singleLine = true,
          visualTransformation =
            if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions =
            KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Done,
            ),
          keyboardActions = KeyboardActions(onDone = { if (!isSaving) attemptSave() }),
          modifier = Modifier.fillMaxWidth().testTag("configure_confirm_password_input"),
        )

        if (displayedError != null) {
          Text(
            text = displayedError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = attemptSave,
        enabled = !isSaving,
        modifier = Modifier.testTag("configure_password_save_button"),
      ) {
        Text(if (hasExistingPassword) "Update Password" else "Save Password")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
    },
  )
}

@Composable
fun FirstLockSafetyDialog(
  actionSummary: String,
  allowedCount: Int,
  allowEmergencyAndKeyboards: Boolean,
  emergencyAndKeyboardCount: Int,
  hasDeactivationPassword: Boolean,
  lockAtScheduleStart: Boolean,
  preferDeviceAdminLock: Boolean,
  isBlocklistMode: Boolean = false,
  activeListName: String? = null,
  onConfirmYes: () -> Unit,
  onDismissNo: () -> Unit,
) {
  var understoodChecked by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismissNo,
    icon = {
      Icon(
        imageVector = Icons.Filled.Lock,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = "Review Rules Before First Lock",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "About to start: $actionSummary",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            RuleSummaryRow(
              label = "Pre-Allowed Apps",
              value =
                if (allowEmergencyAndKeyboards) {
                  "Emergency Calls & Keyboards ON ($emergencyAndKeyboardCount)"
                } else {
                  "None (0 pre-allowed — Phone, Dialer, Settings & Keyboards blocked unless allowed)"
                },
              highlightWarning = !allowEmergencyAndKeyboards && !isBlocklistMode,
            )
            RuleSummaryRow(
              label =
                when {
                  !activeListName.isNullOrBlank() && isBlocklistMode -> "Blocklist • $activeListName"
                  !activeListName.isNullOrBlank() -> "Allowlist • $activeListName"
                  isBlocklistMode -> "Specific App Blocking"
                  else -> "Allowlist"
                },
              value =
                if (isBlocklistMode) {
                  if (allowedCount == 0) "0 blocked apps selected (all normal apps stay open)"
                  else "$allowedCount blocked apps — everything else remains usable"
                } else {
                  if (allowedCount == 0) "0 apps allowed right now"
                  else "$allowedCount allowed apps"
                },
              highlightWarning = !isBlocklistMode && allowedCount == 0 && !allowEmergencyAndKeyboards,
            )
            RuleSummaryRow(
              label = "Deactivation Password",
              value =
                if (hasDeactivationPassword) {
                  "Enabled (can unlock all locks from notification drawer)"
                } else {
                  "NOT SET — No deactivation password enabled. To add one later, open Settings → Advanced Settings before locking."
                },
              highlightWarning = !hasDeactivationPassword,
            )
            RuleSummaryRow(
              label = "Behavior",
              value =
                "Schedule auto-lock: ${if (lockAtScheduleStart) "ON" else "OFF"} • " +
                  "Method: ${if (preferDeviceAdminLock) "Device Admin" else "Accessibility"}",
              highlightWarning = false,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable { understoodChecked = !understoodChecked }
              .padding(vertical = 4.dp)
              .testTag("first_lock_ack_checkbox_row"),
        ) {
          Checkbox(
            checked = understoodChecked,
            onCheckedChange = { understoodChecked = it },
            modifier = Modifier.testTag("first_lock_ack_checkbox"),
          )
          Text(
            text = "I have read and understood these rules and settings.",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirmYes,
        enabled = understoodChecked,
        modifier = Modifier.testTag("first_lock_yes_button"),
      ) {
        Text("Yes")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismissNo,
        modifier = Modifier.testTag("first_lock_no_button"),
      ) {
        Text("No")
      }
    },
  )
}

@Composable
private fun RuleSummaryRow(
  label: String,
  value: String,
  highlightWarning: Boolean,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      color =
        if (highlightWarning) MaterialTheme.colorScheme.tertiary
        else MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
fun ZeroAllowedAppsWarningDialog(
  allowEmergencyAndKeyboards: Boolean,
  isBlocklistMode: Boolean = false,
  onProceed: (doNotShowAgain: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  var doNotShowAgain by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.Warning,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
      )
    },
    title = {
      Text(
        text = if (isBlocklistMode) "Zero Blocked Apps" else "Zero Allowed Apps",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text =
            if (isBlocklistMode) {
              "Warning: You have zero blocked apps selected. Do you want to proceed?"
            } else {
              "Warning: You have zero allowed apps. Do you want to proceed?"
            },
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (isBlocklistMode) {
          Text(
            text =
              "Specific App Blocking is ON. With 0 apps on your blocklist, your phone's regular apps will remain usable until you add apps in the Lists tab.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else if (!allowEmergencyAndKeyboards) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().testTag("zero_allowed_pre_allowed_off_warning"),
          ) {
            Text(
              text =
                "Also, Pre-Allowed Emergency Calls & Keyboards is currently OFF — emergency calls, dialers, and keyboards will be blocked too unless added.",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(10.dp),
            )
          }
        } else {
          Text(
            text =
              "Emergency calls and keyboards stay exempted automatically, while all user apps will be blocked. You can toggle this warning in Settings → Advanced Settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .clickable { doNotShowAgain = !doNotShowAgain }
              .padding(vertical = 2.dp)
              .testTag("zero_allowed_do_not_show_row"),
        ) {
          Checkbox(
            checked = doNotShowAgain,
            onCheckedChange = { doNotShowAgain = it },
            modifier = Modifier.testTag("zero_allowed_do_not_show_checkbox"),
          )
          Text(
            text = "Do not show again",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onProceed(doNotShowAgain) },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        modifier = Modifier.testTag("zero_allowed_proceed_button"),
      ) {
        Text("Proceed")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("zero_allowed_cancel_button"),
      ) {
        Text("Cancel")
      }
    },
  )
}

fun resolveCardTagColor(colorKey: String?): Color? =
  CardTagColorOption.fromStorageKey(colorKey)?.let { Color(it.colorHex) }

fun resolveCardTagIcon(iconKey: String?): ImageVector? =
  when (CardTagIconOption.fromStorageKey(iconKey)) {
    CardTagIconOption.WORK -> Icons.Filled.Work
    CardTagIconOption.STUDY -> Icons.Filled.School
    CardTagIconOption.SLEEP -> Icons.Filled.Bedtime
    CardTagIconOption.GYM -> Icons.Filled.FitnessCenter
    CardTagIconOption.SOCIAL -> Icons.Filled.Group
    CardTagIconOption.GAMING -> Icons.Filled.SportsEsports
    CardTagIconOption.SHIELD -> Icons.Filled.Shield
    CardTagIconOption.STAR -> Icons.Filled.Star
    null -> null
  }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardTagPickerSection(
  selectedColorKey: String?,
  selectedIconKey: String?,
  onSelectColorKey: (String?) -> Unit,
  onSelectIconKey: (String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "Color Tag (optional)",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      FilterChip(
        selected = selectedColorKey == null,
        onClick = { onSelectColorKey(null) },
        label = { Text("None") },
      )
      CardTagColorOption.entries.forEach { option ->
        val selected = selectedColorKey == option.storageKey
        val dotColor = Color(option.colorHex)
        Surface(
          onClick = { onSelectColorKey(if (selected) null else option.storageKey) },
          shape = CircleShape,
          color = dotColor,
          border =
            if (selected) BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface)
            else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.size(34.dp),
        ) {
          if (selected) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
              Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = option.label,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }

    Text(
      text = "Icon Tag",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = selectedIconKey == null,
        onClick = { onSelectIconKey(null) },
        label = { Text("None") },
      )
      CardTagIconOption.entries.forEach { option ->
        val selected = selectedIconKey == option.storageKey
        val icon = resolveCardTagIcon(option.storageKey)
        if (icon != null) {
          Surface(
            onClick = { onSelectIconKey(if (selected) null else option.storageKey) },
            shape = CircleShape,
            color =
              if (selected) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainer,
            border =
              BorderStroke(
                width = if (selected) 2.dp else 1.dp,
                color =
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier =
              Modifier.size(48.dp)
                .testTag("card_tag_icon_${option.storageKey}"),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
              Icon(
                imageVector = icon,
                contentDescription = option.label,
                tint =
                  if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }
}

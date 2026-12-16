package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllowlistScope
import com.example.data.AppFilterMode
import com.example.data.AppListEntity
import com.example.data.AppListMode
import com.example.domain.DEFAULT_QUICK_LOCK_DURATION_MINUTES
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.LockEvaluator
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.formatDurationCompact
import com.example.domain.formatDurationHuman
import com.example.domain.formatMinutesAsTime
import com.example.domain.formatRemainingMillis
import com.example.domain.formatTimestampAsTime
import com.example.domain.resolveIs24Hour
import com.example.service.ScreenLockController
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.RequiredPasswordKind
import com.example.ui.VaultLockUiState
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.AppListEditorDialog
import com.example.ui.components.AppListEditorResult
import com.example.ui.components.AppListPickerDialog
import com.example.ui.components.FirstLockSafetyDialog
import com.example.ui.components.HoldToActionButton
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.components.ZeroAllowedAppsWarningDialog
import com.example.ui.components.resolveCardTagColor
import com.example.ui.components.resolveCardTagIcon
import com.example.ui.drawer.AllowedLauncherActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private sealed interface LockScreenPasswordAction {
  val isAccountability: Boolean

  data class CancelLockNow(override val isAccountability: Boolean) : LockScreenPasswordAction
  data class DeactivateAll(override val isAccountability: Boolean) : LockScreenPasswordAction
  data class UpdateList(
    val listId: Long,
    val name: String,
    val isBlocklistMode: Boolean,
    val packages: Set<String>,
    val setAsDefault: Boolean,
    override val isAccountability: Boolean,
    val protectedBySchedule: Boolean = false,
    val extendedResult: AppListEditorResult? = null,
  ) : LockScreenPasswordAction
}

private enum class HeroCardMode {
  COUNTDOWN,
  LOCK_NOW_ACTIVE,
  SCHEDULE_ACTIVE,
  READY,
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LockNowScreen(
  uiState: VaultLockUiState,
  onDurationChange: (Int) -> Unit,
  onSelectLockNowList: (Long?) -> Unit,
  onCreateAppList: (String, Boolean, Set<String>, Boolean, Boolean, (Long) -> Unit) -> Unit,
  onVerifyAndUpdateAppList: (
    Long,
    String,
    Boolean,
    Set<String>,
    Boolean?,
    String?,
    (String?) -> Unit,
  ) -> Unit,
  onStartLockNow: (Boolean) -> Unit,
  onRelockScreenNow: () -> Unit,
  onCancelPreLockCountdown: () -> Unit,
  onLockImmediatelySkipCountdown: (Boolean) -> Unit,
  onExtendActiveLockNow: (Int) -> Unit,
  onConfirmFirstLockAndStart: (Boolean) -> Unit,
  onSetWarnZeroAllowedApps: (Boolean) -> Unit,
  onCancelLockNowFree: () -> Unit,
  onVerifyAndCancelLockNow: (String, (String?) -> Unit) -> Unit,
  onVerifyAndDeactivateAll: (String, (String?) -> Unit) -> Unit,
  onOpenSetup: () -> Unit,
  onOpenAllowlist: () -> Unit,
  onOpenAdvancedSettings: () -> Unit,
  onOpenDrawerOrganizer: (Long) -> Unit = {},
  onDismissNoPasswordNotice: () -> Unit,
  onStartLockNowUntilClockTime: (hour: Int, minute: Int, strictNoCancel: Boolean) -> Unit = { _, _, _ -> },
  onCreateAppListExtended: ((AppListEditorResult, Boolean, (Long) -> Unit) -> Unit)? = null,
  onVerifyAndUpdateAppListExtended: ((Long, AppListEditorResult, String?, (String?) -> Unit) -> Unit)? = null,
  onVerifyPartnerToken: ((String, Boolean, (String?, String?) -> Unit) -> Unit)? = null,
  activeUntilExitTriggerLabel: String? = null,
  scrollResetToken: Int = 0,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val activeState = uiState.activeLockState
  val is24Hour = resolveIs24Hour(context, uiState.preferences.timeFormatPreference)
  val isLocked = activeState.isAnyLockActive
  val countdownSeconds = uiState.preLockCountdownSeconds
  val hasPassword = uiState.preferences.hasDeactivationPassword
  val needsRequiredSetup = !uiState.systemStatus.canEnforceLock
  val allowExtended = uiState.preferences.allowExtendedLockDuration
  val lockNowList = uiState.lockNowAppList
  val lockNowListMode =
    lockNowList?.resolvedListMode()
      ?: if (uiState.preferences.lockNowFilterMode == AppFilterMode.BLOCKLIST) AppListMode.BLOCKLIST
      else AppListMode.ALLOWLIST
  val isBlocklistMode = lockNowListMode == AppListMode.BLOCKLIST
  val isPauseMode = lockNowListMode == AppListMode.PAUSE_TO_OPEN
  val activeTargetPackages = uiState.lockNowSelectedPackages
  val maxDurationMinutes =
    if (allowExtended) EXTENDED_MAX_DURATION_MINUTES else STANDARD_MAX_DURATION_MINUTES
  val visiblePresets =
    remember(uiState.preferences.customDurationPresets, maxDurationMinutes) {
      uiState.preferences.customDurationPresets.filter { it in 1..maxDurationMinutes }
    }

  val primaryColor = MaterialTheme.colorScheme.primary
  val crimsonColor = MaterialTheme.colorScheme.error
  val amberColor = MaterialTheme.colorScheme.tertiary

  var pendingPasswordAction by remember { mutableStateOf<LockScreenPasswordAction?>(null) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }
  var showFirstLockDialog by remember { mutableStateOf(false) }
  var showZeroAllowedWarning by remember { mutableStateOf(false) }
  var showCustomDurationDialog by remember { mutableStateOf(false) }
  var showUntilTimePicker by remember { mutableStateOf(false) }
  var showListPicker by remember { mutableStateOf(false) }
  var showCreateListDialog by remember { mutableStateOf(false) }
  var editingList by remember { mutableStateOf<AppListEntity?>(null) }

  var strictNoCancelSelected by rememberSaveable { mutableStateOf(false) }
  var useClockTimeMode by rememberSaveable { mutableStateOf(false) }
  val defaultTargetCal = remember(uiState.selectedDurationMinutes) {
    Calendar.getInstance().apply { add(Calendar.MINUTE, uiState.selectedDurationMinutes) }
  }
  var untilHour by rememberSaveable { mutableIntStateOf(defaultTargetCal.get(Calendar.HOUR_OF_DAY)) }
  var untilMinute by rememberSaveable { mutableIntStateOf(defaultTargetCal.get(Calendar.MINUTE)) }

  LaunchedEffect(uiState.preferences.strictNoCancelFeatureEnabled) {
    if (!uiState.preferences.strictNoCancelFeatureEnabled) {
      strictNoCancelSelected = false
    }
  }

  LaunchedEffect(allowExtended, uiState.selectedDurationMinutes) {
    if (!allowExtended && uiState.selectedDurationMinutes > STANDARD_MAX_DURATION_MINUTES) {
      onDurationChange(DEFAULT_QUICK_LOCK_DURATION_MINUTES)
    }
  }

  val startLockSession: () -> Unit = {
    if (useClockTimeMode) {
      onStartLockNowUntilClockTime(untilHour, untilMinute, strictNoCancelSelected)
    } else {
      onStartLockNow(strictNoCancelSelected)
    }
  }

  val scrollState = rememberScrollState()
  var lastAppliedResetToken by rememberSaveable { mutableIntStateOf(scrollResetToken) }
  val compact = uiState.preferences.cardDensityCompact

  LaunchedEffect(scrollResetToken) {
    if (scrollResetToken != lastAppliedResetToken) {
      lastAppliedResetToken = scrollResetToken
      if (scrollState.value != 0) {
        scrollState.scrollTo(0)
      }
    }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 600.dp)
          .fillMaxSize()
          .verticalScroll(scrollState)
          .padding(horizontal = if (compact) 16.dp else 20.dp, vertical = if (compact) 12.dp else 16.dp),
      verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
    ) {
      // Header row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(
            text = "Allagí",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "True Software Lockout",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(
          text =
            when {
              countdownSeconds != null -> "LOCKING (${countdownSeconds}s)"
              activeState.isLockNowActive -> "LOCKED"
              activeState.activeSchedule != null -> "SCHEDULED"
              uiState.systemStatus.canEnforceLock -> "ARMED"
              else -> "SETUP"
            },
          containerColor =
            when {
              countdownSeconds != null -> MaterialTheme.colorScheme.tertiaryContainer
              activeState.isLockNowActive -> MaterialTheme.colorScheme.errorContainer
              activeState.activeSchedule != null -> MaterialTheme.colorScheme.tertiaryContainer
              uiState.systemStatus.canEnforceLock -> MaterialTheme.colorScheme.secondaryContainer
              else -> MaterialTheme.colorScheme.surfaceContainerHigh
            },
          contentColor =
            when {
              countdownSeconds != null -> MaterialTheme.colorScheme.onTertiaryContainer
              activeState.isLockNowActive -> MaterialTheme.colorScheme.onErrorContainer
              activeState.activeSchedule != null -> MaterialTheme.colorScheme.onTertiaryContainer
              uiState.systemStatus.canEnforceLock -> MaterialTheme.colorScheme.onSecondaryContainer
              else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
          dotColor =
            when {
              countdownSeconds != null -> amberColor
              activeState.isLockNowActive -> crimsonColor
              activeState.activeSchedule != null -> amberColor
              uiState.systemStatus.canEnforceLock -> MaterialTheme.colorScheme.secondary
              else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
      }

      // Setup needed warning
      AnimatedVisibility(
        visible = !uiState.systemStatus.canEnforceLock,
        enter = fadeIn(tween(220)) + expandVertically(),
        exit = fadeOut(tween(180)) + shrinkVertically(),
      ) {
        Card(
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
            ),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Warning,
              contentDescription = "Setup required",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(28.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Accessibility Service Required",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
              Text(
                text =
                  "Enable Allagí in Accessibility Settings to detect blocked apps and lock the screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f),
              )
            }
            TextButton(
              onClick = onOpenSetup,
              modifier = Modifier.testTag("go_to_setup_button"),
            ) {
              SingleLineFitText(text = "Setup", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // Swipe / No PIN warning
      AnimatedVisibility(
        visible = !uiState.systemStatus.isDeviceLockSecure,
        enter = fadeIn(tween(220)) + expandVertically(),
        exit = fadeOut(tween(180)) + shrinkVertically(),
      ) {
        Card(
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
            ),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Security,
              contentDescription = "Screen lock warning",
              tint = MaterialTheme.colorScheme.tertiary,
            )
            Text(
              text =
                "No PIN, pattern, or fingerprint detected. Set a secure screen lock in Android Settings so locking truly blocks access.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      // One-time dismissible notice when Deactivation Password is not enabled
      AnimatedVisibility(
        visible =
          uiState.preferencesLoaded &&
            !hasPassword &&
            !uiState.preferences.hasDismissedNoPasswordNotice,
        enter = fadeIn(tween(220)) + expandVertically(),
        exit = fadeOut(tween(180)) + shrinkVertically(),
      ) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().testTag("no_password_one_time_notice"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, end = 6.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Deactivation Password Not Enabled",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    "You don't have a deactivation password set yet. Add one anytime in Advanced Settings if you want an emergency unlock code.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                onClick = onDismissNoPasswordNotice,
                modifier = Modifier.testTag("dismiss_no_password_notice_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "Dismiss notice",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
              horizontalArrangement = Arrangement.End,
            ) {
              TextButton(
                onClick = {
                  onDismissNoPasswordNotice()
                  onOpenAdvancedSettings()
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.testTag("no_password_notice_advanced_button"),
              ) {
                SingleLineFitText(
                  text = "Open Advanced Settings",
                  style = MaterialTheme.typography.labelMedium,
                )
              }
            }
          }
        }
      }

      // Hero Active / Countdown / Ready Card
      val targetGlowColor =
        when {
          countdownSeconds != null -> amberColor
          activeState.isLockNowActive -> crimsonColor
          activeState.activeSchedule != null -> amberColor
          else -> primaryColor
        }
      val glowColor by
        animateColorAsState(
          targetValue = targetGlowColor,
          animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
          label = "hero_glow_color",
        )

      val heroMode =
        when {
          countdownSeconds != null -> HeroCardMode.COUNTDOWN
          activeState.isLockNowActive -> HeroCardMode.LOCK_NOW_ACTIVE
          activeState.activeSchedule != null -> HeroCardMode.SCHEDULE_ACTIVE
          else -> HeroCardMode.READY
        }

      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, glowColor.copy(alpha = 0.38f)),
        modifier =
          Modifier.fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth().drawBehind {
              drawRect(
                brush =
                  Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.15f),
                    radius = size.maxDimension * 0.9f,
                  )
              )
            }
        ) {
          AnimatedContent(
            targetState = heroMode,
            transitionSpec = {
              (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.97f, animationSpec = tween(240)))
                .togetherWith(fadeOut(tween(160)))
                .using(SizeTransform(clip = false))
            },
            label = "hero_mode_content",
          ) { mode ->
          Column(
            modifier = Modifier.fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            when (mode) {
              HeroCardMode.COUNTDOWN -> {
                val secs = countdownSeconds ?: 1
                val totalDelay = uiState.preferences.preLockDelaySeconds.coerceAtLeast(1)
                val progress = (secs.toFloat() / totalDelay.toFloat()).coerceIn(0f, 1f)

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.HourglassTop,
                    contentDescription = "Pre-lock countdown",
                    tint = amberColor,
                  )
                  SingleLineFitText(
                    text =
                      if (isBlocklistMode) "PREPARING APP BLOCKING"
                      else "PREPARING SCREEN LOCK",
                    style = MaterialTheme.typography.labelLarge,
                    color = amberColor,
                  )
                }

                Text(
                  text = "${secs}s",
                  style = MaterialTheme.typography.displayLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.testTag("pre_lock_countdown_text"),
                )

                LinearProgressIndicator(
                  progress = { progress },
                  color = amberColor,
                  trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                )

                Text(
                  text =
                    if (isBlocklistMode) {
                      "Starting specific app blocking for ${formatDurationHuman(uiState.selectedDurationMinutes)} when the countdown finishes."
                    } else {
                      "Locking for ${formatDurationHuman(uiState.selectedDurationMinutes)} when the countdown finishes. You can cancel or lock right away."
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                AdaptiveButtonRow(
                  first = { btnMod ->
                    OutlinedButton(
                      onClick = onCancelPreLockCountdown,
                      shape = RoundedCornerShape(14.dp),
                      modifier =
                        btnMod.height(48.dp).testTag("cancel_pre_lock_countdown_button"),
                    ) {
                      Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      SingleLineFitText(text = "Cancel")
                    }
                  },
                  second = { btnMod ->
                    Button(
                      onClick = { onLockImmediatelySkipCountdown(strictNoCancelSelected) },
                      shape = RoundedCornerShape(14.dp),
                      modifier =
                        btnMod.height(48.dp).testTag("lock_immediately_countdown_button"),
                    ) {
                      Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      SingleLineFitText(text = if (isBlocklistMode) "Start Now" else "Lock Now")
                    }
                  },
                )
              }

              HeroCardMode.LOCK_NOW_ACTIVE -> {
                val endTimeText =
                  remember(activeState.lockNowEndTimeMillis, is24Hour) {
                    val isMultiDay =
                      (activeState.lockNowEndTimeMillis - System.currentTimeMillis()) >=
                        24L * 3600_000L
                    if (isMultiDay) {
                      val pattern = if (is24Hour) "MMM d, HH:mm" else "MMM d, h:mm a"
                      SimpleDateFormat(pattern, Locale.getDefault())
                        .format(Date(activeState.lockNowEndTimeMillis))
                    } else {
                      formatTimestampAsTime(activeState.lockNowEndTimeMillis, is24Hour)
                    }
                  }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Lock active",
                    tint = crimsonColor,
                  )
                  SingleLineFitText(
                    text =
                      when {
                        activeState.activeListMode == AppListMode.PAUSE_TO_OPEN -> "PAUSE-TO-OPEN ACTIVE"
                        activeState.isBlocklistMode -> "SPECIFIC APP BLOCKING ACTIVE"
                        else -> "LOCK NOW SESSION ACTIVE"
                      },
                    style = MaterialTheme.typography.labelLarge,
                    color = crimsonColor,
                  )
                }

                if (activeState.isStrictNoCancel) {
                  StatusPill(
                    text = "STRICT NO-CANCEL ACTIVE",
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    dotColor = crimsonColor,
                    modifier = Modifier.testTag("strict_no_cancel_active_pill"),
                  )
                }

                if (!activeUntilExitTriggerLabel.isNullOrBlank()) {
                  Text(
                    text = "Until leaving \"$activeUntilExitTriggerLabel\"",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("active_until_exit_label"),
                  )
                } else {
                  LockCountdownText(endTimeMillis = activeState.lockNowEndTimeMillis)
                }

                val listPrefix = activeState.activeListName?.let { "\"$it\" • " }.orEmpty()
                val summaryText =
                  if (!activeUntilExitTriggerLabel.isNullOrBlank()) {
                    when {
                      activeState.activeListMode == AppListMode.PAUSE_TO_OPEN ->
                        "${listPrefix}Locked until leaving \"$activeUntilExitTriggerLabel\" • ${activeTargetPackages.size} apps require mindful pause"
                      activeState.isBlocklistMode ->
                        "${listPrefix}Locked until leaving \"$activeUntilExitTriggerLabel\" • ${activeTargetPackages.size} blocked apps"
                      else ->
                        "${listPrefix}Locked until leaving \"$activeUntilExitTriggerLabel\" • ${activeTargetPackages.size} allowed apps" +
                          if (uiState.preferences.allowEmergencyAndKeyboards) " + Emergency/Keyboards" else ""
                    }
                  } else {
                    when {
                      activeState.activeListMode == AppListMode.PAUSE_TO_OPEN ->
                        "${listPrefix}Unlocks at $endTimeText • ${activeTargetPackages.size} apps require mindful pause"
                      activeState.isBlocklistMode ->
                        "${listPrefix}Unlocks at $endTimeText • ${activeTargetPackages.size} blocked apps — all other normal apps remain usable"
                      else ->
                        "${listPrefix}Unlocks at $endTimeText • ${activeTargetPackages.size} allowed apps" +
                          if (uiState.preferences.allowEmergencyAndKeyboards) " + Emergency/Keyboards" else ""
                    }
                  }
                Text(
                  text = summaryText,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val overlappingSchedule = activeState.activeSchedule
                if (overlappingSchedule != null) {
                  val schedLabel = overlappingSchedule.label.ifBlank { "Schedule" }
                  val untilLabel =
                    LockEvaluator.formatScheduleActiveUntilLabel(
                      schedule = overlappingSchedule,
                      nowMillis = System.currentTimeMillis(),
                      allowExtendedLockDuration = allowExtended,
                      is24Hour = is24Hour,
                    )
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth().testTag("overlapping_schedule_banner"),
                  ) {
                    Text(
                      text = "Schedule \"$schedLabel\" is also active (${untilLabel.lowercase()}) and stays active when Lock Now ends.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                  }
                }

                AdaptiveButtonRow(
                  first = { btnMod ->
                    Button(
                      onClick = {
                        ScreenLockController.beginDrawerLaunchGrace(null, 1500L)
                        context.startActivity(Intent(context, AllowedLauncherActivity::class.java))
                      },
                      modifier = btnMod.height(48.dp).testTag("open_drawer_button"),
                      shape = RoundedCornerShape(14.dp),
                    ) {
                      Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(8.dp))
                      SingleLineFitText(
                        text = if (activeState.isBlocklistMode || activeState.isPauseToOpenModeActive) "Usable Apps" else "Allowed Drawer"
                      )
                    }
                  },
                  second = { btnMod ->
                    OutlinedButton(
                      onClick = onRelockScreenNow,
                      modifier = btnMod.height(48.dp).testTag("relock_now_button"),
                      shape = RoundedCornerShape(14.dp),
                    ) {
                      Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      SingleLineFitText(text = "Lock Screen")
                    }
                  },
                )

                // Extend Active Lock Quick Bar (#5)
                if (uiState.preferences.extendActiveLockEnabled) {
                  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.AddAlert,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                          tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                          text = "Extend Active Lock",
                          style = MaterialTheme.typography.labelLarge,
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                      if (uiState.preferences.extendActiveLockRequireUnlocked) {
                        Text(
                          text = "Requires unlocked phone",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                    val extendOptions =
                      if (allowExtended) listOf(15 to "+15m", 60 to "+1h", 1440 to "+1d")
                      else listOf(15 to "+15m", 60 to "+1h")
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      extendOptions.forEach { (mins, label) ->
                        FilledTonalButton(
                          onClick = { onExtendActiveLockNow(mins) },
                          shape = RoundedCornerShape(12.dp),
                          modifier =
                            Modifier.weight(1f).height(44.dp).testTag("extend_lock_${mins}m_button"),
                        ) {
                          SingleLineFitText(text = label, fontWeight = FontWeight.SemiBold)
                        }
                      }
                    }
                  }
                }

                if (activeState.isStrictNoCancel) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, crimsonColor.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().testTag("strict_no_cancel_notice"),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(Icons.Filled.Security, contentDescription = null, tint = crimsonColor)
                      Text(
                        text = "Strict No-Cancel is ON — early unlocking is disabled until this timer finishes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                      )
                    }
                  }
                } else {
                  val cancelLockKind =
                    AccountabilityLockPolicy.requiredPasswordForCancelLockNow(uiState.preferences)
                  if (cancelLockKind != RequiredPasswordKind.NONE) {
                    val isAccCancel = cancelLockKind == RequiredPasswordKind.ACCOUNTABILITY
                    OutlinedButton(
                      onClick = {
                        passwordError = null
                        pendingPasswordAction = LockScreenPasswordAction.CancelLockNow(isAccCancel)
                      },
                      colors =
                        ButtonDefaults.outlinedButtonColors(
                          contentColor = MaterialTheme.colorScheme.error
                        ),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                      shape = RoundedCornerShape(14.dp),
                      modifier =
                        Modifier.fillMaxWidth().height(48.dp).testTag("password_cancel_lock_button"),
                    ) {
                      Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(8.dp))
                      SingleLineFitText(
                        text =
                          if (isAccCancel) "Stop Lock Now (Accountability)"
                          else "Stop Lock Now (Password)"
                      )
                    }
                  } else {
                    HoldToActionButton(
                      idleText = "Hold 2.5s for Emergency Stop",
                      holdingText = "Keep holding to end session...",
                      onCompleted = onCancelLockNowFree,
                      modifier = Modifier.testTag("hold_cancel_lock_button"),
                    )
                  }
                }
              }

              HeroCardMode.SCHEDULE_ACTIVE -> {
                val sched = activeState.activeSchedule
                if (sched != null) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Schedule,
                      contentDescription = "Schedule active",
                      tint = amberColor,
                    )
                    SingleLineFitText(
                      text =
                        if (activeState.isBlocklistMode) "SCHEDULED SPECIFIC BLOCKING ACTIVE"
                        else "SCHEDULED LOCK ACTIVE",
                      style = MaterialTheme.typography.labelLarge,
                      color = amberColor,
                    )
                  }
                  Text(
                    text = sched.label.ifBlank { "Schedule" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  val untilLabel =
                    LockEvaluator.formatScheduleActiveUntilLabel(
                      schedule = sched,
                      allowExtendedLockDuration = allowExtended,
                      is24Hour = is24Hour,
                    )
                  Text(
                    text =
                      if (activeState.isBlocklistMode) {
                        "Active ${untilLabel.lowercase()} • Blocked apps are stopped without locking your screen."
                      } else {
                        "Active ${untilLabel.lowercase()} • Launch allowed apps via the drawer or notification."
                      },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Button(
                    onClick = {
                      ScreenLockController.beginDrawerLaunchGrace(null, 1500L)
                      context.startActivity(Intent(context, AllowedLauncherActivity::class.java))
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                  ) {
                    Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    SingleLineFitText(
                      text =
                        if (activeState.isBlocklistMode) "Open Usable Apps Drawer"
                        else "Open Allowed Apps Drawer"
                    )
                  }

                  val deactivateAllKind =
                    AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
                      prefs = uiState.preferences,
                      schedules = uiState.schedules,
                      activeScheduleIds = uiState.activeScheduleIds,
                    )
                  if (deactivateAllKind != RequiredPasswordKind.NONE) {
                    val isAccDeactivate = deactivateAllKind == RequiredPasswordKind.ACCOUNTABILITY
                    OutlinedButton(
                      onClick = {
                        passwordError = null
                        pendingPasswordAction =
                          LockScreenPasswordAction.DeactivateAll(isAccDeactivate)
                      },
                      colors =
                        ButtonDefaults.outlinedButtonColors(
                          contentColor = MaterialTheme.colorScheme.error
                        ),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                      shape = RoundedCornerShape(14.dp),
                      modifier =
                        Modifier.fillMaxWidth().height(48.dp).testTag("deactivate_all_home_button"),
                    ) {
                      Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(8.dp))
                      SingleLineFitText(
                        text =
                          if (isAccDeactivate) "Deactivate Active Locks (Accountability)"
                          else "Deactivate Active Locks (Password)"
                      )
                    }
                  }
                }
              }

              HeroCardMode.READY -> {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector =
                      if (uiState.systemStatus.canEnforceLock) Icons.Filled.CheckCircle
                      else Icons.Filled.LockOpen,
                    contentDescription = null,
                    tint =
                      if (uiState.systemStatus.canEnforceLock) MaterialTheme.colorScheme.secondary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  SingleLineFitText(
                    text =
                      if (uiState.systemStatus.canEnforceLock) "READY TO ENFORCE"
                      else "SETUP INCOMPLETE",
                    style = MaterialTheme.typography.labelLarge,
                    color =
                      if (uiState.systemStatus.canEnforceLock) MaterialTheme.colorScheme.secondary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                val targetUntilMillis =
                  remember(untilHour, untilMinute, useClockTimeMode) {
                    LockEvaluator.computeTargetMillisForClockTime(untilHour, untilMinute)
                  }
                val untilFormatted =
                  remember(targetUntilMillis, is24Hour) {
                    formatTimestampAsTime(targetUntilMillis, is24Hour)
                  }
                val untilMinutesRemaining =
                  ((targetUntilMillis - System.currentTimeMillis()) / 60_000L).toInt().coerceAtLeast(1)

                Text(
                  text =
                    if (useClockTimeMode) "Until $untilFormatted"
                    else formatDurationHuman(uiState.selectedDurationMinutes),
                  style = MaterialTheme.typography.displayLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier =
                    Modifier.clip(RoundedCornerShape(10.dp))
                      .clickable {
                        if (useClockTimeMode) showUntilTimePicker = true
                        else showCustomDurationDialog = true
                      }
                      .padding(horizontal = 4.dp, vertical = 2.dp)
                      .testTag("selected_duration_text"),
                )

                val delayPrefix =
                  if (useClockTimeMode) {
                    "Locks right away until $untilFormatted (~${formatDurationHuman(untilMinutesRemaining)}). "
                  } else if (uiState.preferences.preLockDelaySeconds > 0) {
                    "Starts after a ${uiState.preferences.preLockDelaySeconds}s pre-lock countdown. "
                  } else {
                    "Locks the phone immediately. "
                  }
                val modeDetail =
                  when {
                    lockNowList != null && isPauseMode ->
                      "Using \"${lockNowList.name}\" (Pause to Open): ${activeTargetPackages.size} paused apps."
                    lockNowList != null && isBlocklistMode ->
                      "Using \"${lockNowList.name}\" (Blocklist): normal apps stay usable except ${activeTargetPackages.size} blocked."
                    lockNowList != null ->
                      "Using \"${lockNowList.name}\" (Allowlist): only ${activeTargetPackages.size} allowed apps work; others lock."
                    isBlocklistMode ->
                      "Specific App Blocking: normal apps stay usable except ${activeTargetPackages.size} blocked."
                    else ->
                      "Non-allowed apps send you Home and lock the screen."
                  }
                Text(
                  text = "$delayPrefix$modeDetail",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
      }

      // Duration & List selector (shown when Lock Now isn't running and countdown isn't running)
      AnimatedVisibility(
        visible = !activeState.isLockNowActive && countdownSeconds == null,
        enter = fadeIn(tween(220)) + expandVertically(),
        exit = fadeOut(tween(180)) + shrinkVertically(),
      ) {
        val isCustomSelected = uiState.selectedDurationMinutes !in visiblePresets
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 14.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
          ) {
            // Active List Selector or Empty-State Creator Button
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "App List",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (uiState.appLists.isEmpty()) {
                FilledTonalButton(
                  onClick = { showCreateListDialog = true },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().testTag("lock_now_create_list_button"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.size(8.dp))
                  SingleLineFitText(text = "Create a List (Allowlist / Blocklist / Pause)")
                }
              } else {
                val listAccent =
                  resolveCardTagColor(lockNowList?.colorTagKey)
                    ?: when (lockNowListMode) {
                      AppListMode.BLOCKLIST -> MaterialTheme.colorScheme.error
                      AppListMode.PAUSE_TO_OPEN -> MaterialTheme.colorScheme.tertiary
                      AppListMode.ALLOWLIST -> MaterialTheme.colorScheme.secondary
                    }
                val isSelectedDefault = lockNowList != null && lockNowList.id == uiState.defaultAppList?.id

                Surface(
                  onClick = { showListPicker = true },
                  shape = RoundedCornerShape(14.dp),
                  color = listAccent.copy(alpha = 0.12f),
                  border = BorderStroke(1.5.dp, listAccent.copy(alpha = 0.8f)),
                  modifier = Modifier.fillMaxWidth().testTag("lock_now_select_list_button"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    val modeIcon =
                      when (lockNowListMode) {
                        AppListMode.BLOCKLIST -> Icons.Filled.Block
                        AppListMode.PAUSE_TO_OPEN -> Icons.Filled.HourglassTop
                        AppListMode.ALLOWLIST -> Icons.Filled.CheckCircle
                      }
                    Icon(
                      imageVector = resolveCardTagIcon(lockNowList?.iconTagKey) ?: modeIcon,
                      contentDescription = null,
                      tint = listAccent,
                      modifier = Modifier.size(22.dp),
                    )
                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Text(
                        text = lockNowList?.name ?: "Select List",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        StatusPill(
                          text = lockNowListMode.displayLabel.uppercase(Locale.ROOT),
                          containerColor = listAccent.copy(alpha = 0.18f),
                          contentColor = MaterialTheme.colorScheme.onSurface,
                          dotColor = listAccent,
                        )
                        if (isSelectedDefault) {
                          StatusPill(
                            text = "DEFAULT",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                          )
                        }
                      }
                      Text(
                        text =
                          when (lockNowListMode) {
                            AppListMode.BLOCKLIST -> "${activeTargetPackages.size} blocked • Tap to switch list"
                            AppListMode.PAUSE_TO_OPEN -> "${activeTargetPackages.size} paused • Tap to switch list"
                            AppListMode.ALLOWLIST -> "${activeTargetPackages.size} allowed • Tap to switch list"
                          },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                      contentDescription = "Select list",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Lock Timing",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (!useClockTimeMode && allowExtended) {
                SingleLineFitText(
                  text = "Days unlocked in Custom",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }

            // #6 Duration vs Until Clock Time mode toggle
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              FilterChip(
                selected = !useClockTimeMode,
                onClick = { useClockTimeMode = false },
                label = { SingleLineFitText("For Duration") },
                modifier = Modifier.testTag("lock_mode_duration_chip"),
              )
              FilterChip(
                selected = useClockTimeMode,
                onClick = { useClockTimeMode = true },
                leadingIcon = {
                  Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { SingleLineFitText("Until Clock Time") },
                modifier = Modifier.testTag("lock_mode_clock_time_chip"),
              )
            }

            if (useClockTimeMode) {
              val previewUntilMs =
                remember(untilHour, untilMinute) {
                  LockEvaluator.computeTargetMillisForClockTime(untilHour, untilMinute)
                }
              val previewDurationMin =
                remember(previewUntilMs) {
                  ((previewUntilMs - System.currentTimeMillis()) / 60_000L).toInt().coerceAtLeast(1)
                }
              OutlinedButton(
                onClick = { showUntilTimePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("pick_until_clock_time_button"),
              ) {
                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                SingleLineFitText(
                  "Lock Until ${formatMinutesAsTime(untilHour * 60 + untilMinute, is24Hour)} (~${formatDurationCompact(previewDurationMin)})"
                )
              }
            } else {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                for (preset in visiblePresets) {
                  val selected = uiState.selectedDurationMinutes == preset
                  FilterChip(
                    selected = selected,
                    onClick = { onDurationChange(preset) },
                    label = {
                      SingleLineFitText(
                        text = formatDurationCompact(preset),
                        style = MaterialTheme.typography.labelMedium,
                      )
                    },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                    modifier = Modifier.testTag("preset_${preset}m_chip"),
                  )
                }

                FilterChip(
                  selected = isCustomSelected,
                  onClick = { showCustomDurationDialog = true },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Filled.Edit,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = {
                    SingleLineFitText(
                      text =
                        if (isCustomSelected) {
                          "Custom (${formatDurationHuman(uiState.selectedDurationMinutes)})"
                        } else {
                          "Custom"
                        },
                      style = MaterialTheme.typography.labelMedium,
                    )
                  },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  modifier = Modifier.testTag("custom_duration_button"),
                )
              }
            }

            // #7 Strict No-Cancel Option (when enabled in Preferences)
            if (uiState.preferences.strictNoCancelFeatureEnabled) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color =
                  if (strictNoCancelSelected) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                border =
                  BorderStroke(
                    1.dp,
                    if (strictNoCancelSelected) crimsonColor.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.outlineVariant,
                  ),
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { strictNoCancelSelected = !strictNoCancelSelected }
                    .testTag("strict_no_cancel_toggle_card"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                      text = "Strict No-Cancel Mode",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                      text = "Disables passwords & hold-to-cancel until timer ends.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Switch(
                    checked = strictNoCancelSelected,
                    onCheckedChange = { strictNoCancelSelected = it },
                    modifier = Modifier.testTag("strict_no_cancel_switch"),
                  )
                }
              }
            }

            if (needsRequiredSetup) {
              Button(
                onClick = onOpenSetup,
                modifier =
                  Modifier.fillMaxWidth().height(56.dp).testTag("complete_setup_lock_button"),
                shape = RoundedCornerShape(16.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                  ),
                contentPadding = PaddingValues(horizontal = 20.dp),
              ) {
                Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                SingleLineFitText(
                  text = "Complete Setup Settings",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
            } else {
              Button(
                onClick = {
                  when {
                    uiState.preferences.warnZeroAllowedApps &&
                      activeTargetPackages.isEmpty() -> {
                      showZeroAllowedWarning = true
                    }
                    !uiState.preferences.hasConfirmedFirstLockWarning -> {
                      showFirstLockDialog = true
                    }
                    else -> startLockSession()
                  }
                },
                modifier =
                  Modifier.fillMaxWidth().height(56.dp).testTag("start_lock_now_button"),
                shape = RoundedCornerShape(16.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                contentPadding = PaddingValues(horizontal = 20.dp),
              ) {
                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                SingleLineFitText(
                  text =
                    when {
                      isPauseMode -> "Start Pause-to-Open"
                      isBlocklistMode -> "Start Specific Blocking"
                      else -> "Lock Phone Now"
                    },
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      // Quick overview card for allowlist/blocklist & notification access
      Surface(
        shape = MaterialTheme.shapes.medium,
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
            ) {
              Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Column {
                Text(
                  text = "Quick Drawer Notification",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text =
                    if (isBlocklistMode) {
                      "While locked, launch any non-blocked app from your phone or tap the notification drawer."
                    } else {
                      "While locked, tap the persistent notification to open allowed apps directly."
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          AdaptiveButtonRow(
            first = { btnMod ->
              OutlinedButton(
                onClick = onOpenAllowlist,
                modifier = btnMod.height(48.dp),
                shape = RoundedCornerShape(12.dp),
              ) {
                SingleLineFitText(
                  text = "Manage Lists (${uiState.appLists.size})"
                )
              }
            },
            second = { btnMod ->
              OutlinedButton(
                onClick = {
                  val previewIntent =
                    Intent(context, AllowedLauncherActivity::class.java).apply {
                      if (!isLocked && lockNowList != null) {
                        putExtra(AllowedLauncherActivity.EXTRA_PREVIEW_LIST_ID, lockNowList.id)
                      }
                    }
                  context.startActivity(previewIntent)
                },
                modifier = btnMod.height(48.dp).testTag("test_drawer_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                SingleLineFitText(text = "Test Drawer")
              }
            },
          )
        }
      }

      if (isLocked && uiState.schedules.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
      }
    }
  }

  val activeAction = pendingPasswordAction
  if (activeAction != null) {
    val isAcc = activeAction.isAccountability
    val pwdPhrase = if (isAcc) "Accountability Password" else "deactivation password"
    val (title, subtitle, confirmLabel) =
      when (activeAction) {
        is LockScreenPasswordAction.CancelLockNow ->
          Triple(
            "Stop Lock Now Session",
            if (isAcc) {
              "Deactivation password is paused by App Accountability Lock. Enter your Accountability Password to end the current Lock Now session."
            } else {
              "Enter your deactivation password to end the current Lock Now session."
            },
            "Stop Lock",
          )
        is LockScreenPasswordAction.DeactivateAll ->
          Triple(
            "Deactivate Active Locks",
            "Enter your $pwdPhrase to turn off the current lock session and any currently active schedules. Upcoming schedules remain enabled.",
            "Deactivate Active",
          )
        is LockScreenPasswordAction.UpdateList ->
          Triple(
            if (activeAction.protectedBySchedule) "Modify Protected List" else "Modify Active List",
            if (activeAction.protectedBySchedule) {
              "\"${activeAction.name}\" is used by an enabled Accountability Lock schedule. Enter your Accountability Password to save changes."
            } else {
              "\"${activeAction.name}\" is currently enforcing an active lock. Enter your $pwdPhrase to save changes."
            },
            "Save List",
          )
      }
    VerifyPasswordDialog(
      title = title,
      subtitle = subtitle,
      confirmLabel = confirmLabel,
      isDestructive = true,
      isAccountabilityPassword = isAcc,
      errorMessage = passwordError,
      isVerifying = isVerifying,
      hasBoundNfc = uiState.preferences.hasAccountabilityNfcTag,
      hasBoundQr = uiState.preferences.hasAccountabilityQrCode,
      onVerifyPartnerToken = onVerifyPartnerToken,
      onDismiss = {
        pendingPasswordAction = null
        passwordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        val callback: (String?) -> Unit = { error ->
          isVerifying = false
          if (error == null) {
            pendingPasswordAction = null
            passwordError = null
          } else {
            passwordError = error
          }
        }
        when (activeAction) {
          is LockScreenPasswordAction.CancelLockNow -> onVerifyAndCancelLockNow(candidate, callback)
          is LockScreenPasswordAction.DeactivateAll -> onVerifyAndDeactivateAll(candidate, callback)
          is LockScreenPasswordAction.UpdateList ->
            if (activeAction.extendedResult != null && onVerifyAndUpdateAppListExtended != null) {
              onVerifyAndUpdateAppListExtended(
                activeAction.listId,
                activeAction.extendedResult,
                candidate,
                callback,
              )
            } else {
              onVerifyAndUpdateAppList(
                activeAction.listId,
                activeAction.name,
                activeAction.isBlocklistMode,
                activeAction.packages,
                activeAction.setAsDefault,
                candidate,
                callback,
              )
            }
        }
      },
    )
  }

  if (showListPicker) {
    AppListPickerDialog(
      title = "Select Lock Now List",
      appLists = uiState.appLists,
      defaultAppListId = uiState.defaultAppList?.id,
      selectedListId = lockNowList?.id,
      allowUseDefaultOption = false,
      allowedPackagesByScope = uiState.allowedPackagesByScope,
      onSelectList = { listId ->
        onSelectLockNowList(listId)
        showListPicker = false
      },
      onCreateNewList = {
        showListPicker = false
        showCreateListDialog = true
      },
      onEditList = { list ->
        showListPicker = false
        editingList = list
      },
      onDismiss = { showListPicker = false },
    )
  }

  if (showCreateListDialog) {
    AppListEditorDialog(
      initialList = null,
      initialPackages = emptySet(),
      isInitiallyDefault = uiState.appLists.isEmpty(),
      isFirstListEver = uiState.appLists.isEmpty(),
      installedApps = uiState.installedApps,
      alwaysAllowedPackages = uiState.alwaysAllowedPackages,
      guardAndroidSettings = uiState.preferences.guardAndroidSettings,
      requiresPasswordToSave = false,
      usageMillisByPackage = uiState.appUsageMillisByPackage,
      drawerAppConfigs = uiState.drawerAppConfigs,
      hasUsageAccess = uiState.systemStatus.isUsageAccessGranted,
      dailyLaunchLimitsFeatureEnabled = uiState.preferences.dailyLaunchLimitsFeatureEnabled,
      dailyBudgetResetHour = uiState.preferences.dailyBudgetResetHour,
      onCreateAndEditDrawerLayout = { name, blocklistMode, packages, setAsDefault ->
        showCreateListDialog = false
        onCreateAppList(name, blocklistMode, packages, setAsDefault, true) { newId ->
          onOpenDrawerOrganizer(newId)
        }
      },
      onDismiss = { showCreateListDialog = false },
      onSaveExtended =
        if (onCreateAppListExtended != null) {
          { res ->
            showCreateListDialog = false
            onCreateAppListExtended(res, true) {}
          }
        } else null,
      onSave = { name, blocklistMode, packages, setAsDefault ->
        showCreateListDialog = false
        onCreateAppList(name, blocklistMode, packages, setAsDefault, true) {}
      },
    )
  }

  val targetEditList = editingList
  if (targetEditList != null) {
    val listMutationKind =
      AccountabilityLockPolicy.requiredPasswordForAppListMutation(
        prefs = uiState.preferences,
        listId = targetEditList.id,
        schedules = uiState.schedules,
        activeState = uiState.activeLockState,
        activeScheduleIds = uiState.activeScheduleIds,
      )
    val isProtectedBySchedule =
      AccountabilityLockPolicy.isAppListProtectedBySchedule(
        prefs = uiState.preferences,
        listId = targetEditList.id,
        schedules = uiState.schedules,
      )
    val initialPkgs =
      uiState.allowedPackagesByScope[AllowlistScope.listScopeKey(targetEditList.id)].orEmpty()
    val applyEditSave: (String, Boolean, Set<String>, Boolean, AppListEditorResult?) -> Unit =
      { name, blocklistMode, packages, setAsDefault, ext ->
        editingList = null
        val defaultChangeKind =
          if (setAsDefault != (uiState.defaultAppList?.id == targetEditList.id)) {
            AccountabilityLockPolicy.requiredPasswordForSetDefaultAppList(
              prefs = uiState.preferences,
              schedules = uiState.schedules,
              activeState = uiState.activeLockState,
              activeScheduleIds = uiState.activeScheduleIds,
            )
          } else {
            RequiredPasswordKind.NONE
          }
        val effectiveKind =
          when {
            listMutationKind == RequiredPasswordKind.ACCOUNTABILITY ||
              defaultChangeKind == RequiredPasswordKind.ACCOUNTABILITY ->
              RequiredPasswordKind.ACCOUNTABILITY
            listMutationKind == RequiredPasswordKind.DEACTIVATION ||
              defaultChangeKind == RequiredPasswordKind.DEACTIVATION ->
              RequiredPasswordKind.DEACTIVATION
            else -> RequiredPasswordKind.NONE
          }
        if (effectiveKind != RequiredPasswordKind.NONE) {
          passwordError = null
          pendingPasswordAction =
            LockScreenPasswordAction.UpdateList(
              listId = targetEditList.id,
              name = name,
              isBlocklistMode = blocklistMode,
              packages = packages,
              setAsDefault = setAsDefault,
              isAccountability = effectiveKind == RequiredPasswordKind.ACCOUNTABILITY,
              protectedBySchedule =
                isProtectedBySchedule ||
                  defaultChangeKind == RequiredPasswordKind.ACCOUNTABILITY,
              extendedResult = ext,
            )
        } else if (ext != null && onVerifyAndUpdateAppListExtended != null) {
          onVerifyAndUpdateAppListExtended(targetEditList.id, ext, null) {}
        } else {
          onVerifyAndUpdateAppList(
            targetEditList.id,
            name,
            blocklistMode,
            packages,
            setAsDefault,
            null,
          ) {}
        }
      }
    AppListEditorDialog(
      initialList = targetEditList,
      initialPackages = initialPkgs,
      isInitiallyDefault = uiState.defaultAppList?.id == targetEditList.id,
      isFirstListEver = false,
      installedApps = uiState.installedApps,
      alwaysAllowedPackages = uiState.alwaysAllowedPackages,
      guardAndroidSettings = uiState.preferences.guardAndroidSettings,
      requiresPasswordToSave = listMutationKind != RequiredPasswordKind.NONE,
      usageMillisByPackage = uiState.appUsageMillisByPackage,
      drawerAppConfigs = uiState.drawerAppConfigs,
      hasUsageAccess = uiState.systemStatus.isUsageAccessGranted,
      dailyLaunchLimitsFeatureEnabled = uiState.preferences.dailyLaunchLimitsFeatureEnabled,
      dailyBudgetResetHour = uiState.preferences.dailyBudgetResetHour,
      onEditDrawerLayout = { listId -> onOpenDrawerOrganizer(listId) },
      onDismiss = { editingList = null },
      onSaveExtended = { ext ->
        applyEditSave(ext.name, ext.isBlocklistMode, ext.selectedPackages, ext.setAsDefault, ext)
      },
      onSave = { name, blocklistMode, packages, setAsDefault ->
        applyEditSave(name, blocklistMode, packages, setAsDefault, null)
      },
    )
  }

  if (showZeroAllowedWarning) {
    ZeroAllowedAppsWarningDialog(
      allowEmergencyAndKeyboards = uiState.preferences.allowEmergencyAndKeyboards,
      isBlocklistMode = isBlocklistMode,
      onProceed = { doNotShowAgain ->
        showZeroAllowedWarning = false
        if (doNotShowAgain) {
          onSetWarnZeroAllowedApps(false)
        }
        if (!uiState.preferences.hasConfirmedFirstLockWarning) {
          showFirstLockDialog = true
        } else {
          startLockSession()
        }
      },
      onDismiss = { showZeroAllowedWarning = false },
    )
  }

  if (showFirstLockDialog) {
    FirstLockSafetyDialog(
      actionSummary =
        when {
          useClockTimeMode ->
            "Lock until ${formatMinutesAsTime(untilHour * 60 + untilMinute, is24Hour)}"
          isBlocklistMode ->
            "Start Specific Blocking for ${formatDurationHuman(uiState.selectedDurationMinutes)}"
          else ->
            "Lock Phone Now for ${formatDurationHuman(uiState.selectedDurationMinutes)}"
        },
      allowedCount = activeTargetPackages.size,
      allowEmergencyAndKeyboards = uiState.preferences.allowEmergencyAndKeyboards,
      emergencyAndKeyboardCount = uiState.alwaysAllowedPackages.size,
      hasDeactivationPassword = uiState.preferences.hasDeactivationPassword,
      lockAtScheduleStart = uiState.preferences.lockAtScheduleStart,
      preferDeviceAdminLock = uiState.preferences.preferDeviceAdminLock,
      isBlocklistMode = isBlocklistMode,
      activeListName = lockNowList?.name,
      onConfirmYes = {
        showFirstLockDialog = false
        if (useClockTimeMode) {
          onConfirmFirstLockAndStart(strictNoCancelSelected)
          onStartLockNowUntilClockTime(untilHour, untilMinute, strictNoCancelSelected)
        } else {
          onConfirmFirstLockAndStart(strictNoCancelSelected)
        }
      },
      onDismissNo = { showFirstLockDialog = false },
    )
  }

  if (showUntilTimePicker) {
    val pickerState =
      rememberTimePickerState(
        initialHour = untilHour,
        initialMinute = untilMinute,
        is24Hour = is24Hour,
      )
    AlertDialog(
      onDismissRequest = { showUntilTimePicker = false },
      title = { Text("Lock Until Clock Time") },
      text = { TimePicker(state = pickerState) },
      confirmButton = {
        Button(
          onClick = {
            untilHour = pickerState.hour
            untilMinute = pickerState.minute
            useClockTimeMode = true
            showUntilTimePicker = false
          }
        ) {
          Text("Set Time")
        }
      },
      dismissButton = {
        TextButton(onClick = { showUntilTimePicker = false }) { Text("Cancel") }
      },
    )
  }

  if (showCustomDurationDialog) {
    CustomDurationDialog(
      initialMinutes = uiState.selectedDurationMinutes,
      allowExtendedDays = allowExtended,
      maxDurationMinutes = maxDurationMinutes,
      onOpenAdvancedSettings = {
        showCustomDurationDialog = false
        onOpenAdvancedSettings()
      },
      onDismiss = { showCustomDurationDialog = false },
      onConfirm = { totalMinutes ->
        onDurationChange(totalMinutes)
        useClockTimeMode = false
        showCustomDurationDialog = false
      },
    )
  }
}

@Composable
private fun CustomDurationDialog(
  initialMinutes: Int,
  allowExtendedDays: Boolean,
  maxDurationMinutes: Int,
  onOpenAdvancedSettings: () -> Unit,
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
  val isOverCap = rawTotalMinutes > maxDurationMinutes

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Custom Lock Duration",
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text =
            if (allowExtendedDays) {
              "Choose exact days, hours, and minutes (up to 30 days)."
            } else {
              "Choose exact hours and minutes (up to 24 hours)."
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (allowExtendedDays) {
            DurationUnitStepper(
              label = "Days",
              value = days,
              maxValue = 30,
              onValueChange = { days = it },
              testTagPrefix = "custom_days",
              modifier = Modifier.weight(1f),
            )
          }
          DurationUnitStepper(
            label = "Hours",
            value = hours,
            maxValue = if (allowExtendedDays) 23 else 24,
            onValueChange = { hours = it },
            testTagPrefix = "custom_hours",
            modifier = Modifier.weight(1f),
          )
          DurationUnitStepper(
            label = "Minutes",
            value = minutes,
            maxValue = 59,
            onValueChange = { minutes = it },
            testTagPrefix = "custom_minutes",
            modifier = Modifier.weight(1f),
          )
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color =
            if (rawTotalMinutes == 0) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text =
                if (rawTotalMinutes == 0) "Enter at least 1 minute"
                else "Lock time: ${formatDurationHuman(clampedTotalMinutes)}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color =
                if (rawTotalMinutes == 0) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (isOverCap) {
              Text(
                text = "Capped at maximum (${formatDurationHuman(maxDurationMinutes)}).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
            }
          }
        }

        if (!allowExtendedDays) {
          Surface(
            onClick = onOpenAdvancedSettings,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier =
              Modifier.fillMaxWidth().testTag("custom_dialog_advanced_settings_link"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text(
                  text = "Need multi-day locks (up to 30 days)?",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "Enable in Settings → Advanced Settings",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Advanced Settings",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(clampedTotalMinutes.coerceAtLeast(1)) },
        enabled = clampedTotalMinutes >= 1,
        modifier = Modifier.testTag("confirm_custom_duration_button"),
      ) {
        SingleLineFitText(text = "Set Duration")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("cancel_custom_duration_button"),
      ) {
        Text("Cancel")
      }
    },
  )
}

@Composable
internal fun DurationUnitStepper(
  label: String,
  value: Int,
  maxValue: Int,
  onValueChange: (Int) -> Unit,
  testTagPrefix: String,
  modifier: Modifier = Modifier,
) {
  var textState by remember(value) { mutableStateOf(value.toString()) }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      SingleLineFitText(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      IconButton(
        onClick = { onValueChange((value + 1).coerceAtMost(maxValue)) },
        modifier = Modifier.size(48.dp).testTag("${testTagPrefix}_plus"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "Increase $label")
      }
      BasicTextField(
        value = textState,
        onValueChange = { raw ->
          val digits = raw.filter { it.isDigit() }.take(2)
          textState = digits
          val parsed = digits.toIntOrNull()
          if (parsed != null) {
            onValueChange(parsed.coerceIn(0, maxValue))
          } else if (digits.isEmpty()) {
            onValueChange(0)
          }
        },
        singleLine = true,
        textStyle =
          MaterialTheme.typography.headlineSmall.copy(
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
          ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("${testTagPrefix}_input"),
      )
      IconButton(
        onClick = { onValueChange((value - 1).coerceAtLeast(0)) },
        modifier = Modifier.size(48.dp).testTag("${testTagPrefix}_minus"),
      ) {
        Icon(Icons.Filled.Remove, contentDescription = "Decrease $label")
      }
    }
  }
}

@Composable
private fun LockCountdownText(endTimeMillis: Long) {
  val formatted by
    produceState(
      initialValue = formatRemainingMillis((endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)),
      key1 = endTimeMillis,
    ) {
      while (true) {
        val rem = (endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        value = formatRemainingMillis(rem)
        if (rem == 0L) break
        delay(1000L)
      }
    }

  SingleLineFitText(
    text = formatted,
    style = MaterialTheme.typography.displayLarge,
    color = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.testTag("active_countdown_text"),
  )
}

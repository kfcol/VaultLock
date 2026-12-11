package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.VaultLockPreferences

private data class TutorialPoint(
  val lead: String,
  val detail: String,
)

private data class TutorialStep(
  val icon: ImageVector,
  val title: String,
  val summary: String,
  val points: List<TutorialPoint>,
)

// MAINTENANCE NOTE: Keep TUTORIAL_STEPS, WikiCatalog, and ChangelogCatalog updated together
// whenever features, tabs, permissions, or settings locations change.
private val TUTORIAL_STEPS =
  listOf(
    TutorialStep(
      icon = Icons.Filled.Build,
      title = "Setup & Permissions",
      summary = "Grant local permissions so Allagí can enforce locks reliably offline.",
      points =
        listOf(
          TutorialPoint("Accessibility & Notifications", "Detects foreground apps during locks and shows your countdown & Allowed Drawer."),
          TutorialPoint("Optional Guards", "Add Device Admin (blocks Face Unlock while locked), Usage Access (screen time stats), and Unrestricted battery."),
          TutorialPoint("Android 13+ Tip", "If Accessibility is grayed out after sideloading, tap the 3-dot menu in App Info → Allow restricted settings."),
        ),
    ),
    TutorialStep(
      icon = Icons.AutoMirrored.Filled.FormatListBulleted,
      title = "Allowlists, Blocklists & Budgets",
      summary = "Build reusable app lists with optional budgets, Pause-to-Open & color tags.",
      points =
        listOf(
          TutorialPoint("Allowlist & Blocklist", "Choose strict lockouts, specific app blocking, or calming Pause-to-Open delays with optional daily budgets."),
          TutorialPoint("Flexible Actions", "Default locks the phone screen outside allowed apps, or choose Drawer-redirect / Locked Popup + Drawer in Preferences."),
          TutorialPoint("Fast Picker & Organize", "Search with highlighted match arrows, sort by Most Used / A–Z, and hold cards to reorder or multi-select delete."),
        ),
    ),
    TutorialStep(
      icon = Icons.Filled.Lock,
      title = "Quick Lock, Presets & Widgets",
      summary = "Start instant focus locks with Focus Presets, Strict No-Cancel & 5 widgets.",
      points =
        listOf(
          TutorialPoint("Strict No-Cancel & Extend", "Enable Strict No-Cancel for unbreakable commitment locks, or extend normal sessions while unlocked."),
          TutorialPoint("Swipe or Jump", "Swipe sideways between the 5 main tabs, or tap any bottom bar button to jump immediately."),
          TutorialPoint("Widgets & Quick Tile", "Launch locks from 5 configurable home screen widgets or the Android Quick Settings tile."),
        ),
    ),
    TutorialStep(
      icon = Icons.Filled.Schedule,
      title = "Schedules, Filters & Contexts",
      summary = "Automate recurring windows, Vacation Pause, web filters & smart triggers.",
      points =
        listOf(
          TutorialPoint("Smart Schedules", "Attach lists, enable exact pre-schedule reminders, Skip Next occurrence, or Vacation Pause anytime."),
          TutorialPoint("Filters & Contexts", "Block Shorts/Reels & domains offline, or auto-lock via Wi-Fi, GPS geofences, NFC, QR & charging."),
          TutorialPoint("Safeguards & Reorder", "Hold schedule cards to drag into custom order or multi-select delete; active schedules must be turned off first."),
        ),
    ),
    TutorialStep(
      icon = Icons.Filled.ViewList,
      title = "Allowed Apps Drawer & HUD",
      summary = "Open only your approved apps during strict Allowlist locks.",
      points =
        listOf(
          TutorialPoint("Notification & Floating Button", "Always reachable from your lock notification—plus an optional draggable Floating Button in Cosmetics."),
          TutorialPoint("Folders, Clock & Speed Dial", "Customize per-list folders, hide utility apps, and toggle clock, battery, flashlight & speed-dial contacts."),
        ),
    ),
    TutorialStep(
      icon = Icons.Filled.QueryStats,
      title = "Stats, Heat Map & Records",
      summary = "Track focus streaks, 12-week heat map, personal bests & screen time.",
      points =
        listOf(
          TutorialPoint("Clean Dashboard + Details", "Tap View Heat Map & Records on demand to view your 12-week activity grid and personal milestones."),
          TutorialPoint("Tracked Apps Filter", "All apps (including Allagí) count by default—switch off any app to exclude it from your donut chart."),
        ),
    ),
    TutorialStep(
      icon = Icons.Filled.Palette,
      title = "Preferences, Accountability & Wiki",
      summary = "Personalize Allagí, harden active locks, and explore the full guide.",
      points =
        listOf(
          TutorialPoint("Passwords & Partner NFC/QR", "Set a Deactivation Password or Accountability Lock (with bindable NFC chips & QR keys, notification snoozing & tamper audit)."),
          TutorialPoint("Preferences, Cosmetics & Backups", "Use Settings → Preferences for convenience toggles, Cosmetics for 6 themes & 22 custom icons, plus CSV logs & JSON backups."),
          TutorialPoint("Built-In App Wiki", "Need deeper steps later? Open the searchable App Wiki anytime in Settings or Device Setup—with clickable links straight to every setting."),
        ),
    ),
  )

@Composable
fun WelcomeTutorialPromptDialog(
  onConfirmTutorialYes: () -> Unit,
  onDeclineTutorialNo: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDeclineTutorialNo,
    icon = {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
      ) {
        Icon(
          imageVector = Icons.Filled.School,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(26.dp),
        )
      }
    },
    title = {
      Text(
        text = "Welcome to Allagí",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text =
            "Keep focus effortless: lock distractions behind your Allowed Drawer, or block only specific apps on your own schedule.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Want a quick 7-step tour of the essentials? (You can also open the full App Wiki anytime in Settings.)",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirmTutorialYes,
        modifier = Modifier.testTag("welcome_tutorial_yes_button"),
      ) {
        SingleLineFitText(text = "Show Tour")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDeclineTutorialNo,
        modifier = Modifier.testTag("welcome_tutorial_no_button"),
      ) {
        SingleLineFitText(text = "Skip")
      }
    },
  )
}

@Composable
fun AppTutorialDialog(
  onDismiss: () -> Unit,
  onOpenWiki: (() -> Unit)? = null,
) {
  var stepIndex by remember { mutableIntStateOf(0) }
  val step = TUTORIAL_STEPS[stepIndex]
  val isLast = stepIndex == TUTORIAL_STEPS.lastIndex

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
      ) {
        Icon(
          imageVector = step.icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(26.dp),
        )
      }
    },
    title = {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = "STEP ${stepIndex + 1} OF ${TUTORIAL_STEPS.size}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = step.title,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TUTORIAL_STEPS.indices.forEach { idx ->
            Box(
              modifier =
                Modifier.size(width = if (idx == stepIndex) 22.dp else 8.dp, height = 5.dp)
                  .clip(CircleShape)
                  .background(
                    if (idx <= stepIndex) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                  )
            )
          }
        }
      }
    },
    text = {
      AnimatedContent(
        targetState = stepIndex,
        transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(140))) },
        label = "tutorial_step_content",
      ) { currentIdx ->
        val currentStep = TUTORIAL_STEPS[currentIdx]
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = currentStep.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              currentStep.points.forEach { point ->
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Box(
                    modifier =
                      Modifier.padding(top = 7.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                  )
                  Text(
                    text =
                      buildAnnotatedString {
                        withStyle(
                          SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                          )
                        ) {
                          append("${point.lead}: ")
                        }
                        append(point.detail)
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
          if (currentIdx == TUTORIAL_STEPS.lastIndex && onOpenWiki != null) {
            OutlinedButton(
              onClick = {
                onDismiss()
                onOpenWiki()
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("tutorial_open_wiki_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.MenuBook,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.size(8.dp))
              SingleLineFitText(text = "Open Full App Wiki")
            }
          }
          Spacer(Modifier.height(2.dp))
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isLast) onDismiss() else stepIndex++
        },
        modifier = Modifier.testTag("tutorial_next_button"),
      ) {
        SingleLineFitText(text = if (isLast) "Done" else "Next")
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (stepIndex > 0) {
          TextButton(
            onClick = { stepIndex-- },
            modifier = Modifier.testTag("tutorial_prev_button"),
          ) {
            SingleLineFitText(text = "Back")
          }
        } else {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("tutorial_skip_button"),
          ) {
            SingleLineFitText(text = "Close")
          }
        }
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InitialLockSettingsDialog(
  initialPreferences: VaultLockPreferences,
  isDeviceAdminEnabled: Boolean,
  onSaveSettings: (
    allowEmergencyAndKeyboards: Boolean,
    disableFaceUnlockWhileLocked: Boolean,
    guardAndroidSettings: Boolean,
    lockAtScheduleStart: Boolean,
    delayScheduleLockUntilAppCloses: Boolean,
    warnZeroAllowedApps: Boolean,
    preLockDelaySeconds: Int,
  ) -> Unit,
  onOpenSetup: () -> Unit,
  onKeepDefaults: () -> Unit,
) {
  var allowEmergencyAndKeyboards by remember {
    mutableStateOf(initialPreferences.allowEmergencyAndKeyboards)
  }
  var disableFaceUnlockWhileLocked by remember {
    mutableStateOf(initialPreferences.disableFaceUnlockWhileLocked)
  }
  var guardAndroidSettings by remember {
    mutableStateOf(initialPreferences.guardAndroidSettings)
  }
  var lockAtScheduleStart by remember {
    mutableStateOf(initialPreferences.lockAtScheduleStart)
  }
  var delayScheduleLockUntilAppCloses by remember {
    mutableStateOf(initialPreferences.delayScheduleLockUntilAppCloses)
  }
  var warnZeroAllowedApps by remember {
    mutableStateOf(initialPreferences.warnZeroAllowedApps)
  }
  var preLockDelaySeconds by remember {
    mutableIntStateOf(initialPreferences.preLockDelaySeconds)
  }

  AlertDialog(
    onDismissRequest = onKeepDefaults,
    icon = {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
      ) {
        Icon(
          imageVector = Icons.Filled.Security,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(26.dp),
        )
      }
    },
    title = {
      Text(
        text = "Configure Lock Settings",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Review and adjust your lock behavior settings below. You can change any of these anytime in Settings → Preferences or Advanced Settings.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SetupSettingToggleRow(
          title = "Disable Face Unlock while locked",
          subtitle = "Uses Device Guard to require your PIN, pattern, or password instead of Face Unlock during active locks.",
          checked = disableFaceUnlockWhileLocked,
          testTag = "initial_setup_disable_face_unlock",
          onCheckedChange = { disableFaceUnlockWhileLocked = it },
        )

        if (disableFaceUnlockWhileLocked && !isDeviceAdminEnabled) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Requires Device Admin enabled in Setup.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f),
              )
              OutlinedButton(
                onClick = onOpenSetup,
                shape = RoundedCornerShape(8.dp),
              ) {
                SingleLineFitText(text = "Setup", style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        SetupSettingToggleRow(
          title = "Guard Android Settings during lock",
          subtitle = "Strictly blocks Android System Settings while a lock is active.",
          checked = guardAndroidSettings,
          testTag = "initial_setup_guard_settings",
          onCheckedChange = { guardAndroidSettings = it },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        SetupSettingToggleRow(
          title = "Allow Emergency Calls & Keyboards",
          subtitle = "Automatically exempts emergency calls, dialer apps, and active keyboards.",
          checked = allowEmergencyAndKeyboards,
          testTag = "initial_setup_emergency_keyboards",
          onCheckedChange = { allowEmergencyAndKeyboards = it },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        SetupSettingToggleRow(
          title = "Lock right at schedule start time",
          subtitle = "Immediately locks the screen when a scheduled focus window begins.",
          checked = lockAtScheduleStart,
          testTag = "initial_setup_lock_at_schedule_start",
          onCheckedChange = { lockAtScheduleStart = it },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        SetupSettingToggleRow(
          title = "Wait to lock until app closes",
          subtitle = "If enabling an already-active schedule, wait until you leave Allagí before locking.",
          checked = delayScheduleLockUntilAppCloses,
          testTag = "initial_setup_delay_schedule_lock",
          onCheckedChange = { delayScheduleLockUntilAppCloses = it },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        SetupSettingToggleRow(
          title = "Warn on zero allowed apps",
          subtitle = "Confirm before starting a lock or schedule with 0 selected apps.",
          checked = warnZeroAllowedApps,
          testTag = "initial_setup_warn_zero_allowed",
          onCheckedChange = { warnZeroAllowedApps = it },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Pre-Lock Countdown Delay",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Brief grace timer before Lock Now engages.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(0, 5, 10, 15, 30).forEach { seconds ->
              FilterChip(
                selected = preLockDelaySeconds == seconds,
                onClick = { preLockDelaySeconds = seconds },
                label = { Text(if (seconds == 0) "Off" else "${seconds}s") },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                modifier = Modifier.testTag("initial_setup_delay_${seconds}s"),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSaveSettings(
            allowEmergencyAndKeyboards,
            disableFaceUnlockWhileLocked,
            guardAndroidSettings,
            lockAtScheduleStart,
            delayScheduleLockUntilAppCloses,
            warnZeroAllowedApps,
            preLockDelaySeconds,
          )
        },
        modifier = Modifier.testTag("initial_setup_save_button"),
      ) {
        SingleLineFitText(text = "Save Settings")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onKeepDefaults,
        modifier = Modifier.testTag("initial_setup_keep_defaults_button"),
      ) {
        SingleLineFitText(text = "Keep Defaults")
      }
    },
  )
}

@Composable
private fun SetupSettingToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

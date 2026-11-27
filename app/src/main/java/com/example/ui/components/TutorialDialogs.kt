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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class TutorialStep(
  val icon: ImageVector,
  val title: String,
  val body: String,
  val tip: String,
)

private val TUTORIAL_STEPS =
  listOf(
    TutorialStep(
      icon = Icons.Filled.Build,
      title = "1. Complete Required Setup",
      body =
        "Accessibility Service and Notifications are required: Accessibility detects blocked apps and locks the screen, while Notifications keep your live countdown, Allowed Apps shortcut, and reminders visible. Device Admin is required on Android 7–8 to lock the screen, and recommended on Android 9+ to block accidental uninstall.",
      tip = "Setup prompts appear on Lock & Schedules until required enforcement permissions are ready, and Setup remains in Settings anytime.",
    ),
    TutorialStep(
      icon = Icons.Filled.Lock,
      title = "2. Lock Now, Countdown & Extend",
      body =
        "Pick a quick preset (customizable in Advanced Settings) or tap Custom for exact Hours & Minutes (plus Days when Multi-Day Locks is enabled). A brief 10-second pre-lock countdown lets you cancel if tapped accidentally, and you can add +15m, +1h, or +1d while locked.",
      tip = "Add the Quick Settings tile or 1×1 / 3×1 Home Widgets from Settings → Quick Tile & Home Widgets.",
    ),
    TutorialStep(
      icon = Icons.Filled.Apps,
      title = "3. Choose Allowed Apps",
      body =
        "Emergency Calls, Dialers, and Keyboards are pre-allowed by default so you aren't locked out of calling or typing. Any other apps must be added in Allowlist—you'll also get a warning before starting a lock with zero chosen apps.",
      tip = "Turn on 'Separate Lock Now & Scheduled allowlists' or enable Custom App Profiles per schedule for tailored app sets.",
    ),
    TutorialStep(
      icon = Icons.Filled.Schedule,
      title = "4. Schedules & Deactivation Password",
      body =
        "Create recurring focus or bedtime windows (even overnight across midnight) with pre-lock reminders and optional per-schedule app profiles. Set a Deactivation Password in Settings to unlock early or guard active locks.",
      tip = "Turn on 'Guard Android Settings during lock' in Advanced Settings for extra tamper resistance.",
    ),
    TutorialStep(
      icon = Icons.Filled.Tune,
      title = "5. Drawer Layout, Themes & Backups",
      body =
        "Customize Notification Drawer folders, hidden apps, and auto-sorting in Settings. Choose from 5 themes (including Warm Bedtime and AMOLED) and export your entire setup as a JSON backup anytime.",
      tip = "Hidden apps remain usable via the subtle 'Unhide apps' button at the bottom of the drawer.",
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
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text =
            "Allagí is a strict hardware screen-lock focus guard. When a lock or schedule is active, only apps you explicitly allow can be used through the Allowed Drawer — opening anything else sends you Home and locks the screen.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Would you like to view a quick optional tutorial before you start?",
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
        Text("Yes, Show Tutorial")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDeclineTutorialNo,
        modifier = Modifier.testTag("welcome_tutorial_no_button"),
      ) {
        Text("No, Thanks")
      }
    },
  )
}

@Composable
fun AppTutorialDialog(
  onDismiss: () -> Unit,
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
          text = step.title,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TUTORIAL_STEPS.indices.forEach { idx ->
            Box(
              modifier =
                Modifier.height(5.dp)
                  .size(width = if (idx == stepIndex) 22.dp else 8.dp, height = 5.dp)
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
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = currentStep.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = currentStep.tip,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(12.dp),
            )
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
        Text(if (isLast) "Done" else "Next")
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (stepIndex > 0) {
          TextButton(
            onClick = { stepIndex-- },
            modifier = Modifier.testTag("tutorial_prev_button"),
          ) {
            Text("Back")
          }
        } else {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("tutorial_skip_button"),
          ) {
            Text("Close")
          }
        }
      }
    },
  )
}


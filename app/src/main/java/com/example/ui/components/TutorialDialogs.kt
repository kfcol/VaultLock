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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import com.example.domain.EnforcementLevel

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

// Keep this list updated whenever core features, tabs, or settings locations change.
private val TUTORIAL_STEPS =
  listOf(
    TutorialStep(
      icon = Icons.Filled.Build,
      title = "Quick Setup",
      summary = "Grant core permissions once so Allagí can enforce your focus locks.",
      points =
        listOf(
          TutorialPoint("Accessibility & Notifications", "Required to lock blocked apps and show your Allowed Drawer."),
          TutorialPoint("Device Admin", "Disables Face Unlock while locked and blocks accidental uninstall."),
          TutorialPoint("Smart Reminders", "Incomplete setup stays pinned at the top of Settings until ready."),
        ),
    ),
    TutorialStep(
      icon = Icons.Filled.Lock,
      title = "Two Ways to Lock",
      summary = "Start a quick lock anytime with either an Allowlist or Blocklist.",
      points =
        listOf(
          TutorialPoint("Allowlist vs. Blocklist", "Allow only picked apps, or block only specific distracting apps."),
          TutorialPoint("Timers & Extend", "Tap a preset or Custom duration; add +15m, +1h, or +1d mid-lock."),
          TutorialPoint("Cancel & Quick Launch", "Undo during the 10s countdown, or start via Quick Tile & Widgets."),
        ),
    ),
    TutorialStep(
      icon = Icons.Filled.Schedule,
      title = "Schedules & Protection",
      summary = "Automate recurring focus windows and keep locks tamper-resistant.",
      points =
        listOf(
          TutorialPoint("Schedules", "Set daily or overnight windows with optional per-schedule app lists."),
          TutorialPoint("Deactivation Password", "Set a code in Advanced Settings to stop active locks or unlock early."),
          TutorialPoint("Built-in Safety", "Calls & keyboards stay allowed by default, and locks survive reboots."),
        ),
    ),
    TutorialStep(
      icon = Icons.Filled.QueryStats,
      title = "Stats & Milestones",
      summary = "See your streaks, consistency, and time saved in the Stats tab.",
      points =
        listOf(
          TutorialPoint("Streaks & Consistency", "Track focus days, blocked taps, and unbroken schedule streaks."),
          TutorialPoint("App Breakdown", "Enable Usage Access to view per-app screen-time percentages."),
          TutorialPoint("Before vs. After", "Compare your pre-Allagí daily average against your current usage."),
        ),
    ),
    TutorialStep(
      icon = Icons.Filled.Palette,
      title = "Cosmetics, Rules & Backups",
      summary = "Customize your drawer, themes, advanced rules, and backups in Settings.",
      points =
        listOf(
          TutorialPoint("Cosmetics", "Organize folders, customize quick presets, split Lock/Schedule lists & pick themes."),
          TutorialPoint("Advanced Settings", "Adjust enforcement levels, password rules, multi-day caps & Settings Guard."),
          TutorialPoint("JSON Backups", "Export and restore your schedules, app lists, folders, and stats anytime."),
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
            text = "Want a 30-second tour of the essentials?",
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

@Composable
fun EnforcementSetupDialog(
  onSelectLevel: (EnforcementLevel) -> Unit,
  onSkip: () -> Unit,
) {
  var selectedLevel by remember { mutableStateOf(EnforcementLevel.BALANCED) }

  AlertDialog(
    onDismissRequest = onSkip,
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
        text = "Choose Enforcement Level",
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
          text = "Pick how strict your locks should feel. You can fine-tune every rule anytime in Settings → Advanced Settings.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        EnforcementLevel.entries.forEach { level ->
          val isSelected = selectedLevel == level
          Surface(
            onClick = { selectedLevel = level },
            shape = RoundedCornerShape(14.dp),
            color =
              if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            border =
              BorderStroke(
                width = if (isSelected) 2.dp else 1.dp,
                color =
                  if (isSelected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier = Modifier.fillMaxWidth().testTag("enforcement_level_option_${level.name.lowercase()}"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  RadioButton(
                    selected = isSelected,
                    onClick = { selectedLevel = level },
                  )
                  Text(
                    text = level.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
                StatusPill(
                  text = level.badge,
                  containerColor =
                    if (level == EnforcementLevel.BALANCED) MaterialTheme.colorScheme.secondaryContainer
                    else if (level == EnforcementLevel.STRICT) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                  contentColor =
                    if (level == EnforcementLevel.BALANCED) MaterialTheme.colorScheme.onSecondaryContainer
                    else if (level == EnforcementLevel.STRICT) MaterialTheme.colorScheme.onTertiaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Text(
                text = level.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              level.bulletPoints.forEach { bullet ->
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint =
                      if (isSelected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp),
                  )
                  Text(
                    text = bullet,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSelectLevel(selectedLevel) },
        modifier = Modifier.testTag("enforcement_setup_confirm_button"),
      ) {
        SingleLineFitText(text = "Apply ${selectedLevel.title}")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onSkip,
        modifier = Modifier.testTag("enforcement_setup_skip_button"),
      ) {
        SingleLineFitText(text = "Keep Defaults")
      }
    },
  )
}

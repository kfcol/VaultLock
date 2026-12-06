package com.example.ui.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.VaultLockApp
import com.example.data.VaultLockPreferences
import com.example.domain.DEFAULT_QUICK_LOCK_DURATION_MINUTES
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.formatDurationCompact
import com.example.domain.formatDurationHuman
import com.example.ui.screens.DurationUnitStepper
import com.example.ui.theme.VaultLockTheme
import kotlinx.coroutines.launch

class WidgetConfigureActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setResult(RESULT_CANCELED)

    val appWidgetId =
      intent?.getIntExtra(
        AppWidgetManager.EXTRA_APPWIDGET_ID,
        AppWidgetManager.INVALID_APPWIDGET_ID,
      ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

    if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
      finish()
      return
    }

    val existingConfig = WidgetConfigStore.getConfig(this, appWidgetId)
    val app = application as VaultLockApp

    setContent {
      val prefsOrNull by
        app.repository.preferencesFlow.collectAsStateWithLifecycle(initialValue = null)
      val prefs = prefsOrNull ?: VaultLockPreferences()
      val scope = rememberCoroutineScope()

      VaultLockTheme(
        appTheme = prefs.appTheme,
        followSystemTheme = prefs.followSystemTheme,
        customThemePalette = prefs.customThemePalette,
      ) {
        if (prefsOrNull == null) {
          Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
          ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding))
          }
        } else {
          WidgetConfigureScreen(
            initialConfig = existingConfig,
            preferences = prefs,
            onCancel = { finish() },
            onSave = { config ->
              WidgetConfigStore.saveConfig(this, appWidgetId, config)
              scope.launch {
                VaultLockWidgetUpdater.refreshAllNow(this@WidgetConfigureActivity)
                val resultIntent =
                  Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                setResult(RESULT_OK, resultIntent)
                finish()
              }
            },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetConfigureScreen(
  initialConfig: WidgetConfig,
  preferences: VaultLockPreferences,
  onCancel: () -> Unit,
  onSave: (WidgetConfig) -> Unit,
) {
  var selectedMode by remember { mutableStateOf(initialConfig.tapMode) }
  val maxDuration =
    if (preferences.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
    else STANDARD_MAX_DURATION_MINUTES
  val initialEffectiveDuration =
    remember(initialConfig.durationMinutes, preferences.allowExtendedLockDuration) {
      WidgetConfigStore.resolveEffectiveDurationMinutes(
        configuredMinutes = initialConfig.durationMinutes,
        allowExtendedDuration = preferences.allowExtendedLockDuration,
      )
    }
  var selectedMinutes by remember {
    mutableIntStateOf(initialEffectiveDuration)
  }
  val presets =
    remember(preferences.customDurationPresets, maxDuration) {
      preferences.customDurationPresets.filter { it in 1..maxDuration }.ifEmpty { listOf(15, 30, 60) }
    }
  var showCustomEditor by remember {
    mutableStateOf(initialEffectiveDuration !in presets)
  }

  LaunchedEffect(preferences.allowExtendedLockDuration, presets) {
    if (!preferences.allowExtendedLockDuration && selectedMinutes > STANDARD_MAX_DURATION_MINUTES) {
      selectedMinutes = DEFAULT_QUICK_LOCK_DURATION_MINUTES
      showCustomEditor = DEFAULT_QUICK_LOCK_DURATION_MINUTES !in presets
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 560.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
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
              imageVector = Icons.Filled.Widgets,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column {
              Text(
                text = "Configure Widget",
                style = MaterialTheme.typography.headlineSmall,
              )
              Text(
                text = "Choose what tapping this home screen button does",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(onClick = onCancel) {
            Icon(Icons.Filled.Close, contentDescription = "Cancel")
          }
        }

        // Option 1: Open Quick Duration Menu
        Surface(
          shape = MaterialTheme.shapes.large,
          color =
            if (selectedMode == WidgetTapMode.OPEN_MENU)
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              width = if (selectedMode == WidgetTapMode.OPEN_MENU) 2.dp else 1.dp,
              color =
                if (selectedMode == WidgetTapMode.OPEN_MENU) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
            ),
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.large)
              .clickable { selectedMode = WidgetTapMode.OPEN_MENU }
              .testTag("widget_mode_menu_option"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            RadioButton(
              selected = selectedMode == WidgetTapMode.OPEN_MENU,
              onClick = { selectedMode = WidgetTapMode.OPEN_MENU },
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Open Quick Duration Menu",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "Tapping the widget pops up a compact menu on screen so you can pick a preset or custom lock time before locking.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Option 2: Pre-Configured Instant Lock
        Surface(
          shape = MaterialTheme.shapes.large,
          color =
            if (selectedMode == WidgetTapMode.INSTANT_LOCK)
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              width = if (selectedMode == WidgetTapMode.INSTANT_LOCK) 2.dp else 1.dp,
              color =
                if (selectedMode == WidgetTapMode.INSTANT_LOCK) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
            ),
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.large)
              .clickable { selectedMode = WidgetTapMode.INSTANT_LOCK }
              .testTag("widget_mode_instant_option"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              RadioButton(
                selected = selectedMode == WidgetTapMode.INSTANT_LOCK,
                onClick = { selectedMode = WidgetTapMode.INSTANT_LOCK },
              )
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "Pre-Configured Instant Lock",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text =
                    "Tapping the widget immediately locks your phone for a fixed amount of time.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            AnimatedVisibility(
              visible = selectedMode == WidgetTapMode.INSTANT_LOCK,
              enter = fadeIn() + expandVertically(),
              exit = fadeOut() + shrinkVertically(),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  for (preset in presets) {
                    FilterChip(
                      selected = !showCustomEditor && selectedMinutes == preset,
                      onClick = {
                        selectedMinutes = preset
                        showCustomEditor = false
                      },
                      label = { Text(formatDurationCompact(preset)) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                          selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                      modifier = Modifier.testTag("widget_preset_${preset}m"),
                    )
                  }
                  FilterChip(
                    selected = showCustomEditor,
                    onClick = { showCustomEditor = !showCustomEditor },
                    leadingIcon = {
                      Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    },
                    label = {
                      Text(
                        if (selectedMinutes !in presets) "Custom (${formatDurationHuman(selectedMinutes)})"
                        else "Custom"
                      )
                    },
                  )
                }

                AnimatedVisibility(visible = showCustomEditor) {
                  val allowDays = preferences.allowExtendedLockDuration
                  val days = if (allowDays) (selectedMinutes / STANDARD_MAX_DURATION_MINUTES).coerceIn(0, 30) else 0
                  val rem = if (allowDays) selectedMinutes % STANDARD_MAX_DURATION_MINUTES else selectedMinutes
                  val hrs = if (allowDays) (rem / 60).coerceIn(0, 23) else (rem / 60).coerceIn(0, 24)
                  val mins = (rem % 60).coerceIn(0, 59)

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    if (allowDays) {
                      DurationUnitStepper(
                        label = "Days",
                        value = days,
                        maxValue = 30,
                        onValueChange = { d ->
                          selectedMinutes =
                            (d * STANDARD_MAX_DURATION_MINUTES + hrs * 60 + mins)
                              .coerceIn(1, maxDuration)
                        },
                        testTagPrefix = "widget_custom_days",
                        modifier = Modifier.weight(1f),
                      )
                    }
                    DurationUnitStepper(
                      label = "Hours",
                      value = hrs,
                      maxValue = if (allowDays) 23 else 24,
                      onValueChange = { h ->
                        selectedMinutes =
                          ((if (allowDays) days * STANDARD_MAX_DURATION_MINUTES else 0) +
                            h * 60 +
                            mins)
                            .coerceIn(1, maxDuration)
                      },
                      testTagPrefix = "widget_custom_hours",
                      modifier = Modifier.weight(1f),
                    )
                    DurationUnitStepper(
                      label = "Minutes",
                      value = mins,
                      maxValue = 59,
                      onValueChange = { m ->
                        selectedMinutes =
                          ((if (allowDays) days * STANDARD_MAX_DURATION_MINUTES else 0) +
                            hrs * 60 +
                            m)
                            .coerceIn(1, maxDuration)
                      },
                      testTagPrefix = "widget_custom_minutes",
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }
          }
        }

        // Preview card
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column {
              Text(
                text = "Widget Label Preview",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text =
                  if (selectedMode == WidgetTapMode.OPEN_MENU) {
                    "Allagí Quick Lock • Menu"
                  } else {
                    "Lock ${formatDurationHuman(selectedMinutes)} • Instant"
                  },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }

        Spacer(Modifier.height(4.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(50.dp),
          ) {
            Text("Cancel")
          }
          Button(
            onClick = {
              onSave(
                WidgetConfig(
                  tapMode = selectedMode,
                  durationMinutes = selectedMinutes.coerceIn(1, maxDuration),
                )
              )
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(50.dp).testTag("widget_save_config_button"),
          ) {
            Text("Save Widget")
          }
        }
      }
    }
  }
}

package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AccountabilityCooldownConfig
import com.example.domain.AccountabilityCooldownPreset
import com.example.domain.CooldownTimeUnit
import com.example.ui.screens.SettingsToggleRow

/**
 * Customizable Wrong-Attempt Cooldown card rendered inside the dedicated Accountability Lock page.
 *
 * Supports presets plus typed custom durations (number input + Sec / Min / Hr selector) per tier.
 * Enforces a bounded repeating maximum delay (hard ceiling: 24 hours / 86,400s) so delays never
 * escalate infinitely after accidental typos.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountabilityCooldownCard(
  config: AccountabilityCooldownConfig,
  controlsEnabled: Boolean,
  isHighlighted: Boolean,
  onUpdateConfig: (AccountabilityCooldownConfig) -> Unit,
  modifier: Modifier = Modifier,
) {
  val safe = remember(config) { config.sanitized() }
  val matchedPreset = remember(safe) { safe.matchingPreset() }
  var customExpanded by remember { mutableStateOf(matchedPreset == null) }

  LaunchedEffect(matchedPreset) {
    if (matchedPreset == null) {
      customExpanded = true
    }
  }

  val cardBorder by
    animateColorAsState(
      targetValue =
        when {
          isHighlighted -> MaterialTheme.colorScheme.primary
          controlsEnabled && safe.enabled -> MaterialTheme.colorScheme.outlineVariant
          else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        },
      animationSpec = tween(220),
      label = "acc_cooldown_card_border",
    )

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, cardBorder),
    modifier = modifier.fillMaxWidth().testTag("accountability_cooldown_card"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(16.dp)
          .alpha(if (controlsEnabled) 1f else 0.55f),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Timer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Wrong-Attempt Cooldown",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        StatusPill(
          text =
            if (safe.enabled) {
              "CAP ${AccountabilityCooldownConfig.formatCooldownDuration(safe.maxSeconds).uppercase()}"
            } else {
              "OFF"
            },
          containerColor =
            if (safe.enabled) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor =
            if (safe.enabled) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      SettingsToggleRow(
        title = "Enable repeating cooldown delays",
        subtitle =
          "Slows down rapid wrong password guesses and saves progress across app restarts. Once your longest delay is reached, it repeats instead of growing forever.",
        checked = safe.enabled,
        enabled = controlsEnabled,
        testTag = "toggle_accountability_cooldown",
        onCheckedChange = { enabled -> onUpdateConfig(safe.copy(enabled = enabled)) },
      )

      AnimatedVisibility(
        visible = safe.enabled,
        enter =
          expandVertically(
            animationSpec = tween(260, easing = FastOutSlowInEasing),
            expandFrom = Alignment.Top,
            clip = true,
          ) + fadeIn(tween(200, easing = FastOutSlowInEasing)),
        exit =
          shrinkVertically(
            animationSpec = tween(220, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.Top,
            clip = true,
          ) + fadeOut(tween(150, easing = FastOutSlowInEasing)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

          // Free attempts before delay starts
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Free attempts before delay starts",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Allows simple typos with no wait time before Tier 1 delay kicks in.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              AccountabilityCooldownConfig.FREE_ATTEMPT_OPTIONS.forEach { count ->
                FilterChip(
                  selected = safe.freeAttempts == count,
                  enabled = controlsEnabled,
                  onClick = { onUpdateConfig(safe.copy(freeAttempts = count)) },
                  label = { Text(if (count == 0) "None" else "$count") },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  modifier = Modifier.testTag("cooldown_free_${count}_chip"),
                )
              }
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

          // Escalation Presets + Custom
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Delay progression preset",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              AccountabilityCooldownPreset.entries.forEach { preset ->
                val isSelected = !customExpanded && matchedPreset == preset
                FilterChip(
                  selected = isSelected,
                  enabled = controlsEnabled,
                  onClick = {
                    customExpanded = false
                    onUpdateConfig(
                      safe.copy(
                        tier1Seconds = preset.tier1Seconds,
                        tier2Seconds = preset.tier2Seconds,
                        maxSeconds = preset.maxSeconds,
                      )
                    )
                  },
                  label = { Text(preset.label) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  modifier = Modifier.testTag("cooldown_preset_${preset.name.lowercase()}_chip"),
                )
              }
              FilterChip(
                selected = customExpanded || matchedPreset == null,
                enabled = controlsEnabled,
                onClick = { customExpanded = true },
                label = { Text("Custom") },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                modifier = Modifier.testTag("cooldown_preset_custom_chip"),
              )
            }
          }

          AnimatedVisibility(
            visible = customExpanded || matchedPreset == null,
            enter =
              expandVertically(
                animationSpec = tween(260, easing = FastOutSlowInEasing),
                expandFrom = Alignment.Top,
                clip = true,
              ) + fadeIn(tween(200, easing = FastOutSlowInEasing)),
            exit =
              shrinkVertically(
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Top,
                clip = true,
              ) + fadeOut(tween(150, easing = FastOutSlowInEasing)),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(
                  text = "Type a delay for each tier (1s up to 24h max). Lower tiers stay ≤ higher tiers automatically.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                CustomTierInputRow(
                  label = "Tier 1 — first 3 delayed tries",
                  seconds = safe.tier1Seconds,
                  enabled = controlsEnabled,
                  tagPrefix = "cooldown_tier1",
                  onSecondsChange = { chosen ->
                    val clamped =
                      chosen.coerceIn(
                        AccountabilityCooldownConfig.MIN_DELAY_SECONDS,
                        AccountabilityCooldownConfig.MAX_ALLOWED_SECONDS,
                      )
                    val nextTier2 = maxOf(safe.tier2Seconds, clamped)
                    val nextMax = maxOf(safe.maxSeconds, nextTier2)
                    onUpdateConfig(
                      safe.copy(
                        tier1Seconds = clamped,
                        tier2Seconds = nextTier2,
                        maxSeconds = nextMax,
                      )
                    )
                  },
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                CustomTierInputRow(
                  label = "Tier 2 — next 2 delayed tries",
                  seconds = safe.tier2Seconds,
                  enabled = controlsEnabled,
                  tagPrefix = "cooldown_tier2",
                  onSecondsChange = { chosen ->
                    val clamped =
                      chosen.coerceIn(
                        AccountabilityCooldownConfig.MIN_DELAY_SECONDS,
                        AccountabilityCooldownConfig.MAX_ALLOWED_SECONDS,
                      )
                    val nextTier1 = minOf(safe.tier1Seconds, clamped)
                    val nextMax = maxOf(safe.maxSeconds, clamped)
                    onUpdateConfig(
                      safe.copy(
                        tier1Seconds = nextTier1,
                        tier2Seconds = clamped,
                        maxSeconds = nextMax,
                      )
                    )
                  },
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                CustomTierInputRow(
                  label = "Max repeating delay (all further tries)",
                  seconds = safe.maxSeconds,
                  enabled = controlsEnabled,
                  tagPrefix = "cooldown_max",
                  onSecondsChange = { chosen ->
                    val clamped =
                      chosen.coerceIn(
                        AccountabilityCooldownConfig.MIN_DELAY_SECONDS,
                        AccountabilityCooldownConfig.MAX_ALLOWED_SECONDS,
                      )
                    val nextTier2 = minOf(safe.tier2Seconds, clamped)
                    val nextTier1 = minOf(safe.tier1Seconds, nextTier2)
                    onUpdateConfig(
                      safe.copy(
                        tier1Seconds = nextTier1,
                        tier2Seconds = nextTier2,
                        maxSeconds = clamped,
                      )
                    )
                  },
                )
              }
            }
          }
        }
      }

      // Live preview + hard safety cap reassurance
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().testTag("cooldown_preview_banner"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp).padding(top = 1.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
              text = safe.previewSummary(),
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (safe.enabled) {
              val capLabel = AccountabilityCooldownConfig.formatCooldownDuration(safe.maxSeconds)
              Text(
                text =
                  "Safety cap active: delays stop escalating at $capLabel and simply repeat (hard ceiling: 24h). Entering the correct password resets the counter to 0 immediately.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CustomTierInputRow(
  label: String,
  seconds: Int,
  enabled: Boolean,
  tagPrefix: String,
  onSecondsChange: (Int) -> Unit,
) {
  val initial = remember { AccountabilityCooldownConfig.decomposeToUnit(seconds) }
  var unit by remember { mutableStateOf(initial.second) }
  var textValue by remember { mutableStateOf(initial.first.toString()) }
  var hitMaxCap by remember { mutableStateOf(false) }

  // Keep local field in sync when an external change (preset tap or monotonic adjustment) occurs.
  LaunchedEffect(seconds) {
    val parsed = textValue.toLongOrNull()
    val currentSecs =
      if (parsed != null && parsed > 0L) {
        AccountabilityCooldownConfig.toClampedSeconds(parsed, unit)
      } else {
        -1
      }
    if (currentSecs != seconds) {
      val (decomposedVal, decomposedUnit) = AccountabilityCooldownConfig.decomposeToUnit(seconds)
      unit = decomposedUnit
      textValue = decomposedVal.toString()
      hitMaxCap = false
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      )
      Text(
        text = AccountabilityCooldownConfig.formatCooldownDuration(seconds),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedTextField(
        value = textValue,
        onValueChange = { raw ->
          val digits = raw.filter { it.isDigit() }.take(6)
          if (digits.isEmpty()) {
            textValue = ""
            hitMaxCap = false
            return@OutlinedTextField
          }
          val numeric = digits.toLongOrNull() ?: return@OutlinedTextField
          if (numeric == 0L) {
            textValue = "0"
            hitMaxCap = false
            return@OutlinedTextField
          }
          if (numeric > unit.maxInputValue.toLong()) {
            textValue = unit.maxInputValue.toString()
            hitMaxCap = true
            onSecondsChange(AccountabilityCooldownConfig.MAX_ALLOWED_SECONDS)
          } else {
            textValue = numeric.toString()
            hitMaxCap = false
            onSecondsChange(AccountabilityCooldownConfig.toClampedSeconds(numeric, unit))
          }
        },
        enabled = enabled,
        singleLine = true,
        placeholder = { Text("1–${unit.maxInputValue}") },
        keyboardOptions =
          KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
          ),
        modifier = Modifier.width(104.dp).testTag("${tagPrefix}_number_input"),
      )

      Row(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CooldownTimeUnit.entries.forEach { candidateUnit ->
          val isSelected = unit == candidateUnit
          Surface(
            onClick = {
              if (!enabled || isSelected) return@Surface
              unit = candidateUnit
              val parsed = textValue.toLongOrNull()?.coerceAtLeast(1L) ?: 1L
              val clampedInput = parsed.coerceAtMost(candidateUnit.maxInputValue.toLong())
              hitMaxCap = parsed > candidateUnit.maxInputValue.toLong()
              textValue = clampedInput.toString()
              onSecondsChange(
                AccountabilityCooldownConfig.toClampedSeconds(clampedInput, candidateUnit)
              )
            },
            enabled = enabled,
            shape = RoundedCornerShape(10.dp),
            color =
              if (isSelected) MaterialTheme.colorScheme.secondaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            border =
              BorderStroke(
                width = if (isSelected) 1.5.dp else 1.dp,
                color =
                  if (isSelected) MaterialTheme.colorScheme.secondary
                  else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier =
              Modifier.weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("${tagPrefix}_unit_${candidateUnit.shortLabel.lowercase()}"),
          ) {
            Row(
              modifier = Modifier.padding(PaddingValues(horizontal = 4.dp, vertical = 10.dp)),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              SingleLineFitText(
                text = candidateUnit.shortLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color =
                  if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    if (hitMaxCap) {
      Text(
        text = "Capped at the 24-hour maximum (${unit.maxInputValue} ${unit.shortLabel}).",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.tertiary,
      )
    } else if (textValue.isEmpty() || textValue == "0") {
      Text(
        text = "Enter at least 1 ${unit.shortLabel.lowercase()} (keeping ${AccountabilityCooldownConfig.formatCooldownDuration(seconds)}).",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

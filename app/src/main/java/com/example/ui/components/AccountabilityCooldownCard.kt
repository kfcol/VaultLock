package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AccountabilityCooldownConfig
import com.example.domain.AccountabilityCooldownPreset
import com.example.ui.screens.SettingsToggleRow

/**
 * Customizable Wrong-Attempt Cooldown card rendered inside the dedicated Accountability Lock page.
 *
 * Enforces a bounded repeating maximum delay (hard ceiling: 5 minutes / 300s) so delays never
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
  var customExpanded by remember(matchedPreset) { mutableStateOf(matchedPreset == null) }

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
        enter = expandVertically(tween(200)) + fadeIn(tween(160)),
        exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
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
            enter = expandVertically(tween(200)) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                CustomTierChipRow(
                  label = "Tier 1 — first 3 delayed tries",
                  selectedSeconds = safe.tier1Seconds,
                  options = AccountabilityCooldownConfig.TIER1_SECOND_OPTIONS,
                  enabled = controlsEnabled,
                  tagPrefix = "cooldown_tier1",
                  onSelect = { chosen ->
                    val nextTier2 = maxOf(safe.tier2Seconds, chosen)
                    val nextMax = maxOf(safe.maxSeconds, nextTier2)
                    onUpdateConfig(
                      safe.copy(
                        tier1Seconds = chosen,
                        tier2Seconds = nextTier2,
                        maxSeconds = nextMax,
                      )
                    )
                  },
                )

                CustomTierChipRow(
                  label = "Tier 2 — next 2 delayed tries",
                  selectedSeconds = safe.tier2Seconds,
                  options = AccountabilityCooldownConfig.TIER2_SECOND_OPTIONS,
                  enabled = controlsEnabled,
                  tagPrefix = "cooldown_tier2",
                  onSelect = { chosen ->
                    val nextTier1 = minOf(safe.tier1Seconds, chosen)
                    val nextMax = maxOf(safe.maxSeconds, chosen)
                    onUpdateConfig(
                      safe.copy(
                        tier1Seconds = nextTier1,
                        tier2Seconds = chosen,
                        maxSeconds = nextMax,
                      )
                    )
                  },
                )

                CustomTierChipRow(
                  label = "Max repeating delay (all further tries)",
                  selectedSeconds = safe.maxSeconds,
                  options = AccountabilityCooldownConfig.MAX_SECOND_OPTIONS,
                  enabled = controlsEnabled,
                  tagPrefix = "cooldown_max",
                  onSelect = { chosen ->
                    val nextTier2 = minOf(safe.tier2Seconds, chosen)
                    val nextTier1 = minOf(safe.tier1Seconds, nextTier2)
                    onUpdateConfig(
                      safe.copy(
                        tier1Seconds = nextTier1,
                        tier2Seconds = nextTier2,
                        maxSeconds = chosen,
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
                  "Safety cap active: delays stop escalating at $capLabel and simply repeat (hard ceiling: 5m). Entering the correct password resets the counter to 0 immediately.",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomTierChipRow(
  label: String,
  selectedSeconds: Int,
  options: List<Int>,
  enabled: Boolean,
  tagPrefix: String,
  onSelect: (Int) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      options.forEach { sec ->
        FilterChip(
          selected = selectedSeconds == sec,
          enabled = enabled,
          onClick = { onSelect(sec) },
          label = { Text(AccountabilityCooldownConfig.formatCooldownDuration(sec)) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
          modifier = Modifier.testTag("${tagPrefix}_${sec}s_chip"),
        )
      }
    }
  }
}

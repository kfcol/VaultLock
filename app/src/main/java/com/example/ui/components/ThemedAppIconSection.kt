package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AppIconCategory
import com.example.domain.AppIconPreset
import com.example.domain.AppThemeOption
import com.example.domain.CustomThemePalette

/**
 * Toggle + live mini preview + 22-icon Custom Theme picker displayed inside Cosmetics → App Theme.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemedAppIconSection(
  themedAppIconEnabled: Boolean,
  appTheme: AppThemeOption,
  followSystemTheme: Boolean,
  systemInDarkTheme: Boolean,
  customPalette: CustomThemePalette,
  customAppIconKey: String?,
  appliedLauncherPreset: AppIconPreset? = null,
  highlight: Boolean = false,
  onSetThemedAppIconEnabled: (Boolean) -> Unit,
  onSetCustomAppIconKey: (String?) -> Unit,
  onRestartToApplyIcon: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val activePreset =
    remember(
      themedAppIconEnabled,
      appTheme,
      followSystemTheme,
      systemInDarkTheme,
      customPalette,
      customAppIconKey,
    ) {
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = themedAppIconEnabled,
        appTheme = appTheme,
        followSystemTheme = followSystemTheme,
        systemInDarkTheme = systemInDarkTheme,
        customPalette = customPalette,
        customAppIconKey = customAppIconKey,
      )
    }

  val nearestCustomPreset =
    remember(customPalette) { AppIconPreset.findNearestForPalette(customPalette) }

  val subtitleText =
    when {
      !themedAppIconEnabled ->
        "Off — home screen icon stays on the classic Allagí blue emblem."
      followSystemTheme ->
        "Matched to system theme (${activePreset.displayLabel} icon)."
      appTheme == AppThemeOption.CUSTOM ->
        if (customAppIconKey == null) {
          "Auto-matched to ${activePreset.displayLabel}. Pick any icon style below."
        } else {
          "Using ${activePreset.displayLabel} icon with your Custom theme."
        }
      else ->
        "Matched to ${appTheme.displayLabel} theme (${activePreset.displayLabel} icon)."
    }

  val showCustomIconPicker =
    themedAppIconEnabled && !followSystemTheme && appTheme == AppThemeOption.CUSTOM

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color =
        if (highlight) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
      border =
        BorderStroke(
          width = if (highlight) 1.5.dp else 1.dp,
          color =
            if (highlight) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant,
        ),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AppIconPresetBadge(
          preset = activePreset,
          size = 42.dp,
          cornerRadius = 11.dp,
          contentDescription = "Active app icon: ${activePreset.displayLabel}",
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = "Match App Icon to Theme",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = subtitleText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = themedAppIconEnabled,
          onCheckedChange = onSetThemedAppIconEnabled,
          modifier = Modifier.testTag("toggle_themed_app_icon"),
        )
      }
    }

    val isIconChangePending =
      appliedLauncherPreset != null && appliedLauncherPreset != activePreset
    AnimatedVisibility(
      visible = isIconChangePending,
      enter =
        expandVertically(
          animationSpec = tween(220, easing = FastOutSlowInEasing),
          expandFrom = Alignment.Top,
          clip = true,
        ) + fadeIn(tween(180)),
      exit =
        shrinkVertically(
          animationSpec = tween(180, easing = FastOutSlowInEasing),
          shrinkTowards = Alignment.Top,
          clip = true,
        ) + fadeOut(tween(140)),
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().testTag("pending_icon_restart_banner"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.RestartAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Restart to apply ${activePreset.displayLabel} icon, or close the app later.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f),
          )
          TextButton(
            onClick = onRestartToApplyIcon,
            modifier = Modifier.testTag("pending_icon_restart_button"),
          ) {
            Text(
              text = "Restart",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }

    AnimatedVisibility(
      visible = showCustomIconPicker,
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
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("custom_app_icon_picker_card"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Custom Theme App Icon",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                "Android requires bundled launcher icons. Let Allagí pick the closest match automatically or choose from 22 presets.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          val isAutoSelected = customAppIconKey == null
          FilterChip(
            selected = isAutoSelected,
            onClick = { onSetCustomAppIconKey(null) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = {
              Text(
                text = "Auto-Match Nearest (${nearestCustomPreset.displayLabel})",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            modifier = Modifier.testTag("app_icon_auto_match_chip"),
          )

          AppIconCategory.entries.forEach { category ->
            val presetsInCategory =
              remember(category) { AppIconPreset.entries.filter { it.category == category } }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = category.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                presetsInCategory.forEach { preset ->
                  val isExplicitlySelected = customAppIconKey == preset.storageKey
                  val isActiveViaAuto = isAutoSelected && activePreset == preset
                  val isHighlighted = isExplicitlySelected || isActiveViaAuto
                  Surface(
                    onClick = { onSetCustomAppIconKey(preset.storageKey) },
                    shape = RoundedCornerShape(12.dp),
                    color =
                      when {
                        isExplicitlySelected -> MaterialTheme.colorScheme.primaryContainer
                        isActiveViaAuto ->
                          MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.surfaceContainer
                      },
                    border =
                      BorderStroke(
                        width = if (isHighlighted) 1.75.dp else 1.dp,
                        color =
                          if (isHighlighted) MaterialTheme.colorScheme.primary
                          else MaterialTheme.colorScheme.outlineVariant,
                      ),
                    modifier =
                      Modifier.width(76.dp)
                        .defaultMinSize(minHeight = 76.dp)
                        .testTag("app_icon_preset_${preset.storageKey}"),
                  ) {
                    Column(
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Box(contentAlignment = Alignment.TopEnd) {
                        AppIconPresetBadge(
                          preset = preset,
                          size = 40.dp,
                          cornerRadius = 11.dp,
                          contentDescription = "${preset.displayLabel} app icon",
                        )
                        if (isHighlighted) {
                          Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                              Modifier.size(16.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape),
                          ) {
                            Icon(
                              imageVector = Icons.Filled.Check,
                              contentDescription = "Selected",
                              tint = MaterialTheme.colorScheme.onPrimary,
                              modifier = Modifier.size(11.dp),
                            )
                          }
                        }
                      }
                      Text(
                        text = preset.displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight =
                          if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                        color =
                          if (isExplicitlySelected) MaterialTheme.colorScheme.onPrimaryContainer
                          else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                      )
                    }
                  }
                }
              }
            }
          }

          Text(
            text =
              "Note: Some Android launchers take a few seconds to refresh the home screen icon after switching.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun AppIconPresetBadge(
  preset: AppIconPreset,
  size: Dp,
  cornerRadius: Dp,
  contentDescription: String?,
  modifier: Modifier = Modifier,
) {
  val bgLuminance =
    remember(preset.backgroundArgb) {
      CustomThemePalette.relativeLuminance(preset.backgroundArgb)
    }
  val borderColor =
    if (bgLuminance > 0.72) {
      MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    } else {
      Color.White.copy(alpha = 0.14f)
    }
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(size)
        .clip(RoundedCornerShape(cornerRadius))
        .background(Color(preset.backgroundArgb))
        .border(1.dp, borderColor, RoundedCornerShape(cornerRadius)),
  ) {
    Icon(
      painter = painterResource(id = R.drawable.ic_padlock_monochrome),
      contentDescription = contentDescription,
      tint = Color(preset.foregroundArgb),
      modifier = Modifier.size(size * 0.92f),
    )
  }
}

/**
 * Compact dialog shown when an icon or theme change updates the target home screen launcher icon,
 * letting the user restart immediately or defer the switch until the next time they close the app.
 */
@Composable
fun IconRestartPromptDialog(
  targetPreset: AppIconPreset,
  onRestartNow: () -> Unit,
  onLater: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onLater,
    icon = {
      AppIconPresetBadge(
        preset = targetPreset,
        size = 48.dp,
        cornerRadius = 13.dp,
        contentDescription = "${targetPreset.displayLabel} app icon preview",
      )
    },
    title = {
      Text(
        text = "Restart needed to update icon",
        textAlign = TextAlign.Center,
      )
    },
    text = {
      Text(
        text =
          "Allagí needs to restart to apply the ${targetPreset.displayLabel} home screen icon. If you pick Later, it will update automatically the next time you close the app.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    confirmButton = {
      Button(
        onClick = onRestartNow,
        modifier = Modifier.testTag("icon_restart_now_button"),
      ) {
        Text("Restart")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onLater,
        modifier = Modifier.testTag("icon_restart_later_button"),
      ) {
        Text("Later")
      }
    },
  )
}

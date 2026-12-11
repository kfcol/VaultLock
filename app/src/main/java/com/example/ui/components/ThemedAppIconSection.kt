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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
 * "Custom Icons" toggle + tappable mini launcher-icon preview badge displayed inside
 * Cosmetics → App Theme. Tapping the icon preview opens [ChooseAppIconDialog] on any theme,
 * letting the user choose from all 22 bundled adaptive icons or auto-match their active theme.
 */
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
  var showIconPickerDialog by remember { mutableStateOf(false) }

  val themeAutoPreset =
    remember(appTheme, followSystemTheme, systemInDarkTheme, customPalette) {
      AppIconPreset.resolveThemeAutoPreset(
        appTheme = appTheme,
        followSystemTheme = followSystemTheme,
        systemInDarkTheme = systemInDarkTheme,
        customPalette = customPalette,
      )
    }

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

  val subtitleText =
    when {
      !themedAppIconEnabled ->
        "Off — classic blue icon. Tap the icon to pick a color."
      customAppIconKey == null ->
        "Match active theme (${activePreset.displayLabel}) • Tap icon to change."
      else ->
        "${activePreset.displayLabel} icon • Tap icon to change."
    }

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
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .clip(RoundedCornerShape(13.dp))
              .clickable(role = Role.Button) { showIconPickerDialog = true }
              .semantics {
                contentDescription =
                  "Choose custom app icon, currently ${activePreset.displayLabel}"
              }
              .testTag("pick_custom_app_icon_button"),
        ) {
          AppIconPresetBadge(
            preset = activePreset,
            size = 42.dp,
            cornerRadius = 11.dp,
            contentDescription = null,
          )
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.align(Alignment.BottomEnd)
                .size(18.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .border(1.5.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape),
          ) {
            Icon(
              imageVector = Icons.Filled.Palette,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(10.dp),
            )
          }
        }
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = "Custom Icons",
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
          modifier =
            Modifier.fillMaxWidth()
              .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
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
  }

  if (showIconPickerDialog) {
    ChooseAppIconDialog(
      themedAppIconEnabled = themedAppIconEnabled,
      activePreset = activePreset,
      themeAutoPreset = themeAutoPreset,
      selectedIconKey = customAppIconKey,
      onSelectIconKey = { chosenKey ->
        showIconPickerDialog = false
        onSetCustomAppIconKey(chosenKey)
      },
      onDismiss = { showIconPickerDialog = false },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChooseAppIconDialog(
  themedAppIconEnabled: Boolean,
  activePreset: AppIconPreset,
  themeAutoPreset: AppIconPreset,
  selectedIconKey: String?,
  onSelectIconKey: (String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val isAutoSelected = themedAppIconEnabled && selectedIconKey == null

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      AppIconPresetBadge(
        preset = activePreset,
        size = 46.dp,
        cornerRadius = 12.dp,
        contentDescription = "Current app icon: ${activePreset.displayLabel}",
      )
    },
    title = {
      Text(
        text = "Choose App Icon",
        textAlign = TextAlign.Center,
      )
    },
    text = {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState())
            .testTag("custom_app_icon_picker_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text =
            "Pick any of the 22 bundled icon colors to use with your current theme, or auto-match it to your active theme.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FilterChip(
          selected = isAutoSelected,
          onClick = { onSelectIconKey(null) },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          label = {
            Text(
              text = "Match Active Theme (${themeAutoPreset.displayLabel})",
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
                val isExplicitlySelected =
                  themedAppIconEnabled && selectedIconKey == preset.storageKey
                val isActiveViaAuto = isAutoSelected && themeAutoPreset == preset
                val isHighlighted = isExplicitlySelected || isActiveViaAuto
                Surface(
                  onClick = { onSelectIconKey(preset.storageKey) },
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
                      fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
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
            "Android requires bundled launcher icons. Some launchers take a few seconds to refresh after restarting.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("close_app_icon_picker_button"),
      ) {
        Text("Close")
      }
    },
  )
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
          "Allagí needs to restart to apply the ${targetPreset.displayLabel} home screen icon (you'll come right back to Cosmetics). If you pick Later, it will update automatically the next time you close the app.",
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

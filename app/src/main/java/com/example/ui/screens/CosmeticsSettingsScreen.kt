package com.example.ui.screens

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DrawerSortMode
import com.example.domain.AppIconPreset
import com.example.domain.AppThemeOption
import com.example.domain.CustomThemePalette
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.formatDurationCompact
import com.example.domain.formatDurationHuman
import com.example.service.VaultLockTileService
import com.example.ui.VaultLockUiState
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.BackToTopButton
import com.example.ui.components.CustomThemeEditorDialog
import com.example.ui.components.PaletteMiniDots
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.ThemedAppIconSection
import com.example.ui.theme.ClassicDarkBg
import com.example.ui.theme.ClassicLightBg
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueDark
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RedBlackBg
import com.example.ui.theme.RedBlackCrimson
import com.example.ui.theme.WarmBedtimeAmber
import com.example.ui.theme.WarmBedtimeBg
import com.example.ui.widget.CompactLockWidgetProvider
import com.example.ui.widget.WideLockWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CosmeticsSettingsScreen(
  uiState: VaultLockUiState,
  onBack: () -> Unit,
  onSetDrawerSortMode: (DrawerSortMode) -> Unit,
  onSetFloatingDrawerButtonEnabled: (Boolean) -> Unit,
  onOpenDrawerOrganizer: () -> Unit,
  onSetAppTheme: (AppThemeOption) -> Unit,
  onSetFollowSystemTheme: (Boolean) -> Unit,
  onSetCustomThemePalette: (CustomThemePalette) -> Unit = {},
  onSetThemedAppIconEnabled: (Boolean, Boolean) -> Unit = { _, _ -> },
  onSetCustomAppIconKey: (String?, Boolean) -> Unit = { _, _ -> },
  appliedLauncherPreset: AppIconPreset? = null,
  onRestartToApplyIcon: () -> Unit = {},
  onAddCustomDurationPreset: (Int) -> Unit,
  onRemoveCustomDurationPreset: (Int) -> Unit,
  onResetCustomDurationPresets: () -> Unit,
  onShowMessage: (String) -> Unit,
  scrollTo: String? = null,
  onNotifySettingsSaved: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val appTheme = uiState.preferences.appTheme
  val followSystemTheme = uiState.preferences.followSystemTheme
  val customPalette = uiState.preferences.customThemePalette
  val systemInDark = isSystemInDarkTheme()
  val sortMode = uiState.preferences.drawerSortMode
  val folderCount = uiState.drawerFolders.size
  val hiddenFolderCount = uiState.drawerFolders.count { it.isHidden }
  val hiddenAppCount = uiState.drawerAppConfigs.values.count { it.isHidden }
  val allowExtendedDuration = uiState.preferences.allowExtendedLockDuration
  val maxDuration =
    if (allowExtendedDuration) EXTENDED_MAX_DURATION_MINUTES else STANDARD_MAX_DURATION_MINUTES
  val customPresets =
    remember(uiState.preferences.customDurationPresets, maxDuration) {
      uiState.preferences.customDurationPresets.filter { it in 1..maxDuration }
    }

  var showAddPresetDialog by remember { mutableStateOf(false) }
  var showCustomThemeEditor by remember { mutableStateOf(false) }
  var modifiedSettings by remember { mutableStateOf(false) }
  var drawerSectionExpanded by remember { mutableStateOf(false) }
  var themeSectionExpanded by remember { mutableStateOf(false) }
  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val showBackToTop by remember {
    derivedStateOf {
      listState.firstVisibleItemIndex >= 2 ||
        (listState.firstVisibleItemIndex >= 1 && listState.firstVisibleItemScrollOffset > 180)
    }
  }
  var highlightedId by remember { mutableStateOf<String?>(null) }

  val handleBack = {
    if (modifiedSettings) {
      modifiedSettings = false
      onNotifySettingsSaved()
    }
    onBack()
  }

  BackHandler(onBack = handleBack)

  LaunchedEffect(scrollTo) {
    if (!scrollTo.isNullOrBlank()) {
      val cardIndex =
        when (scrollTo) {
          "drawer_layout", "floating_drawer_button" -> 1
          "app_theme", "themed_app_icon" -> 2
          "quick_tile_widgets" -> 3
          "quick_lock_presets" -> 4
          else -> -1
        }
      if (scrollTo == "drawer_layout" || scrollTo == "floating_drawer_button") {
        drawerSectionExpanded = true
      } else if (scrollTo == "app_theme" || scrollTo == "themed_app_icon") {
        themeSectionExpanded = true
      }
      if (cardIndex >= 0) {
        val scrollOffset =
          when (scrollTo) {
            "floating_drawer_button" -> 160
            "themed_app_icon" -> 260
            else -> 0
          }
        listState.animateScrollToItem(cardIndex, scrollOffset)
        highlightedId = scrollTo
      }
    }
  }

  LaunchedEffect(highlightedId) {
    if (highlightedId != null) {
      delay(1600L)
      highlightedId = null
    }
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      state = listState,
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "top_bar", contentType = "top_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = handleBack,
            modifier = Modifier.testTag("cosmetics_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Settings",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Cosmetics",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Customize drawer layout, themes, quick lock presets, Quick Tile & widgets.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // 1. Notification Drawer Layout
      item(key = "drawer_layout", contentType = "drawer_customization_card") {
        val allowlistCount = uiState.appLists.count { !it.isBlocklistMode }
        val isDrawerHighlighted = highlightedId == "drawer_layout"
        val drawerBorderColor by
          animateColorAsState(
            targetValue =
              if (isDrawerHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "cosmetics_drawer_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isDrawerHighlighted) 2.dp else 1.dp, drawerBorderColor),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .defaultMinSize(minHeight = 48.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { drawerSectionExpanded = !drawerSectionExpanded }
                  .padding(horizontal = 4.dp, vertical = 4.dp)
                  .testTag("cosmetics_drawer_section_toggle"),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Tune,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Notification Drawer Layout",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      "Sort: ${sortMode.displayLabel} • Floating button ${if (uiState.preferences.floatingDrawerButtonEnabled) "on" else "off"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              val drawerIconRotation by
                animateFloatAsState(
                  targetValue = if (drawerSectionExpanded) 180f else 0f,
                  animationSpec = tween(240, easing = FastOutSlowInEasing),
                  label = "cosmetics_drawer_icon_rotation",
                )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                StatusPill(
                  text =
                    if (allowlistCount > 0) "$allowlistCount ${if (allowlistCount == 1) "PROFILE" else "PROFILES"}"
                    else sortMode.displayLabel.uppercase(),
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Icon(
                  imageVector = Icons.Filled.ExpandMore,
                  contentDescription =
                    if (drawerSectionExpanded) "Collapse Notification Drawer Layout"
                    else "Expand Notification Drawer Layout",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.rotate(drawerIconRotation),
                )
              }
            }

            AnimatedVisibility(
              visible = drawerSectionExpanded,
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
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                SettingsToggleRow(
                  title = "Default sort by most used",
                  subtitle =
                    "Fallback ranking when no per-allowlist layout profile is active. Configure each allowlist individually below.",
                  checked = sortMode == DrawerSortMode.MOST_USED,
                  testTag = "settings_auto_sort_drawer_switch",
                  onCheckedChange = { enabled ->
                    modifiedSettings = true
                    onSetDrawerSortMode(
                      if (enabled) DrawerSortMode.MOST_USED else DrawerSortMode.CUSTOM
                    )
                  },
                )

                Text(
                  text =
                    "$allowlistCount allowlist ${if (allowlistCount == 1) "profile" else "profiles"} • $folderCount ${if (folderCount == 1) "folder" else "folders"} ($hiddenFolderCount hidden) • $hiddenAppCount hidden ${if (hiddenAppCount == 1) "app" else "apps"}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FilledTonalButton(
                  onClick = onOpenDrawerOrganizer,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().testTag("open_drawer_organizer_button"),
                ) {
                  Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.size(8.dp))
                  SingleLineFitText(text = "Customize Per-Allowlist Layouts & Preview")
                }

                HorizontalDivider(
                  color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                SettingsToggleRow(
                  title = "Floating Drawer Button",
                  subtitle =
                    "Off by default. Shows a draggable floating Allowed Apps button during allowlist locks (hidden on blocklists). Drag to × or use the drawer switch to hide temporarily until your next lock or schedule.",
                  checked = uiState.preferences.floatingDrawerButtonEnabled,
                  testTag = "toggle_floating_drawer_button",
                  highlight = highlightedId == "floating_drawer_button",
                  onCheckedChange = { enabled ->
                    modifiedSettings = true
                    onSetFloatingDrawerButtonEnabled(enabled)
                  },
                )
              }
            }
          }
        }
      }

      // 2. App Theme
      item(key = "app_theme", contentType = "app_theme_card") {
        val isThemeHighlighted = highlightedId == "app_theme" || highlightedId == "themed_app_icon"
        val themeBorderColor by
          animateColorAsState(
            targetValue =
              if (isThemeHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "cosmetics_theme_border",
          )
        val themeIconRotation by
          animateFloatAsState(
            targetValue = if (themeSectionExpanded) 180f else 0f,
            animationSpec = tween(240, easing = FastOutSlowInEasing),
            label = "cosmetics_theme_icon_rotation",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isThemeHighlighted) 2.dp else 1.dp, themeBorderColor),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .defaultMinSize(minHeight = 48.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { themeSectionExpanded = !themeSectionExpanded }
                  .padding(horizontal = 4.dp, vertical = 4.dp)
                  .testTag("cosmetics_theme_section_toggle"),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Palette,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "App Theme",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      if (followSystemTheme) {
                        "Following system (${if (systemInDark) "Dark" else "Light"})"
                      } else {
                        "${appTheme.displayLabel} • ${appTheme.subtitle}"
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                StatusPill(
                  text =
                    if (followSystemTheme) "AUTO (${if (systemInDark) "DARK" else "LIGHT"})"
                    else appTheme.displayLabel.uppercase(),
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Icon(
                  imageVector = Icons.Filled.ExpandMore,
                  contentDescription =
                    if (themeSectionExpanded) "Collapse App Theme" else "Expand App Theme",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.rotate(themeIconRotation),
                )
              }
            }

            AnimatedVisibility(
              visible = themeSectionExpanded,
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
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                SettingsToggleRow(
              title = "Auto-switch Light / Dark",
              subtitle =
                if (followSystemTheme) {
                  "Following your phone's system settings (currently ${if (systemInDark) "Dark" else "Light"})."
                } else {
                  "Off — using the selected theme below regardless of system dark mode."
                },
              checked = followSystemTheme,
              testTag = "toggle_follow_system_theme",
              onCheckedChange = {
                modifiedSettings = true
                onSetFollowSystemTheme(it)
              },
            )

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              AppThemeOption.entries.forEach { option ->
                val isSelected = !followSystemTheme && appTheme == option
                val (bgColor, accentColor) =
                  when (option) {
                    AppThemeOption.DEFAULT -> ObsidianBg to ElectricBlue
                    AppThemeOption.LIGHT -> ClassicLightBg to ElectricBlueDark
                    AppThemeOption.DARK -> ClassicDarkBg to Color(0xFF60A5FA)
                    AppThemeOption.WARM_BEDTIME -> WarmBedtimeBg to WarmBedtimeAmber
                    AppThemeOption.RED_BLACK -> RedBlackBg to RedBlackCrimson
                    AppThemeOption.CUSTOM ->
                      Color(customPalette.backgroundArgb) to Color(customPalette.primaryArgb)
                  }
                val checkTint =
                  if (option == AppThemeOption.CUSTOM &&
                      CustomThemePalette.relativeLuminance(customPalette.primaryArgb) >= 0.45
                  ) {
                    Color(0xFF0F172A)
                  } else {
                    Color.White
                  }
                Surface(
                  onClick = {
                    modifiedSettings = true
                    if (option == AppThemeOption.CUSTOM && isSelected) {
                      showCustomThemeEditor = true
                    } else {
                      onSetAppTheme(option)
                    }
                  },
                  shape = RoundedCornerShape(14.dp),
                  color =
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                  border =
                    BorderStroke(
                      width = if (isSelected) 2.dp else 1.dp,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                  modifier =
                    Modifier.widthIn(min = 98.dp).testTag("theme_option_${option.storageKey}"),
                ) {
                  Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.size(28.dp)
                          .clip(CircleShape)
                          .background(bgColor)
                          .border(
                            width = if (option == AppThemeOption.RED_BLACK) 1.5.dp else 1.dp,
                            color =
                              when (option) {
                                AppThemeOption.RED_BLACK -> RedBlackCrimson.copy(alpha = 0.75f)
                                AppThemeOption.CUSTOM -> Color(customPalette.secondaryArgb)
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                              },
                            shape = CircleShape,
                          ),
                    ) {
                      Box(
                        modifier =
                          Modifier.size(13.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                      )
                      if (isSelected) {
                        Icon(
                          imageVector = Icons.Filled.Check,
                          contentDescription = null,
                          tint = checkTint,
                          modifier = Modifier.size(13.dp),
                        )
                      }
                    }
                    SingleLineFitText(
                      text = option.displayLabel,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface,
                    )
                    SingleLineFitText(
                      text = option.subtitle,
                      style = MaterialTheme.typography.labelSmall,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }

            AnimatedVisibility(visible = !followSystemTheme && appTheme == AppThemeOption.CUSTOM) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                  ) {
                    Text(
                      text =
                        if (customPalette.isDark) "Your Custom Palette • Dark"
                        else "Your Custom Palette • Light",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    PaletteMiniDots(palette = customPalette, dotSizeDp = 14f)
                  }
                  FilledTonalButton(
                    onClick = { showCustomThemeEditor = true },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("edit_custom_theme_palette_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Edit,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    SingleLineFitText(text = "Edit Colors")
                  }
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            ThemedAppIconSection(
              themedAppIconEnabled = uiState.preferences.themedAppIconEnabled,
              appTheme = appTheme,
              followSystemTheme = followSystemTheme,
              systemInDarkTheme = systemInDark,
              customPalette = customPalette,
              customAppIconKey = uiState.preferences.customAppIconKey,
              appliedLauncherPreset = appliedLauncherPreset,
              highlight = highlightedId == "themed_app_icon",
              onSetThemedAppIconEnabled = { enabled ->
                modifiedSettings = true
                onSetThemedAppIconEnabled(enabled, systemInDark)
              },
              onSetCustomAppIconKey = { iconKey ->
                modifiedSettings = true
                onSetCustomAppIconKey(iconKey, systemInDark)
              },
              onRestartToApplyIcon = onRestartToApplyIcon,
            )
              }
            }
          }
        }
      }

      // 3. Quick Settings Tile & Home Screen Widgets
      item(key = "quick_tile_widgets", contentType = "shortcuts_widgets_card") {
        val isTilesHighlighted = highlightedId == "quick_tile_widgets"
        val tilesBorderColor by
          animateColorAsState(
            targetValue =
              if (isTilesHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "cosmetics_tiles_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isTilesHighlighted) 2.dp else 1.dp, tilesBorderColor),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Widgets,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Text(
                text = "Quick Tile & Home Widgets",
                style = MaterialTheme.typography.titleMedium,
              )
            }

            Text(
              text =
                "Add the Allagí Quick Settings tile or place 1×1 Compact and 3×1 Bar widgets on your home screen. Each widget can trigger a preset duration or open a quick menu.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              FilledTonalButton(
                onClick = {
                  val sbm = context.getSystemService(StatusBarManager::class.java)
                  if (sbm == null) {
                    onShowMessage("Edit your Quick Settings shade manually to add Allagí Lock.")
                  } else {
                    sbm.requestAddTileService(
                      ComponentName(context, VaultLockTileService::class.java),
                      context.getString(R.string.qs_tile_label),
                      Icon.createWithResource(context, R.drawable.ic_tile_lock),
                      context.mainExecutor,
                    ) { result ->
                      val msg =
                        when (result) {
                          StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                            "Quick Settings tile added!"
                          StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                            "Allagí Quick Settings tile is already added."
                          else -> "Quick Settings tile request closed."
                        }
                      onShowMessage(msg)
                    }
                  }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("add_qs_tile_button"),
              ) {
                SingleLineFitText(text = "Add Quick Settings Tile")
              }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
              val awm = remember { AppWidgetManager.getInstance(context) }
              if (awm.isRequestPinAppWidgetSupported) {
                AdaptiveButtonRow(
                  first = { btnMod ->
                    OutlinedButton(
                      onClick = {
                        awm.requestPinAppWidget(
                          ComponentName(context, CompactLockWidgetProvider::class.java),
                          null,
                          null,
                        )
                      },
                      shape = RoundedCornerShape(12.dp),
                      modifier = btnMod.testTag("pin_compact_widget_button"),
                    ) {
                      SingleLineFitText(text = "Pin 1×1 Widget")
                    }
                  },
                  second = { btnMod ->
                    OutlinedButton(
                      onClick = {
                        awm.requestPinAppWidget(
                          ComponentName(context, WideLockWidgetProvider::class.java),
                          null,
                          null,
                        )
                      },
                      shape = RoundedCornerShape(12.dp),
                      modifier = btnMod.testTag("pin_wide_widget_button"),
                    ) {
                      SingleLineFitText(text = "Pin 3×1 Widget")
                    }
                  },
                )
              }
            }
          }
        }
      }

      // 4. Quick Lock Presets
      item(key = "quick_lock_presets", contentType = "quick_presets_card") {
        val isPresetsHighlighted = highlightedId == "quick_lock_presets"
        val presetsBorderColor by
          animateColorAsState(
            targetValue =
              if (isPresetsHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "cosmetics_presets_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isPresetsHighlighted) 2.dp else 1.dp, presetsBorderColor),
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
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.Timer,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Quick Lock Presets",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              TextButton(
                onClick = {
                  modifiedSettings = true
                  onResetCustomDurationPresets()
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("reset_presets_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.size(4.dp))
                SingleLineFitText(
                  text = "Reset Defaults",
                  style = MaterialTheme.typography.labelMedium,
                )
              }
            }

            Text(
              text =
                "Add or remove quick-select duration buttons shown on the Lock screen and Quick Menu.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              customPresets.forEach { presetMins ->
                InputChip(
                  selected = false,
                  onClick = {
                    modifiedSettings = true
                    onRemoveCustomDurationPreset(presetMins)
                  },
                  label = { Text(formatDurationCompact(presetMins)) },
                  trailingIcon = {
                    Icon(
                      imageVector = Icons.Filled.Close,
                      contentDescription = "Remove ${formatDurationCompact(presetMins)}",
                      modifier = Modifier.size(15.dp),
                    )
                  },
                  modifier = Modifier.testTag("settings_preset_chip_${presetMins}m"),
                )
              }

              FilledTonalButton(
                onClick = { showAddPresetDialog = true },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("add_custom_preset_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                SingleLineFitText(
                  text = "Add Preset",
                  style = MaterialTheme.typography.labelMedium,
                )
              }
            }
          }
        }
      }

      item(key = "bottom_spacer", contentType = "bottom_spacer") { Spacer(Modifier.height(52.dp)) }
    }

    BackToTopButton(
      visible = showBackToTop,
      onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
    )
  }

  if (showAddPresetDialog) {
    AddPresetDurationDialog(
      allowExtendedDays = allowExtendedDuration,
      onDismiss = { showAddPresetDialog = false },
      onAdd = { mins ->
        modifiedSettings = true
        onAddCustomDurationPreset(mins)
        showAddPresetDialog = false
      },
    )
  }

  if (showCustomThemeEditor) {
    CustomThemeEditorDialog(
      initialPalette = customPalette,
      onDismiss = { showCustomThemeEditor = false },
      onSave = { updatedPalette ->
        modifiedSettings = true
        onSetCustomThemePalette(updatedPalette)
        showCustomThemeEditor = false
      },
    )
  }
}

@Composable
private fun AddPresetDurationDialog(
  allowExtendedDays: Boolean,
  onDismiss: () -> Unit,
  onAdd: (Int) -> Unit,
) {
  val maxDuration =
    if (allowExtendedDays) EXTENDED_MAX_DURATION_MINUTES else STANDARD_MAX_DURATION_MINUTES
  var days by remember { mutableIntStateOf(0) }
  var hours by remember { mutableIntStateOf(0) }
  var minutes by remember { mutableIntStateOf(25) }

  val rawTotal =
    (if (allowExtendedDays) days * STANDARD_MAX_DURATION_MINUTES else 0) + hours * 60 + minutes
  val clampedTotal = rawTotal.coerceIn(0, maxDuration)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Quick Lock Preset") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Create a custom quick-select button for the Lock screen.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (allowExtendedDays) {
            DurationUnitStepper(
              label = "Days",
              value = days,
              maxValue = 30,
              onValueChange = { days = it },
              testTagPrefix = "preset_add_days",
              modifier = Modifier.weight(1f),
            )
          }
          DurationUnitStepper(
            label = "Hours",
            value = hours,
            maxValue = if (allowExtendedDays) 23 else 24,
            onValueChange = { hours = it },
            testTagPrefix = "preset_add_hours",
            modifier = Modifier.weight(1f),
          )
          DurationUnitStepper(
            label = "Minutes",
            value = minutes,
            maxValue = 59,
            onValueChange = { minutes = it },
            testTagPrefix = "preset_add_minutes",
            modifier = Modifier.weight(1f),
          )
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color =
            if (clampedTotal == 0) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text =
              if (clampedTotal == 0) "Enter at least 1 minute"
              else "Preset button: ${formatDurationHuman(clampedTotal)}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color =
              if (clampedTotal == 0) MaterialTheme.colorScheme.onErrorContainer
              else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onAdd(clampedTotal.coerceAtLeast(1)) },
        enabled = clampedTotal >= 1,
        modifier = Modifier.testTag("confirm_add_preset_button"),
      ) {
        SingleLineFitText(text = "Add Button")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

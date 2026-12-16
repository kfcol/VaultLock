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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import com.example.domain.PermissionStatusHelper
import com.example.service.VaultLockTileService
import com.example.ui.VaultLockUiState
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.BackToTopButton
import com.example.ui.components.CustomThemeEditorDialog
import com.example.ui.components.PaletteMiniDots
import com.example.ui.components.PermissionRequirementDialog
import com.example.ui.components.PermissionRequirementKind
import com.example.ui.components.PermissionRequirementRequest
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
import com.example.ui.widget.PresetsLockWidgetProvider
import com.example.ui.widget.StatusLockWidgetProvider
import com.example.ui.widget.StreakLockWidgetProvider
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
  onSetDrawerHeaderOptions: (Boolean, Boolean, Boolean, String) -> Unit = { _, _, _, _ -> },
  onOpenDrawerOrganizer: () -> Unit,
  onSetAppTheme: (AppThemeOption) -> Unit,
  onSetFollowSystemTheme: (Boolean) -> Unit,
  onSetCustomThemePalette: (CustomThemePalette) -> Unit = {},
  onSetThemedAppIconEnabled: (Boolean, Boolean) -> Unit = { _, _ -> },
  onSetCustomAppIconKey: (String?, Boolean) -> Unit = { _, _ -> },
  appliedLauncherPreset: AppIconPreset? = null,
  onRestartToApplyIcon: () -> Unit = {},
  onSetBlockedPopupCustomization: (String, String, Boolean) -> Unit = { _, _, _ -> },
  onSetCardDensityCompact: (Boolean) -> Unit = {},
  onShowMessage: (String) -> Unit,
  onOpenSetup: (() -> Unit)? = null,
  scrollTo: String? = null,
  onNotifySettingsSaved: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val prefs = uiState.preferences
  val appTheme = prefs.appTheme
  val followSystemTheme = prefs.followSystemTheme
  val customPalette = prefs.customThemePalette
  val systemInDark = isSystemInDarkTheme()
  val sortMode = prefs.drawerSortMode
  val folderCount = uiState.drawerFolders.size
  val hiddenFolderCount = uiState.drawerFolders.count { it.isHidden }
  val hiddenAppCount = uiState.drawerAppConfigs.values.count { it.isHidden }

  var showCustomThemeEditor by remember { mutableStateOf(false) }
  var pendingPermissionRequest by remember { mutableStateOf<PermissionRequirementRequest?>(null) }
  var speedDialInput by remember(prefs.drawerPinnedDialNumbers) {
    mutableStateOf(prefs.drawerPinnedDialNumbers)
  }
  var blockedTitleInput by remember(prefs.blockedPopupTitle) {
    mutableStateOf(prefs.blockedPopupTitle)
  }
  var blockedMsgInput by remember(prefs.blockedPopupMessage) {
    mutableStateOf(prefs.blockedPopupMessage)
  }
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
          "drawer_layout", "floating_drawer_button", "drawer_header_options" -> 1
          "app_theme", "themed_app_icon" -> 2
          "quick_tile_widgets" -> 3
          "card_density" -> 4
          "blocked_popup_customization" -> 5
          else -> -1
        }
      if (
        scrollTo == "drawer_layout" ||
          scrollTo == "floating_drawer_button" ||
          scrollTo == "drawer_header_options"
      ) {
        drawerSectionExpanded = true
      } else if (scrollTo == "app_theme" || scrollTo == "themed_app_icon") {
        themeSectionExpanded = true
      }
      if (cardIndex >= 0) {
        val scrollOffset =
          when (scrollTo) {
            "floating_drawer_button" -> 160
            "drawer_header_options" -> 340
            "themed_app_icon" -> 260
            else -> 0
          }
        listState.animateScrollToItem(cardIndex, 0)
        if (scrollOffset > 0) {
          delay(240L)
          listState.animateScrollToItem(cardIndex, scrollOffset)
        }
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
              text = "Customize themes, custom icons, drawer HUD, blocked screen style, Tile & 5 widgets.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // 1. Notification Drawer Layout
      item(key = "drawer_layout", contentType = "drawer_customization_card") {
        val allowlistCount = uiState.appLists.count { !it.isBlocklistMode }
        val isDrawerHighlighted =
          highlightedId == "drawer_layout" || highlightedId == "drawer_header_options"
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
                    if (enabled && !PermissionStatusHelper.isAccessibilityServiceEnabled(context)) {
                      pendingPermissionRequest =
                        PermissionRequirementRequest(
                          kind = PermissionRequirementKind.ACCESSIBILITY,
                          featureName = "Floating Drawer Button",
                          detail =
                            "Allagí's Accessibility Service must be enabled to render the floating Allowed Apps button over other apps during Allowlist locks.",
                        )
                    } else {
                      modifiedSettings = true
                      onSetFloatingDrawerButtonEnabled(enabled)
                    }
                  },
                )

                HorizontalDivider(
                  color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                Text(
                  text = "Drawer Header HUD & Speed Dial",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.primary,
                )

                SettingsToggleRow(
                  title = "Show clock & battery %",
                  subtitle = "Displays current time and battery percentage inside the Allowed Apps Drawer.",
                  checked = prefs.drawerShowClockBattery,
                  testTag = "toggle_drawer_clock_battery",
                  highlight = highlightedId == "drawer_header_options",
                  onCheckedChange = { enabled ->
                    modifiedSettings = true
                    onSetDrawerHeaderOptions(
                      enabled,
                      prefs.drawerShowCountdown,
                      prefs.drawerShowTorchToggle,
                      speedDialInput,
                    )
                  },
                )

                SettingsToggleRow(
                  title = "Show countdown timer bar",
                  subtitle = "Shows remaining lock time prominently above your allowed apps.",
                  checked = prefs.drawerShowCountdown,
                  testTag = "toggle_drawer_countdown",
                  onCheckedChange = { enabled ->
                    modifiedSettings = true
                    onSetDrawerHeaderOptions(
                      prefs.drawerShowClockBattery,
                      enabled,
                      prefs.drawerShowTorchToggle,
                      speedDialInput,
                    )
                  },
                )

                SettingsToggleRow(
                  title = "Show flashlight toggle",
                  subtitle = "Quick torch button in the Allowed Apps Drawer header.",
                  checked = prefs.drawerShowTorchToggle,
                  testTag = "toggle_drawer_torch",
                  onCheckedChange = { enabled ->
                    modifiedSettings = true
                    onSetDrawerHeaderOptions(
                      prefs.drawerShowClockBattery,
                      prefs.drawerShowCountdown,
                      enabled,
                      speedDialInput,
                    )
                  },
                )

                OutlinedTextField(
                  value = speedDialInput,
                  onValueChange = { speedDialInput = it },
                  label = { Text("Pinned Speed-Dial Numbers") },
                  placeholder = { Text("e.g. Mom:555-0101, 911") },
                  supportingText = {
                    Text("Comma-separated contacts or numbers shown for quick calling in the Drawer.")
                  },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("drawer_speed_dial_input"),
                )

                FilledTonalButton(
                  onClick = {
                    modifiedSettings = true
                    onSetDrawerHeaderOptions(
                      prefs.drawerShowClockBattery,
                      prefs.drawerShowCountdown,
                      prefs.drawerShowTorchToggle,
                      speedDialInput.trim(),
                    )
                    onShowMessage("Drawer speed-dial contacts saved.")
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().testTag("save_drawer_speed_dial_button"),
                ) {
                  SingleLineFitText(text = "Save Speed-Dial Numbers")
                }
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
                "Add the Allagí Quick Settings tile or place any of 5 home widgets: 1×1 Compact, 3×1 Bar, 2×2 Status, 4×1 Presets, or 2×2 Streak.",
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
                AdaptiveButtonRow(
                  first = { btnMod ->
                    OutlinedButton(
                      onClick = {
                        awm.requestPinAppWidget(
                          ComponentName(context, StatusLockWidgetProvider::class.java),
                          null,
                          null,
                        )
                      },
                      shape = RoundedCornerShape(12.dp),
                      modifier = btnMod.testTag("pin_status_widget_button"),
                    ) {
                      SingleLineFitText(text = "Pin 2×2 Status")
                    }
                  },
                  second = { btnMod ->
                    OutlinedButton(
                      onClick = {
                        awm.requestPinAppWidget(
                          ComponentName(context, PresetsLockWidgetProvider::class.java),
                          null,
                          null,
                        )
                      },
                      shape = RoundedCornerShape(12.dp),
                      modifier = btnMod.testTag("pin_presets_widget_button"),
                    ) {
                      SingleLineFitText(text = "Pin 4×1 Presets")
                    }
                  },
                )
                OutlinedButton(
                  onClick = {
                    awm.requestPinAppWidget(
                      ComponentName(context, StreakLockWidgetProvider::class.java),
                      null,
                      null,
                    )
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().testTag("pin_streak_widget_button"),
                ) {
                  SingleLineFitText(text = "Pin 2×2 Streak Widget")
                }
              }
            }
          }
        }
      }

      // 4. Card Density
      item(key = "card_density", contentType = "card_density_card") {
        val isDensityHighlighted = highlightedId == "card_density"
        val densityBorderColor by
          animateColorAsState(
            targetValue =
              if (isDensityHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "cosmetics_density_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isDensityHighlighted) 2.dp else 1.dp, densityBorderColor),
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
                  imageVector = Icons.Filled.ViewAgenda,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "List & Schedule Layout",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              StatusPill(
                text = if (prefs.cardDensityCompact) "COMPACT" else "STANDARD",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }

            SettingsToggleRow(
              title = "Compact card density",
              subtitle =
                "Tighten vertical padding on Schedules and Lists cards so more items fit on screen.",
              checked = prefs.cardDensityCompact,
              testTag = "toggle_card_density_compact",
              highlight = isDensityHighlighted,
              onCheckedChange = { enabled ->
                modifiedSettings = true
                onSetCardDensityCompact(enabled)
              },
            )
          }
        }
      }

      // 5. Blocked Screen Customization
      item(key = "blocked_popup_customization", contentType = "blocked_popup_card") {
        val isPopupHighlighted = highlightedId == "blocked_popup_customization"
        val popupBorderColor by
          animateColorAsState(
            targetValue =
              if (isPopupHighlighted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(220),
            label = "cosmetics_popup_border",
          )
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isPopupHighlighted) 2.dp else 1.dp, popupBorderColor),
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
                  imageVector = Icons.Filled.Block,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Blocked Screen Style",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              StatusPill(
                text =
                  if (prefs.blockedPopupTitle.isBlank() && prefs.blockedPopupMessage.isBlank()) "DEFAULT"
                  else "CUSTOM",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }

            Text(
              text =
                "Customize the fullscreen blocked overlay headline, motivational reminder, and today's attempt counter.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
              value = blockedTitleInput,
              onValueChange = { blockedTitleInput = it },
              label = { Text("Custom Headline") },
              placeholder = { Text("Stay focused!") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("blocked_popup_title_input"),
            )

            OutlinedTextField(
              value = blockedMsgInput,
              onValueChange = { blockedMsgInput = it },
              label = { Text("Custom Message / Quote") },
              placeholder = { Text("This app is blocked right now.") },
              maxLines = 3,
              modifier = Modifier.fillMaxWidth().testTag("blocked_popup_message_input"),
            )

            SettingsToggleRow(
              title = "Show today's blocked attempt counter",
              subtitle = "Displays how many times blocked apps were caught today on the overlay.",
              checked = prefs.blockedPopupShowAttempts,
              testTag = "toggle_blocked_popup_show_attempts",
              onCheckedChange = { showAttempts ->
                modifiedSettings = true
                onSetBlockedPopupCustomization(
                  blockedTitleInput.trim(),
                  blockedMsgInput.trim(),
                  showAttempts,
                )
              },
            )

            Button(
              onClick = {
                modifiedSettings = true
                onSetBlockedPopupCustomization(
                  blockedTitleInput.trim(),
                  blockedMsgInput.trim(),
                  prefs.blockedPopupShowAttempts,
                )
                onShowMessage("Blocked screen copy saved.")
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("save_blocked_popup_copy_button"),
            ) {
              SingleLineFitText(text = "Save Blocked Screen Copy")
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

  PermissionRequirementDialog(
    request = pendingPermissionRequest,
    onDismiss = { pendingPermissionRequest = null },
    onOpenSetup = onOpenSetup,
  )
}

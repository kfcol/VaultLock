package com.example.ui.screens

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DrawerSortMode
import com.example.domain.AlwaysAllowedPackages
import com.example.domain.AppThemeOption
import com.example.domain.ChangelogCatalog
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.formatDurationCompact
import com.example.domain.formatDurationHuman
import com.example.service.VaultLockTileService
import com.example.ui.VaultLockUiState
import com.example.ui.components.ConfigurePasswordDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.theme.AmoledBg
import com.example.ui.theme.ClassicDarkBg
import com.example.ui.theme.ClassicLightBg
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueDark
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.WarmBedtimeAmber
import com.example.ui.theme.WarmBedtimeBg
import com.example.ui.widget.CompactLockWidgetProvider
import com.example.ui.widget.WideLockWidgetProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private enum class SettingsVerifyAction {
  DISABLE_PASSWORD,
  ENABLE_EMERGENCY_AND_KEYBOARDS,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  uiState: VaultLockUiState,
  onSetSeparateAllowlists: (Boolean) -> Unit,
  onSetLockAtScheduleStart: (Boolean) -> Unit,
  onSetPreferDeviceAdminLock: (Boolean) -> Unit,
  onSetCooldownMillis: (Long) -> Unit,
  onSetAllowEmergencyAndKeyboards: (Boolean) -> Unit,
  onVerifyAndEnableEmergencyAndKeyboards: (String, (String?) -> Unit) -> Unit,
  onSetOrChangeDeactivationPassword: (String?, String, (String?) -> Unit) -> Unit,
  onDisableDeactivationPassword: (String, (String?) -> Unit) -> Unit,
  onSetDrawerSortMode: (DrawerSortMode) -> Unit,
  onOpenDrawerOrganizer: () -> Unit,
  onSetAllowExtendedLockDuration: (Boolean) -> Unit,
  onSetAppTheme: (AppThemeOption) -> Unit,
  onSetFollowSystemTheme: (Boolean) -> Unit,
  onSetGuardAndroidSettings: (Boolean) -> Unit,
  onSetPreLockDelaySeconds: (Int) -> Unit,
  onSetWarnZeroAllowedApps: (Boolean) -> Unit,
  onAddCustomDurationPreset: (Int) -> Unit,
  onRemoveCustomDurationPreset: (Int) -> Unit,
  onResetCustomDurationPresets: () -> Unit,
  onExportBackup: (Uri) -> Unit,
  onImportBackup: (Uri) -> Unit,
  onShowMessage: (String) -> Unit,
  onOpenSetup: () -> Unit,
  onOpenChangelog: () -> Unit,
  onReplayTutorial: () -> Unit,
  focusAdvancedSettingsSignal: Int = 0,
  onConsumedFocusAdvancedSettings: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isAnyLockActive = uiState.activeLockState.isAnyLockActive
  val hasPassword = uiState.preferences.hasDeactivationPassword
  val allowEmergency = uiState.preferences.allowEmergencyAndKeyboards
  val allowExtendedDuration = uiState.preferences.allowExtendedLockDuration
  val guardSettings = uiState.preferences.guardAndroidSettings
  val preLockDelaySeconds = uiState.preferences.preLockDelaySeconds
  val warnZeroAllowed = uiState.preferences.warnZeroAllowedApps
  val customPresets = uiState.preferences.customDurationPresets
  val appTheme = uiState.preferences.appTheme
  val followSystemTheme = uiState.preferences.followSystemTheme
  val systemInDark = isSystemInDarkTheme()
  val sortMode = uiState.preferences.drawerSortMode
  val folderCount = uiState.drawerFolders.size
  val hiddenCount = uiState.drawerAppConfigs.values.count { it.isHidden }
  val canEnforceLock = uiState.systemStatus.canEnforceLock

  val listState = rememberLazyListState()
  var advancedExpanded by remember { mutableStateOf(false) }
  var highlightAdvanced by remember { mutableStateOf(false) }
  var showPreAllowedPackagesDialog by remember { mutableStateOf(false) }
  var showAddPresetDialog by remember { mutableStateOf(false) }

  val exportBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        onExportBackup(uri)
      }
    }

  val importBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        onImportBackup(uri)
      }
    }

  LaunchedEffect(focusAdvancedSettingsSignal) {
    if (focusAdvancedSettingsSignal > 0) {
      advancedExpanded = true
      listState.animateScrollToItem(index = 4)
      highlightAdvanced = true
      onConsumedFocusAdvancedSettings()
      delay(2200L)
      highlightAdvanced = false
    }
  }

  var showConfigurePasswordDialog by remember { mutableStateOf(false) }
  var configurePasswordError by remember { mutableStateOf<String?>(null) }
  var isSavingPassword by remember { mutableStateOf(false) }

  var pendingVerifyAction by remember { mutableStateOf<SettingsVerifyAction?>(null) }
  var verifyPasswordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      state = listState,
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(contentType = "header") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "App Settings",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Configure deactivation password, themes, backups, and advanced lock rules.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // 1. Deactivation Password Card
      item(contentType = "password_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              1.dp,
              if (hasPassword) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
              else MaterialTheme.colorScheme.outlineVariant,
            ),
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
                  imageVector = Icons.Filled.Key,
                  contentDescription = null,
                  tint =
                    if (hasPassword) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "Deactivation Password",
                  style = MaterialTheme.typography.titleMedium,
                )
              }

              StatusPill(
                text =
                  when {
                    isAnyLockActive && hasPassword -> "LOCKED"
                    hasPassword -> "ENABLED"
                    else -> "OFF"
                  },
                containerColor =
                  when {
                    isAnyLockActive && hasPassword -> MaterialTheme.colorScheme.errorContainer
                    hasPassword -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                  },
                contentColor =
                  when {
                    isAnyLockActive && hasPassword -> MaterialTheme.colorScheme.onErrorContainer
                    hasPassword -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  },
                dotColor =
                  when {
                    isAnyLockActive && hasPassword -> MaterialTheme.colorScheme.error
                    hasPassword -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  },
              )
            }

            Text(
              text =
                "Allows deactivating all active locks and schedules from the notification drawer or inside Allagí, and blocks turning off active locks or schedules without the password.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (isAnyLockActive) {
              Text(
                text =
                  "Locked while an active lock session or schedule is running. You cannot set, change, or turn off the password right now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("password_locked_notice"),
              )
            }

            if (hasPassword) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = {
                    configurePasswordError = null
                    showConfigurePasswordDialog = true
                  },
                  enabled = !isAnyLockActive,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("change_password_button"),
                ) {
                  Text("Change Password")
                }

                OutlinedButton(
                  onClick = {
                    verifyPasswordError = null
                    pendingVerifyAction = SettingsVerifyAction.DISABLE_PASSWORD
                  },
                  enabled = !isAnyLockActive,
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      contentColor = MaterialTheme.colorScheme.error
                    ),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("disable_password_button"),
                ) {
                  Text("Turn Off")
                }
              }
            } else {
              Button(
                onClick = {
                  configurePasswordError = null
                  showConfigurePasswordDialog = true
                },
                enabled = !isAnyLockActive,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("set_password_button"),
              ) {
                Text("Enable & Set Password")
              }
            }
          }
        }
      }

      // 2. Notification Drawer Customization Card
      item(contentType = "drawer_customization_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                  imageVector = Icons.Filled.Tune,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Notification Drawer Layout",
                  style = MaterialTheme.typography.titleMedium,
                )
              }

              StatusPill(
                text = sortMode.displayLabel.uppercase(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }

            SettingsToggleRow(
              title = "Auto-sort by most used",
              subtitle =
                "Rank your most frequently launched apps first inside the notification drawer.",
              checked = sortMode == DrawerSortMode.MOST_USED,
              testTag = "settings_auto_sort_drawer_switch",
              onCheckedChange = { enabled ->
                onSetDrawerSortMode(if (enabled) DrawerSortMode.MOST_USED else DrawerSortMode.CUSTOM)
              },
            )

            Text(
              text =
                "$folderCount ${if (folderCount == 1) "folder" else "folders"} • $hiddenCount hidden ${if (hiddenCount == 1) "app" else "apps"}",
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
              Text("Customize Order, Folders & Hidden Apps")
            }
          }
        }
      }

      // 3. App Theme Card (5 themes in adaptive FlowRow)
      item(contentType = "app_theme_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                  imageVector = Icons.Filled.Palette,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "App Theme",
                  style = MaterialTheme.typography.titleMedium,
                )
              }

              StatusPill(
                text =
                  if (followSystemTheme) "AUTO (${if (systemInDark) "DARK" else "LIGHT"})"
                  else appTheme.displayLabel.uppercase(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }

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
              onCheckedChange = onSetFollowSystemTheme,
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
                    AppThemeOption.AMOLED -> AmoledBg to ElectricBlue
                  }
                Surface(
                  onClick = { onSetAppTheme(option) },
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
                          .background(bgColor),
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
                          tint = Color.White,
                          modifier = Modifier.size(13.dp),
                        )
                      }
                    }
                    Text(
                      text = option.displayLabel,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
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
          }
        }
      }

      // 4. Advanced Settings Card
      item(contentType = "advanced_settings_card") {
        val advancedBorderColor by
          animateColorAsState(
            targetValue =
              when {
                highlightAdvanced -> MaterialTheme.colorScheme.primary
                allowExtendedDuration || guardSettings ->
                  MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant
              },
            animationSpec = tween(260),
            label = "advanced_border_color",
          )

        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              width = if (highlightAdvanced) 2.dp else 1.dp,
              color = advancedBorderColor,
            ),
          modifier =
            Modifier.fillMaxWidth()
              .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(MaterialTheme.shapes.large)
                  .clickable { advancedExpanded = !advancedExpanded }
                  .padding(16.dp)
                  .testTag("advanced_settings_toggle"),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.SettingsSuggest,
                  contentDescription = null,
                  tint =
                    if (allowExtendedDuration || guardSettings) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Advanced Settings",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text =
                      "${if (allowExtendedDuration) "Up to 30d" else "24h cap"} • " +
                        "Delay: ${if (preLockDelaySeconds == 0) "Off" else "${preLockDelaySeconds}s"} • " +
                        "Exemptions: ${if (allowEmergency) "${uiState.alwaysAllowedPackages.size} pkgs" else "Off"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              Icon(
                imageVector =
                  if (advancedExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription =
                  if (advancedExpanded) "Collapse Advanced Settings"
                  else "Expand Advanced Settings",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            AnimatedVisibility(
              visible = advancedExpanded,
              enter = fadeIn(tween(220)) + expandVertically(),
              exit = fadeOut(tween(180)) + shrinkVertically(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // A. Extended Lock Duration
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Extended Lock Duration",
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                    StatusPill(
                      text = if (allowExtendedDuration) "EXTENDED" else "24H CAP",
                      containerColor =
                        if (allowExtendedDuration) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                      contentColor =
                        if (allowExtendedDuration) MaterialTheme.colorScheme.onTertiaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      dotColor =
                        if (allowExtendedDuration) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }

                  SettingsToggleRow(
                    title = "Allow multi-day locks (over 24 hours)",
                    subtitle =
                      if (allowExtendedDuration) {
                        "Locked up to 30 days. Allows setting Days, Hours, and Minutes inside Custom on the Lock screen."
                      } else {
                        "Safety cap active: one-time Lock Now sessions are capped at 24 hours max. Turn on to allow multi-day locks."
                      },
                    checked = allowExtendedDuration,
                    testTag = "toggle_extended_lock_duration",
                    onCheckedChange = onSetAllowExtendedLockDuration,
                  )

                  if (allowExtendedDuration) {
                    Text(
                      text =
                        "Double-check your allowed apps and Deactivation Password before starting a multi-day lock.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.tertiary,
                    )
                  }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // B. Pre-Allowed Exemptions (flattened header style matching other sections)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Pre-Allowed Exemptions",
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                    StatusPill(
                      text = if (allowEmergency) "ON" else "NONE",
                      containerColor =
                        if (allowEmergency) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                      contentColor =
                        if (allowEmergency) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      dotColor =
                        if (allowEmergency) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }

                  SettingsToggleRow(
                    title = "Allow Emergency Calls & Keyboards",
                    subtitle =
                      if (allowEmergency) {
                        "On by default — emergency calls, dialer apps, and enabled keyboards are automatically allowed."
                      } else {
                        "Off — zero system packages are pre-allowed. Turn on to exempt Emergency Calls, Dialer, and Keyboards."
                      },
                    checked = allowEmergency,
                    testTag = "toggle_emergency_keyboards",
                    onCheckedChange = { enable ->
                      if (enable && isAnyLockActive && hasPassword) {
                        verifyPasswordError = null
                        pendingVerifyAction = SettingsVerifyAction.ENABLE_EMERGENCY_AND_KEYBOARDS
                      } else {
                        onSetAllowEmergencyAndKeyboards(enable)
                      }
                    },
                  )

                  Surface(
                    onClick = { showPreAllowedPackagesDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    color =
                      if (allowEmergency) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                      else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border =
                      BorderStroke(
                        1.dp,
                        if (allowEmergency) MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outlineVariant,
                      ),
                    modifier = Modifier.fillMaxWidth().testTag("view_pre_allowed_packages_button"),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Visibility,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp),
                          tint =
                            if (allowEmergency) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                          text =
                            if (allowEmergency) {
                              "(${uiState.alwaysAllowedPackages.size} packages) • Tap to view list"
                            } else {
                              "(0 active) • Tap to preview packages"
                            },
                          style = MaterialTheme.typography.labelLarge,
                          color =
                            if (allowEmergency) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      Text(
                        text = "Inspect",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // C. Quick Lock Presets Customization
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Quick Lock Presets",
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(
                      onClick = onResetCustomDurationPresets,
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                      modifier = Modifier.testTag("reset_presets_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                      )
                      Spacer(Modifier.size(4.dp))
                      Text("Reset Defaults", style = MaterialTheme.typography.labelMedium)
                    }
                  }

                  Text(
                    text =
                      "Add or remove quick-select buttons shown on the Lock screen and Quick Menu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )

                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    customPresets.forEach { presetMins ->
                      InputChip(
                        selected = false,
                        onClick = { onRemoveCustomDurationPreset(presetMins) },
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
                      Text("Add Preset", style = MaterialTheme.typography.labelMedium)
                    }
                  }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // D. Enforcement Behavior & Safety
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  Text(
                    text = "Enforcement Behavior",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )

                  SettingsToggleRow(
                    title = "Guard Android Settings during lock",
                    subtitle =
                      "Strictly blocks Android System Settings during active locks to prevent tampering.",
                    checked = guardSettings,
                    testTag = "toggle_guard_android_settings",
                    onCheckedChange = onSetGuardAndroidSettings,
                  )

                  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                      text = "Pre-Lock Countdown Delay",
                      style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                      text =
                        "Brief grace window before Lock Now engages, giving you time to cancel if tapped accidentally.",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      listOf(0, 5, 10, 15, 30).forEach { seconds ->
                        FilterChip(
                          selected = preLockDelaySeconds == seconds,
                          onClick = { onSetPreLockDelaySeconds(seconds) },
                          label = { Text(if (seconds == 0) "Off" else "${seconds}s") },
                          colors =
                            FilterChipDefaults.filterChipColors(
                              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                          modifier = Modifier.testTag("pre_lock_delay_${seconds}s_chip"),
                        )
                      }
                    }
                  }

                  SettingsToggleRow(
                    title = "Warn on zero allowed apps",
                    subtitle =
                      "Ask before starting a lock or schedule with 0 user-allowed apps (pre-allowed exemptions aren't counted).",
                    checked = warnZeroAllowed,
                    testTag = "toggle_warn_zero_allowed_apps",
                    onCheckedChange = onSetWarnZeroAllowedApps,
                  )

                  SettingsToggleRow(
                    title = "Separate Lock Now & Scheduled allowlists",
                    subtitle = "Keep different allowed app lists for instant locks vs recurring schedules.",
                    checked = uiState.preferences.separateAllowlists,
                    onCheckedChange = onSetSeparateAllowlists,
                  )

                  SettingsToggleRow(
                    title = "Lock right at schedule start time",
                    subtitle = "Trigger an immediate screen lock when a schedule window opens.",
                    checked = uiState.preferences.lockAtScheduleStart,
                    onCheckedChange = onSetLockAtScheduleStart,
                  )

                  SettingsToggleRow(
                    title = "Prefer Device Admin lockNow()",
                    subtitle = "Use DevicePolicyManager instead of Accessibility lock action when Admin is enabled.",
                    checked = uiState.preferences.preferDeviceAdminLock,
                    onCheckedChange = onSetPreferDeviceAdminLock,
                  )

                  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                      text = "Lock Event Cooldown",
                      style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                      text = "Prevents duplicate locks from rapid window transitions.",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      listOf(1000L to "1.0s", 1500L to "1.5s", 2000L to "2.0s").forEach { (ms, label) ->
                        FilterChip(
                          selected = uiState.preferences.cooldownMillis == ms,
                          onClick = { onSetCooldownMillis(ms) },
                          label = { Text(label) },
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      // 5. Settings & Folder Backup Card
      item(contentType = "backup_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                imageVector = Icons.Filled.Backup,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Backup & Restore",
                style = MaterialTheme.typography.titleMedium,
              )
            }

            Text(
              text =
                "Save all settings, schedules, allowlists, drawer folders, and app arrangements to a JSON file so you can restore anytime after reinstalling.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              FilledTonalButton(
                onClick = {
                  val stamp =
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                  exportBackupLauncher.launch("allagi-backup-$stamp.json")
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("export_backup_button"),
              ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Export")
              }

              OutlinedButton(
                onClick = {
                  if (isAnyLockActive) {
                    onShowMessage("End any active lock or schedule before importing a backup.")
                  } else {
                    importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                  }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("import_backup_button"),
              ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Import")
              }
            }
          }
        }
      }

      // 6. Quick Settings Tile & Home Screen Widgets Card
      item(contentType = "shortcuts_widgets_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                Text("Add Quick Settings Tile")
              }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
              val awm = remember { AppWidgetManager.getInstance(context) }
              if (awm.isRequestPinAppWidgetSupported) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      awm.requestPinAppWidget(
                        ComponentName(context, CompactLockWidgetProvider::class.java),
                        null,
                        null,
                      )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("pin_compact_widget_button"),
                  ) {
                    Text("Pin 1×1 Widget")
                  }
                  OutlinedButton(
                    onClick = {
                      awm.requestPinAppWidget(
                        ComponentName(context, WideLockWidgetProvider::class.java),
                        null,
                        null,
                      )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("pin_wide_widget_button"),
                  ) {
                    Text("Pin 3×1 Widget")
                  }
                }
              }
            }
          }
        }
      }

      // 7. Device Setup & Permissions Card
      item(contentType = "device_setup_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              1.dp,
              if (!canEnforceLock) MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
              else MaterialTheme.colorScheme.outlineVariant,
            ),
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
                  imageVector = Icons.Filled.Build,
                  contentDescription = null,
                  tint =
                    if (canEnforceLock) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.error,
                )
                Text(
                  text = "Device Setup & Permissions",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              StatusPill(
                text = if (canEnforceLock) "READY" else "ACTION NEEDED",
                containerColor =
                  if (canEnforceLock) MaterialTheme.colorScheme.secondaryContainer
                  else MaterialTheme.colorScheme.errorContainer,
                contentColor =
                  if (canEnforceLock) MaterialTheme.colorScheme.onSecondaryContainer
                  else MaterialTheme.colorScheme.onErrorContainer,
                dotColor =
                  if (canEnforceLock) MaterialTheme.colorScheme.secondary
                  else MaterialTheme.colorScheme.error,
              )
            }

            Text(
              text =
                if (canEnforceLock) {
                  "Required locking permissions are active. Review Accessibility, Device Admin, Notifications, or Battery settings here anytime."
                } else {
                  "Required system permissions are not complete yet. Open Setup to grant Accessibility access."
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(
              onClick = onOpenSetup,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("settings_open_setup_button"),
            ) {
              Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text("Open Device Setup")
            }
          }
        }
      }

      // 8. Change Log & Tutorial Card (Bottom)
      item(contentType = "changelog_card") {
        val latest = ChangelogCatalog.entries.firstOrNull()
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                  imageVector = Icons.Filled.History,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Updates & Guide",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              if (latest != null) {
                StatusPill(
                  text = latest.versionLabel.uppercase(),
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }

            if (latest != null) {
              Text(
                text = "Latest: ${latest.title}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            FilledTonalButton(
              onClick = onReplayTutorial,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("settings_replay_tutorial_button"),
            ) {
              Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text("Replay App Tutorial")
            }

            OutlinedButton(
              onClick = onOpenChangelog,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("open_changelog_button"),
            ) {
              Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text("View Change Log")
            }
          }
        }
      }

      item(contentType = "spacer") { Spacer(Modifier.height(16.dp)) }
    }
  }

  if (showConfigurePasswordDialog) {
    ConfigurePasswordDialog(
      hasExistingPassword = hasPassword,
      externalError = configurePasswordError,
      isSaving = isSavingPassword,
      onDismiss = {
        showConfigurePasswordDialog = false
        configurePasswordError = null
      },
      onSubmit = { currentPwd, newPwd ->
        isSavingPassword = true
        onSetOrChangeDeactivationPassword(
          if (hasPassword) currentPwd else null,
          newPwd,
        ) { error ->
          isSavingPassword = false
          if (error == null) {
            showConfigurePasswordDialog = false
            configurePasswordError = null
          } else {
            configurePasswordError = error
          }
        }
      },
    )
  }

  val verifyAction = pendingVerifyAction
  if (verifyAction != null) {
    val (title, subtitle, confirmLabel) =
      when (verifyAction) {
        SettingsVerifyAction.DISABLE_PASSWORD ->
          Triple(
            "Turn Off Deactivation Password",
            "Enter your current deactivation password to remove password protection.",
            "Turn Off",
          )
        SettingsVerifyAction.ENABLE_EMERGENCY_AND_KEYBOARDS ->
          Triple(
            "Allow Emergency & Keyboards",
            "A lock is currently active. Enter your deactivation password to pre-allow Emergency Calls and Keyboards.",
            "Enable",
          )
      }

    VerifyPasswordDialog(
      title = title,
      subtitle = subtitle,
      confirmLabel = confirmLabel,
      isDestructive = verifyAction == SettingsVerifyAction.DISABLE_PASSWORD,
      errorMessage = verifyPasswordError,
      isVerifying = isVerifying,
      onDismiss = {
        pendingVerifyAction = null
        verifyPasswordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        val cb: (String?) -> Unit = { error ->
          isVerifying = false
          if (error == null) {
            pendingVerifyAction = null
            verifyPasswordError = null
          } else {
            verifyPasswordError = error
          }
        }
        when (verifyAction) {
          SettingsVerifyAction.DISABLE_PASSWORD -> onDisableDeactivationPassword(candidate, cb)
          SettingsVerifyAction.ENABLE_EMERGENCY_AND_KEYBOARDS ->
            onVerifyAndEnableEmergencyAndKeyboards(candidate, cb)
        }
      },
    )
  }

  if (showPreAllowedPackagesDialog) {
    PreAllowedPackagesDialog(
      isEnabled = allowEmergency,
      activePackageCount = uiState.alwaysAllowedPackages.size,
      onDismiss = { showPreAllowedPackagesDialog = false },
    )
  }

  if (showAddPresetDialog) {
    AddPresetDurationDialog(
      allowExtendedDays = allowExtendedDuration,
      onDismiss = { showAddPresetDialog = false },
      onAdd = { mins ->
        onAddCustomDurationPreset(mins)
        showAddPresetDialog = false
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
        Text("Add Button")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun PreAllowedPackagesDialog(
  isEnabled: Boolean,
  activePackageCount: Int,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val packageDetails = remember(activePackageCount, isEnabled) {
    AlwaysAllowedPackages.resolvePackageDetails(context)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.LocalHospital,
        contentDescription = null,
        tint = if (isEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = "Pre-Allowed Packages",
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text =
            if (isEnabled) {
              "Currently ON — $activePackageCount packages are automatically allowed during active locks:"
            } else {
              "Currently OFF (0 active). Turning on Emergency Calls & Keyboards would automatically allow these ${packageDetails.size} packages:"
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(packageDetails, key = { it.packageName }) { detail ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = detail.appLabel ?: detail.packageName,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  )
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color =
                      if (detail.isInstalled) MaterialTheme.colorScheme.secondaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerHigh,
                  ) {
                    Text(
                      text = if (detail.isInstalled) "Installed" else "Standby Rule",
                      style = MaterialTheme.typography.labelSmall,
                      color =
                        if (detail.isInstalled) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
                Text(
                  text = detail.packageName,
                  style = MaterialTheme.typography.bodySmall,
                  fontFamily = FontFamily.Monospace,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = detail.category,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("close_pre_allowed_packages_dialog"),
      ) {
        Text("Close")
      }
    },
  )
}

@Composable
private fun SettingsToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(text = title, style = MaterialTheme.typography.titleMedium)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}

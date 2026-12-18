package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SettingsPageBlockerScope
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.BlockedSettingsPageRule
import com.example.domain.RequiredPasswordKind
import com.example.domain.SettingsPageBlockerCatalog
import com.example.domain.SettingsPageCategory
import com.example.ui.ExpansionUiState
import com.example.ui.VaultLockUiState
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.BackToTopButton
import com.example.ui.components.PermissionRequirementDialog
import com.example.ui.components.PermissionRequirementKind
import com.example.ui.components.PermissionRequirementRequest
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import java.util.Locale
import kotlinx.coroutines.launch

private data class PendingSettingsBlockerGate(
  val title: String,
  val subtitle: String,
  val confirmLabel: String,
  val requiredKind: RequiredPasswordKind,
  val onApproved: () -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockedSettingsPagesScreen(
  uiState: VaultLockUiState,
  expansionState: ExpansionUiState,
  onBack: () -> Unit,
  onOpenSetup: () -> Unit,
  onSetBlockerEnabled: (Boolean) -> Unit,
  onSetBlockerScope: (SettingsPageBlockerScope) -> Unit,
  onSetReturnToSettings: (Boolean) -> Unit = {},
  onScanDeviceSettings: () -> Unit,
  onSetPageEnabled: (BlockedSettingsPageRule, Boolean) -> Unit,
  onAddCustomPage: (title: String, keywordsRaw: String) -> Boolean,
  onDeleteCustomPage: (String) -> Unit,
  onVerifyPassword: (String, (Boolean) -> Unit) -> Unit,
  onVerifyAccountabilityPassword: (String, (String?) -> Unit) -> Unit,
  onVerifyAccountabilityToken: ((String, Boolean, (String?, String?) -> Unit) -> Unit)? = null,
  onNotifySettingsSaved: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val prefs = uiState.preferences
  val blockerEnabled = prefs.settingsPageBlockerEnabled
  val blockerScope = prefs.settingsPageBlockerScope
  val returnToSettingsOnBlock = prefs.settingsPageBlockerReturnToSettings
  val allPages = expansionState.blockedSettingsPages
  val enabledCount = allPages.count { it.enabled }
  val multipleUsersRule =
    remember(allPages) {
      allPages.firstOrNull { it.id == SettingsPageBlockerCatalog.MULTIPLE_USERS_RULE_ID }
    }

  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf<SettingsPageCategory?>(null) }
  var showAddCustomDialog by remember { mutableStateOf(false) }
  var customTitleInput by remember { mutableStateOf("") }
  var customKeywordsInput by remember { mutableStateOf("") }
  var customDialogError by remember { mutableStateOf<String?>(null) }

  var pendingGate by remember { mutableStateOf<PendingSettingsBlockerGate?>(null) }
  var gateError by remember { mutableStateOf<String?>(null) }
  var isVerifyingGate by remember { mutableStateOf(false) }
  var pendingPermissionRequest by remember { mutableStateOf<PermissionRequirementRequest?>(null) }
  var modifiedSettings by remember { mutableStateOf(false) }

  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 2 } }

  val handleBack = {
    if (modifiedSettings) {
      modifiedSettings = false
      onNotifySettingsSaved()
    }
    onBack()
  }

  BackHandler(onBack = handleBack)

  val requiresAccountabilityGuard =
    AccountabilityLockPolicy.requiresAccountabilityToModifySettingsPageBlocker(prefs)

  fun resolveWeakeningPasswordKind(): RequiredPasswordKind =
    when {
      requiresAccountabilityGuard -> RequiredPasswordKind.ACCOUNTABILITY
      uiState.activeLockState.isAnyLockActive ->
        AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
          prefs = prefs,
          schedules = uiState.schedules,
          activeScheduleIds = uiState.activeScheduleIds,
        )
      else -> RequiredPasswordKind.NONE
    }

  fun requestProtectedChange(
    title: String,
    subtitle: String,
    confirmLabel: String = "Confirm",
    action: () -> Unit,
  ) {
    val kind = resolveWeakeningPasswordKind()
    if (kind == RequiredPasswordKind.NONE) {
      modifiedSettings = true
      action()
    } else {
      gateError = null
      isVerifyingGate = false
      pendingGate =
        PendingSettingsBlockerGate(
          title = title,
          subtitle = subtitle,
          confirmLabel = confirmLabel,
          requiredKind = kind,
          onApproved = action,
        )
    }
  }

  val filteredPages =
    remember(allPages, searchQuery, selectedCategory) {
      val cleanQuery = searchQuery.trim().lowercase(Locale.ROOT)
      allPages.filter { rule ->
        val matchesCategory = selectedCategory == null || rule.category == selectedCategory
        val matchesSearch =
          cleanQuery.isBlank() ||
            rule.title.lowercase(Locale.ROOT).contains(cleanQuery) ||
            rule.description.lowercase(Locale.ROOT).contains(cleanQuery) ||
            rule.titleKeywords.any { it.lowercase(Locale.ROOT).contains(cleanQuery) } ||
            rule.classNameHints.any { it.lowercase(Locale.ROOT).contains(cleanQuery) }
        matchesCategory && matchesSearch
      }
    }

  val categoryCounts =
    remember(allPages) { allPages.groupingBy { it.category }.eachCount() }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      state = listState,
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Top Bar
      item(key = "top_bar", contentType = "top_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = handleBack,
            modifier = Modifier.testTag("blocked_settings_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            SingleLineFitText(
              text = "Settings Page Blocker",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground,
              minFontSizeRatio = 0.65f,
            )
            Text(
              text = "Block specific screens inside Android Settings.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          StatusPill(
            text =
              when {
                !blockerEnabled -> "OFF"
                enabledCount == 0 -> "NO PAGES"
                else -> "$enabledCount BLOCKED"
              },
            containerColor =
              if (blockerEnabled && enabledCount > 0) MaterialTheme.colorScheme.errorContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor =
              if (blockerEnabled && enabledCount > 0) MaterialTheme.colorScheme.onErrorContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
            dotColor =
              if (blockerEnabled && enabledCount > 0) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (!uiState.systemStatus.isAccessibilityEnabled) {
        item(key = "a11y_banner", contentType = "a11y_banner") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Warning,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                )
                Text(
                  text = "Accessibility Service Required",
                  style = MaterialTheme.typography.titleSmall,
                )
              }
              Text(
                text =
                  "Allagí needs Accessibility Service enabled to detect when someone opens a blocked screen inside Android System Settings.",
                style = MaterialTheme.typography.bodySmall,
              )
              OutlinedButton(
                onClick = onOpenSetup,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("blocked_settings_setup_button"),
              ) {
                Text("Open Device Setup")
              }
            }
          }
        }
      }

      // Master Switch & Scope Card
      item(key = "master_switch_card") {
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
              Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (blockerEnabled && requiresAccountabilityGuard) {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Protected by Accountability Password",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(11.dp),
                      )
                      Text(
                        text = "ACCOUNTABILITY LOCKED",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                      )
                    }
                  }
                }
                Text(
                  text = "Block Individual Settings Pages",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text =
                    "Off by default. When enabled, navigating to any checked Settings page exits it immediately while leaving safe Settings accessible.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = blockerEnabled,
                onCheckedChange = { enable ->
                  if (!enable) {
                    requestProtectedChange(
                      title = "Turn Off Settings Page Blocker",
                      subtitle =
                        "Turning this off allows access to blocked Android Settings screens such as Multiple Users.",
                      confirmLabel = "Turn Off",
                    ) {
                      onSetBlockerEnabled(false)
                    }
                  } else if (!uiState.systemStatus.isAccessibilityEnabled) {
                    pendingPermissionRequest =
                      PermissionRequirementRequest(
                        kind = PermissionRequirementKind.ACCESSIBILITY,
                        featureName = "Settings Page Blocker",
                        detail =
                          "Enable Allagí's Accessibility Service in Android Settings so it can detect and block selected Settings screens.",
                      )
                  } else {
                    modifiedSettings = true
                    onSetBlockerEnabled(true)
                  }
                },
                modifier = Modifier.testTag("blocked_settings_master_switch"),
              )
            }

            if (blockerEnabled && enabledCount == 0) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text =
                    "Select at least one Settings page below (such as Multiple Users / Other Profiles) to start blocking.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.padding(10.dp),
                )
              }
            } else if (!blockerEnabled && enabledCount > 0) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text =
                      "$enabledCount ${if (enabledCount == 1) "page is" else "pages are"} selected, but the master switch is OFF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                  )
                  FilledTonalButton(
                    onClick = {
                      if (!uiState.systemStatus.isAccessibilityEnabled) {
                        pendingPermissionRequest =
                          PermissionRequirementRequest(
                            kind = PermissionRequirementKind.ACCESSIBILITY,
                            featureName = "Settings Page Blocker",
                            detail =
                              "Enable Allagí's Accessibility Service in Android Settings so it can detect and block selected Settings screens.",
                          )
                      } else {
                        modifiedSettings = true
                        onSetBlockerEnabled(true)
                      }
                    },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("blocked_settings_quick_enable_button"),
                  ) {
                    SingleLineFitText("Enable Now")
                  }
                }
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            Text(
              text = "Enforcement Scope",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FilterChip(
                selected = blockerScope == SettingsPageBlockerScope.ALWAYS,
                onClick = {
                  if (blockerScope != SettingsPageBlockerScope.ALWAYS) {
                    modifiedSettings = true
                    onSetBlockerScope(SettingsPageBlockerScope.ALWAYS)
                  }
                },
                label = { Text("Always (24/7)") },
                leadingIcon =
                  if (blockerScope == SettingsPageBlockerScope.ALWAYS) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                  } else null,
                modifier = Modifier.testTag("blocked_settings_scope_always"),
              )
              FilterChip(
                selected = blockerScope == SettingsPageBlockerScope.DURING_LOCK,
                onClick = {
                  if (blockerScope != SettingsPageBlockerScope.DURING_LOCK) {
                    if (blockerEnabled) {
                      requestProtectedChange(
                        title = "Restrict Blocker to Active Locks",
                        subtitle =
                          "Switching to During Active Lock Only will allow blocked Settings pages whenever no lock timer or schedule is running.",
                        confirmLabel = "Switch Scope",
                      ) {
                        onSetBlockerScope(SettingsPageBlockerScope.DURING_LOCK)
                      }
                    } else {
                      modifiedSettings = true
                      onSetBlockerScope(SettingsPageBlockerScope.DURING_LOCK)
                    }
                  }
                },
                label = { Text("During Active Lock Only") },
                leadingIcon =
                  if (blockerScope == SettingsPageBlockerScope.DURING_LOCK) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                  } else null,
                modifier = Modifier.testTag("blocked_settings_scope_during_lock"),
              )
            }

            Text(
              text =
                if (blockerScope == SettingsPageBlockerScope.ALWAYS) {
                  "Always (24/7) keeps selected pages like Multiple Users blocked at all times — even between scheduled focus locks."
                } else {
                  "During Active Lock Only enforces these page blocks whenever a Lock Now timer or active schedule is running (with full Android Settings Guard off)."
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = "Go Back to Settings on Block",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    if (returnToSettingsOnBlock) {
                      "On by default. The blocked popup button says \"Go Back to Settings\" and returns you to the main Android Settings screen instead of Home."
                    } else {
                      "Off — the blocked popup shows \"Return to Home\" and exits Settings to the home screen."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = returnToSettingsOnBlock,
                onCheckedChange = { enable ->
                  if (!enable) {
                    requestProtectedChange(
                      title = "Turn Off Go Back to Settings",
                      subtitle =
                        "Turning this off sends blocked Settings popups back to the Home screen instead of returning to main Android Settings.",
                      confirmLabel = "Turn Off",
                    ) {
                      onSetReturnToSettings(false)
                    }
                  } else {
                    modifiedSettings = true
                    onSetReturnToSettings(true)
                  }
                },
                modifier = Modifier.testTag("blocked_settings_return_to_settings_switch"),
              )
            }
          }
        }
      }

      // Featured Quick-Toggle Highlight: Block Multiple Users / Profiles
      if (multipleUsersRule != null) {
        item(key = "featured_multiple_users", contentType = "featured_multiple_users") {
          val isOn = multipleUsersRule.enabled
          Surface(
            shape = MaterialTheme.shapes.large,
            color =
              if (isOn) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
              else MaterialTheme.colorScheme.surfaceContainer,
            border =
              BorderStroke(
                width = if (isOn) 1.5.dp else 1.dp,
                color =
                  if (isOn) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier = Modifier.fillMaxWidth().testTag("featured_multiple_users_card"),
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
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector = Icons.Filled.PersonOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                  StatusPill(
                    text = "PROFILE CREATION GUARD",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
                Switch(
                  checked = isOn,
                  onCheckedChange = { checked ->
                    if (!checked) {
                      requestProtectedChange(
                        title = "Unblock Multiple Users / Profiles",
                        subtitle =
                          "Unblocking this page allows opening Multiple Users and creating another user or profile on the device.",
                        confirmLabel = "Unblock",
                      ) {
                        onSetPageEnabled(multipleUsersRule, false)
                      }
                    } else {
                      modifiedSettings = true
                      onSetPageEnabled(multipleUsersRule, true)
                    }
                  },
                  modifier = Modifier.testTag("blocked_settings_featured_users_switch"),
                )
              }
              Text(
                text = "Block Adding Other Users / Profiles",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "Blocks Multiple Users, Other Users, Add User, and Guest User creation screens inside Android Settings so another profile cannot be created on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Scan Device Settings + Add Custom Page + Search + Category Filter Chips
      item(key = "browse_controls", contentType = "browse_controls") {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AdaptiveButtonRow(
            first = { btnMod ->
              OutlinedButton(
                onClick = onScanDeviceSettings,
                enabled = !expansionState.isScanningSettingsPages,
                shape = RoundedCornerShape(12.dp),
                modifier = btnMod.testTag("scan_device_settings_button"),
              ) {
                if (expansionState.isScanningSettingsPages) {
                  CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                  )
                } else {
                  Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                }
                Spacer(Modifier.size(6.dp))
                SingleLineFitText(
                  if (expansionState.isScanningSettingsPages) "Scanning..." else "Scan Phone Settings"
                )
              }
            },
            second = { btnMod ->
              FilledTonalButton(
                onClick = {
                  customTitleInput = ""
                  customKeywordsInput = ""
                  customDialogError = null
                  showAddCustomDialog = true
                },
                shape = RoundedCornerShape(12.dp),
                modifier = btnMod.testTag("add_custom_settings_page_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Add,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(6.dp))
                SingleLineFitText("Custom Page")
              }
            },
          )

          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search Settings pages (e.g. user, developer, admin)") },
            leadingIcon = {
              Icon(imageVector = Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(
                  onClick = { searchQuery = "" },
                  modifier = Modifier.testTag("blocked_settings_search_clear"),
                ) {
                  Icon(imageVector = Icons.Filled.Close, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("blocked_settings_search_input"),
          )

          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
          ) {
            item(key = "cat_all", contentType = "category_chip") {
              FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All (${allPages.size})") },
                modifier = Modifier.testTag("settings_category_chip_all"),
              )
            }
            items(
              items = SettingsPageCategory.entries,
              key = { it.name },
              contentType = { "category_chip" },
            ) { category ->
              val count = categoryCounts[category] ?: 0
              if (count > 0) {
                FilterChip(
                  selected = selectedCategory == category,
                  onClick = {
                    selectedCategory = if (selectedCategory == category) null else category
                  },
                  label = { Text("${category.label} ($count)") },
                  modifier = Modifier.testTag("settings_category_chip_${category.name.lowercase(Locale.ROOT)}"),
                )
              }
            }
          }
        }
      }

      if (filteredPages.isEmpty()) {
        item(key = "empty_filtered", contentType = "empty_filtered") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(22.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
              )
              Text(
                text = "No Matching Settings Pages",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text =
                  "Try clearing your search filter, scanning this phone's Settings activities, or adding a Custom Page rule.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(
          items = filteredPages,
          key = { it.id },
          contentType = { "blocked_settings_rule" },
        ) { rule ->
          BlockedSettingsPageRuleCard(
            rule = rule,
            requiresAccountabilityGuard = requiresAccountabilityGuard,
            onToggle = { checked ->
              if (!checked) {
                requestProtectedChange(
                  title = "Unblock \"${rule.title}\"",
                  subtitle =
                    "Allowing this Android Settings screen will let anyone open it on this device.",
                  confirmLabel = "Unblock",
                ) {
                  onSetPageEnabled(rule, false)
                }
              } else {
                modifiedSettings = true
                onSetPageEnabled(rule, true)
              }
            },
            onDelete =
              if (rule.isCustom) {
                {
                  if (rule.enabled) {
                    requestProtectedChange(
                      title = "Delete \"${rule.title}\"",
                      subtitle =
                        "Deleting this active rule removes blocking for this Android Settings page.",
                      confirmLabel = "Delete",
                    ) {
                      onDeleteCustomPage(rule.id)
                    }
                  } else {
                    modifiedSettings = true
                    onDeleteCustomPage(rule.id)
                  }
                }
              } else null,
          )
        }
      }

      item(key = "bottom_spacer") { Spacer(Modifier.height(52.dp)) }
    }

    BackToTopButton(
      visible = showBackToTop,
      onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
    )
  }

  if (showAddCustomDialog) {
    AlertDialog(
      onDismissRequest = { showAddCustomDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.Shield,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text("Add Custom Settings Page") },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text =
              "Enter a friendly name and comma-separated page headers, controls, or Activity class names from Android Settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = customTitleInput,
            onValueChange = {
              customTitleInput = it
              customDialogError = null
            },
            label = { Text("Rule Name") },
            placeholder = { Text("e.g. Guest & User Controls") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_settings_page_title_input"),
          )
          OutlinedTextField(
            value = customKeywordsInput,
            onValueChange = {
              customKeywordsInput = it
              customDialogError = null
            },
            label = { Text("Page Headers or Class Keywords") },
            placeholder = { Text("e.g. Add user, GuestUser, PrivateSpace") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("custom_settings_page_keywords_input"),
          )
          if (customDialogError != null) {
            Text(
              text = customDialogError.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val added = onAddCustomPage(customTitleInput, customKeywordsInput)
            if (added) {
              modifiedSettings = true
              showAddCustomDialog = false
            } else {
              customDialogError = "Enter a rule name and at least one keyword (3+ characters)."
            }
          },
          modifier = Modifier.testTag("save_custom_settings_page_button"),
        ) {
          Text("Add & Block")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddCustomDialog = false }) { Text("Cancel") }
      },
    )
  }

  pendingGate?.let { gate ->
    val isAcc = gate.requiredKind == RequiredPasswordKind.ACCOUNTABILITY
    VerifyPasswordDialog(
      title = gate.title,
      subtitle = gate.subtitle,
      confirmLabel = gate.confirmLabel,
      isDestructive = true,
      isAccountabilityPassword = isAcc,
      hasBoundNfc = isAcc && prefs.hasAccountabilityNfcTag,
      hasBoundQr = isAcc && prefs.hasAccountabilityQrCode,
      onVerifyPartnerToken = if (isAcc) onVerifyAccountabilityToken else null,
      errorMessage = gateError,
      isVerifying = isVerifyingGate,
      onDismiss = {
        pendingGate = null
        gateError = null
      },
      onConfirm = { candidate ->
        isVerifyingGate = true
        if (isAcc) {
          onVerifyAccountabilityPassword(candidate) { err ->
            isVerifyingGate = false
            if (err == null) {
              modifiedSettings = true
              val approved = gate.onApproved
              pendingGate = null
              gateError = null
              approved()
            } else {
              gateError = err
            }
          }
        } else {
          onVerifyPassword(candidate) { ok ->
            isVerifyingGate = false
            if (ok) {
              modifiedSettings = true
              val approved = gate.onApproved
              pendingGate = null
              gateError = null
              approved()
            } else {
              gateError = "Incorrect deactivation password."
            }
          }
        }
      },
    )
  }

  PermissionRequirementDialog(
    request = pendingPermissionRequest,
    onDismiss = { pendingPermissionRequest = null },
    onOpenSetup = onOpenSetup,
  )
}

@Composable
private fun BlockedSettingsPageRuleCard(
  rule: BlockedSettingsPageRule,
  requiresAccountabilityGuard: Boolean,
  onToggle: (Boolean) -> Unit,
  onDelete: (() -> Unit)?,
) {
  val keywordsPreview =
    remember(rule) {
      (rule.titleKeywords + rule.classNameHints).distinct().take(4).joinToString(", ")
    }
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (rule.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
          else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = Modifier.fillMaxWidth().testTag("blocked_settings_rule_${rule.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          StatusPill(
            text =
              when {
                rule.isCustom -> "CUSTOM"
                rule.isDeviceDiscovered -> "ON THIS DEVICE"
                else -> rule.category.label.uppercase(Locale.ROOT)
              },
            containerColor =
              if (rule.enabled) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor =
              if (rule.enabled) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (rule.enabled && requiresAccountabilityGuard) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = "Protected by Accountability Password",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(14.dp),
            )
          }
        }
        Text(
          text = rule.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = rule.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (keywordsPreview.isNotBlank()) {
          Text(
            text = "Matches: $keywordsPreview",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      if (onDelete != null) {
        IconButton(
          onClick = onDelete,
          modifier = Modifier.testTag("blocked_settings_delete_${rule.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Delete custom Settings page rule",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
      Switch(
        checked = rule.enabled,
        onCheckedChange = onToggle,
        modifier = Modifier.testTag("blocked_settings_toggle_${rule.id}"),
      )
    }
  }
}

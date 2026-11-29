package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllowlistScope
import com.example.data.AppFilterMode
import com.example.ui.VaultLockUiState
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill

private data class AllowlistScopeChoice(
  val key: String,
  val label: String,
  val count: Int,
)

private val SETTINGS_GUARD_PACKAGES =
  setOf(
    "com.android.settings",
    "com.samsung.android.settings",
    "com.oneplus.settings",
    "com.oplus.settings",
  )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AllowlistScreen(
  uiState: VaultLockUiState,
  onSelectScopeKey: (String) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onToggleShowSystemApps: (Boolean) -> Unit,
  onToggleShowOnlyAllowed: (Boolean) -> Unit,
  onToggleAppAllowed: (String, String, Boolean) -> Unit,
  onSelectAll: (List<String>, String, String) -> Unit,
  onSelectNone: (String, String) -> Unit,
  onCopyAllowlist: (String, String, String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val customSchedules = remember(uiState.schedules) {
    uiState.schedules.filter { it.useCustomAllowlist }
  }

  val scopeChoices =
    remember(
      uiState.preferences.separateAllowlists,
      uiState.preferences.lockNowFilterMode,
      uiState.allowedPackagesByScope,
      customSchedules,
    ) {
      buildList {
        val lockNowAllowedChoice =
          AllowlistScopeChoice(
            key = AllowlistScope.LOCK_NOW.storageKey,
            label = "Lock Now Allowed",
            count = uiState.allowedPackagesByScope[AllowlistScope.LOCK_NOW.storageKey]?.size ?: 0,
          )
        val lockNowBlockedChoice =
          AllowlistScopeChoice(
            key = AllowlistScope.LOCK_NOW_BLOCKED.storageKey,
            label = "Lock Now Blocked",
            count =
              uiState.allowedPackagesByScope[AllowlistScope.LOCK_NOW_BLOCKED.storageKey]?.size ?: 0,
          )
        if (uiState.preferences.lockNowFilterMode == AppFilterMode.BLOCKLIST) {
          add(lockNowBlockedChoice)
          add(lockNowAllowedChoice)
        } else {
          add(lockNowAllowedChoice)
          add(lockNowBlockedChoice)
        }

        if (uiState.preferences.separateAllowlists) {
          add(
            AllowlistScopeChoice(
              key = AllowlistScope.SCHEDULED.storageKey,
              label = "Scheduled Allowed",
              count = uiState.allowedPackagesByScope[AllowlistScope.SCHEDULED.storageKey]?.size ?: 0,
            )
          )
          add(
            AllowlistScopeChoice(
              key = AllowlistScope.SCHEDULED_BLOCKED.storageKey,
              label = "Scheduled Blocked",
              count =
                uiState.allowedPackagesByScope[AllowlistScope.SCHEDULED_BLOCKED.storageKey]?.size
                  ?: 0,
            )
          )
        }

        for (schedule in customSchedules) {
          val key =
            if (schedule.isBlocklistMode) AllowlistScope.scheduleBlockedScopeKey(schedule.id)
            else AllowlistScope.scheduleScopeKey(schedule.id)
          val baseLabel = schedule.label.ifBlank { "Schedule #${schedule.id}" }
          add(
            AllowlistScopeChoice(
              key = key,
              label = if (schedule.isBlocklistMode) "$baseLabel (Blocked)" else baseLabel,
              count = uiState.allowedPackagesByScope[key]?.size ?: 0,
            )
          )
        }
      }
    }

  val activeChoice =
    scopeChoices.firstOrNull { it.key == uiState.selectedAllowlistScopeKey } ?: scopeChoices.first()
  val effectiveScopeKey = activeChoice.key
  val isBlockedModeScope = AllowlistScope.isBlockedScope(effectiveScopeKey)
  val currentSelectedSet = uiState.allowedPackagesByScope[effectiveScopeKey].orEmpty()

  val queryLower = uiState.allowlistSearchQuery.trim().lowercase()
  val filteredApps =
    remember(
      uiState.installedApps,
      queryLower,
      uiState.showSystemAppsInAllowlist,
      uiState.showOnlyAllowedInAllowlist,
      currentSelectedSet,
    ) {
      uiState.installedApps.filter { app ->
        val matchesSystem = uiState.showSystemAppsInAllowlist || !app.isSystemApp
        val matchesFilter =
          !uiState.showOnlyAllowedInAllowlist || currentSelectedSet.contains(app.packageName)
        val matchesQuery =
          queryLower.isEmpty() ||
            app.label.lowercase().contains(queryLower) ||
            app.packageName.lowercase().contains(queryLower)
        matchesSystem && matchesFilter && matchesQuery
      }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = if (isBlockedModeScope) "Blocked Apps" else "Allowed Apps",
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text =
                if (isBlockedModeScope) {
                  "Only apps switched ON below are blocked during this lock."
                } else {
                  "No app limit — allow everything you actually need."
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          StatusPill(
            text =
              if (isBlockedModeScope) "${currentSelectedSet.size} blocked"
              else "${currentSelectedSet.size} allowed",
            containerColor =
              if (isBlockedModeScope) MaterialTheme.colorScheme.errorContainer
              else MaterialTheme.colorScheme.secondaryContainer,
            contentColor =
              if (isBlockedModeScope) MaterialTheme.colorScheme.onErrorContainer
              else MaterialTheme.colorScheme.onSecondaryContainer,
            dotColor =
              if (isBlockedModeScope) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.secondary,
          )
        }
      }

      if (scopeChoices.size == 2) {
        item {
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            scopeChoices.forEachIndexed { idx, choice ->
              SegmentedButton(
                selected = effectiveScopeKey == choice.key,
                onClick = { onSelectScopeKey(choice.key) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                label = {
                  SingleLineFitText(
                    text = "${choice.label} (${choice.count})",
                  )
                },
                modifier = Modifier.testTag("scope_tab_${choice.key}"),
              )
            }
          }
        }
      } else if (scopeChoices.size > 2) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Editing App List Profile",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              scopeChoices.forEach { choice ->
                val selected = effectiveScopeKey == choice.key
                val isBlockChip = AllowlistScope.isBlockedScope(choice.key)
                FilterChip(
                  selected = selected,
                  onClick = { onSelectScopeKey(choice.key) },
                  label = { SingleLineFitText("${choice.label} (${choice.count})") },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor =
                        if (isBlockChip) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor =
                        if (isBlockChip) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  modifier = Modifier.testTag("scope_chip_${choice.key}"),
                )
              }
            }
          }
        }
      }

      // Search & Filters
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = uiState.allowlistSearchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search installed apps or packages...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
              if (uiState.allowlistSearchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }) {
                  Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("allowlist_search_input"),
          )

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FilterChip(
              selected = uiState.showOnlyAllowedInAllowlist,
              onClick = { onToggleShowOnlyAllowed(!uiState.showOnlyAllowedInAllowlist) },
              label = { SingleLineFitText(if (isBlockedModeScope) "Blocked Only" else "Allowed Only") },
            )
            FilterChip(
              selected = uiState.showSystemAppsInAllowlist,
              onClick = { onToggleShowSystemApps(!uiState.showSystemAppsInAllowlist) },
              label = { SingleLineFitText("Include System Apps") },
            )
          }

          AdaptiveButtonRow(
            first = { btnMod ->
              OutlinedButton(
                onClick = {
                  onSelectAll(
                    filteredApps.map { it.packageName },
                    effectiveScopeKey,
                    activeChoice.label,
                  )
                },
                modifier = btnMod.testTag("select_all_apps_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.AllInclusive, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                SingleLineFitText("Select All (${filteredApps.size})")
              }
            },
            second = { btnMod ->
              OutlinedButton(
                onClick = { onSelectNone(effectiveScopeKey, activeChoice.label) },
                modifier = btnMod.testTag("select_none_apps_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                SingleLineFitText("Select None")
              }
            },
          )

          if (scopeChoices.size > 1) {
            val copySource =
              scopeChoices.firstOrNull {
                it.key != effectiveScopeKey &&
                  AllowlistScope.isBlockedScope(it.key) == isBlockedModeScope
              } ?: scopeChoices.firstOrNull { it.key != effectiveScopeKey }
            if (copySource != null) {
              TextButton(
                onClick = {
                  onCopyAllowlist(
                    copySource.key,
                    effectiveScopeKey,
                    copySource.label,
                    activeChoice.label,
                  )
                },
                modifier = Modifier.align(Alignment.End),
              ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                SingleLineFitText("Copy from ${copySource.label}")
              }
            }
          }
        }
      }

      if (uiState.isLoadingApps) {
        item {
          Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        }
      } else if (filteredApps.isEmpty()) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("No matching apps", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Try clearing your search or enabling 'Include System Apps'.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(
          items = filteredApps,
          key = { it.packageName },
          contentType = { "allowlist_app_row" },
        ) { app ->
          val isAlwaysAllowed = uiState.alwaysAllowedPackages.contains(app.packageName)
          val isSelected =
            if (isBlockedModeScope) {
              !isAlwaysAllowed && currentSelectedSet.contains(app.packageName)
            } else {
              isAlwaysAllowed || currentSelectedSet.contains(app.packageName)
            }
          val isSettingsGuarded =
            uiState.preferences.guardAndroidSettings &&
              SETTINGS_GUARD_PACKAGES.contains(app.packageName)
          val borderColor by
            animateColorAsState(
              targetValue =
                when {
                  isSettingsGuarded -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                  isBlockedModeScope && isSelected -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                  !isBlockedModeScope && isSelected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                  else -> MaterialTheme.colorScheme.outlineVariant
                },
              animationSpec = tween(200),
              label = "allowlist_row_border",
            )

          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, borderColor),
            modifier =
              Modifier.fillMaxWidth()
                .animateItem()
                .clip(MaterialTheme.shapes.medium)
                .clickable(enabled = !isAlwaysAllowed) {
                  onToggleAppAllowed(app.packageName, effectiveScopeKey, !isSelected)
                }
                .testTag("app_row_${app.packageName}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              AppIconThumbnail(
                packageName = app.packageName,
                contentDescription = app.label,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = app.label,
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    when {
                      isSettingsGuarded -> "Guarded while locked (Advanced Settings)"
                      isAlwaysAllowed && isBlockedModeScope ->
                        "Emergency/Keyboard exemption (never blocked)"
                      isAlwaysAllowed -> "Pre-allowed (Emergency & Keyboards)"
                      isBlockedModeScope && isSelected -> "Blocked during this lock"
                      else -> app.packageName
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color =
                    when {
                      isSettingsGuarded -> MaterialTheme.colorScheme.error
                      isBlockedModeScope && isSelected -> MaterialTheme.colorScheme.error
                      isAlwaysAllowed -> MaterialTheme.colorScheme.primary
                      else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Switch(
                checked = isSelected,
                enabled = !isAlwaysAllowed,
                onCheckedChange = { checked ->
                  onToggleAppAllowed(app.packageName, effectiveScopeKey, checked)
                },
              )
            }
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}

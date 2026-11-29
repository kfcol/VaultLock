package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AllowlistScope
import com.example.data.AppListEntity
import com.example.data.InstalledAppInfo

private val SETTINGS_GUARD_PACKAGES =
  setOf(
    "com.android.settings",
    "com.samsung.android.settings",
    "com.oneplus.settings",
    "com.oplus.settings",
  )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppListEditorDialog(
  initialList: AppListEntity?,
  initialPackages: Set<String>,
  isInitiallyDefault: Boolean,
  isFirstListEver: Boolean,
  installedApps: List<InstalledAppInfo>,
  alwaysAllowedPackages: Set<String>,
  guardAndroidSettings: Boolean,
  requiresPasswordToSave: Boolean = false,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    isBlocklistMode: Boolean,
    selectedPackages: Set<String>,
    setAsDefault: Boolean,
  ) -> Unit,
) {
  var name by remember(initialList?.id) { mutableStateOf(initialList?.name ?: "") }
  var isBlocklistMode by remember(initialList?.id) {
    mutableStateOf(initialList?.isBlocklistMode ?: false)
  }
  var setAsDefault by remember(initialList?.id, isInitiallyDefault, isFirstListEver) {
    mutableStateOf(if (initialList == null) isFirstListEver else isInitiallyDefault)
  }
  var selectedPackages by remember(initialList?.id, initialPackages) {
    mutableStateOf(initialPackages)
  }
  var searchQuery by remember { mutableStateOf("") }
  var showSystemApps by remember { mutableStateOf(false) }
  var showSelectedOnly by remember { mutableStateOf(false) }

  val accentColor by
    animateColorAsState(
      targetValue =
        if (isBlocklistMode) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.secondary,
      animationSpec = tween(220),
      label = "list_editor_accent",
    )

  val queryLower = searchQuery.trim().lowercase()
  val filteredApps =
    remember(installedApps, queryLower, showSystemApps, showSelectedOnly, selectedPackages) {
      installedApps.filter { app ->
        val matchesSystem = showSystemApps || !app.isSystemApp
        val matchesSelected = !showSelectedOnly || selectedPackages.contains(app.packageName)
        val matchesQuery =
          queryLower.isEmpty() ||
            app.label.lowercase().contains(queryLower) ||
            app.packageName.lowercase().contains(queryLower)
        matchesSystem && matchesSelected && matchesQuery
      }
    }

  val effectiveSelectedCount =
    remember(selectedPackages, alwaysAllowedPackages, isBlocklistMode) {
      if (isBlocklistMode) {
        selectedPackages.count { !alwaysAllowedPackages.contains(it) }
      } else {
        selectedPackages.size
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.7f)),
      tonalElevation = 8.dp,
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 20.dp)
          .widthIn(max = 560.dp)
          .heightIn(max = 740.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Header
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
              imageVector = if (isBlocklistMode) Icons.Filled.Block else Icons.Filled.CheckCircle,
              contentDescription = null,
              tint = accentColor,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (initialList == null) "New App List" else "Edit App List",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  if (isBlocklistMode) "$effectiveSelectedCount blocked"
                  else "$effectiveSelectedCount allowed",
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
          }
        }

        if (requiresPasswordToSave) {
          Text(
            text = "This list is currently enforcing an active lock — saving changes will require your deactivation password.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
          )
        }

        // List Name
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("List Name") },
          placeholder = {
            Text(if (isBlocklistMode) "e.g. Social Media Block" else "e.g. Work Focus")
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("list_editor_name_input"),
        )

        // Allowlist <-> Blocklist Toggle
        Surface(
          shape = RoundedCornerShape(14.dp),
          color =
            if (isBlocklistMode) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .clickable { isBlocklistMode = !isBlocklistMode }
              .testTag("list_editor_type_toggle_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = if (isBlocklistMode) "Blocklist Mode" else "Allowlist Mode",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                StatusPill(
                  text = if (isBlocklistMode) "BLOCKLIST" else "ALLOWLIST",
                  containerColor =
                    if (isBlocklistMode) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.secondaryContainer,
                  contentColor =
                    if (isBlocklistMode) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                  dotColor = accentColor,
                )
              }
              Text(
                text =
                  if (isBlocklistMode) {
                    "Only switched-on apps are blocked; all others stay usable."
                  } else {
                    "Only switched-on apps are allowed; all others lock the screen."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = isBlocklistMode,
              onCheckedChange = { isBlocklistMode = it },
              colors =
                SwitchDefaults.colors(
                  checkedThumbColor = MaterialTheme.colorScheme.onError,
                  checkedTrackColor = MaterialTheme.colorScheme.error,
                  uncheckedThumbColor = MaterialTheme.colorScheme.onSecondary,
                  uncheckedTrackColor = MaterialTheme.colorScheme.secondary,
                ),
              modifier = Modifier.testTag("list_editor_type_switch"),
            )
          }
        }

        // Default List Toggle
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .clickable { setAsDefault = !setAsDefault },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint =
                  if (setAsDefault) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Column {
                Text(
                  text = "Default List",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = "Used automatically when Lock Now or a schedule relies on your default.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = setAsDefault,
              onCheckedChange = { setAsDefault = it },
              modifier = Modifier.testTag("list_editor_default_switch"),
            )
          }
        }

        // App Search & Filter Bar
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search apps...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("list_editor_search_input"),
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(
            selected = showSelectedOnly,
            onClick = { showSelectedOnly = !showSelectedOnly },
            label = {
              SingleLineFitText(
                if (isBlocklistMode) "Blocked Only ($effectiveSelectedCount)"
                else "Allowed Only ($effectiveSelectedCount)"
              )
            },
          )
          FilterChip(
            selected = showSystemApps,
            onClick = { showSystemApps = !showSystemApps },
            label = { SingleLineFitText("System Apps") },
          )
        }

        AdaptiveButtonRow(
          horizontalSpacing = 8.dp,
          first = { btnMod ->
            OutlinedButton(
              onClick = {
                selectedPackages = selectedPackages + filteredApps.map { it.packageName }
              },
              shape = RoundedCornerShape(10.dp),
              modifier = btnMod.testTag("list_editor_select_all_button"),
            ) {
              Icon(Icons.Filled.AllInclusive, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.size(4.dp))
              SingleLineFitText("Select All (${filteredApps.size})")
            }
          },
          second = { btnMod ->
            OutlinedButton(
              onClick = {
                val visibleSet = filteredApps.map { it.packageName }.toSet()
                selectedPackages =
                  if (queryLower.isEmpty() && !showSystemApps && !showSelectedOnly) {
                    emptySet()
                  } else {
                    selectedPackages - visibleSet
                  }
              },
              shape = RoundedCornerShape(10.dp),
              modifier = btnMod.testTag("list_editor_select_none_button"),
            ) {
              SingleLineFitText("Select None")
            }
          },
        )

        // Installed Apps List
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 160.dp, max = 280.dp),
        ) {
          if (filteredApps.isEmpty()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text("No matching apps", style = MaterialTheme.typography.titleSmall)
              Text(
                text = "Try clearing search or toggling System Apps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            LazyColumn(
              verticalArrangement = Arrangement.spacedBy(2.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              items(
                items = filteredApps,
                key = { it.packageName },
                contentType = { "editor_app_row" },
              ) { appInfo ->
                val isAlwaysAllowed = alwaysAllowedPackages.contains(appInfo.packageName)
                val isChecked =
                  if (isBlocklistMode) {
                    !isAlwaysAllowed && selectedPackages.contains(appInfo.packageName)
                  } else {
                    isAlwaysAllowed || selectedPackages.contains(appInfo.packageName)
                  }
                val isSettingsGuarded =
                  guardAndroidSettings && SETTINGS_GUARD_PACKAGES.contains(appInfo.packageName)

                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clickable(enabled = !isAlwaysAllowed) {
                        selectedPackages =
                          if (isChecked) selectedPackages - appInfo.packageName
                          else selectedPackages + appInfo.packageName
                      }
                      .padding(horizontal = 12.dp, vertical = 8.dp)
                      .testTag("editor_app_row_${appInfo.packageName}"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  AppIconThumbnail(
                    packageName = appInfo.packageName,
                    contentDescription = appInfo.label,
                    size = 36.dp,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = appInfo.label,
                      style = MaterialTheme.typography.bodyLarge,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text =
                        when {
                          isSettingsGuarded -> "Guarded while locked"
                          isAlwaysAllowed -> "Pre-allowed exemption"
                          isBlocklistMode && isChecked -> "Blocked"
                          else -> appInfo.packageName
                        },
                      style = MaterialTheme.typography.bodySmall,
                      color =
                        when {
                          isSettingsGuarded || (isBlocklistMode && isChecked) ->
                            MaterialTheme.colorScheme.error
                          isAlwaysAllowed -> MaterialTheme.colorScheme.primary
                          else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Switch(
                    checked = isChecked,
                    enabled = !isAlwaysAllowed,
                    onCheckedChange = { checked ->
                      selectedPackages =
                        if (checked) selectedPackages + appInfo.packageName
                        else selectedPackages - appInfo.packageName
                    },
                  )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              }
            }
          }
        }

        // Bottom Buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) {
            Text("Cancel")
          }
          Spacer(Modifier.size(8.dp))
          Button(
            onClick = {
              val resolvedName =
                name.trim().ifBlank { if (isBlocklistMode) "Blocklist" else "Allowlist" }
              onSave(resolvedName, isBlocklistMode, selectedPackages, setAsDefault)
            },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor =
                  if (isBlocklistMode) MaterialTheme.colorScheme.onError
                  else MaterialTheme.colorScheme.onSecondary,
              ),
            modifier = Modifier.testTag("list_editor_save_button"),
          ) {
            SingleLineFitText(if (initialList == null) "Create List" else "Save List")
          }
        }
      }
    }
  }
}

@Composable
fun AppListPickerDialog(
  title: String,
  appLists: List<AppListEntity>,
  defaultAppListId: Long?,
  selectedListId: Long?,
  allowUseDefaultOption: Boolean,
  allowedPackagesByScope: Map<String, Set<String>>,
  onSelectList: (Long?) -> Unit,
  onCreateNewList: () -> Unit,
  onEditList: ((AppListEntity) -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val defaultList = defaultAppListId?.let { id -> appLists.firstOrNull { it.id == id } }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FilledTonalButton(
          onClick = onCreateNewList,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("picker_create_new_list_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(6.dp))
          SingleLineFitText("Create New Allowlist / Blocklist")
        }

        if (allowUseDefaultOption && defaultList != null) {
          val isDefaultSelected = selectedListId == null
          val defaultColor =
            if (defaultList.isBlocklistMode) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.secondary
          Surface(
            onClick = { onSelectList(null) },
            shape = RoundedCornerShape(12.dp),
            color =
              if (isDefaultSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            border =
              BorderStroke(
                width = if (isDefaultSelected) 2.dp else 1.dp,
                color = if (isDefaultSelected) defaultColor else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier = Modifier.fillMaxWidth().testTag("picker_use_default_option"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Use Default List",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = "Currently: ${defaultList.name}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (isDefaultSelected) {
                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = defaultColor)
              }
            }
          }
        }

        if (appLists.isEmpty()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No lists created yet. Tap the button above to create your first allowlist or blocklist.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(14.dp),
            )
          }
        } else {
          LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
          ) {
            items(appLists, key = { it.id }) { list ->
              val isSelected = selectedListId == list.id
              val isDefault = defaultAppListId == list.id
              val outlineColor =
                if (list.isBlocklistMode) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.secondary
              val count =
                allowedPackagesByScope[AllowlistScope.listScopeKey(list.id)]?.size ?: 0

              Surface(
                onClick = { onSelectList(list.id) },
                shape = RoundedCornerShape(14.dp),
                color =
                  if (isSelected) {
                    if (list.isBlocklistMode) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                  } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                  },
                border =
                  BorderStroke(
                    width = if (isSelected) 2.dp else 1.25.dp,
                    color = outlineColor.copy(alpha = if (isSelected) 1f else 0.72f),
                  ),
                modifier = Modifier.fillMaxWidth().testTag("picker_list_item_${list.id}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector =
                      if (list.isBlocklistMode) Icons.Filled.Block else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = outlineColor,
                    modifier = Modifier.size(20.dp),
                  )
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = list.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                      )
                      if (isDefault) {
                        StatusPill(
                          text = "DEFAULT",
                          containerColor = MaterialTheme.colorScheme.primaryContainer,
                          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                      }
                    }
                    Text(
                      text =
                        if (list.isBlocklistMode) "Blocklist • $count blocked"
                        else "Allowlist • $count allowed",
                      style = MaterialTheme.typography.bodySmall,
                      color = outlineColor,
                    )
                  }
                  if (onEditList != null) {
                    IconButton(onClick = { onEditList(list) }) {
                      Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit ${list.name}",
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Filled.Check,
                      contentDescription = "Selected",
                      tint = outlineColor,
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Close")
      }
    },
  )
}

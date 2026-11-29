package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllowlistScope
import com.example.data.AppFilterMode
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.InstalledAppInfo
import com.example.domain.DrawerOrganizer
import com.example.domain.DrawerTopItem
import com.example.ui.VaultLockUiState
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawerOrganizerScreen(
  uiState: VaultLockUiState,
  onBack: () -> Unit,
  onOpenAllowlist: () -> Unit,
  onSetSortMode: (DrawerSortMode) -> Unit,
  onCreateFolder: (String) -> Unit,
  onRenameFolder: (Long, String) -> Unit,
  onSetFolderHidden: (Long, Boolean) -> Unit,
  onDeleteFolder: (Long) -> Unit,
  onMoveTopLevelItem: (List<String>, String, Int) -> Unit,
  onSetAppHidden: (String, Boolean) -> Unit,
  onSetAppFolder: (String, Long?) -> Unit,
  onMoveApp: (List<String>, String, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val sortMode = uiState.preferences.drawerSortMode
  val usesAnyBlocklist =
    if (uiState.appLists.isNotEmpty()) {
      uiState.appLists.any { it.isBlocklistMode }
    } else {
      uiState.preferences.lockNowFilterMode == AppFilterMode.BLOCKLIST ||
        uiState.schedules.any { it.isBlocklistMode }
    }

  val allowedPackages =
    remember(
      uiState.appLists,
      uiState.preferences.separateAllowlists,
      uiState.lockNowAllowedPackages,
      uiState.scheduledAllowedPackages,
      uiState.schedules,
      uiState.allowedPackagesByScope,
    ) {
      buildSet {
        if (uiState.appLists.isNotEmpty()) {
          uiState.appLists
            .filter { !it.isBlocklistMode }
            .forEach { list ->
              addAll(uiState.allowedPackagesByScope[AllowlistScope.listScopeKey(list.id)].orEmpty())
            }
        } else {
          addAll(uiState.lockNowAllowedPackages)
          if (uiState.preferences.separateAllowlists) {
            addAll(uiState.scheduledAllowedPackages)
          }
          uiState.schedules
            .filter { it.useCustomAllowlist && !it.isBlocklistMode }
            .forEach { sched ->
              addAll(uiState.allowedPackagesByScope[AllowlistScope.scheduleScopeKey(sched.id)].orEmpty())
            }
        }
      }
    }

  val eligibleApps =
    remember(uiState.installedApps, allowedPackages, usesAnyBlocklist) {
      if (usesAnyBlocklist) {
        uiState.installedApps.filter { !it.isSystemApp || allowedPackages.contains(it.packageName) }
      } else {
        uiState.installedApps.filter { allowedPackages.contains(it.packageName) }
      }
    }

  val organized =
    remember(eligibleApps, uiState.drawerAppConfigs, uiState.drawerFolders, sortMode) {
      DrawerOrganizer.organize(
        apps = eligibleApps,
        configs = uiState.drawerAppConfigs,
        folders = uiState.drawerFolders,
        sortMode = sortMode,
        includeEmptyFolders = true,
      )
    }

  var showCreateFolderDialog by remember { mutableStateOf(false) }
  var renamingFolder by remember { mutableStateOf<DrawerFolderEntity?>(null) }
  var deletingFolder by remember { mutableStateOf<DrawerFolderEntity?>(null) }
  var assigningApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Top Navigation Bar
      item(contentType = "top_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("drawer_organizer_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Drawer Layout",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Mix folders & apps in any order, hide folders or apps, and sort by usage.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // 1. Sort & Auto-Sort Card
      item(contentType = "sort_card") {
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
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = "Auto-sort by most used",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Automatically brings your most frequently opened drawer apps and folders to the top.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = sortMode == DrawerSortMode.MOST_USED,
                onCheckedChange = { enabled ->
                  onSetSortMode(if (enabled) DrawerSortMode.MOST_USED else DrawerSortMode.CUSTOM)
                },
                modifier = Modifier.testTag("organizer_auto_sort_switch"),
              )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "App Ordering Mode",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                DrawerSortMode.entries.forEach { mode ->
                  FilterChip(
                    selected = sortMode == mode,
                    onClick = { onSetSortMode(mode) },
                    label = { SingleLineFitText(text = mode.displayLabel) },
                    modifier = Modifier.testTag("sort_mode_chip_${mode.name.lowercase()}"),
                  )
                }
              }
              Text(
                text =
                  when (sortMode) {
                    DrawerSortMode.CUSTOM ->
                      "Use Up/Down arrows below to place folders above, between, or under apps."
                    DrawerSortMode.MOST_USED ->
                      "Apps and folders are ranked by how often you open them from the drawer."
                    DrawerSortMode.ALPHABETICAL ->
                      "Apps and folders are listed alphabetically."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // 2. Folders Management Card
      item(contentType = "folders_header") {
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.Folder,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Folders (${uiState.drawerFolders.size})",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              FilledTonalButton(
                onClick = { showCreateFolderDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("create_folder_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(4.dp))
                SingleLineFitText(text = "New Folder")
              }
            }

            if (uiState.drawerFolders.isEmpty()) {
              Text(
                text = "Create folders to group related apps inside your notification drawer.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                uiState.drawerFolders.forEach { folder ->
                  val count =
                    organized.folders.find { it.folder.id == folder.id }?.apps?.size
                      ?: organized.hiddenFolders.find { it.folder.id == folder.id }?.apps?.size
                      ?: 0
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          Text(
                            text = folder.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                          )
                          if (folder.isHidden) {
                            StatusPill(
                              text = "HIDDEN",
                              containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                              contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                          }
                        }
                        Text(
                          text = "$count ${if (count == 1) "app" else "apps"}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      IconButton(
                        onClick = { onSetFolderHidden(folder.id, !folder.isHidden) },
                        modifier = Modifier.testTag("hide_folder_${folder.id}"),
                      ) {
                        Icon(
                          imageVector =
                            if (folder.isHidden) Icons.Filled.Visibility
                            else Icons.Filled.VisibilityOff,
                          contentDescription =
                            if (folder.isHidden) "Unhide folder" else "Hide folder",
                          tint =
                            if (folder.isHidden) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      IconButton(onClick = { renamingFolder = folder }) {
                        Icon(
                          imageVector = Icons.Filled.Edit,
                          contentDescription = "Rename folder",
                        )
                      }
                      IconButton(onClick = { deletingFolder = folder }) {
                        Icon(
                          imageVector = Icons.Filled.Delete,
                          contentDescription = "Delete folder",
                          tint = MaterialTheme.colorScheme.error,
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

      if (eligibleApps.isEmpty()) {
        item(contentType = "empty_allowed_apps") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text("No drawer apps yet", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Add apps in your Lists tab first, then come back here to arrange folders, reorder items, or hide apps.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              OutlinedButton(onClick = onOpenAllowlist) {
                SingleLineFitText(text = "Go to Lists")
              }
            }
          }
        }
      } else {
        // 3. Unified Top-Level Drawer Order (Folders + Root Apps together!)
        item(key = "top_level_header", contentType = "section_header") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Top-Level Drawer Order",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              StatusPill(
                text = "${organized.visibleTopItems.size}",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            Text(
              text =
                "Move folders above, between, or under individual apps. Folders stay together as containers in the drawer.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (organized.visibleTopItems.isEmpty()) {
          item(key = "top_level_empty", contentType = "empty_section_hint") {
            Text(
              text = "No visible top-level folders or apps right now.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 4.dp),
            )
          }
        } else {
          val orderedTopKeys = organized.visibleTopItems.map { it.stableKey }
          itemsIndexed(
            items = organized.visibleTopItems,
            key = { _, item -> "top_${item.stableKey}" },
            contentType = { _, item ->
              if (item is DrawerTopItem.FolderItem) "top_folder_row" else "organizer_app_row"
            },
          ) { index, item ->
            when (item) {
              is DrawerTopItem.FolderItem -> {
                TopLevelFolderRow(
                  folder = item.section.folder,
                  appCount = item.section.apps.size,
                  canMoveUp = index > 0,
                  canMoveDown = index < organized.visibleTopItems.lastIndex,
                  onMoveUp = { onMoveTopLevelItem(orderedTopKeys, item.stableKey, -1) },
                  onMoveDown = { onMoveTopLevelItem(orderedTopKeys, item.stableKey, 1) },
                  onHide = { onSetFolderHidden(item.section.folder.id, true) },
                  modifier = Modifier.animateItem(),
                )
              }
              is DrawerTopItem.AppItem -> {
                OrganizerAppRow(
                  appInfo = item.app,
                  launchCount = item.config?.launchCount ?: 0,
                  canMoveUp = index > 0,
                  canMoveDown = index < organized.visibleTopItems.lastIndex,
                  isInFolder = false,
                  onMoveUp = { onMoveTopLevelItem(orderedTopKeys, item.stableKey, -1) },
                  onMoveDown = { onMoveTopLevelItem(orderedTopKeys, item.stableKey, 1) },
                  onAssignFolder = { assigningApp = item.app },
                  onHide = { onSetAppHidden(item.app.packageName, true) },
                  modifier = Modifier.animateItem(),
                )
              }
            }
          }
        }

        // 4. Apps Inside Each Folder (Visible & Hidden Folders)
        val allFolderSections = organized.folders + organized.hiddenFolders
        allFolderSections.forEach { section ->
          item(key = "folder_section_${section.folder.id}", contentType = "folder_section_header") {
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Folder,
                contentDescription = null,
                tint =
                  if (section.folder.isHidden) MaterialTheme.colorScheme.onSurfaceVariant
                  else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Inside \"${section.folder.name}\"",
                style = MaterialTheme.typography.titleMedium,
                color =
                  if (section.folder.isHidden) MaterialTheme.colorScheme.onSurfaceVariant
                  else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
              StatusPill(
                text = "${section.apps.size}",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              if (section.folder.isHidden) {
                StatusPill(
                  text = "HIDDEN",
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          if (section.apps.isEmpty()) {
            item(key = "folder_empty_${section.folder.id}", contentType = "empty_folder_hint") {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Empty folder — tap the folder icon on any app above to move it here.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(14.dp),
                )
              }
            }
          } else {
            val groupPackages = section.apps.map { it.packageName }
            itemsIndexed(
              items = section.apps,
              key = { _, appInfo -> "folder_${section.folder.id}_${appInfo.packageName}" },
              contentType = { _, _ -> "organizer_app_row" },
            ) { index, appInfo ->
              val config = uiState.drawerAppConfigs[appInfo.packageName]
              OrganizerAppRow(
                appInfo = appInfo,
                launchCount = config?.launchCount ?: 0,
                canMoveUp = index > 0,
                canMoveDown = index < section.apps.lastIndex,
                isInFolder = true,
                onMoveUp = { onMoveApp(groupPackages, appInfo.packageName, -1) },
                onMoveDown = { onMoveApp(groupPackages, appInfo.packageName, 1) },
                onAssignFolder = { assigningApp = appInfo },
                onHide = { onSetAppHidden(appInfo.packageName, true) },
                modifier = Modifier.animateItem(),
              )
            }
          }
        }

        // 5. Hidden Folders & Apps Section
        item(key = "hidden_apps_header", contentType = "section_header") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Hidden Folders & Apps",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              StatusPill(
                text = "${organized.totalHiddenEntryCount}",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text =
                "Hidden folders and apps remain tucked away under Hidden inside the notification drawer. Only this screen can unhide them.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (!organized.hasAnyHiddenContent) {
          item(key = "hidden_apps_empty", contentType = "empty_section_hint") {
            Text(
              text = "No hidden folders or apps. Tap the eye-off icon on any folder or app above to hide it.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 4.dp),
            )
          }
        } else {
          itemsIndexed(
            items = organized.hiddenFolders,
            key = { _, section -> "hidden_folder_${section.folder.id}" },
            contentType = { _, _ -> "hidden_folder_row" },
          ) { _, section ->
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier =
                Modifier.fillMaxWidth()
                  .animateItem()
                  .testTag("hidden_folder_row_${section.folder.id}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Folder,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(34.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = section.folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Hidden folder • ${section.apps.size} ${if (section.apps.size == 1) "app" else "apps"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                FilledTonalButton(
                  onClick = { onSetFolderHidden(section.folder.id, false) },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.testTag("unhide_folder_button_${section.folder.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.size(4.dp))
                  SingleLineFitText(text = "Unhide")
                }
              }
            }
          }

          itemsIndexed(
            items = organized.hiddenApps,
            key = { _, appInfo -> "hidden_${appInfo.packageName}" },
            contentType = { _, _ -> "hidden_app_row" },
          ) { _, appInfo ->
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier =
                Modifier.fillMaxWidth()
                  .animateItem()
                  .testTag("hidden_app_row_${appInfo.packageName}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                AppIconThumbnail(
                  packageName = appInfo.packageName,
                  contentDescription = appInfo.label,
                  size = 38.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = appInfo.label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Hidden app",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                FilledTonalButton(
                  onClick = { onSetAppHidden(appInfo.packageName, false) },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.testTag("unhide_row_button_${appInfo.packageName}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.size(4.dp))
                  SingleLineFitText(text = "Unhide")
                }
              }
            }
          }
        }
      }

      item(contentType = "bottom_spacer") { Spacer(Modifier.height(20.dp)) }
    }
  }

  if (showCreateFolderDialog) {
    FolderNameDialog(
      title = "New Folder",
      initialName = "",
      confirmLabel = "Create",
      onDismiss = { showCreateFolderDialog = false },
      onConfirm = { name ->
        onCreateFolder(name)
        showCreateFolderDialog = false
      },
    )
  }

  val folderToRename = renamingFolder
  if (folderToRename != null) {
    FolderNameDialog(
      title = "Rename Folder",
      initialName = folderToRename.name,
      confirmLabel = "Save",
      onDismiss = { renamingFolder = null },
      onConfirm = { newName ->
        onRenameFolder(folderToRename.id, newName)
        renamingFolder = null
      },
    )
  }

  val folderToDelete = deletingFolder
  if (folderToDelete != null) {
    AlertDialog(
      onDismissRequest = { deletingFolder = null },
      title = { Text("Delete \"${folderToDelete.name}\"?") },
      text = {
        Text(
          "The folder will be removed and any apps inside it will return to the main drawer list."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteFolder(folderToDelete.id)
            deletingFolder = null
          }
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingFolder = null }) { Text("Cancel") }
      },
    )
  }

  val targetApp = assigningApp
  if (targetApp != null) {
    val currentFolderId = uiState.drawerAppConfigs[targetApp.packageName]?.folderId
    AssignFolderDialog(
      appInfo = targetApp,
      folders = uiState.drawerFolders,
      currentFolderId = currentFolderId,
      onDismiss = { assigningApp = null },
      onSelectFolder = { folderId ->
        onSetAppFolder(targetApp.packageName, folderId)
        assigningApp = null
      },
      onCreateNewFolder = {
        assigningApp = null
        showCreateFolderDialog = true
      },
    )
  }
}

@Composable
private fun TopLevelFolderRow(
  folder: DrawerFolderEntity,
  appCount: Int,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onHide: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = modifier.fillMaxWidth().testTag("top_folder_row_${folder.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Folder,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(34.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = folder.name,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Folder • $appCount ${if (appCount == 1) "app" else "apps"}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      IconButton(
        onClick = onMoveUp,
        enabled = canMoveUp,
        modifier = Modifier.testTag("top_folder_up_${folder.id}"),
      ) {
        Icon(imageVector = Icons.Filled.ArrowUpward, contentDescription = "Move folder up")
      }
      IconButton(
        onClick = onMoveDown,
        enabled = canMoveDown,
        modifier = Modifier.testTag("top_folder_down_${folder.id}"),
      ) {
        Icon(imageVector = Icons.Filled.ArrowDownward, contentDescription = "Move folder down")
      }
      IconButton(
        onClick = onHide,
        modifier = Modifier.testTag("top_folder_hide_${folder.id}"),
      ) {
        Icon(imageVector = Icons.Filled.VisibilityOff, contentDescription = "Hide folder in drawer")
      }
    }
  }
}

@Composable
private fun OrganizerAppRow(
  appInfo: InstalledAppInfo,
  launchCount: Int,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  isInFolder: Boolean,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onAssignFolder: () -> Unit,
  onHide: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("organizer_app_row_${appInfo.packageName}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AppIconThumbnail(
        packageName = appInfo.packageName,
        contentDescription = appInfo.label,
        size = 38.dp,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = appInfo.label,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = if (launchCount > 0) "Opened $launchCount× from drawer" else "Never opened yet",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      IconButton(
        onClick = onMoveUp,
        enabled = canMoveUp,
        modifier = Modifier.testTag("move_up_${appInfo.packageName}"),
      ) {
        Icon(imageVector = Icons.Filled.ArrowUpward, contentDescription = "Move up")
      }
      IconButton(
        onClick = onMoveDown,
        enabled = canMoveDown,
        modifier = Modifier.testTag("move_down_${appInfo.packageName}"),
      ) {
        Icon(imageVector = Icons.Filled.ArrowDownward, contentDescription = "Move down")
      }
      IconButton(
        onClick = onAssignFolder,
        modifier = Modifier.testTag("assign_folder_${appInfo.packageName}"),
      ) {
        Icon(
          imageVector =
            if (isInFolder) Icons.AutoMirrored.Filled.DriveFileMove
            else Icons.Filled.CreateNewFolder,
          contentDescription = "Assign folder",
        )
      }
      IconButton(
        onClick = onHide,
        modifier = Modifier.testTag("hide_app_${appInfo.packageName}"),
      ) {
        Icon(
          imageVector = Icons.Filled.VisibilityOff,
          contentDescription = "Hide app in drawer",
        )
      }
    }
  }
}

@Composable
private fun FolderNameDialog(
  title: String,
  initialName: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var name by remember(initialName) { mutableStateOf(initialName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Folder name") },
        placeholder = { Text("e.g. Utilities, Work, Transit") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("folder_name_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(name) },
        enabled = name.trim().isNotEmpty(),
        modifier = Modifier.testTag("folder_name_save_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun AssignFolderDialog(
  appInfo: InstalledAppInfo,
  folders: List<DrawerFolderEntity>,
  currentFolderId: Long?,
  onDismiss: () -> Unit,
  onSelectFolder: (Long?) -> Unit,
  onCreateNewFolder: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Move ${appInfo.label}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Choose where this app appears in the notification drawer:",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
          onClick = { onSelectFolder(null) },
          shape = RoundedCornerShape(12.dp),
          color =
            if (currentFolderId == null) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Filled.FolderOff, contentDescription = null)
            Text("Main Drawer (No Folder)", modifier = Modifier.weight(1f))
            if (currentFolderId == null) {
              Icon(Icons.Filled.Check, contentDescription = "Selected")
            }
          }
        }

        folders.forEach { folder ->
          val selected = currentFolderId == folder.id
          Surface(
            onClick = { onSelectFolder(folder.id) },
            shape = RoundedCornerShape(12.dp),
            color =
              if (selected) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Filled.Folder, contentDescription = null)
              Text(
                text = if (folder.isHidden) "${folder.name} (Hidden)" else folder.name,
                modifier = Modifier.weight(1f),
              )
              if (selected) {
                Icon(Icons.Filled.Check, contentDescription = "Selected")
              }
            }
          }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        TextButton(
          onClick = onCreateNewFolder,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(6.dp))
          SingleLineFitText(text = "Create New Folder")
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

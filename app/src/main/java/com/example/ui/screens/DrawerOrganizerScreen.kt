package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.OpenInNew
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllowlistScope
import com.example.data.AppListEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.InstalledAppInfo
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.DrawerOrganizer
import com.example.domain.DrawerTopItem
import com.example.domain.RequiredPasswordKind
import com.example.ui.VaultLockUiState
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.AppListEditorDialog
import com.example.ui.components.BackToTopButton
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.drawer.AllowedLauncherActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawerOrganizerScreen(
  uiState: VaultLockUiState,
  onBack: () -> Unit,
  onOpenAllowlist: () -> Unit,
  onSetListSortMode: (Long, DrawerSortMode) -> Unit,
  onCreateFolder: (Long, String) -> Unit,
  onRenameFolder: (Long, String) -> Unit,
  onSetFolderHidden: (Long, Boolean) -> Unit,
  onDeleteFolder: (Long) -> Unit,
  onMoveTopLevelItem: (Long, List<String>, String, Int) -> Unit,
  onSetAppHidden: (Long, String, Boolean) -> Unit,
  onSetAppFolder: (Long, String, Long?) -> Unit,
  onMoveApp: (Long, List<String>, String, Int) -> Unit,
  onVerifyAndUpdateAppList: (
    Long,
    String,
    Boolean,
    Set<String>,
    Boolean?,
    String?,
    (String?) -> Unit,
  ) -> Unit = { _, _, _, _, _, _, cb -> cb(null) },
  initialListId: Long? = null,
  scrollTo: String? = null,
  onNotifySettingsSaved: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val allowlists = remember(uiState.appLists) { uiState.appLists.filter { !it.isBlocklistMode } }
  val blocklistsCount = remember(uiState.appLists) { uiState.appLists.count { it.isBlocklistMode } }
  var selectedListId by rememberSaveable(initialListId) {
    mutableStateOf(initialListId?.takeIf { it > 0L })
  }
  val selectedList =
    remember(allowlists, selectedListId) {
      selectedListId?.let { id -> allowlists.firstOrNull { it.id == id } }
    }
  var modifiedSettings by remember { mutableStateOf(false) }
  var profilesExpanded by remember { mutableStateOf(scrollTo == "drawer_profiles") }
  var highlightedKey by remember(scrollTo) { mutableStateOf(scrollTo) }

  LaunchedEffect(scrollTo) {
    if (scrollTo != null) {
      if (scrollTo == "drawer_profiles") {
        profilesExpanded = true
      }
      delay(1600)
      highlightedKey = null
    }
  }

  val handleScreenExit: () -> Unit = {
    if (modifiedSettings) {
      modifiedSettings = false
      onNotifySettingsSaved()
    }
    onBack()
  }

  fun launchDrawerPreview(listId: Long?) {
    val intent =
      Intent(context, AllowedLauncherActivity::class.java).apply {
        if (listId != null && listId > 0L) {
          putExtra(AllowedLauncherActivity.EXTRA_PREVIEW_LIST_ID, listId)
          putExtra(AllowedLauncherActivity.EXTRA_PREVIEW_FORCE, true)
        }
      }
    context.startActivity(intent)
  }

  BackHandler {
    if (selectedList != null && initialListId == null) {
      selectedListId = null
    } else {
      handleScreenExit()
    }
  }

  if (selectedList == null) {
    val defaultPreviewListId =
      uiState.lockNowAppList?.takeIf { !it.isBlocklistMode }?.id
        ?: uiState.defaultAppList?.takeIf { !it.isBlocklistMode }?.id
        ?: allowlists.firstOrNull()?.id
        ?: uiState.lockNowAppList?.id

    val profilesListState = rememberLazyListState()
    val profilesScope = rememberCoroutineScope()
    val showProfilesBackToTop by remember(allowlists.size) {
      derivedStateOf {
        allowlists.size >= 5 && profilesListState.firstVisibleItemIndex >= 2
      }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        state = profilesListState,
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(contentType = "top_bar") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(
              onClick = handleScreenExit,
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
                text = "Each allowlist keeps its own folders, ordering, and hidden apps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        item(contentType = "preview_button") {
          FilledTonalButton(
            onClick = { launchDrawerPreview(defaultPreviewListId) },
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.fillMaxWidth().height(48.dp).testTag("drawer_organizer_preview_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Visibility,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(8.dp))
            SingleLineFitText(text = "Preview Drawer")
          }
        }

        if (allowlists.isEmpty()) {
          item(contentType = "empty_allowlists") {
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
                Text("No allowlist profiles yet", style = MaterialTheme.typography.titleMedium)
                Text(
                  text =
                    "Create an Allowlist in the Lists tab to customize its own drawer folders, app order, and hidden apps.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                  onClick = onOpenAllowlist,
                  modifier = Modifier.testTag("drawer_profiles_go_to_lists"),
                ) {
                  SingleLineFitText(text = "Go to Lists")
                }
              }
            }
          }
        } else {
          item(contentType = "profiles_header") {
            val profilesHighlightColor by
              animateColorAsState(
                targetValue =
                  if (highlightedKey == "drawer_profiles") MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceContainer,
                animationSpec = tween(250),
                label = "drawer_profiles_highlight",
              )
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = profilesHighlightColor,
              border =
                BorderStroke(
                  width = if (highlightedKey == "drawer_profiles") 1.5.dp else 1.dp,
                  color =
                    if (highlightedKey == "drawer_profiles") MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                ),
              modifier =
                Modifier.fillMaxWidth()
                  .clip(MaterialTheme.shapes.medium)
                  .clickable { profilesExpanded = !profilesExpanded }
                  .testTag("drawer_profiles_collapse_header"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = "Allowlist Layout Profiles",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.SemiBold,
                    )
                    StatusPill(
                      text = "${allowlists.size}",
                      containerColor = MaterialTheme.colorScheme.primaryContainer,
                      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                  Text(
                    text =
                      if (profilesExpanded) "Tap an allowlist below to edit its drawer layout."
                      else "${allowlists.size} allowlist ${if (allowlists.size == 1) "profile" else "profiles"} • Tap to expand",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                val profilesIconRotation by
                  animateFloatAsState(
                    targetValue = if (profilesExpanded) 180f else 0f,
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    label = "drawer_profiles_icon_rotation",
                  )
                Icon(
                  imageVector = Icons.Filled.ExpandMore,
                  contentDescription =
                    if (profilesExpanded) "Minimize allowlist profiles" else "Expand allowlist profiles",
                  modifier = Modifier.rotate(profilesIconRotation),
                )
              }
            }
          }

          if (profilesExpanded) {
            items(
              items = allowlists,
              key = { "profile_${it.id}" },
              contentType = { "drawer_profile_card" },
            ) { list ->
              val pkgCount =
                uiState.allowedPackagesByScope[AllowlistScope.listScopeKey(list.id)].orEmpty().size
              val profileFolders = uiState.drawerFoldersByListId[list.id].orEmpty()
              val profileConfigs = uiState.drawerAppConfigsByListId[list.id].orEmpty()
              val hiddenCount =
                profileFolders.count { it.isHidden } + profileConfigs.values.count { it.isHidden }
              val isDefault = uiState.preferences.defaultAppListId == list.id
              val isLockNow = uiState.lockNowAppList?.id == list.id

              AllowlistLayoutProfileCard(
                appList = list,
                appCount = pkgCount,
                folderCount = profileFolders.size,
                hiddenCount = hiddenCount,
                isDefault = isDefault,
                isLockNowSelected = isLockNow,
                onSelectProfile = { selectedListId = list.id },
                onPreviewProfile = { launchDrawerPreview(list.id) },
              )
            }
          }
        }

        if (blocklistsCount > 0) {
          item(contentType = "blocklist_note") {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  "Blocklists let you open apps directly from your phone's home screen, so custom drawer layouts apply to allowlists.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        }

        item(contentType = "bottom_spacer") { Spacer(Modifier.height(20.dp)) }
      }

      BackToTopButton(
        visible = showProfilesBackToTop,
        onClick = { profilesScope.launch { profilesListState.animateScrollToItem(0) } },
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
      )
    }
    return
  }

  val activeListId = selectedList.id
  val sortMode = selectedList.resolvedDrawerSortMode()
  val profileFolders = uiState.drawerFoldersByListId[activeListId].orEmpty()
  val profileConfigs = uiState.drawerAppConfigsByListId[activeListId].orEmpty()

  val allowedPackages =
    remember(uiState.allowedPackagesByScope, activeListId) {
      uiState.allowedPackagesByScope[AllowlistScope.listScopeKey(activeListId)].orEmpty()
    }

  val eligibleApps =
    remember(uiState.installedApps, allowedPackages) {
      uiState.installedApps.filter { allowedPackages.contains(it.packageName) }
    }

  val organized =
    remember(eligibleApps, profileConfigs, profileFolders, sortMode) {
      DrawerOrganizer.organize(
        apps = eligibleApps,
        configs = profileConfigs,
        folders = profileFolders,
        sortMode = sortMode,
        includeEmptyFolders = true,
      )
    }

  var showCreateFolderDialog by remember { mutableStateOf(false) }
  var renamingFolder by remember { mutableStateOf<DrawerFolderEntity?>(null) }
  var deletingFolder by remember { mutableStateOf<DrawerFolderEntity?>(null) }
  var assigningApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
  var showEditListAppsDialog by remember { mutableStateOf(false) }
  var pendingPasswordListSave by remember { mutableStateOf<ListUpdatePayload?>(null) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  var sortSectionExpanded by remember(activeListId) { mutableStateOf(false) }
  var foldersSectionExpanded by remember(activeListId) { mutableStateOf(false) }
  var topLevelSectionExpanded by remember(activeListId) { mutableStateOf(false) }
  var hiddenSectionExpanded by remember(activeListId) { mutableStateOf(false) }
  var expandedFolderIds by remember(activeListId) { mutableStateOf(emptySet<Long>()) }

  val organizerListState = rememberLazyListState()
  val organizerScope = rememberCoroutineScope()
  val showOrganizerBackToTop by remember {
    derivedStateOf {
      organizerListState.firstVisibleItemIndex >= 3 ||
        (organizerListState.firstVisibleItemIndex >= 2 &&
          organizerListState.firstVisibleItemScrollOffset > 180)
    }
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      state = organizerListState,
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
            onClick = {
              if (initialListId != null) {
                handleScreenExit()
              } else {
                selectedListId = null
              }
            },
            modifier = Modifier.testTag("drawer_organizer_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = selectedList.name,
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                "${eligibleApps.size} allowed ${if (eligibleApps.size == 1) "app" else "apps"} • Custom drawer layout profile",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Preview & In-Place Add/Remove Apps Buttons
      item(contentType = "profile_preview_button") {
        AdaptiveButtonRow(
          first = { btnMod ->
            FilledTonalButton(
              onClick = { launchDrawerPreview(activeListId) },
              shape = RoundedCornerShape(14.dp),
              modifier = btnMod.height(48.dp).testTag("drawer_preview_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Visibility,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.size(6.dp))
              SingleLineFitText(text = "Preview Drawer")
            }
          },
          second = { btnMod ->
            OutlinedButton(
              onClick = { showEditListAppsDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = btnMod.height(48.dp).testTag("drawer_organizer_edit_apps_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Apps,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.size(6.dp))
              SingleLineFitText(text = "Add / Remove Apps")
            }
          },
        )
      }

      // 1. Sort & Auto-Sort Card (Collapsible)
      item(contentType = "sort_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          val sortIconRotation by
            animateFloatAsState(
              targetValue = if (sortSectionExpanded) 180f else 0f,
              animationSpec = tween(240, easing = FastOutSlowInEasing),
              label = "organizer_sort_chevron",
            )
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { sortSectionExpanded = !sortSectionExpanded }
                  .padding(vertical = 4.dp)
                  .testTag("organizer_sort_section_toggle"),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "App Ordering Mode",
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${sortMode.displayLabel} • Custom, most used, or A–Z",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription =
                  if (sortSectionExpanded) "Minimize ordering options" else "Expand ordering options",
                modifier = Modifier.rotate(sortIconRotation),
              )
            }

            AnimatedVisibility(
              visible = sortSectionExpanded,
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
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                  Text(
                    text = "Auto-sort by most used",
                    style = MaterialTheme.typography.titleSmall,
                  )
                  Text(
                    text = "Automatically brings your most frequently opened drawer apps and folders to the top for this list.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = sortMode == DrawerSortMode.MOST_USED,
                  onCheckedChange = { enabled ->
                    modifiedSettings = true
                    onSetListSortMode(
                      activeListId,
                      if (enabled) DrawerSortMode.MOST_USED else DrawerSortMode.CUSTOM,
                    )
                  },
                  modifier = Modifier.testTag("organizer_auto_sort_switch"),
                )
              }

              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  DrawerSortMode.entries.forEach { mode ->
                    FilterChip(
                      selected = sortMode == mode,
                      onClick = {
                        modifiedSettings = true
                        onSetListSortMode(activeListId, mode)
                      },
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
        }
      }

      // 2. Folders Management Card (Collapsible)
      item(contentType = "folders_header") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          val foldersIconRotation by
            animateFloatAsState(
              targetValue = if (foldersSectionExpanded) 180f else 0f,
              animationSpec = tween(240, easing = FastOutSlowInEasing),
              label = "organizer_folders_chevron",
            )
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier =
                  Modifier.weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { foldersSectionExpanded = !foldersSectionExpanded }
                    .padding(vertical = 6.dp)
                    .testTag("organizer_folders_section_toggle"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Folder,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Folders (${profileFolders.size})",
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                  imageVector = Icons.Filled.ExpandMore,
                  contentDescription =
                    if (foldersSectionExpanded) "Minimize folders" else "Expand folders",
                  modifier = Modifier.rotate(foldersIconRotation),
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

            AnimatedVisibility(
              visible = foldersSectionExpanded,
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
              Box(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
              if (profileFolders.isEmpty()) {
                Text(
                  text = "Create folders to group related apps inside \"${selectedList.name}\".",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  profileFolders.forEach { folder ->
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
                          onClick = {
                            modifiedSettings = true
                            onSetFolderHidden(folder.id, !folder.isHidden)
                          },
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
              Text("No apps in \"${selectedList.name}\" yet", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Add apps right here to arrange folders, reorder items, or hide infrequent apps.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(onClick = { showEditListAppsDialog = true }) {
                Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                SingleLineFitText(text = "Add / Remove Apps")
              }
            }
          }
        }
      } else {
        // 3. Unified Top-Level Drawer Order (Collapsible)
        item(key = "top_level_header", contentType = "section_header") {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier =
              Modifier.fillMaxWidth()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { topLevelSectionExpanded = !topLevelSectionExpanded }
                .testTag("organizer_top_level_section_toggle"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                  text = "Move folders above, between, or under individual apps.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              val topLevelIconRotation by
                animateFloatAsState(
                  targetValue = if (topLevelSectionExpanded) 180f else 0f,
                  animationSpec = tween(240, easing = FastOutSlowInEasing),
                  label = "organizer_top_level_icon_rotation",
                )
              Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription =
                  if (topLevelSectionExpanded) "Minimize top-level order" else "Expand top-level order",
                modifier = Modifier.rotate(topLevelIconRotation),
              )
            }
          }
        }

        if (topLevelSectionExpanded) {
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
                    onMoveUp = {
                      modifiedSettings = true
                      onMoveTopLevelItem(activeListId, orderedTopKeys, item.stableKey, -1)
                    },
                    onMoveDown = {
                      modifiedSettings = true
                      onMoveTopLevelItem(activeListId, orderedTopKeys, item.stableKey, 1)
                    },
                    onHide = {
                      modifiedSettings = true
                      onSetFolderHidden(item.section.folder.id, true)
                    },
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
                    onMoveUp = {
                      modifiedSettings = true
                      onMoveTopLevelItem(activeListId, orderedTopKeys, item.stableKey, -1)
                    },
                    onMoveDown = {
                      modifiedSettings = true
                      onMoveTopLevelItem(activeListId, orderedTopKeys, item.stableKey, 1)
                    },
                    onAssignFolder = { assigningApp = item.app },
                    onHide = {
                      modifiedSettings = true
                      onSetAppHidden(activeListId, item.app.packageName, true)
                    },
                    modifier = Modifier.animateItem(),
                  )
                }
              }
            }
          }
        }

        // 4. Apps Inside Each Folder (Collapsible per folder)
        val allFolderSections = organized.folders + organized.hiddenFolders
        allFolderSections.forEach { section ->
          val isFolderExpanded = expandedFolderIds.contains(section.folder.id)
          item(key = "folder_section_${section.folder.id}", contentType = "folder_section_header") {
            val folderChevronRotation by
              animateFloatAsState(
                targetValue = if (isFolderExpanded) 180f else 0f,
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                label = "organizer_folder_chevron_${section.folder.id}",
              )
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier =
                Modifier.fillMaxWidth()
                  .padding(top = 4.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    expandedFolderIds =
                      if (isFolderExpanded) expandedFolderIds - section.folder.id
                      else expandedFolderIds + section.folder.id
                  }
                  .testTag("organizer_folder_section_toggle_${section.folder.id}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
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
                  modifier = Modifier.weight(1f),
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
                Icon(
                  imageVector = Icons.Filled.ExpandMore,
                  contentDescription =
                    if (isFolderExpanded) "Minimize ${section.folder.name}"
                    else "Expand ${section.folder.name}",
                  modifier = Modifier.rotate(folderChevronRotation),
                )
              }
            }
          }

          if (isFolderExpanded) {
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
                val config = profileConfigs[appInfo.packageName]
                OrganizerAppRow(
                  appInfo = appInfo,
                  launchCount = config?.launchCount ?: 0,
                  canMoveUp = index > 0,
                  canMoveDown = index < section.apps.lastIndex,
                  isInFolder = true,
                  onMoveUp = {
                    modifiedSettings = true
                    onMoveApp(activeListId, groupPackages, appInfo.packageName, -1)
                  },
                  onMoveDown = {
                    modifiedSettings = true
                    onMoveApp(activeListId, groupPackages, appInfo.packageName, 1)
                  },
                  onAssignFolder = { assigningApp = appInfo },
                  onHide = {
                    modifiedSettings = true
                    onSetAppHidden(activeListId, appInfo.packageName, true)
                  },
                  modifier = Modifier.animateItem(),
                )
              }
            }
          }
        }

        // 5. Hidden Folders & Apps Section (Collapsible)
        item(key = "hidden_apps_header", contentType = "section_header") {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier =
              Modifier.fillMaxWidth()
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { hiddenSectionExpanded = !hiddenSectionExpanded }
                .testTag("organizer_hidden_section_toggle"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                  text = "Hidden items remain tucked away inside the drawer.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              val hiddenIconRotation by
                animateFloatAsState(
                  targetValue = if (hiddenSectionExpanded) 180f else 0f,
                  animationSpec = tween(240, easing = FastOutSlowInEasing),
                  label = "organizer_hidden_chevron",
                )
              Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription =
                  if (hiddenSectionExpanded) "Minimize hidden items" else "Expand hidden items",
                modifier = Modifier.rotate(hiddenIconRotation),
              )
            }
          }
        }

        if (hiddenSectionExpanded) {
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
                    onClick = {
                      modifiedSettings = true
                      onSetFolderHidden(section.folder.id, false)
                    },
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
                    onClick = {
                      modifiedSettings = true
                      onSetAppHidden(activeListId, appInfo.packageName, false)
                    },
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
      }

      item(contentType = "bottom_spacer") { Spacer(Modifier.height(20.dp)) }
    }

    BackToTopButton(
      visible = showOrganizerBackToTop,
      onClick = { organizerScope.launch { organizerListState.animateScrollToItem(0) } },
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
    )
  }

  if (showCreateFolderDialog) {
    FolderNameDialog(
      title = "New Folder",
      initialName = "",
      confirmLabel = "Create",
      onDismiss = { showCreateFolderDialog = false },
      onConfirm = { name ->
        modifiedSettings = true
        onCreateFolder(activeListId, name)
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
        modifiedSettings = true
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
            modifiedSettings = true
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
    val currentFolderId = profileConfigs[targetApp.packageName]?.folderId
    AssignFolderDialog(
      appInfo = targetApp,
      folders = profileFolders,
      currentFolderId = currentFolderId,
      onDismiss = { assigningApp = null },
      onSelectFolder = { folderId ->
        modifiedSettings = true
        onSetAppFolder(activeListId, targetApp.packageName, folderId)
        assigningApp = null
      },
      onCreateNewFolder = {
        assigningApp = null
        showCreateFolderDialog = true
      },
    )
  }

  if (showEditListAppsDialog) {
    val listKind =
      AccountabilityLockPolicy.requiredPasswordForAppListMutation(
        prefs = uiState.preferences,
        listId = selectedList.id,
        schedules = uiState.schedules,
        activeState = uiState.activeLockState,
        activeScheduleIds = uiState.activeScheduleIds,
      )
    val isProtectedBySchedule =
      AccountabilityLockPolicy.isAppListProtectedBySchedule(
        prefs = uiState.preferences,
        listId = selectedList.id,
        schedules = uiState.schedules,
      )
    AppListEditorDialog(
      initialList = selectedList,
      initialPackages = allowedPackages,
      isInitiallyDefault = uiState.defaultAppList?.id == selectedList.id,
      isFirstListEver = false,
      installedApps = uiState.installedApps,
      alwaysAllowedPackages = uiState.alwaysAllowedPackages,
      guardAndroidSettings = uiState.preferences.guardAndroidSettings,
      requiresPasswordToSave = listKind != RequiredPasswordKind.NONE,
      usageMillisByPackage = uiState.appUsageMillisByPackage,
      drawerAppConfigs = uiState.drawerAppConfigs,
      hasUsageAccess = uiState.systemStatus.isUsageAccessGranted,
      onDismiss = { showEditListAppsDialog = false },
      onSave = { name, isBlocklistMode, packages, setAsDefault ->
        showEditListAppsDialog = false
        val defaultChangeKind =
          if (setAsDefault != (uiState.defaultAppList?.id == selectedList.id)) {
            AccountabilityLockPolicy.requiredPasswordForSetDefaultAppList(
              prefs = uiState.preferences,
              schedules = uiState.schedules,
              activeState = uiState.activeLockState,
              activeScheduleIds = uiState.activeScheduleIds,
            )
          } else {
            RequiredPasswordKind.NONE
          }
        val effectiveKind =
          when {
            listKind == RequiredPasswordKind.ACCOUNTABILITY ||
              defaultChangeKind == RequiredPasswordKind.ACCOUNTABILITY ->
              RequiredPasswordKind.ACCOUNTABILITY
            listKind == RequiredPasswordKind.DEACTIVATION ||
              defaultChangeKind == RequiredPasswordKind.DEACTIVATION ->
              RequiredPasswordKind.DEACTIVATION
            else -> RequiredPasswordKind.NONE
          }
        if (effectiveKind != RequiredPasswordKind.NONE) {
          passwordError = null
          pendingPasswordListSave =
            ListUpdatePayload(
              listId = selectedList.id,
              name = name,
              isBlocklistMode = isBlocklistMode,
              packages = packages,
              setAsDefault = setAsDefault,
              isAccountability = effectiveKind == RequiredPasswordKind.ACCOUNTABILITY,
              protectedBySchedule =
                isProtectedBySchedule ||
                  defaultChangeKind == RequiredPasswordKind.ACCOUNTABILITY,
            )
        } else {
          modifiedSettings = true
          onVerifyAndUpdateAppList(
            selectedList.id,
            name,
            isBlocklistMode,
            packages,
            setAsDefault,
            null,
          ) {}
        }
      },
    )
  }

  val passwordPayload = pendingPasswordListSave
  if (passwordPayload != null) {
    val isAcc = passwordPayload.isAccountability
    val pwdPhrase = if (isAcc) "Accountability Password" else "deactivation password"
    VerifyPasswordDialog(
      title = if (passwordPayload.protectedBySchedule) "Modify Protected List" else "Modify Active List",
      subtitle =
        if (passwordPayload.protectedBySchedule) {
          "\"${passwordPayload.name}\" is used by an enabled Accountability Lock schedule. Enter your Accountability Password to save changes."
        } else {
          "\"${passwordPayload.name}\" is currently enforcing an active lock. Enter your $pwdPhrase to save changes."
        },
      confirmLabel = "Save List",
      isDestructive = true,
      isAccountabilityPassword = isAcc,
      errorMessage = passwordError,
      isVerifying = isVerifying,
      onDismiss = {
        pendingPasswordListSave = null
        passwordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        onVerifyAndUpdateAppList(
          passwordPayload.listId,
          passwordPayload.name,
          passwordPayload.isBlocklistMode,
          passwordPayload.packages,
          passwordPayload.setAsDefault,
          candidate,
        ) { error ->
          isVerifying = false
          if (error == null) {
            modifiedSettings = true
            pendingPasswordListSave = null
            passwordError = null
          } else {
            passwordError = error
          }
        }
      },
    )
  }
}

private data class ListUpdatePayload(
  val listId: Long,
  val name: String,
  val isBlocklistMode: Boolean,
  val packages: Set<String>,
  val setAsDefault: Boolean,
  val isAccountability: Boolean = false,
  val protectedBySchedule: Boolean = false,
)

@Composable
private fun AllowlistLayoutProfileCard(
  appList: AppListEntity,
  appCount: Int,
  folderCount: Int,
  hiddenCount: Int,
  isDefault: Boolean,
  isLockNowSelected: Boolean,
  onSelectProfile: () -> Unit,
  onPreviewProfile: () -> Unit,
) {
  val accentColor = MaterialTheme.colorScheme.primary
  Surface(
    onClick = onSelectProfile,
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border =
      BorderStroke(
        width = if (isDefault || isLockNowSelected) 1.5.dp else 1.dp,
        color =
          if (isDefault || isLockNowSelected) accentColor.copy(alpha = 0.7f)
          else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = Modifier.fillMaxWidth().testTag("drawer_profile_card_${appList.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.CheckCircle,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(28.dp),
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = appList.name,
            style = MaterialTheme.typography.titleMedium,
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
          if (isLockNowSelected && !isDefault) {
            StatusPill(
              text = "LOCK NOW",
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
        Text(
          text =
            "$appCount ${if (appCount == 1) "app" else "apps"} • $folderCount ${if (folderCount == 1) "folder" else "folders"} • $hiddenCount hidden • ${appList.resolvedDrawerSortMode().displayLabel}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = onPreviewProfile,
        modifier = Modifier.testTag("drawer_profile_preview_${appList.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.OpenInNew,
          contentDescription = "Preview ${appList.name} drawer",
          tint = accentColor,
        )
      }
      Icon(
        imageVector = Icons.Filled.ChevronRight,
        contentDescription = "Edit ${appList.name} layout",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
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

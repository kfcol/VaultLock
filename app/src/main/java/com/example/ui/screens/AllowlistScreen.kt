package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllowlistScope
import com.example.data.AppListEntity
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.RequiredPasswordKind
import com.example.ui.VaultLockUiState
import com.example.ui.components.AppListEditorDialog
import com.example.ui.components.BackToTopButton
import com.example.ui.components.ListTypesHelpDialog
import com.example.ui.components.ListTypesHelpIconButton
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import kotlinx.coroutines.launch

private sealed interface ListsPasswordGate {
  val isAccountability: Boolean

  data class UpdateList(
    val listId: Long,
    val name: String,
    val isBlocklistMode: Boolean,
    val packages: Set<String>,
    val setAsDefault: Boolean,
    override val isAccountability: Boolean,
    val protectedBySchedule: Boolean,
  ) : ListsPasswordGate

  data class DeleteList(
    val list: AppListEntity,
    override val isAccountability: Boolean,
    val protectedBySchedule: Boolean,
  ) : ListsPasswordGate

  data class SetDefaultList(
    val listId: Long?,
    val listName: String?,
    override val isAccountability: Boolean,
  ) : ListsPasswordGate
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllowlistScreen(
  uiState: VaultLockUiState,
  onCreateList: (
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean,
    onCreated: (Long) -> Unit,
  ) -> Unit,
  onVerifyAndUpdateList: (
    listId: Long,
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean?,
    password: String?,
    onResult: (String?) -> Unit,
  ) -> Unit,
  onVerifyAndDeleteList: (listId: Long, password: String?, onResult: (String?) -> Unit) -> Unit,
  onSetDefaultList: (Long?) -> Unit,
  onVerifyAndSetDefaultList: (Long?, String?, (String?) -> Unit) -> Unit = { id, _, cb ->
    onSetDefaultList(id)
    cb(null)
  },
  onOpenDrawerOrganizer: (Long) -> Unit = {},
  scrollResetToken: Int = 0,
  modifier: Modifier = Modifier,
) {
  var showCreateDialog by remember { mutableStateOf(false) }
  var showListTypesHelp by remember { mutableStateOf(false) }
  var editingList by remember { mutableStateOf<AppListEntity?>(null) }
  var pendingDeleteConfirm by remember { mutableStateOf<AppListEntity?>(null) }
  var passwordGate by remember { mutableStateOf<ListsPasswordGate?>(null) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  val hasPassword = uiState.preferences.hasDeactivationPassword
  val appLabelByPackage =
    remember(uiState.installedApps) {
      uiState.installedApps.associate { it.packageName to it.label }
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showCreateDialog = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("create_list_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "Create new list")
      }
    },
  ) { innerPadding ->
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var lastAppliedResetToken by rememberSaveable { mutableIntStateOf(scrollResetToken) }

    LaunchedEffect(scrollResetToken) {
      if (scrollResetToken != lastAppliedResetToken) {
        lastAppliedResetToken = scrollResetToken
        if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
          listState.scrollToItem(0)
        }
      }
    }
    val showBackToTop by remember(uiState.appLists.size) {
      derivedStateOf {
        uiState.appLists.size >= 5 &&
          (listState.firstVisibleItemIndex >= 2 ||
            (listState.firstVisibleItemIndex >= 1 && listState.firstVisibleItemScrollOffset > 220))
      }
    }

    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        state = listState,
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(contentType = "header") {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Lists",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                StatusPill(
                  text =
                    "${uiState.appLists.size} ${if (uiState.appLists.size == 1) "list" else "lists"}",
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                ListTypesHelpIconButton(
                  onClick = { showListTypesHelp = true },
                  testTag = "lists_help_button",
                )
              }
            }
            Text(
              text =
                "Create reusable Allowlists and Blocklists for Lock Now and Schedules. Star a list to make it your default.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (uiState.appLists.isEmpty()) {
          item(contentType = "empty") {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Checklist,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(44.dp),
                )
                Text(
                  text = "No lists created yet",
                  style = MaterialTheme.typography.titleLarge,
                )
                Text(
                  text =
                    "Tap + to create an Allowlist (green outline) or Blocklist (red outline). You can assign any list to Lock Now or Schedules and set one as your default.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                  onClick = { showCreateDialog = true },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.testTag("empty_create_list_button"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.size(6.dp))
                  SingleLineFitText(text = "Create First List")
                }
              }
            }
          }
        } else {
          items(
            items = uiState.appLists,
            key = { it.id },
            contentType = { "app_list_card" },
          ) { list ->
            val isDefault = uiState.defaultAppList?.id == list.id
            val isEnforcing =
              uiState.activeLockState.isAnyLockActive && uiState.activeLockState.activeListId == list.id
            val packages = uiState.allowedPackagesByScope[AllowlistScope.listScopeKey(list.id)].orEmpty()
            val previewNames =
              remember(packages, appLabelByPackage) {
                packages
                  .mapNotNull { pkg -> appLabelByPackage[pkg] }
                  .sorted()
                  .take(4)
              }
            val accentColor by
              animateColorAsState(
                targetValue =
                  if (list.isBlocklistMode) MaterialTheme.colorScheme.error
                  else MaterialTheme.colorScheme.secondary,
                animationSpec = tween(220),
                label = "list_card_outline",
              )

            Surface(
              onClick = { editingList = list },
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(width = 1.75.dp, color = accentColor.copy(alpha = 0.82f)),
              modifier =
                Modifier.fillMaxWidth()
                  .animateItem()
                  .testTag("app_list_card_${list.id}"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.Top,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(
                      imageVector =
                        if (list.isBlocklistMode) Icons.Filled.Block else Icons.Filled.CheckCircle,
                      contentDescription = null,
                      tint = accentColor,
                      modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Text(
                        text = list.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        StatusPill(
                          text = if (list.isBlocklistMode) "BLOCKLIST" else "ALLOWLIST",
                          containerColor =
                            if (list.isBlocklistMode) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.secondaryContainer,
                          contentColor =
                            if (list.isBlocklistMode) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer,
                          dotColor = accentColor,
                        )
                        if (isDefault) {
                          StatusPill(
                            text = "DEFAULT",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                          )
                        }
                        if (isEnforcing) {
                          StatusPill(
                            text = "ENFORCING",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            dotColor = MaterialTheme.colorScheme.tertiary,
                          )
                        }
                        if (
                          AccountabilityLockPolicy.isAppListProtectedBySchedule(
                            prefs = uiState.preferences,
                            listId = list.id,
                            schedules = uiState.schedules,
                          )
                        ) {
                          StatusPill(
                            text = "ACCOUNTABILITY",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            dotColor = MaterialTheme.colorScheme.error,
                          )
                        }
                      }
                    }
                  }

                  IconButton(
                    onClick = { pendingDeleteConfirm = list },
                    modifier = Modifier.testTag("delete_list_${list.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.DeleteOutline,
                      contentDescription = "Delete ${list.name}",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                val countText =
                  if (list.isBlocklistMode) {
                    "${packages.size} blocked ${if (packages.size == 1) "app" else "apps"}"
                  } else {
                    "${packages.size} allowed ${if (packages.size == 1) "app" else "apps"}"
                  }
                val previewSuffix =
                  when {
                    previewNames.isEmpty() -> ""
                    packages.size > previewNames.size -> " • ${previewNames.joinToString(", ")}, +${packages.size - previewNames.size}"
                    else -> " • ${previewNames.joinToString(", ")}"
                  }

                Text(
                  text = "$countText$previewSuffix",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  val requestDefaultChange: (Long?, String?) -> Unit = { targetId, targetName ->
                    val defaultKind =
                      AccountabilityLockPolicy.requiredPasswordForSetDefaultAppList(
                        prefs = uiState.preferences,
                        schedules = uiState.schedules,
                        activeState = uiState.activeLockState,
                        activeScheduleIds = uiState.activeScheduleIds,
                      )
                    if (defaultKind != RequiredPasswordKind.NONE) {
                      passwordError = null
                      passwordGate =
                        ListsPasswordGate.SetDefaultList(
                          listId = targetId,
                          listName = targetName,
                          isAccountability = defaultKind == RequiredPasswordKind.ACCOUNTABILITY,
                        )
                    } else {
                      onSetDefaultList(targetId)
                    }
                  }
                  if (isDefault) {
                    FilledTonalButton(
                      onClick = { requestDefaultChange(null, list.name) },
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.weight(1f).testTag("set_default_list_${list.id}"),
                    ) {
                      Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.size(6.dp))
                      SingleLineFitText(text = "Default ✓")
                    }
                  } else {
                    OutlinedButton(
                      onClick = { requestDefaultChange(list.id, list.name) },
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.weight(1f).testTag("set_default_list_${list.id}"),
                    ) {
                      Icon(
                        Icons.Outlined.StarOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(Modifier.size(6.dp))
                      SingleLineFitText(text = "Set Default")
                    }
                  }

                  OutlinedButton(
                    onClick = { editingList = list },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("edit_list_${list.id}"),
                  ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    SingleLineFitText(text = "Edit Apps")
                  }
                }
              }
            }
          }
        }

        item(contentType = "bottom_spacer") { Spacer(Modifier.height(72.dp)) }
      }

      BackToTopButton(
        visible = showBackToTop,
        onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
      )
    }
  }

  if (showListTypesHelp) {
    ListTypesHelpDialog(onDismiss = { showListTypesHelp = false })
  }

  if (showCreateDialog) {
    AppListEditorDialog(
      initialList = null,
      initialPackages = emptySet(),
      isInitiallyDefault = uiState.appLists.isEmpty(),
      isFirstListEver = uiState.appLists.isEmpty(),
      installedApps = uiState.installedApps,
      alwaysAllowedPackages = uiState.alwaysAllowedPackages,
      guardAndroidSettings = uiState.preferences.guardAndroidSettings,
      requiresPasswordToSave = false,
      usageMillisByPackage = uiState.appUsageMillisByPackage,
      drawerAppConfigs = uiState.drawerAppConfigs,
      hasUsageAccess = uiState.systemStatus.isUsageAccessGranted,
      onCreateAndEditDrawerLayout = { name, isBlocklistMode, selectedPackages, setAsDefault ->
        showCreateDialog = false
        onCreateList(name, isBlocklistMode, selectedPackages, setAsDefault) { newId ->
          onOpenDrawerOrganizer(newId)
        }
      },
      onDismiss = { showCreateDialog = false },
      onSave = { name, isBlocklistMode, selectedPackages, setAsDefault ->
        onCreateList(name, isBlocklistMode, selectedPackages, setAsDefault) {}
        showCreateDialog = false
      },
    )
  }

  val targetEdit = editingList
  if (targetEdit != null) {
    val editKind =
      AccountabilityLockPolicy.requiredPasswordForAppListMutation(
        prefs = uiState.preferences,
        listId = targetEdit.id,
        schedules = uiState.schedules,
        activeState = uiState.activeLockState,
        activeScheduleIds = uiState.activeScheduleIds,
      )
    val isProtectedBySchedule =
      AccountabilityLockPolicy.isAppListProtectedBySchedule(
        prefs = uiState.preferences,
        listId = targetEdit.id,
        schedules = uiState.schedules,
      )
    val initialPkgs =
      uiState.allowedPackagesByScope[AllowlistScope.listScopeKey(targetEdit.id)].orEmpty()

    AppListEditorDialog(
      initialList = targetEdit,
      initialPackages = initialPkgs,
      isInitiallyDefault = uiState.defaultAppList?.id == targetEdit.id,
      isFirstListEver = false,
      installedApps = uiState.installedApps,
      alwaysAllowedPackages = uiState.alwaysAllowedPackages,
      guardAndroidSettings = uiState.preferences.guardAndroidSettings,
      requiresPasswordToSave = editKind != RequiredPasswordKind.NONE,
      usageMillisByPackage = uiState.appUsageMillisByPackage,
      drawerAppConfigs = uiState.drawerAppConfigs,
      hasUsageAccess = uiState.systemStatus.isUsageAccessGranted,
      onEditDrawerLayout = { listId -> onOpenDrawerOrganizer(listId) },
      onDismiss = { editingList = null },
      onSave = { name, isBlocklistMode, selectedPackages, setAsDefault ->
        editingList = null
        val defaultChangeKind =
          if (setAsDefault != (uiState.defaultAppList?.id == targetEdit.id)) {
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
            editKind == RequiredPasswordKind.ACCOUNTABILITY ||
              defaultChangeKind == RequiredPasswordKind.ACCOUNTABILITY ->
              RequiredPasswordKind.ACCOUNTABILITY
            editKind == RequiredPasswordKind.DEACTIVATION ||
              defaultChangeKind == RequiredPasswordKind.DEACTIVATION ->
              RequiredPasswordKind.DEACTIVATION
            else -> RequiredPasswordKind.NONE
          }
        if (effectiveKind != RequiredPasswordKind.NONE) {
          passwordError = null
          passwordGate =
            ListsPasswordGate.UpdateList(
              listId = targetEdit.id,
              name = name,
              isBlocklistMode = isBlocklistMode,
              packages = selectedPackages,
              setAsDefault = setAsDefault,
              isAccountability = effectiveKind == RequiredPasswordKind.ACCOUNTABILITY,
              protectedBySchedule =
                isProtectedBySchedule ||
                  defaultChangeKind == RequiredPasswordKind.ACCOUNTABILITY,
            )
        } else {
          onVerifyAndUpdateList(
            targetEdit.id,
            name,
            isBlocklistMode,
            selectedPackages,
            setAsDefault,
            null,
          ) {}
        }
      },
    )
  }

  val deleteTarget = pendingDeleteConfirm
  if (deleteTarget != null) {
    val linkedScheduleCount = uiState.schedules.count { it.appListId == deleteTarget.id }
    val deleteKind =
      AccountabilityLockPolicy.requiredPasswordForAppListMutation(
        prefs = uiState.preferences,
        listId = deleteTarget.id,
        schedules = uiState.schedules,
        activeState = uiState.activeLockState,
        activeScheduleIds = uiState.activeScheduleIds,
      )
    val isProtectedBySchedule =
      AccountabilityLockPolicy.isAppListProtectedBySchedule(
        prefs = uiState.preferences,
        listId = deleteTarget.id,
        schedules = uiState.schedules,
      )
    AlertDialog(
      onDismissRequest = { pendingDeleteConfirm = null },
      title = { Text("Delete \"${deleteTarget.name}\"?") },
      text = {
        Text(
          text =
            buildString {
              append("This will remove \"${deleteTarget.name}\" permanently.")
              if (linkedScheduleCount > 0) {
                append(
                  " $linkedScheduleCount ${if (linkedScheduleCount == 1) "schedule uses" else "schedules use"} it and will fall back to your default list."
                )
              }
              if (uiState.defaultAppList?.id == deleteTarget.id) {
                append(" Another remaining list (if any) will become your fallback.")
              }
              if (isProtectedBySchedule) {
                append(" Because an enabled Accountability Lock schedule uses this list, your Accountability Password is required.")
              }
            }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            pendingDeleteConfirm = null
            if (deleteKind != RequiredPasswordKind.NONE) {
              passwordError = null
              passwordGate =
                ListsPasswordGate.DeleteList(
                  list = deleteTarget,
                  isAccountability = deleteKind == RequiredPasswordKind.ACCOUNTABILITY,
                  protectedBySchedule = isProtectedBySchedule,
                )
            } else {
              onVerifyAndDeleteList(deleteTarget.id, null) {}
            }
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("confirm_delete_list_button"),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteConfirm = null }) { Text("Cancel") }
      },
    )
  }

  val gate = passwordGate
  if (gate != null) {
    val isAcc = gate.isAccountability
    val pwdPhrase = if (isAcc) "Accountability Password" else "deactivation password"
    val (title, subtitle, confirmLabel) =
      when (gate) {
        is ListsPasswordGate.UpdateList ->
          Triple(
            if (gate.protectedBySchedule) "Modify Protected List" else "Modify Active List",
            if (gate.protectedBySchedule) {
              "\"${gate.name}\" is used by an enabled Accountability Lock schedule. Enter your Accountability Password to save changes."
            } else {
              "\"${gate.name}\" is currently enforcing an active lock. Enter your $pwdPhrase to save changes."
            },
            "Save List",
          )
        is ListsPasswordGate.DeleteList ->
          Triple(
            if (gate.protectedBySchedule) "Delete Protected List" else "Delete Active List",
            if (gate.protectedBySchedule) {
              "\"${gate.list.name}\" is used by an enabled Accountability Lock schedule. Enter your Accountability Password to delete it."
            } else {
              "\"${gate.list.name}\" is currently enforcing an active lock. Enter your $pwdPhrase to delete it."
            },
            "Delete",
          )
        is ListsPasswordGate.SetDefaultList ->
          Triple(
            if (gate.listId == null) "Clear Default List" else "Change Default List",
            if (isAcc) {
              "An enabled Accountability Lock schedule inherits your Default List. Enter your Accountability Password to update it."
            } else {
              "An active schedule inherits your Default List. Enter your deactivation password to update it."
            },
            if (gate.listId == null) "Clear Default" else "Set Default",
          )
      }

    VerifyPasswordDialog(
      title = title,
      subtitle = subtitle,
      confirmLabel = confirmLabel,
      isDestructive = gate is ListsPasswordGate.DeleteList || gate is ListsPasswordGate.SetDefaultList,
      isAccountabilityPassword = isAcc,
      errorMessage = passwordError,
      isVerifying = isVerifying,
      onDismiss = {
        passwordGate = null
        passwordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        val callback: (String?) -> Unit = { error ->
          isVerifying = false
          if (error == null) {
            passwordGate = null
            passwordError = null
          } else {
            passwordError = error
          }
        }
        when (gate) {
          is ListsPasswordGate.UpdateList ->
            onVerifyAndUpdateList(
              gate.listId,
              gate.name,
              gate.isBlocklistMode,
              gate.packages,
              gate.setAsDefault,
              candidate,
              callback,
            )
          is ListsPasswordGate.DeleteList ->
            onVerifyAndDeleteList(gate.list.id, candidate, callback)
          is ListsPasswordGate.SetDefaultList ->
            onVerifyAndSetDefaultList(gate.listId, candidate, callback)
        }
      },
    )
  }
}

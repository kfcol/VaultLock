package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewList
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AllowlistScope
import com.example.data.AppListEntity
import com.example.data.AppListMode
import com.example.data.BudgetExceededAction
import com.example.data.DrawerAppConfigEntity
import com.example.data.InstalledAppInfo
import com.example.domain.SearchMatchEngine
import com.example.domain.formatDurationCompact
import com.example.domain.formatMinutesAsTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SETTINGS_GUARD_PACKAGES =
  setOf(
    "com.android.settings",
    "com.samsung.android.settings",
    "com.oneplus.settings",
    "com.oplus.settings",
  )

enum class AppListSortMode {
  ALPHABETICAL,
  MOST_USED,
}

fun sortAppsForListEditor(
  apps: List<InstalledAppInfo>,
  sortMode: AppListSortMode,
  usageMillisByPackage: Map<String, Long> = emptyMap(),
  drawerAppConfigs: Map<String, DrawerAppConfigEntity> = emptyMap(),
): List<InstalledAppInfo> {
  if (apps.isEmpty()) return emptyList()
  return when (sortMode) {
    AppListSortMode.ALPHABETICAL -> apps.sortedBy { it.label.lowercase() }
    AppListSortMode.MOST_USED ->
      apps.sortedWith(
        compareByDescending<InstalledAppInfo> { usageMillisByPackage[it.packageName] ?: 0L }
          .thenByDescending { drawerAppConfigs[it.packageName]?.launchCount ?: 0 }
          .thenByDescending { drawerAppConfigs[it.packageName]?.lastLaunchedAtMillis ?: 0L }
          .thenBy { it.label.lowercase() }
      )
  }
}

private fun formatAppUsageLabel(usageMillis: Long, launchCount: Int): String? =
  when {
    usageMillis >= 60_000L -> "${formatDurationCompact((usageMillis / 60_000L).toInt())} used"
    usageMillis >= 1_000L -> "<1m used"
    launchCount > 0 -> "$launchCount ${if (launchCount == 1) "launch" else "launches"}"
    else -> null
  }

data class AppListEditorResult(
  val name: String,
  val isBlocklistMode: Boolean,
  val selectedPackages: Set<String>,
  val setAsDefault: Boolean,
  val listMode: AppListMode,
  val dailyBudgetMinutes: Int,
  val budgetAction: BudgetExceededAction,
  val dailyLaunchLimit: Int,
  val maxMinutesPerLaunch: Int,
  val pauseBeforeOpenSeconds: Int,
  val pauseDurationChoices: String,
  val pauseCustomMessage: String,
  val colorTagKey: String?,
  val iconTagKey: String?,
)

enum class SmartAppCategory(val label: String) {
  ALL("All"),
  SOCIAL("Social"),
  VIDEO("Video"),
  GAMES("Games"),
  BROWSERS("Browsers"),
  SHOPPING("Shopping"),
}

private val SOCIAL_TOKENS = listOf(
  "instagram", "facebook", "katana", "orca", "whatsapp", "snapchat", "twitter", "x.",
  "reddit", "threads", "barcelona", "discord", "telegram", "signal", "pinterest", "linkedin",
  "tiktok", "musically", "tumblr", "wechat", "line.", "viber", "messenger", "bluesky",
)

private val VIDEO_TOKENS = listOf(
  "youtube", "netflix", "twitch", "hulu", "disney", "primevideo", "avod", "max.", "hbo",
  "peacock", "vimeo", "crunchyroll", "plex", "spotify", "pandora", "reels", "shorts",
)

private val BROWSER_TOKENS = listOf(
  "chrome", "firefox", "mozilla", "browser", "opera", "brave", "duckduckgo", "edge",
  "emmx", "vivaldi", "kiwi", "samsung.android.app.sbrowser", "arc.", "torbrowser",
)

private val SHOPPING_TOKENS = listOf(
  "amazon", "mShop", "ebay", "walmart", "target", "etsy", "shein", "temu", "aliexpress",
  "bestbuy", "costco", "shopify", "shop", "poshmark", "mercari", "instacart", "doordash",
  "ubereats",
)

private val GAME_TOKENS = listOf(
  "game", "roblox", "minecraft", "supercell", "clash", "brawlstars", "pubg", "fortnite",
  "genshin", "candycrush", "king.", "niantic", "pokemon", "chess", "zynga", "ea.",
  "gameloft", "unity", "riotgames",
)

private fun resolveSmartCategory(context: Context, packageName: String, label: String): Set<SmartAppCategory> {
  val hay = "${packageName.lowercase()} ${label.lowercase()}"
  val result = HashSet<SmartAppCategory>(3)
  if (SOCIAL_TOKENS.any { hay.contains(it) }) result.add(SmartAppCategory.SOCIAL)
  if (VIDEO_TOKENS.any { hay.contains(it) }) result.add(SmartAppCategory.VIDEO)
  if (BROWSER_TOKENS.any { hay.contains(it) }) result.add(SmartAppCategory.BROWSERS)
  if (SHOPPING_TOKENS.any { hay.contains(it) }) result.add(SmartAppCategory.SHOPPING)
  if (GAME_TOKENS.any { hay.contains(it) }) result.add(SmartAppCategory.GAMES)
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    runCatching {
      val info = context.packageManager.getApplicationInfo(packageName, 0)
      when (info.category) {
        ApplicationInfo.CATEGORY_SOCIAL -> result.add(SmartAppCategory.SOCIAL)
        ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_AUDIO ->
          result.add(SmartAppCategory.VIDEO)
        ApplicationInfo.CATEGORY_GAME -> result.add(SmartAppCategory.GAMES)
      }
    }
  }
  return result
}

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
  usageMillisByPackage: Map<String, Long> = emptyMap(),
  drawerAppConfigs: Map<String, DrawerAppConfigEntity> = emptyMap(),
  hasUsageAccess: Boolean = false,
  dailyLaunchLimitsFeatureEnabled: Boolean = false,
  dailyBudgetResetHour: Int = 0,
  onEditDrawerLayout: ((Long) -> Unit)? = null,
  onCreateAndEditDrawerLayout: ((
    name: String,
    isBlocklistMode: Boolean,
    selectedPackages: Set<String>,
    setAsDefault: Boolean,
  ) -> Unit)? = null,
  onDismiss: () -> Unit,
  onSaveExtended: ((AppListEditorResult) -> Unit)? = null,
  onSave: (
    name: String,
    isBlocklistMode: Boolean,
    selectedPackages: Set<String>,
    setAsDefault: Boolean,
  ) -> Unit,
) {
  val context = LocalContext.current
  var name by remember(initialList?.id) { mutableStateOf(initialList?.name ?: "") }
  var listMode by remember(initialList?.id) {
    mutableStateOf(initialList?.resolvedListMode() ?: AppListMode.ALLOWLIST)
  }
  val isBlocklistMode = listMode == AppListMode.BLOCKLIST
  val isPauseMode = listMode == AppListMode.PAUSE_TO_OPEN
  var dailyBudgetMinutes by remember(initialList?.id) {
    mutableIntStateOf((initialList?.dailyBudgetMinutes ?: 0).coerceIn(0, 720))
  }
  var budgetAction by remember(initialList?.id) {
    mutableStateOf(initialList?.resolvedBudgetAction() ?: BudgetExceededAction.BLOCKLIST)
  }
  var dailyLaunchLimit by remember(initialList?.id) {
    mutableIntStateOf((initialList?.dailyLaunchLimit ?: 0).coerceIn(0, 200))
  }
  var maxMinutesPerLaunch by remember(initialList?.id) {
    mutableIntStateOf((initialList?.maxMinutesPerLaunch ?: 0).coerceIn(0, 240))
  }
  var pauseBeforeOpenSeconds by remember(initialList?.id) {
    mutableIntStateOf((initialList?.pauseBeforeOpenSeconds ?: 10).coerceIn(3, 60))
  }
  var pauseDurationChoices by remember(initialList?.id) {
    mutableStateOf(initialList?.pauseDurationChoices?.ifBlank { "2,5,10,15" } ?: "2,5,10,15")
  }
  var pauseCustomMessage by remember(initialList?.id) {
    mutableStateOf(initialList?.pauseCustomMessage ?: "")
  }
  var colorTagKey by remember(initialList?.id) { mutableStateOf(initialList?.colorTagKey) }
  var iconTagKey by remember(initialList?.id) { mutableStateOf(initialList?.iconTagKey) }
  var showRulesAndTags by remember(initialList?.id) {
    mutableStateOf(
      (initialList?.dailyBudgetMinutes ?: 0) > 0 ||
        (initialList?.dailyLaunchLimit ?: 0) > 0 ||
        (initialList?.maxMinutesPerLaunch ?: 0) > 0 ||
        initialList?.colorTagKey != null ||
        initialList?.iconTagKey != null
    )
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
  var selectedCategory by remember { mutableStateOf(SmartAppCategory.ALL) }
  var sortMode by remember { mutableStateOf(AppListSortMode.ALPHABETICAL) }
  var showListTypesHelp by remember { mutableStateOf(false) }

  val categoryMap = remember(installedApps) {
    installedApps.associate { app ->
      app.packageName to resolveSmartCategory(context, app.packageName, app.label)
    }
  }

  val tagColor = resolveCardTagColor(colorTagKey)
  val modeAccentColor =
    when (listMode) {
      AppListMode.BLOCKLIST -> MaterialTheme.colorScheme.error
      AppListMode.PAUSE_TO_OPEN -> MaterialTheme.colorScheme.tertiary
      AppListMode.ALLOWLIST -> MaterialTheme.colorScheme.secondary
    }
  val accentColor by
    animateColorAsState(
      targetValue = tagColor ?: modeAccentColor,
      animationSpec = tween(220),
      label = "list_editor_accent",
    )

  val queryLower = searchQuery.trim().lowercase()
  val searchTokens = remember(searchQuery) { SearchMatchEngine.tokenize(searchQuery) }
  val filteredApps =
    remember(
      installedApps,
      searchTokens,
      showSystemApps,
      showSelectedOnly,
      selectedCategory,
      selectedPackages,
      sortMode,
      usageMillisByPackage,
      drawerAppConfigs,
    ) {
      val matching =
        installedApps.filter { app ->
          val matchesSystem = showSystemApps || !app.isSystemApp
          val matchesSelected = !showSelectedOnly || selectedPackages.contains(app.packageName)
          val matchesCat =
            selectedCategory == SmartAppCategory.ALL ||
              (categoryMap[app.packageName]?.contains(selectedCategory) == true)
          val matchesQuery =
            searchTokens.isEmpty() ||
              run {
                val haystack = "${app.label} ${app.packageName}".lowercase()
                searchTokens.all { haystack.contains(it) }
              }
          matchesSystem && matchesSelected && matchesCat && matchesQuery
        }
      sortAppsForListEditor(
        apps = matching,
        sortMode = sortMode,
        usageMillisByPackage = usageMillisByPackage,
        drawerAppConfigs = drawerAppConfigs,
      )
    }

  val canEditDrawerLayout =
    listMode == AppListMode.ALLOWLIST &&
      ((initialList != null && onEditDrawerLayout != null) ||
        (initialList == null && onCreateAndEditDrawerLayout != null))

  val searchMatches =
    remember(
      filteredApps,
      searchQuery,
      guardAndroidSettings,
      alwaysAllowedPackages,
      listMode,
      selectedPackages,
      sortMode,
    ) {
      SearchMatchEngine.indexMatches(
        items = filteredApps,
        query = searchQuery,
        itemKey = { it.packageName },
        itemFields = { app ->
          val isAlwaysAllowed = alwaysAllowedPackages.contains(app.packageName)
          val isChecked =
            if (isBlocklistMode || isPauseMode) !isAlwaysAllowed && selectedPackages.contains(app.packageName)
            else isAlwaysAllowed || selectedPackages.contains(app.packageName)
          val isSettingsGuarded =
            guardAndroidSettings && SETTINGS_GUARD_PACKAGES.contains(app.packageName)
          val showsPackageName = !isSettingsGuarded && !isAlwaysAllowed && !((isBlocklistMode || isPauseMode) && isChecked)
          buildList {
            add("label" to app.label)
            if (showsPackageName) {
              add("subtitle" to app.packageName)
            }
          }
        },
        includeFallbackWhenNoFieldMatches = true,
      )
    }

  val effectiveSelectedCount =
    remember(selectedPackages, alwaysAllowedPackages, isBlocklistMode, isPauseMode) {
      if (isBlocklistMode || isPauseMode) {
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
          .fillMaxHeight(0.92f)
          .padding(horizontal = 12.dp, vertical = 14.dp)
          .widthIn(max = 600.dp)
          .imePadding(),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Pinned Compact Header
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
          ) {
            val modeIcon =
              when (listMode) {
                AppListMode.BLOCKLIST -> Icons.Filled.Block
                AppListMode.PAUSE_TO_OPEN -> Icons.Filled.HourglassTop
                AppListMode.ALLOWLIST -> Icons.Filled.CheckCircle
              }
            Icon(
              imageVector = resolveCardTagIcon(iconTagKey) ?: modeIcon,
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
                  when (listMode) {
                    AppListMode.BLOCKLIST -> "$effectiveSelectedCount blocked"
                    AppListMode.PAUSE_TO_OPEN -> "$effectiveSelectedCount pause-prompted"
                    AppListMode.ALLOWLIST -> "$effectiveSelectedCount allowed"
                  },
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
              )
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            ListTypesHelpIconButton(
              onClick = { showListTypesHelp = true },
              testTag = "list_editor_help_button",
            )
            IconButton(onClick = onDismiss) {
              Icon(Icons.Filled.Close, contentDescription = "Close")
            }
          }
        }

        if (showListTypesHelp) {
          ListTypesHelpDialog(onDismiss = { showListTypesHelp = false })
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // Unified Full-Window Scrollable Body
        val editorListState = rememberLazyListState()
        val editorScope = rememberCoroutineScope()
        val showEditorBackToTop by remember {
          derivedStateOf {
            editorListState.firstVisibleItemIndex >= 3 ||
              (editorListState.firstVisibleItemIndex >= 2 &&
                editorListState.firstVisibleItemScrollOffset > 150)
          }
        }

        var activeMatchIndex by remember { mutableIntStateOf(-1) }
        var immediateScrollToken by remember { mutableIntStateOf(0) }
        var lastQueryForReset by remember { mutableStateOf("") }
        var lastScrolledQuery by remember { mutableStateOf("") }

        LaunchedEffect(searchQuery, searchMatches.size) {
          activeMatchIndex =
            if (searchQuery != lastQueryForReset) {
              lastQueryForReset = searchQuery
              if (searchMatches.isEmpty()) -1 else 0
            } else {
              SearchMatchEngine.clampIndex(activeMatchIndex, searchMatches.size)
            }
        }

        val appRowBaseIndex =
          (if (requiresPasswordToSave) 1 else 0) +
            3 + // list_name, list_type_toggle, rules_tags_card
            (if (isPauseMode) 1 else 0) +
            1 + // default_list_toggle
            (if (canEditDrawerLayout) 1 else 0) +
            2 // filter_chips, bulk_actions

        LaunchedEffect(searchQuery, searchMatches) {
          if (searchQuery.isBlank() || searchMatches.isEmpty()) {
            lastScrolledQuery = searchQuery
            return@LaunchedEffect
          }
          if (searchQuery != lastScrolledQuery) {
            delay(120L)
            lastScrolledQuery = searchQuery
            editorListState.animateScrollToItem(appRowBaseIndex + searchMatches[0].itemListIndex)
          }
        }

        LaunchedEffect(immediateScrollToken) {
          if (immediateScrollToken == 0) return@LaunchedEffect
          val target = searchMatches.getOrNull(activeMatchIndex) ?: return@LaunchedEffect
          editorListState.animateScrollToItem(appRowBaseIndex + target.itemListIndex)
        }

        val stepMatch: (Int) -> Unit = { delta ->
          if (searchMatches.isNotEmpty()) {
            activeMatchIndex =
              SearchMatchEngine.stepIndex(activeMatchIndex, searchMatches.size, delta)
            immediateScrollToken++
          }
        }

        val activeMatch = searchMatches.getOrNull(activeMatchIndex)
        val highlightColors = rememberSearchHighlightColors()

        // Pinned Search + Sort bar so ▲/▼ arrows stay reachable while scrolling through apps
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
          val isMostUsed = sortMode == AppListSortMode.MOST_USED
          UnifiedSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search apps",
            matchCount = searchMatches.size,
            activeMatchIndex = activeMatchIndex,
            onPreviousMatch = { stepMatch(-1) },
            onNextMatch = { stepMatch(+1) },
            inputTestTag = "list_editor_search_input",
            clearTestTag = "list_editor_search_clear_button",
            prevTestTag = "list_editor_search_prev_button",
            nextTestTag = "list_editor_search_next_button",
            countTestTag = "list_editor_search_match_count",
            trailingSlot = {
              Surface(
                onClick = {
                  sortMode =
                    if (isMostUsed) AppListSortMode.ALPHABETICAL else AppListSortMode.MOST_USED
                },
                shape = RoundedCornerShape(14.dp),
                color =
                  if (isMostUsed) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                border =
                  BorderStroke(
                    width = if (isMostUsed) 1.5.dp else 1.dp,
                    color =
                      if (isMostUsed) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.outlineVariant,
                  ),
                modifier =
                  Modifier.heightIn(min = 56.dp).testTag("list_editor_sort_toggle"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector =
                      if (isMostUsed) Icons.AutoMirrored.Filled.TrendingUp
                      else Icons.Filled.SortByAlpha,
                    contentDescription =
                      if (isMostUsed) "Sorted by most used, tap to sort A to Z"
                      else "Sorted A to Z, tap to sort by most used",
                    tint =
                      if (isMostUsed) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                  SingleLineFitText(
                    text = if (isMostUsed) "Most Used" else "A–Z",
                    style = MaterialTheme.typography.labelLarge,
                    color =
                      if (isMostUsed) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            },
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          LazyColumn(
            state = editorListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
          if (requiresPasswordToSave) {
            item(key = "password_notice") {
              Text(
                text =
                  "This list is currently enforcing an active lock — saving changes will require your deactivation password.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
              )
            }
          }

          // List Name
          item(key = "list_name") {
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
          }

          // 3-Way List Mode Selector (Allowlist / Blocklist / Pause-to-Open)
          item(key = "list_type_toggle") {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
              modifier = Modifier.fillMaxWidth().testTag("list_editor_type_toggle_card"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "List Enforcement Mode",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  AppListMode.entries.forEach { mode ->
                    FilterChip(
                      selected = listMode == mode,
                      onClick = { listMode = mode },
                      label = { SingleLineFitText(mode.displayLabel) },
                      modifier = Modifier.testTag("list_mode_${mode.storageKey}_chip"),
                    )
                  }
                }
                Text(
                  text =
                    when (listMode) {
                      AppListMode.ALLOWLIST ->
                        "Only switched-on apps are allowed; all other apps enforce the active lock action."
                      AppListMode.BLOCKLIST ->
                        "Only switched-on apps are blocked; all other normal apps stay usable."
                      AppListMode.PAUSE_TO_OPEN ->
                        "Switched-on apps stay usable, but show a mindful pause countdown and unlock timer first."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          if (isPauseMode) {
            item(key = "pause_mode_options") {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "Pause-to-Open Friction Settings",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = "Breathing Delay Before Opening",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15, 30).forEach { sec ->
                      FilterChip(
                        selected = pauseBeforeOpenSeconds == sec,
                        onClick = { pauseBeforeOpenSeconds = sec },
                        label = { Text("${sec}s") },
                      )
                    }
                  }
                  OutlinedTextField(
                    value = pauseDurationChoices,
                    onValueChange = { pauseDurationChoices = it },
                    label = { Text("Unlock Duration Choices (minutes CSV)") },
                    placeholder = { Text("2,5,10,15") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                  )
                  OutlinedTextField(
                    value = pauseCustomMessage,
                    onValueChange = { pauseCustomMessage = it },
                    label = { Text("Custom Prompt Message (optional)") },
                    placeholder = { Text("Do you really want to open this right now?") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }
            }
          }

          // Collapsible Budgets, Launch Limits & Tags
          item(key = "rules_tags_card") {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .clickable { showRulesAndTags = !showRulesAndTags }
                      .padding(horizontal = 12.dp, vertical = 10.dp)
                      .testTag("list_editor_rules_tags_toggle"),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Timer,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                    Column {
                      Text(
                        text = "Budgets, Launch Limits & Card Tags",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                      )
                      val activeBits =
                        buildList {
                          if (dailyBudgetMinutes > 0) add("${dailyBudgetMinutes}m/day budget")
                          if (dailyLaunchLimit > 0) add("${dailyLaunchLimit}x opens/day")
                          if (maxMinutesPerLaunch > 0) add("${maxMinutesPerLaunch}m/open")
                          if (colorTagKey != null || iconTagKey != null) add("Tagged")
                        }
                      Text(
                        text =
                          if (activeBits.isEmpty()) "Optional • Tap to set daily time limits or tags"
                          else activeBits.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  Icon(
                    imageVector =
                      if (showRulesAndTags) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (showRulesAndTags) "Collapse" else "Expand",
                  )
                }

                AnimatedVisibility(visible = showRulesAndTags) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Text(
                      text = "Daily App Time Budget (per app on this list)",
                      style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      listOf(0, 15, 30, 60, 120).forEach { mins ->
                        FilterChip(
                          selected = dailyBudgetMinutes == mins,
                          onClick = { dailyBudgetMinutes = mins },
                          label = { Text(if (mins == 0) "Off" else formatDurationCompact(mins)) },
                        )
                      }
                      IconButton(
                        onClick = { dailyBudgetMinutes = (dailyBudgetMinutes - 5).coerceAtLeast(0) },
                        modifier = Modifier.size(36.dp),
                      ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease budget")
                      }
                      IconButton(
                        onClick = { dailyBudgetMinutes = (dailyBudgetMinutes + 5).coerceAtMost(720) },
                        modifier = Modifier.size(36.dp),
                      ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase budget")
                      }
                    }
                    if (dailyBudgetMinutes > 0) {
                      Text(
                        text =
                          "Cap: ${formatDurationCompact(dailyBudgetMinutes)}/day • Resets daily at ${formatMinutesAsTime(dailyBudgetResetHour * 60, is24Hour = false)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BudgetExceededAction.entries.forEach { act ->
                          FilterChip(
                            selected = budgetAction == act,
                            onClick = { budgetAction = act },
                            label = { SingleLineFitText(act.displayLabel) },
                          )
                        }
                      }
                    }

                    if (dailyLaunchLimitsFeatureEnabled || dailyLaunchLimit > 0 || maxMinutesPerLaunch > 0) {
                      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                      Text(
                        text = "Daily Launch Limit (opens per day)",
                        style = MaterialTheme.typography.labelLarge,
                      )
                      FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        listOf(0, 3, 5, 10, 15).forEach { limit ->
                          FilterChip(
                            selected = dailyLaunchLimit == limit,
                            onClick = { dailyLaunchLimit = limit },
                            label = { Text(if (limit == 0) "Off" else "${limit}x/day") },
                          )
                        }
                      }
                      Text(
                        text = "Max Minutes Per Single Open",
                        style = MaterialTheme.typography.labelLarge,
                      )
                      FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        listOf(0, 5, 10, 15, 30).forEach { mins ->
                          FilterChip(
                            selected = maxMinutesPerLaunch == mins,
                            onClick = { maxMinutesPerLaunch = mins },
                            label = { Text(if (mins == 0) "Unlimited" else "${mins}m") },
                          )
                        }
                      }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    CardTagPickerSection(
                      selectedColorKey = colorTagKey,
                      selectedIconKey = iconTagKey,
                      onSelectColorKey = { colorTagKey = it },
                      onSelectIconKey = { iconTagKey = it },
                    )
                  }
                }
              }
            }
          }

          // Default List Toggle
          item(key = "default_list_toggle") {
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
          }

          if (canEditDrawerLayout) {
            item(key = "edit_drawer_layout_action") {
              OutlinedButton(
                onClick = {
                  if (initialList != null) {
                    onDismiss()
                    onEditDrawerLayout?.invoke(initialList.id)
                  } else {
                    val resolvedName = name.trim().ifBlank { "Allowlist" }
                    onCreateAndEditDrawerLayout?.invoke(
                      resolvedName,
                      false,
                      selectedPackages,
                      setAsDefault,
                    )
                  }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("list_editor_edit_drawer_layout_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.ViewList,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(8.dp))
                SingleLineFitText(text = "Edit Drawer Layout")
              }
            }
          }

          // Filter Chips, Smart Category Quick-Filters & Usage Access Note
          item(key = "filter_chips") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                FilterChip(
                  selected = showSelectedOnly,
                  onClick = { showSelectedOnly = !showSelectedOnly },
                  label = {
                    SingleLineFitText(
                      when (listMode) {
                        AppListMode.BLOCKLIST -> "Blocked Only ($effectiveSelectedCount)"
                        AppListMode.PAUSE_TO_OPEN -> "Paused Only ($effectiveSelectedCount)"
                        AppListMode.ALLOWLIST -> "Allowed Only ($effectiveSelectedCount)"
                      }
                    )
                  },
                )
                FilterChip(
                  selected = showSystemApps,
                  onClick = { showSystemApps = !showSystemApps },
                  label = { SingleLineFitText("System Apps") },
                )
              }
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                SmartAppCategory.entries.forEach { cat ->
                  FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { SingleLineFitText(cat.label) },
                    modifier = Modifier.testTag("list_category_${cat.name.lowercase()}"),
                  )
                }
              }

              if (sortMode == AppListSortMode.MOST_USED && !hasUsageAccess) {
                Surface(
                  onClick = {
                    runCatching {
                      context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                  },
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceContainerHigh,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth().testTag("list_editor_usage_access_prompt"),
                ) {
                  Text(
                    text = "Grant Usage Access to sort by device screen time • Tap to enable",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  )
                }
              }
            }
          }

          // Bulk Selection Actions
          item(key = "bulk_actions") {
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
                  Icon(
                    Icons.Filled.AllInclusive,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(Modifier.size(4.dp))
                  SingleLineFitText("Select All (${filteredApps.size})")
                }
              },
              second = { btnMod ->
                OutlinedButton(
                  onClick = {
                    val visibleSet = filteredApps.map { it.packageName }.toSet()
                    selectedPackages =
                      if (
                        queryLower.isEmpty() &&
                          !showSystemApps &&
                          !showSelectedOnly &&
                          selectedCategory == SmartAppCategory.ALL
                      ) {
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
          }

          // Installed Apps Items (full-window scrollable)
          if (filteredApps.isEmpty()) {
            item(key = "empty_apps") {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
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
              }
            }
          } else {
            items(
              items = filteredApps,
              key = { it.packageName },
              contentType = { "editor_app_row" },
            ) { appInfo ->
              val isAlwaysAllowed = alwaysAllowedPackages.contains(appInfo.packageName)
              val isChecked =
                if (isBlocklistMode || isPauseMode) {
                  !isAlwaysAllowed && selectedPackages.contains(appInfo.packageName)
                } else {
                  isAlwaysAllowed || selectedPackages.contains(appInfo.packageName)
                }
              val isSettingsGuarded =
                guardAndroidSettings && SETTINGS_GUARD_PACKAGES.contains(appInfo.packageName)
              val usageMs = usageMillisByPackage[appInfo.packageName] ?: 0L
              val launchCount = drawerAppConfigs[appInfo.packageName]?.launchCount ?: 0
              val usageHint =
                if (sortMode == AppListSortMode.MOST_USED) {
                  formatAppUsageLabel(usageMs, launchCount)
                } else {
                  null
                }

              val isActiveMatch = activeMatch?.itemKey == appInfo.packageName
              val rowBorderColor =
                if (isActiveMatch) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(if (isActiveMatch) 1.5.dp else 1.dp, rowBorderColor),
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isAlwaysAllowed) {
                      selectedPackages =
                        if (isChecked) selectedPackages - appInfo.packageName
                        else selectedPackages + appInfo.packageName
                    }
                    .testTag("editor_app_row_${appInfo.packageName}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  AppIconThumbnail(
                    packageName = appInfo.packageName,
                    contentDescription = appInfo.label,
                    size = 36.dp,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    if (searchTokens.isEmpty()) {
                      Text(
                        text = appInfo.label,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    } else {
                      Text(
                        text =
                          buildHighlightedText(
                            text = appInfo.label,
                            tokens = searchTokens,
                            colors = highlightColors,
                            activeRange = activeRangeForField(activeMatch, appInfo.packageName, "label"),
                          ),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    val subtitleRaw =
                      when {
                        isSettingsGuarded -> "Guarded while locked"
                        isAlwaysAllowed -> "Pre-allowed exemption"
                        isBlocklistMode && isChecked ->
                          if (usageHint != null) "$usageHint • Blocked" else "Blocked"
                        isPauseMode && isChecked ->
                          if (usageHint != null) "$usageHint • Pause prompt" else "Pause-to-open"
                        usageHint != null -> "$usageHint • ${appInfo.packageName}"
                        else -> appInfo.packageName
                      }
                    val showsPackageName =
                      !isSettingsGuarded && !isAlwaysAllowed && !((isBlocklistMode || isPauseMode) && isChecked)
                    if (showsPackageName && searchTokens.isNotEmpty()) {
                      val subtitlePrefixLen =
                        if (usageHint != null) usageHint.length + 3 else 0
                      val rawSubtitleActiveRange =
                        activeRangeForField(activeMatch, appInfo.packageName, "subtitle")
                      val shiftedActiveRange =
                        rawSubtitleActiveRange?.let {
                          (it.first + subtitlePrefixLen)..(it.last + subtitlePrefixLen)
                        }
                      Text(
                        text =
                          buildHighlightedText(
                            text = subtitleRaw,
                            tokens = searchTokens,
                            colors = highlightColors,
                            activeRange = shiftedActiveRange,
                          ),
                        style = MaterialTheme.typography.bodySmall,
                        color =
                          when {
                            isSettingsGuarded || (isBlocklistMode && isChecked) ->
                              MaterialTheme.colorScheme.error
                            isPauseMode && isChecked -> MaterialTheme.colorScheme.tertiary
                            isAlwaysAllowed -> MaterialTheme.colorScheme.primary
                            usageHint != null -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                          },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    } else {
                      Text(
                        text = subtitleRaw,
                        style = MaterialTheme.typography.bodySmall,
                        color =
                          when {
                            isSettingsGuarded || (isBlocklistMode && isChecked) ->
                              MaterialTheme.colorScheme.error
                            isPauseMode && isChecked -> MaterialTheme.colorScheme.tertiary
                            isAlwaysAllowed -> MaterialTheme.colorScheme.primary
                            usageHint != null -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                          },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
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
              }
            }
          }
        }
          BackToTopButton(
            visible = showEditorBackToTop,
            onClick = { editorScope.launch { editorListState.animateScrollToItem(0) } },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 8.dp),
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // Pinned Compact Bottom Footer
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) {
            Text("Cancel")
          }
          Spacer(Modifier.size(8.dp))
          Button(
            onClick = {
              val resolvedName = name.trim().ifBlank { listMode.displayLabel }
              val result =
                AppListEditorResult(
                  name = resolvedName,
                  isBlocklistMode = isBlocklistMode,
                  selectedPackages = selectedPackages,
                  setAsDefault = setAsDefault,
                  listMode = listMode,
                  dailyBudgetMinutes = dailyBudgetMinutes,
                  budgetAction = budgetAction,
                  dailyLaunchLimit = dailyLaunchLimit,
                  maxMinutesPerLaunch = maxMinutesPerLaunch,
                  pauseBeforeOpenSeconds = pauseBeforeOpenSeconds,
                  pauseDurationChoices = pauseDurationChoices.trim().ifBlank { "2,5,10,15" },
                  pauseCustomMessage = pauseCustomMessage.trim(),
                  colorTagKey = colorTagKey,
                  iconTagKey = iconTagKey,
                )
              if (onSaveExtended != null) {
                onSaveExtended(result)
              } else {
                onSave(resolvedName, isBlocklistMode, selectedPackages, setAsDefault)
              }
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
          val pickerListState = rememberLazyListState()
          val pickerScope = rememberCoroutineScope()
          val showPickerBackToTop by remember(appLists.size) {
            derivedStateOf {
              appLists.size >= 5 && pickerListState.firstVisibleItemIndex >= 2
            }
          }
          Box(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
            LazyColumn(
              state = pickerListState,
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
            items(appLists, key = { it.id }) { list ->
              val isSelected = selectedListId == list.id
              val isDefault = defaultAppListId == list.id
              val mode = list.resolvedListMode()
              val outlineColor =
                resolveCardTagColor(list.colorTagKey)
                  ?: when (mode) {
                    AppListMode.BLOCKLIST -> MaterialTheme.colorScheme.error
                    AppListMode.PAUSE_TO_OPEN -> MaterialTheme.colorScheme.tertiary
                    AppListMode.ALLOWLIST -> MaterialTheme.colorScheme.secondary
                  }
              val count =
                allowedPackagesByScope[AllowlistScope.listScopeKey(list.id)]?.size ?: 0

              Surface(
                onClick = { onSelectList(list.id) },
                shape = RoundedCornerShape(14.dp),
                color =
                  if (isSelected) outlineColor.copy(alpha = 0.16f)
                  else MaterialTheme.colorScheme.surfaceContainerLow,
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
                  val modeIcon =
                    when (mode) {
                      AppListMode.BLOCKLIST -> Icons.Filled.Block
                      AppListMode.PAUSE_TO_OPEN -> Icons.Filled.HourglassTop
                      AppListMode.ALLOWLIST -> Icons.Filled.CheckCircle
                    }
                  Icon(
                    imageVector = resolveCardTagIcon(list.iconTagKey) ?: modeIcon,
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
                        when (mode) {
                          AppListMode.BLOCKLIST -> "Blocklist • $count blocked"
                          AppListMode.PAUSE_TO_OPEN -> "Pause to Open • $count paused"
                          AppListMode.ALLOWLIST -> "Allowlist • $count allowed"
                        },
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
            BackToTopButton(
              visible = showPickerBackToTop,
              onClick = { pickerScope.launch { pickerListState.animateScrollToItem(0) } },
              modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
            )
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

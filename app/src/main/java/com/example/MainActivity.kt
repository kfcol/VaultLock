package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.IconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.VaultLockPreferences
import com.example.ui.VaultLockViewModel
import com.example.ui.components.AppTutorialDialog
import com.example.ui.components.InitialLockSettingsDialog
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.WelcomeTutorialPromptDialog
import com.example.ui.screens.AccountabilityLockScreen
import com.example.ui.screens.AdvancedSettingsScreen
import com.example.ui.screens.AllowlistScreen
import com.example.ui.screens.ChangelogScreen
import com.example.ui.screens.CosmeticsSettingsScreen
import com.example.ui.screens.DrawerOrganizerScreen
import com.example.ui.screens.LockNowScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.SchedulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.StatsAppFilterScreen
import com.example.ui.screens.StatsScreen
import android.app.Activity
import android.os.Handler
import android.os.Looper
import com.example.data.VaultLockRepository
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.AppIconManager
import com.example.domain.AppIconPreset
import com.example.domain.LockEvaluator
import com.example.domain.WikiDestination
import com.example.service.ScreenLockController
import com.example.ui.components.AccountabilityPasswordGateScreen
import com.example.ui.components.IconRestartPromptDialog
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.screens.LockEventLogScreen
import com.example.ui.screens.WikiScreen
import com.example.ui.theme.VaultLockTheme
import com.example.ui.theme.resolveIsDarkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val ROUTE_MAIN_TABS = "main_tabs"
const val ROUTE_LOCK_NOW = "lock_now"
const val ROUTE_SCHEDULES = "schedules"
const val ROUTE_ALLOWLIST = "allowlist"
const val ROUTE_STATS = "stats"
const val ROUTE_SETUP = "setup"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_COSMETICS_SETTINGS = "cosmetics_settings"
const val ROUTE_ADVANCED_SETTINGS = "advanced_settings"
const val ROUTE_ACCOUNTABILITY_LOCK = "accountability_lock"
const val ROUTE_LOCK_EVENT_LOG = "lock_event_log"
const val ROUTE_DRAWER_ORGANIZER = "drawer_organizer"
const val ROUTE_CHANGELOG = "changelog"
const val ROUTE_WIKI = "wiki"
const val ROUTE_PRIVACY_POLICY = "privacy_policy"
const val ROUTE_STATS_APP_FILTER = "stats_app_filter"

private data class NavDestinationItem(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val NAV_ITEMS =
  listOf(
    NavDestinationItem(
      route = ROUTE_LOCK_NOW,
      label = "Lock",
      selectedIcon = Icons.Filled.Lock,
      unselectedIcon = Icons.Outlined.Lock,
      testTag = "nav_lock_now",
    ),
    NavDestinationItem(
      route = ROUTE_SCHEDULES,
      label = "Schedules",
      selectedIcon = Icons.Filled.Schedule,
      unselectedIcon = Icons.Outlined.Schedule,
      testTag = "nav_schedules",
    ),
    NavDestinationItem(
      route = ROUTE_ALLOWLIST,
      label = "Lists",
      selectedIcon = Icons.Filled.Checklist,
      unselectedIcon = Icons.Outlined.Checklist,
      testTag = "nav_allowlist",
    ),
    NavDestinationItem(
      route = ROUTE_STATS,
      label = "Stats",
      selectedIcon = Icons.Filled.BarChart,
      unselectedIcon = Icons.Outlined.BarChart,
      testTag = "nav_stats",
    ),
    NavDestinationItem(
      route = ROUTE_SETTINGS,
      label = "Settings",
      selectedIcon = Icons.Filled.Settings,
      unselectedIcon = Icons.Outlined.Settings,
      testTag = "nav_settings",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val app = application as VaultLockApp
    setContent {
      val prefs by
        app.repository.preferencesFlow.collectAsStateWithLifecycle(
          initialValue = VaultLockPreferences()
        )
      val isDark =
        resolveIsDarkTheme(prefs.appTheme, prefs.followSystemTheme, prefs.customThemePalette)
      DisposableEffect(isDark) {
        enableEdgeToEdge(
          statusBarStyle =
            SystemBarStyle.auto(
              android.graphics.Color.TRANSPARENT,
              android.graphics.Color.TRANSPARENT,
            ) { isDark },
          navigationBarStyle =
            SystemBarStyle.auto(
              android.graphics.Color.TRANSPARENT,
              android.graphics.Color.TRANSPARENT,
            ) { isDark },
        )
        onDispose {}
      }
      VaultLockTheme(
        appTheme = prefs.appTheme,
        followSystemTheme = prefs.followSystemTheme,
        customThemePalette = prefs.customThemePalette,
      ) {
        VaultLockRoot()
      }
    }
  }

  override fun onStart() {
    super.onStart()
    ScreenLockController.isMainActivityForeground = true
  }

  override fun onStop() {
    ScreenLockController.isMainActivityForeground = false
    super.onStop()
    if (!isChangingConfigurations && !AllowedLauncherActivity.isDrawerVisible) {
      val app = application as VaultLockApp
      val appContext = applicationContext
      val deferredLockPending = ScreenLockController.isDeferredScheduleLockPending()
      val systemInDark = AppIconManager.isSystemInDarkMode(appContext)
      CoroutineScope(Dispatchers.IO).launch {
        val repo = app.repository
        val prefs = repo.getPreferences()
        var triggeredDeferredLock = false
        if (deferredLockPending) {
          if (!prefs.delayScheduleLockUntilAppCloses) {
            ScreenLockController.setDeferredScheduleLockPending(false)
          } else {
            val active =
              LockEvaluator.evaluateActiveLock(
                lockSession = repo.getLockSession(),
                schedules = repo.getEnabledSchedules(),
                nowMillis = System.currentTimeMillis(),
                separateAllowlists = prefs.separateAllowlists,
                lockNowFilterMode = prefs.lockNowFilterMode,
                appLists = repo.getAppLists(),
                lockNowSelectedListId = prefs.lockNowAppListId,
                defaultAppListId = prefs.defaultAppListId,
                allowExtendedLockDuration = prefs.allowExtendedLockDuration,
              )
            if (active.activeSchedule != null && !active.isLockNowActive && !active.isBlocklistMode) {
              triggeredDeferredLock = true
              Handler(Looper.getMainLooper()).post {
                val locked =
                  ScreenLockController.tryConsumeAndTriggerDeferredScheduleLock(
                    context = appContext,
                    preferDeviceAdmin = prefs.preferDeviceAdminLock,
                    disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
                    cooldownMillis = prefs.cooldownMillis,
                  )
                if (locked) {
                  CoroutineScope(Dispatchers.IO).launch {
                    repo.recordLockLogTrigger(
                      activeState = active,
                      lockSession = repo.getLockSession(),
                      triggerKind = VaultLockRepository.LOG_TRIGGER_DEFERRED_CLOSE,
                      sourceEvent = VaultLockRepository.LOG_SOURCE_APP_CLOSED,
                      triggerPackage = appContext.packageName,
                      triggerAppLabel = "Allagí",
                      enforcementAction = "Screen Locked",
                      detail = "Locked on exit from Allagí (deferred schedule lock)",
                    )
                  }
                }
              }
            } else {
              ScreenLockController.setDeferredScheduleLockPending(false)
            }
          }
        }

        // Apply any deferred launcher icon update once the user leaves or closes the app.
        val desiredIcon =
          AppIconPreset.resolveActivePreset(
            themedIconEnabled = prefs.themedAppIconEnabled,
            appTheme = prefs.appTheme,
            followSystemTheme = prefs.followSystemTheme,
            systemInDarkTheme = systemInDark,
            customPalette = prefs.customThemePalette,
            customAppIconKey = prefs.customAppIconKey,
          )
        if (AppIconManager.needsLauncherIconUpdate(appContext, desiredIcon)) {
          if (triggeredDeferredLock) delay(200L)
          AppIconManager.applyLauncherIcon(appContext, desiredIcon)
        }
      }
    }
  }
}

@Composable
fun VaultLockRoot(viewModel: VaultLockViewModel = viewModel()) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val snackbarHostState = remember { SnackbarHostState() }

  val isAppLockActive = AccountabilityLockPolicy.isAppLockActive(uiState.preferences)
  var isAppUnlockedForSession by remember { mutableStateOf(false) }
  var wasAppLockActive by remember { mutableStateOf<Boolean?>(null) }

  LaunchedEffect(uiState.preferencesLoaded, isAppLockActive) {
    if (!uiState.preferencesLoaded) return@LaunchedEffect
    val previous = wasAppLockActive
    if (previous == null) {
      isAppUnlockedForSession = !isAppLockActive
    } else if (!isAppLockActive) {
      isAppUnlockedForSession = true
    } else if (!previous && isAppLockActive) {
      // User just turned on App Accountability Lock from inside the app — allow finishing setup
      // during this visit; next time they leave or reopen the app, the gate triggers.
      isAppUnlockedForSession = true
    }
    wasAppLockActive = isAppLockActive
  }

  val systemInDark = isSystemInDarkTheme()
  val activeLauncherIcon by viewModel.activeLauncherIcon.collectAsStateWithLifecycle()
  val iconRestartPromptPreset by viewModel.iconRestartPromptPreset.collectAsStateWithLifecycle()

  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> viewModel.refreshSystemStatus(context)
        Lifecycle.Event.ON_STOP -> {
          val changingConfigs = (context as? Activity)?.isChangingConfigurations == true
          if (!changingConfigs) {
            isAppUnlockedForSession = false
          }
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(Unit) {
    viewModel.messages.collect { message ->
      snackbarHostState.currentSnackbarData?.dismiss()
      if (message == "Settings saved") {
        val autoDismissJob =
          launch {
            delay(2000L)
            snackbarHostState.currentSnackbarData?.dismiss()
          }
        snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        autoDismissJob.cancel()
      } else {
        snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
      }
    }
  }

  val coroutineScope = rememberCoroutineScope()
  val pagerState = rememberPagerState(initialPage = 0) { NAV_ITEMS.size }
  var pageScrollResetTokens by rememberSaveable { mutableStateOf(IntArray(NAV_ITEMS.size)) }
  var lastSettledPage by rememberSaveable { mutableIntStateOf(pagerState.settledPage) }

  LaunchedEffect(pagerState) {
    snapshotFlow { pagerState.settledPage to pagerState.isScrollInProgress }
      .collect { (settled, scrolling) ->
        if (!scrolling && settled != lastSettledPage) {
          val updated = pageScrollResetTokens.copyOf()
          for (i in updated.indices) {
            if (i != settled) {
              updated[i] = updated[i] + 1
            }
          }
          pageScrollResetTokens = updated
          lastSettledPage = settled
        }
      }
  }

  val navigateToTab =
    remember(navController, pagerState, coroutineScope) {
      { route: String ->
        val targetIndex = NAV_ITEMS.indexOfFirst { it.route == route }.takeIf { it >= 0 } ?: 0
        val currentBaseRoute = navController.currentDestination?.route?.substringBefore("?")
        if (currentBaseRoute != ROUTE_MAIN_TABS) {
          navController.popBackStack(ROUTE_MAIN_TABS, inclusive = false)
          coroutineScope.launch { pagerState.scrollToPage(targetIndex) }
        } else if (pagerState.currentPage != targetIndex || pagerState.targetPage != targetIndex) {
          coroutineScope.launch { pagerState.scrollToPage(targetIndex) }
        }
      }
    }
  var showTutorialWalkthrough by remember { mutableStateOf(false) }
  var dismissFirstLaunchPrompt by remember { mutableStateOf(false) }
  var dismissEnforcementPrompt by remember { mutableStateOf(false) }
  var returnToWikiTabIndex by rememberSaveable { mutableIntStateOf(-1) }
  var pendingSettingsHighlightKey by rememberSaveable { mutableStateOf<String?>(null) }

  val openWikiScreen =
    remember(navController) {
      {
        returnToWikiTabIndex = -1
        navController.navigate(ROUTE_WIKI) {
          launchSingleTop = true
          restoreState = true
        }
      }
    }

  val openSetupScreen =
    remember(navController) {
      {
        navController.navigate(ROUTE_SETUP) { launchSingleTop = true }
      }
    }

  val openCosmeticsScreen: (String?) -> Unit =
    remember(navController) {
      { scrollTo ->
        val encoded = scrollTo?.takeIf { it.isNotBlank() }?.let(Uri::encode)
        val route =
          if (encoded != null) "$ROUTE_COSMETICS_SETTINGS?scrollTo=$encoded"
          else ROUTE_COSMETICS_SETTINGS
        navController.navigate(route) { launchSingleTop = true }
      }
    }

  val openAdvancedSettingsScreen: (String?) -> Unit =
    remember(navController) {
      { scrollTo ->
        val encoded = scrollTo?.takeIf { it.isNotBlank() }?.let(Uri::encode)
        val route =
          if (encoded != null) "$ROUTE_ADVANCED_SETTINGS?scrollTo=$encoded"
          else ROUTE_ADVANCED_SETTINGS
        navController.navigate(route) { launchSingleTop = true }
      }
    }

  val openAccountabilitySettingsScreen: (String?, Boolean) -> Unit =
    remember(navController) {
      { scrollTo, preUnlocked ->
        val params = buildList {
          val encoded = scrollTo?.takeIf { it.isNotBlank() }?.let(Uri::encode)
          if (encoded != null) add("scrollTo=$encoded")
          if (preUnlocked) add("preUnlocked=true")
        }
        val route =
          if (params.isEmpty()) ROUTE_ACCOUNTABILITY_LOCK
          else "$ROUTE_ACCOUNTABILITY_LOCK?${params.joinToString("&")}"
        navController.navigate(route) { launchSingleTop = true }
      }
    }

  val openDrawerOrganizerScreen: (Long?, String?) -> Unit =
    remember(navController) {
      { listId, scrollTo ->
        val params = buildList {
          if (listId != null && listId > 0L) add("listId=$listId")
          val encoded = scrollTo?.takeIf { it.isNotBlank() }?.let(Uri::encode)
          if (encoded != null) add("scrollTo=$encoded")
        }
        val route =
          if (params.isEmpty()) ROUTE_DRAWER_ORGANIZER
          else "$ROUTE_DRAWER_ORGANIZER?${params.joinToString("&")}"
        navController.navigate(route) { launchSingleTop = true }
      }
    }

  val showShortMessage: (String) -> Unit =
    remember(coroutineScope, snackbarHostState) {
      { msg ->
        coroutineScope.launch {
          snackbarHostState.currentSnackbarData?.dismiss()
          snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
      }
    }

  val showAppLockGate = uiState.preferencesLoaded && isAppLockActive && !isAppUnlockedForSession

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp
    val baseRoute = currentDestination?.route?.substringBefore("?")
    val showTopLevelNav =
      baseRoute !in
        setOf(
          ROUTE_SETUP,
          ROUTE_DRAWER_ORGANIZER,
          ROUTE_CHANGELOG,
          ROUTE_WIKI,
          ROUTE_PRIVACY_POLICY,
          ROUTE_COSMETICS_SETTINGS,
          ROUTE_ADVANCED_SETTINGS,
          ROUTE_ACCOUNTABILITY_LOCK,
          ROUTE_LOCK_EVENT_LOG,
          ROUTE_STATS_APP_FILTER,
        )

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = {
        SnackbarHost(hostState = snackbarHostState) { data ->
          val isSavedConfirmation = data.visuals.message == "Settings saved"
          Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color =
                if (isSavedConfirmation) {
                  MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f)
                } else {
                  MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f)
                },
              contentColor =
                if (isSavedConfirmation) {
                  MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                  MaterialTheme.colorScheme.onSurface
                },
              border =
                BorderStroke(
                  width = 1.dp,
                  color =
                    if (isSavedConfirmation) {
                      MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                    } else {
                      MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                    },
                ),
              tonalElevation = 2.dp,
              shadowElevation = 3.dp,
              modifier = Modifier.testTag("snackbar_pill"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
              ) {
                if (isSavedConfirmation) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(15.dp),
                  )
                }
                Text(
                  text = data.visuals.message,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Medium,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      },
      bottomBar = {
        if (!useNavRail && showTopLevelNav) {
          NavigationBar {
            NAV_ITEMS.forEachIndexed { index, item ->
              val selected = pagerState.currentPage == index
              val showSetupBadge =
                item.route == ROUTE_SETTINGS && !uiState.systemStatus.canEnforceLock
              NavigationBarItem(
                selected = selected,
                onClick = {
                  returnToWikiTabIndex = -1
                  navigateToTab(item.route)
                },
                icon = {
                  BadgedBox(
                    badge = {
                      if (showSetupBadge) {
                        Badge(containerColor = MaterialTheme.colorScheme.error)
                      }
                    }
                  ) {
                    Icon(
                      imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                      contentDescription = item.label,
                    )
                  }
                },
                label = {
                  SingleLineFitText(text = item.label)
                },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useNavRail && showTopLevelNav) {
          NavigationRail {
            NAV_ITEMS.forEachIndexed { index, item ->
              val selected = pagerState.currentPage == index
              val showSetupBadge =
                item.route == ROUTE_SETTINGS && !uiState.systemStatus.canEnforceLock
              NavigationRailItem(
                selected = selected,
                onClick = {
                  returnToWikiTabIndex = -1
                  navigateToTab(item.route)
                },
                icon = {
                  BadgedBox(
                    badge = {
                      if (showSetupBadge) {
                        Badge(containerColor = MaterialTheme.colorScheme.error)
                      }
                    }
                  ) {
                    Icon(
                      imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                      contentDescription = item.label,
                    )
                  }
                },
                label = { SingleLineFitText(text = item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = ROUTE_MAIN_TABS,
          enterTransition = {
            fadeIn(tween(220, easing = FastOutSlowInEasing)) +
              slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                initialOffset = { it / 14 },
              )
          },
          exitTransition = { fadeOut(tween(150)) },
          popEnterTransition = {
            fadeIn(tween(220, easing = FastOutSlowInEasing)) +
              slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                initialOffset = { it / 14 },
              )
          },
          popExitTransition = { fadeOut(tween(150)) },
          modifier = Modifier.fillMaxSize(),
        ) {
          composable(ROUTE_MAIN_TABS) {
            var hasReachedWikiTab by remember(returnToWikiTabIndex) { mutableStateOf(false) }
            LaunchedEffect(pagerState.currentPage, returnToWikiTabIndex) {
              if (returnToWikiTabIndex >= 0) {
                if (pagerState.currentPage == returnToWikiTabIndex) {
                  hasReachedWikiTab = true
                } else if (hasReachedWikiTab) {
                  returnToWikiTabIndex = -1
                }
              }
            }
            BackHandler(enabled = returnToWikiTabIndex >= 0 || pagerState.currentPage != 0) {
              if (returnToWikiTabIndex >= 0) {
                openWikiScreen()
              } else {
                coroutineScope.launch { pagerState.scrollToPage(0) }
              }
            }
            Column(modifier = Modifier.fillMaxSize()) {
              if (returnToWikiTabIndex >= 0) {
                Box(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Surface(
                    onClick = openWikiScreen,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier =
                      Modifier.widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("return_to_wiki_banner"),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                      ) {
                        Icon(
                          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                          contentDescription = "Back to App Wiki",
                          tint = MaterialTheme.colorScheme.onPrimaryContainer,
                          modifier = Modifier.size(18.dp),
                        )
                        Icon(
                          imageVector = Icons.Filled.MenuBook,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(16.dp),
                        )
                        Text(
                          text = "Back to App Wiki",
                          style = MaterialTheme.typography.labelLarge,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onPrimaryContainer,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      IconButton(
                        onClick = { returnToWikiTabIndex = -1 },
                        modifier = Modifier.testTag("dismiss_return_to_wiki_button"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Close,
                          contentDescription = "Dismiss back to wiki bar",
                          tint = MaterialTheme.colorScheme.onPrimaryContainer,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                    }
                  }
                }
              }
              HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                key = { NAV_ITEMS[it].route },
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("main_tabs_pager"),
              ) { page ->
              when (NAV_ITEMS[page].route) {
                ROUTE_LOCK_NOW ->
                  LockNowScreen(
                    uiState = uiState,
                    onDurationChange = viewModel::setDurationMinutes,
                    onSelectLockNowList = viewModel::setLockNowAppListId,
                    onCreateAppList = viewModel::createAppList,
                    onVerifyAndUpdateAppList = viewModel::verifyAndUpdateAppList,
                    onStartLockNow = viewModel::startLockNowSession,
                    onRelockScreenNow = viewModel::relockScreenNow,
                    onCancelPreLockCountdown = viewModel::cancelPreLockCountdown,
                    onLockImmediatelySkipCountdown = viewModel::lockImmediatelySkipCountdown,
                    onExtendActiveLockNow = viewModel::extendActiveLockNow,
                    onConfirmFirstLockAndStart = viewModel::confirmFirstLockAndStartLockNow,
                    onSetWarnZeroAllowedApps = viewModel::setWarnZeroAllowedApps,
                    onCancelLockNowFree = viewModel::cancelLockNowSession,
                    onVerifyAndCancelLockNow = viewModel::verifyAndCancelLockNow,
                    onVerifyAndDeactivateAll = viewModel::verifyAndDeactivateAll,
                    onOpenSetup = openSetupScreen,
                    onOpenAllowlist = { navigateToTab(ROUTE_ALLOWLIST) },
                    onOpenAdvancedSettings = { openAdvancedSettingsScreen(null) },
                    onOpenDrawerOrganizer = { listId -> openDrawerOrganizerScreen(listId, null) },
                    onDismissNoPasswordNotice = { viewModel.setHasDismissedNoPasswordNotice(true) },
                    scrollResetToken = pageScrollResetTokens[page],
                  )
                ROUTE_SCHEDULES ->
                  SchedulesScreen(
                    uiState = uiState,
                    onSaveSchedule = viewModel::saveSchedule,
                    onToggleSchedule = viewModel::toggleScheduleEnabled,
                    onDeleteSchedule = viewModel::deleteSchedule,
                    onVerifyAndToggleSchedule = viewModel::verifyAndToggleSchedule,
                    onVerifyAndSaveSchedule = viewModel::verifyAndSaveSchedule,
                    onVerifyAndDeleteSchedule = viewModel::verifyAndDeleteSchedule,
                    onVerifyAndDeactivateAll = viewModel::verifyAndDeactivateAll,
                    onCreateAppList = { name, isBlocklistMode, packages, setAsDefault, onCreated ->
                      viewModel.createAppList(
                        name = name,
                        isBlocklistMode = isBlocklistMode,
                        packages = packages,
                        setAsDefault = setAsDefault,
                        assignToLockNow = false,
                        onCreated = onCreated,
                      )
                    },
                    onVerifyAndUpdateAppList = viewModel::verifyAndUpdateAppList,
                    onMarkFirstLockConfirmed = viewModel::markFirstLockConfirmed,
                    onSetWarnZeroAllowedApps = viewModel::setWarnZeroAllowedApps,
                    onOpenSetup = openSetupScreen,
                    onOpenAdvancedSettings = { openAdvancedSettingsScreen(null) },
                    onOpenDrawerOrganizer = { listId -> openDrawerOrganizerScreen(listId, null) },
                    scrollResetToken = pageScrollResetTokens[page],
                  )
                ROUTE_ALLOWLIST ->
                  AllowlistScreen(
                    uiState = uiState,
                    onCreateList = { name, isBlocklistMode, packages, setAsDefault, onCreated ->
                      viewModel.createAppList(
                        name = name,
                        isBlocklistMode = isBlocklistMode,
                        packages = packages,
                        setAsDefault = setAsDefault,
                        onCreated = onCreated,
                      )
                    },
                    onVerifyAndUpdateList = viewModel::verifyAndUpdateAppList,
                    onVerifyAndDeleteList = viewModel::verifyAndDeleteAppList,
                    onSetDefaultList = viewModel::setDefaultAppListId,
                    onVerifyAndSetDefaultList = viewModel::verifyAndSetDefaultAppListId,
                    onOpenDrawerOrganizer = { listId -> openDrawerOrganizerScreen(listId, null) },
                    scrollResetToken = pageScrollResetTokens[page],
                  )
                ROUTE_STATS ->
                  StatsScreen(
                    uiState = uiState,
                    onSelectUsageRange = viewModel::selectUsageRange,
                    onSelectChartDays = viewModel::setStatsChartDays,
                    onSetUsageBaselineWindowDays = viewModel::setUsageBaselineWindowDays,
                    onResetUsageTracking = viewModel::resetUsageTracking,
                    onOpenStatsAppFilter = {
                      navController.navigate(ROUTE_STATS_APP_FILTER) { launchSingleTop = true }
                    },
                    scrollResetToken = pageScrollResetTokens[page],
                  )
                ROUTE_SETTINGS ->
                  SettingsScreen(
                    uiState = uiState,
                    onOpenCosmetics = openCosmeticsScreen,
                    onOpenDrawerOrganizer = openDrawerOrganizerScreen,
                    onOpenAdvancedSettings = openAdvancedSettingsScreen,
                    onOpenAccountabilitySettings = { scrollTo ->
                      openAccountabilitySettingsScreen(scrollTo, false)
                    },
                    onExportBackup = { uri -> viewModel.exportBackupToUri(context, uri) },
                    onImportBackup = { uri -> viewModel.importBackupFromUri(context, uri) },
                    onVerifyAndImportBackup = { uri, pwd, cb ->
                      viewModel.verifyAndImportBackupFromUri(context, uri, pwd, cb)
                    },
                    onShowMessage = showShortMessage,
                    onOpenSetup = openSetupScreen,
                    onOpenChangelog = {
                      navController.navigate(ROUTE_CHANGELOG) { launchSingleTop = true }
                    },
                    onOpenPrivacyPolicy = {
                      navController.navigate(ROUTE_PRIVACY_POLICY) { launchSingleTop = true }
                    },
                    onOpenWiki = openWikiScreen,
                    initialHighlightCardKey = pendingSettingsHighlightKey,
                    onConsumeInitialHighlight = { pendingSettingsHighlightKey = null },
                    scrollResetToken = pageScrollResetTokens[page],
                  )
              }
            }
            }
          }
          composable(ROUTE_SETUP) {
            val requiresSetupGate =
              AccountabilityLockPolicy.requiresAccountabilityForSetupScreen(uiState.preferences)
            var setupUnlocked by remember { mutableStateOf(!requiresSetupGate) }
            LaunchedEffect(requiresSetupGate) {
              if (!requiresSetupGate) setupUnlocked = true
            }
            if (requiresSetupGate && !setupUnlocked) {
              AccountabilityPasswordGateScreen(
                title = "Device Setup Locked",
                subtitle =
                  "Accountability Lock is active. Enter your Accountability Password to open Device Setup & Permissions.",
                confirmLabel = "Open Device Setup",
                showBackButton = true,
                onBack = { navController.popBackStack() },
                onVerifyPassword = viewModel::verifyAccountabilityPassword,
                onUnlocked = { setupUnlocked = true },
                testTagPrefix = "setup_accountability_gate",
              )
            } else {
              SetupScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onRefreshStatus = { viewModel.refreshSystemStatus(context) },
                onVerifyPassword = viewModel::verifyPassword,
                onOpenWiki = openWikiScreen,
              )
            }
          }
          composable(
            route = "$ROUTE_COSMETICS_SETTINGS?scrollTo={scrollTo}",
            arguments =
              listOf(
                navArgument("scrollTo") {
                  type = NavType.StringType
                  nullable = true
                  defaultValue = null
                }
              ),
          ) { backStackEntry ->
            CosmeticsSettingsScreen(
              uiState = uiState,
              onBack = { navController.popBackStack() },
              onSetDrawerSortMode = viewModel::setDrawerSortMode,
              onSetFloatingDrawerButtonEnabled = viewModel::setFloatingDrawerButtonEnabled,
              onOpenDrawerOrganizer = { openDrawerOrganizerScreen(null, null) },
              onSetAppTheme = { theme -> viewModel.setAppTheme(theme, systemInDark) },
              onSetFollowSystemTheme = { enabled ->
                viewModel.setFollowSystemTheme(enabled, systemInDark)
              },
              onSetCustomThemePalette = { palette ->
                viewModel.setCustomThemePalette(palette, systemInDarkTheme = systemInDark)
              },
              onSetThemedAppIconEnabled = viewModel::setThemedAppIconEnabled,
              onSetCustomAppIconKey = viewModel::setCustomAppIconKey,
              appliedLauncherPreset = activeLauncherIcon,
              onRestartToApplyIcon = {
                val activity = context as? Activity
                if (activity != null) {
                  viewModel.applyPendingIconNowAndRestart(activity, systemInDark)
                }
              },
              onAddCustomDurationPreset = viewModel::addCustomDurationPreset,
              onRemoveCustomDurationPreset = viewModel::removeCustomDurationPreset,
              onResetCustomDurationPresets = viewModel::resetCustomDurationPresets,
              onShowMessage = showShortMessage,
              scrollTo = backStackEntry.arguments?.getString("scrollTo"),
              onNotifySettingsSaved = viewModel::notifySettingsSaved,
            )
          }
          composable(
            route = "$ROUTE_ADVANCED_SETTINGS?scrollTo={scrollTo}",
            arguments =
              listOf(
                navArgument("scrollTo") {
                  type = NavType.StringType
                  nullable = true
                  defaultValue = null
                }
              ),
          ) { backStackEntry ->
            val requiresAdvancedGate =
              AccountabilityLockPolicy.requiresAccountabilityForAdvancedSettings(
                uiState.preferences
              )
            var advancedUnlocked by remember { mutableStateOf(!requiresAdvancedGate) }
            var hadAdvancedGate by remember { mutableStateOf(requiresAdvancedGate) }
            LaunchedEffect(requiresAdvancedGate) {
              if (!requiresAdvancedGate) {
                advancedUnlocked = true
              } else if (!hadAdvancedGate) {
                // Keep unlocked during the initial visit where the user first sets the password;
                // leaving Advanced Settings immediately resets this route state and re-locks it.
                advancedUnlocked = true
              }
              hadAdvancedGate = requiresAdvancedGate
            }
            if (requiresAdvancedGate && !advancedUnlocked) {
              AccountabilityPasswordGateScreen(
                title = "Advanced Settings Locked",
                subtitle =
                  "App Accountability Lock is active. Enter your Accountability Password to view or edit Advanced Settings. It will re-lock as soon as you exit.",
                confirmLabel = "Unlock Advanced Settings",
                showBackButton = true,
                onBack = { navController.popBackStack() },
                onVerifyPassword = viewModel::verifyAccountabilityPassword,
                onUnlocked = { advancedUnlocked = true },
                testTagPrefix = "advanced_accountability_gate",
              )
            } else {
              val unlockedViaAppGate = requiresAdvancedGate && advancedUnlocked
              AdvancedSettingsScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onOpenSetup = openSetupScreen,
                onSetAllowExtendedLockDuration = viewModel::setAllowExtendedLockDuration,
                onVerifyAndDisableExtendedLockDuration =
                  viewModel::verifyAndDisableExtendedLockDuration,
                onSetAllowEmergencyAndKeyboards = viewModel::setAllowEmergencyAndKeyboards,
                onVerifyAndEnableEmergencyAndKeyboards = { pwd, cb ->
                  viewModel.verifyAndSetAllowEmergencyAndKeyboards(true, pwd, cb)
                },
                onSetDisableFaceUnlockWhileLocked = viewModel::setDisableFaceUnlockWhileLocked,
                onSetGuardAndroidSettings = viewModel::setGuardAndroidSettings,
                onSetPreLockDelaySeconds = viewModel::setPreLockDelaySeconds,
                onSetWarnZeroAllowedApps = viewModel::setWarnZeroAllowedApps,
                onSetLockAtScheduleStart = viewModel::setLockAtScheduleStart,
                onSetDelayScheduleLockUntilAppCloses =
                  viewModel::setDelayScheduleLockUntilAppCloses,
                onSetRequirePasswordToDisableActiveSchedule =
                  viewModel::setRequirePasswordToDisableActiveSchedule,
                onVerifyAndDisableActiveSchedulePassword = { pwd, cb ->
                  viewModel.verifyAndSetRequirePasswordToDisableActiveSchedule(false, pwd, cb)
                },
                onSetPreferDeviceAdminLock = viewModel::setPreferDeviceAdminLock,
                onSetCooldownMillis = viewModel::setCooldownMillis,
                onSetBlocklistBlockAction = viewModel::setBlocklistBlockAction,
                onSetAllowUnprotectedBlockedPopupDeactivate =
                  viewModel::setAllowUnprotectedBlockedPopupDeactivate,
                onSetTimeFormatPreference = viewModel::setTimeFormatPreference,
                onSetOrChangeDeactivationPassword = viewModel::setOrChangeDeactivationPassword,
                onDisableDeactivationPassword = viewModel::disableDeactivationPassword,
                isAdvancedUnlockedViaAppLockGate = unlockedViaAppGate,
                onOpenAccountabilitySettings = {
                  openAccountabilitySettingsScreen(null, unlockedViaAppGate)
                },
                onSetAccountabilityLockEnabled = viewModel::setAccountabilityLockEnabled,
                onVerifyAndDisableAccountabilityLock =
                  viewModel::verifyAndDisableAccountabilityLock,
                onVerifyAccountabilityPassword = viewModel::verifyAccountabilityPassword,
                scrollTo = backStackEntry.arguments?.getString("scrollTo"),
                onNotifySettingsSaved = viewModel::notifySettingsSaved,
                onOpenLockEventLog = {
                  navController.navigate(ROUTE_LOCK_EVENT_LOG) { launchSingleTop = true }
                },
              )
            }
          }
          composable(
            route = "$ROUTE_ACCOUNTABILITY_LOCK?scrollTo={scrollTo}&preUnlocked={preUnlocked}",
            arguments =
              listOf(
                navArgument("scrollTo") {
                  type = NavType.StringType
                  nullable = true
                  defaultValue = null
                },
                navArgument("preUnlocked") {
                  type = NavType.BoolType
                  defaultValue = false
                },
              ),
          ) { backStackEntry ->
            val preUnlocked = backStackEntry.arguments?.getBoolean("preUnlocked") ?: false
            val requiresPageGate =
              AccountabilityLockPolicy.requiresAccountabilityForAccountabilityPage(
                uiState.preferences
              )
            val skipGateFromAppLockVisit =
              preUnlocked && AccountabilityLockPolicy.isAppLockActive(uiState.preferences)
            var pageUnlocked by remember {
              mutableStateOf(!requiresPageGate || skipGateFromAppLockVisit)
            }
            var hadPageGate by remember { mutableStateOf(requiresPageGate) }
            LaunchedEffect(requiresPageGate) {
              if (!requiresPageGate) {
                pageUnlocked = true
              } else if (!hadPageGate) {
                // Keep unlocked during the initial visit where the user first sets their password;
                // exiting immediately destroys this route state and re-locks the page.
                pageUnlocked = true
              }
              hadPageGate = requiresPageGate
            }
            if (requiresPageGate && !pageUnlocked) {
              AccountabilityPasswordGateScreen(
                title = "Accountability Lock Settings",
                subtitle =
                  "Enter your Accountability Password to manage password settings, lock modes, and wrong-attempt cooldown delays. This page re-locks immediately when you exit.",
                confirmLabel = "Unlock Settings",
                showBackButton = true,
                onBack = { navController.popBackStack() },
                onVerifyPassword = viewModel::verifyAccountabilityPassword,
                onUnlocked = { pageUnlocked = true },
                testTagPrefix = "accountability_page_gate",
              )
            } else {
              AccountabilityLockScreen(
                preferences = uiState.preferences,
                onBack = { navController.popBackStack() },
                onSetAccountabilityLockEnabled = viewModel::setAccountabilityLockEnabled,
                onSetAppAccountabilityLockEnabled = viewModel::setAppAccountabilityLockEnabled,
                onSetScheduleAccountabilityLockEnabled =
                  viewModel::setScheduleAccountabilityLockEnabled,
                onSetPauseDeactivationPasswordForAppLock =
                  viewModel::setPauseDeactivationPasswordForAppLock,
                onSetBlockDeactivationPasswordForSchedules =
                  viewModel::setBlockDeactivationPasswordForSchedules,
                onSetAccountabilityCooldownConfig = viewModel::setAccountabilityCooldownConfig,
                onCheckMatchesDeactivationPassword = viewModel::checkMatchesDeactivationPassword,
                onSetOrChangeAccountabilityPassword = viewModel::setOrChangeAccountabilityPassword,
                onRemoveAccountabilityPassword = viewModel::removeAccountabilityPassword,
                scrollTo = backStackEntry.arguments?.getString("scrollTo"),
                onNotifySettingsSaved = viewModel::notifySettingsSaved,
              )
            }
          }
          composable(ROUTE_LOCK_EVENT_LOG) {
            LockEventLogScreen(
              uiState = uiState,
              onBack = { navController.popBackStack() },
              onClearLog = viewModel::clearLockLog,
            )
          }
          composable(
            route = "$ROUTE_DRAWER_ORGANIZER?listId={listId}&scrollTo={scrollTo}",
            arguments =
              listOf(
                navArgument("listId") {
                  type = NavType.LongType
                  defaultValue = -1L
                },
                navArgument("scrollTo") {
                  type = NavType.StringType
                  nullable = true
                  defaultValue = null
                },
              ),
          ) { backStackEntry ->
            DrawerOrganizerScreen(
              uiState = uiState,
              onBack = { navController.popBackStack() },
              onOpenAllowlist = { navigateToTab(ROUTE_ALLOWLIST) },
              onSetListSortMode = viewModel::setAppListDrawerSortMode,
              onCreateFolder = viewModel::createDrawerFolder,
              onRenameFolder = viewModel::renameDrawerFolder,
              onSetFolderHidden = viewModel::setDrawerFolderHidden,
              onDeleteFolder = viewModel::deleteDrawerFolder,
              onMoveTopLevelItem = viewModel::moveTopLevelDrawerItem,
              onSetAppHidden = viewModel::setDrawerAppHidden,
              onSetAppFolder = viewModel::setDrawerAppFolder,
              onMoveApp = viewModel::moveDrawerApp,
              onVerifyAndUpdateAppList = viewModel::verifyAndUpdateAppList,
              initialListId =
                backStackEntry.arguments?.getLong("listId")?.takeIf { it > 0L },
              scrollTo = backStackEntry.arguments?.getString("scrollTo"),
              onNotifySettingsSaved = viewModel::notifySettingsSaved,
            )
          }
          composable(ROUTE_CHANGELOG) {
            ChangelogScreen(onBack = { navController.popBackStack() })
          }
          composable(ROUTE_WIKI) {
            WikiScreen(
              onBack = { navController.popBackStack() },
              onNavigateDestination = { destination ->
                when (destination) {
                  WikiDestination.Setup -> openSetupScreen()
                  is WikiDestination.Cosmetics -> openCosmeticsScreen(destination.scrollTo)
                  is WikiDestination.DrawerOrganizer ->
                    openDrawerOrganizerScreen(null, destination.scrollTo)
                  is WikiDestination.AdvancedSettings ->
                    openAdvancedSettingsScreen(destination.scrollTo)
                  is WikiDestination.AccountabilityLock ->
                    openAccountabilitySettingsScreen(destination.scrollTo, false)
                  WikiDestination.LockEventLog ->
                    navController.navigate(ROUTE_LOCK_EVENT_LOG) { launchSingleTop = true }
                  WikiDestination.StatsAppFilter ->
                    navController.navigate(ROUTE_STATS_APP_FILTER) { launchSingleTop = true }
                  WikiDestination.Changelog ->
                    navController.navigate(ROUTE_CHANGELOG) { launchSingleTop = true }
                  WikiDestination.PrivacyPolicy ->
                    navController.navigate(ROUTE_PRIVACY_POLICY) { launchSingleTop = true }
                  is WikiDestination.MainTab -> {
                    val targetIdx =
                      NAV_ITEMS.indexOfFirst { it.route == destination.routeKey }
                        .takeIf { it >= 0 } ?: 0
                    pendingSettingsHighlightKey =
                      if (destination.routeKey == ROUTE_SETTINGS) destination.highlightCardKey
                      else null
                    returnToWikiTabIndex = targetIdx
                    coroutineScope.launch { pagerState.scrollToPage(targetIdx) }
                    navController.popBackStack(
                      route = ROUTE_MAIN_TABS,
                      inclusive = false,
                      saveState = true,
                    )
                  }
                }
              },
            )
          }
          composable(ROUTE_PRIVACY_POLICY) {
            PrivacyPolicyScreen(onBack = { navController.popBackStack() })
          }
          composable(ROUTE_STATS_APP_FILTER) {
            StatsAppFilterScreen(
              uiState = uiState,
              onBack = { navController.popBackStack() },
              onSetAppIncluded = viewModel::setStatsAppIncluded,
              onResetAllIncluded = viewModel::resetStatsExcludedApps,
              onNotifySettingsSaved = viewModel::notifySettingsSaved,
            )
          }
        }
      }
    }

    if (!uiState.preferencesLoaded) {
      Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {}
    } else if (showAppLockGate) {
      AccountabilityPasswordGateScreen(
        title = "Allagí is Locked",
        subtitle =
          "App Accountability Lock is enabled. Enter your Accountability Password before using Allagí.",
        badgeText = "APP ACCOUNTABILITY LOCK",
        confirmLabel = "Unlock Allagí",
        showBackButton = false,
        onBack = { (context as? Activity)?.moveTaskToBack(true) },
        onVerifyPassword = viewModel::verifyAccountabilityPassword,
        onUnlocked = { isAppUnlockedForSession = true },
        testTagPrefix = "app_accountability_gate",
      )
    }
  }

  val showWelcomePrompt =
    uiState.preferencesLoaded &&
      !showAppLockGate &&
      !uiState.preferences.hasSeenTutorialPrompt &&
      !dismissFirstLaunchPrompt &&
      !showTutorialWalkthrough

  if (showWelcomePrompt) {
    WelcomeTutorialPromptDialog(
      onConfirmTutorialYes = {
        dismissFirstLaunchPrompt = true
        viewModel.setHasSeenTutorialPrompt(true)
        showTutorialWalkthrough = true
      },
      onDeclineTutorialNo = {
        dismissFirstLaunchPrompt = true
        viewModel.setHasSeenTutorialPrompt(true)
      },
    )
  }

  if (showTutorialWalkthrough) {
    AppTutorialDialog(
      onDismiss = { showTutorialWalkthrough = false },
      onOpenWiki = openWikiScreen,
    )
  }

  val showEnforcementSetupDialog =
    uiState.preferencesLoaded &&
      !showAppLockGate &&
      uiState.preferences.hasSeenTutorialPrompt &&
      !uiState.preferences.hasConfiguredInitialEnforcement &&
      !showTutorialWalkthrough &&
      !dismissEnforcementPrompt

  if (showEnforcementSetupDialog) {
    InitialLockSettingsDialog(
      initialPreferences = uiState.preferences,
      isDeviceAdminEnabled = uiState.systemStatus.isDeviceAdminEnabled,
      onSaveSettings = {
        allowEmergencyAndKeyboards,
        disableFaceUnlockWhileLocked,
        guardAndroidSettings,
        lockAtScheduleStart,
        delayScheduleLockUntilAppCloses,
        warnZeroAllowedApps,
        preLockDelaySeconds ->
        dismissEnforcementPrompt = true
        viewModel.saveInitialLockSettings(
          allowEmergencyAndKeyboards = allowEmergencyAndKeyboards,
          disableFaceUnlockWhileLocked = disableFaceUnlockWhileLocked,
          guardAndroidSettings = guardAndroidSettings,
          lockAtScheduleStart = lockAtScheduleStart,
          delayScheduleLockUntilAppCloses = delayScheduleLockUntilAppCloses,
          warnZeroAllowedApps = warnZeroAllowedApps,
          preLockDelaySeconds = preLockDelaySeconds,
        )
      },
      onOpenSetup = {
        dismissEnforcementPrompt = true
        openSetupScreen()
      },
      onKeepDefaults = {
        dismissEnforcementPrompt = true
        viewModel.markInitialEnforcementConfigured()
      },
    )
  }

  val pendingPromptIcon = iconRestartPromptPreset
  if (pendingPromptIcon != null && !showAppLockGate) {
    IconRestartPromptDialog(
      targetPreset = pendingPromptIcon,
      onRestartNow = {
        val activity = context as? Activity
        if (activity != null) {
          viewModel.applyPendingIconNowAndRestart(activity, systemInDark)
        } else {
          viewModel.dismissIconRestartPrompt()
        }
      },
      onLater = { viewModel.dismissIconRestartPrompt() },
    )
  }
}

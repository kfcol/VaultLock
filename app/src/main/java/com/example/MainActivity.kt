package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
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
import com.example.ui.screens.StatsScreen
import android.os.Handler
import android.os.Looper
import com.example.data.VaultLockRepository
import com.example.domain.LockEvaluator
import com.example.service.ScreenLockController
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.screens.LockEventLogScreen
import com.example.ui.theme.VaultLockTheme
import com.example.ui.theme.resolveIsDarkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val ROUTE_LOCK_NOW = "lock_now"
const val ROUTE_SCHEDULES = "schedules"
const val ROUTE_ALLOWLIST = "allowlist"
const val ROUTE_STATS = "stats"
const val ROUTE_SETUP = "setup"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_COSMETICS_SETTINGS = "cosmetics_settings"
const val ROUTE_ADVANCED_SETTINGS = "advanced_settings"
const val ROUTE_LOCK_EVENT_LOG = "lock_event_log"
const val ROUTE_DRAWER_ORGANIZER = "drawer_organizer"
const val ROUTE_CHANGELOG = "changelog"
const val ROUTE_PRIVACY_POLICY = "privacy_policy"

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
    if (
      !isChangingConfigurations &&
        ScreenLockController.isDeferredScheduleLockPending() &&
        !AllowedLauncherActivity.isDrawerVisible
    ) {
      val app = application as VaultLockApp
      val appContext = applicationContext
      CoroutineScope(Dispatchers.IO).launch {
        val repo = app.repository
        val prefs = repo.getPreferences()
        if (!prefs.delayScheduleLockUntilAppCloses) {
          ScreenLockController.setDeferredScheduleLockPending(false)
          return@launch
        }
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

  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemStatus(context)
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

  val navigateToTab =
    remember(navController) {
      { route: String ->
        navController.navigate(route) {
          popUpTo(navController.graph.findStartDestination().id) { saveState = true }
          launchSingleTop = true
          restoreState = true
        }
      }
    }

  val coroutineScope = rememberCoroutineScope()
  var showTutorialWalkthrough by remember { mutableStateOf(false) }
  var dismissFirstLaunchPrompt by remember { mutableStateOf(false) }
  var dismissEnforcementPrompt by remember { mutableStateOf(false) }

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

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp
    val baseRoute = currentDestination?.route?.substringBefore("?")
    val showTopLevelNav =
      baseRoute !in
        setOf(
          ROUTE_SETUP,
          ROUTE_DRAWER_ORGANIZER,
          ROUTE_CHANGELOG,
          ROUTE_PRIVACY_POLICY,
          ROUTE_COSMETICS_SETTINGS,
          ROUTE_ADVANCED_SETTINGS,
          ROUTE_LOCK_EVENT_LOG,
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
            NAV_ITEMS.forEach { item ->
              val selected =
                currentDestination?.hierarchy?.any { it.route == item.route } == true
              val showSetupBadge =
                item.route == ROUTE_SETTINGS && !uiState.systemStatus.canEnforceLock
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(item.route) },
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
            NAV_ITEMS.forEach { item ->
              val selected =
                currentDestination?.hierarchy?.any { it.route == item.route } == true
              val showSetupBadge =
                item.route == ROUTE_SETTINGS && !uiState.systemStatus.canEnforceLock
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(item.route) },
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
          startDestination = ROUTE_LOCK_NOW,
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
          composable(ROUTE_LOCK_NOW) {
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
            )
          }
          composable(ROUTE_SCHEDULES) {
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
            )
          }
          composable(ROUTE_ALLOWLIST) {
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
              onOpenDrawerOrganizer = { listId -> openDrawerOrganizerScreen(listId, null) },
            )
          }
          composable(ROUTE_STATS) {
            StatsScreen(
              uiState = uiState,
              onSelectUsageRange = viewModel::refreshUsageStats,
              onSetUsageBaselineWindowDays = viewModel::setUsageBaselineWindowDays,
              onResetUsageTracking = viewModel::resetUsageTracking,
            )
          }
          composable(ROUTE_SETUP) {
            SetupScreen(
              uiState = uiState,
              onBack = { navController.popBackStack() },
              onRefreshStatus = { viewModel.refreshSystemStatus(context) },
              onVerifyPassword = viewModel::verifyPassword,
              onReplayTutorial = { showTutorialWalkthrough = true },
            )
          }
          composable(ROUTE_SETTINGS) {
            SettingsScreen(
              uiState = uiState,
              onOpenCosmetics = openCosmeticsScreen,
              onOpenDrawerOrganizer = openDrawerOrganizerScreen,
              onOpenAdvancedSettings = openAdvancedSettingsScreen,
              onExportBackup = { uri -> viewModel.exportBackupToUri(context, uri) },
              onImportBackup = { uri -> viewModel.importBackupFromUri(context, uri) },
              onShowMessage = showShortMessage,
              onOpenSetup = openSetupScreen,
              onOpenChangelog = {
                navController.navigate(ROUTE_CHANGELOG) { launchSingleTop = true }
              },
              onOpenPrivacyPolicy = {
                navController.navigate(ROUTE_PRIVACY_POLICY) { launchSingleTop = true }
              },
              onReplayTutorial = { showTutorialWalkthrough = true },
            )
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
              onSetAppTheme = viewModel::setAppTheme,
              onSetFollowSystemTheme = viewModel::setFollowSystemTheme,
              onSetCustomThemePalette = { palette -> viewModel.setCustomThemePalette(palette) },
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
              onSetDelayScheduleLockUntilAppCloses = viewModel::setDelayScheduleLockUntilAppCloses,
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
              scrollTo = backStackEntry.arguments?.getString("scrollTo"),
              onNotifySettingsSaved = viewModel::notifySettingsSaved,
              onOpenLockEventLog = {
                navController.navigate(ROUTE_LOCK_EVENT_LOG) { launchSingleTop = true }
              },
            )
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
          composable(ROUTE_PRIVACY_POLICY) {
            PrivacyPolicyScreen(onBack = { navController.popBackStack() })
          }
        }
      }
    }
  }

  val showWelcomePrompt =
    uiState.preferencesLoaded &&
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
    AppTutorialDialog(onDismiss = { showTutorialWalkthrough = false })
  }

  val showEnforcementSetupDialog =
    uiState.preferencesLoaded &&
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
}

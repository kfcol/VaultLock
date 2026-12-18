package com.example

import android.content.Intent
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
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
import androidx.compose.material3.NavigationRailDefaults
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
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.ui.components.AppListEditorResult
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
import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.IntentFilter
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.core.content.ContextCompat
import com.example.data.VaultLockRepository
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.AccountabilityTokenCoordinator
import com.example.domain.AppIconManager
import com.example.domain.AppIconPreset
import com.example.domain.LockEvaluator
import com.example.domain.WikiDestination
import com.example.service.ContextTriggerMonitor
import com.example.service.ScreenLockController
import com.example.ui.components.AccountabilityPasswordGateScreen
import com.example.ui.components.IconRestartPromptDialog
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.screens.BlockedSettingsPagesScreen
import com.example.ui.screens.ContentFiltersScreen
import com.example.ui.screens.ContextTriggersScreen
import com.example.ui.screens.LockEventLogScreen
import com.example.ui.screens.PreferencesSettingsScreen
import com.example.ui.screens.SecurityAuditScreen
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
const val ROUTE_PREFERENCES_SETTINGS = "preferences_settings"
const val ROUTE_COSMETICS_SETTINGS = "cosmetics_settings"
const val ROUTE_ADVANCED_SETTINGS = "advanced_settings"
const val ROUTE_BLOCKED_SETTINGS_PAGES = "blocked_settings_pages"
const val ROUTE_ACCOUNTABILITY_LOCK = "accountability_lock"
const val ROUTE_LOCK_EVENT_LOG = "lock_event_log"
const val ROUTE_SECURITY_AUDIT = "security_audit"
const val ROUTE_CONTENT_FILTERS = "content_filters"
const val ROUTE_CONTEXT_TRIGGERS = "context_triggers"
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
  private var pendingCosmeticsScrollToState by mutableStateOf<String?>(null)
  private var pendingShortcutActionState by mutableStateOf<String?>(null)
  private var pendingTriggerBannerState by mutableStateOf<String?>(null)
  private var nfcAdapter: NfcAdapter? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    nfcAdapter = runCatching { NfcAdapter.getDefaultAdapter(this) }.getOrNull()
    if (savedInstanceState == null) {
      pendingCosmeticsScrollToState = AppIconManager.consumePendingCosmeticsReturn(this, intent)
      handleIncomingShortcutOrNfc(intent)
    }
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
        VaultLockRoot(
          pendingCosmeticsScrollTo = pendingCosmeticsScrollToState,
          onConsumePendingCosmeticsScrollTo = { pendingCosmeticsScrollToState = null },
          pendingShortcutAction = pendingShortcutActionState,
          onConsumePendingShortcutAction = { pendingShortcutActionState = null },
          pendingTriggerMessage = pendingTriggerBannerState,
          onConsumePendingTriggerMessage = { pendingTriggerBannerState = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    AppIconManager.consumePendingCosmeticsReturn(this, intent)?.let { target ->
      pendingCosmeticsScrollToState = target
    }
    handleIncomingShortcutOrNfc(intent)
  }

  override fun onResume() {
    super.onResume()
    val adapter = nfcAdapter ?: return
    runCatching {
      val flags =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE
        else 0
      val pi =
        PendingIntent.getActivity(
          this,
          0,
          Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
          flags,
        )
      val filters =
        arrayOf(
          IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED),
          IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED),
          IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED),
        )
      adapter.enableForegroundDispatch(this, pi, filters, null)
    }
  }

  override fun onPause() {
    super.onPause()
    nfcAdapter?.let { adapter ->
      runCatching { adapter.disableForegroundDispatch(this) }
    }
  }

  private fun handleIncomingShortcutOrNfc(intent: Intent?) {
    if (intent == null) return
    val shortcutAction =
      when (intent.action) {
        "com.example.action.SHORTCUT_QUICK_LOCK" -> "QUICK_LOCK"
        "com.example.action.SHORTCUT_DRAWER" -> "DRAWER"
        "com.example.action.SHORTCUT_STATS" -> "STATS"
        else -> intent.getStringExtra("extra_shortcut_action")
      }
    if (!shortcutAction.isNullOrBlank()) {
      if (shortcutAction == "DRAWER") {
        startActivity(
          Intent(this, AllowedLauncherActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
      } else {
        pendingShortcutActionState = shortcutAction
      }
    }

    val action = intent.action
    if (
      action == NfcAdapter.ACTION_TAG_DISCOVERED ||
        action == NfcAdapter.ACTION_NDEF_DISCOVERED ||
        action == NfcAdapter.ACTION_TECH_DISCOVERED
    ) {
      val idBytes =
        intent.getByteArrayExtra(NfcAdapter.EXTRA_ID)
          ?: @Suppress("DEPRECATION")
          intent.getParcelableExtra<Tag>(NfcAdapter.EXTRA_TAG)?.id
      val uidHex = idBytes?.let { AccountabilityTokenCoordinator.bytesToHex(it) }.orEmpty()
      val ndefText = extractFirstNdefText(intent)
      val primaryPayload = uidHex.ifBlank { ndefText.orEmpty() }
      if (primaryPayload.isNotBlank()) {
        AccountabilityTokenCoordinator.emitNfcTagUid(primaryPayload)
        if (!AccountabilityTokenCoordinator.hasActiveCaptureConsumer) {
          ContextTriggerMonitor.handleNfcOrQrTriggerPayload(
            context = applicationContext,
            rawPayload = primaryPayload,
            isNfc = true,
          ) { resultMsg ->
            pendingTriggerBannerState = resultMsg
          }
        }
      }
    }
  }

  private fun extractFirstNdefText(intent: Intent): String? =
    runCatching {
      @Suppress("DEPRECATION")
      val rawMsgs = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES) ?: return null
      for (raw in rawMsgs) {
        val msg = raw as? NdefMessage ?: continue
        for (record in msg.records) {
          val payload = record.payload ?: continue
          if (payload.isNotEmpty()) {
            return String(payload, Charsets.UTF_8).trim()
          }
        }
      }
      null
    }.getOrNull()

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
fun VaultLockRoot(
  viewModel: VaultLockViewModel = viewModel(),
  pendingCosmeticsScrollTo: String? = null,
  onConsumePendingCosmeticsScrollTo: () -> Unit = {},
  pendingShortcutAction: String? = null,
  onConsumePendingShortcutAction: () -> Unit = {},
  pendingTriggerMessage: String? = null,
  onConsumePendingTriggerMessage: () -> Unit = {},
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val expansionState by viewModel.expansionState.collectAsStateWithLifecycle()
  val activeAccountabilitySession by viewModel.activeAccountabilitySession.collectAsStateWithLifecycle()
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
      isAppUnlockedForSession = true
    }
    wasAppLockActive = isAppLockActive
  }

  // App-Open Biometric / Device PIN Privacy Lock (#27)
  val isBiometricLockOn = uiState.preferences.appOpenBiometricLockEnabled
  var isBiometricUnlocked by rememberSaveable { mutableStateOf(false) }
  var wasBiometricLockOn by rememberSaveable { mutableStateOf<Boolean?>(null) }
  var biometricBackgroundedAtMs by rememberSaveable { mutableStateOf(0L) }
  var awaitingKeyguardConfirm by remember { mutableStateOf(false) }
  var biometricErrorText by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(uiState.preferencesLoaded, isBiometricLockOn) {
    if (!uiState.preferencesLoaded) return@LaunchedEffect
    val previous = wasBiometricLockOn
    if (previous == null) {
      isBiometricUnlocked = !isBiometricLockOn
    } else if (!isBiometricLockOn) {
      isBiometricUnlocked = true
    } else if (!previous && isBiometricLockOn) {
      isBiometricUnlocked = true
    }
    wasBiometricLockOn = isBiometricLockOn
  }

  val keyguardLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      awaitingKeyguardConfirm = false
      if (result.resultCode == Activity.RESULT_OK) {
        biometricErrorText = null
        isBiometricUnlocked = true
      } else {
        biometricErrorText = "Authentication cancelled."
      }
    }

  val triggerDeviceBiometricAuth =
    remember(context) {
      {
        biometricErrorText = null
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isDeviceSecure == false) {
          isBiometricUnlocked = true
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          val executor = ContextCompat.getMainExecutor(context)
          val builder =
            BiometricPrompt.Builder(context)
              .setTitle("Unlock Allagí")
              .setSubtitle("Verify your fingerprint, face, or device PIN")
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
              BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
          } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
          }
          val prompt = builder.build()
          prompt.authenticate(
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
              override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                biometricErrorText = null
                isBiometricUnlocked = true
              }

              override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED) {
                  biometricErrorText = errString?.toString() ?: "Authentication required."
                }
              }

              override fun onAuthenticationFailed() {
                biometricErrorText = "Not recognized. Try again."
              }
            },
          )
        } else {
          @Suppress("DEPRECATION")
          val confirmIntent = km?.createConfirmDeviceCredentialIntent("Unlock Allagí", "Verify device PIN or pattern")
          if (confirmIntent != null) {
            awaitingKeyguardConfirm = true
            keyguardLauncher.launch(confirmIntent)
          } else {
            isBiometricUnlocked = true
          }
        }
      }
    }

  val systemInDark = isSystemInDarkTheme()
  val activeLauncherIcon by viewModel.activeLauncherIcon.collectAsStateWithLifecycle()
  val iconRestartPromptPreset by viewModel.iconRestartPromptPreset.collectAsStateWithLifecycle()

  DisposableEffect(lifecycleOwner, context, isBiometricLockOn, uiState.preferences.appOpenBiometricTimeoutSeconds) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          viewModel.refreshSystemStatus(context)
          if (isBiometricLockOn && isBiometricUnlocked && biometricBackgroundedAtMs > 0L) {
            val elapsedMs = SystemClock.elapsedRealtime() - biometricBackgroundedAtMs
            val timeoutMs = uiState.preferences.appOpenBiometricTimeoutSeconds * 1000L
            biometricBackgroundedAtMs = 0L
            if (timeoutMs == 0L || elapsedMs >= timeoutMs) {
              isBiometricUnlocked = false
            }
          }
        }
        Lifecycle.Event.ON_STOP -> {
          val changingConfigs = (context as? Activity)?.isChangingConfigurations == true
          if (!changingConfigs) {
            isAppUnlockedForSession = false
            viewModel.clearAccountabilitySession()
            if (!awaitingKeyguardConfirm && isBiometricLockOn) {
              biometricBackgroundedAtMs = SystemClock.elapsedRealtime()
              if (uiState.preferences.appOpenBiometricTimeoutSeconds == 0) {
                isBiometricUnlocked = false
              }
            }
          }
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(pendingTriggerMessage) {
    val msg = pendingTriggerMessage ?: return@LaunchedEffect
    onConsumePendingTriggerMessage()
    snackbarHostState.currentSnackbarData?.dismiss()
    snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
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
          coroutineScope.launch {
            pagerState.scrollToPage(targetIndex)
          }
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

  val openPreferencesScreen: (String?) -> Unit =
    remember(navController) {
      { scrollTo ->
        val encoded = scrollTo?.takeIf { it.isNotBlank() }?.let(Uri::encode)
        val route =
          if (encoded != null) "$ROUTE_PREFERENCES_SETTINGS?scrollTo=$encoded"
          else ROUTE_PREFERENCES_SETTINGS
        navController.navigate(route) { launchSingleTop = true }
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

  val openContentFiltersScreen =
    remember(navController) {
      { navController.navigate(ROUTE_CONTENT_FILTERS) { launchSingleTop = true } }
    }

  val openContextTriggersScreen =
    remember(navController) {
      { navController.navigate(ROUTE_CONTEXT_TRIGGERS) { launchSingleTop = true } }
    }

  val openSecurityAuditScreen =
    remember(navController) {
      { navController.navigate(ROUTE_SECURITY_AUDIT) { launchSingleTop = true } }
    }

  val openBlockedSettingsPagesScreen =
    remember(navController) {
      { navController.navigate(ROUTE_BLOCKED_SETTINGS_PAGES) { launchSingleTop = true } }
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
  val showBiometricGate =
    uiState.preferencesLoaded && !showAppLockGate && isBiometricLockOn && !isBiometricUnlocked
  var isChildListDragging by remember { mutableStateOf(false) }

  LaunchedEffect(showBiometricGate) {
    if (showBiometricGate) {
      delay(120L)
      triggerDeviceBiometricAuth()
    }
  }

  LaunchedEffect(pendingShortcutAction, uiState.preferencesLoaded, showAppLockGate, showBiometricGate) {
    val act = pendingShortcutAction ?: return@LaunchedEffect
    if (!uiState.preferencesLoaded || showAppLockGate || showBiometricGate) return@LaunchedEffect
    onConsumePendingShortcutAction()
    when (act) {
      "QUICK_LOCK" -> navigateToTab(ROUTE_LOCK_NOW)
      "STATS" -> navigateToTab(ROUTE_STATS)
    }
  }

  LaunchedEffect(pendingCosmeticsScrollTo, uiState.preferencesLoaded, showAppLockGate, showBiometricGate) {
    val targetScrollTo = pendingCosmeticsScrollTo ?: return@LaunchedEffect
    if (!uiState.preferencesLoaded || showAppLockGate || showBiometricGate) return@LaunchedEffect
    onConsumePendingCosmeticsScrollTo()
    val settingsIdx = NAV_ITEMS.indexOfFirst { it.route == ROUTE_SETTINGS }.takeIf { it >= 0 } ?: 4
    pagerState.scrollToPage(settingsIdx)
    openCosmeticsScreen(targetScrollTo)
  }

  val density = LocalDensity.current
  var rootWidthPx by remember { mutableIntStateOf(0) }
  val useNavRail by remember(density) { derivedStateOf { with(density) { rootWidthPx.toDp() } >= 600.dp } }
  val baseRoute = currentDestination?.route?.substringBefore("?")
  val showTopLevelNav =
    baseRoute !in
      setOf(
        ROUTE_SETUP,
        ROUTE_DRAWER_ORGANIZER,
        ROUTE_CHANGELOG,
        ROUTE_WIKI,
        ROUTE_PRIVACY_POLICY,
        ROUTE_PREFERENCES_SETTINGS,
        ROUTE_COSMETICS_SETTINGS,
        ROUTE_ADVANCED_SETTINGS,
        ROUTE_BLOCKED_SETTINGS_PAGES,
        ROUTE_ACCOUNTABILITY_LOCK,
        ROUTE_LOCK_EVENT_LOG,
        ROUTE_SECURITY_AUDIT,
        ROUTE_CONTENT_FILTERS,
        ROUTE_CONTEXT_TRIGGERS,
        ROUTE_STATS_APP_FILTER,
      )
  val showSetupBadge by remember { derivedStateOf { !uiState.systemStatus.canEnforceLock } }
  val onSelectNavTab: (String) -> Unit =
    remember(navigateToTab) {
      { route: String ->
        returnToWikiTabIndex = -1
        navigateToTab(route)
      }
    }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .onSizeChanged { rootWidthPx = it.width }
  ) {
    NavHost(
      navController = navController,
      startDestination = ROUTE_MAIN_TABS,
      enterTransition = {
        slideIntoContainer(
          towards = AnimatedContentTransitionScope.SlideDirection.Start,
          animationSpec = tween(200, easing = FastOutSlowInEasing),
        )
      },
      exitTransition = {
        slideOutOfContainer(
          towards = AnimatedContentTransitionScope.SlideDirection.Start,
          animationSpec = tween(200, easing = FastOutSlowInEasing),
        )
      },
      popEnterTransition = {
        slideIntoContainer(
          towards = AnimatedContentTransitionScope.SlideDirection.End,
          animationSpec = tween(200, easing = FastOutSlowInEasing),
        )
      },
      popExitTransition = {
        slideOutOfContainer(
          towards = AnimatedContentTransitionScope.SlideDirection.End,
          animationSpec = tween(200, easing = FastOutSlowInEasing),
        )
      },
      modifier = Modifier.fillMaxSize().clipToBounds(),
    ) {
      composable(ROUTE_MAIN_TABS) {
        var hasReachedWikiTab by remember(returnToWikiTabIndex) { mutableStateOf(false) }
        LaunchedEffect(pagerState, returnToWikiTabIndex) {
          snapshotFlow { pagerState.settledPage }
            .collect { page ->
              if (returnToWikiTabIndex >= 0) {
                if (page == returnToWikiTabIndex) {
                  hasReachedWikiTab = true
                } else if (hasReachedWikiTab) {
                  returnToWikiTabIndex = -1
                }
              }
            }
        }
        val isNotHomeTab by remember(pagerState) { derivedStateOf { pagerState.settledPage != 0 } }
        BackHandler(enabled = returnToWikiTabIndex >= 0 || isNotHomeTab) {
          if (returnToWikiTabIndex >= 0) {
            openWikiScreen()
          } else {
            coroutineScope.launch { pagerState.scrollToPage(0) }
          }
        }
        Scaffold(
          containerColor = MaterialTheme.colorScheme.background,
          contentWindowInsets = WindowInsets.safeDrawing,
          bottomBar = {
            if (!useNavRail) {
              VaultLockNavigationBar(
                pagerState = pagerState,
                showSetupBadge = showSetupBadge,
                onSelectTab = onSelectNavTab,
              )
            }
          },
        ) { mainTabPadding ->
          Row(modifier = Modifier.fillMaxSize().padding(mainTabPadding)) {
            if (useNavRail) {
              VaultLockNavigationRail(
                pagerState = pagerState,
                showSetupBadge = showSetupBadge,
                onSelectTab = onSelectNavTab,
                windowInsets = WindowInsets(0),
              )
            }
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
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
              val onOpenAllowlistTab: () -> Unit =
                remember(navigateToTab) { { navigateToTab(ROUTE_ALLOWLIST) } }
              val onOpenAdvancedRoot =
                remember(openAdvancedSettingsScreen) { { openAdvancedSettingsScreen(null) } }
              val onOpenDrawerForList: (Long?) -> Unit =
                remember(openDrawerOrganizerScreen) { { listId -> openDrawerOrganizerScreen(listId, null) } }
              val onDismissNoPasswordNotice: () -> Unit =
                remember(viewModel) { { viewModel.setHasDismissedNoPasswordNotice(true) } }
              val onDraggingChangedCb: (Boolean) -> Unit =
                remember { { dragging -> isChildListDragging = dragging } }
              val onOpenStatsAppFilter =
                remember(navController) {
                  { navController.navigate(ROUTE_STATS_APP_FILTER) { launchSingleTop = true } }
                }
              val onOpenChangelogScreen =
                remember(navController) {
                  { navController.navigate(ROUTE_CHANGELOG) { launchSingleTop = true } }
                }
              val onOpenPrivacyPolicyScreen =
                remember(navController) {
                  { navController.navigate(ROUTE_PRIVACY_POLICY) { launchSingleTop = true } }
                }
              val onOpenAccountabilityFromSettings: (String?) -> Unit =
                remember(openAccountabilitySettingsScreen) {
                  { scrollTo -> openAccountabilitySettingsScreen(scrollTo, false) }
                }
              val onExportBackupUri: (Uri) -> Unit =
                remember(viewModel, context) { { uri -> viewModel.exportBackupToUri(context, uri) } }
              val onImportBackupUri: (Uri) -> Unit =
                remember(viewModel, context) { { uri -> viewModel.importBackupFromUri(context, uri) } }
              val onVerifyImportBackupUri: (Uri, String?, (String?) -> Unit) -> Unit =
                remember(viewModel, context) {
                  { uri, pwd, cb -> viewModel.verifyAndImportBackupFromUri(context, uri, pwd, cb) }
                }
              val onLockNowCreateListExtended: (
                com.example.ui.components.AppListEditorResult,
                Boolean,
                (Long) -> Unit,
              ) -> Unit =
                remember(viewModel) {
                  { res, assignToLockNow, onCreated ->
                    viewModel.createAppList(
                      name = res.name,
                      isBlocklistMode = res.isBlocklistMode,
                      packages = res.selectedPackages,
                      setAsDefault = res.setAsDefault,
                      assignToLockNow = assignToLockNow,
                      onCreated = onCreated,
                      listMode = res.listMode,
                      dailyBudgetMinutes = res.dailyBudgetMinutes,
                      budgetAction = res.budgetAction,
                      dailyLaunchLimit = res.dailyLaunchLimit,
                      maxMinutesPerLaunch = res.maxMinutesPerLaunch,
                      pauseBeforeOpenSeconds = res.pauseBeforeOpenSeconds,
                      pauseDurationChoices = res.pauseDurationChoices,
                      pauseCustomMessage = res.pauseCustomMessage,
                      colorTagKey = res.colorTagKey,
                      iconTagKey = res.iconTagKey,
                    )
                  }
                }
              val onSchedulesCreateList: (
                String,
                Boolean,
                Set<String>,
                Boolean,
                (Long) -> Unit,
              ) -> Unit =
                remember(viewModel) {
                  { name, isBlocklistMode, packages, setAsDefault, onCreated ->
                    viewModel.createAppList(
                      name = name,
                      isBlocklistMode = isBlocklistMode,
                      packages = packages,
                      setAsDefault = setAsDefault,
                      assignToLockNow = false,
                      onCreated = onCreated,
                    )
                  }
                }
              val onCreateListExtendedNoAssign: (
                com.example.ui.components.AppListEditorResult,
                (Long) -> Unit,
              ) -> Unit =
                remember(viewModel) {
                  { res, onCreated ->
                    viewModel.createAppList(
                      name = res.name,
                      isBlocklistMode = res.isBlocklistMode,
                      packages = res.selectedPackages,
                      setAsDefault = res.setAsDefault,
                      assignToLockNow = false,
                      onCreated = onCreated,
                      listMode = res.listMode,
                      dailyBudgetMinutes = res.dailyBudgetMinutes,
                      budgetAction = res.budgetAction,
                      dailyLaunchLimit = res.dailyLaunchLimit,
                      maxMinutesPerLaunch = res.maxMinutesPerLaunch,
                      pauseBeforeOpenSeconds = res.pauseBeforeOpenSeconds,
                      pauseDurationChoices = res.pauseDurationChoices,
                      pauseCustomMessage = res.pauseCustomMessage,
                      colorTagKey = res.colorTagKey,
                      iconTagKey = res.iconTagKey,
                    )
                  }
                }
              val onVerifyUpdateListExtended: (
                Long,
                com.example.ui.components.AppListEditorResult,
                String?,
                (String?) -> Unit,
              ) -> Unit =
                remember(viewModel) {
                  { listId, res, pwd, cb ->
                    viewModel.verifyAndUpdateAppList(
                      listId = listId,
                      name = res.name,
                      isBlocklistMode = res.isBlocklistMode,
                      packages = res.selectedPackages,
                      setAsDefault = res.setAsDefault,
                      password = pwd,
                      onResult = cb,
                      listMode = res.listMode,
                      dailyBudgetMinutes = res.dailyBudgetMinutes,
                      budgetAction = res.budgetAction,
                      dailyLaunchLimit = res.dailyLaunchLimit,
                      maxMinutesPerLaunch = res.maxMinutesPerLaunch,
                      pauseBeforeOpenSeconds = res.pauseBeforeOpenSeconds,
                      pauseDurationChoices = res.pauseDurationChoices,
                      pauseCustomMessage = res.pauseCustomMessage,
                      colorTagKey = res.colorTagKey,
                      iconTagKey = res.iconTagKey,
                      updateTagsAndLimits = true,
                    )
                  }
                }

              HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isChildListDragging,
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
                    onExtendActiveLockNow = viewModel.expansion::extendActiveLockNowChecked,
                    onConfirmFirstLockAndStart = viewModel::confirmFirstLockAndStartLockNow,
                    onSetWarnZeroAllowedApps = viewModel::setWarnZeroAllowedApps,
                    onCancelLockNowFree = viewModel::cancelLockNowSession,
                    onVerifyAndCancelLockNow = viewModel::verifyAndCancelLockNow,
                    onVerifyAndDeactivateAll = viewModel::verifyAndDeactivateAll,
                    onOpenSetup = openSetupScreen,
                    onOpenAllowlist = onOpenAllowlistTab,
                    onOpenAdvancedSettings = onOpenAdvancedRoot,
                    onOpenDrawerOrganizer = onOpenDrawerForList,
                    onDismissNoPasswordNotice = onDismissNoPasswordNotice,
                    onStartLockNowUntilClockTime = viewModel.expansion::startLockNowUntilClockTime,
                    onCreateAppListExtended = onLockNowCreateListExtended,
                    onVerifyAndUpdateAppListExtended = onVerifyUpdateListExtended,
                    onVerifyPartnerToken = viewModel::authorizePartnerToken,
                    activeUntilExitTriggerLabel = expansionState.activeUntilExitTriggerLabel,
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
                    onCreateAppList = onSchedulesCreateList,
                    onVerifyAndUpdateAppList = viewModel::verifyAndUpdateAppList,
                    onMarkFirstLockConfirmed = viewModel::markFirstLockConfirmed,
                    onSetWarnZeroAllowedApps = viewModel::setWarnZeroAllowedApps,
                    onOpenSetup = openSetupScreen,
                    onOpenAdvancedSettings = onOpenAdvancedRoot,
                    onOpenDrawerOrganizer = onOpenDrawerForList,
                    onReorderSchedules = viewModel::reorderSchedules,
                    onVerifyAndDeleteSchedules = viewModel::verifyAndDeleteSchedules,
                    onDraggingChanged = onDraggingChangedCb,
                    onDuplicateSchedule = viewModel.expansion::duplicateSchedule,
                    onSkipNextOccurrence = viewModel.expansion::skipNextScheduleOccurrence,
                    onClearScheduleSkip = viewModel.expansion::clearScheduleSkip,
                    onBulkSetSchedulesEnabled = viewModel.expansion::bulkSetSchedulesEnabled,
                    onSetVacationPauseHours = viewModel.expansion::setVacationPauseHours,
                    onOpenContextTriggers = openContextTriggersScreen,
                    onCreateAppListExtended = onCreateListExtendedNoAssign,
                    onVerifyAndUpdateAppListExtended = onVerifyUpdateListExtended,
                    onVerifyPartnerToken = viewModel::authorizePartnerToken,
                    onVerifyAccountabilityPassword = viewModel::verifyAccountabilityPassword,
                    scrollResetToken = pageScrollResetTokens[page],
                  )
                ROUTE_ALLOWLIST ->
                  AllowlistScreen(
                    uiState = uiState,
                    onCreateList = onSchedulesCreateList,
                    onVerifyAndUpdateList = viewModel::verifyAndUpdateAppList,
                    onVerifyAndDeleteList = viewModel::verifyAndDeleteAppList,
                    onSetDefaultList = viewModel::setDefaultAppListId,
                    onVerifyAndSetDefaultList = viewModel::verifyAndSetDefaultAppListId,
                    onOpenDrawerOrganizer = onOpenDrawerForList,
                    onReorderLists = viewModel::reorderAppLists,
                    onVerifyAndDeleteLists = viewModel::verifyAndDeleteAppLists,
                    onDraggingChanged = onDraggingChangedCb,
                    onCreateListExtended = onCreateListExtendedNoAssign,
                    onVerifyAndUpdateListExtended = onVerifyUpdateListExtended,
                    onDuplicateList = viewModel.expansion::duplicateAppList,
                    onOpenContentFilters = openContentFiltersScreen,
                    onVerifyPartnerToken = viewModel::authorizePartnerToken,
                    scrollResetToken = pageScrollResetTokens[page],
                  )
                ROUTE_STATS ->
                  StatsScreen(
                    uiState = uiState,
                    onSelectUsageRange = viewModel::selectUsageRange,
                    onSelectChartDays = viewModel::setStatsChartDays,
                    onSetUsageBaselineWindowDays = viewModel::setUsageBaselineWindowDays,
                    onResetUsageTracking = viewModel::resetUsageTracking,
                    onOpenStatsAppFilter = onOpenStatsAppFilter,
                    scrollResetToken = pageScrollResetTokens[page],
                  )
                ROUTE_SETTINGS ->
                  SettingsScreen(
                    uiState = uiState,
                    onOpenPreferences = openPreferencesScreen,
                    onOpenCosmetics = openCosmeticsScreen,
                    onOpenDrawerOrganizer = openDrawerOrganizerScreen,
                    onOpenAdvancedSettings = openAdvancedSettingsScreen,
                    onOpenBlockedSettingsPages = openBlockedSettingsPagesScreen,
                    onOpenAccountabilitySettings = onOpenAccountabilityFromSettings,
                    onOpenContentFilters = openContentFiltersScreen,
                    onOpenContextTriggers = openContextTriggersScreen,
                    onOpenSecurityAudit = openSecurityAuditScreen,
                    onExportBackup = onExportBackupUri,
                    onImportBackup = onImportBackupUri,
                    onVerifyAndImportBackup = onVerifyImportBackupUri,
                    onShowMessage = showShortMessage,
                    onOpenSetup = openSetupScreen,
                    onOpenChangelog = onOpenChangelogScreen,
                    onOpenPrivacyPolicy = onOpenPrivacyPolicyScreen,
                    onOpenWiki = openWikiScreen,
                    initialHighlightCardKey = pendingSettingsHighlightKey,
                    onConsumeInitialHighlight = { pendingSettingsHighlightKey = null },
                    scrollResetToken = pageScrollResetTokens[page],
                  )
              }
            }
            }
          }
          }
          }
          composable(ROUTE_SETUP) {
            NavSubScreenContainer {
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
                    "Accountability Lock is active. Verify your Accountability Password or partner key to open Device Setup & Permissions.",
                  confirmLabel = "Open Device Setup",
                  showBackButton = true,
                  onBack = { navController.popBackStack() },
                  onVerifyPassword = viewModel::verifyAccountabilityPassword,
                  onUnlocked = { setupUnlocked = true },
                  hasBoundNfc = uiState.preferences.hasAccountabilityNfcTag,
                  hasBoundQr = uiState.preferences.hasAccountabilityQrCode,
                  onVerifyPartnerToken = viewModel::authorizePartnerToken,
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
          }
          composable(
            route = "$ROUTE_PREFERENCES_SETTINGS?scrollTo={scrollTo}",
            arguments =
              listOf(
                navArgument("scrollTo") {
                  type = NavType.StringType
                  nullable = true
                  defaultValue = null
                }
              ),
          ) { backStackEntry ->
            NavSubScreenContainer {
              PreferencesSettingsScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onSetTimeFormatPreference = viewModel::setTimeFormatPreference,
                onSetPreLockDelaySeconds = viewModel::setPreLockDelaySeconds,
                onSetWarnZeroAllowedApps = viewModel::setWarnZeroAllowedApps,
                onAddCustomDurationPreset = viewModel::addCustomDurationPreset,
                onRemoveCustomDurationPreset = viewModel::removeCustomDurationPreset,
                onResetCustomDurationPresets = viewModel::resetCustomDurationPresets,
                onSetExtendActiveLockEnabled = viewModel.expansion::setExtendActiveLockEnabled,
                onSetExtendActiveLockRequireUnlocked =
                  viewModel.expansion::setExtendActiveLockRequireUnlocked,
                onSetStrictNoCancelFeatureEnabled =
                  viewModel.expansion::setStrictNoCancelFeatureEnabled,
                onSetAllowlistEnforcementAction = viewModel.expansion::setAllowlistEnforcementAction,
                onSetDailyLaunchLimitsFeatureEnabled =
                  viewModel.expansion::setDailyLaunchLimitsFeatureEnabled,
                onSetAutoBlockNewInstalls = viewModel.expansion::setAutoBlockNewInstalls,
                onSetDelayScheduleLockUntilAppCloses = viewModel::setDelayScheduleLockUntilAppCloses,
                onSetAppOpenBiometricLock = viewModel.expansion::setAppOpenBiometricLock,
                onSetHapticFeedbackMode = viewModel.expansion::setHapticFeedbackMode,
                onSetFocusChimesEnabled = viewModel.expansion::setFocusChimesEnabled,
                onSetLockEventLogLimit = viewModel.expansion::setLockEventLogLimit,
                onVerifyAccountabilityPassword = viewModel::verifyAccountabilityPassword,
                onVerifyAccountabilityToken = viewModel::authorizePartnerToken,
                onOpenSetup = openSetupScreen,
                scrollTo = backStackEntry.arguments?.getString("scrollTo"),
                onNotifySettingsSaved = viewModel::notifySettingsSaved,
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
            NavSubScreenContainer {
              CosmeticsSettingsScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onSetDrawerSortMode = viewModel::setDrawerSortMode,
                onSetFloatingDrawerButtonEnabled = viewModel::setFloatingDrawerButtonEnabled,
                onSetDrawerHeaderOptions = viewModel.expansion::setDrawerHeaderOptions,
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
                onSetBlockedPopupCustomization = viewModel.expansion::setBlockedPopupCustomization,
                onSetCardDensityCompact = viewModel.expansion::setCardDensityCompact,
                onShowMessage = showShortMessage,
                onOpenSetup = openSetupScreen,
                scrollTo = backStackEntry.arguments?.getString("scrollTo"),
                onNotifySettingsSaved = viewModel::notifySettingsSaved,
              )
            }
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
            NavSubScreenContainer {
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
                  advancedUnlocked = true
                }
                hadAdvancedGate = requiresAdvancedGate
              }
              if (requiresAdvancedGate && !advancedUnlocked) {
                AccountabilityPasswordGateScreen(
                  title = "Advanced Settings Locked",
                  subtitle =
                    "App Accountability Lock is active. Enter an Accountability Password or partner key to view or edit Advanced Settings. It will re-lock as soon as you exit.",
                  confirmLabel = "Unlock Advanced Settings",
                  showBackButton = true,
                  onBack = { navController.popBackStack() },
                  onVerifyPassword = viewModel::verifyAccountabilityPassword,
                  onUnlocked = { advancedUnlocked = true },
                  hasBoundNfc = uiState.preferences.hasAccountabilityNfcTag,
                  hasBoundQr = uiState.preferences.hasAccountabilityQrCode,
                  onVerifyPartnerToken = viewModel::authorizePartnerToken,
                  onVerifyPasswordWithSession = viewModel::verifyAccountabilityPasswordWithSession,
                  onVerifyPartnerTokenWithSession = viewModel::authorizePartnerTokenWithSession,
                  onUnlockedWithSession = { partner -> viewModel.setAccountabilitySession(partner) },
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
                  onSetLockAtScheduleStart = viewModel::setLockAtScheduleStart,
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
                  onSetOrChangeDeactivationPassword = viewModel::setOrChangeDeactivationPassword,
                  onDisableDeactivationPassword = viewModel::disableDeactivationPassword,
                  onSetNotificationMuteMode = viewModel.expansion::setNotificationMuteMode,
                  onSetDailyBudgetResetHour = viewModel.expansion::setDailyBudgetResetHour,
                  onSetExternalAutomation = viewModel.expansion::setExternalAutomation,
                  onOpenContentFilters = openContentFiltersScreen,
                  onOpenContextTriggers = openContextTriggersScreen,
                  onOpenSecurityAudit = openSecurityAuditScreen,
                  blockedSettingsPagesCount = expansionState.blockedSettingsPages.count { it.enabled },
                  onOpenBlockedSettingsPages = openBlockedSettingsPagesScreen,
                  isAdvancedUnlockedViaAppLockGate = unlockedViaAppGate,
                  onOpenAccountabilitySettings = {
                    openAccountabilitySettingsScreen(null, unlockedViaAppGate)
                  },
                  onSetAccountabilityLockEnabled = viewModel::setAccountabilityLockEnabled,
                  onVerifyAndDisableAccountabilityLock =
                    viewModel::verifyAndDisableAccountabilityLock,
                  onVerifyAccountabilityPassword = viewModel::verifyAccountabilityPassword,
                  onVerifyAccountabilityToken = viewModel::authorizePartnerToken,
                  onShowMessage = showShortMessage,
                  scrollTo = backStackEntry.arguments?.getString("scrollTo"),
                  onNotifySettingsSaved = viewModel::notifySettingsSaved,
                  onOpenLockEventLog = {
                    navController.navigate(ROUTE_LOCK_EVENT_LOG) { launchSingleTop = true }
                  },
                )
              }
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
            NavSubScreenContainer {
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
                  pageUnlocked = true
                }
                hadPageGate = requiresPageGate
              }
              if (requiresPageGate && !pageUnlocked) {
                AccountabilityPasswordGateScreen(
                  title = "Accountability Lock Settings",
                  subtitle =
                    "Verify an Accountability Password or partner key to open Accountability Lock Settings. Admin (Slot 1) has full governance access; standard partners (#2–#5) can manage their own slot & keys.",
                  confirmLabel = "Unlock Settings",
                  showBackButton = true,
                  onBack = { navController.popBackStack() },
                  onVerifyPassword = viewModel::verifyAccountabilityPassword,
                  onUnlocked = { pageUnlocked = true },
                  hasBoundNfc = uiState.preferences.hasAccountabilityNfcTag,
                  hasBoundQr = uiState.preferences.hasAccountabilityQrCode,
                  onVerifyPartnerToken = viewModel::authorizePartnerToken,
                  onVerifyPasswordWithSession = viewModel::verifyAccountabilityPasswordWithSession,
                  onVerifyPartnerTokenWithSession = viewModel::authorizePartnerTokenWithSession,
                  onUnlockedWithSession = { partner -> viewModel.setAccountabilitySession(partner) },
                  testTagPrefix = "accountability_page_gate",
                )
              } else {
                AccountabilityLockScreen(
                  preferences = uiState.preferences,
                  activeSession = activeAccountabilitySession,
                  onBack = {
                    if (!isAppLockActive) {
                      viewModel.clearAccountabilitySession()
                    }
                    navController.popBackStack()
                  },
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
                  onSetMultiAccountabilityPasswordsEnabled =
                    viewModel::setMultiAccountabilityPasswordsEnabled,
                  onAddAccountabilityPasswordSlot = viewModel::addAccountabilityPasswordSlot,
                  onUpdateAccountabilityPasswordSlot = viewModel::updateAccountabilityPasswordSlot,
                  onSetSlotEnabled = viewModel::setAccountabilityPasswordSlotEnabled,
                  onRemoveAccountabilityPasswordSlot = viewModel::removeAccountabilityPasswordSlot,
                  onVerifyAdminPassword = viewModel::verifyAdminPassword,
                  onRemoveAdminDeleteAll = viewModel::removeAdminDeleteAllPartners,
                  onRemoveAdminPromotePartner = viewModel::removeAdminPromotePartner,
                  onCheckDuplicateAccountabilityPassword =
                    viewModel::checkDuplicateAccountabilityPassword,
                  hasNfcHardware = uiState.systemStatus.hasNfcHardware,
                  isNfcEnabled = uiState.systemStatus.isNfcEnabled,
                  onBindNfcTagForSlot = viewModel.expansion::bindAccountabilityNfcTagForSlot,
                  onUnbindNfcTagForSlot = viewModel.expansion::unbindAccountabilityNfcTagForSlot,
                  onGenerateQrTokenForSlot = viewModel.expansion::generateAccountabilityQrTokenForSlot,
                  onRevokeQrTokenForSlot = viewModel.expansion::revokeAccountabilityQrTokenForSlot,
                  onVerifyPartnerToken = viewModel::authorizePartnerToken,
                  scrollTo = backStackEntry.arguments?.getString("scrollTo"),
                  onNotifySettingsSaved = viewModel::notifySettingsSaved,
                )
              }
            }
          }
          composable(ROUTE_LOCK_EVENT_LOG) {
            NavSubScreenContainer {
              LockEventLogScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onClearLog = viewModel::clearLockLog,
                onExportCsvToUri = { uri, sessionsToExport ->
                  viewModel.expansion.exportLockLogsCsvToUri(context, uri, sessionsToExport)
                },
              )
            }
          }
          composable(ROUTE_SECURITY_AUDIT) {
            NavSubScreenContainer {
              SecurityAuditScreen(
                uiState = uiState,
                expansionState = expansionState,
                onBack = { navController.popBackStack() },
                onOpenSetup = openSetupScreen,
                onReleaseQuarantinedApp = viewModel.expansion::removeQuarantinedApp,
                onClearQuarantinedApps = viewModel.expansion::clearQuarantinedApps,
                onClearAuditEvents = viewModel.expansion::clearSecurityAuditEvents,
              )
            }
          }
          composable(ROUTE_CONTENT_FILTERS) {
            NavSubScreenContainer {
              ContentFiltersScreen(
                uiState = uiState,
                expansionState = expansionState,
                onBack = { navController.popBackStack() },
                onOpenSetup = openSetupScreen,
                onSaveRule = viewModel.expansion::saveContentFilterRule,
                onToggleRule = viewModel.expansion::setContentFilterRuleEnabled,
                onDeleteRule = viewModel.expansion::deleteContentFilterRule,
              )
            }
          }
          composable(ROUTE_CONTEXT_TRIGGERS) {
            NavSubScreenContainer {
              ContextTriggersScreen(
                uiState = uiState,
                expansionState = expansionState,
                onBack = { navController.popBackStack() },
                onSaveTrigger = viewModel.expansion::saveContextTrigger,
                onToggleTrigger = viewModel.expansion::setContextTriggerEnabled,
                onDeleteTrigger = viewModel.expansion::deleteContextTrigger,
                onShowMessage = showShortMessage,
              )
            }
          }
          composable(ROUTE_BLOCKED_SETTINGS_PAGES) {
            NavSubScreenContainer {
              LaunchedEffect(Unit) {
                delay(260L)
                viewModel.expansion.refreshDiscoveredSettingsPages(showFeedback = false)
              }
              BlockedSettingsPagesScreen(
                uiState = uiState,
                expansionState = expansionState,
                onBack = { navController.popBackStack() },
                onOpenSetup = openSetupScreen,
                onSetBlockerEnabled = viewModel::setSettingsPageBlockerEnabled,
                onSetBlockerScope = viewModel::setSettingsPageBlockerScope,
                onSetReturnToSettings = viewModel::setSettingsPageBlockerReturnToSettings,
                onScanDeviceSettings = {
                  viewModel.expansion.refreshDiscoveredSettingsPages(showFeedback = true)
                },
                onSetPageEnabled = viewModel.expansion::setBlockedSettingsPageEnabled,
                onAddCustomPage = viewModel.expansion::addCustomBlockedSettingsPage,
                onDeleteCustomPage = viewModel.expansion::deleteCustomBlockedSettingsPage,
                onVerifyPassword = viewModel::verifyPassword,
                onVerifyAccountabilityPassword = viewModel::verifyAccountabilityPassword,
                onVerifyAccountabilityToken = viewModel::authorizePartnerToken,
                onNotifySettingsSaved = viewModel::notifySettingsSaved,
              )
            }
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
            NavSubScreenContainer {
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
          }
          composable(ROUTE_CHANGELOG) {
            NavSubScreenContainer {
              ChangelogScreen(onBack = { navController.popBackStack() })
            }
          }
          composable(ROUTE_WIKI) {
            NavSubScreenContainer {
              WikiScreen(
                onBack = { navController.popBackStack() },
                onNavigateDestination = { destination ->
                  when (destination) {
                    WikiDestination.Setup -> openSetupScreen()
                    is WikiDestination.Preferences -> openPreferencesScreen(destination.scrollTo)
                    is WikiDestination.Cosmetics -> openCosmeticsScreen(destination.scrollTo)
                    is WikiDestination.DrawerOrganizer ->
                      openDrawerOrganizerScreen(null, destination.scrollTo)
                    is WikiDestination.AdvancedSettings ->
                      openAdvancedSettingsScreen(destination.scrollTo)
                    is WikiDestination.AccountabilityLock ->
                      openAccountabilitySettingsScreen(destination.scrollTo, false)
                    WikiDestination.ContentFilters -> openContentFiltersScreen()
                    WikiDestination.ContextTriggers -> openContextTriggersScreen()
                    WikiDestination.SecurityAudit -> openSecurityAuditScreen()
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
          }
          composable(ROUTE_PRIVACY_POLICY) {
            NavSubScreenContainer {
              PrivacyPolicyScreen(onBack = { navController.popBackStack() })
            }
          }
          composable(ROUTE_STATS_APP_FILTER) {
            NavSubScreenContainer {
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

    Box(
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(bottom = if (!useNavRail && showTopLevelNav) 80.dp else 0.dp),
    ) {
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
    }

    if (!uiState.preferencesLoaded) {
      Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {}
    } else if (showAppLockGate) {
      AccountabilityPasswordGateScreen(
        title = "Allagí is Locked",
        subtitle =
          "App Accountability Lock is enabled. Verify an Accountability Password or partner key before using Allagí.",
        badgeText = "APP ACCOUNTABILITY LOCK",
        confirmLabel = "Unlock Allagí",
        showBackButton = false,
        onBack = { (context as? Activity)?.moveTaskToBack(true) },
        onVerifyPassword = viewModel::verifyAccountabilityPassword,
        onUnlocked = { isAppUnlockedForSession = true },
        hasBoundNfc = uiState.preferences.hasAccountabilityNfcTag,
        hasBoundQr = uiState.preferences.hasAccountabilityQrCode,
        onVerifyPartnerToken = viewModel::authorizePartnerToken,
        onVerifyPasswordWithSession = viewModel::verifyAccountabilityPasswordWithSession,
        onVerifyPartnerTokenWithSession = viewModel::authorizePartnerTokenWithSession,
        onUnlockedWithSession = { partner -> viewModel.setAccountabilitySession(partner) },
        testTagPrefix = "app_accountability_gate",
      )
    } else if (showBiometricGate) {
      Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize().testTag("app_biometric_gate_screen"),
      ) {
        Column(
          modifier = Modifier.fillMaxSize().padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Fingerprint,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp),
          )
          Spacer(Modifier.height(16.dp))
          Text(
            text = "Allagí Privacy Lock",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = "Authenticate with your device biometrics or screen lock PIN to continue.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (biometricErrorText != null) {
            Spacer(Modifier.height(10.dp))
            Text(
              text = biometricErrorText.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
          Spacer(Modifier.height(20.dp))
          Button(
            onClick = { triggerDeviceBiometricAuth() },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("unlock_biometric_button"),
          ) {
            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Unlock")
          }
        }
      }
    }
  }

  val showWelcomePrompt =
    uiState.preferencesLoaded &&
      !showAppLockGate &&
      !showBiometricGate &&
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
      !showBiometricGate &&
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
  if (pendingPromptIcon != null && !showAppLockGate && !showBiometricGate) {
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

@Composable
private fun VaultLockNavigationBar(
  pagerState: PagerState,
  showSetupBadge: Boolean,
  onSelectTab: (String) -> Unit,
) {
  val currentPage by remember(pagerState) { derivedStateOf { pagerState.currentPage } }
  NavigationBar {
    NAV_ITEMS.forEachIndexed { index, item ->
      val selected = currentPage == index
      val showBadgeForItem = item.route == ROUTE_SETTINGS && showSetupBadge
      NavigationBarItem(
        selected = selected,
        onClick = { onSelectTab(item.route) },
        icon = {
          BadgedBox(
            badge = {
              if (showBadgeForItem) {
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

@Composable
private fun NavSubScreenContainer(content: @Composable () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.background,
    contentColor = MaterialTheme.colorScheme.onBackground,
    modifier = Modifier.fillMaxSize(),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
      content()
    }
  }
}

@Composable
private fun VaultLockNavigationRail(
  pagerState: PagerState,
  showSetupBadge: Boolean,
  onSelectTab: (String) -> Unit,
  windowInsets: WindowInsets = NavigationRailDefaults.windowInsets,
) {
  val currentPage by remember(pagerState) { derivedStateOf { pagerState.currentPage } }
  NavigationRail(windowInsets = windowInsets) {
    NAV_ITEMS.forEachIndexed { index, item ->
      val selected = currentPage == index
      val showBadgeForItem = item.route == ROUTE_SETTINGS && showSetupBadge
      NavigationRailItem(
        selected = selected,
        onClick = { onSelectTab(item.route) },
        icon = {
          BadgedBox(
            badge = {
              if (showBadgeForItem) {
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


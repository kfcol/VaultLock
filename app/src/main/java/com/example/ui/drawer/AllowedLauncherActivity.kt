package com.example.ui.drawer

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.VaultLockApp
import com.example.data.AllowlistScope
import com.example.data.AppListMode
import com.example.data.DailyAppUsageEntity
import com.example.data.InstalledAppInfo
import com.example.data.ScheduleEntity
import com.example.data.VaultLockPreferences
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.ActiveLockState
import com.example.domain.DrawerFolderSection
import com.example.domain.DrawerOrganizer
import com.example.domain.DrawerTopItem
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.LockEvaluator
import com.example.domain.RequiredPasswordKind
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.SearchMatchEngine
import com.example.domain.UsageBudgetEvaluator
import com.example.domain.formatRemainingMillis
import com.example.domain.resolveIs24Hour
import com.example.service.LockSessionForegroundService
import com.example.service.NotificationMuteController
import com.example.service.ScreenLockController
import com.example.service.VaultLockAccessibilityService
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.BackToTopButton
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.UnifiedSearchBar
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.components.activeRangeForField
import com.example.ui.components.buildHighlightedText
import com.example.ui.components.rememberSearchHighlightColors
import com.example.ui.theme.VaultLockTheme
import com.example.ui.widget.VaultLockWidgetUpdater
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AllowedLauncherActivity : ComponentActivity() {

  private var openDeactivatePrompt by mutableStateOf(false)
  private var previewListId by mutableStateOf<Long?>(null)
  private var forcePreview by mutableStateOf(false)
  private val mainHandler = Handler(Looper.getMainLooper())
  private var pendingFinishAfterLaunch = false
  private val delayedFinishRunnable = Runnable {
    if (pendingFinishAfterLaunch && !isFinishing && !isDestroyed) {
      pendingFinishAfterLaunch = false
      finish()
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    isDrawerVisible = true
    ScreenLockController.beginDrawerLaunchGrace(targetPackage = null, durationMs = 1500L)
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    }

    openDeactivatePrompt = intent?.getBooleanExtra(EXTRA_PROMPT_DEACTIVATE, false) == true
    previewListId = intent?.getLongExtra(EXTRA_PREVIEW_LIST_ID, -1L)?.takeIf { it > 0L }
    forcePreview = intent?.getBooleanExtra(EXTRA_PREVIEW_FORCE, false) == true

    val app = application as VaultLockApp
    setContent {
      val prefs by
        app.repository.preferencesFlow.collectAsStateWithLifecycle(
          initialValue = VaultLockPreferences()
        )
      VaultLockTheme(
        appTheme = prefs.appTheme,
        followSystemTheme = prefs.followSystemTheme,
        customThemePalette = prefs.customThemePalette,
      ) {
        AllowedDrawerContent(
          app = app,
          previewListId = previewListId,
          forcePreview = forcePreview,
          autoOpenDeactivateDialog = openDeactivatePrompt,
          onConsumedAutoDeactivate = { openDeactivatePrompt = false },
          onLaunchPackage = { pkg, profileListId, isPreview ->
            launchPackageCleanly(app, pkg, profileListId, isPreview)
          },
          onLaunchDialer = { launchDialerCleanly() },
          onQuickDial = { number -> launchQuickDialNumber(number) },
          onDeactivatedAll = { finishAfterDeactivation() },
          onClose = { finish() },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    isDrawerVisible = true
    ScreenLockController.beginDrawerLaunchGrace(targetPackage = null, durationMs = 1500L)
    super.onNewIntent(intent)
    setIntent(intent)
    pendingFinishAfterLaunch = false
    mainHandler.removeCallbacks(delayedFinishRunnable)
    previewListId = intent.getLongExtra(EXTRA_PREVIEW_LIST_ID, -1L).takeIf { it > 0L }
    forcePreview = intent.getBooleanExtra(EXTRA_PREVIEW_FORCE, false)
    if (intent.getBooleanExtra(EXTRA_PROMPT_DEACTIVATE, false)) {
      openDeactivatePrompt = true
    }
  }

  override fun onStart() {
    super.onStart()
    isDrawerVisible = true
    pendingFinishAfterLaunch = false
    mainHandler.removeCallbacks(delayedFinishRunnable)
    VaultLockAccessibilityService.requestFloatingButtonSync()
  }

  override fun onStop() {
    isDrawerVisible = false
    super.onStop()
    VaultLockAccessibilityService.requestFloatingButtonSync()
    if (pendingFinishAfterLaunch) {
      pendingFinishAfterLaunch = false
      mainHandler.removeCallbacks(delayedFinishRunnable)
      if (!isFinishing && !isDestroyed) {
        finish()
      }
    }
  }

  override fun onDestroy() {
    isDrawerVisible = false
    mainHandler.removeCallbacksAndMessages(null)
    super.onDestroy()
  }

  private fun launchPackageCleanly(
    app: VaultLockApp,
    packageName: String,
    profileListId: Long,
    isPreviewMode: Boolean,
  ) {
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      val now = System.currentTimeMillis()
      val prefs = app.repository.getPreferences()
      val list = if (profileListId > 0L) app.repository.getAppListById(profileListId) else null
      val dayKey = UsageBudgetEvaluator.budgetDayKey(now, prefs.dailyBudgetResetHour)
      val usageRec = app.expansionStore.getDailyAppUsage(packageName, dayKey)

      if (!isPreviewMode && list != null) {
        val eval =
          UsageBudgetEvaluator.evaluatePackageForList(
            packageName = packageName,
            list = list,
            isPackageInList = true,
            usageTodayMillis = usageRec?.usedMillis ?: 0L,
            usageRecord = usageRec,
            launchLimitsFeatureEnabled = prefs.dailyLaunchLimitsFeatureEnabled,
            nowMillis = now,
          )
        if (eval.isBlockedNow) {
          val reason =
            if (eval.isLaunchLimitExceeded) {
              "Daily launch limit reached (${eval.launchesToday}/${eval.launchLimit})"
            } else {
              "Daily time budget reached (${eval.usedMinutesToday}m / ${eval.budgetMinutes}m)"
            }
          withContext(Dispatchers.Main) {
            runCatching {
              startActivity(
                Intent(this@AllowedLauncherActivity, BlockedAppActivity::class.java).apply {
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                  putExtra(BlockedAppActivity.EXTRA_BLOCKED_PACKAGE, packageName)
                  putExtra(BlockedAppActivity.EXTRA_LIST_NAME, list.name)
                  putExtra(BlockedAppActivity.EXTRA_REASON_SUBTITLE, reason)
                }
              )
            }
          }
          return@launch
        }
        if (eval.isPauseRequired || list.resolvedListMode() == AppListMode.PAUSE_TO_OPEN) {
          if (eval.isPauseRequired) {
            withContext(Dispatchers.Main) {
              runCatching {
                startActivity(
                  Intent(this@AllowedLauncherActivity, PausePromptActivity::class.java).apply {
                    addFlags(
                      Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                    putExtra(PausePromptActivity.EXTRA_PACKAGE_NAME, packageName)
                    putExtra(PausePromptActivity.EXTRA_LIST_ID, list.id)
                  }
                )
              }
            }
            return@launch
          }
        }
      }

      val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return@launch
      launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
      withContext(Dispatchers.Main) {
        launchWithOptionalKeyguardDismiss(
          intent = launchIntent,
          targetPackage = packageName,
          onLaunched = {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
              app.repository.recordDrawerAppLaunch(profileListId, packageName)
              val prev =
                app.expansionStore.getDailyAppUsage(packageName, dayKey)
                  ?: DailyAppUsageEntity(packageName = packageName, dayKey = dayKey)
              app.expansionStore.upsertDailyAppUsage(
                prev.copy(launchCount = prev.launchCount + 1, lastLaunchEventMs = now)
              )
            }
          },
        )
      }
    }
  }

  private fun launchDialerCleanly() {
    val dialIntent = Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    launchWithOptionalKeyguardDismiss(intent = dialIntent, targetPackage = null)
  }

  private fun launchQuickDialNumber(phoneNumber: String) {
    val cleaned = phoneNumber.trim()
    if (cleaned.isEmpty()) return
    val dialIntent =
      Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleaned)}")).addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK
      )
    launchWithOptionalKeyguardDismiss(intent = dialIntent, targetPackage = null)
  }

  private fun finishAfterDeactivation() {
    Toast.makeText(this, "Active locks deactivated", Toast.LENGTH_SHORT).show()
    val km = getSystemService(KeyguardManager::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && km?.isKeyguardLocked == true) {
      km.requestDismissKeyguard(
        this,
        object : KeyguardManager.KeyguardDismissCallback() {
          override fun onDismissSucceeded() {
            finish()
          }

          override fun onDismissCancelled() {
            finish()
          }

          override fun onDismissError() {
            finish()
          }
        },
      )
    } else {
      finish()
    }
  }

  private fun launchWithOptionalKeyguardDismiss(
    intent: Intent,
    targetPackage: String?,
    onLaunched: () -> Unit = {},
  ) {
    ScreenLockController.beginDrawerLaunchGrace(targetPackage = targetPackage, durationMs = 2600L)

    fun startAndDeferFinish() {
      ScreenLockController.beginDrawerLaunchGrace(targetPackage = targetPackage, durationMs = 2600L)
      onLaunched()
      val started = runCatching {
        startActivity(intent)
        true
      }.getOrDefault(false)
      if (started) {
        pendingFinishAfterLaunch = true
        mainHandler.removeCallbacks(delayedFinishRunnable)
        mainHandler.postDelayed(delayedFinishRunnable, 1200L)
      } else {
        pendingFinishAfterLaunch = false
        ScreenLockController.clearDrawerLaunchGrace()
      }
    }

    val km = getSystemService(KeyguardManager::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && km?.isKeyguardLocked == true) {
      km.requestDismissKeyguard(
        this,
        object : KeyguardManager.KeyguardDismissCallback() {
          override fun onDismissSucceeded() {
            startAndDeferFinish()
          }

          override fun onDismissCancelled() {
            pendingFinishAfterLaunch = false
            mainHandler.removeCallbacks(delayedFinishRunnable)
            ScreenLockController.clearDrawerLaunchGrace()
          }

          override fun onDismissError() {
            startAndDeferFinish()
          }
        },
      )
    } else {
      startAndDeferFinish()
    }
  }

  companion object {
    const val EXTRA_PROMPT_DEACTIVATE = "extra_prompt_deactivate"
    const val EXTRA_PREVIEW_LIST_ID = "extra_preview_list_id"
    const val EXTRA_PREVIEW_FORCE = "extra_preview_force"

    @Volatile
    var isDrawerVisible: Boolean = false
      private set
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllowedDrawerContent(
  app: VaultLockApp,
  previewListId: Long?,
  forcePreview: Boolean,
  autoOpenDeactivateDialog: Boolean,
  onConsumedAutoDeactivate: () -> Unit,
  onLaunchPackage: (String, Long, Boolean) -> Unit,
  onLaunchDialer: () -> Unit,
  onQuickDial: (String) -> Unit,
  onDeactivatedAll: () -> Unit,
  onClose: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val partnerUnlockNonce = remember { UUID.randomUUID().toString() }
  var scopedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
  var activeState by remember { mutableStateOf(ActiveLockState()) }
  var isLoadingDrawerApps by remember { mutableStateOf(true) }
  var isPreviewMode by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var refreshTrigger by remember { mutableIntStateOf(0) }
  var openedFolderId by remember { mutableStateOf<Long?>(null) }
  var showHiddenItems by remember { mutableStateOf(false) }

  var showDeactivateDialog by remember { mutableStateOf(false) }
  var deactivateError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  val preferences by
    app.repository.preferencesFlow.collectAsStateWithLifecycle(initialValue = VaultLockPreferences())
  val floatingButtonTempHidden by
    ScreenLockController.floatingButtonTempHiddenFlow.collectAsStateWithLifecycle()
  val allAppLists by
    app.repository.observeAppLists().collectAsStateWithLifecycle(initialValue = emptyList())
  val allDrawerFolders by
    app.repository.observeDrawerFolders().collectAsStateWithLifecycle(initialValue = emptyList())
  val allDrawerConfigs by
    app.repository.observeDrawerAppConfigs().collectAsStateWithLifecycle(initialValue = emptyList())

  val activeProfileListId = activeState.activeListId ?: 0L
  val drawerFolders =
    remember(allDrawerFolders, activeProfileListId) {
      allDrawerFolders.filter { it.appListId == activeProfileListId }
    }
  val drawerConfigsMap =
    remember(allDrawerConfigs, activeProfileListId) {
      allDrawerConfigs.filter { it.appListId == activeProfileListId }.associateBy { it.packageName }
    }

  var enabledSchedules by remember { mutableStateOf<List<ScheduleEntity>>(emptyList()) }
  var activeScheduleIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
  val requiredDeactivateKind =
    remember(preferences, enabledSchedules, activeScheduleIds) {
      AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
        prefs = preferences,
        schedules = enabledSchedules,
        activeScheduleIds = activeScheduleIds,
      )
    }
  val canPasswordDeactivate = requiredDeactivateKind != RequiredPasswordKind.NONE
  val allowEmergencyAndKeyboards = preferences.allowEmergencyAndKeyboards
  val sortMode =
    remember(allAppLists, activeProfileListId, preferences.drawerSortMode) {
      allAppLists.firstOrNull { it.id == activeProfileListId }?.resolvedDrawerSortMode()
        ?: preferences.drawerSortMode
    }

  LaunchedEffect(refreshTrigger, previewListId, forcePreview) {
    if (scopedApps.isEmpty()) {
      isLoadingDrawerApps = true
    }
    while (isActive) {
      val now = System.currentTimeMillis()
      val session = app.repository.getLockSession()
      val schedules = app.repository.getEnabledSchedules()
      val appLists = app.repository.getAppLists()
      val prefs = app.repository.getPreferences()
      val cal = Calendar.getInstance().apply { timeInMillis = now }
      enabledSchedules = schedules
      activeScheduleIds =
        schedules
          .asSequence()
          .filter {
            LockEvaluator.isScheduleActiveAt(
              it,
              cal,
              prefs.allowExtendedLockDuration,
              prefs.vacationPauseUntilMillis,
            )
          }
          .map { it.id }
          .toSet()
      val evaluated =
        LockEvaluator.evaluateActiveLock(
          lockSession = session,
          schedules = schedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = appLists,
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )

      val listsById = appLists.associateBy { it.id }
      val previewList =
        when {
          forcePreview && previewListId != null -> listsById[previewListId]
          !evaluated.isAnyLockActive ->
            previewListId?.let { listsById[it] }
              ?: prefs.lockNowAppListId?.let { listsById[it] }
              ?: prefs.defaultAppListId?.let { listsById[it] }
              ?: appLists.firstOrNull()
          else -> null
        }

      val effectiveState =
        if (previewList != null) {
          evaluated.copy(
            effectiveAllowlistScope =
              if (previewList.isBlocklistMode) AllowlistScope.LOCK_NOW_BLOCKED
              else AllowlistScope.LOCK_NOW,
            effectiveAllowlistScopeKey = AllowlistScope.listScopeKey(previewList.id),
            isBlocklistMode = previewList.isBlocklistMode,
            activeListId = previewList.id,
            activeListName = previewList.name,
          )
        } else {
          evaluated
        }

      isPreviewMode = previewList != null || !evaluated.isAnyLockActive
      activeState = effectiveState

      val scopePackages = app.repository.getAllowedPackages(effectiveState.effectiveAllowlistScopeKey)
      scopedApps =
        if (!effectiveState.isBlocklistMode) {
          app.installedAppsRepository.loadLaunchableAppsForPackages(scopePackages)
        } else {
          val allApps = app.installedAppsRepository.loadLaunchableApps()
          allApps.filter { scopePackages.contains(it.packageName) }
        }
      isLoadingDrawerApps = false

      val nextMinuteWait = (60_000L - (now % 60_000L) + 150L).coerceIn(500L, 15_000L)
      val sessionEndWait =
        if (evaluated.isLockNowActive) {
          (evaluated.lockNowEndTimeMillis - now + 150L).coerceAtLeast(250L)
        } else {
          Long.MAX_VALUE
        }
      delay(minOf(nextMinuteWait, sessionEndWait))
    }
  }

  LaunchedEffect(
    autoOpenDeactivateDialog,
    canPasswordDeactivate,
    activeState.isAnyLockActive,
  ) {
    if (autoOpenDeactivateDialog) {
      if (canPasswordDeactivate && activeState.isAnyLockActive) {
        deactivateError = null
        showDeactivateDialog = true
        onConsumedAutoDeactivate()
      } else if (!canPasswordDeactivate && activeState.isAnyLockActive) {
        Toast.makeText(
          app,
          "Set a Deactivation or Accountability Password in Allagí Settings to unlock from the drawer",
          Toast.LENGTH_LONG,
        ).show()
        onConsumedAutoDeactivate()
      }
    }
  }

  val organized =
    remember(scopedApps, drawerConfigsMap, drawerFolders, sortMode) {
      DrawerOrganizer.organize(
        apps = scopedApps,
        configs = drawerConfigsMap,
        folders = drawerFolders,
        sortMode = sortMode,
        includeEmptyFolders = false,
      )
    }

  val activeFolder =
    remember(organized, openedFolderId) {
      openedFolderId?.let { id ->
        organized.folders.find { it.folder.id == id }
          ?: organized.hiddenFolders.find { it.folder.id == id }
      }
    }

  BackHandler(enabled = activeFolder != null) {
    openedFolderId = null
  }

  val trimmedQuery = searchQuery.trim().lowercase()
  val searchTokens = remember(searchQuery) { SearchMatchEngine.tokenize(searchQuery) }

  val filteredTopItems =
    remember(organized.visibleTopItems, searchTokens) {
      if (searchTokens.isEmpty()) {
        organized.visibleTopItems
      } else {
        organized.visibleTopItems.mapNotNull { item ->
          when (item) {
            is DrawerTopItem.FolderItem -> {
              val folderHaystack = item.section.folder.name.lowercase()
              if (searchTokens.all { folderHaystack.contains(it) }) {
                item
              } else {
                val matching =
                  item.section.apps.filter { app ->
                    val h = "${app.label} ${app.packageName}".lowercase()
                    searchTokens.all { h.contains(it) }
                  }
                if (matching.isNotEmpty()) {
                  DrawerTopItem.FolderItem(item.section.copy(apps = matching))
                } else {
                  null
                }
              }
            }
            is DrawerTopItem.AppItem -> {
              val h = "${item.app.label} ${item.app.packageName}".lowercase()
              if (searchTokens.all { h.contains(it) }) item else null
            }
          }
        }
      }
    }

  val filteredHiddenFolders =
    remember(organized.hiddenFolders, searchTokens) {
      if (searchTokens.isEmpty()) {
        organized.hiddenFolders
      } else {
        organized.hiddenFolders.mapNotNull { section ->
          val folderHaystack = section.folder.name.lowercase()
          if (searchTokens.all { folderHaystack.contains(it) }) {
            section
          } else {
            val matching =
              section.apps.filter { app ->
                val h = "${app.label} ${app.packageName}".lowercase()
                searchTokens.all { h.contains(it) }
              }
            if (matching.isNotEmpty()) section.copy(apps = matching) else null
          }
        }
      }
    }

  val filteredHiddenApps =
    remember(organized.hiddenApps, searchTokens) {
      if (searchTokens.isEmpty()) organized.hiddenApps
      else
        organized.hiddenApps.filter { app ->
          val h = "${app.label} ${app.packageName}".lowercase()
          searchTokens.all { h.contains(it) }
        }
    }

  val showDrawerSearchBar =
    !isLoadingDrawerApps &&
      !activeState.isBlocklistMode &&
      scopedApps.size > 6 &&
      activeFolder == null

  val canShowExtendButtons = activeState.isLockNowActive && preferences.extendActiveLockEnabled
  val canShowDeactivateOrStrictRow =
    activeState.isAnyLockActive && (activeState.isStrictNoCancel || canPasswordDeactivate)
  val drawerPrefixCount =
    (if (canShowExtendButtons) 1 else 0) +
      (if (allowEmergencyAndKeyboards) 1 else 0) +
      (if (canShowDeactivateOrStrictRow) 1 else 0) +
      (if (preferences.floatingDrawerButtonEnabled && !activeState.isBlocklistMode && !isPreviewMode) 1 else 0)

  val drawerSearchables =
    remember(
      filteredTopItems,
      filteredHiddenFolders,
      filteredHiddenApps,
      showHiddenItems,
      drawerPrefixCount,
    ) {
      buildList<Triple<String, String, Int>> {
        filteredTopItems.forEachIndexed { idx, item ->
          when (item) {
            is DrawerTopItem.FolderItem ->
              add(Triple("folder_${item.section.folder.id}", item.section.folder.name, drawerPrefixCount + idx))
            is DrawerTopItem.AppItem ->
              add(Triple("app_${item.app.packageName}", item.app.label, drawerPrefixCount + idx))
          }
        }
        if (showHiddenItems && (filteredHiddenFolders.isNotEmpty() || filteredHiddenApps.isNotEmpty())) {
          val hiddenBase = drawerPrefixCount + filteredTopItems.size + 1
          filteredHiddenFolders.forEachIndexed { idx, section ->
            add(Triple("hidden_folder_${section.folder.id}", section.folder.name, hiddenBase + idx))
          }
          val hiddenAppsBase = hiddenBase + filteredHiddenFolders.size
          filteredHiddenApps.forEachIndexed { idx, app ->
            add(Triple("hidden_app_${app.packageName}", app.label, hiddenAppsBase + idx))
          }
        }
      }
    }

  val drawerSearchMatches =
    remember(drawerSearchables, searchQuery) {
      SearchMatchEngine.indexMatches(
        items = drawerSearchables,
        query = searchQuery,
        itemKey = { it.first },
        itemFields = { entry -> listOf("label" to entry.second) },
        includeFallbackWhenNoFieldMatches = true,
      )
    }

  var activeMatchIndex by remember { mutableIntStateOf(-1) }
  var immediateScrollToken by remember { mutableIntStateOf(0) }
  var lastQueryForReset by remember { mutableStateOf("") }
  var lastScrolledQuery by remember { mutableStateOf("") }

  LaunchedEffect(searchQuery, drawerSearchMatches.size) {
    activeMatchIndex =
      if (searchQuery != lastQueryForReset) {
        lastQueryForReset = searchQuery
        if (drawerSearchMatches.isEmpty()) -1 else 0
      } else {
        SearchMatchEngine.clampIndex(activeMatchIndex, drawerSearchMatches.size)
      }
  }

  val gridState = rememberLazyGridState()
  val density = LocalDensity.current.density
  val measuredRowHeights = remember { HashMap<Int, Int>() }
  LaunchedEffect(
    openedFolderId,
    activeState.isBlocklistMode,
    activeState.isLockNowActive,
    allowEmergencyAndKeyboards,
    canPasswordDeactivate,
    preferences.floatingDrawerButtonEnabled,
    trimmedQuery,
  ) {
    measuredRowHeights.clear()
    recordVisibleGridRowHeights(gridState, measuredRowHeights)
  }
  LaunchedEffect(gridState) {
    var lastViewportWidth = -1
    snapshotFlow {
      val info = gridState.layoutInfo
      info.viewportSize.width to info.visibleItemsInfo.map { it.row to it.size.height }
    }.collect { (viewportWidth, items) ->
      if (lastViewportWidth != -1 && viewportWidth != lastViewportWidth) {
        measuredRowHeights.clear()
      }
      lastViewportWidth = viewportWidth
      val frameMaxByRow = HashMap<Int, Int>()
      for ((row, height) in items) {
        if (row >= 0 && height > 0) {
          val prev = frameMaxByRow[row] ?: 0
          if (height > prev) frameMaxByRow[row] = height
        }
      }
      measuredRowHeights.putAll(frameMaxByRow)
    }
  }
  val showBackToTop by remember {
    derivedStateOf {
      gridState.firstVisibleItemIndex >= 2 ||
        (gridState.firstVisibleItemIndex >= 1 && gridState.firstVisibleItemScrollOffset > 200)
    }
  }
  LaunchedEffect(openedFolderId, activeState.isBlocklistMode) {
    gridState.scrollToItem(0)
  }

  LaunchedEffect(showDrawerSearchBar, searchQuery, drawerSearchMatches) {
    if (!showDrawerSearchBar || searchQuery.isBlank() || drawerSearchMatches.isEmpty()) {
      lastScrolledQuery = searchQuery
      return@LaunchedEffect
    }
    if (searchQuery != lastScrolledQuery) {
      delay(120L)
      lastScrolledQuery = searchQuery
      val gridIdx = drawerSearchables.getOrNull(drawerSearchMatches[0].itemListIndex)?.third
      if (gridIdx != null) {
        gridState.animateScrollToItem(gridIdx)
      }
    }
  }

  LaunchedEffect(immediateScrollToken) {
    if (immediateScrollToken == 0 || !showDrawerSearchBar) return@LaunchedEffect
    val target = drawerSearchMatches.getOrNull(activeMatchIndex) ?: return@LaunchedEffect
    val gridIdx = drawerSearchables.getOrNull(target.itemListIndex)?.third ?: return@LaunchedEffect
    gridState.animateScrollToItem(gridIdx)
  }

  val stepDrawerMatch: (Int) -> Unit = { delta ->
    if (drawerSearchMatches.isNotEmpty()) {
      activeMatchIndex =
        SearchMatchEngine.stepIndex(activeMatchIndex, drawerSearchMatches.size, delta)
      immediateScrollToken++
    }
  }

  val activeDrawerMatch = drawerSearchMatches.getOrNull(activeMatchIndex)
  val highlightColors = rememberSearchHighlightColors()

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 600.dp)
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
              imageVector = if (activeState.isBlocklistMode) Icons.Filled.Block else Icons.Filled.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              SingleLineFitText(
                text =
                  if (activeState.isBlocklistMode) "Specific Blocking"
                  else "Allowed Apps",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
              DrawerStatusSubtitle(activeState = activeState, isPreviewMode = isPreviewMode)
            }
          }
          IconButton(onClick = onClose, modifier = Modifier.testTag("close_drawer_button")) {
            Icon(Icons.Filled.Close, contentDescription = "Close drawer")
          }
        }

        DrawerHudHeaderStrip(
          preferences = preferences,
          activeState = activeState,
          onQuickDial = onQuickDial,
        )

        if (showDrawerSearchBar) {
          UnifiedSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search apps",
            matchCount = drawerSearchMatches.size,
            activeMatchIndex = activeMatchIndex,
            onPreviousMatch = { stepDrawerMatch(-1) },
            onNextMatch = { stepDrawerMatch(+1) },
            inputTestTag = "drawer_search_input",
            clearTestTag = "drawer_search_clear_button",
            prevTestTag = "drawer_search_prev_button",
            nextTestTag = "drawer_search_next_button",
            countTestTag = "drawer_search_match_count",
          )
        }

        var controlsExpanded by remember(isPreviewMode) { mutableStateOf(false) }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
          val hasFloatingToggle =
            preferences.floatingDrawerButtonEnabled &&
              !activeState.isBlocklistMode &&
              !isPreviewMode
          val hasDeactivateAction = activeState.isAnyLockActive && canPasswordDeactivate
          val hasAnyQuickControl =
            canShowExtendButtons || allowEmergencyAndKeyboards || hasDeactivateAction || hasFloatingToggle

          if (hasAnyQuickControl) {
            item(
              span = { GridItemSpan(maxLineSpan) },
              key = "drawer_quick_controls_card",
              contentType = "drawer_control_block",
            ) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().animateContentSize(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clickable { controlsExpanded = !controlsExpanded }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("drawer_quick_controls_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Quick Controls",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                      imageVector =
                        if (controlsExpanded) Icons.Filled.KeyboardArrowUp
                        else Icons.Filled.KeyboardArrowDown,
                      contentDescription = if (controlsExpanded) "Collapse controls" else "Expand controls",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                  }

                  if (controlsExpanded) {
                    Column(
                      modifier =
                        Modifier.fillMaxWidth()
                          .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      if (canShowExtendButtons) {
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                          FilledTonalButton(
                            onClick = {
                              val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                              if (preferences.extendActiveLockRequireUnlocked && km?.isKeyguardLocked == true) {
                                Toast.makeText(
                                  app,
                                  "Unlock your phone first before extending an active lock.",
                                  Toast.LENGTH_SHORT,
                                ).show()
                                return@FilledTonalButton
                              }
                              scope.launch {
                                val maxCap =
                                  if (preferences.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
                                  else STANDARD_MAX_DURATION_MINUTES
                                val prevEnd = activeState.lockNowEndTimeMillis
                                val updated =
                                  app.repository.extendLockNowSession(
                                    additionalMinutes = 15,
                                    maxDurationMinutes = maxCap,
                                  )
                                refreshTrigger++
                                VaultLockWidgetUpdater.refreshAllAsync(app)
                                val msg =
                                  if (updated != null && updated.endTimeMillis > prevEnd) {
                                    "Extended active lock by +15m"
                                  } else {
                                    "Already at maximum lock duration"
                                  }
                                Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
                              }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).testTag("drawer_extend_15m"),
                          ) {
                            Icon(Icons.Filled.AddAlert, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            SingleLineFitText("+15m")
                          }
                          FilledTonalButton(
                            onClick = {
                              val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                              if (preferences.extendActiveLockRequireUnlocked && km?.isKeyguardLocked == true) {
                                Toast.makeText(
                                  app,
                                  "Unlock your phone first before extending an active lock.",
                                  Toast.LENGTH_SHORT,
                                ).show()
                                return@FilledTonalButton
                              }
                              scope.launch {
                                val maxCap =
                                  if (preferences.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
                                  else STANDARD_MAX_DURATION_MINUTES
                                val prevEnd = activeState.lockNowEndTimeMillis
                                val updated =
                                  app.repository.extendLockNowSession(
                                    additionalMinutes = 60,
                                    maxDurationMinutes = maxCap,
                                  )
                                refreshTrigger++
                                VaultLockWidgetUpdater.refreshAllAsync(app)
                                val msg =
                                  if (updated != null && updated.endTimeMillis > prevEnd) {
                                    "Extended active lock by +1h"
                                  } else {
                                    "Already at maximum lock duration"
                                  }
                                Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
                              }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).testTag("drawer_extend_60m"),
                          ) {
                            Icon(Icons.Filled.AddAlert, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            SingleLineFitText("+1h")
                          }
                        }
                      }

                      if (allowEmergencyAndKeyboards) {
                        FilledTonalButton(
                          onClick = onLaunchDialer,
                          shape = RoundedCornerShape(10.dp),
                          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                          modifier = Modifier.fillMaxWidth(),
                        ) {
                          Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(Modifier.size(6.dp))
                          SingleLineFitText("Phone / Emergency")
                        }
                      }

                      if (hasDeactivateAction) {
                        OutlinedButton(
                          onClick = {
                            deactivateError = null
                            showDeactivateDialog = true
                          },
                          colors =
                            ButtonDefaults.outlinedButtonColors(
                              contentColor = MaterialTheme.colorScheme.error
                            ),
                          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                          shape = RoundedCornerShape(10.dp),
                          modifier = Modifier.fillMaxWidth().testTag("drawer_deactivate_all_button"),
                        ) {
                          Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(Modifier.size(6.dp))
                          SingleLineFitText(
                            if (requiredDeactivateKind == RequiredPasswordKind.ACCOUNTABILITY) {
                              "Deactivate (Accountability)"
                            } else {
                              "Deactivate Active Locks"
                            }
                          )
                        }
                      }

                      if (hasFloatingToggle) {
                        Row(
                          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Text(
                            text = "Floating Button",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                          )
                          Switch(
                            checked = !floatingButtonTempHidden,
                            onCheckedChange = { visible ->
                              ScreenLockController.setFloatingButtonTempHidden(!visible)
                              VaultLockAccessibilityService.requestFloatingButtonSync()
                            },
                            modifier = Modifier.testTag("drawer_floating_button_toggle"),
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          if (isLoadingDrawerApps && scopedApps.isEmpty()) {
            item(
              span = { GridItemSpan(maxLineSpan) },
              key = "drawer_loading_card",
              contentType = "drawer_loading_card",
            ) {
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("drawer_loading_card"),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Text(
                    text =
                      if (activeState.isBlocklistMode) "Loading blocked apps..."
                      else "Loading allowed apps...",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  LinearProgressIndicator(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .testTag("drawer_loading_progress"),
                  )
                  Text(
                    text = "Preparing your drawer layout",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else if (activeState.isBlocklistMode) {
            item(
              span = { GridItemSpan(maxLineSpan) },
              key = "drawer_blocklist_banner",
              contentType = "drawer_control_block",
            ) {
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = "Specific App Blocking Active (${scopedApps.size} blocked)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text =
                      if (scopedApps.isEmpty()) {
                        "Your blocklist is empty right now, so all normal apps on your phone are usable."
                      } else {
                        "You can use all other apps on your home screen normally. The apps listed below are blocked during this lock:"
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                }
              }
            }

            if (scopedApps.isNotEmpty()) {
              items(
                items = scopedApps,
                key = { "blocked_${it.packageName}" },
                contentType = { "drawer_blocked_app_tile" },
              ) { appInfo ->
                Surface(
                  shape = MaterialTheme.shapes.medium,
                  color = MaterialTheme.colorScheme.surfaceContainer,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                  modifier =
                    Modifier.animateItem()
                      .clip(MaterialTheme.shapes.medium)
                      .clickable {
                        Toast.makeText(
                          app,
                          "${appInfo.label} is blocked right now",
                          Toast.LENGTH_SHORT,
                        ).show()
                      },
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    AppIconThumbnail(
                      packageName = appInfo.packageName,
                      contentDescription = appInfo.label,
                      size = 44.dp,
                    )
                    Text(
                      text = appInfo.label,
                      style = MaterialTheme.typography.bodyMedium,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      textAlign = TextAlign.Center,
                    )
                    Text(
                      text = "Blocked",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.error,
                    )
                  }
                }
              }
            }
          } else {

            if (activeFolder != null) {
              item(
                span = { GridItemSpan(maxLineSpan) },
                key = "drawer_folder_header_${activeFolder.folder.id}",
                contentType = "drawer_control_block",
              ) {
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.surfaceContainerHigh,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    IconButton(
                      onClick = { openedFolderId = null },
                      modifier = Modifier.testTag("drawer_folder_back_button"),
                    ) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to all apps",
                      )
                    }
                    Icon(
                      imageVector = Icons.Filled.FolderOpen,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                      text = activeFolder.folder.name,
                      style = MaterialTheme.typography.titleMedium,
                      modifier = Modifier.weight(1f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${activeFolder.apps.size}",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(end = 10.dp),
                    )
                  }
                }
              }

              items(
                items = activeFolder.apps,
                key = { "opened_${it.packageName}" },
                contentType = { "drawer_app_tile" },
              ) { appInfo ->
                DrawerAppTile(
                  appInfo = appInfo,
                  onClick = { onLaunchPackage(appInfo.packageName, activeProfileListId, isPreviewMode) },
                  modifier = Modifier.animateItem(),
                )
              }
            } else if (scopedApps.isEmpty()) {
              item(
                span = { GridItemSpan(maxLineSpan) },
                key = "drawer_empty_card",
                contentType = "drawer_empty_card",
              ) {
                Surface(
                  shape = MaterialTheme.shapes.large,
                  color = MaterialTheme.colorScheme.surfaceContainer,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text("No allowed apps yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                      text =
                        if (allowEmergencyAndKeyboards) {
                          "Emergency Calls & Keyboards are enabled in Settings. Add more apps in the Lists tab."
                        } else {
                          "No apps are pre-allowed. Add exceptions in the Lists tab or enable Emergency & Keyboards in Settings."
                        },
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      textAlign = TextAlign.Center,
                    )
                  }
                }
              }
            } else {
              // Unified mixed grid: visible folders and visible root apps together in exact configured order
              items(
                items = filteredTopItems,
                key = { it.stableKey },
                contentType = {
                  when (it) {
                    is DrawerTopItem.FolderItem -> "drawer_folder_tile"
                    is DrawerTopItem.AppItem -> "drawer_app_tile"
                  }
                },
              ) { topItem ->
                when (topItem) {
                  is DrawerTopItem.FolderItem -> {
                    val itemKey = "folder_${topItem.section.folder.id}"
                    DrawerFolderTile(
                      section = topItem.section,
                      isHiddenStyle = false,
                      highlightedName =
                        buildHighlightedText(
                          text = topItem.section.folder.name,
                          tokens = searchTokens,
                          colors = highlightColors,
                          activeRange = activeRangeForField(activeDrawerMatch, itemKey, "label"),
                        ),
                      isActiveMatch = activeDrawerMatch?.itemKey == itemKey,
                      onClick = { openedFolderId = topItem.section.folder.id },
                      modifier = Modifier.animateItem(),
                    )
                  }
                  is DrawerTopItem.AppItem -> {
                    val itemKey = "app_${topItem.app.packageName}"
                    DrawerAppTile(
                      appInfo = topItem.app,
                      highlightedLabel =
                        buildHighlightedText(
                          text = topItem.app.label,
                          tokens = searchTokens,
                          colors = highlightColors,
                          activeRange = activeRangeForField(activeDrawerMatch, itemKey, "label"),
                        ),
                      isActiveMatch = activeDrawerMatch?.itemKey == itemKey,
                      onClick = { onLaunchPackage(topItem.app.packageName, activeProfileListId, isPreviewMode) },
                      modifier = Modifier.animateItem(),
                    )
                  }
                }
              }

              if (filteredTopItems.isEmpty() && !showHiddenItems) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "all_hidden_or_filtered") {
                  Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text =
                        if (trimmedQuery.isNotEmpty()) {
                          "No visible apps match \"$searchQuery\"."
                        } else {
                          "All allowed apps are currently tucked into Hidden below."
                        },
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      textAlign = TextAlign.Center,
                      modifier = Modifier.fillMaxWidth().padding(20.dp),
                    )
                  }
                }
              }

              if (
                showHiddenItems &&
                  (filteredHiddenFolders.isNotEmpty() || filteredHiddenApps.isNotEmpty())
              ) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "hidden_section_header") {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    HorizontalDivider(modifier = Modifier.padding(bottom = 6.dp))
                    Text(
                      text = "Hidden Folders & Apps",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                      text =
                        "Tap a hidden folder or app to open it. Manage hidden items inside Allagí Settings → Cosmetics → Drawer Layout.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                items(
                  items = filteredHiddenFolders,
                  key = { "hidden_folder_${it.folder.id}" },
                  contentType = { "drawer_hidden_folder_tile" },
                ) { section ->
                  val itemKey = "hidden_folder_${section.folder.id}"
                  DrawerFolderTile(
                    section = section,
                    isHiddenStyle = true,
                    highlightedName =
                      buildHighlightedText(
                        text = section.folder.name,
                        tokens = searchTokens,
                        colors = highlightColors,
                        activeRange = activeRangeForField(activeDrawerMatch, itemKey, "label"),
                      ),
                    isActiveMatch = activeDrawerMatch?.itemKey == itemKey,
                    onClick = { openedFolderId = section.folder.id },
                    modifier = Modifier.animateItem(),
                  )
                }

                items(
                  items = filteredHiddenApps,
                  key = { "hidden_${it.packageName}" },
                  contentType = { "drawer_hidden_app_tile" },
                ) { appInfo ->
                  val itemKey = "hidden_app_${appInfo.packageName}"
                  HiddenDrawerAppTile(
                    appInfo = appInfo,
                    highlightedLabel =
                      buildHighlightedText(
                        text = appInfo.label,
                        tokens = searchTokens,
                        colors = highlightColors,
                        activeRange = activeRangeForField(activeDrawerMatch, itemKey, "label"),
                      ),
                    isActiveMatch = activeDrawerMatch?.itemKey == itemKey,
                    onLaunch = { onLaunchPackage(appInfo.packageName, activeProfileListId, isPreviewMode) },
                    modifier = Modifier.animateItem(),
                  )
                }
              }

              if (organized.hasAnyHiddenContent) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "unhide_apps_footer") {
                  Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    TextButton(
                      onClick = { showHiddenItems = !showHiddenItems },
                      colors =
                        ButtonDefaults.textButtonColors(
                          contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                      modifier = Modifier.testTag("drawer_hidden_toggle_button"),
                    ) {
                      Text(
                        text =
                          if (showHiddenItems) "Hide hidden items"
                          else "Hidden (${organized.totalHiddenEntryCount})",
                        style = MaterialTheme.typography.labelMedium,
                      )
                    }
                  }
                }
              }
            }
          }
        }

          BackToTopButton(
            visible = showBackToTop,
            onClick = {
              scope.launch {
                smoothScrollGridToTop(
                  gridState = gridState,
                  measuredRowHeights = measuredRowHeights,
                  density = density,
                )
              }
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 10.dp),
          )
        }
      }
    }
  }

  if (showDeactivateDialog) {
    val isAcc = requiredDeactivateKind == RequiredPasswordKind.ACCOUNTABILITY
    VerifyPasswordDialog(
      title = "Deactivate Active Locks",
      subtitle =
        if (isAcc) {
          "Accountability Lock requires your Accountability Password to turn off the current lock session and any currently active schedules. Upcoming schedules stay enabled."
        } else {
          "Enter your deactivation password to turn off the current lock session and any currently active schedules. Upcoming schedules stay enabled."
        },
      confirmLabel = "Deactivate Active",
      isDestructive = true,
      isAccountabilityPassword = isAcc,
      errorMessage = deactivateError,
      isVerifying = isVerifying,
      hasBoundNfc = preferences.hasAccountabilityNfcTag,
      hasBoundQr = preferences.hasAccountabilityQrCode,
      onVerifyPartnerToken = { token, isNfc, cb ->
        scope.launch {
          val err = app.expansionStore.verifyAccountabilityNfcOrQrWithCooldown(token, isNfc)
          if (err != null) {
            cb(err, null)
          } else {
            cb(null, "$partnerUnlockNonce:${if (isNfc) "NFC" else "QR"}:$token")
          }
        }
      },
      onDismiss = {
        showDeactivateDialog = false
        deactivateError = null
      },
      onConfirm = { candidate ->
        scope.launch {
          isVerifying = true
          // Re-evaluate fresh state before accepting so a schedule that just started is honored
          val freshPrefs = app.repository.getPreferences()
          val freshSchedules = app.repository.getEnabledSchedules()
          val freshCal = Calendar.getInstance()
          val freshActiveIds =
            freshSchedules
              .asSequence()
              .filter {
                LockEvaluator.isScheduleActiveAt(
                  it,
                  freshCal,
                  freshPrefs.allowExtendedLockDuration,
                  freshPrefs.vacationPauseUntilMillis,
                )
              }
              .map { it.id }
              .toSet()
          val freshKind =
            AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
              prefs = freshPrefs,
              schedules = freshSchedules,
              activeScheduleIds = freshActiveIds,
            )
          val verifyError: String? =
            when (freshKind) {
              RequiredPasswordKind.ACCOUNTABILITY -> {
                val prefix = "$partnerUnlockNonce:"
                if (candidate.startsWith(prefix)) {
                  val rest = candidate.removePrefix(prefix)
                  val sep = rest.indexOf(':')
                  if (sep > 0) {
                    val isNfc = rest.substring(0, sep) == "NFC"
                    val token = rest.substring(sep + 1)
                    app.expansionStore.verifyAccountabilityNfcOrQrWithCooldown(token, isNfc)
                  } else {
                    app.repository.verifyAccountabilityPasswordWithCooldown(candidate)
                  }
                } else {
                  app.repository.verifyAccountabilityPasswordWithCooldown(candidate)
                }
              }
              RequiredPasswordKind.DEACTIVATION -> {
                if (app.repository.verifyDeactivationPassword(candidate)) null
                else "Incorrect deactivation password."
              }
              RequiredPasswordKind.NONE -> null
            }
          if (verifyError != null) {
            deactivateError = verifyError
            isVerifying = false
            return@launch
          }
          ScreenLockController.setDeferredScheduleLockPending(false)
          val result =
            app.repository.deactivateCurrentlyActiveLocksAndSchedules(
              endReason =
                if (freshKind == RequiredPasswordKind.ACCOUNTABILITY) {
                  "Deactivated Active with Accountability Password"
                } else {
                  "Deactivated Active with Password"
                }
            )
          result.deactivatedScheduleIds.forEach { ScreenLockController.cancelScheduleAlarm(app, it) }
          ScreenLockController.syncScheduleAlarms(
            context = app,
            schedules = result.remainingEnabledSchedules,
            lockAtScheduleStart = preferences.lockAtScheduleStart,
            allowExtendedLockDuration = preferences.allowExtendedLockDuration,
            vacationPauseUntilMillis = freshPrefs.vacationPauseUntilMillis,
          )
          ScreenLockController.syncKeyguardBiometricRestriction(
            context = app,
            lockActive = false,
            disableFaceUnlock = preferences.disableFaceUnlockWhileLocked,
          )
          NotificationMuteController.syncOnStateChange(
            context = app,
            activeState = ActiveLockState(),
            prefs = freshPrefs,
            nowMillis = System.currentTimeMillis(),
          )
          LockSessionForegroundService.stop(app)
          VaultLockAccessibilityService.requestFloatingButtonSync()
          VaultLockWidgetUpdater.refreshAllAsync(app)
          isVerifying = false
          showDeactivateDialog = false
          refreshTrigger++
          onDeactivatedAll()
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerHudHeaderStrip(
  preferences: VaultLockPreferences,
  activeState: ActiveLockState,
  onQuickDial: (String) -> Unit,
) {
  val context = LocalContext.current
  val hasCameraFlash =
    remember(context) {
      context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
    }
  val pinnedNumbers =
    remember(preferences.drawerPinnedDialNumbers) {
      preferences.drawerPinnedDialNumbers
        .split(',', '\n', ';')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(5)
    }
  val showCountdownChip = preferences.drawerShowCountdown && activeState.isAnyLockActive
  val showTorch = preferences.drawerShowTorchToggle && hasCameraFlash
  val showClockBattery = preferences.drawerShowClockBattery

  if (!showClockBattery && !showCountdownChip && !showTorch && pinnedNumbers.isEmpty()) {
    return
  }

  val is24Hour = resolveIs24Hour(context, preferences.timeFormatPreference)
  val clockAndBattery by
    produceState(
      initialValue = "" to 0,
      key1 = showClockBattery,
      key2 = is24Hour,
    ) {
      if (!showClockBattery) return@produceState
      val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
      val fmt = SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault())
      while (isActive) {
        val timeText = fmt.format(Date())
        val bmPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val pct =
          if (bmPct in 0..100) {
            bmPct
          } else {
            val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val lvl = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (lvl >= 0 && scale > 0) ((lvl * 100f) / scale).toInt().coerceIn(0, 100) else 0
          }
        value = timeText to pct
        delay(15_000L)
      }
    }

  val liveRemainingMillis by
    produceState(
      initialValue = 0L,
      key1 = showCountdownChip,
      key2 = activeState,
      key3 = preferences.allowExtendedLockDuration,
    ) {
      if (!showCountdownChip) return@produceState
      while (isActive) {
        val now = System.currentTimeMillis()
        val rem =
          when {
            activeState.isLockNowActive -> (activeState.lockNowEndTimeMillis - now).coerceAtLeast(0L)
            activeState.activeSchedule != null ->
              LockEvaluator.computeActiveScheduleRemainingMillis(
                schedule = activeState.activeSchedule!!,
                nowMillis = now,
                allowExtendedLockDuration = preferences.allowExtendedLockDuration,
                vacationPauseUntilMillis = preferences.vacationPauseUntilMillis,
              )
            else -> 0L
          }
        value = rem
        if (rem == 0L) break
        delay(1000L)
      }
    }

  var torchEnabled by remember { mutableStateOf(false) }
  val cameraManager =
    remember(context, showTorch) {
      if (showTorch) context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager else null
    }
  val flashCameraId =
    remember(cameraManager) {
      runCatching {
        cameraManager?.cameraIdList?.firstOrNull { id ->
          cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) ==
            true
        }
      }.getOrNull()
    }
  DisposableEffect(flashCameraId, cameraManager) {
    onDispose {
      if (torchEnabled && flashCameraId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        runCatching { cameraManager?.setTorchMode(flashCameraId, false) }
      }
    }
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().testTag("drawer_hud_strip"),
  ) {
    FlowRow(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (showClockBattery && clockAndBattery.first.isNotEmpty()) {
        StatusPill(
          text =
            if (clockAndBattery.second > 0) "${clockAndBattery.first} • ${clockAndBattery.second}%"
            else clockAndBattery.first,
          containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor = MaterialTheme.colorScheme.onSurface,
        )
      }
      if (showCountdownChip && liveRemainingMillis > 0L) {
        StatusPill(
          text = "${formatRemainingMillis(liveRemainingMillis)} left",
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
      if (showTorch && flashCameraId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Surface(
          onClick = {
            val next = !torchEnabled
            val ok =
              runCatching {
                cameraManager?.setTorchMode(flashCameraId, next)
                true
              }.getOrDefault(false)
            if (ok) {
              torchEnabled = next
            } else {
              Toast.makeText(context, "Unable to toggle flashlight", Toast.LENGTH_SHORT).show()
            }
          },
          shape = RoundedCornerShape(999.dp),
          color =
            if (torchEnabled) MaterialTheme.colorScheme.tertiaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          border =
            BorderStroke(
              1.dp,
              if (torchEnabled) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.outlineVariant,
            ),
          modifier = Modifier.testTag("drawer_hud_torch_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector =
                if (torchEnabled) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
              contentDescription = if (torchEnabled) "Turn flashlight off" else "Turn flashlight on",
              tint =
                if (torchEnabled) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = if (torchEnabled) "Flashlight On" else "Flashlight",
              style = MaterialTheme.typography.labelMedium,
              color =
                if (torchEnabled) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
      pinnedNumbers.forEachIndexed { idx, number ->
        Surface(
          onClick = { onQuickDial(number) },
          shape = RoundedCornerShape(999.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
          modifier = Modifier.testTag("drawer_quick_dial_$idx"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Call,
              contentDescription = "Dial $number",
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = number,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DrawerFolderTile(
  section: DrawerFolderSection,
  isHiddenStyle: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  highlightedName: AnnotatedString? = null,
  isActiveMatch: Boolean = false,
) {
  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          isActiveMatch -> MaterialTheme.colorScheme.primary
          isHiddenStyle -> MaterialTheme.colorScheme.outlineVariant
          else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        },
      animationSpec = tween(180),
      label = "drawer_folder_tile_border",
    )
  Surface(
    shape = MaterialTheme.shapes.medium,
    color =
      if (isHiddenStyle) MaterialTheme.colorScheme.surfaceContainerLow
      else MaterialTheme.colorScheme.surfaceContainerHigh,
    border = BorderStroke(if (isActiveMatch) 1.5.dp else 1.dp, borderColor),
    modifier =
      modifier
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick)
        .testTag(
          if (isHiddenStyle) "drawer_hidden_folder_${section.folder.id}"
          else "drawer_folder_${section.folder.id}"
        ),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
              if (isHiddenStyle) MaterialTheme.colorScheme.surfaceContainerHigh
              else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            ),
      ) {
        Icon(
          imageVector = Icons.Filled.Folder,
          contentDescription = section.folder.name,
          tint =
            if (isHiddenStyle) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(28.dp),
        )
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = highlightedName ?: AnnotatedString(section.folder.name),
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "${section.apps.size} ${if (section.apps.size == 1) "app" else "apps"}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun DrawerAppTile(
  appInfo: InstalledAppInfo,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  highlightedLabel: AnnotatedString? = null,
  isActiveMatch: Boolean = false,
) {
  val borderColor by
    animateColorAsState(
      targetValue =
        if (isActiveMatch) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
      animationSpec = tween(180),
      label = "drawer_app_tile_border",
    )
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(if (isActiveMatch) 1.5.dp else 1.dp, borderColor),
    modifier =
      modifier
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick)
        .testTag("drawer_app_${appInfo.packageName}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AppIconThumbnail(
        packageName = appInfo.packageName,
        contentDescription = appInfo.label,
        size = 48.dp,
      )
      Text(
        text = highlightedLabel ?: AnnotatedString(appInfo.label),
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun HiddenDrawerAppTile(
  appInfo: InstalledAppInfo,
  onLaunch: () -> Unit,
  modifier: Modifier = Modifier,
  highlightedLabel: AnnotatedString? = null,
  isActiveMatch: Boolean = false,
) {
  val borderColor by
    animateColorAsState(
      targetValue =
        if (isActiveMatch) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
      animationSpec = tween(180),
      label = "drawer_hidden_app_tile_border",
    )
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(if (isActiveMatch) 1.5.dp else 1.dp, borderColor),
    modifier =
      modifier
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onLaunch)
        .testTag("drawer_hidden_app_${appInfo.packageName}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AppIconThumbnail(
        packageName = appInfo.packageName,
        contentDescription = appInfo.label,
        size = 44.dp,
      )
      Text(
        text = highlightedLabel ?: AnnotatedString(appInfo.label),
        style = MaterialTheme.typography.bodySmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun DrawerStatusSubtitle(
  activeState: ActiveLockState,
  isPreviewMode: Boolean = false,
) {
  val statusLabel by
    produceState(
      initialValue = "Allowed Apps Drawer",
      key1 = activeState,
      key2 = isPreviewMode,
    ) {
      if (isPreviewMode && activeState.activeListName != null) {
        value = "Preview • ${activeState.activeListName}"
      } else if (activeState.isLockNowActive) {
        while (true) {
          val rem = (activeState.lockNowEndTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
          value =
            if (activeState.isBlocklistMode) "Specific Blocking • ${formatRemainingMillis(rem)} left"
            else "Lock Now • ${formatRemainingMillis(rem)} left"
          if (rem == 0L) break
          delay(1000L)
        }
      } else {
        value =
          if (activeState.activeSchedule != null) {
            val base = activeState.activeSchedule.label.ifBlank { "Scheduled Lock" }
            if (activeState.isBlocklistMode) "$base • Specific Blocking"
            else "$base Active"
          } else {
            activeState.activeListName?.let { "Preview • $it" } ?: "Allowed Apps Preview"
          }
      }
    }

  Text(
    text = statusLabel,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
  )
}

private fun recordVisibleGridRowHeights(
  gridState: LazyGridState,
  measuredRowHeights: MutableMap<Int, Int>,
) {
  val frameMaxByRow = HashMap<Int, Int>()
  for (item in gridState.layoutInfo.visibleItemsInfo) {
    val row = item.row
    val height = item.size.height
    if (row >= 0 && height > 0) {
      val prev = frameMaxByRow[row] ?: 0
      if (height > prev) frameMaxByRow[row] = height
    }
  }
  measuredRowHeights.putAll(frameMaxByRow)
}

private fun computeRemainingDistanceToTopPx(
  gridState: LazyGridState,
  measuredRowHeights: Map<Int, Int>,
): Float {
  if (gridState.firstVisibleItemIndex == 0) {
    return gridState.firstVisibleItemScrollOffset.coerceAtLeast(0).toFloat()
  }
  val info = gridState.layoutInfo
  val visible = info.visibleItemsInfo
  if (visible.isEmpty()) return 0f

  val item0 = visible.firstOrNull { it.index == 0 }
  if (item0 != null) {
    return (-item0.offset.y).coerceAtLeast(0).toFloat()
  }

  val topVisible = visible.filter { it.row >= 0 }.minByOrNull { it.row } ?: return 0f
  val spacing = info.mainAxisItemSpacing
  val fallbackRowHeight =
    visible.asSequence().map { it.size.height }.filter { it > 0 }.maxOrNull() ?: 160

  var distancePx = (-topVisible.offset.y).coerceAtLeast(0).toFloat()
  for (row in 0 until topVisible.row) {
    val h = measuredRowHeights[row] ?: fallbackRowHeight
    distancePx += h + spacing
  }
  return distancePx
}

/**
 * Scrolls a mixed-span [LazyVerticalGrid] smoothly to `(0, 0)` in one continuous eased motion.
 * Standard [LazyGridState.animateScrollToItem] divides full-width header rows by the grid's column
 * count when estimating distance, causing it to decelerate, pause near the top controls, and start
 * a second animation. Tracking measured row heights and dynamically locking onto item 0 once it
 * enters the viewport eliminates that mid-scroll stall.
 */
private suspend fun smoothScrollGridToTop(
  gridState: LazyGridState,
  measuredRowHeights: MutableMap<Int, Int>,
  density: Float,
) {
  if (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0) return

  recordVisibleGridRowHeights(gridState, measuredRowHeights)
  val initialDistancePx = computeRemainingDistanceToTopPx(gridState, measuredRowHeights)
  if (initialDistancePx <= 0f) {
    gridState.scrollToItem(0)
    return
  }

  val safeDensity = density.coerceAtLeast(0.5f)
  val distanceDp = initialDistancePx / safeDensity
  val durationMs = (280f + distanceDp * 0.16f).toLong().coerceIn(320L, 650L)
  val durationNanos = durationMs * 1_000_000L

  gridState.scroll(MutatePriority.Default) {
    var startNanos = -1L
    var previousEased = 0f

    while (true) {
      var done = false
      withFrameNanos { frameNanos ->
        if (startNanos < 0L) startNanos = frameNanos
        val elapsedNanos = (frameNanos - startNanos).coerceAtLeast(0L)
        val rawT = (elapsedNanos.toFloat() / durationNanos.toFloat()).coerceIn(0f, 1f)
        val eased = FastOutSlowInEasing.transform(rawT)

        recordVisibleGridRowHeights(gridState, measuredRowHeights)
        val remainingPx = computeRemainingDistanceToTopPx(gridState, measuredRowHeights)

        if (remainingPx <= 0f) {
          done = true
          return@withFrameNanos
        }

        if (rawT >= 1f) {
          // Consume any sub-pixel remainder on the final frame.
          scrollBy(-(remainingPx + 1f))
          done = true
          return@withFrameNanos
        }

        val remainingEased = (1f - previousEased).coerceAtLeast(1e-4f)
        val stepFraction = ((eased - previousEased) / remainingEased).coerceIn(0f, 1f)
        val stepPx = remainingPx * stepFraction
        previousEased = eased

        if (stepPx > 0f) {
          val consumed = scrollBy(-stepPx)
          if (consumed == 0f && stepPx >= 1f) {
            done = true
          }
        }

        if (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0) {
          done = true
        }
      }
      if (done) break
    }
  }

  if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
    gridState.animateScrollToItem(0)
  }
}

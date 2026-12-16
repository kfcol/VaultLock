package com.example.ui.drawer

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.VaultLockApp
import com.example.data.AllowlistEnforcementAction
import com.example.data.ScheduleEntity
import com.example.data.VaultLockPreferences
import com.example.domain.AccountabilityAttemptLimiter
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.ActiveLockState
import com.example.domain.FocusStatsCalculator
import com.example.domain.LockEvaluator
import com.example.domain.RequiredPasswordKind
import com.example.domain.formatRemainingMillis
import com.example.domain.formatTimestampAsTime
import com.example.domain.resolveIs24Hour
import com.example.service.LockSessionForegroundService
import com.example.service.NotificationMuteController
import com.example.service.ScreenLockController
import com.example.service.VaultLockAccessibilityService
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.HoldToActionButton
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.theme.VaultLockTheme
import com.example.ui.widget.VaultLockWidgetUpdater
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BlockedAppActivity : ComponentActivity() {

  private var blockedPackage by mutableStateOf("")
  private var explicitListName by mutableStateOf<String?>(null)
  private var explicitReasonSubtitle by mutableStateOf<String?>(null)
  private var showDrawerButtonExtra by mutableStateOf(false)
  private var isSettingsPageBlockExtra by mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    readExtras(intent)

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
        BlockedAppPopupContent(
          app = app,
          blockedPackage = blockedPackage,
          explicitListName = explicitListName,
          explicitReasonSubtitle = explicitReasonSubtitle,
          showDrawerButtonExtra = showDrawerButtonExtra,
          isSettingsPageBlock = isSettingsPageBlockExtra,
          preferences = prefs,
          onOpenDrawer = {
            startActivity(
              Intent(this, AllowedLauncherActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
              }
            )
            finishAndRemoveTask()
          },
          onReturnToSettings = { returnToSettingsAndFinish() },
          onReturnHome = { returnToHomeAndFinish() },
          onDeactivatedAll = { returnToHomeAndFinish() },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    readExtras(intent)
  }

  private fun readExtras(intent: Intent?) {
    blockedPackage = intent?.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
    explicitListName = intent?.getStringExtra(EXTRA_LIST_NAME)?.takeIf { it.isNotBlank() }
    explicitReasonSubtitle =
      intent?.getStringExtra(EXTRA_REASON_SUBTITLE)?.takeIf { it.isNotBlank() }
    showDrawerButtonExtra = intent?.getBooleanExtra(EXTRA_SHOW_DRAWER_BUTTON, false) == true
    isSettingsPageBlockExtra = intent?.getBooleanExtra(EXTRA_IS_SETTINGS_PAGE_BLOCK, false) == true
  }

  override fun onStart() {
    super.onStart()
    isVisible = true
    currentBlockedPackage = blockedPackage.ifBlank { null }
    VaultLockAccessibilityService.requestFloatingButtonSync()
  }

  override fun onStop() {
    isVisible = false
    currentBlockedPackage = null
    super.onStop()
    VaultLockAccessibilityService.requestFloatingButtonSync()
    if (!isChangingConfigurations && !isFinishing) {
      finishAndRemoveTask()
    }
  }

  private fun returnToSettingsAndFinish() {
    val settingsIntent =
      Intent(Settings.ACTION_SETTINGS).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
      }
    val launched = runCatching { startActivity(settingsIntent); true }.getOrDefault(false)
    if (!launched) {
      returnToHomeAndFinish()
    } else {
      finishAndRemoveTask()
    }
  }

  private fun returnToHomeAndFinish() {
    val homeTriggered = VaultLockAccessibilityService.instance?.performHomeAction() == true
    if (!homeTriggered) {
      val homeIntent =
        Intent(Intent.ACTION_MAIN).apply {
          addCategory(Intent.CATEGORY_HOME)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      runCatching { startActivity(homeIntent) }
    }
    finishAndRemoveTask()
  }

  companion object {
    const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
    const val EXTRA_LIST_NAME = "extra_list_name"
    const val EXTRA_REASON_SUBTITLE = "extra_reason_subtitle"
    const val EXTRA_SHOW_DRAWER_BUTTON = "extra_show_drawer_button"
    const val EXTRA_IS_SETTINGS_PAGE_BLOCK = "extra_is_settings_page_block"

    @Volatile
    var isVisible: Boolean = false
      private set

    @Volatile
    var currentBlockedPackage: String? = null
      private set
  }
}

@Composable
private fun BlockedAppPopupContent(
  app: VaultLockApp,
  blockedPackage: String,
  explicitListName: String?,
  explicitReasonSubtitle: String?,
  showDrawerButtonExtra: Boolean,
  isSettingsPageBlock: Boolean,
  preferences: VaultLockPreferences,
  onOpenDrawer: () -> Unit,
  onReturnToSettings: () -> Unit,
  onReturnHome: () -> Unit,
  onDeactivatedAll: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var activeState by remember { mutableStateOf(ActiveLockState()) }
  var enabledSchedules by remember { mutableStateOf<List<ScheduleEntity>>(emptyList()) }
  var activeScheduleIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
  var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var hasEvaluatedOnce by remember { mutableStateOf(false) }
  var todayAttempts by remember { mutableIntStateOf(0) }
  var untilExitTriggerLabel by remember { mutableStateOf<String?>(null) }

  var showDeactivateDialog by remember { mutableStateOf(false) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  val useGoBackToSettings = isSettingsPageBlock && preferences.settingsPageBlockerReturnToSettings

  BackHandler {
    if (showDrawerButtonExtra ||
      activeState.resolvedAllowlistAction(preferences.allowlistEnforcementAction) ==
        AllowlistEnforcementAction.LOCKED_POPUP_AND_DRAWER
    ) {
      onOpenDrawer()
    } else if (useGoBackToSettings) {
      onReturnToSettings()
    } else {
      onReturnHome()
    }
  }

  LaunchedEffect(blockedPackage) {
    while (isActive) {
      val now = System.currentTimeMillis()
      app.repository.completeExpiredLockNowSessionIfNeeded(now)
      val session = app.repository.getLockSession()
      val schedules = app.repository.getEnabledSchedules()
      val appLists = app.repository.getAppLists()
      val prefs = app.repository.getPreferences()
      val dayKey = FocusStatsCalculator.dayKeyForMillis(now)
      todayAttempts =
        app.repository.getLockDayStats().firstOrNull { it.dayKey == dayKey }?.blockedAttempts ?: 0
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
      activeState = evaluated
      untilExitTriggerLabel = app.expansionStore.activeUntilExitTriggerLabel.value
      nowMillis = now
      hasEvaluatedOnce = true
      if (!evaluated.isAnyLockActive && explicitReasonSubtitle == null) {
        onReturnHome()
        break
      }
      delay(500L)
    }
  }

  val appLabel =
    remember(blockedPackage) {
      if (blockedPackage.isBlank()) {
        "Blocked App"
      } else {
        runCatching {
          val appInfo = context.packageManager.getApplicationInfo(blockedPackage, 0)
          context.packageManager.getApplicationLabel(appInfo).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: blockedPackage
      }
    }

  val remainingMillis =
    remember(activeState, nowMillis, preferences.allowExtendedLockDuration) {
      when {
        activeState.isLockNowActive ->
          (activeState.lockNowEndTimeMillis - nowMillis).coerceAtLeast(0L)
        activeState.activeSchedule != null ->
          LockEvaluator.computeActiveScheduleRemainingMillis(
            schedule = activeState.activeSchedule!!,
            nowMillis = nowMillis,
            allowExtendedLockDuration = preferences.allowExtendedLockDuration,
            vacationPauseUntilMillis = preferences.vacationPauseUntilMillis,
          )
        else -> 0L
      }
    }

  val is24Hour = resolveIs24Hour(context, preferences.timeFormatPreference)
  val durationSubtitle =
    remember(activeState, nowMillis, preferences.allowExtendedLockDuration, is24Hour, untilExitTriggerLabel) {
      when {
        activeState.isLockNowActive && !untilExitTriggerLabel.isNullOrBlank() -> {
          "Locks until leaving \"$untilExitTriggerLabel\""
        }
        activeState.isLockNowActive -> {
          "Available again at ${formatTimestampAsTime(activeState.lockNowEndTimeMillis, is24Hour)}"
        }
        activeState.activeSchedule != null -> {
          val sched = activeState.activeSchedule!!
          val label = sched.label.ifBlank { "Scheduled Block" }
          val untilText =
            LockEvaluator.formatScheduleActiveUntilLabel(
              schedule = sched,
              nowMillis = nowMillis,
              allowExtendedLockDuration = preferences.allowExtendedLockDuration,
              is24Hour = is24Hour,
              vacationPauseUntilMillis = preferences.vacationPauseUntilMillis,
            )
          "$label • $untilText"
        }
        else -> "Block is currently active"
      }
    }

  val showDrawerCta =
    showDrawerButtonExtra ||
      (!activeState.isBlocklistMode &&
        activeState.resolvedAllowlistAction(preferences.allowlistEnforcementAction) ==
          AllowlistEnforcementAction.LOCKED_POPUP_AND_DRAWER)

  val displayListName = activeState.activeListName ?: explicitListName
  val customTitle = preferences.blockedPopupTitle.trim()
  val customMessage = preferences.blockedPopupMessage.trim()
  val headlineTitle =
    if (customTitle.isNotBlank()) customTitle else "$appLabel is blocked"

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 24.dp, vertical = 20.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StatusPill(
            text = if (showDrawerCta) "PHONE LOCKED" else "APP BLOCKED",
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            dotColor = MaterialTheme.colorScheme.error,
          )
          if (preferences.blockedPopupShowAttempts && todayAttempts > 0) {
            StatusPill(
              text = "$todayAttempts attempts today",
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
          modifier = Modifier.size(92.dp),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (blockedPackage.isNotBlank()) {
              AppIconThumbnail(
                packageName = blockedPackage,
                contentDescription = appLabel,
                size = 60.dp,
              )
            } else {
              Icon(
                imageVector = Icons.Filled.Block,
                contentDescription = "Blocked app",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(44.dp),
              )
            }
          }
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = headlineTitle,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("blocked_app_title"),
          )
          if (explicitReasonSubtitle != null) {
            Text(
              text = explicitReasonSubtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
            )
          } else if (customMessage.isNotBlank()) {
            Text(
              text = customMessage,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          } else if (showDrawerCta) {
            Text(
              text = "The phone is currently locked. $appLabel is not in your Allowed Apps list.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          } else if (!displayListName.isNullOrBlank()) {
            Text(
              text = "Blocked by \"$displayListName\"",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }

        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "REMAINING TIME",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
              )
            }
            Text(
              text =
                if (hasEvaluatedOnce && activeState.isLockNowActive && !untilExitTriggerLabel.isNullOrBlank()) {
                  "Until Leave"
                } else if (hasEvaluatedOnce && remainingMillis > 0L) {
                  formatRemainingMillis(remainingMillis)
                } else if (hasEvaluatedOnce) {
                  "Active"
                } else {
                  "..."
                },
              style = MaterialTheme.typography.displayMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("blocked_app_remaining_duration"),
            )
            Text(
              text = durationSubtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }

        if (showDrawerCta) {
          Button(
            onClick = onOpenDrawer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(56.dp).testTag("blocked_app_open_drawer_button"),
          ) {
            Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            SingleLineFitText(
              text = "Go to Allowed Apps Drawer",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
        } else if (useGoBackToSettings) {
          Button(
            onClick = onReturnToSettings,
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth().height(54.dp).testTag("blocked_app_return_settings_button"),
          ) {
            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            SingleLineFitText(
              text = "Go Back to Settings",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
        } else {
          Button(
            onClick = onReturnHome,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("blocked_app_return_home_button"),
          ) {
            Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            SingleLineFitText(
              text = "Return to Home",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }

        if (activeState.isAnyLockActive && !activeState.isStrictNoCancel) {
          val requiredDeactivateKind =
            AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
              prefs = preferences,
              schedules = enabledSchedules,
              activeScheduleIds = activeScheduleIds,
            )
          val allowUnprotectedHold =
            AccountabilityLockPolicy.canUseUnprotectedBlockedPopupDeactivate(
              prefs = preferences,
              schedules = enabledSchedules,
              activeScheduleIds = activeScheduleIds,
            )

          if (requiredDeactivateKind != RequiredPasswordKind.NONE) {
            val isAcc = requiredDeactivateKind == RequiredPasswordKind.ACCOUNTABILITY
            OutlinedButton(
              onClick = {
                passwordError = null
                showDeactivateDialog = true
              },
              colors =
                ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
              shape = RoundedCornerShape(14.dp),
              modifier =
                Modifier.fillMaxWidth().height(48.dp).testTag("blocked_app_deactivate_button"),
            ) {
              Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              SingleLineFitText(
                text =
                  if (isAcc) "Deactivate Active Locks (Accountability)"
                  else "Deactivate Active Locks (Password)"
              )
            }
          } else if (hasEvaluatedOnce && allowUnprotectedHold) {
            HoldToActionButton(
              idleText = "Hold 2.5s to Deactivate Active",
              holdingText = "Keep holding to deactivate...",
              onCompleted = {
                scope.launch {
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
                  if (
                    AccountabilityLockPolicy.canUseUnprotectedBlockedPopupDeactivate(
                      prefs = freshPrefs,
                      schedules = freshSchedules,
                      activeScheduleIds = freshActiveIds,
                    )
                  ) {
                    deactivateActiveNow(app, freshPrefs, "Deactivated Active")
                    onDeactivatedAll()
                  } else {
                    passwordError = null
                    showDeactivateDialog = true
                  }
                }
              },
              modifier = Modifier.testTag("blocked_app_hold_deactivate_button"),
            )
          }
        }
      }
    }
  }

  if (showDeactivateDialog) {
    val dialogKind =
      AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
        prefs = preferences,
        schedules = enabledSchedules,
        activeScheduleIds = activeScheduleIds,
      )
    val isAcc = dialogKind == RequiredPasswordKind.ACCOUNTABILITY
    VerifyPasswordDialog(
      title = "Deactivate Active Locks",
      subtitle =
        if (isAcc) {
          "Accountability Lock requires your Accountability Password to stop currently active blocks or schedules. Upcoming schedules remain enabled."
        } else {
          "Enter your deactivation password to stop currently active blocks or schedules. Upcoming schedules remain enabled."
        },
      confirmLabel = "Deactivate Active",
      isDestructive = true,
      isAccountabilityPassword = isAcc,
      errorMessage = passwordError,
      isVerifying = isVerifying,
      onDismiss = {
        showDeactivateDialog = false
        passwordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        scope.launch {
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
              RequiredPasswordKind.ACCOUNTABILITY ->
                app.repository.verifyAccountabilityPasswordWithCooldown(candidate)
              RequiredPasswordKind.DEACTIVATION -> {
                if (app.repository.verifyDeactivationPassword(candidate)) null
                else "Incorrect deactivation password."
              }
              RequiredPasswordKind.NONE -> null
            }
          if (verifyError != null) {
            isVerifying = false
            passwordError = verifyError
          } else {
            val endReason =
              when (freshKind) {
                RequiredPasswordKind.ACCOUNTABILITY ->
                  "Deactivated Active with Accountability Password"
                RequiredPasswordKind.DEACTIVATION -> "Deactivated Active with Password"
                RequiredPasswordKind.NONE -> "Deactivated Active"
              }
            deactivateActiveNow(app, freshPrefs, endReason)
            isVerifying = false
            showDeactivateDialog = false
            onDeactivatedAll()
          }
        }
      },
    )
  }
}

private suspend fun deactivateActiveNow(
  app: VaultLockApp,
  preferences: VaultLockPreferences,
  endReason: String =
    if (preferences.hasDeactivationPassword) "Deactivated Active with Password"
    else "Deactivated Active",
) {
  ScreenLockController.setDeferredScheduleLockPending(false)
  val result = app.repository.deactivateCurrentlyActiveLocksAndSchedules(endReason = endReason)
  result.deactivatedScheduleIds.forEach {
    ScreenLockController.cancelScheduleAlarm(app, it)
  }
  ScreenLockController.syncScheduleAlarms(
    context = app,
    schedules = result.remainingEnabledSchedules,
    lockAtScheduleStart = preferences.lockAtScheduleStart,
    allowExtendedLockDuration = preferences.allowExtendedLockDuration,
    vacationPauseUntilMillis = preferences.vacationPauseUntilMillis,
  )
  ScreenLockController.syncKeyguardBiometricRestriction(
    context = app,
    lockActive = false,
    disableFaceUnlock = preferences.disableFaceUnlockWhileLocked,
  )
  NotificationMuteController.syncOnStateChange(
    context = app,
    activeState = ActiveLockState(),
    prefs = preferences,
    nowMillis = System.currentTimeMillis(),
  )
  LockSessionForegroundService.stop(app)
  VaultLockAccessibilityService.requestFloatingButtonSync()
  VaultLockWidgetUpdater.refreshAllAsync(app)
}

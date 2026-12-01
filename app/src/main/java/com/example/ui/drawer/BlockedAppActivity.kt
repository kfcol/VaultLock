package com.example.ui.drawer

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LockOpen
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
import com.example.data.VaultLockPreferences
import com.example.domain.ActiveLockState
import com.example.domain.LockEvaluator
import com.example.domain.formatRemainingMillis
import com.example.domain.formatTimestampAsTime
import com.example.domain.resolveIs24Hour
import com.example.service.LockSessionForegroundService
import com.example.service.ScreenLockController
import com.example.service.VaultLockAccessibilityService
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.HoldToActionButton
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.theme.VaultLockTheme
import com.example.ui.widget.VaultLockWidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BlockedAppActivity : ComponentActivity() {

  private var blockedPackage by mutableStateOf("")
  private var explicitListName by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    blockedPackage = intent?.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
    explicitListName = intent?.getStringExtra(EXTRA_LIST_NAME)?.takeIf { it.isNotBlank() }

    val app = application as VaultLockApp
    setContent {
      val prefs by
        app.repository.preferencesFlow.collectAsStateWithLifecycle(
          initialValue = VaultLockPreferences()
        )
      VaultLockTheme(
        appTheme = prefs.appTheme,
        followSystemTheme = prefs.followSystemTheme,
      ) {
        BlockedAppPopupContent(
          app = app,
          blockedPackage = blockedPackage,
          explicitListName = explicitListName,
          preferences = prefs,
          onReturnHome = { returnToHomeAndFinish() },
          onDeactivatedAll = { returnToHomeAndFinish() },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    blockedPackage = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
    explicitListName = intent.getStringExtra(EXTRA_LIST_NAME)?.takeIf { it.isNotBlank() }
  }

  override fun onStart() {
    super.onStart()
    isVisible = true
    currentBlockedPackage = blockedPackage.ifBlank { null }
    VaultLockAccessibilityService.requestFloatingButtonSync()
  }

  override fun onStop() {
    val pkgToKill = blockedPackage
    isVisible = false
    currentBlockedPackage = null
    super.onStop()
    VaultLockAccessibilityService.requestFloatingButtonSync()
    if (!isChangingConfigurations && !isFinishing) {
      if (pkgToKill.isNotBlank()) {
        killBlockedPackageInBackground(pkgToKill)
      }
      finishAndRemoveTask()
    }
  }

  private fun returnToHomeAndFinish() {
    val pkgToKill = blockedPackage
    val homeTriggered = VaultLockAccessibilityService.instance?.performHomeAction() == true
    if (!homeTriggered) {
      val homeIntent =
        Intent(Intent.ACTION_MAIN).apply {
          addCategory(Intent.CATEGORY_HOME)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      runCatching { startActivity(homeIntent) }
    }
    if (pkgToKill.isNotBlank()) {
      killBlockedPackageInBackground(pkgToKill)
    }
    finishAndRemoveTask()
  }

  private fun killBlockedPackageInBackground(targetPackage: String) {
    val appContext = applicationContext
    val handler = Handler(Looper.getMainLooper())
    longArrayOf(350L, 900L).forEach { delayMs ->
      handler.postDelayed(
        {
          runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.killBackgroundProcesses(targetPackage)
          }
        },
        delayMs,
      )
    }
  }

  companion object {
    const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
    const val EXTRA_LIST_NAME = "extra_list_name"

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
  preferences: VaultLockPreferences,
  onReturnHome: () -> Unit,
  onDeactivatedAll: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var activeState by remember { mutableStateOf(ActiveLockState()) }
  var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var hasEvaluatedOnce by remember { mutableStateOf(false) }

  var showDeactivateDialog by remember { mutableStateOf(false) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  BackHandler { onReturnHome() }

  LaunchedEffect(blockedPackage) {
    while (isActive) {
      val now = System.currentTimeMillis()
      app.repository.completeExpiredLockNowSessionIfNeeded(now)
      val session = app.repository.getLockSession()
      val schedules = app.repository.getEnabledSchedules()
      val appLists = app.repository.getAppLists()
      val prefs = app.repository.getPreferences()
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
        )
      activeState = evaluated
      nowMillis = now
      hasEvaluatedOnce = true
      if (!evaluated.isAnyLockActive) {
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
          )
        else -> 0L
      }
    }

  val is24Hour = resolveIs24Hour(context, preferences.timeFormatPreference)
  val durationSubtitle =
    remember(activeState, nowMillis, preferences.allowExtendedLockDuration, is24Hour) {
      when {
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
            )
          "$label • $untilText"
        }
        else -> "Block is currently active"
      }
    }

  val displayListName = activeState.activeListName ?: explicitListName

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
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        StatusPill(
          text = "APP BLOCKED",
          containerColor = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
          dotColor = MaterialTheme.colorScheme.error,
        )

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
            text = "$appLabel is blocked",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("blocked_app_title"),
          )
          if (!displayListName.isNullOrBlank()) {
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
                if (hasEvaluatedOnce && remainingMillis > 0L) {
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

        if (preferences.hasDeactivationPassword) {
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
            SingleLineFitText(text = "Deactivate All Locks (Password)")
          }
        } else if (preferences.allowUnprotectedBlockedPopupDeactivate) {
          HoldToActionButton(
            idleText = "Hold 2.5s to Deactivate All",
            holdingText = "Keep holding to deactivate...",
            onCompleted = {
              scope.launch {
                deactivateAllNow(app, preferences.disableFaceUnlockWhileLocked)
                onDeactivatedAll()
              }
            },
            modifier = Modifier.testTag("blocked_app_hold_deactivate_button"),
          )
        }
      }
    }
  }

  if (showDeactivateDialog) {
    VerifyPasswordDialog(
      title = "Deactivate All Locks",
      subtitle = "Enter your deactivation password to stop all active blocks and schedules.",
      confirmLabel = "Deactivate All",
      isDestructive = true,
      errorMessage = passwordError,
      isVerifying = isVerifying,
      onDismiss = {
        showDeactivateDialog = false
        passwordError = null
      },
      onConfirm = { candidate ->
        isVerifying = true
        scope.launch {
          val ok = app.repository.verifyDeactivationPassword(candidate)
          if (!ok) {
            isVerifying = false
            passwordError = "Incorrect deactivation password."
          } else {
            deactivateAllNow(app, preferences.disableFaceUnlockWhileLocked)
            isVerifying = false
            showDeactivateDialog = false
            onDeactivatedAll()
          }
        }
      },
    )
  }
}

private suspend fun deactivateAllNow(app: VaultLockApp, disableFaceUnlock: Boolean) {
  ScreenLockController.setDeferredScheduleLockPending(false)
  app.repository.getEnabledSchedules().forEach {
    ScreenLockController.cancelScheduleAlarm(app, it.id)
  }
  app.repository.deactivateAllLocksAndSchedules()
  ScreenLockController.syncKeyguardBiometricRestriction(
    context = app,
    lockActive = false,
    disableFaceUnlock = disableFaceUnlock,
  )
  LockSessionForegroundService.stop(app)
  VaultLockWidgetUpdater.refreshAllAsync(app)
}

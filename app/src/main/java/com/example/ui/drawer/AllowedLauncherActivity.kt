package com.example.ui.drawer

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.VaultLockApp
import com.example.data.InstalledAppInfo
import com.example.domain.ActiveLockState
import com.example.domain.LockEvaluator
import com.example.domain.formatRemainingMillis
import com.example.service.LockSessionForegroundService
import com.example.service.ScreenLockController
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.VerifyPasswordDialog
import com.example.ui.theme.VaultLockTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AllowedLauncherActivity : ComponentActivity() {

  private var openDeactivatePrompt by mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    }

    openDeactivatePrompt = intent?.getBooleanExtra(EXTRA_PROMPT_DEACTIVATE, false) == true

    val app = application as VaultLockApp
    setContent {
      VaultLockTheme(darkTheme = true) {
        AllowedDrawerContent(
          app = app,
          autoOpenDeactivateDialog = openDeactivatePrompt,
          onConsumedAutoDeactivate = { openDeactivatePrompt = false },
          onLaunchPackage = { pkg -> launchPackageCleanly(pkg) },
          onLaunchDialer = { launchDialerCleanly() },
          onDeactivatedAll = { finishAfterDeactivation() },
          onClose = { finish() },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.getBooleanExtra(EXTRA_PROMPT_DEACTIVATE, false)) {
      openDeactivatePrompt = true
    }
  }

  override fun onResume() {
    super.onResume()
    isDrawerVisible = true
  }

  override fun onPause() {
    isDrawerVisible = false
    super.onPause()
  }

  private fun launchPackageCleanly(packageName: String) {
    val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    launchWithOptionalKeyguardDismiss(launchIntent)
  }

  private fun launchDialerCleanly() {
    val dialIntent = Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    launchWithOptionalKeyguardDismiss(dialIntent)
  }

  private fun finishAfterDeactivation() {
    Toast.makeText(this, "All locks and schedules deactivated", Toast.LENGTH_SHORT).show()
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

  private fun launchWithOptionalKeyguardDismiss(intent: Intent) {
    val km = getSystemService(KeyguardManager::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && km?.isKeyguardLocked == true) {
      km.requestDismissKeyguard(
        this,
        object : KeyguardManager.KeyguardDismissCallback() {
          override fun onDismissSucceeded() {
            runCatching { startActivity(intent) }
            finish()
          }

          override fun onDismissCancelled() {
            // Stay in drawer if user cancelled unlock
          }

          override fun onDismissError() {
            runCatching { startActivity(intent) }
            finish()
          }
        },
      )
    } else {
      runCatching { startActivity(intent) }
      finish()
    }
  }

  companion object {
    const val EXTRA_PROMPT_DEACTIVATE = "extra_prompt_deactivate"

    @Volatile
    var isDrawerVisible: Boolean = false
      private set
  }
}

@Composable
private fun AllowedDrawerContent(
  app: VaultLockApp,
  autoOpenDeactivateDialog: Boolean,
  onConsumedAutoDeactivate: () -> Unit,
  onLaunchPackage: (String) -> Unit,
  onLaunchDialer: () -> Unit,
  onDeactivatedAll: () -> Unit,
  onClose: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var allowedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
  var activeState by remember { mutableStateOf(ActiveLockState()) }
  var hasPassword by remember { mutableStateOf(false) }
  var allowEmergencyAndKeyboards by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var refreshTrigger by remember { mutableIntStateOf(0) }

  var showDeactivateDialog by remember { mutableStateOf(false) }
  var deactivateError by remember { mutableStateOf<String?>(null) }
  var isVerifying by remember { mutableStateOf(false) }

  LaunchedEffect(refreshTrigger) {
    val allApps = app.installedAppsRepository.loadLaunchableApps()
    while (isActive) {
      val now = System.currentTimeMillis()
      val session = app.repository.getLockSession()
      val schedules = app.repository.getEnabledSchedules()
      val prefs = app.repository.getPreferences()
      val evaluated =
        LockEvaluator.evaluateActiveLock(
          lockSession = session,
          schedules = schedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
        )
      activeState = evaluated
      hasPassword = prefs.hasDeactivationPassword
      allowEmergencyAndKeyboards = prefs.allowEmergencyAndKeyboards

      val allowedSet = app.repository.getAllowedPackages(evaluated.effectiveAllowlistScope)
      allowedApps = allApps.filter { allowedSet.contains(it.packageName) }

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

  LaunchedEffect(autoOpenDeactivateDialog, hasPassword, activeState.isAnyLockActive) {
    if (autoOpenDeactivateDialog) {
      if (hasPassword && activeState.isAnyLockActive) {
        deactivateError = null
        showDeactivateDialog = true
        onConsumedAutoDeactivate()
      } else if (!hasPassword && activeState.isAnyLockActive) {
        Toast.makeText(
          app,
          "Set a Deactivation Password in Allagí Setup to unlock from the drawer",
          Toast.LENGTH_LONG,
        ).show()
        onConsumedAutoDeactivate()
      }
    }
  }

  val filteredApps =
    remember(allowedApps, searchQuery) {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) allowedApps
      else
        allowedApps.filter {
          it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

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
          Modifier.widthIn(max = 600.dp).fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
            )
            Column {
              Text("Allagí • Allowed Apps", style = MaterialTheme.typography.titleLarge)
              DrawerStatusSubtitle(activeState = activeState)
            }
          }
          IconButton(onClick = onClose, modifier = Modifier.testTag("close_drawer_button")) {
            Icon(Icons.Filled.Close, contentDescription = "Close drawer")
          }
        }

        // Optional Emergency / Dialer quick action (only when enabled in Settings)
        if (allowEmergencyAndKeyboards) {
          FilledTonalButton(
            onClick = onLaunchDialer,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Phone / Emergency")
          }
        }

        if (activeState.isAnyLockActive && hasPassword) {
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
            modifier =
              Modifier.fillMaxWidth().height(48.dp).testTag("drawer_deactivate_all_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Deactivate All Locks & Schedules")
          }
        }

        if (allowedApps.size > 6) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Filter allowed apps...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }

        if (filteredApps.isEmpty()) {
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
                    "Emergency Calls & Keyboards are enabled in Settings. Add more apps in the Allowlist tab."
                  } else {
                    "No apps are pre-allowed. Add exceptions in the Allowlist tab or enable Emergency & Keyboards in Settings."
                  },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        } else {
          LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            items(
              items = filteredApps,
              key = { it.packageName },
              contentType = { "drawer_app_tile" },
            ) { appInfo ->
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                  Modifier.clip(MaterialTheme.shapes.medium)
                    .clickable { onLaunchPackage(appInfo.packageName) }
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
                    text = appInfo.label,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showDeactivateDialog) {
    VerifyPasswordDialog(
      title = "Deactivate All Locks",
      subtitle =
        "Enter your deactivation password to turn off all active locks and disable active schedules so you can use the phone normally.",
      confirmLabel = "Deactivate All",
      isDestructive = true,
      errorMessage = deactivateError,
      isVerifying = isVerifying,
      onDismiss = {
        showDeactivateDialog = false
        deactivateError = null
      },
      onConfirm = { candidate ->
        scope.launch {
          isVerifying = true
          val valid = app.repository.verifyDeactivationPassword(candidate)
          if (!valid) {
            deactivateError = "Incorrect deactivation password."
            isVerifying = false
            return@launch
          }
          val enabledSchedules = app.repository.getEnabledSchedules()
          enabledSchedules.forEach { ScreenLockController.cancelScheduleAlarm(app, it.id) }
          app.repository.deactivateAllLocksAndSchedules()
          LockSessionForegroundService.stop(app)
          isVerifying = false
          showDeactivateDialog = false
          refreshTrigger++
          onDeactivatedAll()
        }
      },
    )
  }
}

@Composable
private fun DrawerStatusSubtitle(activeState: ActiveLockState) {
  val statusLabel by
    produceState(initialValue = "Allowed Apps Drawer", key1 = activeState) {
      if (activeState.isLockNowActive) {
        while (true) {
          val rem = (activeState.lockNowEndTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
          value = "Lock Now • ${formatRemainingMillis(rem)} left"
          if (rem == 0L) break
          delay(1000L)
        }
      } else {
        value =
          if (activeState.activeSchedule != null) {
            "${activeState.activeSchedule.label.ifBlank { "Scheduled Lock" }} Active"
          } else {
            "Allowed Apps Preview"
          }
      }
    }

  Text(
    text = statusLabel,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

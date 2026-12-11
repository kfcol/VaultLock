package com.example.ui.drawer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.AppListEntity
import com.example.data.VaultLockPreferences
import com.example.domain.UsageBudgetEvaluator
import com.example.domain.formatDurationCompact
import com.example.service.ScreenLockController
import com.example.service.VaultLockAccessibilityService
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.StatusPill
import com.example.ui.theme.VaultLockTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PausePromptActivity : ComponentActivity() {

  private var targetPackage by mutableStateOf("")
  private var targetListId by mutableStateOf(-1L)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    targetPackage = intent?.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
    targetListId = intent?.getLongExtra(EXTRA_LIST_ID, -1L) ?: -1L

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
        PausePromptContent(
          app = app,
          packageName = targetPackage,
          listId = targetListId,
          resetHour = prefs.dailyBudgetResetHour,
          onCancel = { cancelAndReturn() },
          onOpened = { finishAndRemoveTask() },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    targetPackage = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
    targetListId = intent.getLongExtra(EXTRA_LIST_ID, -1L)
  }

  override fun onStart() {
    super.onStart()
    isVisible = true
    VaultLockAccessibilityService.requestFloatingButtonSync()
  }

  override fun onStop() {
    isVisible = false
    super.onStop()
    VaultLockAccessibilityService.requestFloatingButtonSync()
    if (!isChangingConfigurations && !isFinishing) {
      finishAndRemoveTask()
    }
  }

  private fun cancelAndReturn() {
    VaultLockAccessibilityService.instance?.performHomeAction()
    finishAndRemoveTask()
  }

  companion object {
    const val EXTRA_PACKAGE_NAME = "extra_package_name"
    const val EXTRA_LIST_ID = "extra_list_id"

    @Volatile
    var isVisible: Boolean = false
      private set
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PausePromptContent(
  app: VaultLockApp,
  packageName: String,
  listId: Long,
  resetHour: Int,
  onCancel: () -> Unit,
  onOpened: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var appList by remember { mutableStateOf<AppListEntity?>(null) }
  var pauseSeconds by remember { mutableIntStateOf(10) }
  var secondsLeft by remember { mutableIntStateOf(10) }
  var loaded by remember { mutableStateOf(false) }

  BackHandler { onCancel() }

  LaunchedEffect(listId, packageName) {
    val loadedList = if (listId > 0L) app.repository.getAppListById(listId) else null
    appList = loadedList
    val initialPause = (loadedList?.pauseBeforeOpenSeconds ?: 10).coerceIn(3, 60)
    pauseSeconds = initialPause
    secondsLeft = initialPause
    loaded = true
    while (secondsLeft > 0) {
      delay(1000L)
      secondsLeft--
    }
  }

  val appLabel =
    remember(packageName) {
      if (packageName.isBlank()) "App"
      else {
        runCatching {
          val ai = context.packageManager.getApplicationInfo(packageName, 0)
          context.packageManager.getApplicationLabel(ai).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName
      }
    }

  val choices =
    remember(appList) {
      UsageBudgetEvaluator.parsePauseDurationChoices(appList?.pauseDurationChoices ?: "5,15,30")
    }
  val customPrompt =
    appList?.pauseCustomMessage?.takeIf { it.isNotBlank() }
      ?: "Take a brief breath and decide whether you really need to open $appLabel right now."

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        StatusPill(
          text = "PAUSE BEFORE OPENING",
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )

        Surface(
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.size(88.dp),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (packageName.isNotBlank()) {
              AppIconThumbnail(
                packageName = packageName,
                contentDescription = appLabel,
                size = 56.dp,
              )
            } else {
              Icon(
                imageVector = Icons.Filled.HourglassTop,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
              )
            }
          }
        }

        Text(
          text = "Pause for $appLabel",
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )

        Text(
          text = customPrompt,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (!loaded || secondsLeft > 0) {
              Text(
                text = if (!loaded) "..." else "${secondsLeft}s",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("pause_countdown_text"),
              )
              val progress =
                if (pauseSeconds <= 0) 1f
                else 1f - (secondsLeft.toFloat() / pauseSeconds.toFloat())
              LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp),
              )
              Text(
                text = "Choices unlock when the mindful pause finishes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              Text(
                text = "Choose how long to unlock $appLabel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                choices.forEach { mins ->
                  Button(
                    onClick = {
                      scope.launch {
                        val now = System.currentTimeMillis()
                        app.expansionStore.grantPauseAccess(
                          packageName = packageName,
                          listId = listId,
                          untilMillis = now + mins * 60_000L,
                        )
                        val dayKey = UsageBudgetEvaluator.budgetDayKey(now, resetHour)
                        app.expansionStore.recordDailyAppLaunch(packageName, dayKey, now)
                        if (listId > 0L) {
                          app.repository.recordDrawerAppLaunch(listId, packageName, now)
                        }
                        ScreenLockController.beginDrawerLaunchGrace(packageName, durationMs = 3000L)
                        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                        if (launchIntent != null) {
                          launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                          runCatching { context.startActivity(launchIntent) }
                        }
                        onOpened()
                      }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("pause_grant_${mins}_button"),
                  ) {
                    Text("Open ${formatDurationCompact(mins)}")
                  }
                }
              }
            }
          }
        }

        Spacer(Modifier.height(4.dp))
        OutlinedButton(
          onClick = onCancel,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_cancel_button"),
        ) {
          Text("Stay Focused (Go Back)")
        }
      }
    }
  }
}

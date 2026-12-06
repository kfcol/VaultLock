package com.example.ui.widget

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.VaultLockApp
import com.example.data.AllowlistScope
import com.example.data.AppFilterMode
import com.example.data.VaultLockPreferences
import com.example.data.VaultLockRepository
import com.example.domain.ActiveLockState
import com.example.domain.DEFAULT_QUICK_LOCK_DURATION_MINUTES
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.LockEvaluator
import com.example.domain.PermissionStatusHelper
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.formatDurationCompact
import com.example.domain.formatDurationHuman
import com.example.domain.formatRemainingMillis
import com.example.domain.resolveIs24Hour
import com.example.service.LockSessionForegroundService
import com.example.service.ScreenLockController
import com.example.service.VaultLockAccessibilityService
import com.example.ui.components.AdaptiveButtonRow
import com.example.ui.components.FirstLockSafetyDialog
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.ZeroAllowedAppsWarningDialog
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.screens.DurationUnitStepper
import com.example.ui.theme.VaultLockTheme
import kotlinx.coroutines.launch

class QuickLockMenuActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val prefillDuration = intent?.getIntExtra(EXTRA_PREFILL_DURATION_MINUTES, -1) ?: -1
    val triggerZeroWarningOnLaunch = intent?.getBooleanExtra(EXTRA_TRIGGER_ZERO_WARNING, false) == true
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
        QuickLockPopupContent(
          app = app,
          prefillDurationMinutes = prefillDuration,
          triggerZeroWarningOnLaunch = triggerZeroWarningOnLaunch,
          onOpenMainApp = {
            startActivity(
              Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
              }
            )
            finish()
          },
          onOpenDrawer = {
            ScreenLockController.beginDrawerLaunchGrace(null, 1500L)
            startActivity(
              Intent(this, AllowedLauncherActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
              }
            )
            finish()
          },
          onDismiss = { finish() },
        )
      }
    }
  }

  override fun onStart() {
    super.onStart()
    isVisible = true
    VaultLockAccessibilityService.requestFloatingButtonSync()
  }

  override fun onStop() {
    isVisible = false
    VaultLockAccessibilityService.requestFloatingButtonSync()
    super.onStop()
  }

  companion object {
    const val EXTRA_PREFILL_DURATION_MINUTES = "extra_prefill_duration_minutes"
    const val EXTRA_TRIGGER_ZERO_WARNING = "extra_trigger_zero_warning"

    @Volatile
    var isVisible: Boolean = false
      private set
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickLockPopupContent(
  app: VaultLockApp,
  prefillDurationMinutes: Int,
  triggerZeroWarningOnLaunch: Boolean,
  onOpenMainApp: () -> Unit,
  onOpenDrawer: () -> Unit,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val prefs by
    app.repository.preferencesFlow.collectAsStateWithLifecycle(initialValue = VaultLockPreferences())
  val appLists by
    app.repository.observeAppLists().collectAsStateWithLifecycle(initialValue = emptyList())
  val resolvedLockNowList =
    remember(prefs, appLists) { app.repository.resolveLockNowList(prefs, appLists) }
  val isBlocklistMode =
    resolvedLockNowList?.isBlocklistMode ?: (prefs.lockNowFilterMode == AppFilterMode.BLOCKLIST)
  val maxDuration =
    if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
    else STANDARD_MAX_DURATION_MINUTES

  var canEnforce by remember { mutableStateOf(PermissionStatusHelper.inspect(app).canEnforceLock) }
  var activeState by remember { mutableStateOf(ActiveLockState()) }
  var lockNowScopedCount by remember { mutableIntStateOf(0) }
  var emergencyCount by remember { mutableIntStateOf(0) }
  var loaded by remember { mutableStateOf(false) }

  var selectedMinutes by remember { mutableIntStateOf(DEFAULT_QUICK_LOCK_DURATION_MINUTES) }
  val presets =
    remember(prefs.customDurationPresets, maxDuration) {
      prefs.customDurationPresets.filter { it in 1..maxDuration }.ifEmpty { listOf(15, 30, 60) }
    }
  var showCustomEditor by remember { mutableStateOf(false) }
  var showZeroAllowedWarning by remember { mutableStateOf(triggerZeroWarningOnLaunch) }
  var showFirstLockDialog by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    val now = System.currentTimeMillis()
    val session = app.repository.getLockSession()
    val schedules = app.repository.getEnabledSchedules()
    val currentLists = app.repository.getAppLists()
    val currentPrefs = app.repository.getPreferences()
    val currentMax =
      if (currentPrefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
      else STANDARD_MAX_DURATION_MINUTES
    val currentPresets =
      currentPrefs.customDurationPresets.filter { it in 1..currentMax }.ifEmpty { listOf(15, 30, 60) }
    val resolvedTarget =
      if (prefillDurationMinutes > 0) {
        WidgetConfigStore.resolveEffectiveDurationMinutes(
          configuredMinutes = prefillDurationMinutes,
          allowExtendedDuration = currentPrefs.allowExtendedLockDuration,
        )
      } else {
        DEFAULT_QUICK_LOCK_DURATION_MINUTES
      }
    selectedMinutes = resolvedTarget
    showCustomEditor = prefillDurationMinutes > 0 && resolvedTarget !in currentPresets
    activeState =
      LockEvaluator.evaluateActiveLock(
        lockSession = session,
        schedules = schedules,
        nowMillis = now,
        separateAllowlists = currentPrefs.separateAllowlists,
        lockNowFilterMode = currentPrefs.lockNowFilterMode,
        appLists = currentLists,
        lockNowSelectedListId = currentPrefs.lockNowAppListId,
        defaultAppListId = currentPrefs.defaultAppListId,
        allowExtendedLockDuration = currentPrefs.allowExtendedLockDuration,
      )
    val activeList = app.repository.resolveLockNowList(currentPrefs, currentLists)
    val relevantScopeKey =
      if (activeList != null) {
        AllowlistScope.listScopeKey(activeList.id)
      } else if (currentPrefs.lockNowFilterMode == AppFilterMode.BLOCKLIST) {
        AllowlistScope.LOCK_NOW_BLOCKED.storageKey
      } else {
        AllowlistScope.LOCK_NOW.storageKey
      }
    lockNowScopedCount = app.repository.getAllowedPackages(relevantScopeKey).size
    emergencyCount =
      com.example.domain.AlwaysAllowedPackages.resolveAlwaysAllowedPackages(
          app,
          currentPrefs.allowEmergencyAndKeyboards,
        )
        .size
    canEnforce = PermissionStatusHelper.inspect(app).canEnforceLock
    if (!triggerZeroWarningOnLaunch &&
      !currentPrefs.hasConfirmedFirstLockWarning &&
      prefillDurationMinutes > 0 &&
      canEnforce &&
      !activeState.isAnyLockActive
    ) {
      showFirstLockDialog = true
    }
    loaded = true
  }

  LaunchedEffect(loaded, prefs.allowExtendedLockDuration, presets) {
    if (loaded && !prefs.allowExtendedLockDuration && selectedMinutes > STANDARD_MAX_DURATION_MINUTES) {
      selectedMinutes = DEFAULT_QUICK_LOCK_DURATION_MINUTES
      showCustomEditor = DEFAULT_QUICK_LOCK_DURATION_MINUTES !in presets
    }
  }

  val executeLockNow: () -> Unit = {
    scope.launch {
      val currentPrefs = app.repository.getPreferences()
      val currentLists = app.repository.getAppLists()
      val activeList = app.repository.resolveLockNowList(currentPrefs, currentLists)
      val activeIsBlocklist =
        activeList?.isBlocklistMode ?: (currentPrefs.lockNowFilterMode == AppFilterMode.BLOCKLIST)
      val cap =
        if (currentPrefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
        else STANDARD_MAX_DURATION_MINUTES
      val duration = selectedMinutes.coerceIn(1, cap)
      val now = System.currentTimeMillis()
      app.repository.startLockNowSession(
        duration,
        maxDurationMinutes = cap,
      )
      val newSession = app.repository.getLockSession()
      val newState =
        LockEvaluator.evaluateActiveLock(
          lockSession = newSession,
          schedules = app.repository.getEnabledSchedules(),
          nowMillis = now,
          separateAllowlists = currentPrefs.separateAllowlists,
          lockNowFilterMode = currentPrefs.lockNowFilterMode,
          appLists = currentLists,
          lockNowSelectedListId = currentPrefs.lockNowAppListId,
          defaultAppListId = currentPrefs.defaultAppListId,
          allowExtendedLockDuration = currentPrefs.allowExtendedLockDuration,
        )
      app.repository.ensureLockLogSessionActive(
        activeState = newState,
        lockSession = newSession,
        sourceEvent = VaultLockRepository.LOG_SOURCE_WIDGET_OR_TILE,
        startDetail = "Started via Quick Lock menu (${formatDurationHuman(duration)})",
        nowMillis = now,
      )
      ScreenLockController.resetFloatingButtonTempHidden()
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = !activeIsBlocklist,
        disableFaceUnlock = currentPrefs.disableFaceUnlockWhileLocked,
      )
      LockSessionForegroundService.ensureRunning(app)
      VaultLockAccessibilityService.requestFloatingButtonSync()
      if (!activeIsBlocklist) {
        val locked =
          ScreenLockController.triggerImmediateLock(
            context = app,
            preferDeviceAdmin = currentPrefs.preferDeviceAdminLock,
            disableFaceUnlock = currentPrefs.disableFaceUnlockWhileLocked,
            cooldownMillis = currentPrefs.cooldownMillis,
            respectCooldown = false,
          )
        if (locked) {
          app.repository.recordLockLogTrigger(
            activeState = newState,
            lockSession = newSession,
            triggerKind = VaultLockRepository.LOG_TRIGGER_MANUAL_LOCK,
            sourceEvent = VaultLockRepository.LOG_SOURCE_WIDGET_OR_TILE,
            enforcementAction = "Screen Locked",
            detail = "Locked immediately from Quick Lock menu",
            nowMillis = now,
          )
        }
      } else {
        Toast.makeText(app, "Specific app blocking started", Toast.LENGTH_SHORT).show()
      }
      VaultLockWidgetUpdater.refreshAllNow(app)
      onDismiss()
    }
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black.copy(alpha = 0.52f))
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss,
        )
        .padding(20.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      tonalElevation = 8.dp,
      modifier =
        Modifier.widthIn(max = 460.dp)
          .fillMaxWidth()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          ),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = null,
              tint =
                if (activeState.isAnyLockActive) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
              SingleLineFitText(
                text = "Allagí Quick Lock",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  when {
                    activeState.isLockNowActive -> {
                      val rem =
                        (activeState.lockNowEndTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                      "Active • ${formatRemainingMillis(rem)} remaining"
                    }
                    activeState.activeSchedule != null -> {
                      val s = activeState.activeSchedule!!
                      val untilLabel =
                        LockEvaluator.formatScheduleActiveUntilLabel(
                          schedule = s,
                          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
                          is24Hour = resolveIs24Hour(app, prefs.timeFormatPreference),
                        )
                      "${s.label.ifBlank { "Scheduled Lock" }} • $untilLabel"
                    }
                    !canEnforce -> "Setup required before locking"
                    else -> {
                      val listTag =
                        if (resolvedLockNowList != null) " • ${resolvedLockNowList.name}"
                        else if (isBlocklistMode) " • Specific Blocking"
                        else ""
                      "Selected: ${formatDurationHuman(selectedMinutes)}$listTag"
                    }
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close quick lock menu")
          }
        }

        if (loaded) {
          when {
            !canEnforce -> {
              Text(
                text =
                  "Accessibility enforcement is not active yet. Open Allagí to finish Setup before locking.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
              )
              Button(
                onClick = onOpenMainApp,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp),
              ) {
                Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                SingleLineFitText("Open Allagí Setup")
              }
            }

            activeState.isAnyLockActive -> {
              AdaptiveButtonRow(
                first = { btnMod ->
                  Button(
                    onClick = onOpenDrawer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = btnMod.height(48.dp),
                  ) {
                    Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    SingleLineFitText(if (activeState.isBlocklistMode) "Blocked List" else "Allowed Drawer")
                  }
                },
                second = { btnMod ->
                  OutlinedButton(
                    onClick = {
                      scope.launch {
                        val locked =
                          ScreenLockController.triggerImmediateLock(
                            context = app,
                            preferDeviceAdmin = prefs.preferDeviceAdminLock,
                            disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
                            cooldownMillis = prefs.cooldownMillis,
                            respectCooldown = false,
                          )
                        if (locked) {
                          app.repository.recordLockLogTrigger(
                            activeState = activeState,
                            lockSession = app.repository.getLockSession(),
                            triggerKind = VaultLockRepository.LOG_TRIGGER_MANUAL_LOCK,
                            sourceEvent = VaultLockRepository.LOG_SOURCE_WIDGET_OR_TILE,
                            enforcementAction = "Screen Locked",
                            detail = "Re-locked from Quick Lock menu",
                            nowMillis = System.currentTimeMillis(),
                          )
                        }
                        onDismiss()
                      }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = btnMod.height(48.dp),
                  ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    SingleLineFitText("Lock")
                  }
                },
              )

              if (activeState.isLockNowActive) {
                AdaptiveButtonRow(
                  first = { btnMod ->
                    FilledTonalButton(
                      onClick = {
                        scope.launch {
                          val prevEnd = activeState.lockNowEndTimeMillis
                          val updated =
                            app.repository.extendLockNowSession(
                              additionalMinutes = 15,
                              maxDurationMinutes = maxDuration,
                            )
                          VaultLockWidgetUpdater.refreshAllNow(app)
                          val msg =
                            if (updated != null && updated.endTimeMillis > prevEnd) {
                              "Extended lock by +15m"
                            } else {
                              "Already at maximum lock cap"
                            }
                          Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
                          onDismiss()
                        }
                      },
                      shape = RoundedCornerShape(12.dp),
                      modifier = btnMod.height(44.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.AddAlert,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(Modifier.size(4.dp))
                      SingleLineFitText("Extend +15m")
                    }
                  },
                  second = { btnMod ->
                    FilledTonalButton(
                      onClick = {
                        scope.launch {
                          val prevEnd = activeState.lockNowEndTimeMillis
                          val updated =
                            app.repository.extendLockNowSession(
                              additionalMinutes = 60,
                              maxDurationMinutes = maxDuration,
                            )
                          VaultLockWidgetUpdater.refreshAllNow(app)
                          val msg =
                            if (updated != null && updated.endTimeMillis > prevEnd) {
                              "Extended lock by +1h"
                            } else {
                              "Already at maximum lock cap"
                            }
                          Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
                          onDismiss()
                        }
                      },
                      shape = RoundedCornerShape(12.dp),
                      modifier = btnMod.height(44.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.AddAlert,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(Modifier.size(4.dp))
                      SingleLineFitText("Extend +1h")
                    }
                  },
                )
              }
            }

            else -> {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                for (preset in presets) {
                  FilterChip(
                    selected = !showCustomEditor && selectedMinutes == preset,
                    onClick = {
                      selectedMinutes = preset
                      showCustomEditor = false
                    },
                    label = { Text(formatDurationCompact(preset)) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                    modifier = Modifier.testTag("quick_menu_preset_${preset}m"),
                  )
                }
                FilterChip(
                  selected = showCustomEditor,
                  onClick = { showCustomEditor = !showCustomEditor },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Filled.Edit,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = {
                    Text(
                      if (selectedMinutes !in presets) "Custom (${formatDurationHuman(selectedMinutes)})"
                      else "Custom"
                    )
                  },
                  modifier = Modifier.testTag("quick_menu_custom_chip"),
                )
              }

              AnimatedVisibility(
                visible = showCustomEditor,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
              ) {
                val allowDays = prefs.allowExtendedLockDuration
                val days = if (allowDays) (selectedMinutes / STANDARD_MAX_DURATION_MINUTES).coerceIn(0, 30) else 0
                val rem = if (allowDays) selectedMinutes % STANDARD_MAX_DURATION_MINUTES else selectedMinutes
                val hrs = if (allowDays) (rem / 60).coerceIn(0, 23) else (rem / 60).coerceIn(0, 24)
                val mins = (rem % 60).coerceIn(0, 59)

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (allowDays) {
                    DurationUnitStepper(
                      label = "Days",
                      value = days,
                      maxValue = 30,
                      onValueChange = { d ->
                        selectedMinutes =
                          (d * STANDARD_MAX_DURATION_MINUTES + hrs * 60 + mins)
                            .coerceIn(1, maxDuration)
                      },
                      testTagPrefix = "quick_menu_days",
                      modifier = Modifier.weight(1f),
                    )
                  }
                  DurationUnitStepper(
                    label = "Hours",
                    value = hrs,
                    maxValue = if (allowDays) 23 else 24,
                    onValueChange = { h ->
                      selectedMinutes =
                        ((if (allowDays) days * STANDARD_MAX_DURATION_MINUTES else 0) +
                          h * 60 +
                          mins)
                          .coerceIn(1, maxDuration)
                    },
                    testTagPrefix = "quick_menu_hours",
                    modifier = Modifier.weight(1f),
                  )
                  DurationUnitStepper(
                    label = "Minutes",
                    value = mins,
                    maxValue = 59,
                    onValueChange = { m ->
                      selectedMinutes =
                        ((if (allowDays) days * STANDARD_MAX_DURATION_MINUTES else 0) +
                          hrs * 60 +
                          m)
                          .coerceIn(1, maxDuration)
                    },
                    testTagPrefix = "quick_menu_minutes",
                    modifier = Modifier.weight(1f),
                  )
                }
              }

              Button(
                onClick = {
                  when {
                    prefs.warnZeroAllowedApps && lockNowScopedCount == 0 -> {
                      showZeroAllowedWarning = true
                    }
                    !prefs.hasConfirmedFirstLockWarning -> {
                      showFirstLockDialog = true
                    }
                    else -> executeLockNow()
                  }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("quick_menu_lock_button"),
              ) {
                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                SingleLineFitText(
                  text =
                    if (isBlocklistMode) "Start Blocking (${formatDurationCompact(selectedMinutes)})"
                    else "Lock Now (${formatDurationCompact(selectedMinutes)})",
                  fontWeight = FontWeight.Bold,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                TextButton(onClick = onOpenMainApp) {
                  Text("Open Allagí")
                }
                TextButton(onClick = onDismiss) {
                  Text("Cancel")
                }
              }
            }
          }
        }
      }
    }
  }

  if (showZeroAllowedWarning) {
    ZeroAllowedAppsWarningDialog(
      allowEmergencyAndKeyboards = prefs.allowEmergencyAndKeyboards,
      isBlocklistMode = isBlocklistMode,
      onProceed = { doNotShowAgain ->
        showZeroAllowedWarning = false
        scope.launch {
          if (doNotShowAgain) {
            app.repository.setWarnZeroAllowedApps(false)
          }
          if (!prefs.hasConfirmedFirstLockWarning) {
            showFirstLockDialog = true
          } else {
            executeLockNow()
          }
        }
      },
      onDismiss = { showZeroAllowedWarning = false },
    )
  }

  if (showFirstLockDialog) {
    FirstLockSafetyDialog(
      actionSummary =
        if (isBlocklistMode) {
          "Start Specific Blocking for ${formatDurationHuman(selectedMinutes)}"
        } else {
          "Lock Phone Now for ${formatDurationHuman(selectedMinutes)}"
        },
      allowedCount = lockNowScopedCount,
      allowEmergencyAndKeyboards = prefs.allowEmergencyAndKeyboards,
      emergencyAndKeyboardCount = emergencyCount,
      hasDeactivationPassword = prefs.hasDeactivationPassword,
      lockAtScheduleStart = prefs.lockAtScheduleStart,
      preferDeviceAdminLock = prefs.preferDeviceAdminLock,
      isBlocklistMode = isBlocklistMode,
      activeListName = resolvedLockNowList?.name,
      onConfirmYes = {
        showFirstLockDialog = false
        scope.launch {
          app.repository.setHasConfirmedFirstLockWarning(true)
          executeLockNow()
        }
      },
      onDismissNo = { showFirstLockDialog = false },
    )
  }
}

package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.example.MainActivity
import com.example.VaultLockApp
import com.example.data.AllowlistScope
import com.example.data.AppFilterMode
import com.example.data.VaultLockRepository
import com.example.domain.DEFAULT_QUICK_LOCK_DURATION_MINUTES
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.LockEvaluator
import com.example.domain.PermissionStatusHelper
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.service.LockSessionForegroundService
import com.example.service.ScreenLockController
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.widget.QuickLockMenuActivity
import com.example.ui.widget.VaultLockWidgetUpdater
import com.example.ui.widget.WidgetConfigStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WidgetLockReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != ACTION_INSTANT_LOCK) return
    val rawDurationMinutes =
      intent.getIntExtra(EXTRA_DURATION_MINUTES, DEFAULT_QUICK_LOCK_DURATION_MINUTES)
        .coerceAtLeast(1)
    val pendingResult = goAsync()
    val appContext = context.applicationContext
    val app = appContext as VaultLockApp
    val repo = app.repository

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val status = PermissionStatusHelper.inspect(appContext)
        if (!status.canEnforceLock) {
          Handler(Looper.getMainLooper()).post {
            Toast.makeText(
              appContext,
              "Enable Allagí Accessibility Service in Setup first.",
              Toast.LENGTH_LONG,
            ).show()
          }
          appContext.startActivity(
            Intent(appContext, MainActivity::class.java).apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
          )
          return@launch
        }

        val now = System.currentTimeMillis()
        val prefs = repo.getPreferences()
        val durationMinutes =
          WidgetConfigStore.resolveEffectiveDurationMinutes(
            configuredMinutes = rawDurationMinutes,
            allowExtendedDuration = prefs.allowExtendedLockDuration,
          )
        val session = repo.getLockSession()
        val schedules = repo.getEnabledSchedules()
        val appLists = repo.getAppLists()
        val activeState =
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

        if (activeState.isAnyLockActive) {
          appContext.startActivity(
            Intent(appContext, AllowedLauncherActivity::class.java).apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
          )
          return@launch
        }

        val resolvedList = repo.resolveLockNowList(prefs, appLists)
        val lockNowSelectedApps =
          if (resolvedList != null) {
            repo.getAllowedPackages(AllowlistScope.listScopeKey(resolvedList.id))
          } else {
            val isBlocklistMode = prefs.lockNowFilterMode == AppFilterMode.BLOCKLIST
            val relevantScope =
              if (isBlocklistMode) AllowlistScope.LOCK_NOW_BLOCKED.storageKey
              else AllowlistScope.LOCK_NOW.storageKey
            repo.getAllowedPackages(relevantScope)
          }

        if (!prefs.hasConfirmedFirstLockWarning ||
          (prefs.warnZeroAllowedApps && lockNowSelectedApps.isEmpty())
        ) {
          appContext.startActivity(
            Intent(appContext, QuickLockMenuActivity::class.java).apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
              putExtra(QuickLockMenuActivity.EXTRA_PREFILL_DURATION_MINUTES, durationMinutes)
              putExtra(
                QuickLockMenuActivity.EXTRA_TRIGGER_ZERO_WARNING,
                prefs.warnZeroAllowedApps && lockNowSelectedApps.isEmpty(),
              )
            }
          )
          return@launch
        }

        val resolvedIsBlocklist =
          resolvedList?.isBlocklistMode ?: (prefs.lockNowFilterMode == AppFilterMode.BLOCKLIST)
        val maxMinutes =
          if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
          else STANDARD_MAX_DURATION_MINUTES
        repo.startLockNowSession(durationMinutes, maxDurationMinutes = maxMinutes)
        val startedSession = repo.getLockSession()
        val startedState =
          LockEvaluator.evaluateActiveLock(
            lockSession = startedSession,
            schedules = schedules,
            nowMillis = now,
            separateAllowlists = prefs.separateAllowlists,
            lockNowFilterMode = prefs.lockNowFilterMode,
            appLists = appLists,
            lockNowSelectedListId = prefs.lockNowAppListId,
            defaultAppListId = prefs.defaultAppListId,
            allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          )
        repo.ensureLockLogSessionActive(
          activeState = startedState,
          lockSession = startedSession,
          sourceEvent = VaultLockRepository.LOG_SOURCE_WIDGET_OR_TILE,
          startDetail = "Started via Home Screen Widget",
          nowMillis = now,
        )
        ScreenLockController.resetFloatingButtonTempHidden()
        ScreenLockController.syncKeyguardBiometricRestriction(
          context = appContext,
          lockActive = !resolvedIsBlocklist,
          disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
        )
        LockSessionForegroundService.ensureRunning(appContext)
        com.example.service.VaultLockAccessibilityService.requestFloatingButtonSync()
        if (!resolvedIsBlocklist) {
          val locked =
            ScreenLockController.triggerImmediateLock(
              context = appContext,
              preferDeviceAdmin = prefs.preferDeviceAdminLock,
              disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
              cooldownMillis = prefs.cooldownMillis,
              respectCooldown = false,
            )
          if (locked) {
            repo.recordLockLogTrigger(
              activeState = startedState,
              lockSession = startedSession,
              triggerKind = VaultLockRepository.LOG_TRIGGER_MANUAL_LOCK,
              sourceEvent = VaultLockRepository.LOG_SOURCE_WIDGET_OR_TILE,
              enforcementAction = "Screen Locked",
              detail = "Locked via Home Screen Widget",
              nowMillis = now,
            )
          }
        } else {
          Handler(Looper.getMainLooper()).post {
            Toast.makeText(
              appContext,
              "Specific app blocking started",
              Toast.LENGTH_SHORT,
            ).show()
          }
        }
        VaultLockWidgetUpdater.refreshAllNow(appContext)
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    const val ACTION_INSTANT_LOCK = "com.example.action.WIDGET_INSTANT_LOCK"
    const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
  }
}

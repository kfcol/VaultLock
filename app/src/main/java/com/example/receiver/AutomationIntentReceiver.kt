package com.example.receiver

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.VaultLockApp
import com.example.data.SecurityAuditSeverity
import com.example.data.VaultLockRepository
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.LockEvaluator
import com.example.domain.PermissionStatusHelper
import com.example.domain.RequiredPasswordKind
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.service.LockSessionForegroundService
import com.example.service.NotificationMuteController
import com.example.service.ScreenLockController
import com.example.service.VaultLockAccessibilityService
import com.example.ui.widget.VaultLockWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AutomationIntentReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    val pendingResult = goAsync()
    val app = context.applicationContext as? VaultLockApp ?: run {
      pendingResult.finish()
      return
    }

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val repo = app.repository
        val prefs = repo.getPreferences()
        val now = System.currentTimeMillis()
        if (!prefs.externalAutomationEnabled) {
          app.expansionStore.recordSecurityAuditEvent(
            severity = SecurityAuditSeverity.INFO,
            summary = "External Automation Ignored",
            detail = "Received $action while external automation intents are disabled.",
            occurredAtMillis = now,
          )
          return@launch
        }

        val expectedSecret = prefs.externalAutomationSecret.trim()
        val providedSecret = intent.getStringExtra(EXTRA_SECRET).orEmpty().trim()
        if (expectedSecret.isNotEmpty() && providedSecret != expectedSecret) {
          app.expansionStore.recordSecurityAuditEvent(
            severity = SecurityAuditSeverity.ALERT,
            summary = "Automation Secret Mismatch",
            detail = "Rejected external intent $action due to invalid secret token.",
            occurredAtMillis = now,
          )
          return@launch
        }

        when (action) {
          ACTION_START_LOCK -> {
            if (!PermissionStatusHelper.inspect(app).canEnforceLock) return@launch
            val duration = intent.getIntExtra(EXTRA_DURATION_MINUTES, 30).coerceAtLeast(1)
            val listId = intent.getLongExtra(EXTRA_LIST_ID, -1L).takeIf { it > 0L }
            val strict =
              prefs.strictNoCancelFeatureEnabled &&
                intent.getBooleanExtra(EXTRA_STRICT_NO_CANCEL, false)
            if (listId != null) {
              repo.setLockNowAppListId(listId)
            }
            val maxMinutes =
              if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
              else STANDARD_MAX_DURATION_MINUTES
            val session =
              repo.startLockNowSession(
                durationMinutes = duration,
                nowMillis = now,
                maxDurationMinutes = maxMinutes,
                isStrictNoCancel = strict,
              )
            val schedules = repo.getEnabledSchedules()
            val appLists = repo.getAppLists()
            val updatedPrefs = repo.getPreferences()
            val activeState =
              LockEvaluator.evaluateActiveLock(
                lockSession = session,
                schedules = schedules,
                nowMillis = now,
                separateAllowlists = updatedPrefs.separateAllowlists,
                lockNowFilterMode = updatedPrefs.lockNowFilterMode,
                appLists = appLists,
                lockNowSelectedListId = updatedPrefs.lockNowAppListId,
                defaultAppListId = updatedPrefs.defaultAppListId,
                allowExtendedLockDuration = updatedPrefs.allowExtendedLockDuration,
                vacationPauseUntilMillis = updatedPrefs.vacationPauseUntilMillis,
              )
            repo.ensureLockLogSessionActive(
              activeState = activeState,
              lockSession = session,
              sourceEvent = VaultLockRepository.LOG_SOURCE_WIDGET_OR_TILE,
              startDetail = "Started via external automation intent",
              nowMillis = now,
            )
            NotificationMuteController.syncOnStateChange(app, activeState, updatedPrefs, now)
            ScreenLockController.resetFloatingButtonTempHidden()
            LockSessionForegroundService.ensureRunning(app)
            VaultLockAccessibilityService.requestFloatingButtonSync()
            if (!activeState.isBlocklistMode) {
              ScreenLockController.triggerImmediateLock(
                context = app,
                preferDeviceAdmin = updatedPrefs.preferDeviceAdminLock,
                disableFaceUnlock = updatedPrefs.disableFaceUnlockWhileLocked,
                cooldownMillis = updatedPrefs.cooldownMillis,
                respectCooldown = false,
              )
            }
            VaultLockWidgetUpdater.refreshAllNow(app)
          }
          ACTION_EXTEND_LOCK -> {
            if (!prefs.extendActiveLockEnabled) return@launch
            val km = app.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (prefs.extendActiveLockRequireUnlocked && km?.isKeyguardLocked == true) {
              return@launch
            }
            val addMinutes = intent.getIntExtra(EXTRA_ADDITIONAL_MINUTES, 15).coerceAtLeast(1)
            val maxMinutes =
              if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
              else STANDARD_MAX_DURATION_MINUTES
            repo.extendLockNowSession(addMinutes, nowMillis = now, maxDurationMinutes = maxMinutes)
            VaultLockWidgetUpdater.refreshAllNow(app)
          }
          ACTION_STOP_LOCK -> {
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
                vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
              )
            if (!activeState.isAnyLockActive || activeState.isStrictNoCancel) return@launch
            val requiredKind =
              AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
                prefs = prefs,
                schedules = schedules,
                activeScheduleIds = setOfNotNull(activeState.activeSchedule?.id),
              )
            if (requiredKind != RequiredPasswordKind.NONE) {
              app.expansionStore.recordSecurityAuditEvent(
                severity = SecurityAuditSeverity.WARNING,
                summary = "Automation Unlock Blocked",
                detail = "Blocked ACTION_STOP_LOCK because Accountability/Password lock is active.",
                occurredAtMillis = now,
              )
              return@launch
            }
            val res = repo.deactivateCurrentlyActiveLocksAndSchedules(endReason = "Stopped by Automation", nowMillis = now)
            res.deactivatedScheduleIds.forEach { ScreenLockController.cancelScheduleAlarm(app, it) }
            ScreenLockController.syncScheduleAlarms(
              context = app,
              schedules = res.remainingEnabledSchedules,
              lockAtScheduleStart = prefs.lockAtScheduleStart,
              allowExtendedLockDuration = prefs.allowExtendedLockDuration,
              vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
            )
            NotificationMuteController.syncOnStateChange(app, com.example.domain.ActiveLockState(), prefs, now)
            LockSessionForegroundService.stop(app)
            VaultLockAccessibilityService.requestFloatingButtonSync()
            VaultLockWidgetUpdater.refreshAllNow(app)
          }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    const val ACTION_START_LOCK = "com.aistudio.vaultlock.ACTION_START_LOCK"
    const val ACTION_STOP_LOCK = "com.aistudio.vaultlock.ACTION_STOP_LOCK"
    const val ACTION_EXTEND_LOCK = "com.aistudio.vaultlock.ACTION_EXTEND_LOCK"

    const val EXTRA_SECRET = "secret"
    const val EXTRA_DURATION_MINUTES = "duration_minutes"
    const val EXTRA_ADDITIONAL_MINUTES = "additional_minutes"
    const val EXTRA_LIST_ID = "list_id"
    const val EXTRA_STRICT_NO_CANCEL = "strict_no_cancel"
  }
}

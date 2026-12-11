package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.VaultLockApp
import com.example.data.VaultLockRepository
import com.example.domain.LockEvaluator
import com.example.domain.resolveIs24Hour
import com.example.service.ContextTriggerMonitor
import com.example.service.LockSessionForegroundService
import com.example.service.NotificationMuteController
import com.example.service.ScheduleReminderNotifier
import com.example.service.ScreenLockController
import com.example.service.VaultLockAccessibilityService
import com.example.ui.widget.VaultLockWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootAndAlarmReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    val pendingResult = goAsync()
    val app = context.applicationContext as VaultLockApp
    val repo = app.repository

    CoroutineScope(Dispatchers.IO).launch {
      try {
        if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
          repo.preserveUpgradeOnboardingIfNeeded(context, isPackageUpdatedBroadcast = true)
        }
        val nowMillis = System.currentTimeMillis()
        app.expansionStore.checkClockTamper(nowMillis)
        repo.completeExpiredLockNowSessionIfNeeded(nowMillis)
        val session = repo.getLockSession()
        val schedules = repo.getEnabledSchedules()
        val appLists = repo.getAppLists()
        val prefs = repo.getPreferences()

        val activeState =
          LockEvaluator.evaluateActiveLock(
            lockSession = session,
            schedules = schedules,
            nowMillis = nowMillis,
            separateAllowlists = prefs.separateAllowlists,
            lockNowFilterMode = prefs.lockNowFilterMode,
            appLists = appLists,
            lockNowSelectedListId = prefs.lockNowAppListId,
            defaultAppListId = prefs.defaultAppListId,
            allowExtendedLockDuration = prefs.allowExtendedLockDuration,
            vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
          )

        ScreenLockController.syncKeyguardBiometricRestriction(
          context = context,
          lockActive = activeState.isScreenLockModeActive,
          disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
        )
        NotificationMuteController.syncOnStateChange(app, activeState, prefs, nowMillis)

        when (action) {
          Intent.ACTION_POWER_CONNECTED -> {
            ContextTriggerMonitor.evaluatePeriodicTriggersIfDue(app, force = true)
          }
          Intent.ACTION_BOOT_COMPLETED,
          Intent.ACTION_MY_PACKAGE_REPLACED -> {
            if (activeState.isAnyLockActive) {
              repo.ensureLockLogSessionActive(
                activeState = activeState,
                lockSession = session,
                sourceEvent = VaultLockRepository.LOG_SOURCE_BOOT,
                startDetail =
                  if (action == Intent.ACTION_MY_PACKAGE_REPLACED) "Resumed after app update"
                  else "Resumed after device boot",
                nowMillis = nowMillis,
              )
              LockSessionForegroundService.ensureRunning(context)
              if (!activeState.isBlocklistMode) {
                val locked =
                  ScreenLockController.triggerImmediateLock(
                    context = context,
                    preferDeviceAdmin = prefs.preferDeviceAdminLock,
                    disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
                    cooldownMillis = prefs.cooldownMillis,
                    respectCooldown = false,
                  )
                if (locked) {
                  repo.recordLockLogTrigger(
                    activeState = activeState,
                    lockSession = session,
                    triggerKind = VaultLockRepository.LOG_TRIGGER_BOOT_RESUME,
                    sourceEvent = VaultLockRepository.LOG_SOURCE_BOOT,
                    enforcementAction = "Screen Locked",
                    detail =
                      if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                        "Locked after app update resume"
                      } else {
                        "Locked after device boot resume"
                      },
                    nowMillis = nowMillis,
                  )
                }
              }
            } else {
              repo.syncClosedLogSessionsIfIdle(activeState, nowMillis = nowMillis)
            }
            ScreenLockController.syncScheduleAlarms(
              context = context,
              schedules = schedules,
              lockAtScheduleStart = prefs.lockAtScheduleStart,
              allowExtendedLockDuration = prefs.allowExtendedLockDuration,
              vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
            )
          }
          ACTION_SCHEDULE_START_LOCK -> {
            val scheduleEvalState =
              if (activeState.activeSchedule != null) {
                activeState
              } else {
                // Handle sub-second early alarm delivery near the start minute boundary
                LockEvaluator.evaluateActiveLock(
                  lockSession = session,
                  schedules = schedules,
                  nowMillis = nowMillis + 2_500L,
                  separateAllowlists = prefs.separateAllowlists,
                  lockNowFilterMode = prefs.lockNowFilterMode,
                  appLists = appLists,
                  lockNowSelectedListId = prefs.lockNowAppListId,
                  defaultAppListId = prefs.defaultAppListId,
                  allowExtendedLockDuration = prefs.allowExtendedLockDuration,
                  vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
                )
              }
            NotificationMuteController.syncOnStateChange(app, scheduleEvalState, prefs, nowMillis)
            if (scheduleEvalState.isAnyLockActive) {
              repo.ensureLockLogSessionActive(
                activeState = scheduleEvalState,
                lockSession = session,
                sourceEvent = VaultLockRepository.LOG_SOURCE_SCHEDULE_ALARM,
                startDetail = "Schedule window started",
                nowMillis = nowMillis,
              )
              ScreenLockController.resetFloatingButtonTempHidden()
              ScreenLockController.playFocusChimeIfEnabled(context, prefs.focusChimesEnabled)
              LockSessionForegroundService.ensureRunning(context)
              VaultLockAccessibilityService.requestFloatingButtonSync()
              if (!scheduleEvalState.isBlocklistMode) {
                val shouldDefer =
                  prefs.delayScheduleLockUntilAppCloses &&
                    ScreenLockController.isMainActivityForeground &&
                    scheduleEvalState.activeSchedule != null &&
                    !scheduleEvalState.isLockNowActive
                if (shouldDefer) {
                  ScreenLockController.setDeferredScheduleLockPending(true)
                } else if (!scheduleEvalState.isLockNowActive) {
                  val locked =
                    ScreenLockController.triggerImmediateLock(
                      context = context,
                      preferDeviceAdmin = prefs.preferDeviceAdminLock,
                      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
                      cooldownMillis = prefs.cooldownMillis,
                      respectCooldown = false,
                    )
                  if (locked) {
                    repo.recordLockLogTrigger(
                      activeState = scheduleEvalState,
                      lockSession = session,
                      triggerKind = VaultLockRepository.LOG_TRIGGER_SCHEDULE_START,
                      sourceEvent = VaultLockRepository.LOG_SOURCE_SCHEDULE_ALARM,
                      enforcementAction = "Screen Locked",
                      detail = "Locked automatically at schedule start",
                      nowMillis = nowMillis,
                    )
                  }
                }
              }
            } else {
              repo.syncClosedLogSessionsIfIdle(scheduleEvalState, nowMillis = nowMillis)
            }
            ScreenLockController.syncScheduleAlarms(
              context = context,
              schedules = schedules,
              lockAtScheduleStart = prefs.lockAtScheduleStart,
              allowExtendedLockDuration = prefs.allowExtendedLockDuration,
              vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
            )
          }
          ACTION_SCHEDULE_REMINDER -> {
            val scheduleId = intent.getLongExtra(EXTRA_SCHEDULE_ID, -1L)
            val intentTargetReminder = intent.getLongExtra(EXTRA_TARGET_REMINDER_MILLIS, 0L)
            val schedule = if (scheduleId > 0L) repo.getScheduleById(scheduleId) else null
            if (
              schedule != null &&
                schedule.enabled &&
                schedule.reminderMinutesBefore > 0 &&
                (prefs.allowExtendedLockDuration || !schedule.isMultiDay)
            ) {
              val probeBaseline =
                if (intentTargetReminder > 0L) minOf(nowMillis, intentTargetReminder) - 60_000L
                else nowMillis - 120_000L
              val expectedOcc =
                LockEvaluator.computeNextReminderOccurrence(
                  schedule = schedule,
                  nowMillis = probeBaseline,
                  allowExtendedLockDuration = prefs.allowExtendedLockDuration,
                  vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
                )
              val withinFireWindow =
                expectedOcc != null &&
                  nowMillis >= expectedOcc.reminderMillis - 15_000L &&
                  nowMillis < expectedOcc.startMillis
              if (withinFireWindow && expectedOcc != null) {
                ScheduleReminderNotifier.showReminder(
                  context = context,
                  schedule = schedule,
                  is24Hour = resolveIs24Hour(context, prefs.timeFormatPreference),
                  targetStartMillis = expectedOcc.startMillis,
                  nowMillis = nowMillis,
                )
              }
            }
            ScreenLockController.syncScheduleAlarms(
              context = context,
              schedules = schedules,
              lockAtScheduleStart = prefs.lockAtScheduleStart,
              allowExtendedLockDuration = prefs.allowExtendedLockDuration,
              vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
            )
          }
        }
        VaultLockWidgetUpdater.refreshAllNow(context)
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    const val ACTION_SCHEDULE_START_LOCK = "com.example.action.SCHEDULE_START_LOCK"
    const val ACTION_SCHEDULE_REMINDER = "com.example.action.SCHEDULE_REMINDER"
    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    const val EXTRA_TARGET_START_MILLIS = "extra_target_start_millis"
    const val EXTRA_TARGET_REMINDER_MILLIS = "extra_target_reminder_millis"
  }
}

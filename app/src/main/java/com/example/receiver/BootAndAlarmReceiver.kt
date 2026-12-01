package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.VaultLockApp
import com.example.domain.LockEvaluator
import com.example.domain.resolveIs24Hour
import com.example.service.LockSessionForegroundService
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
          )

        ScreenLockController.syncKeyguardBiometricRestriction(
          context = context,
          lockActive = activeState.isScreenLockModeActive,
          disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
        )

        when (action) {
          Intent.ACTION_BOOT_COMPLETED,
          ACTION_LOCKED_BOOT_COMPLETED,
          ACTION_QUICKBOOT_POWERON,
          ACTION_HTC_QUICKBOOT_POWERON,
          Intent.ACTION_REBOOT,
          Intent.ACTION_MY_PACKAGE_REPLACED -> {
            if (activeState.isAnyLockActive) {
              LockSessionForegroundService.ensureRunning(context)
              if (!activeState.isBlocklistMode) {
                ScreenLockController.triggerImmediateLock(
                  context = context,
                  preferDeviceAdmin = prefs.preferDeviceAdminLock,
                  disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
                  cooldownMillis = prefs.cooldownMillis,
                  respectCooldown = false,
                )
              }
            }
            ScreenLockController.syncScheduleAlarms(
              context = context,
              schedules = schedules,
              lockAtScheduleStart = prefs.lockAtScheduleStart,
              allowExtendedLockDuration = prefs.allowExtendedLockDuration,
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
                )
              }
            if (scheduleEvalState.isAnyLockActive) {
              ScreenLockController.resetFloatingButtonTempHidden()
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
                  ScreenLockController.triggerImmediateLock(
                    context = context,
                    preferDeviceAdmin = prefs.preferDeviceAdminLock,
                    disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
                    cooldownMillis = prefs.cooldownMillis,
                    respectCooldown = false,
                  )
                }
              }
            }
            ScreenLockController.syncScheduleAlarms(
              context = context,
              schedules = schedules,
              lockAtScheduleStart = prefs.lockAtScheduleStart,
              allowExtendedLockDuration = prefs.allowExtendedLockDuration,
            )
          }
          ACTION_SCHEDULE_REMINDER -> {
            val scheduleId = intent.getLongExtra(EXTRA_SCHEDULE_ID, -1L)
            val schedule = if (scheduleId > 0L) repo.getScheduleById(scheduleId) else null
            if (
              schedule != null &&
                schedule.enabled &&
                schedule.reminderMinutesBefore > 0 &&
                (prefs.allowExtendedLockDuration || !schedule.isMultiDay)
            ) {
              com.example.service.ScheduleReminderNotifier.showReminder(
                context = context,
                schedule = schedule,
                is24Hour = resolveIs24Hour(context, prefs.timeFormatPreference),
              )
            }
            ScreenLockController.syncScheduleAlarms(
              context = context,
              schedules = schedules,
              lockAtScheduleStart = prefs.lockAtScheduleStart,
              allowExtendedLockDuration = prefs.allowExtendedLockDuration,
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

    private const val ACTION_LOCKED_BOOT_COMPLETED = "android.intent.action.LOCKED_BOOT_COMPLETED"
    private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    private const val ACTION_HTC_QUICKBOOT_POWERON = "com.htc.intent.action.QUICKBOOT_POWERON"
  }
}

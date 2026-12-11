package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.MainActivity
import com.example.data.HapticFeedbackMode
import com.example.data.ScheduleEntity
import com.example.domain.LockEvaluator
import com.example.domain.PermissionStatusHelper
import com.example.receiver.BootAndAlarmReceiver
import com.example.receiver.VaultLockDeviceAdminReceiver
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.drawer.BlockedAppActivity
import com.example.ui.drawer.PausePromptActivity
import com.example.ui.widget.QuickLockMenuActivity
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ScreenLockController {

  private val lastLockElapsedMs = AtomicLong(0L)
  private val lastDpmLockNowElapsedMs = AtomicLong(0L)
  private val deferredScheduleLockPending = AtomicBoolean(false)
  private val drawerLaunchGraceUntilElapsedMs = AtomicLong(0L)
  private val drawerLaunchTargetPackage = AtomicReference<String?>(null)
  private val floatingButtonTempHiddenFlowMutable = MutableStateFlow(false)
  val floatingButtonTempHiddenFlow: StateFlow<Boolean> =
    floatingButtonTempHiddenFlowMutable.asStateFlow()

  @Volatile var isMainActivityForeground: Boolean = false

  fun isSelfPackageExemptFromEnforcement(
    ownPackageName: String,
    candidatePackage: String,
    isMainActivityForeground: Boolean,
    isDrawerVisible: Boolean,
    isBlockedPopupVisible: Boolean,
    isQuickLockMenuVisible: Boolean,
    triggerClassHint: String?,
  ): Boolean {
    if (candidatePackage != ownPackageName) return false
    if (isDrawerVisible || isBlockedPopupVisible || isQuickLockMenuVisible || PausePromptActivity.isVisible) {
      return true
    }
    if (
      triggerClassHint == AllowedLauncherActivity::class.java.name ||
        triggerClassHint == BlockedAppActivity::class.java.name ||
        triggerClassHint == QuickLockMenuActivity::class.java.name ||
        triggerClassHint == PausePromptActivity::class.java.name
    ) {
      return true
    }
    // Only Allagí's MainActivity obeys the user's allowlist/blocklist rules; whenever MainActivity
    // is not foreground, own-package windows belong to the drawer, blocked popup, pause prompt, or quick menu.
    return !isMainActivityForeground
  }

  fun shouldSuppressForNotificationShade(
    isNotificationShadeFocused: Boolean,
    candidatePackage: String,
    homePackages: Set<String>,
    hasVisibleAllowedOrDrawerWindow: Boolean,
  ): Boolean {
    if (!isNotificationShadeFocused) return false
    if (hasVisibleAllowedOrDrawerWindow) return true
    return homePackages.contains(candidatePackage)
  }

  fun isFloatingButtonTempHidden(): Boolean = floatingButtonTempHiddenFlowMutable.value

  fun setFloatingButtonTempHidden(hidden: Boolean) {
    floatingButtonTempHiddenFlowMutable.value = hidden
  }

  fun resetFloatingButtonTempHidden() {
    floatingButtonTempHiddenFlowMutable.value = false
  }

  fun beginDrawerLaunchGrace(targetPackage: String?, durationMs: Long = 2600L) {
    drawerLaunchTargetPackage.set(targetPackage)
    drawerLaunchGraceUntilElapsedMs.set(SystemClock.elapsedRealtime() + durationMs.coerceAtLeast(0L))
  }

  fun clearDrawerLaunchGrace() {
    drawerLaunchGraceUntilElapsedMs.set(0L)
    drawerLaunchTargetPackage.set(null)
  }

  fun consumeLaunchGraceIfTargetReached(activePackage: String): Boolean {
    val target = drawerLaunchTargetPackage.get() ?: return false
    if (activePackage == target && isInDrawerLaunchGrace()) {
      clearDrawerLaunchGrace()
      return true
    }
    return false
  }

  fun isInDrawerLaunchGrace(): Boolean =
    SystemClock.elapsedRealtime() < drawerLaunchGraceUntilElapsedMs.get()

  fun setDeferredScheduleLockPending(pending: Boolean) {
    deferredScheduleLockPending.set(pending)
  }

  fun isDeferredScheduleLockPending(): Boolean = deferredScheduleLockPending.get()

  fun tryConsumeAndTriggerDeferredScheduleLock(
    context: Context,
    preferDeviceAdmin: Boolean,
    disableFaceUnlock: Boolean = false,
    cooldownMillis: Long,
  ): Boolean {
    if (isMainActivityForeground) return false
    if (!deferredScheduleLockPending.compareAndSet(true, false)) return false
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    if (pm?.isInteractive == false) return false
    return triggerImmediateLock(
      context = context,
      preferDeviceAdmin = preferDeviceAdmin,
      disableFaceUnlock = disableFaceUnlock,
      cooldownMillis = cooldownMillis,
      respectCooldown = false,
    )
  }

  fun lockNowWithDeviceAdmin(context: Context): Boolean {
    val dpm =
      context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        ?: return false
    val adminComponent = ComponentName(context, VaultLockDeviceAdminReceiver::class.java)
    if (!dpm.isAdminActive(adminComponent)) return false
    return runCatching {
      lastDpmLockNowElapsedMs.set(SystemClock.elapsedRealtime())
      dpm.lockNow()
      true
    }.getOrDefault(false)
  }

  fun enforceStrongAuthOnScreenOff(context: Context): Boolean {
    val nowElapsed = SystemClock.elapsedRealtime()
    if (nowElapsed - lastDpmLockNowElapsedMs.get() < 2500L) {
      return false
    }
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    if (pm?.isInteractive == true) return false
    return lockNowWithDeviceAdmin(context)
  }

  fun syncKeyguardBiometricRestriction(
    context: Context,
    lockActive: Boolean,
    disableFaceUnlock: Boolean,
  ): Boolean {
    val dpm =
      context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        ?: return false
    val adminComponent = ComponentName(context, VaultLockDeviceAdminReceiver::class.java)
    if (!dpm.isAdminActive(adminComponent)) return false

    val isOwner =
      runCatching {
        dpm.isDeviceOwnerApp(context.packageName) || dpm.isProfileOwnerApp(context.packageName)
      }.getOrDefault(false)

    if (isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val desiredFeatures =
        if (lockActive && disableFaceUnlock) {
          DevicePolicyManager.KEYGUARD_DISABLE_FACE
        } else {
          DevicePolicyManager.KEYGUARD_DISABLE_FEATURES_NONE
        }
      runCatching {
        val current = dpm.getKeyguardDisabledFeatures(adminComponent)
        if (current != desiredFeatures) {
          dpm.setKeyguardDisabledFeatures(adminComponent, desiredFeatures)
        }
      }
    }
    return true
  }

  fun triggerImmediateLock(
    context: Context,
    preferDeviceAdmin: Boolean,
    disableFaceUnlock: Boolean = false,
    cooldownMillis: Long = 1500L,
    respectCooldown: Boolean = true,
  ): Boolean {
    val nowElapsed = SystemClock.elapsedRealtime()
    if (respectCooldown) {
      val prev = lastLockElapsedMs.get()
      if (nowElapsed - prev < cooldownMillis) {
        return false
      }
    }

    val accessibility = VaultLockAccessibilityService.instance
    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
    val adminComponent = ComponentName(context, VaultLockDeviceAdminReceiver::class.java)
    val isAdminActive = dpm?.isAdminActive(adminComponent) == true
    val shouldUseDeviceAdmin = (preferDeviceAdmin || disableFaceUnlock) && isAdminActive

    val canLock =
      shouldUseDeviceAdmin ||
        (accessibility != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ||
        isAdminActive

    if (!canLock) return false

    lastLockElapsedMs.set(nowElapsed)

    val executeLock = {
      when {
        shouldUseDeviceAdmin -> {
          val locked = lockNowWithDeviceAdmin(context)
          if (!locked && accessibility != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            accessibility.performLockScreenAction()
          }
        }
        accessibility != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
          val ok = accessibility.performLockScreenAction()
          if (!ok && isAdminActive) {
            lockNowWithDeviceAdmin(context)
          }
        }
        isAdminActive -> {
          lockNowWithDeviceAdmin(context)
        }
      }
    }

    if (accessibility != null) {
      accessibility.performHomeAction()
      android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(executeLock, 120L)
    } else {
      executeLock()
    }
    return true
  }

  fun performFeedback(context: Context, mode: HapticFeedbackMode) {
    if (mode == HapticFeedbackMode.OFF) return
    val durationMs = if (mode == HapticFeedbackMode.STRONG) 38L else 18L
    val amplitude = if (mode == HapticFeedbackMode.STRONG) 180 else 80
    runCatching {
      val vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
            ?.defaultVibrator
        } else {
          @Suppress("DEPRECATION")
          context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
      if (vibrator?.hasVibrator() == true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        } else {
          @Suppress("DEPRECATION")
          vibrator.vibrate(durationMs)
        }
      }
    }
  }

  fun playFocusChimeIfEnabled(context: Context, enabled: Boolean) {
    if (!enabled) return
    runCatching {
      val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
      if (audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
      val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 45)
      tg.startTone(ToneGenerator.TONE_PROP_BEEP, 160)
      android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
        { runCatching { tg.release() } },
        250L,
      )
    }
  }

  fun syncScheduleAlarms(
    context: Context,
    schedules: List<ScheduleEntity>,
    lockAtScheduleStart: Boolean,
    allowExtendedLockDuration: Boolean = true,
    vacationPauseUntilMillis: Long = 0L,
  ) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val nowMillis = System.currentTimeMillis()
    val canExact = PermissionStatusHelper.canScheduleExactAlarms(context)

    for (schedule in schedules) {
      val nextStart =
        if (lockAtScheduleStart && schedule.enabled && schedule.lockAtStart && schedule.daysMask != 0) {
          LockEvaluator.computeNextStartTimeMillis(
            schedule = schedule,
            nowMillis = nowMillis,
            allowExtendedLockDuration = allowExtendedLockDuration,
            vacationPauseUntilMillis = vacationPauseUntilMillis,
          )
        } else {
          null
        }

      val startPendingIntent =
        buildSchedulePendingIntent(
          context = context,
          action = BootAndAlarmReceiver.ACTION_SCHEDULE_START_LOCK,
          requestCode = scheduleRequestCode(schedule.id),
          scheduleId = schedule.id,
          targetStartMillis = nextStart ?: 0L,
          targetReminderMillis = 0L,
          flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      alarmManager.cancel(startPendingIntent)
      if (nextStart != null) {
        scheduleRtcAlarm(context, alarmManager, nextStart, startPendingIntent, canExact)
      }

      val nextReminderOcc =
        if (schedule.enabled && schedule.reminderMinutesBefore > 0 && schedule.daysMask != 0) {
          LockEvaluator.computeNextReminderOccurrence(
            schedule = schedule,
            nowMillis = nowMillis,
            allowExtendedLockDuration = allowExtendedLockDuration,
            vacationPauseUntilMillis = vacationPauseUntilMillis,
          )
        } else {
          null
        }

      val reminderPendingIntent =
        buildSchedulePendingIntent(
          context = context,
          action = BootAndAlarmReceiver.ACTION_SCHEDULE_REMINDER,
          requestCode = reminderRequestCode(schedule.id),
          scheduleId = schedule.id,
          targetStartMillis = nextReminderOcc?.startMillis ?: 0L,
          targetReminderMillis = nextReminderOcc?.reminderMillis ?: 0L,
          flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      alarmManager.cancel(reminderPendingIntent)
      if (nextReminderOcc != null) {
        scheduleRtcAlarm(
          context = context,
          alarmManager = alarmManager,
          triggerAtMillis = nextReminderOcc.reminderMillis,
          pendingIntent = reminderPendingIntent,
          canExact = canExact,
        )
      }
    }
  }

  fun cancelScheduleAlarm(context: Context, scheduleId: Long) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val startPending =
      PendingIntent.getBroadcast(
        context,
        scheduleRequestCode(scheduleId),
        Intent(context, BootAndAlarmReceiver::class.java).apply {
          action = BootAndAlarmReceiver.ACTION_SCHEDULE_START_LOCK
          putExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_ID, scheduleId)
        },
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
      )
    if (startPending != null) {
      alarmManager.cancel(startPending)
    }

    val reminderPending =
      PendingIntent.getBroadcast(
        context,
        reminderRequestCode(scheduleId),
        Intent(context, BootAndAlarmReceiver::class.java).apply {
          action = BootAndAlarmReceiver.ACTION_SCHEDULE_REMINDER
          putExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_ID, scheduleId)
        },
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
      )
    if (reminderPending != null) {
      alarmManager.cancel(reminderPending)
    }
  }

  private fun buildSchedulePendingIntent(
    context: Context,
    action: String,
    requestCode: Int,
    scheduleId: Long,
    targetStartMillis: Long,
    targetReminderMillis: Long,
    flags: Int,
  ): PendingIntent {
    val intent =
      Intent(context, BootAndAlarmReceiver::class.java).apply {
        this.action = action
        putExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_ID, scheduleId)
        putExtra(BootAndAlarmReceiver.EXTRA_TARGET_START_MILLIS, targetStartMillis)
        putExtra(BootAndAlarmReceiver.EXTRA_TARGET_REMINDER_MILLIS, targetReminderMillis)
      }
    return PendingIntent.getBroadcast(context, requestCode, intent, flags)
  }

  private fun scheduleRtcAlarm(
    context: Context,
    alarmManager: AlarmManager,
    triggerAtMillis: Long,
    pendingIntent: PendingIntent,
    canExact: Boolean,
  ) {
    if (canExact) {
      val scheduledAlarmClock =
        runCatching {
          val showIntent =
            PendingIntent.getActivity(
              context,
              99_100,
              Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
              },
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
          alarmManager.setAlarmClock(
            AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
            pendingIntent,
          )
          true
        }.getOrDefault(false)
      if (!scheduledAlarmClock) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
          )
        } else {
          alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
      }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    } else {
      alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }
  }

  private fun scheduleRequestCode(scheduleId: Long): Int =
    (20_000 + (scheduleId % 50_000L)).toInt()

  private fun reminderRequestCode(scheduleId: Long): Int =
    (80_000 + (scheduleId % 50_000L)).toInt()
}

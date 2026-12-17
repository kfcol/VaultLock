package com.example.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.VaultLockApp
import com.example.data.NotificationMuteMode
import com.example.data.VaultLockPreferences
import com.example.domain.ActiveLockState
import com.example.domain.PermissionStatusHelper
import com.example.domain.formatTimestampAsTime
import com.example.domain.resolveIs24Hour
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object NotificationMuteController {

  @Volatile var isMutingActiveNow: Boolean = false
    private set

  @Volatile var isDndManagedByAllagi: Boolean = false
    private set

  private val releaseInFlight = AtomicBoolean(false)

  fun syncOnStateChange(
    context: Context,
    activeState: ActiveLockState,
    prefs: VaultLockPreferences,
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    val shouldMute =
      activeState.isAnyLockActive && prefs.notificationMuteMode != NotificationMuteMode.OFF
    val shouldDnd =
      activeState.isAnyLockActive && prefs.notificationMuteMode == NotificationMuteMode.SYSTEM_DND

    val wasMuting = isMutingActiveNow
    isMutingActiveNow = shouldMute

    if (shouldDnd != isDndManagedByAllagi) {
      syncDndState(context, shouldDnd)
    }

    if (wasMuting && !shouldMute) {
      releaseHeldNotifications(context, prefs, nowMillis)
    }
  }

  private fun syncDndState(context: Context, shouldEnableDnd: Boolean) {
    if (!PermissionStatusHelper.isDndPolicyAccessGranted(context)) {
      isDndManagedByAllagi = false
      return
    }
    val app = context.applicationContext as? VaultLockApp
    val nm = context.getSystemService(NotificationManager::class.java) ?: return
    if (shouldEnableDnd && !isDndManagedByAllagi) {
      runCatching {
        val currentFilter = nm.currentInterruptionFilter
        app?.expansionStore?.savePreviousDndFilterIfUnset(currentFilter)
        if (currentFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
          nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }
        isDndManagedByAllagi = true
      }
    } else if (!shouldEnableDnd && isDndManagedByAllagi) {
      isDndManagedByAllagi = false
      val previousFilter =
        app?.expansionStore?.consumePreviousDndFilter() ?: NotificationManager.INTERRUPTION_FILTER_ALL
      runCatching {
        if (nm.currentInterruptionFilter != previousFilter) {
          nm.setInterruptionFilter(previousFilter)
        }
      }
    }
  }

  fun releaseHeldNotifications(
    context: Context,
    prefs: VaultLockPreferences,
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    val app = context.applicationContext as? VaultLockApp ?: return
    if (!releaseInFlight.compareAndSet(false, true)) return

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val held = app.expansionStore.consumeMutedNotifications()
        if (held.isEmpty() || !PermissionStatusHelper.areNotificationsGranted(app)) return@launch

        val nm = app.getSystemService(NotificationManager::class.java) ?: return@launch
        val is24Hour = resolveIs24Hour(app, prefs.timeFormatPreference)
        val openAppIntent =
          PendingIntent.getActivity(
            app,
            9500,
            Intent(app, MainActivity::class.java).apply {
              flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )

        held.takeLast(12).forEachIndexed { idx, record ->
          val launchIntent =
            app.packageManager.getLaunchIntentForPackage(record.packageName)?.let { pkgIntent ->
              pkgIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              PendingIntent.getActivity(
                app,
                9600 + idx,
                pkgIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
              )
            } ?: openAppIntent

          val timeText = formatTimestampAsTime(record.postTimeMillis, is24Hour)
          val headerName = record.conversationTitle ?: record.appName
          val titleText =
            if (record.title.isNotBlank()) "$headerName: ${record.title}"
            else headerName
          val bodyText =
            if (record.text.isNotBlank()) "${record.text} ($timeText)"
            else "Held notification from $timeText"

          val notif =
            NotificationCompat.Builder(app, VaultLockApp.RELEASED_NOTIFICATIONS_CHANNEL_ID)
              .setSmallIcon(android.R.drawable.ic_popup_reminder)
              .setContentTitle(titleText)
              .setContentText(bodyText)
              .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
              .setWhen(record.postTimeMillis.takeIf { it > 0L } ?: nowMillis)
              .setShowWhen(true)
              .setAutoCancel(true)
              .setPriority(NotificationCompat.PRIORITY_DEFAULT)
              .setCategory(NotificationCompat.CATEGORY_SOCIAL)
              .setContentIntent(launchIntent)
              .setGroup("allagi_released_group")
              .build()

          nm.notify(96_000 + idx, notif)
        }
      } finally {
        releaseInFlight.set(false)
      }
    }
  }
}

package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.VaultLockApp
import com.example.data.MutedNotificationRecord

class NotificationMuteService : NotificationListenerService() {

  override fun onListenerConnected() {
    super.onListenerConnected()
    isConnected = true
  }

  override fun onListenerDisconnected() {
    isConnected = false
    super.onListenerDisconnected()
  }

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    if (sbn == null) return
    if (!NotificationMuteController.isMutingActiveNow) return

    val pkg = sbn.packageName ?: return
    if (pkg == packageName) return
    if (sbn.isOngoing) return

    val notif = sbn.notification ?: return
    val category = notif.category
    if (
      category == Notification.CATEGORY_CALL ||
        category == Notification.CATEGORY_ALARM ||
        category == Notification.CATEGORY_SYSTEM
    ) {
      return
    }

    val extras = notif.extras
    val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
    val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
    val convTitle =
      extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()?.takeIf {
        it.isNotBlank()
      }
    val appLabel =
      runCatching {
        val ai = packageManager.getApplicationInfo(pkg, 0)
        packageManager.getApplicationLabel(ai).toString()
      }.getOrNull()?.takeIf { it.isNotBlank() } ?: pkg

    val app = applicationContext as? VaultLockApp ?: return
    app.expansionStore.addHeldMutedNotification(
      MutedNotificationRecord(
        key = sbn.key ?: "${pkg}_${sbn.postTime}",
        packageName = pkg,
        appName = appLabel,
        title = title,
        text = text,
        postTimeMillis = sbn.postTime,
        conversationTitle = convTitle,
      )
    )
    runCatching { cancelNotification(sbn.key) }
  }

  companion object {
    @Volatile var isConnected: Boolean = false
      private set
  }
}

package com.example.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.VaultLockApp
import com.example.data.AutoBlockNewInstallsMode
import com.example.data.QuarantinedAppEntity
import com.example.data.SecurityAuditSeverity
import com.example.domain.PermissionStatusHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PackageInstallReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != Intent.ACTION_PACKAGE_ADDED) return
    if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
    val pkg = intent.data?.schemeSpecificPart?.trim().orEmpty()
    if (pkg.isEmpty() || pkg == context.packageName) return

    val pendingResult = goAsync()
    val app = context.applicationContext as? VaultLockApp ?: run {
      pendingResult.finish()
      return
    }

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val repo = app.repository
        val prefs = repo.getPreferences()
        if (!prefs.autoBlockNewInstallsEnabled) return@launch

        val now = System.currentTimeMillis()
        val label =
          runCatching {
            val ai = app.packageManager.getApplicationInfo(pkg, 0)
            app.packageManager.getApplicationLabel(ai).toString()
          }.getOrNull()?.takeIf { it.isNotBlank() } ?: pkg

        app.expansionStore.addQuarantinedApp(
          QuarantinedAppEntity(
            packageName = pkg,
            appLabel = label,
            installedAtMillis = now,
          )
        )

        if (prefs.autoBlockNewInstallsMode == AutoBlockNewInstallsMode.ADD_TO_BLOCKLIST) {
          val lists = repo.getAppLists()
          lists
            .filter { it.isBlocklistMode }
            .forEach { blockList ->
              repo.setAppAllowed(
                packageName = pkg,
                scopeKey = com.example.data.AllowlistScope.listScopeKey(blockList.id),
                allowed = true,
              )
            }
        }

        app.expansionStore.recordSecurityAuditEvent(
          severity = SecurityAuditSeverity.WARNING,
          summary = "New App Auto-Blocked",
          detail = "$label ($pkg) was placed in new-install quarantine.",
          occurredAtMillis = now,
        )

        if (PermissionStatusHelper.areNotificationsGranted(app)) {
          val nm = app.getSystemService(NotificationManager::class.java)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            nm.createNotificationChannel(
              NotificationChannel(
                CHANNEL_ID,
                "New Install Alerts",
                NotificationManager.IMPORTANCE_DEFAULT,
              )
            )
          }
          val openPending =
            PendingIntent.getActivity(
              app,
              9401,
              Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
              },
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
          val notif =
            NotificationCompat.Builder(app, CHANNEL_ID)
              .setSmallIcon(android.R.drawable.ic_lock_lock)
              .setContentTitle("New app quarantined: $label")
              .setContentText("Auto-block new installs is enabled. Review in Security Audit.")
              .setAutoCancel(true)
              .setContentIntent(openPending)
              .build()
          nm?.notify(94_100 + (pkg.hashCode() and 0xFF), notif)
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    private const val CHANNEL_ID = "vaultlock_new_installs"
  }
}

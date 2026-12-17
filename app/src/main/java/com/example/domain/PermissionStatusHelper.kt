package com.example.domain

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.receiver.VaultLockDeviceAdminReceiver
import com.example.service.NotificationMuteService
import com.example.service.VaultLockAccessibilityService

@Immutable
data class SystemStatusSnapshot(
  val isAccessibilityEnabled: Boolean = false,
  val isDeviceAdminEnabled: Boolean = false,
  val isNotificationsGranted: Boolean = false,
  val isIgnoringBatteryOptimizations: Boolean = false,
  val canScheduleExactAlarms: Boolean = true,
  val isDeviceLockSecure: Boolean = true,
  val isUsageAccessGranted: Boolean = false,
  val supportsGlobalLockAction: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
  val hasNfcHardware: Boolean = false,
  val isNfcEnabled: Boolean = false,
  val hasLocationPermission: Boolean = false,
  val hasCameraPermission: Boolean = false,
  val isNotificationListenerEnabled: Boolean = false,
  val isDndPolicyAccessGranted: Boolean = false,
) {
  val hasDndPolicyAccess: Boolean
    get() = isDndPolicyAccessGranted

  val canEnforceLock: Boolean
    get() =
      isAccessibilityEnabled &&
        (supportsGlobalLockAction || isDeviceAdminEnabled)
}

object PermissionStatusHelper {

  fun inspect(context: Context): SystemStatusSnapshot {
    val (hasNfc, nfcEnabled) = inspectNfc(context)
    return SystemStatusSnapshot(
      isAccessibilityEnabled = isAccessibilityServiceEnabled(context),
      isDeviceAdminEnabled = isDeviceAdminActive(context),
      isNotificationsGranted = areNotificationsGranted(context),
      isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
      canScheduleExactAlarms = canScheduleExactAlarms(context),
      isDeviceLockSecure = isDeviceSecure(context),
      isUsageAccessGranted = hasUsageAccess(context),
      supportsGlobalLockAction = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
      hasNfcHardware = hasNfc,
      isNfcEnabled = nfcEnabled,
      hasLocationPermission = hasLocationPermission(context),
      hasCameraPermission = hasCameraPermission(context),
      isNotificationListenerEnabled = isNotificationListenerEnabled(context),
      isDndPolicyAccessGranted = isDndPolicyAccessGranted(context),
    )
  }

  fun isAccessibilityServiceEnabled(context: Context): Boolean {
    if (VaultLockAccessibilityService.isRunning) return true
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    val expectedComponent = ComponentName(context, VaultLockAccessibilityService::class.java)
    val enabledList =
      runCatching {
        am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
      }.getOrNull()
    if (
      enabledList?.any {
        it.resolveInfo?.serviceInfo?.let { si ->
          si.packageName == expectedComponent.packageName &&
            si.name == expectedComponent.className
        } == true
      } == true
    ) {
      return true
    }
    val enabledSetting =
      Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      ) ?: return false
    val flattened = expectedComponent.flattenToString()
    val shortFlattened = expectedComponent.flattenToShortString()
    return enabledSetting.split(':').any {
      it.equals(flattened, ignoreCase = true) || it.equals(shortFlattened, ignoreCase = true)
    }
  }

  fun isDeviceAdminActive(context: Context): Boolean {
    val dpm =
      context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        ?: return false
    val admin = ComponentName(context, VaultLockDeviceAdminReceiver::class.java)
    return dpm.isAdminActive(admin)
  }

  fun areNotificationsGranted(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val permGranted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!permGranted) return false
    }
    return NotificationManagerCompat.from(context).areNotificationsEnabled()
  }

  fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return pm.isIgnoringBatteryOptimizations(context.packageName)
  }

  fun canScheduleExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
    return am.canScheduleExactAlarms()
  }

  fun isDeviceSecure(context: Context): Boolean {
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return true
    return km.isDeviceSecure
  }

  fun hasUsageAccess(context: Context): Boolean {
    return runCatching {
      val appOps =
        context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
          ?: return@runCatching false
      val mode =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
          )
        } else {
          @Suppress("DEPRECATION")
          appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
          )
        }
      if (mode == AppOpsManager.MODE_DEFAULT) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.PACKAGE_USAGE_STATS) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        mode == AppOpsManager.MODE_ALLOWED
      }
    }.getOrDefault(false)
  }

  fun hasLocationPermission(context: Context): Boolean {
    val fine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
      PackageManager.PERMISSION_GRANTED

  fun isNotificationListenerEnabled(context: Context): Boolean {
    val enabledListeners = NotificationManagerCompat.getEnabledListenerPackages(context)
    if (enabledListeners.contains(context.packageName)) return true
    val expected = ComponentName(context, NotificationMuteService::class.java)
    val raw =
      Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        ?: return false
    val flat = expected.flattenToString()
    val shortFlat = expected.flattenToShortString()
    return raw.split(':').any {
      it.equals(flat, ignoreCase = true) || it.equals(shortFlat, ignoreCase = true)
    }
  }

  fun isDndPolicyAccessGranted(context: Context): Boolean {
    val nm =
      context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        ?: return false
    return nm.isNotificationPolicyAccessGranted
  }

  private fun inspectNfc(context: Context): Pair<Boolean, Boolean> {
    val adapter = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
    return if (adapter == null) false to false else true to adapter.isEnabled
  }
}

package com.example.domain

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager

object AlwaysAllowedPackages {

  private val emergencyAndDialerPackages =
    setOf(
      "com.android.emergency",
      "com.android.phone",
      "com.android.server.telecom",
      "com.android.dialer",
      "com.google.android.dialer",
      "com.samsung.android.dialer",
      "com.samsung.android.incallui",
      "com.android.incallui",
    )

  fun resolveAlwaysAllowedPackages(
    context: Context,
    includeEmergencyAndKeyboards: Boolean = false,
  ): Set<String> {
    if (!includeEmergencyAndKeyboards) return emptySet()

    val allowed = HashSet<String>(emergencyAndDialerPackages)
    val pm = context.packageManager

    // 1. Enabled keyboards (IMEs)
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    runCatching { imm?.enabledInputMethodList }
      .getOrNull()
      ?.forEach { ime -> ime.packageName?.let { allowed.add(it) } }

    // 2. Default dialer & dialer / emergency handlers
    val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    runCatching { telecom?.defaultDialerPackage }
      .getOrNull()
      ?.takeIf { it.isNotBlank() }
      ?.let { allowed.add(it) }

    val dialIntent = Intent(Intent.ACTION_DIAL)
    runCatching { pm.queryIntentActivities(dialIntent, PackageManager.MATCH_ALL) }
      .getOrNull()
      ?.forEach { info -> info.activityInfo?.packageName?.let { allowed.add(it) } }

    return allowed
  }

  fun isAlwaysAllowed(
    context: Context,
    packageName: String?,
    includeEmergencyAndKeyboards: Boolean = false,
  ): Boolean {
    if (!includeEmergencyAndKeyboards || packageName.isNullOrBlank()) return false
    return resolveAlwaysAllowedPackages(context, includeEmergencyAndKeyboards = true)
      .contains(packageName)
  }
}

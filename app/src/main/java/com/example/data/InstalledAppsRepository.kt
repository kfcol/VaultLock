package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class InstalledAppInfo(
  val packageName: String,
  val label: String,
  val isSystemApp: Boolean,
)

class InstalledAppsRepository(private val context: Context) {

  @Volatile private var cachedApps: List<InstalledAppInfo>? = null

  fun getCachedLaunchableAppsOrNull(): List<InstalledAppInfo>? = cachedApps

  suspend fun loadLaunchableApps(forceRefresh: Boolean = false): List<InstalledAppInfo> {
    if (!forceRefresh) {
      cachedApps?.let { return it }
    }
    return withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val ownPackage = context.packageName
      val settingsPackage = resolveSettingsPackage(pm)

      val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
      val resolveInfos = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)

      val seenPackages = HashSet<String>()
      val results = ArrayList<InstalledAppInfo>(resolveInfos.size)

      for (info in resolveInfos) {
        val pkg = info.activityInfo?.packageName ?: continue
        if (!seenPackages.add(pkg)) continue
        results.add(buildAppInfo(pm, info, pkg, ownPackage, settingsPackage))
      }

      results.sortBy { it.label.lowercase() }
      cachedApps = results
      results
    }
  }

  suspend fun loadLaunchableAppsForPackages(packages: Set<String>): List<InstalledAppInfo> {
    if (packages.isEmpty()) return emptyList()
    cachedApps?.let { cached ->
      return cached.filter { packages.contains(it.packageName) }
    }
    return withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val ownPackage = context.packageName
      val settingsPackage = resolveSettingsPackage(pm)
      val results = ArrayList<InstalledAppInfo>(packages.size)

      for (pkg in packages) {
        val pkgIntent =
          Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage(pkg)
        val info = pm.queryIntentActivities(pkgIntent, PackageManager.MATCH_ALL).firstOrNull()
        if (info != null) {
          results.add(buildAppInfo(pm, info, pkg, ownPackage, settingsPackage))
        } else {
          val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
          val label =
            pm.getApplicationLabel(appInfo).toString().trim().takeIf { it.isNotBlank() } ?: pkg
          val rawIsSystem =
            (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
              (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
          val treatAsSystemOnly =
            rawIsSystem &&
              pkg != ownPackage &&
              pkg != settingsPackage &&
              pkg != "com.android.settings"
          results.add(
            InstalledAppInfo(
              packageName = pkg,
              label = label,
              isSystemApp = treatAsSystemOnly,
            )
          )
        }
      }

      results.sortBy { it.label.lowercase() }
      results
    }
  }

  private fun resolveSettingsPackage(pm: PackageManager): String =
    runCatching {
        pm.resolveActivity(Intent(Settings.ACTION_SETTINGS), PackageManager.MATCH_DEFAULT_ONLY)
          ?.activityInfo
          ?.packageName
      }
      .getOrNull() ?: "com.android.settings"

  private fun buildAppInfo(
    pm: PackageManager,
    info: android.content.pm.ResolveInfo,
    pkg: String,
    ownPackage: String,
    settingsPackage: String,
  ): InstalledAppInfo {
    val label = info.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: pkg
    val appInfo = info.activityInfo?.applicationInfo
      ?: runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
    val rawIsSystem =
      appInfo != null &&
        ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
          (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)

    // Keep Allagí and Settings visible in the main allowlist without needing the System filter
    val treatAsSystemOnly =
      rawIsSystem && pkg != ownPackage && pkg != settingsPackage && pkg != "com.android.settings"

    return InstalledAppInfo(
      packageName = pkg,
      label = label,
      isSystemApp = treatAsSystemOnly,
    )
  }
}

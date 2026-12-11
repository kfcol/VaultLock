package com.example.domain

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import kotlin.math.abs

enum class AppIconCategory(val title: String) {
  BUILT_IN("Built-In Themes"),
  STARTER_PRESETS("Custom Starter Presets"),
  MONOCHROME("Monochrome Classics"),
  EXTRA_COLORS("Extra Color Combos"),
}

/**
 * Bundled adaptive launcher icon presets wired to `<activity-alias>` components in
 * `AndroidManifest.xml`. Exactly one alias stays enabled at all times.
 */
enum class AppIconPreset(
  val storageKey: String,
  val displayLabel: String,
  val aliasSimpleName: String,
  val backgroundArgb: Int,
  val foregroundArgb: Int,
  val category: AppIconCategory,
) {
  // 6 Built-In Themes
  DEFAULT(
    storageKey = "default",
    displayLabel = "Default",
    aliasSimpleName = "LauncherDefault",
    backgroundArgb = 0xFF09111C.toInt(),
    foregroundArgb = 0xFF3B82F6.toInt(),
    category = AppIconCategory.BUILT_IN,
  ),
  LIGHT(
    storageKey = "light",
    displayLabel = "Light",
    aliasSimpleName = "LauncherLight",
    backgroundArgb = 0xFFFFFFFF.toInt(),
    foregroundArgb = 0xFF2563EB.toInt(),
    category = AppIconCategory.BUILT_IN,
  ),
  DARK(
    storageKey = "dark",
    displayLabel = "Dark",
    aliasSimpleName = "LauncherDark",
    backgroundArgb = 0xFF050608.toInt(),
    foregroundArgb = 0xFF60A5FA.toInt(),
    category = AppIconCategory.BUILT_IN,
  ),
  WARM(
    storageKey = "warm",
    displayLabel = "Warm",
    aliasSimpleName = "LauncherWarm",
    backgroundArgb = 0xFF110C08.toInt(),
    foregroundArgb = 0xFFF59E0B.toInt(),
    category = AppIconCategory.BUILT_IN,
  ),
  AMOLED(
    storageKey = "amoled",
    displayLabel = "Onyx Blue",
    aliasSimpleName = "LauncherAmoled",
    backgroundArgb = 0xFF000000.toInt(),
    foregroundArgb = 0xFF4F8BFF.toInt(),
    category = AppIconCategory.EXTRA_COLORS,
  ),
  SITH(
    storageKey = "sith",
    displayLabel = "Sith",
    aliasSimpleName = "LauncherSith",
    backgroundArgb = 0xFF060506.toInt(),
    foregroundArgb = 0xFFE61938.toInt(),
    category = AppIconCategory.BUILT_IN,
  ),

  // 8 Custom Theme Starter Presets
  CYBER_VIOLET(
    storageKey = "cyber_violet",
    displayLabel = "Cyber Violet",
    aliasSimpleName = "LauncherCyberViolet",
    backgroundArgb = 0xFF0D0A16.toInt(),
    foregroundArgb = 0xFF8B5CF6.toInt(),
    category = AppIconCategory.STARTER_PRESETS,
  ),
  EMERALD_NIGHT(
    storageKey = "emerald_night",
    displayLabel = "Emerald Night",
    aliasSimpleName = "LauncherEmeraldNight",
    backgroundArgb = 0xFF06110D.toInt(),
    foregroundArgb = 0xFF10B981.toInt(),
    category = AppIconCategory.STARTER_PRESETS,
  ),
  OCEAN_DEEP(
    storageKey = "ocean_deep",
    displayLabel = "Ocean Deep",
    aliasSimpleName = "LauncherOceanDeep",
    backgroundArgb = 0xFF051018.toInt(),
    foregroundArgb = 0xFF06B6D4.toInt(),
    category = AppIconCategory.STARTER_PRESETS,
  ),
  CRIMSON_GOLD(
    storageKey = "crimson_gold",
    displayLabel = "Crimson Gold",
    aliasSimpleName = "LauncherCrimsonGold",
    backgroundArgb = 0xFF240910.toInt(),
    foregroundArgb = 0xFFF59E0B.toInt(),
    category = AppIconCategory.STARTER_PRESETS,
  ),
  SOLAR_FLARE(
    storageKey = "solar_flare",
    displayLabel = "Solar Flare",
    aliasSimpleName = "LauncherSolarFlare",
    backgroundArgb = 0xFF120B06.toInt(),
    foregroundArgb = 0xFFF97316.toInt(),
    category = AppIconCategory.STARTER_PRESETS,
  ),
  SAKURA_LIGHT(
    storageKey = "sakura_light",
    displayLabel = "Sakura Light",
    aliasSimpleName = "LauncherSakuraLight",
    backgroundArgb = 0xFFFFF5F8.toInt(),
    foregroundArgb = 0xFFDB2777.toInt(),
    category = AppIconCategory.STARTER_PRESETS,
  ),
  MATCHA_CREAM(
    storageKey = "matcha_cream",
    displayLabel = "Matcha Cream",
    aliasSimpleName = "LauncherMatchaCream",
    backgroundArgb = 0xFFF4F6EE.toInt(),
    foregroundArgb = 0xFF3F7D4C.toInt(),
    category = AppIconCategory.STARTER_PRESETS,
  ),
  ARCTIC_FROST(
    storageKey = "arctic_frost",
    displayLabel = "Arctic Frost",
    aliasSimpleName = "LauncherArcticFrost",
    backgroundArgb = 0xFFF0F7FC.toInt(),
    foregroundArgb = 0xFF0284C7.toInt(),
    category = AppIconCategory.STARTER_PRESETS,
  ),

  // 2 High-Contrast Monochrome Classics
  BLACK_WHITE(
    storageKey = "black_white",
    displayLabel = "Black & White",
    aliasSimpleName = "LauncherBlackWhite",
    backgroundArgb = 0xFF000000.toInt(),
    foregroundArgb = 0xFFFFFFFF.toInt(),
    category = AppIconCategory.MONOCHROME,
  ),
  WHITE_BLACK(
    storageKey = "white_black",
    displayLabel = "White & Black",
    aliasSimpleName = "LauncherWhiteBlack",
    backgroundArgb = 0xFFFFFFFF.toInt(),
    foregroundArgb = 0xFF0A0E17.toInt(),
    category = AppIconCategory.MONOCHROME,
  ),

  // 6 Extra Common Color Swatch Combos
  ROYAL_INDIGO(
    storageKey = "royal_indigo",
    displayLabel = "Royal Indigo",
    aliasSimpleName = "LauncherRoyalIndigo",
    backgroundArgb = 0xFF0C0E1D.toInt(),
    foregroundArgb = 0xFF6366F1.toInt(),
    category = AppIconCategory.EXTRA_COLORS,
  ),
  HOT_PINK(
    storageKey = "hot_pink",
    displayLabel = "Hot Pink",
    aliasSimpleName = "LauncherHotPink",
    backgroundArgb = 0xFF160912.toInt(),
    foregroundArgb = 0xFFEC4899.toInt(),
    category = AppIconCategory.EXTRA_COLORS,
  ),
  MINT_GLOW(
    storageKey = "mint_glow",
    displayLabel = "Mint Glow",
    aliasSimpleName = "LauncherMintGlow",
    backgroundArgb = 0xFF071612.toInt(),
    foregroundArgb = 0xFF2CE59B.toInt(),
    category = AppIconCategory.EXTRA_COLORS,
  ),
  SUNBURST_LIME(
    storageKey = "sunburst_lime",
    displayLabel = "Sunburst Lime",
    aliasSimpleName = "LauncherSunburstLime",
    backgroundArgb = 0xFF0E1407.toInt(),
    foregroundArgb = 0xFF84CC16.toInt(),
    category = AppIconCategory.EXTRA_COLORS,
  ),
  CORAL_FLAME(
    storageKey = "coral_flame",
    displayLabel = "Coral Flame",
    aliasSimpleName = "LauncherCoralFlame",
    backgroundArgb = 0xFF180B08.toInt(),
    foregroundArgb = 0xFFFF5A36.toInt(),
    category = AppIconCategory.EXTRA_COLORS,
  ),
  WARM_PARCHMENT(
    storageKey = "warm_parchment",
    displayLabel = "Parchment",
    aliasSimpleName = "LauncherWarmParchment",
    backgroundArgb = 0xFFFEF9EE.toInt(),
    foregroundArgb = 0xFFD97706.toInt(),
    category = AppIconCategory.EXTRA_COLORS,
  );

  val fullAliasClassName: String
    get() = "com.example.$aliasSimpleName"

  companion object {
    fun fromStorageKey(key: String?): AppIconPreset? {
      if (key.isNullOrBlank()) return null
      return entries.firstOrNull { it.storageKey == key }
    }

    /**
     * Resolves the automatic theme-matched bundled icon preset ignoring any explicit user override.
     */
    fun resolveThemeAutoPreset(
      appTheme: AppThemeOption,
      followSystemTheme: Boolean,
      systemInDarkTheme: Boolean,
      customPalette: CustomThemePalette,
    ): AppIconPreset {
      if (followSystemTheme) {
        return if (systemInDarkTheme) DARK else LIGHT
      }
      return when (appTheme) {
        AppThemeOption.DEFAULT -> DEFAULT
        AppThemeOption.LIGHT -> LIGHT
        AppThemeOption.DARK -> DARK
        AppThemeOption.WARM_BEDTIME -> WARM
        AppThemeOption.RED_BLACK -> SITH
        AppThemeOption.CUSTOM -> findNearestForPalette(customPalette)
      }
    }

    /**
     * Resolves which bundled launcher icon should be active given the user's Custom Icons toggle,
     * optional explicit icon override, active theme, and system dark mode state.
     *
     * When [themedIconEnabled] (Custom Icons) is true, an explicit [customAppIconKey] applies across
     * all themes including Follow System. When `null`, it automatically matches the active theme.
     */
    fun resolveActivePreset(
      themedIconEnabled: Boolean,
      appTheme: AppThemeOption,
      followSystemTheme: Boolean,
      systemInDarkTheme: Boolean,
      customPalette: CustomThemePalette,
      customAppIconKey: String?,
    ): AppIconPreset {
      if (!themedIconEnabled) return DEFAULT
      fromStorageKey(customAppIconKey)?.let { return it }
      return resolveThemeAutoPreset(
        appTheme = appTheme,
        followSystemTheme = followSystemTheme,
        systemInDarkTheme = systemInDarkTheme,
        customPalette = customPalette,
      )
    }

    /**
     * Picks the closest bundled icon for a user's arbitrary [CustomThemePalette], matching exact
     * starter presets first and otherwise weighting background light/dark polarity + primary color
     * perceptual RGB distance.
     */
    fun findNearestForPalette(palette: CustomThemePalette): AppIconPreset {
      val clean = palette.sanitized()
      // Exact starter preset matches first (notably Crimson Gold whose icon uses crimson bg + gold lock)
      val starterMatches =
        listOf(
          "Cyber Violet" to CYBER_VIOLET,
          "Emerald Night" to EMERALD_NIGHT,
          "Ocean Deep" to OCEAN_DEEP,
          "Crimson Gold" to CRIMSON_GOLD,
          "Solar Flare" to SOLAR_FLARE,
          "Sakura Light" to SAKURA_LIGHT,
          "Matcha Cream" to MATCHA_CREAM,
          "Arctic Frost" to ARCTIC_FROST,
        )
      CustomThemePalette.STARTER_PRESETS.forEach { preset ->
        val p = preset.palette.sanitized()
        if (p.primaryArgb == clean.primaryArgb && p.backgroundArgb == clean.backgroundArgb) {
          starterMatches.firstOrNull { it.first == preset.name }?.let { return it.second }
        }
      }

      val paletteIsDark = clean.isDark
      val (_, primarySat, _) = CustomThemePalette.argbToHsv(clean.primaryArgb)
      val isLowSatPrimary = primarySat < 0.14f
      if (isLowSatPrimary) {
        return if (paletteIsDark) BLACK_WHITE else WHITE_BLACK
      }

      return entries.minByOrNull { candidate ->
        val candIsDark =
          CustomThemePalette.relativeLuminance(candidate.backgroundArgb) <
            CustomThemePalette.DARK_LUMINANCE_THRESHOLD
        val polarityPenalty = if (candIsDark == paletteIsDark) 0.0 else 420_000.0
        val fgDist = weightedRgbDistanceSq(clean.primaryArgb, candidate.foregroundArgb) * 2.2
        val bgDist = weightedRgbDistanceSq(clean.backgroundArgb, candidate.backgroundArgb) * 1.0
        val lumPenalty =
          abs(
            CustomThemePalette.relativeLuminance(clean.backgroundArgb) -
              CustomThemePalette.relativeLuminance(candidate.backgroundArgb)
          ) * 60_000.0
        polarityPenalty + fgDist + bgDist + lumPenalty
      } ?: DEFAULT
    }

    private fun weightedRgbDistanceSq(argbA: Int, argbB: Int): Double {
      val r1 = (argbA shr 16) and 0xFF
      val g1 = (argbA shr 8) and 0xFF
      val b1 = argbA and 0xFF
      val r2 = (argbB shr 16) and 0xFF
      val g2 = (argbB shr 8) and 0xFF
      val b2 = argbB and 0xFF
      val rMean = (r1 + r2) / 2.0
      val dr = (r1 - r2).toDouble()
      val dg = (g1 - g2).toDouble()
      val db = (b1 - b2).toDouble()
      return (2.0 + rMean / 256.0) * dr * dr +
        4.0 * dg * dg +
        (2.0 + (255.0 - rMean) / 256.0) * db * db
    }
  }
}

/**
 * Safely switches the active home screen launcher `<activity-alias>` via [PackageManager].
 * Always enables the target alias BEFORE disabling the previously active aliases so the app
 * never momentarily lacks a valid launcher entry point.
 */
object AppIconManager {

  /**
   * Ensures [target] is the only enabled launcher alias. Returns `true` if a change was applied,
   * or `false` if [target] was already the sole active alias (or if switching is unavailable).
   */
  fun applyLauncherIcon(context: Context, target: AppIconPreset): Boolean {
    val pm = context.packageManager
    val pkg = context.packageName
    val targetComponent = ComponentName(pkg, target.fullAliasClassName)

    var anyChanged = false
    val currentTargetState =
      runCatching { pm.getComponentEnabledSetting(targetComponent) }.getOrNull() ?: return false
    val isTargetAlreadyEnabled =
      currentTargetState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
        (target == AppIconPreset.DEFAULT &&
          currentTargetState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)

    // 1. Enable the new alias first so a launcher entry always exists.
    if (!isTargetAlreadyEnabled) {
      val enabledOk =
        runCatching {
          pm.setComponentEnabledSetting(
            targetComponent,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
          )
        }.isSuccess
      if (!enabledOk) return false
      anyChanged = true
    }

    // 2. Disable all other aliases that are currently enabled (or default-enabled).
    for (preset in AppIconPreset.entries) {
      if (preset == target) continue
      val comp = ComponentName(pkg, preset.fullAliasClassName)
      val state = runCatching { pm.getComponentEnabledSetting(comp) }.getOrNull() ?: continue
      val needsDisable =
        state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
          (preset == AppIconPreset.DEFAULT &&
            state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
      if (needsDisable) {
        runCatching {
          pm.setComponentEnabledSetting(
            comp,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
          )
        }
        anyChanged = true
      }
    }
    return anyChanged
  }

  /** Returns true when the device configuration is currently using night/dark UI mode. */
  fun isSystemInDarkMode(context: Context): Boolean {
    val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    return nightMask == Configuration.UI_MODE_NIGHT_YES
  }

  /**
   * Returns the [AppIconPreset] currently enabled in [PackageManager], preferring any explicitly
   * enabled alias and falling back to [AppIconPreset.DEFAULT] on fresh installs.
   */
  fun getCurrentlyActivePreset(context: Context): AppIconPreset {
    val pm = context.packageManager
    val pkg = context.packageName
    for (preset in AppIconPreset.entries) {
      val comp = ComponentName(pkg, preset.fullAliasClassName)
      val state = runCatching { pm.getComponentEnabledSetting(comp) }.getOrNull() ?: continue
      if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
        return preset
      }
    }
    return AppIconPreset.DEFAULT
  }

  /**
   * Returns `true` if switching to [target] would actually modify any `<activity-alias>` enabled
   * state in [PackageManager], or `false` if [target] is already the sole active launcher icon.
   */
  fun needsLauncherIconUpdate(context: Context, target: AppIconPreset): Boolean {
    val pm = context.packageManager
    val pkg = context.packageName
    val targetComponent = ComponentName(pkg, target.fullAliasClassName)
    val currentTargetState =
      runCatching { pm.getComponentEnabledSetting(targetComponent) }.getOrNull() ?: return false
    val isTargetEnabled =
      currentTargetState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
        (target == AppIconPreset.DEFAULT &&
          currentTargetState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
    if (!isTargetEnabled) return true

    for (preset in AppIconPreset.entries) {
      if (preset == target) continue
      val comp = ComponentName(pkg, preset.fullAliasClassName)
      val state = runCatching { pm.getComponentEnabledSetting(comp) }.getOrNull() ?: continue
      val isOtherEnabled =
        state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
          (preset == AppIconPreset.DEFAULT &&
            state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
      if (isOtherEnabled) return true
    }
    return false
  }

  const val EXTRA_RETURN_COSMETICS_SCROLL_TO = "com.example.EXTRA_RETURN_COSMETICS_SCROLL_TO"
  const val DEFAULT_RETURN_COSMETICS_SCROLL_TO = "themed_app_icon"
  const val RETURN_MARKER_TTL_MILLIS = 15_000L
  private const val RETURN_PREFS_NAME = "allagi_icon_restart_return"
  private const val KEY_PENDING_SCROLL_TO = "pending_cosmetics_scroll_to"
  private const val KEY_PENDING_AT_MILLIS = "pending_at_millis"

  /**
   * Stores a short-lived one-shot return target synchronously before restarting the app so rare
   * OEM process resets during `<activity-alias>` swaps still land back in Cosmetics.
   */
  fun savePendingCosmeticsReturn(
    context: Context,
    scrollTo: String,
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    if (scrollTo.isBlank()) return
    runCatching {
      context.applicationContext
        .getSharedPreferences(RETURN_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_PENDING_SCROLL_TO, scrollTo)
        .putLong(KEY_PENDING_AT_MILLIS, nowMillis)
        .commit()
    }
  }

  /**
   * Consumes and clears any pending Cosmetics return target from either [intent] or the one-shot
   * short-TTL preference marker. Returns `null` on normal launches or expired markers.
   */
  fun consumePendingCosmeticsReturn(
    context: Context,
    intent: Intent?,
    nowMillis: Long = System.currentTimeMillis(),
  ): String? {
    val fromIntent =
      intent
        ?.getStringExtra(EXTRA_RETURN_COSMETICS_SCROLL_TO)
        ?.takeIf { it.isNotBlank() }
    if (intent?.hasExtra(EXTRA_RETURN_COSMETICS_SCROLL_TO) == true) {
      intent.removeExtra(EXTRA_RETURN_COSMETICS_SCROLL_TO)
    }

    val prefs =
      runCatching {
        context.applicationContext.getSharedPreferences(RETURN_PREFS_NAME, Context.MODE_PRIVATE)
      }.getOrNull()
    val storedScrollTo = prefs?.getString(KEY_PENDING_SCROLL_TO, null)?.takeIf { it.isNotBlank() }
    val storedAt = prefs?.getLong(KEY_PENDING_AT_MILLIS, -1L) ?: -1L
    if (storedScrollTo != null || storedAt >= 0L) {
      runCatching {
        prefs?.edit()?.remove(KEY_PENDING_SCROLL_TO)?.remove(KEY_PENDING_AT_MILLIS)?.commit()
      }
    }

    if (fromIntent != null) return fromIntent
    if (storedScrollTo != null && storedAt >= 0L) {
      val age = nowMillis - storedAt
      if (age in 0L..RETURN_MARKER_TTL_MILLIS) {
        return storedScrollTo
      }
    }
    return null
  }

  /**
   * Applies [target] and immediately relaunches the task onto the newly enabled alias while
   * [activity] is still foreground (complying with Android background activity launch rules).
   * When [returnCosmeticsScrollTo] is non-null, re-opens directly to Cosmetics with that section
   * expanded and highlighted.
   */
  fun applyLauncherIconAndRestart(
    activity: Activity,
    target: AppIconPreset,
    returnCosmeticsScrollTo: String? = DEFAULT_RETURN_COSMETICS_SCROLL_TO,
  ) {
    val appContext = activity.applicationContext
    val pkg = appContext.packageName
    if (!returnCosmeticsScrollTo.isNullOrBlank()) {
      savePendingCosmeticsReturn(appContext, returnCosmeticsScrollTo)
    }
    applyLauncherIcon(appContext, target)

    val aliasIntent = Intent.makeRestartActivityTask(ComponentName(pkg, target.fullAliasClassName))
    val canResolveAlias =
      runCatching { appContext.packageManager.resolveActivity(aliasIntent, 0) != null }
        .getOrDefault(false)
    val restartIntent =
      (if (canResolveAlias) {
          aliasIntent
        } else {
          Intent(appContext, activity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
          }
        })
        .apply {
          if (!returnCosmeticsScrollTo.isNullOrBlank()) {
            putExtra(EXTRA_RETURN_COSMETICS_SCROLL_TO, returnCosmeticsScrollTo)
          }
        }
    runCatching { activity.startActivity(restartIntent) }
    activity.finishAffinity()
  }

  /** Convenience helper combining preset resolution and [applyLauncherIcon]. */
  fun syncLauncherIcon(
    context: Context,
    themedIconEnabled: Boolean,
    appTheme: AppThemeOption,
    followSystemTheme: Boolean,
    systemInDarkTheme: Boolean,
    customPalette: CustomThemePalette,
    customAppIconKey: String?,
  ): Boolean {
    val target =
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = themedIconEnabled,
        appTheme = appTheme,
        followSystemTheme = followSystemTheme,
        systemInDarkTheme = systemInDarkTheme,
        customPalette = customPalette,
        customAppIconKey = customAppIconKey,
      )
    return applyLauncherIcon(context, target)
  }
}

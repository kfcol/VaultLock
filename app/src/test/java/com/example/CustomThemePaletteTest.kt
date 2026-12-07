package com.example

import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import com.example.data.VaultLockPreferences
import com.example.domain.AppIconManager
import com.example.domain.AppIconPreset
import com.example.domain.AppThemeOption
import com.example.domain.BackupManager
import com.example.domain.CustomThemePalette
import com.example.domain.VaultLockBackupData
import com.example.ui.theme.buildCustomColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomThemePaletteTest {

  @Test
  fun appThemeOptionResolvesRedBlackAndCustomKeys() {
    assertEquals(AppThemeOption.RED_BLACK, AppThemeOption.fromStorageKey("red_black"))
    assertEquals(AppThemeOption.CUSTOM, AppThemeOption.fromStorageKey("custom"))
    assertEquals(AppThemeOption.DEFAULT, AppThemeOption.fromStorageKey("nonexistent"))
  }

  @Test
  fun paletteSerializationSanitizesAlphaAndRoundTrips() {
    val raw =
      CustomThemePalette(
        primaryArgb = 0x12E61938,
        secondaryArgb = 0x002CE59B,
        tertiaryArgb = 0x80FFB020.toInt(),
        backgroundArgb = 0x00060506,
        surfaceArgb = 0x55170F12,
      )
    val encoded = raw.toStorageString()
    assertEquals("#E61938,#2CE59B,#FFB020,#060506,#170F12", encoded)

    val decoded = CustomThemePalette.fromStorageString(encoded)
    assertEquals(0xFFE61938.toInt(), decoded.primaryArgb)
    assertEquals(0xFF2CE59B.toInt(), decoded.secondaryArgb)
    assertEquals(0xFFFFB020.toInt(), decoded.tertiaryArgb)
    assertEquals(0xFF060506.toInt(), decoded.backgroundArgb)
    assertEquals(0xFF170F12.toInt(), decoded.surfaceArgb)
  }

  @Test
  fun parseHexRgbSupportsShortFullAndArgbFormats() {
    assertEquals(0xFFFF00AA.toInt(), CustomThemePalette.parseHexRgb("#f0a"))
    assertEquals(0xFF112233.toInt(), CustomThemePalette.parseHexRgb("112233"))
    assertEquals(0xFF112233.toInt(), CustomThemePalette.parseHexRgb("#112233"))
    assertEquals(0xFF445566.toInt(), CustomThemePalette.parseHexRgb("#80445566"))
    assertNull(CustomThemePalette.parseHexRgb("#12"))
    assertNull(CustomThemePalette.parseHexRgb("#ZZZZZZ"))
    assertNull(CustomThemePalette.parseHexRgb(""))
  }

  @Test
  fun hsvRoundTripMatchesOriginalRgb() {
    val samples =
      listOf(
        0xFFE61938.toInt(),
        0xFF8B5CF6.toInt(),
        0xFF2CE59B.toInt(),
        0xFFF59E0B.toInt(),
        0xFF000000.toInt(),
        0xFFFFFFFF.toInt(),
      )
    samples.forEach { argb ->
      val (h, s, v) = CustomThemePalette.argbToHsv(argb)
      val roundTripped = CustomThemePalette.hsvToArgb(h, s, v)
      assertEquals("Mismatch for ${CustomThemePalette.formatHexRgb(argb)}", argb, roundTripped)
    }
  }

  @Test
  fun customColorSchemeMaintainsReadableTextContrastForDarkAndLightPalettes() {
    val darkPalette =
      CustomThemePalette(
        primaryArgb = 0xFFE61938.toInt(),
        secondaryArgb = 0xFF2CE59B.toInt(),
        tertiaryArgb = 0xFFF59E0B.toInt(),
        backgroundArgb = 0xFF060506.toInt(),
        surfaceArgb = 0xFF150E11.toInt(),
      )
    assertTrue(darkPalette.isDark)
    val darkScheme = buildCustomColorScheme(darkPalette)
    assertTrue(
      CustomThemePalette.contrastRatio(darkScheme.background.toArgb(), darkScheme.onBackground.toArgb()) >= 4.5
    )
    assertTrue(
      CustomThemePalette.contrastRatio(darkScheme.surface.toArgb(), darkScheme.onSurface.toArgb()) >= 4.5
    )
    assertTrue(
      CustomThemePalette.contrastRatio(darkScheme.primary.toArgb(), darkScheme.onPrimary.toArgb()) >= 4.5
    )
    assertTrue(
      CustomThemePalette.contrastRatio(
        darkScheme.primaryContainer.toArgb(),
        darkScheme.onPrimaryContainer.toArgb(),
      ) >= 4.5
    )

    val lightPalette =
      CustomThemePalette(
        primaryArgb = 0xFF0284C7.toInt(),
        secondaryArgb = 0xFF10B981.toInt(),
        tertiaryArgb = 0xFFD97706.toInt(),
        backgroundArgb = 0xFFFFF5F8.toInt(),
        surfaceArgb = 0xFFFFFFFF.toInt(),
      )
    assertFalse(lightPalette.isDark)
    val lightScheme = buildCustomColorScheme(lightPalette)
    assertTrue(
      CustomThemePalette.contrastRatio(lightScheme.background.toArgb(), lightScheme.onBackground.toArgb()) >= 4.5
    )
    assertTrue(
      CustomThemePalette.contrastRatio(lightScheme.surface.toArgb(), lightScheme.onSurface.toArgb()) >= 4.5
    )
    assertTrue(
      CustomThemePalette.contrastRatio(
        lightScheme.primaryContainer.toArgb(),
        lightScheme.onPrimaryContainer.toArgb(),
      ) >= 4.5
    )
  }

  @Test
  fun backupManagerRoundTripsCustomThemePalette() {
    val customPalette =
      CustomThemePalette(
        primaryArgb = 0xFF06B6D4.toInt(),
        secondaryArgb = 0xFFF472B6.toInt(),
        tertiaryArgb = 0xFFFACC15.toInt(),
        backgroundArgb = 0xFF051018.toInt(),
        surfaceArgb = 0xFF0D1D2B.toInt(),
      )
    val backup =
      VaultLockBackupData(
        exportedAtMillis = 1_700_000_000_000L,
        preferences =
          VaultLockPreferences(
            appTheme = AppThemeOption.CUSTOM,
            followSystemTheme = false,
            customThemePalette = customPalette,
          ),
        appLists = emptyList(),
        schedules = emptyList(),
        allowedApps = emptyList(),
        drawerFolders = emptyList(),
        drawerAppConfigs = emptyList(),
        lockDayStats = emptyList(),
      )

    val json = BackupManager.serializeToJson(backup)
    val parsed = BackupManager.parseFromJson(json).getOrNull()
    assertNotNull(parsed)
    assertEquals(AppThemeOption.CUSTOM, parsed!!.preferences.appTheme)
    assertFalse(parsed.preferences.followSystemTheme)
    assertEquals(customPalette, parsed.preferences.customThemePalette)
  }

  @Test
  fun renamedThemesExposeWarmAndSithLabelsWhileKeepingStorageKeys() {
    assertEquals("Warm", AppThemeOption.WARM_BEDTIME.displayLabel)
    assertEquals("warm_bedtime", AppThemeOption.WARM_BEDTIME.storageKey)
    assertEquals(AppThemeOption.WARM_BEDTIME, AppThemeOption.fromStorageKey("warm_bedtime"))

    assertEquals("Sith", AppThemeOption.RED_BLACK.displayLabel)
    assertEquals("red_black", AppThemeOption.RED_BLACK.storageKey)
    assertEquals(AppThemeOption.RED_BLACK, AppThemeOption.fromStorageKey("red_black"))

    assertEquals(6, AppThemeOption.entries.size)
    assertEquals(AppThemeOption.DARK, AppThemeOption.fromStorageKey("amoled"))
  }

  @Test
  fun appIconPresetHas22UniqueEntriesAndResolvesCorrectly() {
    assertEquals(22, AppIconPreset.entries.size)
    assertEquals(22, AppIconPreset.entries.map { it.storageKey }.toSet().size)
    assertEquals(22, AppIconPreset.entries.map { it.aliasSimpleName }.toSet().size)

    // When toggle is OFF, always returns DEFAULT regardless of theme
    assertEquals(
      AppIconPreset.DEFAULT,
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = false,
        appTheme = AppThemeOption.RED_BLACK,
        followSystemTheme = false,
        systemInDarkTheme = true,
        customPalette = CustomThemePalette.DEFAULT,
        customAppIconKey = "sith",
      ),
    )

    // Follow-system maps to DARK / LIGHT
    assertEquals(
      AppIconPreset.DARK,
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = true,
        appTheme = AppThemeOption.WARM_BEDTIME,
        followSystemTheme = true,
        systemInDarkTheme = true,
        customPalette = CustomThemePalette.DEFAULT,
        customAppIconKey = null,
      ),
    )
    assertEquals(
      AppIconPreset.LIGHT,
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = true,
        appTheme = AppThemeOption.RED_BLACK,
        followSystemTheme = true,
        systemInDarkTheme = false,
        customPalette = CustomThemePalette.DEFAULT,
        customAppIconKey = null,
      ),
    )

    // Built-in themes map to matching icons
    assertEquals(
      AppIconPreset.WARM,
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = true,
        appTheme = AppThemeOption.WARM_BEDTIME,
        followSystemTheme = false,
        systemInDarkTheme = false,
        customPalette = CustomThemePalette.DEFAULT,
        customAppIconKey = null,
      ),
    )
    assertEquals(
      AppIconPreset.SITH,
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = true,
        appTheme = AppThemeOption.RED_BLACK,
        followSystemTheme = false,
        systemInDarkTheme = true,
        customPalette = CustomThemePalette.DEFAULT,
        customAppIconKey = null,
      ),
    )

    // Explicit custom icon overrides auto-match
    assertEquals(
      AppIconPreset.WHITE_BLACK,
      AppIconPreset.resolveActivePreset(
        themedIconEnabled = true,
        appTheme = AppThemeOption.CUSTOM,
        followSystemTheme = false,
        systemInDarkTheme = true,
        customPalette = CustomThemePalette.DEFAULT,
        customAppIconKey = "white_black",
      ),
    )

    // Low-saturation monochrome custom palettes match BLACK_WHITE / WHITE_BLACK
    val darkMono =
      CustomThemePalette(
        primaryArgb = 0xFFE5E7EB.toInt(),
        secondaryArgb = 0xFF9CA3AF.toInt(),
        tertiaryArgb = 0xFFD1D5DB.toInt(),
        backgroundArgb = 0xFF000000.toInt(),
        surfaceArgb = 0xFF111111.toInt(),
      )
    assertEquals(AppIconPreset.BLACK_WHITE, AppIconPreset.findNearestForPalette(darkMono))

    val lightMono =
      CustomThemePalette(
        primaryArgb = 0xFF1F2937.toInt(),
        secondaryArgb = 0xFF4B5563.toInt(),
        tertiaryArgb = 0xFF6B7280.toInt(),
        backgroundArgb = 0xFFFFFFFF.toInt(),
        surfaceArgb = 0xFFF3F4F6.toInt(),
      )
    assertEquals(AppIconPreset.WHITE_BLACK, AppIconPreset.findNearestForPalette(lightMono))

    // Exact starter preset match (Crimson Gold)
    val crimsonGold = CustomThemePalette.STARTER_PRESETS.first { it.name == "Crimson Gold" }.palette
    assertEquals(AppIconPreset.CRIMSON_GOLD, AppIconPreset.findNearestForPalette(crimsonGold))
  }

  @Test
  fun appIconManagerDetectsPendingUpdatesAndAppliesIdempotently() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    // Fresh install starts on DEFAULT with no update needed for DEFAULT
    assertEquals(AppIconPreset.DEFAULT, AppIconManager.getCurrentlyActivePreset(context))
    assertFalse(AppIconManager.needsLauncherIconUpdate(context, AppIconPreset.DEFAULT))
    assertTrue(AppIconManager.needsLauncherIconUpdate(context, AppIconPreset.SITH))

    // Applying SITH updates active preset and clears pending update flag
    assertTrue(AppIconManager.applyLauncherIcon(context, AppIconPreset.SITH))
    assertEquals(AppIconPreset.SITH, AppIconManager.getCurrentlyActivePreset(context))
    assertFalse(AppIconManager.needsLauncherIconUpdate(context, AppIconPreset.SITH))
    assertFalse(AppIconManager.applyLauncherIcon(context, AppIconPreset.SITH))

    // Switching back to DEFAULT marks DEFAULT as pending until applied
    assertTrue(AppIconManager.needsLauncherIconUpdate(context, AppIconPreset.DEFAULT))
    assertTrue(AppIconManager.applyLauncherIcon(context, AppIconPreset.DEFAULT))
    assertEquals(AppIconPreset.DEFAULT, AppIconManager.getCurrentlyActivePreset(context))
    assertFalse(AppIconManager.needsLauncherIconUpdate(context, AppIconPreset.DEFAULT))
  }
}

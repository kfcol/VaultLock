package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.domain.AppThemeOption
import com.example.domain.CustomThemePalette

private val OriginalDarkColorScheme =
  darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = ElectricBlueContainer,
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = MintAllowed,
    onSecondary = Color(0xFF042217),
    secondaryContainer = MintAllowedContainer,
    onSecondaryContainer = Color(0xFFA7F7D5),
    tertiary = LockAmber,
    onTertiary = Color(0xFF281A00),
    tertiaryContainer = LockAmberContainer,
    onTertiaryContainer = Color(0xFFFFE0A6),
    error = LockCrimson,
    onError = Color.White,
    errorContainer = LockCrimsonContainer,
    onErrorContainer = Color(0xFFFFD5CC),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF222B3D),
  )

private val OriginalLightColorScheme =
  lightColorScheme(
    primary = ElectricBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = MintAllowedDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = SlateLightBg,
    onBackground = TextPrimaryLight,
    surface = SlateLightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SlateLightSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = SlateLightSurface,
    surfaceContainer = SlateLightSurfaceHigh,
    surfaceContainerHigh = Color(0xFFDCE5F4),
    outline = SlateLightOutline,
    outlineVariant = Color(0xFFE2E8F0),
  )

private val ClassicLightColorScheme =
  lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = MintAllowedDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = ClassicLightBg,
    onBackground = TextPrimaryLight,
    surface = ClassicLightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = ClassicLightSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = ClassicLightSurface,
    surfaceContainer = ClassicLightSurfaceHigh,
    surfaceContainerHigh = ClassicLightSurfaceHighest,
    outline = ClassicLightOutline,
    outlineVariant = Color(0xFFE5E7EB),
  )

private val ClassicDarkColorScheme =
  darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF071A36),
    primaryContainer = Color(0xFF1A2942),
    onPrimaryContainer = Color(0xFFD6E8FF),
    secondary = MintAllowed,
    onSecondary = Color(0xFF042217),
    secondaryContainer = Color(0xFF0D3025),
    onSecondaryContainer = Color(0xFFA7F7D5),
    tertiary = LockAmber,
    onTertiary = Color(0xFF281A00),
    tertiaryContainer = Color(0xFF36260A),
    onTertiaryContainer = Color(0xFFFFE0A6),
    error = LockCrimson,
    onError = Color.White,
    errorContainer = Color(0xFF3C1611),
    onErrorContainer = Color(0xFFFFD5CC),
    background = ClassicDarkBg,
    onBackground = TextPrimaryDark,
    surface = ClassicDarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ClassicDarkSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = ClassicDarkSurface,
    surfaceContainer = ClassicDarkSurfaceHigh,
    surfaceContainerHigh = ClassicDarkSurfaceHighest,
    outline = ClassicDarkOutline,
    outlineVariant = Color(0xFF242834),
  )

private val WarmBedtimeColorScheme =
  darkColorScheme(
    primary = WarmBedtimeAmber,
    onPrimary = Color(0xFF291800),
    primaryContainer = Color(0xFF462B0A),
    onPrimaryContainer = Color(0xFFFFDFAA),
    secondary = Color(0xFFE6B17A),
    onSecondary = Color(0xFF2B1907),
    secondaryContainer = Color(0xFF3B2614),
    onSecondaryContainer = Color(0xFFFADBB8),
    tertiary = Color(0xFFFB923C),
    onTertiary = Color(0xFF2B1300),
    tertiaryContainer = Color(0xFF4A2208),
    onTertiaryContainer = Color(0xFFFFDBC2),
    error = Color(0xFFF87171),
    onError = Color(0xFF350808),
    errorContainer = Color(0xFF471614),
    onErrorContainer = Color(0xFFFFDAD6),
    background = WarmBedtimeBg,
    onBackground = WarmBedtimeTextPrimary,
    surface = WarmBedtimeSurface,
    onSurface = WarmBedtimeTextPrimary,
    surfaceVariant = WarmBedtimeSurfaceHigh,
    onSurfaceVariant = WarmBedtimeTextSecondary,
    surfaceContainerLow = WarmBedtimeSurface,
    surfaceContainer = WarmBedtimeSurfaceHigh,
    surfaceContainerHigh = WarmBedtimeSurfaceHighest,
    outline = WarmBedtimeOutline,
    outlineVariant = Color(0xFF382A1F),
  )

private val AmoledColorScheme =
  darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF102244),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = MintAllowed,
    onSecondary = Color(0xFF042217),
    secondaryContainer = Color(0xFF092A1F),
    onSecondaryContainer = Color(0xFFA7F7D5),
    tertiary = LockAmber,
    onTertiary = Color(0xFF281A00),
    tertiaryContainer = Color(0xFF332308),
    onTertiaryContainer = Color(0xFFFFE0A6),
    error = LockCrimson,
    onError = Color.White,
    errorContainer = Color(0xFF38120D),
    onErrorContainer = Color(0xFFFFD5CC),
    background = AmoledBg,
    onBackground = TextPrimaryDark,
    surface = AmoledSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = AmoledSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = AmoledBg,
    surfaceContainer = AmoledSurface,
    surfaceContainerHigh = AmoledSurfaceHigh,
    outline = AmoledOutline,
    outlineVariant = Color(0xFF1B2230),
  )

private val RedBlackColorScheme =
  darkColorScheme(
    primary = RedBlackCrimson,
    onPrimary = Color.White,
    primaryContainer = RedBlackCrimsonContainer,
    onPrimaryContainer = Color(0xFFFFD6DC),
    secondary = RedBlackRose,
    onSecondary = Color(0xFF2B050B),
    secondaryContainer = RedBlackRoseContainer,
    onSecondaryContainer = Color(0xFFFFDCE0),
    tertiary = LockAmber,
    onTertiary = Color(0xFF281A00),
    tertiaryContainer = Color(0xFF3A2408),
    onTertiaryContainer = Color(0xFFFFE0A6),
    error = Color(0xFFFF4D4D),
    onError = Color(0xFF2E0404),
    errorContainer = Color(0xFF4A1014),
    onErrorContainer = Color(0xFFFFDAD8),
    background = RedBlackBg,
    onBackground = RedBlackTextPrimary,
    surface = RedBlackSurface,
    onSurface = RedBlackTextPrimary,
    surfaceVariant = RedBlackSurfaceHigh,
    onSurfaceVariant = RedBlackTextSecondary,
    surfaceContainerLow = RedBlackBg,
    surfaceContainer = RedBlackSurface,
    surfaceContainerHigh = RedBlackSurfaceHigh,
    surfaceContainerHighest = RedBlackSurfaceHighest,
    outline = RedBlackOutline,
    outlineVariant = RedBlackOutlineVariant,
  )

private fun bestOnColor(container: Color): Color {
  val light = Color.White
  val dark = Color(0xFF090D16)
  val argb = container.toArgb()
  val lightContrast = CustomThemePalette.contrastRatio(argb, light.toArgb())
  val darkContrast = CustomThemePalette.contrastRatio(argb, dark.toArgb())
  return if (lightContrast >= darkContrast) light else dark
}

private fun accessibleOnContainer(container: Color, accent: Color, isDark: Boolean): Color {
  val tinted =
    if (isDark) lerp(Color.White, accent, 0.20f)
    else lerp(Color(0xFF0B0F19), accent, 0.26f)
  return if (CustomThemePalette.contrastRatio(container.toArgb(), tinted.toArgb()) >= 4.5) {
    tinted
  } else {
    bestOnColor(container)
  }
}

fun buildCustomColorScheme(palette: CustomThemePalette): ColorScheme {
  val clean = palette.sanitized()
  val primary = Color(clean.primaryArgb)
  val secondary = Color(clean.secondaryArgb)
  val tertiary = Color(clean.tertiaryArgb)
  val background = Color(clean.backgroundArgb)
  val surface = Color(clean.surfaceArgb)
  val isDark = clean.isDark

  return if (isDark) {
    val onBg = bestOnColor(background)
    val onSurf = bestOnColor(surface)
    val surfaceLow = lerp(background, surface, 0.65f)
    val surfaceHigh = lerp(surface, Color.White, 0.08f)
    val surfaceHighest = lerp(surface, Color.White, 0.14f)
    val surfaceVar = lerp(surface, primary, 0.07f)
    val onSurfVar = lerp(surface, onSurf, 0.72f)
    val outline = lerp(lerp(surface, Color.White, 0.24f), primary, 0.14f)
    val outlineVar = lerp(surface, Color.White, 0.14f)
    val primaryContainer = lerp(surface, primary, 0.28f)
    val secondaryContainer = lerp(surface, secondary, 0.26f)
    val tertiaryContainer = lerp(surface, tertiary, 0.26f)

    darkColorScheme(
      primary = primary,
      onPrimary = bestOnColor(primary),
      primaryContainer = primaryContainer,
      onPrimaryContainer = accessibleOnContainer(primaryContainer, primary, isDark = true),
      secondary = secondary,
      onSecondary = bestOnColor(secondary),
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = accessibleOnContainer(secondaryContainer, secondary, isDark = true),
      tertiary = tertiary,
      onTertiary = bestOnColor(tertiary),
      tertiaryContainer = tertiaryContainer,
      onTertiaryContainer = accessibleOnContainer(tertiaryContainer, tertiary, isDark = true),
      error = LockCrimson,
      onError = Color.White,
      errorContainer = LockCrimsonContainer,
      onErrorContainer = Color(0xFFFFD5CC),
      background = background,
      onBackground = onBg,
      surface = surface,
      onSurface = onSurf,
      surfaceVariant = surfaceVar,
      onSurfaceVariant = onSurfVar,
      surfaceContainerLow = surfaceLow,
      surfaceContainer = surface,
      surfaceContainerHigh = surfaceHigh,
      surfaceContainerHighest = surfaceHighest,
      outline = outline,
      outlineVariant = outlineVar,
    )
  } else {
    val onBg = bestOnColor(background)
    val onSurf = bestOnColor(surface)
    val surfaceTooCloseToBg =
      CustomThemePalette.contrastRatio(surface.toArgb(), background.toArgb()) < 1.04
    val surfaceContainer =
      if (surfaceTooCloseToBg) lerp(surface, Color(0xFF0F172A), 0.045f)
      else surface
    val surfaceLow = lerp(background, surface, 0.55f)
    val surfaceHigh = lerp(surfaceContainer, Color(0xFF0F172A), 0.06f)
    val surfaceHighest = lerp(surfaceContainer, Color(0xFF0F172A), 0.11f)
    val surfaceVar = lerp(surfaceContainer, primary, 0.06f)
    val onSurfVar = lerp(surfaceContainer, onSurf, 0.70f)
    val outline = lerp(lerp(surfaceContainer, Color(0xFF0F172A), 0.24f), primary, 0.12f)
    val outlineVar = lerp(surfaceContainer, Color(0xFF0F172A), 0.12f)
    val primaryContainer = lerp(Color.White, primary, 0.20f)
    val secondaryContainer = lerp(Color.White, secondary, 0.20f)
    val tertiaryContainer = lerp(Color.White, tertiary, 0.20f)

    lightColorScheme(
      primary = primary,
      onPrimary = bestOnColor(primary),
      primaryContainer = primaryContainer,
      onPrimaryContainer = accessibleOnContainer(primaryContainer, primary, isDark = false),
      secondary = secondary,
      onSecondary = bestOnColor(secondary),
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = accessibleOnContainer(secondaryContainer, secondary, isDark = false),
      tertiary = tertiary,
      onTertiary = bestOnColor(tertiary),
      tertiaryContainer = tertiaryContainer,
      onTertiaryContainer = accessibleOnContainer(tertiaryContainer, tertiary, isDark = false),
      error = Color(0xFFDC2626),
      onError = Color.White,
      errorContainer = Color(0xFFFEE2E2),
      onErrorContainer = Color(0xFF7F1D1D),
      background = background,
      onBackground = onBg,
      surface = surface,
      onSurface = onSurf,
      surfaceVariant = surfaceVar,
      onSurfaceVariant = onSurfVar,
      surfaceContainerLow = surfaceLow,
      surfaceContainer = surfaceContainer,
      surfaceContainerHigh = surfaceHigh,
      surfaceContainerHighest = surfaceHighest,
      outline = outline,
      outlineVariant = outlineVar,
    )
  }
}

private val VaultLockShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun resolveIsDarkTheme(
  appTheme: AppThemeOption,
  followSystemTheme: Boolean,
  customThemePalette: CustomThemePalette = CustomThemePalette.DEFAULT,
): Boolean {
  val systemDark = isSystemInDarkTheme()
  if (followSystemTheme) return systemDark
  return when (appTheme) {
    AppThemeOption.DEFAULT -> true
    AppThemeOption.LIGHT -> false
    AppThemeOption.DARK -> true
    AppThemeOption.WARM_BEDTIME -> true
    AppThemeOption.AMOLED -> true
    AppThemeOption.RED_BLACK -> true
    AppThemeOption.CUSTOM -> customThemePalette.isDark
  }
}

@Composable
fun VaultLockTheme(
  appTheme: AppThemeOption = AppThemeOption.DEFAULT,
  followSystemTheme: Boolean = true,
  customThemePalette: CustomThemePalette = CustomThemePalette.DEFAULT,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val customScheme = remember(customThemePalette) { buildCustomColorScheme(customThemePalette) }
  val colorScheme =
    if (followSystemTheme) {
      if (systemDark) OriginalDarkColorScheme else OriginalLightColorScheme
    } else {
      when (appTheme) {
        AppThemeOption.DEFAULT -> OriginalDarkColorScheme
        AppThemeOption.LIGHT -> ClassicLightColorScheme
        AppThemeOption.DARK -> ClassicDarkColorScheme
        AppThemeOption.WARM_BEDTIME -> WarmBedtimeColorScheme
        AppThemeOption.AMOLED -> AmoledColorScheme
        AppThemeOption.RED_BLACK -> RedBlackColorScheme
        AppThemeOption.CUSTOM -> customScheme
      }
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = VaultLockTypography,
    shapes = VaultLockShapes,
    content = content,
  )
}

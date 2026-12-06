package com.example.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

enum class AppThemeOption(
  val storageKey: String,
  val displayLabel: String,
  val subtitle: String,
) {
  DEFAULT(
    storageKey = "default",
    displayLabel = "Default",
    subtitle = "Original",
  ),
  LIGHT(
    storageKey = "light",
    displayLabel = "Light",
    subtitle = "Daylight",
  ),
  DARK(
    storageKey = "dark",
    displayLabel = "Dark",
    subtitle = "Night",
  ),
  WARM_BEDTIME(
    storageKey = "warm_bedtime",
    displayLabel = "Warm Bedtime",
    subtitle = "Amber Night",
  ),
  AMOLED(
    storageKey = "amoled",
    displayLabel = "AMOLED",
    subtitle = "Pure Black",
  ),
  RED_BLACK(
    storageKey = "red_black",
    displayLabel = "Red & Black",
    subtitle = "Crimson Void",
  ),
  CUSTOM(
    storageKey = "custom",
    displayLabel = "Custom",
    subtitle = "Your Palette",
  );

  companion object {
    fun fromStorageKey(key: String?): AppThemeOption =
      entries.firstOrNull { it.storageKey == key } ?: DEFAULT
  }
}

data class CustomThemePreset(
  val name: String,
  val palette: CustomThemePalette,
)

/**
 * User-defined 5-slot opaque ARGB palette used when [AppThemeOption.CUSTOM] is active.
 * All remaining Material 3 tokens (containers, outlines, elevated surfaces, and accessible text)
 * are derived automatically from these five colors.
 */
data class CustomThemePalette(
  val primaryArgb: Int = DEFAULT_PRIMARY_ARGB,
  val secondaryArgb: Int = DEFAULT_SECONDARY_ARGB,
  val tertiaryArgb: Int = DEFAULT_TERTIARY_ARGB,
  val backgroundArgb: Int = DEFAULT_BACKGROUND_ARGB,
  val surfaceArgb: Int = DEFAULT_SURFACE_ARGB,
) {
  /** Ensures all 5 stored colors are fully opaque (0xFF alpha channel). */
  fun sanitized(): CustomThemePalette =
    CustomThemePalette(
      primaryArgb = primaryArgb or OPAQUE_ALPHA_MASK,
      secondaryArgb = secondaryArgb or OPAQUE_ALPHA_MASK,
      tertiaryArgb = tertiaryArgb or OPAQUE_ALPHA_MASK,
      backgroundArgb = backgroundArgb or OPAQUE_ALPHA_MASK,
      surfaceArgb = surfaceArgb or OPAQUE_ALPHA_MASK,
    )

  /** True when the custom background is dark enough to require light status/nav bar icons. */
  val isDark: Boolean
    get() = relativeLuminance(backgroundArgb) < DARK_LUMINANCE_THRESHOLD

  fun toStorageString(): String {
    val clean = sanitized()
    return listOf(
      formatHexRgb(clean.primaryArgb),
      formatHexRgb(clean.secondaryArgb),
      formatHexRgb(clean.tertiaryArgb),
      formatHexRgb(clean.backgroundArgb),
      formatHexRgb(clean.surfaceArgb),
    ).joinToString(",")
  }

  companion object {
    private const val OPAQUE_ALPHA_MASK: Int = 0xFF000000.toInt()
    const val DARK_LUMINANCE_THRESHOLD: Double = 0.32

    const val DEFAULT_PRIMARY_ARGB: Int = 0xFF8B5CF6.toInt()
    const val DEFAULT_SECONDARY_ARGB: Int = 0xFF2CE59B.toInt()
    const val DEFAULT_TERTIARY_ARGB: Int = 0xFFF59E0B.toInt()
    const val DEFAULT_BACKGROUND_ARGB: Int = 0xFF0D0A16.toInt()
    const val DEFAULT_SURFACE_ARGB: Int = 0xFF171226.toInt()

    val DEFAULT: CustomThemePalette = CustomThemePalette()

    val STARTER_PRESETS: List<CustomThemePreset> =
      listOf(
        CustomThemePreset(
          name = "Cyber Violet",
          palette = DEFAULT,
        ),
        CustomThemePreset(
          name = "Emerald Night",
          palette =
            CustomThemePalette(
              primaryArgb = 0xFF10B981.toInt(),
              secondaryArgb = 0xFF34D399.toInt(),
              tertiaryArgb = 0xFFFBBF24.toInt(),
              backgroundArgb = 0xFF06110D.toInt(),
              surfaceArgb = 0xFF0E1F18.toInt(),
            ),
        ),
        CustomThemePreset(
          name = "Ocean Deep",
          palette =
            CustomThemePalette(
              primaryArgb = 0xFF06B6D4.toInt(),
              secondaryArgb = 0xFF38BDF8.toInt(),
              tertiaryArgb = 0xFFF472B6.toInt(),
              backgroundArgb = 0xFF051018.toInt(),
              surfaceArgb = 0xFF0D1D2B.toInt(),
            ),
        ),
        CustomThemePreset(
          name = "Crimson Gold",
          palette =
            CustomThemePalette(
              primaryArgb = 0xFFE61938.toInt(),
              secondaryArgb = 0xFFF59E0B.toInt(),
              tertiaryArgb = 0xFFFF7A8A.toInt(),
              backgroundArgb = 0xFF080607.toInt(),
              surfaceArgb = 0xFF161012.toInt(),
            ),
        ),
        CustomThemePreset(
          name = "Solar Flare",
          palette =
            CustomThemePalette(
              primaryArgb = 0xFFF97316.toInt(),
              secondaryArgb = 0xFFFACC15.toInt(),
              tertiaryArgb = 0xFFFB7185.toInt(),
              backgroundArgb = 0xFF120B06.toInt(),
              surfaceArgb = 0xFF20150D.toInt(),
            ),
        ),
        CustomThemePreset(
          name = "Sakura Light",
          palette =
            CustomThemePalette(
              primaryArgb = 0xFFDB2777.toInt(),
              secondaryArgb = 0xFF0D9488.toInt(),
              tertiaryArgb = 0xFFD97706.toInt(),
              backgroundArgb = 0xFFFFF5F8.toInt(),
              surfaceArgb = 0xFFFFFFFF.toInt(),
            ),
        ),
        CustomThemePreset(
          name = "Matcha Cream",
          palette =
            CustomThemePalette(
              primaryArgb = 0xFF3F7D4C.toInt(),
              secondaryArgb = 0xFF8C6239.toInt(),
              tertiaryArgb = 0xFFD97706.toInt(),
              backgroundArgb = 0xFFF4F6EE.toInt(),
              surfaceArgb = 0xFFFFFFFF.toInt(),
            ),
        ),
        CustomThemePreset(
          name = "Arctic Frost",
          palette =
            CustomThemePalette(
              primaryArgb = 0xFF0284C7.toInt(),
              secondaryArgb = 0xFF6366F1.toInt(),
              tertiaryArgb = 0xFFEA580C.toInt(),
              backgroundArgb = 0xFFF0F7FC.toInt(),
              surfaceArgb = 0xFFFFFFFF.toInt(),
            ),
        ),
      )

    fun fromStorageString(raw: String?): CustomThemePalette {
      if (raw.isNullOrBlank()) return DEFAULT
      val parts = raw.split(",").map { it.trim() }
      if (parts.size < 4) return DEFAULT
      val primary = parseHexRgb(parts[0]) ?: DEFAULT_PRIMARY_ARGB
      val secondary = parseHexRgb(parts[1]) ?: DEFAULT_SECONDARY_ARGB
      val tertiary =
        if (parts.size >= 5) parseHexRgb(parts[2]) ?: DEFAULT_TERTIARY_ARGB
        else DEFAULT_TERTIARY_ARGB
      val background =
        parseHexRgb(if (parts.size >= 5) parts[3] else parts[2]) ?: DEFAULT_BACKGROUND_ARGB
      val surface =
        parseHexRgb(if (parts.size >= 5) parts[4] else parts[3]) ?: DEFAULT_SURFACE_ARGB
      return CustomThemePalette(
        primaryArgb = primary,
        secondaryArgb = secondary,
        tertiaryArgb = tertiary,
        backgroundArgb = background,
        surfaceArgb = surface,
      ).sanitized()
    }

    /** Formats an ARGB integer as `#RRGGBB` uppercase. */
    fun formatHexRgb(argb: Int): String {
      val rgb = argb and 0x00FFFFFF
      return "#%06X".format(rgb)
    }

    /** Parses `#RGB`, `RGB`, `#RRGGBB`, `RRGGBB`, or `#AARRGGBB` into an opaque ARGB int. */
    fun parseHexRgb(input: String?): Int? {
      if (input == null) return null
      val cleaned = input.trim().removePrefix("#").uppercase()
      val rgbHex =
        when (cleaned.length) {
          3 -> buildString(6) { cleaned.forEach { ch -> append(ch); append(ch) } }
          6 -> cleaned
          8 -> cleaned.substring(2)
          else -> return null
        }
      val parsed = rgbHex.toLongOrNull(16) ?: return null
      return (parsed.toInt() and 0x00FFFFFF) or OPAQUE_ALPHA_MASK
    }

    /** WCAG 2.1 relative luminance in `[0.0, 1.0]`. */
    fun relativeLuminance(argb: Int): Double {
      fun linearize(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
      }
      val r = linearize((argb shr 16) and 0xFF)
      val g = linearize((argb shr 8) and 0xFF)
      val b = linearize(argb and 0xFF)
      return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /** WCAG 2.1 contrast ratio between two opaque ARGB colors in `[1.0, 21.0]`. */
    fun contrastRatio(argbA: Int, argbB: Int): Double {
      val lumA = relativeLuminance(argbA)
      val lumB = relativeLuminance(argbB)
      val lighter = max(lumA, lumB)
      val darker = min(lumA, lumB)
      return (lighter + 0.05) / (darker + 0.05)
    }

    /** Derives a balanced elevated card surface color from a chosen background color. */
    fun suggestSurfaceForBackground(backgroundArgb: Int): Int {
      val isBgDark = relativeLuminance(backgroundArgb) < DARK_LUMINANCE_THRESHOLD
      val r = (backgroundArgb shr 16) and 0xFF
      val g = (backgroundArgb shr 8) and 0xFF
      val b = backgroundArgb and 0xFF
      val (nr, ng, nb) =
        if (isBgDark) {
          Triple(
            (r + (255 - r) * 0.085f).roundToInt().coerceIn(0, 255),
            (g + (255 - g) * 0.085f).roundToInt().coerceIn(0, 255),
            (b + (255 - b) * 0.085f).roundToInt().coerceIn(0, 255),
          )
        } else {
          // If background is nearly pure white, tint cards slightly cool-darker; otherwise pure white
          if (r >= 248 && g >= 248 && b >= 248) {
            Triple(241, 244, 248)
          } else {
            Triple(255, 255, 255)
          }
        }
      return OPAQUE_ALPHA_MASK or (nr shl 16) or (ng shl 8) or nb
    }

    /** Converts an ARGB color to `(hue [0..360], saturation [0..1], value [0..1])`. */
    fun argbToHsv(argb: Int): Triple<Float, Float, Float> {
      val r = ((argb shr 16) and 0xFF) / 255f
      val g = ((argb shr 8) and 0xFF) / 255f
      val b = (argb and 0xFF) / 255f
      val cMax = max(r, max(g, b))
      val cMin = min(r, min(g, b))
      val delta = cMax - cMin
      val h =
        when {
          delta == 0f -> 0f
          cMax == r -> 60f * (((g - b) / delta) % 6f)
          cMax == g -> 60f * (((b - r) / delta) + 2f)
          else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
      val s = if (cMax == 0f) 0f else delta / cMax
      return Triple(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), cMax.coerceIn(0f, 1f))
    }

    /** Converts `(hue [0..360], saturation [0..1], value [0..1])` to an opaque ARGB int. */
    fun hsvToArgb(hue: Float, saturation: Float, value: Float): Int {
      val h = ((hue % 360f) + 360f) % 360f
      val s = saturation.coerceIn(0f, 1f)
      val v = value.coerceIn(0f, 1f)
      val c = v * s
      val x = c * (1f - abs((h / 60f) % 2f - 1f))
      val m = v - c
      val (rf, gf, bf) =
        when {
          h < 60f -> Triple(c, x, 0f)
          h < 120f -> Triple(x, c, 0f)
          h < 180f -> Triple(0f, c, x)
          h < 240f -> Triple(0f, x, c)
          h < 300f -> Triple(x, 0f, c)
          else -> Triple(c, 0f, x)
        }
      val r = ((rf + m) * 255f).roundToInt().coerceIn(0, 255)
      val g = ((gf + m) * 255f).roundToInt().coerceIn(0, 255)
      val b = ((bf + m) * 255f).roundToInt().coerceIn(0, 255)
      return OPAQUE_ALPHA_MASK or (r shl 16) or (g shl 8) or b
    }
  }
}

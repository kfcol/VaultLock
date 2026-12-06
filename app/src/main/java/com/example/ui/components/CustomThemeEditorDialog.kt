package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.CustomThemePalette
import com.example.ui.theme.buildCustomColorScheme

private enum class PaletteColorSlot(
  val key: String,
  val label: String,
  val helper: String,
  val isBackgroundRole: Boolean,
) {
  PRIMARY(
    key = "primary",
    label = "Primary",
    helper = "Main buttons, toggles, and active tabs",
    isBackgroundRole = false,
  ),
  SECONDARY(
    key = "secondary",
    label = "Secondary",
    helper = "Allowlist accents, badges, and secondary icons",
    isBackgroundRole = false,
  ),
  TERTIARY(
    key = "tertiary",
    label = "Highlight",
    helper = "Status notices, streaks, and enforcing pills",
    isBackgroundRole = false,
  ),
  BACKGROUND(
    key = "background",
    label = "Background",
    helper = "Main app backdrop (auto-adjusts text contrast)",
    isBackgroundRole = true,
  ),
  SURFACE(
    key = "surface",
    label = "Cards",
    helper = "Cards, dialogs, drawers, and panels",
    isBackgroundRole = true,
  ),
}

private val ACCENT_SWATCHES: List<Int> =
  listOf(
    0xFFE61938.toInt(), // Crimson
    0xFFFF5A36.toInt(), // Coral Flame
    0xFFF97316.toInt(), // Solar Orange
    0xFFF59E0B.toInt(), // Amber Gold
    0xFFEAB308.toInt(), // Sunburst
    0xFF84CC16.toInt(), // Lime
    0xFF10B981.toInt(), // Emerald
    0xFF2CE59B.toInt(), // Mint
    0xFF06B6D4.toInt(), // Cyan
    0xFF38BDF8.toInt(), // Sky
    0xFF4F8BFF.toInt(), // Electric Blue
    0xFF2563EB.toInt(), // Royal Blue
    0xFF6366F1.toInt(), // Indigo
    0xFF8B5CF6.toInt(), // Cyber Violet
    0xFFA855F7.toInt(), // Orchid
    0xFFEC4899.toInt(), // Hot Pink
    0xFFF43F5E.toInt(), // Rose
    0xFFE2E8F0.toInt(), // Silver Mist
  )

private val BACKGROUND_SWATCHES: List<Int> =
  listOf(
    0xFF000000.toInt(), // Pure OLED Black
    0xFF060506.toInt(), // Crimson Void
    0xFF0A0E17.toInt(), // Obsidian
    0xFF0D0A16.toInt(), // Plum Night
    0xFF06110D.toInt(), // Forest Void
    0xFF051018.toInt(), // Abyssal Blue
    0xFF120B06.toInt(), // Espresso Night
    0xFF141418.toInt(), // Charcoal
    0xFF1A1426.toInt(), // Velvet Card
    0xFF170F12.toInt(), // Dark Burgundy Card
    0xFF121826.toInt(), // Slate Card
    0xFF0F1F1A.toInt(), // Pine Card
    0xFFFFFFFF.toInt(), // Pure White
    0xFFF8FAFC.toInt(), // Snow Slate
    0xFFF3F6FC.toInt(), // Ice Blue
    0xFFFFF5F8.toInt(), // Sakura Blush
    0xFFF4F6EE.toInt(), // Matcha Cream
    0xFFFEF9EE.toInt(), // Warm Parchment
  )

private fun CustomThemePalette.colorFor(slot: PaletteColorSlot): Int =
  when (slot) {
    PaletteColorSlot.PRIMARY -> primaryArgb
    PaletteColorSlot.SECONDARY -> secondaryArgb
    PaletteColorSlot.TERTIARY -> tertiaryArgb
    PaletteColorSlot.BACKGROUND -> backgroundArgb
    PaletteColorSlot.SURFACE -> surfaceArgb
  }

private fun CustomThemePalette.withSlotColor(slot: PaletteColorSlot, argb: Int): CustomThemePalette =
  when (slot) {
    PaletteColorSlot.PRIMARY -> copy(primaryArgb = argb)
    PaletteColorSlot.SECONDARY -> copy(secondaryArgb = argb)
    PaletteColorSlot.TERTIARY -> copy(tertiaryArgb = argb)
    PaletteColorSlot.BACKGROUND -> copy(backgroundArgb = argb)
    PaletteColorSlot.SURFACE -> copy(surfaceArgb = argb)
  }.sanitized()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomThemeEditorDialog(
  initialPalette: CustomThemePalette,
  onDismiss: () -> Unit,
  onSave: (CustomThemePalette) -> Unit,
) {
  var draft by remember(initialPalette) { mutableStateOf(initialPalette.sanitized()) }
  var selectedSlot by remember { mutableStateOf(PaletteColorSlot.PRIMARY) }

  val activeArgb = draft.colorFor(selectedSlot)
  val initialHsv = remember(selectedSlot) { CustomThemePalette.argbToHsv(activeArgb) }
  var hue by remember { mutableFloatStateOf(initialHsv.first) }
  var saturation by remember { mutableFloatStateOf(initialHsv.second) }
  var brightness by remember { mutableFloatStateOf(initialHsv.third) }
  var hexText by remember { mutableStateOf(CustomThemePalette.formatHexRgb(activeArgb)) }
  var hexInvalid by remember { mutableStateOf(false) }

  // Keep HSV and Hex synced when switching slots or tapping presets/swatches externally.
  fun syncControlsFromArgb(argb: Int) {
    val (h, s, v) = CustomThemePalette.argbToHsv(argb)
    hue = h
    saturation = s
    brightness = v
    hexText = CustomThemePalette.formatHexRgb(argb)
    hexInvalid = false
  }

  LaunchedEffect(selectedSlot) {
    syncControlsFromArgb(draft.colorFor(selectedSlot))
  }

  fun updateFromHsv(newH: Float, newS: Float, newV: Float) {
    hue = newH.coerceIn(0f, 360f)
    saturation = newS.coerceIn(0f, 1f)
    brightness = newV.coerceIn(0f, 1f)
    val argb = CustomThemePalette.hsvToArgb(hue, saturation, brightness)
    draft = draft.withSlotColor(selectedSlot, argb)
    hexText = CustomThemePalette.formatHexRgb(argb)
    hexInvalid = false
  }

  val previewScheme = remember(draft) { buildCustomColorScheme(draft) }
  val primaryContrast =
    remember(draft) { CustomThemePalette.contrastRatio(draft.primaryArgb, draft.surfaceArgb) }
  val lowPrimaryContrast = primaryContrast < 2.2

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      tonalElevation = 8.dp,
      modifier =
        Modifier.fillMaxWidth()
          .fillMaxHeight(0.92f)
          .padding(horizontal = 12.dp, vertical = 14.dp)
          .widthIn(max = 600.dp)
          .imePadding()
          .testTag("custom_theme_editor_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Filled.Palette,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column {
              Text(
                text = "Custom Theme Palette",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  if (draft.isDark) "Dark mode palette • Auto light text"
                  else "Light mode palette • Auto dark text",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(
            onClick = {
              draft = CustomThemePalette.DEFAULT
              syncControlsFromArgb(draft.colorFor(selectedSlot))
            },
            modifier = Modifier.testTag("custom_theme_reset_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = "Reset palette to default",
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("custom_theme_close_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "Close palette editor")
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // Scrollable editor body
        Column(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Live Mini App Preview
          MaterialTheme(colorScheme = previewScheme) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = previewScheme.background,
              border = BorderStroke(1.dp, previewScheme.outline),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Lock,
                      contentDescription = null,
                      tint = previewScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = "Allagí Preview",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      color = previewScheme.onBackground,
                    )
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                      shape = RoundedCornerShape(50),
                      color = previewScheme.secondaryContainer,
                    ) {
                      Text(
                        text = "ALLOWLIST",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = previewScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                    Surface(
                      shape = RoundedCornerShape(50),
                      color = previewScheme.tertiaryContainer,
                    ) {
                      Text(
                        text = "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = previewScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                  }
                }
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = previewScheme.surfaceContainer,
                  border = BorderStroke(1.dp, previewScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Deep Work Session",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = previewScheme.onSurface,
                      )
                      Text(
                        text = "45 min • 6 allowed apps",
                        style = MaterialTheme.typography.labelSmall,
                        color = previewScheme.onSurfaceVariant,
                      )
                    }
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = previewScheme.primary,
                    ) {
                      Text(
                        text = "Lock Now",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = previewScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                      )
                    }
                  }
                }
              }
            }
          }

          if (lowPrimaryContrast) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.WarningAmber,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Primary accent is close in brightness to your Cards color. Picking a brighter or darker Primary improves visibility.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
            }
          }

          // Starter Presets
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Starter Palettes",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CustomThemePalette.STARTER_PRESETS.forEach { preset ->
                val isCurrent = draft == preset.palette.sanitized()
                Surface(
                  onClick = {
                    draft = preset.palette.sanitized()
                    syncControlsFromArgb(draft.colorFor(selectedSlot))
                  },
                  shape = RoundedCornerShape(12.dp),
                  color =
                    if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                  border =
                    BorderStroke(
                      width = if (isCurrent) 1.5.dp else 1.dp,
                      color =
                        if (isCurrent) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                  modifier =
                    Modifier.testTag(
                      "custom_theme_preset_${preset.name.lowercase().replace(" ", "_")}"
                    ),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    PaletteMiniDots(palette = preset.palette, dotSizeDp = 10f)
                    Text(
                      text = preset.name,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                      color =
                        if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
            }
          }

          // Slot selector
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Pick Color Role",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              PaletteColorSlot.entries.forEach { slot ->
                val isSelected = selectedSlot == slot
                val slotColor = Color(draft.colorFor(slot))
                Surface(
                  onClick = { selectedSlot = slot },
                  shape = RoundedCornerShape(12.dp),
                  color =
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                  border =
                    BorderStroke(
                      width = if (isSelected) 2.dp else 1.dp,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                  modifier = Modifier.testTag("palette_slot_${slot.key}"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier.size(16.dp)
                          .clip(CircleShape)
                          .background(slotColor)
                          .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                            CircleShape,
                          )
                    )
                    Text(
                      text = slot.label,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
            }
            Text(
              text = selectedSlot.helper,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          // Quick Swatches
          val swatches =
            if (selectedSlot.isBackgroundRole) BACKGROUND_SWATCHES else ACCENT_SWATCHES
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Quick Swatches",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
              if (selectedSlot.isBackgroundRole) {
                TextButton(
                  onClick = {
                    val suggested =
                      CustomThemePalette.suggestSurfaceForBackground(draft.backgroundArgb)
                    draft = draft.copy(surfaceArgb = suggested).sanitized()
                    if (selectedSlot == PaletteColorSlot.SURFACE) {
                      syncControlsFromArgb(suggested)
                    }
                  },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                  modifier = Modifier.testTag("auto_match_surface_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AutoFixHigh,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  Text("Auto-match Cards", style = MaterialTheme.typography.labelMedium)
                }
              }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              swatches.forEach { swatchArgb ->
                val isMatch = (activeArgb and 0x00FFFFFF) == (swatchArgb and 0x00FFFFFF)
                val checkTint =
                  if (CustomThemePalette.relativeLuminance(swatchArgb) < 0.4) Color.White
                  else Color(0xFF0F172A)
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(40.dp)
                      .clip(CircleShape)
                      .clickable {
                        draft = draft.withSlotColor(selectedSlot, swatchArgb)
                        syncControlsFromArgb(swatchArgb)
                      }
                      .semantics {
                        contentDescription =
                          "Select color ${CustomThemePalette.formatHexRgb(swatchArgb)}"
                      },
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.size(if (isMatch) 34.dp else 30.dp)
                        .clip(CircleShape)
                        .background(Color(swatchArgb))
                        .border(
                          width = if (isMatch) 2.5.dp else 1.dp,
                          color =
                            if (isMatch) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                          shape = CircleShape,
                        ),
                  ) {
                    if (isMatch) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = checkTint,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
            }
          }

          // Fine-tune HSV Sliders
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = "Fine-Tune ${selectedSlot.label}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )

              GradientColorSlider(
                label = "Hue",
                valueLabel = "${hue.toInt()}°",
                fraction = (hue / 360f).coerceIn(0f, 1f),
                colors =
                  listOf(
                    Color(0xFFFF0000),
                    Color(0xFFFFFF00),
                    Color(0xFF00FF00),
                    Color(0xFF00FFFF),
                    Color(0xFF0000FF),
                    Color(0xFFFF00FF),
                    Color(0xFFFF0000),
                  ),
                thumbColor = Color(CustomThemePalette.hsvToArgb(hue, 1f, 1f)),
                onFractionChange = { f -> updateFromHsv(f * 360f, saturation, brightness) },
                testTag = "custom_theme_hue_slider",
              )

              GradientColorSlider(
                label = "Saturation",
                valueLabel = "${(saturation * 100).toInt()}%",
                fraction = saturation.coerceIn(0f, 1f),
                colors =
                  listOf(
                    Color(CustomThemePalette.hsvToArgb(hue, 0f, brightness)),
                    Color(CustomThemePalette.hsvToArgb(hue, 1f, brightness)),
                  ),
                thumbColor = Color(activeArgb),
                onFractionChange = { f -> updateFromHsv(hue, f, brightness) },
                testTag = "custom_theme_saturation_slider",
              )

              GradientColorSlider(
                label = "Brightness",
                valueLabel = "${(brightness * 100).toInt()}%",
                fraction = brightness.coerceIn(0f, 1f),
                colors =
                  listOf(
                    Color.Black,
                    Color(CustomThemePalette.hsvToArgb(hue, saturation, 1f)),
                  ),
                thumbColor = Color(activeArgb),
                onFractionChange = { f -> updateFromHsv(hue, saturation, f) },
                testTag = "custom_theme_brightness_slider",
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(44.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(Color(activeArgb))
                      .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(12.dp),
                      )
                )
                OutlinedTextField(
                  value = hexText,
                  onValueChange = { raw ->
                    val filtered = raw.filter { it == '#' || it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }.take(9)
                    hexText = filtered.uppercase()
                    val parsed = CustomThemePalette.parseHexRgb(filtered)
                    if (parsed != null) {
                      hexInvalid = false
                      draft = draft.withSlotColor(selectedSlot, parsed)
                      val (h, s, v) = CustomThemePalette.argbToHsv(parsed)
                      hue = h
                      saturation = s
                      brightness = v
                    } else {
                      hexInvalid = filtered.isNotBlank()
                    }
                  },
                  label = { Text("Hex Code") },
                  placeholder = { Text("#8B5CF6") },
                  isError = hexInvalid,
                  singleLine = true,
                  textStyle =
                    MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("custom_theme_hex_input"),
                )
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // Footer Actions
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          ) {
            Text("Cancel")
          }
          Button(
            onClick = { onSave(draft.sanitized()) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1.3f).testTag("custom_theme_save_button"),
          ) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            SingleLineFitText(text = "Apply Palette")
          }
        }
      }
    }
  }
}

@Composable
fun PaletteMiniDots(
  palette: CustomThemePalette,
  dotSizeDp: Float = 12f,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    listOf(
      palette.backgroundArgb,
      palette.surfaceArgb,
      palette.primaryArgb,
      palette.secondaryArgb,
      palette.tertiaryArgb,
    ).forEach { argb ->
      Box(
        modifier =
          Modifier.size(dotSizeDp.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(0.75.dp, Color.White.copy(alpha = 0.35f), CircleShape)
      )
    }
  }
}

@Composable
private fun GradientColorSlider(
  label: String,
  valueLabel: String,
  fraction: Float,
  colors: List<Color>,
  thumbColor: Color,
  onFractionChange: (Float) -> Unit,
  testTag: String,
) {
  var widthPx by remember { mutableFloatStateOf(1f) }
  val latestOnFractionChange by rememberUpdatedState(onFractionChange)
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = valueLabel,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxWidth()
          .height(34.dp)
          .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
          .pointerInput(Unit) {
            detectTapGestures { offset ->
              latestOnFractionChange((offset.x / widthPx).coerceIn(0f, 1f))
            }
          }
          .pointerInput(Unit) {
            detectHorizontalDragGestures { change, _ ->
              change.consume()
              latestOnFractionChange((change.position.x / widthPx).coerceIn(0f, 1f))
            }
          }
          .semantics { contentDescription = "$label slider $valueLabel" }
          .testTag(testTag),
    ) {
      Canvas(modifier = Modifier.fillMaxWidth().height(28.dp)) {
        val trackHeight = 14.dp.toPx()
        val trackTop = (size.height - trackHeight) / 2f
        val thumbRadius = 11.dp.toPx()
        val usableWidth = (size.width - thumbRadius * 2f).coerceAtLeast(1f)
        val thumbX = thumbRadius + usableWidth * fraction.coerceIn(0f, 1f)
        val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

        drawRoundRect(
          brush = Brush.horizontalGradient(colors),
          topLeft = Offset(0f, trackTop),
          size = androidx.compose.ui.geometry.Size(size.width, trackHeight),
          cornerRadius = corner,
        )
        drawRoundRect(
          color = Color.White.copy(alpha = 0.22f),
          topLeft = Offset(0f, trackTop),
          size = androidx.compose.ui.geometry.Size(size.width, trackHeight),
          cornerRadius = corner,
          style = Stroke(width = 1.dp.toPx()),
        )
        // Outer shadow ring
        drawCircle(
          color = Color.Black.copy(alpha = 0.35f),
          radius = thumbRadius + 1.5.dp.toPx(),
          center = Offset(thumbX, size.height / 2f),
        )
        // Thumb fill
        drawCircle(
          color = thumbColor,
          radius = thumbRadius,
          center = Offset(thumbX, size.height / 2f),
        )
        // Crisp white ring
        drawCircle(
          color = Color.White,
          radius = thumbRadius,
          center = Offset(thumbX, size.height / 2f),
          style = Stroke(width = 2.5.dp.toPx()),
        )
      }
    }
  }
}

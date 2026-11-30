package com.example.ui.widget

import android.content.Context
import com.example.domain.DEFAULT_QUICK_LOCK_DURATION_MINUTES
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.STANDARD_MAX_DURATION_MINUTES

enum class WidgetTapMode(val storageKey: String) {
  OPEN_MENU("open_menu"),
  INSTANT_LOCK("instant_lock");

  companion object {
    fun fromStorageKey(key: String?): WidgetTapMode =
      entries.firstOrNull { it.storageKey == key } ?: OPEN_MENU
  }
}

data class WidgetConfig(
  val tapMode: WidgetTapMode = WidgetTapMode.OPEN_MENU,
  val durationMinutes: Int = DEFAULT_QUICK_LOCK_DURATION_MINUTES,
)

object WidgetConfigStore {
  private const val PREFS_NAME = "vaultlock_widget_prefs"
  private const val KEY_MODE_PREFIX = "widget_mode_"
  private const val KEY_DURATION_PREFIX = "widget_duration_"

  fun resolveEffectiveDurationMinutes(
    configuredMinutes: Int,
    allowExtendedDuration: Boolean,
  ): Int {
    if (!allowExtendedDuration && configuredMinutes > STANDARD_MAX_DURATION_MINUTES) {
      return DEFAULT_QUICK_LOCK_DURATION_MINUTES
    }
    val maxMinutes =
      if (allowExtendedDuration) EXTENDED_MAX_DURATION_MINUTES else STANDARD_MAX_DURATION_MINUTES
    return configuredMinutes.coerceIn(1, maxMinutes)
  }

  fun saveConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
    context
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString("$KEY_MODE_PREFIX$appWidgetId", config.tapMode.storageKey)
      .putInt("$KEY_DURATION_PREFIX$appWidgetId", config.durationMinutes.coerceAtLeast(1))
      .apply()
  }

  fun getConfig(context: Context, appWidgetId: Int): WidgetConfig {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val mode = WidgetTapMode.fromStorageKey(prefs.getString("$KEY_MODE_PREFIX$appWidgetId", null))
    val duration =
      prefs.getInt("$KEY_DURATION_PREFIX$appWidgetId", DEFAULT_QUICK_LOCK_DURATION_MINUTES)
        .coerceAtLeast(1)
    return WidgetConfig(tapMode = mode, durationMinutes = duration)
  }

  fun revertMultiDayConfigsToDefault(
    context: Context,
    maxDurationMinutes: Int = STANDARD_MAX_DURATION_MINUTES,
    defaultMinutes: Int = DEFAULT_QUICK_LOCK_DURATION_MINUTES,
  ): Int {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val keysToRevert =
      prefs.all.entries
        .filter { (key, value) ->
          key.startsWith(KEY_DURATION_PREFIX) && (value as? Int ?: 0) > maxDurationMinutes
        }
        .map { it.key }
    if (keysToRevert.isEmpty()) return 0
    val editor = prefs.edit()
    for (key in keysToRevert) {
      editor.putInt(key, defaultMinutes)
    }
    editor.apply()
    return keysToRevert.size
  }

  fun deleteConfigs(context: Context, appWidgetIds: IntArray) {
    if (appWidgetIds.isEmpty()) return
    val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
    for (id in appWidgetIds) {
      editor.remove("$KEY_MODE_PREFIX$id")
      editor.remove("$KEY_DURATION_PREFIX$id")
    }
    editor.apply()
  }
}

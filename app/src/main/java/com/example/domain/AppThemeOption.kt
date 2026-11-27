package com.example.domain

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
  );

  companion object {
    fun fromStorageKey(key: String?): AppThemeOption =
      entries.firstOrNull { it.storageKey == key } ?: DEFAULT
  }
}

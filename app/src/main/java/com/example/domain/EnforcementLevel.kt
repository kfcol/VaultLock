package com.example.domain

import com.example.data.VaultLockPreferences

enum class EnforcementLevel(
  val title: String,
  val badge: String,
  val summary: String,
  val bulletPoints: List<String>,
  val allowEmergencyAndKeyboards: Boolean,
  val disableFaceUnlockWhileLocked: Boolean,
  val guardAndroidSettings: Boolean,
  val lockAtScheduleStart: Boolean,
  val preLockDelaySeconds: Int,
) {
  FLEXIBLE(
    title = "Flexible",
    badge = "GENTLE",
    summary = "Gentle focus guard that locks distracting apps when opened.",
    bulletPoints =
      listOf(
        "Calls & keyboards stay allowed",
        "15s pre-lock countdown",
        "Android Settings stays open",
        "Schedules enforce on disallowed apps",
      ),
    allowEmergencyAndKeyboards = true,
    disableFaceUnlockWhileLocked = false,
    guardAndroidSettings = false,
    lockAtScheduleStart = false,
    preLockDelaySeconds = 15,
  ),
  BALANCED(
    title = "Balanced",
    badge = "RECOMMENDED",
    summary = "Everyday focus guard with Face Unlock protection and schedule auto-lock.",
    bulletPoints =
      listOf(
        "Calls & keyboards stay allowed",
        "10s pre-lock countdown",
        "Disables Face Unlock while locked",
        "Schedules lock screen at start time",
      ),
    allowEmergencyAndKeyboards = true,
    disableFaceUnlockWhileLocked = true,
    guardAndroidSettings = false,
    lockAtScheduleStart = true,
    preLockDelaySeconds = 10,
  ),
  STRICT(
    title = "Strict",
    badge = "MAXIMUM",
    summary = "High-commitment lock with Android Settings Guard and short grace timer.",
    bulletPoints =
      listOf(
        "Calls & keyboards stay allowed",
        "5s pre-lock countdown",
        "Disables Face Unlock while locked",
        "Blocks Android Settings during active locks",
      ),
    allowEmergencyAndKeyboards = true,
    disableFaceUnlockWhileLocked = true,
    guardAndroidSettings = true,
    lockAtScheduleStart = true,
    preLockDelaySeconds = 5,
  );

  companion object {
    fun matchingOrNull(prefs: VaultLockPreferences): EnforcementLevel? =
      entries.firstOrNull { level ->
        prefs.allowEmergencyAndKeyboards == level.allowEmergencyAndKeyboards &&
          prefs.disableFaceUnlockWhileLocked == level.disableFaceUnlockWhileLocked &&
          prefs.guardAndroidSettings == level.guardAndroidSettings &&
          prefs.lockAtScheduleStart == level.lockAtScheduleStart &&
          prefs.preLockDelaySeconds == level.preLockDelaySeconds
      }
  }
}

package com.example

import com.example.data.ScheduleEntity
import com.example.data.VaultLockPreferences
import com.example.domain.AccountabilityAttemptLimiter
import com.example.domain.AccountabilityCooldownConfig
import com.example.domain.AccountabilityCooldownState
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.AccountabilityPasswordHelper
import com.example.domain.ActiveLockState
import com.example.domain.CooldownTimeUnit
import com.example.domain.RequiredPasswordKind
import com.example.domain.Weekday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountabilityLockTest {

  @Before
  fun resetLimiter() {
    AccountabilityAttemptLimiter.recordSuccess()
  }

  @Test
  fun `hashPassword produces unique salts and constant-time verify works`() {
    val (salt1, hash1) = AccountabilityPasswordHelper.hashPassword("partner-secret-42")
    val (salt2, hash2) = AccountabilityPasswordHelper.hashPassword("partner-secret-42")

    assertNotEquals(salt1, salt2)
    assertNotEquals(hash1, hash2)
    assertFalse(hash1.contains("partner-secret-42"))
    assertTrue(hash1.startsWith("pbkdf2_sha256:120000:") || hash1.startsWith("pbkdf2_sha1:120000:"))

    assertTrue(AccountabilityPasswordHelper.verifyPassword("partner-secret-42", salt1, hash1))
    assertTrue(AccountabilityPasswordHelper.verifyPassword("partner-secret-42", salt2, hash2))
    assertFalse(AccountabilityPasswordHelper.verifyPassword("wrong-password", salt1, hash1))
    assertFalse(AccountabilityPasswordHelper.verifyPassword("", salt1, hash1))
    assertFalse(AccountabilityPasswordHelper.verifyPassword("partner-secret-42", "", hash1))
    assertFalse(AccountabilityPasswordHelper.verifyPassword("partner-secret-42", salt1, "bad:record"))
    assertFalse(AccountabilityPasswordHelper.verifyPassword("partner-secret-42", salt1, "md5:120000:abc"))
  }

  @Test
  fun `attempt limiter applies escalating cooldowns after 5 8 and 10 failures and resets on success`() {
    val t0 = 1_000_000L
    repeat(4) {
      assertEquals(0, AccountabilityAttemptLimiter.recordFailure(t0))
      assertEquals(0, AccountabilityAttemptLimiter.remainingCooldownSeconds(t0))
    }
    assertEquals(15, AccountabilityAttemptLimiter.recordFailure(t0))
    assertEquals(15, AccountabilityAttemptLimiter.remainingCooldownSeconds(t0))
    assertEquals(0, AccountabilityAttemptLimiter.remainingCooldownSeconds(t0 + 16_000L))

    // 6th, 7th still 15s; 8th escalates to 30s
    assertEquals(15, AccountabilityAttemptLimiter.recordFailure(t0))
    assertEquals(15, AccountabilityAttemptLimiter.recordFailure(t0))
    assertEquals(30, AccountabilityAttemptLimiter.recordFailure(t0))
    assertEquals(30, AccountabilityAttemptLimiter.recordFailure(t0))
    assertEquals(60, AccountabilityAttemptLimiter.recordFailure(t0))

    AccountabilityAttemptLimiter.recordSuccess()
    assertEquals(0, AccountabilityAttemptLimiter.remainingCooldownSeconds(t0))
    assertEquals(0, AccountabilityAttemptLimiter.recordFailure(t0))
  }

  @Test
  fun `modes require password to be active and are strictly mutually exclusive`() {
    val enabledNoPassword =
      VaultLockPreferences(
        accountabilityLockEnabled = true,
        hasAccountabilityPassword = false,
        appAccountabilityLockEnabled = true,
      )
    assertFalse(AccountabilityLockPolicy.isAccountabilityActive(enabledNoPassword))
    assertFalse(AccountabilityLockPolicy.isAppLockActive(enabledNoPassword))
    assertFalse(AccountabilityLockPolicy.requiresAccountabilityForAdvancedSettings(enabledNoPassword))
    assertFalse(AccountabilityLockPolicy.requiresAccountabilityForSetupScreen(enabledNoPassword))
    assertFalse(AccountabilityLockPolicy.requiresAccountabilityForBackupImport(enabledNoPassword))

    val bothFlagsSet =
      VaultLockPreferences(
        accountabilityLockEnabled = true,
        hasAccountabilityPassword = true,
        appAccountabilityLockEnabled = true,
        scheduleAccountabilityLockEnabled = true,
      )
    assertTrue(AccountabilityLockPolicy.isAppLockActive(bothFlagsSet))
    assertFalse(AccountabilityLockPolicy.isScheduleLockActive(bothFlagsSet))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForAdvancedSettings(bothFlagsSet))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForSetupScreen(bothFlagsSet))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForBackupImport(bothFlagsSet))
  }

  @Test
  fun `app accountability lock pauses deactivation password when pause flag is enabled`() {
    val pausedPrefs =
      VaultLockPreferences(
        hasDeactivationPassword = true,
        accountabilityLockEnabled = true,
        hasAccountabilityPassword = true,
        appAccountabilityLockEnabled = true,
        pauseDeactivationPasswordForAppLock = true,
        allowUnprotectedBlockedPopupDeactivate = true,
      )
    assertTrue(AccountabilityLockPolicy.isDeactivationPasswordPaused(pausedPrefs))
    assertEquals(
      RequiredPasswordKind.ACCOUNTABILITY,
      AccountabilityLockPolicy.requiredPasswordForCancelLockNow(pausedPrefs),
    )
    assertEquals(
      RequiredPasswordKind.ACCOUNTABILITY,
      AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(pausedPrefs, emptyList(), emptySet()),
    )
    assertFalse(
      AccountabilityLockPolicy.canUseUnprotectedBlockedPopupDeactivate(pausedPrefs, emptyList(), emptySet())
    )

    val unpausedPrefs = pausedPrefs.copy(pauseDeactivationPasswordForAppLock = false)
    assertFalse(AccountabilityLockPolicy.isDeactivationPasswordPaused(unpausedPrefs))
    assertEquals(
      RequiredPasswordKind.DEACTIVATION,
      AccountabilityLockPolicy.requiredPasswordForCancelLockNow(unpausedPrefs),
    )
  }

  @Test
  fun `protected schedules require accountability password anytime and only block active deactivation when running`() {
    val schedPrefs =
      VaultLockPreferences(
        hasDeactivationPassword = true,
        accountabilityLockEnabled = true,
        hasAccountabilityPassword = true,
        scheduleAccountabilityLockEnabled = true,
        blockDeactivationPasswordForSchedules = true,
        defaultAppListId = 10L,
        allowUnprotectedBlockedPopupDeactivate = true,
      )
    val protectedExplicit =
      ScheduleEntity(
        id = 1L,
        label = "Bedtime",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 22 * 60,
        endMinutes = 6 * 60,
        enabled = true,
        appListId = 20L,
        requireAccountabilityPassword = true,
      )
    val protectedInherited =
      ScheduleEntity(
        id = 2L,
        label = "Study",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 9 * 60,
        endMinutes = 12 * 60,
        enabled = true,
        appListId = null,
        requireAccountabilityPassword = true,
      )
    val unprotected =
      ScheduleEntity(
        id = 3L,
        label = "Lunch",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 12 * 60,
        endMinutes = 13 * 60,
        enabled = true,
        appListId = 30L,
        requireAccountabilityPassword = false,
      )
    val schedules = listOf(protectedExplicit, protectedInherited, unprotected)

    // Protected schedule: toggle off, edit, delete require ACCOUNTABILITY even when inactive
    assertEquals(
      RequiredPasswordKind.ACCOUNTABILITY,
      AccountabilityLockPolicy.requiredPasswordForScheduleToggle(
        schedPrefs,
        protectedExplicit,
        newEnabled = false,
        isCurrentlyActive = false,
      ),
    )
    assertEquals(
      RequiredPasswordKind.NONE,
      AccountabilityLockPolicy.requiredPasswordForScheduleToggle(
        schedPrefs,
        protectedExplicit,
        newEnabled = true,
        isCurrentlyActive = false,
      ),
    )
    assertEquals(
      RequiredPasswordKind.ACCOUNTABILITY,
      AccountabilityLockPolicy.requiredPasswordForScheduleEdit(
        schedPrefs,
        protectedExplicit,
        isCurrentlyActive = false,
      ),
    )
    assertEquals(
      RequiredPasswordKind.ACCOUNTABILITY,
      AccountabilityLockPolicy.requiredPasswordForScheduleDelete(schedPrefs, protectedExplicit),
    )

    // Upcoming (not active) protected schedule does NOT hijack unrelated active Lock Now deactivation
    assertEquals(
      RequiredPasswordKind.DEACTIVATION,
      AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
        schedPrefs,
        schedules,
        activeScheduleIds = setOf(3L),
      ),
    )
    // When protected schedule IS active, ACCOUNTABILITY is required & unprotected hold button hidden
    assertEquals(
      RequiredPasswordKind.ACCOUNTABILITY,
      AccountabilityLockPolicy.requiredPasswordForActiveDeactivation(
        schedPrefs,
        schedules,
        activeScheduleIds = setOf(1L),
      ),
    )
    assertFalse(
      AccountabilityLockPolicy.canUseUnprotectedBlockedPopupDeactivate(
        schedPrefs.copy(hasDeactivationPassword = false),
        schedules,
        activeScheduleIds = setOf(1L),
      )
    )

    // Linked list (20L) and inherited default list (10L) require ACCOUNTABILITY anytime
    val idleState = ActiveLockState()
    assertEquals(
      RequiredPasswordKind.ACCOUNTABILITY,
      AccountabilityLockPolicy.requiredPasswordForAppListMutation(
        schedPrefs,
        listId = 20L,
        schedules = schedules,
        activeState = idleState,
        activeScheduleIds = emptySet(),
      ),
    )
    assertEquals(
      RequiredPasswordKind.ACCOUNTABILITY,
      AccountabilityLockPolicy.requiredPasswordForAppListMutation(
        schedPrefs,
        listId = 10L,
        schedules = schedules,
        activeState = idleState,
        activeScheduleIds = emptySet(),
      ),
    )
    assertEquals(
      RequiredPasswordKind.NONE,
      AccountabilityLockPolicy.requiredPasswordForAppListMutation(
        schedPrefs,
        listId = 30L,
        schedules = schedules,
        activeState = idleState,
        activeScheduleIds = emptySet(),
      ),
    )
    assertEquals(
      RequiredPasswordKind.ACCOUNTABILITY,
      AccountabilityLockPolicy.requiredPasswordForSetDefaultAppList(
        schedPrefs,
        schedules = schedules,
        activeState = idleState,
        activeScheduleIds = emptySet(),
      ),
    )
  }

  @Test
  fun `only app lock gates entire advanced settings while schedule lock gates bypassable settings and device setup`() {
    val armedOnly =
      VaultLockPreferences(
        accountabilityLockEnabled = true,
        hasAccountabilityPassword = true,
      )
    assertFalse(AccountabilityLockPolicy.requiresAccountabilityForAdvancedSettings(armedOnly))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForAccountabilityPage(armedOnly))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForSetupScreen(armedOnly))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForBackupImport(armedOnly))

    val schedDefault =
      armedOnly.copy(
        scheduleAccountabilityLockEnabled = true,
        blockDeactivationPasswordForSchedules = true,
      )
    assertFalse(AccountabilityLockPolicy.requiresAccountabilityForAdvancedSettings(schedDefault))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForAccountabilityPage(schedDefault))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForSetupScreen(schedDefault))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityToDisableExtendedDuration(schedDefault))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityToEnableEmergencyAndKeyboards(schedDefault))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityToDisableFaceUnlockGuard(schedDefault))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityToDisableSettingsGuard(schedDefault))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityToDisableLockAtScheduleStart(schedDefault))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityToEnableDelayUntilAppCloses(schedDefault))
    // Deactivation password cannot override protected schedules while block flag is ON -> free
    assertFalse(AccountabilityLockPolicy.requiresAccountabilityForDeactivationPasswordChange(schedDefault))
    assertFalse(AccountabilityLockPolicy.requiresAccountabilityToDisableActiveSchedulePassword(schedDefault))
    assertFalse(AccountabilityLockPolicy.requiresAccountabilityToEnableUnprotectedBlockedPopup(schedDefault))

    val schedAllowDeact = schedDefault.copy(blockDeactivationPasswordForSchedules = false)
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForDeactivationPasswordChange(schedAllowDeact))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityToDisableActiveSchedulePassword(schedAllowDeact))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityToEnableUnprotectedBlockedPopup(schedAllowDeact))

    val appLock = armedOnly.copy(appAccountabilityLockEnabled = true)
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForAdvancedSettings(appLock))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForAccountabilityPage(appLock))
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityForSetupScreen(appLock))
  }

  @Test
  fun `custom cooldown config enforces monotonic bounds repeating cap and clock-jump safety`() {
    // Hard ceiling clamps absurd values to 86,400s (24h) and keeps tier1 <= tier2 <= max
    val clamped =
      AccountabilityCooldownConfig(
        enabled = true,
        freeAttempts = 99,
        tier1Seconds = 200,
        tier2Seconds = 120,
        maxSeconds = 200_000,
      ).sanitized()
    assertEquals(10, clamped.freeAttempts)
    assertEquals(86_400, clamped.maxSeconds)
    assertEquals(120, clamped.tier2Seconds)
    assertEquals(120, clamped.tier1Seconds)

    // Minimum floor is 1 second
    val minClamped =
      AccountabilityCooldownConfig(
        enabled = true,
        freeAttempts = -3,
        tier1Seconds = 0,
        tier2Seconds = 0,
        maxSeconds = 0,
      ).sanitized()
    assertEquals(0, minClamped.freeAttempts)
    assertEquals(1, minClamped.tier1Seconds)
    assertEquals(1, minClamped.tier2Seconds)
    assertEquals(1, minClamped.maxSeconds)

    // Custom repeating progression: 2 free tries, then 3x 10s, 2x 30s, and 45s repeating forever
    val custom =
      AccountabilityCooldownConfig(
        enabled = true,
        freeAttempts = 2,
        tier1Seconds = 10,
        tier2Seconds = 30,
        maxSeconds = 45,
      )
    assertEquals(0, custom.delaySecondsForFailureCount(1))
    assertEquals(0, custom.delaySecondsForFailureCount(2))
    assertEquals(10, custom.delaySecondsForFailureCount(3))
    assertEquals(10, custom.delaySecondsForFailureCount(5))
    assertEquals(30, custom.delaySecondsForFailureCount(6))
    assertEquals(30, custom.delaySecondsForFailureCount(7))
    assertEquals(45, custom.delaySecondsForFailureCount(8))
    assertEquals(45, custom.delaySecondsForFailureCount(50))
    assertEquals(45, custom.delaySecondsForFailureCount(500))
    assertTrue(custom.previewSummary().contains("45s repeating"))

    // Backward clock jump (lockedUntil 24 hours in the future) is clamped to maxSeconds (45s)
    val now = 1_000_000L
    val farFuture = now + 86_400_000L
    assertEquals(45, AccountabilityAttemptLimiter.computeRemainingSeconds(farFuture, custom, now))

    // Disabling cooldown removes all delays immediately
    val disabled = custom.copy(enabled = false)
    assertEquals(0, disabled.delaySecondsForFailureCount(100))
    assertEquals(0, AccountabilityAttemptLimiter.computeRemainingSeconds(farFuture, disabled, now))
    val (stateAfterDisabled, delay) =
      AccountabilityAttemptLimiter.applyFailure(AccountabilityCooldownState(25, farFuture), disabled, now)
    assertEquals(0, delay)
    assertEquals(0, stateAfterDisabled.consecutiveFailures)
    assertEquals(0L, stateAfterDisabled.lockedUntilMillis)
  }

  @Test
  fun `cooldown duration formatting and unit conversion handle seconds minutes and 24h cap`() {
    assertEquals("45s", AccountabilityCooldownConfig.formatCooldownDuration(45))
    assertEquals("2m", AccountabilityCooldownConfig.formatCooldownDuration(120))
    assertEquals("1h", AccountabilityCooldownConfig.formatCooldownDuration(3_600))
    assertEquals("1h 30m 5s", AccountabilityCooldownConfig.formatCooldownDuration(5_405))
    assertEquals("24h", AccountabilityCooldownConfig.formatCooldownDuration(86_400))

    assertEquals(2 to CooldownTimeUnit.HOURS, AccountabilityCooldownConfig.decomposeToUnit(7_200))
    assertEquals(5 to CooldownTimeUnit.MINUTES, AccountabilityCooldownConfig.decomposeToUnit(300))
    assertEquals(75 to CooldownTimeUnit.SECONDS, AccountabilityCooldownConfig.decomposeToUnit(75))

    assertEquals(1, AccountabilityCooldownConfig.toClampedSeconds(0, CooldownTimeUnit.SECONDS))
    assertEquals(3_600, AccountabilityCooldownConfig.toClampedSeconds(60, CooldownTimeUnit.MINUTES))
    assertEquals(86_400, AccountabilityCooldownConfig.toClampedSeconds(48, CooldownTimeUnit.HOURS))
    assertEquals(86_400, AccountabilityCooldownConfig.toClampedSeconds(9_999, CooldownTimeUnit.MINUTES))
    assertEquals(86_400, AccountabilityCooldownConfig.toClampedSeconds(999_999, CooldownTimeUnit.SECONDS))
  }
}

package com.example

import com.example.data.AllowlistEnforcementAction
import com.example.data.AllowlistScope
import com.example.data.AppFilterMode
import com.example.data.AppListEntity
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import com.example.data.TimeFormatPreference
import com.example.domain.LockEvaluator
import com.example.domain.Weekday
import com.example.domain.formatMinutesAsTime
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockEvaluatorTest {

  private fun calendarAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Calendar =
    Calendar.getInstance().apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month)
      set(Calendar.DAY_OF_MONTH, day)
      set(Calendar.HOUR_OF_DAY, hour)
      set(Calendar.MINUTE, minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }

  @Test
  fun sameDayScheduleMatchesInsideWindowAndExcludesEndBoundary() {
    // 2026-11-14 is a Saturday
    val schedule =
      ScheduleEntity(
        id = 1,
        label = "Work",
        daysMask = Weekday.SATURDAY.bit,
        startMinutes = 9 * 60,
        endMinutes = 17 * 60,
        enabled = true,
      )

    assertFalse(LockEvaluator.isScheduleActiveAt(schedule, calendarAt(2026, Calendar.NOVEMBER, 14, 8, 59)))
    assertTrue(LockEvaluator.isScheduleActiveAt(schedule, calendarAt(2026, Calendar.NOVEMBER, 14, 9, 0)))
    assertTrue(LockEvaluator.isScheduleActiveAt(schedule, calendarAt(2026, Calendar.NOVEMBER, 14, 16, 59)))
    assertFalse(LockEvaluator.isScheduleActiveAt(schedule, calendarAt(2026, Calendar.NOVEMBER, 14, 17, 0)))
  }

  @Test
  fun midnightCrossingScheduleMatchesLateNightAndNextMorning() {
    // Enabled ONLY on Friday night 22:00 -> Saturday 07:00
    // 2026-11-13 = Friday, 2026-11-14 = Saturday
    val schedule =
      ScheduleEntity(
        id = 2,
        label = "Sleep",
        daysMask = Weekday.FRIDAY.bit,
        startMinutes = 22 * 60,
        endMinutes = 7 * 60,
        enabled = true,
      )

    assertFalse(LockEvaluator.isScheduleActiveAt(schedule, calendarAt(2026, Calendar.NOVEMBER, 13, 21, 59)))
    assertTrue(LockEvaluator.isScheduleActiveAt(schedule, calendarAt(2026, Calendar.NOVEMBER, 13, 22, 0)))
    assertTrue(LockEvaluator.isScheduleActiveAt(schedule, calendarAt(2026, Calendar.NOVEMBER, 14, 2, 30)))
    assertTrue(LockEvaluator.isScheduleActiveAt(schedule, calendarAt(2026, Calendar.NOVEMBER, 14, 6, 59)))
    assertFalse(LockEvaluator.isScheduleActiveAt(schedule, calendarAt(2026, Calendar.NOVEMBER, 14, 7, 0)))
    // Saturday night 22:30 should NOT be active because only Friday bit is set
    assertFalse(LockEvaluator.isScheduleActiveAt(schedule, calendarAt(2026, Calendar.NOVEMBER, 14, 22, 30)))
  }

  @Test
  fun lockNowTakesPriorityOverScheduleAllowlist() {
    val now = calendarAt(2026, Calendar.NOVEMBER, 14, 23, 0).timeInMillis
    val session =
      LockSessionEntity(
        endTimeMillis = now + 10 * 60_000L,
        startedAtMillis = now - 5 * 60_000L,
        durationMinutes = 15,
      )
    val schedule =
      ScheduleEntity(
        id = 3,
        label = "Night",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 22 * 60,
        endMinutes = 7 * 60,
        enabled = true,
      )

    val stateWithLockNow =
      LockEvaluator.evaluateActiveLock(session, listOf(schedule), now, separateAllowlists = true)
    assertTrue(stateWithLockNow.isLockNowActive)
    assertNotNull(stateWithLockNow.activeSchedule)
    assertEquals(AllowlistScope.LOCK_NOW, stateWithLockNow.effectiveAllowlistScope)

    val stateScheduleOnly =
      LockEvaluator.evaluateActiveLock(null, listOf(schedule), now, separateAllowlists = true)
    assertFalse(stateScheduleOnly.isLockNowActive)
    assertNotNull(stateScheduleOnly.activeSchedule)
    assertEquals(AllowlistScope.SCHEDULED, stateScheduleOnly.effectiveAllowlistScope)

    val stateSharedAllowlist =
      LockEvaluator.evaluateActiveLock(null, listOf(schedule), now, separateAllowlists = false)
    assertEquals(AllowlistScope.LOCK_NOW, stateSharedAllowlist.effectiveAllowlistScope)
  }

  @Test
  fun computeNextStartTimeFindsFutureOccurrence() {
    val now = calendarAt(2026, Calendar.NOVEMBER, 14, 8, 45).timeInMillis
    val schedule =
      ScheduleEntity(
        id = 4,
        label = "Evening",
        daysMask = Weekday.SATURDAY.bit,
        startMinutes = 22 * 60,
        endMinutes = 23 * 60,
        enabled = true,
      )

    val next = LockEvaluator.computeNextStartTimeMillis(schedule, now)
    assertNotNull(next)
    val expected = calendarAt(2026, Calendar.NOVEMBER, 14, 22, 0).timeInMillis
    assertEquals(expected, next)

    val disabledNext = LockEvaluator.computeNextStartTimeMillis(schedule.copy(enabled = false), now)
    assertNull(disabledNext)
  }

  @Test
  fun computeNextReminderTimeCalculatesExactLeadTimeAndSkipsPassedWindow() {
    // Saturday 2026-11-14 at 21:40, schedule starts at 22:00 with 15m reminder -> 21:45
    val beforeReminder = calendarAt(2026, Calendar.NOVEMBER, 14, 21, 40).timeInMillis
    val schedule =
      ScheduleEntity(
        id = 5,
        label = "Night",
        daysMask = Weekday.SATURDAY.bit,
        startMinutes = 22 * 60,
        endMinutes = 7 * 60,
        enabled = true,
        reminderMinutesBefore = 15,
      )

    val firstReminder = LockEvaluator.computeNextReminderTimeMillis(schedule, beforeReminder)
    assertEquals(calendarAt(2026, Calendar.NOVEMBER, 14, 21, 45).timeInMillis, firstReminder)

    // At 21:50, today's 21:45 reminder already passed -> should jump to next Saturday 2026-11-21 21:45
    val afterReminder = calendarAt(2026, Calendar.NOVEMBER, 14, 21, 50).timeInMillis
    val nextWeekReminder = LockEvaluator.computeNextReminderTimeMillis(schedule, afterReminder)
    assertEquals(calendarAt(2026, Calendar.NOVEMBER, 21, 21, 45).timeInMillis, nextWeekReminder)

    // Reminder = 0 or disabled -> null
    assertNull(LockEvaluator.computeNextReminderTimeMillis(schedule.copy(reminderMinutesBefore = 0), beforeReminder))
    assertNull(LockEvaluator.computeNextReminderTimeMillis(schedule.copy(enabled = false), beforeReminder))
  }

  @Test
  fun formatRemainingMillisFormatsSubDayAndMultiDayDurations() {
    val twoHoursFiveMinThreeSec = ((2L * 60L + 5L) * 60L + 3L) * 1000L
    assertEquals("2:05:03", com.example.domain.formatRemainingMillis(twoHoursFiveMinThreeSec))

    val twoDaysThreeHours = ((2L * 24L + 3L) * 60L * 60L) * 1000L
    assertEquals("2d 03:00:00", com.example.domain.formatRemainingMillis(twoDaysThreeHours))

    assertEquals("00:00", com.example.domain.formatRemainingMillis(0L))
  }

  @Test
  fun customScheduleAllowlistTakesPrecedenceOverGlobalScheduledScope() {
    val now = calendarAt(2026, Calendar.NOVEMBER, 14, 14, 0).timeInMillis
    val customSchedule =
      ScheduleEntity(
        id = 42L,
        label = "Deep Study",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 13 * 60,
        endMinutes = 16 * 60,
        enabled = true,
        useCustomAllowlist = true,
      )

    val stateScheduleOnly =
      LockEvaluator.evaluateActiveLock(
        lockSession = null,
        schedules = listOf(customSchedule),
        nowMillis = now,
        separateAllowlists = false,
      )
    assertTrue(stateScheduleOnly.isAnyLockActive)
    assertEquals(AllowlistScope.scheduleScopeKey(42L), stateScheduleOnly.effectiveAllowlistScopeKey)

    // Lock Now still overrides schedule allowlist
    val session =
      LockSessionEntity(
        endTimeMillis = now + 30 * 60_000L,
        startedAtMillis = now,
        durationMinutes = 30,
      )
    val stateWithLockNow =
      LockEvaluator.evaluateActiveLock(
        lockSession = session,
        schedules = listOf(customSchedule),
        nowMillis = now,
        separateAllowlists = true,
      )
    assertEquals(AllowlistScope.LOCK_NOW.storageKey, stateWithLockNow.effectiveAllowlistScopeKey)
  }

  @Test
  fun blocklistModeResolvesCorrectScopesForLockNowAndSchedules() {
    val now = calendarAt(2026, Calendar.NOVEMBER, 14, 15, 0).timeInMillis
    val session =
      LockSessionEntity(
        endTimeMillis = now + 20 * 60_000L,
        startedAtMillis = now,
        durationMinutes = 20,
      )
    val lockNowBlocklistState =
      LockEvaluator.evaluateActiveLock(
        lockSession = session,
        schedules = emptyList(),
        nowMillis = now,
        separateAllowlists = true,
        lockNowFilterMode = AppFilterMode.BLOCKLIST,
      )
    assertTrue(lockNowBlocklistState.isBlocklistMode)
    assertEquals(AllowlistScope.LOCK_NOW_BLOCKED, lockNowBlocklistState.effectiveAllowlistScope)
    assertEquals(
      AllowlistScope.LOCK_NOW_BLOCKED.storageKey,
      lockNowBlocklistState.effectiveAllowlistScopeKey,
    )

    val blockScheduleShared =
      ScheduleEntity(
        id = 11L,
        label = "Social Block",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 14 * 60,
        endMinutes = 17 * 60,
        enabled = true,
        useCustomAllowlist = false,
        isBlocklistMode = true,
      )
    val sharedScheduleState =
      LockEvaluator.evaluateActiveLock(
        lockSession = null,
        schedules = listOf(blockScheduleShared),
        nowMillis = now,
        separateAllowlists = true,
      )
    assertTrue(sharedScheduleState.isBlocklistMode)
    assertEquals(
      AllowlistScope.SCHEDULED_BLOCKED.storageKey,
      sharedScheduleState.effectiveAllowlistScopeKey,
    )

    val blockScheduleCustom = blockScheduleShared.copy(useCustomAllowlist = true)
    val customScheduleState =
      LockEvaluator.evaluateActiveLock(
        lockSession = null,
        schedules = listOf(blockScheduleCustom),
        nowMillis = now,
        separateAllowlists = false,
      )
    assertTrue(customScheduleState.isBlocklistMode)
    assertEquals(
      AllowlistScope.scheduleBlockedScopeKey(11L),
      customScheduleState.effectiveAllowlistScopeKey,
    )
  }

  @Test
  fun namedAppListsResolveSelectedDefaultAndOverrideForLockNowAndSchedules() {
    val now = calendarAt(2026, Calendar.NOVEMBER, 14, 15, 0).timeInMillis
    val workAllow = AppListEntity(id = 100L, name = "Work Only", isBlocklistMode = false)
    val socialBlock = AppListEntity(id = 200L, name = "No Socials", isBlocklistMode = true)
    val lists = listOf(workAllow, socialBlock)

    val scheduleUsingDefault =
      ScheduleEntity(
        id = 1L,
        label = "Default Schedule",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 14 * 60,
        endMinutes = 17 * 60,
        enabled = true,
        appListId = null,
      )
    val scheduleWithExplicitList = scheduleUsingDefault.copy(id = 2L, appListId = 200L)

    // Schedule without explicit list falls back to defaultAppListId
    val defaultResolved =
      LockEvaluator.evaluateActiveLock(
        lockSession = null,
        schedules = listOf(scheduleUsingDefault),
        nowMillis = now,
        appLists = lists,
        lockNowSelectedListId = 200L,
        defaultAppListId = 100L,
      )
    assertEquals(100L, defaultResolved.activeListId)
    assertEquals("Work Only", defaultResolved.activeListName)
    assertFalse(defaultResolved.isBlocklistMode)
    assertEquals(AllowlistScope.listScopeKey(100L), defaultResolved.effectiveAllowlistScopeKey)

    // Schedule with explicit list uses that list even when default is different
    val explicitResolved =
      LockEvaluator.evaluateActiveLock(
        lockSession = null,
        schedules = listOf(scheduleWithExplicitList),
        nowMillis = now,
        appLists = lists,
        lockNowSelectedListId = 100L,
        defaultAppListId = 100L,
      )
    assertEquals(200L, explicitResolved.activeListId)
    assertEquals("No Socials", explicitResolved.activeListName)
    assertTrue(explicitResolved.isBlocklistMode)
    assertEquals(AllowlistScope.listScopeKey(200L), explicitResolved.effectiveAllowlistScopeKey)

    // Lock Now selects lockNowSelectedListId and overrides active schedule
    val session =
      LockSessionEntity(
        endTimeMillis = now + 15 * 60_000L,
        startedAtMillis = now,
        durationMinutes = 15,
      )
    val lockNowResolved =
      LockEvaluator.evaluateActiveLock(
        lockSession = session,
        schedules = listOf(scheduleUsingDefault),
        nowMillis = now,
        appLists = lists,
        lockNowSelectedListId = 200L,
        defaultAppListId = 100L,
      )
    assertTrue(lockNowResolved.isLockNowActive)
    assertEquals(200L, lockNowResolved.activeListId)
    assertEquals("No Socials", lockNowResolved.activeListName)
    assertTrue(lockNowResolved.isBlocklistMode)
    assertEquals(AllowlistScope.listScopeKey(200L), lockNowResolved.effectiveAllowlistScopeKey)
  }

  @Test
  fun computeActiveScheduleRemainingMillisHandlesSameDayAndOvernightSchedules() {
    val sameDay =
      ScheduleEntity(
        id = 1L,
        label = "Afternoon",
        daysMask = Weekday.SATURDAY.bit,
        startMinutes = 14 * 60,
        endMinutes = 16 * 60,
        enabled = true,
      )
    val nowSameDay = calendarAt(2026, Calendar.NOVEMBER, 14, 15, 15).timeInMillis
    assertEquals(45 * 60_000L, LockEvaluator.computeActiveScheduleRemainingMillis(sameDay, nowSameDay))

    val overnight =
      ScheduleEntity(
        id = 2L,
        label = "Night",
        daysMask = Weekday.FRIDAY.bit,
        startMinutes = 22 * 60,
        endMinutes = 7 * 60,
        enabled = true,
      )
    val fridayNight = calendarAt(2026, Calendar.NOVEMBER, 13, 23, 30).timeInMillis
    assertEquals(
      (7 * 60 + 30) * 60_000L,
      LockEvaluator.computeActiveScheduleRemainingMillis(overnight, fridayNight),
    )

    val saturdayEarlyMorning = calendarAt(2026, Calendar.NOVEMBER, 14, 5, 45).timeInMillis
    assertEquals(
      75 * 60_000L,
      LockEvaluator.computeActiveScheduleRemainingMillis(overnight, saturdayEarlyMorning),
    )
  }

  @Test
  fun multiDayScheduleSpansAcrossExtraDaysAndPausesWhenDisabled() {
    // 2026-11-13 = Friday 18:00 -> base overnight 16h (to Sat 10:00) + 1 extraDay = Sunday 10:00 (40h)
    val oneExtraDay =
      ScheduleEntity(
        id = 98L,
        label = "Weekend Overnight",
        daysMask = Weekday.FRIDAY.bit,
        startMinutes = 18 * 60,
        endMinutes = 10 * 60,
        extraDays = 1,
        enabled = true,
      )
    assertTrue(oneExtraDay.isMultiDay)
    assertEquals(40 * 60, LockEvaluator.totalDurationMinutes(oneExtraDay))
    assertTrue(
      LockEvaluator.isScheduleActiveAt(
        oneExtraDay,
        calendarAt(2026, Calendar.NOVEMBER, 15, 9, 59),
        allowExtendedLockDuration = true,
      )
    )
    assertFalse(
      LockEvaluator.isScheduleActiveAt(
        oneExtraDay,
        calendarAt(2026, Calendar.NOVEMBER, 15, 10, 0),
        allowExtendedLockDuration = true,
      )
    )

    // Friday 18:00 -> base 16h + 2 extraDays = Monday 2026-11-16 10:00 (64h total)
    val multiDay = oneExtraDay.copy(id = 99L, label = "Long Retreat", extraDays = 2)
    assertTrue(multiDay.isMultiDay)
    assertEquals(64 * 60, LockEvaluator.totalDurationMinutes(multiDay))

    val fridayEvening = calendarAt(2026, Calendar.NOVEMBER, 13, 18, 0)
    val saturdayNoon = calendarAt(2026, Calendar.NOVEMBER, 14, 12, 0)
    val sundayMorning = calendarAt(2026, Calendar.NOVEMBER, 15, 9, 59)
    val mondayMorning = calendarAt(2026, Calendar.NOVEMBER, 16, 9, 59)
    val mondayAtEnd = calendarAt(2026, Calendar.NOVEMBER, 16, 10, 0)

    assertTrue(LockEvaluator.isScheduleActiveAt(multiDay, fridayEvening, allowExtendedLockDuration = true))
    assertTrue(LockEvaluator.isScheduleActiveAt(multiDay, saturdayNoon, allowExtendedLockDuration = true))
    assertTrue(LockEvaluator.isScheduleActiveAt(multiDay, sundayMorning, allowExtendedLockDuration = true))
    assertTrue(LockEvaluator.isScheduleActiveAt(multiDay, mondayMorning, allowExtendedLockDuration = true))
    assertFalse(LockEvaluator.isScheduleActiveAt(multiDay, mondayAtEnd, allowExtendedLockDuration = true))

    // Note: when startMinutes <= endMinutes, e.g., Friday 09:00 -> 17:00 with extraDays = 1 => Saturday 17:00
    val morningStartMulti =
      ScheduleEntity(
        id = 100L,
        label = "Two-Day Sprint",
        daysMask = Weekday.FRIDAY.bit,
        startMinutes = 9 * 60,
        endMinutes = 17 * 60,
        extraDays = 1,
        enabled = true,
      )
    assertEquals(32 * 60, LockEvaluator.totalDurationMinutes(morningStartMulti))
    assertTrue(
      LockEvaluator.isScheduleActiveAt(
        morningStartMulti,
        calendarAt(2026, Calendar.NOVEMBER, 14, 16, 59),
        allowExtendedLockDuration = true,
      )
    )
    assertFalse(
      LockEvaluator.isScheduleActiveAt(
        morningStartMulti,
        calendarAt(2026, Calendar.NOVEMBER, 14, 17, 0),
        allowExtendedLockDuration = true,
      )
    )

    val expectedEnd = calendarAt(2026, Calendar.NOVEMBER, 14, 17, 0).timeInMillis
    assertEquals(
      expectedEnd,
      LockEvaluator.computeActiveScheduleEndTimeMillis(
        morningStartMulti,
        calendarAt(2026, Calendar.NOVEMBER, 13, 12, 0).timeInMillis,
        allowExtendedLockDuration = true,
      ),
    )
    assertEquals(
      29 * 60 * 60_000L,
      LockEvaluator.computeActiveScheduleRemainingMillis(
        morningStartMulti,
        calendarAt(2026, Calendar.NOVEMBER, 13, 12, 0).timeInMillis,
        allowExtendedLockDuration = true,
      ),
    )

    // When multi-day locks are disabled, multi-day schedule is completely inactive & unscheduled
    assertFalse(
      LockEvaluator.isScheduleActiveAt(multiDay, saturdayNoon, allowExtendedLockDuration = false)
    )
    assertNull(
      LockEvaluator.computeNextStartTimeMillis(
        multiDay,
        calendarAt(2026, Calendar.NOVEMBER, 13, 10, 0).timeInMillis,
        allowExtendedLockDuration = false,
      )
    )
    assertNull(
      LockEvaluator.computeNextReminderTimeMillis(
        multiDay.copy(reminderMinutesBefore = 15),
        calendarAt(2026, Calendar.NOVEMBER, 13, 10, 0).timeInMillis,
        allowExtendedLockDuration = false,
      )
    )
    val evaluatedDisabled =
      LockEvaluator.evaluateActiveLock(
        lockSession = null,
        schedules = listOf(multiDay),
        nowMillis = saturdayNoon.timeInMillis,
        allowExtendedLockDuration = false,
      )
    assertFalse(evaluatedDisabled.isAnyLockActive)
    assertNull(evaluatedDisabled.activeSchedule)
  }

  @Test
  fun screenLockModeActiveIsTrueForAllowlistAndFalseForBlocklistOrIdle() {
    val now = calendarAt(2026, Calendar.NOVEMBER, 14, 15, 0).timeInMillis
    val session =
      LockSessionEntity(
        endTimeMillis = now + 15 * 60_000L,
        startedAtMillis = now,
        durationMinutes = 15,
      )
    val allowList = AppListEntity(id = 10L, name = "Focus", isBlocklistMode = false)
    val blockList = AppListEntity(id = 20L, name = "Block", isBlocklistMode = true)

    val idleState = LockEvaluator.evaluateActiveLock(null, emptyList(), now)
    assertFalse(idleState.isAnyLockActive)
    assertFalse(idleState.isScreenLockModeActive)

    val allowState =
      LockEvaluator.evaluateActiveLock(
        lockSession = session,
        schedules = emptyList(),
        nowMillis = now,
        appLists = listOf(allowList, blockList),
        lockNowSelectedListId = 10L,
      )
    assertTrue(allowState.isAnyLockActive)
    assertFalse(allowState.isBlocklistMode)
    assertTrue(allowState.isScreenLockModeActive)

    val blockState =
      LockEvaluator.evaluateActiveLock(
        lockSession = session,
        schedules = emptyList(),
        nowMillis = now,
        appLists = listOf(allowList, blockList),
        lockNowSelectedListId = 20L,
      )
    assertTrue(blockState.isAnyLockActive)
    assertTrue(blockState.isBlocklistMode)
    assertFalse(blockState.isScreenLockModeActive)
  }

  @Test
  fun changelogCatalogIncludesLatestVersionAndDefaultsMatchRequirements() {
    val entries = com.example.domain.ChangelogCatalog.entries
    assertEquals(31, entries.size)
    assertEquals(entries.size, entries.map { it.versionLabel }.toSet().size)
    assertTrue(entries.all { it.versionLabel.matches(Regex("v\\d+\\.\\d+\\.\\d+(-[a-z0-9]+)?")) })
    assertTrue(entries.all { it.dateLabel.isNotBlank() && it.highlights.isNotEmpty() })

    val latest = entries.first()
    assertEquals("v3.3.0-pre", latest.versionLabel)
    assertTrue(latest.isLatest)
    assertEquals(1, entries.count { it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v3.2.3-pre" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v3.2.2-pre" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v3.2.1-pre" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v3.2.0-pre" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v3.0.0" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v2.4.0" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v2.3.0" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v2.2.0" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v2.1.0" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v2.0.0" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v1.13.0" && !it.isLatest })
    assertTrue(entries.any { it.versionLabel == "v1.12.0" && !it.isLatest })
    assertEquals("v0.1.0", entries.last().versionLabel)

    assertEquals(entries.size, com.example.domain.ChangelogCatalog.filterEntries("   ").size)
    assertTrue(
      com.example.domain.ChangelogCatalog.filterEntries("v1.13.0").any {
        it.versionLabel == "v1.13.0"
      }
    )
    assertTrue(
      com.example.domain.ChangelogCatalog.filterEntries("sith icon").any {
        it.versionLabel == "v2.1.0"
      }
    )
    assertTrue(com.example.domain.ChangelogCatalog.filterEntries("nonexistent_xyz_token").isEmpty())

    assertEquals(
      0,
      ScheduleEntity(
        label = "Test",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 9 * 60,
        endMinutes = 17 * 60,
      ).reminderMinutesBefore,
    )
    val defaultPrefs = com.example.data.VaultLockPreferences()
    assertTrue(defaultPrefs.settingsPageBlockerReturnToSettings)
    assertFalse(defaultPrefs.floatingDrawerButtonEnabled)
    assertFalse(defaultPrefs.allowUnprotectedBlockedPopupDeactivate)
    assertEquals(TimeFormatPreference.SYSTEM, defaultPrefs.timeFormatPreference)
    assertEquals(14, defaultPrefs.usageBaselineWindowDays)
    assertEquals(0L, defaultPrefs.usageTrackingResetAtMillis)
    assertEquals(7, defaultPrefs.statsUsageRangeDays)
    assertEquals(7, defaultPrefs.statsChartDays)
    assertFalse(defaultPrefs.themedAppIconEnabled)
    assertEquals(null, defaultPrefs.customAppIconKey)
    assertTrue(defaultPrefs.extendActiveLockEnabled)
    assertTrue(defaultPrefs.extendActiveLockRequireUnlocked)
    assertTrue(defaultPrefs.strictNoCancelFeatureEnabled)
    assertFalse(defaultPrefs.dailyLaunchLimitsFeatureEnabled)
    assertFalse(defaultPrefs.autoBlockNewInstallsEnabled)
    assertFalse(defaultPrefs.appOpenBiometricLockEnabled)
    assertEquals(10, defaultPrefs.lockEventLogLimit)
    assertEquals(AllowlistEnforcementAction.LOCK_SCREEN, defaultPrefs.allowlistEnforcementAction)
    assertEquals(
      com.example.data.BlocklistBlockAction.FULLSCREEN_POPUP,
      com.example.data.BlocklistBlockAction.fromStorageKey(null),
    )
    assertEquals(
      com.example.data.BlocklistBlockAction.FULLSCREEN_POPUP,
      defaultPrefs.blocklistBlockAction,
    )
    assertEquals(
      com.example.data.DrawerAccessMode.NOTIFICATION_ONLY,
      com.example.data.DrawerAccessMode.fromStorageKey(null),
    )
    assertEquals(
      com.example.data.DrawerAccessMode.NOTIFICATION_ONLY,
      defaultPrefs.drawerAccessMode,
    )
    assertTrue(com.example.data.DrawerAccessMode.NOTIFICATION_ONLY.showsNotificationDrawerShortcut)
    assertFalse(com.example.data.DrawerAccessMode.NOTIFICATION_ONLY.showsFloatingButton)
    assertFalse(com.example.data.DrawerAccessMode.FLOATING_BUTTON_ONLY.showsNotificationDrawerShortcut)
    assertTrue(com.example.data.DrawerAccessMode.FLOATING_BUTTON_ONLY.showsFloatingButton)
    assertTrue(com.example.data.DrawerAccessMode.BOTH.showsNotificationDrawerShortcut)
    assertTrue(com.example.data.DrawerAccessMode.BOTH.showsFloatingButton)
  }

  @Test
  fun resolveUniqueScheduleNameNumbersBlankAndDuplicateCustomNames() {
    val existing =
      listOf(
        ScheduleEntity(
          id = 1L,
          label = "Schedule",
          daysMask = Weekday.ALL_DAYS_MASK,
          startMinutes = 9 * 60,
          endMinutes = 17 * 60,
        ),
        ScheduleEntity(
          id = 2L,
          label = "Schedule (2)",
          daysMask = Weekday.ALL_DAYS_MASK,
          startMinutes = 9 * 60,
          endMinutes = 17 * 60,
        ),
        ScheduleEntity(
          id = 3L,
          label = "Work",
          daysMask = Weekday.WEEKDAYS_MASK,
          startMinutes = 9 * 60,
          endMinutes = 17 * 60,
        ),
      )

    assertEquals(
      "Schedule (3)",
      LockEvaluator.resolveUniqueScheduleName("", existing),
    )
    assertEquals(
      "schedule (3)",
      LockEvaluator.resolveUniqueScheduleName("schedule", existing),
    )
    assertEquals(
      "Work (2)",
      LockEvaluator.resolveUniqueScheduleName("Work", existing),
    )
    assertEquals(
      "work (2)",
      LockEvaluator.resolveUniqueScheduleName("work", existing),
    )
    assertEquals(
      "Work",
      LockEvaluator.resolveUniqueScheduleName("Work", existing, excludeScheduleId = 3L),
    )
    assertEquals(
      "Deep Study",
      LockEvaluator.resolveUniqueScheduleName("Deep Study", existing),
    )
  }

  @Test
  fun formatMinutesAsTimeAndScheduleUntilSupport12hAnd24h() {
    assertEquals("12:00 AM", formatMinutesAsTime(0, is24Hour = false))
    assertEquals("00:00", formatMinutesAsTime(0, is24Hour = true))
    assertEquals("9:05 PM", formatMinutesAsTime(21 * 60 + 5, is24Hour = false))
    assertEquals("21:05", formatMinutesAsTime(21 * 60 + 5, is24Hour = true))

    val schedule =
      ScheduleEntity(
        id = 10L,
        label = "Evening",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 19 * 60,
        endMinutes = 21 * 60 + 30,
      )
    assertEquals(
      "Until 9:30 PM",
      LockEvaluator.formatScheduleActiveUntilLabel(schedule, is24Hour = false),
    )
    assertEquals(
      "Until 21:30",
      LockEvaluator.formatScheduleActiveUntilLabel(schedule, is24Hour = true),
    )
  }

  @Test
  fun expiringLockNowSeamlesslyHandsOverToOverlappingActiveSchedule() {
    val beforeEnd = calendarAt(2026, Calendar.NOVEMBER, 14, 15, 30).timeInMillis
    val lockNowEnd = beforeEnd + 10 * 60_000L
    val afterLockNowEnd = lockNowEnd + 1_000L

    val lockSession =
      LockSessionEntity(
        endTimeMillis = lockNowEnd,
        startedAtMillis = beforeEnd - 5 * 60_000L,
        durationMinutes = 15,
      )
    val overlappingSchedule =
      ScheduleEntity(
        id = 5L,
        label = "Afternoon Focus",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 15 * 60,
        endMinutes = 17 * 60,
        enabled = true,
        appListId = 10L,
      )
    val allowList = AppListEntity(id = 10L, name = "Focus Allowlist", isBlocklistMode = false)
    val blockList = AppListEntity(id = 20L, name = "Quick Blocklist", isBlocklistMode = true)

    val duringOverlap =
      LockEvaluator.evaluateActiveLock(
        lockSession = lockSession,
        schedules = listOf(overlappingSchedule),
        nowMillis = beforeEnd,
        appLists = listOf(allowList, blockList),
        lockNowSelectedListId = 20L,
      )
    assertTrue(duringOverlap.isLockNowActive)
    assertEquals(5L, duringOverlap.activeSchedule?.id)
    assertTrue(duringOverlap.isBlocklistMode)
    assertFalse(duringOverlap.isScreenLockModeActive)

    val afterLockNowExpires =
      LockEvaluator.evaluateActiveLock(
        lockSession = lockSession,
        schedules = listOf(overlappingSchedule),
        nowMillis = afterLockNowEnd,
        appLists = listOf(allowList, blockList),
        lockNowSelectedListId = 20L,
      )
    assertFalse(afterLockNowExpires.isLockNowActive)
    assertEquals(5L, afterLockNowExpires.activeSchedule?.id)
    assertTrue(afterLockNowExpires.isAnyLockActive)
    assertFalse(afterLockNowExpires.isBlocklistMode)
    assertTrue(afterLockNowExpires.isScreenLockModeActive)
    assertEquals(10L, afterLockNowExpires.activeListId)
  }

  @Test
  fun vacationPauseDateBoundsSkipNextAndStrictActionOverrideWorkAccurately() {
    val satDay = calendarAt(2026, Calendar.NOVEMBER, 14, 14, 0)
    val satEpochDay = LockEvaluator.epochDayForMillis(satDay.timeInMillis, satDay.timeZone)
    val bounded =
      ScheduleEntity(
        id = 71L,
        label = "Exam Prep",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 9 * 60,
        endMinutes = 17 * 60,
        enabled = true,
        startDateEpochDay = satEpochDay,
        endDateEpochDay = satEpochDay + 1L,
        allowlistActionOverride = AllowlistEnforcementAction.OPEN_DRAWER.storageKey,
      )

    // Before start date -> inactive; on start date -> active; 2 days later -> inactive
    assertFalse(
      LockEvaluator.isScheduleActiveAt(bounded, calendarAt(2026, Calendar.NOVEMBER, 13, 14, 0))
    )
    assertTrue(LockEvaluator.isScheduleActiveAt(bounded, satDay))
    assertFalse(
      LockEvaluator.isScheduleActiveAt(bounded, calendarAt(2026, Calendar.NOVEMBER, 16, 14, 0))
    )

    // Vacation pause suppresses schedule while active, resumes after pause expires
    assertFalse(
      LockEvaluator.isScheduleActiveAt(
        bounded,
        satDay,
        vacationPauseUntilMillis = satDay.timeInMillis + 60_000L,
      )
    )
    assertTrue(
      LockEvaluator.isScheduleActiveAt(
        bounded,
        satDay,
        vacationPauseUntilMillis = satDay.timeInMillis - 60_000L,
      )
    )

    // Skip Next Occurrence suppresses Saturday 9:00..17:00 window when skipUntilMillis covers Sat 17:00
    val skippedSchedule =
      bounded.copy(skipUntilMillis = calendarAt(2026, Calendar.NOVEMBER, 14, 17, 0).timeInMillis)
    assertFalse(LockEvaluator.isScheduleActiveAt(skippedSchedule, satDay))
    assertTrue(
      LockEvaluator.isScheduleActiveAt(skippedSchedule, calendarAt(2026, Calendar.NOVEMBER, 15, 10, 0))
    )

    // Resolved allowlist action uses schedule override when set, otherwise global default
    val strictSession =
      LockSessionEntity(
        endTimeMillis = satDay.timeInMillis + 30 * 60_000L,
        startedAtMillis = satDay.timeInMillis,
        durationMinutes = 30,
        isStrictNoCancel = true,
      )
    val stateWithLockNow =
      LockEvaluator.evaluateActiveLock(
        lockSession = strictSession,
        schedules = listOf(bounded),
        nowMillis = satDay.timeInMillis,
      )
    assertTrue(stateWithLockNow.isStrictNoCancel)
    assertEquals(
      AllowlistEnforcementAction.OPEN_DRAWER,
      stateWithLockNow.resolvedAllowlistAction(AllowlistEnforcementAction.LOCK_SCREEN),
    )

    val stateWithoutOverride =
      LockEvaluator.evaluateActiveLock(
        lockSession = strictSession,
        schedules = listOf(bounded.copy(allowlistActionOverride = null)),
        nowMillis = satDay.timeInMillis,
      )
    assertEquals(
      AllowlistEnforcementAction.LOCKED_POPUP_AND_DRAWER,
      stateWithoutOverride.resolvedAllowlistAction(AllowlistEnforcementAction.LOCKED_POPUP_AND_DRAWER),
    )
  }
}

package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppListEntity
import com.example.data.AppListMode
import com.example.data.DailyAppUsageEntity
import com.example.data.ExpansionStore
import com.example.data.MutedNotificationRecord
import com.example.data.UserPreferencesRepository
import com.example.domain.FocusStatsCalculator
import com.example.domain.FocusStatsExpansion
import com.example.domain.QrCodeCodec
import com.example.domain.UsageBudgetEvaluator
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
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
class V24ExpansionTest {

  @Test
  fun usageBudgetEvaluatorRespectsResetHourLaunchLimitAndPauseMode() {
    val utc = TimeZone.getTimeZone("UTC")
    val beforeReset =
      Calendar.getInstance(utc).run {
        clear()
        set(2026, Calendar.DECEMBER, 11, 3, 30)
        timeInMillis
      }
    val afterReset =
      Calendar.getInstance(utc).run {
        clear()
        set(2026, Calendar.DECEMBER, 11, 5, 0)
        timeInMillis
      }
    assertEquals("2026-12-10", UsageBudgetEvaluator.budgetDayKey(beforeReset, resetHour = 4, timeZone = utc))
    assertEquals("2026-12-11", UsageBudgetEvaluator.budgetDayKey(afterReset, resetHour = 4, timeZone = utc))

    val pauseList =
      AppListEntity(
        id = 10L,
        name = "Mindful Video",
        listMode = AppListMode.PAUSE_TO_OPEN.storageKey,
        dailyBudgetMinutes = 30,
        dailyLaunchLimit = 3,
        maxMinutesPerLaunch = 10,
      )

    // With launch limits OFF, 3 launches do NOT trigger launchLimitExceeded; pause IS required
    val pauseEval =
      UsageBudgetEvaluator.evaluatePackageForList(
        packageName = "com.google.android.youtube",
        list = pauseList,
        isPackageInList = true,
        usageTodayMillis = 10 * 60_000L,
        usageRecord = DailyAppUsageEntity("com.google.android.youtube", "2026-12-11", 10 * 60_000L, launchCount = 3),
        launchLimitsFeatureEnabled = false,
        nowMillis = afterReset,
        pauseGrantedUntilMillis = 0L,
      )
    assertFalse(pauseEval.isBlockedNow)
    assertFalse(pauseEval.isLaunchLimitExceeded)
    assertTrue(pauseEval.isPauseRequired)

    // With launch limits ON, 3 launches hit the dailyLaunchLimit
    val limitEval =
      UsageBudgetEvaluator.evaluatePackageForList(
        packageName = "com.google.android.youtube",
        list = pauseList,
        isPackageInList = true,
        usageTodayMillis = 10 * 60_000L,
        usageRecord = DailyAppUsageEntity("com.google.android.youtube", "2026-12-11", 10 * 60_000L, launchCount = 3),
        launchLimitsFeatureEnabled = true,
        nowMillis = afterReset,
      )
    assertTrue(limitEval.isBlockedNow)
    assertTrue(limitEval.isLaunchLimitExceeded)
    assertFalse(limitEval.isPauseRequired)

    // With active pause grant and usage below budget, pause is not required
    val grantedEval =
      UsageBudgetEvaluator.evaluatePackageForList(
        packageName = "com.google.android.youtube",
        list = pauseList,
        isPackageInList = true,
        usageTodayMillis = 5 * 60_000L,
        usageRecord = DailyAppUsageEntity("com.google.android.youtube", "2026-12-11", 5 * 60_000L, launchCount = 1),
        launchLimitsFeatureEnabled = true,
        nowMillis = afterReset,
        pauseGrantedUntilMillis = afterReset + 5 * 60_000L,
      )
    assertFalse(grantedEval.isBlockedNow)
    assertFalse(grantedEval.isPauseRequired)
  }

  @Test
  fun focusStatsExpansionComputesHeatMapGridAndPersonalRecords() {
    val utc = TimeZone.getTimeZone("UTC")
    val now =
      Calendar.getInstance(utc).run {
        clear()
        set(2026, Calendar.DECEMBER, 11, 12, 0) // Friday
        timeInMillis
      }
    val dayStats =
      listOf(
        com.example.data.LockDayStatEntity("2026-12-09", lockedMillis = 25 * 60_000L, completedSessions = 1, blockedAttempts = 2, hadLockSuccess = true),
        com.example.data.LockDayStatEntity("2026-12-10", lockedMillis = 90 * 60_000L, completedSessions = 2, blockedAttempts = 4, hadLockSuccess = true),
        com.example.data.LockDayStatEntity("2026-12-11", lockedMillis = 260 * 60_000L, completedSessions = 3, blockedAttempts = 20, hadLockSuccess = true),
      )
    val summary = FocusStatsCalculator.computeSummary(dayStats, emptyList(), nowMillis = now, timeZone = utc)
    val records = FocusStatsExpansion.computePersonalRecords(dayStats, summary)

    assertEquals(260L, records.longestSingleDayMinutes)
    assertEquals(3, records.longestStreakDays)
    assertTrue(records.unlockedMilestones.contains("First Lock Day"))
    assertTrue(records.unlockedMilestones.contains("5h Deep Focus"))
    assertTrue(records.unlockedMilestones.contains("3-Day Streak"))
    assertTrue(records.unlockedMilestones.contains("4h Single Day"))
    assertTrue(records.unlockedMilestones.contains("25 Distractions Blocked"))

    val weeks = FocusStatsExpansion.buildRollingHeatMapWeeks(dayStats, weeks = 12, nowMillis = now, timeZone = utc)
    assertEquals(12, weeks.size)
    assertTrue(weeks.all { it.size == 7 })
    val flatCells = weeks.flatten()
    // Saturday & Sunday of the current week should be future relative to Friday 2026-12-11
    assertEquals(2, flatCells.count { it.isFuture })
    assertEquals(1, flatCells.first { it.dayKey == "2026-12-09" }.intensityLevel)
    assertEquals(2, flatCells.first { it.dayKey == "2026-12-10" }.intensityLevel)
    assertEquals(3, flatCells.first { it.dayKey == "2026-12-11" }.intensityLevel)
  }

  @Test
  fun partnerNfcQrTokensVerifyWithCooldownAndBufferMutedNotifications() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefsRepo = UserPreferencesRepository(context)
    val store = ExpansionStore(context, prefsRepo)

    // Bind NFC chip UID and verify match vs mismatch
    store.bindAccountabilityNfcTag("04:ab:cd:12".replace(":", ""))
    assertNull(store.verifyAccountabilityNfcOrQrWithCooldown("04abcd12", isNfc = true, nowMillis = 1_000_000L))
    assertNotNull(store.verifyAccountabilityNfcOrQrWithCooldown("DEADBEEF", isNfc = true, nowMillis = 1_001_000L))

    // Generate Partner QR key token, encode bitmap, and verify matching token vs revoked token
    val token = store.generateAccountabilityQrToken()
    assertTrue(token.startsWith("allagi://key/acc-"))
    assertNotNull(QrCodeCodec.encodeToBitmap(token, 128))
    assertNull(store.verifyAccountabilityNfcOrQrWithCooldown(token, isNfc = false, nowMillis = 1_002_000L))
    store.revokeAccountabilityQrToken()
    assertNotNull(store.verifyAccountabilityNfcOrQrWithCooldown(token, isNfc = false, nowMillis = 1_003_000L))

    // Notification muting held queue buffers & drains atomically on unlock
    store.clearHeldMutedNotifications()
    store.addHeldMutedNotification(
      MutedNotificationRecord(
        key = "k1",
        packageName = "com.example.chat",
        appName = "Chat",
        title = "Alex",
        text = "Hey, check this out",
        postTimeMillis = 5_000L,
      )
    )
    store.addHeldMutedNotification(
      MutedNotificationRecord(
        key = "k2",
        packageName = "com.example.mail",
        appName = "Mail",
        title = "Update",
        text = "Weekly summary",
        postTimeMillis = 6_000L,
      )
    )
    val drained = store.consumeMutedNotifications()
    assertEquals(2, drained.size)
    assertEquals("Alex", drained[0].title)
    assertTrue(store.getHeldMutedNotifications().isEmpty())
  }
}

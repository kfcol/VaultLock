package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.LockLogSessionEntity
import com.example.data.LockSessionEntity
import com.example.data.ScheduleEntity
import com.example.data.UserPreferencesRepository
import com.example.data.VaultLockDatabase
import com.example.data.VaultLockRepository
import com.example.domain.ActiveLockState
import com.example.domain.Weekday
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LockEventLogTest {

  @Test
  fun `lock event log keeps only 10 most recent sessions and cascades events on prune and clear`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, VaultLockDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val prefsRepo = UserPreferencesRepository(context)
      val repo = VaultLockRepository(db.vaultLockDao(), prefsRepo)

      try {
        val baseTime = 1_700_000_000_000L
        for (idx in 1..12) {
          val startedAt = baseTime + idx * 100_000L
          val lockSession =
            LockSessionEntity(
              id = LockSessionEntity.SINGLETON_ID,
              startedAtMillis = startedAt,
              endTimeMillis = startedAt + 15 * 60_000L,
              durationMinutes = 15,
            )
          val activeState =
            ActiveLockState(
              isLockNowActive = true,
              lockNowEndTimeMillis = lockSession.endTimeMillis,
              activeListName = "Focus #$idx",
            )
          repo.recordLockLogTrigger(
            activeState = activeState,
            lockSession = lockSession,
            triggerKind = VaultLockRepository.LOG_TRIGGER_DISALLOWED_APP,
            sourceEvent = VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED,
            triggerPackage = "com.example.distraction$idx",
            triggerAppLabel = "Distraction $idx",
            enforcementAction = "Screen Locked",
            detail = "Attempt #$idx",
            nowMillis = startedAt + 5_000L,
          )
          repo.clearLockNowSession(
            endReason = "Ended #$idx",
            nowMillis = startedAt + 10_000L,
          )
        }

        val logged = repo.observeRecentLockLogSessions().first()
        assertEquals(10, logged.size)
        // Sorted newest-first: session 12 down to session 3
        assertEquals("Focus #12", logged.first().session.listName)
        assertEquals("Ended #12", logged.first().session.endReason)
        assertEquals("Focus #3", logged.last().session.listName)
        assertTrue(logged.none { it.session.listName == "Focus #1" || it.session.listName == "Focus #2" })

        val newestEvents = logged.first().events
        assertTrue(newestEvents.any { it.triggerKind == VaultLockRepository.LOG_TRIGGER_SESSION_STARTED })
        assertTrue(
          newestEvents.any {
            it.triggerKind == VaultLockRepository.LOG_TRIGGER_DISALLOWED_APP &&
              it.triggerPackage == "com.example.distraction12" &&
              it.triggerAppLabel == "Distraction 12"
          }
        )
        assertTrue(newestEvents.any { it.triggerKind == VaultLockRepository.LOG_TRIGGER_SESSION_ENDED })

        repo.clearLockLog()
        assertTrue(repo.observeRecentLockLogSessions().first().isEmpty())
      } finally {
        db.close()
      }
    }

  @Test
  fun `lock event log differentiates Lock Now and Scheduled sessions cleanly`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, VaultLockDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val prefsRepo = UserPreferencesRepository(context)
      val repo = VaultLockRepository(db.vaultLockDao(), prefsRepo)

      try {
        val schedule =
          ScheduleEntity(
            id = 77L,
            label = "Deep Work",
            daysMask = Weekday.ALL_DAYS_MASK,
            startMinutes = 9 * 60,
            endMinutes = 12 * 60,
            enabled = true,
          )
        val schedState =
          ActiveLockState(
            activeSchedule = schedule,
            activeListName = "Work Essentials",
          )
        repo.recordLockLogTrigger(
          activeState = schedState,
          lockSession = null,
          triggerKind = VaultLockRepository.LOG_TRIGGER_HOME_SCREEN,
          sourceEvent = VaultLockRepository.LOG_SOURCE_WINDOW_STATE_CHANGED,
          triggerPackage = "com.android.launcher",
          triggerAppLabel = "Home Launcher",
          enforcementAction = "Screen Locked",
          detail = "Returned to Home screen",
          nowMillis = 2_000_000L,
        )
        repo.syncClosedLogSessionsIfIdle(
          activeState = ActiveLockState(),
          endReason = "Schedule Window Ended",
          nowMillis = 2_050_000L,
        )

        val lockSession =
          LockSessionEntity(
            startedAtMillis = 3_000_000L,
            endTimeMillis = 3_900_000L,
            durationMinutes = 15,
          )
        repo.ensureLockLogSessionActive(
          activeState = ActiveLockState(isLockNowActive = true, lockNowEndTimeMillis = 3_900_000L),
          lockSession = lockSession,
          sourceEvent = VaultLockRepository.LOG_SOURCE_USER_ACTION,
          nowMillis = 3_000_000L,
        )

        val sessions = repo.observeRecentLockLogSessions().first()
        assertEquals(2, sessions.size)
        val latest = sessions[0].session
        val older = sessions[1].session
        assertEquals(LockLogSessionEntity.TYPE_LOCK_NOW, latest.sessionType)
        assertNull(latest.endedAtMillis)
        assertEquals(LockLogSessionEntity.TYPE_SCHEDULED, older.sessionType)
        assertEquals("Deep Work", older.sessionTitle)
        assertNotNull(older.endedAtMillis)
        assertEquals("Schedule Window Ended", older.endReason)
      } finally {
        db.close()
      }
    }
}

package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ScheduleEntity
import com.example.data.UserPreferencesRepository
import com.example.data.VaultLockDatabase
import com.example.data.VaultLockRepository
import com.example.domain.DeactivationPasswordHelper
import com.example.domain.Weekday
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeactivationPasswordTest {

  @Test
  fun `hash and verify succeeds for matching password`() {
    val (salt, hash) = DeactivationPasswordHelper.hashPassword("focus-2026!")
    assertTrue(salt.isNotBlank())
    assertTrue(hash.isNotBlank())
    assertTrue(DeactivationPasswordHelper.verifyPassword("focus-2026!", salt, hash))
  }

  @Test
  fun `verify fails for incorrect or empty password`() {
    val (salt, hash) = DeactivationPasswordHelper.hashPassword("my-secret-pin")
    assertFalse(DeactivationPasswordHelper.verifyPassword("wrong-pin", salt, hash))
    assertFalse(DeactivationPasswordHelper.verifyPassword("", salt, hash))
  }

  @Test
  fun `hash produces unique salts and hashes for identical input`() {
    val first = DeactivationPasswordHelper.hashPassword("same-password")
    val second = DeactivationPasswordHelper.hashPassword("same-password")
    assertNotEquals(first.first, second.first)
    assertNotEquals(first.second, second.second)
    assertTrue(DeactivationPasswordHelper.verifyPassword("same-password", first.first, first.second))
    assertTrue(DeactivationPasswordHelper.verifyPassword("same-password", second.first, second.second))
  }

  @Test
  fun `verify gracefully rejects malformed base64 salt or hash`() {
    assertFalse(DeactivationPasswordHelper.verifyPassword("pass", "!!!invalid!!!", "abc"))
    assertFalse(DeactivationPasswordHelper.verifyPassword("pass", "", ""))
  }

  @Test
  fun `deactivateCurrentlyActiveLocksAndSchedules turns off Lock Now and active schedules while preserving upcoming schedules`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, VaultLockDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val prefsRepo = UserPreferencesRepository(context)
      val repo = VaultLockRepository(db.vaultLockDao(), prefsRepo)

      try {
        val utc = TimeZone.getTimeZone("UTC")
        // Thursday 2026-12-03 at 14:00 UTC
        val nowMillis =
          Calendar.getInstance(utc).run {
            clear()
            set(2026, Calendar.DECEMBER, 3, 14, 0, 0)
            timeInMillis
          }

        val activeId1 =
          repo.upsertSchedule(
            ScheduleEntity(
              label = "Work Block",
              daysMask = Weekday.ALL_DAYS_MASK,
              startMinutes = 9 * 60,
              endMinutes = 17 * 60,
              enabled = true,
            )
          )
        val activeId2 =
          repo.upsertSchedule(
            ScheduleEntity(
              label = "Midday Overlap",
              daysMask = Weekday.ALL_DAYS_MASK,
              startMinutes = 13 * 60,
              endMinutes = 15 * 60,
              enabled = true,
            )
          )
        val tonightId =
          repo.upsertSchedule(
            ScheduleEntity(
              label = "Tonight Sleep",
              daysMask = Weekday.ALL_DAYS_MASK,
              startMinutes = 22 * 60,
              endMinutes = 7 * 60,
              enabled = true,
            )
          )

        repo.startLockNowSession(durationMinutes = 30, nowMillis = nowMillis)

        val result =
          repo.deactivateCurrentlyActiveLocksAndSchedules(
            endReason = "Deactivated Active with Password",
            nowMillis = nowMillis,
            timeZone = utc,
          )

        assertTrue(result.clearedLockNow)
        assertEquals(setOf(activeId1, activeId2), result.deactivatedScheduleIds.toSet())
        assertEquals(listOf(tonightId), result.remainingEnabledSchedules.map { it.id })

        assertNull(repo.getLockSession())
        assertFalse(repo.getScheduleById(activeId1)!!.enabled)
        assertFalse(repo.getScheduleById(activeId2)!!.enabled)
        // Tonight's upcoming schedule MUST remain enabled
        assertTrue(repo.getScheduleById(tonightId)!!.enabled)
      } finally {
        db.close()
      }
    }
}

package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppListEntity
import com.example.data.ScheduleEntity
import com.example.data.VaultLockPreferences
import com.example.domain.DEFAULT_QUICK_LOCK_DURATION_MINUTES
import com.example.domain.Weekday
import com.example.ui.VaultLockUiState
import com.example.ui.VaultLockViewModel
import com.example.ui.screens.SchedulesScreen
import com.example.ui.theme.VaultLockTheme
import com.example.ui.widget.WidgetConfig
import com.example.ui.widget.WidgetConfigStore
import com.example.ui.widget.WidgetTapMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MultiDayLockRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun `disabling multi-day locks reverts quicklock duration widgets and preserves multi-day schedules as paused`() =
    runBlocking(Dispatchers.Main.immediate) {
      val app = ApplicationProvider.getApplicationContext<VaultLockApp>()
      val vm = VaultLockViewModel(app as Application)

      // Enable extended locks and configure multi-day quicklock, preset, widget, and schedule
      vm.setAllowExtendedLockDuration(true)
      vm.setDurationMinutes(2880)
      vm.addCustomDurationPreset(2880)
      WidgetConfigStore.saveConfig(
        app,
        777,
        WidgetConfig(tapMode = WidgetTapMode.INSTANT_LOCK, durationMinutes = 2880),
      )

      val multiDaySchedule =
        ScheduleEntity(
          label = "Weekend Detox",
          daysMask = Weekday.ALL_DAYS_MASK,
          startMinutes = 9 * 60,
          endMinutes = 17 * 60,
          extraDays = 2,
          enabled = true,
        )
      vm.saveSchedule(multiDaySchedule, copyCurrentAllowlist = false)

      // Wait briefly for IO coroutines and Flow collection to settle
      var settled = false
      for (i in 0 until 40) {
        val state = vm.uiState.value
        if (
          state.preferences.allowExtendedLockDuration &&
            state.selectedDurationMinutes == 2880 &&
            state.schedules.any { it.label == "Weekend Detox" && it.extraDays == 2 }
        ) {
          settled = true
          break
        }
        delay(50)
      }
      assertTrue("Expected multi-day state to settle before disabling", settled)

      // Now disable multi-day locks
      vm.setAllowExtendedLockDuration(false)

      var reverted = false
      for (i in 0 until 40) {
        val state = vm.uiState.value
        if (
          !state.preferences.allowExtendedLockDuration &&
            state.selectedDurationMinutes == DEFAULT_QUICK_LOCK_DURATION_MINUTES &&
            state.preferences.customDurationPresets.none { it > 1440 }
        ) {
          reverted = true
          break
        }
        delay(50)
      }
      assertTrue("Expected quicklock duration and presets to revert on disable", reverted)

      val stateAfterDisable = vm.uiState.value
      assertEquals(DEFAULT_QUICK_LOCK_DURATION_MINUTES, stateAfterDisable.selectedDurationMinutes)
      assertEquals(30, WidgetConfigStore.getConfig(app, 777).durationMinutes)

      val preservedSchedule = stateAfterDisable.schedules.first { it.label == "Weekend Detox" }
      assertEquals(2, preservedSchedule.extraDays)
      assertFalse(stateAfterDisable.activeScheduleIds.contains(preservedSchedule.id))

      WidgetConfigStore.deleteConfigs(app, intArrayOf(777))
    }

  @Test
  fun `disabled multi-day schedule is grayed out and clicking card or switch prompts to enable multi-day locks`() {
    val multiDaySchedule =
      ScheduleEntity(
        id = 12L,
        label = "48h Deep Work",
        daysMask = Weekday.ALL_DAYS_MASK,
        startMinutes = 9 * 60,
        endMinutes = 17 * 60,
        extraDays = 1,
        enabled = true,
        appListId = 1L,
      )
    val defaultList = AppListEntity(id = 1L, name = "Focus Apps", isBlocklistMode = false)
    var openedSettingsCount = 0

    composeTestRule.setContent {
      VaultLockTheme {
        SchedulesScreen(
          uiState =
            VaultLockUiState(
              preferencesLoaded = true,
              preferences = VaultLockPreferences(allowExtendedLockDuration = false),
              schedules = listOf(multiDaySchedule),
              appLists = listOf(defaultList),
              defaultAppList = defaultList,
              activeScheduleIds = emptySet(),
            ),
          onSaveSchedule = { _, _ -> },
          onToggleSchedule = { _, _ -> },
          onDeleteSchedule = {},
          onVerifyAndToggleSchedule = { _, _, _, _ -> },
          onVerifyAndSaveSchedule = { _, _, _, _ -> },
          onVerifyAndDeleteSchedule = { _, _, _ -> },
          onVerifyAndDeactivateAll = { _, _ -> },
          onCreateAppList = { _, _, _, _, _ -> },
          onVerifyAndUpdateAppList = { _, _, _, _, _, _, _ -> },
          onMarkFirstLockConfirmed = {},
          onSetWarnZeroAllowedApps = {},
          onOpenSetup = {},
          onOpenAdvancedSettings = { openedSettingsCount++ },
        )
      }
    }

    composeTestRule.waitForIdle()

    // Grayed-out multi-day schedule displays MULTI-DAY OFF pill and disabled switch
    composeTestRule.onNodeWithTag("schedule_multiday_off_pill_12").assertIsDisplayed()
    composeTestRule.onNodeWithTag("schedule_duration_pill_12").assertIsDisplayed()
    composeTestRule.onNodeWithTag("toggle_schedule_12").assertIsNotEnabled()

    // Tapping the disabled switch overlay opens the Enable multi-day locks dialog
    composeTestRule.onNodeWithTag("disabled_multiday_switch_overlay_12").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("enable_multiday_locks_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Enable multi-day locks").assertIsDisplayed()

    composeTestRule.onNodeWithTag("enable_multiday_open_settings_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, openedSettingsCount)

    // Tapping the schedule card itself also opens the Enable multi-day locks dialog
    composeTestRule.onNodeWithTag("schedule_card_12").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("enable_multiday_locks_dialog").assertIsDisplayed()
  }
}

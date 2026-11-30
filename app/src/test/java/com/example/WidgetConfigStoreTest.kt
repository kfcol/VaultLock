package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.widget.WidgetConfig
import com.example.ui.widget.WidgetConfigStore
import com.example.ui.widget.WidgetTapMode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetConfigStoreTest {

  @Test
  fun `saves loads and deletes widget tap modes and custom durations`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val defaultConfig = WidgetConfigStore.getConfig(context, 1001)
    assertEquals(WidgetTapMode.OPEN_MENU, defaultConfig.tapMode)
    assertEquals(30, defaultConfig.durationMinutes)

    WidgetConfigStore.saveConfig(
      context,
      1001,
      WidgetConfig(tapMode = WidgetTapMode.INSTANT_LOCK, durationMinutes = 90),
    )
    val loaded = WidgetConfigStore.getConfig(context, 1001)
    assertEquals(WidgetTapMode.INSTANT_LOCK, loaded.tapMode)
    assertEquals(90, loaded.durationMinutes)

    WidgetConfigStore.deleteConfigs(context, intArrayOf(1001))
    val afterDelete = WidgetConfigStore.getConfig(context, 1001)
    assertEquals(WidgetTapMode.OPEN_MENU, afterDelete.tapMode)
    assertEquals(30, afterDelete.durationMinutes)
  }

  @Test
  fun `reverts multi-day widget durations back to default 30m when extended locks are disabled`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    WidgetConfigStore.saveConfig(
      context,
      2001,
      WidgetConfig(tapMode = WidgetTapMode.INSTANT_LOCK, durationMinutes = 2880),
    )
    WidgetConfigStore.saveConfig(
      context,
      2002,
      WidgetConfig(tapMode = WidgetTapMode.INSTANT_LOCK, durationMinutes = 90),
    )

    assertEquals(2880, WidgetConfigStore.resolveEffectiveDurationMinutes(2880, allowExtendedDuration = true))
    assertEquals(30, WidgetConfigStore.resolveEffectiveDurationMinutes(2880, allowExtendedDuration = false))

    WidgetConfigStore.revertMultiDayConfigsToDefault(context)

    assertEquals(30, WidgetConfigStore.getConfig(context, 2001).durationMinutes)
    assertEquals(90, WidgetConfigStore.getConfig(context, 2002).durationMinutes)

    WidgetConfigStore.deleteConfigs(context, intArrayOf(2001, 2002))
  }
}

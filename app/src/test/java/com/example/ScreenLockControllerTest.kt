package com.example

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import com.example.receiver.VaultLockDeviceAdminReceiver
import com.example.service.ScreenLockController
import java.time.Duration
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScreenLockControllerTest {

  @Test
  fun `syncKeyguardBiometricRestriction and lockNowWithDeviceAdmin work for active Device Admin without DO`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val admin = ComponentName(context, VaultLockDeviceAdminReceiver::class.java)
    shadowOf(dpm).setActiveAdmin(admin)

    assertTrue(
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = context,
        lockActive = true,
        disableFaceUnlock = true,
      )
    )
    assertTrue(
      ScreenLockController.triggerImmediateLock(
        context = context,
        preferDeviceAdmin = false,
        disableFaceUnlock = true,
        respectCooldown = false,
      )
    )
  }

  @Test
  fun `enforceStrongAuthOnScreenOff debounces right after dpm lockNow and runs after cooldown`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val admin = ComponentName(context, VaultLockDeviceAdminReceiver::class.java)
    shadowOf(dpm).setActiveAdmin(admin)
    shadowOf(pm).setIsInteractive(false)

    ShadowSystemClock.advanceBy(Duration.ofSeconds(5))
    assertTrue(ScreenLockController.lockNowWithDeviceAdmin(context))
    // Immediately after lockNowWithDeviceAdmin, SCREEN_OFF should be debounced
    assertFalse(ScreenLockController.enforceStrongAuthOnScreenOff(context))

    // After 3 seconds, manual screen-off should arm StrongAuth again
    ShadowSystemClock.advanceBy(Duration.ofSeconds(3))
    assertTrue(ScreenLockController.enforceStrongAuthOnScreenOff(context))
  }
}

package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.VaultLockPreferences
import com.example.domain.AlwaysAllowedPackages
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PreAllowedPolicyTest {

  @Test
  fun `fresh install preferences have zero pre-allowed apps and unconfirmed warning`() {
    val defaults = VaultLockPreferences()
    assertFalse(defaults.allowEmergencyAndKeyboards)
    assertFalse(defaults.hasConfirmedFirstLockWarning)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val resolved =
      AlwaysAllowedPackages.resolveAlwaysAllowedPackages(
        context = context,
        includeEmergencyAndKeyboards = defaults.allowEmergencyAndKeyboards,
      )
    assertTrue(resolved.isEmpty())
    assertFalse(AlwaysAllowedPackages.isAlwaysAllowed(context, "com.android.settings", false))
    assertFalse(AlwaysAllowedPackages.isAlwaysAllowed(context, "com.android.emergency", false))
    assertFalse(AlwaysAllowedPackages.isAlwaysAllowed(context, context.packageName, false))
  }

  @Test
  fun `enabling optional emergency and keyboards toggle allows emergency calls while excluding settings and app`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val resolved =
      AlwaysAllowedPackages.resolveAlwaysAllowedPackages(
        context = context,
        includeEmergencyAndKeyboards = true,
      )
    assertTrue(resolved.contains("com.android.emergency"))
    assertTrue(resolved.contains("com.android.phone"))
    assertFalse(resolved.contains("com.android.settings"))
    assertFalse(resolved.contains("com.android.systemui"))
    assertFalse(resolved.contains(context.packageName))
  }
}

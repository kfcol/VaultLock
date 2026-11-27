package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.VaultLockPreferences
import com.example.domain.AlwaysAllowedPackages
import com.example.domain.AppThemeOption
import com.example.domain.DEFAULT_LOCK_DURATION_PRESETS
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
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
  fun `fresh install preferences enable emergency exemptions and zero-app warning by default`() {
    val defaults = VaultLockPreferences()
    assertTrue(defaults.allowEmergencyAndKeyboards)
    assertTrue(defaults.warnZeroAllowedApps)
    assertEquals(10, defaults.preLockDelaySeconds)
    assertFalse(defaults.guardAndroidSettings)
    assertFalse(defaults.hasConfirmedFirstLockWarning)
    assertFalse(defaults.separateAllowlists)
    assertEquals(AppThemeOption.DEFAULT, defaults.appTheme)
    assertTrue(defaults.followSystemTheme)
    assertEquals(DEFAULT_LOCK_DURATION_PRESETS, defaults.customDurationPresets)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val resolved =
      AlwaysAllowedPackages.resolveAlwaysAllowedPackages(
        context = context,
        includeEmergencyAndKeyboards = defaults.allowEmergencyAndKeyboards,
      )
    assertTrue(resolved.contains("com.android.emergency"))
    assertTrue(resolved.contains("com.android.phone"))
    assertFalse(AlwaysAllowedPackages.isAlwaysAllowed(context, "com.android.settings", true))
    assertFalse(AlwaysAllowedPackages.isAlwaysAllowed(context, context.packageName, true))
  }

  @Test
  fun `disabling emergency and keyboards toggle yields zero pre-allowed packages`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val resolved =
      AlwaysAllowedPackages.resolveAlwaysAllowedPackages(
        context = context,
        includeEmergencyAndKeyboards = false,
      )
    assertTrue(resolved.isEmpty())
    assertFalse(AlwaysAllowedPackages.isAlwaysAllowed(context, "com.android.settings", false))
    assertFalse(AlwaysAllowedPackages.isAlwaysAllowed(context, "com.android.emergency", false))
    assertFalse(AlwaysAllowedPackages.isAlwaysAllowed(context, context.packageName, false))
  }

  @Test
  fun `resolvePackageDetails matches active pre-allowed package set and provides categories`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val activePackages =
      AlwaysAllowedPackages.resolveAlwaysAllowedPackages(
        context = context,
        includeEmergencyAndKeyboards = true,
      )
    val details = AlwaysAllowedPackages.resolvePackageDetails(context)

    assertEquals(activePackages, details.map { it.packageName }.toSet())
    assertTrue(details.all { it.category.isNotBlank() })
  }

  @Test
  fun `preferences repository defaults allowEmergencyAndKeyboards to true and honors manual toggle off`() =
    kotlinx.coroutines.runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val repo = com.example.data.UserPreferencesRepository(context)

      assertTrue(repo.preferencesFlow.first().allowEmergencyAndKeyboards)

      repo.setAllowEmergencyAndKeyboards(false)
      assertFalse(repo.preferencesFlow.first().allowEmergencyAndKeyboards)
    }
}

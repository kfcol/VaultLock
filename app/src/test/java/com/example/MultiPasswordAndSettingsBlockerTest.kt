package com.example

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsPageBlockerScope
import com.example.data.UserPreferencesRepository
import com.example.data.VaultLockPreferences
import com.example.domain.AccountabilityAttemptLimiter
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.AccountabilityPasswordHelper
import com.example.domain.BlockedSettingsPageRule
import com.example.domain.SettingsPageBlockerCatalog
import com.example.domain.SettingsPageCategory
import com.example.domain.SettingsPageMatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MultiPasswordAndSettingsBlockerTest {

  private lateinit var context: Context
  private lateinit var prefsRepo: UserPreferencesRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    AccountabilityAttemptLimiter.recordSuccess()
    prefsRepo = UserPreferencesRepository(context)
  }

  @Test
  fun `new preferences default to off`() {
    val defaults = VaultLockPreferences()
    assertFalse(defaults.multiAccountabilityPasswordsEnabled)
    assertFalse(defaults.settingsPageBlockerEnabled)
    assertEquals(SettingsPageBlockerScope.ALWAYS, defaults.settingsPageBlockerScope)
  }

  @Test
  fun `up to 5 named distinct passwords work and edit delete require specific slot password`() = runTest {
    prefsRepo.setAccountabilityPassword("alpha1", label = "Alice")
    prefsRepo.setMultiAccountabilityPasswordsEnabled(true)

    assertNull(prefsRepo.addAccountabilityPasswordSlot("Bob", "bravo2"))
    assertNull(prefsRepo.addAccountabilityPasswordSlot("Charlie", "charlie3"))
    assertNull(prefsRepo.addAccountabilityPasswordSlot("Dana", "delta4"))
    assertNull(prefsRepo.addAccountabilityPasswordSlot("Eli", "echo5"))

    // 6th slot rejected (max 5)
    val sixthErr = prefsRepo.addAccountabilityPasswordSlot("Frank", "foxtrot6")
    assertNotNull(sixthErr)

    // Duplicate password rejected
    val prefsSnapshot = prefsRepo.preferencesFlow.first()
    assertEquals(5, prefsSnapshot.accountabilityPasswordSlots.size)
    assertNotNull(prefsRepo.findMatchingAccountabilitySlotLabel("charlie3", excludingSlotIndex = null))

    // Deleting/re-adding to test uniqueness error
    assertNull(prefsRepo.verifySpecificAccountabilitySlotWithCooldown(2, "bravo2"))
    prefsRepo.deleteAccountabilityPasswordSlot(2)
    val dupErr = prefsRepo.addAccountabilityPasswordSlot("Bob2", "charlie3")
    assertNotNull(dupErr)
    assertNull(prefsRepo.addAccountabilityPasswordSlot("Bob", "bravo2-new"))

    // General verification accepts ANY active partner password
    assertNull(prefsRepo.verifyAccountabilityPasswordWithCooldown("alpha1"))
    assertNull(prefsRepo.verifyAccountabilityPasswordWithCooldown("charlie3"))
    assertNull(prefsRepo.verifyAccountabilityPasswordWithCooldown("echo5"))
    assertNotNull(prefsRepo.verifyAccountabilityPasswordWithCooldown("wrong-pass"))

    // Per-slot verification strictly requires THAT slot's original password
    assertNull(prefsRepo.verifySpecificAccountabilitySlotWithCooldown(1, "alpha1"))
    assertNotNull(prefsRepo.verifySpecificAccountabilitySlotWithCooldown(1, "charlie3"))
    assertNotNull(prefsRepo.verifySpecificAccountabilitySlotWithCooldown(3, "alpha1"))
    assertNull(prefsRepo.verifySpecificAccountabilitySlotWithCooldown(3, "charlie3"))

    // Slot 1 removal promotes the next slot cleanly
    assertTrue(prefsRepo.deleteAccountabilityPasswordSlot(1))
    val afterDelete = prefsRepo.preferencesFlow.first()
    assertTrue(afterDelete.hasAccountabilityPassword)
    assertEquals(4, afterDelete.accountabilityPasswordSlots.size)
    assertNotNull(prefsRepo.verifyAccountabilityPasswordWithCooldown("alpha1"))
    assertNull(prefsRepo.verifyAccountabilityPasswordWithCooldown("charlie3"))
  }

  @Test
  fun `settings page matcher blocks Multiple Users subpage but skips Settings Home`() {
    val rules =
      SettingsPageBlockerCatalog.PRESET_SETTINGS_PAGES.map { rule ->
        if (rule.id == SettingsPageBlockerCatalog.MULTIPLE_USERS_RULE_ID) {
          rule.copy(enabled = true)
        } else {
          rule
        }
      }

    // 1. Settings Home with "Multiple users" list row must NOT trigger false block
    val homeRoot = AccessibilityNodeInfo.obtain()
    val searchBox =
      AccessibilityNodeInfo.obtain().apply {
        className = "android.widget.EditText"
        text = "Search settings"
        isEditable = true
      }
    val row =
      AccessibilityNodeInfo.obtain().apply {
        className = "android.widget.TextView"
        text = "Multiple users"
      }
    shadowOf(homeRoot).addChild(searchBox)
    shadowOf(homeRoot).addChild(row)
    val homeMatch =
      SettingsPageMatcher.inspectSettingsWindow(
        rootNode = homeRoot,
        eventClassName = "com.android.settings.homepage.SettingsHomepageActivity",
        lastActivityClassName = null,
        rules = rules,
      )
    assertNull(homeMatch)

    // 2. Actual Multiple Users subpage triggers match
    val subPageRoot = AccessibilityNodeInfo.obtain()
    val header =
      AccessibilityNodeInfo.obtain().apply {
        className = "android.widget.TextView"
        viewIdResourceName = "com.android.settings:id/collapsing_toolbar"
        text = "Multiple users"
      }
    val addBtn =
      AccessibilityNodeInfo.obtain().apply {
        className = "android.widget.TextView"
        text = "Add user"
      }
    shadowOf(subPageRoot).addChild(header)
    shadowOf(subPageRoot).addChild(addBtn)
    val subMatch =
      SettingsPageMatcher.inspectSettingsWindow(
        rootNode = subPageRoot,
        eventClassName = "androidx.recyclerview.widget.RecyclerView",
        lastActivityClassName = "com.android.settings.SubSettings",
        rules = rules,
      )
    assertNotNull(subMatch)
    assertEquals(SettingsPageBlockerCatalog.MULTIPLE_USERS_RULE_ID, subMatch!!.rule.id)

    // 3. Disabled rules do not match
    val disabledMatch =
      SettingsPageMatcher.inspectSettingsWindow(
        rootNode = subPageRoot,
        eventClassName = "com.android.settings.users.UserSettings",
        lastActivityClassName = null,
        rules = rules.map { it.copy(enabled = false) },
      )
    assertNull(disabledMatch)

    // 4. Custom page rule matches custom header
    val customRules =
      listOf(
        BlockedSettingsPageRule(
          id = "custom_oem_lock",
          title = "OEM App Cloner",
          description = "Custom test",
          category = SettingsPageCategory.CUSTOM,
          titleKeywords = listOf("app cloner"),
          isCustom = true,
          enabled = true,
        )
      )
    val customRoot = AccessibilityNodeInfo.obtain()
    val customHeader =
      AccessibilityNodeInfo.obtain().apply {
        viewIdResourceName = "com.android.settings:id/action_bar"
        text = "App Cloner"
      }
    shadowOf(customRoot).addChild(customHeader)
    val customMatch =
      SettingsPageMatcher.inspectSettingsWindow(
        rootNode = customRoot,
        eventClassName = "com.android.settings.SubSettings",
        lastActivityClassName = null,
        rules = customRules,
      )
    assertNotNull(customMatch)
    assertEquals("custom_oem_lock", customMatch!!.rule.id)
  }

  @Test
  fun `schedule accountability lock protects settings page blocker weakening`() {
    val activeScheduleAcc =
      VaultLockPreferences(
        accountabilityLockEnabled = true,
        hasAccountabilityPassword = true,
        scheduleAccountabilityLockEnabled = true,
        settingsPageBlockerEnabled = true,
      )
    assertTrue(AccountabilityLockPolicy.requiresAccountabilityToModifySettingsPageBlocker(activeScheduleAcc))
  }
}

package com.example

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ApplicationProvider
import com.example.data.ExpansionStore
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
  fun `new preferences default to off except settings return to settings`() {
    val defaults = VaultLockPreferences()
    assertFalse(defaults.multiAccountabilityPasswordsEnabled)
    assertFalse(defaults.settingsPageBlockerEnabled)
    assertTrue(defaults.settingsPageBlockerReturnToSettings)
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

  @Test
  fun `admin partner hierarchy promotion delete-all and per-partner nfc qr isolation work`() = runTest {
    val expansionStore = ExpansionStore(context, prefsRepo)
    expansionStore.clearAllSlotAccountabilityCredentials()
    prefsRepo.clearAccountabilityPassword()

    // Setup Slot 1 (Admin) + Slot 2 (Standard Partner)
    prefsRepo.setAccountabilityPassword("admin11", label = "Admin One")
    prefsRepo.setMultiAccountabilityPasswordsEnabled(true)
    prefsRepo.setAccountabilityLockEnabled(true)
    prefsRepo.setScheduleAccountabilityLockEnabled(true)
    assertNull(prefsRepo.addAccountabilityPasswordSlot("Partner Two", "partner22"))

    val initialPrefs = prefsRepo.preferencesFlow.first()
    assertEquals(2, initialPrefs.accountabilityPasswordSlots.size)
    assertTrue(initialPrefs.accountabilityPasswordSlots.first { it.slotIndex == 1 }.isAdmin)
    assertFalse(initialPrefs.accountabilityPasswordSlots.first { it.slotIndex == 2 }.isAdmin)

    // Bind distinct NFC & QR credentials for Slot 1 and Slot 2
    expansionStore.bindAccountabilityNfcTagForSlot(1, "Admin One", "AABB1122")
    val adminQr = expansionStore.generateAccountabilityQrTokenForSlot(1, "Admin One")
    expansionStore.bindAccountabilityNfcTagForSlot(2, "Partner Two", "CCDD3344")
    val partner2Qr = expansionStore.generateAccountabilityQrTokenForSlot(2, "Partner Two")

    assertEquals(setOf(1, 2), expansionStore.getNfcSlotSet())
    assertEquals(setOf(1, 2), expansionStore.getQrSlotSet())

    // NFC / QR scan resolves the exact partner identity & admin status
    val (nfc1Err, nfc1Partner) = expansionStore.verifyAccountabilityNfcOrQrWithSlotCooldown("aabb1122", isNfc = true)
    assertNull(nfc1Err)
    assertEquals(1, nfc1Partner?.slotIndex)
    assertTrue(nfc1Partner?.isAdmin == true)

    val (qr2Err, qr2Partner) = expansionStore.verifyAccountabilityNfcOrQrWithSlotCooldown(partner2Qr, isNfc = false)
    assertNull(qr2Err)
    assertEquals(2, qr2Partner?.slotIndex)
    assertFalse(qr2Partner?.isAdmin == true)

    // Admin disables Slot 2 -> Partner Two cannot unlock via password, NFC, or QR while disabledByAdmin
    assertTrue(prefsRepo.setAccountabilityPasswordSlotEnabled(slotIndex = 2, enabled = false, disabledByAdmin = true))
    val pausedPrefs = prefsRepo.preferencesFlow.first()
    val pausedSlot2 = pausedPrefs.accountabilityPasswordSlots.first { it.slotIndex == 2 }
    assertFalse(pausedSlot2.enabled)
    assertTrue(pausedSlot2.disabledByAdmin)

    assertNotNull(prefsRepo.verifyAccountabilityPasswordWithCooldown("partner22"))
    assertNotNull(expansionStore.verifyAccountabilityNfcOrQrWithSlotCooldown("CCDD3344", isNfc = true).first)
    assertNotNull(expansionStore.verifyAccountabilityNfcOrQrWithSlotCooldown(partner2Qr, isNfc = false).first)

    // Admin re-enables Slot 2 -> credentials work again
    assertTrue(prefsRepo.setAccountabilityPasswordSlotEnabled(slotIndex = 2, enabled = true, disabledByAdmin = false))
    assertNull(prefsRepo.verifyAccountabilityPasswordWithCooldown("partner22"))

    // verifyOwnerOrAdminSlotWithCooldown: Slot 1 strictly requires Admin password; Slot 2 accepts Partner Two OR Admin
    assertNull(prefsRepo.verifyOwnerOrAdminSlotWithCooldown(1, "admin11"))
    assertNotNull(prefsRepo.verifyOwnerOrAdminSlotWithCooldown(1, "partner22"))
    assertNull(prefsRepo.verifyOwnerOrAdminSlotWithCooldown(2, "partner22"))
    assertNull(prefsRepo.verifyOwnerOrAdminSlotWithCooldown(2, "admin11"))

    // Promote Partner Two (Slot 2) to Admin (Slot 1) and carry over NFC/QR credentials cleanly
    assertTrue(prefsRepo.promoteAccountabilitySlotToAdmin(2))
    expansionStore.promoteSlotCredentialsToAdmin(2)
    val promotedPrefs = prefsRepo.preferencesFlow.first()
    assertEquals(1, promotedPrefs.accountabilityPasswordSlots.size)
    assertEquals("Partner Two", promotedPrefs.accountabilityPasswordSlots.first().label)
    assertTrue(promotedPrefs.accountabilityPasswordSlots.first().isAdmin)
    assertNull(prefsRepo.verifyAdminAccountabilityPasswordWithCooldown("partner22"))
    assertNotNull(prefsRepo.verifyAdminAccountabilityPasswordWithCooldown("admin11"))
    assertNull(expansionStore.verifyAccountabilityNfcOrQrWithSlotCooldown("CCDD3344", isNfc = true).first)
    assertNotNull(expansionStore.verifyAccountabilityNfcOrQrWithSlotCooldown("AABB1122", isNfc = true).first)
    assertNull(expansionStore.verifyAccountabilityNfcOrQrWithSlotCooldown(partner2Qr, isNfc = false).first)
    assertNotNull(expansionStore.verifyAccountabilityNfcOrQrWithSlotCooldown(adminQr, isNfc = false).first)

    // Delete all partners & turn off Accountability Lock clears everything cleanly
    expansionStore.clearAllSlotAccountabilityCredentials()
    prefsRepo.deleteAllAccountabilityPartnersAndTurnOff()
    val cleared = prefsRepo.preferencesFlow.first()
    assertFalse(cleared.hasAccountabilityPassword)
    assertFalse(cleared.accountabilityLockEnabled)
    assertTrue(cleared.accountabilityPasswordSlots.isEmpty())
    assertTrue(expansionStore.getNfcSlotSet().isEmpty())
    assertTrue(expansionStore.getQrSlotSet().isEmpty())
  }
}

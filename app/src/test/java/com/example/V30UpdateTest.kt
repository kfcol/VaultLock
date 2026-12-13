package com.example

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ApplicationProvider
import com.example.data.ContentFilterRuleEntity
import com.example.data.ContentFilterRuleType
import com.example.data.ContentFilterScopeMode
import com.example.data.ContextTriggerActionKind
import com.example.data.ContextTriggerEntity
import com.example.data.ContextTriggerExitBehavior
import com.example.data.ContextTriggerType
import com.example.data.ExpansionStore
import com.example.data.UserPreferencesRepository
import com.example.domain.UsageBudgetEvaluator
import com.example.service.ContentFilterInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class V30UpdateTest {

  private fun createExpansionStore(): ExpansionStore {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    return ExpansionStore(ctx, UserPreferencesRepository(ctx))
  }

  private fun nodeWith(
    viewId: String = "",
    text: String? = null,
    desc: String? = null,
    selected: Boolean = false,
    children: List<AccessibilityNodeInfo> = emptyList(),
  ): AccessibilityNodeInfo {
    val node = AccessibilityNodeInfo.obtain()
    if (viewId.isNotBlank()) node.viewIdResourceName = viewId
    if (text != null) node.text = text
    if (desc != null) node.contentDescription = desc
    node.isSelected = selected
    val shadow = shadowOf(node)
    children.forEach { child -> shadow.addChild(child) }
    return node
  }

  @Test
  fun contentFilterHostBoundaryAndPathMatchingPreventsFalsePositives() {
    assertEquals("x.com", ContentFilterInspector.normalizeWebsitePattern("https://www.x.com/"))
    assertEquals(
      "youtube.com/shorts",
      ContentFilterInspector.normalizeWebsitePattern("https://m.youtube.com/shorts/?feature=share"),
    )

    assertTrue(ContentFilterInspector.urlTextMatchesPattern("https://x.com/home", "x.com"))
    assertTrue(ContentFilterInspector.urlTextMatchesPattern("mobile.x.com", "x.com"))
    assertFalse(ContentFilterInspector.urlTextMatchesPattern("https://fox.com/news", "x.com"))
    assertFalse(ContentFilterInspector.urlTextMatchesPattern("https://xbox.com", "x.com"))

    assertTrue(
      ContentFilterInspector.urlTextMatchesPattern(
        "m.youtube.com/shorts/dQw4w9WgXcQ",
        "youtube.com/shorts",
      )
    )
    assertFalse(
      ContentFilterInspector.urlTextMatchesPattern(
        "m.youtube.com/watch?v=dQw4w9WgXcQ",
        "youtube.com/shorts",
      )
    )
    assertTrue(ContentFilterInspector.DISTRACTING_WEBSITE_PRESETS.size >= 12)
  }

  @Test
  fun contentFilterInspectsDeepBrowserTreesAndPropagatesSelectedTabLabels() {
    // Nest URL bar 12 levels deep (older depth<8 limit missed this completely)
    var leaf: AccessibilityNodeInfo =
      nodeWith(viewId = "com.android.chrome:id/url_bar", text = "old.reddit.com/r/all")
    for (i in 1..12) {
      leaf = nodeWith(viewId = "com.android.chrome:id/container_$i", children = listOf(leaf))
    }

    val blockReddit =
      ContentFilterRuleEntity(
        id = 1L,
        ruleType = ContentFilterRuleType.WEBSITE_BLOCK,
        pattern = "reddit.com",
        scopeMode = ContentFilterScopeMode.ALWAYS,
        enabled = true,
      )
    val match =
      ContentFilterInspector.inspectActiveWindow(
        packageName = "com.android.chrome",
        rootNode = leaf,
        rules = listOf(blockReddit),
        isLockActive = false,
      )
    assertNotNull(match)
    assertEquals(1L, match?.rule?.id)

    val allowReddit =
      ContentFilterRuleEntity(
        id = 2L,
        ruleType = ContentFilterRuleType.WEBSITE_ALLOW,
        pattern = "reddit.com",
        scopeMode = ContentFilterScopeMode.ALWAYS,
        enabled = true,
      )
    val overridden =
      ContentFilterInspector.inspectActiveWindow(
        packageName = "com.android.chrome",
        rootNode = leaf,
        rules = listOf(blockReddit, allowReddit),
        isLockActive = false,
      )
    assertNull(overridden)

    // Selected parent tab container propagating "isSelected" down to child "Shorts" label
    val shortsTabLabel = nodeWith(text = "Shorts", selected = false)
    val shortsTabContainer =
      nodeWith(
        viewId = "com.google.android.youtube:id/pivot_bar_tab",
        selected = true,
        children = listOf(shortsTabLabel),
      )
    val ytRoot = nodeWith(children = listOf(shortsTabContainer))
    val ytShortsRule =
      ContentFilterRuleEntity(
        id = 3L,
        ruleType = ContentFilterRuleType.FEED_BLOCK,
        pattern = ContentFilterInspector.FEED_YOUTUBE_SHORTS,
        scopeMode = ContentFilterScopeMode.DURING_LOCK,
        enabled = true,
      )
    val feedMatch =
      ContentFilterInspector.inspectActiveWindow(
        packageName = "com.google.android.youtube",
        rootNode = ytRoot,
        rules = listOf(ytShortsRule),
        isLockActive = true,
      )
    assertNotNull(feedMatch)

    // Home feed in Instagram with unselected clips_tab must NOT false-trigger Reels blocker
    val igHomeRoot =
      nodeWith(
        children = listOf(
          nodeWith(viewId = "com.instagram.android:id/clips_tab", desc = "Reels", selected = false),
          nodeWith(viewId = "com.instagram.android:id/feed_tab", desc = "Home", selected = true),
        )
      )
    val igReelsRule =
      ContentFilterRuleEntity(
        id = 4L,
        ruleType = ContentFilterRuleType.FEED_BLOCK,
        pattern = ContentFilterInspector.FEED_INSTAGRAM_REELS,
        scopeMode = ContentFilterScopeMode.ALWAYS,
        enabled = true,
      )
    assertNull(
      ContentFilterInspector.inspectActiveWindow(
        packageName = "com.instagram.android",
        rootNode = igHomeRoot,
        rules = listOf(igReelsRule),
        isLockActive = false,
      )
    )
    // Actual IG Reels playback or selected Reels tab DOES match
    val igReelsActiveRoot =
      nodeWith(
        children = listOf(
          nodeWith(viewId = "com.instagram.android:id/clips_viewer_view_pager")
        )
      )
    assertNotNull(
      ContentFilterInspector.inspectActiveWindow(
        packageName = "com.instagram.android",
        rootNode = igReelsActiveRoot,
        rules = listOf(igReelsRule),
        isLockActive = false,
      )
    )
  }

  @Test
  fun expansionStoreSupportsEditingRulesCustomTriggerDurationsAndUntilExitLabel() {
    val store = createExpansionStore()
    val createdRule =
      store.saveContentFilterRule(
        ContentFilterRuleEntity(
          ruleType = ContentFilterRuleType.WEBSITE_BLOCK,
          pattern = "reddit.com",
          scopeMode = ContentFilterScopeMode.DURING_LOCK,
        )
      )
    assertTrue(createdRule.id > 0L)

    val editedRule =
      store.saveContentFilterRule(
        createdRule.copy(
          pattern = "news.ycombinator.com",
          scopeMode = ContentFilterScopeMode.ALWAYS,
        )
      )
    assertEquals(createdRule.id, editedRule.id)
    assertEquals(1, store.getContentFilterRules().size)
    assertEquals("news.ycombinator.com", store.getContentFilterRules().first().pattern)
    assertEquals(ContentFilterScopeMode.ALWAYS, store.getContentFilterRules().first().scopeMode)

    val trigger =
      store.saveContextTrigger(
        ContextTriggerEntity(
          label = "Campus Wi-Fi",
          triggerType = ContextTriggerType.WIFI_SSID,
          triggerKey = "CampusNet",
          exitBehavior = ContextTriggerExitBehavior.LOCK_UNTIL_EXIT,
          lockDurationMinutes = 17,
          actionKind = ContextTriggerActionKind.START_LOCK,
        )
      )
    assertTrue(trigger.id > 0L)
    assertEquals(ContextTriggerExitBehavior.LOCK_UNTIL_EXIT, trigger.exitBehavior)
    assertEquals(17, trigger.lockDurationMinutes)

    store.setActiveTriggerLockId(trigger.id, untilExitLabel = trigger.label)
    assertEquals(trigger.id, store.activeTriggerLockId.value)
    assertEquals("Campus Wi-Fi", store.activeUntilExitTriggerLabel.value)

    store.setActiveTriggerLockId(null)
    assertNull(store.activeTriggerLockId.value)
    assertNull(store.activeUntilExitTriggerLabel.value)
  }

  @Test
  fun usageBudgetEvaluatorSupportsAll24ResetHours() {
    val cal =
      java.util.Calendar.getInstance().apply {
        set(2026, java.util.Calendar.DECEMBER, 12, 13, 30, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }
    val dayKeyBefore14 = UsageBudgetEvaluator.budgetDayKey(cal.timeInMillis, resetHour = 14)
    val dayKeyAfter13 = UsageBudgetEvaluator.budgetDayKey(cal.timeInMillis, resetHour = 13)
    assertEquals("2026-12-11", dayKeyBefore14)
    assertEquals("2026-12-12", dayKeyAfter13)
  }
}

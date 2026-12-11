package com.example.service

import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.ContentFilterRuleEntity
import com.example.data.ContentFilterRuleType
import com.example.data.ContentFilterScopeMode
import java.util.Locale

data class ContentFilterMatch(
  val rule: ContentFilterRuleEntity,
  val detail: String,
)

object ContentFilterInspector {

  const val FEED_YOUTUBE_SHORTS = "FEED_YOUTUBE_SHORTS"
  const val FEED_INSTAGRAM_REELS = "FEED_INSTAGRAM_REELS"
  const val FEED_TIKTOK = "FEED_TIKTOK"
  const val FEED_FACEBOOK_REELS = "FEED_FACEBOOK_REELS"
  const val FEED_SNAPCHAT_SPOTLIGHT = "FEED_SNAPCHAT_SPOTLIGHT"

  private val BROWSER_PACKAGES =
    setOf(
      "com.android.chrome",
      "com.chrome.beta",
      "com.chrome.dev",
      "org.mozilla.firefox",
      "org.mozilla.fenix",
      "com.sec.android.app.sbrowser",
      "com.brave.browser",
      "com.opera.browser",
      "com.opera.mini.native",
      "com.microsoft.emmx",
      "com.duckduckgo.mobile.android",
      "com.kiwibrowser.browser",
      "com.vivaldi.browser",
    )

  fun inspectActiveWindow(
    packageName: String,
    rootNode: AccessibilityNodeInfo?,
    rules: List<ContentFilterRuleEntity>,
    isLockActive: Boolean,
    activeListId: Long? = null,
  ): ContentFilterMatch? {
    if (rootNode == null || rules.isEmpty()) return null
    val activeRules =
      rules.filter { rule ->
        rule.enabled &&
          when (rule.scopeMode) {
            ContentFilterScopeMode.ALWAYS -> true
            ContentFilterScopeMode.DURING_LOCK -> isLockActive
            ContentFilterScopeMode.LIST_ONLY ->
              isLockActive && activeListId != null && rule.linkedListId == activeListId
            else -> false
          }
      }
    if (activeRules.isEmpty()) return null

    val feedRules = activeRules.filter { it.ruleType == ContentFilterRuleType.FEED_BLOCK }
    val websiteAllowRules = activeRules.filter { it.ruleType == ContentFilterRuleType.WEBSITE_ALLOW }
    val websiteBlockRules = activeRules.filter { it.ruleType == ContentFilterRuleType.WEBSITE_BLOCK }
    val keywordRules = activeRules.filter { it.ruleType == ContentFilterRuleType.KEYWORD_BLOCK }

    val isBrowser = BROWSER_PACKAGES.contains(packageName)
    val snapshot = collectWindowTextSnapshot(rootNode)

    // 1. Short-Form Feed rules
    for (rule in feedRules) {
      val matched =
        when (rule.pattern.trim().uppercase(Locale.US)) {
          FEED_YOUTUBE_SHORTS ->
            packageName == "com.google.android.youtube" &&
              (snapshot.viewIds.any {
                it.contains("reel", ignoreCase = true) || it.contains("shorts", ignoreCase = true)
              } ||
                snapshot.selectedLabels.any { it.equals("shorts", ignoreCase = true) })
          FEED_INSTAGRAM_REELS ->
            packageName == "com.instagram.android" &&
              (snapshot.viewIds.any {
                it.contains("clips", ignoreCase = true) || it.contains("reel", ignoreCase = true)
              } ||
                snapshot.selectedLabels.any { it.equals("reels", ignoreCase = true) })
          FEED_TIKTOK ->
            (packageName == "com.zhiliaoapp.musically" ||
              packageName == "com.ss.android.ugc.trill") &&
              snapshot.texts.any {
                it.equals("For You", ignoreCase = true) || it.equals("Following", ignoreCase = true)
              }
          FEED_FACEBOOK_REELS ->
            packageName == "com.facebook.katana" &&
              (snapshot.viewIds.any { it.contains("reels", ignoreCase = true) } ||
                snapshot.selectedLabels.any { it.equals("reels", ignoreCase = true) })
          FEED_SNAPCHAT_SPOTLIGHT ->
            packageName == "com.snapchat.android" &&
              (snapshot.viewIds.any { it.contains("spotlight", ignoreCase = true) } ||
                snapshot.selectedLabels.any { it.equals("spotlight", ignoreCase = true) })
          else -> false
        }
      if (matched) {
        return ContentFilterMatch(rule, "Blocked short-form feed (${rule.pattern})")
      }
    }

    // 2. Website domain rules (browsers) - WEBSITE_ALLOW overrides WEBSITE_BLOCK
    if (isBrowser && websiteBlockRules.isNotEmpty()) {
      val candidateUrls = snapshot.urlTexts.ifEmpty { snapshot.texts }
      val explicitlyAllowed =
        websiteAllowRules.any { allowRule ->
          val allowedDomain = normalizeDomain(allowRule.pattern)
          allowedDomain.isNotBlank() &&
            candidateUrls.any { it.contains(allowedDomain, ignoreCase = true) }
        }
      if (!explicitlyAllowed) {
        for (rule in websiteBlockRules) {
          val domain = normalizeDomain(rule.pattern)
          if (domain.isBlank()) continue
          if (candidateUrls.any { it.contains(domain, ignoreCase = true) }) {
            return ContentFilterMatch(rule, "Blocked website domain: $domain")
          }
        }
      }
    }

    // 3. Keyword rules (title, URL bar, or visible feed text)
    if (keywordRules.isNotEmpty()) {
      val corpus = (snapshot.urlTexts + snapshot.texts).joinToString(" ")
      if (corpus.isNotBlank()) {
        for (rule in keywordRules) {
          val kw = rule.pattern.trim()
          if (kw.isBlank()) continue
          if (corpus.contains(kw, ignoreCase = true)) {
            return ContentFilterMatch(rule, "Matched blocked keyword: $kw")
          }
        }
      }
    }

    return null
  }

  private fun normalizeDomain(raw: String): String =
    raw
      .trim()
      .lowercase(Locale.US)
      .removePrefix("https://")
      .removePrefix("http://")
      .removePrefix("www.")
      .substringBefore("/")

  private data class WindowTextSnapshot(
    val texts: List<String>,
    val urlTexts: List<String>,
    val viewIds: List<String>,
    val selectedLabels: List<String>,
  )

  private fun collectWindowTextSnapshot(root: AccessibilityNodeInfo): WindowTextSnapshot {
    val texts = ArrayList<String>(48)
    val urlTexts = ArrayList<String>(8)
    val viewIds = ArrayList<String>(24)
    val selectedLabels = ArrayList<String>(8)
    val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
    queue.add(root to 0)
    var visited = 0
    while (queue.isNotEmpty() && visited < 85) {
      val (node, depth) = queue.removeFirst()
      visited++
      val viewId = runCatching { node.viewIdResourceName }.getOrNull().orEmpty()
      if (viewId.isNotBlank()) {
        viewIds.add(viewId)
      }
      val txt = runCatching { node.text?.toString() }.getOrNull().orEmpty().trim()
      val desc = runCatching { node.contentDescription?.toString() }.getOrNull().orEmpty().trim()
      if (txt.isNotBlank()) {
        texts.add(txt)
        if (
          viewId.contains("url", ignoreCase = true) ||
            viewId.contains("location", ignoreCase = true) ||
            viewId.contains("address", ignoreCase = true)
        ) {
          urlTexts.add(txt)
        }
        if (runCatching { node.isSelected }.getOrDefault(false)) {
          selectedLabels.add(txt)
        }
      }
      if (desc.isNotBlank() && desc != txt) {
        texts.add(desc)
        if (runCatching { node.isSelected }.getOrDefault(false)) {
          selectedLabels.add(desc)
        }
      }
      if (depth < 8) {
        val count = runCatching { node.childCount }.getOrDefault(0).coerceAtMost(24)
        for (i in 0 until count) {
          val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
          queue.add(child to (depth + 1))
        }
      }
    }
    return WindowTextSnapshot(texts, urlTexts, viewIds, selectedLabels)
  }
}

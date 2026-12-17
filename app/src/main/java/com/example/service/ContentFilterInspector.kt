package com.example.service

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.ContentFilterRuleEntity
import com.example.data.ContentFilterRuleType
import com.example.data.ContentFilterScopeMode
import java.util.Locale

data class ContentFilterMatch(
  val rule: ContentFilterRuleEntity,
  val detail: String,
)

data class WebsitePreset(
  val domain: String,
  val label: String,
)

object ContentFilterInspector {

  const val FEED_YOUTUBE_SHORTS = "FEED_YOUTUBE_SHORTS"
  const val FEED_INSTAGRAM_REELS = "FEED_INSTAGRAM_REELS"
  const val FEED_TIKTOK = "FEED_TIKTOK"
  const val FEED_FACEBOOK_REELS = "FEED_FACEBOOK_REELS"
  const val FEED_SNAPCHAT_SPOTLIGHT = "FEED_SNAPCHAT_SPOTLIGHT"

  val DISTRACTING_WEBSITE_PRESETS: List<WebsitePreset> =
    listOf(
      WebsitePreset("youtube.com", "YouTube"),
      WebsitePreset("youtube.com/shorts", "YouTube Shorts"),
      WebsitePreset("reddit.com", "Reddit"),
      WebsitePreset("tiktok.com", "TikTok"),
      WebsitePreset("instagram.com", "Instagram"),
      WebsitePreset("instagram.com/reels", "IG Reels"),
      WebsitePreset("x.com", "X (Twitter)"),
      WebsitePreset("facebook.com", "Facebook"),
      WebsitePreset("twitch.tv", "Twitch"),
      WebsitePreset("netflix.com", "Netflix"),
      WebsitePreset("snapchat.com", "Snapchat"),
      WebsitePreset("threads.net", "Threads"),
      WebsitePreset("pinterest.com", "Pinterest"),
      WebsitePreset("discord.com", "Discord"),
    )

  private val BROWSER_PACKAGES =
    setOf(
      "com.android.chrome",
      "com.chrome.beta",
      "com.chrome.dev",
      "com.chrome.canary",
      "org.mozilla.firefox",
      "org.mozilla.firefox_beta",
      "org.mozilla.fenix",
      "org.mozilla.focus",
      "com.sec.android.app.sbrowser",
      "com.sec.android.app.sbrowser.beta",
      "com.brave.browser",
      "com.opera.browser",
      "com.opera.mini.native",
      "com.opera.gx",
      "com.microsoft.emmx",
      "com.duckduckgo.mobile.android",
      "com.kiwibrowser.browser",
      "com.vivaldi.browser",
      "com.UCMobile.intl",
      "mark.via.gp",
      "com.ecosia.android",
      "com.qwant.liberty",
    )

  private val TIKTOK_PACKAGES =
    setOf(
      "com.zhiliaoapp.musically",
      "com.ss.android.ugc.trill",
      "com.ss.android.ugc.aweme",
    )

  private val URL_BAR_ID_HINTS =
    listOf(
      "url_bar",
      "url_field",
      "url_edit",
      "location_bar",
      "address_bar",
      "omnibox",
      "mozac_browser_toolbar_url_view",
      "toolbar_url",
      "url",
      "address",
      "location",
    )

  private val URL_TOKEN_REGEX =
    Regex("""(?:https?://)?([a-z0-9-]+(?:\.[a-z0-9-]+)+)(?::\d+)?(/[^\s?#]*)?""")

  fun isBrowserPackage(packageName: String): Boolean = BROWSER_PACKAGES.contains(packageName)

  fun normalizeWebsitePattern(raw: String): String {
    val cleaned =
      raw
        .trim()
        .lowercase(Locale.US)
        .removePrefix("https://")
        .removePrefix("http://")
        .removePrefix("www.")
        .removePrefix("m.")
        .trim('/')
    if (cleaned.isBlank()) return ""
    val slashIdx = cleaned.indexOf('/')
    return if (slashIdx < 0) {
      cleaned.substringBefore(':').trim('.')
    } else {
      val host = cleaned.substring(0, slashIdx).substringBefore(':').trim('.')
      val path = cleaned.substring(slashIdx).substringBefore('?').substringBefore('#').trimEnd('/')
      if (host.isBlank()) "" else if (path.isBlank()) host else "$host$path"
    }
  }

  fun displayFeedLabel(pattern: String): String =
    when (pattern.trim().uppercase(Locale.US)) {
      FEED_YOUTUBE_SHORTS -> "YouTube Shorts"
      FEED_INSTAGRAM_REELS -> "Instagram Reels"
      FEED_TIKTOK -> "TikTok Feed"
      FEED_FACEBOOK_REELS -> "Facebook Reels"
      FEED_SNAPCHAT_SPOTLIGHT -> "Snapchat Spotlight"
      else -> pattern
    }

  fun mayApplyToPackage(
    packageName: String,
    rules: List<ContentFilterRuleEntity>,
    isLockActive: Boolean,
    activeListId: Long? = null,
  ): Boolean {
    if (rules.isEmpty() || packageName.isBlank()) return false
    var cachedIsBrowser: Boolean? = null
    for (rule in rules) {
      if (!rule.enabled) continue
      val inScope =
        when (rule.scopeMode) {
          ContentFilterScopeMode.ALWAYS -> true
          ContentFilterScopeMode.DURING_LOCK -> isLockActive
          ContentFilterScopeMode.LIST_ONLY ->
            isLockActive && activeListId != null && rule.linkedListId == activeListId
          else -> false
        }
      if (!inScope) continue
      when (rule.ruleType) {
        ContentFilterRuleType.KEYWORD_BLOCK -> {
          if (rule.pattern.isNotBlank()) return true
        }
        ContentFilterRuleType.WEBSITE_BLOCK -> {
          val browser =
            cachedIsBrowser ?: BROWSER_PACKAGES.contains(packageName).also { cachedIsBrowser = it }
          if (browser) return true
        }
        ContentFilterRuleType.FEED_BLOCK -> {
          when (rule.pattern.trim().uppercase(Locale.US)) {
            FEED_YOUTUBE_SHORTS ->
              if (
                packageName == "com.google.android.youtube" ||
                  packageName == "app.revanced.android.youtube"
              ) {
                return true
              }
            FEED_INSTAGRAM_REELS -> if (packageName == "com.instagram.android") return true
            FEED_TIKTOK -> if (TIKTOK_PACKAGES.contains(packageName)) return true
            FEED_FACEBOOK_REELS ->
              if (packageName == "com.facebook.katana" || packageName == "com.facebook.lite") {
                return true
              }
            FEED_SNAPCHAT_SPOTLIGHT -> if (packageName == "com.snapchat.android") return true
          }
        }
      }
    }
    return false
  }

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

    val snapshot = collectWindowTextSnapshot(rootNode)
    val isBrowser = BROWSER_PACKAGES.contains(packageName) || snapshot.urlTexts.isNotEmpty()

    // 1. Short-Form Feed rules
    for (rule in feedRules) {
      val matched =
        when (rule.pattern.trim().uppercase(Locale.US)) {
          FEED_YOUTUBE_SHORTS ->
            (packageName == "com.google.android.youtube" ||
              packageName == "app.revanced.android.youtube") &&
              (snapshot.viewIds.any { id ->
                id.contains("reel_watch", ignoreCase = true) ||
                  id.contains("reel_player", ignoreCase = true) ||
                  id.contains("reel_recycler", ignoreCase = true) ||
                  id.contains("reel_progress", ignoreCase = true) ||
                  id.contains("shorts_player", ignoreCase = true) ||
                  id.contains("shorts_container", ignoreCase = true) ||
                  id.contains("shorts_video", ignoreCase = true)
              } ||
                snapshot.selectedLabels.any { label ->
                  label.equals("shorts", ignoreCase = true) ||
                    label.startsWith("shorts,", ignoreCase = true) ||
                    label.startsWith("shorts ", ignoreCase = true)
                })
          FEED_INSTAGRAM_REELS ->
            packageName == "com.instagram.android" &&
              (snapshot.viewIds.any { id ->
                id.contains("clips_viewer", ignoreCase = true) ||
                  id.contains("clips_video", ignoreCase = true) ||
                  id.contains("clips_author", ignoreCase = true) ||
                  id.contains("clips_caption", ignoreCase = true) ||
                  id.contains("clips_audio", ignoreCase = true) ||
                  id.contains("clips_ufi", ignoreCase = true) ||
                  id.contains("clips_item", ignoreCase = true) ||
                  id.contains("reel_viewer", ignoreCase = true)
              } ||
                snapshot.selectedLabels.any { label ->
                  label.equals("reels", ignoreCase = true) ||
                    label.startsWith("reels,", ignoreCase = true)
                })
          FEED_TIKTOK ->
            TIKTOK_PACKAGES.contains(packageName)
          FEED_FACEBOOK_REELS ->
            (packageName == "com.facebook.katana" || packageName == "com.facebook.lite") &&
              (snapshot.viewIds.any { id ->
                id.contains("reels_viewer", ignoreCase = true) ||
                  id.contains("reels_player", ignoreCase = true) ||
                  id.contains("fb_shorts", ignoreCase = true) ||
                  id.contains("reels_tab_container", ignoreCase = true)
              } ||
                snapshot.selectedLabels.any { label ->
                  label.equals("reels", ignoreCase = true) ||
                    label.startsWith("reels,", ignoreCase = true)
                })
          FEED_SNAPCHAT_SPOTLIGHT ->
            packageName == "com.snapchat.android" &&
              (snapshot.viewIds.any { id ->
                id.contains("spotlight", ignoreCase = true)
              } ||
                snapshot.selectedLabels.any { label ->
                  label.equals("spotlight", ignoreCase = true) ||
                    label.startsWith("spotlight,", ignoreCase = true)
                })
          else -> false
        }
      if (matched) {
        return ContentFilterMatch(
          rule = rule,
          detail = "Blocked short-form feed: ${displayFeedLabel(rule.pattern)}",
        )
      }
    }

    // 2. Website domain & path rules (browsers) - WEBSITE_ALLOW overrides WEBSITE_BLOCK
    if (isBrowser && websiteBlockRules.isNotEmpty()) {
      val candidateUrls = snapshot.urlTexts.ifEmpty { snapshot.texts }
      val explicitlyAllowed =
        websiteAllowRules.any { allowRule ->
          val normalizedAllow = normalizeWebsitePattern(allowRule.pattern)
          normalizedAllow.isNotBlank() &&
            candidateUrls.any { candidate -> urlTextMatchesPattern(candidate, normalizedAllow) }
        }
      if (!explicitlyAllowed) {
        for (rule in websiteBlockRules) {
          val normalizedRule = normalizeWebsitePattern(rule.pattern)
          if (normalizedRule.isBlank()) continue
          if (candidateUrls.any { candidate -> urlTextMatchesPattern(candidate, normalizedRule) }) {
            return ContentFilterMatch(rule, "Blocked website: $normalizedRule")
          }
        }
      }
    }

    // 3. Keyword rules (title, URL bar, or visible feed text)
    if (keywordRules.isNotEmpty()) {
      val corpus = (snapshot.urlTexts + snapshot.texts + snapshot.selectedLabels).joinToString(" ")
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

  internal fun urlTextMatchesPattern(candidateText: String, normalizedPattern: String): Boolean {
    if (candidateText.isBlank() || normalizedPattern.isBlank()) return false
    val slashIdx = normalizedPattern.indexOf('/')
    val ruleHost = if (slashIdx < 0) normalizedPattern else normalizedPattern.substring(0, slashIdx)
    val rulePath = if (slashIdx < 0) "" else normalizedPattern.substring(slashIdx).lowercase(Locale.US)
    val lowered = candidateText.trim().lowercase(Locale.US)

    val matches = URL_TOKEN_REGEX.findAll(lowered).toList()
    if (matches.isEmpty()) {
      return false
    }
    return matches.any { m ->
      val rawHost = m.groupValues[1].removePrefix("www.").removePrefix("m.").trim('.')
      val rawPath = m.groupValues[2].trimEnd('/')
      val hostMatched = rawHost == ruleHost || rawHost.endsWith(".$ruleHost")
      if (!hostMatched) {
        false
      } else if (rulePath.isEmpty()) {
        true
      } else {
        rawPath == rulePath || rawPath.startsWith("$rulePath/")
      }
    }
  }

  private data class WindowTextSnapshot(
    val texts: List<String>,
    val urlTexts: List<String>,
    val viewIds: List<String>,
    val selectedLabels: List<String>,
  )

  private fun isLikelyUrlBarViewId(viewId: String): Boolean {
    if (viewId.isBlank()) return false
    val localId = viewId.substringAfter(":id/", viewId).lowercase(Locale.US)
    return URL_BAR_ID_HINTS.any { hint -> localId.contains(hint) }
  }

  private fun collectWindowTextSnapshot(root: AccessibilityNodeInfo): WindowTextSnapshot {
    val texts = ArrayList<String>(96)
    val urlTexts = ArrayList<String>(12)
    val viewIds = ArrayList<String>(48)
    val selectedLabels = ArrayList<String>(12)
    val queue = ArrayDeque<Triple<AccessibilityNodeInfo, Int, Boolean>>()
    queue.add(Triple(root, 0, false))
    var visited = 0
    while (queue.isNotEmpty() && visited < 450) {
      val (node, depth, selectedFromAncestor) = queue.removeFirst()
      visited++
      val viewId = runCatching { node.viewIdResourceName }.getOrNull().orEmpty()
      if (viewId.isNotBlank()) {
        viewIds.add(viewId)
      }
      val nodeSelected = selectedFromAncestor || runCatching { node.isSelected }.getOrDefault(false)
      val isUrlBar = isLikelyUrlBarViewId(viewId)
      val txt = runCatching { node.text?.toString() }.getOrNull().orEmpty().trim()
      val desc = runCatching { node.contentDescription?.toString() }.getOrNull().orEmpty().trim()
      val hint =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          runCatching { node.hintText?.toString() }.getOrNull().orEmpty().trim()
        } else {
          ""
        }

      if (txt.isNotBlank()) {
        texts.add(txt)
        if (isUrlBar) {
          urlTexts.add(txt)
        }
        if (nodeSelected) {
          selectedLabels.add(txt)
        }
      }
      if (desc.isNotBlank() && desc != txt) {
        texts.add(desc)
        if (isUrlBar) {
          urlTexts.add(desc)
        }
        if (nodeSelected) {
          selectedLabels.add(desc)
        }
      }
      if (isUrlBar && hint.isNotBlank() && hint != txt && hint != desc) {
        urlTexts.add(hint)
      }

      if (depth < 24) {
        val count = runCatching { node.childCount }.getOrDefault(0).coerceAtMost(50)
        for (i in 0 until count) {
          val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
          queue.add(Triple(child, depth + 1, nodeSelected))
        }
      }
    }
    return WindowTextSnapshot(texts, urlTexts, viewIds, selectedLabels)
  }
}

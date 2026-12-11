package com.example

import com.example.domain.SearchMatchEngine
import com.example.domain.WikiCatalog
import com.example.domain.WikiDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAndWikiTest {

  @Test
  fun tokenizeNormalizesCaseSplitsWhitespaceAndDeduplicates() {
    assertEquals(emptyList<String>(), SearchMatchEngine.tokenize(""))
    assertEquals(emptyList<String>(), SearchMatchEngine.tokenize("   \t\n  "))
    assertEquals(
      listOf("lock", "now", "timer"),
      SearchMatchEngine.tokenize("  Lock   NOW\tlock  timer  "),
    )
  }

  @Test
  fun findRangesHandlesCaseInsensitivityRepeatedHitsAndOverlapMerging() {
    val repeated = SearchMatchEngine.findRanges("Lock lock LOCK", "lock")
    assertEquals(listOf(0..3, 5..8, 10..13), repeated)

    // Overlapping tokens "pass" (0..3) and "ssword" (2..7) merge into 0..7
    val overlapping = SearchMatchEngine.findRanges("Password", listOf("pass", "ssword"))
    assertEquals(listOf(0..7), overlapping)

    // Touching tokens "app" (0..2) and "lock" (3..6) merge into 0..6
    val touching = SearchMatchEngine.findRanges("AppLock mode", listOf("app", "lock"))
    assertEquals(listOf(0..6), touching)

    assertEquals(emptyList<IntRange>(), SearchMatchEngine.findRanges("Hello", ""))
    assertEquals(emptyList<IntRange>(), SearchMatchEngine.findRanges("", "hello"))
  }

  @Test
  fun indexMatchesOrdersByReadingOrderAndSupportsFallbackHits() {
    data class Row(val id: String, val title: String, val subtitle: String)

    val rows =
      listOf(
        Row("a", "Quick Lock", "Lock phone instantly"),
        Row("b", "Hidden Match", "Matched via keyword only"),
        Row("c", "Accountability Lock", "Separate password"),
      )

    val withoutFallback =
      SearchMatchEngine.indexMatches(
        items = rows,
        query = "lock",
        itemKey = { it.id },
        itemFields = { listOf("title" to it.title, "subtitle" to it.subtitle) },
        includeFallbackWhenNoFieldMatches = false,
      )
    assertEquals(3, withoutFallback.size)
    assertEquals(listOf(0, 1, 2), withoutFallback.map { it.globalIndex })
    assertEquals("a", withoutFallback[0].itemKey)
    assertEquals("title", withoutFallback[0].fieldKey)
    assertEquals(6..9, withoutFallback[0].range)
    assertEquals("a", withoutFallback[1].itemKey)
    assertEquals("subtitle", withoutFallback[1].fieldKey)
    assertEquals(0..3, withoutFallback[1].range)
    assertEquals("c", withoutFallback[2].itemKey)
    assertEquals(2, withoutFallback[2].itemListIndex)

    val withFallback =
      SearchMatchEngine.indexMatches(
        items = rows,
        query = "lock",
        itemKey = { it.id },
        itemFields = { listOf("title" to it.title, "subtitle" to it.subtitle) },
        includeFallbackWhenNoFieldMatches = true,
      )
    assertEquals(4, withFallback.size)
    assertEquals("b", withFallback[2].itemKey)
    assertEquals(SearchMatchEngine.FALLBACK_FIELD_KEY, withFallback[2].fieldKey)
    assertNull(withFallback[2].range)
    assertEquals("c", withFallback[3].itemKey)
    assertEquals(3, withFallback[3].globalIndex)
  }

  @Test
  fun stepIndexAndClampIndexHandleZeroOneAndWrapAround() {
    assertEquals(-1, SearchMatchEngine.stepIndex(0, 0, +1))
    assertEquals(-1, SearchMatchEngine.stepIndex(0, 0, -1))
    assertEquals(0, SearchMatchEngine.stepIndex(0, 1, +1))
    assertEquals(0, SearchMatchEngine.stepIndex(0, 1, -1))
    assertEquals(0, SearchMatchEngine.stepIndex(-1, 5, +1))
    assertEquals(4, SearchMatchEngine.stepIndex(-1, 5, -1))
    assertEquals(0, SearchMatchEngine.stepIndex(4, 5, +1))
    assertEquals(4, SearchMatchEngine.stepIndex(0, 5, -1))
    assertEquals(2, SearchMatchEngine.stepIndex(1, 5, +1))
    assertEquals(1, SearchMatchEngine.stepIndex(2, 5, -1))

    assertEquals(-1, SearchMatchEngine.clampIndex(2, 0))
    assertEquals(0, SearchMatchEngine.clampIndex(-1, 3))
    assertEquals(2, SearchMatchEngine.clampIndex(2, 3))
    assertEquals(2, SearchMatchEngine.clampIndex(9, 3))
  }

  @Test
  fun wikiCatalogHasValidStructureUniqueIdsAndVerifiedDeepLinks() {
    val chapters = WikiCatalog.chapters
    assertEquals(13, chapters.size)
    assertEquals((1..13).toList(), chapters.map { it.number })
    assertEquals(chapters.size, chapters.map { it.id }.toSet().size)

    val allSectionIds = mutableSetOf<String>()
    val validPreferencesTargets =
      setOf(
        "quick_lock_presets",
        "pre_lock_delay",
        "warn_zero_allowed",
        "extend_active_lock",
        "strict_no_cancel",
        "allowlist_enforcement_action",
        "delay_schedule_lock_until_close",
        "daily_launch_limits",
        "auto_block_new_installs",
        "app_open_biometric",
        "haptic_feedback",
        "lock_event_log_limit",
        "time_format",
      )
    val validCosmeticsTargets =
      setOf(
        "drawer_layout",
        "floating_drawer_button",
        "drawer_header_options",
        "app_theme",
        "themed_app_icon",
        "quick_tile_widgets",
        "card_density",
        "blocked_popup_customization",
      )
    val validDrawerTargets = setOf("drawer_profiles")
    val validAdvancedTargets =
      setOf(
        "deactivation_password",
        "accountability_lock",
        "extended_duration",
        "pre_allowed_exemptions",
        "face_unlock_guard",
        "guard_android_settings",
        "schedule_auto_lock",
        "require_password_disable_active_schedule",
        "blocklist_block_action",
        "blocked_popup_early_deactivate",
        "notification_mute",
        "daily_budget_reset",
        "lock_engine",
        "external_automation",
        "content_filters",
        "context_triggers",
        "security_audit",
        "lock_event_log",
      )
    val validAccountabilityTargets =
      setOf("password", "app_lock", "schedule_lock", "cooldown", "partner_nfc_qr")
    val validMainTabs = setOf("lock_now", "allowlist", "schedules", "stats", "settings")

    for (chapter in chapters) {
      assertTrue("Chapter ${chapter.id} title blank", chapter.title.isNotBlank())
      assertTrue("Chapter ${chapter.id} summary blank", chapter.summary.isNotBlank())
      assertTrue("Chapter ${chapter.id} has no sections", chapter.sections.isNotEmpty())
      val chapterLinks = chapter.sections.flatMap { it.links }
      assertTrue("Chapter ${chapter.id} has no clickable deep links", chapterLinks.isNotEmpty())

      for (section in chapter.sections) {
        assertTrue("Duplicate section id: ${section.id}", allSectionIds.add(section.id))
        assertTrue("Section ${section.id} heading blank", section.heading.isNotBlank())
        assertTrue("Section ${section.id} body blank", section.body.isNotBlank())
        for (link in section.links) {
          assertTrue("Link label blank in ${section.id}", link.label.isNotBlank())
          when (val dest = link.destination) {
            is WikiDestination.Preferences ->
              if (dest.scrollTo != null) {
                assertTrue(
                  "Unknown Preferences scrollTo '${dest.scrollTo}' in ${section.id}",
                  dest.scrollTo in validPreferencesTargets,
                )
              }
            is WikiDestination.Cosmetics ->
              if (dest.scrollTo != null) {
                assertTrue(
                  "Unknown Cosmetics scrollTo '${dest.scrollTo}' in ${section.id}",
                  dest.scrollTo in validCosmeticsTargets,
                )
              }
            is WikiDestination.DrawerOrganizer ->
              if (dest.scrollTo != null) {
                assertTrue(
                  "Unknown DrawerOrganizer scrollTo '${dest.scrollTo}' in ${section.id}",
                  dest.scrollTo in validDrawerTargets,
                )
              }
            is WikiDestination.AdvancedSettings ->
              if (dest.scrollTo != null) {
                assertTrue(
                  "Unknown AdvancedSettings scrollTo '${dest.scrollTo}' in ${section.id}",
                  dest.scrollTo in validAdvancedTargets,
                )
              }
            is WikiDestination.AccountabilityLock ->
              if (dest.scrollTo != null) {
                assertTrue(
                  "Unknown AccountabilityLock scrollTo '${dest.scrollTo}' in ${section.id}",
                  dest.scrollTo in validAccountabilityTargets,
                )
              }
            is WikiDestination.MainTab ->
              assertTrue(
                "Unknown MainTab routeKey '${dest.routeKey}' in ${section.id}",
                dest.routeKey in validMainTabs,
              )
            WikiDestination.Setup,
            WikiDestination.ContentFilters,
            WikiDestination.ContextTriggers,
            WikiDestination.SecurityAudit,
            WikiDestination.LockEventLog,
            WikiDestination.StatsAppFilter,
            WikiDestination.Changelog,
            WikiDestination.PrivacyPolicy -> Unit
          }
        }
      }
    }

    assertEquals(allSectionIds.size, WikiCatalog.totalSectionCount)
    assertTrue(WikiCatalog.totalSectionCount >= 25)
  }

  @Test
  fun wikiSearchFindsKeyTopicsAcrossChapters() {
    val keyQueries =
      listOf(
        "PBKDF2",
        "cooldown",
        "restricted settings",
        "Onyx Blue",
        "Preferences",
        "Notification Muting",
        "NFC",
        "Heat Map",
      )
    for (query in keyQueries) {
      val hits =
        SearchMatchEngine.indexMatches(
          items = WikiCatalog.chapters,
          query = query,
          itemKey = { it.id },
          itemFields = { WikiCatalog.chapterSearchFields(it) },
        )
      assertFalse("Expected Wiki search hits for '$query'", hits.isEmpty())
    }
  }
}

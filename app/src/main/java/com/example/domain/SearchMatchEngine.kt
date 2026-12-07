package com.example.domain

/**
 * A single navigable search match occurrence across any searchable list or document.
 *
 * [range] is the character range inside the specific field identified by ([itemKey], [fieldKey]),
 * or `null` for an item-level fallback match (e.g. a setting matching an internal keyword or an app
 * matching its package name when only the app label is displayed).
 */
data class SearchMatchOccurrence(
  val globalIndex: Int,
  val itemKey: String,
  val itemListIndex: Int,
  val fieldKey: String,
  val range: IntRange?,
)

/**
 * Pure, case-insensitive multi-term search matching & sequential navigation engine shared across
 * all search bars in Allagí (Change Log, In-App Wiki, Settings, App List Editor, Tracked Apps, and
 * the Allowed Apps Drawer).
 */
object SearchMatchEngine {

  /**
   * Splits [query] on whitespace into distinct, non-empty lowercase search tokens.
   */
  fun tokenize(query: String): List<String> {
    val trimmed = query.trim().lowercase()
    if (trimmed.isEmpty()) return emptyList()
    return trimmed
      .split(Regex("\\s+"))
      .filter { it.isNotEmpty() }
      .distinct()
  }

  /**
   * Finds all non-overlapping, sorted character ranges in [text] that match any token in [tokens]
   * (case-insensitively). Overlapping or touching hits from multiple tokens are merged into clean
   * contiguous highlights in reading order.
   */
  fun findRanges(text: String, tokens: List<String>): List<IntRange> {
    if (text.isEmpty() || tokens.isEmpty()) return emptyList()
    val lowered = text.lowercase()
    val raw = ArrayList<IntRange>()
    for (token in tokens) {
      if (token.isEmpty()) continue
      var start = 0
      while (start <= lowered.length - token.length) {
        val found = lowered.indexOf(token, startIndex = start)
        if (found < 0) break
        raw.add(found until (found + token.length))
        // Advance past this match start by token length for clean non-overlapping same-token hits
        start = found + token.length
      }
    }
    if (raw.isEmpty()) return emptyList()
    raw.sortWith(compareBy<IntRange>({ it.first }, { it.last }))
    val merged = ArrayList<IntRange>(raw.size)
    var current = raw[0]
    for (i in 1 until raw.size) {
      val next = raw[i]
      if (next.first <= current.last + 1) {
        if (next.last > current.last) {
          current = current.first..next.last
        }
      } else {
        merged.add(current)
        current = next
      }
    }
    merged.add(current)
    return merged
  }

  /** Convenience overload taking a raw query string. */
  fun findRanges(text: String, query: String): List<IntRange> =
    findRanges(text, tokenize(query))

  /**
   * Collects sequential [SearchMatchOccurrence] entries across structured items in reading order.
   *
   * Each element supplied by [itemFields] returns the ordered list of `(fieldKey, fieldText)` pairs
   * displayed for that item. If [includeFallbackWhenNoFieldMatches] is `true` and an item has zero
   * visible field hits (for instance, a filtered setting matched via an invisible search keyword or
   * an app matched via package name), a single fallback occurrence with `range = null` is added so
   * the match counter and prev/next arrows always include every visible filtered result.
   */
  fun <T> indexMatches(
    items: List<T>,
    query: String,
    itemKey: (T) -> String,
    itemFields: (T) -> List<Pair<String, String>>,
    includeFallbackWhenNoFieldMatches: Boolean = false,
  ): List<SearchMatchOccurrence> {
    val tokens = tokenize(query)
    if (tokens.isEmpty() || items.isEmpty()) return emptyList()
    val results = ArrayList<SearchMatchOccurrence>()
    var globalIdx = 0
    items.forEachIndexed { listIndex, item ->
      val key = itemKey(item)
      var itemHitCount = 0
      val fields = itemFields(item)
      for ((fieldKey, fieldText) in fields) {
        val ranges = findRanges(fieldText, tokens)
        for (range in ranges) {
          results.add(
            SearchMatchOccurrence(
              globalIndex = globalIdx++,
              itemKey = key,
              itemListIndex = listIndex,
              fieldKey = fieldKey,
              range = range,
            )
          )
          itemHitCount++
        }
      }
      if (includeFallbackWhenNoFieldMatches && itemHitCount == 0) {
        results.add(
          SearchMatchOccurrence(
            globalIndex = globalIdx++,
            itemKey = key,
            itemListIndex = listIndex,
            fieldKey = FALLBACK_FIELD_KEY,
            range = null,
          )
        )
      }
    }
    return results
  }

  /**
   * Steps [currentIndex] forward (`delta = +1`) or backward (`delta = -1`) across [totalMatches]
   * with clean wrap-around. Returns `-1` when [totalMatches] <= 0.
   */
  fun stepIndex(currentIndex: Int, totalMatches: Int, delta: Int): Int {
    if (totalMatches <= 0) return -1
    if (currentIndex !in 0 until totalMatches) {
      return if (delta >= 0) 0 else totalMatches - 1
    }
    return ((currentIndex + delta) % totalMatches + totalMatches) % totalMatches
  }

  /**
   * Clamps [currentIndex] safely when [totalMatches] changes due to filter or sort updates.
   * Returns `-1` if no matches remain, or keeps a valid `0 until totalMatches` index.
   */
  fun clampIndex(currentIndex: Int, totalMatches: Int): Int {
    if (totalMatches <= 0) return -1
    if (currentIndex < 0) return 0
    return currentIndex.coerceAtMost(totalMatches - 1)
  }

  const val FALLBACK_FIELD_KEY = "__fallback__"
}

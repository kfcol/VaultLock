package com.example.domain

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

const val MAX_ACCOUNTABILITY_PASSWORDS = 5

data class AccountabilityPasswordRecord(
  val slotIndex: Int,
  val label: String,
  val salt: String,
  val hash: String,
  val updatedAtMillis: Long = System.currentTimeMillis(),
  val enabled: Boolean = true,
  val disabledByAdmin: Boolean = false,
) {
  val isAdmin: Boolean
    get() = slotIndex == 1
}

data class AccountabilityPasswordSlotSummary(
  val slotIndex: Int,
  val label: String,
  val isSet: Boolean,
  val updatedAtMillis: Long = 0L,
  val enabled: Boolean = true,
  val disabledByAdmin: Boolean = false,
  val hasNfc: Boolean = false,
  val hasQr: Boolean = false,
) {
  val isAdmin: Boolean
    get() = slotIndex == 1
}

data class AccountabilitySessionPartner(
  val slotIndex: Int,
  val label: String,
  val isAdmin: Boolean = slotIndex == 1,
)

/**
 * One-way salted key derivation and constant-time verification for Accountability Lock passwords.
 *
 * Uses PBKDF2WithHmacSHA256 (120,000 iterations, 256-bit key) on Android 8+ (API 26+) and
 * falls back cleanly to PBKDF2WithHmacSHA1 (120,000 iterations) on Android 7 (API 24-25).
 * Passwords are never stored or logged in plaintext.
 */
object AccountabilityPasswordHelper {

  private const val SALT_BYTES = 16
  private const val KEY_LENGTH_BITS = 256
  private const val DEFAULT_ITERATIONS = 120_000
  private const val TAG_PBKDF2_SHA256 = "pbkdf2_sha256"
  private const val TAG_PBKDF2_SHA1 = "pbkdf2_sha1"
  private const val ALG_PBKDF2_SHA256 = "PBKDF2WithHmacSHA256"
  private const val ALG_PBKDF2_SHA1 = "PBKDF2WithHmacSHA1"

  fun hashPassword(password: String): Pair<String, String> {
    val salt = ByteArray(SALT_BYTES)
    SecureRandom().nextBytes(salt)
    val (tag, derived) = deriveKeyPreferred(password, salt, DEFAULT_ITERATIONS)
    val saltEncoded = Base64.encodeToString(salt, Base64.NO_WRAP)
    val hashEncoded = "$tag:$DEFAULT_ITERATIONS:${Base64.encodeToString(derived, Base64.NO_WRAP)}"
    return saltEncoded to hashEncoded
  }

  fun verifyPassword(
    candidate: String,
    saltEncoded: String,
    expectedHashRecord: String,
  ): Boolean {
    if (candidate.isEmpty() || saltEncoded.isBlank() || expectedHashRecord.isBlank()) return false
    val salt = runCatching { Base64.decode(saltEncoded, Base64.NO_WRAP) }.getOrNull() ?: return false
    val parts = expectedHashRecord.split(":")
    if (parts.size != 3) return false
    val tag = parts[0]
    val iterations = parts[1].toIntOrNull()?.takeIf { it in 10_000..1_000_000 } ?: return false
    val expected = runCatching { Base64.decode(parts[2], Base64.NO_WRAP) }.getOrNull() ?: return false
    val algorithm =
      when (tag) {
        TAG_PBKDF2_SHA256 -> ALG_PBKDF2_SHA256
        TAG_PBKDF2_SHA1 -> ALG_PBKDF2_SHA1
        else -> return false
      }
    val actual =
      runCatching { deriveKey(password = candidate, salt = salt, iterations = iterations, algorithm = algorithm) }
        .getOrNull() ?: return false
    return MessageDigest.isEqual(actual, expected)
  }

  private fun deriveKeyPreferred(
    password: String,
    salt: ByteArray,
    iterations: Int,
  ): Pair<String, ByteArray> {
    val sha256 =
      runCatching {
        deriveKey(password = password, salt = salt, iterations = iterations, algorithm = ALG_PBKDF2_SHA256)
      }.getOrNull()
    if (sha256 != null) {
      return TAG_PBKDF2_SHA256 to sha256
    }
    return TAG_PBKDF2_SHA1 to
      deriveKey(password = password, salt = salt, iterations = iterations, algorithm = ALG_PBKDF2_SHA1)
  }

  private fun deriveKey(
    password: String,
    salt: ByteArray,
    iterations: Int,
    algorithm: String,
  ): ByteArray {
    val chars = password.toCharArray()
    val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
    return try {
      SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
      chars.fill('\u0000')
    }
  }
}

/**
 * Customizable wrong-attempt cooldown settings for Accountability Password prompts.
 *
 * Delays strictly stop escalating at [maxSeconds] and repeat that value forever so a user can
 * never trigger an exponentially growing or permanent lockout from typos. A hard safety ceiling
 * of [MAX_ALLOWED_SECONDS] (5 minutes) is enforced on all configurations.
 */
data class AccountabilityCooldownConfig(
  val enabled: Boolean = true,
  val freeAttempts: Int = DEFAULT_FREE_ATTEMPTS,
  val tier1Seconds: Int = DEFAULT_TIER1_SECONDS,
  val tier2Seconds: Int = DEFAULT_TIER2_SECONDS,
  val maxSeconds: Int = DEFAULT_MAX_SECONDS,
) {
  fun sanitized(): AccountabilityCooldownConfig {
    val safeFree = freeAttempts.coerceIn(MIN_FREE_ATTEMPTS, MAX_FREE_ATTEMPTS)
    val safeMax = maxSeconds.coerceIn(MIN_DELAY_SECONDS, MAX_ALLOWED_SECONDS)
    val safeTier2 = tier2Seconds.coerceIn(MIN_DELAY_SECONDS, safeMax)
    val safeTier1 = tier1Seconds.coerceIn(MIN_DELAY_SECONDS, safeTier2)
    return copy(
      freeAttempts = safeFree,
      tier1Seconds = safeTier1,
      tier2Seconds = safeTier2,
      maxSeconds = safeMax,
    )
  }

  /**
   * Returns the delay in seconds after [consecutiveFailures] failed attempts (1-based).
   * - `1..freeAttempts` -> `0s`
   * - next 3 wrong attempts -> `tier1Seconds`
   * - next 2 wrong attempts -> `tier2Seconds`
   * - all subsequent wrong attempts -> `maxSeconds` (repeating cap, never increases further)
   */
  fun delaySecondsForFailureCount(consecutiveFailures: Int): Int {
    if (!enabled || consecutiveFailures <= 0) return 0
    val safe = sanitized()
    if (consecutiveFailures <= safe.freeAttempts) return 0
    val over = consecutiveFailures - safe.freeAttempts
    return when {
      over <= TIER1_ATTEMPT_COUNT -> safe.tier1Seconds
      over <= TIER1_ATTEMPT_COUNT + TIER2_ATTEMPT_COUNT -> safe.tier2Seconds
      else -> safe.maxSeconds
    }
  }

  fun matchingPreset(): AccountabilityCooldownPreset? {
    val safe = sanitized()
    return AccountabilityCooldownPreset.entries.firstOrNull { preset ->
      preset.tier1Seconds == safe.tier1Seconds &&
        preset.tier2Seconds == safe.tier2Seconds &&
        preset.maxSeconds == safe.maxSeconds
    }
  }

  fun previewSummary(): String {
    if (!enabled) return "Cooldown disabled — unlimited immediate retries allowed."
    val safe = sanitized()
    val t1Start = safe.freeAttempts + 1
    val t1End = safe.freeAttempts + TIER1_ATTEMPT_COUNT
    val t2Start = t1End + 1
    val t2End = t1End + TIER2_ATTEMPT_COUNT
    val maxStart = t2End + 1
    val freePart =
      when (safe.freeAttempts) {
        0 -> null
        1 -> "Try 1: no wait"
        else -> "Tries 1–${safe.freeAttempts}: no wait"
      }
    val parts =
      listOfNotNull(
        freePart,
        "$t1Start–$t1End: ${formatCooldownDuration(safe.tier1Seconds)}",
        "$t2Start–$t2End: ${formatCooldownDuration(safe.tier2Seconds)}",
        "$maxStart+: ${formatCooldownDuration(safe.maxSeconds)} repeating",
      )
    return parts.joinToString(" • ")
  }

  companion object {
    const val MIN_FREE_ATTEMPTS = 0
    const val MAX_FREE_ATTEMPTS = 10
    const val MIN_DELAY_SECONDS = 1
    const val MAX_ALLOWED_SECONDS = 86_400 // 24-hour hard safety ceiling

    const val DEFAULT_FREE_ATTEMPTS = 4
    const val DEFAULT_TIER1_SECONDS = 15
    const val DEFAULT_TIER2_SECONDS = 30
    const val DEFAULT_MAX_SECONDS = 60

    const val TIER1_ATTEMPT_COUNT = 3
    const val TIER2_ATTEMPT_COUNT = 2

    val FREE_ATTEMPT_OPTIONS = listOf(0, 2, 3, 4, 5, 8, 10)
    val TIER1_SECOND_OPTIONS = listOf(5, 10, 15, 30, 60, 120)
    val TIER2_SECOND_OPTIONS = listOf(10, 15, 30, 60, 120, 180, 300)
    val MAX_SECOND_OPTIONS = listOf(15, 30, 60, 120, 180, 300)

    fun formatCooldownDuration(seconds: Int): String {
      val s = seconds.coerceAtLeast(0)
      val hours = s / 3_600
      val mins = (s % 3_600) / 60
      val rem = s % 60
      return buildList {
        if (hours > 0) add("${hours}h")
        if (mins > 0) add("${mins}m")
        if (rem > 0 || isEmpty()) add("${rem}s")
      }.joinToString(" ")
    }

    /** Picks the largest exact unit (Hr, Min, or Sec) representing [seconds] without remainder. */
    fun decomposeToUnit(seconds: Int): Pair<Int, CooldownTimeUnit> {
      val clamped = seconds.coerceIn(MIN_DELAY_SECONDS, MAX_ALLOWED_SECONDS)
      return when {
        clamped % 3_600 == 0 -> (clamped / 3_600) to CooldownTimeUnit.HOURS
        clamped % 60 == 0 -> (clamped / 60) to CooldownTimeUnit.MINUTES
        else -> clamped to CooldownTimeUnit.SECONDS
      }
    }

    /** Converts a typed value + unit into seconds clamped to `[MIN_DELAY_SECONDS, MAX_ALLOWED_SECONDS]`. */
    fun toClampedSeconds(rawValue: Long, unit: CooldownTimeUnit): Int {
      if (rawValue <= 0L) return MIN_DELAY_SECONDS
      val maxForUnit = (MAX_ALLOWED_SECONDS / unit.secondsPerUnit).toLong()
      val safeVal = rawValue.coerceAtMost(maxForUnit)
      return (safeVal * unit.secondsPerUnit).toInt().coerceIn(MIN_DELAY_SECONDS, MAX_ALLOWED_SECONDS)
    }
  }
}

enum class CooldownTimeUnit(
  val shortLabel: String,
  val secondsPerUnit: Int,
  val maxInputValue: Int,
) {
  SECONDS("Sec", 1, 86_400),
  MINUTES("Min", 60, 1_440),
  HOURS("Hr", 3_600, 24),
}

enum class AccountabilityCooldownPreset(
  val label: String,
  val tier1Seconds: Int,
  val tier2Seconds: Int,
  val maxSeconds: Int,
) {
  GENTLE("Gentle", 5, 15, 30),
  STANDARD("Standard", 15, 30, 60),
  FIRM("Firm", 30, 60, 120),
  STRICT("Strict", 60, 120, 300),
}

data class AccountabilityCooldownState(
  val consecutiveFailures: Int = 0,
  val lockedUntilMillis: Long = 0L,
)

/**
 * Cooldown tracker that slows down rapid repeated wrong guesses on Accountability Password
 * prompts while guaranteeing delays never escalate beyond the configured repeating cap and
 * clamping remaining waits against backward system clock shifts.
 */
object AccountabilityAttemptLimiter {

  private val lock = Any()
  private var consecutiveFailures = 0
  private var lockedUntilMillis = 0L

  fun syncFromPersisted(state: AccountabilityCooldownState) {
    synchronized(lock) {
      consecutiveFailures = state.consecutiveFailures.coerceAtLeast(0)
      lockedUntilMillis = state.lockedUntilMillis.coerceAtLeast(0L)
    }
  }

  fun computeRemainingSeconds(
    lockedUntilMillis: Long,
    config: AccountabilityCooldownConfig = AccountabilityCooldownConfig(),
    nowMillis: Long = System.currentTimeMillis(),
  ): Int {
    if (!config.enabled) return 0
    val remainingMs = lockedUntilMillis - nowMillis
    if (remainingMs <= 0L) return 0
    val rawSeconds = ((remainingMs + 999L) / 1000L).toInt()
    // Clock-jump safety clamp: never force a user to wait longer than the configured repeating cap.
    return rawSeconds.coerceAtMost(config.sanitized().maxSeconds)
  }

  fun applyFailure(
    currentState: AccountabilityCooldownState,
    config: AccountabilityCooldownConfig = AccountabilityCooldownConfig(),
    nowMillis: Long = System.currentTimeMillis(),
  ): Pair<AccountabilityCooldownState, Int> {
    if (!config.enabled) {
      return AccountabilityCooldownState(0, 0L) to 0
    }
    val safe = config.sanitized()
    val nextFailures = (currentState.consecutiveFailures.coerceAtLeast(0) + 1).coerceAtMost(1_000_000)
    val cooldownSeconds = safe.delaySecondsForFailureCount(nextFailures)
    val nextLockedUntil = if (cooldownSeconds > 0) nowMillis + cooldownSeconds * 1000L else 0L
    return AccountabilityCooldownState(nextFailures, nextLockedUntil) to cooldownSeconds
  }

  fun remainingCooldownSeconds(
    nowMillis: Long = System.currentTimeMillis(),
    config: AccountabilityCooldownConfig = AccountabilityCooldownConfig(),
  ): Int {
    synchronized(lock) {
      return computeRemainingSeconds(lockedUntilMillis, config, nowMillis)
    }
  }

  fun recordFailure(
    nowMillis: Long = System.currentTimeMillis(),
    config: AccountabilityCooldownConfig = AccountabilityCooldownConfig(),
  ): Int {
    synchronized(lock) {
      val (next, cooldownSeconds) =
        applyFailure(
          currentState = AccountabilityCooldownState(consecutiveFailures, lockedUntilMillis),
          config = config,
          nowMillis = nowMillis,
        )
      consecutiveFailures = next.consecutiveFailures
      lockedUntilMillis = next.lockedUntilMillis
      return cooldownSeconds
    }
  }

  fun recordSuccess() {
    synchronized(lock) {
      consecutiveFailures = 0
      lockedUntilMillis = 0L
    }
  }
}

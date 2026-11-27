package com.example.domain

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

object DeactivationPasswordHelper {

  private const val SALT_BYTES = 16
  private const val HASH_ITERATIONS = 10_000

  fun hashPassword(password: String): Pair<String, String> {
    val salt = ByteArray(SALT_BYTES)
    SecureRandom().nextBytes(salt)
    val hash = computeIteratedHash(password, salt)
    val saltEncoded = Base64.encodeToString(salt, Base64.NO_WRAP)
    val hashEncoded = Base64.encodeToString(hash, Base64.NO_WRAP)
    return saltEncoded to hashEncoded
  }

  fun verifyPassword(
    candidate: String,
    saltEncoded: String,
    expectedHashEncoded: String,
  ): Boolean {
    if (candidate.isEmpty() || saltEncoded.isBlank() || expectedHashEncoded.isBlank()) return false
    val salt = runCatching { Base64.decode(saltEncoded, Base64.NO_WRAP) }.getOrNull() ?: return false
    val expected =
      runCatching { Base64.decode(expectedHashEncoded, Base64.NO_WRAP) }.getOrNull() ?: return false
    val actual = computeIteratedHash(candidate, salt)
    return MessageDigest.isEqual(actual, expected)
  }

  private fun computeIteratedHash(password: String, salt: ByteArray): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(salt)
    var current = digest.digest(password.toByteArray(Charsets.UTF_8))
    repeat(HASH_ITERATIONS - 1) {
      digest.reset()
      digest.update(salt)
      current = digest.digest(current)
    }
    return current
  }
}

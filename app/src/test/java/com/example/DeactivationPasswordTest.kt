package com.example

import com.example.domain.DeactivationPasswordHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeactivationPasswordTest {

  @Test
  fun `hash and verify succeeds for matching password`() {
    val (salt, hash) = DeactivationPasswordHelper.hashPassword("focus-2026!")
    assertTrue(salt.isNotBlank())
    assertTrue(hash.isNotBlank())
    assertTrue(DeactivationPasswordHelper.verifyPassword("focus-2026!", salt, hash))
  }

  @Test
  fun `verify fails for incorrect or empty password`() {
    val (salt, hash) = DeactivationPasswordHelper.hashPassword("my-secret-pin")
    assertFalse(DeactivationPasswordHelper.verifyPassword("wrong-pin", salt, hash))
    assertFalse(DeactivationPasswordHelper.verifyPassword("", salt, hash))
  }

  @Test
  fun `hash produces unique salts and hashes for identical input`() {
    val first = DeactivationPasswordHelper.hashPassword("same-password")
    val second = DeactivationPasswordHelper.hashPassword("same-password")
    assertNotEquals(first.first, second.first)
    assertNotEquals(first.second, second.second)
    assertTrue(DeactivationPasswordHelper.verifyPassword("same-password", first.first, first.second))
    assertTrue(DeactivationPasswordHelper.verifyPassword("same-password", second.first, second.second))
  }

  @Test
  fun `verify gracefully rejects malformed base64 salt or hash`() {
    assertFalse(DeactivationPasswordHelper.verifyPassword("pass", "!!!invalid!!!", "abc"))
    assertFalse(DeactivationPasswordHelper.verifyPassword("pass", "", ""))
  }
}

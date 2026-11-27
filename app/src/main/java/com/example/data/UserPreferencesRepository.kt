package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.DeactivationPasswordHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.vaultLockDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "vaultlock_preferences")

data class VaultLockPreferences(
  val separateAllowlists: Boolean = true,
  val preferDeviceAdminLock: Boolean = false,
  val cooldownMillis: Long = 1500L,
  val lockAtScheduleStart: Boolean = true,
  val hasDeactivationPassword: Boolean = false,
  val allowEmergencyAndKeyboards: Boolean = false,
  val hasConfirmedFirstLockWarning: Boolean = false,
  val drawerSortMode: DrawerSortMode = DrawerSortMode.CUSTOM,
)

class UserPreferencesRepository(private val context: Context) {

  private object Keys {
    val SEPARATE_ALLOWLISTS = booleanPreferencesKey("separate_allowlists")
    val PREFER_DEVICE_ADMIN_LOCK = booleanPreferencesKey("prefer_device_admin_lock")
    val COOLDOWN_MILLIS = longPreferencesKey("cooldown_millis")
    val LOCK_AT_SCHEDULE_START = booleanPreferencesKey("lock_at_schedule_start")
    val DEACTIVATION_PASSWORD_SALT = stringPreferencesKey("deactivation_password_salt")
    val DEACTIVATION_PASSWORD_HASH = stringPreferencesKey("deactivation_password_hash")
    val ALLOW_EMERGENCY_AND_KEYBOARDS = booleanPreferencesKey("allow_emergency_and_keyboards")
    val HAS_CONFIRMED_FIRST_LOCK_WARNING = booleanPreferencesKey("has_confirmed_first_lock_warning")
    val DRAWER_SORT_MODE = stringPreferencesKey("drawer_sort_mode")
  }

  val preferencesFlow: Flow<VaultLockPreferences> =
    context.vaultLockDataStore.data.map { prefs ->
      val hash = prefs[Keys.DEACTIVATION_PASSWORD_HASH].orEmpty()
      val salt = prefs[Keys.DEACTIVATION_PASSWORD_SALT].orEmpty()
      VaultLockPreferences(
        separateAllowlists = prefs[Keys.SEPARATE_ALLOWLISTS] ?: true,
        preferDeviceAdminLock = prefs[Keys.PREFER_DEVICE_ADMIN_LOCK] ?: false,
        cooldownMillis = (prefs[Keys.COOLDOWN_MILLIS] ?: 1500L).coerceIn(1000L, 5000L),
        lockAtScheduleStart = prefs[Keys.LOCK_AT_SCHEDULE_START] ?: true,
        hasDeactivationPassword = hash.isNotBlank() && salt.isNotBlank(),
        allowEmergencyAndKeyboards = prefs[Keys.ALLOW_EMERGENCY_AND_KEYBOARDS] ?: false,
        hasConfirmedFirstLockWarning = prefs[Keys.HAS_CONFIRMED_FIRST_LOCK_WARNING] ?: false,
        drawerSortMode = DrawerSortMode.fromStorageKey(prefs[Keys.DRAWER_SORT_MODE]),
      )
    }

  suspend fun setSeparateAllowlists(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.SEPARATE_ALLOWLISTS] = enabled }
  }

  suspend fun setPreferDeviceAdminLock(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.PREFER_DEVICE_ADMIN_LOCK] = enabled }
  }

  suspend fun setCooldownMillis(millis: Long) {
    context.vaultLockDataStore.edit { it[Keys.COOLDOWN_MILLIS] = millis.coerceIn(1000L, 5000L) }
  }

  suspend fun setLockAtScheduleStart(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.LOCK_AT_SCHEDULE_START] = enabled }
  }

  suspend fun setAllowEmergencyAndKeyboards(enabled: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.ALLOW_EMERGENCY_AND_KEYBOARDS] = enabled }
  }

  suspend fun setHasConfirmedFirstLockWarning(confirmed: Boolean) {
    context.vaultLockDataStore.edit { it[Keys.HAS_CONFIRMED_FIRST_LOCK_WARNING] = confirmed }
  }

  suspend fun setDrawerSortMode(mode: DrawerSortMode) {
    context.vaultLockDataStore.edit { it[Keys.DRAWER_SORT_MODE] = mode.storageKey }
  }

  suspend fun setDeactivationPassword(password: String) {
    val (salt, hash) =
      withContext(Dispatchers.Default) { DeactivationPasswordHelper.hashPassword(password) }
    context.vaultLockDataStore.edit {
      it[Keys.DEACTIVATION_PASSWORD_SALT] = salt
      it[Keys.DEACTIVATION_PASSWORD_HASH] = hash
    }
  }

  suspend fun clearDeactivationPassword() {
    context.vaultLockDataStore.edit {
      it.remove(Keys.DEACTIVATION_PASSWORD_SALT)
      it.remove(Keys.DEACTIVATION_PASSWORD_HASH)
    }
  }

  suspend fun verifyDeactivationPassword(candidate: String): Boolean {
    val prefs = context.vaultLockDataStore.data.first()
    val salt = prefs[Keys.DEACTIVATION_PASSWORD_SALT].orEmpty()
    val hash = prefs[Keys.DEACTIVATION_PASSWORD_HASH].orEmpty()
    if (salt.isBlank() || hash.isBlank()) return false
    return withContext(Dispatchers.Default) {
      DeactivationPasswordHelper.verifyPassword(candidate, salt, hash)
    }
  }
}

package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.domain.AccountabilityPasswordHelper
import com.example.domain.AccountabilitySessionPartner
import com.example.domain.BlockedSettingsPageRule
import com.example.domain.MAX_ACCOUNTABILITY_PASSWORDS
import com.example.domain.QrCodeCodec
import com.example.domain.SettingsPageBlockerCatalog
import com.example.domain.SettingsPageCategory
import com.example.domain.StoredSettingsPageOverride
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class DailyAppUsageEntity(
  val packageName: String,
  val dayKey: String,
  val usedMillis: Long = 0L,
  val launchCount: Int = 0,
  val lastLaunchEventMs: Long = 0L,
)

object ContentFilterRuleType {
  const val FEED_BLOCK = "FEED_BLOCK"
  const val WEBSITE_BLOCK = "WEBSITE_BLOCK"
  const val WEBSITE_ALLOW = "WEBSITE_ALLOW"
  const val KEYWORD_BLOCK = "KEYWORD_BLOCK"
}

object ContentFilterScopeMode {
  const val DURING_LOCK = "DURING_LOCK"
  const val ALWAYS = "ALWAYS"
  const val LIST_ONLY = "LIST_ONLY"
}

@Immutable
data class ContentFilterRuleEntity(
  val id: Long = 0L,
  val ruleType: String,
  val pattern: String,
  val scopeMode: String = ContentFilterScopeMode.DURING_LOCK,
  val linkedListId: Long? = null,
  val enabled: Boolean = true,
)

object ContextTriggerType {
  const val WIFI_SSID = "WIFI_SSID"
  const val GEOFENCE = "GEOFENCE"
  const val NFC_TAG = "NFC_TAG"
  const val QR_CODE = "QR_CODE"
  const val CHARGING_BEDTIME = "CHARGING_BEDTIME"
}

object ContextTriggerActionKind {
  const val START_LOCK = "START_LOCK"
  const val TOGGLE_LOCK = "TOGGLE_LOCK"
  const val UNLOCK_SESSION = "UNLOCK_SESSION"
}

object ContextTriggerExitBehavior {
  const val UNLOCK_ON_EXIT = "UNLOCK_ON_EXIT"
  const val STAY_LOCKED = "STAY_LOCKED"
  const val LOCK_UNTIL_EXIT = "LOCK_UNTIL_EXIT"
}

@Immutable
data class ContextTriggerEntity(
  val id: Long = 0L,
  val label: String,
  val triggerType: String,
  val enabled: Boolean = true,
  val appListId: Long? = null,
  val triggerKey: String = "",
  val exitBehavior: String = ContextTriggerExitBehavior.UNLOCK_ON_EXIT,
  val lockDurationMinutes: Int = 60,
  val actionKind: String = ContextTriggerActionKind.START_LOCK,
)

@Immutable
data class QuarantinedAppEntity(
  val packageName: String,
  val appLabel: String,
  val installedAtMillis: Long = System.currentTimeMillis(),
)

object SecurityAuditSeverity {
  const val INFO = "INFO"
  const val WARNING = "WARNING"
  const val ALERT = "ALERT"
}

@Immutable
data class SecurityAuditEventEntity(
  val id: Long = 0L,
  val severity: String = SecurityAuditSeverity.INFO,
  val summary: String,
  val detail: String = "",
  val occurredAtMillis: Long = System.currentTimeMillis(),
)

data class MutedNotificationRecord(
  val key: String,
  val packageName: String,
  val appName: String,
  val title: String,
  val text: String,
  val postTimeMillis: Long,
  val conversationTitle: String? = null,
)

class ExpansionStore(
  context: Context,
  private val prefsRepo: UserPreferencesRepository,
) {
  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val lock = Any()
  private val persistLock = Any()
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val dailyUsagePersistScheduled = AtomicBoolean(false)

  init {
    migrateLegacyNfcQrToSlot1Locked()
  }

  private val _contentFilterRulesFlow = MutableStateFlow(loadContentFiltersLocked())
  val contentFilterRulesFlow: StateFlow<List<ContentFilterRuleEntity>> =
    _contentFilterRulesFlow.asStateFlow()

  private val _contextTriggersFlow = MutableStateFlow(loadContextTriggersLocked())
  val contextTriggersFlow: StateFlow<List<ContextTriggerEntity>> =
    _contextTriggersFlow.asStateFlow()
  val contextTriggers: StateFlow<List<ContextTriggerEntity>>
    get() = contextTriggersFlow

  private val _activeTriggerLockId =
    MutableStateFlow(prefs.getLong(KEY_ACTIVE_TRIGGER_LOCK_ID, -1L).takeIf { it > 0L })
  val activeTriggerLockId: StateFlow<Long?> = _activeTriggerLockId.asStateFlow()

  private val _activeUntilExitTriggerLabel =
    MutableStateFlow(prefs.getString(KEY_ACTIVE_TRIGGER_UNTIL_EXIT_LABEL, null)?.takeIf { it.isNotBlank() })
  val activeUntilExitTriggerLabel: StateFlow<String?> = _activeUntilExitTriggerLabel.asStateFlow()

  private val _quarantinedAppsFlow = MutableStateFlow(loadQuarantinedAppsLocked())
  val quarantinedAppsFlow: StateFlow<List<QuarantinedAppEntity>> =
    _quarantinedAppsFlow.asStateFlow()

  private val _securityAuditEventsFlow = MutableStateFlow(loadSecurityAuditEventsLocked())
  val securityAuditEventsFlow: StateFlow<List<SecurityAuditEventEntity>> =
    _securityAuditEventsFlow.asStateFlow()

  private val _dailyAppUsageFlow = MutableStateFlow(loadDailyAppUsageLocked())
  val dailyAppUsageFlow: StateFlow<List<DailyAppUsageEntity>> =
    _dailyAppUsageFlow.asStateFlow()

  private var discoveredSettingsPages: List<BlockedSettingsPageRule> = emptyList()
  private val _blockedSettingsPagesFlow = MutableStateFlow(buildBlockedSettingsPagesLocked())
  val blockedSettingsPagesFlow: StateFlow<List<BlockedSettingsPageRule>> =
    _blockedSettingsPagesFlow.asStateFlow()

  // Pause-to-open temporary unlock grants (in-memory + SharedPreferences backed)
  private val pauseGrantLock = Any()

  fun getPauseSessionGrantUntil(packageName: String): Long {
    synchronized(pauseGrantLock) {
      return prefs.getLong("$KEY_PAUSE_GRANT_PREFIX$packageName", 0L)
    }
  }

  fun recordPauseSessionGrant(packageName: String, grantedUntilMillis: Long) {
    synchronized(pauseGrantLock) {
      prefs.edit().putLong("$KEY_PAUSE_GRANT_PREFIX$packageName", grantedUntilMillis).apply()
    }
  }

  fun grantPauseAccess(packageName: String, listId: Long, untilMillis: Long) {
    recordPauseSessionGrant(packageName, untilMillis)
    if (listId > 0L) {
      synchronized(pauseGrantLock) {
        prefs.edit().putLong("${KEY_PAUSE_GRANT_PREFIX}${listId}_$packageName", untilMillis).apply()
      }
    }
  }

  fun clearPauseSessionGrant(packageName: String) {
    synchronized(pauseGrantLock) {
      prefs.edit().remove("$KEY_PAUSE_GRANT_PREFIX$packageName").apply()
    }
  }

  // --- Content Filter Rules (#17 & #18) ---

  fun getContentFilterRules(): List<ContentFilterRuleEntity> = _contentFilterRulesFlow.value

  fun saveContentFilterRule(rule: ContentFilterRuleEntity): ContentFilterRuleEntity {
    val cleanPattern = rule.pattern.trim().lowercase()
    if (cleanPattern.isEmpty()) return rule
    synchronized(lock) {
      val current = _contentFilterRulesFlow.value.toMutableList()
      val saved =
        if (rule.id <= 0L) {
          val nextId = nextIdLocked(KEY_NEXT_RULE_ID)
          val created = rule.copy(id = nextId, pattern = cleanPattern)
          current.add(created)
          created
        } else {
          val idx = current.indexOfFirst { it.id == rule.id }
          val updated = rule.copy(pattern = cleanPattern)
          if (idx >= 0) current[idx] = updated else current.add(updated)
          updated
        }
      persistContentFiltersLocked(current)
      _contentFilterRulesFlow.value = current
      return saved
    }
  }

  fun setContentFilterRuleEnabled(id: Long, enabled: Boolean) {
    synchronized(lock) {
      val current =
        _contentFilterRulesFlow.value.map {
          if (it.id == id) it.copy(enabled = enabled) else it
        }
      persistContentFiltersLocked(current)
      _contentFilterRulesFlow.value = current
    }
  }

  fun deleteContentFilterRule(id: Long) {
    synchronized(lock) {
      val current = _contentFilterRulesFlow.value.filterNot { it.id == id }
      persistContentFiltersLocked(current)
      _contentFilterRulesFlow.value = current
    }
  }

  // --- Blocked Android Settings Pages ---

  fun getBlockedSettingsPages(): List<BlockedSettingsPageRule> = _blockedSettingsPagesFlow.value

  suspend fun refreshDiscoveredSettingsPages(): Int {
    val scanned =
      withContext(Dispatchers.IO) {
        SettingsPageBlockerCatalog.discoverDeviceSettingsPages(appContext)
      }
    synchronized(lock) {
      discoveredSettingsPages = scanned
      _blockedSettingsPagesFlow.value = buildBlockedSettingsPagesLocked()
    }
    return scanned.size
  }

  fun setBlockedSettingsPageEnabled(rule: BlockedSettingsPageRule, enabled: Boolean) {
    synchronized(lock) {
      val overrides = loadBlockedSettingsOverridesLocked().toMutableList()
      val idx = overrides.indexOfFirst { it.id == rule.id }
      if (idx >= 0) {
        overrides[idx] = overrides[idx].copy(enabled = enabled)
      } else {
        overrides.add(
          StoredSettingsPageOverride(
            id = rule.id,
            enabled = enabled,
            isCustom = rule.isCustom,
            title = rule.title,
            description = rule.description,
            category = rule.category,
            classNameHints = rule.classNameHints,
            titleKeywords = rule.titleKeywords,
            bodyMarkerKeywords = rule.bodyMarkerKeywords,
          )
        )
      }
      persistBlockedSettingsOverridesLocked(overrides)
      _blockedSettingsPagesFlow.value = buildBlockedSettingsPagesLocked()
    }
  }

  fun addCustomBlockedSettingsPage(title: String, keywordsRaw: String): Boolean {
    val cleanTitle = title.trim()
    if (cleanTitle.isBlank()) return false
    val tokens =
      keywordsRaw
        .split(",", ";", "\n")
        .map { it.trim() }
        .filter { it.length >= 3 }
        .distinct()
    val effectiveKeywords =
      if (tokens.isNotEmpty()) tokens else listOf(cleanTitle.lowercase())
    val classHints = tokens.filter { !it.contains(' ') && it.length >= 5 }
    val customRule =
      StoredSettingsPageOverride(
        id = "custom_${System.currentTimeMillis()}",
        enabled = true,
        isCustom = true,
        title = cleanTitle,
        description = "Blocks Settings screens matching: ${effectiveKeywords.joinToString(", ")}",
        category = SettingsPageCategory.CUSTOM,
        classNameHints = classHints,
        titleKeywords = effectiveKeywords.map { it.lowercase() },
        bodyMarkerKeywords = effectiveKeywords.filter { it.length >= 5 }.map { it.lowercase() },
      )
    synchronized(lock) {
      val overrides = loadBlockedSettingsOverridesLocked().toMutableList()
      overrides.add(customRule)
      persistBlockedSettingsOverridesLocked(overrides)
      _blockedSettingsPagesFlow.value = buildBlockedSettingsPagesLocked()
    }
    return true
  }

  fun deleteCustomBlockedSettingsPage(ruleId: String) {
    synchronized(lock) {
      val overrides =
        loadBlockedSettingsOverridesLocked().filterNot { it.id == ruleId && it.isCustom }
      persistBlockedSettingsOverridesLocked(overrides)
      _blockedSettingsPagesFlow.value = buildBlockedSettingsPagesLocked()
    }
  }

  // --- Context Triggers (#14, #15, #16) ---

  fun getContextTriggers(): List<ContextTriggerEntity> = _contextTriggersFlow.value

  fun saveContextTrigger(trigger: ContextTriggerEntity): ContextTriggerEntity {
    val cleanLabel = trigger.label.trim().ifBlank { trigger.triggerType }
    val cleanKey = trigger.triggerKey.trim()
    synchronized(lock) {
      val current = _contextTriggersFlow.value.toMutableList()
      val saved =
        if (trigger.id <= 0L) {
          val nextId = nextIdLocked(KEY_NEXT_TRIGGER_ID)
          val created = trigger.copy(id = nextId, label = cleanLabel, triggerKey = cleanKey)
          current.add(created)
          created
        } else {
          val idx = current.indexOfFirst { it.id == trigger.id }
          val updated = trigger.copy(label = cleanLabel, triggerKey = cleanKey)
          if (idx >= 0) current[idx] = updated else current.add(updated)
          updated
        }
      persistContextTriggersLocked(current)
      _contextTriggersFlow.value = current
      return saved
    }
  }

  fun setContextTriggerEnabled(id: Long, enabled: Boolean) {
    synchronized(lock) {
      val current =
        _contextTriggersFlow.value.map {
          if (it.id == id) it.copy(enabled = enabled) else it
        }
      persistContextTriggersLocked(current)
      _contextTriggersFlow.value = current
    }
  }

  fun deleteContextTrigger(id: Long) {
    synchronized(lock) {
      val current = _contextTriggersFlow.value.filterNot { it.id == id }
      persistContextTriggersLocked(current)
      _contextTriggersFlow.value = current
      prefs.edit().remove("$KEY_TRIGGER_ACTIVE_PREFIX$id").apply()
      if (_activeTriggerLockId.value == id) {
        setActiveTriggerLockId(null)
      }
    }
  }

  fun isContextTriggerConditionActive(triggerId: Long): Boolean {
    synchronized(lock) {
      return prefs.getBoolean("$KEY_TRIGGER_ACTIVE_PREFIX$triggerId", false)
    }
  }

  fun setContextTriggerConditionActive(triggerId: Long, active: Boolean) {
    synchronized(lock) {
      prefs.edit().putBoolean("$KEY_TRIGGER_ACTIVE_PREFIX$triggerId", active).apply()
    }
  }

  fun setActiveTriggerLockId(triggerId: Long?, untilExitLabel: String? = null) {
    synchronized(lock) {
      if (triggerId != null && triggerId > 0L) {
        val cleanLabel = untilExitLabel?.trim()?.takeIf { it.isNotBlank() }
        val editor = prefs.edit().putLong(KEY_ACTIVE_TRIGGER_LOCK_ID, triggerId)
        if (cleanLabel != null) {
          editor.putString(KEY_ACTIVE_TRIGGER_UNTIL_EXIT_LABEL, cleanLabel)
        } else {
          editor.remove(KEY_ACTIVE_TRIGGER_UNTIL_EXIT_LABEL)
        }
        editor.apply()
        _activeTriggerLockId.value = triggerId
        _activeUntilExitTriggerLabel.value = cleanLabel
      } else {
        prefs.edit()
          .remove(KEY_ACTIVE_TRIGGER_LOCK_ID)
          .remove(KEY_ACTIVE_TRIGGER_UNTIL_EXIT_LABEL)
          .apply()
        _activeTriggerLockId.value = null
        _activeUntilExitTriggerLabel.value = null
      }
    }
  }

  // --- Quarantined New Installs (#19) ---

  fun getQuarantinedApps(): List<QuarantinedAppEntity> = _quarantinedAppsFlow.value

  fun isPackageQuarantined(packageName: String): Boolean =
    _quarantinedAppsFlow.value.any { it.packageName == packageName }

  fun addQuarantinedApp(entity: QuarantinedAppEntity) {
    val pkg = entity.packageName.trim()
    if (pkg.isEmpty()) return
    synchronized(lock) {
      val current = _quarantinedAppsFlow.value.filterNot { it.packageName == pkg }.toMutableList()
      current.add(0, entity.copy(packageName = pkg))
      persistQuarantinedAppsLocked(current)
      _quarantinedAppsFlow.value = current
    }
  }

  fun removeQuarantinedApp(packageName: String) {
    synchronized(lock) {
      val current = _quarantinedAppsFlow.value.filterNot { it.packageName == packageName }
      persistQuarantinedAppsLocked(current)
      _quarantinedAppsFlow.value = current
    }
  }

  fun clearQuarantinedApps() {
    synchronized(lock) {
      persistQuarantinedAppsLocked(emptyList())
      _quarantinedAppsFlow.value = emptyList()
    }
  }

  // --- Security & Tamper Audit Events (#29) ---

  fun recordSecurityAuditEvent(
    severity: String,
    summary: String,
    detail: String = "",
    occurredAtMillis: Long = System.currentTimeMillis(),
  ) {
    synchronized(lock) {
      val nextId = nextIdLocked(KEY_NEXT_AUDIT_ID)
      val entry =
        SecurityAuditEventEntity(
          id = nextId,
          severity = severity,
          summary = summary,
          detail = detail,
          occurredAtMillis = occurredAtMillis,
        )
      val current = listOf(entry) + _securityAuditEventsFlow.value
      val trimmed = current.take(MAX_AUDIT_EVENTS)
      persistSecurityAuditEventsLocked(trimmed)
      _securityAuditEventsFlow.value = trimmed
    }
  }

  fun clearSecurityAuditEvents() {
    synchronized(lock) {
      persistSecurityAuditEventsLocked(emptyList())
      _securityAuditEventsFlow.value = emptyList()
    }
  }

  // --- Daily App Usage / Budgets / Launch Limits (#1 & #2) ---

  fun getDailyAppUsage(packageName: String, dayKey: String): DailyAppUsageEntity? =
    _dailyAppUsageFlow.value.firstOrNull { it.packageName == packageName && it.dayKey == dayKey }

  fun getAllDailyAppUsageForDay(dayKey: String): Map<String, DailyAppUsageEntity> =
    _dailyAppUsageFlow.value.filter { it.dayKey == dayKey }.associateBy { it.packageName }

  fun upsertDailyAppUsage(entity: DailyAppUsageEntity) {
    synchronized(lock) {
      upsertDailyAppUsageInMemoryLocked(entity)
    }
    schedulePersistDailyAppUsageAsync()
  }

  fun incrementDailyAppUsedMillis(
    packageName: String,
    dayKey: String,
    deltaMillis: Long,
  ) {
    if (deltaMillis <= 0L || packageName.isBlank()) return
    synchronized(lock) {
      val existing =
        _dailyAppUsageFlow.value.firstOrNull { it.packageName == packageName && it.dayKey == dayKey }
          ?: DailyAppUsageEntity(packageName = packageName, dayKey = dayKey)
      upsertDailyAppUsageInMemoryLocked(existing.copy(usedMillis = existing.usedMillis + deltaMillis))
    }
    schedulePersistDailyAppUsageAsync()
  }

  fun recordDailyAppLaunch(
    packageName: String,
    dayKey: String,
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    if (packageName.isBlank()) return
    synchronized(lock) {
      val existing =
        _dailyAppUsageFlow.value.firstOrNull { it.packageName == packageName && it.dayKey == dayKey }
          ?: DailyAppUsageEntity(packageName = packageName, dayKey = dayKey)
      upsertDailyAppUsageInMemoryLocked(
        existing.copy(
          launchCount = existing.launchCount + 1,
          lastLaunchEventMs = nowMillis,
        )
      )
    }
    schedulePersistDailyAppUsageAsync()
  }

  private fun upsertDailyAppUsageInMemoryLocked(entity: DailyAppUsageEntity) {
    val current =
      _dailyAppUsageFlow.value
        .filterNot { it.packageName == entity.packageName && it.dayKey == entity.dayKey }
        .toMutableList()
    current.add(entity)
    // Keep at most the most recent 14 days of entries to stay lightweight
    val recentDays = current.map { it.dayKey }.distinct().sortedDescending().take(14).toSet()
    val pruned = current.filter { it.dayKey in recentDays }
    _dailyAppUsageFlow.value = pruned
  }

  private fun schedulePersistDailyAppUsageAsync() {
    if (!dailyUsagePersistScheduled.compareAndSet(false, true)) return
    ioScope.launch {
      delay(300L)
      dailyUsagePersistScheduled.set(false)
      val snapshot = synchronized(lock) { _dailyAppUsageFlow.value }
      synchronized(persistLock) {
        persistDailyAppUsageSnapshot(snapshot)
      }
    }
  }

  // --- Notification Muting & Held Buffer (#21) ---

  fun addHeldMutedNotification(record: MutedNotificationRecord) {
    synchronized(lock) {
      val list = getHeldMutedNotifications().filterNot { it.key == record.key }.toMutableList()
      list.add(record)
      // Keep the latest 50 held notifications
      val trimmed = list.takeLast(50)
      val arr = JSONArray()
      for (item in trimmed) {
        arr.put(
          JSONObject().apply {
            put("key", item.key)
            put("packageName", item.packageName)
            put("appName", item.appName)
            put("title", item.title)
            put("text", item.text)
            put("postTimeMillis", item.postTimeMillis)
            if (item.conversationTitle != null) put("conversationTitle", item.conversationTitle)
          }
        )
      }
      prefs.edit().putString(KEY_HELD_NOTIFICATIONS, arr.toString()).apply()
    }
  }

  fun getHeldMutedNotifications(): List<MutedNotificationRecord> {
    synchronized(lock) {
      val raw = prefs.getString(KEY_HELD_NOTIFICATIONS, null).orEmpty()
      if (raw.isBlank()) return emptyList()
      return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
          val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
          val key = obj.optString("key", "")
          val pkg = obj.optString("packageName", "")
          if (key.isBlank() || pkg.isBlank()) return@mapNotNull null
          MutedNotificationRecord(
            key = key,
            packageName = pkg,
            appName = obj.optString("appName", pkg),
            title = obj.optString("title", ""),
            text = obj.optString("text", ""),
            postTimeMillis = obj.optLong("postTimeMillis", System.currentTimeMillis()),
            conversationTitle =
              if (obj.isNull("conversationTitle")) null
              else obj.optString("conversationTitle", "").takeIf { it.isNotBlank() },
          )
        }
      }.getOrDefault(emptyList())
    }
  }

  fun clearHeldMutedNotifications() {
    synchronized(lock) {
      prefs.edit().remove(KEY_HELD_NOTIFICATIONS).apply()
    }
  }

  fun consumeMutedNotifications(): List<MutedNotificationRecord> {
    synchronized(lock) {
      val items = getHeldMutedNotifications()
      prefs.edit().remove(KEY_HELD_NOTIFICATIONS).apply()
      return items
    }
  }

  fun savePreviousDndFilterIfUnset(interruptionFilter: Int) {
    synchronized(lock) {
      if (!prefs.contains(KEY_PREVIOUS_DND_FILTER)) {
        prefs.edit().putInt(KEY_PREVIOUS_DND_FILTER, interruptionFilter).apply()
      }
    }
  }

  fun consumePreviousDndFilter(): Int? {
    synchronized(lock) {
      if (!prefs.contains(KEY_PREVIOUS_DND_FILTER)) return null
      val value = prefs.getInt(KEY_PREVIOUS_DND_FILTER, -1)
      prefs.edit().remove(KEY_PREVIOUS_DND_FILTER).apply()
      return value.takeIf { it > 0 }
    }
  }

  // --- Partner Accountability NFC & QR Binding (Per-Partner Slots 1..5) ---

  private fun nfcSaltKey(slotIndex: Int) = "${KEY_PARTNER_NFC_SALT_PREFIX}$slotIndex"

  private fun nfcHashKey(slotIndex: Int) = "${KEY_PARTNER_NFC_HASH_PREFIX}$slotIndex"

  private fun qrSaltKey(slotIndex: Int) = "${KEY_PARTNER_QR_SALT_PREFIX}$slotIndex"

  private fun qrHashKey(slotIndex: Int) = "${KEY_PARTNER_QR_HASH_PREFIX}$slotIndex"

  private fun migrateLegacyNfcQrToSlot1Locked() {
    synchronized(lock) {
      val editor = prefs.edit()
      var changed = false
      val legNfcSalt = prefs.getString(KEY_PARTNER_NFC_SALT, "").orEmpty()
      val legNfcHash = prefs.getString(KEY_PARTNER_NFC_HASH, "").orEmpty()
      if (legNfcSalt.isNotBlank() && legNfcHash.isNotBlank() &&
        prefs.getString(nfcSaltKey(1), "").isNullOrBlank()
      ) {
        editor.putString(nfcSaltKey(1), legNfcSalt)
        editor.putString(nfcHashKey(1), legNfcHash)
        changed = true
      }
      val legQrSalt = prefs.getString(KEY_PARTNER_QR_SALT, "").orEmpty()
      val legQrHash = prefs.getString(KEY_PARTNER_QR_HASH, "").orEmpty()
      if (legQrSalt.isNotBlank() && legQrHash.isNotBlank() &&
        prefs.getString(qrSaltKey(1), "").isNullOrBlank()
      ) {
        editor.putString(qrSaltKey(1), legQrSalt)
        editor.putString(qrHashKey(1), legQrHash)
        changed = true
      }
      if (changed) editor.apply()
    }
  }

  fun getNfcSlotSet(): Set<Int> =
    synchronized(lock) {
      (1..MAX_ACCOUNTABILITY_PASSWORDS)
        .filter { slot ->
          !prefs.getString(nfcSaltKey(slot), "").isNullOrBlank() &&
            !prefs.getString(nfcHashKey(slot), "").isNullOrBlank()
        }
        .toSet()
    }

  fun getQrSlotSet(): Set<Int> =
    synchronized(lock) {
      (1..MAX_ACCOUNTABILITY_PASSWORDS)
        .filter { slot ->
          !prefs.getString(qrSaltKey(slot), "").isNullOrBlank() &&
            !prefs.getString(qrHashKey(slot), "").isNullOrBlank()
        }
        .toSet()
    }

  suspend fun syncSlotCredentialFlagsToPrefs() {
    prefsRepo.setAccountabilityNfcSlots(getNfcSlotSet())
    prefsRepo.setAccountabilityQrSlots(getQrSlotSet())
  }

  suspend fun bindAccountabilityNfcTag(uidHex: String) =
    bindAccountabilityNfcTagForSlot(slotIndex = 1, slotLabel = "Primary", uidHex = uidHex)

  suspend fun bindAccountabilityNfcTagForSlot(
    slotIndex: Int,
    slotLabel: String,
    uidHex: String,
  ) {
    val cleanSlot = slotIndex.coerceIn(1, MAX_ACCOUNTABILITY_PASSWORDS)
    val cleanUid = uidHex.trim().uppercase()
    require(cleanUid.isNotEmpty()) { "Invalid NFC UID." }
    val (salt, hash) =
      withContext(Dispatchers.Default) { AccountabilityPasswordHelper.hashPassword(cleanUid) }
    synchronized(lock) {
      prefs.edit()
        .putString(nfcSaltKey(cleanSlot), salt)
        .putString(nfcHashKey(cleanSlot), hash)
        .apply {
          if (cleanSlot == 1) {
            putString(KEY_PARTNER_NFC_SALT, salt)
            putString(KEY_PARTNER_NFC_HASH, hash)
          }
        }
        .apply()
    }
    prefsRepo.setAccountabilityNfcSlots(getNfcSlotSet())
    recordSecurityAuditEvent(
      severity = SecurityAuditSeverity.INFO,
      summary = "Partner NFC key bound ($slotLabel)",
      detail = "An NFC chip was bound to partner slot #$cleanSlot ($slotLabel).",
    )
  }

  suspend fun unbindAccountabilityNfcTag() =
    unbindAccountabilityNfcTagForSlot(slotIndex = 1, slotLabel = "Primary")

  suspend fun unbindAccountabilityNfcTagForSlot(
    slotIndex: Int,
    slotLabel: String,
  ) {
    val cleanSlot = slotIndex.coerceIn(1, MAX_ACCOUNTABILITY_PASSWORDS)
    synchronized(lock) {
      prefs.edit()
        .remove(nfcSaltKey(cleanSlot))
        .remove(nfcHashKey(cleanSlot))
        .apply {
          if (cleanSlot == 1) {
            remove(KEY_PARTNER_NFC_SALT)
            remove(KEY_PARTNER_NFC_HASH)
          }
        }
        .apply()
    }
    prefsRepo.setAccountabilityNfcSlots(getNfcSlotSet())
    recordSecurityAuditEvent(
      severity = SecurityAuditSeverity.INFO,
      summary = "Partner NFC key deleted ($slotLabel)",
      detail = "The bound NFC chip was deleted from partner slot #$cleanSlot ($slotLabel).",
    )
  }

  suspend fun generateAccountabilityQrToken(): String =
    generateAccountabilityQrTokenForSlot(slotIndex = 1, slotLabel = "Primary")

  suspend fun generateAccountabilityQrTokenForSlot(
    slotIndex: Int,
    slotLabel: String,
  ): String {
    val cleanSlot = slotIndex.coerceIn(1, MAX_ACCOUNTABILITY_PASSWORDS)
    val rawToken = QrCodeCodec.generateTriggerKey("acc")
    val (salt, hash) =
      withContext(Dispatchers.Default) { AccountabilityPasswordHelper.hashPassword(rawToken) }
    synchronized(lock) {
      prefs.edit()
        .putString(qrSaltKey(cleanSlot), salt)
        .putString(qrHashKey(cleanSlot), hash)
        .apply {
          if (cleanSlot == 1) {
            putString(KEY_PARTNER_QR_SALT, salt)
            putString(KEY_PARTNER_QR_HASH, hash)
          }
        }
        .apply()
    }
    prefsRepo.setAccountabilityQrSlots(getQrSlotSet())
    recordSecurityAuditEvent(
      severity = SecurityAuditSeverity.INFO,
      summary = "Partner QR key generated ($slotLabel)",
      detail = "A partner QR key was generated and hashed locally for slot #$cleanSlot ($slotLabel).",
    )
    return rawToken
  }

  suspend fun revokeAccountabilityQrToken() =
    revokeAccountabilityQrTokenForSlot(slotIndex = 1, slotLabel = "Primary")

  suspend fun revokeAccountabilityQrTokenForSlot(
    slotIndex: Int,
    slotLabel: String,
  ) {
    val cleanSlot = slotIndex.coerceIn(1, MAX_ACCOUNTABILITY_PASSWORDS)
    synchronized(lock) {
      prefs.edit()
        .remove(qrSaltKey(cleanSlot))
        .remove(qrHashKey(cleanSlot))
        .apply {
          if (cleanSlot == 1) {
            remove(KEY_PARTNER_QR_SALT)
            remove(KEY_PARTNER_QR_HASH)
          }
        }
        .apply()
    }
    prefsRepo.setAccountabilityQrSlots(getQrSlotSet())
    recordSecurityAuditEvent(
      severity = SecurityAuditSeverity.INFO,
      summary = "Partner QR key deleted ($slotLabel)",
      detail = "The partner QR key was deleted from slot #$cleanSlot ($slotLabel).",
    )
  }

  suspend fun promoteSlotCredentialsToAdmin(fromSlotIndex: Int) {
    val cleanFrom = fromSlotIndex.coerceIn(2, MAX_ACCOUNTABILITY_PASSWORDS)
    synchronized(lock) {
      val nfcSalt = prefs.getString(nfcSaltKey(cleanFrom), "").orEmpty()
      val nfcHash = prefs.getString(nfcHashKey(cleanFrom), "").orEmpty()
      val qrSalt = prefs.getString(qrSaltKey(cleanFrom), "").orEmpty()
      val qrHash = prefs.getString(qrHashKey(cleanFrom), "").orEmpty()
      prefs.edit().apply {
        remove(nfcSaltKey(cleanFrom))
        remove(nfcHashKey(cleanFrom))
        remove(qrSaltKey(cleanFrom))
        remove(qrHashKey(cleanFrom))
        if (nfcSalt.isNotBlank() && nfcHash.isNotBlank()) {
          putString(nfcSaltKey(1), nfcSalt)
          putString(nfcHashKey(1), nfcHash)
          putString(KEY_PARTNER_NFC_SALT, nfcSalt)
          putString(KEY_PARTNER_NFC_HASH, nfcHash)
        } else {
          remove(nfcSaltKey(1))
          remove(nfcHashKey(1))
          remove(KEY_PARTNER_NFC_SALT)
          remove(KEY_PARTNER_NFC_HASH)
        }
        if (qrSalt.isNotBlank() && qrHash.isNotBlank()) {
          putString(qrSaltKey(1), qrSalt)
          putString(qrHashKey(1), qrHash)
          putString(KEY_PARTNER_QR_SALT, qrSalt)
          putString(KEY_PARTNER_QR_HASH, qrHash)
        } else {
          remove(qrSaltKey(1))
          remove(qrHashKey(1))
          remove(KEY_PARTNER_QR_SALT)
          remove(KEY_PARTNER_QR_HASH)
        }
      }.apply()
    }
    syncSlotCredentialFlagsToPrefs()
  }

  suspend fun clearSlotCredentials(slotIndex: Int) {
    val cleanSlot = slotIndex.coerceIn(1, MAX_ACCOUNTABILITY_PASSWORDS)
    synchronized(lock) {
      prefs.edit().apply {
        remove(nfcSaltKey(cleanSlot))
        remove(nfcHashKey(cleanSlot))
        remove(qrSaltKey(cleanSlot))
        remove(qrHashKey(cleanSlot))
        if (cleanSlot == 1) {
          remove(KEY_PARTNER_NFC_SALT)
          remove(KEY_PARTNER_NFC_HASH)
          remove(KEY_PARTNER_QR_SALT)
          remove(KEY_PARTNER_QR_HASH)
        }
      }.apply()
    }
    syncSlotCredentialFlagsToPrefs()
  }

  suspend fun clearAllSlotAccountabilityCredentials() {
    synchronized(lock) {
      prefs.edit().apply {
        for (slot in 1..MAX_ACCOUNTABILITY_PASSWORDS) {
          remove(nfcSaltKey(slot))
          remove(nfcHashKey(slot))
          remove(qrSaltKey(slot))
          remove(qrHashKey(slot))
        }
        remove(KEY_PARTNER_NFC_SALT)
        remove(KEY_PARTNER_NFC_HASH)
        remove(KEY_PARTNER_QR_SALT)
        remove(KEY_PARTNER_QR_HASH)
      }.apply()
    }
    syncSlotCredentialFlagsToPrefs()
  }

  suspend fun verifyAccountabilityNfcOrQrWithCooldown(
    token: String,
    isNfc: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
  ): String? = verifyAccountabilityNfcOrQrWithSlotCooldown(token, isNfc, nowMillis).first

  suspend fun verifyAccountabilityNfcOrQrWithSlotCooldown(
    token: String,
    isNfc: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
  ): Pair<String?, AccountabilitySessionPartner?> {
    val slotHashes =
      synchronized(lock) {
        buildMap {
          for (slot in 1..MAX_ACCOUNTABILITY_PASSWORDS) {
            val s =
              if (isNfc) prefs.getString(nfcSaltKey(slot), "").orEmpty()
              else prefs.getString(qrSaltKey(slot), "").orEmpty()
            val h =
              if (isNfc) prefs.getString(nfcHashKey(slot), "").orEmpty()
              else prefs.getString(qrHashKey(slot), "").orEmpty()
            if (s.isNotBlank() && h.isNotBlank()) {
              put(slot, s to h)
            }
          }
        }
      }
    val candidate = if (isNfc) token.trim().uppercase() else token.trim()
    val (err, matchedPartner) =
      prefsRepo.verifyPartnerTokenHashesWithSlotCooldown(
        candidate = candidate,
        slotHashes = slotHashes,
        isNfc = isNfc,
        nowMillis = nowMillis,
      )
    if (err != null) {
      recordSecurityAuditEvent(
        severity = SecurityAuditSeverity.WARNING,
        summary = if (isNfc) "Failed partner NFC key scan" else "Failed partner QR key scan",
        detail = err,
        occurredAtMillis = nowMillis,
      )
    }
    return err to matchedPartner
  }

  // --- Clock manipulation tamper helper (#29) ---

  fun checkClockTamper(nowMillis: Long = System.currentTimeMillis()): Boolean =
    checkAndRecordClockAnomaly(nowMillis)

  fun checkAndRecordClockAnomaly(nowMillis: Long = System.currentTimeMillis()): Boolean {
    synchronized(lock) {
      val lastObserved = prefs.getLong(KEY_LAST_OBSERVED_WALL_MS, 0L)
      prefs.edit().putLong(KEY_LAST_OBSERVED_WALL_MS, maxOf(lastObserved, nowMillis)).apply()
      if (lastObserved > 0L && nowMillis < lastObserved - 300_000L) {
        val jumpMins = ((lastObserved - nowMillis) / 60_000L).coerceAtLeast(1L)
        recordSecurityAuditEvent(
          severity = SecurityAuditSeverity.ALERT,
          summary = "System clock moved backward (~${jumpMins}m)",
          detail = "Backdating the system clock does not bypass active lock timers or tamper logs.",
          occurredAtMillis = nowMillis,
        )
        return true
      }
      return false
    }
  }

  // --- JSON Persistence Helpers ---

  private fun nextIdLocked(key: String): Long {
    val next = prefs.getLong(key, 1L).coerceAtLeast(1L)
    prefs.edit().putLong(key, next + 1L).apply()
    return next
  }

  private fun loadContentFiltersLocked(): List<ContentFilterRuleEntity> {
    val raw = prefs.getString(KEY_CONTENT_FILTERS, null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        ContentFilterRuleEntity(
          id = obj.optLong("id", 0L),
          ruleType = obj.optString("ruleType", ContentFilterRuleType.WEBSITE_BLOCK),
          pattern = obj.optString("pattern", ""),
          scopeMode = obj.optString("scopeMode", ContentFilterScopeMode.DURING_LOCK),
          linkedListId =
            if (obj.isNull("linkedListId") || !obj.has("linkedListId")) null
            else obj.optLong("linkedListId").takeIf { it > 0L },
          enabled = obj.optBoolean("enabled", true),
        )
      }
    }.getOrDefault(emptyList())
  }

  private fun persistContentFiltersLocked(items: List<ContentFilterRuleEntity>) {
    val arr = JSONArray()
    for (item in items) {
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("ruleType", item.ruleType)
          put("pattern", item.pattern)
          put("scopeMode", item.scopeMode)
          if (item.linkedListId != null) put("linkedListId", item.linkedListId)
          else put("linkedListId", JSONObject.NULL)
          put("enabled", item.enabled)
        }
      )
    }
    prefs.edit().putString(KEY_CONTENT_FILTERS, arr.toString()).apply()
  }

  private fun loadContextTriggersLocked(): List<ContextTriggerEntity> {
    val raw = prefs.getString(KEY_CONTEXT_TRIGGERS, null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        ContextTriggerEntity(
          id = obj.optLong("id", 0L),
          label = obj.optString("label", "Trigger"),
          triggerType = obj.optString("triggerType", ContextTriggerType.WIFI_SSID),
          enabled = obj.optBoolean("enabled", true),
          appListId =
            if (obj.isNull("appListId") || !obj.has("appListId")) null
            else obj.optLong("appListId").takeIf { it > 0L },
          triggerKey = obj.optString("triggerKey", ""),
          exitBehavior = obj.optString("exitBehavior", ContextTriggerExitBehavior.UNLOCK_ON_EXIT),
          lockDurationMinutes = obj.optInt("lockDurationMinutes", 60),
          actionKind = obj.optString("actionKind", ContextTriggerActionKind.START_LOCK),
        )
      }
    }.getOrDefault(emptyList())
  }

  private fun persistContextTriggersLocked(items: List<ContextTriggerEntity>) {
    val arr = JSONArray()
    for (item in items) {
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("label", item.label)
          put("triggerType", item.triggerType)
          put("enabled", item.enabled)
          if (item.appListId != null) put("appListId", item.appListId)
          else put("appListId", JSONObject.NULL)
          put("triggerKey", item.triggerKey)
          put("exitBehavior", item.exitBehavior)
          put("lockDurationMinutes", item.lockDurationMinutes)
          put("actionKind", item.actionKind)
        }
      )
    }
    prefs.edit().putString(KEY_CONTEXT_TRIGGERS, arr.toString()).apply()
  }

  private fun loadQuarantinedAppsLocked(): List<QuarantinedAppEntity> {
    val raw = prefs.getString(KEY_QUARANTINED_APPS, null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val pkg = obj.optString("packageName", "")
        if (pkg.isBlank()) return@mapNotNull null
        QuarantinedAppEntity(
          packageName = pkg,
          appLabel = obj.optString("appLabel", pkg),
          installedAtMillis = obj.optLong("installedAtMillis", 0L),
        )
      }
    }.getOrDefault(emptyList())
  }

  private fun persistQuarantinedAppsLocked(items: List<QuarantinedAppEntity>) {
    val arr = JSONArray()
    for (item in items) {
      arr.put(
        JSONObject().apply {
          put("packageName", item.packageName)
          put("appLabel", item.appLabel)
          put("installedAtMillis", item.installedAtMillis)
        }
      )
    }
    prefs.edit().putString(KEY_QUARANTINED_APPS, arr.toString()).apply()
  }

  private fun loadSecurityAuditEventsLocked(): List<SecurityAuditEventEntity> {
    val raw = prefs.getString(KEY_SECURITY_AUDIT, null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        SecurityAuditEventEntity(
          id = obj.optLong("id", 0L),
          severity = obj.optString("severity", SecurityAuditSeverity.INFO),
          summary = obj.optString("summary", ""),
          detail = obj.optString("detail", ""),
          occurredAtMillis = obj.optLong("occurredAtMillis", 0L),
        )
      }
    }.getOrDefault(emptyList())
  }

  private fun persistSecurityAuditEventsLocked(items: List<SecurityAuditEventEntity>) {
    val arr = JSONArray()
    for (item in items) {
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("severity", item.severity)
          put("summary", item.summary)
          put("detail", item.detail)
          put("occurredAtMillis", item.occurredAtMillis)
        }
      )
    }
    prefs.edit().putString(KEY_SECURITY_AUDIT, arr.toString()).apply()
  }

  private fun loadDailyAppUsageLocked(): List<DailyAppUsageEntity> {
    val raw = prefs.getString(KEY_DAILY_APP_USAGE, null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val pkg = obj.optString("packageName", "")
        val dayKey = obj.optString("dayKey", "")
        if (pkg.isBlank() || dayKey.isBlank()) return@mapNotNull null
        DailyAppUsageEntity(
          packageName = pkg,
          dayKey = dayKey,
          usedMillis = obj.optLong("usedMillis", 0L),
          launchCount = obj.optInt("launchCount", 0),
          lastLaunchEventMs = obj.optLong("lastLaunchEventMs", 0L),
        )
      }
    }.getOrDefault(emptyList())
  }

  private fun persistDailyAppUsageLocked(items: List<DailyAppUsageEntity>) {
    persistDailyAppUsageSnapshot(items)
  }

  private fun persistDailyAppUsageSnapshot(items: List<DailyAppUsageEntity>) {
    val arr = JSONArray()
    for (item in items) {
      arr.put(
        JSONObject().apply {
          put("packageName", item.packageName)
          put("dayKey", item.dayKey)
          put("usedMillis", item.usedMillis)
          put("launchCount", item.launchCount)
          put("lastLaunchEventMs", item.lastLaunchEventMs)
        }
      )
    }
    prefs.edit().putString(KEY_DAILY_APP_USAGE, arr.toString()).apply()
  }

  private fun buildBlockedSettingsPagesLocked(): List<BlockedSettingsPageRule> {
    val overrides = loadBlockedSettingsOverridesLocked()
    return SettingsPageBlockerCatalog.mergeWithOverrides(
      presets = SettingsPageBlockerCatalog.PRESET_SETTINGS_PAGES,
      discovered = discoveredSettingsPages,
      overrides = overrides,
    )
  }

  private fun loadBlockedSettingsOverridesLocked(): List<StoredSettingsPageOverride> {
    val raw = prefs.getString(KEY_BLOCKED_SETTINGS_PAGES, null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val id = obj.optString("id", "").trim()
        if (id.isBlank()) return@mapNotNull null
        StoredSettingsPageOverride(
          id = id,
          enabled = obj.optBoolean("enabled", false),
          isCustom = obj.optBoolean("isCustom", false),
          title = obj.optString("title", ""),
          description = obj.optString("description", ""),
          category =
            SettingsPageCategory.entries.firstOrNull {
              it.name == obj.optString("category", "")
            } ?: SettingsPageCategory.CUSTOM,
          classNameHints = parseJsonStringList(obj.optJSONArray("classNameHints")),
          titleKeywords = parseJsonStringList(obj.optJSONArray("titleKeywords")),
          bodyMarkerKeywords = parseJsonStringList(obj.optJSONArray("bodyMarkerKeywords")),
        )
      }
    }.getOrDefault(emptyList())
  }

  private fun persistBlockedSettingsOverridesLocked(items: List<StoredSettingsPageOverride>) {
    val arr = JSONArray()
    for (item in items) {
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("enabled", item.enabled)
          put("isCustom", item.isCustom)
          put("title", item.title)
          put("description", item.description)
          put("category", item.category.name)
          put("classNameHints", JSONArray(item.classNameHints))
          put("titleKeywords", JSONArray(item.titleKeywords))
          put("bodyMarkerKeywords", JSONArray(item.bodyMarkerKeywords))
        }
      )
    }
    prefs.edit().putString(KEY_BLOCKED_SETTINGS_PAGES, arr.toString()).apply()
  }

  private fun parseJsonStringList(arr: JSONArray?): List<String> {
    if (arr == null) return emptyList()
    return (0 until arr.length())
      .mapNotNull { i -> arr.optString(i, "").trim().takeIf { it.isNotEmpty() } }
  }

  companion object {
    private const val PREFS_NAME = "allagi_expansion_store"
    private const val MAX_AUDIT_EVENTS = 100
    private const val KEY_NEXT_RULE_ID = "next_rule_id"
    private const val KEY_NEXT_TRIGGER_ID = "next_trigger_id"
    private const val KEY_NEXT_AUDIT_ID = "next_audit_id"
    private const val KEY_CONTENT_FILTERS = "content_filters_json"
    private const val KEY_CONTEXT_TRIGGERS = "context_triggers_json"
    private const val KEY_QUARANTINED_APPS = "quarantined_apps_json"
    private const val KEY_SECURITY_AUDIT = "security_audit_json"
    private const val KEY_DAILY_APP_USAGE = "daily_app_usage_json"
    private const val KEY_BLOCKED_SETTINGS_PAGES = "blocked_settings_pages_json"
    private const val KEY_HELD_NOTIFICATIONS = "held_notifications_json"
    private const val KEY_PREVIOUS_DND_FILTER = "previous_dnd_filter"
    private const val KEY_PAUSE_GRANT_PREFIX = "pause_grant_"
    private const val KEY_PARTNER_NFC_SALT = "partner_nfc_salt"
    private const val KEY_PARTNER_NFC_HASH = "partner_nfc_hash"
    private const val KEY_PARTNER_QR_SALT = "partner_qr_salt"
    private const val KEY_PARTNER_QR_HASH = "partner_qr_hash"
    private const val KEY_PARTNER_NFC_SALT_PREFIX = "partner_nfc_salt_slot_"
    private const val KEY_PARTNER_NFC_HASH_PREFIX = "partner_nfc_hash_slot_"
    private const val KEY_PARTNER_QR_SALT_PREFIX = "partner_qr_salt_slot_"
    private const val KEY_PARTNER_QR_HASH_PREFIX = "partner_qr_hash_slot_"
    private const val KEY_LAST_OBSERVED_WALL_MS = "last_observed_wall_ms"
    private const val KEY_ACTIVE_TRIGGER_LOCK_ID = "active_trigger_lock_id"
    private const val KEY_ACTIVE_TRIGGER_UNTIL_EXIT_LABEL = "active_trigger_until_exit_label"
    private const val KEY_TRIGGER_ACTIVE_PREFIX = "trigger_active_"
  }
}

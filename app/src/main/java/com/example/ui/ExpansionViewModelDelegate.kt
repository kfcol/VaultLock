package com.example.ui

import android.app.KeyguardManager
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.example.VaultLockApp
import com.example.data.AllowlistScope
import com.example.data.AllowlistEnforcementAction
import com.example.data.AppFilterMode
import com.example.data.AutoBlockNewInstallsMode
import com.example.data.ContentFilterRuleEntity
import com.example.data.ContextTriggerEntity
import com.example.data.HapticFeedbackMode
import com.example.data.LockLogSessionWithEvents
import com.example.data.NotificationMuteMode
import com.example.data.QuarantinedAppEntity
import com.example.data.SecurityAuditEventEntity
import com.example.data.SecurityAuditSeverity
import com.example.domain.AccountabilityLockPolicy
import com.example.domain.AccountabilitySessionPartner
import com.example.domain.BlockedSettingsPageRule
import com.example.domain.EXTENDED_MAX_DURATION_MINUTES
import com.example.domain.LockEvaluator
import com.example.domain.PermissionStatusHelper
import com.example.domain.RequiredPasswordKind
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.formatDurationCompact
import com.example.domain.formatDurationHuman
import com.example.service.LockSessionForegroundService
import com.example.service.NotificationMuteController
import com.example.service.ScreenLockController
import com.example.service.VaultLockAccessibilityService
import com.example.ui.widget.VaultLockWidgetUpdater
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class ExpansionUiState(
  val contentFilterRules: List<ContentFilterRuleEntity> = emptyList(),
  val contextTriggers: List<ContextTriggerEntity> = emptyList(),
  val quarantinedApps: List<QuarantinedAppEntity> = emptyList(),
  val securityAuditEvents: List<SecurityAuditEventEntity> = emptyList(),
  val activeUntilExitTriggerLabel: String? = null,
  val blockedSettingsPages: List<BlockedSettingsPageRule> = emptyList(),
  val isScanningSettingsPages: Boolean = false,
)

class ExpansionViewModelDelegate(
  private val app: VaultLockApp,
  private val scope: CoroutineScope,
  private val onEmitMessage: (String) -> Unit,
  private val onRefreshBoundaryClock: () -> Unit,
  private val getActiveAccountabilitySession: () -> AccountabilitySessionPartner? = { null },
) {

  private val repo = app.repository
  private val expansionStore = app.expansionStore
  private val isScanningSettingsFlow = MutableStateFlow(false)

  private val baseExpansionFlow =
    combine(
      expansionStore.contentFilterRulesFlow,
      expansionStore.contextTriggersFlow,
      expansionStore.quarantinedAppsFlow,
      expansionStore.securityAuditEventsFlow,
      expansionStore.activeUntilExitTriggerLabel,
    ) { filters, triggers, quarantined, audit, untilExitLabel ->
      ExpansionUiState(
        contentFilterRules = filters,
        contextTriggers = triggers,
        quarantinedApps = quarantined,
        securityAuditEvents = audit,
        activeUntilExitTriggerLabel = untilExitLabel,
      )
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

  val expansionState: StateFlow<ExpansionUiState> =
    combine(
      baseExpansionFlow,
      expansionStore.blockedSettingsPagesFlow,
      isScanningSettingsFlow,
    ) { base, settingsPages, scanningSettings ->
      base.copy(
        blockedSettingsPages = settingsPages,
        isScanningSettingsPages = scanningSettings,
      )
    }.distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ExpansionUiState(),
      )

  fun extendActiveLockNowChecked(additionalMinutes: Int) {
    scope.launch {
      val prefs = repo.getPreferences()
      if (!prefs.extendActiveLockEnabled) {
        onEmitMessage("Extending active locks is disabled in Preferences.")
        return@launch
      }
      if (prefs.extendActiveLockRequireUnlocked) {
        val km = app.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isKeyguardLocked == true) {
          onEmitMessage("Unlock your phone before extending an active lock.")
          return@launch
        }
      }
      val maxMinutes =
        if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
        else STANDARD_MAX_DURATION_MINUTES
      val now = System.currentTimeMillis()
      val currentEnd = repo.getLockSession()?.endTimeMillis ?: 0L
      val updated =
        repo.extendLockNowSession(
          additionalMinutes = additionalMinutes,
          nowMillis = now,
          maxDurationMinutes = maxMinutes,
        )
      onRefreshBoundaryClock()
      VaultLockWidgetUpdater.refreshAllAsync(app)
      when {
        updated == null -> onEmitMessage("No active Lock Now session to extend.")
        updated.endTimeMillis > currentEnd -> {
          ScreenLockController.performFeedback(app, prefs.hapticFeedbackMode)
          onEmitMessage("Extended lock by +${formatDurationCompact(additionalMinutes)}.")
        }
        else ->
          onEmitMessage("Already at maximum lock cap (${formatDurationCompact(maxMinutes)}).")
      }
    }
  }

  fun startLockNowUntilClockTime(hour: Int, minute: Int, strictNoCancel: Boolean) {
    scope.launch {
      val status = PermissionStatusHelper.inspect(app)
      if (!status.canEnforceLock) {
        onEmitMessage(
          if (!status.isAccessibilityEnabled) {
            "Enable Allagí Accessibility Service in Setup first."
          } else {
            "Android 8 or lower requires Device Admin enabled to lock the screen."
          }
        )
        return@launch
      }

      val prefs = repo.getPreferences()
      val now = System.currentTimeMillis()
      val targetMillis = LockEvaluator.computeTargetMillisForClockTime(hour, minute, now)
      val maxMinutes =
        if (prefs.allowExtendedLockDuration) EXTENDED_MAX_DURATION_MINUTES
        else STANDARD_MAX_DURATION_MINUTES
      val requestedMinutes = (((targetMillis - now) + 59_999L) / 60_000L).toInt().coerceIn(1, maxMinutes)
      val appLists = repo.getAppLists()
      val resolvedList = repo.resolveLockNowList(prefs, appLists)
      val isBlocklist =
        resolvedList?.isBlocklistMode ?: (prefs.lockNowFilterMode == AppFilterMode.BLOCKLIST)
      val strictActive = strictNoCancel && prefs.strictNoCancelFeatureEnabled

      val startedSession =
        repo.startLockNowSession(
          durationMinutes = requestedMinutes,
          nowMillis = now,
          maxDurationMinutes = maxMinutes,
          isStrictNoCancel = strictActive,
        )
      val schedules = repo.getEnabledSchedules()
      val startedState =
        LockEvaluator.evaluateActiveLock(
          lockSession = startedSession,
          schedules = schedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = appLists,
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      repo.ensureLockLogSessionActive(
        activeState = startedState,
        lockSession = startedSession,
        sourceEvent = com.example.data.VaultLockRepository.LOG_SOURCE_USER_ACTION,
        startDetail =
          buildString {
            append("Started Lock Now (${formatDurationHuman(requestedMinutes)})")
            if (strictActive) append(" • Strict No-Cancel")
          },
        nowMillis = now,
      )
      ScreenLockController.resetFloatingButtonTempHidden()
      onRefreshBoundaryClock()
      ScreenLockController.syncKeyguardBiometricRestriction(
        context = app,
        lockActive = !isBlocklist,
        disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
      )
      NotificationMuteController.syncOnStateChange(app, startedState, prefs, now)
      LockSessionForegroundService.ensureRunning(app)
      VaultLockAccessibilityService.requestFloatingButtonSync()
      VaultLockWidgetUpdater.refreshAllAsync(app)
      ScreenLockController.performFeedback(app, prefs.hapticFeedbackMode)
      ScreenLockController.playFocusChimeIfEnabled(app, prefs.focusChimesEnabled)

      if (isBlocklist) {
        onEmitMessage("Specific app blocking started (${formatDurationCompact(requestedMinutes)}).")
      } else {
        val locked =
          ScreenLockController.triggerImmediateLock(
            context = app,
            preferDeviceAdmin = prefs.preferDeviceAdminLock,
            disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
            cooldownMillis = prefs.cooldownMillis,
            respectCooldown = false,
          )
        if (locked) {
          repo.recordLockLogTrigger(
            activeState = startedState,
            lockSession = startedSession,
            triggerKind = com.example.data.VaultLockRepository.LOG_TRIGGER_MANUAL_LOCK,
            sourceEvent = com.example.data.VaultLockRepository.LOG_SOURCE_USER_ACTION,
            enforcementAction = "Screen Locked",
            detail = "Locked on clock-target Lock Now start",
            nowMillis = now,
          )
        } else {
          onEmitMessage("Session started, but screen lock permission needs attention.")
        }
      }
    }
  }

  fun duplicateSchedule(scheduleId: Long) {
    scope.launch {
      val orig = repo.getScheduleById(scheduleId) ?: return@launch
      val existing = repo.getAllSchedules()
      val copyLabel = LockEvaluator.resolveUniqueScheduleName("${orig.label} Copy", existing)
      val nextSort =
        (existing.filter { it.sortOrder != Int.MAX_VALUE }.maxOfOrNull { it.sortOrder }
          ?: (existing.size - 1)) + 1
      val newId =
        repo.upsertSchedule(
          orig.copy(
            id = 0L,
            label = copyLabel,
            enabled = false,
            enabledSinceMillis = 0L,
            requireAccountabilityPassword = false,
            sortOrder = nextSort,
            skipUntilMillis = 0L,
          )
        )
      if (orig.useCustomAllowlist && orig.appListId == null) {
        val srcKey =
          if (orig.isBlocklistMode) AllowlistScope.scheduleBlockedScopeKey(orig.id)
          else AllowlistScope.scheduleScopeKey(orig.id)
        val dstKey =
          if (orig.isBlocklistMode) AllowlistScope.scheduleBlockedScopeKey(newId)
          else AllowlistScope.scheduleScopeKey(newId)
        repo.copyAllowlist(srcKey, dstKey)
      }
      onEmitMessage("Duplicated \"${orig.label}\" as disabled copy.")
    }
  }

  fun skipNextScheduleOccurrence(scheduleId: Long) {
    scope.launch {
      val sched = repo.getScheduleById(scheduleId) ?: return@launch
      val prefs = repo.getPreferences()
      val now = System.currentTimeMillis()
      val cal = Calendar.getInstance().apply { timeInMillis = now }
      val isCurrentlyActive =
        LockEvaluator.isScheduleActiveAt(
          schedule = sched,
          calendar = cal,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      val skipTarget =
        if (isCurrentlyActive) {
          val activeEnd =
            LockEvaluator.computeActiveScheduleEndTimeMillis(
              schedule = sched,
              nowMillis = now,
              allowExtendedLockDuration = prefs.allowExtendedLockDuration,
              vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
            ) ?: (now + 60_000L)
          maxOf(now + 60_000L, activeEnd)
        } else {
          val nextStart =
            LockEvaluator.computeNextStartTimeMillis(
              schedule = sched,
              nowMillis = now,
              allowExtendedLockDuration = prefs.allowExtendedLockDuration,
              vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
            )
          if (nextStart == null) {
            onEmitMessage("No upcoming occurrence found to skip.")
            return@launch
          }
          nextStart + 60_000L
        }
      repo.upsertSchedule(sched.copy(skipUntilMillis = skipTarget))
      resyncScheduleEnforcementAndWidgets(prefs, now)
      onEmitMessage(
        if (isCurrentlyActive) "Skipped current occurrence of \"${sched.label}\"."
        else "Skipped next occurrence of \"${sched.label}\"."
      )
    }
  }

  fun clearScheduleSkip(scheduleId: Long) {
    scope.launch {
      val sched = repo.getScheduleById(scheduleId) ?: return@launch
      val prefs = repo.getPreferences()
      val now = System.currentTimeMillis()
      repo.upsertSchedule(sched.copy(skipUntilMillis = 0L))
      resyncScheduleEnforcementAndWidgets(prefs, now)
      onEmitMessage("Restored next occurrence for \"${sched.label}\".")
    }
  }

  fun bulkSetSchedulesEnabled(scheduleIds: Collection<Long>, enabled: Boolean) {
    val distinctIds = scheduleIds.distinct()
    if (distinctIds.isEmpty()) return
    scope.launch {
      val prefs = repo.getPreferences()
      val now = System.currentTimeMillis()
      val cal = Calendar.getInstance().apply { timeInMillis = now }
      var changedCount = 0
      var skippedProtected = 0
      var skippedMultiDay = 0

      for (id in distinctIds) {
        val sched = repo.getScheduleById(id) ?: continue
        if (sched.enabled == enabled) continue
        if (enabled && sched.isMultiDay && !prefs.allowExtendedLockDuration) {
          skippedMultiDay++
          continue
        }
        val activeNow =
          LockEvaluator.isScheduleActiveAt(
            schedule = sched,
            calendar = cal,
            allowExtendedLockDuration = prefs.allowExtendedLockDuration,
            vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
          )
        val required =
          AccountabilityLockPolicy.requiredPasswordForScheduleToggle(
            prefs = prefs,
            schedule = sched,
            newEnabled = enabled,
            isCurrentlyActive = activeNow,
          )
        if (required != RequiredPasswordKind.NONE) {
          skippedProtected++
          continue
        }
        repo.setScheduleEnabled(id, enabled)
        if (!enabled) {
          ScreenLockController.cancelScheduleAlarm(app, id)
        }
        changedCount++
      }

      resyncScheduleEnforcementAndWidgets(prefs, now)
      val actionWord = if (enabled) "Enabled" else "Paused"
      val statusMsg =
        buildString {
          append("$actionWord $changedCount ${if (changedCount == 1) "schedule" else "schedules"}")
          if (skippedProtected > 0) append(" ($skippedProtected password-protected skipped)")
          if (skippedMultiDay > 0) append(" ($skippedMultiDay multi-day skipped)")
          append(".")
        }
      onEmitMessage(statusMsg)
    }
  }

  fun setVacationPauseHours(hours: Int) {
    scope.launch {
      val prefs = repo.getPreferences()
      val now = System.currentTimeMillis()
      val until = if (hours <= 0) 0L else now + hours * 3_600_000L
      repo.setVacationPauseUntilMillis(until)
      val updatedPrefs = repo.getPreferences()
      resyncScheduleEnforcementAndWidgets(updatedPrefs, now)
      if (until == 0L) {
        onEmitMessage("Vacation pause ended. Schedules resumed.")
      } else {
        onEmitMessage("Schedules paused for ${formatDurationHuman(hours * 60)}.")
      }
    }
  }

  fun duplicateAppList(listId: Long) {
    scope.launch {
      val orig = repo.getAppListById(listId) ?: return@launch
      val packages = repo.getAllowedPackages(AllowlistScope.listScopeKey(listId)).toSet()
      val existingNames = repo.getAppLists().map { it.name.lowercase(Locale.ROOT) }.toSet()
      var copyName = "${orig.name} Copy"
      var suffix = 2
      while (copyName.lowercase(Locale.ROOT) in existingNames) {
        copyName = "${orig.name} Copy ($suffix)"
        suffix++
      }
      repo.createAppList(
        name = copyName,
        isBlocklistMode = orig.isBlocklistMode,
        packages = packages,
        setAsDefault = false,
        listMode = orig.resolvedListMode(),
        dailyBudgetMinutes = orig.dailyBudgetMinutes,
        budgetAction = orig.resolvedBudgetAction(),
        dailyLaunchLimit = orig.dailyLaunchLimit,
        maxMinutesPerLaunch = orig.maxMinutesPerLaunch,
        pauseBeforeOpenSeconds = orig.pauseBeforeOpenSeconds,
        pauseDurationChoices = orig.pauseDurationChoices,
        pauseCustomMessage = orig.pauseCustomMessage,
        colorTagKey = orig.colorTagKey,
        iconTagKey = orig.iconTagKey,
      )
      onEmitMessage("Duplicated \"${orig.name}\" as \"$copyName\".")
    }
  }

  // --- Preferences & Expansion Settings ---

  fun setExtendActiveLockEnabled(enabled: Boolean) {
    scope.launch { repo.setExtendActiveLockEnabled(enabled) }
  }

  fun setExtendActiveLockRequireUnlocked(requireUnlocked: Boolean) {
    scope.launch { repo.setExtendActiveLockRequireUnlocked(requireUnlocked) }
  }

  fun setStrictNoCancelFeatureEnabled(enabled: Boolean) {
    scope.launch { repo.setStrictNoCancelFeatureEnabled(enabled) }
  }

  fun setAllowlistEnforcementAction(action: AllowlistEnforcementAction) {
    scope.launch { repo.setAllowlistEnforcementAction(action) }
  }

  fun setDailyLaunchLimitsFeatureEnabled(enabled: Boolean) {
    scope.launch { repo.setDailyLaunchLimitsFeatureEnabled(enabled) }
  }

  fun setAutoBlockNewInstalls(enabled: Boolean, mode: AutoBlockNewInstallsMode) {
    scope.launch { repo.setAutoBlockNewInstalls(enabled, mode) }
  }

  fun setAppOpenBiometricLock(enabled: Boolean, timeoutSeconds: Int) {
    scope.launch { repo.setAppOpenBiometricLock(enabled, timeoutSeconds) }
  }

  fun setHapticFeedbackMode(mode: HapticFeedbackMode) {
    scope.launch { repo.setHapticFeedbackMode(mode) }
  }

  fun setFocusChimesEnabled(enabled: Boolean) {
    scope.launch { repo.setFocusChimesEnabled(enabled) }
  }

  fun setLockEventLogLimit(limit: Int) {
    scope.launch { repo.setLockEventLogLimit(limit) }
  }

  fun setDrawerHeaderOptions(
    showClockBattery: Boolean,
    showCountdown: Boolean,
    showTorchToggle: Boolean,
    pinnedDialNumbers: String,
  ) {
    scope.launch {
      repo.setDrawerHeaderOptions(
        showClockBattery = showClockBattery,
        showCountdown = showCountdown,
        showTorchToggle = showTorchToggle,
        pinnedDialNumbers = pinnedDialNumbers,
      )
    }
  }

  fun setBlockedPopupCustomization(title: String, message: String, showAttempts: Boolean) {
    scope.launch { repo.setBlockedPopupCustomization(title, message, showAttempts) }
  }

  fun setCardDensityCompact(compact: Boolean) {
    scope.launch { repo.setCardDensityCompact(compact) }
  }

  fun setNotificationMuteMode(mode: NotificationMuteMode) {
    scope.launch {
      repo.setNotificationMuteMode(mode)
      val now = System.currentTimeMillis()
      val prefs = repo.getPreferences()
      val active =
        LockEvaluator.evaluateActiveLock(
          lockSession = repo.getLockSession(),
          schedules = repo.getEnabledSchedules(),
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = repo.getAppLists(),
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
          vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
        )
      NotificationMuteController.syncOnStateChange(app, active, prefs, now)
    }
  }

  fun setDailyBudgetResetHour(hour: Int) {
    scope.launch { repo.setDailyBudgetResetHour(hour) }
  }

  fun setExternalAutomation(enabled: Boolean, secret: String) {
    scope.launch { repo.setExternalAutomation(enabled, secret) }
  }

  // --- Partner Accountability NFC & QR Binding (Per-Partner Slots 1..5) ---

  fun bindAccountabilityNfcTag(uidHex: String, password: String?, onResult: (String?) -> Unit) {
    bindAccountabilityNfcTagForSlot(
      slotIndex = 1,
      slotLabel = "Primary",
      uidHex = uidHex,
      password = password,
      onResult = onResult,
    )
  }

  fun bindAccountabilityNfcTagForSlot(
    slotIndex: Int,
    slotLabel: String,
    uidHex: String,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    scope.launch {
      val prefs = repo.getPreferences()
      val session = getActiveAccountabilitySession()
      if (session != null && !session.isAdmin && session.slotIndex != slotIndex) {
        onResult("Only the owner of this slot can bind or replace its NFC chip.")
        return@launch
      }
      val slotSummary = prefs.accountabilityPasswordSlots.firstOrNull { it.slotIndex == slotIndex }
      if (slotSummary?.disabledByAdmin == true && session?.isAdmin != true) {
        onResult("This partner slot is disabled by Admin.")
        return@launch
      }
      if (prefs.hasAccountabilityPassword) {
        val err = repo.verifySpecificAccountabilitySlotWithCooldown(slotIndex, password.orEmpty())
        if (err != null) {
          expansionStore.recordSecurityAuditEvent(
            severity = SecurityAuditSeverity.WARNING,
            summary = "Failed NFC chip bind verification ($slotLabel)",
            detail = err,
          )
          onResult(err)
          return@launch
        }
      }
      runCatching { expansionStore.bindAccountabilityNfcTagForSlot(slotIndex, slotLabel, uidHex) }
        .onSuccess {
          onEmitMessage("NFC chip bound for $slotLabel.")
          onResult(null)
        }
        .onFailure { onResult(it.message ?: "Could not bind NFC chip.") }
    }
  }

  fun unbindAccountabilityNfcTag(password: String?, onResult: (String?) -> Unit) {
    unbindAccountabilityNfcTagForSlot(
      slotIndex = 1,
      slotLabel = "Primary",
      password = password,
      onResult = onResult,
    )
  }

  fun unbindAccountabilityNfcTagForSlot(
    slotIndex: Int,
    slotLabel: String,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    scope.launch {
      val prefs = repo.getPreferences()
      val session = getActiveAccountabilitySession()
      if (session != null && !session.isAdmin && session.slotIndex != slotIndex) {
        onResult("Only the owner or Admin partner can delete this NFC chip.")
        return@launch
      }
      if (prefs.hasAccountabilityPassword) {
        val err = repo.verifyOwnerOrAdminSlotWithCooldown(slotIndex, password.orEmpty())
        if (err != null) {
          onResult(err)
          return@launch
        }
      }
      expansionStore.unbindAccountabilityNfcTagForSlot(slotIndex, slotLabel)
      onEmitMessage("NFC chip deleted for $slotLabel.")
      onResult(null)
    }
  }

  fun generateAccountabilityQrToken(
    password: String?,
    onResult: (String?, String?) -> Unit,
  ) {
    generateAccountabilityQrTokenForSlot(
      slotIndex = 1,
      slotLabel = "Primary",
      password = password,
      onResult = onResult,
    )
  }

  fun generateAccountabilityQrTokenForSlot(
    slotIndex: Int,
    slotLabel: String,
    password: String?,
    onResult: (String?, String?) -> Unit,
  ) {
    scope.launch {
      val prefs = repo.getPreferences()
      val session = getActiveAccountabilitySession()
      if (session != null && !session.isAdmin && session.slotIndex != slotIndex) {
        onResult("Only the owner of this slot can generate or rotate its QR key.", null)
        return@launch
      }
      val slotSummary = prefs.accountabilityPasswordSlots.firstOrNull { it.slotIndex == slotIndex }
      if (slotSummary?.disabledByAdmin == true && session?.isAdmin != true) {
        onResult("This partner slot is disabled by Admin.", null)
        return@launch
      }
      if (prefs.hasAccountabilityPassword) {
        val err = repo.verifySpecificAccountabilitySlotWithCooldown(slotIndex, password.orEmpty())
        if (err != null) {
          onResult(err, null)
          return@launch
        }
      }
      val token = expansionStore.generateAccountabilityQrTokenForSlot(slotIndex, slotLabel)
      onEmitMessage("Generated QR key for $slotLabel.")
      onResult(null, token)
    }
  }

  fun revokeAccountabilityQrToken(password: String?, onResult: (String?) -> Unit) {
    revokeAccountabilityQrTokenForSlot(
      slotIndex = 1,
      slotLabel = "Primary",
      password = password,
      onResult = onResult,
    )
  }

  fun revokeAccountabilityQrTokenForSlot(
    slotIndex: Int,
    slotLabel: String,
    password: String?,
    onResult: (String?) -> Unit,
  ) {
    scope.launch {
      val prefs = repo.getPreferences()
      val session = getActiveAccountabilitySession()
      if (session != null && !session.isAdmin && session.slotIndex != slotIndex) {
        onResult("Only the owner or Admin partner can delete this QR key.")
        return@launch
      }
      if (prefs.hasAccountabilityPassword) {
        val err = repo.verifyOwnerOrAdminSlotWithCooldown(slotIndex, password.orEmpty())
        if (err != null) {
          onResult(err)
          return@launch
        }
      }
      expansionStore.revokeAccountabilityQrTokenForSlot(slotIndex, slotLabel)
      onEmitMessage("QR key deleted for $slotLabel.")
      onResult(null)
    }
  }

  // --- CSV Export ---

  fun exportLockLogsCsvToUri(
    context: Context,
    uri: Uri,
    sessions: List<LockLogSessionWithEvents>,
  ) {
    scope.launch {
      val result =
        withContext(Dispatchers.IO) {
          runCatching {
            val iso = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val sb = StringBuilder()
            sb.appendLine(
              "session_id,session_type,session_title,list_name,mode,started_at,ended_at,end_reason,event_time,trigger_kind,source_event,trigger_package,trigger_app_label,enforcement_action,detail"
            )
            for (item in sessions) {
              val s = item.session
              val mode = if (s.isBlocklistMode) "Blocklist" else "Allowlist"
              val startStr = iso.format(Date(s.startedAtMillis))
              val endStr = s.endedAtMillis?.let { iso.format(Date(it)) } ?: ""
              if (item.events.isEmpty()) {
                sb.appendLine(
                  listOf(
                    s.id.toString(),
                    s.sessionType,
                    s.sessionTitle,
                    s.listName,
                    mode,
                    startStr,
                    endStr,
                    s.endReason.orEmpty(),
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                  ).joinToString(",") { csvEscape(it) }
                )
              } else {
                for (ev in item.events) {
                  sb.appendLine(
                    listOf(
                      s.id.toString(),
                      s.sessionType,
                      s.sessionTitle,
                      s.listName,
                      mode,
                      startStr,
                      endStr,
                      s.endReason.orEmpty(),
                      iso.format(Date(ev.occurredAtMillis)),
                      ev.triggerKind,
                      ev.sourceEvent,
                      ev.triggerPackage.orEmpty(),
                      ev.triggerAppLabel.orEmpty(),
                      ev.enforcementAction,
                      ev.detail,
                    ).joinToString(",") { csvEscape(it) }
                  )
                }
              }
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(sb.toString().toByteArray(Charsets.UTF_8))
              out.flush()
            } ?: error("Could not open CSV export file.")
            sessions.size
          }
        }
      result
        .onSuccess { count -> onEmitMessage("Exported $count lock log ${if (count == 1) "session" else "sessions"} to CSV.") }
        .onFailure { err -> onEmitMessage("CSV export failed: ${err.message ?: "Unknown error"}") }
    }
  }

  // --- Quarantine, Audit, Content Filters & Context Triggers ---

  fun removeQuarantinedApp(packageName: String) {
    expansionStore.removeQuarantinedApp(packageName)
    onEmitMessage("Released app from quarantine.")
  }

  fun clearQuarantinedApps() {
    expansionStore.clearQuarantinedApps()
    onEmitMessage("Cleared quarantined apps.")
  }

  fun clearSecurityAuditEvents() {
    expansionStore.clearSecurityAuditEvents()
    onEmitMessage("Cleared security audit log.")
  }

  fun saveContentFilterRule(rule: ContentFilterRuleEntity) {
    expansionStore.saveContentFilterRule(rule)
    onEmitMessage("Content filter rule saved.")
  }

  fun setContentFilterRuleEnabled(id: Long, enabled: Boolean) {
    expansionStore.setContentFilterRuleEnabled(id, enabled)
  }

  fun deleteContentFilterRule(id: Long) {
    expansionStore.deleteContentFilterRule(id)
    onEmitMessage("Content filter rule deleted.")
  }

  fun saveContextTrigger(trigger: ContextTriggerEntity) {
    expansionStore.saveContextTrigger(trigger)
    onEmitMessage("Context trigger saved.")
  }

  fun setContextTriggerEnabled(id: Long, enabled: Boolean) {
    expansionStore.setContextTriggerEnabled(id, enabled)
  }

  fun deleteContextTrigger(id: Long) {
    expansionStore.deleteContextTrigger(id)
    onEmitMessage("Context trigger deleted.")
  }

  fun refreshDiscoveredSettingsPages(showFeedback: Boolean = false) {
    if (isScanningSettingsFlow.value) return
    scope.launch {
      isScanningSettingsFlow.value = true
      val count =
        try {
          expansionStore.refreshDiscoveredSettingsPages()
        } finally {
          isScanningSettingsFlow.value = false
        }
      if (showFeedback) {
        onEmitMessage("Found $count additional Settings pages on this device.")
      }
    }
  }

  fun setBlockedSettingsPageEnabled(rule: BlockedSettingsPageRule, enabled: Boolean) {
    expansionStore.setBlockedSettingsPageEnabled(rule, enabled)
  }

  fun addCustomBlockedSettingsPage(title: String, keywordsRaw: String): Boolean {
    val ok = expansionStore.addCustomBlockedSettingsPage(title, keywordsRaw)
    if (ok) {
      onEmitMessage("Added blocked Settings page \"${title.trim()}\".")
    }
    return ok
  }

  fun deleteCustomBlockedSettingsPage(ruleId: String) {
    expansionStore.deleteCustomBlockedSettingsPage(ruleId)
    onEmitMessage("Removed custom blocked Settings page.")
  }

  private suspend fun resyncScheduleEnforcementAndWidgets(
    prefs: com.example.data.VaultLockPreferences,
    now: Long,
  ) {
    onRefreshBoundaryClock()
    val enabledSchedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    val session = repo.getLockSession()
    ScreenLockController.syncScheduleAlarms(
      context = app,
      schedules = enabledSchedules,
      lockAtScheduleStart = prefs.lockAtScheduleStart,
      allowExtendedLockDuration = prefs.allowExtendedLockDuration,
      vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
    )
    val active =
      LockEvaluator.evaluateActiveLock(
        lockSession = session,
        schedules = enabledSchedules,
        nowMillis = now,
        separateAllowlists = prefs.separateAllowlists,
        lockNowFilterMode = prefs.lockNowFilterMode,
        appLists = appLists,
        lockNowSelectedListId = prefs.lockNowAppListId,
        defaultAppListId = prefs.defaultAppListId,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
    ScreenLockController.syncKeyguardBiometricRestriction(
      context = app,
      lockActive = active.isScreenLockModeActive,
      disableFaceUnlock = prefs.disableFaceUnlockWhileLocked,
    )
    NotificationMuteController.syncOnStateChange(app, active, prefs, now)
    if (active.isAnyLockActive) {
      LockSessionForegroundService.ensureRunning(app)
    } else {
      repo.syncClosedLogSessionsIfIdle(active, endReason = "Schedule Paused")
      LockSessionForegroundService.stop(app)
    }
    if (active.activeSchedule == null || active.isBlocklistMode) {
      ScreenLockController.setDeferredScheduleLockPending(false)
    }
    VaultLockAccessibilityService.requestFloatingButtonSync()
    VaultLockWidgetUpdater.refreshAllAsync(app)
  }

  private fun csvEscape(raw: String): String {
    val clean = raw.replace("\r", " ").replace("\n", " ")
    return if (clean.contains(',') || clean.contains('"')) {
      "\"${clean.replace("\"", "\"\"")}\""
    } else {
      clean
    }
  }
}

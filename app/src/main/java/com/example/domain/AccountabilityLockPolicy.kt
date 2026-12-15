package com.example.domain

import com.example.data.ScheduleEntity
import com.example.data.VaultLockPreferences

enum class RequiredPasswordKind {
  NONE,
  DEACTIVATION,
  ACCOUNTABILITY,
}

/**
 * Single source of truth resolving whether an action requires no password, the regular
 * Deactivation Password, or the Accountability Password.
 *
 * App Accountability Lock and Schedule Accountability Lock are strictly mutually exclusive.
 */
object AccountabilityLockPolicy {

  fun isAccountabilityActive(prefs: VaultLockPreferences): Boolean =
    prefs.accountabilityLockEnabled && prefs.hasAccountabilityPassword

  fun isAppLockActive(prefs: VaultLockPreferences): Boolean =
    isAccountabilityActive(prefs) && prefs.appAccountabilityLockEnabled

  fun isScheduleLockActive(prefs: VaultLockPreferences): Boolean =
    isAccountabilityActive(prefs) &&
      prefs.scheduleAccountabilityLockEnabled &&
      !prefs.appAccountabilityLockEnabled

  fun isDeactivationPasswordPaused(prefs: VaultLockPreferences): Boolean =
    isAppLockActive(prefs) && prefs.pauseDeactivationPasswordForAppLock

  /**
   * Full-screen lockout over all of Advanced Settings applies ONLY when full App Accountability
   * Lock is active. Under Schedule Accountability Lock, Advanced Settings opens freely while
   * individual bypassable toggles and the dedicated Accountability Lock screen remain gated.
   */
  fun requiresAccountabilityForAdvancedSettings(prefs: VaultLockPreferences): Boolean =
    isAppLockActive(prefs)

  /**
   * Dedicated Accountability Lock settings page and master switch OFF require the Accountability
   * Password whenever Accountability Lock is enabled with a password set (Armed, App, or Schedule).
   */
  fun requiresAccountabilityForAccountabilityPage(prefs: VaultLockPreferences): Boolean =
    isAccountabilityActive(prefs)

  fun requiresAccountabilityForSetupScreen(prefs: VaultLockPreferences): Boolean =
    isAccountabilityActive(prefs)

  fun requiresAccountabilityForBackupImport(prefs: VaultLockPreferences): Boolean =
    isAccountabilityActive(prefs)

  // --- Granular Advanced Settings gates when Schedule Accountability Lock is active ---

  /**
   * While "Block Deactivation Password on protected schedules" is ON (default), the regular
   * Deactivation Password cannot stop a tagged schedule so users may edit it freely. If that
   * protection was turned OFF, changing Deactivation Password settings could bypass a locked
   * schedule, so they require the Accountability Password.
   */
  fun isDeactivationControlProtectedByScheduleLock(prefs: VaultLockPreferences): Boolean =
    isScheduleLockActive(prefs) && !prefs.blockDeactivationPasswordForSchedules

  fun requiresAccountabilityToDisableExtendedDuration(prefs: VaultLockPreferences): Boolean =
    isScheduleLockActive(prefs)

  fun requiresAccountabilityToEnableEmergencyAndKeyboards(prefs: VaultLockPreferences): Boolean =
    isScheduleLockActive(prefs)

  fun requiresAccountabilityToDisableFaceUnlockGuard(prefs: VaultLockPreferences): Boolean =
    isScheduleLockActive(prefs)

  fun requiresAccountabilityToDisableSettingsGuard(prefs: VaultLockPreferences): Boolean =
    isScheduleLockActive(prefs)

  fun requiresAccountabilityToModifySettingsPageBlocker(prefs: VaultLockPreferences): Boolean =
    isScheduleLockActive(prefs)

  fun requiresAccountabilityToDisableLockAtScheduleStart(prefs: VaultLockPreferences): Boolean =
    isScheduleLockActive(prefs)

  fun requiresAccountabilityToEnableDelayUntilAppCloses(prefs: VaultLockPreferences): Boolean =
    isScheduleLockActive(prefs)

  fun requiresAccountabilityForDeactivationPasswordChange(prefs: VaultLockPreferences): Boolean =
    isDeactivationControlProtectedByScheduleLock(prefs)

  fun requiresAccountabilityToDisableActiveSchedulePassword(prefs: VaultLockPreferences): Boolean =
    isDeactivationControlProtectedByScheduleLock(prefs)

  fun requiresAccountabilityToEnableUnprotectedBlockedPopup(prefs: VaultLockPreferences): Boolean =
    isDeactivationControlProtectedByScheduleLock(prefs)

  fun isScheduleProtected(prefs: VaultLockPreferences, schedule: ScheduleEntity): Boolean =
    isScheduleLockActive(prefs) && schedule.requireAccountabilityPassword

  fun hasActiveProtectedSchedule(
    prefs: VaultLockPreferences,
    schedules: List<ScheduleEntity>,
    activeScheduleIds: Set<Long>,
  ): Boolean =
    isScheduleLockActive(prefs) &&
      schedules.any { it.id in activeScheduleIds && it.requireAccountabilityPassword }

  fun requiresAccountabilityForActiveDeactivation(
    prefs: VaultLockPreferences,
    schedules: List<ScheduleEntity>,
    activeScheduleIds: Set<Long>,
  ): Boolean {
    if (isDeactivationPasswordPaused(prefs)) return true
    return hasActiveProtectedSchedule(prefs, schedules, activeScheduleIds) &&
      prefs.blockDeactivationPasswordForSchedules
  }

  fun requiredPasswordForActiveDeactivation(
    prefs: VaultLockPreferences,
    schedules: List<ScheduleEntity>,
    activeScheduleIds: Set<Long>,
  ): RequiredPasswordKind =
    when {
      requiresAccountabilityForActiveDeactivation(prefs, schedules, activeScheduleIds) ->
        RequiredPasswordKind.ACCOUNTABILITY
      prefs.hasDeactivationPassword -> RequiredPasswordKind.DEACTIVATION
      else -> RequiredPasswordKind.NONE
    }

  fun requiredPasswordForCancelLockNow(prefs: VaultLockPreferences): RequiredPasswordKind =
    when {
      isDeactivationPasswordPaused(prefs) -> RequiredPasswordKind.ACCOUNTABILITY
      prefs.hasDeactivationPassword -> RequiredPasswordKind.DEACTIVATION
      else -> RequiredPasswordKind.NONE
    }

  fun canUseUnprotectedBlockedPopupDeactivate(
    prefs: VaultLockPreferences,
    schedules: List<ScheduleEntity>,
    activeScheduleIds: Set<Long>,
  ): Boolean =
    requiredPasswordForActiveDeactivation(prefs, schedules, activeScheduleIds) ==
      RequiredPasswordKind.NONE && prefs.allowUnprotectedBlockedPopupDeactivate

  fun requiredPasswordForScheduleToggle(
    prefs: VaultLockPreferences,
    schedule: ScheduleEntity,
    newEnabled: Boolean,
    isCurrentlyActive: Boolean,
  ): RequiredPasswordKind {
    if (newEnabled) return RequiredPasswordKind.NONE
    if (isScheduleProtected(prefs, schedule)) return RequiredPasswordKind.ACCOUNTABILITY
    if (!isCurrentlyActive) return RequiredPasswordKind.NONE
    if (isDeactivationPasswordPaused(prefs)) return RequiredPasswordKind.ACCOUNTABILITY
    if (prefs.hasDeactivationPassword && prefs.requirePasswordToDisableActiveSchedule) {
      return RequiredPasswordKind.DEACTIVATION
    }
    return RequiredPasswordKind.NONE
  }

  fun requiredPasswordForScheduleEdit(
    prefs: VaultLockPreferences,
    existingSchedule: ScheduleEntity?,
    isCurrentlyActive: Boolean,
  ): RequiredPasswordKind {
    if (existingSchedule != null && isScheduleProtected(prefs, existingSchedule)) {
      return RequiredPasswordKind.ACCOUNTABILITY
    }
    if (!isCurrentlyActive) return RequiredPasswordKind.NONE
    if (isDeactivationPasswordPaused(prefs)) return RequiredPasswordKind.ACCOUNTABILITY
    if (prefs.hasDeactivationPassword && prefs.requirePasswordToDisableActiveSchedule) {
      return RequiredPasswordKind.DEACTIVATION
    }
    return RequiredPasswordKind.NONE
  }

  fun requiredPasswordForScheduleDelete(
    prefs: VaultLockPreferences,
    existingSchedule: ScheduleEntity,
  ): RequiredPasswordKind =
    if (isScheduleProtected(prefs, existingSchedule)) RequiredPasswordKind.ACCOUNTABILITY
    else RequiredPasswordKind.NONE

  fun isAppListProtectedBySchedule(
    prefs: VaultLockPreferences,
    listId: Long,
    schedules: List<ScheduleEntity>,
  ): Boolean =
    isScheduleLockActive(prefs) &&
      schedules.any { sched ->
        sched.enabled &&
          sched.requireAccountabilityPassword &&
          (sched.appListId == listId || (sched.appListId == null && prefs.defaultAppListId == listId))
      }

  fun doesAnyProtectedScheduleInheritDefaultList(
    prefs: VaultLockPreferences,
    schedules: List<ScheduleEntity>,
  ): Boolean =
    isScheduleLockActive(prefs) &&
      schedules.any { it.enabled && it.requireAccountabilityPassword && it.appListId == null }

  fun requiredPasswordForAppListMutation(
    prefs: VaultLockPreferences,
    listId: Long,
    schedules: List<ScheduleEntity>,
    activeState: ActiveLockState,
    activeScheduleIds: Set<Long>,
  ): RequiredPasswordKind {
    if (isAppListProtectedBySchedule(prefs, listId, schedules)) {
      return RequiredPasswordKind.ACCOUNTABILITY
    }
    if (activeState.isAnyLockActive && activeState.activeListId == listId) {
      if (requiresAccountabilityForActiveDeactivation(prefs, schedules, activeScheduleIds)) {
        return RequiredPasswordKind.ACCOUNTABILITY
      }
      if (prefs.hasDeactivationPassword) {
        return RequiredPasswordKind.DEACTIVATION
      }
    }
    return RequiredPasswordKind.NONE
  }

  fun requiredPasswordForSetDefaultAppList(
    prefs: VaultLockPreferences,
    schedules: List<ScheduleEntity>,
    activeState: ActiveLockState,
    activeScheduleIds: Set<Long>,
  ): RequiredPasswordKind {
    if (doesAnyProtectedScheduleInheritDefaultList(prefs, schedules)) {
      return RequiredPasswordKind.ACCOUNTABILITY
    }
    if (
      activeState.isAnyLockActive &&
        activeState.activeSchedule != null &&
        activeState.activeSchedule.appListId == null
    ) {
      if (requiresAccountabilityForActiveDeactivation(prefs, schedules, activeScheduleIds)) {
        return RequiredPasswordKind.ACCOUNTABILITY
      }
      if (prefs.hasDeactivationPassword) {
        return RequiredPasswordKind.DEACTIVATION
      }
    }
    return RequiredPasswordKind.NONE
  }
}

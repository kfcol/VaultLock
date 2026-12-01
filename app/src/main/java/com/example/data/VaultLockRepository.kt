package com.example.data

import android.content.Context
import com.example.domain.AppThemeOption
import com.example.domain.FocusStatsCalculator
import com.example.domain.STANDARD_MAX_DURATION_MINUTES
import com.example.domain.VaultLockBackupData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class VaultLockRepository(
  private val dao: VaultLockDao,
  private val prefsRepo: UserPreferencesRepository,
) {
  val preferencesFlow: Flow<VaultLockPreferences> = prefsRepo.preferencesFlow

  fun observeAllowedPackages(scope: AllowlistScope): Flow<Set<String>> =
    dao.observeAllowedPackages(scope.storageKey).map { it.toSet() }

  fun observeAllAllowedApps(): Flow<List<AllowedAppEntity>> = dao.observeAllAllowedApps()

  fun observeAppLists(): Flow<List<AppListEntity>> = dao.observeAppLists()

  fun observeSchedules(): Flow<List<ScheduleEntity>> = dao.observeSchedules()

  fun observeLockSession(): Flow<LockSessionEntity?> = dao.observeLockSession()

  fun observeDrawerFolders(): Flow<List<DrawerFolderEntity>> = dao.observeDrawerFolders()

  fun observeDrawerFoldersForList(appListId: Long): Flow<List<DrawerFolderEntity>> =
    dao.observeDrawerFoldersForList(appListId)

  fun observeDrawerAppConfigs(): Flow<List<DrawerAppConfigEntity>> = dao.observeDrawerAppConfigs()

  fun observeDrawerAppConfigsForList(appListId: Long): Flow<List<DrawerAppConfigEntity>> =
    dao.observeDrawerAppConfigsForList(appListId)

  fun observeLockDayStats(): Flow<List<LockDayStatEntity>> = dao.observeLockDayStats()

  suspend fun getLockSession(): LockSessionEntity? = dao.getLockSession()

  suspend fun getAllSchedules(): List<ScheduleEntity> = dao.getAllSchedules()

  suspend fun getEnabledSchedules(): List<ScheduleEntity> = dao.getEnabledSchedules()

  suspend fun getScheduleById(id: Long): ScheduleEntity? = dao.getScheduleById(id)

  suspend fun getAppLists(): List<AppListEntity> = dao.getAllAppLists()

  suspend fun getAppListById(id: Long): AppListEntity? = dao.getAppListById(id)

  suspend fun getAllowedPackages(scope: AllowlistScope): Set<String> =
    dao.getAllowedPackages(scope.storageKey).toSet()

  suspend fun getAllowedPackages(scopeKey: String): Set<String> =
    dao.getAllowedPackages(scopeKey).toSet()

  suspend fun getDrawerFolders(): List<DrawerFolderEntity> = dao.getDrawerFolders()

  suspend fun getDrawerAppConfigs(): List<DrawerAppConfigEntity> = dao.getDrawerAppConfigs()

  suspend fun getLockDayStats(): List<LockDayStatEntity> = dao.getLockDayStats()

  suspend fun getPreferences(): VaultLockPreferences = prefsRepo.preferencesFlow.first()

  suspend fun setAppAllowed(packageName: String, scope: AllowlistScope, allowed: Boolean) {
    setAppAllowed(packageName, scope.storageKey, allowed)
  }

  suspend fun setAppAllowed(packageName: String, scopeKey: String, allowed: Boolean) {
    if (allowed) {
      dao.insertAllowedApp(AllowedAppEntity(packageName = packageName, scope = scopeKey))
    } else {
      dao.deleteAllowedApp(packageName = packageName, scope = scopeKey)
    }
  }

  suspend fun selectAllApps(packageNames: List<String>, scope: AllowlistScope) {
    selectAllApps(packageNames, scope.storageKey)
  }

  suspend fun selectAllApps(packageNames: List<String>, scopeKey: String) {
    if (packageNames.isEmpty()) return
    val now = System.currentTimeMillis()
    val entities =
      packageNames.map { pkg ->
        AllowedAppEntity(packageName = pkg, scope = scopeKey, addedAtMillis = now)
      }
    dao.insertAllowedApps(entities)
  }

  suspend fun selectNoApps(scope: AllowlistScope) {
    selectNoApps(scope.storageKey)
  }

  suspend fun selectNoApps(scopeKey: String) {
    dao.deleteAllAllowedApps(scopeKey)
  }

  suspend fun copyAllowlist(from: AllowlistScope, to: AllowlistScope) {
    copyAllowlist(from.storageKey, to.storageKey)
  }

  suspend fun copyAllowlist(fromScopeKey: String, toScopeKey: String) {
    val sourcePackages = dao.getAllowedPackages(fromScopeKey)
    dao.deleteAllAllowedApps(toScopeKey)
    selectAllApps(sourcePackages, toScopeKey)
  }

  suspend fun createAppList(
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean = false,
  ): Long {
    val cleanName =
      name.trim().ifBlank { if (isBlocklistMode) "Blocklist" else "Allowlist" }
    val newId =
      dao.insertAppList(
        AppListEntity(
          name = cleanName,
          isBlocklistMode = isBlocklistMode,
          createdAtMillis = System.currentTimeMillis(),
        )
      )
    val scopeKey = AllowlistScope.listScopeKey(newId)
    if (packages.isNotEmpty()) {
      selectAllApps(packages.toList(), scopeKey)
    }
    if (setAsDefault) {
      prefsRepo.setDefaultAppListId(newId)
    }
    return newId
  }

  suspend fun updateAppList(
    id: Long,
    name: String,
    isBlocklistMode: Boolean,
    packages: Set<String>,
    setAsDefault: Boolean? = null,
  ) {
    val existing = dao.getAppListById(id) ?: return
    val cleanName =
      name.trim().ifBlank { if (isBlocklistMode) "Blocklist" else "Allowlist" }
    dao.updateAppList(
      existing.copy(
        name = cleanName,
        isBlocklistMode = isBlocklistMode,
      )
    )
    val scopeKey = AllowlistScope.listScopeKey(id)
    dao.deleteAllAllowedApps(scopeKey)
    if (packages.isNotEmpty()) {
      selectAllApps(packages.toList(), scopeKey)
    }
    if (setAsDefault == true) {
      prefsRepo.setDefaultAppListId(id)
    } else if (setAsDefault == false && getPreferences().defaultAppListId == id) {
      prefsRepo.setDefaultAppListId(null)
    }
  }

  suspend fun deleteAppList(id: Long) {
    dao.clearScheduleAppListReferences(id)
    dao.deleteAllAllowedApps(AllowlistScope.listScopeKey(id))
    dao.deleteDrawerAppConfigsForList(id)
    dao.deleteDrawerFoldersForList(id)
    dao.deleteAppListById(id)
    val prefs = getPreferences()
    if (prefs.defaultAppListId == id) {
      prefsRepo.setDefaultAppListId(null)
    }
    if (prefs.lockNowAppListId == id) {
      prefsRepo.setLockNowAppListId(null)
    }
  }

  suspend fun setDefaultAppListId(listId: Long?) = prefsRepo.setDefaultAppListId(listId)

  suspend fun setLockNowAppListId(listId: Long?) = prefsRepo.setLockNowAppListId(listId)

  suspend fun setBlocklistBlockAction(action: BlocklistBlockAction) =
    prefsRepo.setBlocklistBlockAction(action)

  suspend fun setDrawerAccessMode(mode: DrawerAccessMode) =
    prefsRepo.setDrawerAccessMode(mode)

  suspend fun setFloatingDrawerButtonEnabled(enabled: Boolean) =
    prefsRepo.setFloatingDrawerButtonEnabled(enabled)

  suspend fun setAllowUnprotectedBlockedPopupDeactivate(enabled: Boolean) =
    prefsRepo.setAllowUnprotectedBlockedPopupDeactivate(enabled)

  suspend fun setTimeFormatPreference(preference: TimeFormatPreference) =
    prefsRepo.setTimeFormatPreference(preference)

  suspend fun setUsageBaselineWindowDays(days: Int) =
    prefsRepo.setUsageBaselineWindowDays(days)

  suspend fun resetUsageTracking(nowMillis: Long = System.currentTimeMillis()) =
    prefsRepo.resetUsageTracking(nowMillis)

  fun resolveLockNowList(prefs: VaultLockPreferences, lists: List<AppListEntity>): AppListEntity? {
    val byId = lists.associateBy { it.id }
    return prefs.lockNowAppListId?.let { byId[it] }
      ?: prefs.defaultAppListId?.let { byId[it] }
      ?: lists.firstOrNull()
  }

  fun resolveScheduleList(
    schedule: ScheduleEntity,
    prefs: VaultLockPreferences,
    lists: List<AppListEntity>,
  ): AppListEntity? {
    val byId = lists.associateBy { it.id }
    return schedule.appListId?.let { byId[it] } ?: prefs.defaultAppListId?.let { byId[it] }
  }

  suspend fun startLockNowSession(
    durationMinutes: Int,
    nowMillis: Long = System.currentTimeMillis(),
    maxDurationMinutes: Int = STANDARD_MAX_DURATION_MINUTES,
  ): LockSessionEntity {
    val safeMinutes = durationMinutes.coerceIn(1, maxDurationMinutes)
    val endTime = nowMillis + safeMinutes * 60_000L
    val session =
      LockSessionEntity(
        id = LockSessionEntity.SINGLETON_ID,
        endTimeMillis = endTime,
        startedAtMillis = nowMillis,
        durationMinutes = safeMinutes,
      )
    dao.upsertLockSession(session)
    return session
  }

  suspend fun extendLockNowSession(
    additionalMinutes: Int,
    nowMillis: Long = System.currentTimeMillis(),
    maxDurationMinutes: Int = STANDARD_MAX_DURATION_MINUTES,
  ): LockSessionEntity? {
    val existing = dao.getLockSession() ?: return null
    if (existing.endTimeMillis <= nowMillis) return null

    val safeAddMinutes = additionalMinutes.coerceAtLeast(1)
    val maxAllowedEnd = nowMillis + maxDurationMinutes * 60_000L
    val targetEnd = (existing.endTimeMillis + safeAddMinutes * 60_000L).coerceAtMost(maxAllowedEnd)
    if (targetEnd <= existing.endTimeMillis) {
      return existing
    }
    val updatedDurationMinutes =
      ((targetEnd - existing.startedAtMillis) / 60_000L).toInt().coerceAtLeast(existing.durationMinutes)
    val updated =
      existing.copy(
        endTimeMillis = targetEnd,
        durationMinutes = updatedDurationMinutes,
      )
    dao.upsertLockSession(updated)
    return updated
  }

  suspend fun clearLockNowSession() {
    dao.clearLockSession()
  }

  suspend fun completeExpiredLockNowSessionIfNeeded(
    nowMillis: Long = System.currentTimeMillis()
  ): Boolean {
    val existing = dao.getLockSession() ?: return false
    if (existing.endTimeMillis > nowMillis) return false
    dao.clearLockSession()
    val dayKey = FocusStatsCalculator.dayKeyForMillis(existing.endTimeMillis)
    val prev = dao.getLockDayStat(dayKey) ?: LockDayStatEntity(dayKey = dayKey)
    dao.upsertLockDayStat(
      prev.copy(
        completedSessions = prev.completedSessions + 1,
        hadLockSuccess = true,
      )
    )
    return true
  }

  suspend fun recordActiveLockMillis(deltaMillis: Long, nowMillis: Long = System.currentTimeMillis()) {
    if (deltaMillis <= 0L) return
    val dayKey = FocusStatsCalculator.dayKeyForMillis(nowMillis)
    val prev = dao.getLockDayStat(dayKey) ?: LockDayStatEntity(dayKey = dayKey)
    val updatedLocked = prev.lockedMillis + deltaMillis
    dao.upsertLockDayStat(
      prev.copy(
        lockedMillis = updatedLocked,
        hadLockSuccess = prev.hadLockSuccess || updatedLocked >= 60_000L,
      )
    )
  }

  suspend fun recordBlockedAttempt(nowMillis: Long = System.currentTimeMillis()) {
    val dayKey = FocusStatsCalculator.dayKeyForMillis(nowMillis)
    val prev = dao.getLockDayStat(dayKey) ?: LockDayStatEntity(dayKey = dayKey)
    dao.upsertLockDayStat(
      prev.copy(blockedAttempts = prev.blockedAttempts + 1)
    )
  }

  suspend fun upsertSchedule(schedule: ScheduleEntity): Long {
    val now = System.currentTimeMillis()
    val normalized =
      if (schedule.id == 0L) {
        schedule.copy(enabledSinceMillis = if (schedule.enabled) now else 0L)
      } else {
        val existing = dao.getScheduleById(schedule.id)
        val newSince =
          when {
            !schedule.enabled -> 0L
            existing != null && existing.enabled && existing.enabledSinceMillis > 0L ->
              existing.enabledSinceMillis
            else -> now
          }
        schedule.copy(enabledSinceMillis = newSince)
      }
    return if (normalized.id == 0L) {
      dao.insertSchedule(normalized)
    } else {
      dao.updateSchedule(normalized)
      normalized.id
    }
  }

  suspend fun deleteSchedule(id: Long) {
    dao.deleteScheduleById(id)
    dao.deleteAllAllowedApps(AllowlistScope.scheduleScopeKey(id))
    dao.deleteAllAllowedApps(AllowlistScope.scheduleBlockedScopeKey(id))
  }

  suspend fun setScheduleEnabled(id: Long, enabled: Boolean) {
    val existing = dao.getScheduleById(id)
    val since =
      if (enabled) {
        if (existing != null && existing.enabled && existing.enabledSinceMillis > 0L) {
          existing.enabledSinceMillis
        } else {
          System.currentTimeMillis()
        }
      } else {
        0L
      }
    dao.setScheduleEnabled(id, enabled, since)
  }

  suspend fun deactivateAllLocksAndSchedules() {
    dao.clearLockSession()
    dao.disableAllSchedules()
  }

  // Backup & Restore
  suspend fun exportBackupSnapshot(): VaultLockBackupData {
    return VaultLockBackupData(
      backupVersion = VaultLockBackupData.CURRENT_BACKUP_VERSION,
      exportedAtMillis = System.currentTimeMillis(),
      preferences = getPreferences(),
      schedules = dao.getAllSchedules(),
      allowedApps = dao.getAllAllowedApps(),
      drawerFolders = dao.getDrawerFolders(),
      drawerAppConfigs = dao.getDrawerAppConfigs(),
      lockDayStats = dao.getLockDayStats(),
      appLists = dao.getAllAppLists(),
    )
  }

  suspend fun restoreBackup(backup: VaultLockBackupData) {
    val listIdMap =
      dao.restoreBackupTransaction(
        schedules = backup.schedules,
        allowedApps = backup.allowedApps,
        drawerFolders = backup.drawerFolders,
        drawerAppConfigs = backup.drawerAppConfigs,
        lockDayStats = backup.lockDayStats,
        appLists = backup.appLists,
      )
    val allRestoredLists = dao.getAllAppLists()
    val remappedDefaultId =
      backup.preferences.defaultAppListId?.let { listIdMap[it] }
        ?: if (backup.appLists.isEmpty()) {
          allRestoredLists
            .firstOrNull {
              it.isBlocklistMode == (backup.preferences.lockNowFilterMode == AppFilterMode.BLOCKLIST)
            }
            ?.id ?: allRestoredLists.firstOrNull()?.id
        } else {
          null
        }
    val remappedLockNowId =
      backup.preferences.lockNowAppListId?.let { listIdMap[it] } ?: remappedDefaultId
    prefsRepo.applyRestoredPreferences(
      backup.preferences.copy(
        defaultAppListId = remappedDefaultId,
        lockNowAppListId = remappedLockNowId,
      )
    )
  }

  // Drawer customization operations (per-allowlist profile)
  suspend fun setAppListDrawerSortMode(appListId: Long, mode: DrawerSortMode) {
    if (appListId > 0L) {
      dao.setAppListDrawerSortMode(appListId, mode.storageKey)
    } else {
      prefsRepo.setDrawerSortMode(mode)
    }
  }

  suspend fun createDrawerFolder(appListId: Long, name: String): Long {
    val trimmed = name.trim().ifBlank { "Folder" }
    val existingFolders = dao.getDrawerFoldersForList(appListId)
    val existingConfigs = dao.getDrawerAppConfigsForList(appListId)
    val maxFolderSort = existingFolders.maxOfOrNull { it.sortOrder } ?: -1
    val maxAppSort =
      existingConfigs
        .filter { it.sortOrder != Int.MAX_VALUE }
        .maxOfOrNull { it.sortOrder } ?: -1
    val nextSort = maxOf(maxFolderSort, maxAppSort) + 1
    return dao.insertDrawerFolder(
      DrawerFolderEntity(appListId = appListId, name = trimmed, sortOrder = nextSort)
    )
  }

  suspend fun renameDrawerFolder(folderId: Long, name: String) {
    val trimmed = name.trim()
    if (trimmed.isNotEmpty()) {
      dao.renameDrawerFolder(folderId, trimmed)
    }
  }

  suspend fun setDrawerFolderHidden(folderId: Long, hidden: Boolean) {
    dao.setDrawerFolderHidden(folderId, hidden)
  }

  suspend fun deleteDrawerFolder(folderId: Long) {
    dao.clearFolderAssignment(folderId)
    dao.deleteDrawerFolderById(folderId)
  }

  suspend fun moveDrawerFolder(appListId: Long, folderId: Long, delta: Int) {
    val folders = dao.getDrawerFoldersForList(appListId).toMutableList()
    val idx = folders.indexOfFirst { it.id == folderId }
    val targetIdx = idx + delta
    if (idx < 0 || targetIdx !in folders.indices) return
    val item = folders.removeAt(idx)
    folders.add(targetIdx, item)
    dao.updateDrawerFolders(folders.mapIndexed { index, f -> f.copy(sortOrder = index) })
  }

  suspend fun moveTopLevelDrawerItem(
    appListId: Long,
    orderedTopItemKeys: List<String>,
    itemKey: String,
    delta: Int,
  ) {
    val mutable = orderedTopItemKeys.toMutableList()
    val idx = mutable.indexOf(itemKey)
    val targetIdx = idx + delta
    if (idx < 0 || targetIdx !in mutable.indices) return
    val moved = mutable.removeAt(idx)
    mutable.add(targetIdx, moved)

    val existingFolders = dao.getDrawerFoldersForList(appListId).associateBy { it.id }
    val existingConfigs = dao.getDrawerAppConfigsForList(appListId).associateBy { it.packageName }

    val updatedFolders = ArrayList<DrawerFolderEntity>()
    val updatedApps = ArrayList<DrawerAppConfigEntity>()

    mutable.forEachIndexed { index, key ->
      when {
        key.startsWith(TOP_KEY_FOLDER_PREFIX) -> {
          val folderId = key.removePrefix(TOP_KEY_FOLDER_PREFIX).toLongOrNull() ?: return@forEachIndexed
          existingFolders[folderId]?.let { folder ->
            updatedFolders.add(folder.copy(sortOrder = index))
          }
        }
        key.startsWith(TOP_KEY_APP_PREFIX) -> {
          val pkg = key.removePrefix(TOP_KEY_APP_PREFIX)
          val base =
            existingConfigs[pkg] ?: DrawerAppConfigEntity(appListId = appListId, packageName = pkg)
          updatedApps.add(base.copy(sortOrder = index))
        }
      }
    }

    if (updatedFolders.isNotEmpty()) {
      dao.updateDrawerFolders(updatedFolders)
    }
    if (updatedApps.isNotEmpty()) {
      dao.upsertDrawerAppConfigs(updatedApps)
    }
  }

  suspend fun setDrawerAppHidden(appListId: Long, packageName: String, hidden: Boolean) {
    val current =
      dao.getDrawerAppConfig(appListId, packageName)
        ?: DrawerAppConfigEntity(appListId = appListId, packageName = packageName)
    dao.upsertDrawerAppConfig(current.copy(isHidden = hidden))
  }

  suspend fun setDrawerAppFolder(appListId: Long, packageName: String, folderId: Long?) {
    val current =
      dao.getDrawerAppConfig(appListId, packageName)
        ?: DrawerAppConfigEntity(appListId = appListId, packageName = packageName)
    dao.upsertDrawerAppConfig(current.copy(folderId = folderId))
  }

  suspend fun moveDrawerApp(
    appListId: Long,
    orderedGroupPackages: List<String>,
    packageName: String,
    delta: Int,
  ) {
    val mutable = orderedGroupPackages.toMutableList()
    val idx = mutable.indexOf(packageName)
    val targetIdx = idx + delta
    if (idx < 0 || targetIdx !in mutable.indices) return
    val moved = mutable.removeAt(idx)
    mutable.add(targetIdx, moved)

    val existingMap = dao.getDrawerAppConfigsForList(appListId).associateBy { it.packageName }
    val updated =
      mutable.mapIndexed { index, pkg ->
        val base =
          existingMap[pkg] ?: DrawerAppConfigEntity(appListId = appListId, packageName = pkg)
        base.copy(sortOrder = index)
      }
    dao.upsertDrawerAppConfigs(updated)
  }

  suspend fun recordDrawerAppLaunch(
    appListId: Long,
    packageName: String,
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    val current =
      dao.getDrawerAppConfig(appListId, packageName)
        ?: DrawerAppConfigEntity(appListId = appListId, packageName = packageName)
    dao.upsertDrawerAppConfig(
      current.copy(
        launchCount = current.launchCount + 1,
        lastLaunchedAtMillis = nowMillis,
      )
    )
  }

  suspend fun setSeparateAllowlists(enabled: Boolean) = prefsRepo.setSeparateAllowlists(enabled)

  suspend fun setPreferDeviceAdminLock(enabled: Boolean) = prefsRepo.setPreferDeviceAdminLock(enabled)

  suspend fun setCooldownMillis(millis: Long) = prefsRepo.setCooldownMillis(millis)

  suspend fun setLockAtScheduleStart(enabled: Boolean) = prefsRepo.setLockAtScheduleStart(enabled)

  suspend fun setAllowEmergencyAndKeyboards(enabled: Boolean) =
    prefsRepo.setAllowEmergencyAndKeyboards(enabled)

  suspend fun setHasConfirmedFirstLockWarning(confirmed: Boolean) =
    prefsRepo.setHasConfirmedFirstLockWarning(confirmed)

  suspend fun setDrawerSortMode(mode: DrawerSortMode) = prefsRepo.setDrawerSortMode(mode)

  suspend fun setHasSeenTutorialPrompt(seen: Boolean) = prefsRepo.setHasSeenTutorialPrompt(seen)

  suspend fun setAllowExtendedLockDuration(enabled: Boolean) =
    prefsRepo.setAllowExtendedLockDuration(enabled)

  suspend fun setAppTheme(theme: AppThemeOption) = prefsRepo.setAppTheme(theme)

  suspend fun setFollowSystemTheme(enabled: Boolean) = prefsRepo.setFollowSystemTheme(enabled)

  suspend fun setGuardAndroidSettings(enabled: Boolean) = prefsRepo.setGuardAndroidSettings(enabled)

  suspend fun setPreLockDelaySeconds(seconds: Int) = prefsRepo.setPreLockDelaySeconds(seconds)

  suspend fun setCustomDurationPresets(presets: List<Int>) =
    prefsRepo.setCustomDurationPresets(presets)

  suspend fun setWarnZeroAllowedApps(enabled: Boolean) =
    prefsRepo.setWarnZeroAllowedApps(enabled)

  suspend fun setLockNowFilterMode(mode: AppFilterMode) = prefsRepo.setLockNowFilterMode(mode)

  suspend fun setDisableFaceUnlockWhileLocked(enabled: Boolean) =
    prefsRepo.setDisableFaceUnlockWhileLocked(enabled)

  suspend fun setUsageBaseline(dailyUsageMillis: Long, recordedAtMillis: Long) =
    prefsRepo.setUsageBaseline(dailyUsageMillis, recordedAtMillis)

  suspend fun setHasDismissedNoPasswordNotice(dismissed: Boolean) =
    prefsRepo.setHasDismissedNoPasswordNotice(dismissed)

  suspend fun setHasConfiguredInitialEnforcement(configured: Boolean) =
    prefsRepo.setHasConfiguredInitialEnforcement(configured)

  suspend fun setDelayScheduleLockUntilAppCloses(enabled: Boolean) =
    prefsRepo.setDelayScheduleLockUntilAppCloses(enabled)

  suspend fun setRequirePasswordToDisableActiveSchedule(enabled: Boolean) =
    prefsRepo.setRequirePasswordToDisableActiveSchedule(enabled)

  suspend fun setDeactivationPassword(password: String) =
    prefsRepo.setDeactivationPassword(password)

  suspend fun clearDeactivationPassword() = prefsRepo.clearDeactivationPassword()

  suspend fun preserveUpgradeOnboardingIfNeeded(
    context: Context,
    isPackageUpdatedBroadcast: Boolean = false,
  ) {
    val prefs = getPreferences()
    if (
      prefs.hasSeenTutorialPrompt &&
        prefs.hasConfiguredInitialEnforcement &&
        prefs.hasConfirmedFirstLockWarning
    ) {
      return
    }
    val packageUpdated =
      isPackageUpdatedBroadcast ||
        runCatching {
          val info = context.packageManager.getPackageInfo(context.packageName, 0)
          info.lastUpdateTime > info.firstInstallTime
        }.getOrDefault(false)

    val schedules = dao.getAllSchedules()
    val allowedApps = dao.getAllAllowedApps()
    val appLists = dao.getAllAppLists()
    val stats = dao.getLockDayStats()
    val session = dao.getLockSession()
    val hasDbHistory =
      schedules.isNotEmpty() ||
        allowedApps.isNotEmpty() ||
        appLists.isNotEmpty() ||
        stats.isNotEmpty() ||
        session != null ||
        dao.getDrawerFolders().isNotEmpty() ||
        dao.getDrawerAppConfigs().isNotEmpty()

    val now = System.currentTimeMillis()
    schedules
      .filter { it.enabled && it.enabledSinceMillis <= 0L }
      .forEach { sched -> dao.setScheduleEnabled(sched.id, true, now) }

    if (prefs.defaultAppListId == null && appLists.isNotEmpty()) {
      val preferredMode = prefs.lockNowFilterMode == AppFilterMode.BLOCKLIST
      val matchingList =
        appLists.firstOrNull { it.isBlocklistMode == preferredMode } ?: appLists.first()
      prefsRepo.setDefaultAppListId(matchingList.id)
      if (prefs.lockNowAppListId == null) {
        prefsRepo.setLockNowAppListId(matchingList.id)
      }
    }

    if (packageUpdated || hasDbHistory || prefs.hasDeactivationPassword) {
      val hasPriorLockUsage =
        session != null || stats.isNotEmpty() || schedules.any { it.enabled } || prefs.hasDeactivationPassword
      prefsRepo.markUpgradeOnboardingPreserved(
        markTutorialSeen = true,
        markEnforcementConfigured = true,
        markFirstLockConfirmed = hasPriorLockUsage,
      )
    }
  }

  suspend fun verifyDeactivationPassword(candidate: String): Boolean =
    prefsRepo.verifyDeactivationPassword(candidate)

  companion object {
    const val TOP_KEY_FOLDER_PREFIX = "F_"
    const val TOP_KEY_APP_PREFIX = "A_"
  }
}

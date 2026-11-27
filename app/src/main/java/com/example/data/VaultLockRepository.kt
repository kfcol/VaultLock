package com.example.data

import com.example.domain.AppThemeOption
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

  fun observeSchedules(): Flow<List<ScheduleEntity>> = dao.observeSchedules()

  fun observeLockSession(): Flow<LockSessionEntity?> = dao.observeLockSession()

  fun observeDrawerFolders(): Flow<List<DrawerFolderEntity>> = dao.observeDrawerFolders()

  fun observeDrawerAppConfigs(): Flow<List<DrawerAppConfigEntity>> = dao.observeDrawerAppConfigs()

  suspend fun getLockSession(): LockSessionEntity? = dao.getLockSession()

  suspend fun getEnabledSchedules(): List<ScheduleEntity> = dao.getEnabledSchedules()

  suspend fun getScheduleById(id: Long): ScheduleEntity? = dao.getScheduleById(id)

  suspend fun getAllowedPackages(scope: AllowlistScope): Set<String> =
    dao.getAllowedPackages(scope.storageKey).toSet()

  suspend fun getAllowedPackages(scopeKey: String): Set<String> =
    dao.getAllowedPackages(scopeKey).toSet()

  suspend fun getDrawerFolders(): List<DrawerFolderEntity> = dao.getDrawerFolders()

  suspend fun getDrawerAppConfigs(): List<DrawerAppConfigEntity> = dao.getDrawerAppConfigs()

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

  suspend fun upsertSchedule(schedule: ScheduleEntity): Long {
    return if (schedule.id == 0L) {
      dao.insertSchedule(schedule)
    } else {
      dao.updateSchedule(schedule)
      schedule.id
    }
  }

  suspend fun deleteSchedule(id: Long) {
    dao.deleteScheduleById(id)
    dao.deleteAllAllowedApps(AllowlistScope.scheduleScopeKey(id))
  }

  suspend fun setScheduleEnabled(id: Long, enabled: Boolean) {
    dao.setScheduleEnabled(id, enabled)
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
    )
  }

  suspend fun restoreBackup(backup: VaultLockBackupData) {
    dao.restoreBackupTransaction(
      schedules = backup.schedules,
      allowedApps = backup.allowedApps,
      drawerFolders = backup.drawerFolders,
      drawerAppConfigs = backup.drawerAppConfigs,
    )
    prefsRepo.applyRestoredPreferences(backup.preferences)
  }

  // Drawer customization operations
  suspend fun createDrawerFolder(name: String): Long {
    val trimmed = name.trim().ifBlank { "Folder" }
    val existing = dao.getDrawerFolders()
    val nextSort = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
    return dao.insertDrawerFolder(DrawerFolderEntity(name = trimmed, sortOrder = nextSort))
  }

  suspend fun renameDrawerFolder(folderId: Long, name: String) {
    val trimmed = name.trim()
    if (trimmed.isNotEmpty()) {
      dao.renameDrawerFolder(folderId, trimmed)
    }
  }

  suspend fun deleteDrawerFolder(folderId: Long) {
    dao.clearFolderAssignment(folderId)
    dao.deleteDrawerFolderById(folderId)
  }

  suspend fun moveDrawerFolder(folderId: Long, delta: Int) {
    val folders = dao.getDrawerFolders().toMutableList()
    val idx = folders.indexOfFirst { it.id == folderId }
    val targetIdx = idx + delta
    if (idx < 0 || targetIdx !in folders.indices) return
    val item = folders.removeAt(idx)
    folders.add(targetIdx, item)
    dao.updateDrawerFolders(folders.mapIndexed { index, f -> f.copy(sortOrder = index) })
  }

  suspend fun setDrawerAppHidden(packageName: String, hidden: Boolean) {
    val current = dao.getDrawerAppConfig(packageName) ?: DrawerAppConfigEntity(packageName = packageName)
    dao.upsertDrawerAppConfig(current.copy(isHidden = hidden))
  }

  suspend fun setDrawerAppFolder(packageName: String, folderId: Long?) {
    val current = dao.getDrawerAppConfig(packageName) ?: DrawerAppConfigEntity(packageName = packageName)
    dao.upsertDrawerAppConfig(current.copy(folderId = folderId))
  }

  suspend fun moveDrawerApp(orderedGroupPackages: List<String>, packageName: String, delta: Int) {
    val mutable = orderedGroupPackages.toMutableList()
    val idx = mutable.indexOf(packageName)
    val targetIdx = idx + delta
    if (idx < 0 || targetIdx !in mutable.indices) return
    val moved = mutable.removeAt(idx)
    mutable.add(targetIdx, moved)

    val existingMap = dao.getDrawerAppConfigs().associateBy { it.packageName }
    val updated =
      mutable.mapIndexed { index, pkg ->
        val base = existingMap[pkg] ?: DrawerAppConfigEntity(packageName = pkg)
        base.copy(sortOrder = index)
      }
    dao.upsertDrawerAppConfigs(updated)
  }

  suspend fun recordDrawerAppLaunch(packageName: String, nowMillis: Long = System.currentTimeMillis()) {
    val current = dao.getDrawerAppConfig(packageName) ?: DrawerAppConfigEntity(packageName = packageName)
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

  suspend fun setDeactivationPassword(password: String) =
    prefsRepo.setDeactivationPassword(password)

  suspend fun clearDeactivationPassword() = prefsRepo.clearDeactivationPassword()

  suspend fun verifyDeactivationPassword(candidate: String): Boolean =
    prefsRepo.verifyDeactivationPassword(candidate)
}

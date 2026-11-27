package com.example.data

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

  fun observeSchedules(): Flow<List<ScheduleEntity>> = dao.observeSchedules()

  fun observeLockSession(): Flow<LockSessionEntity?> = dao.observeLockSession()

  fun observeDrawerFolders(): Flow<List<DrawerFolderEntity>> = dao.observeDrawerFolders()

  fun observeDrawerAppConfigs(): Flow<List<DrawerAppConfigEntity>> = dao.observeDrawerAppConfigs()

  suspend fun getLockSession(): LockSessionEntity? = dao.getLockSession()

  suspend fun getEnabledSchedules(): List<ScheduleEntity> = dao.getEnabledSchedules()

  suspend fun getScheduleById(id: Long): ScheduleEntity? = dao.getScheduleById(id)

  suspend fun getAllowedPackages(scope: AllowlistScope): Set<String> =
    dao.getAllowedPackages(scope.storageKey).toSet()

  suspend fun getDrawerFolders(): List<DrawerFolderEntity> = dao.getDrawerFolders()

  suspend fun getDrawerAppConfigs(): List<DrawerAppConfigEntity> = dao.getDrawerAppConfigs()

  suspend fun getPreferences(): VaultLockPreferences = prefsRepo.preferencesFlow.first()

  suspend fun setAppAllowed(packageName: String, scope: AllowlistScope, allowed: Boolean) {
    if (allowed) {
      dao.insertAllowedApp(AllowedAppEntity(packageName = packageName, scope = scope.storageKey))
    } else {
      dao.deleteAllowedApp(packageName = packageName, scope = scope.storageKey)
    }
  }

  suspend fun selectAllApps(packageNames: List<String>, scope: AllowlistScope) {
    if (packageNames.isEmpty()) return
    val now = System.currentTimeMillis()
    val entities =
      packageNames.map { pkg ->
        AllowedAppEntity(packageName = pkg, scope = scope.storageKey, addedAtMillis = now)
      }
    dao.insertAllowedApps(entities)
  }

  suspend fun selectNoApps(scope: AllowlistScope) {
    dao.deleteAllAllowedApps(scope.storageKey)
  }

  suspend fun copyAllowlist(from: AllowlistScope, to: AllowlistScope) {
    val sourcePackages = dao.getAllowedPackages(from.storageKey)
    dao.deleteAllAllowedApps(to.storageKey)
    selectAllApps(sourcePackages, to)
  }

  suspend fun startLockNowSession(durationMinutes: Int, nowMillis: Long = System.currentTimeMillis()): LockSessionEntity {
    val safeMinutes = durationMinutes.coerceIn(1, 24 * 60)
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
  }

  suspend fun setScheduleEnabled(id: Long, enabled: Boolean) {
    dao.setScheduleEnabled(id, enabled)
  }

  suspend fun deactivateAllLocksAndSchedules() {
    dao.clearLockSession()
    dao.disableAllSchedules()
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

  suspend fun setDeactivationPassword(password: String) =
    prefsRepo.setDeactivationPassword(password)

  suspend fun clearDeactivationPassword() = prefsRepo.clearDeactivationPassword()

  suspend fun verifyDeactivationPassword(candidate: String): Boolean =
    prefsRepo.verifyDeactivationPassword(candidate)
}

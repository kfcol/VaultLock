package com.example.domain

import com.example.data.DrawerAppConfigEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.InstalledAppInfo

data class DrawerFolderSection(
  val folder: DrawerFolderEntity,
  val apps: List<InstalledAppInfo>,
)

data class OrganizedDrawerLayout(
  val folders: List<DrawerFolderSection> = emptyList(),
  val rootApps: List<InstalledAppInfo> = emptyList(),
  val hiddenApps: List<InstalledAppInfo> = emptyList(),
)

object DrawerOrganizer {

  fun sortApps(
    apps: List<InstalledAppInfo>,
    configs: Map<String, DrawerAppConfigEntity>,
    sortMode: DrawerSortMode,
  ): List<InstalledAppInfo> {
    if (apps.isEmpty()) return emptyList()
    return when (sortMode) {
      DrawerSortMode.CUSTOM ->
        apps.sortedWith(
          compareBy<InstalledAppInfo>(
            { configs[it.packageName]?.sortOrder ?: Int.MAX_VALUE },
            { it.label.lowercase() },
          )
        )
      DrawerSortMode.ALPHABETICAL -> apps.sortedBy { it.label.lowercase() }
      DrawerSortMode.MOST_USED ->
        apps.sortedWith(
          compareByDescending<InstalledAppInfo> { configs[it.packageName]?.launchCount ?: 0 }
            .thenByDescending { configs[it.packageName]?.lastLaunchedAtMillis ?: 0L }
            .thenBy { it.label.lowercase() }
        )
    }
  }

  fun organize(
    apps: List<InstalledAppInfo>,
    configs: Map<String, DrawerAppConfigEntity>,
    folders: List<DrawerFolderEntity>,
    sortMode: DrawerSortMode,
    includeEmptyFolders: Boolean = false,
  ): OrganizedDrawerLayout {
    val orderedFolders = folders.sortedWith(compareBy({ it.sortOrder }, { it.id }))
    val validFolderIds = orderedFolders.map { it.id }.toSet()

    val hiddenRaw = ArrayList<InstalledAppInfo>()
    val rootRaw = ArrayList<InstalledAppInfo>()
    val folderBuckets = HashMap<Long, MutableList<InstalledAppInfo>>()

    for (app in apps) {
      val cfg = configs[app.packageName]
      if (cfg?.isHidden == true) {
        hiddenRaw.add(app)
      } else {
        val fid = cfg?.folderId
        if (fid != null && validFolderIds.contains(fid)) {
          folderBuckets.getOrPut(fid) { ArrayList() }.add(app)
        } else {
          rootRaw.add(app)
        }
      }
    }

    val folderSections =
      orderedFolders.mapNotNull { folder ->
        val bucket = folderBuckets[folder.id].orEmpty()
        if (!includeEmptyFolders && bucket.isEmpty()) {
          null
        } else {
          DrawerFolderSection(
            folder = folder,
            apps = sortApps(bucket, configs, sortMode),
          )
        }
      }

    return OrganizedDrawerLayout(
      folders = folderSections,
      rootApps = sortApps(rootRaw, configs, sortMode),
      hiddenApps = sortApps(hiddenRaw, configs, sortMode),
    )
  }
}

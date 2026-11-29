package com.example.domain

import com.example.data.DrawerAppConfigEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.InstalledAppInfo
import com.example.data.VaultLockRepository

data class DrawerFolderSection(
  val folder: DrawerFolderEntity,
  val apps: List<InstalledAppInfo>,
)

sealed interface DrawerTopItem {
  val stableKey: String
  val sortOrder: Int
  val displayLabel: String

  data class FolderItem(val section: DrawerFolderSection) : DrawerTopItem {
    override val stableKey: String = "${VaultLockRepository.TOP_KEY_FOLDER_PREFIX}${section.folder.id}"
    override val sortOrder: Int = section.folder.sortOrder
    override val displayLabel: String = section.folder.name
  }

  data class AppItem(
    val app: InstalledAppInfo,
    val config: DrawerAppConfigEntity?,
  ) : DrawerTopItem {
    override val stableKey: String = "${VaultLockRepository.TOP_KEY_APP_PREFIX}${app.packageName}"
    override val sortOrder: Int = config?.sortOrder ?: Int.MAX_VALUE
    override val displayLabel: String = app.label
  }
}

data class OrganizedDrawerLayout(
  val folders: List<DrawerFolderSection> = emptyList(),
  val rootApps: List<InstalledAppInfo> = emptyList(),
  val visibleTopItems: List<DrawerTopItem> = emptyList(),
  val hiddenFolders: List<DrawerFolderSection> = emptyList(),
  val hiddenApps: List<InstalledAppInfo> = emptyList(),
) {
  val hasAnyHiddenContent: Boolean
    get() = hiddenFolders.isNotEmpty() || hiddenApps.isNotEmpty()

  val totalHiddenEntryCount: Int
    get() = hiddenFolders.size + hiddenApps.size
}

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
    val folderById = orderedFolders.associateBy { it.id }

    val hiddenStandaloneRaw = ArrayList<InstalledAppInfo>()
    val rootRaw = ArrayList<InstalledAppInfo>()
    val visibleFolderBuckets = HashMap<Long, MutableList<InstalledAppInfo>>()
    val hiddenFolderBuckets = HashMap<Long, MutableList<InstalledAppInfo>>()

    for (app in apps) {
      val cfg = configs[app.packageName]
      val folder = cfg?.folderId?.let { folderById[it] }
      when {
        folder != null && folder.isHidden -> {
          // Any app inside a hidden folder stays hidden inside that folder
          hiddenFolderBuckets.getOrPut(folder.id) { ArrayList() }.add(app)
        }
        cfg?.isHidden == true -> {
          hiddenStandaloneRaw.add(app)
        }
        folder != null -> {
          visibleFolderBuckets.getOrPut(folder.id) { ArrayList() }.add(app)
        }
        else -> {
          rootRaw.add(app)
        }
      }
    }

    val visibleFolderSections =
      orderedFolders
        .filter { !it.isHidden }
        .mapNotNull { folder ->
          val bucket = visibleFolderBuckets[folder.id].orEmpty()
          if (!includeEmptyFolders && bucket.isEmpty()) {
            null
          } else {
            DrawerFolderSection(
              folder = folder,
              apps = sortApps(bucket, configs, sortMode),
            )
          }
        }

    val hiddenFolderSections =
      orderedFolders
        .filter { it.isHidden }
        .mapNotNull { folder ->
          val bucket = hiddenFolderBuckets[folder.id].orEmpty()
          if (!includeEmptyFolders && bucket.isEmpty()) {
            null
          } else {
            DrawerFolderSection(
              folder = folder,
              apps = sortApps(bucket, configs, sortMode),
            )
          }
        }

    val sortedRootApps = sortApps(rootRaw, configs, sortMode)

    val combinedTopItems: List<DrawerTopItem> =
      buildList {
        visibleFolderSections.forEach { add(DrawerTopItem.FolderItem(it)) }
        sortedRootApps.forEach { add(DrawerTopItem.AppItem(it, configs[it.packageName])) }
      }.let { items ->
        when (sortMode) {
          DrawerSortMode.CUSTOM ->
            items.sortedWith(
              compareBy<DrawerTopItem>(
                { it.sortOrder },
                { if (it is DrawerTopItem.FolderItem) 0 else 1 },
                { it.displayLabel.lowercase() },
              )
            )
          DrawerSortMode.ALPHABETICAL ->
            items.sortedBy { it.displayLabel.lowercase() }
          DrawerSortMode.MOST_USED ->
            items.sortedWith(
              compareByDescending<DrawerTopItem> { item ->
                when (item) {
                  is DrawerTopItem.FolderItem ->
                    item.section.apps.sumOf { configs[it.packageName]?.launchCount ?: 0 }
                  is DrawerTopItem.AppItem -> item.config?.launchCount ?: 0
                }
              }.thenByDescending { item ->
                when (item) {
                  is DrawerTopItem.FolderItem ->
                    item.section.apps.maxOfOrNull { configs[it.packageName]?.lastLaunchedAtMillis ?: 0L } ?: 0L
                  is DrawerTopItem.AppItem -> item.config?.lastLaunchedAtMillis ?: 0L
                }
              }.thenBy { it.displayLabel.lowercase() }
            )
        }
      }

    return OrganizedDrawerLayout(
      folders = visibleFolderSections,
      rootApps = sortedRootApps,
      visibleTopItems = combinedTopItems,
      hiddenFolders = hiddenFolderSections,
      hiddenApps = sortApps(hiddenStandaloneRaw, configs, sortMode),
    )
  }
}

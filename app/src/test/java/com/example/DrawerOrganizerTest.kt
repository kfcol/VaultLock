package com.example

import com.example.data.DrawerAppConfigEntity
import com.example.data.DrawerFolderEntity
import com.example.data.DrawerSortMode
import com.example.data.InstalledAppInfo
import com.example.domain.DrawerOrganizer
import com.example.domain.DrawerTopItem
import com.example.ui.components.AppListSortMode
import com.example.ui.components.sortAppsForListEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerOrganizerTest {

  private val sampleApps =
    listOf(
      InstalledAppInfo(packageName = "com.alpha", label = "Alpha", isSystemApp = false),
      InstalledAppInfo(packageName = "com.bravo", label = "Bravo", isSystemApp = false),
      InstalledAppInfo(packageName = "com.charlie", label = "Charlie", isSystemApp = false),
      InstalledAppInfo(packageName = "com.delta", label = "Delta", isSystemApp = false),
    )

  @Test
  fun `custom sort orders configured packages first then alphabetical`() {
    val configs =
      mapOf(
        "com.delta" to DrawerAppConfigEntity(packageName = "com.delta", sortOrder = 0),
        "com.bravo" to DrawerAppConfigEntity(packageName = "com.bravo", sortOrder = 1),
      )

    val layout =
      DrawerOrganizer.organize(
        apps = sampleApps,
        configs = configs,
        folders = emptyList(),
        sortMode = DrawerSortMode.CUSTOM,
      )

    assertEquals(
      listOf("com.delta", "com.bravo", "com.alpha", "com.charlie"),
      layout.rootApps.map { it.packageName },
    )
  }

  @Test
  fun `most used sort orders by launchCount descending then recency then label`() {
    val configs =
      mapOf(
        "com.alpha" to
          DrawerAppConfigEntity(packageName = "com.alpha", launchCount = 2, lastLaunchedAtMillis = 100L),
        "com.charlie" to
          DrawerAppConfigEntity(packageName = "com.charlie", launchCount = 5, lastLaunchedAtMillis = 200L),
        "com.delta" to
          DrawerAppConfigEntity(packageName = "com.delta", launchCount = 2, lastLaunchedAtMillis = 300L),
      )

    val layout =
      DrawerOrganizer.organize(
        apps = sampleApps,
        configs = configs,
        folders = emptyList(),
        sortMode = DrawerSortMode.MOST_USED,
      )

    assertEquals(
      listOf("com.charlie", "com.delta", "com.alpha", "com.bravo"),
      layout.rootApps.map { it.packageName },
    )
  }

  @Test
  fun `alphabetical sort ignores custom sortOrder and launch counts`() {
    val configs =
      mapOf(
        "com.delta" to DrawerAppConfigEntity(packageName = "com.delta", sortOrder = 0, launchCount = 99),
      )

    val layout =
      DrawerOrganizer.organize(
        apps = sampleApps,
        configs = configs,
        folders = emptyList(),
        sortMode = DrawerSortMode.ALPHABETICAL,
      )

    assertEquals(
      listOf("com.alpha", "com.bravo", "com.charlie", "com.delta"),
      layout.rootApps.map { it.packageName },
    )
  }

  @Test
  fun `folders group assigned apps and hidden apps are separated even if inside a folder`() {
    val folders =
      listOf(
        DrawerFolderEntity(id = 1L, name = "Work", sortOrder = 1),
        DrawerFolderEntity(id = 2L, name = "Empty", sortOrder = 0),
      )
    val configs =
      mapOf(
        "com.alpha" to DrawerAppConfigEntity(packageName = "com.alpha", folderId = 1L),
        "com.bravo" to DrawerAppConfigEntity(packageName = "com.bravo", folderId = 1L, isHidden = true),
        "com.charlie" to DrawerAppConfigEntity(packageName = "com.charlie", folderId = 999L),
      )

    val drawerLayout =
      DrawerOrganizer.organize(
        apps = sampleApps,
        configs = configs,
        folders = folders,
        sortMode = DrawerSortMode.ALPHABETICAL,
        includeEmptyFolders = false,
      )

    assertEquals(listOf(1L), drawerLayout.folders.map { it.folder.id })
    assertEquals(listOf("com.alpha"), drawerLayout.folders.first().apps.map { it.packageName })
    assertEquals(listOf("com.charlie", "com.delta"), drawerLayout.rootApps.map { it.packageName })
    assertEquals(listOf("com.bravo"), drawerLayout.hiddenApps.map { it.packageName })

    val organizerLayout =
      DrawerOrganizer.organize(
        apps = sampleApps,
        configs = configs,
        folders = folders,
        sortMode = DrawerSortMode.ALPHABETICAL,
        includeEmptyFolders = true,
      )
    assertEquals(listOf(2L, 1L), organizerLayout.folders.map { it.folder.id })
    assertTrue(organizerLayout.folders.first().apps.isEmpty())
  }

  @Test
  fun `hidden folders hide all apps inside them and stay separated into hiddenFolders`() {
    val folders =
      listOf(
        DrawerFolderEntity(id = 10L, name = "Secret Tools", sortOrder = 0, isHidden = true),
        DrawerFolderEntity(id = 20L, name = "Visible Tools", sortOrder = 1, isHidden = false),
      )
    val configs =
      mapOf(
        "com.alpha" to DrawerAppConfigEntity(packageName = "com.alpha", folderId = 10L, isHidden = false),
        "com.bravo" to DrawerAppConfigEntity(packageName = "com.bravo", folderId = 10L, isHidden = false),
        "com.charlie" to DrawerAppConfigEntity(packageName = "com.charlie", folderId = 20L, isHidden = false),
      )

    val layout =
      DrawerOrganizer.organize(
        apps = sampleApps,
        configs = configs,
        folders = folders,
        sortMode = DrawerSortMode.ALPHABETICAL,
        includeEmptyFolders = false,
      )

    assertEquals(listOf(20L), layout.folders.map { it.folder.id })
    assertEquals(listOf("com.delta"), layout.rootApps.map { it.packageName })
    assertEquals(listOf(10L), layout.hiddenFolders.map { it.folder.id })
    assertEquals(
      listOf("com.alpha", "com.bravo"),
      layout.hiddenFolders.first().apps.map { it.packageName },
    )
    assertTrue(layout.hiddenApps.isEmpty())
    assertTrue(layout.visibleTopItems.none { it is DrawerTopItem.FolderItem && it.section.folder.id == 10L })
  }

  @Test
  fun `custom sort mixes folders below and between root apps via unified visibleTopItems`() {
    val folders =
      listOf(
        DrawerFolderEntity(id = 1L, name = "Work", sortOrder = 1),
        DrawerFolderEntity(id = 2L, name = "Travel", sortOrder = 3),
      )
    val configs =
      mapOf(
        "com.alpha" to DrawerAppConfigEntity(packageName = "com.alpha", folderId = 1L),
        "com.bravo" to DrawerAppConfigEntity(packageName = "com.bravo", folderId = 2L),
        "com.charlie" to DrawerAppConfigEntity(packageName = "com.charlie", folderId = null, sortOrder = 0),
        "com.delta" to DrawerAppConfigEntity(packageName = "com.delta", folderId = null, sortOrder = 2),
      )

    val layout =
      DrawerOrganizer.organize(
        apps = sampleApps,
        configs = configs,
        folders = folders,
        sortMode = DrawerSortMode.CUSTOM,
        includeEmptyFolders = false,
      )

    assertEquals(
      listOf("A_com.charlie", "F_1", "A_com.delta", "F_2"),
      layout.visibleTopItems.map { it.stableKey },
    )
  }

  @Test
  fun `list editor sort toggles cleanly between alphabetical and most used`() {
    val shuffled = sampleApps.reversed()
    val alpha = sortAppsForListEditor(shuffled, AppListSortMode.ALPHABETICAL)
    assertEquals(
      listOf("com.alpha", "com.bravo", "com.charlie", "com.delta"),
      alpha.map { it.packageName },
    )

    val usageMillis = mapOf("com.delta" to 3_600_000L, "com.bravo" to 600_000L)
    val configs =
      mapOf("com.charlie" to DrawerAppConfigEntity(packageName = "com.charlie", launchCount = 4))
    val mostUsed =
      sortAppsForListEditor(
        apps = shuffled,
        sortMode = AppListSortMode.MOST_USED,
        usageMillisByPackage = usageMillis,
        drawerAppConfigs = configs,
      )
    assertEquals(
      listOf("com.delta", "com.bravo", "com.charlie", "com.alpha"),
      mostUsed.map { it.packageName },
    )
  }
}

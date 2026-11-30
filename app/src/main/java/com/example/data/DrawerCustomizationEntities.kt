package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DrawerSortMode(val storageKey: String, val displayLabel: String) {
  CUSTOM("CUSTOM", "Custom Order"),
  MOST_USED("MOST_USED", "Most Used"),
  ALPHABETICAL("ALPHABETICAL", "A–Z");

  companion object {
    fun fromStorageKey(key: String?): DrawerSortMode =
      entries.firstOrNull { it.storageKey == key } ?: CUSTOM
  }
}

@Entity(tableName = "drawer_folders")
data class DrawerFolderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val appListId: Long = 0L,
  val name: String,
  val sortOrder: Int = 0,
  val isHidden: Boolean = false,
)

@Entity(tableName = "drawer_app_configs", primaryKeys = ["appListId", "packageName"])
data class DrawerAppConfigEntity(
  val appListId: Long = 0L,
  val packageName: String,
  val sortOrder: Int = Int.MAX_VALUE,
  val folderId: Long? = null,
  val isHidden: Boolean = false,
  val launchCount: Int = 0,
  val lastLaunchedAtMillis: Long = 0L,
)

package com.example.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.R
import com.example.VaultLockApp
import com.example.domain.LockEvaluator
import com.example.domain.PermissionStatusHelper
import com.example.domain.formatRemainingMillis
import com.example.domain.resolveIs24Hour
import com.example.ui.drawer.AllowedLauncherActivity
import com.example.ui.widget.QuickLockMenuActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class VaultLockTileService : TileService() {

  private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onStartListening() {
    super.onStartListening()
    refreshTileState()
  }

  override fun onTileAdded() {
    super.onTileAdded()
    refreshTileState()
  }

  override fun onClick() {
    super.onClick()
    tileScope.launch {
      val app = application as VaultLockApp
      val status = PermissionStatusHelper.inspect(this@VaultLockTileService)
      val now = System.currentTimeMillis()
      val session = app.repository.getLockSession()
      val schedules = app.repository.getEnabledSchedules()
      val appLists = app.repository.getAppLists()
      val prefs = app.repository.getPreferences()
      val activeState =
        LockEvaluator.evaluateActiveLock(
          lockSession = session,
          schedules = schedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = appLists,
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        )

      val targetIntent =
        when {
          activeState.isAnyLockActive -> Intent(this@VaultLockTileService, AllowedLauncherActivity::class.java)
          !status.canEnforceLock -> Intent(this@VaultLockTileService, MainActivity::class.java)
          else -> Intent(this@VaultLockTileService, QuickLockMenuActivity::class.java)
        }.apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

      launchActivityCompat(targetIntent)
    }
  }

  override fun onDestroy() {
    tileScope.cancel()
    super.onDestroy()
  }

  private fun refreshTileState() {
    tileScope.launch {
      val app = application as VaultLockApp
      val status = PermissionStatusHelper.inspect(this@VaultLockTileService)
      val now = System.currentTimeMillis()
      val session = app.repository.getLockSession()
      val schedules = app.repository.getEnabledSchedules()
      val appLists = app.repository.getAppLists()
      val prefs = app.repository.getPreferences()
      val activeState =
        LockEvaluator.evaluateActiveLock(
          lockSession = session,
          schedules = schedules,
          nowMillis = now,
          separateAllowlists = prefs.separateAllowlists,
          lockNowFilterMode = prefs.lockNowFilterMode,
          appLists = appLists,
          lockNowSelectedListId = prefs.lockNowAppListId,
          defaultAppListId = prefs.defaultAppListId,
          allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        )

      val tile = qsTile ?: return@launch
      tile.icon = Icon.createWithResource(this@VaultLockTileService, R.drawable.ic_tile_lock)
      when {
        activeState.isLockNowActive -> {
          val rem = (activeState.lockNowEndTimeMillis - now).coerceAtLeast(0L)
          tile.state = Tile.STATE_ACTIVE
          tile.label = "Allagí Locked"
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = "${formatRemainingMillis(rem)} left"
          }
        }
        activeState.activeSchedule != null -> {
          val sched = activeState.activeSchedule
          tile.state = Tile.STATE_ACTIVE
          tile.label = sched.label.ifBlank { "Scheduled Lock" }
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle =
              LockEvaluator.formatScheduleActiveUntilLabel(
                schedule = sched,
                nowMillis = now,
                allowExtendedLockDuration = prefs.allowExtendedLockDuration,
                is24Hour = resolveIs24Hour(this@VaultLockTileService, prefs.timeFormatPreference),
              )
          }
        }
        !status.canEnforceLock -> {
          tile.state = Tile.STATE_INACTIVE
          tile.label = "Allagí Setup"
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = "Setup required"
          }
        }
        else -> {
          tile.state = Tile.STATE_INACTIVE
          tile.label = "Allagí Lock"
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = "Tap to set time"
          }
        }
      }
      tile.updateTile()
    }
  }

  private fun launchActivityCompat(intent: Intent) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      val pending =
        PendingIntent.getActivity(
          this,
          9001,
          intent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      startActivityAndCollapse(pending)
    } else {
      @Suppress("DEPRECATION")
      startActivityAndCollapse(intent)
    }
  }
}

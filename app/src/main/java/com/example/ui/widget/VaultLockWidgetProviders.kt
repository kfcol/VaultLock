package com.example.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import com.example.R
import com.example.VaultLockApp
import com.example.domain.ActiveLockState
import com.example.domain.LockEvaluator
import com.example.domain.formatDurationCompact
import com.example.domain.formatDurationHuman
import com.example.domain.formatRemainingMillis
import com.example.domain.resolveIs24Hour
import com.example.receiver.WidgetLockReceiver
import com.example.service.VaultLockTileService
import com.example.ui.drawer.AllowedLauncherActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object VaultLockWidgetUpdater {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun refreshAllAsync(context: Context) {
    val appContext = context.applicationContext
    scope.launch { refreshAllNow(appContext) }
  }

  suspend fun refreshAllNow(context: Context) {
    val appContext = context.applicationContext
    val app = appContext as? VaultLockApp ?: return
    val repo = app.repository
    val now = System.currentTimeMillis()
    val session = repo.getLockSession()
    val schedules = repo.getEnabledSchedules()
    val appLists = repo.getAppLists()
    val prefs = repo.getPreferences()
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

    val manager = AppWidgetManager.getInstance(appContext)
    val compactIds =
      manager.getAppWidgetIds(ComponentName(appContext, CompactLockWidgetProvider::class.java))
    for (widgetId in compactIds) {
      updateCompactWidget(
        context = appContext,
        manager = manager,
        appWidgetId = widgetId,
        activeState = activeState,
        nowMillis = now,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
      )
    }

    val wideIds =
      manager.getAppWidgetIds(ComponentName(appContext, WideLockWidgetProvider::class.java))
    val is24Hour = resolveIs24Hour(appContext, prefs.timeFormatPreference)
    for (widgetId in wideIds) {
      updateWideWidget(
        context = appContext,
        manager = manager,
        appWidgetId = widgetId,
        activeState = activeState,
        nowMillis = now,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        is24Hour = is24Hour,
      )
    }

    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        TileService.requestListeningState(
          appContext,
          ComponentName(appContext, VaultLockTileService::class.java),
        )
      }
    }
  }

  private fun updateCompactWidget(
    context: Context,
    manager: AppWidgetManager,
    appWidgetId: Int,
    activeState: ActiveLockState,
    nowMillis: Long,
    allowExtendedLockDuration: Boolean,
  ) {
    val views = RemoteViews(context.packageName, R.layout.widget_compact_lock)
    val config = WidgetConfigStore.getConfig(context, appWidgetId)
    val effectiveDuration =
      WidgetConfigStore.resolveEffectiveDurationMinutes(
        configuredMinutes = config.durationMinutes,
        allowExtendedDuration = allowExtendedLockDuration,
      )

    if (activeState.isAnyLockActive) {
      val rem = (activeState.lockNowEndTimeMillis - nowMillis).coerceAtLeast(0L)
      views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_active)
      views.setTextViewText(
        R.id.widget_label,
        if (activeState.isLockNowActive) formatRemainingMillis(rem) else "Active",
      )
      views.setOnClickPendingIntent(
        R.id.widget_root,
        buildDrawerPendingIntent(context, requestCode = 50_000 + appWidgetId),
      )
    } else {
      views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_idle)
      when (config.tapMode) {
        WidgetTapMode.OPEN_MENU -> {
          views.setTextViewText(R.id.widget_label, "Menu")
          views.setOnClickPendingIntent(
            R.id.widget_root,
            buildMenuPendingIntent(context, appWidgetId),
          )
        }
        WidgetTapMode.INSTANT_LOCK -> {
          views.setTextViewText(
            R.id.widget_label,
            formatDurationCompact(effectiveDuration),
          )
          views.setOnClickPendingIntent(
            R.id.widget_root,
            buildInstantLockPendingIntent(context, appWidgetId, effectiveDuration),
          )
        }
      }
    }

    manager.updateAppWidget(appWidgetId, views)
  }

  private fun updateWideWidget(
    context: Context,
    manager: AppWidgetManager,
    appWidgetId: Int,
    activeState: ActiveLockState,
    nowMillis: Long,
    allowExtendedLockDuration: Boolean,
    is24Hour: Boolean,
  ) {
    val views = RemoteViews(context.packageName, R.layout.widget_wide_lock)
    val config = WidgetConfigStore.getConfig(context, appWidgetId)
    val effectiveDuration =
      WidgetConfigStore.resolveEffectiveDurationMinutes(
        configuredMinutes = config.durationMinutes,
        allowExtendedDuration = allowExtendedLockDuration,
      )

    if (activeState.isAnyLockActive) {
      views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_active)
      views.setInt(R.id.widget_action_pill, "setBackgroundResource", R.drawable.widget_pill_active)
      views.setTextViewText(R.id.widget_action_pill, "Drawer")
      if (activeState.isLockNowActive) {
        val rem = (activeState.lockNowEndTimeMillis - nowMillis).coerceAtLeast(0L)
        views.setTextViewText(R.id.widget_title, "Allagí Locked")
        views.setTextViewText(R.id.widget_subtitle, "${formatRemainingMillis(rem)} left • Allowed Apps")
      } else {
        val sched = activeState.activeSchedule
        views.setTextViewText(
          R.id.widget_title,
          sched?.label?.ifBlank { "Scheduled Lock" } ?: "Scheduled Lock",
        )
        views.setTextViewText(
          R.id.widget_subtitle,
          if (sched != null) {
            val untilText =
              LockEvaluator.formatScheduleActiveUntilLabel(
                schedule = sched,
                nowMillis = nowMillis,
                allowExtendedLockDuration = allowExtendedLockDuration,
                is24Hour = is24Hour,
              )
            "$untilText • Allowed Apps"
          } else {
            "Tap for Allowed Apps"
          },
        )
      }
      views.setOnClickPendingIntent(
        R.id.widget_root,
        buildDrawerPendingIntent(context, requestCode = 60_000 + appWidgetId),
      )
    } else {
      views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_idle)
      views.setInt(R.id.widget_action_pill, "setBackgroundResource", R.drawable.widget_pill_primary)
      when (config.tapMode) {
        WidgetTapMode.OPEN_MENU -> {
          views.setTextViewText(R.id.widget_title, "Allagí Quick Lock")
          views.setTextViewText(R.id.widget_subtitle, "Tap to choose lock time")
          views.setTextViewText(R.id.widget_action_pill, "Menu")
          views.setOnClickPendingIntent(
            R.id.widget_root,
            buildMenuPendingIntent(context, appWidgetId),
          )
        }
        WidgetTapMode.INSTANT_LOCK -> {
          views.setTextViewText(
            R.id.widget_title,
            "Lock ${formatDurationHuman(effectiveDuration)}",
          )
          views.setTextViewText(R.id.widget_subtitle, "One-tap screen focus lock")
          views.setTextViewText(R.id.widget_action_pill, "Lock")
          views.setOnClickPendingIntent(
            R.id.widget_root,
            buildInstantLockPendingIntent(context, appWidgetId, effectiveDuration),
          )
        }
      }
    }

    manager.updateAppWidget(appWidgetId, views)
  }

  private fun buildDrawerPendingIntent(context: Context, requestCode: Int): PendingIntent {
    val intent =
      Intent(context, AllowedLauncherActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
    return PendingIntent.getActivity(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun buildMenuPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
    val intent =
      Intent(context, QuickLockMenuActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
      }
    return PendingIntent.getActivity(
      context,
      70_000 + appWidgetId,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun buildInstantLockPendingIntent(
    context: Context,
    appWidgetId: Int,
    durationMinutes: Int,
  ): PendingIntent {
    val intent =
      Intent(context, WidgetLockReceiver::class.java).apply {
        action = WidgetLockReceiver.ACTION_INSTANT_LOCK
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        putExtra(WidgetLockReceiver.EXTRA_DURATION_MINUTES, durationMinutes)
      }
    return PendingIntent.getBroadcast(
      context,
      80_000 + appWidgetId,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}

abstract class BaseVaultLockWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    VaultLockWidgetUpdater.refreshAllAsync(context)
  }

  override fun onDeleted(context: Context, appWidgetIds: IntArray) {
    WidgetConfigStore.deleteConfigs(context, appWidgetIds)
  }
}

class CompactLockWidgetProvider : BaseVaultLockWidgetProvider()

class WideLockWidgetProvider : BaseVaultLockWidgetProvider()

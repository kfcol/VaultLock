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
import com.example.MainActivity
import com.example.R
import com.example.VaultLockApp
import com.example.domain.ActiveLockState
import com.example.domain.DEFAULT_LOCK_DURATION_PRESETS
import com.example.domain.FocusStatsCalculator
import com.example.domain.FocusStatsSummary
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
    val dayStats = repo.getLockDayStats()
    val statsSummary = FocusStatsCalculator.computeSummary(dayStats, schedules, nowMillis = now)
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
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )

    val manager = AppWidgetManager.getInstance(appContext)
    val is24Hour = resolveIs24Hour(appContext, prefs.timeFormatPreference)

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
    for (widgetId in wideIds) {
      updateWideWidget(
        context = appContext,
        manager = manager,
        appWidgetId = widgetId,
        activeState = activeState,
        nowMillis = now,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        is24Hour = is24Hour,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
    }

    val statusIds =
      manager.getAppWidgetIds(ComponentName(appContext, StatusLockWidgetProvider::class.java))
    for (widgetId in statusIds) {
      updateStatusWidget(
        context = appContext,
        manager = manager,
        appWidgetId = widgetId,
        activeState = activeState,
        nowMillis = now,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
        is24Hour = is24Hour,
        vacationPauseUntilMillis = prefs.vacationPauseUntilMillis,
      )
    }

    val presetIds =
      manager.getAppWidgetIds(ComponentName(appContext, PresetsLockWidgetProvider::class.java))
    val presets = prefs.customDurationPresets.ifEmpty { DEFAULT_LOCK_DURATION_PRESETS }
    for (widgetId in presetIds) {
      updatePresetsWidget(
        context = appContext,
        manager = manager,
        appWidgetId = widgetId,
        presets = presets,
        allowExtendedLockDuration = prefs.allowExtendedLockDuration,
      )
    }

    val streakIds =
      manager.getAppWidgetIds(ComponentName(appContext, StreakLockWidgetProvider::class.java))
    for (widgetId in streakIds) {
      updateStreakWidget(
        context = appContext,
        manager = manager,
        appWidgetId = widgetId,
        summary = statsSummary,
        nowMillis = now,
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
    vacationPauseUntilMillis: Long,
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
                vacationPauseUntilMillis = vacationPauseUntilMillis,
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

  private fun updateStatusWidget(
    context: Context,
    manager: AppWidgetManager,
    appWidgetId: Int,
    activeState: ActiveLockState,
    nowMillis: Long,
    allowExtendedLockDuration: Boolean,
    is24Hour: Boolean,
    vacationPauseUntilMillis: Long,
  ) {
    val views = RemoteViews(context.packageName, R.layout.widget_status_lock)
    if (activeState.isAnyLockActive) {
      views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_active)
      views.setInt(R.id.widget_action_pill, "setBackgroundResource", R.drawable.widget_pill_active)
      views.setTextViewText(R.id.widget_status_badge, if (activeState.isStrictNoCancel) "STRICT LOCK" else "ACTIVE LOCK")
      if (activeState.isLockNowActive) {
        val rem = (activeState.lockNowEndTimeMillis - nowMillis).coerceAtLeast(0L)
        views.setTextViewText(R.id.widget_title, "${formatRemainingMillis(rem)} remaining")
        views.setTextViewText(
          R.id.widget_subtitle,
          activeState.activeListName?.let { "Profile: $it" } ?: "Lock Now Session",
        )
      } else {
        val sched = activeState.activeSchedule
        views.setTextViewText(R.id.widget_title, sched?.label?.ifBlank { "Scheduled Lock" } ?: "Scheduled Lock")
        views.setTextViewText(
          R.id.widget_subtitle,
          if (sched != null) {
            LockEvaluator.formatScheduleActiveUntilLabel(
              schedule = sched,
              nowMillis = nowMillis,
              allowExtendedLockDuration = allowExtendedLockDuration,
              is24Hour = is24Hour,
              vacationPauseUntilMillis = vacationPauseUntilMillis,
            )
          } else {
            "Schedule window active"
          },
        )
      }
      views.setTextViewText(R.id.widget_action_pill, "Open Drawer")
      views.setOnClickPendingIntent(
        R.id.widget_root,
        buildDrawerPendingIntent(context, requestCode = 90_000 + appWidgetId),
      )
    } else {
      views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_idle)
      views.setInt(R.id.widget_action_pill, "setBackgroundResource", R.drawable.widget_pill_primary)
      views.setTextViewText(
        R.id.widget_status_badge,
        if (vacationPauseUntilMillis > nowMillis) "VACATION PAUSE" else "READY",
      )
      views.setTextViewText(R.id.widget_title, "Allagí Unlocked")
      views.setTextViewText(R.id.widget_subtitle, "Tap to start a quick lock")
      views.setTextViewText(R.id.widget_action_pill, "Quick Lock")
      views.setOnClickPendingIntent(
        R.id.widget_root,
        buildMenuPendingIntent(context, appWidgetId),
      )
    }
    manager.updateAppWidget(appWidgetId, views)
  }

  private fun updatePresetsWidget(
    context: Context,
    manager: AppWidgetManager,
    appWidgetId: Int,
    presets: List<Int>,
    allowExtendedLockDuration: Boolean,
  ) {
    val views = RemoteViews(context.packageName, R.layout.widget_presets_lock)
    val slotIds = listOf(R.id.widget_preset_1, R.id.widget_preset_2, R.id.widget_preset_3)
    val fallback = listOf(15, 30, 60)
    slotIds.forEachIndexed { idx, viewId ->
      val raw = presets.getOrElse(idx) { fallback[idx] }
      val dur =
        WidgetConfigStore.resolveEffectiveDurationMinutes(
          configuredMinutes = raw,
          allowExtendedDuration = allowExtendedLockDuration,
        )
      views.setTextViewText(viewId, formatDurationCompact(dur))
      views.setOnClickPendingIntent(
        viewId,
        buildInstantLockPendingIntent(context, 100_000 + appWidgetId * 10 + idx, dur),
      )
    }
    views.setOnClickPendingIntent(
      R.id.widget_preset_menu,
      buildMenuPendingIntent(context, appWidgetId),
    )
    manager.updateAppWidget(appWidgetId, views)
  }

  private fun updateStreakWidget(
    context: Context,
    manager: AppWidgetManager,
    appWidgetId: Int,
    summary: FocusStatsSummary,
    nowMillis: Long,
  ) {
    val views = RemoteViews(context.packageName, R.layout.widget_streak_lock)
    val todayKey = FocusStatsCalculator.dayKeyForMillis(nowMillis)
    val todayBar = summary.recentBars.firstOrNull { it.dayKey == todayKey }
    val todayMins = (todayBar?.lockedMinutes ?: 0f).toInt().coerceAtLeast(0)
    val streak = summary.currentStreakDays
    views.setTextViewText(
      R.id.widget_streak_value,
      if (streak == 1) "1 day" else "$streak days",
    )
    views.setTextViewText(
      R.id.widget_streak_today,
      "${formatDurationCompact(todayMins)} locked today • Best ${summary.bestStreakDays}d",
    )
    val openStatsIntent =
      PendingIntent.getActivity(
        context,
        110_000 + appWidgetId,
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
          putExtra("extra_shortcut_action", "open_stats")
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    views.setOnClickPendingIntent(R.id.widget_root, openStatsIntent)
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
    requestSeed: Int,
    durationMinutes: Int,
  ): PendingIntent {
    val intent =
      Intent(context, WidgetLockReceiver::class.java).apply {
        action = WidgetLockReceiver.ACTION_INSTANT_LOCK
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, requestSeed)
        putExtra(WidgetLockReceiver.EXTRA_DURATION_MINUTES, durationMinutes)
      }
    return PendingIntent.getBroadcast(
      context,
      80_000 + requestSeed,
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

class StatusLockWidgetProvider : BaseVaultLockWidgetProvider()

class PresetsLockWidgetProvider : BaseVaultLockWidgetProvider()

class StreakLockWidgetProvider : BaseVaultLockWidgetProvider()

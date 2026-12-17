package com.saif.alarmtimer.widget

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.MainActivity
import com.saif.alarmtimer.R
import com.saif.alarmtimer.timer.TimerService
import com.saif.alarmtimer.util.Notifications
import com.saif.alarmtimer.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TimerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { id ->
                    runCatching { buildViews(context, id) }.getOrNull()?.let { views ->
                        appWidgetManager.updateAppWidget(id, views)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)

        when (intent.action) {
            ACTION_TIMER_TOGGLE -> {
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    toggleTimer(context, widgetId)
                } else {
                    updateAll(context)
                }
            }
            ACTION_TIMER_RESET -> {
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    resetTimer(context, widgetId)
                } else {
                    updateAll(context)
                }
            }
            ACTION_TIMER_PRESET -> {
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 5)
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    setTimerPreset(context, widgetId, minutes)
                } else {
                    updateAll(context)
                }
            }
            ACTION_TIMER_FINISH -> {
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    finishTimer(context, widgetId)
                } else {
                    updateAll(context)
                }
            }
        }
    }

    @SuppressLint("ScheduleExactAlarm")
    private fun toggleTimer(context: Context, widgetId: Int) {
        val state = TimerWidgetStore.getState(context, widgetId)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        if (state.isRunning) {
            // Pause timer
            val remaining = (state.endTimeRealtime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            cancelFinishAlarm(context, widgetId, alarmManager)
            TimerWidgetStore.saveState(context, widgetId, state.durationMs, remaining, false, 0L)
        } else {
            // Start timer
            val remaining = if (state.remainingMs <= 0L) state.durationMs else state.remainingMs
            val nowRealtime = SystemClock.elapsedRealtime()
            val endTimeRealtime = nowRealtime + remaining
            TimerWidgetStore.saveState(context, widgetId, state.durationMs, remaining, true, endTimeRealtime)

            // Schedule finish alarm
            val finishIntent = Intent(context, TimerWidgetProvider::class.java).apply {
                action = ACTION_TIMER_FINISH
                putExtra(EXTRA_WIDGET_ID, widgetId)
            }
            val pIntent = PendingIntent.getBroadcast(
                context,
                FINISH_REQUEST_BASE + widgetId,
                finishIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerWallTime = System.currentTimeMillis() + remaining
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerWallTime, pIntent)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerWallTime, pIntent)
            }
        }

        updateWidget(context, widgetId)
    }

    private fun resetTimer(context: Context, widgetId: Int) {
        val state = TimerWidgetStore.getState(context, widgetId)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelFinishAlarm(context, widgetId, alarmManager)
        TimerWidgetStore.saveState(context, widgetId, state.durationMs, state.durationMs, false, 0L)
        updateWidget(context, widgetId)
    }

    private fun setTimerPreset(context: Context, widgetId: Int, minutes: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelFinishAlarm(context, widgetId, alarmManager)
        val newDuration = minutes * 60 * 1000L
        TimerWidgetStore.saveState(context, widgetId, newDuration, newDuration, false, 0L)
        updateWidget(context, widgetId)
    }

    private fun finishTimer(context: Context, widgetId: Int) {
        val state = TimerWidgetStore.getState(context, widgetId)
        TimerWidgetStore.saveState(context, widgetId, state.durationMs, 0L, false, 0L)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? AlarmApp
                val alertEnabled = app?.let {
                    runCatching { it.repository.current().settings.timerAlert.manualTimerAlertEnabled }.getOrDefault(true)
                } ?: true
                if (alertEnabled) {
                    TimerService.startAlert(context, context.getString(R.string.timer_notification_title))
                } else {
                    Notifications.postTimerFinished(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
        updateWidget(context, widgetId)
    }

    private fun cancelFinishAlarm(context: Context, widgetId: Int, alarmManager: AlarmManager) {
        val finishIntent = Intent(context, TimerWidgetProvider::class.java).apply {
            action = ACTION_TIMER_FINISH
            putExtra(EXTRA_WIDGET_ID, widgetId)
        }
        val pIntent = PendingIntent.getBroadcast(
            context,
            FINISH_REQUEST_BASE + widgetId,
            finishIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pIntent != null) {
            alarmManager.cancel(pIntent)
            pIntent.cancel()
        }
    }

    companion object {
        const val ACTION_TIMER_TOGGLE = "com.saif.alarmtimer.widget.ACTION_TIMER_TOGGLE"
        const val ACTION_TIMER_RESET = "com.saif.alarmtimer.widget.ACTION_TIMER_RESET"
        const val ACTION_TIMER_PRESET = "com.saif.alarmtimer.widget.ACTION_TIMER_PRESET"
        const val ACTION_TIMER_FINISH = "com.saif.alarmtimer.widget.ACTION_TIMER_FINISH"

        const val EXTRA_WIDGET_ID = "extra_widget_id"
        const val EXTRA_MINUTES = "extra_minutes"
        private const val FINISH_REQUEST_BASE = 50_000

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TimerWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val intent = Intent(context, TimerWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }

        fun updateWidget(context: Context, widgetId: Int) {
            val manager = AppWidgetManager.getInstance(context)
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { buildViews(context, widgetId) }.getOrNull()?.let { views ->
                    manager.updateAppWidget(widgetId, views)
                }
            }
        }

        private fun buildViews(context: Context, widgetId: Int): RemoteViews {
            val config = WidgetConfigStore.load(context, widgetId, WidgetType.TIMER)
            val views = RemoteViews(context.packageName, R.layout.widget_timer)

            val (widthDp, heightDp) = WidgetBitmapUtils.getWidgetDimensionsDp(context, widgetId)
            val density = context.resources.displayMetrics.density
            val widthPx = (widthDp * density).toInt().coerceAtLeast(100)
            val heightPx = (heightDp * density).toInt().coerceAtLeast(60)

            // Dynamic rounded background matching exact widget bounds
            val bgBitmap = WidgetBitmapUtils.createRoundedBackground(
                widthPx = widthPx,
                heightPx = heightPx,
                color = config.backgroundColor.toInt(),
                alpha = config.backgroundAlpha,
                cornerRadiusPx = config.cornerRadiusDp * density,
                strokeColor = 0x33FFFFFF,
                strokeWidthPx = 1f * density
            )
            views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

            val scaleFactor = (minOf(widthDp / 180f, heightDp / 110f)).coerceIn(0.75f, 2.5f)
            val dynamicTimerSize = (config.fontSizeSp * scaleFactor).coerceAtMost(heightDp * 0.40f)
            val dynamicTitleSize = (12f * scaleFactor).coerceIn(10f, 18f).coerceAtMost(heightDp * 0.15f)

            val state = TimerWidgetStore.getState(context, widgetId)

            views.setTextViewText(R.id.timer_title, context.getString(R.string.widget_type_timer))
            views.setTextColor(R.id.timer_title, config.textColor.toInt())
            views.setTextViewTextSize(R.id.timer_title, TypedValue.COMPLEX_UNIT_SP, dynamicTitleSize)

            if (state.isRunning) {
                // Ticking countdown via Chronometer in RemoteViews
                views.setViewVisibility(R.id.timer_chronometer, View.VISIBLE)
                views.setViewVisibility(R.id.timer_text_display, View.GONE)
                views.setChronometerCountDown(R.id.timer_chronometer, true)
                views.setChronometer(R.id.timer_chronometer, state.endTimeRealtime, null, true)
                views.setTextColor(R.id.timer_chronometer, config.accentColor.toInt())
                views.setTextViewTextSize(R.id.timer_chronometer, TypedValue.COMPLEX_UNIT_SP, dynamicTimerSize)

                views.setTextViewText(R.id.timer_btn_toggle, context.getString(R.string.widget_timer_pause))
                views.setTextColor(R.id.timer_btn_toggle, 0xFFFF5252.toInt())
            } else {
                // Static / Paused display
                views.setViewVisibility(R.id.timer_chronometer, View.GONE)
                views.setViewVisibility(R.id.timer_text_display, View.VISIBLE)
                views.setTextViewText(R.id.timer_text_display, TimeUtils.formatDuration(state.remainingMs))
                views.setTextColor(R.id.timer_text_display, config.accentColor.toInt())
                views.setTextViewTextSize(R.id.timer_text_display, TypedValue.COMPLEX_UNIT_SP, dynamicTimerSize)

                views.setTextViewText(R.id.timer_btn_toggle, context.getString(R.string.widget_timer_start))
                views.setTextColor(R.id.timer_btn_toggle, config.accentColor.toInt())
            }

            if (heightDp < 100) {
                views.setViewVisibility(R.id.timer_preset_container, View.GONE)
            } else {
                views.setViewVisibility(R.id.timer_preset_container, View.VISIBLE)
            }

            // Start/Pause Toggle intent
            val toggleIntent = Intent(context, TimerWidgetProvider::class.java).apply {
                action = ACTION_TIMER_TOGGLE
                putExtra(EXTRA_WIDGET_ID, widgetId)
            }
            val pToggle = PendingIntent.getBroadcast(
                context,
                widgetId * 10 + 1,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.timer_btn_toggle, pToggle)

            // Reset intent
            val resetIntent = Intent(context, TimerWidgetProvider::class.java).apply {
                action = ACTION_TIMER_RESET
                putExtra(EXTRA_WIDGET_ID, widgetId)
            }
            val pReset = PendingIntent.getBroadcast(
                context,
                widgetId * 10 + 2,
                resetIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.timer_btn_reset, pReset)

            // Preset chips: 1m, 5m, 10m, 25m
            val presets = listOf(
                Pair(R.id.timer_preset_1m, 1),
                Pair(R.id.timer_preset_5m, 5),
                Pair(R.id.timer_preset_10m, 10),
                Pair(R.id.timer_preset_25m, 25)
            )

            presets.forEach { (viewId, min) ->
                val presetIntent = Intent(context, TimerWidgetProvider::class.java).apply {
                    action = ACTION_TIMER_PRESET
                    putExtra(EXTRA_WIDGET_ID, widgetId)
                    putExtra(EXTRA_MINUTES, min)
                }
                val pPreset = PendingIntent.getBroadcast(
                    context,
                    widgetId * 100 + min,
                    presetIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(viewId, pPreset)
            }

            // Clicking title opens app Timer tab
            val openIntent = PendingIntent.getActivity(
                context,
                widgetId,
                Intent(context, MainActivity::class.java)
                    .putExtra("open_tab", 2)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.timer_title, openIntent)

            return views
        }
    }
}

package com.saif.alarmtimer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.MainActivity
import com.saif.alarmtimer.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CalendarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUpdateScheduler.scheduleNextMidnight(context)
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
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> updateAll(context)
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CalendarWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val intent = Intent(context, CalendarWidgetProvider::class.java).apply {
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

        private suspend fun buildViews(context: Context, widgetId: Int): RemoteViews {
            val config = WidgetConfigStore.load(context, widgetId, WidgetType.CALENDAR)
            val views = RemoteViews(context.packageName, R.layout.widget_calendar)

            val (widthDp, heightDp) = WidgetBitmapUtils.getWidgetDimensionsDp(context, widgetId)
            val density = context.resources.displayMetrics.density
            val widthPx = (widthDp * density).toInt().coerceAtLeast(100)
            val heightPx = (heightDp * density).toInt().coerceAtLeast(100)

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

            // Render calendar grid bitmap at full container dimensions
            val app = context.applicationContext as? AlarmApp
            val events = app?.repository?.current()?.events.orEmpty()
            val calendarBitmap = WidgetBitmapUtils.renderCalendarBitmap(
                context = context,
                config = config,
                events = events,
                widthPx = widthPx,
                heightPx = heightPx
            )
            views.setImageViewBitmap(R.id.calendar_image, calendarBitmap)

            // Click opens MainActivity
            val openIntent = PendingIntent.getActivity(
                context,
                widgetId,
                Intent(context, MainActivity::class.java)
                    .putExtra("open_tab", 4)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)

            return views
        }
    }
}

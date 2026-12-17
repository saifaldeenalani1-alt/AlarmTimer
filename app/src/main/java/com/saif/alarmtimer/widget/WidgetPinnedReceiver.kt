package com.saif.alarmtimer.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.saif.alarmtimer.R

class WidgetPinnedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )

        val pendingConfig = WidgetConfigStore.getPendingConfig(context)
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && pendingConfig != null) {
            WidgetConfigStore.save(context, widgetId, pendingConfig)

            when (pendingConfig.type) {
                WidgetType.CLOCK -> ClockWidgetProvider.updateWidget(context, widgetId)
                WidgetType.CALENDAR -> CalendarWidgetProvider.updateWidget(context, widgetId)
                WidgetType.COUNTER -> DaysWidgetProvider.updateWidget(context, widgetId)
                WidgetType.TIMER -> TimerWidgetProvider.updateWidget(context, widgetId)
            }

            Toast.makeText(context, R.string.widget_pin_success, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val ACTION_WIDGET_PINNED = "com.saif.alarmtimer.widget.ACTION_WIDGET_PINNED"
    }
}

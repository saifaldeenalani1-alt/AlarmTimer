package com.saif.alarmtimer.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.ZoneId

object WidgetUpdateScheduler {

    private const val REQUEST_CODE_MIDNIGHT = 59001
    const val ACTION_MIDNIGHT_WIDGET_UPDATE = "com.saif.alarmtimer.action.WIDGET_MIDNIGHT_UPDATE"

    fun updateAllWidgets(context: Context) {
        runCatching { DaysWidgetProvider.updateAll(context) }
        runCatching { CalendarWidgetProvider.updateAll(context) }
        runCatching { ClockWidgetProvider.updateAll(context) }
        runCatching { TimerWidgetProvider.updateAll(context) }
        runCatching { TaskWidgetProvider.updateAll(context) }
    }

    fun scheduleNextMidnight(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val nextMidnightMs = LocalDate.now()
            .plusDays(1)
            .atStartOfDay(ZoneId.systemDefault())
            .plusSeconds(5)
            .toInstant()
            .toEpochMilli()

        val intent = Intent(context, WidgetMidnightReceiver::class.java).apply {
            action = ACTION_MIDNIGHT_WIDGET_UPDATE
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_MIDNIGHT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        runCatching {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMidnightMs, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMidnightMs, pendingIntent)
            }
        }
    }
}

class WidgetMidnightReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WidgetUpdateScheduler.updateAllWidgets(context)
        WidgetUpdateScheduler.scheduleNextMidnight(context)
    }
}

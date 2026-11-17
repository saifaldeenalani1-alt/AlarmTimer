package com.saif.alarmtimer.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import com.saif.alarmtimer.data.BedtimeSettings
import com.saif.alarmtimer.util.BedtimeWindow
import java.time.LocalTime
import java.time.ZonedDateTime

class BedtimeScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun reschedule(settings: BedtimeSettings) {
        cancel(ACTION_START, REQUEST_START)
        cancel(ACTION_END, REQUEST_END)

        if (!settings.enabled || !settings.dndEnabled) {
            restoreInterruptionFilter()
            return
        }

        if (!hasPolicyAccess()) return

        val now = ZonedDateTime.now()
        val start = LocalTime.of(settings.startHour, settings.startMinute)
        val end = LocalTime.of(settings.endHour, settings.endMinute)
        if (BedtimeWindow.contains(now.toLocalTime(), start, end)) {
            applyQuietFilter()
        } else {
            restoreInterruptionFilter()
        }

        schedule(ACTION_START, REQUEST_START, BedtimeWindow.nextOccurrence(start.hour, start.minute, now))
        schedule(ACTION_END, REQUEST_END, BedtimeWindow.nextOccurrence(end.hour, end.minute, now))
    }

    fun hasPolicyAccess(): Boolean = notificationManager?.isNotificationPolicyAccessGranted == true

    private fun applyQuietFilter() {
        if (!hasPolicyAccess()) return
        val current = notificationManager?.currentInterruptionFilter ?: return
        if (!preferences.contains(KEY_PREVIOUS_FILTER)) {
            preferences.edit {
                putInt(KEY_PREVIOUS_FILTER, current)
                putInt(KEY_APPLIED_FILTER, NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            }
        }
        if (current != NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
            runCatching {
                notificationManager?.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            }
        }
    }

    private fun restoreInterruptionFilter() {
        if (!preferences.contains(KEY_PREVIOUS_FILTER)) return
        if (!hasPolicyAccess()) return
        val previous = preferences.getInt(KEY_PREVIOUS_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
        val applied = preferences.getInt(KEY_APPLIED_FILTER, NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        if (notificationManager?.currentInterruptionFilter == applied) {
            runCatching { notificationManager?.setInterruptionFilter(previous) }
        }
        preferences.edit {
            remove(KEY_PREVIOUS_FILTER)
            remove(KEY_APPLIED_FILTER)
        }
    }

    private fun schedule(action: String, requestCode: Int, triggerAt: Long) {
        val operation = pendingIntent(action, requestCode)
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
        }
    }

    private fun cancel(action: String, requestCode: Int) {
        alarmManager.cancel(pendingIntent(action, requestCode))
    }

    private fun pendingIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, BedtimeReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    companion object {
        const val ACTION_START = "com.saif.alarmtimer.action.BEDTIME_START"
        const val ACTION_END = "com.saif.alarmtimer.action.BEDTIME_END"
        private const val REQUEST_START = 7301
        private const val REQUEST_END = 7302
        private const val PREFERENCES = "bedtime_state"
        private const val KEY_PREVIOUS_FILTER = "previous_filter"
        private const val KEY_APPLIED_FILTER = "applied_filter"
    }
}

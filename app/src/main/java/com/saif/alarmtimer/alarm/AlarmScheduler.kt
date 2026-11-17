package com.saif.alarmtimer.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.saif.alarmtimer.data.Alarm
import com.saif.alarmtimer.util.TimeUtils
import java.time.Instant
import java.time.ZoneId

class AlarmScheduler(private val context: Context) {

    private val manager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(alarm: Alarm, afterMillis: Long = System.currentTimeMillis()) {
        if (!alarm.enabled) {
            cancel(alarm)
            return
        }
        val after = Instant.ofEpochMilli(afterMillis).atZone(ZoneId.systemDefault())
        val triggerAt = TimeUtils.nextTriggerMillis(alarm, after) ?: return
        val operation = pendingIntent(alarm, false)
        val show = PendingIntent.getActivity(
            context,
            alarm.id.hashCode() + 17,
            AlarmIntents.put(Intent(context, AlarmActivity::class.java), alarm)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExact(triggerAt, operation, show)
    }

    fun cancel(alarm: Alarm) {
        manager.cancel(pendingIntent(alarm, false))
        manager.cancel(pendingIntent(alarm, true))
        SnoozeStore.clear(context, alarm.id)
    }

    fun cancelAll(alarms: List<Alarm>) {
        alarms.forEach(::cancel)
    }

    fun scheduleSnooze(alarm: Alarm, minutes: Int = alarm.snoozeMinutes) {
        val triggerAt = System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L
        val operation = pendingIntent(alarm, true)
        SnoozeStore.save(context, alarm, triggerAt)
        scheduleExact(triggerAt, operation, null)
    }

    /** Re-arms a snooze that was still pending when the device rebooted. */
    fun restoreSnooze(alarm: Alarm, triggerAt: Long) {
        scheduleExact(triggerAt, pendingIntent(alarm, true), null)
    }

    fun rescheduleAll(alarms: List<Alarm>) {
        alarms.forEach { alarm ->
            if (alarm.enabled) {
                schedule(alarm)
            } else {
                cancel(alarm)
            }
        }
    }

    private fun scheduleExact(triggerAt: Long, operation: PendingIntent, show: PendingIntent?) {
        try {
            if (canScheduleExact() && show != null) {
                manager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, show), operation)
            } else if (canScheduleExact()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
            }
        } catch (error: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
        }
    }

    private fun pendingIntent(alarm: Alarm, snooze: Boolean): PendingIntent {
        val requestCode = if (snooze) alarm.id.hashCode() + 991 else alarm.id.hashCode()
        val intent = AlarmIntents.put(Intent(context, AlarmReceiver::class.java), alarm, snooze)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

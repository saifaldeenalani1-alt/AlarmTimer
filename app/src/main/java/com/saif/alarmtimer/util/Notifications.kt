package com.saif.alarmtimer.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.saif.alarmtimer.MainActivity
import com.saif.alarmtimer.R
import com.saif.alarmtimer.alarm.AlarmActivity
import com.saif.alarmtimer.alarm.AlarmIntents
import com.saif.alarmtimer.alarm.AlarmService
import com.saif.alarmtimer.data.Alarm
import com.saif.alarmtimer.timer.TimerService

object Notifications {

    // The channel id is versioned on purpose: once a channel exists Android keeps its
    // sound and importance forever, so a fresh id guarantees a truly silent channel on
    // devices that installed an older build.
    const val CHANNEL_ALARM_SERVICE = "alarm_service_v2"
    const val CHANNEL_ALARM_QUIET = "alarm_quiet"
    const val CHANNEL_TIMER = "timer"
    const val CHANNEL_TIMER_SERVICE = "timer_service"

    private const val CHANNEL_ALARM_SERVICE_LEGACY = "alarm_service"

    const val ID_ALARM_SERVICE = 1001
    const val ID_ALARM_QUIET = 1002
    const val ID_TIMER_SERVICE = 2001
    const val ID_TIMER_FINISHED = 2002

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM_SERVICE,
            context.getString(R.string.channel_alarm_service_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alarm_service_desc)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }

        val timerChannel = NotificationChannel(
            CHANNEL_TIMER,
            context.getString(R.string.channel_timer_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_timer_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 300, 500)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val quietChannel = NotificationChannel(
            CHANNEL_ALARM_QUIET,
            context.getString(R.string.channel_alarm_quiet_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_alarm_quiet_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val timerServiceChannel = NotificationChannel(
            CHANNEL_TIMER_SERVICE,
            context.getString(R.string.channel_timer_service_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_timer_service_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        manager.createNotificationChannels(
            listOf(alarmChannel, quietChannel, timerChannel, timerServiceChannel)
        )
        // Drop the pre-2.4.2 channel so no stale sound setting can ever ring again.
        runCatching { manager.deleteNotificationChannel(CHANNEL_ALARM_SERVICE_LEGACY) }
    }

    fun notifyAlarmSuppressed(context: Context, alarm: Alarm) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val contentIntent = PendingIntent.getActivity(
            context,
            alarm.id.hashCode() + 23,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ALARM_QUIET)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(alarm.label.ifBlank { context.getString(R.string.alarm_suppressed_title) })
            .setContentText(context.getString(R.string.alarm_suppressed_text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        runCatching { manager.notify(ID_ALARM_QUIET, notification) }
    }

    fun alarmServiceNotification(context: Context, alarm: Alarm): Notification {
        val contentIntent = PendingIntent.getActivity(
            context,
            alarm.id.hashCode(),
            AlarmIntents.put(Intent(context, AlarmActivity::class.java), alarm),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dismissIntent = PendingIntent.getService(
            context,
            4101,
            Intent(context, AlarmService::class.java).setAction(AlarmService.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snoozeIntent = PendingIntent.getService(
            context,
            4102,
            AlarmIntents.put(
                Intent(context, AlarmService::class.java).setAction(AlarmService.ACTION_SNOOZE),
                alarm
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = alarm.label.ifBlank { context.getString(R.string.alarm_notification_title) }

        val builder = NotificationCompat.Builder(context, CHANNEL_ALARM_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.alarm_notification_text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setContentIntent(contentIntent)
            .apply {
                if (alarm.intervalMinutes == 0) {
                    setFullScreenIntent(contentIntent, true)
                }
                if (!alarm.mathChallenge) {
                    addAction(0, context.getString(R.string.notification_dismiss), dismissIntent)
                    if (alarm.snoozeEnabled) {
                        addAction(0, context.getString(R.string.notification_snooze), snoozeIntent)
                    }
                }
            }
        return builder.build()
    }

    fun timerServiceNotification(context: Context, text: String): Notification {
        val contentIntent = PendingIntent.getActivity(
            context,
            4201,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            context,
            4202,
            Intent(context, TimerService::class.java).setAction(TimerService.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_TIMER_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(context.getString(R.string.timer_service_title))
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .addAction(0, context.getString(R.string.stop), stopIntent)
            .build()
    }

    fun timerFinishedNotification(context: Context): Notification {
        val contentIntent = PendingIntent.getActivity(
            context,
            4301,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(context.getString(R.string.timer_notification_title))
            .setContentText(context.getString(R.string.timer_notification_text))
            .setContentIntent(contentIntent)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
    }
}

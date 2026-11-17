package com.saif.alarmtimer.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.util.Notifications
import com.saif.alarmtimer.util.SilentMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarm = AlarmIntents.read(intent) ?: return
        val isSnooze = AlarmIntents.isSnooze(intent)
        if (isSnooze) SnoozeStore.clear(context)
        val repository = (context.applicationContext as AlarmApp).repository
        val suppressed = repository.cachedRespectSilentMode() && SilentMode.isOn(context)

        if (suppressed) {
            // Respect silent / vibrate / Do Not Disturb only when the user enabled it:
            // no sound, no vibration, no alarm screen, and a silent notice explains why.
            Notifications.notifyAlarmSuppressed(context, alarm)
        } else {
            val serviceIntent = AlarmIntents.put(
                Intent(context, AlarmService::class.java).setAction(AlarmService.ACTION_START),
                alarm
            )
            runCatching { ContextCompat.startForegroundService(context, serviceIntent) }

            if (alarm.intervalMinutes == 0) {
                val activityIntent = AlarmIntents.put(Intent(context, AlarmActivity::class.java), alarm)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                    )
                runCatching { context.startActivity(activityIntent) }
            }
        }

        if (!isSnooze) {
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val repository = (context.applicationContext as AlarmApp).repository
                    val stored = repository.current().alarms.firstOrNull { it.id == alarm.id }
                    if (alarm.intervalMinutes > 0) {
                        if (stored == null || stored.enabled) {
                            AlarmScheduler(context).schedule(
                                stored ?: alarm,
                                System.currentTimeMillis() + 1000L
                            )
                        }
                    } else if (alarm.repeatDays.isEmpty()) {
                        if (!suppressed) {
                            repository.setAlarmEnabled(alarm.id, false)
                        } else if (stored != null && stored.enabled) {
                            AlarmScheduler(context).schedule(
                                stored,
                                System.currentTimeMillis() + 60_000L
                            )
                        }
                    } else if (stored != null && stored.enabled) {
                        AlarmScheduler(context).schedule(
                            stored,
                            System.currentTimeMillis() + 1000L
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}

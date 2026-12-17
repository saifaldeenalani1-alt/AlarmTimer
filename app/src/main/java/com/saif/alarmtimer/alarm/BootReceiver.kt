package com.saif.alarmtimer.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.widget.WidgetUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = (context.applicationContext as AlarmApp).repository
                val data = repository.current()
                AlarmScheduler(context).rescheduleAll(data.alarms)
                BedtimeScheduler(context).reschedule(data.settings.bedtime)
                SnoozeStore.pending(context)?.let { (snoozed, triggerAt) ->
                    if (triggerAt > System.currentTimeMillis()) {
                        AlarmScheduler(context).restoreSnooze(snoozed, triggerAt)
                    } else {
                        SnoozeStore.clear(context)
                    }
                }
                WidgetUpdateScheduler.updateAllWidgets(context)
                WidgetUpdateScheduler.scheduleNextMidnight(context)
                if ((data.settings.floatingClock.enabled || data.settings.clock.floatingClock) && android.provider.Settings.canDrawOverlays(context)) {
                    com.saif.alarmtimer.clock.FloatingClockService.start(context)
                }
            } catch (_: Exception) {
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        @Suppress("InlinedApi")
        val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
    }
}

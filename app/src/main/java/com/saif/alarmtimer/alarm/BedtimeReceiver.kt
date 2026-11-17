package com.saif.alarmtimer.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.saif.alarmtimer.AlarmApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BedtimeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action !in setOf(BedtimeScheduler.ACTION_START, BedtimeScheduler.ACTION_END)) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = (context.applicationContext as AlarmApp).repository
                BedtimeScheduler(context).reschedule(repository.current().settings.bedtime)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

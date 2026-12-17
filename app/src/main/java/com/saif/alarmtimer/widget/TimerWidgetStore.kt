package com.saif.alarmtimer.widget

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit

data class TimerWidgetState(
    val durationMs: Long = 5 * 60 * 1000L,
    val remainingMs: Long = 5 * 60 * 1000L,
    val isRunning: Boolean = false,
    val endTimeRealtime: Long = 0L
)

object TimerWidgetStore {

    private const val PREFS = "timer_widget_store"
    private const val KEY_DURATION = "duration_"
    private const val KEY_REMAINING = "remaining_"
    private const val KEY_RUNNING = "running_"
    private const val KEY_END_TIME = "end_time_"

    fun getState(context: Context, widgetId: Int): TimerWidgetState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val duration = prefs.getLong(KEY_DURATION + widgetId, 5 * 60 * 1000L)
        val remaining = prefs.getLong(KEY_REMAINING + widgetId, duration)
        val isRunning = prefs.getBoolean(KEY_RUNNING + widgetId, false)
        val endTime = prefs.getLong(KEY_END_TIME + widgetId, 0L)

        if (isRunning) {
            val now = SystemClock.elapsedRealtime()
            if (now >= endTime) {
                // Timer finished
                saveState(context, widgetId, duration, 0L, false, 0L)
                return TimerWidgetState(duration, 0L, false, 0L)
            } else {
                val currentRemaining = endTime - now
                return TimerWidgetState(duration, currentRemaining, true, endTime)
            }
        }

        return TimerWidgetState(duration, remaining, false, endTime)
    }

    fun saveState(
        context: Context,
        widgetId: Int,
        durationMs: Long,
        remainingMs: Long,
        isRunning: Boolean,
        endTimeRealtime: Long
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putLong(KEY_DURATION + widgetId, durationMs)
            putLong(KEY_REMAINING + widgetId, remainingMs)
            putBoolean(KEY_RUNNING + widgetId, isRunning)
            putLong(KEY_END_TIME + widgetId, endTimeRealtime)
        }
    }
}

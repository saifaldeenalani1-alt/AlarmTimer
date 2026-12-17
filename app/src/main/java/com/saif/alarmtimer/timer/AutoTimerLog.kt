package com.saif.alarmtimer.timer

import android.content.Context
import java.text.DateFormat
import java.util.Date

/** Tiny persistent diagnostic trail so the user can see what the notification listener did. */
object AutoTimerLog {
    private const val PREFS = "auto_timer_log"
    private const val KEY_LINES = "lines"
    private const val MAX_LINES = 6

    fun add(context: Context, message: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val time = DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date())
        val line = "$time  $message".replace("\n", " ").take(160)
        val lines = read(context).toMutableList()
        lines.add(0, line)
        prefs.edit().putString(KEY_LINES, lines.take(MAX_LINES).joinToString("\n")).apply()
    }

    fun read(context: Context): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LINES, "")
            .orEmpty()
            .split("\n")
            .filter { it.isNotBlank() }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}

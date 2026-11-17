package com.saif.alarmtimer.alarm

import android.content.Context
import androidx.core.content.edit
import com.saif.alarmtimer.data.Alarm
import kotlinx.serialization.json.Json

/**
 * AlarmManager forgets every pending intent across a reboot, including a snooze that
 * was scheduled minutes before. The snooze is therefore mirrored here so [BootReceiver]
 * can restore it instead of silently losing the alarm.
 */
object SnoozeStore {

    private const val PREFS = "snooze_state"
    private const val KEY_ALARM = "alarm"
    private const val KEY_TRIGGER = "trigger_at"

    private val json = Json { ignoreUnknownKeys = true }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(context: Context, alarm: Alarm, triggerAt: Long) {
        prefs(context).edit {
            putString(KEY_ALARM, json.encodeToString(Alarm.serializer(), alarm))
            putLong(KEY_TRIGGER, triggerAt)
        }
    }

    fun clear(context: Context) {
        prefs(context).edit { clear() }
    }

    fun clear(context: Context, alarmId: String) {
        if (pending(context)?.first?.id == alarmId) clear(context)
    }

    fun pending(context: Context): Pair<Alarm, Long>? {
        val prefs = prefs(context)
        if (!prefs.contains(KEY_ALARM)) return null
        val alarm = prefs.getString(KEY_ALARM, null)?.let { raw ->
            runCatching { json.decodeFromString(Alarm.serializer(), raw) }.getOrNull()
        } ?: return null
        return alarm to prefs.getLong(KEY_TRIGGER, 0L)
    }
}

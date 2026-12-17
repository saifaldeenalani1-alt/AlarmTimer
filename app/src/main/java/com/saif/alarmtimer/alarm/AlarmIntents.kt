package com.saif.alarmtimer.alarm

import android.content.Intent
import com.saif.alarmtimer.data.Alarm

object AlarmIntents {
    const val EXTRA_ID = "extra_alarm_id"
    const val EXTRA_HOUR = "extra_alarm_hour"
    const val EXTRA_MINUTE = "extra_alarm_minute"
    const val EXTRA_LABEL = "extra_alarm_label"
    const val EXTRA_TONE = "extra_alarm_tone"
    const val EXTRA_VIBRATE = "extra_alarm_vibrate"
    const val EXTRA_SNOOZE = "extra_alarm_snooze"
    const val EXTRA_SNOOZE_ENABLED = "extra_alarm_snooze_enabled"
    const val EXTRA_INTERVAL = "extra_alarm_interval"
    const val EXTRA_IS_SNOOZE = "extra_alarm_is_snooze"
    const val EXTRA_MATH_CHALLENGE = "extra_alarm_math_challenge"
    const val EXTRA_GRADUAL_VOLUME = "extra_alarm_gradual_volume"
    const val EXTRA_LOOP_TONE = "extra_alarm_loop_tone"
    const val EXTRA_FROM_CHALLENGE = "extra_alarm_from_challenge"
    const val EXTRA_END_HOUR = "extra_alarm_end_hour"
    const val EXTRA_END_MINUTE = "extra_alarm_end_minute"
    const val EXTRA_REPEAT_DAYS = "extra_alarm_repeat_days"
    const val EXTRA_RESPECT_SILENT_MODE = "extra_alarm_respect_silent_mode"
    const val EXTRA_RING_DURATION = "extra_alarm_ring_duration"
    const val EXTRA_TONE_START = "extra_alarm_tone_start"
    const val EXTRA_TONE_END = "extra_alarm_tone_end"

    fun put(intent: Intent, alarm: Alarm, isSnooze: Boolean = false): Intent = intent.apply {
        putExtra(EXTRA_ID, alarm.id)
        putExtra(EXTRA_HOUR, alarm.hour)
        putExtra(EXTRA_MINUTE, alarm.minute)
        putExtra(EXTRA_LABEL, alarm.label)
        putExtra(EXTRA_TONE, alarm.toneUri)
        putExtra(EXTRA_VIBRATE, alarm.vibrate)
        putExtra(EXTRA_SNOOZE, alarm.snoozeMinutes)
        putExtra(EXTRA_SNOOZE_ENABLED, alarm.snoozeEnabled)
        putExtra(EXTRA_INTERVAL, alarm.intervalMinutes)
        putExtra(EXTRA_IS_SNOOZE, isSnooze)
        putExtra(EXTRA_MATH_CHALLENGE, alarm.mathChallenge)
        putExtra(EXTRA_GRADUAL_VOLUME, alarm.gradualVolume)
        putExtra(EXTRA_LOOP_TONE, alarm.loopTone)
        putExtra(EXTRA_END_HOUR, alarm.endHour ?: -1)
        putExtra(EXTRA_END_MINUTE, alarm.endMinute ?: -1)
        putExtra(EXTRA_RESPECT_SILENT_MODE, alarm.respectSilentMode)
        putExtra(EXTRA_RING_DURATION, alarm.ringDurationMinutes)
        putExtra(EXTRA_TONE_START, alarm.toneStartSeconds)
        putExtra(EXTRA_TONE_END, alarm.toneEndSeconds)
        putIntegerArrayListExtra(EXTRA_REPEAT_DAYS, ArrayList(alarm.repeatDays))
    }

    fun read(intent: Intent): Alarm? {
        val id = intent.getStringExtra(EXTRA_ID) ?: return null
        return Alarm(
            id = id,
            hour = intent.getIntExtra(EXTRA_HOUR, 7),
            minute = intent.getIntExtra(EXTRA_MINUTE, 0),
            label = intent.getStringExtra(EXTRA_LABEL).orEmpty(),
            toneUri = intent.getStringExtra(EXTRA_TONE),
            vibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true),
            snoozeEnabled = intent.getBooleanExtra(EXTRA_SNOOZE_ENABLED, true),
            snoozeMinutes = intent.getIntExtra(EXTRA_SNOOZE, 5),
            intervalMinutes = intent.getIntExtra(EXTRA_INTERVAL, 0),
            mathChallenge = intent.getBooleanExtra(EXTRA_MATH_CHALLENGE, false),
            gradualVolume = intent.getBooleanExtra(EXTRA_GRADUAL_VOLUME, true),
            loopTone = intent.getBooleanExtra(EXTRA_LOOP_TONE, true),
            endHour = intent.getIntExtra(EXTRA_END_HOUR, -1).takeIf { it in 0..23 },
            endMinute = intent.getIntExtra(EXTRA_END_MINUTE, -1).takeIf { it in 0..59 },
            repeatDays = intent.getIntegerArrayListExtra(EXTRA_REPEAT_DAYS)?.toList().orEmpty(),
            respectSilentMode = intent.getBooleanExtra(EXTRA_RESPECT_SILENT_MODE, false),
            ringDurationMinutes = intent.getIntExtra(EXTRA_RING_DURATION, 5),
            toneStartSeconds = intent.getIntExtra(EXTRA_TONE_START, 0),
            toneEndSeconds = intent.getIntExtra(EXTRA_TONE_END, 0)
        )
    }

    fun isSnooze(intent: Intent): Boolean = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
}

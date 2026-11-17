package com.saif.alarmtimer.util

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.provider.Settings

/**
 * Android always plays USAGE_ALARM audio, even while the phone is silent, so the app
 * has to decide on its own whether the device is currently quiet.
 *
 * Different Android builds expose "silent" in different ways: the ringer mode, muted
 * or zeroed streams, Do Not Disturb (in several flavours) or a vendor profile that
 * only touches one of them. Every quiet signal is therefore treated as silent, and an
 * unreadable signal is treated as quiet too so the alarm never rings by accident.
 */
object SilentMode {

    data class State(
        val ringerMode: Int,
        val ringVolume: Int,
        val ringMuted: Boolean,
        val alarmVolume: Int,
        val alarmMuted: Boolean,
        val interruptionFilter: Int,
        val zenMode: Int
    )

    fun isSilent(ringerMode: Int): Boolean =
        ringerMode != AudioManager.RINGER_MODE_NORMAL

    fun shouldSuppressAlarm(state: State): Boolean {
        // Silent, vibrate or any other non-normal ringer mode.
        if (isSilent(state.ringerMode)) return true
        // The ringer (or the alarm stream itself) is muted or turned all the way down.
        if (state.ringMuted || state.ringVolume <= 0) return true
        if (state.alarmMuted || state.alarmVolume <= 0) return true
        // Any Do Not Disturb profile, including "priority" and "alarms only".
        if (state.zenMode != ZEN_MODE_OFF) return true
        return state.interruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            state.interruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }

    fun read(context: Context): State {
        val audio = context.getSystemService(AudioManager::class.java)

        // A negative value means "could not be read" and is handled as quiet.
        val ringVolume = audio?.let {
            runCatching { it.getStreamVolume(AudioManager.STREAM_RING) }.getOrNull()
        } ?: -1
        val alarmVolume = audio?.let {
            runCatching { it.getStreamVolume(AudioManager.STREAM_ALARM) }.getOrNull()
        } ?: -1
        val ringMuted = audio?.let {
            runCatching { it.isStreamMute(AudioManager.STREAM_RING) }.getOrNull()
        } ?: true
        val alarmMuted = audio?.let {
            runCatching { it.isStreamMute(AudioManager.STREAM_ALARM) }.getOrNull()
        } ?: true

        val filter = context.getSystemService(NotificationManager::class.java)?.let {
            runCatching { it.currentInterruptionFilter }.getOrNull()
        } ?: NotificationManager.INTERRUPTION_FILTER_UNKNOWN

        // "zen_mode" is readable without the notification policy permission.
        val zenMode = runCatching {
            Settings.Global.getInt(context.contentResolver, ZEN_MODE_SETTING, ZEN_MODE_OFF)
        }.getOrDefault(ZEN_MODE_OFF)

        return State(
            ringerMode = audio?.ringerMode ?: AudioManager.RINGER_MODE_SILENT,
            ringVolume = ringVolume,
            ringMuted = ringMuted,
            alarmVolume = alarmVolume,
            alarmMuted = alarmMuted,
            interruptionFilter = filter,
            zenMode = zenMode
        )
    }

    fun isOn(context: Context): Boolean = shouldSuppressAlarm(read(context))

    private const val ZEN_MODE_SETTING = "zen_mode"
    private const val ZEN_MODE_OFF = 0
}

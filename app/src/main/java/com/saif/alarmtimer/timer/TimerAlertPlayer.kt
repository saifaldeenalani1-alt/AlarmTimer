package com.saif.alarmtimer.timer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.saif.alarmtimer.data.TimerAlertSettings
import com.saif.alarmtimer.util.SilentMode

object TimerAlertPlayer {

    private const val TAG = "TimerAlertPlayer"

    @Volatile
    private var _isAlerting = false
    val isAlerting: Boolean get() = _isAlerting

    private var mediaPlayer: MediaPlayer? = null
    private var fallbackRingtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private val handler = Handler(Looper.getMainLooper())
    private var autoDismissRunnable: Runnable? = null

    @Synchronized
    fun start(
        context: Context,
        settings: TimerAlertSettings,
        onTimeout: (() -> Unit)? = null
    ) {
        if (_isAlerting) stop()
        _isAlerting = true

        val quiet = settings.respectSilentMode && SilentMode.isOn(context)
        if (quiet) {
            Log.i(TAG, "Timer alert skipped audible/vibrate: device is in quiet mode")
            return
        }

        acquireWakeLock(context)

        if (settings.vibrateEnabled) {
            startVibration(context)
        }

        if (settings.soundEnabled) {
            playSound(context, settings.toneUri)
        }

        val timeoutMs = (settings.durationSeconds.coerceAtLeast(5)) * 1000L
        autoDismissRunnable = Runnable {
            if (_isAlerting) {
                stop()
                onTimeout?.invoke()
            }
        }
        handler.postDelayed(autoDismissRunnable!!, timeoutMs)
    }

    private fun playSound(context: Context, toneUriString: String?) {
        val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val candidateUris = listOfNotNull(
            toneUriString?.let { runCatching { Uri.parse(it) }.getOrNull() },
            fallbackUri
        ).distinct()

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        audioManager = context.getSystemService(AudioManager::class.java)
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .build()
        focusRequest = request
        runCatching { audioManager?.requestAudioFocus(request) }

        var success = false
        val player = MediaPlayer()
        for (uri in candidateUris) {
            val ok = runCatching {
                player.reset()
                player.setAudioAttributes(attributes)
                player.setDataSource(context, uri)
                player.isLooping = true
                player.prepare()
                player.start()
            }.isSuccess
            if (ok) {
                mediaPlayer = player
                success = true
                break
            }
        }

        if (!success) {
            runCatching { player.release() }
            // Fallback to RingtoneManager
            val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = defaultUri?.let { runCatching { RingtoneManager.getRingtone(context, it) }.getOrNull() }
            if (ringtone != null) {
                ringtone.audioAttributes = attributes
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone.isLooping = true
                }
                runCatching { ringtone.play() }
                fallbackRingtone = ringtone
            }
        }
    }

    private fun startVibration(context: Context) {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        } ?: return
        vibrator = vib
        val pattern = longArrayOf(0, 800, 400, 800, 400)
        runCatching {
            vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun acquireWakeLock(context: Context) {
        if (wakeLock?.isHeld == true) return
        val powerManager = context.getSystemService(PowerManager::class.java)
        wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "AlarmTimer::TimerAlertWakeLock"
        )?.apply {
            setReferenceCounted(false)
            acquire(5 * 60 * 1000L)
        }
    }

    @Synchronized
    fun stop() {
        _isAlerting = false
        autoDismissRunnable?.let { handler.removeCallbacks(it) }
        autoDismissRunnable = null

        mediaPlayer?.let { player ->
            runCatching { player.stop() }
            runCatching { player.release() }
        }
        mediaPlayer = null

        fallbackRingtone?.let { ringtone ->
            runCatching { ringtone.stop() }
        }
        fallbackRingtone = null

        vibrator?.let { vib ->
            runCatching { vib.cancel() }
        }
        vibrator = null

        focusRequest?.let { request ->
            runCatching { audioManager?.abandonAudioFocusRequest(request) }
        }
        focusRequest = null

        wakeLock?.let { lock ->
            if (lock.isHeld) {
                runCatching { lock.release() }
            }
        }
        wakeLock = null

        TimerEngine.stopAlert()
    }
}

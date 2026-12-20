package com.saif.alarmtimer.alarm

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.data.Alarm
import com.saif.alarmtimer.util.Notifications
import com.saif.alarmtimer.util.SilentMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AlarmService : Service() {

    private var player: MediaPlayer? = null
    private var fallbackRingtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var currentAlarm: Alarm? = null
    private var quietReceiverRegistered = false
    private val volumeHandler = Handler(Looper.getMainLooper())

    private val quietModeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action != AudioManager.RINGER_MODE_CHANGED_ACTION &&
                action != NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED
            ) {
                return
            }
            if (shouldRespectSilent() && SilentMode.isOn(this@AlarmService)) {
                Log.i(TAG, "Device became quiet while ringing: ${SilentMode.read(this@AlarmService)}")
                stopAlarm()
            }
        }
    }

    private fun shouldRespectSilent(): Boolean =
        currentAlarm?.respectSilentMode == true

    private fun openChallengeScreen(alarm: Alarm) {
        val activityIntent = AlarmIntents.put(Intent(this, AlarmActivity::class.java), alarm)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
        runCatching { startActivity(activityIntent) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val fromChallenge = intent?.getBooleanExtra(AlarmIntents.EXTRA_FROM_CHALLENGE, false) == true
        if (action == ACTION_STOP) {
            val active = currentAlarm
            if (active != null && active.mathChallenge && !fromChallenge) {
                openChallengeScreen(active)
                return START_NOT_STICKY
            }
            stopAlarm()
            return START_NOT_STICKY
        }
        if (action == ACTION_SNOOZE) {
            val active = currentAlarm
            if (active != null && active.mathChallenge && !fromChallenge) {
                openChallengeScreen(active)
                return START_NOT_STICKY
            }
            val alarm = intent?.let { AlarmIntents.read(it) }
            if (alarm != null) {
                AlarmScheduler(this).scheduleSnooze(alarm)
            }
            stopAlarm()
            return START_NOT_STICKY
        }

        val alarm = intent?.let { AlarmIntents.read(it) }
        if (alarm == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (currentAlarm?.id == alarm.id && (player != null || fallbackRingtone != null)) {
            return START_NOT_STICKY
        }

        currentAlarm = alarm

        if (shouldRespectSilent() && SilentMode.isOn(this)) {
            Log.i(TAG, "Alarm skipped, device is quiet: ${SilentMode.read(this)}")
            // Started with startForegroundService(), so a foreground notification must be
            // posted before stopping even when the alarm itself is skipped.
            startForeground(
                Notifications.ID_ALARM_SERVICE,
                Notifications.alarmServiceNotification(this, alarm)
            )
            Notifications.notifyAlarmSuppressed(this, alarm)
            stopAlarm()
            return START_NOT_STICKY
        }

        _activeAlarm.value = alarm
        startForeground(Notifications.ID_ALARM_SERVICE, Notifications.alarmServiceNotification(this, alarm))
        if (alarm.intervalMinutes > 0) {
            volumeHandler.postDelayed({
                val manager = getSystemService(NotificationManager::class.java)
                runCatching { manager?.cancel(Notifications.ID_ALARM_SERVICE) }
            }, Notifications.DEFAULT_AUTO_DISMISS_MS)
        }
        startRinging(alarm)
        if (alarm.intervalMinutes == 0) {
            wakeScreenBriefly()
            AlarmActivity.launch(this, alarm)
        }
        return START_NOT_STICKY
    }

    private fun startRinging(alarm: Alarm) {
        if (shouldRespectSilent() && SilentMode.isOn(this)) {
            stopAlarm()
            return
        }
        if (shouldRespectSilent()) {
            registerQuietModeReceiver()
            if (SilentMode.isOn(this)) {
                stopAlarm()
                return
            }
        }
        stopSound()
        acquireWakeLock()
        playTone(alarm)
        if (alarm.vibrate) startVibration()
    }

    private fun registerQuietModeReceiver() {
        if (quietReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            quietModeReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        quietReceiverRegistered = true
    }

    private fun unregisterQuietModeReceiver() {
        if (!quietReceiverRegistered) return
        quietReceiverRegistered = false
        runCatching { unregisterReceiver(quietModeReceiver) }
    }

    private fun playTone(alarm: Alarm) {
        if (shouldRespectSilent() && SilentMode.isOn(this)) {
            Log.i(TAG, "Tone skipped, device is quiet: ${SilentMode.read(this)}")
            stopAlarm()
            return
        }

        val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val candidates = listOfNotNull(
            alarm.toneUri?.let(Uri::parse),
            fallbackUri
        ).distinct()
        if (candidates.isEmpty()) return

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        audioManager = getSystemService(AudioManager::class.java)
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .build()
        focusRequest = request
        runCatching { audioManager?.requestAudioFocus(request) }

        val mediaPlayer = MediaPlayer()

        var prepared = false
        if (com.saif.alarmtimer.data.AppRepository.isSalawatToneUri(alarm.toneUri)) {
            val ok = runCatching {
                mediaPlayer.reset()
                mediaPlayer.setAudioAttributes(attributes)
                resources.openRawResourceFd(com.saif.alarmtimer.R.raw.salawat_tone).use { afd ->
                    mediaPlayer.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
                mediaPlayer.prepare()
            }.isSuccess
            if (ok) {
                prepared = true
            }
        }
        if (!prepared) {
            for (candidate in candidates) {
                val ok = runCatching {
                    mediaPlayer.reset()
                    mediaPlayer.setAudioAttributes(attributes)
                    mediaPlayer.setDataSource(this, candidate)
                    mediaPlayer.prepare()
                }.isSuccess
                if (ok) {
                    prepared = true
                    break
                }
            }
        }

        if (!prepared) {
            releasePlayer(mediaPlayer)
            playFallbackRingtone(alarm)
            return
        }

        // The user can switch to silent while the tone is being decoded, so the state
        // is verified one last time right before the first frame is played.
        if (shouldRespectSilent() && SilentMode.isOn(this)) {
            Log.i(TAG, "Tone prepared but device is quiet: ${SilentMode.read(this)}")
            releasePlayer(mediaPlayer)
            abandonFocus()
            stopAlarm()
            return
        }

        if (alarm.gradualVolume) {
            mediaPlayer.setVolume(INITIAL_VOLUME, INITIAL_VOLUME)
        }
        val hasCustomEnd = alarm.toneEndSeconds > alarm.toneStartSeconds
        if (hasCustomEnd) {
            mediaPlayer.isLooping = false
        } else if (alarm.loopTone) {
            mediaPlayer.isLooping = true
        } else {
            mediaPlayer.isLooping = false
            mediaPlayer.setOnCompletionListener { finished ->
                if (player === finished) {
                    stopAlarm()
                }
            }
        }

        if (alarm.toneStartSeconds > 0) {
            runCatching { mediaPlayer.seekTo(alarm.toneStartSeconds * 1000) }
        }

        val started = runCatching { mediaPlayer.start() }.isSuccess
        if (started) {
            player = mediaPlayer
            if (alarm.gradualVolume) startVolumeRamp(mediaPlayer)

            if (hasCustomEnd) {
                val startMs = alarm.toneStartSeconds * 1000
                val segmentMs = (alarm.toneEndSeconds - alarm.toneStartSeconds) * 1000L
                val loopAction = object : Runnable {
                    override fun run() {
                        if (player === mediaPlayer) {
                            if (alarm.loopTone) {
                                runCatching { mediaPlayer.seekTo(startMs) }
                                volumeHandler.postDelayed(this, segmentMs)
                            } else {
                                stopAlarm()
                            }
                        }
                    }
                }
                volumeHandler.postDelayed(loopAction, segmentMs)
            }

            val ringDurationMs = if (alarm.ringDurationMinutes > 0) {
                alarm.ringDurationMinutes * 60_000L
            } else {
                MAX_RING_DURATION_MS
            }
            volumeHandler.postDelayed({
                if (player === mediaPlayer) {
                    stopAlarm()
                }
            }, ringDurationMs)
        } else {
            releasePlayer(mediaPlayer)
            abandonFocus()
        }
    }

    /**
     * Some tone URIs cannot be prepared by MediaPlayer (corrupt files, revoked content
     * permissions, vendor codecs). Ringtone is a second engine over the same stream, so
     * the alarm still makes a sound instead of staying silent for ten minutes.
     */
    private fun playFallbackRingtone(alarm: Alarm) {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val ringtone = uri?.let {
            runCatching { RingtoneManager.getRingtone(this, it) }.getOrNull()
        }
        if (ringtone == null) {
            Log.w(TAG, "No playable alarm tone")
            abandonFocus()
            return
        }
        ringtone.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ringtone.isLooping = alarm.loopTone
        }
        if (!runCatching { ringtone.play() }.isSuccess) {
            abandonFocus()
            return
        }
        fallbackRingtone = ringtone
        val ringDurationMs = if (alarm.ringDurationMinutes > 0) {
            alarm.ringDurationMinutes * 60_000L
        } else {
            MAX_RING_DURATION_MS
        }
        volumeHandler.postDelayed({
            if (fallbackRingtone === ringtone) stopAlarm()
        }, ringDurationMs)
    }

    private fun startVolumeRamp(instance: MediaPlayer) {        VOLUME_STEPS.forEachIndexed { index, volume ->
            volumeHandler.postDelayed({
                if (player === instance) {
                    runCatching { instance.setVolume(volume, volume) }
                }
            }, index * VOLUME_STEP_DELAY_MS)
        }
    }

    private fun abandonFocus() {
        focusRequest?.let { request ->
            runCatching { audioManager?.abandonAudioFocusRequest(request) }
        }
        focusRequest = null
    }

    private fun releasePlayer(instance: MediaPlayer?) {
        if (instance == null) return
        runCatching { instance.stop() }
        runCatching { instance.release() }
        if (player === instance) player = null
    }

    private fun startVibration() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        } ?: return
        this.vibrator = vibrator
        val pattern = longArrayOf(0, 700, 500, 700, 500)
        runCatching {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val powerManager = getSystemService(PowerManager::class.java)
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "AlarmTimer::AlarmService"
        ).apply {
            setReferenceCounted(false)
            acquire(15 * 60 * 1000L)
        }
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenBriefly() {
        runCatching {
            val powerManager = getSystemService(PowerManager::class.java) ?: return
            if (!powerManager.isInteractive) {
                val screenLock = powerManager.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "AlarmTimer::AlarmScreenWake"
                )
                screenLock.setReferenceCounted(false)
                screenLock.acquire(10_000L)
            }
        }
    }

    private fun stopSound() {
        volumeHandler.removeCallbacksAndMessages(null)
        val active = player
        player = null
        releasePlayer(active)
        fallbackRingtone?.let { runCatching { it.stop() } }
        fallbackRingtone = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        abandonFocus()
    }

    private fun stopAlarm() {
        stopSound()
        unregisterQuietModeReceiver()
        if (wakeLock?.isHeld == true) {
            runCatching { wakeLock?.release() }
        }
        wakeLock = null
        currentAlarm = null
        _activeAlarm.value = null
        sendBroadcast(Intent(ACTION_ALARM_STOPPED).setPackage(packageName))
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopSound()
        unregisterQuietModeReceiver()
        if (wakeLock?.isHeld == true) {
            runCatching { wakeLock?.release() }
        }
        wakeLock = null
        _activeAlarm.value = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AlarmTimer"
        const val ACTION_START = "com.saif.alarmtimer.action.ALARM_START"
        const val ACTION_STOP = "com.saif.alarmtimer.action.ALARM_STOP"
        const val ACTION_SNOOZE = "com.saif.alarmtimer.action.ALARM_SNOOZE"
        const val ACTION_ALARM_STOPPED = "com.saif.alarmtimer.action.ALARM_STOPPED"
        private const val INITIAL_VOLUME = 0.08f
        private const val VOLUME_STEP_DELAY_MS = 700L
        private const val MAX_RING_DURATION_MS = 10 * 60_000L
        private val VOLUME_STEPS = floatArrayOf(0.08f, 0.16f, 0.3f, 0.5f, 0.75f, 1f)

        private val _activeAlarm = MutableStateFlow<Alarm?>(null)
        val activeAlarm: StateFlow<Alarm?> = _activeAlarm.asStateFlow()

        fun start(context: Context, alarm: Alarm) {
            val intent = AlarmIntents.put(
                Intent(context, AlarmService::class.java).setAction(ACTION_START),
                alarm
            )
            ContextCompat.startForegroundService(context, intent)
        }
    }
}

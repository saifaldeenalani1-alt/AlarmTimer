package com.saif.alarmtimer.timer

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.OverlaySettings
import com.saif.alarmtimer.data.TimerMode
import com.saif.alarmtimer.util.Notifications
import com.saif.alarmtimer.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var overlay: OverlayController
    private var ticker: Job? = null
    private var settingsJob: Job? = null
    private var lastNotificationText: String? = null
    private var overlaySettings = OverlaySettings()
    private var lastOverlayCheck = 0L

    override fun onCreate() {
        super.onCreate()
        overlay = OverlayController(
            context = this,
            onToggle = { toggleFromOverlay() },
            onStop = { stopTimer() }
        )
        settingsJob = scope.launch {
            val repository = (application as AlarmApp).repository
            repository.data.collectLatest { data ->
                overlaySettings = data.settings.overlay
                val state = TimerEngine.state.value
                if (!overlaySettings.enabled) {
                    overlay.hide()
                } else if (state.isActive && !state.finished) {
                    overlay.show(overlaySettings, state)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground()
        when (intent?.action) {
            ACTION_START -> {
                val mode = runCatching {
                    TimerMode.valueOf(intent.getStringExtra(EXTRA_MODE) ?: TimerMode.COUNTDOWN.name)
                }.getOrDefault(TimerMode.COUNTDOWN)
                val totalMs = intent.getLongExtra(EXTRA_TOTAL, 0L)
                TimerEngine.start(mode, totalMs)
                if (overlaySettings.enabled && overlay.canShow()) {
                    overlay.show(overlaySettings, TimerEngine.state.value)
                }
                startTicker()
            }
            ACTION_PAUSE -> {
                TimerEngine.pause()
                stopTicker()
                overlay.render(TimerEngine.state.value)
            }
            ACTION_RESUME -> {
                TimerEngine.resume()
                overlay.render(TimerEngine.state.value)
                startTicker()
            }
            ACTION_TOGGLE -> {
                if (TimerEngine.state.value.finished) {
                    stopTimer()
                    return START_NOT_STICKY
                }
                toggleFromOverlay()
            }
            ACTION_STOP -> {
                stopTimer()
                return START_NOT_STICKY
            }
        }
        updateNotification(force = true)
        return START_NOT_STICKY
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            var lastSecond = -1L
            while (isActive) {
                delay(100)
                TimerEngine.tick()
                val state = TimerEngine.state.value
                overlay.render(state)
                val second = state.displayMs / 1000L
                if (second != lastSecond) {
                    lastSecond = second
                    updateNotification()
                }
                val now = SystemClock.elapsedRealtime()
                if (now - lastOverlayCheck > 2000L) {
                    lastOverlayCheck = now
                    if (overlaySettings.enabled && !overlay.isVisible() &&
                        state.isActive && !state.finished && overlay.canShow()
                    ) {
                        overlay.show(overlaySettings, state)
                    }
                }
                if (state.finished) {
                    onFinished()
                    break
                }
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private fun toggleFromOverlay() {
        val state = TimerEngine.state.value
        when {
            state.running -> {
                TimerEngine.pause()
                stopTicker()
            }
            state.elapsedMs > 0L -> {
                TimerEngine.resume()
                startTicker()
            }
        }
        overlay.render(TimerEngine.state.value)
        updateNotification(force = true)
    }

    private fun ensureForeground() {
        val text = notificationText(TimerEngine.state.value)
        runCatching {
            startForeground(Notifications.ID_TIMER_SERVICE, Notifications.timerServiceNotification(this, text))
        }
        lastNotificationText = text
    }

    @SuppressLint("MissingPermission")
    private fun updateNotification(force: Boolean = false) {
        val text = notificationText(TimerEngine.state.value)
        if (!force && text == lastNotificationText) return
        lastNotificationText = text
        runCatching {
            NotificationManagerCompat.from(this)
                .notify(Notifications.ID_TIMER_SERVICE, Notifications.timerServiceNotification(this, text))
        }
    }

    private fun notificationText(state: TimerEngine.State): String {
        return when {
            state.finished -> getString(R.string.timer_finished)
            state.isActive -> TimeUtils.formatDuration(state.displayMs)
            else -> getString(R.string.timer_ready)
        }
    }

    @SuppressLint("MissingPermission")
    private fun onFinished() {
        stopTicker()
        overlay.hide()
        runCatching {
            NotificationManagerCompat.from(this)
                .notify(Notifications.ID_TIMER_FINISHED, Notifications.timerFinishedNotification(this))
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopTimer() {
        stopTicker()
        TimerEngine.reset()
        overlay.hide()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopTicker()
        settingsJob?.cancel()
        if (TimerEngine.state.value.running) {
            TimerEngine.pause()
        }
        overlay.hide()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.saif.alarmtimer.action.TIMER_START"
        const val ACTION_PAUSE = "com.saif.alarmtimer.action.TIMER_PAUSE"
        const val ACTION_RESUME = "com.saif.alarmtimer.action.TIMER_RESUME"
        const val ACTION_TOGGLE = "com.saif.alarmtimer.action.TIMER_TOGGLE"
        const val ACTION_STOP = "com.saif.alarmtimer.action.TIMER_STOP"

        const val EXTRA_MODE = "extra_timer_mode"
        const val EXTRA_TOTAL = "extra_timer_total"

        const val START_REQUEST_CODE = 4101

        fun start(context: Context, mode: TimerMode, totalMs: Long) {
            val intent = Intent(context, TimerService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_MODE, mode.name)
                .putExtra(EXTRA_TOTAL, totalMs)
            ContextCompat.startForegroundService(context, intent)
        }

        fun send(context: Context, action: String) {
            val intent = Intent(context, TimerService::class.java).setAction(action)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}

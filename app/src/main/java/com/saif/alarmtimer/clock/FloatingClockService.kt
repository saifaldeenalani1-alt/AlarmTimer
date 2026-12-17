package com.saif.alarmtimer.clock

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.MainActivity
import com.saif.alarmtimer.data.FloatingClockSettings
import com.saif.alarmtimer.util.Notifications
import com.saif.alarmtimer.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalTime

class FloatingClockService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var controller: FloatingClockController
    private var ticker: Job? = null
    private var settingsJob: Job? = null
    private var floatingClockSettings = FloatingClockSettings()
    private var lastNotificationText: String? = null

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        controller = FloatingClockController(
            context = this,
            onClick = {
                val intent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                startActivity(intent)
            },
            onStop = {
                stopFloatingClock()
            }
        )

        settingsJob = scope.launch {
            val repository = (application as AlarmApp).repository
            repository.data.collectLatest { data ->
                floatingClockSettings = data.settings.floatingClock
                if (!floatingClockSettings.enabled) {
                    stopFloatingClock()
                } else if (controller.canShow()) {
                    if (!controller.isVisible()) {
                        controller.show(floatingClockSettings)
                    } else {
                        controller.applySettings(floatingClockSettings)
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground()
        when (intent?.action) {
            ACTION_STOP -> {
                stopFloatingClock()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                if (controller.canShow()) {
                    controller.show(floatingClockSettings)
                }
                startTicker()
            }
            else -> {
                if (controller.canShow()) {
                    controller.show(floatingClockSettings)
                }
                startTicker()
            }
        }
        return START_STICKY
    }

    private fun ensureForeground() {
        val now = LocalTime.now()
        val text = TimeUtils.formatClock(now, floatingClockSettings.is24Hour, floatingClockSettings.showSeconds)
        val notification = Notifications.floatingClockNotification(this, text)
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                if (controller.isVisible()) {
                    controller.render()
                } else if (controller.canShow() && floatingClockSettings.enabled) {
                    controller.show(floatingClockSettings)
                }
                updateNotification()
                val nowMs = System.currentTimeMillis()
                val delayMs = 1000L - (nowMs % 1000L)
                delay(delayMs.coerceAtLeast(100L))
            }
        }
    }

    private fun updateNotification() {
        val now = LocalTime.now()
        val text = TimeUtils.formatClock(now, floatingClockSettings.is24Hour, floatingClockSettings.showSeconds)
        if (text == lastNotificationText) return
        lastNotificationText = text
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        val notification = Notifications.floatingClockNotification(this, text)
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun stopFloatingClock() {
        ticker?.cancel()
        ticker = null
        controller.hide()
        scope.launch {
            val repository = (application as AlarmApp).repository
            repository.updateSettings { it.copy(floatingClock = it.floatingClock.copy(enabled = false)) }
            ServiceCompat.stopForeground(this@FloatingClockService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        ticker?.cancel()
        settingsJob?.cancel()
        controller.hide()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 4300
        const val ACTION_START = "com.saif.alarmtimer.action.FLOATING_CLOCK_START"
        const val ACTION_STOP = "com.saif.alarmtimer.action.FLOATING_CLOCK_STOP"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> get() = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, FloatingClockService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingClockService::class.java).setAction(ACTION_STOP)
            ContextCompat.startForegroundService(context, intent)
        }

        fun toggle(context: Context, enable: Boolean) {
            if (enable) {
                start(context)
            } else {
                stop(context)
            }
        }
    }
}

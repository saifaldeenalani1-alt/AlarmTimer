package com.saif.alarmtimer.timer

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.data.TimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class NotificationTriggerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastTriggerSignature: String? = null
    private var lastTriggerTimeMs: Long = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotification = sbn ?: return
        val packageName = statusBarNotification.packageName ?: return
        if (packageName == applicationContext.packageName) return

        val extras = statusBarNotification.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val body = listOf(text, bigText, subText)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")

        scope.launch {
            val data = runCatching {
                (applicationContext as AlarmApp).repository.current()
            }.getOrNull() ?: return@launch

            val autoTimer = data.settings.autoTimer
            val match = AutoTimerMatcher.findMatch(
                settings = autoTimer,
                selfPackageName = applicationContext.packageName,
                sourcePackageName = packageName,
                title = title,
                body = body
            ) ?: return@launch

            val now = System.currentTimeMillis()
            val signature = "${statusBarNotification.key}|$title|$body"
            if (signature == lastTriggerSignature && (now - lastTriggerTimeMs) < 2000L) {
                return@launch
            }
            lastTriggerSignature = signature
            lastTriggerTimeMs = now

            if (!autoTimer.restartIfRunning && TimerEngine.state.value.running) {
                return@launch
            }

            launchTimer(applicationContext, TimerMode.COUNTDOWN, match.durationMs)
        }
    }

    /**
     * Starts the overlay timer, falling back to the alarm manager when the system
     * refuses a foreground-service start from this background context (Android 12+).
     */
    private fun launchTimer(context: Context, mode: TimerMode, totalMs: Long) {
        runCatching { TimerService.start(context, mode, totalMs) }
            .onFailure {
                val intent = Intent(context, TimerService::class.java)
                    .setAction(TimerService.ACTION_START)
                    .putExtra(TimerService.EXTRA_MODE, mode.name)
                    .putExtra(TimerService.EXTRA_TOTAL, totalMs)
                val pendingIntent = PendingIntent.getService(
                    context,
                    TimerService.START_REQUEST_CODE,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    SystemClock.elapsedRealtime() + 60_000L,
                    pendingIntent
                )
            }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun isAccessGranted(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
    }
}

package com.saif.alarmtimer.timer

import android.app.Notification
import android.content.Context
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

            TimerService.start(
                context = applicationContext,
                mode = TimerMode.COUNTDOWN,
                totalMs = match.durationMs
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

package com.saif.alarmtimer.timer

import android.app.Notification
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.OverlaySettings
import com.saif.alarmtimer.data.TimerMode
import com.saif.alarmtimer.util.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationTriggerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastTriggerSignature: String? = null
    private var lastTriggerTimeMs: Long = 0L

    // In-process fallback host, used when the system refuses to start TimerService from here.
    private var hostOverlay: OverlayController? = null
    private var hostTicker: Job? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        Log.i(TAG, "listener connected")
        AutoTimerLog.add(applicationContext, "Listener connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        Log.w(TAG, "listener disconnected")
        AutoTimerLog.add(applicationContext, "Listener disconnected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotification = sbn ?: return
        val packageName = statusBarNotification.packageName ?: return
        if (packageName == applicationContext.packageName) return

        val notification = statusBarNotification.notification ?: return
        val extras = notification.extras ?: Bundle.EMPTY
        val title = listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString(),
            extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
        ).filterNotNull().filter { it.isNotBlank() }.distinct().joinToString("\n")

        val bodyParts = mutableListOf<String>()
        extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.let { bodyParts.add(it) }
        extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.let { bodyParts.add(it) }
        extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.let { bodyParts.add(it) }
        extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()?.let { bodyParts.add(it) }
        extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.let { bodyParts.add(it) }
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { line ->
            line?.toString()?.let { bodyParts.add(it) }
        }
        extractMessagingTexts(extras, bodyParts)
        notification.tickerText?.toString()?.let { bodyParts.add(it) }

        val body = bodyParts
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString("\n")

        Log.d(TAG, "onNotificationPosted: pkg=$packageName, title=$title, body=$body")

        scope.launch {
            val appContext = applicationContext
            val data = runCatching {
                (appContext as AlarmApp).repository.current()
            }.getOrNull() ?: return@launch

            val autoTimer = data.settings.autoTimer
            if (!autoTimer.enabled) {
                Log.d(TAG, "AutoTimer is disabled in settings, ignoring notification")
                return@launch
            }

            val match = AutoTimerMatcher.findMatch(
                settings = autoTimer,
                selfPackageName = appContext.packageName,
                sourcePackageName = packageName,
                title = title,
                body = body
            )
            if (match == null) {
                // Log if this package was targeted or if any active rule targets any package
                val targeted = autoTimer.rules.any {
                    it.enabled && (it.packageName.isBlank() || it.packageName.trim().equals(packageName.trim(), ignoreCase = true))
                }
                if (targeted) {
                    AutoTimerLog.add(appContext, "No match: $packageName | $title | $body")
                }
                return@launch
            }

            val now = System.currentTimeMillis()
            val signature = "${statusBarNotification.key}|$title|$body"
            if (signature == lastTriggerSignature && (now - lastTriggerTimeMs) < 2000L) {
                return@launch
            }
            lastTriggerSignature = signature
            lastTriggerTimeMs = now

            if (!autoTimer.restartIfRunning && AutoTimerEngine.state.value.running) {
                AutoTimerLog.add(appContext, "Skipped: auto timer already running")
                return@launch
            }

            AutoTimerLog.add(appContext, "Matched $packageName, ${match.durationMs / 1000}s")
            startTimer(
                context = appContext,
                totalMs = match.durationMs,
                overlaySettings = data.settings.overlay,
                alertEnabled = match.rule.alertEnabled,
                badgeSymbol = match.rule.badgeSymbol,
                badgeColor = match.rule.badgeColor
            )
        }
    }

    private suspend fun startTimer(
        context: Context,
        totalMs: Long,
        overlaySettings: OverlaySettings,
        alertEnabled: Boolean,
        badgeSymbol: String,
        badgeColor: Long
    ) {
        val prevToken = AutoTimerEngine.state.value.startToken
        val serviceError = runCatching {
            TimerService.start(
                context = context,
                mode = TimerMode.COUNTDOWN,
                totalMs = totalMs,
                isAuto = true,
                alertEnabled = alertEnabled,
                autoBadgeSymbol = badgeSymbol,
                autoBadgeColor = badgeColor
            )
        }.exceptionOrNull()

        if (serviceError == null) {
            // Verify TimerService actually started THIS new auto timer
            delay(250)
            if (AutoTimerEngine.state.value.startToken != prevToken) {
                withContext(Dispatchers.Main) {
                    hostTicker?.cancel()
                    hostOverlay?.hide()
                    hostOverlay = null
                }
                AutoTimerLog.add(context, "Auto timer started via service")
                return
            }
            AutoTimerLog.add(context, "Service did not start, using in-process host")
        } else {
            Log.w(TAG, "TimerService start refused", serviceError)
            AutoTimerLog.add(context, "Service start refused: ${serviceError.javaClass.simpleName}")
        }

        withContext(Dispatchers.Main) {
            runInProcess(context, totalMs, overlaySettings, alertEnabled, badgeSymbol, badgeColor)
        }
    }

    private fun runInProcess(
        context: Context,
        totalMs: Long,
        overlaySettings: OverlaySettings,
        alertEnabled: Boolean,
        badgeSymbol: String,
        badgeColor: Long
    ) {
        hostTicker?.cancel()
        hostOverlay?.hide()

        AutoTimerEngine.start(
            totalMs = totalMs,
            alertEnabled = alertEnabled,
            badgeSymbol = badgeSymbol,
            badgeColor = badgeColor
        )
        val overlay = OverlayController(
            context = this,
            onToggle = { /* Auto timer cannot be paused */ },
            onStop = {
                AutoTimerEngine.reset()
                hostTicker?.cancel()
                hostOverlay?.hide()
                hostOverlay = null
            },
            initialYOffsetDp = 112
        )
        hostOverlay = overlay

        if (!overlaySettings.enabled) {
            AutoTimerLog.add(context, "Floating timer is disabled in settings")
        } else if (!overlay.canShow()) {
            AutoTimerLog.add(context, "Overlay permission missing")
        } else {
            with(AutoTimerEngine) {
                overlay.show(overlaySettings, AutoTimerEngine.state.value.asOverlayState())
            }
        }

        hostTicker = mainScope.launch {
            while (isActive) {
                delay(100)
                AutoTimerEngine.tick()
                val state = AutoTimerEngine.state.value
                with(AutoTimerEngine) {
                    overlay.render(state.asOverlayState())
                }
                if (state.finished) {
                    overlay.hide()
                    hostOverlay = null
                    if (state.alertEnabled) {
                        TimerService.startAlert(context, context.getString(R.string.timer_notification_title))
                    } else {
                        Notifications.postTimerFinished(context)
                    }
                    AutoTimerLog.add(context, "Auto timer finished (in-process host)")
                    break
                }
            }
        }
        AutoTimerLog.add(context, "Auto timer started (in-process host)")
    }

    private fun extractMessagingTexts(extras: Bundle, out: MutableList<String>) {
        @Suppress("DEPRECATION")
        val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        messages?.forEach { item ->
            val bundle = item as? Bundle ?: return@forEach
            bundle.getCharSequence("text")?.toString()?.let { out.add(it) }
            bundle.getCharSequence("sender")?.toString()?.let { out.add(it) }
        }

        @Suppress("DEPRECATION")
        val historic = extras.getParcelableArray(Notification.EXTRA_HISTORIC_MESSAGES)
        historic?.forEach { item ->
            val bundle = item as? Bundle ?: return@forEach
            bundle.getCharSequence("text")?.toString()?.let { out.add(it) }
            bundle.getCharSequence("sender")?.toString()?.let { out.add(it) }
        }
    }

    override fun onDestroy() {
        _isConnected.value = false
        hostTicker?.cancel()
        hostOverlay?.hide()
        scope.cancel()
        mainScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AutoTimer"

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isAccessGranted(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)

        fun ensureBound(context: Context) {
            if (!isAccessGranted(context)) return
            runCatching {
                requestRebind(
                    android.content.ComponentName(context, NotificationTriggerService::class.java)
                )
            }
        }
    }
}

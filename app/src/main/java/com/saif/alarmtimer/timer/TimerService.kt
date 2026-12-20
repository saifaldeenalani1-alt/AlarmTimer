package com.saif.alarmtimer.timer

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
    private lateinit var autoOverlay: OverlayController
    private var ticker: Job? = null
    private var settingsJob: Job? = null
    private var lastNotificationText: String? = null
    private var overlaySettings = OverlaySettings()
    private var lastOverlayCheck = 0L
    private var shouldShowOverlayForThisTimer = true
    private var lastRecordedTaskToken = -1L
    private var lastPersistedPomodoroToken = -1L
    private var primaryFinishHandledToken = -1L
    private var autoFinishHandledToken = -1L

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val state = TimerEngine.state.value
            val autoState = AutoTimerEngine.state.value
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> {
                    if (isLocked()) {
                        overlay.hide()
                        autoOverlay.hide()
                        maybeShowOnLockScreen()
                    } else {
                        if (canShowFloatingPill() && state.isActive && !state.finished) {
                            overlay.show(overlaySettings, state)
                        }
                        if (canShowAutoFloatingPill() && autoState.isActive && !autoState.finished) {
                            with(AutoTimerEngine) {
                                autoOverlay.show(overlaySettings, autoState.asOverlayState())
                            }
                        }
                    }
                }
                Intent.ACTION_SCREEN_OFF -> {
                    overlay.hide()
                    autoOverlay.hide()
                    val anyActive = (state.isActive || state.isAlerting) || (autoState.isActive || autoState.isAlerting)
                    if (overlaySettings.enabled && overlaySettings.showOnLockScreen && anyActive) {
                        TimerLockScreenActivity.launch(this@TimerService)
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    if (canShowFloatingPill() && state.isActive && !state.finished) {
                        overlay.show(overlaySettings, state)
                    }
                    if (canShowAutoFloatingPill() && autoState.isActive && !autoState.finished) {
                        with(AutoTimerEngine) {
                            autoOverlay.show(overlaySettings, autoState.asOverlayState())
                        }
                    }
                }
            }
        }
    }

    private fun isLocked(): Boolean =
        getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

    private fun canShowFloatingPill(): Boolean =
        overlaySettings.enabled && shouldShowOverlayForThisTimer && !isLocked() && overlay.canShow()

    private fun canShowAutoFloatingPill(): Boolean =
        overlaySettings.enabled && !isLocked() && autoOverlay.canShow()

    private fun maybeShowOnLockScreen() {
        val state = TimerEngine.state.value
        val autoState = AutoTimerEngine.state.value
        val primaryEligible = shouldShowOverlayForThisTimer && (state.isActive || state.isAlerting)
        val autoEligible = autoState.isActive || autoState.isAlerting
        if (!overlaySettings.enabled || !overlaySettings.showOnLockScreen) return
        if (!primaryEligible && !autoEligible) return
        if (isLocked()) {
            overlay.hide()
            autoOverlay.hide()
            TimerLockScreenActivity.launch(this)
        }
    }

    override fun onCreate() {
        super.onCreate()
        _isRunning = true
        overlay = OverlayController(
            context = this,
            onToggle = { toggleFromOverlay() },
            onStop = { stopTimer(recordTask = true) },
            onAlertTap = { handleOverlayAlertTap() },
            initialYOffsetDp = 56
        )
        autoOverlay = OverlayController(
            context = this,
            onToggle = { /* Auto timer cannot be paused */ },
            onStop = { stopAutoTimer() },
            onAlertTap = { stopAutoTimer() },
            initialYOffsetDp = 112
        )
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenStateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        settingsJob = scope.launch {
            val repository = (application as AlarmApp).repository
            repository.data.collectLatest { data ->
                overlaySettings = data.settings.overlay
                val state = TimerEngine.state.value
                val autoState = AutoTimerEngine.state.value
                if (!canShowFloatingPill()) {
                    overlay.hide()
                } else if (state.isActive && !state.finished) {
                    overlay.show(overlaySettings, state)
                }
                if (!canShowAutoFloatingPill()) {
                    autoOverlay.hide()
                } else if (autoState.isActive && !autoState.finished) {
                    with(AutoTimerEngine) {
                        autoOverlay.show(overlaySettings, autoState.asOverlayState())
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground()
        when (intent?.action) {
            ACTION_START -> {
                val isAuto = intent.getBooleanExtra(EXTRA_IS_AUTO, false)
                val totalMs = intent.getLongExtra(EXTRA_TOTAL, 0L)
                val alertEnabled = intent.getBooleanExtra(EXTRA_ALERT_ENABLED, true)

                if (isAuto) {
                    // Start Auto Timer in its own isolated engine & overlay — NEVER collides with Primary timer!
                    val badgeSymbol = intent.getStringExtra(EXTRA_AUTO_BADGE_SYMBOL) ?: "⚡"
                    val badgeColor = intent.getLongExtra(EXTRA_AUTO_BADGE_COLOR, 0xFF00E5FF)
                    AutoTimerEngine.start(
                        totalMs = totalMs,
                        alertEnabled = alertEnabled,
                        badgeSymbol = badgeSymbol,
                        badgeColor = badgeColor
                    )
                    if (canShowAutoFloatingPill()) {
                        with(AutoTimerEngine) {
                            autoOverlay.show(overlaySettings, AutoTimerEngine.state.value.asOverlayState())
                        }
                    } else {
                        autoOverlay.hide()
                        maybeShowOnLockScreen()
                    }
                    startTicker()
                } else {
                    // Primary timer (Manual / Pomodoro / Task): save any previous task session before replacing
                    recordTaskProgressIfNeeded(TimerEngine.state.value)
                    TimerAlertPlayer.stop()

                    val mode = runCatching {
                        TimerMode.valueOf(intent.getStringExtra(EXTRA_MODE) ?: TimerMode.COUNTDOWN.name)
                    }.getOrDefault(TimerMode.COUNTDOWN)
                    val allowOverlay = intent.getBooleanExtra(EXTRA_OVERLAY_ENABLED, true)
                    val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                    val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE)
                    val taskIcon = intent.getStringExtra(EXTRA_TASK_ICON) ?: "📚"
                    val taskColor = intent.getLongExtra(EXTRA_TASK_COLOR, 0xFF3B82F6)
                    val stage = runCatching {
                        com.saif.alarmtimer.data.PomodoroStage.valueOf(
                            intent.getStringExtra(EXTRA_STAGE) ?: com.saif.alarmtimer.data.PomodoroStage.WORK.name
                        )
                    }.getOrDefault(com.saif.alarmtimer.data.PomodoroStage.WORK)
                    val cycle = intent.getIntExtra(EXTRA_CYCLE, 1)

                    shouldShowOverlayForThisTimer = allowOverlay

                    TimerEngine.start(
                        mode = mode,
                        totalMs = totalMs,
                        isAuto = false,
                        pomodoroStage = stage,
                        pomodoroCycle = cycle,
                        alertEnabled = alertEnabled,
                        taskId = taskId,
                        taskTitle = taskTitle,
                        taskIcon = taskIcon,
                        taskColor = taskColor
                    )
                    if (canShowFloatingPill()) {
                        overlay.show(overlaySettings, TimerEngine.state.value)
                    } else {
                        overlay.hide()
                        maybeShowOnLockScreen()
                    }
                    if (taskId != null) {
                        notifyTaskWidgets()
                    }
                    startTicker()
                }
            }
            ACTION_POMODORO_NEXT -> {
                advanceToNextPomodoroStage()
                return START_NOT_STICKY
            }
            ACTION_ALERT_ONLY -> {
                val title = intent.getStringExtra(EXTRA_ALERT_TITLE)
                TimerEngine.setAlerting(true, title)
                onFinished()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                if (!TimerEngine.state.value.isAuto) {
                    TimerEngine.pause()
                    stopTickerIfBothIdle()
                    overlay.render(TimerEngine.state.value)
                    if (TimerEngine.state.value.taskId != null) notifyTaskWidgets()
                }
            }
            ACTION_RESUME -> {
                TimerEngine.resume()
                overlay.render(TimerEngine.state.value)
                if (TimerEngine.state.value.taskId != null) notifyTaskWidgets()
                startTicker()
            }
            ACTION_TOGGLE -> {
                val current = TimerEngine.state.value
                if (current.finished) {
                    if (current.mode == TimerMode.POMODORO && current.isAlerting) {
                        advanceToNextPomodoroStage()
                    } else {
                        stopTimer(recordTask = true)
                    }
                    return START_NOT_STICKY
                }
                if (!current.isAuto) {
                    toggleFromOverlay()
                }
            }
            ACTION_STOP -> {
                stopTimer(recordTask = true)
                return START_NOT_STICKY
            }
            ACTION_DISCARD -> {
                stopTimer(recordTask = false)
                return START_NOT_STICKY
            }
            ACTION_STOP_AUTO -> {
                stopAutoTimer()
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
                AutoTimerEngine.tick()

                val state = TimerEngine.state.value
                val autoState = AutoTimerEngine.state.value

                if (state.isActive || state.finished) {
                    overlay.render(state)
                }
                if (autoState.isActive || autoState.finished) {
                    with(AutoTimerEngine) {
                        autoOverlay.render(autoState.asOverlayState())
                    }
                }

                val combinedSecond = (state.displayMs / 1000L) xor ((autoState.displayMs / 1000L) shl 20)
                if (combinedSecond != lastSecond) {
                    lastSecond = combinedSecond
                    updateNotification()
                }

                val now = SystemClock.elapsedRealtime()
                if (now - lastOverlayCheck > 2000L) {
                    lastOverlayCheck = now
                    if (canShowFloatingPill() && !overlay.isVisible() &&
                        state.isActive && !state.finished
                    ) {
                        overlay.show(overlaySettings, state)
                    } else if (isLocked() && overlay.isVisible()) {
                        overlay.hide()
                    }
                    if (canShowAutoFloatingPill() && !autoOverlay.isVisible() &&
                        autoState.isActive && !autoState.finished
                    ) {
                        with(AutoTimerEngine) {
                            autoOverlay.show(overlaySettings, autoState.asOverlayState())
                        }
                    } else if (isLocked() && autoOverlay.isVisible()) {
                        autoOverlay.hide()
                    }
                }

                if (state.finished && state.startToken != primaryFinishHandledToken) {
                    primaryFinishHandledToken = state.startToken
                    onFinished()
                }
                if (autoState.finished && autoState.startToken != autoFinishHandledToken) {
                    autoFinishHandledToken = autoState.startToken
                    onAutoFinished()
                }

                if (!TimerEngine.state.value.running && !AutoTimerEngine.state.value.running) {
                    break
                }
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private fun stopTickerIfBothIdle() {
        if (!TimerEngine.state.value.running && !AutoTimerEngine.state.value.running) {
            stopTicker()
        }
    }

    private fun toggleFromOverlay() {
        val state = TimerEngine.state.value
        if (state.isAuto) return
        when {
            state.running -> {
                TimerEngine.pause()
                stopTickerIfBothIdle()
            }
            state.elapsedMs > 0L -> {
                TimerEngine.resume()
                startTicker()
            }
        }
        overlay.render(TimerEngine.state.value)
        if (state.taskId != null) notifyTaskWidgets()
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
        val autoState = AutoTimerEngine.state.value
        val primaryPart = when {
            state.isAlerting -> state.alertTitle ?: getString(R.string.timer_notification_title)
            state.finished -> getString(R.string.timer_finished)
            state.mode == TimerMode.POMODORO && state.isActive -> {
                val stageLabel = when (state.pomodoroStage) {
                    com.saif.alarmtimer.data.PomodoroStage.WORK -> getString(R.string.pomodoro_stage_work)
                    com.saif.alarmtimer.data.PomodoroStage.SHORT_BREAK -> getString(R.string.pomodoro_stage_short_break)
                    com.saif.alarmtimer.data.PomodoroStage.LONG_BREAK -> getString(R.string.pomodoro_stage_long_break)
                }
                if (state.taskId != null && !state.taskTitle.isNullOrBlank()) {
                    "${state.taskIcon} ${state.taskTitle} · $stageLabel (${state.pomodoroCycle}) · ${TimeUtils.formatDuration(state.displayMs)}"
                } else {
                    "$stageLabel (${state.pomodoroCycle}) · ${TimeUtils.formatDuration(state.displayMs)}"
                }
            }
            state.taskId != null && state.isActive -> "${state.taskIcon} ${state.taskTitle.orEmpty()} · ${TimeUtils.formatDuration(state.displayMs)}"
            state.isActive -> TimeUtils.formatDuration(state.displayMs)
            else -> null
        }
        val autoPart = if (autoState.isActive || autoState.isAlerting) {
            "${autoState.badgeSymbol} ${TimeUtils.formatDuration(autoState.displayMs)}"
        } else null

        return when {
            primaryPart != null && autoPart != null -> "$primaryPart  |  $autoPart"
            primaryPart != null -> primaryPart
            autoPart != null -> autoPart
            else -> getString(R.string.timer_ready)
        }
    }

    private fun handleOverlayAlertTap() {
        val state = TimerEngine.state.value
        if (state.mode == TimerMode.POMODORO && state.isAlerting) {
            advanceToNextPomodoroStage()
        } else {
            stopTimer()
        }
    }

    private fun recordTaskProgressIfNeeded(state: TimerEngine.State) {
        val taskId = state.taskId ?: return
        // Exclude Pomodoro break stages from task completion duration
        if (!state.countsTowardTask) return
        if (state.startToken == 0L || state.startToken == lastRecordedTaskToken) return
        val elapsed = state.elapsedMs
        if (elapsed < 5_000L) return
        lastRecordedTaskToken = state.startToken
        val perDay = state.elapsedByDate.filterValues { it >= 1_000L }
        val app = application as AlarmApp
        scope.launch {
            runCatching {
                if (perDay.isNotEmpty()) {
                    perDay.forEach { (dateIso, ms) ->
                        app.repository.recordTaskSession(taskId = taskId, durationMs = ms, dateIso = dateIso)
                    }
                } else {
                    app.repository.recordTaskSession(taskId = taskId, durationMs = elapsed)
                }
            }
        }
    }

    private suspend fun persistPomodoroCompletion(state: TimerEngine.State): Triple<com.saif.alarmtimer.data.PomodoroStage, Int, com.saif.alarmtimer.data.PomodoroSettings>? {
        if (state.mode != TimerMode.POMODORO) return null
        // Task Pomodoro is completely independent of standalone Pomodoro settings
        if (state.taskId != null) return null
        val app = application as AlarmApp
        val currentSettings = runCatching { app.repository.current().settings.pomodoro }.getOrNull()
            ?: return null
        val (nextStage, nextCycle) = getNextPomodoroStage(state.pomodoroStage, state.pomodoroCycle, currentSettings.cyclesBeforeLongBreak)

        if (state.startToken != 0L && state.startToken != lastPersistedPomodoroToken) {
            lastPersistedPomodoroToken = state.startToken
            val todayIso = java.time.LocalDate.now().toString()
            val isWorkFinished = state.pomodoroStage == com.saif.alarmtimer.data.PomodoroStage.WORK
            runCatching {
                app.repository.updateSettings { s ->
                    val p = s.pomodoro
                    val baseToday = if (p.completedWorkSessionsDate == todayIso) p.completedWorkSessionsToday else 0
                    s.copy(
                        pomodoro = p.copy(
                            currentStage = nextStage,
                            currentCycle = nextCycle,
                            completedWorkSessionsToday = if (isWorkFinished) baseToday + 1 else baseToday,
                            completedWorkSessionsDate = todayIso,
                            totalCompletedWorkSessions = if (isWorkFinished) p.totalCompletedWorkSessions + 1 else p.totalCompletedWorkSessions
                        )
                    )
                }
            }
        }
        val updatedSettings = runCatching { app.repository.current().settings.pomodoro }.getOrDefault(currentSettings)
        return Triple(nextStage, nextCycle, updatedSettings)
    }

    private fun advanceToNextPomodoroStage() {
        TimerAlertPlayer.stop()
        val state = TimerEngine.state.value
        scope.launch {
            val app = application as AlarmApp
            val taskId = state.taskId
            if (taskId != null) {
                val data = runCatching { app.repository.current() }.getOrNull()
                val task = data?.timedTasks?.firstOrNull { it.id == taskId }
                if (task == null) {
                    stopTimer(recordTask = false)
                    return@launch
                }
                val (nextStage, nextCycle) = getNextPomodoroStage(
                    stage = state.pomodoroStage,
                    cycle = state.pomodoroCycle,
                    cyclesBeforeLongBreak = task.pomodoroCyclesBeforeLongBreak
                )
                val nextMs = when (nextStage) {
                    com.saif.alarmtimer.data.PomodoroStage.WORK -> task.pomodoroWorkMinutes * 60_000L
                    com.saif.alarmtimer.data.PomodoroStage.SHORT_BREAK -> task.pomodoroShortBreakMinutes * 60_000L
                    com.saif.alarmtimer.data.PomodoroStage.LONG_BREAK -> task.pomodoroLongBreakMinutes * 60_000L
                }
                startTask(
                    context = this@TimerService,
                    taskId = task.id,
                    taskTitle = task.title,
                    taskIcon = task.icon,
                    taskColor = task.colorHex,
                    mode = TimerMode.POMODORO,
                    totalMs = nextMs,
                    alertEnabled = task.alertEnabled,
                    overlayEnabled = data.settings.overlay.enabled,
                    stage = nextStage,
                    cycle = nextCycle,
                    triggerLaunchAction = false
                )
                return@launch
            }

            val result = persistPomodoroCompletion(state)
            val settings = result?.third
                ?: runCatching { app.repository.current().settings.pomodoro }.getOrNull()
                ?: com.saif.alarmtimer.data.PomodoroSettings()
            val nextStage = result?.first ?: settings.currentStage
            val nextCycle = result?.second ?: settings.currentCycle
            val nextMs = when (nextStage) {
                com.saif.alarmtimer.data.PomodoroStage.WORK -> settings.workMinutes * 60_000L
                com.saif.alarmtimer.data.PomodoroStage.SHORT_BREAK -> settings.shortBreakMinutes * 60_000L
                com.saif.alarmtimer.data.PomodoroStage.LONG_BREAK -> settings.longBreakMinutes * 60_000L
            }
            startPomodoro(
                context = this@TimerService,
                stage = nextStage,
                totalMs = nextMs,
                cycle = nextCycle,
                alertEnabled = settings.alertEnabled,
                overlayEnabled = settings.floatingTimerEnabled
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun onFinished() {
        stopTickerIfBothIdle()
        val state = TimerEngine.state.value

        // Record task session progress immediately when a task countdown completes
        recordTaskProgressIfNeeded(state)

        val (alertTitle, alertText) = if (state.mode == TimerMode.POMODORO) {
            val taskPrefix = if (state.taskId != null && !state.taskTitle.isNullOrBlank()) {
                "${state.taskIcon} ${state.taskTitle} · "
            } else ""
            when (state.pomodoroStage) {
                com.saif.alarmtimer.data.PomodoroStage.WORK -> Pair(
                    taskPrefix + getString(R.string.pomodoro_work_finished),
                    getString(R.string.pomodoro_start_break)
                )
                com.saif.alarmtimer.data.PomodoroStage.SHORT_BREAK,
                com.saif.alarmtimer.data.PomodoroStage.LONG_BREAK -> Pair(
                    taskPrefix + getString(R.string.pomodoro_break_finished),
                    getString(R.string.pomodoro_start_work)
                )
            }
        } else if (state.taskId != null && !state.taskTitle.isNullOrBlank()) {
            Pair(
                "${state.taskIcon} ${state.taskTitle}",
                getString(R.string.timer_notification_text)
            )
        } else {
            Pair(
                getString(R.string.timer_notification_title),
                getString(R.string.timer_notification_text)
            )
        }

        if (!state.alertEnabled) {
            // Alert is disabled for this timer: post quiet finish notification and do not play sound / vibration
            Notifications.postTimerFinished(this)
            overlay.render(state)

            scope.launch {
                val app = application as AlarmApp
                if (state.mode == TimerMode.POMODORO && state.taskId != null) {
                    val task = runCatching { app.repository.current().timedTasks.firstOrNull { it.id == state.taskId } }.getOrNull()
                    if (task?.pomodoroAutoStartNext == true) {
                        delay(1000)
                        advanceToNextPomodoroStage()
                    } else {
                        stopTimer()
                    }
                    return@launch
                }
                val pomodoroResult = persistPomodoroCompletion(state)
                if (state.mode == TimerMode.POMODORO && pomodoroResult != null && pomodoroResult.third.autoStartNext) {
                    delay(1000)
                    val (nextStage, nextCycle, pomodoroSettings) = pomodoroResult
                    val nextMs = when (nextStage) {
                        com.saif.alarmtimer.data.PomodoroStage.WORK -> pomodoroSettings.workMinutes * 60_000L
                        com.saif.alarmtimer.data.PomodoroStage.SHORT_BREAK -> pomodoroSettings.shortBreakMinutes * 60_000L
                        com.saif.alarmtimer.data.PomodoroStage.LONG_BREAK -> pomodoroSettings.longBreakMinutes * 60_000L
                    }
                    startPomodoro(
                        context = this@TimerService,
                        stage = nextStage,
                        totalMs = nextMs,
                        cycle = nextCycle,
                        alertEnabled = pomodoroSettings.alertEnabled,
                        overlayEnabled = pomodoroSettings.floatingTimerEnabled
                    )
                } else {
                    stopTimer()
                }
            }
            return
        }

        TimerEngine.setAlerting(true, alertTitle)

        // Post high-priority heads-up alert notification with dismiss action
        val alertNotification = Notifications.timerAlertNotification(
            context = this,
            title = alertTitle,
            text = alertText
        )
        runCatching {
            startForeground(Notifications.ID_TIMER_SERVICE, alertNotification)
        }

        overlay.render(TimerEngine.state.value)
        if (state.taskId != null) notifyTaskWidgets()
        maybeShowOnLockScreen()

        // Persist Pomodoro completion immediately so progress is never lost, then play alert
        val app = application as AlarmApp
        scope.launch {
            val pomodoroResult = persistPomodoroCompletion(state)
            val data = runCatching { app.repository.current() }.getOrNull()
            val taskAutoNext = if (state.mode == TimerMode.POMODORO && state.taskId != null) {
                data?.timedTasks?.firstOrNull { it.id == state.taskId }?.pomodoroAutoStartNext == true
            } else false
            val alertSettings = data?.settings?.timerAlert ?: com.saif.alarmtimer.data.TimerAlertSettings()

            TimerAlertPlayer.start(this@TimerService, alertSettings) {
                val shouldAutoAdvance = state.mode == TimerMode.POMODORO &&
                    (taskAutoNext || pomodoroResult?.third?.autoStartNext == true)
                if (shouldAutoAdvance) {
                    advanceToNextPomodoroStage()
                } else {
                    stopTimer()
                }
            }
        }
    }

    private fun getNextPomodoroStage(
        stage: com.saif.alarmtimer.data.PomodoroStage,
        cycle: Int,
        cyclesBeforeLongBreak: Int
    ): Pair<com.saif.alarmtimer.data.PomodoroStage, Int> {
        val safeCycles = cyclesBeforeLongBreak.coerceAtLeast(1)
        return when (stage) {
            com.saif.alarmtimer.data.PomodoroStage.WORK -> {
                if (cycle >= safeCycles) {
                    Pair(com.saif.alarmtimer.data.PomodoroStage.LONG_BREAK, cycle)
                } else {
                    Pair(com.saif.alarmtimer.data.PomodoroStage.SHORT_BREAK, cycle)
                }
            }
            com.saif.alarmtimer.data.PomodoroStage.SHORT_BREAK -> {
                Pair(com.saif.alarmtimer.data.PomodoroStage.WORK, cycle + 1)
            }
            com.saif.alarmtimer.data.PomodoroStage.LONG_BREAK -> {
                Pair(com.saif.alarmtimer.data.PomodoroStage.WORK, 1)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun onAutoFinished() {
        stopTickerIfBothIdle()
        val autoState = AutoTimerEngine.state.value
        if (!autoState.alertEnabled) {
            Notifications.postTimerFinished(this)
            stopAutoTimer()
            return
        }

        AutoTimerEngine.setAlerting(true)
        with(AutoTimerEngine) {
            autoOverlay.render(AutoTimerEngine.state.value.asOverlayState())
        }

        val alertNotification = Notifications.timerAlertNotification(
            context = this,
            title = "${autoState.badgeSymbol} ${getString(R.string.timer_notification_title)}",
            text = getString(R.string.timer_notification_text)
        )
        runCatching {
            NotificationManagerCompat.from(this).notify(Notifications.ID_TIMER_FINISHED, alertNotification)
        }

        val app = application as AlarmApp
        scope.launch {
            val settings = runCatching { app.repository.current().settings }.getOrNull()
            val alertSettings = settings?.timerAlert ?: com.saif.alarmtimer.data.TimerAlertSettings()
            TimerAlertPlayer.start(this@TimerService, alertSettings) {
                stopAutoTimer()
            }
        }
    }

    private fun notifyTaskWidgets() {
        runCatching { com.saif.alarmtimer.widget.TaskWidgetProvider.updateAll(this) }
    }

    private fun stopTimer(recordTask: Boolean = true) {
        val current = TimerEngine.state.value
        val wasTask = current.taskId != null
        if (recordTask) {
            recordTaskProgressIfNeeded(current)
        }
        if (current.isAlerting) {
            TimerAlertPlayer.stop()
        }
        TimerEngine.reset()
        overlay.hide()
        if (wasTask) notifyTaskWidgets()
        stopTickerIfBothIdle()
        stopServiceIfBothIdle()
    }

    private fun stopAutoTimer() {
        val auto = AutoTimerEngine.state.value
        if (auto.isAlerting) {
            TimerAlertPlayer.stop()
        }
        AutoTimerEngine.reset()
        autoOverlay.hide()
        stopTickerIfBothIdle()
        stopServiceIfBothIdle()
    }

    private fun stopServiceIfBothIdle() {
        val primaryActive = TimerEngine.state.value.let { it.isActive || it.isAlerting }
        val autoActive = AutoTimerEngine.state.value.let { it.isActive || it.isAlerting }
        if (!primaryActive && !autoActive) {
            stopTicker()
            TimerAlertPlayer.stop()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            updateNotification(force = true)
        }
    }

    override fun onDestroy() {
        _isRunning = false
        runCatching { unregisterReceiver(screenStateReceiver) }
        stopTicker()
        recordTaskProgressIfNeeded(TimerEngine.state.value)
        TimerAlertPlayer.stop()
        settingsJob?.cancel()
        if (TimerEngine.state.value.running) {
            TimerEngine.pause()
        }
        overlay.hide()
        autoOverlay.hide()
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var _isRunning = false
        val isRunning: Boolean get() = _isRunning

        const val ACTION_START = "com.saif.alarmtimer.action.TIMER_START"
        const val ACTION_PAUSE = "com.saif.alarmtimer.action.TIMER_PAUSE"
        const val ACTION_RESUME = "com.saif.alarmtimer.action.TIMER_RESUME"
        const val ACTION_TOGGLE = "com.saif.alarmtimer.action.TIMER_TOGGLE"
        const val ACTION_STOP = "com.saif.alarmtimer.action.TIMER_STOP"
        const val ACTION_DISCARD = "com.saif.alarmtimer.action.TIMER_DISCARD"
        const val ACTION_STOP_AUTO = "com.saif.alarmtimer.action.TIMER_STOP_AUTO"
        const val ACTION_ALERT_ONLY = "com.saif.alarmtimer.action.TIMER_ALERT_ONLY"
        const val ACTION_POMODORO_NEXT = "com.saif.alarmtimer.action.POMODORO_NEXT"

        const val EXTRA_MODE = "extra_timer_mode"
        const val EXTRA_TOTAL = "extra_timer_total"
        const val EXTRA_IS_AUTO = "extra_timer_is_auto"
        const val EXTRA_STAGE = "extra_pomodoro_stage"
        const val EXTRA_CYCLE = "extra_pomodoro_cycle"
        const val EXTRA_ALERT_TITLE = "extra_alert_title"
        const val EXTRA_ALERT_ENABLED = "extra_timer_alert_enabled"
        const val EXTRA_OVERLAY_ENABLED = "extra_timer_overlay_enabled"
        const val EXTRA_AUTO_BADGE_SYMBOL = "extra_auto_badge_symbol"
        const val EXTRA_AUTO_BADGE_COLOR = "extra_auto_badge_color"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_TASK_ICON = "extra_task_icon"
        const val EXTRA_TASK_COLOR = "extra_task_color"

        const val START_REQUEST_CODE = 4101

        fun start(
            context: Context,
            mode: TimerMode,
            totalMs: Long,
            isAuto: Boolean = false,
            alertEnabled: Boolean = true,
            overlayEnabled: Boolean = true,
            autoBadgeSymbol: String = "⚡",
            autoBadgeColor: Long = 0xFF00E5FF
        ) {
            val intent = Intent(context, TimerService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_MODE, mode.name)
                .putExtra(EXTRA_TOTAL, totalMs)
                .putExtra(EXTRA_IS_AUTO, isAuto)
                .putExtra(EXTRA_ALERT_ENABLED, alertEnabled)
                .putExtra(EXTRA_OVERLAY_ENABLED, overlayEnabled)
                .putExtra(EXTRA_AUTO_BADGE_SYMBOL, autoBadgeSymbol)
                .putExtra(EXTRA_AUTO_BADGE_COLOR, autoBadgeColor)
            ContextCompat.startForegroundService(context, intent)
        }

        fun startTask(
            context: Context,
            taskId: String,
            taskTitle: String,
            taskIcon: String,
            taskColor: Long,
            mode: TimerMode,
            totalMs: Long,
            alertEnabled: Boolean = true,
            overlayEnabled: Boolean = true,
            launchActionType: com.saif.alarmtimer.data.TaskLaunchActionType = com.saif.alarmtimer.data.TaskLaunchActionType.NONE,
            launchUrl: String = "",
            launchAppPackage: String = "",
            stage: com.saif.alarmtimer.data.PomodoroStage = com.saif.alarmtimer.data.PomodoroStage.WORK,
            cycle: Int = 1,
            triggerLaunchAction: Boolean = true
        ) {
            val intent = Intent(context, TimerService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_MODE, mode.name)
                .putExtra(EXTRA_TOTAL, if (mode == TimerMode.COUNT_UP) 0L else totalMs)
                .putExtra(EXTRA_IS_AUTO, false)
                .putExtra(EXTRA_STAGE, stage.name)
                .putExtra(EXTRA_CYCLE, cycle)
                .putExtra(EXTRA_ALERT_ENABLED, alertEnabled)
                .putExtra(EXTRA_OVERLAY_ENABLED, overlayEnabled)
                .putExtra(EXTRA_TASK_ID, taskId)
                .putExtra(EXTRA_TASK_TITLE, taskTitle)
                .putExtra(EXTRA_TASK_ICON, taskIcon)
                .putExtra(EXTRA_TASK_COLOR, taskColor)
            ContextCompat.startForegroundService(context, intent)
            if (triggerLaunchAction) {
                com.saif.alarmtimer.util.TaskLaunchUtils.launchIfConfigured(
                    context = context,
                    type = launchActionType,
                    url = launchUrl,
                    packageName = launchAppPackage
                )
            }
        }

        fun startPomodoro(
            context: Context,
            stage: com.saif.alarmtimer.data.PomodoroStage,
            totalMs: Long,
            cycle: Int = 1,
            alertEnabled: Boolean = true,
            overlayEnabled: Boolean = false
        ) {
            val intent = Intent(context, TimerService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_MODE, TimerMode.POMODORO.name)
                .putExtra(EXTRA_TOTAL, totalMs)
                .putExtra(EXTRA_STAGE, stage.name)
                .putExtra(EXTRA_CYCLE, cycle)
                .putExtra(EXTRA_ALERT_ENABLED, alertEnabled)
                .putExtra(EXTRA_OVERLAY_ENABLED, overlayEnabled)
            ContextCompat.startForegroundService(context, intent)
        }

        fun startAlert(context: Context, title: String? = null) {
            val intent = Intent(context, TimerService::class.java)
                .setAction(ACTION_ALERT_ONLY)
                .putExtra(EXTRA_ALERT_TITLE, title)
            ContextCompat.startForegroundService(context, intent)
        }

        fun send(context: Context, action: String) {
            val intent = Intent(context, TimerService::class.java).setAction(action)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}

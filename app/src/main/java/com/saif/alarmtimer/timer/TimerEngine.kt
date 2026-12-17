package com.saif.alarmtimer.timer

import android.os.SystemClock
import com.saif.alarmtimer.data.PomodoroStage
import com.saif.alarmtimer.data.TimerMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object TimerEngine {

    data class State(
        val mode: TimerMode = TimerMode.COUNTDOWN,
        val totalMs: Long = 0L,
        val elapsedMs: Long = 0L,
        val running: Boolean = false,
        val finished: Boolean = false,
        val isAuto: Boolean = false,
        val pomodoroStage: PomodoroStage = PomodoroStage.WORK,
        val pomodoroCycle: Int = 1,
        val isAlerting: Boolean = false,
        val alertTitle: String? = null,
        val alertEnabled: Boolean = true,
        val autoBadgeSymbol: String = "⚡",
        val autoBadgeColor: Long = 0xFF00E5FF,
        val startToken: Long = 0L,
        val taskId: String? = null,
        val taskTitle: String? = null,
        val taskIcon: String = "📚",
        val taskColor: Long = 0xFF3B82F6
    ) {
        val remainingMs: Long get() = (totalMs - elapsedMs).coerceAtLeast(0L)
        val displayMs: Long
            get() = if (mode == TimerMode.COUNTDOWN || mode == TimerMode.POMODORO) {
                if (remainingMs <= 0L) 0L else ((remainingMs + 999L) / 1000L) * 1000L
            } else {
                elapsedMs
            }
        val isActive: Boolean get() = running || elapsedMs > 0L
        val countsTowardTask: Boolean
            get() = taskId != null && (mode != TimerMode.POMODORO || pomodoroStage == PomodoroStage.WORK)
        val progress: Float
            get() = when {
                mode == TimerMode.COUNT_UP -> 0f
                totalMs <= 0L -> 0f
                else -> (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            }
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var anchorElapsed = 0L
    private var anchorRealtime = 0L

    internal var clockProvider: () -> Long = { SystemClock.elapsedRealtime() }
    internal var tokenProvider: () -> Long = { SystemClock.elapsedRealtimeNanos() }

    @Synchronized
    fun setMode(mode: TimerMode) {
        if (_state.value.running || _state.value.elapsedMs > 0L) return
        anchorElapsed = 0L
        _state.value = State(mode = mode)
    }

    @Synchronized
    fun start(
        mode: TimerMode,
        totalMs: Long,
        isAuto: Boolean = false,
        pomodoroStage: PomodoroStage = PomodoroStage.WORK,
        pomodoroCycle: Int = 1,
        alertEnabled: Boolean = true,
        autoBadgeSymbol: String = "⚡",
        autoBadgeColor: Long = 0xFF00E5FF,
        taskId: String? = null,
        taskTitle: String? = null,
        taskIcon: String = "📚",
        taskColor: Long = 0xFF3B82F6
    ) {
        anchorElapsed = 0L
        anchorRealtime = clockProvider()
        _state.value = State(
            mode = mode,
            totalMs = totalMs.coerceAtLeast(0L),
            elapsedMs = 0L,
            running = true,
            finished = false,
            isAuto = isAuto,
            pomodoroStage = pomodoroStage,
            pomodoroCycle = pomodoroCycle,
            isAlerting = false,
            alertEnabled = alertEnabled,
            autoBadgeSymbol = autoBadgeSymbol.ifBlank { "⚡" },
            autoBadgeColor = autoBadgeColor,
            startToken = tokenProvider(),
            taskId = taskId,
            taskTitle = taskTitle,
            taskIcon = taskIcon.ifBlank { "📚" },
            taskColor = taskColor
        )
    }

    @Synchronized
    fun pause() {
        val current = _state.value
        if (!current.running || current.isAuto) return
        anchorElapsed = computeElapsed()
        _state.value = current.copy(elapsedMs = anchorElapsed, running = false)
    }

    @Synchronized
    fun resume() {
        val current = _state.value
        if (current.running || current.finished || current.elapsedMs <= 0L) return
        anchorRealtime = clockProvider()
        _state.value = current.copy(running = true)
    }

    @Synchronized
    fun toggle() {
        val current = _state.value
        when {
            current.running -> if (!current.isAuto) pause()
            current.finished -> reset()
            current.elapsedMs > 0L -> resume()
        }
    }

    @Synchronized
    fun reset() {
        anchorElapsed = 0L
        _state.value = _state.value.copy(
            elapsedMs = 0L,
            running = false,
            finished = false,
            isAlerting = false,
            alertTitle = null,
            taskId = null,
            taskTitle = null
        )
    }

    @Synchronized
    fun setAlerting(alerting: Boolean, title: String? = null) {
        _state.value = _state.value.copy(isAlerting = alerting, alertTitle = title)
    }

    @Synchronized
    fun stopAlert() {
        _state.value = _state.value.copy(isAlerting = false)
    }

    @Synchronized
    fun setPomodoroStage(stage: PomodoroStage, cycle: Int, totalMs: Long, alertEnabled: Boolean = true) {
        anchorElapsed = 0L
        _state.value = State(
            mode = TimerMode.POMODORO,
            totalMs = totalMs,
            elapsedMs = 0L,
            running = false,
            finished = false,
            pomodoroStage = stage,
            pomodoroCycle = cycle,
            isAlerting = false,
            alertEnabled = alertEnabled
        )
    }

    @Synchronized
    fun tick() {
        val current = _state.value
        if (!current.running) return
        var elapsed = computeElapsed()
        var running = true
        var finished = false
        var isAlerting = current.isAlerting
        if ((current.mode == TimerMode.COUNTDOWN || current.mode == TimerMode.POMODORO) &&
            current.totalMs > 0L && elapsed >= current.totalMs
        ) {
            elapsed = current.totalMs
            running = false
            finished = true
            isAlerting = current.alertEnabled
            anchorElapsed = elapsed
        }
        _state.value = current.copy(
            elapsedMs = elapsed,
            running = running,
            finished = finished,
            isAlerting = isAlerting
        )
    }

    private fun computeElapsed(): Long {
        if (!_state.value.running) return anchorElapsed
        val delta = (clockProvider() - anchorRealtime).coerceAtLeast(0L)
        return anchorElapsed + delta
    }
}

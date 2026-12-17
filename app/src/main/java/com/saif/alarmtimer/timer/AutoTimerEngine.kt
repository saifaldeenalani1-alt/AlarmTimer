package com.saif.alarmtimer.timer

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Independent timer engine dedicated exclusively to notification-triggered Auto Timers.
 * Keeping Auto Timers isolated from [TimerEngine] guarantees that an incoming Auto Timer
 * never cancels, overwrites, or collides with a running Manual, Pomodoro, or Task timer.
 */
object AutoTimerEngine {

    data class State(
        val totalMs: Long = 0L,
        val elapsedMs: Long = 0L,
        val running: Boolean = false,
        val finished: Boolean = false,
        val isAlerting: Boolean = false,
        val alertEnabled: Boolean = true,
        val badgeSymbol: String = "⚡",
        val badgeColor: Long = 0xFF00E5FF,
        val startToken: Long = 0L
    ) {
        val remainingMs: Long get() = (totalMs - elapsedMs).coerceAtLeast(0L)
        val displayMs: Long
            get() = if (remainingMs <= 0L) 0L else ((remainingMs + 999L) / 1000L) * 1000L
        val isActive: Boolean get() = running || elapsedMs > 0L
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var anchorElapsed = 0L
    private var anchorRealtime = 0L

    internal var clockProvider: () -> Long = { SystemClock.elapsedRealtime() }
    internal var tokenProvider: () -> Long = { SystemClock.elapsedRealtimeNanos() }

    @Synchronized
    fun start(
        totalMs: Long,
        alertEnabled: Boolean = true,
        badgeSymbol: String = "⚡",
        badgeColor: Long = 0xFF00E5FF
    ) {
        anchorElapsed = 0L
        anchorRealtime = clockProvider()
        _state.value = State(
            totalMs = totalMs.coerceAtLeast(0L),
            elapsedMs = 0L,
            running = true,
            finished = false,
            isAlerting = false,
            alertEnabled = alertEnabled,
            badgeSymbol = badgeSymbol.ifBlank { "⚡" },
            badgeColor = badgeColor,
            startToken = tokenProvider()
        )
    }

    @Synchronized
    fun setAlerting(alerting: Boolean) {
        _state.value = _state.value.copy(isAlerting = alerting)
    }

    @Synchronized
    fun reset() {
        anchorElapsed = 0L
        _state.value = State()
    }

    @Synchronized
    fun tick() {
        val current = _state.value
        if (!current.running) return
        var elapsed = computeElapsed()
        var running = true
        var finished = false
        var isAlerting = current.isAlerting
        if (current.totalMs > 0L && elapsed >= current.totalMs) {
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

    /**
     * Converts this auto timer state into a [TimerEngine.State] snapshot
     * for rendering in [OverlayController].
     */
    fun State.asOverlayState(): TimerEngine.State = TimerEngine.State(
        mode = com.saif.alarmtimer.data.TimerMode.COUNTDOWN,
        totalMs = totalMs,
        elapsedMs = elapsedMs,
        running = running,
        finished = finished,
        isAuto = true,
        isAlerting = isAlerting,
        alertEnabled = alertEnabled,
        autoBadgeSymbol = badgeSymbol,
        autoBadgeColor = badgeColor,
        startToken = startToken
    )

    private fun computeElapsed(): Long {
        if (!_state.value.running) return anchorElapsed
        val delta = (clockProvider() - anchorRealtime).coerceAtLeast(0L)
        return anchorElapsed + delta
    }
}

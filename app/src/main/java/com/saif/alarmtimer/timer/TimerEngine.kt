package com.saif.alarmtimer.timer

import android.os.SystemClock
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
        val finished: Boolean = false
    ) {
        val remainingMs: Long get() = (totalMs - elapsedMs).coerceAtLeast(0L)
        val displayMs: Long
            get() = if (mode == TimerMode.COUNTDOWN) {
                if (remainingMs <= 0L) 0L else ((remainingMs + 999L) / 1000L) * 1000L
            } else {
                elapsedMs
            }
        val isActive: Boolean get() = running || elapsedMs > 0L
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

    @Synchronized
    fun setMode(mode: TimerMode) {
        if (_state.value.running || _state.value.elapsedMs > 0L) return
        anchorElapsed = 0L
        _state.value = State(mode = mode)
    }

    @Synchronized
    fun start(mode: TimerMode, totalMs: Long) {
        anchorElapsed = 0L
        anchorRealtime = SystemClock.elapsedRealtime()
        _state.value = State(
            mode = mode,
            totalMs = totalMs.coerceAtLeast(0L),
            elapsedMs = 0L,
            running = true,
            finished = false
        )
    }

    @Synchronized
    fun pause() {
        val current = _state.value
        if (!current.running) return
        anchorElapsed = computeElapsed()
        _state.value = current.copy(elapsedMs = anchorElapsed, running = false)
    }

    @Synchronized
    fun resume() {
        val current = _state.value
        if (current.running || current.finished || current.elapsedMs <= 0L) return
        anchorRealtime = SystemClock.elapsedRealtime()
        _state.value = current.copy(running = true)
    }

    @Synchronized
    fun toggle() {
        val current = _state.value
        when {
            current.running -> pause()
            current.finished -> reset()
            current.elapsedMs > 0L -> resume()
        }
    }

    @Synchronized
    fun reset() {
        anchorElapsed = 0L
        _state.value = _state.value.copy(elapsedMs = 0L, running = false, finished = false)
    }

    @Synchronized
    fun tick() {
        val current = _state.value
        if (!current.running) return
        var elapsed = computeElapsed()
        var running = true
        var finished = false
        if (current.mode == TimerMode.COUNTDOWN && current.totalMs > 0L && elapsed >= current.totalMs) {
            elapsed = current.totalMs
            running = false
            finished = true
            anchorElapsed = elapsed
        }
        _state.value = current.copy(elapsedMs = elapsed, running = running, finished = finished)
    }

    private fun computeElapsed(): Long {
        if (!_state.value.running) return anchorElapsed
        val delta = (SystemClock.elapsedRealtime() - anchorRealtime).coerceAtLeast(0L)
        return anchorElapsed + delta
    }
}

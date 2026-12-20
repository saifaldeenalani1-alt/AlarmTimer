package com.saif.alarmtimer.timer

import android.os.SystemClock
import com.saif.alarmtimer.data.PomodoroStage
import com.saif.alarmtimer.data.TimerMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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
        val taskColor: Long = 0xFF3B82F6,
        val elapsedByDate: Map<String, Long> = emptyMap()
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
        fun elapsedForDate(dateIso: String): Long = elapsedByDate[dateIso] ?: 0L
        fun elapsedForDates(predicate: (LocalDate) -> Boolean): Long =
            elapsedByDate.entries.sumOf { (iso, ms) ->
                val d = runCatching { LocalDate.parse(iso) }.getOrNull()
                if (d != null && predicate(d)) ms else 0L
            }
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
    private var lastAttributedElapsed = 0L
    private var lastAttributedWallMs = 0L
    private val accumulatedByDate = LinkedHashMap<String, Long>()

    internal var clockProvider: () -> Long = { SystemClock.elapsedRealtime() }
    internal var tokenProvider: () -> Long = { SystemClock.elapsedRealtimeNanos() }
    internal var wallClockProvider: () -> Long = { System.currentTimeMillis() }
    internal var zoneProvider: () -> ZoneId = { ZoneId.systemDefault() }

    private fun clearDateAttribution() {
        lastAttributedElapsed = 0L
        lastAttributedWallMs = wallClockProvider()
        accumulatedByDate.clear()
    }

    private fun attributeUpTo(newElapsed: Long) {
        val deltaMs = (newElapsed - lastAttributedElapsed).coerceAtLeast(0L)
        val nowWall = wallClockProvider()
        if (deltaMs > 0L) {
            val startWall = if (lastAttributedWallMs in 1L..nowWall) lastAttributedWallMs else (nowWall - deltaMs)
            attributeDeltaAcrossDays(
                startWallMs = startWall,
                endWallMs = nowWall,
                deltaMs = deltaMs,
                zone = zoneProvider(),
                target = accumulatedByDate
            )
            lastAttributedElapsed = newElapsed
        }
        lastAttributedWallMs = nowWall
    }

    internal fun attributeDeltaAcrossDays(
        startWallMs: Long,
        endWallMs: Long,
        deltaMs: Long,
        zone: ZoneId,
        target: MutableMap<String, Long>
    ) {
        if (deltaMs <= 0L) return
        val startDate = Instant.ofEpochMilli(startWallMs).atZone(zone).toLocalDate()
        val endDate = Instant.ofEpochMilli(endWallMs).atZone(zone).toLocalDate()
        if (startDate == endDate || endWallMs <= startWallMs) {
            val key = endDate.toString()
            target[key] = (target[key] ?: 0L) + deltaMs
            return
        }
        val wallSpan = (endWallMs - startWallMs).coerceAtLeast(1L)
        var cursorWall = startWallMs
        var day = startDate
        var remainingDelta = deltaMs
        while (!day.isAfter(endDate) && remainingDelta > 0L) {
            val nextMidnightWall = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val sliceEnd = minOf(endWallMs, nextMidnightWall)
            val sliceWall = (sliceEnd - cursorWall).coerceAtLeast(0L)
            val attributed = if (day == endDate) {
                remainingDelta
            } else {
                ((deltaMs * sliceWall) / wallSpan).coerceIn(0L, remainingDelta)
            }
            if (attributed > 0L) {
                val key = day.toString()
                target[key] = (target[key] ?: 0L) + attributed
                remainingDelta -= attributed
            }
            cursorWall = sliceEnd
            day = day.plusDays(1)
        }
    }

    @Synchronized
    fun setMode(mode: TimerMode) {
        if (_state.value.running || _state.value.elapsedMs > 0L) return
        anchorElapsed = 0L
        clearDateAttribution()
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
        clearDateAttribution()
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
            taskColor = taskColor,
            elapsedByDate = emptyMap()
        )
    }

    @Synchronized
    fun pause() {
        val current = _state.value
        if (!current.running || current.isAuto) return
        anchorElapsed = computeElapsed()
        attributeUpTo(anchorElapsed)
        _state.value = current.copy(
            elapsedMs = anchorElapsed,
            running = false,
            elapsedByDate = accumulatedByDate.toMap()
        )
    }

    @Synchronized
    fun resume() {
        val current = _state.value
        if (current.running || current.finished || current.elapsedMs <= 0L) return
        anchorRealtime = clockProvider()
        lastAttributedWallMs = wallClockProvider()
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
        clearDateAttribution()
        _state.value = _state.value.copy(
            elapsedMs = 0L,
            running = false,
            finished = false,
            isAlerting = false,
            alertTitle = null,
            taskId = null,
            taskTitle = null,
            elapsedByDate = emptyMap()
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
        clearDateAttribution()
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
        attributeUpTo(elapsed)
        _state.value = current.copy(
            elapsedMs = elapsed,
            running = running,
            finished = finished,
            isAlerting = isAlerting,
            elapsedByDate = accumulatedByDate.toMap()
        )
    }

    private fun computeElapsed(): Long {
        if (!_state.value.running) return anchorElapsed
        val delta = (clockProvider() - anchorRealtime).coerceAtLeast(0L)
        return anchorElapsed + delta
    }
}

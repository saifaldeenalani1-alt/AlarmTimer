package com.saif.alarmtimer

import com.saif.alarmtimer.data.PomodoroStage
import com.saif.alarmtimer.data.TimerMode
import com.saif.alarmtimer.timer.AutoTimerEngine
import com.saif.alarmtimer.timer.TimerEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TimerCollisionTest {

    private var fakeClockMs = 10_000L
    private var fakeToken = 1L

    @Before
    fun setUp() {
        fakeClockMs = 10_000L
        fakeToken = 1L
        TimerEngine.clockProvider = { fakeClockMs }
        TimerEngine.tokenProvider = { fakeToken++ }
        AutoTimerEngine.clockProvider = { fakeClockMs }
        AutoTimerEngine.tokenProvider = { fakeToken++ }
        TimerEngine.reset()
        AutoTimerEngine.reset()
    }

    @After
    fun tearDown() {
        TimerEngine.reset()
        AutoTimerEngine.reset()
    }

    @Test
    fun manualTimerAndAutoTimerRunIndependentlyWithoutCollision() {
        // Start a 10-minute manual countdown
        TimerEngine.start(mode = TimerMode.COUNTDOWN, totalMs = 600_000L)
        fakeClockMs += 60_000L
        TimerEngine.tick()
        assertEquals(540_000L, TimerEngine.state.value.remainingMs)

        // Trigger a 2-minute Auto Timer while manual timer is running
        AutoTimerEngine.start(totalMs = 120_000L, badgeSymbol = "🔥", badgeColor = 0xFFFF5252)
        assertTrue(TimerEngine.state.value.running)
        assertTrue(AutoTimerEngine.state.value.running)

        // Advance 2 minutes: Auto Timer finishes, Manual Timer continues undisturbed
        fakeClockMs += 120_000L
        TimerEngine.tick()
        AutoTimerEngine.tick()

        assertTrue(AutoTimerEngine.state.value.finished)
        assertFalse(AutoTimerEngine.state.value.running)
        assertTrue(TimerEngine.state.value.running)
        assertFalse(TimerEngine.state.value.finished)
        assertEquals(420_000L, TimerEngine.state.value.remainingMs)

        // Resetting Auto Timer does NOT affect Manual Timer
        AutoTimerEngine.reset()
        assertFalse(AutoTimerEngine.state.value.isActive)
        assertTrue(TimerEngine.state.value.running)
        assertEquals(420_000L, TimerEngine.state.value.remainingMs)
    }

    @Test
    fun taskTimerAndAutoTimerNeverCancelEachOther() {
        // Start a Task count-up timer
        TimerEngine.start(
            mode = TimerMode.COUNT_UP,
            totalMs = 0L,
            taskId = "course_1",
            taskTitle = "كورس برمجة",
            taskIcon = "💻",
            taskColor = 0xFF3B82F6
        )
        fakeClockMs += 300_000L // 5 min
        TimerEngine.tick()

        // Incoming Auto Timer triggers for 1 minute
        AutoTimerEngine.start(totalMs = 60_000L, alertEnabled = false)
        fakeClockMs += 60_000L
        TimerEngine.tick()
        AutoTimerEngine.tick()

        // Auto timer finished; Task timer still holds its full 6 minutes and taskId
        assertTrue(AutoTimerEngine.state.value.finished)
        assertTrue(TimerEngine.state.value.running)
        assertEquals("course_1", TimerEngine.state.value.taskId)
        assertEquals(360_000L, TimerEngine.state.value.elapsedMs)
    }

    @Test
    fun pomodoroSessionUnaffectedByAutoTimer() {
        TimerEngine.start(
            mode = TimerMode.POMODORO,
            totalMs = 25 * 60_000L,
            pomodoroStage = PomodoroStage.WORK,
            pomodoroCycle = 2
        )
        fakeClockMs += 10_000L
        TimerEngine.tick()

        AutoTimerEngine.start(totalMs = 30_000L)
        fakeClockMs += 30_000L
        TimerEngine.tick()
        AutoTimerEngine.tick()

        assertTrue(AutoTimerEngine.state.value.finished)
        assertTrue(TimerEngine.state.value.running)
        assertEquals(TimerMode.POMODORO, TimerEngine.state.value.mode)
        assertEquals(PomodoroStage.WORK, TimerEngine.state.value.pomodoroStage)
        assertEquals(2, TimerEngine.state.value.pomodoroCycle)
    }

    @Test
    fun startingPrimaryTimerDoesNotCancelRunningAutoTimer() {
        AutoTimerEngine.start(totalMs = 300_000L)
        fakeClockMs += 30_000L
        AutoTimerEngine.tick()

        // User starts a manual countdown while Auto Timer is already active
        TimerEngine.start(mode = TimerMode.COUNTDOWN, totalMs = 120_000L)
        fakeClockMs += 120_000L
        TimerEngine.tick()
        AutoTimerEngine.tick()

        // Manual timer finishes; Auto Timer is STILL running with 150s left
        assertTrue(TimerEngine.state.value.finished)
        assertTrue(AutoTimerEngine.state.value.running)
        assertEquals(150_000L, AutoTimerEngine.state.value.remainingMs)
    }

    @Test
    fun primaryTimerCanPauseWhileAutoTimerKeepsRunning() {
        TimerEngine.start(mode = TimerMode.COUNTDOWN, totalMs = 300_000L)
        AutoTimerEngine.start(totalMs = 300_000L)

        fakeClockMs += 30_000L
        TimerEngine.tick()
        AutoTimerEngine.tick()

        // Pause Primary Timer
        TimerEngine.pause()
        assertFalse(TimerEngine.state.value.running)

        fakeClockMs += 60_000L
        TimerEngine.tick()
        AutoTimerEngine.tick()

        // Primary stayed paused at 30s elapsed; Auto kept running to 90s elapsed
        assertEquals(30_000L, TimerEngine.state.value.elapsedMs)
        assertEquals(90_000L, AutoTimerEngine.state.value.elapsedMs)
        assertTrue(AutoTimerEngine.state.value.running)
    }

    @Test
    fun taskPomodoroCountsOnlyWorkStage() {
        TimerEngine.start(
            mode = TimerMode.POMODORO,
            totalMs = 25 * 60_000L,
            pomodoroStage = PomodoroStage.WORK,
            pomodoroCycle = 1,
            taskId = "task_pomo_1",
            taskTitle = "مذاكرة"
        )
        assertTrue(TimerEngine.state.value.countsTowardTask)

        TimerEngine.start(
            mode = TimerMode.POMODORO,
            totalMs = 5 * 60_000L,
            pomodoroStage = PomodoroStage.SHORT_BREAK,
            pomodoroCycle = 1,
            taskId = "task_pomo_1",
            taskTitle = "مذاكرة"
        )
        assertFalse(TimerEngine.state.value.countsTowardTask)

        TimerEngine.start(
            mode = TimerMode.POMODORO,
            totalMs = 15 * 60_000L,
            pomodoroStage = PomodoroStage.LONG_BREAK,
            pomodoroCycle = 4,
            taskId = "task_pomo_1",
            taskTitle = "مذاكرة"
        )
        assertFalse(TimerEngine.state.value.countsTowardTask)
    }

    @Test
    fun taskTimerCrossingMidnightSplitsElapsedPerCalendarDay() {
        val zone = java.time.ZoneId.of("UTC")
        // Start at 2026-12-20T23:50:00Z (10 minutes before midnight)
        var fakeWallMs = java.time.ZonedDateTime.of(2026, 12, 20, 23, 50, 0, 0, zone).toInstant().toEpochMilli()
        TimerEngine.wallClockProvider = { fakeWallMs }
        TimerEngine.zoneProvider = { zone }

        try {
            TimerEngine.start(
                mode = TimerMode.COUNTDOWN,
                totalMs = 30 * 60_000L,
                taskId = "midnight_task",
                taskTitle = "قراءة"
            )

            // Advance 15 minutes -> crosses midnight into 2026-12-21T00:05:00Z
            fakeClockMs += 15 * 60_000L
            fakeWallMs += 15 * 60_000L
            TimerEngine.tick()

            val state = TimerEngine.state.value
            assertEquals(15 * 60_000L, state.elapsedMs)
            // 10 minutes belong to 2026-12-20, ONLY 5 minutes belong to 2026-12-21!
            assertEquals(10 * 60_000L, state.elapsedForDate("2026-12-20"))
            assertEquals(5 * 60_000L, state.elapsedForDate("2026-12-21"))
        } finally {
            TimerEngine.wallClockProvider = { System.currentTimeMillis() }
            TimerEngine.zoneProvider = { java.time.ZoneId.systemDefault() }
        }
    }
}

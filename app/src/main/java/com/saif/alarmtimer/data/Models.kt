package com.saif.alarmtimer.data

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
enum class TimerMode { COUNTDOWN, COUNT_UP, POMODORO }

@Serializable
enum class PomodoroStage { WORK, SHORT_BREAK, LONG_BREAK }

@Serializable
data class PomodoroSettings(
    val workMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val cyclesBeforeLongBreak: Int = 4,
    val autoStartNext: Boolean = false,
    val alertEnabled: Boolean = true,
    val floatingTimerEnabled: Boolean = false,
    val currentStage: PomodoroStage = PomodoroStage.WORK,
    val currentCycle: Int = 1,
    val completedWorkSessionsToday: Int = 0,
    val completedWorkSessionsDate: String = "",
    val totalCompletedWorkSessions: Int = 0
)

@Serializable
enum class TaskPeriodType { DAILY, WEEKLY, SPECIFIC_DAYS, CUSTOM_DAYS }

@Serializable
enum class TaskLaunchActionType { NONE, URL, APP }

@Serializable
data class TaskSessionLog(
    val id: String = UUID.randomUUID().toString(),
    val dateIso: String = "",
    val durationMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class TimedTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val icon: String = "📚",
    val colorHex: Long = 0xFF3B82F6,
    val periodType: TaskPeriodType = TaskPeriodType.DAILY,
    val activeDays: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7),
    val customDaysCount: Int = 7,
    val startDateIso: String = "",
    val targetMinutesPerPeriod: Int = 30,
    val totalGoalMinutes: Int = 0,
    val preferredMode: TimerMode = TimerMode.COUNTDOWN,
    val alertEnabled: Boolean = true,
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroShortBreakMinutes: Int = 5,
    val pomodoroLongBreakMinutes: Int = 15,
    val pomodoroCyclesBeforeLongBreak: Int = 4,
    val pomodoroAutoStartNext: Boolean = false,
    val launchActionType: TaskLaunchActionType = TaskLaunchActionType.NONE,
    val launchUrl: String = "",
    val launchAppPackage: String = "",
    val launchAppLabel: String = "",
    val logs: List<TaskSessionLog> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class TimerAlertSettings(
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val toneUri: String? = null,
    val durationSeconds: Int = 60,
    val respectSilentMode: Boolean = false,
    val manualTimerAlertEnabled: Boolean = true
)

@Serializable
enum class RepeatRule { NONE, MONTHLY, YEARLY }

@Serializable
enum class ClockStyle { DIGITAL, ANALOG }

@Serializable
data class Alarm(
    val id: String = UUID.randomUUID().toString(),
    val hour: Int = 7,
    val minute: Int = 0,
    val endHour: Int? = null,
    val endMinute: Int? = null,
    val label: String = "",
    val enabled: Boolean = true,
    val repeatDays: List<Int> = emptyList(),
    val intervalMinutes: Int = 0,
    val vibrate: Boolean = true,
    val toneUri: String? = null,
    val snoozeEnabled: Boolean = true,
    val snoozeMinutes: Int = 5,
    val ringDurationMinutes: Int = 10,
    val toneStartSeconds: Int = 0,
    val toneEndSeconds: Int = 0,
    val mathChallenge: Boolean = false,
    val gradualVolume: Boolean = true,
    val loopTone: Boolean = true,
    val respectSilentMode: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class DayEvent(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val epochDay: Long = 0L,
    val repeat: RepeatRule = RepeatRule.NONE,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class ClockSettings(
    val style: ClockStyle = ClockStyle.DIGITAL,
    val is24Hour: Boolean = true,
    val showSeconds: Boolean = true,
    val floatingClock: Boolean = false
)

@Serializable
data class FloatingClockSettings(
    val enabled: Boolean = false,
    val is24Hour: Boolean = true,
    val showSeconds: Boolean = true,
    val showAmPm: Boolean = false,
    val fontSizeSp: Float = 20f,
    val fontColor: Long = 0xFFFFFFFF,
    val backgroundColor: Long = 0xFF101014,
    val backgroundAlpha: Float = 0.85f,
    val showOnLockScreen: Boolean = true
)

@Serializable
data class OverlaySettings(
    val enabled: Boolean = true,
    val showOnLockScreen: Boolean = true,
    val fontSizeSp: Float = 20f,
    val fontColor: Long = 0xFFFFFFFF,
    val backgroundColor: Long = 0xFF101014,
    val backgroundAlpha: Float = 0.85f
)

@Serializable
data class BedtimeSettings(
    val enabled: Boolean = false,
    val dndEnabled: Boolean = false,
    val startHour: Int = 23,
    val startMinute: Int = 0,
    val endHour: Int = 7,
    val endMinute: Int = 0
)

@Serializable
data class AutoTimerRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val packageName: String = "",
    val keywords: List<String> = emptyList(),
    val durationMinutes: Int = 5,
    val durationSeconds: Int = 0,
    val enabled: Boolean = true,
    val alertEnabled: Boolean = true,
    val badgeSymbol: String = "⚡",
    val badgeColor: Long = 0xFF00E5FF
)

@Serializable
data class AutoTimerSettings(
    val enabled: Boolean = false,
    val defaultMinutes: Int = 5,
    val defaultSeconds: Int = 0,
    val restartIfRunning: Boolean = true,
    val dynamicDuration: Boolean = true,
    val alertEnabled: Boolean = true,
    val rules: List<AutoTimerRule> = emptyList()
)

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val languageTag: String = "ar",
    val overlay: OverlaySettings = OverlaySettings(),
    val clock: ClockSettings = ClockSettings(),
    val autoCounters: Boolean = true,
    val respectSilentMode: Boolean = false,
    val weekendDays: List<Int> = listOf(5, 6),
    val bedtime: BedtimeSettings = BedtimeSettings(),
    val autoTimer: AutoTimerSettings = AutoTimerSettings(),
    val floatingClock: FloatingClockSettings = FloatingClockSettings(),
    val timerAlert: TimerAlertSettings = TimerAlertSettings(),
    val pomodoro: PomodoroSettings = PomodoroSettings()
)

@Serializable
data class AppData(
    val alarms: List<Alarm> = emptyList(),
    val events: List<DayEvent> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val timedTasks: List<TimedTask> = emptyList()
)

@Serializable
data class BackupFile(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val data: AppData = AppData()
)

fun AppData.sanitized(): AppData = copy(
    alarms = alarms.map { alarm ->
        alarm.copy(
            hour = alarm.hour.coerceIn(0, 23),
            minute = alarm.minute.coerceIn(0, 59),
            endHour = alarm.endHour?.coerceIn(0, 23),
            endMinute = alarm.endMinute?.coerceIn(0, 59),
            repeatDays = alarm.repeatDays.filter { it in 1..7 }.distinct().sorted(),
            intervalMinutes = alarm.intervalMinutes.coerceIn(0, 1440),
            snoozeMinutes = alarm.snoozeMinutes.coerceIn(1, 60)
        )
    },
    settings = settings.copy(
        languageTag = if (settings.languageTag == "en") "en" else "ar",
        overlay = settings.overlay.copy(
            fontSizeSp = settings.overlay.fontSizeSp.coerceIn(12f, 48f),
            backgroundAlpha = settings.overlay.backgroundAlpha.coerceIn(0.15f, 1f)
        ),
        floatingClock = settings.floatingClock.copy(
            enabled = settings.floatingClock.enabled || settings.clock.floatingClock,
            fontSizeSp = settings.floatingClock.fontSizeSp.coerceIn(12f, 48f),
            backgroundAlpha = settings.floatingClock.backgroundAlpha.coerceIn(0.15f, 1f)
        ),
        weekendDays = settings.weekendDays
            .filter { it in 1..7 }
            .distinct()
            .sorted()
            .ifEmpty { listOf(5, 6) },
        bedtime = settings.bedtime.copy(
            startHour = settings.bedtime.startHour.coerceIn(0, 23),
            startMinute = settings.bedtime.startMinute.coerceIn(0, 59),
            endHour = settings.bedtime.endHour.coerceIn(0, 23),
            endMinute = settings.bedtime.endMinute.coerceIn(0, 59)
        ),
        autoTimer = settings.autoTimer.copy(
            defaultMinutes = settings.autoTimer.defaultMinutes.coerceIn(0, 1440),
            defaultSeconds = settings.autoTimer.defaultSeconds.coerceIn(0, 59),
            rules = settings.autoTimer.rules.map { rule ->
                rule.copy(
                    packageName = rule.packageName.trim(),
                    keywords = rule.keywords.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                    durationMinutes = rule.durationMinutes.coerceIn(0, 1440),
                    durationSeconds = rule.durationSeconds.coerceIn(0, 59)
                )
            }
        ),
        pomodoro = settings.pomodoro.copy(
            workMinutes = settings.pomodoro.workMinutes.coerceIn(1, 120),
            shortBreakMinutes = settings.pomodoro.shortBreakMinutes.coerceIn(1, 60),
            longBreakMinutes = settings.pomodoro.longBreakMinutes.coerceIn(1, 120),
            cyclesBeforeLongBreak = settings.pomodoro.cyclesBeforeLongBreak.coerceIn(1, 12),
            currentCycle = settings.pomodoro.currentCycle.coerceIn(1, settings.pomodoro.cyclesBeforeLongBreak.coerceIn(1, 12)),
            completedWorkSessionsToday = settings.pomodoro.completedWorkSessionsToday.coerceAtLeast(0),
            totalCompletedWorkSessions = settings.pomodoro.totalCompletedWorkSessions.coerceAtLeast(0)
        ),
        timerAlert = settings.timerAlert.copy(
            durationSeconds = settings.timerAlert.durationSeconds.coerceIn(10, 600)
        )
    ),
    timedTasks = timedTasks.map { task ->
        task.copy(
            title = task.title.trim(),
            icon = task.icon.ifBlank { "📚" },
            activeDays = task.activeDays.filter { it in 1..7 }.distinct().sorted().ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) },
            customDaysCount = task.customDaysCount.coerceIn(1, 365),
            targetMinutesPerPeriod = task.targetMinutesPerPeriod.coerceIn(1, 14400),
            totalGoalMinutes = task.totalGoalMinutes.coerceIn(0, 600000),
            preferredMode = if (task.preferredMode == TimerMode.COUNT_UP) TimerMode.COUNT_UP else TimerMode.COUNTDOWN,
            pomodoroWorkMinutes = task.pomodoroWorkMinutes.coerceIn(1, 120),
            pomodoroShortBreakMinutes = task.pomodoroShortBreakMinutes.coerceIn(1, 60),
            pomodoroLongBreakMinutes = task.pomodoroLongBreakMinutes.coerceIn(1, 120),
            pomodoroCyclesBeforeLongBreak = task.pomodoroCyclesBeforeLongBreak.coerceIn(1, 12),
            launchUrl = task.launchUrl.trim(),
            launchAppPackage = task.launchAppPackage.trim(),
            launchAppLabel = task.launchAppLabel.trim()
        )
    }
)

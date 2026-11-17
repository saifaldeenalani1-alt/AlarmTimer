package com.saif.alarmtimer.data

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
enum class TimerMode { COUNTDOWN, COUNT_UP }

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
    val mathChallenge: Boolean = false,
    val gradualVolume: Boolean = true,
    val loopTone: Boolean = true,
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
    val showSeconds: Boolean = true
)

@Serializable
data class OverlaySettings(
    val enabled: Boolean = true,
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
    val enabled: Boolean = true
)

@Serializable
data class AutoTimerSettings(
    val enabled: Boolean = false,
    val defaultMinutes: Int = 5,
    val defaultSeconds: Int = 0,
    val restartIfRunning: Boolean = true,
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
    val autoTimer: AutoTimerSettings = AutoTimerSettings()
)

@Serializable
data class AppData(
    val alarms: List<Alarm> = emptyList(),
    val events: List<DayEvent> = emptyList(),
    val settings: AppSettings = AppSettings()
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
        )
    )
)

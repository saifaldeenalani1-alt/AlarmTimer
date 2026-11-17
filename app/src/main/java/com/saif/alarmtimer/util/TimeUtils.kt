package com.saif.alarmtimer.util

import com.saif.alarmtimer.data.Alarm
import com.saif.alarmtimer.data.RepeatRule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.min

object TimeUtils {

    val weekOrder: List<Int> = listOf(7, 1, 2, 3, 4, 5, 6)

    fun nextTriggerMillis(
        alarm: Alarm,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long? {
        val interval = alarm.intervalMinutes
        if (interval > 0) {
            val intervalMins = interval.coerceAtLeast(1).toLong()
            val repeatDays = alarm.repeatDays
            val hasEnd = alarm.endHour != null && alarm.endMinute != null

            // A window can start yesterday and remain active after midnight.
            // In that case, check its remaining interval ticks before looking
            // for a new window today or on a later repeat day.
            val firstOffset = if (hasEnd && endTimeIsNextDay(alarm)) -1 else 0
            for (offset in firstOffset..365) {
                val date = now.toLocalDate().plusDays(offset.toLong())
                if (repeatDays.isNotEmpty() && date.dayOfWeek.value !in repeatDays) continue

                val start = date.atTime(alarm.hour, alarm.minute).atZone(now.zone)
                val end = if (hasEnd) {
                    var endDate = date.atTime(alarm.endHour!!, alarm.endMinute!!).atZone(now.zone)
                    if (!endDate.isAfter(start)) {
                        endDate = endDate.plusDays(1)
                    }
                    endDate
                } else {
                    null
                }

                var candidate = start
                if (!candidate.isAfter(now)) {
                    val elapsed = ChronoUnit.MINUTES.between(start, now).coerceAtLeast(0)
                    val steps = elapsed / intervalMins + 1
                    candidate = start.plusMinutes(steps * intervalMins)
                }

                if (end != null) {
                    if (!candidate.isAfter(end) && candidate.isAfter(now)) {
                        return candidate.toInstant().toEpochMilli()
                    }
                } else {
                    if (candidate.isAfter(now)) {
                        return candidate.toInstant().toEpochMilli()
                    }
                }
            }
            return null
        }
        if (alarm.repeatDays.isEmpty()) {
            var candidate = now.toLocalDate().atTime(alarm.hour, alarm.minute).atZone(now.zone)
            if (!candidate.isAfter(now)) {
                candidate = candidate.plusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
        }
        for (offset in 0..8) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            if (date.dayOfWeek.value !in alarm.repeatDays) continue
            val candidate = date.atTime(alarm.hour, alarm.minute).atZone(now.zone)
            if (candidate.isAfter(now)) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }

    fun nextTriggerFor(alarms: List<Alarm>): Long? = alarms
        .asSequence()
        .filter { it.enabled }
        .mapNotNull { nextTriggerMillis(it) }
        .minOrNull()

    private fun endTimeIsNextDay(alarm: Alarm): Boolean {
        val endHour = alarm.endHour ?: return false
        val endMinute = alarm.endMinute ?: return false
        return endHour * 60 + endMinute <= alarm.hour * 60 + alarm.minute
    }

    fun triggerAsZoned(millis: Long, zone: ZoneId = ZoneId.systemDefault()): ZonedDateTime =
        Instant.ofEpochMilli(millis).atZone(zone)

    fun remainingLabel(triggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): Remaining {
        val diff = triggerMillis - nowMillis
        return when {
            diff <= 0 -> Remaining(0, RemainingUnit.NOW)
            diff < 60 * 60 * 1000L -> Remaining((diff / 60_000L).coerceAtLeast(1), RemainingUnit.MINUTES)
            diff < 24 * 60 * 60 * 1000L -> {
                val hours = (diff / 3_600_000L).coerceAtLeast(1)
                val minutes = (diff % 3_600_000L) / 60_000L
                if (minutes > 0L) {
                    Remaining(hours, RemainingUnit.HOURS_MINUTES, minutes)
                } else {
                    Remaining(hours, RemainingUnit.HOURS)
                }
            }
            else -> Remaining(ChronoUnit.DAYS.between(
                Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate(),
                Instant.ofEpochMilli(triggerMillis).atZone(ZoneId.systemDefault()).toLocalDate()
            ), RemainingUnit.DAYS)
        }
    }

    fun formatTime(hour: Int, minute: Int, is24Hour: Boolean): String {
        return if (is24Hour) {
            "%02d:%02d".format(hour, minute)
        } else {
            val h = if (hour % 12 == 0) 12 else hour % 12
            "%d:%02d".format(h, minute)
        }
    }

    fun amPm(
        hour: Int,
        is24Hour: Boolean,
        amLabel: String = "ص",
        pmLabel: String = "م"
    ): String? {
        if (is24Hour) return null
        return if (hour < 12) amLabel else pmLabel
    }

    fun formatDuration(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0) / 1000L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return "%02d:%02d:%02d".format(hours, minutes, seconds)
    }

    fun formatCompactDuration(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0) / 1000L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    fun formatClock(time: LocalTime, is24Hour: Boolean, showSeconds: Boolean): String {
        val pattern = when {
            is24Hour && showSeconds -> "%02d:%02d:%02d"
            is24Hour -> "%02d:%02d"
            showSeconds -> "%d:%02d:%02d"
            else -> "%d:%02d"
        }
        val hour = if (is24Hour) time.hour else (time.hour % 12).let { if (it == 0) 12 else it }
        return if (showSeconds) {
            pattern.format(hour, time.minute, time.second)
        } else {
            pattern.format(hour, time.minute)
        }
    }

    fun clockSuffix(
        time: LocalTime,
        is24Hour: Boolean,
        amLabel: String = "ص",
        pmLabel: String = "م"
    ): String? {
        if (is24Hour) return null
        return if (time.hour < 12) amLabel else pmLabel
    }

    fun nextMonthStart(today: LocalDate = LocalDate.now()): LocalDate =
        today.plusMonths(1).withDayOfMonth(1)

    fun nextYearStart(today: LocalDate = LocalDate.now()): LocalDate =
        LocalDate.of(today.year + 1, 1, 1)

    fun nextOccurrence(
        original: LocalDate,
        repeat: RepeatRule,
        today: LocalDate = LocalDate.now()
    ): LocalDate = when (repeat) {
        RepeatRule.NONE -> original
        RepeatRule.MONTHLY -> {
            var candidate = clampedDate(today.year, today.monthValue, original.dayOfMonth)
            if (candidate.isBefore(today)) {
                val month = today.plusMonths(1)
                candidate = clampedDate(month.year, month.monthValue, original.dayOfMonth)
            }
            candidate
        }
        RepeatRule.YEARLY -> {
            var candidate = clampedDate(today.year, original.monthValue, original.dayOfMonth)
            if (candidate.isBefore(today)) {
                candidate = clampedDate(today.year + 1, original.monthValue, original.dayOfMonth)
            }
            candidate
        }
    }

    private fun clampedDate(year: Int, month: Int, day: Int): LocalDate {
        val length = YearMonth.of(year, month).lengthOfMonth()
        return LocalDate.of(year, month, min(day, length))
    }

    fun daysFromToday(epochDay: Long, today: LocalDate = LocalDate.now()): Long =
        epochDay - today.toEpochDay()

    data class Remaining(val value: Long, val unit: RemainingUnit, val extraValue: Long = 0L)

    enum class RemainingUnit { NOW, MINUTES, HOURS, HOURS_MINUTES, DAYS }

    fun dayOfWeekOf(epochDay: Long): DayOfWeek = LocalDate.ofEpochDay(epochDay).dayOfWeek
}

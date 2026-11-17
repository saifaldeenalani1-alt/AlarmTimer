package com.saif.alarmtimer.util

import java.time.LocalTime
import java.time.ZonedDateTime

object BedtimeWindow {

    fun contains(now: LocalTime, start: LocalTime, end: LocalTime): Boolean {
        if (start == end) return false
        return if (start < end) {
            !now.isBefore(start) && now.isBefore(end)
        } else {
            !now.isBefore(start) || now.isBefore(end)
        }
    }

    fun nextOccurrence(hour: Int, minute: Int, now: ZonedDateTime): Long {
        var candidate = now.toLocalDate().atTime(hour, minute).atZone(now.zone)
        if (!candidate.isAfter(now)) candidate = candidate.plusDays(1)
        return candidate.toInstant().toEpochMilli()
    }
}

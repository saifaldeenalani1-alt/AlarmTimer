package com.saif.alarmtimer.util

object AlarmRepeatProfiles {
    fun workdays(weekendDays: Set<Int>): Set<Int> =
        (1..7).filterNot { it in weekendDays }.toSet()

    fun weekends(weekendDays: Set<Int>): Set<Int> =
        weekendDays.filter { it in 1..7 }.toSet()
}

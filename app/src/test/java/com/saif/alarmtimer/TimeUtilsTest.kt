package com.saif.alarmtimer

import com.saif.alarmtimer.data.Alarm
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppSettings
import com.saif.alarmtimer.data.AutoTimerRule
import com.saif.alarmtimer.data.AutoTimerSettings
import com.saif.alarmtimer.data.RepeatRule
import com.saif.alarmtimer.data.sanitized
import com.saif.alarmtimer.timer.AutoTimerMatcher
import com.saif.alarmtimer.util.TimeUtils
import com.saif.alarmtimer.util.BedtimeWindow
import com.saif.alarmtimer.util.AlarmRepeatProfiles
import com.saif.alarmtimer.util.SilentMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class TimeUtilsTest {

    private val zone = ZoneId.of("Asia/Riyadh")
    private val fridayTen = ZonedDateTime.of(2026, 10, 23, 10, 0, 0, 0, zone)

    @Test
    fun oneShotAlarmLaterTodayReturnsToday() {
        val alarm = Alarm(hour = 11, minute = 30, repeatDays = emptyList())
        val trigger = TimeUtils.nextTriggerMillis(alarm, fridayTen)
        assertNotNull(trigger)
        val zoned = TimeUtils.triggerAsZoned(trigger!!, zone)
        assertEquals(fridayTen.toLocalDate(), zoned.toLocalDate())
        assertEquals(11, zoned.hour)
        assertEquals(30, zoned.minute)
    }

    @Test
    fun oneShotAlarmEarlierTodayReturnsTomorrow() {
        val alarm = Alarm(hour = 9, minute = 0, repeatDays = emptyList())
        val trigger = TimeUtils.nextTriggerMillis(alarm, fridayTen)!!
        val zoned = TimeUtils.triggerAsZoned(trigger, zone)
        assertEquals(fridayTen.toLocalDate().plusDays(1), zoned.toLocalDate())
        assertEquals(9, zoned.hour)
    }

    @Test
    fun repeatingAlarmPicksNextMatchingDay() {
        val alarm = Alarm(hour = 10, minute = 30, repeatDays = listOf(5))
        val trigger = TimeUtils.nextTriggerMillis(alarm, fridayTen)!!
        val zoned = TimeUtils.triggerAsZoned(trigger, zone)
        assertEquals(fridayTen.toLocalDate(), zoned.toLocalDate())
    }

    @Test
    fun repeatingAlarmWrapsToNextWeekWhenTimePassed() {
        val alarm = Alarm(hour = 9, minute = 30, repeatDays = listOf(5))
        val trigger = TimeUtils.nextTriggerMillis(alarm, fridayTen)!!
        val zoned = TimeUtils.triggerAsZoned(trigger, zone)
        assertEquals(fridayTen.toLocalDate().plusDays(7), zoned.toLocalDate())
    }

    @Test
    fun nextTriggerForIgnoresDisabledAlarms() {
        val first = Alarm(hour = 11, minute = 0, enabled = false)
        val second = Alarm(hour = 12, minute = 0, enabled = true)
        val trigger = TimeUtils.nextTriggerFor(listOf(first, second))!!
        val zoned = TimeUtils.triggerAsZoned(trigger, zone)
        assertEquals(12, zoned.hour)
    }

    @Test
    fun formatDurationPadsCorrectly() {
        assertEquals("00:00:00", TimeUtils.formatDuration(0))
        assertEquals("00:01:05", TimeUtils.formatDuration(65_000))
        assertEquals("01:00:00", TimeUtils.formatDuration(3_600_000))
    }

    @Test
    fun weekOrderStartsOnSunday() {
        assertEquals(listOf(7, 1, 2, 3, 4, 5, 6), TimeUtils.weekOrder)
    }

    @Test
    fun remainingLabelUsesMinutesAndHours() {
        val now = fridayTen.toInstant().toEpochMilli()
        assertEquals(
            TimeUtils.RemainingUnit.MINUTES,
            TimeUtils.remainingLabel(now + 30 * 60_000L, now).unit
        )
        assertEquals(
            TimeUtils.RemainingUnit.HOURS,
            TimeUtils.remainingLabel(now + 3 * 3_600_000L, now).unit
        )
        val hoursAndMinutes = TimeUtils.remainingLabel(now + 2 * 3_600_000L + 35 * 60_000L, now)
        assertEquals(TimeUtils.RemainingUnit.HOURS_MINUTES, hoursAndMinutes.unit)
        assertEquals(2L, hoursAndMinutes.value)
        assertEquals(35L, hoursAndMinutes.extraValue)
        assertTrue(TimeUtils.remainingLabel(now + 2 * 86_400_000L, now).value >= 2)
    }

    @Test
    fun intervalAlarmTriggersAfterIntervalMinutes() {
        val alarm = Alarm(hour = 10, minute = 0, intervalMinutes = 15)
        val trigger = TimeUtils.nextTriggerMillis(alarm, fridayTen)!!
        assertEquals(fridayTen.plusMinutes(15).toInstant().toEpochMilli(), trigger)
    }

    @Test
    fun intervalAlarmStaysAlignedToStartTime() {
        val alarm = Alarm(hour = 10, minute = 0, intervalMinutes = 15)
        val atSevenMinutes = fridayTen.plusMinutes(7)
        val later = TimeUtils.nextTriggerMillis(alarm, atSevenMinutes)!!
        val zoned = TimeUtils.triggerAsZoned(later, zone)
        assertEquals(10, zoned.hour)
        assertEquals(15, zoned.minute)
    }

    @Test
    fun intervalAlarmBeforeStartTimeUsesStartTime() {
        val alarm = Alarm(hour = 11, minute = 0, intervalMinutes = 15)
        val trigger = TimeUtils.nextTriggerMillis(alarm, fridayTen)!!
        val zoned = TimeUtils.triggerAsZoned(trigger, zone)
        assertEquals(11, zoned.hour)
        assertEquals(0, zoned.minute)
    }

    @Test
    fun intervalAlarmRespectsEndTimeWindow() {
        val alarm = Alarm(hour = 10, minute = 0, endHour = 10, endMinute = 30, intervalMinutes = 15)
        val at1015 = fridayTen.plusMinutes(15)
        val trigger1 = TimeUtils.nextTriggerMillis(alarm, at1015)!!
        val zoned1 = TimeUtils.triggerAsZoned(trigger1, zone)
        assertEquals(10, zoned1.hour)
        assertEquals(30, zoned1.minute)

        val at1035 = fridayTen.plusMinutes(35)
        val trigger2 = TimeUtils.nextTriggerMillis(alarm, at1035)!!
        val zoned2 = TimeUtils.triggerAsZoned(trigger2, zone)
        assertEquals(fridayTen.toLocalDate().plusDays(1), zoned2.toLocalDate())
        assertEquals(10, zoned2.hour)
        assertEquals(0, zoned2.minute)
    }

    @Test
    fun overnightIntervalAlarmContinuesAfterMidnightOnStartRepeatDay() {
        // Friday 08:00 to Saturday 02:00, repeating every 15 minutes.
        val alarm = Alarm(
            hour = 8,
            minute = 0,
            endHour = 2,
            endMinute = 0,
            repeatDays = listOf(5),
            intervalMinutes = 15
        )
        val saturdayOne = ZonedDateTime.of(2026, 10, 24, 1, 0, 0, 0, zone)

        val trigger = TimeUtils.nextTriggerMillis(alarm, saturdayOne)!!
        val zoned = TimeUtils.triggerAsZoned(trigger, zone)

        assertEquals(saturdayOne.toLocalDate(), zoned.toLocalDate())
        assertEquals(1, zoned.hour)
        assertEquals(15, zoned.minute)
    }

    @Test
    fun overnightIntervalStopsAtEndAndWaitsForNextSelectedStartDay() {
        val alarm = Alarm(
            hour = 8,
            minute = 0,
            endHour = 2,
            endMinute = 0,
            repeatDays = listOf(5),
            intervalMinutes = 15
        )
        val saturdayAfterEnd = ZonedDateTime.of(2026, 10, 24, 2, 1, 0, 0, zone)

        val trigger = TimeUtils.nextTriggerMillis(alarm, saturdayAfterEnd)!!
        val zoned = TimeUtils.triggerAsZoned(trigger, zone)

        assertEquals(saturdayAfterEnd.toLocalDate().plusDays(6), zoned.toLocalDate())
        assertEquals(8, zoned.hour)
        assertEquals(0, zoned.minute)
    }

    @Test
    fun equalIntervalStartAndEndMeansEndOfFollowingDay() {
        val alarm = Alarm(
            hour = 8,
            minute = 0,
            endHour = 8,
            endMinute = 0,
            repeatDays = listOf(5),
            intervalMinutes = 60
        )
        val saturdaySeven = ZonedDateTime.of(2026, 10, 24, 7, 0, 0, 0, zone)

        val trigger = TimeUtils.nextTriggerMillis(alarm, saturdaySeven)!!
        val zoned = TimeUtils.triggerAsZoned(trigger, zone)

        assertEquals(saturdaySeven.toLocalDate(), zoned.toLocalDate())
        assertEquals(8, zoned.hour)
        assertEquals(0, zoned.minute)
    }

    @Test
    fun compactDurationDropsHoursBelowOneHour() {
        assertEquals("01:05", TimeUtils.formatCompactDuration(65_000))
        assertEquals("1:01:01", TimeUtils.formatCompactDuration(3_661_000))
        assertEquals("00:00", TimeUtils.formatCompactDuration(0))
    }

    @Test
    fun formatClockHandlesMidnightAndSeconds() {
        val midnight = LocalTime.of(0, 5, 7)
        assertEquals("12:05:07", TimeUtils.formatClock(midnight, false, true))
        assertEquals("ص", TimeUtils.clockSuffix(midnight, false))
        assertEquals("00:05", TimeUtils.formatClock(midnight, true, false))
    }

    @Test
    fun autoCounterDatesMoveToNextPeriod() {
        val today = LocalDate.of(2026, 12, 31)
        assertEquals(LocalDate.of(2027, 1, 1), TimeUtils.nextMonthStart(today))
        assertEquals(LocalDate.of(2027, 1, 1), TimeUtils.nextYearStart(today))
    }

    @Test
    fun monthlyOccurrenceClampsAndSkipsPassedDates() {
        val original = LocalDate.of(2026, 1, 31)
        assertEquals(
            LocalDate.of(2026, 2, 28),
            TimeUtils.nextOccurrence(original, RepeatRule.MONTHLY, LocalDate.of(2026, 2, 10))
        )
        assertEquals(
            LocalDate.of(2026, 3, 31),
            TimeUtils.nextOccurrence(original, RepeatRule.MONTHLY, LocalDate.of(2026, 3, 1))
        )
    }

    @Test
    fun yearlyOccurrenceClampsLeapDay() {
        val original = LocalDate.of(2024, 2, 29)
        assertEquals(
            LocalDate.of(2025, 2, 28),
            TimeUtils.nextOccurrence(original, RepeatRule.YEARLY, LocalDate.of(2025, 1, 1))
        )
    }

    @Test
    fun bedtimeWindowRecognizesOvernightPeriodOnBothSidesOfMidnight() {
        val start = LocalTime.of(23, 0)
        val end = LocalTime.of(7, 0)

        assertTrue(BedtimeWindow.contains(LocalTime.of(23, 0), start, end))
        assertTrue(BedtimeWindow.contains(LocalTime.of(1, 30), start, end))
        assertTrue(!BedtimeWindow.contains(LocalTime.of(12, 0), start, end))
    }

    @Test
    fun bedtimeWindowIncludesStartAndExcludesEnd() {
        val start = LocalTime.of(22, 30)
        val end = LocalTime.of(6, 15)

        assertTrue(BedtimeWindow.contains(start, start, end))
        assertTrue(!BedtimeWindow.contains(end, start, end))
    }

    @Test
    fun equalBedtimeBoundariesDoNotCreateAnAccidentalAllDayWindow() {
        val boundary = LocalTime.of(23, 0)
        assertTrue(!BedtimeWindow.contains(LocalTime.NOON, boundary, boundary))
    }

    @Test
    fun bedtimeNextOccurrenceUsesTheConfiguredLocalTime() {
        val now = ZonedDateTime.of(2026, 10, 25, 22, 0, 0, 0, zone)
        val next = TimeUtils.triggerAsZoned(
            BedtimeWindow.nextOccurrence(23, 15, now),
            zone
        )
        assertEquals(now.toLocalDate(), next.toLocalDate())
        assertEquals(23, next.hour)
        assertEquals(15, next.minute)
    }

    @Test
    fun repeatProfilesUseConfiguredWeekendDays() {
        val weekends = setOf(5, 6)
        assertEquals(setOf(1, 2, 3, 4, 7), AlarmRepeatProfiles.workdays(weekends))
        assertEquals(weekends, AlarmRepeatProfiles.weekends(weekends))
        assertEquals(emptySet<Int>(), AlarmRepeatProfiles.workdays((1..7).toSet()))
    }

    @Test
    fun alarmOptionsSurviveAppDataSanitizing() {
        val alarm = Alarm(mathChallenge = true, gradualVolume = false)
        val sanitized = AppData(
            alarms = listOf(alarm),
            settings = AppSettings(weekendDays = listOf(5, 6))
        ).sanitized().alarms.single()

        assertTrue(sanitized.mathChallenge)
        assertTrue(!sanitized.gradualVolume)
    }

    @Test
    fun silentAndVibrateRingerModesBothSuppressAlarmSound() {
        // Android ringer modes: 0 = silent, 1 = vibrate, 2 = normal.
        assertTrue(SilentMode.isSilent(0))
        assertTrue(SilentMode.isSilent(1))
        assertTrue(!SilentMode.isSilent(2))

        // Some builds report "vibrate" while the phone shows a silent icon.
        assertTrue(SilentMode.shouldSuppressAlarm(quietState(ringerMode = 1)))
    }

    @Test
    fun normalRingerWithAudibleStreamsKeepsTheAlarm() {
        assertTrue(!SilentMode.shouldSuppressAlarm(quietState()))
    }

    @Test
    fun mutedOrZeroStreamsSuppressAlarm() {
        assertTrue(SilentMode.shouldSuppressAlarm(quietState(ringVolume = 0)))
        assertTrue(SilentMode.shouldSuppressAlarm(quietState(ringMuted = true)))
        assertTrue(SilentMode.shouldSuppressAlarm(quietState(alarmVolume = 0)))
        assertTrue(SilentMode.shouldSuppressAlarm(quietState(alarmMuted = true)))
    }

    @Test
    fun anyDoNotDisturbProfileSuppressesAlarm() {
        // Interruption filters: 1 = all, 2 = priority, 3 = none, 4 = alarms.
        assertTrue(SilentMode.shouldSuppressAlarm(quietState(interruptionFilter = 3)))
        assertTrue(SilentMode.shouldSuppressAlarm(quietState(interruptionFilter = 2)))
        assertTrue(
            SilentMode.shouldSuppressAlarm(
                quietState(interruptionFilter = 0, zenMode = 2)
            )
        )
    }

    @Test
    fun unreadableFilterDoesNotSilenceAnOtherwiseAudiblePhone() {
        // 0 = INTERRUPTION_FILTER_UNKNOWN, 0 = ZEN_MODE_OFF.
        assertTrue(
            !SilentMode.shouldSuppressAlarm(
                quietState(interruptionFilter = 0, zenMode = 0)
            )
        )
    }

    @Test
    fun autoTimerMatchesMultipleKeywordsAndApps() {
        val settings = AutoTimerSettings(
            enabled = true,
            defaultMinutes = 3,
            defaultSeconds = 0,
            rules = listOf(
                AutoTimerRule(
                    packageName = "com.example.delivery",
                    keywords = listOf("arrived", "وصل"),
                    durationMinutes = 2,
                    durationSeconds = 30
                ),
                AutoTimerRule(
                    packageName = "",
                    keywords = listOf("ready"),
                    durationMinutes = 0,
                    durationSeconds = 0
                )
            )
        )
        val firstMatch = AutoTimerMatcher.findMatch(
            settings = settings,
            selfPackageName = "com.saif.alarmtimer",
            sourcePackageName = "com.example.delivery",
            title = "Order",
            body = "Driver وصل now"
        )
        assertNotNull(firstMatch)
        assertEquals(150_000L, firstMatch!!.durationMs)

        val secondMatch = AutoTimerMatcher.findMatch(
            settings = settings,
            selfPackageName = "com.saif.alarmtimer",
            sourcePackageName = "com.other.app",
            title = "Coffee is READY",
            body = ""
        )
        assertNotNull(secondMatch)
        assertEquals(180_000L, secondMatch!!.durationMs)

        val selfIgnored = AutoTimerMatcher.findMatch(
            settings = settings,
            selfPackageName = "com.saif.alarmtimer",
            sourcePackageName = "com.saif.alarmtimer",
            title = "ready",
            body = ""
        )
        assertEquals(null, selfIgnored)
    }

    @Test
    fun autoTimerMatchesArabicWithTashkeelAndAlefVariants() {
        val settings = AutoTimerSettings(
            enabled = true,
            defaultMinutes = 5,
            rules = listOf(
                AutoTimerRule(
                    packageName = "com.whatsapp",
                    keywords = listOf("تم التوصيل", "اشعار جديد"),
                    durationMinutes = 1
                )
            )
        )
        // With Tashkeel: "تَمَّ التَّوْصِيلُ"
        val matchTashkeel = AutoTimerMatcher.findMatch(
            settings = settings,
            selfPackageName = "com.saif.alarmtimer",
            sourcePackageName = "com.whatsapp",
            title = "رسالة جديدة",
            body = "تَمَّ التَّوْصِيلُ بنجاح"
        )
        assertNotNull(matchTashkeel)
        assertEquals(60_000L, matchTashkeel!!.durationMs)

        // With Hamza on Alef: "إشعار جديد" vs keyword "اشعار جديد"
        val matchAlef = AutoTimerMatcher.findMatch(
            settings = settings,
            selfPackageName = "com.saif.alarmtimer",
            sourcePackageName = "com.whatsapp",
            title = "إشعار جديد من المتجر",
            body = "تفاصيل الطلب"
        )
        assertNotNull(matchAlef)
        assertEquals(60_000L, matchAlef!!.durationMs)
    }

    @Test
    fun autoTimerExtractsDurationFromArabicAndEnglishText() {
        // Arabic minutes
        val arMins = AutoTimerMatcher.extractDurationMs("الطلب في الطريق وسيصل خلال 25 دقيقة")
        assertEquals(25 * 60_000L, arMins)

        // Eastern Arabic numerals
        val easternNums = AutoTimerMatcher.extractDurationMs("كود التحقق صالح لمدة ٥ دقائق")
        assertEquals(5 * 60_000L, easternNums)

        // Arabic seconds
        val arSecs = AutoTimerMatcher.extractDurationMs("رمز الدخول صالح لـ 90 ثانية")
        assertEquals(90_000L, arSecs)

        // English minutes
        val enMins = AutoTimerMatcher.extractDurationMs("Your driver will arrive in 15 mins")
        assertEquals(15 * 60_000L, enMins)

        // Dynamic duration override in findMatch
        val settings = AutoTimerSettings(
            enabled = true,
            defaultMinutes = 5,
            dynamicDuration = true,
            rules = listOf(
                AutoTimerRule(
                    packageName = "com.delivery.app",
                    keywords = listOf("طلبك"),
                    durationMinutes = 10 // Rule default is 10 mins
                )
            )
        )
        val match = AutoTimerMatcher.findMatch(
            settings = settings,
            selfPackageName = "com.saif.alarmtimer",
            sourcePackageName = "com.delivery.app",
            title = "حالة الطلب",
            body = "طلبك تم تجهيزه وسيصلك خلال 22 دقيقة"
        )
        assertNotNull(match)
        // Should extract 22 minutes (1320000ms) dynamically instead of rule default 10 minutes (600000ms)!
        assertEquals(22 * 60_000L, match!!.durationMs)
    }

    @Test
    fun alarmInsideADstGapStillReturnsAValidInstant() {
        val newYork = ZoneId.of("America/New_York")
        // On 2026-03-08 clocks jump from 02:00 to 03:00, so 02:30 does not exist.
        val beforeGap = ZonedDateTime.of(2026, 3, 8, 1, 0, 0, 0, newYork)
        val alarm = Alarm(hour = 2, minute = 30, repeatDays = emptyList())

        val trigger = TimeUtils.nextTriggerMillis(alarm, beforeGap)

        assertNotNull(trigger)
        val zoned = TimeUtils.triggerAsZoned(trigger!!, newYork)
        assertEquals(8, zoned.dayOfMonth)
        assertEquals(3, zoned.hour)
    }

    @Test
    fun yearlyRecurrenceClampsLeapDayToFebruaryEnd() {
        val next = TimeUtils.nextOccurrence(
            original = LocalDate.of(2024, 2, 29),
            repeat = RepeatRule.YEARLY,
            today = LocalDate.of(2026, 3, 1)
        )
        assertEquals(LocalDate.of(2027, 2, 28), next)
    }

    @Test
    fun remainingLabelSplitsMinutesHoursAndDays() {
        val now = 1_000_000_000_000L

        assertEquals(
            TimeUtils.RemainingUnit.MINUTES,
            TimeUtils.remainingLabel(now + 59 * 60_000L, now).unit
        )
        val ninety = TimeUtils.remainingLabel(now + 90 * 60_000L, now)
        assertEquals(TimeUtils.RemainingUnit.HOURS_MINUTES, ninety.unit)
        assertEquals(1L, ninety.value)
        assertEquals(30L, ninety.extraValue)
        assertEquals(
            TimeUtils.RemainingUnit.DAYS,
            TimeUtils.remainingLabel(now + 50 * 60 * 60_000L, now).unit
        )
        assertEquals(
            TimeUtils.RemainingUnit.NOW,
            TimeUtils.remainingLabel(now - 1L, now).unit
        )
    }

    @Test
    fun amPmLabelsAreInjectableForOtherLocales() {
        assertEquals("AM", TimeUtils.amPm(9, false, "AM", "PM"))
        assertEquals("PM", TimeUtils.amPm(15, false, "AM", "PM"))
        assertEquals(null, TimeUtils.amPm(15, true, "AM", "PM"))
        assertEquals("AM", TimeUtils.clockSuffix(LocalTime.of(0, 5), false, "AM", "PM"))
    }

    private fun quietState(
        ringerMode: Int = 2,
        ringVolume: Int = 5,
        ringMuted: Boolean = false,
        alarmVolume: Int = 5,
        alarmMuted: Boolean = false,
        interruptionFilter: Int = 1,
        zenMode: Int = 0
    ) = SilentMode.State(
        ringerMode = ringerMode,
        ringVolume = ringVolume,
        ringMuted = ringMuted,
        alarmVolume = alarmVolume,
        alarmMuted = alarmMuted,
        interruptionFilter = interruptionFilter,
        zenMode = zenMode
    )
}

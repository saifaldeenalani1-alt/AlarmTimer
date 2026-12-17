package com.saif.alarmtimer.widget

import kotlinx.serialization.Serializable

@Serializable
enum class WidgetType {
    CLOCK,
    CALENDAR,
    COUNTER,
    TIMER
}

@Serializable
enum class ClockWidgetType {
    DIGITAL,
    ANALOG
}

@Serializable
enum class AnalogStyle {
    CLASSIC,
    MODERN_NEON,
    MINIMAL,
    DARK_GOLD,
    SPORT
}

@Serializable
enum class DigitalFont {
    SEVEN_SEGMENT,
    TECH_MONO,
    MODERN_SANS,
    BOLD_ROUNDED,
    ELEGANT_SERIF
}

@Serializable
data class WidgetConfig(
    val type: WidgetType = WidgetType.CLOCK,
    val clockType: ClockWidgetType = ClockWidgetType.DIGITAL,
    val analogStyle: AnalogStyle = AnalogStyle.CLASSIC,
    val digitalFont: DigitalFont = DigitalFont.SEVEN_SEGMENT,
    val is24Hour: Boolean = true,
    val showAmPm: Boolean = false,
    val showDate: Boolean = true,
    val showSeconds: Boolean = false,
    val targetEventId: String = "auto_month",
    val fontSizeSp: Float = 28f,
    val textColor: Long = 0xFFFFFFFF,
    val accentColor: Long = 0xFF00E5FF,
    val backgroundColor: Long = 0xFF101014,
    val backgroundAlpha: Float = 0.85f,
    val cornerRadiusDp: Int = 20
)

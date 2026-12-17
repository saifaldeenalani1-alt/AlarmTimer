package com.saif.alarmtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.saif.alarmtimer.data.DayEvent
import com.saif.alarmtimer.util.TimeUtils
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

object WidgetBitmapUtils {

    fun getWidgetDimensionsDp(context: Context, widgetId: Int): Pair<Int, Int> {
        val manager = AppWidgetManager.getInstance(context) ?: return Pair(220, 140)
        val options = manager.getAppWidgetOptions(widgetId) ?: return Pair(220, 140)
        val isPortrait = context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT

        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)

        val w = if (isPortrait) {
            val pw = if (minW > 0) minW else maxW
            if (pw > 0) pw else 220
        } else {
            val lw = if (maxW > 0) maxW else minW
            if (lw > 0) lw else 280
        }

        val h = if (isPortrait) {
            val ph = if (maxH > 0) maxH else minH
            if (ph > 0) ph else 140
        } else {
            val lh = if (minH > 0) minH else maxH
            if (lh > 0) lh else 140
        }

        return Pair(w, h)
    }

    fun createRoundedBackground(
        widthPx: Int,
        heightPx: Int,
        color: Int,
        alpha: Float,
        cornerRadiusPx: Float,
        strokeColor: Int? = null,
        strokeWidthPx: Float = 0f
    ): Bitmap {
        val safeW = widthPx.coerceAtLeast(10)
        val safeH = heightPx.coerceAtLeast(10)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val alphaInt = (alpha.coerceIn(0f, 1f) * 255).toInt()
        val fillColor = Color.argb(
            alphaInt,
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = fillColor
        }

        val inset = strokeWidthPx / 2f
        val rect = RectF(inset, inset, safeW.toFloat() - inset, safeH.toFloat() - inset)
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, paint)

        if (strokeColor != null && strokeWidthPx > 0f) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.color = strokeColor
                this.strokeWidth = strokeWidthPx
            }
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, strokePaint)
        }

        return bitmap
    }

    fun renderCalendarBitmap(
        context: Context,
        config: WidgetConfig,
        events: List<DayEvent>,
        widthPx: Int = 640,
        heightPx: Int = 540
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
        val today = LocalDate.now()
        val firstDay = today.withDayOfMonth(1)
        val monthLength = today.lengthOfMonth()

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.textColor.toInt()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.accentColor.toInt()
        }

        // Header: Month + Year (e.g., "نوفمبر 2026")
        val monthName = today.month.getDisplayName(TextStyle.FULL, locale)
        val headerText = "$monthName ${today.year}"
        textPaint.textSize = heightPx * 0.095f
        canvas.drawText(headerText, widthPx / 2f, heightPx * 0.10f, textPaint)

        // Day of week headers
        val firstDayOfWeek = WeekFields.of(locale).firstDayOfWeek
        val daysOfWeek = (0..6).map { firstDayOfWeek.plus(it.toLong()) }

        val gridLeft = widthPx * 0.02f
        val gridRight = widthPx * 0.98f
        val gridWidth = gridRight - gridLeft
        val colWidth = gridWidth / 7f

        val daysHeaderY = heightPx * 0.185f
        val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.textColor.toInt()
            alpha = 160
            textAlign = Paint.Align.CENTER
            textSize = heightPx * 0.055f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        for (i in 0..6) {
            val dow = daysOfWeek[i]
            val dowName = dow.getDisplayName(TextStyle.NARROW, locale)
            val cx = gridLeft + i * colWidth + colWidth / 2f
            canvas.drawText(dowName, cx, daysHeaderY, subTextPaint)
        }

        // Divider line
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.textColor.toInt()
            alpha = 40
            strokeWidth = 1.5f
        }
        val dividerY = heightPx * 0.215f
        canvas.drawLine(gridLeft, dividerY, gridRight, dividerY, linePaint)

        // Days Grid: use exact row count for the month so there is no empty bottom row
        val dayOffset = (firstDay.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        val rowCount = ((dayOffset + monthLength + 6) / 7).coerceAtLeast(4)
        val gridTopEdge = heightPx * 0.235f
        val gridBottomEdge = heightPx * 0.98f
        val availableGridHeight = (gridBottomEdge - gridTopEdge).coerceAtLeast(10f)
        val rowHeight = availableGridHeight / rowCount.toFloat()
        val dayRadius = (colWidth.coerceAtMost(rowHeight) * 0.43f)

        val dayNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = (rowHeight * 0.48f).coerceAtMost(colWidth * 0.50f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val eventDays = events.mapNotNull { ev ->
            runCatching {
                val evDate = LocalDate.ofEpochDay(ev.epochDay)
                val next = TimeUtils.nextOccurrence(evDate, ev.repeat, today)
                if (next.monthValue == today.monthValue && next.year == today.year) {
                    next.dayOfMonth
                } else null
            }.getOrNull()
        }.toSet()

        for (day in 1..monthLength) {
            val cellIndex = dayOffset + (day - 1)
            val col = cellIndex % 7
            val row = cellIndex / 7

            val cx = gridLeft + col * colWidth + colWidth / 2f
            val cy = gridTopEdge + row * rowHeight + rowHeight / 2f

            val isToday = (day == today.dayOfMonth)
            if (isToday) {
                // Highlight today with filled circle
                canvas.drawCircle(cx, cy, dayRadius, accentPaint)
                dayNumPaint.color = Color.BLACK
                dayNumPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            } else {
                dayNumPaint.color = config.textColor.toInt()
                dayNumPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }

            // Draw Day text vertically centered in circle
            val textBounds = Rect()
            val textStr = day.toString()
            dayNumPaint.getTextBounds(textStr, 0, textStr.length, textBounds)
            val textY = cy + textBounds.height() / 2f
            canvas.drawText(textStr, cx, textY, dayNumPaint)

            // Draw event dot if event exists on this day
            if (eventDays.contains(day)) {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isToday) Color.BLACK else config.accentColor.toInt()
                }
                val dotY = (cy + dayRadius + 3f).coerceAtMost(heightPx - 4f)
                canvas.drawCircle(cx, dotY, 3f, dotPaint)
            }
        }

        return bitmap
    }

    fun renderAnalogClockPreview(
        widthPx: Int,
        heightPx: Int,
        style: AnalogStyle,
        hour: Int = 10,
        minute: Int = 10,
        second: Int = 30
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = widthPx / 2f
        val cy = heightPx / 2f
        val radius = (cx.coerceAtMost(cy) * 0.90f)

        val (primaryColor, accentColor, bezelColor) = when (style) {
            AnalogStyle.CLASSIC -> Triple(0xFFE6C566.toInt(), 0xFFFFFFFF.toInt(), 0xFFC5A059.toInt())
            AnalogStyle.MODERN_NEON -> Triple(0xFF00E5FF.toInt(), 0xFFD500F9.toInt(), 0xFF00E5FF.toInt())
            AnalogStyle.MINIMAL -> Triple(0xFFFFFFFF.toInt(), 0xFFE0E0E0.toInt(), 0x44FFFFFF)
            AnalogStyle.DARK_GOLD -> Triple(0xFFFFD700.toInt(), 0xFFFFF0AA.toInt(), 0xFFFFD700.toInt())
            AnalogStyle.SPORT -> Triple(0xFFFF3D00.toInt(), 0xFFFFFFFF.toInt(), 0xFF303542.toInt())
        }

        // Draw Bezel
        val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = bezelColor
            this.style = Paint.Style.STROKE
            strokeWidth = radius * 0.04f
        }
        canvas.drawCircle(cx, cy, radius, bezelPaint)

        // Hour Ticks
        for (i in 0 until 12) {
            val angle = Math.toRadians(i * 30.0)
            val isMajor = (i % 3 == 0)
            val rInner = if (isMajor) radius * 0.78f else radius * 0.84f
            val rOuter = radius * 0.92f

            val sx = cx + (rInner * sin(angle)).toFloat()
            val sy = cy - (rInner * cos(angle)).toFloat()
            val ex = cx + (rOuter * sin(angle)).toFloat()
            val ey = cy - (rOuter * cos(angle)).toFloat()

            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (isMajor) primaryColor else accentColor
                strokeWidth = if (isMajor) radius * 0.045f else radius * 0.022f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(sx, sy, ex, ey, tickPaint)
        }

        // Hour Hand
        val hourAngle = Math.toRadians((hour % 12 + minute / 60f) * 30.0)
        val hourLength = radius * 0.50f
        val hx = cx + (hourLength * sin(hourAngle)).toFloat()
        val hy = cy - (hourLength * cos(hourAngle)).toFloat()
        val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = primaryColor
            strokeWidth = radius * 0.055f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy, hx, hy, hourPaint)

        // Minute Hand
        val minAngle = Math.toRadians((minute + second / 60f) * 6.0)
        val minLength = radius * 0.75f
        val mx = cx + (minLength * sin(minAngle)).toFloat()
        val my = cy - (minLength * cos(minAngle)).toFloat()
        val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = accentColor
            strokeWidth = radius * 0.038f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy, mx, my, minPaint)

        // Center Pin
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = primaryColor
        }
        canvas.drawCircle(cx, cy, radius * 0.06f, pinPaint)

        return bitmap
    }
}

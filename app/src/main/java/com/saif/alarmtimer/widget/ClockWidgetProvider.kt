package com.saif.alarmtimer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.saif.alarmtimer.MainActivity
import com.saif.alarmtimer.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

class ClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUpdateScheduler.scheduleNextMidnight(context)
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { id ->
                    runCatching { buildViews(context, id) }.getOrNull()?.let { views ->
                        appWidgetManager.updateAppWidget(id, views)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> updateAll(context)
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val intent = Intent(context, ClockWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }

        fun updateWidget(context: Context, widgetId: Int) {
            val manager = AppWidgetManager.getInstance(context)
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { buildViews(context, widgetId) }.getOrNull()?.let { views ->
                    manager.updateAppWidget(widgetId, views)
                }
            }
        }

        private fun buildViews(context: Context, widgetId: Int): RemoteViews {
            val config = WidgetConfigStore.load(context, widgetId, WidgetType.CLOCK)
            val views = RemoteViews(context.packageName, R.layout.widget_clock)

            val (widthDp, heightDp) = WidgetBitmapUtils.getWidgetDimensionsDp(context, widgetId)
            val density = context.resources.displayMetrics.density
            val widthPx = (widthDp * density).toInt().coerceAtLeast(100)
            val heightPx = (heightDp * density).toInt().coerceAtLeast(60)

            // Dynamic rounded background matching exact widget bounds
            val bgBitmap = WidgetBitmapUtils.createRoundedBackground(
                widthPx = widthPx,
                heightPx = heightPx,
                color = config.backgroundColor.toInt(),
                alpha = config.backgroundAlpha,
                cornerRadiusPx = config.cornerRadiusDp * density,
                strokeColor = 0x33FFFFFF,
                strokeWidthPx = 1f * density
            )
            views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

            if (config.clockType == ClockWidgetType.DIGITAL) {
                views.setViewVisibility(R.id.clock_digital_container, View.VISIBLE)
                views.setViewVisibility(R.id.clock_analog_container, View.GONE)

                // Dynamic font scaling with container dimensions
                val scaleFactor = (minOf(widthDp / 180f, heightDp / 95f)).coerceIn(0.75f, 3.0f)
                val dynamicClockSize = (config.fontSizeSp * scaleFactor).coerceAtMost(heightDp * 0.46f)
                val dynamicDateSize = (12f * scaleFactor).coerceIn(10f, 22f).coerceAtMost(heightDp * 0.16f)

                val activeClockId = when (config.digitalFont) {
                    DigitalFont.SEVEN_SEGMENT -> R.id.clock_digital_7segment
                    DigitalFont.TECH_MONO -> R.id.clock_digital_mono
                    DigitalFont.MODERN_SANS -> R.id.clock_digital_sans
                    DigitalFont.BOLD_ROUNDED -> R.id.clock_digital_rounded
                    DigitalFont.ELEGANT_SERIF -> R.id.clock_digital_serif
                }

                val allClocks = listOf(
                    R.id.clock_digital_7segment,
                    R.id.clock_digital_mono,
                    R.id.clock_digital_sans,
                    R.id.clock_digital_rounded,
                    R.id.clock_digital_serif
                )

                val formatPattern = if (config.is24Hour) {
                    if (config.showSeconds) "HH:mm:ss" else "HH:mm"
                } else {
                    if (config.showAmPm) {
                        if (config.showSeconds) "hh:mm:ss a" else "hh:mm a"
                    } else {
                        if (config.showSeconds) "hh:mm:ss" else "hh:mm"
                    }
                }

                allClocks.forEach { id ->
                    if (id == activeClockId) {
                        views.setViewVisibility(id, View.VISIBLE)
                        views.setCharSequence(id, "setFormat12Hour", formatPattern)
                        views.setCharSequence(id, "setFormat24Hour", formatPattern)
                        views.setTextColor(id, config.textColor.toInt())
                        views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, dynamicClockSize)
                    } else {
                        views.setViewVisibility(id, View.GONE)
                    }
                }

                if (config.showDate && heightDp >= 65) {
                    views.setViewVisibility(R.id.clock_date_text, View.VISIBLE)
                    val today = LocalDate.now()
                    val locale = context.resources.configuration.locales[0]
                    val dateMillis = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val formattedDate = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(dateMillis))
                    views.setTextViewText(R.id.clock_date_text, formattedDate)
                    views.setTextColor(R.id.clock_date_text, config.accentColor.toInt())
                    views.setTextViewTextSize(R.id.clock_date_text, TypedValue.COMPLEX_UNIT_SP, dynamicDateSize)
                } else {
                    views.setViewVisibility(R.id.clock_date_text, View.GONE)
                }
            } else {
                views.setViewVisibility(R.id.clock_digital_container, View.GONE)
                views.setViewVisibility(R.id.clock_analog_container, View.VISIBLE)

                val activeAnalogId = when (config.analogStyle) {
                    AnalogStyle.CLASSIC -> R.id.clock_analog_classic
                    AnalogStyle.MODERN_NEON -> R.id.clock_analog_neon
                    AnalogStyle.MINIMAL -> R.id.clock_analog_minimal
                    AnalogStyle.DARK_GOLD -> R.id.clock_analog_gold
                    AnalogStyle.SPORT -> R.id.clock_analog_sport
                }

                val allAnalogs = listOf(
                    R.id.clock_analog_classic,
                    R.id.clock_analog_neon,
                    R.id.clock_analog_minimal,
                    R.id.clock_analog_gold,
                    R.id.clock_analog_sport
                )

                allAnalogs.forEach { id ->
                    views.setViewVisibility(id, if (id == activeAnalogId) View.VISIBLE else View.GONE)
                }
            }

            // Click opens MainActivity
            val openIntent = PendingIntent.getActivity(
                context,
                widgetId,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)

            return views
        }
    }
}

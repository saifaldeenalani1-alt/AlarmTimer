package com.saif.alarmtimer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.core.content.edit
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.MainActivity
import com.saif.alarmtimer.R
import com.saif.alarmtimer.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlin.math.absoluteValue

class DaysWidgetProvider : AppWidgetProvider() {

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
        private const val PREFS = "days_widget_prefs"
        const val AUTO_MONTH = "auto_month"
        const val AUTO_YEAR = "auto_year"

        fun selectionKey(widgetId: Int): String = "widget_$widgetId"

        fun savedSelection(context: Context, widgetId: Int): String {
            val config = WidgetConfigStore.load(context, widgetId, WidgetType.COUNTER)
            if (config.targetEventId.isNotBlank()) return config.targetEventId
            return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(selectionKey(widgetId), AUTO_MONTH) ?: AUTO_MONTH
        }

        fun saveSelection(context: Context, widgetId: Int, selection: String) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
                putString(selectionKey(widgetId), selection)
            }
            val existing = WidgetConfigStore.load(context, widgetId, WidgetType.COUNTER)
            WidgetConfigStore.save(context, widgetId, existing.copy(targetEventId = selection))
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, DaysWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val intent = Intent(context, DaysWidgetProvider::class.java).apply {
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

        private suspend fun buildViews(context: Context, widgetId: Int): RemoteViews {
            val app = context.applicationContext as AlarmApp
            val data = app.repository.current()
            val today = LocalDate.now()
            val locale = context.resources.configuration.locales[0]
            val config = WidgetConfigStore.load(context, widgetId, WidgetType.COUNTER)
            val selection = if (config.targetEventId.isNotBlank()) config.targetEventId else savedSelection(context, widgetId)

            var title: String
            var date: LocalDate

            when (selection) {
                AUTO_YEAR -> {
                    title = context.getString(R.string.next_year_start)
                    date = TimeUtils.nextYearStart(today)
                }
                AUTO_MONTH -> {
                    title = context.getString(R.string.next_month_start)
                    date = TimeUtils.nextMonthStart(today)
                }
                else -> {
                    val event = data.events.firstOrNull { it.id == selection }
                    if (event != null) {
                        title = event.title
                        date = TimeUtils.nextOccurrence(
                            LocalDate.ofEpochDay(event.epochDay),
                            event.repeat,
                            today
                        )
                    } else {
                        title = context.getString(R.string.next_month_start)
                        date = TimeUtils.nextMonthStart(today)
                    }
                }
            }

            if (title.isBlank()) {
                title = context.getString(R.string.app_name)
            }

            val delta = date.toEpochDay() - today.toEpochDay()
            val abs = delta.absoluteValue
            val isArabic = locale.language == "ar"
            val label = when {
                delta == 0L -> context.getString(R.string.today)
                delta > 0L -> if (isArabic) {
                    when (abs) {
                        1L -> "يوم واحد متبقٍ"
                        2L -> "يومان متبقيان"
                        in 3L..10L -> "أيام متبقية"
                        else -> "يوم متبقٍ"
                    }
                } else {
                    if (abs == 1L) "day left" else "days left"
                }
                else -> if (isArabic) {
                    when (abs) {
                        1L -> "يوم واحد مضى"
                        2L -> "يومان مضيا"
                        in 3L..10L -> "أيام مضت"
                        else -> "يوم مضى"
                    }
                } else {
                    if (abs == 1L) "day ago" else "days ago"
                }
            }
            val dateMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val formattedDate = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
                .format(Date(dateMillis))

            val views = RemoteViews(context.packageName, R.layout.widget_days)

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

            // Dynamic font scaling with container dimensions
            val scaleFactor = (minOf(widthDp / 180f, heightDp / 110f)).coerceIn(0.75f, 2.5f)
            val dynamicDaysSize = (config.fontSizeSp * scaleFactor).coerceAtMost(heightDp * 0.42f)
            val dynamicTitleSize = (14f * scaleFactor).coerceIn(11f, 22f).coerceAtMost(heightDp * 0.16f)
            val dynamicLabelSize = (13f * scaleFactor).coerceIn(10f, 20f).coerceAtMost(heightDp * 0.15f)
            val dynamicDateSize = (12f * scaleFactor).coerceIn(9f, 18f).coerceAtMost(heightDp * 0.14f)

            views.setTextViewText(R.id.widget_title, title)
            views.setTextColor(R.id.widget_title, config.textColor.toInt())
            views.setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_SP, dynamicTitleSize)

            views.setTextViewText(R.id.widget_days, delta.absoluteValue.toString())
            views.setTextColor(R.id.widget_days, config.textColor.toInt())
            views.setTextViewTextSize(R.id.widget_days, TypedValue.COMPLEX_UNIT_SP, dynamicDaysSize)

            views.setTextViewText(R.id.widget_days_label, label)
            views.setTextColor(R.id.widget_days_label, config.accentColor.toInt())
            views.setTextViewTextSize(R.id.widget_days_label, TypedValue.COMPLEX_UNIT_SP, dynamicLabelSize)

            views.setTextViewText(R.id.widget_date, formattedDate)
            views.setTextColor(R.id.widget_date, config.textColor.toInt())
            views.setTextViewTextSize(R.id.widget_date, TypedValue.COMPLEX_UNIT_SP, dynamicDateSize)

            if (heightDp < 85) {
                views.setViewVisibility(R.id.widget_customize, android.view.View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_customize, android.view.View.VISIBLE)
            }

            val openIntent = PendingIntent.getActivity(
                context,
                widgetId,
                Intent(context, MainActivity::class.java)
                    .putExtra("open_tab", 3)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)

            val configIntent = PendingIntent.getActivity(
                context,
                10_000 + widgetId,
                Intent(context, DaysWidgetConfigActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_customize, configIntent)

            return views
        }
    }
}

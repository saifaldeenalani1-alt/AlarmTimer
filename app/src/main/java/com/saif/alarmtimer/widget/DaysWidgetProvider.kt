package com.saif.alarmtimer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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

        fun savedSelection(context: Context, widgetId: Int): String =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(selectionKey(widgetId), AUTO_MONTH) ?: AUTO_MONTH

        fun saveSelection(context: Context, widgetId: Int, selection: String) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
                putString(selectionKey(widgetId), selection)
            }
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

        private suspend fun buildViews(context: Context, widgetId: Int): RemoteViews {
            val app = context.applicationContext as AlarmApp
            val data = app.repository.current()
            val today = LocalDate.now()
            val locale = context.resources.configuration.locales[0]
            val selection = savedSelection(context, widgetId)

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
            val label = when {
                delta == 0L -> context.getString(R.string.today)
                delta > 0L -> context.getString(R.string.days_left_short)
                else -> context.getString(R.string.days_ago_short)
            }
            val dateMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val formattedDate = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
                .format(Date(dateMillis))

            val views = RemoteViews(context.packageName, R.layout.widget_days)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_days, delta.absoluteValue.toString())
            views.setTextViewText(R.id.widget_days_label, label)
            views.setTextViewText(R.id.widget_date, formattedDate)

            val openIntent = PendingIntent.getActivity(
                context,
                widgetId,
                Intent(context, MainActivity::class.java)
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

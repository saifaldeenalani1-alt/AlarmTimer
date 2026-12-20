package com.saif.alarmtimer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.MainActivity
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.PomodoroStage
import com.saif.alarmtimer.data.TaskPeriodType
import com.saif.alarmtimer.data.TimedTask
import com.saif.alarmtimer.data.TimerMode
import com.saif.alarmtimer.timer.TimerEngine
import com.saif.alarmtimer.timer.TimerService
import com.saif.alarmtimer.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

class TaskWidgetProvider : AppWidgetProvider() {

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

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        appWidgetIds.forEach { prefs.remove(keyFor(it)) }
        prefs.apply()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val taskId = intent.getStringExtra(EXTRA_TASK_ID)

        when (intent.action) {
            ACTION_TASK_START_COUNTDOWN -> {
                if (!taskId.isNullOrBlank()) {
                    startTaskFromWidget(context, taskId, TimerMode.COUNTDOWN)
                }
            }
            ACTION_TASK_START_COUNTUP -> {
                if (!taskId.isNullOrBlank()) {
                    startTaskFromWidget(context, taskId, TimerMode.COUNT_UP)
                }
            }
            ACTION_TASK_START_POMODORO -> {
                if (!taskId.isNullOrBlank()) {
                    startTaskFromWidget(context, taskId, TimerMode.POMODORO)
                }
            }
            ACTION_TASK_POMODORO_NEXT -> {
                TimerService.send(context, TimerService.ACTION_POMODORO_NEXT)
                updateAll(context)
            }
            ACTION_TASK_TOGGLE -> {
                TimerService.send(context, TimerService.ACTION_TOGGLE)
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) updateWidget(context, widgetId)
                else updateAll(context)
            }
            ACTION_TASK_STOP_SAVE -> {
                TimerService.send(context, TimerService.ACTION_STOP)
                updateAll(context)
            }
            ACTION_TASK_DISCARD -> {
                TimerService.send(context, TimerService.ACTION_DISCARD)
                updateAll(context)
            }
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> updateAll(context)
        }
    }

    private fun startTaskFromWidget(context: Context, taskId: String, mode: TimerMode) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? AlarmApp ?: return@launch
                val data = app.repository.current()
                val task = data.timedTasks.firstOrNull { it.id == taskId } ?: return@launch
                val periodElapsedMs = computePeriodElapsedMs(task)
                val targetMs = task.targetMinutesPerPeriod.coerceAtLeast(1) * 60_000L
                val remainingMs = (targetMs - periodElapsedMs).coerceAtLeast(0L)
                val countdownMs = if (remainingMs >= 60_000L) remainingMs else targetMs

                val totalMs = when (mode) {
                    TimerMode.COUNTDOWN -> countdownMs
                    TimerMode.POMODORO -> task.pomodoroWorkMinutes * 60_000L
                    TimerMode.COUNT_UP -> 0L
                }
                val alertEnabled = when (mode) {
                    TimerMode.COUNTDOWN, TimerMode.POMODORO -> task.alertEnabled
                    TimerMode.COUNT_UP -> false
                }

                TimerService.startTask(
                    context = context,
                    taskId = task.id,
                    taskTitle = task.title,
                    taskIcon = task.icon,
                    taskColor = task.colorHex,
                    mode = mode,
                    totalMs = totalMs,
                    alertEnabled = alertEnabled,
                    overlayEnabled = data.settings.overlay.enabled,
                    launchActionType = task.launchActionType,
                    launchUrl = task.launchUrl,
                    launchAppPackage = task.launchAppPackage,
                    stage = PomodoroStage.WORK,
                    cycle = 1
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "task_widget_prefs"
        private const val KEY_PENDING_TASK_ID = "pending_task_id"

        const val ACTION_TASK_START_COUNTDOWN = "com.saif.alarmtimer.widget.ACTION_TASK_START_COUNTDOWN"
        const val ACTION_TASK_START_COUNTUP = "com.saif.alarmtimer.widget.ACTION_TASK_START_COUNTUP"
        const val ACTION_TASK_START_POMODORO = "com.saif.alarmtimer.widget.ACTION_TASK_START_POMODORO"
        const val ACTION_TASK_POMODORO_NEXT = "com.saif.alarmtimer.widget.ACTION_TASK_POMODORO_NEXT"
        const val ACTION_TASK_TOGGLE = "com.saif.alarmtimer.widget.ACTION_TASK_TOGGLE"
        const val ACTION_TASK_STOP_SAVE = "com.saif.alarmtimer.widget.ACTION_TASK_STOP_SAVE"
        const val ACTION_TASK_DISCARD = "com.saif.alarmtimer.widget.ACTION_TASK_DISCARD"

        private const val EXTRA_WIDGET_ID = "extra_widget_id"
        private const val EXTRA_TASK_ID = "extra_task_id"

        private fun keyFor(widgetId: Int) = "task_id_$widgetId"

        fun pinTaskWidget(context: Context, taskId: String): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = AppWidgetManager.getInstance(context) ?: return false
            if (!manager.isRequestPinAppWidgetSupported) return false

            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PENDING_TASK_ID, taskId)
                .apply()

            val provider = ComponentName(context, TaskWidgetProvider::class.java)
            return runCatching {
                manager.requestPinAppWidget(provider, null, null)
            }.getOrDefault(false)
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TaskWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val intent = Intent(context, TaskWidgetProvider::class.java).apply {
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

        private fun resolveTaskId(context: Context, widgetId: Int, tasks: List<TimedTask>): String? {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val bound = prefs.getString(keyFor(widgetId), null)
            if (bound != null && tasks.any { it.id == bound }) return bound

            val pending = prefs.getString(KEY_PENDING_TASK_ID, null)
            if (pending != null && tasks.any { it.id == pending }) {
                prefs.edit()
                    .putString(keyFor(widgetId), pending)
                    .remove(KEY_PENDING_TASK_ID)
                    .apply()
                return pending
            }
            val fallback = tasks.firstOrNull()?.id
            if (fallback != null) {
                prefs.edit().putString(keyFor(widgetId), fallback).apply()
            }
            return fallback
        }

        private fun computeLivePeriodElapsedMs(task: TimedTask, engineState: TimerEngine.State): Long {
            if (engineState.taskId != task.id || !(engineState.isActive || engineState.finished) || !engineState.countsTowardTask) {
                return 0L
            }
            val today = LocalDate.now()
            val todayIso = today.toString()
            return when (task.periodType) {
                TaskPeriodType.DAILY, TaskPeriodType.SPECIFIC_DAYS -> engineState.elapsedForDate(todayIso)
                TaskPeriodType.WEEKLY -> {
                    val wf = WeekFields.of(Locale.getDefault())
                    val startOfWeek = today.with(wf.dayOfWeek(), 1)
                    val endOfWeek = startOfWeek.plusDays(6)
                    engineState.elapsedForDates { d -> !d.isBefore(startOfWeek) && !d.isAfter(endOfWeek) }
                }
                TaskPeriodType.CUSTOM_DAYS -> {
                    val start = runCatching { LocalDate.parse(task.startDateIso) }.getOrNull() ?: today
                    val span = task.customDaysCount.coerceAtLeast(1).toLong()
                    val daysSinceStart = ChronoUnit.DAYS.between(start, today).coerceAtLeast(0L)
                    val cycleIndex = daysSinceStart / span
                    val windowStart = start.plusDays(cycleIndex * span)
                    val windowEnd = windowStart.plusDays(span - 1)
                    engineState.elapsedForDates { d -> !d.isBefore(windowStart) && !d.isAfter(windowEnd) }
                }
            }
        }

        private fun computePeriodElapsedMs(task: TimedTask): Long {
            val today = LocalDate.now()
            val todayIso = today.toString()
            return when (task.periodType) {
                TaskPeriodType.DAILY, TaskPeriodType.SPECIFIC_DAYS -> {
                    task.logs.filter { it.dateIso == todayIso }.sumOf { it.durationMs }
                }
                TaskPeriodType.WEEKLY -> {
                    val wf = WeekFields.of(Locale.getDefault())
                    val startOfWeek = today.with(wf.dayOfWeek(), 1)
                    val endOfWeek = startOfWeek.plusDays(6)
                    task.logs.filter { log ->
                        val d = runCatching { LocalDate.parse(log.dateIso) }.getOrNull()
                        d != null && !d.isBefore(startOfWeek) && !d.isAfter(endOfWeek)
                    }.sumOf { it.durationMs }
                }
                TaskPeriodType.CUSTOM_DAYS -> {
                    val start = runCatching { LocalDate.parse(task.startDateIso) }.getOrNull() ?: today
                    val span = task.customDaysCount.coerceAtLeast(1).toLong()
                    val daysSinceStart = ChronoUnit.DAYS.between(start, today).coerceAtLeast(0L)
                    val cycleIndex = daysSinceStart / span
                    val windowStart = start.plusDays(cycleIndex * span)
                    val windowEnd = windowStart.plusDays(span - 1)
                    task.logs.filter { log ->
                        val d = runCatching { LocalDate.parse(log.dateIso) }.getOrNull()
                        d != null && !d.isBefore(windowStart) && !d.isAfter(windowEnd)
                    }.sumOf { it.durationMs }
                }
            }
        }

        private suspend fun buildViews(context: Context, widgetId: Int): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_task)
            val app = context.applicationContext as? AlarmApp
            val data = app?.let { runCatching { it.repository.current() }.getOrNull() }
            val tasks = data?.timedTasks.orEmpty()
            val taskId = resolveTaskId(context, widgetId, tasks)
            val task = tasks.firstOrNull { it.id == taskId }

            val (widthDp, heightDp) = WidgetBitmapUtils.getWidgetDimensionsDp(context, widgetId)
            val density = context.resources.displayMetrics.density
            val widthPx = (widthDp * density).toInt().coerceAtLeast(100)
            val heightPx = (heightDp * density).toInt().coerceAtLeast(80)
            val accentColor = (task?.colorHex ?: 0xFF3B82F6L).toInt()
            val emeraldColor = 0xFF10B981.toInt()

            // Header tap opens app directly on Tasks tab
            val openIntent = PendingIntent.getActivity(
                context,
                7100 + widgetId,
                Intent(context, MainActivity::class.java)
                    .putExtra("open_tab", 3)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.task_widget_header, openIntent)

            if (task == null) {
                val bgBitmap = WidgetBitmapUtils.createRoundedBackground(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    color = 0xFF141824.toInt(),
                    alpha = 0.90f,
                    cornerRadiusPx = 18f * density,
                    strokeColor = accentColor,
                    strokeWidthPx = 1.5f * density
                )
                views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)
                views.setTextViewText(R.id.task_widget_title, "🎯 لا توجد مهام")
                views.setTextViewText(R.id.task_widget_progress_text, "")
                views.setTextViewText(R.id.task_widget_time_display, "00:00")
                views.setViewVisibility(R.id.task_widget_idle_controls, View.GONE)
                views.setViewVisibility(R.id.task_widget_active_controls, View.GONE)
                views.setOnClickPendingIntent(R.id.widget_root, openIntent)
                return views
            }

            val engineState = TimerEngine.state.value
            val isThisTaskActive = engineState.taskId == task.id && (engineState.isActive || engineState.finished)
            val isPomodoro = isThisTaskActive && engineState.mode == TimerMode.POMODORO
            val isPomodoroBreak = isPomodoro && engineState.pomodoroStage != PomodoroStage.WORK
            val activeAccent = when {
                isPomodoro && engineState.pomodoroStage == PomodoroStage.WORK -> 0xFFFF5252.toInt()
                isPomodoro && engineState.pomodoroStage == PomodoroStage.SHORT_BREAK -> emeraldColor
                isPomodoro && engineState.pomodoroStage == PomodoroStage.LONG_BREAK -> 0xFF3B82F6.toInt()
                else -> accentColor
            }
            val periodElapsedMs = computePeriodElapsedMs(task) + computeLivePeriodElapsedMs(task, engineState)
            val targetMs = task.targetMinutesPerPeriod.coerceAtLeast(1) * 60_000L
            val progressPct = ((periodElapsedMs * 100L) / targetMs).toInt().coerceIn(0, 100)
            val isCompleted = progressPct >= 100
            val doneMins = periodElapsedMs / 60_000L
            val targetMins = targetMs / 60_000L

            val bgBitmap = WidgetBitmapUtils.createRoundedBackground(
                widthPx = widthPx,
                heightPx = heightPx,
                color = if (isCompleted && !isThisTaskActive) 0xFF0F241E.toInt() else 0xFF141824.toInt(),
                alpha = 0.92f,
                cornerRadiusPx = 18f * density,
                strokeColor = if (isCompleted && !isThisTaskActive) emeraldColor else activeAccent,
                strokeWidthPx = if ((isCompleted && !isThisTaskActive) || isPomodoro) 2.0f * density else 1.5f * density
            )
            views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

            val headerTitle = when {
                isPomodoro && engineState.pomodoroStage == PomodoroStage.WORK ->
                    "🍅 ${task.title} (${engineState.pomodoroCycle})"
                isPomodoro && engineState.pomodoroStage == PomodoroStage.SHORT_BREAK ->
                    "☕ استراحة · ${task.title}"
                isPomodoro && engineState.pomodoroStage == PomodoroStage.LONG_BREAK ->
                    "🌿 استراحة طويلة · ${task.title}"
                else -> "${task.icon} ${task.title}"
            }
            views.setTextViewText(R.id.task_widget_title, headerTitle)
            views.setTextViewText(
                R.id.task_widget_progress_text,
                if (isCompleted) "✅ $doneMins / $targetMins د" else "$doneMins / $targetMins د"
            )
            views.setTextColor(R.id.task_widget_progress_text, if (isCompleted) emeraldColor else activeAccent)
            views.setProgressBar(R.id.task_widget_progress_bar, 100, progressPct, false)

            if (isThisTaskActive && engineState.running) {
                views.setViewVisibility(R.id.task_widget_chronometer, View.VISIBLE)
                views.setViewVisibility(R.id.task_widget_time_display, View.GONE)
                val nowRealtime = SystemClock.elapsedRealtime()
                if (engineState.mode == TimerMode.COUNTDOWN || engineState.mode == TimerMode.POMODORO) {
                    views.setChronometerCountDown(R.id.task_widget_chronometer, true)
                    views.setChronometer(
                        R.id.task_widget_chronometer,
                        nowRealtime + engineState.remainingMs,
                        null,
                        true
                    )
                } else {
                    views.setChronometerCountDown(R.id.task_widget_chronometer, false)
                    views.setChronometer(
                        R.id.task_widget_chronometer,
                        nowRealtime - engineState.elapsedMs,
                        null,
                        true
                    )
                }
                views.setTextColor(R.id.task_widget_chronometer, activeAccent)
            } else {
                views.setViewVisibility(R.id.task_widget_chronometer, View.GONE)
                views.setViewVisibility(R.id.task_widget_time_display, View.VISIBLE)
                if (isPomodoro && engineState.isAlerting) {
                    views.setTextViewText(R.id.task_widget_time_display, "التالي ▸")
                    views.setTextColor(R.id.task_widget_time_display, emeraldColor)
                } else if (isCompleted && !isThisTaskActive) {
                    views.setTextViewText(R.id.task_widget_time_display, "✅ مكتمل")
                    views.setTextColor(R.id.task_widget_time_display, emeraldColor)
                } else {
                    val displayMs = if (isThisTaskActive) {
                        engineState.displayMs
                    } else {
                        val rem = (targetMs - periodElapsedMs).coerceAtLeast(0L)
                        if (rem >= 60_000L) rem else targetMs
                    }
                    views.setTextViewText(R.id.task_widget_time_display, TimeUtils.formatDuration(displayMs))
                    views.setTextColor(R.id.task_widget_time_display, activeAccent)
                }
            }

            fun actionPendingIntent(action: String, reqCode: Int): PendingIntent {
                val i = Intent(context, TaskWidgetProvider::class.java).apply {
                    this.action = action
                    putExtra(EXTRA_WIDGET_ID, widgetId)
                    putExtra(EXTRA_TASK_ID, task.id)
                }
                return PendingIntent.getBroadcast(
                    context,
                    reqCode + widgetId * 10,
                    i,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            if (isThisTaskActive) {
                views.setViewVisibility(R.id.task_widget_idle_controls, View.GONE)
                views.setViewVisibility(R.id.task_widget_active_controls, View.VISIBLE)
                if (isPomodoro && engineState.isAlerting) {
                    views.setTextViewText(R.id.task_widget_btn_toggle, "⏭ التالي")
                    views.setOnClickPendingIntent(R.id.task_widget_btn_toggle, actionPendingIntent(ACTION_TASK_POMODORO_NEXT, 7206))
                } else {
                    views.setTextViewText(
                        R.id.task_widget_btn_toggle,
                        if (engineState.running) "⏸ مؤقت" else "▶ استئناف"
                    )
                    views.setOnClickPendingIntent(R.id.task_widget_btn_toggle, actionPendingIntent(ACTION_TASK_TOGGLE, 7203))
                }
                views.setTextViewText(
                    R.id.task_widget_btn_stop_save,
                    if (isPomodoroBreak) "⏹ إنهاء" else "⏹ حفظ"
                )
                if (isPomodoroBreak) {
                    views.setTextViewText(R.id.task_widget_btn_discard, "⏭")
                    views.setOnClickPendingIntent(R.id.task_widget_btn_discard, actionPendingIntent(ACTION_TASK_POMODORO_NEXT, 7207))
                } else {
                    views.setTextViewText(R.id.task_widget_btn_discard, "↺")
                    views.setOnClickPendingIntent(R.id.task_widget_btn_discard, actionPendingIntent(ACTION_TASK_DISCARD, 7205))
                }
            } else {
                views.setViewVisibility(R.id.task_widget_idle_controls, View.VISIBLE)
                views.setViewVisibility(R.id.task_widget_active_controls, View.GONE)
                if (isCompleted) {
                    views.setViewVisibility(R.id.task_widget_btn_countdown, View.GONE)
                    views.setTextViewText(R.id.task_widget_btn_countup, "⏱ إضافي")
                } else {
                    views.setViewVisibility(R.id.task_widget_btn_countdown, View.VISIBLE)
                    views.setTextViewText(R.id.task_widget_btn_countup, "⏱ تصاعدي")
                }
            }

            views.setOnClickPendingIntent(R.id.task_widget_btn_countdown, actionPendingIntent(ACTION_TASK_START_COUNTDOWN, 7201))
            views.setOnClickPendingIntent(R.id.task_widget_btn_countup, actionPendingIntent(ACTION_TASK_START_COUNTUP, 7202))
            views.setOnClickPendingIntent(R.id.task_widget_btn_pomodoro, actionPendingIntent(ACTION_TASK_START_POMODORO, 7208))
            views.setOnClickPendingIntent(R.id.task_widget_btn_stop_save, actionPendingIntent(ACTION_TASK_STOP_SAVE, 7204))

            return views
        }
    }
}

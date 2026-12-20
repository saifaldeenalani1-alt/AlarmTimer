package com.saif.alarmtimer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.data.PomodoroStage
import com.saif.alarmtimer.data.TaskLaunchActionType
import com.saif.alarmtimer.data.TaskPeriodType
import com.saif.alarmtimer.data.TimedTask
import com.saif.alarmtimer.data.TimerMode
import com.saif.alarmtimer.timer.TimerEngine
import com.saif.alarmtimer.timer.TimerService
import com.saif.alarmtimer.ui.theme.LocalThemeVisualSpec
import com.saif.alarmtimer.ui.theme.appCardBorder
import com.saif.alarmtimer.util.LaunchableAppInfo
import com.saif.alarmtimer.util.TaskLaunchUtils
import com.saif.alarmtimer.util.TimeUtils
import com.saif.alarmtimer.widget.TaskWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

private val FOLDER_ICONS = listOf(
    "📚", "💻", "📖", "🕌", "🏋️", "🎨",
    "✍️", "🎧", "🧠", "🗣️", "🧪", "💼"
)

private val FOLDER_COLORS = listOf(
    0xFF3B82F6L, // Blue
    0xFF10B981L, // Emerald
    0xFFEF4444L, // Coral Red
    0xFFF59E0BL, // Amber
    0xFF8B5CF6L, // Violet
    0xFFEC4899L, // Pink
    0xFF06B6D4L, // Cyan
    0xFFF97316L  // Orange
)

private data class FolderProgressInfo(
    val periodElapsedMs: Long,
    val periodTargetMs: Long,
    val totalElapsedMs: Long,
    val totalGoalMs: Long,
    val periodLabel: String,
    val isScheduledToday: Boolean
)

private data class BarBucket(
    val label: String,
    val minutes: Int,
    val targetMinutes: Int,
    val isCurrent: Boolean = false
)

private data class TaskDashboardStats(
    val totalElapsedMs: Long,
    val totalGoalMs: Long,
    val commitmentPercent: Int,
    val currentStreakDays: Int,
    val sessionCount: Int,
    val avgSessionMs: Long,
    val dailyBars: List<BarBucket>,
    val weeklyBars: List<BarBucket>,
    val monthlyBars: List<BarBucket>,
    val heatmapDays: List<Pair<LocalDate, Float>> // date -> completion ratio 0f..1f+
)

private fun computeFolderProgress(
    task: TimedTask,
    liveState: TimerEngine.State?
): FolderProgressInfo {
    val today = LocalDate.now()
    val todayIso = today.toString()
    val targetMs = task.targetMinutesPerPeriod.coerceAtLeast(1) * 60_000L
    val totalGoalMs = task.totalGoalMinutes.coerceAtLeast(0) * 60_000L
    val activeForTask = liveState != null && liveState.taskId == task.id && liveState.isActive && liveState.countsTowardTask

    val (periodLogsMs, livePeriodMs) = when (task.periodType) {
        TaskPeriodType.DAILY, TaskPeriodType.SPECIFIC_DAYS -> {
            val saved = task.logs.filter { it.dateIso == todayIso }.sumOf { it.durationMs }
            val live = if (activeForTask) liveState!!.elapsedForDate(todayIso) else 0L
            saved to live
        }
        TaskPeriodType.WEEKLY -> {
            val wf = WeekFields.of(Locale.getDefault())
            val startOfWeek = today.with(wf.dayOfWeek(), 1)
            val endOfWeek = startOfWeek.plusDays(6)
            val saved = task.logs.filter { log ->
                val d = runCatching { LocalDate.parse(log.dateIso) }.getOrNull()
                d != null && !d.isBefore(startOfWeek) && !d.isAfter(endOfWeek)
            }.sumOf { it.durationMs }
            val live = if (activeForTask) {
                liveState!!.elapsedForDates { d -> !d.isBefore(startOfWeek) && !d.isAfter(endOfWeek) }
            } else 0L
            saved to live
        }
        TaskPeriodType.CUSTOM_DAYS -> {
            val start = runCatching { LocalDate.parse(task.startDateIso) }.getOrNull() ?: today
            val span = task.customDaysCount.coerceAtLeast(1).toLong()
            val daysSinceStart = ChronoUnit.DAYS.between(start, today).coerceAtLeast(0L)
            val cycleIndex = daysSinceStart / span
            val windowStart = start.plusDays(cycleIndex * span)
            val windowEnd = windowStart.plusDays(span - 1)
            val saved = task.logs.filter { log ->
                val d = runCatching { LocalDate.parse(log.dateIso) }.getOrNull()
                d != null && !d.isBefore(windowStart) && !d.isAfter(windowEnd)
            }.sumOf { it.durationMs }
            val live = if (activeForTask) {
                liveState!!.elapsedForDates { d -> !d.isBefore(windowStart) && !d.isAfter(windowEnd) }
            } else 0L
            saved to live
        }
    }

    val periodLabel = when (task.periodType) {
        TaskPeriodType.DAILY -> "يومي"
        TaskPeriodType.WEEKLY -> "أسبوعي"
        TaskPeriodType.SPECIFIC_DAYS -> "أيام محددة"
        TaskPeriodType.CUSTOM_DAYS -> "كل ${task.customDaysCount} يوم"
    }

    val isScheduledToday = when (task.periodType) {
        TaskPeriodType.SPECIFIC_DAYS -> today.dayOfWeek.value in task.activeDays
        else -> true
    }

    val totalLogsMs = task.logs.sumOf { it.durationMs }
    val liveTotalMs = if (activeForTask) liveState!!.elapsedMs else 0L
    return FolderProgressInfo(
        periodElapsedMs = periodLogsMs + livePeriodMs,
        periodTargetMs = targetMs,
        totalElapsedMs = totalLogsMs + liveTotalMs,
        totalGoalMs = totalGoalMs,
        periodLabel = periodLabel,
        isScheduledToday = isScheduledToday
    )
}

private fun computeDashboardStats(task: TimedTask, liveElapsedMs: Long): TaskDashboardStats {
    val today = LocalDate.now()
    val todayIso = today.toString()
    val locale = Locale("ar")

    // Group logs by dateIso
    val msByDate = mutableMapOf<LocalDate, Long>()
    task.logs.forEach { log ->
        val d = runCatching { LocalDate.parse(log.dateIso) }.getOrNull() ?: return@forEach
        msByDate[d] = (msByDate[d] ?: 0L) + log.durationMs
    }
    if (liveElapsedMs > 0L) {
        msByDate[today] = (msByDate[today] ?: 0L) + liveElapsedMs
    }

    val dailyEquivalentTargetMins = when (task.periodType) {
        TaskPeriodType.DAILY, TaskPeriodType.SPECIFIC_DAYS -> task.targetMinutesPerPeriod.coerceAtLeast(1)
        TaskPeriodType.WEEKLY -> (task.targetMinutesPerPeriod / 7).coerceAtLeast(1)
        TaskPeriodType.CUSTOM_DAYS -> (task.targetMinutesPerPeriod / task.customDaysCount.coerceAtLeast(1)).coerceAtLeast(1)
    }
    val dailyTargetMs = dailyEquivalentTargetMins * 60_000L

    // Last 7 days bar chart
    val dailyBars = (6 downTo 0).map { offset ->
        val d = today.minusDays(offset.toLong())
        val mins = ((msByDate[d] ?: 0L) / 60_000L).toInt()
        val label = d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
        BarBucket(
            label = label,
            minutes = mins,
            targetMinutes = dailyEquivalentTargetMins,
            isCurrent = offset == 0
        )
    }

    // Last 6 weeks bar chart
    val wf = WeekFields.of(Locale.getDefault())
    val currentWeekStart = today.with(wf.dayOfWeek(), 1)
    val weeklyTargetMins = when (task.periodType) {
        TaskPeriodType.WEEKLY -> task.targetMinutesPerPeriod.coerceAtLeast(1)
        TaskPeriodType.SPECIFIC_DAYS -> task.targetMinutesPerPeriod * task.activeDays.size.coerceAtLeast(1)
        TaskPeriodType.DAILY -> task.targetMinutesPerPeriod * 7
        TaskPeriodType.CUSTOM_DAYS -> ((task.targetMinutesPerPeriod.toFloat() / task.customDaysCount.coerceAtLeast(1)) * 7f).toInt().coerceAtLeast(1)
    }
    val weeklyBars = (5 downTo 0).map { wOffset ->
        val wStart = currentWeekStart.minusWeeks(wOffset.toLong())
        val wEnd = wStart.plusDays(6)
        var sumMs = 0L
        var cur = wStart
        while (!cur.isAfter(wEnd)) {
            sumMs += msByDate[cur] ?: 0L
            cur = cur.plusDays(1)
        }
        val label = if (wOffset == 0) "هذا" else "${wStart.dayOfMonth}/${wStart.monthValue}"
        BarBucket(
            label = label,
            minutes = (sumMs / 60_000L).toInt(),
            targetMinutes = weeklyTargetMins,
            isCurrent = wOffset == 0
        )
    }

    // Last 6 months bar chart
    val currentYm = YearMonth.from(today)
    val monthlyTargetMins = dailyEquivalentTargetMins * 30
    val monthlyBars = (5 downTo 0).map { mOffset ->
        val ym = currentYm.minusMonths(mOffset.toLong())
        val sumMs = msByDate.entries
            .filter { (d, _) -> d.year == ym.year && d.monthValue == ym.monthValue }
            .sumOf { it.value }
        val label = ym.month.getDisplayName(TextStyle.SHORT, locale)
        BarBucket(
            label = label,
            minutes = (sumMs / 60_000L).toInt(),
            targetMinutes = monthlyTargetMins,
            isCurrent = mOffset == 0
        )
    }

    // 28-day heatmap
    val heatmapDays = (27 downTo 0).map { offset ->
        val d = today.minusDays(offset.toLong())
        val elapsed = msByDate[d] ?: 0L
        val ratio = (elapsed.toFloat() / dailyTargetMs.toFloat()).coerceAtLeast(0f)
        d to ratio
    }

    // Commitment rate over active window (since task start date, capped to last 30 days)
    val startDate = runCatching { LocalDate.parse(task.startDateIso) }.getOrNull() ?: today
    val windowStart = maxOf(startDate, today.minusDays(29))
    var scheduledDays = 0
    var metDays = 0
    var dCursor = windowStart
    while (!dCursor.isAfter(today)) {
        val isActiveDay = task.periodType != TaskPeriodType.SPECIFIC_DAYS || dCursor.dayOfWeek.value in task.activeDays
        if (isActiveDay) {
            scheduledDays++
            val dayMs = msByDate[dCursor] ?: 0L
            if (dayMs >= dailyTargetMs) {
                metDays++
            }
        }
        dCursor = dCursor.plusDays(1)
    }
    val commitmentPct = if (scheduledDays > 0) ((metDays * 100) / scheduledDays).coerceIn(0, 100) else 0

    // Current streak (consecutive scheduled days ending today or yesterday meeting target)
    var streak = 0
    var checkDay = today
    // If today hasn't met target yet, check starting from yesterday
    if ((msByDate[today] ?: 0L) < dailyTargetMs) {
        checkDay = today.minusDays(1)
    }
    for (i in 0 until 365) {
        val isActiveDay = task.periodType != TaskPeriodType.SPECIFIC_DAYS || checkDay.dayOfWeek.value in task.activeDays
        if (isActiveDay) {
            if ((msByDate[checkDay] ?: 0L) >= dailyTargetMs) {
                streak++
            } else {
                break
            }
        }
        checkDay = checkDay.minusDays(1)
    }

    val totalElapsedMs = task.logs.sumOf { it.durationMs } + liveElapsedMs
    val sessionCount = task.logs.size
    val avgSessionMs = if (sessionCount > 0) task.logs.sumOf { it.durationMs } / sessionCount else 0L

    return TaskDashboardStats(
        totalElapsedMs = totalElapsedMs,
        totalGoalMs = task.totalGoalMinutes.coerceAtLeast(0) * 60_000L,
        commitmentPercent = commitmentPct,
        currentStreakDays = streak,
        sessionCount = sessionCount,
        avgSessionMs = avgSessionMs,
        dailyBars = dailyBars,
        weeklyBars = weeklyBars,
        monthlyBars = monthlyBars,
        heatmapDays = heatmapDays
    )
}

private fun formatDurationCompact(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val seconds = ((ms % 60_000L) / 1000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return when {
        hours > 0L && mins > 0L -> "${hours} س ${mins} د"
        hours > 0L -> "${hours} س"
        mins > 0L -> "${mins} د"
        seconds > 0L -> "${seconds} ث"
        else -> "0 د"
    }
}

@Composable
fun TasksScreen(
    repository: AppRepository,
    data: AppData,
    snackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by TimerEngine.state.collectAsStateWithLifecycle()
    val tasks = data.timedTasks

    var openTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TimedTask?>(null) }
    var manualLogTarget by remember { mutableStateOf<TimedTask?>(null) }
    var deleteTarget by remember { mutableStateOf<TimedTask?>(null) }

    val openedTask = remember(tasks, openTaskId) {
        openTaskId?.let { id -> tasks.firstOrNull { it.id == id } }
    }

    if (openedTask != null) {
        BackHandler { openTaskId = null }
        TaskFolderDashboardScreen(
            task = openedTask,
            data = data,
            state = state,
            onBack = { openTaskId = null },
            onEdit = {
                editingTask = openedTask
                showEditor = true
            },
            onDelete = { deleteTarget = openedTask },
            onManualLog = { manualLogTarget = openedTask },
            onPinWidget = {
                val pinned = TaskWidgetProvider.pinTaskWidget(context, openedTask.id)
                snackbar(
                    if (pinned) "تم إرسال طلب إضافة ويدجيت «${openedTask.title}» للشاشة الرئيسية"
                    else "يمكنك إضافة ويدجيت «مؤقت المهام» من قائمة الويدجيت على الشاشة الرئيسية"
                )
            },
            onDeleteLog = { sessionId ->
                scope.launch {
                    repository.deleteTaskSession(openedTask.id, sessionId)
                    TaskWidgetProvider.updateAll(context)
                }
            },
            onClearToday = {
                scope.launch {
                    repository.clearTaskSessionsForDate(openedTask.id)
                    TaskWidgetProvider.updateAll(context)
                }
                snackbar("تم تصفير جلسات اليوم لـ «${openedTask.title}»")
            },
            onClearAll = {
                scope.launch {
                    repository.clearAllTaskSessions(openedTask.id)
                    TaskWidgetProvider.updateAll(context)
                }
                snackbar("تم تصفير كامل سجل «${openedTask.title}»")
            },
            snackbar = snackbar
        )
    } else {
        val todayIso = LocalDate.now().toString()
        val todayTotalMs = remember(tasks, todayIso, state.taskId, state.elapsedMs, state.isActive, state.mode, state.pomodoroStage, state.elapsedByDate) {
            val savedToday = tasks.sumOf { t -> t.logs.filter { it.dateIso == todayIso }.sumOf { it.durationMs } }
            val live = if (state.isActive && state.countsTowardTask) state.elapsedForDate(todayIso) else 0L
            savedToday + live
        }
        val completedCount = remember(tasks, todayIso, state.taskId, state.elapsedMs, state.isActive, state.mode, state.pomodoroStage, state.elapsedByDate) {
            tasks.count { t ->
                val p = computeFolderProgress(t, state)
                p.periodElapsedMs >= p.periodTargetMs
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المهام",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (tasks.isNotEmpty()) {
                            "المكتمل: $completedCount من ${tasks.size} • إنجاز اليوم: ${formatDurationCompact(todayTotalMs)}"
                        } else {
                            "إنجاز اليوم: ${formatDurationCompact(todayTotalMs)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (tasks.isNotEmpty() && completedCount == tasks.size) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (tasks.isNotEmpty() && completedCount == tasks.size) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
                Button(
                    onClick = {
                        editingTask = null
                        showEditor = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("مهمة جديدة", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }

            // Live Active Task Banner
            if (state.taskId != null && (state.isActive || state.finished)) {
                ActiveTaskBanner(
                    state = state,
                    fallbackTitle = tasks.firstOrNull { it.id == state.taskId }?.title.orEmpty(),
                    onOpenFolder = { openTaskId = state.taskId },
                    snackbar = snackbar
                )
            }

            if (tasks.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    border = appCardBorder(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("📁", fontSize = 42.sp)
                        Text(
                            text = "أنشئ أول مجلد مهمة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "كل مهمة لها مجلد مستقل يعرض داشبورد تفصيلياً للالتزام اليومي والأسبوعي والشهري، مع مؤقت تنازلي وتصاعدي واحتساب تراكمي دقيق.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                tasks.forEach { task ->
                    val isThisRunning = state.taskId == task.id && state.isActive
                    val info = remember(task, state.taskId, state.elapsedMs, state.elapsedByDate, state.isActive, state.mode, state.pomodoroStage, todayIso) {
                        computeFolderProgress(task, state)
                    }
                    val accent = Color(task.colorHex)
                    val periodPct = ((info.periodElapsedMs.toFloat() / info.periodTargetMs.toFloat()) * 100f).toInt()
                    val periodReached = info.periodElapsedMs >= info.periodTargetMs
                    val completedBadgeText = when (task.periodType) {
                        TaskPeriodType.DAILY, TaskPeriodType.SPECIFIC_DAYS -> "مكتملة اليوم"
                        TaskPeriodType.WEEKLY -> "مكتملة للأسبوع"
                        TaskPeriodType.CUSTOM_DAYS -> "مكتملة للفترة"
                    }
                    val completedGoalPhrase = when (task.periodType) {
                        TaskPeriodType.DAILY, TaskPeriodType.SPECIFIC_DAYS -> "تم إتمام هدف اليوم"
                        TaskPeriodType.WEEKLY -> "تم إتمام هدف الأسبوع"
                        TaskPeriodType.CUSTOM_DAYS -> "تم إتمام هدف الفترة"
                    }
                    val emerald = Color(0xFF10B981)
                    val cardBg = if (periodReached && !isThisRunning) {
                        emerald.copy(alpha = 0.07f).compositeOver(MaterialTheme.colorScheme.surface)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }

                    // Folder-style Task Card (tap anywhere to open Folder Dashboard)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openTaskId = task.id },
                        shape = MaterialTheme.shapes.large,
                        border = when {
                            isThisRunning -> BorderStroke(1.8.dp, accent)
                            periodReached -> BorderStroke(1.5.dp, emerald.copy(alpha = 0.75f))
                            else -> appCardBorder()
                        },
                        elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
                        colors = CardDefaults.cardColors(containerColor = cardBg)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Folder header row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(46.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (periodReached) emerald.copy(alpha = 0.16f) else accent.copy(alpha = 0.16f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (periodReached) emerald.copy(alpha = 0.65f) else accent.copy(alpha = 0.55f)
                                        ),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(task.icon, fontSize = 22.sp)
                                        }
                                    }
                                    if (periodReached) {
                                        Surface(
                                            shape = CircleShape,
                                            color = emerald,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .align(Alignment.BottomEnd)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = "مكتملة",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (periodReached) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = emerald.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, emerald.copy(alpha = 0.45f))
                                            ) {
                                                Text(
                                                    text = "✓ $completedBadgeText",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = emerald,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else {
                                            Icon(
                                                Icons.Rounded.FolderOpen,
                                                contentDescription = null,
                                                tint = accent.copy(alpha = 0.75f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = info.periodLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = "التراكمي: ${formatDurationCompact(info.totalElapsedMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val launchHint = when {
                                        task.launchActionType == TaskLaunchActionType.URL && task.launchUrl.isNotBlank() ->
                                            "🔗 يفتح رابطاً عند البدء"
                                        task.launchActionType == TaskLaunchActionType.APP && task.launchAppPackage.isNotBlank() ->
                                            "📱 يفتح: ${task.launchAppLabel.ifBlank { task.launchAppPackage }}"
                                        else -> null
                                    }
                                    if (launchHint != null) {
                                        Text(
                                            text = launchHint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val pinned = TaskWidgetProvider.pinTaskWidget(context, task.id)
                                        snackbar(
                                            if (pinned) "تم إرسال طلب إضافة ويدجيت «${task.title}» للشاشة الرئيسية"
                                            else "يمكنك إضافة ويدجيت «مؤقت المهام» من قائمة الويدجيت"
                                        )
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AddToHomeScreen,
                                        contentDescription = "إضافة للشاشة الرئيسية",
                                        tint = accent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Icon(
                                    Icons.Rounded.ChevronLeft,
                                    contentDescription = "فتح المجلد",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            // Period Progress bar
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (periodReached) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFF10B981),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = "${formatDurationCompact(info.periodElapsedMs)} / ${formatDurationCompact(info.periodTargetMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (periodReached) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "$periodPct%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (periodReached) Color(0xFF10B981) else accent
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (info.periodElapsedMs.toFloat() / info.periodTargetMs.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = if (periodReached) Color(0xFF10B981) else accent,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }

                            // Quick Action Buttons (or Completed Banner when goal reached)
                            if (periodReached && !isThisRunning) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = emerald.copy(alpha = 0.15f),
                                        border = BorderStroke(1.dp, emerald.copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = emerald,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = completedGoalPhrase,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = emerald,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            TimerService.startTask(
                                                context = context,
                                                taskId = task.id,
                                                taskTitle = task.title,
                                                taskIcon = task.icon,
                                                taskColor = task.colorHex,
                                                mode = TimerMode.COUNT_UP,
                                                totalMs = 0L,
                                                alertEnabled = false,
                                                overlayEnabled = data.settings.overlay.enabled,
                                                launchActionType = task.launchActionType,
                                                launchUrl = task.launchUrl,
                                                launchAppPackage = task.launchAppPackage
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("+ إضافي", fontSize = 12.sp, maxLines = 1, softWrap = false)
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val rem = (info.periodTargetMs - info.periodElapsedMs).coerceAtLeast(0L)
                                    val countdownMs = if (rem >= 60_000L) rem else info.periodTargetMs

                                    Button(
                                        onClick = {
                                            TimerService.startTask(
                                                context = context,
                                                taskId = task.id,
                                                taskTitle = task.title,
                                                taskIcon = task.icon,
                                                taskColor = task.colorHex,
                                                mode = TimerMode.COUNTDOWN,
                                                totalMs = countdownMs,
                                                alertEnabled = task.alertEnabled,
                                                overlayEnabled = data.settings.overlay.enabled,
                                                launchActionType = task.launchActionType,
                                                launchUrl = task.launchUrl,
                                                launchAppPackage = task.launchAppPackage
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent)
                                    ) {
                                        Icon(Icons.Rounded.HourglassBottom, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("تنازلي", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            TimerService.startTask(
                                                context = context,
                                                taskId = task.id,
                                                taskTitle = task.title,
                                                taskIcon = task.icon,
                                                taskColor = task.colorHex,
                                                mode = TimerMode.COUNT_UP,
                                                totalMs = 0L,
                                                alertEnabled = false,
                                                overlayEnabled = data.settings.overlay.enabled,
                                                launchActionType = task.launchActionType,
                                                launchUrl = task.launchUrl,
                                                launchAppPackage = task.launchAppPackage
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("تصاعدي", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            TimerService.startTask(
                                                context = context,
                                                taskId = task.id,
                                                taskTitle = task.title,
                                                taskIcon = task.icon,
                                                taskColor = task.colorHex,
                                                mode = TimerMode.POMODORO,
                                                totalMs = task.pomodoroWorkMinutes * 60_000L,
                                                alertEnabled = task.alertEnabled,
                                                overlayEnabled = data.settings.overlay.enabled,
                                                launchActionType = task.launchActionType,
                                                launchUrl = task.launchUrl,
                                                launchAppPackage = task.launchAppPackage,
                                                stage = PomodoroStage.WORK,
                                                cycle = 1
                                            )
                                        },
                                        modifier = Modifier.weight(1.08f),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = Color(0xFFEF4444).copy(alpha = 0.14f),
                                            contentColor = Color(0xFFDC2626)
                                        )
                                    ) {
                                        Text("🍅", fontSize = 12.sp)
                                        Spacer(Modifier.width(3.dp))
                                        Text("بومودورو", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }

                                    OutlinedButton(
                                        onClick = { manualLogTarget = task },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        modifier = Modifier.width(38.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "تسجيل يدوي",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        FolderTaskEditorDialog(
            initial = editingTask,
            onDismiss = {
                showEditor = false
                editingTask = null
            },
            onSave = { saved ->
                scope.launch {
                    repository.upsertTimedTask(saved)
                    TaskWidgetProvider.updateAll(context)
                }
                showEditor = false
                editingTask = null
            }
        )
    }

    manualLogTarget?.let { target ->
        FolderManualLogDialog(
            task = target,
            onDismiss = { manualLogTarget = null },
            onAdd = { mins ->
                scope.launch {
                    repository.recordTaskSession(target.id, mins * 60_000L)
                    TaskWidgetProvider.updateAll(context)
                }
                snackbar("تم إضافة $mins دقيقة إلى «${target.title}»")
                manualLogTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف مجلد المهمة") },
            text = { Text("هل تريد حذف «${target.title}» وجميع سجلاتها وإحصائياتها؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (openTaskId == target.id) openTaskId = null
                        scope.launch {
                            repository.deleteTimedTask(target.id)
                            TaskWidgetProvider.updateAll(context)
                        }
                        deleteTarget = null
                    }
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun TaskFolderDashboardScreen(
    task: TimedTask,
    data: AppData,
    state: TimerEngine.State,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onManualLog: () -> Unit,
    onPinWidget: () -> Unit,
    onDeleteLog: (String) -> Unit,
    onClearToday: () -> Unit,
    onClearAll: () -> Unit,
    snackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val accent = Color(task.colorHex)
    val isThisRunning = state.taskId == task.id && (state.isActive || state.finished)
    val todayIso = LocalDate.now().toString()
    val liveTodayMs = if (state.taskId == task.id && state.isActive && state.countsTowardTask) {
        state.elapsedForDate(todayIso)
    } else 0L

    val folderInfo = remember(task, state.taskId, state.elapsedMs, state.elapsedByDate, state.isActive, state.mode, state.pomodoroStage, todayIso) {
        computeFolderProgress(task, state)
    }
    val stats = remember(task, liveTodayMs, todayIso) { computeDashboardStats(task, liveTodayMs) }
    var chartTab by rememberSaveable { mutableIntStateOf(0) } // 0: أيام, 1: أسابيع, 2: أشهر
    var confirmClearAll by remember { mutableStateOf(false) }

    val hasTodayLogs = remember(task.logs, todayIso) { task.logs.any { it.dateIso == todayIso } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Navigation Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
            ) {
                Text(task.icon, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${folderInfo.periodLabel} • الهدف: ${formatDurationCompact(folderInfo.periodTargetMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
                val dashLaunchLabel = when {
                    task.launchActionType == TaskLaunchActionType.URL && task.launchUrl.isNotBlank() ->
                        "🔗 ${task.launchUrl}"
                    task.launchActionType == TaskLaunchActionType.APP && task.launchAppPackage.isNotBlank() ->
                        "📱 ${task.launchAppLabel.ifBlank { task.launchAppPackage }}"
                    else -> null
                }
                if (dashLaunchLabel != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { TaskLaunchUtils.launchIfConfigured(context, task) }
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = dashLaunchLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.OpenInNew,
                            contentDescription = "فتح",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
            IconButton(onClick = onPinWidget, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.AddToHomeScreen, contentDescription = "ويدجيت", tint = accent, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "تعديل", modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
            }
        }

        // Live Timer / Start Controls Card
        if (isThisRunning) {
            ActiveTaskBanner(
                state = state,
                fallbackTitle = task.title,
                onOpenFolder = {},
                snackbar = snackbar
            )
        } else {
            val rem = (folderInfo.periodTargetMs - folderInfo.periodElapsedMs).coerceAtLeast(0L)
            val countdownMs = if (rem >= 60_000L) rem else folderInfo.periodTargetMs
            val periodPct = ((folderInfo.periodElapsedMs.toFloat() / folderInfo.periodTargetMs.toFloat()) * 100f).toInt()
            val periodReached = folderInfo.periodElapsedMs >= folderInfo.periodTargetMs
            val emerald = Color(0xFF10B981)
            val completedBannerTitle = when (task.periodType) {
                TaskPeriodType.DAILY, TaskPeriodType.SPECIFIC_DAYS -> "أحسنت! تم إتمام هدف اليوم بنجاح"
                TaskPeriodType.WEEKLY -> "أحسنت! تم إتمام هدف الأسبوع بنجاح"
                TaskPeriodType.CUSTOM_DAYS -> "أحسنت! تم إتمام هدف الفترة بنجاح"
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                border = if (periodReached) BorderStroke(1.5.dp, emerald.copy(alpha = 0.75f)) else appCardBorder(),
                colors = CardDefaults.cardColors(
                    containerColor = if (periodReached) {
                        emerald.copy(alpha = 0.07f).compositeOver(MaterialTheme.colorScheme.surface)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (periodReached) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = emerald.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, emerald.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = emerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = completedBannerTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = emerald
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تقدم الفترة الحالية: ${formatDurationCompact(folderInfo.periodElapsedMs)} / ${formatDurationCompact(folderInfo.periodTargetMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (periodReached) emerald else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$periodPct%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (periodReached) emerald else accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (folderInfo.periodElapsedMs.toFloat() / folderInfo.periodTargetMs.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (periodReached) emerald else accent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!periodReached) {
                            Button(
                                onClick = {
                                    TimerService.startTask(
                                        context = context,
                                        taskId = task.id,
                                        taskTitle = task.title,
                                        taskIcon = task.icon,
                                        taskColor = task.colorHex,
                                        mode = TimerMode.COUNTDOWN,
                                        totalMs = countdownMs,
                                        alertEnabled = task.alertEnabled,
                                        overlayEnabled = data.settings.overlay.enabled,
                                        launchActionType = task.launchActionType,
                                        launchUrl = task.launchUrl,
                                        launchAppPackage = task.launchAppPackage
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 9.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accent)
                            ) {
                                Icon(Icons.Rounded.HourglassBottom, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("تنازلي", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                TimerService.startTask(
                                    context = context,
                                    taskId = task.id,
                                    taskTitle = task.title,
                                    taskIcon = task.icon,
                                    taskColor = task.colorHex,
                                    mode = TimerMode.COUNT_UP,
                                    totalMs = 0L,
                                    alertEnabled = false,
                                    overlayEnabled = data.settings.overlay.enabled,
                                    launchActionType = task.launchActionType,
                                    launchUrl = task.launchUrl,
                                    launchAppPackage = task.launchAppPackage
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 9.dp)
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = if (periodReached) "+ وقت إضافي" else "تصاعدي",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                TimerService.startTask(
                                    context = context,
                                    taskId = task.id,
                                    taskTitle = task.title,
                                    taskIcon = task.icon,
                                    taskColor = task.colorHex,
                                    mode = TimerMode.POMODORO,
                                    totalMs = task.pomodoroWorkMinutes * 60_000L,
                                    alertEnabled = task.alertEnabled,
                                    overlayEnabled = data.settings.overlay.enabled,
                                    launchActionType = task.launchActionType,
                                    launchUrl = task.launchUrl,
                                    launchAppPackage = task.launchAppPackage,
                                    stage = PomodoroStage.WORK,
                                    cycle = 1
                                )
                            },
                            modifier = Modifier.weight(1.08f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 9.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFFEF4444).copy(alpha = 0.14f),
                                contentColor = Color(0xFFDC2626)
                            )
                        ) {
                            Text("🍅", fontSize = 12.sp)
                            Spacer(Modifier.width(3.dp))
                            Text("بومودورو", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🍅 بومودورو المهمة: ${task.pomodoroWorkMinutes}د تركيز • ${task.pomodoroShortBreakMinutes}د راحة (الراحة لا تُحتسب)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onManualLog,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("+ يدوي", fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // KPI Dashboard Grid (2x2)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DashboardKpiCard(
                title = "الإجمالي التراكمي",
                value = formatDurationCompact(stats.totalElapsedMs),
                subtitle = if (stats.totalGoalMs > 0L) {
                    val pct = ((stats.totalElapsedMs * 100L) / stats.totalGoalMs).toInt()
                    "من ${formatDurationCompact(stats.totalGoalMs)} ($pct%)"
                } else {
                    "${stats.sessionCount} جلسة مسجلة"
                },
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            DashboardKpiCard(
                title = "نسبة الالتزام",
                value = "${stats.commitmentPercent}%",
                subtitle = "خلال آخر 30 يوماً",
                accent = if (stats.commitmentPercent >= 70) Color(0xFF10B981) else Color(0xFFF59E0B),
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DashboardKpiCard(
                title = "سلسلة الالتزام",
                value = "🔥 ${stats.currentStreakDays} يوم",
                subtitle = "أيام متتالية محققة للهدف",
                accent = Color(0xFFF97316),
                modifier = Modifier.weight(1f)
            )
            DashboardKpiCard(
                title = "متوسط الجلسة",
                value = formatDurationCompact(stats.avgSessionMs),
                subtitle = "إجمالي ${stats.sessionCount} جلسة",
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
        }

        // Overall Course/Project Goal Bar if set
        if (stats.totalGoalMs > 0L) {
            val totalPct = ((stats.totalElapsedMs * 100L) / stats.totalGoalMs).toInt()
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                border = appCardBorder(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("التقدم نحو الهدف الكلي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("$totalPct%", fontWeight = FontWeight.Bold, color = accent)
                    }
                    LinearProgressIndicator(
                        progress = { (stats.totalElapsedMs.toFloat() / stats.totalGoalMs.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = accent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        text = "المُنجز ${formatDurationCompact(stats.totalElapsedMs)} من أصل ${formatDurationCompact(stats.totalGoalMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Analytics Chart Card: Days / Weeks / Months
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            border = appCardBorder(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "لوحة الالتزام والأداء",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("أيام", "أسابيع", "أشهر").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = chartTab == idx,
                            onClick = { chartTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3)
                        ) {
                            Text(label, fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }

                val buckets = when (chartTab) {
                    1 -> stats.weeklyBars
                    2 -> stats.monthlyBars
                    else -> stats.dailyBars
                }
                TaskBarChart(buckets = buckets, accent = accent)

                // 28-Day Commitment Heatmap Grid (when viewing Days)
                if (chartTab == 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Text(
                        text = "خريطة الالتزام (آخر 28 يوماً)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        stats.heatmapDays.chunked(7).forEach { weekRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                weekRow.forEach { (date, ratio) ->
                                    val cellColor = when {
                                        ratio >= 1f -> Color(0xFF10B981)
                                        ratio >= 0.5f -> accent.copy(alpha = 0.75f)
                                        ratio > 0f -> accent.copy(alpha = 0.35f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(cellColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = date.dayOfMonth.toString(),
                                            fontSize = 10.sp,
                                            fontWeight = if (ratio >= 1f) FontWeight.Bold else FontWeight.Normal,
                                            color = if (ratio >= 0.5f) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Session Logs Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            border = appCardBorder(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "سجل الجلسات (${task.logs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (task.logs.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (hasTodayLogs) {
                                TextButton(
                                    onClick = onClearToday,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("تصفير اليوم", fontSize = 11.sp)
                                }
                            }
                            TextButton(
                                onClick = { confirmClearAll = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("تصفير الكل", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (task.logs.isEmpty()) {
                    Text(
                        text = "لا توجد جلسات مسجلة بعد. ابدأ المؤقت التنازلي أو التصاعدي لتسجيل أول جلسة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    task.logs.take(50).forEach { log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = formatDurationCompact(log.durationMs),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = log.dateIso,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteLog(log.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("تصفير كامل السجل") },
            text = { Text("هل تريد حذف جميع الجلسات المسجلة لمهمة «${task.title}» وتصفير عدادها التراكمي؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearAll = false
                        onClearAll()
                    }
                ) {
                    Text("تصفير الكل", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun DashboardKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TaskBarChart(
    buckets: List<BarBucket>,
    accent: Color
) {
    val maxVal = (buckets.maxOfOrNull { maxOf(it.minutes, it.targetMinutes) } ?: 30).coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        buckets.forEach { b ->
            val ratio = (b.minutes.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            val metTarget = b.minutes >= b.targetMinutes && b.targetMinutes > 0
            val barColor = when {
                metTarget -> Color(0xFF10B981)
                b.minutes > 0 -> accent
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = if (b.minutes >= 60) "${b.minutes / 60}س" else if (b.minutes > 0) "${b.minutes}د" else "",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = barColor,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.68f)
                            .fillMaxHeight(ratio.coerceAtLeast(if (b.minutes > 0) 0.08f else 0.04f))
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(barColor)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = b.label,
                    fontSize = 10.sp,
                    fontWeight = if (b.isCurrent) FontWeight.Bold else FontWeight.Normal,
                    color = if (b.isCurrent) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ActiveTaskBanner(
    state: TimerEngine.State,
    fallbackTitle: String,
    onOpenFolder: () -> Unit,
    snackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val isPomodoro = state.mode == TimerMode.POMODORO
    val isPomodoroBreak = isPomodoro && state.pomodoroStage != PomodoroStage.WORK
    val accent = when {
        isPomodoro && state.pomodoroStage == PomodoroStage.WORK -> Color(0xFFEF4444)
        isPomodoro && state.pomodoroStage == PomodoroStage.SHORT_BREAK -> Color(0xFF10B981)
        isPomodoro && state.pomodoroStage == PomodoroStage.LONG_BREAK -> Color(0xFF3B82F6)
        else -> Color(state.taskColor)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenFolder() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.14f)),
        border = BorderStroke(1.5.dp, accent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text(state.taskIcon, fontSize = 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = state.taskTitle ?: fallbackTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                state.isAlerting && isPomodoro && state.pomodoroStage == PomodoroStage.WORK ->
                                    "🍅 انتهت جلسة التركيز وتم حفظها!"
                                state.isAlerting && isPomodoroBreak ->
                                    "☕ انتهت الاستراحة! جاهز لجولة تركيز جديدة"
                                state.isAlerting -> "انتهى وقت الجلسة! تم الحفظ تلقائياً"
                                isPomodoro && state.pomodoroStage == PomodoroStage.WORK ->
                                    if (state.running) "🍅 تركيز (جولة ${state.pomodoroCycle}) · يُحتسب في المهمة" else "🍅 تركيز (متوقف مؤقتاً)"
                                isPomodoro && state.pomodoroStage == PomodoroStage.SHORT_BREAK ->
                                    "☕ استراحة قصيرة · لا تُحتسب في المهمة"
                                isPomodoro && state.pomodoroStage == PomodoroStage.LONG_BREAK ->
                                    "🌿 استراحة طويلة · لا تُحتسب في المهمة"
                                state.running -> if (state.mode == TimerMode.COUNT_UP) "مؤقت تصاعدي قيد التشغيل..." else "مؤقت تنازلي قيد التشغيل..."
                                else -> "متوقف مؤقتاً"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = accent
                        )
                    }
                }
                Text(
                    text = TimeUtils.formatDuration(state.displayMs),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = accent
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.isAlerting && isPomodoro) {
                    Button(
                        onClick = { TimerService.send(context, TimerService.ACTION_POMODORO_NEXT) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (state.pomodoroStage == PomodoroStage.WORK) "بدء الاستراحة" else "بدء التركيز",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            fontSize = 12.sp
                        )
                    }
                }
                if (!state.isAlerting) {
                    FilledTonalButton(
                        onClick = {
                            TimerService.send(
                                context,
                                if (state.running) TimerService.ACTION_PAUSE else TimerService.ACTION_RESUME
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            if (state.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(if (state.running) R.string.pause else R.string.resume),
                            maxLines = 1,
                            softWrap = false,
                            fontSize = 12.sp
                        )
                    }
                }
                Button(
                    onClick = {
                        TimerService.send(context, TimerService.ACTION_STOP)
                        if (state.countsTowardTask && state.elapsedMs >= 5_000L && !state.finished) {
                            snackbar("تم حفظ ${formatDurationCompact(state.elapsedMs)} في سجل المهمة")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            state.isAlerting -> "إيقاف التنبيه"
                            isPomodoroBreak -> "إنهاء الاستراحة"
                            else -> "إيقاف وحفظ"
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        fontSize = 12.sp
                    )
                }
                if (!state.isAlerting) {
                    OutlinedButton(
                        onClick = {
                            if (isPomodoroBreak) {
                                TimerService.send(context, TimerService.ACTION_POMODORO_NEXT)
                            } else {
                                TimerService.send(context, TimerService.ACTION_DISCARD)
                                snackbar("تم تصفير المؤقت بدون حفظ")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            if (isPomodoroBreak) Icons.Rounded.SkipNext else Icons.Rounded.RestartAlt,
                            contentDescription = if (isPomodoroBreak) "تخطي الاستراحة" else "تصفير بدون حفظ",
                            tint = if (isPomodoroBreak) accent else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderTaskEditorDialog(
    initial: TimedTask?,
    onDismiss: () -> Unit,
    onSave: (TimedTask) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var icon by remember { mutableStateOf(initial?.icon?.ifBlank { "📚" } ?: "📚") }
    var colorHex by remember { mutableLongStateOf(initial?.colorHex ?: 0xFF3B82F6L) }
    var periodType by remember { mutableStateOf(initial?.periodType ?: TaskPeriodType.DAILY) }
    var activeDays by remember { mutableStateOf(initial?.activeDays ?: listOf(1, 2, 3, 4, 5, 6, 7)) }
    var customDaysText by remember { mutableStateOf((initial?.customDaysCount ?: 7).toString()) }

    val initTargetTotal = initial?.targetMinutesPerPeriod ?: 30
    var targetHoursText by remember { mutableStateOf((initTargetTotal / 60).toString()) }
    var targetMinutesText by remember { mutableStateOf((initTargetTotal % 60).toString()) }

    val initGoalHours = (initial?.totalGoalMinutes ?: 0) / 60
    var totalGoalHoursText by remember { mutableStateOf(if (initGoalHours > 0) initGoalHours.toString() else "") }
    var alertEnabled by remember { mutableStateOf(initial?.alertEnabled ?: true) }

    var launchActionType by remember { mutableStateOf(initial?.launchActionType ?: TaskLaunchActionType.NONE) }
    var launchUrl by remember { mutableStateOf(initial?.launchUrl.orEmpty()) }
    var launchAppPackage by remember { mutableStateOf(initial?.launchAppPackage.orEmpty()) }
    var launchAppLabel by remember { mutableStateOf(initial?.launchAppLabel.orEmpty()) }
    var showAppPicker by remember { mutableStateOf(false) }

    var pomoWorkText by remember { mutableStateOf((initial?.pomodoroWorkMinutes ?: 25).toString()) }
    var pomoShortText by remember { mutableStateOf((initial?.pomodoroShortBreakMinutes ?: 5).toString()) }
    var pomoLongText by remember { mutableStateOf((initial?.pomodoroLongBreakMinutes ?: 15).toString()) }
    var pomoCyclesText by remember { mutableStateOf((initial?.pomodoroCyclesBeforeLongBreak ?: 4).toString()) }
    var pomoAutoNext by remember { mutableStateOf(initial?.pomodoroAutoStartNext ?: false) }

    val targetH = targetHoursText.toIntOrNull()?.coerceIn(0, 240) ?: 0
    val targetM = targetMinutesText.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val totalTargetMins = targetH * 60 + targetM
    val isValid = title.isNotBlank() && totalTargetMins > 0

    val weekDays = listOf(
        6 to "السبت",
        7 to "الأحد",
        1 to "الإثنين",
        2 to "الثلاثاء",
        3 to "الأربعاء",
        4 to "الخميس",
        5 to "الجمعة"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "مجلد مهمة جديد" else "تعديل المهمة", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم المهمة (مثال: كورس برمجة، قراءة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("نظام الجدولة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        TaskPeriodType.DAILY to "يومي",
                        TaskPeriodType.WEEKLY to "أسبوعي",
                        TaskPeriodType.SPECIFIC_DAYS to "أيام محددة",
                        TaskPeriodType.CUSTOM_DAYS to "عدة أيام"
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = periodType == type,
                            onClick = { periodType = type },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                if (periodType == TaskPeriodType.SPECIFIC_DAYS) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        weekDays.forEach { (isoDay, label) ->
                            val selected = isoDay in activeDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    activeDays = if (selected) {
                                        (activeDays - isoDay).ifEmpty { listOf(isoDay) }
                                    } else {
                                        (activeDays + isoDay).sorted()
                                    }
                                },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                if (periodType == TaskPeriodType.CUSTOM_DAYS) {
                    OutlinedTextField(
                        value = customDaysText,
                        onValueChange = { customDaysText = it.filter(Char::isDigit).take(3) },
                        label = { Text("عدد الأيام لكل فترة (مثال: 10 أو 30)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = when (periodType) {
                        TaskPeriodType.DAILY, TaskPeriodType.SPECIFIC_DAYS -> "الهدف اليومي"
                        TaskPeriodType.WEEKLY -> "الهدف الأسبوعي"
                        TaskPeriodType.CUSTOM_DAYS -> "الهدف خلال الفترة"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = targetHoursText,
                        onValueChange = { targetHoursText = it.filter(Char::isDigit).take(3) },
                        label = { Text(stringResource(R.string.hours)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetMinutesText,
                        onValueChange = { targetMinutesText = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.minutes)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = totalGoalHoursText,
                    onValueChange = { totalGoalHoursText = it.filter(Char::isDigit).take(4) },
                    label = { Text("الهدف الإجمالي الكلي بالساعات (اختياري، مثال: 20)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "تنبيه عند انتهاء المؤقت التنازلي",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = alertEnabled, onCheckedChange = { alertEnabled = it })
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = "🍅 تخصيص بومودورو الخاص بهذه المهمة",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "إعدادات مستقلة عن بومودورو التطبيق — يُحتسب وقت التركيز فقط وتُستثنى الاستراحات من مدة إنجاز المهمة.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pomoWorkText,
                        onValueChange = { pomoWorkText = it.filter(Char::isDigit).take(3) },
                        label = { Text("التركيز (د)", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pomoShortText,
                        onValueChange = { pomoShortText = it.filter(Char::isDigit).take(2) },
                        label = { Text("راحة قصيرة", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pomoLongText,
                        onValueChange = { pomoLongText = it.filter(Char::isDigit).take(3) },
                        label = { Text("راحة طويلة (د)", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pomoCyclesText,
                        onValueChange = { pomoCyclesText = it.filter(Char::isDigit).take(2) },
                        label = { Text("الجولات", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "بدء المرحلة التالية تلقائياً",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = pomoAutoNext, onCheckedChange = { pomoAutoNext = it })
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = "فتح رابط أو تطبيق عند بدء المؤقت (اختياري)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        TaskLaunchActionType.NONE to "لا شيء",
                        TaskLaunchActionType.URL to "رابط",
                        TaskLaunchActionType.APP to "تطبيق"
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = launchActionType == type,
                            onClick = { launchActionType = type },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                if (launchActionType == TaskLaunchActionType.URL) {
                    OutlinedTextField(
                        value = launchUrl,
                        onValueChange = { launchUrl = it },
                        label = { Text("الرابط (مثال: https://youtube.com/...)") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (launchUrl.isNotBlank()) {
                            {
                                IconButton(onClick = { launchUrl = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "مسح", modifier = Modifier.size(16.dp))
                                }
                            }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (launchActionType == TaskLaunchActionType.APP) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = Color(colorHex),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (launchAppPackage.isNotBlank()) {
                                            launchAppLabel.ifBlank { launchAppPackage }
                                        } else {
                                            "لم يتم اختيار تطبيق"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (launchAppPackage.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (launchAppPackage.isNotBlank()) {
                                        Text(
                                            text = launchAppPackage,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (launchAppPackage.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            launchAppPackage = ""
                                            launchAppLabel = ""
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "إزالة", modifier = Modifier.size(16.dp))
                                    }
                                }
                                TextButton(onClick = { showAppPicker = true }) {
                                    Text(if (launchAppPackage.isBlank()) "اختيار" else "تغيير")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text("الرمز واللون", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FOLDER_ICONS.forEach { sym ->
                        val selected = sym == icon
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) Color(colorHex).copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color(colorHex) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { icon = sym },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(sym, fontSize = 16.sp)
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FOLDER_COLORS.forEach { col ->
                        val selected = col == colorHex
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable { colorHex = col }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val base = initial ?: TimedTask(startDateIso = LocalDate.now().toString())
                    val goalHours = totalGoalHoursText.toIntOrNull()?.coerceIn(0, 10000) ?: 0
                    val customDays = customDaysText.toIntOrNull()?.coerceIn(1, 365) ?: 7
                    val effectiveLaunchType = when (launchActionType) {
                        TaskLaunchActionType.URL -> if (launchUrl.isNotBlank()) TaskLaunchActionType.URL else TaskLaunchActionType.NONE
                        TaskLaunchActionType.APP -> if (launchAppPackage.isNotBlank()) TaskLaunchActionType.APP else TaskLaunchActionType.NONE
                        TaskLaunchActionType.NONE -> TaskLaunchActionType.NONE
                    }
                    onSave(
                        base.copy(
                            title = title.trim(),
                            icon = icon,
                            colorHex = colorHex,
                            periodType = periodType,
                            activeDays = activeDays,
                            customDaysCount = customDays,
                            startDateIso = base.startDateIso.ifBlank { LocalDate.now().toString() },
                            targetMinutesPerPeriod = totalTargetMins.coerceAtLeast(1),
                            totalGoalMinutes = goalHours * 60,
                            alertEnabled = alertEnabled,
                            pomodoroWorkMinutes = (pomoWorkText.toIntOrNull() ?: 25).coerceIn(1, 120),
                            pomodoroShortBreakMinutes = (pomoShortText.toIntOrNull() ?: 5).coerceIn(1, 60),
                            pomodoroLongBreakMinutes = (pomoLongText.toIntOrNull() ?: 15).coerceIn(1, 120),
                            pomodoroCyclesBeforeLongBreak = (pomoCyclesText.toIntOrNull() ?: 4).coerceIn(1, 12),
                            pomodoroAutoStartNext = pomoAutoNext,
                            launchActionType = effectiveLaunchType,
                            launchUrl = if (effectiveLaunchType == TaskLaunchActionType.URL) launchUrl.trim() else "",
                            launchAppPackage = if (effectiveLaunchType == TaskLaunchActionType.APP) launchAppPackage.trim() else "",
                            launchAppLabel = if (effectiveLaunchType == TaskLaunchActionType.APP) launchAppLabel.trim() else ""
                        )
                    )
                },
                enabled = isValid
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )

    if (showAppPicker) {
        InstalledAppPickerDialog(
            selectedPackage = launchAppPackage,
            onDismiss = { showAppPicker = false },
            onSelect = { appInfo ->
                launchAppPackage = appInfo.packageName
                launchAppLabel = appInfo.label
                showAppPicker = false
            }
        )
    }
}

@Composable
private fun InstalledAppPickerDialog(
    selectedPackage: String,
    onDismiss: () -> Unit,
    onSelect: (LaunchableAppInfo) -> Unit
) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<LaunchableAppInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            TaskLaunchUtils.loadLaunchableApps(context)
        }
        loading = false
    }

    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر تطبيقاً لفتحه تلقائياً", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("ابحث عن تطبيق...") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (loading) {
                    Text(
                        text = "جاري تحميل قائمة التطبيقات...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else if (filtered.isEmpty()) {
                    Text(
                        text = "لم يتم العثور على تطبيقات مطابقة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { appInfo ->
                            val isSelected = appInfo.packageName == selectedPackage
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                else Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(appInfo) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = appInfo.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = appInfo.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun FolderManualLogDialog(
    task: TimedTask,
    onDismiss: () -> Unit,
    onAdd: (Int) -> Unit
) {
    var minutesText by remember { mutableStateOf("15") }
    val mins = minutesText.toIntOrNull()?.coerceIn(1, 1440) ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل وقت يدوي · ${task.title}", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "أضف مدة منجزة بالدقائق لتُحتسب ضمن التقدم التراكمي لليوم:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.minutes)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 30, 60).forEach { preset ->
                        FilterChip(
                            selected = mins == preset,
                            onClick = { minutesText = preset.toString() },
                            label = { Text("$preset د", fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (mins > 0) onAdd(mins) },
                enabled = mins > 0
            ) {
                Text("إضافة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

package com.saif.alarmtimer.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.data.TaskPeriodType
import com.saif.alarmtimer.data.TimedTask
import com.saif.alarmtimer.data.TimerMode
import com.saif.alarmtimer.timer.TimerEngine
import com.saif.alarmtimer.timer.TimerService
import com.saif.alarmtimer.ui.theme.LocalThemeVisualSpec
import com.saif.alarmtimer.ui.theme.appCardBorder
import com.saif.alarmtimer.util.TimeUtils
import com.saif.alarmtimer.widget.TaskWidgetProvider
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

private val TASK_ICONS = listOf(
    "📚", "💻", "📖", "🕌", "🏋️", "🎨",
    "✍️", "🎧", "🧠", "🗣️", "🧪", "💼"
)

private val TASK_COLORS = listOf(
    0xFF3B82F6L, // Blue
    0xFF10B981L, // Emerald
    0xFFEF4444L, // Coral Red
    0xFFF59E0BL, // Amber
    0xFF8B5CF6L, // Violet
    0xFFEC4899L, // Pink
    0xFF06B6D4L, // Cyan
    0xFFF97316L  // Orange
)

private data class TaskProgressInfo(
    val periodElapsedMs: Long,
    val periodTargetMs: Long,
    val totalElapsedMs: Long,
    val totalGoalMs: Long,
    val periodLabel: String,
    val isScheduledToday: Boolean
)

private fun computeTaskProgress(
    task: TimedTask,
    liveElapsedMs: Long
): TaskProgressInfo {
    val today = LocalDate.now()
    val todayIso = today.toString()
    val targetMs = task.targetMinutesPerPeriod.coerceAtLeast(1) * 60_000L
    val totalGoalMs = task.totalGoalMinutes.coerceAtLeast(0) * 60_000L

    val periodLogsMs = when (task.periodType) {
        TaskPeriodType.DAILY -> {
            task.logs.filter { it.dateIso == todayIso }.sumOf { it.durationMs }
        }
        TaskPeriodType.SPECIFIC_DAYS -> {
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

    return TaskProgressInfo(
        periodElapsedMs = periodLogsMs + liveElapsedMs,
        periodTargetMs = targetMs,
        totalElapsedMs = totalLogsMs + liveElapsedMs,
        totalGoalMs = totalGoalMs,
        periodLabel = periodLabel,
        isScheduledToday = isScheduledToday
    )
}

private fun formatCompactHoursMinutes(ms: Long): String {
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
fun TaskTrackerContent(
    repository: AppRepository,
    data: AppData,
    state: TimerEngine.State,
    snackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tasks = data.timedTasks

    var showEditor by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TimedTask?>(null) }
    var manualLogTarget by remember { mutableStateOf<TimedTask?>(null) }
    var historyTarget by remember { mutableStateOf<TimedTask?>(null) }
    var deleteTarget by remember { mutableStateOf<TimedTask?>(null) }

    val activeTask = remember(tasks, state.taskId) {
        state.taskId?.let { id -> tasks.firstOrNull { it.id == id } }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active running task banner
        if (state.taskId != null && (state.isActive || state.finished)) {
            val accent = Color(state.taskColor)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.14f)),
                border = BorderStroke(1.5.dp, accent)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    text = state.taskTitle ?: activeTask?.title.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        state.isAlerting -> "انتهى وقت الجلسة! تم الحفظ تلقائياً"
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
                        if (!state.isAlerting) {
                            FilledTonalButton(
                                onClick = {
                                    TimerService.send(
                                        context,
                                        if (state.running) TimerService.ACTION_PAUSE else TimerService.ACTION_RESUME
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    if (state.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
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
                                if (state.elapsedMs >= 5_000L && !state.finished) {
                                    snackbar("تم حفظ ${formatCompactHoursMinutes(state.elapsedMs)} في سجل المهمة")
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (state.isAlerting) "إيقاف التنبيه" else "إيقاف وحفظ",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                fontSize = 12.sp
                            )
                        }
                        if (!state.isAlerting) {
                            OutlinedButton(
                                onClick = {
                                    TimerService.send(context, TimerService.ACTION_DISCARD)
                                    snackbar("تم تصفير المؤقت بدون حفظ")
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.RestartAlt,
                                    contentDescription = "تصفير بدون حفظ",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Header & Add Task Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "تتبع ساعات المهام والأهداف",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "سجّل وقت إنجازك التراكمي يومياً أو أسبوعياً أو على مراحل",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    editingTask = null
                    showEditor = true
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("مهمة جديدة", fontWeight = FontWeight.Bold)
            }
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
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("🎯", fontSize = 36.sp)
                    Text(
                        text = "لا توجد مهام مسجلة بعد",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "أضف مهمة مثل (كورس تعليمي، قراءة، حفظ) وحدد هدفك اليومي أو الأسبوعي لمتابعة تقدمك التراكمي بدقة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            tasks.forEach { task ->
                val isThisTaskRunning = state.taskId == task.id && state.isActive
                val liveMs = if (isThisTaskRunning) state.elapsedMs else 0L
                val info = remember(task, liveMs) { computeTaskProgress(task, liveMs) }
                val accent = Color(task.colorHex)
                val periodPct = ((info.periodElapsedMs.toFloat() / info.periodTargetMs.toFloat()) * 100f).toInt()
                val periodReached = info.periodElapsedMs >= info.periodTargetMs

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    border = if (isThisTaskRunning) BorderStroke(1.5.dp, accent) else appCardBorder(),
                    elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top row: icon + title + badges + quick icons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = accent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = task.icon,
                                    fontSize = 20.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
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
                                        text = "الهدف: ${formatCompactHoursMinutes(info.periodTargetMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!info.isScheduledToday) {
                                        Text(
                                            text = "(راحة اليوم)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = {
                                    val pinned = TaskWidgetProvider.pinTaskWidget(context, task.id)
                                    snackbar(
                                        if (pinned) "تم إرسال طلب إضافة ويدجيت «${task.title}» للشاشة الرئيسية"
                                        else "يمكنك إضافة ويدجيت «مؤقت المهام» من قائمة الويدجيت على الشاشة الرئيسية"
                                    )
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.AddToHomeScreen,
                                    contentDescription = "إضافة للشاشة الرئيسية",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { historyTarget = task },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.History,
                                    contentDescription = "السجل",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingTask = task
                                    showEditor = true
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "تعديل",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { deleteTarget = task },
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

                        // Period Progress Bar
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
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = "تقدم الفترة: ${formatCompactHoursMinutes(info.periodElapsedMs)} / ${formatCompactHoursMinutes(info.periodTargetMs)}",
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
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (periodReached) Color(0xFF10B981) else accent,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }

                        // Overall Cumulative Progress
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "الإجمالي التراكمي: ${formatCompactHoursMinutes(info.totalElapsedMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (info.totalGoalMs > 0L) {
                                        val totalPct = ((info.totalElapsedMs.toFloat() / info.totalGoalMs.toFloat()) * 100f).toInt()
                                        Text(
                                            text = "الهدف الكلي: ${formatCompactHoursMinutes(info.totalGoalMs)} ($totalPct%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Text(
                                            text = "${task.logs.size} جلسة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (info.totalGoalMs > 0L) {
                                    LinearProgressIndicator(
                                        progress = { (info.totalElapsedMs.toFloat() / info.totalGoalMs.toFloat()).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = accent,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }

                        // Start Countdown / Start Count-Up / Manual Log Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val remainingForPeriod = (info.periodTargetMs - info.periodElapsedMs).coerceAtLeast(0L)
                            val countdownMs = if (remainingForPeriod >= 60_000L) remainingForPeriod else info.periodTargetMs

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
                                        overlayEnabled = data.settings.overlay.enabled
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accent)
                            ) {
                                Icon(Icons.Rounded.HourglassBottom, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "تنازلي",
                                    fontSize = 12.sp,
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
                                        mode = TimerMode.COUNT_UP,
                                        totalMs = 0L,
                                        alertEnabled = false,
                                        overlayEnabled = data.settings.overlay.enabled
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "تصاعدي",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            OutlinedButton(
                                onClick = { manualLogTarget = task },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "+ يدوي",
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        TimedTaskEditorDialog(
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
        ManualTaskTimeDialog(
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

    historyTarget?.let { target ->
        val freshTask = tasks.firstOrNull { it.id == target.id } ?: target
        TaskLogsDialog(
            task = freshTask,
            onDismiss = { historyTarget = null },
            onDeleteLog = { sessionId ->
                scope.launch {
                    repository.deleteTaskSession(freshTask.id, sessionId)
                    TaskWidgetProvider.updateAll(context)
                }
            },
            onClearToday = {
                scope.launch {
                    repository.clearTaskSessionsForDate(freshTask.id)
                    TaskWidgetProvider.updateAll(context)
                }
                snackbar("تم تصفير جلسات اليوم لـ «${freshTask.title}»")
            },
            onClearAll = {
                scope.launch {
                    repository.clearAllTaskSessions(freshTask.id)
                    TaskWidgetProvider.updateAll(context)
                }
                snackbar("تم تصفير كامل سجل «${freshTask.title}»")
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف المهمة") },
            text = { Text("هل تريد حذف «${target.title}» وجميع سجلاتها التراكمية؟") },
            confirmButton = {
                TextButton(
                    onClick = {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimedTaskEditorDialog(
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
        title = {
            Text(
                text = if (initial == null) "إضافة مهمة جديدة" else "تعديل المهمة",
                fontWeight = FontWeight.Bold
            )
        },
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

                // Period Type selector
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

                // Target per period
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

                // Optional overall course/project goal
                OutlinedTextField(
                    value = totalGoalHoursText,
                    onValueChange = { totalGoalHoursText = it.filter(Char::isDigit).take(4) },
                    label = { Text("الهدف الإجمالي الكلي بالساعات (اختياري، مثال: 20)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                // Alert toggle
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
                    Switch(
                        checked = alertEnabled,
                        onCheckedChange = { alertEnabled = it }
                    )
                }

                // Icon & Color
                Text("الرمز واللون", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TASK_ICONS.forEach { sym ->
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
                    TASK_COLORS.forEach { col ->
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
                            alertEnabled = alertEnabled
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
}

@Composable
private fun ManualTaskTimeDialog(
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

@Composable
private fun TaskLogsDialog(
    task: TimedTask,
    onDismiss: () -> Unit,
    onDeleteLog: (String) -> Unit,
    onClearToday: () -> Unit,
    onClearAll: () -> Unit
) {
    val todayIso = remember { LocalDate.now().toString() }
    val hasTodayLogs = remember(task.logs, todayIso) { task.logs.any { it.dateIso == todayIso } }
    var confirmClearAll by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سجل الجلسات · ${task.icon} ${task.title}", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (task.logs.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasTodayLogs) {
                            OutlinedButton(
                                onClick = onClearToday,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("تصفير اليوم", fontSize = 11.sp, maxLines = 1, softWrap = false)
                            }
                        }
                        OutlinedButton(
                            onClick = { confirmClearAll = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "تصفير الكل",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }

                if (task.logs.isEmpty()) {
                    Text(
                        text = "لا توجد جلسات مسجلة بعد لهذه المهمة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    task.logs.take(40).forEach { log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = formatCompactHoursMinutes(log.durationMs),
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )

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

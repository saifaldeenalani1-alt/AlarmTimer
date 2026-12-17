package com.saif.alarmtimer.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.data.PomodoroSettings
import com.saif.alarmtimer.data.PomodoroStage
import com.saif.alarmtimer.data.TimerMode
import com.saif.alarmtimer.timer.TimerEngine
import com.saif.alarmtimer.timer.TimerService
import com.saif.alarmtimer.ui.theme.LocalThemeVisualSpec
import com.saif.alarmtimer.ui.theme.appCardBorder
import com.saif.alarmtimer.util.TimeUtils
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PomodoroContent(
    repository: AppRepository,
    data: AppData,
    state: TimerEngine.State
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pomodoroSettings = data.settings.pomodoro
    var showSettingsDialog by remember { mutableStateOf(false) }

    // Use persisted stage & cycle from PomodoroSettings when timer is not actively running
    val isPomodoroActive = state.mode == TimerMode.POMODORO && (state.isActive || state.finished)
    val activeStage = if (isPomodoroActive) state.pomodoroStage else pomodoroSettings.currentStage
    val activeCycle = if (isPomodoroActive) state.pomodoroCycle else pomodoroSettings.currentCycle
    val todayIso = remember { java.time.LocalDate.now().toString() }
    val sessionsToday = if (pomodoroSettings.completedWorkSessionsDate == todayIso) {
        pomodoroSettings.completedWorkSessionsToday
    } else 0

    val stageDurationMs = remember(activeStage, pomodoroSettings) {
        when (activeStage) {
            PomodoroStage.WORK -> pomodoroSettings.workMinutes * 60_000L
            PomodoroStage.SHORT_BREAK -> pomodoroSettings.shortBreakMinutes * 60_000L
            PomodoroStage.LONG_BREAK -> pomodoroSettings.longBreakMinutes * 60_000L
        }
    }

    val displayMs = if (isPomodoroActive) {
        state.displayMs
    } else {
        stageDurationMs
    }

    val progress = if (isPomodoroActive) {
        state.progress
    } else {
        0f
    }

    // Dynamic theme colors for stages
    val stageColor by animateColorAsState(
        targetValue = when (activeStage) {
            PomodoroStage.WORK -> Color(0xFFEF4444) // Coral Red
            PomodoroStage.SHORT_BREAK -> Color(0xFF10B981) // Emerald Mint
            PomodoroStage.LONG_BREAK -> Color(0xFF3B82F6) // Sky Blue
        },
        animationSpec = tween(500),
        label = "pomodoro_color"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Stage & Cycle Header Pill
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = stageColor.copy(alpha = 0.15f),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, stageColor.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when (activeStage) {
                        PomodoroStage.WORK -> Icons.Rounded.Work
                        PomodoroStage.SHORT_BREAK -> Icons.Rounded.Coffee
                        PomodoroStage.LONG_BREAK -> Icons.Rounded.SelfImprovement
                    },
                    contentDescription = null,
                    tint = stageColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when (activeStage) {
                        PomodoroStage.WORK -> stringResource(R.string.pomodoro_stage_work)
                        PomodoroStage.SHORT_BREAK -> stringResource(R.string.pomodoro_stage_short_break)
                        PomodoroStage.LONG_BREAK -> stringResource(R.string.pomodoro_stage_long_break)
                    },
                    fontWeight = FontWeight.Bold,
                    color = stageColor,
                    fontSize = 14.sp
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "•",
                    color = stageColor.copy(alpha = 0.6f)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(
                        R.string.pomodoro_round_format,
                        activeCycle,
                        pomodoroSettings.cyclesBeforeLongBreak
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Completed sessions summary & cycle reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "جلسات اليوم: $sessionsToday  •  الإجمالي: ${pomodoroSettings.totalCompletedWorkSessions}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!isPomodoroActive && (activeStage != PomodoroStage.WORK || activeCycle != 1)) {
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        scope.launch {
                            repository.updateSettings {
                                it.copy(
                                    pomodoro = it.pomodoro.copy(
                                        currentStage = PomodoroStage.WORK,
                                        currentCycle = 1
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "إعادة تعيين الدورة",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Circular Countdown Dial
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp),
            contentAlignment = Alignment.Center
        ) {
            PomodoroRing(
                progress = progress,
                stageColor = stageColor
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = TimeUtils.formatDuration(displayMs),
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        state.isAlerting -> "انتهى الوقت! ⏰"
                        isPomodoroActive && state.running -> "قيد التشغيل..."
                        isPomodoroActive && state.elapsedMs > 0L -> "متوقف مؤقتاً"
                        else -> "جاهز للبدء"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.isAlerting) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (state.isAlerting) FontWeight.Bold else FontWeight.Normal
                )

                // Visual round cycle dots
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val totalCycles = pomodoroSettings.cyclesBeforeLongBreak
                    for (i in 1..totalCycles) {
                        val isCompleted = i < activeCycle || (i == activeCycle && activeStage != PomodoroStage.WORK)
                        val isCurrent = i == activeCycle && activeStage == PomodoroStage.WORK
                        Box(
                            modifier = Modifier
                                .size(if (isCurrent) 12.dp else 10.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isCompleted -> stageColor
                                        isCurrent -> stageColor.copy(alpha = 0.8f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .then(
                                    if (isCurrent) {
                                        Modifier.border(2.dp, Color.White, CircleShape)
                                    } else Modifier
                                )
                        )
                    }
                }
            }
        }

        // Control Actions
        if (!isPomodoroActive || (!state.running && state.elapsedMs == 0L)) {
            // Ready / Not started state
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        TimerService.startPomodoro(
                            context = context,
                            stage = activeStage,
                            totalMs = stageDurationMs,
                            cycle = activeCycle,
                            alertEnabled = pomodoroSettings.alertEnabled,
                            overlayEnabled = pomodoroSettings.floatingTimerEnabled
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = stageColor)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when (activeStage) {
                            PomodoroStage.WORK -> stringResource(R.string.pomodoro_start_work)
                            else -> stringResource(R.string.pomodoro_start_break)
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.pomodoro_settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Running / Paused / Alerting state
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    state.isAlerting -> {
                        Button(
                            onClick = { TimerService.send(context, TimerService.ACTION_STOP) },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.timer_alert_stop), fontWeight = FontWeight.Bold)
                        }

                        // Next stage button directly on alert
                        FilledTonalButton(
                            onClick = {
                                TimerService.send(context, TimerService.ACTION_POMODORO_NEXT)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (activeStage == PomodoroStage.WORK) "استراحة" else "عمل",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    state.running -> {
                        FilledTonalButton(
                            onClick = { TimerService.send(context, TimerService.ACTION_PAUSE) },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.pause))
                        }

                        OutlinedButton(
                            onClick = {
                                val (nextStage, nextCycle) = getNextStage(activeStage, activeCycle, pomodoroSettings)
                                scope.launch {
                                    repository.updateSettings {
                                        it.copy(
                                            pomodoro = it.pomodoro.copy(
                                                currentStage = nextStage,
                                                currentCycle = nextCycle
                                            )
                                        )
                                    }
                                }
                                TimerService.send(context, TimerService.ACTION_STOP)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.pomodoro_skip_stage), fontSize = 13.sp)
                        }
                    }

                    else -> {
                        Button(
                            onClick = { TimerService.send(context, TimerService.ACTION_RESUME) },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = stageColor)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.resume))
                        }

                        OutlinedButton(
                            onClick = {
                                TimerService.send(context, TimerService.ACTION_STOP)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.stop))
                        }
                    }
                }
            }
        }

        // Pomodoro Config & Presets Overview Card
        Card(
            shape = MaterialTheme.shapes.large,
            border = appCardBorder(),
            elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.pomodoro_settings),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(onClick = { showSettingsDialog = true }) {
                        Text(stringResource(R.string.customize))
                    }
                }

                // Summary chips of durations
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StageDurationCard(
                        title = stringResource(R.string.pomodoro_stage_work),
                        minutes = pomodoroSettings.workMinutes,
                        color = Color(0xFFEF4444),
                        modifier = Modifier.weight(1f)
                    )
                    StageDurationCard(
                        title = stringResource(R.string.pomodoro_stage_short_break),
                        minutes = pomodoroSettings.shortBreakMinutes,
                        color = Color(0xFF10B981),
                        modifier = Modifier.weight(1f)
                    )
                    StageDurationCard(
                        title = stringResource(R.string.pomodoro_stage_long_break),
                        minutes = pomodoroSettings.longBreakMinutes,
                        color = Color(0xFF3B82F6),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Auto-advance toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.pomodoro_auto_start_next),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Switch(
                        checked = pomodoroSettings.autoStartNext,
                        onCheckedChange = { auto ->
                            scope.launch {
                                repository.updateSettings { it.copy(pomodoro = it.pomodoro.copy(autoStartNext = auto)) }
                            }
                        }
                    )
                }

                // Stage finished alert toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = stringResource(R.string.pomodoro_alert_toggle),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.pomodoro_alert_toggle_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = pomodoroSettings.alertEnabled,
                        onCheckedChange = { alert ->
                            scope.launch {
                                repository.updateSettings { it.copy(pomodoro = it.pomodoro.copy(alertEnabled = alert)) }
                            }
                        }
                    )
                }

                // Floating timer toggle for Pomodoro
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = stringResource(R.string.pomodoro_floating_timer),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.pomodoro_floating_timer_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = pomodoroSettings.floatingTimerEnabled,
                        onCheckedChange = { floating ->
                            if (floating && !android.provider.Settings.canDrawOverlays(context)) {
                                runCatching {
                                    val intent = android.content.Intent(
                                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        android.net.Uri.parse("package:${context.packageName}")
                                    )
                                    context.startActivity(intent)
                                }
                            }
                            scope.launch {
                                repository.updateSettings { it.copy(pomodoro = it.pomodoro.copy(floatingTimerEnabled = floating)) }
                            }
                        }
                    )
                }
            }
        }
    }

    if (showSettingsDialog) {
        PomodoroSettingsDialog(
            initial = pomodoroSettings,
            onDismiss = { showSettingsDialog = false },
            onSave = { updated ->
                scope.launch {
                    repository.updateSettings { it.copy(pomodoro = updated) }
                }
                showSettingsDialog = false
            }
        )
    }
}

@Composable
private fun StageDurationCard(
    title: String,
    minutes: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$minutes د",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}

@Composable
private fun PomodoroRing(
    progress: Float,
    stageColor: Color
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "pomodoro_ring"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)

    Canvas(modifier = Modifier.size(260.dp)) {
        val strokeWidth = 14.dp.toPx()
        val diameter = size.minDimension - strokeWidth
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        val arcSize = Size(diameter, diameter)

        // Background Track
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        // Progress Arc
        if (animatedProgress > 0f) {
            drawArc(
                color = stageColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
    }
}

private fun getNextStage(
    currentStage: PomodoroStage,
    currentCycle: Int,
    settings: PomodoroSettings
): Pair<PomodoroStage, Int> {
    return when (currentStage) {
        PomodoroStage.WORK -> {
            if (currentCycle >= settings.cyclesBeforeLongBreak) {
                Pair(PomodoroStage.LONG_BREAK, currentCycle)
            } else {
                Pair(PomodoroStage.SHORT_BREAK, currentCycle)
            }
        }
        PomodoroStage.SHORT_BREAK -> {
            Pair(PomodoroStage.WORK, currentCycle + 1)
        }
        PomodoroStage.LONG_BREAK -> {
            Pair(PomodoroStage.WORK, 1)
        }
    }
}

@Composable
fun PomodoroSettingsDialog(
    initial: PomodoroSettings,
    onDismiss: () -> Unit,
    onSave: (PomodoroSettings) -> Unit
) {
    var workMinutes by remember { mutableIntStateOf(initial.workMinutes) }
    var workText by remember { mutableStateOf(initial.workMinutes.toString()) }
    var shortBreakMinutes by remember { mutableIntStateOf(initial.shortBreakMinutes) }
    var shortBreakText by remember { mutableStateOf(initial.shortBreakMinutes.toString()) }
    var longBreakMinutes by remember { mutableIntStateOf(initial.longBreakMinutes) }
    var longBreakText by remember { mutableStateOf(initial.longBreakMinutes.toString()) }
    var cyclesBeforeLongBreak by remember { mutableIntStateOf(initial.cyclesBeforeLongBreak) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.pomodoro_settings),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Work duration (Slider + custom input field)
                PomodoroDurationControl(
                    label = stringResource(R.string.pomodoro_work_duration),
                    value = workMinutes,
                    textValue = workText,
                    accentColor = Color(0xFFEF4444),
                    sliderRange = 5f..60f,
                    sliderSteps = 10,
                    maxMinutes = 120,
                    onTextChange = { raw ->
                        val digits = raw.filter(Char::isDigit).take(3)
                        workText = digits
                        digits.toIntOrNull()?.takeIf { it in 1..120 }?.let { workMinutes = it }
                    },
                    onSliderChange = { snapped ->
                        workMinutes = snapped
                        workText = snapped.toString()
                    }
                )

                // Short break (Slider + custom input field)
                PomodoroDurationControl(
                    label = stringResource(R.string.pomodoro_short_break_duration),
                    value = shortBreakMinutes,
                    textValue = shortBreakText,
                    accentColor = Color(0xFF10B981),
                    sliderRange = 1f..20f,
                    sliderSteps = 18,
                    maxMinutes = 60,
                    onTextChange = { raw ->
                        val digits = raw.filter(Char::isDigit).take(2)
                        shortBreakText = digits
                        digits.toIntOrNull()?.takeIf { it in 1..60 }?.let { shortBreakMinutes = it }
                    },
                    onSliderChange = { snapped ->
                        shortBreakMinutes = snapped
                        shortBreakText = snapped.toString()
                    }
                )

                // Long break (Slider + custom input field)
                PomodoroDurationControl(
                    label = stringResource(R.string.pomodoro_long_break_duration),
                    value = longBreakMinutes,
                    textValue = longBreakText,
                    accentColor = Color(0xFF3B82F6),
                    sliderRange = 5f..45f,
                    sliderSteps = 7,
                    maxMinutes = 120,
                    onTextChange = { raw ->
                        val digits = raw.filter(Char::isDigit).take(3)
                        longBreakText = digits
                        digits.toIntOrNull()?.takeIf { it in 1..120 }?.let { longBreakMinutes = it }
                    },
                    onSliderChange = { snapped ->
                        longBreakMinutes = snapped
                        longBreakText = snapped.toString()
                    }
                )

                // Cycles count
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.pomodoro_cycles_count),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "$cyclesBeforeLongBreak جولات",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = cyclesBeforeLongBreak.toFloat().coerceIn(2f, 8f),
                        onValueChange = { cyclesBeforeLongBreak = it.roundToInt().coerceIn(2, 8) },
                        valueRange = 2f..8f,
                        steps = 5
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalWork = (workText.toIntOrNull() ?: workMinutes).coerceIn(1, 120)
                    val finalShort = (shortBreakText.toIntOrNull() ?: shortBreakMinutes).coerceIn(1, 60)
                    val finalLong = (longBreakText.toIntOrNull() ?: longBreakMinutes).coerceIn(1, 120)
                    onSave(
                        initial.copy(
                            workMinutes = finalWork,
                            shortBreakMinutes = finalShort,
                            longBreakMinutes = finalLong,
                            cyclesBeforeLongBreak = cyclesBeforeLongBreak.coerceIn(1, 12)
                        )
                    )
                }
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
private fun PomodoroDurationControl(
    label: String,
    value: Int,
    textValue: String,
    accentColor: Color,
    sliderRange: ClosedFloatingPointRange<Float>,
    sliderSteps: Int,
    maxMinutes: Int,
    onTextChange: (String) -> Unit,
    onSliderChange: (Int) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$value دقيقة",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
            OutlinedTextField(
                value = textValue,
                onValueChange = onTextChange,
                singleLine = true,
                placeholder = { Text("1-$maxMinutes", fontSize = 11.sp) },
                suffix = { Text("د", fontSize = 12.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = accentColor
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.width(96.dp)
            )
        }
        Slider(
            value = value.toFloat().coerceIn(sliderRange.start, sliderRange.endInclusive),
            onValueChange = { onSliderChange(it.roundToInt()) },
            valueRange = sliderRange,
            steps = sliderSteps
        )
    }
}

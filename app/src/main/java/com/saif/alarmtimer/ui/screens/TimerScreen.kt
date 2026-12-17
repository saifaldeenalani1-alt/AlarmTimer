package com.saif.alarmtimer.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.data.TimerMode
import com.saif.alarmtimer.timer.TimerEngine
import com.saif.alarmtimer.timer.TimerService
import com.saif.alarmtimer.ui.components.OverlayCustomizeDialog
import com.saif.alarmtimer.ui.components.TimerAlertSettingsDialog
import com.saif.alarmtimer.ui.theme.LocalThemeVisualSpec
import com.saif.alarmtimer.ui.theme.appCardBorder
import com.saif.alarmtimer.util.TimeUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(
    repository: AppRepository,
    data: AppData,
    snackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by TimerEngine.state.collectAsStateWithLifecycle()

    var selectedTimerTab by rememberSaveable { mutableIntStateOf(0) }
    var mode by rememberSaveable { mutableStateOf(TimerMode.COUNTDOWN) }
    LaunchedEffect(state.mode, state.isActive) {
        if (!state.isActive && state.mode != TimerMode.POMODORO) {
            mode = state.mode
        } else if (mode == TimerMode.POMODORO) {
            mode = TimerMode.COUNTDOWN
        }
    }

    var hours by rememberSaveable { mutableStateOf("0") }
    var minutes by rememberSaveable { mutableStateOf("5") }
    var seconds by rememberSaveable { mutableStateOf("0") }

    var showCustomize by remember { mutableStateOf(false) }
    var showTimerAlertSettings by remember { mutableStateOf(false) }
    var showOverlayDialog by remember { mutableStateOf(false) }
    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val durationMs = (hours.toLongOrNull() ?: 0L) * 3_600_000L +
        (minutes.toLongOrNull() ?: 0L) * 60_000L +
        (seconds.toLongOrNull() ?: 0L) * 1_000L

    val displayMs = when {
        state.isActive || state.finished -> state.displayMs
        mode == TimerMode.COUNTDOWN -> durationMs
        else -> 0L
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 24.dp)
    ) {
        Text(
            text = stringResource(R.string.tab_timer),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )

        // Alert Banner when timer alert is active
        if (state.isAlerting) {
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFEF4444).copy(alpha = 0.15f)
                ),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFEF4444))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = state.alertTitle ?: stringResource(R.string.timer_notification_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFEF4444)
                            )
                            Text(
                                text = stringResource(R.string.timer_notification_text),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = { TimerService.send(context, TimerService.ACTION_STOP) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.timer_alert_stop), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        TabRow(
            selectedTabIndex = selectedTimerTab,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp)),
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            contentColor = MaterialTheme.colorScheme.primary,
            divider = {}
        ) {
            Tab(
                selected = selectedTimerTab == 0,
                onClick = { selectedTimerTab = 0 },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (selectedTimerTab == 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.timer_tab_manual),
                            fontWeight = if (selectedTimerTab == 0) FontWeight.Bold else FontWeight.Medium,
                            color = if (selectedTimerTab == 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
            )
            Tab(
                selected = selectedTimerTab == 1,
                onClick = { selectedTimerTab = 1 },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (selectedTimerTab == 1) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.timer_tab_pomodoro),
                            fontWeight = if (selectedTimerTab == 1) FontWeight.Bold else FontWeight.Medium,
                            color = if (selectedTimerTab == 1) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
            )
            Tab(
                selected = selectedTimerTab == 2,
                onClick = { selectedTimerTab = 2 },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (selectedTimerTab == 2) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.timer_tab_auto),
                            fontWeight = if (selectedTimerTab == 2) FontWeight.Bold else FontWeight.Medium,
                            color = if (selectedTimerTab == 2) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
            )
        }

        Spacer(Modifier.height(18.dp))

        when (selectedTimerTab) {
            1 -> {
                PomodoroContent(
                    repository = repository,
                    data = data,
                    state = state
                )
            }
            2 -> {
                AutoTimerContent(
                    repository = repository,
                    data = data,
                    snackbar = snackbar
                )
            }
            else -> {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                    selected = mode == TimerMode.COUNTDOWN,
                    onClick = {
                        if (!state.isActive) {
                            mode = TimerMode.COUNTDOWN
                            TimerEngine.setMode(TimerMode.COUNTDOWN)
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    enabled = !state.isActive
                ) {
                    Text(stringResource(R.string.countdown))
                }
                SegmentedButton(
                    selected = mode == TimerMode.COUNT_UP,
                    onClick = {
                        if (!state.isActive) {
                            mode = TimerMode.COUNT_UP
                            TimerEngine.setMode(TimerMode.COUNT_UP)
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    enabled = !state.isActive
                ) {
                    Text(stringResource(R.string.countup))
                }
            }

        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            contentAlignment = Alignment.Center
        ) {
            TimerRing(progress = if (mode == TimerMode.COUNTDOWN) state.progress else 0f)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = TimeUtils.formatDuration(displayMs),
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                Text(
                    text = stringResource(
                        when {
                            state.finished -> R.string.timer_finished
                            state.running -> R.string.timer_running
                            state.elapsedMs > 0L -> R.string.timer_paused
                            else -> R.string.timer_ready
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!state.isActive && !state.finished) {
            if (mode == TimerMode.COUNTDOWN) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DurationField(
                        value = hours,
                        onValueChange = { hours = it.filter(Char::isDigit).take(2) },
                        label = stringResource(R.string.hours),
                        modifier = Modifier.weight(1f)
                    )
                    DurationField(
                        value = minutes,
                        onValueChange = { minutes = it.filter(Char::isDigit).take(2) },
                        label = stringResource(R.string.minutes),
                        modifier = Modifier.weight(1f)
                    )
                    DurationField(
                        value = seconds,
                        onValueChange = { seconds = it.filter(Char::isDigit).take(2) },
                        label = stringResource(R.string.seconds),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                PresetRow(
                    onPreset = { totalSeconds ->
                        hours = (totalSeconds / 3600).toString()
                        minutes = ((totalSeconds % 3600) / 60).toString()
                        seconds = (totalSeconds % 60).toString()
                    }
                )
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (data.settings.timerAlert.manualTimerAlertEnabled) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Rounded.NotificationsOff
                                },
                                contentDescription = null,
                                tint = if (data.settings.timerAlert.manualTimerAlertEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.timer_alert_toggle_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.timer_alert_toggle_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (data.settings.timerAlert.manualTimerAlertEnabled) {
                            IconButton(
                                onClick = { showTimerAlertSettings = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Tune,
                                    contentDescription = stringResource(R.string.timer_alert_settings),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Switch(
                            checked = data.settings.timerAlert.manualTimerAlertEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    repository.updateSettings {
                                        it.copy(timerAlert = it.timerAlert.copy(manualTimerAlertEnabled = enabled))
                                    }
                                }
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    val manualMode = if (mode == TimerMode.COUNT_UP) TimerMode.COUNT_UP else TimerMode.COUNTDOWN
                    if (manualMode == TimerMode.COUNTDOWN && durationMs <= 0L) {
                        snackbar(context.getString(R.string.timer_zero))
                    } else {
                        TimerService.start(
                            context = context,
                            mode = manualMode,
                            totalMs = if (manualMode == TimerMode.COUNTDOWN) durationMs else 0L,
                            alertEnabled = data.settings.timerAlert.manualTimerAlertEnabled,
                            overlayEnabled = data.settings.overlay.enabled
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.start), fontWeight = FontWeight.Bold)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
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
                            onClick = { TimerService.send(context, TimerService.ACTION_STOP) },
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
                    state.finished -> {
                        Button(
                            onClick = { TimerService.send(context, TimerService.ACTION_STOP) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.reset))
                        }
                    }
                    else -> {
                        Button(
                            onClick = { TimerService.send(context, TimerService.ACTION_RESUME) },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.resume))
                        }
                        OutlinedButton(
                            onClick = { TimerService.send(context, TimerService.ACTION_STOP) },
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

        Spacer(Modifier.height(22.dp))

        Card(
            shape = MaterialTheme.shapes.large,
            border = appCardBorder(),
            elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.floating_timer),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.overlay_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = data.settings.overlay.enabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !hasOverlay) {
                                showOverlayDialog = true
                            }
                            scope.launch {
                                repository.updateSettings { it.copy(overlay = it.overlay.copy(enabled = enabled)) }
                            }
                        }
                    )
                }

                if (!hasOverlay) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.overlay_permission_needed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    TextButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                                .setData("package:${context.packageName}".toUri())
                            runCatching { context.startActivity(intent) }
                        }
                    ) {
                        Text(stringResource(R.string.action_grant))
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { showCustomize = true }) {
                    Text(stringResource(R.string.customize))
                }
            }
        }
        }
        }
    }

    if (showTimerAlertSettings) {
        TimerAlertSettingsDialog(
            initial = data.settings.timerAlert,
            onDismiss = { showTimerAlertSettings = false },
            onSave = { updated ->
                scope.launch {
                    repository.updateSettings { it.copy(timerAlert = updated) }
                }
                showTimerAlertSettings = false
            }
        )
    }

    if (showCustomize) {
        OverlayCustomizeDialog(
            initial = data.settings.overlay,
            onDismiss = { showCustomize = false },
            onSave = { updated ->
                scope.launch {
                    repository.updateSettings { it.copy(overlay = updated) }
                }
                showCustomize = false
            }
        )
    }

    if (showOverlayDialog) {
        AlertDialog(
            onDismissRequest = { showOverlayDialog = false },
            title = { Text(stringResource(R.string.floating_timer)) },
            text = { Text(stringResource(R.string.overlay_permission_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                            .setData("package:${context.packageName}".toUri())
                        runCatching { context.startActivity(intent) }
                        showOverlayDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_grant))
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayDialog = false }) {
                    Text(stringResource(R.string.action_later))
                }
            }
        )
    }
}

@Composable
private fun TimerRing(progress: Float) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val progressColor = MaterialTheme.colorScheme.primary
    Canvas(modifier = Modifier.size(280.dp)) {
        val stroke = 14.dp.toPx()
        drawCircle(
            color = trackColor,
            radius = (size.minDimension - stroke) / 2f,
            style = Stroke(width = stroke)
        )
        if (progress > 0f) {
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun DurationField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = androidx.compose.ui.text.TextStyle(
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold
        ),
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetRow(onPreset: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            5 * 60L to R.string.preset_5m,
            10 * 60L to R.string.preset_10m,
            30 * 60L to R.string.preset_30m,
            60 * 60L to R.string.preset_1h
        ).forEach { (seconds, label) ->
            FilterChip(
                selected = false,
                onClick = { onPreset(seconds) },
                label = { Text(stringResource(label)) }
            )
        }
    }
}


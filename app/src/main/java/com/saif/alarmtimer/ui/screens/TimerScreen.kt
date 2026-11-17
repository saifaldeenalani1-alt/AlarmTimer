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
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

    var mode by rememberSaveable { mutableStateOf(TimerMode.COUNTDOWN) }
    LaunchedEffect(state.mode, state.isActive) {
        if (!state.isActive) mode = state.mode
    }

    var hours by rememberSaveable { mutableStateOf("0") }
    var minutes by rememberSaveable { mutableStateOf("5") }
    var seconds by rememberSaveable { mutableStateOf("0") }

    var showCustomize by remember { mutableStateOf(false) }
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
        Spacer(Modifier.height(18.dp))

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
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    if (mode == TimerMode.COUNTDOWN && durationMs <= 0L) {
                        snackbar(context.getString(R.string.timer_zero))
                    } else {
                        TimerService.start(
                            context,
                            mode,
                            if (mode == TimerMode.COUNTDOWN) durationMs else 0L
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showCustomize = true }) {
                        Text(stringResource(R.string.customize))
                    }
                }
            }
        }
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


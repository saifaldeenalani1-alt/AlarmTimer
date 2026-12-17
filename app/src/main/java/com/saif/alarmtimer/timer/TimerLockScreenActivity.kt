package com.saif.alarmtimer.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.PomodoroStage
import com.saif.alarmtimer.data.ThemeMode
import com.saif.alarmtimer.data.TimerMode
import com.saif.alarmtimer.ui.theme.AlarmTimerTheme
import com.saif.alarmtimer.util.TimeUtils

class TimerLockScreenActivity : ComponentActivity() {

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyLockScreenFlags()

        setContent {
            AlarmTimerTheme(ThemeMode.DARK) {
                val primaryState by TimerEngine.state.collectAsStateWithLifecycle()
                val autoState by AutoTimerEngine.state.collectAsStateWithLifecycle()
                val primaryLive = primaryState.isActive || primaryState.finished || primaryState.isAlerting
                val autoLive = autoState.isActive || autoState.finished || autoState.isAlerting

                LaunchedEffect(primaryLive, autoLive) {
                    if (!primaryLive && !autoLive) {
                        finish()
                    }
                }

                val displayState = if (primaryLive) {
                    primaryState
                } else {
                    with(AutoTimerEngine) { autoState.asOverlayState() }
                }

                LockScreenTimerContent(
                    state = displayState,
                    onToggle = {
                        if (primaryLive) TimerService.send(this, TimerService.ACTION_TOGGLE)
                    },
                    onStop = {
                        if (primaryLive) {
                            TimerService.send(this, TimerService.ACTION_STOP)
                        } else {
                            TimerService.send(this, TimerService.ACTION_STOP_AUTO)
                        }
                        if (!(primaryLive && autoLive)) finish()
                    },
                    onNextPomodoro = {
                        TimerService.send(this, TimerService.ACTION_POMODORO_NEXT)
                    },
                    onDismissScreen = { finish() }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        ContextCompat.registerReceiver(this, unlockReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        runCatching { unregisterReceiver(unlockReceiver) }
        super.onStop()
    }

    private fun applyLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }

    companion object {
        fun launch(context: Context) {
            val intent = Intent(context, TimerLockScreenActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            }
            runCatching { context.startActivity(intent) }
        }
    }
}

@Composable
private fun LockScreenTimerContent(
    state: TimerEngine.State,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onNextPomodoro: () -> Unit,
    onDismissScreen: () -> Unit
) {
    val accentColor = when {
        state.isAlerting -> Color(0xFFEF4444)
        state.mode == TimerMode.POMODORO -> when (state.pomodoroStage) {
            PomodoroStage.WORK -> Color(0xFFFF5252)
            PomodoroStage.SHORT_BREAK -> Color(0xFF00E676)
            PomodoroStage.LONG_BREAK -> Color(0xFF448AFF)
        }
        state.isAuto -> Color(state.autoBadgeColor)
        state.taskId != null -> Color(state.taskColor)
        !state.running && state.isActive -> Color(0xFFFFB300)
        else -> MaterialTheme.colorScheme.primary
    }

    val badgeLabel = when {
        state.isAlerting -> "⏰ انتهى المؤقت!"
        state.mode == TimerMode.POMODORO -> when (state.pomodoroStage) {
            PomodoroStage.WORK -> "🍅 بومودورو · الجولة ${state.pomodoroCycle}"
            PomodoroStage.SHORT_BREAK -> "☕ استراحة قصيرة"
            PomodoroStage.LONG_BREAK -> "🌴 استراحة طويلة"
        }
        state.isAuto -> "${state.autoBadgeSymbol.ifBlank { "⚡" }} مؤقت تلقائي"
        state.taskId != null -> "${state.taskIcon.ifBlank { "📚" }} ${state.taskTitle.orEmpty()}"
        else -> "⏱️ المؤقت العائم"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0B0D14),
                        Color(0xFF121521),
                        Color(0xFF0A0C12)
                    )
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF171B29)),
            border = BorderStroke(2.dp, accentColor.copy(alpha = 0.75f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = badgeLabel,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = if (state.isAlerting) "00:00" else TimeUtils.formatDuration(state.displayMs),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = Color.White,
                    letterSpacing = 2.sp
                )

                if (state.mode != TimerMode.COUNT_UP && state.totalMs > 0L) {
                    LinearProgressIndicator(
                        progress = { if (state.isAlerting) 1f else (1f - state.progress).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = accentColor,
                        trackColor = Color.White.copy(alpha = 0.12f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.isAlerting) {
                        Button(
                            onClick = onStop,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                        ) {
                            Icon(Icons.Rounded.NotificationsOff, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.timer_alert_stop), fontWeight = FontWeight.Bold)
                        }
                        if (state.mode == TimerMode.POMODORO) {
                            FilledTonalButton(
                                onClick = onNextPomodoro,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("المرحلة التالية", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        if (!state.isAuto) {
                            FilledTonalButton(
                                onClick = onToggle,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(if (state.running) R.string.pause else R.string.resume),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onStop,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.stop))
                        }
                    }
                }

                TextButton(onClick = onDismissScreen) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = Color.White.copy(alpha = 0.7f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "إخفاء عن شاشة القفل",
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

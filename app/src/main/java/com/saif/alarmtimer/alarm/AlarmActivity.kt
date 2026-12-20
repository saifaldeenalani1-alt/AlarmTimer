package com.saif.alarmtimer.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.Alarm
import com.saif.alarmtimer.data.ThemeMode
import com.saif.alarmtimer.ui.theme.AlarmTimerTheme
import com.saif.alarmtimer.util.MathChallenge
import com.saif.alarmtimer.util.MathQuestion
import com.saif.alarmtimer.util.SilentMode
import com.saif.alarmtimer.util.TimeUtils

class AlarmActivity : ComponentActivity() {

    private var alarmState by mutableStateOf<Alarm?>(null)

    private val stoppedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AlarmService.ACTION_ALARM_STOPPED) {
                finish()
            }
        }
    }

    private fun shouldSuppressBySilent(alarm: Alarm? = alarmState): Boolean =
        alarm?.respectSilentMode == true && SilentMode.isOn(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alarmState = AlarmIntents.read(intent)
        val alarm = alarmState
        if (alarm == null || shouldSuppressBySilent(alarm)) {
            finish()
            return
        }
        applyWindowFlags()

        setContent {
            AlarmTimerTheme(ThemeMode.DARK) {
                val alarm = alarmState ?: return@AlarmTimerTheme
                AlarmRingContent(
                    alarm = alarm,
                    onDismiss = { dismiss() },
                    onSnooze = { snooze() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        AlarmIntents.read(intent)?.let { alarmState = it }
    }

    override fun onResume() {
        super.onResume()
        if (shouldSuppressBySilent()) {
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(AlarmService.ACTION_ALARM_STOPPED)
        ContextCompat.registerReceiver(this, stoppedReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        runCatching { unregisterReceiver(stoppedReceiver) }
        super.onStop()
    }

    private fun dismiss() {
        startService(
            Intent(this, AlarmService::class.java)
                .setAction(AlarmService.ACTION_STOP)
                .putExtra(AlarmIntents.EXTRA_FROM_CHALLENGE, true)
        )
        finish()
    }

    private fun snooze() {
        val alarm = alarmState ?: return
        val intent = AlarmIntents.put(
            Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_SNOOZE),
            alarm
        ).putExtra(AlarmIntents.EXTRA_FROM_CHALLENGE, true)
        startService(intent)
        finish()
    }

    private fun applyWindowFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }

    companion object {
        fun launch(context: Context, alarm: Alarm) {
            val intent = AlarmIntents.put(Intent(context, AlarmActivity::class.java), alarm).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            }
            runCatching { context.startActivity(intent) }
        }
    }
}

@Composable
private fun AlarmRingContent(
    alarm: Alarm,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val currentTime = remember { java.time.LocalTime.now() }
    val displayHour = if (alarm.intervalMinutes > 0) currentTime.hour else alarm.hour
    val displayMinute = if (alarm.intervalMinutes > 0) currentTime.minute else alarm.minute
    val time = TimeUtils.formatTime(displayHour, displayMinute, is24Hour)
    val suffix = TimeUtils.amPm(
        displayHour,
        is24Hour,
        stringResource(R.string.am_short),
        stringResource(R.string.pm_short)
    )

    var mathQuestion by remember { mutableStateOf<MathQuestion?>(null) }
    var answer by remember { mutableStateOf("") }
    var answerError by remember { mutableStateOf(false) }
    var challengeAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    BackHandler(enabled = !alarm.mathChallenge) { onDismiss() }

    val requestAlarmAction: (() -> Unit) -> Unit = { action ->
        if (alarm.mathChallenge) {
            mathQuestion = MathChallenge.generate()
            answer = ""
            answerError = false
            challengeAction = action
        } else {
            action()
        }
    }

    val infinite = rememberInfiniteTransition(label = "pulse")
    val pulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF070B18), Color(0xFF1B2678), Color(0xFF070B18))
                )
            )
            .padding(horizontal = 28.dp, vertical = 48.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .scale(pulse)
                    .background(Color.White.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(56.dp)
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.alarm_ringing),
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.titleMedium
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = time,
                    color = Color.White,
                    fontSize = 72.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    textAlign = TextAlign.Center
                )
                if (suffix != null) {
                    Text(
                        text = " $suffix",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 24.sp,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }
            }
            if (alarm.label.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = alarm.label,
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
            }
            if (alarm.intervalMinutes > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.repeat_every_minutes, alarm.intervalMinutes),
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Spacer(Modifier.weight(1f))
            if (alarm.mathChallenge) {
                Text(
                    text = stringResource(R.string.math_challenge_hint),
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
            }
            if (alarm.snoozeEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedButton(
                        onClick = { requestAlarmAction(onSnooze) },
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text(
                            text = stringResource(R.string.snooze_minutes, alarm.snoozeMinutes),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = { requestAlarmAction(onDismiss) },
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.dismiss),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Button(
                    onClick = { requestAlarmAction(onDismiss) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                ) {
                    Text(
                        text = stringResource(R.string.dismiss),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    mathQuestion?.let { question ->
        AlertDialog(
            onDismissRequest = {
                mathQuestion = null
                challengeAction = null
                answerError = false
            },
            title = { Text(stringResource(R.string.math_challenge)) },
            text = {
                Column {
                    Text(question.prompt)
                    OutlinedTextField(
                        value = answer,
                        onValueChange = { input ->
                            answer = input.mapNotNull { character ->
                                character.digitToIntOrNull()?.let { ('0'.code + it).toChar() }
                            }.take(4).joinToString("")
                        },
                        label = { Text(stringResource(R.string.math_answer)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    if (answerError) {
                        Text(
                            stringResource(R.string.math_answer_incorrect),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (answer.toIntOrNull() == question.answer) {
                            val action = challengeAction
                            mathQuestion = null
                            challengeAction = null
                            answerError = false
                            action?.invoke()
                        } else {
                            answerError = true
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        mathQuestion = null
                        challengeAction = null
                        answerError = false
                    }
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

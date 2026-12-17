package com.saif.alarmtimer.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saif.alarmtimer.R
import com.saif.alarmtimer.alarm.AlarmScheduler
import com.saif.alarmtimer.data.Alarm
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.data.ClockStyle
import com.saif.alarmtimer.ui.theme.LocalThemeVisualSpec
import com.saif.alarmtimer.ui.theme.appCardBorder
import com.saif.alarmtimer.util.TimeUtils
import com.saif.alarmtimer.widget.WidgetType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun HomeScreen(
    repository: AppRepository,
    data: AppData,
    snackbar: (String) -> Unit,
    onOpenWidgetStudio: (WidgetType) -> Unit = {}
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val scheduler = remember { AlarmScheduler(context) }
    val scope = rememberCoroutineScope()
    var editingAlarm by remember { mutableStateOf<Alarm?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    val clock = data.settings.clock
    val dateText = DateFormat.getDateInstance(DateFormat.FULL, locale)
        .format(Date())
    val upcoming = data.alarms
        .asSequence()
        .filter { it.enabled }
        .mapNotNull { alarm ->
            TimeUtils.nextTriggerMillis(alarm, now.atZone(ZoneId.systemDefault()))
                ?.let { trigger -> alarm to trigger }
        }
        .minByOrNull { it.second }
    val nextAlarm = upcoming?.first
    val nextTrigger = upcoming?.second

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 24.dp)
    ) {
        Text(
            text = stringResource(R.string.tab_home),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(18.dp))

        val heroBg = LocalThemeVisualSpec.current.heroContainer
        val onHero = LocalThemeVisualSpec.current.onHeroContainer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            heroBg,
                            heroBg.copy(alpha = 0.88f)
                        )
                    ),
                    MaterialTheme.shapes.extraLarge
                )
                .padding(horizontal = 22.dp, vertical = 26.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (clock.style == ClockStyle.ANALOG) {
                    AnalogClock(
                        time = now.toLocalTime(),
                        showSeconds = clock.showSeconds,
                        tint = onHero
                    )
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = TimeUtils.formatClock(
                                now.toLocalTime(),
                                clock.is24Hour,
                                clock.showSeconds
                            ),
                            color = onHero,
                            fontSize = 60.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            textAlign = TextAlign.Center
                        )
                        TimeUtils.clockSuffix(
                            now.toLocalTime(),
                            clock.is24Hour,
                            stringResource(R.string.am_short),
                            stringResource(R.string.pm_short)
                        )?.let { suffix ->
                            Text(
                                text = " $suffix",
                                color = onHero.copy(alpha = 0.8f),
                                fontSize = 20.sp,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = dateText,
                    color = onHero.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        Card(
            shape = MaterialTheme.shapes.large,
            border = appCardBorder(),
            elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = if (nextAlarm != null) {
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable {
                        editingAlarm = nextAlarm
                        showEditor = true
                    }
            } else {
                Modifier.fillMaxWidth()
            }
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.next_alarm),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (nextAlarm != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = stringResource(R.string.click_to_edit),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.click_to_edit),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (nextAlarm == null || nextTrigger == null) {
                    Text(
                        text = stringResource(R.string.no_next_alarm),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val is24 = clock.is24Hour
                    val triggerTime = TimeUtils.triggerAsZoned(nextTrigger).toLocalTime()
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = TimeUtils.formatTime(
                                triggerTime.hour,
                                triggerTime.minute,
                                is24
                            ) + (TimeUtils.amPm(
                                triggerTime.hour,
                                is24,
                                stringResource(R.string.am_short),
                                stringResource(R.string.pm_short)
                            )?.let { " $it" } ?: ""),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (nextAlarm.intervalMinutes > 0) {
                        Text(
                            text = stringResource(
                                R.string.repeat_every_minutes,
                                nextAlarm.intervalMinutes
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (nextAlarm.label.isNotBlank()) {
                        Text(
                            text = nextAlarm.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = homeRelativeText(nextTrigger, System.currentTimeMillis()),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (data.settings.autoCounters) {
            Spacer(Modifier.height(14.dp))

            Card(
                shape = MaterialTheme.shapes.large,
                border = appCardBorder(),
                elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.next_month_start),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        val today = LocalDate.now()
                        val monthDays =
                            TimeUtils.nextMonthStart(today).toEpochDay() - today.toEpochDay()
                        Text(
                            text = pluralStringResource(
                                R.plurals.days_until_next_month_plurals,
                                monthDays.toInt(),
                                monthDays.toInt()
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Card(
            shape = MaterialTheme.shapes.large,
            border = appCardBorder(),
            elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .clickable { onOpenWidgetStudio(WidgetType.CLOCK) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.widget_studio_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.widget_studio_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showEditor && editingAlarm != null) {
        AlarmEditorSheet(
            initial = editingAlarm,
            weekendDays = data.settings.weekendDays.toSet(),
            onDismiss = { showEditor = false },
            onSave = { alarm ->
                scope.launch {
                    repository.upsertAlarm(alarm)
                    if (alarm.enabled) scheduler.schedule(alarm)
                    showEditor = false
                    snackbar(context.getString(R.string.alarm_saved))
                }
            }
        )
    }
}

@Composable
private fun homeRelativeText(triggerAt: Long, now: Long): String {
    val remaining = TimeUtils.remainingLabel(triggerAt, now)
    return when (remaining.unit) {
        TimeUtils.RemainingUnit.NOW -> stringResource(R.string.relative_now)
        TimeUtils.RemainingUnit.MINUTES ->
            stringResource(R.string.relative_in_minutes, remaining.value.toInt())
        TimeUtils.RemainingUnit.HOURS ->
            stringResource(R.string.relative_in_hours, remaining.value.toInt())
        TimeUtils.RemainingUnit.HOURS_MINUTES ->
            stringResource(
                R.string.relative_in_hours_minutes,
                remaining.value.toInt(),
                remaining.extraValue.toInt()
            )
        TimeUtils.RemainingUnit.DAYS ->
            stringResource(R.string.relative_in_days, remaining.value.toInt())
    }
}

@Composable
private fun AnalogClock(
    time: LocalTime,
    showSeconds: Boolean,
    tint: Color
) {
    Canvas(modifier = Modifier.size(210.dp)) {
        val stroke = 5.dp.toPx()
        val radius = (size.minDimension - stroke) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = tint.copy(alpha = 0.9f),
            radius = radius,
            center = center,
            style = Stroke(width = stroke)
        )
        for (tick in 0 until 60) {
            val angle = Math.toRadians(tick * 6.0 - 90.0)
            val outer = radius - 3.dp.toPx()
            val inner = outer - if (tick % 5 == 0) 10.dp.toPx() else 4.dp.toPx()
            val start = Offset(
                (center.x + cos(angle) * inner).toFloat(),
                (center.y + sin(angle) * inner).toFloat()
            )
            val end = Offset(
                (center.x + cos(angle) * outer).toFloat(),
                (center.y + sin(angle) * outer).toFloat()
            )
            drawLine(
                color = tint.copy(alpha = if (tick % 5 == 0) 0.85f else 0.4f),
                start = start,
                end = end,
                strokeWidth = if (tick % 5 == 0) 2.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        fun hand(angleDegrees: Double, length: Float, width: Float, alpha: Float) {
            val angle = Math.toRadians(angleDegrees - 90.0)
            val end = Offset(
                (center.x + cos(angle) * length).toFloat(),
                (center.y + sin(angle) * length).toFloat()
            )
            drawLine(
                color = tint.copy(alpha = alpha),
                start = center,
                end = end,
                strokeWidth = width,
                cap = StrokeCap.Round
            )
        }

        val minuteFraction = time.minute + time.second / 60f
        val hourAngle = (time.hour % 12 + minuteFraction / 60f) * 30.0
        val minuteAngle = minuteFraction * 6.0
        hand(hourAngle, radius * 0.5f, 7.dp.toPx(), 0.95f)
        hand(minuteAngle, radius * 0.72f, 4.5.dp.toPx(), 0.95f)
        if (showSeconds) {
            hand(time.second * 6.0, radius * 0.82f, 2.dp.toPx(), 0.8f)
        }
        drawCircle(
            color = tint,
            radius = min(6.dp.toPx(), radius * 0.06f),
            center = center
        )
    }
}

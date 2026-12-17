package com.saif.alarmtimer.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.saif.alarmtimer.R
import com.saif.alarmtimer.alarm.AlarmScheduler
import com.saif.alarmtimer.data.Alarm
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.ui.components.AudioTrimmerDialog
import com.saif.alarmtimer.util.TimeUtils
import com.saif.alarmtimer.ui.theme.LocalThemeVisualSpec
import com.saif.alarmtimer.ui.theme.appCardBorder
import com.saif.alarmtimer.util.AlarmRepeatProfiles
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

private val dayStringRes = mapOf(
    1 to R.string.day_mon_short,
    2 to R.string.day_tue_short,
    3 to R.string.day_wed_short,
    4 to R.string.day_thu_short,
    5 to R.string.day_fri_short,
    6 to R.string.day_sat_short,
    7 to R.string.day_sun_short
)

private val dayFullStringRes = mapOf(
    1 to R.string.day_mon,
    2 to R.string.day_tue,
    3 to R.string.day_wed,
    4 to R.string.day_thu,
    5 to R.string.day_fri,
    6 to R.string.day_sat,
    7 to R.string.day_sun
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmsScreen(
    repository: AppRepository,
    data: AppData,
    snackbar: (String) -> Unit,
    snackbarAction: (String, String, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scheduler = remember { AlarmScheduler(context) }
    val scope = rememberCoroutineScope()

    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Alarm?>(null) }
    var deleteTarget by remember { mutableStateOf<Alarm?>(null) }
    var showExactDialog by remember { mutableStateOf(false) }
    var exactAllowed by remember { mutableStateOf(scheduler.canScheduleExact()) }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowExact = scheduler.canScheduleExact()
                if (!exactAllowed && nowExact) {
                    scheduler.rescheduleAll(data.alarms)
                }
                exactAllowed = nowExact
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val sorted = remember(data.alarms) {
        data.alarms.sortedWith(
            compareBy<Alarm> { if (it.enabled) 0 else 1 }
                .thenBy { TimeUtils.nextTriggerMillis(it) ?: Long.MAX_VALUE }
        )
    }
    val upcoming = remember(data.alarms, now) {
        val zonedNow = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
        data.alarms
            .asSequence()
            .filter { it.enabled }
            .mapNotNull { alarm ->
                TimeUtils.nextTriggerMillis(alarm, zonedNow)?.let { trigger -> alarm to trigger }
            }
            .minByOrNull { it.second }
    }
    val nextAlarm = upcoming?.first
    val nextTrigger = upcoming?.second

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.tab_alarms),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            item {
                NextAlarmCard(nextAlarm, nextTrigger, now)
            }

            if (!exactAllowed) {
                item {
                    ExactAlarmBanner(
                        onGrant = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                    .setData("package:${context.packageName}".toUri())
                                runCatching { context.startActivity(intent) }
                            }
                        }
                    )
                }
            }

            if (sorted.isEmpty()) {
                item {
                    EmptyAlarms()
                }
            } else {
                items(sorted, key = { it.id }) { alarm ->
                    AlarmCard(
                        modifier = Modifier.animateItem(),
                        alarm = alarm,
                        onToggle = { enabled ->
                            val updated = alarm.copy(enabled = enabled)
                            scope.launch {
                                repository.upsertAlarm(updated)
                                if (enabled) scheduler.schedule(updated) else scheduler.cancel(updated)
                            }
                        },
                        onClick = {
                            editing = alarm
                            showEditor = true
                        },
                        onDelete = {
                            if (alarm.id != AppRepository.DEFAULT_SALAWAT_ALARM_ID) {
                                deleteTarget = alarm
                            }
                        }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editing = null
                showEditor = true
            },
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
            shape = MaterialTheme.shapes.medium,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.add_alarm)) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        )
    }

    if (showEditor) {
        AlarmEditorSheet(
            initial = editing,
            weekendDays = data.settings.weekendDays.toSet(),
            onDismiss = { showEditor = false },
            onSave = { alarm ->
                val needsExact = !scheduler.canScheduleExact()
                scope.launch {
                    repository.upsertAlarm(alarm)
                    if (alarm.enabled) scheduler.schedule(alarm)
                    snackbar(context.getString(R.string.alarm_saved))
                }
                showEditor = false
                if (needsExact) showExactDialog = true
            }
        )
    }

    deleteTarget?.let { alarm ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete_alarm)) },
            text = { Text(stringResource(R.string.delete_alarm_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scheduler.cancel(alarm)
                        scope.launch {
                            repository.deleteAlarm(alarm.id)
                            snackbarAction(
                                context.getString(R.string.alarm_deleted),
                                context.getString(R.string.action_undo)
                            ) {
                                scope.launch {
                                    repository.upsertAlarm(alarm)
                                    if (alarm.enabled) scheduler.schedule(alarm)
                                }
                            }
                        }
                        deleteTarget = null
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showExactDialog) {
        AlertDialog(
            onDismissRequest = { showExactDialog = false },
            title = { Text(stringResource(R.string.exact_alarm_title)) },
            text = { Text(stringResource(R.string.exact_alarm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                .setData("package:${context.packageName}".toUri())
                            runCatching { context.startActivity(intent) }
                        }
                        showExactDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_grant))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExactDialog = false }) {
                    Text(stringResource(R.string.action_later))
                }
            }
        )
    }
}

@Composable
private fun NextAlarmCard(alarm: Alarm?, triggerAt: Long?, now: Long) {
    val context = LocalContext.current
    val is24 = DateFormat.is24HourFormat(context)
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(listOf(primary, tertiary)),
                RoundedCornerShape(28.dp)
            )
            .padding(22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.next_alarm),
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                style = MaterialTheme.typography.titleSmall
            )
        }
        Spacer(Modifier.height(10.dp))
        if (alarm == null || triggerAt == null) {
            Text(
                text = stringResource(R.string.no_next_alarm),
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        } else {
            val triggerTime = TimeUtils.triggerAsZoned(triggerAt).toLocalTime()
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = TimeUtils.formatTime(triggerTime.hour, triggerTime.minute, is24),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Bold
                )
                TimeUtils.amPm(
                    triggerTime.hour,
                    is24,
                    stringResource(R.string.am_short),
                    stringResource(R.string.pm_short)
                )?.let { suffix ->
                    Text(
                        text = " $suffix",
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                        fontSize = 18.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }
            if (alarm.intervalMinutes > 0) {
                Text(
                    text = stringResource(R.string.repeat_every_minutes, alarm.intervalMinutes),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                text = alarm.label.ifBlank { relativeText(triggerAt, now) },
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium
            )
            if (alarm.label.isNotBlank()) {
                Text(
                    text = relativeText(triggerAt, now),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun relativeText(triggerAt: Long, now: Long): String {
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
private fun ExactAlarmBanner(onGrant: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.exact_alarm_title),
                color = MaterialTheme.colorScheme.onErrorContainer,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.exact_alarm_message),
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onGrant) {
                Text(stringResource(R.string.action_grant))
            }
        }
    }
}

@Composable
private fun EmptyAlarms() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Rounded.Alarm,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.no_alarms),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.no_alarms_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmCard(
    modifier: Modifier = Modifier,
    alarm: Alarm,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val is24 = DateFormat.is24HourFormat(context)
    Card(
        modifier = modifier,
        onClick = onClick,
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
                .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = TimeUtils.formatTime(alarm.hour, alarm.minute, is24),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (alarm.enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                        }
                    )
                    TimeUtils.amPm(
                        alarm.hour,
                        is24,
                        stringResource(R.string.am_short),
                        stringResource(R.string.pm_short)
                    )?.let { suffix ->
                        Text(
                            text = " $suffix",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
                if (alarm.label.isNotBlank()) {
                    Text(
                        text = alarm.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = repeatSummary(alarm),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Switch(checked = alarm.enabled, onCheckedChange = onToggle)
            if (alarm.id != AppRepository.DEFAULT_SALAWAT_ALARM_ID) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.delete_alarm),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun repeatSummary(alarm: Alarm): String {
    val separator = stringResource(R.string.list_separator)
    return when {
        alarm.intervalMinutes > 0 && alarm.repeatDays.isNotEmpty() -> {
            val interval = stringResource(R.string.repeat_every_minutes, alarm.intervalMinutes)
            val days = if (alarm.repeatDays.size == 7) {
                stringResource(R.string.every_day)
            } else {
                TimeUtils.weekOrder
                    .filter { it in alarm.repeatDays }
                    .map { stringResource(dayStringRes.getValue(it)) }
                    .joinToString(separator)
            }
            stringResource(R.string.repeat_interval_days, interval, days)
        }
        alarm.intervalMinutes > 0 -> stringResource(R.string.repeat_every_minutes, alarm.intervalMinutes)
        alarm.repeatDays.isEmpty() -> stringResource(R.string.repeat_once)
        alarm.repeatDays.size == 7 -> stringResource(R.string.every_day)
        else -> TimeUtils.weekOrder
            .filter { it in alarm.repeatDays }
            .map { stringResource(dayStringRes.getValue(it)) }
            .joinToString(separator)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AlarmEditorSheet(
    initial: Alarm?,
    weekendDays: Set<Int>,
    onDismiss: () -> Unit,
    onSave: (Alarm) -> Unit
) {
    val context = LocalContext.current
    val is24 = DateFormat.is24HourFormat(context)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val now = java.time.LocalTime.now()
    val timeState = rememberTimePickerState(
        initialHour = initial?.hour ?: now.hour,
        initialMinute = initial?.minute ?: now.minute,
        is24Hour = is24
    )

    var label by rememberSaveable { mutableStateOf(initial?.label.orEmpty()) }
    var selectedDays by remember {
        mutableStateOf((initial?.repeatDays ?: emptyList()).toSet())
    }
    var vibrate by remember { mutableStateOf(initial?.vibrate ?: true) }
    var toneUri by remember { mutableStateOf(initial?.toneUri) }
    var snoozeEnabled by remember { mutableStateOf(initial?.snoozeEnabled ?: true) }
    var snooze by remember { mutableIntStateOf(initial?.snoozeMinutes ?: 5) }
    var ringDuration by remember { mutableIntStateOf(initial?.ringDurationMinutes ?: 10) }
    var toneStartSeconds by remember { mutableIntStateOf(initial?.toneStartSeconds ?: 0) }
    var toneEndSeconds by remember { mutableIntStateOf(initial?.toneEndSeconds ?: 0) }
    var showTrimmerDialog by remember { mutableStateOf(false) }
    var mathChallenge by remember { mutableStateOf(initial?.mathChallenge ?: false) }
    var gradualVolume by remember { mutableStateOf(initial?.gradualVolume ?: true) }
    var loopTone by remember { mutableStateOf(initial?.loopTone ?: true) }
    var respectSilentMode by remember { mutableStateOf(initial?.respectSilentMode ?: false) }
    var intervalMode by remember { mutableStateOf((initial?.intervalMinutes ?: 0) > 0) }
    var limitIntervalDays by remember {
        mutableStateOf((initial?.intervalMinutes ?: 0) > 0 && initial?.repeatDays?.isNotEmpty() == true)
    }
    var intervalText by rememberSaveable {
        mutableStateOf((initial?.intervalMinutes?.takeIf { it > 0 } ?: 15).toString())
    }
    var hasEndTime by remember { mutableStateOf(initial?.endHour != null && initial?.endMinute != null) }
    val endTimeState = rememberTimePickerState(
        initialHour = initial?.endHour ?: 18,
        initialMinute = initial?.endMinute ?: 0,
        is24Hour = is24
    )
    var showTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showToneDialog by remember { mutableStateOf(false) }

    val tonePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(
                    RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                    Uri::class.java
                )
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            uri?.let { picked ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        picked,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            toneUri = uri?.toString()
        }
    }

    val toneTitle = remember(toneUri) {
        when (val current = toneUri) {
            null -> context.getString(R.string.default_tone)
            else -> if (AppRepository.isSalawatToneUri(current)) {
                "الصلاة على النبي ﷺ (نغمة مضمّنة)"
            } else {
                runCatching {
                    RingtoneManager.getRingtone(context, current.toUri())?.getTitle(context)
                }.getOrNull() ?: context.getString(R.string.alarm_sound)
            }
        }
    }

    fun launchTonePicker() {
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(
                RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            )
            toneUri?.let {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, it.toUri())
            }
        }
        runCatching { tonePicker.launch(intent) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp)
            ) {
            Text(
                text = stringResource(
                    if (initial == null) R.string.add_alarm else R.string.edit_alarm
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(16.dp))

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !intervalMode,
                    onClick = { intervalMode = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text(stringResource(R.string.alarm_mode_clock))
                }
                SegmentedButton(
                    selected = intervalMode,
                    onClick = { intervalMode = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text(stringResource(R.string.alarm_mode_interval))
                }
            }
            Spacer(Modifier.height(16.dp))

            if (intervalMode) {
                AlarmTimeCard(
                    hour = timeState.hour,
                    minute = timeState.minute,
                    is24 = is24,
                    caption = stringResource(R.string.alarm_start_time),
                    onClick = { showTimePicker = true }
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.enable_end_time),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = hasEndTime,
                        onCheckedChange = { hasEndTime = it }
                    )
                }
                if (hasEndTime) {
                    Spacer(Modifier.height(8.dp))
                    AlarmTimeCard(
                        hour = endTimeState.hour,
                        minute = endTimeState.minute,
                        is24 = is24,
                        caption = stringResource(R.string.alarm_end_time),
                        onClick = { showEndTimePicker = true }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(
                                R.string.repeat_every_minutes,
                                intervalText.toIntOrNull()?.coerceIn(1, 1440) ?: 15
                            ),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = intervalText,
                            onValueChange = {
                                intervalText = it.filter(Char::isDigit).take(4)
                            },
                            label = { Text(stringResource(R.string.interval_minutes)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(5, 10, 15, 30, 60, 120).forEach { minutes ->
                                FilterChip(
                                    selected = intervalText.toIntOrNull() == minutes,
                                    onClick = { intervalText = minutes.toString() },
                                    label = { Text(stringResource(R.string.minutes_short, minutes)) }
                                )
                            }
                        }
                    }
                }
            } else {
                AlarmTimeCard(
                    hour = timeState.hour,
                    minute = timeState.minute,
                    is24 = is24,
                    caption = stringResource(R.string.select_time),
                    onClick = { showTimePicker = true }
                )
            }
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(stringResource(R.string.alarm_label)) },
                placeholder = { Text(stringResource(R.string.alarm_label_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(18.dp))

            if (intervalMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.limit_interval_days),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            stringResource(R.string.limit_interval_days_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = limitIntervalDays,
                        onCheckedChange = { enabled ->
                            limitIntervalDays = enabled
                            if (enabled && selectedDays.isEmpty()) {
                                selectedDays = (1..7).toSet()
                            }
                        }
                    )
                }
                if (limitIntervalDays) {
                    RepeatDaysSelector(
                        selectedDays = selectedDays,
                        weekendDays = weekendDays,
                        allowOnce = false,
                        onSelectionChange = { selectedDays = it }
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
            } else {
                Text(
                    text = stringResource(R.string.repeat),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                RepeatDaysSelector(
                    selectedDays = selectedDays,
                    weekendDays = weekendDays,
                    allowOnce = true,
                    onSelectionChange = { selectedDays = it }
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.alarm_sound), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = toneTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { showToneDialog = true }) {
                    Text(stringResource(R.string.choose_tone))
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val hasCustomTrim = toneStartSeconds > 0 || toneEndSeconds > 0
                val trimLabel = if (hasCustomTrim) {
                    val startStr = "%02d:%02d".format(toneStartSeconds / 60, toneStartSeconds % 60)
                    val endStr = if (toneEndSeconds > 0) {
                        "%02d:%02d".format(toneEndSeconds / 60, toneEndSeconds % 60)
                    } else "..."
                    stringResource(R.string.trim_custom_badge, startStr, endStr)
                } else {
                    stringResource(R.string.trim_full_track)
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasCustomTrim) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ) {
                    Text(
                        text = trimLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasCustomTrim) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                TextButton(onClick = { showTrimmerDialog = true }) {
                    Icon(
                        Icons.Rounded.ContentCut,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.trim_tone))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.vibrate),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall
                )
                Switch(checked = vibrate, onCheckedChange = { vibrate = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.snooze),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall
                )
                Switch(checked = snoozeEnabled, onCheckedChange = { snoozeEnabled = it })
            }
            if (snoozeEnabled) {
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15, 30).forEach { minutes ->
                        FilterChip(
                            selected = snooze == minutes,
                            onClick = { snooze = minutes },
                            label = { Text(stringResource(R.string.minutes_short, minutes)) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ring_duration),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = stringResource(R.string.ring_duration_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1, 2, 5, 10, 15).forEach { minutes ->
                    FilterChip(
                        selected = ringDuration == minutes,
                        onClick = { ringDuration = minutes },
                        label = { Text(stringResource(R.string.minutes_short, minutes)) }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            AlarmOptionRow(
                title = stringResource(R.string.math_challenge),
                description = stringResource(R.string.math_challenge_desc),
                checked = mathChallenge,
                onCheckedChange = { mathChallenge = it }
            )
            AlarmOptionRow(
                title = stringResource(R.string.gradual_volume),
                description = stringResource(R.string.gradual_volume_desc),
                checked = gradualVolume,
                onCheckedChange = { gradualVolume = it }
            )
            AlarmOptionRow(
                title = stringResource(R.string.play_tone_once),
                description = stringResource(R.string.play_tone_once_desc),
                checked = !loopTone,
                onCheckedChange = { loopTone = !it }
            )
            AlarmOptionRow(
                title = stringResource(R.string.respect_silent_mode),
                description = stringResource(R.string.respect_silent_mode_desc),
                checked = respectSilentMode,
                onCheckedChange = { respectSilentMode = it }
            )
            }

            Surface(
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Button(
                onClick = {
                    val base = initial ?: Alarm()
                    onSave(
                        base.copy(
                            hour = timeState.hour,
                            minute = timeState.minute,
                            endHour = if (intervalMode && hasEndTime) endTimeState.hour else null,
                            endMinute = if (intervalMode && hasEndTime) endTimeState.minute else null,
                            label = label.trim(),
                            repeatDays = if (intervalMode && !limitIntervalDays) {
                                emptyList()
                            } else {
                                selectedDays.toList().sorted()
                            },
                            intervalMinutes = if (intervalMode) {
                                intervalText.toIntOrNull()?.coerceIn(1, 1440) ?: 15
                            } else {
                                0
                            },
                            vibrate = vibrate,
                            toneUri = toneUri,
                            snoozeEnabled = snoozeEnabled,
                            snoozeMinutes = snooze,
                            ringDurationMinutes = ringDuration,
                            toneStartSeconds = toneStartSeconds,
                            toneEndSeconds = toneEndSeconds,
                            mathChallenge = mathChallenge,
                            gradualVolume = gradualVolume,
                            loopTone = loopTone,
                            respectSilentMode = respectSilentMode
                        )
                    )
                    scope.launch { sheetState.hide() }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
                }
            }
        }
    }

    if (showToneDialog) {
        AlertDialog(
            onDismissRequest = { showToneDialog = false },
            title = { Text(stringResource(R.string.choose_tone)) },
            text = {
                Column {
                    ToneOption(
                        label = stringResource(R.string.default_tone),
                        selected = toneUri == null,
                        onClick = {
                            toneUri = null
                            toneStartSeconds = 0
                            toneEndSeconds = 0
                            showToneDialog = false
                        }
                    )
                    ToneOption(
                        label = "الصلاة على النبي ﷺ (نغمة مضمّنة)",
                        selected = AppRepository.isSalawatToneUri(toneUri),
                        onClick = {
                            toneUri = AppRepository.defaultSalawatToneUri(context)
                            toneStartSeconds = 0
                            toneEndSeconds = 0
                            showToneDialog = false
                        }
                    )
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    TextButton(
                        onClick = {
                            showToneDialog = false
                            launchTonePicker()
                        }
                    ) {
                        Text(stringResource(R.string.tone_from_device))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showToneDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.alarm_start_time)) },
            text = {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showEndTimePicker) {
        AlertDialog(
            onDismissRequest = { showEndTimePicker = false },
            title = { Text(stringResource(R.string.alarm_end_time)) },
            text = {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = endTimeState)
                }
            },
            confirmButton = {
                TextButton(onClick = { showEndTimePicker = false }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showTrimmerDialog) {
        AudioTrimmerDialog(
            toneUri = toneUri,
            initialStartSeconds = toneStartSeconds,
            initialEndSeconds = toneEndSeconds,
            onDismiss = { showTrimmerDialog = false },
            onSave = { startSec, endSec ->
                toneStartSeconds = startSec
                toneEndSeconds = endSec
                showTrimmerDialog = false
            }
        )
    }
}

@Composable
private fun AlarmOptionRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun RepeatDaysSelector(
    selectedDays: Set<Int>,
    weekendDays: Set<Int>,
    allowOnce: Boolean,
    onSelectionChange: (Set<Int>) -> Unit
) {
    Spacer(Modifier.height(6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TimeUtils.weekOrder.forEach { day ->
            FilterChip(
                selected = day in selectedDays,
                onClick = {
                    if (day in selectedDays) {
                        if (allowOnce || selectedDays.size > 1) {
                            onSelectionChange(selectedDays - day)
                        }
                    } else {
                        onSelectionChange(selectedDays + day)
                    }
                },
                label = { Text(stringResource(dayStringRes.getValue(day))) }
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (allowOnce) {
            TextButton(onClick = { onSelectionChange(emptySet()) }) {
                Text(stringResource(R.string.repeat_once))
            }
        }
        val workdays = AlarmRepeatProfiles.workdays(weekendDays)
        val weekends = AlarmRepeatProfiles.weekends(weekendDays)
        if (workdays.isNotEmpty()) {
            TextButton(onClick = { onSelectionChange(workdays) }) {
                Text(stringResource(R.string.workdays))
            }
        }
        if (weekends.isNotEmpty()) {
            TextButton(onClick = { onSelectionChange(weekends) }) {
                Text(stringResource(R.string.weekends))
            }
        }
        TextButton(onClick = { onSelectionChange((1..7).toSet()) }) {
            Text(stringResource(R.string.every_day))
        }
    }
}

@Composable
private fun ToneOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(
            text = label,
            modifier = Modifier.padding(start = 6.dp),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun AlarmTimeCard(
    hour: Int,
    minute: Int,
    is24: Boolean,
    caption: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = TimeUtils.formatTime(hour, minute, is24),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
            )
        }
    }
}


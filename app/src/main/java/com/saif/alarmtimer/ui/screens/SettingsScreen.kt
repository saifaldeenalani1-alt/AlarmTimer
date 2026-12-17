package com.saif.alarmtimer.ui.screens

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saif.alarmtimer.BuildConfig
import com.saif.alarmtimer.R
import com.saif.alarmtimer.alarm.AlarmScheduler
import com.saif.alarmtimer.alarm.BedtimeScheduler
import com.saif.alarmtimer.clock.FloatingClockService
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.data.BedtimeSettings
import com.saif.alarmtimer.data.ClockStyle
import com.saif.alarmtimer.data.ThemeMode
import com.saif.alarmtimer.timer.TimerService
import com.saif.alarmtimer.ui.components.FloatingClockCustomizeDialog
import com.saif.alarmtimer.ui.components.OverlayCustomizeDialog
import com.saif.alarmtimer.ui.theme.LocalThemeVisualSpec
import com.saif.alarmtimer.ui.theme.appCardBorder
import com.saif.alarmtimer.util.TimeUtils
import com.saif.alarmtimer.ui.components.UpdateAvailableDialog
import com.saif.alarmtimer.util.AppUpdateInfo
import com.saif.alarmtimer.util.AppUpdater
import com.saif.alarmtimer.util.UpdateCheckResult
import com.saif.alarmtimer.widget.DaysWidgetProvider
import com.saif.alarmtimer.widget.WidgetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    repository: AppRepository,
    data: AppData,
    snackbar: (String) -> Unit,
    onOpenWidgetStudio: (WidgetType) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheduler = remember { AlarmScheduler(context) }

    var exactAllowed by remember { mutableStateOf(scheduler.canScheduleExact()) }
    var notificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    var overlayAllowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var fullScreenAllowed by remember { mutableStateOf(canUseFullScreenIntent(context)) }
    var showCustomize by remember { mutableStateOf(false) }
    var showFloatingClockCustomizeDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var bedtimeDialog by remember { mutableStateOf<String?>(null) }
    var dndAccess by remember {
        mutableStateOf(context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true)
    }
    var pendingImportText by remember { mutableStateOf<String?>(null) }
    var autoUpdateEnabled by remember { mutableStateOf(AppUpdater.isAutoCheckEnabled(context)) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    var manualUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showUpdateSourceDialog by remember { mutableStateOf(false) }
    var updateSourceText by remember { mutableStateOf(AppUpdater.getUpdateSource(context)) }

    fun updateBedtime(transform: (BedtimeSettings) -> BedtimeSettings) {
        scope.launch {
            repository.updateSettings { settings ->
                settings.copy(bedtime = transform(settings.bedtime))
            }
            val updated = repository.current().settings.bedtime
            withContext(Dispatchers.IO) { BedtimeScheduler(context).reschedule(updated) }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowExact = scheduler.canScheduleExact()
                if (!exactAllowed && nowExact) {
                    scope.launch(Dispatchers.IO) {
                        scheduler.rescheduleAll(repository.current().alarms)
                    }
                }
                exactAllowed = nowExact
                notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
                overlayAllowed = Settings.canDrawOverlays(context)
                fullScreenAllowed = canUseFullScreenIntent(context)
                dndAccess = context.getSystemService(NotificationManager::class.java)
                    ?.isNotificationPolicyAccessGranted == true
                scope.launch {
                    BedtimeScheduler(context).reschedule(repository.current().settings.bedtime)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = repository.exportJson()
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("no stream")
                    }.isSuccess
                }
                snackbar(
                    context.getString(
                        if (ok) R.string.backup_exported else R.string.backup_failed
                    )
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                            val raw = it.readText()
                            if (raw.length <= 2_000_000) raw else null
                        }
                    }.getOrNull()
                }
                if (text != null) {
                    pendingImportText = text
                } else {
                    snackbar(context.getString(R.string.backup_failed))
                }
            }
        }
    }
    fun setLanguage(tag: String) {
        scope.launch {
            repository.updateSettings { it.copy(languageTag = tag) }
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.tab_settings),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            SettingsCard(stringResource(R.string.widget_studio_title)) {
                Text(
                    text = stringResource(R.string.widget_studio_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { onOpenWidgetStudio(WidgetType.CLOCK) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.widget_studio_title), fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            SettingsCard(stringResource(R.string.home_section)) {
                Text(
                    text = stringResource(R.string.clock_style),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ClockStyle.entries.forEachIndexed { index, style ->
                        SegmentedButton(
                            selected = data.settings.clock.style == style,
                            onClick = {
                                scope.launch {
                                    repository.updateSettings {
                                        it.copy(clock = it.clock.copy(style = style))
                                    }
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ClockStyle.entries.size
                            )
                        ) {
                            Text(
                                stringResource(
                                    when (style) {
                                        ClockStyle.DIGITAL -> R.string.clock_digital
                                        ClockStyle.ANALOG -> R.string.clock_analog
                                    }
                                )
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.use_24_hour),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Switch(
                        checked = data.settings.clock.is24Hour,
                        onCheckedChange = { value ->
                            scope.launch {
                                repository.updateSettings {
                                    it.copy(clock = it.clock.copy(is24Hour = value))
                                }
                            }
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.show_seconds),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Switch(
                        checked = data.settings.clock.showSeconds,
                        onCheckedChange = { value ->
                            scope.launch {
                                repository.updateSettings {
                                    it.copy(clock = it.clock.copy(showSeconds = value))
                                }
                            }
                        }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val nextValue = !data.settings.floatingClock.enabled
                            if (nextValue && !Settings.canDrawOverlays(context)) {
                                snackbar(context.getString(R.string.overlay_permission_needed))
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        "package:${context.packageName}".toUri()
                                    )
                                )
                            } else {
                                scope.launch {
                                    repository.updateSettings {
                                        it.copy(floatingClock = it.floatingClock.copy(enabled = nextValue))
                                    }
                                    FloatingClockService.toggle(context, nextValue)
                                }
                            }
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.floating_clock),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.floating_clock_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = data.settings.floatingClock.enabled,
                        onCheckedChange = { value ->
                            if (value && !Settings.canDrawOverlays(context)) {
                                snackbar(context.getString(R.string.overlay_permission_needed))
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        "package:${context.packageName}".toUri()
                                    )
                                )
                            } else {
                                scope.launch {
                                    repository.updateSettings {
                                        it.copy(floatingClock = it.floatingClock.copy(enabled = value))
                                    }
                                    FloatingClockService.toggle(context, value)
                                }
                            }
                        }
                    )
                }
                ActionRow(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.floating_clock_customize),
                    onClick = { showFloatingClockCustomizeDialog = true }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.auto_counters),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.auto_counters_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = data.settings.autoCounters,
                        onCheckedChange = { value ->
                            scope.launch {
                                repository.updateSettings { it.copy(autoCounters = value) }
                                DaysWidgetProvider.updateAll(context)
                            }
                        }
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    stringResource(R.string.weekend_days),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.weekend_days_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        1 to R.string.day_mon_short,
                        2 to R.string.day_tue_short,
                        3 to R.string.day_wed_short,
                        4 to R.string.day_thu_short,
                        5 to R.string.day_fri_short,
                        6 to R.string.day_sat_short,
                        7 to R.string.day_sun_short
                    ).forEach { (day, labelRes) ->
                        val selected = day in data.settings.weekendDays
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (!selected || data.settings.weekendDays.size > 1) {
                                    scope.launch {
                                        repository.updateSettings { settings ->
                                            val days = settings.weekendDays.toSet()
                                            settings.copy(
                                                weekendDays = (if (day in days) days - day else days + day).toList()
                                            )
                                        }
                                    }
                                }
                            },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
            }
        }

        item {
            val bedtime = data.settings.bedtime
            SettingsCard(stringResource(R.string.bedtime_section)) {
                SettingsToggleRow(
                    title = stringResource(R.string.bedtime_enabled),
                    description = stringResource(R.string.bedtime_enabled_desc),
                    checked = bedtime.enabled,
                    onCheckedChange = { enabled -> updateBedtime { it.copy(enabled = enabled) } }
                )
                SettingsToggleRow(
                    title = stringResource(R.string.bedtime_dnd),
                    description = stringResource(R.string.bedtime_dnd_desc),
                    checked = bedtime.dndEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !dndAccess) {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                            }
                        } else {
                            updateBedtime { it.copy(dndEnabled = enabled) }
                        }
                    }
                )
                Text(
                    stringResource(if (dndAccess) R.string.dnd_access_granted else R.string.dnd_access_denied),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (dndAccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                if (!dndAccess) {
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                            }
                        }
                    ) { Text(stringResource(R.string.action_grant)) }
                }
                TimeSettingRow(
                    title = stringResource(R.string.bedtime_start),
                    time = TimeUtils.formatTime(bedtime.startHour, bedtime.startMinute, DateFormat.is24HourFormat(context)),
                    onClick = { bedtimeDialog = "start" }
                )
                TimeSettingRow(
                    title = stringResource(R.string.bedtime_end),
                    time = TimeUtils.formatTime(bedtime.endHour, bedtime.endMinute, DateFormat.is24HourFormat(context)),
                    onClick = { bedtimeDialog = "end" }
                )
            }
        }

        item {
            SettingsCard(stringResource(R.string.settings_appearance)) {
                Text(
                    text = stringResource(R.string.theme),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = data.settings.themeMode == mode,
                            onClick = {
                                scope.launch {
                                    repository.updateSettings { it.copy(themeMode = mode) }
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ThemeMode.entries.size
                            )
                        ) {
                            Text(
                                stringResource(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> R.string.theme_system
                                        ThemeMode.LIGHT -> R.string.theme_light
                                        ThemeMode.DARK -> R.string.theme_dark
                                    }
                                )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.language),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = data.settings.languageTag == "ar",
                        onClick = { setLanguage("ar") },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text(stringResource(R.string.arabic))
                    }
                    SegmentedButton(
                        selected = data.settings.languageTag == "en",
                        onClick = { setLanguage("en") },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text(stringResource(R.string.english))
                    }
                }
            }
        }

        item {
            SettingsCard(stringResource(R.string.floating_timer)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.enable_floating_timer),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(
                                if (overlayAllowed) R.string.overlay_granted
                                else R.string.overlay_denied
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (overlayAllowed) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                    Switch(
                        checked = data.settings.overlay.enabled,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                repository.updateSettings {
                                    it.copy(overlay = it.overlay.copy(enabled = enabled))
                                }
                            }
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                                .setData("package:${context.packageName}".toUri())
                            runCatching { context.startActivity(intent) }
                        }
                    ) {
                        Text(stringResource(R.string.action_grant))
                    }
                    TextButton(onClick = { showCustomize = true }) {
                        Text(stringResource(R.string.customize))
                    }
                }
            }
        }

        item {
            SettingsCard(stringResource(R.string.alarms_section)) {
                PermissionRow(
                    icon = Icons.Rounded.Schedule,
                    title = stringResource(R.string.exact_alarm_title),
                    granted = exactAllowed,
                    grantedText = stringResource(R.string.exact_alarm_granted),
                    deniedText = stringResource(R.string.exact_alarm_denied),
                    actionLabel = stringResource(R.string.action_grant),
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                .setData("package:${context.packageName}".toUri())
                            runCatching { context.startActivity(intent) }
                        }
                    }
                )
                PermissionRow(
                    icon = Icons.Rounded.Notifications,
                    title = stringResource(R.string.notifications),
                    granted = notificationsEnabled,
                    grantedText = stringResource(R.string.notifications_enabled),
                    deniedText = stringResource(R.string.notifications_denied),
                    actionLabel = stringResource(R.string.action_grant),
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
                PermissionRow(
                    icon = Icons.Rounded.Fullscreen,
                    title = stringResource(R.string.full_screen_intent_title),
                    granted = fullScreenAllowed,
                    grantedText = stringResource(R.string.full_screen_intent_granted),
                    deniedText = stringResource(R.string.full_screen_intent_denied),
                    actionLabel = stringResource(R.string.action_grant),
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                                .setData("package:${context.packageName}".toUri())
                            runCatching { context.startActivity(intent) }
                        }
                    }
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                ActionRow(
                    icon = Icons.Rounded.Refresh,
                    title = stringResource(R.string.reschedule_alarms),
                    onClick = {
                        scope.launch {
                            val alarms = repository.current().alarms
                            withContext(Dispatchers.IO) { scheduler.rescheduleAll(alarms) }
                            snackbar(context.getString(R.string.rescheduled))
                        }
                    }
                )
            }
        }

        item {
            SettingsCard(stringResource(R.string.data_section)) {
                ActionRow(
                    icon = Icons.Rounded.FileUpload,
                    title = stringResource(R.string.export_backup),
                    onClick = {
                        exportLauncher.launch("alarm-timer-backup-${LocalDate.now()}.json")
                    }
                )
                ActionRow(
                    icon = Icons.Rounded.FileDownload,
                    title = stringResource(R.string.import_backup),
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) }
                )
                ActionRow(
                    icon = Icons.Rounded.RestartAlt,
                    title = stringResource(R.string.reset_defaults),
                    onClick = { showResetConfirm = true }
                )
            }
        }

        item {
            SettingsCard("تحديثات التطبيق") {
                SettingsToggleRow(
                    title = "التحقق التلقائي من التحديثات",
                    description = "فحص وجود إصدار جديد تلقائياً كل 24 ساعة مع إرسال إشعار عند توفره",
                    checked = autoUpdateEnabled,
                    onCheckedChange = { enabled ->
                        autoUpdateEnabled = enabled
                        AppUpdater.setAutoCheckEnabled(context, enabled)
                    }
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "التحقق اليدوي من التحديثات",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = updateStatusMessage ?: "الإصدار الحالي: ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        enabled = !checkingUpdate,
                        onClick = {
                            checkingUpdate = true
                            updateStatusMessage = "جاري التحقق..."
                            scope.launch {
                                val res = AppUpdater.checkForUpdate(context, manual = true)
                                checkingUpdate = false
                                when (res) {
                                    is UpdateCheckResult.UpdateAvailable -> {
                                        updateStatusMessage = "يتوفر إصدار جديد: ${res.info.versionName}"
                                        manualUpdateInfo = res.info
                                    }
                                    is UpdateCheckResult.UpToDate -> {
                                        updateStatusMessage = "أنت تستخدم أحدث إصدار (${BuildConfig.VERSION_NAME})"
                                        snackbar("أنت تستخدم أحدث إصدار بالفعل")
                                    }
                                    UpdateCheckResult.NotConfigured -> {
                                        updateStatusMessage = "لم يتم تعيين مصدر التحديثات بعد"
                                        showUpdateSourceDialog = true
                                    }
                                    is UpdateCheckResult.Error -> {
                                        updateStatusMessage = "تعذر التحقق: ${res.message}"
                                        snackbar("تعذر التحقق من التحديثات")
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (checkingUpdate) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("تحقق الآن", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            updateSourceText = AppUpdater.getUpdateSource(context)
                            showUpdateSourceDialog = true
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "مصدر التحديثات: ${AppUpdater.getUpdateSource(context).ifBlank { "غير محدد" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "تعديل",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            SettingsCard(stringResource(R.string.about)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Backup,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.app_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(R.string.copyright_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    bedtimeDialog?.let { which ->
        val isStart = which == "start"
        val bedtime = data.settings.bedtime
        BedtimeTimePickerDialog(
            title = stringResource(if (isStart) R.string.bedtime_start else R.string.bedtime_end),
            initialHour = if (isStart) bedtime.startHour else bedtime.endHour,
            initialMinute = if (isStart) bedtime.startMinute else bedtime.endMinute,
            is24Hour = DateFormat.is24HourFormat(context),
            onDismiss = { bedtimeDialog = null },
            onConfirm = { hour, minute ->
                val otherHour = if (isStart) bedtime.endHour else bedtime.startHour
                val otherMinute = if (isStart) bedtime.endMinute else bedtime.startMinute
                if (hour == otherHour && minute == otherMinute) {
                    snackbar(context.getString(R.string.bedtime_equal_times))
                } else {
                    updateBedtime {
                        if (isStart) it.copy(startHour = hour, startMinute = minute)
                        else it.copy(endHour = hour, endMinute = minute)
                    }
                }
                bedtimeDialog = null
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

    if (showFloatingClockCustomizeDialog) {
        FloatingClockCustomizeDialog(
            initial = data.settings.floatingClock,
            onDismiss = { showFloatingClockCustomizeDialog = false },
            onSave = { updated ->
                scope.launch {
                    repository.updateSettings { it.copy(floatingClock = updated) }
                }
                showFloatingClockCustomizeDialog = false
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.reset_defaults)) },
            text = { Text(stringResource(R.string.reset_defaults_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            repository.resetSettings()
                            snackbar(context.getString(R.string.reset_done))
                        }
                        showResetConfirm = false
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingImportText?.let { backupText ->
        AlertDialog(
            onDismissRequest = { pendingImportText = null },
            title = { Text(stringResource(R.string.import_backup)) },
            text = { Text(stringResource(R.string.import_backup_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImportText = null
                        scope.launch {
                            val previousAlarms = repository.current().alarms
                            val imported = repository.importJson(backupText)
                            if (imported) {
                                val importedData = repository.current()
                                withContext(Dispatchers.IO) {
                                    scheduler.cancelAll(previousAlarms)
                                    scheduler.rescheduleAll(importedData.alarms)
                                    BedtimeScheduler(context).reschedule(importedData.settings.bedtime)
                                }
                                AppCompatDelegate.setApplicationLocales(
                                    LocaleListCompat.forLanguageTags(importedData.settings.languageTag)
                                )
                                DaysWidgetProvider.updateAll(context)
                                snackbar(context.getString(R.string.backup_imported))
                            } else {
                                snackbar(context.getString(R.string.backup_failed))
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportText = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    manualUpdateInfo?.let { info ->
        UpdateAvailableDialog(
            info = info,
            showSkipOption = false,
            onDismiss = { manualUpdateInfo = null }
        )
    }

    if (showUpdateSourceDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateSourceDialog = false },
            title = { Text("مصدر تحديثات التطبيق", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "أدخل مستودع GitHub بصيغة owner/repo (مثال: saif/AlarmTimer) أو رابط ملف update.json المباشر:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = updateSourceText,
                        onValueChange = { updateSourceText = it },
                        label = { Text("owner/repo أو رابط JSON") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppUpdater.setCustomUpdateSource(context, updateSourceText)
                        updateStatusMessage = null
                        showUpdateSourceDialog = false
                        snackbar("تم حفظ مصدر التحديثات")
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateSourceDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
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
private fun TimeSettingRow(title: String, time: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Text(time, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun BedtimeTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val state = rememberTimePickerState(initialHour, initialMinute, is24Hour)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) {
                Text(stringResource(R.string.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        border = appCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

private fun canUseFullScreenIntent(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
    val manager = context.getSystemService(NotificationManager::class.java) ?: return false
    return manager.canUseFullScreenIntent()
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    granted: Boolean,
    grantedText: String,
    deniedText: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = if (granted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(14.dp)
                )
                Text(
                    text = if (granted) grantedText else deniedText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!granted) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

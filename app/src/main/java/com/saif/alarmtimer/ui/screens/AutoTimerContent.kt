package com.saif.alarmtimer.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.data.AutoTimerRule
import com.saif.alarmtimer.data.AutoTimerSettings
import com.saif.alarmtimer.timer.AutoTimerLog
import com.saif.alarmtimer.timer.NotificationTriggerService
import com.saif.alarmtimer.timer.TimerService
import com.saif.alarmtimer.ui.components.AutoTimerRuleDialog
import com.saif.alarmtimer.ui.theme.LocalThemeVisualSpec
import com.saif.alarmtimer.ui.theme.appCardBorder
import com.saif.alarmtimer.util.DevicePermissionHelper
import kotlinx.coroutines.launch

@Composable
fun AutoTimerContent(
    repository: AppRepository,
    data: AppData,
    snackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val autoTimer = data.settings.autoTimer

    var showAutoTimerRuleDialog by remember { mutableStateOf(false) }
    var editingAutoTimerRule by remember { mutableStateOf<AutoTimerRule?>(null) }
    var autoTimerLog by remember { mutableStateOf(AutoTimerLog.read(context)) }

    fun checkNotificationAccess(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }

    var notificationAccess by remember { mutableStateOf(checkNotificationAccess()) }
    val isListenerConnected by NotificationTriggerService.isConnected.collectAsStateWithLifecycle()
    val isXiaomi = remember { DevicePermissionHelper.isXiaomi() }
    val isOemDevice = remember {
        isXiaomi || DevicePermissionHelper.isHuawei() || DevicePermissionHelper.isOppo() || DevicePermissionHelper.isVivo()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationAccess = checkNotificationAccess()
                if (notificationAccess) {
                    NotificationTriggerService.ensureBound(context)
                }
                autoTimerLog = AutoTimerLog.read(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun updateAutoTimer(transform: (AutoTimerSettings) -> AutoTimerSettings) {
        scope.launch {
            repository.updateSettings { settings ->
                settings.copy(autoTimer = transform(settings.autoTimer))
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Main activation card
        Card(
            shape = MaterialTheme.shapes.large,
            border = appCardBorder(),
            elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.auto_timer_enabled),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.auto_timer_enabled_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoTimer.enabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !notificationAccess) {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            }
                            updateAutoTimer { it.copy(enabled = enabled) }
                        }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Notification Access Row
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.auto_timer_access_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(
                                if (notificationAccess) R.string.auto_timer_access_granted
                                else R.string.auto_timer_access_denied
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (notificationAccess) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error
                        )
                    }
                    if (!notificationAccess) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            }
                        ) {
                            Text(stringResource(R.string.action_grant))
                        }
                    }
                }

                // Connection status badge
                if (autoTimer.enabled && notificationAccess) {
                    Surface(
                        color = if (isListenerConnected) {
                            Color(0xFF2E7D32).copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isListenerConnected) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (isListenerConnected) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = stringResource(
                                    if (isListenerConnected) R.string.auto_timer_status_connected
                                    else R.string.auto_timer_status_disconnected
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (isListenerConnected) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            if (!isListenerConnected) {
                                TextButton(
                                    onClick = {
                                        NotificationTriggerService.ensureBound(context)
                                        autoTimerLog = AutoTimerLog.read(context)
                                    }
                                ) {
                                    Text(stringResource(R.string.auto_timer_rebind_btn))
                                }
                            }
                        }
                    }
                }

                // Xiaomi background permission card
                if (autoTimer.enabled && isXiaomi) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = stringResource(R.string.auto_timer_xiaomi_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = stringResource(R.string.auto_timer_xiaomi_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // Item 1: Autostart
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.auto_timer_xiaomi_autostart),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.auto_timer_xiaomi_autostart_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { DevicePermissionHelper.openAutostartSettings(context) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(stringResource(R.string.auto_timer_xiaomi_autostart_btn))
                                }
                            }

                            // Item 2: Popups in background
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.auto_timer_xiaomi_popups),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.auto_timer_xiaomi_popups_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { DevicePermissionHelper.openMiuiPermissionsEditor(context) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(stringResource(R.string.auto_timer_xiaomi_popups_btn))
                                }
                            }

                            // Item 3: Battery saver
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.auto_timer_xiaomi_battery),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                OutlinedButton(
                                    onClick = { DevicePermissionHelper.openBatteryOptimizationSettings(context) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(stringResource(R.string.auto_timer_xiaomi_battery_btn))
                                }
                            }
                        }
                    }
                } else if (autoTimer.enabled && isOemDevice) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.auto_timer_oem_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.auto_timer_oem_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { DevicePermissionHelper.openAutostartSettings(context) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(stringResource(R.string.auto_timer_oem_autostart_btn))
                            }
                        }
                    }
                }
            }
        }

        // Timing & behavior options card
        Card(
            shape = MaterialTheme.shapes.large,
            border = appCardBorder(),
            elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = stringResource(R.string.auto_timer_default_duration),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = autoTimer.defaultMinutes.toString(),
                        onValueChange = { raw ->
                            val mins = raw.filter(Char::isDigit).take(4).toIntOrNull()?.coerceIn(0, 1440) ?: 0
                            updateAutoTimer { it.copy(defaultMinutes = mins) }
                        },
                        label = { Text(stringResource(R.string.minutes)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = autoTimer.defaultSeconds.toString(),
                        onValueChange = { raw ->
                            val secs = raw.filter(Char::isDigit).take(2).toIntOrNull()?.coerceIn(0, 59) ?: 0
                            updateAutoTimer { it.copy(defaultSeconds = secs) }
                        },
                        label = { Text(stringResource(R.string.seconds)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Restart if running
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.auto_timer_restart_running),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.auto_timer_restart_running_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoTimer.restartIfRunning,
                        onCheckedChange = { restart -> updateAutoTimer { it.copy(restartIfRunning = restart) } }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Dynamic duration extraction
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.auto_timer_dynamic_duration),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.auto_timer_dynamic_duration_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoTimer.dynamicDuration,
                        onCheckedChange = { dynamic -> updateAutoTimer { it.copy(dynamicDuration = dynamic) } }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Default alert enabled
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.timer_alert_toggle_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.timer_alert_toggle_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoTimer.alertEnabled,
                        onCheckedChange = { alert -> updateAutoTimer { it.copy(alertEnabled = alert) } }
                    )
                }
            }
        }

        // Rules Card
        Card(
            shape = MaterialTheme.shapes.large,
            border = appCardBorder(),
            elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.auto_timer_rules),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = {
                            editingAutoTimerRule = null
                            showAutoTimerRuleDialog = true
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.auto_timer_add_rule))
                    }
                }

                if (autoTimer.rules.isEmpty()) {
                    Text(
                        text = stringResource(R.string.auto_timer_no_rules),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        autoTimer.rules.forEach { rule ->
                            val title = rule.name.ifBlank {
                                rule.packageName.ifBlank { stringResource(R.string.auto_timer_any_app) }
                            }
                            val subtitle = buildString {
                                if (rule.packageName.isNotBlank() && rule.name.isNotBlank()) {
                                    append(rule.packageName)
                                }
                                if (rule.keywords.isNotEmpty()) {
                                    if (isNotEmpty()) append(" • ")
                                    append(rule.keywords.joinToString(", "))
                                }
                                if (isNotEmpty()) append(" • ")
                                append(
                                    stringResource(
                                        R.string.auto_timer_duration_short,
                                        rule.durationMinutes,
                                        rule.durationSeconds
                                    )
                                )
                                append(" • ")
                                append(if (rule.alertEnabled) "🔔" else "🔕")
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .clickable {
                                        editingAutoTimerRule = rule
                                        showAutoTimerRuleDialog = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(rule.badgeColor).copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, Color(rule.badgeColor).copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = rule.badgeSymbol.ifBlank { "⚡" },
                                        color = Color(rule.badgeColor),
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { enabled ->
                                        updateAutoTimer { current ->
                                            current.copy(
                                                rules = current.rules.map {
                                                    if (it.id == rule.id) it.copy(enabled = enabled) else it
                                                }
                                            )
                                        }
                                    }
                                )
                                IconButton(
                                    onClick = {
                                        updateAutoTimer { current ->
                                            current.copy(rules = current.rules.filterNot { it.id == rule.id })
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Test & Tools Card
        Card(
            shape = MaterialTheme.shapes.large,
            border = appCardBorder(),
            elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        TimerService.start(context, com.saif.alarmtimer.data.TimerMode.COUNTDOWN, 10_000L, isAuto = true)
                        AutoTimerLog.add(context, "Manual test started (10s)")
                        autoTimerLog = AutoTimerLog.read(context)
                        snackbar(context.getString(R.string.auto_timer_test))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.auto_timer_test))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.auto_timer_log_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { autoTimerLog = AutoTimerLog.read(context) }) {
                        Text(stringResource(R.string.auto_timer_log_refresh))
                    }
                    TextButton(onClick = {
                        AutoTimerLog.clear(context)
                        autoTimerLog = emptyList()
                    }) {
                        Text(stringResource(R.string.action_delete))
                    }
                }

                if (autoTimerLog.isEmpty()) {
                    Text(
                        text = stringResource(R.string.auto_timer_log_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    autoTimerLog.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showAutoTimerRuleDialog) {
        AutoTimerRuleDialog(
            initial = editingAutoTimerRule,
            defaultMinutes = data.settings.autoTimer.defaultMinutes,
            defaultSeconds = data.settings.autoTimer.defaultSeconds,
            onDismiss = {
                showAutoTimerRuleDialog = false
                editingAutoTimerRule = null
            },
            onSave = { rule ->
                updateAutoTimer { current ->
                    val exists = current.rules.any { it.id == rule.id }
                    current.copy(
                        rules = if (exists) {
                            current.rules.map { if (it.id == rule.id) rule else it }
                        } else {
                            current.rules + rule
                        }
                    )
                }
                showAutoTimerRuleDialog = false
                editingAutoTimerRule = null
            }
        )
    }
}

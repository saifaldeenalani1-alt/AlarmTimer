package com.saif.alarmtimer.ui.components

import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import com.saif.alarmtimer.data.AutoTimerRule
import com.saif.alarmtimer.timer.AutoTimerMatcher

private data class InstalledAppItem(
    val label: String,
    val packageName: String
)

private val AUTO_BADGE_SYMBOLS = listOf(
    "⚡", "🔔", "⏱️", "🔥", "🎯",
    "⭐", "💬", "📱", "📩", "🎮",
    "🛒", "🚗", "🍔", "☕", "💊",
    "🕌", "📚", "💼", "❤️", "✅"
)

private val AUTO_BADGE_COLORS = listOf(
    0xFF00E5FFL, // Cyan
    0xFFFFB300L, // Amber
    0xFFFF5252L, // Coral Red
    0xFF00E676L, // Mint Green
    0xFFCE93D8L, // Lavender Purple
    0xFFFF4081L, // Pink
    0xFF448AFFL, // Sky Blue
    0xFFFF6D00L, // Deep Orange
    0xFFFFFFFFL  // White
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoTimerRuleDialog(
    initial: AutoTimerRule?,
    defaultMinutes: Int,
    defaultSeconds: Int,
    onDismiss: () -> Unit,
    onSave: (AutoTimerRule) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var packageName by remember { mutableStateOf(initial?.packageName.orEmpty()) }
    var keywordsText by remember {
        mutableStateOf(initial?.keywords?.joinToString(", ").orEmpty())
    }
    var minutesText by remember {
        mutableStateOf((initial?.durationMinutes ?: defaultMinutes).toString())
    }
    var secondsText by remember {
        mutableStateOf((initial?.durationSeconds ?: defaultSeconds).toString())
    }
    var alertEnabled by remember { mutableStateOf(initial?.alertEnabled ?: true) }
    var badgeSymbol by remember { mutableStateOf(initial?.badgeSymbol?.ifBlank { "⚡" } ?: "⚡") }
    var badgeColor by remember { mutableLongStateOf(initial?.badgeColor ?: 0xFF00E5FFL) }
    var showAppPicker by remember { mutableStateOf(false) }

    val parsedKeywords = remember(keywordsText) { AutoTimerMatcher.parseKeywords(keywordsText) }
    val mins = minutesText.toIntOrNull()?.coerceIn(0, 1440) ?: 0
    val secs = secondsText.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val isValid = (packageName.isNotBlank() || parsedKeywords.isNotEmpty()) && (mins > 0 || secs > 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.auto_timer_add_rule
                    else R.string.auto_timer_edit_rule
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.auto_timer_rule_name)) },
                    placeholder = { Text(stringResource(R.string.auto_timer_rule_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text(stringResource(R.string.auto_timer_target_app)) },
                    placeholder = { Text(stringResource(R.string.auto_timer_target_app_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { showAppPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.auto_timer_choose_app))
                }

                OutlinedTextField(
                    value = keywordsText,
                    onValueChange = { keywordsText = it },
                    label = { Text(stringResource(R.string.auto_timer_keywords)) },
                    placeholder = { Text(stringResource(R.string.auto_timer_keywords_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(R.string.auto_timer_rule_duration),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter(Char::isDigit).take(4) },
                        label = { Text(stringResource(R.string.minutes)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = secondsText,
                        onValueChange = { secondsText = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.seconds)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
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
                    Switch(
                        checked = alertEnabled,
                        onCheckedChange = { alertEnabled = it }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Badge symbol & color customization
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "رمز ولون المؤقت العائم",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    // Live mini preview of floating pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF101014),
                        border = BorderStroke(1.5.dp, Color(badgeColor))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = badgeSymbol,
                                color = Color(badgeColor),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = String.format("%02d:%02d", mins.coerceAtMost(99), secs),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Symbol grid
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AUTO_BADGE_SYMBOLS.forEach { sym ->
                        val selected = sym == badgeSymbol
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) Color(badgeColor).copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color(badgeColor) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { badgeSymbol = sym },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = sym,
                                fontSize = 17.sp,
                                color = Color(badgeColor)
                            )
                        }
                    }
                }

                // Color swatches
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AUTO_BADGE_COLORS.forEach { col ->
                        val selected = col == badgeColor
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable { badgeColor = col }
                        )
                    }
                }

                if (!isValid) {
                    Text(
                        text = stringResource(R.string.auto_timer_rule_validation),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val base = initial ?: AutoTimerRule()
                    onSave(
                        base.copy(
                            name = name.trim(),
                            packageName = packageName.trim(),
                            keywords = parsedKeywords,
                            durationMinutes = mins,
                            durationSeconds = secs,
                            alertEnabled = alertEnabled,
                            badgeSymbol = badgeSymbol,
                            badgeColor = badgeColor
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

    if (showAppPicker) {
        AppPickerDialog(
            onDismiss = { showAppPicker = false },
            onSelect = { selectedPkg ->
                packageName = selectedPkg
                showAppPicker = false
            }
        )
    }
}

@Composable
private fun AppPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val apps = remember(context) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val selfPkg = context.packageName
        pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == selfPkg) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                InstalledAppItem(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps
        else apps.filter {
            it.label.contains(q, ignoreCase = true) ||
                it.packageName.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.auto_timer_choose_app)) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.auto_timer_search_app)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect("") }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.auto_timer_any_app),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        HorizontalDivider()
                    }
                    items(filtered, key = { it.packageName }) { app ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(app.packageName) }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

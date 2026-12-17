package com.saif.alarmtimer.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.OverlaySettings
import com.saif.alarmtimer.util.DevicePermissionHelper
import kotlin.math.roundToInt

private data class OverlayColorOption(val value: Long, val color: Color)

private val fontColors = listOf(
    OverlayColorOption(0xFFFFFFFF, Color.White),
    OverlayColorOption(0xFF111111, Color(0xFF111111)),
    OverlayColorOption(0xFFFFD54F, Color(0xFFFFD54F)),
    OverlayColorOption(0xFF80DEEA, Color(0xFF80DEEA)),
    OverlayColorOption(0xFFFF8A80, Color(0xFFFF8A80)),
    OverlayColorOption(0xFFB9F6CA, Color(0xFFB9F6CA))
)

private val backgroundColors = listOf(
    OverlayColorOption(0xFF101014, Color(0xFF101014)),
    OverlayColorOption(0xFF000000, Color.Black),
    OverlayColorOption(0xFFFFFFFF, Color.White),
    OverlayColorOption(0xFF2B2350, Color(0xFF2B2350)),
    OverlayColorOption(0xFF00514F, Color(0xFF00514F)),
    OverlayColorOption(0xFF4A1F1F, Color(0xFF4A1F1F))
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverlayCustomizeDialog(
    initial: OverlaySettings,
    onDismiss: () -> Unit,
    onSave: (OverlaySettings) -> Unit
) {
    var fontSize by remember { mutableFloatStateOf(initial.fontSizeSp) }
    var fontColor by remember { mutableLongStateOf(initial.fontColor) }
    var backgroundColor by remember { mutableLongStateOf(initial.backgroundColor) }
    var alpha by remember { mutableFloatStateOf(initial.backgroundAlpha) }
    var showOnLockScreen by remember { mutableStateOf(initial.showOnLockScreen) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.customize)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(backgroundColor).copy(alpha = alpha))
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "05:00",
                            color = Color(fontColor),
                            fontSize = fontSize.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                SectionLabel(stringResource(R.string.font_size))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        16f to R.string.size_small,
                        22f to R.string.size_medium,
                        28f to R.string.size_large,
                        36f to R.string.size_xlarge
                    ).forEach { (size, label) ->
                        FilterChip(
                            selected = fontSize == size,
                            onClick = { fontSize = size },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }

                SectionLabel(stringResource(R.string.font_color))
                ColorRow(fontColors, fontColor) { fontColor = it }

                SectionLabel(stringResource(R.string.background_color))
                ColorRow(backgroundColors, backgroundColor) { backgroundColor = it }

                SectionLabel("${stringResource(R.string.transparency)} ${(alpha * 100).roundToInt()}%")
                Slider(
                    value = alpha,
                    onValueChange = { alpha = it },
                    valueRange = 0.15f..1f
                )

                SectionLabel(stringResource(R.string.overlay_show_on_lock_screen))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showOnLockScreen = !showOnLockScreen }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.overlay_show_on_lock_screen),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = stringResource(R.string.overlay_show_on_lock_screen_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showOnLockScreen,
                        onCheckedChange = { showOnLockScreen = it }
                    )
                }

                if (DevicePermissionHelper.isXiaomi()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.overlay_xiaomi_lock_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }

                Spacer(Modifier.height(8.dp))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        initial.copy(
                            showOnLockScreen = showOnLockScreen,
                            fontSizeSp = fontSize,
                            fontColor = fontColor,
                            backgroundColor = backgroundColor,
                            backgroundAlpha = alpha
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
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
    )
}

@Composable
private fun ColorRow(
    options: List<OverlayColorOption>,
    selected: Long,
    onSelect: (Long) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { option ->
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(option.color, CircleShape)
                    .border(
                        width = if (option.value == selected) 3.dp else 1.dp,
                        color = if (option.value == selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        },
                        shape = CircleShape
                    )
                    .clickable { onSelect(option.value) },
                contentAlignment = Alignment.Center
            ) {
                if (option.value == selected) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (option.value == 0xFFFFFFFF || option.value == 0xFFFFD54F ||
                            option.value == 0xFF80DEEA || option.value == 0xFFB9F6CA
                        ) {
                            Color.Black
                        } else {
                            Color.White
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

package com.saif.alarmtimer.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.saif.alarmtimer.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioTrimmerDialog(
    toneUri: String?,
    initialStartSeconds: Int,
    initialEndSeconds: Int,
    onDismiss: () -> Unit,
    onSave: (startSeconds: Int, endSeconds: Int) -> Unit
) {
    val context = LocalContext.current
    val effectiveUri: Uri = remember(toneUri) {
        toneUri?.toUri() ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    }

    val toneTitle = remember(toneUri) {
        if (com.saif.alarmtimer.data.AppRepository.isSalawatToneUri(toneUri)) {
            "الصلاة على النبي ﷺ (نغمة مضمّنة)"
        } else {
            runCatching {
                RingtoneManager.getRingtone(context, effectiveUri)?.getTitle(context)
            }.getOrNull() ?: context.getString(R.string.alarm_sound)
        }
    }

    var totalDurationSeconds by remember { mutableIntStateOf(60) }
    var startSec by remember { mutableFloatStateOf(initialStartSeconds.toFloat()) }
    var endSec by remember { mutableFloatStateOf(if (initialEndSeconds > 0) initialEndSeconds.toFloat() else 60f) }

    LaunchedEffect(effectiveUri) {
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            val durMs = runCatching {
                if (com.saif.alarmtimer.data.AppRepository.isSalawatToneUri(toneUri)) {
                    context.resources.openRawResourceFd(R.raw.salawat_tone).use { afd ->
                        retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    }
                } else {
                    retriever.setDataSource(context, effectiveUri)
                }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            }.getOrNull()
            runCatching { retriever.release() }
            val totalSec = ((durMs ?: 60_000L) / 1000).toInt().coerceIn(5, 3600)
            totalDurationSeconds = totalSec
            if (endSec > totalSec || endSec <= startSec) {
                endSec = totalSec.toFloat()
            }
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    val player = remember { MediaPlayer() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
    }

    fun startPlayback() {
        runCatching {
            player.reset()
            if (com.saif.alarmtimer.data.AppRepository.isSalawatToneUri(toneUri)) {
                context.resources.openRawResourceFd(R.raw.salawat_tone).use { afd ->
                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
            } else {
                player.setDataSource(context, effectiveUri)
            }
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            player.prepare()
            player.seekTo((startSec * 1000).toInt())
            player.start()
            isPlaying = true
        }.onFailure {
            isPlaying = false
        }
    }

    fun stopPlayback() {
        runCatching {
            if (player.isPlaying) player.pause()
        }
        isPlaying = false
    }

    LaunchedEffect(isPlaying, startSec, endSec) {
        if (isPlaying) {
            while (isActive && isPlaying) {
                val currentSec = player.currentPosition / 1000f
                if (currentSec >= endSec || currentSec < (startSec - 1f)) {
                    runCatching { player.seekTo((startSec * 1000).toInt()) }
                }
                delay(150)
            }
        }
    }

    val segmentDuration = (endSec - startSec).roundToInt().coerceAtLeast(1)

    AlertDialog(
        onDismissRequest = {
            stopPlayback()
            onDismiss()
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.ContentCut,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.trim_tone_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = toneTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.trim_duration, segmentDuration),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Time readout row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = stringResource(R.string.trim_start_time, formatSeconds(startSec.roundToInt())),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.trim_end_time, formatSeconds(endSec.roundToInt())),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Range slider
                RangeSlider(
                    value = startSec.coerceIn(0f, totalDurationSeconds.toFloat() - 1f)..endSec.coerceIn(1f, totalDurationSeconds.toFloat()),
                    onValueChange = { range ->
                        if (range.endInclusive - range.start >= 2f) {
                            startSec = range.start.roundToInt().toFloat()
                            endSec = range.endInclusive.roundToInt().toFloat()
                            if (isPlaying) {
                                runCatching { player.seekTo((startSec * 1000).toInt()) }
                            }
                        }
                    },
                    valueRange = 0f..totalDurationSeconds.toFloat().coerceAtLeast(10f),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick presets
                Text(
                    text = stringResource(R.string.presets),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = startSec == 0f && endSec == 15f.coerceAtMost(totalDurationSeconds.toFloat()),
                        onClick = {
                            startSec = 0f
                            endSec = 15f.coerceAtMost(totalDurationSeconds.toFloat())
                            if (isPlaying) runCatching { player.seekTo(0) }
                        },
                        label = { Text(stringResource(R.string.trim_first_15s)) }
                    )
                    FilterChip(
                        selected = startSec == 0f && endSec == 30f.coerceAtMost(totalDurationSeconds.toFloat()),
                        onClick = {
                            startSec = 0f
                            endSec = 30f.coerceAtMost(totalDurationSeconds.toFloat())
                            if (isPlaying) runCatching { player.seekTo(0) }
                        },
                        label = { Text(stringResource(R.string.trim_first_30s)) }
                    )
                    FilterChip(
                        selected = startSec == 0f && endSec == 60f.coerceAtMost(totalDurationSeconds.toFloat()),
                        onClick = {
                            startSec = 0f
                            endSec = 60f.coerceAtMost(totalDurationSeconds.toFloat())
                            if (isPlaying) runCatching { player.seekTo(0) }
                        },
                        label = { Text(stringResource(R.string.trim_first_60s)) }
                    )
                    FilterChip(
                        selected = startSec == 0f && endSec >= totalDurationSeconds.toFloat(),
                        onClick = {
                            startSec = 0f
                            endSec = totalDurationSeconds.toFloat()
                            if (isPlaying) runCatching { player.seekTo(0) }
                        },
                        label = { Text(stringResource(R.string.trim_reset_full)) }
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Play Preview button
                Button(
                    onClick = {
                        if (isPlaying) stopPlayback() else startPlayback()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (isPlaying) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(if (isPlaying) R.string.trim_preview_pause else R.string.trim_preview_play),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    stopPlayback()
                    val finalStart = startSec.roundToInt()
                    val finalEnd = if (endSec.roundToInt() >= totalDurationSeconds) 0 else endSec.roundToInt()
                    onSave(finalStart, finalEnd)
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    stopPlayback()
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private fun formatSeconds(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "%02d:%02d".format(m, s)
}

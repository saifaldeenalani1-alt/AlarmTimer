package com.saif.alarmtimer.ui.screens

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.util.TimeUtils
import com.saif.alarmtimer.widget.AnalogStyle
import com.saif.alarmtimer.widget.CalendarWidgetProvider
import com.saif.alarmtimer.widget.ClockWidgetProvider
import com.saif.alarmtimer.widget.ClockWidgetType
import com.saif.alarmtimer.widget.DaysWidgetProvider
import com.saif.alarmtimer.widget.DigitalFont
import com.saif.alarmtimer.widget.TimerWidgetProvider
import com.saif.alarmtimer.widget.WidgetBitmapUtils
import com.saif.alarmtimer.widget.WidgetConfig
import com.saif.alarmtimer.widget.WidgetConfigStore
import com.saif.alarmtimer.widget.WidgetPinnedReceiver
import com.saif.alarmtimer.widget.WidgetType
import java.text.DateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import kotlin.math.absoluteValue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetStudioScreen(
    data: AppData,
    initialType: WidgetType = WidgetType.CLOCK,
    targetWidgetId: Int? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedType by remember { mutableStateOf(initialType) }

    // Load initial config for selected type
    var currentConfig by remember(selectedType) {
        val loaded = if (targetWidgetId != null && targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            WidgetConfigStore.load(context, targetWidgetId, selectedType)
        } else {
            WidgetConfigStore.loadTemplate(context, selectedType)
        }
        mutableStateOf(loaded.copy(type = selectedType))
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_close)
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

        // Widget Type Tabs
        TabRow(
            selectedTabIndex = selectedType.ordinal,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedType.ordinal]),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        ) {
            WidgetType.entries.forEach { type ->
                val icon = when (type) {
                    WidgetType.CLOCK -> Icons.Rounded.Schedule
                    WidgetType.CALENDAR -> Icons.Rounded.CalendarMonth
                    WidgetType.COUNTER -> Icons.Rounded.HourglassEmpty
                    WidgetType.TIMER -> Icons.Rounded.Timer
                }
                val label = when (type) {
                    WidgetType.CLOCK -> stringResource(R.string.widget_type_clock)
                    WidgetType.CALENDAR -> stringResource(R.string.widget_type_calendar)
                    WidgetType.COUNTER -> stringResource(R.string.widget_type_counter)
                    WidgetType.TIMER -> stringResource(R.string.widget_type_timer)
                }
                Tab(
                    selected = selectedType == type,
                    onClick = {
                        selectedType = type
                        currentConfig = WidgetConfigStore.loadTemplate(context, type).copy(type = type)
                    },
                    icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    text = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
            }
        }

        // Scrollable Body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Interactive Preview Box with vibrant realistic simulated wallpaper
            WidgetLivePreviewCard(
                config = currentConfig,
                data = data
            )

            // Type-Specific Settings
            when (selectedType) {
                WidgetType.CLOCK -> ClockSettingsSection(
                    config = currentConfig,
                    onChange = { currentConfig = it }
                )
                WidgetType.CALENDAR -> CalendarSettingsSection()
                WidgetType.COUNTER -> CounterSettingsSection(
                    config = currentConfig,
                    data = data,
                    onChange = { currentConfig = it }
                )
                WidgetType.TIMER -> TimerSettingsSection()
            }

            // Shared Appearance Settings (Adapts dynamically to clock type)
            AppearanceSettingsSection(
                config = currentConfig,
                onChange = { currentConfig = it }
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Bottom Pin Button Bar
        Surface(
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        pinWidgetToHomeScreen(
                            context = context,
                            config = currentConfig,
                            targetWidgetId = targetWidgetId
                        )
                        if (targetWidgetId != null && targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            Toast.makeText(context, R.string.widget_pin_success, Toast.LENGTH_SHORT).show()
                            onBack()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (targetWidgetId != null && targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            stringResource(R.string.action_save)
                        } else {
                            stringResource(R.string.widget_pin_button)
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetLivePreviewCard(
    config: WidgetConfig,
    data: AppData
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.widget_preview),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = "الحواف: ${config.cornerRadiusDp}dp · الشفافية: ${(config.backgroundAlpha * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Simulated Desktop Container with vibrant high-contrast wallpaper
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF0F172A),
                                Color(0xFF1E1B4B),
                                Color(0xFF4C1D95),
                                Color(0xFFBE185D),
                                Color(0xFF0284C7)
                            )
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                // Centered Widget Body with exact user transparency, color, and corner radius
                val widgetBgColor = Color(config.backgroundColor).copy(alpha = config.backgroundAlpha)
                val shape = RoundedCornerShape(config.cornerRadiusDp.dp)

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(160.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = shape,
                            ambientColor = Color.Black,
                            spotColor = Color.Black
                        )
                        .clip(shape)
                        .background(widgetBgColor)
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.25f),
                            shape = shape
                        )
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (config.type) {
                        WidgetType.CLOCK -> ClockPreviewContent(config)
                        WidgetType.CALENDAR -> CalendarPreviewContent(config, data)
                        WidgetType.COUNTER -> CounterPreviewContent(config, data)
                        WidgetType.TIMER -> TimerPreviewContent(config)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockPreviewContent(config: WidgetConfig) {
    if (config.clockType == ClockWidgetType.DIGITAL) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val now = LocalTime.now()
            val pattern = if (config.is24Hour) {
                if (config.showSeconds) "HH:mm:ss" else "HH:mm"
            } else {
                if (config.showAmPm) {
                    if (config.showSeconds) "hh:mm:ss a" else "hh:mm a"
                } else {
                    if (config.showSeconds) "hh:mm:ss" else "hh:mm"
                }
            }
            val timeStr = now.format(DateTimeFormatter.ofPattern(pattern))

            val dsegFont = remember { FontFamily(Font(R.font.dseg7_bold, FontWeight.Bold)) }
            val fontFamily = when (config.digitalFont) {
                DigitalFont.SEVEN_SEGMENT -> dsegFont
                DigitalFont.TECH_MONO -> FontFamily.Monospace
                DigitalFont.MODERN_SANS -> FontFamily.SansSerif
                DigitalFont.BOLD_ROUNDED -> FontFamily.Default
                DigitalFont.ELEGANT_SERIF -> FontFamily.Serif
            }

            Text(
                text = timeStr,
                color = Color(config.textColor),
                fontSize = (config.fontSizeSp * 0.85f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center
            )

            if (config.showDate) {
                Spacer(modifier = Modifier.height(3.dp))
                val today = LocalDate.now()
                val locale = LocalContext.current.resources.configuration.locales[0]
                val dateMillis = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val formattedDate = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(dateMillis))

                Text(
                    text = formattedDate,
                    color = Color(config.accentColor),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        // Analog Clock Preview
        val previewBitmap = remember(config.analogStyle) {
            WidgetBitmapUtils.renderAnalogClockPreview(
                widthPx = 280,
                heightPx = 280,
                style = config.analogStyle,
                hour = 10,
                minute = 10,
                second = 30
            )
        }
        Image(
            bitmap = previewBitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.size(136.dp)
        )
    }
}

@Composable
private fun CalendarPreviewContent(config: WidgetConfig, data: AppData) {
    val context = LocalContext.current
    val previewBitmap = remember(config.textColor, config.accentColor, config.backgroundColor) {
        WidgetBitmapUtils.renderCalendarBitmap(
            context = context,
            config = config,
            events = data.events,
            widthPx = 480,
            heightPx = 360
        )
    }
    Image(
        bitmap = previewBitmap.asImageBitmap(),
        contentDescription = null,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun CounterPreviewContent(config: WidgetConfig, data: AppData) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val locale = context.resources.configuration.locales[0]

    val (title, date) = when (config.targetEventId) {
        DaysWidgetProvider.AUTO_YEAR -> Pair(
            stringResource(R.string.next_year_start),
            TimeUtils.nextYearStart(today)
        )
        DaysWidgetProvider.AUTO_MONTH -> Pair(
            stringResource(R.string.next_month_start),
            TimeUtils.nextMonthStart(today)
        )
        else -> {
            val event = data.events.firstOrNull { it.id == config.targetEventId }
            if (event != null) {
                Pair(
                    event.title,
                    TimeUtils.nextOccurrence(LocalDate.ofEpochDay(event.epochDay), event.repeat, today)
                )
            } else {
                Pair(stringResource(R.string.next_month_start), TimeUtils.nextMonthStart(today))
            }
        }
    }

    val delta = date.toEpochDay() - today.toEpochDay()
    val abs = delta.absoluteValue
    val isArabic = locale.language == "ar"
    val label = when {
        delta == 0L -> stringResource(R.string.today)
        delta > 0L -> if (isArabic) {
            when (abs) {
                1L -> "يوم واحد متبقٍ"
                2L -> "يومان متبقيان"
                in 3L..10L -> "أيام متبقية"
                else -> "يوم متبقٍ"
            }
        } else {
            if (abs == 1L) "day left" else "days left"
        }
        else -> if (isArabic) {
            when (abs) {
                1L -> "يوم واحد مضى"
                2L -> "يومان مضيا"
                in 3L..10L -> "أيام مضت"
                else -> "يوم مضى"
            }
        } else {
            if (abs == 1L) "day ago" else "days ago"
        }
    }

    val dateMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val formattedDate = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(dateMillis))

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            color = Color(config.textColor),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 2.dp)
        ) {
            Text(
                text = delta.absoluteValue.toString(),
                color = Color(config.textColor),
                fontSize = (config.fontSizeSp * 0.85f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = Color(config.accentColor),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Text(
            text = formattedDate,
            color = Color(config.textColor).copy(alpha = 0.85f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TimerPreviewContent(config: WidgetConfig) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.widget_type_timer),
            color = Color(config.textColor),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Text(
            text = "05:00",
            color = Color(config.accentColor),
            fontSize = (config.fontSizeSp * 0.85f).sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.15f))
                    .border(1.dp, Color(config.accentColor), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 3.dp)
            ) {
                Text(
                    text = stringResource(R.string.widget_timer_start),
                    color = Color(config.accentColor),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.15f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = stringResource(R.string.widget_timer_reset),
                    color = Color.White,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        // Presets
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("1 د", "5 د", "10 د", "25 د").forEach { text ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = text,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockSettingsSection(
    config: WidgetConfig,
    onChange: (WidgetConfig) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.clock_style),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = config.clockType == ClockWidgetType.DIGITAL,
                    onClick = { onChange(config.copy(clockType = ClockWidgetType.DIGITAL)) },
                    label = { Text(stringResource(R.string.widget_clock_digital)) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = config.clockType == ClockWidgetType.ANALOG,
                    onClick = { onChange(config.copy(clockType = ClockWidgetType.ANALOG)) },
                    label = { Text(stringResource(R.string.widget_clock_analog)) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (config.clockType == ClockWidgetType.DIGITAL) {
                Text(
                    text = "نوع الخط الرقمي",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DigitalFont.entries.forEach { font ->
                        val name = when (font) {
                            DigitalFont.SEVEN_SEGMENT -> stringResource(R.string.widget_font_7segment)
                            DigitalFont.TECH_MONO -> stringResource(R.string.widget_font_mono)
                            DigitalFont.MODERN_SANS -> stringResource(R.string.widget_font_sans)
                            DigitalFont.BOLD_ROUNDED -> stringResource(R.string.widget_font_rounded)
                            DigitalFont.ELEGANT_SERIF -> stringResource(R.string.widget_font_serif)
                        }
                        FilterChip(
                            selected = config.digitalFont == font,
                            onClick = { onChange(config.copy(digitalFont = font)) },
                            label = { Text(name, fontSize = 12.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.use_24_hour))
                    Switch(
                        checked = config.is24Hour,
                        onCheckedChange = { onChange(config.copy(is24Hour = it)) }
                    )
                }

                // Show AM/PM option when 12-hour mode is selected
                if (!config.is24Hour) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.widget_show_ampm))
                        Switch(
                            checked = config.showAmPm,
                            onCheckedChange = { onChange(config.copy(showAmPm = it)) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("إظهار التاريخ")
                    Switch(
                        checked = config.showDate,
                        onCheckedChange = { onChange(config.copy(showDate = it)) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.show_seconds))
                    Switch(
                        checked = config.showSeconds,
                        onCheckedChange = { onChange(config.copy(showSeconds = it)) }
                    )
                }
            } else {
                Text(
                    text = "أنماط الساعات التناظرية الفاخرة",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnalogStyle.entries.forEach { style ->
                        val label = when (style) {
                            AnalogStyle.CLASSIC -> stringResource(R.string.widget_analog_classic)
                            AnalogStyle.MODERN_NEON -> stringResource(R.string.widget_analog_neon)
                            AnalogStyle.MINIMAL -> stringResource(R.string.widget_analog_minimal)
                            AnalogStyle.DARK_GOLD -> stringResource(R.string.widget_analog_gold)
                            AnalogStyle.SPORT -> stringResource(R.string.widget_analog_sport)
                        }

                        val isSelected = config.analogStyle == style
                        Card(
                            modifier = Modifier
                                .width(105.dp)
                                .clickable { onChange(config.copy(analogStyle = style)) },
                            shape = RoundedCornerShape(14.dp),
                            border = if (isSelected) {
                                androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            } else null,
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val styleBitmap = remember(style) {
                                    WidgetBitmapUtils.renderAnalogClockPreview(160, 160, style)
                                }
                                Image(
                                    bitmap = styleBitmap.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarSettingsSection() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.widget_type_calendar),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.widget_desc_calendar),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CounterSettingsSection(
    config: WidgetConfig,
    data: AppData,
    onChange: (WidgetConfig) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val options = buildList {
        add(Pair(DaysWidgetProvider.AUTO_MONTH, stringResource(R.string.next_month_start)))
        add(Pair(DaysWidgetProvider.AUTO_YEAR, stringResource(R.string.next_year_start)))
        data.events.forEach { ev ->
            add(Pair(ev.id, ev.title))
        }
    }

    val selectedLabel = options.firstOrNull { it.first == config.targetEventId }?.second
        ?: stringResource(R.string.next_month_start)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.widget_target_event),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it }
            ) {
                OutlinedTextField(
                    value = selectedLabel,
                    onValueChange = {},
                    readOnly = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors()
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    options.forEach { (id, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                onChange(config.copy(targetEventId = id))
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerSettingsSection() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.widget_type_timer),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "مؤقت تنازلي يعمل كلياً ومباشرة من شاشة هاتفك مع أزرار بدء/إيقاف مؤقت وإعادة ضبط واختيار المدة دون الحاجة لفتح التطبيق.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AppearanceSettingsSection(
    config: WidgetConfig,
    onChange: (WidgetConfig) -> Unit
) {
    val isAnalogClock = config.type == WidgetType.CLOCK && config.clockType == ClockWidgetType.ANALOG

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "المظهر والتخصيص",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            // Font Size Slider (Shown for text-based widgets)
            if (!isAnalogClock) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.widget_font_size),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${config.fontSizeSp.toInt()} sp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = config.fontSizeSp,
                        onValueChange = { onChange(config.copy(fontSizeSp = it)) },
                        valueRange = 20f..56f,
                        steps = 18
                    )
                }
            }

            // Transparency / Opacity Slider (Always shown)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.widget_bg_alpha),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${(config.backgroundAlpha * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = config.backgroundAlpha,
                    onValueChange = { onChange(config.copy(backgroundAlpha = it)) },
                    valueRange = 0.0f..1.0f,
                    steps = 20
                )
            }

            // Corner Radius Slider (Always shown)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.widget_corner_radius),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${config.cornerRadiusDp} dp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = config.cornerRadiusDp.toFloat(),
                    onValueChange = { onChange(config.copy(cornerRadiusDp = it.toInt())) },
                    valueRange = 8f..32f,
                    steps = 12
                )
            }

            // Text & Accent Color Palettes (Hidden for Analog Clock since it uses built-in designer styles)
            if (!isAnalogClock) {
                ColorPaletteRow(
                    title = stringResource(R.string.widget_text_color),
                    currentColor = config.textColor,
                    colors = listOf(
                        0xFFFFFFFF, 0xFFFFD54F, 0xFF00E5FF, 0xFF76FF03, 0xFFFF4081, 0xFFA7F3D0
                    ),
                    onSelect = { onChange(config.copy(textColor = it)) }
                )

                ColorPaletteRow(
                    title = stringResource(R.string.widget_accent_color),
                    currentColor = config.accentColor,
                    colors = listOf(
                        0xFF00E5FF, 0xFFD500F9, 0xFFFFD700, 0xFFFF5252, 0xFF00E676, 0xFF80DEEA
                    ),
                    onSelect = { onChange(config.copy(accentColor = it)) }
                )
            }

            // Background Color Palette (Always shown)
            ColorPaletteRow(
                title = stringResource(R.string.widget_bg_color),
                currentColor = config.backgroundColor,
                colors = listOf(
                    0xFF101014, 0xFF0F172A, 0xFF1E293B, 0xFF212121, 0xFF000000, 0xFF1A102F
                ),
                onSelect = { onChange(config.copy(backgroundColor = it)) }
            )
        }
    }
}

@Composable
private fun ColorPaletteRow(
    title: String,
    currentColor: Long,
    colors: List<Long>,
    onSelect: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            colors.forEach { colorVal ->
                val isSelected = currentColor == colorVal
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(colorVal))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.3f),
                            shape = CircleShape
                        )
                        .clickable { onSelect(colorVal) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (Color(colorVal).luminance() > 0.5f) Color.Black else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun Color.luminance(): Float {
    return 0.299f * red + 0.587f * green + 0.114f * blue
}

private fun pinWidgetToHomeScreen(
    context: Context,
    config: WidgetConfig,
    targetWidgetId: Int?
) {
    // 1. Save template for new widgets
    WidgetConfigStore.saveTemplate(context, config)

    // 2. If targetWidgetId is specified (updating existing widget)
    if (targetWidgetId != null && targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
        WidgetConfigStore.save(context, targetWidgetId, config)
        when (config.type) {
            WidgetType.CLOCK -> ClockWidgetProvider.updateWidget(context, targetWidgetId)
            WidgetType.CALENDAR -> CalendarWidgetProvider.updateWidget(context, targetWidgetId)
            WidgetType.COUNTER -> DaysWidgetProvider.updateWidget(context, targetWidgetId)
            WidgetType.TIMER -> TimerWidgetProvider.updateWidget(context, targetWidgetId)
        }
        return
    }

    // 3. Pin to Home Screen using AppWidgetManager
    val appWidgetManager = AppWidgetManager.getInstance(context)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
        WidgetConfigStore.setPendingConfig(context, config)

        val providerComponent = when (config.type) {
            WidgetType.CLOCK -> ComponentName(context, ClockWidgetProvider::class.java)
            WidgetType.CALENDAR -> ComponentName(context, CalendarWidgetProvider::class.java)
            WidgetType.COUNTER -> ComponentName(context, DaysWidgetProvider::class.java)
            WidgetType.TIMER -> ComponentName(context, TimerWidgetProvider::class.java)
        }

        val pinnedIntent = Intent(context, WidgetPinnedReceiver::class.java).apply {
            action = WidgetPinnedReceiver.ACTION_WIDGET_PINNED
        }
        val successCallback = PendingIntent.getBroadcast(
            context,
            config.type.ordinal + 500,
            pinnedIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        val success = appWidgetManager.requestPinAppWidget(providerComponent, null, successCallback)
        if (success) {
            Toast.makeText(context, R.string.widget_pin_success, Toast.LENGTH_SHORT).show()
        }
    } else {
        Toast.makeText(context, R.string.widget_pin_unsupported, Toast.LENGTH_LONG).show()
    }
}

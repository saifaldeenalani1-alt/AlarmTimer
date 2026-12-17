package com.saif.alarmtimer.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.data.DayEvent
import com.saif.alarmtimer.data.RepeatRule
import com.saif.alarmtimer.util.TimeUtils
import com.saif.alarmtimer.ui.theme.LocalThemeVisualSpec
import com.saif.alarmtimer.ui.theme.appCardBorder
import com.saif.alarmtimer.widget.DaysWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.text.DateFormat
import java.time.temporal.ChronoUnit
import java.util.Date
import kotlin.math.absoluteValue

private data class DayItem(
    val id: String,
    val title: String,
    val date: LocalDate,
    val repeat: RepeatRule,
    val auto: Boolean,
    val source: DayEvent? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaysScreen(
    repository: AppRepository,
    data: AppData,
    snackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var addInitialDate by remember { mutableStateOf<LocalDate?>(null) }
    var deleteTarget by remember { mutableStateOf<DayEvent?>(null) }

    var today by remember { mutableStateOf(LocalDate.now()) }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            today = LocalDate.now()
        }
    }
    val monthTitle = stringResource(R.string.next_month_start)
    val yearTitle = stringResource(R.string.next_year_start)
    val items = remember(data.events, today, data.settings.autoCounters, monthTitle, yearTitle) {
        buildList {
            if (data.settings.autoCounters) {
                add(
                    DayItem(
                        id = "auto_month",
                        title = monthTitle,
                        date = TimeUtils.nextMonthStart(today),
                        repeat = RepeatRule.MONTHLY,
                        auto = true
                    )
                )
                add(
                    DayItem(
                        id = "auto_year",
                        title = yearTitle,
                        date = TimeUtils.nextYearStart(today),
                        repeat = RepeatRule.YEARLY,
                        auto = true
                    )
                )
            }
            data.events.forEach { event ->
                val original = LocalDate.ofEpochDay(event.epochDay)
                add(
                    DayItem(
                        id = event.id,
                        title = event.title,
                        date = TimeUtils.nextOccurrence(original, event.repeat, today),
                        repeat = event.repeat,
                        auto = false,
                        source = event
                    )
                )
            }
        }.sortedBy { (it.date.toEpochDay() - today.toEpochDay()).absoluteValue }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.tab_days),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                MonthlyCalendarCard(
                    month = displayedMonth,
                    today = today,
                    selectedDate = selectedDate,
                    events = data.events,
                    onMonthChange = { displayedMonth = it },
                    onSelectDate = { selectedDate = it },
                    onAddForDate = { date ->
                        addInitialDate = date
                        showAdd = true
                    }
                )
            }
            if (items.isEmpty()) {
                item { EmptyEvents() }
            } else {
                items(items, key = { it.id }) { item ->
                    EventCard(
                        item = item,
                        today = today,
                        onDelete = item.source?.let { source ->
                            { deleteTarget = source }
                        }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                addInitialDate = selectedDate
                showAdd = true
            },
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
            shape = MaterialTheme.shapes.medium,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.add_event)) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        )
    }

    if (showAdd) {
        AddEventDialog(
            initialDate = addInitialDate ?: selectedDate,
            onDismiss = {
                showAdd = false
                addInitialDate = null
            },
            onSave = { event ->
                scope.launch {
                    repository.addEvent(event)
                    DaysWidgetProvider.updateAll(context)
                    snackbar(context.getString(R.string.event_added_snackbar, event.title))
                }
                showAdd = false
                addInitialDate = null
            }
        )
    }

    deleteTarget?.let { event ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete_event)) },
            text = { Text(stringResource(R.string.delete_event_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            repository.deleteEvent(event.id)
                            DaysWidgetProvider.updateAll(context)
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
}

@Composable
private fun EventCard(item: DayItem, today: LocalDate, onDelete: (() -> Unit)?) {
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0]
    val date = item.date
    val millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val formatted = DateFormat.getDateInstance(DateFormat.LONG, locale).format(Date(millis))
    val delta = ChronoUnit.DAYS.between(today, date)
    val isFuture = delta > 0
    val isToday = delta == 0L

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
                .padding(start = 16.dp, end = 6.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(
                        if (isToday) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = delta.absoluteValue.toString(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isToday) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                    Text(
                        text = stringResource(
                            when {
                                isToday -> R.string.today
                                isFuture -> R.string.days_left_short
                                else -> R.string.days_ago_short
                            }
                        ),
                        fontSize = 9.sp,
                        color = if (isToday) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when {
                        isToday -> stringResource(R.string.today)
                        isFuture -> pluralStringResource(R.plurals.days_until_plurals, delta.absoluteValue.toInt(), delta.absoluteValue.toInt())
                        else -> pluralStringResource(R.plurals.days_since_plurals, delta.absoluteValue.toInt(), delta.absoluteValue.toInt())
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (item.auto || item.repeat != RepeatRule.NONE) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = when {
                                item.auto -> stringResource(R.string.auto_badge)
                                item.repeat == RepeatRule.MONTHLY ->
                                    stringResource(R.string.repeat_monthly)
                                else -> stringResource(R.string.repeat_yearly)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 3.dp)
                        )
                    }
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.delete_event),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyEvents() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Rounded.CalendarMonth,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.no_events),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.no_events_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddEventDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (DayEvent) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var repeat by remember { mutableStateOf(RepeatRule.NONE) }
    var eventDate by remember(initialDate) { mutableStateOf(initialDate) }
    var showDatePicker by remember { mutableStateOf(false) }

    val initialMillis = remember(eventDate) {
        eventDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(stringResource(R.string.set_counter_for_day))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.event_name)) },
                    placeholder = { Text(stringResource(R.string.event_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            val configuration = LocalConfiguration.current
                            val formatted = DateFormat.getDateInstance(
                                DateFormat.FULL,
                                configuration.locales[0]
                            ).format(Date(eventDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
                            Text(
                                text = formatted,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            val delta = ChronoUnit.DAYS.between(LocalDate.now(), eventDate)
                            Text(
                                text = when {
                                    delta == 0L -> stringResource(R.string.today)
                                    delta > 0 -> pluralStringResource(R.plurals.days_until_plurals, delta.toInt(), delta.toInt())
                                    else -> pluralStringResource(R.plurals.days_since_plurals, delta.absoluteValue.toInt(), delta.absoluteValue.toInt())
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        TextButton(onClick = { showDatePicker = true }) {
                            Text(stringResource(R.string.change_date))
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.event_repeat),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        RepeatRule.NONE to R.string.repeat_none,
                        RepeatRule.MONTHLY to R.string.repeat_monthly,
                        RepeatRule.YEARLY to R.string.repeat_yearly
                    ).forEach { (rule, label) ->
                        FilterChip(
                            selected = repeat == rule,
                            onClick = { repeat = rule },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            DayEvent(
                                title = title.trim(),
                                epochDay = eventDate.toEpochDay(),
                                repeat = repeat
                            )
                        )
                    }
                },
                enabled = title.isNotBlank()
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

    if (showDatePicker) {
        Dialog(onDismissRequest = { showDatePicker = false }) {
            Card(shape = RoundedCornerShape(28.dp)) {
                Column(Modifier.padding(16.dp)) {
                    DatePicker(state = datePickerState)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showDatePicker = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        TextButton(
                            onClick = {
                                datePickerState.selectedDateMillis?.let { millis ->
                                    eventDate = Instant.ofEpochMilli(millis)
                                        .atZone(ZoneOffset.UTC)
                                        .toLocalDate()
                                }
                                showDatePicker = false
                            }
                        ) {
                            Text(stringResource(R.string.action_ok))
                        }
                    }
                }
            }
        }
    }
}



@Composable
private fun MonthlyCalendarCard(
    month: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate,
    events: List<DayEvent>,
    onMonthChange: (YearMonth) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onAddForDate: (LocalDate) -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    val monthTitle = remember(month, locale) {
        DateTimeFormatter.ofPattern("MMMM yyyy", locale).format(month.atDay(1))
    }
    val dayHeaders = listOf(
        R.string.day_sun_short,
        R.string.day_mon_short,
        R.string.day_tue_short,
        R.string.day_wed_short,
        R.string.day_thu_short,
        R.string.day_fri_short,
        R.string.day_sat_short
    )
    val firstDay = month.atDay(1)
    val leadingBlanks = TimeUtils.weekOrder.indexOf(firstDay.dayOfWeek.value).coerceAtLeast(0)
    val daysInMonth = month.lengthOfMonth()
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
    val selectedDayEvents = remember(selectedDate, events) {
        events.filter { eventOccursOnDate(it, selectedDate) }
    }

    Card(
        shape = MaterialTheme.shapes.large,
        border = appCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = LocalThemeVisualSpec.current.cardElevation),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.previous_month)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (month != YearMonth.from(today) || selectedDate != today) {
                    TextButton(
                        onClick = {
                            onMonthChange(YearMonth.from(today))
                            onSelectDate(today)
                        }
                    ) {
                        Text(stringResource(R.string.today))
                    }
                }
                IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.next_month)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEach { resId ->
                    Text(
                        text = stringResource(resId),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            for (row in 0 until totalCells / 7) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - leadingBlanks + 1
                        if (dayNum !in 1..daysInMonth) {
                            Spacer(modifier = Modifier.weight(1f).height(42.dp))
                        } else {
                            val date = month.atDay(dayNum)
                            val isToday = date == today
                            val isSelected = date == selectedDate
                            val hasEvent = events.any { eventOccursOnDate(it, date) }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isToday && isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                        }
                                    )
                                    .then(
                                        when {
                                            isToday && isSelected -> Modifier.border(
                                                2.dp,
                                                MaterialTheme.colorScheme.tertiary,
                                                RoundedCornerShape(12.dp)
                                            )
                                            isSelected -> Modifier.border(
                                                2.dp,
                                                MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(12.dp)
                                            )
                                            isToday -> Modifier.border(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(12.dp)
                                            )
                                            else -> Modifier
                                        }
                                    )
                                    .clickable {
                                        if (selectedDate == date) {
                                            onAddForDate(date)
                                        } else {
                                            onSelectDate(date)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isToday -> MaterialTheme.colorScheme.onPrimary
                                            isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (hasEvent) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isToday) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.tertiary
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            val selectedDateLabel = DateFormat.getDateInstance(DateFormat.FULL, locale)
                                .format(Date(selectedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
                            Text(
                                text = selectedDateLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        val delta = ChronoUnit.DAYS.between(today, selectedDate)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when {
                                delta == 0L -> MaterialTheme.colorScheme.tertiaryContainer
                                delta > 0 -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            }
                        ) {
                            Text(
                                text = when {
                                    delta == 0L -> stringResource(R.string.today)
                                    delta > 0 -> pluralStringResource(R.plurals.days_until_plurals, delta.toInt(), delta.toInt())
                                    else -> pluralStringResource(R.plurals.days_since_plurals, delta.absoluteValue.toInt(), delta.absoluteValue.toInt())
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    delta == 0L -> MaterialTheme.colorScheme.onTertiaryContainer
                                    delta > 0 -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (selectedDayEvents.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            selectedDayEvents.forEach { event ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (event.repeat != RepeatRule.NONE) {
                                        Text(
                                            text = when (event.repeat) {
                                                RepeatRule.MONTHLY -> stringResource(R.string.repeat_monthly)
                                                else -> stringResource(R.string.repeat_yearly)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.no_events_on_day),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = { onAddForDate(selectedDate) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.set_counter_for_day),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun eventOccursOnDate(event: DayEvent, date: LocalDate): Boolean {
    val original = LocalDate.ofEpochDay(event.epochDay)
    return when (event.repeat) {
        RepeatRule.NONE -> original == date
        RepeatRule.MONTHLY -> {
            if (date.isBefore(original)) false
            else {
                val targetDay = minOf(original.dayOfMonth, date.lengthOfMonth())
                date.dayOfMonth == targetDay
            }
        }
        RepeatRule.YEARLY -> {
            if (date.isBefore(original)) false
            else {
                val targetDay = minOf(original.dayOfMonth, date.lengthOfMonth())
                date.monthValue == original.monthValue && date.dayOfMonth == targetDay
            }
        }
    }
}

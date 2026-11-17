package com.saif.alarmtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.RepeatRule
import com.saif.alarmtimer.ui.theme.AlarmTimerTheme
import com.saif.alarmtimer.util.TimeUtils
import java.text.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

class DaysWidgetConfigActivity : AppCompatActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setResult(RESULT_CANCELED)

        val repository = (application as AlarmApp).repository
        setContent {
            val data by repository.data.collectAsStateWithLifecycle(initialValue = AppData())
            AlarmTimerTheme {
                WidgetConfigContent(
                    data = data,
                    initialSelection = DaysWidgetProvider.savedSelection(this, widgetId),
                    onSave = { selection ->
                        DaysWidgetProvider.saveSelection(this, widgetId, selection)
                        setResult(
                            RESULT_OK,
                            Intent().putExtra(
                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                widgetId
                            )
                        )
                        Handler(Looper.getMainLooper()).postDelayed(
                            { DaysWidgetProvider.updateAll(this) },
                            700
                        )
                        finish()
                    }
                )
            }
        }
    }
}

private data class WidgetOption(
    val key: String,
    val title: String,
    val subtitle: String
)

@Composable
private fun WidgetConfigContent(
    data: AppData,
    initialSelection: String,
    onSave: (String) -> Unit
) {
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
    val today = LocalDate.now()
    var selected by remember { mutableStateOf(initialSelection) }

    fun dateText(date: LocalDate): String {
        val millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(millis))
    }

    val options = buildList {
        add(
            WidgetOption(
                DaysWidgetProvider.AUTO_MONTH,
                context.getString(R.string.next_month_start),
                context.getString(R.string.repeat_monthly)
            )
        )
        add(
            WidgetOption(
                DaysWidgetProvider.AUTO_YEAR,
                context.getString(R.string.next_year_start),
                context.getString(R.string.repeat_yearly)
            )
        )
        data.events.forEach { event ->
            val next = TimeUtils.nextOccurrence(
                LocalDate.ofEpochDay(event.epochDay),
                event.repeat,
                today
            )
            val repeatLabel = when (event.repeat) {
                RepeatRule.MONTHLY -> context.getString(R.string.repeat_monthly)
                RepeatRule.YEARLY -> context.getString(R.string.repeat_yearly)
                RepeatRule.NONE -> context.getString(R.string.repeat_none)
            }
            add(
                WidgetOption(
                    event.id,
                    event.title,
                    "${dateText(next)} · $repeatLabel"
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Text(
            text = stringResource(R.string.widget_config_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.widget_config_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(options, key = { it.key }) { option ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected == option.key) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = option.key }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == option.key,
                            onClick = { selected = option.key }
                        )
                        Column(Modifier.padding(start = 6.dp)) {
                            Text(
                                text = option.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { onSave(selected) },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
        }
    }
}

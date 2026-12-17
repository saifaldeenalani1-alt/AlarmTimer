package com.saif.alarmtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saif.alarmtimer.AlarmApp
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.ui.screens.WidgetStudioScreen
import com.saif.alarmtimer.ui.theme.AlarmTimerTheme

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
        val initialConfig = WidgetConfigStore.load(this, widgetId, WidgetType.COUNTER)

        setContent {
            val data by repository.data.collectAsStateWithLifecycle(initialValue = AppData())
            AlarmTimerTheme {
                WidgetStudioScreen(
                    data = data,
                    initialType = initialConfig.type,
                    targetWidgetId = widgetId,
                    onBack = {
                        setResult(
                            RESULT_OK,
                            Intent().putExtra(
                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                widgetId
                            )
                        )
                        Handler(Looper.getMainLooper()).postDelayed(
                            {
                                when (initialConfig.type) {
                                    WidgetType.CLOCK -> ClockWidgetProvider.updateWidget(this@DaysWidgetConfigActivity, widgetId)
                                    WidgetType.CALENDAR -> CalendarWidgetProvider.updateWidget(this@DaysWidgetConfigActivity, widgetId)
                                    WidgetType.COUNTER -> DaysWidgetProvider.updateWidget(this@DaysWidgetConfigActivity, widgetId)
                                    WidgetType.TIMER -> TimerWidgetProvider.updateWidget(this@DaysWidgetConfigActivity, widgetId)
                                }
                            },
                            500
                        )
                        finish()
                    }
                )
            }
        }
    }
}

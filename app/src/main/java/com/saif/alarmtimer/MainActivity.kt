package com.saif.alarmtimer

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.saif.alarmtimer.alarm.AlarmScheduler
import com.saif.alarmtimer.alarm.BedtimeScheduler
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.ThemeMode
import com.saif.alarmtimer.ui.AppRoot
import com.saif.alarmtimer.ui.theme.AlarmTimerTheme
import com.saif.alarmtimer.widget.DaysWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val repository by lazy { (application as AlarmApp).repository }

    override fun onResume() {
        super.onResume()
        DaysWidgetProvider.updateAll(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val data by repository.data.collectAsStateWithLifecycle(initialValue = AppData())
            val darkTheme = when (data.settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            AlarmTimerTheme(themeMode = data.settings.themeMode) {
                AppRoot(repository = repository, data = data)
            }
        }

        val app = application as AlarmApp
        if (!app.hasRescheduledOnLaunch) {
            app.hasRescheduledOnLaunch = true
            lifecycleScope.launch(Dispatchers.IO) {
                runCatching {
                    val current = repository.current()
                    AlarmScheduler(applicationContext).rescheduleAll(current.alarms)
                    BedtimeScheduler(applicationContext).reschedule(current.settings.bedtime)
                }
            }
        }
    }
}

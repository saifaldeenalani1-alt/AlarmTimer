package com.saif.alarmtimer

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.saif.alarmtimer.alarm.AlarmScheduler
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.util.Notifications
import com.saif.alarmtimer.widget.WidgetUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AlarmApp : Application() {

    lateinit var repository: AppRepository
        private set

    var hasRescheduledOnLaunch: Boolean = false

    override fun onCreate() {
        super.onCreate()
        repository = AppRepository(this)
        Notifications.createChannels(this)
        applyStoredLocale()
        WidgetUpdateScheduler.scheduleNextMidnight(this)
        com.saif.alarmtimer.timer.NotificationTriggerService.ensureBound(this)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                if (repository.ensureDefaultSalawatAlarm()) {
                    val data = repository.current()
                    AlarmScheduler(this@AlarmApp).rescheduleAll(data.alarms)
                }
            }
        }
    }

    private fun applyStoredLocale() {
        val language = repository.cachedLanguageTag()
        val locales = LocaleListCompat.forLanguageTags(language)
        if (AppCompatDelegate.getApplicationLocales() != locales) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
}

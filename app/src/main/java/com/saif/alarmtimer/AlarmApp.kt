package com.saif.alarmtimer

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.util.Notifications

class AlarmApp : Application() {

    lateinit var repository: AppRepository
        private set

    var hasRescheduledOnLaunch: Boolean = false

    override fun onCreate() {
        super.onCreate()
        repository = AppRepository(this)
        Notifications.createChannels(this)
        applyStoredLocale()
    }

    private fun applyStoredLocale() {
        val language = repository.cachedLanguageTag()
        val locales = LocaleListCompat.forLanguageTags(language)
        if (AppCompatDelegate.getApplicationLocales() != locales) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
}

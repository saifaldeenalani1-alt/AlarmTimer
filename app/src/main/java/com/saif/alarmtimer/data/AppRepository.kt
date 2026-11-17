package com.saif.alarmtimer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "alarm_timer")

class AppRepository(private val context: Context) {

    private val dataKey = stringPreferencesKey("app_data_v1")
    private val mutex = Mutex()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    val data: Flow<AppData> = context.dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> decode(prefs[dataKey]) }
        .distinctUntilChanged()

    suspend fun current(): AppData = data.first()

    suspend fun update(transform: (AppData) -> AppData) {
        mutex.withLock {
            var updatedSettings: AppSettings? = null
            context.dataStore.edit { prefs ->
                val current = decode(prefs[dataKey])
                val updated = transform(current).sanitized()
                updatedSettings = updated.settings
                prefs[dataKey] = json.encodeToString(AppData.serializer(), updated)
            }
            updatedSettings?.let(::cacheSettings)
        }
    }

    suspend fun upsertAlarm(alarm: Alarm) = update { data ->
        val existing = data.alarms.any { it.id == alarm.id }
        data.copy(
            alarms = if (existing) {
                data.alarms.map { if (it.id == alarm.id) alarm else it }
            } else {
                data.alarms + alarm
            }
        )
    }

    suspend fun deleteAlarm(id: String) = update { data ->
        data.copy(alarms = data.alarms.filterNot { it.id == id })
    }

    suspend fun setAlarmEnabled(id: String, enabled: Boolean) = update { data ->
        data.copy(alarms = data.alarms.map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    suspend fun addEvent(event: DayEvent) = update { data ->
        data.copy(events = data.events + event)
    }

    suspend fun deleteEvent(id: String) = update { data ->
        data.copy(events = data.events.filterNot { it.id == id })
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun cachedLanguageTag(): String =
        prefs.getString(KEY_LANGUAGE, "ar") ?: "ar"

    fun cachedRespectSilentMode(): Boolean =
        prefs.getBoolean(KEY_RESPECT_SILENT, false)

    private fun cacheSettings(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_LANGUAGE, if (settings.languageTag == "en") "en" else "ar")
            .putBoolean(KEY_RESPECT_SILENT, settings.respectSilentMode)
            .apply()
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) = update { data ->
        data.copy(settings = transform(data.settings))
    }

    suspend fun resetSettings() = update { data ->
        val current = data.settings
        data.copy(
            settings = current.copy(
                themeMode = ThemeMode.SYSTEM,
                overlay = OverlaySettings(),
                clock = ClockSettings(),
                respectSilentMode = false
            )
        )
    }

    suspend fun exportJson(): String {
        val backup = BackupFile(data = current())
        return json.encodeToString(BackupFile.serializer(), backup)
    }

    suspend fun importJson(text: String): Boolean {
        if (text.length > MAX_BACKUP_CHARS) return false
        return try {
            val backup = json.decodeFromString(BackupFile.serializer(), text)
            if (backup.version < 1) return false
            val sanitized = backup.data.sanitized()
            update { sanitized }
            true
        } catch (error: Exception) {
            false
        }
    }

    companion object {
        private const val PREFS_NAME = "app_prefs"
        private const val KEY_LANGUAGE = "language_tag"
        private const val KEY_RESPECT_SILENT = "respect_silent_mode"
        private const val MAX_BACKUP_CHARS = 2_000_000
    }

    private fun decode(raw: String?): AppData {
        if (raw.isNullOrBlank()) return AppData()
        return runCatching { json.decodeFromString(AppData.serializer(), raw) }
            .getOrDefault(AppData())
            .sanitized()
    }
}

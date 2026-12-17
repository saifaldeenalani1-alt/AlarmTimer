package com.saif.alarmtimer.widget

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.json.Json

object WidgetConfigStore {

    private const val PREFS_NAME = "widget_configs_store"
    private const val KEY_PENDING = "pending_widget_config"
    private const val PREFIX_WIDGET = "widget_id_"
    private const val PREFIX_TEMPLATE = "template_type_"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun save(context: Context, widgetId: Int, config: WidgetConfig) {
        val serialized = json.encodeToString(WidgetConfig.serializer(), config)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(PREFIX_WIDGET + widgetId, serialized)
        }
    }

    fun load(context: Context, widgetId: Int, defaultType: WidgetType = WidgetType.CLOCK): WidgetConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(PREFIX_WIDGET + widgetId, null)
        if (!raw.isNullOrBlank()) {
            runCatching { json.decodeFromString(WidgetConfig.serializer(), raw) }.getOrNull()?.let {
                return it
            }
        }
        return loadTemplate(context, defaultType)
    }

    fun saveTemplate(context: Context, config: WidgetConfig) {
        val serialized = json.encodeToString(WidgetConfig.serializer(), config)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(PREFIX_TEMPLATE + config.type.name, serialized)
        }
    }

    fun loadTemplate(context: Context, type: WidgetType): WidgetConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(PREFIX_TEMPLATE + type.name, null)
        if (!raw.isNullOrBlank()) {
            runCatching { json.decodeFromString(WidgetConfig.serializer(), raw) }.getOrNull()?.let {
                return it
            }
        }
        return when (type) {
            WidgetType.CLOCK -> WidgetConfig(
                type = WidgetType.CLOCK,
                clockType = ClockWidgetType.DIGITAL,
                fontSizeSp = 36f,
                textColor = 0xFFFFFFFF,
                backgroundColor = 0xFF101014,
                backgroundAlpha = 0.85f
            )
            WidgetType.CALENDAR -> WidgetConfig(
                type = WidgetType.CALENDAR,
                fontSizeSp = 14f,
                textColor = 0xFFFFFFFF,
                accentColor = 0xFF00E5FF,
                backgroundColor = 0xFF101014,
                backgroundAlpha = 0.90f
            )
            WidgetType.COUNTER -> WidgetConfig(
                type = WidgetType.COUNTER,
                fontSizeSp = 40f,
                textColor = 0xFFFFFFFF,
                accentColor = 0xFF80DEEA,
                backgroundColor = 0xFF121424,
                backgroundAlpha = 0.88f
            )
            WidgetType.TIMER -> WidgetConfig(
                type = WidgetType.TIMER,
                fontSizeSp = 36f,
                textColor = 0xFFFFFFFF,
                accentColor = 0xFF00E5FF,
                backgroundColor = 0xFF10141A,
                backgroundAlpha = 0.88f
            )
        }
    }

    fun setPendingConfig(context: Context, config: WidgetConfig) {
        val serialized = json.encodeToString(WidgetConfig.serializer(), config)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_PENDING, serialized)
        }
    }

    fun getPendingConfig(context: Context): WidgetConfig? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PENDING, null) ?: return null
        return runCatching { json.decodeFromString(WidgetConfig.serializer(), raw) }.getOrNull()
    }
}

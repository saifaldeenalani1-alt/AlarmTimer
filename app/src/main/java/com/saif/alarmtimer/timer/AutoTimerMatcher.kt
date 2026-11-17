package com.saif.alarmtimer.timer

import com.saif.alarmtimer.data.AutoTimerRule
import com.saif.alarmtimer.data.AutoTimerSettings

object AutoTimerMatcher {

    data class Match(
        val rule: AutoTimerRule,
        val durationMs: Long
    )

    fun parseKeywords(raw: String): List<String> = raw
        .split(',', '،', '\n', ';')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

    fun findMatch(
        settings: AutoTimerSettings,
        selfPackageName: String,
        sourcePackageName: String,
        title: String,
        body: String
    ): Match? {
        if (!settings.enabled) return null
        if (sourcePackageName.isBlank() || sourcePackageName == selfPackageName) return null

        val combinedText = buildString {
            if (title.isNotBlank()) append(title)
            if (body.isNotBlank()) {
                if (isNotEmpty()) append('\n')
                append(body)
            }
        }
        val defaultDurationMs = (settings.defaultMinutes * 60L + settings.defaultSeconds) * 1000L

        for (rule in settings.rules) {
            if (!rule.enabled) continue

            val targetPackage = rule.packageName.trim()
            if (targetPackage.isNotEmpty() &&
                !sourcePackageName.equals(targetPackage, ignoreCase = true)
            ) {
                continue
            }

            val keywords = rule.keywords.map { it.trim() }.filter { it.isNotEmpty() }
            if (keywords.isEmpty()) {
                if (targetPackage.isEmpty()) continue
            } else {
                val matchedKeyword = keywords.any { keyword ->
                    combinedText.contains(keyword, ignoreCase = true)
                }
                if (!matchedKeyword) continue
            }

            val ruleDurationMs = (rule.durationMinutes * 60L + rule.durationSeconds) * 1000L
            val durationMs = if (ruleDurationMs > 0L) ruleDurationMs else defaultDurationMs
            if (durationMs > 0L) {
                return Match(rule = rule, durationMs = durationMs)
            }
        }
        return null
    }
}

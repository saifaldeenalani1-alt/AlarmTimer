package com.saif.alarmtimer.timer

import com.saif.alarmtimer.data.AutoTimerRule
import com.saif.alarmtimer.data.AutoTimerSettings

object AutoTimerMatcher {

    data class Match(
        val rule: AutoTimerRule,
        val durationMs: Long
    )

    private val TASHKEEL_REGEX = Regex("[\u064B-\u0652\u0670]")
    private val ALEF_REGEX = Regex("[إأآٱ]")

    fun normalizeArabic(text: String): String = text
        .replace(TASHKEEL_REGEX, "")
        .replace(ALEF_REGEX, "ا")
        .replace('ة', 'ه')
        .replace('ى', 'ي')
        .trim()

    fun normalizeDigits(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '٠' -> append('0')
                '١' -> append('1')
                '٢' -> append('2')
                '٣' -> append('3')
                '٤' -> append('4')
                '٥' -> append('5')
                '٦' -> append('6')
                '٧' -> append('7')
                '٨' -> append('8')
                '٩' -> append('9')
                else -> append(ch)
            }
        }
    }

    private val DURATION_MINUTES_AR = Regex("""(\d{1,4})\s*(?:دقيقة|دقائق|دقيقه|دقايق|د)(?:[^\p{L}\p{N}]|$)""")
    private val DURATION_HOURS_AR = Regex("""(\d{1,2})\s*(?:ساعات|ساعة|ساعه|س)(?:[^\p{L}\p{N}]|$)""")
    private val DURATION_SECONDS_AR = Regex("""(\d{1,3})\s*(?:ثانية|ثواني|ثانيه|ثوان|ث)(?:[^\p{L}\p{N}]|$)""")

    private val DURATION_MINUTES_EN = Regex("""\b(\d{1,4})\s*(?:mins?|minutes?)\b""", RegexOption.IGNORE_CASE)
    private val DURATION_HOURS_EN = Regex("""\b(\d{1,2})\s*(?:hrs?|hours?)\b""", RegexOption.IGNORE_CASE)
    private val DURATION_SECONDS_EN = Regex("""\b(\d{1,3})\s*(?:secs?|seconds?)\b""", RegexOption.IGNORE_CASE)

    fun extractDurationMs(rawText: String): Long? {
        val text = normalizeDigits(normalizeArabic(rawText))
        var totalMs = 0L

        // Hours
        val hoursMatch = DURATION_HOURS_AR.find(text) ?: DURATION_HOURS_EN.find(rawText)
        hoursMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { hours ->
            if (hours in 1..24) totalMs += hours * 3600_000L
        }

        // Minutes
        val minsMatch = DURATION_MINUTES_AR.find(text) ?: DURATION_MINUTES_EN.find(rawText)
        minsMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { mins ->
            if (mins in 1..1440) totalMs += mins * 60_000L
        }

        // Seconds
        val secsMatch = DURATION_SECONDS_AR.find(text) ?: DURATION_SECONDS_EN.find(rawText)
        secsMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { secs ->
            if (secs in 1..3600) totalMs += secs * 1000L
        }

        return if (totalMs > 0L) totalMs else null
    }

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
        val normalizedCombinedText = normalizeArabic(combinedText)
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
                    combinedText.contains(keyword, ignoreCase = true) ||
                        normalizedCombinedText.contains(normalizeArabic(keyword), ignoreCase = true)
                }
                if (!matchedKeyword) continue
            }

            val extractedMs = if (settings.dynamicDuration) {
                extractDurationMs(combinedText)
            } else null

            val ruleDurationMs = (rule.durationMinutes * 60L + rule.durationSeconds) * 1000L
            val durationMs = extractedMs ?: if (ruleDurationMs > 0L) ruleDurationMs else defaultDurationMs
            if (durationMs > 0L) {
                return Match(rule = rule, durationMs = durationMs)
            }
        }
        return null
    }
}

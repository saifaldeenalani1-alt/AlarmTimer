package com.saif.alarmtimer.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.saif.alarmtimer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionName: String,
    val versionCode: Int? = null,
    val changelog: String = "",
    val apkUrl: String = "",
    val pageUrl: String = "",
    val apkSizeBytes: Long = 0L
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val latestVersion: String) : UpdateCheckResult()
    data object NotConfigured : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdater {

    private const val PREFS_NAME = "app_updater_prefs"
    private const val KEY_AUTO_CHECK = "auto_check_enabled"
    private const val KEY_LAST_CHECK_MS = "last_auto_check_ms"
    private const val KEY_SKIPPED_VERSION = "skipped_version"
    private const val KEY_CUSTOM_SOURCE = "custom_update_source"
    private const val AUTO_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAutoCheckEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_CHECK, true)

    fun setAutoCheckEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_CHECK, enabled).apply()
    }

    fun getUpdateSource(context: Context): String {
        val custom = prefs(context).getString(KEY_CUSTOM_SOURCE, "")?.trim().orEmpty()
        if (custom.isNotBlank()) return custom
        return BuildConfig.UPDATE_SOURCE.trim()
    }

    fun setCustomUpdateSource(context: Context, source: String) {
        prefs(context).edit().putString(KEY_CUSTOM_SOURCE, source.trim()).apply()
    }

    fun getSkippedVersion(context: Context): String =
        prefs(context).getString(KEY_SKIPPED_VERSION, "").orEmpty()

    fun setSkippedVersion(context: Context, version: String) {
        prefs(context).edit().putString(KEY_SKIPPED_VERSION, version).apply()
    }

    fun shouldRunAutoCheck(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!isAutoCheckEnabled(context)) return false
        if (getUpdateSource(context).isBlank()) return false
        val last = prefs(context).getLong(KEY_LAST_CHECK_MS, 0L)
        return (nowMs - last) >= AUTO_CHECK_INTERVAL_MS
    }

    fun markAutoChecked(context: Context, nowMs: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong(KEY_LAST_CHECK_MS, nowMs).apply()
    }

    suspend fun checkForUpdate(
        context: Context,
        manual: Boolean
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val source = getUpdateSource(context)
        if (source.isBlank()) return@withContext UpdateCheckResult.NotConfigured

        val apiUrl = resolveEndpointUrl(source)
            ?: return@withContext UpdateCheckResult.Error("رابط مصدر التحديث غير صالح")

        val jsonText = runCatching { fetchTextWithRedirects(apiUrl) }.getOrElse { err ->
            return@withContext UpdateCheckResult.Error(
                err.message?.takeIf { it.isNotBlank() } ?: "تعذر الاتصال بخادم التحديثات"
            )
        }

        val info = runCatching { parseUpdateInfo(jsonText) }.getOrElse {
            return@withContext UpdateCheckResult.Error("تعذر قراءة بيانات التحديث")
        } ?: return@withContext UpdateCheckResult.Error("لم يتم العثور على إصدار منشور")

        if (!manual) {
            markAutoChecked(context)
        }

        val newer = isNewerVersion(
            currentVersionName = BuildConfig.VERSION_NAME,
            remoteVersionName = info.versionName,
            currentVersionCode = BuildConfig.VERSION_CODE,
            remoteVersionCode = info.versionCode
        )

        if (newer) {
            UpdateCheckResult.UpdateAvailable(info)
        } else {
            UpdateCheckResult.UpToDate(info.versionName.ifBlank { BuildConfig.VERSION_NAME })
        }
    }

    internal fun resolveEndpointUrl(rawSource: String): String? {
        val trimmed = rawSource.trim().removeSuffix("/")
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            // Convert https://github.com/owner/repo to GitHub Releases API automatically
            val ghMatch = Regex("^https?://(?:www\\.)?github\\.com/([^/]+)/([^/]+)(?:/releases.*)?$", RegexOption.IGNORE_CASE)
                .matchEntire(trimmed)
            return if (ghMatch != null) {
                val owner = ghMatch.groupValues[1]
                val repo = ghMatch.groupValues[2].removeSuffix(".git")
                "https://api.github.com/repos/$owner/$repo/releases/latest"
            } else {
                trimmed
            }
        }
        // Short form: "owner/repo"
        val parts = trimmed.split("/").filter { it.isNotBlank() }
        return if (parts.size == 2) {
            "https://api.github.com/repos/${parts[0]}/${parts[1]}/releases/latest"
        } else {
            null
        }
    }

    internal fun parseUpdateInfo(jsonText: String): AppUpdateInfo? {
        val obj = JSONObject(jsonText)
        // Format 1: GitHub Releases API
        if (obj.has("tag_name")) {
            val tag = obj.optString("tag_name", "").trim()
            val name = obj.optString("name", "").trim()
            val version = tag.ifBlank { name }.removePrefix("v").removePrefix("V")
            if (version.isBlank()) return null
            val body = obj.optString("body", "").trim()
            val htmlUrl = obj.optString("html_url", "").trim()
            var apkUrl = ""
            var apkSize = 0L
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name", "")
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "").trim()
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }
            return AppUpdateInfo(
                versionName = version,
                versionCode = null,
                changelog = body,
                apkUrl = apkUrl,
                pageUrl = htmlUrl,
                apkSizeBytes = apkSize
            )
        }

        // Format 2: Custom JSON manifest { versionCode, versionName, apkUrl, changelog, pageUrl }
        val versionName = obj.optString("versionName", "").trim().removePrefix("v").removePrefix("V")
        val versionCode = if (obj.has("versionCode")) obj.optInt("versionCode", -1).takeIf { it > 0 } else null
        if (versionName.isBlank() && versionCode == null) return null
        return AppUpdateInfo(
            versionName = versionName.ifBlank { versionCode.toString() },
            versionCode = versionCode,
            changelog = obj.optString("changelog", "").trim(),
            apkUrl = obj.optString("apkUrl", "").trim(),
            pageUrl = obj.optString("pageUrl", "").trim(),
            apkSizeBytes = obj.optLong("apkSizeBytes", 0L)
        )
    }

    internal fun isNewerVersion(
        currentVersionName: String,
        remoteVersionName: String,
        currentVersionCode: Int,
        remoteVersionCode: Int?
    ): Boolean {
        if (remoteVersionCode != null && remoteVersionCode > 0) {
            return remoteVersionCode > currentVersionCode
        }
        val cur = parseSemVer(currentVersionName)
        val rem = parseSemVer(remoteVersionName)
        val maxLen = maxOf(cur.size, rem.size)
        for (i in 0 until maxLen) {
            val c = cur.getOrElse(i) { 0 }
            val r = rem.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseSemVer(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return cleaned.split(".")
            .mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
    }

    private fun openConnectionFollowingRedirects(urlStr: String, acceptHeader: String? = null): HttpURLConnection {
        var currentUrl = urlStr
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 25_000
                setRequestProperty("User-Agent", "AlarmTimer/${BuildConfig.VERSION_NAME}")
                if (acceptHeader != null) {
                    setRequestProperty("Accept", acceptHeader)
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect without location")
                currentUrl = URL(URL(currentUrl), loc).toString()
            } else {
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IllegalStateException("HTTP $code")
                }
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun fetchTextWithRedirects(urlStr: String): String {
        val conn = openConnectionFollowingRedirects(urlStr, "application/vnd.github+json, application/json")
        return try {
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        expectedBytes: Long = 0L,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val targetFile = File(updatesDir, "AlarmTimer-update.apk")
            if (targetFile.exists()) targetFile.delete()

            val conn = openConnectionFollowingRedirects(apkUrl)
            try {
                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: expectedBytes
                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastReport = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastReport >= 64 * 1024 || read == 0) {
                                lastReport = downloaded
                                withContext(Dispatchers.Main) {
                                    onProgress(downloaded, totalBytes)
                                }
                            }
                        }
                        output.flush()
                        withContext(Dispatchers.Main) {
                            onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            targetFile
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openInBrowser(context: Context, url: String) {
        if (url.isBlank()) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}

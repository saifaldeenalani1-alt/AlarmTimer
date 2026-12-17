package com.saif.alarmtimer.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.saif.alarmtimer.data.TaskLaunchActionType
import com.saif.alarmtimer.data.TimedTask

data class LaunchableAppInfo(
    val packageName: String,
    val label: String
)

object TaskLaunchUtils {

    fun loadLaunchableApps(context: Context): List<LaunchableAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val selfPkg = context.packageName
        return runCatching {
            pm.queryIntentActivities(mainIntent, 0)
                .mapNotNull { ri ->
                    val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == selfPkg) return@mapNotNull null
                    val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                    LaunchableAppInfo(packageName = pkg, label = label)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.contains("://")) trimmed else "https://$trimmed"
    }

    fun launchIfConfigured(context: Context, task: TimedTask) {
        launchIfConfigured(
            context = context,
            type = task.launchActionType,
            url = task.launchUrl,
            packageName = task.launchAppPackage
        )
    }

    fun launchIfConfigured(
        context: Context,
        type: TaskLaunchActionType,
        url: String,
        packageName: String
    ) {
        when (type) {
            TaskLaunchActionType.NONE -> return
            TaskLaunchActionType.URL -> {
                val normalized = normalizeUrl(url)
                if (normalized.isBlank()) return
                runOnMain {
                    val launched = runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        true
                    }.getOrDefault(false)
                    if (!launched) {
                        Toast.makeText(context.applicationContext, "تعذر فتح الرابط المحدد", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            TaskLaunchActionType.APP -> {
                val pkg = packageName.trim()
                if (pkg.isBlank()) return
                runOnMain {
                    val launched = runCatching {
                        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                            ?: return@runCatching false
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launchIntent)
                        true
                    }.getOrDefault(false)
                    if (!launched) {
                        Toast.makeText(context.applicationContext, "تعذر فتح التطبيق المحدد", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            Handler(Looper.getMainLooper()).post(block)
        }
    }
}

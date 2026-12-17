package com.saif.alarmtimer.util

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.util.Log

object DevicePermissionHelper {

    private const val TAG = "DevicePermission"

    // Xiaomi custom AppOps codes
    const val MIUI_OP_AUTO_START = 10008
    const val MIUI_OP_BACKGROUND_START_ACTIVITY = 10021
    const val MIUI_OP_SHOW_WHEN_LOCKED = 10020

    fun isXiaomi(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()
        return manufacturer.contains("xiaomi") || manufacturer.contains("redmi") ||
                brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")
    }

    fun isHuawei(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        return manufacturer.contains("huawei") || manufacturer.contains("honor")
    }

    fun isOppo(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        return manufacturer.contains("oppo") || manufacturer.contains("realme") || manufacturer.contains("oneplus")
    }

    fun isVivo(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        return manufacturer.contains("vivo") || manufacturer.contains("iqoo")
    }

    /**
     * Checks a custom MIUI AppOps code via reflection.
     * Returns true if allowed, false if rejected/ignored, or true if not checkable.
     */
    fun checkMiuiOp(context: Context, op: Int): Boolean {
        if (!isXiaomi()) return true
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return true
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
            val mode = method.invoke(appOps, op, Process.myUid(), context.packageName) as Int
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(true)
    }

    fun isXiaomiAutostartAllowed(context: Context): Boolean =
        checkMiuiOp(context, MIUI_OP_AUTO_START)

    fun isXiaomiPopupAllowed(context: Context): Boolean =
        checkMiuiOp(context, MIUI_OP_BACKGROUND_START_ACTIVITY)

    fun openAutostartSettings(context: Context): Boolean {
        val packageName = context.packageName
        val intents = mutableListOf<Intent>()

        if (isXiaomi()) {
            intents.add(
                Intent().setComponent(
                    ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    )
                )
            )
            intents.add(Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT))
        } else if (isHuawei()) {
            intents.add(
                Intent().setComponent(
                    ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                    )
                )
            )
            intents.add(
                Intent().setComponent(
                    ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.optimize.bootstart.BootStartActivity"
                    )
                )
            )
        } else if (isOppo()) {
            intents.add(
                Intent().setComponent(
                    ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                    )
                )
            )
            intents.add(
                Intent().setComponent(
                    ComponentName(
                        "com.oplus.safecenter",
                        "com.oplus.safecenter.startupapp.StartupAppListActivity"
                    )
                )
            )
        } else if (isVivo()) {
            intents.add(
                Intent().setComponent(
                    ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
                    )
                )
            )
        }

        intents.add(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
        )

        return tryStartAny(context, intents)
    }

    fun openMiuiPermissionsEditor(context: Context): Boolean {
        val packageName = context.packageName
        val intents = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity"
                )
            ).putExtra("extra_pkgname", packageName),
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                putExtra("extra_pkgname", packageName)
            },
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
        )
        return tryStartAny(context, intents)
    }

    fun openBatteryOptimizationSettings(context: Context): Boolean {
        val packageName = context.packageName
        val intents = mutableListOf<Intent>()

        if (isXiaomi()) {
            intents.add(
                Intent().setComponent(
                    ComponentName(
                        "com.miui.powerkeeper",
                        "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
                    )
                ).putExtra("package_name", packageName).putExtra("package_label", "AlarmTimer")
            )
        }

        intents.add(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        intents.add(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
        )

        return tryStartAny(context, intents)
    }

    private fun tryStartAny(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                if (runCatching { context.startActivity(intent) }.isSuccess) {
                    return true
                }
            }
        }
        return false
    }
}

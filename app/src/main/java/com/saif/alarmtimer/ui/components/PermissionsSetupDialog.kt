package com.saif.alarmtimer.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.saif.alarmtimer.util.DevicePermissionHelper

object AppPermissionsChecker {

    private const val PREFS_NAME = "app_prefs"
    private const val KEY_ONBOARDING_DONE = "permissions_onboarding_shown_v1"

    fun shouldShowOnboarding(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ONBOARDING_DONE, false)) return false
        return hasAnyMissingRequiredPermission(context)
    }

    fun markOnboardingDone(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ONBOARDING_DONE, true)
            .apply()
    }

    fun hasNotifications(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun hasExactAlarm(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
        } else {
            true
        }

    fun hasOverlay(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun hasFullScreenIntent(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true
        } else {
            true
        }

    fun hasBatteryExemption(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true

    fun hasAnyMissingRequiredPermission(context: Context): Boolean =
        !hasNotifications(context) ||
            !hasExactAlarm(context) ||
            !hasOverlay(context) ||
            !hasFullScreenIntent(context) ||
            !hasBatteryExemption(context)
}

@SuppressLint("BatteryLife")
@Composable
fun PermissionsSetupDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshTick++
    }

    // Re-evaluate all permissions whenever refreshTick increments
    val notificationsOk = remember(refreshTick) { AppPermissionsChecker.hasNotifications(context) }
    val exactAlarmOk = remember(refreshTick) { AppPermissionsChecker.hasExactAlarm(context) }
    val overlayOk = remember(refreshTick) { AppPermissionsChecker.hasOverlay(context) }
    val fullScreenOk = remember(refreshTick) { AppPermissionsChecker.hasFullScreenIntent(context) }
    val batteryOk = remember(refreshTick) { AppPermissionsChecker.hasBatteryExemption(context) }
    val isXiaomi = remember { DevicePermissionHelper.isXiaomi() }
    val xiaomiLockOk = remember(refreshTick) {
        !isXiaomi || (
            DevicePermissionHelper.isXiaomiAutostartAllowed(context) &&
                DevicePermissionHelper.isXiaomiPopupAllowed(context)
            )
    }

    val allGranted = notificationsOk && exactAlarmOk && overlayOk && fullScreenOk && batteryOk && xiaomiLockOk

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "الأذونات المطلوبة لعمل التطبيق",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "امنح الأذونات التالية لضمان عمل المنبهات والمؤقت العائم وشاشة القفل وتحديث الويدجيت بدقة:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionItemRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "الإشعارات",
                        description = "لعرض تنبيهات المنبهات والمؤقتات",
                        granted = notificationsOk,
                        onGrant = {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    )
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PermissionItemRow(
                        icon = Icons.Rounded.Alarm,
                        title = "المنبهات والتذكيرات الدقيقة",
                        description = "لرنين المنبهات وتحديث الويدجيت في الوقت المحدد",
                        granted = exactAlarmOk,
                        onGrant = {
                            runCatching {
                                val intent = Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            }
                        }
                    )
                }

                PermissionItemRow(
                    icon = Icons.Rounded.Layers,
                    title = "الظهور فوق التطبيقات",
                    description = "لعرض المؤقت العائم والساعة العائمة وشاشة القفل",
                    granted = overlayOk,
                    onGrant = {
                        runCatching {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }
                    }
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    PermissionItemRow(
                        icon = Icons.Rounded.Fullscreen,
                        title = "العرض بملء الشاشة على شاشة القفل",
                        description = "لإظهار شاشة المنبه والمؤقت فوق شاشة القفل",
                        granted = fullScreenOk,
                        onGrant = {
                            runCatching {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            }
                        }
                    )
                }

                PermissionItemRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "استثناء تحسين البطارية",
                    description = "لمنع النظام من إيقاف المنبهات في الخلفية",
                    granted = batteryOk,
                    onGrant = {
                        val directOk = runCatching {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }.isSuccess
                        if (!directOk) {
                            DevicePermissionHelper.openBatteryOptimizationSettings(context)
                        }
                    }
                )

                if (isXiaomi) {
                    PermissionItemRow(
                        icon = Icons.Rounded.Security,
                        title = "أذونات شاومي (القفل والخلفية)",
                        description = "تفعيل التشغيل التلقائي والظهور على شاشة القفل",
                        granted = xiaomiLockOk,
                        onGrant = {
                            DevicePermissionHelper.openMiuiPermissionsEditor(context)
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(if (allGranted) "تم بنجاح · ابدأ" else "متابعة")
            }
        },
        dismissButton = {
            if (!allGranted) {
                TextButton(onClick = onDismiss) {
                    Text("لاحقاً")
                }
            }
        }
    )
}

@Composable
private fun PermissionItemRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    val okColor = Color(0xFF10B981)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (granted) okColor.copy(alpha = 0.10f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            width = 1.dp,
            color = if (granted) okColor.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) okColor else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.width(8.dp))
            if (granted) {
                Text(
                    text = "مفعّل",
                    color = okColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            } else {
                FilledTonalButton(
                    onClick = onGrant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("منح", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

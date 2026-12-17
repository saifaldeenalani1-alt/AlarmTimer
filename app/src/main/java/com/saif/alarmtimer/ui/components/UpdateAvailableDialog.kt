package com.saif.alarmtimer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saif.alarmtimer.BuildConfig
import com.saif.alarmtimer.util.AppUpdateInfo
import com.saif.alarmtimer.util.AppUpdater
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun UpdateAvailableDialog(
    info: AppUpdateInfo,
    showSkipOption: Boolean = true,
    onDismiss: () -> Unit,
    onSkipVersion: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(info.apkSizeBytes) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var needsInstallPermission by remember { mutableStateOf(false) }

    fun triggerInstall(file: File) {
        if (!AppUpdater.canInstallPackages(context)) {
            needsInstallPermission = true
            AppUpdater.openInstallPermissionSettings(context)
        } else {
            needsInstallPermission = false
            AppUpdater.installApk(context, file)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        icon = {
            Icon(
                Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "يتوفر تحديث جديد (${info.versionName})",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "الإصدار الحالي: ${BuildConfig.VERSION_NAME} ← الجديد: ${info.versionName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                if (info.changelog.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "ما الجديد في هذا الإصدار:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = info.changelog,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (downloading) {
                    val progress = if (totalBytes > 0L) {
                        (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else null
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "جاري التحميل... ${(progress * 100).toInt()}% (${formatMb(downloadedBytes)} / ${formatMb(totalBytes)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "جاري التحميل... ${formatMb(downloadedBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (needsInstallPermission) {
                    Text(
                        text = "يرجى تفعيل خيار «السماح من هذا المصدر» من شاشة الإعدادات ثم الضغط على «تثبيت التحديث».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            when {
                downloadedFile != null -> {
                    Button(
                        onClick = { downloadedFile?.let { triggerInstall(it) } }
                    ) {
                        Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تثبيت التحديث", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                info.apkUrl.isNotBlank() -> {
                    Button(
                        enabled = !downloading,
                        onClick = {
                            errorMessage = null
                            downloading = true
                            scope.launch {
                                val res = AppUpdater.downloadApk(
                                    context = context,
                                    apkUrl = info.apkUrl,
                                    expectedBytes = info.apkSizeBytes
                                ) { done, total ->
                                    downloadedBytes = done
                                    if (total > 0L) totalBytes = total
                                }
                                downloading = false
                                res.onSuccess { file ->
                                    downloadedFile = file
                                    triggerInstall(file)
                                }.onFailure { err ->
                                    errorMessage = "فشل تحميل التحديث: ${err.message ?: "خطأ في الاتصال"}"
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (downloading) "جاري التحميل..." else "تحديث الآن", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                info.pageUrl.isNotBlank() -> {
                    Button(
                        onClick = {
                            AppUpdater.openInBrowser(context, info.pageUrl)
                            onDismiss()
                        }
                    ) {
                        Text("فتح صفحة التحميل")
                    }
                }
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showSkipOption && onSkipVersion != null && !downloading) {
                    TextButton(onClick = onSkipVersion) {
                        Text("تجاهل")
                    }
                }
                if (info.pageUrl.isNotBlank() && info.apkUrl.isNotBlank() && !downloading && downloadedFile == null) {
                    OutlinedButton(
                        onClick = { AppUpdater.openInBrowser(context, info.pageUrl) }
                    ) {
                        Text("المتصفح", fontSize = 12.sp)
                    }
                }
                if (!downloading) {
                    TextButton(onClick = onDismiss) {
                        Text("لاحقاً")
                    }
                }
            }
        }
    )
}

private fun formatMb(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}

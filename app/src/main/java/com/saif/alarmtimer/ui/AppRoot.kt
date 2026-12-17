package com.saif.alarmtimer.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saif.alarmtimer.R
import com.saif.alarmtimer.alarm.AlarmActivity
import com.saif.alarmtimer.alarm.AlarmIntents
import com.saif.alarmtimer.alarm.AlarmService
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AppRepository
import com.saif.alarmtimer.ui.components.AppPermissionsChecker
import com.saif.alarmtimer.ui.components.PermissionsSetupDialog
import com.saif.alarmtimer.ui.components.UpdateAvailableDialog
import com.saif.alarmtimer.ui.screens.AlarmsScreen
import com.saif.alarmtimer.ui.screens.DaysScreen
import com.saif.alarmtimer.ui.screens.HomeScreen
import com.saif.alarmtimer.ui.screens.SettingsScreen
import com.saif.alarmtimer.ui.screens.TasksScreen
import com.saif.alarmtimer.ui.screens.TimerScreen
import com.saif.alarmtimer.ui.screens.WidgetStudioScreen
import com.saif.alarmtimer.ui.theme.LocalThemeVisualSpec
import com.saif.alarmtimer.util.AppUpdateInfo
import com.saif.alarmtimer.util.AppUpdater
import com.saif.alarmtimer.util.Notifications
import com.saif.alarmtimer.util.UpdateCheckResult
import com.saif.alarmtimer.widget.WidgetType
import kotlinx.coroutines.launch

@Composable
fun AppRoot(
    repository: AppRepository,
    data: AppData,
    initialTab: Int = 0
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var showWidgetStudio by rememberSaveable { mutableStateOf(false) }
    var studioInitialType by rememberSaveable { mutableStateOf(WidgetType.CLOCK) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val snackbar: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }
    val snackbarAction: (String, String, () -> Unit) -> Unit = { message, actionLabel, action ->
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) action()
        }
    }

    var showPermissionsOnboarding by rememberSaveable {
        mutableStateOf(AppPermissionsChecker.shouldShowOnboarding(context))
    }
    var autoUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (!showPermissionsOnboarding && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (AppUpdater.shouldRunAutoCheck(context)) {
            val res = AppUpdater.checkForUpdate(context, manual = false)
            if (res is UpdateCheckResult.UpdateAvailable) {
                if (AppUpdater.getSkippedVersion(context) != res.info.versionName) {
                    Notifications.postUpdateAvailable(context, res.info.versionName)
                    autoUpdateInfo = res.info
                }
            }
        }
    }

    autoUpdateInfo?.let { info ->
        if (!showPermissionsOnboarding) {
            UpdateAvailableDialog(
                info = info,
                showSkipOption = true,
                onDismiss = { autoUpdateInfo = null },
                onSkipVersion = {
                    AppUpdater.setSkippedVersion(context, info.versionName)
                    autoUpdateInfo = null
                }
            )
        }
    }

    if (showPermissionsOnboarding) {
        PermissionsSetupDialog(
            onDismiss = {
                AppPermissionsChecker.markOnboardingDone(context)
                showPermissionsOnboarding = false
            }
        )
    }

    if (showWidgetStudio) {
        BackHandler { showWidgetStudio = false }
        WidgetStudioScreen(
            data = data,
            initialType = studioInitialType,
            onBack = { showWidgetStudio = false }
        )
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
            val navBg = LocalThemeVisualSpec.current.navBarContainer
            val onNav = LocalThemeVisualSpec.current.onNavBarContainer
            val itemColors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onTertiary,
                selectedTextColor = onNav,
                indicatorColor = MaterialTheme.colorScheme.tertiary,
                unselectedIconColor = onNav.copy(alpha = 0.65f),
                unselectedTextColor = onNav.copy(alpha = 0.65f)
            )
            NavigationBar(
                modifier = Modifier.clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)),
                containerColor = navBg,
                contentColor = onNav
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_home), fontSize = 10.sp, maxLines = 1, softWrap = false) },
                    colors = itemColors
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Alarm, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_alarms), fontSize = 10.sp, maxLines = 1, softWrap = false) },
                    colors = itemColors
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_timer), fontSize = 10.sp, maxLines = 1, softWrap = false) },
                    colors = itemColors
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.Checklist, contentDescription = null) },
                    label = { Text("المهام", fontSize = 10.sp, maxLines = 1, softWrap = false) },
                    colors = itemColors
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_days), fontSize = 10.sp, maxLines = 1, softWrap = false) },
                    colors = itemColors
                )
                NavigationBarItem(
                    selected = selectedTab == 5,
                    onClick = { selectedTab = 5 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_settings), fontSize = 10.sp, maxLines = 1, softWrap = false) },
                    colors = itemColors
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val activeAlarm by AlarmService.activeAlarm.collectAsStateWithLifecycle()
            AnimatedVisibility(
                visible = activeAlarm != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                activeAlarm?.let { ringing ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiary
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiary
                        )
                        Text(
                            text = ringing.label.ifBlank { stringResource(R.string.alarm_ringing) },
                            color = MaterialTheme.colorScheme.onTertiary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (ringing.mathChallenge) {
                                    val intent = AlarmIntents.put(
                                        Intent(context, AlarmActivity::class.java),
                                        ringing
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                    runCatching { context.startActivity(intent) }
                                } else {
                                    context.startService(
                                        Intent(context, AlarmService::class.java)
                                            .setAction(AlarmService.ACTION_STOP)
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onTertiary,
                                contentColor = MaterialTheme.colorScheme.tertiary
                            )
                        ) {
                            Text(stringResource(R.string.dismiss))
                        }
                    }
                }
            }
            }
            Box(modifier = Modifier.weight(1f)) {
                Crossfade(
                    targetState = selectedTab,
                    animationSpec = tween(durationMillis = 200),
                    label = "tab_transition"
                ) { tab ->
                    when (tab) {
                        0 -> HomeScreen(
                            repository = repository,
                            data = data,
                            snackbar = snackbar,
                            onOpenWidgetStudio = { type ->
                                studioInitialType = type
                                showWidgetStudio = true
                            }
                        )
                        1 -> AlarmsScreen(repository, data, snackbar, snackbarAction)
                        2 -> TimerScreen(repository, data, snackbar)
                        3 -> TasksScreen(repository, data, snackbar)
                        4 -> DaysScreen(repository, data, snackbar)
                        else -> SettingsScreen(
                            repository = repository,
                            data = data,
                            snackbar = snackbar,
                            onOpenWidgetStudio = { type ->
                                studioInitialType = type
                                showWidgetStudio = true
                            }
                        )
                    }
                }
            }
        }
    }
}
}

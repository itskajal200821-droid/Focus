package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.FocusRepository
import com.example.system.FocusTimerService
import com.example.system.PermissionStatusHelper
import com.example.ui.components.MetricPillCard
import com.example.ui.components.StatusPillRow
import com.example.ui.components.formatMinutesCompact
import com.example.ui.navigation.AppRoutes
import com.example.ui.viewmodel.FocusUiState

@Composable
fun HomeDashboardScreen(
    state: FocusUiState,
    onNavigate: (String) -> Unit,
    onRefreshPermissions: () -> Unit,
    onQuickStartFocus: () -> Unit,
) {
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { onRefreshPermissions() },
    )

    val now = System.currentTimeMillis()
    val strictActive = state.settings.strictModeActiveUntilMillis > now
    val activeSchedule = state.studySchedules.firstOrNull { FocusRepository.isScheduleActiveNow(it, now) }
    val activeDistractionCount = state.distractionRules.count { it.isEnabled }
    val todayBlocks = state.recentBlockEvents.count {
        it.timestampMillis >= FocusRepository.startOfTodayMillis(now)
    }
    val goalProgress = (state.todayFocusedMinutes.toFloat() / state.settings.dailyStudyGoalMinutes.coerceAtLeast(1))
        .coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FocusLock",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = when {
                            state.timerState.isRunning -> "Session active • ${state.timerState.label}"
                            strictActive -> "Strict Mode protection locked"
                            activeSchedule != null -> "Schedule active • ${activeSchedule.title}"
                            else -> "Free digital wellbeing & focus shield"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { onNavigate(AppRoutes.SETTINGS) },
                    modifier = Modifier.testTag("home_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Open Settings",
                    )
                }
            }
        }

        // Hero Focus & Streak Card
        item {
            val heroBrush = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.secondaryContainer,
                )
            )
            Card(
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroBrush)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = "${state.settings.currentStreakDays}-day study streak",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        ) {
                            Text(
                                text = "${state.todayFocusedMinutes} / ${state.settings.dailyStudyGoalMinutes}m goal",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { goalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.timerState.isRunning) {
                            Button(
                                onClick = { onNavigate(AppRoutes.FOCUS_TIMER) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_open_active_timer"),
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Active: ${FocusTimerService.formatCountdown(state.timerState.remainingSeconds)}")
                            }
                        } else {
                            Button(
                                onClick = onQuickStartFocus,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_quick_focus_button"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Start ${state.settings.pomodoroWorkMinutes}m Focus")
                            }
                        }
                        FilledTonalButton(
                            onClick = { onNavigate(AppRoutes.STRICT_MODE) },
                            modifier = Modifier.testTag("home_strict_mode_button"),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (strictActive) "Strict On" else "Strict Mode")
                        }
                    }
                }
            }
        }

        // Top 2 Metrics Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricPillCard(
                    title = "Screen Time",
                    value = if (state.usageReport.hasPermission) {
                        formatMinutesCompact(state.usageReport.todayTotalMinutes)
                    } else {
                        "Grant"
                    },
                    subtitle = if (state.usageReport.hasPermission) {
                        "${state.usageReport.todayTotalOpens} app opens today"
                    } else {
                        "Usage Access needed"
                    },
                    icon = Icons.Rounded.QueryStats,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigate(AppRoutes.SCREEN_TIME) },
                )
                MetricPillCard(
                    title = "Protection",
                    value = "${state.blockedApps.size} apps",
                    subtitle = "$activeDistractionCount Reels/Shorts filters • $todayBlocks blocked",
                    icon = Icons.Rounded.Shield,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigate(AppRoutes.APP_BLOCKING) },
                    accent = MaterialTheme.colorScheme.tertiary,
                )
            }
        }

        // Permission Health Checklist (collapsed automatically once healthy)
        val needsSetup = !state.systemHealth.usageAccessGranted ||
            !state.systemHealth.accessibilityEnabled ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !state.systemHealth.notificationsGranted)

        item {
            AnimatedVisibility(visible = needsSetup) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Setup Checklist",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!state.systemHealth.accessibilityEnabled) {
                        StatusPillRow(
                            label = "Accessibility Service",
                            detail = "Required to enforce app blocks & filter Shorts/Reels",
                            isHealthy = false,
                            actionLabel = "Enable",
                            onActionClick = { PermissionStatusHelper.openAccessibilitySettings(context) },
                            testTag = "home_enable_accessibility",
                        )
                    }
                    if (!state.systemHealth.usageAccessGranted) {
                        StatusPillRow(
                            label = "Usage Access",
                            detail = "Required for real screen-time stats & daily limits",
                            isHealthy = false,
                            actionLabel = "Grant",
                            onActionClick = { PermissionStatusHelper.openUsageAccessSettings(context) },
                            testTag = "home_enable_usage",
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !state.systemHealth.notificationsGranted) {
                        StatusPillRow(
                            label = "Notifications",
                            detail = "Needed for timer progress, limit alerts & study reminders",
                            isHealthy = false,
                            actionLabel = "Allow",
                            onActionClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            testTag = "home_enable_notifications",
                        )
                    }
                }
            }
        }

        // Quick Navigation Grid
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Wellbeing Tools",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DashboardTile(
                        title = "Select Apps",
                        subtitle = "${state.installedApps.size} installed",
                        icon = Icons.Rounded.Apps,
                        onClick = { onNavigate(AppRoutes.APP_SELECTION) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_app_selection"),
                    )
                    DashboardTile(
                        title = "App Blocking",
                        subtitle = "Limits & Shorts/Reels",
                        icon = Icons.Rounded.Block,
                        onClick = { onNavigate(AppRoutes.APP_BLOCKING) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_app_blocking"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DashboardTile(
                        title = "Study Schedules",
                        subtitle = "${state.studySchedules.count { it.isEnabled }} active rules",
                        icon = Icons.Rounded.CalendarMonth,
                        onClick = { onNavigate(AppRoutes.STUDY_SCHEDULE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_schedules"),
                    )
                    DashboardTile(
                        title = "Screen Time",
                        subtitle = "Reports & open counts",
                        icon = Icons.Rounded.QueryStats,
                        onClick = { onNavigate(AppRoutes.SCREEN_TIME) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_screen_time"),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DashboardTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

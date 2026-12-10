package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AccentTheme
import com.example.data.prefs.ThemeMode
import com.example.system.PermissionStatusHelper
import com.example.ui.components.StatusPillRow
import com.example.ui.viewmodel.FocusUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: FocusUiState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentThemeChange: (AccentTheme) -> Unit,
    onDailyGoalChange: (Int) -> Unit,
    onPomodoroDurationsChange: (Int, Int) -> Unit,
    onSaveGlobalMessage: (String) -> Unit,
    onUpdateNotifications: (Boolean, Boolean, Boolean, Boolean, Boolean, Int, Int, Int, Int) -> Unit,
    onClearHistory: () -> Unit,
    onOpenWelcome: () -> Unit,
    onRefreshPermissions: () -> Unit,
) {
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { onRefreshPermissions() },
    )

    var blockMessageInput by remember(state.settings.globalBlockMessage) {
        mutableStateOf(state.settings.globalBlockMessage)
    }
    var goalMinutes by remember(state.settings.dailyStudyGoalMinutes) {
        mutableIntStateOf(state.settings.dailyStudyGoalMinutes)
    }
    var workMin by remember(state.settings.pomodoroWorkMinutes) {
        mutableIntStateOf(state.settings.pomodoroWorkMinutes)
    }
    var breakMin by remember(state.settings.pomodoroBreakMinutes) {
        mutableIntStateOf(state.settings.pomodoroBreakMinutes)
    }
    var showClearDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Text(
                    text = "Settings & Customization",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "Themes, goals, notifications & on-device privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Theme & Appearance
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Appearance & Themes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    Text("Color Mode", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("settings_theme_${mode.name}"),
                            )
                        }
                    }

                    Text("Accent Palette", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AccentTheme.entries.forEach { accent ->
                            FilterChip(
                                selected = state.settings.accentTheme == accent,
                                onClick = { onAccentThemeChange(accent) },
                                label = { Text(accent.label) },
                                modifier = Modifier.testTag("settings_accent_${accent.name}"),
                            )
                        }
                    }
                }
            }
        }

        // Study Goals & Blocking Message
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Goals & Blocking Message", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Text("Daily Study Goal: ${goalMinutes}m", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = goalMinutes.toFloat(),
                        onValueChange = { goalMinutes = ((it / 15f).roundToInt() * 15).coerceIn(15, 480) },
                        onValueChangeFinished = { onDailyGoalChange(goalMinutes) },
                        valueRange = 15f..480f,
                    )

                    Text("Pomodoro Defaults: ${workMin}m focus / ${breakMin}m break", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25 to 5, 45 to 10, 50 to 10).forEach { (w, b) ->
                            FilterChip(
                                selected = workMin == w && breakMin == b,
                                onClick = {
                                    workMin = w
                                    breakMin = b
                                    onPomodoroDurationsChange(w, b)
                                },
                                label = { Text("$w / $b") },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = blockMessageInput,
                        onValueChange = { blockMessageInput = it },
                        label = { Text("Custom Blocking Screen Message") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_block_message_input"),
                    )
                    Button(
                        onClick = { onSaveGlobalMessage(blockMessageInput) },
                        modifier = Modifier.testTag("settings_save_message_button"),
                    ) {
                        Text("Save Message")
                    }
                }
            }
        }

        // Notifications
        item {
            val s = state.settings
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Notifications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !state.systemHealth.notificationsGranted) {
                        OutlinedButton(
                            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Grant Notification Permission (Android 13+)")
                        }
                    }

                    NotificationToggleRow(
                        title = "Study Session Reminders",
                        subtitle = "Daily reminder at ${s.studyReminderHour}:00",
                        checked = s.notifyStudyReminders,
                        onCheckedChange = {
                            onUpdateNotifications(
                                it, s.notifyBreakReminders, s.notifyDailyReport, s.notifyUsageAlerts, s.notifyAchievements,
                                s.studyReminderHour, s.studyReminderMinute, s.dailyReportHour, s.dailyReportMinute,
                            )
                        },
                    )
                    NotificationToggleRow(
                        title = "Break Reminders",
                        subtitle = "Alert when a focus block finishes",
                        checked = s.notifyBreakReminders,
                        onCheckedChange = {
                            onUpdateNotifications(
                                s.notifyStudyReminders, it, s.notifyDailyReport, s.notifyUsageAlerts, s.notifyAchievements,
                                s.studyReminderHour, s.studyReminderMinute, s.dailyReportHour, s.dailyReportMinute,
                            )
                        },
                    )
                    NotificationToggleRow(
                        title = "Daily Screen-Time Report",
                        subtitle = "Evening summary at ${s.dailyReportHour}:00",
                        checked = s.notifyDailyReport,
                        onCheckedChange = {
                            onUpdateNotifications(
                                s.notifyStudyReminders, s.notifyBreakReminders, it, s.notifyUsageAlerts, s.notifyAchievements,
                                s.studyReminderHour, s.studyReminderMinute, s.dailyReportHour, s.dailyReportMinute,
                            )
                        },
                    )
                    NotificationToggleRow(
                        title = "Usage-Limit Alerts",
                        subtitle = "Warn at 80% and 100% of daily app limits",
                        checked = s.notifyUsageAlerts,
                        onCheckedChange = {
                            onUpdateNotifications(
                                s.notifyStudyReminders, s.notifyBreakReminders, s.notifyDailyReport, it, s.notifyAchievements,
                                s.studyReminderHour, s.studyReminderMinute, s.dailyReportHour, s.dailyReportMinute,
                            )
                        },
                    )
                    NotificationToggleRow(
                        title = "Focus Achievements",
                        subtitle = "Celebrate reaching your daily study goal",
                        checked = s.notifyAchievements,
                        onCheckedChange = {
                            onUpdateNotifications(
                                s.notifyStudyReminders, s.notifyBreakReminders, s.notifyDailyReport, s.notifyUsageAlerts, it,
                                s.studyReminderHour, s.studyReminderMinute, s.dailyReportHour, s.dailyReportMinute,
                            )
                        },
                    )
                }
            }
        }

        // Permissions & Privacy
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Privacy, Permissions & Free Promise", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "• 100% Free forever: zero ads, zero subscriptions, zero paid tiers.\n• 100% On-device storage: no account required, no analytics SDKs, no cloud uploads.\n• Permissions are used solely for screen-time telemetry, user-authorized blocking, and reminders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusPillRow(
                        label = "Usage Access",
                        detail = if (state.systemHealth.usageAccessGranted) "Granted" else "Not granted",
                        isHealthy = state.systemHealth.usageAccessGranted,
                        actionLabel = "Grant",
                        onActionClick = { PermissionStatusHelper.openUsageAccessSettings(context) },
                        testTag = "settings_usage_button",
                    )
                    StatusPillRow(
                        label = "Accessibility Service",
                        detail = if (state.systemHealth.accessibilityEnabled) "Enabled" else "Not enabled",
                        isHealthy = state.systemHealth.accessibilityEnabled,
                        actionLabel = "Enable",
                        onActionClick = { PermissionStatusHelper.openAccessibilitySettings(context) },
                        testTag = "settings_accessibility_button",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenWelcome,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Permission Guide")
                        }
                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                            Spacer(modifier = Modifier.padding(2.dp))
                            Text("Clear History")
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Local History?") },
            text = { Text("This deletes your local focus session history and block logs. Your app rules and schedules stay intact.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

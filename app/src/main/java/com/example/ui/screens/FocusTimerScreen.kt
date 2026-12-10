package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.system.FocusTimerService
import com.example.ui.components.CircularCountdownRing
import com.example.ui.components.EmergencyExitChallengeDialog
import com.example.ui.components.MetricPillCard
import com.example.ui.components.formatMinutesCompact
import com.example.ui.viewmodel.FocusUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTimerScreen(
    state: FocusUiState,
    onStartTimer: (mode: String, minutes: Int, label: String, strict: Boolean) -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopTimer: () -> Unit,
    onEmergencyUnlock: () -> Unit,
) {
    val modes = remember {
        listOf(
            "POMODORO" to "Pomodoro",
            "CUSTOM" to "Custom Study",
            "DEEP_FOCUS" to "Deep Focus",
            "BREAK" to "Break",
        )
    }

    var selectedMode by remember { mutableStateOf("POMODORO") }
    var customMinutes by remember(state.settings.pomodoroWorkMinutes, state.settings.pomodoroBreakMinutes, selectedMode) {
        mutableIntStateOf(
            when (selectedMode) {
                "POMODORO" -> state.settings.pomodoroWorkMinutes
                "BREAK" -> state.settings.pomodoroBreakMinutes
                "DEEP_FOCUS" -> 45
                else -> 30
            }
        )
    }
    var sessionLabel by remember(selectedMode) {
        mutableStateOf(
            when (selectedMode) {
                "POMODORO" -> "Pomodoro Focus"
                "DEEP_FOCUS" -> "Deep Focus Block"
                "BREAK" -> "Mindful Break"
                else -> "Study Session"
            }
        )
    }
    var strictSession by remember { mutableStateOf(false) }
    var showEmergencyDialog by remember { mutableStateOf(false) }

    val timer = state.timerState
    val totalPlannedSec = (if (timer.isRunning) timer.plannedMinutes else customMinutes).coerceAtLeast(1) * 60
    val displaySeconds = if (timer.isRunning) timer.remainingSeconds else customMinutes * 60
    val progress = if (timer.isRunning) {
        displaySeconds.toFloat() / totalPlannedSec.toFloat()
    } else 1f

    val totalFocusedHoursStr = String.format(
        Locale.getDefault(),
        "%.1fh",
        state.totalFocusedMinutes / 60f,
    )
    val dailyGoalProgress = (state.todayFocusedMinutes.toFloat() / state.settings.dailyStudyGoalMinutes.coerceAtLeast(1))
        .coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Text(
                    text = "Focus Timer",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "Pomodoro, Custom Study, Deep Focus & Break modes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!timer.isRunning) {
            item {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    modes.forEach { (key, title) ->
                        FilterChip(
                            selected = selectedMode == key,
                            onClick = { selectedMode = key },
                            label = { Text(title) },
                            modifier = Modifier.testTag("timer_mode_$key"),
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularCountdownRing(
                        progress = progress,
                        timeText = FocusTimerService.formatCountdown(displaySeconds),
                        modeLabel = if (timer.isRunning) timer.mode.replace('_', ' ') else selectedMode.replace('_', ' '),
                        subLabel = if (timer.isRunning) {
                            if (timer.isPaused) "Paused" else timer.label
                        } else {
                            sessionLabel
                        },
                    )

                    if (!timer.isRunning) {
                        OutlinedTextField(
                            value = sessionLabel,
                            onValueChange = { sessionLabel = it },
                            label = { Text("Focus Goal / Subject") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Duration", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "${customMinutes} min",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = customMinutes.toFloat(),
                                onValueChange = { customMinutes = ((it / 5f).roundToInt() * 5).coerceIn(5, 180) },
                                valueRange = 5f..180f,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(15, 25, 45, 60, 90).forEach { preset ->
                                    FilterChip(
                                        selected = customMinutes == preset,
                                        onClick = { customMinutes = preset },
                                        label = { Text("${preset}m") },
                                    )
                                }
                            }
                        }

                        if (selectedMode != "BREAK") {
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
                                        Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                    )
                                    Column {
                                        Text("Strict Session Lock", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Prevents casual cancellation mid-session",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = strictSession,
                                    onCheckedChange = { strictSession = it },
                                    modifier = Modifier.testTag("timer_strict_switch"),
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onStartTimer(
                                    selectedMode,
                                    customMinutes,
                                    sessionLabel.trim().ifEmpty { "Focus Session" },
                                    strictSession && selectedMode != "BREAK",
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("timer_start_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Start Session")
                        }
                    } else {
                        if (timer.strictMode) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                            ) {
                                Text(
                                    text = "Strict Session Active: Pause disabled & early stop requires Emergency Exit.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (!timer.strictMode) {
                                OutlinedButton(
                                    onClick = { if (timer.isPaused) onResumeTimer() else onPauseTimer() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("timer_pause_resume_button"),
                                ) {
                                    Icon(
                                        if (timer.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        contentDescription = null,
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(if (timer.isPaused) "Resume" else "Pause")
                                }
                            }
                            Button(
                                onClick = {
                                    if (timer.strictMode) {
                                        showEmergencyDialog = true
                                    } else {
                                        onStopTimer()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("timer_stop_button"),
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (timer.strictMode) "Emergency Exit" else "End Session")
                            }
                        }
                    }
                }
            }
        }

        // Daily goal, total focused hours & streak
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricPillCard(
                    title = "Total Focused",
                    value = totalFocusedHoursStr,
                    subtitle = "${state.focusSessions.count { it.completed && it.mode != "BREAK" }} completed",
                    icon = Icons.Rounded.CheckCircle,
                    modifier = Modifier.weight(1f),
                )
                MetricPillCard(
                    title = "Study Streak",
                    value = "${state.settings.currentStreakDays}d",
                    subtitle = "Today: ${formatMinutesCompact(state.todayFocusedMinutes)} / ${formatMinutesCompact(state.settings.dailyStudyGoalMinutes)}",
                    icon = Icons.Rounded.LocalFireDepartment,
                    modifier = Modifier.weight(1f),
                    accent = MaterialTheme.colorScheme.tertiary,
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Daily Study Goal", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${state.todayFocusedMinutes} / ${state.settings.dailyStudyGoalMinutes} min",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { dailyGoalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
        }

        item {
            Text(
                text = "Focus Session History",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            )
        }

        if (state.focusSessions.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                ) {
                    Text(
                        text = "Complete your first focus session to start building your study log and streak.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(state.focusSessions.take(25), key = { it.id }) { session ->
                val fmt = remember { SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()) }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.label.ifEmpty { session.mode },
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "${session.mode.replace('_', ' ')} • ${fmt.format(Date(session.startedAtMillis))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (session.completed) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ) {
                            Text(
                                text = "${session.actualMinutes}m${if (session.completed) " ✓" else " (ended)"}",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEmergencyDialog) {
        EmergencyExitChallengeDialog(
            exitType = state.settings.emergencyExitType,
            cooldownSeconds = state.settings.emergencyCooldownSeconds,
            expectedPhrase = state.settings.emergencyPhrase,
            onDismiss = { showEmergencyDialog = false },
            onUnlockConfirmed = {
                showEmergencyDialog = false
                onEmergencyUnlock()
            },
        )
    }
}

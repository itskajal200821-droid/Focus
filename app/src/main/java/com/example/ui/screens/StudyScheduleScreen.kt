package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.StudyScheduleEntity
import com.example.data.repository.FocusRepository
import com.example.ui.viewmodel.FocusUiState
import java.util.Locale

@Composable
fun StudyScheduleScreen(
    state: FocusUiState,
    onSaveSchedule: (StudyScheduleEntity) -> Unit,
    onToggleSchedule: (StudyScheduleEntity, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onOpenAppSelection: () -> Unit,
) {
    var editingSchedule by remember { mutableStateOf<StudyScheduleEntity?>(null) }
    val strictActive = state.settings.strictModeActiveUntilMillis > System.currentTimeMillis()
    val now = System.currentTimeMillis()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .weight(1f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Study Schedules",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Automatically block distracting apps during class, study, or sleep hours",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = {
                        editingSchedule = StudyScheduleEntity(
                            title = "Morning Study",
                            startHour = 9,
                            startMinute = 0,
                            endHour = 12,
                            endMinute = 0,
                            daysMask = 0b0011111, // Mon-Fri
                            isEnabled = true,
                            strictModeEnabled = false,
                        )
                    },
                    modifier = Modifier.testTag("schedule_create_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("New")
                }
            }

            if (state.blockedApps.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clickable { onOpenAppSelection() },
                ) {
                    Text(
                        text = "Tip: Select apps in \"Select Apps\" so schedules know which distractions to block. Tap here to choose apps.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            if (state.studySchedules.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(42.dp),
                        )
                        Text(
                            text = "No study schedules yet",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Create recurring study hours (for example, Mon–Fri 9:00 AM to 12:00 PM) and FocusLock will enforce them automatically—even after reboot.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onSaveSchedule(
                                        StudyScheduleEntity(
                                            title = "Deep Work Morning",
                                            startHour = 9,
                                            startMinute = 0,
                                            endHour = 12,
                                            endMinute = 0,
                                            daysMask = 0b0011111,
                                            isEnabled = true,
                                        )
                                    )
                                },
                            ) {
                                Text("Add 9–12 Weekday Preset")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(state.studySchedules, key = { it.id }) { schedule ->
                        val activeNow = FocusRepository.isScheduleActiveNow(schedule, now)
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (activeNow) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = schedule.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            if (schedule.strictModeEnabled) {
                                                Icon(
                                                    Icons.Rounded.Lock,
                                                    contentDescription = "Strict schedule",
                                                    tint = MaterialTheme.colorScheme.tertiary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${formatHm(schedule.startHour, schedule.startMinute)} – ${formatHm(schedule.endHour, schedule.endMinute)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Switch(
                                        checked = schedule.isEnabled,
                                        enabled = !(strictActive && activeNow && schedule.isEnabled),
                                        onCheckedChange = { onToggleSchedule(schedule, it) },
                                        modifier = Modifier.testTag("schedule_switch_${schedule.id}"),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${formatDaysMask(schedule.daysMask)}${if (activeNow) " • Active now" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row {
                                        IconButton(onClick = { editingSchedule = schedule }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit schedule")
                                        }
                                        if (!(strictActive && activeNow)) {
                                            IconButton(onClick = { onDeleteSchedule(schedule.id) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete schedule")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingSchedule?.let { target ->
        ScheduleEditorDialog(
            initial = target,
            onDismiss = { editingSchedule = null },
            onSave = { updated ->
                onSaveSchedule(updated)
                editingSchedule = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorDialog(
    initial: StudyScheduleEntity,
    onDismiss: () -> Unit,
    onSave: (StudyScheduleEntity) -> Unit,
) {
    var title by remember(initial) { mutableStateOf(initial.title) }
    var startHour by remember(initial) { mutableIntStateOf(initial.startHour) }
    var startMinute by remember(initial) { mutableIntStateOf(initial.startMinute) }
    var endHour by remember(initial) { mutableIntStateOf(initial.endHour) }
    var endMinute by remember(initial) { mutableIntStateOf(initial.endMinute) }
    var daysMask by remember(initial) { mutableIntStateOf(initial.daysMask) }
    var strict by remember(initial) { mutableStateOf(initial.strictModeEnabled) }

    val dayLabels = remember { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "New Study Schedule" else "Edit Study Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Schedule Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_title_input"),
                )

                TimeStepperRow(
                    label = "Start Time",
                    hour = startHour,
                    minute = startMinute,
                    onChange = { h, m ->
                        startHour = h
                        startMinute = m
                    },
                )

                TimeStepperRow(
                    label = "End Time",
                    hour = endHour,
                    minute = endMinute,
                    onChange = { h, m ->
                        endHour = h
                        endMinute = m
                    },
                )

                Text("Repeat Days", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    dayLabels.forEachIndexed { idx, day ->
                        val bit = 1 shl idx
                        val selected = (daysMask and bit) != 0
                        FilterChip(
                            selected = selected,
                            onClick = { daysMask = daysMask xor bit },
                            label = { Text(day) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Strict Mode during schedule", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = strict, onCheckedChange = { strict = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeMask = if (daysMask == 0) 0b1111111 else daysMask
                    onSave(
                        initial.copy(
                            title = title.trim().ifEmpty { "Study Block" },
                            startHour = startHour,
                            startMinute = startMinute,
                            endHour = endHour,
                            endMinute = endMinute,
                            daysMask = safeMask,
                            strictModeEnabled = strict,
                        )
                    )
                },
                modifier = Modifier.testTag("schedule_save_button"),
            ) {
                Text("Save Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun TimeStepperRow(
    label: String,
    hour: Int,
    minute: Int,
    onChange: (Int, Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val total = ((hour * 60 + minute) - 15 + 1440) % 1440
                    onChange(total / 60, total % 60)
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("-15m")
            }
            Text(
                text = formatHm(hour, minute),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            OutlinedButton(
                onClick = {
                    val total = (hour * 60 + minute + 15) % 1440
                    onChange(total / 60, total % 60)
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("+15m")
            }
        }
    }
}

private fun formatHm(hour: Int, minute: Int): String {
    val amPm = if (hour < 12) "AM" else "PM"
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format(Locale.getDefault(), "%d:%02d %s", h12, minute, amPm)
}

private fun formatDaysMask(mask: Int): String {
    if (mask == 0b1111111) return "Every day"
    if (mask == 0b0011111) return "Weekdays"
    if (mask == 0b1100000) return "Weekends"
    val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    return names.filterIndexed { idx, _ -> (mask and (1 shl idx)) != 0 }.joinToString(", ")
}

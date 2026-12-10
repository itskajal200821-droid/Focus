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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.prefs.EmergencyExitType
import com.example.system.PermissionStatusHelper
import com.example.ui.components.EmergencyExitChallengeDialog
import com.example.ui.components.StatusPillRow
import com.example.ui.viewmodel.FocusUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StrictModeScreen(
    state: FocusUiState,
    onActivateStrictMode: (Int) -> Unit,
    onEmergencyUnlock: () -> Unit,
    onUpdateEmergencyConfig: (EmergencyExitType, Int, String) -> Unit,
) {
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    val strictUntil = state.settings.strictModeActiveUntilMillis
    val isStrictActive = strictUntil > now
    val remainingMin = ((strictUntil - now) / 60_000L).toInt().coerceAtLeast(1)

    var selectedExitType by remember(state.settings.emergencyExitType) {
        mutableStateOf(state.settings.emergencyExitType)
    }
    var cooldownSec by remember(state.settings.emergencyCooldownSeconds) {
        mutableIntStateOf(state.settings.emergencyCooldownSeconds)
    }
    var phrase by remember(state.settings.emergencyPhrase) {
        mutableStateOf(state.settings.emergencyPhrase)
    }
    var showEmergencyDialog by remember { mutableStateOf(false) }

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
                    text = "Strict Mode & Reliability",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "Prevent impulsive cancellations and keep blocking reliable after reboot",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isStrictActive) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                ),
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (isStrictActive) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (isStrictActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = if (isStrictActive) "Strict Mode Locked (${remainingMin}m left)" else "Strict Mode Inactive",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Locks your current blocked apps, schedules, and active strict sessions against casual disabling.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (!isStrictActive) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(30 to "30 min", 60 to "1 hour", 120 to "2 hours", 240 to "4 hours").forEach { (mins, label) ->
                                Button(
                                    onClick = { onActivateStrictMode(mins) },
                                    modifier = Modifier.testTag("strict_activate_${mins}m"),
                                ) {
                                    Text("Lock $label")
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showEmergencyDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("strict_emergency_exit_button"),
                        ) {
                            Text("Use Emergency Exit Challenge")
                        }
                    }
                }
            }
        }

        // Emergency Exit Customization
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
                    Text(
                        text = "Emergency Exit Option",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        EmergencyExitType.entries.forEach { type ->
                            FilterChip(
                                selected = selectedExitType == type,
                                onClick = { selectedExitType = type },
                                label = { Text(type.label) },
                                modifier = Modifier.testTag("emergency_type_${type.name}"),
                            )
                        }
                    }
                    Text(
                        text = selectedExitType.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (selectedExitType == EmergencyExitType.COOLDOWN) {
                        Text("Cooldown Wait: ${cooldownSec}s", style = MaterialTheme.typography.titleSmall)
                        Slider(
                            value = cooldownSec.toFloat(),
                            onValueChange = { cooldownSec = ((it / 5f).roundToInt() * 5).coerceIn(10, 180) },
                            valueRange = 10f..180f,
                        )
                    } else if (selectedExitType == EmergencyExitType.PHRASE) {
                        OutlinedTextField(
                            value = phrase,
                            onValueChange = { phrase = it },
                            label = { Text("Commitment Phrase") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Button(
                        onClick = { onUpdateEmergencyConfig(selectedExitType, cooldownSec, phrase) },
                        enabled = !isStrictActive,
                        modifier = Modifier.testTag("strict_save_emergency_button"),
                    ) {
                        Text(if (isStrictActive) "Locked while Strict Mode is active" else "Save Emergency Option")
                    }
                }
            }
        }

        // Background, Battery Optimization & Reboot Reliability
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
                    Text(
                        text = "Background & Reboot Reliability",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    StatusPillRow(
                        label = "Accessibility Guard",
                        detail = if (state.systemHealth.accessibilityEnabled) "Active and monitoring" else "Needs enabling in System Settings",
                        isHealthy = state.systemHealth.accessibilityEnabled,
                        actionLabel = "Enable",
                        onActionClick = { PermissionStatusHelper.openAccessibilitySettings(context) },
                        testTag = "strict_accessibility_button",
                    )
                    StatusPillRow(
                        label = "Battery Optimization",
                        detail = if (state.systemHealth.batteryOptimizationIgnored) {
                            "Unrestricted background operation"
                        } else {
                            "Set FocusLock to Unrestricted to prevent OEM killing"
                        },
                        isHealthy = state.systemHealth.batteryOptimizationIgnored,
                        actionLabel = "Optimize",
                        onActionClick = { PermissionStatusHelper.openBatteryOptimizationSettings(context) },
                        testTag = "strict_battery_button",
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Reboot Recovery Enabled: Study schedules, blocked apps, active Strict Mode timestamps, and running timers are persisted locally and restored on BOOT_COMPLETED.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Android OS Transparency: Standard Android apps cannot permanently block a user from force-stopping or uninstalling an app in System Settings without Enterprise Device Owner privileges. FocusLock stays honest and never makes impossible claims.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

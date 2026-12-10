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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayDisabled
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import com.example.data.db.BlockedAppEntity
import com.example.data.db.DistractionRuleEntity
import com.example.ui.components.AppIconAvatar
import com.example.ui.viewmodel.FocusUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AppBlockingScreen(
    state: FocusUiState,
    onOpenAppSelection: () -> Unit,
    onUpdateAppRule: (BlockedAppEntity) -> Unit,
    onQuickTempBlock: (String, String, Int) -> Unit,
    onRemoveBlockedApp: (String) -> Unit,
    onToggleDistractionRule: (String, Boolean) -> Unit,
    onSetDistractionAction: (String, String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingRule by remember { mutableStateOf<BlockedAppEntity?>(null) }
    val installedIconMap = remember(state.installedApps) {
        state.installedApps.associate { it.packageName to it.iconBitmap }
    }
    val strictActive = state.settings.strictModeActiveUntilMillis > System.currentTimeMillis()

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
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "App & Feed Blocking",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = if (strictActive) {
                            "Strict Mode active: loosening blocks is locked"
                        } else {
                            "Set permanent locks, timed blocks, daily limits & Shorts filters"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (strictActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = onOpenAppSelection,
                    modifier = Modifier.testTag("blocking_add_apps_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Apps")
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Apps (${state.blockedApps.size})") },
                    modifier = Modifier.testTag("blocking_tab_apps"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Shorts & Reels") },
                    modifier = Modifier.testTag("blocking_tab_reels"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
                if (state.blockedApps.isEmpty()) {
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
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(42.dp),
                            )
                            Text(
                                text = "No apps in your block list yet",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Select any installed app to set permanent blocks, temporary cooldowns, daily usage limits, or custom motivational messages.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(onClick = onOpenAppSelection) {
                                Text("Select Installed Apps")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        items(state.blockedApps, key = { it.packageName }) { rule ->
                            val now = System.currentTimeMillis()
                            val tempRemainingMin = if (rule.tempBlockUntilMillis > now) {
                                ((rule.tempBlockUntilMillis - now) / 60_000L).toInt().coerceAtLeast(1)
                            } else 0

                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        AppIconAvatar(
                                            appName = rule.appName,
                                            bitmap = installedIconMap[rule.packageName],
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rule.appName,
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                            val statusParts = buildList {
                                                if (rule.isPermanentlyBlocked) add("Always Blocked")
                                                if (tempRemainingMin > 0) add("Locked ${tempRemainingMin}m")
                                                if (rule.dailyLimitMinutes > 0) add("Limit ${rule.dailyLimitMinutes}m/day")
                                                if (rule.blockDuringStudySchedule) add("Study Hours")
                                                if (rule.blockDuringDeepFocus) add("Deep Focus")
                                            }
                                            Text(
                                                text = statusParts.joinToString(" • ").ifEmpty { "Managed" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        IconButton(
                                            onClick = { editingRule = rule },
                                            modifier = Modifier.testTag("edit_block_rule_${rule.packageName}"),
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ${rule.appName} rules")
                                        }
                                        if (!strictActive) {
                                            IconButton(
                                                onClick = { onRemoveBlockedApp(rule.packageName) },
                                                modifier = Modifier.testTag("remove_block_rule_${rule.packageName}"),
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove ${rule.appName}")
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = "Permanent Block",
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                        Switch(
                                            checked = rule.isPermanentlyBlocked,
                                            enabled = !strictActive || !rule.isPermanentlyBlocked,
                                            onCheckedChange = { checked ->
                                                onUpdateAppRule(rule.copy(isPermanentlyBlocked = checked))
                                            },
                                            modifier = Modifier.testTag("perm_block_switch_${rule.packageName}"),
                                        )
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        listOf(15, 30, 60).forEach { mins ->
                                            AssistChip(
                                                onClick = { onQuickTempBlock(rule.packageName, rule.appName, mins) },
                                                label = { Text("Lock ${mins}m") },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.Timer,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                },
                                            )
                                        }
                                        if (tempRemainingMin > 0 && !strictActive) {
                                            AssistChip(
                                                onClick = { onQuickTempBlock(rule.packageName, rule.appName, 0) },
                                                label = { Text("Clear Temp") },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.School,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Educational YouTube videos remain playable. FocusLock targets short-form feeds (Shorts, Reels, Spotlight) via Accessibility view inspection.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    items(state.distractionRules, key = { it.platformKey }) { rule ->
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayDisabled,
                                        contentDescription = null,
                                        tint = if (rule.isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rule.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "${rule.sectionLabel} • ${rule.blocksToday} blocked",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Switch(
                                        checked = rule.isEnabled,
                                        onCheckedChange = { enabled ->
                                            onToggleDistractionRule(rule.platformKey, enabled)
                                        },
                                        modifier = Modifier.testTag("distraction_switch_${rule.platformKey}"),
                                    )
                                }

                                Text(
                                    text = rule.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Action:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FilterChip(
                                        selected = rule.actionMode == DistractionRuleEntity.ACTION_NAVIGATE_BACK,
                                        onClick = {
                                            onSetDistractionAction(
                                                rule.platformKey,
                                                DistractionRuleEntity.ACTION_NAVIGATE_BACK,
                                            )
                                        },
                                        label = { Text("Step Back") },
                                    )
                                    FilterChip(
                                        selected = rule.actionMode == DistractionRuleEntity.ACTION_SHOW_OVERLAY,
                                        onClick = {
                                            onSetDistractionAction(
                                                rule.platformKey,
                                                DistractionRuleEntity.ACTION_SHOW_OVERLAY,
                                            )
                                        },
                                        label = { Text("Focus Shield") },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingRule?.let { target ->
        EditBlockedAppDialog(
            rule = target,
            strictActive = strictActive,
            onDismiss = { editingRule = null },
            onSave = { updated ->
                onUpdateAppRule(updated)
                editingRule = null
            },
        )
    }
}

@Composable
private fun EditBlockedAppDialog(
    rule: BlockedAppEntity,
    strictActive: Boolean,
    onDismiss: () -> Unit,
    onSave: (BlockedAppEntity) -> Unit,
) {
    var limitMinutes by remember(rule) { mutableIntStateOf(rule.dailyLimitMinutes) }
    var customMessage by remember(rule) { mutableStateOf(rule.customBlockMessage) }
    var blockStudy by remember(rule) { mutableStateOf(rule.blockDuringStudySchedule) }
    var blockDeepFocus by remember(rule) { mutableStateOf(rule.blockDuringDeepFocus) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${rule.appName} Rules") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (limitMinutes == 0) {
                        "Daily Usage Limit: Off"
                    } else {
                        "Daily Usage Limit: ${limitMinutes}m per day"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                Slider(
                    value = limitMinutes.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(0, 240)
                        if (!strictActive || rule.dailyLimitMinutes == 0 || snapped <= rule.dailyLimitMinutes) {
                            limitMinutes = snapped
                        }
                    },
                    valueRange = 0f..240f,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Block during Study Schedules", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = blockStudy,
                        onCheckedChange = { if (!strictActive || it) blockStudy = it },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Block during Deep Focus", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = blockDeepFocus,
                        onCheckedChange = { if (!strictActive || it) blockDeepFocus = it },
                    )
                }
                OutlinedTextField(
                    value = customMessage,
                    onValueChange = { customMessage = it },
                    label = { Text("Custom blocking message (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        rule.copy(
                            dailyLimitMinutes = limitMinutes,
                            customBlockMessage = customMessage.trim(),
                            blockDuringStudySchedule = blockStudy,
                            blockDuringDeepFocus = blockDeepFocus,
                        )
                    )
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

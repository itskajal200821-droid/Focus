package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.system.PermissionStatusHelper
import com.example.ui.components.AppIconAvatar
import com.example.ui.components.MetricPillCard
import com.example.ui.components.WeeklyScreenTimeChart
import com.example.ui.components.formatMinutesCompact
import com.example.ui.viewmodel.FocusUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenTimeStatsScreen(
    state: FocusUiState,
    onRefreshStats: () -> Unit,
) {
    val context = LocalContext.current
    var rangeTab by remember { mutableIntStateOf(0) } // 0 = Today, 1 = Weekly
    val iconMap = remember(state.installedApps) {
        state.installedApps.associate { it.packageName to it.iconBitmap }
    }

    val report = state.usageReport
    val displayedApps = if (rangeTab == 0) report.topAppsToday else report.weeklyApps
    val totalRangeSeconds = displayedApps.sumOf { it.totalSeconds }.coerceAtLeast(1L)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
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
                        text = "Screen-Time Insights",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Live device telemetry via Android UsageStatsManager",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onRefreshStats,
                    modifier = Modifier.testTag("stats_refresh_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh usage stats")
                }
            }
        }

        if (!report.hasPermission) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.QueryStats, contentDescription = null)
                            Text("Usage Access Permission Needed", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "FocusLock reads screen time, app open counts, and daily limits directly from Android's UsageStatsManager. All statistics remain strictly on your device.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = { PermissionStatusHelper.openUsageAccessSettings(context) },
                            modifier = Modifier.testTag("stats_grant_usage_button"),
                        ) {
                            Text("Grant Usage Access")
                        }
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MetricPillCard(
                        title = "Today",
                        value = formatMinutesCompact(report.todayTotalMinutes),
                        subtitle = "${report.todayTotalOpens} app opens",
                        icon = Icons.Rounded.TouchApp,
                        modifier = Modifier.weight(1f),
                    )
                    MetricPillCard(
                        title = "Weekly",
                        value = formatMinutesCompact(report.weeklyTotalMinutes),
                        subtitle = "Avg ${formatMinutesCompact(report.weeklyAverageMinutes)}/day",
                        icon = Icons.Rounded.CalendarViewWeek,
                        modifier = Modifier.weight(1f),
                        accent = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }

            if (report.dailyChartPoints.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "7-Day Screen Time Trend",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            WeeklyScreenTimeChart(points = report.dailyChartPoints)
                        }
                    }
                }
            }

            item {
                PrimaryTabRow(
                    selectedTabIndex = rangeTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                ) {
                    Tab(
                        selected = rangeTab == 0,
                        onClick = { rangeTab = 0 },
                        text = { Text("Today (${report.topAppsToday.size})") },
                    )
                    Tab(
                        selected = rangeTab == 1,
                        onClick = { rangeTab = 1 },
                        text = { Text("7 Days (${report.weeklyApps.size})") },
                    )
                }
            }

            if (state.isLoadingUsage && displayedApps.isEmpty()) {
                item {
                    CircularProgressIndicator(modifier = Modifier.padding(24.dp))
                }
            } else if (displayedApps.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp),
                    ) {
                        Text(
                            text = "No foreground app usage recorded for this window yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            } else {
                items(displayedApps.take(25), key = { "${rangeTab}_${it.packageName}" }) { item ->
                    val share = (item.totalSeconds.toFloat() / totalRangeSeconds.toFloat()).coerceIn(0f, 1f)
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AppIconAvatar(
                                    appName = item.appName,
                                    bitmap = iconMap[item.packageName],
                                    size = 40.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.appName,
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "${item.openCount} opens",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = formatMinutesCompact(item.totalMinutes),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { share },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                            )
                        }
                    }
                }
            }
        }

        if (state.recentBlockEvents.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Interventions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .padding(top = 6.dp),
                )
            }
            items(state.recentBlockEvents.take(10), key = { it.id }) { ev ->
                val fmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Rounded.LockClock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ev.appName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                ev.reasonType.replace('_', ' '),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            fmt.format(Date(ev.timestampMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

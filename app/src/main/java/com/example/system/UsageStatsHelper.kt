package com.example.system

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.example.data.repository.FocusRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AppUsageInfo(
    val packageName: String,
    val appName: String,
    val totalMinutes: Int,
    val totalSeconds: Long,
    val openCount: Int,
    val lastUsedMillis: Long,
)

data class DayScreenTimePoint(
    val dayLabel: String,
    val epochDay: Long,
    val totalMinutes: Int,
)

data class UsageReportSnapshot(
    val hasPermission: Boolean,
    val todayTotalMinutes: Int,
    val todayTotalOpens: Int,
    val weeklyTotalMinutes: Int,
    val weeklyAverageMinutes: Int,
    val topAppsToday: List<AppUsageInfo>,
    val weeklyApps: List<AppUsageInfo>,
    val dailyChartPoints: List<DayScreenTimePoint>,
)

class UsageStatsHelper(
    private val context: Context,
    private val appCatalogHelper: AppCatalogHelper,
) {
    private val usageStatsManager: UsageStatsManager?
        get() = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun getPackageTodayMinutes(packageName: String): Int = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) return@withContext 0
        val now = System.currentTimeMillis()
        val startOfDay = FocusRepository.startOfTodayMillis(now)
        val aggregated = aggregateFromEvents(startOfDay, now)
        val seconds = aggregated[packageName]?.totalSeconds ?: 0L
        if (seconds > 0L) {
            return@withContext (seconds / 60L).toInt()
        }
        val stats = usageStatsManager?.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startOfDay,
            now,
        ).orEmpty()
        val millis = stats.filter { it.packageName == packageName }.sumOf { it.totalTimeInForeground }
        (millis / 60_000L).toInt()
    }

    suspend fun loadUsageReport(): UsageReportSnapshot = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) {
            return@withContext UsageReportSnapshot(
                hasPermission = false,
                todayTotalMinutes = 0,
                todayTotalOpens = 0,
                weeklyTotalMinutes = 0,
                weeklyAverageMinutes = 0,
                topAppsToday = emptyList(),
                weeklyApps = emptyList(),
                dailyChartPoints = emptyList(),
            )
        }

        val now = System.currentTimeMillis()
        val startOfToday = FocusRepository.startOfTodayMillis(now)
        val appNames = appCatalogHelper.getInstalledAppNameMap()

        val todayMap = aggregateFromEvents(startOfToday, now)
        val todayApps = todayMap.values
            .filter { it.packageName != context.packageName }
            .map { acc ->
                AppUsageInfo(
                    packageName = acc.packageName,
                    appName = appNames[acc.packageName] ?: fallbackAppName(acc.packageName),
                    totalMinutes = (acc.totalSeconds / 60L).toInt(),
                    totalSeconds = acc.totalSeconds,
                    openCount = acc.openCount,
                    lastUsedMillis = acc.lastUsedMillis,
                )
            }
            .filter { it.totalSeconds > 0L || it.openCount > 0 }
            .sortedByDescending { it.totalSeconds }

        val dailyPoints = mutableListOf<DayScreenTimePoint>()
        val weeklyAppAccumulators = mutableMapOf<String, MutableUsageAcc>()
        val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())

        for (daysAgo in 6 downTo 0) {
            val dayStart = Calendar.getInstance().apply {
                timeInMillis = startOfToday
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }.timeInMillis
            val dayEnd = if (daysAgo == 0) now else dayStart + 86_400_000L - 1L
            val dayMap = if (daysAgo == 0) todayMap else aggregateFromEvents(dayStart, dayEnd)

            var daySeconds = 0L
            for ((pkg, acc) in dayMap) {
                if (pkg == context.packageName) continue
                daySeconds += acc.totalSeconds
                val wAcc = weeklyAppAccumulators.getOrPut(pkg) { MutableUsageAcc(pkg) }
                wAcc.totalSeconds += acc.totalSeconds
                wAcc.openCount += acc.openCount
                wAcc.lastUsedMillis = maxOf(wAcc.lastUsedMillis, acc.lastUsedMillis)
            }

            dailyPoints.add(
                DayScreenTimePoint(
                    dayLabel = dayFmt.format(Date(dayStart)),
                    epochDay = FocusRepository.currentEpochDay(dayStart),
                    totalMinutes = (daySeconds / 60L).toInt(),
                )
            )
        }

        val weeklyApps = weeklyAppAccumulators.values
            .map { acc ->
                AppUsageInfo(
                    packageName = acc.packageName,
                    appName = appNames[acc.packageName] ?: fallbackAppName(acc.packageName),
                    totalMinutes = (acc.totalSeconds / 60L).toInt(),
                    totalSeconds = acc.totalSeconds,
                    openCount = acc.openCount,
                    lastUsedMillis = acc.lastUsedMillis,
                )
            }
            .filter { it.totalSeconds > 0L }
            .sortedByDescending { it.totalSeconds }

        val todayTotalMinutes = (todayApps.sumOf { it.totalSeconds } / 60L).toInt()
        val todayTotalOpens = todayApps.sumOf { it.openCount }
        val weeklyTotalMinutes = dailyPoints.sumOf { it.totalMinutes }
        val nonZeroDays = dailyPoints.count { it.totalMinutes > 0 }.coerceAtLeast(1)

        UsageReportSnapshot(
            hasPermission = true,
            todayTotalMinutes = todayTotalMinutes,
            todayTotalOpens = todayTotalOpens,
            weeklyTotalMinutes = weeklyTotalMinutes,
            weeklyAverageMinutes = weeklyTotalMinutes / nonZeroDays,
            topAppsToday = todayApps,
            weeklyApps = weeklyApps,
            dailyChartPoints = dailyPoints,
        )
    }

    private data class MutableUsageAcc(
        val packageName: String,
        var totalSeconds: Long = 0L,
        var openCount: Int = 0,
        var lastUsedMillis: Long = 0L,
        var activeStartMillis: Long = 0L,
    )

    private fun aggregateFromEvents(startMillis: Long, endMillis: Long): Map<String, MutableUsageAcc> {
        val manager = usageStatsManager ?: return emptyMap()
        val result = mutableMapOf<String, MutableUsageAcc>()
        val events = runCatching { manager.queryEvents(startMillis, endMillis) }.getOrNull()
        val event = UsageEvents.Event()

        val resumeType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }
        val pauseType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_PAUSED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_BACKGROUND
        }

        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val acc = result.getOrPut(pkg) { MutableUsageAcc(pkg) }
            when (event.eventType) {
                resumeType -> {
                    acc.openCount += 1
                    acc.activeStartMillis = event.timeStamp
                    acc.lastUsedMillis = maxOf(acc.lastUsedMillis, event.timeStamp)
                }
                pauseType -> {
                    if (acc.activeStartMillis > 0L && event.timeStamp >= acc.activeStartMillis) {
                        acc.totalSeconds += (event.timeStamp - acc.activeStartMillis) / 1000L
                    }
                    acc.activeStartMillis = 0L
                    acc.lastUsedMillis = maxOf(acc.lastUsedMillis, event.timeStamp)
                }
            }
        }

        val nowCap = minOf(endMillis, System.currentTimeMillis())
        for (acc in result.values) {
            if (acc.activeStartMillis > 0L && nowCap >= acc.activeStartMillis) {
                // Cap single unclosed active event at 30 minutes to avoid stale overnight inflation
                val deltaSec = ((nowCap - acc.activeStartMillis) / 1000L).coerceAtMost(1800L)
                acc.totalSeconds += deltaSec
                acc.activeStartMillis = 0L
            }
        }

        if (result.isEmpty()) {
            val stats = runCatching {
                manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMillis, endMillis)
            }.getOrNull().orEmpty()
            for (stat in stats) {
                if (stat.totalTimeInForeground > 0L) {
                    val acc = result.getOrPut(stat.packageName) { MutableUsageAcc(stat.packageName) }
                    acc.totalSeconds += stat.totalTimeInForeground / 1000L
                    acc.lastUsedMillis = maxOf(acc.lastUsedMillis, stat.lastTimeUsed)
                }
            }
        }

        return result
    }

    private fun fallbackAppName(packageName: String): String {
        val tail = packageName.substringAfterLast('.')
        return tail.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }
}

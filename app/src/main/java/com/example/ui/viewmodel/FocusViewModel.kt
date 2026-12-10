package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FocusLockApp
import com.example.data.db.BlockEventEntity
import com.example.data.db.BlockedAppEntity
import com.example.data.db.DistractionRuleEntity
import com.example.data.db.FocusSessionEntity
import com.example.data.db.StudyScheduleEntity
import com.example.data.prefs.AccentTheme
import com.example.data.prefs.EmergencyExitType
import com.example.data.prefs.ThemeMode
import com.example.data.prefs.UserSettings
import com.example.data.repository.FocusRepository
import com.example.system.FocusTimerService
import com.example.system.InstalledAppInfo
import com.example.system.LiveTimerState
import com.example.system.PermissionStatusHelper
import com.example.system.SystemHealthStatus
import com.example.system.UsageReportSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FocusUiState(
    val settings: UserSettings = UserSettings(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val blockedApps: List<BlockedAppEntity> = emptyList(),
    val distractionRules: List<DistractionRuleEntity> = emptyList(),
    val studySchedules: List<StudyScheduleEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val recentBlockEvents: List<BlockEventEntity> = emptyList(),
    val totalFocusedMinutes: Int = 0,
    val todayFocusedMinutes: Int = 0,
    val usageReport: UsageReportSnapshot = UsageReportSnapshot(
        hasPermission = false,
        todayTotalMinutes = 0,
        todayTotalOpens = 0,
        weeklyTotalMinutes = 0,
        weeklyAverageMinutes = 0,
        topAppsToday = emptyList(),
        weeklyApps = emptyList(),
        dailyChartPoints = emptyList(),
    ),
    val systemHealth: SystemHealthStatus = SystemHealthStatus(
        usageAccessGranted = false,
        accessibilityEnabled = false,
        notificationsGranted = false,
        batteryOptimizationIgnored = false,
    ),
    val timerState: LiveTimerState = LiveTimerState(),
    val isLoadingApps: Boolean = false,
    val isLoadingUsage: Boolean = false,
    val statusBannerMessage: String? = null,
)

class FocusViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FocusLockApp
    private val repo = app.focusRepository
    private val prefs = app.preferencesRepository

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _usageReport = MutableStateFlow(
        UsageReportSnapshot(
            hasPermission = false,
            todayTotalMinutes = 0,
            todayTotalOpens = 0,
            weeklyTotalMinutes = 0,
            weeklyAverageMinutes = 0,
            topAppsToday = emptyList(),
            weeklyApps = emptyList(),
            dailyChartPoints = emptyList(),
        )
    )
    private val _systemHealth = MutableStateFlow(
        PermissionStatusHelper.inspect(app, app.usageStatsHelper, app.notificationHelper)
    )
    private val _isLoadingApps = MutableStateFlow(false)
    private val _isLoadingUsage = MutableStateFlow(false)
    private val _bannerMessage = MutableStateFlow<String?>(null)

    private val databaseFlows = combine(
        repo.settings,
        repo.blockedApps,
        repo.distractionRules,
        repo.studySchedules,
        repo.focusSessions,
    ) { settings, blocked, rules, schedules, sessions ->
        DatabaseBundle(settings, blocked, rules, schedules, sessions)
    }

    private val extraFlows = combine(
        repo.recentBlockEvents,
        repo.totalFocusedMinutes,
        _installedApps,
        _usageReport,
        _systemHealth,
    ) { events, totalMin, installed, usage, health ->
        ExtraBundle(events, totalMin, installed, usage, health)
    }

    private val uiFlags = combine(
        FocusTimerService.timerState,
        _isLoadingApps,
        _isLoadingUsage,
        _bannerMessage,
    ) { timer, loadingApps, loadingUsage, banner ->
        UiFlagBundle(timer, loadingApps, loadingUsage, banner)
    }

    val uiState: StateFlow<FocusUiState> = combine(
        databaseFlows,
        extraFlows,
        uiFlags,
    ) { db, extra, flags ->
        FocusTimerService.syncSnapshotIntoState(db.settings.activeTimer)
        val startOfToday = FocusRepository.startOfTodayMillis()
        val todayFocus = db.sessions
            .filter { it.mode != "BREAK" && it.startedAtMillis >= startOfToday }
            .sumOf { it.actualMinutes }

        FocusUiState(
            settings = db.settings,
            installedApps = extra.installedApps,
            blockedApps = db.blockedApps,
            distractionRules = db.distractionRules,
            studySchedules = db.studySchedules,
            focusSessions = db.sessions,
            recentBlockEvents = extra.events,
            totalFocusedMinutes = extra.totalFocusedMinutes,
            todayFocusedMinutes = todayFocus,
            usageReport = extra.usageReport,
            systemHealth = extra.health,
            timerState = flags.timerState,
            isLoadingApps = flags.loadingApps,
            isLoadingUsage = flags.loadingUsage,
            statusBannerMessage = flags.banner,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FocusUiState(),
    )

    init {
        refreshAll()
        viewModelScope.launch {
            val snap = prefs.getSnapshot()
            if (snap.activeTimer.isRunning && !FocusTimerService.timerState.value.isRunning) {
                FocusTimerService.restoreTimer(app)
            }
        }
    }

    fun refreshAll() {
        refreshPermissions()
        loadInstalledApps()
        refreshUsageStats()
    }

    fun refreshPermissions() {
        _systemHealth.value = PermissionStatusHelper.inspect(
            app,
            app.usageStatsHelper,
            app.notificationHelper,
        )
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            runCatching { app.appCatalogHelper.loadLaunchableApps() }
                .onSuccess { _installedApps.value = it }
            _isLoadingApps.value = false
        }
    }

    fun refreshUsageStats() {
        viewModelScope.launch {
            _isLoadingUsage.value = true
            runCatching { app.usageStatsHelper.loadUsageReport() }
                .onSuccess { _usageReport.value = it }
            _isLoadingUsage.value = false
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            prefs.setOnboardingCompleted(true)
        }
    }

    fun dismissBanner() {
        _bannerMessage.value = null
        FocusTimerService.clearCompletedMessage()
    }

    fun toggleAppInBlockList(appInfo: InstalledAppInfo, selected: Boolean) {
        viewModelScope.launch {
            val existing = uiState.value.blockedApps.firstOrNull { it.packageName == appInfo.packageName }
            if (selected) {
                if (existing == null) {
                    repo.upsertBlockedApp(
                        BlockedAppEntity(
                            packageName = appInfo.packageName,
                            appName = appInfo.appName,
                            isPermanentlyBlocked = false,
                            blockDuringStudySchedule = true,
                            blockDuringDeepFocus = true,
                        )
                    )
                }
            } else {
                repo.removeBlockedApp(appInfo.packageName)
            }
        }
    }

    fun updateAppBlockingRule(entity: BlockedAppEntity) {
        viewModelScope.launch {
            repo.upsertBlockedApp(entity.copy(updatedAtMillis = System.currentTimeMillis()))
        }
    }

    fun applyQuickTempBlock(packageName: String, appName: String, durationMinutes: Int) {
        viewModelScope.launch {
            val existing = uiState.value.blockedApps.firstOrNull { it.packageName == packageName }
                ?: BlockedAppEntity(packageName = packageName, appName = appName)
            val until = if (durationMinutes > 0) {
                System.currentTimeMillis() + durationMinutes * 60_000L
            } else 0L
            repo.upsertBlockedApp(
                existing.copy(
                    tempBlockUntilMillis = until,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            )
            _bannerMessage.value = if (durationMinutes > 0) {
                "$appName locked for ${durationMinutes}m"
            } else {
                "Temporary lock cleared for $appName"
            }
        }
    }

    fun setDistractionRuleEnabled(key: String, enabled: Boolean) {
        viewModelScope.launch {
            repo.setDistractionRuleEnabled(key, enabled)
        }
    }

    fun setDistractionRuleAction(key: String, actionMode: String) {
        viewModelScope.launch {
            repo.setDistractionRuleAction(key, actionMode)
        }
    }

    fun saveStudySchedule(schedule: StudyScheduleEntity) {
        viewModelScope.launch {
            repo.upsertSchedule(schedule)
            _bannerMessage.value = "Saved schedule \"${schedule.title}\""
        }
    }

    fun toggleScheduleEnabled(schedule: StudyScheduleEntity, enabled: Boolean) {
        viewModelScope.launch {
            repo.upsertSchedule(schedule.copy(isEnabled = enabled))
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            repo.deleteSchedule(id)
        }
    }

    fun startFocusTimer(mode: String, minutes: Int, label: String, strict: Boolean) {
        FocusTimerService.startTimer(app, mode, minutes, label, strict)
    }

    fun pauseFocusTimer() {
        FocusTimerService.pauseTimer(app)
    }

    fun resumeFocusTimer() {
        FocusTimerService.resumeTimer(app)
    }

    fun stopFocusTimer() {
        FocusTimerService.stopTimer(app)
    }

    fun updatePomodoroDurations(workMinutes: Int, breakMinutes: Int) {
        viewModelScope.launch {
            prefs.setPomodoroDurations(workMinutes, breakMinutes)
        }
    }

    fun activateStrictMode(durationMinutes: Int) {
        viewModelScope.launch {
            val until = System.currentTimeMillis() + durationMinutes * 60_000L
            prefs.setStrictModeUntil(until)
            _bannerMessage.value = "Strict Mode locked for ${durationMinutes}m"
        }
    }

    fun unlockStrictModeEmergency() {
        viewModelScope.launch {
            prefs.recordEmergencyExit(FocusRepository.currentEpochDay())
            prefs.setStrictModeUntil(0L)
            if (uiState.value.timerState.isRunning && uiState.value.timerState.strictMode) {
                FocusTimerService.stopTimer(app)
            }
            _bannerMessage.value = "Strict Mode unlocked via emergency exit"
        }
    }

    fun updateEmergencyExitConfig(type: EmergencyExitType, cooldownSec: Int, phrase: String) {
        viewModelScope.launch {
            prefs.setEmergencyExitConfig(type, cooldownSec, phrase)
            _bannerMessage.value = "Emergency exit challenge updated"
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setAccentTheme(theme: AccentTheme) {
        viewModelScope.launch { prefs.setAccentTheme(theme) }
    }

    fun setDailyStudyGoal(minutes: Int) {
        viewModelScope.launch { prefs.setDailyStudyGoalMinutes(minutes) }
    }

    fun setGlobalBlockMessage(message: String) {
        viewModelScope.launch {
            prefs.setGlobalBlockMessage(message)
            _bannerMessage.value = "Block screen message saved"
        }
    }

    fun updateNotificationSettings(
        studyReminders: Boolean,
        breakReminders: Boolean,
        dailyReport: Boolean,
        usageAlerts: Boolean,
        achievements: Boolean,
        studyHour: Int,
        studyMinute: Int,
        reportHour: Int,
        reportMinute: Int,
    ) {
        viewModelScope.launch {
            prefs.updateNotificationSettings(
                studyReminders = studyReminders,
                breakReminders = breakReminders,
                dailyReport = dailyReport,
                usageAlerts = usageAlerts,
                achievements = achievements,
                studyHour = studyHour,
                studyMinute = studyMinute,
                reportHour = reportHour,
                reportMinute = reportMinute,
            )
            app.alarmScheduler.syncAlarms(prefs.getSnapshot())
        }
    }

    fun clearLocalHistory() {
        viewModelScope.launch {
            repo.clearAllLocalHistory()
            _bannerMessage.value = "Local focus & block history cleared"
        }
    }

    private data class DatabaseBundle(
        val settings: UserSettings,
        val blockedApps: List<BlockedAppEntity>,
        val distractionRules: List<DistractionRuleEntity>,
        val studySchedules: List<StudyScheduleEntity>,
        val sessions: List<FocusSessionEntity>,
    )

    private data class ExtraBundle(
        val events: List<BlockEventEntity>,
        val totalFocusedMinutes: Int,
        val installedApps: List<InstalledAppInfo>,
        val usageReport: UsageReportSnapshot,
        val health: SystemHealthStatus,
    )

    private data class UiFlagBundle(
        val timerState: LiveTimerState,
        val loadingApps: Boolean,
        val loadingUsage: Boolean,
        val banner: String?,
    )
}

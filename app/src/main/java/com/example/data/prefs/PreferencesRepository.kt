package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "focuslock_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class AccentTheme(val label: String, val subtitle: String) {
    SAGE("Forest Sage", "Calm emerald & warm stone"),
    INDIGO("Deep Indigo", "Focused twilight & sky blue"),
    AMBER("Warm Amber", "Sunlit parchment & terracotta"),
    OCEAN("Nordic Teal", "Crisp cyan & slate"),
    DYNAMIC("Material You", "Follow device wallpaper colors"),
}

enum class EmergencyExitType(val label: String, val description: String) {
    COOLDOWN("Mindful Wait", "Wait out a calm countdown before exiting"),
    PHRASE("Reflection Phrase", "Type an intentional commitment phrase"),
    MATH("Mental Challenge", "Solve a quick arithmetic check"),
}

data class ActiveTimerSnapshot(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val mode: String = "POMODORO",
    val plannedMinutes: Int = 25,
    val endTimeMillis: Long = 0L,
    val pausedRemainingSeconds: Int = 0,
    val label: String = "Study Session",
    val strictMode: Boolean = false,
    val startedAtMillis: Long = 0L,
)

data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentTheme: AccentTheme = AccentTheme.SAGE,
    val dailyStudyGoalMinutes: Int = 120,
    val currentStreakDays: Int = 0,
    val lastGoalMetEpochDay: Long = -1L,
    val globalBlockMessage: String = "Take a breath. Protect your focus and return to what matters.",
    val strictModeActiveUntilMillis: Long = 0L,
    val emergencyExitType: EmergencyExitType = EmergencyExitType.COOLDOWN,
    val emergencyCooldownSeconds: Int = 30,
    val emergencyPhrase: String = "I choose to pause my focus session",
    val emergencyExitsUsedToday: Int = 0,
    val emergencyExitsEpochDay: Long = -1L,
    val notifyStudyReminders: Boolean = true,
    val notifyBreakReminders: Boolean = true,
    val notifyDailyReport: Boolean = true,
    val notifyUsageAlerts: Boolean = true,
    val notifyAchievements: Boolean = true,
    val studyReminderHour: Int = 9,
    val studyReminderMinute: Int = 0,
    val dailyReportHour: Int = 21,
    val dailyReportMinute: Int = 0,
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val activeTimer: ActiveTimerSnapshot = ActiveTimerSnapshot(),
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val DAILY_STUDY_GOAL_MINUTES = intPreferencesKey("daily_study_goal_minutes")
        val CURRENT_STREAK_DAYS = intPreferencesKey("current_streak_days")
        val LAST_GOAL_MET_EPOCH_DAY = longPreferencesKey("last_goal_met_epoch_day")
        val GLOBAL_BLOCK_MESSAGE = stringPreferencesKey("global_block_message")
        val STRICT_MODE_UNTIL = longPreferencesKey("strict_mode_until")
        val EMERGENCY_EXIT_TYPE = stringPreferencesKey("emergency_exit_type")
        val EMERGENCY_COOLDOWN_SEC = intPreferencesKey("emergency_cooldown_sec")
        val EMERGENCY_PHRASE = stringPreferencesKey("emergency_phrase")
        val EMERGENCY_EXITS_TODAY = intPreferencesKey("emergency_exits_today")
        val EMERGENCY_EXITS_DAY = longPreferencesKey("emergency_exits_day")
        val NOTIFY_STUDY = booleanPreferencesKey("notify_study")
        val NOTIFY_BREAK = booleanPreferencesKey("notify_break")
        val NOTIFY_DAILY_REPORT = booleanPreferencesKey("notify_daily_report")
        val NOTIFY_USAGE_ALERTS = booleanPreferencesKey("notify_usage_alerts")
        val NOTIFY_ACHIEVEMENTS = booleanPreferencesKey("notify_achievements")
        val STUDY_REMINDER_HOUR = intPreferencesKey("study_reminder_hour")
        val STUDY_REMINDER_MINUTE = intPreferencesKey("study_reminder_minute")
        val DAILY_REPORT_HOUR = intPreferencesKey("daily_report_hour")
        val DAILY_REPORT_MINUTE = intPreferencesKey("daily_report_minute")
        val POMODORO_WORK_MIN = intPreferencesKey("pomodoro_work_min")
        val POMODORO_BREAK_MIN = intPreferencesKey("pomodoro_break_min")

        val TIMER_RUNNING = booleanPreferencesKey("timer_running")
        val TIMER_PAUSED = booleanPreferencesKey("timer_paused")
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TIMER_PLANNED_MIN = intPreferencesKey("timer_planned_min")
        val TIMER_END_MILLIS = longPreferencesKey("timer_end_millis")
        val TIMER_PAUSED_REMAINING_SEC = intPreferencesKey("timer_paused_remaining_sec")
        val TIMER_LABEL = stringPreferencesKey("timer_label")
        val TIMER_STRICT = booleanPreferencesKey("timer_strict")
        val TIMER_STARTED_MILLIS = longPreferencesKey("timer_started_millis")

        val ALERTED_PACKAGES_DAY = longPreferencesKey("alerted_packages_day")
        val ALERTED_PACKAGES_SET = stringSetPreferencesKey("alerted_packages_set")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            accentTheme = runCatching {
                AccentTheme.valueOf(prefs[Keys.ACCENT_THEME] ?: AccentTheme.SAGE.name)
            }.getOrDefault(AccentTheme.SAGE),
            dailyStudyGoalMinutes = prefs[Keys.DAILY_STUDY_GOAL_MINUTES] ?: 120,
            currentStreakDays = prefs[Keys.CURRENT_STREAK_DAYS] ?: 0,
            lastGoalMetEpochDay = prefs[Keys.LAST_GOAL_MET_EPOCH_DAY] ?: -1L,
            globalBlockMessage = prefs[Keys.GLOBAL_BLOCK_MESSAGE]
                ?: "Take a breath. Protect your focus and return to what matters.",
            strictModeActiveUntilMillis = prefs[Keys.STRICT_MODE_UNTIL] ?: 0L,
            emergencyExitType = runCatching {
                EmergencyExitType.valueOf(
                    prefs[Keys.EMERGENCY_EXIT_TYPE] ?: EmergencyExitType.COOLDOWN.name
                )
            }.getOrDefault(EmergencyExitType.COOLDOWN),
            emergencyCooldownSeconds = prefs[Keys.EMERGENCY_COOLDOWN_SEC] ?: 30,
            emergencyPhrase = prefs[Keys.EMERGENCY_PHRASE]
                ?: "I choose to pause my focus session",
            emergencyExitsUsedToday = prefs[Keys.EMERGENCY_EXITS_TODAY] ?: 0,
            emergencyExitsEpochDay = prefs[Keys.EMERGENCY_EXITS_DAY] ?: -1L,
            notifyStudyReminders = prefs[Keys.NOTIFY_STUDY] ?: true,
            notifyBreakReminders = prefs[Keys.NOTIFY_BREAK] ?: true,
            notifyDailyReport = prefs[Keys.NOTIFY_DAILY_REPORT] ?: true,
            notifyUsageAlerts = prefs[Keys.NOTIFY_USAGE_ALERTS] ?: true,
            notifyAchievements = prefs[Keys.NOTIFY_ACHIEVEMENTS] ?: true,
            studyReminderHour = prefs[Keys.STUDY_REMINDER_HOUR] ?: 9,
            studyReminderMinute = prefs[Keys.STUDY_REMINDER_MINUTE] ?: 0,
            dailyReportHour = prefs[Keys.DAILY_REPORT_HOUR] ?: 21,
            dailyReportMinute = prefs[Keys.DAILY_REPORT_MINUTE] ?: 0,
            pomodoroWorkMinutes = prefs[Keys.POMODORO_WORK_MIN] ?: 25,
            pomodoroBreakMinutes = prefs[Keys.POMODORO_BREAK_MIN] ?: 5,
            activeTimer = ActiveTimerSnapshot(
                isRunning = prefs[Keys.TIMER_RUNNING] ?: false,
                isPaused = prefs[Keys.TIMER_PAUSED] ?: false,
                mode = prefs[Keys.TIMER_MODE] ?: "POMODORO",
                plannedMinutes = prefs[Keys.TIMER_PLANNED_MIN] ?: 25,
                endTimeMillis = prefs[Keys.TIMER_END_MILLIS] ?: 0L,
                pausedRemainingSeconds = prefs[Keys.TIMER_PAUSED_REMAINING_SEC] ?: 0,
                label = prefs[Keys.TIMER_LABEL] ?: "Study Session",
                strictMode = prefs[Keys.TIMER_STRICT] ?: false,
                startedAtMillis = prefs[Keys.TIMER_STARTED_MILLIS] ?: 0L,
            ),
        )
    }

    suspend fun getSnapshot(): UserSettings = settingsFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentTheme(theme: AccentTheme) {
        context.dataStore.edit { it[Keys.ACCENT_THEME] = theme.name }
    }

    suspend fun setDailyStudyGoalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DAILY_STUDY_GOAL_MINUTES] = minutes.coerceIn(15, 720) }
    }

    suspend fun setGlobalBlockMessage(message: String) {
        context.dataStore.edit {
            it[Keys.GLOBAL_BLOCK_MESSAGE] = message.trim().ifEmpty {
                "Take a breath. Protect your focus and return to what matters."
            }
        }
    }

    suspend fun setStrictModeUntil(untilMillis: Long) {
        context.dataStore.edit { it[Keys.STRICT_MODE_UNTIL] = untilMillis }
    }

    suspend fun setEmergencyExitConfig(type: EmergencyExitType, cooldownSeconds: Int, phrase: String) {
        context.dataStore.edit {
            it[Keys.EMERGENCY_EXIT_TYPE] = type.name
            it[Keys.EMERGENCY_COOLDOWN_SEC] = cooldownSeconds.coerceIn(10, 180)
            if (phrase.isNotBlank()) {
                it[Keys.EMERGENCY_PHRASE] = phrase.trim()
            }
        }
    }

    suspend fun recordEmergencyExit(epochDay: Long) {
        context.dataStore.edit { prefs ->
            val prevDay = prefs[Keys.EMERGENCY_EXITS_DAY] ?: -1L
            val prevCount = if (prevDay == epochDay) prefs[Keys.EMERGENCY_EXITS_TODAY] ?: 0 else 0
            prefs[Keys.EMERGENCY_EXITS_DAY] = epochDay
            prefs[Keys.EMERGENCY_EXITS_TODAY] = prevCount + 1
        }
    }

    suspend fun updateStreakIfGoalMet(epochDay: Long, todayFocusedMinutes: Int, goalMinutes: Int): Boolean {
        var achievedNewGoalToday = false
        if (todayFocusedMinutes < goalMinutes) return false
        context.dataStore.edit { prefs ->
            val lastDay = prefs[Keys.LAST_GOAL_MET_EPOCH_DAY] ?: -1L
            val currentStreak = prefs[Keys.CURRENT_STREAK_DAYS] ?: 0
            if (lastDay == epochDay) return@edit
            val newStreak = if (lastDay == epochDay - 1L) currentStreak + 1 else 1
            prefs[Keys.LAST_GOAL_MET_EPOCH_DAY] = epochDay
            prefs[Keys.CURRENT_STREAK_DAYS] = newStreak
            achievedNewGoalToday = true
        }
        return achievedNewGoalToday
    }

    suspend fun updateNotificationSettings(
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
        context.dataStore.edit {
            it[Keys.NOTIFY_STUDY] = studyReminders
            it[Keys.NOTIFY_BREAK] = breakReminders
            it[Keys.NOTIFY_DAILY_REPORT] = dailyReport
            it[Keys.NOTIFY_USAGE_ALERTS] = usageAlerts
            it[Keys.NOTIFY_ACHIEVEMENTS] = achievements
            it[Keys.STUDY_REMINDER_HOUR] = studyHour
            it[Keys.STUDY_REMINDER_MINUTE] = studyMinute
            it[Keys.DAILY_REPORT_HOUR] = reportHour
            it[Keys.DAILY_REPORT_MINUTE] = reportMinute
        }
    }

    suspend fun setPomodoroDurations(workMinutes: Int, breakMinutes: Int) {
        context.dataStore.edit {
            it[Keys.POMODORO_WORK_MIN] = workMinutes.coerceIn(5, 120)
            it[Keys.POMODORO_BREAK_MIN] = breakMinutes.coerceIn(1, 60)
        }
    }

    suspend fun saveActiveTimer(snapshot: ActiveTimerSnapshot) {
        context.dataStore.edit {
            it[Keys.TIMER_RUNNING] = snapshot.isRunning
            it[Keys.TIMER_PAUSED] = snapshot.isPaused
            it[Keys.TIMER_MODE] = snapshot.mode
            it[Keys.TIMER_PLANNED_MIN] = snapshot.plannedMinutes
            it[Keys.TIMER_END_MILLIS] = snapshot.endTimeMillis
            it[Keys.TIMER_PAUSED_REMAINING_SEC] = snapshot.pausedRemainingSeconds
            it[Keys.TIMER_LABEL] = snapshot.label
            it[Keys.TIMER_STRICT] = snapshot.strictMode
            it[Keys.TIMER_STARTED_MILLIS] = snapshot.startedAtMillis
        }
    }

    suspend fun clearActiveTimer() {
        saveActiveTimer(ActiveTimerSnapshot())
    }

    suspend fun markPackageAlerted(epochDay: Long, alertKey: String): Boolean {
        var newlyMarked = false
        context.dataStore.edit { prefs ->
            val savedDay = prefs[Keys.ALERTED_PACKAGES_DAY] ?: -1L
            val existing = if (savedDay == epochDay) {
                prefs[Keys.ALERTED_PACKAGES_SET] ?: emptySet()
            } else {
                emptySet()
            }
            if (!existing.contains(alertKey)) {
                prefs[Keys.ALERTED_PACKAGES_DAY] = epochDay
                prefs[Keys.ALERTED_PACKAGES_SET] = existing + alertKey
                newlyMarked = true
            }
        }
        return newlyMarked
    }
}

package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_apps")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isPermanentlyBlocked: Boolean = false,
    val tempBlockUntilMillis: Long = 0L,
    val dailyLimitMinutes: Int = 0, // 0 = no daily limit
    val customBlockMessage: String = "",
    val blockDuringStudySchedule: Boolean = true,
    val blockDuringDeepFocus: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "distraction_rules")
data class DistractionRuleEntity(
    @PrimaryKey val platformKey: String,
    val displayName: String,
    val packageName: String,
    val sectionLabel: String,
    val description: String,
    val isEnabled: Boolean = true,
    val actionMode: String = ACTION_NAVIGATE_BACK,
    val blocksToday: Int = 0,
    val blocksTodayEpochDay: Long = 0L,
    val lastBlockedMillis: Long = 0L,
) {
    companion object {
        const val ACTION_NAVIGATE_BACK = "BACK"
        const val ACTION_SHOW_OVERLAY = "OVERLAY"
        const val KEY_YOUTUBE_SHORTS = "YOUTUBE_SHORTS"
        const val KEY_INSTAGRAM_REELS = "INSTAGRAM_REELS"
        const val KEY_FACEBOOK_REELS = "FACEBOOK_REELS"
        const val KEY_SNAPCHAT_SPOTLIGHT = "SNAPCHAT_SPOTLIGHT"
        const val KEY_REDDIT_WATCH = "REDDIT_WATCH"
    }
}

@Entity(tableName = "study_schedules")
data class StudyScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val daysMask: Int, // Bit 0 = Monday .. Bit 6 = Sunday
    val isEnabled: Boolean = true,
    val strictModeEnabled: Boolean = false,
    val targetPackagesCsv: String = "", // Empty = apply to all configured study-blocked apps
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mode: String, // POMODORO, CUSTOM, DEEP_FOCUS, BREAK
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val plannedMinutes: Int,
    val actualMinutes: Int,
    val completed: Boolean,
    val label: String = "",
)

@Entity(tableName = "block_events")
data class BlockEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val reasonType: String, // PERMANENT, TEMPORARY, DAILY_LIMIT, SCHEDULE, DEEP_FOCUS, DISTRACTION_SECTION
    val timestampMillis: Long = System.currentTimeMillis(),
)

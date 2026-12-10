package com.example.data.repository

import com.example.data.db.AppDatabase
import com.example.data.db.BlockEventEntity
import com.example.data.db.BlockedAppEntity
import com.example.data.db.DistractionRuleEntity
import com.example.data.db.FocusSessionEntity
import com.example.data.db.StudyScheduleEntity
import com.example.data.prefs.PreferencesRepository
import com.example.data.prefs.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.Calendar

data class BlockingDecision(
    val shouldBlock: Boolean,
    val reasonType: String = "",
    val reasonTitle: String = "",
    val message: String = "",
    val appName: String = "",
    val isStrictActive: Boolean = false,
    val usedMinutesToday: Int = 0,
    val dailyLimitMinutes: Int = 0,
)

class FocusRepository(
    private val db: AppDatabase,
    private val prefs: PreferencesRepository,
) {
    private val blockedAppDao = db.blockedAppDao()
    private val distractionRuleDao = db.distractionRuleDao()
    private val studyScheduleDao = db.studyScheduleDao()
    private val focusSessionDao = db.focusSessionDao()
    private val blockEventDao = db.blockEventDao()

    val blockedApps: Flow<List<BlockedAppEntity>> = blockedAppDao.observeAll()
    val distractionRules: Flow<List<DistractionRuleEntity>> = distractionRuleDao.observeAll()
    val studySchedules: Flow<List<StudyScheduleEntity>> = studyScheduleDao.observeAll()
    val focusSessions: Flow<List<FocusSessionEntity>> = focusSessionDao.observeAll()
    val totalFocusedMinutes: Flow<Int> = focusSessionDao.observeTotalFocusedMinutes()
    val recentBlockEvents: Flow<List<BlockEventEntity>> = blockEventDao.observeRecent()
    val settings: Flow<UserSettings> = prefs.settingsFlow

    suspend fun ensureDefaultsSeeded() {
        val defaultRules = listOf(
            DistractionRuleEntity(
                platformKey = DistractionRuleEntity.KEY_YOUTUBE_SHORTS,
                displayName = "YouTube Shorts",
                packageName = "com.google.android.youtube",
                sectionLabel = "Shorts Feed & Player",
                description = "Blocks the Shorts player and Shorts tab while keeping regular educational videos accessible.",
                isEnabled = true,
                actionMode = DistractionRuleEntity.ACTION_NAVIGATE_BACK,
            ),
            DistractionRuleEntity(
                platformKey = DistractionRuleEntity.KEY_INSTAGRAM_REELS,
                displayName = "Instagram Reels",
                packageName = "com.instagram.android",
                sectionLabel = "Reels Feed & Viewer",
                description = "Detects and navigates away from the Reels viewer while preserving direct messages & profile.",
                isEnabled = true,
                actionMode = DistractionRuleEntity.ACTION_NAVIGATE_BACK,
            ),
            DistractionRuleEntity(
                platformKey = DistractionRuleEntity.KEY_FACEBOOK_REELS,
                displayName = "Facebook Reels",
                packageName = "com.facebook.katana",
                sectionLabel = "Reels Player",
                description = "Steps out of full-screen Facebook Reels playback automatically.",
                isEnabled = true,
                actionMode = DistractionRuleEntity.ACTION_NAVIGATE_BACK,
            ),
            DistractionRuleEntity(
                platformKey = DistractionRuleEntity.KEY_SNAPCHAT_SPOTLIGHT,
                displayName = "Snapchat Spotlight",
                packageName = "com.snapchat.android",
                sectionLabel = "Spotlight Feed",
                description = "Detects Spotlight short-video feed inside Snapchat.",
                isEnabled = false,
                actionMode = DistractionRuleEntity.ACTION_NAVIGATE_BACK,
            ),
            DistractionRuleEntity(
                platformKey = DistractionRuleEntity.KEY_REDDIT_WATCH,
                displayName = "Reddit Watch Feed",
                packageName = "com.reddit.frontpage",
                sectionLabel = "Watch Short-Video Feed",
                description = "Detects full-screen short-video Watch browsing in Reddit.",
                isEnabled = false,
                actionMode = DistractionRuleEntity.ACTION_NAVIGATE_BACK,
            ),
        )
        distractionRuleDao.insertMissing(defaultRules)
    }

    suspend fun upsertBlockedApp(entity: BlockedAppEntity) {
        blockedAppDao.upsert(entity)
    }

    suspend fun removeBlockedApp(packageName: String) {
        blockedAppDao.deleteByPackage(packageName)
    }

    suspend fun setAppsBlockedSelection(selectedApps: List<Pair<String, String>>) {
        val existing = blockedAppDao.getAll().associateBy { it.packageName }
        val selectedMap = selectedApps.toMap()

        for ((pkg, name) in selectedApps) {
            if (!existing.containsKey(pkg)) {
                blockedAppDao.upsert(
                    BlockedAppEntity(
                        packageName = pkg,
                        appName = name,
                        isPermanentlyBlocked = false,
                        blockDuringStudySchedule = true,
                        blockDuringDeepFocus = true,
                    )
                )
            }
        }
        for ((pkg, entity) in existing) {
            if (!selectedMap.containsKey(pkg) &&
                !entity.isPermanentlyBlocked &&
                entity.tempBlockUntilMillis <= System.currentTimeMillis() &&
                entity.dailyLimitMinutes <= 0
            ) {
                blockedAppDao.deleteByPackage(pkg)
            }
        }
    }

    suspend fun setDistractionRuleEnabled(key: String, enabled: Boolean) {
        distractionRuleDao.setEnabled(key, enabled)
    }

    suspend fun setDistractionRuleAction(key: String, actionMode: String) {
        distractionRuleDao.setActionMode(key, actionMode)
    }

    suspend fun recordDistractionBlock(key: String, packageName: String, appName: String) {
        val today = currentEpochDay()
        val rules = distractionRuleDao.getAll()
        val target = rules.firstOrNull { it.platformKey == key } ?: return
        val newCount = if (target.blocksTodayEpochDay == today) target.blocksToday + 1 else 1
        val now = System.currentTimeMillis()
        distractionRuleDao.updateBlockCount(key, newCount, today, now)
        blockEventDao.insert(
            BlockEventEntity(
                packageName = packageName,
                appName = "$appName (${target.displayName})",
                reasonType = "DISTRACTION_SECTION",
                timestampMillis = now,
            )
        )
    }

    suspend fun upsertSchedule(schedule: StudyScheduleEntity): Long =
        studyScheduleDao.upsert(schedule)

    suspend fun deleteSchedule(id: Long) = studyScheduleDao.deleteById(id)

    suspend fun recordFocusSession(
        mode: String,
        startedAtMillis: Long,
        endedAtMillis: Long,
        plannedMinutes: Int,
        actualMinutes: Int,
        completed: Boolean,
        label: String,
    ): Boolean {
        focusSessionDao.insert(
            FocusSessionEntity(
                mode = mode,
                startedAtMillis = startedAtMillis,
                endedAtMillis = endedAtMillis,
                plannedMinutes = plannedMinutes,
                actualMinutes = actualMinutes,
                completed = completed,
                label = label,
            )
        )
        if (mode == "BREAK") return false
        val settings = prefs.getSnapshot()
        val startOfDay = startOfTodayMillis()
        val todayMinutes = focusSessionDao.getFocusedMinutesSince(startOfDay)
        return prefs.updateStreakIfGoalMet(currentEpochDay(), todayMinutes, settings.dailyStudyGoalMinutes)
    }

    suspend fun logBlockEvent(packageName: String, appName: String, reasonType: String) {
        blockEventDao.insert(
            BlockEventEntity(
                packageName = packageName,
                appName = appName,
                reasonType = reasonType,
                timestampMillis = System.currentTimeMillis(),
            )
        )
    }

    suspend fun evaluateAppBlocking(
        packageName: String,
        usedMinutesToday: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): BlockingDecision {
        val appRule = blockedAppDao.getByPackage(packageName)
        val settings = prefs.getSnapshot()
        val schedules = studyScheduleDao.getEnabled()
        val activeSchedule = schedules.firstOrNull { isScheduleActiveNow(it, nowMillis) }
        val isDeepFocusRunning =
            settings.activeTimer.isRunning &&
                !settings.activeTimer.isPaused &&
                settings.activeTimer.mode == "DEEP_FOCUS" &&
                settings.activeTimer.endTimeMillis > nowMillis
        val isStrictActive = settings.strictModeActiveUntilMillis > nowMillis ||
            (isDeepFocusRunning && settings.activeTimer.strictMode) ||
            (activeSchedule?.strictModeEnabled == true)

        val customMessage = appRule?.customBlockMessage?.takeIf { it.isNotBlank() }
            ?: settings.globalBlockMessage
        val appLabel = appRule?.appName ?: packageName

        if (appRule != null && appRule.isPermanentlyBlocked) {
            return BlockingDecision(
                shouldBlock = true,
                reasonType = "PERMANENT",
                reasonTitle = "Always Blocked",
                message = customMessage,
                appName = appLabel,
                isStrictActive = isStrictActive,
                usedMinutesToday = usedMinutesToday,
                dailyLimitMinutes = appRule.dailyLimitMinutes,
            )
        }

        if (appRule != null && appRule.tempBlockUntilMillis > nowMillis) {
            val remainingMin = ((appRule.tempBlockUntilMillis - nowMillis) / 60_000L).toInt().coerceAtLeast(1)
            return BlockingDecision(
                shouldBlock = true,
                reasonType = "TEMPORARY",
                reasonTitle = "Temporary Lock (${remainingMin}m left)",
                message = customMessage,
                appName = appLabel,
                isStrictActive = isStrictActive,
                usedMinutesToday = usedMinutesToday,
                dailyLimitMinutes = appRule.dailyLimitMinutes,
            )
        }

        if (isDeepFocusRunning && (appRule?.blockDuringDeepFocus == true)) {
            return BlockingDecision(
                shouldBlock = true,
                reasonType = "DEEP_FOCUS",
                reasonTitle = "Deep Focus Session Active",
                message = customMessage,
                appName = appLabel,
                isStrictActive = isStrictActive,
                usedMinutesToday = usedMinutesToday,
                dailyLimitMinutes = appRule.dailyLimitMinutes,
            )
        }

        if (activeSchedule != null) {
            val targeted = activeSchedule.targetPackagesCsv
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val appliesToPackage = if (targeted.isNotEmpty()) {
                targeted.contains(packageName)
            } else {
                appRule?.blockDuringStudySchedule == true
            }
            if (appliesToPackage) {
                return BlockingDecision(
                    shouldBlock = true,
                    reasonType = "SCHEDULE",
                    reasonTitle = "Study Schedule: ${activeSchedule.title}",
                    message = customMessage,
                    appName = appLabel,
                    isStrictActive = isStrictActive,
                    usedMinutesToday = usedMinutesToday,
                    dailyLimitMinutes = appRule?.dailyLimitMinutes ?: 0,
                )
            }
        }

        if (appRule != null && appRule.dailyLimitMinutes > 0 && usedMinutesToday >= appRule.dailyLimitMinutes) {
            return BlockingDecision(
                shouldBlock = true,
                reasonType = "DAILY_LIMIT",
                reasonTitle = "Daily Limit Reached (${appRule.dailyLimitMinutes}m)",
                message = customMessage,
                appName = appLabel,
                isStrictActive = isStrictActive,
                usedMinutesToday = usedMinutesToday,
                dailyLimitMinutes = appRule.dailyLimitMinutes,
            )
        }

        return BlockingDecision(shouldBlock = false)
    }

    suspend fun getDistractionRulesSnapshot(): List<DistractionRuleEntity> =
        distractionRuleDao.getAll()

    suspend fun getBlockedAppsSnapshot(): List<BlockedAppEntity> =
        blockedAppDao.getAll()

    suspend fun getActiveScheduleNow(nowMillis: Long = System.currentTimeMillis()): StudyScheduleEntity? {
        return studyScheduleDao.getEnabled().firstOrNull { isScheduleActiveNow(it, nowMillis) }
    }

    suspend fun getTodayFocusedMinutes(): Int {
        return focusSessionDao.getFocusedMinutesSince(startOfTodayMillis())
    }

    suspend fun clearAllLocalHistory() {
        focusSessionDao.deleteAll()
        blockEventDao.deleteAll()
    }

    companion object {
        fun isScheduleActiveNow(schedule: StudyScheduleEntity, nowMillis: Long): Boolean {
            if (!schedule.isEnabled) return false
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val dayBit = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                Calendar.SUNDAY -> 6
                else -> 0
            }
            if ((schedule.daysMask and (1 shl dayBit)) == 0) return false
            val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val startMinutes = schedule.startHour * 60 + schedule.startMinute
            val endMinutes = schedule.endHour * 60 + schedule.endMinute
            return if (startMinutes <= endMinutes) {
                nowMinutes in startMinutes until endMinutes
            } else {
                // Overnight schedule (e.g. 22:00 - 06:00)
                nowMinutes >= startMinutes || nowMinutes < endMinutes
            }
        }

        fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

        fun currentEpochDay(nowMillis: Long = System.currentTimeMillis()): Long {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val offsetMillis = cal.get(Calendar.ZONE_OFFSET) + cal.get(Calendar.DST_OFFSET)
            return (nowMillis + offsetMillis) / 86_400_000L
        }
    }
}

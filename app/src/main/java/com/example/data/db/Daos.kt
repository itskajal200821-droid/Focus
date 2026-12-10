package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_apps ORDER BY appName ASC")
    fun observeAll(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_apps")
    suspend fun getAll(): List<BlockedAppEntity>

    @Query("SELECT * FROM blocked_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): BlockedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BlockedAppEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<BlockedAppEntity>)

    @Query("DELETE FROM blocked_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)
}

@Dao
interface DistractionRuleDao {
    @Query("SELECT * FROM distraction_rules ORDER BY displayName ASC")
    fun observeAll(): Flow<List<DistractionRuleEntity>>

    @Query("SELECT * FROM distraction_rules")
    suspend fun getAll(): List<DistractionRuleEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(rules: List<DistractionRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: DistractionRuleEntity)

    @Query("UPDATE distraction_rules SET isEnabled = :enabled WHERE platformKey = :key")
    suspend fun setEnabled(key: String, enabled: Boolean)

    @Query("UPDATE distraction_rules SET actionMode = :actionMode WHERE platformKey = :key")
    suspend fun setActionMode(key: String, actionMode: String)

    @Query(
        "UPDATE distraction_rules SET blocksToday = :count, blocksTodayEpochDay = :epochDay, lastBlockedMillis = :timestamp WHERE platformKey = :key"
    )
    suspend fun updateBlockCount(key: String, count: Int, epochDay: Long, timestamp: Long)
}

@Dao
interface StudyScheduleDao {
    @Query("SELECT * FROM study_schedules ORDER BY startHour ASC, startMinute ASC")
    fun observeAll(): Flow<List<StudyScheduleEntity>>

    @Query("SELECT * FROM study_schedules WHERE isEnabled = 1")
    suspend fun getEnabled(): List<StudyScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: StudyScheduleEntity): Long

    @Update
    suspend fun update(schedule: StudyScheduleEntity)

    @Query("DELETE FROM study_schedules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAtMillis DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE startedAtMillis >= :sinceMillis ORDER BY startedAtMillis DESC")
    fun observeSince(sinceMillis: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT COALESCE(SUM(actualMinutes), 0) FROM focus_sessions WHERE mode != 'BREAK'")
    fun observeTotalFocusedMinutes(): Flow<Int>

    @Query("SELECT COALESCE(SUM(actualMinutes), 0) FROM focus_sessions WHERE mode != 'BREAK' AND startedAtMillis >= :sinceMillis")
    suspend fun getFocusedMinutesSince(sinceMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("DELETE FROM focus_sessions")
    suspend fun deleteAll()
}

@Dao
interface BlockEventDao {
    @Query("SELECT * FROM block_events ORDER BY timestampMillis DESC LIMIT 100")
    fun observeRecent(): Flow<List<BlockEventEntity>>

    @Query("SELECT COUNT(*) FROM block_events WHERE timestampMillis >= :sinceMillis")
    fun observeCountSince(sinceMillis: Long): Flow<Int>

    @Insert
    suspend fun insert(event: BlockEventEntity)

    @Query("DELETE FROM block_events")
    suspend fun deleteAll()
}

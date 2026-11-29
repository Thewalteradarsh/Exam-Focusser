package com.regainclone.focus.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ActiveSessionDao {
    @Query("SELECT * FROM active_session WHERE id = 1")
    fun observeActiveSession(): Flow<ActiveSessionEntity?>

    @Query("SELECT * FROM active_session WHERE id = 1")
    suspend fun getActiveSessionOnce(): ActiveSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActiveSession(entity: ActiveSessionEntity)

    @Query("DELETE FROM active_session")
    suspend fun clearActiveSession()
}

@Dao
interface FocusSessionRecordDao {
    @Query("SELECT * FROM focus_session_records ORDER BY completedAtEpochMs DESC")
    fun observeAll(): Flow<List<FocusSessionRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FocusSessionRecordEntity): Long
}

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY appName ASC")
    fun observeAll(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules")
    suspend fun getAllOnce(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName")
    suspend fun getByPackage(packageName: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppRuleEntity)

    @Query("DELETE FROM app_rules WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("UPDATE app_rules SET temporaryUnlockUntilMs = :untilMs, mindfulOpenCountToday = mindfulOpenCountToday + 1 WHERE packageName = :packageName")
    suspend fun setTemporaryUnlock(packageName: String, untilMs: Long)
}

@Dao
interface WhitelistedChannelDao {
    @Query("SELECT * FROM whitelisted_channels ORDER BY addedAtMs DESC")
    fun observeAll(): Flow<List<WhitelistedChannelEntity>>

    @Query("SELECT * FROM whitelisted_channels")
    suspend fun getAllOnce(): List<WhitelistedChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WhitelistedChannelEntity)

    @Query("DELETE FROM whitelisted_channels WHERE channelName = :channelName")
    suspend fun delete(channelName: String)
}

@Dao
interface WebsiteRuleDao {
    @Query("SELECT * FROM website_rules ORDER BY addedAtMs DESC")
    fun observeAll(): Flow<List<WebsiteRuleEntity>>

    @Query("SELECT * FROM website_rules")
    suspend fun getAllOnce(): List<WebsiteRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WebsiteRuleEntity)

    @Query("DELETE FROM website_rules WHERE pattern = :pattern")
    suspend fun delete(pattern: String)
}

@Dao
interface FocusScheduleDao {
    @Query("SELECT * FROM focus_schedules ORDER BY startHour ASC, startMinute ASC")
    fun observeAll(): Flow<List<FocusScheduleEntity>>

    @Query("SELECT * FROM focus_schedules")
    suspend fun getAllOnce(): List<FocusScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FocusScheduleEntity): Long

    @Query("DELETE FROM focus_schedules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE focus_schedules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)
}

@Dao
interface HeldNotificationDao {
    @Query("SELECT * FROM held_notifications ORDER BY timestampMs DESC LIMIT 100")
    fun observeAll(): Flow<List<HeldNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HeldNotificationEntity): Long

    @Query("DELETE FROM held_notifications")
    suspend fun clearAll()
}


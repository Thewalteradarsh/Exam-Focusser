package com.regainclone.focus.domain.repository

import com.regainclone.focus.domain.model.ActiveTimerSnapshot
import com.regainclone.focus.domain.model.AmbientSound
import com.regainclone.focus.domain.model.AppRule
import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.FocusPreferences
import com.regainclone.focus.domain.model.FocusRoom
import com.regainclone.focus.domain.model.FocusSchedule
import com.regainclone.focus.domain.model.FocusSessionRecord
import com.regainclone.focus.domain.model.FocusTheme
import com.regainclone.focus.domain.model.HeldNotification
import com.regainclone.focus.domain.model.InsightsSnapshot
import com.regainclone.focus.domain.model.InstalledAppInfo
import com.regainclone.focus.domain.model.RoomsDashboard
import com.regainclone.focus.domain.model.TimerMode
import com.regainclone.focus.domain.model.WebsiteRule
import com.regainclone.focus.domain.model.WhitelistedChannel
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    val preferences: Flow<FocusPreferences>
    suspend fun updatePreferences(transform: (FocusPreferences) -> FocusPreferences)
    suspend fun setProtectionMasterEnabled(enabled: Boolean)
}

interface FocusSessionRepository {
    val activeSession: Flow<ActiveTimerSnapshot>
    val sessionHistory: Flow<List<FocusSessionRecord>>
    suspend fun getActiveSessionOnce(): ActiveTimerSnapshot
    suspend fun saveActiveSession(snapshot: ActiveTimerSnapshot)
    fun updateLiveSessionInMemory(snapshot: ActiveTimerSnapshot)
    suspend fun clearActiveSession()
    suspend fun recordCompletedSession(record: FocusSessionRecord)
    suspend fun resetAllActiveAndTransientState()
    suspend fun updateSelectedMode(mode: TimerMode, targetDurationMs: Long)
    suspend fun updateSelectedTag(tag: String)
    suspend fun updateThemeAndSound(theme: FocusTheme, sound: AmbientSound)
}

interface AppBlockerRepository {
    val appRules: Flow<List<AppRule>>
    val whitelistedChannels: Flow<List<WhitelistedChannel>>
    val websiteRules: Flow<List<WebsiteRule>>
    suspend fun loadInstalledAppsWithRules(): List<InstalledAppInfo>
    suspend fun setAppRule(packageName: String, appName: String, ruleType: AppRuleType, dailyLimitMinutes: Int)
    suspend fun grantTemporaryMindfulUnlock(packageName: String, durationMinutes: Int = 5)
    suspend fun getRuleForPackage(packageName: String): AppRule?
    suspend fun addWhitelistedChannel(channelName: String)
    suspend fun removeWhitelistedChannel(channelName: String)
    suspend fun addWebsiteRule(pattern: String, isStudyWhitelist: Boolean)
    suspend fun removeWebsiteRule(pattern: String)
}

interface ScheduleRepository {
    val schedules: Flow<List<FocusSchedule>>
    val heldNotifications: Flow<List<HeldNotification>>
    suspend fun getAllSchedulesOnce(): List<FocusSchedule>
    suspend fun upsertSchedule(schedule: FocusSchedule): Long
    suspend fun deleteSchedule(id: Long)
    suspend fun toggleScheduleEnabled(id: Long, enabled: Boolean)
    suspend fun recordHeldNotification(notification: HeldNotification)
    suspend fun clearHeldNotifications()
}

interface InsightsRepository {
    suspend fun loadInsightsSnapshot(preferences: FocusPreferences, sessions: List<FocusSessionRecord>): InsightsSnapshot
    suspend fun getTodayPackageUsageMinutes(packageName: String): Int
}

interface FocusRoomRepository {
    suspend fun syncAndLoadDashboard(
        endpoint: String,
        displayName: String,
        todayFocusMinutes: Int,
        streakDays: Int,
        isFocusingNow: Boolean,
        activeTag: String
    ): Result<RoomsDashboard>

    suspend fun joinRoom(roomId: String, displayName: String, activeTag: String): Result<FocusRoom>
    suspend fun leaveRoom(): Result<Unit>
    suspend fun createRoom(name: String, topicTag: String, displayName: String): Result<FocusRoom>
}


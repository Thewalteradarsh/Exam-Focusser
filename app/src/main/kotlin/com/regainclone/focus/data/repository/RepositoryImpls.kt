package com.regainclone.focus.data.repository

import com.regainclone.focus.data.local.db.ActiveSessionDao
import com.regainclone.focus.data.local.db.ActiveSessionEntity
import com.regainclone.focus.data.local.db.AppRuleDao
import com.regainclone.focus.data.local.db.AppRuleEntity
import com.regainclone.focus.data.local.db.FocusScheduleDao
import com.regainclone.focus.data.local.db.FocusScheduleEntity
import com.regainclone.focus.data.local.db.FocusSessionRecordDao
import com.regainclone.focus.data.local.db.FocusSessionRecordEntity
import com.regainclone.focus.data.local.db.HeldNotificationDao
import com.regainclone.focus.data.local.db.HeldNotificationEntity
import com.regainclone.focus.data.local.db.WebsiteRuleDao
import com.regainclone.focus.data.local.db.WebsiteRuleEntity
import com.regainclone.focus.data.local.db.WhitelistedChannelDao
import com.regainclone.focus.data.local.db.WhitelistedChannelEntity
import com.regainclone.focus.data.system.InstalledAppsDataSource
import com.regainclone.focus.data.system.NetworkMonitor
import com.regainclone.focus.data.system.ScheduleAlarmManager
import com.regainclone.focus.data.system.UsageStatsDataSource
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
import com.regainclone.focus.domain.model.LeaderboardEntry
import com.regainclone.focus.domain.model.RoomParticipant
import com.regainclone.focus.domain.model.RoomsDashboard
import com.regainclone.focus.domain.model.TagBreakdown
import com.regainclone.focus.domain.model.TimerMode
import com.regainclone.focus.domain.model.WebsiteRule
import com.regainclone.focus.domain.model.WhitelistedChannel
import com.regainclone.focus.domain.repository.AppBlockerRepository
import com.regainclone.focus.domain.repository.FocusRoomRepository
import com.regainclone.focus.domain.repository.FocusSessionRepository
import com.regainclone.focus.domain.repository.InsightsRepository
import com.regainclone.focus.domain.repository.ScheduleRepository
import com.regainclone.focus.domain.usecase.CalculateStreakUseCase
import com.regainclone.focus.engine.algorithms.AdaptiveFrictionEngine
import com.regainclone.focus.engine.algorithms.FocusAnalyticsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class FocusSessionRepositoryImpl(
    private val activeSessionDao: ActiveSessionDao,
    private val recordDao: FocusSessionRecordDao
) : FocusSessionRepository {

    private val liveSessionOverride = MutableStateFlow<ActiveTimerSnapshot?>(null)

    override val activeSession: Flow<ActiveTimerSnapshot> =
        combine(
            activeSessionDao.observeActiveSession(),
            liveSessionOverride
        ) { dbEntity, live ->
            live ?: dbEntity?.toDomain() ?: ActiveTimerSnapshot()
        }

    override val sessionHistory: Flow<List<FocusSessionRecord>> =
        recordDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getActiveSessionOnce(): ActiveTimerSnapshot {
        return liveSessionOverride.value
            ?: activeSessionDao.getActiveSessionOnce()?.toDomain()
            ?: ActiveTimerSnapshot()
    }

    override fun updateLiveSessionInMemory(snapshot: ActiveTimerSnapshot) {
        liveSessionOverride.value = snapshot
    }

    override suspend fun saveActiveSession(snapshot: ActiveTimerSnapshot) {
        liveSessionOverride.value = snapshot
        activeSessionDao.upsertActiveSession(ActiveSessionEntity.fromDomain(snapshot))
    }

    override suspend fun clearActiveSession() {
        val current = getActiveSessionOnce()
        val cleared = ActiveTimerSnapshot(
            mode = current.mode,
            tag = current.tag,
            theme = current.theme,
            ambientSound = current.ambientSound
        )
        liveSessionOverride.value = cleared
        activeSessionDao.upsertActiveSession(ActiveSessionEntity.fromDomain(cleared))
    }

    override suspend fun recordCompletedSession(record: FocusSessionRecord) {
        recordDao.insert(FocusSessionRecordEntity.fromDomain(record))
    }

    override suspend fun resetAllActiveAndTransientState() {
        liveSessionOverride.value = null
        activeSessionDao.clearActiveSession()
    }

    override suspend fun updateSelectedMode(mode: TimerMode, targetDurationMs: Long) {
        val current = getActiveSessionOnce()
        if (!current.isActive) {
            saveActiveSession(
                current.copy(
                    mode = mode,
                    targetDurationMs = targetDurationMs,
                    remainingMs = targetDurationMs,
                    elapsedMs = 0L
                )
            )
        }
    }

    override suspend fun updateSelectedTag(tag: String) {
        val current = getActiveSessionOnce()
        saveActiveSession(current.copy(tag = tag))
    }

    override suspend fun updateThemeAndSound(theme: FocusTheme, sound: AmbientSound) {
        val current = getActiveSessionOnce()
        saveActiveSession(current.copy(theme = theme, ambientSound = sound))
    }
}

class AppBlockerRepositoryImpl(
    private val appRuleDao: AppRuleDao,
    private val channelDao: WhitelistedChannelDao,
    private val websiteRuleDao: WebsiteRuleDao,
    private val installedAppsDataSource: InstalledAppsDataSource,
    private val usageStatsDataSource: UsageStatsDataSource
) : AppBlockerRepository {

    override val appRules: Flow<List<AppRule>> =
        appRuleDao.observeAll().map { list -> list.map { it.toDomain() } }

    override val whitelistedChannels: Flow<List<WhitelistedChannel>> =
        channelDao.observeAll().map { list -> list.map { it.toDomain() } }

    override val websiteRules: Flow<List<WebsiteRule>> =
        websiteRuleDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun loadInstalledAppsWithRules(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val apps = installedAppsDataSource.loadLaunchableApps()
        val rulesByPkg = appRuleDao.getAllOnce().associateBy { it.packageName }
        val usageByPkg = runCatching { usageStatsDataSource.getTodayUsageByPackage() }.getOrDefault(emptyMap())

        apps.map { raw ->
            InstalledAppInfo(
                packageName = raw.packageName,
                appName = raw.appName,
                isSystemProtected = raw.isSystemProtected,
                isProductiveCategory = raw.isProductiveCategory,
                todayUsageMinutes = usageByPkg[raw.packageName] ?: 0,
                rule = rulesByPkg[raw.packageName]?.toDomain()
            )
        }
    }

    override suspend fun setAppRule(
        packageName: String,
        appName: String,
        ruleType: AppRuleType,
        dailyLimitMinutes: Int
    ) {
        if (installedAppsDataSource.isProtectedApp(packageName)) return
        if (ruleType == AppRuleType.NONE) {
            appRuleDao.deleteByPackage(packageName)
        } else {
            val existing = appRuleDao.getByPackage(packageName)
            appRuleDao.upsert(
                AppRuleEntity(
                    packageName = packageName,
                    appName = appName,
                    ruleType = ruleType.name,
                    dailyLimitMinutes = dailyLimitMinutes.coerceIn(5, 360),
                    temporaryUnlockUntilMs = existing?.temporaryUnlockUntilMs ?: 0L,
                    mindfulOpenCountToday = existing?.mindfulOpenCountToday ?: 0
                )
            )
        }
    }

    override suspend fun grantTemporaryMindfulUnlock(packageName: String, durationMinutes: Int) {
        val until = System.currentTimeMillis() + durationMinutes * 60_000L
        appRuleDao.setTemporaryUnlock(packageName, until)
    }

    override suspend fun getRuleForPackage(packageName: String): AppRule? {
        if (installedAppsDataSource.isProtectedApp(packageName)) return null
        return appRuleDao.getByPackage(packageName)?.toDomain()
    }

    override suspend fun addWhitelistedChannel(channelName: String) {
        val clean = channelName.trim()
        if (clean.isNotEmpty()) {
            channelDao.insert(WhitelistedChannelEntity(clean, System.currentTimeMillis()))
        }
    }

    override suspend fun removeWhitelistedChannel(channelName: String) {
        channelDao.delete(channelName)
    }

    override suspend fun addWebsiteRule(pattern: String, isStudyWhitelist: Boolean) {
        val clean = pattern.trim().lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
        if (clean.isNotEmpty()) {
            websiteRuleDao.insert(WebsiteRuleEntity(clean, isStudyWhitelist, System.currentTimeMillis()))
        }
    }

    override suspend fun removeWebsiteRule(pattern: String) {
        websiteRuleDao.delete(pattern)
    }
}

class ScheduleRepositoryImpl(
    private val scheduleDao: FocusScheduleDao,
    private val heldNotificationDao: HeldNotificationDao,
    private val scheduleAlarmManager: ScheduleAlarmManager
) : ScheduleRepository {

    override val schedules: Flow<List<FocusSchedule>> =
        scheduleDao.observeAll().map { list -> list.map { it.toDomain() } }

    override val heldNotifications: Flow<List<HeldNotification>> =
        heldNotificationDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAllSchedulesOnce(): List<FocusSchedule> {
        return scheduleDao.getAllOnce().map { it.toDomain() }
    }

    override suspend fun upsertSchedule(schedule: FocusSchedule): Long {
        val id = scheduleDao.upsert(FocusScheduleEntity.fromDomain(schedule))
        val all = getAllSchedulesOnce()
        scheduleAlarmManager.rescheduleAll(all)
        return id
    }

    override suspend fun deleteSchedule(id: Long) {
        scheduleDao.deleteById(id)
        scheduleAlarmManager.rescheduleAll(getAllSchedulesOnce())
    }

    override suspend fun toggleScheduleEnabled(id: Long, enabled: Boolean) {
        scheduleDao.setEnabled(id, enabled)
        scheduleAlarmManager.rescheduleAll(getAllSchedulesOnce())
    }

    override suspend fun recordHeldNotification(notification: HeldNotification) {
        heldNotificationDao.insert(HeldNotificationEntity.fromDomain(notification))
    }

    override suspend fun clearHeldNotifications() {
        heldNotificationDao.clearAll()
    }
}

class InsightsRepositoryImpl(
    private val usageStatsDataSource: UsageStatsDataSource,
    private val calculateStreakUseCase: CalculateStreakUseCase,
    private val focusAnalyticsEngine: FocusAnalyticsEngine,
    private val adaptiveFrictionEngine: AdaptiveFrictionEngine
) : InsightsRepository {

    override suspend fun loadInsightsSnapshot(
        preferences: FocusPreferences,
        sessions: List<FocusSessionRecord>
    ): InsightsSnapshot = withContext(Dispatchers.IO) {
        val weekly = usageStatsDataSource.getSevenDayScreenTime()
        val todayPoint = weekly.lastOrNull()
        val topApps = usageStatsDataSource.getTopUsedAppsToday()

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        val successful = sessions.filter { it.completedSuccessfully }
        val todayFocusMinutes = successful
            .filter { Instant.ofEpochMilli(it.completedAtEpochMs).atZone(zone).toLocalDate() == today }
            .sumOf { it.durationMinutes }

        val totalFocusAllTime = successful.sumOf { it.durationMinutes }
        val streak = calculateStreakUseCase(successful, zone, today)

        val tagBreakdown = successful
            .groupBy { it.tag }
            .map { (tag, items) ->
                TagBreakdown(
                    tag = tag,
                    totalMinutes = items.sumOf { it.durationMinutes },
                    sessionCount = items.size
                )
            }
            .sortedByDescending { it.totalMinutes }

        val todayTotalScreen = todayPoint?.totalMinutes ?: 0
        val prod = todayPoint?.productiveMinutes ?: 0
        val dist = todayPoint?.distractedMinutes ?: 0
        val neutral = (todayTotalScreen - prod - dist).coerceAtLeast(0)
        val attemptsInWindow = adaptiveFrictionEngine.getTotalAttemptsInWindow()
        val analyticsReport = focusAnalyticsEngine.analyze(
            weeklyPoints = weekly,
            todayFocusMinutes = todayFocusMinutes,
            dailyFocusGoalMinutes = preferences.dailyFocusGoalMinutes,
            distractionAttemptsInWindow = attemptsInWindow,
            scheduleCompletionRate = if (todayFocusMinutes >= preferences.dailyFocusGoalMinutes) 1.0 else (todayFocusMinutes.toDouble() / preferences.dailyFocusGoalMinutes.coerceAtLeast(1))
        )
        val relapseRisk = adaptiveFrictionEngine.evaluate("").relapseRiskScore

        InsightsSnapshot(
            todayScreenTimeMinutes = todayTotalScreen,
            dailyScreenTimeGoalMinutes = preferences.dailyScreenTimeGoalMinutes,
            dailyFocusGoalMinutes = preferences.dailyFocusGoalMinutes,
            productiveMinutesToday = prod,
            distractedMinutesToday = dist,
            neutralMinutesToday = neutral,
            currentStreakDays = streak.currentStreak,
            bestStreakDays = streak.bestStreak,
            totalFocusMinutesAllTime = totalFocusAllTime,
            todayFocusMinutes = todayFocusMinutes,
            weeklyScreenTime = weekly,
            topUsedApps = topApps,
            tagBreakdown = tagBreakdown,
            hasFocusHistory = successful.isNotEmpty(),
            analyticsReport = analyticsReport,
            relapseRiskScore = relapseRisk
        )
    }

    override suspend fun getTodayPackageUsageMinutes(packageName: String): Int {
        return usageStatsDataSource.getTodayPackageUsageMinutes(packageName)
    }
}

@Serializable
private data class RemoteRoomsPayload(
    val rooms: List<FocusRoom> = emptyList(),
    val leaderboard: List<LeaderboardEntry> = emptyList()
)

class FocusRoomRepositoryImpl(
    private val networkMonitor: NetworkMonitor
) : FocusRoomRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private var joinedRoomId: String? = null
    private val localCustomRooms = mutableListOf<FocusRoom>()

    override suspend fun syncAndLoadDashboard(
        endpoint: String,
        displayName: String,
        todayFocusMinutes: Int,
        streakDays: Int,
        isFocusingNow: Boolean,
        activeTag: String
    ): Result<RoomsDashboard> = withContext(Dispatchers.IO) {
        if (!networkMonitor.checkCurrentConnectivity()) {
            return@withContext Result.failure(IOException("No active internet connection"))
        }

        val trimmed = endpoint.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            val remote = fetchRemoteRooms(trimmed, displayName, todayFocusMinutes, streakDays)
            if (remote != null) {
                return@withContext Result.success(
                    RoomsDashboard(
                        rooms = remote.rooms + localCustomRooms,
                        leaderboard = remote.leaderboard,
                        joinedRoomId = joinedRoomId,
                        endpointLabel = trimmed,
                        lastSyncedEpochMs = System.currentTimeMillis(),
                        isUsingDemoLocalAdapter = false
                    )
                )
            }
        }

        val demoRooms = buildDemoRooms(displayName, todayFocusMinutes, isFocusingNow, activeTag)
        val demoLeaderboard = buildDemoLeaderboard(displayName, todayFocusMinutes, streakDays)

        Result.success(
            RoomsDashboard(
                rooms = demoRooms,
                leaderboard = demoLeaderboard,
                joinedRoomId = joinedRoomId,
                endpointLabel = trimmed.ifBlank { "local://demo-sync" },
                lastSyncedEpochMs = System.currentTimeMillis(),
                isUsingDemoLocalAdapter = true
            )
        )
    }

    override suspend fun joinRoom(roomId: String, displayName: String, activeTag: String): Result<FocusRoom> =
        withContext(Dispatchers.IO) {
            if (!networkMonitor.checkCurrentConnectivity()) {
                return@withContext Result.failure(IOException("Offline — cannot join multiplayer room"))
            }
            joinedRoomId = roomId
            val all = buildDemoRooms(displayName, 0, true, activeTag)
            val found = all.firstOrNull { it.id == roomId } ?: all.first()
            Result.success(found)
        }

    override suspend fun leaveRoom(): Result<Unit> {
        joinedRoomId = null
        return Result.success(Unit)
    }

    override suspend fun createRoom(name: String, topicTag: String, displayName: String): Result<FocusRoom> =
        withContext(Dispatchers.IO) {
            if (!networkMonitor.checkCurrentConnectivity()) {
                return@withContext Result.failure(IOException("Offline — cannot create multiplayer room"))
            }
            val code = UUID.randomUUID().toString().take(6).uppercase()
            val room = FocusRoom(
                id = "room_$code",
                code = code,
                name = name.trim().ifBlank { "Study Room $code" },
                topicTag = topicTag.ifBlank { "Deep Work" },
                activeMembers = 1,
                totalMinutesToday = 0,
                participants = listOf(
                    RoomParticipant("me", displayName, topicTag, 0, true)
                )
            )
            localCustomRooms.add(0, room)
            joinedRoomId = room.id
            Result.success(room)
        }

    private fun fetchRemoteRooms(
        endpoint: String,
        displayName: String,
        todayFocusMinutes: Int,
        streakDays: Int
    ): RemoteRoomsPayload? {
        return runCatching {
            val encodedUser = URLEncoder.encode(displayName, Charsets.UTF_8.name())
            val separator = if ('?' in endpoint) '&' else '?'
            val url = URL("$endpoint${separator}user=$encodedUser&minutes=$todayFocusMinutes&streak=$streakDays")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4500
                readTimeout = 4500
                requestMethod = "GET"
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                conn.inputStream.bufferedReader().use { reader ->
                    json.decodeFromString<RemoteRoomsPayload>(reader.readText())
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun buildDemoRooms(
        displayName: String,
        todayFocusMinutes: Int,
        isFocusingNow: Boolean,
        activeTag: String
    ): List<FocusRoom> {
        val meParticipant = RoomParticipant(
            id = "me",
            name = "$displayName (You)",
            currentTag = activeTag,
            minutesFocusedToday = todayFocusMinutes,
            isActivelyFocusing = isFocusingNow
        )

        val base = listOf(
            FocusRoom(
                id = "deep-study-hall",
                code = "STU-204",
                name = "Deep Study Hall",
                topicTag = "Study",
                activeMembers = 18 + if (joinedRoomId == "deep-study-hall") 1 else 0,
                totalMinutesToday = 1940 + todayFocusMinutes,
                participants = buildList {
                    if (joinedRoomId == "deep-study-hall") add(meParticipant)
                    add(RoomParticipant("p1", "Aarav K.", "Exam Prep", 145, true))
                    add(RoomParticipant("p2", "Maya L.", "Study", 110, true))
                    add(RoomParticipant("p3", "Noah R.", "Reading", 85, false))
                }
            ),
            FocusRoom(
                id = "night-coders",
                code = "DEV-808",
                name = "Systems & Kotlin Sprint",
                topicTag = "Coding",
                activeMembers = 11 + if (joinedRoomId == "night-coders") 1 else 0,
                totalMinutesToday = 1320 + todayFocusMinutes,
                participants = buildList {
                    if (joinedRoomId == "night-coders") add(meParticipant)
                    add(RoomParticipant("p4", "Elena V.", "Coding", 190, true))
                    add(RoomParticipant("p5", "Sam T.", "Deep Work", 125, true))
                }
            ),
            FocusRoom(
                id = "silent-pomodoro",
                code = "POM-255",
                name = "Silent 25/5 Pomodoro Club",
                topicTag = "Deep Work",
                activeMembers = 24 + if (joinedRoomId == "silent-pomodoro") 1 else 0,
                totalMinutesToday = 2680 + todayFocusMinutes,
                participants = buildList {
                    if (joinedRoomId == "silent-pomodoro") add(meParticipant)
                    add(RoomParticipant("p6", "Priya S.", "Writing", 160, true))
                    add(RoomParticipant("p7", "Liam C.", "Reading", 95, true))
                }
            )
        )
        return localCustomRooms + base
    }

    private fun buildDemoLeaderboard(
        displayName: String,
        todayFocusMinutes: Int,
        streakDays: Int
    ): List<LeaderboardEntry> {
        val raw = listOf(
            LeaderboardEntry(0, "p4", "Elena V.", 940, 14),
            LeaderboardEntry(0, "p1", "Aarav K.", 815, 11),
            LeaderboardEntry(0, "p6", "Priya S.", 690, 9),
            LeaderboardEntry(0, "me", "$displayName (You)", maxOf(todayFocusMinutes, 25), maxOf(streakDays, 1), isCurrentUser = true),
            LeaderboardEntry(0, "p2", "Maya L.", 480, 6),
            LeaderboardEntry(0, "p5", "Sam T.", 375, 4)
        ).sortedByDescending { it.weeklyFocusMinutes }

        return raw.mapIndexed { idx, entry -> entry.copy(rank = idx + 1) }
    }
}


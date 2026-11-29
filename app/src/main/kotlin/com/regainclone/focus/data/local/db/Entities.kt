package com.regainclone.focus.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.regainclone.focus.domain.model.ActiveTimerSnapshot
import com.regainclone.focus.domain.model.AmbientSound
import com.regainclone.focus.domain.model.AppRule
import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.FocusSchedule
import com.regainclone.focus.domain.model.FocusSessionRecord
import com.regainclone.focus.domain.model.FocusTheme
import com.regainclone.focus.domain.model.HeldNotification
import com.regainclone.focus.domain.model.PomodoroPhase
import com.regainclone.focus.domain.model.TimerMode
import com.regainclone.focus.domain.model.WebsiteRule
import com.regainclone.focus.domain.model.WhitelistedChannel
import com.regainclone.focus.engine.algorithms.FocusDfaState

@Entity(tableName = "active_session")
data class ActiveSessionEntity(
    @PrimaryKey val id: Int = 1,
    val isActive: Boolean,
    val isRunning: Boolean,
    val isPaused: Boolean,
    val mode: String,
    val pomodoroPhase: String,
    val currentCycle: Int,
    val totalCycles: Int,
    val tag: String,
    val theme: String,
    val ambientSound: String,
    val strictMode: Boolean,
    val silentFocus: Boolean,
    val targetDurationMs: Long,
    val remainingMs: Long,
    val elapsedMs: Long,
    val startedAtEpochMs: Long,
    val lastUpdatedEpochMs: Long,
    val activeScheduleId: Long? = null,
    val dfaState: String = FocusDfaState.IDLE.name
) {
    fun toDomain(): ActiveTimerSnapshot = ActiveTimerSnapshot(
        isActive = isActive,
        isRunning = isRunning,
        isPaused = isPaused,
        mode = runCatching { TimerMode.valueOf(mode) }.getOrDefault(TimerMode.POMODORO),
        pomodoroPhase = runCatching { PomodoroPhase.valueOf(pomodoroPhase) }.getOrDefault(PomodoroPhase.FOCUS),
        currentCycle = currentCycle,
        totalCycles = totalCycles,
        tag = tag,
        theme = runCatching { FocusTheme.valueOf(theme) }.getOrDefault(FocusTheme.OBSIDIAN_MINT),
        ambientSound = runCatching { AmbientSound.valueOf(ambientSound) }.getOrDefault(AmbientSound.NONE),
        strictMode = strictMode,
        silentFocus = silentFocus,
        targetDurationMs = targetDurationMs,
        remainingMs = remainingMs,
        elapsedMs = elapsedMs,
        startedAtEpochMs = startedAtEpochMs,
        lastUpdatedEpochMs = lastUpdatedEpochMs,
        activeScheduleId = activeScheduleId,
        dfaState = runCatching { FocusDfaState.valueOf(dfaState) }.getOrDefault(FocusDfaState.IDLE)
    )

    companion object {
        fun fromDomain(s: ActiveTimerSnapshot): ActiveSessionEntity = ActiveSessionEntity(
            id = 1,
            isActive = s.isActive,
            isRunning = s.isRunning,
            isPaused = s.isPaused,
            mode = s.mode.name,
            pomodoroPhase = s.pomodoroPhase.name,
            currentCycle = s.currentCycle,
            totalCycles = s.totalCycles,
            tag = s.tag,
            theme = s.theme.name,
            ambientSound = s.ambientSound.name,
            strictMode = s.strictMode,
            silentFocus = s.silentFocus,
            targetDurationMs = s.targetDurationMs,
            remainingMs = s.remainingMs,
            elapsedMs = s.elapsedMs,
            startedAtEpochMs = s.startedAtEpochMs,
            lastUpdatedEpochMs = s.lastUpdatedEpochMs,
            activeScheduleId = s.activeScheduleId,
            dfaState = s.dfaState.name
        )
    }
}

@Entity(tableName = "focus_session_records")
data class FocusSessionRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tag: String,
    val mode: String,
    val durationMinutes: Int,
    val completedAtEpochMs: Long,
    val strictModeUsed: Boolean,
    val completedSuccessfully: Boolean
) {
    fun toDomain(): FocusSessionRecord = FocusSessionRecord(
        id = id,
        tag = tag,
        mode = runCatching { TimerMode.valueOf(mode) }.getOrDefault(TimerMode.POMODORO),
        durationMinutes = durationMinutes,
        completedAtEpochMs = completedAtEpochMs,
        strictModeUsed = strictModeUsed,
        completedSuccessfully = completedSuccessfully
    )

    companion object {
        fun fromDomain(r: FocusSessionRecord): FocusSessionRecordEntity = FocusSessionRecordEntity(
            id = r.id,
            tag = r.tag,
            mode = r.mode.name,
            durationMinutes = r.durationMinutes,
            completedAtEpochMs = r.completedAtEpochMs,
            strictModeUsed = r.strictModeUsed,
            completedSuccessfully = r.completedSuccessfully
        )
    }
}

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val ruleType: String,
    val dailyLimitMinutes: Int,
    val temporaryUnlockUntilMs: Long,
    val mindfulOpenCountToday: Int
) {
    fun toDomain(): AppRule = AppRule(
        packageName = packageName,
        appName = appName,
        ruleType = runCatching { AppRuleType.valueOf(ruleType) }.getOrDefault(AppRuleType.NONE),
        dailyLimitMinutes = dailyLimitMinutes,
        temporaryUnlockUntilMs = temporaryUnlockUntilMs,
        mindfulOpenCountToday = mindfulOpenCountToday
    )

    companion object {
        fun fromDomain(rule: AppRule): AppRuleEntity = AppRuleEntity(
            packageName = rule.packageName,
            appName = rule.appName,
            ruleType = rule.ruleType.name,
            dailyLimitMinutes = rule.dailyLimitMinutes,
            temporaryUnlockUntilMs = rule.temporaryUnlockUntilMs,
            mindfulOpenCountToday = rule.mindfulOpenCountToday
        )
    }
}

@Entity(tableName = "whitelisted_channels")
data class WhitelistedChannelEntity(
    @PrimaryKey val channelName: String,
    val addedAtMs: Long
) {
    fun toDomain(): WhitelistedChannel = WhitelistedChannel(channelName, addedAtMs)
}

@Entity(tableName = "website_rules")
data class WebsiteRuleEntity(
    @PrimaryKey val pattern: String,
    val isStudyWhitelist: Boolean,
    val addedAtMs: Long
) {
    fun toDomain(): WebsiteRule = WebsiteRule(pattern, isStudyWhitelist, addedAtMs)
}

@Entity(tableName = "focus_schedules")
data class FocusScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val daysOfWeekMask: Int,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val tag: String,
    val strictMode: Boolean,
    val silentFocus: Boolean,
    val enabled: Boolean
) {
    fun toDomain(): FocusSchedule = FocusSchedule(
        id = id,
        title = title,
        daysOfWeekMask = daysOfWeekMask,
        startHour = startHour,
        startMinute = startMinute,
        endHour = endHour,
        endMinute = endMinute,
        tag = tag,
        strictMode = strictMode,
        silentFocus = silentFocus,
        enabled = enabled
    )

    companion object {
        fun fromDomain(s: FocusSchedule): FocusScheduleEntity = FocusScheduleEntity(
            id = s.id,
            title = s.title,
            daysOfWeekMask = s.daysOfWeekMask,
            startHour = s.startHour,
            startMinute = s.startMinute,
            endHour = s.endHour,
            endMinute = s.endMinute,
            tag = s.tag,
            strictMode = s.strictMode,
            silentFocus = s.silentFocus,
            enabled = s.enabled
        )
    }
}

@Entity(tableName = "held_notifications")
data class HeldNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMs: Long,
    val sessionTag: String
) {
    fun toDomain(): HeldNotification = HeldNotification(
        id = id,
        packageName = packageName,
        appName = appName,
        title = title,
        text = text,
        timestampMs = timestampMs,
        sessionTag = sessionTag
    )

    companion object {
        fun fromDomain(n: HeldNotification): HeldNotificationEntity = HeldNotificationEntity(
            id = n.id,
            packageName = n.packageName,
            appName = n.appName,
            title = n.title,
            text = n.text,
            timestampMs = n.timestampMs,
            sessionTag = n.sessionTag
        )
    }
}


package com.regainclone.focus.domain.model

import com.regainclone.focus.engine.algorithms.FocusAnalyticsReport

data class AppUsageSummary(
    val packageName: String,
    val appName: String,
    val minutesUsed: Int,
    val isProductive: Boolean
)

data class DailyScreenTimePoint(
    val dayLabel: String,
    val totalMinutes: Int,
    val productiveMinutes: Int,
    val distractedMinutes: Int,
    val dateEpochMs: Long
)

data class TagBreakdown(
    val tag: String,
    val totalMinutes: Int,
    val sessionCount: Int
)

enum class CompanionMood {
    ENERGIZED,
    FOCUSED,
    PROUD,
    GENTLE_NUDGE
}

data class CompanionState(
    val mood: CompanionMood,
    val title: String,
    val message: String,
    val currentStreakDays: Int,
    val todayFocusMinutes: Int,
    val dailyGoalMinutes: Int
)

data class InsightsSnapshot(
    val todayScreenTimeMinutes: Int,
    val dailyScreenTimeGoalMinutes: Int,
    val dailyFocusGoalMinutes: Int = 120,
    val productiveMinutesToday: Int,
    val distractedMinutesToday: Int,
    val neutralMinutesToday: Int,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val totalFocusMinutesAllTime: Int,
    val todayFocusMinutes: Int,
    val weeklyScreenTime: List<DailyScreenTimePoint>,
    val topUsedApps: List<AppUsageSummary>,
    val tagBreakdown: List<TagBreakdown>,
    val hasFocusHistory: Boolean,
    val analyticsReport: FocusAnalyticsReport? = null,
    val relapseRiskScore: Int = 0
)

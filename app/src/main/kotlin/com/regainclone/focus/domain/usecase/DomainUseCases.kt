package com.regainclone.focus.domain.usecase

import com.regainclone.focus.domain.model.AppRule
import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.BlockingAction
import com.regainclone.focus.domain.model.BlockingDecision
import com.regainclone.focus.domain.model.CompanionMood
import com.regainclone.focus.domain.model.CompanionState
import com.regainclone.focus.domain.model.FocusSessionRecord
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CalculateStreakUseCase {
    data class StreakResult(
        val currentStreak: Int,
        val bestStreak: Int
    )

    operator fun invoke(
        sessions: List<FocusSessionRecord>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zoneId)
    ): StreakResult {
        val focusDates = sessions
            .filter { it.completedSuccessfully && it.durationMinutes >= 1 }
            .map { Instant.ofEpochMilli(it.completedAtEpochMs).atZone(zoneId).toLocalDate() }
            .distinct()
            .sorted()

        if (focusDates.isEmpty()) return StreakResult(0, 0)

        var best = 1
        var run = 1
        for (i in 1 until focusDates.size) {
            if (focusDates[i - 1].plusDays(1) == focusDates[i]) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }

        val dateSet = focusDates.toSet()
        var cursor = if (dateSet.contains(today)) today else today.minusDays(1)
        var current = 0
        while (dateSet.contains(cursor)) {
            current++
            cursor = cursor.minusDays(1)
        }

        return StreakResult(currentStreak = current, bestStreak = maxOf(best, current))
    }
}

class EvaluateBlockingDecisionUseCase {
    operator fun invoke(
        rule: AppRule?,
        todayUsageMinutes: Int,
        isFocusSessionRunning: Boolean,
        nowEpochMs: Long = System.currentTimeMillis()
    ): BlockingDecision {
        if (rule == null || rule.ruleType == AppRuleType.NONE) {
            return BlockingDecision(BlockingAction.ALLOW, "Allowed", rule?.appName ?: "")
        }

        if (rule.temporaryUnlockUntilMs > nowEpochMs) {
            return BlockingDecision(
                BlockingAction.ALLOW,
                "5-min mindful unlock active",
                rule.appName
            )
        }

        return when (rule.ruleType) {
            AppRuleType.NONE -> BlockingDecision(BlockingAction.ALLOW, "Allowed", rule.appName)
            AppRuleType.HARD_BLOCK -> BlockingDecision(
                BlockingAction.BLOCK_HARD,
                if (isFocusSessionRunning) "Blocked during active focus session" else "Hard-blocked by your focus shield",
                rule.appName
            )
            AppRuleType.DAILY_LIMIT -> {
                if (todayUsageMinutes >= rule.dailyLimitMinutes) {
                    BlockingDecision(
                        BlockingAction.BLOCK_DAILY_LIMIT,
                        "Daily limit (${rule.dailyLimitMinutes}m) reached",
                        rule.appName
                    )
                } else {
                    BlockingDecision(
                        BlockingAction.ALLOW,
                        "${rule.dailyLimitMinutes - todayUsageMinutes}m remaining today",
                        rule.appName
                    )
                }
            }
            AppRuleType.MINDFUL_PAUSE -> BlockingDecision(
                BlockingAction.SHOW_MINDFUL_PAUSE,
                "Pause for 10 seconds before opening ${rule.appName}",
                rule.appName
            )
        }
    }
}

class BuildCompanionStateUseCase {
    operator fun invoke(
        isFocusingNow: Boolean,
        strictMode: Boolean,
        currentStreak: Int,
        todayFocusMinutes: Int,
        dailyGoalMinutes: Int,
        activeTag: String
    ): CompanionState {
        return when {
            isFocusingNow && strictMode -> CompanionState(
                mood = CompanionMood.FOCUSED,
                title = "Strict Shield Locked",
                message = "Stay with $activeTag — I'm guarding your attention until the timer finishes.",
                currentStreakDays = currentStreak,
                todayFocusMinutes = todayFocusMinutes,
                dailyGoalMinutes = dailyGoalMinutes
            )
            isFocusingNow -> CompanionState(
                mood = CompanionMood.FOCUSED,
                title = "Deep in $activeTag",
                message = "Steady pace. Every distraction skipped builds stronger focus stamina.",
                currentStreakDays = currentStreak,
                todayFocusMinutes = todayFocusMinutes,
                dailyGoalMinutes = dailyGoalMinutes
            )
            todayFocusMinutes >= dailyGoalMinutes && dailyGoalMinutes > 0 -> CompanionState(
                mood = CompanionMood.PROUD,
                title = "Daily Goal Crushed!",
                message = "You've logged ${todayFocusMinutes}m today and kept your ${currentStreak}d streak alive.",
                currentStreakDays = currentStreak,
                todayFocusMinutes = todayFocusMinutes,
                dailyGoalMinutes = dailyGoalMinutes
            )
            currentStreak > 0 -> CompanionState(
                mood = CompanionMood.ENERGIZED,
                title = "${currentStreak}-Day Focus Streak",
                message = "Just ${maxOf(1, dailyGoalMinutes - todayFocusMinutes)}m left to hit today's focus target.",
                currentStreakDays = currentStreak,
                todayFocusMinutes = todayFocusMinutes,
                dailyGoalMinutes = dailyGoalMinutes
            )
            else -> CompanionState(
                mood = CompanionMood.GENTLE_NUDGE,
                title = "Ready to Regain Focus?",
                message = "Start a 25-minute Pomodoro or enable Mindful Pause on one distracting app.",
                currentStreakDays = 0,
                todayFocusMinutes = todayFocusMinutes,
                dailyGoalMinutes = dailyGoalMinutes
            )
        }
    }
}


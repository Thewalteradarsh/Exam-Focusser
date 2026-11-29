package com.regainclone.focus

import com.regainclone.focus.domain.model.AppRule
import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.BlockingAction
import com.regainclone.focus.domain.model.CompanionMood
import com.regainclone.focus.domain.model.DayOfWeekBit
import com.regainclone.focus.domain.model.FocusSchedule
import com.regainclone.focus.domain.model.FocusSessionRecord
import com.regainclone.focus.domain.model.TimerMode
import com.regainclone.focus.domain.usecase.BuildCompanionStateUseCase
import com.regainclone.focus.domain.usecase.CalculateStreakUseCase
import com.regainclone.focus.domain.usecase.EvaluateBlockingDecisionUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class DomainUseCasesTest {

    @Test
    fun calculateStreak_countsConsecutiveDaysAndBestStreak() {
        val zone = ZoneOffset.UTC
        val today = LocalDate.of(2026, 11, 28)
        val records = listOf(
            FocusSessionRecord(1, "Study", TimerMode.POMODORO, 25, today.minusDays(5).atStartOfDay(zone).toInstant().toEpochMilli(), false, true),
            FocusSessionRecord(2, "Study", TimerMode.POMODORO, 25, today.minusDays(4).atStartOfDay(zone).toInstant().toEpochMilli(), false, true),
            FocusSessionRecord(3, "Study", TimerMode.POMODORO, 25, today.minusDays(3).atStartOfDay(zone).toInstant().toEpochMilli(), false, true),
            FocusSessionRecord(4, "Coding", TimerMode.COUNTDOWN, 45, today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), true, true),
            FocusSessionRecord(5, "Coding", TimerMode.COUNTDOWN, 45, today.atStartOfDay(zone).toInstant().toEpochMilli(), true, true)
        )

        val result = CalculateStreakUseCase()(records, zone, today)
        assertEquals(2, result.currentStreak)
        assertEquals(3, result.bestStreak)
    }

    @Test
    fun evaluateBlockingDecision_respectsRulesAndTemporaryUnlock() {
        val useCase = EvaluateBlockingDecisionUseCase()
        val now = 1_000_000L

        val hard = AppRule("com.instagram.android", "Instagram", AppRuleType.HARD_BLOCK)
        assertEquals(BlockingAction.BLOCK_HARD, useCase(hard, 0, true, now).action)

        val limit = AppRule("com.zhiliaoapp.musically", "TikTok", AppRuleType.DAILY_LIMIT, dailyLimitMinutes = 30)
        assertEquals(BlockingAction.ALLOW, useCase(limit, 15, false, now).action)
        assertEquals(BlockingAction.BLOCK_DAILY_LIMIT, useCase(limit, 30, false, now).action)

        val mindful = AppRule("com.reddit.frontpage", "Reddit", AppRuleType.MINDFUL_PAUSE)
        assertEquals(BlockingAction.SHOW_MINDFUL_PAUSE, useCase(mindful, 5, false, now).action)

        val unlocked = mindful.copy(temporaryUnlockUntilMs = now + 60_000L)
        assertEquals(BlockingAction.ALLOW, useCase(unlocked, 5, false, now).action)
    }

    @Test
    fun companionState_reflectsStrictModeAndGoalCompletion() {
        val useCase = BuildCompanionStateUseCase()
        val strict = useCase(true, true, 4, 30, 120, "Study")
        assertEquals(CompanionMood.FOCUSED, strict.mood)
        assertTrue(strict.title.contains("Strict"))

        val proud = useCase(false, false, 5, 130, 120, "Coding")
        assertEquals(CompanionMood.PROUD, proud.mood)
    }

    @Test
    fun focusSchedule_formatsWeekdaysAndTimeRange() {
        val weekdaysMask = DayOfWeekBit.MON.mask or DayOfWeekBit.TUE.mask or DayOfWeekBit.WED.mask or DayOfWeekBit.THU.mask or DayOfWeekBit.FRI.mask
        val schedule = FocusSchedule(
            id = 1L,
            title = "Study Hours",
            daysOfWeekMask = weekdaysMask,
            startHour = 9,
            startMinute = 0,
            endHour = 12,
            endMinute = 30,
            tag = "Study",
            strictMode = true,
            silentFocus = true,
            enabled = true
        )
        assertEquals("09:00 - 12:30", schedule.formattedTimeRange())
        assertEquals("Weekdays", schedule.formattedDays())
    }
}


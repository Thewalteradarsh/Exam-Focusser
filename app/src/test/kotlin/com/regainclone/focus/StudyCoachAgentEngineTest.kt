package com.regainclone.focus

import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.StudyBlockStyle
import com.regainclone.focus.engine.algorithms.ChatRole
import com.regainclone.focus.engine.algorithms.CoachStage
import com.regainclone.focus.engine.algorithms.KnownAppOption
import com.regainclone.focus.engine.algorithms.StudyCoachAgentEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyCoachAgentEngineTest {

    private val sampleApps = listOf(
        KnownAppOption("com.instagram.android", "Instagram"),
        KnownAppOption("com.google.android.youtube", "YouTube"),
        KnownAppOption("com.snapchat.android", "Snapchat"),
        KnownAppOption("com.whatsapp", "WhatsApp"),
        KnownAppOption("com.android.dialer", "Phone", isSystemProtected = true),
        KnownAppOption("com.google.android.deskclock", "Clock", isSystemProtected = true)
    )

    @Test
    fun guidedConversation_progressesExamToTimeToAppsToReview() {
        val engine = StudyCoachAgentEngine()
        val s0 = engine.createInitialState(initialGoal = "", initialMinutes = 120)
        assertEquals(CoachStage.ASK_EXAM, s0.stage)
        assertEquals(1, s0.messages.size)
        assertEquals(ChatRole.ASSISTANT, s0.messages.first().role)

        // Step 1: User states exam
        val s1 = engine.processUserInput(s0, "I'm preparing for JEE Advanced", sampleApps, isVoiceInput = true)
        assertEquals(CoachStage.ASK_FOCUS_TIME, s1.stage)
        assertEquals("JEE Advanced", s1.draft.examGoal)
        assertTrue(s1.messages.any { it.role == ChatRole.USER && it.isVoiceInput })

        // Step 2: User states focus time (1h 30m)
        val s2 = engine.processUserInput(s1, "1h 30m", sampleApps, isVoiceInput = false)
        assertEquals(CoachStage.ASK_DISTRACTING_APPS, s2.stage)
        assertEquals(90, s2.draft.dailyFocusMinutes)
        assertEquals(StudyBlockStyle.POMODORO_25, s2.draft.pacingStyle)

        // Step 3: User names distracting apps via aliases + hard block
        val s3 = engine.processUserInput(s2, "Insta and yt hard block", sampleApps, isVoiceInput = true)
        assertEquals(CoachStage.REVIEW_AND_CHAT, s3.stage)
        val pkgs = s3.draft.distractingApps.associateBy { it.packageName }
        assertTrue("com.instagram.android" in pkgs)
        assertTrue("com.google.android.youtube" in pkgs)
        assertEquals(AppRuleType.HARD_BLOCK, pkgs["com.instagram.android"]?.ruleType)
        assertFalse(s3.readyToApply)

        // Step 4: User commands start studying
        val s4 = engine.processUserInput(s3, "start studying", sampleApps, isVoiceInput = true)
        assertTrue(s4.readyToApply)
        assertTrue(s4.startImmediatelyRequested)
    }

    @Test
    fun oneShotUtterance_extractsExamTimeAndAppsAndSkipsToReview() {
        val engine = StudyCoachAgentEngine()
        val s0 = engine.createInitialState(initialGoal = "", initialMinutes = 120)

        val s1 = engine.processUserInput(
            s0,
            "Preparing for UPSC for 4 hours daily and Instagram distracts me",
            sampleApps
        )

        assertEquals(CoachStage.REVIEW_AND_CHAT, s1.stage)
        assertEquals("UPSC", s1.draft.examGoal)
        assertEquals(240, s1.draft.dailyFocusMinutes)
        assertEquals(StudyBlockStyle.DEEP_50, s1.draft.pacingStyle)
        assertEquals(listOf("com.instagram.android"), s1.draft.distractingApps.map { it.packageName })
    }

    @Test
    fun formatMinutesRoundTrip_parsesAllPresetDurationsAccurately() {
        val engine = StudyCoachAgentEngine()
        val presets = listOf(30, 60, 90, 120, 180, 240, 300)
        for (mins in presets) {
            val formatted = StudyCoachAgentEngine.formatMinutes(mins)
            val parsed = engine.extractDailyMinutes(formatted.lowercase(), allowBareSmallNumbers = true)
            assertEquals("Failed round-trip for $mins ($formatted)", mins, parsed)
        }
        assertEquals(90, engine.extractDailyMinutes("one and a half hours", allowBareSmallNumbers = false))
        assertEquals(30, engine.extractDailyMinutes("half an hour", allowBareSmallNumbers = false))
        assertEquals(180, engine.extractDailyMinutes("3", allowBareSmallNumbers = true))
        assertEquals(45, engine.extractDailyMinutes("45", allowBareSmallNumbers = true))
        assertNull(engine.extractDailyMinutes("0 minutes", allowBareSmallNumbers = false))
    }

    @Test
    fun distractingAppMatching_excludesSystemProtectedAppsAndSupportsRemovalAndCycling() {
        val engine = StudyCoachAgentEngine()
        val matched = engine.extractDistractingApps("phone clock instagram snapchat", sampleApps)
        assertEquals(setOf("com.instagram.android", "com.snapchat.android"), matched.map { it.packageName }.toSet())

        var state = engine.createInitialState("GATE", 180)
        state = engine.jumpToStage(state, CoachStage.ASK_DISTRACTING_APPS)
        state = engine.toggleAppSelection(state, sampleApps[0]) // Instagram -> MINDFUL_PAUSE
        assertEquals(AppRuleType.MINDFUL_PAUSE, state.draft.distractingApps.first().ruleType)

        state = engine.cycleAppRule(state, "com.instagram.android")
        assertEquals(AppRuleType.HARD_BLOCK, state.draft.distractingApps.first().ruleType)

        state = engine.cycleAppRule(state, "com.instagram.android")
        assertEquals(AppRuleType.DAILY_LIMIT, state.draft.distractingApps.first().ruleType)

        state = engine.advanceFromAppPicker(state)
        assertEquals(CoachStage.REVIEW_AND_CHAT, state.stage)

        // Explicit removal in review stage
        state = engine.processUserInput(state, "remove instagram", sampleApps)
        assertTrue(state.draft.distractingApps.isEmpty())

        // Save only command
        state = engine.processUserInput(state, "save plan", sampleApps)
        assertTrue(state.readyToApply)
        assertFalse(state.startImmediatelyRequested)
    }

    @Test
    fun emptyAndInvalidDurationInputs_handledGracefullyWithoutStateCorruption() {
        val engine = StudyCoachAgentEngine()
        val s0 = engine.createInitialState("NEET", 120)
        assertEquals(s0, engine.processUserInput(s0, "   ", sampleApps))

        val s1 = engine.jumpToStage(s0, CoachStage.ASK_FOCUS_TIME)
        val s2 = engine.processUserInput(s1, "not sure yet", sampleApps)
        assertEquals(CoachStage.ASK_FOCUS_TIME, s2.stage)
        assertEquals(120, s2.draft.dailyFocusMinutes)

        val s3 = engine.jumpToStage(s1, CoachStage.ASK_DISTRACTING_APPS)
        val s4 = engine.processUserInput(s3, "none", sampleApps)
        assertEquals(CoachStage.REVIEW_AND_CHAT, s4.stage)
        assertTrue(s4.draft.distractingApps.isEmpty())
    }
}

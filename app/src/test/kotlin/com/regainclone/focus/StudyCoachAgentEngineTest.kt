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

    @Test
    fun durationParsingAndRelativeAdjustments_handleHalfHoursAndPacingSwitchesWithoutClobbering() {
        val engine = StudyCoachAgentEngine()
        assertEquals(90, engine.extractDailyMinutes("an hour and a half", allowBareSmallNumbers = false))
        assertEquals(150, engine.extractDailyMinutes("2 hours and a half", allowBareSmallNumbers = false))
        assertEquals(90, engine.extractDailyMinutes("1.5 hours", allowBareSmallNumbers = false))
        assertEquals("UPSC", engine.extractExamGoal("Preparing for UPSC for 2 and a half hours"))
        assertEquals("CAT", engine.extractExamGoal("My goal is CAT"))

        var state = engine.createInitialState("UPSC", 180)
        state = engine.jumpToStage(state, CoachStage.REVIEW_AND_CHAT)

        // Adding 1 hour to 180m -> 240m (must NOT overwrite with 60m)
        state = engine.processUserInput(state, "add 1 hour", sampleApps)
        assertEquals(240, state.draft.dailyFocusMinutes)

        // Switching to 50m Deep Focus must NOT overwrite dailyFocusMinutes from 240m down to 50m
        state = engine.processUserInput(state, "switch to 50 min deep focus", sampleApps)
        assertEquals(StudyBlockStyle.DEEP_50, state.draft.pacingStyle)
        assertEquals(240, state.draft.dailyFocusMinutes)

        // Reducing 30 minutes from 240m -> 210m
        state = engine.processUserInput(state, "reduce 30 minutes", sampleApps)
        assertEquals(210, state.draft.dailyFocusMinutes)
    }

    @Test
    fun appMatching_avoidsSingleLetterFalsePositivesAndRespectsNegativeCommands() {
        val engine = StudyCoachAgentEngine()
        val trickyApps = sampleApps + listOf(
            KnownAppOption("com.twitter.android", "X"),
            KnownAppOption("org.mozilla.firefox", "Firefox"),
            KnownAppOption("com.netflix.mediaclient", "Netflix"),
            KnownAppOption("com.microsoft.office.excel", "Excel")
        )

        // Word "exam" must NOT match app "X", and "all social media" must NOT match Firefox/Netflix/Excel
        assertTrue(engine.extractDistractingApps("preparing for exam next week", trickyApps).isEmpty())
        val socialMatched = engine.extractDistractingApps("block all social media", trickyApps).map { it.packageName }.toSet()
        assertTrue("com.instagram.android" in socialMatched)
        assertTrue("com.twitter.android" in socialMatched)
        assertFalse("org.mozilla.firefox" in socialMatched)
        assertFalse("com.netflix.mediaclient" in socialMatched)
        assertFalse("com.microsoft.office.excel" in socialMatched)

        // Exam + app without time captures both without polluting examGoal
        val s0 = engine.createInitialState("", 120)
        val s1 = engine.processUserInput(s0, "UPSC and Instagram", trickyApps)
        assertEquals(CoachStage.ASK_FOCUS_TIME, s1.stage)
        assertEquals("UPSC", s1.draft.examGoal)
        assertEquals(listOf("com.instagram.android"), s1.draft.distractingApps.map { it.packageName })

        // Naming an app during ASK_FOCUS_TIME without duration keeps stage ASK_FOCUS_TIME
        val s2 = engine.processUserInput(s1, "YouTube", trickyApps)
        assertEquals(CoachStage.ASK_FOCUS_TIME, s2.stage)
        assertEquals(2, s2.draft.distractingApps.size)

        // Provide time -> goes straight to REVIEW_AND_CHAT
        val s3 = engine.processUserInput(s2, "3 hours", trickyApps)
        assertEquals(CoachStage.REVIEW_AND_CHAT, s3.stage)
        assertEquals(180, s3.draft.dailyFocusMinutes)

        // Toggle strict mode on and shorts blocker off, and confirm questions don't auto-start
        val s4 = engine.processUserInput(s3, "turn on strict mode", trickyApps)
        assertTrue(s4.draft.enableStrictMode)
        assertTrue(s4.messages.last().text.contains("Strict Mode enabled"))

        val s5 = engine.processUserInput(s4, "turn off shorts blocker", trickyApps)
        assertFalse(s5.draft.blockShortFormFeeds)
        assertTrue(s5.messages.last().text.contains("Shorts & Reels blocker disabled"))

        val s6 = engine.processUserInput(s5, "how do I start studying?", trickyApps)
        assertFalse(s6.readyToApply)

        val s7 = engine.processUserInput(s6, "remove all apps", trickyApps)
        assertTrue(s7.draft.distractingApps.isEmpty())
    }
}


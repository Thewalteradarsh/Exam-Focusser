package com.regainclone.focus

import com.regainclone.focus.domain.model.DailyScreenTimePoint
import com.regainclone.focus.domain.model.DayOfWeekBit
import com.regainclone.focus.domain.model.FocusSchedule
import com.regainclone.focus.engine.algorithms.AccessibilityScanFinding
import com.regainclone.focus.engine.algorithms.AccessibilityTreeScanner
import com.regainclone.focus.engine.algorithms.AdaptiveFrictionEngine
import com.regainclone.focus.engine.algorithms.AhoCorasickMatcher
import com.regainclone.focus.engine.algorithms.DfaTransitionResult
import com.regainclone.focus.engine.algorithms.FocusAnalyticsEngine
import com.regainclone.focus.engine.algorithms.FocusDfaEvent
import com.regainclone.focus.engine.algorithms.FocusDfaState
import com.regainclone.focus.engine.algorithms.FocusStateMachine
import com.regainclone.focus.engine.algorithms.ReversedDomainTrie
import com.regainclone.focus.engine.algorithms.ScannableNode
import com.regainclone.focus.engine.algorithms.ScheduleIntervalEngine
import com.regainclone.focus.engine.algorithms.ScheduleTransitionType
import com.regainclone.focus.engine.algorithms.TamperHeuristicEngine
import com.regainclone.focus.engine.algorithms.WindowGeometryMetrics
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class AlgorithmEnginesTest {

    @Test
    fun ahoCorasick_findsMultiPatternOverlappingMatches() {
        val matcher = AhoCorasickMatcher(listOf("nsfw", "xvideos", "3Blue1Brown", "khan"))
        val hits = matcher.findMatches("https://Watch.XVideos.com/NSFW-clip")
        val patterns = hits.map { it.pattern }.toSet()

        assertTrue(patterns.contains("xvideos"))
        assertTrue(patterns.contains("nsfw"))
        assertTrue(matcher.containsAny("3blue1brown Linear Algebra"))
        assertFalse(matcher.containsAny("MIT OpenCourseWare"))
    }

    @Test
    fun reversedDomainTrie_matchesSubdomainsWithoutFalsePositives() {
        val trie = ReversedDomainTrie(listOf("instagram.com", "youtube.com", "khanacademy.org"))

        assertEquals("instagram.com", trie.findMatchingRule("https://www.instagram.com/reels/"))
        assertEquals("instagram.com", trie.findMatchingRule("m.instagram.com"))
        assertEquals("khanacademy.org", trie.findMatchingRule("https://es.khanacademy.org/math"))
        assertNull(trie.findMatchingRule("https://notinstagram.com/home"))
        assertNull(trie.findMatchingRule("https://wikipedia.org/wiki/Kotlin"))
    }

    @Test
    fun focusStateMachine_enforcesDeterministicTransitionsAndRejectsIllegalInputs() = runTest {
        val dfa = FocusStateMachine()
        assertEquals(FocusDfaState.IDLE, dfa.currentState)

        // Illegal from IDLE
        val badFromIdle = dfa.dispatch(FocusDfaEvent.PhaseSwitchToBreak)
        assertTrue(badFromIdle is DfaTransitionResult.Rejected)
        assertEquals(FocusDfaState.IDLE, dfa.currentState)

        // Strict session lock
        val started = dfa.dispatch(FocusDfaEvent.StartSession(strictMode = true, tag = "Exam Prep"))
        assertTrue(started is DfaTransitionResult.Accepted)
        assertEquals(FocusDfaState.STRICT_LOCKED, dfa.currentState)

        // Reject temp pass in STRICT_LOCKED
        val rejectedPass = dfa.dispatch(FocusDfaEvent.GrantTempPass("com.instagram.android", 5))
        assertTrue(rejectedPass is DfaTransitionResult.Rejected)
        assertEquals(FocusDfaState.STRICT_LOCKED, dfa.currentState)

        // Tamper detected -> TAMPER_INTERCEPT -> return to STRICT_LOCKED
        val tamper = dfa.dispatch(FocusDfaEvent.TamperDetected("Settings probe"))
        assertTrue(tamper is DfaTransitionResult.Accepted)
        assertEquals(FocusDfaState.TAMPER_INTERCEPT, dfa.currentState)

        dfa.dispatch(FocusDfaEvent.PauseCompleted("com.android.settings"))
        assertEquals(FocusDfaState.STRICT_LOCKED, dfa.currentState)

        // Timer completes -> IDLE
        dfa.dispatch(FocusDfaEvent.TimerExpired)
        assertEquals(FocusDfaState.IDLE, dfa.currentState)

        // Mindful pause -> Temp pass -> Timer expired
        dfa.dispatch(FocusDfaEvent.AppOpened("com.instagram.android", requiresMindfulPause = true))
        assertEquals(FocusDfaState.MINDFUL_PAUSE, dfa.currentState)
        dfa.dispatch(FocusDfaEvent.GrantTempPass("com.instagram.android", 5))
        assertEquals(FocusDfaState.TEMP_PASS, dfa.currentState)
        dfa.dispatch(FocusDfaEvent.TimerExpired)
        assertEquals(FocusDfaState.IDLE, dfa.currentState)
    }

    @Test
    fun scheduleIntervalEngine_mergesOverlapsAndFindsNextMinHeapTransition() {
        val engine = ScheduleIntervalEngine()
        val zone = ZoneOffset.UTC
        // 2026-11-30 is a Monday
        val mondayMorning = LocalDateTime.of(2026, 11, 30, 8, 30)

        val s1 = FocusSchedule(
            id = 1L,
            title = "Morning Study",
            daysOfWeekMask = DayOfWeekBit.MON.mask,
            startHour = 9,
            startMinute = 0,
            endHour = 11,
            endMinute = 0,
            tag = "Study",
            strictMode = false,
            silentFocus = true,
            enabled = true
        )
        val s2 = FocusSchedule(
            id = 2L,
            title = "Strict Exam Block",
            daysOfWeekMask = DayOfWeekBit.MON.mask,
            startHour = 10,
            startMinute = 30,
            endHour = 12,
            endMinute = 30,
            tag = "Exam Prep",
            strictMode = true,
            silentFocus = false,
            enabled = true
        )

        val merged = engine.expandAndMergeIntervals(listOf(s1, s2), now = mondayMorning, zoneId = zone, horizonDays = 2)
        assertEquals(1, merged.size)
        assertEquals(210, merged[0].durationMinutes) // 09:00 to 12:30 = 3h30m
        assertTrue(merged[0].strictMode)
        assertTrue(merged[0].silentFocus)

        val next = engine.findNextTransition(listOf(s1, s2), now = mondayMorning, zoneId = zone)
        assertNotNull(next)
        assertEquals(ScheduleTransitionType.START, next!!.type)
        assertEquals(LocalDateTime.of(2026, 11, 30, 9, 0).atZone(zone).toEpochSecond() / 60L, next.triggerEpochMin)
    }

    @Test
    fun adaptiveFriction_escalatesExponentialBackoffWithin30MinWindow() {
        val engine = AdaptiveFrictionEngine()
        val t0 = 1_000_000L

        val first = engine.recordAttemptAndEvaluate("com.instagram.android", t0)
        assertEquals(10, first.pauseSeconds)

        val second = engine.recordAttemptAndEvaluate("com.instagram.android", t0 + 60_000L)
        assertEquals(15, second.pauseSeconds)

        val third = engine.recordAttemptAndEvaluate("com.instagram.android", t0 + 120_000L)
        assertEquals(23, third.pauseSeconds)
        assertTrue(third.relapseRiskScore > first.relapseRiskScore)
    }

    @Test
    fun focusAnalyticsEngine_computesAlpha03EmaAndBoundedFocusScore() {
        val engine = FocusAnalyticsEngine(alpha = 0.3)
        val ema = engine.computeEmaSeries(listOf(100, 50, 50))
        assertEquals(100.0, ema[0], 0.01)
        assertEquals(85.0, ema[1], 0.01) // 0.3*50 + 0.7*100 = 85
        assertEquals(74.5, ema[2], 0.01) // 0.3*50 + 0.7*85 = 74.5

        val points = listOf(
            DailyScreenTimePoint("Mon", 120, 90, 30, 1L),
            DailyScreenTimePoint("Tue", 100, 80, 20, 2L)
        )
        val report = engine.analyze(points, todayFocusMinutes = 120, dailyFocusGoalMinutes = 120, distractionAttemptsInWindow = 0)
        assertTrue(report.focusScore0To100 in 80..100)
    }

    @Test
    fun treeScannerAndTamperEngine_detectBoundedNodesAndSplitScreen() {
        val scanner = AccessibilityTreeScanner(maxDepth = 4, maxVisitedNodes = 20, debounceMs = 0L)
        val root = ScannableNode(
            viewId = "root",
            text = null,
            contentDescription = null,
            isSelected = false,
            isFocused = false,
            childProvider = {
                listOf(
                    ScannableNode(
                        viewId = "com.google.android.youtube:id/reel_watch_fragment_root",
                        text = null,
                        contentDescription = null,
                        isSelected = false,
                        isFocused = false,
                        childProvider = { emptyList() }
                    )
                )
            }
        )
        val finding = scanner.scanBoundedBfs(
            root = root,
            packageName = "com.google.android.youtube",
            checkYoutubeShorts = true,
            checkInstagramReels = true,
            checkSnapchatSpotlight = true,
            checkFacebookReels = true,
            checkYoutubeStudyMode = false,
            isSupportedBrowser = false
        )
        assertTrue(finding is AccessibilityScanFinding.ShortFormDetected)

        val tamperEngine = TamperHeuristicEngine()
        val splitAssessment = tamperEngine.evaluateTamper(
            strictLocked = true,
            antiTamperEnabled = true,
            preventSplitScreen = true,
            currentPackage = "com.android.chrome",
            currentScreenText = "",
            geometry = WindowGeometryMetrics(applicationWindowCount = 2, activeWidthRatio = 1f, activeHeightRatio = 0.5f)
        )
        assertTrue(splitAssessment.isTamperDetected)
    }
}


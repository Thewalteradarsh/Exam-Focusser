package com.regainclone.focus.domain.model

import com.regainclone.focus.engine.algorithms.FocusDfaState

enum class TimerMode(val displayName: String) {
    POMODORO("Pomodoro"),
    COUNTDOWN("Countdown"),
    STOPWATCH("Stopwatch")
}

enum class PomodoroPhase(val displayName: String) {
    FOCUS("Focus"),
    SHORT_BREAK("Short Break"),
    LONG_BREAK("Long Break")
}

enum class FocusTheme(
    val displayName: String,
    val accentHex: Long,
    val secondaryHex: Long,
    val surfaceTintHex: Long
) {
    OBSIDIAN_MINT("Obsidian Mint", 0xFF34D399, 0xFF10B981, 0xFF0E1D1A),
    MIDNIGHT_INDIGO("Midnight Indigo", 0xFF818CF8, 0xFF6366F1, 0xFF14182B),
    AMBER_DUSK("Amber Dusk", 0xFFFBBF24, 0xFFF59E0B, 0xFF211A0E),
    MONO_OLED("Mono OLED", 0xFFF8FAFC, 0xFF94A3B8, 0xFF14171C)
}

enum class AmbientSound(val displayName: String, val subtitle: String) {
    NONE("Silent", "No ambient audio"),
    RAIN("Rain", "Soft filtered rainfall"),
    BROWN_NOISE("Brown Noise", "Deep warm rumble"),
    SOFT_LOFI("Soft Lo-Fi", "Gentle ambient chords")
}

object DefaultFocusTags {
    val builtIn = listOf("Study", "Coding", "Reading", "Deep Work", "Exam Prep", "Writing")
}

enum class StudyBlockStyle(val title: String, val subtitle: String, val blockMinutes: Int) {
    POMODORO_25("25m Pomodoro", "Steady cycles with 5m breaks", 25),
    DEEP_50("50m Deep Focus", "Longer academic immersion", 50),
    CUSTOM_COUNTDOWN("Single Block", "One continuous study countdown", 45)
}

data class SelectedDistractionRule(
    val packageName: String,
    val appName: String,
    val ruleType: AppRuleType = AppRuleType.MINDFUL_PAUSE,
    val dailyLimitMinutes: Int = 25
)

data class StudyAssistantPlan(
    val goal: String,
    val tag: String,
    val dailyMinutes: Int,
    val style: StudyBlockStyle,
    val distractingApps: List<SelectedDistractionRule>,
    val blockShortFormFeeds: Boolean,
    val enableStrictMode: Boolean,
    val enableSilentFocus: Boolean,
    val startNow: Boolean,
    val removedAppPackages: List<String> = emptyList()
)

data class FocusPreferences(
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroShortBreakMinutes: Int = 5,
    val pomodoroLongBreakMinutes: Int = 15,
    val pomodoroCyclesBeforeLongBreak: Int = 4,
    val defaultCountdownMinutes: Int = 45,
    val selectedTheme: FocusTheme = FocusTheme.OBSIDIAN_MINT,
    val selectedAmbientSound: AmbientSound = AmbientSound.NONE,
    val ambientVolume: Float = 0.55f,
    val selectedTag: String = "Deep Work",
    val strictModeDefault: Boolean = false,
    val silentFocusEnabled: Boolean = true,
    val protectionMasterEnabled: Boolean = false,
    val blockYoutubeShorts: Boolean = true,
    val blockInstagramReels: Boolean = true,
    val blockSnapchatSpotlight: Boolean = true,
    val blockFacebookReels: Boolean = true,
    val youtubeStudyModeEnabled: Boolean = false,
    val browserStudyModeEnabled: Boolean = false,
    val adultFilterEnabled: Boolean = true,
    val antiTamperEnabled: Boolean = true,
    val preventSplitScreen: Boolean = true,
    val dailyScreenTimeGoalMinutes: Int = 180,
    val dailyFocusGoalMinutes: Int = 120,
    val personalStudyGoal: String = "",
    val hasCompletedStudyAssistant: Boolean = false,
    val hasCompletedAiVoiceCoach: Boolean = false,
    val limitedModeAccepted: Boolean = false,
    val userDisplayName: String = "Focus Learner",
    val roomBackendEndpoint: String = "local://demo-sync",
    val customTags: List<String> = emptyList()
)

data class ActiveTimerSnapshot(
    val isActive: Boolean = false,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val mode: TimerMode = TimerMode.POMODORO,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS,
    val currentCycle: Int = 1,
    val totalCycles: Int = 4,
    val tag: String = "Deep Work",
    val theme: FocusTheme = FocusTheme.OBSIDIAN_MINT,
    val ambientSound: AmbientSound = AmbientSound.NONE,
    val strictMode: Boolean = false,
    val silentFocus: Boolean = true,
    val targetDurationMs: Long = 25 * 60 * 1000L,
    val remainingMs: Long = 25 * 60 * 1000L,
    val elapsedMs: Long = 0L,
    val startedAtEpochMs: Long = 0L,
    val lastUpdatedEpochMs: Long = 0L,
    val activeScheduleId: Long? = null,
    val dfaState: FocusDfaState = FocusDfaState.IDLE
) {
    val progressFraction: Float
        get() = when {
            mode == TimerMode.STOPWATCH -> ((elapsedMs % 60_000L) / 60_000f).coerceIn(0f, 1f)
            targetDurationMs <= 0L -> 0f
            else -> (1f - (remainingMs.toFloat() / targetDurationMs.toFloat())).coerceIn(0f, 1f)
        }
}

data class FocusSessionRecord(
    val id: Long = 0L,
    val tag: String,
    val mode: TimerMode,
    val durationMinutes: Int,
    val completedAtEpochMs: Long,
    val strictModeUsed: Boolean,
    val completedSuccessfully: Boolean
)


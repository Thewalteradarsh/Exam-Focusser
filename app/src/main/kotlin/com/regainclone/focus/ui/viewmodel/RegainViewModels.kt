package com.regainclone.focus.ui.viewmodel

import android.content.Context
import com.regainclone.focus.RegainApplication
import com.regainclone.focus.domain.model.ActiveTimerSnapshot
import com.regainclone.focus.domain.model.AmbientSound
import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.CompanionState
import com.regainclone.focus.domain.model.DayOfWeekBit
import com.regainclone.focus.domain.model.EmptyStateType
import com.regainclone.focus.domain.model.FocusPreferences
import com.regainclone.focus.domain.model.FocusSchedule
import com.regainclone.focus.domain.model.FocusTheme
import com.regainclone.focus.domain.model.HeldNotification
import com.regainclone.focus.domain.model.InsightsSnapshot
import com.regainclone.focus.domain.model.InstalledAppInfo
import com.regainclone.focus.domain.model.PermissionIssueType
import com.regainclone.focus.domain.model.RoomsDashboard
import com.regainclone.focus.domain.model.SystemHealthStatus
import com.regainclone.focus.domain.model.TimerMode
import com.regainclone.focus.domain.model.StudyAssistantPlan
import com.regainclone.focus.domain.model.StudyBlockStyle
import com.regainclone.focus.domain.model.UiState
import com.regainclone.focus.domain.model.WebsiteRule
import com.regainclone.focus.domain.model.WhitelistedChannel
import com.regainclone.focus.service.FocusAccessibilityService
import com.regainclone.focus.service.FocusTimerService
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private fun Throwable.toDiagnosticText(area: String): String {
    val sw = StringWriter()
    printStackTrace(PrintWriter(sw))
    return "Area: $area\nException: ${this::class.java.name}\nMessage: ${message ?: "Unknown"}\n${sw.toString().take(2400)}"
}

// ---------------------------------------------------------------------------
// 1. HOME VIEWMODEL
// ---------------------------------------------------------------------------
data class HomeUiData(
    val activeSession: ActiveTimerSnapshot,
    val preferences: FocusPreferences,
    val healthStatus: SystemHealthStatus,
    val companionState: CompanionState,
    val heldNotifications: List<HeldNotification>,
    val pendingCrashDiagnostic: String?
)

class HomeViewModel(
    private val appContext: Context,
    private val app: RegainApplication
) : ViewModel() {

    private val container = app.container
    private val healthTrigger = MutableStateFlow(0)

    private val _uiState = MutableStateFlow<UiState<HomeUiData>>(UiState.Loading)
    val uiState: StateFlow<UiState<HomeUiData>> = _uiState.asStateFlow()

    init {
        observeHomeData()
        ensureActiveTimerServiceRestored()
    }

    private fun observeHomeData() {
        viewModelScope.launch {
            try {
                combine(
                    container.focusSessionRepository.activeSession,
                    container.preferencesRepository.preferences,
                    container.focusSessionRepository.sessionHistory,
                    container.scheduleRepository.heldNotifications,
                    FocusAccessibilityService.isServiceConnected,
                    healthTrigger
                ) { values ->
                    val active = values[0] as ActiveTimerSnapshot
                    val prefs = values[1] as FocusPreferences
                    @Suppress("UNCHECKED_CAST")
                    val history = values[2] as List<com.regainclone.focus.domain.model.FocusSessionRecord>
                    @Suppress("UNCHECKED_CAST")
                    val held = values[3] as List<HeldNotification>

                    val health = container.permissionHealthChecker.checkHealth(prefs.protectionMasterEnabled)
                    val zone = ZoneId.systemDefault()
                    val today = LocalDate.now(zone)
                    val successful = history.filter { it.completedSuccessfully }
                    val todayFocusMin = successful
                        .filter { Instant.ofEpochMilli(it.completedAtEpochMs).atZone(zone).toLocalDate() == today }
                        .sumOf { it.durationMinutes }
                    val streak = container.calculateStreakUseCase(successful, zone, today)
                    val companion = container.buildCompanionStateUseCase(
                        isFocusingNow = active.isActive && active.isRunning,
                        strictMode = active.strictMode,
                        currentStreak = streak.currentStreak,
                        todayFocusMinutes = todayFocusMin,
                        dailyGoalMinutes = prefs.dailyFocusGoalMinutes,
                        activeTag = if (active.isActive) active.tag else prefs.selectedTag
                    )
                    val crashLog = app.consumeLastCrashDiagnostic()

                    HomeUiData(
                        activeSession = active,
                        preferences = prefs,
                        healthStatus = health,
                        companionState = companion,
                        heldNotifications = held,
                        pendingCrashDiagnostic = crashLog
                    )
                }.collect { data ->
                    _uiState.value = UiState.Success(data)
                }
            } catch (t: Throwable) {
                _uiState.value = UiState.GenericError(
                    title = "Unable to load Focus Home",
                    message = t.message ?: "Unexpected database or service state error.",
                    diagnosticLog = t.toDiagnosticText("HomeViewModel")
                )
            }
        }
    }

    private fun ensureActiveTimerServiceRestored() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val active = container.focusSessionRepository.getActiveSessionOnce()
                container.focusStateMachine.restore(active.dfaState, "Restored on HomeViewModel init")
                if (active.isActive && active.isRunning) {
                    FocusTimerService.restoreOnBoot(appContext)
                }
            }
        }
    }

    fun refreshHealth() {
        healthTrigger.value++
    }

    fun dismissCrashBanner() {
        app.clearLastCrashDiagnostic()
        healthTrigger.value++
    }

    fun selectMode(mode: TimerMode) {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val targetMs = when (mode) {
                TimerMode.POMODORO -> prefs.pomodoroFocusMinutes * 60_000L
                TimerMode.COUNTDOWN -> prefs.defaultCountdownMinutes * 60_000L
                TimerMode.STOPWATCH -> 0L
            }
            container.focusSessionRepository.updateSelectedMode(mode, targetMs)
        }
    }

    fun selectTag(tag: String) {
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences { it.copy(selectedTag = tag) }
            container.focusSessionRepository.updateSelectedTag(tag)
        }
    }

    fun addCustomTag(rawTag: String) {
        val clean = rawTag.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences { prefs ->
                val updated = (prefs.customTags + clean).distinct().take(12)
                prefs.copy(customTags = updated, selectedTag = clean)
            }
            container.focusSessionRepository.updateSelectedTag(clean)
        }
    }

    fun selectTheme(theme: FocusTheme) {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            container.preferencesRepository.updatePreferences { it.copy(selectedTheme = theme) }
            container.focusSessionRepository.updateThemeAndSound(theme, prefs.selectedAmbientSound)
        }
    }

    fun selectAmbientSound(sound: AmbientSound) {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            container.preferencesRepository.updatePreferences { it.copy(selectedAmbientSound = sound) }
            container.focusSessionRepository.updateThemeAndSound(prefs.selectedTheme, sound)
            val active = container.focusSessionRepository.getActiveSessionOnce()
            if (active.isActive) {
                FocusTimerService.updateAmbientSound(appContext, sound, prefs.ambientVolume)
            }
        }
    }

    fun setAmbientVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences { it.copy(ambientVolume = clamped) }
            val active = container.focusSessionRepository.getActiveSessionOnce()
            if (active.isActive && active.isRunning) {
                FocusTimerService.updateAmbientVolume(appContext, clamped)
            }
        }
    }

    fun acceptLimitedPermissionMode() {
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences { it.copy(limitedModeAccepted = true) }
        }
    }

    fun toggleStrictMode(enabled: Boolean) {
        viewModelScope.launch {
            val active = container.focusSessionRepository.getActiveSessionOnce()
            if (active.isActive && active.strictMode) return@launch
            container.preferencesRepository.updatePreferences { it.copy(strictModeDefault = enabled) }
        }
    }

    fun toggleSilentFocus(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences { it.copy(silentFocusEnabled = enabled) }
        }
    }

    fun updatePomodoroConfig(focusMin: Int, shortMin: Int, longMin: Int, cycles: Int) {
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences {
                it.copy(
                    pomodoroFocusMinutes = focusMin.coerceIn(5, 120),
                    pomodoroShortBreakMinutes = shortMin.coerceIn(1, 30),
                    pomodoroLongBreakMinutes = longMin.coerceIn(5, 60),
                    pomodoroCyclesBeforeLongBreak = cycles.coerceIn(2, 8)
                )
            }
            val active = container.focusSessionRepository.getActiveSessionOnce()
            if (!active.isActive && active.mode == TimerMode.POMODORO) {
                val targetMs = focusMin.coerceIn(5, 120) * 60_000L
                container.focusSessionRepository.updateSelectedMode(TimerMode.POMODORO, targetMs)
            }
        }
    }

    fun updateCountdownMinutes(minutes: Int) {
        val safe = minutes.coerceIn(5, 240)
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences { it.copy(defaultCountdownMinutes = safe) }
            val active = container.focusSessionRepository.getActiveSessionOnce()
            if (!active.isActive && active.mode == TimerMode.COUNTDOWN) {
                container.focusSessionRepository.updateSelectedMode(TimerMode.COUNTDOWN, safe * 60_000L)
            }
        }
    }

    fun startTimer() {
        viewModelScope.launch {
            try {
                val prefs = container.preferencesRepository.preferences.first()
                val active = container.focusSessionRepository.getActiveSessionOnce()
                val mode = active.mode
                val targetMs = when (mode) {
                    TimerMode.POMODORO -> prefs.pomodoroFocusMinutes * 60_000L
                    TimerMode.COUNTDOWN -> prefs.defaultCountdownMinutes * 60_000L
                    TimerMode.STOPWATCH -> 0L
                }
                FocusTimerService.startSession(
                    context = appContext,
                    mode = mode,
                    tag = prefs.selectedTag,
                    theme = prefs.selectedTheme,
                    ambientSound = prefs.selectedAmbientSound,
                    strictMode = prefs.strictModeDefault,
                    silentFocus = prefs.silentFocusEnabled,
                    targetDurationMs = targetMs
                )
            } catch (t: Throwable) {
                _uiState.value = UiState.GenericError(
                    title = "Could not start Focus Timer",
                    message = t.message ?: "Foreground service failed to launch.",
                    diagnosticLog = t.toDiagnosticText("HomeViewModel.startTimer")
                )
            }
        }
    }

    fun pauseTimer() {
        FocusTimerService.pauseSession(appContext)
    }

    fun resumeTimer() {
        FocusTimerService.resumeSession(appContext)
    }

    fun stopTimer() {
        FocusTimerService.stopSession(appContext, forceStop = false)
    }

    fun clearHeldNotifications() {
        viewModelScope.launch { container.scheduleRepository.clearHeldNotifications() }
    }

    fun resetSessionSafely() {
        viewModelScope.launch {
            runCatching {
                FocusTimerService.stopSession(appContext, forceStop = true)
                container.focusSessionRepository.resetAllActiveAndTransientState()
                app.clearLastCrashDiagnostic()
            }
            observeHomeData()
        }
    }

    fun applyStudyAssistantPlan(plan: StudyAssistantPlan) {
        viewModelScope.launch {
            val cleanGoal = plan.goal.trim().ifBlank { "Study" }
            val cleanTag = plan.tag.trim().ifBlank { "Study" }
            val safeDaily = plan.dailyMinutes.coerceIn(15, 600)
            val blockFocusMin = when (plan.style) {
                StudyBlockStyle.POMODORO_25 -> 25
                StudyBlockStyle.DEEP_50 -> 50
                StudyBlockStyle.CUSTOM_COUNTDOWN -> safeDaily.coerceAtMost(240)
            }
            val shortBreakMin = if (plan.style == StudyBlockStyle.DEEP_50) 10 else 5
            val mode = if (plan.style == StudyBlockStyle.CUSTOM_COUNTDOWN) TimerMode.COUNTDOWN else TimerMode.POMODORO

            val active = container.focusSessionRepository.getActiveSessionOnce()
            val strictLocked = active.isActive && active.strictMode

            container.preferencesRepository.updatePreferences { prefs ->
                val updatedTags = (prefs.customTags + cleanTag).distinct().take(12)
                prefs.copy(
                    personalStudyGoal = cleanGoal,
                    hasCompletedStudyAssistant = true,
                    hasCompletedAiVoiceCoach = true,
                    dailyFocusGoalMinutes = safeDaily,
                    selectedTag = cleanTag,
                    customTags = updatedTags,
                    pomodoroFocusMinutes = if (plan.style == StudyBlockStyle.CUSTOM_COUNTDOWN) prefs.pomodoroFocusMinutes else blockFocusMin,
                    pomodoroShortBreakMinutes = shortBreakMin,
                    defaultCountdownMinutes = if (plan.style == StudyBlockStyle.CUSTOM_COUNTDOWN) blockFocusMin else prefs.defaultCountdownMinutes,
                    strictModeDefault = if (strictLocked) prefs.strictModeDefault else plan.enableStrictMode,
                    silentFocusEnabled = plan.enableSilentFocus,
                    blockYoutubeShorts = if (strictLocked) prefs.blockYoutubeShorts else plan.blockShortFormFeeds,
                    blockInstagramReels = if (strictLocked) prefs.blockInstagramReels else plan.blockShortFormFeeds,
                    blockSnapchatSpotlight = if (strictLocked) prefs.blockSnapchatSpotlight else plan.blockShortFormFeeds,
                    blockFacebookReels = if (strictLocked) prefs.blockFacebookReels else plan.blockShortFormFeeds
                )
            }

            if (!strictLocked) {
                plan.removedAppPackages.forEach { pkg ->
                    val existingRule = container.appBlockerRepository.getRuleForPackage(pkg)
                    if (existingRule != null) {
                        container.appBlockerRepository.setAppRule(
                            packageName = pkg,
                            appName = existingRule.appName,
                            ruleType = AppRuleType.NONE,
                            dailyLimitMinutes = existingRule.dailyLimitMinutes
                        )
                    }
                }
            }

            plan.distractingApps.forEach { distraction ->
                if (!strictLocked || container.appBlockerRepository.getRuleForPackage(distraction.packageName) == null) {
                    container.appBlockerRepository.setAppRule(
                        packageName = distraction.packageName,
                        appName = distraction.appName,
                        ruleType = distraction.ruleType,
                        dailyLimitMinutes = distraction.dailyLimitMinutes
                    )
                }
            }

            if (!active.isActive) {
                container.focusSessionRepository.updateSelectedMode(mode, blockFocusMin * 60_000L)
                container.focusSessionRepository.updateSelectedTag(cleanTag)
            }

            if (plan.startNow && !active.isActive) {
                val prefs = container.preferencesRepository.preferences.first()
                FocusTimerService.startSession(
                    context = appContext,
                    mode = mode,
                    tag = cleanTag,
                    theme = prefs.selectedTheme,
                    ambientSound = prefs.selectedAmbientSound,
                    strictMode = prefs.strictModeDefault,
                    silentFocus = prefs.silentFocusEnabled,
                    targetDurationMs = blockFocusMin * 60_000L
                )
            }
        }
    }

    fun applyStudyAssistantPlan(
        goal: String,
        tag: String,
        dailyMinutes: Int,
        style: StudyBlockStyle,
        startNow: Boolean
    ) {
        applyStudyAssistantPlan(
            StudyAssistantPlan(
                goal = goal,
                tag = tag,
                dailyMinutes = dailyMinutes,
                style = style,
                distractingApps = emptyList(),
                blockShortFormFeeds = true,
                enableStrictMode = false,
                enableSilentFocus = true,
                startNow = startNow
            )
        )
    }

    fun markStudyAssistantSkipped() {
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences {
                it.copy(
                    hasCompletedStudyAssistant = true,
                    hasCompletedAiVoiceCoach = true
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. BLOCKER VIEWMODEL
// ---------------------------------------------------------------------------
enum class BlockerAppFilter(val label: String) {
    ALL("All Apps"),
    BLOCKED("Blocked"),
    PROTECTED("Protected")
}

data class BlockerUiData(
    val apps: List<InstalledAppInfo>,
    val filteredApps: List<InstalledAppInfo>,
    val blockedAppsCount: Int,
    val filter: BlockerAppFilter,
    val searchQuery: String,
    val preferences: FocusPreferences,
    val whitelistedChannels: List<WhitelistedChannel>,
    val websiteRules: List<WebsiteRule>,
    val isStrictModeLocked: Boolean,
    val isAccessibilityHealthy: Boolean,
    val isOverlayHealthy: Boolean
)

class BlockerViewModel(
    private val appContext: Context,
    private val app: RegainApplication
) : ViewModel() {

    private val container = app.container
    private val filterFlow = MutableStateFlow(BlockerAppFilter.ALL)
    private val searchFlow = MutableStateFlow("")
    private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())

    private val _uiState = MutableStateFlow<UiState<BlockerUiData>>(UiState.Loading)
    val uiState: StateFlow<UiState<BlockerUiData>> = _uiState.asStateFlow()

    init {
        loadAppsAndObserve()
    }

    fun loadAppsAndObserve() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            try {
                val initialApps = container.appBlockerRepository.loadInstalledAppsWithRules()
                installedAppsFlow.value = initialApps

                combine(
                    installedAppsFlow,
                    container.appBlockerRepository.appRules,
                    container.preferencesRepository.preferences,
                    container.appBlockerRepository.whitelistedChannels,
                    container.appBlockerRepository.websiteRules,
                    container.focusSessionRepository.activeSession,
                    filterFlow,
                    searchFlow,
                    FocusAccessibilityService.isServiceConnected
                ) { values ->
                    @Suppress("UNCHECKED_CAST")
                    val apps = values[0] as List<InstalledAppInfo>
                    @Suppress("UNCHECKED_CAST")
                    val rules = (values[1] as List<com.regainclone.focus.domain.model.AppRule>).associateBy { it.packageName }
                    val prefs = values[2] as FocusPreferences
                    @Suppress("UNCHECKED_CAST")
                    val channels = values[3] as List<WhitelistedChannel>
                    @Suppress("UNCHECKED_CAST")
                    val websites = values[4] as List<WebsiteRule>
                    val active = values[5] as ActiveTimerSnapshot
                    val filter = values[6] as BlockerAppFilter
                    val query = values[7] as String

                    val mergedApps = apps.map { appInfo ->
                        appInfo.copy(rule = rules[appInfo.packageName])
                    }

                    val filtered = mergedApps.filter { appInfo ->
                        val matchesQuery = query.isBlank() ||
                            appInfo.appName.contains(query, ignoreCase = true) ||
                            appInfo.packageName.contains(query, ignoreCase = true)
                        val matchesFilter = when (filter) {
                            BlockerAppFilter.ALL -> true
                            BlockerAppFilter.BLOCKED -> appInfo.rule != null && appInfo.rule.ruleType != AppRuleType.NONE
                            BlockerAppFilter.PROTECTED -> appInfo.isSystemProtected
                        }
                        matchesQuery && matchesFilter
                    }

                    val health = container.permissionHealthChecker.checkHealth(prefs.protectionMasterEnabled)

                    BlockerUiData(
                        apps = mergedApps,
                        filteredApps = filtered,
                        blockedAppsCount = mergedApps.count { it.rule != null && it.rule.ruleType != AppRuleType.NONE },
                        filter = filter,
                        searchQuery = query,
                        preferences = prefs,
                        whitelistedChannels = channels,
                        websiteRules = websites,
                        isStrictModeLocked = active.isActive && active.strictMode,
                        isAccessibilityHealthy = health.accessibilityEnabled,
                        isOverlayHealthy = health.overlayGranted
                    )
                }.collect { data ->
                    _uiState.value = UiState.Success(data)
                }
            } catch (t: Throwable) {
                _uiState.value = UiState.GenericError(
                    title = "Failed to load installed apps",
                    message = t.message ?: "PackageManager or Room encountered an unexpected failure.",
                    diagnosticLog = t.toDiagnosticText("BlockerViewModel")
                )
            }
        }
    }

    fun setFilter(filter: BlockerAppFilter) {
        filterFlow.value = filter
    }

    fun setSearchQuery(query: String) {
        searchFlow.value = query
    }

    fun setAppRule(appInfo: InstalledAppInfo, ruleType: AppRuleType, dailyLimitMinutes: Int) {
        viewModelScope.launch {
            val active = container.focusSessionRepository.getActiveSessionOnce()
            if (active.isActive && active.strictMode) return@launch
            container.appBlockerRepository.setAppRule(
                packageName = appInfo.packageName,
                appName = appInfo.appName,
                ruleType = ruleType,
                dailyLimitMinutes = dailyLimitMinutes
            )
        }
    }

    fun previewMindfulPauseOverlay() {
        if (!container.overlayPromptManager.canDrawOverlays()) return
        val eval = container.adaptiveFrictionEngine.evaluate("com.instagram.android")
        container.overlayPromptManager.showMindfulPauseOverlay(
            appName = "Instagram (Preview)",
            pauseDurationSeconds = eval.pauseSeconds,
            relapseRiskScore = eval.relapseRiskScore,
            onStayFocused = {},
            onOpenFiveMinutes = {}
        )
    }

    fun updatePrefs(transform: (FocusPreferences) -> FocusPreferences) {
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences(transform)
        }
    }

    fun addWhitelistedChannel(name: String) {
        viewModelScope.launch { container.appBlockerRepository.addWhitelistedChannel(name) }
    }

    fun removeWhitelistedChannel(name: String) {
        viewModelScope.launch { container.appBlockerRepository.removeWhitelistedChannel(name) }
    }

    fun addWebsiteRule(pattern: String, isStudyWhitelist: Boolean) {
        viewModelScope.launch { container.appBlockerRepository.addWebsiteRule(pattern, isStudyWhitelist) }
    }

    fun removeWebsiteRule(pattern: String) {
        viewModelScope.launch { container.appBlockerRepository.removeWebsiteRule(pattern) }
    }
}

// ---------------------------------------------------------------------------
// 3. PLANNER VIEWMODEL
// ---------------------------------------------------------------------------
data class PlannerUiData(
    val schedules: List<FocusSchedule>,
    val selectedDay: DayOfWeekBit,
    val heldNotifications: List<HeldNotification>,
    val preferences: FocusPreferences,
    val notificationListenerGranted: Boolean,
    val dndPolicyGranted: Boolean
)

class PlannerViewModel(
    private val app: RegainApplication
) : ViewModel() {

    private val container = app.container
    private val selectedDayFlow = MutableStateFlow(currentDayBit())
    private val healthTrigger = MutableStateFlow(0)

    private val _uiState = MutableStateFlow<UiState<PlannerUiData>>(UiState.Loading)
    val uiState: StateFlow<UiState<PlannerUiData>> = _uiState.asStateFlow()

    init {
        observePlanner()
    }

    private fun observePlanner() {
        viewModelScope.launch {
            try {
                combine(
                    container.scheduleRepository.schedules,
                    container.scheduleRepository.heldNotifications,
                    container.preferencesRepository.preferences,
                    selectedDayFlow,
                    healthTrigger
                ) { schedules, held, prefs, selectedDay, _ ->
                    val health = container.permissionHealthChecker.checkHealth(prefs.protectionMasterEnabled)
                    PlannerUiData(
                        schedules = schedules,
                        selectedDay = selectedDay,
                        heldNotifications = held,
                        preferences = prefs,
                        notificationListenerGranted = health.notificationListenerGranted,
                        dndPolicyGranted = health.dndPolicyGranted
                    )
                }.collect { data ->
                    _uiState.value = UiState.Success(data)
                }
            } catch (t: Throwable) {
                _uiState.value = UiState.GenericError(
                    title = "Schedule Planner failed to load",
                    message = t.message ?: "Unable to read focus schedules from database.",
                    diagnosticLog = t.toDiagnosticText("PlannerViewModel")
                )
            }
        }
    }

    fun refreshPermissions() {
        healthTrigger.value++
    }

    fun selectDay(day: DayOfWeekBit) {
        selectedDayFlow.value = day
    }

    fun saveSchedule(schedule: FocusSchedule) {
        viewModelScope.launch {
            container.scheduleRepository.upsertSchedule(schedule)
        }
    }

    fun toggleSchedule(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            container.scheduleRepository.toggleScheduleEnabled(id, enabled)
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            container.scheduleRepository.deleteSchedule(id)
        }
    }

    fun clearHeldNotifications() {
        viewModelScope.launch {
            container.scheduleRepository.clearHeldNotifications()
        }
    }

    fun toggleSilentFocus(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences { it.copy(silentFocusEnabled = enabled) }
        }
    }

    private fun currentDayBit(): DayOfWeekBit {
        return when (LocalDate.now().dayOfWeek) {
            java.time.DayOfWeek.MONDAY -> DayOfWeekBit.MON
            java.time.DayOfWeek.TUESDAY -> DayOfWeekBit.TUE
            java.time.DayOfWeek.WEDNESDAY -> DayOfWeekBit.WED
            java.time.DayOfWeek.THURSDAY -> DayOfWeekBit.THU
            java.time.DayOfWeek.FRIDAY -> DayOfWeekBit.FRI
            java.time.DayOfWeek.SATURDAY -> DayOfWeekBit.SAT
            java.time.DayOfWeek.SUNDAY -> DayOfWeekBit.SUN
        }
    }
}

// ---------------------------------------------------------------------------
// 4. INSIGHTS VIEWMODEL
// ---------------------------------------------------------------------------
class InsightsViewModel(
    private val app: RegainApplication
) : ViewModel() {

    private val container = app.container
    private val refreshTrigger = MutableStateFlow(0)

    private val _uiState = MutableStateFlow<UiState<InsightsSnapshot>>(UiState.Loading)
    val uiState: StateFlow<UiState<InsightsSnapshot>> = _uiState.asStateFlow()

    init {
        observeInsights()
    }

    private fun observeInsights() {
        viewModelScope.launch {
            try {
                combine(
                    container.preferencesRepository.preferences,
                    container.focusSessionRepository.sessionHistory,
                    refreshTrigger
                ) { prefs, sessions, _ ->
                    Pair(prefs, sessions)
                }.collect { (prefs, sessions) ->
                    if (!container.permissionHealthChecker.hasUsageStatsPermission()) {
                        _uiState.value = UiState.PermissionError(PermissionIssueType.USAGE_ACCESS)
                    } else {
                        _uiState.value = UiState.Loading
                        val snapshot = container.insightsRepository.loadInsightsSnapshot(prefs, sessions)
                        _uiState.value = UiState.Success(snapshot)
                    }
                }
            } catch (t: Throwable) {
                _uiState.value = UiState.GenericError(
                    title = "Unable to load Screen Time Insights",
                    message = t.message ?: "UsageStatsManager failed to respond.",
                    diagnosticLog = t.toDiagnosticText("InsightsViewModel")
                )
            }
        }
    }

    fun refresh() {
        refreshTrigger.value++
    }

    fun updateDailyGoals(screenGoalMin: Int, focusGoalMin: Int) {
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences {
                it.copy(
                    dailyScreenTimeGoalMinutes = screenGoalMin.coerceIn(30, 720),
                    dailyFocusGoalMinutes = focusGoalMin.coerceIn(15, 600)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. ROOMS VIEWMODEL (NETWORK-AWARE)
// ---------------------------------------------------------------------------
class RoomsViewModel(
    private val app: RegainApplication
) : ViewModel() {

    private val container = app.container

    private val _uiState = MutableStateFlow<UiState<RoomsDashboard>>(UiState.Loading)
    val uiState: StateFlow<UiState<RoomsDashboard>> = _uiState.asStateFlow()

    init {
        observeConnectivity()
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            container.networkMonitor.isOnline.collect { online ->
                if (!online) {
                    _uiState.value = UiState.NoInternet
                }
            }
        }
    }

    fun syncRooms() {
        viewModelScope.launch {
            if (!container.networkMonitor.checkCurrentConnectivity()) {
                _uiState.value = UiState.NoInternet
                return@launch
            }
            _uiState.value = UiState.Loading
            try {
                val prefs = container.preferencesRepository.preferences.first()
                val active = container.focusSessionRepository.getActiveSessionOnce()
                val history = container.focusSessionRepository.sessionHistory.first()

                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone)
                val successful = history.filter { it.completedSuccessfully }
                val todayFocus = successful
                    .filter { Instant.ofEpochMilli(it.completedAtEpochMs).atZone(zone).toLocalDate() == today }
                    .sumOf { it.durationMinutes }
                val streak = container.calculateStreakUseCase(successful, zone, today).currentStreak

                val result = container.focusRoomRepository.syncAndLoadDashboard(
                    endpoint = prefs.roomBackendEndpoint,
                    displayName = prefs.userDisplayName,
                    todayFocusMinutes = todayFocus,
                    streakDays = streak,
                    isFocusingNow = active.isActive && active.isRunning,
                    activeTag = if (active.isActive) active.tag else prefs.selectedTag
                )

                result.fold(
                    onSuccess = { dashboard -> _uiState.value = UiState.Success(dashboard) },
                    onFailure = { err ->
                        if (err is IOException) {
                            _uiState.value = UiState.NoInternet
                        } else {
                            _uiState.value = UiState.GenericError(
                                title = "Room Sync Failed",
                                message = err.message ?: "Unable to connect to focus room server.",
                                diagnosticLog = err.toDiagnosticText("RoomsViewModel.syncRooms")
                            )
                        }
                    }
                )
            } catch (t: Throwable) {
                _uiState.value = UiState.GenericError(
                    title = "Rooms Error",
                    message = t.message ?: "Unexpected multiplayer room error.",
                    diagnosticLog = t.toDiagnosticText("RoomsViewModel")
                )
            }
        }
    }

    fun joinRoom(roomId: String) {
        viewModelScope.launch {
            if (!container.networkMonitor.checkCurrentConnectivity()) {
                _uiState.value = UiState.NoInternet
                return@launch
            }
            val prefs = container.preferencesRepository.preferences.first()
            container.focusRoomRepository.joinRoom(roomId, prefs.userDisplayName, prefs.selectedTag)
            syncRooms()
        }
    }

    fun leaveRoom() {
        viewModelScope.launch {
            container.focusRoomRepository.leaveRoom()
            syncRooms()
        }
    }

    fun createRoom(name: String, topicTag: String) {
        viewModelScope.launch {
            if (!container.networkMonitor.checkCurrentConnectivity()) {
                _uiState.value = UiState.NoInternet
                return@launch
            }
            val prefs = container.preferencesRepository.preferences.first()
            container.focusRoomRepository.createRoom(name, topicTag, prefs.userDisplayName)
            syncRooms()
        }
    }

    fun updateSyncProfile(displayName: String, endpoint: String) {
        viewModelScope.launch {
            container.preferencesRepository.updatePreferences {
                it.copy(
                    userDisplayName = displayName.trim().ifBlank { "Focus Learner" },
                    roomBackendEndpoint = endpoint.trim().ifBlank { "local://demo-sync" }
                )
            }
            syncRooms()
        }
    }
}

// ---------------------------------------------------------------------------
// SHARED VIEWMODEL FACTORY
// ---------------------------------------------------------------------------
class RegainViewModelFactory(
    private val application: RegainApplication
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) ->
                HomeViewModel(application.applicationContext, application) as T
            modelClass.isAssignableFrom(BlockerViewModel::class.java) ->
                BlockerViewModel(application.applicationContext, application) as T
            modelClass.isAssignableFrom(PlannerViewModel::class.java) ->
                PlannerViewModel(application) as T
            modelClass.isAssignableFrom(InsightsViewModel::class.java) ->
                InsightsViewModel(application) as T
            modelClass.isAssignableFrom(RoomsViewModel::class.java) ->
                RoomsViewModel(application) as T
            modelClass.isAssignableFrom(AiStudyCoachViewModel::class.java) ->
                AiStudyCoachViewModel(application.applicationContext, application) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}


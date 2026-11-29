package com.regainclone.focus.ui.viewmodel

import android.content.Context
import com.regainclone.focus.RegainApplication
import com.regainclone.focus.data.system.ExamFocusserSpeechController
import com.regainclone.focus.data.system.VoiceListeningState
import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.SelectedDistractionRule
import com.regainclone.focus.domain.model.StudyAssistantPlan
import com.regainclone.focus.domain.model.StudyBlockStyle
import com.regainclone.focus.engine.algorithms.ChatRole
import com.regainclone.focus.engine.algorithms.CoachStage
import com.regainclone.focus.engine.algorithms.KnownAppOption
import com.regainclone.focus.engine.algorithms.StudyCoachAgentEngine
import com.regainclone.focus.engine.algorithms.StudyCoachState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

class AiStudyCoachViewModel(
    private val appContext: Context,
    private val app: RegainApplication
) : ViewModel() {

    private val container = app.container
    private val coachEngine = StudyCoachAgentEngine()
    val speechController = ExamFocusserSpeechController(appContext)

    private val _coachState = MutableStateFlow(StudyCoachState())
    val coachState: StateFlow<StudyCoachState> = _coachState.asStateFlow()

    private val _availableApps = MutableStateFlow<List<KnownAppOption>>(emptyList())
    val availableApps: StateFlow<List<KnownAppOption>> = _availableApps.asStateFlow()

    private val _autoSpeak = MutableStateFlow(true)
    val autoSpeak: StateFlow<Boolean> = _autoSpeak.asStateFlow()

    private var initialBlockedPackages: Set<String> = emptySet()
    private var initGeneration: Long = 0L
    @Volatile private var isScreenActive: Boolean = false

    fun initialize(initialGoal: String, initialMinutes: Int) {
        val generation = ++initGeneration
        speechController.cancelListening()
        speechController.stopSpeaking()
        speechController.clearError()
        isScreenActive = true

        // Reset synchronously so re-opening from Home never flashes stale messages or readyToApply
        val immediateState = coachEngine.createInitialState(
            initialGoal = initialGoal,
            initialMinutes = initialMinutes,
            existingRules = emptyList()
        )
        _coachState.value = immediateState

        viewModelScope.launch {
            val (mappedApps, existingRules) = withContext(Dispatchers.IO) {
                val rawApps = runCatching { container.installedAppsDataSource.loadLaunchableApps() }
                    .getOrDefault(emptyList())
                val mapped = rawApps.map { raw ->
                    KnownAppOption(
                        packageName = raw.packageName,
                        appName = raw.appName,
                        isProductiveCategory = raw.isProductiveCategory,
                        isSystemProtected = raw.isSystemProtected
                    )
                }
                val rules = runCatching {
                    container.appBlockerRepository.appRules.first()
                        .filter { it.ruleType != AppRuleType.NONE }
                        .map { rule ->
                            SelectedDistractionRule(
                                packageName = rule.packageName,
                                appName = rule.appName,
                                ruleType = rule.ruleType,
                                dailyLimitMinutes = rule.dailyLimitMinutes
                            )
                        }
                }.getOrDefault(emptyList())
                mapped to rules
            }

            if (!isScreenActive || generation != initGeneration) return@launch

            _availableApps.value = mappedApps
            initialBlockedPackages = existingRules.map { it.packageName }.toSet()

            val current = _coachState.value
            val refreshedState = if (current.messages.size <= 1 && current.draft.distractingApps.isEmpty()) {
                current.copy(draft = current.draft.copy(distractingApps = existingRules))
            } else {
                current
            }
            _coachState.value = refreshedState

            speechController.initTts {
                if (isScreenActive && generation == initGeneration && _autoSpeak.value && _coachState.value.messages.size == 1) {
                    _coachState.value.messages.firstOrNull()?.let { speechController.speak(it.text) }
                }
            }
        }
    }

    fun sendTextMessage(text: String) {
        val current = _coachState.value
        val apps = _availableApps.value
        val updated = coachEngine.processUserInput(current, text, apps, isVoiceInput = false)
        _coachState.value = updated
        speakLastAssistantReply(updated)
    }

    fun sendVoiceResult(transcript: String) {
        val current = _coachState.value
        val apps = _availableApps.value
        val updated = coachEngine.processUserInput(current, transcript, apps, isVoiceInput = true)
        _coachState.value = updated
        speakLastAssistantReply(updated)
    }

    fun selectDurationPreset(minutes: Int) {
        sendTextMessage(StudyCoachAgentEngine.formatMinutes(minutes))
    }

    fun toggleAppInDraft(option: KnownAppOption) {
        _coachState.value = coachEngine.toggleAppSelection(_coachState.value, option)
    }

    fun cycleAppRuleInDraft(packageName: String) {
        _coachState.value = coachEngine.cycleAppRule(_coachState.value, packageName)
    }

    fun confirmAppsAndAdvance() {
        val updated = coachEngine.advanceFromAppPicker(_coachState.value)
        _coachState.value = updated
        speakLastAssistantReply(updated)
    }

    fun jumpToStage(stage: CoachStage) {
        val updated = coachEngine.jumpToStage(_coachState.value, stage)
        _coachState.value = updated
        speakLastAssistantReply(updated)
    }

    fun updatePacingStyle(style: StudyBlockStyle) {
        _coachState.value = coachEngine.updateSettings(_coachState.value, pacingStyle = style)
    }

    fun toggleStrictModeInDraft() {
        val current = _coachState.value.draft
        _coachState.value = coachEngine.updateSettings(
            _coachState.value,
            enableStrictMode = !current.enableStrictMode
        )
    }

    fun toggleSilentFocusInDraft() {
        val current = _coachState.value.draft
        _coachState.value = coachEngine.updateSettings(
            _coachState.value,
            enableSilentFocus = !current.enableSilentFocus
        )
    }

    fun toggleShortFormBlockInDraft() {
        val current = _coachState.value.draft
        _coachState.value = coachEngine.updateSettings(
            _coachState.value,
            blockShortFormFeeds = !current.blockShortFormFeeds
        )
    }

    fun toggleAutoSpeak() {
        _autoSpeak.value = !_autoSpeak.value
        if (!_autoSpeak.value) {
            speechController.stopSpeaking()
        }
    }

    fun startVoiceInput() {
        speechController.startListening { transcript ->
            sendVoiceResult(transcript)
        }
    }

    fun cancelVoiceInput() {
        speechController.cancelListening()
    }

    fun stopVoiceAndSpeech() {
        isScreenActive = false
        speechController.cancelListening()
        speechController.stopSpeaking()
    }

    fun consumeReadyToApply() {
        _coachState.value = _coachState.value.copy(
            readyToApply = false,
            startImmediatelyRequested = false
        )
    }

    fun buildFinalPlan(startNow: Boolean): StudyAssistantPlan {
        val draft = _coachState.value.draft
        val currentPkgs = draft.distractingApps.map { it.packageName }.toSet()
        val removedPkgs = initialBlockedPackages.filterNot { it in currentPkgs }
        return StudyAssistantPlan(
            goal = draft.examGoal.ifBlank { "Study" },
            tag = draft.focusTag.ifBlank { "Exam Prep" },
            dailyMinutes = draft.dailyFocusMinutes,
            style = draft.pacingStyle,
            distractingApps = draft.distractingApps,
            blockShortFormFeeds = draft.blockShortFormFeeds,
            enableStrictMode = draft.enableStrictMode,
            enableSilentFocus = draft.enableSilentFocus,
            startNow = startNow,
            removedAppPackages = removedPkgs
        )
    }

    private fun speakLastAssistantReply(state: StudyCoachState) {
        if (!isScreenActive || !_autoSpeak.value) return
        val lastAssistant = state.messages.lastOrNull { it.role == ChatRole.ASSISTANT }
        lastAssistant?.let { speechController.speak(it.text) }
    }

    override fun onCleared() {
        super.onCleared()
        speechController.shutdown()
    }
}


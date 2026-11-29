package com.regainclone.focus.engine.algorithms

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class FocusDfaState {
    IDLE,
    MINDFUL_PAUSE,
    TEMP_PASS,
    FOCUS_ACTIVE,
    BREAK_PHASE,
    STRICT_LOCKED,
    TAMPER_INTERCEPT
}

sealed interface FocusDfaEvent {
    data class StartSession(val strictMode: Boolean, val tag: String) : FocusDfaEvent
    data class AppOpened(val packageName: String, val requiresMindfulPause: Boolean) : FocusDfaEvent
    data class PauseCompleted(val packageName: String) : FocusDfaEvent
    data class GrantTempPass(val packageName: String, val durationMinutes: Int) : FocusDfaEvent
    data object PhaseSwitchToBreak : FocusDfaEvent
    data class PhaseSwitchToFocus(val strictMode: Boolean) : FocusDfaEvent
    data class TamperDetected(val reason: String) : FocusDfaEvent
    data object TimerExpired : FocusDfaEvent
    data object EmergencyReset : FocusDfaEvent
}

sealed interface DfaTransitionResult {
    data class Accepted(
        val previousState: FocusDfaState,
        val nextState: FocusDfaState,
        val reason: String
    ) : DfaTransitionResult

    data class Rejected(
        val currentState: FocusDfaState,
        val reason: String
    ) : DfaTransitionResult
}

data class FocusDfaSnapshot(
    val state: FocusDfaState = FocusDfaState.IDLE,
    val returnStateAfterPause: FocusDfaState = FocusDfaState.IDLE,
    val strictLockOrigin: Boolean = false,
    val activePackage: String? = null,
    val lastTransitionReason: String = "Initialized",
    val lastTransitionEpochMs: Long = System.currentTimeMillis()
)

class FocusStateMachine(initialState: FocusDfaState = FocusDfaState.IDLE) {
    private val mutex = Mutex()
    private val _snapshot = MutableStateFlow(
        FocusDfaSnapshot(
            state = initialState,
            strictLockOrigin = initialState == FocusDfaState.STRICT_LOCKED
        )
    )
    val snapshot: StateFlow<FocusDfaSnapshot> = _snapshot.asStateFlow()

    val currentState: FocusDfaState
        get() = _snapshot.value.state

    suspend fun restore(state: FocusDfaState, reason: String = "Restored from Room"): Unit = mutex.withLock {
        _snapshot.value = FocusDfaSnapshot(
            state = state,
            returnStateAfterPause = if (state == FocusDfaState.STRICT_LOCKED) FocusDfaState.STRICT_LOCKED else FocusDfaState.IDLE,
            strictLockOrigin = state == FocusDfaState.STRICT_LOCKED,
            lastTransitionReason = reason,
            lastTransitionEpochMs = System.currentTimeMillis()
        )
    }

    suspend fun dispatch(event: FocusDfaEvent): DfaTransitionResult = mutex.withLock {
        val current = _snapshot.value
        val result = evaluateTransition(current, event)
        if (result is DfaTransitionResult.Accepted) {
            val nextReturnState = when (result.nextState) {
                FocusDfaState.MINDFUL_PAUSE -> if (current.state == FocusDfaState.MINDFUL_PAUSE) current.returnStateAfterPause else current.state
                FocusDfaState.FOCUS_ACTIVE,
                FocusDfaState.STRICT_LOCKED,
                FocusDfaState.BREAK_PHASE,
                FocusDfaState.IDLE -> result.nextState
                else -> current.returnStateAfterPause
            }
            val nextStrictOrigin = when (event) {
                is FocusDfaEvent.StartSession -> event.strictMode
                is FocusDfaEvent.PhaseSwitchToFocus -> event.strictMode
                is FocusDfaEvent.TimerExpired, is FocusDfaEvent.EmergencyReset -> false
                else -> current.strictLockOrigin || result.nextState == FocusDfaState.STRICT_LOCKED
            }
            val pkg = when (event) {
                is FocusDfaEvent.AppOpened -> event.packageName
                is FocusDfaEvent.GrantTempPass -> event.packageName
                is FocusDfaEvent.PauseCompleted -> event.packageName
                else -> if (result.nextState == FocusDfaState.IDLE) null else current.activePackage
            }
            _snapshot.value = FocusDfaSnapshot(
                state = result.nextState,
                returnStateAfterPause = nextReturnState,
                strictLockOrigin = nextStrictOrigin,
                activePackage = pkg,
                lastTransitionReason = result.reason,
                lastTransitionEpochMs = System.currentTimeMillis()
            )
        }
        result
    }

    fun evaluateTransition(current: FocusDfaSnapshot, event: FocusDfaEvent): DfaTransitionResult {
        val state = current.state

        if (event is FocusDfaEvent.EmergencyReset) {
            return DfaTransitionResult.Accepted(state, FocusDfaState.IDLE, "Emergency reset to IDLE")
        }

        return when (state) {
            FocusDfaState.IDLE -> when (event) {
                is FocusDfaEvent.StartSession -> {
                    val next = if (event.strictMode) FocusDfaState.STRICT_LOCKED else FocusDfaState.FOCUS_ACTIVE
                    DfaTransitionResult.Accepted(state, next, "Started ${event.tag} session (strict=${event.strictMode})")
                }
                is FocusDfaEvent.AppOpened -> {
                    if (event.requiresMindfulPause) {
                        DfaTransitionResult.Accepted(state, FocusDfaState.MINDFUL_PAUSE, "Mindful pause triggered for ${event.packageName}")
                    } else {
                        DfaTransitionResult.Accepted(state, FocusDfaState.IDLE, "Allowed ${event.packageName} in IDLE")
                    }
                }
                else -> DfaTransitionResult.Rejected(state, "Illegal event $event from IDLE")
            }

            FocusDfaState.MINDFUL_PAUSE -> when (event) {
                is FocusDfaEvent.GrantTempPass -> DfaTransitionResult.Accepted(
                    state,
                    FocusDfaState.TEMP_PASS,
                    "Granted ${event.durationMinutes}m pass for ${event.packageName}"
                )
                is FocusDfaEvent.PauseCompleted -> {
                    val resumeState = if (current.returnStateAfterPause == FocusDfaState.MINDFUL_PAUSE) {
                        FocusDfaState.IDLE
                    } else {
                        current.returnStateAfterPause
                    }
                    DfaTransitionResult.Accepted(state, resumeState, "User stayed focused after mindful pause")
                }
                is FocusDfaEvent.StartSession -> {
                    val next = if (event.strictMode) FocusDfaState.STRICT_LOCKED else FocusDfaState.FOCUS_ACTIVE
                    DfaTransitionResult.Accepted(state, next, "Started session from mindful pause")
                }
                is FocusDfaEvent.TimerExpired -> DfaTransitionResult.Accepted(state, FocusDfaState.IDLE, "Mindful pause closed")
                else -> DfaTransitionResult.Rejected(state, "Illegal event $event during MINDFUL_PAUSE")
            }

            FocusDfaState.TEMP_PASS -> when (event) {
                is FocusDfaEvent.TimerExpired -> DfaTransitionResult.Accepted(state, FocusDfaState.IDLE, "Temporary pass expired")
                is FocusDfaEvent.StartSession -> {
                    val next = if (event.strictMode) FocusDfaState.STRICT_LOCKED else FocusDfaState.FOCUS_ACTIVE
                    DfaTransitionResult.Accepted(state, next, "Session started, overriding temp pass")
                }
                is FocusDfaEvent.AppOpened -> {
                    if (event.requiresMindfulPause) {
                        DfaTransitionResult.Accepted(state, FocusDfaState.MINDFUL_PAUSE, "Mindful pause required for ${event.packageName}")
                    } else {
                        DfaTransitionResult.Accepted(state, FocusDfaState.TEMP_PASS, "Temp pass active for ${event.packageName}")
                    }
                }
                else -> DfaTransitionResult.Rejected(state, "Illegal event $event during TEMP_PASS")
            }

            FocusDfaState.FOCUS_ACTIVE -> when (event) {
                is FocusDfaEvent.PhaseSwitchToBreak -> DfaTransitionResult.Accepted(state, FocusDfaState.BREAK_PHASE, "Entered break phase")
                is FocusDfaEvent.TamperDetected -> DfaTransitionResult.Accepted(state, FocusDfaState.TAMPER_INTERCEPT, event.reason)
                is FocusDfaEvent.TimerExpired -> DfaTransitionResult.Accepted(state, FocusDfaState.IDLE, "Focus timer completed")
                is FocusDfaEvent.AppOpened -> {
                    if (event.requiresMindfulPause) {
                        DfaTransitionResult.Accepted(state, FocusDfaState.MINDFUL_PAUSE, "Mindful pause during focus for ${event.packageName}")
                    } else {
                        DfaTransitionResult.Accepted(state, FocusDfaState.FOCUS_ACTIVE, "Focus active")
                    }
                }
                else -> DfaTransitionResult.Rejected(state, "Illegal event $event during FOCUS_ACTIVE")
            }

            FocusDfaState.BREAK_PHASE -> when (event) {
                is FocusDfaEvent.PhaseSwitchToFocus -> {
                    val next = if (event.strictMode) FocusDfaState.STRICT_LOCKED else FocusDfaState.FOCUS_ACTIVE
                    DfaTransitionResult.Accepted(state, next, "Returned to focus from break")
                }
                is FocusDfaEvent.TimerExpired -> DfaTransitionResult.Accepted(state, FocusDfaState.IDLE, "Focus cycle finished")
                is FocusDfaEvent.AppOpened -> {
                    if (event.requiresMindfulPause) {
                        DfaTransitionResult.Accepted(state, FocusDfaState.MINDFUL_PAUSE, "Mindful pause on break for ${event.packageName}")
                    } else {
                        DfaTransitionResult.Accepted(state, FocusDfaState.BREAK_PHASE, "Break active")
                    }
                }
                else -> DfaTransitionResult.Rejected(state, "Illegal event $event during BREAK_PHASE")
            }

            FocusDfaState.STRICT_LOCKED -> when (event) {
                is FocusDfaEvent.TamperDetected -> DfaTransitionResult.Accepted(state, FocusDfaState.TAMPER_INTERCEPT, event.reason)
                is FocusDfaEvent.TimerExpired -> DfaTransitionResult.Accepted(state, FocusDfaState.IDLE, "Strict session completed")
                is FocusDfaEvent.PhaseSwitchToBreak -> DfaTransitionResult.Accepted(state, FocusDfaState.BREAK_PHASE, "Strict cycle break")
                is FocusDfaEvent.AppOpened -> {
                    if (event.requiresMindfulPause) {
                        DfaTransitionResult.Rejected(state, "Temp pass / mindful prompt bypassed: strict lock active")
                    } else {
                        DfaTransitionResult.Accepted(state, FocusDfaState.STRICT_LOCKED, "Allowed essential app during strict lock")
                    }
                }
                else -> DfaTransitionResult.Rejected(state, "Strict lock rejects $event")
            }

            FocusDfaState.TAMPER_INTERCEPT -> when (event) {
                is FocusDfaEvent.PauseCompleted,
                is FocusDfaEvent.PhaseSwitchToFocus -> {
                    val target = if (current.strictLockOrigin) FocusDfaState.STRICT_LOCKED else FocusDfaState.FOCUS_ACTIVE
                    DfaTransitionResult.Accepted(state, target, "Returned to protected state after tamper intercept")
                }
                is FocusDfaEvent.TimerExpired -> DfaTransitionResult.Accepted(state, FocusDfaState.IDLE, "Session ended after tamper lock")
                else -> DfaTransitionResult.Rejected(state, "Illegal event $event during TAMPER_INTERCEPT")
            }
        }
    }
}


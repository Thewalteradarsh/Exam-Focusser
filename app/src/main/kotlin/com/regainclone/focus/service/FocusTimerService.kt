package com.regainclone.focus.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.regainclone.focus.MainActivity
import com.regainclone.focus.R
import com.regainclone.focus.RegainApplication
import com.regainclone.focus.domain.model.ActiveTimerSnapshot
import com.regainclone.focus.domain.model.AmbientSound
import com.regainclone.focus.domain.model.FocusSessionRecord
import com.regainclone.focus.domain.model.FocusTheme
import com.regainclone.focus.domain.model.PomodoroPhase
import com.regainclone.focus.domain.model.TimerMode
import com.regainclone.focus.engine.algorithms.FocusDfaEvent
import com.regainclone.focus.engine.algorithms.FocusDfaState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickJob: Job? = null
    private var previousDndFilter: Int? = null
    private var dndAppliedByService = false
    @Volatile private var isForegroundActive = false

    private val app by lazy { application as RegainApplication }
    private val sessionRepo by lazy { app.container.focusSessionRepository }
    private val prefsRepo by lazy { app.container.preferencesRepository }
    private val audioEngine by lazy { app.container.ambientAudioEngine }
    private val stateMachine by lazy { app.container.focusStateMachine }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_RESTORE_ON_BOOT

        when (action) {
            ACTION_START -> {
                val mode = intent?.getStringExtra(EXTRA_MODE)?.let {
                    runCatching { TimerMode.valueOf(it) }.getOrNull()
                } ?: TimerMode.POMODORO
                val tag = intent?.getStringExtra(EXTRA_TAG) ?: "Deep Work"
                val theme = intent?.getStringExtra(EXTRA_THEME)?.let {
                    runCatching { FocusTheme.valueOf(it) }.getOrNull()
                } ?: FocusTheme.OBSIDIAN_MINT
                val sound = intent?.getStringExtra(EXTRA_AMBIENT)?.let {
                    runCatching { AmbientSound.valueOf(it) }.getOrNull()
                } ?: AmbientSound.NONE
                val strictMode = intent?.getBooleanExtra(EXTRA_STRICT, false) ?: false
                val silentFocus = intent?.getBooleanExtra(EXTRA_SILENT, true) ?: true
                val targetMs = intent?.getLongExtra(EXTRA_TARGET_MS, 25 * 60_000L) ?: (25 * 60_000L)
                val scheduleId = intent?.getLongExtra(EXTRA_SCHEDULE_ID, -1L)?.takeIf { it > 0L }

                serviceScope.launch {
                    val prefs = prefsRepo.preferences.first()
                    stateMachine.dispatch(FocusDfaEvent.StartSession(strictMode, tag))
                    val dfaState = stateMachine.currentState
                    val now = System.currentTimeMillis()
                    val snapshot = ActiveTimerSnapshot(
                        isActive = true,
                        isRunning = true,
                        isPaused = false,
                        mode = mode,
                        pomodoroPhase = PomodoroPhase.FOCUS,
                        currentCycle = 1,
                        totalCycles = prefs.pomodoroCyclesBeforeLongBreak,
                        tag = tag,
                        theme = theme,
                        ambientSound = sound,
                        strictMode = strictMode,
                        silentFocus = silentFocus,
                        targetDurationMs = targetMs,
                        remainingMs = targetMs,
                        elapsedMs = 0L,
                        startedAtEpochMs = now,
                        lastUpdatedEpochMs = now,
                        activeScheduleId = scheduleId,
                        dfaState = dfaState
                    )
                    sessionRepo.saveActiveSession(snapshot)
                    promoteToForeground(snapshot)
                    applySilentFocusAndAudio(snapshot, prefs.ambientVolume)
                    startTicker()
                }
            }

            ACTION_PAUSE -> {
                serviceScope.launch {
                    val current = sessionRepo.getActiveSessionOnce()
                    if (current.isActive && !current.strictMode) {
                        val paused = current.copy(
                            isRunning = false,
                            isPaused = true,
                            lastUpdatedEpochMs = System.currentTimeMillis(),
                            dfaState = stateMachine.currentState
                        )
                        sessionRepo.saveActiveSession(paused)
                        audioEngine.stop()
                        SilentFocusState.setSilentFocus(false, paused.tag)
                        updateNotification(paused)
                        tickJob?.cancel()
                    }
                }
            }

            ACTION_RESUME -> {
                serviceScope.launch {
                    val current = sessionRepo.getActiveSessionOnce()
                    if (current.isActive && current.isPaused) {
                        val prefs = prefsRepo.preferences.first()
                        val resumed = current.copy(
                            isRunning = true,
                            isPaused = false,
                            lastUpdatedEpochMs = System.currentTimeMillis(),
                            dfaState = stateMachine.currentState
                        )
                        sessionRepo.saveActiveSession(resumed)
                        promoteToForeground(resumed)
                        applySilentFocusAndAudio(resumed, prefs.ambientVolume)
                        startTicker()
                    }
                }
            }

            ACTION_STOP -> {
                val forceStop = intent?.getBooleanExtra(EXTRA_FORCE_STOP, false) ?: false
                serviceScope.launch {
                    val current = sessionRepo.getActiveSessionOnce()
                    if (current.strictMode && !forceStop) return@launch
                    if (forceStop) {
                        stateMachine.dispatch(FocusDfaEvent.EmergencyReset)
                    } else {
                        stateMachine.dispatch(FocusDfaEvent.TimerExpired)
                    }
                    finalizeSession(
                        current,
                        completedSuccessfully = current.mode == TimerMode.STOPWATCH && current.elapsedMs >= 60_000L
                    )
                }
            }

            ACTION_UPDATE_SOUND -> {
                val sound = intent?.getStringExtra(EXTRA_AMBIENT)?.let {
                    runCatching { AmbientSound.valueOf(it) }.getOrNull()
                } ?: AmbientSound.NONE
                val volume = intent?.getFloatExtra(EXTRA_VOLUME, 0.55f) ?: 0.55f
                serviceScope.launch {
                    val current = sessionRepo.getActiveSessionOnce()
                    val updated = current.copy(ambientSound = sound)
                    sessionRepo.saveActiveSession(updated)
                    if (isForegroundActive && updated.isActive && updated.isRunning &&
                        (updated.mode != TimerMode.POMODORO || updated.pomodoroPhase == PomodoroPhase.FOCUS)
                    ) {
                        audioEngine.start(sound, volume)
                    } else {
                        audioEngine.stop()
                    }
                }
            }

            ACTION_UPDATE_VOLUME -> {
                val volume = intent?.getFloatExtra(EXTRA_VOLUME, 0.55f) ?: 0.55f
                if (isForegroundActive) {
                    audioEngine.updateVolume(volume)
                }
            }

            ACTION_RESTORE_ON_BOOT -> {
                serviceScope.launch {
                    restoreSessionFromRoom()
                }
            }
        }

        return START_STICKY
    }

    private suspend fun restoreSessionFromRoom() {
        val current = sessionRepo.getActiveSessionOnce()
        if (!current.isActive) {
            stateMachine.restore(FocusDfaState.IDLE, "No active session on boot")
            stopSelf()
            return
        }
        stateMachine.restore(current.dfaState, "Restored session DFA state")
        val prefs = prefsRepo.preferences.first()
        val now = System.currentTimeMillis()

        if (!current.isRunning || current.isPaused) {
            promoteToForeground(current)
            return
        }

        val deltaMs = (now - current.lastUpdatedEpochMs).coerceAtLeast(0L)
        if (current.mode == TimerMode.STOPWATCH) {
            val updated = current.copy(
                elapsedMs = current.elapsedMs + deltaMs,
                lastUpdatedEpochMs = now,
                dfaState = stateMachine.currentState
            )
            sessionRepo.saveActiveSession(updated)
            promoteToForeground(updated)
            applySilentFocusAndAudio(updated, prefs.ambientVolume)
            startTicker()
        } else {
            val newRemaining = current.remainingMs - deltaMs
            if (newRemaining <= 0L) {
                handlePhaseOrTimerCompletion(current)
            } else {
                val updated = current.copy(
                    remainingMs = newRemaining,
                    elapsedMs = current.elapsedMs + deltaMs,
                    lastUpdatedEpochMs = now,
                    dfaState = stateMachine.currentState
                )
                sessionRepo.saveActiveSession(updated)
                promoteToForeground(updated)
                applySilentFocusAndAudio(updated, prefs.ambientVolume)
                startTicker()
            }
        }
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            var ticksSincePersist = 0
            while (isActive) {
                delay(1000L)
                val current = sessionRepo.getActiveSessionOnce()
                if (!current.isActive || !current.isRunning || current.isPaused) break
                val now = System.currentTimeMillis()
                val delta = (now - current.lastUpdatedEpochMs).coerceIn(100L, 5000L)

                if (current.mode == TimerMode.STOPWATCH) {
                    val updated = current.copy(
                        elapsedMs = current.elapsedMs + delta,
                        lastUpdatedEpochMs = now,
                        dfaState = stateMachine.currentState
                    )
                    ticksSincePersist++
                    sessionRepo.updateLiveSessionInMemory(updated)
                    if (ticksSincePersist % 15 == 0) {
                        sessionRepo.saveActiveSession(updated)
                    }
                    if (ticksSincePersist % 2 == 0) updateNotification(updated)
                } else {
                    val nextRemaining = (current.remainingMs - delta).coerceAtLeast(0L)
                    val nextElapsed = current.elapsedMs + delta
                    if (nextRemaining <= 0L) {
                        handlePhaseOrTimerCompletion(
                            current.copy(
                                elapsedMs = nextElapsed,
                                lastUpdatedEpochMs = now,
                                dfaState = stateMachine.currentState
                            )
                        )
                        break
                    } else {
                        val updated = current.copy(
                            remainingMs = nextRemaining,
                            elapsedMs = nextElapsed,
                            lastUpdatedEpochMs = now,
                            dfaState = stateMachine.currentState
                        )
                        ticksSincePersist++
                        sessionRepo.updateLiveSessionInMemory(updated)
                        if (ticksSincePersist % 15 == 0) {
                            sessionRepo.saveActiveSession(updated)
                        }
                        if (ticksSincePersist % 2 == 0) updateNotification(updated)
                    }
                }
            }
        }
    }

    private suspend fun handlePhaseOrTimerCompletion(snapshot: ActiveTimerSnapshot) {
        val prefs = prefsRepo.preferences.first()
        if (snapshot.mode == TimerMode.POMODORO) {
            if (snapshot.pomodoroPhase == PomodoroPhase.FOCUS) {
                val focusMinutes = (snapshot.targetDurationMs / 60_000L).toInt().coerceAtLeast(1)
                sessionRepo.recordCompletedSession(
                    FocusSessionRecord(
                        tag = snapshot.tag,
                        mode = TimerMode.POMODORO,
                        durationMinutes = focusMinutes,
                        completedAtEpochMs = System.currentTimeMillis(),
                        strictModeUsed = snapshot.strictMode,
                        completedSuccessfully = true
                    )
                )
                stateMachine.dispatch(FocusDfaEvent.PhaseSwitchToBreak)
                val isLongBreak = snapshot.currentCycle >= snapshot.totalCycles
                val nextPhase = if (isLongBreak) PomodoroPhase.LONG_BREAK else PomodoroPhase.SHORT_BREAK
                val nextDurationMs = if (isLongBreak) {
                    prefs.pomodoroLongBreakMinutes * 60_000L
                } else {
                    prefs.pomodoroShortBreakMinutes * 60_000L
                }
                val nextSnapshot = snapshot.copy(
                    pomodoroPhase = nextPhase,
                    targetDurationMs = nextDurationMs,
                    remainingMs = nextDurationMs,
                    elapsedMs = 0L,
                    lastUpdatedEpochMs = System.currentTimeMillis(),
                    dfaState = stateMachine.currentState
                )
                sessionRepo.saveActiveSession(nextSnapshot)
                audioEngine.stop()
                SilentFocusState.setSilentFocus(false, snapshot.tag)
                restoreDndIfApplied()
                notifyMilestone("Focus block complete!", "Time for a ${nextPhase.displayName.lowercase()}.")
                updateNotification(nextSnapshot)
                startTicker()
            } else {
                stateMachine.dispatch(FocusDfaEvent.PhaseSwitchToFocus(snapshot.strictMode))
                val nextCycle = if (snapshot.pomodoroPhase == PomodoroPhase.LONG_BREAK) 1 else snapshot.currentCycle + 1
                val nextDurationMs = prefs.pomodoroFocusMinutes * 60_000L
                val nextSnapshot = snapshot.copy(
                    pomodoroPhase = PomodoroPhase.FOCUS,
                    currentCycle = nextCycle,
                    targetDurationMs = nextDurationMs,
                    remainingMs = nextDurationMs,
                    elapsedMs = 0L,
                    lastUpdatedEpochMs = System.currentTimeMillis(),
                    dfaState = stateMachine.currentState
                )
                sessionRepo.saveActiveSession(nextSnapshot)
                applySilentFocusAndAudio(nextSnapshot, prefs.ambientVolume)
                notifyMilestone("Break finished", "Cycle $nextCycle/${snapshot.totalCycles} Focus started.")
                updateNotification(nextSnapshot)
                startTicker()
            }
        } else {
            stateMachine.dispatch(FocusDfaEvent.TimerExpired)
            finalizeSession(snapshot, completedSuccessfully = true)
            notifyMilestone("Focus session complete!", "Great work on ${snapshot.tag}.")
        }
    }

    private suspend fun finalizeSession(snapshot: ActiveTimerSnapshot, completedSuccessfully: Boolean) {
        tickJob?.cancel()
        audioEngine.stop()
        SilentFocusState.setSilentFocus(false, snapshot.tag)
        restoreDndIfApplied()

        val minutesCompleted = when {
            snapshot.mode == TimerMode.STOPWATCH -> (snapshot.elapsedMs / 60_000L).toInt()
            completedSuccessfully -> (snapshot.targetDurationMs / 60_000L).toInt()
            else -> (snapshot.elapsedMs / 60_000L).toInt()
        }

        if (minutesCompleted >= 1 && completedSuccessfully) {
            sessionRepo.recordCompletedSession(
                FocusSessionRecord(
                    tag = snapshot.tag,
                    mode = snapshot.mode,
                    durationMinutes = minutesCompleted,
                    completedAtEpochMs = System.currentTimeMillis(),
                    strictModeUsed = snapshot.strictMode,
                    completedSuccessfully = true
                )
            )
        }
        sessionRepo.clearActiveSession()
        isForegroundActive = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun applySilentFocusAndAudio(snapshot: ActiveTimerSnapshot, volume: Float) {
        val isFocusWork = snapshot.mode != TimerMode.POMODORO || snapshot.pomodoroPhase == PomodoroPhase.FOCUS
        if (isFocusWork) {
            if (isForegroundActive && snapshot.ambientSound != AmbientSound.NONE) {
                audioEngine.start(snapshot.ambientSound, volume)
            } else {
                audioEngine.stop()
            }
            if (snapshot.silentFocus) {
                SilentFocusState.setSilentFocus(true, snapshot.tag)
                enableDndIfPermitted()
            }
        } else {
            audioEngine.stop()
            SilentFocusState.setSilentFocus(false, snapshot.tag)
            restoreDndIfApplied()
        }
    }

    private fun enableDndIfPermitted() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.isNotificationPolicyAccessGranted && !dndAppliedByService) {
            runCatching {
                previousDndFilter = nm.currentInterruptionFilter
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                dndAppliedByService = true
            }
        }
    }

    private fun restoreDndIfApplied() {
        if (!dndAppliedByService) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.isNotificationPolicyAccessGranted) {
            runCatching {
                nm.setInterruptionFilter(previousDndFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL)
            }
        }
        dndAppliedByService = false
        previousDndFilter = null
    }

    private fun promoteToForeground(snapshot: ActiveTimerSnapshot) {
        val notification = buildNotification(snapshot)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForegroundActive = true
    }

    private fun updateNotification(snapshot: ActiveTimerSnapshot) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(snapshot))
    }

    private fun buildNotification(snapshot: ActiveTimerSnapshot): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timeText = if (snapshot.mode == TimerMode.STOPWATCH) {
            formatDuration(snapshot.elapsedMs)
        } else {
            formatDuration(snapshot.remainingMs)
        }

        val phasePrefix = if (snapshot.mode == TimerMode.POMODORO) {
            "${snapshot.pomodoroPhase.displayName} (${snapshot.currentCycle}/${snapshot.totalCycles})"
        } else {
            snapshot.mode.displayName
        }

        // Standard NotificationCompat template with compact vector icon (API 37 safe)
        val builder = NotificationCompat.Builder(this, RegainApplication.CHANNEL_FOCUS_TIMER)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle("${snapshot.tag} • $timeText")
            .setContentText(
                buildString {
                    append(phasePrefix)
                    if (snapshot.strictMode) append(" • Strict Shield Locked")
                    if (snapshot.isPaused) append(" • Paused")
                }
            )
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)

        if (!snapshot.strictMode) {
            if (snapshot.isPaused) {
                val resumePending = PendingIntent.getService(
                    this,
                    1,
                    Intent(this, FocusTimerService::class.java).setAction(ACTION_RESUME),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, "Resume", resumePending)
            } else {
                val pausePending = PendingIntent.getService(
                    this,
                    2,
                    Intent(this, FocusTimerService::class.java).setAction(ACTION_PAUSE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, "Pause", pausePending)
            }

            val stopPending = PendingIntent.getService(
                this,
                3,
                Intent(this, FocusTimerService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "End", stopPending)
        }

        return builder.build()
    }

    private fun notifyMilestone(title: String, body: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openPending = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, RegainApplication.CHANNEL_FOCUS_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()
        nm.notify(NOTIFICATION_ID + 1, notification)
    }

    override fun onDestroy() {
        isForegroundActive = false
        tickJob?.cancel()
        audioEngine.stop()
        SilentFocusState.setSilentFocus(false, "")
        restoreDndIfApplied()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4101
        const val ACTION_START = "com.regainclone.focus.action.START"
        const val ACTION_PAUSE = "com.regainclone.focus.action.PAUSE"
        const val ACTION_RESUME = "com.regainclone.focus.action.RESUME"
        const val ACTION_STOP = "com.regainclone.focus.action.STOP"
        const val ACTION_UPDATE_SOUND = "com.regainclone.focus.action.UPDATE_SOUND"
        const val ACTION_UPDATE_VOLUME = "com.regainclone.focus.action.UPDATE_VOLUME"
        const val ACTION_RESTORE_ON_BOOT = "com.regainclone.focus.action.RESTORE_ON_BOOT"

        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_TAG = "extra_tag"
        const val EXTRA_THEME = "extra_theme"
        const val EXTRA_AMBIENT = "extra_ambient"
        const val EXTRA_VOLUME = "extra_volume"
        const val EXTRA_STRICT = "extra_strict"
        const val EXTRA_SILENT = "extra_silent"
        const val EXTRA_TARGET_MS = "extra_target_ms"
        const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
        const val EXTRA_FORCE_STOP = "extra_force_stop"

        fun startSession(
            context: Context,
            mode: TimerMode,
            tag: String,
            theme: FocusTheme,
            ambientSound: AmbientSound,
            strictMode: Boolean,
            silentFocus: Boolean,
            targetDurationMs: Long
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode.name)
                putExtra(EXTRA_TAG, tag)
                putExtra(EXTRA_THEME, theme.name)
                putExtra(EXTRA_AMBIENT, ambientSound.name)
                putExtra(EXTRA_STRICT, strictMode)
                putExtra(EXTRA_SILENT, silentFocus)
                putExtra(EXTRA_TARGET_MS, targetDurationMs)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startScheduledSession(
            context: Context,
            scheduleId: Long,
            tag: String,
            durationMinutes: Int,
            strictMode: Boolean,
            silentFocus: Boolean
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, TimerMode.COUNTDOWN.name)
                putExtra(EXTRA_TAG, tag)
                putExtra(EXTRA_STRICT, strictMode)
                putExtra(EXTRA_SILENT, silentFocus)
                putExtra(EXTRA_TARGET_MS, durationMinutes * 60_000L)
                putExtra(EXTRA_SCHEDULE_ID, scheduleId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pauseSession(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_PAUSE))
        }

        fun resumeSession(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, FocusTimerService::class.java).setAction(ACTION_RESUME)
            )
        }

        fun stopSession(context: Context, forceStop: Boolean = false) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_FORCE_STOP, forceStop)
            }
            context.startService(intent)
        }

        fun updateAmbientSound(context: Context, sound: AmbientSound, volume: Float) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_UPDATE_SOUND
                putExtra(EXTRA_AMBIENT, sound.name)
                putExtra(EXTRA_VOLUME, volume)
            }
            context.startService(intent)
        }

        fun updateAmbientVolume(context: Context, volume: Float) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_UPDATE_VOLUME
                putExtra(EXTRA_VOLUME, volume)
            }
            context.startService(intent)
        }

        fun restoreOnBoot(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).setAction(ACTION_RESTORE_ON_BOOT)
            ContextCompat.startForegroundService(context, intent)
        }

        fun formatDuration(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                "%02d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%02d:%02d".format(minutes, seconds)
            }
        }
    }
}

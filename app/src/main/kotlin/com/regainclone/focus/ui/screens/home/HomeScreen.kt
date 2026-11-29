package com.regainclone.focus.ui.screens.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.regainclone.focus.R
import com.regainclone.focus.domain.model.AmbientSound
import com.regainclone.focus.domain.model.CompanionMood
import com.regainclone.focus.domain.model.CompanionState
import com.regainclone.focus.domain.model.DefaultFocusTags
import com.regainclone.focus.domain.model.FocusTheme
import com.regainclone.focus.domain.model.HealthPillStatus
import com.regainclone.focus.domain.model.PermissionIssueType
import com.regainclone.focus.domain.model.TimerMode
import com.regainclone.focus.domain.model.UiState
import com.regainclone.focus.service.FocusTimerService
import com.regainclone.focus.ui.screens.state.AppLoadFailureScreen
import com.regainclone.focus.ui.screens.state.LoadingStateScreen
import com.regainclone.focus.ui.theme.FocusAmber
import com.regainclone.focus.ui.theme.FocusCrimson
import com.regainclone.focus.ui.theme.FocusIndigo
import com.regainclone.focus.ui.theme.FocusMint
import com.regainclone.focus.ui.theme.ObsidianBorder
import com.regainclone.focus.ui.theme.ObsidianSurface
import com.regainclone.focus.ui.theme.ObsidianSurfaceElevated
import com.regainclone.focus.ui.theme.ResponsiveLayout
import com.regainclone.focus.ui.viewmodel.HomeUiData

@Composable
fun HomeScreen(
    uiState: UiState<HomeUiData>,
    onHealthPillClick: (PermissionIssueType) -> Unit,
    onSelectMode: (TimerMode) -> Unit,
    onSelectTag: (String) -> Unit,
    onAddCustomTag: (String) -> Unit,
    onSelectTheme: (FocusTheme) -> Unit,
    onSelectAmbientSound: (AmbientSound) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onToggleSilentFocus: (Boolean) -> Unit,
    onUpdatePomodoroConfig: (Int, Int, Int, Int) -> Unit,
    onUpdateCountdownMinutes: (Int) -> Unit,
    onStartTimer: () -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopTimer: () -> Unit,
    onClearHeldNotifications: () -> Unit,
    onOpenCrashDiagnosticScreen: (String) -> Unit,
    onDismissCrashBanner: () -> Unit,
    onReloadHome: () -> Unit,
    onResetSessionSafely: () -> Unit,
    onOpenStudyAssistant: () -> Unit
) {
    when (uiState) {
        is UiState.Loading -> LoadingStateScreen("Loading focus studio...")
        is UiState.GenericError -> AppLoadFailureScreen(
            title = uiState.title,
            message = uiState.message,
            diagnosticLog = uiState.diagnosticLog,
            onReloadSafely = onReloadHome,
            onResetActiveSession = onResetSessionSafely
        )
        is UiState.Success -> {
            HomeSuccessContent(
                data = uiState.data,
                onHealthPillClick = onHealthPillClick,
                onSelectMode = onSelectMode,
                onSelectTag = onSelectTag,
                onAddCustomTag = onAddCustomTag,
                onSelectTheme = onSelectTheme,
                onSelectAmbientSound = onSelectAmbientSound,
                onVolumeChange = onVolumeChange,
                onToggleStrictMode = onToggleStrictMode,
                onToggleSilentFocus = onToggleSilentFocus,
                onUpdatePomodoroConfig = onUpdatePomodoroConfig,
                onUpdateCountdownMinutes = onUpdateCountdownMinutes,
                onStartTimer = onStartTimer,
                onPauseTimer = onPauseTimer,
                onResumeTimer = onResumeTimer,
                onStopTimer = onStopTimer,
                onClearHeldNotifications = onClearHeldNotifications,
                onOpenCrashDiagnosticScreen = onOpenCrashDiagnosticScreen,
                onDismissCrashBanner = onDismissCrashBanner,
                onOpenStudyAssistant = onOpenStudyAssistant
            )
        }
        else -> LoadingStateScreen()
    }
}

@Composable
private fun HomeSuccessContent(
    data: HomeUiData,
    onHealthPillClick: (PermissionIssueType) -> Unit,
    onSelectMode: (TimerMode) -> Unit,
    onSelectTag: (String) -> Unit,
    onAddCustomTag: (String) -> Unit,
    onSelectTheme: (FocusTheme) -> Unit,
    onSelectAmbientSound: (AmbientSound) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onToggleSilentFocus: (Boolean) -> Unit,
    onUpdatePomodoroConfig: (Int, Int, Int, Int) -> Unit,
    onUpdateCountdownMinutes: (Int) -> Unit,
    onStartTimer: () -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopTimer: () -> Unit,
    onClearHeldNotifications: () -> Unit,
    onOpenCrashDiagnosticScreen: (String) -> Unit,
    onDismissCrashBanner: () -> Unit,
    onOpenStudyAssistant: () -> Unit
) {
    val prefs = data.preferences
    val session = data.activeSession
    val themeColor = Color(prefs.selectedTheme.accentHex)
    val themeSecondary = Color(prefs.selectedTheme.secondaryHex)

    var showCustomTagDialog by remember { mutableStateOf(false) }
    var showTimerConfigDialog by remember { mutableStateOf(false) }

    ResponsiveLayout(modifier = Modifier.fillMaxSize()) { spec ->
        val hPad = spec.horizontalPadding

        Column(modifier = Modifier.fillMaxSize()) {
            // Top System Health Status Bar (always pinned cleanly at top)
            Column(modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.app_logo),
                            contentDescription = "App Logo",
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "EXAM FOCUSSER",
                            style = MaterialTheme.typography.labelLarge,
                            color = themeColor
                        )
                    }
                    Text(
                        text = "${data.healthStatus.toPills().count { it.isHealthy }}/6 Shields Ready",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                SystemHealthBar(
                    pills = data.healthStatus.toPills(),
                    horizontalPadding = hPad,
                    onPillClick = onHealthPillClick
                )
            }

            if (spec.useTwoColumn) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        data.pendingCrashDiagnostic?.let { log ->
                            item {
                                CrashRecoveryBanner(
                                    onInspect = { onOpenCrashDiagnosticScreen(log) },
                                    onDismiss = onDismissCrashBanner
                                )
                            }
                        }
                        item {
                            FocusCompanionCard(
                                companion = data.companionState,
                                personalStudyGoal = prefs.personalStudyGoal,
                                accentColor = themeColor,
                                onOpenStudyAssistant = onOpenStudyAssistant
                            )
                        }
                        item {
                            TimerSuiteCard(
                                data = data,
                                themeColor = themeColor,
                                themeSecondary = themeSecondary,
                                timerDiameter = spec.timerDiameter,
                                onSelectMode = onSelectMode,
                                onOpenConfig = { showTimerConfigDialog = true },
                                onStartTimer = onStartTimer,
                                onPauseTimer = onPauseTimer,
                                onResumeTimer = onResumeTimer,
                                onStopTimer = onStopTimer
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            ActivityTagSectionCard(
                                selectedTag = prefs.selectedTag,
                                customTags = prefs.customTags,
                                themeColor = themeColor,
                                onSelectTag = onSelectTag,
                                onAddTagClick = { showCustomTagDialog = true }
                            )
                        }
                        item {
                            AtmosphereAndShieldsCard(
                                data = data,
                                themeColor = themeColor,
                                onSelectTheme = onSelectTheme,
                                onSelectAmbientSound = onSelectAmbientSound,
                                onVolumeChange = onVolumeChange,
                                onToggleStrictMode = onToggleStrictMode,
                                onToggleSilentFocus = onToggleSilentFocus
                            )
                        }
                        if (data.heldNotifications.isNotEmpty() && !session.isActive) {
                            item {
                                HeldSummaryCard(
                                    data = data,
                                    onClearHeldNotifications = onClearHeldNotifications
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = hPad, end = hPad, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    data.pendingCrashDiagnostic?.let { log ->
                        item {
                            CrashRecoveryBanner(
                                onInspect = { onOpenCrashDiagnosticScreen(log) },
                                onDismiss = onDismissCrashBanner
                            )
                        }
                    }
                    item {
                        FocusCompanionCard(
                            companion = data.companionState,
                            personalStudyGoal = prefs.personalStudyGoal,
                            accentColor = themeColor,
                            onOpenStudyAssistant = onOpenStudyAssistant
                        )
                    }
                    item {
                        TimerSuiteCard(
                            data = data,
                            themeColor = themeColor,
                            themeSecondary = themeSecondary,
                            timerDiameter = spec.timerDiameter,
                            onSelectMode = onSelectMode,
                            onOpenConfig = { showTimerConfigDialog = true },
                            onStartTimer = onStartTimer,
                            onPauseTimer = onPauseTimer,
                            onResumeTimer = onResumeTimer,
                            onStopTimer = onStopTimer
                        )
                    }
                    item {
                        ActivityTagSectionCard(
                            selectedTag = prefs.selectedTag,
                            customTags = prefs.customTags,
                            themeColor = themeColor,
                            onSelectTag = onSelectTag,
                            onAddTagClick = { showCustomTagDialog = true }
                        )
                    }
                    item {
                        AtmosphereAndShieldsCard(
                            data = data,
                            themeColor = themeColor,
                            onSelectTheme = onSelectTheme,
                            onSelectAmbientSound = onSelectAmbientSound,
                            onVolumeChange = onVolumeChange,
                            onToggleStrictMode = onToggleStrictMode,
                            onToggleSilentFocus = onToggleSilentFocus
                        )
                    }
                    if (data.heldNotifications.isNotEmpty() && !session.isActive) {
                        item {
                            HeldSummaryCard(
                                data = data,
                                onClearHeldNotifications = onClearHeldNotifications
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomTagDialog) {
        var newTag by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomTagDialog = false },
            title = { Text("Add Focus Tag") },
            text = {
                OutlinedTextField(
                    value = newTag,
                    onValueChange = { newTag = it },
                    label = { Text("e.g., DSA Prep, Thesis") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddCustomTag(newTag)
                    showCustomTagDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTagDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showTimerConfigDialog) {
        var focusMin by remember { mutableIntStateOf(prefs.pomodoroFocusMinutes) }
        var shortMin by remember { mutableIntStateOf(prefs.pomodoroShortBreakMinutes) }
        var longMin by remember { mutableIntStateOf(prefs.pomodoroLongBreakMinutes) }
        var cycles by remember { mutableIntStateOf(prefs.pomodoroCyclesBeforeLongBreak) }
        var countdownMin by remember { mutableIntStateOf(prefs.defaultCountdownMinutes) }

        AlertDialog(
            onDismissRequest = { showTimerConfigDialog = false },
            title = { Text("Timer Durations") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Text("Pomodoro Focus: ${focusMin}m", style = MaterialTheme.typography.labelLarge)
                        Slider(value = focusMin.toFloat(), onValueChange = { focusMin = it.toInt() }, valueRange = 10f..90f)
                        Text("Short Break: ${shortMin}m", style = MaterialTheme.typography.labelLarge)
                        Slider(value = shortMin.toFloat(), onValueChange = { shortMin = it.toInt() }, valueRange = 2f..20f)
                        Text("Long Break: ${longMin}m", style = MaterialTheme.typography.labelLarge)
                        Slider(value = longMin.toFloat(), onValueChange = { longMin = it.toInt() }, valueRange = 10f..45f)
                        Text("Cycles Before Long Break: $cycles", style = MaterialTheme.typography.labelLarge)
                        Slider(value = cycles.toFloat(), onValueChange = { cycles = it.toInt() }, valueRange = 2f..8f, steps = 5)
                        Text("Countdown Duration: ${countdownMin}m", style = MaterialTheme.typography.labelLarge)
                        Slider(value = countdownMin.toFloat(), onValueChange = { countdownMin = it.toInt() }, valueRange = 5f..180f)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePomodoroConfig(focusMin, shortMin, longMin, cycles)
                    onUpdateCountdownMinutes(countdownMin)
                    showTimerConfigDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showTimerConfigDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CrashRecoveryBanner(
    onInspect: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, FocusCrimson.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
        color = FocusCrimson.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = FocusCrimson)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Previous crash log captured", style = MaterialTheme.typography.labelLarge, color = FocusCrimson)
                Text("Inspect diagnostics or dismiss", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onInspect) { Text("Inspect") }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerSuiteCard(
    data: HomeUiData,
    themeColor: Color,
    themeSecondary: Color,
    timerDiameter: Dp,
    onSelectMode: (TimerMode) -> Unit,
    onOpenConfig: () -> Unit,
    onStartTimer: () -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopTimer: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val session = data.activeSession
    val prefs = data.preferences

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TimerMode.entries.forEach { mode ->
                        val selected = session.mode == mode
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (!session.isActive) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectMode(mode)
                                }
                            },
                            enabled = !session.isActive,
                            label = { Text(mode.displayName, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = themeColor.copy(alpha = 0.18f),
                                selectedLabelColor = themeColor
                            )
                        )
                    }
                }

                IconButton(
                    onClick = onOpenConfig,
                    enabled = !session.isActive
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Configure timer durations",
                        tint = if (!session.isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier.size(timerDiameter),
                contentAlignment = Alignment.Center
            ) {
                val progress = session.progressFraction
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 14.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                    drawArc(
                        color = Color(0xFF1F2937),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(themeColor, themeSecondary, themeColor)),
                        startAngle = -90f,
                        sweepAngle = (progress * 360f).coerceIn(4f, 360f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (session.mode == TimerMode.POMODORO) {
                        Text(
                            text = "${session.pomodoroPhase.displayName.uppercase()} • ${session.currentCycle}/${session.totalCycles}",
                            style = MaterialTheme.typography.labelSmall,
                            color = themeColor
                        )
                        Spacer(Modifier.height(4.dp))
                    }

                    val displayMs = when {
                        session.mode == TimerMode.STOPWATCH -> session.elapsedMs
                        session.isActive -> session.remainingMs
                        session.mode == TimerMode.POMODORO -> prefs.pomodoroFocusMinutes * 60_000L
                        else -> prefs.defaultCountdownMinutes * 60_000L
                    }
                    Text(
                        text = FocusTimerService.formatDuration(displayMs),
                        style = if (timerDiameter < 200.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (session.isActive) {
                            if (session.isPaused) "Paused • ${session.tag}" else "Focusing • ${session.tag}"
                        } else {
                            "Ready • ${prefs.selectedTag}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            if (!session.isActive) {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onStartTimer()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = themeColor,
                        contentColor = Color(0xFF051F16)
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Start Focus Session", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!session.strictMode) {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (session.isPaused) onResumeTimer() else onPauseTimer()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = themeColor,
                                contentColor = Color(0xFF051F16)
                            )
                        ) {
                            Icon(
                                if (session.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (session.isPaused) "Resume" else "Pause")
                        }

                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStopTimer()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, tint = FocusCrimson)
                            Spacer(Modifier.width(6.dp))
                            Text("End", color = FocusCrimson)
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .border(1.dp, FocusAmber.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                            shape = RoundedCornerShape(14.dp),
                            color = FocusAmber.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = FocusAmber, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Strict Mode Locked Until Completion",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = FocusAmber
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivityTagSectionCard(
    selectedTag: String,
    customTags: List<String>,
    themeColor: Color,
    onSelectTag: (String) -> Unit,
    onAddTagClick: () -> Unit
) {
    SectionCard(title = "Subject & Activity Tag") {
        val allTags = remember(customTags) { (DefaultFocusTags.builtIn + customTags).distinct() }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            allTags.forEach { tag ->
                val selected = selectedTag == tag
                FilterChip(
                    selected = selected,
                    onClick = { onSelectTag(tag) },
                    label = { Text(tag) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = themeColor.copy(alpha = 0.18f),
                        selectedLabelColor = themeColor
                    )
                )
            }
            FilterChip(
                selected = false,
                onClick = onAddTagClick,
                label = { Text("Add Tag") },
                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AtmosphereAndShieldsCard(
    data: HomeUiData,
    themeColor: Color,
    onSelectTheme: (FocusTheme) -> Unit,
    onSelectAmbientSound: (AmbientSound) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onToggleSilentFocus: (Boolean) -> Unit
) {
    val prefs = data.preferences
    val session = data.activeSession

    SectionCard(title = "Focus Atmosphere & Shields") {
        Text("Visual Focus Theme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FocusTheme.entries.forEach { theme ->
                val selected = prefs.selectedTheme == theme
                val swatch = Color(theme.accentHex)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) swatch.copy(alpha = 0.18f) else ObsidianSurfaceElevated,
                    modifier = Modifier
                        .border(1.dp, if (selected) swatch else ObsidianBorder, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTheme(theme) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(swatch))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = theme.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) swatch else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = themeColor, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Built-in Ambient Sound", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AmbientSound.entries.forEach { sound ->
                val selected = prefs.selectedAmbientSound == sound
                FilterChip(
                    selected = selected,
                    onClick = { onSelectAmbientSound(sound) },
                    label = { Text(sound.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = themeColor.copy(alpha = 0.18f),
                        selectedLabelColor = themeColor
                    )
                )
            }
        }
        if (prefs.selectedAmbientSound != AmbientSound.NONE) {
            Slider(
                value = prefs.ambientVolume,
                onValueChange = onVolumeChange,
                colors = SliderDefaults.colors(thumbColor = themeColor, activeTrackColor = themeColor)
            )
            if (!session.isActive) {
                Text(
                    text = "Plays automatically inside the foreground service when your focus session starts.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Strict Mode", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Locks early exit, split-screen, & app-limit edits until finished",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = if (session.isActive) session.strictMode else prefs.strictModeDefault,
                onCheckedChange = onToggleStrictMode,
                enabled = !(session.isActive && session.strictMode),
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF051F16), checkedTrackColor = FocusAmber)
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Silent Focus (Auto-DND)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Holds distracting notifications during session & summarizes after",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = prefs.silentFocusEnabled,
                onCheckedChange = onToggleSilentFocus,
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF051F16), checkedTrackColor = themeColor)
            )
        }
    }
}

@Composable
private fun HeldSummaryCard(
    data: HomeUiData,
    onClearHeldNotifications: () -> Unit
) {
    SectionCard(title = "Silent Focus Summary (${data.heldNotifications.size} held)") {
        data.heldNotifications.take(4).forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = FocusIndigo, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("${item.appName} • ${item.title}", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onClearHeldNotifications) {
            Text("Clear Held Summary")
        }
    }
}

@Composable
private fun SystemHealthBar(
    pills: List<HealthPillStatus>,
    horizontalPadding: Dp,
    onPillClick: (PermissionIssueType) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(pills, key = { it.type.name }) { pill ->
            val pillColor = if (pill.isHealthy) FocusMint else FocusCrimson
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = pillColor.copy(alpha = 0.14f),
                modifier = Modifier
                    .border(1.dp, pillColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onPillClick(pill.type) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (pill.isHealthy) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = pillColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = pill.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = pillColor
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusCompanionCard(
    companion: CompanionState,
    personalStudyGoal: String,
    accentColor: Color,
    onOpenStudyAssistant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse = if (companion.mood == CompanionMood.FOCUSED) {
        val infinite = rememberInfiniteTransition(label = "companionPulse")
        val animatedPulse by infinite.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
        animatedPulse
    } else {
        1f
    }

    val moodColor = when (companion.mood) {
        CompanionMood.ENERGIZED -> FocusMint
        CompanionMood.FOCUSED -> accentColor
        CompanionMood.PROUD -> FocusAmber
        CompanionMood.GENTLE_NUDGE -> FocusIndigo
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, moodColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(
                            color = moodColor.copy(alpha = 0.22f),
                            radius = (size.minDimension / 2f) * pulse,
                            center = center
                        )
                    }
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = "Personal Study Assistant",
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.5.dp, moodColor, CircleShape)
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = companion.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = FocusAmber.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = FocusAmber, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${companion.currentStreakDays}d", style = MaterialTheme.typography.labelSmall, color = FocusAmber)
                            }
                        }
                    }
                    if (personalStudyGoal.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Study Goal: $personalStudyGoal",
                            style = MaterialTheme.typography.labelMedium,
                            color = moodColor
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = companion.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    val goalProgress = (companion.todayFocusMinutes.toFloat() / companion.dailyGoalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { goalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = moodColor,
                        trackColor = ObsidianBorder
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${companion.todayFocusMinutes}m / ${companion.dailyGoalMinutes}m daily study target",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenStudyAssistant,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (personalStudyGoal.isBlank()) {
                        "AI Study Coach (Voice & Text): Set Exam, Time & Apps"
                    } else {
                        "Talk to AI Study Coach (Update Exam, Time & Shield)"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

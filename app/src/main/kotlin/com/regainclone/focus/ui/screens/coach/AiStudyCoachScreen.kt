package com.regainclone.focus.ui.screens.coach

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.regainclone.focus.R
import com.regainclone.focus.data.system.VoiceListeningState
import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.SelectedDistractionRule
import com.regainclone.focus.domain.model.StudyAssistantPlan
import com.regainclone.focus.domain.model.StudyBlockStyle
import com.regainclone.focus.engine.algorithms.ChatRole
import com.regainclone.focus.engine.algorithms.CoachChatMessage
import com.regainclone.focus.engine.algorithms.CoachStage
import com.regainclone.focus.engine.algorithms.KnownAppOption
import com.regainclone.focus.engine.algorithms.StudyCoachAgentEngine
import com.regainclone.focus.engine.algorithms.StudyCoachDraft
import com.regainclone.focus.ui.theme.FocusAmber
import com.regainclone.focus.ui.theme.FocusCrimson
import com.regainclone.focus.ui.theme.FocusIndigo
import com.regainclone.focus.ui.theme.FocusMint
import com.regainclone.focus.ui.theme.FocusOnMint
import com.regainclone.focus.ui.theme.ObsidianBackground
import com.regainclone.focus.ui.theme.ObsidianBorder
import com.regainclone.focus.ui.theme.ObsidianSurface
import com.regainclone.focus.ui.theme.ObsidianSurfaceElevated
import com.regainclone.focus.ui.theme.ResponsiveLayout
import com.regainclone.focus.ui.theme.TextPrimary
import com.regainclone.focus.ui.theme.TextSecondary
import com.regainclone.focus.ui.viewmodel.AiStudyCoachViewModel

@Composable
fun AiStudyCoachScreen(
    coachVm: AiStudyCoachViewModel,
    initialGoal: String,
    initialMinutes: Int,
    onApplyPlan: (StudyAssistantPlan) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val state by coachVm.coachState.collectAsStateWithLifecycle()
    val apps by coachVm.availableApps.collectAsStateWithLifecycle()
    val listenState by coachVm.speechController.listeningState.collectAsStateWithLifecycle()
    val speaking by coachVm.speechController.isTtsSpeaking.collectAsStateWithLifecycle()
    val speechError by coachVm.speechController.speechError.collectAsStateWithLifecycle()
    val autoSpeak by coachVm.autoSpeak.collectAsStateWithLifecycle()

    var typedText by remember { mutableStateOf("") }
    var applyDispatched by remember { mutableStateOf(false) }
    var micPermGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val listState = rememberLazyListState()

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        micPermGranted = granted
        if (granted) {
            coachVm.startVoiceInput()
        }
    }

    LaunchedEffect(Unit) {
        applyDispatched = false
        coachVm.initialize(initialGoal = initialGoal, initialMinutes = initialMinutes)
    }

    DisposableEffect(Unit) {
        onDispose {
            coachVm.stopVoiceAndSpeech()
        }
    }

    LaunchedEffect(state.readyToApply) {
        if (state.readyToApply && !applyDispatched) {
            applyDispatched = true
            val startNow = state.startImmediatelyRequested
            coachVm.consumeReadyToApply()
            coachVm.stopVoiceAndSpeech()
            onApplyPlan(coachVm.buildFinalPlan(startNow = startNow))
        }
    }

    val extraStageItems = when (state.stage) {
        CoachStage.REVIEW_AND_CHAT -> 2
        else -> 1
    }
    val expectedTotalItems = state.messages.size + extraStageItems

    LaunchedEffect(expectedTotalItems, state.stage) {
        if (expectedTotalItems > 0) {
            listState.animateScrollToItem(expectedTotalItems - 1)
        }
    }

    Surface(
        color = ObsidianBackground,
        contentColor = TextPrimary,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        ResponsiveLayout(modifier = Modifier.fillMaxSize()) { spec ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CoachTopBar(
                    currentStage = state.stage,
                    autoSpeak = autoSpeak,
                    isSpeaking = speaking,
                    isCompact = spec.isSmallPhone,
                    onJumpStage = { stage -> coachVm.jumpToStage(stage) },
                    onToggleAutoSpeak = { coachVm.toggleAutoSpeak() },
                    onStopSpeaking = { coachVm.speechController.stopSpeaking() },
                    onDismiss = {
                        coachVm.stopVoiceAndSpeech()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(horizontal = spec.horizontalPadding),
                    contentPadding = PaddingValues(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.messages, key = { it.id }) { msg ->
                        CoachMessageBubble(message = msg)
                    }

                    if (state.stage == CoachStage.ASK_EXAM) {
                        item(key = "exam_presets") {
                            ExamPresetsRow(
                                onSelect = { exam ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    coachVm.sendTextMessage(exam)
                                }
                            )
                        }
                    }

                    if (state.stage == CoachStage.ASK_FOCUS_TIME) {
                        item(key = "duration_presets") {
                            DurationPresetsRow(
                                onSelect = { mins ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    coachVm.selectDurationPreset(mins)
                                }
                            )
                        }
                    }

                    if (state.stage == CoachStage.ASK_DISTRACTING_APPS) {
                        item(key = "app_picker") {
                            AppPickerSection(
                                apps = apps,
                                selectedRules = state.draft.distractingApps,
                                onToggle = { coachVm.toggleAppInDraft(it) },
                                onCycleRule = { coachVm.cycleAppRuleInDraft(it) },
                                onConfirm = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    coachVm.confirmAppsAndAdvance()
                                }
                            )
                        }
                    }

                    if (state.stage == CoachStage.REVIEW_AND_CHAT) {
                        item(key = "plan_card") {
                            PlanSettingsCard(
                                draft = state.draft,
                                onCyclePacing = { coachVm.updatePacingStyle(it) },
                                onCycleAppRule = { coachVm.cycleAppRuleInDraft(it) },
                                onEditApps = { coachVm.jumpToStage(CoachStage.ASK_DISTRACTING_APPS) },
                                onToggleStrict = { coachVm.toggleStrictModeInDraft() },
                                onToggleSilent = { coachVm.toggleSilentFocusInDraft() },
                                onToggleShortForm = { coachVm.toggleShortFormBlockInDraft() }
                            )
                        }
                        item(key = "action_btns") {
                            ActionButtons(
                                goalLabel = state.draft.examGoal.ifBlank { "Study" },
                                onStartStudying = {
                                    if (!applyDispatched) {
                                        applyDispatched = true
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        coachVm.stopVoiceAndSpeech()
                                        onApplyPlan(coachVm.buildFinalPlan(startNow = true))
                                    }
                                },
                                onSaveGoHome = {
                                    if (!applyDispatched) {
                                        applyDispatched = true
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        coachVm.stopVoiceAndSpeech()
                                        onApplyPlan(coachVm.buildFinalPlan(startNow = false))
                                    }
                                }
                            )
                        }
                    }
                }

                CoachInputBar(
                    typedText = typedText,
                    onTypedTextChange = { typedText = it },
                    listenState = listenState,
                    speechError = speechError,
                    onClearSpeechError = { coachVm.speechController.clearError() },
                    onSendText = {
                        val clean = typedText.trim()
                        if (clean.isNotEmpty()) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            coachVm.sendTextMessage(clean)
                            typedText = ""
                        }
                    },
                    onMicPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val currentlyGranted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        micPermGranted = currentlyGranted
                        if (micPermGranted) {
                            coachVm.startVoiceInput()
                        } else {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onMicCancel = { coachVm.cancelVoiceInput() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoachTopBar(
    currentStage: CoachStage,
    autoSpeak: Boolean,
    isSpeaking: Boolean,
    isCompact: Boolean,
    onJumpStage: (CoachStage) -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onStopSpeaking: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianSurface,
        modifier = modifier.border(1.dp, ObsidianBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = "AI Study Coach",
                        modifier = Modifier
                            .size(if (isCompact) 36.dp else 42.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.5.dp, FocusMint, CircleShape)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "AI Study Coach",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isSpeaking -> "Speaking aloud..."
                                autoSpeak -> "Voice & Text Setup"
                                else -> "Text Chat Setup (Muted)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSpeaking) FocusMint else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSpeaking) {
                        IconButton(onClick = onStopSpeaking) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop speaking",
                                tint = FocusAmber
                            )
                        }
                    }
                    IconButton(onClick = onToggleAutoSpeak) {
                        Icon(
                            imageVector = if (autoSpeak) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = if (autoSpeak) "Mute AI voice" else "Unmute AI voice",
                            tint = if (autoSpeak) FocusMint else TextSecondary
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Skip", color = TextSecondary)
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val steps = listOf(
                    CoachStage.ASK_EXAM to "1. Exam",
                    CoachStage.ASK_FOCUS_TIME to "2. Focus Time",
                    CoachStage.ASK_DISTRACTING_APPS to "3. Distractions",
                    CoachStage.REVIEW_AND_CHAT to "4. Plan"
                )
                steps.forEach { (stage, label) ->
                    val selected = currentStage == stage
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) FocusMint.copy(alpha = 0.2f) else ObsidianSurfaceElevated,
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (selected) FocusMint else ObsidianBorder,
                                RoundedCornerShape(999.dp)
                            )
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onJumpStage(stage) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) FocusMint else TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachMessageBubble(message: CoachChatMessage) {
    val isAssistant = message.role == ChatRole.ASSISTANT
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isAssistant) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isAssistant) 4.dp else 18.dp,
                bottomEnd = if (isAssistant) 18.dp else 4.dp
            ),
            color = if (isAssistant) ObsidianSurface else FocusMint.copy(alpha = 0.16f),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .border(
                    1.dp,
                    if (isAssistant) ObsidianBorder else FocusMint.copy(alpha = 0.45f),
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isAssistant) 4.dp else 18.dp,
                        bottomEnd = if (isAssistant) 18.dp else 4.dp
                    )
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isAssistant) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = FocusMint,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Exam Coach",
                            style = MaterialTheme.typography.labelSmall,
                            color = FocusMint
                        )
                    } else {
                        if (message.isVoiceInput) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice message",
                                tint = FocusMint,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = if (message.isVoiceInput) "You (Voice)" else "You",
                            style = MaterialTheme.typography.labelSmall,
                            color = FocusMint
                        )
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamPresetsRow(onSelect: (String) -> Unit) {
    val exams = remember {
        listOf(
            "UPSC",
            "JEE / NEET",
            "GATE / CAT",
            "University Finals",
            "Board Exams",
            "Coding & Interviews"
        )
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Quick Pick Exam or Study Goal",
                style = MaterialTheme.typography.labelLarge,
                color = FocusMint
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                exams.forEach { exam ->
                    FilterChip(
                        selected = false,
                        onClick = { onSelect(exam) },
                        label = { Text(exam) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianSurfaceElevated,
                            labelColor = TextPrimary
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DurationPresetsRow(onSelect: (Int) -> Unit) {
    val presets = remember { listOf(30, 60, 90, 120, 180, 240, 300) }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Tap a Daily Focus Target (or speak/type)",
                style = MaterialTheme.typography.labelLarge,
                color = FocusMint
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { mins ->
                    FilterChip(
                        selected = false,
                        onClick = { onSelect(mins) },
                        label = { Text(StudyCoachAgentEngine.formatMinutes(mins)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianSurfaceElevated,
                            labelColor = TextPrimary
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppPickerSection(
    apps: List<KnownAppOption>,
    selectedRules: List<SelectedDistractionRule>,
    onToggle: (KnownAppOption) -> Unit,
    onCycleRule: (String) -> Unit,
    onConfirm: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val selectedMap = remember(selectedRules) { selectedRules.associateBy { it.packageName } }
    val socialHints = remember {
        listOf("instagram", "youtube", "snapchat", "facebook", "reddit", "twitter", "x", "threads", "whatsapp", "telegram", "discord", "netflix", "prime", "spotify", "game")
    }

    val selectableCount = remember(apps) { apps.count { !it.isSystemProtected } }
    val displayedApps = remember(apps, searchQuery, selectedMap) {
        val selectable = apps.filter { !it.isSystemProtected }
        val filtered = if (searchQuery.isBlank()) {
            selectable.sortedWith(
                compareByDescending<KnownAppOption> { it.packageName in selectedMap }
                    .thenByDescending { opt ->
                        val low = "${opt.appName} ${opt.packageName}".lowercase()
                        socialHints.any { low.contains(it) }
                    }
                    .thenBy { it.appName.lowercase() }
            )
        } else {
            val q = searchQuery.trim()
            selectable.filter {
                it.appName.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
        filtered.take(18)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select Distracting Apps (${selectedRules.size} selected)",
                    style = MaterialTheme.typography.titleMedium,
                    color = FocusMint
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (displayedApps.isEmpty()) {
                Text(
                    text = if (apps.isEmpty()) {
                        "Scanning installed apps or tell the coach by voice/text which apps distract you."
                    } else {
                        "No apps match \"$searchQuery\"."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    displayedApps.forEach { app ->
                        val selected = app.packageName in selectedMap
                        FilterChip(
                            selected = selected,
                            onClick = { onToggle(app) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = {
                                Text(
                                    text = app.appName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FocusMint.copy(alpha = 0.2f),
                                selectedLabelColor = FocusMint,
                                selectedLeadingIconColor = FocusMint,
                                containerColor = ObsidianSurfaceElevated
                            )
                        )
                    }
                }
                if (searchQuery.isBlank() && selectableCount > displayedApps.size) {
                    Text(
                        text = "Showing ${displayedApps.size} of $selectableCount apps — search above or tell the coach to find others.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            if (selectedRules.isNotEmpty()) {
                Text(
                    text = "Tap a selected shield pill to cycle rule (Mindful Pause / Hard Block / Daily Limit):",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    selectedRules.forEach { rule ->
                        RuleBadgePill(rule = rule, onClick = { onCycleRule(rule.packageName) })
                    }
                }
            }

            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FocusMint, contentColor = FocusOnMint)
            ) {
                Text(
                    text = if (selectedRules.isEmpty()) "Continue Without Blocking Apps" else "Confirm Shield & Build Plan",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun RuleBadgePill(
    rule: SelectedDistractionRule,
    onClick: () -> Unit
) {
    val badgeColor = when (rule.ruleType) {
        AppRuleType.HARD_BLOCK -> FocusCrimson
        AppRuleType.DAILY_LIMIT -> FocusAmber
        AppRuleType.MINDFUL_PAUSE -> FocusMint
        AppRuleType.NONE -> TextSecondary
    }
    val ruleLabel = when (rule.ruleType) {
        AppRuleType.DAILY_LIMIT -> "Limit ${rule.dailyLimitMinutes}m"
        else -> rule.ruleType.label
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = badgeColor.copy(alpha = 0.14f),
        modifier = Modifier
            .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = "${rule.appName} • $ruleLabel",
            style = MaterialTheme.typography.labelMedium,
            color = badgeColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanSettingsCard(
    draft: StudyCoachDraft,
    onCyclePacing: (StudyBlockStyle) -> Unit,
    onCycleAppRule: (String) -> Unit,
    onEditApps: () -> Unit,
    onToggleStrict: () -> Unit,
    onToggleSilent: () -> Unit,
    onToggleShortForm: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, FocusMint.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = FocusMint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Your Study & Shield Blueprint",
                    style = MaterialTheme.typography.titleMedium,
                    color = FocusMint
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryStatChip(
                    label = "Exam Goal",
                    value = draft.examGoal.ifBlank { "Exam Prep" },
                    modifier = Modifier.weight(1f)
                )
                SummaryStatChip(
                    label = "Daily Target",
                    value = StudyCoachAgentEngine.formatMinutes(draft.dailyFocusMinutes),
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Study Block Pacing", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudyBlockStyle.entries.forEach { style ->
                        val active = draft.pacingStyle == style
                        FilterChip(
                            selected = active,
                            onClick = { onCyclePacing(style) },
                            label = { Text(style.title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FocusMint.copy(alpha = 0.2f),
                                selectedLabelColor = FocusMint
                            )
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Distraction Shield (${draft.distractingApps.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    TextButton(onClick = onEditApps) {
                        Text("Edit Apps", color = FocusMint)
                    }
                }
                if (draft.distractingApps.isEmpty()) {
                    Text(
                        text = "No specific apps selected yet. Tap Edit Apps or tell the coach to add any.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        draft.distractingApps.forEach { rule ->
                            RuleBadgePill(rule = rule, onClick = { onCycleAppRule(rule.packageName) })
                        }
                    }
                }
            }

            CoachSettingSwitchRow(
                icon = Icons.Rounded.Shield,
                iconTint = FocusMint,
                title = "Block Shorts & Reels",
                subtitle = "Deflect YouTube Shorts, Instagram Reels & Spotlight",
                checked = draft.blockShortFormFeeds,
                onCheckedChange = { onToggleShortForm() }
            )

            CoachSettingSwitchRow(
                icon = Icons.Rounded.NotificationsOff,
                iconTint = FocusIndigo,
                title = "Silent Focus (Auto-DND)",
                subtitle = "Hold distracting notifications during study blocks",
                checked = draft.enableSilentFocus,
                onCheckedChange = { onToggleSilent() }
            )

            CoachSettingSwitchRow(
                icon = Icons.Rounded.Lock,
                iconTint = FocusAmber,
                title = "Strict Mode",
                subtitle = "Lock app rules & early timer exit during study",
                checked = draft.enableStrictMode,
                onCheckedChange = { onToggleStrict() }
            )
        }
    }
}

@Composable
private fun SummaryStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurface,
        modifier = modifier.border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CoachSettingSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onCheckedChange() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = FocusOnMint,
                checkedTrackColor = iconTint
            )
        )
    }
}

@Composable
private fun ActionButtons(
    goalLabel: String,
    onStartStudying: () -> Unit,
    onSaveGoHome: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onStartStudying,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = FocusMint, contentColor = FocusOnMint)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Start Studying ($goalLabel)", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onSaveGoHome,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Save Plan & Go to Home")
        }
    }
}

@Composable
private fun CoachInputBar(
    typedText: String,
    onTypedTextChange: (String) -> Unit,
    listenState: VoiceListeningState,
    speechError: String?,
    onClearSpeechError: () -> Unit,
    onSendText: () -> Unit,
    onMicPress: () -> Unit,
    onMicCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianSurface,
        modifier = modifier.border(1.dp, ObsidianBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (speechError != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = FocusCrimson.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, FocusCrimson.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = speechError,
                            style = MaterialTheme.typography.labelMedium,
                            color = FocusCrimson,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onClearSpeechError,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Dismiss voice notice",
                                tint = FocusCrimson,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (listenState != VoiceListeningState.IDLE) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = FocusMint.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, FocusMint.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = FocusMint,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (listenState == VoiceListeningState.LISTENING) {
                                    "Listening... speak your exam, focus hours, or distracting apps"
                                } else {
                                    "Processing voice..."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = FocusMint
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = typedText,
                    onValueChange = onTypedTextChange,
                    placeholder = { Text("Type or tap mic to speak...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSendText() }),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = onSendText,
                    enabled = typedText.isNotBlank()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = if (typedText.isNotBlank()) FocusMint else TextSecondary
                    )
                }

                val isListening = listenState != VoiceListeningState.IDLE
                FilledIconButton(
                    onClick = { if (isListening) onMicCancel() else onMicPress() },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListening) FocusCrimson else FocusMint,
                        contentColor = if (isListening) Color.White else FocusOnMint
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isListening) "Stop voice input" else "Speak to AI Coach"
                    )
                }
            }
        }
    }
}

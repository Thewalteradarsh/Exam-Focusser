package com.regainclone.focus.ui.screens.assistant

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.regainclone.focus.R
import com.regainclone.focus.ui.theme.FocusMint
import com.regainclone.focus.ui.theme.ObsidianBackground
import com.regainclone.focus.ui.theme.ObsidianBorder
import com.regainclone.focus.ui.theme.ObsidianSurface
import com.regainclone.focus.ui.theme.ObsidianSurfaceElevated
import com.regainclone.focus.ui.theme.TextPrimary

enum class StudyBlockStyle(val title: String, val subtitle: String, val blockMinutes: Int) {
    POMODORO_25("25m Pomodoro", "Steady cycles with 5m breaks", 25),
    DEEP_50("50m Deep Focus", "Longer academic immersion", 50),
    CUSTOM_COUNTDOWN("Single Block", "One continuous study countdown", 45)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyAssistantScreen(
    initialGoal: String,
    initialMinutes: Int,
    onApplyPlan: (goal: String, tag: String, dailyMinutes: Int, style: StudyBlockStyle, startNow: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val presetGoals = listOf(
        "Exam Prep",
        "Coding & Projects",
        "Reading & Notes",
        "Deep Work",
        "Homework & Assignments",
        "Interview Prep"
    )
    val durationPresets = listOf(30, 60, 90, 120, 180, 240)

    var goalText by remember { mutableStateOf(initialGoal.ifBlank { "Exam Prep" }) }
    var willingMinutes by remember { mutableIntStateOf(initialMinutes.coerceIn(15, 360)) }
    var selectedStyle by remember {
        mutableStateOf(
            when {
                willingMinutes >= 150 -> StudyBlockStyle.DEEP_50
                willingMinutes >= 45 -> StudyBlockStyle.POMODORO_25
                else -> StudyBlockStyle.CUSTOM_COUNTDOWN
            }
        )
    }

    val inferredTag = remember(goalText) {
        when {
            goalText.contains("code", true) || goalText.contains("project", true) -> "Coding"
            goalText.contains("read", true) || goalText.contains("note", true) -> "Reading"
            goalText.contains("exam", true) || goalText.contains("interview", true) -> "Exam Prep"
            goalText.contains("homework", true) || goalText.contains("assign", true) -> "Study"
            else -> goalText.trim().take(18).ifBlank { "Study" }
        }
    }

    val recommendedBlocks = remember(willingMinutes, selectedStyle) {
        val blockLen = if (selectedStyle == StudyBlockStyle.CUSTOM_COUNTDOWN) willingMinutes else selectedStyle.blockMinutes
        (willingMinutes / blockLen.coerceAtLeast(1)).coerceAtLeast(1)
    }

    Surface(
        color = ObsidianBackground,
        contentColor = TextPrimary,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.app_logo),
                            contentDescription = "Personal Study Assistant Logo",
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(1.5.dp, Color(0xFFB91C1C), CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Personal Study Assistant", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Let's plan today's study commitment",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Skip")
                    }
                }
            }

            item {
                AssistantBubble(
                    questionNumber = "STEP 1 OF 2",
                    prompt = "What is your main goal today? Pick a focus area or type your own study goal."
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetGoals.forEach { preset ->
                            val selected = goalText.equals(preset, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    goalText = preset
                                },
                                label = { Text(preset) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FocusMint.copy(alpha = 0.2f),
                                    selectedLabelColor = FocusMint
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = goalText,
                        onValueChange = { goalText = it },
                        label = { Text("Your Goal (e.g., Crack Finals, Build Kotlin App)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                AssistantBubble(
                    questionNumber = "STEP 2 OF 2",
                    prompt = "How much time are you willing to study today for \"${goalText.ifBlank { "your goal" }}\"?"
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        durationPresets.forEach { mins ->
                            val label = if (mins >= 60 && mins % 60 == 0) {
                                "${mins / 60} hr${if (mins > 60) "s" else ""}"
                            } else if (mins > 60) {
                                "${mins / 60}h ${mins % 60}m"
                            } else {
                                "${mins}m"
                            }
                            FilterChip(
                                selected = willingMinutes == mins,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    willingMinutes = mins
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FocusMint.copy(alpha = 0.2f),
                                    selectedLabelColor = FocusMint
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = FocusMint, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Daily Study Commitment", style = MaterialTheme.typography.labelLarge)
                        }
                        Text(
                            text = formatStudyMinutes(willingMinutes),
                            style = MaterialTheme.typography.titleMedium,
                            color = FocusMint
                        )
                    }

                    Slider(
                        value = willingMinutes.toFloat(),
                        onValueChange = { willingMinutes = (it.toInt() / 5) * 5 },
                        valueRange = 15f..360f,
                        colors = SliderDefaults.colors(thumbColor = FocusMint, activeTrackColor = FocusMint)
                    )

                    Spacer(Modifier.height(8.dp))
                    Text("Preferred Pacing", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudyBlockStyle.entries.forEach { style ->
                            val active = selectedStyle == style
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (active) FocusMint.copy(alpha = 0.14f) else ObsidianSurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, if (active) FocusMint else ObsidianBorder, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedStyle = style }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(style.title, style = MaterialTheme.typography.titleMedium, color = if (active) FocusMint else MaterialTheme.colorScheme.onSurface)
                                        Text(style.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (active) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = FocusMint)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                AnimatedVisibility(visible = true, enter = fadeIn()) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, FocusMint.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = FocusMint, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Assistant Plan Ready", style = MaterialTheme.typography.titleMedium, color = FocusMint)
                            }
                            val planText = when (selectedStyle) {
                                StudyBlockStyle.POMODORO_25 ->
                                    "For ${goalText.ifBlank { "Study" }}, I'll set a ${formatStudyMinutes(willingMinutes)} goal split into $recommendedBlocks × 25m Pomodoros (with 5m breaks)."
                                StudyBlockStyle.DEEP_50 ->
                                    "For ${goalText.ifBlank { "Study" }}, I'll set a ${formatStudyMinutes(willingMinutes)} goal split into $recommendedBlocks × 50m Deep Focus blocks."
                                StudyBlockStyle.CUSTOM_COUNTDOWN ->
                                    "For ${goalText.ifBlank { "Study" }}, I'll queue a single ${formatStudyMinutes(willingMinutes)} Countdown session tagged \"$inferredTag\"."
                            }
                            Text(planText, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onApplyPlan(goalText.trim().ifBlank { "Study" }, inferredTag, willingMinutes, selectedStyle, true)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FocusMint, contentColor = Color(0xFF042419))
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Plan & Start Studying", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onApplyPlan(goalText.trim().ifBlank { "Study" }, inferredTag, willingMinutes, selectedStyle, false)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Save Goal & Go to Home")
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun AssistantBubble(
    questionNumber: String,
    prompt: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(questionNumber, style = MaterialTheme.typography.labelSmall, color = FocusMint)
            Spacer(Modifier.height(4.dp))
            Text(prompt, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

private fun formatStudyMinutes(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h} hr${if (h > 1) "s" else ""}"
        else -> "${m} min"
    }
}

package com.regainclone.focus.ui.screens.permissions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.regainclone.focus.R
import com.regainclone.focus.domain.model.SystemHealthStatus
import com.regainclone.focus.ui.theme.FocusAmber
import com.regainclone.focus.ui.theme.FocusIndigo
import com.regainclone.focus.ui.theme.FocusMint
import com.regainclone.focus.ui.theme.ObsidianBackground
import com.regainclone.focus.ui.theme.ObsidianBorder
import com.regainclone.focus.ui.theme.ObsidianSurface
import com.regainclone.focus.ui.theme.ObsidianSurfaceElevated

private data class GatePermissionStep(
    val stepNumber: Int,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val isGranted: Boolean,
    val isOptional: Boolean,
    val primaryActionLabel: String,
    val onPrimaryAction: () -> Unit,
    val secondaryActionLabel: String? = null,
    val onSecondaryAction: (() -> Unit)? = null,
    val showRestrictedSettingsHint: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermissionGateScreen(
    health: SystemHealthStatus,
    onRefreshPermissions: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenBatteryOptimization: () -> Unit,
    onOpenNotificationListener: () -> Unit,
    onOpenDndPolicy: () -> Unit,
    onOpenExactAlarm: () -> Unit,
    onOpenDeviceAdmin: () -> Unit,
    onEnterApp: () -> Unit,
    onContinueLimitedMode: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var accessibilityHintExpanded by remember { mutableStateOf(true) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefreshPermissions()
    }

    val steps = listOf(
        GatePermissionStep(
            stepNumber = 1,
            title = "Post Notifications",
            subtitle = "Required for active focus timer status and session alerts.",
            icon = Icons.Rounded.NotificationsActive,
            isGranted = health.postNotificationsGranted,
            isOptional = false,
            primaryActionLabel = "Allow Notifications",
            onPrimaryAction = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    onRefreshPermissions()
                }
            }
        ),
        GatePermissionStep(
            stepNumber = 2,
            title = "Usage Access",
            subtitle = "Enables daily app time budgets and 7-day focus analytics.",
            icon = Icons.Rounded.QueryStats,
            isGranted = health.usageAccessGranted,
            isOptional = false,
            primaryActionLabel = "Grant Usage Access",
            onPrimaryAction = onOpenUsageAccess
        ),
        GatePermissionStep(
            stepNumber = 3,
            title = "Display Over Other Apps",
            subtitle = "Displays the adaptive Mindful Pause breathing prompt and lock shields.",
            icon = Icons.Rounded.Layers,
            isGranted = health.overlayGranted,
            isOptional = false,
            primaryActionLabel = "Allow Overlay",
            onPrimaryAction = onOpenOverlay
        ),
        GatePermissionStep(
            stepNumber = 4,
            title = "Accessibility Service",
            subtitle = "Detects Shorts, Reels, Study Mode channels, websites & bypass attempts.",
            icon = Icons.Rounded.AccessibilityNew,
            isGranted = health.accessibilityEnabled,
            isOptional = false,
            primaryActionLabel = "Enable Accessibility",
            onPrimaryAction = onOpenAccessibility,
            showRestrictedSettingsHint = true
        ),
        GatePermissionStep(
            stepNumber = 5,
            title = "Unrestricted Battery",
            subtitle = "Prevents Android from pausing the timer or shield in the background.",
            icon = Icons.Rounded.BatteryChargingFull,
            isGranted = health.batteryUnrestricted,
            isOptional = false,
            primaryActionLabel = "Set Unrestricted",
            onPrimaryAction = onOpenBatteryOptimization
        ),
        GatePermissionStep(
            stepNumber = 6,
            title = "Silent Focus / DND & Notification Listener",
            subtitle = "Optional: holds distracting notifications & switches Do Not Disturb during focus.",
            icon = Icons.Rounded.NotificationsPaused,
            isGranted = health.dndAndNotificationsHealthy,
            isOptional = true,
            primaryActionLabel = if (!health.notificationListenerGranted) "Notification Access" else "DND Access",
            onPrimaryAction = if (!health.notificationListenerGranted) onOpenNotificationListener else onOpenDndPolicy,
            secondaryActionLabel = if (!health.notificationListenerGranted && !health.dndPolicyGranted) "DND Policy" else null,
            onSecondaryAction = if (!health.notificationListenerGranted && !health.dndPolicyGranted) onOpenDndPolicy else null
        ),
        GatePermissionStep(
            stepNumber = 7,
            title = "Exact Alarms & Uninstall Protection",
            subtitle = "Optional: guarantees exact study schedule alarms and Strict Mode uninstall lock.",
            icon = Icons.Rounded.Alarm,
            isGranted = health.step7ExactAlarmAndAdminHealthy,
            isOptional = true,
            primaryActionLabel = if (!health.exactAlarmGranted) "Exact Alarms" else "Device Admin",
            onPrimaryAction = if (!health.exactAlarmGranted) onOpenExactAlarm else onOpenDeviceAdmin,
            secondaryActionLabel = if (!health.exactAlarmGranted && !health.deviceAdminActive) "Device Admin" else null,
            onSecondaryAction = if (!health.exactAlarmGranted && !health.deviceAdminActive) onOpenDeviceAdmin else null
        )
    )

    val grantedCount = health.grantedStepCount
    val nextMissingStep = steps.firstOrNull { !it.isGranted }
    val coreReady = health.corePermissionsReady
    val allReady = health.allSevenPermissionsReady

    Surface(
        color = ObsidianBackground,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            // Single LazyColumn (never wrapped inside verticalScroll)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.app_logo),
                                contentDescription = "Exam Focusser Logo",
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Shield Permissions Setup",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "$grantedCount / 7 Permissions Ready",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (allReady) FocusMint else FocusAmber
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { (grantedCount / 7f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = if (coreReady) FocusMint else FocusAmber,
                            trackColor = ObsidianBorder
                        )

                        Text(
                            text = if (coreReady) {
                                "All core focus shields are active. You can enter Exam Focusser now or finish optional Silent Focus & Device Admin steps."
                            } else {
                                "Grant the 5 core permissions below in order so Exam Focusser can run reliably on Android."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                itemsIndexed(steps, key = { _, s -> s.stepNumber }) { _, step ->
                    val isNextHighlighted = nextMissingStep?.stepNumber == step.stepNumber
                    val borderColor = when {
                        step.isGranted -> FocusMint.copy(alpha = 0.45f)
                        isNextHighlighted -> FocusAmber
                        else -> ObsidianBorder
                    }
                    val bgColor = when {
                        isNextHighlighted -> ObsidianSurfaceElevated
                        else -> ObsidianSurface
                    }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = bgColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(if (isNextHighlighted) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                step.isGranted -> FocusMint.copy(alpha = 0.16f)
                                                isNextHighlighted -> FocusAmber.copy(alpha = 0.18f)
                                                else -> ObsidianSurfaceElevated
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (step.isGranted) Icons.Rounded.CheckCircle else step.icon,
                                        contentDescription = null,
                                        tint = when {
                                            step.isGranted -> FocusMint
                                            isNextHighlighted -> FocusAmber
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${step.stepNumber}. ${step.title}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (step.isOptional) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = FocusIndigo.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "Optional",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = FocusIndigo,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = step.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (!step.isGranted) {
                                Spacer(Modifier.height(10.dp))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            step.onPrimaryAction()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isNextHighlighted) FocusAmber else FocusMint,
                                            contentColor = Color(0xFF0A0D12)
                                        )
                                    ) {
                                        Text(step.primaryActionLabel, fontWeight = FontWeight.SemiBold)
                                    }

                                    if (step.secondaryActionLabel != null && step.onSecondaryAction != null) {
                                        OutlinedButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                step.onSecondaryAction.invoke()
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(step.secondaryActionLabel)
                                        }
                                    }
                                }
                            }

                            if (step.showRestrictedSettingsHint && !step.isGranted) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = FocusAmber.copy(alpha = 0.1f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, FocusAmber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { accessibilityHintExpanded = !accessibilityHintExpanded }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.Info, contentDescription = null, tint = FocusAmber, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "Android 14–17 Restricted Settings Hint",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = FocusAmber
                                                )
                                            }
                                            Icon(
                                                imageVector = if (accessibilityHintExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                contentDescription = null,
                                                tint = FocusAmber
                                            )
                                        }
                                        AnimatedVisibility(visible = accessibilityHintExpanded) {
                                            Column(modifier = Modifier.padding(top = 6.dp)) {
                                                Text(
                                                    text = "For sideloaded APKs, open App Info → tap (⋮) top-right → \"Allow restricted settings\" (or toggle it near the bottom of App Info), then enable Accessibility.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                TextButton(
                                                    onClick = onOpenAppInfo,
                                                    modifier = Modifier.heightIn(min = 42.dp)
                                                ) {
                                                    Text("Open App Info Now", color = FocusAmber, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Sticky CTA Dock
            HorizontalDivider(color = ObsidianBorder)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (nextMissingStep != null && !coreReady) {
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            nextMissingStep.onPrimaryAction()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FocusAmber, contentColor = Color(0xFF0A0D12))
                    ) {
                        Text(
                            text = "Grant Next Permission (${nextMissingStep.title})",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onEnterApp()
                    },
                    enabled = coreReady,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FocusMint,
                        contentColor = Color(0xFF042419),
                        disabledContainerColor = ObsidianSurfaceElevated,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text(
                        text = if (allReady) "Enter App (All 7 Ready)" else "Enter App",
                        fontWeight = FontWeight.Bold
                    )
                }

                if (coreReady && !allReady) {
                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onContinueLimitedMode()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Continue with Limited Mode (Skip Optional DND/Admin)")
                    }
                }
            }
        }
        }
    }
}


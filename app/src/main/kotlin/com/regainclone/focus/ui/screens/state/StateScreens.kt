package com.regainclone.focus.ui.screens.state

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.SecurityUpdateWarning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.regainclone.focus.R
import com.regainclone.focus.domain.model.EmptyStateType
import com.regainclone.focus.domain.model.PermissionIssueType
import com.regainclone.focus.ui.theme.FocusAmber
import com.regainclone.focus.ui.theme.FocusCrimson
import com.regainclone.focus.ui.theme.FocusIndigo
import com.regainclone.focus.ui.theme.FocusMint
import com.regainclone.focus.ui.theme.ObsidianBackground
import com.regainclone.focus.ui.theme.ObsidianBorder
import com.regainclone.focus.ui.theme.ObsidianSurface
import com.regainclone.focus.ui.theme.ObsidianSurfaceElevated
import com.regainclone.focus.ui.theme.TextPrimary
import com.regainclone.focus.ui.theme.TextSecondary

@Composable
fun BrandedSplashScreen() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.88f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "splashScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 450),
        label = "splashAlpha"
    )

    Surface(
        color = Color.White,
        contentColor = Color(0xFF111827),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .scale(scale)
                    .alpha(alpha)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = "Exam Focusser Logo",
                    modifier = Modifier
                        .size(196.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Exam Focusser",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF111827)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Focus • Study • Stay Mindful",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF4B5563)
                )
                Spacer(Modifier.height(28.dp))
                CircularProgressIndicator(
                    color = Color(0xFFB91C1C),
                    trackColor = Color(0xFFE5E7EB),
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

@Composable
fun LoadingStateScreen(message: String = "Loading focus state...") {
    Surface(
        color = Color.White,
        contentColor = Color(0xFF111827),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = "Exam Focusser Logo",
                    modifier = Modifier
                        .size(164.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.height(20.dp))
                CircularProgressIndicator(
                    color = Color(0xFFB91C1C),
                    trackColor = Color(0xFFE5E7EB),
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF374151),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun BaseActionStateScreen(
    icon: ImageVector,
    tint: Color,
    title: String,
    reason: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    tertiaryLabel: String? = null,
    onTertiaryClick: (() -> Unit)? = null,
    quaternaryLabel: String? = null,
    onQuaternaryClick: (() -> Unit)? = null,
    extraDetail: String? = null,
    onBackClick: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        color = ObsidianBackground,
        contentColor = TextPrimary,
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Single root LazyColumn (never nested in verticalScroll)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .align(Alignment.Center),
                contentPadding = PaddingValues(
                    start = 24.dp,
                    end = 24.dp,
                    top = if (onBackClick != null) 64.dp else 32.dp,
                    bottom = 32.dp
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(tint.copy(alpha = 0.14f))
                            .border(1.5.dp, tint.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = tint,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    if (!extraDetail.isNullOrBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianSurfaceElevated,
                            contentColor = TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                        ) {
                            Text(
                                text = extraDetail,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                color = TextSecondary,
                                modifier = Modifier.padding(12.dp),
                                maxLines = 12
                            )
                        }
                    }

                    Spacer(Modifier.height(28.dp))

                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPrimaryClick()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tint,
                            contentColor = Color(0xFF06130E)
                        )
                    ) {
                        Text(
                            text = primaryLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (secondaryLabel != null && onSecondaryClick != null) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSecondaryClick()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = secondaryLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                    }

                    if (tertiaryLabel != null && onTertiaryClick != null) {
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTertiaryClick()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = tertiaryLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                        }
                    }

                    if (quaternaryLabel != null && onQuaternaryClick != null) {
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onQuaternaryClick()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = quaternaryLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = FocusAmber
                            )
                        }
                    }
                }
            }
            }
            if (onBackClick != null) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
            }
        }
    }
}

/**
 * Non-scrollable Empty State Card safe for embedding directly inside a parent LazyColumn item {}.
 */
@Composable
fun EmptyStateCard(
    type: EmptyStateType,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val (icon, title, reason, cta) = emptyStateMeta(type)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        contentColor = TextPrimary,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(FocusMint.copy(alpha = 0.14f))
                    .border(1.5.dp, FocusMint.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = FocusMint,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPrimaryAction()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FocusMint, contentColor = Color(0xFF06130E))
            ) {
                Text(cta, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun NoInternetScreen(
    onRetryConnection: () -> Unit,
    onSwitchToSoloFocus: () -> Unit,
    onOpenNetworkSettings: () -> Unit
) {
    BaseActionStateScreen(
        icon = Icons.Rounded.WifiOff,
        tint = FocusAmber,
        title = "You're Offline",
        reason = "Multiplayer Focus Rooms and live leaderboards need an active internet connection. Your local focus timer, app blocker, and schedules still work 100% offline.",
        primaryLabel = "Retry Connection",
        onPrimaryClick = onRetryConnection,
        secondaryLabel = "Switch to Solo Focus",
        onSecondaryClick = onSwitchToSoloFocus,
        tertiaryLabel = "Open Network Settings",
        onTertiaryClick = onOpenNetworkSettings
    )
}

@Composable
fun AccessibilityRevokedScreen(
    isRevokedDuringProtection: Boolean,
    onReenableAccessibility: () -> Unit,
    onFixBatteryRestrictions: () -> Unit,
    onVerifyStatus: () -> Unit,
    onOpenAppInfo: (() -> Unit)? = null
) {
    BaseActionStateScreen(
        icon = if (isRevokedDuringProtection) Icons.Rounded.SecurityUpdateWarning else Icons.Rounded.AccessibilityNew,
        tint = FocusCrimson,
        title = if (isRevokedDuringProtection) {
            "Focus Shield Was Stopped"
        } else {
            "Enable Accessibility Shield"
        },
        reason = if (isRevokedDuringProtection) {
            "Exam Focusser's Accessibility Service stopped or was revoked by battery optimization. Re-enable it and exempt battery restrictions so app limits, Reels/Shorts blocking, and Study Mode stay active."
        } else {
            "Exam Focusser inspects foreground app windows locally on-device to enforce app limits, block Shorts & Reels, and enable Study Mode.\n\nIf Android shows 'Restricted setting', open App Info → ⋮ → Allow restricted settings first."
        },
        primaryLabel = "Re-enable Accessibility",
        onPrimaryClick = onReenableAccessibility,
        secondaryLabel = "Fix Battery Restrictions",
        onSecondaryClick = onFixBatteryRestrictions,
        tertiaryLabel = "Verify Status",
        onTertiaryClick = onVerifyStatus,
        quaternaryLabel = if (onOpenAppInfo != null) "Open App Info (Allow Restricted Settings)" else null,
        onQuaternaryClick = onOpenAppInfo
    )
}

@Composable
fun UsageAccessMissingScreen(
    onGrantUsageAccess: () -> Unit,
    onCheckAgain: () -> Unit
) {
    BaseActionStateScreen(
        icon = Icons.Rounded.QueryStats,
        tint = FocusIndigo,
        title = "Usage Access Needed",
        reason = "Grant Usage Access so Exam Focusser can measure daily screen time charts, enforce app time budgets (15m/30m/1h), and calculate your productive vs. distracted breakdown.",
        primaryLabel = "Grant Usage Access",
        onPrimaryClick = onGrantUsageAccess,
        secondaryLabel = "Check Again",
        onSecondaryClick = onCheckAgain
    )
}

@Composable
fun OverlayMissingScreen(
    onAllowOverlay: () -> Unit,
    onVerify: () -> Unit
) {
    BaseActionStateScreen(
        icon = Icons.Rounded.Layers,
        tint = FocusMint,
        title = "Display Over Apps Required",
        reason = "Allow Exam Focusser to display over other apps so it can show the adaptive Mindful Pause breathing prompt, hard-block shield, and brief Shorts-blocked banners.",
        primaryLabel = "Allow Display Over Apps",
        onPrimaryClick = onAllowOverlay,
        secondaryLabel = "Verify",
        onSecondaryClick = onVerify
    )
}

@Composable
fun NotificationDndPermissionScreen(
    notificationAccessGranted: Boolean,
    dndPolicyGranted: Boolean,
    postNotificationsGranted: Boolean = true,
    onGrantNotificationAccess: () -> Unit,
    onGrantDndPolicy: () -> Unit,
    onSkipSilentMode: () -> Unit,
    onRuntimeNotificationResult: () -> Unit = {}
) {
    val runtimeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRuntimeNotificationResult() }

    val statusText = buildString {
        append(if (postNotificationsGranted) "Post Notifications: Granted" else "Post Notifications: Missing")
        append(" • ")
        append(if (notificationAccessGranted) "Notification Listener: Enabled" else "Notification Listener: Missing")
        append(" • ")
        append(if (dndPolicyGranted) "DND Policy: Granted" else "DND Policy: Missing")
    }
    BaseActionStateScreen(
        icon = Icons.Rounded.NotificationsPaused,
        tint = FocusIndigo,
        title = "Silent Focus Permissions",
        reason = "Silent Focus automatically enables Do Not Disturb and holds distracting notifications from blocked apps until your session finishes, then shows a clean summary.",
        extraDetail = statusText,
        primaryLabel = if (!postNotificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            "Allow Post Notifications"
        } else {
            "Grant Notification Access"
        },
        onPrimaryClick = {
            if (!postNotificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runtimeLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onGrantNotificationAccess()
            }
        },
        secondaryLabel = if (!dndPolicyGranted) "Grant Do Not Disturb Access" else "Skip Silent Mode",
        onSecondaryClick = if (!dndPolicyGranted) onGrantDndPolicy else onSkipSilentMode,
        tertiaryLabel = if (!dndPolicyGranted) "Skip Silent Mode" else null,
        onTertiaryClick = if (!dndPolicyGranted) onSkipSilentMode else null
    )
}

@Composable
fun DeviceAdminSetupScreen(
    onEnableDeviceAdmin: () -> Unit,
    onVerifyStatus: () -> Unit
) {
    BaseActionStateScreen(
        icon = Icons.Rounded.AdminPanelSettings,
        tint = FocusAmber,
        title = "Uninstall Protection",
        reason = "Activating Device Admin adds an anti-bypass lock so Exam Focusser cannot be uninstalled mid-session during Strict Mode.",
        primaryLabel = "Activate Device Admin",
        onPrimaryClick = onEnableDeviceAdmin,
        secondaryLabel = "Verify Status",
        onSecondaryClick = onVerifyStatus
    )
}

@Composable
fun BatteryOptimizationScreen(
    onDisableBatteryOptimization: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onVerifyStatus: () -> Unit
) {
    BaseActionStateScreen(
        icon = Icons.Rounded.BatteryAlert,
        tint = FocusAmber,
        title = "Keep Shield Alive",
        reason = "Aggressive OEM battery savers can kill Accessibility and Timer services in the background. Set Exam Focusser to Unrestricted battery usage.",
        primaryLabel = "Fix Battery Restrictions",
        onPrimaryClick = onDisableBatteryOptimization,
        secondaryLabel = "Open Battery Settings",
        onSecondaryClick = onOpenBatterySettings,
        tertiaryLabel = "Verify Status",
        onTertiaryClick = onVerifyStatus
    )
}

@Composable
fun EmptyStateScreen(
    type: EmptyStateType,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, title, reason, cta) = emptyStateMeta(type)
    BaseActionStateScreen(
        icon = icon,
        tint = FocusMint,
        title = title,
        reason = reason,
        primaryLabel = cta,
        onPrimaryClick = onPrimaryAction,
        modifier = modifier
    )
}

@Composable
fun AppLoadFailureScreen(
    title: String,
    message: String,
    diagnosticLog: String,
    onReloadSafely: () -> Unit,
    onResetActiveSession: () -> Unit,
    onBackClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    BaseActionStateScreen(
        icon = Icons.Rounded.BugReport,
        tint = FocusCrimson,
        title = title,
        reason = message,
        extraDetail = diagnosticLog,
        onBackClick = onBackClick,
        primaryLabel = "Reload Safely",
        onPrimaryClick = onReloadSafely,
        secondaryLabel = "Reset Active Session",
        onSecondaryClick = onResetActiveSession,
        tertiaryLabel = if (copied) "Diagnostic Log Copied" else "Copy Diagnostic Log",
        onTertiaryClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Exam Focusser Diagnostic", diagnosticLog))
            copied = true
        }
    )
}

@Composable
fun PermissionRouteScreen(
    issueType: PermissionIssueType,
    isRevokedDuringProtection: Boolean,
    notificationAccessGranted: Boolean,
    dndPolicyGranted: Boolean,
    postNotificationsGranted: Boolean = true,
    onOpenAccessibility: () -> Unit,
    onOpenBatteryPrompt: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenNotificationListener: () -> Unit,
    onOpenDndPolicy: () -> Unit,
    onOpenDeviceAdmin: () -> Unit,
    onVerifyAndClose: () -> Unit,
    onSkipSilentMode: () -> Unit,
    onOpenAppInfo: (() -> Unit)? = null,
    onNavigateBack: (() -> Unit)? = null
) {
    Surface(
        color = ObsidianBackground,
        contentColor = TextPrimary,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (issueType) {
                PermissionIssueType.ACCESSIBILITY -> AccessibilityRevokedScreen(
                    isRevokedDuringProtection = isRevokedDuringProtection,
                    onReenableAccessibility = onOpenAccessibility,
                    onFixBatteryRestrictions = onOpenBatterySettings,
                    onVerifyStatus = onVerifyAndClose,
                    onOpenAppInfo = onOpenAppInfo
                )
                PermissionIssueType.USAGE_ACCESS -> UsageAccessMissingScreen(
                    onGrantUsageAccess = onOpenUsageAccess,
                    onCheckAgain = onVerifyAndClose
                )
                PermissionIssueType.OVERLAY -> OverlayMissingScreen(
                    onAllowOverlay = onOpenOverlay,
                    onVerify = onVerifyAndClose
                )
                PermissionIssueType.NOTIFICATION_DND -> NotificationDndPermissionScreen(
                    notificationAccessGranted = notificationAccessGranted,
                    dndPolicyGranted = dndPolicyGranted,
                    postNotificationsGranted = postNotificationsGranted,
                    onGrantNotificationAccess = onOpenNotificationListener,
                    onGrantDndPolicy = onOpenDndPolicy,
                    onSkipSilentMode = onSkipSilentMode,
                    onRuntimeNotificationResult = onVerifyAndClose
                )
                PermissionIssueType.DEVICE_ADMIN -> DeviceAdminSetupScreen(
                    onEnableDeviceAdmin = onOpenDeviceAdmin,
                    onVerifyStatus = onVerifyAndClose
                )
                PermissionIssueType.BATTERY_OPTIMIZATION -> BatteryOptimizationScreen(
                    onDisableBatteryOptimization = onOpenBatteryPrompt,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onVerifyStatus = onVerifyAndClose
                )
            }

            if (onNavigateBack != null) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
            }
        }
    }
}

private fun emptyStateMeta(type: EmptyStateType): Quadruple<ImageVector, String, String, String> =
    when (type) {
        EmptyStateType.NO_BLOCKED_APPS -> Quadruple(
            Icons.Rounded.Apps,
            "No Blocked Apps Selected",
            "Pick distracting social or video apps to guard with Hard Block, Daily Time Budgets, or an adaptive Mindful Pause.",
            "Choose Apps to Block"
        )
        EmptyStateType.NO_SCHEDULES -> Quadruple(
            Icons.Rounded.CalendarMonth,
            "No Schedules Created",
            "Automate recurring focus blocks like Morning Study Hours or Bedtime Detox so shields activate on autopilot.",
            "Create First Schedule"
        )
        EmptyStateType.NO_FOCUS_HISTORY -> Quadruple(
            Icons.Rounded.History,
            "No Focus History Yet",
            "Complete your first Pomodoro or Countdown session to unlock focus streaks, tag distribution, and daily momentum.",
            "Start First Focus Session"
        )
    }

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

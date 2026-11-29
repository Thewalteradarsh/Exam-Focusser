package com.regainclone.focus.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.regainclone.focus.RegainApplication
import com.regainclone.focus.domain.model.PermissionIssueType
import com.regainclone.focus.domain.model.UiState
import com.regainclone.focus.ui.screens.blocker.BlockerScreen
import com.regainclone.focus.ui.screens.coach.AiStudyCoachScreen
import com.regainclone.focus.ui.screens.home.HomeScreen
import com.regainclone.focus.ui.screens.insights.InsightsScreen
import com.regainclone.focus.ui.screens.permissions.PermissionGateScreen
import com.regainclone.focus.ui.screens.planner.PlannerScreen
import com.regainclone.focus.ui.screens.rooms.RoomsScreen
import com.regainclone.focus.ui.screens.state.AppLoadFailureScreen
import com.regainclone.focus.ui.screens.state.BrandedSplashScreen
import com.regainclone.focus.ui.screens.state.PermissionRouteScreen
import com.regainclone.focus.ui.theme.FocusMint
import com.regainclone.focus.ui.theme.ObsidianBackground
import com.regainclone.focus.ui.theme.ObsidianSurface
import com.regainclone.focus.ui.theme.ResponsiveLayout
import com.regainclone.focus.ui.theme.TextPrimary
import com.regainclone.focus.ui.viewmodel.AiStudyCoachViewModel
import com.regainclone.focus.ui.viewmodel.BlockerViewModel
import com.regainclone.focus.ui.viewmodel.HomeViewModel
import com.regainclone.focus.ui.viewmodel.InsightsViewModel
import com.regainclone.focus.ui.viewmodel.PlannerViewModel
import com.regainclone.focus.ui.viewmodel.RegainViewModelFactory
import com.regainclone.focus.ui.viewmodel.RoomsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Timer),
    BLOCKER("Blocker", Icons.Rounded.Shield),
    PLANNER("Planner", Icons.Rounded.CalendarMonth),
    INSIGHTS("Insights", Icons.Rounded.Insights),
    ROOMS("Rooms", Icons.Rounded.Groups)
}

@Composable
fun RegainApp() {
    val context = LocalContext.current
    val view = LocalView.current
    val app = context.applicationContext as RegainApplication
    val factory = remember(app) { RegainViewModelFactory(app) }
    val healthChecker = app.container.permissionHealthChecker
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val homeVm: HomeViewModel = viewModel(factory = factory)
    val blockerVm: BlockerViewModel = viewModel(factory = factory)
    val plannerVm: PlannerViewModel = viewModel(factory = factory)
    val insightsVm: InsightsViewModel = viewModel(factory = factory)
    val roomsVm: RoomsViewModel = viewModel(factory = factory)
    val coachVm: AiStudyCoachViewModel = viewModel(factory = factory)

    val homeState by homeVm.uiState.collectAsStateWithLifecycle()
    val blockerState by blockerVm.uiState.collectAsStateWithLifecycle()
    val plannerState by plannerVm.uiState.collectAsStateWithLifecycle()
    val insightsState by insightsVm.uiState.collectAsStateWithLifecycle()
    val roomsState by roomsVm.uiState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var activePermissionScreen by remember { mutableStateOf<PermissionIssueType?>(null) }
    var activePermissionRevokedFlag by remember { mutableStateOf(false) }
    var activeDiagnosticScreenLog by remember { mutableStateOf<String?>(null) }
    var dismissedRevokedAlertOnce by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }
    var showStudyAssistant by remember { mutableStateOf(false) }
    var permissionGateEnteredThisSession by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(1100L)
        showSplash = false
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                homeVm.refreshHealth()
                plannerVm.refreshPermissions()
                insightsVm.refresh()
                if (currentTab == MainTab.ROOMS) {
                    roomsVm.syncRooms()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun launchSettingsSafely(primary: Intent, vararg fallbacks: Intent) {
        val candidates = listOf(primary) + fallbacks.toList() + listOf(healthChecker.appDetailsSettingsIntent())
        for (intent in candidates) {
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return
        }
    }

    fun openPermissionFix(type: PermissionIssueType) {
        val currentHealth = (homeState as? UiState.Success)?.data?.healthStatus
        activePermissionRevokedFlag = type == PermissionIssueType.ACCESSIBILITY &&
            (currentHealth?.protectionRevokedAlert == true)
        activePermissionScreen = type
    }

    // Keep system status/nav bar icon colors matched to white splash vs dark-first screens
    val isLightSurfaceShowing = showSplash || homeState is UiState.Loading
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = isLightSurfaceShowing
            insetsController.isAppearanceLightNavigationBars = isLightSurfaceShowing
        }
    }

    Surface(
        color = ObsidianBackground,
        contentColor = TextPrimary,
        modifier = Modifier.fillMaxSize()
    ) {
        if (showSplash || homeState is UiState.Loading) {
            BrandedSplashScreen()
            return@Surface
        }

        val currentData = (homeState as? UiState.Success)?.data
        val currentHealth = currentData?.healthStatus
        val currentPrefs = currentData?.preferences

        if (activeDiagnosticScreenLog != null) {
            BackHandler { activeDiagnosticScreenLog = null }
            AppLoadFailureScreen(
                title = "Diagnostic Report",
                message = "A previous runtime error was captured cleanly. You can reload safely, reset the active session, or copy the log.",
                diagnosticLog = activeDiagnosticScreenLog.orEmpty(),
                onBackClick = { activeDiagnosticScreenLog = null },
                onReloadSafely = {
                    homeVm.dismissCrashBanner()
                    activeDiagnosticScreenLog = null
                },
                onResetActiveSession = {
                    homeVm.resetSessionSafely()
                    activeDiagnosticScreenLog = null
                }
            )
            return@Surface
        }

        // Mandatory All-Permissions Gate immediately after splash if any required permission is missing
        if (currentHealth != null && currentPrefs != null) {
            val gateSatisfied = currentHealth.allSevenPermissionsReady ||
                (currentHealth.corePermissionsReady && (currentPrefs.limitedModeAccepted || permissionGateEnteredThisSession))

            if (!gateSatisfied) {
                PermissionGateScreen(
                    health = currentHealth,
                    onRefreshPermissions = {
                        homeVm.refreshHealth()
                        plannerVm.refreshPermissions()
                        insightsVm.refresh()
                    },
                    onOpenUsageAccess = { launchSettingsSafely(healthChecker.usageAccessSettingsIntent()) },
                    onOpenOverlay = { launchSettingsSafely(healthChecker.overlayPermissionIntent()) },
                    onOpenAccessibility = { launchSettingsSafely(healthChecker.accessibilitySettingsIntent()) },
                    onOpenAppInfo = { launchSettingsSafely(healthChecker.appDetailsSettingsIntent()) },
                    onOpenBatteryOptimization = {
                        launchSettingsSafely(
                            healthChecker.batteryOptimizationIntent(),
                            healthChecker.batteryOptimizationListIntent()
                        )
                    },
                    onOpenNotificationListener = { launchSettingsSafely(healthChecker.notificationListenerSettingsIntent()) },
                    onOpenDndPolicy = { launchSettingsSafely(healthChecker.dndPolicySettingsIntent()) },
                    onOpenExactAlarm = { launchSettingsSafely(healthChecker.exactAlarmSettingsIntent()) },
                    onOpenDeviceAdmin = { launchSettingsSafely(healthChecker.deviceAdminIntent()) },
                    onEnterApp = {
                        permissionGateEnteredThisSession = true
                    },
                    onContinueLimitedMode = {
                        homeVm.acceptLimitedPermissionMode()
                        permissionGateEnteredThisSession = true
                    }
                )
                return@Surface
            }
        }

        // Detect if Accessibility service was revoked/killed while protection was active
        LaunchedEffect(currentHealth?.protectionRevokedAlert, currentHealth?.accessibilityEnabled) {
            if (currentHealth?.protectionRevokedAlert == true && !dismissedRevokedAlertOnce) {
                activePermissionRevokedFlag = true
                activePermissionScreen = PermissionIssueType.ACCESSIBILITY
            } else if (currentHealth?.accessibilityEnabled == true) {
                dismissedRevokedAlertOnce = false
                if (activePermissionScreen == PermissionIssueType.ACCESSIBILITY) {
                    activePermissionScreen = null
                }
            }
        }

        if (showStudyAssistant || (currentPrefs != null && !currentPrefs.hasCompletedAiVoiceCoach)) {
            BackHandler {
                coachVm.stopVoiceAndSpeech()
                homeVm.markStudyAssistantSkipped()
                showStudyAssistant = false
            }
            AiStudyCoachScreen(
                coachVm = coachVm,
                initialGoal = currentPrefs?.personalStudyGoal.orEmpty(),
                initialMinutes = currentPrefs?.dailyFocusGoalMinutes ?: 120,
                onApplyPlan = { plan ->
                    coachVm.stopVoiceAndSpeech()
                    homeVm.applyStudyAssistantPlan(plan)
                    showStudyAssistant = false
                    currentTab = MainTab.HOME
                },
                onDismiss = {
                    coachVm.stopVoiceAndSpeech()
                    homeVm.markStudyAssistantSkipped()
                    showStudyAssistant = false
                }
            )
            return@Surface
        }

        if (activePermissionScreen != null) {
            val issue = activePermissionScreen!!
            BackHandler {
                if (issue == PermissionIssueType.ACCESSIBILITY) {
                    dismissedRevokedAlertOnce = true
                }
                activePermissionScreen = null
            }

            Box(modifier = Modifier.fillMaxSize()) {
                PermissionRouteScreen(
                    issueType = issue,
                    isRevokedDuringProtection = activePermissionRevokedFlag,
                    notificationAccessGranted = healthChecker.isNotificationListenerEnabled(),
                    dndPolicyGranted = healthChecker.isDndAccessGranted(),
                    postNotificationsGranted = healthChecker.hasPostNotificationsPermission(),
                    onOpenAccessibility = { launchSettingsSafely(healthChecker.accessibilitySettingsIntent()) },
                    onOpenBatteryPrompt = {
                        launchSettingsSafely(
                            healthChecker.batteryOptimizationIntent(),
                            healthChecker.batteryOptimizationListIntent()
                        )
                    },
                    onOpenBatterySettings = { launchSettingsSafely(healthChecker.batteryOptimizationListIntent()) },
                    onOpenUsageAccess = { launchSettingsSafely(healthChecker.usageAccessSettingsIntent()) },
                    onOpenOverlay = { launchSettingsSafely(healthChecker.overlayPermissionIntent()) },
                    onOpenNotificationListener = { launchSettingsSafely(healthChecker.notificationListenerSettingsIntent()) },
                    onOpenDndPolicy = { launchSettingsSafely(healthChecker.dndPolicySettingsIntent()) },
                    onOpenDeviceAdmin = { launchSettingsSafely(healthChecker.deviceAdminIntent()) },
                    onVerifyAndClose = {
                        homeVm.refreshHealth()
                        plannerVm.refreshPermissions()
                        insightsVm.refresh()
                        val updated = healthChecker.checkHealth(currentPrefs?.protectionMasterEnabled == true)
                        val resolved = when (issue) {
                            PermissionIssueType.ACCESSIBILITY -> updated.accessibilityEnabled
                            PermissionIssueType.USAGE_ACCESS -> updated.usageAccessGranted
                            PermissionIssueType.OVERLAY -> updated.overlayGranted
                            PermissionIssueType.NOTIFICATION_DND -> updated.dndAndNotificationsHealthy && updated.postNotificationsGranted
                            PermissionIssueType.DEVICE_ADMIN -> updated.deviceAdminActive
                            PermissionIssueType.BATTERY_OPTIMIZATION -> updated.batteryUnrestricted
                        }
                        if (resolved) {
                            activePermissionScreen = null
                        } else {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Permission is still off in Settings. Enable it or tap Back.")
                            }
                        }
                    },
                    onSkipSilentMode = {
                        homeVm.toggleSilentFocus(false)
                        activePermissionScreen = null
                    },
                    onOpenAppInfo = {
                        launchSettingsSafely(healthChecker.appDetailsSettingsIntent())
                    },
                    onNavigateBack = {
                        if (issue == PermissionIssueType.ACCESSIBILITY) {
                            dismissedRevokedAlertOnce = true
                        }
                        activePermissionScreen = null
                    }
                )
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .safeDrawingPadding()
                        .padding(16.dp)
                )
            }
            return@Surface
        }

        ResponsiveLayout(modifier = Modifier.fillMaxSize()) { spec ->
            Scaffold(
                containerColor = ObsidianBackground,
                contentColor = TextPrimary,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!spec.useNavigationRail) {
                        NavigationBar(containerColor = ObsidianSurface) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        currentTab = tab
                                        if (tab == MainTab.ROOMS) {
                                            roomsVm.syncRooms()
                                        } else if (tab == MainTab.INSIGHTS) {
                                            insightsVm.refresh()
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = FocusMint,
                                        selectedTextColor = FocusMint,
                                        indicatorColor = FocusMint.copy(alpha = 0.16f)
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (spec.useNavigationRail) {
                        NavigationRail(
                            containerColor = ObsidianSurface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.weight(1f))
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        currentTab = tab
                                        if (tab == MainTab.ROOMS) {
                                            roomsVm.syncRooms()
                                        } else if (tab == MainTab.INSIGHTS) {
                                            insightsVm.refresh()
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = FocusMint,
                                        selectedTextColor = FocusMint,
                                        indicatorColor = FocusMint.copy(alpha = 0.16f)
                                    )
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                uiState = homeState,
                                onHealthPillClick = { openPermissionFix(it) },
                                onSelectMode = homeVm::selectMode,
                                onSelectTag = homeVm::selectTag,
                                onAddCustomTag = homeVm::addCustomTag,
                                onSelectTheme = homeVm::selectTheme,
                                onSelectAmbientSound = homeVm::selectAmbientSound,
                                onVolumeChange = homeVm::setAmbientVolume,
                                onToggleStrictMode = homeVm::toggleStrictMode,
                                onToggleSilentFocus = homeVm::toggleSilentFocus,
                                onUpdatePomodoroConfig = homeVm::updatePomodoroConfig,
                                onUpdateCountdownMinutes = homeVm::updateCountdownMinutes,
                                onStartTimer = homeVm::startTimer,
                                onPauseTimer = homeVm::pauseTimer,
                                onResumeTimer = homeVm::resumeTimer,
                                onStopTimer = homeVm::stopTimer,
                                onClearHeldNotifications = homeVm::clearHeldNotifications,
                                onOpenCrashDiagnosticScreen = { log -> activeDiagnosticScreenLog = log },
                                onDismissCrashBanner = homeVm::dismissCrashBanner,
                                onReloadHome = homeVm::refreshHealth,
                                onResetSessionSafely = homeVm::resetSessionSafely,
                                onOpenStudyAssistant = { showStudyAssistant = true }
                            )

                            MainTab.BLOCKER -> BlockerScreen(
                                uiState = blockerState,
                                onSetFilter = blockerVm::setFilter,
                                onSearchChange = blockerVm::setSearchQuery,
                                onSetAppRule = blockerVm::setAppRule,
                                onUpdatePrefs = blockerVm::updatePrefs,
                                onAddChannel = blockerVm::addWhitelistedChannel,
                                onRemoveChannel = blockerVm::removeWhitelistedChannel,
                                onAddWebsiteRule = blockerVm::addWebsiteRule,
                                onRemoveWebsiteRule = blockerVm::removeWebsiteRule,
                                onPreviewMindfulPause = blockerVm::previewMindfulPauseOverlay,
                                onOpenPermissionFix = { openPermissionFix(it) },
                                onReloadApps = blockerVm::loadAppsAndObserve,
                                onResetSession = homeVm::resetSessionSafely
                            )

                            MainTab.PLANNER -> PlannerScreen(
                                uiState = plannerState,
                                onSelectDay = plannerVm::selectDay,
                                onSaveSchedule = plannerVm::saveSchedule,
                                onToggleSchedule = plannerVm::toggleSchedule,
                                onDeleteSchedule = plannerVm::deleteSchedule,
                                onToggleSilentFocus = plannerVm::toggleSilentFocus,
                                onClearHeldNotifications = plannerVm::clearHeldNotifications,
                                onOpenSilentFocusPermission = { openPermissionFix(it) },
                                onReload = plannerVm::refreshPermissions,
                                onResetSession = homeVm::resetSessionSafely
                            )

                            MainTab.INSIGHTS -> InsightsScreen(
                                uiState = insightsState,
                                onGrantUsageAccess = { launchSettingsSafely(healthChecker.usageAccessSettingsIntent()) },
                                onRefresh = insightsVm::refresh,
                                onUpdateGoals = insightsVm::updateDailyGoals,
                                onStartFirstFocusSession = { currentTab = MainTab.HOME },
                                onResetSession = homeVm::resetSessionSafely
                            )

                            MainTab.ROOMS -> RoomsScreen(
                                uiState = roomsState,
                                currentDisplayName = currentPrefs?.userDisplayName ?: "Focus Learner",
                                currentEndpoint = currentPrefs?.roomBackendEndpoint ?: "local://demo-sync",
                                onSyncRooms = roomsVm::syncRooms,
                                onSwitchToSoloFocus = { currentTab = MainTab.HOME },
                                onOpenNetworkSettings = { launchSettingsSafely(healthChecker.networkSettingsIntent()) },
                                onJoinRoom = roomsVm::joinRoom,
                                onLeaveRoom = roomsVm::leaveRoom,
                                onCreateRoom = roomsVm::createRoom,
                                onUpdateSyncProfile = roomsVm::updateSyncProfile,
                                onResetSession = homeVm::resetSessionSafely
                            )
                        }
                    }
                }
            }
        }
    }
}

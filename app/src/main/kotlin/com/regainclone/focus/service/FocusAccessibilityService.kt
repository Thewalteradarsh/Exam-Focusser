package com.regainclone.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.regainclone.focus.MainActivity
import com.regainclone.focus.RegainApplication
import com.regainclone.focus.domain.model.ActiveTimerSnapshot
import com.regainclone.focus.domain.model.AppRule
import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.BlockingAction
import com.regainclone.focus.domain.model.FocusPreferences
import com.regainclone.focus.engine.algorithms.AccessibilityScanFinding
import com.regainclone.focus.engine.algorithms.AccessibilityTreeScanner
import com.regainclone.focus.engine.algorithms.AhoCorasickMatcher
import com.regainclone.focus.engine.algorithms.FocusDfaEvent
import com.regainclone.focus.engine.algorithms.FocusDfaState
import com.regainclone.focus.engine.algorithms.ReversedDomainTrie
import com.regainclone.focus.engine.algorithms.WindowGeometryMetrics
import com.regainclone.focus.engine.algorithms.toScannableNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FocusAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val app by lazy { application as RegainApplication }
    private val powerManager: PowerManager? by lazy { getSystemService(PowerManager::class.java) }

    private val treeScanner = AccessibilityTreeScanner(maxDepth = 8, maxVisitedNodes = 60, debounceMs = 280L)

    @Volatile private var cachedRules: Map<String, AppRule> = emptyMap()
    @Volatile private var cachedDailyLimitPackages: Set<String> = emptySet()
    @Volatile private var cachedPrefs: FocusPreferences = FocusPreferences()
    @Volatile private var cachedActiveSession: ActiveTimerSnapshot = ActiveTimerSnapshot()
    @Volatile private var cachedUsageMinutes: Map<String, Int> = emptyMap()

    @Volatile private var youtubeChannelMatcher: AhoCorasickMatcher = AhoCorasickMatcher(emptyList())
    @Volatile private var blockedDomainTrie: ReversedDomainTrie = ReversedDomainTrie()
    @Volatile private var studyWhitelistTrie: ReversedDomainTrie = ReversedDomainTrie()
    @Volatile private var hasBlockedDomains: Boolean = false

    private val adultKeywordMatcher = AhoCorasickMatcher(
        listOf(
            "pornhub", "xvideos", "xnxx", "xhamster", "redtube", "youporn",
            "onlyfans", "chaturbate", "stripchat", "hentai", "nsfw", "xxx"
        )
    )

    @Volatile private var lastUsageRefreshMs: Long = 0L
    @Volatile private var lastTamperContentCheckMs: Long = 0L
    @Volatile private var lastRuleEvalMs: Long = 0L
    @Volatile private var lastContentScanIpcMs: Long = 0L
    private var lastShortFormActionMs: Long = 0L
    private var lastOverlayTriggerMs: Long = 0L
    private var lastUrlBlockMs: Long = 0L
    private var lastSettingsBlockMs: Long = 0L
    private var lastPromptedPkg: String? = null

    private val browserPackages = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.brave.browser",
        "com.microsoft.emmx",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "com.sec.android.app.sbrowser"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isServiceConnected.value = true

        scope.launch {
            app.container.preferencesRepository.preferences.collect { prefs ->
                cachedPrefs = prefs
            }
        }
        scope.launch {
            app.container.focusSessionRepository.activeSession.collect { session ->
                cachedActiveSession = session
            }
        }
        scope.launch {
            app.container.appBlockerRepository.appRules.collect { rules ->
                cachedRules = rules.associateBy { it.packageName }
                val nextDailyTargets = rules
                    .filter { it.ruleType == AppRuleType.DAILY_LIMIT }
                    .map { it.packageName }
                    .toSet()
                if (nextDailyTargets != cachedDailyLimitPackages) {
                    cachedDailyLimitPackages = nextDailyTargets
                    lastUsageRefreshMs = 0L
                }
            }
        }
        scope.launch {
            app.container.appBlockerRepository.whitelistedChannels.collect { channels ->
                youtubeChannelMatcher = AhoCorasickMatcher(channels.map { it.channelName })
            }
        }
        scope.launch {
            app.container.appBlockerRepository.websiteRules.collect { siteRules ->
                val blockedPatterns = siteRules.filter { !it.isStudyWhitelist }.map { it.pattern }
                blockedDomainTrie = ReversedDomainTrie(blockedPatterns)
                studyWhitelistTrie = ReversedDomainTrie(siteRules.filter { it.isStudyWhitelist }.map { it.pattern })
                hasBlockedDomains = blockedPatterns.isNotEmpty()
            }
        }
        scope.launch {
            app.container.preferencesRepository.setProtectionMasterEnabled(true)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (powerManager?.isInteractive == false) return
        val pkg = event.packageName?.toString() ?: return

        val eventType = event.eventType
        val isStateChange = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        val isWindowsChanged = eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        val isContentChanged = eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        if (!isStateChange && !isWindowsChanged && !isContentChanged) return

        val now = System.currentTimeMillis()
        val isSettingsOrInstaller = pkg == "com.android.settings" || pkg.contains("packageinstaller")
        val needsContentScan = isInspectableTarget(pkg)
        val hasRule = cachedRules.containsKey(pkg)

        // 1. Tamper Heuristic Engine (Ring Buffer + Window Geometry Check) during STRICT_LOCKED / active shield
        val dfaState = app.container.focusStateMachine.currentState
        val isStrictLocked = dfaState == FocusDfaState.STRICT_LOCKED ||
            (cachedActiveSession.isActive && cachedActiveSession.strictMode)
        val isProtectedSession = isStrictLocked ||
            (cachedActiveSession.isActive && cachedPrefs.antiTamperEnabled)

        // Pre-IPC fast exit: avoid Binder IPC for content/window churn unless needed for active inspection
        if (!isStateChange && !needsContentScan && !(isProtectedSession && (isWindowsChanged || isSettingsOrInstaller)) && !hasRule) {
            return
        }

        if (isProtectedSession) {
            val shouldEvaluateTamper = isStateChange || isWindowsChanged ||
                (isSettingsOrInstaller && isContentChanged && now - lastTamperContentCheckMs >= 280L)

            if (shouldEvaluateTamper) {
                if (isContentChanged) lastTamperContentCheckMs = now
                val screenTextSnippet = if (isSettingsOrInstaller) {
                    collectShallowText(rootInActiveWindow)
                } else ""

                if (isStateChange) {
                    app.container.tamperHeuristicEngine.recordWindowTransition(pkg, screenTextSnippet, now)
                }

                val geometry = if (isStateChange || isWindowsChanged) {
                    computeWindowGeometryMetrics()
                } else null

                val tamper = app.container.tamperHeuristicEngine.evaluateTamper(
                    strictLocked = isStrictLocked,
                    antiTamperEnabled = cachedPrefs.antiTamperEnabled,
                    preventSplitScreen = cachedPrefs.preventSplitScreen,
                    currentPackage = pkg,
                    currentScreenText = screenTextSnippet,
                    geometry = geometry,
                    nowMs = now
                )
                if (tamper.isTamperDetected) {
                    if (now - lastSettingsBlockMs > 1400L) {
                        lastSettingsBlockMs = now
                        scope.launch {
                            app.container.focusStateMachine.dispatch(FocusDfaEvent.TamperDetected(tamper.reason))
                        }
                        performGlobalAction(GLOBAL_ACTION_HOME)
                        app.container.overlayPromptManager.showHardBlockOverlay(
                            title = "Tamper Guard Active",
                            reason = tamper.reason,
                            onReturnToFocus = {
                                scope.launch {
                                    app.container.focusStateMachine.dispatch(FocusDfaEvent.PauseCompleted(pkg))
                                }
                                launchRegainHome()
                            }
                        )
                    }
                    return
                }
            }
        }

        // Never block Phone Dialer, Clock/Alarms, System UI, or Exam Focusser (O(1) cached check)
        if (app.container.installedAppsDataSource.isProtectedApp(pkg)) {
            if (isStateChange) lastPromptedPkg = null
            return
        }

        // 2. App-level blocking / Daily Limits / Adaptive Mindful Pause
        if (hasRule && (isStateChange || now - lastRuleEvalMs >= 1000L)) {
            lastRuleEvalMs = now
            refreshUsageIfStale(pkg, now)
            if (evaluateAppRule(pkg, now)) {
                return
            }
        }

        // 3. Depth-Bounded Iterative BFS + Pre-IPC Debounced LRU Scan (only for active inspectable targets)
        if (!needsContentScan) return
        if (!isStateChange && now - lastContentScanIpcMs < 280L) return
        lastContentScanIpcMs = now

        val root = rootInActiveWindow ?: return
        val windowSig = "${event.windowId}:${event.className ?: ""}:${root.childCount}"
        val finding = treeScanner.scanIfNotDebounced(
            packageName = pkg,
            windowSignature = windowSig,
            nowMs = now,
            checkYoutubeShorts = cachedPrefs.blockYoutubeShorts,
            checkInstagramReels = cachedPrefs.blockInstagramReels,
            checkSnapchatSpotlight = cachedPrefs.blockSnapchatSpotlight,
            checkFacebookReels = cachedPrefs.blockFacebookReels,
            checkYoutubeStudyMode = cachedPrefs.youtubeStudyModeEnabled,
            isSupportedBrowser = browserPackages.contains(pkg),
            rootProvider = { root.toScannableNode() }
        ) ?: return

        when (finding) {
            is AccessibilityScanFinding.ShortFormDetected -> {
                if (now - lastShortFormActionMs > 1300L) {
                    lastShortFormActionMs = now
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    app.container.overlayPromptManager.showBriefToastBanner("${finding.platformLabel} blocked • Stay in flow")
                }
            }

            is AccessibilityScanFinding.YoutubeVideoChannelDetected -> {
                if (now - lastShortFormActionMs > 1400L) {
                    val isAllowed = youtubeChannelMatcher.containsAny(finding.channelName)
                    if (!isAllowed) {
                        lastShortFormActionMs = now
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        app.container.overlayPromptManager.showBriefToastBanner(
                            "Study Mode: \"${finding.channelName}\" isn't whitelisted"
                        )
                    }
                }
            }

            is AccessibilityScanFinding.BrowserUrlDetected -> {
                evaluateBrowserUrl(finding.urlText, now)
            }

            AccessibilityScanFinding.None -> Unit
        }
    }

    private fun isInspectableTarget(pkg: String): Boolean {
        if (pkg == "com.google.android.youtube") {
            return cachedPrefs.blockYoutubeShorts || cachedPrefs.youtubeStudyModeEnabled
        }
        if (pkg == "com.instagram.android") return cachedPrefs.blockInstagramReels
        if (pkg == "com.snapchat.android") return cachedPrefs.blockSnapchatSpotlight
        if (pkg == "com.facebook.katana") return cachedPrefs.blockFacebookReels
        if (browserPackages.contains(pkg)) {
            return cachedPrefs.adultFilterEnabled || cachedPrefs.browserStudyModeEnabled || hasBlockedDomains
        }
        return false
    }

    private fun refreshUsageIfStale(pkg: String, now: Long) {
        val dailyTargets = cachedDailyLimitPackages
        if (dailyTargets.isEmpty() || !dailyTargets.contains(pkg)) return
        if (now - lastUsageRefreshMs > 20_000L) {
            lastUsageRefreshMs = now
            scope.launch(Dispatchers.IO) {
                if (app.container.permissionHealthChecker.hasUsageStatsPermission()) {
                    cachedUsageMinutes = app.container.usageStatsDataSource.getTodayUsageByPackage(dailyTargets)
                }
            }
        }
    }

    private fun evaluateAppRule(pkg: String, now: Long): Boolean {
        val rule = cachedRules[pkg] ?: return false
        val todayUsage = cachedUsageMinutes[pkg] ?: 0
        val decision = app.container.evaluateBlockingDecisionUseCase(
            rule = rule,
            todayUsageMinutes = todayUsage,
            isFocusSessionRunning = cachedActiveSession.isActive && cachedActiveSession.isRunning,
            nowEpochMs = now
        )

        return when (decision.action) {
            BlockingAction.ALLOW -> {
                if (lastPromptedPkg == pkg) lastPromptedPkg = null
                false
            }
            BlockingAction.BLOCK_HARD,
            BlockingAction.BLOCK_DAILY_LIMIT -> {
                if (now - lastOverlayTriggerMs > 1200L) {
                    lastOverlayTriggerMs = now
                    app.container.adaptiveFrictionEngine.recordAttemptAndEvaluate(pkg, now)
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    app.container.overlayPromptManager.showHardBlockOverlay(
                        title = "${decision.appName} is Paused",
                        reason = decision.reason,
                        onReturnToFocus = { launchRegainHome() }
                    )
                }
                true
            }
            BlockingAction.SHOW_MINDFUL_PAUSE -> {
                if (lastPromptedPkg != pkg || now - lastOverlayTriggerMs > 3000L) {
                    lastPromptedPkg = pkg
                    lastOverlayTriggerMs = now
                    val friction = app.container.adaptiveFrictionEngine.recordAttemptAndEvaluate(pkg, now)
                    scope.launch {
                        app.container.focusStateMachine.dispatch(FocusDfaEvent.AppOpened(pkg, requiresMindfulPause = true))
                    }
                    app.container.overlayPromptManager.showMindfulPauseOverlay(
                        appName = decision.appName,
                        pauseDurationSeconds = friction.pauseSeconds,
                        relapseRiskScore = friction.relapseRiskScore,
                        onStayFocused = {
                            lastPromptedPkg = null
                            scope.launch {
                                app.container.focusStateMachine.dispatch(FocusDfaEvent.PauseCompleted(pkg))
                            }
                            performGlobalAction(GLOBAL_ACTION_HOME)
                        },
                        onOpenFiveMinutes = {
                            scope.launch(Dispatchers.IO) {
                                app.container.focusStateMachine.dispatch(FocusDfaEvent.GrantTempPass(pkg, 5))
                                app.container.appBlockerRepository.grantTemporaryMindfulUnlock(pkg, 5)
                            }
                        }
                    )
                }
                true
            }
        }
    }

    private fun evaluateBrowserUrl(rawUrl: String, now: Long) {
        if (now - lastUrlBlockMs < 1500L) return
        val lower = rawUrl.trim().lowercase()
        if (lower.isBlank() ||
            lower.startsWith("chrome://") ||
            lower.startsWith("brave://") ||
            lower.startsWith("edge://") ||
            lower.startsWith("about:") ||
            !lower.contains(".")
        ) {
            return
        }

        val hitsAdultFilter = cachedPrefs.adultFilterEnabled && adultKeywordMatcher.containsAny(lower)
        val matchedBlockedDomain = blockedDomainTrie.findMatchingRule(lower)
        val blockedByStudyMode = cachedPrefs.browserStudyModeEnabled && !studyWhitelistTrie.matches(lower)

        if (hitsAdultFilter || matchedBlockedDomain != null || blockedByStudyMode) {
            lastUrlBlockMs = now
            performGlobalAction(GLOBAL_ACTION_BACK)
            val reason = when {
                hitsAdultFilter -> "Blocked by Adult-Site Filter"
                blockedByStudyMode -> "Browser Study Mode: only whitelisted sites allowed"
                else -> "Blocked website: $matchedBlockedDomain"
            }
            app.container.overlayPromptManager.showBriefToastBanner(reason)
        }
    }

    private fun collectShallowText(root: AccessibilityNodeInfo?): String {
        if (root == null) return ""
        val sb = StringBuilder()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 45) {
            val node = queue.removeFirst()
            visited++
            node.text?.let { sb.append(' ').append(it) }
            node.contentDescription?.let { sb.append(' ').append(it) }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let(queue::addLast)
            }
        }
        return sb.toString()
    }

    private fun computeWindowGeometryMetrics(): WindowGeometryMetrics? {
        val windowsList = runCatching { windows }.getOrNull() ?: return null
        val appWindows = windowsList.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        val single = appWindows.firstOrNull() ?: return WindowGeometryMetrics(appWindows.size, 1f, 1f)
        val bounds = Rect()
        single.getBoundsInScreen(bounds)
        val dm = resources.displayMetrics
        val wRatio = bounds.width().toFloat() / dm.widthPixels.toFloat().coerceAtLeast(1f)
        val hRatio = bounds.height().toFloat() / dm.heightPixels.toFloat().coerceAtLeast(1f)
        return WindowGeometryMetrics(appWindows.size, wRatio, hRatio)
    }

    private fun launchRegainHome() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        runCatching { startActivity(intent) }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        _isServiceConnected.value = false
        treeScanner.clearCache()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _isServiceConnected.value = false
        treeScanner.clearCache()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()
    }
}

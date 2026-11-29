package com.regainclone.focus.engine.algorithms

data class WindowTransitionEvent(
    val packageName: String,
    val screenHint: String,
    val timestampMs: Long
)

data class WindowGeometryMetrics(
    val applicationWindowCount: Int,
    val activeWidthRatio: Float,
    val activeHeightRatio: Float
)

data class TamperAssessment(
    val isTamperDetected: Boolean,
    val reason: String
)

/**
 * Fixed-size timestamped Ring Buffer + Window Geometry Anomaly Detector
 * for preventing Accessibility/Device-Admin tampering and split-screen bypasses in STRICT_LOCKED.
 */
class TamperHeuristicEngine(
    private val capacity: Int = 16
) {
    private val ringBuffer = arrayOfNulls<WindowTransitionEvent>(capacity)
    private var writeIndex = 0
    private var count = 0

    private val sensitiveMatcher = AhoCorasickMatcher(
        listOf(
            "accessibility",
            "device admin",
            "force stop",
            "uninstall",
            "usage access",
            "exam focusser",
            "regainclone"
        )
    )

    @Synchronized
    fun recordWindowTransition(
        packageName: String,
        screenHint: String,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        ringBuffer[writeIndex] = WindowTransitionEvent(packageName, screenHint, timestampMs)
        writeIndex = (writeIndex + 1) % capacity
        if (count < capacity) count++
    }

    @Synchronized
    fun evaluateTamper(
        strictLocked: Boolean,
        antiTamperEnabled: Boolean,
        preventSplitScreen: Boolean,
        currentPackage: String,
        currentScreenText: String,
        geometry: WindowGeometryMetrics?,
        nowMs: Long = System.currentTimeMillis()
    ): TamperAssessment {
        if (!strictLocked && !antiTamperEnabled) {
            return TamperAssessment(false, "Shield unlocked")
        }

        if (strictLocked && preventSplitScreen && geometry != null) {
            if (geometry.applicationWindowCount > 1 ||
                geometry.activeHeightRatio < 0.72f ||
                geometry.activeWidthRatio < 0.78f
            ) {
                return TamperAssessment(true, "Split-screen or floating window detected during Strict Lock")
            }
        }

        val isSettingsOrInstaller = currentPackage == "com.android.settings" ||
            currentPackage == "com.google.android.packageinstaller" ||
            currentPackage == "com.android.packageinstaller"

        if (isSettingsOrInstaller) {
            val matches = sensitiveMatcher.findMatches(currentScreenText).map { it.pattern }.toSet()
            val hitsApp = matches.contains("exam focusser") || matches.contains("regainclone")
            val hitsGuardSection = matches.any {
                it == "accessibility" || it == "device admin" || it == "force stop" ||
                    it == "uninstall" || it == "usage access"
            }

            if (hitsApp && hitsGuardSection) {
                return TamperAssessment(true, "Settings tamper sequence blocked during Strict Lock")
            }

            // Rapid sequence detection in ring buffer (>= 3 Settings/Installer probes within 15s during Strict Lock)
            if (strictLocked) {
                val recentProbes = recentEventsWithin(nowMs - 15_000L).count {
                    it.packageName == "com.android.settings" || it.packageName.contains("packageinstaller")
                }
                if (recentProbes >= 3 && hitsGuardSection) {
                    return TamperAssessment(true, "Repeated settings/accessibility probe blocked")
                }
            }
        }

        return TamperAssessment(false, "Normal window flow")
    }

    @Synchronized
    fun recentEventsWithin(cutoffMs: Long): List<WindowTransitionEvent> {
        val result = ArrayList<WindowTransitionEvent>(count)
        for (i in 0 until count) {
            val idx = (writeIndex - 1 - i + capacity) % capacity
            val item = ringBuffer[idx] ?: continue
            if (item.timestampMs >= cutoffMs) {
                result.add(item)
            }
        }
        return result
    }
}


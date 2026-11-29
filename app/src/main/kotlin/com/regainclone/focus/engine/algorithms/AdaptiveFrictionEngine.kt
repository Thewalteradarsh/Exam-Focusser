package com.regainclone.focus.engine.algorithms

import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class FrictionEvaluation(
    val attemptsInWindow: Int,
    val pauseSeconds: Int,
    val relapseRiskScore: Int
)

/**
 * Circular Sliding Window (last 30 minutes) + Bounded Exponential Backoff
 * for dynamic Mindful Pause duration and Relapse Risk scoring.
 */
class AdaptiveFrictionEngine(
    private val windowDurationMs: Long = 30 * 60_000L,
    private val capacityPerPackage: Int = 32
) {
    private class CircularTimestampBuffer(private val capacity: Int) {
        private val ring = LongArray(capacity)
        private var head = 0
        private var count = 0

        fun add(timestampMs: Long) {
            ring[head] = timestampMs
            head = (head + 1) % capacity
            if (count < capacity) count++
        }

        fun countWithin(cutoffMs: Long): Int {
            var hits = 0
            for (i in 0 until count) {
                val idx = (head - 1 - i + capacity) % capacity
                if (ring[idx] >= cutoffMs) hits++
            }
            return hits
        }
    }

    private val perPackageWindows = HashMap<String, CircularTimestampBuffer>()

    @Synchronized
    fun recordAttemptAndEvaluate(packageName: String, nowMs: Long = System.currentTimeMillis()): FrictionEvaluation {
        val buf = perPackageWindows.getOrPut(packageName) { CircularTimestampBuffer(capacityPerPackage) }
        buf.add(nowMs)
        return evaluate(packageName, nowMs)
    }

    @Synchronized
    fun evaluate(packageName: String, nowMs: Long = System.currentTimeMillis()): FrictionEvaluation {
        val buf = perPackageWindows[packageName]
        val windowAttempts = buf?.countWithin(nowMs - windowDurationMs) ?: 0
        val recentBurst = buf?.countWithin(nowMs - 5 * 60_000L) ?: 0
        val effectiveAttempts = windowAttempts.coerceAtLeast(1)

        // Bounded exponential backoff: min(60, 10 * 1.5^(attempts - 1))
        val backoffSeconds = min(60.0, 10.0 * 1.5.pow((effectiveAttempts - 1).toDouble())).roundToInt()

        val totalRecentAcrossApps = perPackageWindows.values.sumOf { it.countWithin(nowMs - windowDurationMs) }
        val riskScore = ((windowAttempts * 16) + (recentBurst * 14) + (totalRecentAcrossApps * 4)).coerceIn(0, 100)

        return FrictionEvaluation(
            attemptsInWindow = windowAttempts,
            pauseSeconds = backoffSeconds,
            relapseRiskScore = riskScore
        )
    }

    @Synchronized
    fun getTotalAttemptsInWindow(nowMs: Long = System.currentTimeMillis()): Int {
        return perPackageWindows.values.sumOf { it.countWithin(nowMs - windowDurationMs) }
    }
}


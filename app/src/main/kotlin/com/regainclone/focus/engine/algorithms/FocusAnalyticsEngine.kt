package com.regainclone.focus.engine.algorithms

import com.regainclone.focus.domain.model.DailyScreenTimePoint
import kotlin.math.ln
import kotlin.math.roundToInt

data class FocusAnalyticsReport(
    val focusScore0To100: Int,
    val productiveEmaMinutes: Double,
    val distractedEmaMinutes: Double,
    val productiveEmaSeries: List<Double>,
    val distractedEmaSeries: List<Double>,
    val deepWorkRatio: Double,
    val summaryLabel: String
)

/**
 * 7-day Exponential Moving Average (alpha = 0.3) + Weighted Daily Focus Score (0-100).
 */
class FocusAnalyticsEngine(
    private val alpha: Double = 0.3
) {
    fun computeEmaSeries(values: List<Int>): List<Double> {
        if (values.isEmpty()) return emptyList()
        val result = ArrayList<Double>(values.size)
        var ema = values[0].toDouble()
        result.add(ema)
        for (i in 1 until values.size) {
            ema = alpha * values[i].toDouble() + (1.0 - alpha) * ema
            result.add(ema)
        }
        return result
    }

    fun analyze(
        weeklyPoints: List<DailyScreenTimePoint>,
        todayFocusMinutes: Int,
        dailyFocusGoalMinutes: Int,
        distractionAttemptsInWindow: Int,
        scheduleCompletionRate: Double = 1.0
    ): FocusAnalyticsReport {
        val productiveSeries = computeEmaSeries(weeklyPoints.map { it.productiveMinutes })
        val distractedSeries = computeEmaSeries(weeklyPoints.map { it.distractedMinutes })

        val latestProdEma = productiveSeries.lastOrNull() ?: 0.0
        val latestDistEma = distractedSeries.lastOrNull() ?: 0.0

        val todayPoint = weeklyPoints.lastOrNull()
        val prodTotal = (todayPoint?.productiveMinutes ?: 0) + todayFocusMinutes
        val distTotal = todayPoint?.distractedMinutes ?: 0
        val activeTotal = (prodTotal + distTotal).coerceAtLeast(1)

        val deepWorkRatio = (prodTotal.toDouble() / activeTotal.toDouble()).coerceIn(0.0, 1.0)
        val goalProgress = (todayFocusMinutes.toDouble() / dailyFocusGoalMinutes.coerceAtLeast(1).toDouble()).coerceIn(0.0, 1.0)
        val clampedScheduleRate = scheduleCompletionRate.coerceIn(0.0, 1.0)

        // Logarithmic distraction-interruption penalty (0..32 points max)
        val interruptionPenalty = (ln(1.0 + distractionAttemptsInWindow.coerceAtLeast(0).toDouble()) * 8.5)
            .coerceIn(0.0, 32.0)

        val rawScore = (deepWorkRatio * 48.0) +
            (goalProgress * 32.0) +
            (clampedScheduleRate * 20.0) -
            interruptionPenalty

        val score = rawScore.roundToInt().coerceIn(0, 100)
        val label = when {
            score >= 82 -> "Peak Flow"
            score >= 62 -> "Steady Focus"
            score >= 40 -> "Building Momentum"
            else -> "High Distraction Risk"
        }

        return FocusAnalyticsReport(
            focusScore0To100 = score,
            productiveEmaMinutes = latestProdEma,
            distractedEmaMinutes = latestDistEma,
            productiveEmaSeries = productiveSeries,
            distractedEmaSeries = distractedSeries,
            deepWorkRatio = deepWorkRatio,
            summaryLabel = label
        )
    }
}


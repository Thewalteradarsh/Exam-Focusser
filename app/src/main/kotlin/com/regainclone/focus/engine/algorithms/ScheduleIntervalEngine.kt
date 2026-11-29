package com.regainclone.focus.engine.algorithms

import com.regainclone.focus.domain.model.DayOfWeekBit
import com.regainclone.focus.domain.model.FocusSchedule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.PriorityQueue

data class MergedScheduleInterval(
    val startEpochMin: Long,
    val endEpochMin: Long,
    val primaryScheduleId: Long,
    val title: String,
    val tag: String,
    val strictMode: Boolean,
    val silentFocus: Boolean
) {
    val durationMinutes: Int
        get() = (endEpochMin - startEpochMin).toInt().coerceAtLeast(15)
}

enum class ScheduleTransitionType { START, END }

data class ScheduleTransition(
    val triggerEpochMin: Long,
    val type: ScheduleTransitionType,
    val interval: MergedScheduleInterval
) : Comparable<ScheduleTransition> {
    override fun compareTo(other: ScheduleTransition): Int {
        val cmp = triggerEpochMin.compareTo(other.triggerEpochMin)
        return if (cmp != 0) cmp else type.compareTo(other.type)
    }
}

/**
 * Normalizes weekly recurring schedules into epoch-minute intervals, resolves overlaps
 * via an O(n log n) Sweep-Line Interval Merge, and selects only the single next transition
 * using a Min-Heap PriorityQueue.
 */
class ScheduleIntervalEngine {

    fun expandAndMergeIntervals(
        schedules: List<FocusSchedule>,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        horizonDays: Int = 8
    ): List<MergedScheduleInterval> {
        val enabled = schedules.filter { it.enabled && it.daysOfWeekMask != 0 }
        if (enabled.isEmpty()) return emptyList()

        val rawIntervals = ArrayList<MergedScheduleInterval>()
        val startDate = now.toLocalDate().minusDays(1) // catches overnight schedules started yesterday

        for (dayOffset in 0..horizonDays) {
            val date = startDate.plusDays(dayOffset.toLong())
            val bit = dayOfWeekToBit(date.dayOfWeek)
            for (s in enabled) {
                if (!s.includesDay(bit)) continue
                val startDt = date.atTime(s.startHour, s.startMinute)
                val endBaseDate = if (s.endHour * 60 + s.endMinute <= s.startHour * 60 + s.startMinute) {
                    date.plusDays(1)
                } else {
                    date
                }
                val endDt = endBaseDate.atTime(s.endHour, s.endMinute)
                val startMin = startDt.atZone(zoneId).toEpochSecond() / 60L
                val endMin = endDt.atZone(zoneId).toEpochSecond() / 60L
                if (endMin > startMin) {
                    rawIntervals.add(
                        MergedScheduleInterval(
                            startEpochMin = startMin,
                            endEpochMin = endMin,
                            primaryScheduleId = s.id,
                            title = s.title,
                            tag = s.tag,
                            strictMode = s.strictMode,
                            silentFocus = s.silentFocus
                        )
                    )
                }
            }
        }

        return mergeOverlappingIntervals(rawIntervals)
    }

    /**
     * O(n log n) Sweep-Line Interval Merge.
     */
    fun mergeOverlappingIntervals(intervals: List<MergedScheduleInterval>): List<MergedScheduleInterval> {
        if (intervals.isEmpty()) return emptyList()
        val sorted = intervals.sortedWith(compareBy<MergedScheduleInterval> { it.startEpochMin }.thenBy { it.endEpochMin })
        val merged = ArrayList<MergedScheduleInterval>(sorted.size)

        var current = sorted[0]
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.startEpochMin <= current.endEpochMin) {
                current = current.copy(
                    endEpochMin = maxOf(current.endEpochMin, next.endEpochMin),
                    title = if (current.title == next.title) current.title else "${current.title} + ${next.title}",
                    strictMode = current.strictMode || next.strictMode,
                    silentFocus = current.silentFocus || next.silentFocus
                )
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    /**
     * Builds a Min-Heap PriorityQueue of upcoming START/END transitions after [nowEpochMin]
     * and returns the single next transition.
     */
    fun findNextTransition(
        schedules: List<FocusSchedule>,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ScheduleTransition? {
        val nowEpochMin = now.atZone(zoneId).toEpochSecond() / 60L
        val merged = expandAndMergeIntervals(schedules, now, zoneId)
        if (merged.isEmpty()) return null

        val minHeap = PriorityQueue<ScheduleTransition>()
        for (interval in merged) {
            if (interval.startEpochMin > nowEpochMin) {
                minHeap.add(ScheduleTransition(interval.startEpochMin, ScheduleTransitionType.START, interval))
            }
            if (interval.endEpochMin > nowEpochMin) {
                minHeap.add(ScheduleTransition(interval.endEpochMin, ScheduleTransitionType.END, interval))
            }
        }
        return minHeap.peek()
    }

    fun findActiveIntervalNow(
        schedules: List<FocusSchedule>,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): MergedScheduleInterval? {
        val nowEpochMin = now.atZone(zoneId).toEpochSecond() / 60L
        val merged = expandAndMergeIntervals(schedules, now, zoneId, horizonDays = 2)
        return merged.firstOrNull { nowEpochMin in it.startEpochMin until it.endEpochMin }
    }

    fun epochMinutesToMillis(epochMin: Long): Long = epochMin * 60_000L

    private fun dayOfWeekToBit(day: DayOfWeek): DayOfWeekBit = when (day) {
        DayOfWeek.MONDAY -> DayOfWeekBit.MON
        DayOfWeek.TUESDAY -> DayOfWeekBit.TUE
        DayOfWeek.WEDNESDAY -> DayOfWeekBit.WED
        DayOfWeek.THURSDAY -> DayOfWeekBit.THU
        DayOfWeek.FRIDAY -> DayOfWeekBit.FRI
        DayOfWeek.SATURDAY -> DayOfWeekBit.SAT
        DayOfWeek.SUNDAY -> DayOfWeekBit.SUN
    }
}


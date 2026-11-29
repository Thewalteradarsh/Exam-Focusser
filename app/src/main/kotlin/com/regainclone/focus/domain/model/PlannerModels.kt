package com.regainclone.focus.domain.model

enum class DayOfWeekBit(val bitIndex: Int, val shortName: String) {
    MON(0, "Mon"),
    TUE(1, "Tue"),
    WED(2, "Wed"),
    THU(3, "Thu"),
    FRI(4, "Fri"),
    SAT(5, "Sat"),
    SUN(6, "Sun");

    val mask: Int get() = 1 shl bitIndex
}

data class FocusSchedule(
    val id: Long = 0L,
    val title: String,
    val daysOfWeekMask: Int,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val tag: String,
    val strictMode: Boolean,
    val silentFocus: Boolean,
    val enabled: Boolean
) {
    fun includesDay(bit: DayOfWeekBit): Boolean = (daysOfWeekMask and bit.mask) != 0

    fun formattedTimeRange(): String {
        return "%02d:%02d - %02d:%02d".format(startHour, startMinute, endHour, endMinute)
    }

    fun formattedDays(): String {
        val active = DayOfWeekBit.entries.filter { includesDay(it) }.map { it.shortName }
        return when {
            active.size == 7 -> "Every day"
            active == listOf("Mon", "Tue", "Wed", "Thu", "Fri") -> "Weekdays"
            active == listOf("Sat", "Sun") -> "Weekends"
            active.isEmpty() -> "No days"
            else -> active.joinToString(", ")
        }
    }
}

data class HeldNotification(
    val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMs: Long,
    val sessionTag: String
)


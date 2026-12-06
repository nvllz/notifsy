package com.nvllz.notifsy.data

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month

enum class RepetitionType {
    MINUTES,
    HOURLY,
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
}

enum class RepeatEndAction {
    ARCHIVE,
    DELETE,
}

data class Repetition(
    val type: RepetitionType,
    val number: Int,
    val daysOfWeek: Set<DayOfWeek> = emptySet(),
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    val daysOfMonth: Set<Int> = emptySet(),
    val months: Set<Month> = emptySet(),
    val until: LocalDateTime? = null,
    val endAction: RepeatEndAction = RepeatEndAction.ARCHIVE,
    val timesOfDay: Set<LocalTime> = emptySet(),
    val weekdaysOfMonth: Set<DayOfWeek> = emptySet(),
    val weekdayPositions: Set<Int> = setOf(1),
    val skipMode: SkipMode = SkipMode.OMIT,
    val skips: List<SkipCondition> = emptyList(),
) {
    init {
        require(number >= 1) { "Repetition number must be at least 1" }
        require(daysOfMonth.all { it == LAST_DAY_OF_MONTH || it in 1..31 }) {
            "Repeat days of month must be 1..31 or the last-day sentinel"
        }
        require(weekdayPositions.isNotEmpty()) {
            "At least one weekday position is required"
        }
        require(weekdayPositions.all { it == LAST_WEEKDAY_OF_MONTH || it in 1..4 }) {
            "Weekday positions must be 1..4 or the last-weekday sentinel"
        }
        require(skips.size <= SkipCodec.MAX_SKIPS) {
            "A repetition can hold at most ${SkipCodec.MAX_SKIPS} skip conditions"
        }
    }

    companion object {
        const val LAST_DAY_OF_MONTH = 0
        const val LAST_WEEKDAY_OF_MONTH = 0
    }
}

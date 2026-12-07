package com.nvllz.notifsy.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.YearMonth
import java.time.temporal.ChronoUnit

object RepeatSchedule {

    fun startOfWeek(date: LocalDate, weekStart: DayOfWeek): LocalDate =
        date.minusDays(((date.dayOfWeek.value - weekStart.value + 7) % 7).toLong())

    fun firstOccurrence(from: LocalDateTime, repetition: Repetition): LocalDateTime {
        if (repetition.type == RepetitionType.HOURLY ||
            repetition.type == RepetitionType.MINUTES
        ) {
            return from
        }
        val times = repetition.timesOfDay.sorted()
        if (times.isEmpty()) return firstOccurrenceWithoutTimes(from, repetition)
        val day = firstActiveDay(from.toLocalDate(), repetition)
        if (day != from.toLocalDate()) return LocalDateTime.of(day, times.first())
        times.firstOrNull { !it.isBefore(from.toLocalTime()) }?.let {
            return LocalDateTime.of(day, it)
        }
        return LocalDateTime.of(nextActiveDay(day, repetition), times.first())
    }

    private fun firstOccurrenceWithoutTimes(
        from: LocalDateTime,
        repetition: Repetition,
    ): LocalDateTime {
        val time = from.toLocalTime()
        return when (repetition.type) {
            RepetitionType.MINUTES, RepetitionType.HOURLY, RepetitionType.DAILY -> from
            RepetitionType.WEEKLY -> {
                val days = repetition.daysOfWeek
                if (days.isEmpty()) {
                    from
                } else {
                    scanDays(from.toLocalDate(), 6L) { it.dayOfWeek in days }
                        ?.let { LocalDateTime.of(it, time) }
                        ?: from
                }
            }
            RepetitionType.MONTHLY -> {
                scanDays(from.toLocalDate(), MAX_MONTH_SCAN_DAYS) {
                    matchesMonthlyPattern(it, repetition, from.dayOfMonth)
                }?.let { LocalDateTime.of(it, time) } ?: from
            }
            RepetitionType.YEARLY -> {
                scanDays(from.toLocalDate(), MAX_YEAR_SCAN_DAYS) {
                    matchesYearlyPattern(it, repetition, from.dayOfMonth, from.month)
                }?.let { LocalDateTime.of(it, time) } ?: from
            }
        }
    }

    private fun firstActiveDay(from: LocalDate, repetition: Repetition): LocalDate =
        when (repetition.type) {
            RepetitionType.MINUTES, RepetitionType.HOURLY, RepetitionType.DAILY -> from
            RepetitionType.WEEKLY -> {
                val days = repetition.daysOfWeek
                if (days.isEmpty()) {
                    from
                } else {
                    scanDays(from, 6L) { it.dayOfWeek in days } ?: from
                }
            }
            RepetitionType.MONTHLY -> {
                scanDays(from, MAX_MONTH_SCAN_DAYS) {
                    matchesMonthlyPattern(it, repetition, from.dayOfMonth)
                } ?: from
            }
            RepetitionType.YEARLY -> {
                scanDays(from, MAX_YEAR_SCAN_DAYS) {
                    matchesYearlyPattern(it, repetition, from.dayOfMonth, from.month)
                } ?: from
            }
        }

    fun nextOccurrence(from: LocalDateTime, repetition: Repetition): LocalDateTime =
        if (repetition.skips.isEmpty()) {
            baseNext(from, repetition)
        } else {
            nextSkipping(from, repetition) ?: from
        }

    fun nextOccurrenceAfter(
        from: LocalDateTime,
        repetition: Repetition,
        now: LocalDateTime,
    ): LocalDateTime? {
        val until = repetition.until
        if (until != null && from.isAfter(until)) return null
        if (from.isAfter(now)) return from
        var current = fastForwardTo(from, repetition, now)
        var next = nextOccurrence(current, repetition)
        repeat(MAX_FORWARD_STEPS) {
            if (!next.isAfter(current)) return null
            if (until != null && next.isAfter(until)) return null
            if (next.isAfter(now)) return next
            current = next
            next = nextOccurrence(current, repetition)
        }
        return null
    }

    private fun fastForwardTo(
        from: LocalDateTime,
        repetition: Repetition,
        now: LocalDateTime,
    ): LocalDateTime {
        val stepMinutes = when (repetition.type) {
            RepetitionType.MINUTES -> repetition.number.toLong()
            RepetitionType.HOURLY -> repetition.number.toLong() * 60
            RepetitionType.DAILY -> repetition.number.toLong() * 24 * 60
            else -> return from
        }
        val elapsed = ChronoUnit.MINUTES.between(from, now)
        if (elapsed <= 0) return from
        return from.plusMinutes((elapsed / stepMinutes) * stepMinutes)
    }

    private fun baseNext(from: LocalDateTime, repetition: Repetition): LocalDateTime {
        if (repetition.type == RepetitionType.MINUTES) {
            return from.plusMinutes(repetition.number.toLong())
        }
        if (repetition.type == RepetitionType.HOURLY) {
            return from.plusHours(repetition.number.toLong())
        }
        val times = repetition.timesOfDay.sorted()
        if (times.isEmpty()) {
            return LocalDateTime.of(
                nextActiveDay(from.toLocalDate(), repetition),
                from.toLocalTime(),
            )
        }
        times.firstOrNull { it.isAfter(from.toLocalTime()) }?.let {
            return LocalDateTime.of(from.toLocalDate(), it)
        }
        return LocalDateTime.of(nextActiveDay(from.toLocalDate(), repetition), times.first())
    }

    fun matchesSkip(at: LocalDateTime, condition: SkipCondition): Boolean = when (condition) {
        is SkipCondition.Weekdays -> at.dayOfWeek in condition.days
        is SkipCondition.MonthDays ->
            matchesDayOfMonth(at.toLocalDate(), condition.days) &&
                (condition.months.isEmpty() || at.month in condition.months)
        is SkipCondition.DateRange -> {
            val date = at.toLocalDate()
            !date.isBefore(condition.from) && !date.isAfter(condition.to)
        }
        is SkipCondition.Hours -> {
            val time = at.toLocalTime()
            if (condition.from < condition.to) {
                !time.isBefore(condition.from) && time.isBefore(condition.to)
            } else {
                !time.isBefore(condition.from) || time.isBefore(condition.to)
            }
        }
    }

    fun isSkipped(at: LocalDateTime, repetition: Repetition): Boolean =
        repetition.skips.any { matchesSkip(at, it) }

    fun supportsShift(type: RepetitionType, number: Int): Boolean =
        type == RepetitionType.MINUTES ||
            type == RepetitionType.HOURLY ||
            type == RepetitionType.DAILY ||
            number == 1

    fun effectiveSkipMode(repetition: Repetition): SkipMode =
        if (repetition.skipMode == SkipMode.SHIFT &&
            supportsShift(repetition.type, repetition.number)
        ) {
            SkipMode.SHIFT
        } else {
            SkipMode.OMIT
        }

    fun shiftsNext(from: LocalDateTime, repetition: Repetition): Boolean {
        if (repetition.skips.isEmpty()) return false
        if (effectiveSkipMode(repetition) != SkipMode.SHIFT) return false
        val pattern = repetition.copy(skips = emptyList())
        val candidate = baseNext(from, pattern)
        val until = repetition.until
        if (until != null && candidate.isAfter(until)) return false
        return isSkipped(candidate, repetition)
    }

    private fun nextSkipping(
        from: LocalDateTime,
        repetition: Repetition,
    ): LocalDateTime? {
        val pattern = repetition.copy(skips = emptyList())
        val until = repetition.until
        val shift = effectiveSkipMode(repetition) == SkipMode.SHIFT
        var current = from
        repeat(MAX_SKIP_STEPS) {
            val candidate = baseNext(current, pattern)
            if (!candidate.isAfter(current)) return null
            if (until != null && candidate.isAfter(until)) return candidate
            val hit = firstMatching(candidate, repetition.skips) ?: return candidate
            if (shift) return shiftOut(candidate, repetition)
            current = fastForward(candidate, hit, pattern) ?: candidate
        }
        return null
    }

    private fun firstMatching(
        at: LocalDateTime,
        skips: List<SkipCondition>,
    ): SkipCondition? = skips.firstOrNull { matchesSkip(at, it) }

    private fun fastForward(
        candidate: LocalDateTime,
        hit: SkipCondition,
        pattern: Repetition,
    ): LocalDateTime? {
        if (hit is SkipCondition.Hours) return null
        val step = when (pattern.type) {
            RepetitionType.MINUTES -> pattern.number
            RepetitionType.HOURLY -> pattern.number * 60
            else -> return null
        }.toLong()
        val nextMidnight = candidate.toLocalDate().plusDays(1).atStartOfDay()
        val gap = ChronoUnit.MINUTES.between(candidate, nextMidnight)
        val jumps = (gap + step - 1) / step
        return candidate.plusMinutes((jumps - 1) * step)
    }

    private fun shiftOut(
        start: LocalDateTime,
        repetition: Repetition,
    ): LocalDateTime? {
        var current = start
        repeat(MAX_SHIFT_STEPS) {
            val hit = firstMatching(current, repetition.skips) ?: return current
            current = when (hit) {
                is SkipCondition.Hours -> when {
                    hit.from < hit.to ->
                        LocalDateTime.of(current.toLocalDate(), hit.to)
                    current.toLocalTime() >= hit.from ->
                        LocalDateTime.of(current.toLocalDate().plusDays(1), hit.to)
                    else ->
                        LocalDateTime.of(current.toLocalDate(), hit.to)
                }
                else -> {
                    if (repetition.type == RepetitionType.MINUTES ||
                        repetition.type == RepetitionType.HOURLY
                    ) {
                        LocalDateTime.of(
                            current.toLocalDate().plusDays(1),
                            LocalTime.MIDNIGHT,
                        )
                    } else {
                        LocalDateTime.of(
                            current.toLocalDate().plusDays(1),
                            current.toLocalTime(),
                        )
                    }
                }
            }
        }
        return null
    }

    private fun nextActiveDay(date: LocalDate, repetition: Repetition): LocalDate =
        when (repetition.type) {
            RepetitionType.MINUTES, RepetitionType.HOURLY, RepetitionType.DAILY ->
                date.plusDays(repetition.number.toLong())
            RepetitionType.WEEKLY -> nextWeeklyDate(date, repetition)
            RepetitionType.MONTHLY -> nextMonthlyDate(date, repetition)
            RepetitionType.YEARLY -> nextYearlyDate(date, repetition)
        }

    fun previewOccurrences(
        from: LocalDateTime,
        repetition: Repetition,
        count: Int,
    ): List<LocalDateTime> {
        if (count <= 0) return emptyList()
        val until = repetition.until
        if (until != null && from.isAfter(until)) return emptyList()
        val result = mutableListOf(from)
        var current = from
        while (result.size < count) {
            val next = nextOccurrence(current, repetition)
            if (!next.isAfter(current)) break
            if (until != null && next.isAfter(until)) break
            result.add(next)
            current = next
        }
        return result
    }

    fun matchesDayOfMonth(date: LocalDate, days: Set<Int>): Boolean =
        (Repetition.LAST_DAY_OF_MONTH in days && date.dayOfMonth == date.lengthOfMonth()) ||
            date.dayOfMonth in days

    private fun nextWeeklyDate(date: LocalDate, repetition: Repetition): LocalDate {
        val days = repetition.daysOfWeek
        if (days.isEmpty()) return date.plusWeeks(repetition.number.toLong())

        val weekStartDate = startOfWeek(date, repetition.weekStart)
        val weekEnd = weekStartDate.plusDays(6)
        var candidate = date.plusDays(1)
        while (!candidate.isAfter(weekEnd)) {
            if (candidate.dayOfWeek in days) return candidate
            candidate = candidate.plusDays(1)
        }

        val nextWeekStart = weekStartDate.plusWeeks(repetition.number.toLong())
        val firstOffset = days.minOf {
            (it.value - repetition.weekStart.value + 7) % 7
        }
        return nextWeekStart.plusDays(firstOffset.toLong())
    }

    private fun nextMonthlyDate(date: LocalDate, repetition: Repetition): LocalDate {
        val fallbackDay = date.dayOfMonth
        val currentMonth = YearMonth.from(date)
        var day = date.dayOfMonth + 1
        while (day <= currentMonth.lengthOfMonth()) {
            if (matchesMonthlyPattern(currentMonth.atDay(day), repetition, fallbackDay)) {
                return currentMonth.atDay(day)
            }
            day += 1
        }

        var month = currentMonth
        repeat(MAX_MONTH_SEARCH) {
            month = month.plusMonths(repetition.number.toLong())
            firstMatchingDay(month, repetition, fallbackDay)?.let { return month.atDay(it) }
        }
        return date
    }

    private fun nextYearlyDate(date: LocalDate, repetition: Repetition): LocalDate {
        var candidate = date.plusDays(1)
        while (candidate.year == date.year) {
            if (matchesYearlyPattern(candidate, repetition, date.dayOfMonth, date.month)) {
                return candidate
            }
            candidate = candidate.plusDays(1)
        }

        var year = date.year
        repeat(MAX_YEAR_SEARCH) {
            year += repetition.number
            firstMatchingDate(year, repetition, date.dayOfMonth, date.month)
                ?.let { return it }
        }
        return date
    }

    private fun matchesMonthlyPattern(
        date: LocalDate,
        repetition: Repetition,
        fallbackDay: Int,
    ): Boolean {
        val weekdays = repetition.weekdaysOfMonth
        if (weekdays.isNotEmpty()) {
            if (date.dayOfWeek !in weekdays) return false
            val position = (date.dayOfMonth - 1) / 7 + 1
            return position in repetition.weekdayPositions ||
                (Repetition.LAST_WEEKDAY_OF_MONTH in repetition.weekdayPositions &&
                    date.plusWeeks(1).month != date.month)
        }
        val days = repetition.daysOfMonth.ifEmpty { setOf(fallbackDay) }
        return matchesDayOfMonth(date, days)
    }

    private fun matchesYearlyPattern(
        date: LocalDate,
        repetition: Repetition,
        fallbackDay: Int,
        fallbackMonth: Month,
    ): Boolean {
        val months = repetition.months.ifEmpty { setOf(fallbackMonth) }
        return date.month in months && matchesMonthlyPattern(date, repetition, fallbackDay)
    }

    private fun firstMatchingDay(
        month: YearMonth,
        repetition: Repetition,
        fallbackDay: Int,
    ): Int? {
        for (day in 1..month.lengthOfMonth()) {
            if (matchesMonthlyPattern(month.atDay(day), repetition, fallbackDay)) return day
        }
        return null
    }

    private fun firstMatchingDate(
        year: Int,
        repetition: Repetition,
        fallbackDay: Int,
        fallbackMonth: Month,
    ): LocalDate? {
        var candidate = LocalDate.of(year, 1, 1)
        while (candidate.year == year) {
            if (matchesYearlyPattern(candidate, repetition, fallbackDay, fallbackMonth)) {
                return candidate
            }
            candidate = candidate.plusDays(1)
        }
        return null
    }

    private fun scanDays(
        start: LocalDate,
        maxOffset: Long,
        predicate: (LocalDate) -> Boolean,
    ): LocalDate? {
        var offset = 0L
        while (offset <= maxOffset) {
            val candidate = start.plusDays(offset)
            if (predicate(candidate)) return candidate
            offset += 1
        }
        return null
    }

    private const val MAX_MONTH_SEARCH = 48
    private const val MAX_YEAR_SEARCH = 32
    private const val MAX_MONTH_SCAN_DAYS = 399L
    private const val MAX_YEAR_SCAN_DAYS = 366L * 8
    private const val MAX_SKIP_STEPS = 5000
    private const val MAX_SHIFT_STEPS = 4000
    private const val MAX_FORWARD_STEPS = 200_000
}

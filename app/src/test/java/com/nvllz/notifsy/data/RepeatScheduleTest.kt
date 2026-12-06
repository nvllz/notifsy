package com.nvllz.notifsy.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepeatScheduleTest {

    @Test
    fun weeklyFirstOccurrenceBeforeSelectedDay() {
        val from = LocalDateTime.of(2026, 11, 23, 9, 0)
        val repetition = Repetition(
            RepetitionType.WEEKLY,
            1,
            daysOfWeek = setOf(DayOfWeek.THURSDAY),
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 26, 9, 0),
            RepeatSchedule.firstOccurrence(from, repetition),
        )
    }

    @Test
    fun weeklyFirstOccurrenceOnSelectedDayIsUnchanged() {
        val from = LocalDateTime.of(2026, 11, 26, 9, 0)
        val repetition = Repetition(
            RepetitionType.WEEKLY,
            1,
            daysOfWeek = setOf(DayOfWeek.THURSDAY),
        )

        assertEquals(from, RepeatSchedule.firstOccurrence(from, repetition))
    }

    @Test
    fun weeklyFirstOccurrenceAfterLastSelectedDayMovesToNextWeek() {
        val from = LocalDateTime.of(2026, 11, 28, 9, 0)
        val repetition = Repetition(
            RepetitionType.WEEKLY,
            1,
            daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY),
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 30, 9, 0),
            RepeatSchedule.firstOccurrence(from, repetition),
        )
    }

    @Test
    fun weeklyEveryTwoWeeksWalksSelectedDaysThenSkipsAWeek() {
        val repetition = Repetition(
            RepetitionType.WEEKLY,
            2,
            daysOfWeek = setOf(DayOfWeek.THURSDAY, DayOfWeek.SATURDAY),
            weekStart = DayOfWeek.MONDAY,
        )
        val thursday = LocalDateTime.of(2026, 11, 26, 9, 0)
        val saturday = RepeatSchedule.nextOccurrence(thursday, repetition)
        val nextThursday = RepeatSchedule.nextOccurrence(saturday, repetition)

        assertEquals(LocalDateTime.of(2026, 11, 28, 9, 0), saturday)
        assertEquals(LocalDateTime.of(2026, 12, 10, 9, 0), nextThursday)
    }

    @Test
    fun weeklyCycleBoundaryFollowsSundayWeekStart() {
        val repetition = Repetition(
            RepetitionType.WEEKLY,
            1,
            daysOfWeek = setOf(DayOfWeek.SUNDAY),
            weekStart = DayOfWeek.SUNDAY,
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 29, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 11, 25, 9, 0), repetition),
        )
    }

    @Test
    fun weeklyCycleBoundaryFollowsMondayWeekStart() {
        val repetition = Repetition(
            RepetitionType.WEEKLY,
            1,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
            weekStart = DayOfWeek.MONDAY,
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 30, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 11, 25, 9, 0), repetition),
        )
    }

    @Test
    fun weeklyCycleBoundaryFollowsSaturdayWeekStart() {
        val repetition = Repetition(
            RepetitionType.WEEKLY,
            1,
            daysOfWeek = setOf(DayOfWeek.SATURDAY),
            weekStart = DayOfWeek.SATURDAY,
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 28, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 11, 25, 9, 0), repetition),
        )
    }

    @Test
    fun monthlyWalksSelectedDaysAndSkipsInvalidDays() {
        val repetition = Repetition(
            RepetitionType.MONTHLY,
            1,
            daysOfMonth = setOf(15, 31),
        )
        val fifteenth = LocalDateTime.of(2026, 1, 15, 9, 0)
        val thirtyFirst = RepeatSchedule.nextOccurrence(fifteenth, repetition)
        val februaryFifteenth = RepeatSchedule.nextOccurrence(thirtyFirst, repetition)
        val marchFifteenth = RepeatSchedule.nextOccurrence(februaryFifteenth, repetition)

        assertEquals(LocalDateTime.of(2026, 1, 31, 9, 0), thirtyFirst)
        assertEquals(LocalDateTime.of(2026, 2, 15, 9, 0), februaryFifteenth)
        assertEquals(LocalDateTime.of(2026, 3, 15, 9, 0), marchFifteenth)
    }

    @Test
    fun monthlySkipsMonthsWithoutSelectedDay() {
        val repetition = Repetition(
            RepetitionType.MONTHLY,
            1,
            daysOfMonth = setOf(31),
        )

        assertEquals(
            LocalDateTime.of(2026, 3, 31, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 1, 31, 9, 0), repetition),
        )
    }

    @Test
    fun monthlyWeekdayPositionsWalkMultipleWeeks() {
        val repetition = Repetition(
            RepetitionType.MONTHLY,
            1,
            weekdaysOfMonth = setOf(DayOfWeek.TUESDAY),
            weekdayPositions = setOf(1, 3),
        )
        val first = LocalDateTime.of(2026, 1, 6, 9, 0)
        val third = RepeatSchedule.nextOccurrence(first, repetition)
        val nextMonth = RepeatSchedule.nextOccurrence(third, repetition)

        assertEquals(LocalDateTime.of(2026, 1, 20, 9, 0), third)
        assertEquals(LocalDateTime.of(2026, 2, 3, 9, 0), nextMonth)
    }

    @Test
    fun monthlyWeekdayPositionsFirstOccurrenceSkipsEarlierPositions() {
        val repetition = Repetition(
            RepetitionType.MONTHLY,
            1,
            weekdaysOfMonth = setOf(DayOfWeek.TUESDAY),
            weekdayPositions = setOf(2, 4),
        )

        assertEquals(
            LocalDateTime.of(2026, 1, 13, 9, 0),
            RepeatSchedule.firstOccurrence(LocalDateTime.of(2026, 1, 7, 9, 0), repetition),
        )
    }

    @Test
    fun monthlyEveryTwoMonthsKeepsBothWeekdayPositionsInActiveMonth() {
        val repetition = Repetition(
            RepetitionType.MONTHLY,
            2,
            weekdaysOfMonth = setOf(DayOfWeek.TUESDAY),
            weekdayPositions = setOf(1, 3),
        )
        val first = LocalDateTime.of(2026, 1, 6, 9, 0)
        val third = RepeatSchedule.nextOccurrence(first, repetition)
        val march = RepeatSchedule.nextOccurrence(third, repetition)

        assertEquals(LocalDateTime.of(2026, 1, 20, 9, 0), third)
        assertEquals(LocalDateTime.of(2026, 3, 3, 9, 0), march)
    }

    @Test
    fun monthlyFourthAndLastWeekdayPositionDoNotDuplicate() {
        val repetition = Repetition(
            RepetitionType.MONTHLY,
            1,
            weekdaysOfMonth = setOf(DayOfWeek.MONDAY),
            weekdayPositions = setOf(4, Repetition.LAST_WEEKDAY_OF_MONTH),
        )

        assertEquals(
            listOf(
                LocalDateTime.of(2026, 2, 23, 9, 0),
                LocalDateTime.of(2026, 3, 23, 9, 0),
            ),
            RepeatSchedule.previewOccurrences(
                LocalDateTime.of(2026, 2, 23, 9, 0),
                repetition,
                2,
            ),
        )
    }

    @Test
    fun monthlyLastDaySentinelWalksMonthEnds() {
        val repetition = Repetition(
            RepetitionType.MONTHLY,
            1,
            daysOfMonth = setOf(Repetition.LAST_DAY_OF_MONTH),
        )
        val january = LocalDateTime.of(2026, 1, 31, 9, 0)
        val february = RepeatSchedule.nextOccurrence(january, repetition)
        val march = RepeatSchedule.nextOccurrence(february, repetition)

        assertEquals(LocalDateTime.of(2026, 2, 28, 9, 0), february)
        assertEquals(LocalDateTime.of(2026, 3, 31, 9, 0), march)
    }

    @Test
    fun yearlyWalksSelectedMonthsInOrder() {
        val repetition = Repetition(
            RepetitionType.YEARLY,
            1,
            months = setOf(Month.MARCH, Month.SEPTEMBER),
        )
        val march = LocalDateTime.of(2026, 3, 1, 9, 0)
        val september = RepeatSchedule.nextOccurrence(march, repetition)
        val nextMarch = RepeatSchedule.nextOccurrence(september, repetition)

        assertEquals(LocalDateTime.of(2026, 9, 1, 9, 0), september)
        assertEquals(LocalDateTime.of(2027, 3, 1, 9, 0), nextMarch)
    }

    @Test
    fun yearlyFebruaryTwentyNinthSkipsNonLeapYears() {
        val repetition = Repetition(
            RepetitionType.YEARLY,
            1,
            daysOfMonth = setOf(29),
            months = setOf(Month.FEBRUARY),
        )

        assertEquals(
            LocalDateTime.of(2028, 2, 29, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2024, 2, 29, 9, 0), repetition),
        )
    }

    @Test
    fun yearlyFebruaryTwentyNinthHandlesCenturyGap() {
        val repetition = Repetition(
            RepetitionType.YEARLY,
            1,
            daysOfMonth = setOf(29),
            months = setOf(Month.FEBRUARY),
        )

        assertEquals(
            LocalDateTime.of(2104, 2, 29, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2096, 2, 29, 9, 0), repetition),
        )
    }

    @Test
    fun untilIsInclusive() {
        val repetition = Repetition(
            RepetitionType.DAILY,
            1,
            until = LocalDateTime.of(2026, 11, 29, 9, 0),
        )

        assertEquals(
            listOf(
                LocalDateTime.of(2026, 11, 27, 9, 0),
                LocalDateTime.of(2026, 11, 28, 9, 0),
                LocalDateTime.of(2026, 11, 29, 9, 0),
            ),
            RepeatSchedule.previewOccurrences(
                LocalDateTime.of(2026, 11, 27, 9, 0),
                repetition,
                5,
            ),
        )
    }

    @Test
    fun previewStopsAtUntilAndRespectsCount() {
        val repetition = Repetition(
            RepetitionType.DAILY,
            1,
            until = LocalDateTime.of(2026, 12, 31, 9, 0),
        )

        assertEquals(
            listOf(
                LocalDateTime.of(2026, 11, 27, 9, 0),
                LocalDateTime.of(2026, 11, 28, 9, 0),
            ),
            RepeatSchedule.previewOccurrences(
                LocalDateTime.of(2026, 11, 27, 9, 0),
                repetition,
                2,
            ),
        )
    }

    @Test
    fun previewIsEmptyWhenFirstOccurrenceIsAfterUntil() {
        val repetition = Repetition(
            RepetitionType.DAILY,
            1,
            until = LocalDateTime.of(2026, 11, 20, 9, 0),
        )

        assertEquals(
            emptyList<LocalDateTime>(),
            RepeatSchedule.previewOccurrences(
                LocalDateTime.of(2026, 11, 27, 9, 0),
                repetition,
                3,
            ),
        )
    }

    @Test
    fun monthlyWithoutExplicitDaySkipsShortMonths() {
        val repetition = Repetition(RepetitionType.MONTHLY, 1)

        assertEquals(
            LocalDateTime.of(2026, 3, 31, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 1, 31, 9, 0), repetition),
        )
    }

    @Test
    fun yearlyWithoutExplicitSelectionSkipsNonLeapYears() {
        val repetition = Repetition(RepetitionType.YEARLY, 1)

        assertEquals(
            LocalDateTime.of(2028, 2, 29, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2024, 2, 29, 9, 0), repetition),
        )
    }

    @Test
    fun monthlyOnValidDayAdvancesToSameDayNextMonth() {
        val repetition = Repetition(RepetitionType.MONTHLY, 1)

        assertEquals(
            LocalDateTime.of(2026, 2, 15, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 1, 15, 9, 0), repetition),
        )
    }

    @Test
    fun dailyOmitsSkippedWeekend() {
        val repetition = Repetition(
            RepetitionType.DAILY,
            1,
            skips = listOf(
                SkipCondition.Weekdays(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
            ),
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 30, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 11, 27, 9, 0), repetition),
        )
    }

    @Test
    fun dailyShiftsSkippedWeekendToNextAllowedDay() {
        val repetition = Repetition(
            RepetitionType.DAILY,
            1,
            skipMode = SkipMode.SHIFT,
            skips = listOf(
                SkipCondition.Weekdays(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
            ),
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 30, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 11, 27, 9, 0), repetition),
        )
    }

    @Test
    fun weeklyOmitsSkippedSelectedDay() {
        val repetition = Repetition(
            RepetitionType.WEEKLY,
            1,
            daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
            skips = listOf(SkipCondition.Weekdays(setOf(DayOfWeek.WEDNESDAY))),
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 30, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 11, 23, 9, 0), repetition),
        )
    }

    @Test
    fun hourlyOmitsCrossMidnightHours() {
        val repetition = Repetition(
            RepetitionType.HOURLY,
            1,
            skips = listOf(
                SkipCondition.Hours(LocalTime.of(22, 0), LocalTime.of(7, 0)),
            ),
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 28, 7, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 11, 27, 21, 0), repetition),
        )
    }

    @Test
    fun dailyShiftsOutOfSameDayHours() {
        val repetition = Repetition(
            RepetitionType.DAILY,
            1,
            skipMode = SkipMode.SHIFT,
            skips = listOf(
                SkipCondition.Hours(LocalTime.of(9, 0), LocalTime.of(12, 0)),
            ),
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 28, 12, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 11, 27, 10, 0), repetition),
        )
    }

    @Test
    fun dateRangeSkipsWholeDaysInclusive() {
        val repetition = Repetition(
            RepetitionType.DAILY,
            1,
            skips = listOf(
                SkipCondition.DateRange(
                    LocalDate.of(2026, 12, 20),
                    LocalDate.of(2026, 12, 27),
                ),
            ),
        )

        assertEquals(
            LocalDateTime.of(2026, 12, 28, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 12, 19, 9, 0), repetition),
        )
    }

    @Test
    fun monthDaysRespectMonthFilter() {
        val repetition = Repetition(
            RepetitionType.DAILY,
            1,
            skips = listOf(
                SkipCondition.MonthDays(
                    days = setOf(25),
                    months = setOf(Month.DECEMBER),
                ),
            ),
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 25, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 11, 24, 9, 0), repetition),
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 26, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 12, 24, 9, 0), repetition),
        )
    }

    @Test
    fun skippedOccurrenceAfterUntilStopsPreview() {
        val repetition = Repetition(
            RepetitionType.DAILY,
            1,
            until = LocalDateTime.of(2026, 11, 29, 9, 0),
            skips = listOf(
                SkipCondition.Weekdays(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
            ),
        )

        assertEquals(
            LocalDateTime.of(2026, 11, 30, 9, 0),
            RepeatSchedule.nextOccurrence(LocalDateTime.of(2026, 11, 27, 9, 0), repetition),
        )
        assertEquals(
            listOf(LocalDateTime.of(2026, 11, 27, 9, 0)),
            RepeatSchedule.previewOccurrences(
                LocalDateTime.of(2026, 11, 27, 9, 0),
                repetition,
                5,
            ),
        )
    }

    @Test
    fun shiftIsOnlyAvailableForSupportedIntervals() {
        assertTrue(RepeatSchedule.supportsShift(RepetitionType.DAILY, 5))
        assertTrue(RepeatSchedule.supportsShift(RepetitionType.WEEKLY, 1))
        assertFalse(RepeatSchedule.supportsShift(RepetitionType.WEEKLY, 2))

        val shifted = Repetition(
            RepetitionType.WEEKLY,
            2,
            skipMode = SkipMode.SHIFT,
        )

        assertEquals(SkipMode.OMIT, RepeatSchedule.effectiveSkipMode(shifted))
    }

    @Test
    fun shiftsNextFlagsOnlyShiftedOccurrences() {
        val shifted = Repetition(
            RepetitionType.DAILY,
            1,
            skipMode = SkipMode.SHIFT,
            skips = listOf(
                SkipCondition.Weekdays(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
            ),
        )
        val friday = LocalDateTime.of(2026, 11, 27, 9, 0)
        val monday = LocalDateTime.of(2026, 11, 30, 9, 0)

        assertTrue(RepeatSchedule.shiftsNext(friday, shifted))
        assertFalse(RepeatSchedule.shiftsNext(monday, shifted))
        assertFalse(RepeatSchedule.shiftsNext(friday, shifted.copy(skipMode = SkipMode.OMIT)))
        assertFalse(RepeatSchedule.shiftsNext(friday, Repetition(RepetitionType.DAILY, 1)))
    }

    @Test
    fun skipCodecRoundTripsAndNormalizes() {
        val skips = listOf(
            SkipCondition.Hours(LocalTime.of(22, 0), LocalTime.of(7, 0)),
            SkipCondition.DateRange(LocalDate.of(2026, 12, 20), LocalDate.of(2027, 1, 3)),
            SkipCondition.Weekdays(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
            SkipCondition.MonthDays(setOf(1, 15), setOf(Month.DECEMBER)),
        )

        assertEquals(
            listOf(
                SkipCondition.Weekdays(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
                SkipCondition.MonthDays(setOf(1, 15), setOf(Month.DECEMBER)),
                SkipCondition.DateRange(LocalDate.of(2026, 12, 20), LocalDate.of(2027, 1, 3)),
                SkipCondition.Hours(LocalTime.of(22, 0), LocalTime.of(7, 0)),
            ),
            SkipCodec.decode(SkipCodec.encode(skips)),
        )
    }

    @Test
    fun skipCodecIgnoresMalformedTokens() {
        assertEquals(
            listOf(
                SkipCondition.Weekdays(setOf(DayOfWeek.SATURDAY)),
                SkipCondition.Hours(LocalTime.of(22, 0), LocalTime.of(7, 0)),
            ),
            SkipCodec.decode("bad;W:SATURDAY;H:22:00-07:00"),
        )
    }

    @Test
    fun skipCodecKeepsAtMostEightConditions() {
        val skips = (1..10).map {
            SkipCondition.DateRange(
                LocalDate.of(2026, 1, it),
                LocalDate.of(2026, 1, it),
            )
        }

        assertEquals(
            SkipCodec.MAX_SKIPS,
            SkipCodec.decode(SkipCodec.encode(skips)).size,
        )
    }
}

package com.nvllz.notifsy.notifications

import com.nvllz.notifsy.data.RepeatSchedule
import com.nvllz.notifsy.data.Repetition
import com.nvllz.notifsy.data.RepetitionType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderSchedulerTest {

    private val warsaw = ZoneId.of("Europe/Warsaw")

    @Test
    fun dailyRepeatKeepsWallClockAcrossSpringForward() {
        val from = LocalDateTime.of(2026, 3, 28, 14, 33)

        assertEquals(
            LocalDateTime.of(2026, 3, 29, 14, 33),
            RepeatSchedule.nextOccurrence(from, Repetition(RepetitionType.DAILY, 1)),
        )
    }

    @Test
    fun dailyRepeatKeepsWallClockAcrossFallBack() {
        val from = LocalDateTime.of(2026, 10, 24, 14, 33)

        assertEquals(
            LocalDateTime.of(2026, 10, 25, 14, 33),
            RepeatSchedule.nextOccurrence(from, Repetition(RepetitionType.DAILY, 1)),
        )
    }

    @Test
    fun weeklyRepeatKeepsWallClockAcrossSpringForward() {
        val from = LocalDateTime.of(2026, 3, 22, 14, 33)

        assertEquals(
            LocalDateTime.of(2026, 3, 29, 14, 33),
            RepeatSchedule.nextOccurrence(from, Repetition(RepetitionType.WEEKLY, 1)),
        )
    }

    @Test
    fun weeklyRepeatOnSelectedDayKeepsWallClockAcrossSpringForward() {
        val from = LocalDateTime.of(2026, 3, 25, 14, 33)
        val repetition = Repetition(RepetitionType.WEEKLY, 1, setOf(DayOfWeek.SUNDAY))

        assertEquals(
            LocalDateTime.of(2026, 3, 29, 14, 33),
            RepeatSchedule.nextOccurrence(from, repetition),
        )
    }

    @Test
    fun triggerUsesTargetDateOffsetBeforeSpringForward() {
        val at = LocalDateTime.of(2026, 3, 28, 14, 33)

        assertEquals(
            Instant.parse("2026-03-28T13:33:00Z").toEpochMilli(),
            ReminderScheduler.triggerMillis(at, warsaw),
        )
    }

    @Test
    fun triggerUsesTargetDateOffsetAfterSpringForward() {
        val at = LocalDateTime.of(2026, 3, 29, 14, 33)

        assertEquals(
            Instant.parse("2026-03-29T12:33:00Z").toEpochMilli(),
            ReminderScheduler.triggerMillis(at, warsaw),
        )
    }

    @Test
    fun triggerUsesTargetDateOffsetAfterFallBack() {
        val at = LocalDateTime.of(2026, 10, 25, 14, 33)

        assertEquals(
            Instant.parse("2026-10-25T13:33:00Z").toEpochMilli(),
            ReminderScheduler.triggerMillis(at, warsaw),
        )
    }
}

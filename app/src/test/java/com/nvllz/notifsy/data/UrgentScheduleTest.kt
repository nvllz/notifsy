package com.nvllz.notifsy.data

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrgentScheduleTest {

    @Test
    fun armSchedulesFirstRealertWithoutCountingIt() {
        val now = LocalDateTime.of(2026, 12, 16, 9, 0)
        val urgency = Urgency(intervalMinutes = 15, maxRealerts = 3)

        val cycle = UrgentSchedule.arm(now, urgency)

        assertEquals(0, cycle.alerts)
        assertEquals(now.plusMinutes(15), cycle.nextAt)
    }

    @Test
    fun realertStopsAtMaxRealerts() {
        val now = LocalDateTime.of(2026, 12, 16, 9, 30)
        val urgency = Urgency(intervalMinutes = 15, maxRealerts = 3)

        val cycle = UrgentSchedule.realert(now, 2, urgency)

        assertEquals(3, cycle.alerts)
        assertNull(cycle.nextAt)
        assertFalse(UrgentSchedule.canAlertAgain(cycle.alerts, urgency.maxRealerts))
    }

    @Test
    fun realertContinuesBelowMaxRealerts() {
        val now = LocalDateTime.of(2026, 12, 16, 10, 0)
        val urgency = Urgency(intervalMinutes = 30, maxRealerts = 3)

        val cycle = UrgentSchedule.realert(now, 1, urgency)

        assertEquals(2, cycle.alerts)
        assertEquals(now.plusMinutes(30), cycle.nextAt)
        assertTrue(UrgentSchedule.canAlertAgain(cycle.alerts, urgency.maxRealerts))
    }

    @Test
    fun dueIsInclusive() {
        val nextAt = LocalDateTime.of(2026, 12, 16, 9, 5)

        assertFalse(UrgentSchedule.isDue(nextAt, nextAt.minusSeconds(1)))
        assertTrue(UrgentSchedule.isDue(nextAt, nextAt))
        assertTrue(UrgentSchedule.isDue(nextAt, nextAt.plusMinutes(1)))
        assertFalse(UrgentSchedule.isDue(null, nextAt))
    }

    @Test
    fun defaultsMatchContract() {
        val urgency = Urgency()

        assertEquals(5, urgency.intervalMinutes)
        assertEquals(3, urgency.maxRealerts)
        assertEquals(ScheduledAlert.SILENT, urgency.soundMode)
    }
}

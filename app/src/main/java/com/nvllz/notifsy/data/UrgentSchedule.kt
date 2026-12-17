package com.nvllz.notifsy.data

import java.time.LocalDateTime

data class UrgentCycle(
    val alerts: Int,
    val nextAt: LocalDateTime?,
)

object UrgentSchedule {
    fun arm(now: LocalDateTime, urgency: Urgency): UrgentCycle =
        cycleAfter(now, 0, urgency)

    fun realert(now: LocalDateTime, alerts: Int, urgency: Urgency): UrgentCycle =
        cycleAfter(now, alerts + 1, urgency)

    fun canAlertAgain(alerts: Int, maxRealerts: Int): Boolean =
        alerts < maxRealerts

    fun isDue(nextAt: LocalDateTime?, now: LocalDateTime): Boolean =
        nextAt != null && !nextAt.isAfter(now)

    private fun cycleAfter(now: LocalDateTime, alerts: Int, urgency: Urgency): UrgentCycle =
        UrgentCycle(
            alerts = alerts,
            nextAt = if (canAlertAgain(alerts, urgency.maxRealerts)) {
                now.plusMinutes(urgency.intervalMinutes.toLong())
            } else {
                null
            },
        )
}

package com.nvllz.notifsy.data

import java.time.LocalDateTime

data class Reminder(
    val id: String,
    val title: String,
    val body: String,
    val colorArgb: Int,
    val icon: String,
    val dateTime: LocalDateTime?,
    val repetition: Repetition?,
    val alertStyle: ScheduledAlert,
    val dismissible: Boolean,
    val temporary: Boolean,
    val hidden: Boolean,
    val archived: Boolean,
    val archivedAt: LocalDateTime?,
    val snoozedUntil: LocalDateTime?,
    val snoozeMinutes: Int?,
    val lastFiredAt: LocalDateTime?,
    val urgency: Urgency? = null,
    val urgentAlerts: Int = 0,
    val urgentNextAt: LocalDateTime? = null,
    val urgentMuted: Boolean = false,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    val isImmediate: Boolean get() = dateTime == null
    val isScheduled: Boolean get() = dateTime != null
    val isRepeating: Boolean get() = repetition != null
    val dueAt: LocalDateTime? get() = snoozedUntil ?: dateTime

    fun isDue(now: LocalDateTime): Boolean = when {
        snoozedUntil != null -> !snoozedUntil.isAfter(now)
        dateTime != null -> !dateTime.isAfter(now)
        else -> true
    }

    fun hasFutureSnooze(now: LocalDateTime): Boolean =
        snoozedUntil != null && snoozedUntil.isAfter(now)
}

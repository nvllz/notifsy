package com.nvllz.notifsy.ui.edit

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import com.nvllz.notifsy.data.Reminder
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.data.RepeatEndAction
import com.nvllz.notifsy.data.Repetition
import com.nvllz.notifsy.data.RepetitionType
import com.nvllz.notifsy.data.ScheduledAlert
import com.nvllz.notifsy.data.SkipCodec
import com.nvllz.notifsy.data.SkipMode
import com.nvllz.notifsy.data.Urgency
import com.nvllz.notifsy.ui.theme.ReminderPalette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month

data class ReminderDraft(
    val title: String = "",
    val body: String = "",
    val color: Int = ReminderPalette.first(),
    val icon: String = ReminderIcons.DEFAULT,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val repetition: Repetition? = null,
    val alertStyle: ScheduledAlert = ScheduledAlert.RING_VIBRATE,
    val dismissible: Boolean = false,
    val temporary: Boolean = false,
    val snoozeMinutes: Int? = null,
    val urgency: Urgency? = null,
) {
    val dateTime: LocalDateTime?
        get() = date?.let { day -> time?.let { clock -> LocalDateTime.of(day, clock) } }

    val isScheduled: Boolean get() = date != null

    val hasCompleteSchedule: Boolean get() = (date == null) == (time == null)

    val hasValidRepeatEnd: Boolean
        get() {
            val until = repetition?.until ?: return true
            val start = dateTime ?: return true
            return !start.isAfter(until)
        }

    companion object {
        fun defaultSchedule(now: LocalDateTime): LocalDateTime =
            now.withSecond(0).withNano(0)

        fun from(reminder: Reminder): ReminderDraft = ReminderDraft(
            title = reminder.title,
            body = reminder.body,
            color = reminder.colorArgb,
            icon = reminder.icon,
            date = reminder.dateTime?.toLocalDate(),
            time = reminder.dateTime?.toLocalTime(),
            repetition = reminder.repetition,
            alertStyle = reminder.alertStyle,
            dismissible = reminder.dismissible,
            temporary = reminder.temporary,
            snoozeMinutes = reminder.snoozeMinutes,
            urgency = reminder.urgency,
        )
    }
}

val UrgencySaver: Saver<Urgency, Any> = listSaver<Urgency, Any>(
    save = { urgency ->
        listOf(urgency.intervalMinutes, urgency.maxRealerts, urgency.soundMode.name)
    },
    restore = { values ->
        Urgency(
            intervalMinutes = values[0] as Int,
            maxRealerts = values[1] as Int,
            soundMode = ScheduledAlert.valueOf(values[2] as String),
        )
    },
)

val ReminderDraftSaver: Saver<ReminderDraft, Any> = listSaver<ReminderDraft, Any>(
    save = { draft ->
        listOf(
            draft.title,
            draft.body,
            draft.color,
            draft.date?.toString().orEmpty(),
            draft.time?.toString().orEmpty(),
            draft.repetition?.type?.name.orEmpty(),
            draft.repetition?.number ?: 0,
            draft.alertStyle.name,
            draft.dismissible,
            draft.temporary,
            draft.snoozeMinutes ?: 0,
            draft.icon,
            draft.repetition?.daysOfWeek?.sortedBy { it.value }
                ?.joinToString(",") { it.value.toString() }.orEmpty(),
            draft.repetition?.weekStart?.name.orEmpty(),
            draft.repetition?.daysOfMonth?.sorted()?.joinToString(",").orEmpty(),
            draft.repetition?.months?.sortedBy { it.value }
                ?.joinToString(",") { it.name }.orEmpty(),
            draft.repetition?.until?.toString().orEmpty(),
            draft.repetition?.endAction?.name.orEmpty(),
            draft.repetition?.timesOfDay?.sorted()
                ?.joinToString(",") { it.toString() }.orEmpty(),
            draft.repetition?.weekdaysOfMonth?.sortedBy { it.value }
                ?.joinToString(",") { it.name }.orEmpty(),
            draft.repetition?.weekdayPositions?.sortedWith(
                compareBy({ if (it == Repetition.LAST_WEEKDAY_OF_MONTH) 1 else 0 }, { it }),
            )?.joinToString(",").orEmpty(),
            draft.repetition?.skipMode?.name.orEmpty(),
            SkipCodec.encode(draft.repetition?.skips.orEmpty()),
            draft.urgency?.intervalMinutes ?: 0,
            draft.urgency?.maxRealerts ?: 0,
            draft.urgency?.soundMode?.name.orEmpty(),
        )
    },
    restore = { values ->
        val repeatType = values[5] as String
        val repeatNumber = values[6] as Int
        val repeatDays = (values.getOrNull(12) as? String).orEmpty()
        val repeatWeekStart = values.getOrNull(13) as? String
        val repeatDaysOfMonth = (values.getOrNull(14) as? String).orEmpty()
        val repeatMonths = (values.getOrNull(15) as? String).orEmpty()
        val repeatUntil = values.getOrNull(16) as? String
        val repeatEndAction = values.getOrNull(17) as? String
        val repeatTimes = (values.getOrNull(18) as? String).orEmpty()
        val repeatWeekdays = (values.getOrNull(19) as? String).orEmpty()
        val repeatWeekdayPositions = (values.getOrNull(20) as? String).orEmpty()
        val repeatSkipMode = values.getOrNull(21) as? String
        val repeatSkips = values.getOrNull(22) as? String
        val urgentInterval = (values.getOrNull(23) as? Int)
            ?.takeIf { it in Urgency.MIN_INTERVAL_MINUTES..Urgency.MAX_INTERVAL_MINUTES }
        val urgentMaxAlerts = (values.getOrNull(24) as? Int)
            ?.takeIf { it in Urgency.MIN_MAX_REALERTS..Urgency.MAX_MAX_REALERTS }
            ?: Urgency.DEFAULT_MAX_REALERTS
        val urgentSound = (values.getOrNull(25) as? String)
            ?.let { runCatching { ScheduledAlert.valueOf(it) }.getOrNull() }
            ?: ScheduledAlert.SILENT
        ReminderDraft(
            title = values[0] as String,
            body = values[1] as String,
            color = values[2] as Int,
            date = (values[3] as String).takeIf(String::isNotEmpty)?.let(LocalDate::parse),
            time = (values[4] as String).takeIf(String::isNotEmpty)?.let(LocalTime::parse),
            repetition = if (repeatType.isNotEmpty() && repeatNumber >= 1) {
                Repetition(
                    type = RepetitionType.valueOf(repeatType),
                    number = repeatNumber,
                    daysOfWeek = repeatDays.split(',')
                        .mapNotNull { runCatching { DayOfWeek.of(it.trim().toInt()) }.getOrNull() }
                        .toSet(),
                    weekStart = repeatWeekStart
                        ?.let { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }
                        ?: DayOfWeek.MONDAY,
                    daysOfMonth = repeatDaysOfMonth.split(',')
                        .mapNotNull { it.trim().toIntOrNull() }
                        .filter { it == Repetition.LAST_DAY_OF_MONTH || it in 1..31 }
                        .toSet(),
                    months = repeatMonths.split(',')
                        .mapNotNull { runCatching { Month.valueOf(it.trim()) }.getOrNull() }
                        .toSet(),
                    until = parseRepeatUntil(repeatUntil.orEmpty()),
                    endAction = repeatEndAction
                        ?.let { runCatching { RepeatEndAction.valueOf(it) }.getOrNull() }
                        ?: RepeatEndAction.ARCHIVE,
                    timesOfDay = repeatTimes.split(',')
                        .mapNotNull { runCatching { LocalTime.parse(it.trim()) }.getOrNull() }
                        .toSet(),
                    weekdaysOfMonth = repeatWeekdays.split(',')
                        .mapNotNull { runCatching { DayOfWeek.valueOf(it.trim()) }.getOrNull() }
                        .toSet(),
                    weekdayPositions = repeatWeekdayPositions.split(',')
                        .mapNotNull { it.trim().toIntOrNull() }
                        .filter { it == Repetition.LAST_WEEKDAY_OF_MONTH || it in 1..4 }
                        .toSet()
                        .ifEmpty { setOf(1) },
                    skipMode = repeatSkipMode
                        ?.let { runCatching { SkipMode.valueOf(it) }.getOrNull() }
                        ?: SkipMode.OMIT,
                    skips = SkipCodec.decode(repeatSkips),
                )
            } else {
                null
            },
            alertStyle = ScheduledAlert.valueOf(values[7] as String),
            dismissible = values[8] as Boolean,
            temporary = values[9] as Boolean,
            snoozeMinutes = (values.getOrNull(10) as? Int)?.takeIf { it > 0 },
            icon = values.getOrNull(11) as? String ?: ReminderIcons.DEFAULT,
            urgency = urgentInterval?.let { interval ->
                Urgency(
                    intervalMinutes = interval,
                    maxRealerts = urgentMaxAlerts,
                    soundMode = urgentSound,
                )
            },
        )
    },
)

private fun parseRepeatUntil(value: String): LocalDateTime? =
    value.takeIf(String::isNotEmpty)?.let {
        runCatching { LocalDateTime.parse(it) }.getOrNull()
            ?: runCatching { LocalDate.parse(it).atTime(LocalTime.MAX) }.getOrNull()
    }

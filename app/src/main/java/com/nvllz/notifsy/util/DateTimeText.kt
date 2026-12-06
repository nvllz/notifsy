package com.nvllz.notifsy.util

import android.content.Context
import android.icu.text.ListFormatter
import android.icu.text.PluralRules
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.RepeatSchedule
import com.nvllz.notifsy.data.Repetition
import com.nvllz.notifsy.data.RepetitionType
import com.nvllz.notifsy.data.SkipCondition
import com.nvllz.notifsy.data.SkipMode
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

object DateTimeText {

    private val timeFormatters = ConcurrentHashMap<String, DateTimeFormatter>()
    private val dateFormatters: ThreadLocal<HashMap<String, SimpleDateFormat>> =
        ThreadLocal.withInitial { HashMap() }

    fun time(context: Context, time: LocalTime, showSeconds: Boolean = true): String {
        val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
        val withSeconds = showSeconds && time.second != 0
        val pattern = when {
            is24Hour && withSeconds -> "HH:mm:ss"
            is24Hour -> "HH:mm"
            withSeconds -> "h:mm:ss a"
            else -> "h:mm a"
        }
        val locale = Locale.getDefault()
        val formatter = timeFormatters.getOrPut("$pattern|${locale.toLanguageTag()}") {
            DateTimeFormatter.ofPattern(pattern, locale)
        }
        return formatter.format(time)
    }

    fun date(value: LocalDate, pattern: String): String {
        val locale = Locale.getDefault()
        val key = "$pattern|${locale.toLanguageTag()}"
        val formatter = dateFormatters.get().getOrPut(key) {
            SimpleDateFormat(pattern, locale).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        }
        return formatter.format(Date.from(value.atStartOfDay(ZoneOffset.UTC).toInstant()))
    }

    fun dayDate(context: Context, value: LocalDate, pattern: String): String =
        context.getString(
            R.string.weekday_date,
            value.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
            date(value, pattern),
        )

    fun ordinal(context: Context, value: Int): String {
        val category = PluralRules.forLocale(
            Locale.getDefault(),
            PluralRules.PluralType.ORDINAL,
        ).select(value.toDouble())
        val suffix = when (category) {
            PluralRules.KEYWORD_ZERO -> R.string.repeat_ordinal_zero
            PluralRules.KEYWORD_ONE -> R.string.repeat_ordinal_one
            PluralRules.KEYWORD_TWO -> R.string.repeat_ordinal_two
            PluralRules.KEYWORD_FEW -> R.string.repeat_ordinal_few
            PluralRules.KEYWORD_MANY -> R.string.repeat_ordinal_many
            else -> R.string.repeat_ordinal_other
        }
        return context.getString(R.string.repeat_ordinal, value, context.getString(suffix))
    }

    fun dateSummary(
        context: Context,
        value: LocalDate,
        today: LocalDate,
        pattern: String,
    ): String = when (value) {
        today.minusDays(1) -> context.getString(R.string.day_yesterday)
        today -> context.getString(R.string.day_today)
        today.plusDays(1) -> context.getString(R.string.day_tomorrow)
        else -> date(value, pattern)
    }

    fun repetition(
        context: Context,
        repetition: Repetition,
        anchor: LocalDateTime? = null,
        compact: Boolean = false,
        datePattern: String? = null,
    ): String {
        val number = repetition.number
        val plural = when (repetition.type) {
            RepetitionType.MINUTES -> R.plurals.repeat_minutes
            RepetitionType.HOURLY -> R.plurals.repeat_hours
            RepetitionType.DAILY -> R.plurals.repeat_days
            RepetitionType.WEEKLY -> R.plurals.repeat_weeks
            RepetitionType.MONTHLY -> R.plurals.repeat_months
            RepetitionType.YEARLY -> R.plurals.repeat_years
        }
        val base = context.resources.getQuantityString(plural, number, number)
        if (compact) return compactRepetition(context, repetition, base)
        val summary = when (repetition.type) {
            RepetitionType.WEEKLY -> {
                val days = repetition.daysOfWeek
                if (days.isEmpty()) {
                    base
                } else {
                    val weekStart = repetition.weekStart.value
                    val labels = days.sortedBy { (it.value - weekStart + 7) % 7 }
                        .map { it.getDisplayName(TextStyle.FULL, Locale.getDefault()) }
                    context.getString(R.string.repeat_on_days, base, listText(labels))
                }
            }
            RepetitionType.MONTHLY -> {
                val weekdays = repetition.weekdaysOfMonth
                if (weekdays.isNotEmpty()) {
                    context.getString(
                        R.string.repeat_on_weekday,
                        base,
                        weekdayPhrase(context, weekdays, repetition.weekdayPositions),
                    )
                } else {
                    val days = repetition.daysOfMonth.ifEmpty {
                        setOfNotNull(anchor?.dayOfMonth)
                    }
                    if (days.isEmpty()) base else dayPhrase(context, base, days)
                }
            }
            RepetitionType.YEARLY -> {
                val months = repetition.months.ifEmpty {
                    setOfNotNull(anchor?.month)
                }
                val weekdays = repetition.weekdaysOfMonth
                if (weekdays.isNotEmpty()) {
                    val phrase = weekdayPhrase(context, weekdays, repetition.weekdayPositions)
                    if (months.isEmpty()) {
                        context.getString(R.string.repeat_on_weekday, base, phrase)
                    } else {
                        val monthsText = listText(monthLabels(months))
                        val prefix = if (number == 1) {
                            context.getString(R.string.repeat_every_months, monthsText)
                        } else {
                            context.getString(R.string.phrase_in, base, monthsText)
                        }
                        context.getString(R.string.repeat_on_weekday, prefix, phrase)
                    }
                } else {
                    val days = repetition.daysOfMonth.ifEmpty {
                        setOfNotNull(anchor?.dayOfMonth)
                    }
                    when {
                        months.isEmpty() && days.isEmpty() -> base
                        months.isEmpty() -> dayPhrase(context, base, days)
                        else -> {
                            val monthsText = listText(monthLabels(months))
                            val prefix = if (number == 1) {
                                context.getString(R.string.repeat_every_months, monthsText)
                            } else {
                                context.getString(R.string.phrase_in, base, monthsText)
                            }
                            when {
                                days.isEmpty() -> prefix
                                days.size == 1 && Repetition.LAST_DAY_OF_MONTH in days ->
                                    context.getString(R.string.repeat_on_last_day, prefix)
                                days.size == 1 -> context.getString(
                                    R.string.repeat_on_day,
                                    prefix,
                                    dayLabels(context, days).first(),
                                )
                                else -> context.getString(
                                    R.string.repeat_on_month_days,
                                    prefix,
                                    listText(dayLabels(context, days)),
                                )
                            }
                        }
                    }
                }
            }
            RepetitionType.MINUTES, RepetitionType.HOURLY, RepetitionType.DAILY -> base
        }
        val times = repetition.timesOfDay.sorted()
        val fullSummary = if (repetition.type == RepetitionType.HOURLY ||
            repetition.type == RepetitionType.MINUTES ||
            times.isEmpty()
        ) {
            summary
        } else {
            withTimes(context, summary, times)
        }
        if (repetition.skips.isEmpty()) return fullSummary
        val labels = repetition.skips.map {
            skipLabel(
                context,
                it,
                repetition.weekStart,
                datePattern ?: DEFAULT_DATE_PATTERN,
            )
        }
        val template = if (RepeatSchedule.effectiveSkipMode(repetition) == SkipMode.SHIFT) {
            R.string.skip_summary_avoiding
        } else {
            R.string.skip_summary_skipping
        }
        return context.getString(template, fullSummary, listText(labels))
    }

    fun skipLabel(
        context: Context,
        condition: SkipCondition,
        weekStart: DayOfWeek,
        datePattern: String,
    ): String = when (condition) {
        is SkipCondition.Weekdays -> {
            val labels = condition.days
                .sortedBy { (it.value - weekStart.value + 7) % 7 }
                .map { it.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault()) }
            listText(labels)
        }
        is SkipCondition.MonthDays -> {
            val labels = condition.days
                .sortedWith(
                    compareBy({ if (it == Repetition.LAST_DAY_OF_MONTH) 1 else 0 }, { it }),
                )
                .map {
                    if (it == Repetition.LAST_DAY_OF_MONTH) {
                        context.getString(R.string.last_day)
                    } else {
                        ordinal(context, it)
                    }
                }
            val daysText = context.resources.getQuantityString(
                R.plurals.skip_pill_days,
                condition.days.size,
                listText(labels),
            )
            if (condition.months.isEmpty()) {
                daysText
            } else {
                context.getString(
                    R.string.phrase_in,
                    daysText,
                    listText(
                        condition.months.sortedBy { it.value }.map {
                            it.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault())
                        },
                    ),
                )
            }
        }
        is SkipCondition.DateRange -> if (condition.from == condition.to) {
            date(condition.from, datePattern)
        } else {
            context.getString(
                R.string.skip_range,
                date(condition.from, datePattern),
                date(condition.to, datePattern),
            )
        }
        is SkipCondition.Hours -> context.getString(
            R.string.skip_range,
            time(context, condition.from),
            time(context, condition.to),
        )
    }

    private fun compactRepetition(
        context: Context,
        repetition: Repetition,
        base: String,
    ): String = when (repetition.type) {
        RepetitionType.WEEKLY ->
            if (repetition.daysOfWeek.isEmpty()) {
                base
            } else {
                context.getString(R.string.repeat_on_selected_days, base)
            }
        RepetitionType.MONTHLY ->
            if (repetition.weekdaysOfMonth.isNotEmpty()) {
                context.getString(R.string.repeat_on_weekday_compact, base)
            } else if (repetition.daysOfMonth.isEmpty()) {
                base
            } else {
                context.getString(R.string.repeat_on_selected_days, base)
            }
        RepetitionType.YEARLY -> {
            val hasMonths = repetition.months.isNotEmpty()
            val hasDays = repetition.daysOfMonth.isNotEmpty()
            when {
                repetition.weekdaysOfMonth.isNotEmpty() ->
                    context.getString(R.string.repeat_on_weekday_compact, base)
                !hasMonths && !hasDays -> base
                !hasMonths -> context.getString(R.string.repeat_on_selected_days, base)
                !hasDays -> context.getString(R.string.repeat_in_selected_months, base)
                else -> context.getString(R.string.repeat_on_selected_dates, base)
            }
        }
        RepetitionType.MINUTES, RepetitionType.HOURLY, RepetitionType.DAILY -> base
    }

    private fun dayPhrase(context: Context, base: String, days: Set<Int>): String = when {
        days.size == 1 && Repetition.LAST_DAY_OF_MONTH in days ->
            context.getString(R.string.repeat_on_last_day, base)
        days.size == 1 ->
            context.getString(R.string.repeat_on_day, base, dayLabels(context, days).first())
        else ->
            context.getString(R.string.repeat_on_month_days, base, listText(dayLabels(context, days)))
    }

    private fun dayLabels(context: Context, days: Set<Int>): List<String> =
        days.sortedWith(compareBy({ if (it == Repetition.LAST_DAY_OF_MONTH) 1 else 0 }, { it }))
            .map { day ->
                if (day == Repetition.LAST_DAY_OF_MONTH) {
                    context.getString(R.string.repeat_last_day_value)
                } else {
                    ordinal(context, day)
                }
            }

    private fun monthLabels(months: Set<Month>): List<String> =
        months.sortedBy { it.value }
            .map { it.getDisplayName(TextStyle.FULL, Locale.getDefault()) }

    private fun weekdayPhrase(
        context: Context,
        weekdays: Set<DayOfWeek>,
        positions: Set<Int>,
    ): String {
        val ordinals = listText(
            positions.sortedWith(
                compareBy({ if (it == Repetition.LAST_WEEKDAY_OF_MONTH) 1 else 0 }, { it }),
            ).map { position ->
                context.getString(
                    when (position) {
                        1 -> R.string.repeat_weekday_word_first
                        2 -> R.string.repeat_weekday_word_second
                        3 -> R.string.repeat_weekday_word_third
                        4 -> R.string.repeat_weekday_word_fourth
                        else -> R.string.repeat_weekday_word_last
                    },
                )
            },
        )
        val labels = listText(
            weekdays.sortedBy { it.value }
                .map { it.getDisplayName(TextStyle.FULL, Locale.getDefault()) },
        )
        return context.getString(R.string.repeat_weekday_phrase_multiple, ordinals, labels)
    }

    private fun listText(labels: List<String>): String =
        ListFormatter.getInstance(Locale.getDefault()).format(labels)

    private fun withTimes(context: Context, summary: String, times: List<LocalTime>): String {
        val labels = times.take(MAX_SUMMARY_TIMES).map { time(context, it) }
        val joined = labels.joinToString(", ")
        return if (times.size > MAX_SUMMARY_TIMES) {
            context.getString(R.string.repeat_at_times_more, summary, joined)
        } else {
            context.getString(R.string.repeat_at_times, summary, joined)
        }
    }

    fun snoozeDuration(context: Context, minutes: Int): String {
        val total = minutes.coerceAtLeast(1)
        return when {
            total % MINUTES_PER_DAY == 0 -> {
                val days = total / MINUTES_PER_DAY
                context.resources.getQuantityString(R.plurals.duration_days, days, days)
            }
            total % MINUTES_PER_HOUR == 0 -> {
                val hours = total / MINUTES_PER_HOUR
                context.resources.getQuantityString(R.plurals.duration_hours, hours, hours)
            }
            else -> context.resources.getQuantityString(R.plurals.duration_minutes, total, total)
        }
    }

    fun relative(
        context: Context,
        value: LocalDateTime,
        pattern: String,
        now: LocalDateTime = LocalDateTime.now(),
        weekStartsOn: DayOfWeek? = null,
        showSeconds: Boolean = true,
    ): String {
        val localDate = value.toLocalDate()
        val clock = time(context, value.toLocalTime(), showSeconds)
        val days = ChronoUnit.DAYS.between(now.toLocalDate(), localDate)
        val useWeekday = if (weekStartsOn == null) {
            days in -6L..6L
        } else {
            val offset = (now.dayOfWeek.value - weekStartsOn.value + 7) % 7
            val weekStart = now.toLocalDate().minusDays(offset.toLong())
            val weekEnd = weekStart.plusDays(6)
            !localDate.isBefore(weekStart) && !localDate.isAfter(weekEnd)
        }
        return when {
            days == 0L -> context.getString(R.string.time_today_at, clock)
            days == -1L -> context.getString(R.string.time_yesterday_at, clock)
            days == 1L -> context.getString(R.string.time_tomorrow_at, clock)
            useWeekday -> context.getString(
                R.string.time_at,
                localDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                clock,
            )
            else -> context.getString(R.string.time_at, date(localDate, pattern), clock)
        }
    }

    fun futureRelative(
        context: Context,
        target: LocalDateTime,
        now: LocalDateTime = LocalDateTime.now(),
    ): String {
        val minutes = ChronoUnit.MINUTES.between(now, target)
        return when {
            minutes < 2 -> context.getString(R.string.relative_soon)
            minutes < MINUTES_PER_HOUR -> context.resources.getQuantityString(
                R.plurals.relative_in_minutes,
                minutes.toInt(),
                minutes.toInt(),
            )
            minutes < MINUTES_PER_DAY -> {
                val hours = minutes / MINUTES_PER_HOUR
                val rest = minutes % MINUTES_PER_HOUR
                if (rest == 0L) {
                    context.resources.getQuantityString(
                        R.plurals.relative_in_hours,
                        hours.toInt(),
                        hours.toInt(),
                    )
                } else {
                    context.getString(R.string.relative_in_hours_minutes, hours, rest)
                }
            }
            else -> {
                val days = minutes / MINUTES_PER_DAY
                when {
                    days < DAYS_PER_MONTH -> context.resources.getQuantityString(
                        R.plurals.relative_in_days,
                        days.toInt(),
                        days.toInt(),
                    )
                    days < DAYS_PER_YEAR -> {
                        val months = days / DAYS_PER_MONTH
                        context.resources.getQuantityString(
                            R.plurals.relative_in_months,
                            months.toInt(),
                            months.toInt(),
                        )
                    }
                    else -> {
                        val years = days / DAYS_PER_YEAR
                        context.resources.getQuantityString(
                            R.plurals.relative_in_years,
                            years.toInt(),
                            years.toInt(),
                        )
                    }
                }
            }
        }
    }

    fun pastRelative(
        context: Context,
        value: LocalDateTime,
        now: LocalDateTime = LocalDateTime.now(),
    ): String {
        val minutes = ChronoUnit.MINUTES.between(value, now)
        return when {
            minutes < 1 -> context.getString(R.string.relative_just_now)
            minutes < MINUTES_PER_HOUR -> context.resources.getQuantityString(
                R.plurals.relative_minutes_ago,
                minutes.toInt(),
                minutes.toInt(),
            )
            minutes < MINUTES_PER_DAY -> {
                val hours = minutes / MINUTES_PER_HOUR
                val rest = minutes % MINUTES_PER_HOUR
                if (rest == 0L) {
                    context.resources.getQuantityString(
                        R.plurals.relative_hours_ago,
                        hours.toInt(),
                        hours.toInt(),
                    )
                } else {
                    context.getString(R.string.relative_hours_minutes_ago, hours, rest)
                }
            }
            else -> {
                val days = minutes / MINUTES_PER_DAY
                when {
                    days < DAYS_PER_MONTH -> context.resources.getQuantityString(
                        R.plurals.relative_days_ago,
                        days.toInt(),
                        days.toInt(),
                    )
                    days < DAYS_PER_YEAR -> {
                        val months = days / DAYS_PER_MONTH
                        context.resources.getQuantityString(
                            R.plurals.relative_months_ago,
                            months.toInt(),
                            months.toInt(),
                        )
                    }
                    else -> {
                        val years = days / DAYS_PER_YEAR
                        context.resources.getQuantityString(
                            R.plurals.relative_years_ago,
                            years.toInt(),
                            years.toInt(),
                        )
                    }
                }
            }
        }
    }

    fun snoozedUntil(
        context: Context,
        value: LocalDateTime,
        pattern: String,
        now: LocalDateTime = LocalDateTime.now(),
        showSeconds: Boolean = true,
    ): String {
        val clock = time(context, value.toLocalTime(), showSeconds)
        val days = ChronoUnit.DAYS.between(now.toLocalDate(), value.toLocalDate())
        return when {
            days == 0L -> context.getString(R.string.snoozed_until, clock)
            days == 1L -> context.getString(
                R.string.snoozed_until,
                context.getString(R.string.tomorrow_at, clock),
            )
            else -> context.getString(
                R.string.snoozed_until,
                relative(context, value, pattern, now, showSeconds = showSeconds),
            )
        }
    }

    private const val MINUTES_PER_HOUR = 60
    private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
    private const val DAYS_PER_MONTH = 30
    private const val DAYS_PER_YEAR = 365
    private const val MAX_SUMMARY_TIMES = 3
    private const val DEFAULT_DATE_PATTERN = "yyyy-MM-dd"
}

package com.nvllz.notifsy.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter

enum class SkipMode {
    OMIT,
    SHIFT,
}

sealed interface SkipCondition {
    data class Weekdays(val days: Set<DayOfWeek>) : SkipCondition {
        init {
            require(days.isNotEmpty()) { "Weekdays condition requires at least one day" }
        }
    }

    data class MonthDays(
        val days: Set<Int>,
        val months: Set<Month> = emptySet(),
    ) : SkipCondition {
        init {
            require(days.isNotEmpty()) { "MonthDays condition requires at least one day" }
            require(days.all { it == Repetition.LAST_DAY_OF_MONTH || it in 1..31 }) {
                "MonthDays condition days must be 1..31 or the last-day sentinel"
            }
        }
    }

    data class DateRange(val from: LocalDate, val to: LocalDate) : SkipCondition {
        init {
            require(!from.isAfter(to)) { "DateRange from must be on or before to" }
        }
    }

    data class Hours(val from: LocalTime, val to: LocalTime) : SkipCondition {
        init {
            require(from != to) { "Hours from and to must differ" }
        }
    }
}

object SkipCodec {
    const val MAX_SKIPS = 8

    private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun encode(skips: List<SkipCondition>): String =
        normalize(skips).joinToString(";") { token(it) }

    fun decode(value: String?): List<SkipCondition> {
        if (value.isNullOrBlank()) return emptyList()
        return normalize(
            value.split(';').mapNotNull { part ->
                runCatching { parse(part.trim()) }.getOrNull()
            },
        )
    }

    fun normalize(skips: List<SkipCondition>): List<SkipCondition> =
        skips.distinct()
            .sortedWith(compareBy({ kindOrder(it) }, { token(it) }))
            .take(MAX_SKIPS)

    private fun token(condition: SkipCondition): String = when (condition) {
        is SkipCondition.Weekdays -> "W:" + condition.days
            .sortedBy { it.value }
            .joinToString(",") { it.name }

        is SkipCondition.MonthDays -> buildString {
            append("D:")
            append(
                condition.days
                    .sortedWith(
                        compareBy({ if (it == Repetition.LAST_DAY_OF_MONTH) 1 else 0 }, { it }),
                    )
                    .joinToString(","),
            )
            if (condition.months.isNotEmpty()) {
                append('@')
                append(condition.months.sortedBy { it.value }.joinToString(",") { it.name })
            }
        }

        is SkipCondition.DateRange -> "R:${condition.from}/${condition.to}"

        is SkipCondition.Hours ->
            "H:${condition.from.format(TIME_FORMAT)}-${condition.to.format(TIME_FORMAT)}"
    }

    private fun parse(token: String): SkipCondition = when {
        token.startsWith("W:") -> SkipCondition.Weekdays(
            token.removePrefix("W:").split(',')
                .filter { it.isNotBlank() }
                .map { DayOfWeek.valueOf(it.trim()) }
                .toSet(),
        )

        token.startsWith("D:") -> {
            val parts = token.removePrefix("D:").split('@', limit = 2)
            val days = parts[0].split(',')
                .filter { it.isNotBlank() }
                .map { it.trim().toInt() }
                .toSet()
            val months = parts.getOrNull(1)
                ?.split(',')
                ?.filter { it.isNotBlank() }
                ?.map { Month.valueOf(it.trim()) }
                ?.toSet()
                .orEmpty()
            SkipCondition.MonthDays(days, months)
        }

        token.startsWith("R:") -> {
            val parts = token.removePrefix("R:").split('/', limit = 2)
            require(parts.size == 2) { "Malformed date range" }
            SkipCondition.DateRange(
                LocalDate.parse(parts[0].trim()),
                LocalDate.parse(parts[1].trim()),
            )
        }

        token.startsWith("H:") -> {
            val parts = token.removePrefix("H:").split('-', limit = 2)
            require(parts.size == 2) { "Malformed hours range" }
            SkipCondition.Hours(
                LocalTime.parse(parts[0].trim()),
                LocalTime.parse(parts[1].trim()),
            )
        }

        else -> error("Unknown skip token")
    }

    private fun kindOrder(condition: SkipCondition): Int = when (condition) {
        is SkipCondition.Weekdays -> 0
        is SkipCondition.MonthDays -> 1
        is SkipCondition.DateRange -> 2
        is SkipCondition.Hours -> 3
    }
}

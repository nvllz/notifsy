package com.nvllz.notifsy.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.SkipCondition
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.DateTimeText
import com.nvllz.notifsy.util.SystemZoneClock
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month

private enum class SkipDialogStep { KIND, EDIT }
private enum class SkipRangeStep { FROM, TO }
private enum class SkipKind { WEEKDAYS, MONTH_DAYS, DATES, HOURS }

private val DEFAULT_FROM_TIME: LocalTime = LocalTime.of(22, 0)
private val DEFAULT_TO_TIME: LocalTime = LocalTime.of(7, 0)

@Composable
fun SkipConditionDialog(
    initial: SkipCondition?,
    weekStart: DayOfWeek,
    datePattern: String,
    onConfirm: (SkipCondition) -> Unit,
    onDismiss: () -> Unit,
    clock: Clock = SystemZoneClock,
) {
    val context = LocalContext.current
    val openedAt = remember { LocalDateTime.now(clock) }
    val today = remember { openedAt.toLocalDate() }
    val isAdding = initial == null
    var step by remember {
        mutableStateOf(if (isAdding) SkipDialogStep.KIND else SkipDialogStep.EDIT)
    }
    var kind by remember { mutableStateOf(initial?.let(::kindOf) ?: SkipKind.WEEKDAYS) }
    var rangeStep by remember { mutableStateOf(SkipRangeStep.FROM) }

    val startWeekdays = (initial as? SkipCondition.Weekdays)?.days.orEmpty()
    var weekdays by remember { mutableStateOf(startWeekdays) }

    val startMonthDays = initial as? SkipCondition.MonthDays
    var monthDays by remember { mutableStateOf(startMonthDays?.days.orEmpty()) }
    var months by remember { mutableStateOf(startMonthDays?.months.orEmpty()) }

    val startRange = initial as? SkipCondition.DateRange
    var fromDate by remember { mutableStateOf(startRange?.from ?: today) }
    var toDate by remember { mutableStateOf(startRange?.to ?: today) }
    var endSelected by remember { mutableStateOf(startRange != null) }

    val startHours = initial as? SkipCondition.Hours
    var fromTime by remember { mutableStateOf(startHours?.from ?: DEFAULT_FROM_TIME) }
    var toTime by remember { mutableStateOf(startHours?.to ?: DEFAULT_TO_TIME) }

    val fromHourFocus = remember { FocusRequester() }
    val toHourFocus = remember { FocusRequester() }

    val valid = when (kind) {
        SkipKind.WEEKDAYS -> weekdays.isNotEmpty()
        SkipKind.MONTH_DAYS -> monthDays.isNotEmpty()
        SkipKind.DATES -> true
        SkipKind.HOURS -> fromTime != toTime
    }

    val title = when {
        step == SkipDialogStep.KIND -> stringResource(R.string.skip_kind_title)
        kind == SkipKind.WEEKDAYS -> stringResource(R.string.skip_weekdays_title)
        kind == SkipKind.MONTH_DAYS -> stringResource(R.string.skip_month_days_title)
        kind == SkipKind.DATES -> context.getString(
            if (rangeStep == SkipRangeStep.FROM) {
                R.string.skip_from_title
            } else {
                R.string.skip_to_title
            },
            DateTimeText.dayDate(
                context,
                if (rangeStep == SkipRangeStep.FROM) fromDate else toDate,
                datePattern,
            ),
        )
        else -> context.getString(
            if (rangeStep == SkipRangeStep.FROM) {
                R.string.skip_from_title
            } else {
                R.string.skip_to_title
            },
            DateTimeText.time(
                context,
                if (rangeStep == SkipRangeStep.FROM) fromTime else toTime,
            ),
        )
    }

    val confirmText = when {
        step == SkipDialogStep.KIND -> null
        kind == SkipKind.DATES || kind == SkipKind.HOURS -> stringResource(
            if (rangeStep == SkipRangeStep.FROM) R.string.action_next else R.string.ok,
        )
        else -> stringResource(R.string.ok)
    }

    val dismissText = when {
        step == SkipDialogStep.KIND -> stringResource(R.string.cancel)
        kind == SkipKind.DATES || kind == SkipKind.HOURS -> {
            if (rangeStep == SkipRangeStep.TO || isAdding) {
                stringResource(R.string.back)
            } else {
                stringResource(R.string.cancel)
            }
        }
        isAdding -> stringResource(R.string.back)
        else -> stringResource(R.string.cancel)
    }

    val dismissAction = {
        when {
            step == SkipDialogStep.KIND -> onDismiss()
            kind == SkipKind.DATES || kind == SkipKind.HOURS -> {
                if (rangeStep == SkipRangeStep.TO) {
                    rangeStep = SkipRangeStep.FROM
                } else if (isAdding) {
                    step = SkipDialogStep.KIND
                } else {
                    onDismiss()
                }
            }
            isAdding -> step = SkipDialogStep.KIND
            else -> onDismiss()
        }
    }

    val confirmAction = {
        when (kind) {
            SkipKind.WEEKDAYS -> onConfirm(SkipCondition.Weekdays(weekdays))
            SkipKind.MONTH_DAYS -> onConfirm(SkipCondition.MonthDays(monthDays, months))
            SkipKind.DATES -> if (rangeStep == SkipRangeStep.FROM) {
                if (isAdding || toDate.isBefore(fromDate)) toDate = fromDate
                rangeStep = SkipRangeStep.TO
            } else {
                onConfirm(SkipCondition.DateRange(fromDate, toDate))
            }
            SkipKind.HOURS -> if (rangeStep == SkipRangeStep.FROM) {
                rangeStep = SkipRangeStep.TO
            } else {
                onConfirm(SkipCondition.Hours(fromTime, toTime))
            }
        }
    }

    NotifsyDialog(
        title = title,
        onDismiss = onDismiss,
        confirmText = confirmText,
        onConfirm = confirmAction,
        dismissText = dismissText,
        onDismissButton = dismissAction,
        confirmEnabled = step == SkipDialogStep.KIND || valid,
        imeAware = step == SkipDialogStep.EDIT && kind == SkipKind.HOURS,
        initialFocus = if (step == SkipDialogStep.EDIT && kind == SkipKind.HOURS) {
            if (rangeStep == SkipRangeStep.FROM) fromHourFocus else toHourFocus
        } else {
            null
        },
    ) {
        val contentKey = if (step == SkipDialogStep.KIND) {
            "kind"
        } else when (kind) {
            SkipKind.WEEKDAYS -> "weekdays"
            SkipKind.MONTH_DAYS -> "month_days"
            SkipKind.DATES -> if (rangeStep == SkipRangeStep.FROM) "dates_from" else "dates_to"
            SkipKind.HOURS -> if (rangeStep == SkipRangeStep.FROM) "hours_from" else "hours_to"
        }
        AnimatedContent(
            targetState = contentKey,
            transitionSpec = {
                fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(120))
            },
            label = "skipStep",
        ) { key ->
            when (key) {
                "kind" -> KindChooser(
                    onSelect = { selected ->
                        kind = selected
                        rangeStep = SkipRangeStep.FROM
                        step = SkipDialogStep.EDIT
                    },
                )
                "weekdays" -> WeekdayChooser(
                    weekStart = weekStart,
                    selected = weekdays,
                    onToggle = { day ->
                        weekdays = if (day in weekdays) weekdays - day else weekdays + day
                    },
                )
                "month_days" -> MonthDayChooser(
                    days = monthDays,
                    months = months,
                    onToggleDay = { day ->
                        monthDays = if (day in monthDays) monthDays - day else monthDays + day
                    },
                    onToggleMonth = { month ->
                        months = if (month in months) months - month else months + month
                    },
                )
                "dates_from", "dates_to" -> DateChooser(
                    from = fromDate,
                    to = toDate,
                    rangeStep = rangeStep,
                    weekStart = weekStart,
                    today = today,
                    clock = clock,
                    datePattern = datePattern,
                    endSelected = endSelected,
                    onFromChange = { date ->
                        fromDate = date
                        if (toDate.isBefore(date)) toDate = date
                    },
                    onToChange = { date ->
                        toDate = date
                        endSelected = true
                    },
                )
                else -> HourChooser(
                    from = fromTime,
                    to = toTime,
                    rangeStep = rangeStep,
                    fromFocus = fromHourFocus,
                    toFocus = toHourFocus,
                    onFromChange = { time -> fromTime = time },
                    onToChange = { time -> toTime = time },
                )
            }
        }
    }
}

@Composable
private fun KindChooser(onSelect: (SkipKind) -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        KindButton(stringResource(R.string.skip_weekdays_title)) {
            onSelect(SkipKind.WEEKDAYS)
        }
        KindButton(stringResource(R.string.skip_month_days_title)) {
            onSelect(SkipKind.MONTH_DAYS)
        }
        KindButton(stringResource(R.string.skip_kind_dates)) {
            onSelect(SkipKind.DATES)
        }
        KindButton(stringResource(R.string.skip_kind_hours)) {
            onSelect(SkipKind.HOURS)
        }
    }
}

@Composable
private fun KindButton(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(NotifsyTheme.colors.muted)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = NotifsyTheme.colors.accent,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun WeekdayChooser(
    weekStart: DayOfWeek,
    selected: Set<DayOfWeek>,
    onToggle: (DayOfWeek) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (offset in 0..6) {
            val day = weekStart.plus(offset.toLong())
            DayChip(
                day = day,
                selected = day in selected,
                onToggle = { onToggle(day) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MonthDayChooser(
    days: Set<Int>,
    months: Set<Month>,
    onToggleDay: (Int) -> Unit,
    onToggleMonth: (Month) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .heightIn(max = 400.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        SectionLabel(stringResource(R.string.skip_months_label), topPadding = 0.dp)
        MonthGrid(selected = months, onToggle = onToggleMonth)
        HintNote(
            stringResource(R.string.skip_months_hint),
            Modifier.padding(top = 8.dp),
        )
        SectionLabel(stringResource(R.string.skip_days_label), topPadding = 16.dp)
        DayOfMonthGrid(selected = days, onToggle = onToggleDay, compact = true)
    }
}

@Composable
private fun DateChooser(
    from: LocalDate,
    to: LocalDate,
    rangeStep: SkipRangeStep,
    weekStart: DayOfWeek,
    today: LocalDate,
    clock: Clock,
    datePattern: String,
    endSelected: Boolean,
    onFromChange: (LocalDate) -> Unit,
    onToChange: (LocalDate) -> Unit,
) {
    val context = LocalContext.current
    val footer = if (rangeStep == SkipRangeStep.FROM && !endSelected) {
        context.getString(
            R.string.skip_range_open,
            DateTimeText.date(from, datePattern),
        )
    } else {
        context.getString(
            R.string.skip_range,
            DateTimeText.date(from, datePattern),
            DateTimeText.date(to, datePattern),
        )
    }
    if (rangeStep == SkipRangeStep.FROM) {
        CalendarPickerContent(
            initialDate = from,
            selected = from,
            onSelect = onFromChange,
            firstDayOfWeek = weekStart,
            minDate = minOf(today, from),
            clock = clock,
            showShortcuts = false,
            footerLabel = footer,
        )
    } else {
        CalendarPickerContent(
            initialDate = from,
            selected = to,
            onSelect = onToChange,
            firstDayOfWeek = weekStart,
            minDate = from,
            clock = clock,
            showShortcuts = false,
            footerLabel = footer,
        )
    }
}

@Composable
private fun HourChooser(
    from: LocalTime,
    to: LocalTime,
    rangeStep: SkipRangeStep,
    fromFocus: FocusRequester,
    toFocus: FocusRequester,
    onFromChange: (LocalTime) -> Unit,
    onToChange: (LocalTime) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        if (rangeStep == SkipRangeStep.FROM) {
            TimeOfDayPickerContent(
                initial = from,
                onTimeChange = onFromChange,
                hourFocus = fromFocus,
            )
        } else {
            TimeOfDayPickerContent(
                initial = to,
                onTimeChange = onToChange,
                hourFocus = toFocus,
            )
        }
        if (from == to) {
            Text(
                stringResource(R.string.skip_hours_invalid),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        } else {
            HintNote(
                stringResource(R.string.skip_hours_hint),
                Modifier.padding(top = 12.dp),
            )
        }
    }
}

private fun kindOf(condition: SkipCondition): SkipKind = when (condition) {
    is SkipCondition.Weekdays -> SkipKind.WEEKDAYS
    is SkipCondition.MonthDays -> SkipKind.MONTH_DAYS
    is SkipCondition.DateRange -> SkipKind.DATES
    is SkipCondition.Hours -> SkipKind.HOURS
}

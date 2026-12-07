package com.nvllz.notifsy.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.DateTimeText
import com.nvllz.notifsy.util.SystemZoneClock
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val CALENDAR_PAGE_COUNT = 2400
private const val CALENDAR_PAST_YEARS = 100L

@Composable
fun CalendarPickerDialog(
    initialDate: LocalDate,
    firstDayOfWeek: DayOfWeek,
    datePattern: String,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    minDate: LocalDate? = null,
    initialTime: LocalTime? = null,
    clock: Clock = SystemZoneClock,
) {
    val context = LocalContext.current
    val openedAt = remember { LocalDateTime.now(clock) }
    val referenceTime = remember(initialTime) { initialTime ?: openedAt.toLocalTime() }
    var selected by remember { mutableStateOf(initialDate) }

    NotifsyDialog(
        title = calendarTitle(
            context,
            selected,
            referenceTime,
            datePattern,
            openedAt,
            firstDayOfWeek,
        ),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.ok),
        onConfirm = { onConfirm(selected) },
    ) {
        CalendarPickerContent(
            initialDate = initialDate,
            selected = selected,
            onSelect = { selected = it },
            firstDayOfWeek = firstDayOfWeek,
            minDate = minDate,
            clock = clock,
        )
    }
}

private enum class DateTimePickerStep { DATE, TIME }

@Composable
fun DateTimePickerDialog(
    initialDate: LocalDate,
    initialTime: LocalTime,
    firstDayOfWeek: DayOfWeek,
    datePattern: String,
    onDateChange: (LocalDate) -> Unit,
    onConfirm: (LocalDateTime) -> Unit,
    onDismiss: () -> Unit,
    minDate: LocalDate? = null,
    clock: Clock = SystemZoneClock,
) {
    val context = LocalContext.current
    val openedAt = remember { LocalDateTime.now(clock) }
    val today = remember { openedAt.toLocalDate() }
    val is24Hour = rememberIs24HourFormat()
    val anchorDate = remember { initialDate }
    val anchorTime = remember { initialTime }
    var step by remember { mutableStateOf(DateTimePickerStep.DATE) }
    var date by remember { mutableStateOf(initialDate) }
    var time by remember { mutableStateOf(initialTime) }
    var timeValid by remember { mutableStateOf(true) }
    var timeChips by remember { mutableStateOf(false) }
    val hourFocus = remember { FocusRequester() }

    NotifsyDialog(
        title = when (step) {
            DateTimePickerStep.DATE -> calendarTitle(
                context,
                date,
                time,
                datePattern,
                openedAt,
                firstDayOfWeek,
            )
            DateTimePickerStep.TIME -> timeTitle(
                context,
                date,
                time,
                datePattern,
                openedAt,
                firstDayOfWeek,
            )
        },
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.ok),
        confirmEnabled = step != DateTimePickerStep.TIME || timeValid,
        onConfirm = {
            when (step) {
                DateTimePickerStep.DATE -> {
                    onDateChange(date)
                    timeChips = date == today
                    step = DateTimePickerStep.TIME
                }
                DateTimePickerStep.TIME -> onConfirm(LocalDateTime.of(date, time))
            }
        },
        imeAware = true,
        initialFocus = if (step == DateTimePickerStep.TIME) hourFocus else null,
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                fadeIn(tween(180)).togetherWith(fadeOut(tween(120)))
            },
            label = "dateTimePickerStep",
        ) { current ->
            when (current) {
                DateTimePickerStep.DATE -> CalendarPickerContent(
                    initialDate = anchorDate,
                    selected = date,
                    onSelect = { date = it },
                    firstDayOfWeek = firstDayOfWeek,
                    minDate = minDate,
                    clock = clock,
                )
                DateTimePickerStep.TIME -> TimePickerBody(
                    initialDate = date,
                    initialTime = anchorTime,
                    is24Hour = is24Hour,
                    clock = clock,
                    chipsAvailable = timeChips,
                    hourFocus = hourFocus,
                    onSelectedChange = { value ->
                        date = value.toLocalDate()
                        time = value.toLocalTime()
                    },
                    onValidityChange = { timeValid = it },
                )
            }
        }
    }
}

internal fun calendarTitle(
    context: Context,
    selected: LocalDate,
    referenceTime: LocalTime,
    datePattern: String,
    openedAt: LocalDateTime,
    firstDayOfWeek: DayOfWeek,
): String = context.getString(
    R.string.dialog_date_header,
    DateTimeText.relative(
        context,
        LocalDateTime.of(selected, referenceTime),
        datePattern,
        openedAt,
        weekStartsOn = firstDayOfWeek,
    ),
)

internal fun timeTitle(
    context: Context,
    selectedDate: LocalDate,
    selectedTime: LocalTime,
    datePattern: String,
    openedAt: LocalDateTime,
    firstDayOfWeek: DayOfWeek,
): String = context.getString(
    R.string.dialog_time_header,
    DateTimeText.relative(
        context,
        LocalDateTime.of(selectedDate, selectedTime),
        datePattern,
        openedAt,
        weekStartsOn = firstDayOfWeek,
    ),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalendarPickerContent(
    initialDate: LocalDate,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    firstDayOfWeek: DayOfWeek,
    minDate: LocalDate?,
    clock: Clock,
    showShortcuts: Boolean = true,
    footerLabel: String? = null,
) {
    val openedAt = remember { LocalDateTime.now(clock) }
    val today = remember { openedAt.toLocalDate() }
    val firstMonth = remember(initialDate, minDate, today) {
        val initial = YearMonth.from(initialDate)
        val minimum = minDate?.let { YearMonth.from(it) }
        when {
            minimum == null -> YearMonth.from(today).minusYears(CALENDAR_PAST_YEARS)
            minimum.isBefore(initial) -> minimum
            else -> initial
        }
    }
    val earliest = remember(minDate, firstMonth) {
        minDate ?: firstMonth.atDay(1)
    }
    val pager = rememberPagerState(initialPage = pageIndex(firstMonth, initialDate)) {
        CALENDAR_PAGE_COUNT
    }
    val scope = rememberCoroutineScope()
    val shownMonth = firstMonth.plusMonths(pager.currentPage.toLong())
    val accent = NotifsyTheme.colors.accent
    val colorScheme = MaterialTheme.colorScheme

    LaunchedEffect(selected) {
        val page = pageIndex(firstMonth, selected)
        if (pager.currentPage != page) pager.animateScrollToPage(page)
    }

    fun selectDate(date: LocalDate) {
        onSelect(if (minDate != null && date.isBefore(minDate)) minDate else date)
    }

    fun selectSubtractedDate(date: LocalDate) {
        selectDate(if (date.isBefore(earliest)) earliest else date)
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                },
                enabled = pager.currentPage > 0,
            ) {
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = stringResource(R.string.previous_month),
                    modifier = Modifier.size(24.dp).rotate(180f),
                )
            }
            Text(
                DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()).format(shownMonth),
                modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            IconButton(
                onClick = {
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                enabled = pager.currentPage < CALENDAR_PAGE_COUNT - 1,
            ) {
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = stringResource(R.string.next_month),
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Row(Modifier.padding(vertical = 8.dp)) {
            (0L until 7L).forEach { offset ->
                Text(
                    firstDayOfWeek.plus(offset)
                        .getDisplayName(TextStyle.NARROW_STANDALONE, Locale.getDefault()),
                    modifier = Modifier.weight(1f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }

        HorizontalPager(state = pager, beyondViewportPageCount = 0) { page ->
            val month = firstMonth.plusMonths(page.toLong())
            val leading = (month.atDay(1).dayOfWeek.value - firstDayOfWeek.value + 7) % 7
            Column {
                repeat(6) { week ->
                    Row {
                        repeat(7) { weekday ->
                            val day = week * 7 + weekday - leading + 1
                            Box(
                                Modifier.weight(1f).height(40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (day in 1..month.lengthOfMonth()) {
                                    val date = month.atDay(day)
                                    val isSelected = date == selected
                                    val disabled = minDate != null && date.isBefore(minDate)
                                    val dayBackground by animateColorAsState(
                                        targetValue = if (isSelected) accent else Color.Transparent,
                                        animationSpec = tween(160),
                                        label = "calendarDayBackground",
                                    )
                                    val dayTextColor by animateColorAsState(
                                        targetValue = when {
                                            isSelected -> colorScheme.background
                                            disabled -> colorScheme.onSurface.copy(alpha = 0.3f)
                                            else -> colorScheme.onSurface
                                        },
                                        animationSpec = tween(160),
                                        label = "calendarDayText",
                                    )
                                    Box(
                                        Modifier.size(36.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(dayBackground)
                                            .then(
                                                if (disabled) {
                                                    Modifier
                                                } else {
                                                    Modifier.clickable { onSelect(date) }
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            day.toString(),
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            color = dayTextColor,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        if (footerLabel != null) {
            Text(
                footerLabel,
                Modifier.fillMaxWidth(),
                fontSize = 14.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
        } else if (showShortcuts) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DateChip(
                    label = stringResource(R.string.day_today),
                    onClick = { selectDate(today) },
                )
                DateChip(
                    label = stringResource(R.string.calendar_chip_day),
                    onClick = { selectDate(selected.plusDays(1)) },
                    onLongClick = {
                        selectSubtractedDate(selected.minusDays(1))
                    },
                )
                DateChip(
                    label = stringResource(R.string.calendar_chip_week),
                    onClick = { selectDate(selected.plusWeeks(1)) },
                    onLongClick = {
                        selectSubtractedDate(selected.minusWeeks(1))
                    },
                )
                DateChip(
                    label = stringResource(R.string.calendar_chip_month),
                    onClick = { selectDate(selected.plusMonths(1)) },
                    onLongClick = {
                        selectSubtractedDate(selected.minusMonths(1))
                    },
                )
            }
        }
    }
}

private fun pageIndex(firstMonth: YearMonth, date: LocalDate): Int =
    ChronoUnit.MONTHS.between(firstMonth, YearMonth.from(date)).toInt()
        .coerceIn(0, CALENDAR_PAGE_COUNT - 1)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DateChip(
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Text(
        label,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = NotifsyTheme.colors.accent,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(NotifsyTheme.colors.muted)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

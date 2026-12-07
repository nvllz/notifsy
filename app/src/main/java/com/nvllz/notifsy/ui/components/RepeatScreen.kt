package com.nvllz.notifsy.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.RepeatEndAction
import com.nvllz.notifsy.data.RepeatSchedule
import com.nvllz.notifsy.data.Repetition
import com.nvllz.notifsy.data.RepetitionType
import com.nvllz.notifsy.data.SkipCodec
import com.nvllz.notifsy.data.SkipCondition
import com.nvllz.notifsy.data.SkipMode
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.DateTimeText
import com.nvllz.notifsy.util.SystemZoneClock
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun RepeatScreen(
    initial: Repetition,
    anchor: LocalDateTime,
    calendarFirstDay: DayOfWeek,
    datePattern: String,
    onDone: (Repetition) -> Unit,
    onBack: () -> Unit,
    clock: Clock = SystemZoneClock,
) {
    val seededTimes = remember(initial, anchor) {
        when {
            initial.type == RepetitionType.HOURLY ||
                initial.type == RepetitionType.MINUTES -> initial.timesOfDay
            initial.timesOfDay.isEmpty() -> setOf(anchor.toLocalTime())
            else -> initial.timesOfDay
        }
    }
    var rule by rememberSaveable(stateSaver = RepetitionSaver) {
        mutableStateOf(
            initial.copy(
                weekStart = calendarFirstDay,
                timesOfDay = seededTimes,
            ),
        )
    }
    val now = remember { LocalDateTime.now(clock) }
    val previewStart = remember(anchor, rule, now) {
        if (anchor.isAfter(now)) {
            anchor
        } else {
            RepeatSchedule.nextOccurrenceAfter(anchor, rule, now) ?: anchor
        }
    }
    var anchorChipTime by rememberSaveable {
        mutableStateOf(anchor.toLocalTime().toString())
    }
    val anchorChip = remember(anchorChipTime) { LocalTime.parse(anchorChipTime) }
    var numberText by rememberSaveable { mutableStateOf(rule.number.toString()) }
    var weekdayMode by rememberSaveable { mutableStateOf(initial.weekdaysOfMonth.isNotEmpty()) }
    var weekdayMemory by rememberSaveable {
        mutableStateOf(
            initial.weekdaysOfMonth.sortedBy { it.value }.joinToString(",") { it.name },
        )
    }
    val untilPickerOpen = rememberSaveable { mutableStateOf(false) }
    var showEndActionDialog by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var editingTime by remember { mutableStateOf<LocalTime?>(null) }
    var showSkipDialog by remember { mutableStateOf(false) }
    var editingSkip by remember { mutableStateOf<SkipCondition?>(null) }
    var showSkipModeDialog by remember { mutableStateOf(false) }
    var previewCount by rememberSaveable { mutableStateOf(PREVIEW_STEP) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    val invalidEnd = rule.until?.let { anchor.isAfter(it) } == true
    val numberValid = numberText.toIntOrNull()?.let { it in 1..9999 } == true
    val baseline = initial.copy(
        weekStart = calendarFirstDay,
        timesOfDay = seededTimes,
    )
    val hasChanges = rule != baseline || numberText != initial.number.toString()
    val requestBack: () -> Unit = {
        when {
            confirmDiscard -> Unit
            hasChanges -> {
                keyboard?.hide()
                focusManager.clearFocus()
                confirmDiscard = true
            }
            else -> {
                keyboard?.hide()
                focusManager.clearFocus()
                onBack()
            }
        }
    }
    val openUntilPicker: () -> Unit = {
        focusManager.clearFocus()
        keyboard?.hide()
        untilPickerOpen.value = true
    }
    val done: () -> Unit = {
        if (!invalidEnd && numberValid) {
            keyboard?.hide()
            focusManager.clearFocus()
            val until = rule.until
            onDone(
                rule.copy(
                    weekStart = calendarFirstDay,
                    until = until,
                    endAction = if (until == null) {
                        RepeatEndAction.ARCHIVE
                    } else {
                        rule.endAction
                    },
                    timesOfDay = when {
                        rule.type == RepetitionType.HOURLY ||
                            rule.type == RepetitionType.MINUTES -> emptySet()
                        rule.timesOfDay == seededTimes -> initial.timesOfDay
                        else -> rule.timesOfDay
                    },
                    skipMode = if (RepeatSchedule.supportsShift(rule.type, rule.number)) {
                        rule.skipMode
                    } else {
                        SkipMode.OMIT
                    },
                ),
            )
        }
    }
    val toggleDayOfMonth: (Int) -> Unit = { day -> rule = rule.withDayOfMonth(day) }
    val toggleWeekdayMode: (Boolean) -> Unit = { enabled ->
        weekdayMode = enabled
        rule = if (enabled) {
            val remembered = weekdayMemory.split(',')
                .mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }
                .toSet()
            rule.copy(
                weekdaysOfMonth = remembered.ifEmpty { DayOfWeek.values().toSet() },
            )
        } else {
            weekdayMemory = rule.weekdaysOfMonth.sortedBy { it.value }
                .joinToString(",") { it.name }
            rule.copy(weekdaysOfMonth = emptySet())
        }
    }
    val toggleWeekdayPosition: (Int) -> Unit = { position ->
        val positions = rule.weekdayPositions
        rule = rule.copy(
            weekdayPositions = if (position in positions) {
                if (positions.size > 1) positions - position else positions
            } else {
                positions + position
            },
        )
    }
    val toggleWeekday: (DayOfWeek) -> Unit = { day ->
        rule = rule.copy(
            weekdaysOfMonth = if (day in rule.weekdaysOfMonth) {
                rule.weekdaysOfMonth - day
            } else {
                rule.weekdaysOfMonth + day
            },
        )
    }

    BackHandler(onBack = requestBack)

    LaunchedEffect(showTimePicker) {
        if (showTimePicker) focusManager.clearFocus()
    }
    LaunchedEffect(showSkipDialog) {
        if (showSkipDialog) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            ScreenHeader(
                stringResource(R.string.repeat_screen_title),
                requestBack,
                Modifier.statusBarsPadding(),
                actions = {
                    CircleIconButton(
                        onClick = done,
                        enabled = numberValid && !invalidEnd,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            stringResource(R.string.action_done),
                            Modifier.size(24.dp),
                        )
                    }
                },
            )
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp),
            ) {
                RepeatEveryRow(
                    numberText = numberText,
                    onNumberChange = { value ->
                        numberText = value
                        val number = value.toIntOrNull()
                        if (number != null && number in 1..9999) {
                            rule = rule.copy(number = number)
                        }
                    },
                    type = rule.type,
                    onTypeChange = { type -> rule = rule.copy(type = type) },
                )
                if (!numberValid) {
                    Text(
                        stringResource(R.string.repeat_interval_invalid),
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }

                val summaryText = if (
                    (rule.type != RepetitionType.HOURLY &&
                        rule.type != RepetitionType.MINUTES) ||
                    rule.skips.isNotEmpty()
                ) {
                    DateTimeText.repetition(
                        context,
                        rule.copy(
                            weekStart = calendarFirstDay,
                            timesOfDay = rule.timesOfDay,
                        ),
                        anchor,
                        datePattern = datePattern,
                    )
                } else {
                    null
                }
                val shownSummary = rememberLastNonNull(summaryText)
                AnimatedVisibility(
                    visible = summaryText != null,
                    enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                        fadeIn(tween(150)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .animateContentSize(
                                animationSpec = tween(200, easing = FastOutSlowInEasing),
                                alignment = Alignment.TopCenter,
                            )
                            .padding(top = 8.dp),
                    ) {
                        if (shownSummary != null) {
                            Text(
                                shownSummary,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                textAlign = TextAlign.Center,
                                color = NotifsyTheme.colors.accent,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = rule.type,
                    transitionSpec = {
                        (fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(120)))
                            .using(
                                SizeTransform(clip = true) { _, _ ->
                                    tween(200, easing = FastOutSlowInEasing)
                                },
                            )
                    },
                    label = "repeatType",
                    modifier = Modifier.fillMaxWidth(),
                ) { type ->
                    Column(Modifier.fillMaxWidth()) {
                        when (type) {
                            RepetitionType.WEEKLY -> WeeklySection(
                                rule = rule,
                                anchor = anchor,
                                onDayToggle = { day ->
                                    val days = rule.daysOfWeek
                                    rule = rule.copy(
                                        daysOfWeek = if (day in days) days - day else days + day,
                                    )
                                },
                            )
                            RepetitionType.MONTHLY -> DaySelectionSection(
                                rule = rule,
                                anchor = anchor,
                                weekdayMode = weekdayMode,
                                onToggleDay = toggleDayOfMonth,
                                onWeekdayMode = toggleWeekdayMode,
                                onTogglePosition = toggleWeekdayPosition,
                                onWeekday = toggleWeekday,
                            )
                            RepetitionType.YEARLY -> YearlySection(
                                rule = rule,
                                anchor = anchor,
                                weekdayMode = weekdayMode,
                                onMonthToggle = { month ->
                                    val months = rule.months
                                    rule = rule.copy(
                                        months = if (month in months) {
                                            months - month
                                        } else {
                                            months + month
                                        },
                                    )
                                },
                                onToggleDay = toggleDayOfMonth,
                                onWeekdayMode = toggleWeekdayMode,
                                onTogglePosition = toggleWeekdayPosition,
                                onWeekday = toggleWeekday,
                            )
                            RepetitionType.MINUTES,
                            RepetitionType.HOURLY,
                            RepetitionType.DAILY -> Unit
                        }

                        if (type != RepetitionType.HOURLY && type != RepetitionType.MINUTES) {
                            TimesSection(
                                times = rule.timesOfDay,
                                anchorTime = anchorChip,
                                onAdd = {
                                    editingTime = null
                                    showTimePicker = true
                                },
                                onEdit = { time ->
                                    editingTime = time
                                    showTimePicker = true
                                },
                                onDelete = { time ->
                                    rule = rule.copy(timesOfDay = rule.timesOfDay - time)
                                },
                            )
                        }
                    }
                }

                SkipSection(
                    skips = rule.skips,
                    skipMode = rule.skipMode,
                    canShift = RepeatSchedule.supportsShift(rule.type, rule.number),
                    anchorSkipped = RepeatSchedule.isSkipped(anchor, rule),
                    weekStart = calendarFirstDay,
                    datePattern = datePattern,
                    onAdd = {
                        editingSkip = null
                        showSkipDialog = true
                    },
                    onEdit = { condition ->
                        editingSkip = condition
                        showSkipDialog = true
                    },
                    onRemove = { condition ->
                        val remaining = SkipCodec.normalize(rule.skips - condition)
                        rule = rule.copy(
                            skips = remaining,
                            skipMode = if (remaining.isEmpty()) {
                                SkipMode.OMIT
                            } else {
                                rule.skipMode
                            },
                        )
                    },
                    onModeClick = { showSkipModeDialog = true },
                )

                EndsSection(
                    rule = rule,
                    datePattern = datePattern,
                    onUntilEnabledChange = { checked ->
                        if (checked) {
                            openUntilPicker()
                        } else {
                            rule = rule.copy(
                                until = null,
                                endAction = RepeatEndAction.ARCHIVE,
                            )
                        }
                    },
                    onUntilClick = openUntilPicker,
                    onEndActionClick = { showEndActionDialog = true },
                )

                PreviewSection(
                    rule = rule,
                    anchor = previewStart,
                    datePattern = datePattern,
                    invalidEnd = invalidEnd,
                    count = previewCount,
                    onShowMore = {
                        previewCount = (previewCount + PREVIEW_STEP).coerceAtMost(PREVIEW_LIMIT)
                    },
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    UntilPickerHost(
        open = untilPickerOpen,
        rule = rule,
        anchor = anchor,
        firstDayOfWeek = calendarFirstDay,
        datePattern = datePattern,
        onConfirm = { value ->
            rule = rule.copy(until = value)
            untilPickerOpen.value = false
        },
    )

    if (showEndActionDialog) {
        ChoiceDialog(
            title = stringResource(R.string.repeat_end_action),
            options = listOf(
                RepeatEndAction.ARCHIVE to stringResource(R.string.repeat_end_action_archive),
                RepeatEndAction.DELETE to stringResource(R.string.repeat_end_action_delete),
            ),
            selected = rule.endAction,
            onSelect = { value ->
                rule = rule.copy(endAction = value)
                showEndActionDialog = false
            },
            onDismiss = { showEndActionDialog = false },
        )
    }

    if (showSkipDialog) {
        SkipConditionDialog(
            initial = editingSkip,
            weekStart = calendarFirstDay,
            datePattern = datePattern,
            onConfirm = { condition ->
                val next = if (editingSkip == null) {
                    rule.skips + condition
                } else {
                    rule.skips.map { if (it == editingSkip) condition else it }
                }
                rule = rule.copy(skips = SkipCodec.normalize(next))
                showSkipDialog = false
                editingSkip = null
            },
            onDismiss = {
                showSkipDialog = false
                editingSkip = null
            },
        )
    }

    if (showSkipModeDialog) {
        val canShift = RepeatSchedule.supportsShift(rule.type, rule.number)
        val options = if (canShift) {
            listOf(
                SkipMode.OMIT to stringResource(R.string.skip_mode_omit),
                SkipMode.SHIFT to stringResource(R.string.skip_mode_shift),
            )
        } else {
            listOf(SkipMode.OMIT to stringResource(R.string.skip_mode_omit))
        }
        ChoiceDialog(
            title = stringResource(R.string.skip_mode_label),
            options = options,
            selected = RepeatSchedule.effectiveSkipMode(rule),
            onSelect = { value ->
                rule = rule.copy(skipMode = value)
                showSkipModeDialog = false
            },
            onDismiss = { showSkipModeDialog = false },
            description = stringResource(R.string.skip_mode_description),
            optionDescriptions = mapOf(
                SkipMode.OMIT to stringResource(R.string.skip_mode_omit_description),
                SkipMode.SHIFT to stringResource(R.string.skip_mode_shift_description),
            ),
        )
    }

    if (showTimePicker) {
        val current = editingTime
        TimeOfDayPickerDialog(
            initial = current ?: nextAvailableTime(rule.timesOfDay, anchor.toLocalTime()),
            headerDate = anchor.toLocalDate(),
            datePattern = datePattern,
            firstDayOfWeek = calendarFirstDay,
            onConfirm = { value ->
                rule = rule.copy(
                    timesOfDay = if (current == null) {
                        rule.timesOfDay + value
                    } else {
                        (rule.timesOfDay - current) + value
                    },
                )
                if (current != null && current == anchorChip) {
                    anchorChipTime = value.toString()
                }
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }

    if (confirmDiscard) {
        NotifsyDialog(
            title = stringResource(R.string.discard_changes_title),
            onDismiss = { confirmDiscard = false },
            confirmText = stringResource(R.string.action_keep_editing),
            onConfirm = { confirmDiscard = false },
            dismissText = stringResource(R.string.action_discard),
            onDismissButton = {
                confirmDiscard = false
                onBack()
            },
        ) {
            Text(
                stringResource(R.string.discard_changes_message),
                fontSize = 14.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

private enum class UntilPickerStep { DATE, TIME }

@Composable
private fun UntilPickerHost(
    open: MutableState<Boolean>,
    rule: Repetition,
    anchor: LocalDateTime,
    firstDayOfWeek: DayOfWeek,
    datePattern: String,
    onConfirm: (LocalDateTime) -> Unit,
) {
    if (!open.value) return
    val firstOccurrence = remember(anchor, rule) {
        RepeatSchedule.firstOccurrence(anchor, rule)
    }
    UntilDateTimePickerDialog(
        initialDate = rule.until?.toLocalDate() ?: firstOccurrence.toLocalDate(),
        initialTime = rule.until?.toLocalTime() ?: firstOccurrence.toLocalTime(),
        firstDayOfWeek = firstDayOfWeek,
        datePattern = datePattern,
        minDate = anchor.toLocalDate(),
        onConfirm = onConfirm,
        onDismiss = { open.value = false },
    )
}

@Composable
private fun UntilDateTimePickerDialog(
    initialDate: LocalDate,
    initialTime: LocalTime,
    firstDayOfWeek: DayOfWeek,
    datePattern: String,
    minDate: LocalDate,
    onConfirm: (LocalDateTime) -> Unit,
    onDismiss: () -> Unit,
    clock: Clock = SystemZoneClock,
) {
    val context = LocalContext.current
    val openedAt = remember { LocalDateTime.now(clock) }
    val anchorDate = remember { initialDate }
    val anchorTime = remember { initialTime }
    var step by remember { mutableStateOf(UntilPickerStep.DATE) }
    var date by remember { mutableStateOf(initialDate) }
    var time by remember { mutableStateOf(initialTime) }
    val hourFocus = remember { FocusRequester() }

    NotifsyDialog(
        title = when (step) {
            UntilPickerStep.DATE -> calendarTitle(
                context,
                date,
                time,
                datePattern,
                openedAt,
                firstDayOfWeek,
            )
            UntilPickerStep.TIME -> timeTitle(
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
        onConfirm = {
            when (step) {
                UntilPickerStep.DATE -> {
                    step = UntilPickerStep.TIME
                }
                UntilPickerStep.TIME -> onConfirm(LocalDateTime.of(date, time))
            }
        },
        imeAware = true,
        initialFocus = if (step == UntilPickerStep.TIME) hourFocus else null,
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                fadeIn(tween(180)).togetherWith(fadeOut(tween(120)))
            },
            label = "untilPickerStep",
        ) { current ->
            when (current) {
                UntilPickerStep.DATE -> CalendarPickerContent(
                    initialDate = anchorDate,
                    selected = date,
                    onSelect = { date = it },
                    firstDayOfWeek = firstDayOfWeek,
                    minDate = minDate,
                    clock = clock,
                )
                UntilPickerStep.TIME -> TimeOfDayPickerContent(
                    initial = anchorTime,
                    onTimeChange = { time = it },
                    hourFocus = hourFocus,
                )
            }
        }
    }
}

@Composable
private fun WeeklySection(
    rule: Repetition,
    anchor: LocalDateTime,
    onDayToggle: (DayOfWeek) -> Unit,
) {
    val ownWeekday = anchor.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    Column(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.repeat_days_label))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (offset in 0..6) {
                val day = rule.weekStart.plus(offset.toLong())
                DayChip(
                    day = day,
                    selected = day in rule.daysOfWeek,
                    onToggle = { onDayToggle(day) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        HintNote(
            stringResource(R.string.repeat_days_hint, ownWeekday),
            Modifier.padding(top = 8.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaySelectionSection(
    rule: Repetition,
    anchor: LocalDateTime,
    weekdayMode: Boolean,
    onToggleDay: (Int) -> Unit,
    onWeekdayMode: (Boolean) -> Unit,
    onTogglePosition: (Int) -> Unit,
    onWeekday: (DayOfWeek) -> Unit,
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.repeat_days_label))
        PillSelector(
            options = listOf(
                false to stringResource(R.string.repeat_days_of_month),
                true to stringResource(R.string.repeat_day_mode_weekday),
            ),
            selected = weekdayMode,
            onSelect = onWeekdayMode,
            chipPadding = PaddingValues(horizontal = 18.dp, vertical = 7.dp),
        )
        AnimatedContent(
            targetState = weekdayMode,
            transitionSpec = {
                (fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(120)))
                    .using(
                        SizeTransform(clip = true) { _, _ ->
                            tween(200, easing = FastOutSlowInEasing)
                        },
                    )
            },
            label = "monthDayMode",
            modifier = Modifier.fillMaxWidth(),
        ) { byWeekday ->
            if (byWeekday) {
                Column(Modifier.padding(top = 10.dp)) {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(
                            8.dp,
                            Alignment.CenterHorizontally,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            1 to stringResource(R.string.repeat_weekday_first),
                            2 to stringResource(R.string.repeat_weekday_second),
                            3 to stringResource(R.string.repeat_weekday_third),
                            4 to stringResource(R.string.repeat_weekday_fourth),
                            Repetition.LAST_WEEKDAY_OF_MONTH to stringResource(
                                R.string.repeat_weekday_last,
                            ),
                        ).forEach { (position, label) ->
                            ValueChip(
                                label = label,
                                selected = position in rule.weekdayPositions,
                                onToggle = { onTogglePosition(position) },
                                pill = true,
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (offset in 0..6) {
                            val day = rule.weekStart.plus(offset.toLong())
                            DayChip(
                                day = day,
                                selected = day in rule.weekdaysOfMonth,
                                onToggle = { onWeekday(day) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = rule.weekdaysOfMonth.isEmpty(),
                        enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                            fadeIn(tween(150)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                    ) {
                        HintNote(
                            stringResource(R.string.repeat_weekday_hint),
                            Modifier.padding(top = 8.dp),
                        )
                    }
                }
            } else {
                Column(Modifier.padding(top = 10.dp)) {
                    DayOfMonthGrid(selected = rule.daysOfMonth, onToggle = onToggleDay)
                    AnimatedVisibility(
                        visible = rule.daysOfMonth.isEmpty(),
                        enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                            fadeIn(tween(150)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                    ) {
                        HintNote(
                            stringResource(
                                R.string.repeat_days_of_month_hint,
                                DateTimeText.ordinal(context, anchor.dayOfMonth),
                            ),
                            Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YearlySection(
    rule: Repetition,
    anchor: LocalDateTime,
    weekdayMode: Boolean,
    onMonthToggle: (Month) -> Unit,
    onToggleDay: (Int) -> Unit,
    onWeekdayMode: (Boolean) -> Unit,
    onTogglePosition: (Int) -> Unit,
    onWeekday: (DayOfWeek) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.repeat_months_label))
        MonthGrid(selected = rule.months, onToggle = onMonthToggle)
        AnimatedVisibility(
            visible = rule.months.isEmpty(),
            enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                fadeIn(tween(150)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
        ) {
            HintNote(
                stringResource(
                    R.string.repeat_months_hint,
                    anchor.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()),
                ),
                Modifier.padding(top = 8.dp),
            )
        }
        DaySelectionSection(
            rule = rule,
            anchor = anchor,
            weekdayMode = weekdayMode,
            onToggleDay = onToggleDay,
            onWeekdayMode = onWeekdayMode,
            onTogglePosition = onTogglePosition,
            onWeekday = onWeekday,
        )
    }
}

@Composable
internal fun MonthGrid(selected: Set<Month>, onToggle: (Month) -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 384.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Month.values().toList().chunked(4).forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    row.forEach { month ->
                        ValueChip(
                            label = month.getDisplayName(
                                TextStyle.SHORT_STANDALONE,
                                Locale.getDefault(),
                            ),
                            selected = month in selected,
                            onToggle = { onToggle(month) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(4 - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun DayOfMonthGrid(
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    compact: Boolean = false,
) {
    val days = (1..31).toList() + Repetition.LAST_DAY_OF_MONTH
    val lastDayWeight = if (compact) 3f else 2f
    val spacing = if (compact) 4.dp else 6.dp
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 384.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            days.chunked(7).forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    row.forEach { day ->
                        val lastDay = day == Repetition.LAST_DAY_OF_MONTH
                        ValueChip(
                            label = if (lastDay) {
                                stringResource(R.string.last_day)
                            } else {
                                day.toString()
                            },
                            selected = if (lastDay) {
                                Repetition.LAST_DAY_OF_MONTH in selected
                            } else {
                                day in selected
                            },
                            onToggle = { onToggle(day) },
                            modifier = Modifier.weight(if (lastDay) lastDayWeight else 1f),
                            compact = compact,
                        )
                    }
                    val units = row.size + if (Repetition.LAST_DAY_OF_MONTH in row) {
                        (lastDayWeight - 1f).toInt()
                    } else {
                        0
                    }
                    repeat(7 - units) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimesSection(
    times: Set<LocalTime>,
    anchorTime: LocalTime,
    onAdd: () -> Unit,
    onEdit: (LocalTime) -> Unit,
    onDelete: (LocalTime) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.repeat_times_label))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                8.dp,
                Alignment.CenterHorizontally,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val removable = times.size > 1
            times.sorted().forEach { time ->
                key(time) {
                    TimeChip(
                        time = time,
                        isAnchor = time == anchorTime,
                        onClick = { onEdit(time) },
                        onRemove = if (removable) { { onDelete(time) } } else null,
                    )
                }
            }
            AddChip(stringResource(R.string.action_add), onAdd)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkipSection(
    skips: List<SkipCondition>,
    skipMode: SkipMode,
    canShift: Boolean,
    anchorSkipped: Boolean,
    weekStart: DayOfWeek,
    datePattern: String,
    onAdd: () -> Unit,
    onEdit: (SkipCondition) -> Unit,
    onRemove: (SkipCondition) -> Unit,
    onModeClick: () -> Unit,
) {
    val context = LocalContext.current
    val effectiveMode = if (canShift) skipMode else SkipMode.OMIT
    Column(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.skip_section))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                8.dp,
                Alignment.CenterHorizontally,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            skips.forEach { condition ->
                val label = DateTimeText.skipLabel(
                    context,
                    condition,
                    weekStart,
                    datePattern,
                )
                key(condition) {
                    RemovableChip(
                        label = label,
                        onClick = { onEdit(condition) },
                        removable = true,
                        onRemove = { onRemove(condition) },
                        removeDescription = stringResource(R.string.action_remove, label),
                    )
                }
            }
            if (skips.size < SkipCodec.MAX_SKIPS) {
                AddChip(stringResource(R.string.action_add), onAdd)
            }
        }
        if (skips.isNotEmpty()) {
            SettingGroup(Modifier.padding(top = 10.dp)) {
                SettingRow(
                    title = stringResource(R.string.skip_mode_label),
                    summary = stringResource(
                        if (effectiveMode == SkipMode.SHIFT) {
                            R.string.skip_mode_shift
                        } else {
                            R.string.skip_mode_omit
                        },
                    ),
                    icon = if (effectiveMode == SkipMode.SHIFT) {
                        R.drawable.ic_arrow_move
                    } else {
                        R.drawable.ic_chevrons_right
                    },
                    enabled = canShift,
                    onClick = if (canShift) onModeClick else null,
                )
            }
        }
        if (skips.isEmpty()) {
            HintNote(
                stringResource(R.string.skip_empty),
                Modifier.padding(top = 8.dp),
            )
        } else {
            if (skips.size >= 2) {
                HintNote(
                    stringResource(
                        if (effectiveMode == SkipMode.SHIFT) {
                            R.string.skip_any_hint_shift
                        } else {
                            R.string.skip_any_hint_omit
                        },
                    ),
                    Modifier.padding(top = 8.dp),
                )
            }
            if (anchorSkipped) {
                HintNote(
                    stringResource(R.string.skip_anchor_hint),
                    Modifier.padding(top = 8.dp),
                )
            }
            if (!canShift) {
                HintNote(
                    stringResource(R.string.skip_mode_shift_unavailable),
                    Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun EndsSection(
    rule: Repetition,
    datePattern: String,
    onUntilEnabledChange: (Boolean) -> Unit,
    onUntilClick: () -> Unit,
    onEndActionClick: () -> Unit,
) {
    val context = LocalContext.current
    val enabled = rule.until != null
    val shownUntil = rememberLastNonNull(rule.until)
    Column(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.overview_expiry))
        SettingGroup {
            SwitchSetting(
                title = stringResource(R.string.repeat_expiry),
                checked = enabled,
                onCheckedChange = onUntilEnabledChange,
                summary = stringResource(R.string.repeat_expiry_summary),
                icon = R.drawable.ic_calendar_expire,
            )
        }
        AnimatedVisibility(
            visible = enabled,
            enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                fadeIn(tween(150)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
        ) {
            Column(Modifier.padding(top = 10.dp)) {
                SettingGroup {
                    SettingRow(
                        title = stringResource(R.string.repeat_until),
                        summary = shownUntil?.let { until ->
                            context.getString(
                                R.string.time_at,
                                DateTimeText.date(until.toLocalDate(), datePattern),
                                DateTimeText.time(context, until.toLocalTime()),
                            )
                        },
                        icon = R.drawable.ic_calendar_clock,
                        onClick = onUntilClick,
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.repeat_end_action),
                        summary = stringResource(
                            if (rule.endAction == RepeatEndAction.DELETE) {
                                R.string.repeat_end_action_delete
                            } else {
                                R.string.repeat_end_action_archive
                            },
                        ),
                        icon = if (rule.endAction == RepeatEndAction.DELETE) {
                            R.drawable.ic_delete
                        } else {
                            R.drawable.ic_archive
                        },
                        onClick = onEndActionClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewSection(
    rule: Repetition,
    anchor: LocalDateTime,
    datePattern: String,
    invalidEnd: Boolean,
    count: Int,
    onShowMore: () -> Unit,
) {
    val context = LocalContext.current
    val previews = remember(anchor, rule, count) {
        RepeatSchedule.previewOccurrences(anchor, rule, count + 1)
    }
    val visible = previews.take(count)
    val moved = remember(anchor, rule, count) {
        previews.indices.map { index ->
            index > 0 && RepeatSchedule.shiftsNext(previews[index - 1], rule)
        }
    }
    val allSkipped = remember(anchor, rule, visible.size) {
        visible.size == 1 &&
            rule.skips.isNotEmpty() &&
            !RepeatSchedule.nextOccurrence(anchor, rule).isAfter(anchor) &&
            RepeatSchedule.nextOccurrence(anchor, rule.copy(skips = emptyList())) != anchor
    }
    val hasMore = previews.size > count && count < PREVIEW_LIMIT
    Column(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.repeat_preview))
        if (visible.isEmpty()) {
            Text(
                stringResource(R.string.repeat_preview_none),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            SettingGroup {
                visible.forEachIndexed { index, occurrence ->
                    if (index > 0) SettingDivider()
                    val isMoved = moved.getOrElse(index) { false }
                    SettingRow(
                        title = DateTimeText.dayDate(
                            context,
                            occurrence.toLocalDate(),
                            datePattern,
                        ),
                        titleIcon = if (isMoved) R.drawable.ic_arrow_move else null,
                        titleIconDescription = if (isMoved) {
                            stringResource(R.string.repeat_preview_moved)
                        } else {
                            null
                        },
                        modifier = Modifier.semantics(mergeDescendants = true) {},
                        leading = {
                            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    stringResource(R.string.repeat_preview_index, index + 1),
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = NotifsyTheme.colors.accent.copy(alpha = 0.6f),
                                )
                            }
                        },
                        trailing = {
                            Text(
                                DateTimeText.time(context, occurrence.toLocalTime()),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NotifsyTheme.colors.accent,
                            )
                        },
                        verticalPadding = 11.dp,
                    )
                }
            }
        }
        if (hasMore) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.repeat_show_more),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NotifsyTheme.colors.accent,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onShowMore,
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        if (visible.size == 1 && !invalidEnd) {
            Text(
                stringResource(
                    if (allSkipped) {
                        R.string.repeat_preview_all_skipped
                    } else {
                        R.string.repeat_preview_single
                    },
                ),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center,
                color = if (allSkipped) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        if (invalidEnd) {
            Text(
                stringResource(R.string.repeat_until_invalid),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
internal fun ValueChip(
    label: String,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    pill: Boolean = false,
    radio: Boolean = false,
    compact: Boolean = false,
) {
    Box(
        modifier.heightIn(
            min = when {
                pill -> 40.dp
                compact -> 36.dp
                else -> 44.dp
            },
        )
            .clip(
                if (pill) CircleShape else RoundedCornerShape(if (compact) 10.dp else 14.dp),
            )
            .background(
                if (selected) {
                    NotifsyTheme.colors.accent
                } else {
                    NotifsyTheme.colors.accent.copy(alpha = 18f / 255f)
                },
            )
            .then(
                if (radio) {
                    Modifier.selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = onToggle,
                    )
                } else {
                    Modifier.toggleable(
                        value = selected,
                        role = Role.Checkbox,
                        onValueChange = { onToggle() },
                    )
                },
            )
            .padding(
                horizontal = when {
                    pill -> 16.dp
                    compact -> 2.dp
                    else -> 10.dp
                },
                vertical = when {
                    pill -> 6.dp
                    compact -> 4.dp
                    else -> 10.dp
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = if (compact) 13.sp else 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.background
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

private fun Repetition.withDayOfMonth(day: Int): Repetition =
    copy(
        daysOfMonth = if (day in daysOfMonth) {
            daysOfMonth - day
        } else {
            daysOfMonth + day
        },
    )

private const val PREVIEW_STEP = 3
private const val PREVIEW_LIMIT = 99

internal val RepetitionSaver: Saver<Repetition, Any> = listSaver<Repetition, Any>(
    save = { rule ->
        listOf(
            rule.type.name,
            rule.number,
            rule.daysOfWeek.sortedBy { it.value }.joinToString(",") { it.value.toString() },
            rule.weekStart.name,
            rule.daysOfMonth.sortedWith(
                compareBy({ if (it == Repetition.LAST_DAY_OF_MONTH) 1 else 0 }, { it }),
            ).joinToString(","),
            rule.months.sortedBy { it.value }.joinToString(",") { it.name },
            rule.until?.toString().orEmpty(),
            rule.endAction.name,
            rule.timesOfDay.sorted().joinToString(",") { it.toString() },
            rule.weekdaysOfMonth.sortedBy { it.value }
                .joinToString(",") { it.name },
            rule.weekdayPositions.sortedWith(
                compareBy({ if (it == Repetition.LAST_WEEKDAY_OF_MONTH) 1 else 0 }, { it }),
            ).joinToString(","),
            rule.skipMode.name,
            SkipCodec.encode(rule.skips),
        )
    },
    restore = { values ->
        Repetition(
            type = RepetitionType.valueOf(values[0] as String),
            number = values[1] as Int,
            daysOfWeek = (values[2] as String).split(',')
                .mapNotNull { runCatching { DayOfWeek.of(it.trim().toInt()) }.getOrNull() }
                .toSet(),
            weekStart = DayOfWeek.valueOf(values[3] as String),
            daysOfMonth = (values[4] as String).split(',')
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it == Repetition.LAST_DAY_OF_MONTH || it in 1..31 }
                .toSet(),
            months = (values[5] as String).split(',')
                .mapNotNull { runCatching { Month.valueOf(it.trim()) }.getOrNull() }
                .toSet(),
            until = parseRepeatUntil(values[6] as String),
            endAction = RepeatEndAction.valueOf(values[7] as String),
            timesOfDay = (values.getOrNull(8) as? String).orEmpty().split(',')
                .mapNotNull { runCatching { LocalTime.parse(it.trim()) }.getOrNull() }
                .toSet(),
            weekdaysOfMonth = (values.getOrNull(9) as? String).orEmpty().split(',')
                .mapNotNull { runCatching { DayOfWeek.valueOf(it.trim()) }.getOrNull() }
                .toSet(),
            weekdayPositions = (values.getOrNull(10) as? String).orEmpty().split(',')
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it == Repetition.LAST_WEEKDAY_OF_MONTH || it in 1..4 }
                .toSet()
                .ifEmpty { setOf(1) },
            skipMode = (values.getOrNull(11) as? String)
                ?.let { runCatching { SkipMode.valueOf(it) }.getOrNull() }
                ?: SkipMode.OMIT,
            skips = SkipCodec.decode(values.getOrNull(12) as? String),
        )
    },
)

private fun parseRepeatUntil(value: String): LocalDateTime? =
    value.takeIf(String::isNotEmpty)?.let {
        runCatching { LocalDateTime.parse(it) }.getOrNull()
            ?: runCatching { LocalDate.parse(it).atTime(LocalTime.MAX) }.getOrNull()
    }

private fun nextAvailableTime(times: Set<LocalTime>, start: LocalTime): LocalTime {
    var candidate = times.maxOrNull()?.plusMinutes(30) ?: start
    var attempts = 0
    while (candidate in times && attempts < 48) {
        candidate = candidate.plusMinutes(30)
        attempts += 1
    }
    return candidate
}


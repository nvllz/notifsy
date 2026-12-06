package com.nvllz.notifsy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.DateTimeText
import com.nvllz.notifsy.util.SystemZoneClock
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val durationPart = Regex("""(\d+)\s*([dhms])""")
private const val MAX_DURATION_SECONDS = 10L * 365 * 24 * 60 * 60

@Composable
fun TimePickerDialog(
    initialDate: LocalDate,
    datePattern: String,
    firstDayOfWeek: DayOfWeek,
    onConfirm: (LocalDateTime) -> Unit,
    onDismiss: () -> Unit,
    clock: Clock = SystemZoneClock,
    is24Hour: Boolean = true,
    initialTime: LocalTime? = null,
) {
    val context = LocalContext.current
    val openedAt = remember { LocalDateTime.now(clock) }
    val today = remember { openedAt.toLocalDate() }
    val initialClock = remember(initialTime) { initialTime ?: openedAt.toLocalTime() }
    val chipsAvailable = initialDate == today
    val hourFocus = remember { FocusRequester() }
    var selected by remember { mutableStateOf(LocalDateTime.of(initialDate, initialClock)) }
    var valid by remember { mutableStateOf(true) }

    NotifsyDialog(
        title = stringResource(
            R.string.dialog_time_header,
            DateTimeText.relative(
                context,
                selected,
                datePattern,
                openedAt,
                weekStartsOn = firstDayOfWeek,
            ),
        ),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.ok),
        confirmEnabled = valid,
        onConfirm = { onConfirm(selected) },
        keyboardOnOpen = true,
        initialFocus = hourFocus,
    ) {
        TimePickerBody(
            initialDate = initialDate,
            initialTime = initialClock,
            is24Hour = is24Hour,
            clock = clock,
            chipsAvailable = chipsAvailable,
            hourFocus = hourFocus,
            onSelectedChange = { selected = it },
            onValidityChange = { valid = it },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimePickerBody(
    initialDate: LocalDate,
    initialTime: LocalTime,
    is24Hour: Boolean,
    clock: Clock,
    chipsAvailable: Boolean,
    hourFocus: FocusRequester,
    onSelectedChange: (LocalDateTime) -> Unit,
    onValidityChange: (Boolean) -> Unit = {},
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val maxContentHeight = (LocalConfiguration.current.screenHeightDp - 180)
        .coerceIn(160, 420).dp
    val amLabel = remember {
        LocalTime.of(9, 0).format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))
    }
    val pmLabel = remember {
        LocalTime.of(15, 0).format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))
    }
    var targetDate by remember { mutableStateOf(initialDate) }
    var hour24 by remember { mutableIntStateOf(initialTime.hour) }
    var minute by remember { mutableIntStateOf(initialTime.minute) }
    var second by remember { mutableIntStateOf(initialTime.second) }
    var hourText by remember { mutableStateOf(timeText(displayHour(initialTime.hour, is24Hour))) }
    var minuteText by remember { mutableStateOf(timeText(initialTime.minute)) }
    var hourFocused by remember { mutableStateOf(false) }
    var minuteFocused by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf("") }
    val minuteFocus = remember { FocusRequester() }
    val customFocus = remember { FocusRequester() }
    val customDuration = parseDuration(customText)
    val selected = LocalDateTime.of(targetDate, LocalTime.of(hour24, minute, second))

    fun setTime(target: LocalDateTime) {
        targetDate = target.toLocalDate()
        hour24 = target.hour
        minute = target.minute
        second = target.second
        hourText = timeText(displayHour(hour24, is24Hour))
        minuteText = timeText(minute)
    }

    fun currentSelected(): LocalDateTime =
        LocalDateTime.of(targetDate, LocalTime.of(hour24, minute, second))

    fun applyAdd(duration: Duration, focus: FocusRequester) {
        val now = LocalDateTime.now(clock).withNano(0)
        val selectedNow = currentSelected()
        val start = if (
            selectedNow.truncatedTo(ChronoUnit.MINUTES) <
            now.truncatedTo(ChronoUnit.MINUTES)
        ) {
            now
        } else {
            selectedNow
        }
        customText = ""
        setTime(start.plus(duration))
        focus.requestFocus()
    }

    fun applySubtract(duration: Duration) {
        val nowMinute = LocalDateTime.now(clock)
            .withNano(0)
            .truncatedTo(ChronoUnit.MINUTES)
        val target = currentSelected().minus(duration)
        if (target.truncatedTo(ChronoUnit.MINUTES) < nowMinute) return
        customText = ""
        setTime(target)
    }

    fun fromNow(duration: Duration): LocalDateTime =
        LocalDateTime.now(clock).withNano(0).plus(duration)

    fun onHourInput(value: TextFieldValue) {
        val digits = value.text.filter { it.isDigit() }
        val current = hourText.text.filter { it.isDigit() }
        if (digits == current) {
            if (hourText.selection != TextRange(hourText.text.length)) {
                hourText = hourText.copy(selection = TextRange(hourText.text.length))
            }
            return
        }
        second = 0
        if (digits.isEmpty()) {
            hourText = TextFieldValue("", TextRange(0))
            return
        }
        val typed = if (digits.length > 2) digits.last().toString() else digits
        val raw = typed.toInt()
        val max = if (is24Hour) 23 else 12
        val entered = raw.coerceAtMost(max)
        hour24 = when {
            is24Hour -> entered
            hour24 >= 12 -> (entered % 12) + 12
            else -> entered % 12
        }
        val shown = if (raw == entered) typed else entered.toString()
        hourText = TextFieldValue(shown, TextRange(shown.length))
        if (typed.length == 2) minuteFocus.requestFocus()
    }

    fun onMinuteInput(value: TextFieldValue) {
        val digits = value.text.filter { it.isDigit() }
        val current = minuteText.text.filter { it.isDigit() }
        if (digits == current) {
            if (minuteText.selection != TextRange(minuteText.text.length)) {
                minuteText = minuteText.copy(selection = TextRange(minuteText.text.length))
            }
            return
        }
        second = 0
        if (digits.isEmpty()) {
            minuteText = TextFieldValue("", TextRange(0))
            return
        }
        val typed = if (digits.length > 2) digits.last().toString() else digits
        val raw = typed.toInt()
        val entered = raw.coerceAtMost(59)
        minute = entered
        val shown = if (raw == entered) typed else entered.toString()
        minuteText = TextFieldValue(shown, TextRange(shown.length))
    }

    fun togglePeriod() {
        second = 0
        hour24 = (hour24 + 12) % 24
        hourText = timeText(displayHour(hour24, is24Hour))
    }

    LaunchedEffect(selected) {
        onSelectedChange(selected)
    }

    LaunchedEffect(hourFocused) {
        if (hourFocused) {
            hourText = hourText.copy(selection = TextRange(hourText.text.length))
        } else {
            hourText = timeText(displayHour(hour24, is24Hour))
        }
    }

    LaunchedEffect(minuteFocused) {
        if (minuteFocused) {
            minuteText = minuteText.copy(selection = TextRange(minuteText.text.length))
        } else {
            minuteText = timeText(minute)
        }
    }

    LaunchedEffect(expanded, customText) {
        onValidityChange(!expanded || customText.isBlank() || customDuration != null)
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            repeat(3) {
                withFrameNanos { }
                if (runCatching { customFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            }
        }
    }

    Column(Modifier.heightIn(max = maxContentHeight).verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeField(
                value = hourText,
                onValueChange = ::onHourInput,
                selected = hourFocused,
                fieldDescription = stringResource(R.string.time_field_hour),
                focusRequester = hourFocus,
                onFocus = { hourFocused = it },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(onNext = { minuteFocus.requestFocus() }),
            )
            Text(
                ":",
                fontSize = 32.sp,
                fontWeight = FontWeight.SemiBold,
                color = NotifsyTheme.colors.accent,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            TimeField(
                value = minuteText,
                onValueChange = ::onMinuteInput,
                selected = minuteFocused,
                fieldDescription = stringResource(R.string.time_field_minute),
                focusRequester = minuteFocus,
                onFocus = { minuteFocused = it },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
            )
            if (!is24Hour) {
                Spacer(Modifier.width(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PeriodChip(amLabel, selected = hour24 < 12) {
                        if (hour24 >= 12) togglePeriod()
                    }
                    PeriodChip(pmLabel, selected = hour24 >= 12) {
                        if (hour24 < 12) togglePeriod()
                    }
                }
            }
        }
        if (chipsAvailable) {
            Spacer(Modifier.height(20.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    8.dp,
                    Alignment.CenterHorizontally,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickDurationChip(
                    label = stringResource(R.string.time_chip_1m),
                    onClick = { applyAdd(Duration.ofMinutes(1), minuteFocus) },
                    onLongClick = { applySubtract(Duration.ofMinutes(1)) },
                )
                QuickDurationChip(
                    label = stringResource(R.string.time_chip_5m),
                    onClick = { applyAdd(Duration.ofMinutes(5), minuteFocus) },
                    onLongClick = { applySubtract(Duration.ofMinutes(5)) },
                )
                QuickDurationChip(
                    label = stringResource(R.string.time_chip_1h),
                    onClick = { applyAdd(Duration.ofHours(1), hourFocus) },
                    onLongClick = { applySubtract(Duration.ofHours(1)) },
                )
                if (!expanded) {
                    QuickDurationChip(
                        label = stringResource(R.string.time_chip_custom),
                        description = stringResource(R.string.time_chip_custom_description),
                        onClick = { expanded = true },
                    )
                }
            }
            if (expanded) {
                Spacer(Modifier.height(18.dp))
                Text(
                    stringResource(R.string.time_duration_label),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NotifsyTheme.colors.accent,
                )
                Spacer(Modifier.height(6.dp))
                FormTextField(
                    value = customText,
                    onValueChange = { text ->
                        customText = text
                        parseDuration(text)?.let { duration -> setTime(fromNow(duration)) }
                    },
                    placeholder = stringResource(R.string.time_duration_placeholder),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    focusRequester = customFocus,
                )
                if (customText.isNotBlank() && customDuration == null) {
                    Text(
                        stringResource(R.string.time_duration_invalid),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun TimeField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    selected: Boolean,
    fieldDescription: String,
    focusRequester: FocusRequester,
    onFocus: (Boolean) -> Unit,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
) {
    val background by animateColorAsState(
        targetValue = if (selected) NotifsyTheme.colors.accent else NotifsyTheme.colors.muted,
        animationSpec = tween(160),
        label = "timeFieldBackground",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            NotifsyTheme.colors.background
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(160),
        label = "timeFieldContent",
    )
    Box(
        Modifier.size(width = 96.dp, height = 76.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxSize()
                .onFocusChanged { onFocus(it.isFocused) }
                .focusRequester(focusRequester)
                .semantics { contentDescription = fieldDescription },
            textStyle = TextStyle(
                fontSize = 36.sp,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                textAlign = TextAlign.Center,
            ),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = true,
            cursorBrush = SolidColor(contentColor),
            decorationBox = { innerTextField ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    innerTextField()
                }
            },
        )
    }
}

@Composable
internal fun PeriodChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) NotifsyTheme.colors.accent else NotifsyTheme.colors.muted,
        animationSpec = tween(160),
        label = "periodChipContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            NotifsyTheme.colors.background
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(160),
        label = "periodChipContent",
    )
    Text(
        label,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = contentColor,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickDurationChip(
    label: String,
    description: String? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val semanticsModifier = if (description != null) {
        Modifier.clearAndSetSemantics { contentDescription = description }
    } else {
        Modifier
    }
    Text(
        text = label,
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
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .then(semanticsModifier),
    )
}

internal fun displayHour(hour24: Int, is24Hour: Boolean): Int =
    if (is24Hour) hour24 else (hour24 % 12).let { if (it == 0) 12 else it }

internal fun timeText(value: Int): TextFieldValue {
    val text = value.toString().padStart(2, '0')
    return TextFieldValue(text, TextRange(text.length))
}

private fun parseDuration(text: String): Duration? {
    val value = text.trim().lowercase(Locale.ROOT)
    if (value.isEmpty()) return null
    if (value.all { it.isDigit() }) {
        val minutes = value.toLongOrNull() ?: return null
        if (minutes <= 0 || minutes > MAX_DURATION_SECONDS / 60) return null
        return Duration.ofMinutes(minutes)
    }
    var index = 0
    var seconds = 0L
    while (index < value.length) {
        val match = durationPart.find(value, index) ?: return null
        if (value.substring(index, match.range.first).isNotBlank()) return null
        val amount = match.groupValues[1].toLongOrNull() ?: return null
        val unitSeconds = when (match.groupValues[2]) {
            "d" -> 86_400L
            "h" -> 3_600L
            "m" -> 60L
            "s" -> 1L
            else -> return null
        }
        if (amount <= 0 || amount > MAX_DURATION_SECONDS / unitSeconds) return null
        seconds += amount * unitSeconds
        if (seconds > MAX_DURATION_SECONDS) return null
        index = match.range.last + 1
    }
    return if (seconds > 0) Duration.ofSeconds(seconds) else null
}

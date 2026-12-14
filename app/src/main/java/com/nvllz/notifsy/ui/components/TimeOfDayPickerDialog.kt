package com.nvllz.notifsy.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.SystemZoneClock
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TimeOfDayPickerDialog(
    initial: LocalTime,
    headerDate: LocalDate,
    datePattern: String,
    firstDayOfWeek: DayOfWeek,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
    keyboardOnOpen: Boolean = true,
    clock: Clock = SystemZoneClock,
) {
    val context = LocalContext.current
    val openedAt = remember { LocalDateTime.now(clock) }
    var selected by remember { mutableStateOf(initial) }
    val hourFocus = remember { FocusRequester() }

    NotifsyDialog(
        title = timeTitle(
            context,
            headerDate,
            selected,
            datePattern,
            openedAt,
            firstDayOfWeek,
        ),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.ok),
        onConfirm = { onConfirm(selected) },
        imeAware = true,
        keyboardOnOpen = keyboardOnOpen,
        initialFocus = if (keyboardOnOpen) hourFocus else null,
    ) {
        TimeOfDayPickerContent(
            initial = initial,
            onTimeChange = { selected = it },
            hourFocus = hourFocus,
        )
    }
}

@Composable
internal fun TimeOfDayPickerContent(
    initial: LocalTime,
    onTimeChange: (LocalTime) -> Unit,
    hourFocus: FocusRequester,
    onDone: ((LocalTime) -> Unit)? = null,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val is24Hour = rememberIs24HourFormat()
    val amLabel = remember {
        LocalTime.of(9, 0).format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))
    }
    val pmLabel = remember {
        LocalTime.of(15, 0).format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))
    }
    var hour24 by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }
    var hourText by remember { mutableStateOf(timeText(displayHour(initial.hour, is24Hour))) }
    var minuteText by remember { mutableStateOf(timeText(initial.minute)) }
    var hourFocused by remember { mutableStateOf(false) }
    var minuteFocused by remember { mutableStateOf(false) }
    val minuteFocus = remember { FocusRequester() }

    fun onHourInput(value: TextFieldValue) {
        val digits = value.text.filter { it.isDigit() }
        val current = hourText.text.filter { it.isDigit() }
        if (digits == current) {
            if (hourText.selection != TextRange(hourText.text.length)) {
                hourText = hourText.copy(selection = TextRange(hourText.text.length))
            }
            return
        }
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
        hour24 = (hour24 + 12) % 24
        hourText = timeText(displayHour(hour24, is24Hour))
    }

    LaunchedEffect(hour24, minute) {
        onTimeChange(LocalTime.of(hour24, minute))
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
            keyboardActions = KeyboardActions(
                onDone = {
                    if (onDone != null) onDone(LocalTime.of(hour24, minute)) else keyboard?.hide()
                },
            ),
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
}

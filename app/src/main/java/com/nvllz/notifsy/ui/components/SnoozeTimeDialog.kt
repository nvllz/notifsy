package com.nvllz.notifsy.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import com.nvllz.notifsy.R
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

@Composable
fun SnoozeTimeDialog(
    initial: LocalTime,
    onConfirm: (LocalDateTime) -> Unit,
    onDismiss: () -> Unit,
    animateIn: Boolean = true,
) {
    val openedAt = remember { LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES) }
    val start = remember { initial.truncatedTo(ChronoUnit.MINUTES) }
    var selected by remember { mutableStateOf(start) }
    val currentMinute = openedAt.toLocalTime()
    val canConfirm = selected.truncatedTo(ChronoUnit.MINUTES) != currentMinute
    val hourFocus = remember { FocusRequester() }

    fun confirm(time: LocalTime) {
        val chosenTime = time.truncatedTo(ChronoUnit.MINUTES)
        val now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
        if (chosenTime == now.toLocalTime()) return
        val date = if (chosenTime.isAfter(now.toLocalTime())) {
            now.toLocalDate()
        } else {
            now.toLocalDate().plusDays(1)
        }
        onConfirm(LocalDateTime.of(date, chosenTime))
    }

    NotifsyDialog(
        title = stringResource(R.string.overview_snoozed_until),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.ok),
        onConfirm = { confirm(selected) },
        confirmEnabled = canConfirm,
        keyboardOnOpen = true,
        initialFocus = hourFocus,
        animateIn = animateIn,
    ) {
        TimeOfDayPickerContent(
            initial = start,
            onTimeChange = { selected = it },
            hourFocus = hourFocus,
            onDone = { time -> confirm(time) },
        )
    }
}

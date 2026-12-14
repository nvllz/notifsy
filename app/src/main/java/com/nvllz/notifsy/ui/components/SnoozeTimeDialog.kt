package com.nvllz.notifsy.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import com.nvllz.notifsy.R
import java.time.LocalTime

@Composable
fun SnoozeTimeDialog(
    initial: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val start = remember { initial }
    var selected by remember { mutableStateOf(start) }
    val hourFocus = remember { FocusRequester() }
    NotifsyDialog(
        title = stringResource(R.string.overview_snoozed_until),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.ok),
        onConfirm = { onConfirm(selected) },
        keyboardOnOpen = true,
        initialFocus = hourFocus,
    ) {
        TimeOfDayPickerContent(
            initial = start,
            onTimeChange = { selected = it },
            hourFocus = hourFocus,
            onDone = onConfirm,
        )
    }
}

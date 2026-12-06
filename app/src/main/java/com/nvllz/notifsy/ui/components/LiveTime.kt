package com.nvllz.notifsy.ui.components

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

private const val REFRESH_INTERVAL_MILLIS = 30_000L

@Composable
fun rememberRelativeNow(): State<LocalDateTime> {
    val now = remember { mutableStateOf(LocalDateTime.now()) }
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(Unit) {
        now.value = LocalDateTime.now()
        val job = scope.launch {
            while (true) {
                delay(REFRESH_INTERVAL_MILLIS)
                now.value = LocalDateTime.now()
            }
        }
        onPauseOrDispose { job.cancel() }
    }
    return now
}

@Composable
fun rememberIs24HourFormat(): Boolean {
    val context = LocalContext.current
    var is24Hour by remember { mutableStateOf(DateFormat.is24HourFormat(context)) }
    LifecycleResumeEffect(Unit) {
        is24Hour = DateFormat.is24HourFormat(context)
        onPauseOrDispose { }
    }
    return is24Hour
}

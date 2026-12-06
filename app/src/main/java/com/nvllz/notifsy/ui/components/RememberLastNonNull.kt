package com.nvllz.notifsy.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember

@Composable
internal fun <T : Any> rememberLastNonNull(value: T?): T? {
    val holder = remember { LastNonNullHolder<T>(value) }
    if (value != null && holder.value != value) {
        SideEffect { holder.value = value }
    }
    return value ?: holder.value
}

private class LastNonNullHolder<T : Any>(var value: T?)

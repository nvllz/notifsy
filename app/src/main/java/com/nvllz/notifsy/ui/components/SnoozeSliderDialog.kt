package com.nvllz.notifsy.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.DateTimeText
import kotlin.math.abs
import kotlin.math.roundToInt

private const val FINE_MAX_MINUTES = 120
private const val FINE_SPAN = 0.62f
private val coarseMinutes = listOf(120, 240, 360, 480, 720, 1440)

private fun positionOf(minutes: Int): Float = when {
    minutes <= FINE_MAX_MINUTES ->
        minutes.coerceAtLeast(0) / FINE_MAX_MINUTES.toFloat() * FINE_SPAN
    else -> {
        val index = coarseMinutes.indices.minByOrNull { abs(coarseMinutes[it] - minutes) } ?: 0
        FINE_SPAN + (1f - FINE_SPAN) * index / coarseMinutes.lastIndex
    }
}

private fun minutesAt(position: Float): Int = if (position <= FINE_SPAN) {
    (position / FINE_SPAN * FINE_MAX_MINUTES).roundToInt().coerceIn(0, FINE_MAX_MINUTES)
} else {
    val index = ((position - FINE_SPAN) / (1f - FINE_SPAN) * coarseMinutes.lastIndex)
        .roundToInt()
        .coerceIn(0, coarseMinutes.lastIndex)
    coarseMinutes[index]
}

@Composable
fun SnoozeSliderDialog(
    defaultMinutes: Int,
    initialMinutes: Int?,
    onConfirm: (Int?) -> Unit,
    onDismiss: () -> Unit,
    allowDefault: Boolean = true,
) {
    val context = LocalContext.current
    val track = MaterialTheme.colorScheme.onSurface
    var minutes by remember(initialMinutes, allowDefault) {
        mutableIntStateOf(
            initialMinutes ?: if (allowDefault) 0 else defaultMinutes,
        )
    }
    val summary = if (minutes == 0) {
        stringResource(
            R.string.snooze_default,
            DateTimeText.snoozeDuration(context, defaultMinutes),
        )
    } else {
        DateTimeText.snoozeDuration(context, minutes)
    }
    val startLabel = if (allowDefault) {
        stringResource(R.string.snooze_slider_default)
    } else {
        DateTimeText.snoozeDuration(context, 1)
    }

    NotifsyDialog(
        title = stringResource(R.string.setting_snooze_duration),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.ok),
        onConfirm = { onConfirm(minutes.takeIf { it > 0 }) },
        dismissText = stringResource(R.string.cancel),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                summary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = NotifsyTheme.colors.accent,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Slider(
                value = positionOf(minutes),
                onValueChange = { position ->
                    minutes = minutesAt(position).coerceAtLeast(if (allowDefault) 0 else 1)
                },
                valueRange = 0f..1f,
                modifier = Modifier.semantics { stateDescription = summary },
                colors = SliderDefaults.colors(
                    thumbColor = track,
                    activeTrackColor = track,
                    inactiveTrackColor = track.copy(alpha = 0.12f),
                    activeTickColor = track.copy(alpha = 0.30f),
                    inactiveTickColor = track.copy(alpha = 0.12f),
                ),
            )
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Text(
                    startLabel,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(R.string.snooze_slider_max),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
            }
        }
    }
}

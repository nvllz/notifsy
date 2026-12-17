package com.nvllz.notifsy.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.RealertPreset
import com.nvllz.notifsy.data.ScheduledAlert
import com.nvllz.notifsy.data.Urgency
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import kotlin.math.roundToInt

private enum class UrgentIntervalUnit(val minutes: Int) {
    MINUTES(1),
    HOURS(60),
}

@Composable
fun UrgentScreen(
    initial: Urgency,
    onDone: (Urgency) -> Unit,
    onBack: () -> Unit,
) {
    RealertConfigDialog(
        title = stringResource(R.string.urgent_title),
        initialIntervalMinutes = initial.intervalMinutes,
        initialMaxRealerts = initial.maxRealerts,
        initialSoundMode = initial.soundMode,
        allowFollowStyle = false,
        onDone = { intervalMinutes, maxRealerts, soundMode ->
            onDone(
                Urgency(
                    intervalMinutes = intervalMinutes,
                    maxRealerts = maxRealerts,
                    soundMode = soundMode ?: initial.soundMode,
                ),
            )
        },
        onBack = onBack,
    )
}

@Composable
fun RealertPresetDialog(
    initial: RealertPreset,
    onDone: (RealertPreset) -> Unit,
    onBack: () -> Unit,
) {
    RealertConfigDialog(
        title = stringResource(R.string.setting_default_realert),
        initialIntervalMinutes = initial.intervalMinutes,
        initialMaxRealerts = initial.maxRealerts,
        initialSoundMode = initial.soundMode,
        allowFollowStyle = true,
        onDone = { intervalMinutes, maxRealerts, soundMode ->
            onDone(RealertPreset(intervalMinutes, maxRealerts, soundMode))
        },
        onBack = onBack,
    )
}

@Composable
private fun RealertConfigDialog(
    title: String,
    initialIntervalMinutes: Int,
    initialMaxRealerts: Int,
    initialSoundMode: ScheduledAlert?,
    allowFollowStyle: Boolean,
    onDone: (intervalMinutes: Int, maxRealerts: Int, soundMode: ScheduledAlert?) -> Unit,
    onBack: () -> Unit,
) {
    val initialUnit = if (
        initialIntervalMinutes >= 60 && initialIntervalMinutes % 60 == 0
    ) {
        UrgentIntervalUnit.HOURS
    } else {
        UrgentIntervalUnit.MINUTES
    }
    var unitName by rememberSaveable { mutableStateOf(initialUnit.name) }
    var amountText by rememberSaveable {
        mutableStateOf(
            if (initialUnit == UrgentIntervalUnit.HOURS) {
                (initialIntervalMinutes / 60).toString()
            } else {
                initialIntervalMinutes.toString()
            },
        )
    }
    var maxRealerts by rememberSaveable { mutableIntStateOf(initialMaxRealerts) }
    var followStyle by rememberSaveable {
        mutableStateOf(allowFollowStyle && initialSoundMode == null)
    }
    var soundName by rememberSaveable {
        mutableStateOf((initialSoundMode ?: ScheduledAlert.RING_VIBRATE).name)
    }
    val unit = UrgentIntervalUnit.valueOf(unitName)
    val selectedSound = runCatching { ScheduledAlert.valueOf(soundName) }
        .getOrDefault(initialSoundMode ?: ScheduledAlert.RING_VIBRATE)
    val soundMode = if (allowFollowStyle && followStyle) null else selectedSound
    val amount = amountText.toIntOrNull()
    val intervalMinutes = amount?.times(unit.minutes)
    val intervalValid = intervalMinutes != null &&
        intervalMinutes in Urgency.MIN_INTERVAL_MINUTES..Urgency.MAX_INTERVAL_MINUTES
    val canDone = intervalValid
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val cancel: () -> Unit = {
        keyboard?.hide()
        focusManager.clearFocus()
        onBack()
    }
    val done: () -> Unit = {
        val validInterval = intervalMinutes
        if (canDone && validInterval != null) {
            keyboard?.hide()
            focusManager.clearFocus()
            onDone(validInterval, maxRealerts, soundMode)
        }
    }
    val quantity = amount ?: 0
    val unitOptions = listOf(
        UrgentIntervalUnit.MINUTES to
            pluralStringResource(R.plurals.repeat_unit_minutes, quantity),
        UrgentIntervalUnit.HOURS to
            pluralStringResource(R.plurals.repeat_unit_hours, quantity),
    )
    val unitLabel = unitOptions.first { it.first == unit }.second
    val ringLabel = stringResource(R.string.alert_ring_vibrate)
    val vibrateLabel = stringResource(R.string.alert_vibrate_only)
    val silentLabel = stringResource(R.string.alert_silent)
    val soundOptions = listOf(
        ScheduledAlert.RING_VIBRATE to ringLabel,
        ScheduledAlert.VIBRATE_ONLY to vibrateLabel,
        ScheduledAlert.SILENT to silentLabel,
    )
    val maxContentHeight = (LocalConfiguration.current.screenHeightDp - 180).dp
    val accent = NotifsyTheme.colors.accent

    NotifsyDialog(
        title = title,
        onDismiss = cancel,
        confirmText = stringResource(R.string.action_done),
        confirmEnabled = canDone,
        onConfirm = done,
        dismissText = stringResource(R.string.cancel),
        onDismissButton = cancel,
        imeAware = true,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .heightIn(max = maxContentHeight)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FormTextField(
                    value = amountText,
                    onValueChange = { value ->
                        amountText = value.filter(Char::isDigit).take(4)
                    },
                    prefix = stringResource(R.string.repeat_every),
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textAlign = TextAlign.Center,
                    moveCursorToEndOnFocus = true,
                )
                UnitDropdown(
                    label = unitLabel,
                    units = unitOptions,
                    selected = unit,
                    onSelect = { selected -> unitName = selected.name },
                    modifier = Modifier.width(124.dp),
                )
            }
            if (!intervalValid) {
                Text(
                    stringResource(R.string.urgent_interval_invalid),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                pluralStringResource(
                    R.plurals.urgent_realert_limit,
                    maxRealerts,
                    maxRealerts,
                ),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Slider(
                value = maxRealerts.toFloat(),
                onValueChange = { value ->
                    maxRealerts = value.roundToInt().coerceIn(
                        Urgency.MIN_MAX_REALERTS,
                        Urgency.MAX_MAX_REALERTS,
                    )
                },
                valueRange = Urgency.MIN_MAX_REALERTS.toFloat()..Urgency.MAX_MAX_REALERTS.toFloat(),
                steps = Urgency.MAX_MAX_REALERTS - Urgency.MIN_MAX_REALERTS - 1,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    activeTickColor = NotifsyTheme.colors.background,
                    inactiveTrackColor = accent.copy(alpha = 0.22f),
                    inactiveTickColor = accent.copy(alpha = 0.45f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            if (allowFollowStyle) {
                SwitchSetting(
                    title = stringResource(R.string.realert_follow_style),
                    summary = stringResource(R.string.realert_follow_style_summary),
                    checked = followStyle,
                    onCheckedChange = { followStyle = it },
                    horizontalPadding = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
                AnimatedVisibility(
                    visible = !followStyle,
                    enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                        fadeIn(tween(150)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                ) {
                    PillSelector(
                        options = soundOptions,
                        selected = selectedSound,
                        onSelect = { soundName = it.name },
                        iconOf = { it.iconRes },
                        chipPadding = PaddingValues(horizontal = 28.dp, vertical = 7.dp),
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            } else {
                PillSelector(
                    options = soundOptions,
                    selected = selectedSound,
                    onSelect = { soundName = it.name },
                    iconOf = { it.iconRes },
                    chipPadding = PaddingValues(horizontal = 28.dp, vertical = 7.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            HintNote(stringResource(R.string.urgent_screen_info))
        }
    }
}

internal fun urgentSummary(context: Context, urgency: Urgency): String =
    realertSummary(
        context = context,
        intervalMinutes = urgency.intervalMinutes,
        maxRealerts = urgency.maxRealerts,
        sound = soundLabel(context, urgency.soundMode),
    )

internal fun realertPresetSummary(context: Context, preset: RealertPreset): String =
    realertSummary(
        context = context,
        intervalMinutes = preset.intervalMinutes,
        maxRealerts = preset.maxRealerts,
        sound = preset.soundMode?.let { soundLabel(context, it) }
            ?: context.getString(R.string.realert_follow_style),
    )

private fun soundLabel(context: Context, soundMode: ScheduledAlert): String =
    context.getString(
        when (soundMode) {
            ScheduledAlert.RING_VIBRATE -> R.string.alert_ring_vibrate
            ScheduledAlert.VIBRATE_ONLY -> R.string.alert_vibrate_only
            ScheduledAlert.SILENT -> R.string.alert_silent
        },
    )

private fun realertSummary(
    context: Context,
    intervalMinutes: Int,
    maxRealerts: Int,
    sound: String,
): String {
    val interval = if (intervalMinutes >= 60 && intervalMinutes % 60 == 0) {
        val hours = intervalMinutes / 60
        context.resources.getQuantityString(
            R.plurals.urgent_every_hours,
            hours,
            hours,
        )
    } else {
        context.resources.getQuantityString(
            R.plurals.urgent_every_minutes,
            intervalMinutes,
            intervalMinutes,
        )
    }
    val limit = context.resources.getQuantityString(
        R.plurals.urgent_max_realerts,
        maxRealerts,
        maxRealerts,
    )
    return context.getString(R.string.urgent_summary_format, interval, limit, sound)
}

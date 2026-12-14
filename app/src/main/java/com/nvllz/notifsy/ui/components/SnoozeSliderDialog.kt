package com.nvllz.notifsy.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.util.DateTimeText
import java.util.Locale
import kotlinx.coroutines.flow.collectLatest

private const val MAX_SNOOZE_MINUTES = 1440
private val snoozePresets = listOf(60, 120, 240, 480, 1440)
private val snoozeDurationPart = Regex("""(\d+)\s*([hm])""")

private fun parseSnoozeMinutes(text: String): Int? {
    val value = text.trim().lowercase(Locale.ROOT)
    if (value.isEmpty()) return null
    if (value.all { it.isDigit() }) {
        return value.toIntOrNull()?.takeIf { it in 1..MAX_SNOOZE_MINUTES }
    }
    var index = 0
    var minutes = 0
    while (index < value.length) {
        val match = snoozeDurationPart.find(value, index) ?: return null
        if (value.substring(index, match.range.first).isNotBlank()) return null
        val amount = match.groupValues[1].toIntOrNull() ?: return null
        if (amount > MAX_SNOOZE_MINUTES) return null
        minutes += when (match.groupValues[2]) {
            "h" -> amount * 60
            "m" -> amount
            else -> return null
        }
        index = match.range.last + 1
    }
    return minutes.takeIf { it in 1..MAX_SNOOZE_MINUTES }
}

@Composable
fun SnoozeDialog(
    initialMinutes: Int?,
    onConfirm: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var askEachTime by remember(initialMinutes) { mutableStateOf(initialMinutes == null) }
    var minutes by remember(initialMinutes) { mutableStateOf(initialMinutes) }
    var customText by remember(initialMinutes) {
        mutableStateOf(
            initialMinutes?.takeIf { it !in snoozePresets }?.toString().orEmpty(),
        )
    }
    val presetOptions = remember(context) {
        snoozePresets.map { it to DateTimeText.snoozeDuration(context, it) }
    }
    val maxContentHeight = (LocalConfiguration.current.screenHeightDp - 180).dp
    val scrollState = rememberScrollState()
    val customInvalid = customText.isNotBlank() && parseSnoozeMinutes(customText) == null
    val errorVisible = !askEachTime && customInvalid

    LaunchedEffect(errorVisible) {
        if (errorVisible) {
            snapshotFlow { scrollState.maxValue }.collectLatest { max ->
                if (max > 0) scrollState.animateScrollTo(max)
            }
        }
    }

    NotifsyDialog(
        title = stringResource(R.string.setting_snooze_duration),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.ok),
        confirmEnabled = askEachTime || minutes != null,
        onConfirm = { onConfirm(if (askEachTime) null else minutes) },
        dismissText = stringResource(R.string.cancel),
        imeAware = true,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .heightIn(max = maxContentHeight)
                .verticalScroll(scrollState),
        ) {
            SwitchSetting(
                title = stringResource(R.string.snooze_ask_each_time),
                checked = askEachTime,
                onCheckedChange = { askEachTime = it },
            )
            Box(
                Modifier.fillMaxWidth()
                    .animateContentSize(tween(180))
                    .clipToBounds(),
            ) {
                AnimatedContent(
                    targetState = askEachTime,
                    modifier = Modifier.fillMaxWidth(),
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = fadeIn(tween(180)),
                            initialContentExit = fadeOut(tween(120)),
                            sizeTransform = null,
                        )
                    },
                    label = "snoozeAskEachTime",
                ) { asking ->
                    if (!asking) {
                        Column(Modifier.fillMaxWidth()) {
                            Spacer(Modifier.height(8.dp))
                            PillSelector(
                                options = presetOptions,
                                selected = minutes?.takeIf { it in snoozePresets },
                                onSelect = { value ->
                                    minutes = value
                                    customText = ""
                                },
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                stringResource(R.string.snooze_custom_label),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            )
                            Spacer(Modifier.height(6.dp))
                            FormTextField(
                                value = customText,
                                onValueChange = { text ->
                                    customText = text
                                    minutes = parseSnoozeMinutes(text)
                                },
                                placeholder = stringResource(R.string.snooze_custom_placeholder),
                            )
                            if (customInvalid) {
                                Text(
                                    stringResource(R.string.snooze_custom_invalid),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.nvllz.notifsy.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.data.ScheduledAlert
import com.nvllz.notifsy.ui.components.ChoiceDialog
import com.nvllz.notifsy.ui.components.DefaultColorDialog
import com.nvllz.notifsy.ui.components.IconDialog
import com.nvllz.notifsy.ui.components.RealertPresetDialog
import com.nvllz.notifsy.ui.components.ScreenHeader
import com.nvllz.notifsy.ui.components.SettingDivider
import com.nvllz.notifsy.ui.components.SettingGroup
import com.nvllz.notifsy.ui.components.SettingRow
import com.nvllz.notifsy.ui.components.SnoozeDialog
import com.nvllz.notifsy.ui.components.SwitchSetting
import com.nvllz.notifsy.ui.components.realertPresetSummary
import com.nvllz.notifsy.util.AppPreferences
import com.nvllz.notifsy.util.DateTimeText
import kotlinx.coroutines.launch

@Composable
fun ReminderDefaultsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initialDefaults = remember { AppPreferences.newReminderDefaults() }

    val storedSnooze by remember { AppPreferences.snoozeMinutesFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.snoozeMinutes })
    val storedAlertStyle by remember { AppPreferences.defaultAlertStyleFlow() }
        .collectAsStateWithLifecycle(initialValue = initialDefaults.alertStyle)
    val storedDismissible by remember { AppPreferences.defaultDismissibleFlow() }
        .collectAsStateWithLifecycle(initialValue = initialDefaults.dismissible)
    val storedTemporary by remember { AppPreferences.defaultTemporaryFlow() }
        .collectAsStateWithLifecycle(initialValue = initialDefaults.temporary)
    val storedRandomColor by remember { AppPreferences.defaultRandomColorFlow() }
        .collectAsStateWithLifecycle(initialValue = initialDefaults.randomColor)
    val storedColor by remember { AppPreferences.defaultColorFlow() }
        .collectAsStateWithLifecycle(initialValue = initialDefaults.color)
    val storedIcon by remember { AppPreferences.defaultIconFlow() }
        .collectAsStateWithLifecycle(initialValue = initialDefaults.icon)
    val storedLowercase by remember { AppPreferences.defaultLowercaseFlow() }
        .collectAsStateWithLifecycle(initialValue = initialDefaults.lowercase)
    val storedRealertPreset by remember { AppPreferences.realertPresetFlow() }
        .collectAsStateWithLifecycle(initialValue = initialDefaults.realertPreset)

    val alertStyleOptions = listOf(
        ScheduledAlert.RING_VIBRATE to stringResource(R.string.alert_ring_vibrate),
        ScheduledAlert.VIBRATE_ONLY to stringResource(R.string.alert_vibrate_only),
        ScheduledAlert.SILENT to stringResource(R.string.alert_silent),
    )
    val alertStyleSummary = alertStyleOptions.first { it.first == storedAlertStyle }.second

    var showSnooze by remember { mutableStateOf(false) }
    var showAlertStyle by remember { mutableStateOf(false) }
    var showRealertPreset by remember { mutableStateOf(false) }
    var showDefaultColor by remember { mutableStateOf(false) }
    var showDefaultIcon by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            ScreenHeader(
                stringResource(R.string.setting_reminder_defaults),
                onBack,
                Modifier.statusBarsPadding(),
            )
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                SettingGroup {
                    SwitchSetting(
                        title = stringResource(R.string.setting_default_lowercase),
                        summary = stringResource(R.string.setting_default_lowercase_summary),
                        icon = R.drawable.ic_lowercase,
                        checked = storedLowercase,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.setDefaultLowercase(value) }
                        },
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.setting_default_color),
                        leading = {
                            if (storedRandomColor) {
                                Icon(
                                    painterResource(R.drawable.ic_color_random),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(24.dp),
                                )
                            } else {
                                Box(
                                    Modifier.size(24.dp)
                                        .background(Color(storedColor), CircleShape),
                                )
                            }
                        },
                        onClick = { showDefaultColor = true },
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.setting_default_icon),
                        icon = ReminderIcons.iconOf(storedIcon),
                        onClick = { showDefaultIcon = true },
                    )
                    SettingDivider()
                    SwitchSetting(
                        title = stringResource(R.string.setting_default_temporary),
                        summary = stringResource(R.string.temporary_summary),
                        icon = R.drawable.ic_circle_dashed,
                        checked = storedTemporary,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.setDefaultTemporary(value) }
                        },
                    )
                    SettingDivider()
                    SwitchSetting(
                        title = stringResource(R.string.setting_default_dismissible),
                        summary = stringResource(R.string.setting_default_dismissible_summary),
                        icon = if (storedDismissible) R.drawable.ic_pinned_off else R.drawable.ic_pinned,
                        checked = !storedDismissible,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.setDefaultDismissible(!value) }
                        },
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.setting_default_realert),
                        summary = realertPresetSummary(context, storedRealertPreset),
                        icon = R.drawable.ic_badge_exclamation,
                        onClick = { showRealertPreset = true },
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.setting_default_alert_style),
                        summary = alertStyleSummary,
                        icon = storedAlertStyle.iconRes,
                        onClick = { showAlertStyle = true },
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.setting_snooze_duration),
                        summary = storedSnooze?.let {
                            DateTimeText.snoozeDuration(context, it)
                        } ?: stringResource(R.string.snooze_ask_each_time),
                        icon = R.drawable.ic_hourglass,
                        onClick = { showSnooze = true },
                    )
                }
                Spacer(Modifier.navigationBarsPadding().height(24.dp))
            }
        }
    }

    if (showSnooze) {
        SnoozeDialog(
            initialMinutes = storedSnooze,
            onConfirm = { value ->
                showSnooze = false
                scope.launch { AppPreferences.setSnoozeMinutes(value) }
            },
            onDismiss = { showSnooze = false },
        )
    }

    if (showAlertStyle) {
        ChoiceDialog(
            title = stringResource(R.string.setting_default_alert_style),
            options = alertStyleOptions,
            selected = storedAlertStyle,
            onSelect = { value ->
                showAlertStyle = false
                scope.launch { AppPreferences.setDefaultAlertStyle(value) }
            },
            onDismiss = { showAlertStyle = false },
        )
    }

    if (showRealertPreset) {
        RealertPresetDialog(
            initial = storedRealertPreset,
            onDone = { value ->
                showRealertPreset = false
                scope.launch { AppPreferences.setRealertPreset(value) }
            },
            onBack = { showRealertPreset = false },
        )
    }

    if (showDefaultColor) {
        DefaultColorDialog(
            selected = storedColor,
            random = storedRandomColor,
            onSelect = { value ->
                showDefaultColor = false
                scope.launch {
                    AppPreferences.setDefaultColor(value)
                    AppPreferences.setDefaultRandomColor(false)
                }
            },
            onRandom = {
                showDefaultColor = false
                scope.launch { AppPreferences.setDefaultRandomColor(true) }
            },
            onDismiss = { showDefaultColor = false },
        )
    }

    if (showDefaultIcon) {
        IconDialog(
            selected = storedIcon,
            onSelect = { value ->
                showDefaultIcon = false
                scope.launch { AppPreferences.setDefaultIcon(value) }
            },
            onDismiss = { showDefaultIcon = false },
        )
    }
}

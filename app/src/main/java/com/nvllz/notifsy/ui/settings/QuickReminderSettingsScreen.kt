package com.nvllz.notifsy.ui.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.R
import com.nvllz.notifsy.quick.quickAddIntent
import com.nvllz.notifsy.ui.components.ChoiceDialog
import com.nvllz.notifsy.ui.components.CircleIconButton
import com.nvllz.notifsy.ui.components.HintNote
import com.nvllz.notifsy.ui.components.ScreenHeader
import com.nvllz.notifsy.ui.components.SettingDivider
import com.nvllz.notifsy.ui.components.SettingGroup
import com.nvllz.notifsy.ui.components.SettingRow
import com.nvllz.notifsy.ui.components.SwitchSetting
import com.nvllz.notifsy.util.AppPreferences
import com.nvllz.notifsy.util.QuickBodyMode
import kotlinx.coroutines.launch

@Composable
fun QuickReminderSettingsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val storedBodyMode by remember { AppPreferences.quickBodyModeFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.quickBodyMode })
    val storedShowColorIcon by remember { AppPreferences.quickShowColorIconFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.quickShowColorIcon })
    val storedShowRealert by remember { AppPreferences.quickShowRealertFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.quickShowRealert })
    val storedShowSnooze by remember { AppPreferences.quickShowSnoozeFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.quickShowSnooze })
    val storedShowSchedule by remember { AppPreferences.quickShowScheduleFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.quickShowSchedule })
    val storedAllowLocked by remember { AppPreferences.quickAllowLockedScreenFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.quickAllowLockedScreen })

    val bodyOptions = listOf(
        QuickBodyMode.ALWAYS_VISIBLE to stringResource(R.string.quick_body_always_visible),
        QuickBodyMode.COLLAPSIBLE to stringResource(R.string.quick_body_show_on_tap),
        QuickBodyMode.HIDDEN to stringResource(R.string.quick_option_hidden),
    )
    val bodyDescriptions = mapOf(
        QuickBodyMode.ALWAYS_VISIBLE to stringResource(R.string.quick_body_always_visible_desc),
        QuickBodyMode.COLLAPSIBLE to stringResource(R.string.quick_body_show_on_tap_desc),
        QuickBodyMode.HIDDEN to stringResource(R.string.quick_body_hidden_desc),
    )
    val bodySummary = bodyOptions.first { it.first == storedBodyMode }.second
    var showBodyMode by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            ScreenHeader(
                stringResource(R.string.setting_quick_reminder),
                onBack,
                Modifier.statusBarsPadding(),
                actions = {
                    CircleIconButton(
                        onClick = { context.startActivity(quickAddIntent(context)) },
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_notification),
                            stringResource(R.string.quick_preview_description),
                            Modifier.size(24.dp),
                        )
                    }
                },
            )
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                HintNote(stringResource(R.string.quick_settings_info))
                Spacer(Modifier.height(12.dp))
                SettingGroup {
                    SettingRow(
                        title = stringResource(R.string.setting_quick_body),
                        summary = bodySummary,
                        icon = R.drawable.ic_badge_note,
                        onClick = { showBodyMode = true },
                    )
                    SettingDivider()
                    SwitchSetting(
                        title = stringResource(R.string.setting_quick_show_color_icon),
                        icon = R.drawable.ic_color_random,
                        checked = storedShowColorIcon,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.setQuickShowColorIcon(value) }
                        },
                    )
                    SettingDivider()
                    SwitchSetting(
                        title = stringResource(R.string.setting_quick_show_realert),
                        summary = stringResource(R.string.setting_quick_show_realert_summary),
                        icon = R.drawable.ic_badge_exclamation,
                        checked = storedShowRealert,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.setQuickShowRealert(value) }
                        },
                    )
                    SettingDivider()
                    SwitchSetting(
                        title = stringResource(R.string.setting_quick_show_snooze),
                        summary = stringResource(R.string.setting_quick_show_snooze_summary),
                        icon = R.drawable.ic_hourglass,
                        checked = storedShowSnooze,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.setQuickShowSnooze(value) }
                        },
                    )
                    SettingDivider()
                    SwitchSetting(
                        title = stringResource(R.string.setting_quick_show_schedule),
                        summary = stringResource(R.string.setting_quick_show_schedule_summary),
                        icon = R.drawable.ic_calendar,
                        checked = storedShowSchedule,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.setQuickShowSchedule(value) }
                        },
                    )
                    SettingDivider()
                    SwitchSetting(
                        title = stringResource(R.string.setting_quick_allow_locked),
                        summary = stringResource(R.string.setting_quick_allow_locked_summary),
                        icon = R.drawable.ic_lock,
                        checked = storedAllowLocked,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.setQuickAllowLockedScreen(value) }
                        },
                    )
                }
                Spacer(Modifier.navigationBarsPadding().height(24.dp))
            }
        }
    }

    if (showBodyMode) {
        ChoiceDialog(
            title = stringResource(R.string.setting_quick_body),
            options = bodyOptions,
            selected = storedBodyMode,
            onSelect = { value ->
                showBodyMode = false
                scope.launch { AppPreferences.setQuickBodyMode(value) }
            },
            onDismiss = { showBodyMode = false },
            optionDescriptions = bodyDescriptions,
        )
    }
}

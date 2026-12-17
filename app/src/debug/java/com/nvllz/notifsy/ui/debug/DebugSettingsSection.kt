package com.nvllz.notifsy.ui.debug

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.data.ReminderRepository
import com.nvllz.notifsy.data.Repetition
import com.nvllz.notifsy.data.RepetitionType
import com.nvllz.notifsy.data.ScheduledAlert
import com.nvllz.notifsy.data.Urgency
import com.nvllz.notifsy.ui.components.ChoiceDialog
import com.nvllz.notifsy.ui.components.LocalToast
import com.nvllz.notifsy.ui.components.SectionLabel
import com.nvllz.notifsy.ui.components.SettingDivider
import com.nvllz.notifsy.ui.components.SettingGroup
import com.nvllz.notifsy.ui.components.SettingRow
import com.nvllz.notifsy.ui.components.ToastKind
import com.nvllz.notifsy.ui.edit.ReminderDraft
import com.nvllz.notifsy.ui.theme.ReminderPalette
import com.nvllz.notifsy.util.AppPreferences
import kotlinx.coroutines.launch
import java.time.LocalDateTime

private const val CLEAR_NOTIFICATIONS = "notifications"
private const val CLEAR_SETTINGS = "settings"

@Composable
fun DebugSettingsSection(repository: ReminderRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = LocalToast.current
    var showClearData by remember { mutableStateOf(false) }

    SectionLabel(stringResource(R.string.debug_section))
    SettingGroup {
        SettingRow(
            title = stringResource(R.string.debug_generate_mock),
            onClick = {
                scope.launch {
                    generateMockReminders(repository)
                    toast.show(
                        context.getString(R.string.debug_toast_mock_added),
                        ToastKind.SUCCESS,
                    )
                }
            },
        )
        SettingDivider()
        SettingRow(
            title = stringResource(R.string.debug_force_reconcile),
            onClick = {
                scope.launch {
                    repository.reconcile()
                    toast.show(
                        context.getString(R.string.debug_toast_reconciled),
                        ToastKind.SUCCESS,
                    )
                }
            },
        )
        SettingDivider()
        SettingRow(
            title = stringResource(R.string.debug_clear_data),
            onClick = { showClearData = true },
        )
    }

    if (showClearData) {
        ChoiceDialog(
            title = stringResource(R.string.debug_clear_data),
            options = listOf(
                CLEAR_NOTIFICATIONS to stringResource(R.string.debug_clear_notifications),
                CLEAR_SETTINGS to stringResource(R.string.debug_clear_settings),
            ),
            selected = null,
            onSelect = { option ->
                showClearData = false
                scope.launch {
                    when (option) {
                        CLEAR_NOTIFICATIONS -> {
                            clearNotifications(repository)
                            toast.show(
                                context.getString(R.string.debug_toast_notifications_cleared),
                                ToastKind.SUCCESS,
                            )
                        }
                        CLEAR_SETTINGS -> {
                            AppPreferences.resetToDefaults()
                            toast.show(
                                context.getString(R.string.debug_toast_settings_cleared),
                                ToastKind.SUCCESS,
                            )
                        }
                    }
                }
            },
            onDismiss = { showClearData = false },
        )
    }
}

private suspend fun generateMockReminders(repository: ReminderRepository) {
    val now = LocalDateTime.now()
    val tomorrowMorning = now.toLocalDate().plusDays(1).atTime(9, 0)

    val drafts = listOf(
        mockDraft("Notification 1", "Mock immediate reminder", 0),
        mockDraft(
            "Notification 2",
            "Mock reminder due in five minutes",
            1,
            now.plusMinutes(5),
            urgency = Urgency(
                intervalMinutes = 5,
                maxRealerts = 3,
                soundMode = ScheduledAlert.RING_VIBRATE,
            ),
        ),
        mockDraft(
            "Notification 3",
            "Mock silent reminder in one hour",
            2,
            now.plusHours(1),
            alertStyle = ScheduledAlert.SILENT,
        ),
        mockDraft(
            "Notification 4",
            "Mock reminder for tomorrow morning",
            3,
            tomorrowMorning,
            alertStyle = ScheduledAlert.VIBRATE_ONLY,
        ),
        mockDraft(
            "Notification 5",
            "Mock daily reminder",
            4,
            now.plusMinutes(2),
            repetition = Repetition(RepetitionType.DAILY, 1),
        ),
        mockDraft(
            "Notification 6",
            "Mock weekly reminder",
            5,
            now.plusDays(1),
            repetition = Repetition(RepetitionType.WEEKLY, 1),
        ),
        mockDraft("Notification 7", "Mock temporary reminder", 6, now.plusMinutes(3), temporary = true),
        mockDraft(
            "Notification 8",
            "Mock dismissible reminder",
            7,
            now.plusMinutes(10),
            dismissible = true,
        ),
    )
    drafts.forEach { repository.create(it) }

    val snoozed = repository.create(
        mockDraft("Notification 9", "Mock snoozed reminder", 8, now.plusMinutes(5)),
    )
    repository.snoozeUntil(snoozed.id, now.plusMinutes(30))

    val archived = repository.create(
        mockDraft("Notification 10", "Mock archived reminder", 9, now.plusDays(7)),
    )
    repository.archive(archived.id)
}

private suspend fun clearNotifications(repository: ReminderRepository) {
    repository.refresh()
    var lastToken: Long? = null
    repository.reminders.value.forEach { row ->
        repository.delete(row.id)?.let { lastToken = it.token }
    }
    lastToken?.let { repository.discardDelete(it) }
}

private fun mockDraft(
    title: String,
    body: String,
    colorIndex: Int,
    dateTime: LocalDateTime? = null,
    repetition: Repetition? = null,
    alertStyle: ScheduledAlert = ScheduledAlert.RING_VIBRATE,
    dismissible: Boolean = false,
    temporary: Boolean = false,
    icon: String = ReminderIcons.options.random().key,
    urgency: Urgency? = null,
) = ReminderDraft(
    title = title,
    body = body,
    color = ReminderPalette[colorIndex % ReminderPalette.size],
    date = dateTime?.toLocalDate(),
    time = dateTime?.toLocalTime(),
    repetition = repetition,
    alertStyle = alertStyle,
    dismissible = dismissible,
    temporary = temporary,
    urgency = urgency,
    icon = icon,
)

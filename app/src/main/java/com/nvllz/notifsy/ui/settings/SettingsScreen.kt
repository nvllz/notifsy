package com.nvllz.notifsy.ui.settings

import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.ReminderRepository
import com.nvllz.notifsy.ui.components.ChoiceDialog
import com.nvllz.notifsy.ui.components.LocalToast
import com.nvllz.notifsy.ui.components.PillSelector
import com.nvllz.notifsy.ui.components.ScreenHeader
import com.nvllz.notifsy.ui.components.SectionLabel
import com.nvllz.notifsy.ui.components.SettingDivider
import com.nvllz.notifsy.ui.components.SettingGroup
import com.nvllz.notifsy.ui.components.SettingRow
import com.nvllz.notifsy.ui.components.SwitchSetting
import com.nvllz.notifsy.ui.components.ToastKind
import com.nvllz.notifsy.ui.debug.DEBUG_TOOLS_ENABLED
import com.nvllz.notifsy.ui.debug.DebugSettingsSection
import com.nvllz.notifsy.util.AppPreferences
import com.nvllz.notifsy.util.BiometricLock
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    repository: ReminderRepository,
    onBack: () -> Unit,
    startAtBackup: Boolean = false,
) {
    var page by rememberSaveable {
        mutableStateOf(if (startAtBackup) SettingsPage.Backup else SettingsPage.Root)
    }
    val scrollState = rememberScrollState()

    BackHandler(enabled = page == SettingsPage.Root, onBack = onBack)

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
            ContentTransform(
                targetContentEnter = slideInHorizontally(
                    tween(250, easing = FastOutSlowInEasing),
                ) { direction * it } + fadeIn(tween(200)),
                initialContentExit = slideOutHorizontally(
                    tween(250, easing = FastOutSlowInEasing),
                ) { -direction * it } + fadeOut(tween(180)),
                sizeTransform = null,
            )
        },
        label = "settings",
        modifier = Modifier.fillMaxSize(),
    ) { target ->
        when (target) {
            SettingsPage.Root -> SettingsContent(
                repository = repository,
                onBack = onBack,
                onOpenBackup = { page = SettingsPage.Backup },
                onOpenReminderDefaults = { page = SettingsPage.ReminderDefaults },
                onOpenQuickReminder = { page = SettingsPage.QuickReminder },
                scrollState = scrollState,
            )
            SettingsPage.Backup -> BackupSettingsScreen(
                repository = repository,
                onBack = { page = SettingsPage.Root },
            )
            SettingsPage.ReminderDefaults -> ReminderDefaultsScreen(
                onBack = { page = SettingsPage.Root },
            )
            SettingsPage.QuickReminder -> QuickReminderSettingsScreen(
                onBack = { page = SettingsPage.Root },
            )
        }
    }
}

private enum class SettingsPage {
    Root,
    Backup,
    ReminderDefaults,
    QuickReminder,
}

@Composable
private fun SettingsContent(
    repository: ReminderRepository,
    onBack: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenReminderDefaults: () -> Unit,
    onOpenQuickReminder: () -> Unit,
    scrollState: ScrollState,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = LocalToast.current

    val storedTheme by remember { AppPreferences.themeFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.theme })
    val storedDateFormat by remember { AppPreferences.dateFormatFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.dateFormat })
    val storedFirstDay by remember { AppPreferences.firstDayOfWeekFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.firstDayOfWeek })
    val storedScreenPrivacy by remember { AppPreferences.screenPrivacyFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.screenPrivacy })
    val storedBiometricLock by remember { AppPreferences.biometricLockFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.biometricLock })

    var notificationsEnabled by remember { mutableStateOf(true) }
    var exactAlarmsAllowed by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        exactAlarmsAllowed = Build.VERSION.SDK_INT < 31 ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        onPauseOrDispose { }
    }

    val exactAlarmLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { }

    val themeOptions = listOf(
        "system" to stringResource(R.string.theme_system),
        "light" to stringResource(R.string.theme_light),
        "dark" to stringResource(R.string.theme_dark),
    )
    val dateFormatOptions = remember(context) {
        val values = context.resources.getStringArray(R.array.date_format_values)
        val labels = context.resources.getStringArray(R.array.date_format_options)
        values.zip(labels)
    }
    val firstDayOptions = listOf(
        "sunday" to stringResource(R.string.first_day_sunday),
        "monday" to stringResource(R.string.first_day_monday),
        "saturday" to stringResource(R.string.first_day_saturday),
    )

    val themeSummary = themeOptions.firstOrNull { it.first == storedTheme }?.second
        ?: stringResource(R.string.theme_system)
    val firstDaySummary = firstDayOptions.firstOrNull { it.first == storedFirstDay }?.second
        ?: stringResource(R.string.first_day_monday)
    val notificationSummary = stringResource(
        if (notificationsEnabled) R.string.setting_system else R.string.setting_blocked,
    )
    val exactAlarmSummary = stringResource(
        if (exactAlarmsAllowed) R.string.exact_alarms_allowed else R.string.exact_alarms_unavailable,
    )

    var showDateFormat by remember { mutableStateOf(false) }
    var showFirstDay by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            ScreenHeader(
                stringResource(R.string.settings_title),
                onBack,
                Modifier.statusBarsPadding(),
            )
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp),
            ) {
                SectionLabel(stringResource(R.string.section_general))
                SettingGroup {
                    SettingRow(
                        title = stringResource(R.string.setting_date_format),
                        summary = storedDateFormat,
                        icon = R.drawable.ic_dateformat,
                        onClick = { showDateFormat = true },
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.setting_first_day),
                        summary = firstDaySummary,
                        icon = R.drawable.ic_calendar_event,
                        onClick = { showFirstDay = true },
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.setting_reminder_defaults),
                        icon = R.drawable.ic_settings,
                        onClick = onOpenReminderDefaults,
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.setting_quick_reminder),
                        summary = stringResource(R.string.setting_quick_reminder_summary),
                        icon = R.drawable.ic_notification,
                        onClick = onOpenQuickReminder,
                    )
                }

                SectionLabel(stringResource(R.string.section_appearance))
                SettingGroup {
                    SettingRow(
                        title = stringResource(R.string.setting_theme),
                        summary = themeSummary,
                        icon = R.drawable.ic_theme,
                        trailing = {},
                    )
                    PillSelector(
                        options = themeOptions,
                        selected = storedTheme,
                        onSelect = { value -> scope.launch { AppPreferences.setTheme(value) } },
                        iconOf = { value ->
                            when (value) {
                                "system" -> R.drawable.ic_theme
                                "light" -> R.drawable.ic_theme_light
                                "dark" -> R.drawable.ic_theme_dark
                                else -> null
                            }
                        },
                        chipPadding = PaddingValues(horizontal = 28.dp, vertical = 7.dp),
                        modifier = Modifier.padding(start = 56.dp, end = 20.dp, top = 12.dp, bottom = 10.dp),
                    )
                }

                SectionLabel(stringResource(R.string.section_privacy))
                SettingGroup {
                    SwitchSetting(
                        title = stringResource(R.string.setting_screen_privacy),
                        summary = stringResource(R.string.setting_screen_privacy_summary),
                        icon = R.drawable.ic_screen_privacy,
                        checked = storedScreenPrivacy,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.setScreenPrivacy(value) }
                        },
                    )
                    SettingDivider()
                    SwitchSetting(
                        title = stringResource(R.string.setting_biometric_lock),
                        summary = stringResource(R.string.setting_biometric_lock_summary),
                        icon = R.drawable.ic_fingerprint,
                        checked = storedBiometricLock,
                        onCheckedChange = { value ->
                            val supported = BiometricLock.isSupported(context)
                            if (!value && !supported) {
                                scope.launch { AppPreferences.setBiometricLock(false) }
                            } else {
                                val activity = context.findActivity()
                                if (!supported || activity == null) {
                                    toast.show(
                                        context.getString(R.string.biometric_unavailable),
                                        ToastKind.ERROR,
                                    )
                                } else {
                                    BiometricLock.showPrompt(
                                        activity = activity,
                                        title = context.getString(
                                            if (value) {
                                                R.string.biometric_enable_title
                                            } else {
                                                R.string.biometric_disable_title
                                            },
                                        ),
                                        subtitle = context.getString(R.string.biometric_enable_subtitle),
                                    ) {
                                        scope.launch { AppPreferences.setBiometricLock(value) }
                                    }
                                }
                            }
                        },
                    )
                }

                SectionLabel(stringResource(R.string.section_app_data))
                SettingGroup {
                    SettingRow(
                        title = stringResource(R.string.setting_backup_title),
                        summary = stringResource(R.string.setting_backup_summary),
                        icon = R.drawable.ic_backup,
                        onClick = onOpenBackup,
                    )
                }

                SectionLabel(stringResource(R.string.section_system))
                SettingGroup {
                    SettingRow(
                        title = stringResource(R.string.setting_notification_settings),
                        summary = notificationSummary,
                        icon = R.drawable.ic_bell_settings,
                        onClick = { openNotificationSettings(context) },
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.setting_exact_alarms),
                        summary = exactAlarmSummary,
                        icon = R.drawable.ic_clock,
                        onClick = if (Build.VERSION.SDK_INT >= 31) {
                            {
                                val request = Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}"),
                                )
                                runCatching { exactAlarmLauncher.launch(request) }
                            }
                        } else {
                            null
                        },
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.setting_battery_optimization),
                        summary = stringResource(R.string.setting_battery_summary),
                        icon = R.drawable.ic_battery,
                        onClick = { openBatteryOptimization(context) },
                    )
                }

                if (DEBUG_TOOLS_ENABLED) {
                    DebugSettingsSection(repository)
                }

                Spacer(Modifier.navigationBarsPadding().height(24.dp))
            }
        }
    }

    if (showDateFormat) {
        ChoiceDialog(
            title = stringResource(R.string.setting_date_format),
            options = dateFormatOptions,
            selected = storedDateFormat,
            onSelect = { value ->
                showDateFormat = false
                scope.launch { AppPreferences.setDateFormat(value) }
            },
            onDismiss = { showDateFormat = false },
        )
    }

    if (showFirstDay) {
        ChoiceDialog(
            title = stringResource(R.string.setting_first_day),
            options = firstDayOptions,
            selected = storedFirstDay,
            onSelect = { value ->
                showFirstDay = false
                scope.launch { AppPreferences.setFirstDayOfWeek(value) }
            },
            onDismiss = { showFirstDay = false },
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(intent) }.isFailure) {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private fun openBatteryOptimization(context: Context) {
    val request = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(request) }.isFailure &&
        runCatching { context.startActivity(list) }.isFailure
    ) {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

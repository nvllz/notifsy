package com.nvllz.notifsy.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.App
import com.nvllz.notifsy.R
import com.nvllz.notifsy.backup.BackupManager
import com.nvllz.notifsy.data.Reminder
import com.nvllz.notifsy.data.ReminderRepository
import com.nvllz.notifsy.ui.about.AboutScreen
import com.nvllz.notifsy.ui.archived.ArchivedScreen
import com.nvllz.notifsy.ui.components.LocalToast
import com.nvllz.notifsy.ui.components.SnoozeTimeDialog
import com.nvllz.notifsy.ui.components.ToastHost
import com.nvllz.notifsy.ui.components.ToastKind
import com.nvllz.notifsy.ui.components.ToastState
import com.nvllz.notifsy.ui.components.rememberToastState
import com.nvllz.notifsy.ui.create.CreateScreen
import com.nvllz.notifsy.ui.edit.EditScreen
import com.nvllz.notifsy.ui.edit.ReminderDraft
import com.nvllz.notifsy.ui.home.HomeScreen
import com.nvllz.notifsy.ui.settings.SettingsScreen
import com.nvllz.notifsy.util.AppPreferences
import com.nvllz.notifsy.util.DateTimeText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime

data class CreateRequest(
    val initialTitle: String? = null,
    val initialDraft: ReminderDraft? = null,
)

private enum class Screen(val depth: Int) {
    Home(0),
    Archived(1),
    Settings(1),
    About(1),
    Create(2),
    Edit(2),
}

@Composable
fun NotifsyApp(
    repository: ReminderRepository,
    openReminderId: String? = null,
    onOpenReminderConsumed: () -> Unit = {},
    createRequest: CreateRequest? = null,
    onCreateRequestConsumed: () -> Unit = {},
) {
    val initialRequest = remember { createRequest }
    var screen by rememberSaveable {
        mutableStateOf(if (initialRequest != null) Screen.Create else Screen.Home)
    }
    var returnScreen by rememberSaveable { mutableStateOf(Screen.Home) }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var overviewId by rememberSaveable { mutableStateOf<String?>(null) }
    var createTitle by rememberSaveable {
        mutableStateOf(initialRequest?.initialTitle.orEmpty())
    }
    var createDraft by remember { mutableStateOf<ReminderDraft?>(initialRequest?.initialDraft) }
    var createToken by rememberSaveable { mutableStateOf(0) }
    var screenJump by remember { mutableStateOf(0) }
    val homeScroll = rememberLazyListState()
    val searchScroll = rememberLazyListState()
    var homeFabShown by remember { mutableStateOf(true) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var collapsedSections by remember {
        mutableStateOf(AppPreferences.collapsedSections)
    }
    var hiddenSectionsShown by remember {
        mutableStateOf(AppPreferences.hiddenSectionsShown)
    }
    var pendingInitialRequest by remember { mutableStateOf(initialRequest) }
    val reminders by repository.reminders.collectAsStateWithLifecycle()
    val loaded by repository.loaded.collectAsStateWithLifecycle()
    val active = remember(reminders) { reminders.filterNot { it.archived } }
    val archived = remember(reminders) { reminders.filter { it.archived } }
    val editing = editId?.let { id -> reminders.firstOrNull { it.id == id } }
    var editingSnapshot by remember { mutableStateOf<Reminder?>(null) }
    LaunchedEffect(editing) {
        if (editing != null) editingSnapshot = editing
    }
    LaunchedEffect(screen) {
        if (screen != Screen.Edit) {
            delay(350)
            editingSnapshot = null
        }
    }
    val editReminder = editing ?: editingSnapshot?.takeIf { it.id == editId }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appScope = (context.applicationContext as App).appScope
    val toast = rememberToastState()
    var settingsStartAtBackup by rememberSaveable { mutableStateOf(false) }
    var snoozeAskId by rememberSaveable { mutableStateOf<String?>(null) }
    val backupWarningVisible by BackupManager.backupWarningVisible.collectAsStateWithLifecycle()
    var notificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    LifecycleResumeEffect(Unit) {
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        BackupManager.refreshBackupWarning(context)
    }

    LaunchedEffect(openReminderId) {
        val id = openReminderId ?: return@LaunchedEffect
        repository.refresh()
        if (repository.reminders.value.any { it.id == id }) {
            editId = id
            returnScreen = Screen.Home
            screen = Screen.Edit
        } else {
            editId = null
            screen = Screen.Home
        }
        onOpenReminderConsumed()
    }

    LaunchedEffect(createRequest) {
        val request = createRequest ?: return@LaunchedEffect
        if (request === pendingInitialRequest) {
            pendingInitialRequest = null
            onCreateRequestConsumed()
            return@LaunchedEffect
        }
        createTitle = request.initialTitle.orEmpty()
        createDraft = request.initialDraft
        createToken += 1
        screenJump += 1
        screen = Screen.Create
        onCreateRequestConsumed()
    }

    var pendingSave by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingSaveScheduled by remember { mutableStateOf(false) }
    var notificationRequestFinished by remember { mutableStateOf(false) }
    var exactAlarmRequestFinished by remember { mutableStateOf(false) }

    val needsNotificationPermission = Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        notificationRequestFinished = true
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    val exactAlarmLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { exactAlarmRequestFinished = true }

    LaunchedEffect(pendingSave, notificationRequestFinished, exactAlarmRequestFinished) {
        val action = pendingSave ?: return@LaunchedEffect
        if (needsNotificationPermission && !notificationRequestFinished) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return@LaunchedEffect
        }
        val needsExactAlarm = pendingSaveScheduled && Build.VERSION.SDK_INT >= 31 &&
            !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        if (needsExactAlarm && !exactAlarmRequestFinished) {
            val request = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}"),
            )
            if (runCatching { exactAlarmLauncher.launch(request) }.isSuccess) {
                return@LaunchedEffect
            }
        }
        pendingSave = null
        pendingSaveScheduled = false
        notificationRequestFinished = false
        exactAlarmRequestFinished = false
        action()
    }

    fun saveWithPermissions(scheduled: Boolean, action: () -> Unit) {
        if (pendingSave != null) return
        val needsExactAlarm = scheduled && Build.VERSION.SDK_INT >= 31 &&
            !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        if (!needsNotificationPermission && !needsExactAlarm) {
            action()
            return
        }
        pendingSaveScheduled = scheduled
        notificationRequestFinished = false
        exactAlarmRequestFinished = false
        pendingSave = action
    }

    fun showUndo(message: String, onUndo: () -> Unit, onDiscard: () -> Unit) {
        toast.showWithAction(
            text = message,
            kind = ToastKind.SUCCESS,
            actionText = context.getString(R.string.action_undo),
            onAction = onUndo,
            onDismiss = onDiscard,
            durationMs = ToastState.DURATION_UNDO,
        )
    }

    fun showDeleted(message: String, token: Long) {
        showUndo(
            message,
            onUndo = { appScope.launch { repository.undoDelete(token) } },
            onDiscard = { appScope.launch { repository.discardDelete(token) } },
        )
    }

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalToast provides toast) {
            key(screenJump) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        val direction = if (targetState.depth >= initialState.depth) 1 else -1
                        ContentTransform(
                            targetContentEnter = slideInHorizontally(
                                tween(250, easing = LinearOutSlowInEasing),
                            ) { direction * it } + fadeIn(tween(140)),
                            initialContentExit = slideOutHorizontally(
                                tween(250, easing = FastOutLinearInEasing),
                            ) { -direction * it } + fadeOut(tween(180)),
                            sizeTransform = null,
                        )
                    },
                    label = "screen",
                    modifier = Modifier.fillMaxSize(),
                ) { target ->
                when (target) {
                    Screen.Home -> HomeScreen(
                        reminders = active,
                        ready = loaded,
                        listState = homeScroll,
                        collapsedSections = collapsedSections,
                        onToggleSection = { section ->
                            collapsedSections = if (section in collapsedSections) {
                                collapsedSections - section
                            } else {
                                collapsedSections + section
                            }
                            scope.launch { AppPreferences.setCollapsedSections(collapsedSections) }
                        },
                        shownHiddenSections = hiddenSectionsShown,
                        onToggleHiddenSection = { section ->
                            hiddenSectionsShown = if (section in hiddenSectionsShown) {
                                hiddenSectionsShown - section
                            } else {
                                hiddenSectionsShown + section
                            }
                            scope.launch {
                                AppPreferences.setHiddenSectionsShown(hiddenSectionsShown)
                            }
                        },
                        onHiddenChange = { rows, hidden ->
                            appScope.launch { repository.setHidden(rows.map { it.id }, hidden) }
                        },
                        fabShown = homeFabShown,
                        onFabShownChange = { homeFabShown = it },
                        searchActive = searchActive,
                        searchQuery = searchQuery,
                        searchListState = searchScroll,
                        onSearchStart = {
                            searchQuery = ""
                            searchActive = true
                        },
                        onSearchQueryChange = { searchQuery = it },
                        onSearchClose = {
                            searchActive = false
                        },
                        onNew = {
                            createTitle = ""
                            createDraft = null
                            createToken += 1
                            screen = Screen.Create
                        },
                        onArchived = { screen = Screen.Archived },
                        onSettings = {
                            settingsStartAtBackup = false
                            screen = Screen.Settings
                        },
                        onAbout = { screen = Screen.About },
                        showBackupWarning = backupWarningVisible,
                        onOpenBackup = {
                            settingsStartAtBackup = true
                            screen = Screen.Settings
                        },
                        onDismissBackupWarning = {
                            BackupManager.dismissBackupWarning(context)
                        },
                        showNotificationWarning = !notificationsEnabled,
                        onOpenNotificationSettings = { openNotificationSettings(context) },
                        onOpen = { id ->
                            editId = id
                            returnScreen = Screen.Home
                            screen = Screen.Edit
                        },
                        onArchive = { reminder ->
                            scope.launch {
                                val batch = repository.archive(reminder.id) ?: return@launch
                                showUndo(
                                    context.getString(
                                        if (reminder.temporary) R.string.snackbar_reminder_deleted
                                        else R.string.snackbar_reminder_archived,
                                        reminder.title,
                                    ),
                                    onUndo = {
                                        appScope.launch { repository.undoArchive(batch.token) }
                                    },
                                    onDiscard = {
                                        appScope.launch { repository.discardArchive(batch.token) }
                                    },
                                )
                            }
                        },
                        onDelete = { reminder ->
                            scope.launch {
                                val batch = repository.delete(reminder.id) ?: return@launch
                                showDeleted(
                                    context.getString(
                                        R.string.snackbar_reminder_deleted,
                                        reminder.title,
                                    ),
                                    batch.token,
                                )
                            }
                        },
                        onDone = { reminder ->
                            appScope.launch { repository.done(reminder.id) }
                        },
                        onSnooze = { reminder ->
                            val minutes = reminder.snoozeMinutes
                            if (minutes == null) {
                                snoozeAskId = reminder.id
                            } else {
                                appScope.launch {
                                    val until = repository.snooze(reminder.id)
                                        ?.snoozedUntil ?: return@launch
                                    toast.show(
                                        context.getString(
                                            R.string.snoozed_until,
                                            DateTimeText.time(context, until.toLocalTime()),
                                        ),
                                        ToastKind.INFO,
                                    )
                                }
                            }
                        },
                        onArchiveSelected = { reminders ->
                            scope.launch {
                                val batch = repository.archiveAll(reminders.map { it.id }) ?: return@launch
                                showUndo(
                                    context.resources.getQuantityString(
                                        R.plurals.snackbar_reminders_archived,
                                        reminders.size,
                                        reminders.size,
                                    ),
                                    onUndo = {
                                        appScope.launch { repository.undoArchive(batch.token) }
                                    },
                                    onDiscard = {
                                        appScope.launch { repository.discardArchive(batch.token) }
                                    },
                                )
                            }
                        },
                        onDeleteSelected = { reminders ->
                            scope.launch {
                                val batch = repository.deleteAll(reminders.map { it.id }) ?: return@launch
                                showUndo(
                                    context.resources.getQuantityString(
                                        R.plurals.snackbar_reminders_deleted,
                                        reminders.size,
                                        reminders.size,
                                    ),
                                    onUndo = { appScope.launch { repository.undoDelete(batch.token) } },
                                    onDiscard = { appScope.launch { repository.discardDelete(batch.token) } },
                                )
                            }
                        },
                        overviewId = overviewId,
                        onOverviewIdChange = { overviewId = it },
                    )

                    Screen.Archived -> ArchivedScreen(
                        reminders = archived,
                        onBack = { screen = Screen.Home },
                        onRestore = { reminder ->
                            appScope.launch { repository.restore(reminder.id) }
                        },
                        onDelete = { reminder ->
                            scope.launch {
                                val batch = repository.delete(reminder.id) ?: return@launch
                                showDeleted(
                                    context.getString(
                                        R.string.snackbar_reminder_deleted,
                                        reminder.title,
                                    ),
                                    batch.token,
                                )
                            }
                        },
                        onDeleteAll = {
                            scope.launch {
                                val batch = repository.deleteAllArchived() ?: return@launch
                                showDeleted(
                                    context.getString(R.string.snackbar_all_archived_deleted),
                                    batch.token,
                                )
                            }
                        },
                    )

                    Screen.Settings -> SettingsScreen(
                        repository = repository,
                        onBack = {
                            settingsStartAtBackup = false
                            screen = Screen.Home
                        },
                        startAtBackup = settingsStartAtBackup,
                    )

                    Screen.About -> AboutScreen(
                        onBack = { screen = Screen.Home },
                    )

                    Screen.Create -> key(createToken) {
                        CreateScreen(
                            initialTitle = createTitle,
                            initialDraft = createDraft,
                            onBack = { screen = Screen.Home },
                            onSave = { draft ->
                                saveWithPermissions(draft.dateTime != null) {
                                    screen = Screen.Home
                                    appScope.launch { repository.create(draft) }
                                }
                            },
                        )
                    }

                    Screen.Edit -> EditScreen(
                        reminder = editReminder,
                        onBack = {
                            screen = returnScreen
                        },
                        onSave = { draft ->
                            val id = editId
                            if (id != null) {
                                saveWithPermissions(draft.dateTime != null) {
                                    screen = returnScreen
                                    appScope.launch { repository.update(id, draft) }
                                }
                            }
                        },
                        onArchive = {
                            val reminder = editing
                            if (reminder != null) {
                                scope.launch {
                                    val batch = repository.archive(reminder.id) ?: return@launch
                                    screen = returnScreen
                                    showUndo(
                                        context.getString(
                                            if (reminder.temporary) R.string.snackbar_reminder_deleted
                                            else R.string.snackbar_reminder_archived,
                                            reminder.title,
                                        ),
                                        onUndo = {
                                            appScope.launch { repository.undoArchive(batch.token) }
                                        },
                                        onDiscard = {
                                            appScope.launch { repository.discardArchive(batch.token) }
                                        },
                                    )
                                }
                            }
                        },
                        onDelete = {
                            val reminder = editing
                            if (reminder != null) {
                                scope.launch {
                                    val batch = repository.delete(reminder.id) ?: return@launch
                                    screen = returnScreen
                                    showDeleted(
                                        context.getString(
                                            R.string.snackbar_reminder_deleted,
                                            reminder.title,
                                        ),
                                        batch.token,
                                    )
                                }
                            }
                        },
                        onDuplicate = { draft ->
                            createDraft = draft
                            createTitle = ""
                            createToken += 1
                            overviewId = null
                            screen = Screen.Create
                        },
                    )
                }
                }
            }
        }

        ToastHost(
            state = toast,
            modifier = Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    bottom = if (
                        screen == Screen.Archived || screen == Screen.Settings || screen == Screen.About
                    ) {
                        16.dp
                    } else {
                        88.dp
                    },
                ),
        )

        snoozeAskId?.let { id ->
            SnoozeTimeDialog(
                initial = LocalTime.now(),
                onConfirm = { until ->
                    snoozeAskId = null
                    appScope.launch {
                        val snoozed = repository.snoozeUntil(id, until)
                            ?.snoozedUntil ?: return@launch
                        delay(300)
                        toast.show(
                            context.getString(
                                R.string.snoozed_until,
                                DateTimeText.time(context, snoozed.toLocalTime()),
                            ),
                            ToastKind.INFO,
                        )
                    }
                },
                onDismiss = { snoozeAskId = null },
            )
        }
    }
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

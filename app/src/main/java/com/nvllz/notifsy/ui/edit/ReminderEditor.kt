package com.nvllz.notifsy.ui.edit

import android.os.SystemClock
import android.view.ViewTreeObserver
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.data.RepeatSchedule
import com.nvllz.notifsy.data.Repetition
import com.nvllz.notifsy.data.RepetitionType
import com.nvllz.notifsy.data.ScheduledAlert
import com.nvllz.notifsy.data.Urgency
import com.nvllz.notifsy.notifications.NotificationChannels
import com.nvllz.notifsy.ui.components.CircleIconButton
import com.nvllz.notifsy.ui.components.ColorDialog
import com.nvllz.notifsy.ui.components.DateTimePickerDialog
import com.nvllz.notifsy.ui.components.EditorTextLink
import com.nvllz.notifsy.ui.components.FormTextField
import com.nvllz.notifsy.ui.components.FullScreenOverlay
import com.nvllz.notifsy.ui.components.HintNote
import com.nvllz.notifsy.ui.components.IconDialog
import com.nvllz.notifsy.ui.components.LocalToast
import com.nvllz.notifsy.ui.components.NotifsyDialog
import com.nvllz.notifsy.ui.components.PillSelector
import com.nvllz.notifsy.ui.components.RepeatScreen
import com.nvllz.notifsy.ui.components.RepetitionSaver
import com.nvllz.notifsy.ui.components.ScreenHeader
import com.nvllz.notifsy.ui.components.SettingDivider
import com.nvllz.notifsy.ui.components.SettingGroup
import com.nvllz.notifsy.ui.components.SettingRow
import com.nvllz.notifsy.ui.components.SnoozeDialog
import com.nvllz.notifsy.ui.components.SwitchSetting
import com.nvllz.notifsy.ui.components.TimePickerDialog
import com.nvllz.notifsy.ui.components.UrgentScreen
import com.nvllz.notifsy.ui.components.rememberIs24HourFormat
import com.nvllz.notifsy.ui.components.rememberLastNonNull
import com.nvllz.notifsy.ui.components.urgentSummary
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.AppPreferences
import com.nvllz.notifsy.util.DateTimeText
import com.nvllz.notifsy.util.SystemZoneClock
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay

@Composable
fun ReminderEditor(
    title: String,
    initialDraft: ReminderDraft,
    saveLabel: String,
    autofocusTitle: Boolean,
    autofocusTitleAtEnd: Boolean = false,
    onBack: () -> Unit,
    onSave: (ReminderDraft) -> Unit,
    onArchive: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onDuplicate: ((ReminderDraft) -> Unit)? = null,
    lowercaseInput: Boolean = false,
    bottomContent: (@Composable () -> Unit)? = null,
    clock: Clock = SystemZoneClock,
) {
    val context = LocalContext.current
    val toast = LocalToast.current
    val datePattern = remember { AppPreferences.dateFormat }
    val firstDayOfWeek = remember { AppPreferences.firstDayOfWeek.toDayOfWeek() }
    val is24Hour = rememberIs24HourFormat()
    val inputCapitalization = if (lowercaseInput) {
        KeyboardCapitalization.None
    } else {
        KeyboardCapitalization.Sentences
    }

    var draft by rememberSaveable(stateSaver = ReminderDraftSaver) {
        mutableStateOf(initialDraft)
    }
    val baseline = rememberSaveable(saver = ReminderDraftSaver) { initialDraft }
    var showColor by remember { mutableStateOf(false) }
    var showIcon by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var repeatPresent by rememberSaveable { mutableStateOf(false) }
    var repeatVisible by rememberSaveable { mutableStateOf(false) }
    var repeatInitial by rememberSaveable(stateSaver = RepetitionSaver) {
        mutableStateOf(
            draft.repetition
                ?: Repetition(RepetitionType.DAILY, 1, weekStart = firstDayOfWeek),
        )
    }
    var urgentPresent by rememberSaveable { mutableStateOf(false) }
    var urgentSeed by rememberSaveable(stateSaver = UrgencySaver) {
        mutableStateOf(initialDraft.urgency ?: Urgency())
    }
    var urgentSeedSet by rememberSaveable { mutableStateOf(initialDraft.urgency != null) }
    var showSnooze by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmNoFuture by remember { mutableStateOf(false) }
    var pendingExit by remember { mutableStateOf<EditorExit?>(null) }
    var imeWasVisible by remember { mutableStateOf(false) }
    var restoreKeyboard by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }
    val view = LocalView.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    var leaving by remember { mutableStateOf(false) }
    var frozenImeHeight by remember { mutableStateOf(0.dp) }
    val freezeIme: () -> Unit = {
        val imePx = ViewCompat.getRootWindowInsets(view)
            ?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
        frozenImeHeight = with(density) { imePx.toDp() }
        leaving = true
    }
    val openRepeat: (Repetition) -> Unit = { seed ->
        repeatInitial = seed
        repeatPresent = true
        repeatVisible = true
    }
    val openUrgent: () -> Unit = {
        keyboard?.hide()
        focusManager.clearFocus()
        urgentPresent = true
    }
    val runExit: (EditorExit) -> Unit = { exit ->
        freezeIme()
        focusManager.clearFocus()
        keyboard?.hide()
        when (exit) {
            EditorExit.BACK -> onBack()
            EditorExit.ARCHIVE -> onArchive?.invoke()
            EditorExit.DELETE -> onDelete?.invoke()
            EditorExit.DUPLICATE -> onDuplicate?.invoke(baseline)
        }
    }
    val requestExit: (EditorExit) -> Unit = { exit ->
        when {
            draft == baseline -> runExit(exit)
            confirmDiscard -> Unit
            else -> {
                imeWasVisible = ViewCompat.getRootWindowInsets(view)
                    ?.isVisible(WindowInsetsCompat.Type.ime()) == true
                if (imeWasVisible) keyboard?.hide()
                pendingExit = exit
                confirmDiscard = true
            }
        }
    }
    val requestBack: () -> Unit = { requestExit(EditorExit.BACK) }

    BackHandler(onBack = requestBack)
    val repeatEndValid = remember(draft.dateTime, draft.repetition) { draft.hasValidRepeatEnd }
    val canSave = draft.title.isNotBlank() && draft.hasCompleteSchedule && repeatEndValid
    val scheduled = draft.isScheduled
    val repetition = draft.repetition
    val shownDate = rememberLastNonNull(draft.date)
    val shownTime = rememberLastNonNull(draft.time)
    val shownRepetition = rememberLastNonNull(repetition)
    val urgency = draft.urgency
    val urgencySummary = urgency?.let { urgentSummary(context, it) }
    val today = LocalDate.now(clock)
    val dateSummary = remember(shownDate, today, datePattern) {
        shownDate?.let { DateTimeText.dateSummary(context, it, today, datePattern) }
    }
    val timeSummary = remember(shownTime, is24Hour) {
        shownTime?.let { DateTimeText.time(context, it) }
    }
    val repetitionTitle = remember(shownRepetition, firstDayOfWeek, draft.dateTime) {
        shownRepetition?.let {
            DateTimeText.repetition(
                context,
                it.copy(weekStart = firstDayOfWeek),
                draft.dateTime,
                datePattern = datePattern,
            )
        }
    }
    var savePending by remember { mutableStateOf(false) }
    val save: () -> Unit = {
        savePending = true
        val pendingDraft = draft.copy(
            repetition = draft.repetition?.copy(weekStart = firstDayOfWeek),
        )
        freezeIme()
        focusManager.clearFocus()
        keyboard?.hide()
        onSave(pendingDraft)
    }
    val requestSave: () -> Unit = {
        if (canSave && !savePending) {
            val anchor = draft.dateTime
            val rule = draft.repetition
            val now = LocalDateTime.now(clock)
            val noFuture = when {
                anchor == null || rule == null -> false
                anchor.isAfter(now) -> {
                    RepeatSchedule.previewOccurrences(anchor, rule, 2).size < 2
                }
                else -> RepeatSchedule.nextOccurrenceAfter(anchor, rule, now) == null
            }
            if (noFuture) {
                freezeIme()
                focusManager.clearFocus()
                keyboard?.hide()
                confirmNoFuture = true
            } else {
                save()
            }
        }
    }

    LaunchedEffect(restoreKeyboard) {
        if (!restoreKeyboard) return@LaunchedEffect
        val start = SystemClock.uptimeMillis()
        while (!view.hasWindowFocus() && SystemClock.uptimeMillis() - start < 600) {
            delay(16)
        }
        keyboard?.show()
        restoreKeyboard = false
    }

    LaunchedEffect(repeatPresent, repeatVisible) {
        if (repeatPresent && !repeatVisible) {
            delay(REPEAT_EXIT_MS)
            repeatPresent = false
        }
    }
    val hidesKeyboard = showColor || showIcon || showDate || showSnooze
    LaunchedEffect(hidesKeyboard) {
        if (hidesKeyboard) keyboard?.hide()
    }

    val takesKeyboard = showTime
    LaunchedEffect(takesKeyboard) {
        if (takesKeyboard) focusManager.clearFocus()
    }

    val ringLabel = stringResource(R.string.alert_ring_vibrate)
    val vibrateLabel = stringResource(R.string.alert_vibrate_only)
    val silentLabel = stringResource(R.string.alert_silent)
    val alertOptions = remember(ringLabel, vibrateLabel, silentLabel) {
        listOf(
            ScheduledAlert.RING_VIBRATE to ringLabel,
            ScheduledAlert.VIBRATE_ONLY to vibrateLabel,
            ScheduledAlert.SILENT to silentLabel,
        )
    }
    val alertSummary = alertOptions.first { it.first == draft.alertStyle }.second
    val channelSummary = stringResource(
        if (scheduled) {
            when (draft.alertStyle) {
                ScheduledAlert.RING_VIBRATE -> R.string.channel_scheduled_ring_vibrate
                ScheduledAlert.VIBRATE_ONLY -> R.string.channel_scheduled_vibrate_only
                ScheduledAlert.SILENT -> R.string.channel_scheduled_silent
            }
        } else {
            R.string.channel_immediate
        },
    )

    if (autofocusTitle) AutofocusTitle(titleFocus)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            ScreenHeader(
                title,
                requestBack,
                Modifier.statusBarsPadding(),
                actions = {
                    if (onArchive != null) {
                        CircleIconButton(onClick = { requestExit(EditorExit.ARCHIVE) }) {
                            Icon(
                                painterResource(R.drawable.ic_archive),
                                stringResource(R.string.action_archive),
                                Modifier.size(24.dp),
                            )
                        }
                    }
                    if (onDelete != null) {
                        CircleIconButton(onClick = { requestExit(EditorExit.DELETE) }) {
                            Icon(
                                painterResource(R.drawable.ic_delete),
                                stringResource(R.string.action_delete),
                                Modifier.size(24.dp),
                            )
                        }
                    }
                },
            )
            Box(Modifier.weight(1f).fillMaxWidth().imePadding()) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                ) {
                    FormTextField(
                        value = draft.title,
                        onValueChange = { draft = draft.copy(title = it) },
                        placeholder = stringResource(R.string.field_title),
                        keyboardOptions = KeyboardOptions(
                            capitalization = inputCapitalization,
                        ),
                        modifier = Modifier.focusRequester(titleFocus),
                        moveCursorToEndOnFirstFocus = autofocusTitle && autofocusTitleAtEnd,
                    )
                    Spacer(Modifier.height(10.dp))
                    FormTextField(
                        value = draft.body,
                        onValueChange = { draft = draft.copy(body = it) },
                        placeholder = stringResource(R.string.field_body),
                        singleLine = false,
                        minLines = 2,
                        keyboardOptions = KeyboardOptions(
                            capitalization = inputCapitalization,
                        ),
                    )
                    Spacer(Modifier.height(16.dp))
                    SettingGroup {
                        Row(Modifier.fillMaxWidth()) {
                            SettingRow(
                                title = stringResource(R.string.field_color),
                                onClick = { showColor = true },
                                modifier = Modifier.weight(1f),
                                centerContent = true,
                                verticalPadding = 6.dp,
                                leading = {
                                    Spacer(
                                        Modifier.size(24.dp).clip(CircleShape)
                                            .background(Color(draft.color)),
                                    )
                                },
                            )
                            SettingRow(
                                title = stringResource(R.string.field_icon),
                                icon = ReminderIcons.iconOf(draft.icon),
                                onClick = { showIcon = true },
                                modifier = Modifier.weight(1f),
                                centerContent = true,
                                verticalPadding = 6.dp,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    SettingGroup {
                        SwitchSetting(
                            title = stringResource(R.string.setting_schedule),
                            checked = scheduled,
                            onCheckedChange = { checked ->
                                draft = if (checked) {
                                    val next = ReminderDraft.defaultSchedule(
                                        LocalDateTime.now(clock),
                                    )
                                    draft.copy(
                                        date = next.toLocalDate(),
                                        time = next.toLocalTime(),
                                    )
                                } else {
                                    draft.copy(date = null, time = null)
                                }
                            },
                            icon = R.drawable.ic_calendar,
                            enabled = repetition == null,
                        )
                        AnimatedVisibility(
                            visible = scheduled,
                            enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                                fadeIn(tween(150)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                        ) {
                            Row(Modifier.fillMaxWidth()) {
                                SettingRow(
                                    title = stringResource(R.string.setting_date),
                                    summary = dateSummary,
                                    icon = R.drawable.ic_calendar_event,
                                    onClick = { showDate = true },
                                    modifier = Modifier.weight(1f),
                                    centerContent = true,
                                )
                                SettingRow(
                                    title = stringResource(R.string.setting_time),
                                    summary = timeSummary,
                                    icon = R.drawable.ic_clock,
                                    onClick = { showTime = true },
                                    modifier = Modifier.weight(1f),
                                    centerContent = true,
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = scheduled,
                            enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                                fadeIn(tween(150)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                        ) {
                            Column {
                                SettingDivider()
                                SwitchSetting(
                                    title = stringResource(R.string.repeat_screen_title),
                                    checked = repetition != null,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            val seed = draft.repetition
                                                ?: Repetition(
                                                    RepetitionType.DAILY,
                                                    1,
                                                    weekStart = firstDayOfWeek,
                                                )
                                            keyboard?.hide()
                                            focusManager.clearFocus()
                                            openRepeat(seed)
                                        } else {
                                            draft = draft.copy(repetition = null)
                                        }
                                    },
                                    icon = R.drawable.ic_repeat,
                                    enabled = !draft.temporary,
                                    onDisabledClick = {
                                        toast.show(context.getString(R.string.repeat_temporary_disabled))
                                    },
                                )
                                AnimatedVisibility(
                                    visible = repetition != null,
                                    enter = expandVertically(
                                        tween(200, easing = FastOutSlowInEasing),
                                    ) + fadeIn(tween(150)),
                                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                                ) {
                                    shownRepetition?.let {
                                        SettingRow(
                                            title = repetitionTitle.orEmpty(),
                                            onClick = {
                                                keyboard?.hide()
                                                focusManager.clearFocus()
                                                openRepeat(draft.repetition ?: it)
                                            },
                                            reserveIconSpace = true,
                                        )
                                    }
                                }
                            }
                        }
                        SettingDivider()
                        SwitchSetting(
                            title = stringResource(R.string.setting_temporary),
                            checked = draft.temporary,
                            onCheckedChange = { draft = draft.copy(temporary = it) },
                            summary = stringResource(R.string.temporary_summary),
                            icon = R.drawable.ic_circle_dashed,
                            enabled = repetition == null,
                            onDisabledClick = {
                                toast.show(context.getString(R.string.temporary_repeat_disabled))
                            },
                        )
                        SettingDivider()
                        SwitchSetting(
                            title = stringResource(R.string.setting_dismissible),
                            checked = !draft.dismissible,
                            onCheckedChange = { draft = draft.copy(dismissible = !it) },
                            summary = stringResource(R.string.dismissible_summary),
                            icon = R.drawable.ic_pinned,
                        )
                        SettingDivider()
                        SwitchSetting(
                            title = stringResource(R.string.urgent_title),
                            checked = urgency != null,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    val seed = resolveRealertSeed(
                                        seedSet = urgentSeedSet,
                                        seed = urgentSeed,
                                        draft = draft,
                                    )
                                    urgentSeed = seed
                                    urgentSeedSet = true
                                    draft = draft.copy(urgency = seed)
                                } else {
                                    urgency?.let {
                                        urgentSeed = it
                                        urgentSeedSet = true
                                    }
                                    draft = draft.copy(urgency = null)
                                }
                            },
                            summary = urgencySummary ?: stringResource(R.string.urgent_off),
                            icon = R.drawable.ic_badge_exclamation,
                            onSettingsClick = openUrgent,
                            settingsContentDescription = stringResource(
                                R.string.realert_settings_description,
                            ),
                            animateSummary = true,
                        )
                    }
                    AnimatedVisibility(
                        visible = repetition != null,
                        enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                            fadeIn(tween(150)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                    ) {
                        HintNote(
                            stringResource(R.string.repeat_info),
                            Modifier.padding(top = 10.dp),
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    SettingGroup {
                        AnimatedVisibility(
                            visible = scheduled,
                            enter = expandVertically(tween(ALERT_STYLE_ENTER_MS, easing = FastOutSlowInEasing)) +
                                fadeIn(tween(150)),
                            exit = shrinkVertically(tween(ALERT_STYLE_EXIT_MS)) + fadeOut(tween(120)),
                        ) {
                            Column {
                                SettingRow(
                                    title = stringResource(R.string.alert_style),
                                    summary = alertSummary,
                                    icon = R.drawable.ic_notifications,
                                )
                                PillSelector(
                                    options = alertOptions,
                                    selected = draft.alertStyle,
                                    onSelect = { style -> draft = draft.copy(alertStyle = style) },
                                    iconOf = { style -> style.iconRes },
                                    chipPadding = PaddingValues(horizontal = 28.dp, vertical = 7.dp),
                                    modifier = Modifier.padding(
                                        start = 56.dp,
                                        end = 20.dp,
                                        top = 12.dp,
                                        bottom = 10.dp,
                                    ),
                                )
                                SettingDivider()
                            }
                        }
                        SettingRow(
                            title = stringResource(R.string.setting_notification_settings),
                            summary = channelSummary,
                            icon = R.drawable.ic_settings,
                            onClick = {
                                NotificationChannels.open(
                                    context,
                                    if (scheduled) {
                                        NotificationChannels.channelId(draft.alertStyle)
                                    } else {
                                        NotificationChannels.IMMEDIATE
                                    },
                                )
                            },
                        )
                        SettingDivider()
                        SettingRow(
                            title = stringResource(R.string.setting_snooze_duration),
                            summary = draft.snoozeMinutes?.let {
                                DateTimeText.snoozeDuration(context, it)
                            } ?: stringResource(R.string.snooze_ask_each_time),
                            icon = R.drawable.ic_hourglass,
                            onClick = { showSnooze = true },
                        )
                    }
                    bottomContent?.let { content ->
                        Spacer(Modifier.height(8.dp))
                        content()
                    }
                    onDuplicate?.let {
                        Spacer(Modifier.height(8.dp))
                        EditorTextLink(
                            icon = R.drawable.ic_duplicate,
                            label = stringResource(R.string.action_duplicate),
                            onClick = { requestExit(EditorExit.DUPLICATE) },
                        )
                    }
                    Spacer(Modifier.height(112.dp))
                    if (leaving) Spacer(Modifier.height(frozenImeHeight))
                }
                SaveFab(
                    visible = canSave && !savePending,
                    onClick = requestSave,
                    label = saveLabel,
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(16.dp),
                )
            }
        }
    }

    if (showColor) {
        ColorDialog(
            selected = draft.color,
            onSelect = { color ->
                draft = draft.copy(color = color)
                showColor = false
            },
            onDismiss = { showColor = false },
        )
    }

    if (showIcon) {
        IconDialog(
            selected = draft.icon,
            onSelect = { key ->
                draft = draft.copy(icon = key)
                showIcon = false
            },
            onDismiss = { showIcon = false },
        )
    }

    if (showDate) {
        DateTimePickerDialog(
            initialDate = draft.date
                ?: ReminderDraft.defaultSchedule(LocalDateTime.now(clock)).toLocalDate(),
            initialTime = draft.time ?: LocalDateTime.now(clock).toLocalTime(),
            firstDayOfWeek = firstDayOfWeek,
            datePattern = datePattern,
            onDateChange = { draft = draft.copy(date = it) },
            onConfirm = { value ->
                draft = draft.copy(date = value.toLocalDate(), time = value.toLocalTime())
                showDate = false
            },
            onDismiss = { showDate = false },
            clock = clock,
        )
    }

    if (showTime) {
        TimePickerDialog(
            initialDate = draft.date ?: LocalDate.now(clock),
            datePattern = datePattern,
            firstDayOfWeek = firstDayOfWeek,
            onConfirm = { value ->
                draft = draft.copy(date = value.toLocalDate(), time = value.toLocalTime())
                showTime = false
            },
            onDismiss = { showTime = false },
            clock = clock,
            is24Hour = is24Hour,
            initialTime = draft.time,
        )
    }

    if (showSnooze) {
        SnoozeDialog(
            initialMinutes = draft.snoozeMinutes,
            onConfirm = { value ->
                draft = draft.copy(snoozeMinutes = value)
                showSnooze = false
            },
            onDismiss = { showSnooze = false },
        )
    }

    if (confirmDiscard) {
        NotifsyDialog(
            title = stringResource(R.string.discard_changes_title),
            onDismiss = {
                confirmDiscard = false
                pendingExit = null
                restoreKeyboard = imeWasVisible
            },
            confirmText = stringResource(R.string.action_keep_editing),
            onConfirm = {
                confirmDiscard = false
                pendingExit = null
                restoreKeyboard = imeWasVisible
            },
            dismissText = stringResource(R.string.action_discard),
            onDismissButton = {
                confirmDiscard = false
                restoreKeyboard = false
                pendingExit?.let(runExit)
                pendingExit = null
            },
        ) {
            Text(
                stringResource(R.string.discard_changes_message),
                fontSize = 14.sp,
                lineHeight = 18.sp,
            )
        }
    }

    if (confirmNoFuture) {
        NotifsyDialog(
            title = stringResource(R.string.no_future_occurrences_title),
            onDismiss = { confirmNoFuture = false },
            confirmText = stringResource(R.string.action_keep_editing),
            onConfirm = { confirmNoFuture = false },
            dismissText = stringResource(R.string.action_save_anyway),
            onDismissButton = {
                confirmNoFuture = false
                save()
            },
        ) {
            Text(
                stringResource(R.string.no_future_occurrences_message),
                fontSize = 14.sp,
                lineHeight = 18.sp,
            )
        }
    }

    if (repeatPresent) {
        FullScreenOverlay(
            visible = repeatVisible,
            onDismissRequest = { repeatVisible = false },
        ) {
            RepeatScreen(
                initial = repeatInitial,
                anchor = draft.dateTime ?: ReminderDraft.defaultSchedule(LocalDateTime.now(clock)),
                calendarFirstDay = firstDayOfWeek,
                datePattern = datePattern,
                clock = clock,
                onDone = { value ->
                    draft = draft.copy(repetition = value)
                    repeatVisible = false
                },
                onBack = {
                    repeatVisible = false
                },
            )
        }
    }

    if (urgentPresent) {
        val initialUrgency = draft.urgency ?: resolveRealertSeed(
            seedSet = urgentSeedSet,
            seed = urgentSeed,
            draft = draft,
        )
        UrgentScreen(
            initial = initialUrgency,
            onDone = { value ->
                urgentSeed = value
                urgentSeedSet = true
                draft = draft.copy(urgency = value)
                urgentPresent = false
            },
            onBack = {
                urgentPresent = false
            },
        )
    }
}

@Composable
private fun SaveFab(
    visible: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(initialScale = 0.5f) + fadeIn(),
        exit = scaleOut(targetScale = 0.5f) + fadeOut(),
    ) {
        ExtendedFloatingActionButton(
            onClick = onClick,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.onSurface,
            contentColor = NotifsyTheme.colors.background,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
                focusedElevation = 0.dp,
                hoveredElevation = 0.dp,
            ),
            icon = {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            },
            text = {
                Text(label, fontWeight = FontWeight.SemiBold)
            },
        )
    }
}

@Composable
private fun AutofocusTitle(focusRequester: FocusRequester) {
    val view = LocalView.current
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(Unit) {
        fun showKeyboard() {
            focusRequester.requestFocus()
            keyboard?.show()
        }
        if (view.hasWindowFocus()) {
            showKeyboard()
            onDispose { }
        } else {
            val observer = view.viewTreeObserver
            val listener = object : ViewTreeObserver.OnWindowFocusChangeListener {
                override fun onWindowFocusChanged(hasFocus: Boolean) {
                    if (!hasFocus) return
                    observer.removeOnWindowFocusChangeListener(this)
                    showKeyboard()
                }
            }
            observer.addOnWindowFocusChangeListener(listener)
            onDispose { observer.removeOnWindowFocusChangeListener(listener) }
        }
    }
}

private const val REPEAT_EXIT_MS = 320L
private const val ALERT_STYLE_ENTER_MS = 200
private const val ALERT_STYLE_EXIT_MS = 180

private enum class EditorExit { BACK, ARCHIVE, DELETE, DUPLICATE }

private fun resolveRealertSeed(
    seedSet: Boolean,
    seed: Urgency,
    draft: ReminderDraft,
): Urgency = if (seedSet) {
    seed
} else {
    val preset = AppPreferences.newReminderDefaults().realertPreset
    Urgency(
        intervalMinutes = preset.intervalMinutes,
        maxRealerts = preset.maxRealerts,
        soundMode = preset.soundMode
            ?: if (draft.isScheduled) draft.alertStyle else ScheduledAlert.SILENT,
    )
}

private fun String.toDayOfWeek(): DayOfWeek = when (this) {
    "sunday" -> DayOfWeek.SUNDAY
    "saturday" -> DayOfWeek.SATURDAY
    else -> DayOfWeek.MONDAY
}


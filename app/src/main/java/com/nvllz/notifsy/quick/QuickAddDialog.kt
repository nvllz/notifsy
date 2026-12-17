package com.nvllz.notifsy.quick

import android.view.ViewTreeObserver
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.data.ScheduledAlert
import com.nvllz.notifsy.data.Urgency
import com.nvllz.notifsy.ui.components.ColorDialog
import com.nvllz.notifsy.ui.components.DateTimePickerDialog
import com.nvllz.notifsy.ui.components.EditorTextLink
import com.nvllz.notifsy.ui.components.FormTextField
import com.nvllz.notifsy.ui.components.IconDialog
import com.nvllz.notifsy.ui.components.PillSelector
import com.nvllz.notifsy.ui.components.PrimaryButton
import com.nvllz.notifsy.ui.components.SecondaryButton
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
import com.nvllz.notifsy.ui.edit.ReminderDraft
import com.nvllz.notifsy.ui.edit.ReminderDraftSaver
import com.nvllz.notifsy.ui.edit.UrgencySaver
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.ui.theme.ReminderPalette
import com.nvllz.notifsy.util.AppPreferences
import com.nvllz.notifsy.util.DateTimeText
import com.nvllz.notifsy.util.QuickBodyMode
import com.nvllz.notifsy.util.SystemZoneClock
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
private val quickAddActionPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

@Composable
fun QuickAddDialog(
    onSave: (ReminderDraft) -> Unit,
    onMoreOptions: (ReminderDraft) -> Unit,
    onDismiss: () -> Unit,
    clock: Clock = SystemZoneClock,
) {
    val context = LocalContext.current
    val defaults = remember { AppPreferences.newReminderDefaults() }
    val bodyMode = remember { AppPreferences.quickBodyMode }
    val showColorIcon = remember { AppPreferences.quickShowColorIcon }
    val showRealert = remember { AppPreferences.quickShowRealert }
    val showSnoozeOption = remember { AppPreferences.quickShowSnooze }
    val showScheduleSwitch = remember { AppPreferences.quickShowSchedule }
    val firstDayOfWeek = remember { AppPreferences.firstDayOfWeek.toDayOfWeek() }
    val datePattern = remember { AppPreferences.dateFormat }
    val is24Hour = rememberIs24HourFormat()
    val inputCapitalization = if (defaults.lowercase) {
        KeyboardCapitalization.None
    } else {
        KeyboardCapitalization.Sentences
    }
    val seed = remember {
        ReminderDraft(
            color = if (defaults.randomColor) ReminderPalette.random() else defaults.color,
            icon = defaults.icon,
            alertStyle = defaults.alertStyle,
            dismissible = defaults.dismissible,
            temporary = defaults.temporary,
            snoozeMinutes = defaults.snoozeMinutes,
        )
    }
    var draft by rememberSaveable(stateSaver = ReminderDraftSaver) { mutableStateOf(seed) }
    var showColor by remember { mutableStateOf(false) }
    var showIcon by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var showSnooze by remember { mutableStateOf(false) }
    var showUrgent by remember { mutableStateOf(false) }
    var showBody by rememberSaveable { mutableStateOf(seed.body.isNotBlank()) }
    var urgentSeed by rememberSaveable(stateSaver = UrgencySaver) {
        mutableStateOf(seed.urgency ?: Urgency())
    }
    var urgentSeedSet by rememberSaveable { mutableStateOf(seed.urgency != null) }
    val titleFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val ink = MaterialTheme.colorScheme.onSurface
    val scheduled = draft.isScheduled
    val bodyVisible = when (bodyMode) {
        QuickBodyMode.ALWAYS_VISIBLE -> true
        QuickBodyMode.COLLAPSIBLE -> showBody
        QuickBodyMode.HIDDEN -> false
    }
    val effectiveDraft = draft.copy(
        body = if (bodyMode == QuickBodyMode.HIDDEN) "" else draft.body,
        date = if (showScheduleSwitch) draft.date else null,
        time = if (showScheduleSwitch) draft.time else null,
        urgency = if (showRealert) draft.urgency else null,
    )
    val urgencySummary = draft.urgency?.let { urgentSummary(context, it) }
    fun realertSeed(): Urgency = if (urgentSeedSet) {
        urgentSeed
    } else {
        Urgency(
            intervalMinutes = defaults.realertPreset.intervalMinutes,
            maxRealerts = defaults.realertPreset.maxRealerts,
            soundMode = defaults.realertPreset.soundMode
                ?: if (effectiveDraft.isScheduled) draft.alertStyle else ScheduledAlert.SILENT,
        )
    }
    val shownDate = rememberLastNonNull(draft.date)
    val shownTime = rememberLastNonNull(draft.time)
    val today = LocalDate.now(clock)
    val dateSummary = remember(shownDate, today, datePattern) {
        shownDate?.let { DateTimeText.dateSummary(context, it, today, datePattern) }
    }
    val timeSummary = remember(shownTime, is24Hour) {
        shownTime?.let { DateTimeText.time(context, it) }
    }
    val canSave = effectiveDraft.title.isNotBlank() && effectiveDraft.hasCompleteSchedule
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
    val bodyToggle = stringResource(
        if (showBody) R.string.quick_add_body_hide else R.string.quick_add_body_show,
    )
    val shape = RoundedCornerShape(28.dp)

    fun hideInput() {
        focusManager.clearFocus()
        keyboard?.hide()
    }

    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.8f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    ) {
        Box(
            Modifier.fillMaxSize().safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.widthIn(max = 440.dp).fillMaxWidth()
                    .clip(shape)
                    .background(NotifsyTheme.colors.dialogSurface)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f),
                        shape,
                    )
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(18.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        stringResource(R.string.quick_add_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        val titleModifier = if (bodyMode == QuickBodyMode.COLLAPSIBLE) {
                            Modifier.weight(1f)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                        FormTextField(
                            value = draft.title,
                            onValueChange = { draft = draft.copy(title = it) },
                            placeholder = stringResource(R.string.field_title),
                            keyboardOptions = KeyboardOptions(
                                capitalization = inputCapitalization,
                            ),
                            modifier = titleModifier.focusRequester(titleFocus),
                        )
                        if (bodyMode == QuickBodyMode.COLLAPSIBLE) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier.padding(top = 7.dp).size(42.dp)
                                    .clip(CircleShape)
                                    .background(ink.copy(alpha = 0.04f))
                                    .border(1.dp, ink.copy(alpha = 0.1f), CircleShape)
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel = bodyToggle,
                                        onClick = {
                                            if (showBody) hideInput()
                                            showBody = !showBody
                                        },
                                    )
                                    .semantics { contentDescription = bodyToggle },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_chevron_down),
                                    contentDescription = null,
                                    tint = ink.copy(alpha = 0.6f),
                                    modifier = Modifier.size(18.dp)
                                        .rotate(if (showBody) 180f else 0f),
                                )
                            }
                        }
                    }
                    if (bodyMode != QuickBodyMode.HIDDEN) {
                        AnimatedVisibility(
                            visible = bodyVisible,
                            enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                                fadeIn(tween(150)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                        ) {
                            Column {
                                Spacer(Modifier.height(8.dp))
                                FormTextField(
                                    value = draft.body,
                                    onValueChange = { draft = draft.copy(body = it) },
                                    placeholder = stringResource(R.string.field_body),
                                    singleLine = false,
                                    minLines = 1,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = inputCapitalization,
                                    ),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (showColorIcon) {
                        SettingGroup {
                            Row(Modifier.fillMaxWidth()) {
                                SettingRow(
                                    title = stringResource(R.string.field_color),
                                    onClick = {
                                        hideInput()
                                        showColor = true
                                    },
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
                                    onClick = {
                                        hideInput()
                                        showIcon = true
                                    },
                                    modifier = Modifier.weight(1f),
                                    centerContent = true,
                                    verticalPadding = 6.dp,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    SettingGroup {
                        Row(
                            Modifier.fillMaxWidth().padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            QuickTogglePill(
                                label = stringResource(R.string.setting_dismissible),
                                icon = R.drawable.ic_pinned,
                                checked = !draft.dismissible,
                                onCheckedChange = { draft = draft.copy(dismissible = !it) },
                                modifier = Modifier.weight(1f),
                            )
                            QuickTogglePill(
                                label = stringResource(R.string.setting_temporary),
                                icon = R.drawable.ic_circle_dashed,
                                checked = draft.temporary,
                                onCheckedChange = { draft = draft.copy(temporary = it) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (showRealert || showSnoozeOption) {
                        SettingGroup {
                            if (showRealert) {
                                SwitchSetting(
                                    title = stringResource(R.string.urgent_title),
                                    checked = draft.urgency != null,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            val seedUrgency = realertSeed()
                                            urgentSeed = seedUrgency
                                            urgentSeedSet = true
                                            draft = draft.copy(urgency = seedUrgency)
                                        } else {
                                            draft.urgency?.let {
                                                urgentSeed = it
                                                urgentSeedSet = true
                                            }
                                            draft = draft.copy(urgency = null)
                                        }
                                    },
                                    summary = urgencySummary
                                        ?: stringResource(R.string.urgent_off),
                                    icon = R.drawable.ic_badge_exclamation,
                                    onSettingsClick = {
                                        hideInput()
                                        showUrgent = true
                                    },
                                    settingsContentDescription = stringResource(
                                        R.string.realert_settings_description,
                                    ),
                                    animateSummary = true,
                                )
                            }
                            if (showRealert && showSnoozeOption) {
                                SettingDivider()
                            }
                            if (showSnoozeOption) {
                                SettingRow(
                                    title = stringResource(R.string.setting_snooze_duration),
                                    summary = draft.snoozeMinutes?.let {
                                        DateTimeText.snoozeDuration(context, it)
                                    } ?: stringResource(R.string.snooze_ask_each_time),
                                    icon = R.drawable.ic_hourglass,
                                    onClick = {
                                        hideInput()
                                        showSnooze = true
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (showScheduleSwitch) {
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
                                verticalPadding = if (scheduled) 13.dp else 9.dp,
                            )
                            AnimatedVisibility(
                                visible = scheduled,
                                enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                                    fadeIn(tween(150)),
                                exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                            ) {
                                Column {
                                    Row(Modifier.fillMaxWidth()) {
                                        SettingRow(
                                            title = stringResource(R.string.setting_date),
                                            summary = dateSummary,
                                            summaryFontSize = 12.sp,
                                            summaryTopPadding = 0.dp,
                                            icon = R.drawable.ic_calendar_event,
                                            onClick = { showDate = true },
                                            modifier = Modifier.weight(1f),
                                            centerContent = true,
                                            verticalPadding = 6.dp,
                                        )
                                        SettingRow(
                                            title = stringResource(R.string.setting_time),
                                            summary = timeSummary,
                                            summaryFontSize = 12.sp,
                                            summaryTopPadding = 0.dp,
                                            icon = R.drawable.ic_clock,
                                            onClick = { showTime = true },
                                            modifier = Modifier.weight(1f),
                                            centerContent = true,
                                            verticalPadding = 6.dp,
                                        )
                                    }
                                    PillSelector(
                                        options = alertOptions,
                                        selected = draft.alertStyle,
                                        onSelect = { style -> draft = draft.copy(alertStyle = style) },
                                        iconOf = { style -> style.iconRes },
                                        chipPadding = PaddingValues(horizontal = 28.dp, vertical = 7.dp),
                                        modifier = Modifier.padding(
                                            start = 20.dp,
                                            top = 13.dp,
                                            end = 20.dp,
                                            bottom = 10.dp,
                                        ),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    EditorTextLink(
                        icon = R.drawable.ic_edit,
                        label = stringResource(R.string.more_options),
                        onClick = {
                            hideInput()
                            onMoreOptions(effectiveDraft)
                        },
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SecondaryButton(
                        stringResource(R.string.cancel),
                        onDismiss,
                        Modifier.weight(1f),
                        contentPadding = quickAddActionPadding,
                    )
                    PrimaryButton(
                        stringResource(R.string.action_save),
                        {
                            if (canSave) {
                                hideInput()
                                onSave(effectiveDraft)
                            }
                        },
                        Modifier.weight(1f),
                        enabled = canSave,
                        contentPadding = quickAddActionPadding,
                    )
                }
            }
        }
    }

    AutofocusTitle(titleFocus)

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

    if (showUrgent) {
        val initialUrgency = draft.urgency ?: realertSeed()
        UrgentScreen(
            initial = initialUrgency,
            onDone = { value ->
                urgentSeed = value
                urgentSeedSet = true
                draft = draft.copy(urgency = value)
                showUrgent = false
            },
            onBack = { showUrgent = false },
        )
    }
}

@Composable
private fun QuickTogglePill(
    label: String,
    icon: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fill by animateColorAsState(
        if (checked) MaterialTheme.colorScheme.onSurface else Color.Transparent,
        tween(200),
        label = "quickPillFill",
    )
    val ink by animateColorAsState(
        if (checked) NotifsyTheme.colors.background else NotifsyTheme.colors.accent,
        tween(200),
        label = "quickPillInk",
    )
    Row(
        modifier.fillMaxWidth().heightIn(min = 42.dp)
            .clip(CircleShape)
            .background(fill)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = if (checked) FontWeight.Bold else FontWeight.SemiBold,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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

private fun String.toDayOfWeek(): DayOfWeek = when (this) {
    "sunday" -> DayOfWeek.SUNDAY
    "saturday" -> DayOfWeek.SATURDAY
    else -> DayOfWeek.MONDAY
}


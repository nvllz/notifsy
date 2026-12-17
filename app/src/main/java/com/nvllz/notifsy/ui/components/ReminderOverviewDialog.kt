package com.nvllz.notifsy.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.Reminder
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.data.ScheduledAlert
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.DateTimeText
import java.time.LocalDateTime

@Composable
fun ReminderOverviewDialog(
    reminder: Reminder,
    now: () -> LocalDateTime,
    datePattern: String,
    visibleState: MutableTransitionState<Boolean>,
    onEdit: (() -> Unit)?,
    onArchive: (() -> Unit)?,
    onDelete: () -> Unit,
    onDone: (() -> Unit)? = null,
    onSnooze: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onRestore: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val nowValue = now()
    val color = Color(reminder.colorArgb)
    val dateTime = reminder.dateTime
    val snoozedUntil = reminder.snoozedUntil
    val shownAlert = reminder.urgency?.soundMode
        ?: if (dateTime == null) ScheduledAlert.SILENT else reminder.alertStyle
    val alertLabel = when (shownAlert) {
        ScheduledAlert.RING_VIBRATE -> R.string.alert_ring_vibrate
        ScheduledAlert.VIBRATE_ONLY -> R.string.alert_vibrate_only
        ScheduledAlert.SILENT -> R.string.alert_silent
    }
    val alertIcon = shownAlert.iconRes
    var expanded by remember { mutableStateOf(false) }
    var expandable by remember { mutableStateOf(false) }
    var titleOverflow by remember { mutableStateOf(false) }
    var bodyOverflow by remember { mutableStateOf(false) }
    val canExpand = expanded || titleOverflow || bodyOverflow
    val showExpandIndicator = !expanded && (titleOverflow || bodyOverflow)
    var indicatorReady by remember { mutableStateOf(false) }
    var selectionEpoch by remember { mutableStateOf(0) }
    var showCreatedSeconds by remember(reminder.id) { mutableStateOf(false) }
    val titleInteraction = remember { MutableInteractionSource() }
    val bodyInteraction = remember { MutableInteractionSource() }
    val clearSelection: () -> Unit = { selectionEpoch += 1 }
    LaunchedEffect(titleOverflow, bodyOverflow) {
        if (titleOverflow || bodyOverflow) expandable = true
    }
    LaunchedEffect(showExpandIndicator) {
        if (showExpandIndicator) indicatorReady = true
    }
    val maxCardHeight = (LocalConfiguration.current.screenHeightDp - 48)
        .coerceAtLeast(240).dp
    val cardScale = remember { Animatable(0.94f) }
    LaunchedEffect(visibleState.targetState) {
        if (visibleState.targetState) {
            cardScale.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        } else {
            cardScale.animateTo(0.94f, tween(160))
        }
    }

    BackHandler(
        enabled = visibleState.targetState || visibleState.currentState,
        onBack = onDismiss,
    )
    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(160)),
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.8f))
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            )
            Box(
                Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                val shape = RoundedCornerShape(28.dp)
                Column(
                    Modifier.widthIn(max = 440.dp).fillMaxWidth()
                        .graphicsLayer {
                            scaleX = cardScale.value
                            scaleY = cardScale.value
                        }
                        .clip(shape)
                        .background(NotifsyTheme.colors.dialogSurface)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f),
                            shape,
                        )
                        .semantics { dialog() }
                        .pointerInput(Unit) { detectTapGestures { clearSelection() } }
                        .heightIn(max = maxCardHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(48.dp)) {
                                if (reminder.temporary) {
                                    Box(
                                        Modifier.matchParentSize().dashedCircleOutline(color),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painterResource(ReminderIcons.iconOf(reminder.icon)),
                                            contentDescription = null,
                                            tint = color,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                } else {
                                    Box(
                                        Modifier.matchParentSize().clip(CircleShape)
                                            .background(color),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painterResource(ReminderIcons.iconOf(reminder.icon)),
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Box(Modifier.weight(1f).animateContentSize()) {
                                key(selectionEpoch) {
                                    SelectionContainer {
                                        Text(
                                            reminder.title,
                                            modifier = Modifier.clickable(
                                                interactionSource = titleInteraction,
                                                indication = null,
                                            ) {
                                                if (canExpand) expanded = !expanded
                                                clearSelection()
                                            },
                                            fontSize = 20.sp,
                                            lineHeight = 26.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = if (expanded) Int.MAX_VALUE else 2,
                                            overflow = TextOverflow.Ellipsis,
                                            onTextLayout = { titleOverflow = it.hasVisualOverflow },
                                        )
                                    }
                                }
                            }
                        }
                        if (reminder.body.isNotBlank()) {
                            Box(
                                Modifier.padding(start = 62.dp, top = 4.dp)
                                    .fillMaxWidth()
                                    .animateContentSize(),
                            ) {
                                key(selectionEpoch) {
                                    SelectionContainer(Modifier.fillMaxWidth()) {
                                        Text(
                                            reminder.body,
                                            modifier = Modifier.fillMaxWidth()
                                                .clickable(
                                                    interactionSource = bodyInteraction,
                                                    indication = null,
                                                ) {
                                                    if (canExpand) expanded = !expanded
                                                    clearSelection()
                                                },
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp,
                                            color = NotifsyTheme.colors.accent,
                                            maxLines = if (expanded) Int.MAX_VALUE else 3,
                                            overflow = TextOverflow.Ellipsis,
                                            onTextLayout = { bodyOverflow = it.hasVisualOverflow },
                                        )
                                    }
                                }
                            }
                        }
                        if (expandable) {
                            Box(
                                Modifier.padding(start = 62.dp, top = 6.dp)
                                    .fillMaxWidth()
                                    .height(18.dp)
                                    .clickable(
                                        enabled = showExpandIndicator,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        expanded = !expanded
                                        clearSelection()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showExpandIndicator,
                                    enter = if (indicatorReady) {
                                        fadeIn(tween(180)) +
                                            scaleIn(tween(180), initialScale = 0.7f)
                                    } else {
                                        EnterTransition.None
                                    },
                                    exit = fadeOut(tween(140)) +
                                        scaleOut(tween(140), targetScale = 0.7f),
                                ) {
                                    Icon(
                                        painterResource(R.drawable.ic_chevron_down),
                                        contentDescription = null,
                                        tint = NotifsyTheme.colors.accent.copy(alpha = 0.6f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    )
                    Spacer(Modifier.height(16.dp))

                    if (snoozedUntil != null && snoozedUntil.isAfter(nowValue)) {
                        OverviewPrefixed(
                            icon = R.drawable.ic_hourglass,
                            prefix = stringResource(R.string.overview_snoozed_until),
                            value = DateTimeText.relative(context, snoozedUntil, datePattern, nowValue),
                        )
                    }
                    if (dateTime == null) {
                        OverviewPrefixed(
                            icon = R.drawable.ic_notifications,
                            prefix = stringResource(R.string.section_immediate),
                            value = "",
                        )
                    } else {
                        val scheduledValue = context.getString(
                            R.string.time_at,
                            DateTimeText.dateSummary(
                                context,
                                dateTime.toLocalDate(),
                                nowValue.toLocalDate(),
                                datePattern,
                            ),
                            DateTimeText.time(context, dateTime.toLocalTime()),
                        )
                        OverviewPrefixed(
                            icon = R.drawable.ic_clock,
                            prefix = stringResource(
                                if (reminder.repetition != null) {
                                    R.string.action_next
                                } else {
                                    R.string.section_scheduled
                                },
                            ),
                            value = scheduledValue,
                            fitValue = true,
                        )
                    }
                    reminder.repetition?.let { repetition ->
                        OverviewValue(
                            icon = R.drawable.ic_repeat,
                            value = DateTimeText.repetition(
                                context,
                                repetition,
                                reminder.dateTime,
                                datePattern = datePattern,
                            ),
                        )
                        repetition.until?.let { until ->
                            OverviewPrefixed(
                                icon = R.drawable.ic_calendar_off,
                                prefix = stringResource(R.string.overview_expiry),
                                value = context.getString(
                                    R.string.time_at,
                                    DateTimeText.date(until.toLocalDate(), datePattern),
                                    DateTimeText.time(context, until.toLocalTime()),
                                ),
                            )
                        }
                    }
                    reminder.urgency?.let {
                        OverviewValue(
                            icon = R.drawable.ic_badge_exclamation,
                            value = stringResource(R.string.urgent_title),
                        )
                    }
                    OverviewValue(
                        icon = alertIcon,
                        value = stringResource(alertLabel),
                    )
                    OverviewValue(
                        icon = if (reminder.dismissible) R.drawable.ic_dismiss else R.drawable.ic_pinned,
                        value = stringResource(
                            if (reminder.dismissible) R.string.badge_dismissible
                            else R.string.setting_dismissible,
                        ),
                    )
                    if (reminder.temporary) {
                        OverviewValue(
                            icon = R.drawable.ic_circle_dashed,
                            value = stringResource(R.string.setting_temporary),
                        )
                    }
                    if (reminder.archived) {
                        reminder.archivedAt?.let { archivedAt ->
                            OverviewPrefixed(
                                icon = R.drawable.ic_archive,
                                prefix = stringResource(R.string.archived_title),
                                value = DateTimeText.relative(
                                    context,
                                    archivedAt,
                                    datePattern,
                                    nowValue,
                                ),
                            )
                        }
                    }
                    val createdValue = DateTimeText.relative(
                        context,
                        reminder.createdAt,
                        datePattern,
                        nowValue,
                        showSeconds = showCreatedSeconds,
                    )
                    OverviewPrefixed(
                        icon = R.drawable.ic_calendar,
                        prefix = stringResource(R.string.overview_created),
                        value = createdValue,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fitValue = true,
                        onClick = { showCreatedSeconds = !showCreatedSeconds },
                        showIndication = false,
                    )
                    Spacer(Modifier.height(16.dp))
                    if (reminder.archived) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            onRestore?.let { restore ->
                                OverviewAction(
                                    icon = R.drawable.ic_unarchive,
                                    label = stringResource(R.string.action_restore),
                                    tint = NotifsyTheme.colors.accent,
                                    onClick = restore,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            OverviewAction(
                                icon = R.drawable.ic_delete,
                                label = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error,
                                onClick = onDelete,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        if (reminder.lastFiredAt != null && (onDone != null || onSnooze != null)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                onDone?.let { done ->
                                    OverviewAction(
                                        icon = R.drawable.ic_check,
                                        label = stringResource(R.string.action_done),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        onClick = done,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                onSnooze?.let { snooze ->
                                    OverviewAction(
                                        icon = R.drawable.ic_hourglass,
                                        label = stringResource(R.string.notification_action_snooze),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        onClick = snooze,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            onEdit?.let { edit ->
                                OverviewAction(
                                    icon = R.drawable.ic_edit,
                                    label = stringResource(R.string.action_edit),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    onClick = edit,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (onArchive != null) {
                                OverviewAction(
                                    icon = R.drawable.ic_archive,
                                    label = stringResource(R.string.action_archive),
                                    tint = NotifsyTheme.colors.accent,
                                    onClick = onArchive,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        OverviewAction(
                            icon = R.drawable.ic_delete,
                            label = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                            onClick = onDelete,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FittedValueText(
    text: String,
    modifier: Modifier = Modifier,
    maxFontSize: TextUnit = 14.sp,
    minFontSize: TextUnit = 10.sp,
    lineHeight: TextUnit = 19.sp,
) {
    val measurer = rememberTextMeasurer()
    val baseStyle = LocalTextStyle.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        val availableWidth = constraints.maxWidth
        val fontSize = remember(
            text,
            availableWidth,
            baseStyle,
            maxFontSize,
            minFontSize,
            density,
            layoutDirection,
        ) {
            var candidate = maxFontSize
            while (candidate > minFontSize) {
                val width = measurer.measure(
                    text = AnnotatedString(text),
                    style = baseStyle.copy(fontSize = candidate),
                    softWrap = false,
                    maxLines = 1,
                ).size.width
                if (width <= availableWidth) break
                candidate = (candidate.value - 0.5f).sp
            }
            candidate
        }
        Text(
            text,
            fontSize = fontSize,
            lineHeight = lineHeight,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun OverviewPrefixed(
    icon: Int,
    prefix: String,
    value: String,
    tint: Color? = null,
    fitValue: Boolean = false,
    onClick: (() -> Unit)? = null,
    showIndication: Boolean = true,
) {
    val resolvedTint = tint ?: NotifsyTheme.colors.accent
    val interactionSource = remember { MutableInteractionSource() }
    val indication = if (showIndication) LocalIndication.current else null
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 36.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = indication,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            prefix,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = resolvedTint,
        )
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            if (fitValue) {
                FittedValueText(value, Modifier.weight(1f), lineHeight = 19.sp)
            } else {
                Text(
                    value,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun OverviewValue(icon: Int, value: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = NotifsyTheme.colors.accent,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(value, fontSize = 14.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun OverviewAction(
    icon: Int,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape)
            .background(NotifsyTheme.colors.muted)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint,
        )
    }
}

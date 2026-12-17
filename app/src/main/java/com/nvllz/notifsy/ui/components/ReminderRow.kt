package com.nvllz.notifsy.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.Reminder
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.DateTimeText
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.roundToInt

internal fun Modifier.dashedCircleOutline(color: Color): Modifier = drawBehind {
    val strokeWidth = 2.dp.toPx()
    val radius = size.minDimension / 2f - strokeWidth / 2f
    if (radius <= 0f) return@drawBehind
    val circumference = 2f * PI.toFloat() * radius
    val dashLength = 4.dp.toPx()
    val gapLength = 3.dp.toPx()
    val period = dashLength + gapLength
    val dashCount = (circumference / period).roundToInt().coerceAtLeast(1)
    val segmentSweep = 360f / dashCount
    val dashSweep = segmentSweep * (dashLength / period)
    val ringSize = Size(radius * 2f, radius * 2f)
    val ringTopLeft = Offset(center.x - radius, center.y - radius)
    repeat(dashCount) { index ->
        drawArc(
            color = color,
            startAngle = -90f + index * segmentSweep,
            sweepAngle = dashSweep,
            useCenter = false,
            topLeft = ringTopLeft,
            size = ringSize,
            style = Stroke(width = strokeWidth),
        )
    }
}

internal fun LazyItemScope.animateReminderItem(fadeIn: Boolean = true): Modifier = Modifier.animateItem(
    fadeInSpec = if (fadeIn) tween(180) else null,
    placementSpec = tween(220, easing = FastOutSlowInEasing),
    fadeOutSpec = tween(140),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReminderRow(
    reminder: Reminder,
    now: () -> LocalDateTime,
    datePattern: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val selectionAlpha by animateFloatAsState(
        targetValue = if (selected) 0.16f else 0f,
        animationSpec = tween(160),
        label = "rowSelection",
    )
    val selectionColor = NotifsyTheme.colors.accent.copy(alpha = selectionAlpha)
    Row(
        Modifier.fillMaxWidth()
            .background(selectionColor)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = Color(reminder.colorArgb)
        Box(Modifier.size(40.dp)) {
            if (reminder.temporary) {
                Box(
                    Modifier.matchParentSize().dashedCircleOutline(color),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(ReminderIcons.iconOf(reminder.icon)),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                Box(
                    Modifier.matchParentSize().clip(CircleShape).background(color),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(ReminderIcons.iconOf(reminder.icon)),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (!reminder.archived && reminder.lastFiredAt != null) {
                Box(
                    Modifier.align(Alignment.TopEnd)
                        .offset(x = (-1).dp, y = (-1).dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface)
                        .border(1.dp, NotifsyTheme.colors.muted, CircleShape),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                reminder.title,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (reminder.body.isNotBlank()) {
                Text(
                    reminder.body,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    color = NotifsyTheme.colors.accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            ReminderMeta(reminder, now, datePattern)
        }
        if (reminder.hidden && !reminder.archived) {
            Spacer(Modifier.width(8.dp))
            Icon(
                painterResource(R.drawable.ic_eye_off),
                contentDescription = stringResource(R.string.badge_hidden),
                tint = NotifsyTheme.colors.accent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun ReminderGroupItem(
    reminder: Reminder,
    now: () -> LocalDateTime,
    datePattern: String,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(
        topStart = if (first) 24.dp else 0.dp,
        topEnd = if (first) 24.dp else 0.dp,
        bottomStart = if (last) 24.dp else 0.dp,
        bottomEnd = if (last) 24.dp else 0.dp,
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (reminder.hidden && !reminder.archived) 0.7f else 1f,
        animationSpec = tween(180),
        label = "rowHiddenAlpha",
    )
    Column(
        modifier.fillMaxWidth()
            .clip(shape)
            .background(NotifsyTheme.colors.muted)
            .alpha(contentAlpha)
            .padding(top = if (first) 4.dp else 0.dp, bottom = if (last) 4.dp else 0.dp),
    ) {
        if (!first) SettingDivider()
        ReminderRow(
            reminder = reminder,
            now = now,
            datePattern = datePattern,
            onClick = onClick,
            selected = selected,
            onLongClick = onLongClick,
        )
    }
}

@Composable
private fun ReminderMeta(
    reminder: Reminder,
    now: () -> LocalDateTime,
    datePattern: String,
) {
    val context = LocalContext.current
    val nowValue = now()
    if (reminder.archived) {
        val archivedAt = reminder.archivedAt
        if (archivedAt != null) {
            InfoLine(
                R.drawable.ic_archive,
                context.getString(
                    R.string.archived_at,
                    DateTimeText.relative(
                        context,
                        archivedAt,
                        datePattern,
                        nowValue,
                        showSeconds = false,
                    ),
                ),
            )
        }
        return
    }
    val dateTime = reminder.dateTime
    if (dateTime != null) {
        val dueAt = reminder.dueAt ?: dateTime
        val relative = if (dueAt.isAfter(nowValue)) {
            DateTimeText.futureRelative(context, dueAt, nowValue)
        } else {
            DateTimeText.pastRelative(
                context,
                reminder.lastFiredAt ?: dueAt,
                nowValue,
            )
        }
        InfoLine(R.drawable.ic_clock, relative)
    } else {
        InfoLine(
            R.drawable.ic_calendar,
            DateTimeText.relative(
                context,
                reminder.createdAt,
                datePattern,
                nowValue,
                showSeconds = false,
            ),
        )
    }
    val repetition = reminder.repetition
    if (repetition != null) {
        InfoLine(
            R.drawable.ic_repeat,
            DateTimeText.repetition(
                context,
                repetition,
                reminder.dateTime,
                compact = true,
            ),
        )
    }
    val snoozedUntil = reminder.snoozedUntil
    if (snoozedUntil != null && snoozedUntil.isAfter(nowValue)) {
        InfoLine(
            R.drawable.ic_hourglass,
            DateTimeText.snoozedUntil(
                context,
                snoozedUntil,
                datePattern,
                nowValue,
                showSeconds = false,
            ),
        )
    }
    reminder.urgency?.let {
        InfoLine(
            R.drawable.ic_badge_exclamation,
            stringResource(R.string.urgent_title),
        )
    }
    if (reminder.dismissible) {
        InfoLine(
            R.drawable.ic_dismiss,
            stringResource(R.string.badge_dismissible),
        )
    }
}

@Composable
private fun InfoLine(icon: Int, text: String) {
    Row(
        Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = NotifsyTheme.colors.accent,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            color = NotifsyTheme.colors.accent,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

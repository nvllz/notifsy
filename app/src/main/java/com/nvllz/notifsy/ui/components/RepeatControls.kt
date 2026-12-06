package com.nvllz.notifsy.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.RepetitionType
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.DateTimeText
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun RepeatEveryRow(
    numberText: String,
    onNumberChange: (String) -> Unit,
    type: RepetitionType,
    onTypeChange: (RepetitionType) -> Unit,
    numberFocus: FocusRequester? = null,
) {
    val quantity = numberText.toIntOrNull() ?: 0
    val units = listOf(
        RepetitionType.MINUTES to R.plurals.repeat_unit_minutes,
        RepetitionType.HOURLY to R.plurals.repeat_unit_hours,
        RepetitionType.DAILY to R.plurals.repeat_unit_days,
        RepetitionType.WEEKLY to R.plurals.repeat_unit_weeks,
        RepetitionType.MONTHLY to R.plurals.repeat_unit_months,
        RepetitionType.YEARLY to R.plurals.repeat_unit_years,
    ).map { (unit, res) -> unit to pluralStringResource(res, quantity) }
    val unitLabel = units.first { it.first == type }.second
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FormTextField(
            value = numberText,
            onValueChange = { value -> onNumberChange(value.filter(Char::isDigit).take(4)) },
            prefix = stringResource(R.string.repeat_every),
            modifier = Modifier.weight(1f),
            focusRequester = numberFocus,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textAlign = TextAlign.Center,
            moveCursorToEndOnFocus = true,
        )
        UnitDropdown(
            label = unitLabel,
            units = units,
            selected = type,
            onSelect = onTypeChange,
            modifier = Modifier.width(124.dp),
        )
    }
}

@Composable
internal fun DayChip(
    day: DayOfWeek,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Checkbox,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val chipBackground by animateColorAsState(
        targetValue = if (selected) {
            NotifsyTheme.colors.accent
        } else {
            NotifsyTheme.colors.accent.copy(alpha = 18f / 255f)
        },
        animationSpec = tween(160),
        label = "dayChipBackground",
    )
    val chipContent by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.background
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(160),
        label = "dayChipContent",
    )
    Box(
        modifier.heightIn(min = 48.dp)
            .toggleable(
                value = selected,
                interactionSource = interactionSource,
                indication = null,
                role = role,
                onValueChange = { onToggle() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(chipBackground)
                .padding(horizontal = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                day.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault()),
                fontSize = 12.sp,
                maxLines = 1,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = chipContent,
            )
        }
    }
}

@Composable
internal fun RemovableChip(
    label: String,
    onClick: () -> Unit,
    removable: Boolean,
    onRemove: () -> Unit,
    removeDescription: String,
    stateDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    val endPadding by animateDpAsState(
        targetValue = if (removable) 2.dp else 14.dp,
        animationSpec = tween(160),
        label = "removable-chip-end",
    )
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(NotifsyTheme.colors.accent.copy(alpha = 18f / 255f))
            .padding(start = 14.dp, end = endPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .then(
                    if (stateDescription != null) {
                        Modifier.semantics { this.stateDescription = stateDescription }
                    } else {
                        Modifier
                    },
                ),
        )
        AnimatedVisibility(
            visible = removable,
            enter = fadeIn(tween(120)) + expandHorizontally(tween(160)),
            exit = fadeOut(tween(90)) + shrinkHorizontally(tween(140)),
        ) {
            Box(
                Modifier.size(40.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        if (removable) onRemove()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = removeDescription,
                    tint = NotifsyTheme.colors.accent,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
internal fun AddChip(label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(NotifsyTheme.colors.accent.copy(alpha = 18f / 255f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_add),
            contentDescription = null,
            tint = NotifsyTheme.colors.accent,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = NotifsyTheme.colors.accent,
        )
    }
}

@Composable
internal fun TimeChip(
    time: LocalTime,
    isAnchor: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    val context = LocalContext.current
    val label = DateTimeText.time(context, time)
    RemovableChip(
        label = label,
        onClick = onClick,
        removable = onRemove != null,
        onRemove = onRemove ?: {},
        removeDescription = stringResource(R.string.action_remove, label),
        stateDescription = if (isAnchor) stringResource(R.string.repeat_time_anchor) else null,
    )
}

@Composable
private fun UnitDropdown(
    label: String,
    units: List<Pair<RepetitionType, String>>,
    selected: RepetitionType,
    onSelect: (RepetitionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(NotifsyTheme.colors.accent.copy(alpha = 18f / 255f))
                .clickable(role = Role.Button) { expanded = true }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = NotifsyTheme.colors.accent.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp).rotate(90f),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            units.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                    trailingIcon = if (value == selected) {
                        {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = NotifsyTheme.colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

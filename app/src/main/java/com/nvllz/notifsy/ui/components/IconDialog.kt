package com.nvllz.notifsy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.ui.theme.NotifsyTheme

@Composable
fun IconDialog(
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    NotifsyDialog(
        title = stringResource(R.string.select_icon),
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.cancel),
    ) {
        val description = stringResource(R.string.select_icon)
        Column(
            Modifier.widthIn(max = 320.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReminderIcons.options.chunked(5).forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { option ->
                        val active = option.key == selected
                        val backgroundColor by animateColorAsState(
                            targetValue = if (active) {
                                NotifsyTheme.colors.accent
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                            },
                            animationSpec = tween(160),
                            label = "iconChoiceBackground",
                        )
                        val borderWidth by animateDpAsState(
                            targetValue = if (active) 3.dp else 1.dp,
                            animationSpec = tween(160),
                            label = "iconChoiceBorderWidth",
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (active) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                            },
                            animationSpec = tween(160),
                            label = "iconChoiceBorderColor",
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (active) {
                                NotifsyTheme.colors.background
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            animationSpec = tween(160),
                            label = "iconChoiceTint",
                        )
                        Box(
                            Modifier.weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(backgroundColor)
                                .selectable(
                                    selected = active,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(option.key) },
                                )
                                .semantics { contentDescription = description }
                                .border(
                                    width = borderWidth,
                                    color = borderColor,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(option.icon),
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    repeat(5 - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

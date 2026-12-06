package com.nvllz.notifsy.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.theme.NotifsyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    topPadding: Dp = 24.dp,
    count: Int? = null,
    expandable: Boolean = false,
    expanded: Boolean = false,
    hiddenCount: Int = 0,
    hiddenShown: Boolean = false,
    onToggleHidden: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val label = if (count != null) "$text: $count" else text
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(180),
        label = "section_chevron",
    )
    val toggleHidden = onToggleHidden
    val eyeVisible = toggleHidden != null && expanded && hiddenCount > 0
    val eyeProgress by animateFloatAsState(
        targetValue = if (eyeVisible) 1f else 0f,
        animationSpec = tween(180),
        label = "section_eye",
    )
    val eyeMinHeight = if (toggleHidden != null) {
        animateDpAsState(
            targetValue = if (eyeVisible) 32.dp else 16.dp,
            animationSpec = tween(180),
            label = "section_eye_height",
        ).value
    } else {
        null
    }
    Row(
        modifier.fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(start = 8.dp, end = 8.dp, top = topPadding, bottom = 10.dp)
            .then(
                if (eyeMinHeight != null) Modifier.heightIn(min = eyeMinHeight) else Modifier,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label.uppercase(),
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.SemiBold,
            color = NotifsyTheme.colors.accent,
            modifier = Modifier.weight(1f),
        )
        if (toggleHidden != null && eyeProgress > 0f) {
            val tooltip = stringResource(
                if (hiddenShown) R.string.hide_hidden else R.string.show_hidden,
            )
            TooltipBox(
                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                tooltip = {
                    PlainTooltip {
                        Text(tooltip)
                    }
                },
                state = rememberTooltipState(),
            ) {
                Box(
                    Modifier.size(32.dp * eyeProgress)
                        .clip(CircleShape)
                        .alpha(eyeProgress)
                        .clickable(role = Role.Button, onClick = toggleHidden),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(20.dp)) {
                        Crossfade(
                            targetState = hiddenShown,
                            animationSpec = tween(150),
                            label = "section_eye_icon",
                        ) { shown ->
                            Icon(
                                painterResource(
                                    if (shown) R.drawable.ic_eye_off else R.drawable.ic_eye,
                                ),
                                contentDescription = tooltip,
                                tint = NotifsyTheme.colors.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(4.dp * eyeProgress))
        }
        if (expandable) {
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = NotifsyTheme.colors.accent,
                modifier = Modifier.size(16.dp)
                    .rotate(rotation)
                    .then(
                        if (onClick != null) {
                            Modifier.pointerInput(onClick) {
                                detectTapGestures { onClick?.invoke() }
                            }
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}

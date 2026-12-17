package com.nvllz.notifsy.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.theme.NotifsyTheme

@Composable
fun SettingGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(NotifsyTheme.colors.muted).padding(vertical = 4.dp),
        content = content,
    )
}

@Composable
fun SettingDivider() {
    Box(
        Modifier.fillMaxWidth().padding(start = 56.dp, end = 20.dp).height(1.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
    )
}

@Composable
fun HintNote(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NotifsyTheme.colors.accent.copy(alpha = 0.03f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            painterResource(R.drawable.ic_info),
            contentDescription = null,
            tint = NotifsyTheme.colors.accent,
            modifier = Modifier.padding(top = 1.dp).size(16.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    summaryFontSize: TextUnit = 13.sp,
    summaryTopPadding: Dp = 2.dp,
    icon: Int? = null,
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClick: (() -> Unit)? = null,
    onDisabledClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    reserveIconSpace: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    centerContent: Boolean = false,
    verticalPadding: Dp = 13.dp,
    horizontalPadding: Dp = 16.dp,
    titleIcon: Int? = null,
    titleIconDescription: String? = null,
    animateSummary: Boolean = false,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier.fillMaxWidth()
            .then(
                when {
                    onClick == null -> Modifier
                    enabled -> Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = true,
                        role = role,
                        onClick = onClick,
                    )
                    onDisabledClick != null -> Modifier
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            enabled = true,
                            role = role,
                            onClick = onDisabledClick,
                        )
                        .semantics { disabled() }
                    else -> Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = false,
                        role = role,
                        onClick = onClick,
                    )
                },
            )
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
            .heightIn(min = 30.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (centerContent) Arrangement.Center else Arrangement.Start,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(16.dp))
        } else if (icon != null) {
            Icon(painterResource(icon), null, tint = ink, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
        } else if (reserveIconSpace) {
            Spacer(Modifier.width(40.dp))
        }
        Column(if (centerContent) Modifier else Modifier.weight(1f)) {
            if (titleIcon != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        color = ink,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        painterResource(titleIcon),
                        titleIconDescription,
                        tint = ink.copy(alpha = 0.45f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Text(title, fontSize = 16.sp, lineHeight = 22.sp, color = ink)
            }
            summary?.let { value ->
                if (animateSummary) {
                    AnimatedContent(
                        targetState = value,
                        transitionSpec = {
                            (fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(120))).using(
                                SizeTransform(clip = true) { _, _ ->
                                    tween(180, easing = FastOutSlowInEasing)
                                },
                            )
                        },
                        label = "settingSummary",
                        modifier = Modifier.fillMaxWidth(),
                    ) { text ->
                        SettingSummaryText(text, summaryFontSize, summaryTopPadding)
                    }
                } else {
                    SettingSummaryText(value, summaryFontSize, summaryTopPadding)
                }
            }
        }
        if (!centerContent) {
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            } else if (onClick != null) {
                Spacer(Modifier.width(12.dp))
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    null,
                    tint = NotifsyTheme.colors.accent.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingSummaryText(
    text: String,
    fontSize: TextUnit,
    topPadding: Dp,
) {
    Text(
        text,
        fontSize = fontSize,
        lineHeight = (fontSize.value + 4).sp,
        color = NotifsyTheme.colors.accent,
        style = LocalTextStyle.current.copy(
            lineBreak = LineBreak(
                strictness = LineBreak.Strictness.Default,
                wordBreak = LineBreak.WordBreak.Default,
                strategy = LineBreak.Strategy.Balanced,
            ),
        ),
        modifier = Modifier.padding(top = topPadding),
    )
}

@Composable
fun SwitchSetting(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onDisabledClick: (() -> Unit)? = null,
    summary: String? = null,
    icon: Int? = null,
    enabled: Boolean = true,
    verticalPadding: Dp = 13.dp,
    horizontalPadding: Dp = 16.dp,
    onSettingsClick: (() -> Unit)? = null,
    settingsContentDescription: String? = null,
    animateSummary: Boolean = false,
) {
    SettingRow(
        title,
        modifier.semantics {
            toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
        },
        summary = summary,
        icon = icon,
        enabled = enabled,
        role = Role.Switch,
        verticalPadding = verticalPadding,
        horizontalPadding = horizontalPadding,
        animateSummary = animateSummary,
        onClick = { onCheckedChange(!checked) },
        onDisabledClick = onDisabledClick,
        trailing = {
            if (onSettingsClick != null) {
                AnimatedVisibility(
                    visible = checked,
                    enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.75f),
                    exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.75f),
                ) {
                    Box(
                        Modifier.padding(end = 6.dp).width(40.dp).height(32.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClick = onSettingsClick,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_settings),
                            settingsContentDescription,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            val dark = NotifsyTheme.dark
            val scheme = MaterialTheme.colorScheme
            val checkedThumb = if (dark) scheme.primary else scheme.onPrimary
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = if (checked) {
                    {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = if (dark) scheme.onPrimary else scheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else {
                    null
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = checkedThumb,
                    checkedTrackColor = if (dark) scheme.onSurface else scheme.primary,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = NotifsyTheme.colors.accent,
                    uncheckedTrackColor = scheme.onSurface.copy(alpha = 0.08f),
                    uncheckedBorderColor = scheme.onSurface.copy(alpha = 0.25f),
                    disabledCheckedThumbColor = checkedThumb.copy(alpha = 0.5f),
                    disabledCheckedTrackColor = (if (dark) scheme.onSurface else scheme.primary).copy(alpha = 0.4f),
                    disabledUncheckedThumbColor = NotifsyTheme.colors.accent.copy(alpha = 0.4f),
                    disabledUncheckedTrackColor = scheme.onSurface.copy(alpha = 0.05f),
                    disabledUncheckedBorderColor = scheme.onSurface.copy(alpha = 0.15f),
                ),
            )
        },
    )
}

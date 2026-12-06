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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.ui.theme.ReminderPalette

private val ColorNames = listOf(
    R.string.color_red,
    R.string.color_green,
    R.string.color_blue,
    R.string.color_purple,
    R.string.color_pink,
    R.string.color_orange,
    R.string.color_yellow,
    R.string.color_teal,
    R.string.color_cyan,
    R.string.color_indigo,
    R.string.color_brown,
    R.string.color_gray,
    R.string.color_maroon,
    R.string.color_olive,
    R.string.color_slate,
    R.string.color_lilac,
    R.string.color_pine,
    R.string.color_coral,
)

private const val ACHROMATIC_HUE = 360f

private fun hueOf(argb: Int): Float {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(argb, hsv)
    return if (hsv[1] < 0.1f) ACHROMATIC_HUE else hsv[0]
}

@Composable
fun ColorDialog(
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    NotifsyDialog(
        title = stringResource(R.string.select_color),
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.cancel),
    ) {
        ColorGrid(selected = selected, onSelect = onSelect)
    }
}

@Composable
fun DefaultColorDialog(
    selected: Int,
    random: Boolean,
    onSelect: (Int) -> Unit,
    onRandom: () -> Unit,
    onDismiss: () -> Unit,
) {
    NotifsyDialog(
        title = stringResource(R.string.setting_default_color),
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.cancel),
    ) {
        Column(
            Modifier.widthIn(max = 320.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ColorGrid(selected = if (random) -1 else selected, onSelect = onSelect)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                RandomColorChip(selected = random, onClick = onRandom)
            }
        }
    }
}

@Composable
private fun ColorGrid(selected: Int, onSelect: (Int) -> Unit) {
    val orderedPalette = remember {
        ReminderPalette.sortedBy { hueOf(it) }
    }
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        orderedPalette.chunked(6).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { argb ->
                    val index = ReminderPalette.indexOf(argb)
                    val name = stringResource(ColorNames[index])
                    val active = argb == selected
                    val borderWidth by animateDpAsState(
                        targetValue = if (active) 3.dp else 1.dp,
                        animationSpec = tween(160),
                        label = "swatchBorderWidth",
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (active) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                        },
                        animationSpec = tween(160),
                        label = "swatchBorderColor",
                    )
                    Box(
                        Modifier.weight(1f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .selectable(
                                selected = active,
                                role = Role.RadioButton,
                                onClick = { onSelect(argb) },
                            )
                            .semantics { contentDescription = name }
                            .border(
                                width = borderWidth,
                                color = borderColor,
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun RandomColorChip(selected: Boolean, onClick: () -> Unit) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            NotifsyTheme.colors.accent
        } else {
            NotifsyTheme.colors.accent.copy(alpha = 18f / 255f)
        },
        animationSpec = tween(180),
        label = "randomChipContainer",
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.background
        } else {
            NotifsyTheme.colors.accent
        },
        animationSpec = tween(180),
        label = "randomChipIcon",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.background
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(180),
        label = "randomChipText",
    )
    Row(
        Modifier.clip(CircleShape)
            .background(containerColor)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_color_random),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(R.string.color_random),
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
        )
    }
}


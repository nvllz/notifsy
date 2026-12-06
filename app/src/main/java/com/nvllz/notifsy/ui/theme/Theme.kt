package com.nvllz.notifsy.ui.theme

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.nvllz.notifsy.R

@Immutable
data class NotifsyColors(
    val accent: Color,
    val muted: Color,
    val background: Color,
    val dialogSurface: Color,
    val special: Color,
    val goal: Color,
)

private val LocalColors = staticCompositionLocalOf<NotifsyColors> { error("NotifsyTheme missing") }
private val LocalNotifsyDark = staticCompositionLocalOf { false }

object NotifsyTheme {
    val colors: NotifsyColors @Composable get() = LocalColors.current
    val dark: Boolean @Composable get() = LocalNotifsyDark.current
}

@Composable
fun NotifsyTheme(
    uiModeOverride: Int? = null,
    drawBackground: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val themedContext = if (uiModeOverride != null) {
        val cfg = Configuration(configuration).apply {
            val mask = Configuration.UI_MODE_NIGHT_MASK.inv()
            uiMode = (uiMode and mask) or uiModeOverride
        }
        context.createConfigurationContext(cfg)
    } else {
        null
    }
    val dark = if (themedContext != null) {
        themedContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    } else {
        (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    @Composable
    fun palette(id: Int): Color = if (themedContext != null) {
        Color(ContextCompat.getColor(themedContext, id))
    } else {
        colorResource(id)
    }
    val accent = palette(R.color.colorAccent)
    val surface = palette(R.color.colorSurface)
    val onSurface = palette(R.color.colorOnSurface)
    val primary = palette(R.color.colorPrimary)
    val dialog = palette(R.color.colorDialogSurface)
    val colors = NotifsyColors(
        accent = accent,
        muted = palette(R.color.colorMuted),
        background = palette(R.color.colorBackground),
        dialogSurface = dialog,
        special = palette(R.color.colorSpecial),
        goal = palette(R.color.colorGoal),
    )
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = primary,
        onPrimary = palette(R.color.colorOnPrimary),
        background = colors.background,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        onSurfaceVariant = accent,
        surfaceContainer = dialog,
        surfaceContainerHigh = dialog,
        outline = accent,
    )
    CompositionLocalProvider(LocalColors provides colors, LocalNotifsyDark provides dark) {
        val view = LocalView.current
        if (drawBackground) {
            DisposableEffect(dark) {
                (view.context as? Activity)?.window?.let { window ->
                    val controller = WindowInsetsControllerCompat(window, view)
                    controller.isAppearanceLightStatusBars = !dark
                    controller.isAppearanceLightNavigationBars = !dark
                }
                onDispose { }
            }
        }
        MaterialTheme(colorScheme = scheme, typography = NotifsyTypography) {
            if (drawBackground) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = colors.background,
                    contentColor = onSurface,
                    content = content,
                )
            } else {
                CompositionLocalProvider(LocalContentColor provides onSurface, content = content)
            }
        }
    }
}

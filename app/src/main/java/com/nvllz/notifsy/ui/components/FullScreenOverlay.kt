package com.nvllz.notifsy.ui.components

import android.view.View
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowInsetsControllerCompat
import com.nvllz.notifsy.ui.theme.NotifsyTheme

@Composable
fun FullScreenOverlay(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        val window = generateSequence(LocalView.current) { it.parent as? View }
            .filterIsInstance<DialogWindowProvider>().firstOrNull()?.window
        DisposableEffect(window) {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window?.setDimAmount(0f)
            window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
            window?.setWindowAnimations(0)
            onDispose { }
        }
        val dark = NotifsyTheme.dark
        DisposableEffect(window, dark) {
            window?.let {
                WindowInsetsControllerCompat(it, it.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            onDispose { }
        }
        val transition = remember { MutableTransitionState(false).apply { targetState = true } }
        LaunchedEffect(visible) { transition.targetState = visible }
        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visibleState = transition,
                enter = slideInHorizontally(
                    tween(OVERLAY_SLIDE_MS, easing = LinearOutSlowInEasing),
                ) { it } + fadeIn(tween(140)),
                exit = slideOutHorizontally(
                    tween(OVERLAY_SLIDE_MS, easing = FastOutLinearInEasing),
                ) { it } + fadeOut(tween(180)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(Modifier.fillMaxSize().background(NotifsyTheme.colors.background)) {
                    content()
                }
            }
        }
    }
}

private const val OVERLAY_SLIDE_MS = 250

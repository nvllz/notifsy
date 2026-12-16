package com.nvllz.notifsy.ui.components

import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.theme.NotifsyTheme

private val dialogActionPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
private const val IME_ANIM_MS = 220

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotifsyDialog(
    title: String? = null,
    onDismiss: () -> Unit,
    confirmText: String? = null,
    onConfirm: () -> Unit = {},
    dismissText: String? = stringResource(R.string.cancel),
    onDismissButton: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    imeAware: Boolean = false,
    keyboardOnOpen: Boolean = false,
    initialFocus: FocusRequester? = null,
    imeLatchKey: Any? = Unit,
    animateIn: Boolean = true,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = generateSequence(LocalView.current) { it.parent as? View }
            .filterIsInstance<DialogWindowProvider>().firstOrNull()?.window
        val keepsIme = imeAware || keyboardOnOpen
        DisposableEffect(window, keepsIme, keyboardOnOpen) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window?.setDimAmount(0.8f)
            if (keepsIme) {
                val imeMode = if (keyboardOnOpen) {
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                } else {
                    0
                }
                window?.setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or imeMode,
                )
            }
            onDispose { }
        }
        val imeTarget = if (keepsIme) {
            WindowInsets.imeAnimationTarget.asPaddingValues().calculateBottomPadding()
        } else {
            0.dp
        }
        var latchedImeBottom by remember { mutableStateOf(0.dp) }
        LaunchedEffect(imeLatchKey) {
            latchedImeBottom = 0.dp
        }
        LaunchedEffect(imeTarget) {
            if (imeTarget > latchedImeBottom) latchedImeBottom = imeTarget
        }
        val imeBottomTarget = if (keepsIme && WindowInsets.isImeVisible) {
            maxOf(latchedImeBottom, imeTarget)
        } else {
            0.dp
        }
        val imeAnim = remember { Animatable(0f) }
        LaunchedEffect(imeBottomTarget) {
            imeAnim.animateTo(imeBottomTarget.value, tween(IME_ANIM_MS))
        }
        val imeBottom = imeAnim.value.dp
        var cardShown by remember { mutableStateOf(!animateIn) }
        LaunchedEffect(animateIn) { if (animateIn) cardShown = true }
        val cardScale by animateFloatAsState(
            targetValue = if (cardShown) 1f else 0.94f,
            animationSpec = tween(220, easing = FastOutSlowInEasing),
            label = "dialogCardScale",
        )
        val cardAlpha by animateFloatAsState(
            targetValue = if (cardShown) 1f else 0f,
            animationSpec = tween(180),
            label = "dialogCardAlpha",
        )
        val cardInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .union(WindowInsets(bottom = imeBottom))
        val shape = RoundedCornerShape(28.dp)
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            )
            Box(
                Modifier.fillMaxSize().windowInsetsPadding(cardInsets)
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.widthIn(max = 440.dp).fillMaxWidth()
                        .graphicsLayer {
                            scaleX = cardScale
                            scaleY = cardScale
                            alpha = cardAlpha
                        }
                        .clip(shape).background(NotifsyTheme.colors.dialogSurface)
                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f), shape)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(24.dp),
                ) {
                    title?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 16.dp),
                        )
                    }
                    Column(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                        content()
                    }
                    if (dismissText != null || confirmText != null) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (dismissText != null) {
                                key(dismissText) {
                                    SecondaryButton(
                                        dismissText,
                                        onDismissButton ?: onDismiss,
                                        Modifier.weight(1f),
                                        contentPadding = dialogActionPadding,
                                    )
                                }
                            }
                            if (confirmText != null) {
                                key(confirmText) {
                                    PrimaryButton(
                                        confirmText,
                                        onConfirm,
                                        Modifier.weight(1f),
                                        enabled = confirmEnabled,
                                        contentPadding = dialogActionPadding,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        initialFocus?.let { FocusOnWindowFocus(it) }
    }
}

@Composable
private fun FocusOnWindowFocus(focusRequester: FocusRequester) {
    val view = LocalView.current
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(focusRequester) {
        fun focus() {
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
        if (view.hasWindowFocus()) {
            focus()
            onDispose { }
        } else {
            val observer = view.viewTreeObserver
            val listener = object : ViewTreeObserver.OnWindowFocusChangeListener {
                override fun onWindowFocusChanged(hasFocus: Boolean) {
                    if (!hasFocus) return
                    observer.removeOnWindowFocusChangeListener(this)
                    focus()
                }
            }
            observer.addOnWindowFocusChangeListener(listener)
            onDispose { observer.removeOnWindowFocusChangeListener(listener) }
        }
    }
}

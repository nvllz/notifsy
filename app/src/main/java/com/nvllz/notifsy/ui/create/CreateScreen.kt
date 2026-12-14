package com.nvllz.notifsy.ui.create

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.components.EditorTextLink
import com.nvllz.notifsy.ui.edit.ReminderDraft
import com.nvllz.notifsy.ui.edit.ReminderEditor
import com.nvllz.notifsy.ui.settings.ReminderDefaultsScreen
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.ui.theme.ReminderPalette
import com.nvllz.notifsy.util.AppPreferences

@Composable
fun CreateScreen(
    initialTitle: String = "",
    initialDraft: ReminderDraft? = null,
    onBack: () -> Unit,
    onSave: (ReminderDraft) -> Unit,
) {
    val defaults = remember { AppPreferences.newReminderDefaults() }
    val color = remember {
        if (defaults.randomColor) ReminderPalette.random() else defaults.color
    }
    val storedLowercase by remember { AppPreferences.defaultLowercaseFlow() }
        .collectAsStateWithLifecycle(initialValue = defaults.lowercase)
    var showDefaults by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val seed = initialDraft ?: ReminderDraft(
        title = initialTitle,
        color = color,
        icon = defaults.icon,
        alertStyle = defaults.alertStyle,
        dismissible = defaults.dismissible,
        temporary = defaults.temporary,
        snoozeMinutes = defaults.snoozeMinutes,
    )

    Box(Modifier.fillMaxSize()) {
        ReminderEditor(
            title = stringResource(R.string.create_title),
            initialDraft = seed,
            saveLabel = stringResource(R.string.action_save),
            autofocusTitle = true,
            autofocusTitleAtEnd = initialDraft != null,
            onBack = onBack,
            onSave = onSave,
            lowercaseInput = storedLowercase,
            bottomContent = {
                EditorTextLink(
                    icon = R.drawable.ic_settings,
                    label = stringResource(R.string.setting_reminder_defaults),
                    onClick = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        showDefaults = true
                    },
                )
            },
        )
        AnimatedVisibility(
            visible = showDefaults,
            modifier = Modifier.fillMaxSize(),
            enter = slideInHorizontally(
                tween(250, easing = FastOutSlowInEasing),
            ) { it } + fadeIn(tween(200)),
            exit = slideOutHorizontally(
                tween(250, easing = FastOutSlowInEasing),
            ) { it } + fadeOut(tween(180)),
        ) {
            Box(
                Modifier.fillMaxSize()
                    .background(NotifsyTheme.colors.background)
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                ReminderDefaultsScreen(onBack = { showDefaults = false })
            }
        }
    }
}

package com.nvllz.notifsy.snooze

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.App
import com.nvllz.notifsy.R
import com.nvllz.notifsy.notifications.ReminderIntents
import com.nvllz.notifsy.ui.components.SnoozeTimeDialog
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.AppPreferences
import com.nvllz.notifsy.util.DateTimeText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime

class SnoozeActivity : ComponentActivity() {
    private var targetId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (AppPreferences.screenPrivacy) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge()
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        targetId = intent?.getStringExtra(ReminderIntents.EXTRA_ID)
        if (targetId == null) {
            finish()
            return
        }
        setContent {
            val theme by remember { AppPreferences.themeFlow() }
                .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.theme })
            val systemDark = (LocalContext.current.applicationContext.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val uiModeOverride = when (theme) {
                "light" -> Configuration.UI_MODE_NIGHT_NO
                "dark" -> Configuration.UI_MODE_NIGHT_YES
                else -> if (systemDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            }
            NotifsyTheme(uiModeOverride = uiModeOverride, drawBackground = false) {
                targetId?.let { id ->
                    SnoozeOverlay(id = id, onDismiss = { finish() })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(ReminderIntents.EXTRA_ID)?.let { targetId = it }
    }
}

@Composable
private fun SnoozeOverlay(id: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val app = appContext as App
    val keyboard = LocalSoftwareKeyboardController.current
    SnoozeTimeDialog(
        initial = LocalTime.now(),
        onConfirm = { until ->
            keyboard?.hide()
            onDismiss()
            app.appScope.launch {
                val snoozed = app.repository.snoozeUntil(id, until)?.snoozedUntil ?: return@launch
                delay(300)
                Toast.makeText(
                    appContext,
                    appContext.getString(
                        R.string.snoozed_until,
                        DateTimeText.time(appContext, snoozed.toLocalTime()),
                    ),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        },
        onDismiss = onDismiss,
        animateIn = false,
    )
}

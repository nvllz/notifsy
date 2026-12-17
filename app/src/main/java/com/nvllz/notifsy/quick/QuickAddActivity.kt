package com.nvllz.notifsy.quick

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.App
import com.nvllz.notifsy.MainActivity
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.edit.ReminderDraft
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.AppPreferences
import com.nvllz.notifsy.util.DateTimeText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

fun quickAddIntent(context: Context): Intent =
    Intent(context, QuickAddActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

class QuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (AppPreferences.screenPrivacy) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        val allowOnLockScreen = AppPreferences.quickAllowLockedScreen
        setShowWhenLocked(allowOnLockScreen)
        setTurnScreenOn(allowOnLockScreen)
        enableEdgeToEdge()
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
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
                QuickAddHost(
                    onSave = { draft -> save(draft) },
                    onMoreOptions = { draft -> openFullEditor(draft) },
                    onDismiss = { finish() },
                )
            }
        }
    }

    private fun save(draft: ReminderDraft) {
        val app = application as App
        val appContext = applicationContext
        val scheduled = draft.dateTime
        app.appScope.launch {
            app.repository.create(draft)
            if (scheduled == null) return@launch
            val datePart = DateTimeText.dateSummary(
                appContext,
                scheduled.toLocalDate(),
                LocalDate.now(),
                AppPreferences.dateFormat,
            )
            val timePart = DateTimeText.time(
                appContext,
                scheduled.toLocalTime(),
                showSeconds = false,
            )
            delay(300)
            Toast.makeText(
                appContext,
                appContext.getString(R.string.reminder_set_toast, datePart, timePart),
                Toast.LENGTH_SHORT,
            ).show()
        }
        finish()
    }

    private fun openFullEditor(draft: ReminderDraft) {
        QuickAddHandoff.set(draft)
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(MainActivity.ACTION_CREATE_WITH_DRAFT)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        finish()
    }
}

@Composable
private fun QuickAddHost(
    onSave: (ReminderDraft) -> Unit,
    onMoreOptions: (ReminderDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var pendingSave by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingSaveScheduled by remember { mutableStateOf(false) }
    var notificationRequestFinished by remember { mutableStateOf(false) }
    var exactAlarmRequestFinished by remember { mutableStateOf(false) }

    val needsNotificationPermission = Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { notificationRequestFinished = true }

    val exactAlarmLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { exactAlarmRequestFinished = true }

    LaunchedEffect(pendingSave, notificationRequestFinished, exactAlarmRequestFinished) {
        val action = pendingSave ?: return@LaunchedEffect
        if (needsNotificationPermission && !notificationRequestFinished) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return@LaunchedEffect
        }
        val needsExactAlarm = pendingSaveScheduled && Build.VERSION.SDK_INT >= 31 &&
            !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        if (needsExactAlarm && !exactAlarmRequestFinished) {
            val request = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}"),
            )
            if (runCatching { exactAlarmLauncher.launch(request) }.isSuccess) {
                return@LaunchedEffect
            }
        }
        pendingSave = null
        pendingSaveScheduled = false
        notificationRequestFinished = false
        exactAlarmRequestFinished = false
        action()
    }

    fun saveWithPermissions(scheduled: Boolean, action: () -> Unit) {
        if (pendingSave != null) return
        val needsExactAlarm = scheduled && Build.VERSION.SDK_INT >= 31 &&
            !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        if (!needsNotificationPermission && !needsExactAlarm) {
            action()
            return
        }
        pendingSaveScheduled = scheduled
        notificationRequestFinished = false
        exactAlarmRequestFinished = false
        pendingSave = action
    }

    QuickAddDialog(
        onSave = { draft -> saveWithPermissions(draft.dateTime != null) { onSave(draft) } },
        onMoreOptions = onMoreOptions,
        onDismiss = onDismiss,
    )
}

internal object QuickAddHandoff {
    private var draft: ReminderDraft? = null

    fun set(value: ReminderDraft) {
        draft = value
    }

    fun take(): ReminderDraft? {
        val value = draft
        draft = null
        return value
    }
}

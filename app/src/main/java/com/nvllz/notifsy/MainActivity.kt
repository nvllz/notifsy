package com.nvllz.notifsy

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.notifications.ReminderIntents
import com.nvllz.notifsy.backup.BackupManager
import com.nvllz.notifsy.quick.QuickAddHandoff
import com.nvllz.notifsy.ui.CreateRequest
import com.nvllz.notifsy.ui.NotifsyApp
import com.nvllz.notifsy.ui.announcement.AnnouncementManager
import com.nvllz.notifsy.ui.announcement.AnnouncementSheet
import com.nvllz.notifsy.ui.announcement.Kind
import com.nvllz.notifsy.ui.lock.BiometricLockScreen
import com.nvllz.notifsy.ui.onboarding.OnboardingFlow
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.AppPreferences
import com.nvllz.notifsy.util.BiometricLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val openReminderId = MutableStateFlow<String?>(null)
    private val createRequest = MutableStateFlow<CreateRequest?>(null)
    private var screenPrivacyEnabled = false
    private var biometricLockEnabled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screenPrivacyEnabled = AppPreferences.screenPrivacy
        biometricLockEnabled = AppPreferences.biometricLock
        BiometricLock.setEnabled(biometricLockEnabled)
        applyWindowFlags()
        BackupManager.refreshBackupWarning(applicationContext)
        openReminderId.value = intent?.getStringExtra(ReminderIntents.EXTRA_OPEN_ITEM_ID)
        createRequest.value = intent?.toCreateRequest()
        enableEdgeToEdge()
        setContent {
            val themeFlow = remember { AppPreferences.themeFlow() }
            val theme by themeFlow.collectAsStateWithLifecycle(initialValue = remember { AppPreferences.theme })
            val screenPrivacy by remember { AppPreferences.screenPrivacyFlow() }
                .collectAsStateWithLifecycle(initialValue = remember { screenPrivacyEnabled })
            val biometricLock by remember { AppPreferences.biometricLockFlow() }
                .collectAsStateWithLifecycle(initialValue = remember { biometricLockEnabled })
            val locked by BiometricLock.locked.collectAsStateWithLifecycle(
                minActiveState = Lifecycle.State.CREATED,
            )
            val focusManager = LocalFocusManager.current
            val keyboard = LocalSoftwareKeyboardController.current
            LaunchedEffect(locked) {
                if (locked) {
                    keyboard?.hide()
                    focusManager.clearFocus(force = true)
                }
            }
            LaunchedEffect(screenPrivacy, biometricLock, locked) {
                screenPrivacyEnabled = screenPrivacy
                biometricLockEnabled = biometricLock
                BiometricLock.setEnabled(biometricLock)
                applyWindowFlags()
            }
            val systemDark = (LocalContext.current.applicationContext.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val uiModeOverride = when (theme) {
                "light" -> Configuration.UI_MODE_NIGHT_NO
                "dark" -> Configuration.UI_MODE_NIGHT_YES
                else -> if (systemDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            }
            val openId by openReminderId.collectAsStateWithLifecycle()
            val request by createRequest.collectAsStateWithLifecycle()
            val onboardingCompleted by remember { AppPreferences.onboardingCompletedFlow() }
                .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.onboardingCompleted })
            var onboardingFinished by rememberSaveable { mutableStateOf(false) }
            val showOnboarding = !onboardingCompleted && !onboardingFinished
            var pendingAnnouncement by remember { mutableStateOf<Kind?>(null) }
            val announcementScope = rememberCoroutineScope()
            LaunchedEffect(showOnboarding, locked) {
                if (!showOnboarding && !locked && pendingAnnouncement == null) {
                    pendingAnnouncement = AnnouncementManager.pendingKind(this@MainActivity)
                }
            }
            NotifsyTheme(uiModeOverride = uiModeOverride) {
                Box(Modifier.fillMaxSize()) {
                    val contentModifier = Modifier.fillMaxSize()
                        .alpha(if (locked) 0f else 1f)
                        .then(if (locked) Modifier.clearAndSetSemantics { } else Modifier)
                    Box(contentModifier) {
                        Crossfade(
                            targetState = showOnboarding,
                            animationSpec = tween(250),
                            label = "onboarding_gate",
                        ) { onboarding ->
                            if (onboarding) {
                                OnboardingFlow(
                                    onFinished = {
                                        onboardingFinished = true
                                        (this@MainActivity.application as App).appScope.launch {
                                            AppPreferences.setOnboardingCompleted(true)
                                        }
                                    },
                                )
                            } else {
                                NotifsyApp(
                                    repository = (LocalContext.current.applicationContext as App).repository,
                                    openReminderId = openId,
                                    onOpenReminderConsumed = {
                                        intent?.removeExtra(ReminderIntents.EXTRA_OPEN_ITEM_ID)
                                        openReminderId.value = null
                                    },
                                    createRequest = request,
                                    onCreateRequestConsumed = {
                                        intent?.consumeCreateRequest()
                                        createRequest.value = null
                                    },
                                )
                            }
                        }
                    }
                    if (!locked) {
                        pendingAnnouncement?.let { kind ->
                            AnnouncementSheet(
                                kind = kind,
                                onDismiss = {
                                    announcementScope.launch {
                                        AnnouncementManager.markHandled(kind)
                                        pendingAnnouncement = null
                                    }
                                },
                            )
                        }
                    }
                    if (locked) {
                        BiometricLockScreen(
                            onUnlock = {
                                BiometricLock.showPrompt(
                                    activity = this@MainActivity,
                                    title = getString(R.string.biometric_unlock_title),
                                    subtitle = getString(R.string.biometric_unlock_subtitle),
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        screenPrivacyEnabled = AppPreferences.screenPrivacy
        biometricLockEnabled = AppPreferences.biometricLock
        BiometricLock.setEnabled(biometricLockEnabled)
        BiometricLock.onStart(this, biometricLockEnabled)
    }

    override fun onResume() {
        super.onResume()
        BiometricLock.onResume(this, biometricLockEnabled)
        applyWindowFlags()
        val app = application as App
        app.appScope.launch { app.repository.reconcile() }
        app.appScope.launch { BackupManager.runAutomaticBackupIfDue(applicationContext) }
    }

    override fun onPostResume() {
        super.onPostResume()
        BiometricLock.onPostResume(this, biometricLockEnabled)
    }

    override fun onPause() {
        if (biometricLockEnabled || screenPrivacyEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        super.onPause()
    }

    override fun onStop() {
        BiometricLock.onStop(this, biometricLockEnabled, isChangingConfigurations)
        super.onStop()
        if (isChangingConfigurations) return
        val app = application as App
        app.appScope.launch { app.repository.clearUndo() }
    }

    override fun onDestroy() {
        BiometricLock.onActivityDestroyed(this)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(ReminderIntents.EXTRA_OPEN_ITEM_ID)?.let {
            openReminderId.value = it
        }
        intent.toCreateRequest()?.let { createRequest.value = it }
    }

    private fun Intent.toCreateRequest(): CreateRequest? = when (action) {
        ACTION_CREATE_REMINDER -> CreateRequest()
        ACTION_CREATE_WITH_DRAFT -> CreateRequest(initialDraft = QuickAddHandoff.take())
        Intent.ACTION_SEND -> {
            val text = getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            CreateRequest(text?.takeIf { it.isNotBlank() })
        }
        else -> null
    }

    private fun Intent.consumeCreateRequest() {
        action = null
        removeExtra(Intent.EXTRA_TEXT)
    }

    private fun applyWindowFlags() {
        val secure = screenPrivacyEnabled ||
            (biometricLockEnabled && BiometricLock.locked.value)
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    companion object {
        const val ACTION_CREATE_REMINDER = "com.nvllz.notifsy.ACTION_CREATE_REMINDER"
        const val ACTION_CREATE_WITH_DRAFT = "com.nvllz.notifsy.ACTION_CREATE_WITH_DRAFT"
    }
}

package com.nvllz.notifsy.util

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.nvllz.notifsy.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object BiometricLock {
    const val AWAY_TIMEOUT_MS = 60_000L

    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private val lockScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var hasBackgrounded = false
    private var backgroundedAt = 0L
    private var unlockedWhenBackgrounded = false
    private var autoPromptShown = false
    private var authSession = 0
    private var lockJob: Job? = null

    private var activePrompt: BiometricPrompt? = null
    private var promptActivity: Activity? = null
    private var promptToken: Any? = null

    fun isSupported(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL,
        ) == BiometricManager.BIOMETRIC_SUCCESS

    fun setEnabled(enabled: Boolean) {
        if (enabled) return
        lockJob?.cancel()
        hasBackgrounded = false
        if (_locked.value) setLocked(false)
    }

    fun onStart(activity: Activity, enabled: Boolean) {
        lockJob?.cancel()
        if (!enabled || !isSupported(activity)) {
            if (_locked.value) setLocked(false)
            return
        }
        if (!hasBackgrounded) return
        if (isWithinGrace()) {
            hasBackgrounded = false
            if (_locked.value) setLocked(false)
            return
        }
        hasBackgrounded = false
        if (!_locked.value) setLocked(true)
    }

    fun onResume(activity: Activity, enabled: Boolean) {
        if (!enabled || !isSupported(activity)) {
            if (_locked.value) setLocked(false)
            return
        }
        if (isWithinGrace()) {
            hasBackgrounded = false
            if (_locked.value) setLocked(false)
            return
        }
        maybeAutoPrompt(activity, enabled)
    }

    fun onPostResume(activity: Activity, enabled: Boolean) {
        maybeAutoPrompt(activity, enabled)
    }

    private fun maybeAutoPrompt(activity: Activity, enabled: Boolean) {
        if (!enabled || !isSupported(activity)) return
        if (!_locked.value || autoPromptShown || isWithinGrace()) return
        autoPromptShown = showPrompt(
            activity = activity,
            title = activity.getString(R.string.biometric_unlock_title),
            subtitle = activity.getString(R.string.biometric_unlock_subtitle),
        )
    }

    fun onStop(activity: Activity, enabled: Boolean, changingConfigurations: Boolean) {
        if (changingConfigurations) return
        if (activePrompt != null) return
        if (!enabled || !isSupported(activity)) {
            if (_locked.value) setLocked(false)
            return
        }
        hasBackgrounded = true
        backgroundedAt = SystemClock.elapsedRealtime()
        unlockedWhenBackgrounded = !_locked.value
        autoPromptShown = false
        scheduleLock()
    }

    private fun isWithinGrace(): Boolean =
        hasBackgrounded && unlockedWhenBackgrounded &&
            SystemClock.elapsedRealtime() - backgroundedAt < AWAY_TIMEOUT_MS

    private fun scheduleLock() {
        lockJob?.cancel()
        lockJob = lockScope.launch {
            delay(AWAY_TIMEOUT_MS)
            if (hasBackgrounded && unlockedWhenBackgrounded && !_locked.value) {
                setLocked(true)
            }
        }
    }

    fun onActivityDestroyed(activity: Activity) {
        if (promptActivity === activity) {
            cancelPrompt()
            autoPromptShown = false
        }
    }

    fun showPrompt(
        activity: Activity,
        title: String,
        subtitle: String?,
        onSuccess: (() -> Unit)? = null,
    ): Boolean {
        val fragmentActivity = activity as? FragmentActivity ?: return false
        if (activity.isFinishing || activity.isDestroyed) return false
        if (activePrompt != null) return false
        if (!isSupported(activity)) return false

        val session = authSession
        val token = Any()
        promptToken = token
        promptActivity = activity

        val prompt = BiometricPrompt(
            fragmentActivity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult,
                ) {
                    if (promptToken !== token) return
                    finishPrompt()
                    if (session != authSession) return
                    setLocked(false)
                    onSuccess?.invoke()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (promptToken !== token) return
                    finishPrompt()
                    if (errorCode == BiometricPrompt.ERROR_CANCELED) autoPromptShown = false
                }

                override fun onAuthenticationFailed() = Unit
            },
        )
        activePrompt = prompt
        autoPromptShown = true

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
        if (subtitle != null) info.setSubtitle(subtitle)
        try {
            prompt.authenticate(info.build())
        } catch (_: Exception) {
            finishPrompt()
            autoPromptShown = false
            return false
        }
        return true
    }

    private fun setLocked(locked: Boolean) {
        if (_locked.value == locked) return
        _locked.value = locked
        authSession++
        autoPromptShown = false
        if (!locked) {
            lockJob?.cancel()
            hasBackgrounded = false
            unlockedWhenBackgrounded = false
        }
        cancelPrompt()
    }

    private fun finishPrompt() {
        activePrompt = null
        promptActivity = null
        promptToken = null
    }

    private fun cancelPrompt() {
        val current = activePrompt
        finishPrompt()
        current?.cancelAuthentication()
    }
}

package com.nvllz.notifsy.ui.announcement

import android.content.Context
import com.nvllz.notifsy.BuildConfig
import com.nvllz.notifsy.util.AppPreferences

object AnnouncementManager {

    private val STAR_MIN_AGE_MS =
        if (BuildConfig.DEBUG) 0L else 14L * 24 * 60 * 60 * 1000
    private val STAR_QUIET_MS =
        if (BuildConfig.DEBUG) 0L else 7L * 24 * 60 * 60 * 1000

    fun pendingKind(context: Context): Kind? {
        if (hasPendingAnnouncement()) return Kind.ANNOUNCEMENT
        if (shouldShowStarPrompt(context)) return Kind.STAR
        return null
    }

    private fun hasPendingAnnouncement(): Boolean {
        val announcement = AnnouncementContent.current ?: return false
        return announcement.id > AppPreferences.lastSeenAnnouncementVersion &&
            announcement.showIf()
    }

    private fun shouldShowStarPrompt(context: Context): Boolean {
        if (AppPreferences.starPromptHandled) return false
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val now = System.currentTimeMillis()
            val quietSince = maxOf(
                info.firstInstallTime,
                info.lastUpdateTime,
                AppPreferences.lastPromptShownMs,
            )
            now - info.firstInstallTime >= STAR_MIN_AGE_MS &&
                now - quietSince >= STAR_QUIET_MS
        } catch (_: Exception) {
            false
        }
    }

    suspend fun markHandled(kind: Kind) {
        AppPreferences.setLastPromptShownMs(System.currentTimeMillis())
        when (kind) {
            Kind.ANNOUNCEMENT -> AnnouncementContent.current?.let {
                AppPreferences.setLastSeenAnnouncementVersion(it.id)
            }
            Kind.STAR -> AppPreferences.setStarPromptHandled(true)
        }
    }
}

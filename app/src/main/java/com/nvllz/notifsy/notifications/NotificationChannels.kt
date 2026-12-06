package com.nvllz.notifsy.notifications

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.ScheduledAlert

object NotificationChannels {
    const val IMMEDIATE = "immediate_notifications"
    const val SCHEDULED_RING_VIBRATE = "scheduled_ring_vibrate"
    const val SCHEDULED_VIBRATE_ONLY = "scheduled_vibrate_only"
    const val SCHEDULED_SILENT = "scheduled_silent"

    private const val GROUP_SCHEDULED = "scheduled_reminders"
    private val vibrationPattern = longArrayOf(0, 250, 250, 250)

    fun channelId(alert: ScheduledAlert): String = when (alert) {
        ScheduledAlert.RING_VIBRATE -> SCHEDULED_RING_VIBRATE
        ScheduledAlert.VIBRATE_ONLY -> SCHEDULED_VIBRATE_ONLY
        ScheduledAlert.SILENT -> SCHEDULED_SILENT
    }

    fun open(context: Context, channelId: String) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            openAppSettings(context)
            return
        }
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            openAppSettings(context)
        }
    }

    private fun openAppSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun ensureAll(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannelGroup(
            NotificationChannelGroup(GROUP_SCHEDULED, context.getString(R.string.channel_group_scheduled)),
        )
        manager.createNotificationChannel(immediate(context))
        manager.createNotificationChannel(scheduledRingVibrate(context))
        manager.createNotificationChannel(scheduledVibrateOnly(context))
        manager.createNotificationChannel(scheduledSilent(context))
    }

    private fun immediate(context: Context) =
        NotificationChannel(
            IMMEDIATE,
            context.getString(R.string.channel_immediate),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(true)
        }

    private fun scheduledRingVibrate(context: Context) =
        NotificationChannel(
            SCHEDULED_RING_VIBRATE,
            context.getString(R.string.channel_scheduled_ring_vibrate),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .build()
            setSound(sound, attributes)
            enableVibration(true)
            setVibrationPattern(NotificationChannels.vibrationPattern)
            setShowBadge(true)
            group = GROUP_SCHEDULED
        }

    private fun scheduledVibrateOnly(context: Context) =
        NotificationChannel(
            SCHEDULED_VIBRATE_ONLY,
            context.getString(R.string.channel_scheduled_vibrate_only),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            setSound(null, null)
            enableVibration(true)
            setVibrationPattern(NotificationChannels.vibrationPattern)
            setShowBadge(true)
            group = GROUP_SCHEDULED
        }

    private fun scheduledSilent(context: Context) =
        NotificationChannel(
            SCHEDULED_SILENT,
            context.getString(R.string.channel_scheduled_silent),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(true)
            group = GROUP_SCHEDULED
        }
}

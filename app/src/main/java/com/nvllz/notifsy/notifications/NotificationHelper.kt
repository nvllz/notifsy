package com.nvllz.notifsy.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.Reminder
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.util.AppPreferences
import java.time.ZoneId

class NotificationHelper(context: Context) {
    private val context = context.applicationContext
    private val manager = NotificationManagerCompat.from(this.context)

    @SuppressLint("MissingPermission")
    fun post(reminder: Reminder, silent: Boolean = false) {
        if (!canPost()) return
        manager.notify(notificationId(reminder.id), build(reminder, silent))
    }

    fun cancel(id: String) {
        manager.cancel(notificationId(id))
    }

    fun cancel(notificationId: Int) {
        manager.cancel(notificationId)
    }

    fun activeIds(): Set<Int> =
        context.getSystemService(NotificationManager::class.java)
            .activeNotifications
            .mapTo(HashSet()) { it.id }

    fun isActive(id: String): Boolean = notificationId(id) in activeIds()

    fun canPost(reminder: Reminder): Boolean = canPost(channelIdOf(reminder))

    fun canPost(channelId: String): Boolean {
        if (!canPost()) return false
        val channel = manager.getNotificationChannel(channelId) ?: return true
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun channelIdOf(reminder: Reminder): String {
        val urgency = reminder.urgency
        if (urgency != null) return NotificationChannels.channelId(urgency.soundMode)
        return if (reminder.dateTime == null) {
            NotificationChannels.IMMEDIATE
        } else {
            NotificationChannels.channelId(reminder.alertStyle)
        }
    }

    private fun build(reminder: Reminder, silent: Boolean): Notification {
        val channelId = channelIdOf(reminder)
        val dueAt = reminder.dueAt
        val visibility = if (AppPreferences.biometricLock) {
            NotificationCompat.VISIBILITY_SECRET
        } else {
            NotificationCompat.VISIBILITY_PRIVATE
        }
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(ReminderIcons.iconOf(reminder.icon))
            .setContentTitle(reminder.title)
            .setColor(reminder.colorArgb)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(visibility)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(ReminderIntents.open(context, reminder.id))
            .setAutoCancel(false)
            .setOngoing(!reminder.dismissible)
            .setSilent(silent)
            .setOnlyAlertOnce(silent)
            .addAction(
                R.drawable.ic_check,
                context.getString(R.string.action_done),
                ReminderIntents.done(context, reminder.id),
            )
            .addAction(
                R.drawable.ic_hourglass,
                context.getString(R.string.notification_action_snooze),
                if (reminder.snoozeMinutes == null) {
                    ReminderIntents.snoozeAsk(context, reminder.id)
                } else {
                    ReminderIntents.snooze(context, reminder.id)
                },
            )
        if (reminder.urgency != null && reminder.urgentNextAt != null) {
            builder.addAction(
                R.drawable.ic_sound_silent,
                context.getString(R.string.notification_action_mute),
                ReminderIntents.mute(context, reminder.id),
            )
        }
        if (reminder.dateTime != null && dueAt != null) {
            builder.setWhen(dueAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        } else {
            builder.setShowWhen(false)
        }
        if (reminder.body.isNotBlank()) {
            builder.setContentText(reminder.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.body))
        }
        if (reminder.dismissible) {
            builder.setDeleteIntent(ReminderIntents.dismissed(context, reminder.id))
        } else {
            builder.setDeleteIntent(ReminderIntents.guard(context, reminder.id))
        }
        return builder.build()
    }

    private fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return manager.areNotificationsEnabled()
    }

    companion object {
        fun notificationId(id: String): Int = id.hashCode()
    }
}

package com.nvllz.notifsy.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.nvllz.notifsy.MainActivity
import com.nvllz.notifsy.snooze.SnoozeActivity

object ReminderIntents {
    const val ACTION_FIRE = "com.nvllz.notifsy.ACTION_FIRE"
    const val ACTION_GUARD = "com.nvllz.notifsy.ACTION_GUARD"
    const val ACTION_REALERT = "com.nvllz.notifsy.ACTION_REALERT"
    const val ACTION_DONE = "done"
    const val ACTION_SNOOZE = "snooze"
    const val ACTION_MUTE = "mute"
    const val ACTION_DISMISSED = "com.nvllz.notifsy.ACTION_DISMISSED"
    const val ACTION_OPEN = "com.nvllz.notifsy.ACTION_OPEN"

    const val EXTRA_ID = "com.nvllz.notifsy.EXTRA_ID"
    const val EXTRA_OPEN_ITEM_ID = "com.nvllz.notifsy.EXTRA_OPEN_ITEM_ID"

    fun fire(context: Context, id: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            Intent(context, AlarmReceiver::class.java)
                .setAction(ACTION_FIRE)
                .putExtra(EXTRA_ID, id),
            flags(),
        )

    fun guard(context: Context, id: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            Intent(context, AlarmReceiver::class.java)
                .setAction(ACTION_GUARD)
                .putExtra(EXTRA_ID, id),
            flags(),
        )

    fun realert(context: Context, id: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            Intent(context, AlarmReceiver::class.java)
                .setAction(ACTION_REALERT)
                .putExtra(EXTRA_ID, id),
            flags(),
        )

    fun done(context: Context, id: String): PendingIntent = action(context, id, ACTION_DONE)

    fun snooze(context: Context, id: String): PendingIntent = action(context, id, ACTION_SNOOZE)

    fun mute(context: Context, id: String): PendingIntent = action(context, id, ACTION_MUTE)

    fun snoozeAsk(context: Context, id: String): PendingIntent =
        PendingIntent.getActivity(
            context,
            id.hashCode(),
            Intent(context, SnoozeActivity::class.java)
                .setAction(ACTION_SNOOZE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_ID, id),
            flags(),
        )

    fun dismissed(context: Context, id: String): PendingIntent = action(context, id, ACTION_DISMISSED)

    fun open(context: Context, id: String): PendingIntent =
        PendingIntent.getActivity(
            context,
            id.hashCode(),
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_OPEN_ITEM_ID, id),
            flags(),
        )

    private fun action(context: Context, id: String, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            Intent(context, ActionReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_ID, id),
            flags(),
        )

    private fun flags(): Int = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
}

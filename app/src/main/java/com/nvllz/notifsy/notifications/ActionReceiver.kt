package com.nvllz.notifsy.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.nvllz.notifsy.App
import com.nvllz.notifsy.R
import com.nvllz.notifsy.util.DateTimeText
import kotlinx.coroutines.launch

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ReminderIntents.EXTRA_ID) ?: return
        val app = context.applicationContext as? App ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                when (intent.action) {
                    ReminderIntents.ACTION_DONE -> app.repository.done(id)
                    ReminderIntents.ACTION_SNOOZE -> {
                        val until = app.repository.snooze(id)?.snoozedUntil
                        if (until != null) {
                            Toast.makeText(
                                context,
                                context.getString(
                                    R.string.snoozed_until,
                                    DateTimeText.time(context, until.toLocalTime()),
                                ),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                    ReminderIntents.ACTION_MUTE -> {
                        if (app.repository.mute(id)) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.notification_alerts_muted),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                    ReminderIntents.ACTION_DISMISSED -> app.repository.dismissed(id)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

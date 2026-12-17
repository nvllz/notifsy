package com.nvllz.notifsy.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nvllz.notifsy.App
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ReminderIntents.ACTION_FIRE &&
            action != ReminderIntents.ACTION_GUARD &&
            action != ReminderIntents.ACTION_REALERT
        ) {
            return
        }
        val id = intent.getStringExtra(ReminderIntents.EXTRA_ID) ?: return
        val app = context.applicationContext as? App ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                when (action) {
                    ReminderIntents.ACTION_FIRE -> app.repository.deliver(id)
                    ReminderIntents.ACTION_GUARD -> app.repository.repair(id)
                    ReminderIntents.ACTION_REALERT -> app.repository.realert(id)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

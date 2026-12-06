package com.nvllz.notifsy

import android.app.Application
import com.nvllz.notifsy.data.ReminderDatabase
import com.nvllz.notifsy.data.ReminderRepository
import com.nvllz.notifsy.notifications.NotificationChannels
import com.nvllz.notifsy.notifications.NotificationHelper
import com.nvllz.notifsy.notifications.ReminderScheduler
import com.nvllz.notifsy.util.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var repository: ReminderRepository
        private set

    override fun onCreate() {
        super.onCreate()
        AppPreferences.init(this)
        appScope.launch { AppPreferences.seedFirstDayOfWeekIfNeeded() }
        NotificationChannels.ensureAll(this)
        repository = ReminderRepository(
            database = ReminderDatabase(this),
            scheduler = ReminderScheduler(this),
            notifier = NotificationHelper(this),
        )
        appScope.launch { repository.reconcile() }
    }
}

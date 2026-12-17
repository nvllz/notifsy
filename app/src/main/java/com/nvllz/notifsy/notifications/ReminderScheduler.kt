package com.nvllz.notifsy.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import com.nvllz.notifsy.util.SystemZoneClock
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderScheduler(
    context: Context,
    private val clock: Clock = SystemZoneClock,
) {
    private val context = context.applicationContext

    fun scheduleFire(id: String, at: LocalDateTime) {
        scheduleExact(ReminderIntents.fire(context, id), at)
    }

    fun cancelFire(id: String) {
        context.getSystemService(AlarmManager::class.java).cancel(ReminderIntents.fire(context, id))
    }

    fun scheduleRealert(id: String, at: LocalDateTime) {
        scheduleExact(ReminderIntents.realert(context, id), at)
    }

    fun cancelRealert(id: String) {
        context.getSystemService(AlarmManager::class.java)
            .cancel(ReminderIntents.realert(context, id))
    }

    private fun scheduleExact(pending: PendingIntent, at: LocalDateTime) {
        val trigger = triggerMillis(at)
        if (trigger <= clock.millis()) return
        val manager = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) {
            set(manager, exact = false, trigger, pending)
            return
        }
        if (!set(manager, exact = true, trigger, pending)) {
            set(manager, exact = false, trigger, pending)
        }
    }

    fun scheduleGuard(id: String) {
        set(
            context.getSystemService(AlarmManager::class.java),
            exact = false,
            clock.millis() + GUARD_INTERVAL_MILLIS,
            ReminderIntents.guard(context, id),
        )
    }

    fun cancelGuard(id: String) {
        context.getSystemService(AlarmManager::class.java).cancel(ReminderIntents.guard(context, id))
    }

    private fun set(
        manager: AlarmManager,
        exact: Boolean,
        trigger: Long,
        pending: PendingIntent,
    ): Boolean = try {
        if (exact) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        }
        true
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalStateException) {
        false
    }

    companion object {
        private const val GUARD_INTERVAL_MILLIS = 30 * 60 * 1000L

        fun triggerMillis(
            at: LocalDateTime,
            zone: ZoneId = ZoneId.systemDefault(),
        ): Long = at.atZone(zone).toInstant().toEpochMilli()
    }
}

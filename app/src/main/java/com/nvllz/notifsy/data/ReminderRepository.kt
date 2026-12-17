package com.nvllz.notifsy.data

import com.nvllz.notifsy.notifications.NotificationHelper
import com.nvllz.notifsy.notifications.ReminderScheduler
import com.nvllz.notifsy.ui.edit.ReminderDraft
import com.nvllz.notifsy.util.SystemZoneClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class DeletedBatch(
    val token: Long,
    val reminders: List<Reminder>,
)

data class ArchivedBatch(
    val token: Long,
    val reminders: List<Reminder>,
)

class ReminderRepository(
    private val database: ReminderDatabase,
    private val scheduler: ReminderScheduler,
    private val notifier: NotificationHelper,
    private val clock: Clock = SystemZoneClock,
) {
    private val mutex = Mutex()
    private val _reminders = MutableStateFlow<List<Reminder>>(emptyList())
    val reminders: StateFlow<List<Reminder>> = _reminders.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val requested = AtomicLong(0)
    private val handled = AtomicLong(0)
    private var published = false
    private var deletedBuffer: List<Reminder> = emptyList()
    private var deletedToken: Long = 0
    private var archivedBuffer: ArchivedBatch? = null
    private var archivedToken: Long = 0

    suspend fun refresh() = withContext(Dispatchers.IO) {
        mutex.withLock {
            publish(database.readAll())
        }
    }

    suspend fun reconcile(): Unit = withContext(Dispatchers.IO) {
        val ticket = requested.incrementAndGet()
        mutex.withLock {
            if (handled.get() >= ticket) return@withLock
            handled.set(requested.get())
            val now = now()
            var rows = database.readAll()
            publish(rows)
            val shown = notifier.activeIds()
            var alerted = false
            var changed = false
            val cleared = mutableListOf<Reminder>()
            for (current in rows) {
                var row = current
                if (row.archived) {
                    if (NotificationHelper.notificationId(row.id) in shown) notifier.cancel(row.id)
                    if (row.lastFiredAt != null) {
                        scheduler.cancelFire(row.id)
                        scheduler.cancelGuard(row.id)
                    }
                    scheduler.cancelRealert(row.id)
                    continue
                }
                if (row.repeatExpired()) {
                    val ended = endRepeat(row, now)
                    rows = if (ended == null) rows.without(row.id) else rows.replaced(ended)
                    changed = true
                    continue
                }
                val dueAt = row.dueAt
                if (!row.isDue(now)) {
                    val hadLastFired = row.lastFiredAt != null
                    val hadUrgentState = row.urgentAlerts != 0 ||
                        row.urgentNextAt != null ||
                        row.urgentMuted
                    if (hadLastFired || hadUrgentState) {
                        val clearedRow = row.copy(
                            lastFiredAt = null,
                            urgentAlerts = 0,
                            urgentNextAt = null,
                            urgentMuted = false,
                            updatedAt = now,
                        )
                        cleared.add(clearedRow)
                        rows = rows.replaced(clearedRow)
                        changed = true
                    }
                    if (NotificationHelper.notificationId(row.id) in shown) notifier.cancel(row.id)
                    if (hadLastFired && !row.dismissible) scheduler.cancelGuard(row.id)
                    scheduler.cancelRealert(row.id)
                    if (dueAt != null) scheduler.scheduleFire(row.id, dueAt)
                    continue
                }
                scheduler.cancelFire(row.id)
                if (row.lastFiredAt == null) {
                    if (!notifier.canPost(row)) {
                        scheduler.cancelRealert(row.id)
                        continue
                    }
                    val fired = row.onFired(now)
                    database.update(fired)
                    rows = rows.replaced(fired)
                    changed = true
                    if (fired.dismissible) {
                        scheduler.cancelGuard(fired.id)
                    } else {
                        scheduler.scheduleGuard(fired.id)
                    }
                    syncRealert(fired)
                    notifier.post(fired, silent = alerted)
                    alerted = true
                    continue
                }
                if (row.urgency != null &&
                    !row.urgentMuted &&
                    row.urgentAlerts == 0 &&
                    row.urgentNextAt == null
                ) {
                    val rearmed = row.rearmedUrgent(now)
                    database.update(rearmed)
                    rows = rows.replaced(rearmed)
                    row = rearmed
                    changed = true
                }
                val urgency = row.urgency
                val nextAt = row.urgentNextAt
                if (urgency != null && !row.urgentMuted && nextAt != null) {
                    if (row.urgentAlerts < urgency.maxRealerts) {
                        if (!nextAt.isAfter(now)) {
                            if (!notifier.canPost(row)) {
                                scheduler.cancelGuard(row.id)
                                scheduler.cancelRealert(row.id)
                                continue
                            }
                            val updated = row.onRealert(now)
                            database.update(updated)
                            rows = rows.replaced(updated)
                            changed = true
                            if (updated.dismissible) {
                                scheduler.cancelGuard(updated.id)
                            } else {
                                scheduler.scheduleGuard(updated.id)
                            }
                            syncRealert(updated)
                            notifier.post(updated, silent = false)
                            alerted = true
                            continue
                        }
                    } else {
                        val capped = row.copy(urgentNextAt = null, updatedAt = now)
                        database.update(capped)
                        rows = rows.replaced(capped)
                        row = capped
                        changed = true
                        scheduler.cancelRealert(capped.id)
                    }
                }
                if (!row.dismissible) {
                    if (!notifier.canPost(row)) {
                        scheduler.cancelGuard(row.id)
                        scheduler.cancelRealert(row.id)
                        continue
                    }
                    scheduler.scheduleGuard(row.id)
                    syncRealert(row)
                    if (NotificationHelper.notificationId(row.id) !in shown) {
                        notifier.post(row, silent = true)
                    }
                } else {
                    scheduler.cancelGuard(row.id)
                    if (notifier.canPost(row)) {
                        syncRealert(row)
                    } else {
                        scheduler.cancelRealert(row.id)
                    }
                    val missing = NotificationHelper.notificationId(row.id) !in shown
                    if (missing && notifier.canPost(row)) notifier.post(row, silent = true)
                }
            }
            val knownIds = rows.mapTo(HashSet()) { NotificationHelper.notificationId(it.id) }
            shown.forEach { id ->
                if (id !in knownIds) notifier.cancel(id)
            }
            database.updateAll(cleared)
            if (changed) publish(rows)
        }
    }

    suspend fun importAll(reminders: List<Reminder>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val importedIds = reminders.mapTo(HashSet()) { it.id }
            val previousIds = database.readIds()
            database.replaceAll(reminders)
            previousIds.forEach { id ->
                if (id !in importedIds) {
                    scheduler.cancelFire(id)
                    scheduler.cancelGuard(id)
                    scheduler.cancelRealert(id)
                }
            }
            deletedBuffer = emptyList()
            deletedToken = 0
            archivedBuffer = null
            archivedToken = 0
            publish(database.readAll())
        }
        reconcile()
    }

    suspend fun create(draft: ReminderDraft): Reminder = withContext(Dispatchers.IO) {
        mutex.withLock {
            require(draft.title.isNotBlank()) { "A reminder needs a title" }
            val now = now()
            val reminder = draft.toNewReminder(UUID.randomUUID().toString(), now)
            val (prepared, silent) = prepareDelivery(normalizePastAnchor(reminder, null, now), now)
            database.insert(prepared)
            publishUpsert(prepared)
            deliver(prepared, silent, now)
            prepared
        }
    }

    suspend fun update(id: String, draft: ReminderDraft): Reminder? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val existing = database.readById(id) ?: return@withLock null
            require(draft.title.isNotBlank()) { "A reminder needs a title" }
            val now = now()
            val updated = draft.applyTo(existing, now)
            val (prepared, silent) = prepareDelivery(
                normalizePastAnchor(updated, existing, now),
                now,
            )
            database.update(prepared)
            publishUpsert(prepared)
            deliver(prepared, silent, now)
            prepared
        }
    }

    suspend fun archive(id: String): ArchivedBatch? = archiveAll(listOf(id))

    suspend fun archiveAll(ids: List<String>): ArchivedBatch? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val existing = ids.mapNotNull { database.readById(it) }
            if (existing.isEmpty()) return@withLock null
            val now = now()
            val batch = rememberArchived(existing)
            existing.forEach { reminder ->
                if (reminder.temporary) {
                    database.delete(reminder.id)
                    publishRemove(reminder.id)
                } else {
                    val archived = reminder.copy(
                        archived = true,
                        archivedAt = now,
                        hidden = false,
                        urgentAlerts = 0,
                        urgentNextAt = null,
                        urgentMuted = false,
                        updatedAt = now,
                    )
                    database.update(archived)
                    publishUpsert(archived)
                }
                cancelDelivery(reminder.id)
            }
            batch
        }
    }

    suspend fun setHidden(ids: List<String>, hidden: Boolean): List<Reminder> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val now = now()
                val updated = ids.distinct().mapNotNull { id ->
                    val existing = database.readById(id) ?: return@mapNotNull null
                    if (existing.hidden == hidden) return@mapNotNull null
                    existing.copy(hidden = hidden, updatedAt = now)
                }
                if (updated.isEmpty()) return@withLock emptyList()
                database.updateAll(updated)
                publishUpsertAll(updated)
                updated
            }
        }

    suspend fun delete(id: String): DeletedBatch? = deleteAll(listOf(id))

    suspend fun deleteAll(ids: List<String>): DeletedBatch? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val existing = ids.mapNotNull { database.readById(it) }
            if (existing.isEmpty()) return@withLock null
            existing.forEach { reminder ->
                database.delete(reminder.id)
                publishRemove(reminder.id)
            }
            val batch = rememberDeleted(existing)
            existing.forEach { cancelDelivery(it.id) }
            batch
        }
    }

    suspend fun deleteAllArchived(): DeletedBatch? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val archived = database.readAll().filter { it.archived }
            if (archived.isEmpty()) return@withLock null
            database.deleteAllArchived()
            publishRemoveArchived()
            val batch = rememberDeleted(archived)
            archived.forEach { cancelDelivery(it.id) }
            batch
        }
    }

    suspend fun undoDelete(token: Long): List<Reminder> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (token != deletedToken || deletedBuffer.isEmpty()) return@withLock emptyList()
            val now = now()
            val restored = deletedBuffer.map { prepareDelivery(it.clearedUrgent(), now) }
            database.insertAll(restored.map { it.first })
            deletedBuffer = emptyList()
            deletedToken = 0
            publishAddAll(restored.map { it.first })
            restored.forEach { (reminder, silent) -> deliver(reminder, silent, now) }
            restored.map { it.first }
        }
    }

    suspend fun discardDelete(token: Long) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (token == deletedToken) {
                deletedBuffer = emptyList()
                deletedToken = 0
            }
        }
    }

    suspend fun restore(id: String): Reminder? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val existing = database.readById(id) ?: return@withLock null
            if (!existing.archived) return@withLock existing
            val now = now()
            val restored = existing.copy(
                archived = false,
                archivedAt = null,
                hidden = false,
                urgentAlerts = 0,
                urgentNextAt = null,
                urgentMuted = false,
                updatedAt = now,
            )
            val (prepared, silent) = prepareDelivery(restored, now)
            database.update(prepared)
            archivedBuffer = null
            archivedToken = 0
            publishUpsert(prepared)
            deliver(prepared, silent, now)
            prepared
        }
    }

    suspend fun undoArchive(token: Long): List<Reminder> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val batch = archivedBuffer ?: return@withLock emptyList()
            if (token != batch.token) return@withLock emptyList()
            val now = now()
            val restored = batch.reminders.map { reminder ->
                prepareDelivery(
                    reminder.copy(
                        archived = false,
                        archivedAt = null,
                        urgentAlerts = 0,
                        urgentNextAt = null,
                        urgentMuted = false,
                        updatedAt = now,
                    ),
                    now,
                )
            }
            database.insertAll(restored.map { it.first })
            archivedBuffer = null
            archivedToken = 0
            publishAddAll(restored.map { it.first })
            restored.forEach { (reminder, silent) -> deliver(reminder, silent, now) }
            restored.map { it.first }
        }
    }

    suspend fun discardArchive(token: Long) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (token == archivedToken) {
                archivedBuffer = null
                archivedToken = 0
            }
        }
    }

    suspend fun clearUndo() = withContext(Dispatchers.IO) {
        mutex.withLock {
            deletedBuffer = emptyList()
            deletedToken = 0
            archivedBuffer = null
            archivedToken = 0
        }
    }

    suspend fun deliver(id: String): Reminder? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val reminder = database.readById(id) ?: return@withLock null
            if (reminder.archived) {
                cancelDelivery(id)
                return@withLock null
            }
            val now = now()
            if (reminder.repeatExpired()) {
                val ended = endRepeat(reminder, now)
                if (ended == null) publishRemove(reminder.id) else publishUpsert(ended)
                return@withLock null
            }
            val dueAt = reminder.dueAt
            if (dueAt != null && dueAt.isAfter(now)) {
                scheduler.cancelRealert(id)
                scheduler.scheduleFire(id, dueAt)
                return@withLock null
            }
            if (!notifier.canPost(reminder)) {
                scheduler.cancelGuard(id)
                scheduler.cancelRealert(id)
                return@withLock null
            }
            val alreadyFired = reminder.lastFiredAt != null
            val fired = if (alreadyFired) {
                reminder.copy(lastFiredAt = now, updatedAt = now)
            } else {
                reminder.onFired(now)
            }
            database.update(fired)
            publishUpsert(fired)
            if (fired.dismissible) scheduler.cancelGuard(id) else scheduler.scheduleGuard(id)
            syncRealert(fired)
            notifier.post(fired, silent = alreadyFired)
            fired
        }
    }

    suspend fun realert(id: String): Reminder? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val reminder = database.readById(id)
            if (reminder == null || reminder.archived) {
                cancelDelivery(id)
                return@withLock null
            }
            val urgency = reminder.urgency
            if (urgency == null) {
                scheduler.cancelRealert(id)
                return@withLock null
            }
            val now = now()
            if (reminder.repeatExpired()) {
                val ended = endRepeat(reminder, now)
                if (ended == null) publishRemove(reminder.id) else publishUpsert(ended)
                return@withLock null
            }
            if (reminder.urgentMuted) {
                scheduler.cancelRealert(id)
                return@withLock null
            }
            val nextAt = reminder.urgentNextAt
            if (nextAt == null) {
                scheduler.cancelRealert(id)
                return@withLock null
            }
            if (reminder.urgentAlerts >= urgency.maxRealerts) {
                val capped = reminder.copy(urgentNextAt = null, updatedAt = now)
                database.update(capped)
                publishUpsert(capped)
                scheduler.cancelRealert(id)
                return@withLock capped
            }
            if (nextAt.isAfter(now)) {
                scheduler.scheduleRealert(id, nextAt)
                return@withLock reminder
            }
            if (!reminder.isDue(now)) {
                scheduler.cancelRealert(id)
                return@withLock reminder
            }
            if (!notifier.canPost(reminder)) {
                scheduler.cancelRealert(id)
                return@withLock reminder
            }
            val updated = reminder.onRealert(now)
            database.update(updated)
            publishUpsert(updated)
            if (!updated.dismissible) scheduler.scheduleGuard(id)
            syncRealert(updated)
            notifier.post(updated, silent = false)
            updated
        }
    }

    suspend fun mute(id: String): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val existing = database.readById(id)
            if (existing == null || existing.archived || existing.urgency == null) {
                scheduler.cancelRealert(id)
                return@withLock false
            }
            if (existing.urgentMuted && existing.urgentNextAt == null) {
                scheduler.cancelRealert(id)
                return@withLock true
            }
            val now = now()
            val updated = existing.copy(
                urgentNextAt = null,
                urgentMuted = true,
                updatedAt = now,
            )
            database.update(updated)
            publishUpsert(updated)
            scheduler.cancelRealert(id)
            if (notifier.isActive(id)) notifier.post(updated, silent = true)
            true
        }
    }

    suspend fun repair(id: String): Reminder? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val reminder = database.readById(id)
            if (reminder == null || reminder.archived) {
                cancelDelivery(id)
                return@withLock null
            }
            val now = now()
            if (reminder.repeatExpired()) {
                val ended = endRepeat(reminder, now)
                if (ended == null) publishRemove(reminder.id) else publishUpsert(ended)
                return@withLock null
            }
            if (reminder.dismissible || reminder.lastFiredAt == null || !reminder.isDue(now)) {
                scheduler.cancelGuard(id)
                return@withLock reminder
            }
            if (!notifier.canPost(reminder)) {
                scheduler.cancelGuard(id)
                return@withLock reminder
            }
            scheduler.scheduleGuard(id)
            if (!notifier.isActive(id)) notifier.post(reminder, silent = true)
            reminder
        }
    }

    suspend fun done(id: String): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val existing = database.readById(id)
            if (existing == null) {
                cancelDelivery(id)
                return@withLock false
            }
            if (existing.archived) {
                cancelDelivery(id)
                return@withLock false
            }
            val now = now()
            val repetition = existing.repetition
            when {
                repetition != null -> {
                    val current = existing.dateTime ?: now
                    val until = repetition.until
                    if (until != null && current.isAfter(until)) {
                        val ended = endRepeat(existing, now)
                        if (ended == null) publishRemove(id) else publishUpsert(ended)
                        return@withLock true
                    }
                    var cursor = current
                    var next = RepeatSchedule.nextOccurrence(cursor, repetition)
                    var seriesEnded = false
                    while (!next.isAfter(now)) {
                        if (!next.isAfter(cursor) ||
                            (until != null && next.isAfter(until))
                        ) {
                            seriesEnded = true
                            break
                        }
                        cursor = next
                        next = RepeatSchedule.nextOccurrence(cursor, repetition)
                    }
                    if (seriesEnded || (until != null && next.isAfter(until))) {
                        val ended = endRepeat(existing, now)
                        if (ended == null) publishRemove(id) else publishUpsert(ended)
                        return@withLock true
                    }
                    val updated = existing.copy(
                        dateTime = next,
                        snoozedUntil = null,
                        lastFiredAt = null,
                        urgentAlerts = 0,
                        urgentNextAt = null,
                        urgentMuted = false,
                        updatedAt = now,
                    )
                    database.update(updated)
                    publishUpsert(updated)
                    notifier.cancel(id)
                    scheduler.cancelFire(id)
                    scheduler.cancelGuard(id)
                    scheduler.cancelRealert(id)
                    scheduler.scheduleFire(id, next)
                }
                existing.temporary -> {
                    database.delete(id)
                    publishRemove(id)
                    cancelDelivery(id)
                }
                else -> {
                    val updated = existing.copy(
                        archived = true,
                        archivedAt = now,
                        hidden = false,
                        urgentAlerts = 0,
                        urgentNextAt = null,
                        urgentMuted = false,
                        updatedAt = now,
                    )
                    database.update(updated)
                    publishUpsert(updated)
                    cancelDelivery(id)
                }
            }
            true
        }
    }

    suspend fun snooze(id: String): Reminder? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val existing = database.readById(id)
            if (existing == null) {
                cancelDelivery(id)
                return@withLock null
            }
            if (existing.archived) {
                cancelDelivery(id)
                return@withLock null
            }
            val minutes = existing.snoozeMinutes ?: return@withLock existing
            val now = now()
            val until = now.withSecond(0).withNano(0)
                .plusMinutes(minutes.coerceAtLeast(1).toLong())
            val updated = existing.copy(
                snoozedUntil = until,
                lastFiredAt = null,
                urgentAlerts = 0,
                urgentNextAt = null,
                urgentMuted = false,
                updatedAt = now,
            )
            database.update(updated)
            publishUpsert(updated)
            notifier.cancel(id)
            scheduler.cancelFire(id)
            scheduler.cancelGuard(id)
            scheduler.cancelRealert(id)
            scheduler.scheduleFire(id, until)
            updated
        }
    }

    suspend fun snoozeUntil(id: String, until: LocalDateTime): Reminder? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val existing = database.readById(id)
                if (existing == null) {
                    cancelDelivery(id)
                    return@withLock null
                }
                if (existing.archived) {
                    cancelDelivery(id)
                    return@withLock null
                }
                val now = now()
                if (!until.isAfter(now)) {
                    val cleared = existing.copy(
                        snoozedUntil = null,
                        lastFiredAt = null,
                        urgentAlerts = 0,
                        urgentNextAt = null,
                        urgentMuted = false,
                        updatedAt = now,
                    )
                    scheduler.cancelRealert(id)
                    val (prepared, silent) = prepareDelivery(cleared, now)
                    database.update(prepared)
                    publishUpsert(prepared)
                    deliver(prepared, silent, now)
                    return@withLock prepared
                }
                val updated = existing.copy(
                    snoozedUntil = until,
                    lastFiredAt = null,
                    urgentAlerts = 0,
                    urgentNextAt = null,
                    urgentMuted = false,
                    updatedAt = now,
                )
                database.update(updated)
                publishUpsert(updated)
                notifier.cancel(id)
                scheduler.cancelFire(id)
                scheduler.cancelGuard(id)
                scheduler.cancelRealert(id)
                scheduler.scheduleFire(id, until)
                updated
            }
        }

    suspend fun dismissed(id: String): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val existing = database.readById(id)
            if (existing == null) {
                cancelDelivery(id)
                return@withLock false
            }
            if (existing.archived) {
                cancelDelivery(id)
                return@withLock false
            }
            if (!existing.dismissible) return@withLock false
            val now = now()
            if (existing.temporary) {
                database.delete(id)
                publishRemove(id)
            } else {
                val updated = existing.copy(
                    archived = true,
                    archivedAt = now,
                    hidden = false,
                    urgentAlerts = 0,
                    urgentNextAt = null,
                    urgentMuted = false,
                    updatedAt = now,
                )
                database.update(updated)
                publishUpsert(updated)
            }
            cancelDelivery(id)
            true
        }
    }

    private fun Reminder.repeatExpired(): Boolean {
        val until = repetition?.until ?: return false
        return dateTime?.isAfter(until) == true
    }

    private fun endRepeat(reminder: Reminder, now: LocalDateTime): Reminder? {
        val delete = reminder.temporary ||
            reminder.repetition?.endAction == RepeatEndAction.DELETE
        if (delete) {
            database.delete(reminder.id)
            cancelDelivery(reminder.id)
            return null
        }
        val archived = reminder.copy(
            archived = true,
            archivedAt = now,
            hidden = false,
            urgentAlerts = 0,
            urgentNextAt = null,
            urgentMuted = false,
            updatedAt = now,
        )
        database.update(archived)
        cancelDelivery(reminder.id)
        return archived
    }

    private fun normalizePastAnchor(
        reminder: Reminder,
        previous: Reminder?,
        now: LocalDateTime,
    ): Reminder {
        val repetition = reminder.repetition ?: return reminder
        val anchor = reminder.dateTime ?: return reminder
        if (anchor.isAfter(now)) return reminder
        if (previous != null && previous.dateTime == anchor && previous.lastFiredAt != null) {
            return reminder
        }
        val next = RepeatSchedule.nextOccurrenceAfter(anchor, repetition, now) ?: return reminder
        return reminder.copy(dateTime = next)
    }

    private fun prepareDelivery(reminder: Reminder, now: LocalDateTime): Pair<Reminder, Boolean> {
        if (reminder.archived) return reminder to false
        val dueAt = reminder.dueAt
        if (dueAt != null && dueAt.isAfter(now)) {
            val prepared = if (reminder.lastFiredAt == null && !reminder.hasUrgentState()) {
                reminder
            } else {
                reminder.clearedUrgent().copy(lastFiredAt = null)
            }
            return prepared to false
        }
        if (!notifier.canPost(reminder)) return reminder to false
        return if (reminder.lastFiredAt == null) {
            reminder.onFired(now) to false
        } else {
            val prepared = if (reminder.urgency != null &&
                !reminder.urgentMuted &&
                reminder.urgentAlerts == 0 &&
                reminder.urgentNextAt == null
            ) {
                reminder.rearmedUrgent(now)
            } else {
                reminder
            }
            prepared to true
        }
    }

    private fun deliver(reminder: Reminder, silent: Boolean, now: LocalDateTime) {
        if (reminder.archived) {
            cancelDelivery(reminder.id)
            return
        }
        val dueAt = reminder.dueAt
        notifier.cancel(reminder.id)
        scheduler.cancelFire(reminder.id)
        scheduler.cancelRealert(reminder.id)
        if (dueAt != null && dueAt.isAfter(now)) {
            scheduler.cancelGuard(reminder.id)
            scheduler.scheduleFire(reminder.id, dueAt)
        } else if (notifier.canPost(reminder)) {
            if (reminder.dismissible) {
                scheduler.cancelGuard(reminder.id)
            } else {
                scheduler.scheduleGuard(reminder.id)
            }
            syncRealert(reminder)
            notifier.post(reminder, silent)
        } else {
            scheduler.cancelGuard(reminder.id)
        }
    }

    private fun cancelDelivery(id: String) {
        scheduler.cancelFire(id)
        scheduler.cancelGuard(id)
        scheduler.cancelRealert(id)
        notifier.cancel(id)
    }

    private fun Reminder.clearedUrgent(): Reminder = copy(
        urgentAlerts = 0,
        urgentNextAt = null,
        urgentMuted = false,
    )

    private fun Reminder.hasUrgentState(): Boolean =
        urgentAlerts != 0 || urgentNextAt != null || urgentMuted

    private fun Reminder.onFired(now: LocalDateTime): Reminder {
        val urgencyConfig = urgency
        val fired = if (urgencyConfig == null) {
            clearedUrgent()
        } else {
            val cycle = UrgentSchedule.arm(now, urgencyConfig)
            copy(
                urgentAlerts = cycle.alerts,
                urgentNextAt = cycle.nextAt,
                urgentMuted = false,
            )
        }
        return fired.copy(lastFiredAt = now, updatedAt = now)
    }

    private fun Reminder.onRealert(now: LocalDateTime): Reminder {
        val urgencyConfig = urgency ?: return this
        val cycle = UrgentSchedule.realert(now, urgentAlerts, urgencyConfig)
        return copy(
            urgentAlerts = cycle.alerts,
            urgentNextAt = cycle.nextAt,
            updatedAt = now,
        )
    }

    private fun Reminder.rearmedUrgent(now: LocalDateTime): Reminder {
        val urgencyConfig = urgency ?: return this
        val cycle = UrgentSchedule.arm(now, urgencyConfig)
        return copy(
            urgentAlerts = cycle.alerts,
            urgentNextAt = cycle.nextAt,
            urgentMuted = false,
            updatedAt = now,
        )
    }

    private fun syncRealert(reminder: Reminder) {
        val nextAt = reminder.urgentNextAt
        if (reminder.urgency != null && !reminder.urgentMuted && nextAt != null) {
            scheduler.scheduleRealert(reminder.id, nextAt)
        } else {
            scheduler.cancelRealert(reminder.id)
        }
    }

    private fun now(): LocalDateTime = LocalDateTime.now(clock)

    private fun publish(rows: List<Reminder>) {
        _reminders.value = rows
        published = true
        _loaded.value = true
    }

    private fun publishUpsert(reminder: Reminder) {
        if (!published) return
        _reminders.value = _reminders.value.replaced(reminder)
    }

    private fun publishUpsertAll(reminders: List<Reminder>) {
        if (!published || reminders.isEmpty()) return
        val byId = reminders.associateBy { it.id }
        _reminders.value = _reminders.value.map { byId[it.id] ?: it }
    }

    private fun publishAddAll(reminders: List<Reminder>) {
        if (!published || reminders.isEmpty()) return
        val ids = reminders.mapTo(HashSet()) { it.id }
        _reminders.value = _reminders.value.filterNot { it.id in ids } + reminders
    }

    private fun publishRemove(id: String) {
        if (!published) return
        _reminders.value = _reminders.value.without(id)
    }

    private fun publishRemoveArchived() {
        if (!published) return
        _reminders.value = _reminders.value.filterNot { it.archived }
    }

    private fun rememberDeleted(rows: List<Reminder>): DeletedBatch {
        deletedToken += 1
        deletedBuffer = rows
        return DeletedBatch(deletedToken, rows)
    }

    private fun rememberArchived(rows: List<Reminder>): ArchivedBatch {
        archivedToken += 1
        return ArchivedBatch(archivedToken, rows).also { archivedBuffer = it }
    }
}

private fun List<Reminder>.replaced(reminder: Reminder): List<Reminder> {
    val index = indexOfFirst { it.id == reminder.id }
    if (index < 0) return this + reminder
    return toMutableList().also { it[index] = reminder }
}

private fun List<Reminder>.without(id: String): List<Reminder> = filterNot { it.id == id }

private fun ReminderDraft.toNewReminder(
    id: String,
    now: LocalDateTime,
): Reminder = Reminder(
    id = id,
    title = title,
    body = body,
    colorArgb = color,
    icon = icon,
    dateTime = dateTime,
    repetition = repetition,
    alertStyle = alertStyle,
    dismissible = dismissible,
    temporary = temporary,
    hidden = false,
    archived = false,
    archivedAt = null,
    snoozedUntil = null,
    snoozeMinutes = snoozeMinutes,
    lastFiredAt = null,
    urgency = urgency,
    urgentAlerts = 0,
    urgentNextAt = null,
    urgentMuted = false,
    createdAt = now,
    updatedAt = now,
)

private fun ReminderDraft.applyTo(existing: Reminder, now: LocalDateTime): Reminder =
    existing.copy(
        title = title,
        body = body,
        colorArgb = color,
        icon = icon,
        dateTime = dateTime,
        repetition = repetition,
        alertStyle = alertStyle,
        dismissible = dismissible,
        temporary = temporary,
        snoozedUntil = null,
        snoozeMinutes = snoozeMinutes,
        urgency = urgency,
        urgentAlerts = 0,
        urgentNextAt = null,
        urgentMuted = false,
        updatedAt = now,
    )

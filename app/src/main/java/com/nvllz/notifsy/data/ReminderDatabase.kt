package com.nvllz.notifsy.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter

class ReminderDatabase(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    init {
        setWriteAheadLoggingEnabled(true)
    }

    fun readAll(): List<Reminder> {
        val rows = mutableListOf<Reminder>()
        readableDatabase.query(TABLE, null, null, null, null, null, "$COL_CREATED_AT ASC")
            .use { cursor ->
                while (cursor.moveToNext()) {
                    try {
                        rows.add(cursor.readReminder())
                    } catch (e: Exception) {
                        Log.w(TAG, "Skipping malformed reminder row", e)
                    }
                }
            }
        return rows
    }

    fun readIds(): List<String> {
        val ids = mutableListOf<String>()
        readableDatabase.query(
            TABLE,
            arrayOf(COL_ID),
            null,
            null,
            null,
            null,
            "$COL_CREATED_AT ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) ids.add(cursor.getString(0))
        }
        return ids
    }

    fun readById(id: String): Reminder? =
        readableDatabase.query(TABLE, null, "$COL_ID = ?", arrayOf(id), null, null, null)
            .use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                try {
                    cursor.readReminder()
                } catch (e: Exception) {
                    Log.w(TAG, "Skipping malformed reminder $id", e)
                    null
                }
            }

    fun insert(reminder: Reminder) {
        writableDatabase.insertWithOnConflict(
            TABLE,
            null,
            reminder.toValues(),
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun insertAll(reminders: List<Reminder>) {
        if (reminders.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            reminders.forEach {
                db.insertWithOnConflict(TABLE, null, it.toValues(), SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun replaceAll(reminders: List<Reminder>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE, null, null)
            reminders.forEach {
                db.insertWithOnConflict(TABLE, null, it.toValues(), SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun update(reminder: Reminder): Boolean =
        writableDatabase.update(
            TABLE,
            reminder.toValues(),
            "$COL_ID = ?",
            arrayOf(reminder.id),
        ) > 0

    fun updateAll(reminders: List<Reminder>) {
        if (reminders.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            reminders.forEach {
                db.update(TABLE, it.toValues(), "$COL_ID = ?", arrayOf(it.id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun delete(id: String): Boolean =
        writableDatabase.delete(TABLE, "$COL_ID = ?", arrayOf(id)) > 0

    fun deleteAllArchived(): Int =
        writableDatabase.delete(TABLE, "$COL_ARCHIVED = 1", null)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE (
                $COL_ID TEXT PRIMARY KEY NOT NULL,
                $COL_TITLE TEXT NOT NULL,
                $COL_BODY TEXT NOT NULL DEFAULT '',
                $COL_COLOR INTEGER NOT NULL,
                $COL_ICON TEXT NOT NULL DEFAULT '${ReminderIcons.DEFAULT}',
                $COL_DATE_TIME TEXT,
                $COL_REPEAT_TYPE TEXT,
                $COL_REPEAT_NUMBER INTEGER,
                $COL_REPEAT_DAYS TEXT,
                $COL_REPEAT_WEEK_START TEXT,
                $COL_REPEAT_DAYS_OF_MONTH TEXT,
                $COL_REPEAT_MONTHS TEXT,
                $COL_REPEAT_UNTIL TEXT,
                $COL_REPEAT_END_ACTION TEXT NOT NULL DEFAULT '${RepeatEndAction.ARCHIVE.name}',
                $COL_REPEAT_TIMES TEXT,
                $COL_REPEAT_WEEKDAY TEXT,
                $COL_REPEAT_WEEKDAY_POSITIONS TEXT,
                $COL_REPEAT_SKIPS TEXT,
                $COL_REPEAT_SKIP_MODE TEXT NOT NULL DEFAULT '${SkipMode.OMIT.name}',
                $COL_ALERT_STYLE TEXT NOT NULL DEFAULT '${ScheduledAlert.RING_VIBRATE.name}',
                $COL_DISMISSIBLE INTEGER NOT NULL DEFAULT 0,
                $COL_TEMPORARY INTEGER NOT NULL DEFAULT 0,
                $COL_HIDDEN INTEGER NOT NULL DEFAULT 0,
                $COL_ARCHIVED INTEGER NOT NULL DEFAULT 0,
                $COL_ARCHIVED_AT TEXT,
                $COL_SNOOZED_UNTIL TEXT,
                $COL_SNOOZE_MINUTES INTEGER,
                $COL_LAST_FIRED_AT TEXT,
                $COL_URGENT_INTERVAL INTEGER,
                $COL_URGENT_MAX_ALERTS INTEGER NOT NULL DEFAULT ${Urgency.DEFAULT_MAX_REALERTS},
                $COL_URGENT_SOUND TEXT,
                $COL_URGENT_ALERTS INTEGER NOT NULL DEFAULT 0,
                $COL_URGENT_NEXT_AT TEXT,
                $COL_URGENT_MUTED INTEGER NOT NULL DEFAULT 0,
                $COL_CREATED_AT TEXT NOT NULL,
                $COL_UPDATED_AT TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_reminders_date ON $TABLE($COL_DATE_TIME)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_reminders_archived ON $TABLE($COL_ARCHIVED)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        Log.i(TAG, "Migrating database from version $oldVersion to $newVersion")
        if (oldVersion < 14) {
            addColumnIfMissing(db, COL_URGENT_INTERVAL, "INTEGER")
            addColumnIfMissing(
                db,
                COL_URGENT_MAX_ALERTS,
                "INTEGER NOT NULL DEFAULT ${Urgency.DEFAULT_MAX_REALERTS}",
            )
            addColumnIfMissing(db, COL_URGENT_SOUND, "TEXT")
            addColumnIfMissing(db, COL_URGENT_ALERTS, "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, COL_URGENT_NEXT_AT, "TEXT")
            addColumnIfMissing(db, COL_URGENT_MUTED, "INTEGER NOT NULL DEFAULT 0")
        }
    }

    private fun addColumnIfMissing(db: SQLiteDatabase, column: String, definition: String) {
        var present = false
        db.rawQuery("PRAGMA table_info($TABLE)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == column) {
                    present = true
                    break
                }
            }
        }
        if (!present) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $column $definition")
        }
    }

    private fun Cursor.readReminder(): Reminder {
        val repeatTypeName = stringOrNull(COL_REPEAT_TYPE)
        val repeatNumber = intOrNull(COL_REPEAT_NUMBER)
        val repetition = when {
            repeatTypeName == null && repeatNumber == null -> null
            repeatTypeName != null && repeatNumber != null && repeatNumber >= 1 -> {
                val type = RepetitionType.valueOf(repeatTypeName)
                val daysOfWeek = dayOfWeekSet(COL_REPEAT_DAYS)
                val daysOfMonth = intSet(COL_REPEAT_DAYS_OF_MONTH)
                    .filter { it == Repetition.LAST_DAY_OF_MONTH || it in 1..31 }
                    .toSet()
                val months = monthSet(COL_REPEAT_MONTHS)
                val until = localDateTimeOrDateOrNull(COL_REPEAT_UNTIL)
                val endAction = stringOrNull(COL_REPEAT_END_ACTION)
                    ?.let { runCatching { RepeatEndAction.valueOf(it) }.getOrNull() }
                    ?: RepeatEndAction.ARCHIVE
                val timesOfDay = localTimeSet(COL_REPEAT_TIMES)
                val weekdaysOfMonth = dayOfWeekNameSet(COL_REPEAT_WEEKDAY)
                val weekdayPositions = intSet(COL_REPEAT_WEEKDAY_POSITIONS)
                    .filter { it == Repetition.LAST_WEEKDAY_OF_MONTH || it in 1..4 }
                    .toSet()
                    .ifEmpty { setOf(1) }
                val skips = SkipCodec.decode(stringOrNull(COL_REPEAT_SKIPS))
                val skipMode = stringOrNull(COL_REPEAT_SKIP_MODE)
                    ?.let { runCatching { SkipMode.valueOf(it) }.getOrNull() }
                    ?: SkipMode.OMIT
                Repetition(
                    type = type,
                    number = repeatNumber,
                    daysOfWeek = daysOfWeek,
                    weekStart = dayOfWeekOrNull(COL_REPEAT_WEEK_START) ?: DayOfWeek.MONDAY,
                    daysOfMonth = daysOfMonth,
                    months = months,
                    until = until,
                    endAction = endAction,
                    timesOfDay = timesOfDay,
                    weekdaysOfMonth = weekdaysOfMonth,
                    weekdayPositions = weekdayPositions,
                    skipMode = skipMode,
                    skips = skips,
                )
            }
            else -> error("Invalid repetition columns")
        }
        val alertStyle = runCatching {
            ScheduledAlert.valueOf(
                stringOrNull(COL_ALERT_STYLE) ?: ScheduledAlert.RING_VIBRATE.name,
            )
        }.getOrNull() ?: ScheduledAlert.RING_VIBRATE
        val urgentInterval = intOrNull(COL_URGENT_INTERVAL)
        val urgency = urgentInterval?.let { interval ->
            val urgentSound = stringOrNull(COL_URGENT_SOUND)
                ?.let { name -> runCatching { ScheduledAlert.valueOf(name) }.getOrNull() }
                ?: alertStyle
            Urgency(
                intervalMinutes = interval.coerceIn(
                    Urgency.MIN_INTERVAL_MINUTES,
                    Urgency.MAX_INTERVAL_MINUTES,
                ),
                maxRealerts = (intOrNull(COL_URGENT_MAX_ALERTS)
                    ?: Urgency.DEFAULT_MAX_REALERTS).coerceIn(
                    Urgency.MIN_MAX_REALERTS,
                    Urgency.MAX_MAX_REALERTS,
                ),
                soundMode = urgentSound,
            )
        }
        return Reminder(
            id = stringOrNull(COL_ID) ?: error("Missing id"),
            title = stringOrNull(COL_TITLE) ?: error("Missing title"),
            body = stringOrNull(COL_BODY) ?: "",
            colorArgb = getInt(getColumnIndexOrThrow(COL_COLOR)),
            icon = stringOrNull(COL_ICON) ?: ReminderIcons.DEFAULT,
            dateTime = localDateTimeOrNull(COL_DATE_TIME),
            repetition = repetition,
            alertStyle = alertStyle,
            dismissible = getInt(getColumnIndexOrThrow(COL_DISMISSIBLE)) != 0,
            temporary = getInt(getColumnIndexOrThrow(COL_TEMPORARY)) != 0,
            hidden = getInt(getColumnIndexOrThrow(COL_HIDDEN)) != 0,
            archived = getInt(getColumnIndexOrThrow(COL_ARCHIVED)) != 0,
            archivedAt = localDateTimeOrNull(COL_ARCHIVED_AT),
            snoozedUntil = localDateTimeOrNull(COL_SNOOZED_UNTIL),
            snoozeMinutes = intOrNull(COL_SNOOZE_MINUTES),
            lastFiredAt = localDateTimeOrNull(COL_LAST_FIRED_AT),
            urgency = urgency,
            urgentAlerts = intOrNull(COL_URGENT_ALERTS) ?: 0,
            urgentNextAt = localDateTimeOrNull(COL_URGENT_NEXT_AT),
            urgentMuted = getInt(getColumnIndexOrThrow(COL_URGENT_MUTED)) != 0,
            createdAt = localDateTimeOrNull(COL_CREATED_AT) ?: error("Missing created_at"),
            updatedAt = localDateTimeOrNull(COL_UPDATED_AT) ?: error("Missing updated_at"),
        )
    }

    private fun Cursor.stringOrNull(column: String): String? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getString(index)
    }

    private fun Cursor.intOrNull(column: String): Int? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getInt(index)
    }

    private fun Cursor.dayOfWeekSet(column: String): Set<DayOfWeek> {
        val index = getColumnIndexOrThrow(column)
        if (isNull(index)) return emptySet()
        return getString(index).orEmpty()
            .split(',')
            .mapNotNull { runCatching { DayOfWeek.of(it.trim().toInt()) }.getOrNull() }
            .toSet()
    }

    private fun Cursor.dayOfWeekOrNull(column: String): DayOfWeek? =
        stringOrNull(column)?.let { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }

    private fun Cursor.dayOfWeekNameSet(column: String): Set<DayOfWeek> {
        val value = stringOrNull(column) ?: return emptySet()
        return value.split(',')
            .mapNotNull { runCatching { DayOfWeek.valueOf(it.trim()) }.getOrNull() }
            .toSet()
    }

    private fun Cursor.intSet(column: String): Set<Int> {
        val value = stringOrNull(column) ?: return emptySet()
        return value.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    private fun Cursor.monthSet(column: String): Set<Month> {
        val value = stringOrNull(column) ?: return emptySet()
        return value.split(',')
            .mapNotNull { runCatching { Month.valueOf(it.trim()) }.getOrNull() }
            .toSet()
    }

    private fun Cursor.localTimeSet(column: String): Set<LocalTime> {
        val value = stringOrNull(column) ?: return emptySet()
        return value.split(',')
            .mapNotNull { runCatching { LocalTime.parse(it.trim()) }.getOrNull() }
            .toSet()
    }

    private fun Cursor.localDateTimeOrDateOrNull(column: String): LocalDateTime? =
        stringOrNull(column)?.let { value ->
            runCatching { LocalDateTime.parse(value) }.getOrNull()
                ?: runCatching { LocalDate.parse(value).atTime(LocalTime.MAX) }.getOrNull()
        }

    private fun Cursor.localDateTimeOrNull(column: String): LocalDateTime? {
        val index = getColumnIndexOrThrow(column)
        if (isNull(index)) return null
        return LocalDateTime.parse(getString(index))
    }

    private fun Reminder.toValues(): ContentValues = ContentValues().apply {
        put(COL_ID, id)
        put(COL_TITLE, title)
        put(COL_BODY, body)
        put(COL_COLOR, colorArgb)
        put(COL_ICON, icon)
        put(COL_DATE_TIME, dateTime?.toString())
        put(COL_REPEAT_TYPE, repetition?.type?.name)
        put(COL_REPEAT_NUMBER, repetition?.number)
        put(COL_REPEAT_WEEK_START, repetition?.weekStart?.name)
        put(
            COL_REPEAT_DAYS,
            repetition?.takeIf { it.type == RepetitionType.WEEKLY }
                ?.daysOfWeek?.takeIf { it.isNotEmpty() }
                ?.sortedBy { it.value }
                ?.joinToString(",") { it.value.toString() },
        )
        put(
            COL_REPEAT_DAYS_OF_MONTH,
            repetition?.takeIf {
                it.type == RepetitionType.MONTHLY || it.type == RepetitionType.YEARLY
            }?.daysOfMonth?.takeIf { it.isNotEmpty() }
                ?.sortedWith(
                    compareBy({ if (it == Repetition.LAST_DAY_OF_MONTH) 1 else 0 }, { it }),
                )
                ?.joinToString(","),
        )
        put(
            COL_REPEAT_MONTHS,
            repetition?.takeIf { it.type == RepetitionType.YEARLY }
                ?.months?.takeIf { it.isNotEmpty() }
                ?.sortedBy { it.value }
                ?.joinToString(",") { it.name },
        )
        put(COL_REPEAT_UNTIL, repetition?.until?.toString())
        put(COL_REPEAT_END_ACTION, repetition?.endAction?.name ?: RepeatEndAction.ARCHIVE.name)
        put(
            COL_REPEAT_TIMES,
            repetition?.timesOfDay?.takeIf { it.isNotEmpty() }
                ?.sorted()
                ?.joinToString(",") { it.format(REPEAT_TIME_FORMAT) },
        )
        put(
            COL_REPEAT_WEEKDAY,
            repetition?.takeIf {
                it.type == RepetitionType.MONTHLY || it.type == RepetitionType.YEARLY
            }?.weekdaysOfMonth?.takeIf { it.isNotEmpty() }
                ?.sortedBy { it.value }
                ?.joinToString(",") { it.name },
        )
        put(
            COL_REPEAT_WEEKDAY_POSITIONS,
            repetition?.takeIf {
                (it.type == RepetitionType.MONTHLY || it.type == RepetitionType.YEARLY) &&
                    it.weekdaysOfMonth.isNotEmpty()
            }?.weekdayPositions?.sortedWith(
                compareBy({ if (it == Repetition.LAST_WEEKDAY_OF_MONTH) 1 else 0 }, { it }),
            )?.joinToString(","),
        )
        put(
            COL_REPEAT_SKIPS,
            repetition?.skips?.takeIf { it.isNotEmpty() }?.let(SkipCodec::encode),
        )
        put(
            COL_REPEAT_SKIP_MODE,
            repetition?.skipMode?.name ?: SkipMode.OMIT.name,
        )
        put(COL_ALERT_STYLE, alertStyle.name)
        put(COL_DISMISSIBLE, if (dismissible) 1 else 0)
        put(COL_TEMPORARY, if (temporary) 1 else 0)
        put(COL_HIDDEN, if (hidden) 1 else 0)
        put(COL_ARCHIVED, if (archived) 1 else 0)
        put(COL_ARCHIVED_AT, archivedAt?.toString())
        put(COL_SNOOZED_UNTIL, snoozedUntil?.toString())
        put(COL_SNOOZE_MINUTES, snoozeMinutes)
        put(COL_LAST_FIRED_AT, lastFiredAt?.toString())
        put(COL_URGENT_INTERVAL, urgency?.intervalMinutes)
        put(COL_URGENT_MAX_ALERTS, urgency?.maxRealerts ?: Urgency.DEFAULT_MAX_REALERTS)
        put(COL_URGENT_SOUND, urgency?.soundMode?.name)
        put(COL_URGENT_ALERTS, urgentAlerts)
        put(COL_URGENT_NEXT_AT, urgentNextAt?.toString())
        put(COL_URGENT_MUTED, if (urgentMuted) 1 else 0)
        put(COL_CREATED_AT, createdAt.toString())
        put(COL_UPDATED_AT, updatedAt.toString())
    }

    private companion object {
        const val TAG = "ReminderDatabase"
        const val DATABASE_NAME = "notifsy.db"
        const val DATABASE_VERSION = 14
        val REPEAT_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        const val TABLE = "reminders"
        const val COL_ID = "id"
        const val COL_TITLE = "title"
        const val COL_BODY = "body"
        const val COL_COLOR = "color"
        const val COL_ICON = "icon"
        const val COL_DATE_TIME = "date_time"
        const val COL_REPEAT_TYPE = "repeat_type"
        const val COL_REPEAT_NUMBER = "repeat_number"
        const val COL_REPEAT_DAYS = "repeat_days"
        const val COL_REPEAT_WEEK_START = "repeat_week_start"
        const val COL_REPEAT_DAYS_OF_MONTH = "repeat_days_of_month"
        const val COL_REPEAT_MONTHS = "repeat_months"
        const val COL_REPEAT_UNTIL = "repeat_until"
        const val COL_REPEAT_END_ACTION = "repeat_end_action"
        const val COL_REPEAT_TIMES = "repeat_times"
        const val COL_REPEAT_WEEKDAY = "repeat_weekday"
        const val COL_REPEAT_WEEKDAY_POSITIONS = "repeat_weekday_positions"
        const val COL_REPEAT_SKIPS = "repeat_skips"
        const val COL_REPEAT_SKIP_MODE = "repeat_skip_mode"
        const val COL_ALERT_STYLE = "alert_style"
        const val COL_DISMISSIBLE = "dismissible"
        const val COL_TEMPORARY = "temporary"
        const val COL_HIDDEN = "hidden"
        const val COL_ARCHIVED = "archived"
        const val COL_ARCHIVED_AT = "archived_at"
        const val COL_SNOOZED_UNTIL = "snoozed_until"
        const val COL_SNOOZE_MINUTES = "snooze_minutes"
        const val COL_LAST_FIRED_AT = "last_fired_at"
        const val COL_URGENT_INTERVAL = "urgent_interval"
        const val COL_URGENT_MAX_ALERTS = "urgent_max_alerts"
        const val COL_URGENT_SOUND = "urgent_sound"
        const val COL_URGENT_ALERTS = "urgent_alerts"
        const val COL_URGENT_NEXT_AT = "urgent_next_at"
        const val COL_URGENT_MUTED = "urgent_muted"
        const val COL_CREATED_AT = "created_at"
        const val COL_UPDATED_AT = "updated_at"
    }
}

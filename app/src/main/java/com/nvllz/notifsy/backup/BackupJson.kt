package com.nvllz.notifsy.backup

import android.content.Context
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.RealertPreset
import com.nvllz.notifsy.data.Reminder
import com.nvllz.notifsy.data.ReminderDatabase
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.data.RepeatEndAction
import com.nvllz.notifsy.data.Repetition
import com.nvllz.notifsy.data.RepetitionType
import com.nvllz.notifsy.data.ScheduledAlert
import com.nvllz.notifsy.data.SkipCodec
import com.nvllz.notifsy.data.SkipMode
import com.nvllz.notifsy.data.Urgency
import com.nvllz.notifsy.ui.theme.ReminderPalette
import com.nvllz.notifsy.util.AppPreferences
import com.nvllz.notifsy.util.QuickBodyMode
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month

data class ImportedBackup(
    val reminders: List<Reminder>,
    val settings: JSONObject?,
)

private const val MAX_SNOOZE_MINUTES = 1440

object BackupJson {

    const val KEY_REMINDERS = "reminders"
    const val KEY_SETTINGS = "settings"

    fun export(context: Context): JSONObject {
        val reminders = ReminderDatabase(context).use { it.readAll() }
        val defaults = AppPreferences.newReminderDefaults()

        val settings = JSONObject()
            .put("theme", AppPreferences.theme)
            .put("date_format", AppPreferences.dateFormat)
            .put("first_day_of_week", AppPreferences.firstDayOfWeek)
            .put("snooze_minutes", AppPreferences.snoozeMinutes ?: 0)
            .put("default_alert_style", defaults.alertStyle.name)
            .put("default_dismissible", defaults.dismissible)
            .put("default_temporary", defaults.temporary)
            .put("default_random_color", defaults.randomColor)
            .put("default_color", defaults.color)
            .put("default_icon", defaults.icon)
            .put("default_lowercase", defaults.lowercase)
            .put("realert_interval_minutes", defaults.realertPreset.intervalMinutes)
            .put("realert_max_realerts", defaults.realertPreset.maxRealerts)
            .put(
                "realert_sound_mode",
                defaults.realertPreset.soundMode?.name ?: JSONObject.NULL,
            )
            .put("backup_include_reminders", AppPreferences.backupIncludeReminders)
            .put("screen_privacy", AppPreferences.screenPrivacy)
            .put("quick_body_mode", AppPreferences.quickBodyMode.name)
            .put("quick_show_color_icon", AppPreferences.quickShowColorIcon)
            .put("quick_show_realert", AppPreferences.quickShowRealert)
            .put("quick_show_snooze", AppPreferences.quickShowSnooze)
            .put("quick_allow_locked_screen", AppPreferences.quickAllowLockedScreen)
            .put("quick_show_schedule", AppPreferences.quickShowSchedule)

        val reminderArray = JSONArray()
        reminders.forEach { reminderArray.put(it.toJson()) }

        return JSONObject()
            .put(KEY_REMINDERS, reminderArray)
            .put(KEY_SETTINGS, settings)
    }

    fun parse(json: String): ImportedBackup {
        val root = JSONObject(json)
        val reminderArray = root.getJSONArray(KEY_REMINDERS)
        val ids = HashSet<String>()
        val reminders = ArrayList<Reminder>(reminderArray.length())
        for (index in 0 until reminderArray.length()) {
            val reminder = reminderArray.getJSONObject(index).toReminder()
            require(reminder.id.isNotBlank() && ids.add(reminder.id)) {
                "Invalid or duplicate reminder id in backup"
            }
            reminders.add(reminder)
        }
        return ImportedBackup(reminders, root.optJSONObject(KEY_SETTINGS))
    }

    suspend fun restoreSettings(context: Context, settings: JSONObject) {
        val themes = setOf("system", "light", "dark")
        val firstDays = setOf("sunday", "monday", "saturday")
        val dateFormats = context.resources.getStringArray(R.array.date_format_values).toSet()

        AppPreferences.restore(
            AppPreferences.ImportedSettings(
                theme = settings.optString("theme").takeIf { it in themes },
                dateFormat = settings.optString("date_format").takeIf { it in dateFormats },
                firstDayOfWeek = settings.optString("first_day_of_week").takeIf { it in firstDays },
                snoozeMinutes = if (settings.has("snooze_minutes")) {
                    settings.optInt("snooze_minutes", 0).takeIf { it in 1..MAX_SNOOZE_MINUTES }
                } else {
                    null
                },
                snoozeAskEachTime = if (settings.has("snooze_minutes")) {
                    settings.optInt("snooze_minutes", 0) == 0
                } else {
                    null
                },
                defaultAlertStyle = runCatching {
                    ScheduledAlert.valueOf(settings.optString("default_alert_style"))
                }.getOrNull(),
                defaultDismissible = if (settings.has("default_dismissible")) {
                    settings.optBoolean("default_dismissible")
                } else {
                    null
                },
                defaultTemporary = if (settings.has("default_temporary")) {
                    settings.optBoolean("default_temporary")
                } else {
                    null
                },
                defaultRandomColor = if (settings.has("default_random_color")) {
                    settings.optBoolean("default_random_color")
                } else {
                    null
                },
                defaultColor = if (settings.has("default_color")) {
                    settings.optInt("default_color").takeIf { it in ReminderPalette }
                } else {
                    null
                },
                defaultIcon = if (settings.has("default_icon")) {
                    settings.optString("default_icon")
                        .takeIf { key -> ReminderIcons.options.any { it.key == key } }
                } else {
                    null
                },
                defaultLowercase = if (settings.has("default_lowercase")) {
                    settings.optBoolean("default_lowercase")
                } else {
                    null
                },
                realertPreset = if (
                    settings.has("realert_interval_minutes") ||
                    settings.has("realert_max_realerts") ||
                    settings.has("realert_sound_mode")
                ) {
                    val interval = settings.optInt("realert_interval_minutes")
                        .takeIf { it in Urgency.MIN_INTERVAL_MINUTES..Urgency.MAX_INTERVAL_MINUTES }
                        ?: Urgency.DEFAULT_INTERVAL_MINUTES
                    val maxRealerts = settings.optInt("realert_max_realerts")
                        .takeIf { it in Urgency.MIN_MAX_REALERTS..Urgency.MAX_MAX_REALERTS }
                        ?: Urgency.DEFAULT_MAX_REALERTS
                    val sound = if (settings.has("realert_sound_mode") && !settings.isNull("realert_sound_mode")) {
                        runCatching {
                            ScheduledAlert.valueOf(settings.getString("realert_sound_mode"))
                        }.getOrNull()
                    } else {
                        null
                    }
                    RealertPreset(interval, maxRealerts, sound)
                } else {
                    null
                },
                backupIncludeReminders = if (settings.has("backup_include_reminders")) {
                    settings.optBoolean("backup_include_reminders")
                } else {
                    null
                },
                screenPrivacy = if (settings.has("screen_privacy")) {
                    settings.optBoolean("screen_privacy")
                } else {
                    null
                },
                quickBodyMode = runCatching {
                    QuickBodyMode.valueOf(settings.optString("quick_body_mode"))
                }.getOrNull(),
                quickShowColorIcon = if (settings.has("quick_show_color_icon")) {
                    settings.optBoolean("quick_show_color_icon")
                } else {
                    null
                },
                quickShowRealert = if (settings.has("quick_show_realert")) {
                    settings.optBoolean("quick_show_realert")
                } else {
                    null
                },
                quickShowSnooze = if (settings.has("quick_show_snooze")) {
                    settings.optBoolean("quick_show_snooze")
                } else {
                    null
                },
                quickAllowLockedScreen = if (settings.has("quick_allow_locked_screen")) {
                    settings.optBoolean("quick_allow_locked_screen")
                } else {
                    null
                },
                quickShowSchedule = if (settings.has("quick_show_schedule")) {
                    settings.optBoolean("quick_show_schedule")
                } else {
                    null
                },
            ),
        )
    }
}

private fun Reminder.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("title", title)
    put("body", body)
    put("color_argb", colorArgb)
    put("icon", icon)
    putNullable("date_time", dateTime)
    put("repetition", repetition?.toJson() ?: JSONObject.NULL)
    put("alert_style", alertStyle.name)
    put("urgency", urgency?.toJson() ?: JSONObject.NULL)
    put("dismissible", dismissible)
    put("temporary", temporary)
    put("hidden", hidden)
    put("archived", archived)
    putNullable("archived_at", archivedAt)
    putNullable("snoozed_until", snoozedUntil)
    put("snooze_minutes", snoozeMinutes ?: JSONObject.NULL)
    putNullable("last_fired_at", lastFiredAt)
    put("created_at", createdAt.toString())
    put("updated_at", updatedAt.toString())
}

private fun Urgency.toJson(): JSONObject = JSONObject().apply {
    put("interval_minutes", intervalMinutes)
    put("max_realerts", maxRealerts)
    put("sound_mode", soundMode.name)
}

private fun Repetition.toJson(): JSONObject = JSONObject().apply {
    put("type", type.name)
    put("number", number)
    put("days_of_week", JSONArray(daysOfWeek.sortedBy { it.value }.map { it.name }))
    put("week_start", weekStart.name)
    put("days_of_month", JSONArray(daysOfMonth.sorted()))
    put("months", JSONArray(months.sortedBy { it.value }.map { it.name }))
    put("until", until?.toString() ?: JSONObject.NULL)
    put("end_action", endAction.name)
    put("times_of_day", JSONArray(timesOfDay.sorted().map { it.toString() }))
    put("weekdays_of_month", JSONArray(weekdaysOfMonth.sortedBy { it.value }.map { it.name }))
    put(
        "weekday_positions",
        JSONArray(
            weekdayPositions.sortedWith(
                compareBy({ if (it == Repetition.LAST_WEEKDAY_OF_MONTH) 1 else 0 }, { it }),
            ),
        ),
    )
    put("skip_mode", skipMode.name)
    put("skips", JSONArray(SkipCodec.normalize(skips).map { SkipCodec.encode(listOf(it)) }))
}

private fun JSONObject.putNullable(key: String, value: LocalDateTime?) {
    put(key, value?.toString() ?: JSONObject.NULL)
}

private fun JSONObject.toReminder(): Reminder {
    val repetition = optJSONObject("repetition")?.toRepetition()
    val alertStyle = runCatching { ScheduledAlert.valueOf(getString("alert_style")) }
        .getOrNull() ?: ScheduledAlert.RING_VIBRATE
    val urgency = optJSONObject("urgency")?.toUrgency(alertStyle)
    return Reminder(
        id = getString("id"),
        title = getString("title"),
        body = optString("body", ""),
        colorArgb = getInt("color_argb"),
        icon = optString("icon", ReminderIcons.DEFAULT),
        dateTime = dateTimeOrNull("date_time"),
        repetition = repetition,
        alertStyle = alertStyle,
        dismissible = optBoolean("dismissible", false),
        temporary = repetition == null && optBoolean("temporary", false),
        hidden = optBoolean("hidden", false),
        archived = optBoolean("archived", false),
        archivedAt = dateTimeOrNull("archived_at"),
        snoozedUntil = dateTimeOrNull("snoozed_until"),
        snoozeMinutes = if (has("snooze_minutes") && !isNull("snooze_minutes")) {
            getInt("snooze_minutes").takeIf { it in 1..MAX_SNOOZE_MINUTES }
        } else {
            null
        },
        lastFiredAt = dateTimeOrNull("last_fired_at"),
        urgency = urgency,
        urgentAlerts = 0,
        urgentNextAt = null,
        urgentMuted = false,
        createdAt = LocalDateTime.parse(getString("created_at")),
        updatedAt = LocalDateTime.parse(getString("updated_at")),
    )
}

private fun JSONObject.toUrgency(alertStyle: ScheduledAlert): Urgency {
    val interval = optInt("interval_minutes", Urgency.DEFAULT_INTERVAL_MINUTES)
        .coerceIn(Urgency.MIN_INTERVAL_MINUTES, Urgency.MAX_INTERVAL_MINUTES)
    val maxRealerts = when {
        has("max_realerts") && !isNull("max_realerts") ->
            optInt("max_realerts").coerceIn(
                Urgency.MIN_MAX_REALERTS,
                Urgency.MAX_MAX_REALERTS,
            )
        has("max_alerts") && !isNull("max_alerts") ->
            (optInt("max_alerts") - 1).coerceIn(
                Urgency.MIN_MAX_REALERTS,
                Urgency.MAX_MAX_REALERTS,
            )
        else -> Urgency.DEFAULT_MAX_REALERTS
    }
    val sound = optString("sound_mode")
        .let { name -> runCatching { ScheduledAlert.valueOf(name) }.getOrNull() }
        ?: alertStyle
    return Urgency(
        intervalMinutes = interval,
        maxRealerts = maxRealerts,
        soundMode = sound,
    )
}

private fun JSONObject.toRepetition(): Repetition {
    val daysOfWeek = names("days_of_week").map { DayOfWeek.valueOf(it) }.toSet()
    val months = names("months").map { Month.valueOf(it) }.toSet()
    val weekdaysOfMonth = names("weekdays_of_month").map { DayOfWeek.valueOf(it) }.toSet()
    val weekdayPositions = if (has("weekday_positions")) {
        optJSONArray("weekday_positions").ints()
            .filter { it == Repetition.LAST_WEEKDAY_OF_MONTH || it in 1..4 }
            .toSet()
    } else {
        setOf(optInt("weekday_position", 1).coerceIn(0, 4))
    }
    val timesOfDay = strings("times_of_day").map { LocalTime.parse(it) }.toSet()
    val skipMode = runCatching { SkipMode.valueOf(optString("skip_mode", SkipMode.OMIT.name)) }
        .getOrNull()
        ?: SkipMode.OMIT
    val skips = SkipCodec.normalize(strings("skips").flatMap { SkipCodec.decode(it) })
    return Repetition(
        type = RepetitionType.valueOf(getString("type")),
        number = getInt("number").coerceIn(1, 9999),
        daysOfWeek = daysOfWeek,
        weekStart = DayOfWeek.valueOf(optString("week_start", DayOfWeek.MONDAY.name)),
        daysOfMonth = optJSONArray("days_of_month").ints().filter { it in 0..31 }.toSet(),
        months = months,
        until = dateTimeOrNull("until"),
        endAction = RepeatEndAction.valueOf(
            optString("end_action", RepeatEndAction.ARCHIVE.name),
        ),
        timesOfDay = timesOfDay,
        weekdaysOfMonth = weekdaysOfMonth,
        weekdayPositions = weekdayPositions.ifEmpty { setOf(1) },
        skipMode = skipMode,
        skips = skips,
    )
}

private fun JSONObject.dateTimeOrNull(key: String): LocalDateTime? {
    if (!has(key) || isNull(key)) return null
    return LocalDateTime.parse(getString(key))
}

private fun JSONObject.names(key: String): List<String> = strings(key)

private fun JSONObject.strings(key: String): List<String> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).map { array.getString(it) }
}

private fun JSONArray?.ints(): List<Int> {
    if (this == null) return emptyList()
    return (0 until length()).map { getInt(it) }
}

package com.nvllz.notifsy.backup

import android.content.Context

class BackupPreferences(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    var frequencyDays: Int
        get() = preferences.getInt(KEY_FREQUENCY, 0)
        set(value) = preferences.edit().putInt(KEY_FREQUENCY, value).apply()

    var retention: Int
        get() = preferences.getInt(KEY_RETENTION, 5)
        set(value) = preferences.edit().putInt(KEY_RETENTION, value).apply()

    var locationUri: String?
        get() = preferences.getString(KEY_LOCATION, null)
        set(value) = preferences.edit().putString(KEY_LOCATION, value).apply()

    var lastBackupTime: Long
        get() = preferences.getLong(KEY_LAST_BACKUP, 0L)
        set(value) = preferences.edit().putLong(KEY_LAST_BACKUP, value).apply()

    var hasSuccessfulBackup: Boolean
        get() = preferences.getBoolean(
            KEY_HAS_SUCCESSFUL_BACKUP,
            preferences.getLong(KEY_LAST_BACKUP, 0L) > 0L,
        )
        set(value) = preferences.edit().putBoolean(KEY_HAS_SUCCESSFUL_BACKUP, value).apply()

    var pending: Boolean
        get() = preferences.getBoolean(KEY_PENDING, false)
        set(value) = preferences.edit().putBoolean(KEY_PENDING, value).apply()

    var encrypted: Boolean
        get() = preferences.getBoolean(KEY_ENCRYPTED, false)
        set(value) = preferences.edit().putBoolean(KEY_ENCRYPTED, value).apply()

    var permissionLost: Boolean
        get() = preferences.getBoolean(KEY_PERMISSION_LOST, false)
        set(value) = preferences.edit().putBoolean(KEY_PERMISSION_LOST, value).apply()

    var warningDismissed: Boolean
        get() = preferences.getBoolean(KEY_WARNING_DISMISSED, false)
        set(value) = preferences.edit().putBoolean(KEY_WARNING_DISMISSED, value).apply()

    private companion object {
        const val PREFERENCES_NAME = "backup_preferences"
        const val KEY_FREQUENCY = "backup_frequency"
        const val KEY_RETENTION = "backup_retention_count"
        const val KEY_LOCATION = "backup_location_uri"
        const val KEY_LAST_BACKUP = "last_backup_time"
        const val KEY_HAS_SUCCESSFUL_BACKUP = "backup_has_successful_backup"
        const val KEY_PENDING = "backup_pending"
        const val KEY_ENCRYPTED = "backup_encrypted"
        const val KEY_PERMISSION_LOST = "backup_permission_lost"
        const val KEY_WARNING_DISMISSED = "backup_warning_dismissed"
    }
}

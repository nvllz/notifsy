package com.nvllz.notifsy.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.os.ParcelFileDescriptor
import com.nvllz.notifsy.data.ReminderDatabase
import com.nvllz.notifsy.util.AppPreferences

private const val DATABASE_NAME = "notifsy.db"

class NotifsyBackupAgent : BackupAgent() {

    override fun onFullBackup(data: FullBackupDataOutput) {
        AppPreferences.init(this)
        if (!AppPreferences.backupIncludeReminders) return
        val databaseFile = getDatabasePath(DATABASE_NAME)
        if (!databaseFile.exists()) return
        ReminderDatabase(this).use { database ->
            database.writableDatabase
                .rawQuery("PRAGMA wal_checkpoint(FULL)", null)
                .use { it.moveToFirst() }
        }
        fullBackupFile(databaseFile, data)
    }

    override fun onBackup(
        oldState: ParcelFileDescriptor?,
        data: BackupDataOutput?,
        newState: ParcelFileDescriptor?,
    ) = Unit

    override fun onRestore(
        data: BackupDataInput?,
        appVersionCode: Int,
        newState: ParcelFileDescriptor?,
    ) = Unit
}

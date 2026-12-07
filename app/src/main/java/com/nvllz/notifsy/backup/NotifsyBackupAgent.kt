package com.nvllz.notifsy.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.os.ParcelFileDescriptor
import android.util.Log
import com.nvllz.notifsy.data.ReminderDatabase
import com.nvllz.notifsy.util.AppPreferences

private const val DATABASE_NAME = "notifsy.db"
private const val TAG = "NotifsyBackupAgent"

class NotifsyBackupAgent : BackupAgent() {

    override fun onFullBackup(data: FullBackupDataOutput) {
        AppPreferences.init(this)
        if (!AppPreferences.backupIncludeReminders) return
        val databaseFile = getDatabasePath(DATABASE_NAME)
        if (!databaseFile.exists()) return
        ReminderDatabase(this).use { database ->
            val checkpointed = database.writableDatabase
                .rawQuery("PRAGMA wal_checkpoint(FULL)", null)
                .use { cursor -> cursor.moveToFirst() && cursor.getInt(0) == 0 }
            if (!checkpointed) Log.w(TAG, "WAL checkpoint before backup did not complete")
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

package com.nvllz.notifsy.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object BackupManager {

    private const val TAG = "BackupManager"
    private const val MIME_TYPE = "application/json"
    private const val FILE_PREFIX = "notifsy_"
    private const val FILE_SUFFIX = ".json"

    private val running = AtomicBoolean(false)
    private val warning = MutableStateFlow(false)
    val backupWarningVisible: StateFlow<Boolean> = warning.asStateFlow()

    fun refreshBackupWarning(context: Context) {
        val preferences = BackupPreferences(context)
        warning.value = preferences.permissionLost && !preferences.warningDismissed
    }

    fun dismissBackupWarning(context: Context) {
        BackupPreferences(context).warningDismissed = true
        warning.value = false
    }

    fun generateFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        return "$FILE_PREFIX$stamp$FILE_SUFFIX"
    }

    suspend fun exportToUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildPayload(context)
            val output = context.contentResolver.openOutputStream(uri)
                ?: error("Cannot open output stream")
            output.use {
                it.write(payload)
                it.flush()
            }
        }.isSuccess
    }

    suspend fun runAutomaticBackupIfDue(context: Context) = withContext(Dispatchers.IO) {
        val preferences = BackupPreferences(context)
        val frequencyDays = preferences.frequencyDays
        val location = preferences.locationUri
        if (frequencyDays <= 0 || location.isNullOrEmpty()) return@withContext
        if (!running.compareAndSet(false, true)) return@withContext
        try {
            preferences.pending = false
            val frequencyMillis = TimeUnit.DAYS.toMillis(frequencyDays.toLong())
            if (System.currentTimeMillis() < preferences.lastBackupTime + frequencyMillis) {
                return@withContext
            }

            val success = runCatching {
                performAutomaticBackup(context, preferences, Uri.parse(location))
            }.onFailure {
                Log.e(TAG, "Automatic backup failed", it)
            }.getOrDefault(false)

            if (success) {
                preferences.lastBackupTime = System.currentTimeMillis()
                preferences.hasSuccessfulBackup = true
                runCatching { cleanupOldBackups(context, Uri.parse(location), preferences.retention) }
                    .onFailure { Log.e(TAG, "Backup cleanup failed", it) }
            }
        } finally {
            running.set(false)
        }
    }

    suspend fun cleanupNow(context: Context) = withContext(Dispatchers.IO) {
        val preferences = BackupPreferences(context)
        val location = preferences.locationUri ?: return@withContext
        runCatching { cleanupOldBackups(context, Uri.parse(location), preferences.retention) }
            .onFailure { Log.e(TAG, "Backup cleanup failed", it) }
    }

    suspend fun readBackupBytes(context: Context, uri: Uri): ByteArray =
        withContext(Dispatchers.IO) {
            val input = context.contentResolver.openInputStream(uri)
                ?: error("Cannot open input stream")
            input.use { stream ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = stream.read(chunk)
                    if (read == -1) break
                    total += read
                    if (total > BackupCrypto.MAX_IMPORT_BYTES) {
                        throw BackupFileTooLargeException()
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
        }

    private fun performAutomaticBackup(
        context: Context,
        preferences: BackupPreferences,
        treeUri: Uri,
    ): Boolean {
        if (!hasWritePermission(context, treeUri)) {
            preferences.locationUri = null
            preferences.frequencyDays = 0
            preferences.lastBackupTime = 0L
            preferences.hasSuccessfulBackup = false
            preferences.permissionLost = true
            warning.value = !preferences.warningDismissed
            return false
        }
        val directory = DocumentFile.fromTreeUri(context, treeUri) ?: return false
        if (!directory.exists() || !directory.canWrite()) return false

        val payload = buildPayload(context)
        val file = directory.createFile(MIME_TYPE, generateFileName()) ?: return false
        try {
            val output = context.contentResolver.openOutputStream(file.uri)
                ?: error("Cannot open output stream")
            output.use {
                it.write(payload)
                it.flush()
            }
        } catch (failure: Exception) {
            runCatching { file.delete() }
            throw failure
        }
        return true
    }

    private fun buildPayload(context: Context): ByteArray {
        val json: JSONObject = BackupJson.export(context)
        val bytes = json.toString().toByteArray(Charsets.UTF_8)
        return BackupCrypto.encryptBackup(context, bytes)
    }

    private fun cleanupOldBackups(context: Context, treeUri: Uri, retention: Int) {
        if (retention <= 0) return
        val directory = DocumentFile.fromTreeUri(context, treeUri) ?: return
        val backups = directory.listFiles()
            .filter { file ->
                file.isFile && file.name?.let {
                    it.startsWith(FILE_PREFIX) && it.endsWith(FILE_SUFFIX)
                } == true
            }
            .sortedByDescending { it.name }
        if (backups.size <= retention) return
        backups.drop(retention).forEach { file ->
            runCatching { file.delete() }
                .onFailure { Log.e(TAG, "Failed to delete ${file.name}", it) }
        }
    }

    private fun hasWritePermission(context: Context, uri: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission
        }

    fun persistLocation(context: Context, uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        val preferences = BackupPreferences(context)
        preferences.locationUri = uri.toString()
        preferences.permissionLost = false
        preferences.warningDismissed = false
        warning.value = false
    }

    fun hasLocationAccess(context: Context): Boolean {
        val stored = BackupPreferences(context).locationUri ?: return true
        return hasWritePermission(context, Uri.parse(stored))
    }

    fun clearLocation(context: Context) {
        val preferences = BackupPreferences(context)
        preferences.locationUri = null
        preferences.frequencyDays = 0
        preferences.lastBackupTime = 0L
        preferences.hasSuccessfulBackup = false
        preferences.permissionLost = false
        preferences.warningDismissed = false
        warning.value = false
    }

    fun displayLocation(uriString: String?): String? {
        if (uriString.isNullOrEmpty()) return null
        return try {
            val treeId = DocumentsContract.getTreeDocumentId(Uri.parse(uriString))
            if (treeId.contains(":")) treeId.substring(treeId.indexOf(':') + 1) else treeId
        } catch (_: Exception) {
            Uri.parse(uriString).lastPathSegment ?: ""
        }
    }

    class BackupFileTooLargeException : Exception("Backup file exceeds the maximum supported size")
}

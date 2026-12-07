package com.nvllz.notifsy.ui.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.App
import com.nvllz.notifsy.R
import com.nvllz.notifsy.backup.BackupCrypto
import com.nvllz.notifsy.backup.BackupJson
import com.nvllz.notifsy.backup.BackupManager
import com.nvllz.notifsy.backup.BackupPreferences
import com.nvllz.notifsy.data.ReminderRepository
import com.nvllz.notifsy.ui.components.ChoiceDialog
import com.nvllz.notifsy.ui.components.FormTextField
import com.nvllz.notifsy.ui.components.LocalToast
import com.nvllz.notifsy.ui.components.NotifsyDialog
import com.nvllz.notifsy.ui.components.PillSelector
import com.nvllz.notifsy.ui.components.ScreenHeader
import com.nvllz.notifsy.ui.components.SectionLabel
import com.nvllz.notifsy.ui.components.SettingDivider
import com.nvllz.notifsy.ui.components.SettingGroup
import com.nvllz.notifsy.ui.components.SettingRow
import com.nvllz.notifsy.ui.components.SwitchSetting
import com.nvllz.notifsy.ui.components.ToastKind
import com.nvllz.notifsy.util.AppPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.crypto.AEADBadTagException

private const val MIN_BACKUP_PASSWORD_LENGTH = 8

@Composable
fun BackupSettingsScreen(repository: ReminderRepository, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appScope = (context.applicationContext as App).appScope
    val toast = LocalToast.current
    val preferences = remember { BackupPreferences(context) }
    val notSet = stringResource(R.string.backup_location_not_set)

    var frequency by remember { mutableStateOf(preferences.frequencyDays) }
    var lastBackupTime by remember { mutableStateOf(preferences.lastBackupTime) }
    var hasSuccessfulBackup by remember { mutableStateOf(preferences.hasSuccessfulBackup) }
    var retention by remember { mutableStateOf(preferences.retention) }
    var locationUri by remember { mutableStateOf(preferences.locationUri) }
    var encrypted by remember { mutableStateOf(preferences.encrypted) }
    val locationSummary = BackupManager.displayLocation(locationUri) ?: notSet

    val includeReminders by remember { AppPreferences.backupIncludeRemindersFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.backupIncludeReminders })

    var showImportWarning by remember { mutableStateOf(false) }
    var showFrequency by remember { mutableStateOf(false) }
    var showSetPassword by remember { mutableStateOf(false) }
    var showDisableEncryption by remember { mutableStateOf(false) }
    var showImportPassword by remember { mutableStateOf(false) }
    var pendingFrequencyDialog by remember { mutableStateOf(false) }
    var pendingEncryptedImport by remember { mutableStateOf<ByteArray?>(null) }

    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var passwordWorking by remember { mutableStateOf(false) }
    var importPassword by remember { mutableStateOf("") }
    var importPasswordError by remember { mutableStateOf<String?>(null) }
    var importPasswordWorking by remember { mutableStateOf(false) }

    val frequencyOptions = remember(context) {
        val entries = context.resources.getStringArray(R.array.backup_frequency_entries)
        val values = context.resources.getStringArray(R.array.backup_frequency_values)
        entries.zip(values) { label, value -> value.toInt() to label }
    }
    val retentionOptions = remember(context) {
        val all = context.getString(R.string.backup_retention_all)
        listOf(0 to all) + (1..5).map { it to it.toString() }
    }

    fun resetPasswordFields() {
        password = ""
        confirmPassword = ""
        passwordError = null
        passwordWorking = false
    }

    fun applyImport(json: String) {
        appScope.launch {
            val imported = try {
                val backup = withContext(Dispatchers.IO) { BackupJson.parse(json) }
                repository.importAll(backup.reminders)
                backup
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                toast.show(context.getString(R.string.cannot_open_file), ToastKind.ERROR)
                return@launch
            }
            val settingsRestored = imported.settings?.let { settings ->
                runCatching { BackupJson.restoreSettings(context, settings) }.isSuccess
            } ?: true
            toast.show(
                context.getString(
                    if (settingsRestored) {
                        R.string.backup_import_successful
                    } else {
                        R.string.backup_import_settings_failed
                    },
                ),
                if (settingsRestored) ToastKind.SUCCESS else ToastKind.ERROR,
            )
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            runCatching { BackupManager.persistLocation(context, uri) }
                .onSuccess {
                    locationUri = uri.toString()
                }
                .onFailure {
                    toast.show(context.getString(R.string.backup_location_failed), ToastKind.ERROR)
                }
        }
        if (pendingFrequencyDialog) {
            pendingFrequencyDialog = false
            if (locationUri.isNullOrEmpty()) {
                toast.show(context.getString(R.string.select_backup_location_first), ToastKind.INFO)
            } else {
                showFrequency = true
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            appScope.launch {
                val success = BackupManager.exportToUri(context, uri)
                toast.show(
                    context.getString(
                        if (success) R.string.backup_export_successful else R.string.cannot_open_file,
                    ),
                    if (success) ToastKind.SUCCESS else ToastKind.ERROR,
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            appScope.launch {
                val bytes = runCatching { BackupManager.readBackupBytes(context, uri) }.getOrNull()
                if (bytes == null) {
                    toast.show(context.getString(R.string.cannot_open_file), ToastKind.ERROR)
                    return@launch
                }
                if (BackupCrypto.isEncryptedBackup(bytes)) {
                    pendingEncryptedImport = bytes
                    importPassword = ""
                    importPasswordError = null
                    importPasswordWorking = false
                    showImportPassword = true
                } else {
                    applyImport(String(bytes, Charsets.UTF_8))
                }
            }
        }
    }

    fun launchImportPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
        importLauncher.launch(intent)
    }

    fun launchFolderPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            )
        folderLauncher.launch(intent)
    }

    fun launchManualExport() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json")
            .putExtra(Intent.EXTRA_TITLE, BackupManager.generateFileName())
        locationUri?.let { intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(it)) }
        exportLauncher.launch(intent)
    }

    LifecycleResumeEffect(Unit) {
        if (!BackupManager.hasLocationAccess(context)) {
            BackupManager.clearLocation(context)
            locationUri = null
            frequency = 0
            toast.show(context.getString(R.string.select_backup_location_first), ToastKind.INFO)
        }
        lastBackupTime = preferences.lastBackupTime
        hasSuccessfulBackup = preferences.hasSuccessfulBackup
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        if (preferences.encrypted) {
            val healthy = withContext(Dispatchers.IO) {
                runCatching { BackupCrypto.isLocalConfigHealthy(context) }.getOrDefault(false)
            }
            if (!healthy) showSetPassword = true
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            ScreenHeader(stringResource(R.string.setting_backup_title), onBack, Modifier.statusBarsPadding())
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                SectionLabel(stringResource(R.string.preference_import_title), topPadding = 4.dp)
                SettingGroup {
                    SettingRow(
                        title = stringResource(R.string.preference_import_title),
                        summary = stringResource(R.string.import_data_summary),
                        icon = R.drawable.ic_import,
                        onClick = {
                            if (repository.reminders.value.any()) {
                                showImportWarning = true
                            } else {
                                launchImportPicker()
                            }
                        },
                    )
                }

                SectionLabel(stringResource(R.string.preference_export_title))
                SettingGroup {
                    SettingRow(
                        title = stringResource(R.string.backup_frequency),
                        summary = frequencySummary(frequency, lastBackupTime, hasSuccessfulBackup),
                        icon = R.drawable.ic_calendar,
                        onClick = {
                            if (locationUri.isNullOrEmpty()) {
                                pendingFrequencyDialog = true
                                launchFolderPicker()
                            } else {
                                showFrequency = true
                            }
                        },
                    )

                    AnimatedVisibility(
                        visible = frequency > 0,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(Modifier.padding(start = 56.dp, end = 20.dp, top = 14.dp, bottom = 10.dp)) {
                            Text(
                                stringResource(R.string.backup_retention_count),
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            PillSelector(
                                options = retentionOptions,
                                selected = retention.takeIf { it in 0..5 },
                                onSelect = { value ->
                                    if (value != retention) {
                                        preferences.retention = value
                                        retention = value
                                        scope.launch { BackupManager.cleanupNow(context) }
                                    }
                                },
                            )
                        }
                    }

                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.backup_location),
                        summary = locationSummary,
                        icon = R.drawable.ic_location,
                        onClick = { launchFolderPicker() },
                    )
                    SettingDivider()
                    SwitchSetting(
                        title = stringResource(R.string.backup_encryption_title),
                        summary = stringResource(R.string.backup_encryption_summary),
                        icon = R.drawable.ic_lock,
                        checked = encrypted,
                        onCheckedChange = { enable ->
                            if (enable != encrypted) {
                                if (enable) {
                                    resetPasswordFields()
                                    showSetPassword = true
                                } else {
                                    showDisableEncryption = true
                                }
                            }
                        },
                    )
                    SettingDivider()
                    SettingRow(
                        title = stringResource(R.string.manual_backup),
                        icon = R.drawable.ic_export,
                        onClick = { launchManualExport() },
                    )
                }

                SectionLabel(stringResource(R.string.section_system))
                SettingGroup {
                    SwitchSetting(
                        title = stringResource(R.string.setting_backup_include),
                        summary = stringResource(R.string.setting_backup_include_summary),
                        icon = R.drawable.ic_backup,
                        checked = includeReminders,
                        onCheckedChange = { value ->
                            appScope.launch { AppPreferences.setBackupIncludeReminders(value) }
                        },
                    )
                }

                Spacer(Modifier.navigationBarsPadding().height(24.dp))
            }
        }
    }

    if (showImportWarning) {
        NotifsyDialog(
            title = stringResource(R.string.warning),
            onDismiss = { showImportWarning = false },
            confirmText = stringResource(R.string.preference_import_title),
            onConfirm = {
                showImportWarning = false
                launchImportPicker()
            },
        ) {
            Text(
                stringResource(R.string.import_warning_desc),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
            )
        }
    }

    if (showFrequency) {
        ChoiceDialog(
            title = stringResource(R.string.backup_frequency),
            options = frequencyOptions,
            selected = frequency,
            onSelect = { value ->
                showFrequency = false
                when {
                    value == 0 -> {
                        preferences.frequencyDays = 0
                        preferences.lastBackupTime = 0L
                        preferences.hasSuccessfulBackup = false
                        lastBackupTime = 0L
                        hasSuccessfulBackup = false
                    }
                    frequency == 0 -> {
                        val now = System.currentTimeMillis()
                        preferences.frequencyDays = value
                        preferences.lastBackupTime = now
                        preferences.hasSuccessfulBackup = false
                        lastBackupTime = now
                        hasSuccessfulBackup = false
                    }
                    value != frequency -> preferences.frequencyDays = value
                }
                frequency = value
            },
            onDismiss = { showFrequency = false },
        )
    }

    if (showDisableEncryption) {
        NotifsyDialog(
            title = stringResource(R.string.backup_encryption_disable_title),
            onDismiss = { showDisableEncryption = false },
            confirmText = stringResource(R.string.backup_encryption_disable_button),
            onConfirm = {
                showDisableEncryption = false
                BackupCrypto.clearBackupPassword(context)
                encrypted = false
                toast.show(
                    context.getString(R.string.backup_encryption_disabled_snackbar),
                    ToastKind.INFO,
                )
            },
        ) {
            Text(
                stringResource(R.string.backup_encryption_disable_message),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
            )
        }
    }

    if (showSetPassword) {
        val passwordFocus = remember { FocusRequester() }
        NotifsyDialog(
            title = stringResource(R.string.backup_encryption_enable_title),
            onDismiss = {
                if (!passwordWorking) {
                    showSetPassword = false
                    passwordError = null
                }
            },
            confirmText = stringResource(R.string.action_set),
            confirmEnabled = !passwordWorking,
            keyboardOnOpen = true,
            initialFocus = passwordFocus,
            onConfirm = {
                when {
                    password.isEmpty() -> passwordError =
                        context.getString(R.string.backup_password_empty)
                    password.length < MIN_BACKUP_PASSWORD_LENGTH -> passwordError =
                        context.getString(
                            R.string.backup_password_too_short,
                            MIN_BACKUP_PASSWORD_LENGTH,
                        )
                    password != confirmPassword -> passwordError =
                        context.getString(R.string.backup_password_mismatch)
                    else -> {
                        passwordError = null
                        passwordWorking = true
                        val entered = password.toCharArray()
                        appScope.launch {
                            val success = withContext(Dispatchers.IO) {
                                runCatching { BackupCrypto.setBackupPassword(context, entered) }
                                    .isSuccess
                            }
                            entered.fill('\u0000')
                            passwordWorking = false
                            if (success) {
                                showSetPassword = false
                                encrypted = true
                                toast.show(
                                    context.getString(R.string.backup_encrypted_snackbar),
                                    ToastKind.INFO,
                                )
                            } else {
                                passwordError =
                                    context.getString(R.string.backup_encryption_failed)
                            }
                        }
                    }
                }
            },
        ) {
            Column {
                Text(
                    stringResource(R.string.backup_encryption_enable_message),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                FormTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        passwordError = null
                    },
                    placeholder = stringResource(R.string.backup_password_hint),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !passwordWorking,
                    focusRequester = passwordFocus,
                )
                FormTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        passwordError = null
                    },
                    placeholder = stringResource(R.string.backup_password_confirm_hint),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !passwordWorking,
                    modifier = Modifier.padding(top = 8.dp),
                )
                passwordError?.let { message ->
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (passwordWorking) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                    )
                }
            }
        }
    }

    if (showImportPassword) {
        val importFocus = remember { FocusRequester() }
        NotifsyDialog(
            title = stringResource(R.string.backup_encrypted_file_title),
            onDismiss = {
                if (!importPasswordWorking) {
                    showImportPassword = false
                    importPasswordError = null
                }
            },
            confirmText = stringResource(R.string.preference_import_title),
            confirmEnabled = !importPasswordWorking,
            keyboardOnOpen = true,
            initialFocus = importFocus,
            onConfirm = {
                val file = pendingEncryptedImport
                val entered = importPassword.toCharArray()
                when {
                    entered.isEmpty() -> {
                        entered.fill('\u0000')
                        importPasswordError = context.getString(R.string.backup_password_empty)
                    }
                    file == null -> {
                        entered.fill('\u0000')
                        importPasswordError = context.getString(R.string.cannot_open_file)
                    }
                    else -> {
                        importPasswordError = null
                        importPasswordWorking = true
                        appScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { BackupCrypto.decryptBackup(file, entered) }
                                    .also {
                                        if (!BackupCrypto.isLocalConfigHealthy(context)) {
                                            BackupCrypto.repairWithPassword(context, entered)
                                        }
                                    }
                            }
                            entered.fill('\u0000')
                            importPasswordWorking = false
                            result.onSuccess { json ->
                                showImportPassword = false
                                pendingEncryptedImport = null
                                importPassword = ""
                                applyImport(json)
                            }.onFailure { failure ->
                                val wrongPassword = failure is AEADBadTagException ||
                                    failure.cause is AEADBadTagException
                                importPasswordError = context.getString(
                                    if (wrongPassword) R.string.backup_password_wrong
                                    else R.string.cannot_open_file,
                                )
                            }
                        }
                    }
                }
            },
        ) {
            Column {
                FormTextField(
                    value = importPassword,
                    onValueChange = {
                        importPassword = it
                        importPasswordError = null
                    },
                    placeholder = stringResource(R.string.backup_password_hint),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !importPasswordWorking,
                    focusRequester = importFocus,
                )
                importPasswordError?.let { message ->
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (importPasswordWorking) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                    )
                }
            }
        }
    }
}

private fun frequencyLabel(context: Context, frequency: Int): String {
    val entries = context.resources.getStringArray(R.array.backup_frequency_entries)
    val values = context.resources.getStringArray(R.array.backup_frequency_values)
    val index = values.indexOfFirst { it == frequency.toString() }
    return if (index >= 0) entries[index] else frequency.toString()
}

@Composable
private fun frequencySummary(
    frequency: Int,
    lastBackupTime: Long,
    hasSuccessfulBackup: Boolean,
): String {
    val context = LocalContext.current
    val label = frequencyLabel(context, frequency)
    if (frequency <= 0) return label
    val now = System.currentTimeMillis()
    val status = if (hasSuccessfulBackup && lastBackupTime > 0L) {
        pastBackupStatus(context, now - lastBackupTime)
    } else {
        val frequencyMillis = TimeUnit.DAYS.toMillis(frequency.toLong())
        nextBackupStatus(context, (lastBackupTime + frequencyMillis - now).coerceAtLeast(0L))
    }
    return context.getString(R.string.backup_frequency_summary, label, status)
}

private fun pastBackupStatus(context: Context, elapsedMillis: Long): String {
    val minutes = (elapsedMillis / MILLIS_PER_MINUTE).coerceAtLeast(0L)
    return when {
        minutes < JUST_NOW_MINUTES -> context.getString(R.string.relative_just_now)
        minutes < MINUTES_PER_HOUR -> context.getString(R.string.backup_last_minutes, minutes)
        minutes < MINUTES_PER_DAY -> context.getString(
            R.string.relative_hours_minutes_ago,
            minutes / MINUTES_PER_HOUR,
            minutes % MINUTES_PER_HOUR,
        )
        else -> context.getString(
            R.string.backup_last_days_hours_minutes,
            minutes / MINUTES_PER_DAY,
            (minutes % MINUTES_PER_DAY) / MINUTES_PER_HOUR,
            minutes % MINUTES_PER_HOUR,
        )
    }
}

private fun nextBackupStatus(context: Context, remainingMillis: Long): String {
    val minutes = (remainingMillis / MILLIS_PER_MINUTE).coerceAtLeast(0L)
    return when {
        minutes < MINUTES_PER_HOUR -> context.getString(R.string.backup_next_minutes, minutes)
        minutes < MINUTES_PER_DAY -> context.getString(
            R.string.relative_in_hours_minutes,
            minutes / MINUTES_PER_HOUR,
            minutes % MINUTES_PER_HOUR,
        )
        else -> context.getString(
            R.string.backup_next_days_hours_minutes,
            minutes / MINUTES_PER_DAY,
            (minutes % MINUTES_PER_DAY) / MINUTES_PER_HOUR,
            minutes % MINUTES_PER_HOUR,
        )
    }
}

private const val MILLIS_PER_MINUTE = 60_000L
private const val JUST_NOW_MINUTES = 3L
private const val MINUTES_PER_HOUR = 60L
private const val MINUTES_PER_DAY = 24L * MINUTES_PER_HOUR

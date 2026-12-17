package com.nvllz.notifsy.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nvllz.notifsy.data.RealertPreset
import com.nvllz.notifsy.data.ReminderIcons
import com.nvllz.notifsy.data.ScheduledAlert
import com.nvllz.notifsy.data.Urgency
import com.nvllz.notifsy.ui.theme.ReminderPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_preferences")

enum class QuickBodyMode {
    ALWAYS_VISIBLE,
    COLLAPSIBLE,
    HIDDEN,
}

object AppPreferences {
    data class NewReminderDefaults(
        val alertStyle: ScheduledAlert,
        val dismissible: Boolean,
        val temporary: Boolean,
        val randomColor: Boolean,
        val color: Int,
        val icon: String,
        val lowercase: Boolean,
        val snoozeMinutes: Int?,
        val realertPreset: RealertPreset,
    )

    data class ImportedSettings(
        val theme: String? = null,
        val dateFormat: String? = null,
        val firstDayOfWeek: String? = null,
        val snoozeMinutes: Int? = null,
        val defaultAlertStyle: ScheduledAlert? = null,
        val defaultDismissible: Boolean? = null,
        val defaultTemporary: Boolean? = null,
        val defaultRandomColor: Boolean? = null,
        val defaultColor: Int? = null,
        val defaultIcon: String? = null,
        val defaultLowercase: Boolean? = null,
        val backupIncludeReminders: Boolean? = null,
        val screenPrivacy: Boolean? = null,
        val snoozeAskEachTime: Boolean? = null,
        val realertPreset: RealertPreset? = null,
        val quickBodyMode: QuickBodyMode? = null,
        val quickShowColorIcon: Boolean? = null,
        val quickShowRealert: Boolean? = null,
        val quickShowSnooze: Boolean? = null,
        val quickAllowLockedScreen: Boolean? = null,
        val quickShowSchedule: Boolean? = null,
    )

    object PreferenceKeys {
        val THEME = stringPreferencesKey("theme")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val COLLAPSED_SECTIONS = stringSetPreferencesKey("collapsed_home_sections")
        val HIDDEN_SECTIONS_SHOWN = stringSetPreferencesKey("hidden_sections_shown")
        val FIRST_DAY_OF_WEEK = stringPreferencesKey("first_day_of_week")
        val SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")
        val DEFAULT_ALERT_STYLE = stringPreferencesKey("default_alert_style")
        val DEFAULT_DISMISSIBLE = booleanPreferencesKey("default_dismissible")
        val DEFAULT_TEMPORARY = booleanPreferencesKey("default_temporary")
        val DEFAULT_RANDOM_COLOR = booleanPreferencesKey("default_random_color")
        val DEFAULT_COLOR = intPreferencesKey("default_color")
        val DEFAULT_ICON = stringPreferencesKey("default_icon")
        val DEFAULT_LOWERCASE = booleanPreferencesKey("default_lowercase")
        val REALERT_INTERVAL_MINUTES = intPreferencesKey("realert_interval_minutes")
        val REALERT_MAX_REALERTS = intPreferencesKey("realert_max_realerts")
        val REALERT_SOUND_MODE = stringPreferencesKey("realert_sound_mode")
        val BACKUP_INCLUDE_REMINDERS = booleanPreferencesKey("backup_include_reminders")
        val SCREEN_PRIVACY = booleanPreferencesKey("screen_privacy")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val QUICK_BODY_MODE = stringPreferencesKey("quick_body_mode")
        val QUICK_SHOW_COLOR_ICON = booleanPreferencesKey("quick_show_color_icon")
        val QUICK_SHOW_REALERT = booleanPreferencesKey("quick_show_realert")
        val QUICK_SHOW_SNOOZE = booleanPreferencesKey("quick_show_snooze")
        val QUICK_ALLOW_LOCKED_SCREEN = booleanPreferencesKey("quick_allow_locked_screen")
        val QUICK_SHOW_SCHEDULE = booleanPreferencesKey("quick_show_schedule")
        val LAST_SEEN_ANNOUNCEMENT_VERSION = intPreferencesKey("last_seen_announcement_version")
        val STAR_PROMPT_HANDLED = booleanPreferencesKey("star_prompt_handled")
        val LAST_PROMPT_SHOWN_MS = longPreferencesKey("last_prompt_shown_ms")
    }

    lateinit var dataStore: DataStore<Preferences>
        private set

    private data class Snapshot(
        val theme: String,
        val dateFormat: String,
        val collapsedSections: Set<String>,
        val hiddenSectionsShown: Set<String>,
        val firstDayOfWeek: String,
        val snoozeMinutes: Int?,
        val defaultAlertStyle: ScheduledAlert,
        val defaultDismissible: Boolean,
        val defaultTemporary: Boolean,
        val defaultRandomColor: Boolean,
        val defaultColor: Int,
        val defaultIcon: String,
        val defaultLowercase: Boolean,
        val realertPreset: RealertPreset,
        val screenPrivacy: Boolean,
        val biometricLock: Boolean,
        val onboardingCompleted: Boolean,
        val quickBodyMode: QuickBodyMode,
        val quickShowColorIcon: Boolean,
        val quickShowRealert: Boolean,
        val quickShowSnooze: Boolean,
        val quickAllowLockedScreen: Boolean,
        val quickShowSchedule: Boolean,
    )

    private val snapshotScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var snapshot: Snapshot? = null

    fun init(context: Context) {
        if (!::dataStore.isInitialized) {
            dataStore = context.applicationContext.appDataStore
            snapshotScope.launch {
                dataStore.data
                    .catch { snapshot = null }
                    .collect { preferences -> snapshot = preferences.toSnapshot() }
            }
        }
    }

    private fun Preferences.themeValue(): String = this[PreferenceKeys.THEME] ?: "system"

    private fun Preferences.dateFormatValue(): String =
        this[PreferenceKeys.DATE_FORMAT] ?: "yyyy-MM-dd"

    private fun Preferences.collapsedSectionsValue(): Set<String> =
        this[PreferenceKeys.COLLAPSED_SECTIONS] ?: emptySet()

    private fun Preferences.hiddenSectionsShownValue(): Set<String> =
        this[PreferenceKeys.HIDDEN_SECTIONS_SHOWN] ?: emptySet()

    private fun Preferences.firstDayOfWeekValue(): String =
        when (val stored = this[PreferenceKeys.FIRST_DAY_OF_WEEK]) {
            "sunday", "monday", "saturday" -> stored
            else -> "monday"
        }

    private fun Preferences.snoozeMinutesValue(): Int? =
        this[PreferenceKeys.SNOOZE_MINUTES]?.takeIf { it >= 1 }

    private fun Preferences.defaultAlertStyleValue(): ScheduledAlert =
        this[PreferenceKeys.DEFAULT_ALERT_STYLE]
            ?.let { stored -> runCatching { ScheduledAlert.valueOf(stored) }.getOrNull() }
            ?: ScheduledAlert.RING_VIBRATE

    private fun Preferences.defaultDismissibleValue(): Boolean =
        this[PreferenceKeys.DEFAULT_DISMISSIBLE] ?: false

    private fun Preferences.defaultTemporaryValue(): Boolean =
        this[PreferenceKeys.DEFAULT_TEMPORARY] ?: false

    private fun Preferences.defaultRandomColorValue(): Boolean =
        this[PreferenceKeys.DEFAULT_RANDOM_COLOR] ?: true

    private fun Preferences.defaultColorValue(): Int =
        this[PreferenceKeys.DEFAULT_COLOR]
            ?.takeIf { it in ReminderPalette }
            ?: ReminderPalette.first()

    private fun Preferences.defaultIconValue(): String =
        this[PreferenceKeys.DEFAULT_ICON]
            ?.takeIf { key -> ReminderIcons.options.any { it.key == key } }
            ?: ReminderIcons.DEFAULT

    private fun Preferences.defaultLowercaseValue(): Boolean =
        this[PreferenceKeys.DEFAULT_LOWERCASE] ?: false

    private fun Preferences.realertPresetValue(): RealertPreset = RealertPreset(
        intervalMinutes = this[PreferenceKeys.REALERT_INTERVAL_MINUTES]
            ?.coerceIn(Urgency.MIN_INTERVAL_MINUTES, Urgency.MAX_INTERVAL_MINUTES)
            ?: Urgency.DEFAULT_INTERVAL_MINUTES,
        maxRealerts = this[PreferenceKeys.REALERT_MAX_REALERTS]
            ?.coerceIn(Urgency.MIN_MAX_REALERTS, Urgency.MAX_MAX_REALERTS)
            ?: Urgency.DEFAULT_MAX_REALERTS,
        soundMode = this[PreferenceKeys.REALERT_SOUND_MODE]
            ?.let { stored -> runCatching { ScheduledAlert.valueOf(stored) }.getOrNull() },
    )

    private fun Preferences.screenPrivacyValue(): Boolean =
        this[PreferenceKeys.SCREEN_PRIVACY] ?: false

    private fun Preferences.biometricLockValue(): Boolean =
        this[PreferenceKeys.BIOMETRIC_LOCK] ?: false

    private fun Preferences.onboardingCompletedValue(): Boolean =
        this[PreferenceKeys.ONBOARDING_COMPLETED] ?: false

    private fun Preferences.quickBodyModeValue(): QuickBodyMode =
        this[PreferenceKeys.QUICK_BODY_MODE]
            ?.let { stored -> runCatching { QuickBodyMode.valueOf(stored) }.getOrNull() }
            ?: QuickBodyMode.COLLAPSIBLE

    private fun Preferences.quickShowColorIconValue(): Boolean =
        this[PreferenceKeys.QUICK_SHOW_COLOR_ICON] ?: true

    private fun Preferences.quickShowRealertValue(): Boolean =
        this[PreferenceKeys.QUICK_SHOW_REALERT] ?: false

    private fun Preferences.quickShowSnoozeValue(): Boolean =
        this[PreferenceKeys.QUICK_SHOW_SNOOZE] ?: false

    private fun Preferences.quickAllowLockedScreenValue(): Boolean =
        this[PreferenceKeys.QUICK_ALLOW_LOCKED_SCREEN] ?: true

    private fun Preferences.quickShowScheduleValue(): Boolean =
        this[PreferenceKeys.QUICK_SHOW_SCHEDULE] ?: true

    private fun Preferences.toSnapshot(): Snapshot = Snapshot(
        theme = themeValue(),
        dateFormat = dateFormatValue(),
        collapsedSections = collapsedSectionsValue(),
        hiddenSectionsShown = hiddenSectionsShownValue(),
        firstDayOfWeek = firstDayOfWeekValue(),
        snoozeMinutes = snoozeMinutesValue(),
        defaultAlertStyle = defaultAlertStyleValue(),
        defaultDismissible = defaultDismissibleValue(),
        defaultTemporary = defaultTemporaryValue(),
        defaultRandomColor = defaultRandomColorValue(),
        defaultColor = defaultColorValue(),
        defaultIcon = defaultIconValue(),
        defaultLowercase = defaultLowercaseValue(),
        realertPreset = realertPresetValue(),
        screenPrivacy = screenPrivacyValue(),
        biometricLock = biometricLockValue(),
        onboardingCompleted = onboardingCompletedValue(),
        quickBodyMode = quickBodyModeValue(),
        quickShowColorIcon = quickShowColorIconValue(),
        quickShowRealert = quickShowRealertValue(),
        quickShowSnooze = quickShowSnoozeValue(),
        quickAllowLockedScreen = quickAllowLockedScreenValue(),
        quickShowSchedule = quickShowScheduleValue(),
    )

    fun themeFlow(): Flow<String> = dataStore.data.map { it.themeValue() }

    val theme: String
        get() = snapshot?.theme ?: runBlocking { themeFlow().first() }

    suspend fun setTheme(value: String) {
        snapshot = dataStore.edit { it[PreferenceKeys.THEME] = value }.toSnapshot()
    }

    fun dateFormatFlow(): Flow<String> = dataStore.data.map { it.dateFormatValue() }

    val dateFormat: String
        get() = snapshot?.dateFormat ?: runBlocking { dateFormatFlow().first() }

    suspend fun setDateFormat(value: String) {
        snapshot = dataStore.edit { it[PreferenceKeys.DATE_FORMAT] = value }.toSnapshot()
    }

    fun collapsedSectionsFlow(): Flow<Set<String>> =
        dataStore.data.map { it.collapsedSectionsValue() }

    val collapsedSections: Set<String>
        get() = snapshot?.collapsedSections ?: runBlocking { collapsedSectionsFlow().first() }

    suspend fun setCollapsedSections(value: Set<String>) {
        snapshot = dataStore.edit { it[PreferenceKeys.COLLAPSED_SECTIONS] = value }.toSnapshot()
    }

    fun hiddenSectionsShownFlow(): Flow<Set<String>> =
        dataStore.data.map { it.hiddenSectionsShownValue() }

    val hiddenSectionsShown: Set<String>
        get() = snapshot?.hiddenSectionsShown ?: runBlocking {
            hiddenSectionsShownFlow().first()
        }

    suspend fun setHiddenSectionsShown(value: Set<String>) {
        snapshot = dataStore.edit {
            it[PreferenceKeys.HIDDEN_SECTIONS_SHOWN] = value
        }.toSnapshot()
    }

    fun firstDayOfWeekFlow(): Flow<String> = dataStore.data.map { it.firstDayOfWeekValue() }

    val firstDayOfWeek: String
        get() = snapshot?.firstDayOfWeek ?: runBlocking { firstDayOfWeekFlow().first() }

    suspend fun setFirstDayOfWeek(value: String) {
        snapshot = dataStore.edit { it[PreferenceKeys.FIRST_DAY_OF_WEEK] = value }.toSnapshot()
    }

    suspend fun seedFirstDayOfWeekIfNeeded() {
        snapshot = dataStore.edit { prefs ->
            if (prefs[PreferenceKeys.FIRST_DAY_OF_WEEK] == null) {
                prefs[PreferenceKeys.FIRST_DAY_OF_WEEK] = localeFirstDayOfWeek()
            }
        }.toSnapshot()
    }

    private fun localeFirstDayOfWeek(): String =
        when (WeekFields.of(Locale.getDefault()).firstDayOfWeek) {
            DayOfWeek.SUNDAY -> "sunday"
            DayOfWeek.SATURDAY -> "saturday"
            else -> "monday"
        }

    fun snoozeMinutesFlow(): Flow<Int?> = dataStore.data.map { it.snoozeMinutesValue() }

    val snoozeMinutes: Int?
        get() = snapshot?.snoozeMinutes ?: runBlocking { snoozeMinutesFlow().first() }

    suspend fun setSnoozeMinutes(value: Int?) {
        snapshot = dataStore.edit { prefs ->
            if (value == null || value < 1) {
                prefs.remove(PreferenceKeys.SNOOZE_MINUTES)
            } else {
                prefs[PreferenceKeys.SNOOZE_MINUTES] = value
            }
        }.toSnapshot()
    }

    fun defaultAlertStyleFlow(): Flow<ScheduledAlert> =
        dataStore.data.map { it.defaultAlertStyleValue() }

    suspend fun setDefaultAlertStyle(value: ScheduledAlert) {
        snapshot = dataStore.edit {
            it[PreferenceKeys.DEFAULT_ALERT_STYLE] = value.name
        }.toSnapshot()
    }

    fun defaultDismissibleFlow(): Flow<Boolean> =
        dataStore.data.map { it.defaultDismissibleValue() }

    suspend fun setDefaultDismissible(value: Boolean) {
        snapshot = dataStore.edit { it[PreferenceKeys.DEFAULT_DISMISSIBLE] = value }.toSnapshot()
    }

    fun defaultTemporaryFlow(): Flow<Boolean> =
        dataStore.data.map { it.defaultTemporaryValue() }

    suspend fun setDefaultTemporary(value: Boolean) {
        snapshot = dataStore.edit { it[PreferenceKeys.DEFAULT_TEMPORARY] = value }.toSnapshot()
    }

    fun defaultRandomColorFlow(): Flow<Boolean> =
        dataStore.data.map { it.defaultRandomColorValue() }

    suspend fun setDefaultRandomColor(value: Boolean) {
        snapshot = dataStore.edit { it[PreferenceKeys.DEFAULT_RANDOM_COLOR] = value }.toSnapshot()
    }

    fun defaultColorFlow(): Flow<Int> =
        dataStore.data.map { it.defaultColorValue() }

    val defaultColor: Int
        get() = snapshot?.defaultColor ?: runBlocking { defaultColorFlow().first() }

    suspend fun setDefaultColor(value: Int) {
        if (value !in ReminderPalette) return
        snapshot = dataStore.edit { it[PreferenceKeys.DEFAULT_COLOR] = value }.toSnapshot()
    }

    fun defaultIconFlow(): Flow<String> =
        dataStore.data.map { it.defaultIconValue() }

    suspend fun setDefaultIcon(value: String) {
        if (ReminderIcons.options.none { it.key == value }) return
        snapshot = dataStore.edit { it[PreferenceKeys.DEFAULT_ICON] = value }.toSnapshot()
    }

    fun defaultLowercaseFlow(): Flow<Boolean> =
        dataStore.data.map { it.defaultLowercaseValue() }

    suspend fun setDefaultLowercase(value: Boolean) {
        snapshot = dataStore.edit { it[PreferenceKeys.DEFAULT_LOWERCASE] = value }.toSnapshot()
    }

    fun realertPresetFlow(): Flow<RealertPreset> =
        dataStore.data.map { it.realertPresetValue() }

    suspend fun setRealertPreset(value: RealertPreset) {
        snapshot = dataStore.edit { prefs ->
            prefs[PreferenceKeys.REALERT_INTERVAL_MINUTES] = value.intervalMinutes
            prefs[PreferenceKeys.REALERT_MAX_REALERTS] = value.maxRealerts
            val sound = value.soundMode
            if (sound == null) {
                prefs.remove(PreferenceKeys.REALERT_SOUND_MODE)
            } else {
                prefs[PreferenceKeys.REALERT_SOUND_MODE] = sound.name
            }
        }.toSnapshot()
    }

    fun backupIncludeRemindersFlow(): Flow<Boolean> =
        dataStore.data.map { it[PreferenceKeys.BACKUP_INCLUDE_REMINDERS] ?: true }

    val backupIncludeReminders: Boolean
        get() = runBlocking { backupIncludeRemindersFlow().first() }

    suspend fun setBackupIncludeReminders(value: Boolean) {
        dataStore.edit { it[PreferenceKeys.BACKUP_INCLUDE_REMINDERS] = value }
    }

    val lastSeenAnnouncementVersion: Int
        get() = runBlocking {
            dataStore.data.first()[PreferenceKeys.LAST_SEEN_ANNOUNCEMENT_VERSION] ?: 0
        }

    suspend fun setLastSeenAnnouncementVersion(value: Int) {
        dataStore.edit { it[PreferenceKeys.LAST_SEEN_ANNOUNCEMENT_VERSION] = value }
    }

    val starPromptHandled: Boolean
        get() = runBlocking {
            dataStore.data.first()[PreferenceKeys.STAR_PROMPT_HANDLED] ?: false
        }

    suspend fun setStarPromptHandled(value: Boolean) {
        dataStore.edit { it[PreferenceKeys.STAR_PROMPT_HANDLED] = value }
    }

    val lastPromptShownMs: Long
        get() = runBlocking {
            dataStore.data.first()[PreferenceKeys.LAST_PROMPT_SHOWN_MS] ?: 0L
        }

    suspend fun setLastPromptShownMs(value: Long) {
        dataStore.edit { it[PreferenceKeys.LAST_PROMPT_SHOWN_MS] = value }
    }

    fun screenPrivacyFlow(): Flow<Boolean> =
        dataStore.data.map { it.screenPrivacyValue() }

    val screenPrivacy: Boolean
        get() = snapshot?.screenPrivacy ?: runBlocking { screenPrivacyFlow().first() }

    suspend fun setScreenPrivacy(value: Boolean) {
        snapshot = dataStore.edit { it[PreferenceKeys.SCREEN_PRIVACY] = value }.toSnapshot()
    }

    fun biometricLockFlow(): Flow<Boolean> =
        dataStore.data.map { it.biometricLockValue() }

    val biometricLock: Boolean
        get() = snapshot?.biometricLock ?: runBlocking { biometricLockFlow().first() }

    suspend fun setBiometricLock(value: Boolean) {
        snapshot = dataStore.edit { it[PreferenceKeys.BIOMETRIC_LOCK] = value }.toSnapshot()
    }

    fun onboardingCompletedFlow(): Flow<Boolean> =
        dataStore.data.map { it.onboardingCompletedValue() }

    val onboardingCompleted: Boolean
        get() = snapshot?.onboardingCompleted ?: runBlocking {
            onboardingCompletedFlow().first()
        }

    suspend fun setOnboardingCompleted(value: Boolean) {
        snapshot = dataStore.edit { it[PreferenceKeys.ONBOARDING_COMPLETED] = value }.toSnapshot()
    }

    fun quickBodyModeFlow(): Flow<QuickBodyMode> =
        dataStore.data.map { it.quickBodyModeValue() }

    val quickBodyMode: QuickBodyMode
        get() = snapshot?.quickBodyMode ?: runBlocking { quickBodyModeFlow().first() }

    suspend fun setQuickBodyMode(value: QuickBodyMode) {
        snapshot = dataStore.edit { it[PreferenceKeys.QUICK_BODY_MODE] = value.name }.toSnapshot()
    }

    fun quickShowColorIconFlow(): Flow<Boolean> =
        dataStore.data.map { it.quickShowColorIconValue() }

    val quickShowColorIcon: Boolean
        get() = snapshot?.quickShowColorIcon ?: runBlocking {
            quickShowColorIconFlow().first()
        }

    suspend fun setQuickShowColorIcon(value: Boolean) {
        snapshot = dataStore.edit {
            it[PreferenceKeys.QUICK_SHOW_COLOR_ICON] = value
        }.toSnapshot()
    }

    fun quickShowRealertFlow(): Flow<Boolean> =
        dataStore.data.map { it.quickShowRealertValue() }

    val quickShowRealert: Boolean
        get() = snapshot?.quickShowRealert ?: runBlocking { quickShowRealertFlow().first() }

    suspend fun setQuickShowRealert(value: Boolean) {
        snapshot = dataStore.edit { it[PreferenceKeys.QUICK_SHOW_REALERT] = value }.toSnapshot()
    }

    fun quickShowSnoozeFlow(): Flow<Boolean> =
        dataStore.data.map { it.quickShowSnoozeValue() }

    val quickShowSnooze: Boolean
        get() = snapshot?.quickShowSnooze ?: runBlocking { quickShowSnoozeFlow().first() }

    suspend fun setQuickShowSnooze(value: Boolean) {
        snapshot = dataStore.edit { it[PreferenceKeys.QUICK_SHOW_SNOOZE] = value }.toSnapshot()
    }

    fun quickAllowLockedScreenFlow(): Flow<Boolean> =
        dataStore.data.map { it.quickAllowLockedScreenValue() }

    val quickAllowLockedScreen: Boolean
        get() = snapshot?.quickAllowLockedScreen ?: runBlocking {
            quickAllowLockedScreenFlow().first()
        }

    suspend fun setQuickAllowLockedScreen(value: Boolean) {
        snapshot = dataStore.edit {
            it[PreferenceKeys.QUICK_ALLOW_LOCKED_SCREEN] = value
        }.toSnapshot()
    }

    fun quickShowScheduleFlow(): Flow<Boolean> =
        dataStore.data.map { it.quickShowScheduleValue() }

    val quickShowSchedule: Boolean
        get() = snapshot?.quickShowSchedule ?: runBlocking { quickShowScheduleFlow().first() }

    suspend fun setQuickShowSchedule(value: Boolean) {
        snapshot = dataStore.edit { it[PreferenceKeys.QUICK_SHOW_SCHEDULE] = value }.toSnapshot()
    }

    fun newReminderDefaults(): NewReminderDefaults {
        val current = snapshot ?: runBlocking {
            dataStore.data.first().toSnapshot().also { snapshot = it }
        }
        return NewReminderDefaults(
            alertStyle = current.defaultAlertStyle,
            dismissible = current.defaultDismissible,
            temporary = current.defaultTemporary,
            randomColor = current.defaultRandomColor,
            color = current.defaultColor,
            icon = current.defaultIcon,
            lowercase = current.defaultLowercase,
            snoozeMinutes = current.snoozeMinutes,
            realertPreset = current.realertPreset,
        )
    }

    suspend fun restore(settings: ImportedSettings) {
        if (settings == ImportedSettings()) return
        snapshot = dataStore.edit { prefs ->
            settings.theme?.let { prefs[PreferenceKeys.THEME] = it }
            settings.dateFormat?.let { prefs[PreferenceKeys.DATE_FORMAT] = it }
            settings.firstDayOfWeek?.let { prefs[PreferenceKeys.FIRST_DAY_OF_WEEK] = it }
            if (settings.snoozeAskEachTime == true) {
                prefs.remove(PreferenceKeys.SNOOZE_MINUTES)
            } else {
                settings.snoozeMinutes?.let {
                    prefs[PreferenceKeys.SNOOZE_MINUTES] = it.coerceAtLeast(1)
                }
            }
            settings.defaultAlertStyle?.let {
                prefs[PreferenceKeys.DEFAULT_ALERT_STYLE] = it.name
            }
            settings.defaultDismissible?.let {
                prefs[PreferenceKeys.DEFAULT_DISMISSIBLE] = it
            }
            settings.defaultTemporary?.let {
                prefs[PreferenceKeys.DEFAULT_TEMPORARY] = it
            }
            settings.defaultRandomColor?.let {
                prefs[PreferenceKeys.DEFAULT_RANDOM_COLOR] = it
            }
            settings.defaultColor?.takeIf { it in ReminderPalette }?.let {
                prefs[PreferenceKeys.DEFAULT_COLOR] = it
            }
            settings.defaultIcon?.takeIf { key -> ReminderIcons.options.any { it.key == key } }?.let {
                prefs[PreferenceKeys.DEFAULT_ICON] = it
            }
            settings.defaultLowercase?.let {
                prefs[PreferenceKeys.DEFAULT_LOWERCASE] = it
            }
            settings.realertPreset?.let { preset ->
                prefs[PreferenceKeys.REALERT_INTERVAL_MINUTES] = preset.intervalMinutes
                prefs[PreferenceKeys.REALERT_MAX_REALERTS] = preset.maxRealerts
                val sound = preset.soundMode
                if (sound == null) {
                    prefs.remove(PreferenceKeys.REALERT_SOUND_MODE)
                } else {
                    prefs[PreferenceKeys.REALERT_SOUND_MODE] = sound.name
                }
            }
            settings.backupIncludeReminders?.let {
                prefs[PreferenceKeys.BACKUP_INCLUDE_REMINDERS] = it
            }
            settings.screenPrivacy?.let {
                prefs[PreferenceKeys.SCREEN_PRIVACY] = it
            }
            settings.quickBodyMode?.let {
                prefs[PreferenceKeys.QUICK_BODY_MODE] = it.name
            }
            settings.quickShowColorIcon?.let {
                prefs[PreferenceKeys.QUICK_SHOW_COLOR_ICON] = it
            }
            settings.quickShowRealert?.let {
                prefs[PreferenceKeys.QUICK_SHOW_REALERT] = it
            }
            settings.quickShowSnooze?.let {
                prefs[PreferenceKeys.QUICK_SHOW_SNOOZE] = it
            }
            settings.quickAllowLockedScreen?.let {
                prefs[PreferenceKeys.QUICK_ALLOW_LOCKED_SCREEN] = it
            }
            settings.quickShowSchedule?.let {
                prefs[PreferenceKeys.QUICK_SHOW_SCHEDULE] = it
            }
        }.toSnapshot()
    }

    suspend fun resetToDefaults() {
        snapshot = dataStore.edit { it.clear() }.toSnapshot()
    }
}

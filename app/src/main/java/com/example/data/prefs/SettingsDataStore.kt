package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.AppConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dakBondhuDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dak_bondhu_settings"
)

data class AppSettings(
    val refreshIntervalHours: Int = AppConfig.DEFAULT_REFRESH_INTERVAL_HOURS,
    val notificationsEnabled: Boolean = true,
    val hasCompletedOnboarding: Boolean = false,
    val hasShownBatteryPrompt: Boolean = false,
    val hasRequestedNotificationPermission: Boolean = false,
    val lastGlobalRefreshEpochMs: Long = 0L,
    val appLanguage: String = "bn", // "bn", "en", "system"
    val lastDebugRawHtml: String = "",
    val lastDebugTrackingId: String = "",
    val lastDebugTimestampMs: Long = 0L
)

class SettingsDataStore(private val context: Context) {

    companion object {
        private const val LOCALE_PREFS_NAME = "dak_bondhu_locale_prefs"
        private const val KEY_APP_LANGUAGE = "app_language"
        const val DEFAULT_LANGUAGE = "bn"

        fun normalizeLanguage(langCode: String): String =
            if (langCode in listOf("system", "en", "bn")) langCode else DEFAULT_LANGUAGE

        fun readLanguageSync(context: Context): String {
            return context.getSharedPreferences(LOCALE_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_APP_LANGUAGE, DEFAULT_LANGUAGE)
                ?.let(::normalizeLanguage)
                ?: DEFAULT_LANGUAGE
        }

        fun saveLanguageSync(context: Context, langCode: String) {
            val valid = normalizeLanguage(langCode)
            context.getSharedPreferences(LOCALE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_APP_LANGUAGE, valid)
                .apply()
        }
    }

    private object Keys {
        val REFRESH_INTERVAL_HOURS = intPreferencesKey("refresh_interval_hours")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val HAS_SHOWN_BATTERY_PROMPT = booleanPreferencesKey("has_shown_battery_prompt")
        val HAS_REQUESTED_NOTIFICATION_PERM = booleanPreferencesKey("has_requested_notification_perm")
        val LAST_GLOBAL_REFRESH_MS = longPreferencesKey("last_global_refresh_ms")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val LAST_DEBUG_RAW_HTML = stringPreferencesKey("last_debug_raw_html")
        val LAST_DEBUG_TRACKING_ID = stringPreferencesKey("last_debug_tracking_id")
        val LAST_DEBUG_TIMESTAMP_MS = longPreferencesKey("last_debug_timestamp_ms")
    }

    val settingsFlow: Flow<AppSettings> = context.dakBondhuDataStore.data.map { prefs ->
        AppSettings(
            refreshIntervalHours = prefs[Keys.REFRESH_INTERVAL_HOURS] ?: AppConfig.DEFAULT_REFRESH_INTERVAL_HOURS,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            hasShownBatteryPrompt = prefs[Keys.HAS_SHOWN_BATTERY_PROMPT] ?: false,
            hasRequestedNotificationPermission = prefs[Keys.HAS_REQUESTED_NOTIFICATION_PERM] ?: false,
            lastGlobalRefreshEpochMs = prefs[Keys.LAST_GLOBAL_REFRESH_MS] ?: 0L,
            appLanguage = prefs[Keys.APP_LANGUAGE] ?: readLanguageSync(context),
            lastDebugRawHtml = prefs[Keys.LAST_DEBUG_RAW_HTML].orEmpty(),
            lastDebugTrackingId = prefs[Keys.LAST_DEBUG_TRACKING_ID].orEmpty(),
            lastDebugTimestampMs = prefs[Keys.LAST_DEBUG_TIMESTAMP_MS] ?: 0L
        )
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun setRefreshIntervalHours(hours: Int) {
        val valid = if (hours in AppConfig.REFRESH_INTERVAL_OPTIONS_HOURS) {
            hours
        } else {
            AppConfig.DEFAULT_REFRESH_INTERVAL_HOURS
        }
        context.dakBondhuDataStore.edit { it[Keys.REFRESH_INTERVAL_HOURS] = valid }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dakBondhuDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun markOnboardingCompleted() {
        context.dakBondhuDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = true }
    }

    suspend fun markBatteryPromptShown() {
        context.dakBondhuDataStore.edit { it[Keys.HAS_SHOWN_BATTERY_PROMPT] = true }
    }

    suspend fun markNotificationPermissionRequested() {
        context.dakBondhuDataStore.edit { it[Keys.HAS_REQUESTED_NOTIFICATION_PERM] = true }
    }

    suspend fun setLastGlobalRefreshEpochMs(epochMs: Long) {
        context.dakBondhuDataStore.edit { it[Keys.LAST_GLOBAL_REFRESH_MS] = epochMs }
    }

    suspend fun setAppLanguage(langCode: String) {
        val valid = normalizeLanguage(langCode)
        saveLanguageSync(context, valid)
        context.dakBondhuDataStore.edit { it[Keys.APP_LANGUAGE] = valid }
    }

    suspend fun saveLastDebugResponse(trackingId: String, rawHtml: String) {
        val capped = if (rawHtml.length > AppConfig.RAW_HTML_MAX_CHARS) {
            rawHtml.take(AppConfig.RAW_HTML_MAX_CHARS) + "\n<!-- truncated -->"
        } else {
            rawHtml
        }
        context.dakBondhuDataStore.edit {
            it[Keys.LAST_DEBUG_TRACKING_ID] = trackingId
            it[Keys.LAST_DEBUG_RAW_HTML] = capped
            it[Keys.LAST_DEBUG_TIMESTAMP_MS] = System.currentTimeMillis()
        }
    }

    suspend fun clearDebugResponse() {
        context.dakBondhuDataStore.edit {
            it.remove(Keys.LAST_DEBUG_RAW_HTML)
            it.remove(Keys.LAST_DEBUG_TRACKING_ID)
            it.remove(Keys.LAST_DEBUG_TIMESTAMP_MS)
        }
    }
}

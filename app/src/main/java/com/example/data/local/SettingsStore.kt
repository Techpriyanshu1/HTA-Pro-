package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "hta_pro_settings")

data class StudioSettings(
    val backendBaseUrl: String = "",
    val defaultDeveloperName: String = "AppForge Developer",
    val darkMode: Boolean = false,
    val maxUploadSizeMb: Int = 100,
    val buildTimeoutSec: Int = 300
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val BACKEND_URL = stringPreferencesKey("backend_base_url")
        val DEV_NAME = stringPreferencesKey("default_developer_name")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val MAX_UPLOAD_MB = intPreferencesKey("max_upload_mb")
        val BUILD_TIMEOUT_SEC = intPreferencesKey("build_timeout_sec")
    }

    val settings: Flow<StudioSettings> = context.dataStore.data.map { prefs ->
        StudioSettings(
            backendBaseUrl = prefs[Keys.BACKEND_URL] ?: "",
            defaultDeveloperName = prefs[Keys.DEV_NAME] ?: "AppForge Developer",
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            maxUploadSizeMb = prefs[Keys.MAX_UPLOAD_MB] ?: 100,
            buildTimeoutSec = prefs[Keys.BUILD_TIMEOUT_SEC] ?: 300
        )
    }

    suspend fun updateBackendUrl(url: String) {
        context.dataStore.edit { it[Keys.BACKEND_URL] = url.trim().trimEnd('/') }
    }

    suspend fun updateDeveloperName(name: String) {
        context.dataStore.edit { it[Keys.DEV_NAME] = name.trim() }
    }

    suspend fun updateDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun updateLimits(maxUploadMb: Int, timeoutSec: Int) {
        context.dataStore.edit {
            it[Keys.MAX_UPLOAD_MB] = maxUploadMb.coerceIn(10, 500)
            it[Keys.BUILD_TIMEOUT_SEC] = timeoutSec.coerceIn(60, 900)
        }
    }
}

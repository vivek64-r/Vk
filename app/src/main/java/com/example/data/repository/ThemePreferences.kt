package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "yutustore_prefs")

class ThemePreferences(private val context: Context) {
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")
    private val useSystemThemeKey = booleanPreferencesKey("use_system_theme")
    private val postDraftKey = stringPreferencesKey("post_draft_text")
    private val appliedLiveBundleVersionKey = intPreferencesKey("applied_live_bundle_version")
    private val savedGeminiApiKeyPref = stringPreferencesKey("saved_gemini_api_key")

    val isDarkModeOverride: Flow<Boolean?> = context.dataStore.data.map { prefs ->
        val useSystem = prefs[useSystemThemeKey] ?: true
        if (useSystem) null else (prefs[darkModeKey] ?: false)
    }

    val postDraft: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[postDraftKey] ?: ""
    }

    val appliedLiveBundleVersion: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[appliedLiveBundleVersionKey] ?: 1).coerceAtLeast(1)
    }

    val savedGeminiApiKey: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[savedGeminiApiKeyPref]?.trim() ?: ""
    }

    suspend fun setThemeMode(darkMode: Boolean?) {
        context.dataStore.edit { prefs ->
            if (darkMode == null) {
                prefs[useSystemThemeKey] = true
            } else {
                prefs[useSystemThemeKey] = false
                prefs[darkModeKey] = darkMode
            }
        }
    }

    suspend fun savePostDraft(text: String) {
        context.dataStore.edit { prefs ->
            prefs[postDraftKey] = text
        }
    }

    suspend fun setAppliedLiveBundleVersion(version: Int) {
        context.dataStore.edit { prefs ->
            prefs[appliedLiveBundleVersionKey] = version.coerceAtLeast(1)
        }
    }

    suspend fun setSavedGeminiApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            prefs[savedGeminiApiKeyPref] = apiKey.trim()
        }
    }
}

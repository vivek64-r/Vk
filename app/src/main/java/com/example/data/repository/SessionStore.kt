package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.sessionDataStore by preferencesDataStore(name = "yteem_session_store")

data class SupabaseSession(
    val token: String,
    val uid: String,
    val portalMode: String, // "USER" or "ADMIN"
    val adminIdentifier: String = ""
) {
    val isAdminPortal: Boolean get() = portalMode.equals("ADMIN", ignoreCase = true)
}

class SessionStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val tokenKey = stringPreferencesKey("session_token")
    private val uidKey = stringPreferencesKey("session_uid")
    private val portalKey = stringPreferencesKey("session_portal_mode")
    private val adminIdKey = stringPreferencesKey("session_admin_identifier")

    private val _session = MutableStateFlow(readSyncFromPrefs())
    val sessionFlow: StateFlow<SupabaseSession?> = _session.asStateFlow()

    // Loaded immediately if SharedPreferences already has a session; otherwise checks legacy DataStore once.
    private val _isLoaded = MutableStateFlow(_session.value != null)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    init {
        if (_session.value == null) {
            scope.launch {
                runCatching {
                    val ds = appContext.sessionDataStore.data.first()
                    val token = ds[tokenKey]
                    val uid = ds[uidKey]
                    val portal = ds[portalKey]
                    val adminId = ds[adminIdKey].orEmpty()
                    if (!token.isNullOrBlank() && !uid.isNullOrBlank() && !portal.isNullOrBlank()) {
                        val migrated = SupabaseSession(
                            token = token,
                            uid = uid,
                            portalMode = portal,
                            adminIdentifier = adminId
                        )
                        writeSyncToPrefs(migrated)
                        _session.value = migrated
                    }
                }
                _isLoaded.value = true
            }
        }
    }

    private fun readSyncFromPrefs(): SupabaseSession? {
        val token = prefs.getString(KEY_TOKEN, null)
        val uid = prefs.getString(KEY_UID, null)
        val portal = prefs.getString(KEY_PORTAL, null)
        val adminId = prefs.getString(KEY_ADMIN_ID, "").orEmpty()
        return if (!token.isNullOrBlank() && !uid.isNullOrBlank() && !portal.isNullOrBlank()) {
            SupabaseSession(
                token = token,
                uid = uid,
                portalMode = portal,
                adminIdentifier = adminId
            )
        } else {
            null
        }
    }

    private fun writeSyncToPrefs(session: SupabaseSession) {
        prefs.edit()
            .putString(KEY_TOKEN, session.token)
            .putString(KEY_UID, session.uid)
            .putString(KEY_PORTAL, session.portalMode)
            .putString(KEY_ADMIN_ID, session.adminIdentifier)
            .commit()
    }

    fun currentSession(): SupabaseSession? = _session.value ?: readSyncFromPrefs()

    suspend fun saveSession(session: SupabaseSession) {
        writeSyncToPrefs(session)
        _session.value = session
        _isLoaded.value = true
        runCatching {
            appContext.sessionDataStore.edit { ds ->
                ds[tokenKey] = session.token
                ds[uidKey] = session.uid
                ds[portalKey] = session.portalMode
                ds[adminIdKey] = session.adminIdentifier
            }
        }
    }

    suspend fun updateAdminIdentifier(newIdentifier: String) {
        val current = currentSession() ?: return
        val updated = current.copy(adminIdentifier = newIdentifier)
        saveSession(updated)
    }

    suspend fun clearSession() {
        prefs.edit().clear().commit()
        _session.value = null
        _isLoaded.value = true
        runCatching {
            appContext.sessionDataStore.edit { ds ->
                ds.remove(tokenKey)
                ds.remove(uidKey)
                ds.remove(portalKey)
                ds.remove(adminIdKey)
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "yteem_session_sync_prefs"
        private const val KEY_TOKEN = "session_token"
        private const val KEY_UID = "session_uid"
        private const val KEY_PORTAL = "session_portal_mode"
        private const val KEY_ADMIN_ID = "session_admin_identifier"
    }
}

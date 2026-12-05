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

class SessionStore(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val tokenKey = stringPreferencesKey("session_token")
    private val uidKey = stringPreferencesKey("session_uid")
    private val portalKey = stringPreferencesKey("session_portal_mode")
    private val adminIdKey = stringPreferencesKey("session_admin_identifier")

    private val _session = MutableStateFlow<SupabaseSession?>(null)
    val sessionFlow: StateFlow<SupabaseSession?> = _session.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    init {
        scope.launch {
            val prefs = context.sessionDataStore.data.first()
            val token = prefs[tokenKey]
            val uid = prefs[uidKey]
            val portal = prefs[portalKey]
            val adminId = prefs[adminIdKey].orEmpty()
            if (!token.isNullOrBlank() && !uid.isNullOrBlank() && !portal.isNullOrBlank()) {
                _session.value = SupabaseSession(
                    token = token,
                    uid = uid,
                    portalMode = portal,
                    adminIdentifier = adminId
                )
            }
            _isLoaded.value = true
        }
    }

    fun currentSession(): SupabaseSession? = _session.value

    suspend fun saveSession(session: SupabaseSession) {
        _session.value = session
        context.sessionDataStore.edit { prefs ->
            prefs[tokenKey] = session.token
            prefs[uidKey] = session.uid
            prefs[portalKey] = session.portalMode
            prefs[adminIdKey] = session.adminIdentifier
        }
    }

    suspend fun updateAdminIdentifier(newIdentifier: String) {
        val current = _session.value ?: return
        val updated = current.copy(adminIdentifier = newIdentifier)
        saveSession(updated)
    }

    suspend fun clearSession() {
        _session.value = null
        context.sessionDataStore.edit { prefs ->
            prefs.remove(tokenKey)
            prefs.remove(uidKey)
            prefs.remove(portalKey)
            prefs.remove(adminIdKey)
        }
    }
}

package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppSettings
import com.example.data.model.AuditLog
import com.example.data.model.MemberRole
import com.example.data.model.MemberStatus
import com.example.data.model.PostReport
import com.example.data.model.ReportStatus
import com.example.data.model.SupportTicket
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.example.ai.GeminiDirectRestClient
import com.example.data.repository.FeedRepository
import com.example.data.repository.ThemePreferences
import com.example.data.repository.UserAndSettingsRepository
import com.example.data.repository.extractFirestoreMessage
import com.example.notifications.BroadcastMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val userRepo: UserAndSettingsRepository,
    private val feedRepo: FeedRepository,
    private val themePreferences: ThemePreferences? = null
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _isAdminMode = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val allMembers: StateFlow<UiState<List<UserProfile>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(UiState.Success(emptyList()))
            else userRepo.observeAllMembers().asUiState("Failed to load members")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val postReports: StateFlow<UiState<List<PostReport>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(UiState.Success(emptyList()))
            else feedRepo.observePostReports().asUiState("Failed to load moderation reports")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val auditLogs: StateFlow<UiState<List<AuditLog>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(UiState.Success(emptyList()))
            else userRepo.observeAuditLogs().asUiState("Failed to load audit logs")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val broadcasts: StateFlow<UiState<List<BroadcastMessage>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(UiState.Success(emptyList()))
            else userRepo.observeBroadcasts().asUiState("Failed to load broadcast history")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    private val _isSendingBroadcast = MutableStateFlow(false)
    val isSendingBroadcast: StateFlow<Boolean> = _isSendingBroadcast

    fun configureRole(isAdmin: Boolean) {
        _isAdminMode.value = isAdmin
    }

    fun updateMember(
        targetUid: String,
        fullName: String,
        memberCode: String,
        status: MemberStatus,
        canPost: Boolean,
        role: MemberRole,
        adminActor: UserProfile,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            userRepo.adminUpdateMember(targetUid, fullName, memberCode, status, canPost, role, adminActor)
                .onSuccess {
                    _events.tryEmit("Member $memberCode updated")
                    onDone()
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not update member")) }
        }
    }

    suspend fun loadAdminNote(targetUid: String): String =
        userRepo.getAdminNoteForMember(targetUid).getOrNull()?.note.orEmpty()

    fun saveAdminNote(targetUid: String, note: String) {
        viewModelScope.launch {
            userRepo.saveAdminNoteForMember(targetUid, note)
                .onSuccess { _events.tryEmit("Private admin note saved") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not save note")) }
        }
    }

    fun resolveReport(reportId: String, status: ReportStatus, deleteTargetPostId: String?) {
        viewModelScope.launch {
            feedRepo.adminResolveReport(reportId, status, deleteTargetPostId)
                .onSuccess {
                    _events.tryEmit(
                        if (deleteTargetPostId != null) "Post removed & report resolved"
                        else "Report marked ${status.name}"
                    )
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Moderation action failed")) }
        }
    }

    fun replySupportTicket(
        ticket: SupportTicket,
        reply: String,
        newStatus: TicketStatus,
        adminActor: UserProfile,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            userRepo.adminReplySupportTicket(ticket, reply, newStatus, adminActor)
                .onSuccess {
                    _events.tryEmit("Replied to ${ticket.ticketCode}")
                    onDone()
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Reply failed")) }
        }
    }

    fun publishAnnouncement(
        title: String,
        message: String,
        priority: String,
        allMemberUids: List<String>,
        adminActor: UserProfile,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            userRepo.adminPublishAnnouncement(title, message, priority, allMemberUids, adminActor)
                .onSuccess {
                    _events.tryEmit("Announcement published to team")
                    onDone()
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Publish failed")) }
        }
    }

    fun saveGlobalSettings(settings: AppSettings, adminActor: UserProfile) {
        viewModelScope.launch {
            userRepo.adminSaveGlobalSettings(settings, adminActor)
                .onSuccess { _events.tryEmit("Global platform settings saved") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Settings save failed")) }
        }
    }

    fun saveGeminiApiKey(
        apiKey: String,
        adminActor: UserProfile,
        onResult: (ok: Boolean, message: String) -> Unit = { _, _ -> }
    ) {
        val clean = apiKey.trim()
        if (clean.isNotEmpty() && !GeminiDirectRestClient.isConfigured(clean)) {
            onResult(false, "Valid Gemini API Key darj karein (min 16 chars).")
            return
        }
        viewModelScope.launch {
            GeminiDirectRestClient.updateRuntimeApiKey(clean)
            themePreferences?.setSavedGeminiApiKey(clean)
            userRepo.adminSaveGeminiApiKey(clean, adminActor)
                .onSuccess { syncedToCloud ->
                    val msg = when {
                        clean.isEmpty() -> "Custom AI key removed."
                        syncedToCloud -> "AI API Key permanently saved (Cloud + All Users)!"
                        else -> "AI Key saved on device! Run Section 12 SQL in Supabase to sync to all users."
                    }
                    _events.tryEmit(msg)
                    onResult(true, msg)
                }
                .onFailure { err ->
                    val msg = if (clean.isNotEmpty()) {
                        "Saved locally! Cloud sync failed: ${extractFirestoreMessage(err, "Retry")}"
                    } else {
                        extractFirestoreMessage(err, "Failed to update AI key")
                    }
                    _events.tryEmit(msg)
                    onResult(clean.isNotEmpty(), msg)
                }
        }
    }

    fun testGeminiApiKey(
        apiKey: String,
        onResult: (ok: Boolean, message: String) -> Unit
    ) {
        val effective = apiKey.trim().ifBlank { GeminiDirectRestClient.resolvedApiKey() }
        viewModelScope.launch {
            GeminiDirectRestClient.testApiKey(effective)
                .onSuccess { msg -> onResult(true, msg) }
                .onFailure { err -> onResult(false, err.message ?: "Connection failed") }
        }
    }

    fun sendBroadcast(
        title: String,
        body: String,
        priority: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isSendingBroadcast.value = true
            try {
                userRepo.adminSendBroadcast(title, body, priority)
                    .onSuccess { count ->
                        _events.tryEmit("Push notification sent to all devices ($count members)!")
                        onDone()
                    }
                    .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Failed to send broadcast")) }
            } finally {
                _isSendingBroadcast.value = false
            }
        }
    }

    fun deleteBroadcast(broadcastId: String) {
        viewModelScope.launch {
            userRepo.adminDeleteBroadcast(broadcastId)
                .onSuccess { _events.tryEmit("Broadcast removed") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Delete failed")) }
        }
    }
}

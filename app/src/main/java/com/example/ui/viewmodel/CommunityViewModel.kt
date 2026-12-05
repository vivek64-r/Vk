package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AttachmentType
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.UserProfile
import com.example.data.repository.CommunityRepository
import com.example.data.repository.UserAndSettingsRepository
import com.example.data.repository.extractFirestoreMessage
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

class CommunityViewModel(
    private val communityRepo: CommunityRepository,
    private val userRepo: UserAndSettingsRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _isAdminMode = MutableStateFlow(false)
    private val _selectedMemberUid = MutableStateFlow(currentUserId)
    val selectedMemberUid: StateFlow<String> = _selectedMemberUid

    val myConversation: StateFlow<UiState<Conversation?>> = communityRepo.observeMyConversation(currentUserId)
        .asUiState("Failed to load conversation")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val allConversations: StateFlow<UiState<List<Conversation>>> = _isAdminMode
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else communityRepo.observeAllConversations().asUiState("Failed to load member conversations")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<UiState<List<DirectMessage>>> = _selectedMemberUid
        .flatMapLatest { targetUid ->
            if (targetUid.isBlank()) flowOf(UiState.Success(emptyList()))
            else communityRepo.observeMessages(targetUid).asUiState("Failed to load messages")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    fun configureRole(isAdmin: Boolean) {
        _isAdminMode.value = isAdmin
        if (!isAdmin) {
            _selectedMemberUid.value = currentUserId
        }
    }

    fun selectConversation(memberUid: String) {
        _selectedMemberUid.value = memberUid
    }

    fun sendMessage(
        targetMemberUid: String,
        targetMemberCode: String,
        targetMemberName: String,
        targetMemberPhoto: String?,
        sender: UserProfile,
        senderIsAdmin: Boolean,
        text: String,
        attachmentType: AttachmentType,
        attachmentName: String?,
        attachmentData: String?,
        replyTo: DirectMessage?,
        existingConversation: Conversation?,
        onSent: () -> Unit
    ) {
        viewModelScope.launch {
            communityRepo.sendMessage(
                targetMemberUid = targetMemberUid,
                targetMemberCode = targetMemberCode,
                targetMemberName = targetMemberName,
                targetMemberPhoto = targetMemberPhoto,
                sender = sender,
                senderIsAdmin = senderIsAdmin,
                text = text,
                attachmentType = attachmentType,
                attachmentName = attachmentName,
                attachmentData = attachmentData,
                replyTo = replyTo,
                existingConversation = existingConversation
            ).onSuccess {
                onSent()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Message failed to send"))
            }
        }
    }

    fun markSeen(
        memberUid: String,
        viewerIsAdmin: Boolean,
        messages: List<DirectMessage>,
        conversation: Conversation?
    ) {
        viewModelScope.launch {
            communityRepo.markMessagesSeen(memberUid, viewerIsAdmin, messages, conversation)
        }
    }

    fun togglePinMessage(memberUid: String, messageId: String, pinned: Boolean) {
        viewModelScope.launch {
            communityRepo.togglePinMessage(memberUid, messageId, pinned)
                .onSuccess { _events.tryEmit(if (pinned) "Message pinned" else "Message unpinned") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Pin failed")) }
        }
    }

    fun deleteMessage(memberUid: String, messageId: String) {
        viewModelScope.launch {
            communityRepo.deleteMessage(memberUid, messageId)
                .onSuccess { _events.tryEmit("Message deleted") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Delete failed")) }
        }
    }

    fun broadcastMessage(
        sender: UserProfile,
        members: List<UserProfile>,
        text: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val clean = text.trim()
            if (clean.isBlank()) {
                _events.tryEmit("Enter a broadcast message")
                return@launch
            }
            var count = 0
            members.filter { it.uid != sender.uid }.take(25).forEach { member ->
                val res = communityRepo.sendMessage(
                    targetMemberUid = member.uid,
                    targetMemberCode = member.memberCode,
                    targetMemberName = member.fullName,
                    targetMemberPhoto = member.photoUrl,
                    sender = sender,
                    senderIsAdmin = true,
                    text = "[Broadcast] $clean",
                    attachmentType = AttachmentType.NONE,
                    attachmentName = null,
                    attachmentData = null,
                    replyTo = null,
                    existingConversation = null
                )
                if (res.isSuccess) count++
            }
            _events.tryEmit("Broadcast sent to $count member(s)")
            onDone()
        }
    }
}

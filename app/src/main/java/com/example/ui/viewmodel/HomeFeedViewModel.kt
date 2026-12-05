package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PostComment
import com.example.data.model.PostLike
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.example.data.repository.FeedRepository
import com.example.data.repository.ThemePreferences
import com.example.data.repository.extractFirestoreMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeFeedViewModel(
    private val feedRepo: FeedRepository,
    private val themePreferences: ThemePreferences,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    val posts: StateFlow<UiState<List<SocialPost>>> = feedRepo.observePosts()
        .asUiState("Failed to load social feed")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    val savedPostIds: StateFlow<UiState<Set<String>>> = feedRepo.observeSavedPostIds(currentUserId)
        .asUiState("Failed to load bookmarks")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptySet()))

    val postDraft: StateFlow<String> = themePreferences.postDraft
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), "")

    private val _selectedPostIdForDetail = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activePostComments: StateFlow<UiState<List<PostComment>>> = _selectedPostIdForDetail
        .flatMapLatest { postId ->
            if (postId == null) flowOf(UiState.Success(emptyList()))
            else feedRepo.observePostComments(postId).asUiState("Failed to load comments")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val activePostLikes: StateFlow<UiState<List<PostLike>>> = _selectedPostIdForDetail
        .flatMapLatest { postId ->
            if (postId == null) flowOf(UiState.Success(emptyList()))
            else feedRepo.observePostLikes(postId).asUiState("Failed to load likes")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    fun selectPostForComments(postId: String?) {
        _selectedPostIdForDetail.value = postId
    }

    fun observePostLikedFlow(postId: String) = feedRepo.observePostLikes(postId).catch { emit(emptyList()) }

    fun saveDraft(text: String) {
        viewModelScope.launch { themePreferences.savePostDraft(text) }
    }

    fun createPost(author: UserProfile, text: String, images: List<String>, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = feedRepo.createPost(author, text, images)
            _isSubmitting.value = false
            res.onSuccess {
                themePreferences.savePostDraft("")
                _events.tryEmit("Post published")
                onSuccess()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Could not publish post"))
            }
        }
    }

    fun editPost(postId: String, text: String, images: List<String>, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = feedRepo.editPost(postId, text, images)
            _isSubmitting.value = false
            res.onSuccess {
                _events.tryEmit("Post updated")
                onSuccess()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Could not update post"))
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            feedRepo.deletePost(postId)
                .onSuccess { _events.tryEmit("Post deleted") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not delete post")) }
        }
    }

    fun togglePin(postId: String, pinned: Boolean) {
        viewModelScope.launch {
            feedRepo.togglePinPost(postId, pinned)
                .onSuccess { _events.tryEmit(if (pinned) "Post pinned" else "Post unpinned") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Failed to update pin")) }
        }
    }

    fun toggleLike(post: SocialPost, user: UserProfile, currentlyLiked: Boolean) {
        viewModelScope.launch {
            feedRepo.toggleLike(post, user, currentlyLiked)
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Like failed")) }
        }
    }

    fun toggleBookmark(postId: String, currentlySaved: Boolean) {
        viewModelScope.launch {
            feedRepo.toggleSavePost(currentUserId, postId, currentlySaved)
                .onSuccess { _events.tryEmit(if (currentlySaved) "Removed from saved" else "Post saved") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Bookmark failed")) }
        }
    }

    fun addComment(post: SocialPost, author: UserProfile, text: String, parentCommentId: String? = null, replyToName: String? = null) {
        viewModelScope.launch {
            feedRepo.addComment(post, author, text, parentCommentId, replyToName)
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not post comment")) }
        }
    }

    fun editComment(postId: String, commentId: String, newText: String) {
        viewModelScope.launch {
            feedRepo.editComment(postId, commentId, newText)
                .onSuccess { _events.tryEmit("Comment updated") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Edit failed")) }
        }
    }

    fun deleteComment(post: SocialPost, commentId: String) {
        viewModelScope.launch {
            feedRepo.deleteComment(post, commentId)
                .onSuccess { _events.tryEmit("Comment removed") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Delete failed")) }
        }
    }

    fun reportPost(post: SocialPost, reporter: UserProfile, reason: String) {
        viewModelScope.launch {
            feedRepo.reportPost(post, reporter, reason)
                .onSuccess { _events.tryEmit("Post reported for moderation review") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Report failed")) }
        }
    }
}

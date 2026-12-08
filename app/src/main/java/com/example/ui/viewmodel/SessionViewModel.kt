package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiDirectRestClient
import com.example.data.model.Announcement
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.LiveUpdateUiState
import com.example.data.model.SupportTicket
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.example.data.repository.PasswordCryptoHelper
import com.example.data.repository.ThemePreferences
import com.example.data.repository.UserAndSettingsRepository
import com.example.data.repository.extractFirestoreMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(
    private val userRepo: UserAndSettingsRepository,
    private val themePreferences: ThemePreferences,
    private val currentUserId: String,
    private val isAdminPortal: Boolean
) : ViewModel() {

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val isDarkModeOverride: StateFlow<Boolean?> = themePreferences.isDarkModeOverride
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), null)

    val appliedLiveBundleVersion: StateFlow<Int> = themePreferences.appliedLiveBundleVersion
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), 1)

    private val _liveUpdateUiState = MutableStateFlow<LiveUpdateUiState>(LiveUpdateUiState.Idle)
    val liveUpdateUiState: StateFlow<LiveUpdateUiState> = _liveUpdateUiState.asStateFlow()

    val appSettings: StateFlow<UiState<AppSettings>> = userRepo.observeAppSettings()
        .asUiState("Failed to load app settings")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    init {
        viewModelScope.launch {
            themePreferences.savedGeminiApiKey.collect { localKey ->
                if (localKey.isNotBlank()) {
                    GeminiDirectRestClient.updateRuntimeApiKey(localKey)
                }
            }
        }
        viewModelScope.launch {
            appSettings.collect { state ->
                val cloudKey = (state as? UiState.Success)?.data?.geminiApiKey?.trim().orEmpty()
                if (cloudKey.isNotBlank()) {
                    GeminiDirectRestClient.updateRuntimeApiKey(cloudKey)
                    themePreferences.setSavedGeminiApiKey(cloudKey)
                }
            }
        }
    }

    val myProfile: StateFlow<UiState<UserProfile?>> = userRepo.observeMyProfile(currentUserId)
        .asUiState("Failed to load member profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    val notifications: StateFlow<UiState<List<AppNotification>>> = userRepo.observeNotifications(currentUserId)
        .asUiState("Failed to load notifications")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    val announcements: StateFlow<UiState<List<Announcement>>> = userRepo.observeAnnouncements()
        .asUiState("Failed to load announcements")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val mySupportTickets: StateFlow<UiState<List<SupportTicket>>> = myProfile
        .flatMapLatest { state ->
            when (state) {
                is UiState.Success -> {
                    val profile = state.data
                    if (profile == null) flowOf(UiState.Success(emptyList()))
                    else userRepo.observeSupportTickets(currentUserId, isAdminPortal && profile.isAdminUser)
                        .asUiState("Failed to load support tickets")
                }
                is UiState.Loading -> flowOf(UiState.Loading)
                is UiState.Error -> flowOf(UiState.Error(state.message))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    private val _busy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busy

    fun setThemeMode(darkMode: Boolean?) {
        viewModelScope.launch { themePreferences.setThemeMode(darkMode) }
    }

    fun runLiveInAppUpdate(targetBundleVersion: Int) {
        if (_liveUpdateUiState.value is LiveUpdateUiState.Syncing) return
        viewModelScope.launch {
            _liveUpdateUiState.value = LiveUpdateUiState.Syncing(
                progress = 0.1f,
                activeStepIndex = 0,
                completedSteps = emptySet(),
                statusMessage = "Live update shuru ho raha hai..."
            )
            val result = userRepo.executeLiveBundleSync { progress, stepIdx, completed, message ->
                _liveUpdateUiState.value = LiveUpdateUiState.Syncing(
                    progress = progress,
                    activeStepIndex = stepIdx,
                    completedSteps = completed,
                    statusMessage = message
                )
            }
            result.onSuccess { fresh ->
                val resolvedVersion = maxOf(fresh.liveBundleVersion, targetBundleVersion).coerceAtLeast(1)
                delay(280L)
                themePreferences.setAppliedLiveBundleVersion(resolvedVersion)
                val activeCards = fresh.parsedLiveHomeCards.count { it.active }
                val summary = if (activeCards > 0) {
                    "Live v$resolvedVersion apply ho gaya! $activeCards live offers/cards aur saare naye rules update ho gaye."
                } else {
                    "Live v$resolvedVersion successfully apply ho gaya! Saare naye tasks, rules aur settings live hain."
                }
                _liveUpdateUiState.value = LiveUpdateUiState.Completed(
                    bundleVersion = resolvedVersion,
                    summary = summary
                )
            }.onFailure { err ->
                _liveUpdateUiState.value = LiveUpdateUiState.Error(
                    extractFirestoreMessage(err, "Internet ya server error — dobara try karein.")
                )
            }
        }
    }

    fun resetLiveUpdateState() {
        _liveUpdateUiState.value = LiveUpdateUiState.Idle
    }

    fun updateAdminPortalCredentials(
        newIdentifier: String,
        newPassword: String,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val cleanId = PasswordCryptoHelper.normalizeIdentifier(newIdentifier)
        if (cleanId.length < 3) {
            onError("Enter at least 3 characters for Admin username or mobile number")
            return
        }
        if (newPassword.length < 6) {
            onError("Admin password must be at least 6 characters")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = userRepo.updateAdminCredentials(cleanId, newPassword)
            _busy.value = false
            res.onSuccess {
                _snackbarEvents.tryEmit("Admin login credentials updated!")
                onSuccess()
            }.onFailure {
                val msg = extractFirestoreMessage(it, "Could not update Admin credentials")
                _snackbarEvents.tryEmit(msg)
                onError(msg)
            }
        }
    }

    fun updateProfile(
        fullName: String,
        username: String,
        photoUrl: String?,
        notifyPosts: Boolean,
        notifyWork: Boolean,
        notifyWallet: Boolean
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = userRepo.updateMyProfile(
                fullName, username, photoUrl, notifyPosts, notifyWork, notifyWallet
            )
            _busy.value = false
            res.onSuccess { _snackbarEvents.tryEmit("Profile settings saved") }
                .onFailure { _snackbarEvents.tryEmit(extractFirestoreMessage(it, "Update failed")) }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { userRepo.markNotificationRead(id) }
    }

    fun clearAllNotifications() {
        viewModelScope.launch {
            userRepo.clearMyNotifications(currentUserId)
                .onSuccess { _snackbarEvents.tryEmit("Notifications cleared") }
                .onFailure { _snackbarEvents.tryEmit(extractFirestoreMessage(it, "Failed to clear notifications")) }
        }
    }

    fun createSupportTicket(
        profile: UserProfile,
        category: String,
        description: String,
        screenshot: String?
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = userRepo.createSupportTicket(profile, category, description, screenshot)
            _busy.value = false
            res.onSuccess { _snackbarEvents.tryEmit("Support ticket submitted (2h target reply)") }
                .onFailure { _snackbarEvents.tryEmit(extractFirestoreMessage(it, "Could not submit ticket")) }
        }
    }

    fun reopenOrRateTicket(ticketId: String, status: TicketStatus, rating: Long) {
        viewModelScope.launch {
            userRepo.reopenOrRateTicket(ticketId, status, rating)
                .onSuccess { _snackbarEvents.tryEmit("Ticket updated") }
                .onFailure { _snackbarEvents.tryEmit(extractFirestoreMessage(it, "Failed to update ticket")) }
        }
    }

    fun emitMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }
}

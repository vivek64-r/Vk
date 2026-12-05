package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminCredential
import com.example.data.model.Announcement
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.PrivateCredential
import com.example.data.model.SupportTicket
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.example.data.repository.PasswordCryptoHelper
import com.example.data.repository.ThemePreferences
import com.example.data.repository.UserAndSettingsRepository
import com.example.data.repository.extractFirestoreMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppPortalMode { USER, ADMIN }

class SessionViewModel(
    private val userRepo: UserAndSettingsRepository,
    private val themePreferences: ThemePreferences,
    private val currentUserId: String
) : ViewModel() {

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val isDarkModeOverride: StateFlow<Boolean?> = themePreferences.isDarkModeOverride
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), null)

    val appSettings: StateFlow<UiState<AppSettings>> = userRepo.observeAppSettings()
        .asUiState("Failed to load app settings")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    val myProfile: StateFlow<UiState<UserProfile?>> = userRepo.observeMyProfile(currentUserId)
        .asUiState("Failed to load member profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    val myCredentials: StateFlow<UiState<PrivateCredential?>> = userRepo.observeMySecurityCredentials(currentUserId)
        .asUiState("Failed to load credentials")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val myAdminCredentials: StateFlow<UiState<AdminCredential?>> = myProfile
        .flatMapLatest { state ->
            when (state) {
                is UiState.Success -> {
                    val profile = state.data
                    if (profile?.isAdminUser == true) {
                        userRepo.observeMyAdminCredentials(currentUserId)
                            .asUiState("Failed to load admin credentials")
                    } else {
                        flowOf(UiState.Success(null))
                    }
                }
                is UiState.Loading -> flowOf(UiState.Loading)
                is UiState.Error -> flowOf(UiState.Success(null))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked

    private val _portalMode = MutableStateFlow(AppPortalMode.USER)
    val portalMode: StateFlow<AppPortalMode> = _portalMode

    private val _adminSetupSkipped = MutableStateFlow(false)
    val adminSetupSkipped: StateFlow<Boolean> = _adminSetupSkipped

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
                    else userRepo.observeSupportTickets(currentUserId, profile.isAdminUser)
                        .asUiState("Failed to load support tickets")
                }
                is UiState.Loading -> flowOf(UiState.Loading)
                is UiState.Error -> flowOf(UiState.Error(state.message))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    private val _busy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busy

    init {
        viewModelScope.launch {
            userRepo.bootstrapAdminIfEligible()
            userRepo.recordLoginDevice()
        }
    }

    fun setThemeMode(darkMode: Boolean?) {
        viewModelScope.launch { themePreferences.setThemeMode(darkMode) }
    }

    fun registerProfile(
        fullName: String,
        phoneNumber: String,
        password: String,
        requireApproval: Boolean
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = userRepo.registerMemberProfile(fullName, phoneNumber, password, requireApproval)
            _busy.value = false
            res.onSuccess {
                _portalMode.value = AppPortalMode.USER
                _isVaultUnlocked.value = true
                _snackbarEvents.tryEmit("Welcome to yteem — build luxury life!")
            }.onFailure {
                _snackbarEvents.tryEmit(extractFirestoreMessage(it, "Registration failed"))
            }
        }
    }

    fun setupPhoneAndPassword(
        phoneNumber: String,
        password: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = userRepo.saveSecurityCredentials(phoneNumber, password)
            _busy.value = false
            res.onSuccess {
                _portalMode.value = AppPortalMode.USER
                _isVaultUnlocked.value = true
                _snackbarEvents.tryEmit("Login credentials saved!")
            }.onFailure {
                onError(extractFirestoreMessage(it, "Could not save credentials"))
            }
        }
    }

    fun setupAdminPortalCredentials(
        adminIdentifier: String,
        password: String,
        memberPhone: String?,
        memberUsername: String?,
        openAdminPortalOnSuccess: Boolean = true,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val cleanId = PasswordCryptoHelper.normalizeIdentifier(adminIdentifier)
        if (cleanId.length < 3) {
            onError("Enter at least 3 characters for Admin username or mobile number")
            return
        }
        if (password.length < 6) {
            onError("Admin password must be at least 6 characters")
            return
        }
        val conflictsWithMember = (!memberPhone.isNullOrBlank() && PasswordCryptoHelper.identifiersMatch(cleanId, memberPhone)) ||
            (!memberUsername.isNullOrBlank() && cleanId.equals(memberUsername.trim(), ignoreCase = true))
        if (conflictsWithMember) {
            onError("Admin username/mobile must be different from your regular user mobile/username.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = userRepo.saveAdminCredentials(cleanId, password)
            _busy.value = false
            res.onSuccess {
                if (openAdminPortalOnSuccess) {
                    _portalMode.value = AppPortalMode.ADMIN
                    _isVaultUnlocked.value = true
                }
                _snackbarEvents.tryEmit("Separate Admin login saved!")
                onSuccess()
            }.onFailure {
                val msg = extractFirestoreMessage(it, "Could not save Admin credentials")
                _snackbarEvents.tryEmit(msg)
                onError(msg)
            }
        }
    }

    fun skipAdminSetupForUserApp() {
        _adminSetupSkipped.value = true
        _portalMode.value = AppPortalMode.USER
    }

    fun loginWithIdentifierAndPassword(
        identifier: String,
        password: String,
        profile: UserProfile,
        storedCred: PrivateCredential?,
        storedAdminCred: AdminCredential?,
        onError: (String) -> Unit
    ) {
        val cleanInput = identifier.trim()
        if (cleanInput.length < 3) {
            onError("Enter your username or mobile number")
            return
        }
        if (password.isEmpty()) {
            onError("Enter your password")
            return
        }

        val matchesAdmin = profile.isAdminUser &&
            storedAdminCred != null &&
            PasswordCryptoHelper.identifiersMatch(cleanInput, storedAdminCred.adminIdentifier) &&
            PasswordCryptoHelper.verifyPassword(password, storedAdminCred.passwordHash)

        if (matchesAdmin) {
            _portalMode.value = AppPortalMode.ADMIN
            _isVaultUnlocked.value = true
            _snackbarEvents.tryEmit("Welcome to Admin Command Center")
            return
        }

        if (storedCred == null) {
            onError("No account credentials found. Please set up your login details first.")
            return
        }

        val matchesMemberId = PasswordCryptoHelper.identifiersMatch(cleanInput, storedCred.phoneNumber) ||
            (profile.username.isNotBlank() && cleanInput.equals(profile.username.trim(), ignoreCase = true))

        if (!matchesMemberId || !PasswordCryptoHelper.verifyPassword(password, storedCred.passwordHash)) {
            onError("Invalid username/mobile number or password.")
            return
        }

        _portalMode.value = AppPortalMode.USER
        _isVaultUnlocked.value = true
        _snackbarEvents.tryEmit("Logged in to yteem")
    }

    fun lockToLoginScreen() {
        _isVaultUnlocked.value = false
        _portalMode.value = AppPortalMode.USER
        _adminSetupSkipped.value = false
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

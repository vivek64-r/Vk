package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AppSettings
import com.example.data.model.MemberStatus
import com.example.data.model.UserProfile
import com.example.data.repository.AuthHelper
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GlobalSearchSheet
import com.example.ui.components.YutustoreTopBar
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsSheet
import com.example.ui.screens.PendingLoginDraft
import com.example.ui.screens.PendingRegistrationDraft
import com.example.ui.screens.PhonePasswordLoginScreen
import com.example.ui.screens.RegisterProfileScreen
import com.example.ui.screens.StatusLockScreen
import com.example.ui.screens.SupportCenterSheet
import com.example.ui.screens.WalletProfileScreen
import com.example.ui.screens.WorkScreen
import com.example.ui.screens.YteemSplashScreen
import com.example.ui.theme.YutustoreConnectTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.AppContainer
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.HomeFeedViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.WalletViewModel
import com.example.ui.viewmodel.WorkViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private data class MainTabItem(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val MAIN_TABS = listOf(
    MainTabItem(0, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    MainTabItem(1, "Community", Icons.Filled.Forum, Icons.Outlined.Forum, "nav_community"),
    MainTabItem(2, "Work", Icons.Filled.Work, Icons.Outlined.WorkOutline, "nav_work"),
    MainTabItem(3, "Wallet", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallet")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer(applicationContext)
        setContent {
            YutustoreConnectRoot(container = container)
        }
    }
}

@Composable
private fun YutustoreConnectRoot(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var isSigningOut by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            if (!isSigningOut) {
                currentUser = auth.currentUser
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val darkOverride by container.themePreferences.isDarkModeOverride
        .collectAsStateWithLifecycle(initialValue = null)
    val darkTheme = darkOverride ?: isSystemInDarkTheme()
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var pendingDraft by remember { mutableStateOf<PendingRegistrationDraft?>(null) }
    var pendingLoginDraft by remember { mutableStateOf<PendingLoginDraft?>(null) }

    YutustoreConnectTheme(darkTheme = darkTheme) {
        val user = if (isSigningOut) null else currentUser
        when {
            showSplash -> {
                YteemSplashScreen(onFinished = { showSplash = false })
            }
            user == null -> {
                AuthScreen(
                    onDraftUpdated = { pendingDraft = it },
                    onLoginDraftUpdated = { pendingLoginDraft = it },
                    onAuthSuccess = {
                        isSigningOut = false
                        currentUser = Firebase.auth.currentUser
                    }
                )
            }
            else -> {
                key(user.uid) {
                    AuthenticatedAppShell(
                        uid = user.uid,
                        container = container,
                        isDarkModeOverride = darkOverride,
                        pendingDraft = pendingDraft,
                        onClearDraft = { pendingDraft = null },
                        pendingLoginDraft = pendingLoginDraft,
                        onClearLoginDraft = { pendingLoginDraft = null },
                        onSignOut = {
                            isSigningOut = true
                            currentUser = null
                            pendingDraft = null
                            pendingLoginDraft = null
                            AuthHelper.signOut(credentialManager, scope) {
                                isSigningOut = false
                                currentUser = null
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    uid: String,
    container: AppContainer,
    isDarkModeOverride: Boolean?,
    pendingDraft: PendingRegistrationDraft?,
    onClearDraft: () -> Unit,
    pendingLoginDraft: PendingLoginDraft?,
    onClearLoginDraft: () -> Unit,
    onSignOut: () -> Unit
) {
    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_$uid",
        factory = viewModelFactory {
            initializer { SessionViewModel(container.userRepo, container.themePreferences, uid) }
        }
    )
    val feedViewModel: HomeFeedViewModel = viewModel(
        key = "feed_$uid",
        factory = viewModelFactory {
            initializer { HomeFeedViewModel(container.feedRepo, container.themePreferences, uid) }
        }
    )
    val communityViewModel: CommunityViewModel = viewModel(
        key = "community_$uid",
        factory = viewModelFactory {
            initializer { CommunityViewModel(container.communityRepo, container.userRepo, uid) }
        }
    )
    val workViewModel: WorkViewModel = viewModel(
        key = "work_$uid",
        factory = viewModelFactory {
            initializer { WorkViewModel(container.workRepo, uid) }
        }
    )
    val walletViewModel: WalletViewModel = viewModel(
        key = "wallet_$uid",
        factory = viewModelFactory {
            initializer { WalletViewModel(container.walletRepo, uid) }
        }
    )
    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_$uid",
        factory = viewModelFactory {
            initializer { AdminViewModel(container.userRepo, container.feedRepo) }
        }
    )

    val settingsState by sessionViewModel.appSettings.collectAsStateWithLifecycle()
    val profileState by sessionViewModel.myProfile.collectAsStateWithLifecycle()
    val credentialsState by sessionViewModel.myCredentials.collectAsStateWithLifecycle()
    val isVaultUnlocked by sessionViewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val notificationsState by sessionViewModel.notifications.collectAsStateWithLifecycle()
    val announcementsState by sessionViewModel.announcements.collectAsStateWithLifecycle()
    val ticketsState by sessionViewModel.mySupportTickets.collectAsStateWithLifecycle()
    val isSessionBusy by sessionViewModel.isBusy.collectAsStateWithLifecycle()

    val settings = (settingsState as? UiState.Success)?.data ?: AppSettings()

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyStateView("Unable to load profile", pState.message)
            }
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                RegisterProfileScreen(
                    settings = settings,
                    isBusy = isSessionBusy,
                    initialDraft = pendingDraft,
                    onRegister = { fullName, phoneNumber, password ->
                        onClearDraft()
                        sessionViewModel.registerProfile(
                            fullName = fullName,
                            phoneNumber = phoneNumber,
                            password = password,
                            requireApproval = settings.requireAdminApproval
                        )
                    },
                    onSignOut = onSignOut
                )
            } else {
                LaunchedEffect(profile.isAdminUser) {
                    communityViewModel.configureRole(profile.isAdminUser)
                    workViewModel.configureRole(profile.isAdminUser)
                    walletViewModel.configureRole(profile.isAdminUser)
                    adminViewModel.configureRole(profile.isAdminUser)
                }

                if (!isVaultUnlocked) {
                    when (val credState = credentialsState) {
                        is UiState.Loading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is UiState.Error -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                EmptyStateView("Unable to verify login", credState.message)
                            }
                        }
                        is UiState.Success -> {
                            PhonePasswordLoginScreen(
                                profile = profile,
                                storedCred = credState.data,
                                isBusy = isSessionBusy,
                                initialLoginDraft = pendingLoginDraft,
                                onConsumeLoginDraft = onClearLoginDraft,
                                onLogin = { phone, password, onErr ->
                                    sessionViewModel.loginWithPhoneAndPassword(
                                        phoneNumber = phone,
                                        password = password,
                                        storedCred = credState.data,
                                        onError = onErr
                                    )
                                },
                                onSetupCredentials = { phone, password, onErr ->
                                    sessionViewModel.setupPhoneAndPassword(
                                        phoneNumber = phone,
                                        password = password,
                                        onError = onErr
                                    )
                                },
                                onSignOut = onSignOut
                            )
                        }
                    }
                } else {
                    when {
                        settings.maintenanceMode && !profile.isAdminUser -> {
                            StatusLockScreen(
                                title = "Maintenance in Progress",
                                message = "yteem is undergoing scheduled maintenance. Please check back shortly.",
                                isMaintenance = true,
                                onSignOut = { sessionViewModel.lockToLoginScreen() }
                            )
                        }
                        profile.statusEnum == MemberStatus.PENDING && !profile.isAdminUser -> {
                            StatusLockScreen(
                                title = "Approval Pending",
                                message = "Welcome ${profile.fullName} (${profile.memberCode}). Your account is awaiting Admin approval.",
                                onSignOut = { sessionViewModel.lockToLoginScreen() }
                            )
                        }
                        profile.statusEnum == MemberStatus.BLOCKED && !profile.isAdminUser -> {
                            StatusLockScreen(
                                title = "Account Blocked",
                                message = "Your access to yteem has been restricted by Admin. Please contact support.",
                                isBlocked = true,
                                onSignOut = { sessionViewModel.lockToLoginScreen() }
                            )
                        }
                        else -> {
                            ActiveWorkspaceShell(
                                profile = profile,
                                settings = settings,
                                isDarkModeOverride = isDarkModeOverride,
                                notifications = (notificationsState as? UiState.Success)?.data ?: emptyList(),
                                announcements = (announcementsState as? UiState.Success)?.data ?: emptyList(),
                                supportTickets = (ticketsState as? UiState.Success)?.data ?: emptyList(),
                                sessionViewModel = sessionViewModel,
                                feedViewModel = feedViewModel,
                                communityViewModel = communityViewModel,
                                workViewModel = workViewModel,
                                walletViewModel = walletViewModel,
                                adminViewModel = adminViewModel,
                                onSignOut = { sessionViewModel.lockToLoginScreen() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveWorkspaceShell(
    profile: UserProfile,
    settings: AppSettings,
    isDarkModeOverride: Boolean?,
    notifications: List<com.example.data.model.AppNotification>,
    announcements: List<com.example.data.model.Announcement>,
    supportTickets: List<com.example.data.model.SupportTicket>,
    sessionViewModel: SessionViewModel,
    feedViewModel: HomeFeedViewModel,
    communityViewModel: CommunityViewModel,
    workViewModel: WorkViewModel,
    walletViewModel: WalletViewModel,
    adminViewModel: AdminViewModel,
    onSignOut: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(sessionViewModel, feedViewModel, communityViewModel, workViewModel, walletViewModel, adminViewModel) {
        launch { sessionViewModel.snackbarEvents.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { feedViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { communityViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { workViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { walletViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { adminViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAdminPanel by rememberSaveable { mutableStateOf(false) }
    var showCreatePostSheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showSupportSheet by remember { mutableStateOf(false) }
    var chatTargetMemberUid by remember { mutableStateOf<String?>(null) }

    val allMembersState by adminViewModel.allMembers.collectAsStateWithLifecycle()
    val allMembers = (allMembersState as? UiState.Success)?.data ?: emptyList()

    val myConvState by communityViewModel.myConversation.collectAsStateWithLifecycle()
    val allConvsState by communityViewModel.allConversations.collectAsStateWithLifecycle()
    val unreadMessagesCount = if (profile.isAdminUser) {
        ((allConvsState as? UiState.Success)?.data ?: emptyList()).sumOf { it.unreadByAdmin }.toInt()
    } else {
        ((myConvState as? UiState.Success)?.data?.unreadByMember ?: 0L).toInt()
    }
    val unreadNotificationsCount = notifications.count { !it.read }

    if (showAdminPanel && profile.isAdminUser) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                AdminPanelScreen(
                    adminActor = profile,
                    settings = settings,
                    supportTickets = supportTickets,
                    adminViewModel = adminViewModel,
                    feedViewModel = feedViewModel,
                    workViewModel = workViewModel,
                    walletViewModel = walletViewModel,
                    onMessageMember = { uid ->
                        chatTargetMemberUid = uid
                        showAdminPanel = false
                        selectedTab = 1
                    },
                    onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                    onClose = { showAdminPanel = false }
                )
            }
        }
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedWidth = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    YutustoreTopBar(
                        appName = settings.appName,
                        profile = profile,
                        unreadNotifications = unreadNotificationsCount,
                        showCreatePost = selectedTab == 0 && profile.canPost && settings.allowPosting,
                        onCreatePostClick = { showCreatePostSheet = true },
                        onSearchClick = { showSearchSheet = true },
                        onNotificationsClick = { showNotificationsSheet = true },
                        onAdminPanelClick = { showAdminPanel = true },
                        onAvatarClick = { selectedTab = 3 }
                    )
                },
                bottomBar = {
                    if (!isExpandedWidth) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            MAIN_TABS.forEach { tab ->
                                val selected = selectedTab == tab.index
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectedTab = tab.index },
                                    icon = {
                                        if (tab.index == 1 && unreadMessagesCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                                                        Text("$unreadMessagesCount", color = Color.White)
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (isExpandedWidth) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight().statusBarsPadding(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            MAIN_TABS.forEach { tab ->
                                val selected = selectedTab == tab.index
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = tab.index },
                                    icon = {
                                        if (tab.index == 1 && unreadMessagesCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                                                        Text("$unreadMessagesCount", color = Color.White)
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                profile = profile,
                                settings = settings,
                                announcements = announcements,
                                feedViewModel = feedViewModel,
                                showCreateSheet = showCreatePostSheet,
                                onDismissCreateSheet = { showCreatePostSheet = false },
                                onOpenCreateSheet = { showCreatePostSheet = true },
                                onOpenAdminPanel = { showAdminPanel = true },
                                onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                            1 -> CommunityScreen(
                                profile = profile,
                                allMembers = allMembers,
                                communityViewModel = communityViewModel,
                                isExpandedWidth = isExpandedWidth,
                                initialTargetMemberUid = chatTargetMemberUid,
                                onConsumeInitialTarget = { chatTargetMemberUid = null }
                            )
                            2 -> WorkScreen(
                                profile = profile,
                                workViewModel = workViewModel,
                                onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                            else -> WalletProfileScreen(
                                profile = profile,
                                settings = settings,
                                isDarkModeOverride = isDarkModeOverride,
                                sessionViewModel = sessionViewModel,
                                walletViewModel = walletViewModel,
                                onOpenSupport = { showSupportSheet = true },
                                onSignOut = onSignOut,
                                onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        NotificationsSheet(
            notifications = notifications,
            onMarkRead = { sessionViewModel.markNotificationRead(it) },
            onClearAll = { sessionViewModel.clearAllNotifications() },
            onDismiss = { showNotificationsSheet = false }
        )
    }

    if (showSearchSheet) {
        val postsState by feedViewModel.posts.collectAsStateWithLifecycle()
        val tasksState by workViewModel.tasks.collectAsStateWithLifecycle()
        val creatorsState by workViewModel.creators.collectAsStateWithLifecycle()
        val txState by walletViewModel.transactions.collectAsStateWithLifecycle()
        GlobalSearchSheet(
            posts = (postsState as? UiState.Success)?.data ?: emptyList(),
            tasks = (tasksState as? UiState.Success)?.data ?: emptyList(),
            creators = (creatorsState as? UiState.Success)?.data ?: emptyList(),
            transactions = (txState as? UiState.Success)?.data ?: emptyList(),
            tickets = supportTickets,
            onDismiss = { showSearchSheet = false },
            onJumpToTab = { tab -> selectedTab = tab }
        )
    }

    if (showSupportSheet) {
        SupportCenterSheet(
            profile = profile,
            tickets = supportTickets,
            targetReplyHours = settings.supportReplyTargetHours,
            onCreateTicket = { cat, desc, screenshot ->
                sessionViewModel.createSupportTicket(profile, cat, desc, screenshot)
            },
            onReopenOrRate = { id, st, rating ->
                sessionViewModel.reopenOrRateTicket(id, st, rating)
            },
            onDismiss = { showSupportSheet = false }
        )
    }
}

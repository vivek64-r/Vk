package com.example

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AppSettings
import com.example.data.model.AppUpdateEvaluator
import com.example.data.model.LiveUpdateDecision
import com.example.data.model.LiveUpdateEvaluator
import com.example.data.model.LiveUpdateUiState
import com.example.data.model.MemberStatus
import com.example.data.model.UserProfile
import com.example.data.repository.SupabaseSession
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GlobalSearchSheet
import com.example.ui.components.InAppUpdateOverlayDialog
import com.example.ui.components.LiveBundleUpdateDialog
import com.example.ui.components.YutustoreTopBar
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BossCommunicationCenterScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsSheet
import com.example.ui.screens.StatusLockScreen
import com.example.ui.screens.SupportCenterSheet
import com.example.ui.screens.WalletProfileScreen
import com.example.ui.screens.WorkScreen
import com.example.ui.screens.YteemSplashScreen
import com.example.ui.theme.YutustoreConnectTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.AppContainer
import com.example.ui.viewmodel.BossControlViewModel
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.HomeFeedViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.WalletViewModel
import com.example.ui.viewmodel.WorkViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.example.ai.configureAppCheck
import com.example.notifications.BroadcastNotificationManager
import com.example.ui.components.ColorfulNavTabIcon
import com.example.ui.components.YteemIconGradients
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.VipCyan
import com.example.ui.theme.VipMagenta
import com.example.ui.theme.VipViolet
import kotlinx.coroutines.delay

private data class MainTabItem(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val accentColor: Color,
    val gradientColors: List<Color>,
    val testTag: String
)

private val MAIN_TABS = listOf(
    MainTabItem(0, "Tasks", Icons.Filled.RocketLaunch, Icons.Outlined.RocketLaunch, VipViolet, YteemIconGradients.TasksVioletGold, "nav_work"),
    MainTabItem(1, "Feed", Icons.Filled.Explore, Icons.Outlined.Explore, VipMagenta, YteemIconGradients.FeedMagentaSunset, "nav_home"),
    MainTabItem(2, "Chat", Icons.Filled.Forum, Icons.Outlined.Forum, VipCyan, YteemIconGradients.ChatCyanBlue, "nav_community"),
    MainTabItem(3, "Wallet", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, StatusSuccess, YteemIconGradients.WalletEmeraldGold, "nav_wallet")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check before any UI, ViewModel, or Firebase operations
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        BroadcastNotificationManager.ensureNotificationChannel(applicationContext)
        BroadcastNotificationManager.schedulePeriodicBackgroundSync(applicationContext)
        val container = AppContainer.getInstance(applicationContext)
        setContent {
            YutustoreConnectRoot(container = container)
        }
    }
}

@Composable
private fun YutustoreConnectRoot(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by container.sessionStore.sessionFlow.collectAsStateWithLifecycle()
    val isSessionLoaded by container.sessionStore.isLoaded.collectAsStateWithLifecycle()
    val darkOverride by container.themePreferences.isDarkModeOverride
        .collectAsStateWithLifecycle(initialValue = null)
    val darkTheme = darkOverride ?: isSystemInDarkTheme()
    var showSplash by rememberSaveable { mutableStateOf(true) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(showSplash) {
        if (!showSplash && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!BroadcastNotificationManager.canPostNotifications(context)) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Live public Broadcast watcher — delivers Admin Push Notifications to EVERY installed device
    LaunchedEffect(Unit) {
        while (true) {
            BroadcastNotificationManager.fetchAndDeliverPublicBroadcasts(context.applicationContext)
            delay(12_000L)
        }
    }

    LaunchedEffect(isSessionLoaded) {
        if (isSessionLoaded && container.sessionStore.currentSession() != null) {
            container.userRepo.validateStoredSession()
        }
    }

    YutustoreConnectTheme(darkTheme = darkTheme) {
        when {
            showSplash -> {
                YteemSplashScreen(onFinished = { showSplash = false })
            }
            !isSessionLoaded -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            session == null -> {
                AuthScreen(
                    onRegister = { fullName, phone, pass ->
                        container.userRepo.register(fullName, phone, pass)
                    },
                    onLogin = { identifier, pass ->
                        container.userRepo.login(identifier, pass)
                    }
                )
            }
            else -> {
                val activeSession = session!!
                key(activeSession.uid, activeSession.portalMode) {
                    AuthenticatedAppShell(
                        session = activeSession,
                        container = container,
                        isDarkModeOverride = darkOverride,
                        onSignOut = {
                            scope.launch { container.userRepo.logout() }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    session: SupabaseSession,
    container: AppContainer,
    isDarkModeOverride: Boolean?,
    onSignOut: () -> Unit
) {
    val uid = session.uid
    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_${uid}_${session.portalMode}",
        factory = viewModelFactory {
            initializer {
                SessionViewModel(
                    userRepo = container.userRepo,
                    themePreferences = container.themePreferences,
                    currentUserId = uid,
                    isAdminPortal = session.isAdminPortal
                )
            }
        }
    )
    val feedViewModel: HomeFeedViewModel = viewModel(
        key = "feed_${uid}_${session.portalMode}",
        factory = viewModelFactory {
            initializer { HomeFeedViewModel(container.feedRepo, container.themePreferences, uid) }
        }
    )
    val communityViewModel: CommunityViewModel = viewModel(
        key = "community_${uid}_${session.portalMode}",
        factory = viewModelFactory {
            initializer {
                CommunityViewModel(
                    communityRepo = container.communityRepo,
                    bossCommRepo = container.bossCommRepo,
                    bossControlRepo = container.bossControlRepo,
                    yteemHelperAi = container.yteemHelperAi,
                    bossAiAssistant = container.bossAiAssistant,
                    userRepo = container.userRepo,
                    currentUserId = uid
                )
            }
        }
    )
    val workViewModel: WorkViewModel = viewModel(
        key = "work_${uid}_${session.portalMode}",
        factory = viewModelFactory {
            initializer { WorkViewModel(container.workRepo, uid) }
        }
    )
    val walletViewModel: WalletViewModel = viewModel(
        key = "wallet_${uid}_${session.portalMode}",
        factory = viewModelFactory {
            initializer { WalletViewModel(container.walletRepo, uid) }
        }
    )
    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_${uid}_${session.portalMode}",
        factory = viewModelFactory {
            initializer { AdminViewModel(container.userRepo, container.feedRepo, container.themePreferences) }
        }
    )
    val bossControlViewModel: BossControlViewModel = viewModel(
        key = "boss_control_${uid}_${session.portalMode}",
        factory = viewModelFactory {
            initializer {
                BossControlViewModel(
                    controlRepo = container.bossControlRepo,
                    userRepo = container.userRepo,
                    bossAi = container.bossAiAssistant
                )
            }
        }
    )

    val settingsState by sessionViewModel.appSettings.collectAsStateWithLifecycle()
    val profileState by sessionViewModel.myProfile.collectAsStateWithLifecycle()
    val notificationsState by sessionViewModel.notifications.collectAsStateWithLifecycle()
    val announcementsState by sessionViewModel.announcements.collectAsStateWithLifecycle()
    val ticketsState by sessionViewModel.mySupportTickets.collectAsStateWithLifecycle()

    val settings = (settingsState as? UiState.Success)?.data ?: AppSettings()

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    EmptyStateView("Unable to load profile", pState.message)
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = onSignOut) { Text("Back to Login") }
                }
            }
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        EmptyStateView("Session Expired", "Please login again to continue.")
                        Spacer(Modifier.height(16.dp))
                        OutlinedButton(onClick = onSignOut) { Text("Go to Login") }
                    }
                }
            } else {
                val isAdminSession = session.isAdminPortal && profile.isAdminUser
                LaunchedEffect(isAdminSession) {
                    communityViewModel.configureRole(isAdminSession)
                    workViewModel.configureRole(isAdminSession)
                    walletViewModel.configureRole(isAdminSession)
                    adminViewModel.configureRole(isAdminSession)
                    bossControlViewModel.configureAdmin(isAdminSession)
                }

                when {
                    settings.maintenanceMode && !isAdminSession -> {
                        StatusLockScreen(
                            title = "Maintenance in Progress",
                            message = "yteem is undergoing scheduled maintenance. Please check back shortly.",
                            isMaintenance = true,
                            onSignOut = onSignOut
                        )
                    }
                    profile.statusEnum == MemberStatus.PENDING && !isAdminSession -> {
                        StatusLockScreen(
                            title = "Approval Pending",
                            message = "Welcome ${profile.fullName} (${profile.memberCode}). Your account is awaiting approval.",
                            onSignOut = onSignOut
                        )
                    }
                    profile.statusEnum == MemberStatus.BLOCKED && !isAdminSession -> {
                        StatusLockScreen(
                            title = "Account Blocked",
                            message = "Your access to yteem has been restricted. Please contact support.",
                            isBlocked = true,
                            onSignOut = onSignOut
                        )
                    }
                    else -> {
                        ActiveWorkspaceShell(
                            profile = profile,
                            isAdminSession = isAdminSession,
                            currentAdminIdentifier = session.adminIdentifier,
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
                            bossControlViewModel = bossControlViewModel,
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveWorkspaceShell(
    profile: UserProfile,
    isAdminSession: Boolean,
    currentAdminIdentifier: String,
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
    bossControlViewModel: BossControlViewModel,
    onSignOut: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(sessionViewModel, feedViewModel, communityViewModel, workViewModel, walletViewModel, adminViewModel, bossControlViewModel) {
        launch { sessionViewModel.snackbarEvents.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { feedViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { communityViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { workViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { walletViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { adminViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
        launch { bossControlViewModel.events.collectLatest { snackbarHostState.showSnackbar(it) } }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAdminInbox by rememberSaveable { mutableStateOf(false) }
    var showBossCenter by rememberSaveable { mutableStateOf(false) }
    var showCreatePostSheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showSupportSheet by remember { mutableStateOf(false) }
    var chatTargetMemberUid by remember { mutableStateOf<String?>(null) }
    var dismissedUpdateVersionCode by rememberSaveable { mutableStateOf<Int?>(null) }
    var dismissedLiveBundleVersion by rememberSaveable { mutableStateOf<Int?>(null) }

    val appliedLiveBundleVersion by sessionViewModel.appliedLiveBundleVersion.collectAsStateWithLifecycle()
    val liveUpdateUiState by sessionViewModel.liveUpdateUiState.collectAsStateWithLifecycle()

    val allMembersState by adminViewModel.allMembers.collectAsStateWithLifecycle()
    val allMembers = (allMembersState as? UiState.Success)?.data ?: emptyList()

    val myWalletState by walletViewModel.myWallet.collectAsStateWithLifecycle()
    val myWallet = (myWalletState as? UiState.Success)?.data
    val allWalletsState by walletViewModel.allWallets.collectAsStateWithLifecycle()
    val allWallets = (allWalletsState as? UiState.Success)?.data ?: emptyList()
    val mySubmissionsState by workViewModel.submissions.collectAsStateWithLifecycle()
    val mySubmissions = (mySubmissionsState as? UiState.Success)?.data ?: emptyList()
    val myWithdrawalsState by walletViewModel.withdrawals.collectAsStateWithLifecycle()
    val myWithdrawals = (myWithdrawalsState as? UiState.Success)?.data ?: emptyList()

    val myConvState by communityViewModel.myConversation.collectAsStateWithLifecycle()
    val allConvsState by communityViewModel.allConversations.collectAsStateWithLifecycle()
    val allBossRequestsState by communityViewModel.allBossRequests.collectAsStateWithLifecycle()
    val pendingBossRequestsCount = ((allBossRequestsState as? UiState.Success)?.data ?: emptyList())
        .count { !it.statusEnum.isTerminal }

    val unreadMessagesCount = if (isAdminSession) {
        ((allConvsState as? UiState.Success)?.data ?: emptyList()).sumOf { it.unreadByAdmin }.toInt()
    } else {
        ((myConvState as? UiState.Success)?.data?.unreadByMember ?: 0L).toInt()
    }
    val context = LocalContext.current
    val unreadNotificationsCount = notifications.count { !it.read }

    LaunchedEffect(notifications, isAdminSession) {
        if (!isAdminSession && notifications.isNotEmpty()) {
            BroadcastNotificationManager.deliverPersonalNotificationsIfNew(
                context.applicationContext,
                notifications
            )
        }
    }

    if (isAdminSession) {
        if (showAdminInbox) {
            BackHandler {
                showAdminInbox = false
                chatTargetMemberUid = null
            }
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpandedWidth = maxWidth >= 600.dp
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = { Text("Member Inbox") },
                            navigationIcon = {
                                IconButton(onClick = {
                                    showAdminInbox = false
                                    chatTargetMemberUid = null
                                }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to Admin Panel"
                                    )
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        CommunityScreen(
                            profile = profile,
                            isAdminSession = true,
                            allMembers = allMembers,
                            communityViewModel = communityViewModel,
                            isExpandedWidth = isExpandedWidth,
                            settings = settings,
                            submissions = mySubmissions,
                            withdrawals = myWithdrawals,
                            allWallets = allWallets,
                            initialTargetMemberUid = chatTargetMemberUid,
                            onConsumeInitialTarget = { chatTargetMemberUid = null }
                        )
                    }
                }
            }
        } else if (showBossCenter) {
            BackHandler { showBossCenter = false }
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    BossCommunicationCenterScreen(
                        settings = settings,
                        communityViewModel = communityViewModel,
                        onOpenMemberChat = { targetUid ->
                            chatTargetMemberUid = targetUid
                            showBossCenter = false
                            showAdminInbox = true
                        },
                        onBack = { showBossCenter = false }
                    )
                }
            }
        } else {
            BackHandler {
                (context as? Activity)?.moveTaskToBack(true)
            }
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    AdminPanelScreen(
                        adminActor = profile,
                        currentAdminIdentifier = currentAdminIdentifier,
                        unreadInboxCount = unreadMessagesCount,
                        pendingBossRequestsCount = pendingBossRequestsCount,
                        settings = settings,
                        supportTickets = supportTickets,
                        adminViewModel = adminViewModel,
                        feedViewModel = feedViewModel,
                        workViewModel = workViewModel,
                        walletViewModel = walletViewModel,
                        communityViewModel = communityViewModel,
                        bossControlViewModel = bossControlViewModel,
                        onOpenInbox = { showAdminInbox = true },
                        onOpenBossCenter = { showBossCenter = true },
                        onMessageMember = { targetUid ->
                            chatTargetMemberUid = targetUid
                            showAdminInbox = true
                        },
                        onUpdateAdminCredentials = { newId, newPassword, onErr, onSucc ->
                            sessionViewModel.updateAdminPortalCredentials(
                                newIdentifier = newId,
                                newPassword = newPassword,
                                onError = onErr,
                                onSuccess = onSucc
                            )
                        },
                        onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                        onLockOrLogout = onSignOut
                    )
                }
            }
        }
    } else {
        BackHandler {
            if (selectedTab != 0) {
                selectedTab = 0
            } else {
                (context as? Activity)?.moveTaskToBack(true)
            }
        }
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedWidth = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    YutustoreTopBar(
                        appName = settings.appName,
                        profile = profile,
                        unreadNotifications = unreadNotificationsCount,
                        showCreatePost = selectedTab == 1 && profile.canPost && settings.allowPosting,
                        showAdminButton = false,
                        onCreatePostClick = { showCreatePostSheet = true },
                        onSearchClick = { showSearchSheet = true },
                        onNotificationsClick = { showNotificationsSheet = true },
                        onAdminPanelClick = {},
                        onAvatarClick = { selectedTab = 3 }
                    )
                },
                bottomBar = {
                    if (!isExpandedWidth) {
                        Column {
                            HorizontalDivider(
                                thickness = 0.8.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                MAIN_TABS.forEach { tab ->
                                    val selected = selectedTab == tab.index
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { selectedTab = tab.index },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = Color.White,
                                            selectedTextColor = tab.accentColor,
                                            unselectedIconColor = tab.accentColor,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            indicatorColor = Color.Transparent
                                        ),
                                        icon = {
                                            if (tab.index == 2 && unreadMessagesCount > 0) {
                                                BadgedBox(
                                                    badge = {
                                                        Badge(containerColor = VipMagenta) {
                                                            Text("$unreadMessagesCount", color = Color.White)
                                                        }
                                                    }
                                                ) {
                                                    ColorfulNavTabIcon(
                                                        selectedIcon = tab.selectedIcon,
                                                        unselectedIcon = tab.unselectedIcon,
                                                        contentDescription = tab.label,
                                                        selected = selected,
                                                        gradientColors = tab.gradientColors,
                                                        accentColor = tab.accentColor
                                                    )
                                                }
                                            } else {
                                                ColorfulNavTabIcon(
                                                    selectedIcon = tab.selectedIcon,
                                                    unselectedIcon = tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                    selected = selected,
                                                    gradientColors = tab.gradientColors,
                                                    accentColor = tab.accentColor
                                                )
                                            }
                                        },
                                        label = {
                                            Text(
                                                tab.label,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                            )
                                        },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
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
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = tab.accentColor,
                                        unselectedIconColor = tab.accentColor,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = Color.Transparent
                                    ),
                                    icon = {
                                        if (tab.index == 2 && unreadMessagesCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = VipMagenta) {
                                                        Text("$unreadMessagesCount", color = Color.White)
                                                    }
                                                }
                                            ) {
                                                ColorfulNavTabIcon(
                                                    selectedIcon = tab.selectedIcon,
                                                    unselectedIcon = tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                    selected = selected,
                                                    gradientColors = tab.gradientColors,
                                                    accentColor = tab.accentColor
                                                )
                                            }
                                        } else {
                                            ColorfulNavTabIcon(
                                                selectedIcon = tab.selectedIcon,
                                                unselectedIcon = tab.unselectedIcon,
                                                contentDescription = tab.label,
                                                selected = selected,
                                                gradientColors = tab.gradientColors,
                                                accentColor = tab.accentColor
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            tab.label,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (selectedTab) {
                            0 -> WorkScreen(
                                profile = profile,
                                settings = settings,
                                workViewModel = workViewModel,
                                walletViewModel = walletViewModel,
                                onNavigateToTab = { tab -> selectedTab = tab },
                                onOpenWallet = { selectedTab = 3 },
                                onOpenSupport = { showSupportSheet = true },
                                onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                            1 -> HomeScreen(
                                profile = profile,
                                isAdminSession = false,
                                settings = settings,
                                announcements = announcements,
                                feedViewModel = feedViewModel,
                                showCreateSheet = showCreatePostSheet,
                                onDismissCreateSheet = { showCreatePostSheet = false },
                                onOpenCreateSheet = { showCreatePostSheet = true },
                                onOpenAdminPanel = {},
                                onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                            2 -> CommunityScreen(
                                profile = profile,
                                isAdminSession = false,
                                allMembers = allMembers,
                                communityViewModel = communityViewModel,
                                isExpandedWidth = isExpandedWidth,
                                settings = settings,
                                wallet = myWallet,
                                submissions = mySubmissions,
                                withdrawals = myWithdrawals,
                                initialTargetMemberUid = chatTargetMemberUid,
                                onConsumeInitialTarget = { chatTargetMemberUid = null }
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

    // Hybrid Dual-Layer Update Overlay directly over the user's current screen (no back navigation)
    val updateDecision = if (!isAdminSession) {
        LiveUpdateEvaluator.evaluate(
            installedVersionCode = BuildConfig.VERSION_CODE,
            appliedLiveBundleVersion = appliedLiveBundleVersion,
            settings = settings,
            dismissedLiveBundleInSession = dismissedLiveBundleVersion,
            dismissedApkVersionInSession = dismissedUpdateVersionCode
        )
    } else {
        LiveUpdateDecision.None
    }

    val showLiveBundleModal = !isAdminSession && (
        updateDecision is LiveUpdateDecision.ShowLiveBundleUpdate ||
            liveUpdateUiState !is LiveUpdateUiState.Idle
    )

    if (showLiveBundleModal) {
        val currentApplied = (updateDecision as? LiveUpdateDecision.ShowLiveBundleUpdate)?.currentAppliedVersion
            ?: appliedLiveBundleVersion
        LiveBundleUpdateDialog(
            currentAppliedVersion = currentApplied,
            settings = settings,
            uiState = liveUpdateUiState,
            isAdminPreview = false,
            onStartLiveUpdate = {
                sessionViewModel.runLiveInAppUpdate(settings.liveBundleVersion)
            },
            onDismissLater = {
                sessionViewModel.resetLiveUpdateState()
                dismissedLiveBundleVersion = settings.liveBundleVersion
            },
            onFinishCompleted = {
                sessionViewModel.resetLiveUpdateState()
                scope.launch {
                    snackbarHostState.showSnackbar("Live v${settings.liveBundleVersion} aapki screen par apply ho gaya!")
                }
            }
        )
    } else if (updateDecision is LiveUpdateDecision.ShowMajorApkUpdate) {
        InAppUpdateOverlayDialog(
            installedVersionName = BuildConfig.VERSION_NAME,
            installedVersionCode = BuildConfig.VERSION_CODE,
            settings = settings,
            isAdminPreview = false,
            onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismissLater = { dismissedUpdateVersionCode = settings.latestVersionCode }
        )
    }
}

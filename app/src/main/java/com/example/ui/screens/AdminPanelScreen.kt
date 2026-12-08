package com.example.ui.screens

import androidx.activity.compose.BackHandler
import com.example.ai.GeminiDirectRestClient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppSettings
import com.example.data.model.AuditLog
import com.example.data.model.MemberRole
import com.example.data.model.MemberStatus
import com.example.data.model.PostReport
import com.example.data.model.ReportStatus
import com.example.data.model.SocialPost
import com.example.data.model.SubmissionStatus
import com.example.data.model.SupportTicket
import com.example.data.model.TaskStatus
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WithdrawalRequest
import com.example.data.model.WithdrawalStatus
import com.example.data.model.WorkTarget
import com.example.data.model.WorkTask
import com.example.data.repository.SupabaseStorageHelper
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VipSegmentedTabs
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldBright
import com.example.ui.theme.VipMagenta
import com.example.ui.theme.VipObsidian
import com.example.ui.theme.VipObsidianMid
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.filled.SystemUpdate
import com.example.BuildConfig
import com.example.data.model.AdminPermission
import com.example.data.model.AdminRbacPolicy
import com.example.data.model.AppUpdateEvaluator
import com.example.data.model.ControlCenterSection
import com.example.ui.components.ColorfulCircleIconBadge
import com.example.ui.components.ColorfulIconBadge
import com.example.ui.components.ColorfulNavTabIcon
import com.example.ui.components.InAppUpdateOverlayDialog
import com.example.ui.components.YteemIconGradients
import com.example.ui.theme.VipCyan
import com.example.ui.theme.VipViolet
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.BossControlViewModel
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.HomeFeedViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.WalletViewModel
import com.example.ui.viewmodel.WorkViewModel
import kotlinx.coroutines.launch

private enum class AdminTab(
    val label: String,
    val icon: ImageVector,
    val accentColor: Color,
    val gradientColors: List<Color>
) {
    OVERVIEW("Home", Icons.Filled.Dashboard, VipViolet, YteemIconGradients.TasksVioletGold),
    WORK("Tasks", Icons.Filled.TaskAlt, VipCyan, YteemIconGradients.ChatCyanBlue),
    NOTIFY("Notify", Icons.Filled.NotificationsActive, VipMagenta, YteemIconGradients.FeedMagentaSunset),
    PAYMENTS("Payouts", Icons.Filled.Payments, StatusSuccess, YteemIconGradients.WalletEmeraldGold),
    USERS("Users", Icons.Filled.Groups, VipGold, YteemIconGradients.GoldAmber)
}

@Composable
fun AdminPanelScreen(
    adminActor: UserProfile,
    currentAdminIdentifier: String,
    unreadInboxCount: Int,
    pendingBossRequestsCount: Int = 0,
    settings: AppSettings,
    supportTickets: List<SupportTicket>,
    adminViewModel: AdminViewModel,
    feedViewModel: HomeFeedViewModel,
    workViewModel: WorkViewModel,
    walletViewModel: WalletViewModel,
    communityViewModel: CommunityViewModel,
    bossControlViewModel: BossControlViewModel,
    onOpenInbox: () -> Unit,
    onOpenBossCenter: () -> Unit = {},
    onMessageMember: (String) -> Unit,
    onUpdateAdminCredentials: (newIdentifier: String, newPassword: String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit,
    onShowToast: (String) -> Unit,
    onLockOrLogout: () -> Unit
) {

    val membersState by adminViewModel.allMembers.collectAsStateWithLifecycle()
    val reportsState by adminViewModel.postReports.collectAsStateWithLifecycle()
    val auditState by adminViewModel.auditLogs.collectAsStateWithLifecycle()
    val broadcastsState by adminViewModel.broadcasts.collectAsStateWithLifecycle()
    val isSendingBroadcast by adminViewModel.isSendingBroadcast.collectAsStateWithLifecycle()
    val postsState by feedViewModel.posts.collectAsStateWithLifecycle()
    val campaignsState by workViewModel.campaigns.collectAsStateWithLifecycle()
    val submissionsState by workViewModel.submissions.collectAsStateWithLifecycle()
    val tasksState by workViewModel.tasks.collectAsStateWithLifecycle()
    val creatorsState by workViewModel.creators.collectAsStateWithLifecycle()
    val targetsState by workViewModel.targets.collectAsStateWithLifecycle()
    val walletsState by walletViewModel.allWallets.collectAsStateWithLifecycle()
    val txState by walletViewModel.transactions.collectAsStateWithLifecycle()
    val wdState by walletViewModel.withdrawals.collectAsStateWithLifecycle()
    val allConvsState by communityViewModel.allConversations.collectAsStateWithLifecycle()
    val allBossReqsState by communityViewModel.allBossRequests.collectAsStateWithLifecycle()

    val importantAlerts by bossControlViewModel.importantAlerts.collectAsStateWithLifecycle()
    val bossReminders by bossControlViewModel.bossReminders.collectAsStateWithLifecycle()
    val suspiciousAlerts by bossControlViewModel.suspiciousAlerts.collectAsStateWithLifecycle()

    val members = (membersState as? UiState.Success)?.data ?: emptyList()
    val reports = (reportsState as? UiState.Success)?.data ?: emptyList()
    val auditLogs = (auditState as? UiState.Success)?.data ?: emptyList()
    val broadcasts = (broadcastsState as? UiState.Success)?.data ?: emptyList()
    val posts = (postsState as? UiState.Success)?.data ?: emptyList()
    val campaigns = (campaignsState as? UiState.Success)?.data ?: emptyList()
    val submissions = (submissionsState as? UiState.Success)?.data ?: emptyList()
    val tasks = (tasksState as? UiState.Success)?.data ?: emptyList()
    val creators = (creatorsState as? UiState.Success)?.data ?: emptyList()
    val targets = (targetsState as? UiState.Success)?.data ?: emptyList()
    val wallets = (walletsState as? UiState.Success)?.data ?: emptyList()
    val transactions = (txState as? UiState.Success)?.data ?: emptyList()
    val withdrawals = (wdState as? UiState.Success)?.data ?: emptyList()
    val conversations = (allConvsState as? UiState.Success)?.data ?: emptyList()
    val bossRequests = (allBossReqsState as? UiState.Success)?.data ?: emptyList()

    var activeTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    var activeControlOverlay by remember { mutableStateOf<ControlCenterSection?>(null) }
    var memberFilterSeed by remember { mutableStateOf("ALL") }
    var workModeSeed by remember { mutableStateOf("CAMPAIGNS") }
    var workTaskFilterSeed by remember { mutableStateOf("ALL") }
    var paymentModeSeed by remember { mutableStateOf("WITHDRAWALS") }
    var usersSubSeed by remember { mutableStateOf("MEMBERS") }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    // Shared 360° Inspector & Quick-Action Modals
    var inspectingMember by remember { mutableStateOf<UserProfile?>(null) }
    var showAssignDialogFor by remember { mutableStateOf<Pair<Boolean, UserProfile?>?>(null) }
    var quickPayTarget by remember { mutableStateOf<Pair<UserProfile, Wallet>?>(null) }
    var reviewTaskTarget by remember { mutableStateOf<WorkTask?>(null) }
    var processWdTarget by remember { mutableStateOf<WithdrawalRequest?>(null) }
    var previewImage by remember { mutableStateOf<String?>(null) }

    val pendingMembersCount = members.count { it.statusEnum == MemberStatus.PENDING }
    val pendingSubmissionsCount = submissions.count { it.statusEnum == SubmissionStatus.PENDING }
    val submittedTasksCount = tasks.count { it.statusEnum == TaskStatus.SUBMITTED } + pendingSubmissionsCount
    val activeWithdrawalsCount = withdrawals.count {
        it.statusEnum in listOf(WithdrawalStatus.PENDING, WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING)
    }
    val openDeskCount = reports.count { it.status == ReportStatus.OPEN.name } +
        supportTickets.count { it.statusEnum != TicketStatus.RESOLVED }
    val unreviewedAlertsCount = importantAlerts.count { !it.reviewed }
    val overdueRemindersCount = bossReminders.count { it.isOverdue(System.currentTimeMillis()) }
    val openSuspiciousCount = suspiciousAlerts.count { it.status == "OPEN" || it.status == "UNDER_REVIEW" }

    fun navigateControlSection(section: ControlCenterSection) {
        if (!AdminRbacPolicy.hasPermission(adminActor, section.requiredPermission)) {
            onShowToast("Access restricted for ${adminActor.adminRoleEnum.displayName}.")
            return
        }
        drawerScope.launch { drawerState.close() }
        when (section) {
            ControlCenterSection.MAIN_DASHBOARD -> {
                activeControlOverlay = null
                activeTab = AdminTab.OVERVIEW
            }
            ControlCenterSection.USER_MANAGEMENT -> {
                activeControlOverlay = null
                usersSubSeed = "MEMBERS"
                activeTab = AdminTab.USERS
            }
            ControlCenterSection.TASK_MANAGEMENT -> {
                activeControlOverlay = null
                activeTab = AdminTab.WORK
            }
            ControlCenterSection.EARNINGS_PAYMENTS -> {
                activeControlOverlay = null
                activeTab = AdminTab.PAYMENTS
            }
            ControlCenterSection.NOTIFICATION_CENTER -> {
                activeControlOverlay = null
                activeTab = AdminTab.NOTIFY
            }
            ControlCenterSection.PLATFORM_SETTINGS -> {
                activeControlOverlay = null
                usersSubSeed = "SETTINGS"
                activeTab = AdminTab.USERS
            }
            ControlCenterSection.BOSS_COMM_CENTER -> {
                activeControlOverlay = null
                onOpenBossCenter()
            }
            else -> {
                activeControlOverlay = section
            }
        }
    }

    BackHandler(enabled = drawerState.isOpen || activeControlOverlay != null) {
        if (drawerState.isOpen) {
            drawerScope.launch { drawerState.close() }
        } else {
            activeControlOverlay = null
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(VipObsidian, VipObsidianMid, BluePrimary)))
                        .statusBarsPadding()
                        .padding(16.dp)
                ) {
                    Text(
                        "Boss Control Center",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${adminActor.fullName} · ${adminActor.adminRoleEnum.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = VipGoldBright
                    )
                }
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(ControlCenterSection.entries, key = { it.name }) { section ->
                        val allowed = AdminRbacPolicy.hasPermission(adminActor, section.requiredPermission)
                        val isSelected = activeControlOverlay == section || (
                            activeControlOverlay == null && (
                                (section == ControlCenterSection.MAIN_DASHBOARD && activeTab == AdminTab.OVERVIEW) ||
                                    (section == ControlCenterSection.TASK_MANAGEMENT && activeTab == AdminTab.WORK) ||
                                    (section == ControlCenterSection.NOTIFICATION_CENTER && activeTab == AdminTab.NOTIFY) ||
                                    (section == ControlCenterSection.EARNINGS_PAYMENTS && activeTab == AdminTab.PAYMENTS) ||
                                    (section == ControlCenterSection.USER_MANAGEMENT && activeTab == AdminTab.USERS && usersSubSeed != "SETTINGS") ||
                                    (section == ControlCenterSection.PLATFORM_SETTINGS && activeTab == AdminTab.USERS && usersSubSeed == "SETTINGS")
                                )
                            )
                        val badgeCount = when (section) {
                            ControlCenterSection.IMPORTANT_ALERTS -> unreviewedAlertsCount
                            ControlCenterSection.REMINDER_CENTER -> overdueRemindersCount
                            ControlCenterSection.SECURITY_CENTER -> openSuspiciousCount
                            ControlCenterSection.BOSS_COMM_CENTER -> pendingBossRequestsCount
                            ControlCenterSection.TASK_MANAGEMENT -> submittedTasksCount
                            ControlCenterSection.EARNINGS_PAYMENTS -> activeWithdrawalsCount
                            else -> 0
                        }
                        NavigationDrawerItem(
                            label = {
                                Text(
                                    section.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            selected = isSelected,
                            onClick = { navigateControlSection(section) },
                            icon = {
                                if (!allowed) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = section.title,
                                        tint = MaterialTheme.colorScheme.outline
                                    )
                                } else {
                                    val (secIcon, secGradient) = when (section) {
                                        ControlCenterSection.MAIN_DASHBOARD -> Icons.Filled.Dashboard to YteemIconGradients.TasksVioletGold
                                        ControlCenterSection.BOSS_AI_ASSISTANT -> Icons.Filled.Mic to YteemIconGradients.GoldAmber
                                        ControlCenterSection.REPORT_CENTER -> Icons.Filled.Assessment to YteemIconGradients.SkyRoyal
                                        ControlCenterSection.BUSINESS_ANALYTICS -> Icons.Filled.Assessment to YteemIconGradients.CyanIndigo
                                        ControlCenterSection.IMPORTANT_ALERTS -> Icons.Filled.Warning to YteemIconGradients.CrimsonRed
                                        ControlCenterSection.REMINDER_CENTER -> Icons.Filled.Notifications to YteemIconGradients.VioletPink
                                        ControlCenterSection.SECURITY_CENTER -> Icons.Filled.Security to YteemIconGradients.SunsetOrange
                                        ControlCenterSection.YTEAM_HELPER_CONTROL -> Icons.Filled.Psychology to YteemIconGradients.FeedMagentaSunset
                                        ControlCenterSection.AI_MONITORING -> Icons.Filled.AutoAwesome to YteemIconGradients.TealCyan
                                        ControlCenterSection.USER_MANAGEMENT -> Icons.Filled.Groups to YteemIconGradients.GoldAmber
                                        ControlCenterSection.TASK_MANAGEMENT -> Icons.Filled.TaskAlt to YteemIconGradients.ChatCyanBlue
                                        ControlCenterSection.EARNINGS_PAYMENTS -> Icons.Filled.Payments to YteemIconGradients.WalletEmeraldGold
                                        ControlCenterSection.NOTIFICATION_CENTER -> Icons.Filled.NotificationsActive to YteemIconGradients.RoseCoral
                                        ControlCenterSection.BOSS_COMM_CENTER -> Icons.Filled.Forum to YteemIconGradients.SkyRoyal
                                        ControlCenterSection.ADMIN_MANAGEMENT -> Icons.Filled.AdminPanelSettings to YteemIconGradients.EmeraldTeal
                                        ControlCenterSection.PLATFORM_SETTINGS -> Icons.Filled.Settings to YteemIconGradients.WarningAmber
                                        else -> Icons.Filled.Dashboard to YteemIconGradients.VioletPink
                                    }
                                    ColorfulIconBadge(
                                        icon = secIcon,
                                        contentDescription = section.title,
                                        gradientColors = secGradient,
                                        containerSize = 32.dp,
                                        iconSize = 17.dp,
                                        elevated = isSelected
                                    )
                                }
                            },
                            badge = {
                                if (badgeCount > 0 && allowed) {
                                    Badge(containerColor = if (section == ControlCenterSection.IMPORTANT_ALERTS || section == ControlCenterSection.SECURITY_CENTER) StatusError else OrangeAccent) {
                                        Text(if (badgeCount > 99) "99+" else "$badgeCount", color = Color.White)
                                    }
                                }
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier.testTag("drawer_section_${section.name.lowercase()}")
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                Surface(color = Color.Transparent, shadowElevation = 4.dp) {
                    Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(VipObsidian, VipObsidianMid, BluePrimary)))
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (activeControlOverlay != null) {
                                    activeControlOverlay = null
                                } else {
                                    drawerScope.launch { drawerState.open() }
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_control_drawer_button")
                        ) {
                            Icon(
                                imageVector = if (activeControlOverlay != null) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.Menu,
                                contentDescription = if (activeControlOverlay != null) "Back to Admin Home" else "Open Control Center",
                                tint = Color.White
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.2.dp, VipGoldBright.copy(alpha = 0.8f)),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.yteem_brand_logo),
                                contentDescription = "yteem logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(3.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    activeControlOverlay?.title ?: "yteem Admin",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = VipGold.copy(alpha = 0.24f),
                                    border = BorderStroke(1.dp, VipGoldBright.copy(alpha = 0.65f))
                                ) {
                                    Text(
                                        adminActor.adminRoleEnum.value.replace("_ADMIN", ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = VipGoldBright,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                adminActor.fullName,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (AdminRbacPolicy.hasPermission(adminActor, AdminPermission.USE_BOSS_AI_COMMANDS)) {
                            IconButton(
                                onClick = { navigateControlSection(ControlCenterSection.BOSS_AI_ASSISTANT) },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_boss_ai_button")
                            ) {
                                ColorfulCircleIconBadge(
                                    icon = Icons.Filled.AutoAwesome,
                                    contentDescription = "Boss AI Voice Assistant",
                                    gradientColors = YteemIconGradients.GoldAmber,
                                    containerSize = 34.dp,
                                    iconSize = 18.dp
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenBossCenter,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_boss_center_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (pendingBossRequestsCount > 0) {
                                        Badge(containerColor = VipMagenta) {
                                            Text(
                                                if (pendingBossRequestsCount > 99) "99+" else "$pendingBossRequestsCount",
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            ) {
                                ColorfulCircleIconBadge(
                                    icon = Icons.Filled.AdminPanelSettings,
                                    contentDescription = "Boss Communication Center",
                                    gradientColors = YteemIconGradients.VioletPink,
                                    containerSize = 34.dp,
                                    iconSize = 18.dp
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenInbox,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_inbox_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadInboxCount > 0) {
                                        Badge(containerColor = OrangeAccent) {
                                            Text("$unreadInboxCount", color = Color.White)
                                        }
                                    }
                                }
                            ) {
                                ColorfulCircleIconBadge(
                                    icon = Icons.Filled.Forum,
                                    contentDescription = "Member Inbox",
                                    gradientColors = YteemIconGradients.ChatCyanBlue,
                                    containerSize = 34.dp,
                                    iconSize = 18.dp
                                )
                            }
                        }
                        IconButton(
                            onClick = onLockOrLogout,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_logout_button")
                        ) {
                            ColorfulCircleIconBadge(
                                icon = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Logout",
                                gradientColors = YteemIconGradients.CrimsonRed,
                                containerSize = 34.dp,
                                iconSize = 17.dp
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(Brush.horizontalGradient(listOf(VipGold, VipMagenta, OrangeAccent)))
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                AdminTab.entries.forEach { tab ->
                    val badgeCount = when (tab) {
                        AdminTab.WORK -> submittedTasksCount
                        AdminTab.PAYMENTS -> activeWithdrawalsCount
                        AdminTab.USERS -> pendingMembersCount + openDeskCount
                        else -> 0
                    }
                    val isSelected = activeControlOverlay == null && activeTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            val reqPerm = when (tab) {
                                AdminTab.OVERVIEW -> AdminPermission.VIEW_DASHBOARD
                                AdminTab.WORK -> AdminPermission.VIEW_TASKS
                                AdminTab.NOTIFY -> AdminPermission.MANAGE_NOTIFICATIONS
                                AdminTab.PAYMENTS -> AdminPermission.VIEW_FINANCE
                                AdminTab.USERS -> AdminPermission.VIEW_USERS
                            }
                            if (!AdminRbacPolicy.hasPermission(adminActor, reqPerm)) {
                                onShowToast("Access restricted for ${adminActor.adminRoleEnum.displayName}.")
                            } else {
                                activeControlOverlay = null
                                activeTab = tab
                            }
                        },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (badgeCount > 0) {
                                        Badge(containerColor = OrangeAccent) {
                                            Text(if (badgeCount > 99) "99+" else "$badgeCount", color = Color.White)
                                        }
                                    }
                                }
                            ) {
                                ColorfulNavTabIcon(
                                    selectedIcon = tab.icon,
                                    unselectedIcon = tab.icon,
                                    contentDescription = tab.label,
                                    selected = isSelected,
                                    gradientColors = tab.gradientColors,
                                    accentColor = tab.accentColor
                                )
                            }
                        },
                        label = {
                            Text(
                                tab.label,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = tab.accentColor,
                            unselectedIconColor = tab.accentColor,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(modifier = Modifier.widthIn(max = 860.dp).fillMaxSize()) {
                val overlay = activeControlOverlay
                if (overlay != null) {
                    when (overlay) {
                        ControlCenterSection.BOSS_AI_ASSISTANT -> BossAiCommandCenterScreen(
                            adminUser = adminActor,
                            settings = settings,
                            users = members,
                            submissions = submissions,
                            transactions = transactions,
                            withdrawals = withdrawals,
                            bossRequests = bossRequests,
                            conversations = conversations,
                            bossControlViewModel = bossControlViewModel
                        )

                        ControlCenterSection.REPORT_CENTER,
                        ControlCenterSection.BUSINESS_ANALYTICS -> AdminReportsAndAnalyticsScreen(
                            settings = settings,
                            users = members,
                            submissions = submissions,
                            transactions = transactions,
                            withdrawals = withdrawals,
                            bossRequests = bossRequests,
                            conversations = conversations,
                            bossControlViewModel = bossControlViewModel,
                            initialAnalyticsFocus = overlay == ControlCenterSection.BUSINESS_ANALYTICS
                        )

                        ControlCenterSection.IMPORTANT_ALERTS,
                        ControlCenterSection.SECURITY_CENTER -> AdminAlertsAndSecurityScreen(
                            settings = settings,
                            users = members,
                            submissions = submissions,
                            withdrawals = withdrawals,
                            transactions = transactions,
                            auditLogs = auditLogs,
                            bossControlViewModel = bossControlViewModel,
                            onOpenChatWithUser = onMessageMember,
                            initialTab = if (overlay == ControlCenterSection.SECURITY_CENTER) {
                                AlertsSecurityTab.SUSPICIOUS
                            } else {
                                AlertsSecurityTab.IMPORTANT_ALERTS
                            }
                        )

                        ControlCenterSection.YTEAM_HELPER_CONTROL,
                        ControlCenterSection.AI_MONITORING -> AdminKnowledgeAndAiControlScreen(
                            settings = settings,
                            conversations = conversations,
                            bossControlViewModel = bossControlViewModel,
                            onToggleUserAi = { uid, enabled -> communityViewModel.adminToggleUserAi(uid, enabled) },
                            initialTab = if (overlay == ControlCenterSection.AI_MONITORING) {
                                AiControlTab.AI_MONITORING
                            } else {
                                AiControlTab.KNOWLEDGE_BASE
                            }
                        )

                        ControlCenterSection.REMINDER_CENTER,
                        ControlCenterSection.REFERRAL_MANAGEMENT,
                        ControlCenterSection.ADMIN_MANAGEMENT -> AdminRemindersAndFollowupsScreen(
                            adminUser = adminActor,
                            settings = settings,
                            users = members,
                            submissions = submissions,
                            withdrawals = withdrawals,
                            bossRequests = bossRequests,
                            bossControlViewModel = bossControlViewModel,
                            initialTab = when (overlay) {
                                ControlCenterSection.REFERRAL_MANAGEMENT -> OperationsTab.REFERRALS
                                ControlCenterSection.ADMIN_MANAGEMENT -> OperationsTab.ADMIN_ROLES
                                else -> OperationsTab.REMINDERS
                            }
                        )

                        else -> {
                            activeControlOverlay = null
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "admin_main_tabs"
                    ) { tab ->
                        when (tab) {
                            AdminTab.OVERVIEW -> AdminOverviewTab(
                                members = members,
                                campaignsCount = campaigns.count { it.enabled },
                                pendingSubmissionsCount = pendingSubmissionsCount,
                                pendingBossRequestsCount = pendingBossRequestsCount,
                                unreviewedAlertsCount = unreviewedAlertsCount,
                                overdueRemindersCount = overdueRemindersCount,
                                openSuspiciousCount = openSuspiciousCount,
                                tasks = tasks,
                                targets = targets,
                                wallets = wallets,
                                withdrawals = withdrawals,
                                reports = reports,
                                supportTickets = supportTickets,
                                onOpenControlCenterMenu = { drawerScope.launch { drawerState.open() } },
                                onOpenControlSection = { navigateControlSection(it) },
                                onJumpToBossCenter = onOpenBossCenter,
                                onJumpToNotify = { activeTab = AdminTab.NOTIFY },
                                onJumpToPendingMembers = {
                                    memberFilterSeed = "PENDING"
                                    usersSubSeed = "MEMBERS"
                                    activeTab = AdminTab.USERS
                                },
                                onJumpToReviewTasks = {
                                    workModeSeed = "SUBMISSIONS"
                                    activeTab = AdminTab.WORK
                                },
                                onJumpToPayouts = {
                                    paymentModeSeed = "WITHDRAWALS"
                                    activeTab = AdminTab.PAYMENTS
                                },
                                onJumpToDesk = {
                                    usersSubSeed = "SUPPORT"
                                    activeTab = AdminTab.USERS
                                },
                                onInspectMember = { inspectingMember = it }
                            )

                            AdminTab.WORK -> AdminWorkControlTab(
                                adminActor = adminActor,
                                members = members,
                                campaigns = campaigns,
                                submissions = submissions,
                                tasks = tasks,
                                creators = creators,
                                targets = targets,
                                workViewModel = workViewModel,
                                initialSubMode = workModeSeed,
                                initialTaskFilter = workTaskFilterSeed,
                                onInspectMember = { inspectingMember = it },
                                onQuickAssignForMember = { m -> showAssignDialogFor = true to m },
                                onShowToast = onShowToast
                            )

                            AdminTab.NOTIFY -> AdminBroadcastTab(
                                broadcasts = broadcasts,
                                isSending = isSendingBroadcast,
                                memberCount = members.size,
                                onSendBroadcast = { title, body, priority, onDone ->
                                    adminViewModel.sendBroadcast(title, body, priority, onDone)
                                },
                                onDeleteBroadcast = { b -> adminViewModel.deleteBroadcast(b.id) }
                            )

                            AdminTab.PAYMENTS -> AdminPaymentsCenterTab(
                                adminActor = adminActor,
                                members = members,
                                wallets = wallets,
                                transactions = transactions,
                                withdrawals = withdrawals,
                                walletViewModel = walletViewModel,
                                initialSubMode = paymentModeSeed,
                                onInspectMember = { inspectingMember = it },
                                onShowToast = onShowToast
                            )

                            AdminTab.USERS -> AdminUsersAndSettingsHub(
                                adminActor = adminActor,
                                currentAdminIdentifier = currentAdminIdentifier,
                                settings = settings,
                                members = members,
                                wallets = wallets,
                                tasks = tasks,
                                posts = posts,
                                reports = reports,
                                supportTickets = supportTickets,
                                auditLogs = auditLogs,
                                initialSubMode = usersSubSeed,
                                memberFilterSeed = memberFilterSeed,
                                adminViewModel = adminViewModel,
                                feedViewModel = feedViewModel,
                                onInspectMember = { inspectingMember = it },
                                onQuickPay = { m, w -> quickPayTarget = m to w },
                                onQuickAssign = { m -> showAssignDialogFor = true to m },
                                onMessageMember = onMessageMember,
                                onUpdateAdminCredentials = onUpdateAdminCredentials
                            )
                        }
                    }
                }
            }
        }
    }
    }

    inspectingMember?.let { member ->
        val wallet = wallets.firstOrNull { it.memberUid == member.uid }
            ?: Wallet(memberUid = member.uid, memberCode = member.memberCode)
        AdminMemberDetailSheet(
            adminActor = adminActor,
            member = member,
            wallet = wallet,
            memberTasks = tasks.filter { it.assignedToUid == member.uid },
            memberCreators = creators.filter { it.assignedToUid == member.uid },
            memberTargets = targets.filter { it.memberUid == member.uid || it.scopeType == "TEAM" },
            memberTransactions = transactions.filter { it.memberUid == member.uid },
            memberWithdrawals = withdrawals.filter { it.memberUid == member.uid },
            memberTickets = supportTickets.filter { it.memberUid == member.uid },
            memberSubmissions = submissions.filter { it.creatorUid == member.uid },
            memberConversation = conversations.firstOrNull { it.memberUid == member.uid },
            memberBossRequests = bossRequests.filter { it.memberUid == member.uid },
            adminViewModel = adminViewModel,
            workViewModel = workViewModel,
            onMessageMember = onMessageMember,
            onQuickAssignTask = { targetMem -> showAssignDialogFor = true to targetMem },
            onQuickPayWallet = { targetMem, w -> quickPayTarget = targetMem to w },
            onReviewTask = { t -> reviewTaskTarget = t },
            onProcessWithdrawal = { wd -> processWdTarget = wd },
            onToggleMemberAi = { enabled -> communityViewModel.adminToggleUserAi(member.uid, enabled) },
            onDismiss = { inspectingMember = null }
        )
    }

    showAssignDialogFor?.let { (_, initialMember) ->
        AdminAssignTaskDialog(
            adminActor = adminActor,
            members = members,
            initialSelectedMember = initialMember,
            workViewModel = workViewModel,
            onDismiss = { showAssignDialogFor = null }
        )
    }

    quickPayTarget?.let { (member, wallet) ->
        AdminAdjustWalletDialog(
            adminActor = adminActor,
            memberName = member.fullName,
            wallet = wallet,
            walletViewModel = walletViewModel,
            onDismiss = { quickPayTarget = null }
        )
    }

    reviewTaskTarget?.let { task ->
        AdminReviewTaskDialog(
            adminActor = adminActor,
            task = task,
            workViewModel = workViewModel,
            onPreviewImage = { previewImage = it },
            onDismiss = { reviewTaskTarget = null }
        )
    }

    processWdTarget?.let { wd ->
        val w = wallets.firstOrNull { it.memberUid == wd.memberUid }
            ?: Wallet(memberUid = wd.memberUid, memberCode = wd.memberCode)
        AdminProcessWithdrawalDialog(
            adminActor = adminActor,
            withdrawal = wd,
            memberWallet = w,
            walletViewModel = walletViewModel,
            onDismiss = { processWdTarget = null }
        )
    }

    previewImage?.let { img ->
        FullScreenImageDialog(imageSource = img, onDismiss = { previewImage = null })
    }
}

@Composable
private fun AdminOverviewTab(
    members: List<UserProfile>,
    campaignsCount: Int,
    pendingSubmissionsCount: Int,
    pendingBossRequestsCount: Int,
    unreviewedAlertsCount: Int,
    overdueRemindersCount: Int,
    openSuspiciousCount: Int,
    tasks: List<WorkTask>,
    targets: List<WorkTarget>,
    wallets: List<Wallet>,
    withdrawals: List<WithdrawalRequest>,
    reports: List<PostReport>,
    supportTickets: List<SupportTicket>,
    onOpenControlCenterMenu: () -> Unit,
    onOpenControlSection: (ControlCenterSection) -> Unit,
    onJumpToBossCenter: () -> Unit,
    onJumpToNotify: () -> Unit,
    onJumpToPendingMembers: () -> Unit,
    onJumpToReviewTasks: () -> Unit,
    onJumpToPayouts: () -> Unit,
    onJumpToDesk: () -> Unit,
    onInspectMember: (UserProfile) -> Unit
) {
    val activeCount = members.count { it.statusEnum == MemberStatus.ACTIVE }
    val pendingMemCount = members.count { it.statusEnum == MemberStatus.PENDING }
    val submittedTasks = tasks.count { it.statusEnum == TaskStatus.SUBMITTED } + pendingSubmissionsCount
    val totalPayable = wallets.sumOf { it.availableBalance }
    val pendingWd = withdrawals.filter { it.statusEnum in listOf(WithdrawalStatus.PENDING, WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING) }
    val openReports = reports.count { it.status == ReportStatus.OPEN.name }
    val openTickets = supportTickets.count { it.statusEnum != TicketStatus.RESOLVED }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "boss_control_center_hub_card") {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Control Center",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onOpenControlCenterMenu,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.Menu, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Menu", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onOpenControlSection(ControlCenterSection.BOSS_AI_ASSISTANT) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("overview_boss_ai_btn")
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Boss Voice AI")
                    }
                    OutlinedButton(
                        onClick = { onOpenControlSection(ControlCenterSection.REPORT_CENTER) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("overview_daily_report_btn")
                    ) {
                        Icon(Icons.Filled.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Daily Report")
                    }
                    OutlinedButton(
                        onClick = { onOpenControlSection(ControlCenterSection.IMPORTANT_ALERTS) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("overview_alerts_btn")
                    ) {
                        Text("Alerts ($unreviewedAlertsCount)")
                    }
                    OutlinedButton(
                        onClick = { onOpenControlSection(ControlCenterSection.REMINDER_CENTER) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("overview_reminders_btn")
                    ) {
                        Text("Reminders ($overdueRemindersCount)")
                    }
                    OutlinedButton(
                        onClick = { onOpenControlSection(ControlCenterSection.SECURITY_CENTER) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("overview_security_btn")
                    ) {
                        Text("Risk ($openSuspiciousCount)")
                    }
                    OutlinedButton(
                        onClick = { onOpenControlSection(ControlCenterSection.YTEAM_HELPER_CONTROL) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("overview_knowledge_btn")
                    ) {
                        Text("AI & Knowledge")
                    }
                }
            }
        }

        item(key = "boss_comm_center_cta") {
            ActionQueueRow(
                title = "Boss Inbox" + if (pendingBossRequestsCount > 0) " ($pendingBossRequestsCount)" else "",
                subtitle = "Meetings · Calls · Requests",
                icon = Icons.Filled.AdminPanelSettings,
                accent = BluePrimary,
                onClick = onJumpToBossCenter
            )
        }

        item(key = "vip_broadcast_cta") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, VipGoldBright.copy(alpha = 0.65f)),
                shadowElevation = 5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onJumpToNotify() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(BluePrimary, VipMagenta, OrangeAccent)))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.NotificationsActive,
                                contentDescription = "Send Push Notification",
                                tint = VipGoldBright,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Push Broadcast",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            "Notify all users",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Open Broadcast Studio",
                        tint = Color.White
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile("Members", "${members.size} ($activeCount Active)", Icons.Filled.Groups, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricTile("Live Tasks / Review", "$campaignsCount / $submittedTasks", Icons.Filled.TaskAlt, StatusSuccess, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile("Wallet Payable", "₹$totalPayable", Icons.Filled.AccountBalanceWallet, VipMagenta, Modifier.weight(1f))
                MetricTile("Pending Payouts", "${pendingWd.size} (₹${pendingWd.sumOf { it.amount }})", Icons.Filled.Payments, StatusWarning, Modifier.weight(1f))
            }
        }

        item {
            Text("Action Center", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (pendingMemCount == 0 && submittedTasks == 0 && pendingWd.isEmpty() && openReports == 0 && openTickets == 0) {
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "All caught up · $campaignsCount Live",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            if (submittedTasks > 0) {
                item {
                    ActionQueueRow(
                        title = "$submittedTasks Tasks to Verify",
                        subtitle = "Verify & reward",
                        icon = Icons.Filled.TaskAlt,
                        accent = StatusInfo,
                        onClick = onJumpToReviewTasks
                    )
                }
            }
            if (pendingWd.isNotEmpty()) {
                item {
                    ActionQueueRow(
                        title = "${pendingWd.size} Pending Payouts (₹${pendingWd.sumOf { it.amount }})",
                        subtitle = "Approve payouts",
                        icon = Icons.Filled.Payments,
                        accent = StatusWarning,
                        onClick = onJumpToPayouts
                    )
                }
            }
            if (pendingMemCount > 0) {
                item {
                    ActionQueueRow(
                        title = "$pendingMemCount Pending Approvals",
                        subtitle = "Approve members",
                        icon = Icons.Filled.HourglassTop,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onJumpToPendingMembers
                    )
                }
            }
            if (openReports > 0 || openTickets > 0) {
                item {
                    ActionQueueRow(
                        title = "$openTickets Tickets · $openReports Reports",
                        subtitle = "Open desk",
                        icon = Icons.Filled.Campaign,
                        accent = StatusError,
                        onClick = onJumpToDesk
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("Members Overview (${members.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(members.take(12), key = { "ov_${it.uid}" }) { member ->
            val w = wallets.firstOrNull { it.memberUid == member.uid }
            val activeWork = tasks.count {
                it.assignedToUid == member.uid && it.statusEnum in listOf(
                    TaskStatus.PENDING, TaskStatus.ACCEPTED, TaskStatus.IN_PROGRESS, TaskStatus.SUBMITTED
                )
            }
            SectionCard(modifier = Modifier.clickable { onInspectMember(member) }, contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatar(member.fullName, member.photoUrl, size = 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(member.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            MemberCodeBadge(member.memberCode)
                        }
                        Text(
                            "Bal ₹${w?.availableBalance ?: 0} · Open Work: $activeWork · Done: ${member.totalCompletedWork}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        member.status,
                        when (member.statusEnum) {
                            MemberStatus.ACTIVE -> BadgeTone.SUCCESS
                            MemberStatus.PENDING -> BadgeTone.WARNING
                            MemberStatus.BLOCKED -> BadgeTone.ERROR
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionQueueRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = accent.copy(alpha = 0.16f)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.padding(8.dp).size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open", tint = accent)
        }
    }
}

@Composable
private fun AdminMembersTab(
    members: List<UserProfile>,
    wallets: List<Wallet>,
    tasks: List<WorkTask>,
    initialFilter: String = "ALL",
    onInspectMember: (UserProfile) -> Unit,
    onQuickPay: (UserProfile, Wallet) -> Unit,
    onQuickAssign: (UserProfile) -> Unit,
    onMessageMember: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }

    val filtered = remember(members, search, filter) {
        val q = search.trim().lowercase()
        members.filter { m ->
            val matchesFilter = when (filter) {
                "ACTIVE" -> m.statusEnum == MemberStatus.ACTIVE
                "PENDING" -> m.statusEnum == MemberStatus.PENDING
                "BLOCKED" -> m.statusEnum == MemberStatus.BLOCKED
                "ADMIN" -> m.roleEnum == MemberRole.ADMIN
                else -> true
            }
            val matchesQuery = q.isBlank() ||
                m.memberCode.lowercase().contains(q) ||
                m.fullName.lowercase().contains(q) ||
                m.username.lowercase().contains(q) ||
                (m.phoneNumber?.lowercase()?.contains(q) == true) ||
                m.email.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search by Name, YT Code, Username, or Phone") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_member_search")
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "ALL" to "All (${members.size})",
                "ACTIVE" to "Active",
                "PENDING" to "Pending",
                "BLOCKED" to "Blocked",
                "ADMIN" to "Admins"
            ).forEach { (key, label) ->
                FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            EmptyStateView("No matching members", "Try clearing filters or searching another name or YT code.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.uid }) { m ->
                    val w = wallets.firstOrNull { it.memberUid == m.uid } ?: Wallet(memberUid = m.uid, memberCode = m.memberCode)
                    val openWork = tasks.count {
                        it.assignedToUid == m.uid && it.statusEnum in listOf(
                            TaskStatus.PENDING, TaskStatus.ACCEPTED, TaskStatus.IN_PROGRESS, TaskStatus.SUBMITTED
                        )
                    }
                    val tone = when (m.statusEnum) {
                        MemberStatus.ACTIVE -> BadgeTone.SUCCESS
                        MemberStatus.PENDING -> BadgeTone.WARNING
                        MemberStatus.BLOCKED -> BadgeTone.ERROR
                    }
                    SectionCard(modifier = Modifier.clickable { onInspectMember(m) }) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            MemberAvatar(m.fullName, m.photoUrl, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(m.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    MemberCodeBadge(m.memberCode)
                                }
                                Text(
                                    buildString {
                                        append(m.role)
                                        if (!m.phoneNumber.isNullOrBlank()) append(" · ${m.phoneNumber}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Bal ₹${w.availableBalance} · Open Work: $openWork · Done: ${m.totalCompletedWork}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            StatusPill(m.status, tone)
                        }
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(onClick = { onInspectMember(m) }, shape = RoundedCornerShape(12.dp)) {
                                Text("Full Data & Manage")
                            }
                            OutlinedButton(onClick = { onQuickAssign(m) }, shape = RoundedCornerShape(12.dp)) {
                                Text("+ Work")
                            }
                            OutlinedButton(onClick = { onQuickPay(m, w) }, shape = RoundedCornerShape(12.dp)) {
                                Text("Pay")
                            }
                            OutlinedButton(onClick = { onMessageMember(m.uid) }, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Chat")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUsersAndSettingsHub(
    adminActor: UserProfile,
    currentAdminIdentifier: String,
    settings: AppSettings,
    members: List<UserProfile>,
    wallets: List<Wallet>,
    tasks: List<WorkTask>,
    posts: List<SocialPost>,
    reports: List<PostReport>,
    supportTickets: List<SupportTicket>,
    auditLogs: List<AuditLog>,
    initialSubMode: String = "MEMBERS",
    memberFilterSeed: String = "ALL",
    adminViewModel: AdminViewModel,
    feedViewModel: HomeFeedViewModel,
    onInspectMember: (UserProfile) -> Unit,
    onQuickPay: (UserProfile, Wallet) -> Unit,
    onQuickAssign: (UserProfile) -> Unit,
    onMessageMember: (String) -> Unit,
    onUpdateAdminCredentials: (newIdentifier: String, newPassword: String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit
) {
    var subMode by remember(initialSubMode) { mutableStateOf(initialSubMode) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            VipSegmentedTabs(
                tabs = listOf(
                    "Members (${members.size})",
                    "Support (${supportTickets.size})",
                    "Settings"
                ),
                selectedIndex = when (subMode) {
                    "SUPPORT" -> 1
                    "SETTINGS" -> 2
                    else -> 0
                },
                onSelect = { idx ->
                    subMode = when (idx) {
                        1 -> "SUPPORT"
                        2 -> "SETTINGS"
                        else -> "MEMBERS"
                    }
                }
            )
        }

        AnimatedContent(
            targetState = subMode,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "admin_users_hub",
            modifier = Modifier.weight(1f)
        ) { mode ->
            when (mode) {
                "SUPPORT" -> Box(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    AdminSupportAndNewsTab(adminActor, members, supportTickets, adminViewModel)
                }
                "SETTINGS" -> Box(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    AdminSettingsAndAuditTab(
                        adminActor = adminActor,
                        currentAdminIdentifier = currentAdminIdentifier,
                        settings = settings,
                        auditLogs = auditLogs,
                        adminViewModel = adminViewModel,
                        onUpdateAdminCredentials = onUpdateAdminCredentials
                    )
                }
                else -> AdminMembersTab(
                    members = members,
                    wallets = wallets,
                    tasks = tasks,
                    initialFilter = memberFilterSeed,
                    onInspectMember = onInspectMember,
                    onQuickPay = onQuickPay,
                    onQuickAssign = onQuickAssign,
                    onMessageMember = onMessageMember
                )
            }
        }
    }
}

@Composable
private fun AdminModerationTab(
    reports: List<PostReport>,
    posts: List<SocialPost>,
    adminViewModel: AdminViewModel,
    feedViewModel: HomeFeedViewModel
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Reported Content (${reports.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (reports.isEmpty()) {
            item { EmptyStateView("No post reports", "Member-reported posts appear here for admin review.") }
        } else {
            items(reports, key = { it.id }) { rep ->
                SectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Reported by ${rep.reporterName}", style = MaterialTheme.typography.titleSmall)
                        StatusPill(rep.status, if (rep.status == ReportStatus.OPEN.name) BadgeTone.WARNING else BadgeTone.SUCCESS)
                    }
                    Text("Reason: ${rep.reason}", style = MaterialTheme.typography.bodyMedium)
                    if (!rep.postSnippet.isNullOrBlank()) {
                        Text("Post: \"${rep.postSnippet}\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (rep.status == ReportStatus.OPEN.name) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { adminViewModel.resolveReport(rep.id, ReportStatus.DISMISSED, null) }) {
                                Text("Dismiss")
                            }
                            Button(
                                onClick = { adminViewModel.resolveReport(rep.id, ReportStatus.REVIEWED, rep.postId) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) { Text("Remove Post") }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Quick Feed Controls (${posts.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(posts.take(20), key = { "mod_${it.id}" }) { post ->
            SectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${post.authorName} (${post.authorMemberCode})", style = MaterialTheme.typography.titleSmall)
                        Text(post.text.ifBlank { "[Photo Post]" }, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Row {
                        IconButton(onClick = { feedViewModel.togglePin(post.id, !post.pinned) }) {
                            Icon(Icons.Filled.PushPin, contentDescription = "Pin", tint = if (post.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        }
                        IconButton(onClick = { feedViewModel.deletePost(post.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSupportAndNewsTab(
    adminActor: UserProfile,
    members: List<UserProfile>,
    tickets: List<SupportTicket>,
    adminViewModel: AdminViewModel
) {
    var announceTitle by remember { mutableStateOf("") }
    var announceBody by remember { mutableStateOf("") }
    var announcePriority by remember { mutableStateOf("NORMAL") }
    var replyTarget by remember { mutableStateOf<SupportTicket?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Publish Team Announcement", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = announceTitle, onValueChange = { announceTitle = it }, label = { Text("Announcement Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = announceBody, onValueChange = { announceBody = it }, label = { Text("Announcement Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = announcePriority == "NORMAL", onClick = { announcePriority = "NORMAL" }, label = { Text("NORMAL") })
                    FilterChip(selected = announcePriority == "URGENT", onClick = { announcePriority = "URGENT" }, label = { Text("URGENT") })
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            adminViewModel.publishAnnouncement(
                                announceTitle, announceBody, announcePriority,
                                members.map { it.uid }, adminActor
                            ) {
                                announceTitle = ""
                                announceBody = ""
                            }
                        },
                        enabled = announceTitle.trim().length >= 2 && announceBody.trim().length >= 2
                    ) { Text("Publish") }
                }
            }
        }

        item {
            Text("Support Tickets (${tickets.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (tickets.isEmpty()) {
            item { EmptyStateView("No support tickets", "Member support requests appear here.") }
        } else {
            items(tickets, key = { it.id }) { tk ->
                SectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${tk.ticketCode} · ${tk.memberName} (${tk.memberCode})", style = MaterialTheme.typography.titleSmall)
                        StatusPill(tk.status, if (tk.statusEnum == TicketStatus.RESOLVED) BadgeTone.SUCCESS else BadgeTone.WARNING)
                    }
                    Text("${tk.category}: ${tk.description}", style = MaterialTheme.typography.bodySmall)
                    if (!tk.adminReply.isNullOrBlank()) {
                        Text("Reply: ${tk.adminReply}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { replyTarget = tk }) { Text("Reply / Update Status") }
                }
            }
        }
    }

    val activeTk = replyTarget
    if (activeTk != null) {
        var replyText by remember { mutableStateOf(activeTk.adminReply.orEmpty()) }
        var status by remember { mutableStateOf(TicketStatus.RESOLVED) }
        AlertDialog(
            onDismissRequest = { replyTarget = null },
            title = { Text("Reply ${activeTk.ticketCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(activeTk.description, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TicketStatus.entries.forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.name) })
                        }
                    }
                    OutlinedTextField(value = replyText, onValueChange = { replyText = it }, label = { Text("Admin Reply *") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        adminViewModel.replySupportTicket(activeTk, replyText, status, adminActor) {
                            replyTarget = null
                        }
                    },
                    enabled = replyText.isNotBlank()
                ) { Text("Send Reply") }
            },
            dismissButton = { TextButton(onClick = { replyTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminSettingsAndAuditTab(
    adminActor: UserProfile,
    currentAdminIdentifier: String,
    settings: AppSettings,
    auditLogs: List<AuditLog>,
    adminViewModel: AdminViewModel,
    onUpdateAdminCredentials: (newIdentifier: String, newPassword: String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit
) {
    var appName by remember(settings.appName) { mutableStateOf(settings.appName) }
    var bannerText by remember(settings.announcement) { mutableStateOf(settings.announcement) }
    var minWdStr by remember(settings.minWithdrawalAmount) { mutableStateOf(settings.minWithdrawalAmount.toString()) }
    var replyHoursStr by remember(settings.supportReplyTargetHours) { mutableStateOf(settings.supportReplyTargetHours.toString()) }
    var telegramUrl by remember(settings.telegramUrl) { mutableStateOf(settings.telegramUrl) }
    var maintenance by remember(settings.maintenanceMode) { mutableStateOf(settings.maintenanceMode) }
    var allowReg by remember(settings.allowRegistration) { mutableStateOf(settings.allowRegistration) }
    var requireApproval by remember(settings.requireAdminApproval) { mutableStateOf(settings.requireAdminApproval) }
    var allowPost by remember(settings.allowPosting) { mutableStateOf(settings.allowPosting) }
    var termsText by remember(settings.termsSummary) { mutableStateOf(settings.termsSummary) }
    var privacyText by remember(settings.privacySummary) { mutableStateOf(settings.privacySummary) }

    var updateEnabled by remember(settings.updateEnabled) { mutableStateOf(settings.updateEnabled) }
    var latestVersionCodeStr by remember(settings.latestVersionCode) { mutableStateOf(settings.latestVersionCode.toString()) }
    var latestVersionName by remember(settings.latestVersionName) { mutableStateOf(settings.latestVersionName) }
    var updateTitle by remember(settings.updateTitle) { mutableStateOf(settings.updateTitle) }
    var updateNotes by remember(settings.updateNotes) { mutableStateOf(settings.updateNotes) }
    var updateDownloadUrl by remember(settings.updateDownloadUrl) { mutableStateOf(settings.updateDownloadUrl) }
    var releaseValidationError by remember { mutableStateOf<String?>(null) }
    var showPreviewUpdateDialog by remember { mutableStateOf(false) }

    var newAdminId by remember(currentAdminIdentifier) { mutableStateOf(currentAdminIdentifier) }
    var newAdminPass by remember { mutableStateOf("") }
    var showAdminPass by remember { mutableStateOf(false) }
    var credError by remember { mutableStateOf<String?>(null) }

    var geminiKeyInput by remember(settings.geminiApiKey) { mutableStateOf("") }
    var showGeminiKey by remember { mutableStateOf(false) }
    var geminiKeyStatusMsg by remember { mutableStateOf<String?>(null) }
    var geminiKeyStatusOk by remember { mutableStateOf(true) }
    var isTestingGeminiKey by remember { mutableStateOf(false) }
    var isSavingGeminiKey by remember { mutableStateOf(false) }
    val activeSavedKey = settings.geminiApiKey.ifBlank { GeminiDirectRestClient.currentRuntimeApiKey() }
    val isAiKeyReady = GeminiDirectRestClient.isConfigured() || activeSavedKey.length >= 16

    val supabaseConnected = remember { SupabaseStorageHelper.isConfigured() }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (supabaseConnected) Icons.Filled.CloudDone else Icons.Filled.CloudQueue,
                            contentDescription = null,
                            tint = if (supabaseConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Cloud Sync",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    StatusPill(
                        label = if (supabaseConnected) "Connected" else "Setup Needed",
                        tone = if (supabaseConnected) BadgeTone.SUCCESS else BadgeTone.WARNING
                    )
                }
            }
        }

        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        ColorfulCircleIconBadge(
                            icon = Icons.Filled.AutoAwesome,
                            contentDescription = "Gemini AI Key",
                            gradientColors = YteemIconGradients.GoldAmber,
                            containerSize = 32.dp,
                            iconSize = 18.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                "Gemini AI Key",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (activeSavedKey.isNotBlank()) {
                                Text(
                                    GeminiDirectRestClient.maskKeyForDisplay(activeSavedKey),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    StatusPill(
                        label = if (isAiKeyReady) "Active" else "Not Set",
                        tone = if (isAiKeyReady) BadgeTone.SUCCESS else BadgeTone.WARNING
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = geminiKeyInput,
                    onValueChange = {
                        geminiKeyInput = it.trim().take(256)
                        geminiKeyStatusMsg = null
                    },
                    label = { Text("Gemini / Vertex API Key") },
                    placeholder = { Text("AQ.... or AIza...") },
                    singleLine = true,
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                            Icon(
                                imageVector = if (showGeminiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showGeminiKey) "Hide API key" else "Show API key"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("admin_gemini_api_key_input")
                )
                if (!geminiKeyStatusMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = geminiKeyStatusMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (geminiKeyStatusOk) StatusSuccess else MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            isTestingGeminiKey = true
                            geminiKeyStatusMsg = null
                            adminViewModel.testGeminiApiKey(geminiKeyInput) { ok, msg ->
                                isTestingGeminiKey = false
                                geminiKeyStatusOk = ok
                                geminiKeyStatusMsg = msg
                            }
                        },
                        enabled = !isTestingGeminiKey && (geminiKeyInput.length >= 16 || isAiKeyReady),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("admin_gemini_api_key_test_button")
                    ) {
                        Text(if (isTestingGeminiKey) "Testing..." else "Test")
                    }
                    Button(
                        onClick = {
                            isSavingGeminiKey = true
                            geminiKeyStatusMsg = null
                            adminViewModel.saveGeminiApiKey(geminiKeyInput, adminActor) { ok, msg ->
                                isSavingGeminiKey = false
                                geminiKeyStatusOk = ok
                                geminiKeyStatusMsg = msg
                                if (ok) geminiKeyInput = ""
                            }
                        },
                        enabled = !isSavingGeminiKey && geminiKeyInput.length >= 16,
                        modifier = Modifier
                            .weight(1.4f)
                            .minimumInteractiveComponentSize()
                            .testTag("admin_gemini_api_key_save_button")
                    ) {
                        Text(if (isSavingGeminiKey) "Saving..." else "Save Forever")
                    }
                }
            }
        }

        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Admin Login", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newAdminId,
                    onValueChange = { input ->
                        credError = null
                        newAdminId = input.filter { it.isLetterOrDigit() || it in "._-+" }.take(60)
                    },
                    label = { Text("Admin Username or Mobile Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_settings_identifier_input")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = newAdminPass,
                    onValueChange = { newAdminPass = it; credError = null },
                    label = { Text("New Admin Password (min 6 chars)") },
                    singleLine = true,
                    visualTransformation = if (showAdminPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showAdminPass = !showAdminPass }) {
                            Icon(
                                imageVector = if (showAdminPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showAdminPass) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("admin_settings_password_input")
                )
                if (!credError.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(credError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onUpdateAdminCredentials(
                            newAdminId,
                            newAdminPass,
                            { err -> credError = err },
                            { newAdminPass = ""; credError = null }
                        )
                    },
                    enabled = newAdminId.trim().length >= 3 && newAdminPass.length >= 6,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Update Admin Login") }
            }
        }

        item {
            AdminLiveUpdateStudioCard(
                settings = settings,
                adminActor = adminActor,
                adminViewModel = adminViewModel
            )
        }

        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                "APK Release",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(
                        label = if (updateEnabled) "Live ON" else "Paused",
                        tone = if (updateEnabled) BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                    )
                }
                Spacer(Modifier.height(8.dp))
                AdminSwitchRow("Live Update Popup", updateEnabled) {
                    updateEnabled = it
                    releaseValidationError = null
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = latestVersionCodeStr,
                        onValueChange = { ch ->
                            latestVersionCodeStr = ch.filter { it.isDigit() }.take(6)
                            releaseValidationError = null
                        },
                        label = { Text("Latest Version Code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("admin_update_version_code_input")
                    )
                    OutlinedTextField(
                        value = latestVersionName,
                        onValueChange = {
                            latestVersionName = it.take(24)
                            releaseValidationError = null
                        },
                        label = { Text("Version Name") },
                        placeholder = { Text("2.0") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("admin_update_version_name_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val nextCode = (latestVersionCodeStr.toIntOrNull() ?: BuildConfig.VERSION_CODE) + 1
                            latestVersionCodeStr = nextCode.toString()
                            releaseValidationError = null
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("+1")
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = updateTitle,
                    onValueChange = { updateTitle = it.take(120) },
                    label = { Text("Popup Title") },
                    placeholder = { Text("Naya Update Taiyar Hai!") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_update_title_input")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = updateNotes,
                    onValueChange = { updateNotes = it.take(1500) },
                    label = { Text("What's New (Release Notes)") },
                    placeholder = { Text("• Fast AI replies\n• Naye features aur bug fixes") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("admin_update_notes_input")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = updateDownloadUrl,
                    onValueChange = {
                        updateDownloadUrl = it.trim().take(600)
                        releaseValidationError = null
                    },
                    label = { Text("Official APK Download Link (https://...)") },
                    placeholder = { Text("https://your-site.com/yteem-v2.apk") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_update_url_input")
                )
                if (!releaseValidationError.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        releaseValidationError ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showPreviewUpdateDialog = true },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("admin_update_preview_button")
                    ) {
                        Text("Preview Popup")
                    }
                    Button(
                        onClick = {
                            val parsedCode = latestVersionCodeStr.toIntOrNull()
                            val validationErr = AppUpdateEvaluator.validateAdminReleaseConfig(
                                updateEnabled = updateEnabled,
                                versionCode = parsedCode,
                                versionName = latestVersionName,
                                downloadUrl = updateDownloadUrl
                            )
                            if (validationErr != null) {
                                releaseValidationError = validationErr
                            } else {
                                releaseValidationError = null
                                adminViewModel.saveGlobalSettings(
                                    settings.copy(
                                        updateEnabled = updateEnabled,
                                        latestVersionCode = parsedCode ?: BuildConfig.VERSION_CODE,
                                        latestVersionName = latestVersionName.trim().ifBlank { BuildConfig.VERSION_NAME },
                                        updateTitle = updateTitle.trim().ifBlank { "Naya Update Taiyar Hai!" },
                                        updateNotes = updateNotes.trim(),
                                        updateDownloadUrl = updateDownloadUrl.trim()
                                    ),
                                    adminActor
                                )
                            }
                        },
                        modifier = Modifier.weight(1.3f).minimumInteractiveComponentSize().testTag("admin_update_publish_button")
                    ) {
                        Text(if (updateEnabled) "Publish Live Update" else "Save Release Info")
                    }
                }
            }
        }

        item {
            SectionCard {
                Text("Global Platform Controls", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = appName, onValueChange = { appName = it }, label = { Text("App Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = bannerText, onValueChange = { bannerText = it }, label = { Text("Pinned Home Banner Text") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = telegramUrl,
                    onValueChange = { telegramUrl = it },
                    label = { Text("Telegram Channel Link") },
                    placeholder = { Text("https://t.me/yourchannel") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minWdStr,
                        onValueChange = { ch -> minWdStr = ch.filter { it.isDigit() } },
                        label = { Text("Min Payout ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = replyHoursStr,
                        onValueChange = { ch -> replyHoursStr = ch.filter { it.isDigit() } },
                        label = { Text("Support SLA Hours") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(6.dp))
                AdminSwitchRow("Maintenance Mode (Locks non-admins)", maintenance) { maintenance = it }
                AdminSwitchRow("Allow New Registrations", allowReg) { allowReg = it }
                AdminSwitchRow("Require Admin Approval on Signup", requireApproval) { requireApproval = it }
                AdminSwitchRow("Allow Posting on Home Feed", allowPost) { allowPost = it }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = termsText, onValueChange = { termsText = it }, label = { Text("Terms Summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = privacyText, onValueChange = { privacyText = it }, label = { Text("Privacy Summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        adminViewModel.saveGlobalSettings(
                            settings.copy(
                                appName = appName.ifBlank { "yteem" },
                                announcement = bannerText,
                                maintenanceMode = maintenance,
                                allowRegistration = allowReg,
                                requireAdminApproval = requireApproval,
                                allowPosting = allowPost,
                                minWithdrawalAmount = minWdStr.toLongOrNull() ?: 100L,
                                supportReplyTargetHours = replyHoursStr.toLongOrNull() ?: 2L,
                                telegramUrl = telegramUrl.trim().ifBlank { "https://t.me/yteemofficial" },
                                termsSummary = termsText,
                                privacySummary = privacyText
                            ),
                            adminActor
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Global Settings") }
            }
        }

        item {
            Text("Admin Audit Logs (${auditLogs.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(auditLogs.take(30), key = { it.id }) { log ->
            SectionCard {
                Text("${log.action} · ${log.targetType}", style = MaterialTheme.typography.titleSmall)
                Text(log.details, style = MaterialTheme.typography.bodySmall)
                Text("${log.actorName} · ${formatTimestamp(log.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (showPreviewUpdateDialog) {
        val previewSettings = settings.copy(
            updateEnabled = true,
            latestVersionCode = latestVersionCodeStr.toIntOrNull() ?: (BuildConfig.VERSION_CODE + 1),
            latestVersionName = latestVersionName.trim().ifBlank { "${BuildConfig.VERSION_NAME}+" },
            updateTitle = updateTitle.trim().ifBlank { "Naya Update Taiyar Hai!" },
            updateNotes = updateNotes.trim(),
            updateDownloadUrl = updateDownloadUrl.trim()
        )
        InAppUpdateOverlayDialog(
            installedVersionName = BuildConfig.VERSION_NAME,
            installedVersionCode = BuildConfig.VERSION_CODE,
            settings = previewSettings,
            isAdminPreview = true,
            onFeedback = {},
            onDismissLater = { showPreviewUpdateDialog = false }
        )
    }
}

@Composable
private fun AdminSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

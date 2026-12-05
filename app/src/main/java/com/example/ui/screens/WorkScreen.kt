package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CreatorRecord
import com.example.data.model.PersonalNote
import com.example.data.model.SubmissionStatus
import com.example.data.model.TargetPeriod
import com.example.data.model.TaskCampaign
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPlatform
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WorkTarget
import com.example.data.model.WorkTask
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDeadlineCountdown
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.InstagramPink
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.WalletViewModel
import com.example.ui.viewmodel.WorkViewModel
import java.util.Calendar

enum class WorkSection(val label: String) {
    CREATOR_HUB("Creator Tasks"),
    SUBMISSIONS("My Submissions"),
    REWARDS("Rewards & Referrals"),
    OVERVIEW("Overview"),
    TASKS("Assigned Tasks"),
    CREATORS("Creators"),
    TARGETS("Targets"),
    HISTORY("History & Stats"),
    CALENDAR_TOOLS("Calendar & Tools")
}

@Composable
fun WorkScreen(
    profile: UserProfile,
    workViewModel: WorkViewModel,
    walletViewModel: WalletViewModel,
    onOpenWallet: () -> Unit,
    onOpenSupport: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val campaignsState by workViewModel.campaigns.collectAsStateWithLifecycle()
    val submissionsState by workViewModel.submissions.collectAsStateWithLifecycle()
    val isBusy by workViewModel.isBusy.collectAsStateWithLifecycle()
    val walletState by walletViewModel.myWallet.collectAsStateWithLifecycle()
    val txState by walletViewModel.transactions.collectAsStateWithLifecycle()
    val tasksState by workViewModel.tasks.collectAsStateWithLifecycle()
    val creatorsState by workViewModel.creators.collectAsStateWithLifecycle()
    val targetsState by workViewModel.targets.collectAsStateWithLifecycle()
    val notesState by workViewModel.personalNotes.collectAsStateWithLifecycle()

    var activeSection by remember { mutableStateOf(WorkSection.CREATOR_HUB) }
    var selectedTask by remember { mutableStateOf<WorkTask?>(null) }
    var submitTargetCampaign by remember { mutableStateOf<TaskCampaign?>(null) }
    var showRewardChartDialog by remember { mutableStateOf(false) }
    var showSocialProfileDialog by remember { mutableStateOf(false) }

    val campaigns = (campaignsState as? UiState.Success)?.data ?: emptyList()
    val submissions = (submissionsState as? UiState.Success)?.data ?: emptyList()
    val wallet = (walletState as? UiState.Success)?.data ?: Wallet(memberUid = profile.uid, memberCode = profile.memberCode)
    val transactions = (txState as? UiState.Success)?.data ?: emptyList()
    val tasks = (tasksState as? UiState.Success)?.data ?: emptyList()
    val creators = (creatorsState as? UiState.Success)?.data ?: emptyList()
    val targets = (targetsState as? UiState.Success)?.data ?: emptyList()
    val notes = (notesState as? UiState.Success)?.data ?: emptyList()

    val pendingSubmissionsCount = submissions.count { it.statusEnum == SubmissionStatus.PENDING }

    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkSection.entries.forEach { sec ->
                    val label = if (sec == WorkSection.SUBMISSIONS && pendingSubmissionsCount > 0) {
                        "${sec.label} ($pendingSubmissionsCount)"
                    } else {
                        sec.label
                    }
                    FilterChip(
                        selected = activeSection == sec,
                        onClick = { activeSection = sec },
                        label = { Text(label) },
                        modifier = Modifier.testTag("work_tab_${sec.name.lowercase()}")
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).widthIn(max = 760.dp).fillMaxWidth()) {
            when (activeSection) {
                WorkSection.CREATOR_HUB -> {
                    when (campaignsState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        is UiState.Error -> EmptyStateView("Unable to load creator tasks", (campaignsState as UiState.Error).message)
                        is UiState.Success -> CreatorTasksHubPane(
                            profile = profile,
                            wallet = wallet,
                            campaigns = campaigns,
                            submissions = submissions,
                            onSelectCampaign = { submitTargetCampaign = it },
                            onShowRewardChart = { showRewardChartDialog = true },
                            onEditSocialHandles = { showSocialProfileDialog = true },
                            onOpenWallet = onOpenWallet,
                            onOpenSupport = onOpenSupport,
                            onShowToast = onShowToast
                        )
                    }
                }
                WorkSection.SUBMISSIONS -> {
                    when (submissionsState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        is UiState.Error -> EmptyStateView("Unable to load submissions", (submissionsState as UiState.Error).message)
                        is UiState.Success -> MySubmissionsPane(
                            submissions = submissions,
                            onShowToast = onShowToast
                        )
                    }
                }
                WorkSection.REWARDS -> RewardsReferralsAndReportsPane(
                    profile = profile,
                    wallet = wallet,
                    submissions = submissions,
                    transactions = transactions,
                    isBusy = isBusy,
                    onClaimReferral = { code, onDone -> workViewModel.claimReferralCode(code, onDone) },
                    onOpenWallet = onOpenWallet,
                    onShowToast = onShowToast
                )
                else -> {
                    when (tasksState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        is UiState.Error -> EmptyStateView("Unable to load work data", (tasksState as UiState.Error).message)
                        is UiState.Success -> {
                            when (activeSection) {
                                WorkSection.OVERVIEW -> WorkOverviewPane(
                                    tasks = tasks,
                                    targets = targets,
                                    creators = creators,
                                    onSelectTask = {
                                        workViewModel.selectTaskForComments(it.id)
                                        selectedTask = it
                                    },
                                    onJumpSection = { activeSection = it }
                                )
                                WorkSection.TASKS -> TasksManagementPane(
                                    tasks = tasks,
                                    onSelectTask = {
                                        workViewModel.selectTaskForComments(it.id)
                                        selectedTask = it
                                    },
                                    onToggleSave = { task ->
                                        workViewModel.toggleTaskFlags(task.id, !task.isSaved, task.isImportant)
                                    },
                                    onToggleImportant = { task ->
                                        workViewModel.toggleTaskFlags(task.id, task.isSaved, !task.isImportant)
                                    }
                                )
                                WorkSection.CREATORS -> CreatorsRegisterPane(
                                    profile = profile,
                                    creators = creators,
                                    workViewModel = workViewModel
                                )
                                WorkSection.TARGETS -> TargetsPane(targets = targets)
                                WorkSection.HISTORY -> HistoryAndAnalyticsPane(
                                    profile = profile,
                                    tasks = tasks,
                                    targets = targets,
                                    creators = creators,
                                    onShowToast = onShowToast
                                )
                                WorkSection.CALENDAR_TOOLS -> CalendarAndToolsPane(
                                    tasks = tasks,
                                    targets = targets,
                                    notes = notes,
                                    workViewModel = workViewModel,
                                    onSelectTask = {
                                        workViewModel.selectTaskForComments(it.id)
                                        selectedTask = it
                                    }
                                )
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
    }

    submitTargetCampaign?.let { campaign ->
        SubmitTaskLinkDialog(
            campaign = campaign,
            profile = profile,
            existingSubmissions = submissions,
            isBusy = isBusy,
            onSubmit = { url ->
                workViewModel.submitCampaignLink(campaign, url) {
                    submitTargetCampaign = null
                }
            },
            onDismiss = { submitTargetCampaign = null }
        )
    }

    if (showRewardChartDialog) {
        AlertDialog(
            onDismissRequest = { showRewardChartDialog = false },
            title = { Text("Instagram Story Rewards") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    InstagramRewardChartCard(
                        verifiedFollowers = profile.verifiedFollowers,
                        followersVerified = profile.followersVerified
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showRewardChartDialog = false }) { Text("Close") }
            }
        )
    }

    if (showSocialProfileDialog) {
        CreatorSocialProfileDialog(
            profile = profile,
            isBusy = isBusy,
            onSave = { ig, yt, fb ->
                workViewModel.updateCreatorSocialLinks(ig, yt, fb) {
                    showSocialProfileDialog = false
                }
            },
            onDismiss = { showSocialProfileDialog = false }
        )
    }

    val openTask = selectedTask?.let { cur -> tasks.firstOrNull { it.id == cur.id } ?: cur }
    if (openTask != null) {
        val commentsState by workViewModel.activeTaskComments.collectAsStateWithLifecycle()
        val remarks = (commentsState as? UiState.Success)?.data ?: emptyList()
        TaskDetailAndSubmissionSheet(
            task = openTask,
            profile = profile,
            remarks = remarks,
            workViewModel = workViewModel,
            onDismiss = {
                workViewModel.selectTaskForComments(null)
                selectedTask = null
            }
        )
    }
}

@Composable
private fun CreatorTasksHubPane(
    profile: UserProfile,
    wallet: Wallet,
    campaigns: List<TaskCampaign>,
    submissions: List<TaskSubmission>,
    onSelectCampaign: (TaskCampaign) -> Unit,
    onShowRewardChart: () -> Unit,
    onEditSocialHandles: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenSupport: () -> Unit,
    onShowToast: (String) -> Unit
) {
    var selectedPlatform by remember { mutableStateOf<TaskPlatform?>(null) }
    var selectedCategory by remember { mutableStateOf<TaskCategory?>(null) }

    val availableCategories = remember(selectedPlatform) {
        selectedPlatform?.supportedCategories() ?: TaskCategory.entries
    }

    val filteredCampaigns = remember(campaigns, selectedPlatform, selectedCategory) {
        campaigns.filter { c ->
            (selectedPlatform == null || c.platformEnum == selectedPlatform) &&
                (selectedCategory == null || c.categoryEnum == selectedCategory)
        }
    }

    val latestSubmissionByCampaign = remember(submissions) {
        submissions.groupBy { it.campaignId }.mapValues { (_, list) ->
            list.maxByOrNull { it.createdAt?.seconds ?: 0L }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CreatorDashboardHeroCard(
                profile = profile,
                wallet = wallet,
                submissions = submissions,
                onEditSocialHandles = onEditSocialHandles,
                onOpenWallet = onOpenWallet,
                onOpenSupport = onOpenSupport
            )
        }

        // Platform selector row with vibrant platform colors
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Choose Any Task (${filteredCampaigns.size} Live)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = InstagramPink.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, InstagramPink.copy(alpha = 0.35f)),
                        modifier = Modifier.clickable { onShowRewardChart() }.testTag("open_ig_chart_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = InstagramPink, modifier = Modifier.size(14.dp))
                            Text("IG Chart", style = MaterialTheme.typography.labelSmall, color = InstagramPink, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedPlatform == null,
                        onClick = {
                            selectedPlatform = null
                            selectedCategory = null
                        },
                        label = { Text("All (${campaigns.size})") },
                        modifier = Modifier.testTag("platform_filter_all")
                    )
                    TaskPlatform.entries.forEach { platform ->
                        val count = campaigns.count { it.platformEnum == platform }
                        val accent = platformAccentColor(platform)
                        FilterChip(
                            selected = selectedPlatform == platform,
                            onClick = {
                                selectedPlatform = platform
                                if (selectedCategory != null && selectedCategory !in platform.supportedCategories()) {
                                    selectedCategory = null
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = platformIcon(platform),
                                    contentDescription = platform.displayName,
                                    tint = if (selectedPlatform == platform) Color.White else accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("${platform.displayName} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier.testTag("platform_filter_${platform.name.lowercase()}")
                        )
                    }
                }

                // Category filter chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All Categories") }
                    )
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.displayName) },
                            modifier = Modifier.testTag("category_filter_${cat.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (filteredCampaigns.isEmpty()) {
            item {
                EmptyStateView(
                    title = "No live tasks in this category",
                    subtitle = "Switch platforms or check back soon — new YouTube, Instagram, and Facebook creator tasks appear here automatically."
                )
            }
        } else {
            items(filteredCampaigns, key = { it.id }) { campaign ->
                CreatorCampaignCard(
                    campaign = campaign,
                    profile = profile,
                    mySubmission = latestSubmissionByCampaign[campaign.id],
                    onSubmitClick = { onSelectCampaign(campaign) },
                    onShowRewardChart = onShowRewardChart,
                    onShowToast = onShowToast
                )
            }
        }
    }
}

@Composable
private fun WorkOverviewPane(
    tasks: List<WorkTask>,
    targets: List<WorkTarget>,
    creators: List<CreatorRecord>,
    onSelectTask: (WorkTask) -> Unit,
    onJumpSection: (WorkSection) -> Unit
) {
    val nowMs = System.currentTimeMillis()
    val todayCal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
    }
    val todayStartMs = todayCal.timeInMillis

    val todayTasks = tasks.filter { (it.createdAt?.toDate()?.time ?: 0L) >= todayStartMs || (it.deadlineAt?.toDate()?.time ?: 0L) >= todayStartMs }
    val completed = tasks.count { it.statusEnum == TaskStatus.APPROVED }
    val pending = tasks.count { it.statusEnum == TaskStatus.PENDING || it.statusEnum == TaskStatus.ACCEPTED }
    val inProgress = tasks.count { it.statusEnum == TaskStatus.IN_PROGRESS || it.statusEnum == TaskStatus.PAUSED || it.statusEnum == TaskStatus.SUBMITTED }
    val rejected = tasks.count { it.statusEnum == TaskStatus.REJECTED }
    val overdue = tasks.count {
        val dl = it.deadlineAt?.toDate()?.time ?: Long.MAX_VALUE
        dl < nowMs && it.statusEnum !in listOf(TaskStatus.APPROVED, TaskStatus.CANCELLED)
    }
    val dailyTarget = targets.firstOrNull { it.periodEnum == TargetPeriod.DAILY } ?: targets.firstOrNull()

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Today's Work", "${todayTasks.size}", Icons.Filled.Assignment, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricTile("Total Assigned", "${tasks.size}", Icons.Filled.Flag, StatusInfo, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Completed", "$completed", Icons.Filled.CheckCircle, StatusSuccess, Modifier.weight(1f))
                MetricTile("Pending", "$pending", Icons.Filled.HourglassEmpty, StatusWarning, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("In Progress", "$inProgress", Icons.Filled.PlayArrow, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricTile("Rejected / Overdue", "$rejected / $overdue", Icons.Filled.Warning, StatusError, Modifier.weight(1f))
            }
        }

        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.TrackChanges, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Today's Target", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "View All",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onJumpSection(WorkSection.TARGETS) }
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (dailyTarget == null) {
                    Text("No active target assigned yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val pct = dailyTarget.percentage
                    val remaining = (dailyTarget.targetValue - dailyTarget.achievedValue).coerceAtLeast(0L)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "${dailyTarget.achievedValue} / ${dailyTarget.targetValue}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(99.dp)),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Assigned: ${dailyTarget.targetValue}", style = MaterialTheme.typography.labelSmall)
                        Text("Completed: ${dailyTarget.achievedValue}", style = MaterialTheme.typography.labelSmall)
                        Text("Remaining: $remaining", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        val upcoming = tasks.filter { it.statusEnum !in listOf(TaskStatus.APPROVED, TaskStatus.CANCELLED) }
            .sortedBy { it.deadlineAt?.seconds ?: Long.MAX_VALUE }
            .take(4)

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Upcoming Deadlines & Alerts", style = MaterialTheme.typography.titleMedium)
                Text("${creators.size} Creators", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { onJumpSection(WorkSection.CREATORS) })
            }
        }

        if (upcoming.isEmpty()) {
            item {
                EmptyStateView("All caught up!", "No pending or upcoming task deadlines.")
            }
        } else {
            items(upcoming, key = { it.id }) { task ->
                TaskRowCard(
                    task = task,
                    onClick = { onSelectTask(task) },
                    onToggleSave = {},
                    onToggleImportant = {},
                    showBookmarkIcons = false
                )
            }
        }
    }
}

@Composable
private fun TasksManagementPane(
    tasks: List<WorkTask>,
    onSelectTask: (WorkTask) -> Unit,
    onToggleSave: (WorkTask) -> Unit,
    onToggleImportant: (WorkTask) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var sortBy by remember { mutableStateOf("NEWEST") }

    val filtered = remember(tasks, search, statusFilter, sortBy) {
        val q = search.trim().lowercase()
        val list = tasks.filter { t ->
            val matchQ = q.isBlank() || t.taskCode.lowercase().contains(q) || t.title.lowercase().contains(q)
            val matchStatus = when (statusFilter) {
                "ALL" -> true
                "SAVED" -> t.isSaved
                "IMPORTANT" -> t.isImportant
                "DRAFTS" -> t.isDraft
                else -> t.status == statusFilter
            }
            matchQ && matchStatus
        }
        when (sortBy) {
            "DEADLINE" -> list.sortedBy { it.deadlineAt?.seconds ?: Long.MAX_VALUE }
            "PRIORITY" -> list.sortedBy {
                when (it.priorityEnum) {
                    TaskPriority.HIGH -> 0
                    TaskPriority.MEDIUM -> 1
                    TaskPriority.LOW -> 2
                }
            }
            else -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search Task ID (WT0001) or name...") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("task_search_input")
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ALL", "PENDING", "IN_PROGRESS", "SUBMITTED", "APPROVED", "REJECTED", "SAVED", "IMPORTANT", "DRAFTS").forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = st },
                    label = { Text(st.replace('_', ' ')) }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("NEWEST" to "Newest First", "DEADLINE" to "Deadline Soon", "PRIORITY" to "High Priority").forEach { (key, label) ->
                FilterChip(selected = sortBy == key, onClick = { sortBy = key }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateView("No tasks match", "Your assigned tasks appear here with their WT code and deadlines.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { task ->
                    TaskRowCard(
                        task = task,
                        onClick = { onSelectTask(task) },
                        onToggleSave = { onToggleSave(task) },
                        onToggleImportant = { onToggleImportant(task) },
                        showBookmarkIcons = true
                    )
                }
            }
        }
    }
}

@Composable
fun TaskRowCard(
    task: WorkTask,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleImportant: () -> Unit,
    showBookmarkIcons: Boolean = true
) {
    val (countdown, isOverdue) = formatDeadlineCountdown(task.deadlineAt)
    val priorityTone = when (task.priorityEnum) {
        TaskPriority.HIGH -> BadgeTone.ERROR
        TaskPriority.MEDIUM -> BadgeTone.WARNING
        TaskPriority.LOW -> BadgeTone.INFO
    }
    val statusTone = when (task.statusEnum) {
        TaskStatus.APPROVED -> BadgeTone.SUCCESS
        TaskStatus.REJECTED, TaskStatus.CANCELLED -> BadgeTone.ERROR
        TaskStatus.SUBMITTED, TaskStatus.IN_PROGRESS -> BadgeTone.INFO
        else -> BadgeTone.WARNING
    }

    SectionCard(modifier = Modifier.clickable { onClick() }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MemberCodeBadge(task.taskCode)
                StatusPill(task.priority, priorityTone)
                StatusPill(task.status.replace('_', ' '), statusTone)
            }
            if (task.rewardAmount > 0L) {
                Text(
                    text = "₹${task.rewardAmount}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = StatusSuccess,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(task.title, style = MaterialTheme.typography.titleMedium)
        if (task.instructions.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(task.instructions, style = MaterialTheme.typography.bodySmall, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Due: ${formatTimestamp(task.deadlineAt, "dd MMM, hh:mm a")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (task.statusEnum == TaskStatus.APPROVED) "Completed" else countdown,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOverdue && task.statusEnum != TaskStatus.APPROVED) StatusError else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (showBookmarkIcons) {
                Row {
                    IconButton(onClick = onToggleImportant, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = if (task.isImportant) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = "Mark important",
                            tint = if (task.isImportant) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onToggleSave, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = if (task.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = "Save task",
                            tint = if (task.isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppSettings
import com.example.data.model.SubmissionReceipt
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskCampaign
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPlatform
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LiveDynamicContentSection
import com.example.ui.components.VipSegmentedTabs
import com.example.ui.theme.InstagramPink
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.WalletViewModel
import com.example.ui.viewmodel.WorkViewModel

@Composable
fun WorkScreen(
    profile: UserProfile,
    settings: AppSettings,
    workViewModel: WorkViewModel,
    walletViewModel: WalletViewModel,
    onNavigateToTab: (Int) -> Unit = {},
    onOpenWallet: () -> Unit,
    onOpenSupport: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val campaignsState by workViewModel.campaigns.collectAsStateWithLifecycle()
    val submissionsState by workViewModel.submissions.collectAsStateWithLifecycle()
    val isBusy by workViewModel.isBusy.collectAsStateWithLifecycle()
    val walletState by walletViewModel.myWallet.collectAsStateWithLifecycle()
    val txState by walletViewModel.transactions.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(0) }
    var submitTargetCampaign by remember { mutableStateOf<TaskCampaign?>(null) }
    var submittedReceipt by remember { mutableStateOf<SubmissionReceipt?>(null) }
    var inlineLatestReceipt by remember { mutableStateOf<SubmissionReceipt?>(null) }
    var showRewardChartDialog by remember { mutableStateOf(false) }
    var showSocialProfileDialog by remember { mutableStateOf(false) }

    val campaigns = (campaignsState as? UiState.Success)?.data ?: emptyList()
    val submissions = (submissionsState as? UiState.Success)?.data ?: emptyList()
    val wallet = (walletState as? UiState.Success)?.data ?: Wallet(memberUid = profile.uid, memberCode = profile.memberCode)
    val transactions = (txState as? UiState.Success)?.data ?: emptyList()
    val pendingCount = submissions.count { it.statusEnum == SubmissionStatus.PENDING }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Minimal 2-pill top switcher: Tasks vs My Submissions
        Box(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            VipSegmentedTabs(
                tabs = listOf(
                    "Earn Tasks",
                    if (pendingCount > 0) "My Submissions ($pendingCount)" else "My Submissions"
                ),
                selectedIndex = activeTab,
                onSelect = { activeTab = it }
            )
        }

        Box(modifier = Modifier.weight(1f).widthIn(max = 760.dp).fillMaxWidth()) {
            if (activeTab == 0) {
                when (campaignsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> EmptyStateView("Unable to load tasks", (campaignsState as UiState.Error).message)
                    is UiState.Success -> SelfSubmitPlatformTasksPane(
                        profile = profile,
                        settings = settings,
                        wallet = wallet,
                        campaigns = campaigns,
                        submissions = submissions,
                        inlineLatestReceipt = inlineLatestReceipt,
                        isBusy = isBusy,
                        onInlineSubmit = { platform, category, campaign, link ->
                            workViewModel.submitDirectTask(platform, category, campaign, link) { receipt ->
                                inlineLatestReceipt = receipt
                            }
                        },
                        onSelectCampaignDialog = {
                            submittedReceipt = null
                            submitTargetCampaign = it
                        },
                        onClaimReward = { workViewModel.claimSubmissionReward(it) },
                        onShowRewardChart = { showRewardChartDialog = true },
                        onEditSocialHandles = { showSocialProfileDialog = true },
                        onNavigateToTab = onNavigateToTab,
                        onOpenWallet = onOpenWallet,
                        onOpenSupport = onOpenSupport,
                        onShowToast = onShowToast
                    )
                }
            } else {
                when (submissionsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> EmptyStateView("Unable to load submissions", (submissionsState as UiState.Error).message)
                    is UiState.Success -> CreatorHistoryAndStatsPane(
                        profile = profile,
                        wallet = wallet,
                        submissions = submissions,
                        transactions = transactions,
                        isBusy = isBusy,
                        onClaimReward = { workViewModel.claimSubmissionReward(it) },
                        onOpenWallet = onOpenWallet,
                        onShowToast = onShowToast
                    )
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
            submittedReceipt = submittedReceipt,
            onSubmit = { url ->
                workViewModel.submitCampaignLink(campaign, url) { receipt ->
                    submittedReceipt = receipt
                    inlineLatestReceipt = receipt
                }
            },
            onDismiss = {
                submittedReceipt = null
                submitTargetCampaign = null
            }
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
}

@Composable
private fun SelfSubmitPlatformTasksPane(
    profile: UserProfile,
    settings: AppSettings,
    wallet: Wallet,
    campaigns: List<TaskCampaign>,
    submissions: List<TaskSubmission>,
    inlineLatestReceipt: SubmissionReceipt?,
    isBusy: Boolean,
    onInlineSubmit: (TaskPlatform, TaskCategory, TaskCampaign?, String) -> Unit,
    onSelectCampaignDialog: (TaskCampaign) -> Unit,
    onClaimReward: (TaskSubmission) -> Unit,
    onShowRewardChart: () -> Unit,
    onEditSocialHandles: () -> Unit,
    onNavigateToTab: (Int) -> Unit,
    onOpenWallet: () -> Unit,
    onOpenSupport: () -> Unit,
    onShowToast: (String) -> Unit
) {
    // Dedicated separate tabs for YouTube, Instagram, and Facebook
    var selectedPlatform by remember { mutableStateOf(TaskPlatform.YOUTUBE) }
    var selectedCategory by remember { mutableStateOf(TaskPlatform.YOUTUBE.supportedCategories().first()) }
    var pickedCampaignId by remember { mutableStateOf<String?>(null) }

    val availableCategories = remember(selectedPlatform) {
        selectedPlatform.supportedCategories()
    }
    val activeCategory = if (selectedCategory in availableCategories) selectedCategory else availableCategories.first()

    val platformCounts = remember(campaigns) {
        TaskPlatform.entries.associateWith { p -> campaigns.count { it.platformEnum == p } }
    }

    val matchingCampaigns = remember(campaigns, selectedPlatform, activeCategory) {
        campaigns.filter { c ->
            c.platformEnum == selectedPlatform && c.categoryEnum == activeCategory
        }
    }

    val activeCampaign = remember(matchingCampaigns, pickedCampaignId) {
        matchingCampaigns.firstOrNull { it.id == pickedCampaignId } ?: matchingCampaigns.firstOrNull()
    }

    val latestSubmissionByCampaign = remember(submissions) {
        submissions.groupBy { it.campaignId }.mapValues { (_, list) ->
            list.maxByOrNull { it.createdAt?.seconds ?: 0L }
        }
    }

    // Active submission for the selected Platform + Task Type (or picked campaign)
    val activeInlineSubmission = remember(submissions, selectedPlatform, activeCategory, activeCampaign) {
        if (activeCampaign != null) {
            latestSubmissionByCampaign[activeCampaign.id]
        } else {
            submissions
                .filter { it.platformEnum == selectedPlatform && it.categoryEnum == activeCategory }
                .maxByOrNull { it.createdAt?.seconds ?: 0L }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "vip_hero_card") {
            CreatorDashboardHeroCard(
                profile = profile,
                wallet = wallet,
                submissions = submissions,
                onEditSocialHandles = onEditSocialHandles,
                onOpenWallet = onOpenWallet,
                onOpenSupport = onOpenSupport
            )
        }

        // Server-Driven Live Offers, Promo Banners & Custom Spotlight Cards (Updated Live In-App)
        item(key = "live_dynamic_offers_spotlight") {
            LiveDynamicContentSection(
                settings = settings,
                onNavigateToTab = onNavigateToTab,
                onOpenSupport = onOpenSupport,
                onShowToast = onShowToast
            )
        }

        // Flagship Platform Tabs with Real Authentic Brand Icons: YouTube | Instagram | Facebook
        item(key = "dedicated_platform_tabs") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TaskPlatform.entries.forEach { platform ->
                        val isSelected = selectedPlatform == platform
                        val accent = platformAccentColor(platform)
                        val count = platformCounts[platform] ?: 0
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Transparent,
                            border = BorderStroke(
                                width = if (isSelected) 0.dp else 1.2.dp,
                                color = if (isSelected) Color.Transparent else accent.copy(alpha = 0.3f)
                            ),
                            shadowElevation = if (isSelected) 6.dp else 1.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    selectedPlatform = platform
                                    selectedCategory = platform.supportedCategories().first()
                                    pickedCampaignId = null
                                }
                                .testTag("platform_tab_${platform.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isSelected) Modifier.background(platformHeaderBrush(platform))
                                        else Modifier.background(MaterialTheme.colorScheme.surface)
                                    )
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White,
                                        shadowElevation = if (isSelected) 3.dp else 1.dp,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(5.dp)) {
                                            PlatformBrandIcon(platform = platform, size = 26.dp)
                                        }
                                    }
                                    Text(
                                        text = platform.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = if (isSelected) Color.White.copy(alpha = 0.24f) else accent.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = if (count > 0) "$count Live" else "Ready",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Task Type Switcher (Story Task / Reel Task / Video Task) + Reward Chart shortcut
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedPlatform.displayName} · ${activeCategory.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (selectedPlatform == TaskPlatform.INSTAGRAM && settings.parsedLiveFeatureFlags.showStoryRewardChart) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = InstagramPink.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, InstagramPink.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { onShowRewardChart() }
                                .testTag("open_ig_chart_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = InstagramPink, modifier = Modifier.size(14.dp))
                                Text("Reward Chart", style = MaterialTheme.typography.labelSmall, color = InstagramPink, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (availableCategories.size > 1) {
                    val catTabs = availableCategories.map { it.displayName }
                    val selectedIdx = availableCategories.indexOf(activeCategory).coerceAtLeast(0)
                    VipSegmentedTabs(
                        tabs = catTabs,
                        selectedIndex = selectedIdx,
                        onSelect = { idx ->
                            availableCategories.getOrNull(idx)?.let {
                                selectedCategory = it
                                pickedCampaignId = null
                            }
                        }
                    )
                }
            }
        }

        // Telegram Button + Inline Task Submission Section IMMEDIATELY below it
        item(key = "telegram_and_inline_submission") {
            InlineTelegramAndSubmissionSection(
                selectedPlatform = selectedPlatform,
                selectedCategory = activeCategory,
                matchingCampaigns = matchingCampaigns,
                selectedCampaign = activeCampaign,
                onSelectCampaign = { pickedCampaignId = it.id },
                profile = profile,
                allSubmissions = submissions,
                activeSubmission = activeInlineSubmission,
                latestReceipt = inlineLatestReceipt,
                telegramUrl = settings.telegramUrl,
                isBusy = isBusy,
                onSubmitLink = { url ->
                    onInlineSubmit(selectedPlatform, activeCategory, activeCampaign, url)
                },
                onClaimReward = onClaimReward,
                onShowToast = onShowToast
            )
        }

        // Optional Live Task Cards List below (for inspecting instructions, deadlines & story videos)
        if (matchingCampaigns.isNotEmpty()) {
            item(key = "live_tasks_heading") {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Active ${selectedPlatform.displayName} ${activeCategory.displayName}s (${matchingCampaigns.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(matchingCampaigns, key = { it.id }) { campaign ->
                CreatorCampaignCard(
                    campaign = campaign,
                    profile = profile,
                    mySubmission = latestSubmissionByCampaign[campaign.id],
                    isBusy = isBusy,
                    onSubmitClick = { onSelectCampaignDialog(campaign) },
                    onClaimReward = onClaimReward,
                    onShowRewardChart = onShowRewardChart,
                    onShowToast = onShowToast
                )
            }
        }
    }
}

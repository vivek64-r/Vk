package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import java.util.Calendar
import com.example.data.model.CreatorLevel
import com.example.data.model.CreatorLevelCalculator
import com.example.data.model.InstagramStoryRewardChart
import com.example.data.model.SubmissionReceipt
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskCampaign
import com.example.data.model.TaskCategory
import com.example.data.model.TaskLinkValidator
import com.example.data.model.TaskPlatform
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.formatCountdownHms
import com.example.data.repository.ServerClock
import kotlinx.coroutines.delay
import com.example.ui.components.BadgeTone
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDeadlineCountdown
import com.example.ui.theme.BlueDeep
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.FacebookBlue
import com.example.ui.theme.InstagramOrange
import com.example.ui.theme.InstagramPink
import com.example.ui.theme.InstagramPurple
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LevelBronze
import com.example.ui.theme.LevelGold
import com.example.ui.theme.LevelPlatinum
import com.example.ui.theme.LevelSilver
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VipViolet
import com.example.ui.theme.YouTubeRed

fun platformAccentColor(platform: TaskPlatform): Color = when (platform) {
    TaskPlatform.YOUTUBE -> YouTubeRed
    TaskPlatform.INSTAGRAM -> InstagramPink
    TaskPlatform.FACEBOOK -> FacebookBlue
}

fun platformHeaderBrush(platform: TaskPlatform): Brush = when (platform) {
    TaskPlatform.YOUTUBE -> Brush.horizontalGradient(listOf(YouTubeRed, OrangeAccent))
    TaskPlatform.INSTAGRAM -> Brush.horizontalGradient(listOf(InstagramPurple, InstagramPink, InstagramOrange))
    TaskPlatform.FACEBOOK -> Brush.horizontalGradient(listOf(BlueDeep, FacebookBlue))
}

fun platformIcon(platform: TaskPlatform): ImageVector = when (platform) {
    TaskPlatform.YOUTUBE -> Icons.Filled.PlayCircleFilled
    TaskPlatform.INSTAGRAM -> Icons.Filled.CameraAlt
    TaskPlatform.FACEBOOK -> Icons.Filled.Public
}

@Composable
fun PlatformBrandIcon(
    platform: TaskPlatform,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val resId = when (platform) {
        TaskPlatform.YOUTUBE -> R.drawable.ic_brand_youtube
        TaskPlatform.INSTAGRAM -> R.drawable.ic_brand_instagram
        TaskPlatform.FACEBOOK -> R.drawable.ic_brand_facebook
    }
    Image(
        painter = painterResource(id = resId),
        contentDescription = platform.displayName,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

fun creatorLevelColor(level: CreatorLevel): Color = when (level) {
    CreatorLevel.BRONZE -> LevelBronze
    CreatorLevel.SILVER -> LevelSilver
    CreatorLevel.GOLD -> LevelGold
    CreatorLevel.PLATINUM -> LevelPlatinum
}

fun openExternalLinkSafe(context: android.content.Context, rawUrl: String, onError: (String) -> Unit) {
    val clean = rawUrl.trim()
    val url = if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) clean else "https://$clean"
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }.onFailure {
        onError("Unable to open link")
    }
}

@Composable
fun CreatorDashboardHeroCard(
    profile: UserProfile,
    wallet: Wallet,
    submissions: List<TaskSubmission>,
    onEditSocialHandles: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenSupport: () -> Unit
) {
    val todayStartMillis = remember(submissions.size) {
        Calendar.getInstance().apply {
            timeInMillis = ServerClock.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val todaySubmissions = remember(submissions, todayStartMillis) {
        submissions.filter { (it.createdAt?.toDate()?.time ?: 0L) >= todayStartMillis }
    }
    val todayTotalCount = todaySubmissions.size
    val todayPendingCount = todaySubmissions.count { it.statusEnum == SubmissionStatus.PENDING }
    val todayApprovedCount = todaySubmissions.count { it.statusEnum == SubmissionStatus.APPROVED }
    val todayRejectedCount = todaySubmissions.count { it.statusEnum == SubmissionStatus.REJECTED }
    val allTimeApprovedCount = remember(submissions) {
        submissions.count { it.statusEnum == SubmissionStatus.APPROVED }
    }
    val todayEarned = remember(submissions, todayStartMillis) {
        submissions.filter {
            it.statusEnum == SubmissionStatus.APPROVED &&
                (it.reviewedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L) >= todayStartMillis
        }.sumOf { it.calculatedReward }
    }
    val levelInfo = remember(allTimeApprovedCount, profile.totalCompletedWork, wallet.totalEarning) {
        CreatorLevelCalculator.evaluate(
            approvedTasks = maxOf(allTimeApprovedCount, profile.totalCompletedWork.toInt()),
            totalEarnings = wallet.totalEarning
        )
    }
    val levelColor = creatorLevelColor(levelInfo.level)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 6.dp,
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        com.example.ui.theme.VipGoldBright.copy(alpha = 0.65f),
                        com.example.ui.theme.VipMagenta.copy(alpha = 0.5f),
                        com.example.ui.theme.VipCyan.copy(alpha = 0.45f)
                    )
                )
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                com.example.ui.theme.VipObsidian,
                                com.example.ui.theme.VipObsidianMid,
                                com.example.ui.theme.VipViolet,
                                com.example.ui.theme.VipMagenta
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "yteem VIP",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = com.example.ui.theme.VipGoldBright
                                )
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = levelColor.copy(alpha = 0.92f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.EmojiEvents, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                        Text(
                                            text = levelInfo.level.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = profile.fullName.ifBlank { "Member" },
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Earnings Strip with Today prominently highlighted
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HeroMoneyStat("Today", "₹${CreatorLevelCalculator.formatInr(todayEarned)}")
                            HeroMoneyStat("Available", "₹${CreatorLevelCalculator.formatInr(wallet.availableBalance)}")
                            HeroMoneyStat("Total", "₹${CreatorLevelCalculator.formatInr(wallet.totalEarning)}")
                        }
                    }

                    // Quick Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenWallet() }
                                .testTag("creator_open_wallet_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.AccountBalanceWallet, null, tint = BlueDeep, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Wallet", style = MaterialTheme.typography.labelMedium, color = BlueDeep, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(0.75f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenSupport() }
                                .testTag("creator_open_support_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.SupportAgent, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Help", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Today's 4-Stat Task Counter Row
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Today,
                    contentDescription = "Today",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Today",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactStatChip("Total", "$todayTotalCount", StatusInfo, Icons.Filled.TaskAlt, Modifier.weight(1f))
                CompactStatChip("Pending", "$todayPendingCount", StatusWarning, Icons.Filled.HourglassTop, Modifier.weight(1f))
                CompactStatChip("Approved", "$todayApprovedCount", StatusSuccess, Icons.Filled.CheckCircle, Modifier.weight(1f))
                CompactStatChip("Rejected", "$todayRejectedCount", StatusError, Icons.Filled.Close, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroMoneyStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
private fun CompactStatChip(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
fun CreatorCampaignCard(
    campaign: TaskCampaign,
    profile: UserProfile,
    mySubmission: TaskSubmission?,
    isBusy: Boolean,
    onSubmitClick: () -> Unit,
    onClaimReward: (TaskSubmission) -> Unit,
    onShowRewardChart: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val platform = campaign.platformEnum
    val category = campaign.categoryEnum
    val accent = platformAccentColor(platform)
    val reward = campaign.displayRewardFor(profile.verifiedFollowers)
    val (countdown, isOverdue) = formatDeadlineCountdown(campaign.deadlineAt)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().testTag("campaign_card_${campaign.campaignCode}")
    ) {
        Column {
            // Colorful Platform Header Ribbon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(platformHeaderBrush(platform))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                                PlatformBrandIcon(platform = platform, size = 24.dp)
                            }
                        }
                        Column {
                            Text(
                                text = "${platform.displayName} · ${category.displayName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = campaign.campaignCode,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    // Reward Display Pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = if (campaign.isIgStoryChart) "₹${CreatorLevelCalculator.formatInr(reward)}"
                                else if (reward > 0L) "₹${CreatorLevelCalculator.formatInr(reward)}" else "View Based",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = StatusSuccess
                            )
                            Text(
                                text = if (platform == TaskPlatform.YOUTUBE) "Views" else "Reward",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(campaign.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)

                if (campaign.instructions.isNotBlank()) {
                    Text(
                        text = campaign.instructions,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Story Video Button OR Compact Original Video Tag
                if (category == TaskCategory.STORY_TASK) {
                    if (!campaign.videoUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { openExternalLinkSafe(context, campaign.videoUrl, onShowToast) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, accent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Watch / Download Story Video", color = accent, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.09f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (platform == TaskPlatform.YOUTUBE) "Original YouTube Video · Genuine Views"
                                else "Original ${platform.displayName} Reel",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                    }
                    if (!campaign.videoUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { openExternalLinkSafe(context, campaign.videoUrl, onShowToast) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reference Video", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Deadline Pill + Chart link
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (isOverdue && campaign.deadlineAt != null) StatusError.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Schedule,
                                contentDescription = "Deadline",
                                tint = if (isOverdue && campaign.deadlineAt != null) StatusError else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (campaign.deadlineAt != null) countdown else "Open",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOverdue && campaign.deadlineAt != null) StatusError else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (campaign.isIgStoryChart) {
                        Text(
                            text = "Reward Chart →",
                            style = MaterialTheme.typography.labelMedium,
                            color = InstagramPink,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.clickable { onShowRewardChart() }
                        )
                    }
                }

                // Submission Status + Live 5-Hour Countdown + One-Time Claim Reward
                if (mySubmission != null) {
                    SubmissionTimerAndClaimBlock(
                        submission = mySubmission,
                        isBusy = isBusy,
                        onClaimReward = onClaimReward,
                        onShowToast = onShowToast
                    )
                }

                if (mySubmission == null || mySubmission.statusEnum == SubmissionStatus.REJECTED) {
                    Button(
                        onClick = onSubmitClick,
                        enabled = !(isOverdue && campaign.deadlineAt != null),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("submit_campaign_btn_${campaign.campaignCode}")
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (mySubmission?.statusEnum == SubmissionStatus.REJECTED) "Submit New Link" else "Submit Link",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubmissionTimerAndClaimBlock(
    submission: TaskSubmission,
    isBusy: Boolean,
    onClaimReward: (TaskSubmission) -> Unit,
    onShowToast: (String) -> Unit,
    showSubmissionHeader: Boolean = true
) {
    val unlockAtMs = remember(submission.id, submission.claimUnlockAt, submission.createdAt) {
        submission.effectiveClaimUnlockMillis()
    }
    var remainingMs by remember(submission.id, unlockAtMs) {
        mutableLongStateOf((unlockAtMs - ServerClock.currentTimeMillis()).coerceAtLeast(0L))
    }

    LaunchedEffect(submission.id, unlockAtMs, submission.status, submission.rewardClaimed) {
        if (submission.statusEnum == SubmissionStatus.REJECTED || submission.rewardClaimed) {
            remainingMs = 0L
            return@LaunchedEffect
        }
        while (true) {
            val left = (unlockAtMs - ServerClock.currentTimeMillis()).coerceAtLeast(0L)
            remainingMs = left
            if (left <= 0L) break
            delay(1000L)
        }
    }

    val tone = when {
        submission.statusEnum == SubmissionStatus.REJECTED -> BadgeTone.ERROR
        submission.statusEnum == SubmissionStatus.APPROVED -> BadgeTone.SUCCESS
        else -> BadgeTone.WARNING
    }
    val statusDisplayLabel = when {
        submission.statusEnum == SubmissionStatus.REJECTED -> "REJECTED"
        submission.statusEnum == SubmissionStatus.APPROVED && submission.rewardClaimed -> "REWARD CLAIMED"
        submission.statusEnum == SubmissionStatus.APPROVED -> "APPROVED"
        else -> "PENDING VERIFICATION"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            submission.statusEnum == SubmissionStatus.REJECTED -> StatusError.copy(alpha = 0.10f)
            submission.statusEnum == SubmissionStatus.APPROVED -> StatusSuccess.copy(alpha = 0.10f)
            else -> StatusWarning.copy(alpha = 0.11f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                submission.statusEnum == SubmissionStatus.REJECTED -> StatusError.copy(alpha = 0.28f)
                submission.statusEnum == SubmissionStatus.APPROVED -> StatusSuccess.copy(alpha = 0.30f)
                else -> StatusWarning.copy(alpha = 0.32f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showSubmissionHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MemberCodeBadge("ID: ${submission.submissionCode}")
                        StatusPill(statusDisplayLabel, tone)
                    }
                    if (submission.calculatedReward > 0L) {
                        Text(
                            text = if (submission.rewardClaimed) "+₹${CreatorLevelCalculator.formatInr(submission.calculatedReward)}"
                            else "₹${CreatorLevelCalculator.formatInr(submission.calculatedReward)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = if (submission.statusEnum == SubmissionStatus.APPROVED) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            when {
                // REJECTED: No countdown, no Claim Reward button
                submission.statusEnum == SubmissionStatus.REJECTED -> {
                    if (!submission.rejectionReason.isNullOrBlank()) {
                        Text(
                            text = "Reason: ${submission.rejectionReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // APPROVED & ALREADY CLAIMED (strictly one-time per submission)
                submission.statusEnum == SubmissionStatus.APPROVED && submission.rewardClaimed -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                        Text(
                            text = "₹${CreatorLevelCalculator.formatInr(submission.calculatedReward)} credited to Wallet",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusSuccess,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // COUNTDOWN RUNNING (05:00:00 -> 00:00:01)
                remainingMs > 0L -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Timer,
                                    contentDescription = "Countdown",
                                    tint = if (submission.statusEnum == SubmissionStatus.APPROVED) StatusSuccess else VipViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (submission.statusEnum == SubmissionStatus.APPROVED) "Approved · Claim in"
                                    else "Claim Reward in",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = formatCountdownHms(remainingMs),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Black,
                                color = if (submission.statusEnum == SubmissionStatus.APPROVED) StatusSuccess else VipViolet,
                                modifier = Modifier.testTag("claim_countdown_${submission.submissionCode}")
                            )
                        }
                    }
                }

                // COUNTDOWN COMPLETED (00:00:00) -> Show "Claim Reward" Button
                else -> {
                    val isApproved = submission.statusEnum == SubmissionStatus.APPROVED
                    if (isApproved) {
                        Button(
                            onClick = { onClaimReward(submission) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("claim_reward_btn_${submission.submissionCode}")
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Claim Reward · ₹${CreatorLevelCalculator.formatInr(submission.calculatedReward)}",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                onShowToast("Pending verification. Reward credits only after approval.")
                            },
                            border = BorderStroke(1.2.dp, StatusWarning),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("claim_reward_pending_btn_${submission.submissionCode}")
                        ) {
                            Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Claim Reward (Awaiting Approval)",
                                color = StatusWarning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SubmitTaskLinkDialog(
    campaign: TaskCampaign,
    profile: UserProfile,
    existingSubmissions: List<TaskSubmission>,
    isBusy: Boolean,
    submittedReceipt: SubmissionReceipt?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var link by remember(campaign.id) { mutableStateOf("") }
    val normalized = remember(link) { TaskLinkValidator.normalizeLink(link) }
    val domainError = remember(link, campaign.platformEnum) {
        if (link.isBlank()) null else TaskLinkValidator.validatePlatformLink(campaign.platformEnum, link)
    }
    val isDuplicateLocal = remember(normalized, existingSubmissions) {
        normalized.length >= 6 && existingSubmissions.any {
            it.normalizedLink == normalized && it.statusEnum != SubmissionStatus.REJECTED
        }
    }
    val expectedReward = campaign.displayRewardFor(profile.verifiedFollowers)
    val accent = platformAccentColor(campaign.platformEnum)

    if (submittedReceipt != null) {
        var receiptRemainingMs by remember(submittedReceipt.id, submittedReceipt.claimUnlockAtMillis) {
            mutableLongStateOf((submittedReceipt.claimUnlockAtMillis - ServerClock.currentTimeMillis()).coerceAtLeast(0L))
        }
        LaunchedEffect(submittedReceipt.id, submittedReceipt.claimUnlockAtMillis) {
            while (true) {
                val left = (submittedReceipt.claimUnlockAtMillis - ServerClock.currentTimeMillis()).coerceAtLeast(0L)
                receiptRemainingMs = left
                if (left <= 0L) break
                delay(1000L)
            }
        }
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusSuccess)
                    Text("Submitted!", fontWeight = FontWeight.ExtraBold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Submission ID", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MemberCodeBadge(submittedReceipt.submissionCode)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        StatusPill("PENDING VERIFICATION", BadgeTone.WARNING)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        PlatformBrandIcon(platform = submittedReceipt.platform, size = 20.dp)
                        Text(
                            text = "${submittedReceipt.platform.displayName} · ${submittedReceipt.category.displayName}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VipViolet.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, VipViolet.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Claim Reward Countdown", style = MaterialTheme.typography.labelMedium, color = VipViolet, fontWeight = FontWeight.Bold)
                            Text(
                                text = formatCountdownHms(receiptRemainingMs),
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Black,
                                color = VipViolet
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                    modifier = Modifier.testTag("submission_receipt_done_btn")
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlatformBrandIcon(platform = campaign.platformEnum, size = 26.dp)
                Text("Submit Task Link", fontWeight = FontWeight.ExtraBold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Auto-filled Platform & Task Type (read-only from selected task)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            PlatformBrandIcon(platform = campaign.platformEnum, size = 16.dp)
                            Text(
                                text = campaign.platformEnum.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = accent
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = campaign.categoryEnum.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Text(campaign.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (campaign.platformEnum != TaskPlatform.INSTAGRAM && expectedReward > 0L) {
                    Text(
                        text = "Reward: ₹${CreatorLevelCalculator.formatInr(expectedReward)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = StatusSuccess,
                        fontWeight = FontWeight.Bold
                    )
                }

                // ONLY Published Story / Reel / Video Link (NO Profile Link, NO Screenshot Upload)
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    label = {
                        Text(
                            when (campaign.categoryEnum) {
                                TaskCategory.STORY_TASK -> "Published Story Link *"
                                TaskCategory.REEL_TASK -> "Published Reel Link *"
                                TaskCategory.VIDEO_TASK -> "Published Video Link *"
                            }
                        )
                    },
                    placeholder = {
                        Text(
                            when (campaign.platformEnum) {
                                TaskPlatform.YOUTUBE -> "https://youtube.com/watch?v=..."
                                TaskPlatform.INSTAGRAM -> "https://instagram.com/..."
                                TaskPlatform.FACEBOOK -> "https://facebook.com/..."
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                    isError = domainError != null || isDuplicateLocal,
                    supportingText = {
                        when {
                            isDuplicateLocal -> Text("Duplicate link", color = StatusError)
                            domainError != null -> Text(domainError, color = StatusError)
                            else -> Text("5h Claim countdown starts on submit")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("campaign_link_input")
                )

                AnimatedVisibility(visible = isBusy) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Submitting...", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(link.trim()) },
                enabled = !isBusy && link.isNotBlank() && domainError == null && !isDuplicateLocal,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier.testTag("confirm_submit_link_btn")
            ) {
                Text("Submit for Verification", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        }
    )
}

@Composable
fun InstagramRewardChartCard(verifiedFollowers: Long, followersVerified: Boolean) {
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = InstagramPink)
            Text("Instagram Story Reward Chart", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = InstagramPink.copy(alpha = 0.08f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Followers", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = InstagramPink)
                Text("Story Reward", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = InstagramPink)
            }
        }
        Spacer(Modifier.height(4.dp))
        InstagramStoryRewardChart.tiers.forEachIndexed { idx, tier ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tier.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "₹${CreatorLevelCalculator.formatInr(tier.rewardInr)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = StatusSuccess
                )
            }
            if (idx < InstagramStoryRewardChart.tiers.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
            }
        }
    }
}

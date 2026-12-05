package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CreatorLevel
import com.example.data.model.CreatorLevelCalculator
import com.example.data.model.InstagramStoryRewardChart
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskCampaign
import com.example.data.model.TaskCategory
import com.example.data.model.TaskLinkValidator
import com.example.data.model.TaskPlatform
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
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
    val totalCount = submissions.size
    val pendingCount = submissions.count { it.statusEnum == SubmissionStatus.PENDING }
    val approvedCount = submissions.count { it.statusEnum == SubmissionStatus.APPROVED }
    val rejectedCount = submissions.count { it.statusEnum == SubmissionStatus.REJECTED }
    val levelInfo = remember(approvedCount, profile.totalCompletedWork, wallet.totalEarning) {
        CreatorLevelCalculator.evaluate(
            approvedTasks = maxOf(approvedCount, profile.totalCompletedWork.toInt()),
            totalEarnings = wallet.totalEarning
        )
    }
    val levelColor = creatorLevelColor(levelInfo.level)
    val igReward = InstagramStoryRewardChart.rewardForFollowers(profile.verifiedFollowers)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(BlueDeep, BluePrimary, InstagramPurple)
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                    text = "Creator Studio",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = levelColor.copy(alpha = 0.92f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
                                text = profile.fullName.ifBlank { "Creator" },
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onEditSocialHandles() }
                                .testTag("creator_followers_chip")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (profile.followersVerified) {
                                        Icon(Icons.Filled.Verified, contentDescription = "Verified followers", tint = Color(0xFF4ADE80), modifier = Modifier.size(14.dp))
                                    }
                                    Text(
                                        text = "${InstagramStoryRewardChart.formatFollowers(profile.verifiedFollowers)} Followers",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = if (profile.followersVerified) "IG Story: ₹${CreatorLevelCalculator.formatInr(igReward)}" else "Tap to link socials",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    // Level Progress Bar
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { levelInfo.progressFraction },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(99.dp)),
                            color = Color(0xFFFBBF24),
                            trackColor = Color.White.copy(alpha = 0.22f)
                        )
                        Text(
                            text = levelInfo.nextRequirementHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    // Earnings Strip
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HeroMoneyStat("Total Earned", "₹${CreatorLevelCalculator.formatInr(wallet.totalEarning)}")
                            HeroMoneyStat("Available", "₹${CreatorLevelCalculator.formatInr(wallet.availableBalance)}")
                            HeroMoneyStat("Pending Pay", "₹${CreatorLevelCalculator.formatInr(wallet.pendingWithdrawal)}")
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
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.AccountBalanceWallet, null, tint = BlueDeep, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Wallet & Payouts", style = MaterialTheme.typography.labelMedium, color = BlueDeep, fontWeight = FontWeight.Bold)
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
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.SupportAgent, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Help Desk", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // 4-Stat Task Counter Row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactStatChip("Total", "$totalCount", StatusInfo, Icons.Filled.TaskAlt, Modifier.weight(1f))
            CompactStatChip("Pending", "$pendingCount", StatusWarning, Icons.Filled.HourglassTop, Modifier.weight(1f))
            CompactStatChip("Approved", "$approvedCount", StatusSuccess, Icons.Filled.CheckCircle, Modifier.weight(1f))
            CompactStatChip("Rejected", "$rejectedCount", StatusError, Icons.Filled.Close, Modifier.weight(1f))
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
    onSubmitClick: () -> Unit,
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.22f)) {
                            Icon(
                                imageVector = platformIcon(platform),
                                contentDescription = platform.displayName,
                                tint = Color.White,
                                modifier = Modifier.padding(6.dp).size(18.dp)
                            )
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
                                text = if (campaign.isIgStoryChart) "Your Tier" else if (platform == TaskPlatform.YOUTUBE) "Genuine Views" else "Reward",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(campaign.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                if (campaign.instructions.isNotBlank()) {
                    Text(
                        text = campaign.instructions,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Policy / Category Guidance Chip
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.08f)
                ) {
                    Text(
                        text = when {
                            platform == TaskPlatform.YOUTUBE -> "Original YouTube video required. Genuine, policy-compliant views only — fake views are rejected."
                            category == TaskCategory.STORY_TASK -> "Post the provided video to your ${platform.displayName} Story, then paste your live Story link below."
                            else -> "Create & publish your original ${platform.displayName} Reel, then submit only the live Reel link."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                // Provided Video Link (for Story Tasks or reference links)
                if (!campaign.videoUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { openExternalLinkSafe(context, campaign.videoUrl, onShowToast) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Provided Story Video / Asset", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Meta Row: Deadline + Follower Chart Shortcut
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (campaign.deadlineAt != null) "Deadline: $countdown" else "Open Campaign",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverdue && campaign.deadlineAt != null) StatusError else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    if (campaign.isIgStoryChart) {
                        Text(
                            text = "View Follower Reward Chart",
                            style = MaterialTheme.typography.labelMedium,
                            color = InstagramPink,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onShowRewardChart() }
                        )
                    }
                }

                // Submission Status Banner OR Submit Link Button
                if (mySubmission != null) {
                    val tone = when (mySubmission.statusEnum) {
                        SubmissionStatus.APPROVED -> BadgeTone.SUCCESS
                        SubmissionStatus.REJECTED -> BadgeTone.ERROR
                        SubmissionStatus.PENDING -> BadgeTone.WARNING
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when (mySubmission.statusEnum) {
                            SubmissionStatus.APPROVED -> StatusSuccess.copy(alpha = 0.1f)
                            SubmissionStatus.REJECTED -> StatusError.copy(alpha = 0.1f)
                            SubmissionStatus.PENDING -> StatusWarning.copy(alpha = 0.1f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MemberCodeBadge(mySubmission.submissionCode)
                                    StatusPill(mySubmission.status, tone)
                                }
                                if (mySubmission.calculatedReward > 0L) {
                                    Text(
                                        text = if (mySubmission.statusEnum == SubmissionStatus.APPROVED) "+₹${CreatorLevelCalculator.formatInr(mySubmission.calculatedReward)} Credited"
                                        else "Est. ₹${CreatorLevelCalculator.formatInr(mySubmission.calculatedReward)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = if (mySubmission.statusEnum == SubmissionStatus.APPROVED) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (!mySubmission.rejectionReason.isNullOrBlank()) {
                                Text(
                                    text = "Rejection Reason: ${mySubmission.rejectionReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusError
                                )
                            }
                        }
                    }
                }

                if (mySubmission == null || mySubmission.statusEnum == SubmissionStatus.REJECTED) {
                    Button(
                        onClick = onSubmitClick,
                        enabled = !(isOverdue && campaign.deadlineAt != null),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("submit_campaign_btn_${campaign.campaignCode}")
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (mySubmission?.statusEnum == SubmissionStatus.REJECTED) "Submit New Link" else "Submit Task Link (No Screenshot)",
                            fontWeight = FontWeight.Bold
                        )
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
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var link by remember { mutableStateOf("") }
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

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(platformIcon(campaign.platformEnum), contentDescription = null, tint = platformAccentColor(campaign.platformEnum))
                Text("Submit ${campaign.platformEnum.displayName} Link")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(campaign.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Estimated Reward: ₹${CreatorLevelCalculator.formatInr(expectedReward)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = StatusSuccess,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (campaign.isIgStoryChart) {
                                "Based on your verified followers (${InstagramStoryRewardChart.formatFollowers(profile.verifiedFollowers)}). Reward credits to wallet after team approval."
                            } else {
                                "Link-only submission — no screenshot required. Reward credits to your wallet after team verification."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    label = { Text("Paste Live ${campaign.platformEnum.displayName} URL *") },
                    placeholder = {
                        Text(
                            when (campaign.platformEnum) {
                                TaskPlatform.YOUTUBE -> "https://youtube.com/watch?v=..."
                                TaskPlatform.INSTAGRAM -> "https://instagram.com/stories/..."
                                TaskPlatform.FACEBOOK -> "https://facebook.com/reel/..."
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                    isError = domainError != null || isDuplicateLocal,
                    supportingText = {
                        when {
                            isDuplicateLocal -> Text("Duplicate link detected — you already submitted this URL.", color = StatusError)
                            domainError != null -> Text(domainError, color = StatusError)
                            else -> Text("Duplicate links are automatically blocked.")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("campaign_link_input")
                )

                AnimatedVisibility(visible = isBusy) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Verifying & submitting link...", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(link.trim()) },
                enabled = !isBusy && link.isNotBlank() && domainError == null && !isDuplicateLocal,
                colors = ButtonDefaults.buttonColors(containerColor = platformAccentColor(campaign.platformEnum)),
                modifier = Modifier.testTag("confirm_submit_link_btn")
            ) {
                Text("Submit Link")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        }
    )
}

@Composable
fun InstagramRewardChartCard(verifiedFollowers: Long, followersVerified: Boolean) {
    val activeTier = remember(verifiedFollowers) { InstagramStoryRewardChart.tierForFollowers(verifiedFollowers) }
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = InstagramPink)
                Column {
                    Text("Instagram Story Reward Chart", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (followersVerified) "Your verified tier (${InstagramStoryRewardChart.formatFollowers(verifiedFollowers)}) is highlighted"
                        else "Based on verified followers & team approval",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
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
            val isMine = tier.label == activeTier.label
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isMine) StatusSuccess.copy(alpha = 0.12f) else Color.Transparent,
                border = if (isMine) BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.4f)) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tier.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isMine) FontWeight.Bold else FontWeight.Medium
                        )
                        if (isMine) {
                            StatusPill("YOUR TIER", BadgeTone.SUCCESS)
                        }
                    }
                    Text(
                        text = "₹${CreatorLevelCalculator.formatInr(tier.rewardInr)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (isMine) StatusSuccess else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (idx < InstagramStoryRewardChart.tiers.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
            }
        }
    }
}

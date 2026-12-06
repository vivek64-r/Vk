package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CreatorLevel
import com.example.data.model.CreatorLevelCalculator
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskPlatform
import com.example.data.model.TaskSubmission
import com.example.data.model.TxDirection
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VipSegmentedTabs
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.VipViolet
import java.util.concurrent.TimeUnit

@Composable
fun CreatorHistoryAndStatsPane(
    profile: UserProfile,
    wallet: Wallet,
    submissions: List<TaskSubmission>,
    transactions: List<WalletTransaction>,
    isBusy: Boolean,
    onClaimReward: (TaskSubmission) -> Unit,
    onOpenWallet: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    var statusFilter by remember { mutableStateOf("ALL") }

    val now = System.currentTimeMillis()
    val dayCutoff = now - TimeUnit.DAYS.toMillis(1)
    val weekCutoff = now - TimeUnit.DAYS.toMillis(7)

    val dailyApproved = submissions.filter {
        it.statusEnum == SubmissionStatus.APPROVED && (it.reviewedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L) >= dayCutoff
    }
    val weeklyApproved = submissions.filter {
        it.statusEnum == SubmissionStatus.APPROVED && (it.reviewedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L) >= weekCutoff
    }
    val levelInfo = remember(submissions, profile.totalCompletedWork, wallet.totalEarning) {
        CreatorLevelCalculator.evaluate(
            approvedTasks = maxOf(submissions.count { it.statusEnum == SubmissionStatus.APPROVED }, profile.totalCompletedWork.toInt()),
            totalEarnings = wallet.totalEarning
        )
    }
    val filteredSubs = remember(submissions, statusFilter) {
        submissions.filter { statusFilter == "ALL" || it.status == statusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // My Submissions List FIRST so user sees every submitted task status immediately!
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "My Submissions (${submissions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                val statusKeys = listOf("ALL", "PENDING", "APPROVED", "REJECTED")
                val statusLabels = listOf(
                    "All (${submissions.size})",
                    "Pending (${submissions.count { it.statusEnum == SubmissionStatus.PENDING }})",
                    "Approved (${submissions.count { it.statusEnum == SubmissionStatus.APPROVED }})",
                    "Rejected (${submissions.count { it.statusEnum == SubmissionStatus.REJECTED }})"
                )
                VipSegmentedTabs(
                    tabs = statusLabels,
                    selectedIndex = statusKeys.indexOf(statusFilter).coerceAtLeast(0),
                    onSelect = { idx -> statusFilter = statusKeys[idx] }
                )
            }
        }

        if (filteredSubs.isEmpty()) {
            item {
                EmptyStateView(
                    "No submissions yet",
                    "Submit a link from YouTube, Instagram, or Facebook."
                )
            }
        } else {
            items(filteredSubs, key = { it.id }) { sub ->
                val tone = when (sub.statusEnum) {
                    SubmissionStatus.APPROVED -> BadgeTone.SUCCESS
                    SubmissionStatus.REJECTED -> BadgeTone.ERROR
                    SubmissionStatus.PENDING -> BadgeTone.WARNING
                }
                val statusDisplay = when {
                    sub.statusEnum == SubmissionStatus.REJECTED -> "REJECTED"
                    sub.statusEnum == SubmissionStatus.APPROVED && sub.rewardClaimed -> "REWARD CLAIMED"
                    sub.statusEnum == SubmissionStatus.APPROVED -> "APPROVED"
                    else -> "PENDING VERIFICATION"
                }
                val accent = platformAccentColor(sub.platformEnum)
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PlatformBrandIcon(platform = sub.platformEnum, size = 22.dp)
                            MemberCodeBadge("ID: ${sub.submissionCode}")
                        }
                        StatusPill(statusDisplay, tone)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(sub.campaignTitle.ifBlank { sub.campaignCode }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openExternalLinkSafe(context, sub.submittedLink, onShowToast) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                        Text(
                            text = sub.submittedLink,
                            style = MaterialTheme.typography.bodySmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatTimestamp(sub.createdAt, "dd MMM, hh:mm a"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (sub.rewardClaimed) "+₹${CreatorLevelCalculator.formatInr(sub.calculatedReward)} Claimed"
                            else "Reward: ₹${CreatorLevelCalculator.formatInr(sub.calculatedReward)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (sub.statusEnum == SubmissionStatus.APPROVED) StatusSuccess else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    SubmissionTimerAndClaimBlock(
                        submission = sub,
                        isBusy = isBusy,
                        onClaimReward = onClaimReward,
                        onShowToast = onShowToast,
                        showSubmissionHeader = false
                    )
                    if (!sub.adminRemarks.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Note: ${sub.adminRemarks}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Daily & Weekly Performance
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = VipViolet)
                    Text("Your Earnings Report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReportBox(
                        title = "Today (24h)",
                        tasksCount = dailyApproved.size,
                        earnedInr = dailyApproved.sumOf { it.calculatedReward },
                        accent = StatusInfo,
                        modifier = Modifier.weight(1f)
                    )
                    ReportBox(
                        title = "Last 7 Days",
                        tasksCount = weeklyApproved.size,
                        earnedInr = weeklyApproved.sumOf { it.calculatedReward },
                        accent = StatusSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Fast 5-Hour Payout Promise
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusSuccess.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = StatusSuccess)
                    Text(
                        "5-Hour Fast Payout Target after approval",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = StatusSuccess
                    )
                }
            }
        }

        // Instagram Story 8-Tier Reward Chart
        item {
            InstagramRewardChartCard(
                verifiedFollowers = profile.verifiedFollowers,
                followersVerified = profile.followersVerified
            )
        }

        // VIP Levels
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = creatorLevelColor(levelInfo.level))
                    Text("VIP Levels", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                CreatorLevel.entries.forEach { lvl ->
                    val isCurrent = lvl == levelInfo.level
                    val color = creatorLevelColor(lvl)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCurrent) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = if (isCurrent) BorderStroke(1.dp, color.copy(alpha = 0.55f)) else null,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(lvl.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
                                }
                                Text(lvl.perkSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "${lvl.minTasks}+ tasks",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = color
                            )
                        }
                    }
                }
            }
        }

        // Recent Payment History Preview
        if (transactions.isNotEmpty()) {
            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent Credits & Payouts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = onOpenWallet) { Text("Open Wallet →") }
                    }
                    transactions.take(5).forEachIndexed { idx, tx ->
                        val isCredit = tx.directionEnum == TxDirection.CREDIT
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.reasonNote.ifBlank { tx.reasonCategory.replace('_', ' ') }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(formatTimestamp(tx.createdAt, "dd MMM, hh:mm a"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "${if (isCredit) "+" else "-"}₹${CreatorLevelCalculator.formatInr(tx.amount)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (isCredit) StatusSuccess else StatusError
                            )
                        }
                        if (idx < minOf(4, transactions.lastIndex)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportBox(
    title: String,
    tasksCount: Int,
    earnedInr: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "₹${CreatorLevelCalculator.formatInr(earnedInr)}",
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text("$tasksCount Approved", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun CreatorSocialProfileDialog(
    profile: UserProfile,
    isBusy: Boolean,
    onSave: (instagram: String, youtube: String, facebook: String) -> Unit,
    onDismiss: () -> Unit
) {
    var ig by remember(profile.uid) { mutableStateOf(profile.instagramHandle.orEmpty()) }
    var yt by remember(profile.uid) { mutableStateOf(profile.youtubeChannelUrl.orEmpty()) }
    var fb by remember(profile.uid) { mutableStateOf(profile.facebookProfileUrl.orEmpty()) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Social Profiles") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Add your social links for follower verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = ig,
                    onValueChange = { ig = it },
                    label = { Text("Instagram Username / Profile URL") },
                    placeholder = { Text("@yourhandle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = yt,
                    onValueChange = { yt = it },
                    label = { Text("YouTube Channel URL") },
                    placeholder = { Text("https://youtube.com/@yourchannel") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fb,
                    onValueChange = { fb = it },
                    label = { Text("Facebook Profile / Page URL") },
                    placeholder = { Text("https://facebook.com/yourpage") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(ig, yt, fb) },
                enabled = !isBusy
            ) { Text("Save Profiles") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        }
    )
}

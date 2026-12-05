package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.util.concurrent.TimeUnit

@Composable
fun MySubmissionsPane(
    submissions: List<TaskSubmission>,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    var statusFilter by remember { mutableStateOf("ALL") }
    var platformFilter by remember { mutableStateOf("ALL") }

    val filtered = remember(submissions, statusFilter, platformFilter) {
        submissions.filter { s ->
            (statusFilter == "ALL" || s.status == statusFilter) &&
                (platformFilter == "ALL" || s.platform == platformFilter)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "ALL" to "All (${submissions.size})",
                "PENDING" to "Pending (${submissions.count { it.statusEnum == SubmissionStatus.PENDING }})",
                "APPROVED" to "Approved (${submissions.count { it.statusEnum == SubmissionStatus.APPROVED }})",
                "REJECTED" to "Rejected (${submissions.count { it.statusEnum == SubmissionStatus.REJECTED }})"
            ).forEach { (key, label) ->
                FilterChip(selected = statusFilter == key, onClick = { statusFilter = key }, label = { Text(label) })
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(selected = platformFilter == "ALL", onClick = { platformFilter = "ALL" }, label = { Text("All Platforms") })
            TaskPlatform.entries.forEach { p ->
                FilterChip(
                    selected = platformFilter == p.name,
                    onClick = { platformFilter = p.name },
                    label = { Text(p.displayName) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateView(
                "No submissions yet",
                "Pick any YouTube, Instagram, or Facebook task and submit your live link to start earning."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { sub ->
                    val tone = when (sub.statusEnum) {
                        SubmissionStatus.APPROVED -> BadgeTone.SUCCESS
                        SubmissionStatus.REJECTED -> BadgeTone.ERROR
                        SubmissionStatus.PENDING -> BadgeTone.WARNING
                    }
                    val accent = platformAccentColor(sub.platformEnum)
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MemberCodeBadge(sub.submissionCode)
                                StatusPill("${sub.platformEnum.displayName} ${sub.categoryEnum.displayName}", BadgeTone.INFO)
                            }
                            StatusPill(sub.status, tone)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(sub.campaignTitle.ifBlank { sub.campaignCode }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { openExternalLinkSafe(context, sub.submittedLink, onShowToast) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = sub.submittedLink,
                                style = MaterialTheme.typography.bodySmall,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Submitted ${formatTimestamp(sub.createdAt, "dd MMM, hh:mm a")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (sub.statusEnum == SubmissionStatus.APPROVED) "+₹${CreatorLevelCalculator.formatInr(sub.calculatedReward)}"
                                else "Est. ₹${CreatorLevelCalculator.formatInr(sub.calculatedReward)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (sub.statusEnum == SubmissionStatus.APPROVED) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!sub.rejectionReason.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusError.copy(alpha = 0.1f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Reason: ${sub.rejectionReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusError,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        if (!sub.adminRemarks.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Review note: ${sub.adminRemarks}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RewardsReferralsAndReportsPane(
    profile: UserProfile,
    wallet: Wallet,
    submissions: List<TaskSubmission>,
    transactions: List<WalletTransaction>,
    isBusy: Boolean,
    onClaimReferral: (String, () -> Unit) -> Unit,
    onOpenWallet: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    var refInput by remember { mutableStateOf("") }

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

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 5-Hour Fast Payout Target Banner
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusSuccess.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = StatusSuccess)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fast Payout Target: Within 5 Hours", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StatusSuccess)
                        Text(
                            "Approved task rewards credit directly to your Wallet. Payout requests aim to settle within 5 hours after approval.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Daily & Weekly Earnings Report
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Daily & Weekly Creator Report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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

        // Instagram Story 8-Tier Reward Chart
        item {
            InstagramRewardChartCard(
                verifiedFollowers = profile.verifiedFollowers,
                followersVerified = profile.followersVerified
            )
        }

        // Creator Level System
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = creatorLevelColor(levelInfo.level))
                    Text("Creator Level System", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                CreatorLevel.entries.forEach { lvl ->
                    val isCurrent = lvl == levelInfo.level
                    val color = creatorLevelColor(lvl)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCurrent) color.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = if (isCurrent) BorderStroke(1.dp, color.copy(alpha = 0.5f)) else null,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(lvl.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
                                    if (isCurrent) StatusPill("CURRENT", BadgeTone.SUCCESS)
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

        // Referral Program with Eligibility Rules
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text("Creator Referral Program", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Your Referral Code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = profile.memberCode,
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Referral Code", profile.memberCode))
                            onShowToast("Referral code ${profile.memberCode} copied!")
                        }) {
                            Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        Button(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Join yteem Creator Studio and earn from YouTube, Instagram & Facebook tasks! Use my referral code: ${profile.memberCode}"
                                )
                            }
                            runCatching { context.startActivity(Intent.createChooser(send, "Share Referral Code")) }
                        }) {
                            Icon(Icons.Filled.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total Referrals: ${profile.referralCount}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Commission Earned: ₹${CreatorLevelCalculator.formatInr(wallet.referralCommission)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusSuccess,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(10.dp))
                if (profile.referredByCode.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = refInput,
                            onValueChange = { refInput = it.uppercase() },
                            label = { Text("Have a Referral Code?") },
                            placeholder = { Text("e.g. YT1042") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("claim_referral_input")
                        )
                        Button(
                            onClick = { onClaimReferral(refInput) { refInput = "" } },
                            enabled = !isBusy && refInput.trim().length >= 3,
                            modifier = Modifier.testTag("claim_referral_btn")
                        ) {
                            Text("Apply")
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StatusSuccess.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Referred by code: ${profile.referredByCode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusSuccess,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Referral Eligibility Rules", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("1. One referral code per new creator account (self-referral not allowed).", style = MaterialTheme.typography.bodySmall)
                        Text("2. Referral bonus unlocks only after the invited creator gets at least 1 task approved.", style = MaterialTheme.typography.bodySmall)
                        Text("3. Genuine accounts only — duplicate devices or fake views disqualify bonuses.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Recent Payment History Preview
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Payment History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onOpenWallet) { Text("Full Wallet →") }
                }
                if (transactions.isEmpty()) {
                    Text("Approved task rewards & payouts will appear here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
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
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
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
            Text("$tasksCount Approved Tasks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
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
        title = { Text("Creator Social Profiles") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Add your social links so our verification team can verify your follower count and unlock your Instagram Story reward tier.",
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

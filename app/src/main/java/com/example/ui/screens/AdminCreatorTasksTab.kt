package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppTimestamp
import com.example.data.model.CreatorLevelCalculator
import com.example.data.model.InstagramStoryRewardChart
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskCampaign
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPlatform
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberCodeBadge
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
import java.util.Date
import java.util.concurrent.TimeUnit

@Composable
fun AdminCampaignsManagementPane(
    campaigns: List<TaskCampaign>,
    submissions: List<TaskSubmission>,
    onEditCampaign: (TaskCampaign) -> Unit,
    onToggleEnabled: (TaskCampaign, Boolean) -> Unit,
    onDeleteCampaign: (TaskCampaign) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    var platformFilter by remember { mutableStateOf<TaskPlatform?>(null) }
    var deleteConfirm by remember { mutableStateOf<TaskCampaign?>(null) }

    val filtered = remember(campaigns, platformFilter) {
        campaigns.filter { platformFilter == null || it.platformEnum == platformFilter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = platformFilter == null,
                onClick = { platformFilter = null },
                label = { Text("All (${campaigns.size})") }
            )
            TaskPlatform.entries.forEach { p ->
                FilterChip(
                    selected = platformFilter == p,
                    onClick = { platformFilter = p },
                    label = { Text("${p.displayName} (${campaigns.count { it.platformEnum == p }})") }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateView(
                "No Creator Task Campaigns yet",
                "Tap Create Creator Task to publish YouTube Video, Instagram Story/Reel, or Facebook Story/Reel tasks."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { campaign ->
                    val subCount = submissions.count { it.campaignId == campaign.id }
                    val pendingCount = submissions.count { it.campaignId == campaign.id && it.statusEnum == SubmissionStatus.PENDING }
                    val accent = platformAccentColor(campaign.platformEnum)
                    val (countdown, _) = formatDeadlineCountdown(campaign.deadlineAt)

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(platformHeaderBrush(campaign.platformEnum))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(platformIcon(campaign.platformEnum), contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "${campaign.campaignCode} · ${campaign.platformEnum.displayName} ${campaign.categoryEnum.displayName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    StatusPill(
                                        label = if (campaign.enabled) "LIVE" else "PAUSED",
                                        tone = if (campaign.enabled) BadgeTone.SUCCESS else BadgeTone.WARNING
                                    )
                                }
                            }

                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(campaign.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (campaign.instructions.isNotBlank()) {
                                    Text(
                                        campaign.instructions,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (campaign.isIgStoryChart) "Reward: IG Follower Chart (₹15–₹50,000)"
                                        else "Reward: ₹${CreatorLevelCalculator.formatInr(campaign.rewardAmount)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = StatusSuccess,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$subCount subs" + if (pendingCount > 0) " ($pendingCount!)" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (pendingCount > 0) StatusWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = if (campaign.deadlineAt != null) "Deadline: $countdown" else "No Deadline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!campaign.videoUrl.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier.clickable { openExternalLinkSafe(context, campaign.videoUrl, onShowToast) },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                        Text(
                                            campaign.videoUrl,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Active", style = MaterialTheme.typography.labelMedium)
                                        Switch(
                                            checked = campaign.enabled,
                                            onCheckedChange = { onToggleEnabled(campaign, it) }
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { onEditCampaign(campaign) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit task", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(
                                            onClick = { deleteConfirm = campaign },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete task", tint = StatusError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteConfirm?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirm = null },
            title = { Text("Delete ${target.campaignCode}?") },
            text = { Text("This deletes the campaign and any linked submissions. Are you sure?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCampaign(target)
                        deleteConfirm = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirm = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun AdminCampaignEditorDialog(
    existing: TaskCampaign?,
    isBusy: Boolean,
    onSave: (
        platform: TaskPlatform,
        category: TaskCategory,
        title: String,
        instructions: String,
        videoUrl: String?,
        rewardAmount: Long,
        useFollowerChart: Boolean,
        enabled: Boolean,
        deadlineAt: AppTimestamp?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var platform by remember(existing?.id) { mutableStateOf(existing?.platformEnum ?: TaskPlatform.INSTAGRAM) }
    var category by remember(existing?.id) { mutableStateOf(existing?.categoryEnum ?: TaskCategory.STORY_TASK) }
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var instructions by remember(existing?.id) { mutableStateOf(existing?.instructions.orEmpty()) }
    var videoUrl by remember(existing?.id) { mutableStateOf(existing?.videoUrl.orEmpty()) }
    var useChart by remember(existing?.id) {
        mutableStateOf(existing?.useFollowerChart ?: (platform == TaskPlatform.INSTAGRAM && category == TaskCategory.STORY_TASK))
    }
    var rewardText by remember(existing?.id) { mutableStateOf(existing?.rewardAmount?.takeIf { it > 0L }?.toString().orEmpty()) }
    var deadlineDays by remember(existing?.id) { mutableStateOf(if (existing?.deadlineAt != null) 7 else 0) }
    var enabled by remember(existing?.id) { mutableStateOf(existing?.enabled ?: true) }

    val validCategories = remember(platform) { platform.supportedCategories() }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(if (existing == null) "Create Creator Task" else "Edit ${existing.campaignCode}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Platform:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskPlatform.entries.forEach { p ->
                        FilterChip(
                            selected = platform == p,
                            onClick = {
                                platform = p
                                val cats = p.supportedCategories()
                                if (category !in cats) category = cats.first()
                                useChart = (p == TaskPlatform.INSTAGRAM && category == TaskCategory.STORY_TASK)
                            },
                            label = { Text(p.displayName) }
                        )
                    }
                }

                Text("Category:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    validCategories.forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = {
                                category = c
                                useChart = (platform == TaskPlatform.INSTAGRAM && c == TaskCategory.STORY_TASK)
                            },
                            label = { Text(c.displayName) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title *") },
                    placeholder = { Text("e.g. Post Promo Video on Instagram Story") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_campaign_title_input")
                )

                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Task Instructions") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text(if (category == TaskCategory.STORY_TASK) "Admin Video Link (For Story)" else "Reference Video Link (Optional)") },
                    placeholder = { Text("https://drive.google.com/... or video URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (platform == TaskPlatform.INSTAGRAM && category == TaskCategory.STORY_TASK) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use IG Story Follower Chart", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Auto-calculates ₹15 to ₹50,000 by verified followers", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = useChart, onCheckedChange = { useChart = it })
                    }
                }

                if (!useChart) {
                    OutlinedTextField(
                        value = rewardText,
                        onValueChange = { rewardText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Reward Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Task Deadline:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "No Limit", 1 to "24h", 3 to "3 Days", 7 to "7 Days", 30 to "30 Days").forEach { (days, lbl) ->
                        FilterChip(selected = deadlineDays == days, onClick = { deadlineDays = days }, label = { Text(lbl) })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Task Immediately", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dl = if (deadlineDays > 0) {
                        AppTimestamp(Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(deadlineDays.toLong())))
                    } else null
                    onSave(
                        platform,
                        category,
                        title.trim(),
                        instructions.trim(),
                        videoUrl.trim().ifBlank { null },
                        if (useChart) 0L else (rewardText.toLongOrNull() ?: 0L),
                        useChart,
                        enabled,
                        dl
                    )
                },
                enabled = !isBusy && title.trim().length >= 3,
                modifier = Modifier.testTag("admin_save_campaign_btn")
            ) {
                if (isBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                else Text(if (existing == null) "Publish Task" else "Update Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminSubmissionsReviewPane(
    submissions: List<TaskSubmission>,
    members: List<UserProfile>,
    isBusy: Boolean,
    onReviewSubmission: (TaskSubmission, Boolean, Long?, String, String, () -> Unit) -> Unit,
    onVerifyFollowers: (UserProfile, Long, Boolean) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    var statusFilter by remember { mutableStateOf("PENDING") }
    var platformFilter by remember { mutableStateOf<TaskPlatform?>(null) }
    var reviewing by remember { mutableStateOf<TaskSubmission?>(null) }

    val membersById = remember(members) { members.associateBy { it.uid } }

    val filtered = remember(submissions, statusFilter, platformFilter) {
        submissions.filter { s ->
            (statusFilter == "ALL" || s.status == statusFilter) &&
                (platformFilter == null || s.platformEnum == platformFilter)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "PENDING" to "Pending (${submissions.count { it.statusEnum == SubmissionStatus.PENDING }})",
                "ALL" to "All (${submissions.size})",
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
            FilterChip(selected = platformFilter == null, onClick = { platformFilter = null }, label = { Text("All Platforms") })
            TaskPlatform.entries.forEach { p ->
                FilterChip(selected = platformFilter == p, onClick = { platformFilter = p }, label = { Text(p.displayName) })
            }
        }
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateView("No submissions in this queue", "Creator link submissions will appear here for instant review.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { sub ->
                    val creator = membersById[sub.creatorUid]
                    val tone = when (sub.statusEnum) {
                        SubmissionStatus.APPROVED -> BadgeTone.SUCCESS
                        SubmissionStatus.REJECTED -> BadgeTone.ERROR
                        SubmissionStatus.PENDING -> BadgeTone.WARNING
                    }
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MemberCodeBadge(sub.submissionCode)
                                Text("${sub.creatorName} (${sub.creatorCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            val adminStatusLabel = when {
                                sub.statusEnum == SubmissionStatus.APPROVED && sub.rewardClaimed -> "CLAIMED"
                                sub.statusEnum == SubmissionStatus.APPROVED -> "APPROVED · UNCLAIMED"
                                else -> sub.status
                            }
                            StatusPill(adminStatusLabel, tone)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill("${sub.platformEnum.displayName} ${sub.categoryEnum.displayName}", BadgeTone.INFO)
                            val followers = creator?.verifiedFollowers ?: sub.verifiedFollowersSnapshot
                            Text(
                                text = "${InstagramStoryRewardChart.formatFollowers(followers)} followers" +
                                    if (creator?.followersVerified == true) " ✓" else " (Unverified)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (creator?.followersVerified == true) StatusSuccess else StatusWarning,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(sub.campaignTitle.ifBlank { sub.campaignCode }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { openExternalLinkSafe(context, sub.submittedLink, onShowToast) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Link, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                sub.submittedLink,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reward: ₹${CreatorLevelCalculator.formatInr(sub.calculatedReward)} · ${formatTimestamp(sub.createdAt, "dd MMM, hh:mm a")}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = StatusSuccess,
                                fontWeight = FontWeight.Bold
                            )
                            if (sub.statusEnum == SubmissionStatus.PENDING) {
                                Button(
                                    onClick = { reviewing = sub },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) { Text("Verify & Review") }
                            }
                        }
                        if (!sub.rejectionReason.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Rejection: ${sub.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = StatusError)
                        }
                    }
                }
            }
        }
    }

    reviewing?.let { sub ->
        val creator = membersById[sub.creatorUid]
        AdminReviewSubmissionDialog(
            submission = sub,
            creator = creator,
            isBusy = isBusy,
            onVerifyFollowers = { f, v -> creator?.let { onVerifyFollowers(it, f, v) } },
            onApprove = { reward, remarks ->
                onReviewSubmission(sub, true, reward, remarks, "") { reviewing = null }
            },
            onReject = { reason, remarks ->
                onReviewSubmission(sub, false, null, remarks, reason) { reviewing = null }
            },
            onShowToast = onShowToast,
            onDismiss = { reviewing = null }
        )
    }
}

@Composable
private fun AdminReviewSubmissionDialog(
    submission: TaskSubmission,
    creator: UserProfile?,
    isBusy: Boolean,
    onVerifyFollowers: (Long, Boolean) -> Unit,
    onApprove: (finalReward: Long, remarks: String) -> Unit,
    onReject: (reason: String, remarks: String) -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var rewardText by remember(submission.id) { mutableStateOf(submission.calculatedReward.toString()) }
    var remarks by remember(submission.id) { mutableStateOf("") }
    var rejectionReason by remember(submission.id) { mutableStateOf("") }
    var followersText by remember(creator?.uid, creator?.verifiedFollowers) {
        mutableStateOf((creator?.verifiedFollowers ?: submission.verifiedFollowersSnapshot).toString())
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Verify ${submission.submissionCode}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${submission.creatorName} (${submission.creatorCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${submission.platformEnum.displayName} · ${submission.categoryEnum.displayName}", style = MaterialTheme.typography.labelMedium, color = platformAccentColor(submission.platformEnum))

                OutlinedButton(
                    onClick = { openExternalLinkSafe(context, submission.submittedLink, onShowToast) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Submitted Link to Verify", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                if (creator != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = InstagramPink.copy(alpha = 0.08f)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Quick Follower Verification", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = InstagramPink)
                            if (!creator.instagramHandle.isNullOrBlank()) {
                                Text("IG: ${creator.instagramHandle}", style = MaterialTheme.typography.labelSmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = followersText,
                                    onValueChange = { followersText = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Followers") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        val f = followersText.toLongOrNull() ?: 0L
                                        onVerifyFollowers(f, true)
                                        if (submission.platformEnum == TaskPlatform.INSTAGRAM && submission.categoryEnum == TaskCategory.STORY_TASK) {
                                            rewardText = InstagramStoryRewardChart.rewardForFollowers(f).toString()
                                        }
                                    },
                                    enabled = !isBusy
                                ) {
                                    Icon(Icons.Filled.Verified, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Verify")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = rewardText,
                    onValueChange = { rewardText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Final Credit Reward (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Verification Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rejectionReason,
                    onValueChange = { rejectionReason = it },
                    label = { Text("Rejection Reason (Required to Reject)") },
                    placeholder = { Text("e.g. Fake views, deleted story, wrong video") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onReject(rejectionReason.trim(), remarks.trim()) },
                    enabled = !isBusy && rejectionReason.trim().length >= 3,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                ) {
                    Icon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reject")
                }
                Button(
                    onClick = { onApprove(rewardText.toLongOrNull() ?: submission.calculatedReward, remarks.trim()) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
                ) {
                    Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Approve & Credit")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Close") }
        }
    )
}

@Composable
fun AdminCreatorReportsPane(
    campaigns: List<TaskCampaign>,
    submissions: List<TaskSubmission>
) {
    val now = System.currentTimeMillis()
    val dayCutoff = now - TimeUnit.DAYS.toMillis(1)
    val weekCutoff = now - TimeUnit.DAYS.toMillis(7)

    val dailyApproved = submissions.filter {
        it.statusEnum == SubmissionStatus.APPROVED && (it.reviewedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L) >= dayCutoff
    }
    val weeklyApproved = submissions.filter {
        it.statusEnum == SubmissionStatus.APPROVED && (it.reviewedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L) >= weekCutoff
    }
    val allApproved = submissions.filter { it.statusEnum == SubmissionStatus.APPROVED }
    val totalPaid = allApproved.sumOf { it.calculatedReward }

    val topCreators = remember(allApproved) {
        allApproved.groupBy { it.creatorUid }
            .map { (_, list) ->
                Triple(
                    "${list.first().creatorName} (${list.first().creatorCode})",
                    list.size,
                    list.sumOf { it.calculatedReward }
                )
            }
            .sortedByDescending { it.third }
            .take(8)
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Daily, Weekly & Total Creator Reports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminReportStatBox("Today (24h)", "${dailyApproved.size} tasks", "₹${CreatorLevelCalculator.formatInr(dailyApproved.sumOf { it.calculatedReward })}", StatusInfo, Modifier.weight(1f))
                    AdminReportStatBox("7 Days", "${weeklyApproved.size} tasks", "₹${CreatorLevelCalculator.formatInr(weeklyApproved.sumOf { it.calculatedReward })}", StatusSuccess, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminReportStatBox("All Approved", "${allApproved.size} / ${submissions.size}", "₹${CreatorLevelCalculator.formatInr(totalPaid)}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    AdminReportStatBox("Campaigns", "${campaigns.count { it.enabled }} Live", "${campaigns.size} Total", InstagramPink, Modifier.weight(1f))
                }
            }
        }

        item {
            SectionCard {
                Text("Platform Performance Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                TaskPlatform.entries.forEach { platform ->
                    val pSubs = submissions.filter { it.platformEnum == platform }
                    val pApproved = pSubs.filter { it.statusEnum == SubmissionStatus.APPROVED }
                    val pPending = pSubs.count { it.statusEnum == SubmissionStatus.PENDING }
                    val pPaid = pApproved.sumOf { it.calculatedReward }
                    val accent = platformAccentColor(platform)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(platformIcon(platform), null, tint = accent, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(platform.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent)
                                    Text("${pApproved.size} approved · $pPending pending · ${pSubs.size} total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                "₹${CreatorLevelCalculator.formatInr(pPaid)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = StatusSuccess
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionCard {
                Text("Top Earning Creators", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                if (topCreators.isEmpty()) {
                    Text("No approved creator submissions yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    topCreators.forEachIndexed { idx, (label, count, paid) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${idx + 1}. $label ($count tasks)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("₹${CreatorLevelCalculator.formatInr(paid)}", style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFamily, color = StatusSuccess, fontWeight = FontWeight.Bold)
                        }
                        if (idx < topCreators.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminReportStatBox(
    label: String,
    sub: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = accent)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

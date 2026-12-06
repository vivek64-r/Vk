package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CreatorRecord
import com.example.data.model.SubmissionStatus
import com.example.data.model.TargetPeriod
import com.example.data.model.TargetScope
import com.example.data.model.TaskCampaign
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.TaskSubmission
import com.example.data.model.TxDirection
import com.example.data.model.TxReasonCategory
import com.example.data.model.TxStatus
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.model.WithdrawalStatus
import com.example.data.model.WorkTarget
import com.example.data.model.WorkTask
import com.example.data.repository.ImageCompressionHelper
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.EncodedOrRemoteImage
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VipSegmentedTabs
import com.example.ui.components.formatDeadlineCountdown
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
import com.example.ui.viewmodel.WalletViewModel
import com.example.ui.viewmodel.WorkViewModel
import com.example.data.model.AppTimestamp
import kotlinx.coroutines.launch
import java.util.Date

@Composable
fun AdminWorkControlTab(
    adminActor: UserProfile,
    members: List<UserProfile>,
    campaigns: List<TaskCampaign>,
    submissions: List<TaskSubmission>,
    tasks: List<WorkTask>,
    creators: List<CreatorRecord>,
    targets: List<WorkTarget>,
    workViewModel: WorkViewModel,
    initialSubMode: String = "CAMPAIGNS",
    initialTaskFilter: String = "ALL",
    onInspectMember: (UserProfile) -> Unit,
    onQuickAssignForMember: (UserProfile?) -> Unit,
    onShowToast: (String) -> Unit
) {
    val isBusy by workViewModel.isBusy.collectAsStateWithLifecycle()
    var subMode by remember(initialSubMode) { mutableStateOf(initialSubMode) }
    var taskFilter by remember(initialTaskFilter) { mutableStateOf(initialTaskFilter) }
    var targetEditorExisting by remember { mutableStateOf<WorkTarget?>(null) }
    var showCreateTarget by remember { mutableStateOf(false) }
    var reviewTask by remember { mutableStateOf<WorkTask?>(null) }
    var previewImage by remember { mutableStateOf<String?>(null) }
    var showCreateCampaign by remember { mutableStateOf(false) }
    var editingCampaign by remember { mutableStateOf<TaskCampaign?>(null) }

    val submittedCount = tasks.count { it.statusEnum == TaskStatus.SUBMITTED }
    val pendingSubmissionsCount = submissions.count { it.statusEnum == SubmissionStatus.PENDING }
    val nowMs = System.currentTimeMillis()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Button(
            onClick = { showCreateCampaign = true },
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.horizontalGradient(listOf(BluePrimary, VipMagenta, OrangeAccent)))
        ) {
            Icon(Icons.Filled.AddTask, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Create Creator Task (YouTube · IG · FB)",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(Modifier.height(10.dp))

        val normalizedSub = if (subMode in listOf("CAMPAIGNS", "SUBMISSIONS", "REPORTS")) subMode else "CAMPAIGNS"
        val workTabs = listOf(
            "Campaigns (${campaigns.size})",
            if (pendingSubmissionsCount > 0) "Reviews ($pendingSubmissionsCount!)" else "Reviews (${submissions.size})",
            "Reports"
        )
        VipSegmentedTabs(
            tabs = workTabs,
            selectedIndex = when (normalizedSub) {
                "SUBMISSIONS" -> 1
                "REPORTS" -> 2
                else -> 0
            },
            onSelect = { idx ->
                subMode = when (idx) {
                    1 -> "SUBMISSIONS"
                    2 -> "REPORTS"
                    else -> "CAMPAIGNS"
                }
            }
        )

        Spacer(Modifier.height(10.dp))

        AnimatedContent(
            targetState = subMode,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "admin_work_submode",
            modifier = Modifier.weight(1f)
        ) { mode ->
            when (mode) {
                "CAMPAIGNS" -> AdminCampaignsManagementPane(
                    campaigns = campaigns,
                    submissions = submissions,
                    onEditCampaign = { editingCampaign = it },
                    onToggleEnabled = { c, en -> workViewModel.adminToggleCampaignEnabled(adminActor, c, en) },
                    onDeleteCampaign = { c -> workViewModel.adminDeleteCampaign(adminActor, c) },
                    onShowToast = onShowToast
                )
                "SUBMISSIONS" -> AdminSubmissionsReviewPane(
                    submissions = submissions,
                    members = members,
                    isBusy = isBusy,
                    onReviewSubmission = { sub, approve, reward, remarks, reason, onDone ->
                        workViewModel.adminReviewSubmission(sub, approve, reward, remarks, reason, onDone)
                    },
                    onVerifyFollowers = { member, count, verified ->
                        workViewModel.adminVerifyFollowers(member.memberCode, member.uid, count, verified)
                    },
                    onShowToast = onShowToast
                )
                "REPORTS" -> AdminCreatorReportsPane(
                    campaigns = campaigns,
                    submissions = submissions
                )
                "BY_MEMBER" -> {
                    if (members.isEmpty()) {
                        EmptyStateView("No team members yet", "Registered team members and their assigned work will appear here.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Text(
                                    text = "Who Is Assigned What — Member Workload",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(members, key = { "wm_${it.uid}" }) { member ->
                                val memberTasks = tasks.filter { it.assignedToUid == member.uid }
                                val open = memberTasks.filter {
                                    it.statusEnum in listOf(TaskStatus.PENDING, TaskStatus.ACCEPTED, TaskStatus.IN_PROGRESS, TaskStatus.PAUSED)
                                }
                                val toCheck = memberTasks.filter { it.statusEnum == TaskStatus.SUBMITTED }
                                val done = memberTasks.filter { it.statusEnum == TaskStatus.APPROVED }
                                val overdueCount = open.count { (it.deadlineAt?.toDate()?.time ?: Long.MAX_VALUE) < nowMs }

                                SectionCard(modifier = Modifier.clickable { onInspectMember(member) }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MemberAvatar(member.fullName, member.photoUrl, size = 44.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(member.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                MemberCodeBadge(member.memberCode)
                                            }
                                            Text(
                                                "Open: ${open.size} · Submitted: ${toCheck.size} · Approved: ${done.size}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (toCheck.isNotEmpty()) {
                                            StatusPill("${toCheck.size} Review", BadgeTone.INFO)
                                        } else if (overdueCount > 0) {
                                            StatusPill("$overdueCount Overdue", BadgeTone.ERROR)
                                        } else {
                                            StatusPill("${open.size} Open", if (open.isEmpty()) BadgeTone.NEUTRAL else BadgeTone.WARNING)
                                        }
                                    }

                                    val highlightTasks = (toCheck + open).take(3)
                                    if (highlightTasks.isNotEmpty()) {
                                        Spacer(Modifier.height(10.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                                        Spacer(Modifier.height(8.dp))
                                        highlightTasks.forEach { t ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        if (t.statusEnum == TaskStatus.SUBMITTED || t.statusEnum == TaskStatus.IN_PROGRESS) {
                                                            reviewTask = t
                                                        } else {
                                                            onInspectMember(member)
                                                        }
                                                    }
                                                    .padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "• ${t.taskCode}: ${t.title}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = if (t.statusEnum == TaskStatus.SUBMITTED) "CHECK" else t.status,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    color = if (t.statusEnum == TaskStatus.SUBMITTED) StatusInfo else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "No active pending tasks assigned.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onInspectMember(member) },
                                            shape = RoundedCornerShape(12.dp)
                                        ) { Text("All Data") }
                                        Button(
                                            onClick = { onQuickAssignForMember(member) },
                                            shape = RoundedCornerShape(12.dp)
                                        ) { Text("+ Assign Task") }
                                    }
                                }
                            }
                        }
                    }
                }

                "TASKS" -> {
                    val filteredTasks = remember(tasks, taskFilter, nowMs) {
                        when (taskFilter) {
                            "SUBMITTED" -> tasks.filter { it.statusEnum == TaskStatus.SUBMITTED }
                            "PENDING" -> tasks.filter { it.statusEnum in listOf(TaskStatus.PENDING, TaskStatus.ACCEPTED) }
                            "IN_PROGRESS" -> tasks.filter { it.statusEnum in listOf(TaskStatus.IN_PROGRESS, TaskStatus.PAUSED) }
                            "APPROVED" -> tasks.filter { it.statusEnum == TaskStatus.APPROVED }
                            "REJECTED" -> tasks.filter { it.statusEnum in listOf(TaskStatus.REJECTED, TaskStatus.CANCELLED) }
                            "OVERDUE" -> tasks.filter {
                                it.statusEnum !in listOf(TaskStatus.APPROVED, TaskStatus.CANCELLED) &&
                                    (it.deadlineAt?.toDate()?.time ?: Long.MAX_VALUE) < nowMs
                            }
                            else -> tasks
                        }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "ALL" to "All (${tasks.size})",
                                "SUBMITTED" to "To Check ($submittedCount)",
                                "PENDING" to "Pending",
                                "IN_PROGRESS" to "Active",
                                "OVERDUE" to "Overdue",
                                "APPROVED" to "Approved",
                                "REJECTED" to "Rejected"
                            ).forEach { (key, label) ->
                                FilterChip(selected = taskFilter == key, onClick = { taskFilter = key }, label = { Text(label) })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        if (filteredTasks.isEmpty()) {
                            EmptyStateView("No tasks in this queue", "Tap Assign Work to assign new tasks to members.")
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filteredTasks, key = { it.id }) { task ->
                                    val (countdown, isOverdue) = formatDeadlineCountdown(task.deadlineAt)
                                    SectionCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                MemberCodeBadge(task.taskCode)
                                                Text("${task.assignedToName} (${task.assignedToCode})", style = MaterialTheme.typography.titleSmall)
                                            }
                                            StatusPill(
                                                task.status,
                                                when (task.statusEnum) {
                                                    TaskStatus.APPROVED -> BadgeTone.SUCCESS
                                                    TaskStatus.REJECTED, TaskStatus.CANCELLED -> BadgeTone.ERROR
                                                    TaskStatus.SUBMITTED -> BadgeTone.INFO
                                                    else -> BadgeTone.WARNING
                                                }
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(task.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        if (task.instructions.isNotBlank()) {
                                            Text(task.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Reward: ₹${task.rewardAmount} · $countdown",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOverdue && task.statusEnum !in listOf(TaskStatus.APPROVED, TaskStatus.CANCELLED)) StatusError else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!task.submissionText.isNullOrBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            ) {
                                                Text(
                                                    "Submission: ${task.submissionText}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (task.statusEnum == TaskStatus.SUBMITTED || task.statusEnum == TaskStatus.IN_PROGRESS) {
                                                Button(onClick = { reviewTask = task }, shape = RoundedCornerShape(12.dp)) {
                                                    Text("Verify / Review")
                                                }
                                            }
                                            if (task.statusEnum !in listOf(TaskStatus.APPROVED, TaskStatus.CANCELLED)) {
                                                OutlinedButton(
                                                    onClick = { workViewModel.adminCancelTask(adminActor, task) },
                                                    shape = RoundedCornerShape(12.dp)
                                                ) { Text("Cancel") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "CREATORS" -> {
                    if (creators.isEmpty()) {
                        EmptyStateView("No creator outreach yet", "Member creator registrations appear here for verification.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(creators, key = { it.id }) { cr ->
                                SectionCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            MemberCodeBadge(cr.creatorCode)
                                            Text("${cr.creatorName} (${cr.assignedToCode})", style = MaterialTheme.typography.titleSmall)
                                        }
                                        StatusPill(cr.contactStatus.replace('_', ' '), if (cr.verifiedByAdmin) BadgeTone.SUCCESS else BadgeTone.INFO)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("${cr.channelName} · ${cr.category}", style = MaterialTheme.typography.bodySmall)
                                    if (cr.channelLink.isNotBlank()) {
                                        Text(cr.channelLink, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (!cr.proofImage.isNullOrBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        EncodedOrRemoteImage(
                                            source = cr.proofImage,
                                            contentDescription = "Creator proof",
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { previewImage = cr.proofImage }
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(onClick = { workViewModel.adminVerifyCreator(cr.id, !cr.verifiedByAdmin) }) {
                                        Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (cr.verifiedByAdmin) "Verified (Tap to Unverify)" else "Verify Creator Record")
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (targets.isEmpty()) {
                        EmptyStateView("No targets set", "Tap Set Target to assign Daily, Weekly, or Monthly team targets.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(targets, key = { it.id }) { tg ->
                                SectionCard(modifier = Modifier.clickable { targetEditorExisting = tg }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${tg.title} (${tg.memberCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text("${tg.periodType} · ${tg.achievedValue}/${tg.targetValue} · Bonus ₹${tg.bonusAmount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusPill("${tg.percentage}%", if (tg.percentage >= 100) BadgeTone.SUCCESS else BadgeTone.INFO)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { tg.percentage / 100f },
                                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(99.dp))
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text("Tap card to update progress or bonus", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateCampaign || editingCampaign != null) {
        val currentEdit = editingCampaign
        AdminCampaignEditorDialog(
            existing = currentEdit,
            isBusy = isBusy,
            onSave = { platform, category, title, instructions, videoUrl, rewardAmount, useChart, enabled, deadlineAt ->
                workViewModel.adminSaveCampaign(
                    adminActor = adminActor,
                    platform = platform,
                    category = category,
                    title = title,
                    instructions = instructions,
                    videoUrl = videoUrl,
                    rewardAmount = rewardAmount,
                    useFollowerChart = useChart,
                    enabled = enabled,
                    deadlineAt = deadlineAt,
                    existingCampaignId = currentEdit?.id
                ) {
                    showCreateCampaign = false
                    editingCampaign = null
                }
            },
            onDismiss = {
                showCreateCampaign = false
                editingCampaign = null
            }
        )
    }

    if (showCreateTarget || targetEditorExisting != null) {
        val editing = targetEditorExisting
        val initialMem = if (editing != null) members.firstOrNull { it.uid == editing.memberUid } ?: members.firstOrNull() else members.firstOrNull()
        var selectedMember by remember(editing?.id) { mutableStateOf(initialMem) }
        var title by remember(editing?.id) { mutableStateOf(editing?.title ?: "Daily Creator Outreach") }
        var period by remember(editing?.id) { mutableStateOf(editing?.periodEnum ?: TargetPeriod.DAILY) }
        var scopeType by remember(editing?.id) { mutableStateOf(if (editing?.scopeType == TargetScope.TEAM.name) TargetScope.TEAM else TargetScope.INDIVIDUAL) }
        var targetVal by remember(editing?.id) { mutableStateOf((editing?.targetValue ?: 10L).toString()) }
        var achievedVal by remember(editing?.id) { mutableStateOf((editing?.achievedValue ?: 0L).toString()) }
        var bonusStr by remember(editing?.id) { mutableStateOf((editing?.bonusAmount ?: 200L).toString()) }

        AlertDialog(
            onDismissRequest = {
                showCreateTarget = false
                targetEditorExisting = null
            },
            title = { Text(if (editing == null) "Set Member Target" else "Update Target Progress") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Target Title") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TargetPeriod.entries.forEach { p ->
                            FilterChip(selected = period == p, onClick = { period = p }, label = { Text(p.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TargetScope.entries.forEach { s ->
                            FilterChip(selected = scopeType == s, onClick = { scopeType = s }, label = { Text(s.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetVal,
                            onValueChange = { ch -> targetVal = ch.filter { it.isDigit() } },
                            label = { Text("Goal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = achievedVal,
                            onValueChange = { ch -> achievedVal = ch.filter { it.isDigit() } },
                            label = { Text("Done") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = bonusStr,
                            onValueChange = { ch -> bonusStr = ch.filter { it.isDigit() } },
                            label = { Text("Bonus ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    if (editing == null) {
                        Text("Member:", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            members.forEach { m ->
                                FilterChip(
                                    selected = selectedMember?.uid == m.uid,
                                    onClick = { selectedMember = m },
                                    label = { Text("${m.memberCode} ${m.fullName.substringBefore(' ')}") }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                val targetMem = selectedMember
                Button(
                    onClick = {
                        if (targetMem != null) {
                            val dl = editing?.deadlineAt ?: AppTimestamp(Date(System.currentTimeMillis() + 7L * 86_400_000L))
                            workViewModel.adminSaveTarget(
                                adminActor, targetMem, title, period, scopeType,
                                targetVal.toLongOrNull() ?: 10L, achievedVal.toLongOrNull() ?: 0L,
                                bonusStr.toLongOrNull() ?: 0L, dl, editing?.id
                            ) {
                                showCreateTarget = false
                                targetEditorExisting = null
                            }
                        }
                    },
                    enabled = targetMem != null && title.trim().length >= 2
                ) { Text(if (editing == null) "Save Target" else "Update Target") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateTarget = false
                    targetEditorExisting = null
                }) { Text("Cancel") }
            }
        )
    }

    reviewTask?.let { verifying ->
        AdminReviewTaskDialog(
            adminActor = adminActor,
            task = verifying,
            workViewModel = workViewModel,
            onPreviewImage = { previewImage = it },
            onDismiss = { reviewTask = null }
        )
    }

    previewImage?.let { img ->
        FullScreenImageDialog(imageSource = img, onDismiss = { previewImage = null })
    }
}

@Composable
fun AdminPaymentsCenterTab(
    adminActor: UserProfile,
    members: List<UserProfile>,
    wallets: List<Wallet>,
    transactions: List<WalletTransaction>,
    withdrawals: List<WithdrawalRequest>,
    walletViewModel: WalletViewModel,
    initialSubMode: String = "WALLETS",
    onInspectMember: (UserProfile) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var subMode by remember(initialSubMode) { mutableStateOf(initialSubMode) }
    var search by remember { mutableStateOf("") }
    var wdFilter by remember { mutableStateOf("ACTIVE") }
    var adjustTarget by remember { mutableStateOf<Pair<UserProfile?, Wallet>?>(null) }
    var processTarget by remember { mutableStateOf<WithdrawalRequest?>(null) }
    var previewProof by remember { mutableStateOf<String?>(null) }

    val memberMap = remember(members) { members.associateBy { it.uid } }
    val walletMap = remember(wallets) { wallets.associateBy { it.memberUid } }

    val combinedMemberWallets = remember(members, wallets, walletMap) {
        val fromMembers = members.map { m ->
            val w = walletMap[m.uid] ?: Wallet(memberUid = m.uid, memberCode = m.memberCode)
            m to w
        }
        val orphanWallets = wallets.filter { memberMap[it.memberUid] == null }.map { null to it }
        fromMembers + orphanWallets
    }

    val totalPayable = wallets.sumOf { it.availableBalance }
    val totalPaidOut = wallets.sumOf { it.totalWithdrawn }
    val activeWithdrawals = withdrawals.filter {
        it.statusEnum in listOf(WithdrawalStatus.PENDING, WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING)
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        // VIP Obsidian & Gold Financial Strip
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, VipGold.copy(alpha = 0.55f)),
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(VipObsidian, VipObsidianMid, BluePrimary)))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PayStat("Team Payable", "₹$totalPayable", VipGoldBright)
                PayStat("Pending (${activeWithdrawals.size})", "₹${activeWithdrawals.sumOf { it.amount }}", Color(0xFFFDE047))
                PayStat("Paid Out", "₹$totalPaidOut", Color(0xFF4ADE80))
            }
        }

        Spacer(Modifier.height(10.dp))

        VipSegmentedTabs(
            tabs = listOf(
                if (activeWithdrawals.isNotEmpty()) "Payouts (${activeWithdrawals.size}!)" else "Payouts",
                "Wallets (${combinedMemberWallets.size})",
                "Ledger"
            ),
            selectedIndex = when (subMode) {
                "WITHDRAWALS" -> 0
                "LEDGER" -> 2
                else -> 1
            },
            onSelect = { idx ->
                subMode = when (idx) {
                    0 -> "WITHDRAWALS"
                    2 -> "LEDGER"
                    else -> "WALLETS"
                }
            }
        )

        Spacer(Modifier.height(10.dp))

        AnimatedContent(
            targetState = subMode,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "admin_payments_submode",
            modifier = Modifier.weight(1f)
        ) { mode ->
            when (mode) {
                "WALLETS" -> {
                    val q = search.trim().lowercase()
                    val filtered = remember(combinedMemberWallets, q) {
                        if (q.isBlank()) combinedMemberWallets
                        else combinedMemberWallets.filter { (m, w) ->
                            w.memberCode.lowercase().contains(q) ||
                                (m?.fullName?.lowercase()?.contains(q) == true) ||
                                (m?.username?.lowercase()?.contains(q) == true)
                        }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                label = { Text("Search by Member Name or YT Code...") },
                                leadingIcon = { Icon(Icons.Filled.Search, null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        items(filtered, key = { (_, w) -> "pw_${w.memberUid}" }) { (member, w) ->
                            SectionCard(
                                modifier = Modifier.clickable(enabled = member != null) {
                                    member?.let { onInspectMember(it) }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        MemberAvatar(member?.fullName ?: w.memberCode, member?.photoUrl, size = 40.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(member?.fullName ?: w.memberCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                MemberCodeBadge(w.memberCode)
                                            }
                                            Text(
                                                "Bal ₹${w.availableBalance} · Earned ₹${w.totalEarning} · Paid ₹${w.totalWithdrawn}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { adjustTarget = member to w },
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("Pay / Edit") }
                                }
                            }
                        }
                    }
                }

                "WITHDRAWALS" -> {
                    val filteredWd = remember(withdrawals, wdFilter) {
                        when (wdFilter) {
                            "ACTIVE" -> withdrawals.filter {
                                it.statusEnum in listOf(WithdrawalStatus.PENDING, WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING)
                            }
                            "ALL" -> withdrawals
                            else -> withdrawals.filter { it.status == wdFilter }
                        }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ACTIVE", "ALL", "PENDING", "PAID", "REJECTED").forEach { st ->
                                    FilterChip(selected = wdFilter == st, onClick = { wdFilter = st }, label = { Text(st) })
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = {
                                scope.launch {
                                    val lines = listOf(
                                        "Generated: ${formatTimestamp(AppTimestamp.now(), "dd MMM yyyy, hh:mm a")}",
                                        "Total Requests: ${filteredWd.size}",
                                        "----------------------------------------------------"
                                    ) + filteredWd.map {
                                        "${it.requestCode} | ${it.memberCode} (${it.memberName}) | ₹${it.amount} | ${it.status} | Ref: ${it.paymentRefId ?: "-"}"
                                    }
                                    ImageCompressionHelper.generateWorkPdfReport(
                                        context,
                                        "yteem_payouts.pdf",
                                        "yteem - Payout Ledger",
                                        lines
                                    ).onSuccess { file ->
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        try {
                                            context.startActivity(Intent.createChooser(intent, "Share Payout PDF"))
                                        } catch (_: Exception) {
                                            onShowToast("No app available to share PDF")
                                        }
                                    }.onFailure {
                                        onShowToast("Could not export PDF")
                                    }
                                }
                            }) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        if (filteredWd.isEmpty()) {
                            EmptyStateView("No payout requests here", "Member payout requests appear here for Admin verification and settlement.")
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filteredWd, key = { it.id }) { wd ->
                                    val tone = when (wd.statusEnum) {
                                        WithdrawalStatus.PAID -> BadgeTone.SUCCESS
                                        WithdrawalStatus.REJECTED -> BadgeTone.ERROR
                                        WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING -> BadgeTone.INFO
                                        WithdrawalStatus.PENDING -> BadgeTone.WARNING
                                    }
                                    SectionCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${wd.requestCode} · ${wd.memberName} (${wd.memberCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("Amount: ₹${wd.amount} · ${formatTimestamp(wd.createdAt)}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            StatusPill(wd.status, tone)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = wd.adminPayoutDetails(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = JetBrainsMonoFamily,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                        if (!wd.paymentRefId.isNullOrBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text("Ref / UTR: ${wd.paymentRefId}", style = MaterialTheme.typography.labelSmall, color = StatusSuccess, fontFamily = JetBrainsMonoFamily)
                                        }
                                        if (!wd.adminRemarks.isNullOrBlank()) {
                                            Text("Note: ${wd.adminRemarks}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (wd.statusEnum in listOf(WithdrawalStatus.PENDING, WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING)) {
                                            Spacer(Modifier.height(8.dp))
                                            Button(onClick = { processTarget = wd }, shape = RoundedCornerShape(12.dp)) {
                                                Text("Process Payout")
                                            }
                                        } else if (!wd.paymentProofImage.isNullOrBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            OutlinedButton(onClick = { previewProof = wd.paymentProofImage }) {
                                                Text("View Payment Proof")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    val q = search.trim().lowercase()
                    val filteredTx = remember(transactions, memberMap, q) {
                        if (q.isBlank()) transactions
                        else transactions.filter { tx ->
                            val mem = memberMap[tx.memberUid]
                            tx.txCode.lowercase().contains(q) ||
                                tx.memberCode.lowercase().contains(q) ||
                                tx.reasonNote.lowercase().contains(q) ||
                                (mem?.fullName?.lowercase()?.contains(q) == true)
                        }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                label = { Text("Search ledger by Name, YT..., TX..., or Note") },
                                leadingIcon = { Icon(Icons.Filled.Search, null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (filteredTx.isEmpty()) {
                            item { EmptyStateView("No transactions found", "Team credits, bonuses, rewards, and payouts appear here.") }
                        } else {
                            items(filteredTx.take(40), key = { it.id }) { tx ->
                                val targetWallet = walletMap[tx.memberUid]
                                val mem = memberMap[tx.memberUid]
                                SectionCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${tx.txCode} · ${mem?.fullName ?: tx.memberCode} (${tx.memberCode})", style = MaterialTheme.typography.titleSmall)
                                            Text("${tx.reasonCategory.replace('_', ' ')} · ${tx.reasonNote.ifBlank { tx.direction }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(formatTimestamp(tx.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                "${if (tx.directionEnum == TxDirection.CREDIT) "+" else "-"}₹${tx.amount}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = if (tx.directionEnum == TxDirection.CREDIT) StatusSuccess else StatusError
                                            )
                                            if (targetWallet != null && tx.status != TxStatus.REVERSED.name) {
                                                TextButton(onClick = { walletViewModel.adminReverseTransaction(adminActor, tx, targetWallet) }) {
                                                    Text("Reverse", style = MaterialTheme.typography.labelSmall)
                                                }
                                            } else if (tx.status == TxStatus.REVERSED.name) {
                                                Text("REVERSED", style = MaterialTheme.typography.labelSmall, color = StatusError)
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
    }

    adjustTarget?.let { (member, w) ->
        AdminAdjustWalletDialog(
            adminActor = adminActor,
            memberName = member?.fullName ?: w.memberCode,
            wallet = w,
            walletViewModel = walletViewModel,
            onDismiss = { adjustTarget = null }
        )
    }

    processTarget?.let { activeWd ->
        val memberWallet = walletMap[activeWd.memberUid]
            ?: Wallet(memberUid = activeWd.memberUid, memberCode = activeWd.memberCode)
        AdminProcessWithdrawalDialog(
            adminActor = adminActor,
            withdrawal = activeWd,
            memberWallet = memberWallet,
            walletViewModel = walletViewModel,
            onDismiss = { processTarget = null }
        )
    }

    previewProof?.let { img ->
        FullScreenImageDialog(imageSource = img, onDismiss = { previewProof = null })
    }
}

@Composable
private fun PayStat(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
        Text(value, style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
fun AdminAssignTaskDialog(
    adminActor: UserProfile,
    members: List<UserProfile>,
    initialSelectedMember: UserProfile?,
    workViewModel: WorkViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var rewardStr by remember { mutableStateOf("100") }
    var deadlineDays by remember { mutableStateOf("2") }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var selectedUids by remember(initialSelectedMember?.uid) {
        mutableStateOf(
            when {
                initialSelectedMember != null -> setOf(initialSelectedMember.uid)
                members.firstOrNull() != null -> setOf(members.first().uid)
                else -> emptySet()
            }
        )
    }
    var refImage by remember { mutableStateOf<String?>(null) }

    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageCompressionHelper.uploadOrCompressImage(
                    context = context,
                    uri = uri,
                    folder = "tasks"
                ).onSuccess { refImage = it }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Work Task") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task Title *") }, singleLine = true)
                OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Instructions") }, minLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rewardStr,
                        onValueChange = { ch -> rewardStr = ch.filter { it.isDigit() } },
                        label = { Text("Reward ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = deadlineDays,
                        onValueChange = { ch -> deadlineDays = ch.filter { it.isDigit() } },
                        label = { Text("Due Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { pr ->
                        FilterChip(selected = priority == pr, onClick = { priority = pr }, label = { Text(pr.name) })
                    }
                }
                OutlinedButton(onClick = { imgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(if (refImage == null) "Attach Reference Image" else "Reference Image Added")
                }
                Text("Select Assignee(s):", style = MaterialTheme.typography.labelLarge)
                members.forEach { m ->
                    val checked = selectedUids.contains(m.uid)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable {
                            selectedUids = if (checked) selectedUids - m.uid else selectedUids + m.uid
                        }
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { c ->
                            selectedUids = if (c) selectedUids + m.uid else selectedUids - m.uid
                        })
                        Text("${m.fullName} (${m.memberCode})", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val assignees = members.filter { selectedUids.contains(it.uid) }
                    val days = (deadlineDays.toLongOrNull() ?: 2L).coerceAtLeast(1L)
                    val dl = AppTimestamp(Date(System.currentTimeMillis() + days * 86_400_000L))
                    workViewModel.adminAssignTasks(
                        adminActor, assignees, title, instructions, priority, dl,
                        rewardStr.toLongOrNull() ?: 0L, refImage
                    ) { onDismiss() }
                },
                enabled = title.trim().length >= 2 && selectedUids.isNotEmpty()
            ) { Text("Assign") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AdminReviewTaskDialog(
    adminActor: UserProfile,
    task: WorkTask,
    workViewModel: WorkViewModel,
    onPreviewImage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var remarks by remember { mutableStateOf("") }
    var rejectionReason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review ${task.taskCode}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Member: ${task.assignedToName} (${task.assignedToCode}) · Reward: ₹${task.rewardAmount}")
                if (!task.submissionText.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)) {
                        Text("Submission: ${task.submissionText}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().padding(10.dp))
                    }
                }
                if (task.submissionProofs.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.ZoomIn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                        Text("Submission Proofs (Tap to zoom):", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        task.submissionProofs.forEach { p ->
                            EncodedOrRemoteImage(
                                p,
                                "Submission proof",
                                Modifier
                                    .size(84.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onPreviewImage(p) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Admin Remarks") })
                OutlinedTextField(value = rejectionReason, onValueChange = { rejectionReason = it }, label = { Text("Rejection Reason (if rejecting)") })
            }
        },
        confirmButton = {
            Button(onClick = {
                workViewModel.adminVerifyTask(adminActor, task, approve = true, remarks = remarks) {
                    onDismiss()
                }
            }) { Text("Approve & Pay") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = {
                        workViewModel.adminVerifyTask(
                            adminActor, task, approve = false, remarks = remarks, rejectionReason = rejectionReason
                        ) { onDismiss() }
                    }
                ) { Text("Reject", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
fun AdminAdjustWalletDialog(
    adminActor: UserProfile,
    memberName: String,
    wallet: Wallet,
    walletViewModel: WalletViewModel,
    onDismiss: () -> Unit
) {
    var amountStr by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(TxDirection.CREDIT) }
    var category by remember { mutableStateOf(TxReasonCategory.BONUS) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pay / Adjust · $memberName (${wallet.memberCode})") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Current Balance: ₹${wallet.availableBalance}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TxDirection.entries.forEach { d ->
                        FilterChip(selected = direction == d, onClick = { direction = d }, label = { Text(d.name) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        TxReasonCategory.BONUS to "Bonus",
                        TxReasonCategory.REFERRAL_COMMISSION to "Referral ₹200",
                        TxReasonCategory.STORY_PAYMENT to "Story ₹50",
                        TxReasonCategory.WORK_REWARD to "Work Reward",
                        TxReasonCategory.PENALTY to "Penalty",
                        TxReasonCategory.ADMIN_ADJUSTMENT to "Adjustment",
                        TxReasonCategory.REFUND to "Refund"
                    ).forEach { (cat, label) ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                if (cat == TxReasonCategory.REFERRAL_COMMISSION && amountStr.isBlank()) amountStr = "200"
                                if (cat == TxReasonCategory.STORY_PAYMENT && amountStr.isBlank()) amountStr = "50"
                                if (cat == TxReasonCategory.PENALTY) direction = TxDirection.DEBIT
                            },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { ch -> amountStr = ch.filter { it.isDigit() } },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Reason Note *") })
            }
        },
        confirmButton = {
            val amt = amountStr.toLongOrNull() ?: 0L
            Button(
                onClick = {
                    walletViewModel.adminAdjustWallet(adminActor, wallet, amt, direction, category, note) {
                        onDismiss()
                    }
                },
                enabled = amt > 0L && note.isNotBlank()
            ) { Text("Apply ${direction.name}") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AdminProcessWithdrawalDialog(
    adminActor: UserProfile,
    withdrawal: WithdrawalRequest,
    memberWallet: Wallet,
    walletViewModel: WalletViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedStatus by remember { mutableStateOf(WithdrawalStatus.PAID) }
    var refId by remember { mutableStateOf(withdrawal.paymentRefId.orEmpty()) }
    var remarks by remember { mutableStateOf(withdrawal.adminRemarks.orEmpty()) }
    var proofImg by remember { mutableStateOf(withdrawal.paymentProofImage) }

    val proofPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageCompressionHelper.uploadOrCompressImage(
                    context = context,
                    uri = uri,
                    folder = "payouts",
                    ownerUid = withdrawal.memberUid
                ).onSuccess { proofImg = it }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Process ${withdrawal.requestCode} (₹${withdrawal.amount})") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${withdrawal.memberName} (${withdrawal.memberCode})", style = MaterialTheme.typography.titleSmall)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = withdrawal.adminPayoutDetails(),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        WithdrawalStatus.APPROVED,
                        WithdrawalStatus.PROCESSING,
                        WithdrawalStatus.PAID,
                        WithdrawalStatus.REJECTED
                    ).forEach { st ->
                        FilterChip(selected = selectedStatus == st, onClick = { selectedStatus = st }, label = { Text(st.name) })
                    }
                }
                OutlinedTextField(value = refId, onValueChange = { refId = it }, label = { Text("Payment Ref / Transaction ID") }, singleLine = true)
                OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Admin Remarks") })
                OutlinedButton(onClick = { proofPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(if (proofImg == null) "Upload Payment Screenshot" else "Payment Screenshot Attached")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    walletViewModel.adminProcessWithdrawal(
                        adminActor, withdrawal, memberWallet, selectedStatus,
                        refId.ifBlank { null }, proofImg, remarks.ifBlank { null }
                    ) { onDismiss() }
                },
                enabled = selectedStatus != WithdrawalStatus.PAID || refId.isNotBlank() || !proofImg.isNullOrBlank(),
                colors = if (selectedStatus == WithdrawalStatus.REJECTED) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else ButtonDefaults.buttonColors()
            ) { Text("Confirm ${selectedStatus.name}") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

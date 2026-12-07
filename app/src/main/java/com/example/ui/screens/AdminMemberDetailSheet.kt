package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.model.AdminPermission
import com.example.data.model.AdminRbacPolicy
import com.example.data.model.BossRequest
import com.example.data.model.Conversation
import com.example.data.model.CreatorLevelCalculator
import com.example.data.model.CreatorRecord
import com.example.data.model.InstagramStoryRewardChart
import com.example.data.model.MemberRole
import com.example.data.model.MemberStatus
import com.example.data.model.SubmissionStatus
import com.example.data.model.SupportTicket
import com.example.data.model.TaskStatus
import com.example.data.model.TaskSubmission
import com.example.data.model.TicketStatus
import com.example.data.model.TxDirection
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.model.WithdrawalStatus
import com.example.data.model.WorkTarget
import com.example.data.model.WorkTask
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDeadlineCountdown
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.InstagramPink
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.WorkViewModel

private enum class MemberInspectSection(val label: String) {
    OVERVIEW("Overview"),
    WORK("Work & Subs"),
    PAYMENTS("Finance"),
    AI_360("AI & Comms"),
    MANAGE("Controls")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMemberDetailSheet(
    adminActor: UserProfile,
    member: UserProfile,
    wallet: Wallet,
    memberTasks: List<WorkTask>,
    memberCreators: List<CreatorRecord>,
    memberTargets: List<WorkTarget>,
    memberTransactions: List<WalletTransaction>,
    memberWithdrawals: List<WithdrawalRequest>,
    memberTickets: List<SupportTicket>,
    adminViewModel: AdminViewModel,
    workViewModel: WorkViewModel,
    onMessageMember: (String) -> Unit,
    onQuickAssignTask: (UserProfile) -> Unit,
    onQuickPayWallet: (UserProfile, Wallet) -> Unit,
    onReviewTask: (WorkTask) -> Unit,
    onProcessWithdrawal: (WithdrawalRequest) -> Unit,
    onDismiss: () -> Unit,
    memberSubmissions: List<TaskSubmission> = emptyList(),
    memberConversation: Conversation? = null,
    memberBossRequests: List<BossRequest> = emptyList(),
    onToggleMemberAi: ((Boolean) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeSection by remember { mutableStateOf(MemberInspectSection.OVERVIEW) }
    val canViewFinance = AdminRbacPolicy.hasPermission(adminActor, AdminPermission.VIEW_FINANCE)
    val canManageFinance = AdminRbacPolicy.hasPermission(adminActor, AdminPermission.MANAGE_FINANCE)
    val canManageTasks = AdminRbacPolicy.hasPermission(adminActor, AdminPermission.MANAGE_TASKS)

    val openTasksCount = memberTasks.count {
        it.statusEnum in listOf(
            TaskStatus.PENDING,
            TaskStatus.ACCEPTED,
            TaskStatus.IN_PROGRESS,
            TaskStatus.PAUSED,
            TaskStatus.SUBMITTED
        )
    }
    val submittedTasksCount = memberTasks.count { it.statusEnum == TaskStatus.SUBMITTED }
    val pendingWithdrawalsCount = memberWithdrawals.count {
        it.statusEnum in listOf(WithdrawalStatus.PENDING, WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(horizontal = 16.dp)
                .testTag("admin_member_360_sheet")
        ) {
            // Luxury Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MemberAvatar(member.fullName, member.photoUrl, size = 54.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = member.fullName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        MemberCodeBadge(member.memberCode)
                    }
                    Text(
                        text = buildString {
                            append("@${member.username}")
                            if (!member.phoneNumber.isNullOrBlank()) append(" · ${member.phoneNumber}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${member.role} · Joined ${formatTimestamp(member.joinedAt, "dd MMM yyyy")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(
                    label = member.status,
                    tone = when (member.statusEnum) {
                        MemberStatus.ACTIVE -> BadgeTone.SUCCESS
                        MemberStatus.PENDING -> BadgeTone.WARNING
                        MemberStatus.BLOCKED -> BadgeTone.ERROR
                    }
                )
            }

            Spacer(Modifier.height(14.dp))

            // Quick Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canManageTasks) {
                    Button(
                        onClick = { onQuickAssignTask(member) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Filled.AddTask, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Assign Work", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (canManageFinance) {
                    Button(
                        onClick = { onQuickPayWallet(member, wallet) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pay / Adjust", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onMessageMember(member.uid)
                    },
                    modifier = Modifier.weight(0.85f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chat", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(Modifier.height(12.dp))

            // Smooth Sub-Section Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MemberInspectSection.entries.forEach { sec ->
                    val badgeText = when (sec) {
                        MemberInspectSection.WORK -> if (submittedTasksCount > 0) " (${memberTasks.size} · $submittedTasksCount!)" else " (${memberTasks.size})"
                        MemberInspectSection.PAYMENTS -> if (pendingWithdrawalsCount > 0) " ($pendingWithdrawalsCount!)" else ""
                        else -> ""
                    }
                    FilterChip(
                        selected = activeSection == sec,
                        onClick = { activeSection = sec },
                        label = { Text("${sec.label}$badgeText") }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            AnimatedContent(
                targetState = activeSection,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "member_360_tabs",
                modifier = Modifier.weight(1f, fill = false)
            ) { section ->
                when (section) {
                    MemberInspectSection.OVERVIEW -> {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                SectionCard {
                                    Text("Member Snapshot", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(12.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MiniStatSurface("Wallet Bal", "₹${wallet.availableBalance}", StatusSuccess, Modifier.weight(1f))
                                        MiniStatSurface("Open Work", "$openTasksCount", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                        MiniStatSurface("Completed", "${member.totalCompletedWork}", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MiniStatSurface("Earned", "₹${wallet.totalEarning}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                        MiniStatSurface("Creators", "${memberCreators.size}", StatusSuccess, Modifier.weight(1f))
                                        MiniStatSurface("Tickets", "${memberTickets.size}", StatusWarning, Modifier.weight(1f))
                                    }
                                }
                            }

                            item {
                                SectionCard {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Account Details & Devices", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    InfoLine("Role", member.role)
                                    InfoLine("Posting Allowed", if (member.canPost) "Yes" else "Restricted")
                                    InfoLine("Joined", formatTimestamp(member.joinedAt, "dd MMM yyyy"))
                                    InfoLine("Devices (${member.devices.size})", member.devices.joinToString(", ").ifBlank { "No device recorded" })
                                }
                            }

                            item {
                                Text("Recent Support Tickets (${memberTickets.size})", style = MaterialTheme.typography.titleSmall)
                            }
                            if (memberTickets.isEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.width(10.dp))
                                            Text("No support tickets raised by ${member.memberCode}.", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            } else {
                                items(memberTickets.take(5), key = { "mtk_${it.id}" }) { tk ->
                                    SectionCard(contentPadding = PaddingValues(14.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${tk.ticketCode} · ${tk.category}", style = MaterialTheme.typography.titleSmall)
                                            StatusPill(tk.status, if (tk.statusEnum == TicketStatus.RESOLVED) BadgeTone.SUCCESS else BadgeTone.WARNING)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(tk.description, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }

                    MemberInspectSection.WORK -> {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Text("Assigned Work — Kya Karna Hai (${memberTasks.size})", style = MaterialTheme.typography.titleSmall)
                            }
                            if (memberTasks.isEmpty()) {
                                item {
                                    EmptyStateView("No tasks assigned yet", "Tap Assign Work above to assign a task to ${member.fullName}.", Icons.Filled.WorkOutline)
                                }
                            } else {
                                items(memberTasks, key = { "mtask_${it.id}" }) { task ->
                                    val (countdown, isOverdue) = formatDeadlineCountdown(task.deadlineAt)
                                    SectionCard(contentPadding = PaddingValues(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                MemberCodeBadge(task.taskCode)
                                                Text("₹${task.rewardAmount}", style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFamily, color = StatusSuccess)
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
                                        Spacer(Modifier.height(6.dp))
                                        Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        if (task.instructions.isNotBlank()) {
                                            Text(task.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Priority: ${task.priority} · $countdown",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOverdue && task.statusEnum !in listOf(TaskStatus.APPROVED, TaskStatus.CANCELLED)) StatusError else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (task.statusEnum == TaskStatus.SUBMITTED || task.statusEnum == TaskStatus.IN_PROGRESS) {
                                            Spacer(Modifier.height(8.dp))
                                            Button(onClick = { onReviewTask(task) }) {
                                                Text("Check Submission / Approve")
                                            }
                                        }
                                    }
                                }
                            }

                            if (memberTargets.isNotEmpty()) {
                                item {
                                    Text("Targets (${memberTargets.size})", style = MaterialTheme.typography.titleSmall)
                                }
                                items(memberTargets, key = { "mtg_${it.id}" }) { tg ->
                                    SectionCard(contentPadding = PaddingValues(14.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${tg.title} (${tg.periodType})", style = MaterialTheme.typography.titleSmall)
                                            Text("${tg.achievedValue}/${tg.targetValue} (${tg.percentage}%)", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelMedium)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { tg.percentage / 100f },
                                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp))
                                        )
                                    }
                                }
                            }

                            if (memberCreators.isNotEmpty()) {
                                item {
                                    Text("Creator Outreach (${memberCreators.size})", style = MaterialTheme.typography.titleSmall)
                                }
                                items(memberCreators.take(15), key = { "mcr_${it.id}" }) { cr ->
                                    SectionCard(contentPadding = PaddingValues(14.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${cr.creatorName} (${cr.creatorCode})", style = MaterialTheme.typography.titleSmall)
                                                Text("${cr.channelName} · ${cr.category}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (cr.verifiedByAdmin) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = "Verified", tint = StatusSuccess, modifier = Modifier.size(18.dp))
                                            } else {
                                                StatusPill(cr.contactStatus.replace('_', ' '), BadgeTone.INFO)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MemberInspectSection.PAYMENTS -> {
                        if (!canViewFinance) {
                            EmptyStateView(
                                title = "Financial Access Restricted",
                                subtitle = "Your Admin role (${adminActor.adminRoleEnum.displayName}) does not have permission to view member financial records."
                            )
                        } else {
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
                                            Column {
                                                Text("Available Balance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text("₹${wallet.availableBalance}", style = MaterialTheme.typography.headlineMedium, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = StatusSuccess)
                                            }
                                            if (canManageFinance) {
                                                Button(onClick = { onQuickPayWallet(member, wallet) }) {
                                                    Icon(Icons.Filled.AccountBalanceWallet, null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Credit / Deduct")
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                        Spacer(Modifier.height(10.dp))
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            InfoCompact("Earned", "₹${wallet.totalEarning}")
                                            InfoCompact("Pending", "₹${wallet.pendingWithdrawal}")
                                            InfoCompact("Withdrawn", "₹${wallet.totalWithdrawn}")
                                            InfoCompact("Bonus", "₹${wallet.bonusReceived}")
                                        }
                                    }
                                }

                                if (memberWithdrawals.isNotEmpty()) {
                                    item { Text("Payout Requests (${memberWithdrawals.size})", style = MaterialTheme.typography.titleSmall) }
                                    items(memberWithdrawals, key = { "mwd_${it.id}" }) { wd ->
                                        SectionCard(contentPadding = PaddingValues(14.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Column {
                                                    Text("${wd.requestCode} · ₹${wd.amount}", style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFamily)
                                                    Text(formatTimestamp(wd.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                if (canManageFinance && wd.statusEnum in listOf(WithdrawalStatus.PENDING, WithdrawalStatus.APPROVED, WithdrawalStatus.PROCESSING)) {
                                                    Button(onClick = { onProcessWithdrawal(wd) }) { Text("Process") }
                                                } else {
                                                    StatusPill(wd.status, if (wd.statusEnum == WithdrawalStatus.PAID) BadgeTone.SUCCESS else BadgeTone.ERROR)
                                                }
                                            }
                                        }
                                    }
                                }

                                item { Text("Wallet Transactions (${memberTransactions.size})", style = MaterialTheme.typography.titleSmall) }
                                if (memberTransactions.isEmpty()) {
                                    item { EmptyStateView("No transactions yet", "Pay, bonus, or work reward entries appear here.") }
                                } else {
                                    items(memberTransactions.take(20), key = { "mtx_${it.id}" }) { tx ->
                                        val isCredit = tx.directionEnum == TxDirection.CREDIT
                                        SectionCard(contentPadding = PaddingValues(14.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("${tx.txCode} · ${tx.reasonCategory.replace('_', ' ')}", style = MaterialTheme.typography.titleSmall)
                                                    if (tx.reasonNote.isNotBlank()) {
                                                        Text(tx.reasonNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    Text(formatTimestamp(tx.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Text(
                                                    "${if (isCredit) "+" else "-"}₹${tx.amount}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCredit) StatusSuccess else StatusError
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MemberInspectSection.AI_360 -> {
                        val aiActive = memberConversation?.isAiActive ?: true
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
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Yteem Helper AI Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = if (aiActive) "Automatic AI replies ON" else "AI Paused · Human Takeover",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (aiActive) StatusSuccess else StatusWarning
                                            )
                                        }
                                        if (onToggleMemberAi != null) {
                                            Switch(
                                                checked = aiActive,
                                                onCheckedChange = { onToggleMemberAi(it) },
                                                modifier = Modifier.testTag("user360_ai_toggle")
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    InfoLine("Preferred Language", member.preferredLanguageEnum.nativeLabel)
                                    InfoLine("Last AI Reply", formatTimestamp(memberConversation?.lastAiReplyAt))
                                    InfoLine("Handoff Status", memberConversation?.handoffStatus?.uppercase() ?: "NONE")
                                    memberConversation?.categoryEnum?.let { cat ->
                                        InfoLine("AI Category", cat.displayName)
                                    }
                                    memberConversation?.moodSignalEnum?.let { mood ->
                                        InfoLine("Approx. Mood Signal", mood.adminLabel)
                                    }
                                    if (!memberConversation?.aiShortSummary.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Conversation Summary: ${memberConversation?.aiShortSummary}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            item {
                                SectionCard {
                                    Text("Creator Task Submissions (${memberSubmissions.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MiniStatSurface("Approved", "${memberSubmissions.count { it.statusEnum == SubmissionStatus.APPROVED }}", StatusSuccess, Modifier.weight(1f))
                                        MiniStatSurface("Pending", "${memberSubmissions.count { it.statusEnum == SubmissionStatus.PENDING }}", StatusWarning, Modifier.weight(1f))
                                        MiniStatSurface("Rejected", "${memberSubmissions.count { it.statusEnum == SubmissionStatus.REJECTED }}", StatusError, Modifier.weight(1f))
                                    }
                                    memberSubmissions.take(4).forEach { sub ->
                                        Spacer(Modifier.height(6.dp))
                                        InfoLine("${sub.submissionCode} · ${sub.platform}", "${sub.status} · ₹${sub.calculatedReward}")
                                    }
                                }
                            }

                            item {
                                Text("Boss Communication Requests (${memberBossRequests.size})", style = MaterialTheme.typography.titleSmall)
                            }
                            if (memberBossRequests.isEmpty()) {
                                item {
                                    EmptyStateView("No Boss Requests", "Direct chat, calls, meetings, complaints, and suggestions appear here.")
                                }
                            } else {
                                items(memberBossRequests.take(10), key = { "mbr_${it.id}" }) { req ->
                                    SectionCard(contentPadding = PaddingValues(12.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${req.requestCode} · ${req.typeEnum.shortLabel}", style = MaterialTheme.typography.titleSmall)
                                            StatusPill(req.status.uppercase(), if (req.statusEnum.isTerminal) BadgeTone.SUCCESS else BadgeTone.WARNING)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(req.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(formatTimestamp(req.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    MemberInspectSection.MANAGE -> {
                        var fullName by remember(member.uid) { mutableStateOf(member.fullName) }
                        var memberCode by remember(member.uid) { mutableStateOf(member.memberCode) }
                        var status by remember(member.uid) { mutableStateOf(member.statusEnum) }
                        var role by remember(member.uid) { mutableStateOf(member.roleEnum) }
                        var canPost by remember(member.uid) { mutableStateOf(member.canPost) }
                        var adminNote by remember(member.uid) { mutableStateOf("") }

                        LaunchedEffect(member.uid) {
                            adminNote = adminViewModel.loadAdminNote(member.uid)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SectionCard {
                                Text("Account Status & Permissions", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("Full Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = memberCode,
                                    onValueChange = { memberCode = it.uppercase() },
                                    label = { Text("Member Code (YT...)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                Text("Account Status:", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MemberStatus.entries.forEach { st ->
                                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.name) })
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Role Access:", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MemberRole.entries.forEach { r ->
                                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.name) })
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Allow Posting on Home Feed", style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = canPost, onCheckedChange = { canPost = it })
                                }
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        adminViewModel.updateMember(
                                            member.uid, fullName, memberCode, status, canPost, role, adminActor
                                        ) { }
                                    },
                                    enabled = fullName.trim().isNotEmpty() && memberCode.trim().length >= 3,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Save Member Changes") }
                            }

                            SectionCard {
                                var followersText by remember(member.uid, member.verifiedFollowers) {
                                    mutableStateOf(member.verifiedFollowers.toString())
                                }
                                var followersVerified by remember(member.uid, member.followersVerified) {
                                    mutableStateOf(member.followersVerified)
                                }
                                val previewFollowers = followersText.toLongOrNull() ?: 0L
                                val previewReward = InstagramStoryRewardChart.rewardForFollowers(previewFollowers)

                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Verified, contentDescription = null, tint = InstagramPink, modifier = Modifier.size(18.dp))
                                    Text("Creator Follower Verification", style = MaterialTheme.typography.titleMedium)
                                }
                                Spacer(Modifier.height(6.dp))
                                if (!member.instagramHandle.isNullOrBlank()) {
                                    InfoLine("Instagram", member.instagramHandle)
                                }
                                if (!member.youtubeChannelUrl.isNullOrBlank()) {
                                    InfoLine("YouTube", member.youtubeChannelUrl)
                                }
                                if (!member.facebookProfileUrl.isNullOrBlank()) {
                                    InfoLine("Facebook", member.facebookProfileUrl)
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = followersText,
                                    onValueChange = { followersText = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Verified Follower Count") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Followers Verified Badge", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "IG Story Tier: ₹${CreatorLevelCalculator.formatInr(previewReward)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            color = StatusSuccess,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Switch(checked = followersVerified, onCheckedChange = { followersVerified = it })
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        workViewModel.adminVerifyFollowers(
                                            targetMemberCode = member.memberCode,
                                            targetUid = member.uid,
                                            followers = previewFollowers,
                                            verified = followersVerified
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Save & Verify Followers") }
                            }

                            SectionCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Private Admin Note (Hidden from Member)", style = MaterialTheme.typography.titleSmall)
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = adminNote,
                                    onValueChange = { adminNote = it },
                                    label = { Text("Performance, payout, or behavior remarks...") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { adminViewModel.saveAdminNote(member.uid, adminNote) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Save Private Note") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatSurface(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.18f))
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun InfoCompact(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

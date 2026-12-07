package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AdminPermission
import com.example.data.model.AdminRbacPolicy
import com.example.data.model.AdminRoleType
import com.example.data.model.AppSettings
import com.example.data.model.BossMeetingScheduler
import com.example.data.model.BossRequest
import com.example.data.model.ReminderRecurrence
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.BossControlViewModel

enum class OperationsTab(val label: String) {
    REMINDERS("Boss Reminders"),
    FOLLOW_UPS("Auto Follow-Ups"),
    REFERRALS("Referrals"),
    ADMIN_ROLES("Admin Roles")
}

@Composable
fun AdminRemindersAndFollowupsScreen(
    adminUser: UserProfile,
    settings: AppSettings,
    users: List<UserProfile>,
    submissions: List<TaskSubmission>,
    withdrawals: List<WithdrawalRequest>,
    bossRequests: List<BossRequest>,
    bossControlViewModel: BossControlViewModel,
    initialTab: OperationsTab = OperationsTab.REMINDERS
) {
    val reminders by bossControlViewModel.bossReminders.collectAsStateWithLifecycle()
    val followUps by bossControlViewModel.followUps.collectAsStateWithLifecycle()
    val isBusy by bossControlViewModel.isBusy.collectAsStateWithLifecycle()

    val canManageRoles = AdminRbacPolicy.hasPermission(adminUser, AdminPermission.MANAGE_ADMIN_ROLES)

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var naturalReminderText by remember { mutableStateOf("") }
    var showManualReminderDialog by remember { mutableStateOf(false) }
    var reminderFilter by remember { mutableStateOf("UPCOMING") } // UPCOMING, OVERDUE, COMPLETED
    var roleEditingMember by remember { mutableStateOf<UserProfile?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OperationsTab.entries.forEach { tab ->
                if (tab == OperationsTab.ADMIN_ROLES && !canManageRoles) return@forEach
                val badge = when (tab) {
                    OperationsTab.REMINDERS -> " (${reminders.count { it.status == "PENDING" || it.status == "SNOOZED" }})"
                    OperationsTab.FOLLOW_UPS -> " (${followUps.count { it.status == "SCHEDULED" }})"
                    else -> ""
                }
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text("${tab.label}$badge") }
                )
            }
        }

        when (activeTab) {
            OperationsTab.REMINDERS -> {
                val now = System.currentTimeMillis()
                val filtered = remember(reminders, reminderFilter, now) {
                    when (reminderFilter) {
                        "OVERDUE" -> reminders.filter { it.isOverdue(now) }
                        "COMPLETED" -> reminders.filter { it.status == "COMPLETED" || it.status == "CANCELLED" }
                        else -> reminders.filter { (it.status == "PENDING" || it.status == "SNOOZED") && !it.isOverdue(now) }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        SectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Boss Personal Reminders (IST)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedButton(onClick = { showManualReminderDialog = true }) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Manual")
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = naturalReminderText,
                                onValueChange = { naturalReminderText = it },
                                placeholder = { Text("e.g. Remind me tomorrow at 11 AM to check pending complaints") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("boss_reminder_nlp_input")
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    bossControlViewModel.createReminderFromNaturalLanguage(naturalReminderText) {
                                        naturalReminderText = ""
                                    }
                                },
                                enabled = naturalReminderText.trim().length >= 3 && !isBusy,
                                modifier = Modifier.fillMaxWidth().testTag("boss_reminder_nlp_create_btn")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create AI Reminder")
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("UPCOMING", "OVERDUE", "COMPLETED").forEach { f ->
                                    FilterChip(
                                        selected = reminderFilter == f,
                                        onClick = { reminderFilter = f },
                                        label = { Text(f) }
                                    )
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item { EmptyStateView("No $reminderFilter Reminders", "Use natural language or Manual add to schedule Boss reminders.") }
                    } else {
                        items(filtered, key = { it.id }) { rem ->
                            val overdue = rem.isOverdue(now)
                            SectionCard(contentPadding = PaddingValues(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rem.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${formatTimestamp(rem.remindAt, "dd MMM yyyy, hh:mm a")} IST · ${rem.recurrenceEnum.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (overdue) StatusError else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        label = if (overdue) "OVERDUE" else rem.status,
                                        tone = when {
                                            overdue -> BadgeTone.ERROR
                                            rem.status == "COMPLETED" -> BadgeTone.SUCCESS
                                            else -> BadgeTone.INFO
                                        }
                                    )
                                }
                                if (rem.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(rem.description, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (rem.status != "COMPLETED") {
                                        Button(onClick = { bossControlViewModel.updateReminderStatus(rem.id, "COMPLETED") }) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Done", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(onClick = { bossControlViewModel.updateReminderStatus(rem.id, "SNOOZED", snoozeMinutes = 60) }) {
                                            Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("+1h", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = { bossControlViewModel.deleteReminder(rem.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete reminder", tint = StatusError, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OperationsTab.FOLLOW_UPS -> {
                var delayHoursText by remember(settings.followupDelayHours) { mutableStateOf(settings.followupDelayHours.toString()) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        SectionCard {
                            Text("Automatic Follow-Up Queue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Deduplicated reminders for pending support, tasks, meetings, and withdrawals. Respects user notification preferences.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = delayHoursText,
                                    onValueChange = { delayHoursText = it.filter(Char::isDigit).take(3) },
                                    label = { Text("Delay (hours)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.width(120.dp)
                                )
                                Button(
                                    onClick = {
                                        val hrs = (delayHoursText.toIntOrNull() ?: 24).coerceIn(1, 168)
                                        bossControlViewModel.scanAndSyncFollowUps(bossRequests, submissions, withdrawals, hrs)
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f).testTag("followup_scan_sync_btn")
                                ) {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Scan & Sync")
                                }
                            }
                        }
                    }

                    if (followUps.isEmpty()) {
                        item { EmptyStateView("No Follow-Ups Queued", "Tap Scan & Sync to detect overdue tasks, withdrawals, meetings, or support items.") }
                    } else {
                        items(followUps, key = { it.id }) { fu ->
                            SectionCard(contentPadding = PaddingValues(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${fu.memberName} (${fu.memberCode}) · ${fu.followupType}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusPill(
                                        label = fu.status,
                                        tone = when (fu.status) {
                                            "SENT", "RESOLVED" -> BadgeTone.SUCCESS
                                            "PAUSED" -> BadgeTone.WARNING
                                            "CANCELLED" -> BadgeTone.NEUTRAL
                                            else -> BadgeTone.INFO
                                        }
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(fu.message, style = MaterialTheme.typography.bodySmall)
                                if (fu.status == "SCHEDULED" || fu.status == "PAUSED") {
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(onClick = { bossControlViewModel.updateFollowUp(fu.id, "SENT", sendNow = true) }) {
                                            Text("Send Now", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(onClick = {
                                            bossControlViewModel.updateFollowUp(fu.id, if (fu.status == "PAUSED") "SCHEDULED" else "PAUSED")
                                        }) {
                                            Text(if (fu.status == "PAUSED") "Resume" else "Pause", style = MaterialTheme.typography.labelSmall)
                                        }
                                        TextButton(onClick = { bossControlViewModel.updateFollowUp(fu.id, "CANCELLED") }) {
                                            Text("Cancel", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OperationsTab.REFERRALS -> {
                var commissionText by remember(settings.referralCommissionAmount) {
                    mutableStateOf(settings.referralCommissionAmount.toString())
                }
                val topReferrers = remember(users) {
                    users.filter { it.referralCount > 0L }.sortedByDescending { it.referralCount }
                }
                val totalReferrals = remember(users) { users.sumOf { it.referralCount } }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = StatusSuccess)
                                Column {
                                    Text("Referral Management", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Total Referrals: $totalReferrals · Active Referrers: ${topReferrers.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = commissionText,
                                    onValueChange = { commissionText = it.filter(Char::isDigit).take(5) },
                                    label = { Text("Referral Commission (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    bossControlViewModel.saveControlSettings(
                                        globalAiEnabled = settings.globalAiEnabled,
                                        defaultNewUserAiEnabled = settings.defaultNewUserAiEnabled,
                                        smartReplyEnabled = settings.smartReplyEnabled,
                                        dailyReportTimeIst = settings.dailyReportTimeIst,
                                        alertEnabledCategories = settings.alertEnabledCategories,
                                        followupDelayHours = settings.followupDelayHours,
                                        referralCommissionAmount = commissionText.toLongOrNull() ?: 50L
                                    )
                                }) { Text("Save") }
                            }
                        }
                    }

                    if (topReferrers.isEmpty()) {
                        item { EmptyStateView("No Referrals Yet", "Top member referrers will rank here automatically.") }
                    } else {
                        items(topReferrers, key = { it.uid }) { u ->
                            SectionCard(contentPadding = PaddingValues(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("${u.fullName} (${u.memberCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("Completed Tasks: ${u.totalCompletedWork}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("${u.referralCount} refs", style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = StatusSuccess)
                                }
                            }
                        }
                    }
                }
            }

            OperationsTab.ADMIN_ROLES -> {
                val admins = remember(users) { users.filter { it.isAdminUser } }
                val regularMembers = remember(users) { users.filter { !it.isAdminUser } }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Admin Role Management (RBAC)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Server-enforced permissions. Only Super Admin can modify roles.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            AdminRoleType.entries.forEach { r ->
                                Text("• ${r.displayName}: ${r.summary}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    item { Text("Current Admins (${admins.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    items(admins, key = { "adm_${it.uid}" }) { u ->
                        SectionCard(contentPadding = PaddingValues(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${u.fullName} (${u.memberCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusPill(label = u.adminRoleEnum.displayName, tone = BadgeTone.INFO)
                                }
                                if (u.uid != adminUser.uid) {
                                    OutlinedButton(onClick = { roleEditingMember = u }) { Text("Change Role") }
                                } else {
                                    StatusPill(label = "You", tone = BadgeTone.SUCCESS)
                                }
                            }
                        }
                    }

                    item { Text("Promote Member to Admin", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    items(regularMembers.take(25), key = { "mem_${it.uid}" }) { u ->
                        SectionCard(contentPadding = PaddingValues(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${u.fullName} (${u.memberCode})", style = MaterialTheme.typography.titleSmall)
                                    Text(u.phoneNumber ?: "@${u.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(onClick = { roleEditingMember = u }) { Text("Assign Role") }
                            }
                        }
                    }
                }
            }
        }
    }

    // Manual Reminder Dialog
    if (showManualReminderDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var dateIst by remember { mutableStateOf(BossMeetingScheduler.istDateString(0)) }
        var time24h by remember { mutableStateOf("11:00") }
        var recurrence by remember { mutableStateOf(ReminderRecurrence.NONE) }

        AlertDialog(
            onDismissRequest = { showManualReminderDialog = false },
            title = { Text("New Boss Reminder (IST)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Notes (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dateIst, onValueChange = { dateIst = it }, label = { Text("YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = time24h, onValueChange = { time24h = it }, label = { Text("HH:mm") }, singleLine = true, modifier = Modifier.weight(0.8f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ReminderRecurrence.entries.forEach { rec ->
                            FilterChip(selected = recurrence == rec, onClick = { recurrence = rec }, label = { Text(rec.label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        bossControlViewModel.saveReminderManual(
                            title = title,
                            description = desc,
                            dateIsoIst = dateIst,
                            time24h = time24h,
                            recurrence = recurrence.value
                        ) { showManualReminderDialog = false }
                    },
                    enabled = title.trim().length >= 2
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showManualReminderDialog = false }) { Text("Cancel") } }
        )
    }

    // Assign Admin Role Dialog (Super Admin Only)
    roleEditingMember?.let { target ->
        var chosenRole by remember(target.uid) { mutableStateOf(if (target.isAdminUser) target.adminRoleEnum.value else "SUPPORT_ADMIN") }
        AlertDialog(
            onDismissRequest = { roleEditingMember = null },
            title = { Text("Assign Role · ${target.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val allOptions = listOf("MEMBER") + AdminRoleType.entries.map { it.value }
                    allOptions.forEach { r ->
                        FilterChip(
                            selected = chosenRole == r,
                            onClick = { chosenRole = r },
                            label = { Text(r.replace('_', ' ')) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    bossControlViewModel.assignAdminRole(target.uid, chosenRole) {
                        roleEditingMember = null
                    }
                }) { Text("Save Role") }
            },
            dismissButton = { TextButton(onClick = { roleEditingMember = null }) { Text("Cancel") } }
        )
    }
}

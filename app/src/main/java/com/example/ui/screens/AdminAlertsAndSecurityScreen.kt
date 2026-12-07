package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppSettings
import com.example.data.model.AuditLog
import com.example.data.model.MessagePriorityCategory
import com.example.data.model.SuspiciousActivityAlert
import com.example.data.model.SuspiciousReviewStatus
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.BossControlViewModel

enum class AlertsSecurityTab(val label: String) {
    IMPORTANT_ALERTS("Important Alerts"),
    SUSPICIOUS("Suspicious Activity"),
    SECURITY_LOGS("Security & Audit")
}

@Composable
fun AdminAlertsAndSecurityScreen(
    settings: AppSettings,
    users: List<UserProfile>,
    submissions: List<TaskSubmission>,
    withdrawals: List<WithdrawalRequest>,
    transactions: List<WalletTransaction>,
    auditLogs: List<AuditLog>,
    bossControlViewModel: BossControlViewModel,
    onOpenChatWithUser: (String) -> Unit,
    initialTab: AlertsSecurityTab = AlertsSecurityTab.IMPORTANT_ALERTS
) {
    val importantAlerts by bossControlViewModel.importantAlerts.collectAsStateWithLifecycle()
    val suspiciousAlerts by bossControlViewModel.suspiciousAlerts.collectAsStateWithLifecycle()
    val isBusy by bossControlViewModel.isBusy.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }
    var showOnlyUnreviewed by remember { mutableStateOf(true) }
    var showCategoryConfigDialog by remember { mutableStateOf(false) }
    var reviewingSuspicious by remember { mutableStateOf<SuspiciousActivityAlert?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val openAlerts = importantAlerts.count { !it.reviewed }
            val openRisk = suspiciousAlerts.count { it.status == "OPEN" || it.status == "UNDER_REVIEW" }
            AlertsSecurityTab.entries.forEach { tab ->
                val countSuffix = when (tab) {
                    AlertsSecurityTab.IMPORTANT_ALERTS -> " ($openAlerts)"
                    AlertsSecurityTab.SUSPICIOUS -> " ($openRisk)"
                    AlertsSecurityTab.SECURITY_LOGS -> " (${auditLogs.size})"
                }
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text("${tab.label}$countSuffix") }
                )
            }
        }

        when (activeTab) {
            AlertsSecurityTab.IMPORTANT_ALERTS -> {
                val filtered = remember(importantAlerts, selectedCategoryFilter, showOnlyUnreviewed) {
                    importantAlerts.filter { alert ->
                        (!showOnlyUnreviewed || !alert.reviewed) &&
                            (selectedCategoryFilter == "ALL" || alert.category == selectedCategoryFilter)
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
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = StatusError)
                                    Text("Important Message Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { showCategoryConfigDialog = true },
                                    modifier = Modifier.testTag("alert_categories_config_btn")
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Triggers")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = showOnlyUnreviewed,
                                    onClick = { showOnlyUnreviewed = !showOnlyUnreviewed },
                                    label = { Text(if (showOnlyUnreviewed) "Unreviewed Only" else "Showing All") }
                                )
                                FilterChip(
                                    selected = selectedCategoryFilter == "ALL",
                                    onClick = { selectedCategoryFilter = "ALL" },
                                    label = { Text("All Categories") }
                                )
                                MessagePriorityCategory.entries.filter { it != MessagePriorityCategory.NORMAL }.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategoryFilter == cat.value,
                                        onClick = { selectedCategoryFilter = cat.value },
                                        label = { Text(cat.displayName) }
                                    )
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "All Clear",
                                subtitle = "No matching priority alerts right now. Routine normal chats are kept out of this queue."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { alert ->
                            SectionCard(contentPadding = PaddingValues(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${alert.memberName} (${alert.memberCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(formatTimestamp(alert.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(
                                        label = "${alert.categoryEnum.displayName} · ${alert.priority}",
                                        tone = if (alert.priority in setOf("HIGH", "URGENT")) BadgeTone.ERROR else BadgeTone.WARNING
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(alert.messagePreview, style = MaterialTheme.typography.bodySmall)
                                if (!alert.aiSummary.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("AI Summary: ${alert.aiSummary}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onOpenChatWithUser(alert.memberUid) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Open Chat")
                                    }
                                    OutlinedButton(
                                        onClick = { bossControlViewModel.markAlertReviewed(alert.id, !alert.reviewed) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (alert.reviewed) "Reopen" else "Mark Reviewed")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AlertsSecurityTab.SUSPICIOUS -> {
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Suspicious Activity Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Advisory review only — NEVER auto-bans, auto-freezes, or auto-rejects.", style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                                }
                                Button(
                                    onClick = { bossControlViewModel.runSuspiciousPatternScan(users, submissions, withdrawals, transactions) },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("run_suspicious_scan_btn")
                                ) {
                                    Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Scan Now")
                                }
                            }
                        }
                    }

                    if (suspiciousAlerts.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No Suspicious Signals Flagged",
                                subtitle = "Tap Scan Now to inspect duplicate links, repeated invalid submissions, referral anomalies, and transaction bursts."
                            )
                        }
                    } else {
                        items(suspiciousAlerts, key = { it.id }) { alert ->
                            SectionCard(contentPadding = PaddingValues(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${alert.memberName} (${alert.memberCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(alert.signalType.replace('_', ' '), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    StatusPill(
                                        label = "${alert.severity} · ${alert.statusEnum.label}",
                                        tone = when (alert.statusEnum) {
                                            SuspiciousReviewStatus.LEGITIMATE, SuspiciousReviewStatus.CLOSED -> BadgeTone.SUCCESS
                                            SuspiciousReviewStatus.ESCALATED -> BadgeTone.ERROR
                                            else -> BadgeTone.WARNING
                                        }
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(alert.summary, style = MaterialTheme.typography.bodySmall)
                                if (!alert.adminNotes.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Admin Note: ${alert.adminNotes}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { reviewingSuspicious = alert }, modifier = Modifier.weight(1f)) {
                                        Text("Review / Add Note")
                                    }
                                    OutlinedButton(onClick = { onOpenChatWithUser(alert.memberUid) }) {
                                        Text("Chat")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AlertsSecurityTab.SECURITY_LOGS -> {
                val multiDeviceUsers = remember(users) { users.filter { it.devices.size >= 2 } }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Security Center & Device Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Accounts with 2+ devices: ${multiDeviceUsers.size} · Audit records: ${auditLogs.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (multiDeviceUsers.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                multiDeviceUsers.take(5).forEach { u ->
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Devices, contentDescription = null, modifier = Modifier.size(15.dp), tint = StatusWarning)
                                        Spacer(Modifier.width(6.dp))
                                        Text("${u.fullName} (${u.memberCode}): ${u.devices.joinToString(", ")}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    item { Text("Admin Audit Trail", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    if (auditLogs.isEmpty()) {
                        item { EmptyStateView("No Audit Entries", "Admin role changes, payout approvals, and AI actions appear here.") }
                    } else {
                        items(auditLogs.take(50), key = { it.id }) { log ->
                            SectionCard(contentPadding = PaddingValues(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(log.action.replace('_', ' '), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(formatTimestamp(log.createdAt, "dd MMM hh:mm a"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${log.actorName} · ${log.details}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    // Configure Alert Categories Dialog
    if (showCategoryConfigDialog) {
        var selectedSet by remember(settings.alertEnabledCategories) {
            mutableStateOf(settings.alertEnabledCategories.toSet())
        }
        AlertDialog(
            onDismissRequest = { showCategoryConfigDialog = false },
            title = { Text("Configure Priority Alert Categories") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    MessagePriorityCategory.entries.filter { it != MessagePriorityCategory.NORMAL }.forEach { cat ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = cat.value in selectedSet,
                                onCheckedChange = { checked ->
                                    selectedSet = if (checked) selectedSet + cat.value else selectedSet - cat.value
                                }
                            )
                            Text(cat.displayName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    bossControlViewModel.saveControlSettings(
                        globalAiEnabled = settings.globalAiEnabled,
                        defaultNewUserAiEnabled = settings.defaultNewUserAiEnabled,
                        smartReplyEnabled = settings.smartReplyEnabled,
                        dailyReportTimeIst = settings.dailyReportTimeIst,
                        alertEnabledCategories = selectedSet.toList(),
                        followupDelayHours = settings.followupDelayHours,
                        referralCommissionAmount = settings.referralCommissionAmount
                    ) { showCategoryConfigDialog = false }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCategoryConfigDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Review Suspicious Alert Dialog
    reviewingSuspicious?.let { alert ->
        var chosenStatus by remember(alert.id) { mutableStateOf(alert.statusEnum) }
        var notes by remember(alert.id) { mutableStateOf(alert.adminNotes.orEmpty()) }
        AlertDialog(
            onDismissRequest = { reviewingSuspicious = null },
            title = { Text("Review Signal · ${alert.memberCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = StatusSuccess.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.25f))
                    ) {
                        Text(
                            "Advisory only — updating this status never blocks or penalizes the user automatically.",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Text(alert.summary, style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SuspiciousReviewStatus.entries.forEach { st ->
                            FilterChip(
                                selected = chosenStatus == st,
                                onClick = { chosenStatus = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Private Admin Investigation Notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    bossControlViewModel.reviewSuspiciousAlert(alert.id, chosenStatus.value, notes)
                    reviewingSuspicious = null
                }) { Text("Save Review") }
            },
            dismissButton = {
                TextButton(onClick = { reviewingSuspicious = null }) { Text("Cancel") }
            }
        )
    }
}

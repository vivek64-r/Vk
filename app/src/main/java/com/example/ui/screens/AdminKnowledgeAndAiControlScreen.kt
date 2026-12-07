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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.data.model.Conversation
import com.example.data.model.KnowledgeArticle
import com.example.data.model.KnowledgeStatus
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.BossControlViewModel

enum class AiControlTab(val label: String) {
    KNOWLEDGE_BASE("Knowledge Base"),
    HELPER_CONTROL("AI Controls"),
    AI_MONITORING("AI Monitoring")
}

private val KB_CATEGORIES = listOf("General", "Tasks & Rules", "Rewards & Payouts", "Referrals", "Account & Verification", "Boss Meetings")

@Composable
fun AdminKnowledgeAndAiControlScreen(
    settings: AppSettings,
    conversations: List<Conversation>,
    bossControlViewModel: BossControlViewModel,
    onToggleUserAi: (String, Boolean) -> Unit,
    initialTab: AiControlTab = AiControlTab.KNOWLEDGE_BASE
) {
    val articles by bossControlViewModel.knowledgeArticles.collectAsStateWithLifecycle()
    val versions by bossControlViewModel.selectedArticleVersions.collectAsStateWithLifecycle()
    val telemetryLogs by bossControlViewModel.telemetryLogs.collectAsStateWithLifecycle()
    val isBusy by bossControlViewModel.isBusy.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var editingArticle by remember { mutableStateOf<KnowledgeArticle?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var viewingVersionsFor by remember { mutableStateOf<KnowledgeArticle?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiControlTab.entries.forEach { tab ->
                val count = when (tab) {
                    AiControlTab.KNOWLEDGE_BASE -> " (${articles.count { it.statusEnum == KnowledgeStatus.PUBLISHED }})"
                    AiControlTab.HELPER_CONTROL -> ""
                    AiControlTab.AI_MONITORING -> " (${telemetryLogs.size})"
                }
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text("${tab.label}$count") }
                )
            }
        }

        when (activeTab) {
            AiControlTab.KNOWLEDGE_BASE -> {
                val filtered = remember(articles, searchQuery, statusFilter) {
                    val q = searchQuery.trim().lowercase()
                    articles.filter { art ->
                        (statusFilter == "ALL" || art.status == statusFilter) &&
                            (q.isBlank() || art.title.lowercase().contains(q) || art.content.lowercase().contains(q) || art.category.lowercase().contains(q))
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Smart Knowledge Base", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Yteem Helper uses ONLY Published entries as official rules.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(
                                    onClick = { showCreateDialog = true },
                                    modifier = Modifier.testTag("kb_add_article_btn")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search knowledge articles...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf("ALL", "PUBLISHED", "DRAFT", "ARCHIVED").forEach { st ->
                                    FilterChip(
                                        selected = statusFilter == st,
                                        onClick = { statusFilter = st },
                                        label = { Text(st) }
                                    )
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No Knowledge Entries",
                                subtitle = "Add official policies, task rules, and FAQs. Publish them so Yteem Helper answers accurately without inventing rules."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { art ->
                            SectionCard(contentPadding = PaddingValues(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(art.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${art.category} · v${art.versionNumber} · Updated ${formatTimestamp(art.updatedAt, "dd MMM")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(
                                        label = art.statusEnum.label,
                                        tone = when (art.statusEnum) {
                                            KnowledgeStatus.PUBLISHED -> BadgeTone.SUCCESS
                                            KnowledgeStatus.DRAFT -> BadgeTone.WARNING
                                            KnowledgeStatus.ARCHIVED -> BadgeTone.NEUTRAL
                                        }
                                    )
                                }
                                if (art.hasConflict && !art.conflictNote.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Surface(
                                        color = StatusWarning.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.4f))
                                    ) {
                                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(art.conflictNote, style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(art.content, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        val nextStatus = if (art.statusEnum == KnowledgeStatus.PUBLISHED) "DRAFT" else "PUBLISHED"
                                        OutlinedButton(onClick = { bossControlViewModel.setKnowledgeStatus(art.id, nextStatus) }) {
                                            Text(if (nextStatus == "PUBLISHED") "Publish" else "Unpublish", style = MaterialTheme.typography.labelSmall)
                                        }
                                        if (art.statusEnum != KnowledgeStatus.ARCHIVED) {
                                            TextButton(onClick = { bossControlViewModel.setKnowledgeStatus(art.id, "ARCHIVED") }) {
                                                Text("Archive", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            viewingVersionsFor = art
                                            bossControlViewModel.loadKnowledgeVersions(art.id)
                                        }) {
                                            Icon(Icons.Filled.History, contentDescription = "Version history", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { editingArticle = art }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit article", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { bossControlViewModel.deleteKnowledgeArticle(art.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete article", tint = StatusError, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AiControlTab.HELPER_CONTROL -> {
                var globalAi by remember(settings.globalAiEnabled) { mutableStateOf(settings.globalAiEnabled) }
                var defaultNewUserAi by remember(settings.defaultNewUserAiEnabled) { mutableStateOf(settings.defaultNewUserAiEnabled) }
                var smartReply by remember(settings.smartReplyEnabled) { mutableStateOf(settings.smartReplyEnabled) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionCard {
                            Text("Yteem Helper Global Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            ToggleControlRow("Global Yteem Helper AI", "Master kill-switch for automated user AI replies", globalAi) { globalAi = it }
                            ToggleControlRow("Default AI ON for New Users", "Automatically enable AI for new member threads", defaultNewUserAi) { defaultNewUserAi = it }
                            ToggleControlRow("Admin Smart Reply Suggestions", "Show AI-drafted reply suggestions inside Boss chat", smartReply) { smartReply = it }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    bossControlViewModel.saveControlSettings(
                                        globalAiEnabled = globalAi,
                                        defaultNewUserAiEnabled = defaultNewUserAi,
                                        smartReplyEnabled = smartReply,
                                        dailyReportTimeIst = settings.dailyReportTimeIst,
                                        alertEnabledCategories = settings.alertEnabledCategories,
                                        followupDelayHours = settings.followupDelayHours,
                                        referralCommissionAmount = settings.referralCommissionAmount
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth().testTag("save_ai_global_controls_btn")
                            ) { Text("Save AI Control Settings") }
                        }
                    }

                    item { Text("Per-User AI Override (${conversations.size} threads)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    items(conversations.take(40), key = { it.memberUid }) { conv ->
                        SectionCard(contentPadding = PaddingValues(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${conv.memberName} (${conv.memberCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (conv.isAiActive) "AI Automatic Mode" else "Manual Takeover / Paused",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (conv.isAiActive) StatusSuccess else StatusWarning
                                    )
                                }
                                Switch(
                                    checked = conv.isAiActive,
                                    onCheckedChange = { enabled -> onToggleUserAi(conv.memberUid, enabled) }
                                )
                            }
                        }
                    }
                }
            }

            AiControlTab.AI_MONITORING -> {
                val totalCalls = telemetryLogs.size
                val successCount = telemetryLogs.count { it.success }
                val failCount = telemetryLogs.count { !it.success }
                val escalatedCount = telemetryLogs.count { it.escalated }
                val avgLatency = if (telemetryLogs.isNotEmpty()) telemetryLogs.map { it.latencyMs }.average().toLong() else 0L
                val modelCounts = remember(telemetryLogs) {
                    telemetryLogs.filter { it.modelUsed.isNotBlank() }.groupingBy { it.modelUsed }.eachCount()
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        SectionCard {
                            Text("AI Monitoring Center", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MonitorMiniKpi("Total", "$totalCalls", BluePrimary, Modifier.weight(1f))
                                MonitorMiniKpi("Success", "$successCount", StatusSuccess, Modifier.weight(1f))
                                MonitorMiniKpi("Failed", "$failCount", StatusError, Modifier.weight(1f))
                                MonitorMiniKpi("Escalated", "$escalatedCount", StatusWarning, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Avg Latency: ${avgLatency}ms", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily)
                            if (modelCounts.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Models: " + modelCounts.entries.joinToString(" · ") { "${it.key} (${it.value})" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item { Text("Recent AI Telemetry & Error Logs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    if (telemetryLogs.isEmpty()) {
                        item { EmptyStateView("No AI Telemetry Yet", "Yteem Helper chats, latency, language detection, and errors appear here.") }
                    } else {
                        items(telemetryLogs.take(40), key = { it.id }) { log ->
                            SectionCard(contentPadding = PaddingValues(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${log.featureType} · ${log.memberCode ?: "Admin"}", style = MaterialTheme.typography.titleSmall)
                                    StatusPill(
                                        label = if (log.success) "${log.latencyMs}ms" else "FAILED",
                                        tone = if (log.success) BadgeTone.SUCCESS else BadgeTone.ERROR
                                    )
                                }
                                Text(
                                    "Model: ${log.modelUsed.ifBlank { "-" }} · Lang: ${log.detectedLanguage ?: "-"} · ${formatTimestamp(log.createdAt, "dd MMM hh:mm a")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!log.errorMessage.isNullOrBlank()) {
                                    Text("Error: ${log.errorMessage}", style = MaterialTheme.typography.labelSmall, color = StatusError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create / Edit Knowledge Article Dialog
    if (showCreateDialog || editingArticle != null) {
        val art = editingArticle
        var title by remember(art?.id) { mutableStateOf(art?.title.orEmpty()) }
        var category by remember(art?.id) { mutableStateOf(art?.category ?: "General") }
        var content by remember(art?.id) { mutableStateOf(art?.content.orEmpty()) }
        var status by remember(art?.id) { mutableStateOf(art?.status ?: "PUBLISHED") }

        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
                editingArticle = null
            },
            title = { Text(if (art == null) "New Knowledge Entry" else "Edit Knowledge (v${art.versionNumber + 1})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        KB_CATEGORIES.forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Official Policy / Answer Content") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DRAFT", "PUBLISHED", "ARCHIVED").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        bossControlViewModel.saveKnowledgeArticle(art?.id, title, category, content, status) {
                            showCreateDialog = false
                            editingArticle = null
                        }
                    },
                    enabled = title.trim().length >= 2 && content.trim().length >= 4
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateDialog = false
                    editingArticle = null
                }) { Text("Cancel") }
            }
        )
    }

    // Version History Dialog
    viewingVersionsFor?.let { art ->
        AlertDialog(
            onDismissRequest = { viewingVersionsFor = null },
            title = { Text("Version History · ${art.title}") },
            text = {
                if (versions.isEmpty()) {
                    Text("No saved revisions found yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(versions, key = { it.id }) { ver ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("v${ver.versionNumber} · ${ver.status} · ${ver.editedByName ?: "Admin"}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(formatTimestamp(ver.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    Text(ver.content, style = MaterialTheme.typography.bodySmall, maxLines = 4)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewingVersionsFor = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun ToggleControlRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun MonitorMiniKpi(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppSettings
import com.example.data.model.BossMeetingScheduler
import com.example.data.model.BossRequest
import com.example.data.model.BossRequestStatus
import com.example.data.model.BossRequestType
import com.example.data.model.CommHistoryEvent
import com.example.data.model.MeetingSlot
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.EncodedOrRemoteImage
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VipViolet
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.UiState

private enum class BossCenterSection(val label: String) {
    ALL("All Requests"),
    DIRECT_CHAT("Direct Chat"),
    MEETINGS("Meetings"),
    VOICE_CALLS("Voice Calls"),
    COMPLAINTS("Complaints"),
    SUGGESTIONS("Suggestions"),
    PROPOSALS("Business Proposals"),
    PENDING("Pending Responses"),
    UPCOMING_MEETINGS("Upcoming Meetings"),
    COMPLETED("Completed"),
    HISTORY("Comm History")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BossCommunicationCenterScreen(
    settings: AppSettings,
    communityViewModel: CommunityViewModel,
    onOpenMemberChat: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val allRequestsState by communityViewModel.allBossRequests.collectAsStateWithLifecycle()
    val historyState by communityViewModel.commHistory.collectAsStateWithLifecycle()
    val availableSlots by communityViewModel.availableSlots.collectAsStateWithLifecycle()
    val isLoadingSlots by communityViewModel.isLoadingSlots.collectAsStateWithLifecycle()
    val isBusy by communityViewModel.isBossRequestBusy.collectAsStateWithLifecycle()

    val allRequests = (allRequestsState as? UiState.Success)?.data ?: emptyList()
    val historyEvents = (historyState as? UiState.Success)?.data ?: emptyList()

    var activeSection by remember { mutableStateOf(BossCenterSection.ALL) }
    var search by remember { mutableStateOf("") }
    var managingRequest by remember { mutableStateOf<BossRequest?>(null) }
    var showAvailabilityDialog by remember { mutableStateOf(false) }
    var previewImage by remember { mutableStateOf<String?>(null) }

    val nowMs = System.currentTimeMillis()
    val filteredRequests = remember(allRequests, activeSection, search) {
        val q = search.trim().lowercase()
        allRequests.filter { req ->
            val matchesSection = when (activeSection) {
                BossCenterSection.ALL -> true
                BossCenterSection.DIRECT_CHAT -> req.typeEnum in listOf(
                    BossRequestType.DIRECT_CHAT,
                    BossRequestType.PERSONAL_HELP,
                    BossRequestType.IMPORTANT_ISSUE
                )
                BossCenterSection.MEETINGS -> req.typeEnum == BossRequestType.MEETING
                BossCenterSection.VOICE_CALLS -> req.typeEnum == BossRequestType.VOICE_CALL
                BossCenterSection.COMPLAINTS -> req.typeEnum == BossRequestType.COMPLAINT
                BossCenterSection.SUGGESTIONS -> req.typeEnum == BossRequestType.SUGGESTION
                BossCenterSection.PROPOSALS -> req.typeEnum == BossRequestType.BUSINESS_PROPOSAL
                BossCenterSection.PENDING -> !req.statusEnum.isTerminal
                BossCenterSection.UPCOMING_MEETINGS -> req.typeEnum == BossRequestType.MEETING &&
                    req.statusEnum == BossRequestStatus.CONFIRMED &&
                    (req.scheduledStartAt?.toDate()?.time ?: 0L) >= nowMs - 15 * 60_000L
                BossCenterSection.COMPLETED -> req.statusEnum.isTerminal
                BossCenterSection.HISTORY -> false
            }
            val matchesQ = q.isBlank() ||
                req.memberName.lowercase().contains(q) ||
                req.memberCode.lowercase().contains(q) ||
                req.memberUid.lowercase().contains(q) ||
                req.requestCode.lowercase().contains(q) ||
                req.category.lowercase().contains(q) ||
                req.description.lowercase().contains(q)
            matchesSection && matchesQ
        }
    }

    val filteredHistory = remember(historyEvents, search) {
        val q = search.trim().lowercase()
        if (q.isBlank()) historyEvents
        else historyEvents.filter { ev ->
            ev.memberName.lowercase().contains(q) ||
                ev.memberCode.lowercase().contains(q) ||
                ev.eventType.lowercase().contains(q) ||
                ev.summary.lowercase().contains(q)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "BOSS COMMUNICATION CENTER",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Meetings ${settings.bossMeetingStartTime}–${settings.bossMeetingEndTime} IST · Calls ${if (settings.bossCallsEnabled) "ON" else "OFF"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("boss_center_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Admin Panel")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAvailabilityDialog = true },
                        modifier = Modifier.testTag("boss_availability_settings_button")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Boss Availability Settings")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search by Name, UID, YT Code, Request ID") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("boss_center_search")
            )
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BossCenterSection.entries.forEach { section ->
                    val count = when (section) {
                        BossCenterSection.ALL -> allRequests.size
                        BossCenterSection.DIRECT_CHAT -> allRequests.count {
                            it.typeEnum in listOf(BossRequestType.DIRECT_CHAT, BossRequestType.PERSONAL_HELP, BossRequestType.IMPORTANT_ISSUE)
                        }
                        BossCenterSection.MEETINGS -> allRequests.count { it.typeEnum == BossRequestType.MEETING }
                        BossCenterSection.VOICE_CALLS -> allRequests.count { it.typeEnum == BossRequestType.VOICE_CALL }
                        BossCenterSection.COMPLAINTS -> allRequests.count { it.typeEnum == BossRequestType.COMPLAINT }
                        BossCenterSection.SUGGESTIONS -> allRequests.count { it.typeEnum == BossRequestType.SUGGESTION }
                        BossCenterSection.PROPOSALS -> allRequests.count { it.typeEnum == BossRequestType.BUSINESS_PROPOSAL }
                        BossCenterSection.PENDING -> allRequests.count { !it.statusEnum.isTerminal }
                        BossCenterSection.UPCOMING_MEETINGS -> allRequests.count {
                            it.typeEnum == BossRequestType.MEETING &&
                                it.statusEnum == BossRequestStatus.CONFIRMED &&
                                (it.scheduledStartAt?.toDate()?.time ?: 0L) >= nowMs - 15 * 60_000L
                        }
                        BossCenterSection.COMPLETED -> allRequests.count { it.statusEnum.isTerminal }
                        BossCenterSection.HISTORY -> historyEvents.size
                    }
                    FilterChip(
                        selected = activeSection == section,
                        onClick = { activeSection = section },
                        label = { Text("${section.label} ($count)", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("boss_section_${section.name.lowercase()}")
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (activeSection == BossCenterSection.HISTORY) {
                if (filteredHistory.isEmpty()) {
                    EmptyStateView("No communication history yet", "AI replies, Boss replies, takeovers, meetings, and requests appear here.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredHistory, key = { it.id }) { ev ->
                            CommHistoryCard(ev = ev, onOpenChat = { onOpenMemberChat(ev.memberUid) })
                        }
                    }
                }
            } else {
                when (allRequestsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> EmptyStateView("Unable to load Boss Center", (allRequestsState as UiState.Error).message)
                    is UiState.Success -> {
                        if (filteredRequests.isEmpty()) {
                            EmptyStateView("No requests in ${activeSection.label}", "Matching member requests will appear here automatically.")
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                items(filteredRequests, key = { it.id }) { req ->
                                    BossRequestAdminCard(
                                        req = req,
                                        onOpenChat = { onOpenMemberChat(req.memberUid) },
                                        onManage = { managingRequest = req },
                                        onStartPhoneCall = { phone ->
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                            runCatching { context.startActivity(intent) }
                                        },
                                        onPreviewImage = { previewImage = it }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    managingRequest?.let { req ->
        ManageBossRequestDialog(
            req = req,
            availableSlots = availableSlots,
            isLoadingSlots = isLoadingSlots,
            isBusy = isBusy,
            onLoadSlots = { dateIso -> communityViewModel.loadAvailableSlots(dateIso) },
            onSave = { newStatus, reply, internalNotes, rescheduledIso ->
                communityViewModel.adminUpdateBossRequest(
                    requestId = req.id,
                    status = newStatus,
                    adminReply = reply,
                    internalNotes = internalNotes,
                    rescheduledStartIso = rescheduledIso
                ) {
                    managingRequest = null
                }
            },
            onDismiss = { managingRequest = null }
        )
    }

    if (showAvailabilityDialog) {
        BossAvailabilitySettingsDialog(
            settings = settings,
            isBusy = isBusy,
            onSave = { startHm, endHm, dur, buf, callsOn ->
                communityViewModel.adminUpdateBossAvailability(
                    startTimeHm = startHm,
                    endTimeHm = endHm,
                    durationMins = dur,
                    bufferMins = buf,
                    callsEnabled = callsOn
                ) {
                    showAvailabilityDialog = false
                }
            },
            onDismiss = { showAvailabilityDialog = false }
        )
    }

    previewImage?.let { img ->
        FullScreenImageDialog(imageSource = img, onDismiss = { previewImage = null })
    }
}

@Composable
private fun BossRequestAdminCard(
    req: BossRequest,
    onOpenChat: () -> Unit,
    onManage: () -> Unit,
    onStartPhoneCall: (String) -> Unit,
    onPreviewImage: (String) -> Unit
) {
    val tone = when (req.statusEnum) {
        BossRequestStatus.CONFIRMED,
        BossRequestStatus.ACCEPTED,
        BossRequestStatus.RESOLVED,
        BossRequestStatus.COMPLETED,
        BossRequestStatus.IMPLEMENTED -> BadgeTone.SUCCESS
        BossRequestStatus.REJECTED,
        BossRequestStatus.DECLINED,
        BossRequestStatus.CANCELLED -> BadgeTone.ERROR
        BossRequestStatus.UNDER_REVIEW -> BadgeTone.INFO
        else -> BadgeTone.WARNING
    }

    SectionCard(contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(req.requestCode, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = BluePrimary)
                    StatusPill(req.typeEnum.shortLabel, BadgeTone.INFO)
                }
                StatusPill(req.userVisibleStatus, tone)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(req.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                MemberCodeBadge(req.memberCode)
            }

            Text(
                text = "UID: ${req.memberUid}" + if (req.memberPhone.isNotBlank()) " · Phone: ${req.memberPhone}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (req.category.isNotBlank()) {
                Text(
                    text = "Category: ${req.category}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(req.description, style = MaterialTheme.typography.bodyMedium)

            if (!req.relatedRefId.isNullOrBlank()) {
                Text(
                    text = "Ref ID: ${req.relatedRefId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (req.scheduledStartAt != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = VipViolet.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, VipViolet.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = VipViolet, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Slot: ${BossMeetingScheduler.formatIstDateTime(req.scheduledStartAt)} (${req.meetingDurationMins}m)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = VipViolet
                        )
                    }
                }
            }

            if (!req.attachmentData.isNullOrBlank()) {
                EncodedOrRemoteImage(
                    source = req.attachmentData,
                    contentDescription = "Request attachment",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onPreviewImage(req.attachmentData) }
                )
            }

            if (!req.adminReply.isNullOrBlank()) {
                Text(
                    text = "Reply sent: ${req.adminReply}",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusSuccess,
                    fontWeight = FontWeight.Medium
                )
            }

            if (!req.internalNotes.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = StatusWarning.copy(alpha = 0.1f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(13.dp))
                        Text(
                            text = "Private Admin Note: ${req.internalNotes}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Text(
                text = "Created: ${formatTimestamp(req.createdAt, "dd MMM yyyy, hh:mm a")}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onManage,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("boss_manage_${req.requestCode}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Manage")
                }
                OutlinedButton(
                    onClick = onOpenChat,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("boss_open_chat_${req.requestCode}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open Chat")
                }
                if (req.typeEnum == BossRequestType.VOICE_CALL && req.memberPhone.isNotBlank()) {
                    OutlinedButton(
                        onClick = { onStartPhoneCall(req.memberPhone) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("boss_dial_${req.requestCode}")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Start Phone Call")
                    }
                }
            }
        }
    }
}

@Composable
private fun CommHistoryCard(
    ev: CommHistoryEvent,
    onOpenChat: () -> Unit
) {
    SectionCard(contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.History, contentDescription = null, tint = StatusInfo, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(ev.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    MemberCodeBadge(ev.memberCode)
                    StatusPill(ev.eventType.replace("_", " "), BadgeTone.NEUTRAL)
                }
                Text(ev.summary, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = "${ev.actorRole} · ${formatTimestamp(ev.createdAt, "dd MMM, hh:mm a")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onOpenChat) { Text("Chat") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageBossRequestDialog(
    req: BossRequest,
    availableSlots: List<MeetingSlot>,
    isLoadingSlots: Boolean,
    isBusy: Boolean,
    onLoadSlots: (String) -> Unit,
    onSave: (status: String, adminReply: String?, internalNotes: String?, rescheduledStartIso: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val allowedStatuses = remember(req.typeEnum) {
        when (req.typeEnum) {
            BossRequestType.MEETING -> listOf(
                BossRequestStatus.CONFIRMED,
                BossRequestStatus.COMPLETED,
                BossRequestStatus.CANCELLED
            )
            BossRequestType.VOICE_CALL -> listOf(
                BossRequestStatus.WAITING_FOR_BOSS,
                BossRequestStatus.ACCEPTED,
                BossRequestStatus.COMPLETED,
                BossRequestStatus.REJECTED
            )
            BossRequestType.COMPLAINT -> listOf(
                BossRequestStatus.PENDING,
                BossRequestStatus.UNDER_REVIEW,
                BossRequestStatus.RESOLVED,
                BossRequestStatus.REJECTED
            )
            BossRequestType.SUGGESTION, BossRequestType.BUSINESS_PROPOSAL -> listOf(
                BossRequestStatus.PENDING,
                BossRequestStatus.UNDER_REVIEW,
                BossRequestStatus.IMPLEMENTED,
                BossRequestStatus.DECLINED
            )
            else -> listOf(
                BossRequestStatus.WAITING_FOR_BOSS,
                BossRequestStatus.UNDER_REVIEW,
                BossRequestStatus.RESOLVED,
                BossRequestStatus.COMPLETED,
                BossRequestStatus.CANCELLED
            )
        }
    }

    var selectedStatus by remember(req.id) { mutableStateOf(req.statusEnum) }
    var adminReply by remember(req.id) { mutableStateOf(req.adminReply.orEmpty()) }
    var internalNotes by remember(req.id) { mutableStateOf(req.internalNotes.orEmpty()) }
    var showReschedule by remember(req.id) { mutableStateOf(false) }
    var rescheduleDateIso by remember(req.id) { mutableStateOf(BossMeetingScheduler.istDateString(0)) }
    var selectedRescheduleSlot by remember(req.id) { mutableStateOf<MeetingSlot?>(null) }

    LaunchedEffect(showReschedule, rescheduleDateIso) {
        if (showReschedule) {
            selectedRescheduleSlot = null
            onLoadSlots(rescheduleDateIso)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage ${req.requestCode} (${req.typeEnum.shortLabel})", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${req.memberName} (${req.memberCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(req.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Text("Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allowedStatuses.forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.displayFor(req.typeEnum), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (req.typeEnum == BossRequestType.MEETING) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reschedule Meeting Slot", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Switch(checked = showReschedule, onCheckedChange = { showReschedule = it })
                    }
                    if (showReschedule) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "Today", 1 to "Tomorrow", 2 to "+2d").forEach { (offset, label) ->
                                val iso = BossMeetingScheduler.istDateString(offset)
                                FilterChip(
                                    selected = rescheduleDateIso == iso,
                                    onClick = { rescheduleDateIso = iso },
                                    label = { Text(label) }
                                )
                            }
                        }
                        if (isLoadingSlots) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else if (availableSlots.isEmpty()) {
                            Text("No free slots on this date.", style = MaterialTheme.typography.labelSmall, color = StatusError)
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                availableSlots.forEach { slot ->
                                    FilterChip(
                                        selected = selectedRescheduleSlot?.startIso == slot.startIso,
                                        onClick = { selectedRescheduleSlot = slot },
                                        label = { Text(slot.displayLabel, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = adminReply,
                    onValueChange = { adminReply = it },
                    label = { Text("Reply to User (Visible to User)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = internalNotes,
                    onValueChange = { internalNotes = it },
                    label = { Text("Private Internal Notes (Admin-Only)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        selectedStatus.value,
                        adminReply.trim(),
                        internalNotes.trim(),
                        if (showReschedule) selectedRescheduleSlot?.startIso else null
                    )
                },
                enabled = !isBusy && (!showReschedule || selectedRescheduleSlot != null),
                modifier = Modifier.testTag("boss_save_request_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun BossAvailabilitySettingsDialog(
    settings: AppSettings,
    isBusy: Boolean,
    onSave: (startHm: String, endHm: String, durationMins: Int, bufferMins: Int, callsEnabled: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var startHm by remember(settings) { mutableStateOf(settings.bossMeetingStartTime) }
    var endHm by remember(settings) { mutableStateOf(settings.bossMeetingEndTime) }
    var durationStr by remember(settings) { mutableStateOf(settings.bossMeetingDurationMins.toString()) }
    var bufferStr by remember(settings) { mutableStateOf(settings.bossMeetingBufferMins.toString()) }
    var callsEnabled by remember(settings) { mutableStateOf(settings.bossCallsEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Boss Availability Settings", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Timezone: ${settings.bossTimezone} (IST). Meetings within this window auto-confirm when free.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startHm,
                        onValueChange = { startHm = it },
                        label = { Text("Start (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHm,
                        onValueChange = { endHm = it },
                        label = { Text("End (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = durationStr,
                        onValueChange = { durationStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Duration (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bufferStr,
                        onValueChange = { bufferStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Buffer (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Voice Call Requests", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (callsEnabled) "Members can request Boss voice calls" else "Voice call requests paused",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = callsEnabled, onCheckedChange = { callsEnabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dur = (durationStr.toIntOrNull() ?: 15).coerceIn(5, 120)
                    val buf = (bufferStr.toIntOrNull() ?: 5).coerceIn(0, 60)
                    onSave(startHm, endHm, dur, buf, callsEnabled)
                },
                enabled = !isBusy && startHm.contains(":") && endHm.contains(":"),
                modifier = Modifier.testTag("save_boss_availability_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

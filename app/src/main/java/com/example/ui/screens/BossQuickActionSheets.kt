package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.data.model.BossCommCategories
import com.example.data.model.BossMeetingScheduler
import com.example.data.model.BossRequest
import com.example.data.model.BossRequestStatus
import com.example.data.model.BossRequestType
import com.example.data.model.MeetingSlot
import com.example.data.repository.ImageCompressionHelper
import com.example.ui.components.BadgeTone
import com.example.ui.components.ColorfulCircleIconBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.components.gradientFromAccent
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.VipMagenta
import com.example.ui.theme.VipViolet
import kotlinx.coroutines.launch

@Composable
fun BossQuickActionStrip(
    pendingRequestsCount: Int,
    onSelectAction: (BossRequestType) -> Unit,
    onOpenMyRequests: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickBossChip("Talk to Boss", Icons.Filled.SupportAgent, BluePrimary, "boss_chip_direct_chat") {
            onSelectAction(BossRequestType.DIRECT_CHAT)
        }
        QuickBossChip("Book Meeting", Icons.Filled.CalendarMonth, VipViolet, "boss_chip_meeting") {
            onSelectAction(BossRequestType.MEETING)
        }
        QuickBossChip("Voice Call", Icons.Filled.Call, StatusSuccess, "boss_chip_voice_call") {
            onSelectAction(BossRequestType.VOICE_CALL)
        }
        QuickBossChip("Complaint", Icons.Filled.ReportProblem, StatusError, "boss_chip_complaint") {
            onSelectAction(BossRequestType.COMPLAINT)
        }
        QuickBossChip("Suggestion", Icons.Filled.Lightbulb, OrangeAccent, "boss_chip_suggestion") {
            onSelectAction(BossRequestType.SUGGESTION)
        }
        QuickBossChip("Personal Help", Icons.Filled.VolunteerActivism, VipMagenta, "boss_chip_personal_help") {
            onSelectAction(BossRequestType.PERSONAL_HELP)
        }
        QuickBossChip("Proposal", Icons.Filled.Handshake, StatusInfo, "boss_chip_proposal") {
            onSelectAction(BossRequestType.BUSINESS_PROPOSAL)
        }
        QuickBossChip("Important", Icons.Filled.PriorityHigh, StatusError, "boss_chip_important") {
            onSelectAction(BossRequestType.IMPORTANT_ISSUE)
        }
        QuickBossChip(
            label = if (pendingRequestsCount > 0) "My Requests ($pendingRequestsCount)" else "My Requests",
            icon = Icons.Filled.FactCheck,
            accent = MaterialTheme.colorScheme.primary,
            tag = "boss_chip_my_requests",
            onClick = onOpenMyRequests
        )
    }
}

@Composable
private fun QuickBossChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .testTag(tag)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ColorfulCircleIconBadge(
                icon = icon,
                contentDescription = null,
                gradientColors = gradientFromAccent(accent),
                containerSize = 22.dp,
                iconSize = 13.dp
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookBossMeetingDialog(
    settings: AppSettings,
    availableSlots: List<MeetingSlot>,
    isLoadingSlots: Boolean,
    isBusy: Boolean,
    onLoadSlots: (String) -> Unit,
    onConfirmBook: (reason: String, startIso: String, relatedRefId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val dateOptions = remember {
        listOf(
            0 to "Today",
            1 to "Tomorrow",
            2 to BossMeetingScheduler.istDateLabel(BossMeetingScheduler.istDateString(2))
        ).map { (offset, label) ->
            BossMeetingScheduler.istDateString(offset) to label
        }
    }
    var selectedDateIso by remember { mutableStateOf(dateOptions.first().first) }
    var selectedSlot by remember { mutableStateOf<MeetingSlot?>(null) }
    var reason by remember { mutableStateOf("") }
    var refId by remember { mutableStateOf("") }

    LaunchedEffect(selectedDateIso) {
        selectedSlot = null
        onLoadSlots(selectedDateIso)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = VipViolet)
                Text("Book Boss Meeting", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VipViolet.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, VipViolet.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = "Hours: ${settings.bossMeetingStartTime} – ${settings.bossMeetingEndTime} IST · ${settings.bossMeetingDurationMins} min · Auto-confirmed if free",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text("1. Select Date (IST)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dateOptions.forEach { (iso, label) ->
                        FilterChip(
                            selected = selectedDateIso == iso,
                            onClick = { selectedDateIso = iso },
                            label = { Text(label) }
                        )
                    }
                }

                Text("2. Select Available Slot", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                when {
                    isLoadingSlots -> {
                        Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        }
                    }
                    availableSlots.isEmpty() -> {
                        Text(
                            text = "No open slots left for ${BossMeetingScheduler.istDateLabel(selectedDateIso)}. Try selecting Tomorrow.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableSlots.forEach { slot ->
                                FilterChip(
                                    selected = selectedSlot?.startIso == slot.startIso,
                                    onClick = { selectedSlot = slot },
                                    label = { Text(slot.displayLabel, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Meeting Topic / Reason *") },
                    placeholder = { Text("e.g. Channel partnership, payout query, growth plan") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("meeting_reason_input")
                )

                OutlinedTextField(
                    value = refId,
                    onValueChange = { refId = it },
                    label = { Text("Related Task / Payout ID (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val slot = selectedSlot ?: return@Button
                    onConfirmBook(reason.trim(), slot.startIso, refId.trim().ifBlank { null })
                },
                enabled = !isBusy && selectedSlot != null && reason.trim().length >= 3,
                modifier = Modifier.testTag("confirm_book_meeting_button")
            ) {
                Text(if (isBusy) "Booking..." else "Confirm Slot")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubmitBossRequestDialog(
    type: BossRequestType,
    settings: AppSettings,
    ownerUid: String,
    isBusy: Boolean,
    onSubmit: (
        type: BossRequestType,
        category: String,
        description: String,
        relatedRefId: String?,
        attachmentData: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val categories = when (type) {
        BossRequestType.COMPLAINT -> BossCommCategories.complaintCategories
        BossRequestType.SUGGESTION -> BossCommCategories.suggestionCategories
        else -> emptyList()
    }

    var selectedCategory by remember(type) { mutableStateOf(categories.firstOrNull().orEmpty()) }
    var description by remember(type) { mutableStateOf("") }
    var refId by remember(type) { mutableStateOf("") }
    var attachmentData by remember(type) { mutableStateOf<String?>(null) }
    var attachmentName by remember(type) { mutableStateOf<String?>(null) }
    var isUploading by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploading = true
                ImageCompressionHelper.uploadOrCompressImage(
                    context = context,
                    uri = uri,
                    folder = "boss_requests",
                    ownerUid = ownerUid
                ).onSuccess {
                    attachmentData = it
                    attachmentName = ImageCompressionHelper.readDisplayName(context, uri) ?: "Screenshot attached"
                }
                isUploading = false
            }
        }
    }

    val voiceCallBlocked = type == BossRequestType.VOICE_CALL && !settings.bossCallsEnabled

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(type.displayName, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (voiceCallBlocked) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusError.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "Boss voice call requests are currently paused. Please use Talk to Boss or Book a Meeting instead.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    if (categories.isNotEmpty()) {
                        Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = {
                            Text(
                                when (type) {
                                    BossRequestType.COMPLAINT -> "Describe your issue clearly *"
                                    BossRequestType.SUGGESTION -> "Share your suggestion *"
                                    BossRequestType.BUSINESS_PROPOSAL -> "Proposal details *"
                                    BossRequestType.VOICE_CALL -> "Call topic & preferred time *"
                                    else -> "Message / Reason for Boss *"
                                }
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("boss_request_description_input")
                    )

                    if (type in listOf(BossRequestType.COMPLAINT, BossRequestType.IMPORTANT_ISSUE, BossRequestType.DIRECT_CHAT)) {
                        OutlinedTextField(
                            value = refId,
                            onValueChange = { refId = it },
                            label = { Text("Related Task / Submission / Payout ID (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (type in listOf(BossRequestType.COMPLAINT, BossRequestType.IMPORTANT_ISSUE, BossRequestType.BUSINESS_PROPOSAL)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !isUploading
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isUploading) "Attaching..." else "Attach Screenshot")
                            }
                            if (!attachmentName.isNullOrBlank()) {
                                Text(
                                    text = attachmentName!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        attachmentData = null
                                        attachmentName = null
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!voiceCallBlocked) {
                Button(
                    onClick = {
                        onSubmit(
                            type,
                            selectedCategory,
                            description.trim(),
                            refId.trim().ifBlank { null },
                            attachmentData
                        )
                    },
                    enabled = !isBusy && !isUploading && description.trim().length >= 4,
                    modifier = Modifier.testTag("submit_boss_request_button")
                ) {
                    Text(if (isBusy) "Submitting..." else "Submit Request")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun MyBossRequestsDialog(
    requests: List<BossRequest>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("My Boss Requests (${requests.size})", fontWeight = FontWeight.Bold) },
        text = {
            if (requests.isEmpty()) {
                Text(
                    text = "You haven't submitted any meetings, calls, complaints, or requests yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(requests, key = { it.id }) { req ->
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
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${req.requestCode} · ${req.typeEnum.shortLabel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(req.userVisibleStatus, tone)
                                }
                                if (req.category.isNotBlank()) {
                                    Text(
                                        text = req.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(req.description, style = MaterialTheme.typography.bodySmall)
                                if (req.scheduledStartAt != null) {
                                    Text(
                                        text = "Scheduled: ${BossMeetingScheduler.formatIstDateTime(req.scheduledStartAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = VipViolet
                                    )
                                }
                                if (!req.adminReply.isNullOrBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                    Text(
                                        text = "Boss Reply: ${req.adminReply}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = formatTimestamp(req.createdAt, "dd MMM, hh:mm a"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

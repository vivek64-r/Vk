package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.example.ui.components.YteemIconGradients
import com.example.ui.components.formatTimestamp
import com.example.ui.components.gradientFromAccent
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VipCyan
import com.example.ui.theme.VipEmerald
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipIndigo
import com.example.ui.theme.VipMagenta
import com.example.ui.theme.VipSunset
import com.example.ui.theme.VipViolet
import kotlinx.coroutines.launch

/**
 * Reusable flagship popup dialog shell for all Chat & Boss modal flows.
 * Features a colorful ambient-glow gradient header, circular icon badge, frosted close button,
 * elevated rounded surface, and crisp action footer.
 */
@Composable
fun PremiumChatPopupDialog(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    headerGradient: List<Color>,
    onDismiss: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val accent = headerGradient.firstOrNull() ?: VipViolet
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 430.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Colorful Gradient Header Banner with soft ambient orbs
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(headerGradient))
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
                                    center = Offset(size.width * 0.88f, size.height * 0.15f),
                                    radius = size.width * 0.42f
                                ),
                                radius = size.width * 0.42f,
                                center = Offset(size.width * 0.88f, size.height * 0.15f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                                    center = Offset(size.width * 0.12f, size.height * 0.95f),
                                    radius = size.width * 0.35f
                                ),
                                radius = size.width * 0.35f,
                                center = Offset(size.width * 0.12f, size.height * 0.95f)
                            )
                        }
                        .padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.22f),
                            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.48f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close popup",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Body content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )

                // Footer action bar
                if (footer != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        footer()
                    }
                }
            }
        }
    }
}

@Composable
fun PopupGradientActionButton(
    text: String,
    gradient: List<Color>,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBrush = if (enabled) {
        Brush.horizontalGradient(gradient)
    } else {
        Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.surfaceVariant
            )
        )
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.height(48.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(activeBrush, RoundedCornerShape(14.dp))
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun popupFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)
)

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
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickBossChip("Talk to Boss", Icons.Filled.SupportAgent, BluePrimary, "boss_chip_direct_chat") {
            onSelectAction(BossRequestType.DIRECT_CHAT)
        }
        QuickBossChip("Book Meeting", Icons.Filled.CalendarMonth, VipViolet, "boss_chip_meeting") {
            onSelectAction(BossRequestType.MEETING)
        }
        QuickBossChip("Voice Call", Icons.Filled.Call, VipEmerald, "boss_chip_voice_call") {
            onSelectAction(BossRequestType.VOICE_CALL)
        }
        QuickBossChip("Complaint", Icons.Filled.ReportProblem, StatusError, "boss_chip_complaint") {
            onSelectAction(BossRequestType.COMPLAINT)
        }
        QuickBossChip("Suggestion", Icons.Filled.Lightbulb, VipGold, "boss_chip_suggestion") {
            onSelectAction(BossRequestType.SUGGESTION)
        }
        QuickBossChip("Personal Help", Icons.Filled.VolunteerActivism, VipMagenta, "boss_chip_personal_help") {
            onSelectAction(BossRequestType.PERSONAL_HELP)
        }
        QuickBossChip("Proposal", Icons.Filled.Handshake, VipCyan, "boss_chip_proposal") {
            onSelectAction(BossRequestType.BUSINESS_PROPOSAL)
        }
        QuickBossChip("Important", Icons.Filled.PriorityHigh, OrangeAccent, "boss_chip_important") {
            onSelectAction(BossRequestType.IMPORTANT_ISSUE)
        }
        QuickBossChip(
            label = if (pendingRequestsCount > 0) "Requests ($pendingRequestsCount)" else "My Requests",
            icon = Icons.Filled.FactCheck,
            accent = VipIndigo,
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
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .testTag(tag)
            .clip(RoundedCornerShape(99.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(start = 5.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            ColorfulCircleIconBadge(
                icon = icon,
                contentDescription = null,
                gradientColors = gradientFromAccent(accent),
                containerSize = 24.dp,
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

    val meetingGradient = listOf(VipIndigo, VipViolet, VipMagenta)

    PremiumChatPopupDialog(
        title = "Book Boss Meeting",
        subtitle = "${settings.bossMeetingStartTime} – ${settings.bossMeetingEndTime} IST · ${settings.bossMeetingDurationMins} min",
        icon = Icons.Filled.CalendarMonth,
        headerGradient = meetingGradient,
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel", fontWeight = FontWeight.SemiBold)
                }
                PopupGradientActionButton(
                    text = if (isBusy) "Booking..." else "Confirm Slot",
                    gradient = meetingGradient,
                    enabled = !isBusy && selectedSlot != null && reason.trim().length >= 3,
                    onClick = {
                        val slot = selectedSlot ?: return@PopupGradientActionButton
                        onConfirmBook(reason.trim(), slot.startIso, refId.trim().ifBlank { null })
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_book_meeting_button")
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Select Date",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dateOptions.forEach { (iso, label) ->
                    val selected = selectedDateIso == iso
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) VipViolet else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) VipViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedDateIso = iso }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Text(
                text = "Available Slots",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            when {
                isLoadingSlots -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp,
                            color = VipViolet
                        )
                    }
                }
                availableSlots.isEmpty() -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No slots left for ${BossMeetingScheduler.istDateLabel(selectedDateIso)}. Try Tomorrow.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                else -> {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableSlots.forEach { slot ->
                            val selected = selectedSlot?.startIso == slot.startIso
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) VipViolet.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) VipViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedSlot = slot }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = if (selected) VipViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = slot.displayLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) VipViolet else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Meeting Topic *") },
                placeholder = { Text("Channel growth, payout, partnership...") },
                shape = RoundedCornerShape(16.dp),
                colors = popupFieldColors(VipViolet),
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("meeting_reason_input")
            )

            OutlinedTextField(
                value = refId,
                onValueChange = { refId = it },
                label = { Text("Task / Payout ID (Optional)") },
                shape = RoundedCornerShape(16.dp),
                colors = popupFieldColors(VipViolet),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun bossRequestVisuals(type: BossRequestType): Pair<ImageVector, List<Color>> = when (type) {
    BossRequestType.DIRECT_CHAT -> Icons.Filled.SupportAgent to listOf(BluePrimary, VipIndigo, VipCyan)
    BossRequestType.MEETING -> Icons.Filled.CalendarMonth to listOf(VipIndigo, VipViolet, VipMagenta)
    BossRequestType.VOICE_CALL -> Icons.Filled.Call to listOf(VipEmerald, VipCyan)
    BossRequestType.COMPLAINT -> Icons.Filled.ReportProblem to listOf(StatusError, OrangeAccent)
    BossRequestType.SUGGESTION -> Icons.Filled.Lightbulb to listOf(VipGold, VipSunset)
    BossRequestType.PERSONAL_HELP -> Icons.Filled.VolunteerActivism to listOf(VipMagenta, VipViolet)
    BossRequestType.BUSINESS_PROPOSAL -> Icons.Filled.Handshake to listOf(StatusInfo, VipCyan)
    BossRequestType.IMPORTANT_ISSUE -> Icons.Filled.PriorityHigh to listOf(StatusError, VipMagenta)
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
    val (headerIcon, headerGradient) = bossRequestVisuals(type)
    val accent = headerGradient.first()

    PremiumChatPopupDialog(
        title = type.displayName,
        subtitle = "Direct to Boss Desk",
        icon = headerIcon,
        headerGradient = headerGradient,
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Close", fontWeight = FontWeight.SemiBold)
                }
                if (!voiceCallBlocked) {
                    PopupGradientActionButton(
                        text = if (isBusy) "Submitting..." else "Submit Request",
                        gradient = headerGradient,
                        enabled = !isBusy && !isUploading && description.trim().length >= 4,
                        onClick = {
                            onSubmit(
                                type,
                                selectedCategory,
                                description.trim(),
                                refId.trim().ifBlank { null },
                                attachmentData
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("submit_boss_request_button")
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 410.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (voiceCallBlocked) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusError.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Voice call requests are paused right now. Use Talk to Boss or Book Meeting instead.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusError,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                if (categories.isNotEmpty()) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val selected = selectedCategory == cat
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable { selectedCategory = cat }
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = {
                        Text(
                            when (type) {
                                BossRequestType.COMPLAINT -> "Describe your issue *"
                                BossRequestType.SUGGESTION -> "Your suggestion *"
                                BossRequestType.BUSINESS_PROPOSAL -> "Proposal details *"
                                BossRequestType.VOICE_CALL -> "Call topic & preferred time *"
                                else -> "Message for Boss *"
                            }
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = popupFieldColors(accent),
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("boss_request_description_input")
                )

                if (type in listOf(BossRequestType.COMPLAINT, BossRequestType.IMPORTANT_ISSUE, BossRequestType.DIRECT_CHAT)) {
                    OutlinedTextField(
                        value = refId,
                        onValueChange = { refId = it },
                        label = { Text("Task / Payout ID (Optional)") },
                        shape = RoundedCornerShape(16.dp),
                        colors = popupFieldColors(accent),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (type in listOf(BossRequestType.COMPLAINT, BossRequestType.IMPORTANT_ISSUE, BossRequestType.BUSINESS_PROPOSAL)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = accent.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !isUploading,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    if (isUploading) "Attaching..." else "Screenshot",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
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
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
                                }
                            } else {
                                Text(
                                    text = "Optional proof",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MyBossRequestsDialog(
    requests: List<BossRequest>,
    onDismiss: () -> Unit
) {
    val requestsGradient = listOf(VipIndigo, VipViolet, VipGold)

    PremiumChatPopupDialog(
        title = "My Boss Requests",
        subtitle = "${requests.size} Total",
        icon = Icons.Filled.FactCheck,
        headerGradient = requestsGradient,
        onDismiss = onDismiss,
        footer = {
            PopupGradientActionButton(
                text = "Done",
                gradient = YteemIconGradients.TasksVioletGold,
                enabled = true,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        if (requests.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 26.dp, horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ColorfulCircleIconBadge(
                        icon = Icons.Filled.FactCheck,
                        contentDescription = null,
                        gradientColors = YteemIconGradients.TasksVioletGold,
                        containerSize = 48.dp,
                        iconSize = 24.dp
                    )
                    Text(
                        text = "No requests yet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Meetings, calls and Boss requests appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(requests, key = { it.id }) { req ->
                    val (reqIcon, reqGrad) = bossRequestVisuals(req.typeEnum)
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
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        border = BorderStroke(1.dp, reqGrad.first().copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(13.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    ColorfulCircleIconBadge(
                                        icon = reqIcon,
                                        contentDescription = null,
                                        gradientColors = reqGrad,
                                        containerSize = 28.dp,
                                        iconSize = 15.dp
                                    )
                                    Column {
                                        Text(
                                            text = req.typeEnum.shortLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = req.requestCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                StatusPill(req.userVisibleStatus, tone)
                            }
                            if (req.category.isNotBlank()) {
                                Text(
                                    text = req.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = reqGrad.first()
                                )
                            }
                            Text(req.description, style = MaterialTheme.typography.bodySmall)
                            if (req.scheduledStartAt != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = VipViolet.copy(alpha = 0.12f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Schedule,
                                            contentDescription = null,
                                            tint = VipViolet,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = BossMeetingScheduler.formatIstDateTime(req.scheduledStartAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = VipViolet
                                        )
                                    }
                                }
                            }
                            if (!req.adminReply.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Boss: ${req.adminReply}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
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
    }
}

package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.model.CreatorContactStatus
import com.example.data.model.CreatorRecord
import com.example.data.model.PersonalNote
import com.example.data.model.TargetStatus
import com.example.data.model.TaskComment
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.example.data.model.WorkTarget
import com.example.data.model.WorkTask
import com.example.data.repository.ImageCompressionHelper
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.EncodedOrRemoteImage
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDeadlineCountdown
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.WorkViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailAndSubmissionSheet(
    task: WorkTask,
    profile: UserProfile,
    remarks: List<TaskComment>,
    workViewModel: WorkViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var submissionText by remember(task.id) { mutableStateOf(task.submissionText.orEmpty()) }
    var proofs by remember(task.id) { mutableStateOf(task.submissionProofs) }
    var remarkInput by remember { mutableStateOf("") }
    var previewImage by remember { mutableStateOf<String?>(null) }

    val proofPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val list = mutableListOf<String>()
                for (uri in uris.take(5 - proofs.size)) {
                    ImageCompressionHelper.uploadOrCompressImage(
                        context = context,
                        uri = uri,
                        folder = "tasks",
                        ownerUid = profile.uid
                    ).onSuccess { list.add(it) }
                }
                proofs = (proofs + list).take(5)
            }
        }
    }

    val (countdown, isOverdue) = formatDeadlineCountdown(task.deadlineAt)
    val isLocked = task.statusEnum == TaskStatus.APPROVED || task.statusEnum == TaskStatus.CANCELLED
    val isAssignee = task.assignedToUid == profile.uid

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MemberCodeBadge(task.taskCode)
                StatusPill(task.priority, BadgeTone.WARNING)
                StatusPill(task.status.replace('_', ' '), BadgeTone.INFO)
                if (task.rewardAmount > 0L) {
                    Text("₹${task.rewardAmount}", fontFamily = JetBrainsMonoFamily, color = StatusSuccess, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(task.title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Assigned by ${task.assignedByName} · Due ${formatTimestamp(task.deadlineAt)} ($countdown)",
                style = MaterialTheme.typography.bodySmall,
                color = if (isOverdue && !isLocked) StatusError else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            if (task.instructions.isNotBlank()) {
                SectionCard {
                    Text("Instructions", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(task.instructions, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(10.dp))
            }

            if (!task.attachmentData.isNullOrBlank()) {
                EncodedOrRemoteImage(
                    source = task.attachmentData,
                    contentDescription = "Task reference attachment",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { previewImage = task.attachmentData }
                )
                Spacer(Modifier.height(10.dp))
            }

            if (!task.rejectionReason.isNullOrBlank() || !task.adminRemarks.isNullOrBlank()) {
                Surface(
                    color = if (task.statusEnum == TaskStatus.REJECTED) MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text("Review & Remarks", style = MaterialTheme.typography.titleSmall)
                        if (!task.rejectionReason.isNullOrBlank()) {
                            Text("Reason: ${task.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (!task.adminRemarks.isNullOrBlank()) {
                            Text("Remarks: ${task.adminRemarks}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (isAssignee && !isLocked) {
                Text("Workflow Actions", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (task.statusEnum == TaskStatus.PENDING) {
                        Button(onClick = { workViewModel.updateTaskStatus(task.id, TaskStatus.ACCEPTED) }) {
                            Text("Accept Task")
                        }
                    }
                    if (task.statusEnum in listOf(TaskStatus.PENDING, TaskStatus.ACCEPTED, TaskStatus.PAUSED, TaskStatus.REJECTED)) {
                        Button(onClick = { workViewModel.updateTaskStatus(task.id, TaskStatus.IN_PROGRESS) }) {
                            Text("Start Task")
                        }
                    }
                    if (task.statusEnum == TaskStatus.IN_PROGRESS) {
                        OutlinedButton(onClick = { workViewModel.updateTaskStatus(task.id, TaskStatus.PAUSED) }) {
                            Text("Pause")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                Text("Work Submission & Proofs", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = submissionText,
                    onValueChange = { submissionText = it },
                    label = { Text("Describe completed work / links / notes") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("task_submission_input")
                )
                Spacer(Modifier.height(8.dp))
                if (proofs.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(proofs.indices.toList()) { idx ->
                            Box {
                                EncodedOrRemoteImage(
                                    source = proofs[idx],
                                    contentDescription = "Proof ${idx + 1}",
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { previewImage = proofs[idx] }
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(22.dp)
                                        .clickable { proofs = proofs.filterIndexed { i, _ -> i != idx } }
                                ) {
                                    Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.padding(4.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = { proofPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = proofs.size < 5
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Proofs (${proofs.size}/5)")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            workViewModel.saveOrSubmitTask(task.id, submissionText, proofs, asDraft = true) {}
                        }) {
                            Text("Save Draft")
                        }
                        Button(
                            onClick = {
                                workViewModel.saveOrSubmitTask(task.id, submissionText, proofs, asDraft = false) { onDismiss() }
                            },
                            enabled = submissionText.isNotBlank() || proofs.isNotEmpty(),
                            modifier = Modifier.testTag("submit_work_button")
                        ) {
                            Text(if (task.statusEnum == TaskStatus.REJECTED || task.statusEnum == TaskStatus.SUBMITTED) "Re-submit" else "Submit Work")
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            Text("Task Remarks (${remarks.size})", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            remarks.forEach { r ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(r.authorName, style = MaterialTheme.typography.labelLarge)
                            Text(formatRelativeTime(r.createdAt), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(r.text, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = remarkInput,
                    onValueChange = { remarkInput = it },
                    placeholder = { Text("Add remark or question...") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                IconButton(
                    onClick = {
                        workViewModel.addTaskComment(task, profile, remarkInput)
                        remarkInput = ""
                    },
                    enabled = remarkInput.isNotBlank()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send remark", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    previewImage?.let { img ->
        FullScreenImageDialog(img) { previewImage = null }
    }
}

@Composable
fun CreatorsRegisterPane(
    profile: UserProfile,
    creators: List<CreatorRecord>,
    workViewModel: WorkViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCreator by remember { mutableStateOf<CreatorRecord?>(null) }
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var previewImage by remember { mutableStateOf<String?>(null) }

    val filtered = remember(creators, search, statusFilter) {
        val q = search.trim().lowercase()
        creators.filter { c ->
            val matchQ = q.isBlank() || c.creatorName.lowercase().contains(q) ||
                c.channelName.lowercase().contains(q) || c.creatorCode.lowercase().contains(q)
            val matchStatus = statusFilter == "ALL" || c.contactStatus == statusFilter
            matchQ && matchStatus
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Creator Register", style = MaterialTheme.typography.titleLarge)
                Text("YouTube outreach pipeline & duplicate check", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = { showAddDialog = true }, modifier = Modifier.testTag("add_creator_button")) {
                Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Creator")
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search creator, channel, or CR ID...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(selected = statusFilter == "ALL", onClick = { statusFilter = "ALL" }, label = { Text("All (${creators.size})") })
            CreatorContactStatus.entries.forEach { st ->
                FilterChip(
                    selected = statusFilter == st.name,
                    onClick = { statusFilter = st.name },
                    label = { Text(st.name.replace('_', ' ')) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateView("No creators registered yet", "Tap Add Creator to log a YouTube channel and outreach status.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { creator ->
                    val tone = when (creator.statusEnum) {
                        CreatorContactStatus.DEAL_COMPLETED, CreatorContactStatus.INTERESTED -> BadgeTone.SUCCESS
                        CreatorContactStatus.NOT_INTERESTED, CreatorContactStatus.CANCELLED -> BadgeTone.ERROR
                        CreatorContactStatus.DEAL_IN_PROGRESS, CreatorContactStatus.FOLLOW_UP -> BadgeTone.WARNING
                        else -> BadgeTone.INFO
                    }
                    SectionCard(modifier = Modifier.clickable { editingCreator = creator }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MemberCodeBadge(creator.creatorCode)
                                StatusPill(creator.contactStatus.replace('_', ' '), tone)
                            }
                            if (creator.verifiedByAdmin) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = StatusSuccess, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Verified", style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${creator.creatorName} · ${creator.channelName}", style = MaterialTheme.typography.titleMedium)
                        Text("${creator.category} · ${creator.channelLink}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        if (creator.notes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(creator.notes, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        }
                        if (!creator.proofImage.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            EncodedOrRemoteImage(
                                source = creator.proofImage,
                                contentDescription = "Creator proof screenshot",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(95.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { previewImage = creator.proofImage }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var channelName by remember { mutableStateOf("") }
        var channelLink by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Tech / Gaming") }
        var notes by remember { mutableStateOf("") }
        var proof by remember { mutableStateOf<String?>(null) }

        val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    ImageCompressionHelper.uploadOrCompressImage(
                        context = context,
                        uri = uri,
                        folder = "creators",
                        ownerUid = profile.uid
                    ).onSuccess { proof = it }
                }
            }
        }

        val duplicateDetected = creators.any {
            (channelLink.isNotBlank() && it.channelLink.equals(channelLink.trim(), ignoreCase = true)) ||
                (channelName.isNotBlank() && it.channelName.equals(channelName.trim(), ignoreCase = true))
        }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add YouTube Creator") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Creator Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = channelName, onValueChange = { channelName = it }, label = { Text("Channel Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = channelLink, onValueChange = { channelLink = it }, label = { Text("Channel Link *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (duplicateDetected) {
                        Text("Warning: This YouTube channel already exists in the register!", style = MaterialTheme.typography.labelSmall, color = StatusError)
                    }
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes / Deal Info") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { imgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (proof == null) "Attach DM Proof Screenshot" else "Screenshot Attached")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        workViewModel.addCreator(creators, profile, name, channelName, channelLink, category, notes, proof) {
                            showAddDialog = false
                        }
                    },
                    enabled = name.isNotBlank() && channelName.isNotBlank() && channelLink.trim().length >= 4 && !duplicateDetected
                ) { Text("Save Creator") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }

    val targetEdit = editingCreator
    if (targetEdit != null) {
        var selectedStatus by remember(targetEdit.id) { mutableStateOf(targetEdit.statusEnum) }
        var notes by remember(targetEdit.id) { mutableStateOf(targetEdit.notes) }
        var proof by remember(targetEdit.id) { mutableStateOf(targetEdit.proofImage) }
        var dropdownOpen by remember { mutableStateOf(false) }

        val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    ImageCompressionHelper.uploadOrCompressImage(
                        context = context,
                        uri = uri,
                        folder = "creators",
                        ownerUid = profile.uid
                    ).onSuccess { proof = it }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { editingCreator = null },
            title = { Text("Update ${targetEdit.creatorCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${targetEdit.creatorName} (${targetEdit.channelName})", style = MaterialTheme.typography.titleSmall)
                    Box {
                        OutlinedButton(onClick = { dropdownOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Status: ${selectedStatus.name.replace('_', ' ')}")
                        }
                        DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                            CreatorContactStatus.entries.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.name.replace('_', ' ')) },
                                    onClick = { selectedStatus = st; dropdownOpen = false }
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Creator Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { imgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (proof == null) "Upload Proof Screenshot" else "Update Proof Screenshot")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    workViewModel.updateCreatorProgress(targetEdit.id, selectedStatus, notes, proof) {
                        editingCreator = null
                    }
                }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { editingCreator = null }) { Text("Cancel") } }
        )
    }

    previewImage?.let { img ->
        FullScreenImageDialog(img) { previewImage = null }
    }
}

@Composable
fun TargetsPane(targets: List<WorkTarget>) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (targets.isEmpty()) {
            item {
                EmptyStateView("No targets assigned", "Daily, Weekly, Monthly, and Team targets assigned to you appear here.")
            }
        } else {
            items(targets, key = { it.id }) { target ->
                val pct = target.percentage
                val remaining = (target.targetValue - target.achievedValue).coerceAtLeast(0L)
                val tone = when (target.statusEnum) {
                    TargetStatus.COMPLETED -> BadgeTone.SUCCESS
                    TargetStatus.MISSED -> BadgeTone.ERROR
                    TargetStatus.EXTENDED -> BadgeTone.WARNING
                    TargetStatus.ACTIVE -> BadgeTone.INFO
                }
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(target.periodType, BadgeTone.INFO)
                            StatusPill(target.scopeType, BadgeTone.NEUTRAL)
                        }
                        StatusPill(target.status, tone)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(target.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${target.achievedValue} / ${target.targetValue}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("$pct%", style = MaterialTheme.typography.titleLarge, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(99.dp)),
                        color = if (pct >= 100) StatusSuccess else MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Assigned: ${target.targetValue}", style = MaterialTheme.typography.labelSmall)
                        Text("Achieved: ${target.achievedValue}", style = MaterialTheme.typography.labelSmall)
                        Text("Remaining: $remaining", style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Due: ${formatTimestamp(target.deadlineAt, "dd MMM yyyy")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (target.bonusAmount > 0L) {
                            Text("Target Bonus: ₹${target.bonusAmount}", style = MaterialTheme.typography.labelSmall, color = StatusSuccess, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryAndAnalyticsPane(
    profile: UserProfile,
    tasks: List<WorkTask>,
    targets: List<WorkTarget>,
    creators: List<CreatorRecord>,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rangeFilter by remember { mutableStateOf("ALL") }
    var searchCode by remember { mutableStateOf("") }

    val now = System.currentTimeMillis()
    val filteredTasks = remember(tasks, rangeFilter, searchCode) {
        val q = searchCode.trim().lowercase()
        val cutoff = when (rangeFilter) {
            "TODAY" -> now - TimeUnit.DAYS.toMillis(1)
            "7D" -> now - TimeUnit.DAYS.toMillis(7)
            "30D" -> now - TimeUnit.DAYS.toMillis(30)
            else -> 0L
        }
        tasks.filter { t ->
            val time = t.updatedAt?.toDate()?.time ?: t.createdAt?.toDate()?.time ?: now
            val matchRange = time >= cutoff
            val matchCode = q.isBlank() || t.taskCode.lowercase().contains(q) || t.title.lowercase().contains(q)
            matchRange && matchCode
        }
    }

    val total = filteredTasks.size.coerceAtLeast(1)
    val approved = filteredTasks.count { it.statusEnum == TaskStatus.APPROVED }
    val rejected = filteredTasks.count { it.statusEnum == TaskStatus.REJECTED }
    val pending = filteredTasks.count { it.statusEnum in listOf(TaskStatus.PENDING, TaskStatus.ACCEPTED, TaskStatus.IN_PROGRESS, TaskStatus.SUBMITTED) }
    val targetAvg = if (targets.isEmpty()) 0 else targets.map { it.percentage }.average().toInt()
    val rejectionRate = (rejected * 100) / total

    // Build 7-day activity counts for Canvas chart
    val dayCounts = remember(tasks) {
        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val dayStart = (cal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.timeInMillis
            val dayEnd = dayStart + TimeUnit.DAYS.toMillis(1)
            val count = tasks.count {
                val t = it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
                t in dayStart until dayEnd && it.statusEnum == TaskStatus.APPROVED
            }
            fmt.format(cal.time) to count
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Performance & Work History", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val lines = listOf(
                                "Member: ${profile.fullName} (${profile.memberCode})",
                                "Total Tasks: ${tasks.size} | Approved: $approved | Rejected: $rejected | Pending: $pending",
                                "Target Achievement Avg: $targetAvg% | Rejection Rate: $rejectionRate%",
                                "Total Creators Registered: ${creators.size}",
                                "----------------------------------------"
                            ) + filteredTasks.map {
                                "${it.taskCode} | ${it.status} | ${it.priority} | ₹${it.rewardAmount} | ${it.title}"
                            }
                            ImageCompressionHelper.generateWorkPdfReport(
                                context = context,
                                fileName = "yteem_work_${profile.memberCode}.pdf",
                                title = "yteem - Work Report (${profile.memberCode})",
                                lines = lines
                            ).onSuccess { file ->
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                try {
                                    context.startActivity(Intent.createChooser(intent, "Export PDF Report"))
                                } catch (_: Exception) {
                                    onShowToast("No app available to open or share PDF")
                                }
                            }.onFailure {
                                onShowToast("PDF export failed: ${it.localizedMessage}")
                            }
                        }
                    },
                    modifier = Modifier.testTag("export_pdf_report_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export PDF")
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL" to "All Time", "TODAY" to "Today", "7D" to "Last 7 Days", "30D" to "Last 30 Days").forEach { (k, label) ->
                    FilterChip(selected = rangeFilter == k, onClick = { rangeFilter = k }, label = { Text(label) })
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Completed", "$approved", Icons.Filled.CheckCircle, StatusSuccess, Modifier.weight(1f))
                MetricTile("Target Avg", "$targetAvg%", Icons.Filled.Add, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricTile("Rejection Rate", "$rejectionRate%", Icons.Filled.Close, StatusError, Modifier.weight(1f))
            }
        }

        item {
            SectionCard {
                Text("7-Day Approved Work Trend", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                val primaryColor = MaterialTheme.colorScheme.primary
                val accentColor = MaterialTheme.colorScheme.secondary
                val maxVal = (dayCounts.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

                Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
                    val barCount = dayCounts.size
                    val spacing = size.width / barCount
                    val barWidth = spacing * 0.48f
                    dayCounts.forEachIndexed { index, (_, value) ->
                        val ratio = value.toFloat() / maxVal.toFloat()
                        val barH = (size.height - 16f) * ratio.coerceAtLeast(0.08f)
                        val x = index * spacing + (spacing - barWidth) / 2f
                        val y = size.height - barH
                        drawRoundRect(
                            color = if (index == barCount - 1) accentColor else primaryColor,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    dayCounts.forEach { (day, cnt) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$cnt", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily)
                            Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchCode,
                onValueChange = { searchCode = it },
                label = { Text("Search History by Task ID (WT...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filteredTasks, key = { it.id }) { task ->
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        MemberCodeBadge(task.taskCode)
                        Text(task.title, style = MaterialTheme.typography.titleSmall)
                    }
                    StatusPill(task.status.replace('_', ' '), if (task.statusEnum == TaskStatus.APPROVED) BadgeTone.SUCCESS else BadgeTone.INFO)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Updated ${formatTimestamp(task.updatedAt ?: task.createdAt)} · ${task.adminRemarks ?: "No remarks"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun CalendarAndToolsPane(
    tasks: List<WorkTask>,
    targets: List<WorkTarget>,
    notes: List<PersonalNote>,
    workViewModel: WorkViewModel,
    onSelectTask: (WorkTask) -> Unit
) {
    val cal = remember { Calendar.getInstance() }
    val currentMonthName = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    var selectedDay by remember { mutableIntStateOf(cal.get(Calendar.DAY_OF_MONTH)) }
    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }

    val tasksByDay = remember(tasks) {
        val currentYear = cal.get(Calendar.YEAR)
        val currentMonth = cal.get(Calendar.MONTH)
        tasks.groupBy { task ->
            val d = task.deadlineAt?.toDate() ?: return@groupBy -1
            val c = Calendar.getInstance().apply { time = d }
            if (c.get(Calendar.YEAR) == currentYear && c.get(Calendar.MONTH) == currentMonth) {
                c.get(Calendar.DAY_OF_MONTH)
            } else {
                -1
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Text("Work & Deadline Calendar · $currentMonthName", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                val weeks = (1..daysInMonth).chunked(7)
                weeks.forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        week.forEach { day ->
                            val hasDeadline = tasksByDay[day]?.isNotEmpty() == true
                            val isSelected = day == selectedDay
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            hasDeadline -> MaterialTheme.colorScheme.secondaryContainer
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable { selectedDay = day },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$day",
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.size(38.dp)) }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                val dayTasks = tasksByDay[selectedDay].orEmpty()
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (dayTasks.isEmpty()) "Day $selectedDay: No task deadlines scheduled"
                    else "Day $selectedDay: ${dayTasks.size} task deadline(s)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                dayTasks.forEach { t ->
                    Text(
                        "• ${t.taskCode}: ${t.title} (${t.status})",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp).clickable { onSelectTask(t) }
                    )
                }
            }
        }

        item {
            SectionCard {
                Text("My Work Tools · Personal Notes & Checklist", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = noteTitle,
                    onValueChange = { noteTitle = it },
                    label = { Text("Checklist item or note title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = noteContent,
                    onValueChange = { noteContent = it },
                    label = { Text("Details (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        workViewModel.savePersonalNote(noteTitle, noteContent, false) {
                            noteTitle = ""
                            noteContent = ""
                        }
                    },
                    enabled = noteTitle.isNotBlank()
                ) { Text("Save Checklist / Note") }
            }
        }

        items(notes, key = { it.id }) { note ->
            SectionCard(contentPadding = PaddingValues(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(
                        checked = note.checklistDone,
                        onCheckedChange = { checked ->
                            workViewModel.savePersonalNote(note.title, note.content, checked, note.id)
                        }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(note.title, style = MaterialTheme.typography.titleSmall)
                        if (note.content.isNotBlank()) {
                            Text(note.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = { workViewModel.deletePersonalNote(note.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

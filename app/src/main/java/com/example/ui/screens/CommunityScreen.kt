package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AttachmentType
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.MemberRole
import com.example.data.model.UserProfile
import com.example.data.repository.ImageCompressionHelper
import com.example.ui.components.EmptyStateView
import com.example.ui.components.EncodedOrRemoteImage
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.VipGold
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch

@Composable
fun CommunityScreen(
    profile: UserProfile,
    isAdminSession: Boolean = false,
    allMembers: List<UserProfile>,
    communityViewModel: CommunityViewModel,
    isExpandedWidth: Boolean,
    initialTargetMemberUid: String? = null,
    onConsumeInitialTarget: () -> Unit = {}
) {
    val isAdmin = isAdminSession && profile.isAdminUser
    val myConvState by communityViewModel.myConversation.collectAsStateWithLifecycle()
    val allConvsState by communityViewModel.allConversations.collectAsStateWithLifecycle()
    val messagesState by communityViewModel.activeMessages.collectAsStateWithLifecycle()
    val selectedUid by communityViewModel.selectedMemberUid.collectAsStateWithLifecycle()

    var adminOpenedThread by remember { mutableStateOf(false) }
    var showBroadcastDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialTargetMemberUid, isAdmin) {
        if (isAdmin && !initialTargetMemberUid.isNullOrBlank()) {
            communityViewModel.selectConversation(initialTargetMemberUid)
            adminOpenedThread = true
            onConsumeInitialTarget()
        }
    }

    if (isAdmin && adminOpenedThread && !isExpandedWidth) {
        BackHandler { adminOpenedThread = false }
    }

    val allConvs = (allConvsState as? UiState.Success)?.data ?: emptyList()
    val myConv = (myConvState as? UiState.Success)?.data

    if (!isAdmin) {
        // Strict 1:1 Private Member <-> Admin Channel
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                PrivateChatThreadPane(
                    viewerProfile = profile,
                    isAdminViewer = false,
                    targetMemberUid = profile.uid,
                    targetMemberCode = profile.memberCode,
                    targetMemberName = profile.fullName,
                    targetMemberPhoto = profile.photoUrl,
                    conversation = myConv,
                    messagesState = messagesState,
                    showBack = false,
                    onBack = {},
                    communityViewModel = communityViewModel
                )
            }
        }
    } else {
        // Admin Inbox + 1:1 Thread (Side-by-side on Tablets, Master-Detail on Mobile)
        val activeMember = allMembers.firstOrNull { it.uid == selectedUid }
        val activeConv = allConvs.firstOrNull { it.memberUid == selectedUid }
        val targetName = activeConv?.memberName ?: activeMember?.fullName ?: "Select Member"
        val targetCode = activeConv?.memberCode ?: activeMember?.memberCode ?: "YT0000"
        val targetPhoto = activeConv?.memberPhotoUrl ?: activeMember?.photoUrl

        if (isExpandedWidth) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                    AdminConversationListPane(
                        conversations = allConvs,
                        allMembers = allMembers,
                        selectedUid = selectedUid,
                        onSelectMember = { uid ->
                            communityViewModel.selectConversation(uid)
                            adminOpenedThread = true
                        },
                        onOpenBroadcast = { showBroadcastDialog = true }
                    )
                }
                VerticalRule()
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (selectedUid.isBlank()) {
                        EmptyStateView("Select a Member", "Choose any member conversation to message privately.")
                    } else {
                        PrivateChatThreadPane(
                            viewerProfile = profile,
                            isAdminViewer = true,
                            targetMemberUid = selectedUid,
                            targetMemberCode = targetCode,
                            targetMemberName = targetName,
                            targetMemberPhoto = targetPhoto,
                            conversation = activeConv,
                            messagesState = messagesState,
                            showBack = false,
                            onBack = {},
                            communityViewModel = communityViewModel
                        )
                    }
                }
            }
        } else {
            if (!adminOpenedThread) {
                AdminConversationListPane(
                    conversations = allConvs,
                    allMembers = allMembers,
                    selectedUid = selectedUid,
                    onSelectMember = { uid ->
                        communityViewModel.selectConversation(uid)
                        adminOpenedThread = true
                    },
                    onOpenBroadcast = { showBroadcastDialog = true }
                )
            } else {
                PrivateChatThreadPane(
                    viewerProfile = profile,
                    isAdminViewer = true,
                    targetMemberUid = selectedUid,
                    targetMemberCode = targetCode,
                    targetMemberName = targetName,
                    targetMemberPhoto = targetPhoto,
                    conversation = activeConv,
                    messagesState = messagesState,
                    showBack = true,
                    onBack = { adminOpenedThread = false },
                    communityViewModel = communityViewModel
                )
            }
        }
    }

    if (showBroadcastDialog) {
        var broadcastText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBroadcastDialog = false },
            title = { Text("Broadcast Private Message") },
            text = {
                Column {
                    Text("Send a direct message to all registered members.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = broadcastText,
                        onValueChange = { broadcastText = it },
                        label = { Text("Message to team") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        communityViewModel.broadcastMessage(profile, allMembers, broadcastText) {
                            showBroadcastDialog = false
                        }
                    },
                    enabled = broadcastText.isNotBlank()
                ) { Text("Send Broadcast") }
            },
            dismissButton = {
                TextButton(onClick = { showBroadcastDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VerticalRule() {
    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
}

@Composable
private fun AdminConversationListPane(
    conversations: List<Conversation>,
    allMembers: List<UserProfile>,
    selectedUid: String,
    onSelectMember: (String) -> Unit,
    onOpenBroadcast: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var unreadOnly by remember { mutableStateOf(false) }

    val convByUid = remember(conversations) { conversations.associateBy { it.memberUid } }
    val mergedRows = remember(allMembers, conversations, search, unreadOnly) {
        val q = search.trim().lowercase()
        val items = (allMembers.map { m ->
            val c = convByUid[m.uid]
            Triple(m.uid, m.memberCode, m.fullName) to c
        } + conversations.filter { c -> allMembers.none { it.uid == c.memberUid } }.map { c ->
            Triple(c.memberUid, c.memberCode, c.memberName) to c
        })
        items.filter { (info, conv) ->
            val matchesQ = q.isBlank() || info.second.lowercase().contains(q) || info.third.lowercase().contains(q)
            val matchesUnread = !unreadOnly || ((conv?.unreadByAdmin ?: 0L) > 0L)
            matchesQ && matchesUnread
        }.sortedByDescending { (_, conv) ->
            (if (conv?.pinned == true) 1_000_000_000_000L else 0L) + (conv?.updatedAt?.seconds ?: 0L)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Member Inboxes", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onOpenBroadcast, modifier = Modifier.testTag("broadcast_message_button")) {
                Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Broadcast")
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search by Member ID (YT...) or Name") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_inbox_search")
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !unreadOnly, onClick = { unreadOnly = false }, label = { Text("All (${mergedRows.size})") })
            FilterChip(
                selected = unreadOnly,
                onClick = { unreadOnly = true },
                label = { Text("Unread (${conversations.count { it.unreadByAdmin > 0 }})") }
            )
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mergedRows.isEmpty()) {
                item {
                    EmptyStateView("No conversations found", "Members appear here once they join yteem.")
                }
            } else {
                items(mergedRows, key = { it.first.first }) { (info, conv) ->
                    val (uid, code, name) = info
                    val selected = uid == selectedUid
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMember(uid) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            MemberAvatar(name, conv?.memberPhotoUrl, size = 42.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    MemberCodeBadge(code)
                                }
                                Text(
                                    text = conv?.lastMessage?.ifBlank { "Tap to start private message" } ?: "Tap to start private message",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if ((conv?.unreadByAdmin ?: 0L) > 0L) {
                                Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                                    Text("${conv?.unreadByAdmin}", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivateChatThreadPane(
    viewerProfile: UserProfile,
    isAdminViewer: Boolean,
    targetMemberUid: String,
    targetMemberCode: String,
    targetMemberName: String,
    targetMemberPhoto: String?,
    conversation: Conversation?,
    messagesState: UiState<List<DirectMessage>>,
    showBack: Boolean,
    onBack: () -> Unit,
    communityViewModel: CommunityViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var messageText by remember { mutableStateOf("") }
    var attachType by remember { mutableStateOf(AttachmentType.NONE) }
    var attachName by remember { mutableStateOf<String?>(null) }
    var attachData by remember { mutableStateOf<String?>(null) }
    var replyTarget by remember { mutableStateOf<DirectMessage?>(null) }
    var previewImage by remember { mutableStateOf<String?>(null) }
    var showAttachMenu by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageCompressionHelper.uploadOrCompressImage(
                    context = context,
                    uri = uri,
                    folder = "chat",
                    ownerUid = targetMemberUid
                ).onSuccess {
                    attachData = it
                    attachName = ImageCompressionHelper.readDisplayName(context, uri)
                }
            }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            attachType = AttachmentType.DOCUMENT
            attachName = ImageCompressionHelper.readDisplayName(context, uri)
            attachData = "doc://${attachName ?: "file"}"
        }
    }

    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(messages.size, targetMemberUid) {
        if (messages.isNotEmpty()) {
            communityViewModel.markSeen(targetMemberUid, isAdminViewer, messages, conversation)
            listState.scrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (!isAdminViewer) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, VipGold.copy(alpha = 0.7f)),
                                shadowElevation = 2.dp,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.yteem_brand_logo),
                                    contentDescription = "YTEEM logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(3.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "YTEEM help/advise",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        if (showBack) {
                            IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Inbox")
                            }
                        }
                        MemberAvatar(
                            name = targetMemberName,
                            photoUrl = targetMemberPhoto,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = targetMemberName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                MemberCodeBadge(targetMemberCode)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Direct Chat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        val pinnedMsgs = messages.filter { it.pinned }
        if (pinnedMsgs.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Pinned: ${pinnedMsgs.last().text.ifBlank { pinnedMsgs.last().attachmentName ?: "Attachment" }}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> EmptyStateView("Unable to load messages", messagesState.message)
                is UiState.Success -> {
                    val displayed = messages
                    if (displayed.isEmpty()) {
                        if (!isAdminViewer) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(26.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.8.dp, VipGold.copy(alpha = 0.75f)),
                                        shadowElevation = 6.dp,
                                        modifier = Modifier.size(96.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.yteem_brand_logo),
                                            contentDescription = "YTEEM logo",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().padding(10.dp)
                                        )
                                    }
                                    Text(
                                        text = "YTEEM help/advise",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        } else {
                            EmptyStateView(
                                "No messages yet",
                                "Message $targetMemberName here."
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(displayed, key = { it.id }) { msg ->
                                val isMine = (isAdminViewer && msg.senderRole == MemberRole.ADMIN.name) ||
                                    (!isAdminViewer && msg.senderRole == MemberRole.MEMBER.name)
                                MessageBubble(
                                    msg = msg,
                                    isMine = isMine,
                                    canPin = isAdminViewer,
                                    canDelete = isAdminViewer || msg.senderUid == viewerProfile.uid,
                                    onReply = { replyTarget = msg },
                                    onPinToggle = { communityViewModel.togglePinMessage(targetMemberUid, msg.id, !msg.pinned) },
                                    onDelete = { communityViewModel.deleteMessage(targetMemberUid, msg.id) },
                                    onImageClick = { previewImage = it }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Composer area
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(10.dp)) {
            if (replyTarget != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Replying to ${replyTarget?.senderName}: ${replyTarget?.text?.take(50).orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            if (attachType != AttachmentType.NONE) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${attachType.name}: ${attachName ?: "Attached"}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                attachType = AttachmentType.NONE
                                attachName = null
                                attachData = null
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box {
                    IconButton(
                        onClick = { showAttachMenu = true },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_attach_button")
                    ) {
                        Icon(Icons.Filled.AttachFile, contentDescription = "Attach photo, screenshot, or document")
                    }
                    DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Photo") },
                            leadingIcon = { Icon(Icons.Filled.Photo, null) },
                            onClick = {
                                showAttachMenu = false
                                attachType = AttachmentType.PHOTO
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Screenshot") },
                            leadingIcon = { Icon(Icons.Filled.Screenshot, null) },
                            onClick = {
                                showAttachMenu = false
                                attachType = AttachmentType.SCREENSHOT
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Document") },
                            leadingIcon = { Icon(Icons.Filled.Description, null) },
                            onClick = {
                                showAttachMenu = false
                                documentPicker.launch(arrayOf("*/*"))
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    placeholder = { Text("Write a private message...") },
                    maxLines = 4,
                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        communityViewModel.sendMessage(
                            targetMemberUid = targetMemberUid,
                            targetMemberCode = targetMemberCode,
                            targetMemberName = targetMemberName,
                            targetMemberPhoto = targetMemberPhoto,
                            sender = viewerProfile,
                            senderIsAdmin = isAdminViewer,
                            text = messageText,
                            attachmentType = attachType,
                            attachmentName = attachName,
                            attachmentData = attachData,
                            replyTo = replyTarget,
                            existingConversation = conversation
                        ) {
                            messageText = ""
                            attachType = AttachmentType.NONE
                            attachName = null
                            attachData = null
                            replyTarget = null
                        }
                    },
                    enabled = messageText.isNotBlank() || attachType != AttachmentType.NONE,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    previewImage?.let { img ->
        FullScreenImageDialog(imageSource = img, onDismiss = { previewImage = null })
    }
}

@Composable
private fun MessageBubble(
    msg: DirectMessage,
    isMine: Boolean,
    canPin: Boolean,
    canDelete: Boolean,
    onReply: () -> Unit,
    onPinToggle: () -> Unit,
    onDelete: () -> Unit,
    onImageClick: (String) -> Unit
) {
    val bubbleColor = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val textColor = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMine) 16.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 16.dp
            ),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(11.dp)) {
                if (!msg.replyToSnippet.isNullOrBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = if (isMine) 0.18f else 0.08f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    ) {
                        Text(
                            text = msg.replyToSnippet,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor.copy(alpha = 0.9f),
                            modifier = Modifier.padding(6.dp),
                            maxLines = 2
                        )
                    }
                }

                if (msg.attachmentType == AttachmentType.PHOTO.name || msg.attachmentType == AttachmentType.SCREENSHOT.name) {
                    if (!msg.attachmentData.isNullOrBlank()) {
                        EncodedOrRemoteImage(
                            source = msg.attachmentData,
                            contentDescription = "Chat attachment",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onImageClick(msg.attachmentData) }
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                } else if (msg.attachmentType == AttachmentType.DOCUMENT.name) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    ) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = textColor, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(msg.attachmentName ?: "Document", style = MaterialTheme.typography.bodySmall, color = textColor)
                        }
                    }
                }

                if (msg.text.isNotBlank()) {
                    Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = textColor)
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (msg.pinned) {
                        Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = textColor.copy(alpha = 0.8f), modifier = Modifier.size(12.dp))
                    }
                    Text(
                        text = formatTimestamp(msg.createdAt, "hh:mm a"),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.78f)
                    )
                    if (isMine) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = if (msg.seen) "Seen" else "Sent",
                            tint = if (msg.seen) MaterialTheme.colorScheme.secondary else textColor.copy(alpha = 0.65f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onReply) {
                Icon(Icons.AutoMirrored.Filled.Reply, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(2.dp))
                Text("Reply", style = MaterialTheme.typography.labelSmall)
            }
            if (canPin) {
                TextButton(onClick = onPinToggle) {
                    Text(if (msg.pinned) "Unpin" else "Pin", style = MaterialTheme.typography.labelSmall)
                }
            }
            if (canDelete) {
                TextButton(onClick = onDelete) {
                    Text("Delete", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

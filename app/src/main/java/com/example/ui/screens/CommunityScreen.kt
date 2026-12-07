package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.YteemHelperContext
import com.example.data.model.AiMode
import com.example.data.model.AppSettings
import com.example.data.model.AttachmentType
import com.example.data.model.BossRequest
import com.example.data.model.BossRequestType
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.MemberRole
import com.example.data.model.SmartReplySuggestion
import com.example.data.model.TaskSubmission
import com.example.data.model.UserLanguageOption
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WithdrawalRequest
import com.example.data.repository.ImageCompressionHelper
import com.example.ui.components.BadgeTone
import com.example.ui.components.ColorfulCircleIconBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.EncodedOrRemoteImage
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.YteemIconGradients
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VipCyan
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipMagenta
import com.example.ui.theme.VipViolet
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
    settings: AppSettings = AppSettings(),
    wallet: Wallet? = null,
    submissions: List<TaskSubmission> = emptyList(),
    withdrawals: List<WithdrawalRequest> = emptyList(),
    allWallets: List<Wallet> = emptyList(),
    initialTargetMemberUid: String? = null,
    onConsumeInitialTarget: () -> Unit = {}
) {
    val isAdmin = isAdminSession && profile.isAdminUser
    val myConvState by communityViewModel.myConversation.collectAsStateWithLifecycle()
    val allConvsState by communityViewModel.allConversations.collectAsStateWithLifecycle()
    val messagesState by communityViewModel.activeMessages.collectAsStateWithLifecycle()
    val selectedUid by communityViewModel.selectedMemberUid.collectAsStateWithLifecycle()
    val myRequestsState by communityViewModel.myBossRequests.collectAsStateWithLifecycle()
    val allBossRequestsState by communityViewModel.allBossRequests.collectAsStateWithLifecycle()
    val isAiThinking by communityViewModel.isAiThinking.collectAsStateWithLifecycle()
    val aiErrorMessage by communityViewModel.aiErrorMessage.collectAsStateWithLifecycle()
    val availableSlots by communityViewModel.availableSlots.collectAsStateWithLifecycle()
    val isLoadingSlots by communityViewModel.isLoadingSlots.collectAsStateWithLifecycle()
    val isBossRequestBusy by communityViewModel.isBossRequestBusy.collectAsStateWithLifecycle()
    val smartReplies by communityViewModel.smartReplies.collectAsStateWithLifecycle()
    val isGeneratingSmartReplies by communityViewModel.isGeneratingSmartReplies.collectAsStateWithLifecycle()

    var adminOpenedThread by remember { mutableStateOf(false) }
    var showBroadcastDialog by remember { mutableStateOf(false) }
    var activeBossActionDialog by remember { mutableStateOf<BossRequestType?>(null) }
    var showMyRequestsDialog by remember { mutableStateOf(false) }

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
    val myBossRequests = (myRequestsState as? UiState.Success)?.data ?: emptyList()
    val allBossRequests = (allBossRequestsState as? UiState.Success)?.data ?: emptyList()
    val pendingMyReqCount = myBossRequests.count { !it.statusEnum.isTerminal }

    if (!isAdmin) {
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
                    isAiThinking = isAiThinking,
                    aiErrorMessage = aiErrorMessage,
                    pendingRequestsCount = pendingMyReqCount,
                    showBack = false,
                    onBack = {},
                    onDismissAiError = { communityViewModel.dismissAiError() },
                    onOpenBossAction = { activeBossActionDialog = it },
                    onOpenMyRequests = { showMyRequestsDialog = true },
                    smartReplies = emptyList(),
                    isGeneratingSmartReplies = false,
                    smartReplyEnabled = false,
                    onGenerateSmartReplies = {},
                    onClearSmartReplies = {},
                    aiContextBuilder = { msgs ->
                        YteemHelperContext(
                            user = profile,
                            wallet = wallet,
                            submissions = submissions,
                            withdrawals = withdrawals,
                            bossRequests = myBossRequests,
                            settings = settings,
                            recentMessages = msgs,
                            todayAvailableSlots = availableSlots,
                            preferredLanguage = profile.preferredLanguage
                        )
                    },
                    communityViewModel = communityViewModel
                )
            }
        }
    } else {
        val activeMember = allMembers.firstOrNull { it.uid == selectedUid }
        val activeConv = allConvs.firstOrNull { it.memberUid == selectedUid }
        val targetName = activeConv?.memberName ?: activeMember?.fullName ?: "Select Member"
        val targetCode = activeConv?.memberCode ?: activeMember?.memberCode ?: "YT0000"
        val targetPhoto = activeConv?.memberPhotoUrl ?: activeMember?.photoUrl
        val activeMemberWallet = allWallets.firstOrNull { it.memberUid == selectedUid }
        val activeMemberSubs = submissions.filter { it.creatorUid == selectedUid }
        val activeMemberWds = withdrawals.filter { it.memberUid == selectedUid }
        val activeMemberReqs = allBossRequests.filter { it.memberUid == selectedUid }
        val requestSmartReplies: (List<DirectMessage>) -> Unit = { msgs ->
            val memberObj = activeMember ?: UserProfile(
                uid = selectedUid,
                memberCode = targetCode,
                fullName = targetName
            )
            communityViewModel.generateSmartRepliesForThread(
                member = memberObj,
                wallet = activeMemberWallet,
                submissions = activeMemberSubs,
                withdrawals = activeMemberWds,
                bossRequests = activeMemberReqs,
                recentMessages = msgs
            )
        }

        if (isExpandedWidth) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.width(340.dp).fillMaxHeight()) {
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
                        EmptyStateView("Select a Member", "Choose any member conversation to manage AI or reply directly.")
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
                            isAiThinking = false,
                            aiErrorMessage = null,
                            pendingRequestsCount = 0,
                            showBack = false,
                            onBack = {},
                            onDismissAiError = {},
                            onOpenBossAction = {},
                            onOpenMyRequests = {},
                            smartReplies = smartReplies,
                            isGeneratingSmartReplies = isGeneratingSmartReplies,
                            smartReplyEnabled = settings.smartReplyEnabled,
                            onGenerateSmartReplies = requestSmartReplies,
                            onClearSmartReplies = { communityViewModel.clearSmartReplies() },
                            aiContextBuilder = null,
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
                    isAiThinking = false,
                    aiErrorMessage = null,
                    pendingRequestsCount = 0,
                    showBack = true,
                    onBack = { adminOpenedThread = false },
                    onDismissAiError = {},
                    onOpenBossAction = {},
                    onOpenMyRequests = {},
                    smartReplies = smartReplies,
                    isGeneratingSmartReplies = isGeneratingSmartReplies,
                    smartReplyEnabled = settings.smartReplyEnabled,
                    onGenerateSmartReplies = requestSmartReplies,
                    onClearSmartReplies = { communityViewModel.clearSmartReplies() },
                    aiContextBuilder = null,
                    communityViewModel = communityViewModel
                )
            }
        }
    }

    activeBossActionDialog?.let { actionType ->
        if (actionType == BossRequestType.MEETING) {
            BookBossMeetingDialog(
                settings = settings,
                availableSlots = availableSlots,
                isLoadingSlots = isLoadingSlots,
                isBusy = isBossRequestBusy,
                onLoadSlots = { dateIso -> communityViewModel.loadAvailableSlots(dateIso) },
                onConfirmBook = { reason, startIso, refId ->
                    communityViewModel.bookMeeting(reason, startIso, refId) {
                        activeBossActionDialog = null
                    }
                },
                onDismiss = { activeBossActionDialog = null }
            )
        } else {
            SubmitBossRequestDialog(
                type = actionType,
                settings = settings,
                ownerUid = profile.uid,
                isBusy = isBossRequestBusy,
                onSubmit = { type, category, description, refId, attachment ->
                    communityViewModel.submitBossRequest(
                        type = type,
                        category = category,
                        description = description,
                        relatedRefId = refId,
                        attachmentData = attachment
                    ) {
                        activeBossActionDialog = null
                    }
                },
                onDismiss = { activeBossActionDialog = null }
            )
        }
    }

    if (showMyRequestsDialog) {
        MyBossRequestsDialog(
            requests = myBossRequests,
            onDismiss = { showMyRequestsDialog = false }
        )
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
    var filterMode by remember { mutableStateOf("ALL") }

    val convByUid = remember(conversations) { conversations.associateBy { it.memberUid } }
    val mergedRows = remember(allMembers, conversations, search, filterMode) {
        val q = search.trim().lowercase()
        val items = (allMembers.map { m ->
            val c = convByUid[m.uid]
            Triple(m.uid, m.memberCode, m.fullName) to c
        } + conversations.filter { c -> allMembers.none { it.uid == c.memberUid } }.map { c ->
            Triple(c.memberUid, c.memberCode, c.memberName) to c
        })
        items.filter { (info, conv) ->
            val matchesQ = q.isBlank() || info.second.lowercase().contains(q) || info.third.lowercase().contains(q)
            val matchesFilter = when (filterMode) {
                "UNREAD" -> (conv?.unreadByAdmin ?: 0L) > 0L
                "HUMAN" -> conv?.requiresHumanSupport == true
                "AI_OFF" -> conv != null && !conv.aiEnabled
                else -> true
            }
            matchesQ && matchesFilter
        }.sortedByDescending { (_, conv) ->
            val handoffBoost = if (conv?.requiresHumanSupport == true) 2_000_000_000_000L else 0L
            val pinnedBoost = if (conv?.pinned == true) 1_000_000_000_000L else 0L
            handoffBoost + pinnedBoost + (conv?.updatedAt?.seconds ?: 0L)
        }
    }

    val humanNeededCount = conversations.count { it.requiresHumanSupport }
    val aiOffCount = conversations.count { !it.aiEnabled }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Member Inboxes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            TextButton(onClick = onOpenBroadcast, modifier = Modifier.testTag("broadcast_message_button")) {
                Icon(Icons.Filled.Campaign, contentDescription = null, tint = VipMagenta, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Broadcast", color = VipMagenta, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search by Member ID (YT...) or Name") },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = VipCyan) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_inbox_search")
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = filterMode == "ALL",
                onClick = { filterMode = "ALL" },
                label = { Text("All (${mergedRows.size})") }
            )
            FilterChip(
                selected = filterMode == "UNREAD",
                onClick = { filterMode = "UNREAD" },
                label = { Text("Unread (${conversations.count { it.unreadByAdmin > 0 }})") }
            )
            FilterChip(
                selected = filterMode == "HUMAN",
                onClick = { filterMode = "HUMAN" },
                label = { Text("Human Needed ($humanNeededCount)") }
            )
            FilterChip(
                selected = filterMode == "AI_OFF",
                onClick = { filterMode = "AI_OFF" },
                label = { Text("AI Off ($aiOffCount)") }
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
                    val aiEnabled = conv?.aiEnabled ?: true
                    val needsHuman = conv?.requiresHumanSupport == true

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMember(uid) }
                            .testTag("admin_chat_row_$code"),
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.surface,
                        border = if (needsHuman) BorderStroke(1.dp, StatusWarning.copy(alpha = 0.6f)) else null,
                        tonalElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MemberAvatar(name, conv?.memberPhotoUrl, size = 42.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        MemberCodeBadge(code)
                                    }
                                    Text(
                                        text = conv?.lastMessage?.ifBlank { "Tap to start private message" }
                                            ?: "Tap to start private message",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (conv?.updatedAt != null) {
                                        Text(
                                            text = formatRelativeTime(conv.updatedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if ((conv?.unreadByAdmin ?: 0L) > 0L) {
                                        Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                                            Text("${conv?.unreadByAdmin}", color = Color.White)
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    label = if (aiEnabled) "AI Enabled" else "AI Disabled",
                                    tone = if (aiEnabled) BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                                )
                                if (needsHuman) {
                                    StatusPill(
                                        label = "Human Support Required",
                                        tone = BadgeTone.WARNING
                                    )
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
    isAiThinking: Boolean,
    aiErrorMessage: String?,
    pendingRequestsCount: Int,
    showBack: Boolean,
    onBack: () -> Unit,
    onDismissAiError: () -> Unit,
    onOpenBossAction: (BossRequestType) -> Unit,
    onOpenMyRequests: () -> Unit,
    smartReplies: List<SmartReplySuggestion> = emptyList(),
    isGeneratingSmartReplies: Boolean = false,
    smartReplyEnabled: Boolean = true,
    onGenerateSmartReplies: (List<DirectMessage>) -> Unit = {},
    onClearSmartReplies: () -> Unit = {},
    aiContextBuilder: ((List<DirectMessage>) -> YteemHelperContext)?,
    communityViewModel: CommunityViewModel
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var messageText by remember { mutableStateOf("") }
    var attachType by remember { mutableStateOf(AttachmentType.NONE) }
    var attachName by remember { mutableStateOf<String?>(null) }
    var attachData by remember { mutableStateOf<String?>(null) }
    var replyTarget by remember { mutableStateOf<DirectMessage?>(null) }
    var previewImage by remember { mutableStateOf<String?>(null) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showLanguageMenu by remember { mutableStateOf(false) }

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
    val isAiActiveForThread = conversation?.isAiActive ?: true

    LaunchedEffect(messages.size, targetMemberUid, isAiThinking) {
        if (messages.isNotEmpty()) {
            communityViewModel.markSeen(targetMemberUid, isAdminViewer, messages, conversation)
            listState.scrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (!isAdminViewer) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill(
                                label = if (isAiActiveForThread) "Yteem Helper Active" else "Boss Support Active",
                                tone = if (isAiActiveForThread) BadgeTone.INFO else BadgeTone.SUCCESS
                            )
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .clickable { showLanguageMenu = true }
                                        .testTag("member_language_selector")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Language,
                                            contentDescription = "Select language",
                                            modifier = Modifier.size(14.dp),
                                            tint = VipCyan
                                        )
                                        Text(
                                            text = viewerProfile.preferredLanguageEnum.nativeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showLanguageMenu,
                                    onDismissRequest = { showLanguageMenu = false }
                                ) {
                                    UserLanguageOption.entries.forEach { lang ->
                                        DropdownMenuItem(
                                            text = { Text("${lang.nativeLabel} (${lang.label})") },
                                            onClick = {
                                                showLanguageMenu = false
                                                communityViewModel.setMyPreferredLanguage(lang.code)
                                            }
                                        )
                                    }
                                }
                            }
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
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                MemberCodeBadge(targetMemberCode)
                            }
                            Text(
                                text = when {
                                    isAiActiveForThread -> "AI Automatic Mode"
                                    conversation != null && AiMode.fromRaw(conversation.aiMode) == AiMode.HUMAN -> "Manual Takeover · AI Paused"
                                    else -> "AI Disabled · Human Only"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAiActiveForThread) StatusSuccess else StatusWarning
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "AI",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isAiActiveForThread) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Switch(
                                checked = isAiActiveForThread,
                                onCheckedChange = { enabled ->
                                    communityViewModel.adminToggleUserAi(
                                        memberUid = targetMemberUid,
                                        enabled = enabled,
                                        manualTakeover = !enabled
                                    )
                                },
                                modifier = Modifier.testTag("admin_chat_ai_toggle")
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isAiActiveForThread) StatusSuccess.copy(alpha = 0.09f) else StatusWarning.copy(alpha = 0.11f),
                        border = BorderStroke(
                            1.dp,
                            if (isAiActiveForThread) StatusSuccess.copy(alpha = 0.3f) else StatusWarning.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isAiActiveForThread) Icons.Filled.AutoAwesome else Icons.Filled.SupportAgent,
                                    contentDescription = null,
                                    tint = if (isAiActiveForThread) StatusSuccess else StatusWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isAiActiveForThread) {
                                        "Yteem Helper replies automatically. Replying manually will take over."
                                    } else {
                                        "Manual Takeover active — AI will not reply until turned back ON."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TextButton(
                                onClick = {
                                    communityViewModel.adminToggleUserAi(
                                        memberUid = targetMemberUid,
                                        enabled = !isAiActiveForThread,
                                        manualTakeover = isAiActiveForThread
                                    )
                                },
                                modifier = Modifier.testTag("admin_takeover_action_button")
                            ) {
                                Text(
                                    text = if (isAiActiveForThread) "Take Over" else "Return to AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Admin-Only AI Insights Strip (Feature 2 + Feature 3 — NEVER shown to regular users)
                    val moodEnum = conversation?.moodSignalEnum
                    val catEnum = conversation?.categoryEnum
                    val aiSummary = conversation?.aiShortSummary
                    if (moodEnum != null || (catEnum != null && catEnum.value != "NORMAL") || !aiSummary.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (catEnum != null && catEnum.value != "NORMAL") {
                                        StatusPill(
                                            label = catEnum.displayName,
                                            tone = if (conversation.priorityLevel in setOf("HIGH", "URGENT")) BadgeTone.ERROR else BadgeTone.WARNING
                                        )
                                    }
                                    if (moodEnum != null) {
                                        StatusPill(
                                            label = "Signal: ${moodEnum.adminLabel}",
                                            tone = when (moodEnum.value) {
                                                "frustrated", "repeated_unresolved" -> BadgeTone.ERROR
                                                "confused", "requesting_human" -> BadgeTone.WARNING
                                                "satisfied" -> BadgeTone.SUCCESS
                                                else -> BadgeTone.INFO
                                            }
                                        )
                                    }
                                    if (conversation?.requiresHumanSupport == true) {
                                        StatusPill(label = "Needs Boss", tone = BadgeTone.ERROR)
                                    }
                                }
                                if (!aiSummary.isNullOrBlank()) {
                                    Text(
                                        text = "AI Insight: $aiSummary",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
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

        // Messages List
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> EmptyStateView("Unable to load messages", messagesState.message)
                is UiState.Success -> {
                    if (messages.isEmpty() && !isAiThinking) {
                        if (!isAdminViewer) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(26.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.8.dp, VipGold.copy(alpha = 0.75f)),
                                        shadowElevation = 6.dp,
                                        modifier = Modifier.size(88.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.yteem_brand_logo),
                                            contentDescription = "YTEEM logo",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().padding(10.dp)
                                        )
                                    }
                                    Text(
                                        text = "Yteem Helper",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Kamaai ke tareeke, tasks, withdrawal ya Boss se meeting book karne ke liye seedha message likho!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            EmptyStateView(
                                "No messages yet",
                                "Message $targetMemberName here. Sending a reply switches this chat to Manual Takeover."
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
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
                            if (isAiThinking && !isAdminViewer) {
                                item(key = "ai_typing_indicator") {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = VipViolet.copy(alpha = 0.1f),
                                        border = BorderStroke(1.dp, VipViolet.copy(alpha = 0.25f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                color = VipViolet
                                            )
                                            Text(
                                                text = "Yteem Helper likh raha hai...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = VipViolet,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Transparent AI error banner (never hides real failures)
        if (!isAdminViewer && !aiErrorMessage.isNullOrBlank()) {
            Surface(
                color = StatusError.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = aiErrorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissAiError, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = StatusError, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }

        // Boss Quick Action Strip for Members
        if (!isAdminViewer) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            BossQuickActionStrip(
                pendingRequestsCount = pendingRequestsCount,
                onSelectAction = onOpenBossAction,
                onOpenMyRequests = onOpenMyRequests
            )
        } else if (smartReplyEnabled) {
            // Feature 7: Admin Smart Reply Suggestions (NEVER auto-sent!)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = VipViolet, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Smart Reply Drafts (Review before sending)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isGeneratingSmartReplies) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            TextButton(
                                onClick = { onGenerateSmartReplies(messages) },
                                modifier = Modifier.testTag("admin_smart_reply_generate_btn")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (smartReplies.isEmpty()) "Suggest" else "Regenerate", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (smartReplies.isNotEmpty()) {
                            IconButton(onClick = onClearSmartReplies, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss suggestions", modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
                if (smartReplies.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        smartReplies.forEachIndexed { idx, suggestion ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, VipViolet.copy(alpha = 0.3f)),
                                modifier = Modifier.width(240.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(label = suggestion.style, tone = BadgeTone.INFO)
                                        IconButton(
                                            onClick = { clipboard.setText(AnnotatedString(suggestion.text)) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy draft", modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    Text(
                                        text = suggestion.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TextButton(
                                        onClick = {
                                            messageText = suggestion.text
                                            onClearSmartReplies()
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("smart_reply_insert_$idx")
                                    ) {
                                        Text("Insert to Edit & Send", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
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
                        ColorfulCircleIconBadge(
                            icon = Icons.Filled.AttachFile,
                            contentDescription = "Attach photo, screenshot, or document",
                            gradientColors = YteemIconGradients.VioletPink,
                            containerSize = 36.dp,
                            iconSize = 19.dp
                        )
                    }
                    DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Photo") },
                            leadingIcon = { Icon(Icons.Filled.Photo, null, tint = VipMagenta) },
                            onClick = {
                                showAttachMenu = false
                                attachType = AttachmentType.PHOTO
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Screenshot") },
                            leadingIcon = { Icon(Icons.Filled.Screenshot, null, tint = VipCyan) },
                            onClick = {
                                showAttachMenu = false
                                attachType = AttachmentType.SCREENSHOT
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Document") },
                            leadingIcon = { Icon(Icons.Filled.Description, null, tint = VipGold) },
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
                    placeholder = {
                        Text(if (isAdminViewer) "Reply directly as Boss..." else "Ask Yteem Helper or message Boss...")
                    },
                    maxLines = 4,
                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                )
                Spacer(Modifier.width(6.dp))
                val canSend = messageText.isNotBlank() || attachType != AttachmentType.NONE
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
                            existingConversation = conversation,
                            aiContextBuilder = aiContextBuilder?.let { builder -> { builder(messages) } }
                        ) {
                            messageText = ""
                            attachType = AttachmentType.NONE
                            attachName = null
                            attachData = null
                            replyTarget = null
                        }
                    },
                    enabled = canSend,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_send_button")
                ) {
                    ColorfulCircleIconBadge(
                        icon = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        gradientColors = if (canSend) {
                            YteemIconGradients.ChatCyanBlue
                        } else {
                            listOf(
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            )
                        },
                        containerSize = 38.dp,
                        iconSize = 19.dp
                    )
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
    val isAiMsg = msg.senderRole.equals("AI", ignoreCase = true)
    val isBossMsg = msg.senderRole.equals(MemberRole.ADMIN.name, ignoreCase = true)

    val bubbleColor = when {
        isMine -> MaterialTheme.colorScheme.primary
        isAiMsg -> VipViolet.copy(alpha = 0.12f)
        isBossMsg -> BluePrimary.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val borderStroke = when {
        isMine -> null
        isAiMsg -> BorderStroke(1.dp, VipViolet.copy(alpha = 0.35f))
        isBossMsg -> BorderStroke(1.dp, BluePrimary.copy(alpha = 0.35f))
        else -> null
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = bubbleColor,
            border = borderStroke,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMine) 16.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 16.dp
            ),
            modifier = Modifier.widthIn(max = 316.dp)
        ) {
            Column(modifier = Modifier.padding(11.dp)) {
                if (!isMine && (isAiMsg || isBossMsg)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (isAiMsg) Icons.Filled.AutoAwesome else Icons.Filled.SupportAgent,
                            contentDescription = null,
                            tint = if (isAiMsg) VipViolet else BluePrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isAiMsg) "Yteem Helper" else "Boss",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isAiMsg) VipViolet else BluePrimary
                        )
                    }
                }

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

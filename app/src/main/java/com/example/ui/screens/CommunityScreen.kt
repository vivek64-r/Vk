package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.TalkToBossFlowHelper
import com.example.ai.YteemHelperContext
import com.example.data.model.AiMode
import com.example.data.model.AppSettings
import com.example.data.model.AttachmentType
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
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VipCyan
import com.example.ui.theme.VipEmerald
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldBright
import com.example.ui.theme.VipIndigo
import com.example.ui.theme.VipMagenta
import com.example.ui.theme.VipSunset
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
                        EmptyStateView("Select a Member", "Tap any conversation to chat.")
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
        val broadcastGradient = listOf(VipMagenta, OrangeAccent, VipSunset)
        PremiumChatPopupDialog(
            title = "Team Broadcast",
            subtitle = "Send to ${allMembers.size} members",
            icon = Icons.Filled.Campaign,
            headerGradient = broadcastGradient,
            onDismiss = { showBroadcastDialog = false },
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { showBroadcastDialog = false },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    PopupGradientActionButton(
                        text = "Send Broadcast",
                        gradient = broadcastGradient,
                        enabled = broadcastText.isNotBlank(),
                        onClick = {
                            communityViewModel.broadcastMessage(profile, allMembers, broadcastText) {
                                showBroadcastDialog = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = broadcastText,
                onValueChange = { broadcastText = it },
                label = { Text("Message") },
                placeholder = { Text("Write a direct message for all members...") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VipMagenta,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                ),
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun VerticalRule() {
    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)))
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
            Text("Member Inboxes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(Brush.horizontalGradient(listOf(VipMagenta, OrangeAccent)))
                    .clickable { onOpenBroadcast() }
                    .testTag("broadcast_message_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Filled.Campaign, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("Broadcast", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search name or YT code...") },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = VipViolet) },
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = VipViolet,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_inbox_search")
        )
        Spacer(Modifier.height(8.dp))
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
                label = { Text("Human ($humanNeededCount)") }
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
                    EmptyStateView("No conversations", "Members appear here once they join.")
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
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectMember(uid) }
                            .testTag("admin_chat_row_$code"),
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) VipViolet.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (needsHuman || selected) 1.2.dp else 1.dp,
                            color = when {
                                needsHuman -> StatusWarning.copy(alpha = 0.65f)
                                selected -> VipViolet.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            }
                        ),
                        shadowElevation = if (selected) 3.dp else 1.dp
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MemberAvatar(name, conv?.memberPhotoUrl, size = 44.dp)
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
                                        text = conv?.lastMessage?.ifBlank { "Tap to start chat" } ?: "Tap to start chat",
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
                                        Badge(containerColor = VipMagenta) {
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
                                    label = if (aiEnabled) "AI ON" else "Manual",
                                    tone = if (aiEnabled) BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                                )
                                if (needsHuman) {
                                    StatusPill(label = "Needs Boss", tone = BadgeTone.WARNING)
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
    var showAttachDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var selectedActionMessage by remember { mutableStateOf<DirectMessage?>(null) }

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

    fun dispatchTextMessage(rawText: String) {
        val clean = rawText.trim()
        if (clean.isBlank() && attachType == AttachmentType.NONE) return
        communityViewModel.sendMessage(
            targetMemberUid = targetMemberUid,
            targetMemberCode = targetMemberCode,
            targetMemberName = targetMemberName,
            targetMemberPhoto = targetMemberPhoto,
            sender = viewerProfile,
            senderIsAdmin = isAdminViewer,
            text = clean,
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
    }

    fun dispatchCleanPrompt(rawText: String) {
        val clean = rawText.trim()
        if (clean.isBlank()) return
        communityViewModel.sendMessage(
            targetMemberUid = targetMemberUid,
            targetMemberCode = targetMemberCode,
            targetMemberName = targetMemberName,
            targetMemberPhoto = targetMemberPhoto,
            sender = viewerProfile,
            senderIsAdmin = isAdminViewer,
            text = clean,
            attachmentType = AttachmentType.NONE,
            attachmentName = null,
            attachmentData = null,
            replyTo = null,
            existingConversation = conversation,
            aiContextBuilder = aiContextBuilder?.let { builder -> { builder(messages) } }
        ) {}
    }

    LaunchedEffect(messages.size, targetMemberUid, isAiThinking) {
        if (messages.isNotEmpty()) {
            communityViewModel.markSeen(targetMemberUid, isAdminViewer, messages, conversation)
            listState.scrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(VipViolet.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.9f, size.height * 0.25f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.9f, size.height * 0.25f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(VipCyan.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.72f),
                        radius = size.width * 0.6f
                    ),
                    radius = size.width * 0.6f,
                    center = Offset(size.width * 0.12f, size.height * 0.72f)
                )
            }
    ) {
        // Flagship Vibrant Chat Header
        Surface(
            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
            color = Color.Transparent,
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(VipIndigo, VipViolet, VipMagenta)
                        )
                    )
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                                center = Offset(size.width * 0.86f, size.height * 0.15f),
                                radius = size.width * 0.35f
                            ),
                            radius = size.width * 0.35f,
                            center = Offset(size.width * 0.86f, size.height * 0.15f)
                        )
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (!isAdminViewer) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AiSupportGirlAvatar(
                            size = 46.dp,
                            showOnlineDot = true
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Yteem Helper",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isAiActiveForThread) VipGoldBright else VipEmerald)
                                )
                                Text(
                                    text = if (isAiActiveForThread) "AI Active · Instant Reply" else "Boss Support Live",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color.White.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { showLanguageDialog = true }
                                .testTag("member_language_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Language,
                                    contentDescription = "Select language",
                                    modifier = Modifier.size(15.dp),
                                    tint = Color.White
                                )
                                Text(
                                    text = viewerProfile.preferredLanguageEnum.nativeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        if (showBack) {
                            IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Inbox", tint = Color.White)
                            }
                        }
                        MemberAvatar(
                            name = targetMemberName,
                            photoUrl = targetMemberPhoto,
                            size = 40.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = targetMemberName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                MemberCodeBadge(targetMemberCode)
                            }
                            Text(
                                text = when {
                                    isAiActiveForThread -> "AI Active"
                                    conversation != null && AiMode.fromRaw(conversation.aiMode) == AiMode.HUMAN -> "Manual Mode"
                                    else -> "AI Off"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "AI",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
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
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = VipEmerald,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.testTag("admin_chat_ai_toggle")
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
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
                                    tint = VipGoldBright,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isAiActiveForThread) "AI auto-reply active" else "Manual Boss takeover",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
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
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("admin_takeover_action_button")
                            ) {
                                Text(
                                    text = if (isAiActiveForThread) "Take Over" else "Return to AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = VipGoldBright
                                )
                            }
                        }
                    }

                    // Admin-Only AI Insights Strip
                    val moodEnum = conversation?.moodSignalEnum
                    val catEnum = conversation?.categoryEnum
                    val aiSummary = conversation?.aiShortSummary
                    if (moodEnum != null || (catEnum != null && catEnum.value != "NORMAL") || !aiSummary.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.2f),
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
                                            label = moodEnum.adminLabel,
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
                                        text = aiSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.9f),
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
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VipViolet.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, VipViolet.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(15.dp), tint = VipViolet)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = pinnedMsgs.last().text.ifBlank { pinnedMsgs.last().attachmentName ?: "Pinned attachment" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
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
                    CircularProgressIndicator(color = VipViolet)
                }
                is UiState.Error -> EmptyStateView("Unable to load messages", messagesState.message)
                is UiState.Success -> {
                    if (messages.isEmpty() && !isAiThinking) {
                        if (!isAdminViewer) {
                            MemberChatEmptyWelcome(
                                onStarterClick = { starter -> dispatchCleanPrompt(starter) }
                            )
                        } else {
                            EmptyStateView(
                                "No messages yet",
                                "Send a message to $targetMemberName."
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isMine = (isAdminViewer && msg.senderRole == MemberRole.ADMIN.name) ||
                                    (!isAdminViewer && msg.senderRole == MemberRole.MEMBER.name)
                                MessageBubble(
                                    msg = msg,
                                    isMine = isMine,
                                    onBubbleClick = { selectedActionMessage = msg },
                                    onImageClick = { previewImage = it }
                                )
                            }
                            if (isAiThinking && !isAdminViewer) {
                                item(key = "ai_typing_indicator") {
                                    AiTypingWaveBubble()
                                }
                            }
                        }
                    }
                }
            }
        }

        // Transparent AI error banner
        if (!isAdminViewer && !aiErrorMessage.isNullOrBlank()) {
            Surface(
                color = StatusError.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = aiErrorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { communityViewModel.retryLastAiReply() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("chat_ai_retry_button")
                    ) {
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = VipViolet
                        )
                    }
                    IconButton(onClick = onDismissAiError, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = StatusError, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Boss Quick Action Strip (Member) or Smart Replies (Admin)
        if (!isAdminViewer) {
            BossQuickActionStrip(
                pendingRequestsCount = pendingRequestsCount,
                onSelectAction = { actionType ->
                    if (actionType == BossRequestType.DIRECT_CHAT) {
                        dispatchCleanPrompt(TalkToBossFlowHelper.TALK_TO_BOSS_TRIGGER_TEXT)
                    } else {
                        onOpenBossAction(actionType)
                    }
                },
                onOpenMyRequests = onOpenMyRequests
            )
        } else if (smartReplyEnabled) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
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
                            text = "Smart Replies",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isGeneratingSmartReplies) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VipViolet)
                        } else {
                            TextButton(
                                onClick = { onGenerateSmartReplies(messages) },
                                modifier = Modifier.testTag("admin_smart_reply_generate_btn")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (smartReplies.isEmpty()) "Suggest" else "Refresh", style = MaterialTheme.typography.labelSmall)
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
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, VipViolet.copy(alpha = 0.3f)),
                                shadowElevation = 2.dp,
                                modifier = Modifier.width(236.dp)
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
                                        Text("Use Reply", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Pill Composer Area
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (replyTarget != null) {
                Surface(
                    color = VipViolet.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, VipViolet.copy(alpha = 0.28f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, tint = VipViolet, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${replyTarget?.senderName}: ${replyTarget?.text?.take(55).orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            if (attachType != AttachmentType.NONE) {
                Surface(
                    color = VipCyan.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, VipCyan.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${attachType.name}: ${attachName ?: "Attached"}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                attachType = AttachmentType.NONE
                                attachName = null
                                attachData = null
                            },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            val canSend = messageText.isNotBlank() || attachType != AttachmentType.NONE
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (canSend) 1.3.dp else 1.dp,
                    color = if (canSend) VipViolet.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                ),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    IconButton(
                        onClick = { showAttachDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_attach_button")
                    ) {
                        ColorfulCircleIconBadge(
                            icon = Icons.Filled.AttachFile,
                            contentDescription = "Attach photo, screenshot, or document",
                            gradientColors = YteemIconGradients.VioletPink,
                            containerSize = 36.dp,
                            iconSize = 18.dp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (messageText.isEmpty()) {
                            Text(
                                text = if (isAdminViewer) "Reply as Boss..." else "Message Yteem Helper...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(VipViolet),
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_message_input")
                        )
                    }

                    IconButton(
                        onClick = { dispatchTextMessage(messageText) },
                        enabled = canSend,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_send_button")
                    ) {
                        ColorfulCircleIconBadge(
                            icon = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            gradientColors = if (canSend) {
                                listOf(VipIndigo, VipViolet, VipMagenta)
                            } else {
                                listOf(
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                )
                            },
                            containerSize = 38.dp,
                            iconSize = 19.dp
                        )
                    }
                }
            }
        }
    }

    // Premium Language Picker Popup
    if (showLanguageDialog) {
        ChatLanguagePickerDialog(
            current = viewerProfile.preferredLanguageEnum,
            onSelect = { lang ->
                showLanguageDialog = false
                communityViewModel.setMyPreferredLanguage(lang.code)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    // Premium Attachment Picker Popup
    if (showAttachDialog) {
        ChatAttachmentPickerDialog(
            onPickPhoto = {
                showAttachDialog = false
                attachType = AttachmentType.PHOTO
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onPickScreenshot = {
                showAttachDialog = false
                attachType = AttachmentType.SCREENSHOT
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onPickDocument = {
                showAttachDialog = false
                documentPicker.launch(arrayOf("*/*"))
            },
            onDismiss = { showAttachDialog = false }
        )
    }

    // Premium Message Actions Popup (on tapping any message bubble)
    selectedActionMessage?.let { msg ->
        val canDeleteMsg = isAdminViewer || msg.senderUid == viewerProfile.uid
        ChatMessageActionsDialog(
            msg = msg,
            canPin = isAdminViewer,
            canDelete = canDeleteMsg,
            onReply = {
                replyTarget = msg
                selectedActionMessage = null
            },
            onCopy = {
                if (msg.text.isNotBlank()) {
                    clipboard.setText(AnnotatedString(msg.text))
                }
                selectedActionMessage = null
            },
            onPinToggle = {
                communityViewModel.togglePinMessage(targetMemberUid, msg.id, !msg.pinned)
                selectedActionMessage = null
            },
            onDelete = {
                communityViewModel.deleteMessage(targetMemberUid, msg.id)
                selectedActionMessage = null
            },
            onDismiss = { selectedActionMessage = null }
        )
    }

    previewImage?.let { img ->
        FullScreenImageDialog(imageSource = img, onDismiss = { previewImage = null })
    }
}

@Composable
private fun MemberChatEmptyWelcome(
    onStarterClick: (String) -> Unit
) {
    val starters = listOf(
        "Kamaai ke tareeke batao" to listOf(VipIndigo, VipViolet),
        "Mera balance & tasks status" to listOf(VipEmerald, VipCyan),
        "Boss se meeting book karni hai" to listOf(VipMagenta, OrangeAccent)
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(VipViolet.copy(alpha = 0.25f), Color.Transparent)
                            )
                        )
                )
                AiSupportGirlAvatar(
                    size = 84.dp,
                    showOnlineDot = true,
                    borderWidth = 2.5.dp
                )
            }
            Text(
                text = "Yteem Helper",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Tasks, wallet ya Boss se baat — bas poochho!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().widthIn(max = 310.dp)
            ) {
                starters.forEach { (prompt, grad) ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, grad.first().copy(alpha = 0.3f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onStarterClick(prompt) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ColorfulCircleIconBadge(
                                icon = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                gradientColors = grad,
                                containerSize = 26.dp,
                                iconSize = 14.dp
                            )
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiTypingWaveBubble() {
    val transition = rememberInfiniteTransition(label = "ai_typing_wave")
    val d1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(480, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dot1"
    )
    val d2 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(480, delayMillis = 160, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dot2"
    )
    val d3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(480, delayMillis = 320, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dot3"
    )

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AiSupportGirlAvatar(
            size = 32.dp,
            showOnlineDot = false,
            borderWidth = 1.5.dp
        )
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, VipViolet.copy(alpha = 0.3f)),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(d1, d2, d3).forEach { alpha ->
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .graphicsLayer {
                                this.alpha = alpha
                                scaleX = 0.8f + alpha * 0.25f
                                scaleY = 0.8f + alpha * 0.25f
                            }
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(VipViolet, VipMagenta)))
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Typing...",
                    style = MaterialTheme.typography.labelSmall,
                    color = VipViolet,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(
    msg: DirectMessage,
    isMine: Boolean,
    onBubbleClick: () -> Unit,
    onImageClick: (String) -> Unit
) {
    val isAiMsg = msg.senderRole.equals("AI", ignoreCase = true)
    val isBossMsg = msg.senderRole.equals(MemberRole.ADMIN.name, ignoreCase = true)

    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isMine) 20.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 20.dp
    )
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMine && (isAiMsg || isBossMsg)) {
            if (isAiMsg) {
                AiSupportGirlAvatar(
                    size = 32.dp,
                    showOnlineDot = false,
                    borderWidth = 1.5.dp,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            } else {
                ColorfulCircleIconBadge(
                    icon = Icons.Filled.SupportAgent,
                    contentDescription = "Boss Support",
                    gradientColors = listOf(BluePrimary, VipCyan),
                    containerSize = 32.dp,
                    iconSize = 16.dp,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
        }

        Surface(
            color = if (isMine) Color.Transparent else MaterialTheme.colorScheme.surface,
            border = when {
                isMine -> null
                isAiMsg -> BorderStroke(1.dp, VipViolet.copy(alpha = 0.28f))
                isBossMsg -> BorderStroke(1.dp, BluePrimary.copy(alpha = 0.3f))
                else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            },
            shape = bubbleShape,
            shadowElevation = if (isMine) 3.dp else 2.dp,
            modifier = Modifier
                .widthIn(max = 304.dp)
                .clip(bubbleShape)
                .then(
                    if (isMine) {
                        Modifier.background(Brush.linearGradient(listOf(VipIndigo, VipViolet, VipMagenta)))
                    } else {
                        Modifier
                    }
                )
                .clickable { onBubbleClick() }
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                if (!isMine && (isAiMsg || isBossMsg)) {
                    Text(
                        text = if (isAiMsg) "Yteem Helper" else "Boss",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isAiMsg) VipViolet else BluePrimary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                if (!msg.replyToSnippet.isNullOrBlank()) {
                    Surface(
                        color = if (isMine) Color.White.copy(alpha = 0.16f) else VipViolet.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    ) {
                        Text(
                            text = msg.replyToSnippet,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor.copy(alpha = 0.9f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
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
                                .height(165.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onImageClick(msg.attachmentData) }
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                } else if (msg.attachmentType == AttachmentType.DOCUMENT.name) {
                    Surface(
                        color = if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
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
                    Text(
                        text = msg.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    if (msg.pinned) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = "Pinned",
                            tint = textColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = formatTimestamp(msg.createdAt, "hh:mm a"),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.76f)
                    )
                    if (isMine) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = if (msg.seen) "Seen" else "Sent",
                            tint = if (msg.seen) VipGoldBright else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatLanguagePickerDialog(
    current: UserLanguageOption,
    onSelect: (UserLanguageOption) -> Unit,
    onDismiss: () -> Unit
) {
    PremiumChatPopupDialog(
        title = "Chat Language",
        subtitle = "Choose reply language",
        icon = Icons.Filled.Language,
        headerGradient = listOf(VipCyan, VipIndigo),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            UserLanguageOption.entries.forEach { lang ->
                val selected = lang == current
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) VipIndigo.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) VipIndigo else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(lang) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = lang.nativeLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) VipIndigo else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lang.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            ColorfulCircleIconBadge(
                                icon = Icons.Filled.Check,
                                contentDescription = "Selected",
                                gradientColors = listOf(VipCyan, VipIndigo),
                                containerSize = 26.dp,
                                iconSize = 15.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatAttachmentPickerDialog(
    onPickPhoto: () -> Unit,
    onPickScreenshot: () -> Unit,
    onPickDocument: () -> Unit,
    onDismiss: () -> Unit
) {
    PremiumChatPopupDialog(
        title = "Attach File",
        subtitle = "Share photo, proof or doc",
        icon = Icons.Filled.AttachFile,
        headerGradient = listOf(VipViolet, VipMagenta),
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AttachOptionTile(
                label = "Photo",
                icon = Icons.Filled.Photo,
                gradient = listOf(VipMagenta, OrangeAccent),
                onClick = onPickPhoto,
                modifier = Modifier.weight(1f)
            )
            AttachOptionTile(
                label = "Screenshot",
                icon = Icons.Filled.Screenshot,
                gradient = listOf(VipCyan, VipIndigo),
                onClick = onPickScreenshot,
                modifier = Modifier.weight(1f)
            )
            AttachOptionTile(
                label = "Document",
                icon = Icons.Filled.Description,
                gradient = listOf(VipGold, VipSunset),
                onClick = onPickDocument,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AttachOptionTile(
    label: String,
    icon: ImageVector,
    gradient: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = gradient.first().copy(alpha = 0.09f),
        border = BorderStroke(1.dp, gradient.first().copy(alpha = 0.28f)),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ColorfulCircleIconBadge(
                icon = icon,
                contentDescription = label,
                gradientColors = gradient,
                containerSize = 44.dp,
                iconSize = 22.dp
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChatMessageActionsDialog(
    msg: DirectMessage,
    canPin: Boolean,
    canDelete: Boolean,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onPinToggle: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    PremiumChatPopupDialog(
        title = "Message Options",
        subtitle = formatTimestamp(msg.createdAt, "dd MMM, hh:mm a"),
        icon = Icons.AutoMirrored.Filled.Reply,
        headerGradient = listOf(VipIndigo, VipViolet),
        onDismiss = onDismiss
    ) {
        if (msg.text.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MessageActionRow(
                label = "Reply",
                icon = Icons.AutoMirrored.Filled.Reply,
                gradient = listOf(VipIndigo, VipCyan),
                onClick = onReply
            )
            if (msg.text.isNotBlank()) {
                MessageActionRow(
                    label = "Copy Text",
                    icon = Icons.Filled.ContentCopy,
                    gradient = listOf(VipEmerald, VipCyan),
                    onClick = onCopy
                )
            }
            if (canPin) {
                MessageActionRow(
                    label = if (msg.pinned) "Unpin Message" else "Pin Message",
                    icon = Icons.Filled.PushPin,
                    gradient = listOf(VipGold, VipSunset),
                    onClick = onPinToggle
                )
            }
            if (canDelete) {
                MessageActionRow(
                    label = "Delete Message",
                    icon = Icons.Filled.Delete,
                    gradient = listOf(StatusError, OrangeAccent),
                    isDestructive = true,
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun MessageActionRow(
    label: String,
    icon: ImageVector,
    gradient: List<Color>,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDestructive) StatusError.copy(alpha = 0.08f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(
            1.dp,
            if (isDestructive) StatusError.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ColorfulCircleIconBadge(
                icon = icon,
                contentDescription = label,
                gradientColors = gradient,
                containerSize = 32.dp,
                iconSize = 16.dp
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isDestructive) StatusError else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AiSupportGirlAvatar(
    size: Dp,
    showOnlineDot: Boolean = false,
    borderWidth: Dp = 1.8.dp,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(size)) {
        Surface(
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(
                borderWidth,
                Brush.linearGradient(listOf(VipGoldBright, VipMagenta, VipViolet))
            ),
            shadowElevation = if (size >= 44.dp) 6.dp else 2.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_ai_support_girl),
                contentDescription = "Yteem Helper customer support assistant",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
        if (showOnlineDot) {
            val dotSize = if (size >= 70.dp) 18.dp else 13.dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(VipEmerald)
            )
        }
    }
}


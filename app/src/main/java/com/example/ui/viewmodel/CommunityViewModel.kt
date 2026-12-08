package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.BossAiAssistantService
import com.example.ai.TalkToBossFlowHelper
import com.example.ai.TalkToBossTimeDecision
import com.example.ai.YteemHelperAiResult
import com.example.ai.YteemHelperAiService
import com.example.ai.YteemHelperContext
import com.example.data.model.AiMode
import com.example.data.model.AttachmentType
import com.example.data.model.BossMeetingScheduler
import com.example.data.model.BossRequest
import com.example.data.model.BossRequestType
import com.example.data.model.CommHistoryEvent
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.HandoffStatus
import com.example.data.model.KnowledgeArticle
import com.example.data.model.MeetingBookingResult
import com.example.data.model.MeetingSlot
import com.example.data.model.SmartReplySuggestion
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WithdrawalRequest
import com.example.data.repository.BossCommRepository
import com.example.data.repository.BossControlRepository
import com.example.data.repository.CommunityRepository
import com.example.data.repository.UserAndSettingsRepository
import com.example.data.repository.extractFirestoreMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Locale

class CommunityViewModel(
    private val communityRepo: CommunityRepository,
    private val bossCommRepo: BossCommRepository,
    private val bossControlRepo: BossControlRepository,
    private val yteemHelperAi: YteemHelperAiService,
    private val bossAiAssistant: BossAiAssistantService,
    private val userRepo: UserAndSettingsRepository,
    private val currentUserId: String
) : ViewModel() {

    companion object {
        private const val TAG = "CommunityViewModel"
    }

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    private val _isAdminMode = MutableStateFlow(false)
    private val _selectedMemberUid = MutableStateFlow(currentUserId)
    val selectedMemberUid: StateFlow<String> = _selectedMemberUid

    private val _isAiThinking = MutableStateFlow(false)
    val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    private val _aiErrorMessage = MutableStateFlow<String?>(null)
    val aiErrorMessage: StateFlow<String?> = _aiErrorMessage.asStateFlow()

    private val _availableSlots = MutableStateFlow<List<MeetingSlot>>(emptyList())
    val availableSlots: StateFlow<List<MeetingSlot>> = _availableSlots.asStateFlow()

    private val _isLoadingSlots = MutableStateFlow(false)
    val isLoadingSlots: StateFlow<Boolean> = _isLoadingSlots.asStateFlow()

    private val _isBossRequestBusy = MutableStateFlow(false)
    val isBossRequestBusy: StateFlow<Boolean> = _isBossRequestBusy.asStateFlow()

    private val _lastBookingResult = MutableStateFlow<MeetingBookingResult?>(null)
    val lastBookingResult: StateFlow<MeetingBookingResult?> = _lastBookingResult.asStateFlow()

    private val _smartReplies = MutableStateFlow<List<SmartReplySuggestion>>(emptyList())
    val smartReplies: StateFlow<List<SmartReplySuggestion>> = _smartReplies.asStateFlow()

    private val _isGeneratingSmartReplies = MutableStateFlow(false)
    val isGeneratingSmartReplies: StateFlow<Boolean> = _isGeneratingSmartReplies.asStateFlow()

    private data class PendingAiRequest(
        val memberUid: String,
        val sourceMessageId: String,
        val userPrompt: String,
        val expectedNonce: Long,
        val baseContext: YteemHelperContext
    )

    private var pendingAiJob: Job? = null
    private var lastFailedAiRequest: PendingAiRequest? = null

    val publishedKnowledge: StateFlow<List<KnowledgeArticle>> = bossControlRepo.observePublishedKnowledge()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), emptyList())

    val myConversation: StateFlow<UiState<Conversation?>> = communityRepo.observeMyConversation(currentUserId)
        .asUiState("Failed to load conversation")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val allConversations: StateFlow<UiState<List<Conversation>>> = _isAdminMode
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else communityRepo.observeAllConversations().asUiState("Failed to load member conversations")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<UiState<List<DirectMessage>>> = _selectedMemberUid
        .flatMapLatest { targetUid ->
            if (targetUid.isBlank()) flowOf(UiState.Success(emptyList()))
            else communityRepo.observeMessages(targetUid).asUiState("Failed to load messages")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    val myBossRequests: StateFlow<UiState<List<BossRequest>>> = bossCommRepo.observeMyRequests()
        .asUiState("Failed to load requests")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val allBossRequests: StateFlow<UiState<List<BossRequest>>> = _isAdminMode
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else bossCommRepo.observeAllRequests().asUiState("Failed to load Boss Communication Center")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val commHistory: StateFlow<UiState<List<CommHistoryEvent>>> = _isAdminMode
        .flatMapLatest { admin ->
            bossCommRepo.observeCommHistory(
                memberUid = if (admin) null else currentUserId,
                isAdmin = admin
            ).asUiState("Failed to load communication history")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    fun configureRole(isAdmin: Boolean) {
        _isAdminMode.value = isAdmin
        if (!isAdmin) {
            _selectedMemberUid.value = currentUserId
        }
    }

    fun selectConversation(memberUid: String) {
        if (_selectedMemberUid.value != memberUid) {
            _smartReplies.value = emptyList()
        }
        _selectedMemberUid.value = memberUid
    }

    fun dismissAiError() {
        _aiErrorMessage.value = null
    }

    fun retryLastAiReply() {
        val req = lastFailedAiRequest ?: return
        _aiErrorMessage.value = null
        triggerYteemHelperReply(
            memberUid = req.memberUid,
            sourceMessageId = req.sourceMessageId,
            userPrompt = req.userPrompt,
            expectedNonce = req.expectedNonce,
            baseContext = req.baseContext.copy(nowMillis = System.currentTimeMillis())
        )
    }

    fun clearBookingResult() {
        _lastBookingResult.value = null
    }

    fun clearSmartReplies() {
        _smartReplies.value = emptyList()
    }

    fun setMyPreferredLanguage(languageCode: String) {
        viewModelScope.launch {
            bossControlRepo.setMyPreferredLanguage(languageCode)
                .onSuccess { _events.tryEmit("Language preference saved") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not update language")) }
        }
    }

    fun generateSmartRepliesForThread(
        member: UserProfile,
        wallet: Wallet?,
        submissions: List<TaskSubmission>,
        withdrawals: List<WithdrawalRequest>,
        bossRequests: List<BossRequest>,
        recentMessages: List<DirectMessage>
    ) {
        viewModelScope.launch {
            _isGeneratingSmartReplies.value = true
            try {
                val (suggestions, _) = bossAiAssistant.generateSmartReplies(
                    member = member,
                    wallet = wallet,
                    submissions = submissions,
                    withdrawals = withdrawals,
                    bossRequests = bossRequests,
                    recentMessages = recentMessages
                )
                _smartReplies.value = suggestions
                if (suggestions.isEmpty()) {
                    _events.tryEmit("No reply suggestions generated right now")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit("Smart Replies failed: ${e.message?.take(100) ?: "Try again"}")
            } finally {
                _isGeneratingSmartReplies.value = false
            }
        }
    }

    fun loadAvailableSlots(dateIsoIst: String = BossMeetingScheduler.istDateString(0)) {
        viewModelScope.launch {
            _isLoadingSlots.value = true
            bossCommRepo.fetchAvailableMeetingSlots(dateIsoIst)
                .onSuccess { _availableSlots.value = it }
                .onFailure {
                    _availableSlots.value = emptyList()
                    _events.tryEmit(extractFirestoreMessage(it, "Could not load available slots"))
                }
            _isLoadingSlots.value = false
        }
    }

    fun sendMessage(
        targetMemberUid: String,
        targetMemberCode: String,
        targetMemberName: String,
        targetMemberPhoto: String?,
        sender: UserProfile,
        senderIsAdmin: Boolean,
        text: String,
        attachmentType: AttachmentType,
        attachmentName: String?,
        attachmentData: String?,
        replyTo: DirectMessage?,
        existingConversation: Conversation?,
        aiContextBuilder: (() -> YteemHelperContext?)? = null,
        onSent: () -> Unit
    ) {
        viewModelScope.launch {
            if (senderIsAdmin) {
                pendingAiJob?.cancel()
                _isAiThinking.value = false
            }
            _aiErrorMessage.value = null

            communityRepo.sendMessage(
                targetMemberUid = targetMemberUid,
                targetMemberCode = targetMemberCode,
                targetMemberName = targetMemberName,
                targetMemberPhoto = targetMemberPhoto,
                sender = sender,
                senderIsAdmin = senderIsAdmin,
                text = text,
                attachmentType = attachmentType,
                attachmentName = attachmentName,
                attachmentData = attachmentData,
                replyTo = replyTo,
                existingConversation = existingConversation
            ).onSuccess { sendResult ->
                onSent()
                if (!senderIsAdmin && sendResult.aiAllowed && sendResult.aiGenerationNonce > 0L) {
                    val userPrompt = text.trim().ifBlank {
                        when (attachmentType) {
                            AttachmentType.SCREENSHOT -> "Maine ek screenshot bheja hai."
                            AttachmentType.DOCUMENT -> "Maine ek document bheja hai (${attachmentName ?: "file"})."
                            AttachmentType.PHOTO -> "Maine ek photo bheja hai."
                            AttachmentType.NONE -> ""
                        }
                    }
                    val baseContext = aiContextBuilder?.invoke()
                    if (userPrompt.isNotBlank() && baseContext != null) {
                        triggerYteemHelperReply(
                            memberUid = targetMemberUid,
                            sourceMessageId = sendResult.messageId,
                            userPrompt = userPrompt,
                            expectedNonce = sendResult.aiGenerationNonce,
                            baseContext = baseContext
                        )
                    }
                }
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Message failed to send"))
            }
        }
    }

    private fun triggerYteemHelperReply(
        memberUid: String,
        sourceMessageId: String,
        userPrompt: String,
        expectedNonce: Long,
        baseContext: YteemHelperContext
    ) {
        pendingAiJob?.cancel()
        pendingAiJob = viewModelScope.launch {
            _isAiThinking.value = true
            _aiErrorMessage.value = null
            try {
                // Fetch live meeting slots when the user asks about meetings/slots/calls/timing or is in Talk-to-Boss flow
                val lowerPrompt = userPrompt.lowercase()
                val inTalkToBossFlow = TalkToBossFlowHelper.isInTalkToBossFlow(userPrompt, baseContext.recentMessages)
                val needsSlots = inTalkToBossFlow || listOf("meet", "slot", "book", "time", "baje", "bje", "schedule", "call", "baat", "boss")
                    .any { lowerPrompt.contains(it) }
                val todaySlots = if (needsSlots) {
                    _availableSlots.value.ifEmpty {
                        withTimeoutOrNull(3_500L) {
                            bossCommRepo
                                .fetchAvailableMeetingSlots(BossMeetingScheduler.istDateString(0))
                                .getOrDefault(emptyList())
                        }.orEmpty().also { if (it.isNotEmpty()) _availableSlots.value = it }
                    }
                } else {
                    _availableSlots.value
                }

                val enrichedContext = baseContext.copy(
                    todayAvailableSlots = todaySlots,
                    publishedKnowledge = publishedKnowledge.value
                )
                val rawAiResult = yteemHelperAi.generateReply(userPrompt, enrichedContext)
                val timeDecision = TalkToBossFlowHelper.evaluateUserTime(
                    userMessage = userPrompt,
                    recentMessages = enrichedContext.recentMessages,
                    settings = enrichedContext.settings,
                    nowMillis = enrichedContext.nowMillis
                )

                val (aiResult, bookingOverrideStartIso) = when (timeDecision) {
                    is TalkToBossTimeDecision.OutsideWindow -> {
                        val lowerReply = rawAiResult.reply.lowercase()
                        val mentionsWindow = (lowerReply.contains("10") && lowerReply.contains("4")) ||
                            (lowerReply.contains("10:00") && lowerReply.contains("4:00"))
                        val falselyConfirmed = listOf("confirm", "fix ho", "book ho", "booked", "scheduled")
                            .any { lowerReply.contains(it) }
                        val safeReply = if (mentionsWindow && !falselyConfirmed) {
                            rawAiResult.reply
                        } else {
                            TalkToBossFlowHelper.buildFriendlyOutOfWindowReply(
                                requestedTime = timeDecision.requestedTime,
                                windowLabel = timeDecision.windowLabel,
                                preferredLanguage = rawAiResult.detectedLanguage.ifBlank { enrichedContext.preferredLanguage }
                            )
                        }
                        rawAiResult.copy(
                            reply = safeReply,
                            action = "NONE",
                            preferredDateIso = "",
                            preferredTime24h = ""
                        ) to null
                    }
                    is TalkToBossTimeDecision.InsideWindow -> {
                        val merged = rawAiResult.copy(
                            action = "BOOK_MEETING",
                            description = rawAiResult.description.ifBlank { "Talk to Boss meeting (${timeDecision.requestedTime.formatted12h()} IST)" },
                            preferredDateIso = timeDecision.bookingDateIsoIst,
                            preferredTime24h = timeDecision.bookingTime24h,
                            priorityCategory = "BOSS_COMMUNICATION",
                            priorityLevel = if (rawAiResult.priorityLevel == "LOW") "MEDIUM" else rawAiResult.priorityLevel,
                            needsHumanSupport = true
                        )
                        merged to timeDecision.bookingStartIsoUtc
                    }
                    TalkToBossTimeDecision.NotApplicable -> {
                        if (rawAiResult.action == "BOOK_MEETING" &&
                            rawAiResult.preferredTime24h.isNotBlank() &&
                            !TalkToBossFlowHelper.isTime24hWithinWindow(rawAiResult.preferredTime24h, enrichedContext.settings)
                        ) {
                            val parsedAiTime = TalkToBossFlowHelper.parseTimeFromUserMessage(rawAiResult.preferredTime24h)
                            val fallbackReply = if (parsedAiTime != null) {
                                TalkToBossFlowHelper.buildFriendlyOutOfWindowReply(
                                    requestedTime = parsedAiTime,
                                    windowLabel = "10:00 AM se 4:00 PM",
                                    preferredLanguage = rawAiResult.detectedLanguage.ifBlank { enrichedContext.preferredLanguage }
                                )
                            } else {
                                rawAiResult.reply
                            }
                            rawAiResult.copy(
                                reply = fallbackReply,
                                action = "NONE",
                                preferredDateIso = "",
                                preferredTime24h = ""
                            ) to null
                        } else {
                            rawAiResult to null
                        }
                    }
                }

                val actionOutcome = if (aiResult.action != "NONE") {
                    executeStructuredBossAction(aiResult, userPrompt, bookingOverrideStartIso)
                } else {
                    StructuredActionOutcome()
                }
                val finalReply = if (actionOutcome.replaceAiReply && actionOutcome.message.isNotBlank()) {
                    actionOutcome.message.trim()
                } else {
                    buildString {
                        append(aiResult.reply.trim())
                        if (actionOutcome.message.isNotBlank()) {
                            append("\n\n")
                            append(actionOutcome.message.trim())
                        }
                    }.trim()
                }

                // Post visible reply to chat FIRST so the user sees it immediately without waiting for telemetry
                if (finalReply.isNotBlank()) {
                    lastFailedAiRequest = null
                    communityRepo.postAiReply(
                        memberUid = memberUid,
                        replyText = finalReply,
                        expectedNonce = expectedNonce
                    ).onFailure { err ->
                        Log.w(TAG, "postAiReply failed: ${err.message}")
                    }
                }

                // Record Admin-only mood signal, 9-class priority alert, and telemetry in background
                viewModelScope.launch {
                    bossControlRepo.recordAiAnalysis(
                        memberUid = memberUid,
                        sourceMessageId = sourceMessageId,
                        messagePreview = userPrompt,
                        category = aiResult.priorityCategory,
                        priority = aiResult.priorityLevel,
                        moodSignal = aiResult.moodSignal,
                        aiSummary = aiResult.aiShortSummary,
                        needsHuman = aiResult.needsHumanSupport || aiResult.action != "NONE",
                        featureType = "USER_CHAT",
                        modelUsed = aiResult.modelUsed,
                        success = true,
                        latencyMs = aiResult.latencyMs,
                        detectedLanguage = aiResult.detectedLanguage
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Yteem Helper AI generation failed", e)
                lastFailedAiRequest = PendingAiRequest(
                    memberUid = memberUid,
                    sourceMessageId = sourceMessageId,
                    userPrompt = userPrompt,
                    expectedNonce = expectedNonce,
                    baseContext = baseContext
                )
                viewModelScope.launch {
                    bossControlRepo.recordAiAnalysis(
                        memberUid = memberUid,
                        sourceMessageId = sourceMessageId,
                        messagePreview = userPrompt,
                        category = "NORMAL",
                        priority = "LOW",
                        moodSignal = "needs_assistance",
                        aiSummary = "",
                        needsHuman = false,
                        featureType = "USER_CHAT",
                        modelUsed = "",
                        success = false,
                        errorMessage = e.message
                    )
                }
                val shortReason = e.message?.trim()?.take(90).orEmpty()
                _aiErrorMessage.value = if (shortReason.isNotBlank()) {
                    "Abhi reply nahi bhej pa rahi hoon ($shortReason). Please Retry par tap karein!"
                } else {
                    "Abhi reply nahi bhej pa rahi hoon. Please Retry par tap karein!"
                }
            } finally {
                _isAiThinking.value = false
            }
        }
    }

    private data class StructuredActionOutcome(
        val message: String = "",
        val replaceAiReply: Boolean = false
    )

    private suspend fun executeStructuredBossAction(
        aiResult: YteemHelperAiResult,
        fallbackUserText: String,
        overrideStartIsoUtc: String? = null
    ): StructuredActionOutcome {
        val desc = aiResult.description.ifBlank { fallbackUserText.take(300) }
        val refId = aiResult.relatedRefId.ifBlank { null }

        return when (aiResult.action) {
            "BOOK_MEETING" -> {
                val startIso = overrideStartIsoUtc ?: parseIstDateAndTimeToUtcIso(
                    dateIsoIst = aiResult.preferredDateIso.ifBlank { BossMeetingScheduler.istDateString(0) },
                    time24h = aiResult.preferredTime24h
                )
                if (startIso == null) {
                    StructuredActionOutcome()
                } else {
                    bossCommRepo.bookBossMeeting(
                        reason = desc,
                        preferredStartIso = startIso,
                        relatedRefId = refId
                    ).fold(
                        onSuccess = { res ->
                            if (res.booked) {
                                StructuredActionOutcome(
                                    message = "Meeting Fix ho gayi hai (${res.requestCode}) — ${res.message}",
                                    replaceAiReply = false
                                )
                            } else {
                                if (res.suggestedSlots.isNotEmpty()) {
                                    _availableSlots.value = res.suggestedSlots
                                }
                                val nextSlots = res.suggestedSlots.take(4).joinToString(", ") { it.displayLabel }
                                val friendlyFail = if (nextSlots.isNotBlank()) {
                                    "Dost, woh wala slot abhi available nahi hai (${res.message}). Aap 10:00 AM se 4:00 PM ke beech in available slots me se koi time bataiye:\n$nextSlots"
                                } else {
                                    "Dost, ${res.message} Aap 10:00 AM se 4:00 PM ke beech koi aur achha sa time bataiye!"
                                }
                                StructuredActionOutcome(
                                    message = friendlyFail,
                                    replaceAiReply = true
                                )
                            }
                        },
                        onFailure = { err ->
                            StructuredActionOutcome(
                                message = extractFirestoreMessage(err, "Meeting slot book nahi ho saka."),
                                replaceAiReply = true
                            )
                        }
                    )
                }
            }
            "CREATE_DIRECT_CHAT" -> StructuredActionOutcome(createStructuredRequestText(BossRequestType.DIRECT_CHAT, aiResult.category, desc, refId))
            "CREATE_VOICE_CALL" -> StructuredActionOutcome(createStructuredRequestText(BossRequestType.VOICE_CALL, aiResult.category, desc, refId))
            "CREATE_COMPLAINT" -> StructuredActionOutcome(
                createStructuredRequestText(
                    BossRequestType.COMPLAINT,
                    aiResult.category.ifBlank { "Other" },
                    desc,
                    refId
                )
            )
            "CREATE_SUGGESTION" -> StructuredActionOutcome(
                createStructuredRequestText(
                    BossRequestType.SUGGESTION,
                    aiResult.category.ifBlank { "General feedback" },
                    desc,
                    refId
                )
            )
            "CREATE_PERSONAL_HELP" -> StructuredActionOutcome(createStructuredRequestText(BossRequestType.PERSONAL_HELP, aiResult.category, desc, refId))
            "CREATE_BUSINESS_PROPOSAL" -> StructuredActionOutcome(createStructuredRequestText(BossRequestType.BUSINESS_PROPOSAL, aiResult.category, desc, refId))
            "CREATE_IMPORTANT_ISSUE" -> StructuredActionOutcome(createStructuredRequestText(BossRequestType.IMPORTANT_ISSUE, aiResult.category, desc, refId))
            else -> StructuredActionOutcome()
        }
    }

    private suspend fun createStructuredRequestText(
        type: BossRequestType,
        category: String,
        description: String,
        relatedRefId: String?
    ): String {
        return bossCommRepo.createBossRequest(
            type = type,
            category = category,
            description = description,
            relatedRefId = relatedRefId
        ).fold(
            onSuccess = { (_, code) ->
                "Request darj ho gayi hai ($code · ${type.shortLabel}). Boss ko notification bhej diya gaya hai."
            },
            onFailure = { err ->
                val msg = extractFirestoreMessage(err, "")
                if (msg.contains("already submitted", ignoreCase = true)) "" else msg
            }
        )
    }

    private fun parseIstDateAndTimeToUtcIso(dateIsoIst: String, time24h: String): String? {
        if (dateIsoIst.isBlank() || time24h.isBlank()) return null
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = BossMeetingScheduler.IST_TIMEZONE
            isLenient = false
        }
        val parsed = runCatching { fmt.parse("$dateIsoIst $time24h") }.getOrNull() ?: return null
        return BossMeetingScheduler.formatIsoUtc(parsed.time)
    }

    fun adminToggleUserAi(
        memberUid: String,
        enabled: Boolean,
        manualTakeover: Boolean = !enabled
    ) {
        viewModelScope.launch {
            if (!enabled) {
                pendingAiJob?.cancel()
                _isAiThinking.value = false
            }
            val mode = if (enabled) AiMode.AUTOMATIC.value else AiMode.HUMAN.value
            val handoff = if (enabled) HandoffStatus.RESOLVED.value else if (manualTakeover) HandoffStatus.IN_PROGRESS.value else HandoffStatus.NONE.value
            communityRepo.adminSetUserAi(
                memberUid = memberUid,
                enabled = enabled,
                mode = mode,
                handoffStatus = handoff
            ).onSuccess {
                _events.tryEmit(
                    if (enabled) "Yteem Helper AI Enabled (Automatic Mode)"
                    else "Yteem Helper AI Disabled (Manual Takeover Active)"
                )
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Failed to update AI setting"))
            }
        }
    }

    fun submitBossRequest(
        type: BossRequestType,
        category: String = "",
        description: String,
        relatedRefId: String? = null,
        attachmentData: String? = null,
        preferredTimeIso: String? = null,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBossRequestBusy.value = true
            bossCommRepo.createBossRequest(
                type = type,
                category = category,
                description = description,
                relatedRefId = relatedRefId,
                attachmentData = attachmentData,
                preferredTimeIso = preferredTimeIso
            ).onSuccess { (_, code) ->
                _events.tryEmit("${type.shortLabel} submitted ($code). Boss has been notified.")
                onSuccess(code)
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Could not submit request"))
            }
            _isBossRequestBusy.value = false
        }
    }

    fun bookMeeting(
        reason: String,
        preferredStartIso: String,
        relatedRefId: String? = null,
        onBooked: (MeetingBookingResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBossRequestBusy.value = true
            bossCommRepo.bookBossMeeting(
                reason = reason,
                preferredStartIso = preferredStartIso,
                relatedRefId = relatedRefId
            ).onSuccess { res ->
                _lastBookingResult.value = res
                if (res.booked) {
                    _events.tryEmit("Meeting Confirmed (${res.requestCode}): ${res.message}")
                    onBooked(res)
                } else {
                    if (res.suggestedSlots.isNotEmpty()) {
                        _availableSlots.value = res.suggestedSlots
                    }
                    _events.tryEmit(res.message)
                }
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Meeting booking failed"))
            }
            _isBossRequestBusy.value = false
        }
    }

    fun adminUpdateBossRequest(
        requestId: String,
        status: String,
        adminReply: String? = null,
        internalNotes: String? = null,
        rescheduledStartIso: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBossRequestBusy.value = true
            bossCommRepo.adminUpdateBossRequest(
                requestId = requestId,
                status = status,
                adminReply = adminReply,
                internalNotes = internalNotes,
                rescheduledStartIso = rescheduledStartIso
            ).onSuccess {
                _events.tryEmit("Request updated")
                onDone()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Failed to update request"))
            }
            _isBossRequestBusy.value = false
        }
    }

    fun adminUpdateBossAvailability(
        startTimeHm: String,
        endTimeHm: String,
        durationMins: Int,
        bufferMins: Int,
        callsEnabled: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBossRequestBusy.value = true
            bossCommRepo.adminUpdateBossAvailability(
                startTimeHm = startTimeHm,
                endTimeHm = endTimeHm,
                durationMins = durationMins,
                bufferMins = bufferMins,
                callsEnabled = callsEnabled
            ).onSuccess {
                _events.tryEmit("Boss availability settings saved")
                onDone()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Could not save availability settings"))
            }
            _isBossRequestBusy.value = false
        }
    }

    fun markSeen(
        memberUid: String,
        viewerIsAdmin: Boolean,
        messages: List<DirectMessage>,
        conversation: Conversation?
    ) {
        viewModelScope.launch {
            communityRepo.markMessagesSeen(memberUid, viewerIsAdmin, messages, conversation)
        }
    }

    fun togglePinMessage(memberUid: String, messageId: String, pinned: Boolean) {
        viewModelScope.launch {
            communityRepo.togglePinMessage(memberUid, messageId, pinned)
                .onSuccess { _events.tryEmit(if (pinned) "Message pinned" else "Message unpinned") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Pin failed")) }
        }
    }

    fun deleteMessage(memberUid: String, messageId: String) {
        viewModelScope.launch {
            communityRepo.deleteMessage(memberUid, messageId)
                .onSuccess { _events.tryEmit("Message deleted") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Delete failed")) }
        }
    }

    fun broadcastMessage(
        sender: UserProfile,
        members: List<UserProfile>,
        text: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val clean = text.trim()
            if (clean.isBlank()) {
                _events.tryEmit("Enter a broadcast message")
                return@launch
            }
            var count = 0
            members.filter { it.uid != sender.uid }.take(25).forEach { member ->
                val res = communityRepo.sendMessage(
                    targetMemberUid = member.uid,
                    targetMemberCode = member.memberCode,
                    targetMemberName = member.fullName,
                    targetMemberPhoto = member.photoUrl,
                    sender = sender,
                    senderIsAdmin = true,
                    text = "[Broadcast] $clean",
                    attachmentType = AttachmentType.NONE,
                    attachmentName = null,
                    attachmentData = null,
                    replyTo = null,
                    existingConversation = null
                )
                if (res.isSuccess) count++
            }
            _events.tryEmit("Broadcast sent to $count member(s)")
            onDone()
        }
    }
}

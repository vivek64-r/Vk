package com.example.data.repository

import com.example.data.model.AdminUserNote
import com.example.data.model.AiActionLog
import com.example.data.model.AiFollowUp
import com.example.data.model.AiMessageAlert
import com.example.data.model.AiTelemetryLog
import com.example.data.model.Announcement
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.AppTimestamp
import com.example.data.model.AuditLog
import com.example.data.model.BossReminder
import com.example.data.model.BossRequest
import com.example.data.model.CommHistoryEvent
import com.example.data.model.Conversation
import com.example.data.model.DailyReportSnapshot
import com.example.data.model.KnowledgeArticle
import com.example.data.model.KnowledgeVersion
import com.example.data.model.MessagePriorityCategory
import com.example.data.model.SuspiciousActivityAlert
import com.example.data.model.CreatorRecord
import com.example.data.model.DirectMessage
import com.example.data.model.PersonalNote
import com.example.data.model.PostComment
import com.example.data.model.PostLike
import com.example.data.model.PostReport
import com.example.data.model.SocialPost
import com.example.data.model.SupportTicket
import com.example.data.model.TaskCampaign
import com.example.data.model.TaskComment
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.model.WorkTarget
import com.example.data.model.WorkTask
import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.optStr(key: String, fallback: String = ""): String =
    if (isNull(key)) fallback else optString(key, fallback)

internal fun JSONObject.optNullableStr(key: String): String? =
    if (isNull(key)) null else optString(key, "").takeIf { it.isNotEmpty() }

internal fun JSONObject.optTs(key: String): AppTimestamp? =
    AppTimestamp.parseIso(optNullableStr(key))

internal fun JSONObject.optStringList(key: String): List<String> {
    val arr = optJSONArray(key) ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "")
            if (s.isNotEmpty()) add(s)
        }
    }
}

internal fun <T> JSONArray.mapObjects(mapper: (JSONObject) -> T): List<T> = buildList {
    for (i in 0 until length()) {
        optJSONObject(i)?.let { add(mapper(it)) }
    }
}

internal fun JSONObject.toAppSettings(): AppSettings = AppSettings(
    id = optStr("id", "global"),
    appName = optStr("app_name", "yteem"),
    announcement = optStr("announcement"),
    maintenanceMode = optBoolean("maintenance_mode", false),
    allowRegistration = optBoolean("allow_registration", true),
    requireAdminApproval = optBoolean("require_admin_approval", false),
    allowPosting = optBoolean("allow_posting", true),
    minWithdrawalAmount = optLong("min_withdrawal_amount", 100L),
    supportReplyTargetHours = optLong("support_reply_target_hours", 2L),
    telegramUrl = optStr("telegram_url", "https://t.me/yteemofficial").ifBlank { "https://t.me/yteemofficial" },
    bossMeetingStartTime = optStr("boss_meeting_start_time", "10:10").ifBlank { "10:10" },
    bossMeetingEndTime = optStr("boss_meeting_end_time", "16:00").ifBlank { "16:00" },
    bossTimezone = optStr("boss_timezone", "Asia/Kolkata").ifBlank { "Asia/Kolkata" },
    bossMeetingDurationMins = optInt("boss_meeting_duration_mins", 15).coerceIn(5, 120),
    bossMeetingBufferMins = optInt("boss_meeting_buffer_mins", 5).coerceIn(0, 60),
    bossCallsEnabled = optBoolean("boss_calls_enabled", true),
    globalAiEnabled = optBoolean("global_ai_enabled", true),
    defaultNewUserAiEnabled = optBoolean("default_new_user_ai_enabled", true),
    smartReplyEnabled = optBoolean("smart_reply_enabled", true),
    dailyReportTimeIst = optStr("daily_report_time_ist", "21:00").ifBlank { "21:00" },
    alertEnabledCategories = optStringList("alert_enabled_categories")
        .ifEmpty { MessagePriorityCategory.DEFAULT_TRIGGER_CATEGORIES },
    followupDelayHours = optInt("followup_delay_hours", 24).coerceIn(1, 168),
    referralCommissionAmount = optLong("referral_commission_amount", 50L).coerceAtLeast(0L),
    updateEnabled = optBoolean("update_enabled", false),
    latestVersionCode = optInt("latest_version_code", 2).coerceAtLeast(1),
    latestVersionName = optStr("latest_version_name", "2.0").ifBlank { "2.0" },
    updateTitle = optStr("update_title", "Naya Update Taiyar Hai!").ifBlank { "Naya Update Taiyar Hai!" },
    updateNotes = optStr("update_notes", ""),
    updateDownloadUrl = optStr("update_download_url", ""),
    liveBundleVersion = optInt("live_bundle_version", 1).coerceAtLeast(1),
    liveUpdateEnabled = optBoolean("live_update_enabled", false),
    liveUpdateTitle = optStr("live_update_title", "Live In-App Update Taiyar Hai!").ifBlank { "Live In-App Update Taiyar Hai!" },
    liveUpdateNotes = optStr("live_update_notes", ""),
    liveFeatureFlagsJson = optStr("live_feature_flags_json", ""),
    liveHomeCardsJson = optStr("live_home_cards_json", ""),
    geminiApiKey = optStr("gemini_api_key", ""),
    termsSummary = optStr("terms_summary", AppSettings().termsSummary),
    privacySummary = optStr("privacy_summary", AppSettings().privacySummary),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toUserProfile(): UserProfile = UserProfile(
    id = optStr("uid"),
    uid = optStr("uid"),
    memberCode = optStr("member_code", "YT0001"),
    fullName = optStr("full_name"),
    username = optStr("username"),
    email = optStr("email"),
    phoneNumber = optNullableStr("phone_number"),
    instagramHandle = optNullableStr("instagram_handle"),
    upiId = optNullableStr("upi_id"),
    photoUrl = optNullableStr("photo_url"),
    role = optStr("role", "MEMBER"),
    status = optStr("status", "ACTIVE"),
    canPost = optBoolean("can_post", true),
    totalCreators = optLong("total_creators", 0L),
    totalCompletedWork = optLong("total_completed_work", 0L),
    verifiedFollowers = optLong("verified_followers", 0L),
    followersVerified = optBoolean("followers_verified", false),
    youtubeChannelUrl = optNullableStr("youtube_channel_url"),
    facebookProfileUrl = optNullableStr("facebook_profile_url"),
    referredByCode = optNullableStr("referred_by_code"),
    referralCount = optLong("referral_count", 0L),
    devices = optStringList("devices"),
    notifyPosts = optBoolean("notify_posts", true),
    notifyWork = optBoolean("notify_work", true),
    notifyWallet = optBoolean("notify_wallet", true),
    preferredLanguage = optStr("preferred_language", "auto").ifBlank { "auto" },
    adminRole = optStr("admin_role", if (optStr("role", "MEMBER").equals("ADMIN", true)) "SUPER_ADMIN" else "MEMBER"),
    lastActiveAt = optTs("last_active_at"),
    joinedAt = optTs("joined_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toAdminUserNote(): AdminUserNote = AdminUserNote(
    id = optStr("user_id"),
    userId = optStr("user_id"),
    note = optStr("note"),
    updatedByUid = optStr("updated_by_uid"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toSocialPost(): SocialPost = SocialPost(
    id = optStr("id"),
    authorUid = optStr("author_uid"),
    authorName = optStr("author_name"),
    authorMemberCode = optStr("author_member_code"),
    authorPhotoUrl = optNullableStr("author_photo_url"),
    text = optStr("text"),
    imageUrls = optStringList("image_urls"),
    pinned = optBoolean("pinned", false),
    likeCount = optLong("like_count", 0L),
    commentCount = optLong("comment_count", 0L),
    reportCount = optLong("report_count", 0L),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toPostLike(): PostLike = PostLike(
    id = optStr("user_id"),
    userId = optStr("user_id"),
    memberName = optStr("member_name"),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toPostComment(): PostComment = PostComment(
    id = optStr("id"),
    postId = optStr("post_id"),
    authorUid = optStr("author_uid"),
    authorName = optStr("author_name"),
    authorMemberCode = optStr("author_member_code"),
    text = optStr("text"),
    parentCommentId = optNullableStr("parent_comment_id"),
    replyToName = optNullableStr("reply_to_name"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toPostReport(): PostReport = PostReport(
    id = optStr("id"),
    postId = optStr("post_id"),
    postAuthorUid = optStr("post_author_uid"),
    postSnippet = optNullableStr("post_snippet"),
    reporterUid = optStr("reporter_uid"),
    reporterName = optStr("reporter_name"),
    reason = optStr("reason"),
    status = optStr("status", "OPEN"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toConversation(): Conversation = Conversation(
    id = optStr("member_uid"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    memberName = optStr("member_name"),
    memberPhotoUrl = optNullableStr("member_photo_url"),
    lastMessage = optStr("last_message"),
    lastSenderRole = optStr("last_sender_role", "MEMBER"),
    unreadByAdmin = optLong("unread_by_admin", 0L),
    unreadByMember = optLong("unread_by_member", 0L),
    pinned = optBoolean("pinned", false),
    aiEnabled = optBoolean("ai_enabled", true),
    aiMode = optStr("ai_mode", "automatic"),
    handoffStatus = optStr("handoff_status", "none"),
    aiUpdatedBy = optNullableStr("ai_updated_by"),
    aiUpdatedAt = optTs("ai_updated_at"),
    lastAiReplyAt = optTs("last_ai_reply_at"),
    aiGenerationNonce = optLong("ai_generation_nonce", 0L),
    moodSignal = optNullableStr("mood_signal"),
    conversationCategory = optNullableStr("conversation_category"),
    priorityLevel = optNullableStr("priority_level"),
    aiShortSummary = optNullableStr("ai_short_summary"),
    lastAiError = optNullableStr("last_ai_error"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toBossRequest(): BossRequest = BossRequest(
    id = optStr("id"),
    requestCode = optStr("request_code", "REQ0001"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    memberName = optStr("member_name"),
    memberPhone = optStr("member_phone"),
    requestType = optStr("request_type", "DIRECT_CHAT"),
    category = optStr("category"),
    description = optStr("description"),
    relatedRefId = optNullableStr("related_ref_id"),
    attachmentData = optNullableStr("attachment_data"),
    status = optStr("status", "pending"),
    scheduledStartAt = optTs("scheduled_start_at"),
    scheduledEndAt = optTs("scheduled_end_at"),
    meetingDurationMins = optInt("meeting_duration_mins", 15),
    meetingBufferMins = optInt("meeting_buffer_mins", 5),
    adminReply = optNullableStr("admin_reply"),
    internalNotes = optNullableStr("internal_notes"),
    handledByUid = optNullableStr("handled_by_uid"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toCommHistoryEvent(): CommHistoryEvent = CommHistoryEvent(
    id = optStr("id"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    memberName = optStr("member_name"),
    requestId = optNullableStr("request_id"),
    eventType = optStr("event_type"),
    actorRole = optStr("actor_role", "MEMBER"),
    summary = optStr("summary"),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toDirectMessage(): DirectMessage = DirectMessage(
    id = optStr("id"),
    memberUid = optStr("member_uid"),
    senderUid = optStr("sender_uid"),
    senderName = optStr("sender_name"),
    senderRole = optStr("sender_role", "MEMBER"),
    text = optStr("text"),
    attachmentType = optStr("attachment_type", "NONE"),
    attachmentName = optNullableStr("attachment_name"),
    attachmentData = optNullableStr("attachment_data"),
    replyToId = optNullableStr("reply_to_id"),
    replyToSnippet = optNullableStr("reply_to_snippet"),
    seen = optBoolean("seen", false),
    pinned = optBoolean("pinned", false),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toWorkTask(): WorkTask = WorkTask(
    id = optStr("id"),
    taskCode = optStr("task_code", "WT0001"),
    title = optStr("title"),
    instructions = optStr("instructions"),
    assignedByUid = optStr("assigned_by_uid"),
    assignedByName = optStr("assigned_by_name", "yteem Team"),
    assignedToUid = optStr("assigned_to_uid"),
    assignedToCode = optStr("assigned_to_code"),
    assignedToName = optStr("assigned_to_name"),
    priority = optStr("priority", "MEDIUM"),
    status = optStr("status", "PENDING"),
    deadlineAt = optTs("deadline_at"),
    attachmentData = optNullableStr("attachment_data"),
    submissionText = optNullableStr("submission_text"),
    submissionProofs = optStringList("submission_proofs"),
    submittedAt = optTs("submitted_at"),
    adminRemarks = optNullableStr("admin_remarks"),
    rejectionReason = optNullableStr("rejection_reason"),
    isDraft = optBoolean("is_draft", false),
    isSaved = optBoolean("is_saved", false),
    isImportant = optBoolean("is_important", false),
    rewardAmount = optLong("reward_amount", 0L),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toTaskComment(): TaskComment = TaskComment(
    id = optStr("id"),
    taskId = optStr("task_id"),
    assignedToUid = optStr("assigned_to_uid"),
    authorUid = optStr("author_uid"),
    authorName = optStr("author_name"),
    text = optStr("text"),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toCreatorRecord(): CreatorRecord = CreatorRecord(
    id = optStr("id"),
    creatorCode = optStr("creator_code", "CR0001"),
    creatorName = optStr("creator_name"),
    channelName = optStr("channel_name"),
    channelLink = optStr("channel_link"),
    category = optStr("category", "General"),
    assignedToUid = optStr("assigned_to_uid"),
    assignedToCode = optStr("assigned_to_code"),
    contactStatus = optStr("contact_status", "PENDING"),
    notes = optStr("notes"),
    proofImage = optNullableStr("proof_image"),
    verifiedByAdmin = optBoolean("verified_by_admin", false),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toWorkTarget(): WorkTarget = WorkTarget(
    id = optStr("id"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    title = optStr("title"),
    periodType = optStr("period_type", "DAILY"),
    scopeType = optStr("scope_type", "INDIVIDUAL"),
    targetValue = optLong("target_value", 10L),
    achievedValue = optLong("achieved_value", 0L),
    bonusAmount = optLong("bonus_amount", 0L),
    status = optStr("status", "ACTIVE"),
    deadlineAt = optTs("deadline_at"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toPersonalNote(): PersonalNote = PersonalNote(
    id = optStr("id"),
    userId = optStr("user_id"),
    title = optStr("title"),
    content = optStr("content"),
    checklistDone = optBoolean("checklist_done", false),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toWallet(): Wallet = Wallet(
    id = optStr("member_uid"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    availableBalance = optLong("available_balance", 0L),
    totalEarning = optLong("total_earning", 0L),
    totalWithdrawn = optLong("total_withdrawn", 0L),
    pendingWithdrawal = optLong("pending_withdrawal", 0L),
    bonusReceived = optLong("bonus_received", 0L),
    referralCommission = optLong("referral_commission", 0L),
    storyEarning = optLong("story_earning", 0L),
    penaltyDeduction = optLong("penalty_deduction", 0L),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toWalletTransaction(): WalletTransaction = WalletTransaction(
    id = optStr("id"),
    txCode = optStr("tx_code", "TX0001"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    amount = optLong("amount", 0L),
    direction = optStr("direction", "CREDIT"),
    reasonCategory = optStr("reason_category", "OTHER"),
    reasonNote = optStr("reason_note"),
    previousBalance = optLong("previous_balance", 0L),
    newBalance = optLong("new_balance", 0L),
    adminUid = optStr("admin_uid"),
    status = optStr("status", "COMPLETED"),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toWithdrawalRequest(): WithdrawalRequest = WithdrawalRequest(
    id = optStr("id"),
    requestCode = optStr("request_code", "WD0001"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    memberName = optStr("member_name"),
    amount = optLong("amount", 0L),
    payoutMethod = optStr("payout_method", "UPI"),
    upiId = optStr("upi_id"),
    bankAccountHolder = optStr("bank_account_holder"),
    bankAccountNumber = optStr("bank_account_number"),
    bankIfscCode = optStr("bank_ifsc_code"),
    status = optStr("status", "PENDING"),
    paymentProofImage = optNullableStr("payment_proof_image"),
    paymentRefId = optNullableStr("payment_ref_id"),
    adminRemarks = optNullableStr("admin_remarks"),
    paidAt = optTs("paid_at"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toAppNotification(): AppNotification = AppNotification(
    id = optStr("id"),
    memberUid = optStr("member_uid"),
    type = optStr("type", "ANNOUNCEMENT"),
    title = optStr("title"),
    body = optStr("body"),
    refId = optNullableStr("ref_id"),
    read = optBoolean("read", false),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toSupportTicket(): SupportTicket = SupportTicket(
    id = optStr("id"),
    ticketCode = optStr("ticket_code", "SUP001"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    memberName = optStr("member_name"),
    category = optStr("category"),
    description = optStr("description"),
    screenshotImage = optNullableStr("screenshot_image"),
    status = optStr("status", "OPEN"),
    adminReply = optNullableStr("admin_reply"),
    feedbackRating = optLong("feedback_rating", 0L),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toAnnouncement(): Announcement = Announcement(
    id = optStr("id"),
    title = optStr("title"),
    message = optStr("message"),
    priority = optStr("priority", "NORMAL"),
    adminUid = optStr("admin_uid"),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toAuditLog(): AuditLog = AuditLog(
    id = optStr("id"),
    actorUid = optStr("actor_uid"),
    actorName = optStr("actor_name"),
    action = optStr("action"),
    targetType = optStr("target_type"),
    targetId = optStr("target_id"),
    details = optStr("details"),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toTaskCampaign(): TaskCampaign = TaskCampaign(
    id = optStr("id"),
    campaignCode = optStr("campaign_code", "CT1001"),
    platform = optStr("platform", "INSTAGRAM"),
    category = optStr("category", "STORY_TASK"),
    title = optStr("title"),
    instructions = optStr("instructions"),
    videoUrl = optNullableStr("video_url"),
    rewardAmount = optLong("reward_amount", 0L),
    useFollowerChart = optBoolean("use_follower_chart", false),
    enabled = optBoolean("enabled", true),
    deadlineAt = optTs("deadline_at"),
    createdByUid = optStr("created_by_uid"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toTaskSubmission(): TaskSubmission = TaskSubmission(
    id = optStr("id"),
    submissionCode = optStr("submission_code", "SB1001"),
    campaignId = optStr("campaign_id"),
    campaignCode = optStr("campaign_code"),
    campaignTitle = optStr("campaign_title"),
    platform = optStr("platform", "INSTAGRAM"),
    category = optStr("category", "STORY_TASK"),
    creatorUid = optStr("creator_uid"),
    creatorCode = optStr("creator_code"),
    creatorName = optStr("creator_name"),
    submittedLink = optStr("submitted_link"),
    normalizedLink = optStr("normalized_link"),
    verifiedFollowersSnapshot = optLong("verified_followers_snapshot", 0L),
    calculatedReward = optLong("calculated_reward", 0L),
    status = optStr("status", "PENDING"),
    adminRemarks = optNullableStr("admin_remarks"),
    rejectionReason = optNullableStr("rejection_reason"),
    reviewedByUid = optNullableStr("reviewed_by_uid"),
    reviewedAt = optTs("reviewed_at"),
    claimUnlockAt = optTs("claim_unlock_at"),
    rewardClaimed = optBoolean("reward_claimed", false),
    rewardClaimedAt = optTs("reward_claimed_at"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toAiMessageAlert(): AiMessageAlert = AiMessageAlert(
    id = optStr("id"),
    sourceMessageId = optStr("source_message_id"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    memberName = optStr("member_name"),
    messagePreview = optStr("message_preview"),
    category = optStr("category", "IMPORTANT"),
    priority = optStr("priority", "MEDIUM"),
    moodSignal = optNullableStr("mood_signal"),
    aiSummary = optNullableStr("ai_summary"),
    reviewed = optBoolean("reviewed", false),
    reviewedByUid = optNullableStr("reviewed_by_uid"),
    reviewedAt = optTs("reviewed_at"),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toBossReminder(): BossReminder = BossReminder(
    id = optStr("id"),
    createdByUid = optStr("created_by_uid"),
    title = optStr("title"),
    description = optStr("description"),
    remindAt = optTs("remind_at"),
    timezone = optStr("timezone", "Asia/Kolkata").ifBlank { "Asia/Kolkata" },
    recurrence = optStr("recurrence", "NONE"),
    status = optStr("status", "PENDING"),
    sourcePrompt = optNullableStr("source_prompt"),
    linkedMemberUid = optNullableStr("linked_member_uid"),
    completedAt = optTs("completed_at"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toKnowledgeArticle(): KnowledgeArticle = KnowledgeArticle(
    id = optStr("id"),
    title = optStr("title"),
    category = optStr("category", "General"),
    content = optStr("content"),
    status = optStr("status", "DRAFT"),
    versionNumber = optInt("version_number", 1).coerceAtLeast(1),
    hasConflict = optBoolean("has_conflict", false),
    conflictNote = optNullableStr("conflict_note"),
    updatedByUid = optNullableStr("updated_by_uid"),
    updatedByName = optNullableStr("updated_by_name"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toKnowledgeVersion(): KnowledgeVersion = KnowledgeVersion(
    id = optStr("id"),
    articleId = optStr("article_id"),
    versionNumber = optInt("version_number", 1),
    title = optStr("title"),
    category = optStr("category", "General"),
    content = optStr("content"),
    status = optStr("status", "DRAFT"),
    editedByUid = optNullableStr("edited_by_uid"),
    editedByName = optNullableStr("edited_by_name"),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toAiFollowUp(): AiFollowUp = AiFollowUp(
    id = optStr("id"),
    dedupeKey = optStr("dedupe_key"),
    followupType = optStr("followup_type", "SUPPORT"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    memberName = optStr("member_name"),
    refId = optNullableStr("ref_id"),
    message = optStr("message"),
    scheduledFor = optTs("scheduled_for"),
    status = optStr("status", "SCHEDULED"),
    sentAt = optTs("sent_at"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toSuspiciousActivityAlert(): SuspiciousActivityAlert = SuspiciousActivityAlert(
    id = optStr("id"),
    dedupeKey = optStr("dedupe_key"),
    memberUid = optStr("member_uid"),
    memberCode = optStr("member_code"),
    memberName = optStr("member_name"),
    signalType = optStr("signal_type", "DUPLICATE_LINK"),
    severity = optStr("severity", "MEDIUM"),
    summary = optStr("summary"),
    evidenceJson = optStr("evidence_json"),
    status = optStr("status", "OPEN"),
    adminNotes = optNullableStr("admin_notes"),
    reviewedByUid = optNullableStr("reviewed_by_uid"),
    reviewedAt = optTs("reviewed_at"),
    createdAt = optTs("created_at"),
    updatedAt = optTs("updated_at")
)

internal fun JSONObject.toAiTelemetryLog(): AiTelemetryLog = AiTelemetryLog(
    id = optStr("id"),
    memberUid = optNullableStr("member_uid"),
    memberCode = optNullableStr("member_code"),
    featureType = optStr("feature_type", "USER_CHAT"),
    modelUsed = optStr("model_used"),
    success = optBoolean("success", true),
    escalated = optBoolean("escalated", false),
    latencyMs = optLong("latency_ms", 0L),
    detectedLanguage = optNullableStr("detected_language"),
    errorMessage = optNullableStr("error_message"),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toAiActionLog(): AiActionLog = AiActionLog(
    id = optStr("id"),
    adminUid = optStr("admin_uid"),
    adminName = optStr("admin_name"),
    commandText = optStr("command_text"),
    actionType = optStr("action_type", "READ_QUERY"),
    isSensitive = optBoolean("is_sensitive", false),
    confirmed = optBoolean("confirmed", false),
    resultSummary = optStr("result_summary"),
    createdAt = optTs("created_at")
)

internal fun JSONObject.toDailyReportSnapshot(): DailyReportSnapshot = DailyReportSnapshot(
    id = optStr("id"),
    reportDate = optStr("report_date"),
    periodLabel = optStr("period_label", "Today"),
    metricsJson = optStr("metrics_json"),
    executiveSummary = optStr("executive_summary"),
    generatedByUid = optNullableStr("generated_by_uid"),
    createdAt = optTs("created_at")
)


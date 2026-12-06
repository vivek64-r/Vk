package com.example.data.repository

import com.example.data.model.AdminUserNote
import com.example.data.model.Announcement
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.AppTimestamp
import com.example.data.model.AuditLog
import com.example.data.model.Conversation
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
    updatedAt = optTs("updated_at")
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

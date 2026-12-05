package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}

enum class MemberRole { ADMIN, MEMBER }
enum class MemberStatus { ACTIVE, PENDING, BLOCKED }
enum class TaskPriority { HIGH, MEDIUM, LOW }
enum class TaskStatus { PENDING, ACCEPTED, IN_PROGRESS, PAUSED, SUBMITTED, APPROVED, REJECTED, CANCELLED }
enum class CreatorContactStatus { PENDING, DM_SENT, REPLY_RECEIVED, INTERESTED, NOT_INTERESTED, FOLLOW_UP, DEAL_IN_PROGRESS, DEAL_COMPLETED, CANCELLED }
enum class TargetPeriod { DAILY, WEEKLY, MONTHLY, CUSTOM }
enum class TargetScope { INDIVIDUAL, TEAM }
enum class TargetStatus { ACTIVE, COMPLETED, MISSED, EXTENDED }
enum class TxDirection { CREDIT, DEBIT }
enum class TxReasonCategory { REFERRAL_COMMISSION, STORY_PAYMENT, BONUS, PENALTY, WORK_REWARD, ADMIN_ADJUSTMENT, WITHDRAWAL, REFUND, OTHER }
enum class TxStatus { COMPLETED, REVERSED }
enum class WithdrawalStatus { PENDING, APPROVED, PROCESSING, PAID, REJECTED }
enum class AttachmentType { NONE, PHOTO, SCREENSHOT, DOCUMENT }
enum class TicketStatus { OPEN, PENDING, RESOLVED }
enum class ReportStatus { OPEN, REVIEWED, DISMISSED }

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val appName: String = "yteem",
    val announcement: String = "",
    val maintenanceMode: Boolean = false,
    val allowRegistration: Boolean = true,
    val requireAdminApproval: Boolean = false,
    val allowPosting: Boolean = true,
    val minWithdrawalAmount: Long = 100L,
    val supportReplyTargetHours: Long = 2L,
    val termsSummary: String = "All community posts, tasks, creator records, and payouts follow yteem moderation and verification rules.",
    val privacySummary: String = "Your private profile, login credentials, direct support messages, wallet balance, and work history are strictly isolated.",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val memberCode: String = "YT0001",
    val fullName: String = "",
    val username: String = "",
    val email: String = "",
    val phoneNumber: String? = null,
    val instagramHandle: String? = null,
    val upiId: String? = null,
    val photoUrl: String? = null,
    val role: String = MemberRole.MEMBER.name,
    val status: String = MemberStatus.ACTIVE.name,
    val canPost: Boolean = true,
    val totalCreators: Long = 0L,
    val totalCompletedWork: Long = 0L,
    val devices: List<String> = emptyList(),
    val notifyPosts: Boolean = true,
    val notifyWork: Boolean = true,
    val notifyWallet: Boolean = true,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: MemberRole get() = enumValueOrDefault(role, MemberRole.MEMBER)
    val statusEnum: MemberStatus get() = enumValueOrDefault(status, MemberStatus.ACTIVE)
    val isAdminUser: Boolean get() = roleEnum == MemberRole.ADMIN
}

@Keep
@IgnoreExtraProperties
data class AdminUserNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val note: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateCredential(
    @DocumentId val id: String = "",
    val userId: String = "",
    val phoneNumber: String = "",
    val passwordHash: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminCredential(
    @DocumentId val id: String = "",
    val userId: String = "",
    val adminIdentifier: String = "",
    val passwordHash: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorMemberCode: String = "",
    val authorPhotoUrl: String? = null,
    val text: String = "",
    val imageUrls: List<String> = emptyList(),
    val pinned: Boolean = false,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val reportCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostLike(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorMemberCode: String = "",
    val text: String = "",
    val parentCommentId: String? = null,
    val replyToName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPost(
    @DocumentId val id: String = "",
    val postId: String = "",
    @ServerTimestamp val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostReport(
    @DocumentId val id: String = "",
    val postId: String = "",
    val postAuthorUid: String = "",
    val postSnippet: String? = null,
    val reporterUid: String = "",
    val reporterName: String = "",
    val reason: String = "",
    val status: String = ReportStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val memberUid: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val memberPhotoUrl: String? = null,
    val lastMessage: String = "",
    val lastSenderRole: String = MemberRole.MEMBER.name,
    val unreadByAdmin: Long = 0L,
    val unreadByMember: Long = 0L,
    val pinned: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val memberUid: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = MemberRole.MEMBER.name,
    val text: String = "",
    val attachmentType: String = AttachmentType.NONE.name,
    val attachmentName: String? = null,
    val attachmentData: String? = null,
    val replyToId: String? = null,
    val replyToSnippet: String? = null,
    val seen: Boolean = false,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkTask(
    @DocumentId val id: String = "",
    val taskCode: String = "WT0001",
    val title: String = "",
    val instructions: String = "",
    val assignedByUid: String = "",
    val assignedByName: String = "yteem Team",
    val assignedToUid: String = "",
    val assignedToCode: String = "",
    val assignedToName: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val status: String = TaskStatus.PENDING.name,
    val deadlineAt: Timestamp? = null,
    val attachmentData: String? = null,
    val submissionText: String? = null,
    val submissionProofs: List<String> = emptyList(),
    val submittedAt: Timestamp? = null,
    val adminRemarks: String? = null,
    val rejectionReason: String? = null,
    @get:PropertyName("isDraft") @PropertyName("isDraft") val isDraft: Boolean = false,
    @get:PropertyName("isSaved") @PropertyName("isSaved") val isSaved: Boolean = false,
    @get:PropertyName("isImportant") @PropertyName("isImportant") val isImportant: Boolean = false,
    val rewardAmount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val priorityEnum: TaskPriority get() = enumValueOrDefault(priority, TaskPriority.MEDIUM)
    val statusEnum: TaskStatus get() = enumValueOrDefault(status, TaskStatus.PENDING)
}

@Keep
@IgnoreExtraProperties
data class TaskComment(
    @DocumentId val id: String = "",
    val taskId: String = "",
    val assignedToUid: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CreatorRecord(
    @DocumentId val id: String = "",
    val creatorCode: String = "CR0001",
    val creatorName: String = "",
    val channelName: String = "",
    val channelLink: String = "",
    val category: String = "",
    val assignedToUid: String = "",
    val assignedToCode: String = "",
    val contactStatus: String = CreatorContactStatus.PENDING.name,
    val notes: String = "",
    val proofImage: String? = null,
    val verifiedByAdmin: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: CreatorContactStatus get() = enumValueOrDefault(contactStatus, CreatorContactStatus.PENDING)
}

@Keep
@IgnoreExtraProperties
data class WorkTarget(
    @DocumentId val id: String = "",
    val memberUid: String = "",
    val memberCode: String = "",
    val title: String = "",
    val periodType: String = TargetPeriod.DAILY.name,
    val scopeType: String = TargetScope.INDIVIDUAL.name,
    val targetValue: Long = 10L,
    val achievedValue: Long = 0L,
    val bonusAmount: Long = 0L,
    val status: String = TargetStatus.ACTIVE.name,
    val deadlineAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val periodEnum: TargetPeriod get() = enumValueOrDefault(periodType, TargetPeriod.DAILY)
    val statusEnum: TargetStatus get() = enumValueOrDefault(status, TargetStatus.ACTIVE)
    val percentage: Int get() = if (targetValue <= 0L) 0 else ((achievedValue * 100) / targetValue).toInt().coerceIn(0, 100)
}

@Keep
@IgnoreExtraProperties
data class PersonalNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val checklistDone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Wallet(
    @DocumentId val id: String = "",
    val memberUid: String = "",
    val memberCode: String = "",
    val availableBalance: Long = 0L,
    val totalEarning: Long = 0L,
    val totalWithdrawn: Long = 0L,
    val pendingWithdrawal: Long = 0L,
    val bonusReceived: Long = 0L,
    val referralCommission: Long = 0L,
    val storyEarning: Long = 0L,
    val penaltyDeduction: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val txCode: String = "TX0001",
    val memberUid: String = "",
    val memberCode: String = "",
    val amount: Long = 0L,
    val direction: String = TxDirection.CREDIT.name,
    val reasonCategory: String = TxReasonCategory.OTHER.name,
    val reasonNote: String = "",
    val previousBalance: Long = 0L,
    val newBalance: Long = 0L,
    val adminUid: String = "",
    val status: String = TxStatus.COMPLETED.name,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val directionEnum: TxDirection get() = enumValueOrDefault(direction, TxDirection.CREDIT)
    val categoryEnum: TxReasonCategory get() = enumValueOrDefault(reasonCategory, TxReasonCategory.OTHER)
}

@Keep
@IgnoreExtraProperties
data class WithdrawalRequest(
    @DocumentId val id: String = "",
    val requestCode: String = "WD0001",
    val memberUid: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val amount: Long = 0L,
    val upiId: String = "",
    val status: String = WithdrawalStatus.PENDING.name,
    val paymentProofImage: String? = null,
    val paymentRefId: String? = null,
    val adminRemarks: String? = null,
    val paidAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: WithdrawalStatus get() = enumValueOrDefault(status, WithdrawalStatus.PENDING)
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val memberUid: String = "",
    val type: String = "ANNOUNCEMENT",
    val title: String = "",
    val body: String = "",
    val refId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val ticketCode: String = "SUP001",
    val memberUid: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val category: String = "",
    val description: String = "",
    val screenshotImage: String? = null,
    val status: String = TicketStatus.OPEN.name,
    val adminReply: String? = null,
    val feedbackRating: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: TicketStatus get() = enumValueOrDefault(status, TicketStatus.OPEN)
}

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val priority: String = "NORMAL",
    val adminUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

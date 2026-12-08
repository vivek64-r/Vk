package com.example.data.model

import androidx.annotation.Keep
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Lightweight UTC timestamp compatible with Supabase Postgres ISO-8601 timestamptz values
 * across Android API 24+.
 */
@Keep
data class AppTimestamp(
    val seconds: Long,
    val nanoseconds: Int = 0
) : Comparable<AppTimestamp> {
    constructor(date: Date) : this(
        seconds = date.time / 1000L,
        nanoseconds = (((date.time % 1000L) + 1000L) % 1000L).toInt() * 1_000_000
    )

    fun toDate(): Date = Date(seconds * 1000L + (nanoseconds / 1_000_000L))

    fun toIsoString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(toDate())
    }

    override fun compareTo(other: AppTimestamp): Int {
        val secCmp = seconds.compareTo(other.seconds)
        return if (secCmp != 0) secCmp else nanoseconds.compareTo(other.nanoseconds)
    }

    companion object {
        private val FRACTIONAL_REGEX = Regex("\\.(\\d+)")
        private val OFFSET_COLON_REGEX = Regex("([+-]\\d{2}):(\\d{2})$")

        fun now(): AppTimestamp = AppTimestamp(Date())

        fun parseIso(raw: String?): AppTimestamp? {
            if (raw.isNullOrBlank() || raw.equals("null", ignoreCase = true)) return null
            val trimmed = raw.trim()
            // Normalize microseconds (e.g. .123456) -> milliseconds (.123) and +00:00 -> +0000
            var normalized = FRACTIONAL_REGEX.replace(trimmed) { match ->
                val digits = match.groupValues[1]
                "." + digits.take(3).padEnd(3, '0')
            }
            normalized = normalized.replace(" ", "T")
            normalized = when {
                normalized.endsWith("Z", ignoreCase = true) -> normalized.dropLast(1) + "+0000"
                OFFSET_COLON_REGEX.containsMatchIn(normalized) -> OFFSET_COLON_REGEX.replace(normalized, "$1$2")
                Regex("[+-]\\d{2}$").containsMatchIn(normalized) -> normalized + "00"
                else -> normalized + "+0000"
            }

            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                "yyyy-MM-dd'T'HH:mm:ssZ"
            )
            for (pattern in patterns) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }.parse(normalized)
                }.getOrNull()
                if (parsed != null) return AppTimestamp(parsed)
            }
            return null
        }
    }
}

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
data class AppSettings(
    val id: String = "global",
    val appName: String = "yteem",
    val announcement: String = "",
    val maintenanceMode: Boolean = false,
    val allowRegistration: Boolean = true,
    val requireAdminApproval: Boolean = false,
    val allowPosting: Boolean = true,
    val minWithdrawalAmount: Long = 100L,
    val supportReplyTargetHours: Long = 2L,
    val telegramUrl: String = "https://t.me/yteemofficial",
    val bossMeetingStartTime: String = "10:10",
    val bossMeetingEndTime: String = "16:00",
    val bossTimezone: String = "Asia/Kolkata",
    val bossMeetingDurationMins: Int = 15,
    val bossMeetingBufferMins: Int = 5,
    val bossCallsEnabled: Boolean = true,
    val globalAiEnabled: Boolean = true,
    val defaultNewUserAiEnabled: Boolean = true,
    val smartReplyEnabled: Boolean = true,
    val dailyReportTimeIst: String = "21:00",
    val alertEnabledCategories: List<String> = MessagePriorityCategory.DEFAULT_TRIGGER_CATEGORIES,
    val followupDelayHours: Int = 24,
    val referralCommissionAmount: Long = 50L,
    val updateEnabled: Boolean = false,
    val latestVersionCode: Int = 2,
    val latestVersionName: String = "2.0",
    val updateTitle: String = "Naya Update Taiyar Hai!",
    val updateNotes: String = "",
    val updateDownloadUrl: String = "",
    val liveBundleVersion: Int = 1,
    val liveUpdateEnabled: Boolean = false,
    val liveUpdateTitle: String = "Live In-App Update Taiyar Hai!",
    val liveUpdateNotes: String = "",
    val liveFeatureFlagsJson: String = "",
    val liveHomeCardsJson: String = "",
    val geminiApiKey: String = "",
    val termsSummary: String = "All community posts, tasks, creator records, and payouts follow yteem moderation and verification rules.",
    val privacySummary: String = "Your private profile, login credentials, direct support messages, wallet balance, and work history are strictly isolated.",
    val updatedAt: AppTimestamp? = null
) {
    val parsedLiveFeatureFlags: LiveFeatureFlags
        get() = LiveUpdateConfigCodec.parseFeatureFlags(liveFeatureFlagsJson)

    val parsedLiveHomeCards: List<LiveHomeCard>
        get() = LiveUpdateConfigCodec.parseHomeCards(liveHomeCardsJson)
}

object AppUpdateEvaluator {
    private val HTTPS_URL_REGEX = Regex("^https://[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(?:/[^\\s]*)?$")

    fun isValidHttpsUrl(url: String): Boolean {
        val clean = url.trim()
        return clean.length <= 600 && HTTPS_URL_REGEX.matches(clean)
    }

    fun shouldShowUpdatePopup(
        installedVersionCode: Int,
        settings: AppSettings,
        dismissedVersionCodeInSession: Int?
    ): Boolean {
        if (!settings.updateEnabled) return false
        if (settings.latestVersionCode <= installedVersionCode) return false
        if (!isValidHttpsUrl(settings.updateDownloadUrl)) return false
        if (dismissedVersionCodeInSession != null && dismissedVersionCodeInSession >= settings.latestVersionCode) {
            return false
        }
        return true
    }

    fun validateAdminReleaseConfig(
        updateEnabled: Boolean,
        versionCode: Int?,
        versionName: String,
        downloadUrl: String
    ): String? {
        if (versionCode == null || versionCode < 1) {
            return "Valid version code (1 ya usse zyada) darj karein."
        }
        if (versionName.trim().isEmpty()) {
            return "Version name (jaise 2.0) zaroori hai."
        }
        if (updateEnabled && !isValidHttpsUrl(downloadUrl)) {
            return "Live update ON karne ke liye valid https:// download link zaroori hai."
        }
        if (downloadUrl.isNotBlank() && !isValidHttpsUrl(downloadUrl)) {
            return "Download URL sirf valid https:// link hona chahiye."
        }
        return null
    }
}

@Keep
data class UserProfile(
    val id: String = "",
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
    val verifiedFollowers: Long = 0L,
    val followersVerified: Boolean = false,
    val youtubeChannelUrl: String? = null,
    val facebookProfileUrl: String? = null,
    val referredByCode: String? = null,
    val referralCount: Long = 0L,
    val devices: List<String> = emptyList(),
    val notifyPosts: Boolean = true,
    val notifyWork: Boolean = true,
    val notifyWallet: Boolean = true,
    val preferredLanguage: String = UserLanguageOption.AUTO.code,
    val adminRole: String = "MEMBER",
    val lastActiveAt: AppTimestamp? = null,
    val joinedAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val roleEnum: MemberRole get() = enumValueOrDefault(role, MemberRole.MEMBER)
    val statusEnum: MemberStatus get() = enumValueOrDefault(status, MemberStatus.ACTIVE)
    val isAdminUser: Boolean get() = roleEnum == MemberRole.ADMIN
    val adminRoleEnum: AdminRoleType get() = AdminRoleType.fromRaw(adminRole, isAdminUser)
    val preferredLanguageEnum: UserLanguageOption get() = UserLanguageOption.fromCode(preferredLanguage)
}

@Keep
data class AdminUserNote(
    val id: String = "",
    val userId: String = "",
    val note: String = "",
    val updatedByUid: String = "",
    val updatedAt: AppTimestamp? = null
)

@Keep
data class SocialPost(
    val id: String = "",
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
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class PostLike(
    val id: String = "",
    val userId: String = "",
    val memberName: String = "",
    val createdAt: AppTimestamp? = null
)

@Keep
data class PostComment(
    val id: String = "",
    val postId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorMemberCode: String = "",
    val text: String = "",
    val parentCommentId: String? = null,
    val replyToName: String? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class SavedPost(
    val id: String = "",
    val postId: String = "",
    val savedAt: AppTimestamp? = null
)

@Keep
data class PostReport(
    val id: String = "",
    val postId: String = "",
    val postAuthorUid: String = "",
    val postSnippet: String? = null,
    val reporterUid: String = "",
    val reporterName: String = "",
    val reason: String = "",
    val status: String = ReportStatus.OPEN.name,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class Conversation(
    val id: String = "",
    val memberUid: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val memberPhotoUrl: String? = null,
    val lastMessage: String = "",
    val lastSenderRole: String = MemberRole.MEMBER.name,
    val unreadByAdmin: Long = 0L,
    val unreadByMember: Long = 0L,
    val pinned: Boolean = false,
    val aiEnabled: Boolean = true,
    val aiMode: String = AiMode.AUTOMATIC.value,
    val handoffStatus: String = HandoffStatus.NONE.value,
    val aiUpdatedBy: String? = null,
    val aiUpdatedAt: AppTimestamp? = null,
    val lastAiReplyAt: AppTimestamp? = null,
    val aiGenerationNonce: Long = 0L,
    val moodSignal: String? = null,
    val conversationCategory: String? = null,
    val priorityLevel: String? = null,
    val aiShortSummary: String? = null,
    val lastAiError: String? = null,
    val updatedAt: AppTimestamp? = null
) {
    val aiModeEnum: AiMode get() = AiMode.fromRaw(aiMode)
    val handoffStatusEnum: HandoffStatus get() = HandoffStatus.fromRaw(handoffStatus)
    val isAiActive: Boolean get() = aiEnabled && aiModeEnum == AiMode.AUTOMATIC
    val requiresHumanSupport: Boolean get() = handoffStatusEnum == HandoffStatus.REQUESTED
    val moodSignalEnum: MoodSignal? get() = moodSignal?.takeIf { it.isNotBlank() }?.let { MoodSignal.fromRaw(it) }
    val categoryEnum: MessagePriorityCategory? get() = conversationCategory?.takeIf { it.isNotBlank() }?.let { MessagePriorityCategory.fromRaw(it) }
}

@Keep
data class DirectMessage(
    val id: String = "",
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
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class WorkTask(
    val id: String = "",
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
    val deadlineAt: AppTimestamp? = null,
    val attachmentData: String? = null,
    val submissionText: String? = null,
    val submissionProofs: List<String> = emptyList(),
    val submittedAt: AppTimestamp? = null,
    val adminRemarks: String? = null,
    val rejectionReason: String? = null,
    val isDraft: Boolean = false,
    val isSaved: Boolean = false,
    val isImportant: Boolean = false,
    val rewardAmount: Long = 0L,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val priorityEnum: TaskPriority get() = enumValueOrDefault(priority, TaskPriority.MEDIUM)
    val statusEnum: TaskStatus get() = enumValueOrDefault(status, TaskStatus.PENDING)
}

@Keep
data class TaskComment(
    val id: String = "",
    val taskId: String = "",
    val assignedToUid: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    val createdAt: AppTimestamp? = null
)

@Keep
data class CreatorRecord(
    val id: String = "",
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
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val statusEnum: CreatorContactStatus get() = enumValueOrDefault(contactStatus, CreatorContactStatus.PENDING)
}

@Keep
data class WorkTarget(
    val id: String = "",
    val memberUid: String = "",
    val memberCode: String = "",
    val title: String = "",
    val periodType: String = TargetPeriod.DAILY.name,
    val scopeType: String = TargetScope.INDIVIDUAL.name,
    val targetValue: Long = 10L,
    val achievedValue: Long = 0L,
    val bonusAmount: Long = 0L,
    val status: String = TargetStatus.ACTIVE.name,
    val deadlineAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val periodEnum: TargetPeriod get() = enumValueOrDefault(periodType, TargetPeriod.DAILY)
    val statusEnum: TargetStatus get() = enumValueOrDefault(status, TargetStatus.ACTIVE)
    val percentage: Int get() = if (targetValue <= 0L) 0 else ((achievedValue * 100) / targetValue).toInt().coerceIn(0, 100)
}

@Keep
data class PersonalNote(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val checklistDone: Boolean = false,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class Wallet(
    val id: String = "",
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
    val updatedAt: AppTimestamp? = null
)

@Keep
data class WalletTransaction(
    val id: String = "",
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
    val createdAt: AppTimestamp? = null
) {
    val directionEnum: TxDirection get() = enumValueOrDefault(direction, TxDirection.CREDIT)
    val categoryEnum: TxReasonCategory get() = enumValueOrDefault(reasonCategory, TxReasonCategory.OTHER)
}

enum class PayoutMethod(val displayName: String) {
    UPI("UPI"),
    BANK("Bank")
}

object PayoutDetailsValidator {
    private val UPI_REGEX = Regex("^[a-zA-Z0-9._-]{2,}@[a-zA-Z0-9.-]{2,}$")
    private val ACCOUNT_NUMBER_REGEX = Regex("^[0-9]{9,18}$")
    private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")

    fun normalizeUpiId(raw: String): String = raw.trim().lowercase()

    fun normalizeAccountNumber(raw: String): String = raw.filter { it.isDigit() }.take(18)

    fun normalizeIfscCode(raw: String): String =
        raw.uppercase().filter { it.isLetterOrDigit() }.take(11)

    fun isValidUpiId(raw: String): Boolean = UPI_REGEX.matches(normalizeUpiId(raw))

    fun isValidAccountNumber(raw: String): Boolean = ACCOUNT_NUMBER_REGEX.matches(raw.trim())

    fun isValidIfscCode(raw: String): Boolean = IFSC_REGEX.matches(raw.trim().uppercase())

    fun validateUpiId(raw: String): String? {
        val clean = normalizeUpiId(raw)
        if (clean.isBlank()) return "Enter your UPI ID (e.g. name@upi)"
        if (!UPI_REGEX.matches(clean)) return "Enter a valid UPI ID (e.g. name@upi)"
        return null
    }

    fun validateBankAccount(
        accountHolder: String,
        accountNumber: String,
        ifscCode: String
    ): String? {
        val holder = accountHolder.trim()
        val accNo = accountNumber.trim()
        val ifsc = ifscCode.trim().uppercase()
        if (holder.length < 2) return "Enter account holder name"
        if (!ACCOUNT_NUMBER_REGEX.matches(accNo)) return "Enter a valid 9-18 digit bank account number"
        if (!IFSC_REGEX.matches(ifsc)) return "Enter a valid 11-character IFSC code (e.g. SBIN0001234)"
        return null
    }

    fun maskAccountNumber(accountNumber: String): String {
        val digits = accountNumber.filter { it.isDigit() }
        return if (digits.length >= 4) "••••${digits.takeLast(4)}" else digits
    }
}

@Keep
data class WithdrawalRequest(
    val id: String = "",
    val requestCode: String = "WD0001",
    val memberUid: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val amount: Long = 0L,
    val payoutMethod: String = PayoutMethod.UPI.name,
    val upiId: String = "",
    val bankAccountHolder: String = "",
    val bankAccountNumber: String = "",
    val bankIfscCode: String = "",
    val status: String = WithdrawalStatus.PENDING.name,
    val paymentProofImage: String? = null,
    val paymentRefId: String? = null,
    val adminRemarks: String? = null,
    val paidAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val statusEnum: WithdrawalStatus get() = enumValueOrDefault(status, WithdrawalStatus.PENDING)
    val payoutMethodEnum: PayoutMethod get() = enumValueOrDefault(payoutMethod, PayoutMethod.UPI)

    fun userPayoutSummary(): String = when (payoutMethodEnum) {
        PayoutMethod.BANK -> {
            val masked = PayoutDetailsValidator.maskAccountNumber(bankAccountNumber)
            val ifsc = bankIfscCode.uppercase()
            if (masked.isNotBlank() && ifsc.isNotBlank()) "Bank · $masked · $ifsc"
            else if (masked.isNotBlank()) "Bank · $masked"
            else "Bank Transfer"
        }
        PayoutMethod.UPI -> if (upiId.isNotBlank()) "UPI · $upiId" else "UPI Payout"
    }

    fun adminPayoutDetails(): String = when (payoutMethodEnum) {
        PayoutMethod.BANK -> buildString {
            append("Bank: ")
            if (bankAccountHolder.isNotBlank()) append(bankAccountHolder).append(" · ")
            append("A/C ").append(bankAccountNumber.ifBlank { "-" })
            append(" · IFSC ").append(bankIfscCode.uppercase().ifBlank { "-" })
        }
        PayoutMethod.UPI -> "UPI: ${upiId.ifBlank { "-" }}"
    }
}

@Keep
data class AppNotification(
    val id: String = "",
    val memberUid: String = "",
    val type: String = "ANNOUNCEMENT",
    val title: String = "",
    val body: String = "",
    val refId: String? = null,
    val read: Boolean = false,
    val createdAt: AppTimestamp? = null
)

@Keep
data class SupportTicket(
    val id: String = "",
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
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val statusEnum: TicketStatus get() = enumValueOrDefault(status, TicketStatus.OPEN)
}

@Keep
data class Announcement(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val priority: String = "NORMAL",
    val adminUid: String = "",
    val createdAt: AppTimestamp? = null
)

@Keep
data class AuditLog(
    val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    val createdAt: AppTimestamp? = null
)

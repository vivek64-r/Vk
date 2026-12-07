package com.example.data.model

import androidx.annotation.Keep

enum class AdminRoleType(
    val value: String,
    val displayName: String,
    val summary: String
) {
    SUPER_ADMIN("SUPER_ADMIN", "Super Admin (Boss)", "Full control over all 15 modules, roles, payments, AI, and settings"),
    SUPPORT_ADMIN("SUPPORT_ADMIN", "Support Admin", "Chat, Boss Communication, Alerts, Follow-Ups, Users (view), and AI replies"),
    TASK_ADMIN("TASK_ADMIN", "Task Admin", "Task campaigns, creator submissions, verification, and task analytics"),
    PAYMENT_ADMIN("PAYMENT_ADMIN", "Payment Admin", "Wallet credits/debits, withdrawals, financial history, and payout reports"),
    ANALYTICS_ADMIN("ANALYTICS_ADMIN", "Analytics Admin", "Daily Reports, Business Analytics, AI Monitoring, and read-only KPIs");

    companion object {
        fun fromRaw(raw: String?, isAdmin: Boolean): AdminRoleType {
            val normalized = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.value == normalized }
                ?: if (isAdmin) SUPER_ADMIN else SUPPORT_ADMIN
        }
    }
}

enum class AdminPermission {
    VIEW_DASHBOARD,
    VIEW_USERS,
    MANAGE_USERS,
    VIEW_TASKS,
    MANAGE_TASKS,
    VIEW_FINANCE,
    MANAGE_FINANCE,
    VIEW_COMMUNICATION,
    MANAGE_COMMUNICATION,
    VIEW_AI_CONTROL,
    MANAGE_AI_CONTROL,
    VIEW_ALERTS_SECURITY,
    MANAGE_ALERTS_SECURITY,
    VIEW_REPORTS_ANALYTICS,
    MANAGE_REMINDERS,
    MANAGE_KNOWLEDGE,
    MANAGE_NOTIFICATIONS,
    MANAGE_REFERRALS,
    USE_BOSS_AI_COMMANDS,
    MANAGE_ADMIN_ROLES,
    MANAGE_SETTINGS
}

enum class ControlCenterSection(
    val title: String,
    val subtitle: String,
    val requiredPermission: AdminPermission
) {
    MAIN_DASHBOARD("Main Dashboard", "Live business snapshot, alerts & reminders", AdminPermission.VIEW_DASHBOARD),
    BOSS_AI_ASSISTANT("Boss AI & Voice", "Voice commands & AI Action Manager", AdminPermission.USE_BOSS_AI_COMMANDS),
    USER_MANAGEMENT("User Management", "360° member profiles, verification & controls", AdminPermission.VIEW_USERS),
    TASK_MANAGEMENT("Task Management", "Campaigns, submissions & approval queue", AdminPermission.VIEW_TASKS),
    EARNINGS_PAYMENTS("Earnings & Payments", "Wallets, transactions & withdrawal payouts", AdminPermission.VIEW_FINANCE),
    BOSS_COMM_CENTER("Boss Communication", "Direct chat, calls, meetings & complaints", AdminPermission.VIEW_COMMUNICATION),
    IMPORTANT_ALERTS("Important Alerts", "AI-prioritized urgent & payment messages", AdminPermission.VIEW_ALERTS_SECURITY),
    YTEAM_HELPER_CONTROL("Yteem Helper Control", "Global/user AI toggles & Knowledge Base", AdminPermission.VIEW_AI_CONTROL),
    AI_MONITORING("AI Monitoring Center", "AI performance, escalations & error logs", AdminPermission.VIEW_AI_CONTROL),
    SECURITY_CENTER("Security Center", "Suspicious activity alerts & audit trail", AdminPermission.VIEW_ALERTS_SECURITY),
    NOTIFICATION_CENTER("Notification Center", "Broadcasts, announcements & alerts", AdminPermission.MANAGE_NOTIFICATIONS),
    REFERRAL_MANAGEMENT("Referral Management", "Referral performance & commissions", AdminPermission.MANAGE_REFERRALS),
    BUSINESS_ANALYTICS("Business Analytics", "Charts, platform trends & period compare", AdminPermission.VIEW_REPORTS_ANALYTICS),
    REMINDER_CENTER("Reminder Center", "Boss personal reminders & Auto Follow-Ups", AdminPermission.MANAGE_REMINDERS),
    REPORT_CENTER("Report Center", "Daily Boss Reports, CSV export & print", AdminPermission.VIEW_REPORTS_ANALYTICS),
    ADMIN_MANAGEMENT("Admin Management", "Roles, permissions & RBAC audit log", AdminPermission.MANAGE_ADMIN_ROLES),
    PLATFORM_SETTINGS("Platform Settings", "Schedules, thresholds & system switches", AdminPermission.MANAGE_SETTINGS)
}

enum class MessagePriorityCategory(
    val value: String,
    val displayName: String,
    val defaultPriority: String
) {
    NORMAL("NORMAL", "Normal", "LOW"),
    IMPORTANT("IMPORTANT", "Important", "MEDIUM"),
    URGENT("URGENT", "Urgent", "URGENT"),
    PAYMENT_ISSUE("PAYMENT_ISSUE", "Payment Issue", "HIGH"),
    ACCOUNT_ISSUE("ACCOUNT_ISSUE", "Account Issue", "HIGH"),
    BOSS_COMMUNICATION("BOSS_COMMUNICATION", "Boss Communication", "HIGH"),
    TECHNICAL_ISSUE("TECHNICAL_ISSUE", "Technical Issue", "MEDIUM"),
    BUSINESS_PROPOSAL("BUSINESS_PROPOSAL", "Business Proposal", "HIGH"),
    COMPLAINT("COMPLAINT", "Complaint", "HIGH");

    companion object {
        val DEFAULT_TRIGGER_CATEGORIES: List<String> = listOf(
            IMPORTANT.value,
            URGENT.value,
            PAYMENT_ISSUE.value,
            ACCOUNT_ISSUE.value,
            BOSS_COMMUNICATION.value,
            BUSINESS_PROPOSAL.value,
            COMPLAINT.value
        )

        fun fromRaw(raw: String?): MessagePriorityCategory {
            val clean = raw?.trim()?.uppercase()?.replace(" ", "_").orEmpty()
            return entries.firstOrNull { it.value == clean } ?: NORMAL
        }
    }
}

enum class MoodSignal(
    val value: String,
    val adminLabel: String,
    val toneGuidance: String
) {
    SATISFIED("satisfied", "Appears Satisfied", "Warm, concise & encouraging"),
    CONFUSED("confused", "Appears Confused", "Explain step-by-step clearly"),
    FRUSTRATED("frustrated", "May Be Frustrated", "Calm tone, investigate actual record"),
    NEEDS_ASSISTANCE("needs_assistance", "Needs Assistance", "Actionable next-step guidance"),
    REPEATED_UNRESOLVED("repeated_unresolved", "Repeated Unresolved Issue", "Verify history & escalate to Boss"),
    REQUESTING_HUMAN("requesting_human", "Requesting Human Support", "Offer direct Boss handoff");

    companion object {
        fun fromRaw(raw: String?): MoodSignal {
            val clean = raw?.trim()?.lowercase()?.replace(" ", "_").orEmpty()
            return entries.firstOrNull { it.value == clean } ?: NEEDS_ASSISTANCE
        }
    }
}

enum class UserLanguageOption(
    val code: String,
    val label: String,
    val nativeLabel: String
) {
    AUTO("auto", "Auto", "Auto Detect"),
    HINDI("hi", "Hindi", "हिन्दी"),
    HINGLISH("hinglish", "Hinglish", "Hinglish"),
    ENGLISH("en", "English", "English"),
    BHOJPURI("bho", "Bhojpuri", "भोजपुरी");

    companion object {
        fun fromCode(raw: String?): UserLanguageOption {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.code == clean } ?: AUTO
        }
    }
}

enum class ReminderRecurrence(val value: String, val label: String) {
    NONE("NONE", "One-time"),
    DAILY("DAILY", "Daily"),
    WEEKLY("WEEKLY", "Weekly"),
    MONTHLY("MONTHLY", "Monthly");

    companion object {
        fun fromRaw(raw: String?): ReminderRecurrence =
            entries.firstOrNull { it.value.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class KnowledgeStatus(val value: String, val label: String) {
    DRAFT("DRAFT", "Draft"),
    PUBLISHED("PUBLISHED", "Published"),
    ARCHIVED("ARCHIVED", "Archived");

    companion object {
        fun fromRaw(raw: String?): KnowledgeStatus =
            entries.firstOrNull { it.value.equals(raw?.trim(), ignoreCase = true) } ?: DRAFT
    }
}

enum class SuspiciousReviewStatus(val value: String, val label: String) {
    OPEN("OPEN", "Needs Review"),
    UNDER_REVIEW("UNDER_REVIEW", "Under Review"),
    LEGITIMATE("LEGITIMATE", "Marked Legitimate"),
    ESCALATED("ESCALATED", "Escalated"),
    CLOSED("CLOSED", "Closed");

    companion object {
        fun fromRaw(raw: String?): SuspiciousReviewStatus =
            entries.firstOrNull { it.value.equals(raw?.trim(), ignoreCase = true) } ?: OPEN
    }
}

enum class ReportPeriodPreset(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    LAST_7_DAYS("Last 7 Days"),
    LAST_30_DAYS("Last 30 Days"),
    CUSTOM("Custom Range")
}

@Keep
data class AiMessageAlert(
    val id: String = "",
    val sourceMessageId: String = "",
    val memberUid: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val messagePreview: String = "",
    val category: String = MessagePriorityCategory.IMPORTANT.value,
    val priority: String = "MEDIUM",
    val moodSignal: String? = null,
    val aiSummary: String? = null,
    val reviewed: Boolean = false,
    val reviewedByUid: String? = null,
    val reviewedAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null
) {
    val categoryEnum: MessagePriorityCategory get() = MessagePriorityCategory.fromRaw(category)
}

@Keep
data class BossReminder(
    val id: String = "",
    val createdByUid: String = "",
    val title: String = "",
    val description: String = "",
    val remindAt: AppTimestamp? = null,
    val timezone: String = "Asia/Kolkata",
    val recurrence: String = ReminderRecurrence.NONE.value,
    val status: String = "PENDING", // PENDING, COMPLETED, SNOOZED, CANCELLED
    val sourcePrompt: String? = null,
    val linkedMemberUid: String? = null,
    val completedAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val recurrenceEnum: ReminderRecurrence get() = ReminderRecurrence.fromRaw(recurrence)
    fun isOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val due = remindAt?.toDate()?.time ?: return false
        return (status == "PENDING" || status == "SNOOZED") && due < nowMillis
    }
}

@Keep
data class KnowledgeArticle(
    val id: String = "",
    val title: String = "",
    val category: String = "General",
    val content: String = "",
    val status: String = KnowledgeStatus.DRAFT.value,
    val versionNumber: Int = 1,
    val hasConflict: Boolean = false,
    val conflictNote: String? = null,
    val updatedByUid: String? = null,
    val updatedByName: String? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val statusEnum: KnowledgeStatus get() = KnowledgeStatus.fromRaw(status)
}

@Keep
data class KnowledgeVersion(
    val id: String = "",
    val articleId: String = "",
    val versionNumber: Int = 1,
    val title: String = "",
    val category: String = "",
    val content: String = "",
    val status: String = KnowledgeStatus.DRAFT.value,
    val editedByUid: String? = null,
    val editedByName: String? = null,
    val createdAt: AppTimestamp? = null
)

@Keep
data class SmartReplySuggestion(
    val style: String, // Friendly, Professional, Short & Direct
    val text: String,
    val groundedNote: String = ""
)

@Keep
data class AiFollowUp(
    val id: String = "",
    val dedupeKey: String = "",
    val followupType: String = "SUPPORT", // SUPPORT, TASK, MEETING, WITHDRAWAL
    val memberUid: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val refId: String? = null,
    val message: String = "",
    val scheduledFor: AppTimestamp? = null,
    val status: String = "SCHEDULED", // SCHEDULED, SENT, PAUSED, RESOLVED, CANCELLED
    val sentAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class SuspiciousActivityAlert(
    val id: String = "",
    val dedupeKey: String = "",
    val memberUid: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val signalType: String = "DUPLICATE_LINK", // DUPLICATE_LINK, REPEATED_REJECTIONS, REFERRAL_ANOMALY, TRANSACTION_BURST
    val severity: String = "MEDIUM", // LOW, MEDIUM, HIGH
    val summary: String = "",
    val evidenceJson: String = "",
    val status: String = SuspiciousReviewStatus.OPEN.value,
    val adminNotes: String? = null,
    val reviewedByUid: String? = null,
    val reviewedAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val statusEnum: SuspiciousReviewStatus get() = SuspiciousReviewStatus.fromRaw(status)
}

@Keep
data class AiTelemetryLog(
    val id: String = "",
    val memberUid: String? = null,
    val memberCode: String? = null,
    val featureType: String = "USER_CHAT", // USER_CHAT, SMART_REPLY, BOSS_COMMAND, DAILY_SUMMARY, REMINDER_PARSE
    val modelUsed: String = "",
    val success: Boolean = true,
    val escalated: Boolean = false,
    val latencyMs: Long = 0L,
    val detectedLanguage: String? = null,
    val errorMessage: String? = null,
    val createdAt: AppTimestamp? = null
)

@Keep
data class AiActionLog(
    val id: String = "",
    val adminUid: String = "",
    val adminName: String = "",
    val commandText: String = "",
    val actionType: String = "READ_QUERY",
    val isSensitive: Boolean = false,
    val confirmed: Boolean = false,
    val resultSummary: String = "",
    val createdAt: AppTimestamp? = null
)

@Keep
data class DailyReportSnapshot(
    val id: String = "",
    val reportDate: String = "",
    val periodLabel: String = "Today",
    val metricsJson: String = "",
    val executiveSummary: String = "",
    val generatedByUid: String? = null,
    val createdAt: AppTimestamp? = null
)

data class PlatformPerformanceStat(
    val platform: String,
    val totalSubmissions: Int,
    val approvedCount: Int,
    val rejectedCount: Int,
    val pendingCount: Int,
    val approvedRewards: Long
)

data class DailyTrendPoint(
    val dayLabel: String,
    val submissionsCount: Int,
    val approvedRewards: Long,
    val newUsersCount: Int
)

data class PeriodAnalyticsReport(
    val periodLabel: String,
    val startMillis: Long,
    val endMillis: Long,
    // User Analytics
    val totalRegisteredUsers: Int,
    val newUsersInPeriod: Int,
    val newUsersToday: Int,
    val newUsersThisWeek: Int,
    val newUsersThisMonth: Int,
    val activeUsers: Int,
    val inactiveUsers: Int,
    val returningUsers: Int,
    // Task Analytics
    val totalSubmissionsInPeriod: Int,
    val approvedSubmissions: Int,
    val rejectedSubmissions: Int,
    val pendingSubmissions: Int,
    val waitingForAdminApproval: Int,
    val platformBreakdown: List<PlatformPerformanceStat>,
    val mostPopularCategory: String,
    // Financial Analytics
    val totalApprovedRewards: Long,
    val totalWalletCredits: Long,
    val totalWithdrawalRequests: Int,
    val pendingWithdrawals: Int,
    val pendingWithdrawalsAmount: Long,
    val completedWithdrawals: Int,
    val completedWithdrawalsAmount: Long,
    val rejectedWithdrawals: Int,
    val totalTransactionsCount: Int,
    // Communication Analytics
    val newUserMessages: Int,
    val usersRequestingBossComm: Int,
    val meetingRequests: Int,
    val confirmedMeetings: Int,
    val pendingComplaints: Int,
    val resolvedComplaints: Int,
    val pendingSuggestions: Int,
    // Trends
    val dailyTrends: List<DailyTrendPoint>
)

data class PeriodComparisonDelta(
    val currentLabel: String,
    val previousLabel: String,
    val newUsersDelta: Int,
    val submissionsDelta: Int,
    val approvedRewardsDelta: Long,
    val withdrawalsDelta: Int,
    val complaintsDelta: Int
)

data class BossAiActionProposal(
    val actionType: String, // UPDATE_GLOBAL_AI, UPDATE_MIN_WITHDRAWAL, UPDATE_ANNOUNCEMENT, SEND_BROADCAST, CREATE_REMINDER, NONE
    val title: String,
    val targetDescription: String,
    val changePreview: String,
    val isSensitive: Boolean = true,
    val paramString1: String = "",
    val paramString2: String = "",
    val paramLong1: Long = 0L,
    val paramBool1: Boolean = false
)

data class BossCommandResponse(
    val replyText: String,
    val spokenText: String,
    val highlights: List<String> = emptyList(),
    val actionProposal: BossAiActionProposal? = null,
    val modelUsed: String = "",
    val latencyMs: Long = 0L
)

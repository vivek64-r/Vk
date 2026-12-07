package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure role-based permission matrix mirroring server-side yteem_admin_has_permission().
 */
object AdminRbacPolicy {
    fun permissionsFor(role: AdminRoleType): Set<AdminPermission> = when (role) {
        AdminRoleType.SUPER_ADMIN -> AdminPermission.entries.toSet()
        AdminRoleType.SUPPORT_ADMIN -> setOf(
            AdminPermission.VIEW_DASHBOARD,
            AdminPermission.VIEW_USERS,
            AdminPermission.VIEW_COMMUNICATION,
            AdminPermission.MANAGE_COMMUNICATION,
            AdminPermission.VIEW_AI_CONTROL,
            AdminPermission.MANAGE_AI_CONTROL,
            AdminPermission.VIEW_ALERTS_SECURITY,
            AdminPermission.MANAGE_ALERTS_SECURITY,
            AdminPermission.MANAGE_REMINDERS,
            AdminPermission.MANAGE_KNOWLEDGE,
            AdminPermission.USE_BOSS_AI_COMMANDS
        )
        AdminRoleType.TASK_ADMIN -> setOf(
            AdminPermission.VIEW_DASHBOARD,
            AdminPermission.VIEW_USERS,
            AdminPermission.VIEW_TASKS,
            AdminPermission.MANAGE_TASKS,
            AdminPermission.VIEW_REPORTS_ANALYTICS,
            AdminPermission.MANAGE_REMINDERS,
            AdminPermission.USE_BOSS_AI_COMMANDS
        )
        AdminRoleType.PAYMENT_ADMIN -> setOf(
            AdminPermission.VIEW_DASHBOARD,
            AdminPermission.VIEW_USERS,
            AdminPermission.VIEW_FINANCE,
            AdminPermission.MANAGE_FINANCE,
            AdminPermission.VIEW_REPORTS_ANALYTICS,
            AdminPermission.MANAGE_REFERRALS,
            AdminPermission.MANAGE_REMINDERS,
            AdminPermission.USE_BOSS_AI_COMMANDS
        )
        AdminRoleType.ANALYTICS_ADMIN -> setOf(
            AdminPermission.VIEW_DASHBOARD,
            AdminPermission.VIEW_USERS,
            AdminPermission.VIEW_TASKS,
            AdminPermission.VIEW_AI_CONTROL,
            AdminPermission.VIEW_REPORTS_ANALYTICS,
            AdminPermission.MANAGE_REMINDERS,
            AdminPermission.USE_BOSS_AI_COMMANDS
        )
    }

    fun hasPermission(user: UserProfile?, permission: AdminPermission): Boolean {
        if (user == null || !user.isAdminUser) return false
        return permission in permissionsFor(user.adminRoleEnum)
    }

    fun accessibleSections(user: UserProfile?): List<ControlCenterSection> {
        if (user == null || !user.isAdminUser) return emptyList()
        val perms = permissionsFor(user.adminRoleEnum)
        return ControlCenterSection.entries.filter { it.requiredPermission in perms }
    }
}

/**
 * Pure real-data analytics engine for Feature 1 (Boss Daily Report) and Business Analytics.
 * Uses only actual records — never generates fake or imaginary numbers.
 */
object DailyReportEngine {
    private val IST_TZ: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun rangeForPreset(
        preset: ReportPeriodPreset,
        nowMillis: Long = System.currentTimeMillis(),
        customStartMillis: Long? = null,
        customEndMillis: Long? = null
    ): Pair<Long, Long> {
        val cal = Calendar.getInstance(IST_TZ).apply { timeInMillis = nowMillis }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfToday = cal.timeInMillis
        val endOfToday = startOfToday + DAY_MS - 1L

        return when (preset) {
            ReportPeriodPreset.TODAY -> startOfToday to endOfToday
            ReportPeriodPreset.YESTERDAY -> (startOfToday - DAY_MS) to (startOfToday - 1L)
            ReportPeriodPreset.LAST_7_DAYS -> (startOfToday - 6L * DAY_MS) to endOfToday
            ReportPeriodPreset.LAST_30_DAYS -> (startOfToday - 29L * DAY_MS) to endOfToday
            ReportPeriodPreset.CUSTOM -> {
                val s = customStartMillis ?: (startOfToday - 6L * DAY_MS)
                val e = customEndMillis ?: endOfToday
                if (s <= e) s to e else e to s
            }
        }
    }

    fun previousRangeFor(startMillis: Long, endMillis: Long): Pair<Long, Long> {
        val span = (endMillis - startMillis).coerceAtLeast(DAY_MS - 1L) + 1L
        return (startMillis - span) to (startMillis - 1L)
    }

    fun computeReport(
        periodLabel: String,
        startMillis: Long,
        endMillis: Long,
        users: List<UserProfile>,
        submissions: List<TaskSubmission>,
        transactions: List<WalletTransaction>,
        withdrawals: List<WithdrawalRequest>,
        bossRequests: List<BossRequest>,
        conversations: List<Conversation>,
        nowMillis: Long = System.currentTimeMillis()
    ): PeriodAnalyticsReport {
        val (todayStart, todayEnd) = rangeForPreset(ReportPeriodPreset.TODAY, nowMillis)
        val (weekStart, _) = rangeForPreset(ReportPeriodPreset.LAST_7_DAYS, nowMillis)
        val (monthStart, _) = rangeForPreset(ReportPeriodPreset.LAST_30_DAYS, nowMillis)

        val membersOnly = users.filter { !it.isAdminUser }
        val newUsersInPeriod = membersOnly.count { it.joinedAt.inRange(startMillis, endMillis) }
        val newUsersToday = membersOnly.count { it.joinedAt.inRange(todayStart, todayEnd) }
        val newUsersWeek = membersOnly.count { it.joinedAt.inRange(weekStart, todayEnd) }
        val newUsersMonth = membersOnly.count { it.joinedAt.inRange(monthStart, todayEnd) }

        val activeCutoff = nowMillis - 7L * DAY_MS
        val activeUserIds = mutableSetOf<String>()
        membersOnly.forEach { u ->
            val lastAct = u.lastActiveAt?.toDate()?.time ?: u.updatedAt?.toDate()?.time ?: 0L
            if (lastAct >= activeCutoff && u.statusEnum == MemberStatus.ACTIVE) {
                activeUserIds += u.uid
            }
        }
        submissions.forEach { s ->
            if ((s.createdAt?.toDate()?.time ?: 0L) >= activeCutoff) activeUserIds += s.creatorUid
        }
        conversations.forEach { c ->
            if ((c.updatedAt?.toDate()?.time ?: 0L) >= activeCutoff) activeUserIds += c.memberUid
        }

        val activeUsersCount = membersOnly.count { it.uid in activeUserIds }
        val inactiveUsersCount = (membersOnly.size - activeUsersCount).coerceAtLeast(0)
        val returningUsersCount = membersOnly.count { u ->
            val joined = u.joinedAt?.toDate()?.time ?: Long.MAX_VALUE
            u.uid in activeUserIds && joined < startMillis
        }

        // Task Analytics
        val periodSubs = submissions.filter { it.createdAt.inRange(startMillis, endMillis) }
        val approvedSubs = periodSubs.filter { it.statusEnum == SubmissionStatus.APPROVED }
        val rejectedSubs = periodSubs.filter { it.statusEnum == SubmissionStatus.REJECTED }
        val pendingSubs = periodSubs.filter { it.statusEnum == SubmissionStatus.PENDING }
        val totalWaitingApproval = submissions.count { it.statusEnum == SubmissionStatus.PENDING }

        val platformBreakdown = periodSubs
            .groupBy { it.platform.ifBlank { "OTHER" }.uppercase() }
            .map { (platform, list) ->
                PlatformPerformanceStat(
                    platform = platform,
                    totalSubmissions = list.size,
                    approvedCount = list.count { it.statusEnum == SubmissionStatus.APPROVED },
                    rejectedCount = list.count { it.statusEnum == SubmissionStatus.REJECTED },
                    pendingCount = list.count { it.statusEnum == SubmissionStatus.PENDING },
                    approvedRewards = list.filter { it.statusEnum == SubmissionStatus.APPROVED }.sumOf { it.calculatedReward }
                )
            }
            .sortedByDescending { it.totalSubmissions }

        val mostPopularCategory = periodSubs
            .groupingBy { it.category.ifBlank { "GENERAL" } }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?.replace('_', ' ')
            ?: "No submissions yet"

        // Financial Analytics
        val totalApprovedRewards = approvedSubs.sumOf { it.calculatedReward }
        val periodTx = transactions.filter { it.createdAt.inRange(startMillis, endMillis) }
        val totalWalletCredits = periodTx
            .filter { it.directionEnum == TxDirection.CREDIT && it.status.equals("COMPLETED", true) }
            .sumOf { it.amount }

        val periodWithdrawals = withdrawals.filter { it.createdAt.inRange(startMillis, endMillis) }
        val pendingWd = periodWithdrawals.filter {
            it.statusEnum == WithdrawalStatus.PENDING ||
                it.statusEnum == WithdrawalStatus.APPROVED ||
                it.statusEnum == WithdrawalStatus.PROCESSING
        }
        val completedWd = periodWithdrawals.filter { it.statusEnum == WithdrawalStatus.PAID }
        val rejectedWd = periodWithdrawals.filter { it.statusEnum == WithdrawalStatus.REJECTED }

        // Communication Analytics
        val newUserMessages = conversations.count {
            it.updatedAt.inRange(startMillis, endMillis) && it.lastSenderRole.equals("MEMBER", true)
        }
        val periodBossReqs = bossRequests.filter { it.createdAt.inRange(startMillis, endMillis) }
        val usersRequestingBossComm = conversations.count { it.requiresHumanSupport } +
            periodBossReqs.count {
                it.typeEnum == BossRequestType.DIRECT_CHAT || it.typeEnum == BossRequestType.VOICE_CALL
            }
        val meetingRequests = periodBossReqs.count { it.typeEnum == BossRequestType.MEETING }
        val confirmedMeetings = periodBossReqs.count {
            it.typeEnum == BossRequestType.MEETING && it.statusEnum == BossRequestStatus.CONFIRMED
        }
        val pendingComplaints = bossRequests.count {
            it.typeEnum == BossRequestType.COMPLAINT &&
                it.statusEnum !in setOf(BossRequestStatus.RESOLVED, BossRequestStatus.COMPLETED, BossRequestStatus.REJECTED, BossRequestStatus.CANCELLED)
        }
        val resolvedComplaints = periodBossReqs.count {
            it.typeEnum == BossRequestType.COMPLAINT &&
                it.statusEnum in setOf(BossRequestStatus.RESOLVED, BossRequestStatus.COMPLETED)
        }
        val pendingSuggestions = bossRequests.count {
            it.typeEnum == BossRequestType.SUGGESTION &&
                it.statusEnum !in setOf(BossRequestStatus.IMPLEMENTED, BossRequestStatus.RESOLVED, BossRequestStatus.REJECTED, BossRequestStatus.CANCELLED)
        }

        // Daily Trends (last 7 days ending at endMillis)
        val trendFmt = SimpleDateFormat("dd MMM", Locale.ENGLISH).apply { timeZone = IST_TZ }
        val trendCal = Calendar.getInstance(IST_TZ).apply {
            timeInMillis = endMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endDayStart = trendCal.timeInMillis
        val dailyTrends = (6 downTo 0).map { daysAgo ->
            val dStart = endDayStart - daysAgo * DAY_MS
            val dEnd = dStart + DAY_MS - 1L
            val daySubs = submissions.filter { it.createdAt.inRange(dStart, dEnd) }
            DailyTrendPoint(
                dayLabel = trendFmt.format(Date(dStart)),
                submissionsCount = daySubs.size,
                approvedRewards = daySubs.filter { it.statusEnum == SubmissionStatus.APPROVED }.sumOf { it.calculatedReward },
                newUsersCount = membersOnly.count { it.joinedAt.inRange(dStart, dEnd) }
            )
        }

        return PeriodAnalyticsReport(
            periodLabel = periodLabel,
            startMillis = startMillis,
            endMillis = endMillis,
            totalRegisteredUsers = membersOnly.size,
            newUsersInPeriod = newUsersInPeriod,
            newUsersToday = newUsersToday,
            newUsersThisWeek = newUsersWeek,
            newUsersThisMonth = newUsersMonth,
            activeUsers = activeUsersCount,
            inactiveUsers = inactiveUsersCount,
            returningUsers = returningUsersCount,
            totalSubmissionsInPeriod = periodSubs.size,
            approvedSubmissions = approvedSubs.size,
            rejectedSubmissions = rejectedSubs.size,
            pendingSubmissions = pendingSubs.size,
            waitingForAdminApproval = totalWaitingApproval,
            platformBreakdown = platformBreakdown,
            mostPopularCategory = mostPopularCategory,
            totalApprovedRewards = totalApprovedRewards,
            totalWalletCredits = totalWalletCredits,
            totalWithdrawalRequests = periodWithdrawals.size,
            pendingWithdrawals = pendingWd.size,
            pendingWithdrawalsAmount = pendingWd.sumOf { it.amount },
            completedWithdrawals = completedWd.size,
            completedWithdrawalsAmount = completedWd.sumOf { it.amount },
            rejectedWithdrawals = rejectedWd.size,
            totalTransactionsCount = periodTx.size,
            newUserMessages = newUserMessages,
            usersRequestingBossComm = usersRequestingBossComm,
            meetingRequests = meetingRequests,
            confirmedMeetings = confirmedMeetings,
            pendingComplaints = pendingComplaints,
            resolvedComplaints = resolvedComplaints,
            pendingSuggestions = pendingSuggestions,
            dailyTrends = dailyTrends
        )
    }

    fun comparePeriods(
        current: PeriodAnalyticsReport,
        previous: PeriodAnalyticsReport
    ): PeriodComparisonDelta = PeriodComparisonDelta(
        currentLabel = current.periodLabel,
        previousLabel = previous.periodLabel,
        newUsersDelta = current.newUsersInPeriod - previous.newUsersInPeriod,
        submissionsDelta = current.totalSubmissionsInPeriod - previous.totalSubmissionsInPeriod,
        approvedRewardsDelta = current.totalApprovedRewards - previous.totalApprovedRewards,
        withdrawalsDelta = current.totalWithdrawalRequests - previous.totalWithdrawalRequests,
        complaintsDelta = current.pendingComplaints - previous.pendingComplaints
    )

    fun toCsv(report: PeriodAnalyticsReport, comparison: PeriodComparisonDelta? = null): String {
        val sb = StringBuilder()
        sb.appendLine("Section,Metric,Value")
        fun row(section: String, metric: String, value: Any) {
            sb.append(csvEscape(section)).append(',')
                .append(csvEscape(metric)).append(',')
                .append(csvEscape(value.toString())).append('\n')
        }
        row("Summary", "Period", report.periodLabel)
        row("Users", "Total Registered Users", report.totalRegisteredUsers)
        row("Users", "New Users in Period", report.newUsersInPeriod)
        row("Users", "New Users Today", report.newUsersToday)
        row("Users", "New Users This Week", report.newUsersThisWeek)
        row("Users", "New Users This Month", report.newUsersThisMonth)
        row("Users", "Active Users (7d)", report.activeUsers)
        row("Users", "Inactive Users", report.inactiveUsers)
        row("Users", "Returning Users", report.returningUsers)

        row("Tasks", "Submitted in Period", report.totalSubmissionsInPeriod)
        row("Tasks", "Approved Submissions", report.approvedSubmissions)
        row("Tasks", "Rejected Submissions", report.rejectedSubmissions)
        row("Tasks", "Pending Submissions (Period)", report.pendingSubmissions)
        row("Tasks", "Total Waiting Admin Approval", report.waitingForAdminApproval)
        row("Tasks", "Most Popular Category", report.mostPopularCategory)
        report.platformBreakdown.forEach { p ->
            row("Platform", "${p.platform} (Total/Approved/Rejected)", "${p.totalSubmissions}/${p.approvedCount}/${p.rejectedCount} (Rs.${p.approvedRewards})")
        }

        row("Finance", "Approved Rewards (INR)", report.totalApprovedRewards)
        row("Finance", "Wallet Credits (INR)", report.totalWalletCredits)
        row("Finance", "Total Withdrawal Requests", report.totalWithdrawalRequests)
        row("Finance", "Pending Withdrawals", "${report.pendingWithdrawals} (Rs.${report.pendingWithdrawalsAmount})")
        row("Finance", "Completed Withdrawals", "${report.completedWithdrawals} (Rs.${report.completedWithdrawalsAmount})")
        row("Finance", "Rejected Withdrawals", report.rejectedWithdrawals)
        row("Finance", "Transactions Count", report.totalTransactionsCount)

        row("Communication", "Active User Threads", report.newUserMessages)
        row("Communication", "Boss Communication Requests", report.usersRequestingBossComm)
        row("Communication", "Meeting Requests", report.meetingRequests)
        row("Communication", "Confirmed Meetings", report.confirmedMeetings)
        row("Communication", "Pending Complaints", report.pendingComplaints)
        row("Communication", "Resolved Complaints", report.resolvedComplaints)
        row("Communication", "Pending Suggestions", report.pendingSuggestions)

        if (comparison != null) {
            row("Comparison", "vs Previous Period", comparison.previousLabel)
            row("Comparison", "New Users Change", comparison.newUsersDelta)
            row("Comparison", "Submissions Change", comparison.submissionsDelta)
            row("Comparison", "Approved Rewards Change (INR)", comparison.approvedRewardsDelta)
        }
        return sb.toString()
    }

    fun toPrintableHtml(report: PeriodAnalyticsReport, executiveSummary: String = ""): String {
        val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a 'IST'", Locale.ENGLISH).apply { timeZone = IST_TZ }
        val generatedAt = dateFmt.format(Date())
        fun esc(s: String) = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        val platformRows = report.platformBreakdown.joinToString("") { p ->
            "<tr><td>${esc(p.platform)}</td><td>${p.totalSubmissions}</td><td>${p.approvedCount}</td><td>${p.rejectedCount}</td><td>₹${p.approvedRewards}</td></tr>"
        }.ifBlank { "<tr><td colspan='5'>No platform submissions in this period</td></tr>" }

        val summaryBlock = if (executiveSummary.isNotBlank()) {
            "<div class='summary'><h3>Executive Summary</h3><p>${esc(executiveSummary).replace("\n", "<br/>")}</p></div>"
        } else ""

        return """
            <!DOCTYPE html>
            <html>
            <head>
            <meta charset="utf-8"/>
            <style>
              body { font-family: sans-serif; color: #1A1C1E; padding: 20px; }
              h1 { color: #2E5BFF; margin-bottom: 4px; }
              .meta { color: #5C6370; font-size: 12px; margin-bottom: 16px; }
              .summary { background: #F0F4FF; padding: 12px; border-radius: 8px; margin-bottom: 16px; }
              table { width: 100%; border-collapse: collapse; margin-bottom: 16px; font-size: 13px; }
              th, td { border: 1px solid #DDE2EA; padding: 8px; text-align: left; }
              th { background: #F5F7FA; }
              h2 { font-size: 15px; margin: 16px 0 6px; color: #24292F; }
            </style>
            </head>
            <body>
              <h1>Yteem Boss Business Report</h1>
              <div class="meta">Period: ${esc(report.periodLabel)} &middot; Generated: ${esc(generatedAt)}</div>
              $summaryBlock
              <h2>User Analytics</h2>
              <table>
                <tr><th>Total Registered</th><th>New (Period)</th><th>Active (7d)</th><th>Inactive</th><th>Returning</th></tr>
                <tr><td>${report.totalRegisteredUsers}</td><td>${report.newUsersInPeriod}</td><td>${report.activeUsers}</td><td>${report.inactiveUsers}</td><td>${report.returningUsers}</td></tr>
              </table>
              <h2>Task Analytics</h2>
              <table>
                <tr><th>Submitted</th><th>Approved</th><th>Rejected</th><th>Pending</th><th>Waiting Approval</th><th>Top Category</th></tr>
                <tr><td>${report.totalSubmissionsInPeriod}</td><td>${report.approvedSubmissions}</td><td>${report.rejectedSubmissions}</td><td>${report.pendingSubmissions}</td><td>${report.waitingForAdminApproval}</td><td>${esc(report.mostPopularCategory)}</td></tr>
              </table>
              <h2>Platform Performance</h2>
              <table>
                <tr><th>Platform</th><th>Total</th><th>Approved</th><th>Rejected</th><th>Approved Rewards</th></tr>
                $platformRows
              </table>
              <h2>Financial Analytics</h2>
              <table>
                <tr><th>Approved Rewards</th><th>Wallet Credits</th><th>Pending Withdrawals</th><th>Completed Payouts</th><th>Rejected Withdrawals</th></tr>
                <tr><td>₹${report.totalApprovedRewards}</td><td>₹${report.totalWalletCredits}</td><td>${report.pendingWithdrawals} (₹${report.pendingWithdrawalsAmount})</td><td>${report.completedWithdrawals} (₹${report.completedWithdrawalsAmount})</td><td>${report.rejectedWithdrawals}</td></tr>
              </table>
              <h2>Communication Analytics</h2>
              <table>
                <tr><th>Active Member Threads</th><th>Boss Comm Requests</th><th>Meetings (Confirmed/Total)</th><th>Pending Complaints</th><th>Resolved Complaints</th><th>Pending Suggestions</th></tr>
                <tr><td>${report.newUserMessages}</td><td>${report.usersRequestingBossComm}</td><td>${report.confirmedMeetings}/${report.meetingRequests}</td><td>${report.pendingComplaints}</td><td>${report.resolvedComplaints}</td><td>${report.pendingSuggestions}</td></tr>
              </table>
            </body>
            </html>
        """.trimIndent()
    }

    internal fun csvEscape(raw: String): String {
        val safe = raw.replace("\r", " ").replace("\n", " ")
        return if (safe.contains(',') || safe.contains('"')) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else safe
    }

    private fun AppTimestamp?.inRange(startMillis: Long, endMillis: Long): Boolean {
        val ms = this?.toDate()?.time ?: return false
        return ms in startMillis..endMillis
    }
}

/**
 * Pure advisory suspicious-activity scanner (Feature 9).
 * Strictly generates review alerts ONLY — NEVER bans, freezes, or rejects automatically.
 */
data class SuspiciousCandidate(
    val dedupeKey: String,
    val memberUid: String,
    val signalType: String,
    val severity: String,
    val summary: String,
    val evidenceJson: String
)

object SuspiciousPatternScanner {
    fun scan(
        users: List<UserProfile>,
        submissions: List<TaskSubmission>,
        withdrawals: List<WithdrawalRequest>,
        transactions: List<WalletTransaction>
    ): List<SuspiciousCandidate> {
        val alerts = mutableListOf<SuspiciousCandidate>()
        val usersByUid = users.associateBy { it.uid }

        // 1. Duplicate normalized submission links across accounts or repeated by same user
        val subsByLink = submissions
            .filter { it.normalizedLink.isNotBlank() }
            .groupBy { it.normalizedLink.trim().lowercase() }
        subsByLink.forEach { (normLink, list) ->
            if (list.size >= 2) {
                val distinctUsers = list.map { it.creatorUid }.distinct()
                val primary = list.maxByOrNull { it.createdAt?.toDate()?.time ?: 0L } ?: list.first()
                val severity = if (distinctUsers.size >= 2) "HIGH" else "MEDIUM"
                val desc = if (distinctUsers.size >= 2) {
                    "Same link submitted across ${distinctUsers.size} accounts (${list.size} times). Advisory review recommended."
                } else {
                    "User submitted the same link ${list.size} times. Verify whether accidental re-submission."
                }
                alerts += SuspiciousCandidate(
                    dedupeKey = "DUP_LINK:${primary.creatorUid}:${normLink.hashCode()}",
                    memberUid = primary.creatorUid,
                    signalType = "DUPLICATE_LINK",
                    severity = severity,
                    summary = desc,
                    evidenceJson = "{\"link\":\"${normLink.take(120)}\",\"count\":${list.size},\"accounts\":${distinctUsers.size}}"
                )
            }
        }

        // 2. Repeated rejected / invalid submissions (>= 3 rejections)
        submissions
            .filter { it.statusEnum == SubmissionStatus.REJECTED }
            .groupBy { it.creatorUid }
            .forEach { (uid, rejectedList) ->
                if (rejectedList.size >= 3) {
                    alerts += SuspiciousCandidate(
                        dedupeKey = "REP_REJ:$uid:${rejectedList.size / 3}",
                        memberUid = uid,
                        signalType = "REPEATED_REJECTIONS",
                        severity = if (rejectedList.size >= 6) "HIGH" else "MEDIUM",
                        summary = "${rejectedList.size} rejected task submissions detected. Advisory check for invalid links or guidance needed.",
                        evidenceJson = "{\"rejected_count\":${rejectedList.size}}"
                    )
                }
            }

        // 3. Unusual referral patterns (self-referral code match or rapid referral spike >= 10)
        val membersByCode = users.associateBy { it.memberCode.uppercase() }
        users.filter { !it.isAdminUser }.forEach { u ->
            val ref = u.referredByCode?.trim()?.uppercase().orEmpty()
            if (ref.isNotBlank() && ref == u.memberCode.uppercase()) {
                alerts += SuspiciousCandidate(
                    dedupeKey = "SELF_REF:${u.uid}",
                    memberUid = u.uid,
                    signalType = "REFERRAL_ANOMALY",
                    severity = "HIGH",
                    summary = "Self-referral code match detected (${u.memberCode}). Manual verification recommended.",
                    evidenceJson = "{\"member_code\":\"${u.memberCode}\"}"
                )
            }
            if (u.referralCount >= 10L) {
                val referredUsers = users.filter { it.referredByCode.equals(u.memberCode, true) }
                val inactiveRefRatio = if (referredUsers.isNotEmpty()) {
                    referredUsers.count { it.totalCompletedWork == 0L }.toDouble() / referredUsers.size
                } else 0.0
                if (referredUsers.size >= 5 && inactiveRefRatio >= 0.8) {
                    alerts += SuspiciousCandidate(
                        dedupeKey = "REF_INACTIVE:${u.uid}:${referredUsers.size / 5}",
                        memberUid = u.uid,
                        signalType = "REFERRAL_ANOMALY",
                        severity = "MEDIUM",
                        summary = "High referral volume (${u.referralCount}) with ${(inactiveRefRatio * 100).toInt()}% zero-task referrals. Advisory review only.",
                        evidenceJson = "{\"referrals\":${u.referralCount},\"zero_work_pct\":${(inactiveRefRatio * 100).toInt()}}"
                    )
                }
            }
        }

        // 4. Repeated abnormal withdrawal/transaction bursts (>= 4 withdrawals in 48h)
        val windowMs = 48L * 60L * 60L * 1000L
        withdrawals.groupBy { it.memberUid }.forEach { (uid, list) ->
            if (list.size >= 4 && uid in usersByUid) {
                val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                val newest = sorted.first().createdAt?.toDate()?.time ?: 0L
                val recentCount = sorted.count { newest - (it.createdAt?.toDate()?.time ?: 0L) <= windowMs }
                if (recentCount >= 4) {
                    alerts += SuspiciousCandidate(
                        dedupeKey = "WD_BURST:$uid:${recentCount / 2}",
                        memberUid = uid,
                        signalType = "TRANSACTION_BURST",
                        severity = "MEDIUM",
                        summary = "$recentCount withdrawal requests within 48 hours. Advisory check before payout.",
                        evidenceJson = "{\"recent_withdrawals\":$recentCount}"
                    )
                }
            }
        }

        // Also detect high-frequency debit/credit bursts (>= 12 transactions in 24h)
        val dayMs = 24L * 60L * 60L * 1000L
        transactions.groupBy { it.memberUid }.forEach { (uid, list) ->
            if (list.size >= 12 && uid in usersByUid) {
                val newest = list.maxOf { it.createdAt?.toDate()?.time ?: 0L }
                val burst = list.count { newest - (it.createdAt?.toDate()?.time ?: 0L) <= dayMs }
                if (burst >= 12) {
                    alerts += SuspiciousCandidate(
                        dedupeKey = "TX_BURST:$uid:${burst / 6}",
                        memberUid = uid,
                        signalType = "TRANSACTION_BURST",
                        severity = "LOW",
                        summary = "$burst wallet transactions in 24 hours. Review ledger for accuracy.",
                        evidenceJson = "{\"tx_24h\":$burst}"
                    )
                }
            }
        }

        return alerts.distinctBy { it.dedupeKey }
    }
}

/**
 * Pure Automatic Follow-Up evaluator (Feature 8).
 * Generates deduped follow-up candidates & identifies already-resolved items to auto-close.
 */
data class FollowUpCandidate(
    val dedupeKey: String,
    val followupType: String,
    val memberUid: String,
    val refId: String,
    val message: String,
    val scheduledForMillis: Long
)

object AutoFollowUpEvaluator {
    fun evaluateCandidates(
        bossRequests: List<BossRequest>,
        submissions: List<TaskSubmission>,
        withdrawals: List<WithdrawalRequest>,
        delayHours: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): List<FollowUpCandidate> {
        val delayMs = delayHours.coerceIn(1, 168) * 3_600_000L
        val candidates = mutableListOf<FollowUpCandidate>()

        // 1. Support / Complaint / Help requests still open past delay
        bossRequests.forEach { req ->
            val created = req.createdAt?.toDate()?.time ?: return@forEach
            val isClosed = req.statusEnum in setOf(
                BossRequestStatus.RESOLVED,
                BossRequestStatus.COMPLETED,
                BossRequestStatus.REJECTED,
                BossRequestStatus.DECLINED,
                BossRequestStatus.IMPLEMENTED,
                BossRequestStatus.CANCELLED
            )
            if (!isClosed && req.typeEnum == BossRequestType.MEETING && req.statusEnum == BossRequestStatus.CONFIRMED) {
                val startMs = req.scheduledStartAt?.toDate()?.time ?: 0L
                if (startMs > nowMillis && startMs - nowMillis <= 24L * 3_600_000L) {
                    candidates += FollowUpCandidate(
                        dedupeKey = "FU_MEETING:${req.id}",
                        followupType = "MEETING",
                        memberUid = req.memberUid,
                        refId = req.id,
                        message = "Reminder: Your confirmed meeting (${req.requestCode}) with Boss is coming up soon.",
                        scheduledForMillis = (startMs - 3_600_000L).coerceAtLeast(nowMillis)
                    )
                }
            } else if (!isClosed && nowMillis - created >= delayMs) {
                candidates += FollowUpCandidate(
                    dedupeKey = "FU_SUPPORT:${req.id}",
                    followupType = "SUPPORT",
                    memberUid = req.memberUid,
                    refId = req.id,
                    message = "Update on ${req.requestCode}: We are reviewing your ${req.typeEnum.displayName.lowercase()} and will reply shortly.",
                    scheduledForMillis = nowMillis
                )
            }
        }

        // 2. Pending task submissions older than delay
        submissions.filter { it.statusEnum == SubmissionStatus.PENDING }.forEach { sub ->
            val created = sub.createdAt?.toDate()?.time ?: return@forEach
            if (nowMillis - created >= delayMs) {
                candidates += FollowUpCandidate(
                    dedupeKey = "FU_TASK:${sub.id}",
                    followupType = "TASK",
                    memberUid = sub.creatorUid,
                    refId = sub.id,
                    message = "Your submission ${sub.submissionCode} (${sub.campaignTitle}) is in the Admin review queue.",
                    scheduledForMillis = nowMillis
                )
            }
        }

        // 3. Pending withdrawals older than delay
        withdrawals.filter {
            it.statusEnum == WithdrawalStatus.PENDING || it.statusEnum == WithdrawalStatus.PROCESSING
        }.forEach { wd ->
            val created = wd.createdAt?.toDate()?.time ?: return@forEach
            if (nowMillis - created >= delayMs) {
                candidates += FollowUpCandidate(
                    dedupeKey = "FU_WITHDRAWAL:${wd.id}",
                    followupType = "WITHDRAWAL",
                    memberUid = wd.memberUid,
                    refId = wd.id,
                    message = "Your withdrawal ${wd.requestCode} (₹${wd.amount}) is still under verification. We'll notify you once processed.",
                    scheduledForMillis = nowMillis
                )
            }
        }

        return candidates.distinctBy { it.dedupeKey }
    }

    fun findResolvedFollowUpIds(
        existingFollowUps: List<AiFollowUp>,
        bossRequests: List<BossRequest>,
        submissions: List<TaskSubmission>,
        withdrawals: List<WithdrawalRequest>
    ): List<String> {
        val closedReqIds = bossRequests.filter {
            it.statusEnum in setOf(
                BossRequestStatus.RESOLVED, BossRequestStatus.COMPLETED,
                BossRequestStatus.REJECTED, BossRequestStatus.DECLINED,
                BossRequestStatus.IMPLEMENTED, BossRequestStatus.CANCELLED
            )
        }.map { it.id }.toSet()
        val reviewedSubIds = submissions.filter { it.statusEnum != SubmissionStatus.PENDING }.map { it.id }.toSet()
        val doneWdIds = withdrawals.filter {
            it.statusEnum == WithdrawalStatus.PAID || it.statusEnum == WithdrawalStatus.REJECTED
        }.map { it.id }.toSet()

        return existingFollowUps
            .filter { it.status == "SCHEDULED" || it.status == "PAUSED" }
            .filter { fu ->
                val ref = fu.refId ?: return@filter false
                when (fu.followupType.uppercase()) {
                    "SUPPORT", "MEETING" -> ref in closedReqIds
                    "TASK" -> ref in reviewedSubIds
                    "WITHDRAWAL" -> ref in doneWdIds
                    else -> false
                }
            }
            .map { it.id }
    }
}

/**
 * Pure Knowledge Base conflict detector (Feature 6).
 * Detects conflicting rupee amounts or duplicate published topics in the same category.
 */
object KnowledgeConflictDetector {
    private val RUPEE_REGEX = Regex("(?:₹|rs\\.?|inr)\\s*([0-9][0-9,]*)", RegexOption.IGNORE_CASE)

    fun detectConflict(
        candidateTitle: String,
        candidateCategory: String,
        candidateContent: String,
        candidateId: String?,
        existingArticles: List<KnowledgeArticle>
    ): String? {
        val publishedSameCategory = existingArticles.filter {
            it.id != candidateId &&
                it.statusEnum == KnowledgeStatus.PUBLISHED &&
                it.category.equals(candidateCategory.trim(), ignoreCase = true)
        }
        if (publishedSameCategory.isEmpty()) return null

        val candidateTitleTokens = tokenize(candidateTitle)
        val candidateAmounts = extractAmounts(candidateContent)

        for (other in publishedSameCategory) {
            val otherTokens = tokenize(other.title)
            val overlap = candidateTitleTokens.intersect(otherTokens)
            val similarTopic = overlap.size >= 2 ||
                other.title.equals(candidateTitle.trim(), ignoreCase = true)

            if (similarTopic) {
                val otherAmounts = extractAmounts(other.content)
                if (candidateAmounts.isNotEmpty() && otherAmounts.isNotEmpty() && candidateAmounts != otherAmounts) {
                    return "Possible reward/amount conflict with published article \"${other.title}\" (₹${otherAmounts.joinToString("/")} vs ₹${candidateAmounts.joinToString("/")})."
                }
                return "Overlapping published article in ${other.category}: \"${other.title}\". Review to avoid contradictory AI answers."
            }
        }
        return null
    }

    private fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .toSet()

    private fun extractAmounts(text: String): Set<String> =
        RUPEE_REGEX.findAll(text).map { it.groupValues[1].replace(",", "") }.toSet()
}

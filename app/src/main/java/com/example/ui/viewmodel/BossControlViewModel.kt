package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.BossAiAssistantService
import com.example.ai.BossBusinessSnapshot
import com.example.data.model.AdminPermission
import com.example.data.model.AdminRbacPolicy
import com.example.data.model.AiActionLog
import com.example.data.model.AiFollowUp
import com.example.data.model.AiMessageAlert
import com.example.data.model.AiTelemetryLog
import com.example.data.model.AppSettings
import com.example.data.model.AutoFollowUpEvaluator
import com.example.data.model.BossAiActionProposal
import com.example.data.model.BossCommandResponse
import com.example.data.model.BossMeetingScheduler
import com.example.data.model.BossReminder
import com.example.data.model.BossRequest
import com.example.data.model.Conversation
import com.example.data.model.DailyReportEngine
import com.example.data.model.DailyReportSnapshot
import com.example.data.model.KnowledgeArticle
import com.example.data.model.KnowledgeConflictDetector
import com.example.data.model.KnowledgeVersion
import com.example.data.model.PeriodAnalyticsReport
import com.example.data.model.PeriodComparisonDelta
import com.example.data.model.ReportPeriodPreset
import com.example.data.model.SuspiciousActivityAlert
import com.example.data.model.SuspiciousPatternScanner
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.repository.BossControlRepository
import com.example.data.repository.ReportExportHelper
import com.example.data.repository.UserAndSettingsRepository
import com.example.data.repository.extractFirestoreMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

data class BossCommandTurn(
    val id: String,
    val commandText: String,
    val response: BossCommandResponse,
    val timestampMillis: Long = System.currentTimeMillis()
)

class BossControlViewModel(
    private val controlRepo: BossControlRepository,
    private val userRepo: UserAndSettingsRepository,
    private val bossAi: BossAiAssistantService
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 24)
    val events = _events.asSharedFlow()

    private val _isAdminEnabled = MutableStateFlow(false)

    // --- LIVE STREAMS (Admin-only gated) ---
    @OptIn(ExperimentalCoroutinesApi::class)
    val importantAlerts: StateFlow<List<AiMessageAlert>> = _isAdminEnabled
        .flatMapLatest { enabled -> if (!enabled) flowOf(emptyList()) else controlRepo.observeImportantAlerts() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val bossReminders: StateFlow<List<BossReminder>> = _isAdminEnabled
        .flatMapLatest { enabled -> if (!enabled) flowOf(emptyList()) else controlRepo.observeBossReminders() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val knowledgeArticles: StateFlow<List<KnowledgeArticle>> = _isAdminEnabled
        .flatMapLatest { enabled -> if (!enabled) flowOf(emptyList()) else controlRepo.observeAllKnowledge() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val followUps: StateFlow<List<AiFollowUp>> = _isAdminEnabled
        .flatMapLatest { enabled -> if (!enabled) flowOf(emptyList()) else controlRepo.observeFollowUps() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val suspiciousAlerts: StateFlow<List<SuspiciousActivityAlert>> = _isAdminEnabled
        .flatMapLatest { enabled -> if (!enabled) flowOf(emptyList()) else controlRepo.observeSuspiciousAlerts() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val dailyReports: StateFlow<List<DailyReportSnapshot>> = _isAdminEnabled
        .flatMapLatest { enabled -> if (!enabled) flowOf(emptyList()) else controlRepo.observeDailyReports() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val telemetryLogs: StateFlow<List<AiTelemetryLog>> = _isAdminEnabled
        .flatMapLatest { enabled -> if (!enabled) flowOf(emptyList()) else controlRepo.observeTelemetryLogs() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val aiActionLogs: StateFlow<List<AiActionLog>> = _isAdminEnabled
        .flatMapLatest { enabled -> if (!enabled) flowOf(emptyList()) else controlRepo.observeAiActionLogs() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), emptyList())

    // --- UI STATE ---
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _executiveSummary = MutableStateFlow("")
    val executiveSummary: StateFlow<String> = _executiveSummary.asStateFlow()

    private val _isGeneratingSummary = MutableStateFlow(false)
    val isGeneratingSummary: StateFlow<Boolean> = _isGeneratingSummary.asStateFlow()

    private val _selectedArticleVersions = MutableStateFlow<List<KnowledgeVersion>>(emptyList())
    val selectedArticleVersions: StateFlow<List<KnowledgeVersion>> = _selectedArticleVersions.asStateFlow()

    private val _commandHistory = MutableStateFlow<List<BossCommandTurn>>(emptyList())
    val commandHistory: StateFlow<List<BossCommandTurn>> = _commandHistory.asStateFlow()

    private val _isRunningBossCommand = MutableStateFlow(false)
    val isRunningBossCommand: StateFlow<Boolean> = _isRunningBossCommand.asStateFlow()

    private val _pendingActionProposal = MutableStateFlow<Pair<String, BossAiActionProposal>?>(null)
    val pendingActionProposal: StateFlow<Pair<String, BossAiActionProposal>?> = _pendingActionProposal.asStateFlow()

    private val _lastSpokenReply = MutableStateFlow<Pair<Long, String>?>(null)
    val lastSpokenReply: StateFlow<Pair<Long, String>?> = _lastSpokenReply.asStateFlow()

    fun configureAdmin(enabled: Boolean) {
        _isAdminEnabled.value = enabled
    }

    fun dismissPendingProposal() {
        _pendingActionProposal.value = null
    }

    // --- FEATURE 1: DAILY REPORT ACTIONS ---

    fun generateAiDailySummary(
        report: PeriodAnalyticsReport,
        comparison: PeriodComparisonDelta?,
        saveSnapshot: Boolean = true
    ) {
        viewModelScope.launch {
            _isGeneratingSummary.value = true
            try {
                val (summary, _) = bossAi.generateDailyExecutiveSummary(report, comparison)
                if (summary.isBlank()) {
                    _events.tryEmit("Could not generate executive summary.")
                } else {
                    _executiveSummary.value = summary
                    if (saveSnapshot) {
                        val metricsJson = JSONObject().apply {
                            put("total_users", report.totalRegisteredUsers)
                            put("new_users", report.newUsersInPeriod)
                            put("submissions", report.totalSubmissionsInPeriod)
                            put("approved", report.approvedSubmissions)
                            put("rejected", report.rejectedSubmissions)
                            put("approved_rewards", report.totalApprovedRewards)
                            put("pending_withdrawals", report.pendingWithdrawals)
                            put("pending_complaints", report.pendingComplaints)
                        }.toString()
                        controlRepo.saveDailyReportSnapshot(
                            reportDate = BossMeetingScheduler.istDateString(0),
                            periodLabel = report.periodLabel,
                            metricsJson = metricsJson,
                            executiveSummary = summary
                        )
                    }
                    _events.tryEmit("Executive summary generated & saved")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit("AI summary failed: ${e.message?.take(100) ?: "Try again"}")
            } finally {
                _isGeneratingSummary.value = false
            }
        }
    }

    fun exportReportCsv(
        context: Context,
        report: PeriodAnalyticsReport,
        comparison: PeriodComparisonDelta?
    ) {
        val csv = DailyReportEngine.toCsv(report, comparison)
        val fileName = "yteem_report_${BossMeetingScheduler.istDateString(0)}_${report.periodLabel.lowercase().replace(' ', '_')}.csv"
        ReportExportHelper.shareCsvReport(context, fileName, csv)
            .onFailure { _events.tryEmit("CSV export failed: ${it.message}") }
    }

    fun printReport(
        context: Context,
        report: PeriodAnalyticsReport,
        summary: String
    ) {
        val html = DailyReportEngine.toPrintableHtml(report, summary)
        ReportExportHelper.printHtmlReport(context, "Yteem_Report_${report.periodLabel}", html)
            .onSuccess { _events.tryEmit("Opening Android Print preview") }
            .onFailure { _events.tryEmit("Print failed: ${it.message}") }
    }

    // --- FEATURE 2: IMPORTANT MESSAGE ALERTS ---

    fun markAlertReviewed(alertId: String, reviewed: Boolean = true) {
        viewModelScope.launch {
            controlRepo.reviewMessageAlert(alertId, reviewed)
                .onSuccess { _events.tryEmit(if (reviewed) "Alert marked reviewed" else "Alert reopened") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not update alert")) }
        }
    }

    // --- FEATURE 5: BOSS PERSONAL REMINDERS ---

    fun createReminderFromNaturalLanguage(prompt: String, onDone: () -> Unit = {}) {
        val clean = prompt.trim()
        if (clean.length < 3) {
            _events.tryEmit("Enter a reminder request first")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val draft = bossAi.parseBossReminder(clean)
                val remindIso = parseIstToUtcIso(draft.remindDateIso, draft.remindTime24h)
                    ?: BossMeetingScheduler.formatIsoUtc(System.currentTimeMillis() + 3_600_000L)
                // Only confirm AFTER server save succeeds
                controlRepo.upsertReminder(
                    title = draft.title,
                    description = draft.description,
                    remindAtIso = remindIso,
                    recurrence = draft.recurrence,
                    sourcePrompt = clean
                ).onSuccess {
                    _events.tryEmit("Reminder saved for ${draft.remindDateIso} ${draft.remindTime24h} IST")
                    onDone()
                }.onFailure {
                    _events.tryEmit(extractFirestoreMessage(it, "Could not save reminder"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit("Could not parse reminder: ${e.message?.take(100) ?: "Try manual form"}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveReminderManual(
        id: String? = null,
        title: String,
        description: String,
        dateIsoIst: String,
        time24h: String,
        recurrence: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val remindIso = parseIstToUtcIso(dateIsoIst.trim(), time24h.trim())
            if (remindIso == null) {
                _events.tryEmit("Use YYYY-MM-DD and HH:mm (24h IST) format")
                return@launch
            }
            _isBusy.value = true
            controlRepo.upsertReminder(
                id = id,
                title = title,
                description = description,
                remindAtIso = remindIso,
                recurrence = recurrence
            ).onSuccess {
                _events.tryEmit("Reminder saved")
                onDone()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Failed to save reminder"))
            }
            _isBusy.value = false
        }
    }

    fun updateReminderStatus(id: String, status: String, snoozeMinutes: Int? = null) {
        viewModelScope.launch {
            val snoozeIso = snoozeMinutes?.let {
                BossMeetingScheduler.formatIsoUtc(System.currentTimeMillis() + it * 60_000L)
            }
            controlRepo.updateReminderStatus(id, status, snoozeIso)
                .onSuccess {
                    val label = when (status) {
                        "COMPLETED" -> "Reminder completed"
                        "SNOOZED" -> "Reminder snoozed ${snoozeMinutes ?: 30}m"
                        else -> "Reminder updated"
                    }
                    _events.tryEmit(label)
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Update failed")) }
        }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch {
            controlRepo.deleteReminder(id)
                .onSuccess { _events.tryEmit("Reminder deleted") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Delete failed")) }
        }
    }

    // --- FEATURE 6: SMART KNOWLEDGE BASE ---

    fun saveKnowledgeArticle(
        id: String? = null,
        title: String,
        category: String,
        content: String,
        status: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val conflictNote = KnowledgeConflictDetector.detectConflict(
                candidateTitle = title,
                candidateCategory = category,
                candidateContent = content,
                candidateId = id,
                existingArticles = knowledgeArticles.value
            )
            controlRepo.saveKnowledgeArticle(
                id = id,
                title = title,
                category = category,
                content = content,
                status = status,
                hasConflict = conflictNote != null,
                conflictNote = conflictNote
            ).onSuccess {
                val msg = if (conflictNote != null) "Saved with conflict flag — review warning" else "Knowledge entry saved"
                _events.tryEmit(msg)
                onDone()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Failed to save knowledge entry"))
            }
            _isBusy.value = false
        }
    }

    fun setKnowledgeStatus(id: String, status: String) {
        viewModelScope.launch {
            controlRepo.setKnowledgeStatus(id, status)
                .onSuccess { _events.tryEmit("Article status -> $status") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Status update failed")) }
        }
    }

    fun deleteKnowledgeArticle(id: String) {
        viewModelScope.launch {
            controlRepo.deleteKnowledgeArticle(id)
                .onSuccess { _events.tryEmit("Article deleted") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Delete failed")) }
        }
    }

    fun loadKnowledgeVersions(articleId: String) {
        viewModelScope.launch {
            controlRepo.fetchKnowledgeVersions(articleId)
                .onSuccess { _selectedArticleVersions.value = it }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not load version history")) }
        }
    }

    // --- FEATURE 8: AUTOMATIC FOLLOW-UPS ---

    fun scanAndSyncFollowUps(
        bossRequests: List<BossRequest>,
        submissions: List<TaskSubmission>,
        withdrawals: List<WithdrawalRequest>,
        delayHours: Int
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val candidates = AutoFollowUpEvaluator.evaluateCandidates(
                bossRequests = bossRequests,
                submissions = submissions,
                withdrawals = withdrawals,
                delayHours = delayHours
            )
            var added = 0
            candidates.take(25).forEach { c ->
                val res = controlRepo.upsertFollowUp(
                    dedupeKey = c.dedupeKey,
                    followupType = c.followupType,
                    memberUid = c.memberUid,
                    refId = c.refId,
                    message = c.message,
                    scheduledForIso = BossMeetingScheduler.formatIsoUtc(c.scheduledForMillis)
                )
                if (res.isSuccess) added++
            }
            val resolvedIds = AutoFollowUpEvaluator.findResolvedFollowUpIds(
                existingFollowUps = followUps.value,
                bossRequests = bossRequests,
                submissions = submissions,
                withdrawals = withdrawals
            )
            resolvedIds.forEach { id ->
                controlRepo.updateFollowUpStatus(id, "RESOLVED", sendNow = false)
            }
            _isBusy.value = false
            _events.tryEmit("Follow-ups synced ($added queued, ${resolvedIds.size} auto-resolved)")
        }
    }

    fun updateFollowUp(id: String, status: String, sendNow: Boolean = false) {
        viewModelScope.launch {
            controlRepo.updateFollowUpStatus(id, status, sendNow)
                .onSuccess {
                    _events.tryEmit(if (sendNow) "Follow-up sent to user" else "Follow-up -> $status")
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Follow-up action failed")) }
        }
    }

    // --- FEATURE 9: SUSPICIOUS ACTIVITY ALERTS (ADVISORY ONLY) ---

    fun runSuspiciousPatternScan(
        users: List<UserProfile>,
        submissions: List<TaskSubmission>,
        withdrawals: List<WithdrawalRequest>,
        transactions: List<WalletTransaction>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val findings = SuspiciousPatternScanner.scan(users, submissions, withdrawals, transactions)
            findings.take(30).forEach { c ->
                controlRepo.upsertSuspiciousAlert(
                    dedupeKey = c.dedupeKey,
                    memberUid = c.memberUid,
                    signalType = c.signalType,
                    severity = c.severity,
                    summary = c.summary,
                    evidenceJson = c.evidenceJson
                )
            }
            _isBusy.value = false
            _events.tryEmit("Advisory scan complete: ${findings.size} pattern(s) checked. Zero auto-bans applied.")
        }
    }

    fun reviewSuspiciousAlert(id: String, status: String, notes: String?) {
        viewModelScope.launch {
            controlRepo.reviewSuspiciousAlert(id, status, notes)
                .onSuccess { _events.tryEmit("Alert updated -> $status") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not update alert")) }
        }
    }

    // --- FEATURES 11 & 12: BOSS VOICE COMMANDS & AI ACTION MANAGER ---

    fun executeBossCommand(
        commandText: String,
        adminUser: UserProfile,
        settings: AppSettings,
        users: List<UserProfile>,
        submissions: List<TaskSubmission>,
        transactions: List<WalletTransaction>,
        withdrawals: List<WithdrawalRequest>,
        bossRequests: List<BossRequest>,
        conversations: List<Conversation>,
        speakReply: Boolean = true
    ) {
        val clean = commandText.trim()
        if (clean.isBlank()) return
        if (!AdminRbacPolicy.hasPermission(adminUser, AdminPermission.USE_BOSS_AI_COMMANDS)) {
            _events.tryEmit("Your Admin role does not have Boss AI Command access.")
            return
        }

        viewModelScope.launch {
            _isRunningBossCommand.value = true
            try {
                val (todayStart, todayEnd) = DailyReportEngine.rangeForPreset(ReportPeriodPreset.TODAY)
                val todayReport = DailyReportEngine.computeReport(
                    periodLabel = "Today",
                    startMillis = todayStart,
                    endMillis = todayEnd,
                    users = users,
                    submissions = submissions,
                    transactions = transactions,
                    withdrawals = withdrawals,
                    bossRequests = bossRequests,
                    conversations = conversations
                )
                val topReasons = submissions
                    .filter { it.status == "REJECTED" && !it.rejectionReason.isNullOrBlank() }
                    .groupingBy { it.rejectionReason!!.trim() }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .map { it.key to it.value }

                val pendingWdAll = withdrawals.filter { it.status in setOf("PENDING", "APPROVED", "PROCESSING") }
                val snapshot = BossBusinessSnapshot(
                    todayReport = todayReport,
                    settings = settings,
                    totalPendingWithdrawals = pendingWdAll.size,
                    totalPendingWithdrawalAmount = pendingWdAll.sumOf { it.amount },
                    pendingComplaintsCount = todayReport.pendingComplaints,
                    topRejectionReasons = topReasons,
                    openImportantAlertsCount = importantAlerts.value.count { !it.reviewed },
                    overdueRemindersCount = bossReminders.value.count { it.isOverdue() },
                    openSuspiciousAlertsCount = suspiciousAlerts.value.count { it.status == "OPEN" || it.status == "UNDER_REVIEW" },
                    adminRole = adminUser.adminRoleEnum
                )

                val response = bossAi.runBossCommand(clean, snapshot)
                val turn = BossCommandTurn(
                    id = "${System.currentTimeMillis()}",
                    commandText = clean,
                    response = response
                )
                _commandHistory.value = listOf(turn) + _commandHistory.value.take(24)

                if (speakReply && response.spokenText.isNotBlank()) {
                    _lastSpokenReply.value = System.currentTimeMillis() to response.spokenText
                }

                if (response.actionProposal != null) {
                    _pendingActionProposal.value = clean to response.actionProposal
                } else {
                    controlRepo.logAiAction(
                        commandText = clean,
                        actionType = "READ_QUERY",
                        isSensitive = false,
                        confirmed = true,
                        resultSummary = response.replyText.take(240)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit("Boss AI error: ${e.message?.take(120) ?: "Try again"}")
            } finally {
                _isRunningBossCommand.value = false
            }
        }
    }

    fun confirmPendingProposal(
        adminUser: UserProfile,
        currentSettings: AppSettings
    ) {
        val pair = _pendingActionProposal.value ?: return
        val (commandText, proposal) = pair
        _pendingActionProposal.value = null

        viewModelScope.launch {
            _isBusy.value = true
            val result: Result<String> = when (proposal.actionType) {
                "UPDATE_GLOBAL_AI" -> {
                    if (!AdminRbacPolicy.hasPermission(adminUser, AdminPermission.MANAGE_AI_CONTROL)) {
                        Result.failure(IllegalStateException("Requires AI Control permission"))
                    } else {
                        controlRepo.updateControlSettings(
                            globalAiEnabled = proposal.paramBool1,
                            defaultNewUserAiEnabled = currentSettings.defaultNewUserAiEnabled,
                            smartReplyEnabled = currentSettings.smartReplyEnabled,
                            dailyReportTimeIst = currentSettings.dailyReportTimeIst,
                            alertEnabledCategories = currentSettings.alertEnabledCategories,
                            followupDelayHours = currentSettings.followupDelayHours,
                            referralCommissionAmount = currentSettings.referralCommissionAmount
                        ).map { "Global Yteem Helper AI set to ${if (proposal.paramBool1) "ON" else "OFF"}" }
                    }
                }
                "UPDATE_MIN_WITHDRAWAL" -> {
                    if (!AdminRbacPolicy.hasPermission(adminUser, AdminPermission.MANAGE_SETTINGS)) {
                        Result.failure(IllegalStateException("Requires Settings permission"))
                    } else {
                        val updated = currentSettings.copy(minWithdrawalAmount = proposal.paramLong1.coerceAtLeast(10L))
                        userRepo.adminSaveGlobalSettings(updated, adminUser)
                            .map { "Minimum withdrawal updated to ₹${updated.minWithdrawalAmount}" }
                    }
                }
                "UPDATE_ANNOUNCEMENT" -> {
                    if (!AdminRbacPolicy.hasPermission(adminUser, AdminPermission.MANAGE_SETTINGS)) {
                        Result.failure(IllegalStateException("Requires Settings permission"))
                    } else {
                        val updated = currentSettings.copy(announcement = proposal.paramString1.take(280))
                        userRepo.adminSaveGlobalSettings(updated, adminUser)
                            .map { "Platform announcement updated" }
                    }
                }
                "SEND_BROADCAST" -> {
                    if (!AdminRbacPolicy.hasPermission(adminUser, AdminPermission.MANAGE_NOTIFICATIONS)) {
                        Result.failure(IllegalStateException("Requires Notification permission"))
                    } else {
                        val title = proposal.paramString1.ifBlank { "Yteem Official Update" }
                        val body = proposal.paramString2.ifBlank { proposal.paramString1 }
                        userRepo.adminSendBroadcast(title, body, "URGENT")
                            .map { recipients -> "Broadcast sent to $recipients members: $title" }
                    }
                }
                "CREATE_REMINDER" -> {
                    val parts = proposal.paramString2.split(" ")
                    val datePart = parts.getOrNull(0)?.takeIf { it.length == 10 } ?: BossMeetingScheduler.istDateString(0)
                    val timePart = parts.getOrNull(1)?.takeIf { it.length == 5 } ?: "11:00"
                    val iso = parseIstToUtcIso(datePart, timePart)
                        ?: BossMeetingScheduler.formatIsoUtc(System.currentTimeMillis() + 3_600_000L)
                    controlRepo.upsertReminder(
                        title = proposal.paramString1.ifBlank { proposal.title },
                        description = proposal.targetDescription,
                        remindAtIso = iso,
                        recurrence = "NONE",
                        sourcePrompt = commandText
                    ).map { "Reminder scheduled for $datePart $timePart IST" }
                }
                else -> Result.failure(IllegalStateException("Unsupported action"))
            }

            result.onSuccess { summary ->
                controlRepo.logAiAction(
                    commandText = commandText,
                    actionType = proposal.actionType,
                    isSensitive = proposal.isSensitive,
                    confirmed = true,
                    resultSummary = summary
                )
                _events.tryEmit(summary)
            }.onFailure { err ->
                val msg = extractFirestoreMessage(err, "Action failed")
                controlRepo.logAiAction(
                    commandText = commandText,
                    actionType = proposal.actionType,
                    isSensitive = proposal.isSensitive,
                    confirmed = false,
                    resultSummary = "Failed: $msg"
                )
                _events.tryEmit(msg)
            }
            _isBusy.value = false
        }
    }

    // --- CONTROL SETTINGS & SUPER ADMIN RBAC ---

    fun saveControlSettings(
        globalAiEnabled: Boolean,
        defaultNewUserAiEnabled: Boolean,
        smartReplyEnabled: Boolean,
        dailyReportTimeIst: String,
        alertEnabledCategories: List<String>,
        followupDelayHours: Int,
        referralCommissionAmount: Long,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            controlRepo.updateControlSettings(
                globalAiEnabled = globalAiEnabled,
                defaultNewUserAiEnabled = defaultNewUserAiEnabled,
                smartReplyEnabled = smartReplyEnabled,
                dailyReportTimeIst = dailyReportTimeIst,
                alertEnabledCategories = alertEnabledCategories,
                followupDelayHours = followupDelayHours,
                referralCommissionAmount = referralCommissionAmount
            ).onSuccess {
                _events.tryEmit("Control Center settings saved")
                onDone()
            }.onFailure {
                _events.tryEmit(extractFirestoreMessage(it, "Could not save control settings"))
            }
            _isBusy.value = false
        }
    }

    fun assignAdminRole(targetUid: String, newRole: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            controlRepo.setAdminRole(targetUid, newRole)
                .onSuccess {
                    _events.tryEmit("Role updated to $newRole")
                    onDone()
                }
                .onFailure {
                    _events.tryEmit(extractFirestoreMessage(it, "Role update failed"))
                }
            _isBusy.value = false
        }
    }

    private fun parseIstToUtcIso(dateIsoIst: String, time24h: String): String? {
        if (dateIsoIst.isBlank() || time24h.isBlank()) return null
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = BossMeetingScheduler.IST_TIMEZONE
            isLenient = false
        }
        val parsed = runCatching { fmt.parse("$dateIsoIst $time24h") }.getOrNull() ?: return null
        return BossMeetingScheduler.formatIsoUtc(parsed.time)
    }
}

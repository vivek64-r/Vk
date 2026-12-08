package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.model.AdminRoleType
import com.example.data.model.AppSettings
import com.example.data.model.BossAiActionProposal
import com.example.data.model.BossCommandResponse
import com.example.data.model.BossMeetingScheduler
import com.example.data.model.BossRequest
import com.example.data.model.DirectMessage
import com.example.data.model.PeriodAnalyticsReport
import com.example.data.model.PeriodComparisonDelta
import com.example.data.model.SmartReplySuggestion
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WithdrawalRequest
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException

data class ParsedReminderDraft(
    val title: String,
    val description: String,
    val remindDateIso: String,
    val remindTime24h: String,
    val recurrence: String,
    val modelUsed: String
)

data class BossBusinessSnapshot(
    val todayReport: PeriodAnalyticsReport,
    val settings: AppSettings,
    val totalPendingWithdrawals: Int,
    val totalPendingWithdrawalAmount: Long,
    val pendingComplaintsCount: Int,
    val topRejectionReasons: List<Pair<String, Int>>,
    val openImportantAlertsCount: Int,
    val overdueRemindersCount: Int,
    val openSuspiciousAlertsCount: Int,
    val adminRole: AdminRoleType
)

/**
 * Tier 2: Boss AI Assistant Service.
 * Powers Smart Reply Suggestions (F7), Reminder NLP (F5), Daily Executive Summary (F1),
 * Boss Voice Commands (F11), and AI Action Manager (F12) via Firebase AI Logic.
 */
class BossAiAssistantService(
    private val appContext: Context? = null
) {

    companion object {
        private const val TAG = "BossAiAssistant"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val SMART_REPLY_SCHEMA = Schema.obj(
            properties = mapOf(
                "suggestions" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "style" to Schema.enumeration(
                                listOf("Friendly", "Professional", "Short & Direct"),
                                "Reply style label"
                            ),
                            "text" to Schema.string("Draft reply written in natural Hindi/Hinglish or matching the user's language. Grounded strictly in verified user data. Never make unverified promises about approving tasks or releasing payouts."),
                            "groundedNote" to Schema.string("Short Admin-only note explaining which real record was referenced.")
                        )
                    )
                )
            )
        )

        private val REMINDER_SCHEMA = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Concise reminder title (max 90 chars)."),
                "description" to Schema.string("Optional brief details."),
                "remindDateIso" to Schema.string("YYYY-MM-DD in Asia/Kolkata timezone."),
                "remindTime24h" to Schema.string("HH:mm in 24-hour Asia/Kolkata time."),
                "recurrence" to Schema.enumeration(listOf("NONE", "DAILY", "WEEKLY", "MONTHLY"), "Recurrence interval.")
            ),
            optionalProperties = listOf("description")
        )

        private val DAILY_SUMMARY_SCHEMA = Schema.obj(
            properties = mapOf(
                "summary" to Schema.string("Executive summary in clear Hinglish/English covering users, tasks, finance, and communication using ONLY the provided real figures. Highlight actionable priorities for Boss.")
            )
        )

        private val BOSS_COMMAND_SCHEMA = Schema.obj(
            properties = mapOf(
                "replyText" to Schema.string("Detailed, factual response for Boss in the same language as Boss's command (Hindi, Hinglish, or English). Use ONLY verified LIVE_BUSINESS_SNAPSHOT numbers."),
                "spokenText" to Schema.string("Short, natural 1-3 sentence spoken audio version suitable for Text-to-Speech (no markdown bullets or symbols)."),
                "highlights" to Schema.array(Schema.string("Short factual KPI highlight chip")),
                "hasProposal" to Schema.boolean("True ONLY when Boss explicitly asks to change a platform setting, send a broadcast, or create a reminder."),
                "actionType" to Schema.enumeration(
                    listOf("NONE", "UPDATE_GLOBAL_AI", "UPDATE_MIN_WITHDRAWAL", "UPDATE_ANNOUNCEMENT", "SEND_BROADCAST", "CREATE_REMINDER"),
                    "Structured action proposal requiring Boss confirmation."
                ),
                "proposalTitle" to Schema.string("Short title for confirmation dialog."),
                "targetDescription" to Schema.string("What record or setting will change."),
                "changePreview" to Schema.string("Exact before -> after preview shown to Boss before confirmation."),
                "paramString1" to Schema.string("Primary string parameter (e.g. announcement text, broadcast title, or reminder title)."),
                "paramString2" to Schema.string("Secondary string parameter (e.g. broadcast message or reminder YYYY-MM-DD HH:mm)."),
                "paramLong1" to Schema.integer("Numeric parameter (e.g. min withdrawal amount in INR)."),
                "paramBool1" to Schema.boolean("Boolean parameter (e.g. globalAiEnabled true/false).")
            ),
            optionalProperties = listOf(
                "highlights", "proposalTitle", "targetDescription", "changePreview",
                "paramString1", "paramString2", "paramLong1", "paramBool1"
            )
        )

        private val REST_SMART_REPLY_SCHEMA = GeminiJsonSchema.obj(
            properties = mapOf(
                "suggestions" to GeminiJsonSchema.array(
                    GeminiJsonSchema.obj(
                        properties = mapOf(
                            "style" to GeminiJsonSchema.enumeration(
                                listOf("Friendly", "Professional", "Short & Direct"),
                                "Reply style label"
                            ),
                            "text" to GeminiJsonSchema.string("Draft reply written in natural Hindi/Hinglish or matching the user's language. Grounded strictly in verified user data. Never make unverified promises about approving tasks or releasing payouts."),
                            "groundedNote" to GeminiJsonSchema.string("Short Admin-only note explaining which real record was referenced.")
                        )
                    )
                )
            )
        )

        private val REST_REMINDER_SCHEMA = GeminiJsonSchema.obj(
            properties = mapOf(
                "title" to GeminiJsonSchema.string("Concise reminder title (max 90 chars)."),
                "description" to GeminiJsonSchema.string("Optional brief details."),
                "remindDateIso" to GeminiJsonSchema.string("YYYY-MM-DD in Asia/Kolkata timezone."),
                "remindTime24h" to GeminiJsonSchema.string("HH:mm in 24-hour Asia/Kolkata time."),
                "recurrence" to GeminiJsonSchema.enumeration(listOf("NONE", "DAILY", "WEEKLY", "MONTHLY"), "Recurrence interval.")
            ),
            optionalProperties = listOf("description")
        )

        private val REST_DAILY_SUMMARY_SCHEMA = GeminiJsonSchema.obj(
            properties = mapOf(
                "summary" to GeminiJsonSchema.string("Executive summary in clear Hinglish/English covering users, tasks, finance, and communication using ONLY the provided real figures. Highlight actionable priorities for Boss.")
            )
        )

        private val REST_BOSS_COMMAND_SCHEMA = GeminiJsonSchema.obj(
            properties = mapOf(
                "replyText" to GeminiJsonSchema.string("Detailed, factual response for Boss in the same language as Boss's command (Hindi, Hinglish, or English). Use ONLY verified LIVE_BUSINESS_SNAPSHOT numbers."),
                "spokenText" to GeminiJsonSchema.string("Short, natural 1-3 sentence spoken audio version suitable for Text-to-Speech (no markdown bullets or symbols)."),
                "highlights" to GeminiJsonSchema.array(GeminiJsonSchema.string("Short factual KPI highlight chip")),
                "hasProposal" to GeminiJsonSchema.boolean("True ONLY when Boss explicitly asks to change a platform setting, send a broadcast, or create a reminder."),
                "actionType" to GeminiJsonSchema.enumeration(
                    listOf("NONE", "UPDATE_GLOBAL_AI", "UPDATE_MIN_WITHDRAWAL", "UPDATE_ANNOUNCEMENT", "SEND_BROADCAST", "CREATE_REMINDER"),
                    "Structured action proposal requiring Boss confirmation."
                ),
                "proposalTitle" to GeminiJsonSchema.string("Short title for confirmation dialog."),
                "targetDescription" to GeminiJsonSchema.string("What record or setting will change."),
                "changePreview" to GeminiJsonSchema.string("Exact before -> after preview shown to Boss before confirmation."),
                "paramString1" to GeminiJsonSchema.string("Primary string parameter (e.g. announcement text, broadcast title, or reminder title)."),
                "paramString2" to GeminiJsonSchema.string("Secondary string parameter (e.g. broadcast message or reminder YYYY-MM-DD HH:mm)."),
                "paramLong1" to GeminiJsonSchema.integer("Numeric parameter (e.g. min withdrawal amount in INR)."),
                "paramBool1" to GeminiJsonSchema.boolean("Boolean parameter (e.g. globalAiEnabled true/false).")
            ),
            optionalProperties = listOf(
                "highlights", "proposalTitle", "targetDescription", "changePreview",
                "paramString1", "paramString2", "paramLong1", "paramBool1"
            )
        )

        private const val SMART_REPLY_SYSTEM =
            "You are Boss's reply drafting assistant inside the Yteem Admin Panel. Generate 3 distinct draft replies (Friendly, Professional, Short & Direct) for Boss to review and optionally edit before sending. Match the user's language (Hindi/Hinglish/English). Ground strictly in REAL_USER_DATA. NEVER promise unapproved payouts, fake approvals, or deadlines not present in the data."

        private const val REMINDER_SYSTEM =
            "You parse Boss's Hindi, Hinglish, or English natural-language reminder request into exact Asia/Kolkata date (YYYY-MM-DD), 24-hour time (HH:mm), title, description, and recurrence (NONE/DAILY/WEEKLY/MONTHLY). Default to 10:00 if time is omitted."

        private const val DAILY_SUMMARY_SYSTEM =
            "You are Yteem's Executive Business Analyst for Boss. Summarize the exact provided metrics into a crisp, high-signal daily executive briefing (Hinglish/English mix). Never invent or estimate numbers not explicitly given."

        private val BOSS_COMMAND_SYSTEM = """
You are the Boss AI Assistant & Action Manager inside Yteem's Admin Control Center.
Rules:
1. Answer analytical and operational questions using ONLY LIVE_BUSINESS_SNAPSHOT data. Never fabricate numbers.
2. Reply in the same language Boss used (Hindi, Hinglish, or English).
3. Also provide a short, natural `spokenText` (1-3 sentences, plain speech, no markdown/asterisks) for Text-to-Speech.
4. You NEVER execute sensitive changes directly. If Boss asks to change Global AI ON/OFF, Minimum Withdrawal Amount, Platform Announcement, Send a Broadcast, or Create a Reminder, set `hasProposal = true` and populate `actionType`, `proposalTitle`, `targetDescription`, `changePreview`, and parameters so the app opens a mandatory confirmation dialog.
5. If Boss asks for an unsupported sensitive mutation (e.g., deleting users, editing wallet balances directly, changing admin roles via voice), set `hasProposal = false` and clearly direct Boss to the exact Admin Control Center module for audited manual confirmation.
        """.trimIndent()
    }

    private fun resolveFirebaseApp(): FirebaseApp {
        val ensured = appContext?.let { ensureFirebaseAndAppCheckReady(it) }
        return ensured
            ?: runCatching { FirebaseApp.getInstance() }.getOrNull()
            ?: throw IllegalStateException(
                "Boss AI key missing hai (${GeminiDirectRestClient.diagnosticStatus()}). Admin Settings me Gemini API Key save karein."
            )
    }

    private fun buildModel(
        modelName: String,
        systemText: String,
        schema: Schema,
        isPrimary: Boolean
    ): GenerativeModel = Firebase.ai(
        app = resolveFirebaseApp(),
        backend = GenerativeBackend.googleAI()
    ).generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemText) },
        generationConfig = generationConfig {
            temperature = 0.35f
            maxOutputTokens = 4096
            responseMimeType = "application/json"
            responseSchema = schema
            thinkingConfig = thinkingConfig {
                thinkingLevel = if (isPrimary) ThinkingLevel.LOW else ThinkingLevel.MINIMAL
            }
        }
    )

    private val smartReplyPrimary by lazy {
        buildModel(PRIMARY_MODEL, SMART_REPLY_SYSTEM, SMART_REPLY_SCHEMA, true)
    }
    private val smartReplyFallback by lazy {
        buildModel(FALLBACK_MODEL, SMART_REPLY_SYSTEM, SMART_REPLY_SCHEMA, false)
    }

    private val reminderPrimary by lazy {
        buildModel(PRIMARY_MODEL, REMINDER_SYSTEM, REMINDER_SCHEMA, true)
    }
    private val reminderFallback by lazy {
        buildModel(FALLBACK_MODEL, REMINDER_SYSTEM, REMINDER_SCHEMA, false)
    }

    private val summaryPrimary by lazy {
        buildModel(PRIMARY_MODEL, DAILY_SUMMARY_SYSTEM, DAILY_SUMMARY_SCHEMA, true)
    }
    private val summaryFallback by lazy {
        buildModel(FALLBACK_MODEL, DAILY_SUMMARY_SYSTEM, DAILY_SUMMARY_SCHEMA, false)
    }

    private val bossCommandPrimary by lazy {
        buildModel(PRIMARY_MODEL, BOSS_COMMAND_SYSTEM, BOSS_COMMAND_SCHEMA, true)
    }
    private val bossCommandFallback by lazy {
        buildModel(FALLBACK_MODEL, BOSS_COMMAND_SYSTEM, BOSS_COMMAND_SCHEMA, false)
    }

    private fun hasFirebaseAppAvailable(): Boolean {
        val ensured = appContext?.let { ensureFirebaseAndAppCheckReady(it) }
        return ensured != null || runCatching { FirebaseApp.getInstance() }.getOrNull() != null
    }

    private suspend fun executeStructuredPrompt(
        systemPrompt: String,
        userPrompt: String,
        restSchema: JSONObject,
        firebasePrimary: () -> GenerativeModel,
        firebaseFallback: () -> GenerativeModel
    ): Pair<String, String> {
        return if (GeminiDirectRestClient.isConfigured()) {
            try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    GeminiDirectRestClient.generateStructuredJson(
                        modelName = PRIMARY_MODEL,
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        temperature = 0.35f,
                        maxOutputTokens = 4096,
                        responseSchema = restSchema,
                        thinkingLevel = "LOW",
                        timeoutMs = 15_000L
                    ) to "$PRIMARY_MODEL (API Key)"
                }
            } catch (restError: CancellationException) {
                throw restError
            } catch (restError: Exception) {
                Log.w(TAG, "Direct REST Boss AI failed (${restError.message}); checking Firebase AI fallback")
                if (hasFirebaseAppAvailable()) {
                    try {
                        runWithFallback(
                            primary = { streamText(firebasePrimary(), userPrompt) to PRIMARY_MODEL },
                            fallback = { streamText(firebaseFallback(), userPrompt) to FALLBACK_MODEL }
                        )
                    } catch (fbError: CancellationException) {
                        throw fbError
                    } catch (fbError: Exception) {
                        throw restError
                    }
                } else {
                    throw restError
                }
            }
        } else {
            runWithFallback(
                primary = { streamText(firebasePrimary(), userPrompt) to PRIMARY_MODEL },
                fallback = { streamText(firebaseFallback(), userPrompt) to FALLBACK_MODEL }
            )
        }
    }

    suspend fun generateSmartReplies(
        member: UserProfile,
        wallet: Wallet?,
        submissions: List<TaskSubmission>,
        withdrawals: List<WithdrawalRequest>,
        bossRequests: List<BossRequest>,
        recentMessages: List<DirectMessage>
    ): Pair<List<SmartReplySuggestion>, String> {
        val prompt = buildString {
            appendLine("=== REAL_USER_DATA ===")
            appendLine("Name: ${member.fullName} (${member.memberCode}) | Status: ${member.status} | Language: ${member.preferredLanguage}")
            appendLine("Wallet: Available ₹${wallet?.availableBalance ?: 0}, Total Earned ₹${wallet?.totalEarning ?: 0}, Pending WD ₹${wallet?.pendingWithdrawal ?: 0}")
            appendLine("Submissions: Pending=${submissions.count { it.status == "PENDING" }}, Approved=${submissions.count { it.status == "APPROVED" }}, Rejected=${submissions.count { it.status == "REJECTED" }}")
            submissions.take(3).forEach { s ->
                appendLine("- ${s.submissionCode} (${s.platform}): ${s.status} ₹${s.calculatedReward} ${s.rejectionReason?.let { "Reason: $it" } ?: ""}")
            }
            withdrawals.take(3).forEach { w ->
                appendLine("- WD ${w.requestCode}: ₹${w.amount} -> ${w.status}")
            }
            bossRequests.take(3).forEach { r ->
                appendLine("- Req ${r.requestCode} [${r.requestType}]: ${r.status}")
            }
            appendLine("\n=== RECENT_THREAD ===")
            recentMessages.takeLast(10).forEach { m ->
                appendLine("${m.senderRole}: ${m.text.ifBlank { "[${m.attachmentType}]" }}")
            }
        }
        val (raw, model) = executeStructuredPrompt(
            systemPrompt = SMART_REPLY_SYSTEM,
            userPrompt = prompt,
            restSchema = REST_SMART_REPLY_SCHEMA,
            firebasePrimary = { smartReplyPrimary },
            firebaseFallback = { smartReplyFallback }
        )
        val obj = JSONObject(stripCodeFence(raw))
        val arr = obj.optJSONArray("suggestions")
        val list = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val text = item.optString("text", "").trim()
                    if (text.isNotBlank()) {
                        add(
                            SmartReplySuggestion(
                                style = item.optString("style", "Professional"),
                                text = text,
                                groundedNote = item.optString("groundedNote", "")
                            )
                        )
                    }
                }
            }
        }.take(3)
        return list to model
    }

    suspend fun parseBossReminder(
        naturalPrompt: String,
        nowMillis: Long = System.currentTimeMillis()
    ): ParsedReminderDraft {
        val todayIst = BossMeetingScheduler.istDateString(0, nowMillis)
        val tomorrowIst = BossMeetingScheduler.istDateString(1, nowMillis)
        val prompt = """
            Current IST Date: $todayIst
            Tomorrow IST Date: $tomorrowIst
            Boss Request: ${naturalPrompt.trim()}
        """.trimIndent()
        val (raw, model) = executeStructuredPrompt(
            systemPrompt = REMINDER_SYSTEM,
            userPrompt = prompt,
            restSchema = REST_REMINDER_SCHEMA,
            firebasePrimary = { reminderPrimary },
            firebaseFallback = { reminderFallback }
        )
        val obj = JSONObject(stripCodeFence(raw))
        return ParsedReminderDraft(
            title = obj.optString("title", naturalPrompt.take(80)).trim().ifBlank { naturalPrompt.take(80) },
            description = obj.optString("description", "").trim(),
            remindDateIso = obj.optString("remindDateIso", tomorrowIst).trim().ifBlank { tomorrowIst },
            remindTime24h = obj.optString("remindTime24h", "10:00").trim().ifBlank { "10:00" },
            recurrence = obj.optString("recurrence", "NONE").trim().uppercase().ifBlank { "NONE" },
            modelUsed = model
        )
    }

    suspend fun generateDailyExecutiveSummary(
        report: PeriodAnalyticsReport,
        comparison: PeriodComparisonDelta?
    ): Pair<String, String> {
        val prompt = buildString {
            appendLine("Period: ${report.periodLabel}")
            appendLine("Users: Total=${report.totalRegisteredUsers}, New=${report.newUsersInPeriod} (Today=${report.newUsersToday}, Week=${report.newUsersThisWeek}, Month=${report.newUsersThisMonth}), Active7d=${report.activeUsers}, Inactive=${report.inactiveUsers}, Returning=${report.returningUsers}")
            appendLine("Tasks: Submitted=${report.totalSubmissionsInPeriod}, Approved=${report.approvedSubmissions}, Rejected=${report.rejectedSubmissions}, Pending=${report.pendingSubmissions}, WaitingApprovalQueue=${report.waitingForAdminApproval}, TopCategory=${report.mostPopularCategory}")
            report.platformBreakdown.forEach { p ->
                appendLine("Platform ${p.platform}: Total=${p.totalSubmissions}, Approved=${p.approvedCount}, Rejected=${p.rejectedCount}, Rewards=₹${p.approvedRewards}")
            }
            appendLine("Finance: ApprovedRewards=₹${report.totalApprovedRewards}, WalletCredits=₹${report.totalWalletCredits}, Withdrawals=${report.totalWithdrawalRequests} (Pending=${report.pendingWithdrawals}/₹${report.pendingWithdrawalsAmount}, Paid=${report.completedWithdrawals}/₹${report.completedWithdrawalsAmount}, Rejected=${report.rejectedWithdrawals})")
            appendLine("Communication: ActiveThreads=${report.newUserMessages}, BossCommRequests=${report.usersRequestingBossComm}, Meetings=${report.confirmedMeetings}/${report.meetingRequests}, PendingComplaints=${report.pendingComplaints}, ResolvedComplaints=${report.resolvedComplaints}, PendingSuggestions=${report.pendingSuggestions}")
            if (comparison != null) {
                appendLine("vs ${comparison.previousLabel}: NewUsersDelta=${comparison.newUsersDelta}, SubmissionsDelta=${comparison.submissionsDelta}, RewardsDelta=₹${comparison.approvedRewardsDelta}")
            }
        }
        val (raw, model) = executeStructuredPrompt(
            systemPrompt = DAILY_SUMMARY_SYSTEM,
            userPrompt = prompt,
            restSchema = REST_DAILY_SUMMARY_SCHEMA,
            firebasePrimary = { summaryPrimary },
            firebaseFallback = { summaryFallback }
        )
        val obj = JSONObject(stripCodeFence(raw))
        return obj.optString("summary", "").trim() to model
    }

    suspend fun runBossCommand(
        commandText: String,
        snapshot: BossBusinessSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): BossCommandResponse {
        val started = System.currentTimeMillis()
        val r = snapshot.todayReport
        val todayIst = BossMeetingScheduler.istDateString(0, nowMillis)
        val tomorrowIst = BossMeetingScheduler.istDateString(1, nowMillis)
        val prompt = buildString {
            appendLine("=== LIVE_BUSINESS_SNAPSHOT ===")
            appendLine("IST Today: $todayIst | Tomorrow: $tomorrowIst | Admin Role: ${snapshot.adminRole.displayName}")
            appendLine("Users: Registered=${r.totalRegisteredUsers}, NewToday=${r.newUsersToday}, NewWeek=${r.newUsersThisWeek}, Active7d=${r.activeUsers}, Inactive=${r.inactiveUsers}")
            appendLine("Tasks Today: Submitted=${r.totalSubmissionsInPeriod}, Approved=${r.approvedSubmissions}, Rejected=${r.rejectedSubmissions}, PendingToday=${r.pendingSubmissions}, TotalWaitingApproval=${r.waitingForAdminApproval}, TopCategory=${r.mostPopularCategory}")
            appendLine("Platforms: " + r.platformBreakdown.joinToString("; ") { "${it.platform}=${it.totalSubmissions} (Approved=${it.approvedCount}, ₹${it.approvedRewards})" }.ifBlank { "No submissions today" })
            appendLine("Top Rejection Reasons: " + snapshot.topRejectionReasons.joinToString("; ") { "${it.first} (${it.second})" }.ifBlank { "None recorded" })
            appendLine("Finance: ApprovedRewardsToday=₹${r.totalApprovedRewards}, WalletCreditsToday=₹${r.totalWalletCredits}, AllPendingWithdrawals=${snapshot.totalPendingWithdrawals} (₹${snapshot.totalPendingWithdrawalAmount}), MinWithdrawal=₹${snapshot.settings.minWithdrawalAmount}")
            appendLine("Communication & Alerts: PendingComplaints=${snapshot.pendingComplaintsCount}, PendingSuggestions=${r.pendingSuggestions}, ConfirmedMeetings=${r.confirmedMeetings}, OpenImportantAlerts=${snapshot.openImportantAlertsCount}, OverdueReminders=${snapshot.overdueRemindersCount}, SuspiciousAlerts=${snapshot.openSuspiciousAlertsCount}")
            appendLine("AI Settings: GlobalAI=${snapshot.settings.globalAiEnabled}, DefaultNewUserAI=${snapshot.settings.defaultNewUserAiEnabled}, SmartReplies=${snapshot.settings.smartReplyEnabled}, DailyReportTime=${snapshot.settings.dailyReportTimeIst} IST")
            appendLine("\n=== BOSS_COMMAND ===")
            appendLine(commandText.trim())
        }

        val (raw, model) = executeStructuredPrompt(
            systemPrompt = BOSS_COMMAND_SYSTEM,
            userPrompt = prompt,
            restSchema = REST_BOSS_COMMAND_SCHEMA,
            firebasePrimary = { bossCommandPrimary },
            firebaseFallback = { bossCommandFallback }
        )
        val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        val obj = JSONObject(stripCodeFence(raw))
        val replyText = obj.optString("replyText", "").trim().ifBlank { "No response received." }
        val spokenText = obj.optString("spokenText", replyText).trim().ifBlank { replyText }
        val highlightsArr = obj.optJSONArray("highlights")
        val highlights = buildList {
            if (highlightsArr != null) {
                for (i in 0 until highlightsArr.length()) {
                    val h = highlightsArr.optString(i, "").trim()
                    if (h.isNotBlank()) add(h)
                }
            }
        }.take(6)

        val hasProposal = obj.optBoolean("hasProposal", false)
        val actionType = obj.optString("actionType", "NONE").trim().uppercase()
        val proposal = if (hasProposal && actionType != "NONE") {
            BossAiActionProposal(
                actionType = actionType,
                title = obj.optString("proposalTitle", "Confirm Boss AI Action").trim(),
                targetDescription = obj.optString("targetDescription", "").trim(),
                changePreview = obj.optString("changePreview", "").trim(),
                isSensitive = actionType != "CREATE_REMINDER",
                paramString1 = obj.optString("paramString1", "").trim(),
                paramString2 = obj.optString("paramString2", "").trim(),
                paramLong1 = obj.optLong("paramLong1", 0L),
                paramBool1 = obj.optBoolean("paramBool1", false)
            )
        } else null

        return BossCommandResponse(
            replyText = replyText,
            spokenText = spokenText,
            highlights = highlights,
            actionProposal = proposal,
            modelUsed = model,
            latencyMs = latency
        )
    }

    private suspend fun streamText(model: GenerativeModel, prompt: String): String {
        val sb = StringBuilder()
        model.generateContentStream(content { text(prompt) }).collect { chunk ->
            chunk.text?.let { sb.append(it) }
        }
        val text = sb.toString().trim()
        if (text.isBlank()) throw IOException("Empty response received from Boss AI.")
        return text
    }

    private suspend fun <T> runWithFallback(
        primary: suspend () -> T,
        fallback: suspend () -> T
    ): T {
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) { primary() }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Boss AI primary timed out, switching to fallback", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { fallback() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Boss AI primary transient error (${e.message}), switching to fallback")
            withTimeout(FALLBACK_TIMEOUT_MS) { fallback() }
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is GeminiHttpException) {
            return e.httpCode in setOf(404, 429, 500, 502, 503, 504)
        }
        if (e is SocketTimeoutException || e is IOException) return true
        val msg = (e.message ?: "").lowercase()
        if (msg.contains("400") || msg.contains("401") || msg.contains("403") || msg.contains("invalid argument") ||
            msg.contains("permission denied") || msg.contains("api key") || msg.contains("app check")
        ) return false
        return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
            msg.contains("timeout") || msg.contains("unavailable") || msg.contains("resource exhausted") ||
            msg.contains("overloaded") || msg.contains("internal")
    }

    private fun stripCodeFence(raw: String): String = raw
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
}

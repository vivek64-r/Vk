package com.example.data.repository

import com.example.data.model.AiActionLog
import com.example.data.model.AiFollowUp
import com.example.data.model.AiMessageAlert
import com.example.data.model.AiTelemetryLog
import com.example.data.model.BossReminder
import com.example.data.model.DailyReportSnapshot
import com.example.data.model.KnowledgeArticle
import com.example.data.model.KnowledgeVersion
import com.example.data.model.SuspiciousActivityAlert
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class BossControlRepository(
    private val client: SupabaseRestClient
) {
    // --- OBSERVERS ---

    fun observePublishedKnowledge(): Flow<List<KnowledgeArticle>> = client.observePolling(intervalMs = 10_000L) {
        client.requireUid()
        client.select(
            "yteem_knowledge_base",
            listOf("status" to "eq.PUBLISHED", "order" to "updated_at.desc", "limit" to "50")
        ).mapObjects { it.toKnowledgeArticle() }
    }

    fun observeAllKnowledge(): Flow<List<KnowledgeArticle>> = client.observePolling(intervalMs = 6_000L) {
        client.requireUid()
        client.select("yteem_knowledge_base", listOf("order" to "updated_at.desc", "limit" to "150"))
            .mapObjects { it.toKnowledgeArticle() }
    }

    suspend fun fetchKnowledgeVersions(articleId: String): Result<List<KnowledgeVersion>> = try {
        client.requireUid()
        val list = client.select(
            "yteem_knowledge_versions",
            listOf("article_id" to "eq.$articleId", "order" to "version_number.desc", "limit" to "25")
        ).mapObjects { it.toKnowledgeVersion() }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "yteem_knowledge_versions")
        Result.failure(e)
    }

    fun observeImportantAlerts(): Flow<List<AiMessageAlert>> = client.observePolling(intervalMs = 5_000L) {
        client.requireUid()
        client.select("yteem_ai_message_alerts", listOf("order" to "reviewed.asc,created_at.desc", "limit" to "150"))
            .mapObjects { it.toAiMessageAlert() }
    }

    fun observeBossReminders(): Flow<List<BossReminder>> = client.observePolling(intervalMs = 6_000L) {
        client.requireUid()
        client.select("yteem_boss_reminders", listOf("order" to "remind_at.asc", "limit" to "150"))
            .mapObjects { it.toBossReminder() }
    }

    fun observeFollowUps(): Flow<List<AiFollowUp>> = client.observePolling(intervalMs = 6_000L) {
        client.requireUid()
        client.select("yteem_ai_followups", listOf("order" to "created_at.desc", "limit" to "150"))
            .mapObjects { it.toAiFollowUp() }
    }

    fun observeSuspiciousAlerts(): Flow<List<SuspiciousActivityAlert>> = client.observePolling(intervalMs = 7_000L) {
        client.requireUid()
        client.select("yteem_suspicious_alerts", listOf("order" to "created_at.desc", "limit" to "150"))
            .mapObjects { it.toSuspiciousActivityAlert() }
    }

    fun observeDailyReports(): Flow<List<DailyReportSnapshot>> = client.observePolling(intervalMs = 10_000L) {
        client.requireUid()
        client.select("yteem_daily_reports", listOf("order" to "created_at.desc", "limit" to "40"))
            .mapObjects { it.toDailyReportSnapshot() }
    }

    fun observeTelemetryLogs(): Flow<List<AiTelemetryLog>> = client.observePolling(intervalMs = 8_000L) {
        client.requireUid()
        client.select("yteem_ai_telemetry_logs", listOf("order" to "created_at.desc", "limit" to "120"))
            .mapObjects { it.toAiTelemetryLog() }
    }

    fun observeAiActionLogs(): Flow<List<AiActionLog>> = client.observePolling(intervalMs = 8_000L) {
        client.requireUid()
        client.select("yteem_ai_action_logs", listOf("order" to "created_at.desc", "limit" to "100"))
            .mapObjects { it.toAiActionLog() }
    }

    // --- USER + AI TELEMETRY / ANALYSIS ---

    suspend fun setMyPreferredLanguage(languageCode: String): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_set_preferred_language",
            JSONObject().put("p_language", languageCode.trim().lowercase())
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_set_preferred_language")
        Result.failure(e)
    }

    suspend fun recordAiAnalysis(
        memberUid: String,
        sourceMessageId: String,
        messagePreview: String,
        category: String,
        priority: String,
        moodSignal: String,
        aiSummary: String,
        needsHuman: Boolean,
        featureType: String = "USER_CHAT",
        modelUsed: String = "",
        success: Boolean = true,
        latencyMs: Long = 0L,
        detectedLanguage: String? = null,
        errorMessage: String? = null
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_record_ai_analysis",
            JSONObject().apply {
                put("p_member_uid", memberUid)
                put("p_source_message_id", sourceMessageId)
                put("p_message_preview", messagePreview.take(260))
                put("p_category", category)
                put("p_priority", priority)
                put("p_mood_signal", moodSignal)
                put("p_ai_summary", aiSummary.take(260))
                put("p_needs_human", needsHuman)
                put("p_feature_type", featureType)
                put("p_model_used", modelUsed)
                put("p_success", success)
                put("p_latency_ms", latencyMs)
                if (!detectedLanguage.isNullOrBlank()) put("p_detected_language", detectedLanguage)
                if (!errorMessage.isNullOrBlank()) put("p_error_message", errorMessage.take(300))
            },
            notifyChange = false
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- ALERTS ---

    suspend fun reviewMessageAlert(alertId: String, reviewed: Boolean = true): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_review_message_alert",
            JSONObject().put("p_alert_id", alertId).put("p_reviewed", reviewed)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_admin_review_message_alert")
        Result.failure(e)
    }

    // --- REMINDERS ---

    suspend fun upsertReminder(
        id: String? = null,
        title: String,
        description: String = "",
        remindAtIso: String,
        recurrence: String = "NONE",
        sourcePrompt: String? = null,
        linkedMemberUid: String? = null
    ): Result<String> = try {
        client.requireUid()
        val raw = client.rpc(
            "yteem_admin_upsert_reminder",
            JSONObject().apply {
                if (!id.isNullOrBlank()) put("p_id", id)
                put("p_title", title.trim())
                put("p_description", description.trim())
                put("p_remind_at", remindAtIso)
                put("p_recurrence", recurrence)
                if (!sourcePrompt.isNullOrBlank()) put("p_source_prompt", sourcePrompt.take(400))
                if (!linkedMemberUid.isNullOrBlank()) put("p_linked_member_uid", linkedMemberUid)
            }
        )
        Result.success(raw.trim().trim('"'))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "yteem_admin_upsert_reminder")
        Result.failure(e)
    }

    suspend fun updateReminderStatus(
        id: String,
        status: String,
        snoozeUntilIso: String? = null
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_update_reminder_status",
            JSONObject().apply {
                put("p_id", id)
                put("p_status", status)
                if (!snoozeUntilIso.isNullOrBlank()) put("p_snooze_until", snoozeUntilIso)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_admin_update_reminder_status")
        Result.failure(e)
    }

    suspend fun deleteReminder(id: String): Result<Unit> = try {
        client.requireUid()
        client.rpc("yteem_admin_delete_reminder", JSONObject().put("p_id", id))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "yteem_admin_delete_reminder")
        Result.failure(e)
    }

    // --- KNOWLEDGE BASE ---

    suspend fun saveKnowledgeArticle(
        id: String? = null,
        title: String,
        category: String,
        content: String,
        status: String,
        hasConflict: Boolean = false,
        conflictNote: String? = null
    ): Result<String> = try {
        client.requireUid()
        val raw = client.rpc(
            "yteem_admin_save_knowledge",
            JSONObject().apply {
                if (!id.isNullOrBlank()) put("p_id", id)
                put("p_title", title.trim())
                put("p_category", category.trim().ifBlank { "General" })
                put("p_content", content.trim())
                put("p_status", status)
                put("p_has_conflict", hasConflict)
                if (!conflictNote.isNullOrBlank()) put("p_conflict_note", conflictNote)
            }
        )
        Result.success(raw.trim().trim('"'))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "yteem_admin_save_knowledge")
        Result.failure(e)
    }

    suspend fun setKnowledgeStatus(id: String, status: String): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_set_knowledge_status",
            JSONObject().put("p_id", id).put("p_status", status)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_admin_set_knowledge_status")
        Result.failure(e)
    }

    suspend fun deleteKnowledgeArticle(id: String): Result<Unit> = try {
        client.requireUid()
        client.rpc("yteem_admin_delete_knowledge", JSONObject().put("p_id", id))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "yteem_admin_delete_knowledge")
        Result.failure(e)
    }

    // --- FOLLOW-UPS ---

    suspend fun upsertFollowUp(
        dedupeKey: String,
        followupType: String,
        memberUid: String,
        refId: String,
        message: String,
        scheduledForIso: String
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_upsert_followup",
            JSONObject().apply {
                put("p_dedupe_key", dedupeKey)
                put("p_followup_type", followupType)
                put("p_member_uid", memberUid)
                put("p_ref_id", refId)
                put("p_message", message)
                put("p_scheduled_for", scheduledForIso)
            },
            notifyChange = false
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateFollowUpStatus(
        id: String,
        status: String,
        sendNow: Boolean = false
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_update_followup_status",
            JSONObject()
                .put("p_id", id)
                .put("p_status", status)
                .put("p_send_now", sendNow)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_admin_update_followup_status")
        Result.failure(e)
    }

    // --- SUSPICIOUS ACTIVITY (ADVISORY ONLY) ---

    suspend fun upsertSuspiciousAlert(
        dedupeKey: String,
        memberUid: String,
        signalType: String,
        severity: String,
        summary: String,
        evidenceJson: String
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_upsert_suspicious_alert",
            JSONObject().apply {
                put("p_dedupe_key", dedupeKey)
                put("p_member_uid", memberUid)
                put("p_signal_type", signalType)
                put("p_severity", severity)
                put("p_summary", summary)
                put("p_evidence_json", evidenceJson)
            },
            notifyChange = false
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun reviewSuspiciousAlert(
        id: String,
        status: String,
        adminNotes: String? = null
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_review_suspicious_alert",
            JSONObject().apply {
                put("p_id", id)
                put("p_status", status)
                if (adminNotes != null) put("p_admin_notes", adminNotes)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_admin_review_suspicious_alert")
        Result.failure(e)
    }

    // --- DAILY REPORTS, AI ACTION LOGS, RBAC & CONTROL SETTINGS ---

    suspend fun saveDailyReportSnapshot(
        reportDate: String,
        periodLabel: String,
        metricsJson: String,
        executiveSummary: String
    ): Result<String> = try {
        client.requireUid()
        val raw = client.rpc(
            "yteem_admin_save_daily_report",
            JSONObject()
                .put("p_report_date", reportDate)
                .put("p_period_label", periodLabel)
                .put("p_metrics_json", metricsJson)
                .put("p_executive_summary", executiveSummary)
        )
        Result.success(raw.trim().trim('"'))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_admin_save_daily_report")
        Result.failure(e)
    }

    suspend fun logAiAction(
        commandText: String,
        actionType: String,
        isSensitive: Boolean,
        confirmed: Boolean,
        resultSummary: String
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_log_ai_action",
            JSONObject()
                .put("p_command_text", commandText)
                .put("p_action_type", actionType)
                .put("p_is_sensitive", isSensitive)
                .put("p_confirmed", confirmed)
                .put("p_result_summary", resultSummary)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setAdminRole(targetUid: String, adminRole: String): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_super_admin_set_role",
            JSONObject()
                .put("p_target_uid", targetUid)
                .put("p_admin_role", adminRole)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_super_admin_set_role")
        Result.failure(e)
    }

    suspend fun updateControlSettings(
        globalAiEnabled: Boolean,
        defaultNewUserAiEnabled: Boolean,
        smartReplyEnabled: Boolean,
        dailyReportTimeIst: String,
        alertEnabledCategories: List<String>,
        followupDelayHours: Int,
        referralCommissionAmount: Long
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_update_control_settings",
            JSONObject().apply {
                put("p_global_ai_enabled", globalAiEnabled)
                put("p_default_new_user_ai_enabled", defaultNewUserAiEnabled)
                put("p_smart_reply_enabled", smartReplyEnabled)
                put("p_daily_report_time_ist", dailyReportTimeIst)
                put("p_alert_enabled_categories", JSONArray(alertEnabledCategories))
                put("p_followup_delay_hours", followupDelayHours)
                put("p_referral_commission_amount", referralCommissionAmount)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_admin_update_control_settings")
        Result.failure(e)
    }
}

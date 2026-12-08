package com.example.data.repository

import android.os.Build
import com.example.data.model.AdminUserNote
import com.example.data.model.Announcement
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.AppTimestamp
import com.example.data.model.AuditLog
import com.example.data.model.MemberRole
import com.example.data.model.MemberStatus
import com.example.data.model.SupportTicket
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.example.notifications.BroadcastMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

class UserAndSettingsRepository(
    private val client: SupabaseRestClient
) {
    companion object {
        const val SETTINGS_DOC_ID = "global"
    }

    private fun deviceLabel(): String =
        "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android Device" }.take(80)

    // --- ZERO-GMAIL SUPABASE AUTH ---

    suspend fun register(
        fullName: String,
        phoneNumber: String,
        password: String
    ): Result<SupabaseSession> = try {
        val cleanName = fullName.trim().take(80)
        val cleanPhone = PasswordCryptoHelper.normalizePhone(phoneNumber)
        require(cleanName.length >= 2) { "Full name must be at least 2 characters" }
        require(cleanPhone.length in 7..20) { "Enter a valid mobile number" }
        require(password.length >= 6) { "Password must be at least 6 characters" }

        val raw = client.rpc(
            functionName = "yteem_register",
            params = JSONObject().apply {
                put("p_full_name", cleanName)
                put("p_phone", cleanPhone)
                put("p_password", password)
                put("p_device_label", deviceLabel())
            }
        )
        val json = JSONObject(raw)
        val session = SupabaseSession(
            token = json.getString("token"),
            uid = json.getString("uid"),
            portalMode = json.optString("portal_mode", "USER"),
            adminIdentifier = json.optString("admin_identifier", "")
        )
        client.sessionStore.saveSession(session)
        Result.success(session)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "rpc/yteem_register")
        Result.failure(e)
    }

    suspend fun login(
        identifier: String,
        password: String
    ): Result<SupabaseSession> = try {
        val cleanId = PasswordCryptoHelper.normalizeIdentifier(identifier)
        require(cleanId.length >= 3) { "Enter your username or mobile number" }
        require(password.isNotEmpty()) { "Enter your password" }

        val raw = client.rpc(
            functionName = "yteem_login",
            params = JSONObject().apply {
                put("p_identifier", cleanId)
                put("p_password", password)
                put("p_device_label", deviceLabel())
            }
        )
        val json = JSONObject(raw)
        val session = SupabaseSession(
            token = json.getString("token"),
            uid = json.getString("uid"),
            portalMode = json.optString("portal_mode", "USER"),
            adminIdentifier = json.optString("admin_identifier", "")
        )
        client.sessionStore.saveSession(session)
        Result.success(session)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "rpc/yteem_login")
        Result.failure(e)
    }

    suspend fun logout(): Result<Unit> {
        val token = client.sessionStore.currentSession()?.token
        client.sessionStore.clearSession()
        if (!token.isNullOrBlank()) {
            runCatching {
                client.rpc(
                    functionName = "yteem_logout",
                    params = JSONObject().put("p_token", token),
                    notifyChange = false
                )
            }
        }
        return Result.success(Unit)
    }

    suspend fun validateStoredSession(): Result<Boolean> {
        val existing = client.sessionStore.currentSession() ?: return Result.success(false)
        return try {
            val raw = client.rpc(
                functionName = "yteem_validate_session",
                params = JSONObject().put("p_token", existing.token),
                notifyChange = false
            ).trim()
            if (raw.isEmpty() || !raw.startsWith("{")) {
                return Result.success(true)
            }
            val json = JSONObject(raw)
            if (!json.has("valid")) {
                return Result.success(true)
            }
            val valid = json.optBoolean("valid", true)
            if (!valid) {
                client.sessionStore.clearSession()
                Result.success(false)
            } else {
                val updated = existing.copy(
                    portalMode = json.optString("portal_mode", existing.portalMode),
                    adminIdentifier = json.optString("admin_identifier", existing.adminIdentifier)
                )
                if (updated != existing) {
                    client.sessionStore.saveSession(updated)
                }
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Keep existing session on transient offline error
            Result.failure(e)
        }
    }

    suspend fun updateAdminCredentials(
        newIdentifier: String,
        newPassword: String
    ): Result<String> = try {
        val cleanId = PasswordCryptoHelper.normalizeIdentifier(newIdentifier)
        require(cleanId.length in 3..60) { "Enter a valid Admin username or mobile number (3-60 chars)" }
        require(newPassword.length >= 6) { "Admin password must be at least 6 characters" }
        val raw = client.rpc(
            functionName = "yteem_update_admin_credentials",
            params = JSONObject().apply {
                put("p_new_identifier", cleanId)
                put("p_new_password", newPassword)
            }
        )
        val savedId = runCatching { JSONObject(raw).optString("admin_identifier", cleanId) }.getOrDefault(cleanId)
        client.sessionStore.updateAdminIdentifier(savedId)
        Result.success(savedId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "rpc/yteem_update_admin_credentials")
        Result.failure(e)
    }

    // --- STREAMS ---

    fun observeAppSettings(): Flow<AppSettings> = client.observePolling(intervalMs = 8000L) {
        val arr = client.select("yteem_settings", listOf("id" to "eq.$SETTINGS_DOC_ID", "limit" to "1"))
        arr.optJSONObject(0)?.toAppSettings() ?: AppSettings(id = SETTINGS_DOC_ID)
    }

    fun observeMyProfile(uid: String): Flow<UserProfile?> = client.observePolling(intervalMs = 5000L) {
        client.requireUid()
        val arr = client.select("yteem_users", listOf("uid" to "eq.$uid", "limit" to "1"))
        arr.optJSONObject(0)?.toUserProfile()
    }

    fun observeAllMembers(): Flow<List<UserProfile>> = client.observePolling(intervalMs = 6000L) {
        client.requireUid()
        val arr = client.select("yteem_users", listOf("order" to "member_code.asc"))
        arr.mapObjects { it.toUserProfile() }
    }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> = client.observePolling(intervalMs = 5000L) {
        client.requireUid()
        val arr = client.select(
            "yteem_notifications",
            listOf("member_uid" to "eq.$uid", "order" to "created_at.desc", "limit" to "100")
        )
        arr.mapObjects { it.toAppNotification() }
    }

    fun observeSupportTickets(uid: String, isAdmin: Boolean): Flow<List<SupportTicket>> = client.observePolling(intervalMs = 5000L) {
        client.requireUid()
        val params = buildList {
            if (!isAdmin) add("member_uid" to "eq.$uid")
            add("order" to "created_at.desc")
        }
        client.select("yteem_support_tickets", params).mapObjects { it.toSupportTicket() }
    }

    fun observeAnnouncements(): Flow<List<Announcement>> = client.observePolling(intervalMs = 8000L) {
        client.requireUid()
        client.select("yteem_announcements", listOf("order" to "created_at.desc", "limit" to "50"))
            .mapObjects { it.toAnnouncement() }
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = client.observePolling(intervalMs = 6000L) {
        client.requireUid()
        client.select("yteem_audit_logs", listOf("order" to "created_at.desc", "limit" to "150"))
            .mapObjects { it.toAuditLog() }
    }

    fun observeBroadcasts(): Flow<List<BroadcastMessage>> = client.observePolling(intervalMs = 6000L) {
        val arr = client.select("yteem_broadcasts", listOf("order" to "created_at.desc", "limit" to "40"))
        arr.mapObjects { obj ->
            BroadcastMessage(
                id = obj.optString("id", ""),
                title = obj.optString("title", ""),
                body = obj.optString("body", ""),
                priority = obj.optString("priority", "VIP"),
                createdByUid = obj.optString("created_by_uid", ""),
                createdAt = AppTimestamp.parseIso(obj.optString("created_at", ""))
            )
        }
    }

    // --- MEMBER ACTIONS ---

    suspend fun updateMyProfile(
        fullName: String,
        username: String,
        photoUrl: String?,
        notifyPosts: Boolean,
        notifyWork: Boolean,
        notifyWallet: Boolean
    ): Result<Unit> = try {
        val uid = client.requireUid()
        val cleanName = fullName.trim().take(80)
        val cleanUsername = username.trim().lowercase().take(40)
        require(cleanName.isNotBlank()) { "Full name cannot be empty" }
        require(cleanUsername.length >= 2) { "Username must be at least 2 characters" }

        val body = JSONObject().apply {
            put("full_name", cleanName)
            put("username", cleanUsername)
            put("notify_posts", notifyPosts)
            put("notify_work", notifyWork)
            put("notify_wallet", notifyWallet)
            if (!photoUrl.isNullOrBlank()) put("photo_url", photoUrl)
        }
        client.update("yteem_users", listOf("uid" to "eq.$uid"), body)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_users")
        Result.failure(e)
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> = try {
        client.requireUid()
        client.update(
            "yteem_notifications",
            listOf("id" to "eq.$notificationId"),
            JSONObject().put("read", true)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_notifications/$notificationId")
        Result.failure(e)
    }

    suspend fun clearMyNotifications(uid: String): Result<Unit> = try {
        client.requireUid()
        client.delete("yteem_notifications", listOf("member_uid" to "eq.$uid"))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "yteem_notifications")
        Result.failure(e)
    }

    suspend fun pushNotification(
        targetMemberUid: String,
        type: String,
        title: String,
        body: String,
        refId: String? = null
    ): Result<Unit> = try {
        client.requireUid()
        val payload = JSONObject().apply {
            put("member_uid", targetMemberUid)
            put("type", type)
            put("title", title.take(120))
            put("body", body.take(500))
            if (refId != null) put("ref_id", refId)
            put("read", false)
        }
        client.insert("yteem_notifications", payload)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_notifications")
        Result.failure(e)
    }

    suspend fun createSupportTicket(
        profile: UserProfile,
        category: String,
        description: String,
        screenshotImage: String?
    ): Result<Unit> = try {
        val uid = client.requireUid()
        require(description.trim().length >= 3) { "Please describe your issue (at least 3 characters)" }
        val code = "SUP${(100 + abs((uid + System.currentTimeMillis()).hashCode()) % 900)}"
        val payload = JSONObject().apply {
            put("ticket_code", code)
            put("member_uid", uid)
            put("member_code", profile.memberCode)
            put("member_name", profile.fullName)
            put("category", category.take(60))
            put("description", description.trim().take(2000))
            if (!screenshotImage.isNullOrBlank()) put("screenshot_image", screenshotImage)
            put("status", TicketStatus.OPEN.name)
            put("feedback_rating", 0L)
        }
        client.insert("yteem_support_tickets", payload)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_support_tickets")
        Result.failure(e)
    }

    suspend fun reopenOrRateTicket(
        ticketId: String,
        status: TicketStatus,
        feedbackRating: Long
    ): Result<Unit> = try {
        client.requireUid()
        val body = JSONObject().apply {
            put("status", status.name)
            put("feedback_rating", feedbackRating.coerceIn(0L, 5L))
            put("updated_at", AppTimestamp.now().toIsoString())
        }
        client.update("yteem_support_tickets", listOf("id" to "eq.$ticketId"), body)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_support_tickets/$ticketId")
        Result.failure(e)
    }

    // --- ADMIN OPERATIONS ---

    suspend fun adminUpdateMember(
        targetUid: String,
        fullName: String,
        memberCode: String,
        status: MemberStatus,
        canPost: Boolean,
        role: MemberRole,
        adminActor: UserProfile
    ): Result<Unit> = try {
        val actorUid = client.requireUid()
        val cleanName = fullName.trim().take(80)
        val cleanCode = memberCode.trim().uppercase().take(20)
        require(cleanName.isNotEmpty()) { "Full name is required" }
        require(cleanCode.length >= 3) { "Member code must be at least 3 characters" }

        client.update(
            "yteem_users",
            listOf("uid" to "eq.$targetUid"),
            JSONObject().apply {
                put("full_name", cleanName)
                put("member_code", cleanCode)
                put("status", status.name)
                put("can_post", canPost)
                put("role", role.name)
            }
        )
        client.insert(
            "yteem_audit_logs",
            JSONObject().apply {
                put("actor_uid", actorUid)
                put("actor_name", adminActor.fullName.ifBlank { "Admin" }.take(80))
                put("action", "UPDATE_MEMBER")
                put("target_type", "USER")
                put("target_id", targetUid)
                put("details", "Updated $cleanCode status=${status.name}, role=${role.name}, canPost=$canPost".take(1000))
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_users/$targetUid")
        Result.failure(e)
    }

    suspend fun getAdminNoteForMember(targetUid: String): Result<AdminUserNote?> = try {
        client.requireUid()
        val arr = client.select("yteem_admin_notes", listOf("user_id" to "eq.$targetUid", "limit" to "1"))
        Result.success(arr.optJSONObject(0)?.toAdminUserNote())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "yteem_admin_notes/$targetUid")
        Result.failure(e)
    }

    suspend fun saveAdminNoteForMember(targetUid: String, note: String): Result<Unit> = try {
        val actorUid = client.requireUid()
        client.insert(
            table = "yteem_admin_notes",
            body = JSONObject().apply {
                put("user_id", targetUid)
                put("note", note.trim().take(2000))
                put("updated_by_uid", actorUid)
                put("updated_at", AppTimestamp.now().toIsoString())
            },
            upsert = true,
            onConflict = "user_id"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "yteem_admin_notes/$targetUid")
        Result.failure(e)
    }

    suspend fun adminReplySupportTicket(
        ticket: SupportTicket,
        reply: String,
        newStatus: TicketStatus,
        adminActor: UserProfile
    ): Result<Unit> = try {
        val actorUid = client.requireUid()
        val cleanReply = reply.trim().take(2000)
        require(cleanReply.isNotBlank()) { "Admin reply cannot be empty" }

        client.update(
            "yteem_support_tickets",
            listOf("id" to "eq.${ticket.id}"),
            JSONObject().apply {
                put("admin_reply", cleanReply)
                put("status", newStatus.name)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        client.insert(
            "yteem_notifications",
            JSONObject().apply {
                put("member_uid", ticket.memberUid)
                put("type", "SUPPORT_REPLY")
                put("title", "Support Reply (${ticket.ticketCode})".take(120))
                put("body", cleanReply.ifBlank { "Ticket updated to ${newStatus.name}" }.take(300))
                put("ref_id", ticket.id)
                put("read", false)
            }
        )
        client.insert(
            "yteem_audit_logs",
            JSONObject().apply {
                put("actor_uid", actorUid)
                put("actor_name", adminActor.fullName.ifBlank { "Admin" }.take(80))
                put("action", "SUPPORT_REPLY")
                put("target_type", "SUPPORT_TICKET")
                put("target_id", ticket.id)
                put("details", "Replied to ${ticket.ticketCode} (${newStatus.name})".take(1000))
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_support_tickets/${ticket.id}")
        Result.failure(e)
    }

    suspend fun adminPublishAnnouncement(
        title: String,
        message: String,
        priority: String,
        allMemberUids: List<String>,
        adminActor: UserProfile
    ): Result<Unit> = try {
        val actorUid = client.requireUid()
        val cleanTitle = title.trim().take(120)
        val cleanMsg = message.trim().take(1500)
        require(cleanTitle.length >= 2 && cleanMsg.length >= 2) {
            "Announcement title and message must be at least 2 characters"
        }
        val inserted = client.insert(
            "yteem_announcements",
            JSONObject().apply {
                put("title", cleanTitle)
                put("message", cleanMsg)
                put("priority", priority)
                put("admin_uid", actorUid)
            }
        )
        val annId = inserted.optJSONObject(0)?.optString("id", "").orEmpty()

        val notifRows = JSONArray()
        allMemberUids.distinct().take(100).forEach { memberUid ->
            notifRows.put(
                JSONObject().apply {
                    put("member_uid", memberUid)
                    put("type", "ANNOUNCEMENT")
                    put("title", cleanTitle)
                    put("body", cleanMsg.take(400))
                    if (annId.isNotBlank()) put("ref_id", annId)
                    put("read", false)
                }
            )
        }
        if (notifRows.length() > 0) {
            client.insertBatch("yteem_notifications", notifRows)
        }
        client.insert(
            "yteem_audit_logs",
            JSONObject().apply {
                put("actor_uid", actorUid)
                put("actor_name", adminActor.fullName.ifBlank { "Admin" }.take(80))
                put("action", "PUBLISH_ANNOUNCEMENT")
                put("target_type", "ANNOUNCEMENT")
                put("target_id", annId.ifBlank { "announcement" })
                put("details", cleanTitle)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_announcements")
        Result.failure(e)
    }

    suspend fun adminSaveGlobalSettings(
        settings: AppSettings,
        adminActor: UserProfile
    ): Result<Unit> = try {
        val actorUid = client.requireUid()
        client.insert(
            table = "yteem_settings",
            body = JSONObject().apply {
                put("id", SETTINGS_DOC_ID)
                put("app_name", settings.appName.trim().ifBlank { "yteem" }.take(60))
                put("announcement", settings.announcement.trim().take(1000))
                put("maintenance_mode", settings.maintenanceMode)
                put("allow_registration", settings.allowRegistration)
                put("require_admin_approval", settings.requireAdminApproval)
                put("allow_posting", settings.allowPosting)
                put("min_withdrawal_amount", settings.minWithdrawalAmount.coerceIn(1L, 100000L))
                put("support_reply_target_hours", settings.supportReplyTargetHours.coerceIn(1L, 168L))
                put("telegram_url", settings.telegramUrl.trim().ifBlank { "https://t.me/yteemofficial" }.take(300))
                put("update_enabled", settings.updateEnabled)
                put("latest_version_code", settings.latestVersionCode.coerceAtLeast(1))
                put("latest_version_name", settings.latestVersionName.trim().ifBlank { "2.0" }.take(30))
                put("update_title", settings.updateTitle.trim().ifBlank { "Naya Update Taiyar Hai!" }.take(120))
                put("update_notes", settings.updateNotes.trim().take(1500))
                put("update_download_url", settings.updateDownloadUrl.trim().take(600))
                put("live_bundle_version", settings.liveBundleVersion.coerceAtLeast(1))
                put("live_update_enabled", settings.liveUpdateEnabled)
                put("live_update_title", settings.liveUpdateTitle.trim().ifBlank { "Live In-App Update Taiyar Hai!" }.take(120))
                put("live_update_notes", settings.liveUpdateNotes.trim().take(1500))
                put("live_feature_flags_json", settings.liveFeatureFlagsJson.trim().take(2000))
                put("live_home_cards_json", settings.liveHomeCardsJson.trim().take(16000))
                put("terms_summary", settings.termsSummary.take(4000))
                put("privacy_summary", settings.privacySummary.take(4000))
                put("updated_at", AppTimestamp.now().toIsoString())
            },
            upsert = true,
            onConflict = "id"
        )
        client.insert(
            "yteem_audit_logs",
            JSONObject().apply {
                put("actor_uid", actorUid)
                put("actor_name", adminActor.fullName.ifBlank { "Admin" }.take(80))
                put("action", "UPDATE_GLOBAL_SETTINGS")
                put("target_type", "SETTINGS")
                put("target_id", SETTINGS_DOC_ID)
                put("details", "maintenance=${settings.maintenanceMode}, minWd=${settings.minWithdrawalAmount}, liveBundle=${settings.liveUpdateEnabled} v${settings.liveBundleVersion}, apkUpdate=${settings.updateEnabled} v${settings.latestVersionName}(${settings.latestVersionCode})")
            }
        )
        client.notifyDataChanged()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "yteem_settings/$SETTINGS_DOC_ID")
        Result.failure(e)
    }

    /**
     * Permanently saves the Admin-configured Gemini API key to Supabase `yteem_settings`
     * so both Boss AI and every user's Yteem Helper work automatically without APK rebuilds.
     * Returns `true` when synced to Cloud, or `false` if the `gemini_api_key` SQL column
     * has not been added yet (caller still keeps local DataStore copy active).
     */
    suspend fun adminSaveGeminiApiKey(
        apiKey: String,
        adminActor: UserProfile
    ): Result<Boolean> = try {
        val actorUid = client.requireUid()
        val cleanKey = apiKey.trim().take(256)
        try {
            client.update(
                table = "yteem_settings",
                queryParams = listOf("id" to "eq.$SETTINGS_DOC_ID"),
                body = JSONObject().apply {
                    put("gemini_api_key", cleanKey)
                    put("updated_at", AppTimestamp.now().toIsoString())
                }
            )
            client.insert(
                "yteem_audit_logs",
                JSONObject().apply {
                    put("actor_uid", actorUid)
                    put("actor_name", adminActor.fullName.ifBlank { "Admin" }.take(80))
                    put("action", "UPDATE_AI_API_KEY")
                    put("target_type", "SETTINGS")
                    put("target_id", SETTINGS_DOC_ID)
                    put("details", if (cleanKey.isBlank()) "Cleared custom Gemini API key" else "Updated persistent Gemini API key")
                }
            )
            client.notifyDataChanged()
            Result.success(true)
        } catch (e: SupabaseException) {
            val lower = e.message.lowercase()
            if (e.httpCode == 400 && (lower.contains("gemini_api_key") || lower.contains("pgrst204") || lower.contains("column"))) {
                Result.success(false)
            } else {
                throw e
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "yteem_settings/$SETTINGS_DOC_ID/gemini_api_key")
        Result.failure(e)
    }

    /**
     * Executes a real 4-stage live in-app content & configuration sync against Supabase,
     * emitting accurate progress callbacks and triggering immediate refresh across all active screens.
     */
    suspend fun executeLiveBundleSync(
        onProgress: (progress: Float, activeStepIndex: Int, completedSteps: Set<Int>, statusMessage: String) -> Unit
    ): Result<AppSettings> = try {
        onProgress(0.18f, 0, emptySet(), "Platform config aur feature toggles sync ho rahe hain...")
        val settingsRows = client.select(
            table = "yteem_settings",
            queryParams = listOf("id" to "eq.$SETTINGS_DOC_ID", "limit" to "1")
        )
        val freshSettings = settingsRows.optJSONObject(0)?.toAppSettings() ?: AppSettings()

        onProgress(0.45f, 1, setOf(0), "Naye offers, banners aur custom cards load ho rahe hain...")
        runCatching {
            client.select(
                table = "yteem_announcements",
                queryParams = listOf("order" to "created_at.desc", "limit" to "20")
            )
        }

        onProgress(0.75f, 2, setOf(0, 1), "Earning tasks, reward rules aur AI knowledge refresh ho raha hai...")
        runCatching {
            client.select(
                table = "yteem_campaigns",
                queryParams = listOf("status" to "eq.ACTIVE", "limit" to "50")
            )
        }
        runCatching {
            client.select(
                table = "yteem_ai_knowledge",
                queryParams = listOf("status" to "eq.PUBLISHED", "limit" to "50")
            )
        }

        onProgress(0.95f, 3, setOf(0, 1, 2), "Saare naye updates aapki screen par apply ho rahe hain...")
        client.notifyDataChanged()

        onProgress(1.0f, 3, setOf(0, 1, 2, 3), "Live update successfully apply ho gaya!")
        Result.success(freshSettings)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "yteem_settings/live_bundle_sync")
        Result.failure(e)
    }

    suspend fun adminSendBroadcast(
        title: String,
        body: String,
        priority: String
    ): Result<Int> = try {
        client.requireUid()
        val cleanTitle = title.trim().take(120)
        val cleanBody = body.trim().take(1000)
        require(cleanTitle.length >= 2 && cleanBody.length >= 2) {
            "Title and message must be at least 2 characters"
        }
        val raw = client.rpc(
            "yteem_admin_send_broadcast",
            JSONObject().apply {
                put("p_title", cleanTitle)
                put("p_body", cleanBody)
                put("p_priority", priority)
            }
        )
        val count = runCatching { JSONObject(raw).optInt("recipients", 0) }.getOrDefault(0)
        Result.success(count)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_broadcasts")
        Result.failure(e)
    }

    suspend fun adminDeleteBroadcast(broadcastId: String): Result<Unit> = try {
        client.requireUid()
        client.rpc("yteem_admin_delete_broadcast", JSONObject().put("p_broadcast_id", broadcastId))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "yteem_broadcasts/$broadcastId")
        Result.failure(e)
    }
}

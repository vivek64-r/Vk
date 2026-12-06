package com.example.data.repository

import com.example.data.model.AppTimestamp
import com.example.data.model.CLAIM_COUNTDOWN_MS
import com.example.data.model.CreatorContactStatus
import com.example.data.model.CreatorRecord
import com.example.data.model.PersonalNote
import com.example.data.model.SubmissionReceipt
import com.example.data.model.TargetPeriod
import com.example.data.model.TargetScope
import com.example.data.model.TargetStatus
import com.example.data.model.TaskCampaign
import com.example.data.model.TaskCategory
import com.example.data.model.TaskComment
import com.example.data.model.TaskLinkValidator
import com.example.data.model.TaskPlatform
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WorkTarget
import com.example.data.model.WorkTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

class WorkRepository(
    private val client: SupabaseRestClient
) {
    fun observeTasks(uid: String, isAdmin: Boolean): Flow<List<WorkTask>> = client.observePolling(intervalMs = 4500L) {
        client.requireUid()
        val params = buildList {
            if (!isAdmin) add("assigned_to_uid" to "eq.$uid")
            add("order" to "created_at.desc")
        }
        client.select("yteem_tasks", params).mapObjects { it.toWorkTask() }
    }

    fun observeTaskComments(taskId: String, uid: String, isAdmin: Boolean): Flow<List<TaskComment>> = client.observePolling(intervalMs = 4000L) {
        client.requireUid()
        val params = buildList {
            add("task_id" to "eq.$taskId")
            if (!isAdmin) add("assigned_to_uid" to "eq.$uid")
            add("order" to "created_at.asc")
        }
        client.select("yteem_task_comments", params).mapObjects { it.toTaskComment() }
    }

    fun observeCreators(uid: String, isAdmin: Boolean): Flow<List<CreatorRecord>> = client.observePolling(intervalMs = 5000L) {
        client.requireUid()
        val params = buildList {
            if (!isAdmin) add("assigned_to_uid" to "eq.$uid")
            add("order" to "created_at.desc")
        }
        client.select("yteem_creators", params).mapObjects { it.toCreatorRecord() }
    }

    fun observeTargets(uid: String, isAdmin: Boolean): Flow<List<WorkTarget>> = client.observePolling(intervalMs = 5000L) {
        client.requireUid()
        val params = buildList {
            if (!isAdmin) add("member_uid" to "eq.$uid")
            add("order" to "created_at.desc")
        }
        client.select("yteem_targets", params).mapObjects { it.toWorkTarget() }
    }

    fun observePersonalNotes(uid: String): Flow<List<PersonalNote>> = client.observePolling(intervalMs = 6000L) {
        client.requireUid()
        client.select("yteem_personal_notes", listOf("user_id" to "eq.$uid", "order" to "updated_at.desc"))
            .mapObjects { it.toPersonalNote() }
    }

    // --- MEMBER TASK ACTIONS ---

    suspend fun updateTaskStatusByMember(taskId: String, status: TaskStatus): Result<Unit> = try {
        client.requireUid()
        client.update(
            "yteem_tasks",
            listOf("id" to "eq.$taskId"),
            JSONObject().apply {
                put("status", status.name)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_tasks/$taskId")
        Result.failure(e)
    }

    suspend fun toggleTaskFlags(taskId: String, isSaved: Boolean, isImportant: Boolean): Result<Unit> = try {
        client.requireUid()
        client.update(
            "yteem_tasks",
            listOf("id" to "eq.$taskId"),
            JSONObject().apply {
                put("is_saved", isSaved)
                put("is_important", isImportant)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_tasks/$taskId")
        Result.failure(e)
    }

    suspend fun saveOrSubmitTask(
        taskId: String,
        submissionText: String,
        proofs: List<String>,
        asDraft: Boolean
    ): Result<Unit> = try {
        client.requireUid()
        val cleanText = submissionText.trim().take(3000)
        val cleanProofs = proofs.take(5)
        if (!asDraft) {
            require(cleanText.isNotEmpty() || cleanProofs.isNotEmpty()) {
                "Please add work description or screenshot proof before submitting"
            }
        }
        val nowIso = AppTimestamp.now().toIsoString()
        val updates = JSONObject().apply {
            put("submission_text", cleanText)
            put("submission_proofs", JSONArray(cleanProofs))
            put("is_draft", asDraft)
            put("status", if (asDraft) TaskStatus.IN_PROGRESS.name else TaskStatus.SUBMITTED.name)
            put("updated_at", nowIso)
            if (!asDraft) put("submitted_at", nowIso)
        }
        client.update("yteem_tasks", listOf("id" to "eq.$taskId"), updates)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_tasks/$taskId")
        Result.failure(e)
    }

    suspend fun addTaskComment(task: WorkTask, author: UserProfile, text: String): Result<Unit> = try {
        val uid = client.requireUid()
        val clean = text.trim().take(1000)
        require(clean.isNotBlank()) { "Comment cannot be empty" }
        client.insert(
            "yteem_task_comments",
            JSONObject().apply {
                put("task_id", task.id)
                put("assigned_to_uid", task.assignedToUid)
                put("author_uid", uid)
                put("author_name", author.fullName.ifBlank { "Member" })
                put("text", clean)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_task_comments")
        Result.failure(e)
    }

    // --- CREATOR REGISTER ---

    suspend fun addCreator(
        existingCreators: List<CreatorRecord>,
        ownerProfile: UserProfile,
        creatorName: String,
        channelName: String,
        channelLink: String,
        category: String,
        notes: String,
        proofImage: String?
    ): Result<Unit> = try {
        client.requireUid()
        val cleanLink = channelLink.trim().take(300)
        val cleanChannel = channelName.trim().take(120)
        require(creatorName.trim().isNotEmpty()) { "Creator name is required" }
        require(cleanChannel.isNotEmpty()) { "Channel name is required" }
        require(cleanLink.length >= 4) { "Valid channel link is required" }

        val duplicate = existingCreators.any {
            it.channelLink.equals(cleanLink, ignoreCase = true) ||
                it.channelName.equals(cleanChannel, ignoreCase = true)
        }
        require(!duplicate) { "Duplicate entry: this channel is already registered" }

        client.rpc(
            "yteem_add_creator",
            JSONObject().apply {
                put("p_creator_name", creatorName.trim().take(100))
                put("p_channel_name", cleanChannel)
                put("p_channel_link", cleanLink)
                put("p_category", category.trim().ifBlank { "General" }.take(60))
                put("p_notes", notes.trim().take(2000))
                put("p_proof_image", proofImage ?: JSONObject.NULL)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "rpc/yteem_add_creator")
        Result.failure(e)
    }

    suspend fun updateCreatorProgress(
        creatorId: String,
        status: CreatorContactStatus,
        notes: String,
        proofImage: String?
    ): Result<Unit> = try {
        client.requireUid()
        val updates = JSONObject().apply {
            put("contact_status", status.name)
            put("notes", notes.trim().take(2000))
            if (!proofImage.isNullOrBlank()) put("proof_image", proofImage)
            put("updated_at", AppTimestamp.now().toIsoString())
        }
        client.update("yteem_creators", listOf("id" to "eq.$creatorId"), updates)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_creators/$creatorId")
        Result.failure(e)
    }

    suspend fun adminVerifyCreator(creatorId: String, verified: Boolean): Result<Unit> = try {
        client.requireUid()
        client.update(
            "yteem_creators",
            listOf("id" to "eq.$creatorId"),
            JSONObject().apply {
                put("verified_by_admin", verified)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_creators/$creatorId")
        Result.failure(e)
    }

    // --- PERSONAL NOTES / CHECKLIST ---

    suspend fun savePersonalNote(uid: String, title: String, content: String, done: Boolean, noteId: String? = null): Result<Unit> = try {
        client.requireUid()
        require(title.trim().isNotEmpty()) { "Note title is required" }
        val nowIso = AppTimestamp.now().toIsoString()
        if (noteId == null) {
            client.insert(
                "yteem_personal_notes",
                JSONObject().apply {
                    put("user_id", uid)
                    put("title", title.trim().take(120))
                    put("content", content.trim().take(2000))
                    put("checklist_done", done)
                }
            )
        } else {
            client.update(
                "yteem_personal_notes",
                listOf("id" to "eq.$noteId"),
                JSONObject().apply {
                    put("title", title.trim().take(120))
                    put("content", content.trim().take(2000))
                    put("checklist_done", done)
                    put("updated_at", nowIso)
                }
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "yteem_personal_notes")
        Result.failure(e)
    }

    suspend fun deletePersonalNote(uid: String, noteId: String): Result<Unit> = try {
        client.requireUid()
        client.delete("yteem_personal_notes", listOf("id" to "eq.$noteId", "user_id" to "eq.$uid"))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "yteem_personal_notes/$noteId")
        Result.failure(e)
    }

    // --- ADMIN WORK CONTROL ---

    suspend fun adminAssignTasks(
        adminActor: UserProfile,
        assignees: List<UserProfile>,
        title: String,
        instructions: String,
        priority: TaskPriority,
        deadlineAt: AppTimestamp,
        rewardAmount: Long,
        attachmentData: String?
    ): Result<Unit> = try {
        val actorUid = client.requireUid()
        require(assignees.isNotEmpty()) { "Select at least one member" }
        require(title.trim().length >= 2) { "Task title is required" }
        require(rewardAmount in 0L..1_000_000L) { "Reward amount must be between ₹0 and ₹10,00,000" }

        val safeReward = rewardAmount.coerceIn(0L, 1_000_000L)
        val taskRows = JSONArray()
        val notifRows = JSONArray()
        assignees.take(25).forEachIndexed { idx, member ->
            val code = "WT${(1000 + abs((System.currentTimeMillis().toString() + member.uid + idx).hashCode()) % 8999)}"
            taskRows.put(
                JSONObject().apply {
                    put("task_code", code)
                    put("title", title.trim().take(160))
                    put("instructions", instructions.trim().take(4000))
                    put("assigned_by_uid", actorUid)
                    put("assigned_by_name", adminActor.fullName.ifBlank { "yteem Team" }.take(80))
                    put("assigned_to_uid", member.uid)
                    put("assigned_to_code", member.memberCode)
                    put("assigned_to_name", member.fullName.ifBlank { "Member" }.take(80))
                    put("priority", priority.name)
                    put("status", TaskStatus.PENDING.name)
                    put("deadline_at", deadlineAt.toIsoString())
                    if (!attachmentData.isNullOrBlank()) put("attachment_data", attachmentData)
                    put("submission_proofs", JSONArray())
                    put("is_draft", false)
                    put("is_saved", false)
                    put("is_important", false)
                    put("reward_amount", safeReward)
                }
            )
            notifRows.put(
                JSONObject().apply {
                    put("member_uid", member.uid)
                    put("type", "NEW_TASK")
                    put("title", "New Task $code: ${title.trim().take(60)}".take(120))
                    put("body", "Priority ${priority.name} · Reward ₹$safeReward".take(500))
                    put("read", false)
                }
            )
        }
        client.insertBatch("yteem_tasks", taskRows)
        client.insertBatch("yteem_notifications", notifRows)
        client.insert(
            "yteem_audit_logs",
            JSONObject().apply {
                put("actor_uid", actorUid)
                put("actor_name", adminActor.fullName.ifBlank { "Admin" })
                put("action", "ASSIGN_TASK")
                put("target_type", "TASK")
                put("target_id", assignees.joinToString(",") { it.memberCode }.take(120))
                put("details", "Assigned '${title.trim().take(60)}' to ${assignees.size} member(s)")
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_tasks")
        Result.failure(e)
    }

    suspend fun adminVerifyTask(
        adminActor: UserProfile,
        task: WorkTask,
        approve: Boolean,
        remarks: String,
        rejectionReason: String = ""
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_verify_task",
            JSONObject().apply {
                put("p_task_id", task.id)
                put("p_approve", approve)
                put("p_remarks", remarks.trim().take(1000))
                put("p_rejection_reason", rejectionReason.trim().take(1000))
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rpc/yteem_admin_verify_task")
        Result.failure(e)
    }

    suspend fun adminCancelTask(adminActor: UserProfile, task: WorkTask): Result<Unit> = try {
        val actorUid = client.requireUid()
        client.update(
            "yteem_tasks",
            listOf("id" to "eq.${task.id}"),
            JSONObject().apply {
                put("status", TaskStatus.CANCELLED.name)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        client.insert(
            "yteem_audit_logs",
            JSONObject().apply {
                put("actor_uid", actorUid)
                put("actor_name", adminActor.fullName.ifBlank { "Admin" })
                put("action", "CANCEL_TASK")
                put("target_type", "TASK")
                put("target_id", task.id)
                put("details", "Cancelled ${task.taskCode}")
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_tasks/${task.id}")
        Result.failure(e)
    }

    suspend fun adminSaveTarget(
        adminActor: UserProfile,
        member: UserProfile,
        title: String,
        period: TargetPeriod,
        scope: TargetScope,
        targetValue: Long,
        achievedValue: Long,
        bonusAmount: Long,
        deadlineAt: AppTimestamp,
        existingTargetId: String? = null
    ): Result<Unit> = try {
        val actorUid = client.requireUid()
        val cleanTitle = title.trim().take(120)
        require(cleanTitle.length >= 2) { "Target title must be at least 2 characters" }
        val safeTarget = targetValue.coerceIn(1L, 1_000_000L)
        val safeAchieved = achievedValue.coerceIn(0L, 1_000_000L)
        val safeBonus = bonusAmount.coerceIn(0L, 1_000_000L)
        val status = if (safeAchieved >= safeTarget) TargetStatus.COMPLETED.name else TargetStatus.ACTIVE.name

        if (existingTargetId == null) {
            client.insert(
                "yteem_targets",
                JSONObject().apply {
                    put("member_uid", member.uid)
                    put("member_code", member.memberCode)
                    put("title", cleanTitle)
                    put("period_type", period.name)
                    put("scope_type", scope.name)
                    put("target_value", safeTarget)
                    put("achieved_value", safeAchieved)
                    put("bonus_amount", safeBonus)
                    put("status", status)
                    put("deadline_at", deadlineAt.toIsoString())
                }
            )
        } else {
            client.update(
                "yteem_targets",
                listOf("id" to "eq.$existingTargetId"),
                JSONObject().apply {
                    put("title", cleanTitle)
                    put("period_type", period.name)
                    put("target_value", safeTarget)
                    put("achieved_value", safeAchieved)
                    put("bonus_amount", safeBonus)
                    put("status", status)
                    put("deadline_at", deadlineAt.toIsoString())
                    put("updated_at", AppTimestamp.now().toIsoString())
                }
            )
        }
        client.insert(
            "yteem_notifications",
            JSONObject().apply {
                put("member_uid", member.uid)
                put("type", "TARGET_CHANGE")
                put("title", "Target Updated: ${cleanTitle.take(60)}".take(120))
                put("body", "Progress: $safeAchieved / $safeTarget (${period.name})".take(500))
                put("read", false)
            }
        )
        client.insert(
            "yteem_audit_logs",
            JSONObject().apply {
                put("actor_uid", actorUid)
                put("actor_name", adminActor.fullName.ifBlank { "Admin" })
                put("action", "SAVE_TARGET")
                put("target_type", "TARGET")
                put("target_id", existingTargetId ?: member.uid)
                put("details", "${member.memberCode}: $achievedValue/$targetValue")
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "yteem_targets")
        Result.failure(e)
    }

    // --- ADVANCED CREATOR TASK CAMPAIGNS & LINK SUBMISSIONS ---

    fun observeCampaigns(isAdmin: Boolean): Flow<List<TaskCampaign>> = client.observePolling(intervalMs = 4500L) {
        client.requireUid()
        val params = buildList {
            if (!isAdmin) add("enabled" to "eq.true")
            add("order" to "created_at.desc")
        }
        client.select("yteem_task_campaigns", params).mapObjects { it.toTaskCampaign() }
    }

    fun observeSubmissions(uid: String, isAdmin: Boolean): Flow<List<TaskSubmission>> = client.observePolling(intervalMs = 4500L) {
        client.requireUid()
        val params = buildList {
            if (!isAdmin) add("creator_uid" to "eq.$uid")
            add("order" to "created_at.desc")
        }
        client.select("yteem_task_submissions", params).mapObjects { it.toTaskSubmission() }
    }

    suspend fun submitCampaignLink(campaign: TaskCampaign, rawLink: String): Result<SubmissionReceipt> = try {
        client.requireUid()
        val clean = rawLink.trim()
        val validationError = TaskLinkValidator.validatePlatformLink(campaign.platformEnum, clean)
        require(validationError == null) { validationError ?: "Invalid link" }

        val raw = client.rpc(
            "yteem_submit_campaign_task",
            JSONObject().apply {
                put("p_campaign_id", campaign.id)
                put("p_link", clean)
            }
        )
        val json = runCatching { JSONObject(raw) }.getOrNull()
        val subId = json?.optString("id", "").orEmpty()
        val code = json?.optString("submission_code", "SB1001").orEmpty().ifBlank { "SB1001" }
        val reward = json?.optLong("calculated_reward", campaign.rewardAmount) ?: campaign.rewardAmount
        val unlockTs = json?.optString("claim_unlock_at", "")?.takeIf { it.isNotBlank() }?.let { AppTimestamp.parseIso(it)?.toDate()?.time }
        val createdTs = json?.optString("created_at", "")?.takeIf { it.isNotBlank() }?.let { AppTimestamp.parseIso(it)?.toDate()?.time }
        val effectiveUnlockMs = unlockTs
            ?: createdTs?.let { it + CLAIM_COUNTDOWN_MS }
            ?: (ServerClock.currentTimeMillis() + CLAIM_COUNTDOWN_MS)

        Result.success(
            SubmissionReceipt(
                id = subId,
                submissionCode = code,
                platform = campaign.platformEnum,
                category = campaign.categoryEnum,
                campaignTitle = campaign.title,
                calculatedReward = reward,
                claimUnlockAtMillis = effectiveUnlockMs
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "rpc/yteem_submit_campaign_task")
        Result.failure(e)
    }

    suspend fun submitDirectTask(
        platform: TaskPlatform,
        category: TaskCategory,
        selectedCampaign: TaskCampaign?,
        rawLink: String
    ): Result<SubmissionReceipt> {
        if (selectedCampaign != null) {
            return submitCampaignLink(selectedCampaign, rawLink)
        }
        return try {
            client.requireUid()
            val clean = rawLink.trim()
            val validationError = TaskLinkValidator.validatePlatformLink(platform, clean)
            require(validationError == null) { validationError ?: "Invalid link" }

            val raw = client.rpc(
                "yteem_submit_direct_task",
                JSONObject().apply {
                    put("p_platform", platform.name)
                    put("p_category", category.name)
                    put("p_link", clean)
                }
            )
            val json = runCatching { JSONObject(raw) }.getOrNull()
            val subId = json?.optString("id", "").orEmpty()
            val code = json?.optString("submission_code", "SB1001").orEmpty().ifBlank { "SB1001" }
            val reward = json?.optLong("calculated_reward", 0L) ?: 0L
            val unlockTs = json?.optString("claim_unlock_at", "")?.takeIf { it.isNotBlank() }?.let { AppTimestamp.parseIso(it)?.toDate()?.time }
            val createdTs = json?.optString("created_at", "")?.takeIf { it.isNotBlank() }?.let { AppTimestamp.parseIso(it)?.toDate()?.time }
            val effectiveUnlockMs = unlockTs
                ?: createdTs?.let { it + CLAIM_COUNTDOWN_MS }
                ?: (ServerClock.currentTimeMillis() + CLAIM_COUNTDOWN_MS)

            Result.success(
                SubmissionReceipt(
                    id = subId,
                    submissionCode = code,
                    platform = platform,
                    category = category,
                    campaignTitle = "${platform.displayName} ${category.displayName}",
                    calculatedReward = reward,
                    claimUnlockAtMillis = effectiveUnlockMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rpc/yteem_submit_direct_task")
            Result.failure(e)
        }
    }

    suspend fun claimSubmissionReward(submissionId: String): Result<Long> = try {
        client.requireUid()
        val raw = client.rpc(
            "yteem_claim_submission_reward",
            JSONObject().put("p_submission_id", submissionId)
        )
        val reward = runCatching { JSONObject(raw).optLong("reward", 0L) }.getOrDefault(0L)
        Result.success(reward)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "rpc/yteem_claim_submission_reward")
        Result.failure(e)
    }

    suspend fun claimReferralCode(referralCode: String): Result<String> = try {
        client.requireUid()
        val clean = referralCode.trim().uppercase()
        require(clean.length >= 3) { "Enter a valid referral code (e.g. YT1001)" }
        val raw = client.rpc(
            "yteem_claim_referral_code",
            JSONObject().put("p_referral_code", clean)
        )
        val refCode = runCatching { JSONObject(raw).optString("referred_by", clean) }.getOrDefault(clean)
        Result.success(refCode)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "rpc/yteem_claim_referral_code")
        Result.failure(e)
    }

    suspend fun updateCreatorSocialLinks(
        uid: String,
        instagramHandle: String?,
        youtubeUrl: String?,
        facebookUrl: String?
    ): Result<Unit> = try {
        client.requireUid()
        client.update(
            "yteem_users",
            listOf("uid" to "eq.$uid"),
            JSONObject().apply {
                put("instagram_handle", instagramHandle?.trim()?.take(80)?.ifBlank { null } ?: JSONObject.NULL)
                put("youtube_channel_url", youtubeUrl?.trim()?.take(240)?.ifBlank { null } ?: JSONObject.NULL)
                put("facebook_profile_url", facebookUrl?.trim()?.take(240)?.ifBlank { null } ?: JSONObject.NULL)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_users/$uid")
        Result.failure(e)
    }

    suspend fun adminSaveCampaign(
        adminActor: UserProfile,
        platform: TaskPlatform,
        category: TaskCategory,
        title: String,
        instructions: String,
        videoUrl: String?,
        rewardAmount: Long,
        useFollowerChart: Boolean,
        enabled: Boolean,
        deadlineAt: AppTimestamp?,
        existingCampaignId: String? = null
    ): Result<Unit> = try {
        val actorUid = client.requireUid()
        val cleanTitle = title.trim().take(160)
        require(cleanTitle.length >= 3) { "Task title must be at least 3 characters" }
        val safeReward = rewardAmount.coerceIn(0L, 10_000_000L)
        val cleanVideo = videoUrl?.trim()?.take(500)?.ifBlank { null }
        val autoChart = useFollowerChart || (platform == TaskPlatform.INSTAGRAM && category == TaskCategory.STORY_TASK)
        val nowIso = AppTimestamp.now().toIsoString()

        if (existingCampaignId == null) {
            val code = "${platform.shortTag}${1000 + abs((System.currentTimeMillis().toString() + cleanTitle).hashCode()) % 8999}"
            client.insert(
                "yteem_task_campaigns",
                JSONObject().apply {
                    put("campaign_code", code)
                    put("platform", platform.name)
                    put("category", category.name)
                    put("title", cleanTitle)
                    put("instructions", instructions.trim().take(4000))
                    put("video_url", cleanVideo ?: JSONObject.NULL)
                    put("reward_amount", safeReward)
                    put("use_follower_chart", autoChart)
                    put("enabled", enabled)
                    put("deadline_at", deadlineAt?.toIsoString() ?: JSONObject.NULL)
                    put("created_by_uid", actorUid)
                }
            )
            client.insert(
                "yteem_audit_logs",
                JSONObject().apply {
                    put("actor_uid", actorUid)
                    put("actor_name", adminActor.fullName.ifBlank { "Admin" })
                    put("action", "CREATE_CAMPAIGN")
                    put("target_type", "CAMPAIGN")
                    put("target_id", code)
                    put("details", "${platform.displayName} ${category.displayName}: $cleanTitle")
                }
            )
        } else {
            client.update(
                "yteem_task_campaigns",
                listOf("id" to "eq.$existingCampaignId"),
                JSONObject().apply {
                    put("platform", platform.name)
                    put("category", category.name)
                    put("title", cleanTitle)
                    put("instructions", instructions.trim().take(4000))
                    put("video_url", cleanVideo ?: JSONObject.NULL)
                    put("reward_amount", safeReward)
                    put("use_follower_chart", autoChart)
                    put("enabled", enabled)
                    put("deadline_at", deadlineAt?.toIsoString() ?: JSONObject.NULL)
                    put("updated_at", nowIso)
                }
            )
            client.insert(
                "yteem_audit_logs",
                JSONObject().apply {
                    put("actor_uid", actorUid)
                    put("actor_name", adminActor.fullName.ifBlank { "Admin" })
                    put("action", "EDIT_CAMPAIGN")
                    put("target_type", "CAMPAIGN")
                    put("target_id", existingCampaignId)
                    put("details", "Updated ${platform.displayName} task: $cleanTitle")
                }
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "yteem_task_campaigns")
        Result.failure(e)
    }

    suspend fun adminToggleCampaignEnabled(
        adminActor: UserProfile,
        campaign: TaskCampaign,
        enabled: Boolean
    ): Result<Unit> = try {
        val actorUid = client.requireUid()
        client.update(
            "yteem_task_campaigns",
            listOf("id" to "eq.${campaign.id}"),
            JSONObject().apply {
                put("enabled", enabled)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        client.insert(
            "yteem_audit_logs",
            JSONObject().apply {
                put("actor_uid", actorUid)
                put("actor_name", adminActor.fullName.ifBlank { "Admin" })
                put("action", if (enabled) "ENABLE_CAMPAIGN" else "DISABLE_CAMPAIGN")
                put("target_type", "CAMPAIGN")
                put("target_id", campaign.id)
                put("details", "${campaign.campaignCode} -> ${if (enabled) "ENABLED" else "DISABLED"}")
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_task_campaigns/${campaign.id}")
        Result.failure(e)
    }

    suspend fun adminDeleteCampaign(adminActor: UserProfile, campaign: TaskCampaign): Result<Unit> = try {
        val actorUid = client.requireUid()
        client.delete("yteem_task_campaigns", listOf("id" to "eq.${campaign.id}"))
        client.insert(
            "yteem_audit_logs",
            JSONObject().apply {
                put("actor_uid", actorUid)
                put("actor_name", adminActor.fullName.ifBlank { "Admin" })
                put("action", "DELETE_CAMPAIGN")
                put("target_type", "CAMPAIGN")
                put("target_id", campaign.id)
                put("details", "Deleted ${campaign.campaignCode}: ${campaign.title}")
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "yteem_task_campaigns/${campaign.id}")
        Result.failure(e)
    }

    suspend fun adminReviewSubmission(
        submissionId: String,
        approve: Boolean,
        finalReward: Long?,
        remarks: String,
        rejectionReason: String
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_review_submission",
            JSONObject().apply {
                put("p_submission_id", submissionId)
                put("p_approve", approve)
                put("p_final_reward", finalReward ?: JSONObject.NULL)
                put("p_remarks", remarks.trim().take(1000))
                put("p_rejection_reason", rejectionReason.trim().take(1000))
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rpc/yteem_admin_review_submission")
        Result.failure(e)
    }

    suspend fun adminVerifyMemberFollowers(
        targetUid: String,
        followers: Long,
        verified: Boolean
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_verify_followers",
            JSONObject().apply {
                put("p_target_uid", targetUid)
                put("p_followers", followers.coerceAtLeast(0L))
                put("p_verified", verified)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rpc/yteem_admin_verify_followers")
        Result.failure(e)
    }
}

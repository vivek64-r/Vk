package com.example.data.repository

import com.example.data.model.CreatorContactStatus
import com.example.data.model.CreatorRecord
import com.example.data.model.PersonalNote
import com.example.data.model.TargetPeriod
import com.example.data.model.TargetScope
import com.example.data.model.TargetStatus
import com.example.data.model.TaskComment
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.TxDirection
import com.example.data.model.TxReasonCategory
import com.example.data.model.TxStatus
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WorkTarget
import com.example.data.model.WorkTask
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class WorkRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeTasks(uid: String, isAdmin: Boolean): Flow<List<WorkTask>> = flow {
        requireUserId()
        val query = if (isAdmin) {
            db.collection("tasks")
        } else {
            db.collection("tasks").whereEqualTo("assignedToUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(WorkTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "tasks", uid)
                    throw error
                }
        )
    }

    fun observeTaskComments(taskId: String, uid: String, isAdmin: Boolean): Flow<List<TaskComment>> = flow {
        requireUserId()
        val path = "tasks/$taskId/comments"
        val query = if (isAdmin) {
            db.collection("tasks").document(taskId).collection("comments")
        } else {
            db.collection("tasks").document(taskId).collection("comments").whereEqualTo("assignedToUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(TaskComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeCreators(uid: String, isAdmin: Boolean): Flow<List<CreatorRecord>> = flow {
        requireUserId()
        val query = if (isAdmin) {
            db.collection("creators")
        } else {
            db.collection("creators").whereEqualTo("assignedToUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(CreatorRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "creators", uid)
                    throw error
                }
        )
    }

    fun observeTargets(uid: String, isAdmin: Boolean): Flow<List<WorkTarget>> = flow {
        requireUserId()
        val query = if (isAdmin) {
            db.collection("targets")
        } else {
            db.collection("targets").whereEqualTo("memberUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(WorkTarget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "targets", uid)
                    throw error
                }
        )
    }

    fun observePersonalNotes(uid: String): Flow<List<PersonalNote>> = flow {
        requireUserId()
        val path = "users/$uid/personalNotes"
        emitAll(
            db.collection("users").document(uid).collection("personalNotes")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PersonalNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    // --- MEMBER TASK ACTIONS ---

    suspend fun updateTaskStatusByMember(taskId: String, status: TaskStatus): Result<Unit> = try {
        requireUserId()
        db.collection("tasks").document(taskId).update(
            mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "tasks/$taskId")
        Result.failure(e)
    }

    suspend fun toggleTaskFlags(taskId: String, isSaved: Boolean, isImportant: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("tasks").document(taskId).update(
            mapOf(
                "isSaved" to isSaved,
                "isImportant" to isImportant,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "tasks/$taskId")
        Result.failure(e)
    }

    suspend fun saveOrSubmitTask(
        taskId: String,
        submissionText: String,
        proofs: List<String>,
        asDraft: Boolean
    ): Result<Unit> = try {
        requireUserId()
        val cleanText = submissionText.trim().take(3000)
        val cleanProofs = proofs.take(5)
        if (!asDraft) {
            require(cleanText.isNotEmpty() || cleanProofs.isNotEmpty()) {
                "Please add work description or screenshot proof before submitting"
            }
        }
        val updates = mutableMapOf<String, Any>(
            "submissionText" to cleanText,
            "submissionProofs" to cleanProofs,
            "isDraft" to asDraft,
            "status" to if (asDraft) TaskStatus.IN_PROGRESS.name else TaskStatus.SUBMITTED.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!asDraft) {
            updates["submittedAt"] = FieldValue.serverTimestamp()
        }
        db.collection("tasks").document(taskId).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "tasks/$taskId")
        Result.failure(e)
    }

    suspend fun addTaskComment(task: WorkTask, author: UserProfile, text: String): Result<Unit> = try {
        val uid = requireUserId()
        val clean = text.trim().take(1000)
        require(clean.isNotBlank()) { "Comment cannot be empty" }
        db.collection("tasks").document(task.id).collection("comments").document().set(
            mapOf(
                "taskId" to task.id,
                "assignedToUid" to task.assignedToUid,
                "authorUid" to uid,
                "authorName" to author.fullName,
                "text" to clean,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "tasks/${task.id}/comments")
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
        val uid = requireUserId()
        val cleanLink = channelLink.trim().take(300)
        val cleanChannel = channelName.trim().take(120)
        require(creatorName.trim().isNotEmpty()) { "Creator name is required" }
        require(cleanChannel.isNotEmpty()) { "Channel name is required" }
        require(cleanLink.length >= 4) { "Valid channel link is required" }

        val duplicate = existingCreators.any {
            it.channelLink.equals(cleanLink, ignoreCase = true) ||
                it.channelName.equals(cleanChannel, ignoreCase = true)
        }
        require(!duplicate) { "Duplicate entry: this YouTube channel is already registered" }

        val ref = db.collection("creators").document()
        val code = "CR${(1000 + abs(ref.id.hashCode()) % 8999)}"
        val payload = mapOf(
            "creatorCode" to code,
            "creatorName" to creatorName.trim().take(100),
            "channelName" to cleanChannel,
            "channelLink" to cleanLink,
            "category" to category.trim().ifBlank { "General" }.take(60),
            "assignedToUid" to ownerProfile.uid,
            "assignedToCode" to ownerProfile.memberCode,
            "contactStatus" to CreatorContactStatus.PENDING.name,
            "notes" to notes.trim().take(2000),
            "proofImage" to proofImage,
            "verifiedByAdmin" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        val batch = db.batch()
        batch.set(ref, payload)
        if (ownerProfile.uid == uid) {
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "totalCreators" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "creators")
        Result.failure(e)
    }

    suspend fun updateCreatorProgress(
        creatorId: String,
        status: CreatorContactStatus,
        notes: String,
        proofImage: String?
    ): Result<Unit> = try {
        requireUserId()
        val updates = mutableMapOf<String, Any>(
            "contactStatus" to status.name,
            "notes" to notes.trim().take(2000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!proofImage.isNullOrBlank()) updates["proofImage"] = proofImage
        db.collection("creators").document(creatorId).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "creators/$creatorId")
        Result.failure(e)
    }

    suspend fun adminVerifyCreator(creatorId: String, verified: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("creators").document(creatorId).update(
            mapOf("verifiedByAdmin" to verified, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "creators/$creatorId")
        Result.failure(e)
    }

    // --- PERSONAL NOTES / CHECKLIST ---

    suspend fun savePersonalNote(uid: String, title: String, content: String, done: Boolean, noteId: String? = null): Result<Unit> = try {
        requireUserId()
        require(title.trim().isNotEmpty()) { "Note title is required" }
        val col = db.collection("users").document(uid).collection("personalNotes")
        if (noteId == null) {
            col.document().set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(120),
                    "content" to content.trim().take(2000),
                    "checklistDone" to done,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            col.document(noteId).update(
                mapOf(
                    "title" to title.trim().take(120),
                    "content" to content.trim().take(2000),
                    "checklistDone" to done,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$uid/personalNotes")
        Result.failure(e)
    }

    suspend fun deletePersonalNote(uid: String, noteId: String): Result<Unit> = try {
        requireUserId()
        db.collection("users").document(uid).collection("personalNotes").document(noteId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$uid/personalNotes/$noteId")
        Result.failure(e)
    }

    // --- ADMIN WORK CONTROL ---

    suspend fun adminAssignTasks(
        adminActor: UserProfile,
        assignees: List<UserProfile>,
        title: String,
        instructions: String,
        priority: TaskPriority,
        deadlineAt: Timestamp,
        rewardAmount: Long,
        attachmentData: String?
    ): Result<Unit> = try {
        val actorUid = requireUserId()
        require(assignees.isNotEmpty()) { "Select at least one member" }
        require(title.trim().length >= 2) { "Task title is required" }

        require(rewardAmount in 0L..1_000_000L) { "Reward amount must be between ₹0 and ₹10,00,000" }

        val batch = db.batch()
        assignees.take(25).forEachIndexed { idx, member ->
            val taskRef = db.collection("tasks").document()
            val code = "WT${(1000 + abs((taskRef.id.hashCode() + idx)) % 8999)}"
            val safeReward = rewardAmount.coerceIn(0L, 1_000_000L)
            val payload = mapOf(
                "taskCode" to code,
                "title" to title.trim().take(160),
                "instructions" to instructions.trim().take(4000),
                "assignedByUid" to actorUid,
                "assignedByName" to adminActor.fullName.ifBlank { "Admin" }.take(80),
                "assignedToUid" to member.uid,
                "assignedToCode" to member.memberCode,
                "assignedToName" to member.fullName.ifBlank { "Member" }.take(80),
                "priority" to priority.name,
                "status" to TaskStatus.PENDING.name,
                "deadlineAt" to deadlineAt,
                "attachmentData" to attachmentData,
                "submissionProofs" to emptyList<String>(),
                "isDraft" to false,
                "isSaved" to false,
                "isImportant" to false,
                "rewardAmount" to safeReward,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(taskRef, payload)

            val nRef = db.collection("notifications").document()
            batch.set(
                nRef,
                mapOf(
                    "memberUid" to member.uid,
                    "type" to "NEW_TASK",
                    "title" to "New Task $code: ${title.trim().take(60)}".take(120),
                    "body" to "Priority ${priority.name} · Reward ₹$safeReward".take(500),
                    "refId" to taskRef.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        val logRef = db.collection("auditLogs").document()
        batch.set(
            logRef,
            mapOf(
                "actorUid" to actorUid,
                "actorName" to adminActor.fullName,
                "action" to "ASSIGN_TASK",
                "targetType" to "TASK",
                "targetId" to assignees.joinToString(",") { it.memberCode }.take(120),
                "details" to "Assigned '${title.trim().take(60)}' to ${assignees.size} member(s)",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "tasks")
        Result.failure(e)
    }

    suspend fun adminVerifyTask(
        adminActor: UserProfile,
        task: WorkTask,
        approve: Boolean,
        remarks: String,
        rejectionReason: String = ""
    ): Result<Unit> = try {
        val actorUid = requireUserId()
        val memberWalletRef = db.collection("wallets").document(task.assignedToUid)
        val walletSnap = memberWalletRef.get().await()
        val currentWallet = walletSnap.toObject(Wallet::class.java)

        val cleanRemarks = remarks.trim().take(1000)
        val cleanRejectReason = rejectionReason.trim().ifBlank { cleanRemarks }.take(1000)

        val batch = db.batch()
        val newStatus = if (approve) TaskStatus.APPROVED.name else TaskStatus.REJECTED.name
        val taskUpdates = mutableMapOf<String, Any>(
            "status" to newStatus,
            "adminRemarks" to cleanRemarks,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!approve) {
            taskUpdates["rejectionReason"] = cleanRejectReason
        }
        batch.update(db.collection("tasks").document(task.id), taskUpdates)

        if (approve) {
            batch.update(
                db.collection("users").document(task.assignedToUid),
                mapOf(
                    "totalCompletedWork" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (task.rewardAmount > 0L && currentWallet != null) {
                val prevBal = currentWallet.availableBalance
                val newBal = prevBal + task.rewardAmount
                batch.update(
                    memberWalletRef,
                    mapOf(
                        "availableBalance" to newBal,
                        "totalEarning" to (currentWallet.totalEarning + task.rewardAmount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val txRef = db.collection("transactions").document()
                batch.set(
                    txRef,
                    mapOf(
                        "txCode" to "TX${(1000 + abs(txRef.id.hashCode()) % 8999)}",
                        "memberUid" to task.assignedToUid,
                        "memberCode" to task.assignedToCode,
                        "amount" to task.rewardAmount,
                        "direction" to TxDirection.CREDIT.name,
                        "reasonCategory" to TxReasonCategory.WORK_REWARD.name,
                        "reasonNote" to "Approved task ${task.taskCode}".take(300),
                        "previousBalance" to prevBal,
                        "newBalance" to newBal,
                        "adminUid" to actorUid,
                        "status" to TxStatus.COMPLETED.name,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }

        val notifBody = if (approve) {
            ("Approved! ${if (task.rewardAmount > 0) "Credited ₹${task.rewardAmount}" else cleanRemarks.ifBlank { "Great work!" }}").take(500)
        } else {
            cleanRejectReason.ifBlank { "Task requires revision. Check Admin remarks." }.take(500)
        }

        val nRef = db.collection("notifications").document()
        batch.set(
            nRef,
            mapOf(
                "memberUid" to task.assignedToUid,
                "type" to if (approve) "WORK_APPROVED" else "WORK_REJECTED",
                "title" to (if (approve) "Work Approved: ${task.taskCode}" else "Work Rejected: ${task.taskCode}").take(120),
                "body" to notifBody,
                "refId" to task.id,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        val logRef = db.collection("auditLogs").document()
        batch.set(
            logRef,
            mapOf(
                "actorUid" to actorUid,
                "actorName" to adminActor.fullName,
                "action" to if (approve) "APPROVE_TASK" else "REJECT_TASK",
                "targetType" to "TASK",
                "targetId" to task.id,
                "details" to "${task.taskCode} -> $newStatus",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "tasks/${task.id}")
        Result.failure(e)
    }

    suspend fun adminCancelTask(adminActor: UserProfile, task: WorkTask): Result<Unit> = try {
        val actorUid = requireUserId()
        val batch = db.batch()
        batch.update(
            db.collection("tasks").document(task.id),
            mapOf("status" to TaskStatus.CANCELLED.name, "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.set(
            db.collection("auditLogs").document(),
            mapOf(
                "actorUid" to actorUid,
                "actorName" to adminActor.fullName,
                "action" to "CANCEL_TASK",
                "targetType" to "TASK",
                "targetId" to task.id,
                "details" to "Cancelled ${task.taskCode}",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "tasks/${task.id}")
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
        deadlineAt: Timestamp,
        existingTargetId: String? = null
    ): Result<Unit> = try {
        val actorUid = requireUserId()
        val cleanTitle = title.trim().take(120)
        require(cleanTitle.length >= 2) { "Target title must be at least 2 characters" }
        val safeTarget = targetValue.coerceIn(1L, 1_000_000L)
        val safeAchieved = achievedValue.coerceIn(0L, 1_000_000L)
        val safeBonus = bonusAmount.coerceIn(0L, 1_000_000L)
        val status = when {
            safeAchieved >= safeTarget -> TargetStatus.COMPLETED.name
            else -> TargetStatus.ACTIVE.name
        }
        val batch = db.batch()
        if (existingTargetId == null) {
            val tRef = db.collection("targets").document()
            batch.set(
                tRef,
                mapOf(
                    "memberUid" to member.uid,
                    "memberCode" to member.memberCode,
                    "title" to cleanTitle,
                    "periodType" to period.name,
                    "scopeType" to scope.name,
                    "targetValue" to safeTarget,
                    "achievedValue" to safeAchieved,
                    "bonusAmount" to safeBonus,
                    "status" to status,
                    "deadlineAt" to deadlineAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.update(
                db.collection("targets").document(existingTargetId),
                mapOf(
                    "title" to cleanTitle,
                    "periodType" to period.name,
                    "targetValue" to safeTarget,
                    "achievedValue" to safeAchieved,
                    "bonusAmount" to safeBonus,
                    "status" to status,
                    "deadlineAt" to deadlineAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.set(
            db.collection("notifications").document(),
            mapOf(
                "memberUid" to member.uid,
                "type" to "TARGET_CHANGE",
                "title" to "Target Updated: ${cleanTitle.take(60)}".take(120),
                "body" to "Progress: $safeAchieved / $safeTarget (${period.name})".take(500),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("auditLogs").document(),
            mapOf(
                "actorUid" to actorUid,
                "actorName" to adminActor.fullName,
                "action" to "SAVE_TARGET",
                "targetType" to "TARGET",
                "targetId" to (existingTargetId ?: member.uid),
                "details" to "${member.memberCode}: $achievedValue/$targetValue",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "targets")
        Result.failure(e)
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: (error as? Exception) ?: return
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
    }
}

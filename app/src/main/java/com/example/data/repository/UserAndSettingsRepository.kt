package com.example.data.repository

import android.os.Build
import com.example.data.model.AdminCredential
import com.example.data.model.AdminUserNote
import com.example.data.model.Announcement
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.AuditLog
import com.example.data.model.MemberRole
import com.example.data.model.MemberStatus
import com.example.data.model.PrivateCredential
import com.example.data.model.SupportTicket
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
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

class UserAndSettingsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "kumarviky078@gmail.com"
        const val SETTINGS_DOC_ID = "global"
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    private fun isCurrentUserBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun deviceLabel(): String = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android Device" }.take(80)

    fun observeAppSettings(): Flow<AppSettings> = flow {
        val uid = requireUserId()
        val path = "appSettings/$SETTINGS_DOC_ID"
        emitAll(
            db.collection("appSettings").document(SETTINGS_DOC_ID)
                .snapshots()
                .map { snap ->
                    snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppSettings(id = SETTINGS_DOC_ID)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeMyAdminCredentials(uid: String): Flow<AdminCredential?> = flow {
        requireUserId()
        val path = "users/$uid/privateSecurity/adminCredentials"
        emitAll(
            db.collection("users").document(uid)
                .collection("privateSecurity").document("adminCredentials")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AdminCredential::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeMySecurityCredentials(uid: String): Flow<PrivateCredential?> = flow {
        requireUserId()
        val path = "users/$uid/privateSecurity/credentials"
        emitAll(
            db.collection("users").document(uid)
                .collection("privateSecurity").document("credentials")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PrivateCredential::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeAllMembers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.memberCode }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> = flow {
        requireUserId()
        val path = "notifications"
        emitAll(
            db.collection(path)
                .whereEqualTo("memberUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeSupportTickets(uid: String, isAdmin: Boolean): Flow<List<SupportTicket>> = flow {
        requireUserId()
        val path = "supportTickets"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("memberUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = requireUserId()
        val path = "announcements"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        val path = "auditLogs"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun bootstrapAdminIfEligible(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            if (isCurrentUserBootstrappedAdmin()) {
                val adminRef = db.collection("admins").document(uid)
                if (!adminRef.get().await().exists()) {
                    adminRef.set(
                        mapOf(
                            "uid" to uid,
                            "email" to (auth.currentUser?.email ?: BOOTSTRAPPED_ADMIN_EMAIL),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                val settingsRef = db.collection("appSettings").document(SETTINGS_DOC_ID)
                if (!settingsRef.get().await().exists()) {
                    settingsRef.set(
                        mapOf(
                            "appName" to "yteem",
                            "announcement" to "Welcome to yteem — Build Luxury Life! Stay active on tasks and creator outreach.",
                            "maintenanceMode" to false,
                            "allowRegistration" to true,
                            "requireAdminApproval" to false,
                            "allowPosting" to true,
                            "minWithdrawalAmount" to 100L,
                            "supportReplyTargetHours" to 2L,
                            "termsSummary" to AppSettings().termsSummary,
                            "privacySummary" to AppSettings().privacySummary,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                val userRef = db.collection("users").document(uid)
                if (!userRef.get().await().exists()) {
                    val displayName = (auth.currentUser?.displayName?.trim()?.takeIf { it.isNotBlank() } ?: "yteem Admin").take(80)
                    val baseUsername = displayName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "admin" }.take(20)
                    val batch = db.batch()
                    batch.set(
                        userRef,
                        mapOf(
                            "uid" to uid,
                            "memberCode" to "YT0001",
                            "fullName" to displayName,
                            "username" to baseUsername,
                            "email" to (auth.currentUser?.email ?: BOOTSTRAPPED_ADMIN_EMAIL),
                            "role" to MemberRole.ADMIN.name,
                            "status" to MemberStatus.ACTIVE.name,
                            "canPost" to true,
                            "totalCreators" to 0L,
                            "totalCompletedWork" to 0L,
                            "devices" to listOf(deviceLabel()),
                            "notifyPosts" to true,
                            "notifyWork" to true,
                            "notifyWallet" to true,
                            "joinedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        db.collection("wallets").document(uid),
                        mapOf(
                            "memberUid" to uid,
                            "memberCode" to "YT0001",
                            "availableBalance" to 0L,
                            "totalEarning" to 0L,
                            "totalWithdrawn" to 0L,
                            "pendingWithdrawal" to 0L,
                            "bonusReceived" to 0L,
                            "referralCommission" to 0L,
                            "storyEarning" to 0L,
                            "penaltyDeduction" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun registerMemberProfile(
        fullName: String,
        phoneNumber: String,
        password: String,
        requireApproval: Boolean
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanPhone = PasswordCryptoHelper.normalizePhone(phoneNumber)
            require(cleanName.isNotBlank()) { "Full name is required" }
            require(cleanPhone.length in 7..20) { "Enter a valid mobile number" }
            require(password.length >= 6) { "Password must be at least 6 characters" }

            val generatedUsername = (cleanName.lowercase().replace(Regex("[^a-z0-9]"), "")
                .ifBlank { "user" }.take(14) + "_" + cleanPhone.takeLast(4)).take(40)

            val isAdminAccount = isCurrentUserBootstrappedAdmin()
            val codeNumber = if (isAdminAccount) 1 else (1000 + (abs(uid.hashCode()) % 8999))
            val memberCode = "YT${codeNumber.toString().padStart(4, '0')}"
            val initialStatus = if (isAdminAccount || !requireApproval) MemberStatus.ACTIVE.name else MemberStatus.PENDING.name
            val initialRole = if (isAdminAccount) MemberRole.ADMIN.name else MemberRole.MEMBER.name

            val userMap = mapOf(
                "uid" to uid,
                "memberCode" to memberCode,
                "fullName" to cleanName,
                "username" to generatedUsername,
                "email" to (user.email ?: "member@yteem.app"),
                "phoneNumber" to cleanPhone,
                "role" to initialRole,
                "status" to initialStatus,
                "canPost" to true,
                "totalCreators" to 0L,
                "totalCompletedWork" to 0L,
                "devices" to listOf(deviceLabel()),
                "notifyPosts" to true,
                "notifyWork" to true,
                "notifyWallet" to true,
                "joinedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val credMap = mapOf(
                "userId" to uid,
                "phoneNumber" to cleanPhone,
                "passwordHash" to PasswordCryptoHelper.hashPassword(password),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val walletMap = mapOf(
                "memberUid" to uid,
                "memberCode" to memberCode,
                "availableBalance" to 0L,
                "totalEarning" to 0L,
                "totalWithdrawn" to 0L,
                "pendingWithdrawal" to 0L,
                "bonusReceived" to 0L,
                "referralCommission" to 0L,
                "storyEarning" to 0L,
                "penaltyDeduction" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(db.collection("users").document(uid), userMap)
            batch.set(db.collection("users").document(uid).collection("privateSecurity").document("credentials"), credMap)
            batch.set(db.collection("wallets").document(uid), walletMap)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSecurityCredentials(
        phoneNumber: String,
        password: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val credPath = "users/$uid/privateSecurity/credentials"
        return try {
            val cleanPhone = PasswordCryptoHelper.normalizePhone(phoneNumber)
            require(cleanPhone.length in 7..20) { "Enter a valid mobile number" }
            require(password.length >= 6) { "Password must be at least 6 characters" }
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf("phoneNumber" to cleanPhone, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.set(
                db.collection("users").document(uid).collection("privateSecurity").document("credentials"),
                mapOf(
                    "userId" to uid,
                    "phoneNumber" to cleanPhone,
                    "passwordHash" to PasswordCryptoHelper.hashPassword(password),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, credPath)
            Result.failure(e)
        }
    }

    suspend fun saveAdminCredentials(
        adminIdentifier: String,
        password: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val credPath = "users/$uid/privateSecurity/adminCredentials"
        return try {
            val cleanIdentifier = PasswordCryptoHelper.normalizeIdentifier(adminIdentifier)
            require(cleanIdentifier.length in 3..60) { "Enter a valid Admin username or mobile number (3-60 chars)" }
            require(password.length >= 6) { "Password must be at least 6 characters" }
            db.collection("users").document(uid)
                .collection("privateSecurity").document("adminCredentials")
                .set(
                    mapOf(
                        "userId" to uid,
                        "adminIdentifier" to cleanIdentifier,
                        "passwordHash" to PasswordCryptoHelper.hashPassword(password),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, credPath)
            Result.failure(e)
        }
    }

    suspend fun updateMyProfile(
        fullName: String,
        username: String,
        photoUrl: String?,
        notifyPosts: Boolean,
        notifyWork: Boolean,
        notifyWallet: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanUsername = username.trim().lowercase().take(40)
            require(cleanName.isNotBlank()) { "Full name cannot be empty" }
            require(cleanUsername.length >= 2) { "Username must be at least 2 characters" }

            val updates = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "username" to cleanUsername,
                "notifyPosts" to notifyPosts,
                "notifyWork" to notifyWork,
                "notifyWallet" to notifyWallet,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank()) updates["photoUrl"] = photoUrl

            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordLoginDevice(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val existing = snap.toObject(UserProfile::class.java)?.devices.orEmpty()
            val label = deviceLabel()
            if (!existing.contains(label)) {
                val updated = (listOf(label) + existing).take(10)
                docRef.update(mapOf("devices" to updated, "updatedAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> = try {
        requireUserId()
        db.collection("notifications").document(notificationId).update("read", true).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
        Result.failure(e)
    }

    suspend fun clearMyNotifications(uid: String): Result<Unit> = try {
        requireUserId()
        val snap = db.collection("notifications").whereEqualTo("memberUid", uid).get().await()
        val batch = db.batch()
        snap.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "notifications")
        Result.failure(e)
    }

    suspend fun pushNotification(
        targetMemberUid: String,
        type: String,
        title: String,
        body: String,
        refId: String? = null
    ): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("notifications").document()
        val payload = mapOf(
            "memberUid" to targetMemberUid,
            "type" to type,
            "title" to title.take(120),
            "body" to body.take(500),
            "refId" to refId,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notifications")
        Result.failure(e)
    }

    suspend fun createSupportTicket(
        profile: UserProfile,
        category: String,
        description: String,
        screenshotImage: String?
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(description.trim().length >= 3) { "Please describe your issue (at least 3 characters)" }
        val ref = db.collection("supportTickets").document()
        val code = "SUP${(100 + abs(ref.id.hashCode()) % 900)}"
        val payload = mapOf(
            "ticketCode" to code,
            "memberUid" to uid,
            "memberCode" to profile.memberCode,
            "memberName" to profile.fullName,
            "category" to category.take(60),
            "description" to description.trim().take(2000),
            "screenshotImage" to screenshotImage,
            "status" to TicketStatus.OPEN.name,
            "feedbackRating" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "supportTickets")
        Result.failure(e)
    }

    suspend fun reopenOrRateTicket(
        ticketId: String,
        status: TicketStatus,
        feedbackRating: Long
    ): Result<Unit> = try {
        requireUserId()
        db.collection("supportTickets").document(ticketId).update(
            mapOf(
                "status" to status.name,
                "feedbackRating" to feedbackRating.coerceIn(0L, 5L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "supportTickets/$ticketId")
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
        val actorUid = requireUserId()
        val cleanName = fullName.trim().take(80)
        val cleanCode = memberCode.trim().uppercase().take(20)
        require(cleanName.isNotEmpty()) { "Full name is required" }
        require(cleanCode.length >= 3) { "Member code must be at least 3 characters" }
        val batch = db.batch()
        batch.update(
            db.collection("users").document(targetUid),
            mapOf(
                "fullName" to cleanName,
                "memberCode" to cleanCode,
                "status" to status.name,
                "canPost" to canPost,
                "role" to role.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (isCurrentUserBootstrappedAdmin()) {
            val targetEmail = (db.collection("users").document(targetUid).get().await().getString("email") ?: "admin@yutustore.app").take(200)
            val adminRef = db.collection("admins").document(targetUid)
            if (role == MemberRole.ADMIN) {
                batch.set(
                    adminRef,
                    mapOf(
                        "uid" to targetUid,
                        "email" to targetEmail,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            } else if (targetUid != actorUid) {
                batch.delete(adminRef)
            }
        }
        val logRef = db.collection("auditLogs").document()
        batch.set(
            logRef,
            mapOf(
                "actorUid" to actorUid,
                "actorName" to adminActor.fullName.ifBlank { "Admin" }.take(80),
                "action" to "UPDATE_MEMBER",
                "targetType" to "USER",
                "targetId" to targetUid,
                "details" to "Updated $cleanCode status=${status.name}, role=${role.name}, canPost=$canPost".take(1000),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
        Result.failure(e)
    }

    suspend fun getAdminNoteForMember(targetUid: String): Result<AdminUserNote?> = try {
        requireUserId()
        val snap = db.collection("adminUserNotes").document(targetUid).get().await()
        Result.success(snap.toObject(AdminUserNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "adminUserNotes/$targetUid")
        Result.failure(e)
    }

    suspend fun saveAdminNoteForMember(targetUid: String, note: String): Result<Unit> = try {
        val actorUid = requireUserId()
        db.collection("adminUserNotes").document(targetUid).set(
            mapOf(
                "userId" to targetUid,
                "note" to note.trim().take(2000),
                "updatedByUid" to actorUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "adminUserNotes/$targetUid")
        Result.failure(e)
    }

    suspend fun adminReplySupportTicket(
        ticket: SupportTicket,
        reply: String,
        newStatus: TicketStatus,
        adminActor: UserProfile
    ): Result<Unit> = try {
        val actorUid = requireUserId()
        val cleanReply = reply.trim().take(2000)
        require(cleanReply.isNotBlank()) { "Admin reply cannot be empty" }
        val batch = db.batch()
        batch.update(
            db.collection("supportTickets").document(ticket.id),
            mapOf(
                "adminReply" to cleanReply,
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val notifRef = db.collection("notifications").document()
        batch.set(
            notifRef,
            mapOf(
                "memberUid" to ticket.memberUid,
                "type" to "SUPPORT_REPLY",
                "title" to "Support Reply (${ticket.ticketCode})".take(120),
                "body" to cleanReply.ifBlank { "Ticket updated to ${newStatus.name}" }.take(300),
                "refId" to ticket.id,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        val logRef = db.collection("auditLogs").document()
        batch.set(
            logRef,
            mapOf(
                "actorUid" to actorUid,
                "actorName" to adminActor.fullName.ifBlank { "Admin" }.take(80),
                "action" to "SUPPORT_REPLY",
                "targetType" to "SUPPORT_TICKET",
                "targetId" to ticket.id,
                "details" to "Replied to ${ticket.ticketCode} (${newStatus.name})".take(1000),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "supportTickets/${ticket.id}")
        Result.failure(e)
    }

    suspend fun adminPublishAnnouncement(
        title: String,
        message: String,
        priority: String,
        allMemberUids: List<String>,
        adminActor: UserProfile
    ): Result<Unit> = try {
        val actorUid = requireUserId()
        val cleanTitle = title.trim().take(120)
        val cleanMsg = message.trim().take(1500)
        require(cleanTitle.length >= 2 && cleanMsg.length >= 2) {
            "Announcement title and message must be at least 2 characters"
        }
        val batch = db.batch()
        val annRef = db.collection("announcements").document()
        batch.set(
            annRef,
            mapOf(
                "title" to cleanTitle,
                "message" to cleanMsg,
                "priority" to priority,
                "adminUid" to actorUid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        allMemberUids.distinct().take(40).forEach { memberUid ->
            val nRef = db.collection("notifications").document()
            batch.set(
                nRef,
                mapOf(
                    "memberUid" to memberUid,
                    "type" to "ANNOUNCEMENT",
                    "title" to cleanTitle,
                    "body" to cleanMsg.take(400),
                    "refId" to annRef.id,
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
                "actorName" to adminActor.fullName.ifBlank { "Admin" }.take(80),
                "action" to "PUBLISH_ANNOUNCEMENT",
                "targetType" to "ANNOUNCEMENT",
                "targetId" to annRef.id,
                "details" to cleanTitle,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "announcements")
        Result.failure(e)
    }

    suspend fun adminSaveGlobalSettings(
        settings: AppSettings,
        adminActor: UserProfile
    ): Result<Unit> = try {
        val actorUid = requireUserId()
        val batch = db.batch()
        batch.set(
            db.collection("appSettings").document(SETTINGS_DOC_ID),
            mapOf(
                "appName" to settings.appName.trim().ifBlank { "yteem" }.take(60),
                "announcement" to settings.announcement.trim().take(1000),
                "maintenanceMode" to settings.maintenanceMode,
                "allowRegistration" to settings.allowRegistration,
                "requireAdminApproval" to settings.requireAdminApproval,
                "allowPosting" to settings.allowPosting,
                "minWithdrawalAmount" to settings.minWithdrawalAmount.coerceIn(1L, 100000L),
                "supportReplyTargetHours" to settings.supportReplyTargetHours.coerceIn(1L, 168L),
                "termsSummary" to settings.termsSummary.take(4000),
                "privacySummary" to settings.privacySummary.take(4000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val logRef = db.collection("auditLogs").document()
        batch.set(
            logRef,
            mapOf(
                "actorUid" to actorUid,
                "actorName" to adminActor.fullName,
                "action" to "UPDATE_GLOBAL_SETTINGS",
                "targetType" to "SETTINGS",
                "targetId" to SETTINGS_DOC_ID,
                "details" to "maintenance=${settings.maintenanceMode}, minWd=${settings.minWithdrawalAmount}, posting=${settings.allowPosting}",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "appSettings/$SETTINGS_DOC_ID")
        Result.failure(e)
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String? = null) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: (error as? Exception) ?: return
        val activeUid = auth.currentUser?.uid ?: return
        if (expectedUid == null || activeUid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
    }
}

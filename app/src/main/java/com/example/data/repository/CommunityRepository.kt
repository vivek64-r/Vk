package com.example.data.repository

import com.example.data.model.AttachmentType
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.MemberRole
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

class CommunityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeMyConversation(memberUid: String): Flow<Conversation?> = flow {
        requireUserId()
        val path = "conversations/$memberUid"
        emitAll(
            db.collection("conversations").document(memberUid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, memberUid)
                    throw error
                }
        )
    }

    fun observeAllConversations(): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("conversations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Conversation> { it.pinned }
                                .thenByDescending { it.updatedAt?.seconds ?: 0L }
                        )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "conversations", uid)
                    throw error
                }
        )
    }

    fun observeMessages(memberUid: String): Flow<List<DirectMessage>> = flow {
        val uid = requireUserId()
        val path = "conversations/$memberUid/messages"
        emitAll(
            db.collection("conversations").document(memberUid).collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        targetMemberUid: String,
        targetMemberCode: String,
        targetMemberName: String,
        targetMemberPhoto: String?,
        sender: UserProfile,
        senderIsAdmin: Boolean,
        text: String,
        attachmentType: AttachmentType = AttachmentType.NONE,
        attachmentName: String? = null,
        attachmentData: String? = null,
        replyTo: DirectMessage? = null,
        existingConversation: Conversation? = null
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanText = text.trim().take(3000)
        require(cleanText.isNotEmpty() || attachmentType != AttachmentType.NONE) {
            "Message or attachment is required"
        }

        val senderRole = if (senderIsAdmin) MemberRole.ADMIN.name else MemberRole.MEMBER.name
        val convRef = db.collection("conversations").document(targetMemberUid)
        val msgRef = convRef.collection("messages").document()

        val preview = when {
            cleanText.isNotEmpty() -> cleanText.take(120)
            attachmentType == AttachmentType.DOCUMENT -> "Document: ${attachmentName ?: "File"}"
            attachmentType == AttachmentType.SCREENSHOT -> "Sent a screenshot"
            else -> "Sent a photo"
        }

        val unreadAdmin = if (senderIsAdmin) 0L else ((existingConversation?.unreadByAdmin ?: 0L) + 1L)
        val unreadMember = if (senderIsAdmin) ((existingConversation?.unreadByMember ?: 0L) + 1L) else 0L

        val batch = db.batch()
        batch.set(
            convRef,
            mapOf(
                "memberUid" to targetMemberUid,
                "memberCode" to targetMemberCode,
                "memberName" to targetMemberName,
                "memberPhotoUrl" to targetMemberPhoto,
                "lastMessage" to preview,
                "lastSenderRole" to senderRole,
                "unreadByAdmin" to unreadAdmin,
                "unreadByMember" to unreadMember,
                "pinned" to (existingConversation?.pinned ?: false),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
        )

        batch.set(
            msgRef,
            mapOf(
                "memberUid" to targetMemberUid,
                "senderUid" to uid,
                "senderName" to sender.fullName,
                "senderRole" to senderRole,
                "text" to cleanText,
                "attachmentType" to attachmentType.name,
                "attachmentName" to attachmentName?.take(200),
                "attachmentData" to attachmentData,
                "replyToId" to replyTo?.id,
                "replyToSnippet" to replyTo?.text?.ifBlank { replyTo.attachmentType }?.take(140),
                "seen" to false,
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
        )

        if (senderIsAdmin && targetMemberUid != uid) {
            val nRef = db.collection("notifications").document()
            batch.set(
                nRef,
                mapOf(
                    "memberUid" to targetMemberUid,
                    "type" to "ADMIN_MESSAGE",
                    "title" to "New Admin Message",
                    "body" to preview,
                    "refId" to targetMemberUid,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }

        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "conversations/$targetMemberUid/messages")
        Result.failure(e)
    }

    suspend fun markMessagesSeen(
        memberUid: String,
        viewerIsAdmin: Boolean,
        messages: List<DirectMessage>,
        conversation: Conversation?
    ): Result<Unit> = try {
        requireUserId()
        val targetSenderRole = if (viewerIsAdmin) MemberRole.MEMBER.name else MemberRole.ADMIN.name
        val unseen = messages.filter { !it.seen && it.senderRole == targetSenderRole }
        if (unseen.isEmpty() && (if (viewerIsAdmin) (conversation?.unreadByAdmin ?: 0L) else (conversation?.unreadByMember ?: 0L)) == 0L) {
            return Result.success(Unit)
        }
        val batch = db.batch()
        val convRef = db.collection("conversations").document(memberUid)
        unseen.take(30).forEach { msg ->
            batch.update(
                convRef.collection("messages").document(msg.id),
                mapOf("seen" to true, "updatedAt" to FieldValue.serverTimestamp())
            )
        }
        if (conversation != null) {
            val updates = if (viewerIsAdmin) {
                mapOf("unreadByAdmin" to 0L, "updatedAt" to FieldValue.serverTimestamp())
            } else {
                mapOf("unreadByMember" to 0L, "updatedAt" to FieldValue.serverTimestamp())
            }
            batch.update(convRef, updates)
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$memberUid")
        Result.failure(e)
    }

    suspend fun togglePinMessage(memberUid: String, messageId: String, pinned: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("conversations").document(memberUid)
            .collection("messages").document(messageId)
            .update(mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$memberUid/messages/$messageId")
        Result.failure(e)
    }

    suspend fun deleteMessage(memberUid: String, messageId: String): Result<Unit> = try {
        requireUserId()
        db.collection("conversations").document(memberUid)
            .collection("messages").document(messageId)
            .delete()
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "conversations/$memberUid/messages/$messageId")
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

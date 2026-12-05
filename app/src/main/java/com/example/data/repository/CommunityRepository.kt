package com.example.data.repository

import com.example.data.model.AppTimestamp
import com.example.data.model.AttachmentType
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.MemberRole
import com.example.data.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

class CommunityRepository(
    private val client: SupabaseRestClient
) {
    fun observeMyConversation(memberUid: String): Flow<Conversation?> = client.observePolling(intervalMs = 3500L) {
        client.requireUid()
        val arr = client.select("yteem_conversations", listOf("member_uid" to "eq.$memberUid", "limit" to "1"))
        arr.optJSONObject(0)?.toConversation()
    }

    fun observeAllConversations(): Flow<List<Conversation>> = client.observePolling(intervalMs = 4000L) {
        client.requireUid()
        client.select("yteem_conversations", listOf("order" to "pinned.desc,updated_at.desc"))
            .mapObjects { it.toConversation() }
    }

    fun observeMessages(memberUid: String): Flow<List<DirectMessage>> = client.observePolling(intervalMs = 3000L) {
        client.requireUid()
        client.select("yteem_messages", listOf("member_uid" to "eq.$memberUid", "order" to "created_at.asc"))
            .mapObjects { it.toDirectMessage() }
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
        val uid = client.requireUid()
        val cleanText = text.trim().take(3000)
        require(cleanText.isNotEmpty() || attachmentType != AttachmentType.NONE) {
            "Message or attachment is required"
        }

        val senderRole = if (senderIsAdmin) MemberRole.ADMIN.name else MemberRole.MEMBER.name
        val preview = when {
            cleanText.isNotEmpty() -> cleanText.take(120)
            attachmentType == AttachmentType.DOCUMENT -> "Document: ${attachmentName ?: "File"}"
            attachmentType == AttachmentType.SCREENSHOT -> "Sent a screenshot"
            else -> "Sent a photo"
        }

        val unreadAdmin = if (senderIsAdmin) 0L else ((existingConversation?.unreadByAdmin ?: 0L) + 1L)
        val unreadMember = if (senderIsAdmin) ((existingConversation?.unreadByMember ?: 0L) + 1L) else 0L

        client.insert(
            table = "yteem_conversations",
            body = JSONObject().apply {
                put("member_uid", targetMemberUid)
                put("member_code", targetMemberCode)
                put("member_name", targetMemberName)
                if (!targetMemberPhoto.isNullOrBlank()) put("member_photo_url", targetMemberPhoto)
                put("last_message", preview)
                put("last_sender_role", senderRole)
                put("unread_by_admin", unreadAdmin)
                put("unread_by_member", unreadMember)
                put("pinned", existingConversation?.pinned ?: false)
                put("updated_at", AppTimestamp.now().toIsoString())
            },
            upsert = true,
            onConflict = "member_uid"
        )

        client.insert(
            table = "yteem_messages",
            body = JSONObject().apply {
                put("member_uid", targetMemberUid)
                put("sender_uid", uid)
                put("sender_name", sender.fullName.ifBlank { "Member" })
                put("sender_role", senderRole)
                put("text", cleanText)
                put("attachment_type", attachmentType.name)
                if (!attachmentName.isNullOrBlank()) put("attachment_name", attachmentName.take(200))
                if (!attachmentData.isNullOrBlank()) put("attachment_data", attachmentData)
                if (replyTo != null) {
                    put("reply_to_id", replyTo.id)
                    put("reply_to_snippet", replyTo.text.ifBlank { replyTo.attachmentType }.take(140))
                }
                put("seen", false)
                put("pinned", false)
            }
        )

        if (senderIsAdmin && targetMemberUid != uid) {
            client.insert(
                "yteem_notifications",
                JSONObject().apply {
                    put("member_uid", targetMemberUid)
                    put("type", "ADMIN_MESSAGE")
                    put("title", "New Support Message")
                    put("body", preview)
                    put("ref_id", targetMemberUid)
                    put("read", false)
                }
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_messages")
        Result.failure(e)
    }

    suspend fun markMessagesSeen(
        memberUid: String,
        viewerIsAdmin: Boolean,
        messages: List<DirectMessage>,
        conversation: Conversation?
    ): Result<Unit> = try {
        client.requireUid()
        val targetSenderRole = if (viewerIsAdmin) MemberRole.MEMBER.name else MemberRole.ADMIN.name
        val unseen = messages.filter { !it.seen && it.senderRole == targetSenderRole }
        val unreadCount = if (viewerIsAdmin) (conversation?.unreadByAdmin ?: 0L) else (conversation?.unreadByMember ?: 0L)
        if (unseen.isEmpty() && unreadCount == 0L) {
            return Result.success(Unit)
        }
        if (unseen.isNotEmpty()) {
            client.update(
                "yteem_messages",
                listOf(
                    "member_uid" to "eq.$memberUid",
                    "sender_role" to "eq.$targetSenderRole",
                    "seen" to "eq.false"
                ),
                JSONObject().apply {
                    put("seen", true)
                    put("updated_at", AppTimestamp.now().toIsoString())
                }
            )
        }
        if (conversation != null && unreadCount > 0L) {
            val updates = JSONObject().apply {
                if (viewerIsAdmin) put("unread_by_admin", 0L) else put("unread_by_member", 0L)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
            client.update("yteem_conversations", listOf("member_uid" to "eq.$memberUid"), updates)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_conversations/$memberUid")
        Result.failure(e)
    }

    suspend fun togglePinMessage(memberUid: String, messageId: String, pinned: Boolean): Result<Unit> = try {
        client.requireUid()
        client.update(
            "yteem_messages",
            listOf("id" to "eq.$messageId"),
            JSONObject().apply {
                put("pinned", pinned)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_messages/$messageId")
        Result.failure(e)
    }

    suspend fun deleteMessage(memberUid: String, messageId: String): Result<Unit> = try {
        client.requireUid()
        client.delete("yteem_messages", listOf("id" to "eq.$messageId"))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "yteem_messages/$messageId")
        Result.failure(e)
    }
}

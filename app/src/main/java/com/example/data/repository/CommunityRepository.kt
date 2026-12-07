package com.example.data.repository

import com.example.data.model.AppTimestamp
import com.example.data.model.AttachmentType
import com.example.data.model.ChatSendResult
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
    ): Result<ChatSendResult> = try {
        client.requireUid()
        val cleanText = text.trim().take(3000)
        require(cleanText.isNotEmpty() || attachmentType != AttachmentType.NONE) {
            "Message or attachment is required"
        }

        val raw = client.rpc(
            "yteem_send_chat_message",
            JSONObject().apply {
                put("p_target_member_uid", targetMemberUid)
                put("p_text", cleanText)
                put("p_attachment_type", attachmentType.name)
                if (!attachmentName.isNullOrBlank()) put("p_attachment_name", attachmentName.take(200))
                if (!attachmentData.isNullOrBlank()) put("p_attachment_data", attachmentData)
                if (replyTo != null) {
                    put("p_reply_to_id", replyTo.id)
                    put("p_reply_to_snippet", replyTo.text.ifBlank { replyTo.attachmentType }.take(140))
                }
            }
        )
        val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
        client.notifyDataChanged()
        Result.success(
            ChatSendResult(
                messageId = json.optString("message_id", ""),
                aiAllowed = json.optBoolean("ai_allowed", false),
                aiGenerationNonce = json.optLong("ai_generation_nonce", 0L)
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_messages")
        Result.failure(e)
    }

    suspend fun postAiReply(
        memberUid: String,
        replyText: String,
        expectedNonce: Long
    ): Result<Boolean> = try {
        client.requireUid()
        val raw = client.rpc(
            "yteem_post_ai_reply",
            JSONObject().apply {
                put("p_member_uid", memberUid)
                put("p_reply_text", replyText.trim().take(3000))
                put("p_expected_nonce", expectedNonce)
            }
        )
        val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
        val committed = json.optBoolean("committed", false)
        if (committed) {
            client.notifyDataChanged()
        }
        Result.success(committed)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_post_ai_reply")
        Result.failure(e)
    }

    suspend fun adminSetUserAi(
        memberUid: String,
        enabled: Boolean,
        mode: String? = null,
        handoffStatus: String? = null
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_set_user_ai",
            JSONObject().apply {
                put("p_member_uid", memberUid)
                put("p_ai_enabled", enabled)
                if (!mode.isNullOrBlank()) put("p_ai_mode", mode)
                if (!handoffStatus.isNullOrBlank()) put("p_handoff_status", handoffStatus)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_admin_set_user_ai")
        Result.failure(e)
    }

    suspend fun markMessagesSeen(
        memberUid: String,
        viewerIsAdmin: Boolean,
        messages: List<DirectMessage>,
        conversation: Conversation?
    ): Result<Unit> = try {
        client.requireUid()
        val unseen = if (viewerIsAdmin) {
            messages.filter { !it.seen && it.senderRole == MemberRole.MEMBER.name }
        } else {
            messages.filter { !it.seen && (it.senderRole == MemberRole.ADMIN.name || it.senderRole == "AI") }
        }
        val unreadCount = if (viewerIsAdmin) (conversation?.unreadByAdmin ?: 0L) else (conversation?.unreadByMember ?: 0L)
        if (unseen.isEmpty() && unreadCount == 0L) {
            return Result.success(Unit)
        }
        if (unseen.isNotEmpty()) {
            val roleFilter = if (viewerIsAdmin) "eq.${MemberRole.MEMBER.name}" else "in.(${MemberRole.ADMIN.name},AI)"
            client.update(
                "yteem_messages",
                listOf(
                    "member_uid" to "eq.$memberUid",
                    "sender_role" to roleFilter,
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

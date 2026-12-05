package com.example.data.repository

import com.example.data.model.AppTimestamp
import com.example.data.model.PostComment
import com.example.data.model.PostLike
import com.example.data.model.PostReport
import com.example.data.model.ReportStatus
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class FeedRepository(
    private val client: SupabaseRestClient
) {
    fun observePosts(): Flow<List<SocialPost>> = client.observePolling(intervalMs = 4500L) {
        client.requireUid()
        client.select("yteem_posts", listOf("order" to "pinned.desc,created_at.desc", "limit" to "100"))
            .mapObjects { it.toSocialPost() }
    }

    fun observeSavedPostIds(uid: String): Flow<Set<String>> = client.observePolling(intervalMs = 6000L) {
        client.requireUid()
        client.select("yteem_saved_posts", listOf("user_id" to "eq.$uid", "select" to "post_id"))
            .mapObjects { it.optStr("post_id") }
            .filter { it.isNotBlank() }
            .toSet()
    }

    fun observePostLikes(postId: String): Flow<List<PostLike>> = client.observePolling(intervalMs = 4000L) {
        client.requireUid()
        client.select("yteem_post_likes", listOf("post_id" to "eq.$postId"))
            .mapObjects { it.toPostLike() }
    }

    fun observePostComments(postId: String): Flow<List<PostComment>> = client.observePolling(intervalMs = 3500L) {
        client.requireUid()
        client.select("yteem_post_comments", listOf("post_id" to "eq.$postId", "order" to "created_at.asc"))
            .mapObjects { it.toPostComment() }
    }

    fun observePostReports(): Flow<List<PostReport>> = client.observePolling(intervalMs = 6000L) {
        client.requireUid()
        client.select("yteem_post_reports", listOf("order" to "created_at.desc"))
            .mapObjects { it.toPostReport() }
    }

    suspend fun createPost(
        author: UserProfile,
        text: String,
        imageUrls: List<String>
    ): Result<Unit> = try {
        val uid = client.requireUid()
        val cleanText = text.trim().take(3000)
        val cleanImages = imageUrls.take(4)
        require(cleanText.isNotEmpty() || cleanImages.isNotEmpty()) { "Post cannot be empty" }

        val payload = JSONObject().apply {
            put("author_uid", uid)
            put("author_name", author.fullName.ifBlank { "Member" })
            put("author_member_code", author.memberCode)
            if (!author.photoUrl.isNullOrBlank()) put("author_photo_url", author.photoUrl)
            put("text", cleanText)
            put("image_urls", JSONArray(cleanImages))
            put("pinned", false)
            put("like_count", 0L)
            put("comment_count", 0L)
            put("report_count", 0L)
        }
        client.insert("yteem_posts", payload)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_posts")
        Result.failure(e)
    }

    suspend fun editPost(postId: String, text: String, imageUrls: List<String>): Result<Unit> = try {
        client.requireUid()
        val cleanText = text.trim().take(3000)
        val cleanImages = imageUrls.take(4)
        require(cleanText.isNotEmpty() || cleanImages.isNotEmpty()) { "Post cannot be empty" }

        client.update(
            "yteem_posts",
            listOf("id" to "eq.$postId"),
            JSONObject().apply {
                put("text", cleanText)
                put("image_urls", JSONArray(cleanImages))
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_posts/$postId")
        Result.failure(e)
    }

    suspend fun deletePost(postId: String): Result<Unit> = try {
        client.requireUid()
        client.delete("yteem_posts", listOf("id" to "eq.$postId"))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "yteem_posts/$postId")
        Result.failure(e)
    }

    suspend fun togglePinPost(postId: String, pinned: Boolean): Result<Unit> = try {
        client.requireUid()
        client.update(
            "yteem_posts",
            listOf("id" to "eq.$postId"),
            JSONObject().apply {
                put("pinned", pinned)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_posts/$postId")
        Result.failure(e)
    }

    suspend fun toggleLike(post: SocialPost, currentUser: UserProfile, currentlyLiked: Boolean): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_toggle_like",
            JSONObject().apply {
                put("p_post_id", post.id)
                put("p_currently_liked", currentlyLiked)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "rpc/yteem_toggle_like")
        Result.failure(e)
    }

    suspend fun addComment(
        post: SocialPost,
        author: UserProfile,
        text: String,
        parentCommentId: String? = null,
        replyToName: String? = null
    ): Result<Unit> = try {
        client.requireUid()
        val cleanText = text.trim().take(1000)
        require(cleanText.isNotBlank()) { "Comment cannot be empty" }
        client.rpc(
            "yteem_add_comment",
            JSONObject().apply {
                put("p_post_id", post.id)
                put("p_text", cleanText)
                put("p_parent_comment_id", parentCommentId ?: JSONObject.NULL)
                put("p_reply_to_name", replyToName ?: JSONObject.NULL)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "rpc/yteem_add_comment")
        Result.failure(e)
    }

    suspend fun editComment(postId: String, commentId: String, newText: String): Result<Unit> = try {
        client.requireUid()
        val clean = newText.trim().take(1000)
        require(clean.isNotBlank()) { "Comment cannot be empty" }
        client.update(
            "yteem_post_comments",
            listOf("id" to "eq.$commentId"),
            JSONObject().apply {
                put("text", clean)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_post_comments/$commentId")
        Result.failure(e)
    }

    suspend fun deleteComment(post: SocialPost, commentId: String): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_delete_comment",
            JSONObject().apply {
                put("p_post_id", post.id)
                put("p_comment_id", commentId)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "rpc/yteem_delete_comment")
        Result.failure(e)
    }

    suspend fun toggleSavePost(uid: String, postId: String, currentlySaved: Boolean): Result<Unit> = try {
        client.requireUid()
        if (currentlySaved) {
            client.delete("yteem_saved_posts", listOf("user_id" to "eq.$uid", "post_id" to "eq.$postId"))
        } else {
            client.insert(
                table = "yteem_saved_posts",
                body = JSONObject().apply {
                    put("user_id", uid)
                    put("post_id", postId)
                },
                upsert = true,
                onConflict = "user_id,post_id"
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "yteem_saved_posts")
        Result.failure(e)
    }

    suspend fun reportPost(post: SocialPost, reporter: UserProfile, reason: String): Result<Unit> = try {
        client.requireUid()
        val cleanReason = reason.trim().take(500)
        require(cleanReason.length >= 2) { "Please provide a reason for reporting" }
        client.rpc(
            "yteem_report_post",
            JSONObject().apply {
                put("p_post_id", post.id)
                put("p_reason", cleanReason)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "rpc/yteem_report_post")
        Result.failure(e)
    }

    suspend fun adminResolveReport(reportId: String, status: ReportStatus, deleteTargetPostId: String?): Result<Unit> = try {
        client.requireUid()
        client.update(
            "yteem_post_reports",
            listOf("id" to "eq.$reportId"),
            JSONObject().apply {
                put("status", status.name)
                put("updated_at", AppTimestamp.now().toIsoString())
            }
        )
        if (!deleteTargetPostId.isNullOrBlank()) {
            client.delete("yteem_posts", listOf("id" to "eq.$deleteTargetPostId"))
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_post_reports/$reportId")
        Result.failure(e)
    }
}

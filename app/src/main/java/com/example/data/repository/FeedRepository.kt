package com.example.data.repository

import com.example.data.model.PostComment
import com.example.data.model.PostLike
import com.example.data.model.PostReport
import com.example.data.model.ReportStatus
import com.example.data.model.SavedPost
import com.example.data.model.SocialPost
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

class FeedRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observePosts(): Flow<List<SocialPost>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("posts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SocialPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<SocialPost> { it.pinned }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "posts", uid)
                    throw error
                }
        )
    }

    fun observeSavedPostIds(uid: String): Flow<Set<String>> = flow {
        requireUserId()
        val path = "users/$uid/savedPosts"
        emitAll(
            db.collection("users").document(uid).collection("savedPosts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.postId }
                        .toSet()
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePostLikes(postId: String): Flow<List<PostLike>> = flow {
        val uid = requireUserId()
        val path = "posts/$postId/likes"
        emitAll(
            db.collection("posts").document(postId).collection("likes")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PostLike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePostComments(postId: String): Flow<List<PostComment>> = flow {
        val uid = requireUserId()
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePostReports(): Flow<List<PostReport>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("postReports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PostReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "postReports", uid)
                    throw error
                }
        )
    }

    suspend fun createPost(
        author: UserProfile,
        text: String,
        imageUrls: List<String>
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanText = text.trim().take(3000)
        val cleanImages = imageUrls.take(4)
        require(cleanText.isNotEmpty() || cleanImages.isNotEmpty()) { "Post cannot be empty" }

        val ref = db.collection("posts").document()
        val payload = mapOf(
            "authorUid" to uid,
            "authorName" to author.fullName,
            "authorMemberCode" to author.memberCode,
            "authorPhotoUrl" to author.photoUrl,
            "text" to cleanText,
            "imageUrls" to cleanImages,
            "pinned" to false,
            "likeCount" to 0L,
            "commentCount" to 0L,
            "reportCount" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "posts")
        Result.failure(e)
    }

    suspend fun editPost(postId: String, text: String, imageUrls: List<String>): Result<Unit> = try {
        requireUserId()
        val cleanText = text.trim().take(3000)
        val cleanImages = imageUrls.take(4)
        require(cleanText.isNotEmpty() || cleanImages.isNotEmpty()) { "Post cannot be empty" }

        db.collection("posts").document(postId).update(
            mapOf(
                "text" to cleanText,
                "imageUrls" to cleanImages,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
        Result.failure(e)
    }

    suspend fun deletePost(postId: String): Result<Unit> = try {
        requireUserId()
        db.collection("posts").document(postId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "posts/$postId")
        Result.failure(e)
    }

    suspend fun togglePinPost(postId: String, pinned: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("posts").document(postId).update(
            mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
        Result.failure(e)
    }

    suspend fun toggleLike(post: SocialPost, currentUser: UserProfile, currentlyLiked: Boolean): Result<Unit> = try {
        val uid = requireUserId()
        val postRef = db.collection("posts").document(post.id)
        val likeRef = postRef.collection("likes").document(uid)
        db.runTransaction { tx ->
            val postSnap = tx.get(postRef)
            if (!postSnap.exists()) return@runTransaction
            val currentLikes = (postSnap.getLong("likeCount") ?: 0L).coerceAtLeast(0L)
            val likeSnap = tx.get(likeRef)
            val isAlreadyLiked = likeSnap.exists()
            if (currentlyLiked) {
                if (isAlreadyLiked) {
                    tx.delete(likeRef)
                    if (currentLikes > 0L) {
                        tx.update(
                            postRef,
                            mapOf(
                                "likeCount" to (currentLikes - 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            } else {
                if (!isAlreadyLiked) {
                    tx.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "memberName" to currentUser.fullName.ifBlank { "Member" }.take(80),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        postRef,
                        mapOf(
                            "likeCount" to (currentLikes + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (post.authorUid != uid) {
                        val notifRef = db.collection("notifications").document()
                        tx.set(
                            notifRef,
                            mapOf(
                                "memberUid" to post.authorUid,
                                "type" to "NEW_LIKE",
                                "title" to "${currentUser.fullName} liked your post".take(120),
                                "body" to post.text.ifBlank { "Liked your photo post" }.take(120),
                                "refId" to post.id,
                                "read" to false,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "posts/${post.id}/likes")
        Result.failure(e)
    }

    suspend fun addComment(
        post: SocialPost,
        author: UserProfile,
        text: String,
        parentCommentId: String? = null,
        replyToName: String? = null
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanText = text.trim().take(1000)
        require(cleanText.isNotBlank()) { "Comment cannot be empty" }

        val postRef = db.collection("posts").document(post.id)
        val commentRef = postRef.collection("comments").document()
        val batch = db.batch()
        batch.set(
            commentRef,
            mapOf(
                "postId" to post.id,
                "authorUid" to uid,
                "authorName" to author.fullName,
                "authorMemberCode" to author.memberCode,
                "text" to cleanText,
                "parentCommentId" to parentCommentId,
                "replyToName" to replyToName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
        )
        batch.update(
            postRef,
            mapOf(
                "commentCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (post.authorUid != uid) {
            val nRef = db.collection("notifications").document()
            batch.set(
                nRef,
                mapOf(
                    "memberUid" to post.authorUid,
                    "type" to if (parentCommentId != null) "COMMENT_REPLY" else "NEW_COMMENT",
                    "title" to "${author.fullName} commented on your post".take(120),
                    "body" to cleanText.take(140),
                    "refId" to post.id,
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
        handleFirestoreError(e, OperationType.CREATE, "posts/${post.id}/comments")
        Result.failure(e)
    }

    suspend fun editComment(postId: String, commentId: String, newText: String): Result<Unit> = try {
        requireUserId()
        val clean = newText.trim().take(1000)
        require(clean.isNotBlank()) { "Comment cannot be empty" }
        db.collection("posts").document(postId).collection("comments").document(commentId).update(
            mapOf("text" to clean, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "posts/$postId/comments/$commentId")
        Result.failure(e)
    }

    suspend fun deleteComment(post: SocialPost, commentId: String): Result<Unit> = try {
        requireUserId()
        val postRef = db.collection("posts").document(post.id)
        val commentRef = postRef.collection("comments").document(commentId)
        db.runTransaction { tx ->
            val postSnap = tx.get(postRef)
            val commentSnap = tx.get(commentRef)
            if (commentSnap.exists()) {
                tx.delete(commentRef)
                if (postSnap.exists()) {
                    val currentCount = (postSnap.getLong("commentCount") ?: 0L).coerceAtLeast(0L)
                    if (currentCount > 0L) {
                        tx.update(
                            postRef,
                            mapOf(
                                "commentCount" to (currentCount - 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "posts/${post.id}/comments/$commentId")
        Result.failure(e)
    }

    suspend fun toggleSavePost(uid: String, postId: String, currentlySaved: Boolean): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("users").document(uid).collection("savedPosts").document(postId)
        if (currentlySaved) {
            ref.delete().await()
        } else {
            ref.set(mapOf("postId" to postId, "savedAt" to FieldValue.serverTimestamp())).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$uid/savedPosts/$postId")
        Result.failure(e)
    }

    suspend fun reportPost(post: SocialPost, reporter: UserProfile, reason: String): Result<Unit> = try {
        val uid = requireUserId()
        val cleanReason = reason.trim().take(500)
        require(cleanReason.length >= 2) { "Please provide a reason for reporting" }
        val batch = db.batch()
        val repRef = db.collection("postReports").document()
        batch.set(
            repRef,
            mapOf(
                "postId" to post.id,
                "postAuthorUid" to post.authorUid,
                "postSnippet" to post.text.take(250),
                "reporterUid" to uid,
                "reporterName" to reporter.fullName,
                "reason" to cleanReason,
                "status" to ReportStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("posts").document(post.id),
            mapOf(
                "reportCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "postReports")
        Result.failure(e)
    }

    suspend fun adminResolveReport(reportId: String, status: ReportStatus, deleteTargetPostId: String?): Result<Unit> = try {
        requireUserId()
        val batch = db.batch()
        batch.update(
            db.collection("postReports").document(reportId),
            mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())
        )
        if (!deleteTargetPostId.isNullOrBlank()) {
            batch.delete(db.collection("posts").document(deleteTargetPostId))
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "postReports/$reportId")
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

package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.PostComment
import com.example.data.model.PostLike
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.example.data.repository.ImageCompressionHelper
import com.example.ui.components.BadgeTone
import com.example.ui.components.ColorfulCircleIconBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.EncodedOrRemoteImage
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VipSegmentedTabs
import com.example.ui.components.YteemIconGradients
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.VipCyan
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldBright
import com.example.ui.theme.VipMagenta
import com.example.ui.theme.VipSunset
import com.example.ui.theme.VipViolet
import com.example.ui.viewmodel.HomeFeedViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch

private enum class FeedFilter(val label: String) {
    ALL("All Posts"),
    PINNED("Pinned"),
    SAVED("Saved"),
    MINE("My Posts")
}

@Composable
fun HomeScreen(
    profile: UserProfile,
    isAdminSession: Boolean = false,
    settings: AppSettings,
    announcements: List<Announcement>,
    feedViewModel: HomeFeedViewModel,
    showCreateSheet: Boolean,
    onDismissCreateSheet: () -> Unit,
    onOpenCreateSheet: () -> Unit,
    onOpenAdminPanel: () -> Unit = {},
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val postsState by feedViewModel.posts.collectAsStateWithLifecycle()
    val savedIdsState by feedViewModel.savedPostIds.collectAsStateWithLifecycle()
    val draftText by feedViewModel.postDraft.collectAsStateWithLifecycle()
    val isSubmitting by feedViewModel.isSubmitting.collectAsStateWithLifecycle()

    val savedIds = (savedIdsState as? UiState.Success)?.data ?: emptySet()

    var filter by remember { mutableStateOf(FeedFilter.ALL) }
    var visibleLimit by remember { mutableIntStateOf(10) }
    var seenTopPostId by remember { mutableStateOf<String?>(null) }
    var editingPost by remember { mutableStateOf<SocialPost?>(null) }
    var commentSheetPost by remember { mutableStateOf<SocialPost?>(null) }
    var reportingPost by remember { mutableStateOf<SocialPost?>(null) }
    var previewImage by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (val state = postsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                EmptyStateView("Unable to load feed", state.message)
            }
            is UiState.Success -> {
                val allPosts = state.data
                val newestId = allPosts.firstOrNull()?.id
                LaunchedEffect(newestId) {
                    if (seenTopPostId == null && newestId != null) {
                        seenTopPostId = newestId
                    }
                }
                val hasNewPosts = seenTopPostId != null && newestId != null && newestId != seenTopPostId

                val filtered = remember(allPosts, filter, savedIds, profile.uid) {
                    when (filter) {
                        FeedFilter.ALL -> allPosts
                        FeedFilter.PINNED -> allPosts.filter { it.pinned }
                        FeedFilter.SAVED -> allPosts.filter { savedIds.contains(it.id) }
                        FeedFilter.MINE -> allPosts.filter { it.authorUid == profile.uid }
                    }
                }
                val paged = remember(filtered, visibleLimit) { filtered.take(visibleLimit) }

                LazyColumn(
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isAdminSession) {
                        item(key = "admin_command_banner") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onOpenAdminPanel() }
                                    .testTag("home_admin_banner")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Filled.AdminPanelSettings,
                                                contentDescription = "Admin Command Center",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Admin Command Center",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "Members · Work Assignments · Payments & Data",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Open Admin Center",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    if (announcements.isNotEmpty() || settings.announcement.isNotBlank()) {
                        item(key = "announcement_banner") {
                            val latest = announcements.firstOrNull()
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Transparent,
                                border = BorderStroke(1.dp, VipGoldBright.copy(alpha = 0.55f)),
                                shadowElevation = 3.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(BluePrimary, VipMagenta, OrangeAccent)
                                            )
                                        )
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.2f),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Filled.Campaign,
                                                contentDescription = "VIP Update",
                                                tint = VipGoldBright,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = latest?.title ?: "VIP Broadcast",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = latest?.message ?: settings.announcement,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.92f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "composer_trigger") {
                        SectionCard(contentPadding = PaddingValues(12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (profile.canPost && settings.allowPosting) {
                                            onOpenCreateSheet()
                                        } else {
                                            onShowToast("Posting is currently restricted for your account")
                                        }
                                    }
                                    .testTag("home_quick_post_bar"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MemberAvatar(profile.fullName, profile.photoUrl, size = 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (profile.canPost && settings.allowPosting)
                                            "आप क्या शेयर करना चाहते हैं? Share update or photos..."
                                        else "Posting is currently paused",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                ColorfulCircleIconBadge(
                                    icon = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = "Add post photo",
                                    gradientColors = YteemIconGradients.FeedMagentaSunset,
                                    containerSize = 36.dp,
                                    iconSize = 19.dp
                                )
                            }
                        }
                    }

                    item(key = "feed_filters") {
                        VipSegmentedTabs(
                            tabs = listOf("Explore Feed", "Saved Posts"),
                            selectedIndex = if (filter == FeedFilter.SAVED) 1 else 0,
                            onSelect = { idx ->
                                filter = if (idx == 1) FeedFilter.SAVED else FeedFilter.ALL
                            }
                        )
                    }

                    if (hasNewPosts) {
                        item(key = "new_posts_chip") {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Button(
                                    onClick = { seenTopPostId = newestId },
                                    shape = RoundedCornerShape(99.dp)
                                ) {
                                    Text("New Posts Available · Refresh View")
                                }
                            }
                        }
                    }

                    if (paged.isEmpty()) {
                        item(key = "empty_posts") {
                            EmptyStateView(
                                title = "No posts in this view",
                                subtitle = "Tap + at the top to share team wins, photos, or updates with members.",
                                icon = Icons.Outlined.DynamicFeed
                            )
                        }
                    } else {
                        items(paged, key = { it.id }) { post ->
                            val likes by remember(post.id) {
                                feedViewModel.observePostLikedFlow(post.id)
                            }.collectAsStateWithLifecycle(initialValue = emptyList<PostLike>())
                            val isLiked = likes.any { it.userId == profile.uid }

                            PostCard(
                                post = post,
                                currentProfile = profile,
                                isAdminSession = isAdminSession,
                                isLiked = isLiked,
                                isSaved = savedIds.contains(post.id),
                                onLikeClick = { feedViewModel.toggleLike(post, profile, isLiked) },
                                onCommentClick = {
                                    feedViewModel.selectPostForComments(post.id)
                                    commentSheetPost = post
                                },
                                onBookmarkClick = { feedViewModel.toggleBookmark(post.id, savedIds.contains(post.id)) },
                                onEditClick = { editingPost = post },
                                onDeleteClick = { feedViewModel.deletePost(post.id) },
                                onPinClick = { feedViewModel.togglePin(post.id, !post.pinned) },
                                onCopyLinkClick = {
                                    clipboard.setText(AnnotatedString("https://yutustore.connect/post/${post.id}"))
                                    onShowToast("Post link copied")
                                },
                                onShareClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "${post.authorName} (${post.authorMemberCode}) on yteem:\n${post.text}"
                                        )
                                    }
                                    try {
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Post"))
                                    } catch (_: Exception) {
                                        onShowToast("No app available to share")
                                    }
                                },
                                onReportClick = { reportingPost = post },
                                onImageClick = { previewImage = it }
                            )
                        }

                        if (filtered.size > visibleLimit) {
                            item(key = "load_more") {
                                OutlinedButton(
                                    onClick = { visibleLimit += 10 },
                                    modifier = Modifier.fillMaxWidth().testTag("load_more_posts_button")
                                ) {
                                    Text("Load More Posts (${filtered.size - visibleLimit} remaining)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet || editingPost != null) {
        PostComposerSheet(
            profile = profile,
            initialPost = editingPost,
            savedDraft = draftText,
            isSubmitting = isSubmitting,
            onSaveDraft = { feedViewModel.saveDraft(it) },
            onPublish = { text, images ->
                val target = editingPost
                if (target == null) {
                    feedViewModel.createPost(profile, text, images) { onDismissCreateSheet() }
                } else {
                    feedViewModel.editPost(target.id, text, images) { editingPost = null }
                }
            },
            onDismiss = {
                editingPost = null
                onDismissCreateSheet()
            }
        )
    }

    val activeCommentPost = commentSheetPost
    if (activeCommentPost != null) {
        val commentsState by feedViewModel.activePostComments.collectAsStateWithLifecycle()
        val comments = (commentsState as? UiState.Success)?.data ?: emptyList()
        PostCommentsSheet(
            post = activeCommentPost,
            currentProfile = profile,
            isAdminSession = isAdminSession,
            comments = comments,
            onAddComment = { text, parentId, replyTo ->
                feedViewModel.addComment(activeCommentPost, profile, text, parentId, replyTo)
            },
            onEditComment = { commentId, newText ->
                feedViewModel.editComment(activeCommentPost.id, commentId, newText)
            },
            onDeleteComment = { commentId ->
                feedViewModel.deleteComment(activeCommentPost, commentId)
            },
            onDismiss = {
                feedViewModel.selectPostForComments(null)
                commentSheetPost = null
            }
        )
    }

    val targetReport = reportingPost
    if (targetReport != null) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportingPost = null },
            title = { Text("Report Post") },
            text = {
                Column {
                    Text("Reported content is sent to yteem Moderation for review.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (spam, abuse, misleading...)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        feedViewModel.reportPost(targetReport, profile, reason)
                        reportingPost = null
                    },
                    enabled = reason.trim().length >= 2
                ) { Text("Submit Report") }
            },
            dismissButton = {
                TextButton(onClick = { reportingPost = null }) { Text("Cancel") }
            }
        )
    }

    previewImage?.let { img ->
        FullScreenImageDialog(imageSource = img, onDismiss = { previewImage = null })
    }
}

@Composable
private fun PostCard(
    post: SocialPost,
    currentProfile: UserProfile,
    isAdminSession: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onPinClick: () -> Unit,
    onCopyLinkClick: () -> Unit,
    onShareClick: () -> Unit,
    onReportClick: () -> Unit,
    onImageClick: (String) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isAuthor = post.authorUid == currentProfile.uid

    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MemberAvatar(post.authorName, post.authorPhotoUrl, size = 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(post.authorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    MemberCodeBadge(post.authorMemberCode)
                }
                Text(
                    text = formatRelativeTime(post.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (post.pinned) {
                StatusPill("Pinned", BadgeTone.INFO)
                Spacer(Modifier.width(4.dp))
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Post options")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (isAuthor) {
                        DropdownMenuItem(
                            text = { Text("Edit Post") },
                            leadingIcon = { Icon(Icons.Filled.Edit, null, tint = VipViolet) },
                            onClick = { menuExpanded = false; onEditClick() }
                        )
                    }
                    if (isAdminSession) {
                        DropdownMenuItem(
                            text = { Text(if (post.pinned) "Unpin Post" else "Pin Post") },
                            leadingIcon = { Icon(Icons.Filled.PushPin, null, tint = VipGold) },
                            onClick = { menuExpanded = false; onPinClick() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Copy Post Link") },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, null, tint = VipCyan) },
                        onClick = { menuExpanded = false; onCopyLinkClick() }
                    )
                    DropdownMenuItem(
                        text = { Text("Share Post") },
                        leadingIcon = { Icon(Icons.Filled.Share, null, tint = StatusSuccess) },
                        onClick = { menuExpanded = false; onShareClick() }
                    )
                    if (!isAuthor) {
                        DropdownMenuItem(
                            text = { Text("Report Post") },
                            leadingIcon = { Icon(Icons.Filled.Flag, null, tint = VipSunset) },
                            onClick = { menuExpanded = false; onReportClick() }
                        )
                    }
                    if (isAuthor || isAdminSession) {
                        DropdownMenuItem(
                            text = { Text("Delete Post", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDeleteClick() }
                        )
                    }
                }
            }
        }

        if (post.text.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(post.text, style = MaterialTheme.typography.bodyLarge)
        }

        if (post.imageUrls.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            if (post.imageUrls.size == 1) {
                EncodedOrRemoteImage(
                    source = post.imageUrls.first(),
                    contentDescription = "Post photo",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onImageClick(post.imageUrls.first()) }
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(post.imageUrls) { img ->
                        EncodedOrRemoteImage(
                            source = img,
                            contentDescription = "Post gallery photo",
                            modifier = Modifier
                                .size(width = 210.dp, height = 190.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onImageClick(img) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onLikeClick, modifier = Modifier.minimumInteractiveComponentSize()) {
                    if (isLiked) {
                        ColorfulCircleIconBadge(
                            icon = Icons.Filled.Favorite,
                            contentDescription = "Like post",
                            gradientColors = YteemIconGradients.RoseCoral,
                            containerSize = 32.dp,
                            iconSize = 17.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.FavoriteBorder,
                            contentDescription = "Like post",
                            tint = VipMagenta
                        )
                    }
                }
                Text(
                    "${post.likeCount}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isLiked) FontWeight.Bold else FontWeight.Medium,
                    color = if (isLiked) VipMagenta else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(10.dp))
                IconButton(onClick = onCommentClick, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = StatusInfo
                    )
                }
                Text("${post.commentCount}", style = MaterialTheme.typography.labelLarge)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onShareClick, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Filled.Share, contentDescription = "Share post", tint = StatusSuccess)
                }
                IconButton(onClick = onBookmarkClick, modifier = Modifier.minimumInteractiveComponentSize()) {
                    if (isSaved) {
                        ColorfulCircleIconBadge(
                            icon = Icons.Filled.Bookmark,
                            contentDescription = "Bookmark post",
                            gradientColors = YteemIconGradients.GoldAmber,
                            containerSize = 32.dp,
                            iconSize = 17.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.BookmarkBorder,
                            contentDescription = "Bookmark post",
                            tint = VipGold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostComposerSheet(
    profile: UserProfile,
    initialPost: SocialPost?,
    savedDraft: String,
    isSubmitting: Boolean,
    onSaveDraft: (String) -> Unit,
    onPublish: (text: String, images: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember(initialPost?.id) {
        mutableStateOf(initialPost?.text ?: savedDraft)
    }
    var images by remember(initialPost?.id) {
        mutableStateOf(initialPost?.imageUrls ?: emptyList())
    }
    var compressing by remember { mutableStateOf(false) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            compressing = true
            scope.launch {
                val compressed = mutableListOf<String>()
                for (uri in uris.take(4 - images.size)) {
                    ImageCompressionHelper.uploadOrCompressImage(
                        context = context,
                        uri = uri,
                        folder = "posts",
                        ownerUid = profile.uid
                    ).onSuccess { compressed.add(it) }
                }
                images = (images + compressed).take(4)
                compressing = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = {
        if (initialPost == null) onSaveDraft(text)
        onDismiss()
    }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("post_composer_sheet")
        ) {
            Text(
                text = if (initialPost == null) "Create New Post" else "Edit Post",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "${profile.fullName} · ${profile.memberCode}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    if (initialPost == null) onSaveDraft(it)
                },
                label = { Text("आप क्या शेयर करना चाहते हैं?") },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth().testTag("post_text_input")
            )
            Spacer(Modifier.height(8.dp))

            val quickEmojis = listOf("🔥", "🚀", "🎯", "💼", "✅", "👏", "💰", "❤️")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickEmojis.forEach { emoji ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.clickable { text += emoji }
                    ) {
                        Text(emoji, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }

            if (images.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(images.indices.toList()) { idx ->
                        Box {
                            EncodedOrRemoteImage(
                                source = images[idx],
                                contentDescription = "Selected photo ${idx + 1}",
                                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp))
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(24.dp)
                                    .clickable { images = images.filterIndexed { i, _ -> i != idx } }
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove photo", tint = Color.White, modifier = Modifier.padding(4.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = images.size < 4 && !compressing
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (compressing) "Compressing..." else "Add Photos (${images.size}/4)")
                }

                Button(
                    onClick = { onPublish(text, images) },
                    enabled = !isSubmitting && !compressing && (text.isNotBlank() || images.isNotEmpty()),
                    modifier = Modifier.testTag("publish_post_button")
                ) {
                    if (isSubmitting) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(if (initialPost == null) "Publish" else "Save Changes")
                }
            }
            Text(
                text = "Note: Text & compressed photos supported (video upload disabled).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostCommentsSheet(
    post: SocialPost,
    currentProfile: UserProfile,
    isAdminSession: Boolean,
    comments: List<PostComment>,
    onAddComment: (text: String, parentId: String?, replyToName: String?) -> Unit,
    onEditComment: (commentId: String, newText: String) -> Unit,
    onDeleteComment: (commentId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<PostComment?>(null) }
    var editingComment by remember { mutableStateOf<PostComment?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Comments (${comments.size})", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (comments.isEmpty()) {
                    item {
                        EmptyStateView("No comments yet", "Start the conversation on this post.")
                    }
                } else {
                    items(comments, key = { it.id }) { comment ->
                        val isMine = comment.authorUid == currentProfile.uid
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = if (comment.parentCommentId != null) 20.dp else 0.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(comment.authorName, style = MaterialTheme.typography.titleSmall)
                                        MemberCodeBadge(comment.authorMemberCode)
                                    }
                                    Text(formatRelativeTime(comment.createdAt), style = MaterialTheme.typography.labelSmall)
                                }
                                if (!comment.replyToName.isNullOrBlank()) {
                                    Text(
                                        text = "Replying to ${comment.replyToName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TextButton(onClick = { replyTarget = comment }) {
                                        Icon(Icons.AutoMirrored.Filled.Reply, null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reply")
                                    }
                                    if (isMine) {
                                        TextButton(onClick = {
                                            editingComment = comment
                                            inputText = comment.text
                                        }) { Text("Edit") }
                                    }
                                    if (isMine || isAdminSession) {
                                        TextButton(onClick = { onDeleteComment(comment.id) }) {
                                            Text("Delete", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (replyTarget != null || editingComment != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (editingComment != null) "Editing comment" else "Replying to ${replyTarget?.authorName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = {
                        replyTarget = null
                        editingComment = null
                        inputText = ""
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Write a comment...") },
                    modifier = Modifier.weight(1f).testTag("comment_input"),
                    maxLines = 3
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val edit = editingComment
                        if (edit != null) {
                            onEditComment(edit.id, inputText)
                            editingComment = null
                        } else {
                            onAddComment(inputText, replyTarget?.id, replyTarget?.authorName)
                            replyTarget = null
                        }
                        inputText = ""
                    },
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("send_comment_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send comment", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

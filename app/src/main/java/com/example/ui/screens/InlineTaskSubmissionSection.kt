package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CreatorLevelCalculator
import com.example.data.model.SubmissionReceipt
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskCampaign
import com.example.data.model.TaskCategory
import com.example.data.model.TaskLinkValidator
import com.example.data.model.TaskPlatform
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.formatCountdownHms
import com.example.data.repository.ServerClock
import com.example.ui.components.BadgeTone
import com.example.ui.components.MemberCodeBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.VipViolet
import kotlinx.coroutines.delay

@Composable
fun InlineTelegramAndSubmissionSection(
    selectedPlatform: TaskPlatform,
    selectedCategory: TaskCategory,
    matchingCampaigns: List<TaskCampaign>,
    selectedCampaign: TaskCampaign?,
    onSelectCampaign: (TaskCampaign) -> Unit,
    profile: UserProfile,
    allSubmissions: List<TaskSubmission>,
    activeSubmission: TaskSubmission?,
    latestReceipt: SubmissionReceipt?,
    telegramUrl: String,
    isBusy: Boolean,
    onSubmitLink: (String) -> Unit,
    onClaimReward: (TaskSubmission) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val accent = platformAccentColor(selectedPlatform)

    var link by remember(selectedPlatform, selectedCategory, selectedCampaign?.id) { mutableStateOf("") }
    val normalized = remember(link) { TaskLinkValidator.normalizeLink(link) }
    val domainError = remember(link, selectedPlatform) {
        if (link.isBlank()) null else TaskLinkValidator.validatePlatformLink(selectedPlatform, link)
    }
    val isDuplicateLocal = remember(normalized, allSubmissions) {
        normalized.length >= 6 && allSubmissions.any {
            it.normalizedLink == normalized && it.statusEnum != SubmissionStatus.REJECTED
        }
    }

    val expectedReward = remember(selectedCampaign, selectedPlatform) {
        if (selectedPlatform == TaskPlatform.INSTAGRAM) 0L
        else selectedCampaign?.rewardAmount ?: 0L
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Telegram Button (Authentic Telegram brand button)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Transparent,
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable {
                    openExternalLinkSafe(
                        context,
                        telegramUrl.ifBlank { "https://t.me/yteemofficial" },
                        onShowToast
                    )
                }
                .testTag("telegram_channel_btn")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF2AABEE), Color(0xFF229ED9), Color(0xFF1986BE))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 13.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_brand_telegram),
                                    contentDescription = "Telegram",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Join Telegram",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Story Videos & Task Updates",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open Telegram",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 2. Inline Task Submission Form — Starts DIRECTLY below Telegram Button
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.35f)),
            shadowElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("inline_task_submission_section")
        ) {
            Column {
                // Top Platform & Task Type Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(platformHeaderBrush(selectedPlatform))
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                                    PlatformBrandIcon(platform = selectedPlatform, size = 22.dp)
                                }
                            }
                            Column {
                                Text(
                                    text = "${selectedPlatform.displayName} · ${selectedCategory.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (selectedCampaign != null) {
                                    Text(
                                        text = selectedCampaign.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.9f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (expectedReward > 0L) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = Color.White
                            ) {
                                Text(
                                    text = "₹${CreatorLevelCalculator.formatInr(expectedReward)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Black,
                                    color = StatusSuccess,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // If multiple live tasks exist for this Platform + Task Type, allow quick tap selection
                    if (matchingCampaigns.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            matchingCampaigns.forEach { camp ->
                                FilterChip(
                                    selected = selectedCampaign?.id == camp.id,
                                    onClick = { onSelectCampaign(camp) },
                                    label = {
                                        Text(
                                            camp.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Story Video Button if selected Story Task includes an Admin video
                    if (selectedCategory == TaskCategory.STORY_TASK && !selectedCampaign?.videoUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { openExternalLinkSafe(context, selectedCampaign!!.videoUrl!!, onShowToast) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, accent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Watch / Download Story Video", color = accent, fontWeight = FontWeight.Bold)
                        }
                    }

                    // ONLY ONE Input Field: Published Story / Reel / Video Link
                    // (NO Profile Link input, NO Screenshot Upload option)
                    OutlinedTextField(
                        value = link,
                        onValueChange = { link = it },
                        label = {
                            Text(
                                when (selectedCategory) {
                                    TaskCategory.STORY_TASK -> "Published Story Link *"
                                    TaskCategory.REEL_TASK -> "Published Reel Link *"
                                    TaskCategory.VIDEO_TASK -> "Published Video Link *"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                when (selectedPlatform) {
                                    TaskPlatform.YOUTUBE -> "https://youtube.com/watch?v=..."
                                    TaskPlatform.INSTAGRAM -> "https://instagram.com/..."
                                    TaskPlatform.FACEBOOK -> "https://facebook.com/..."
                                }
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, tint = accent) },
                        isError = domainError != null || isDuplicateLocal,
                        supportingText = {
                            when {
                                isDuplicateLocal -> Text("Duplicate link", color = StatusError)
                                domainError != null -> Text(domainError, color = StatusError)
                                else -> Text("5h Claim countdown starts on submit")
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inline_published_link_input")
                    )

                    // Submit for Verification Button
                    Button(
                        onClick = {
                            val clean = link.trim()
                            onSubmitLink(clean)
                            link = ""
                        },
                        enabled = !isBusy && link.isNotBlank() && domainError == null && !isDuplicateLocal,
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("inline_submit_for_verification_btn")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Submitting...", fontWeight = FontWeight.ExtraBold)
                        } else {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Submit for Verification", fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    // Active Submission Status + Submission ID + Persistent 5-Hour Countdown + Claim Reward
                    if (activeSubmission != null) {
                        SubmissionTimerAndClaimBlock(
                            submission = activeSubmission,
                            isBusy = isBusy,
                            onClaimReward = onClaimReward,
                            onShowToast = onShowToast
                        )
                    } else if (latestReceipt != null &&
                        latestReceipt.platform == selectedPlatform &&
                        latestReceipt.category == selectedCategory
                    ) {
                        InstantReceiptCountdownBanner(receipt = latestReceipt)
                    }
                }
            }
        }
    }
}

@Composable
private fun InstantReceiptCountdownBanner(receipt: SubmissionReceipt) {
    var remainingMs by remember(receipt.id, receipt.claimUnlockAtMillis) {
        mutableLongStateOf((receipt.claimUnlockAtMillis - ServerClock.currentTimeMillis()).coerceAtLeast(0L))
    }
    LaunchedEffect(receipt.id, receipt.claimUnlockAtMillis) {
        while (true) {
            val left = (receipt.claimUnlockAtMillis - ServerClock.currentTimeMillis()).coerceAtLeast(0L)
            remainingMs = left
            if (left <= 0L) break
            delay(1000L)
        }
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VipViolet.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, VipViolet.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MemberCodeBadge("ID: ${receipt.submissionCode}")
                StatusPill("PENDING VERIFICATION", BadgeTone.WARNING)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Timer, contentDescription = "Countdown", tint = VipViolet, modifier = Modifier.size(18.dp))
                    Text("Claim Reward in", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = formatCountdownHms(remainingMs),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Black,
                    color = VipViolet
                )
            }
        }
    }
}

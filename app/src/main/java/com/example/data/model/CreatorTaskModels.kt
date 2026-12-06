package com.example.data.model

import androidx.annotation.Keep

enum class TaskPlatform(val displayName: String, val shortTag: String) {
    YOUTUBE("YouTube", "YT"),
    INSTAGRAM("Instagram", "IG"),
    FACEBOOK("Facebook", "FB");

    fun supportedCategories(): List<TaskCategory> = when (this) {
        YOUTUBE -> listOf(TaskCategory.VIDEO_TASK)
        INSTAGRAM -> listOf(TaskCategory.STORY_TASK, TaskCategory.REEL_TASK)
        FACEBOOK -> listOf(TaskCategory.STORY_TASK, TaskCategory.REEL_TASK)
    }
}

enum class TaskCategory(val displayName: String, val shortHint: String, val usesProvidedVideo: Boolean) {
    VIDEO_TASK(
        displayName = "Video Task",
        shortHint = "Create & publish your original video. Rewards depend on genuine, policy-compliant views only.",
        usesProvidedVideo = false
    ),
    STORY_TASK(
        displayName = "Story Task",
        shortHint = "Post the provided promotional video directly to your Story and submit the live link.",
        usesProvidedVideo = true
    ),
    REEL_TASK(
        displayName = "Reel Task",
        shortHint = "Create & publish your own original Reel and submit the live Reel link.",
        usesProvidedVideo = false
    )
}

enum class SubmissionStatus { PENDING, APPROVED, REJECTED }

enum class CreatorLevel(
    val displayName: String,
    val minTasks: Int,
    val minEarnings: Long,
    val perkSummary: String
) {
    BRONZE("Bronze", 0, 0L, "Starter creator tier — complete tasks to unlock Silver"),
    SILVER("Silver", 5, 1_000L, "Priority review queue & verified creator badge"),
    GOLD("Gold", 15, 10_000L, "High-reward Reel & YouTube campaigns unlocked"),
    PLATINUM("Platinum", 35, 50_000L, "Top-tier payouts, priority 5-hour settlement & bonuses")
}

data class CreatorLevelProgress(
    val level: CreatorLevel,
    val nextLevel: CreatorLevel?,
    val progressFraction: Float,
    val nextRequirementHint: String
)

object CreatorLevelCalculator {
    fun evaluate(approvedTasks: Int, totalEarnings: Long): CreatorLevelProgress {
        val level = when {
            approvedTasks >= CreatorLevel.PLATINUM.minTasks || totalEarnings >= CreatorLevel.PLATINUM.minEarnings ->
                CreatorLevel.PLATINUM
            approvedTasks >= CreatorLevel.GOLD.minTasks || totalEarnings >= CreatorLevel.GOLD.minEarnings ->
                CreatorLevel.GOLD
            approvedTasks >= CreatorLevel.SILVER.minTasks || totalEarnings >= CreatorLevel.SILVER.minEarnings ->
                CreatorLevel.SILVER
            else -> CreatorLevel.BRONZE
        }
        val next = when (level) {
            CreatorLevel.BRONZE -> CreatorLevel.SILVER
            CreatorLevel.SILVER -> CreatorLevel.GOLD
            CreatorLevel.GOLD -> CreatorLevel.PLATINUM
            CreatorLevel.PLATINUM -> null
        }
        if (next == null) {
            return CreatorLevelProgress(
                level = level,
                nextLevel = null,
                progressFraction = 1f,
                nextRequirementHint = "Maximum Platinum Creator Tier Achieved"
            )
        }
        val taskRatio = (approvedTasks.toFloat() / next.minTasks.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val earnRatio = (totalEarnings.toFloat() / next.minEarnings.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val bestRatio = maxOf(taskRatio, earnRatio)
        val tasksLeft = (next.minTasks - approvedTasks).coerceAtLeast(0)
        return CreatorLevelProgress(
            level = level,
            nextLevel = next,
            progressFraction = bestRatio,
            nextRequirementHint = "$tasksLeft more approved tasks or ₹${formatInr(next.minEarnings)} earned for ${next.displayName}"
        )
    }

    fun formatInr(amount: Long): String {
        val s = amount.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        val rest = s.dropLast(3)
        val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$last3"
    }
}

data class InstagramStoryRewardTier(
    val label: String,
    val minFollowers: Long,
    val maxFollowers: Long,
    val rewardInr: Long
)

object InstagramStoryRewardChart {
    val tiers: List<InstagramStoryRewardTier> = listOf(
        InstagramStoryRewardTier("0–500", 0L, 500L, 15L),
        InstagramStoryRewardTier("501–1K", 501L, 1_000L, 25L),
        InstagramStoryRewardTier("1K–5K", 1_001L, 5_000L, 100L),
        InstagramStoryRewardTier("5K–10K", 5_001L, 10_000L, 500L),
        InstagramStoryRewardTier("10K–50K", 10_001L, 50_000L, 1_000L),
        InstagramStoryRewardTier("50K–100K", 50_001L, 100_000L, 10_000L),
        InstagramStoryRewardTier("100K–500K", 100_001L, 500_000L, 35_000L),
        InstagramStoryRewardTier("500K–1M", 500_001L, 1_000_000L, 50_000L)
    )

    fun rewardForFollowers(followers: Long): Long {
        val safe = followers.coerceAtLeast(0L)
        return tiers.firstOrNull { safe <= it.maxFollowers }?.rewardInr ?: 50_000L
    }

    fun tierForFollowers(followers: Long): InstagramStoryRewardTier {
        val safe = followers.coerceAtLeast(0L)
        return tiers.firstOrNull { safe <= it.maxFollowers } ?: tiers.last()
    }

    fun formatFollowers(count: Long): String = when {
        count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000.0).replace(".0M", "M")
        count >= 1_000L -> String.format("%.1fK", count / 1_000.0).replace(".0K", "K")
        else -> count.toString()
    }
}

object TaskLinkValidator {
    private val URL_REGEX = Regex("^https?://[^\\s]+\\.[^\\s]+$", RegexOption.IGNORE_CASE)

    fun normalizeLink(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(Regex("^https?://(www\\.)?"), "")
            .replace(Regex("\\?.*$"), "")
            .trimEnd('/')
    }

    fun validatePlatformLink(platform: TaskPlatform, raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.length < 10 || !URL_REGEX.matches(trimmed)) {
            return "Enter a valid link starting with https://"
        }
        val norm = normalizeLink(trimmed)
        return when (platform) {
            TaskPlatform.YOUTUBE -> if (norm.contains("youtube.com") || norm.contains("youtu.be")) null
            else "Enter a valid YouTube video link (youtube.com or youtu.be)"
            TaskPlatform.INSTAGRAM -> if (norm.contains("instagram.com") || norm.contains("instagr.am")) null
            else "Enter a valid Instagram Story or Reel link (instagram.com)"
            TaskPlatform.FACEBOOK -> if (norm.contains("facebook.com") || norm.contains("fb.watch") || norm.contains("fb.com")) null
            else "Enter a valid Facebook Story or Reel link (facebook.com or fb.watch)"
        }
    }
}

@Keep
data class TaskCampaign(
    val id: String = "",
    val campaignCode: String = "CT1001",
    val platform: String = TaskPlatform.INSTAGRAM.name,
    val category: String = TaskCategory.STORY_TASK.name,
    val title: String = "",
    val instructions: String = "",
    val videoUrl: String? = null,
    val rewardAmount: Long = 0L,
    val useFollowerChart: Boolean = false,
    val enabled: Boolean = true,
    val deadlineAt: AppTimestamp? = null,
    val createdByUid: String = "",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val platformEnum: TaskPlatform get() = enumValueOrDefault(platform, TaskPlatform.INSTAGRAM)
    val categoryEnum: TaskCategory get() = enumValueOrDefault(category, TaskCategory.STORY_TASK)
    val isIgStoryChart: Boolean get() = useFollowerChart || (platformEnum == TaskPlatform.INSTAGRAM && categoryEnum == TaskCategory.STORY_TASK)

    fun displayRewardFor(verifiedFollowers: Long): Long =
        if (isIgStoryChart) InstagramStoryRewardChart.rewardForFollowers(verifiedFollowers) else rewardAmount
}

const val CLAIM_COUNTDOWN_HOURS = 5L
const val CLAIM_COUNTDOWN_MS = CLAIM_COUNTDOWN_HOURS * 60L * 60L * 1000L

fun formatCountdownHms(remainingMs: Long): String {
    val totalSeconds = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return String.format("%02d:%02d:%02d", hours, minutes, seconds)
}

data class SubmissionReceipt(
    val id: String,
    val submissionCode: String,
    val platform: TaskPlatform,
    val category: TaskCategory,
    val campaignTitle: String,
    val calculatedReward: Long,
    val claimUnlockAtMillis: Long
)

@Keep
data class TaskSubmission(
    val id: String = "",
    val submissionCode: String = "SB1001",
    val campaignId: String = "",
    val campaignCode: String = "",
    val campaignTitle: String = "",
    val platform: String = TaskPlatform.INSTAGRAM.name,
    val category: String = TaskCategory.STORY_TASK.name,
    val creatorUid: String = "",
    val creatorCode: String = "",
    val creatorName: String = "",
    val submittedLink: String = "",
    val normalizedLink: String = "",
    val verifiedFollowersSnapshot: Long = 0L,
    val calculatedReward: Long = 0L,
    val status: String = SubmissionStatus.PENDING.name,
    val adminRemarks: String? = null,
    val rejectionReason: String? = null,
    val reviewedByUid: String? = null,
    val reviewedAt: AppTimestamp? = null,
    val claimUnlockAt: AppTimestamp? = null,
    val rewardClaimed: Boolean = false,
    val rewardClaimedAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val platformEnum: TaskPlatform get() = enumValueOrDefault(platform, TaskPlatform.INSTAGRAM)
    val categoryEnum: TaskCategory get() = enumValueOrDefault(category, TaskCategory.STORY_TASK)
    val statusEnum: SubmissionStatus get() = enumValueOrDefault(status, SubmissionStatus.PENDING)

    /**
     * Server-timestamp-derived unlock epoch in milliseconds (always submittedAt + 5 hours).
     * Never resets on refresh, app close, or logout/re-login.
     */
    fun effectiveClaimUnlockMillis(): Long {
        val explicit = claimUnlockAt?.toDate()?.time
        if (explicit != null && explicit > 0L) return explicit
        val submitted = createdAt?.toDate()?.time
        if (submitted != null && submitted > 0L) return submitted + CLAIM_COUNTDOWN_MS
        return 0L
    }
}

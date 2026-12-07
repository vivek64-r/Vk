package com.example.data.model

import androidx.annotation.Keep
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class AiMode(val value: String, val label: String) {
    AUTOMATIC("automatic", "AI Automatic"),
    HUMAN("human", "Manual Takeover");

    companion object {
        fun fromRaw(raw: String?): AiMode =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: AUTOMATIC
    }
}

enum class HandoffStatus(val value: String, val label: String) {
    NONE("none", "Normal"),
    REQUESTED("requested", "Human Support Required"),
    IN_PROGRESS("in_progress", "Boss Active"),
    RESOLVED("resolved", "Resolved");

    companion object {
        fun fromRaw(raw: String?): HandoffStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: NONE
    }
}

enum class BossRequestType(val displayName: String, val shortLabel: String) {
    DIRECT_CHAT("Talk to Boss", "Direct Chat"),
    MEETING("Book a Meeting", "Meeting"),
    VOICE_CALL("Request a Voice Call", "Voice Call"),
    COMPLAINT("Submit a Complaint", "Complaint"),
    SUGGESTION("Send a Suggestion", "Suggestion"),
    PERSONAL_HELP("Ask for Personal Assistance", "Personal Help"),
    BUSINESS_PROPOSAL("Discuss a Business Proposal", "Proposal"),
    IMPORTANT_ISSUE("Report an Important Issue", "Important");

    companion object {
        fun fromRaw(raw: String?): BossRequestType =
            enumValueOrDefault(raw, DIRECT_CHAT)
    }
}

enum class BossRequestStatus(val value: String, val userLabel: String) {
    PENDING("pending", "Request Submitted"),
    WAITING_FOR_BOSS("waiting_for_boss", "Waiting for Boss"),
    CONFIRMED("confirmed", "Meeting Confirmed"),
    ACCEPTED("accepted", "Accepted"),
    UNDER_REVIEW("under_review", "Under Review"),
    RESOLVED("resolved", "Resolved"),
    COMPLETED("completed", "Completed"),
    REJECTED("rejected", "Rejected"),
    DECLINED("declined", "Declined"),
    IMPLEMENTED("implemented", "Implemented"),
    CANCELLED("cancelled", "Cancelled");

    val isTerminal: Boolean
        get() = this in setOf(RESOLVED, COMPLETED, REJECTED, DECLINED, IMPLEMENTED, CANCELLED)

    fun displayFor(type: BossRequestType): String = when {
        this == ACCEPTED && type == BossRequestType.VOICE_CALL -> "Call Accepted"
        this == CONFIRMED && type == BossRequestType.MEETING -> "Meeting Confirmed"
        this == PENDING && type == BossRequestType.SUGGESTION -> "New"
        else -> userLabel
    }

    companion object {
        fun fromRaw(raw: String?): BossRequestStatus =
            entries.firstOrNull {
                it.value.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: PENDING
    }
}

object BossCommCategories {
    val complaintCategories = listOf(
        "Payment issue",
        "Task rejection",
        "Account problem",
        "Withdrawal issue",
        "Technical problem",
        "Other"
    )

    val suggestionCategories = listOf(
        "App improvement",
        "New feature",
        "Business proposal",
        "General feedback"
    )
}

@Keep
data class BossRequest(
    val id: String = "",
    val requestCode: String = "REQ0001",
    val memberUid: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val memberPhone: String = "",
    val requestType: String = BossRequestType.DIRECT_CHAT.name,
    val category: String = "",
    val description: String = "",
    val relatedRefId: String? = null,
    val attachmentData: String? = null,
    val status: String = BossRequestStatus.PENDING.value,
    val scheduledStartAt: AppTimestamp? = null,
    val scheduledEndAt: AppTimestamp? = null,
    val meetingDurationMins: Int = 15,
    val meetingBufferMins: Int = 5,
    val adminReply: String? = null,
    val internalNotes: String? = null,
    val handledByUid: String? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    val typeEnum: BossRequestType get() = BossRequestType.fromRaw(requestType)
    val statusEnum: BossRequestStatus get() = BossRequestStatus.fromRaw(status)
    val userVisibleStatus: String get() = statusEnum.displayFor(typeEnum)
}

@Keep
data class CommHistoryEvent(
    val id: String = "",
    val memberUid: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val requestId: String? = null,
    val eventType: String = "",
    val actorRole: String = "MEMBER",
    val summary: String = "",
    val createdAt: AppTimestamp? = null
)

@Keep
data class MeetingSlot(
    val startIso: String,
    val endIso: String,
    val displayLabel: String,
    val startMillis: Long,
    val endMillis: Long
)

@Keep
data class MeetingBookingResult(
    val booked: Boolean,
    val requestCode: String = "",
    val requestId: String = "",
    val scheduledStartIso: String = "",
    val scheduledEndIso: String = "",
    val message: String = "",
    val suggestedSlots: List<MeetingSlot> = emptyList()
)

@Keep
data class ChatSendResult(
    val messageId: String = "",
    val aiAllowed: Boolean = false,
    val aiGenerationNonce: Long = 0L
)

/**
 * Pure Asia/Kolkata (IST) Boss meeting schedule calculator & race/AI gating validator.
 * Default window: 10:10 AM – 4:00 PM IST, 15 min duration, 5 min buffer.
 */
object BossMeetingScheduler {
    val IST_TIMEZONE: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    fun parseHmToMinutes(hm: String, defaultMinutes: Int): Int {
        val parts = hm.trim().split(":")
        if (parts.size != 2) return defaultMinutes
        val h = parts[0].toIntOrNull() ?: return defaultMinutes
        val m = parts[1].toIntOrNull() ?: return defaultMinutes
        if (h !in 0..23 || m !in 0..59) return defaultMinutes
        return h * 60 + m
    }

    fun formatIstSlot(startMillis: Long, endMillis: Long): String {
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = IST_TIMEZONE }
        return "${timeFmt.format(Date(startMillis))} – ${timeFmt.format(Date(endMillis))}"
    }

    fun formatIstDateTime(ts: AppTimestamp?): String {
        val date = ts?.toDate() ?: return ""
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply { timeZone = IST_TIMEZONE }
        return "${fmt.format(date)} IST"
    }

    fun formatIsoUtc(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(millis))
    }

    fun istDateString(offsetDays: Int = 0, nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(IST_TIMEZONE).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, offsetDays)
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = IST_TIMEZONE }
        return fmt.format(cal.time)
    }

    fun istDateLabel(dateIso: String): String {
        val parse = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = IST_TIMEZONE }
        val out = SimpleDateFormat("EEE, dd MMM", Locale.US).apply { timeZone = IST_TIMEZONE }
        return runCatching { out.format(parse.parse(dateIso)!!) }.getOrDefault(dateIso)
    }

    fun generateAvailableSlotsForDate(
        dateIsoIst: String,
        startTimeHm: String = "10:10",
        endTimeHm: String = "16:00",
        durationMins: Int = 15,
        bufferMins: Int = 5,
        bookedRangesMillis: List<Pair<Long, Long>> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<MeetingSlot> {
        val parts = dateIsoIst.split("-")
        if (parts.size != 3) return emptyList()
        val year = parts[0].toIntOrNull() ?: return emptyList()
        val month = (parts[1].toIntOrNull() ?: return emptyList()) - 1
        val day = parts[2].toIntOrNull() ?: return emptyList()

        val startMin = parseHmToMinutes(startTimeHm, 10 * 60 + 10)
        val endMin = parseHmToMinutes(endTimeHm, 16 * 60)
        val safeDuration = durationMins.coerceIn(5, 120)
        val safeBuffer = bufferMins.coerceIn(0, 60)
        val stepMins = safeDuration + safeBuffer
        if (startMin + safeDuration > endMin) return emptyList()

        val baseCal = Calendar.getInstance(IST_TIMEZONE).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val midnightMs = baseCal.timeInMillis
        val bufferMs = safeBuffer * 60_000L

        val result = mutableListOf<MeetingSlot>()
        var cursorMin = startMin
        while (cursorMin + safeDuration <= endMin) {
            val slotStart = midnightMs + cursorMin * 60_000L
            val slotEnd = slotStart + safeDuration * 60_000L
            val isFuture = slotStart > nowMillis + 60_000L
            val hasOverlap = bookedRangesMillis.any { (bStart, bEnd) ->
                slotStart < (bEnd + bufferMs) && (slotEnd + bufferMs) > bStart
            }
            if (isFuture && !hasOverlap) {
                result.add(
                    MeetingSlot(
                        startIso = formatIsoUtc(slotStart),
                        endIso = formatIsoUtc(slotEnd),
                        displayLabel = formatIstSlot(slotStart, slotEnd),
                        startMillis = slotStart,
                        endMillis = slotEnd
                    )
                )
            }
            cursorMin += stepMins
        }
        return result
    }

    /**
     * Authoritative guard check matching the server-side SQL check in yteem_post_ai_reply.
     */
    fun canCommitAiReply(
        conversation: Conversation?,
        expectedNonce: Long
    ): Boolean {
        if (conversation == null) return false
        return conversation.aiEnabled &&
            AiMode.fromRaw(conversation.aiMode) == AiMode.AUTOMATIC &&
            conversation.aiGenerationNonce == expectedNonce
    }
}

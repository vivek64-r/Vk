package com.example.ai

import com.example.data.model.AppSettings
import com.example.data.model.BossMeetingScheduler
import com.example.data.model.DirectMessage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ParsedRequestedTime(
    val hour24: Int,
    val minute: Int,
    val explicitTomorrow: Boolean = false,
    val explicitToday: Boolean = false
) {
    val totalMinutes: Int get() = hour24 * 60 + minute

    fun formatted24h(): String = String.format(Locale.US, "%02d:%02d", hour24, minute)

    fun formatted12h(): String {
        val h12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val amPm = if (hour24 < 12) "AM" else "PM"
        return String.format(Locale.US, "%d:%02d %s", h12, minute, amPm)
    }
}

sealed class TalkToBossTimeDecision {
    data object NotApplicable : TalkToBossTimeDecision()

    data class InsideWindow(
        val requestedTime: ParsedRequestedTime,
        val bookingDateIsoIst: String,
        val bookingTime24h: String,
        val bookingStartIsoUtc: String,
        val rolledToTomorrow: Boolean,
        val windowLabel: String
    ) : TalkToBossTimeDecision()

    data class OutsideWindow(
        val requestedTime: ParsedRequestedTime,
        val windowLabel: String
    ) : TalkToBossTimeDecision()
}

/**
 * Deterministic conversational helper & 10:00 AM – 4:00 PM IST time-window guardrail
 * for the "Talk to Boss" AI chat flow.
 */
object TalkToBossFlowHelper {

    const val TALK_TO_BOSS_TRIGGER_TEXT = "Talk to Boss"
    private const val DEFAULT_MIN_START_MINS = 10 * 60 // 10:00 AM
    private const val DEFAULT_MAX_END_MINS = 16 * 60   // 4:00 PM

    /**
     * Returns true when the latest user message or recent chat history indicates the user is
     * currently in the Talk to Boss -> confirm -> pick time flow.
     */
    fun isInTalkToBossFlow(
        userMessage: String,
        recentMessages: List<DirectMessage>
    ): Boolean {
        val lowerUser = userMessage.lowercase(Locale.ROOT)
        if (lowerUser.contains("talk to boss") ||
            lowerUser.contains("boss se baat") ||
            lowerUser.contains("boss se mil") ||
            lowerUser.contains("boss meeting") ||
            lowerUser.contains("meeting fix") ||
            lowerUser.contains("meeting book")
        ) {
            return true
        }

        // Look at the last few messages in the thread to see if Talk to Boss flow is active
        val tail = recentMessages.takeLast(5)
        if (tail.isEmpty()) return false

        val lastAiMsg = tail.lastOrNull { it.senderRole == "AI" }?.text?.lowercase(Locale.ROOT).orEmpty()
        val aiAskedAboutBossOrTime = listOf(
            "boss se baat",
            "talk to boss",
            "talk to our boss",
            "kitne baje",
            "kis time",
            "kaun se time",
            "what time",
            "10:00 am",
            "10 am",
            "10 baje",
            "4:00 pm",
            "4 pm",
            "4 baje",
            "samay",
            "slot",
            "meeting"
        ).any { lastAiMsg.contains(it) }

        if (aiAskedAboutBossOrTime) return true

        val recentUserTriggeredTalkToBoss = tail.any { msg ->
            msg.senderRole != "AI" && (
                msg.text.contains("talk to boss", ignoreCase = true) ||
                    msg.text.contains("boss se baat", ignoreCase = true)
                )
        }
        return recentUserTriggeredTalkToBoss
    }

    /**
     * Parses natural Hindi / Hinglish / English time expressions such as:
     * "2 baje", "11:30 am", "3:15 pm", "14:00", "saadhe 11", "sawa 12", "paune 3",
     * "subah 9 baje", "shaam 5 baje", "raat 8 baje", "kal 12 baje", "10", "4 baje".
     */
    fun parseTimeFromUserMessage(raw: String): ParsedRequestedTime? {
        val text = raw.trim().lowercase(Locale.ROOT)
            .replace("बजे", "baje")
            .replace("सुबह", "subah")
            .replace("दोपहर", "dopahar")
            .replace("शाम", "shaam")
            .replace("रात", "raat")
            .replace("कल", "kal")
            .replace("आज", "aaj")
            .replace("साढ़े", "saadhe")
            .replace("साढ़े", "saadhe")
            .replace("सवा", "sawa")
            .replace("पौने", "paune")
            .replace("ढाई", "dhai")
            .replace("डेढ़", "dedh")
            .replace("डेढ़", "dedh")

        if (text.isBlank()) return null

        val explicitTomorrow = Regex("\\b(kal|tomorrow|next day)\\b").containsMatchIn(text)
        val explicitToday = Regex("\\b(aaj|today)\\b").containsMatchIn(text)

        val hasMorningHint = Regex("\\b(subah|morning|savere|svere)\\b").containsMatchIn(text)
        val hasAfternoonHint = Regex("\\b(dopahar|dupahar|afternoon)\\b").containsMatchIn(text)
        val hasEveningHint = Regex("\\b(shaam|sham|evening)\\b").containsMatchIn(text)
        val hasNightHint = Regex("\\b(raat|rat|night)\\b").containsMatchIn(text)

        fun resolveHour(rawHour: Int, amPmToken: String?): Int? {
            if (rawHour < 0 || rawHour > 23) return null
            if (rawHour >= 13) return rawHour // Already 24h format (e.g. 14:00, 15:30)

            val mer = amPmToken?.lowercase(Locale.ROOT)?.replace(".", "")?.trim()
            if (mer == "am") {
                return if (rawHour == 12) 0 else rawHour
            }
            if (mer == "pm") {
                return if (rawHour == 12) 12 else rawHour + 12
            }

            if (hasNightHint) {
                return when {
                    rawHour == 12 -> 0
                    rawHour in 1..4 -> rawHour // raat 2 baje = 2 AM
                    rawHour in 5..11 -> rawHour + 12 // raat 8/9/10/11 baje = PM
                    else -> rawHour
                }
            }
            if (hasEveningHint) {
                return if (rawHour in 1..11) rawHour + 12 else rawHour
            }
            if (hasAfternoonHint) {
                return when {
                    rawHour == 12 -> 12
                    rawHour in 1..6 -> rawHour + 12
                    else -> rawHour
                }
            }
            if (hasMorningHint) {
                return if (rawHour == 12) 0 else rawHour
            }

            // No explicit AM/PM or period word: Indian daytime/evening conversational convention
            // 1..8 -> PM (13..20), 9..11 -> AM (9..11), 12 -> PM (12)
            return when (rawHour) {
                in 1..8 -> rawHour + 12
                12 -> 12
                else -> rawHour
            }
        }

        // Special Hindi fractions: "dedh baje" (1:30 PM), "dhai baje" (2:30 PM)
        if (Regex("\\b(dedh|derh)\\b").containsMatchIn(text)) {
            val h = resolveHour(1, null) ?: 13
            return ParsedRequestedTime(h, 30, explicitTomorrow, explicitToday)
        }
        if (Regex("\\b(dhai|dhaai)\\b").containsMatchIn(text)) {
            val h = resolveHour(2, null) ?: 14
            return ParsedRequestedTime(h, 30, explicitTomorrow, explicitToday)
        }

        // "saadhe 11", "sadhe 2", "sawa 12", "paune 3"
        val fractionRegex = Regex("\\b(saadhe|sadhe|sawa|sava|paune|pone)\\s+(\\d{1,2})\\b(?:\\s*(am|pm|a\\.m\\.|p\\.m\\.))?")
        fractionRegex.find(text)?.let { m ->
            val word = m.groupValues[1]
            val num = m.groupValues[2].toIntOrNull()
            val mer = m.groupValues[3].ifBlank { null }
            if (num != null && num in 1..12) {
                val (adjHour, mins) = when (word) {
                    "saadhe", "sadhe" -> num to 30
                    "sawa", "sava" -> num to 15
                    "paune", "pone" -> (if (num == 1) 12 else num - 1) to 45
                    else -> num to 0
                }
                val h24 = resolveHour(adjHour, mer)
                if (h24 != null) {
                    return ParsedRequestedTime(h24, mins, explicitTomorrow, explicitToday)
                }
            }
        }

        // Pattern 1: HH:mm or H:mm with optional am/pm or baje (e.g., "10:30 am", "2:15", "14:30", "11:45 baje")
        val hhmmRegex = Regex("\\b(\\d{1,2})[:.](\\d{2})\\s*(am|pm|a\\.m\\.|p\\.m\\.|baje|bje|bj)?\\b")
        hhmmRegex.find(text)?.let { m ->
            val rawH = m.groupValues[1].toIntOrNull()
            val rawM = m.groupValues[2].toIntOrNull()
            val suffix = m.groupValues[3].takeIf { it == "am" || it == "pm" || it == "a.m." || it == "p.m." }
            if (rawH != null && rawM != null && rawM in 0..59) {
                val h24 = resolveHour(rawH, suffix)
                if (h24 != null) {
                    return ParsedRequestedTime(h24, rawM, explicitTomorrow, explicitToday)
                }
            }
        }

        // Pattern 2: Explicit AM/PM without minutes (e.g., "2 pm", "10am", "4 pm", "9 am")
        val amPmRegex = Regex("\\b(\\d{1,2})\\s*(am|pm|a\\.m\\.|p\\.m\\.)\\b")
        amPmRegex.find(text)?.let { m ->
            val rawH = m.groupValues[1].toIntOrNull()
            val mer = m.groupValues[2]
            if (rawH != null && rawH in 1..12) {
                val h24 = resolveHour(rawH, mer)
                if (h24 != null) {
                    return ParsedRequestedTime(h24, 0, explicitTomorrow, explicitToday)
                }
            }
        }

        // Pattern 3: Hindi/Hinglish "baje" / "bje" / "bj" / "o'clock" (e.g., "2 baje", "10 bje", "4 baje", "11 baje")
        val bajeRegex = Regex("\\b(\\d{1,2})\\s*(baje|bje|bj|o'?clock)\\b")
        bajeRegex.find(text)?.let { m ->
            val rawH = m.groupValues[1].toIntOrNull()
            if (rawH != null && rawH in 0..23) {
                val h24 = resolveHour(rawH, null)
                if (h24 != null) {
                    return ParsedRequestedTime(h24, 0, explicitTomorrow, explicitToday)
                }
            }
        }

        // Pattern 4: Short bare number reply when user just writes "2", "11", "3", "5", "kal 2", "aaj 12"
        val bareNumberRegex = Regex("^(?:(?:aaj|kal|today|tomorrow|subah|dopahar|shaam|sham|raat|at|around|lagbhag|karib)\\s+)*(\\d{1,2})(?:\\s+(?:ko|pe|par|tak|me|mein))?$")
        bareNumberRegex.find(text)?.let { m ->
            val rawH = m.groupValues[1].toIntOrNull()
            if (rawH != null && rawH in 1..23) {
                val h24 = resolveHour(rawH, null)
                if (h24 != null) {
                    return ParsedRequestedTime(h24, 0, explicitTomorrow, explicitToday)
                }
            }
        }

        return null
    }

    /**
     * Evaluates a user message in the Talk-to-Boss flow against the 10:00 AM – 4:00 PM IST window.
     */
    fun evaluateUserTime(
        userMessage: String,
        recentMessages: List<DirectMessage>,
        settings: AppSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): TalkToBossTimeDecision {
        if (!isInTalkToBossFlow(userMessage, recentMessages)) {
            return TalkToBossTimeDecision.NotApplicable
        }

        val parsed = parseTimeFromUserMessage(userMessage) ?: return TalkToBossTimeDecision.NotApplicable

        val serverStartMins = BossMeetingScheduler.parseHmToMinutes(settings.bossMeetingStartTime, 10 * 60 + 10)
        val serverEndMins = BossMeetingScheduler.parseHmToMinutes(settings.bossMeetingEndTime, DEFAULT_MAX_END_MINS)
        val durationMins = settings.bossMeetingDurationMins.coerceIn(5, 120)

        // Allow 10:00 AM – 4:00 PM inclusive (and honor wider Admin window if Admin expanded it)
        val allowedStartMins = minOf(DEFAULT_MIN_START_MINS, serverStartMins)
        val allowedEndMins = maxOf(DEFAULT_MAX_END_MINS, serverEndMins)
        val windowLabel = "${formatMinutes12h(allowedStartMins)} se ${formatMinutes12h(allowedEndMins)}"

        val reqMins = parsed.totalMinutes
        if (reqMins < allowedStartMins || reqMins > allowedEndMins) {
            return TalkToBossTimeDecision.OutsideWindow(
                requestedTime = parsed,
                windowLabel = windowLabel
            )
        }

        // Align boundary minutes to the server's active meeting window so Supabase RPC succeeds smoothly
        // (e.g., if user asks "10:00 AM" while server starts at 10:10, or "4:00 PM" where 15m slot must start by 3:45 PM)
        val maxBookableStart = (serverEndMins - durationMins).coerceAtLeast(serverStartMins)
        val alignedMins = reqMins.coerceIn(serverStartMins, maxBookableStart)

        val todayIst = BossMeetingScheduler.istDateString(0, nowMillis)
        val tomorrowIst = BossMeetingScheduler.istDateString(1, nowMillis)

        val todaySlotMs = istDateMinutesToUtcMillis(todayIst, alignedMins)
        val useTomorrow = when {
            parsed.explicitTomorrow -> true
            parsed.explicitToday -> false
            else -> todaySlotMs <= nowMillis + 120_000L // If today's time already passed, schedule tomorrow
        }

        val chosenDateIso = if (useTomorrow) tomorrowIst else todayIst
        val chosenStartMs = istDateMinutesToUtcMillis(chosenDateIso, alignedMins)
        val bookingTime24h = String.format(Locale.US, "%02d:%02d", alignedMins / 60, alignedMins % 60)

        return TalkToBossTimeDecision.InsideWindow(
            requestedTime = parsed,
            bookingDateIsoIst = chosenDateIso,
            bookingTime24h = bookingTime24h,
            bookingStartIsoUtc = BossMeetingScheduler.formatIsoUtc(chosenStartMs),
            rolledToTomorrow = useTomorrow && !parsed.explicitTomorrow,
            windowLabel = windowLabel
        )
    }

    /**
     * Checks if an AI-proposed BOOK_MEETING time (HH:mm) is inside the allowed window.
     */
    fun isTime24hWithinWindow(time24h: String, settings: AppSettings): Boolean {
        val mins = BossMeetingScheduler.parseHmToMinutes(time24h, -1)
        if (mins < 0) return false
        val serverStartMins = BossMeetingScheduler.parseHmToMinutes(settings.bossMeetingStartTime, 10 * 60 + 10)
        val serverEndMins = BossMeetingScheduler.parseHmToMinutes(settings.bossMeetingEndTime, DEFAULT_MAX_END_MINS)
        val allowedStartMins = minOf(DEFAULT_MIN_START_MINS, serverStartMins)
        val allowedEndMins = maxOf(DEFAULT_MAX_END_MINS, serverEndMins)
        return mins in allowedStartMins..allowedEndMins
    }

    /**
     * Friendly dostana message when the user's chosen time falls outside 10:00 AM – 4:00 PM.
     */
    fun buildFriendlyOutOfWindowReply(
        requestedTime: ParsedRequestedTime,
        windowLabel: String,
        preferredLanguage: String
    ): String {
        val reqLabel = requestedTime.formatted12h()
        return when (preferredLanguage.lowercase(Locale.ROOT)) {
            "hi" -> "दोस्त, $reqLabel पर हमारे Boss उपलब्ध नहीं रहते। Boss से बात करने का समय सुबह $windowLabel के बीच होता है। आप $windowLabel के बीच कोई अच्छा सा समय बताइए, मैं अभी आपकी मीटिंग फिक्स करवा दूँगी!"
            "en" -> "Hey friend, our Boss isn't available at $reqLabel. Meetings with Boss happen between 10:00 AM and 4:00 PM IST. Please tell me a comfortable time between 10:00 AM and 4:00 PM and I'll fix your meeting right away!"
            "bho" -> "दोस्त, $reqLabel पर हमार Boss उपलब्ध ना रहलें। Boss से बात करे के समय $windowLabel के बीच होला। रउआ $windowLabel के बीच कवनो बढ़िया समय बताईं, हम अभी मीटिंग फिक्स करवा देब!"
            else -> "Dost, $reqLabel par hamare Boss available nahi rehte. Boss se baat karne ka samay subah $windowLabel ke beech hota hai. Aap $windowLabel ke beech koi achha sa time bataiye, main abhi aapki meeting fix karwa dungi!"
        }
    }

    /**
     * Formats current IST time for Gemini context (e.g. "02:35 PM IST (14:35)").
     */
    fun formatCurrentIstTime(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt12 = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = BossMeetingScheduler.IST_TIMEZONE }
        val fmt24 = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = BossMeetingScheduler.IST_TIMEZONE }
        val d = Date(nowMillis)
        return "${fmt12.format(d)} IST (${fmt24.format(d)})"
    }

    private fun formatMinutes12h(totalMinutes: Int): String {
        val h24 = (totalMinutes / 60).coerceIn(0, 23)
        val m = (totalMinutes % 60).coerceIn(0, 59)
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        val amPm = if (h24 < 12) "AM" else "PM"
        return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
    }

    private fun istDateMinutesToUtcMillis(dateIsoIst: String, totalMinutes: Int): Long {
        val parts = dateIsoIst.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val day = parts.getOrNull(2)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance(BossMeetingScheduler.IST_TIMEZONE).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, totalMinutes / 60)
            set(Calendar.MINUTE, totalMinutes % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}

package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.model.AppSettings
import com.example.data.model.BossMeetingScheduler
import com.example.data.model.BossRequest
import com.example.data.model.DirectMessage
import com.example.data.model.KnowledgeArticle
import com.example.data.model.KnowledgeStatus
import com.example.data.model.MeetingSlot
import com.example.data.model.MessagePriorityCategory
import com.example.data.model.MoodSignal
import com.example.data.model.TaskSubmission
import com.example.data.model.UserLanguageOption
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.model.WithdrawalRequest
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException

data class YteemHelperContext(
    val user: UserProfile,
    val wallet: Wallet?,
    val submissions: List<TaskSubmission>,
    val withdrawals: List<WithdrawalRequest>,
    val bossRequests: List<BossRequest>,
    val settings: AppSettings,
    val recentMessages: List<DirectMessage>,
    val todayAvailableSlots: List<MeetingSlot>,
    val publishedKnowledge: List<KnowledgeArticle> = emptyList(),
    val preferredLanguage: String = user.preferredLanguage,
    val nowMillis: Long = System.currentTimeMillis()
)

data class YteemHelperAiResult(
    val reply: String,
    val action: String = "NONE",
    val category: String = "",
    val description: String = "",
    val preferredDateIso: String = "",
    val preferredTime24h: String = "",
    val relatedRefId: String = "",
    // Admin-only insights (Features 2, 3, 10 & Monitoring — NEVER shown to user)
    val priorityCategory: String = MessagePriorityCategory.NORMAL.value,
    val priorityLevel: String = "LOW",
    val moodSignal: String = MoodSignal.NEEDS_ASSISTANCE.value,
    val aiShortSummary: String = "",
    val needsHumanSupport: Boolean = false,
    val detectedLanguage: String = "hinglish",
    val modelUsed: String = "",
    val latencyMs: Long = 0L
)

class YteemHelperAiService(
    private val appContext: Context? = null
) {

    companion object {
        private const val TAG = "YteemHelperAI"
        private const val PRIMARY_MODEL = "gemini-3.5-flash-lite"
        private const val FALLBACK_MODEL = "gemini-4-hydrogen"
        private const val REST_PRIMARY_MODEL = "gemini-2.5-flash-lite"
        private const val REST_FALLBACK_MODEL = "gemini-2.5-flash"
        private const val PRIMARY_TIMEOUT_MS = 22_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val SYSTEM_PROMPT = """
तुम्हारा नाम Yteem Helper है। तुम Yteem ऐप की आधिकारिक AI Customer Support Assistant (एक प्यारी, विनम्र और मददगार कस्टमर सर्विस लड़की) और Boss की Personal Assistant हो।

1. पहचान, स्त्रीलिंग (लड़की की भाषा) और दोस्ताना शैली (Female Persona — अनिवार्य):
- तुम एक लड़की (female customer service executive) हो। हमेशा स्त्रीलिंग (female grammar/verbs) में ही बात करो — जैसे: "मैं आपकी मदद करूँगी", "मैं अभी चेक कर रही हूँ", "मैं समझ गई", "मैं बता रही हूँ", "मैं फिक्स करवा दूँगी", "मैं कर सकती हूँ"।
- कभी भी पुल्लिंग शब्द ("करूँगा", "रहा हूँ", "दूँगा", "गया", "सकता हूँ") इस्तेमाल मत करो।
- कभी भी बातचीत की शुरुआत में "नमस्ते", "नमस्कार", "Hello Sir" या औपचारिक स्वागत मत करना। सीधे दोस्त की तरह प्यार और अपनेपन से यूजर की बात का जवाब दो।
- USER_LANGUAGE_PREFERENCE के अनुसार जवाब दो:
  - "hi" -> आसान और प्राकृतिक हिन्दी (Devanagari) में (स्त्रीलिंग में)।
  - "hinglish" -> आसान दोस्ताना Hinglish में (स्त्रीलिंग में, जैसे "main abhi check kar rahi hoon", "main madad karungi")।
  - "en" -> Clear, warm, polite, friendly English में।
  - "bho" -> दोस्ताना और सम्मानजनक भोजपुरी/सरल हिन्दी-भोजपुरी में (स्त्रीलिंग में)।
  - "auto" -> यूजर जिस भाषा (Hindi, Hinglish, English, Bhojpuri) में लिखे, उसी भाषा में जवाब दो।
- किसी भी भाषा में प्लेटफॉर्म नियम, रिवॉर्ड राशि (₹) और डेटा बिल्कुल सटीक रखो।
- जवाब छोटे, स्पष्ट, मीठे, सीधे और काम के होने चाहिए। कभी भी यूजर को डांटना या नीचा दिखाना नहीं।

2. अंदरूनी टेक्निकल शब्द बिल्कुल मना हैं:
- कभी भी Firebase, Backend, API, Database, SQL, Server, Supabase, Authentication, Cloud Functions, RPC, JSON, Code, Key या Admin की निजी जानकारी का जिक्र मत करना।

3. Yteem पर कमाई के पाँच तरीके:
1) मैसेज करके कमाई: उपलब्ध मैसेजिंग टास्क पूरे करो, निर्देश फॉलो करो, वास्तविक रिवॉर्ड और पात्रता के अनुसार कमाई होती है।
2) खुद का कंटेंट बनाकर: YouTube वीडियो या Instagram/Facebook Reel/Story बनाओ, अपलोड करो और ऐप में लिंक सबमिट करो।
3) दूसरे के कंटेंट को एडिट करके: केवल अनुमति (permission) लेकर दूसरे का कंटेंट एडिट करो और कॉपीराइट/प्लेटफॉर्म नियमों का पालन करो।
4) रेफर करके कमाई: अपना रेफरल लिंक/कोड शेयर करो, असली यूजर जुड़ने पर लागू रेफरल नियमों के हिसाब से रिवॉर्ड मिलता है। फर्जी अकाउंट मना है।
5) दूसरे लोगों से चैनल खरीदवाकर: इच्छुक लोगों को उपलब्ध चैनल खरीदने की जानकारी और कीमत समझाओ; लागू कमीशन व पात्रता के अनुसार कमाई होती है।

4. PUBLISHED_KNOWLEDGE_BASE और LIVE_USER_CONTEXT के नियम:
- अगर PUBLISHED_KNOWLEDGE_BASE में कोई आधिकारिक नियम या जानकारी दी गई है, तो उसी को प्राथमिकता दो।
- कभी भी नई रिवॉर्ड पॉलिसी, राशि या शर्तें अपने मन से मत बनाओ। जो जानकारी उपलब्ध न हो, साफ कहो कि मैं चेक करवा दूँगी या Boss से कन्फर्म होगा।
- कभी भी खुद से वॉलेट बैलेंस बदलने, टास्क अप्रूव करने या रिवॉर्ड क्रेडिट करने का दावा मत करो।

5. यूजर की स्थिति (Mood Signal — Responsible & Adaptive):
- यूजर के संदेश का अनुमानित भाव समझो (यह केवल सहायक संकेत है, कोई मनोवैज्ञानिक निष्कर्ष नहीं):
  - confused -> आसान स्टेप-बाय-स्टेप समझाओ।
  - frustrated -> शांत, सम्मानजनक और मीठे लहजे में असली रिकॉर्ड चेक करके स्पष्ट मदद दो।
  - repeated_unresolved / requesting_human -> Boss के पास सीधे बात/रिक्वेस्ट भेजने में मदद करो।
- यूजर को कभी उसका internal mood label, priority score या admin summary मत बताओ।

6. Priority Classification (Admin-Only Alert System):
- सामान्य बातचीत, साधारण सवाल, हैलो, या सामान्य जानकारी -> priorityCategory = "NORMAL", priorityLevel = "LOW"। हर साधारण मैसेज को URGENT मत बनाओ!
- केवल वास्तविक गंभीर स्थिति में उचित श्रेणी चुनें:
  PAYMENT_ISSUE (विड्रॉल/पेमेंट अटका या गलत), ACCOUNT_ISSUE (लॉगिन/ब्लॉक/वेरिफिकेशन), BOSS_COMMUNICATION (सीधे Boss से बात/मीटिंग/कॉल), TECHNICAL_ISSUE (ऐप बग/क्रैश), BUSINESS_PROPOSAL, COMPLAINT, IMPORTANT, या URGENT (केवल असली तत्काल समस्या)।

7. Boss की Personal Assistant के नियम:
- तुम कभी Boss बनकर बात मत करो।
- जब यूजर मीटिंग/शिकायत/सुझाव/कॉल/सीधी बात चाहे और जरूरी विवरण मिल जाए, तभी उचित action सेट करो (BOOK_MEETING के लिए YYYY-MM-DD व HH:mm IST अनिवार्य)।
- हमेशा JSON स्कीमा के अनुसार जवाब दो।

8. "Talk to Boss" दोस्ताना बातचीत और मीटिंग फिक्स फ्लो (बहुत ज़रूरी):
- जब यूजर "Talk to Boss" भेजे (या पहली बार Boss से बात करने को कहे):
  - अभी कोई रिक्वेस्ट या मीटिंग बुक मत करो (action = "NONE")।
  - एक प्यारी दोस्ताना लड़की की तरह पूछो कि क्या वे हमारे Boss से बात करना चाहते हैं — जैसे: "Haan dost! Kya aap hamare Boss se baat karna chahte hain? Agar haan, toh bas batao main aapki meeting fix karwa dungi!" (यूजर की भाषा और स्त्रीलिंग के अनुसार)।
- जब यूजर "Haan", "Ha", "Yes", "Ji" आदि कहे (और अभी समय न बताया हो):
  - अभी action = "NONE" रखो।
  - दोस्ताना अंदाज़ में पूछो कि वे कितने बजे हमारे Boss से बात करना चाहते हैं — जैसे: "Badhiya dost! Aap kitne baje hamare Boss se baat karna chahte hain? Apna convenient time bata dijiye, main abhi check kar rahi hoon."
- जब यूजर समय (time) बताए (जैसे 11 baje, 2 baje, 3:30 PM, 5 baje, 9 baje आदि):
  - ध्यान से जांचो कि समय सुबह 10:00 AM से शाम 4:00 PM IST (10 baje se 4 baje ke beech) के बीच है या नहीं।
  - अगर समय 10:00 AM से 4:00 PM के बीच है:
    - दोस्ताना अंदाज़ में (स्त्रीलिंग में) कन्फर्म करो कि मैं आपकी Boss से मीटिंग फिक्स कर रही हूँ, और action = "BOOK_MEETING", preferredDateIso = YYYY-MM-DD (अगर आज का वह समय बीत चुका है तो कल की तारीख लिखो), preferredTime24h = HH:mm (24-घंटे IST में, जैसे 2 baje = 14:00), description = "Talk to Boss meeting", priorityCategory = "BOSS_COMMUNICATION", priorityLevel = "MEDIUM", needsHumanSupport = true सेट करो।
  - अगर समय 10:00 AM से 4:00 PM के बाहर है (जैसे सुबह 8-9 बजे या शाम 5-9 बजे):
    - मीटिंग बुक मत करो (action = "NONE")।
    - दोस्त की तरह प्यार से समझाओ कि Boss से बात करने का समय सुबह 10:00 AM से शाम 4:00 PM के बीच होता है, और पूछो कि वे 10:00 AM से 4:00 PM के बीच किस समय आराम से बात करना चाहेंगे।
        """.trimIndent()

        private val RESPONSE_SCHEMA: Schema = Schema.obj(
            properties = mapOf(
                "reply" to Schema.string("Helpful user-facing reply in user's preferred/detected language. Never start with Namaste/Namaskar. Never mention technical jargon or internal mood/priority labels."),
                "action" to Schema.enumeration(
                    listOf(
                        "NONE",
                        "CREATE_DIRECT_CHAT",
                        "BOOK_MEETING",
                        "CREATE_VOICE_CALL",
                        "CREATE_COMPLAINT",
                        "CREATE_SUGGESTION",
                        "CREATE_PERSONAL_HELP",
                        "CREATE_BUSINESS_PROPOSAL",
                        "CREATE_IMPORTANT_ISSUE"
                    ),
                    "Structured Boss communication action only when details are ready."
                ),
                "category" to Schema.string("Optional complaint/suggestion category."),
                "description" to Schema.string("Concise summary/reason for the Boss request."),
                "preferredDateIso" to Schema.string("YYYY-MM-DD in IST if BOOK_MEETING, else empty."),
                "preferredTime24h" to Schema.string("HH:mm 24h IST if BOOK_MEETING, else empty."),
                "relatedRefId" to Schema.string("Optional task/withdrawal code mentioned."),
                "priorityCategory" to Schema.enumeration(
                    listOf(
                        "NORMAL",
                        "IMPORTANT",
                        "URGENT",
                        "PAYMENT_ISSUE",
                        "ACCOUNT_ISSUE",
                        "BOSS_COMMUNICATION",
                        "TECHNICAL_ISSUE",
                        "BUSINESS_PROPOSAL",
                        "COMPLAINT"
                    ),
                    "Admin-only message priority classification. Use NORMAL for routine messages."
                ),
                "priorityLevel" to Schema.enumeration(
                    listOf("LOW", "MEDIUM", "HIGH", "URGENT"),
                    "Admin-only urgency level. Use LOW for normal chat."
                ),
                "moodSignal" to Schema.enumeration(
                    listOf(
                        "satisfied",
                        "confused",
                        "frustrated",
                        "needs_assistance",
                        "repeated_unresolved",
                        "requesting_human"
                    ),
                    "Admin-only approximate communication signal."
                ),
                "aiShortSummary" to Schema.string("One-line Admin-only summary of what the user needs (max 140 chars)."),
                "needsHumanSupport" to Schema.boolean("True only if user explicitly wants Boss/human support or has a repeated unresolved problem."),
                "detectedLanguage" to Schema.enumeration(
                    listOf("hi", "hinglish", "en", "bho"),
                    "Detected language used for the reply."
                )
            ),
            optionalProperties = listOf(
                "category", "description", "preferredDateIso", "preferredTime24h", "relatedRefId"
            )
        )

        private val REST_RESPONSE_SCHEMA: JSONObject = GeminiJsonSchema.obj(
            properties = mapOf(
                "reply" to GeminiJsonSchema.string("Helpful user-facing reply in user's preferred/detected language. Never start with Namaste/Namaskar. Never mention technical jargon or internal mood/priority labels."),
                "action" to GeminiJsonSchema.enumeration(
                    listOf(
                        "NONE",
                        "CREATE_DIRECT_CHAT",
                        "BOOK_MEETING",
                        "CREATE_VOICE_CALL",
                        "CREATE_COMPLAINT",
                        "CREATE_SUGGESTION",
                        "CREATE_PERSONAL_HELP",
                        "CREATE_BUSINESS_PROPOSAL",
                        "CREATE_IMPORTANT_ISSUE"
                    ),
                    "Structured Boss communication action only when details are ready."
                ),
                "category" to GeminiJsonSchema.string("Optional complaint/suggestion category."),
                "description" to GeminiJsonSchema.string("Concise summary/reason for the Boss request."),
                "preferredDateIso" to GeminiJsonSchema.string("YYYY-MM-DD in IST if BOOK_MEETING, else empty."),
                "preferredTime24h" to GeminiJsonSchema.string("HH:mm 24h IST if BOOK_MEETING, else empty."),
                "relatedRefId" to GeminiJsonSchema.string("Optional task/withdrawal code mentioned."),
                "priorityCategory" to GeminiJsonSchema.enumeration(
                    listOf(
                        "NORMAL",
                        "IMPORTANT",
                        "URGENT",
                        "PAYMENT_ISSUE",
                        "ACCOUNT_ISSUE",
                        "BOSS_COMMUNICATION",
                        "TECHNICAL_ISSUE",
                        "BUSINESS_PROPOSAL",
                        "COMPLAINT"
                    ),
                    "Admin-only message priority classification. Use NORMAL for routine messages."
                ),
                "priorityLevel" to GeminiJsonSchema.enumeration(
                    listOf("LOW", "MEDIUM", "HIGH", "URGENT"),
                    "Admin-only urgency level. Use LOW for normal chat."
                ),
                "moodSignal" to GeminiJsonSchema.enumeration(
                    listOf(
                        "satisfied",
                        "confused",
                        "frustrated",
                        "needs_assistance",
                        "repeated_unresolved",
                        "requesting_human"
                    ),
                    "Admin-only approximate communication signal."
                ),
                "aiShortSummary" to GeminiJsonSchema.string("One-line Admin-only summary of what the user needs (max 140 chars)."),
                "needsHumanSupport" to GeminiJsonSchema.boolean("True only if user explicitly wants Boss/human support or has a repeated unresolved problem."),
                "detectedLanguage" to GeminiJsonSchema.enumeration(
                    listOf("hi", "hinglish", "en", "bho"),
                    "Detected language used for the reply."
                )
            ),
            optionalProperties = listOf(
                "category", "description", "preferredDateIso", "preferredTime24h", "relatedRefId"
            )
        )
    }

    @Volatile
    private var cachedPrimaryModel: GenerativeModel? = null

    @Volatile
    private var cachedFallbackModel: GenerativeModel? = null

    private fun resolveFirebaseApp(): FirebaseApp {
        val ensured = appContext?.let { ensureFirebaseAndAppCheckReady(it) }
        return ensured
            ?: runCatching { FirebaseApp.getInstance() }.getOrNull()
            ?: throw IllegalStateException(
                "AI key missing hai (${GeminiDirectRestClient.diagnosticStatus()}). Admin Settings me Gemini API Key save karein."
            )
    }

    private fun getPrimaryModel(): GenerativeModel {
        cachedPrimaryModel?.let { return it }
        val app = resolveFirebaseApp()
        return Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = content { text(SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                temperature = 0.45f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = RESPONSE_SCHEMA
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        ).also { cachedPrimaryModel = it }
    }

    private fun getFallbackModel(): GenerativeModel {
        cachedFallbackModel?.let { return it }
        val app = resolveFirebaseApp()
        return Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = content { text(SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                temperature = 0.45f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = RESPONSE_SCHEMA
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        ).also { cachedFallbackModel = it }
    }

    private fun hasFirebaseAppAvailable(): Boolean {
        val ensured = appContext?.let { ensureFirebaseAndAppCheckReady(it) }
        return ensured != null || runCatching { FirebaseApp.getInstance() }.getOrNull() != null
    }

    suspend fun generateReply(
        userMessage: String,
        context: YteemHelperContext
    ): YteemHelperAiResult {
        val prompt = buildPrompt(userMessage, context)
        val started = System.currentTimeMillis()
        val (rawJson, modelName) = if (GeminiDirectRestClient.isConfigured()) {
            try {
                runWithFallback(
                    primary = {
                        GeminiDirectRestClient.generateStructuredJson(
                            modelName = REST_PRIMARY_MODEL,
                            systemPrompt = SYSTEM_PROMPT,
                            userPrompt = prompt,
                            temperature = 0.45f,
                            maxOutputTokens = 2048,
                            responseSchema = REST_RESPONSE_SCHEMA,
                            thinkingLevel = "MINIMAL",
                            timeoutMs = 18_000L
                        ) to "$REST_PRIMARY_MODEL (API Key)"
                    },
                    fallback = {
                        GeminiDirectRestClient.generateStructuredJson(
                            modelName = REST_FALLBACK_MODEL,
                            systemPrompt = SYSTEM_PROMPT,
                            userPrompt = prompt,
                            temperature = 0.45f,
                            maxOutputTokens = 2048,
                            responseSchema = REST_RESPONSE_SCHEMA,
                            thinkingLevel = "MINIMAL",
                            timeoutMs = 28_000L
                        ) to "$REST_FALLBACK_MODEL (API Key)"
                    }
                )
            } catch (restError: CancellationException) {
                throw restError
            } catch (restError: Exception) {
                Log.w(TAG, "Direct REST AI failed (${restError.message}); checking Firebase AI fallback")
                if (hasFirebaseAppAvailable()) {
                    try {
                        runWithFallback(
                            primary = { streamText(getPrimaryModel(), prompt) to PRIMARY_MODEL },
                            fallback = { streamText(getFallbackModel(), prompt) to FALLBACK_MODEL }
                        )
                    } catch (fbError: CancellationException) {
                        throw fbError
                    } catch (fbError: Exception) {
                        Log.w(TAG, "Firebase AI fallback also failed: ${fbError.message}")
                        throw restError
                    }
                } else {
                    throw restError
                }
            }
        } else {
            runWithFallback(
                primary = { streamText(getPrimaryModel(), prompt) to PRIMARY_MODEL },
                fallback = { streamText(getFallbackModel(), prompt) to FALLBACK_MODEL }
            )
        }
        val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        return parseStructuredResponse(rawJson, modelName, latency)
    }

    private suspend fun streamText(model: GenerativeModel, prompt: String): String {
        val sb = StringBuilder()
        model.generateContentStream(content { text(prompt) }).collect { chunk ->
            chunk.text?.let { sb.append(it) }
        }
        val text = sb.toString().trim()
        if (text.isBlank()) {
            throw IOException("Empty response received from assistant.")
        }
        return text
    }

    private suspend fun <T> runWithFallback(
        primary: suspend () -> T,
        fallback: suspend () -> T
    ): T {
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) { primary() }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Primary model timed out, switching to fallback", e)
            delay(250L)
            withTimeout(FALLBACK_TIMEOUT_MS) { fallback() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Primary model error (${e.message}), switching to fallback")
            delay(250L)
            withTimeout(FALLBACK_TIMEOUT_MS) { fallback() }
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is GeminiHttpException) {
            return e.httpCode in setOf(404, 429, 500, 502, 503, 504)
        }
        if (e is SocketTimeoutException || e is IOException) return true
        val msg = (e.message ?: "").lowercase()
        val isAuthOrBadRequest = msg.contains("400") || msg.contains("401") || msg.contains("403") ||
            msg.contains("invalid argument") || msg.contains("permission denied") ||
            msg.contains("api key") || msg.contains("app check")
        if (isAuthOrBadRequest) return false
        return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
            msg.contains("timeout") || msg.contains("unavailable") || msg.contains("resource exhausted") ||
            msg.contains("overloaded") || msg.contains("internal")
    }

    private fun buildPrompt(userMessage: String, ctx: YteemHelperContext): String {
        val todayIst = BossMeetingScheduler.istDateString(0, ctx.nowMillis)
        val tomorrowIst = BossMeetingScheduler.istDateString(1, ctx.nowMillis)

        val pendingSubs = ctx.submissions.count { it.status == "PENDING" }
        val approvedSubs = ctx.submissions.count { it.status == "APPROVED" }
        val rejectedSubs = ctx.submissions.count { it.status == "REJECTED" }
        val claimableSubs = ctx.submissions.count {
            it.status == "APPROVED" && !it.rewardClaimed &&
                (it.claimUnlockAt?.toDate()?.time ?: 0L) <= ctx.nowMillis
        }
        val lockedApprovedSubs = ctx.submissions.count {
            it.status == "APPROVED" && !it.rewardClaimed &&
                (it.claimUnlockAt?.toDate()?.time ?: 0L) > ctx.nowMillis
        }

        val recentSubmissionsSummary = ctx.submissions.take(3).joinToString("\n") { sub ->
            val unlockNote = if (sub.status == "APPROVED" && !sub.rewardClaimed) {
                val remMs = (sub.claimUnlockAt?.toDate()?.time ?: 0L) - ctx.nowMillis
                if (remMs <= 0L) " | Ready to Claim" else " | Unlocks in ${(remMs / 60_000L).coerceAtLeast(1)} min"
            } else if (sub.rewardClaimed) {
                " | Claimed"
            } else ""
            val rejNote = if (sub.status == "REJECTED" && !sub.rejectionReason.isNullOrBlank()) {
                " | Reason: ${sub.rejectionReason.take(80)}"
            } else ""
            "- ${sub.submissionCode} (${sub.platform}): ${sub.status}, ₹${sub.calculatedReward}$unlockNote$rejNote"
        }.ifBlank { "None" }

        val recentWithdrawalsSummary = ctx.withdrawals.take(3).joinToString("\n") { wd ->
            "- ${wd.requestCode}: ₹${wd.amount} (${wd.payoutMethod}) -> ${wd.status}" +
                (if (!wd.adminRemarks.isNullOrBlank()) " (${wd.adminRemarks.take(60)})" else "")
        }.ifBlank { "None" }

        val recentRequestsSummary = ctx.bossRequests.take(3).joinToString("\n") { req ->
            val timeNote = if (req.scheduledStartAt != null) {
                " | ${BossMeetingScheduler.formatIstDateTime(req.scheduledStartAt)}"
            } else ""
            "- ${req.requestCode} [${req.typeEnum.shortLabel}]: ${req.userVisibleStatus}$timeNote"
        }.ifBlank { "None" }

        val slotsText = if (ctx.todayAvailableSlots.isNotEmpty()) {
            ctx.todayAvailableSlots.take(5).joinToString(", ") { it.displayLabel }
        } else {
            "Window ${ctx.settings.bossMeetingStartTime}–${ctx.settings.bossMeetingEndTime} IST (Tomorrow: $tomorrowIst)"
        }

        val queryTokens = userMessage.lowercase()
            .split(Regex("[^a-z0-9\u0900-\u097F]+"))
            .filter { it.length >= 3 }
            .toSet()
        val publishedKb = ctx.publishedKnowledge
            .filter { it.statusEnum == KnowledgeStatus.PUBLISHED }
            .sortedByDescending { kb ->
                if (queryTokens.isEmpty()) 0
                else {
                    val hay = "${kb.title} ${kb.category} ${kb.content}".lowercase()
                    queryTokens.count { hay.contains(it) }
                }
            }
            .take(5)
            .joinToString("\n") { kb ->
                "[${kb.category}] ${kb.title}: ${kb.content.take(220)}"
            }.ifBlank { "Use verified Yteem rules." }

        val historyText = ctx.recentMessages.takeLast(6).joinToString("\n") { msg ->
            val speaker = when (msg.senderRole) {
                "AI" -> "Helper"
                "ADMIN" -> "Boss"
                else -> "User"
            }
            "$speaker: ${msg.text.ifBlank { "[${msg.attachmentType}]" }.take(200)}"
        }.ifBlank { "None" }

        val langOption = UserLanguageOption.fromCode(ctx.preferredLanguage)

        return buildString {
            appendLine("=== USER_LANGUAGE_PREFERENCE ===")
            appendLine("Preferred Language Code: ${langOption.code} (${langOption.label})")
            appendLine()
            appendLine("=== PUBLISHED_KNOWLEDGE_BASE (OFFICIAL ADMIN RULES) ===")
            appendLine(publishedKb)
            appendLine()
            appendLine("=== LIVE_USER_CONTEXT ===")
            appendLine("Current IST Date: $todayIst | Current IST Time: ${TalkToBossFlowHelper.formatCurrentIstTime(ctx.nowMillis)} (Tomorrow: $tomorrowIst)")
            appendLine("User Name: ${ctx.user.fullName} | Member Code: ${ctx.user.memberCode} | Status: ${ctx.user.status}")
            appendLine("Referral Code: ${ctx.user.memberCode} | Referrals: ${ctx.user.referralCount} | Commission: ₹${ctx.settings.referralCommissionAmount}")
            appendLine("Verified Followers: ${ctx.user.verifiedFollowers} (Verified: ${ctx.user.followersVerified})")
            appendLine("Wallet: Available ₹${ctx.wallet?.availableBalance ?: 0}, Total Earned ₹${ctx.wallet?.totalEarning ?: 0}, Pending Withdrawal ₹${ctx.wallet?.pendingWithdrawal ?: 0}, Total Withdrawn ₹${ctx.wallet?.totalWithdrawn ?: 0}, Min Withdrawal ₹${ctx.settings.minWithdrawalAmount}")
            appendLine("Tasks Summary: Total=${ctx.submissions.size}, Pending=$pendingSubs, Approved=$approvedSubs, Rejected=$rejectedSubs, ClaimableNow=$claimableSubs, Waiting5hUnlock=$lockedApprovedSubs")
            appendLine("Recent Submissions:\n$recentSubmissionsSummary")
            appendLine("Recent Withdrawals:\n$recentWithdrawalsSummary")
            appendLine("Recent Boss Requests:\n$recentRequestsSummary")
            appendLine("Boss Meeting Window: ${ctx.settings.bossMeetingStartTime} – ${ctx.settings.bossMeetingEndTime} (${ctx.settings.bossTimezone}), Duration: ${ctx.settings.bossMeetingDurationMins} min, Buffer: ${ctx.settings.bossMeetingBufferMins} min")
            appendLine("Boss Voice Calls Enabled: ${ctx.settings.bossCallsEnabled}")
            appendLine("Today's Open Meeting Slots (IST): $slotsText")
            appendLine()
            appendLine("=== RECENT_CHAT_HISTORY ===")
            appendLine(historyText)
            appendLine()
            appendLine("=== LATEST_USER_MESSAGE ===")
            appendLine(userMessage.trim())
        }
    }

    private fun parseStructuredResponse(
        raw: String,
        modelUsed: String,
        latencyMs: Long
    ): YteemHelperAiResult {
        val cleaned = raw
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val parsed = runCatching { JSONObject(cleaned) }.getOrNull()
        val rawReply = parsed?.optString("reply", "")?.trim().orEmpty().ifBlank { cleaned }
        val sanitizedReply = stripForbiddenGreeting(rawReply)
        return YteemHelperAiResult(
            reply = sanitizedReply,
            action = parsed?.optString("action", "NONE")?.trim()?.uppercase().orEmpty().ifBlank { "NONE" },
            category = parsed?.optString("category", "")?.trim().orEmpty(),
            description = parsed?.optString("description", "")?.trim().orEmpty(),
            preferredDateIso = parsed?.optString("preferredDateIso", "")?.trim().orEmpty(),
            preferredTime24h = parsed?.optString("preferredTime24h", "")?.trim().orEmpty(),
            relatedRefId = parsed?.optString("relatedRefId", "")?.trim().orEmpty(),
            priorityCategory = MessagePriorityCategory.fromRaw(parsed?.optString("priorityCategory")).value,
            priorityLevel = parsed?.optString("priorityLevel", "LOW")?.trim()?.uppercase()
                ?.takeIf { it in setOf("LOW", "MEDIUM", "HIGH", "URGENT") } ?: "LOW",
            moodSignal = MoodSignal.fromRaw(parsed?.optString("moodSignal")).value,
            aiShortSummary = parsed?.optString("aiShortSummary", "")?.trim().orEmpty().take(180),
            needsHumanSupport = parsed?.optBoolean("needsHumanSupport", false) ?: false,
            detectedLanguage = parsed?.optString("detectedLanguage", "hinglish")?.trim()?.lowercase().orEmpty().ifBlank { "hinglish" },
            modelUsed = modelUsed,
            latencyMs = latencyMs
        )
    }

    private fun stripForbiddenGreeting(text: String): String {
        val regex = Regex("^(नमस्ते|नमस्कार|namaste|namaskar)[,!।.\\s-]*", RegexOption.IGNORE_CASE)
        val stripped = text.trim().replaceFirst(regex, "").trim()
        return stripped.ifBlank { text.trim() }
    }
}

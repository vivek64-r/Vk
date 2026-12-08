package com.example.ai

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

class GeminiHttpException(
    val httpCode: Int,
    override val message: String
) : IOException("Gemini API HTTP $httpCode: $message")

/**
 * Lightweight OpenAPI-style JSON schema builder matching Gemini REST v1beta `responseSchema`.
 */
object GeminiJsonSchema {
    fun obj(
        properties: Map<String, JSONObject>,
        optionalProperties: List<String> = emptyList(),
        description: String? = null
    ): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        if (!description.isNullOrBlank()) put("description", description)
        val propsObj = JSONObject()
        properties.forEach { (k, v) -> propsObj.put(k, v) }
        put("properties", propsObj)
        val optionalSet = optionalProperties.toSet()
        val requiredKeys = properties.keys.filter { it !in optionalSet }
        if (requiredKeys.isNotEmpty()) {
            put("required", JSONArray(requiredKeys))
        }
    }

    fun string(description: String? = null): JSONObject = JSONObject().apply {
        put("type", "STRING")
        if (!description.isNullOrBlank()) put("description", description)
    }

    fun enumeration(values: List<String>, description: String? = null): JSONObject = JSONObject().apply {
        put("type", "STRING")
        put("enum", JSONArray(values))
        if (!description.isNullOrBlank()) put("description", description)
    }

    fun boolean(description: String? = null): JSONObject = JSONObject().apply {
        put("type", "BOOLEAN")
        if (!description.isNullOrBlank()) put("description", description)
    }

    fun integer(description: String? = null): JSONObject = JSONObject().apply {
        put("type", "INTEGER")
        if (!description.isNullOrBlank()) put("description", description)
    }

    fun array(items: JSONObject, description: String? = null): JSONObject = JSONObject().apply {
        put("type", "ARRAY")
        put("items", items)
        if (!description.isNullOrBlank()) put("description", description)
    }
}

/**
 * Direct Gemini REST API client powered by Admin-saved API key or [BuildConfig.GEMINI_API_KEY].
 * Features:
 * - Supports both Gemini Developer API (`AIza*`) and Vertex AI Express Mode (`AQ.*`) keys.
 * - Uses active Gemini 4 / Gemini 3.8 / Gemini 3.5 / Gemini 2.5 models (zero retired 2.0 models).
 * - Automatically caches the last working model per key for instant ~1s subsequent chat replies.
 * - Live self-healing model discovery via `GET /v1beta/models` if static candidate IDs return 404.
 */
object GeminiDirectRestClient {

    private const val GEMINI_DEV_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val VERTEX_EXPRESS_BASE_URL = "https://aiplatform.googleapis.com/v1/publishers/google/models"

    @Volatile
    private var runtimeApiKey: String = ""

    private val lastWorkingModelByKey = ConcurrentHashMap<Int, String>()
    private val discoveredModelsByKey = ConcurrentHashMap<Int, Pair<Long, List<String>>>()
    private const val DISCOVERY_CACHE_TTL_MS = 30 * 60_000L

    fun updateRuntimeApiKey(key: String?) {
        val clean = key?.trim().orEmpty()
        if (clean != runtimeApiKey) {
            runtimeApiKey = clean
            lastWorkingModelByKey.clear()
            discoveredModelsByKey.clear()
        }
    }

    fun currentRuntimeApiKey(): String = runtimeApiKey

    private fun isUsableKey(candidate: String): Boolean {
        val key = candidate.trim()
        if (key.length < 16) return false
        val upper = key.uppercase()
        if (upper.contains("PLACEHOLDER") || upper.contains("YOUR_") || upper.contains("DEFAULT_VALUE")) {
            return false
        }
        return true
    }

    fun resolvedApiKey(rawKey: String? = null): String {
        if (rawKey != null) return rawKey.trim()
        val runtime = runtimeApiKey.trim()
        if (isUsableKey(runtime)) return runtime
        return BuildConfig.GEMINI_API_KEY.trim()
    }

    fun isConfigured(rawKey: String? = null): Boolean =
        isUsableKey(resolvedApiKey(rawKey))

    fun isVertexExpressKey(rawKey: String? = null): Boolean =
        resolvedApiKey(rawKey).startsWith("AQ.")

    fun activeKeySource(): String = when {
        isUsableKey(runtimeApiKey) -> "Admin Settings"
        isUsableKey(BuildConfig.GEMINI_API_KEY) -> "Build Secrets"
        else -> "Not Set"
    }

    fun maskKeyForDisplay(rawKey: String): String {
        val clean = rawKey.trim()
        if (clean.length <= 10) return if (clean.isEmpty()) "" else "••••••••"
        return "${clean.take(6)}••••••••${clean.takeLast(4)}"
    }

    fun diagnosticStatus(rawKey: String? = null): String {
        val key = resolvedApiKey(rawKey)
        val buildTag = if (BuildConfig.DEBUG) "debug" else "release"
        val keyState = when {
            key.isEmpty() -> "EMPTY"
            key.uppercase().let { it.contains("PLACEHOLDER") || it.contains("YOUR_") || it.contains("DEFAULT_VALUE") } -> "PLACEHOLDER"
            key.length < 16 -> "SHORT"
            else -> "READY"
        }
        return "$buildTag/$keyState"
    }

    suspend fun testApiKey(rawKey: String): Result<String> = withContext(Dispatchers.IO) {
        val key = rawKey.trim()
        if (!isUsableKey(key)) {
            return@withContext Result.failure(IllegalArgumentException("Valid Gemini API Key darj karein (min 16 chars)."))
        }
        runCatching {
            val response = generateStructuredJson(
                modelName = "gemini-4-hydrogen",
                systemPrompt = "Reply with JSON {\"status\":\"OK\"}.",
                userPrompt = "ping",
                temperature = 0.0f,
                maxOutputTokens = 128,
                responseSchema = GeminiJsonSchema.obj(
                    properties = mapOf("status" to GeminiJsonSchema.string("OK"))
                ),
                thinkingLevel = "LOW",
                timeoutMs = 14_000L,
                apiKey = key
            )
            if (response.isBlank()) throw IOException("Empty response from AI")
            val activeModel = lastWorkingModelByKey[key.hashCode()]?.ifBlank { null }
            val modeLabel = if (isVertexExpressKey(key)) "Vertex Express" else "Gemini API"
            if (activeModel != null) "Connected ($activeModel · $modeLabel)" else "Connected ($modeLabel)"
        }
    }

    internal fun buildEndpointUrl(modelName: String, apiKey: String = ""): String {
        val base = if (isVertexExpressKey(apiKey)) VERTEX_EXPRESS_BASE_URL else GEMINI_DEV_BASE_URL
        return "$base/${modelName.trim()}:generateContent"
    }

    internal fun resolveCandidateModels(requestedModel: String, apiKey: String): List<String> {
        val req = requestedModel.trim()
        val cached = lastWorkingModelByKey[apiKey.hashCode()]?.trim().orEmpty()
        val ordered = if (isVertexExpressKey(apiKey)) {
            listOf(
                cached,
                req,
                "gemini-3.8-flash",
                "gemini-3.5-flash-lite",
                "gemini-2.5-flash",
                "gemini-2.5-flash-lite"
            )
        } else {
            listOf(
                cached,
                req,
                "gemini-3.8-flash",
                "gemini-3.5-flash",
                "gemini-3.5-flash-lite",
                "gemini-2.5-flash",
                "gemini-2.5-flash-lite"
            )
        }
        return ordered.filter { it.isNotBlank() }.distinct()
    }

    internal fun parseAndRankDiscoveredModels(rawModelsJson: String): List<String> {
        val root = runCatching { JSONObject(rawModelsJson) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("models") ?: return emptyList()
        val excludedTokens = listOf(
            "embedding", "imagen", "veo", "tts", "audio", "live", "aqa",
            "bisection", "robotics", "computer-use", "deep-research",
            "2.0-flash", "1.5-", "1.0-", "vision", "learnlm"
        )
        val candidates = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val methods = item.optJSONArray("supportedGenerationMethods") ?: continue
            var supportsGenerate = false
            for (j in 0 until methods.length()) {
                if (methods.optString(j) == "generateContent") {
                    supportsGenerate = true
                    break
                }
            }
            if (!supportsGenerate) continue
            val cleanName = item.optString("name", "").removePrefix("models/").trim()
            if (cleanName.isBlank()) continue
            val lower = cleanName.lowercase()
            if (!lower.startsWith("gemini-")) continue
            if (excludedTokens.any { lower.contains(it) }) continue
            candidates.add(cleanName)
        }

        fun rank(name: String): Int {
            val l = name.lowercase()
            return when {
                l.startsWith("gemini-4-hydrogen") -> 0
                l.startsWith("gemini-4") && l.contains("flash") -> 1
                l.startsWith("gemini-4") -> 2
                l.startsWith("gemini-3.8-flash") -> 3
                l.startsWith("gemini-3.6-flash") -> 4
                l.startsWith("gemini-3.5-flash") && !l.contains("lite") -> 5
                l.startsWith("gemini-3.5-flash-lite") -> 6
                l.startsWith("gemini-3") && l.contains("flash") -> 7
                l.startsWith("gemini-3") -> 8
                l.startsWith("gemini-2.5-flash") && !l.contains("lite") && !l.contains("preview") -> 9
                l.startsWith("gemini-2.5-flash-lite") && !l.contains("preview") -> 10
                l.startsWith("gemini-2.5-flash") -> 11
                l.startsWith("gemini-2.5-pro") -> 12
                else -> 20
            }
        }

        return candidates.distinct().sortedBy { rank(it) }
    }

    private fun discoverLiveModels(apiKey: String): List<String> {
        val cacheKey = apiKey.hashCode()
        val now = System.currentTimeMillis()
        discoveredModelsByKey[cacheKey]?.let { (ts, cached) ->
            if (now - ts < DISCOVERY_CACHE_TTL_MS && cached.isNotEmpty()) {
                return cached
            }
        }
        val conn = (URL(GEMINI_DEV_BASE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 8_000
            useCaches = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Connection", "close")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) return emptyList()
            val body = conn.inputStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val ranked = parseAndRankDiscoveredModels(body)
            if (ranked.isNotEmpty()) {
                discoveredModelsByKey[cacheKey] = now to ranked
            }
            ranked
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    internal fun buildRequestBody(
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
        maxOutputTokens: Int,
        responseSchema: JSONObject?,
        thinkingLevel: String?,
        thinkingBudget: Int? = null
    ): String {
        val generationConfig = JSONObject().apply {
            put("temperature", temperature.toDouble())
            put("maxOutputTokens", maxOutputTokens)
            put("responseMimeType", "application/json")
            if (responseSchema != null) {
                put("responseSchema", responseSchema)
            }
            if (thinkingBudget != null) {
                put(
                    "thinkingConfig",
                    JSONObject().put("thinkingBudget", thinkingBudget)
                )
            } else if (!thinkingLevel.isNullOrBlank()) {
                put(
                    "thinkingConfig",
                    JSONObject().put("thinkingLevel", thinkingLevel.trim().uppercase())
                )
            }
        }

        val root = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
            }
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    }
                )
            )
            put("generationConfig", generationConfig)
        }
        return root.toString()
    }

    internal fun extractTextFromResponse(rawBody: String): String {
        val root = JSONObject(rawBody)
        val candidates = root.optJSONArray("candidates")
            ?: throw IOException("No response candidates returned by Gemini API.")
        val first = candidates.optJSONObject(0)
            ?: throw IOException("Empty candidate in Gemini API response.")
        val content = first.optJSONObject("content")
            ?: throw IOException("Missing content block in Gemini API response.")
        val parts = content.optJSONArray("parts")
            ?: throw IOException("Missing response parts in Gemini API response.")

        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            // Skip internal reasoning/thought chunks emitted by thinking-enabled models
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) sb.append(text)
        }
        val result = sb.toString().trim()
        if (result.isBlank()) {
            throw IOException("Empty text response received from Gemini API.")
        }
        return result
    }

    internal fun extractErrorMessage(httpCode: Int, rawErrorBody: String?): String {
        if (!rawErrorBody.isNullOrBlank()) {
            val parsed = runCatching {
                JSONObject(rawErrorBody).optJSONObject("error")?.optString("message", "").orEmpty()
            }.getOrNull()
            if (!parsed.isNullOrBlank()) return parsed.trim()
        }
        return when (httpCode) {
            400 -> "Invalid AI request configuration."
            401, 403 -> "Invalid or unauthorized Gemini API key. Admin Settings me API key check karein."
            404 -> "Selected Gemini model was not found for this API key."
            429 -> "Gemini API quota/rate limit reached. Thodi der baad retry karein."
            503, 504 -> "Gemini AI server is temporarily busy."
            else -> "HTTP error $httpCode from Gemini API."
        }
    }

    private fun resolveThinkingParams(
        candidateModel: String,
        requestedThinkingLevel: String?,
        isVertex: Boolean
    ): Pair<String?, Int?> {
        if (isVertex) return null to null
        val lower = candidateModel.lowercase()
        return when {
            lower == "gemini-4-hydrogen" || lower == "gemini-3.8-flash" -> "LOW" to null
            lower == "gemini-3.5-flash-lite" -> "MINIMAL" to null
            lower.startsWith("gemini-2.5-flash") && !lower.contains("lite") -> {
                if (requestedThinkingLevel == null || requestedThinkingLevel.equals("MINIMAL", ignoreCase = true)) {
                    null to 0
                } else {
                    null to null
                }
            }
            else -> null to null
        }
    }

    suspend fun generateStructuredJson(
        modelName: String,
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
        maxOutputTokens: Int,
        responseSchema: JSONObject?,
        thinkingLevel: String?,
        timeoutMs: Long,
        apiKey: String? = null
    ): String = withContext(Dispatchers.IO) {
        val key = resolvedApiKey(apiKey)
        if (!isConfigured(key)) {
            throw IllegalStateException(
                "AI key missing hai (${diagnosticStatus(key)}). Admin Settings me Gemini API Key save karein."
            )
        }

        val initialCandidates = resolveCandidateModels(modelName, key)
        val tried = LinkedHashSet<String>()
        var lastError: Exception? = null
        var firstNon404Error: Exception? = null
        val perCandidateTimeout = timeoutMs.coerceIn(10_000L, 30_000L)
        val isVertex = isVertexExpressKey(key)

        suspend fun tryCandidateList(list: List<String>): String? {
            for ((index, candidateModel) in list.withIndex()) {
                if (!tried.add(candidateModel)) continue
                val (effLevel, effBudget) = resolveThinkingParams(candidateModel, thinkingLevel, isVertex)
                try {
                    val result = executeWithAdaptiveRetry(
                        modelName = candidateModel,
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        temperature = temperature,
                        maxOutputTokens = maxOutputTokens,
                        responseSchema = responseSchema,
                        thinkingLevel = effLevel,
                        thinkingBudget = effBudget,
                        timeoutMs = perCandidateTimeout,
                        apiKey = key
                    )
                    lastWorkingModelByKey[key.hashCode()] = candidateModel
                    return result
                } catch (e: GeminiHttpException) {
                    lastError = e
                    if (e.httpCode != 404 && firstNon404Error == null) {
                        firstNon404Error = e
                    }
                    // If cached model stopped working, clear cache so we don't stick to it
                    if (lastWorkingModelByKey[key.hashCode()] == candidateModel) {
                        lastWorkingModelByKey.remove(key.hashCode())
                    }
                    val retryableHttp = e.httpCode in setOf(400, 404, 429, 500, 502, 503, 504)
                    if (retryableHttp) {
                        if (index < list.lastIndex) delay(150L)
                        continue
                    }
                    throw e
                } catch (e: SocketTimeoutException) {
                    lastError = e
                    if (firstNon404Error == null) firstNon404Error = e
                    if (index < list.lastIndex) delay(150L)
                    continue
                } catch (e: IOException) {
                    lastError = e
                    if (firstNon404Error == null) firstNon404Error = e
                    if (index < list.lastIndex) delay(150L)
                    continue
                }
            }
            return null
        }

        // Phase 1: Try known active candidates (starting with cached working model if present)
        tryCandidateList(initialCandidates)?.let { return@withContext it }

        // Phase 2: Self-healing live model discovery via GET /v1beta/models
        val discovered = discoverLiveModels(key).filterNot { it in tried }.take(3)
        if (discovered.isNotEmpty()) {
            tryCandidateList(discovered)?.let { return@withContext it }
        }

        // Surface the most actionable error (avoid letting a trailing 404 hide a 429/403/timeout)
        throw (firstNon404Error ?: lastError ?: IOException("Gemini API request failed for all available models."))
    }

    private fun executeWithAdaptiveRetry(
        modelName: String,
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
        maxOutputTokens: Int,
        responseSchema: JSONObject?,
        thinkingLevel: String?,
        thinkingBudget: Int?,
        timeoutMs: Long,
        apiKey: String
    ): String {
        val primaryBase = if (isVertexExpressKey(apiKey)) VERTEX_EXPRESS_BASE_URL else GEMINI_DEV_BASE_URL
        val alternateBase = if (isVertexExpressKey(apiKey)) GEMINI_DEV_BASE_URL else VERTEX_EXPRESS_BASE_URL
        val primaryEndpoint = "$primaryBase/${modelName.trim()}:generateContent"

        return try {
            executeRequest(
                endpoint = primaryEndpoint,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                temperature = temperature,
                maxOutputTokens = maxOutputTokens,
                responseSchema = responseSchema,
                thinkingLevel = thinkingLevel,
                thinkingBudget = thinkingBudget,
                timeoutMs = timeoutMs,
                apiKey = apiKey
            )
        } catch (e: GeminiHttpException) {
            when {
                // Any HTTP 400 with thinkingConfig set -> retry immediately without thinkingConfig
                e.httpCode == 400 && (!thinkingLevel.isNullOrBlank() || thinkingBudget != null) -> {
                    try {
                        executeRequest(
                            endpoint = primaryEndpoint,
                            systemPrompt = systemPrompt,
                            userPrompt = userPrompt,
                            temperature = temperature,
                            maxOutputTokens = maxOutputTokens,
                            responseSchema = responseSchema,
                            thinkingLevel = null,
                            thinkingBudget = null,
                            timeoutMs = timeoutMs,
                            apiKey = apiKey
                        )
                    } catch (e2: GeminiHttpException) {
                        if (e2.httpCode == 400 && responseSchema != null) {
                            executeRequest(
                                endpoint = primaryEndpoint,
                                systemPrompt = systemPrompt,
                                userPrompt = userPrompt,
                                temperature = temperature,
                                maxOutputTokens = maxOutputTokens,
                                responseSchema = null,
                                thinkingLevel = null,
                                thinkingBudget = null,
                                timeoutMs = timeoutMs,
                                apiKey = apiKey
                            )
                        } else {
                            throw e2
                        }
                    }
                }
                // Any HTTP 400 with strict responseSchema -> retry in JSON MIME mode without schema
                e.httpCode == 400 && responseSchema != null -> {
                    executeRequest(
                        endpoint = primaryEndpoint,
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        temperature = temperature,
                        maxOutputTokens = maxOutputTokens,
                        responseSchema = null,
                        thinkingLevel = null,
                        thinkingBudget = null,
                        timeoutMs = timeoutMs,
                        apiKey = apiKey
                    )
                }
                e.httpCode in setOf(401, 403) -> {
                    // Fallback to alternate Google endpoint in case key type differs
                    executeRequest(
                        endpoint = "$alternateBase/${modelName.trim()}:generateContent",
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        temperature = temperature,
                        maxOutputTokens = maxOutputTokens,
                        responseSchema = responseSchema,
                        thinkingLevel = null,
                        thinkingBudget = null,
                        timeoutMs = timeoutMs,
                        apiKey = apiKey
                    )
                }
                else -> throw e
            }
        }
    }

    private fun executeRequest(
        endpoint: String,
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
        maxOutputTokens: Int,
        responseSchema: JSONObject?,
        thinkingLevel: String?,
        thinkingBudget: Int?,
        timeoutMs: Long,
        apiKey: String
    ): String {
        val payload = buildRequestBody(
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            temperature = temperature,
            maxOutputTokens = maxOutputTokens,
            responseSchema = responseSchema,
            thinkingLevel = thinkingLevel,
            thinkingBudget = thinkingBudget
        )

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = minOf(timeoutMs, 10_000L).toInt().coerceAtLeast(4_000)
            readTimeout = timeoutMs.toInt().coerceIn(10_000, 35_000)
            doOutput = true
            useCaches = false
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Connection", "close")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        return try {
            conn.outputStream.use { os ->
                os.write(payload.toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                throw GeminiHttpException(code, extractErrorMessage(code, responseText))
            }

            extractTextFromResponse(responseText)
        } finally {
            conn.disconnect()
        }
    }
}

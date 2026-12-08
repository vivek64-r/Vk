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
 * Direct Gemini REST API client powered by [BuildConfig.GEMINI_API_KEY] (configured via
 * AI Studio Secrets panel -> `.env`). Enables AI chat and Boss AI Assistant to work reliably
 * in standalone downloaded APKs even when Firebase `google-services.json` is not bundled.
 */
object GeminiDirectRestClient {

    private const val GEMINI_DEV_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val VERTEX_EXPRESS_BASE_URL = "https://aiplatform.googleapis.com/v1/publishers/google/models"

    @Volatile
    private var runtimeApiKey: String = ""

    fun updateRuntimeApiKey(key: String?) {
        runtimeApiKey = key?.trim().orEmpty()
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
                modelName = "gemini-2.5-flash",
                systemPrompt = "Reply with JSON {\"status\":\"OK\"}.",
                userPrompt = "ping",
                temperature = 0.0f,
                maxOutputTokens = 64,
                responseSchema = GeminiJsonSchema.obj(
                    properties = mapOf("status" to GeminiJsonSchema.string("OK"))
                ),
                thinkingLevel = null,
                timeoutMs = 12_000L,
                apiKey = key
            )
            if (response.isBlank()) throw IOException("Empty response from AI")
            if (isVertexExpressKey(key)) "Connected (Vertex Express)" else "Connected (Gemini API)"
        }
    }

    internal fun buildEndpointUrl(modelName: String, apiKey: String = ""): String {
        val base = if (isVertexExpressKey(apiKey)) VERTEX_EXPRESS_BASE_URL else GEMINI_DEV_BASE_URL
        return "$base/${modelName.trim()}:generateContent"
    }

    internal fun resolveCandidateModels(requestedModel: String, apiKey: String): List<String> {
        val req = requestedModel.trim()
        val ordered = if (isVertexExpressKey(apiKey)) {
            if (req == "gemini-2.5-flash") {
                listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash")
            } else {
                listOf("gemini-2.5-flash-lite", "gemini-2.5-flash", "gemini-2.0-flash", req)
            }
        } else {
            listOf(req, "gemini-2.5-flash-lite", "gemini-2.5-flash", "gemini-2.0-flash")
        }
        return ordered.filter { it.isNotBlank() }.distinct()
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
            401, 403 -> "Invalid or unauthorized Gemini API key. Check GEMINI_API_KEY in Secrets."
            404 -> "Selected Gemini model was not found for this API key."
            429 -> "Gemini API quota/rate limit reached. Please retry shortly."
            503, 504 -> "Gemini AI server is temporarily busy."
            else -> "HTTP error $httpCode from Gemini API."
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

        val candidates = resolveCandidateModels(modelName, key)
        var lastError: Exception? = null
        val perCandidateTimeout = timeoutMs.coerceIn(12_000L, 35_000L)
        val isVertex = isVertexExpressKey(key)

        for ((index, candidateModel) in candidates.withIndex()) {
            val isGemini25Flash = candidateModel == "gemini-2.5-flash"
            val isGemini25Lite = candidateModel.startsWith("gemini-2.5-flash-lite")
            val isGemini20 = candidateModel.startsWith("gemini-2.0")
            // gemini-2.5-flash-lite already has thinking disabled by default (0 overhead).
            // Vertex AI v1 does not need thinkingConfig; only disable thinking on non-Vertex gemini-2.5-flash.
            val effectiveThinkingBudget: Int? = when {
                !isVertex && isGemini25Flash && (thinkingLevel == null || thinkingLevel.equals("MINIMAL", ignoreCase = true)) -> 0
                else -> null
            }
            val effectiveThinkingLevel: String? = when {
                isVertex || isGemini25Flash || isGemini25Lite || isGemini20 -> null
                else -> thinkingLevel
            }
            try {
                return@withContext executeWithAdaptiveRetry(
                    modelName = candidateModel,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    temperature = temperature,
                    maxOutputTokens = maxOutputTokens,
                    responseSchema = responseSchema,
                    thinkingLevel = effectiveThinkingLevel,
                    thinkingBudget = effectiveThinkingBudget,
                    timeoutMs = perCandidateTimeout,
                    apiKey = key
                )
            } catch (e: GeminiHttpException) {
                lastError = e
                val retryableHttp = e.httpCode in setOf(400, 404, 429, 500, 502, 503, 504)
                if (retryableHttp && index < candidates.lastIndex) {
                    delay(200L)
                    continue
                }
                throw e
            } catch (e: SocketTimeoutException) {
                lastError = e
                if (index < candidates.lastIndex) {
                    delay(200L)
                    continue
                }
                throw e
            } catch (e: IOException) {
                lastError = e
                if (index < candidates.lastIndex) {
                    delay(200L)
                    continue
                }
                throw e
            }
        }
        throw (lastError ?: IOException("Gemini API request failed for all candidate models."))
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

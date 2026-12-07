package com.example.ai

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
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

    fun resolvedApiKey(rawKey: String = BuildConfig.GEMINI_API_KEY): String = rawKey.trim()

    fun isConfigured(rawKey: String = BuildConfig.GEMINI_API_KEY): Boolean {
        val key = resolvedApiKey(rawKey)
        if (key.length < 16) return false
        val upper = key.uppercase()
        if (upper.contains("PLACEHOLDER") || upper.contains("YOUR_") || upper.contains("DEFAULT_VALUE")) {
            return false
        }
        return true
    }

    fun isVertexExpressKey(rawKey: String = BuildConfig.GEMINI_API_KEY): Boolean =
        resolvedApiKey(rawKey).startsWith("AQ.")

    fun diagnosticStatus(rawKey: String = BuildConfig.GEMINI_API_KEY): String {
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

    internal fun buildEndpointUrl(modelName: String, apiKey: String = ""): String {
        val base = if (isVertexExpressKey(apiKey)) VERTEX_EXPRESS_BASE_URL else GEMINI_DEV_BASE_URL
        return "$base/${modelName.trim()}:generateContent"
    }

    internal fun resolveCandidateModels(requestedModel: String, apiKey: String): List<String> {
        val req = requestedModel.trim()
        val ordered = if (isVertexExpressKey(apiKey)) {
            listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", req)
        } else {
            listOf(req, "gemini-2.5-flash", "gemini-2.5-flash-lite")
        }
        return ordered.filter { it.isNotBlank() }.distinct()
    }

    internal fun buildRequestBody(
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
        maxOutputTokens: Int,
        responseSchema: JSONObject?,
        thinkingLevel: String?
    ): String {
        val generationConfig = JSONObject().apply {
            put("temperature", temperature.toDouble())
            put("maxOutputTokens", maxOutputTokens)
            put("responseMimeType", "application/json")
            if (responseSchema != null) {
                put("responseSchema", responseSchema)
            }
            if (!thinkingLevel.isNullOrBlank()) {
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
        apiKey: String = BuildConfig.GEMINI_API_KEY
    ): String = withContext(Dispatchers.IO) {
        val key = resolvedApiKey(apiKey)
        if (!isConfigured(key)) {
            throw IllegalStateException(
                "GEMINI_API_KEY configure nahi hai. AI Studio ke Secrets panel mein GEMINI_API_KEY daalkar naya APK download karein."
            )
        }

        val candidates = resolveCandidateModels(modelName, key)
        var lastError: Exception? = null

        for (candidateModel in candidates) {
            val effectiveThinking = if (candidateModel.startsWith("gemini-2.") || isVertexExpressKey(key)) {
                null
            } else {
                thinkingLevel
            }
            try {
                return@withContext executeWithAdaptiveRetry(
                    modelName = candidateModel,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    temperature = temperature,
                    maxOutputTokens = maxOutputTokens,
                    responseSchema = responseSchema,
                    thinkingLevel = effectiveThinking,
                    timeoutMs = timeoutMs,
                    apiKey = key
                )
            } catch (e: GeminiHttpException) {
                lastError = e
                // If model ID isn't available for this key/endpoint, try next candidate model
                if (e.httpCode == 404) continue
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
        timeoutMs: Long,
        apiKey: String
    ): String {
        val primaryBase = if (isVertexExpressKey(apiKey)) VERTEX_EXPRESS_BASE_URL else GEMINI_DEV_BASE_URL
        val alternateBase = if (isVertexExpressKey(apiKey)) GEMINI_DEV_BASE_URL else VERTEX_EXPRESS_BASE_URL

        return try {
            executeRequest(
                endpoint = "$primaryBase/${modelName.trim()}:generateContent",
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                temperature = temperature,
                maxOutputTokens = maxOutputTokens,
                responseSchema = responseSchema,
                thinkingLevel = thinkingLevel,
                timeoutMs = timeoutMs,
                apiKey = apiKey
            )
        } catch (e: GeminiHttpException) {
            val lower = e.message.lowercase()
            when {
                e.httpCode == 400 && !thinkingLevel.isNullOrBlank() && lower.contains("thinking") -> {
                    executeRequest(
                        endpoint = "$primaryBase/${modelName.trim()}:generateContent",
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        temperature = temperature,
                        maxOutputTokens = maxOutputTokens,
                        responseSchema = responseSchema,
                        thinkingLevel = null,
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
        timeoutMs: Long,
        apiKey: String
    ): String {
        val payload = buildRequestBody(
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            temperature = temperature,
            maxOutputTokens = maxOutputTokens,
            responseSchema = responseSchema,
            thinkingLevel = thinkingLevel
        )

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = minOf(timeoutMs, 10_000L).toInt().coerceAtLeast(3_000)
            readTimeout = timeoutMs.toInt().coerceAtLeast(5_000)
            doOutput = true
            useCaches = false
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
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

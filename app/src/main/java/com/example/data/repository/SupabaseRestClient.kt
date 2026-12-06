package com.example.data.repository

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class SupabaseException(
    val httpCode: Int,
    override val message: String
) : Exception(message)

object ServerClock {
    @Volatile
    private var offsetMs: Long = 0L

    fun syncFromServerEpoch(serverEpochMs: Long) {
        if (serverEpochMs > 1_600_000_000_000L) {
            offsetMs = serverEpochMs - System.currentTimeMillis()
        }
    }

    fun currentTimeMillis(): Long = System.currentTimeMillis() + offsetMs
}

/**
 * Lightweight HTTPS PostgREST + RPC client for Supabase Postgres.
 * Supports both legacy JWT anon keys (eyJ...) and new publishable keys (sb_publishable_...).
 * Attaches the active user's session token in `x-yteem-session` for server-enforced RLS.
 */
class SupabaseRestClient(
    val sessionStore: SessionStore
) {
    companion object {
        private const val TAG = "SupabaseRestClient"

        fun buildRestUrl(
            baseUrl: String,
            path: String,
            queryParams: List<Pair<String, String>> = emptyList()
        ): String {
            val root = baseUrl.trim().trimEnd('/')
            val cleanPath = path.trimStart('/')
            if (queryParams.isEmpty()) return "$root/rest/v1/$cleanPath"
            val qs = queryParams.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }
            return "$root/rest/v1/$cleanPath?$qs"
        }

        fun extractPostgrestError(httpCode: Int, rawBody: String?): String {
            val body = rawBody?.trim().orEmpty()
            if (body.isNotEmpty()) {
                val parsed = runCatching {
                    val json = JSONObject(body)
                    json.optString("code", "") to json.optString("message", "").trim()
                }.getOrNull() ?: run {
                    val code = Regex("\"code\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1).orEmpty()
                    val msg = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1)?.trim().orEmpty()
                    code to msg
                }
                val (code, message) = parsed
                if (code == "PGRST202" || code == "PGRST205" || code == "42P01" || code == "42883") {
                    return "Supabase database setup pending. Please run supabase_setup.sql in Supabase SQL Editor."
                }
                if (message.isNotEmpty()) {
                    return message
                }
            }
            return when (httpCode) {
                401, 403 -> "Access denied or session expired. Please login again."
                404 -> "Supabase database setup pending. Please run supabase_setup.sql in Supabase SQL Editor."
                else -> "Network request failed (HTTP $httpCode). Please try again."
            }
        }
    }

    private val _refreshSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 32)

    fun notifyDataChanged() {
        _refreshSignal.tryEmit(Unit)
    }

    fun requireUid(): String =
        sessionStore.currentSession()?.uid
            ?: throw SupabaseException(401, "Please login to continue.")

    fun <T> observePolling(
        intervalMs: Long = 4500L,
        fetcher: suspend () -> T
    ): Flow<T> = channelFlow {
        var hasEmitted = false
        suspend fun fetchAndEmit() {
            try {
                val value = fetcher()
                hasEmitted = true
                send(value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!hasEmitted) {
                    throw e
                } else {
                    Log.w(TAG, "Background poll error (retaining last state): ${e.message}")
                }
            }
        }

        fetchAndEmit()

        val signalJob = launch {
            _refreshSignal.collect {
                fetchAndEmit()
            }
        }
        val pollJob = launch {
            while (true) {
                delay(intervalMs)
                fetchAndEmit()
            }
        }
        signalJob.join()
        pollJob.join()
    }.distinctUntilChanged()

    suspend fun select(
        table: String,
        queryParams: List<Pair<String, String>> = emptyList()
    ): JSONArray {
        val raw = executeRequest(
            method = "GET",
            path = table,
            queryParams = queryParams
        )
        return if (raw.isBlank()) JSONArray() else JSONArray(raw)
    }

    suspend fun insert(
        table: String,
        body: JSONObject,
        upsert: Boolean = false,
        onConflict: String? = null
    ): JSONArray {
        val params = if (!onConflict.isNullOrBlank()) listOf("on_conflict" to onConflict) else emptyList()
        val prefer = if (upsert) "resolution=merge-duplicates,return=representation" else "return=representation"
        val raw = executeRequest(
            method = "POST",
            path = table,
            queryParams = params,
            jsonBody = body.toString(),
            extraHeaders = mapOf("Prefer" to prefer)
        )
        notifyDataChanged()
        return if (raw.isBlank()) JSONArray() else JSONArray(raw)
    }

    suspend fun insertBatch(
        table: String,
        rows: JSONArray
    ): JSONArray {
        if (rows.length() == 0) return JSONArray()
        val raw = executeRequest(
            method = "POST",
            path = table,
            jsonBody = rows.toString(),
            extraHeaders = mapOf("Prefer" to "return=representation")
        )
        notifyDataChanged()
        return if (raw.isBlank()) JSONArray() else JSONArray(raw)
    }

    suspend fun update(
        table: String,
        queryParams: List<Pair<String, String>>,
        body: JSONObject
    ): JSONArray {
        val raw = executeRequest(
            method = "PATCH",
            path = table,
            queryParams = queryParams,
            jsonBody = body.toString(),
            extraHeaders = mapOf("Prefer" to "return=representation")
        )
        notifyDataChanged()
        return if (raw.isBlank()) JSONArray() else JSONArray(raw)
    }

    suspend fun delete(
        table: String,
        queryParams: List<Pair<String, String>>
    ) {
        executeRequest(
            method = "DELETE",
            path = table,
            queryParams = queryParams
        )
        notifyDataChanged()
    }

    suspend fun rpc(
        functionName: String,
        params: JSONObject = JSONObject(),
        notifyChange: Boolean = true
    ): String {
        val raw = executeRequest(
            method = "POST",
            path = "rpc/$functionName",
            jsonBody = params.toString()
        )
        if (notifyChange) notifyDataChanged()
        return raw
    }

    private suspend fun executeRequest(
        method: String,
        path: String,
        queryParams: List<Pair<String, String>> = emptyList(),
        jsonBody: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): String = withContext(Dispatchers.IO) {
        val baseUrl = BuildConfig.SUPABASE_URL.trim()
        val anonKey = BuildConfig.SUPABASE_ANON_KEY.trim()
        if (!SupabaseStorageHelper.isConfigured(baseUrl, anonKey)) {
            throw SupabaseException(
                0,
                "Supabase is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets."
            )
        }
        val endpoint = buildRestUrl(baseUrl, path, queryParams)
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("apikey", anonKey)
                if (SupabaseStorageHelper.isJwtKey(anonKey)) {
                    setRequestProperty("Authorization", "Bearer $anonKey")
                }
                setRequestProperty("Accept", "application/json")
                val sessionToken = sessionStore.currentSession()?.token
                if (!sessionToken.isNullOrBlank()) {
                    setRequestProperty("x-yteem-session", sessionToken)
                }
                extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
                if (jsonBody != null) {
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    doOutput = true
                }
            }
            if (jsonBody != null) {
                val payloadBytes = jsonBody.toByteArray(Charsets.UTF_8)
                conn.setFixedLengthStreamingMode(payloadBytes.size)
                conn.outputStream.use { out ->
                    out.write(payloadBytes)
                    out.flush()
                }
            }

            val code = conn.responseCode
            val serverDate = conn.date
            if (serverDate > 0L) {
                ServerClock.syncFromServerEpoch(serverDate)
            }
            if (code in 200..299) {
                conn.inputStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } else {
                val errBody = runCatching {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                Log.w(TAG, "HTTP $code on $method $path: ${errBody?.take(300)}")
                throw SupabaseException(code, extractPostgrestError(code, errBody))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SupabaseException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Network error on $method $path: ${e.message}")
            throw SupabaseException(0, "Connection issue. Please check your internet and try again.")
        } finally {
            conn?.disconnect()
        }
    }
}

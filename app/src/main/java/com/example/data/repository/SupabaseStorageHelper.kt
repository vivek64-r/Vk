package com.example.data.repository

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Lightweight HTTPS REST uploader for Supabase Storage (HD photos & visual proofs).
 * Credentials are injected securely via AI Studio Secrets panel -> BuildConfig.
 */
object SupabaseStorageHelper {
    private const val TAG = "SupabaseStorage"
    const val DEFAULT_BUCKET = "yteem-media"

    fun isConfigured(
        url: String = BuildConfig.SUPABASE_URL,
        anonKey: String = BuildConfig.SUPABASE_ANON_KEY
    ): Boolean {
        val cleanUrl = url.trim()
        val cleanKey = anonKey.trim()
        val urlValid = cleanUrl.startsWith("https://", ignoreCase = true) &&
            !cleanUrl.contains("PLACEHOLDER", ignoreCase = true) &&
            !cleanUrl.contains("YOUR_", ignoreCase = true) &&
            cleanUrl.length >= 16
        val keyValid = cleanKey.length >= 20 &&
            !cleanKey.contains("PLACEHOLDER", ignoreCase = true) &&
            !cleanKey.contains("YOUR_", ignoreCase = true)
        return urlValid && keyValid
    }

    fun resolvedBucket(bucket: String = BuildConfig.SUPABASE_STORAGE_BUCKET): String {
        val cleaned = bucket.trim().filter { it.isLetterOrDigit() || it in "-_" }
        return cleaned.ifBlank { DEFAULT_BUCKET }
    }

    fun isJwtKey(key: String): Boolean {
        val trimmed = key.trim()
        return trimmed.startsWith("eyJ") && trimmed.count { it == '.' } == 2
    }

    fun buildUploadEndpoint(baseUrl: String, bucket: String, objectPath: String): String {
        val root = baseUrl.trim().trimEnd('/')
        val cleanPath = objectPath.trimStart('/')
        return "$root/storage/v1/object/$bucket/$cleanPath"
    }

    fun buildPublicObjectUrl(baseUrl: String, bucket: String, objectPath: String): String {
        val root = baseUrl.trim().trimEnd('/')
        val cleanPath = objectPath.trimStart('/')
        return "$root/storage/v1/object/public/$bucket/$cleanPath"
    }

    suspend fun uploadJpegBytes(
        bytes: ByteArray,
        folder: String,
        ownerUid: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = BuildConfig.SUPABASE_URL.trim()
        val anonKey = BuildConfig.SUPABASE_ANON_KEY.trim()
        if (!isConfigured(baseUrl, anonKey)) {
            return@withContext Result.failure(IllegalStateException("Supabase Storage is not configured"))
        }
        val bucket = resolvedBucket(BuildConfig.SUPABASE_STORAGE_BUCKET)
        val cleanFolder = folder.trim().lowercase().filter { it.isLetterOrDigit() || it in "-_" }.ifBlank { "media" }
        val cleanOwner = ownerUid.orEmpty().filter { it.isLetterOrDigit() || it in "-_" }.take(40).ifBlank { "member" }
        val fileName = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
        val objectPath = "$cleanFolder/$cleanOwner/$fileName"
        val endpoint = buildUploadEndpoint(baseUrl, bucket, objectPath)

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setFixedLengthStreamingMode(bytes.size)
                setRequestProperty("apikey", anonKey)
                if (isJwtKey(anonKey)) {
                    setRequestProperty("Authorization", "Bearer $anonKey")
                }
                setRequestProperty("Content-Type", "image/jpeg")
                setRequestProperty("x-upsert", "true")
            }
            conn.outputStream.use { out ->
                out.write(bytes)
                out.flush()
            }
            val code = conn.responseCode
            if (code in 200..299) {
                Result.success(buildPublicObjectUrl(baseUrl, bucket, objectPath))
            } else {
                val errBody = runCatching {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(300)
                }.getOrNull()
                Log.w(TAG, "Supabase upload HTTP $code for $objectPath: $errBody")
                Result.failure(IllegalStateException("Supabase upload failed (HTTP $code)"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Supabase upload error for $objectPath: ${e.message}")
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }
}

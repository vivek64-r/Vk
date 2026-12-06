package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.AppTimestamp
import com.example.data.repository.SupabaseRestClient
import com.example.data.repository.SupabaseStorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class BroadcastMessage(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val priority: String = "VIP",
    val createdByUid: String = "",
    val createdAt: AppTimestamp? = null
)

object BroadcastNotificationManager {
    private const val TAG = "BroadcastNotifMgr"
    private const val CHANNEL_ID = "yteem_vip_broadcasts"
    private const val CHANNEL_NAME = "VIP Broadcasts & Rewards"
    private const val PREFS_NAME = "yteem_seen_push_notifs"
    private const val KEY_SEEN_IDS = "seen_ids"
    private const val KEY_INITIALIZED = "initialized"
    private const val JOB_ID = 7401

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Instant announcements, new creator tasks, and payout alerts."
                    enableVibration(true)
                    enableLights(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun schedulePeriodicBackgroundSync(context: Context) {
        runCatching {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            val existing = scheduler.getPendingJob(JOB_ID)
            if (existing != null) return
            val component = ComponentName(context, BroadcastSyncJobService::class.java)
            val info = JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(TimeUnit.MINUTES.toMillis(15))
                .setPersisted(true)
                .build()
            scheduler.schedule(info)
        }.onFailure {
            Log.w(TAG, "Unable to schedule broadcast sync job: ${it.message}")
        }
    }

    fun deliverPersonalNotificationsIfNew(context: Context, notifications: List<AppNotification>) {
        if (notifications.isEmpty()) return
        ensureNotificationChannel(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val seen = prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val nowMs = System.currentTimeMillis()
        var changed = false

        notifications.take(8).forEach { notif ->
            val key = "n_${notif.id}"
            if (notif.id.isNotBlank() && !seen.contains(key)) {
                val ageMs = nowMs - (notif.createdAt?.toDate()?.time ?: nowMs)
                if (!notif.read && ageMs <= TimeUnit.HOURS.toMillis(12)) {
                    showSystemNotification(
                        context = context,
                        stableKey = key,
                        title = notif.title,
                        body = notif.body,
                        highPriority = true
                    )
                }
                seen.add(key)
                changed = true
            }
        }
        if (changed) {
            trimAndSaveSeen(prefs, seen)
        }
    }

    suspend fun fetchAndDeliverPublicBroadcasts(context: Context): List<BroadcastMessage> = withContext(Dispatchers.IO) {
        if (!SupabaseStorageHelper.isConfigured()) return@withContext emptyList()
        ensureNotificationChannel(context)

        val baseUrl = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
        val apiKey = BuildConfig.SUPABASE_ANON_KEY.trim()
        val endpoint = SupabaseRestClient.buildRestUrl(
            baseUrl = baseUrl,
            path = "yteem_broadcasts",
            queryParams = listOf("order" to "created_at.desc", "limit" to "10")
        )

        val list = runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("apikey", apiKey)
                setRequestProperty("Accept", "application/json")
                if (SupabaseStorageHelper.isJwtKey(apiKey)) {
                    setRequestProperty("Authorization", "Bearer $apiKey")
                }
            }
            val code = conn.responseCode
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299 || raw.isBlank()) return@runCatching emptyList<BroadcastMessage>()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        BroadcastMessage(
                            id = obj.optString("id", ""),
                            title = obj.optString("title", ""),
                            body = obj.optString("body", ""),
                            priority = obj.optString("priority", "VIP"),
                            createdByUid = obj.optString("created_by_uid", ""),
                            createdAt = AppTimestamp.parseIso(obj.optString("created_at", ""))
                        )
                    )
                }
            }
        }.getOrElse {
            Log.w(TAG, "Broadcast fetch skipped: ${it.message}")
            emptyList()
        }

        if (list.isNotEmpty()) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val seen = prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
            val nowMs = System.currentTimeMillis()
            var changed = false

            list.reversed().forEach { msg ->
                val key = "b_${msg.id}"
                if (msg.id.isNotBlank() && !seen.contains(key)) {
                    val ageMs = nowMs - (msg.createdAt?.toDate()?.time ?: nowMs)
                    val shouldFire = if (!initialized) ageMs <= TimeUnit.HOURS.toMillis(24) else true
                    if (shouldFire) {
                        showSystemNotification(
                            context = context,
                            stableKey = key,
                            title = msg.title.ifBlank { "yteem VIP Update" },
                            body = msg.body,
                            highPriority = msg.priority.equals("URGENT", true) || msg.priority.equals("VIP", true)
                        )
                    }
                    seen.add(key)
                    changed = true
                }
            }

            if (changed || !initialized) {
                prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
                trimAndSaveSeen(prefs, seen)
            }
        }
        list
    }

    private fun trimAndSaveSeen(prefs: android.content.SharedPreferences, seen: MutableSet<String>) {
        val trimmed = if (seen.size > 150) seen.toList().takeLast(120).toSet() else seen
        prefs.edit().putStringSet(KEY_SEEN_IDS, trimmed).apply()
    }

    private fun showSystemNotification(
        context: Context,
        stableKey: String,
        title: String,
        body: String,
        highPriority: Boolean
    ) {
        if (!canPostNotifications(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(context, abs(stableKey.hashCode()), intent, pendingFlags)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (highPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(abs(stableKey.hashCode()), notification)
        }.onFailure {
            Log.w(TAG, "Unable to show system notification: ${it.message}")
        }
    }
}

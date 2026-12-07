package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private val firebaseInitLock = Any()

@Volatile
private var appCheckInstalled: Boolean = false

/**
 * Resolves a string resource safely across packageName, BuildConfig.APPLICATION_ID, and the
 * module namespace ("com.example"), plus R.string reflection fallback so Firebase configuration
 * strings remain accessible even when applicationId differs from namespace.
 */
internal fun resolveAppStringResource(context: Context, resName: String): String? {
    val resources = context.resources
    val candidatePackages = listOf(
        context.packageName,
        BuildConfig.APPLICATION_ID,
        "com.example"
    ).distinct()

    for (pkg in candidatePackages) {
        val id = resources.getIdentifier(resName, "string", pkg)
        if (id != 0) {
            val value = runCatching { context.getString(id) }.getOrNull()?.trim()
            if (!value.isNullOrEmpty()) return value
        }
    }

    val reflectedId = runCatching {
        R.string::class.java.getField(resName).getInt(null)
    }.getOrDefault(0)
    if (reflectedId != 0) {
        val value = runCatching { context.getString(reflectedId) }.getOrNull()?.trim()
        if (!value.isNullOrEmpty()) return value
    }

    return null
}

/**
 * Guarantees the default [FirebaseApp] is initialized in this process.
 * Falls back to explicit [FirebaseOptions] assembled from generated Google Services string
 * resources if [FirebaseApp.initializeApp] cannot auto-discover them.
 */
fun ensureFirebaseInitialized(context: Context): FirebaseApp? {
    val appCtx = context.applicationContext ?: context
    synchronized(firebaseInitLock) {
        FirebaseApp.getApps(appCtx).firstOrNull()?.let { return it }

        val autoInitialized = runCatching { FirebaseApp.initializeApp(appCtx) }.getOrNull()
        if (autoInitialized != null) {
            Log.d(TAG, "Default FirebaseApp initialized via FirebaseOptions.fromResource.")
            return autoInitialized
        }

        val googleAppId = resolveAppStringResource(appCtx, "google_app_id")
        val apiKey = resolveAppStringResource(appCtx, "google_api_key")
        val projectId = resolveAppStringResource(appCtx, "project_id")
        val senderId = resolveAppStringResource(appCtx, "gcm_defaultSenderId")
        val storageBucket = resolveAppStringResource(appCtx, "google_storage_bucket")

        if (!googleAppId.isNullOrBlank() && !apiKey.isNullOrBlank()) {
            val optionsBuilder = FirebaseOptions.Builder()
                .setApplicationId(googleAppId)
                .setApiKey(apiKey)
            if (!projectId.isNullOrBlank()) optionsBuilder.setProjectId(projectId)
            if (!senderId.isNullOrBlank()) optionsBuilder.setGcmSenderId(senderId)
            if (!storageBucket.isNullOrBlank()) optionsBuilder.setStorageBucket(storageBucket)

            return runCatching {
                FirebaseApp.initializeApp(appCtx, optionsBuilder.build()).also {
                    Log.d(TAG, "Default FirebaseApp initialized via explicit resource FirebaseOptions.")
                }
            }.onFailure { err ->
                Log.e(TAG, "Explicit FirebaseApp.initializeApp(context, options) failed", err)
            }.getOrNull()
        }

        Log.e(
            TAG,
            "Firebase configuration resources (google_app_id / google_api_key) were not found in this APK."
        )
        return null
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val appCtx = context.applicationContext ?: context
        val firebaseApp = ensureFirebaseInitialized(appCtx)
        if (firebaseApp == null) {
            Log.e(TAG, "Skipping App Check setup because default FirebaseApp could not be initialized.")
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = appCtx.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() is required before installing DebugAppCheckProviderFactory.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            if (!appCheckInstalled) {
                FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheckInstalled = true
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }
        } else {
            if (!appCheckInstalled) {
                val siteKey = resolveAppStringResource(appCtx, RECAPTCHA_SITE_KEY_RES)
                    ?: runCatching { appCtx.getString(R.string.recaptcha_site_key).trim() }.getOrNull()
                if (!siteKey.isNullOrBlank()) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheckInstalled = true
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is missing or blank.")
                }
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Ensures both default [FirebaseApp] and App Check are configured before any Firebase AI request.
 */
fun ensureFirebaseAndAppCheckReady(context: Context): FirebaseApp? {
    val appCtx = context.applicationContext ?: context
    val firebaseApp = ensureFirebaseInitialized(appCtx)
    if (firebaseApp != null && !appCheckInstalled) {
        configureAppCheck(appCtx, null)
    }
    return firebaseApp
}

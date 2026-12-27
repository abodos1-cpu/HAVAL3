package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.data.security.LogSanitizer
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val HARNESS_MODE_PREFS = "haval_appcheck_harness_mode"
private const val KEY_HARNESS_DEBUG_TOKEN_INJECTED = "harness_debug_token_injected"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val PENDING_RECAPTCHA_PLACEHOLDER = "recaptcha-site-key-pending-publish"

internal enum class AppCheckProviderMode(val label: String) {
    DEBUG_HARNESS("DebugToken"),
    RECAPTCHA("reCAPTCHA"),
    DEBUG_FALLBACK("DebugFallback"),
    UNAVAILABLE("None")
}

@Volatile
private var appCheckInstalled: Boolean = false

@Volatile
private var activeAppCheckMode: AppCheckProviderMode = AppCheckProviderMode.UNAVAILABLE

internal fun currentAppCheckModeLabel(): String = activeAppCheckMode.label

internal fun resolveAppCheckProviderMode(
    isDebugBuild: Boolean,
    intentDebugToken: String?,
    hasPersistedHarnessDebugToken: Boolean,
    recaptchaSiteKey: String?
): AppCheckProviderMode {
    val validRecaptchaKey = recaptchaSiteKey
        ?.trim()
        ?.takeIf { it.isNotEmpty() && !it.equals(PENDING_RECAPTCHA_PLACEHOLDER, ignoreCase = true) }

    return if (isDebugBuild) {
        when {
            !intentDebugToken.isNullOrBlank() -> AppCheckProviderMode.DEBUG_HARNESS
            hasPersistedHarnessDebugToken -> AppCheckProviderMode.DEBUG_HARNESS
            validRecaptchaKey != null -> AppCheckProviderMode.RECAPTCHA
            else -> AppCheckProviderMode.DEBUG_FALLBACK
        }
    } else {
        if (validRecaptchaKey != null) AppCheckProviderMode.RECAPTCHA else AppCheckProviderMode.UNAVAILABLE
    }
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) return null
    val siteKey = context.getString(resId).trim()
    return siteKey.takeIf { it.isNotEmpty() && !it.equals(PENDING_RECAPTCHA_PLACEHOLDER, ignoreCase = true) }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val app = FirebaseApp.getApps(context).firstOrNull()
            ?: FirebaseApp.initializeApp(context)
        if (app == null) {
            Log.e(
                TAG,
                "FirebaseApp initialization returned null; google-services.json resources (google_app_id) are missing from this APK."
            )
            return
        }

        val debugToken = if (BuildConfig.DEBUG) intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim() else null
        val harnessPrefs = context.getSharedPreferences(HARNESS_MODE_PREFS, Context.MODE_PRIVATE)
        val hasPersistedHarness = if (BuildConfig.DEBUG) {
            harnessPrefs.getBoolean(KEY_HARNESS_DEBUG_TOKEN_INJECTED, false)
        } else {
            false
        }
        val recaptchaSiteKey = resolveRecaptchaSiteKey(context)
        val mode = resolveAppCheckProviderMode(
            isDebugBuild = BuildConfig.DEBUG,
            intentDebugToken = debugToken,
            hasPersistedHarnessDebugToken = hasPersistedHarness,
            recaptchaSiteKey = recaptchaSiteKey
        )

        when (mode) {
            AppCheckProviderMode.DEBUG_HARNESS -> {
                if (!debugToken.isNullOrEmpty()) {
                    val persistenceKey = app.persistenceKey
                    val prefs = context.getSharedPreferences(
                        "$DEBUG_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE
                    )
                    // Synchronous commit ensures debug token is stored before DebugAppCheckProviderFactory reads it.
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit()
                    harnessPrefs.edit()
                        .putBoolean(KEY_HARNESS_DEBUG_TOKEN_INJECTED, true)
                        .commit()
                    Log.d(TAG, "App Check debug secret configured successfully.")
                } else {
                    Log.d(TAG, "Reusing persisted harness App Check debug token.")
                }

                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheckInstalled = true
                activeAppCheckMode = mode
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }

            AppCheckProviderMode.RECAPTCHA -> {
                val siteKey = recaptchaSiteKey
                if (!siteKey.isNullOrBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheckInstalled = true
                    activeAppCheckMode = mode
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed (debug=${BuildConfig.DEBUG}).")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            }

            AppCheckProviderMode.DEBUG_FALLBACK -> {
                Log.w(TAG, "No debug token or reCAPTCHA site key available; installing DebugAppCheckProviderFactory fallback.")
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheckInstalled = true
                activeAppCheckMode = mode
            }

            AppCheckProviderMode.UNAVAILABLE -> {
                activeAppCheckMode = mode
                Log.e(TAG, "recaptcha_site_key string resource not found or blank in release package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check (${LogSanitizer.safeThrowableSummary(e)})")
    }
}

/**
 * Ensures the default FirebaseApp is initialized before executing any Firebase AI Logic request.
 * Recovers gracefully on car head units where FirebaseInitProvider may have run before storage unlock,
 * and returns false cleanly if google-services.json was omitted during an external CI build.
 */
fun ensureFirebaseAppInitialized(context: Context): Boolean {
    return try {
        val appContext = context.applicationContext ?: context
        if (FirebaseApp.getApps(appContext).isNotEmpty()) {
            if (!appCheckInstalled) {
                configureAppCheck(appContext, null)
            }
            true
        } else {
            val initialized = FirebaseApp.initializeApp(appContext)
            if (initialized != null) {
                configureAppCheck(appContext, null)
                true
            } else {
                Log.e(TAG, "Default FirebaseApp could not be initialized (missing google-services.json resources).")
                false
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "ensureFirebaseAppInitialized failed (${LogSanitizer.safeThrowableSummary(e)})")
        false
    }
}

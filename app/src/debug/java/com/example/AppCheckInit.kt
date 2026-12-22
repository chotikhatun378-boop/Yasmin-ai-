package com.example

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

@Volatile
private var appCheckConfigured = false

/**
 * DEBUG-ONLY Firebase App Check initializer.
 * Compiled exclusively into debug builds (via src/debug + debugImplementation).
 *
 * 1. Ensures FirebaseApp is initialized before installing any App Check provider.
 * 2. If a launch Intent supplies FIREBASE_APPCHECK_DEBUG_TOKEN, persists it
 *    synchronously via .commit() before DebugAppCheckProviderFactory initializes.
 * 3. On a personal phone where no Intent extra is provided, DebugAppCheckProvider
 *    generates a local UUID debug secret and logs it to Logcat. Register that UUID
 *    in Firebase Console -> App Check -> Apps -> com.aistudio.yesminai.k8m3qx ->
 *    Manage debug tokens.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    if (appCheckConfigured) return
    try {
        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context) ?: run {
                Log.e(TAG, "FirebaseApp.initializeApp returned null. Verify google-services.json matches ${context.packageName}.")
                return
            }
        } else {
            FirebaseApp.getInstance()
        }

        val debugTokenFromIntent = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
        if (!debugTokenFromIntent.isNullOrBlank()) {
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX${app.persistenceKey}",
                Context.MODE_PRIVATE
            )
            // Synchronous commit() is required so DebugAppCheckProviderFactory reads the secret immediately.
            prefs.edit()
                .putString(DEBUG_SECRET_KEY, debugTokenFromIntent.trim())
                .commit()
            Log.d(TAG, "App Check debug secret loaded from launch Intent.")
        } else {
            Log.i(
                TAG,
                "Debug build active without Intent debug token. Copy the debug secret logged by " +
                    "'DebugAppCheckProvider' in Logcat and register it in Firebase Console -> " +
                    "App Check -> Apps -> ${context.packageName} -> Manage debug tokens."
            )
        }

        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
        appCheckConfigured = true
        Log.d(TAG, "DebugAppCheckProviderFactory installed for ${context.packageName}.")
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check (debug)", e)
    }
}

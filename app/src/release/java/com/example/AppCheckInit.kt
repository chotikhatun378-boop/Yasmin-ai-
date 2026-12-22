package com.example

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

private const val TAG = "AppCheckInit"

@Volatile
private var appCheckConfigured = false

/**
 * RELEASE/PRODUCTION Firebase App Check initializer.
 * Compiled exclusively into release builds (via src/release + releaseImplementation).
 * Uses Google Play Integrity API — zero debug providers or debug secrets ship in production.
 */
fun configureAppCheck(context: Context, @Suppress("UNUSED_PARAMETER") intent: Intent?) {
    if (appCheckConfigured) return
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            val app = FirebaseApp.initializeApp(context)
            if (app == null) {
                Log.e(TAG, "FirebaseApp.initializeApp returned null in release build.")
                return
            }
        }

        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        appCheckConfigured = true
        Log.d(TAG, "PlayIntegrityAppCheckProviderFactory installed for production build.")
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check (Play Integrity)", e)
    }
}

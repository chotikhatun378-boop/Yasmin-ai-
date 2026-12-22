package com.example.assistant

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log

private const val TAG = "AppLauncher"

data class QuickApp(
    val id: String,
    val label: String,
    val packageCandidates: List<String>,
    val fallbackIntent: (() -> Intent)? = null
)

/**
 * Opens Android applications safely via explicit package intents and <queries> visibility
 * without requiring QUERY_ALL_PACKAGES.
 */
class AppLauncher(private val context: Context) {

    val quickApps: List<QuickApp> = listOf(
        QuickApp(
            id = "chrome",
            label = "Chrome",
            packageCandidates = listOf("com.android.chrome"),
            fallbackIntent = { Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")) }
        ),
        QuickApp(
            id = "youtube",
            label = "YouTube",
            packageCandidates = listOf("com.google.android.youtube"),
            fallbackIntent = { Intent(Intent.ACTION_VIEW, Uri.parse("https://m.youtube.com")) }
        ),
        QuickApp(
            id = "camera",
            label = "Camera",
            packageCandidates = emptyList(),
            fallbackIntent = { Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA) }
        ),
        QuickApp(
            id = "maps",
            label = "Maps",
            packageCandidates = listOf("com.google.android.apps.maps"),
            fallbackIntent = { Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")) }
        ),
        QuickApp(
            id = "whatsapp",
            label = "WhatsApp",
            packageCandidates = listOf("com.whatsapp")
        ),
        QuickApp(
            id = "gmail",
            label = "Gmail",
            packageCandidates = listOf("com.google.android.gm"),
            fallbackIntent = { Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_EMAIL) }
        ),
        QuickApp(
            id = "phone",
            label = "Phone",
            packageCandidates = emptyList(),
            fallbackIntent = { Intent(Intent.ACTION_DIAL) }
        ),
        QuickApp(
            id = "settings",
            label = "Settings",
            packageCandidates = emptyList(),
            fallbackIntent = { Intent(Settings.ACTION_SETTINGS) }
        ),
        QuickApp(
            id = "messages",
            label = "Messages",
            packageCandidates = listOf("com.google.android.apps.messaging"),
            fallbackIntent = { Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING) }
        ),
        QuickApp(
            id = "calendar",
            label = "Calendar",
            packageCandidates = listOf("com.google.android.calendar"),
            fallbackIntent = { Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR) }
        ),
        QuickApp(
            id = "clock",
            label = "Clock",
            packageCandidates = listOf("com.google.android.deskclock"),
            fallbackIntent = { Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS) }
        ),
        QuickApp(
            id = "playstore",
            label = "Play Store",
            packageCandidates = listOf("com.android.vending")
        )
    )

    fun launchQuickApp(app: QuickApp): Pair<Boolean, String> {
        val pm = context.packageManager
        for (pkg in app.packageCandidates) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                return startSafely(intent, "Opening ${app.label}...")
            }
        }
        val fallback = app.fallbackIntent?.invoke()
        if (fallback != null) {
            return startSafely(fallback, "Opening ${app.label}...")
        }
        return false to "${app.label} is not installed on this device."
    }

    fun launchByName(rawQuery: String): Pair<Boolean, String> {
        val q = rawQuery.lowercase().trim()
        val matched = quickApps.firstOrNull {
            q.contains(it.id) || q.contains(it.label.lowercase())
        }
        if (matched != null) {
            return launchQuickApp(matched)
        }

        // Fallback search among installed launcher apps visible under <queries>
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val candidates = try {
            pm.queryIntentActivities(mainIntent, 0)
        } catch (e: Exception) {
            Log.w(TAG, "queryIntentActivities failed", e)
            emptyList()
        }
        val resolved = candidates.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label.contains(q) || q.contains(label)
        }
        return if (resolved != null) {
            val launch = pm.getLaunchIntentForPackage(resolved.activityInfo.packageName)
            if (launch != null) {
                startSafely(launch, "Opening ${resolved.loadLabel(pm)}...")
            } else {
                false to "Could not open ${resolved.loadLabel(pm)}."
            }
        } else {
            false to "I couldn't find an app named \"$rawQuery\"."
        }
    }

    private fun startSafely(intent: Intent, successMessage: String): Pair<Boolean, String> {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true to successMessage
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch intent: $intent", e)
            false to "Unable to open that app on this device."
        }
    }
}

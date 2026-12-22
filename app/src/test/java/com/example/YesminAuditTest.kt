package com.example

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.ActionController
import com.example.assistant.AppLauncher
import com.example.assistant.Calculator
import com.example.assistant.CommandIntent
import com.example.assistant.CommandRouter
import com.example.assistant.ScreenAnalysisMode
import com.example.assistant.ScreenCaptureService
import com.example.assistant.VoiceForegroundService
import com.example.assistant.YesminAccessibilityService
import com.example.data.prefs.AssistantLanguage
import com.example.data.repository.ChatHistoryTurn
import com.example.data.repository.GeminiRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YesminAuditTest {

    // 1. Firebase & App Check configuration audit
    @Test
    fun `firebase app name and recaptcha site key resources exist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("YESMIN AI", context.getString(R.string.app_name))
        assertEquals("com.aistudio.yesminai.k8m3qx", context.packageName)
        val resId = context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)
        assertTrue("recaptcha_site_key resource must exist", resId != 0)
        assertTrue("recaptcha_site_key must be non-blank", context.getString(resId).isNotBlank())
    }

    // 2. AndroidManifest permissions audit
    @Test
    fun `manifest declares required permissions and omits restricted storage or overlay permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = pkgInfo.requestedPermissions.orEmpty().toSet()

        assertTrue(permissions.contains(Manifest.permission.INTERNET))
        assertTrue(permissions.contains(Manifest.permission.ACCESS_NETWORK_STATE))
        assertTrue(permissions.contains(Manifest.permission.RECORD_AUDIO))
        assertTrue(permissions.contains(Manifest.permission.FOREGROUND_SERVICE))
        assertTrue(permissions.contains(Manifest.permission.FOREGROUND_SERVICE_MICROPHONE))
        assertTrue(permissions.contains(Manifest.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION))
        assertTrue(permissions.contains(Manifest.permission.POST_NOTIFICATIONS))

        // Play policy checks: restricted broad permissions must NOT be present
        assertFalse(permissions.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(permissions.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(permissions.contains("android.permission.SYSTEM_ALERT_WINDOW"))
        assertFalse(permissions.contains("android.permission.QUERY_ALL_PACKAGES"))
    }

    // 3. Foreground services & AccessibilityService declarations
    @Test
    fun `manifest declares voice and screen foreground services with correct types`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        val voiceService = pm.getServiceInfo(
            ComponentName(context, VoiceForegroundService::class.java),
            PackageManager.GET_META_DATA
        )
        assertFalse(voiceService.exported)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            assertTrue(
                voiceService.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE != 0
            )
        }

        val screenService = pm.getServiceInfo(
            ComponentName(context, ScreenCaptureService::class.java),
            PackageManager.GET_META_DATA
        )
        assertFalse(screenService.exported)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            assertTrue(
                screenService.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION != 0
            )
        }
    }

    @Test
    fun `accessibility service is declared with bind permission and config metadata`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getServiceInfo(
            ComponentName(context, YesminAccessibilityService::class.java),
            PackageManager.GET_META_DATA
        )
        assertEquals(Manifest.permission.BIND_ACCESSIBILITY_SERVICE, info.permission)
        assertNotNull(info.metaData)
        assertTrue(info.metaData.containsKey("android.accessibilityservice"))
    }

    // 4. CommandRouter Hindi, Hinglish, and English audit
    @Test
    fun `command router handles all required hinglish hindi and english commands`() {
        assertEquals(
            CommandIntent.StartListening,
            CommandRouter.parse("Hey Yesmin, meri baat suno.")
        )
        assertTrue(
            CommandRouter.parse("Yesmin, screen par kya likha hai?") is CommandIntent.AnalyzeScreen
        )
        val errIntent = CommandRouter.parse("Yesmin, mujhe ye error samjhao.") as CommandIntent.AnalyzeScreen
        assertEquals(ScreenAnalysisMode.DETECT_ERROR, errIntent.mode)

        val openChrome = CommandRouter.parse("Yesmin, Chrome kholo.") as CommandIntent.OpenApp
        assertEquals("chrome", openChrome.appQuery)

        assertTrue(
            CommandRouter.parse("Yesmin, is text ko type karne mein meri help karo.") is CommandIntent.AskGemini
        )
        assertTrue(
            CommandRouter.parse("Yesmin, mujhe Hindi mein samjhao.") is CommandIntent.AskGemini
        )
        assertEquals(
            CommandIntent.StopListening,
            CommandRouter.parse("Yesmin, ab listening band karo.")
        )

        // Hindi Devanagari stop & screen read
        assertEquals(CommandIntent.StopListening, CommandRouter.parse("हे यसमीन, लिसनिंग बंद करो"))
        assertTrue(CommandRouter.parse("यसमीन, स्क्रीन पर क्या लिखा है") is CommandIntent.AnalyzeScreen)
    }

    @Test
    fun `command router regression fixes for type keyword note prefix and multi-clause open`() {
        // Normal English question containing "type" must go to Gemini, NOT text entry
        assertTrue(
            CommandRouter.parse("What is the difference between value type and reference type?") is CommandIntent.AskGemini
        )
        // Explicit type command stages confirmation
        val typeCmd = CommandRouter.parse("Hey Yesmin, type Hello Boss") as CommandIntent.RequestTypeText
        assertEquals("Hello Boss", typeCmd.text)

        // Note command with wake prefix preserves original casing
        val noteCmd = CommandRouter.parse("Hey Yesmin, note: Buy Milk and Eggs") as CommandIntent.CreateNote
        assertEquals("Buy Milk and Eggs", noteCmd.content)

        // Multi-clause "open" sentence routes to Gemini instead of swallowing query
        assertTrue(
            CommandRouter.parse("Open Chrome and search best laptops") is CommandIntent.AskGemini
        )
    }

    // 5. Mandatory confirmation gate before Accessibility text entry
    @Test
    fun `action controller stages confirmation before typing and clears on cancel`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = ActionController(AppLauncher(context))

        controller.requestTextEntryConfirmation("Hello World")
        assertEquals("Hello World", controller.pendingTextConfirmation.value?.intendedText)

        controller.cancelTextEntry()
        assertNull(controller.pendingTextConfirmation.value)
    }

    // 6. GeminiRepository multi-turn history sanitization
    @Test
    fun `gemini repository sanitizes history to strictly alternate user and model turns`() {
        val repo = GeminiRepository()
        val messy = listOf(
            ChatHistoryTurn("model", "orphan model turn"),
            ChatHistoryTurn("user", "first question"),
            ChatHistoryTurn("user", "retry question"),
            ChatHistoryTurn("model", "answer 1"),
            ChatHistoryTurn("user", "unanswered trailing question")
        )
        val sanitized = repo.sanitizeHistory(messy)
        assertEquals(2, sanitized.size)
        assertEquals("user", sanitized[0].role)
        assertEquals("retry question", sanitized[0].text)
        assertEquals("model", sanitized[1].role)
        assertEquals("answer 1", sanitized[1].text)
    }

    // 7. Calculator safety & accuracy
    @Test
    fun `calculator evaluates expressions safely and rejects division by zero`() {
        assertEquals(225.0, Calculator.evaluate("1250 * 18 / 100").getOrThrow(), 0.0001)
        assertEquals(14.0, Calculator.evaluate("2 + 3 * 4").getOrThrow(), 0.0001)
        assertTrue(Calculator.evaluate("10 / 0").isFailure)
    }

    // 8. Language enum speech locales
    @Test
    fun `assistant languages map to correct speech recognition locales`() {
        assertEquals("hi-IN", AssistantLanguage.HINDI.speechLocale)
        assertEquals("en-IN", AssistantLanguage.HINGLISH.speechLocale)
        assertEquals("en-US", AssistantLanguage.ENGLISH.speechLocale)
    }

    // 9. Speech error 11 (ERROR_SERVER_DISCONNECTED) handling
    @Test
    fun `voice manager formats speech error 11 clearly and includes calling package in intent`() {
        val msg11 = com.example.assistant.VoiceManager.formatSpeechError(
            com.example.assistant.VoiceManager.ERROR_SERVER_DISCONNECTED
        )
        assertTrue(msg11.contains("disconnected", ignoreCase = true))
        assertTrue(msg11.contains("11"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = com.example.assistant.VoiceManager(context, {}, {})
        val intent = vm.buildSpeechIntent(AssistantLanguage.HINDI)
        assertEquals(
            context.packageName,
            intent.getStringExtra(android.speech.RecognizerIntent.EXTRA_CALLING_PACKAGE)
        )
        assertEquals("hi-IN", intent.getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE))
        vm.release()
    }
}

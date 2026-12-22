package com.example.assistant

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PendingTextConfirmation(
    val intendedText: String,
    val reason: String = "YESMIN AI will type this text into the currently focused field after your confirmation."
)

/**
 * AccessibilityController & safe ActionController bridge.
 * Enforces explicit user confirmation before entering text into any field.
 */
class ActionController(private val appLauncher: AppLauncher) {

    val isAccessibilityConnected: StateFlow<Boolean> = YesminAccessibilityService.isConnected
    val activePackage: StateFlow<String> = YesminAccessibilityService.activePackageName
    val visibleElements: StateFlow<List<AccessibleElement>> = YesminAccessibilityService.visibleElements

    private val _pendingTextConfirmation = MutableStateFlow<PendingTextConfirmation?>(null)
    val pendingTextConfirmation: StateFlow<PendingTextConfirmation?> = _pendingTextConfirmation.asStateFlow()

    private val _lastActionReport = MutableStateFlow("")
    val lastActionReport: StateFlow<String> = _lastActionReport.asStateFlow()

    fun inspectScreen(): String {
        val svc = YesminAccessibilityService.instance
            ?: return report("Accessibility Service is not enabled yet. Enable it in Settings → Permissions.")
        if (svc.isCurrentWindowBlocked()) {
            return report("Screen inspection paused on a protected security, payment, or permission screen.")
        }
        val elements = svc.refreshVisibleElements()
        return if (elements.isEmpty()) {
            report("No readable non-sensitive UI elements detected right now.")
        } else {
            report("Inspected ${elements.size} visible elements on screen.")
        }
    }

    fun clickByText(label: String): String {
        val svc = YesminAccessibilityService.instance
            ?: return report("Enable YESMIN AI Accessibility Service in Settings to click buttons.")
        return svc.clickElementByText(label)
            .fold(onSuccess = { report(it) }, onFailure = { report(it.message ?: "Click failed.") })
    }

    fun scroll(down: Boolean): String {
        val svc = YesminAccessibilityService.instance
            ?: return report("Enable YESMIN AI Accessibility Service in Settings to scroll lists.")
        return svc.scrollList(forward = down)
            .fold(onSuccess = { report(it) }, onFailure = { report(it.message ?: "Scroll failed.") })
    }

    fun navigateBack(): String {
        val svc = YesminAccessibilityService.instance
            ?: return report("Enable YESMIN AI Accessibility Service in Settings to navigate back.")
        return svc.navigateBack()
            .fold(onSuccess = { report(it) }, onFailure = { report(it.message ?: "Back failed.") })
    }

    fun goHome(): String {
        val svc = YesminAccessibilityService.instance
            ?: return report("Enable YESMIN AI Accessibility Service in Settings for Home navigation.")
        return svc.goHome()
            .fold(onSuccess = { report(it) }, onFailure = { report(it.message ?: "Home failed.") })
    }

    /**
     * Stages intended text for mandatory user confirmation before typing.
     */
    fun requestTextEntryConfirmation(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) {
            report("Please provide the text you want to enter.")
            return
        }
        _pendingTextConfirmation.value = PendingTextConfirmation(intendedText = clean)
    }

    fun cancelTextEntry() {
        _pendingTextConfirmation.value = null
        report("Text entry cancelled.")
    }

    fun confirmTextEntry(): String {
        val pending = _pendingTextConfirmation.value
            ?: return report("No pending text entry to confirm.")
        _pendingTextConfirmation.value = null

        val svc = YesminAccessibilityService.instance
            ?: return report("Enable YESMIN AI Accessibility Service in Settings to type into the focused field.")
        return svc.enterTextInFocusedField(pending.intendedText)
            .fold(onSuccess = { report(it) }, onFailure = { report(it.message ?: "Text entry failed.") })
    }

    fun launchApp(query: String): String {
        val result = appLauncher.launchByName(query)
        return report(result.second)
    }

    private fun report(message: String): String {
        _lastActionReport.value = message
        return message
    }
}

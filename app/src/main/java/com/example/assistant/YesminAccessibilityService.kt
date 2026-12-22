package com.example.assistant

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "YesminAccessibility"

private val BLOCKED_PACKAGES = listOf(
    "com.android.permissioncontroller",
    "com.google.android.permissioncontroller",
    "com.android.settings.password",
    "com.google.android.apps.walletnfcrel",
    "com.google.android.apps.nbu.paisa.user",
    "com.phonepe.app",
    "net.one97.paytm",
    "in.org.npci.upiapp"
)

private val SENSITIVE_KEYWORD_REGEX = Regex(
    """\b(?:password|passcode|otp|one[- ]time|pin|cvv|card number)\b""",
    RegexOption.IGNORE_CASE
)

data class AccessibleElement(
    val text: String,
    val contentDescription: String,
    val className: String,
    val isClickable: Boolean,
    val isEditable: Boolean
) {
    val label: String
        get() = text.ifBlank { contentDescription }.ifBlank { className.substringAfterLast('.') }
}

/**
 * Properly declared AccessibilityService that performs safe, user-requested actions ONLY.
 * Strictly blocks password fields, OTP/security prompts, permission dialogs, and payment apps.
 */
class YesminAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        Log.d(TAG, "YESMIN AI AccessibilityService connected.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            _activePackageName.value = pkg
        }
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event?.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            refreshVisibleElements()
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "YESMIN AI AccessibilityService interrupted.")
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        _isConnected.value = false
        _visibleElements.value = emptyList()
    }

    fun isCurrentWindowBlocked(): Boolean {
        val pkg = rootInActiveWindow?.packageName?.toString().orEmpty().lowercase()
        return BLOCKED_PACKAGES.any { pkg.contains(it) }
    }

    fun refreshVisibleElements(): List<AccessibleElement> {
        val root = rootInActiveWindow ?: return emptyList()
        if (isCurrentWindowBlocked()) {
            _visibleElements.value = emptyList()
            return emptyList()
        }
        val items = mutableListOf<AccessibleElement>()
        collectNodes(root, items, maxCount = 45)
        _visibleElements.value = items
        return items
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo?,
        out: MutableList<AccessibleElement>,
        maxCount: Int
    ) {
        if (node == null || out.size >= maxCount) return
        // Security: Never read or expose password fields
        if (node.isPassword) return

        val text = node.text?.toString().orEmpty().trim()
        val desc = node.contentDescription?.toString().orEmpty().trim()
        val looksLikeOtpOrPassword = SENSITIVE_KEYWORD_REGEX.containsMatchIn(text) ||
            SENSITIVE_KEYWORD_REGEX.containsMatchIn(desc)

        if (!looksLikeOtpOrPassword && (text.isNotBlank() || desc.isNotBlank() || node.isEditable)) {
            if (node.isVisibleToUser && (node.isClickable || node.isEditable || text.isNotBlank())) {
                out.add(
                    AccessibleElement(
                        text = text.take(80),
                        contentDescription = desc.take(80),
                        className = node.className?.toString().orEmpty(),
                        isClickable = node.isClickable,
                        isEditable = node.isEditable
                    )
                )
            }
        }

        for (i in 0 until node.childCount) {
            if (out.size >= maxCount) break
            collectNodes(node.getChild(i), out, maxCount)
        }
    }

    fun clickElementByText(query: String): Result<String> {
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No active screen window available."))
        if (isCurrentWindowBlocked()) {
            return Result.failure(SecurityException("Blocked for safety on protected payment/permission screens."))
        }
        val target = findClickableByText(root, query.trim().lowercase())
            ?: return Result.failure(NoSuchElementException("Could not find a clickable element matching \"$query\"."))

        val clicked = target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        return if (clicked) {
            Result.success("Clicked \"$query\".")
        } else {
            Result.failure(IllegalStateException("Android declined click action on \"$query\"."))
        }
    }

    private fun findClickableByText(node: AccessibilityNodeInfo?, queryLower: String): AccessibilityNodeInfo? {
        if (node == null || node.isPassword) return null
        val text = node.text?.toString().orEmpty().lowercase()
        val desc = node.contentDescription?.toString().orEmpty().lowercase()
        if (queryLower.isNotBlank() && (text.contains(queryLower) || desc.contains(queryLower))) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable) return current
                current = current.parent
            }
        }
        for (i in 0 until node.childCount) {
            val found = findClickableByText(node.getChild(i), queryLower)
            if (found != null) return found
        }
        return null
    }

    fun scrollList(forward: Boolean): Result<String> {
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No active screen window available."))
        if (isCurrentWindowBlocked()) {
            return Result.failure(SecurityException("Blocked for safety on protected screens."))
        }
        val scrollable = findScrollableNode(root)
            ?: return Result.failure(NoSuchElementException("No scrollable list found on the current screen."))
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        val ok = scrollable.performAction(action)
        return if (ok) {
            Result.success(if (forward) "Scrolled down." else "Scrolled up.")
        } else {
            Result.failure(IllegalStateException("Could not scroll further."))
        }
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = findScrollableNode(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    fun enterTextInFocusedField(confirmedText: String): Result<String> {
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No active window found."))
        if (isCurrentWindowBlocked()) {
            return Result.failure(SecurityException("Blocked on protected login, payment, or permission screens."))
        }
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return Result.failure(NoSuchElementException("No text field is currently focused."))
        if (focused.isPassword) {
            return Result.failure(SecurityException("For your security, YESMIN AI never types into password fields."))
        }
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, confirmedText)
        }
        val ok = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) {
            Result.success("Entered text into the focused field.")
        } else {
            Result.failure(IllegalStateException("Could not enter text into this field."))
        }
    }

    fun navigateBack(): Result<String> {
        val ok = performGlobalAction(GLOBAL_ACTION_BACK)
        return if (ok) {
            Result.success("Navigated back.")
        } else {
            Result.failure(IllegalStateException("Back navigation is not supported right now."))
        }
    }

    fun openRecents(): Result<String> {
        val ok = performGlobalAction(GLOBAL_ACTION_RECENTS)
        return if (ok) Result.success("Opened recent apps.")
        else Result.failure(IllegalStateException("Could not open recent apps."))
    }

    fun goHome(): Result<String> {
        val ok = performGlobalAction(GLOBAL_ACTION_HOME)
        return if (ok) Result.success("Returned to home screen.")
        else Result.failure(IllegalStateException("Could not return home."))
    }

    companion object {
        @Volatile
        var instance: YesminAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _activePackageName = MutableStateFlow("")
        val activePackageName: StateFlow<String> = _activePackageName.asStateFlow()

        private val _visibleElements = MutableStateFlow<List<AccessibleElement>>(emptyList())
        val visibleElements: StateFlow<List<AccessibleElement>> = _visibleElements.asStateFlow()
    }
}

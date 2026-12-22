package com.example.assistant

/**
 * Interprets explicit Hindi, English, and Hinglish user commands and maps them
 * to safe local Android tools before forwarding open-ended questions to Gemini.
 */
sealed interface CommandIntent {
    data object StopListening : CommandIntent
    data object StartListening : CommandIntent
    data class OpenApp(val appQuery: String) : CommandIntent
    data class AnalyzeScreen(val mode: ScreenAnalysisMode, val customQuestion: String) : CommandIntent
    data class CreateNote(val content: String) : CommandIntent
    data class CreateReminder(val title: String, val delayMinutes: Long) : CommandIntent
    data class Calculate(val expression: String) : CommandIntent
    data class RequestTypeText(val text: String) : CommandIntent
    data class ClickElement(val label: String) : CommandIntent
    data class Scroll(val down: Boolean) : CommandIntent
    data object NavigateBack : CommandIntent
    data object GoHome : CommandIntent
    data object OpenSettings : CommandIntent
    data class AskGemini(val prompt: String) : CommandIntent
}

object CommandRouter {

    private val WAKE_PREFIX_REGEX = Regex(
        """^(?:hey\s+yesmin|yesmin\s+ai|yesmin|हे\s*यसमीन|यसमीन)[,.\s!?]*""",
        RegexOption.IGNORE_CASE
    )
    private val TYPE_COMMAND_REGEX = Regex(
        """^(?:type|likho|enter text)\s+["']?(.+?)["']?$""",
        RegexOption.IGNORE_CASE
    )
    private val NOTE_COMMAND_REGEX = Regex(
        """^(?:note|save note|note banao|yaad rakhna)[:\s]+(.+)$""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawInput: String): CommandIntent {
        val original = rawInput.trim()
        val strippedCasePreserved = original
            .replace(WAKE_PREFIX_REGEX, "")
            .trim()
            .trimEnd('.', '!', '?')
        val lower = strippedCasePreserved.lowercase().trim(',', '.', ' ', '!', '?')

        if (lower.isBlank() || lower in listOf(
                "meri baat suno", "sunao", "listen", "listen to me", "start listening", "मेरी बात सुनो"
            )
        ) {
            return CommandIntent.StartListening
        }

        // Stop listening commands (Hindi / Hinglish / English)
        if (listOf(
                "listening band", "band karo", "sunna band", "stop listening",
                "chup ho jao", "stop mic", "mic band", "लिसनिंग बंद", "बंद करो"
            ).any { it in lower }
        ) {
            return CommandIntent.StopListening
        }

        // Screen vision commands
        if (listOf(
                "screen par kya likha hai", "screen read", "read screen",
                "screen par kya hai", "analyze screen", "screen dekho", "स्क्रीन पर क्या लिखा है"
            ).any { it in lower }
        ) {
            return CommandIntent.AnalyzeScreen(ScreenAnalysisMode.READ_TEXT, original)
        }
        if (listOf("error samjhao", "explain error", "detect error", "ye error", "एरर समझाओ").any { it in lower }) {
            return CommandIntent.AnalyzeScreen(ScreenAnalysisMode.DETECT_ERROR, original)
        }

        // Type text (anchored after wake prefix so normal questions containing "type" go to Gemini)
        val typeMatch = TYPE_COMMAND_REGEX.find(strippedCasePreserved)
        if (typeMatch != null) {
            val text = typeMatch.groupValues[1].trim()
            if (text.isNotBlank()) return CommandIntent.RequestTypeText(text)
        }
        val helpTypeMatch = Regex(
            """is text ko type karne mein.*?(?:help karo)[:\s]+(.+)""",
            RegexOption.IGNORE_CASE
        ).find(strippedCasePreserved)
        if (helpTypeMatch != null) {
            val text = helpTypeMatch.groupValues[1].trim()
            if (text.isNotBlank()) return CommandIntent.RequestTypeText(text)
        }
        if ("is text ko type" in lower) {
            return CommandIntent.AskGemini(
                "User wants help typing text on their phone. Ask them politely what exact text they want to type, and remind them that YESMIN AI always asks for confirmation before typing into the focused field."
            )
        }

        // Scroll & Navigation
        if (listOf("scroll down", "niche scroll", "neeche scroll").any { it in lower }) {
            return CommandIntent.Scroll(down = true)
        }
        if (listOf("scroll up", "upar scroll").any { it in lower }) {
            return CommandIntent.Scroll(down = false)
        }
        if (lower in listOf("back", "go back", "back jao", "peeche jao", "wapas jao")) {
            return CommandIntent.NavigateBack
        }
        if (lower in listOf("go home", "home screen", "home jao")) {
            return CommandIntent.GoHome
        }

        // Click visible element
        val clickMatch = Regex("""^(?:click|tap|daba do|press)\s+(.+)$""", RegexOption.IGNORE_CASE).find(lower)
        if (clickMatch != null) {
            val target = clickMatch.groupValues[1].trim()
            if (target.isNotBlank()) return CommandIntent.ClickElement(target)
        }

        // App launcher (English & Hinglish: "Chrome kholo", "open YouTube"; ignore multi-clause sentences)
        val openEn = Regex("""^(?:open|launch|start)\s+([a-z0-9\s]{1,28})$""", RegexOption.IGNORE_CASE).find(lower)
        if (openEn != null) {
            val app = openEn.groupValues[1].trim()
            if (" and " !in app && " aur " !in app) {
                if (app == "settings" || app == "setting") return CommandIntent.OpenSettings
                return CommandIntent.OpenApp(app)
            }
        }
        val openHi = Regex("""^([a-z0-9\s]{1,28}?)\s+(?:kholo|khol do|open karo|chalu karo)$""", RegexOption.IGNORE_CASE).find(lower)
        if (openHi != null) {
            val app = openHi.groupValues[1].trim()
            if (" aur " !in app && " and " !in app) {
                if (app == "settings" || app == "setting") return CommandIntent.OpenSettings
                return CommandIntent.OpenApp(app)
            }
        }

        // Quick calculator
        val calcMatch = Regex("""^(?:calculate|calc|solve|hisab)\s+([0-9+\-*/().%^×÷\s]+)$""", RegexOption.IGNORE_CASE).find(lower)
        if (calcMatch != null) {
            return CommandIntent.Calculate(calcMatch.groupValues[1].trim())
        }

        // Quick note (works even after "Hey Yesmin," prefix)
        val noteMatch = NOTE_COMMAND_REGEX.find(strippedCasePreserved)
        if (noteMatch != null) {
            return CommandIntent.CreateNote(noteMatch.groupValues[1].trim())
        }

        // Quick reminder ("remind me in 15 min to drink water")
        val remMatch = Regex("""(?:remind me|reminder)(?:\s+in\s+(\d+)\s*(?:min|minute|minutes))?(?:\s+to|\s*:|\s+for)?\s+(.+)""", RegexOption.IGNORE_CASE).find(strippedCasePreserved)
        if (remMatch != null) {
            val mins = remMatch.groupValues[1].toLongOrNull() ?: 30L
            val title = remMatch.groupValues[2].trim()
            if (title.isNotBlank()) return CommandIntent.CreateReminder(title, mins)
        }

        return CommandIntent.AskGemini(original)
    }
}

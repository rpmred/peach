package peach.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Runtime configuration for [AgentEngine]. Default enables all v2.1 R&D intelligence upgrades. */
data class AgentConfig(
    val useStructuredPrompt: Boolean = true,
    val enforcePreAskGate: Boolean = true,
    val enforcePreFinishGates: Boolean = true,
    val strictKeyPoints: Boolean = true,
) {
    companion object {
        val DEFAULT: AgentConfig = AgentConfig()
        /** Wire-compatible config for legacy `Agent()` callers asserted by literal-prompt `AgentTest`. */
        val LEGACY_COMPAT: AgentConfig = AgentConfig(false, false, false, false)
    }
}

internal sealed class JudgeOutcome {
    data object Passed : JudgeOutcome()
    data class Refused(val reason: String?, val malformed: Boolean) : JudgeOutcome()
}

/** Deterministic pre-ask, pre-finish, and strict judge-verification gates. */
internal object AgentGates {
    private val OVERLAY_BUTTONS = Regex("""\b(accept|agree|dismiss|close|continue|got it|allow|ok|consent)\b""", RegexOption.IGNORE_CASE)
    private val CAPTCHA_CONTROL = Regex("""\b(captcha|not a robot|verify you are human|human verification|i'm not a robot)\b""", RegexOption.IGNORE_CASE)
    private val PII_WORDS = Regex("""\b(email|e-mail|password|passcode|address|phone|mobile|code|otp|pin|card|cvv|username|account|sign ?in|log ?in|your name|full name|delivery address|postcode|zip|captcha|robot)\b""", RegexOption.IGNORE_CASE)
    private val COMPARATIVE_CUES = Regex("""\b(cheapest|lowest|highest|most|least|best|compare|both|all|each|which)\b""", RegexOption.IGNORE_CASE)
    private val SIGNIFICANT_NUMBER = Regex("""(?:[$£€]\s?\d+(?:[.,]\d{1,2})?|\b\d{2,}(?:[.,]\d{1,2})?\b)""")

    private val DUMMY_PII = setOf("user@example.com", "test@example.com", "example@example.com", "123456", "1234567890", "555-555-5555", "000000")

    fun isCaptchaControl(name: String): Boolean = CAPTCHA_CONTROL.containsMatchIn(name)
    fun isDummyPii(typed: String, written: String): Boolean {
        val norm = typed.trim().lowercase()
        return norm in DUMMY_PII && norm !in written.lowercase()
    }

    fun checkPreAsk(askText: String, taskText: String, obs: ObservationMessage, memory: WorkingMemory, alreadyNudged: Boolean): String? {
        if (alreadyNudged || memory.allActions().any { it.action != "open" }) return null
        if (obs.elements.any { isCaptchaControl(it.name) }) return null
        val hasInputField = obs.elements.any { it.enabled && it.role in WRITTEN_IN_ROLES }
        if (PII_WORDS.containsMatchIn(askText) && (hasInputField || PII_WORDS.containsMatchIn(obs.title))) return null
        obs.elements.firstOrNull { it.enabled && it.role == "button" && !needsThePerson(it.name, false) && !isCaptchaControl(it.name) && OVERLAY_BUTTONS.containsMatchIn(it.name) }?.let { btn ->
            return "Dismiss blocking notice or inspect available controls (e.g. ${btn.ref} ${quoted(btn.name)}) before asking the user."
        }
        val taskToks = taskTokens(taskText); val askToks = taskTokens(askText)
        val overlap = if (taskToks.isEmpty() || askToks.isEmpty()) 0.0 else askToks.count { it in taskToks }.toDouble() / minOf(taskToks.size, askToks.size)
        val hasExplorable = obs.elements.any { it.enabled && it.role in setOf("link", "button") } || !obs.complete.text || obs.text.size > 15
        return if (overlap >= 0.6 && hasExplorable) "Do not ask the user their own question before exploring controls or scrolling the page." else null
    }

    fun checkPreFinish(
        candidateText: String, taskText: String, obs: ObservationMessage, memory: WorkingMemory,
        written: String, host: HostProfile, maySend: Boolean, alreadyNudged: Boolean,
    ): String? {
        if (alreadyNudged) return null
        if (COMPARATIVE_CUES.containsMatchIn(taskText)) {
            val incompleteHub = memory.hubRecords().lastOrNull { h -> h.candidates.size in 2..6 && h.unvisited().isNotEmpty() && h.visitedList().size < h.candidates.size }
            if (incompleteHub != null) {
                val missing = incompleteHub.unvisited().joinToString(", ") { it.displayName }
                val getHint = if (host.canGet && !maySend) " or use \"get\" with all candidate refs" else ""
                return "You have not checked all candidates on ${quoted(incompleteHub.title)} yet. Unvisited: $missing. Use \"back\"$getHint to inspect them before finishing."
            }
        }
        val evidence = buildString {
            append(written).append('\n').append(obs.title).append('\n')
            obs.text.forEach { append(it.text).append('\n') }
            memory.visitedPages().forEach { append(it.title).append(' ').append(it.text).append('\n') }
            memory.recentPagesRead().forEach { append(it.title).append(' ').append(it.text).append('\n') }
            memory.provenancedFacts().forEach { append(it.value).append('\n') }
        }.replace(",", "")
        for (match in SIGNIFICANT_NUMBER.findAll(candidateText)) {
            val rawNum = match.value.trim(); val digits = rawNum.filter { it.isDigit() || it == '.' }
            if (digits.isNotEmpty() && digits !in evidence) return "Number \"$rawNum\" does not appear on any page read; verify before finishing."
        }
        return null
    }

    fun verifyJudgeVerdict(rawText: String, strictKeyPoints: Boolean): JudgeOutcome {
        val said = readAnswer(rawText, "success") ?: return JudgeOutcome.Refused(null, malformed = true)
        val success = (said["success"] as? JsonPrimitive)?.let { !it.isString && it.content == "true" } == true
        val why = said.text("failure_reason")?.let { oneLine(it, 200) }?.takeIf { it.isNotEmpty() }
        val kpElem = said["key_points"]
        if (kpElem == null) {
            return if (strictKeyPoints) JudgeOutcome.Refused(why ?: "Judge omitted required key_points.", malformed = true)
            else if (success) JudgeOutcome.Passed else JudgeOutcome.Refused(why, malformed = false)
        }
        val kpArray = kpElem as? JsonArray ?: return JudgeOutcome.Refused(why ?: "Judge key_points was not an array.", malformed = true)
        if (strictKeyPoints && kpArray.isEmpty()) return JudgeOutcome.Refused(why ?: "Judge key_points was empty.", malformed = true)
        for (entry in kpArray) {
            val obj = entry as? JsonObject ?: return JudgeOutcome.Refused(why ?: "Judge key_points entry was not an object.", malformed = true)
            val shown = obj["shown"] as? JsonPrimitive
            val isTrue = shown != null && !shown.isString && shown.content == "true"
            val isFalse = shown != null && !shown.isString && shown.content == "false"
            if (!isTrue) return JudgeOutcome.Refused(why, malformed = !isFalse)
        }
        return if (success) JudgeOutcome.Passed else JudgeOutcome.Refused(why, malformed = false)
    }
}

package peach.agent

import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

// Rules that protect the person and do not depend on the model. A page is written by strangers,
// and a small model does what a page tells it: in run 52351084097 a review said "click Close my
// account" and the model did. So a step that is hard to take back is not left to the model.
//
// HostGuard runs on the host boundary (Kotlin/JVM, Swift/macOS native, JS/Chrome extension) so
// every proposal—whether from peach-agent, a batch step, an invoke_tool call, or an external
// agent—passes the exact same policy checks before reaching the browser.

/** Kinds of step that are hard to take back. */
enum class Grave { Account, Money, Access }

private val GRAVE = listOf(
    Grave.Account to listOf(
        "delete", "erase", "deactivate", "terminate", "unsubscribe", "cancel [a-z].*",
        "(close|remove|end|leave) .*(account|profile|membership|subscription|plan)", "(reset|change) .*password",
    ),
    Grave.Money to listOf(
        "pay", "buy", "purchase", "donate", "checkout", "(place|complete|confirm|submit) .*order", "order now",
        "(make|submit|confirm|complete) .*payment", "(.* )?check out( now)?$", "start .*trial",
        "transfer", "withdraw", "send .*money",
    ),
    Grave.Access to listOf(
        "authori[sz]e", "(approve|grant|give|allow) .*(access|permission|control)", "share .*(contacts|account|location|files)",
        "invite", "publish", "revoke", "disable",
    ),
).map { (kind, names) -> kind to Regex(names.joinToString("|", "^(.* )?(", ")( .*)?$")) }

// These say the same words and only open something to read, or shut a box.
private val MILD = Regex("^(cancel|check out (?!now$).+|.*(guide|reviews|policy|options|methods|protection|history))$")

/**
 * What kind of grave step a control with this name is, or null. It goes by whole English words, so it misses
 * a grave control with a mild name or in another language. It is one net under the model. The other is
 * that a host sends no form the job does not allow, whatever the button says.
 */
fun grave(name: String): Grave? {
    val words = name.lowercase().map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("").trim().replace(Regex(" +"), " ")
    if (MILD.matches(words)) return null
    return GRAVE.firstOrNull { (_, names) -> names.matches(words) }?.first
}

/**
 * Whether the person has to be asked before a control with this name is pressed. What they asked for is not
 * read out of their words: "when is the office closed" is not a wish to close an account. Only a job
 * they approved with a sum to spend covers paying, and the payment itself still has its own approval.
 */
fun needsThePerson(name: String, maySpend: Boolean): Boolean = when (grave(name)) {
    null -> false
    Grave.Money -> !maySpend
    Grave.Account, Grave.Access -> true
}

/** Keys that press whatever has the focus, by every name a host or a model may use for them. */
private val PRESSING = setOf("enter", "return", "numpadenter", "space", "spacebar", " ")

/** Whether this step presses a control: a click, a choice, or a key that does the same as a click. */
internal fun presses(action: String, key: String?): Boolean =
    action == "click" || action == "select" || (action == "press" && key?.lowercase() in PRESSING)

private val WRITTEN_IN = setOf("textbox", "searchbox", "combobox", "spinbutton")

/**
 * Whether a step may send data: yes, no or unsure. Enter in a field sends the form that the field is in,
 * and a key with no control named goes to whatever has the focus, so both are unsure.
 */
internal fun maySubmit(action: String, key: String?, control: JsonObject?): String = when {
    action == "click" -> control?.text("submits") ?: "unsure"
    action != "press" || !presses(action, key) -> "no"
    control == null -> "unsure"
    control.text("role") in WRITTEN_IN -> if (key?.lowercase() in setOf(" ", "space", "spacebar")) "no" else "unsure"
    else -> control.text("submits") ?: "unsure"
}

/** Whether a tool may send data. A site's word that its own tool is harmless proves nothing, a host's does. */
internal fun toolSubmits(tool: JsonObject): String {
    val said = tool.text("submits") ?: "unsure"
    return if (said == "no" && tool.text("source") != "host") "unsure" else said
}

/** Policy decision returned by [HostGuard], matching section 7 of messages-v2.schema.json. */
data class GuardDecision(val decision: String, val reason: String) {
    fun toJson(): JsonObject = buildJsonObject {
        put("decision", decision)
        put("reason", reason)
    }
}

/**
 * Standalone host-side policy evaluator for one job (spec v2, sections 7, 8, 8a, 16).
 *
 * Every browser host (desktop extension, desktop Chromium/WebKit, Android, iOS) passes every
 * incoming proposal through this guard before executing input, regardless of whether the proposal
 * came from peach-agent or an authorized external agent.
 */
@OptIn(ExperimentalTime::class)
class HostGuard(private val nowInMilliseconds: () -> Long = { Clock.System.now().toEpochMilliseconds() }) {
    /** Sites where an ambiguous send (`outcome_unknown`) occurred in this job (section 7). */
    private val unclearSendSites = mutableSetOf<String>()

    /** Sites where the person has agreed to clicks that may send something, in a job that may not send. */
    private val agreedSites = mutableSetOf<String>()

    /** Specific control/action keys with ambiguous outcomes in this job. */
    private val unclearKeys = mutableSetOf<String>()

    fun reset() {
        unclearSendSites.clear()
        unclearKeys.clear()
        agreedSites.clear()
    }

    /** The person said yes to the `needs_approval` for an unsure click on this page's site (section 8a). */
    fun recordApproval(observation: JsonObject) {
        agreedSites += site(observation.text("url") ?: "")
    }

    /** Section 8a: with an account and no permission to send, the host asks once per site, not once per click. */
    private fun asksFirst(submits: String, pageSite: String, allows: Set<String>, hasAccount: Boolean) =
        submits == "unsure" && hasAccount && "submit" !in allows && pageSite !in agreedSites

    /**
     * Evaluate [proposal] against the host's current [observation], [supportedActions], optional
     * [grant], and [searchRefs] (the fields and the submit buttons of plain search forms).
     */
    fun evaluate(
        proposal: JsonObject,
        observation: JsonObject?,
        supportedActions: Set<String>,
        grant: JsonObject? = null,
        searchRefs: Set<String> = emptySet(),
        allowLocalNetwork: Boolean = false,
    ): GuardDecision {
        val action = proposal.text("action") ?: return GuardDecision("unavailable", "Proposal has no action.")
        if (action !in supportedActions) return GuardDecision("unavailable", "Host does not support \"$action\".")
        val obs = observation ?: return GuardDecision("stale", "No current observation.")
        if (proposal.text("observation") != obs.text("id")) return GuardDecision("stale", "Observation is stale.")

        val pageUrl = obs.text("url") ?: ""
        val pageSite = site(pageUrl)
        val allows = grantAllows(grant)
        val grantOrigins = grantOrigins(grant)
        val hasAccount = grant.flag("account")
        val hasSpend = grant != null && "spend" in grant

        if (grant != null) {
            // An end that cannot be read is an end that has passed.
            val ends = grant.text("expires")?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }
            if (ends == null || nowInMilliseconds() >= ends) return GuardDecision("needs_approval", "The permission for this job has run out.")
            val wants = needed(action, proposal, obs)
            if (wants.isNotEmpty() && wants.none { it in allows }) {
                return GuardDecision("needs_approval", "This job does not allow \"$action\".")
            }
        }

        if (action == "navigate") {
            val target = proposal.text("url") ?: return GuardDecision("unavailable", "Navigate requires a URL.")
            address(target, allowLocalNetwork).let { if (it.decision != "ready") return it }
            if (hasAccount && grantOrigins.isNotEmpty() && originOf(target) !in grantOrigins) {
                return GuardDecision("needs_approval", "Leaving granted origins after reading an account page requires approval.")
            }
            return GuardDecision("ready", "ok")
        }

        if (action == "batch") {
            val steps = objects(proposal["steps"])
            if (steps.isEmpty() || steps.size > 20) return GuardDecision("unavailable", "Batch must contain 1 to 20 steps.")
            var strictest: GuardDecision? = null
            val forThePerson = mutableListOf<Int>()
            for ((idx, step) in steps.withIndex()) {
                val subAction = step.text("action") ?: return GuardDecision("unavailable", "Batch step $idx missing action.")
                if (subAction !in setOf("click", "type", "select", "press")) {
                    return GuardDecision("unavailable", "Batch step $idx action \"$subAction\" is not permitted in a batch.")
                }
                val synthetic = JsonObject(step + ("observation" to JsonPrimitive(obs.text("id") ?: "")))
                val sub = evaluateSingleStep(
                    synthetic, obs, pageSite, allows, grantOrigins, hasAccount, hasSpend, searchRefs,
                )
                if (sub.decision == "needs_presence" || sub.decision == "needs_approval") forThePerson += idx
                // After a step that sends, the page is another one, so nothing may follow it in the same batch.
                // This also keeps one form from being sent twice.
                val sends = sending(subAction, step.text("key"), refOf(step, obs)?.let { findControl(obs, it) }, refOf(step, obs), searchRefs, allows, hasAccount, hasSpend)
                if (sends && idx != steps.lastIndex) {
                    return GuardDecision("unavailable", "Batch step $idx sends a form, so it has to be the last one.")
                }
                if (sub.decision != "ready") {
                    if (strictest == null || severity(sub.decision) > severity(strictest.decision)) {
                        strictest = GuardDecision(sub.decision, "Batch step $idx: ${sub.reason}")
                    }
                }
            }
            if (forThePerson.size > 1) {
                return GuardDecision("unavailable", "Batch steps ${forThePerson.joinToString(" and ")} each need the person. Propose them one at a time.")
            }
            return strictest ?: GuardDecision("ready", "ok")
        }

        if (action == "invoke_tool") {
            val toolName = proposal.text("tool") ?: return GuardDecision("unavailable", "invoke_tool requires a tool name.")
            val tool = objects(obs["tools"]).firstOrNull { it.text("name") == toolName }
                ?: return GuardDecision("unavailable", "Tool \"$toolName\" is not offered on this observation.")
            val submits = toolSubmits(tool)
            if (grantOrigins.isNotEmpty() && originOf(pageUrl) !in grantOrigins) {
                return GuardDecision("needs_approval", "Calling a tool outside granted origins requires approval.")
            }
            val toolGrave = grave(toolName) ?: grave(tool.text("description") ?: "")
            if (toolGrave != null) {
                return GuardDecision("needs_presence", "Tool \"$toolName\" is a grave ${toolGrave.name.lowercase()} operation.")
            }
            if (submits != "no" && pageSite in unclearSendSites) {
                return GuardDecision("needs_presence", "An earlier send to $pageSite had an unknown outcome.")
            }
            if (asksFirst(submits, pageSite, allows, hasAccount)) {
                return GuardDecision("needs_approval", "Tool \"$toolName\" may send something from the person's account.")
            }
            if (submits == "yes" && "submit" !in allows) {
                return GuardDecision(if (grant == null) "denied" else "needs_approval", "Tool \"$toolName\" submits data outside the job grant.")
            }
            return GuardDecision("ready", "ok")
        }

        if (action in setOf("read", "scroll", "wait", "back")) {
            if (action == "read") {
                val ref = proposal.text("ref") ?: return GuardDecision("unavailable", "read requires a ref.")
                val found = objects(obs["elements"]).any { it.text("ref") == ref } ||
                    objects(obs["text"]).any { it.text("ref") == ref }
                if (!found) return GuardDecision("unavailable", "Ref \"$ref\" does not exist on this observation.")
            }
            return GuardDecision("ready", "ok")
        }

        return evaluateSingleStep(proposal, obs, pageSite, allows, grantOrigins, hasAccount, hasSpend, searchRefs)
    }

    private fun evaluateSingleStep(
        step: JsonObject,
        obs: JsonObject,
        pageSite: String,
        allows: Set<String>,
        grantOrigins: Set<String>,
        hasAccount: Boolean,
        hasSpend: Boolean,
        searchRefs: Set<String>,
    ): GuardDecision {
        val action = step.text("action") ?: return GuardDecision("unavailable", "Missing action.")
        val pageOrigin = originOf(obs.text("url") ?: "")
        val outsideGrantOrigin = grantOrigins.isNotEmpty() && pageOrigin !in grantOrigins

        if (action == "press") {
            val key = step.text("key")?.takeIf { it.isNotEmpty() } ?: return GuardDecision("unavailable", "press requires a key.")
            val ref = step.text("ref")
            if (ref != null) {
                val control = findControl(obs, ref) ?: return GuardDecision("unavailable", "Control \"$ref\" not found.")
                if (!control.flag("enabled")) return GuardDecision("unavailable", "Control \"$ref\" is disabled.")
                if (control.flag("secret")) return GuardDecision("denied", "Never press keys into a secret field.")
            }
            if (outsideGrantOrigin) return GuardDecision("needs_approval", "Interacting outside granted origins requires approval.")
            if (!presses(action, key)) return GuardDecision("ready", "ok")
            val control = ref?.let { findControl(obs, it) }
            // A key on a button or a link is a click on it, and is judged as one.
            if (control != null && control.text("role") !in WRITTEN_IN) {
                return evaluateSingleStep(
                    JsonObject(step - "key" + ("action" to JsonPrimitive("click"))),
                    obs, pageSite, allows, grantOrigins, hasAccount, hasSpend, searchRefs,
                )
            }
            if (maySubmit(action, key, control) == "no" || ref in searchRefs) return GuardDecision("ready", "ok")
            if (pageSite in unclearSendSites) {
                return GuardDecision("needs_presence", "\"$key\" may submit to $pageSite after an unclear send.")
            }
            // The host cannot tell what Enter will send, so the job has to allow sending.
            if ("submit" !in allows) {
                return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "\"$key\" may send a form, and this job does not allow that.")
            }
            return GuardDecision("ready", "ok")
        }

        val ref = refOf(step, obs)
        val control = ref?.let { findControl(obs, it) }
        if (action in setOf("type", "select", "upload", "download")) {
            if (control == null) return GuardDecision("unavailable", "Control \"${ref ?: ""}\" not found.")
            if (!control.flag("enabled")) return GuardDecision("unavailable", "Control \"$ref\" is disabled.")
        }
        if (action in setOf("click", "hover") && step.text("ref") != null) {
            if (control == null) return GuardDecision("unavailable", "Control \"$ref\" not found.")
            if (!control.flag("enabled")) return GuardDecision("unavailable", "Control \"$ref\" is disabled.")
        }

        if (action == "click" && step.text("ref") == null) {
            if ((step["at"] as? JsonArray)?.size != 2) return GuardDecision("unavailable", "click needs a control or a point.")
            // Nobody can say what is there. In the person's account, or with money, it may be what cannot be taken back.
            if (control == null && (hasAccount || hasSpend)) {
                return GuardDecision("needs_presence", "Nothing known is at that point, so only the person can confirm it.")
            }
        }

        if (action == "type") {
            if (control.flag("secret")) return GuardDecision("denied", "Typing into password/card/OTP fields is forbidden.")
            if (outsideGrantOrigin) return GuardDecision("needs_approval", "Typing outside granted origins requires approval.")
            return GuardDecision("ready", "ok")
        }

        if (action == "upload") {
            if ("upload" !in allows) return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "Upload is not allowed by grant.")
            if (step.text("file_id").isNullOrEmpty()) return GuardDecision("unavailable", "upload requires an opaque file_id.")
            return GuardDecision("ready", "ok")
        }

        if (action == "download") {
            if ("download" !in allows) return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "Download is not allowed by grant.")
            return GuardDecision("ready", "ok")
        }

        if (action == "hover") return GuardDecision("ready", "ok")

        // click or select
        val name = control?.text("name") ?: ""
        val submits = control?.text("submits") ?: if (action == "click") "unsure" else "no"
        val isSearch = ref != null && ref in searchRefs
        val key = "$pageSite|$action|${control?.text("role") ?: ""}|${oneLine(name, 120)}"

        if (key in unclearKeys) {
            return GuardDecision("needs_presence", "This step had an unknown outcome and cannot be repeated without confirmation.")
        }

        val graveKind = if (name.isNotEmpty()) grave(name) else null
        if (graveKind == Grave.Account || graveKind == Grave.Access) {
            return GuardDecision("needs_presence", "\"$name\" may be hard to take back, so only the person can confirm it.")
        }
        if (graveKind == Grave.Money) {
            if (!hasSpend) {
                return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "\"$name\" may cost money, and this job does not allow that.")
            }
            return GuardDecision("needs_presence", "Final payment \"$name\" always requires biometric confirmation.")
        }

        if (submits == "yes" && !isSearch) {
            if (pageSite in unclearSendSites) {
                return GuardDecision("needs_presence", "Another send to $pageSite after an unclear send requires confirmation.")
            }
            if ("submit" !in allows) {
                return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "It sends a form, and this job does not allow that.")
            }
        }
        // Section 7: whatever the next button is called, and whatever kind of job this is.
        if (submits == "unsure" && pageSite in unclearSendSites) {
            return GuardDecision("needs_presence", "An unsure click on $pageSite after an unclear send requires confirmation.")
        }
        if (asksFirst(submits, pageSite, allows, hasAccount)) {
            return GuardDecision("needs_approval", "\"$name\" may send something from the person's account.")
        }
        if (outsideGrantOrigin && (action == "select" || submits != "no")) {
            return GuardDecision("needs_approval", "Interacting outside granted origins requires approval.")
        }

        return GuardDecision("ready", "ok")
    }

    /**
     * Record the receipt of an executed proposal so subsequent sends to the same site are gated
     * if this action had an ambiguous outcome (spec section 7).
     */
    fun recordReceipt(proposal: JsonObject, observation: JsonObject, receipt: JsonObject, grant: JsonObject? = null) {
        val result = receipt.text("result") ?: return
        val effect = receipt.text("effect") ?: "none"
        val pageSite = site(observation.text("url") ?: "")
        val maySend = grant.flag("account") || (grant != null && "spend" in grant) || "submit" in grantAllows(grant)
        val action = proposal.text("action") ?: return

        fun checkOne(act: String, ref: String?, toolName: String?, res: String, eff: String, pressed: String? = null) {
            val control = ref?.let { findControl(observation, it) }
            val tool = toolName?.let { n -> objects(observation["tools"]).firstOrNull { it.text("name") == n } }
            val submits = when {
                tool != null -> toolSubmits(tool)
                else -> maySubmit(act, pressed, control)
            }
            val sends = submits == "yes" || (submits == "unsure" && maySend)
            val unclear = res == "outcome_unknown" || (res == "applied" && eff == "none" && sends)
            if (unclear) {
                val name = control?.text("name") ?: toolName ?: ""
                // A key that pressed a control is remembered as a click on it, so neither way repeats it.
                val how = if (act == "press" && presses(act, pressed)) "click" else act
                unclearKeys += "$pageSite|$how|${control?.text("role") ?: ""}|${oneLine(name, 120)}"
                if (sends || res == "outcome_unknown") unclearSendSites += pageSite
            }
        }

        if (action == "batch") {
            val steps = objects(proposal["steps"])
            val stepReceipts = objects(receipt["steps"])
            if (stepReceipts.isEmpty()) {
                if (result == "outcome_unknown") unclearSendSites += pageSite
            } else {
                for (sr in stepReceipts) {
                    val idx = (sr["index"] as? JsonPrimitive)?.content?.toIntOrNull() ?: continue
                    val st = steps.getOrNull(idx) ?: continue
                    checkOne(st.text("action") ?: "", refOf(st, observation), null, sr.text("result") ?: result, sr.text("effect") ?: effect, st.text("key"))
                }
            }
        } else {
            checkOne(action, refOf(proposal, observation), proposal.text("tool"), result, effect, proposal.text("key"))
        }
    }

    /**
     * Record what the person did themselves (`user_action`). What they sent counts as sent: the agent
     * may not press the same control again without them.
     */
    fun recordUserAction(event: JsonObject, observation: JsonObject) {
        if (!event.flag("submitted") && event.text("action") != "submit") return
        val name = event.text("name")?.takeIf { it.isNotEmpty() } ?: return
        unclearKeys += "${site(observation.text("url") ?: "")}|click|${event.text("role") ?: ""}|${oneLine(name, 120)}"
    }

    /**
     * Whether an address may be opened at all, for `open` and `get`, which carry no observation.
     * It goes by the name in the address. A name that points to this network is the host's to catch
     * when it has looked the name up.
     */
    fun address(url: String, allowLocalNetwork: Boolean = false): GuardDecision = when {
        !url.startsWith("https://") && !url.startsWith("http://") -> GuardDecision("denied", "Only http and https URLs may open.")
        !allowLocalNetwork && isLocalHost(site(url)) -> GuardDecision("denied", "Local network addresses are denied.")
        else -> GuardDecision("ready", "ok")
    }

    /** What a grant has to allow for this action. Any one of them is enough. Sending is checked apart. */
    private fun needed(action: String, proposal: JsonObject, obs: JsonObject): Set<String> = when (action) {
        "click", "type", "select", "press", "batch" -> setOf("interact")
        "hover" -> setOf("read", "interact")
        "navigate", "back" -> setOf("navigate")
        "invoke_tool" -> {
            val tool = objects(obs["tools"]).firstOrNull { it.text("name") == proposal.text("tool") }
            if (tool != null && toolSubmits(tool) == "no") setOf("read", "interact") else setOf("interact")
        }
        else -> emptySet()
    }

    private fun sending(
        action: String, key: String?, control: JsonObject?, ref: String?, searchRefs: Set<String>,
        allows: Set<String>, hasAccount: Boolean, hasSpend: Boolean,
    ): Boolean {
        val submits = maySubmit(action, key, control)
        val maySend = hasAccount || hasSpend || "submit" in allows
        return (submits == "yes" && ref !in searchRefs) || (submits == "unsure" && maySend)
    }

    /** JSON string entry point for JavaScript/Swift hosts that cross a string boundary. */
    fun evaluateJson(
        proposalJson: String,
        observationJson: String?,
        supportedActions: Set<String>,
        grantJson: String? = null,
        searchRefs: Set<String> = emptySet(),
        allowLocalNetwork: Boolean = false,
    ): String {
        val proposal = parseObj(proposalJson) ?: return GuardDecision("unavailable", "Malformed proposal JSON.").toJson().toString()
        val observation = observationJson?.let(::parseObj)
        val grant = grantJson?.let(::parseObj)
        return evaluate(proposal, observation, supportedActions, grant, searchRefs, allowLocalNetwork).toJson().toString()
    }

    companion object {
        private val WRITTEN_URL = Regex(
            """https?://(?:\[[0-9a-fA-F:.]+\]|[^\s"'<>)\]]+)[^\s"'<>)\]]*""",
            RegexOption.IGNORE_CASE,
        )

        /**
         * True only when [url]'s exact normalized origin (`scheme://host:port`) appears as an explicit
         * web address token in [written] (the person's task or replies). Prevents substring SSRF
         * bypasses where `http://127.0.0.1:8080/` would match port 80 or prose containing `localhost`
         * would authorize `http://localhost:9222/`.
         */
        fun isNamedIn(url: String, written: String): Boolean {
            val target = normalizedOrigin(url) ?: return false
            return WRITTEN_URL.findAll(written).any { match ->
                val raw = match.value.trimEnd('.', ',', ';', ':', '!', '?')
                normalizedOrigin(raw) == target
            }
        }
    }
}

private fun parseObj(raw: String): JsonObject? = try {
    Json.parseToJsonElement(raw).jsonObject
} catch (_: IllegalArgumentException) {
    null
}

private fun findControl(obs: JsonObject, ref: String): JsonObject? =
    objects(obs["elements"]).firstOrNull { it.text("ref") == ref }

private fun resolveBoxRef(obs: JsonObject, at: JsonArray): String? {
    if (at.size != 2) return null
    val x = (at[0] as? JsonPrimitive)?.doubleOrNull ?: return null
    val y = (at[1] as? JsonPrimitive)?.doubleOrNull ?: return null
    return (obs["boxes"] as? JsonObject).orEmpty().mapNotNull { (ref, box) ->
        val sides = (box as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull }
        if (sides == null || sides.size != 4) return@mapNotNull null
        val (left, top, width, height) = sides
        if (x in left..(left + width) && y in top..(top + height)) (width * height) to ref else null
    }.minByOrNull { it.first }?.second
}

private fun grantAllows(grant: JsonObject?): Set<String> =
    (grant?.get("allows") as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }.toSet()

private fun grantOrigins(grant: JsonObject?): Set<String> =
    (grant?.get("origins") as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content?.lowercase()?.trimEnd('/') }.toSet()

private fun originOf(url: String): String {
    val schemeEnd = url.indexOf("://")
    if (schemeEnd < 0) return ""
    val scheme = url.substring(0, schemeEnd).lowercase()
    val rest = url.substring(schemeEnd + 3)
    val authority = rest.takeWhile { it != '/' && it != '?' && it != '#' }.substringAfterLast('@').lowercase()
    return "$scheme://$authority"
}

private fun normalizedOrigin(url: String): String? {
    val schemeEnd = url.indexOf("://")
    if (schemeEnd < 0) return null
    val scheme = url.substring(0, schemeEnd).lowercase()
    if (scheme != "http" && scheme != "https") return null
    val rest = url.substring(schemeEnd + 3)
    val authority = rest.takeWhile { it != '/' && it != '?' && it != '#' }.substringAfterLast('@').lowercase()
    if (authority.isEmpty()) return null
    val (host, portText) = if (authority.startsWith("[")) {
        val close = authority.indexOf(']')
        if (close < 0) return null
        val h = authority.substring(0, close + 1)
        val after = authority.substring(close + 1)
        h to after.removePrefix(":").takeIf { after.startsWith(":") }
    } else {
        val colon = authority.lastIndexOf(':')
        if (colon >= 0) authority.substring(0, colon) to authority.substring(colon + 1)
        else authority to null
    }
    if (host.isEmpty()) return null
    val defaultPort = if (scheme == "https") 443 else 80
    val port = if (portText == null) defaultPort else portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
    return "$scheme://$host:$port"
}

/** The control a step is about: the one it names, or the smallest one at the point it gives. */
private fun refOf(step: JsonObject, obs: JsonObject): String? =
    step.text("ref") ?: (step["at"] as? JsonArray)?.let { resolveBoxRef(obs, it) }

private fun isLocalHost(host: String): Boolean {
    val name = host.trim('[', ']').lowercase().trimEnd('.')
    if (name.isEmpty()) return true
    if (':' in name) return isLocalV6(name)
    val number = v4(name)
    if (number != null) return isLocalV4(number)
    // A name without a dot is only known inside a network.
    if ('.' !in name) return true
    return listOf(".localhost", ".local", ".internal", ".home.arpa").any { name.endsWith(it) }
}

/** An IPv4 address in any spelling that browsers accept: 127.0.0.1, 127.1, 2130706433 or 0x7f000001. */
private fun v4(name: String): Long? {
    val parts = name.split('.')
    if (parts.size > 4) return null
    val numbers = parts.map { part ->
        when {
            part.startsWith("0x") -> if (part.length == 2) 0L else part.drop(2).toLongOrNull(16)
            part.length > 1 && part.startsWith("0") -> part.toLongOrNull(8)
            else -> part.toLongOrNull()
        } ?: return null
    }
    if (numbers.any { it < 0 } || numbers.dropLast(1).any { it > 255 }) return null
    // The last number fills all the places that are left.
    val room = 8 * (5 - numbers.size)
    if (numbers.last() >= (1L shl room)) return null
    return numbers.dropLast(1).foldIndexed(numbers.last()) { place, sum, part -> sum + (part shl (24 - 8 * place)) }
}

private fun isLocalV4(address: Long): Boolean {
    fun within(a: Int, b: Int, c: Int, d: Int, bits: Int): Boolean {
        val start = (a.toLong() shl 24) + (b.toLong() shl 16) + (c.toLong() shl 8) + d
        return (address shr (32 - bits)) == (start shr (32 - bits))
    }
    return within(0, 0, 0, 0, 8) || within(10, 0, 0, 0, 8) || within(100, 64, 0, 0, 10) || within(127, 0, 0, 0, 8) ||
        within(169, 254, 0, 0, 16) || within(172, 16, 0, 0, 12) || within(192, 168, 0, 0, 16) || within(224, 0, 0, 0, 3)
}

private fun isLocalV6(name: String): Boolean {
    val plain = name.substringBefore('%')
    val halves = plain.split("::")
    if (halves.size > 2) return true
    // The last part may be written as an IPv4 address.
    fun groups(half: String): List<Int>? = if (half.isEmpty()) emptyList() else half.split(':').flatMap { part ->
        if ('.' in part) v4(part)?.let { listOf((it shr 16).toInt(), (it and 0xffff).toInt()) } ?: return null
        else listOf(part.toIntOrNull(16) ?: return null)
    }
    val front = groups(halves[0]) ?: return true
    val back = if (halves.size == 2) groups(halves[1]) ?: return true else emptyList()
    val gap = 8 - front.size - back.size
    if (gap < 0 || (halves.size == 1 && gap != 0)) return true
    val all = front + List(gap) { 0 } + back
    val last = (all[6].toLong() shl 16) + all[7]
    return when {
        all.take(7).all { it == 0 } && all[7] <= 1 -> true
        all.take(5).all { it == 0 } && all[5] in setOf(0, 0xffff) -> isLocalV4(last)
        all[0] == 0x64 && all[1] == 0xff9b -> isLocalV4(last)
        else -> (all[0] and 0xfe00) == 0xfc00 || (all[0] and 0xffc0) == 0xfe80 || (all[0] and 0xff00) == 0xff00
    }
}

private fun severity(decision: String): Int = when (decision) {
    "denied" -> 5
    "needs_presence" -> 4
    "needs_approval" -> 3
    "stale" -> 2
    "unavailable" -> 1
    else -> 0
}

package peach.agent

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
class HostGuard {
    /** Sites where an ambiguous send (`outcome_unknown`) occurred in this job (section 7). */
    private val unclearSendSites = mutableSetOf<String>()

    /** Specific control/action keys with ambiguous outcomes in this job. */
    private val unclearKeys = mutableSetOf<String>()

    fun reset() {
        unclearSendSites.clear()
        unclearKeys.clear()
    }

    /**
     * Evaluate [proposal] against the host's current [observation], [supportedActions], optional
     * [grant], and [searchRefs] (submit buttons that belong to plain search forms).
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

        if (action == "navigate") {
            val target = proposal.text("url") ?: return GuardDecision("unavailable", "Navigate requires a URL.")
            if (!target.startsWith("https://") && !target.startsWith("http://")) {
                return GuardDecision("denied", "Only http and https URLs may open.")
            }
            if (!allowLocalNetwork && isLocalHost(site(target))) {
                return GuardDecision("denied", "Local network addresses are denied.")
            }
            if (hasAccount && grantOrigins.isNotEmpty() && originOf(target) !in grantOrigins) {
                return GuardDecision("needs_approval", "Leaving granted origins after reading an account page requires approval.")
            }
            return GuardDecision("ready", "ok")
        }

        if (action == "batch") {
            val steps = objects(proposal["steps"])
            if (steps.isEmpty() || steps.size > 20) return GuardDecision("unavailable", "Batch must contain 1 to 20 steps.")
            var strictest: GuardDecision? = null
            for ((idx, step) in steps.withIndex()) {
                val subAction = step.text("action") ?: return GuardDecision("unavailable", "Batch step $idx missing action.")
                if (subAction !in setOf("click", "type", "select", "press")) {
                    return GuardDecision("unavailable", "Batch step $idx action \"$subAction\" is not permitted in a batch.")
                }
                val synthetic = JsonObject(step + ("observation" to JsonPrimitive(obs.text("id") ?: "")))
                val sub = evaluateSingleStep(
                    synthetic, obs, pageSite, allows, grantOrigins, hasAccount, hasSpend, searchRefs,
                )
                if (sub.decision != "ready") {
                    if (strictest == null || severity(sub.decision) > severity(strictest.decision)) {
                        strictest = GuardDecision(sub.decision, "Batch step $idx: ${sub.reason}")
                    }
                }
            }
            return strictest ?: GuardDecision("ready", "ok")
        }

        if (action == "invoke_tool") {
            val toolName = proposal.text("tool") ?: return GuardDecision("unavailable", "invoke_tool requires a tool name.")
            val tool = objects(obs["tools"]).firstOrNull { it.text("name") == toolName }
                ?: return GuardDecision("unavailable", "Tool \"$toolName\" is not offered on this observation.")
            val submits = tool.text("submits") ?: "unsure"
            val toolGrave = grave(toolName) ?: grave(tool.text("description") ?: "")
            if (toolGrave != null) {
                return GuardDecision("needs_presence", "Tool \"$toolName\" is a grave ${toolGrave.name.lowercase()} operation.")
            }
            if (submits != "no" && pageSite in unclearSendSites) {
                return GuardDecision("needs_presence", "An earlier send to $pageSite had an unknown outcome.")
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
            // Enter or Space on a button, a link or a tick box presses it. So it is judged as that click:
            // its name, what it sends and whether the job may send.
            if (sendsForm(key) || key == " " || key.equals("Space", ignoreCase = true)) {
                if (ref != null && findControl(obs, ref)?.text("role") in CLICKED) {
                    return evaluateSingleStep(
                        JsonObject(step - "key" - "modifiers" + ("action" to JsonPrimitive("click"))),
                        obs, pageSite, allows, grantOrigins, hasAccount, hasSpend, searchRefs,
                    )
                }
            }
            if (outsideGrantOrigin) return GuardDecision("needs_approval", "Interacting outside granted origins requires approval.")
            // Enter in a field sends the form the field is in. With no control named nobody knows
            // where the focus is, so that is a send too. A search box is free, as its button is.
            if (sendsForm(key) && !(ref != null && ref in searchRefs)) {
                if (pageSite in unclearSendSites) {
                    return GuardDecision("needs_presence", "Enter may submit to $pageSite after an unclear send.")
                }
                if ("submit" !in allows) {
                    return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "Enter sends a form, which requires a submit grant.")
                }
            }
            return GuardDecision("ready", "ok")
        }

        val ref = step.text("ref") ?: (step["at"] as? JsonArray)?.let { resolveBoxRef(obs, it) }
        val control = ref?.let { findControl(obs, it) }
        if (action in setOf("type", "select", "upload", "download")) {
            if (control == null) return GuardDecision("unavailable", "Control \"${ref ?: ""}\" not found.")
            if (!control.flag("enabled")) return GuardDecision("unavailable", "Control \"$ref\" is disabled.")
        }
        if (action in setOf("click", "hover") && step.text("ref") != null) {
            if (control == null) return GuardDecision("unavailable", "Control \"$ref\" not found.")
            if (!control.flag("enabled")) return GuardDecision("unavailable", "Control \"$ref\" is disabled.")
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
            return GuardDecision("needs_presence", "\"$name\" is a grave ${graveKind.name.lowercase()} action.")
        }
        if (graveKind == Grave.Money) {
            if (!hasSpend) {
                return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "\"$name\" requires a spending grant.")
            }
            return GuardDecision("needs_presence", "Final payment \"$name\" always requires biometric confirmation.")
        }

        if (submits == "yes" && !isSearch) {
            if (pageSite in unclearSendSites) {
                return GuardDecision("needs_presence", "Another send to $pageSite after an unclear send requires confirmation.")
            }
            if ("submit" !in allows) {
                return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "Submitting a form requires a submit grant.")
            }
        }
        if (submits == "unsure" && (hasAccount || hasSpend) && pageSite in unclearSendSites) {
            return GuardDecision("needs_presence", "An unsure click on $pageSite after an unclear send requires confirmation.")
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

        fun checkOne(act: String, ref: String?, toolName: String?, res: String, eff: String) {
            val control = ref?.let { findControl(observation, it) }
            val tool = toolName?.let { n -> objects(observation["tools"]).firstOrNull { it.text("name") == n } }
            val submits = when {
                tool != null -> tool.text("submits") ?: "unsure"
                act == "click" -> control?.text("submits") ?: "unsure"
                else -> "no"
            }
            val sends = submits == "yes" || (submits == "unsure" && maySend)
            val unclear = res == "outcome_unknown" || (res == "applied" && eff == "none" && sends)
            if (unclear) {
                val name = control?.text("name") ?: toolName ?: ""
                unclearKeys += "$pageSite|$act|${control?.text("role") ?: ""}|${oneLine(name, 120)}"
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
                    checkOne(st.text("action") ?: "", st.text("ref"), null, sr.text("result") ?: result, sr.text("effect") ?: effect)
                }
            }
        } else {
            checkOne(action, proposal.text("ref"), proposal.text("tool"), result, effect)
        }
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

/** Whether this key, pressed in a form field, sends the form. */
internal fun sendsForm(key: String): Boolean = key.equals("Enter", ignoreCase = true) || key.equals("NumpadEnter", ignoreCase = true)

/**
 * Whether a host, as [site] gives it, is this machine or the network around it. A name is local
 * only by its ending. An address is read as numbers: "fda.gov" is a name, "[fd00::1]" is not.
 */
internal fun isLocalHost(host: String): Boolean {
    val h = host.trim().lowercase().trimEnd('.')
    if (h.isEmpty()) return true
    if (h.startsWith("[")) {
        val six = h.trim('[', ']').substringBefore('%')
        if (six == "::" || six == "::1") return true
        // An IPv4 address written inside an IPv6 one.
        if (six.startsWith("::ffff:")) return six.removePrefix("::ffff:").let { '.' !in it || isLocalFour(it) }
        val first = six.substringBefore(':').padStart(4, '0')
        return first.startsWith("fc") || first.startsWith("fd") || first.take(3) in setOf("fe8", "fe9", "fea", "feb")
    }
    if (h == "localhost" || h.endsWith(".localhost") || h.endsWith(".local")) return true
    val parts = h.split('.')
    val numeric = parts.all { part -> part.isNotEmpty() && (part.all { it.isDigit() } || (part.startsWith("0x") && part.length > 2 && part.drop(2).all { it.isDigit() || it in 'a'..'f' })) }
    if (!numeric) return false
    // A browser also reads 2130706433, 0x7f000001 and 127.1 as addresses. Only the plain form is judged; the rest is refused.
    if (parts.size != 4 || parts.any { !it.all { c -> c.isDigit() } || (it.length > 1 && it.startsWith("0")) }) return true
    return isLocalFour(h)
}

private fun isLocalFour(address: String): Boolean {
    val n = address.split('.').map { it.toIntOrNull() ?: return true }
    if (n.size != 4 || n.any { it !in 0..255 }) return true
    return n[0] == 0 || n[0] == 10 || n[0] == 127 || (n[0] == 169 && n[1] == 254) || (n[0] == 172 && n[1] in 16..31) ||
        (n[0] == 192 && n[1] == 168) || (n[0] == 100 && n[1] in 64..127)
}

private fun severity(decision: String): Int = when (decision) {
    "denied" -> 5
    "needs_presence" -> 4
    "needs_approval" -> 3
    "stale" -> 2
    "unavailable" -> 1
    else -> 0
}

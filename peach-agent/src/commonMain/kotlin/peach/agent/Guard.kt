package peach.agent

import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** Policy decision returned by [HostGuard], matching section 7 of messages-v2.schema.json. */
@Serializable
data class GuardDecision(val decision: String, val reason: String) {
    fun toJson(): JsonObject = buildJsonObject {
        put("decision", decision)
        put("reason", reason)
    }
}

/**
 * Standalone host-side policy evaluator for one job (spec v2, sections 7, 8, 8a, 16).
 *
 * Every browser host (desktop Chromium/WebKit, Android, iOS) passes every incoming proposal through
 * this guard before executing input, regardless of whether the proposal came from peach-agent or an
 * authorized external agent.
 */
@OptIn(ExperimentalTime::class)
class HostGuard(private val nowInMilliseconds: () -> Long = { Clock.System.now().toEpochMilliseconds() }) {
    private val unclearSendSites = mutableSetOf<String>()
    private val agreedSites = mutableSetOf<String>()
    private val unclearKeys = mutableSetOf<String>()

    fun reset() { unclearSendSites.clear(); unclearKeys.clear(); agreedSites.clear() }
    fun recordApproval(observation: ObservationMessage) { agreedSites += site(observation.url) }
    fun recordApproval(observation: JsonObject) { agreedSites += site(observation.text("url") ?: "") }
    private fun asksFirst(submits: String, pageSite: String, allows: Set<String>, hasAccount: Boolean): Boolean =
        submits == "unsure" && hasAccount && "submit" !in allows && pageSite !in agreedSites

    /** Typed entry point for Kotlin/Android and Swift hosts. */
    fun evaluate(
        proposal: ProposalMessage,
        observation: ObservationMessage?,
        supportedActions: Set<String>,
        grant: GrantMessage? = null,
        searchRefs: Set<String> = emptySet(),
        allowLocalNetwork: Boolean = false,
    ): GuardDecision {
        val action = proposal.action.takeIf { it.isNotEmpty() } ?: return GuardDecision("unavailable", "Proposal has no action.")
        if (action !in supportedActions) return GuardDecision("unavailable", "Host does not support \"$action\".")
        val obs = observation ?: return GuardDecision("stale", "No current observation.")
        if (proposal.observation != obs.id) return GuardDecision("stale", "Observation is stale.")

        val pageSite = site(obs.url)
        val allows = grant?.allows?.toSet().orEmpty()
        val grantOrigins = grant?.origins?.map { it.lowercase().trimEnd('/') }?.toSet().orEmpty()
        val hasAccount = grant?.account == true
        val hasSpend = grant?.spend != null

        if (grant != null) {
            val ends = grant.expires?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }
            if (ends == null || nowInMilliseconds() >= ends) {
                return GuardDecision("needs_approval", "The permission for this job has run out.")
            }
            val wants = needed(action, proposal, obs)
            if (wants.isNotEmpty() && wants.none { it in allows }) {
                return GuardDecision("needs_approval", "This job does not allow \"$action\".")
            }
        }

        return when (action) {
            "navigate" -> evaluateNavigate(proposal.url, allowLocalNetwork, hasAccount, grantOrigins)
            "batch" -> evaluateBatch(proposal.steps, obs, pageSite, allows, grantOrigins, hasAccount, hasSpend, searchRefs)
            "invoke_tool" -> evaluateTool(proposal.tool, obs, pageSite, grant, allows, grantOrigins, hasAccount)
            "read", "scroll", "wait", "back" -> evaluatePassive(action, proposal.ref, obs)
            else -> evaluateStep(
                action, proposal.ref, proposal.at, proposal.key, proposal.fileId,
                obs, pageSite, allows, grantOrigins, hasAccount, hasSpend, searchRefs,
            )
        }
    }

    /** Raw JSON entry point kept for backward compatibility with existing tests and IPC hosts. */
    fun evaluate(
        proposal: JsonObject,
        observation: JsonObject?,
        supportedActions: Set<String>,
        grant: JsonObject? = null,
        searchRefs: Set<String> = emptySet(),
        allowLocalNetwork: Boolean = false,
    ): GuardDecision {
        val typedProposal = ProtocolCodec.decodeProposal(proposal) ?: return GuardDecision("unavailable", "Malformed proposal.")
        val typedGrant = if (grant == null) null else ProtocolCodec.decodeGrant(grant)
            ?: return GuardDecision("needs_approval", "Malformed grant.")
        return evaluate(typedProposal, observation?.let(ProtocolCodec::decodeObservation), supportedActions, typedGrant, searchRefs, allowLocalNetwork)
    }

    private fun evaluateNavigate(url: String?, allowLocalNetwork: Boolean, hasAccount: Boolean, grantOrigins: Set<String>): GuardDecision {
        val target = url ?: return GuardDecision("unavailable", "Navigate requires a URL.")
        address(target, allowLocalNetwork).let { if (it.decision != "ready") return it }
        if (hasAccount && grantOrigins.isNotEmpty() && originOf(target) !in grantOrigins) {
            return GuardDecision("needs_approval", "Leaving granted origins after reading an account page requires approval.")
        }
        return GuardDecision("ready", "ok")
    }

    private fun evaluateBatch(
        steps: List<BatchStep>?, obs: ObservationMessage, pageSite: String, allows: Set<String>,
        grantOrigins: Set<String>, hasAccount: Boolean, hasSpend: Boolean, searchRefs: Set<String>,
    ): GuardDecision {
        if (steps.isNullOrEmpty() || steps.size > 20) return GuardDecision("unavailable", "Batch must contain 1 to 20 steps.")
        var strictest: GuardDecision? = null
        val forThePerson = mutableListOf<Int>()
        for ((idx, step) in steps.withIndex()) {
            val subAction = step.action.takeIf { it.isNotEmpty() } ?: return GuardDecision("unavailable", "Batch step $idx missing action.")
            if (subAction !in BATCH_ACTIONS) return GuardDecision("unavailable", "Batch step $idx action \"$subAction\" is not permitted in a batch.")
            val sub = evaluateStep(subAction, step.ref, step.at, step.key, null, obs, pageSite, allows, grantOrigins, hasAccount, hasSpend, searchRefs)
            if (sub.decision == "needs_presence" || sub.decision == "needs_approval") forThePerson += idx
            val resolvedRef = step.ref ?: resolveBoxRef(obs.boxes, step.at)
            if (sending(subAction, step.key, resolvedRef?.let { obs.findElement(it) }, resolvedRef, searchRefs, allows, hasAccount, hasSpend) && idx != steps.lastIndex) {
                return GuardDecision("unavailable", "Batch step $idx sends a form, so it has to be the last one.")
            }
            if (sub.decision != "ready" && (strictest == null || severity(sub.decision) > severity(strictest.decision))) {
                strictest = GuardDecision(sub.decision, "Batch step $idx: ${sub.reason}")
            }
        }
        if (forThePerson.size > 1) {
            return GuardDecision("unavailable", "Batch steps ${forThePerson.joinToString(" and ")} each need the person. Propose them one at a time.")
        }
        return strictest ?: GuardDecision("ready", "ok")
    }

    private fun evaluateTool(
        toolName: String?, obs: ObservationMessage, pageSite: String, grant: GrantMessage?,
        allows: Set<String>, grantOrigins: Set<String>, hasAccount: Boolean,
    ): GuardDecision {
        val name = toolName?.takeIf { it.isNotEmpty() } ?: return GuardDecision("unavailable", "invoke_tool requires a tool name.")
        val tool = obs.findTool(name) ?: return GuardDecision("unavailable", "Tool \"$name\" is not offered on this observation.")
        val submits = toolSubmits(tool)
        if (grantOrigins.isNotEmpty() && originOf(obs.url) !in grantOrigins) {
            return GuardDecision("needs_approval", "Calling a tool outside granted origins requires approval.")
        }
        (grave(name) ?: grave(tool.description))?.let {
            return GuardDecision("needs_presence", "Tool \"$name\" is a grave ${it.name.lowercase()} operation.")
        }
        if (submits != "no" && pageSite in unclearSendSites) return GuardDecision("needs_presence", "An earlier send to $pageSite had an unknown outcome.")
        if (asksFirst(submits, pageSite, allows, hasAccount)) return GuardDecision("needs_approval", "Tool \"$name\" may send something from the person's account.")
        if (submits == "yes" && "submit" !in allows) {
            return GuardDecision(if (grant == null) "denied" else "needs_approval", "Tool \"$name\" submits data outside the job grant.")
        }
        return GuardDecision("ready", "ok")
    }

    private fun evaluatePassive(action: String, ref: String?, obs: ObservationMessage): GuardDecision {
        if (action == "read") {
            val id = ref ?: return GuardDecision("unavailable", "read requires a ref.")
            if (obs.findElement(id) == null && obs.findText(id) == null) return GuardDecision("unavailable", "Ref \"$id\" does not exist on this observation.")
        }
        return GuardDecision("ready", "ok")
    }

    private fun evaluateStep(
        action: String, ref: String?, at: List<Double>?, key: String?, fileId: String?,
        obs: ObservationMessage, pageSite: String, allows: Set<String>, grantOrigins: Set<String>,
        hasAccount: Boolean, hasSpend: Boolean, searchRefs: Set<String>,
    ): GuardDecision {
        val outsideGrantOrigin = grantOrigins.isNotEmpty() && originOf(obs.url) !in grantOrigins
        if (action == "press") {
            val pressedKey = key?.takeIf { it.isNotEmpty() } ?: return GuardDecision("unavailable", "press requires a key.")
            val control = ref?.let { r ->
                val found = obs.findElement(r) ?: return GuardDecision("unavailable", "Control \"$r\" not found.")
                if (!found.enabled) return GuardDecision("unavailable", "Control \"$r\" is disabled.")
                if (found.isSecret) return GuardDecision("denied", "Never press keys into a secret field.")
                found
            }
            if (outsideGrantOrigin) return GuardDecision("needs_approval", "Interacting outside granted origins requires approval.")
            if (!presses(action, pressedKey)) return GuardDecision("ready", "ok")
            if (control != null && control.role !in WRITTEN_IN_ROLES) {
                return evaluateStep("click", ref, null, null, null, obs, pageSite, allows, grantOrigins, hasAccount, hasSpend, searchRefs)
            }
            if (maySubmit(action, pressedKey, control) == "no" || ref in searchRefs) return GuardDecision("ready", "ok")
            if (pageSite in unclearSendSites) return GuardDecision("needs_presence", "\"$pressedKey\" may submit to $pageSite after an unclear send.")
            if ("submit" !in allows) return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "\"$pressedKey\" may send a form, and this job does not allow that.")
            return GuardDecision("ready", "ok")
        }

        val resolvedRef = ref ?: resolveBoxRef(obs.boxes, at)
        val control = resolvedRef?.let { obs.findElement(it) }
        if (action in TARGETED_ACTIONS || (action in POINTER_ACTIONS && ref != null)) {
            if (control == null) return GuardDecision("unavailable", "Control \"${resolvedRef ?: ""}\" not found.")
            if (!control.enabled) return GuardDecision("unavailable", "Control \"$resolvedRef\" is disabled.")
        }
        if (action == "click" && ref == null) {
            if (at == null || at.size != 2) return GuardDecision("unavailable", "click needs a control or a point.")
            if (control == null && (hasAccount || hasSpend)) return GuardDecision("needs_presence", "Nothing known is at that point, so only the person can confirm it.")
        }
        if (action == "type") {
            if (control?.isSecret == true) return GuardDecision("denied", "Typing into password/card/OTP fields is forbidden.")
            if (outsideGrantOrigin) return GuardDecision("needs_approval", "Typing outside granted origins requires approval.")
            return GuardDecision("ready", "ok")
        }
        if (action == "upload") {
            if ("upload" !in allows) return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "Upload is not allowed by grant.")
            return if (fileId.isNullOrEmpty()) GuardDecision("unavailable", "upload requires an opaque file_id.") else GuardDecision("ready", "ok")
        }
        if (action == "download") {
            return if ("download" !in allows) GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "Download is not allowed by grant.") else GuardDecision("ready", "ok")
        }
        if (action == "hover") return GuardDecision("ready", "ok")

        val name = control?.name ?: ""
        val submits = control?.submits ?: if (action == "click") "unsure" else "no"
        val isSearch = resolvedRef != null && resolvedRef in searchRefs
        if (actionSafetyKey(pageSite, action, control?.role, name) in unclearKeys) {
            return GuardDecision("needs_presence", "This step had an unknown outcome and cannot be repeated without confirmation.")
        }
        when (if (name.isNotEmpty()) grave(name) else null) {
            Grave.Account, Grave.Access -> return GuardDecision("needs_presence", "\"$name\" may be hard to take back, so only the person can confirm it.")
            Grave.Money -> return if (!hasSpend) GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "\"$name\" may cost money, and this job does not allow that.")
                else GuardDecision("needs_presence", "Final payment \"$name\" always requires biometric confirmation.")
            null -> Unit
        }
        if (submits == "yes" && !isSearch) {
            if (pageSite in unclearSendSites) return GuardDecision("needs_presence", "Another send to $pageSite after an unclear send requires confirmation.")
            if ("submit" !in allows) return GuardDecision(if (allows.isEmpty()) "denied" else "needs_approval", "It sends a form, and this job does not allow that.")
        }
        if (submits == "unsure" && pageSite in unclearSendSites) return GuardDecision("needs_presence", "An unsure click on $pageSite after an unclear send requires confirmation.")
        if (asksFirst(submits, pageSite, allows, hasAccount)) return GuardDecision("needs_approval", "\"$name\" may send something from the person's account.")
        if (outsideGrantOrigin && (action == "select" || submits != "no")) return GuardDecision("needs_approval", "Interacting outside granted origins requires approval.")
        return GuardDecision("ready", "ok")
    }

    /** Record the receipt of an executed proposal so ambiguous sends gate subsequent submits. */
    fun recordReceipt(proposal: ProposalMessage, observation: ObservationMessage, receipt: ReceiptMessage, grant: GrantMessage? = null) {
        val result = receipt.result.takeIf { it.isNotEmpty() } ?: return
        val pageSite = site(observation.url)
        val maySend = grant?.account == true || grant?.spend != null || "submit" in grant?.allows.orEmpty()

        fun checkOne(act: String, ref: String?, toolName: String?, res: String, eff: String, pressed: String? = null) {
            val control = ref?.let { observation.findElement(it) }
            val tool = toolName?.let { observation.findTool(it) }
            val submits = if (tool != null) toolSubmits(tool) else maySubmit(act, pressed, control)
            val sends = submits == "yes" || (submits == "unsure" && maySend)
            if (res == "outcome_unknown" || (res == "applied" && eff == "none" && sends)) {
                val how = if (act == "press" && presses(act, pressed)) "click" else act
                unclearKeys += actionSafetyKey(pageSite, how, control?.role, control?.name ?: toolName ?: "")
                if (sends || res == "outcome_unknown") unclearSendSites += pageSite
            }
        }

        if (proposal.action == "batch") {
            val steps = proposal.steps.orEmpty()
            val stepReceipts = receipt.steps.orEmpty()
            if (stepReceipts.isEmpty()) {
                if (result == "outcome_unknown") unclearSendSites += pageSite
            } else {
                for (sr in stepReceipts) {
                    val st = steps.getOrNull(sr.index) ?: continue
                    checkOne(st.action, st.ref ?: resolveBoxRef(observation.boxes, st.at), null, sr.result.ifEmpty { result }, sr.effect, st.key)
                }
            }
        } else {
            checkOne(proposal.action, proposal.ref ?: resolveBoxRef(observation.boxes, proposal.at), proposal.tool, result, receipt.effect, proposal.key)
        }
    }

    fun recordReceipt(proposal: JsonObject, observation: JsonObject, receipt: JsonObject, grant: JsonObject? = null) {
        val p = ProtocolCodec.decodeProposal(proposal) ?: return
        val o = ProtocolCodec.decodeObservation(observation) ?: return
        val r = ProtocolCodec.decodeReceipt(receipt) ?: return
        recordReceipt(p, o, r, grant?.let { ProtocolCodec.decodeGrant(it) })
    }

    fun recordUserAction(event: UserActionMessage, observation: ObservationMessage) {
        if (event.submitted != true && event.action != "submit") return
        val name = event.name?.takeIf { it.isNotEmpty() } ?: return
        unclearKeys += actionSafetyKey(site(observation.url), "click", event.role, name)
    }

    fun recordUserAction(event: JsonObject, observation: JsonObject) {
        val u = ProtocolCodec.decodeUserAction(event) ?: return
        val o = ProtocolCodec.decodeObservation(observation) ?: return
        recordUserAction(u, o)
    }

    fun address(url: String, allowLocalNetwork: Boolean = false): GuardDecision = when {
        !isHttpUrl(url) -> GuardDecision("denied", "Only http and https URLs may open.")
        !allowLocalNetwork && isLocalHost(site(url)) -> GuardDecision("denied", "Local network addresses are denied.")
        else -> GuardDecision("ready", "ok")
    }

    fun evaluateJson(
        proposalJson: String, observationJson: String?, supportedActions: Set<String>,
        grantJson: String? = null, searchRefs: Set<String> = emptySet(), allowLocalNetwork: Boolean = false,
    ): String {
        val proposal = parseObj(proposalJson) ?: return GuardDecision("unavailable", "Malformed proposal JSON.").toJson().toString()
        val grant = if (grantJson == null) null else parseObj(grantJson)
            ?: return GuardDecision("needs_approval", "Malformed grant JSON.").toJson().toString()
        return evaluate(proposal, observationJson?.let(::parseObj), supportedActions, grant, searchRefs, allowLocalNetwork).toJson().toString()
    }

    private fun needed(action: String, proposal: ProposalMessage, obs: ObservationMessage): Set<String> = when (action) {
        "click", "type", "select", "press", "batch" -> setOf("interact")
        "hover" -> setOf("read", "interact")
        "navigate", "back" -> setOf("navigate")
        "invoke_tool" -> if (proposal.tool?.let { obs.findTool(it) }?.let(::toolSubmits) == "no") setOf("read", "interact") else setOf("interact")
        else -> emptySet()
    }

    private fun sending(
        action: String, key: String?, control: ElementItem?, ref: String?, searchRefs: Set<String>,
        allows: Set<String>, hasAccount: Boolean, hasSpend: Boolean,
    ): Boolean {
        val submits = maySubmit(action, key, control)
        return (submits == "yes" && ref !in searchRefs) || (submits == "unsure" && (hasAccount || hasSpend || "submit" in allows))
    }

    companion object {
        private val BATCH_ACTIONS = setOf("click", "type", "select", "press")
        private val TARGETED_ACTIONS = setOf("type", "select", "upload", "download")
        private val POINTER_ACTIONS = setOf("click", "hover")
        private val WRITTEN_URL = Regex("""https?://(?:\[[0-9a-fA-F:.]+\]|[^\s"'<>)\]]+)[^\s"'<>)\]]*""", RegexOption.IGNORE_CASE)

        /** True only when [url]'s exact normalized origin appears as an explicit web address token in [written]. */
        fun isNamedIn(url: String, written: String): Boolean {
            val target = normalizedOrigin(url) ?: return false
            return WRITTEN_URL.findAll(written).any { match ->
                normalizedOrigin(match.value.trimEnd('.', ',', ';', ':', '!', '?')) == target
            }
        }
    }
}

private fun parseObj(raw: String): JsonObject? = try { Json.parseToJsonElement(raw).jsonObject } catch (_: IllegalArgumentException) { null }

private fun severity(decision: String): Int = when (decision) {
    "denied" -> 5; "needs_presence" -> 4; "needs_approval" -> 3; "stale" -> 2; "unavailable" -> 1; else -> 0
}

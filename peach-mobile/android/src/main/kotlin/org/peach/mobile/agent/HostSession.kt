package org.peach.mobile.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import org.peach.mobile.browser.BrowserSurface
import org.peach.mobile.browser.PageGoneException
import org.peach.mobile.browser.SurfaceLook
import peach.agent.*

data class PendingGate(
    val proposal: ProposalMessage,
    val look: SurfaceLook,
    val decision: String,
    val reason: String,
    val description: String,
)

sealed interface SessionUpdate {
    data class Step(val text: String) : SessionUpdate
    data class Status(val state: String, val reason: String?) : SessionUpdate
    data class Ask(val questionId: String, val text: String, val wants: String?) : SessionUpdate
    data class GateRequested(val gate: PendingGate) : SessionUpdate
    data class ControlChanged(val control: ControlMessage) : SessionUpdate
    data class Finished(val message: FinishedMessage, val sources: List<String>) : SessionUpdate
    data class Failed(val text: String) : SessionUpdate
}

/**
 * Android host session orchestrating frozen [PeachHostBridge] + [BrowserSurface] + [ModelRouter].
 * Fixes all 4 audited PR #11 bugs: required `control.reason`, exact-origin SSRF via `HostGuard.isNamedIn`,
 * `sent && PageGoneException` -> `outcome_unknown`, and pausable wall-clock task timer.
 */
class HostSession(
    private val taskText: String,
    private val router: ModelRouter,
    private val scope: CoroutineScope,
    private val openSurface: (signedOut: Boolean, mayOpen: (String) -> Boolean) -> BrowserSurface,
    private val onUpdate: (SessionUpdate) -> Unit,
    existingSurface: BrowserSurface? = null,
    initialGrant: GrantMessage? = null,
    private val hostTools: List<ToolSpec> = defaultHostTools(),
    private val maxSteps: Int = 15,
    private val maxMinutes: Double = 30.0,
    private val presenceMode: String = "biometric",
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val sleepMs: suspend (Long) -> Unit = { delay(it) },
    private val modelDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val effectPollMs: Long = 150L,
    private val observeRetryMs: Long = 400L,
) {
    val bridge = PeachHostBridge(limit = 6000, modelLooks = false)
    val deadlineTimer = PausableDeadlineTimer((maxMinutes * 60_000.0).toLong().coerceAtLeast(1L), nowMs, sleepMs)

    var surface: BrowserSurface? = existingSurface; private set
    var personHolds: Boolean = false; private set
    var pendingGate: PendingGate? = null; private set
    var finished: Boolean = false; private set

    private val taskId = "k-1"
    private val jobs = mutableListOf<Job>()
    private val observationUrls = mutableMapOf<String, String>()
    private var lastLook: SurfaceLook? = null
    private var lookCounter = 0
    private var grant: GrantMessage? = initialGrant

    fun start() {
        bridge.configureHost(HostCapabilities(
            host = "peach-mobile, Android WebView", actions = SUPPORTED_ACTIONS, background = true,
            handoff = "live", get = true, parallelGet = 3, scan = "none", picture = false,
            adaptation = false, presence = presenceMode, passkeys = false,
            helper = router.remote != null && router.consent.granted, status = true, follow = false,
        ))
        grant?.let(bridge::applyGrant)
        surface?.let { it.onUserTouch = { takeControl("input") }; it.onMayOpen = ::mayOpen }
        launchWork { deadlineTimer.awaitExpiration(); if (!finished) processOutputs(bridge.stopTask(taskId, "limit")) }
        processOutputs(bridge.startTask(taskId, taskText, surface?.surfaceId, maxSteps, maxMinutes))
    }

    fun applyGrant(newGrant: GrantMessage) { grant = newGrant; bridge.applyGrant(newGrant) }
    fun stop() { if (!finished) processOutputs(bridge.stopTask(taskId, "person")) }
    fun reply(questionId: String, answer: String, text: String? = null) { if (!finished) processOutputs(bridge.submitReply(questionId, answer, text)) }

    fun takeControl(reason: String = "person") {
        val active = surface ?: return
        if (finished || personHolds) return
        personHolds = true; lastLook = null; syncClockPause()
        onUpdate(SessionUpdate.ControlChanged(ControlMessage(active.surfaceId, "user", reason)))
        processOutputs(bridge.submitControl(active.surfaceId, "user", reason))
    }

    /** PR #11 Bug 1 fix: emits typed [ControlMessage] with required `reason = "person"`. */
    fun giveBack() {
        val active = surface ?: return
        if (finished || !personHolds) return
        personHolds = false
        onUpdate(SessionUpdate.ControlChanged(ControlMessage(active.surfaceId, "agent", "person")))
        processOutputs(bridge.submitHandoff(active.surfaceId, "agent", "live"))
        processOutputs(bridge.submitControl(active.surfaceId, "agent", "person"))
    }

    fun approveGate(presenceVerified: Boolean) {
        val gate = pendingGate ?: return
        pendingGate = null
        if (gate.decision == "needs_presence" && !presenceVerified) {
            processOutputs(bridge.submitDecision(gate.proposal.id, "denied"))
            return
        }
        if (gate.decision == "needs_approval") bridge.recordSiteApproval()
        launchWork { executeProposal(gate.proposal, gate.look, if (presenceVerified) presenceMode else null) }
    }

    fun denyGate() {
        val gate = pendingGate ?: return
        pendingGate = null
        processOutputs(bridge.submitDecision(gate.proposal.id, "denied"))
    }

    fun encodeCheckpoint(): String = bridge.encodeCheckpoint()

    fun restoreCheckpoint(json: String): Boolean = bridge.restoreCheckpoint(json).also { ok ->
        if (ok) { grant?.let(bridge::applyGrant); syncClockPause() }
    }

    /** PR #11 Bug 2 fix: exact-origin local-network check via [HostGuard.isNamedIn]. */
    fun mayOpen(url: String): Boolean =
        bridge.guardAddress(url, allowLocalNetwork = bridge.isLocalOriginNamedIn(url)).decision == "ready"

    fun end() {
        finished = true; deadlineTimer.pause()
        val active = jobs.toList(); jobs.clear(); active.forEach { it.cancel() }
    }

    private fun syncClockPause() = deadlineTimer.setPaused(personHolds || bridge.phase in PAUSED_PHASES)

    private fun processOutputs(outputs: List<BridgeOutput>) {
        syncClockPause()
        if (finished) return
        for (out in outputs) when {
            out.open != null -> launchWork { handleOpen(out.open!!) }
            out.observe != null -> launchWork { handleObserve(out.observe!!.surface) }
            out.proposal != null -> launchWork { handleProposal(out.proposal!!) }
            out.get != null -> launchWork { handleGet(out.get!!) }
            out.askModel != null -> launchWork {
                val req = bridge.currentModelRequest() ?: return@launchWork
                val origin = lastLook?.observation?.url?.let(::originOfUrl).orEmpty()
                val ctx = RouteContext(bridge.engine.lastRoute.reason, bridge.routerState, origin, grant?.account == true)
                when (val res = withContext(modelDispatcher) { router.route(req, ctx) }) {
                    is ModelResult.Success -> if (!finished && !personHolds) processOutputs(bridge.submitModelAnswer(req.observationId, res.response.text))
                    is ModelResult.Failure -> if (!finished && !personHolds) { end(); onUpdate(SessionUpdate.Failed("${res.code.name.lowercase()}: ${res.reason}")) }
                }
            }
            out.ask != null -> { syncClockPause(); out.ask!!.let { onUpdate(SessionUpdate.Ask(it.id, it.text, it.wants)) } }
            out.status != null -> out.status!!.let { onUpdate(SessionUpdate.Status(it.state, it.reason)) }
            out.say != null -> onUpdate(SessionUpdate.Step(out.say!!.text))
            out.error != null -> { end(); onUpdate(SessionUpdate.Failed(out.error!!.text)) }
            out.finished != null -> {
                val fin = out.finished!!
                val urls = fin.from.orEmpty().mapNotNull { observationUrls[it] }.distinct()
                end(); onUpdate(SessionUpdate.Finished(fin, urls))
            }
        }
        syncClockPause()
    }

    private suspend fun handleOpen(msg: OpenMessage) {
        if (surface != null) { processOutputs(bridge.submitDecision(msg.id, "unavailable")); return }
        if (!mayOpen(msg.url)) {
            onUpdate(SessionUpdate.Step("${msg.url} blocked by host guard."))
            processOutputs(bridge.submitDecision(msg.id, "denied")); return
        }
        processOutputs(bridge.submitDecision(msg.id, "ready"))
        val made = openSurface(false, ::mayOpen).apply { onUserTouch = { takeControl("input") }; onMayOpen = ::mayOpen }
        surface = made
        val err = made.open(msg.url)
        if (err != null) {
            onUpdate(SessionUpdate.Step("${msg.url} failed: $err"))
            processOutputs(bridge.submitReceipt(null, ReceiptMessage(msg.id, "failed", "none"))); return
        }
        bridge.onEventJson("""{"type":"surface","surface":"${made.surfaceId}","owner":"agent","visible":true}""")
        processOutputs(bridge.submitReceipt(null, ReceiptMessage(msg.id, "applied", "navigated")))
    }

    private suspend fun handleObserve(targetSurface: String) {
        val active = surface ?: return
        if (active.surfaceId != targetSurface) return
        val obsId = "o-${++lookCounter}"
        val look = collectWithRetry(active, obsId)
        if (personHolds || finished) return
        lastLook = look; observationUrls[obsId] = look.observation.url
        processOutputs(bridge.submitObservation(look.observation))
    }

    private suspend fun collectWithRetry(active: BrowserSurface, obsId: String): SurfaceLook {
        for (attempt in 1..5) {
            try { return active.collectObservation(obsId, hostTools) } catch (gone: PageGoneException) {
                if (attempt == 5) throw gone; sleepMs(observeRetryMs)
            }
        }
        throw PageGoneException("Observation failed.")
    }

    private suspend fun handleProposal(proposal: ProposalMessage) {
        val active = surface; val look = lastLook
        if (active == null || look == null || personHolds || proposal.observation != look.observation.id) {
            processOutputs(bridge.submitDecision(proposal.id, "stale")); return
        }
        val allowLocal = proposal.url != null && bridge.isLocalOriginNamedIn(proposal.url!!)
        val decision = bridge.guardProposal(proposal, look.searchRefs, allowLocalNetwork = allowLocal)
        val desc = describeProposal(proposal, look)
        if (decision.decision == "needs_approval" || decision.decision == "needs_presence") {
            if (decision.decision == "needs_presence" && presenceMode == "none") {
                onUpdate(SessionUpdate.Step("$desc denied: ${decision.reason}"))
                processOutputs(bridge.submitDecision(proposal.id, "denied")); return
            }
            val gate = PendingGate(proposal, look, decision.decision, decision.reason, desc)
            pendingGate = gate
            processOutputs(bridge.submitDecision(proposal.id, decision.decision))
            onUpdate(SessionUpdate.GateRequested(gate)); return
        }
        if (decision.decision != "ready") {
            onUpdate(SessionUpdate.Step("$desc: ${decision.reason}"))
            processOutputs(bridge.submitDecision(proposal.id, decision.decision)); return
        }
        if (proposal.action == "back" && !active.canGoBack) { processOutputs(bridge.submitDecision(proposal.id, "unavailable")); return }
        processOutputs(bridge.submitDecision(proposal.id, "ready"))
        executeProposal(proposal, look, null)
    }

    private suspend fun executeProposal(proposal: ProposalMessage, look: SurfaceLook, presence: String?) {
        val active = surface ?: return
        lastLook = null
        if (proposal.action == "read") {
            val ref = proposal.ref.orEmpty()
            val out = look.observation.findText(ref)?.text ?: look.observation.findElement(ref)?.name ?: ""
            processOutputs(bridge.submitReceipt(proposal, ReceiptMessage(proposal.id, "applied", "none", output = out, presence = presence))); return
        }
        if (proposal.action == "invoke_tool") {
            val tool = proposal.tool?.let { look.observation.findTool(it) }
            val receipt = when {
                tool == null -> ReceiptMessage(proposal.id, "failed", "none")
                tool.source == "host" -> ReceiptMessage(proposal.id, "applied", "none", output = runHostTool(tool.name, look), presence = presence)
                else -> runCatching {
                    ReceiptMessage(proposal.id, "applied", "changed", output = active.invokeSiteTool(tool.name, (proposal.arguments ?: JsonObject(emptyMap())).toString()), presence = presence)
                }.getOrElse { ReceiptMessage(proposal.id, "outcome_unknown", "none", presence = presence) }
            }
            onUpdate(SessionUpdate.Step("tool ${proposal.tool}: ${receipt.result}"))
            processOutputs(bridge.submitReceipt(proposal, receipt)); return
        }
        val parts = if (proposal.action == "batch") proposal.steps.orEmpty()
        else listOf(BatchStep(proposal.action, proposal.ref, proposal.at, proposal.text, proposal.clear, proposal.option, proposal.key, proposal.modifiers))
        val results = mutableListOf<StepResult>()
        for (part in parts) {
            val res = if (personHolds) StepResult("interrupted", "none") else executeStep(active, look, part, proposal)
            results += res
            if (res.result != "applied" || res.effect == "navigated") break
        }
        if (finished) return
        val last = results.lastOrNull() ?: StepResult("failed", "none")
        val overall = when {
            results.size == parts.size && results.all { it.result == "applied" } -> "applied"
            results.any { it.result == "outcome_unknown" } -> "outcome_unknown"
            last.result == "applied" -> "failed"
            else -> last.result
        }
        val stepReceipts = if (proposal.action == "batch") results.mapIndexed { i, r -> StepReceipt(i, r.result, r.effect, r.matches) } else null
        val receipt = ReceiptMessage(proposal.id, overall, last.effect, matches = if (proposal.action != "batch") last.matches else null, presence = presence, steps = stepReceipts)
        onUpdate(SessionUpdate.Step("${describeProposal(proposal, look)}: $overall"))
        processOutputs(bridge.submitReceipt(proposal, receipt))
    }

    private data class StepResult(val result: String, val effect: String, val matches: Boolean? = null, val why: String? = null)

    /** PR #11 Bug 3 fix: `sent && PageGoneException` emits `outcome_unknown`, never falls through to `applied`. */
    private suspend fun executeStep(active: BrowserSurface, look: SurfaceLook, step: BatchStep, proposal: ProposalMessage): StepResult {
        var sent = false; var matches: Boolean? = null
        try {
            val obsId = look.observation.id
            val spot = step.ref?.let { active.locate(obsId, it) }
            if (spot?.gone != null) return StepResult("failed", "none", why = spot.gone)
            active.startWatch()
            when (step.action) {
                "click" -> { sent = true; active.tap(spot!!.x, spot.y, look.width) }
                "type" -> {
                    active.focusControl(obsId, step.ref!!)
                    sent = true; active.tap(spot!!.x, spot.y, look.width); sleepMs(200)
                    val wanted = step.text.orEmpty()
                    if (!active.typeText(wanted, step.clear == true)) return StepResult("failed", "none", why = "field took no text")
                    sleepMs(100)
                    matches = active.readFieldValue(obsId, step.ref!!)?.let { if (step.clear == true) it == wanted else wanted in it }
                }
                "select" -> {
                    sent = true; matches = active.selectOption(obsId, step.ref!!, step.option.orEmpty())
                    if (matches != true) return StepResult("failed", "none", matches = false, why = "option unavailable")
                }
                "press" -> {
                    if (step.ref != null) { active.focusControl(obsId, step.ref!!); sleepMs(80) }
                    sent = true; if (!active.pressKey(step.key.orEmpty())) return StepResult("failed", "none", why = "unsupported key")
                }
                "scroll" -> active.swipe(proposal.by != "-page", look.width, look.height)
                "navigate" -> {
                    sent = true; val err = active.open(proposal.url.orEmpty())
                    return if (err == null) StepResult("applied", "navigated") else StepResult("failed", "none", why = err)
                }
                "back" -> { sent = true; active.goBack() }
                "wait" -> proposal.waitFor?.content?.toLongOrNull()?.let { sleepMs(it.coerceIn(0L, 10_000L)) } ?: active.waitForLoad(10_000L)
                else -> return StepResult("failed", "none", why = "unsupported action")
            }
        } catch (gone: PageGoneException) {
            return if (sent) StepResult("outcome_unknown", "none", why = gone.message) else StepResult("failed", "none", why = "the page had changed")
        }
        return StepResult("applied", observeEffect(active, step.action), matches)
    }

    private suspend fun observeEffect(active: BrowserSurface, action: String): String {
        val started = nowMs(); var state = active.readWatch()
        while (nowMs() - started < 4_000L) {
            sleepMs(effectPollMs)
            state = try { active.readWatch() } catch (_: PageGoneException) { null }
            if (state == null || state.elsewhere) { active.waitForLoad(); return "navigated" }
            if (nowMs() - started > 600L && state.quietMs > 350.0 && state.ready == "complete" && active.progress == 100) break
        }
        return when {
            state == null -> "none"; action == "scroll" && state.moved -> "scrolled"
            state.changes > 0 -> "changed"; state.moved -> "scrolled"; else -> "none"
        }
    }

    private suspend fun handleGet(msg: GetMessage) {
        val active = surface
        val url = if (msg.ref != null && active != null && msg.observation == lastLook?.observation?.id) active.resolveLink(msg.observation!!, msg.ref!!) else msg.url
        if (url == null) { processOutputs(bridge.submitGetResult(GetResultMessage(msg.id, active?.currentUrl ?: "https://unknown.invalid/", "failed"))); return }
        if (!mayOpen(url)) { processOutputs(bridge.submitGetResult(GetResultMessage(msg.id, url, "denied"))); return }
        val other = openSurface(true, ::mayOpen)
        try {
            if (other.open(url) != null) { processOutputs(bridge.submitGetResult(GetResultMessage(msg.id, url, "failed"))); return }
            val look = collectWithRetry(other, "g-${msg.id}")
            val outcome = when (val k = look.observation.barrier.kind) { "none" -> "usable"; "missing" -> "failed"; else -> k }
            val body = look.observation.text.joinToString("\n") { it.text }.take(8000).takeIf { outcome == "usable" && it.isNotBlank() }
            processOutputs(bridge.submitGetResult(GetResultMessage(msg.id, look.observation.url, outcome, title = look.observation.title.take(500), text = body)))
        } catch (_: PageGoneException) {
            processOutputs(bridge.submitGetResult(GetResultMessage(msg.id, url, "failed")))
        } finally { other.close() }
    }

    private fun runHostTool(name: String, look: SurfaceLook): String = if (name != "read_page_summary") "{}" else
        "Title: ${look.observation.title}\nHeadings: ${look.observation.text.filter { it.role == "heading" }.joinToString(" | ") { it.text }}\n" +
            "Prices: ${look.observation.text.map { it.text }.filter { "$" in it }.joinToString(" | ")}"

    private fun originOfUrl(url: String): String = runCatching {
        val u = java.net.URI(url); val sc = u.scheme?.lowercase() ?: return@runCatching ""; val h = u.host?.lowercase() ?: return@runCatching ""
        val p = if (u.port > 0 && !((sc == "http" && u.port == 80) || (sc == "https" && u.port == 443))) ":${u.port}" else ""
        "$sc://$h$p"
    }.getOrDefault("")

    private fun describeProposal(p: ProposalMessage, look: SurfaceLook): String =
        p.ref?.let { look.observation.findElement(it)?.name }?.let { "${p.action} \"$it\"" } ?: p.url?.let { "${p.action} $it" } ?: p.tool?.let { "${p.action} $it" } ?: p.action

    private fun launchWork(block: suspend () -> Unit) {
        jobs += scope.launch {
            try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) {
                if (!finished) { end(); onUpdate(SessionUpdate.Failed(e.message ?: e.toString())) }
            }
        }
        jobs.removeAll { it.isCompleted }
    }

    companion object {
        val SUPPORTED_ACTIONS = listOf("read", "click", "type", "select", "press", "batch", "scroll", "navigate", "back", "wait", "invoke_tool")
        private val PAUSED_PHASES = setOf(AgentPhase.AWAITING_PERSON, AgentPhase.AWAITING_APPROVAL, AgentPhase.AWAITING_PRESENCE)
        fun defaultHostTools(): List<ToolSpec> = listOf(ToolSpec("read_page_summary", "Read structured headings and prices from the current page", submits = "no", source = "host"))
    }
}

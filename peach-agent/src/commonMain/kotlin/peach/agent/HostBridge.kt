package peach.agent

import kotlinx.serialization.Serializable

/** Swift- and Android-friendly host capability descriptor (no default-parameter loss across ObjC/Swift). */
@Serializable
data class HostCapabilities(
    val host: String,
    val actions: List<String>,
    val background: Boolean,
    val handoff: String,
    val get: Boolean,
    val parallelGet: Int,
    val scan: String,
    val picture: Boolean,
    val adaptation: Boolean,
    val presence: String,
    val passkeys: Boolean,
    val helper: Boolean,
    val status: Boolean,
    val follow: Boolean,
) {
    fun toHelloMessage(): HelloMessage = HelloMessage(
        spec = 2, host = host, actions = actions, background = background, handoff = handoff,
        get = get, parallelGet = parallelGet.coerceIn(1, 16), scan = scan, helper = helper,
        status = status, follow = follow, picture = picture, adaptation = adaptation,
        presence = presence, passkeys = passkeys,
    )
}

/**
 * Typed output envelope emitted by [PeachHostBridge] so Swift and Kotlin hosts inspect outgoing
 * messages without manual JSON parsing or unsafe casts.
 */
data class BridgeOutput(
    val kind: String,
    val message: PeachMessage,
    val json: String,
) {
    val observe: ObserveMessage? get() = message as? ObserveMessage
    val proposal: ProposalMessage? get() = message as? ProposalMessage
    val ask: AskMessage? get() = message as? AskMessage
    val askModel: AskModelMessage? get() = message as? AskModelMessage
    val finished: FinishedMessage? get() = message as? FinishedMessage
    val status: StatusMessage? get() = message as? StatusMessage
    val get: GetMessage? get() = message as? GetMessage
    val open: OpenMessage? get() = message as? OpenMessage
    val close: CloseMessage? get() = message as? CloseMessage
    val say: SayMessage? get() = message as? SayMessage
    val error: ErrorMessage? get() = message as? ErrorMessage
}

/**
 * Frozen host-integration facade usable cleanly from both Kotlin/Android AND Swift (`PeachAgent.framework`).
 *
 * Eliminates raw JSON string assembly on hosts by accepting and returning typed models, while pairing
 * [AgentEngine] (`AgentConfig.DEFAULT`) with a standalone host-boundary [HostGuard] and [ModelRouter].
 */
class PeachHostBridge(
    limit: Int,
    modelLooks: Boolean,
) {
    constructor() : this(6000, false)

    val engine: AgentEngine = AgentEngine(limit, modelLooks, AgentConfig.DEFAULT)
    val guard: HostGuard = HostGuard()

    private var supportedActions: Set<String> = emptySet()
    private var activeGrant: GrantMessage? = null
    private var lastObservation: ObservationMessage? = null
    private val pendingProposals = mutableMapOf<String, ProposalMessage>()

    val state: AgentState get() = engine.state
    val phase: AgentPhase get() = engine.state.phase
    val memory: WorkingMemory get() = engine.memory
    val routerState: RouterState get() = engine.routerState
    val currentObservation: ObservationMessage? get() = lastObservation
    val userWrittenText: String get() = engine.userWrittenText

    fun configureHost(capabilities: HostCapabilities) {
        supportedActions = capabilities.actions.toSet()
        engine.onMessage(capabilities.toHelloMessage())
    }

    fun applyGrant(grant: GrantMessage) {
        activeGrant = grant
        engine.onMessage(grant)
    }

    fun clearGrant() { activeGrant = null }

    fun startTask(id: String, text: String, surface: String?, maxSteps: Int, maxMinutes: Double): List<BridgeOutput> {
        guard.reset()
        lastObservation = null
        pendingProposals.clear()
        return wrap(engine.onMessage(TaskMessage(id = id, text = text, surface = surface, limits = TaskLimits(maxSteps, maxMinutes))))
    }

    fun submitObservation(observation: ObservationMessage): List<BridgeOutput> {
        lastObservation = observation
        return wrap(engine.onMessage(observation))
    }

    fun submitModelAnswer(observationId: String, text: String): List<BridgeOutput> =
        wrap(engine.onMessage(ModelAnswerMessage(observationId, text)))

    /** Invoke [router] with the current multi-turn KV-cache-friendly [ModelRequest] and advance the FSM. */
    fun stepModel(router: ModelRouter): List<BridgeOutput> {
        val req = engine.lastModelRequest ?: return emptyList()
        val pageOrigin = lastObservation?.url?.let(::originOf) ?: ""
        val hasAccount = activeGrant?.account == true
        val ctx = RouteContext(engine.lastRoute.reason, engine.routerState, pageOrigin, hasAccount)
        return when (val res = router.route(req, ctx)) {
            is ModelResult.Success -> submitModelAnswer(req.observationId, res.response.text)
            is ModelResult.Failure -> listOf(wrapOne(ErrorMessage(req.observationId, res.code.name.lowercase(), res.reason)))
        }
    }

    fun currentModelRequest(): ModelRequest? = engine.lastModelRequest

    /** Host-boundary policy evaluation of [proposal] against the host's last observation & active grant. */
    fun guardProposal(proposal: ProposalMessage, searchRefs: Set<String>, allowLocalNetwork: Boolean): GuardDecision =
        guard.evaluate(proposal, lastObservation, supportedActions, activeGrant, searchRefs, allowLocalNetwork)

    fun guardAddress(url: String, allowLocalNetwork: Boolean): GuardDecision =
        guard.address(url, allowLocalNetwork)

    /** Exact-origin check verifying [url] was explicitly named in the user's task or replies. */
    fun isLocalOriginNamedIn(url: String): Boolean = HostGuard.isNamedIn(url, engine.userWrittenText)

    fun recordSiteApproval() { lastObservation?.let { guard.recordApproval(it) } }

    fun submitDecision(proposalId: String, decision: String): List<BridgeOutput> =
        wrap(engine.onMessage(DecisionMessage(proposalId, decision)))

    /** Record [receipt] in both standalone [HostGuard] (ambiguous-send lock) and [AgentEngine]. */
    fun submitReceipt(proposal: ProposalMessage?, receipt: ReceiptMessage): List<BridgeOutput> {
        val obs = lastObservation
        val tracked = pendingProposals.remove(receipt.proposal)
        val resolved = proposal ?: tracked
        if (resolved != null && obs != null) guard.recordReceipt(resolved, obs, receipt, activeGrant)
        return wrap(engine.onMessage(receipt))
    }

    fun submitReply(questionId: String, answer: String, text: String?): List<BridgeOutput> =
        wrap(engine.onMessage(ReplyMessage(questionId, answer, text)))

    fun submitControl(surface: String, holder: String, reason: String): List<BridgeOutput> =
        wrap(engine.onMessage(ControlMessage(surface, holder, reason)))

    fun submitHandoff(surface: String, to: String, result: String): List<BridgeOutput> =
        wrap(engine.onMessage(HandoffMessage(surface, to, result)))

    fun submitUserAction(event: UserActionMessage): List<BridgeOutput> {
        lastObservation?.let { guard.recordUserAction(event, it) }
        return wrap(engine.onMessage(event))
    }

    fun submitGetResult(result: GetResultMessage): List<BridgeOutput> =
        wrap(engine.onMessage(result))

    fun submitSurfaceClosed(surface: String): List<BridgeOutput> {
        lastObservation = null
        return wrap(engine.onMessage(SurfaceMessage(surface = surface, owner = "agent", visible = false, state = "closed")))
    }

    fun stopTask(taskId: String, reason: String): List<BridgeOutput> =
        wrap(engine.onMessage(StopMessage(taskId, reason)))

    fun encodeCheckpoint(): String = engine.encodeCheckpoint()

    fun restoreCheckpoint(checkpointJson: String): Boolean {
        val ok = engine.restoreCheckpoint(checkpointJson)
        if (ok) {
            supportedActions = engine.hostProfile.actions
            lastObservation = engine.currentObservation
        }
        return ok
    }

    /** Raw JSON transport entrypoint for IPC/pipe hosts. */
    fun onEventJson(json: String): List<String> {
        val msg = ProtocolCodec.decodeJson(json) ?: return emptyList()
        when (msg) {
            is HelloMessage -> supportedActions = msg.actions.toSet()
            is GrantMessage -> activeGrant = msg
            is TaskMessage -> { guard.reset(); lastObservation = null; pendingProposals.clear() }
            is ObservationMessage -> lastObservation = msg
            is SurfaceMessage -> if (msg.state == "closed") lastObservation = null
            is UserActionMessage -> lastObservation?.let { guard.recordUserAction(msg, it) }
            is ReceiptMessage -> {
                val obs = lastObservation
                val prop = pendingProposals.remove(msg.proposal)
                if (prop != null && obs != null) guard.recordReceipt(prop, obs, msg, activeGrant)
            }
            else -> Unit
        }
        return engine.onMessage(msg).map { out ->
            if (out is ProposalMessage) pendingProposals[out.id] = out
            ProtocolCodec.encodeJson(out)
        }
    }

    private fun wrap(messages: List<PeachMessage>): List<BridgeOutput> = messages.map(::wrapOne)
    private fun wrapOne(message: PeachMessage): BridgeOutput {
        if (message is ProposalMessage) pendingProposals[message.id] = message
        return BridgeOutput(message.type, message, ProtocolCodec.encodeJson(message))
    }

    companion object {
        /** Swift-friendly factories avoiding 10+ nullable Kotlin constructor parameters across ObjC bridging. */
        fun element(
            ref: String, role: String, name: String, enabled: Boolean,
            submits: String?, secret: Boolean, filled: Boolean, group: String?,
        ): ElementItem = ElementItem(
            ref = ref, role = role, name = name, enabled = enabled,
            filled = if (filled) true else null, secret = if (secret) true else null,
            submits = submits, group = group,
        )

        fun textItem(ref: String, role: String, text: String): TextItem = TextItem(ref = ref, role = role, text = text)

        fun observation(
            id: String, surface: String, url: String, title: String, load: String,
            barrierKind: String, text: List<TextItem>, elements: List<ElementItem>, complete: Boolean,
        ): ObservationMessage = ObservationMessage(
            id = id, surface = surface, url = url, title = title, load = load,
            barrier = BarrierInfo(barrierKind), text = text, elements = elements,
            complete = CompleteInfo(complete, complete, complete),
        )

        fun grant(
            id: String, task: String, origins: List<String>, allows: List<String>,
            account: Boolean, expires: String, spendMax: String?, spendCurrency: String?,
        ): GrantMessage = GrantMessage(
            id = id, task = task, origins = origins, allows = allows, account = account, expires = expires,
            spend = if (spendMax != null && spendCurrency != null) SpendLimit(spendMax, spendCurrency) else null,
        )

        fun receipt(proposalId: String, result: String, effect: String): ReceiptMessage =
            ReceiptMessage(proposal = proposalId, result = result, effect = effect)

        fun clickProposal(id: String, observationId: String, ref: String): ProposalMessage =
            ProposalMessage(id = id, observation = observationId, action = "click", ref = ref)

        fun typeProposal(id: String, observationId: String, ref: String, text: String): ProposalMessage =
            ProposalMessage(id = id, observation = observationId, action = "type", ref = ref, text = text)

        fun isOriginNamedIn(url: String, written: String): Boolean = HostGuard.isNamedIn(url, written)
    }
}

package peach.agent

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Typed finite-state machine engine for Peach v2.1 (spec section 16 + ADR-0003).
 *
 * Uses [AgentConfig.DEFAULT] out of the box: capability-filtered [PromptBuilder] rules & KV-cache
 * prefix-stable prompts, [ObservationDiff] post-action verification, pre-ask & pre-finish [AgentGates],
 * sticky [ModelRouter] escalation, structured [WorkingMemory], and 1-line [AgentCheckpoint] persistence.
 */
class AgentEngine(
    limit: Int = 6000,
    modelLooks: Boolean = false,
    val config: AgentConfig = AgentConfig.DEFAULT,
) {
    val memory: WorkingMemory = WorkingMemory()
    private var s: AgentCheckpoint = AgentCheckpoint(limit = limit, modelLooks = modelLooks)

    var lastModelRequest: ModelRequest? = null
        private set
    var lastRoute: ModelRoute = ModelRoute(ModelTier.LOCAL_PRIMARY, RoutingReason.DEFAULT_LOCAL)
        private set

    val state: AgentState get() = s.state
    val currentObservation: ObservationMessage? get() = s.currentObservation
    val hostProfile: HostProfile get() = s.host
    val userWrittenText: String get() = s.written
    val routerState: RouterState get() = s.routerState
    private val picture: Boolean get() = s.modelLooks && s.host.hostPictures

    private val callbacks = object : EngineCallbacks {
        override fun update(next: AgentCheckpoint) { s = next }
        override fun observe() = this@AgentEngine.observe()
        override fun look() = this@AgentEngine.look()
        override fun open(url: String) = this@AgentEngine.open(url)
        override fun sendProposal(p: PlannedProposal) = this@AgentEngine.sendProposal(p)
        override fun ask(text: String, kind: PersonWaitKind, wants: String?) = this@AgentEngine.ask(text, kind, wants)
        override fun askModel(again: String?, trigger: RoutingReason) = this@AgentEngine.askModel(again, trigger)
        override fun finish(outcome: String, text: String, from: List<String>?) = this@AgentEngine.finish(outcome, text, from)
    }

    fun on(event: JsonObject): List<JsonObject> {
        val msg = ProtocolCodec.decode(event) ?: return emptyList()
        return dispatch(msg, if (msg is ObservationMessage) event else null).map(ProtocolCodec::encodeToJsonObject)
    }

    fun onMessage(event: PeachMessage): List<PeachMessage> = dispatch(event, null)

    fun encodeCheckpoint(): String = s.copy(memory = memory).encode()

    fun restoreCheckpoint(checkpointJson: String): Boolean {
        val decoded = AgentCheckpoint.decode(checkpointJson) ?: return false
        s = decoded
        decoded.memory.copyInto(memory)
        return true
    }

    private fun dispatch(event: PeachMessage, rawObs: JsonObject?): List<PeachMessage> = when (event) {
        is HelloMessage -> { s = s.copy(host = HostProfile.fromHello(event)); emptyList() }
        is GrantMessage -> handleGrant(event)
        is TaskMessage -> begin(event)
        else -> {
            val active = s.taskId ?: return emptyList()
            when (event) {
                is StopMessage -> if (event.task == active) ExecutionTransitions.stopped(s, memory, event.reason, callbacks) else emptyList()
                is SurfaceMessage -> surfaceChanged(event)
                is ObservationMessage -> seen(event, rawObs ?: ProtocolCodec.encodeToJsonObject(event))
                is GetResultMessage -> ExecutionTransitions.gotResult(s, memory, event, callbacks)
                is ModelAnswerMessage -> answered(event)
                is DecisionMessage -> ExecutionTransitions.decided(s, memory, event, callbacks)
                is ReceiptMessage -> ExecutionTransitions.received(s, memory, event, callbacks)
                is ReplyMessage -> ExecutionTransitions.replied(s, memory, event, callbacks)
                is ControlMessage -> ExecutionTransitions.control(s, event, callbacks)
                is HandoffMessage -> ExecutionTransitions.handedOver(s, event, callbacks)
                is UserActionMessage -> userActed(event)
                else -> emptyList()
            }
        }
    }

    private fun handleGrant(event: GrantMessage): List<PeachMessage> {
        val about = event.task.takeIf { it.isNotEmpty() } ?: return emptyList()
        val sends = event.account || event.spend != null || "submit" in event.allows
        val spends = event.spend != null
        s = s.copy(
            maySendByTask = s.maySendByTask + (about to sends),
            maySpendByTask = s.maySpendByTask + (about to spends),
            maySend = if (about == s.taskId) sends else s.maySend,
            maySpend = if (about == s.taskId) spends else s.maySpend,
        )
        return emptyList()
    }

    private fun begin(event: TaskMessage): List<PeachMessage> {
        val id = event.id.takeIf { it.isNotEmpty() } ?: return emptyList()
        if (s.taskId != null) return listOf(ErrorMessage(id, "busy", "One task at a time. Another task is still running."))
        val steps = event.limits?.steps
        if (steps == null || steps < 1) return listOf(ErrorMessage(id, "malformed", "A task needs a limit on its steps."))
        memory.clear()
        lastModelRequest = null
        lastRoute = ModelRoute(ModelTier.LOCAL_PRIMARY, RoutingReason.DEFAULT_LOCAL)
        s = AgentCheckpoint(
            limit = s.limit, modelLooks = s.modelLooks, host = s.host,
            taskId = id, taskText = event.text, written = event.text, surface = event.surface, stepsLeft = steps,
            maySend = s.maySendByTask[id] ?: false, maySpend = s.maySpendByTask[id] ?: false,
            maySendByTask = s.maySendByTask, maySpendByTask = s.maySpendByTask, counter = s.counter,
        )
        if (s.surface != null) return observe()
        extractStartAddress(s.taskText, bare = false)?.let { return open(it) }
        return listOf(ask("Which page should I start from? Give me its address.", PersonWaitKind.START_ADDRESS))
    }

    private fun surfaceChanged(event: SurfaceMessage): List<PeachMessage> {
        if (event.surface.isEmpty()) return emptyList()
        if (event.state == "closed" && event.surface == s.surface) {
            s = s.copy(surface = null, currentObservation = null, currentPageRaw = null)
            return finish("stopped", "The page was closed before the task finished.")
        }
        if (s.surface == null && event.owner == "agent") s = s.copy(surface = event.surface)
        return emptyList()
    }

    private fun userActed(event: UserActionMessage): List<PeachMessage> {
        if (s.surface == null || event.surface != s.surface || event.action.isEmpty()) return emptyList()
        val name = event.name?.takeIf { it.isNotEmpty() }
        val submitted = event.submitted == true || event.action == "submit"
        if (submitted) {
            val extra = name?.let { setOf(actionSafetyKey(site(s.currentObservation?.url ?: ""), "click", event.role, it, "")) }.orEmpty()
            s = s.copy(sentSomething = true, mayHaveBeenSent = s.mayHaveBeenSent + extra)
        }
        memory.appendAction(ActionLogEntry("person ${event.action}", name, group = event.group?.takeIf { it.isNotEmpty() }))
        memory.clearLoopTracking()
        val follows = s.host.canFollow && (s.state as? AgentState.AwaitingPerson)?.kind == PersonWaitKind.UNSURE_FOLLOW
        if (!follows || s.personHolds || submitted || event.action == "type") return emptyList()
        return withStatus("working", "Continuing after your step.") + observe()
    }

    private fun seen(event: ObservationMessage, raw: JsonObject): List<PeachMessage> {
        if (s.state !is AgentState.Observing || event.surface != s.surface) return emptyList()
        val prev = s.currentObservation
        if (prev != null) {
            memory.lastAction()?.let { last ->
                if (prev.url != event.url) {
                    val wasFailed = last.outcome in setOf("DENIED", "STALE", "NO_OP")
                    last.toPage = event.title
                    last.outcome = "NAVIGATED"
                    memory.recordTransition(prev.url, prev.title, event.url, event.title, last.line())
                    if (last.action in setOf("click", "press") && !wasFailed) {
                        memory.markCandidateVisited(last.target, last.group, event.url, oneLine(event.title, 80))
                    }
                } else if (last.outcome == "DOM_CHANGED" && WorkingMemory.domFingerprint(prev) == WorkingMemory.domFingerprint(event)) {
                    last.outcome = "NO_OP"
                }
            }
            if (prev.url != event.url) memory.recordLeftPage(prev)
        }
        memory.onCurrentUrl(event.url)
        memory.registerHub(event)
        val last = memory.lastAction()
        val recovery = ObservationDiff.recoveryHint(last?.outcome, event, last?.action)
        s = s.copy(
            previousObservation = prev, currentObservation = event, currentPageRaw = raw,
            askedAgain = false, invalidAttempts = 0, lastRecoveryHint = recovery,
        )
        return when (val kind = event.barrier.kind) {
            "none", "missing" -> askModel()
            "login", "captcha", "challenge", "interstitial" -> {
                if (!s.host.canHandOver) return finish("needs_person", "This page shows a $kind that only you can pass, and this browser cannot hand you the page.")
                listOf(ask("This page shows a $kind that only you can pass. Take the page, pass it, and give it back.", PersonWaitKind.WALL_HANDOFF, "handoff"))
            }
            else -> finish("blocked", "The site answered with $kind" + (event.barrier.status?.let { " (HTTP $it)" } ?: "") + ".")
        }
    }

    private fun answered(event: ModelAnswerMessage): List<PeachMessage> {
        if (s.state is AgentState.Verifying) return judgedBy(event)
        if (s.state !is AgentState.Deciding) return emptyList()
        val shown = s.currentObservation ?: return emptyList()
        val shownRaw = s.currentPageRaw ?: return emptyList()
        if (event.observation != shown.id) return emptyList()
        val said = readAnswer(event.text) ?: return invalid("It was not one JSON object with an action.")
        memory.updatePlan(said.text("state") ?: said.text("plan"))
        (said["facts"] as? JsonObject)?.forEach { (k, v) ->
            (v as? JsonPrimitive)?.content?.let { value ->
                memory.addProvenancedFact(ProvenancedFact(oneLine(shown.title, 80), k, value, shown.url, oneLine(shown.title, 80), origin = "model"))
            }
        }
        val answer = settle(said, shownRaw)
        val action = answer.text("action") ?: return invalid("It names no action.")
        val noted = said.text("note")?.let { oneLine(it, 200) }?.takeIf { it.isNotEmpty() }
        if (action == "finish") {
            val text = answer.text("text") ?: return invalid("A finish needs its answer in text.")
            if (config.enforcePreFinishGates) {
                AgentGates.checkPreFinish(text, s.taskText, shown, memory, s.written, s.host, s.maySend, s.preFinishNudged)?.let { nudge ->
                    s = s.copy(preFinishNudged = true, routerState = s.routerState.onTrigger(RoutingReason.PREMATURE_FINISH))
                    return askModel(nudge, RoutingReason.PREMATURE_FINISH)
                }
            }
            return askJudge(text)
        }
        if (action == "ask") {
            val text = answer.text("text") ?: return invalid("An ask needs its question in text.")
            if (config.enforcePreAskGate) {
                AgentGates.checkPreAsk(text, s.taskText, shown, memory, s.preAskNudged)?.let { nudge ->
                    s = s.copy(preAskNudged = true, routerState = s.routerState.onTrigger(RoutingReason.PREMATURE_ASK))
                    return askModel(nudge, RoutingReason.PREMATURE_ASK)
                }
            }
            memory.keepNote(noted)
            return listOf(ask(text, PersonWaitKind.MODEL_ASK))
        }
        if (s.lastLook) {
            if (s.askedAgain) return finish("stopped", "The limit on steps was reached. The last step: ${memory.lastAction()?.line() ?: "none"}")
            s = s.copy(askedAgain = true)
            return askModel("No steps are left. Finish if the page shows the answer, or ask.", RoutingReason.INVALID_OUTPUT)
        }
        return when (val plan = ActionPlanner.plan(
            answer, shown, shownRaw, s.taskId!!, s.host, s.written, s.maySend, s.maySpend,
            s.stepsLeft, s.askedAgain, s.mayHaveBeenSent, s.notAllowed, s.agreed, noted, memory, ::next,
        )) {
            is PlanOutcome.Invalid -> invalid(plan.reason)
            is PlanOutcome.LoopWarning -> {
                s = s.copy(routerState = s.routerState.onTrigger(RoutingReason.LOOP_OR_OSCILLATION))
                askModel(plan.message, RoutingReason.LOOP_OR_OSCILLATION)
            }
            is PlanOutcome.NeedPerson -> finish("needs_person", plan.text)
            is PlanOutcome.Unsure -> unsure(plan.reason, plan.question)
            is PlanOutcome.AskUser -> {
                plan.held?.let { p -> s = s.copy(heldProposal = p.proposal, heldStep = p.step, heldStepKey = p.stepKey, heldStepSubmits = p.stepSubmits, heldParts = p.parts) }
                val wants = if (plan.kind == PersonWaitKind.WALL_HANDOFF) "handoff" else null
                plan.statusReason?.let { withStatus("waiting_person", it) }.orEmpty() + listOf(ask(plan.question, plan.kind, wants))
            }
            is PlanOutcome.RunGet -> {
                val left = s.stepsLeft - plan.gets.size
                s = s.copy(pendingGets = plan.labels, stepsLeft = left, lastLook = s.lastLook || left <= 0, state = AgentState.Executing(s.taskId!!, pendingGetIds = plan.gets.map { it.id }))
                withStatus("working", "Reading ${plan.gets.size} page(s).") + plan.gets
            }
            is PlanOutcome.Propose -> sendProposal(plan.planned)
        }
    }

    private fun judgedBy(event: ModelAnswerMessage): List<PeachMessage> {
        val shown = s.currentObservation ?: return emptyList()
        if (event.observation != shown.id) return emptyList()
        val text = s.answerHeld ?: return emptyList()
        val verdict = AgentGates.verifyJudgeVerdict(event.text, config.strictKeyPoints)
        if (verdict is JudgeOutcome.Passed) return finish("done", text, listOf(shown.id))
        val refused = verdict as JudgeOutcome.Refused
        val why = refused.reason
        s = s.copy(refusals = s.refusals + 1, routerState = s.routerState.onTrigger(RoutingReason.POST_JUDGE_REFUSAL))
        if (refused.malformed || s.refusals >= 2 || s.stepsLeft <= 0 || s.sentSomething) {
            val outcome = if (s.host.emitStatus && !s.sentSomething) "not_sure" else "needs_person"
            return withStatus("unsure", why ?: "Could not verify the answer.") +
                finish(outcome, "I am not sure. What I had was: ${oneLine(text, 300)}" + (why?.let { " The check said: $it" } ?: ""))
        }
        return askModel(
            "A check of your answer ${quoted(oneLine(text, 200))} did not pass: ${(why ?: "it is not shown by the pages read").trimEnd('.')}. Take the next step, or ask.",
            RoutingReason.POST_JUDGE_REFUSAL,
        )
    }

    private fun askJudge(text: String): List<PeachMessage> {
        val shown = s.currentObservation ?: return emptyList()
        val shownRaw = s.currentPageRaw ?: return emptyList()
        val route = s.routerState.decide(s.host.hasHelper, RoutingReason.JUDGE_CHECK)
        lastRoute = route
        s = s.copy(state = AgentState.Verifying(s.taskId!!, shown.id, text), answerHeld = text)
        val prompt = if (config.useStructuredPrompt) PromptBuilder.writeCompactJudge(s.taskText, memory, shown, text)
            else writeJudge(s.taskText, memory.doneLines(false), memory.recentPagesRead(), shownRaw, s.limit, text)
        lastModelRequest = ModelRequest(
            observationId = shown.id, task = s.taskText, isJudge = true,
            messages = listOf(ChatMessage(ModelRole.SYSTEM, JUDGE_RULES, cacheable = true), ChatMessage(ModelRole.USER, prompt)),
        )
        return listOf(AskModelMessage(
            observation = shown.id, task = s.taskText, rules = JUDGE_RULES, prompt = prompt,
            judge = text, helper = if (route.tier == ModelTier.REMOTE_HELPER) true else null,
        ))
    }

    private fun askModel(again: String? = null, trigger: RoutingReason = RoutingReason.DEFAULT_LOCAL): List<PeachMessage> {
        val shown = s.currentObservation ?: return emptyList()
        val shownRaw = s.currentPageRaw ?: return emptyList()
        val effectiveTrigger = if (trigger == RoutingReason.DEFAULT_LOCAL && again != null) RoutingReason.INVALID_OUTPUT else trigger
        val route = s.routerState.decide(s.host.hasHelper, effectiveTrigger)
        lastRoute = route
        val nextRouter = if (effectiveTrigger == RoutingReason.DEFAULT_LOCAL && route.tier == ModelTier.REMOTE_HELPER) s.routerState.consumeTurn() else s.routerState
        s = s.copy(state = AgentState.Deciding(s.taskId!!, shown.id, again), routerState = nextRouter)
        val lines = memory.doneLines(withLastExpectation = true)
        val keptNotes = memory.allNotes().takeIf { it.isNotEmpty() }
        val readBefore = memory.readLines(s.taskText).takeIf { it.isNotEmpty() }
        val hasTools = !shown.tools.isNullOrEmpty()
        val ruleText = if (config.useStructuredPrompt) PromptBuilder.rules(s.host, hasTools, s.maySend, picture) else rules(picture, s.host.actions, hasTools, s.host.canGet)
        val promptText = if (config.useStructuredPrompt) PromptBuilder.writeStructuredPrompt(s.taskText, memory, shown, s.previousObservation, s.lastRecoveryHint, s.limit, again)
            else writePrompt(s.taskText, lines, shownRaw, s.limit, again, keptNotes.orEmpty(), readBefore.orEmpty())
        lastModelRequest = ModelRequest(
            observationId = shown.id, task = s.taskText,
            messages = PromptBuilder.buildMultiTurnMessages(s.host, s.taskText, memory, shown, s.previousObservation, s.lastRecoveryHint, s.limit, s.maySend, picture, again),
            actionSchemas = PromptBuilder.actionToolSchemas(s.host, shown, s.maySend, picture),
            isJudge = false, isRetry = again != null, pictureId = shown.picture?.id,
            structuredOutputJsonSchema = PromptBuilder.actionJsonSchema(s.host, hasTools, s.maySend, picture).toString(),
        )
        return listOf(AskModelMessage(
            observation = shown.id, task = s.taskText, rules = ruleText, prompt = promptText,
            done = lines, page = shownRaw, stepsLeft = s.stepsLeft, notes = keptNotes, read = readBefore,
            again = again, helper = if (route.tier == ModelTier.REMOTE_HELPER) true else null,
        ))
    }

    private fun open(url: String): List<PeachMessage> {
        val id = next("p"); s = s.copy(inFlight = InFlightStep(id, true, ActionLogEntry("open", url), "open|$url"), state = AgentState.Executing(s.taskId!!, id, false))
        return listOf(OpenMessage(id, s.taskId!!, url))
    }
    private fun sendProposal(p: PlannedProposal): List<PeachMessage> {
        s = s.copy(inFlight = InFlightStep(p.proposal.id, false, p.step, p.stepKey, p.stepSubmits, p.parts), state = AgentState.Executing(s.taskId!!, p.proposal.id, false))
        return listOf(p.proposal)
    }
    private fun unsure(reason: String, question: String): List<PeachMessage> =
        if (s.host.emitStatus && s.host.canFollow) { s = s.copy(state = AgentState.AwaitingPerson(s.taskId!!, PersonWaitKind.UNSURE_FOLLOW, prompt = reason)); withStatus("unsure", reason) }
        else withStatus("unsure", reason) + listOf(ask(question, PersonWaitKind.MODEL_ASK))
    private fun invalid(reason: String): List<PeachMessage> {
        val attempts = s.invalidAttempts + 1
        if (attempts >= if (s.host.hasHelper && config.useStructuredPrompt) 3 else 2) return finish("failed", "The model gave two answers that could not be used. The last problem: $reason")
        s = s.copy(askedAgain = true, invalidAttempts = attempts, routerState = s.routerState.onTrigger(RoutingReason.INVALID_OUTPUT))
        return askModel(reason, RoutingReason.INVALID_OUTPUT)
    }
    private fun look(): List<PeachMessage> = if (!s.personHolds) observe() else { s = s.copy(state = AgentState.AwaitingPerson(s.taskId!!, PersonWaitKind.CONTROL_HELD)); emptyList() }
    private fun observe(): List<PeachMessage> { val on = s.surface ?: return finish("failed", "No page is open to look at."); s = s.copy(state = AgentState.Observing(s.taskId!!, on), lookAgain = false); return listOf(ObserveMessage(on, s.limit, picture)) }
    private fun ask(text: String, kind: PersonWaitKind, wants: String? = null): AskMessage { val id = next("q"); s = s.copy(questionId = id, questionText = text, questionKind = kind, state = AgentState.AwaitingPerson(s.taskId!!, kind, id, text)); return AskMessage(id, text, wants) }
    private fun withStatus(st: String, reason: String? = null): List<PeachMessage> = if (!s.host.emitStatus || s.taskId == null) emptyList() else listOf(StatusMessage(s.taskId!!, st, s.surface, reason?.let { oneLine(it, 500) }))
    private fun finish(outcome: String, text: String, from: List<String>? = null): List<PeachMessage> {
        val id = s.taskId ?: ""
        s = s.copy(state = AgentState.Finished(id, outcome, text, from.orEmpty()), taskId = null, inFlight = null, questionId = null, questionKind = null, owedQuestion = null, heldProposal = null, heldStep = null, heldStepKey = "", heldStepSubmits = "no", heldParts = emptyList())
        return listOf(FinishedMessage(id, outcome, text, from))
    }
    private fun next(prefix: String): String { val n = s.counter + 1; s = s.copy(counter = n); return "$prefix-$n" }
}

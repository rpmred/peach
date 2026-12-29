package peach.agent

/** Callbacks exposed by [AgentEngine] to stateless execution transition handlers. */
internal interface EngineCallbacks {
    fun update(next: AgentCheckpoint)
    fun observe(): List<PeachMessage>
    fun look(): List<PeachMessage>
    fun open(url: String): List<PeachMessage>
    fun sendProposal(p: PlannedProposal): List<PeachMessage>
    fun ask(text: String, kind: PersonWaitKind, wants: String? = null): AskMessage
    fun askModel(again: String? = null, trigger: RoutingReason = RoutingReason.DEFAULT_LOCAL): List<PeachMessage>
    fun finish(outcome: String, text: String, from: List<String>? = null): List<PeachMessage>
}

/**
 * Execution and confirmation lifecycle transitions (`decided`, `received`, `gotResult`, `replied`)
 * separated from [AgentEngine] so each file remains crisp and `< 350 LOC`.
 */
internal object ExecutionTransitions {
    fun decided(s: AgentCheckpoint, memory: WorkingMemory, event: DecisionMessage, cb: EngineCallbacks): List<PeachMessage> {
        val current = s.inFlight ?: return emptyList()
        val waitingDecision = (s.state as? AgentState.Executing)?.awaitingReceipt == false ||
            s.state is AgentState.AwaitingApproval || s.state is AgentState.AwaitingPresence
        if (!waitingDecision || event.proposal != current.proposalId) return emptyList()
        return when (event.decision) {
            "ready" -> { cb.update(s.copy(inFlight = current.copy(personWasAsked = false), state = AgentState.Executing(s.taskId!!, current.proposalId, awaitingReceipt = true))); emptyList() }
            "needs_approval" -> { cb.update(s.copy(inFlight = current.copy(personWasAsked = true), state = AgentState.AwaitingApproval(s.taskId!!, current.proposalId, "Host awaiting approval."))); emptyList() }
            "needs_presence" -> { cb.update(s.copy(inFlight = current.copy(personWasAsked = true), state = AgentState.AwaitingPresence(s.taskId!!, current.proposalId, "Host awaiting confirmation."))); emptyList() }
            "denied" -> {
                val prefix = if (current.personWasAsked) "This step was not confirmed: " else "This step is outside what the job allows: "
                if (current.personWasAsked || s.surface == null || s.wrongTurns + 1 > 1) return cb.finish("needs_person", prefix + current.step.line())
                memory.appendAction(current.step.copy(note = "not done: this job does not allow it", outcome = "DENIED"))
                val left = s.stepsLeft - 1
                cb.update(s.copy(
                    wrongTurns = s.wrongTurns + 1, notAllowed = s.notAllowed + current.stepKey, inFlight = null,
                    stepsLeft = left, lastLook = s.lastLook || left <= 0,
                    routerState = s.routerState.onTrigger(RoutingReason.POST_DENIAL_OR_INJECTION),
                    lastRecoveryHint = s.currentObservation?.let { ObservationDiff.recoveryHint("DENIED", it) },
                ))
                cb.look()
            }
            "stale", "unavailable" -> {
                if (s.surface == null) return cb.finish("failed", "The first page could not be opened: ${current.step.line()}")
                val outcome = if (event.decision == "stale") "STALE" else "NO_OP"
                memory.appendAction(current.step.copy(
                    note = if (event.decision == "stale") "not done: the page had changed" else "not done: not possible on this page",
                    outcome = outcome,
                ))
                val left = s.stepsLeft - 1
                cb.update(s.copy(
                    inFlight = null, stepsLeft = left, lastLook = s.lastLook || left <= 0,
                    lastRecoveryHint = s.currentObservation?.let { ObservationDiff.recoveryHint(outcome, it, current.step.action) },
                ))
                if (event.decision == "stale") memory.clearLastMove()
                cb.look()
            }
            else -> emptyList()
        }
    }

    fun received(s: AgentCheckpoint, memory: WorkingMemory, event: ReceiptMessage, cb: EngineCallbacks): List<PeachMessage> {
        val current = s.inFlight ?: return emptyList()
        val accepts = s.state is AgentState.Executing || s.state is AgentState.AwaitingApproval || s.state is AgentState.AwaitingPresence
        if (!accepts || event.proposal != current.proposalId) return emptyList()
        val summary = ActionPlanner.summarizeBatch(current, event.result, event.steps.orEmpty(), s.maySend)
        val nothingSeen = event.result == "applied" && event.effect == "none"
        val sends = current.stepSubmits == "yes" || (current.stepSubmits == "unsure" && s.maySend)
        val unknown = event.result == "outcome_unknown" || event.steps.orEmpty().any { it.result == "outcome_unknown" } || summary.unclear || (nothingSeen && sends)
        event.output?.takeIf { it.isNotBlank() }?.let { out ->
            val label = current.step.target ?: current.step.action
            memory.recordFetched("tool:$label#${s.currentObservation?.url ?: ""}", label, out, maxChars = 4000)
        }
        val nextSurface = event.newSurface?.takeIf { it.isNotEmpty() } ?: s.surface
        val left = s.stepsLeft - 1
        val outcome = when {
            event.result == "applied" && event.matches == false -> "INPUT_MISMATCH"
            event.effect == "scrolled" -> "SCROLLED"
            event.effect == "navigated" -> "NAVIGATED"
            nothingSeen -> "NO_OP"
            event.result == "applied" -> "DOM_CHANGED"
            else -> "NO_OP"
        }
        val nextState = s.copy(
            surface = nextSurface,
            sentSomething = s.sentSomething || unknown || summary.sent || (event.result == "applied" && sends),
            mayHaveBeenSent = s.mayHaveBeenSent + summary.unclearKeys + if (unknown) setOf(current.stepKey) else emptySet(),
            inFlight = null, stepsLeft = left, lastLook = s.lastLook || left <= 0,
            lastRecoveryHint = s.currentObservation?.let { ObservationDiff.recoveryHint(outcome, it, current.step.action) },
        )
        cb.update(nextState)
        if (event.result == "failed" && current.personWasAsked && event.presence == null) {
            memory.appendAction(current.step.copy(note = "not done: not confirmed", outcome = "DENIED"))
            return cb.finish("needs_person", "This step was not confirmed: ${writeStep(current.step.action, current.step.target, current.step.value)}")
        }
        val note = when {
            unknown -> "may or may not have been sent"
            event.result != "applied" && summary.lines.isNotEmpty() -> "stopped partway, only this was done: " + summary.lines.joinToString("; ")
            nothingSeen -> "nothing on the page changed"
            event.result == "applied" && event.matches == false -> "the field does not hold it"
            event.result == "applied" -> null
            event.result == "interrupted" -> "not done: interrupted"
            else -> "not done: it did not reach the page"
        }
        val recorded = current.step.copy(note = note, outcome = outcome)
        memory.appendAction(recorded)
        if (event.effect == "scrolled") memory.clearLastMove()
        if (current.isOpen && (event.result != "applied" || nextSurface == null)) {
            return cb.finish("failed", "The first page could not be opened: ${recorded.line()}")
        }
        if (unknown) {
            val text = "I could not tell whether this went through: ${recorded.line()}. I will not repeat it. Shall I carry on?"
            if (nextState.personHolds) {
                cb.update(nextState.copy(owedQuestion = text, state = AgentState.AwaitingPerson(nextState.taskId!!, PersonWaitKind.CONTROL_HELD)))
                return emptyList()
            }
            return listOf(cb.ask(text, PersonWaitKind.UNKNOWN_CONFIRM))
        }
        return cb.look()
    }

    fun gotResult(s: AgentCheckpoint, memory: WorkingMemory, event: GetResultMessage, cb: EngineCallbacks): List<PeachMessage> {
        val exec = s.state as? AgentState.Executing ?: return emptyList()
        if (exec.pendingGetIds.isEmpty()) return emptyList()
        val encodedLabel = s.pendingGets[event.id] ?: return emptyList()
        val sepIdx = encodedLabel.indexOf(ActionPlanner.GROUP_SEP)
        val label = if (sepIdx >= 0) encodedLabel.substring(0, sepIdx) else encodedLabel
        val group = if (sepIdx >= 0) encodedLabel.substring(sepIdx + 1) else null
        val remaining = s.pendingGets - event.id
        val body = event.text?.takeIf { it.isNotBlank() }
        if (event.outcome == "usable" && body != null) {
            memory.recordFetched(event.url, event.title ?: site(event.url), body, maxChars = 8000)
            memory.markCandidateVisited(label, group, event.url, oneLine(body, 120))
        }
        val note = if (event.outcome != "usable") "not read: ${event.outcome}" else if (body == null) "not read: the page had no text" else null
        memory.appendAction(ActionLogEntry("get", label, group = group, note = note, toPage = event.title))
        if (remaining.isNotEmpty()) {
            cb.update(s.copy(pendingGets = remaining, state = exec.copy(pendingGetIds = remaining.keys.toList())))
            return emptyList()
        }
        cb.update(s.copy(pendingGets = emptyMap()))
        return when {
            s.personHolds -> { cb.update(s.copy(pendingGets = emptyMap(), state = AgentState.AwaitingPerson(s.taskId!!, PersonWaitKind.CONTROL_HELD))); emptyList() }
            s.lookAgain -> cb.observe()
            else -> cb.askModel()
        }
    }

    fun replied(s: AgentCheckpoint, memory: WorkingMemory, event: ReplyMessage, cb: EngineCallbacks): List<PeachMessage> {
        if (event.to != s.questionId) return emptyList()
        val said = if (event.answer == "text") event.text ?: "" else event.answer
        val nextWritten = if (event.answer == "text") "${s.written}\n$said" else s.written
        if (s.questionKind == PersonWaitKind.WALL_HANDOFF) {
            cb.update(s.copy(written = nextWritten))
            if (event.answer == "no") return cb.finish("needs_person", "The page needs something only you can do, and you chose not to.")
            if (event.answer == "text") memory.appendAction(ActionLogEntry("ask", s.questionText, said))
            return emptyList()
        }
        if (s.state !is AgentState.AwaitingPerson) return emptyList()
        val kind = s.questionKind; val qText = s.questionText
        var cur = s.copy(written = nextWritten, questionId = null, questionKind = null)
        cb.update(cur)
        when (kind) {
            PersonWaitKind.START_ADDRESS -> return extractStartAddress(said, bare = true)?.let(cb::open)
                ?: cb.finish("needs_person", "I need the address of a web page to start from.")
            PersonWaitKind.GRAVE_CONFIRM -> {
                val waited = cur.heldProposal; val hStep = cur.heldStep; val hKey = cur.heldStepKey
                val hSub = cur.heldStepSubmits; val hParts = cur.heldParts
                val escalatedRouter = if (event.answer == "no") cur.routerState.onTrigger(RoutingReason.POST_DENIAL_OR_INJECTION) else cur.routerState
                val hint = if (event.answer == "no") cur.currentObservation?.let { ObservationDiff.recoveryHint("DENIED", it) } else null
                cur = cur.copy(
                    heldProposal = null, heldStep = null, heldStepKey = "", heldStepSubmits = "no", heldParts = emptyList(),
                    agreed = if (event.answer == "yes") cur.agreed + hKey else cur.agreed,
                    notAllowed = if (event.answer == "no") cur.notAllowed + hKey else cur.notAllowed,
                    routerState = escalatedRouter, lastRecoveryHint = hint,
                )
                cb.update(cur)
                if (event.answer == "yes" && !cur.personHolds && waited != null && hStep != null && waited.observation == cur.currentObservation?.id) {
                    return cb.sendProposal(PlannedProposal(waited, hStep, hKey, hSub, hParts))
                }
                hStep?.let {
                    val note = when (event.answer) { "no" -> "not done: the person said no"; "yes" -> "not done yet: the person said yes"; else -> "not done: the person was asked" }
                    memory.appendAction(it.copy(note = note, outcome = if (event.answer == "no") "DENIED" else null))
                }
                val left = cur.stepsLeft - 1
                cb.update(cur.copy(stepsLeft = left, lastLook = cur.lastLook || left <= 0))
                if (event.answer == "text") memory.appendAction(ActionLogEntry("ask", qText, said))
            }
            PersonWaitKind.UNKNOWN_CONFIRM -> when (event.answer) {
                "no" -> return cb.finish("stopped", "Stopped at your word. The last step: ${memory.lastAction()?.line() ?: "none"}")
                "text" -> memory.appendAction(ActionLogEntry("ask", qText, said))
            }
            else -> memory.appendAction(ActionLogEntry("ask", qText, said))
        }
        memory.clearLoopTracking()
        return cb.look()
    }

    fun control(s: AgentCheckpoint, event: ControlMessage, cb: EngineCallbacks): List<PeachMessage> {
        if (s.surface == null || event.surface != s.surface) return emptyList()
        return when (event.holder) {
            "user" -> {
                val next = if (s.state is AgentState.Observing || s.state is AgentState.Deciding || s.state is AgentState.Verifying)
                    AgentState.AwaitingPerson(s.taskId!!, PersonWaitKind.CONTROL_HELD) else s.state
                cb.update(s.copy(personHolds = true, lookAgain = true, state = next))
                emptyList()
            }
            "agent" -> {
                val cur = s.copy(personHolds = false)
                cb.update(cur)
                val owed = cur.owedQuestion
                when {
                    owed != null -> { cb.update(cur.copy(owedQuestion = null)); listOf(cb.ask(owed, PersonWaitKind.UNKNOWN_CONFIRM)) }
                    (cur.state as? AgentState.AwaitingPerson)?.kind in RESUME_WAIT_KINDS -> {
                        if (cur.questionKind == PersonWaitKind.WALL_HANDOFF) cb.update(cur.copy(questionId = null, questionKind = null))
                        cb.observe()
                    }
                    else -> emptyList()
                }
            }
            else -> emptyList()
        }
    }

    fun handedOver(s: AgentCheckpoint, event: HandoffMessage, cb: EngineCallbacks): List<PeachMessage> {
        if (event.to != "user" || event.surface != s.surface) return emptyList()
        if (event.result == "live") {
            val next = if (s.state is AgentState.Observing || s.state is AgentState.Deciding || s.state is AgentState.Verifying)
                AgentState.AwaitingPerson(s.taskId!!, PersonWaitKind.CONTROL_HELD) else s.state
            cb.update(s.copy(personHolds = true, lookAgain = true, state = next))
            return emptyList()
        }
        return if ((s.state as? AgentState.AwaitingPerson)?.kind == PersonWaitKind.WALL_HANDOFF)
            cb.finish("needs_person", "This page needs something only you can do, and this browser could not hand you the page.")
        else emptyList()
    }

    fun stopped(s: AgentCheckpoint, memory: WorkingMemory, reason: String, cb: EngineCallbacks): List<PeachMessage> {
        val current = s.inFlight
        val last = when {
            current != null && (s.state as? AgentState.Executing)?.awaitingReceipt == true -> "${current.step.line()} was on its way, and whether it happened is not known."
            current != null -> "${current.step.line()} was asked for and had not started."
            memory.lastAction() != null -> memory.lastAction()!!.line()
            else -> "Nothing had been done."
        }
        return cb.finish("stopped", "${if (reason == "limit") "A limit was reached." else "You stopped it."} The last step: $last")
    }

    private val RESUME_WAIT_KINDS = setOf(PersonWaitKind.CONTROL_HELD, PersonWaitKind.WALL_HANDOFF, PersonWaitKind.UNSURE_FOLLOW)
}

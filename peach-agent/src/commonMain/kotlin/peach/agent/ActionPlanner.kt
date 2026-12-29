package peach.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

internal data class PlannedProposal(
    val proposal: ProposalMessage,
    val step: ActionLogEntry,
    val stepKey: String,
    val stepSubmits: String,
    val parts: List<BatchPart> = emptyList(),
)

internal data class BatchReceiptSummary(
    val lines: List<String>,
    val sent: Boolean,
    val unclear: Boolean,
    val unclearKeys: Set<String>,
)

internal sealed class PlanOutcome {
    data class Invalid(val reason: String) : PlanOutcome()
    data class LoopWarning(val message: String, val isOscillation: Boolean = false) : PlanOutcome()
    data class NeedPerson(val text: String) : PlanOutcome()
    data class AskUser(val question: String, val kind: PersonWaitKind, val statusReason: String? = null, val held: PlannedProposal? = null) : PlanOutcome()
    data class Unsure(val reason: String, val question: String) : PlanOutcome()
    data class RunGet(val gets: List<GetMessage>, val labels: Map<String, String>) : PlanOutcome()
    data class Propose(val planned: PlannedProposal) : PlanOutcome()
}

/**
 * Pure planner translating a settled model JSON answer into a typed [ProposalMessage] or [GetMessage]
 * batch while delegating all safety predicates directly to [GuardRules] (single source of truth).
 */
internal object ActionPlanner {
    private val BATCH_ACTIONS = setOf("click", "type", "select", "press")
    private val MODIFIERS = setOf("shift", "ctrl", "alt", "meta")
    const val GROUP_SEP = "\u0000"

    fun plan(
        answer: JsonObject, shown: ObservationMessage, shownRaw: JsonObject, taskId: String,
        host: HostProfile, written: String, maySend: Boolean, maySpend: Boolean,
        stepsLeft: Int, askedAgain: Boolean, mayHaveBeenSent: Set<String>, notAllowed: Set<String>,
        agreed: Set<String>, noted: String?, memory: WorkingMemory, nextId: (String) -> String,
    ): PlanOutcome {
        val action = answer.text("action") ?: return PlanOutcome.Invalid("It names no action.")
        if (action == "get") return planGet(answer, shown, taskId, host, written, maySend, maySpend, stepsLeft, noted, memory, nextId)
        if (action !in host.actions) return PlanOutcome.Invalid("This browser cannot do \"$action\".")
        if (action == "batch") return planBatch(answer, shown, shownRaw, host, written, maySpend, mayHaveBeenSent, notAllowed, agreed, noted, memory, nextId)
        if (action == "invoke_tool") return planTool(answer, shown, host, maySpend, mayHaveBeenSent, notAllowed, agreed, noted, memory, nextId)
        return planSingle(action, answer, shown, host, written, maySpend, askedAgain, mayHaveBeenSent, notAllowed, agreed, noted, memory, nextId)
    }

    private fun planGet(
        answer: JsonObject, shown: ObservationMessage, taskId: String, host: HostProfile,
        written: String, maySend: Boolean, maySpend: Boolean, stepsLeft: Int, noted: String?,
        memory: WorkingMemory, nextId: (String) -> String,
    ): PlanOutcome {
        if (!host.canGet) return PlanOutcome.Invalid("This browser cannot run get.")
        if (maySend) return PlanOutcome.Invalid("get is only for public signed-out pages.")
        fun strList(field: String) = (answer[field] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
        val links = (listOfNotNull(answer.text("ref")) + strList("refs")).distinct().map { ref ->
            val link = shown.findElement(ref)
            val name = link?.name ?: ""
            if (link == null || link.role != "link") return PlanOutcome.Invalid("$ref is not a link on this page.")
            if (needsThePerson(name, maySpend)) return PlanOutcome.Invalid("get may not open ${quoted(name)}.")
            val encodedLabel = if (link.group.isNullOrBlank()) name else "$name$GROUP_SEP${link.group}"
            encodedLabel to ref
        }
        val given = (listOfNotNull(answer.text("url")) + strList("urls")).filter(::isHttpUrl).distinct()
        if (given.any { it.trimEnd('/') !in written }) return PlanOutcome.Invalid("get takes the refs of links on this page, or an address that the person wrote.")
        val wanted = (links + given.map { it to null }).take(host.parallelGet.coerceAtMost(stepsLeft.coerceAtLeast(1)))
        if (wanted.isEmpty()) return PlanOutcome.Invalid("get needs the refs of links on this page.")
        memory.keepNote(noted)
        val labels = linkedMapOf<String, String>()
        val gets = wanted.map { (what, ref) ->
            val gid = nextId("get")
            labels[gid] = what
            if (ref == null) GetMessage(id = gid, task = taskId, url = what) else GetMessage(id = gid, task = taskId, observation = shown.id, ref = ref)
        }
        return PlanOutcome.RunGet(gets, labels)
    }

    private fun planBatch(
        answer: JsonObject, shown: ObservationMessage, shownRaw: JsonObject, host: HostProfile,
        written: String, maySpend: Boolean, mayHaveBeenSent: Set<String>, notAllowed: Set<String>, agreed: Set<String>,
        noted: String?, memory: WorkingMemory, nextId: (String) -> String,
    ): PlanOutcome {
        val rawSteps = objects(answer["steps"])
        if (rawSteps.isEmpty() || rawSteps.size > 20) return PlanOutcome.Invalid("A batch needs between 1 and 20 steps.")
        val pageSite = site(shown.url)
        val cleaned = mutableListOf<BatchStep>()
        var combinedSubmits = "no"
        val graveTargets = mutableListOf<String>()
        val parts = mutableListOf<BatchPart>()
        val summaries = mutableListOf<String>()

        for ((idx, raw) in rawSteps.withIndex()) {
            val settled = settle(raw, shownRaw)
            val subAction = settled.text("action")
            if (subAction !in BATCH_ACTIONS) return PlanOutcome.Invalid("Batch step ${idx + 1} uses unsupported action \"${subAction ?: ""}\".")
            val step = buildBatchStep(subAction!!, settled, shown) ?: return PlanOutcome.Invalid("Batch step ${idx + 1} ($subAction) is missing valid fields or ref.")
            val target = (step.ref ?: resolveBoxRef(shown.boxes, step.at))?.let { shown.findElement(it) }
            if ((subAction == "type" || subAction == "press") && target?.isSecret == true) return PlanOutcome.Invalid("Batch step ${idx + 1} targets a password field. Only the person fills those in.")
            if (subAction == "type" && step.text != null && AgentGates.isDummyPii(step.text, written)) return PlanOutcome.Invalid("Batch step ${idx + 1} invents placeholder personal details; ask the person instead.")
            val name = target?.name ?: ""
            if (presses(subAction, step.key) && name.isNotEmpty() && AgentGates.isCaptchaControl(name)) {
                return if (!host.canHandOver) PlanOutcome.NeedPerson("This page shows a human verification check (${quoted(name)}) that only you can pass.")
                else PlanOutcome.AskUser("This page shows a human verification check (${quoted(name)}). Take the page, pass it, and give it back.", PersonWaitKind.WALL_HANDOFF)
            }
            val value = step.text ?: step.option ?: step.key
            val subKey = actionSafetyKey(pageSite, subAction, target?.role, name, value ?: "")
            if (subKey in mayHaveBeenSent) return PlanOutcome.Invalid("Batch step ${idx + 1} may already have been sent. It is not repeated.")
            if (subKey in notAllowed) return PlanOutcome.Invalid("Batch step ${idx + 1} is not part of this job.")
            val sub = maySubmit(subAction, step.key, target)
            if (sub == "yes") combinedSubmits = "yes" else if (sub == "unsure" && combinedSubmits == "no") combinedSubmits = "unsure"
            if (presses(subAction, step.key) && name.isNotEmpty() && subKey !in agreed && needsThePerson(name, maySpend)) graveTargets += name
            summaries += writeStep(subAction, name.ifEmpty { null }, value)
            parts += BatchPart(subKey, sub, summaries.last())
            cleaned += step
        }

        val batchKey = "$pageSite|batch|${summaries.joinToString(";")}"
        when (val loop = memory.checkAndRecordCompoundMove(WorkingMemory.domFingerprint(shown), batchKey, "batch", "I keep taking the same batch and it gets me no further. What should I do?")) {
            is LoopDecision.WarnOnce -> return PlanOutcome.LoopWarning(loop.message)
            is LoopDecision.Stuck -> return PlanOutcome.Unsure(loop.reason, loop.question)
            LoopDecision.Proceed -> Unit
        }
        memory.keepNote(noted)
        val planned = PlannedProposal(
            proposal = ProposalMessage(id = nextId("p"), observation = shown.id, action = "batch", steps = cleaned),
            step = ActionLogEntry("batch", "${cleaned.size} steps", summaries.joinToString("; "), answer.text("expect"), fromPage = shown.title),
            stepKey = batchKey, stepSubmits = combinedSubmits, parts = parts,
        )
        if (graveTargets.isNotEmpty() && batchKey !in agreed) {
            if (!host.canConfirm) return PlanOutcome.NeedPerson(cannotConfirmText(graveTargets.distinct()))
            val named = graveTargets.distinct().joinToString(" and ") { quoted(it) }
            return PlanOutcome.AskUser("The next steps include $named, and that may be hard to take back. Should I take them?", PersonWaitKind.GRAVE_CONFIRM, "Confirming a step that is hard to take back.", planned)
        }
        return PlanOutcome.Propose(planned)
    }

    private fun planTool(
        answer: JsonObject, shown: ObservationMessage, host: HostProfile, maySpend: Boolean,
        mayHaveBeenSent: Set<String>, notAllowed: Set<String>, agreed: Set<String>,
        noted: String?, memory: WorkingMemory, nextId: (String) -> String,
    ): PlanOutcome {
        val toolName = answer.text("tool") ?: return PlanOutcome.Invalid("invoke_tool requires a tool name.")
        val tool = shown.findTool(toolName) ?: return PlanOutcome.Invalid("Tool \"$toolName\" is not offered on this page.")
        val args = answer["arguments"] as? JsonObject
        val key = "${site(shown.url)}|invoke_tool|$toolName|${args?.toString() ?: ""}"
        if (key in mayHaveBeenSent) return PlanOutcome.Invalid("That tool call may already have been sent. It is not repeated.")
        if (key in notAllowed) return PlanOutcome.Invalid("That tool call is not part of this job.")
        when (val loop = memory.checkAndRecordCompoundMove(WorkingMemory.domFingerprint(shown), key, "tool call", "I keep calling \"$toolName\" and it gets me no further. What should I do?")) {
            is LoopDecision.WarnOnce -> return PlanOutcome.LoopWarning(loop.message)
            is LoopDecision.Stuck -> return PlanOutcome.Unsure(loop.reason, loop.question)
            LoopDecision.Proceed -> Unit
        }
        memory.keepNote(noted)
        val planned = PlannedProposal(
            proposal = ProposalMessage(id = nextId("p"), observation = shown.id, action = "invoke_tool", tool = toolName, arguments = args),
            step = ActionLogEntry("invoke_tool", toolName, args?.toString(), answer.text("expect"), fromPage = shown.title),
            stepKey = key, stepSubmits = toolSubmits(tool),
        )
        if (key !in agreed && (needsThePerson(toolName, maySpend) || needsThePerson(tool.description, maySpend))) {
            if (!host.canConfirm) return PlanOutcome.NeedPerson(cannotConfirmText(listOf(toolName)))
            return PlanOutcome.AskUser("The next step would call ${quoted(toolName)}, and that may be hard to take back. Should I run it?", PersonWaitKind.GRAVE_CONFIRM, "Confirming grave tool call.", planned)
        }
        return PlanOutcome.Propose(planned)
    }

    private fun planSingle(
        action: String, answer: JsonObject, shown: ObservationMessage, host: HostProfile,
        written: String, maySpend: Boolean, askedAgain: Boolean, mayHaveBeenSent: Set<String>, notAllowed: Set<String>,
        agreed: Set<String>, noted: String?, memory: WorkingMemory, nextId: (String) -> String,
    ): PlanOutcome {
        val draft = buildSingleProposal(action, answer, shown) ?: return PlanOutcome.Invalid(invalidRefReason(action, answer.text("ref"), shown))
        val resolvedRef = draft.ref ?: resolveBoxRef(shown.boxes, draft.at)
        val targetEl = resolvedRef?.let { shown.findElement(it) }
        val targetText = if (targetEl == null) resolvedRef?.let { shown.findText(it) } else null
        if ((action == "type" || action == "press") && targetEl?.isSecret == true) {
            return PlanOutcome.Invalid("That is a password field. Only the person fills those in, so ask them.")
        }
        if (action == "type" && draft.text != null && AgentGates.isDummyPii(draft.text, written)) {
            return PlanOutcome.Invalid("Do not invent placeholder personal details; ask the person for the real value.")
        }
        val name = targetEl?.name ?: targetText?.text
        val value = draft.text ?: draft.option ?: draft.key
        val group = targetEl?.group?.takeIf { it.isNotEmpty() }
        val pageSite = site(shown.url)
        val key = when {
            targetEl != null -> actionSafetyKey(pageSite, action, targetEl.role, targetEl.name, value ?: "")
            targetText != null -> actionSafetyKey(pageSite, action, targetText.role, targetText.text, value ?: "")
            else -> "$pageSite|$action|${draft.by ?: draft.url ?: draft.key ?: draft.at?.toString() ?: draft.waitFor?.toString() ?: ""}|${value ?: ""}"
        }
        if (key in mayHaveBeenSent) {
            return if (!askedAgain) PlanOutcome.Invalid("That step may already have been sent. It is not repeated.")
            else PlanOutcome.AskUser("I see no way on except to repeat a step that may already have gone through: ${writeStep(action, name, value)}. I will not repeat it. What should I do?", PersonWaitKind.MODEL_ASK)
        }
        if (key in notAllowed) {
            return if (!askedAgain) PlanOutcome.Invalid("That step is not part of this job. Take a different one, or finish.")
            else PlanOutcome.NeedPerson("This step is outside what the job allows: ${writeStep(action, name, value)}")
        }
        val stillLoading = action == "wait" && shown.load == "loading"
        when (val loop = memory.checkAndRecordSingleMove(WorkingMemory.domFingerprint(shown), action, key, group, stillLoading)) {
            is LoopDecision.WarnOnce -> {
                val osc = memory.detectOscillation()
                return PlanOutcome.LoopWarning(osc?.message ?: loop.message, isOscillation = osc != null)
            }
            is LoopDecision.Stuck -> return PlanOutcome.Unsure(loop.reason, loop.question)
            LoopDecision.Proceed -> Unit
        }
        memory.keepNote(noted)
        val shownAs = if (name == null && draft.at != null) "click at ${draft.at}" else action
        val planned = PlannedProposal(
            proposal = draft.copy(id = nextId("p"), observation = shown.id),
            step = ActionLogEntry(shownAs, name ?: draft.by ?: draft.url, value, answer.text("expect"), group, fromPage = shown.title),
            stepKey = key, stepSubmits = maySubmit(action, draft.key, targetEl),
        )
        if (presses(action, draft.key) && name != null && AgentGates.isCaptchaControl(name)) {
            return if (!host.canHandOver) PlanOutcome.NeedPerson("This page shows a human verification check (${quoted(name)}) that only you can pass.")
            else PlanOutcome.AskUser("This page shows a human verification check (${quoted(name)}). Take the page, pass it, and give it back.", PersonWaitKind.WALL_HANDOFF)
        }
        if (presses(action, draft.key) && name != null && key !in agreed && needsThePerson(name, maySpend)) {
            if (!host.canConfirm) return PlanOutcome.NeedPerson(cannotConfirmText(listOf(name)))
            return PlanOutcome.AskUser("The next step would be ${quoted(name)}, and that may be hard to take back. Should I press it?", PersonWaitKind.GRAVE_CONFIRM, held = planned)
        }
        return PlanOutcome.Propose(planned)
    }

    private fun invalidRefReason(action: String, badRef: String?, shown: ObservationMessage): String {
        if (badRef == null) return "That $action is missing what it needs."
        if (shown.elements.isEmpty()) return "The control $badRef is not on this page (this page has 0 controls — use \"back\", \"scroll\", \"finish\", or \"ask\")."
        val valid = shown.elements.take(6).joinToString(", ") { "${it.ref} ${quoted(it.name)}" }
        return "The control $badRef is not on this page, or $action cannot be used on it. Valid controls: $valid."
    }

    private fun buildBatchStep(action: String, raw: JsonObject, shown: ObservationMessage): BatchStep? {
        val d = buildSingleProposal(action, raw, shown) ?: return null
        return BatchStep(action, d.ref, d.at, d.text, d.clear, d.option, d.key, d.modifiers)
    }

    private fun buildSingleProposal(action: String, answer: JsonObject, shown: ObservationMessage): ProposalMessage? {
        val controls = shown.elements.map { it.ref }.toSet()
        val readable = controls + shown.text.map { it.ref }
        val ref = answer.text("ref")
        return when (action) {
            "click", "hover" -> if (ref != null) { if (ref in controls) ProposalMessage(action = action, ref = ref) else null }
                else parseValidPoint(answer["at"], shown.picture)?.let { ProposalMessage(action = action, at = it) }
            "type" -> answer.text("text")?.takeIf { ref != null && ref in controls }?.let { ProposalMessage(action = action, ref = ref, text = it, clear = if (answer.flag("clear")) true else null) }
            "select" -> answer.text("option")?.takeIf { ref != null && ref in controls }?.let { ProposalMessage(action = action, ref = ref, option = it) }
            "press" -> {
                val key = answer.text("key")?.takeIf { it.isNotEmpty() && it.length <= 32 } ?: return null
                if (ref != null && ref !in controls) return null
                val mods = (answer["modifiers"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }?.filter { it in MODIFIERS }?.distinct()?.takeIf { it.isNotEmpty() }
                ProposalMessage(action = action, key = key, ref = ref, modifiers = mods)
            }
            "read" -> ref?.takeIf { it in readable }?.let { ProposalMessage(action = action, ref = it) }
            "scroll" -> if (ref != null) { if (ref in readable) ProposalMessage(action = action, ref = ref) else null }
                else answer.text("by")?.takeIf { it == "page" || it == "-page" }?.let { ProposalMessage(action = action, by = it) }
            "wait" -> {
                val w = answer["for"] as? JsonPrimitive ?: return null
                if (if (w.isString) w.content == "settled" else w.intOrNull in 1..10000) ProposalMessage(action = action, waitFor = w) else null
            }
            "navigate" -> answer.text("url")?.takeIf(::isHttpUrl)?.let { ProposalMessage(action = action, url = it) }
            "back" -> ProposalMessage(action = action)
            else -> null
        }
    }

    fun summarizeBatch(current: InFlightStep, result: String, receipts: List<StepReceipt>, maySend: Boolean): BatchReceiptSummary {
        val lines = mutableListOf<String>(); val unclearKeys = mutableSetOf<String>()
        var sent = false; var unclear = false
        if (receipts.isEmpty() && result == "outcome_unknown") unclearKeys += current.parts.map { it.key }
        for (sr in receipts) {
            val part = current.parts.getOrNull(sr.index) ?: continue
            val sends = part.submits == "yes" || (part.submits == "unsure" && maySend)
            val applied = sr.result == "applied"
            if (applied) lines += part.line
            if (applied && sends) sent = true
            if (sr.result == "outcome_unknown" || (applied && sends && sr.effect == "none")) { unclear = true; unclearKeys += part.key }
        }
        return BatchReceiptSummary(lines, sent, unclear, unclearKeys)
    }

    private fun cannotConfirmText(names: List<String>): String =
        "The next step would be ${names.joinToString(" and ") { quoted(it) }}, and that may be hard to take back. " +
            "I cannot do it in this browser. If you want it, press it yourself."
}

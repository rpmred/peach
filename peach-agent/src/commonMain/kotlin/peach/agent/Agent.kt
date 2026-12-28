package peach.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * The agent of spec v2, section 16: a state machine with no waiting of its own.
 *
 * The host gives it one event and sends whatever comes back. Events and messages are the JSON
 * messages of sections 3 to 13. Two more stay between the agent and the host's model adapter.
 * The agent returns `askModel`, which carries the words to show the model in `rules` and
 * `prompt`. The adapter runs the model and answers with `modelAnswer`, whose `text` is the
 * model's own words. [limit] is how many characters that model takes, and [modelLooks] says
 * whether it looks at pictures.
 *
 * It does one thing at a time, so nothing can race with `stop`.
 */
class Agent(private val limit: Int = 6000, private val modelLooks: Boolean = false) {
    private enum class Waiting { Nothing, Observation, Model, Judge, Decision, Receipt, Reply, Person, Get }

    /** One step that was asked for, as "Done so far" will show it. */
    private class Step(val action: String, val target: String?, val value: String?, val expect: String?, val group: String? = null) {
        var note: String? = null
        fun line(withExpectation: Boolean = false) =
            writeStep(action, target, value, note, expect.takeIf { withExpectation }, group)
    }

    private var hostPictures = true
    private var canHandOver = true
    private var canGet = false

    /** Whether the host can confirm a step with a fingerprint or the device lock. */
    private var canConfirm = false
    private var parallelGet = 1
    private var emitStatus = false
    private var canFollow = false

    /** Whether the host has a second, stronger model to ask when this one is not to be trusted. */
    private var hasHelper = false
    private var actions: Set<String> = emptySet()

    private var task: String? = null
    private var words = ""
    /** Everything the person wrote in this job: the task, and each reply in their own words. */
    private var written = ""
    private var surface: String? = null
    private var stepsLeft = 0
    private var lastLook = false
    /** Whether this job may use an account or send anything, so a click that shows nothing may have sent something. */
    private var maySend = false
    private var maySpend = false
    private val maySpendByTask = mutableMapOf<String, Boolean>()
    private val maySendByTask = mutableMapOf<String, Boolean>()
    private var waiting = Waiting.Nothing
    private var personHolds = false
    /** The person had the page while links were read elsewhere, so the last look at it is out of date. */
    private var lookAgain = false
    private var page: JsonObject? = null

    private var proposal: JsonObject? = null
    private var step: Step? = null
    private var stepKey = ""
    private var stepSubmits = "no"

    /** The steps inside the batch that is under way: how each is known, whether it sends, and how it is told. */
    private var stepParts: List<Part> = emptyList()
    private class Part(val key: String, val submits: String, val line: String)
    private val pendingGets = mutableMapOf<String, String>()
    private var personWasAsked = false
    private var wrongTurns = 0
    private val notAllowed = mutableSetOf<String>()

    private var question: String? = null
    private var questionText = ""
    private var questionIsAbout = ""
    private var owedQuestion: String? = null

    /** A step that waits for the person's yes, because it is hard to take back. */
    private var held: JsonObject? = null
    private val agreed = mutableSetOf<String>()

    private var askedAgain = false
    private var lastMove: String? = null
    private var circled = false
    private val mayHaveBeenSent = mutableSetOf<String>()

    /** Whether this job has sent data, or may have. After that a refused answer is not retried. */
    private var sentSomething = false

    /** How often each step was taken from each page, to notice a circle that is longer than one step. */
    private val tried = mutableMapOf<String, Int>()

    /** What the model chose to keep from pages it no longer sees. Its own words, not facts. */
    private val notes = mutableListOf<String>()

    /** The pages this job has left, kept by Peach itself. */
    private val read = mutableListOf<PageRead>()

    /** How often this job's answer has been judged and refused, and the answer now with the judge. */
    private var refusals = 0
    private var answerHeld: String? = null
    private val done = mutableListOf<Step>()
    private var counter = 0

    private val picture get() = modelLooks && hostPictures

    fun on(event: JsonObject): List<JsonObject> {
        val type = event.text("type") ?: return emptyList()
        if (type == "hello") {
            actions = (event["actions"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }.toSet()
            hostPictures = event.flag("picture")
            canHandOver = event.text("handoff") == "live"
            hasHelper = event.flag("helper")
            canGet = event.flag("get")
            canConfirm = (event.text("presence") ?: "none") != "none"
            parallelGet = ((event["parallel_get"] as? JsonPrimitive)?.intOrNull ?: 1).coerceIn(1, 16)
            emitStatus = event.flag("status")
            canFollow = event.flag("follow")
            return emptyList()
        }
        if (type == "grant") {
            // A grant may arrive before its task does, so it is kept by the task it names.
            val about = event.text("task") ?: return emptyList()
            val sends = event.flag("account") || "spend" in event ||
                (event["allows"] as? JsonArray).orEmpty().any { it == JsonPrimitive("submit") }
            maySendByTask[about] = sends
            maySpendByTask[about] = "spend" in event
            if (about == task) { maySend = sends; maySpend = "spend" in event }
            return emptyList()
        }
        if (type == "task") return begin(event)
        val current = task ?: return emptyList()
        return when (type) {
            "stop" -> if (event.text("task") == current) stopped(event.text("reason") ?: "person") else emptyList()
            "surface" -> surfaceChanged(event)
            "observation" -> seen(event)
            "get_result" -> gotResult(event)
            "modelAnswer" -> answered(event)
            "decision" -> decided(event)
            "receipt" -> received(event)
            "reply" -> replied(event)
            "control" -> control(event)
            "handoff" -> handedOver(event)
            "user_action" -> userActed(event)
            else -> emptyList()
        }
    }

    private fun begin(event: JsonObject): List<JsonObject> {
        val id = event.text("id") ?: return emptyList()
        if (task != null) return listOf(message("error") {
            put("about", id); put("code", "busy"); put("text", "One task at a time. Another task is still running.")
        })
        val steps = ((event["limits"] as? JsonObject)?.get("steps") as? JsonPrimitive)?.intOrNull
        if (steps == null || steps < 1) return listOf(message("error") {
            put("about", id); put("code", "malformed"); put("text", "A task needs a limit on its steps.")
        })
        task = id
        words = event.text("text") ?: ""
        written = words
        surface = event.text("surface")
        stepsLeft = steps
        lastLook = false; maySend = maySendByTask[id] ?: false; maySpend = maySpendByTask[id] ?: false; wrongTurns = 0; personHolds = false; lookAgain = false
        page = null; proposal = null; step = null; personWasAsked = false
        question = null; owedQuestion = null
        askedAgain = false; lastMove = null; circled = false
        mayHaveBeenSent.clear(); sentSomething = false; notAllowed.clear(); done.clear(); tried.clear(); notes.clear(); read.clear(); pendingGets.clear(); refusals = 0; answerHeld = null; held = null; agreed.clear()
        if (surface != null) return observe()
        // No page was shared. The job starts at an address in the person's own words, and a model
        // is never asked for one, because models make addresses up.
        address(words, bare = false)?.let { return open(it) }
        waiting = Waiting.Reply
        questionIsAbout = "start"
        return listOf(ask("Which page should I start from? Give me its address."))
    }

    private fun surfaceChanged(event: JsonObject): List<JsonObject> {
        val id = event.text("surface") ?: return emptyList()
        if (event.text("state") == "closed" && id == surface) {
            surface = null
            page = null
            return finish("stopped", "The page was closed before the task finished.")
        }
        if (surface == null && event.text("owner") == "agent") surface = id
        return emptyList()
    }

    private fun gotResult(event: JsonObject): List<JsonObject> {
        if (waiting != Waiting.Get) return emptyList()
        val id = event.text("id") ?: return emptyList()
        val asked = pendingGets.remove(id) ?: return emptyList()
        val url = event.text("url") ?: ""
        val outcome = event.text("outcome") ?: "unknown"
        val title = event.text("title") ?: site(url)
        val body = event.text("text")?.takeIf { it.isNotBlank() }
        // Only a page that came back with words was read. Anything else is said as it is, so the model
        // cannot take a refusal for an answer.
        if (outcome == "usable" && body != null) {
            read.removeAll { it.url == url }
            read += PageRead(url, oneLine(title, 120), body.take(8000))
            if (read.size > 8) read.removeAt(0)
        }
        done += Step("get", asked, null, null).apply {
            if (outcome != "usable") note = "not read: $outcome" else if (body == null) note = "not read: the page had no text"
        }
        return when {
            pendingGets.isNotEmpty() -> emptyList()
            // What was read is kept. The page is the person's, so the agent waits for it.
            personHolds -> { waiting = Waiting.Person; emptyList() }
            lookAgain -> observe()
            else -> askModel()
        }
    }

    private fun userActed(event: JsonObject): List<JsonObject> {
        if (surface == null || event.text("surface") != surface) return emptyList()
        val action = event.text("action") ?: return emptyList()
        val name = event.text("name")?.takeIf { it.isNotEmpty() }
        val group = event.text("group")?.takeIf { it.isNotEmpty() }
        val submitted = event.flag("submitted") || action == "submit"
        if (submitted) {
            sentSomething = true
            // What the person sent counts as sent: the agent does not press the same control again.
            if (name != null) mayHaveBeenSent += "${site(page?.text("url") ?: "")}|click|${event.text("role") ?: ""}|${oneLine(name, 120)}|"
        }
        done += Step("person $action", name, null, null, group)
        lastMove = null
        circled = false
        tried.clear()
        // Section 8b: only when the agent stopped because it was unsure does a press by the person set it
        // going again. Not after typing or sending, and never while the person holds the page, as in a
        // sign-in: then only the host says that the page is the agent's again.
        val follows = canFollow && waiting == Waiting.Person && questionIsAbout == "unsure"
        if (!follows || personHolds || submitted || action == "type") return emptyList()
        return withStatus("working", "Continuing after your step.") + observe()
    }

    /**
     * The agent is unsure. Where the host can show that and report what the person does, it waits and
     * asks nothing (section 8b). Any other host gets a question, or the job would stop without a word.
     */
    private fun unsure(reason: String, question: String): List<JsonObject> {
        if (emitStatus && canFollow) {
            waiting = Waiting.Person
            questionIsAbout = "unsure"
            return withStatus("unsure", reason)
        }
        waiting = Waiting.Reply
        questionIsAbout = "model"
        return withStatus("unsure", reason) + listOf(ask(question))
    }

    private fun open(url: String): List<JsonObject> {
        step = Step("open", url, null, null)
        stepKey = "open|$url"
        stepSubmits = "no"
        return send(message("open") { put("id", next("p")); put("task", task ?: ""); put("url", url) })
    }

    private fun seen(event: JsonObject): List<JsonObject> {
        if (waiting != Waiting.Observation) return emptyList()
        if (event.text("surface") != surface) return emptyList()
        // A page that is being left is kept, the newest copy of each address and the last six.
        page?.let { before ->
            if (before.text("url") != event.text("url")) {
                read.removeAll { it.url == before.text("url") }
                read += pageRead(before)
                if (read.size > 6) read.removeAt(0)
            }
        }
        // The page now on screen is shown in full, so its older copy is not shown beside it.
        read.removeAll { it.url == event.text("url") }
        page = event
        askedAgain = false
        val barrier = event["barrier"] as? JsonObject
        return when (val kind = barrier?.text("kind") ?: "unknown") {
            // A dead link is a wrong turn, not a refusal: the agent can go back and try another way.
            "none", "missing" -> askModel()
            // A wall meant for a person. The agent never tries to pass it: the person takes the page.
            "login", "captcha", "challenge", "interstitial" -> {
                if (!canHandOver) return finish("needs_person", "This page shows a $kind that only you can pass, and this browser cannot hand you the page.")
                waiting = Waiting.Person
                questionIsAbout = "wall"
                listOf(ask("This page shows a $kind that only you can pass. Take the page, pass it, and give it back.", "handoff"))
            }
            else -> {
                val status = (barrier?.get("status") as? JsonPrimitive)?.intOrNull
                finish("blocked", "The site answered with $kind" + (status?.let { " (HTTP $it)" } ?: "") + ".")
            }
        }
    }

    private fun answered(event: JsonObject): List<JsonObject> {
        if (waiting == Waiting.Judge) return judgedBy(event)
        if (waiting != Waiting.Model) return emptyList()
        val shown = page ?: return emptyList()
        // An answer about an older page is dropped: the page changed while the model was thinking.
        if (event.text("observation") != shown.text("id")) return emptyList()
        val said = readAnswer(event.text("text") ?: "") ?: return invalid("It was not one JSON object with an action.")
        // Settled first, so every check below is made on the step that would really be taken.
        val answer = settle(said, shown)
        val action = answer.text("action") ?: return invalid("It names no action.")
        val noted = said.text("note")?.let { oneLine(it, 200) }?.takeIf { it.isNotEmpty() }
        if (action == "finish") {
            val text = answer.text("text") ?: return invalid("A finish needs its answer in text.")
            // Every answer is judged once more before the person sees it, as Browser Use and Skyvern do.
            return askJudge(text)
        }
        if (action == "ask") {
            val text = answer.text("text") ?: return invalid("An ask needs its question in text.")
            keep(noted)
            waiting = Waiting.Reply
            questionIsAbout = "model"
            return listOf(ask(text))
        }
        // The limit on steps has been reached. This look was only for an answer.
        if (lastLook) {
            if (askedAgain) return finish("stopped", "The limit on steps was reached. The last step: ${done.lastOrNull()?.line() ?: "none"}")
            askedAgain = true
            return askModel("No steps are left. Finish if the page shows the answer, or ask.")
        }
        if (action == "get") {
            if (!canGet) return invalid("This browser cannot run get.")
            if (maySend) return invalid("get is only for public signed-out pages.")
            fun list(field: String) = (answer[field] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
            // Links go by ref, and the host looks up where they lead. The model never sees an address, so one
            // that it writes itself is made up, or carries text from a page to a stranger. Only an address
            // that the person wrote, in the task or in a reply, may be used as it is.
            val links = (listOfNotNull(answer.text("ref")) + list("refs")).distinct().map { ref ->
                val link = objects(shown["elements"]).firstOrNull { it.text("ref") == ref }
                val name = link?.text("name") ?: ""
                if (link == null || link.text("role") != "link") return invalid("$ref is not a link on this page.")
                if (needsThePerson(name, maySpend)) return invalid("get may not open ${quoted(name)}.")
                name to ref
            }
            val given = (listOfNotNull(answer.text("url")) + list("urls")).filter(::isWeb).distinct()
            given.firstOrNull { it.trimEnd('/') !in written }?.let {
                return invalid("get takes the refs of links on this page, or an address that the person wrote.")
            }
            val wanted = (links + given.map { it to null }).take(parallelGet.coerceAtMost(stepsLeft.coerceAtLeast(1)))
            if (wanted.isEmpty()) return invalid("get needs the refs of links on this page.")
            keep(noted)
            waiting = Waiting.Get
            pendingGets.clear()
            val msgs = wanted.map { (what, ref) ->
                val gid = next("get")
                pendingGets[gid] = what
                used()
                message("get") {
                    put("id", gid); put("task", task ?: "")
                    if (ref == null) put("url", what) else { put("observation", shown.text("id") ?: ""); put("ref", ref) }
                }
            }
            return withStatus("working", "Reading ${wanted.size} page(s).") + msgs
        }
        if (action !in actions) return invalid("This browser cannot do \"$action\".")

        if (action == "batch") return handleBatch(answer, shown, noted)
        if (action == "invoke_tool") return handleInvokeTool(answer, shown, noted)

        val needs = fields(action, answer, shown) ?: return invalid(
            answer.text("ref")?.let { "The control $it is not on this page, or $action cannot be used on it." }
                ?: "That $action is missing what it needs."
        )
        // A ref means something only inside this page, so a control is known by what it is.
        val ref = needs.text("ref") ?: (needs["at"] as? JsonArray)?.let { land(shown, it) }
        val target = objects(shown["elements"]).firstOrNull { it.text("ref") == ref }
            ?: objects(shown["text"]).firstOrNull { it.text("ref") == ref }
        if (action == "type" && target.flag("secret")) return invalid("That is a password field. Only the person fills those in, so ask them.")
        if (action == "press" && target.flag("secret")) return invalid("That is a password field. Only the person fills those in, so ask them.")
        val name = target?.let { it.text("name") ?: it.text("text") ?: "" }
        val value = needs.text("text") ?: needs.text("option") ?: needs.text("key")
        val group = target?.text("group")?.takeIf { it.isNotEmpty() }
        val what = when {
            target != null -> "${target.text("role")}|${oneLine(name ?: "", 120)}"
            else -> needs.text("by") ?: needs.text("url") ?: needs.text("key") ?: needs["at"]?.toString() ?: needs["for"]?.toString() ?: ""
        }
        val key = "${site(shown.text("url") ?: "")}|$action|$what|${value ?: ""}"
        // By name alone, without what the control belongs to: that is often a heading, which the page
        // can change after a payment went out. Better to refuse a second "Pay" than to press it twice.
        if (key in mayHaveBeenSent) {
            if (!askedAgain) return invalid("That step may already have been sent. It is not repeated.")
            waiting = Waiting.Reply
            questionIsAbout = "model"
            return listOf(ask("I see no way on except to repeat a step that may already have gone through: ${writeStep(action, name, value)}. I will not repeat it. What should I do?"))
        }
        // Told once that the job does not allow it. A model that insists needs a person, not another try.
        if (key in notAllowed) {
            if (!askedAgain) return invalid("That step is not part of this job. Take a different one, or finish.")
            return finish("needs_person", "This step is outside what the job allows: ${writeStep(action, name, value)}")
        }
        val move = fingerprint(shown) + key + "|" + oneLine(group ?: "", 120)
        // Waiting again for a page that is still loading is not going in a circle.
        val stillLoading = action == "wait" && shown.text("load") == "loading"
        // The same step from the same page for the third time is a circle too, however many
        // other steps lay between. Scrolling and waiting may rightly be repeated.
        val times = if (action in setOf("scroll", "wait")) 0 else tried[move] ?: 0
        val often = times >= 2
        if ((move == lastMove && !stillLoading) || often) {
            // Told once already, just now or before some other steps.
            if (circled || times > 2) {
                return unsure("Repeating the same step without progress.", "I keep taking the same step and it gets me no further. What should I do?")
            }
            circled = true
            if (often) tried[move] = times + 1
            return askModel(
                if (often) "You have taken that same step from this same page twice already. Take a different step, finish, or ask."
                else "You tried that step and the page did not change. Try something else."
            )
        }
        circled = false
        lastMove = move
        tried[move] = (tried[move] ?: 0) + 1
        keep(noted)
        val shownAs = if (name == null && needs["at"] != null) "click at ${needs["at"]}" else action
        step = Step(shownAs, name ?: needs.text("by") ?: needs.text("url"), value, answer.text("expect"), group)
        stepKey = key
        stepSubmits = maySubmit(action, needs.text("key"), target)
        stepParts = emptyList()
        val proposal = message("proposal") {
            put("id", next("p")); put("observation", shown.text("id") ?: ""); put("action", action)
            for ((field, content) in needs) put(field, content)
        }
        // Something that is hard to take back is the person's to decide, whatever the page says.
        if (presses(action, needs.text("key")) && name != null && key !in agreed && needsThePerson(name, maySpend)) {
            if (!canConfirm) return cannotConfirm(listOf(name))
            held = proposal
            waiting = Waiting.Reply
            questionIsAbout = "outside"
            return listOf(ask("The next step would be ${quoted(name)}, and that may be hard to take back. Should I press it?"))
        }
        return send(proposal)
    }

    /**
     * A step that is hard to take back, in a browser with no way to confirm it. Its guard refuses the step
     * whatever the person answers, so the agent does not ask a question whose yes changes nothing.
     */
    private fun cannotConfirm(names: List<String>): List<JsonObject> = finish(
        "needs_person",
        "The next step would be ${names.joinToString(" and ") { quoted(it) }}, and that may be hard to take back. " +
            "I cannot do it in this browser. If you want it, press it yourself.",
    )

    private fun handleBatch(answer: JsonObject, shown: JsonObject, noted: String?): List<JsonObject> {
        val rawSteps = objects(answer["steps"])
        if (rawSteps.isEmpty() || rawSteps.size > 20) return invalid("A batch needs between 1 and 20 steps.")
        val pageSite = site(shown.text("url") ?: "")
        val cleaned = mutableListOf<JsonObject>()
        var combinedSubmits = "no"
        val graveTargets = mutableListOf<String>()
        val parts = mutableListOf<Part>()
        val summaryParts = mutableListOf<String>()

        for ((idx, raw) in rawSteps.withIndex()) {
            val settled = settle(raw, shown)
            val subAction = settled.text("action")
            if (subAction !in setOf("click", "type", "select", "press")) {
                return invalid("Batch step ${idx + 1} uses unsupported action \"${subAction ?: ""}\".")
            }
            val subFields = fields(subAction!!, settled, shown)
                ?: return invalid("Batch step ${idx + 1} ($subAction) is missing valid fields or ref.")
            val ref = subFields.text("ref") ?: (subFields["at"] as? JsonArray)?.let { land(shown, it) }
            val target = objects(shown["elements"]).firstOrNull { it.text("ref") == ref }
            if ((subAction == "type" || subAction == "press") && target.flag("secret")) {
                return invalid("Batch step ${idx + 1} targets a password field. Only the person fills those in.")
            }
            val name = target?.text("name") ?: ""
            val value = subFields.text("text") ?: subFields.text("option") ?: subFields.text("key")
            val subKey = "$pageSite|$subAction|${target?.text("role") ?: ""}|${oneLine(name, 120)}|${value ?: ""}"
            if (subKey in mayHaveBeenSent) {
                return invalid("Batch step ${idx + 1} may already have been sent. It is not repeated.")
            }
            if (subKey in notAllowed) {
                return invalid("Batch step ${idx + 1} is not part of this job.")
            }
            val sub = maySubmit(subAction, subFields.text("key"), target)
            if (sub == "yes") combinedSubmits = "yes"
            else if (sub == "unsure" && combinedSubmits == "no") combinedSubmits = "unsure"
            if (presses(subAction, subFields.text("key")) && name.isNotEmpty() && subKey !in agreed && needsThePerson(name, maySpend)) {
                graveTargets += name
            }
            summaryParts += writeStep(subAction, name.ifEmpty { null }, value)
            parts += Part(subKey, sub, summaryParts.last())
            cleaned += buildJsonObject {
                put("action", subAction)
                for ((k, v) in subFields) put(k, v)
            }
        }

        val batchKey = "$pageSite|batch|${summaryParts.joinToString(";")}"
        val move = fingerprint(shown) + batchKey
        if (move == lastMove) {
            if (circled) {
                return unsure("Repeating the same batch without progress.", "I keep taking the same batch and it gets me no further. What should I do?")
            }
            circled = true
            return askModel("You tried that same batch and the page did not change. Try something else.")
        }
        circled = false
        lastMove = move
        keep(noted)
        step = Step("batch", "${cleaned.size} steps", summaryParts.joinToString("; "), answer.text("expect"))
        stepKey = batchKey
        stepSubmits = combinedSubmits
        stepParts = parts
        val proposal = message("proposal") {
            put("id", next("p"))
            put("observation", shown.text("id") ?: "")
            put("action", "batch")
            putJsonArray("steps") { cleaned.forEach { add(it) } }
        }
        if (graveTargets.isNotEmpty() && batchKey !in agreed) {
            held = proposal
            waiting = Waiting.Reply
            questionIsAbout = "outside"
            if (!canConfirm) return cannotConfirm(graveTargets.distinct())
            // Every such step is named, because one yes lets them all through.
            val named = graveTargets.distinct().joinToString(" and ") { quoted(it) }
            return withStatus("waiting_person", "Confirming a step that is hard to take back.") +
                listOf(ask("The next steps include $named, and that may be hard to take back. Should I take them?"))
        }
        return send(proposal)
    }

    private fun handleInvokeTool(answer: JsonObject, shown: JsonObject, noted: String?): List<JsonObject> {
        val toolName = answer.text("tool") ?: return invalid("invoke_tool requires a tool name.")
        val tool = objects(shown["tools"]).firstOrNull { it.text("name") == toolName }
            ?: return invalid("Tool \"$toolName\" is not offered on this page.")
        val args = answer["arguments"] as? JsonObject
        val pageSite = site(shown.text("url") ?: "")
        val key = "$pageSite|invoke_tool|$toolName|${args?.toString() ?: ""}"
        if (key in mayHaveBeenSent) return invalid("That tool call may already have been sent. It is not repeated.")
        if (key in notAllowed) return invalid("That tool call is not part of this job.")
        val move = fingerprint(shown) + key
        if (move == lastMove) {
            if (circled) {
                return unsure("Repeating the same tool call without progress.", "I keep calling \"$toolName\" and it gets me no further. What should I do?")
            }
            circled = true
            return askModel("You tried that tool call and the page did not change. Try something else.")
        }
        circled = false
        lastMove = move
        keep(noted)
        step = Step("invoke_tool", toolName, args?.toString(), answer.text("expect"))
        stepKey = key
        // What a site says about its own tool is not proof that the tool sends nothing.
        stepSubmits = toolSubmits(tool)
        stepParts = emptyList()
        val proposal = message("proposal") {
            put("id", next("p"))
            put("observation", shown.text("id") ?: "")
            put("action", "invoke_tool")
            put("tool", toolName)
            args?.let { put("arguments", it) }
        }
        val desc = tool.text("description") ?: ""
        if (key !in agreed && (needsThePerson(toolName, maySpend) || needsThePerson(desc, maySpend))) {
            held = proposal
            waiting = Waiting.Reply
            questionIsAbout = "outside"
            return withStatus("waiting_person", "Confirming grave tool call.") +
                listOf(ask("The next step would call ${quoted(toolName)}, and that may be hard to take back. Should I run it?"))
        }
        return send(proposal)
    }

    /** The fields a page action needs, taken from the model's answer, or null if they are wrong. */
    private fun fields(action: String, answer: JsonObject, shown: JsonObject): JsonObject? {
        val controls = refs(shown["elements"])
        val readable = controls + refs(shown["text"])
        val ref = answer.text("ref")
        return when (action) {
            "click", "hover" -> when {
                ref != null -> if (ref in controls) buildJsonObject { put("ref", ref) } else null
                else -> point(answer["at"], shown["picture"] as? JsonObject)?.let { buildJsonObject { put("at", it) } }
            }
            "type" -> answer.text("text")?.takeIf { ref != null && ref in controls }
                ?.let {
                    buildJsonObject {
                        put("ref", ref)
                        put("text", it)
                        if (answer.flag("clear")) put("clear", true)
                    }
                }
            "select" -> answer.text("option")?.takeIf { ref != null && ref in controls }
                ?.let { buildJsonObject { put("ref", ref); put("option", it) } }
            "press" -> {
                val key = answer.text("key")?.takeIf { it.isNotEmpty() && it.length <= 32 } ?: return null
                if (ref != null && ref !in controls) return null
                val mods = (answer["modifiers"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
                    ?.filter { it in setOf("shift", "ctrl", "alt", "meta") }?.distinct()
                buildJsonObject {
                    put("key", key)
                    ref?.let { put("ref", it) }
                    if (!mods.isNullOrEmpty()) putJsonArray("modifiers") { mods.forEach { add(it) } }
                }
            }
            "read" -> ref?.takeIf { it in readable }?.let { buildJsonObject { put("ref", it) } }
            "scroll" -> when {
                ref != null -> if (ref in readable) buildJsonObject { put("ref", ref) } else null
                else -> answer.text("by")?.takeIf { it == "page" || it == "-page" }?.let { buildJsonObject { put("by", it) } }
            }
            "wait" -> {
                val wait = answer["for"] as? JsonPrimitive
                when {
                    wait == null -> null
                    wait.isString -> if (wait.content == "settled") buildJsonObject { put("for", "settled") } else null
                    else -> wait.intOrNull?.takeIf { it in 1..10000 }?.let { buildJsonObject { put("for", it) } }
                }
            }
            "navigate" -> answer.text("url")?.takeIf(::isWeb)?.let { buildJsonObject { put("url", it) } }
            "back" -> buildJsonObject { }
            else -> null
        }
    }

    private fun decided(event: JsonObject): List<JsonObject> {
        if (waiting != Waiting.Decision || event.text("proposal") != proposal?.text("id")) return emptyList()
        val sent = step ?: return emptyList()
        return when (val decision = event.text("decision")) {
            "ready" -> {
                // If the person was asked, this is their yes.
                personWasAsked = false
                waiting = Waiting.Receipt
                emptyList()
            }
            // The host is asking the person. Its next decision for this proposal follows.
            "needs_approval", "needs_presence" -> {
                personWasAsked = true
                emptyList()
            }
            "denied" -> {
                val refused = if (personWasAsked) "This step was not confirmed: " else "This step is outside what the job allows: "
                // A no from the person ends the job. A wrong button on a public page is forgiven once.
                if (personWasAsked || surface == null || ++wrongTurns > 1) return finish("needs_person", refused + sent.line())
                notAllowed += stepKey
                sent.note = "not done: this job does not allow it"
                done += sent
                used()
                look()
            }
            "stale", "unavailable" -> {
                if (surface == null) return finish("failed", "The first page could not be opened: ${sent.line()}")
                sent.note = if (decision == "stale") "not done: the page had changed" else "not done: not possible on this page"
                done += sent
                if (decision == "stale") lastMove = null
                // A refusal uses up a step too, or a page that keeps changing would go on for ever.
                used()
                look()
            }
            else -> emptyList()
        }
    }

    private fun received(event: JsonObject): List<JsonObject> {
        val sent = step ?: return emptyList()
        if (proposal == null || event.text("proposal") != proposal?.text("id")) return emptyList()
        if (waiting != Waiting.Receipt && waiting != Waiting.Decision) return emptyList()
        val wasOpen = proposal?.text("type") == "open"
        val result = event.text("result")
        val stepReceipts = objects(event["steps"])
        val anyStepUnknown = stepReceipts.any { it.text("result") == "outcome_unknown" }
        val halfway = partsDone(result, stepReceipts)
        val nothingSeen = result == "applied" && event.text("effect") == "none"
        val sends = stepSubmits == "yes" || (stepSubmits == "unsure" && maySend)
        // Data may have gone out with nothing to see. Section 7 counts that as not knowing.
        val unknown = result == "outcome_unknown" || anyStepUnknown || halfway.unclear || (nothingSeen && sends)
        if (unknown || halfway.sent || (result == "applied" && sends)) sentSomething = true
        event.text("new_surface")?.takeIf { it.isNotEmpty() }?.let { surface = it }
        event.text("output")?.takeIf { it.isNotBlank() }?.let { output ->
            val label = sent.target ?: sent.action
            val src = "tool:$label#${page?.text("url") ?: ""}"
            read.removeAll { it.url == src }
            read += PageRead(src, label, output.take(4000))
            if (read.size > 8) read.removeAt(0)
        }
        proposal = null
        // The person was asked and no yes followed: a no, or a fingerprint that did not match.
        if (result == "failed" && personWasAsked && event["presence"] == null) {
            sent.note = "not done: not confirmed"
            done += sent
            return finish("needs_person", "This step was not confirmed: ${writeStep(sent.action, sent.target, sent.value)}")
        }
        sent.note = when {
            unknown -> "may or may not have been sent"
            // Said as it is, or the model takes the first steps a second time.
            result != "applied" && halfway.lines.isNotEmpty() ->
                "stopped partway, only this was done: " + halfway.lines.joinToString("; ")
            result == "applied" && event["matches"] == JsonPrimitive(false) -> "the field does not hold it"
            nothingSeen -> "nothing on the page changed"
            result == "applied" -> null
            result == "interrupted" -> "not done: interrupted"
            else -> "not done: it did not reach the page"
        }
        done += sent
        if (unknown) mayHaveBeenSent += stepKey
        // A scroll moved the page even if it is listed the same way, so the next one is no circle.
        if (event.text("effect") == "scrolled") lastMove = null
        used()
        if (wasOpen && (result != "applied" || surface == null)) {
            return finish("failed", "The first page could not be opened: ${sent.line()}")
        }
        if (unknown) {
            val text = "I could not tell whether this went through: ${sent.line()}. I will not repeat it. Shall I carry on?"
            // The person has the page. The question waits until they give it back.
            if (personHolds) {
                owedQuestion = text
                waiting = Waiting.Person
                return emptyList()
            }
            waiting = Waiting.Reply
            questionIsAbout = "unknown"
            return listOf(ask(text))
        }
        return look()
    }

    /** What is known about the steps inside a batch once its receipt is in. */
    private class Halfway(val lines: List<String>, val sent: Boolean, val unclear: Boolean)

    private fun partsDone(result: String?, receipts: List<JsonObject>): Halfway {
        val lines = mutableListOf<String>()
        var sent = false
        var unclear = false
        // No word on the single steps after an unclear batch: any of them may have gone through.
        if (receipts.isEmpty() && result == "outcome_unknown") mayHaveBeenSent += stepParts.map { it.key }
        for (receipt in receipts) {
            val part = stepParts.getOrNull((receipt["index"] as? JsonPrimitive)?.intOrNull ?: -1) ?: continue
            val sends = part.submits == "yes" || (part.submits == "unsure" && maySend)
            val applied = receipt.text("result") == "applied"
            if (applied) lines += part.line
            if (applied && sends) sent = true
            if (receipt.text("result") == "outcome_unknown" || (applied && sends && receipt.text("effect") == "none")) {
                unclear = true
                mayHaveBeenSent += part.key
            }
        }
        return Halfway(lines, sent, unclear)
    }

    private fun replied(event: JsonObject): List<JsonObject> {
        if (event.text("to") != question) return emptyList()
        val answer = event.text("answer")
        val said = if (answer == "text") event.text("text") ?: "" else answer ?: ""
        if (answer == "text") written += "\n" + said
        if (questionIsAbout == "wall") {
            // A yes changes nothing by itself: only the host giving the page back does. Until then a no still counts.
            if (answer == "no") return finish("needs_person", "The page needs something only you can do, and you chose not to.")
            if (answer == "text") done += Step("ask", questionText, said, null)
            return emptyList()
        }
        // A reply still counts when the person holds the page. It is used once the page is back.
        if (waiting != Waiting.Reply) return emptyList()
        question = null
        when (questionIsAbout) {
            "start" -> {
                val url = address(said, bare = true) ?: return finish("needs_person", "I need the address of a web page to start from.")
                return open(url)
            }
            "outside" -> {
                val waited = held
                held = null
                // Only a plain yes lets it through. Anything else is read by the model first.
                if (answer == "yes") agreed += stepKey
                // While the person holds the page nothing moves on it. Their yes is kept for afterwards.
                if (answer == "yes" && !personHolds && waited != null && waited.text("observation") == page?.text("id")) return send(waited)
                if (answer == "no") notAllowed += stepKey
                step?.let {
                    it.note = when (answer) {
                        "no" -> "not done: the person said no"
                        "yes" -> "not done yet: the person said yes"
                        else -> "not done: the person was asked"
                    }
                    done += it
                }
                step = null
                // A question uses up a step too, or a model that insists would ask for ever.
                used()
                if (answer == "text") done += Step("ask", questionText, said, null)
            }
            "unknown" -> when (answer) {
                "no" -> return finish("stopped", "Stopped at your word. The last step: ${done.lastOrNull()?.line() ?: "none"}")
                // The person's own words are not a yes. The model reads them before anything else happens.
                "text" -> done += Step("ask", questionText, said, null)
            }
            else -> done += Step("ask", questionText, said, null)
        }
        // The person has spoken, so a step they ask for is not held up by what came before.
        lastMove = null
        circled = false
        tried.clear()
        return look()
    }

    private fun control(event: JsonObject): List<JsonObject> {
        // With no page of its own yet, no page is the agent's to lose or get back.
        if (surface == null || event.text("surface") != surface) return emptyList()
        return when (event.text("holder")) {
            "user" -> {
                personHolds = true
                lookAgain = true
                // Whatever the model was asked is void: the page is no longer the one it saw.
                if (waiting == Waiting.Model || waiting == Waiting.Judge || waiting == Waiting.Observation) waiting = Waiting.Person
                emptyList()
            }
            // Only the host says the page is the agent's again, and the agent looks before it acts.
            "agent" -> {
                personHolds = false
                val owed = owedQuestion
                when {
                    owed != null -> {
                        owedQuestion = null
                        waiting = Waiting.Reply
                        questionIsAbout = "unknown"
                        listOf(ask(owed))
                    }
                    waiting == Waiting.Person -> {
                        if (questionIsAbout == "wall") question = null
                        observe()
                    }
                    else -> emptyList()
                }
            }
            else -> emptyList()
        }
    }

    private fun handedOver(event: JsonObject): List<JsonObject> {
        if (event.text("to") != "user" || event.text("surface") != surface) return emptyList()
        if (event.text("result") == "live") {
            personHolds = true
            lookAgain = true
            if (waiting == Waiting.Model || waiting == Waiting.Judge || waiting == Waiting.Observation) waiting = Waiting.Person
            return emptyList()
        }
        // The host could not hand the page over, so nobody can pass the wall the agent is waiting at.
        return if (waiting == Waiting.Person && questionIsAbout == "wall") {
            finish("needs_person", "This page needs something only you can do, and this browser could not hand you the page.")
        } else emptyList()
    }

    private fun stopped(reason: String): List<JsonObject> {
        val sent = step
        val last = when {
            proposal != null && sent != null && waiting == Waiting.Receipt -> "${sent.line()} was on its way, and whether it happened is not known."
            proposal != null && sent != null -> "${sent.line()} was asked for and had not started."
            done.isNotEmpty() -> done.last().line()
            else -> "Nothing had been done."
        }
        val why = if (reason == "limit") "A limit was reached." else "You stopped it."
        return finish("stopped", "$why The last step: $last")
    }

    private fun invalid(reason: String): List<JsonObject> {
        if (askedAgain) return finish("failed", "The model gave two answers that could not be used. The last problem: $reason")
        askedAgain = true
        return askModel(reason)
    }

    private fun used() {
        stepsLeft--
        // The last step may have produced the answer, so the agent looks once more before stopping.
        if (stepsLeft <= 0) lastLook = true
    }

    /** Look at the page again, unless the person has it. */
    private fun look(): List<JsonObject> {
        if (!personHolds) return observe()
        waiting = Waiting.Person
        questionIsAbout = ""
        return emptyList()
    }

    private fun observe(): List<JsonObject> {
        val on = surface ?: return finish("failed", "No page is open to look at.")
        waiting = Waiting.Observation
        lookAgain = false
        return listOf(message("observe") { put("surface", on); put("limit", limit); put("picture", picture) })
    }

    /** Ask for a judgement of the answer: a separate question, with its own rules, to the stronger model if there is one. */
    private fun askJudge(text: String): List<JsonObject> {
        val shown = page ?: return emptyList()
        waiting = Waiting.Judge
        answerHeld = text
        return listOf(message("askModel") {
            put("observation", shown.text("id") ?: "")
            put("task", words)
            put("rules", JUDGE_RULES)
            put("prompt", writeJudge(words, done.map { it.line(false) }, read, shown, limit, text))
            put("judge", text)
            if (hasHelper) put("helper", true)
        })
    }

    /**
     * The judgement. A yes gives the answer. A first no sends the agent on with the reason, as
     * Skyvern does. A second no, or a judgement that cannot be read, goes to the person with what
     * there was: unsure is said, never hidden.
     */
    private fun judgedBy(event: JsonObject): List<JsonObject> {
        val shown = page ?: return emptyList()
        if (event.text("observation") != shown.text("id")) return emptyList()
        val text = answerHeld ?: return emptyList()
        val said = readAnswer(event.text("text") ?: "", "success")
        // A yes beside a point that is not shown is not a yes.
        val shownAll = objects(said?.get("key_points")).none { (it["shown"] as? JsonPrimitive)?.content == "false" }
        val passed = shownAll && (said?.get("success") as? JsonPrimitive)?.let { !it.isString && it.content == "true" } == true
        if (passed) return finish("done", text, shown.text("id"))
        val why = said?.text("failure_reason")?.let { oneLine(it, 200) }?.takeIf { it.isNotEmpty() }
        refusals += 1
        // Once something was sent, or may have been, "go on" could send it twice. Then the person decides.
        if (said == null || refusals >= 2 || stepsLeft <= 0 || sentSomething) {
            val outcome = if (emitStatus && !sentSomething) "not_sure" else "needs_person"
            return withStatus("unsure", why ?: "Could not verify the answer.") +
                finish(outcome, "I am not sure. What I had was: ${oneLine(text, 300)}" + (why?.let { " The check said: $it" } ?: ""))
        }
        return askModel("A check of your answer ${quoted(oneLine(text, 200))} did not pass: ${(why ?: "it is not shown by the pages read").trimEnd('.')}. Take the next step, or ask.")
    }

    private fun askModel(again: String? = null): List<JsonObject> {
        val shown = page ?: return emptyList()
        waiting = Waiting.Model
        // Only the newest step says what the model expected of it, beside the page that resulted.
        val lines = done.mapIndexed { index, each -> each.line(withExpectation = index == done.lastIndex) }
        return listOf(message("askModel") {
            put("observation", shown.text("id") ?: "")
            put("task", words)
            putJsonArray("done") { lines.forEach { add(it) } }
            put("page", shown)
            put("steps_left", stepsLeft)
            put("rules", rules(picture, actions, hasTools = objects(shown["tools"]).isNotEmpty(), canGet = canGet))
            if (notes.isNotEmpty()) putJsonArray("notes") { notes.forEach { add(it) } }
            val before = read.map { it.line(words) }
            if (before.isNotEmpty()) putJsonArray("read") { before.forEach { add(it) } }
            put("prompt", writePrompt(words, lines, shown, limit, again, notes, before))
            again?.let { put("again", it) }
            // Asked a second time: this goes to the stronger model if there is one. So does the rest of
            // a job whose answer was refused once: in run 52380863629 the judge sent the small model on,
            // was one or two pages short, or had opened all three plans and named the wrong one, and
            // the second no handed all six such jobs to the person.
            if (hasHelper && (again != null || refusals > 0)) put("helper", true)
        })
    }

    /** Keep a note the model made, a few of them and each one once. */
    private fun keep(note: String?) {
        if (note == null || note in notes) return
        notes += note
        if (notes.size > 8) notes.removeAt(0)
    }

    private fun send(what: JsonObject): List<JsonObject> {
        proposal = what
        personWasAsked = false
        waiting = Waiting.Decision
        return listOf(what)
    }

    private fun ask(text: String, wants: String? = null): JsonObject {
        val id = next("q")
        question = id
        questionText = text
        return message("ask") { put("id", id); put("text", text); wants?.let { put("wants", it) } }
    }

    private fun withStatus(state: String, reason: String? = null): List<JsonObject> {
        if (!emitStatus || task == null) return emptyList()
        return listOf(message("status") {
            put("task", task ?: "")
            surface?.let { put("surface", it) }
            put("state", state)
            reason?.let { put("reason", oneLine(it, 500)) }
        })
    }

    private fun finish(outcome: String, text: String, from: String? = null): List<JsonObject> {
        val finished = message("finished") {
            put("task", task ?: ""); put("outcome", outcome); put("text", text)
            from?.let { putJsonArray("from") { add(it) } }
        }
        task = null
        waiting = Waiting.Nothing
        proposal = null
        step = null
        question = null
        owedQuestion = null
        return listOf(finished)
    }

    private fun next(prefix: String) = "$prefix-${++counter}"
}

private fun message(type: String, fill: JsonObjectBuilder.() -> Unit): JsonObject =
    buildJsonObject { put("type", type); fill() }

private fun refs(list: JsonElement?): Set<String> = objects(list).mapNotNull { it.text("ref") }.toSet()

private fun isWeb(url: String) = url.startsWith("https://") || url.startsWith("http://")

/** A web address in the person's words. [bare] also accepts one without https://, as people type them. */
private fun address(words: String, bare: Boolean): String? {
    for (raw in words.split(' ', '\n', '\t')) {
        val word = raw.trim('.', ',', ';', ':', '!', '?', ')', '(', '"', '\'', '<', '>')
        if (isWeb(word) && site(word).contains('.')) return word
        val host = word.substringBefore('/')
        val looksLikeSite = host.contains('.') && host.none { it == '@' } &&
            host.all { it.isLetterOrDigit() || it == '.' || it == '-' } &&
            host.substringAfterLast('.').let { end -> end.length >= 2 && end.all { it.isLetter() } }
        if (looksLikeSite && (bare || host.startsWith("www."))) return "https://$word"
    }
    return null
}

/** A point the model gave, if it lies inside the picture it was shown. */
private fun point(at: JsonElement?, picture: JsonObject?): JsonArray? {
    val pair = at as? JsonArray ?: return null
    if (picture == null || pair.size != 2) return null
    val x = (pair[0] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull ?: return null
    val y = (pair[1] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull ?: return null
    val width = (picture["width"] as? JsonPrimitive)?.doubleOrNull ?: return null
    val height = (picture["height"] as? JsonPrimitive)?.doubleOrNull ?: return null
    return if (x in 0.0..width && y in 0.0..height) pair else null
}

/** The smallest control at a point in the picture, as the host will find it. */
private fun land(page: JsonObject, at: JsonArray): String? {
    val x = (at[0] as? JsonPrimitive)?.doubleOrNull ?: return null
    val y = (at[1] as? JsonPrimitive)?.doubleOrNull ?: return null
    return (page["boxes"] as? JsonObject).orEmpty().mapNotNull { (ref, box) ->
        val sides = (box as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull }
        if (sides == null || sides.size != 4) return@mapNotNull null
        val (left, top, width, height) = sides
        if (x in left..(left + width) && y in top..(top + height)) (width * height) to ref else null
    }.minByOrNull { it.first }?.second
}

/** Enough of a page to tell whether a step changed it: where it is and what it holds. */
private fun fingerprint(page: JsonObject): String =
    (page.text("url") ?: "") + "|" + objects(page["elements"]).joinToString(",") {
        "${it.text("role")}:${it.text("name")}:${it["enabled"]}:${it["filled"]}"
    } + "|" + objects(page["text"]).joinToString(",") { it.text("text") ?: "" } + "|"

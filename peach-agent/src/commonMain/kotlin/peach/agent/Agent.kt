package peach.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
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
 * model's own words. The adapter says how many characters its model takes and whether it
 * looks at pictures.
 *
 * It does one thing at a time, so nothing can race with `stop`.
 */
class Agent(private val limit: Int = 6000, private val picture: Boolean = false) {
    private enum class Waiting { Nothing, Observation, Model, Decision, Receipt, Reply, Person }

    private var actions: Set<String> = emptySet()
    private var task: String? = null
    private var words = ""
    private var surface: String? = null
    private var stepsLeft = 0
    private var waiting = Waiting.Nothing
    private var page: JsonObject? = null
    private var proposal: JsonObject? = null
    private var proposalLine = ""
    private var question: String? = null
    private var questionText = ""
    private var questionIsAbout = ""
    private var askedAgain = false
    private var lastMove: String? = null
    private var circled = false
    private val mayHaveBeenSent = mutableSetOf<String>()
    private val done = mutableListOf<String>()
    private var counter = 0

    fun on(event: JsonObject): List<JsonObject> {
        val type = event.text("type") ?: return emptyList()
        if (type == "hello") {
            actions = (event["actions"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }.toSet()
            return emptyList()
        }
        if (type == "task") return begin(event)
        val current = task ?: return emptyList()
        return when (type) {
            "stop" -> if (event.text("task") == current) stopped(event.text("reason") ?: "person") else emptyList()
            "surface" -> opened(event)
            "observation" -> seen(event)
            "modelAnswer" -> answered(event)
            "decision" -> decided(event)
            "receipt" -> received(event)
            "reply" -> replied(event)
            "control" -> control(event)
            "handoff" -> {
                if (event.text("to") == "user") waiting = Waiting.Person
                emptyList()
            }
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
        surface = event.text("surface")
        stepsLeft = steps
        page = null; proposal = null; question = null
        askedAgain = false; lastMove = null; circled = false
        mayHaveBeenSent.clear(); done.clear()
        if (surface != null) return observe()
        // No page was shared. A model makes addresses up, so the person names the first one.
        waiting = Waiting.Reply
        questionIsAbout = "start"
        return listOf(ask("Which page should I start from? Give me its address."))
    }

    private fun opened(event: JsonObject): List<JsonObject> {
        if (surface != null || event.text("owner") != "agent") return emptyList()
        surface = event.text("surface")
        // The page this task opened now exists. If the agent was waiting to look at it, it looks.
        return if (waiting == Waiting.Observation) observe() else emptyList()
    }

    private fun seen(event: JsonObject): List<JsonObject> {
        if (waiting != Waiting.Observation) return emptyList()
        val on = event.text("surface") ?: return emptyList()
        if (surface == null) surface = on
        if (on != surface) return emptyList()
        page = event
        askedAgain = false
        val barrier = event["barrier"] as? JsonObject
        return when (val kind = barrier?.text("kind") ?: "unknown") {
            "none" -> askModel()
            // A wall meant for a person. The agent never tries to pass it: the person takes the page.
            "login", "captcha", "challenge", "interstitial" -> {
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
        if (waiting != Waiting.Model) return emptyList()
        val shown = page ?: return emptyList()
        // An answer about an older page is dropped: the page changed while the model was thinking.
        if (event.text("observation") != shown.text("id")) return emptyList()
        val answer = readAnswer(event.text("text") ?: "") ?: return invalid("That was not an answer in the form asked for.")
        return when (val action = answer.text("action")) {
            null -> invalid("The answer names no action.")
            "finish" -> {
                val text = answer.text("text") ?: return invalid("A finish needs its answer in text.")
                finish("done", text, shown.text("id"))
            }
            "ask" -> {
                val text = answer.text("text") ?: return invalid("An ask needs its question in text.")
                waiting = Waiting.Reply
                questionIsAbout = "model"
                listOf(ask(text))
            }
            else -> {
                if (action !in actions) return invalid("This browser cannot do \"$action\".")
                val fields = fields(action, answer, shown)
                    ?: return invalid("That $action is missing what it needs, or names something not on this page.")
                val mark = action + fields.toString()
                if (mark in mayHaveBeenSent) return invalid("That step may already have been sent. It is not repeated.")
                val move = fingerprint(shown) + mark
                if (move == lastMove) {
                    if (circled) {
                        waiting = Waiting.Reply
                        questionIsAbout = "model"
                        return listOf(ask("I keep trying the same step and the page does not change. What should I do?"))
                    }
                    circled = true
                    return askModel("You tried that step and the page did not change. Try something else.")
                }
                circled = false
                lastMove = move
                proposalLine = line(action, fields, shown)
                send(message("proposal") {
                    put("id", next("p")); put("observation", shown.text("id") ?: ""); put("action", action)
                    for ((key, value) in fields) put(key, value)
                })
            }
        }
    }

    /** The fields a page action needs, taken from the model's answer, or null if they are wrong. */
    private fun fields(action: String, answer: JsonObject, shown: JsonObject): JsonObject? {
        val controls = refs(shown["elements"])
        val readable = controls + refs(shown["text"])
        val ref = answer.text("ref")
        return when (action) {
            "click" -> when {
                ref != null -> if (ref in controls) buildJsonObject { put("ref", ref) } else null
                shown["picture"] != null -> point(answer["at"])?.let { buildJsonObject { put("at", it) } }
                else -> null
            }
            "type" -> answer.text("text")?.takeIf { ref != null && ref in controls }
                ?.let { buildJsonObject { put("ref", ref); put("text", it) } }
            "select" -> answer.text("option")?.takeIf { ref != null && ref in controls }
                ?.let { buildJsonObject { put("ref", ref); put("option", it) } }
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

    /** One line for "Done so far", as `click "Track"` or `type "Email": sam@mail.example`. */
    private fun line(action: String, fields: JsonObject, shown: JsonObject): String {
        val ref = fields.text("ref")
        val control = objects(shown["elements"]).firstOrNull { it.text("ref") == ref }
        val named = (control ?: objects(shown["text"]).firstOrNull { it.text("ref") == ref })
            ?.let { "\"${it.text("name") ?: it.text("text") ?: ""}\"" }
        // What was typed into a password field is never written down.
        val value = (fields.text("text") ?: fields.text("option"))?.takeIf { !control.flag("secret") }
        val target = named ?: fields.text("by") ?: fields.text("url") ?: fields["at"]?.let { "at $it" }
        return listOfNotNull(action, target).joinToString(" ") + (value?.let { ": $it" } ?: "")
    }

    private fun decided(event: JsonObject): List<JsonObject> {
        if (waiting != Waiting.Decision || event.text("proposal") != proposal?.text("id")) return emptyList()
        return when (event.text("decision")) {
            "ready" -> {
                waiting = Waiting.Receipt
                emptyList()
            }
            "stale", "unavailable" -> {
                val why = if (event.text("decision") == "stale") "the page had changed" else "not possible on this page"
                if (surface == null) return finish("failed", "The first page could not be opened: $proposalLine")
                done += "$proposalLine (not done: $why)"
                proposal = null
                if (event.text("decision") == "stale") lastMove = null
                observe()
            }
            "denied" -> finish("needs_person", "This step is outside what the job allows: $proposalLine")
            // The host is asking the person. Its next decision for this proposal follows.
            else -> emptyList()
        }
    }

    private fun received(event: JsonObject): List<JsonObject> {
        val sent = proposal ?: return emptyList()
        if (event.text("proposal") != sent.text("id")) return emptyList()
        if (waiting != Waiting.Receipt && waiting != Waiting.Decision && waiting != Waiting.Person) return emptyList()
        proposal = null
        stepsLeft--
        val result = event.text("result")
        done += proposalLine + when {
            result == "applied" && event.text("effect") == "none" -> " (nothing on the page changed)"
            result == "applied" && event["matches"] == JsonPrimitive(false) -> " (the field does not hold it)"
            result == "applied" -> ""
            result == "outcome_unknown" -> " (may or may not have been sent)"
            else -> " (not done: it did not reach the page)"
        }
        if (result == "outcome_unknown") mayHaveBeenSent += mark(sent)
        // The first page of a task the person started without one.
        if (sent.text("type") == "open" && result != "applied" && surface == null) {
            return finish("failed", "The first page could not be opened: $proposalLine")
        }
        // The person took the page while this was on its way. Stay out until they give it back.
        if (waiting == Waiting.Person) return emptyList()
        if (result == "outcome_unknown") {
            waiting = Waiting.Reply
            questionIsAbout = "unknown"
            return listOf(ask("I could not tell whether this went through: $proposalLine. I will not repeat it. Shall I carry on?"))
        }
        if (stepsLeft <= 0) return finish("stopped", "The limit on steps was reached. The last step: ${done.last()}")
        return observe()
    }

    private fun replied(event: JsonObject): List<JsonObject> {
        if (event.text("to") != question) return emptyList()
        val answer = event.text("answer")
        val said = if (answer == "text") event.text("text") ?: "" else answer ?: ""
        if (waiting == Waiting.Person && questionIsAbout == "wall") {
            question = null
            // A yes changes nothing by itself: only the host giving the page back does.
            return if (answer == "no") finish("needs_person", "The page needs something only you can do, and you chose not to.") else emptyList()
        }
        if (waiting != Waiting.Reply) return emptyList()
        question = null
        when (questionIsAbout) {
            "start" -> {
                val url = said.trim().takeIf(::isWeb) ?: return finish("needs_person", "I need the address of a web page to start from.")
                proposalLine = "open $url"
                return send(message("open") { put("id", next("p")); put("task", task ?: ""); put("url", url) })
            }
            "unknown" -> if (answer == "no") return finish("stopped", "Stopped at your word. The last step: ${done.last()}")
            else -> done += "ask \"$questionText\": $said"
        }
        lastMove = null
        circled = false
        return observe()
    }

    private fun control(event: JsonObject): List<JsonObject> {
        if (surface != null && event.text("surface") != surface) return emptyList()
        return when (event.text("holder")) {
            "user" -> {
                waiting = Waiting.Person
                questionIsAbout = ""
                emptyList()
            }
            // Only the host says the page is the agent's again, and the agent looks before it acts.
            "agent" -> if (waiting == Waiting.Person) {
                question = null
                observe()
            } else emptyList()
            else -> emptyList()
        }
    }

    private fun stopped(reason: String): List<JsonObject> {
        val last = when {
            proposal != null && (waiting == Waiting.Receipt || waiting == Waiting.Person) ->
                "$proposalLine was on its way, and whether it happened is not known."
            proposal != null -> "$proposalLine was asked for and had not started."
            done.isNotEmpty() -> done.last()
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

    private fun observe(): List<JsonObject> {
        val on = surface ?: return emptyList<JsonObject>().also { waiting = Waiting.Observation }
        waiting = Waiting.Observation
        return listOf(message("observe") { put("surface", on); put("limit", limit); put("picture", picture) })
    }

    private fun askModel(again: String? = null): List<JsonObject> {
        val shown = page ?: return emptyList()
        waiting = Waiting.Model
        return listOf(message("askModel") {
            put("observation", shown.text("id") ?: "")
            put("task", words)
            putJsonArray("done") { done.forEach { add(it) } }
            put("page", shown)
            put("steps_left", stepsLeft)
            put("rules", rules(picture))
            put("prompt", writePrompt(words, done, shown, limit))
            again?.let { put("again", it) }
        })
    }

    private fun send(what: JsonObject): List<JsonObject> {
        proposal = what
        waiting = Waiting.Decision
        return listOf(what)
    }

    private fun ask(text: String, wants: String? = null): JsonObject {
        val id = next("q")
        question = id
        questionText = text
        return message("ask") { put("id", id); put("text", text); wants?.let { put("wants", it) } }
    }

    private fun finish(outcome: String, text: String, from: String? = null): List<JsonObject> {
        val finished = message("finished") {
            put("task", task ?: ""); put("outcome", outcome); put("text", text)
            from?.let { putJsonArray("from") { add(it) } }
        }
        task = null
        waiting = Waiting.Nothing
        proposal = null
        question = null
        return listOf(finished)
    }

    private fun next(prefix: String) = "$prefix-${++counter}"

    private fun mark(sent: JsonObject): String {
        val action = sent.text("action") ?: return sent.toString()
        return action + JsonObject(sent.filterKeys { it != "type" && it != "id" && it != "observation" && it != "action" }).toString()
    }
}

private fun message(type: String, fill: JsonObjectBuilder.() -> Unit): JsonObject =
    buildJsonObject { put("type", type); fill() }

private fun refs(list: JsonElement?): Set<String> = objects(list).mapNotNull { it.text("ref") }.toSet()

private fun isWeb(url: String) = url.startsWith("https://") || url.startsWith("http://")

private fun point(at: JsonElement?): JsonArray? {
    val pair = at as? JsonArray ?: return null
    if (pair.size != 2 || pair.any { (it as? JsonPrimitive)?.isString != false }) return null
    return pair
}

/** Enough of a page to tell whether a step changed it: where it is and what can be acted on. */
private fun fingerprint(page: JsonObject): String =
    (page.text("url") ?: "") + "|" + objects(page["elements"]).joinToString(",") {
        "${it.text("role")}:${it.text("name")}:${it["enabled"]}:${it["filled"]}"
    } + "|" + objects(page["text"]).joinToString(",") { it.text("text") ?: "" } + "|"

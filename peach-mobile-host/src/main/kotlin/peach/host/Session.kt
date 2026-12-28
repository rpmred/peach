package peach.host

import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job as Work
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import peach.agent.Agent
import peach.agent.HostGuard

internal fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
private fun JsonObject.number(key: String) = (this[key] as? JsonPrimitive)?.doubleOrNull ?: 0.0
private fun JsonObject.yes(key: String) = (this[key] as? JsonPrimitive)?.booleanOrNull == true
private fun JsonObject.list(key: String) = (this[key] as? JsonArray).orEmpty()
private fun quoted(text: String) = JsonPrimitive(text).toString()

/**
 * One job, from the person's words to the answer: the Android host of spec v2.
 *
 * It gives the agent one event at a time and carries out what comes back. Every step passes the shared
 * [HostGuard] first. What it cannot do is said in `hello`, so the agent does not ask for it.
 */
class Session(
    private val words: String,
    private val model: Model,
    private val scope: CoroutineScope,
    /** Makes a page and puts it where it can be drawn. The first one is the agent's own. */
    private val newPage: (signedOut: Boolean, mayOpen: (String) -> Boolean) -> WebPage,
    /** Tells the app what happened: every agent message that is not the host's own work, and `step`. */
    private val show: (JsonObject) -> Unit,
    private val steps: Int = 15,
    private val minutes: Int = 30,
) {
    private val agent = Agent(limit = 6000)
    private val guard = HostGuard()
    private val id = "k-1"
    private val working = mutableListOf<Work>()

    /** What the agent was last shown, until something is done to the page. */
    private class Look(val id: String, val seen: JsonObject, val observation: JsonObject) {
        val search = seen.list("search").mapNotNull { (it as? JsonPrimitive)?.content }.toSet()
        val width = seen.number("width")
        val height = seen.number("height")
        fun nameOf(ref: String?) = seen.list("elements").filterIsInstance<JsonObject>().firstOrNull { it.text("ref") == ref }?.text("name")
    }

    /** Everything the person wrote in this job: the task, and each reply in their own words. */
    private var written = words
    private var look: Look? = null
    private var looks = 0
    private val addresses = mutableMapOf<String, String>()
    var page: WebPage? = null
        private set
    var personHolds = false
        private set
    var over = false
        private set

    fun start() {
        launch {
            delay(minutes * 60_000L)
            feed(message("stop") { put("task", id); put("reason", "limit") })
        }
        feed(message("hello") {
            put("spec", 2); put("host", "peach-mobile, Android WebView")
            put("actions", buildJsonArray { ACTIONS.forEach { add(JsonPrimitive(it)) } })
            put("background", true); put("handoff", "live"); put("get", true); put("parallel_get", GETS)
            put("scan", "none"); put("picture", false); put("adaptation", false)
            // It cannot ask for a fingerprint yet, nor tell the agent what the person pressed.
            put("presence", "none"); put("passkeys", false); put("status", true); put("follow", false)
        })
        feed(message("task") {
            put("id", id); put("text", words)
            put("limits", buildJsonObject { put("steps", steps); put("minutes", minutes) })
        })
    }

    fun stop() = feed(message("stop") { put("task", id); put("reason", "person") })

    fun reply(to: String, answer: String, words: String? = null) {
        if (words != null) written += "\n" + words
        feed(message("reply") {
            put("to", to); put("answer", answer)
            if (words != null) put("text", words)
        })
    }

    /** The person touched the page or asked for it: it is theirs, and nothing the agent planned happens. */
    fun take(reason: String) {
        if (over || personHolds || page == null) return
        personHolds = true
        look = null
        feed(message("control") { put("surface", SURFACE); put("holder", "user"); put("reason", reason) })
        show(message("holder") { put("holder", "user") })
    }

    /** The person gives the page back. Nothing else does. */
    fun giveBack() {
        if (over || !personHolds) return
        personHolds = false
        show(message("holder") { put("holder", "agent") })
        feed(message("handoff") { put("surface", SURFACE); put("to", "agent"); put("result", "live") })
        feed(message("control") { put("surface", SURFACE); put("holder", "agent") })
    }

    private fun feed(event: JsonObject) {
        if (over) return
        for (message in agent.on(event)) {
            when (message.text("type")) {
                "open" -> launch { open(message) }
                "observe" -> launch { observe(message) }
                "proposal" -> launch { propose(message) }
                "get" -> launch { get(message) }
                "askModel" -> launch {
                    val answer = model.ask(message.text("rules") ?: "", message.text("prompt") ?: "")
                    feed(message("modelAnswer") { put("observation", message.text("observation")); put("text", answer) })
                }
                "finished" -> {
                    val from = message.list("from").mapNotNull { addresses[(it as? JsonPrimitive)?.content] }.distinct()
                    end()
                    show(JsonObject(message + ("addresses" to buildJsonArray { from.forEach { add(JsonPrimitive(it)) } })))
                }
                else -> show(message)
            }
        }
    }

    private fun launch(work: suspend () -> Unit) {
        working += scope.launch {
            try {
                work()
            } catch (stopped: CancellationException) {
                throw stopped
            } catch (error: Exception) {
                // Something on the host's side broke. The job ends here, and the person is told why.
                if (!over) {
                    end()
                    show(message("broken") { put("text", error.message ?: error.toString()) })
                }
            }
        }
        working.removeAll { it.isCompleted }
    }

    fun end() {
        over = true
        val all = working.toList()
        working.clear()
        all.forEach { it.cancel() }
    }

    /** Whether an address may open. One inside the person's own network opens only if they wrote it. */
    private fun mayOpen(url: String) = guard.address(url, allowLocalNetwork = named(url)).decision == "ready"

    private fun named(url: String) = runCatching { URI(url).authority }.getOrNull()?.let { it in written } == true

    private suspend fun open(message: JsonObject) {
        val url = message.text("url") ?: return
        val proposal = message.text("id")
        fun decide(decision: String) = feed(message("decision") { put("proposal", proposal); put("decision", decision) })
        if (page != null) return decide("unavailable")
        if (!mayOpen(url)) {
            step("$url was not opened: it is an address in your own network, or not a web page.")
            return decide("denied")
        }
        decide("ready")
        val made = newPage(false, ::mayOpen)
        made.onTouched = { take("input") }
        page = made
        val wrong = made.open(url)
        if (wrong != null) {
            step("$url could not be opened: $wrong")
            return feed(receipt(proposal, "failed", "none"))
        }
        feed(message("surface") { put("surface", SURFACE); put("owner", "agent"); put("visible", true) })
        feed(receipt(proposal, "applied", "navigated"))
    }

    private suspend fun observe(message: JsonObject) {
        val page = page ?: return
        if (message.text("surface") != SURFACE) return
        val name = "o-${++looks}"
        val seen = read(page, name)
        val url = seen.text("url") ?: ""
        val web = url.startsWith("https://") || url.startsWith("http://")
        val observation = message("observation") {
            put("spec", 2); put("id", name); put("surface", SURFACE)
            put("url", if (web) url.take(4096) else "https://unknown.invalid/"); put("title", seen.text("title") ?: "")
            put("load", if (!web) "failed" else if (seen.text("ready") == "complete") "settled" else "loading")
            put("barrier", barrier(page, seen, web))
            for (part in listOf("text", "elements")) put(part, if (web) seen.getValue(part) else JsonArray(emptyList()))
            if (web && seen.list("frames").isNotEmpty()) put("frames", seen.getValue("frames"))
            put("complete", seen.getValue("complete"))
        }
        // The person may have taken the page while it was being read.
        if (personHolds) return
        look = Look(name, seen, observation)
        addresses[name] = url
        feed(observation)
    }

    /** Read a page, trying again while it is between two documents. */
    private suspend fun read(page: WebPage, name: String): JsonObject {
        for (attempt in 1..5) {
            try {
                (page.run("peachScript.collect(${quoted(name)})") as? JsonObject)?.let { return it }
            } catch (gone: PageGone) {
                if (attempt == 5) throw gone
            }
            delay(400)
        }
        throw PageGone("The page could not be read.")
    }

    private fun barrier(page: WebPage, seen: JsonObject, web: Boolean): JsonObject = buildJsonObject {
        val status = if (page.status != 0) page.status else seen.number("status").toInt()
        when {
            !web -> put("kind", "unknown")
            page.challenge -> put("kind", "challenge")
            status == 404 || status == 410 -> { put("kind", "missing"); put("status", status) }
            status >= 400 -> { put("kind", "denied"); put("status", status) }
            seen.yes("captcha") -> put("kind", "captcha")
            else -> put("kind", "none")
        }
    }

    private suspend fun propose(message: JsonObject) {
        val proposal = message.text("id")
        val action = message.text("action") ?: ""
        val page = page
        val look = look
        fun decide(decision: String) = feed(message("decision") { put("proposal", proposal); put("decision", decision) })
        if (page == null || look == null || personHolds || message.text("observation") != look.id) return decide("stale")

        val told = describe(message, look)
        val url = message.text("url")
        val checked = guard.evaluate(message, look.observation, ACTIONS.toSet(), null, look.search, url != null && named(url))
        if (checked.decision != "ready") {
            step("$told: not done. ${checked.reason}")
            // This host cannot ask for a fingerprint, and has said so. What needs one is refused.
            return decide(if (checked.decision.startsWith("needs_")) "denied" else checked.decision)
        }
        if (action == "back" && !page.view.canGoBack()) return decide("unavailable")

        val parts = if (action == "batch") message.list("steps").filterIsInstance<JsonObject>() else listOf(message)
        // The real thing is looked at once more, just before anything is done to it.
        val first = parts.first()
        val gone = first.text("ref")?.let { place(page, look, it).text("gone") }
        if (gone != null) {
            step("$told: the page had changed")
            return decide(if (gone == "covered") "unavailable" else gone)
        }
        decide("ready")
        this.look = null
        val done = mutableListOf<Done>()
        for (part in parts) {
            val result = if (personHolds) Done("interrupted", "none") else act(page, look, part)
            done += result
            if (result.result != "applied" || result.effect == "navigated") break
        }
        if (over) return
        val last = done.last()
        val all = done.size == parts.size && done.all { it.result == "applied" }
        step(told + if (all) "" else ": ${last.why ?: last.result}")
        val answer = receipt(proposal, if (all) "applied" else if (last.result == "applied") "failed" else last.result, last.effect) {
            if (action != "batch") last.matches?.let { put("matches", it) } else {
                put("steps", buildJsonArray { done.forEachIndexed { index, it -> add(it.asStep(index)) } })
            }
        }
        guard.recordReceipt(message, look.observation, answer, null)
        feed(answer)
    }

    private class Done(val result: String, val effect: String, val matches: Boolean? = null, val why: String? = null) {
        fun asStep(index: Int): JsonElement = buildJsonObject {
            put("index", index); put("result", result); put("effect", effect)
            if (matches != null) put("matches", matches)
        }
    }

    private suspend fun place(page: WebPage, look: Look, ref: String): JsonObject = try {
        page.run("peachScript.locate(${quoted(look.id)}, ${quoted(ref)})") as? JsonObject ?: GONE
    } catch (gone: PageGone) {
        GONE
    }

    /** Do one thing to the page, and say what the host saw happen. */
    private suspend fun act(page: WebPage, look: Look, part: JsonObject): Done {
        val action = part.text("action") ?: ""
        val ref = part.text("ref")
        val node = "peachPage.nodes.get(${quoted(ref ?: "")})"
        var sent = false
        var matches: Boolean? = null
        try {
            val spot = ref?.let { place(page, look, it) }
            spot?.text("gone")?.let { return Done("failed", "none", why = "the page had changed") }
            page.run("peachScript.watch()")
            when (action) {
                "click" -> {
                    sent = true
                    page.tap(spot!!.number("x"), spot.number("y"), look.width)
                }
                "type" -> {
                    sent = true
                    page.tap(spot!!.number("x"), spot.number("y"), look.width)
                    delay(250)
                    val wanted = part.text("text") ?: ""
                    if (!page.write(wanted, part.yes("clear"))) return Done("failed", "none", why = "the field took no text")
                    delay(150)
                    // Only whether it matches leaves the page, never what the field holds.
                    val same = page.run("(v => ${if (part.yes("clear")) "v === ${quoted(wanted)}" else "v.includes(${quoted(wanted)})"})($node.value ?? $node.innerText)")
                    matches = (same as? JsonPrimitive)?.booleanOrNull
                }
                "select" -> {
                    // A tap would open Android's own list over the app. With the focus on it, typing the
                    // option's name chooses it, as it does with a keyboard.
                    val wanted = part.text("option") ?: ""
                    page.run("$node.focus()")
                    delay(100)
                    sent = true
                    if (!page.spell(wanted)) return Done("failed", "none", why = "the option cannot be typed")
                    delay(150)
                    val same = page.run("$node.selectedOptions[0]?.textContent.replace(/\\s+/g, ' ').trim() === ${quoted(wanted)}")
                    matches = (same as? JsonPrimitive)?.booleanOrNull
                }
                "press" -> {
                    if (ref != null) {
                        page.run("$node.focus()")
                        delay(100)
                    }
                    sent = true
                    if (!page.key(part.text("key") ?: "")) return Done("failed", "none", why = "this phone has no such key")
                }
                "scroll" -> if (ref == null) page.swipe(part.text("by") != "-page", look.width, look.height)
                "navigate" -> {
                    sent = true
                    val wrong = page.open(part.text("url") ?: "")
                    return if (wrong == null) Done("applied", "navigated") else Done("failed", "none", why = wrong)
                }
                "back" -> {
                    sent = true
                    page.view.goBack()
                }
                "wait" -> {
                    val time = (part["for"] as? JsonPrimitive)?.intOrNull
                    if (time != null) delay(time.coerceIn(0, 10_000).toLong()) else page.loaded(10_000)
                }
            }
        } catch (gone: PageGone) {
            // Once input has gone out, the host cannot promise that it did not reach the page.
            if (!sent) return Done("failed", "none", why = "the page had changed")
        }
        return Done("applied", effect(page, action), matches)
    }

    /** What happened after acting: navigated, changed, scrolled or none. */
    private suspend fun effect(page: WebPage, action: String): String {
        var seen: JsonObject? = null
        val began = System.nanoTime()
        fun since() = (System.nanoTime() - began) / 1_000_000
        while (since() < 4_000) {
            delay(150)
            seen = try {
                page.run("peachScript.watched()") as? JsonObject
            } catch (gone: PageGone) {
                null
            }
            // What the host was watching is gone, so the page is another document now.
            if (seen == null || seen.yes("elsewhere")) {
                page.loaded()
                return "navigated"
            }
            if (since() > 700 && seen.number("quiet") > 400 && seen.text("ready") == "complete" && page.view.progress == 100) break
        }
        return when {
            seen == null -> "none"
            action == "scroll" && seen.yes("moved") -> "scrolled"
            seen.number("changes") > 0 -> "changed"
            seen.yes("moved") -> "scrolled"
            else -> "none"
        }
    }

    /** Read a page that nobody acts on, in a second page that is signed out, and close it again. */
    private suspend fun get(message: JsonObject) {
        val ref = message.text("ref")
        val here = page
        var url = message.text("url")
        if (ref != null && here != null && message.text("observation") == look?.id) {
            url = (here.run("peachPage.nodes.get(${quoted(ref)})?.href") as? JsonPrimitive)?.takeIf { it.isString }?.content
        }
        fun answer(address: String, outcome: String, title: String? = null, text: String? = null) = feed(message("get_result") {
            put("id", message.text("id")); put("url", address); put("outcome", outcome)
            if (title != null) put("title", title.take(500))
            if (!text.isNullOrBlank()) put("text", text.take(8000))
            put("adjustments", JsonArray(emptyList()))
        })
        if (url == null) return answer(here?.view?.url ?: "https://unknown.invalid/", "failed")
        if (!mayOpen(url)) return answer(url, "denied")
        val other = newPage(true, ::mayOpen)
        try {
            if (other.open(url) != null) return answer(url, "failed")
            val seen = read(other, "g")
            val wall = barrier(other, seen, true).text("kind")
            val text = seen.list("text").filterIsInstance<JsonObject>().mapNotNull { it.text("text") }.joinToString("\n")
            val outcome = when (wall) { "none" -> "usable"; "missing" -> "failed"; else -> wall ?: "unknown" }
            answer(seen.text("url") ?: url, outcome, seen.text("title"), text.takeIf { outcome == "usable" })
        } catch (gone: PageGone) {
            answer(url, "failed")
        } finally {
            other.close()
        }
    }

    private fun describe(message: JsonObject, look: Look): String {
        fun one(step: JsonObject): String {
            val what = step.text("ref")?.let { look.nameOf(it) }?.let { " \"$it\"" } ?: step.text("url")?.let { " $it" } ?: step.text("key")?.let { " $it" } ?: ""
            return (step.text("action") ?: "") + what
        }
        return if (message.text("action") == "batch") message.list("steps").filterIsInstance<JsonObject>().joinToString(", ") { one(it) } else one(message)
    }

    private fun step(text: String) = show(message("step") { put("text", text) })

    private fun receipt(proposal: String?, result: String, effect: String, more: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit = {}) =
        message("receipt") { put("proposal", proposal); put("result", result); put("effect", effect); more() }

    private fun message(type: String, fields: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) =
        buildJsonObject { put("type", type); fields() }

    companion object {
        const val SURFACE = "s-1"
        const val GETS = 3
        val ACTIONS = listOf("click", "type", "select", "press", "batch", "scroll", "navigate", "back", "wait")
        private val GONE = buildJsonObject { put("gone", "stale") }
    }
}

package peach.agent

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Backward-compatible view of one page read and left during a task (used by [writeJudge]). */
@Serializable
data class PageRead(val url: String, val title: String, val text: String) {
    fun line(task: String, most: Int = 300): String {
        val wanted = taskTokens(task)
        val blocks = text.split('\n').filter { it.isNotBlank() }
        val bearing = blocks.filter { block -> taskTokens(block).any { it in wanted } }
        return quoted(title) + ": " + oneLine((bearing.ifEmpty { blocks }).joinToString(" "), most)
    }
}

/** A page as kept from a raw JSON observation: address, title, and sanitized text blocks. */
fun pageRead(page: JsonObject): PageRead = PageRead(
    page.text("url") ?: "",
    page.text("title") ?: "",
    objects(page["text"]).mapNotNull { it.text("text") }.joinToString("\n") { oneLine(it) }.take(8000),
)

/** One step recorded in the task's bounded action log, with optional page provenance and verified outcome. */
@Serializable
data class ActionLogEntry(
    val action: String,
    val target: String? = null,
    val value: String? = null,
    val expect: String? = null,
    val group: String? = null,
    var note: String? = null,
    val fromPage: String? = null,
    var toPage: String? = null,
    var outcome: String? = null,
) {
    /** Compact wire-compatible line; never leaks `expecting:` on denied/failed steps. */
    fun line(withExpectation: Boolean = false): String {
        val showExpect = withExpectation && note == null && outcome !in FAILED_OUTCOMES
        return writeStep(action, target, value, note, expect.takeIf { showExpect }, group)
    }

    /** Append-only history line with page provenance for multi-turn prompts (never mutates prior lines). */
    fun historyLine(): String {
        val base = writeStep(action, target, value, note, null, group)
        val prefix = fromPage?.takeIf { it.isNotBlank() }?.let { "[${oneLine(it, 60)}] " } ?: ""
        val suffix = toPage?.takeIf { it.isNotBlank() && it != fromPage }?.let { " -> ${oneLine(it, 60)}" } ?: ""
        return "$prefix$base$suffix"
    }

    companion object {
        private val FAILED_OUTCOMES = setOf("DENIED", "NO_OP", "STALE", "INPUT_MISMATCH")
    }
}

@Serializable
data class HubCandidate(val label: String, val group: String? = null, val visited: Boolean = false, val visitedUrl: String? = null, val summary: String? = null) {
    val displayName: String get() = if (group.isNullOrBlank()) label else "$label ($group)"
}

@Serializable
data class HubRecord(val url: String, val title: String, val candidates: List<HubCandidate> = emptyList()) {
    fun unvisited(): List<HubCandidate> = candidates.filter { !it.visited }
    fun visitedList(): List<HubCandidate> = candidates.filter { it.visited }
}

@Serializable
data class VisitedPage(val url: String, val title: String, val domFingerprint: String, val visitCount: Int = 1, val text: String = "", val facts: Map<String, String> = emptyMap())

sealed class LoopDecision {
    data object Proceed : LoopDecision()
    data class WarnOnce(val message: String) : LoopDecision()
    data class Stuck(val reason: String, val question: String) : LoopDecision()
}

@Serializable
data class OscillationAlert(val pageA: String, val pageB: String, val message: String)

@Serializable
data class PageTransition(val fromUrl: String, val fromTitle: String, val toUrl: String, val toTitle: String, val label: String)

/**
 * Structured per-task working memory:
 * - Visited URLs with rich DOM fingerprints and fact-preserving eviction
 * - Source-provenanced cross-page facts (never overwritten across URLs) + bounded notes
 * - Hub-candidate coverage tracker for comparative/multi-item tasks
 * - Lightweight explicit `currentPlan` scratchpad persisted across checkpoints
 * - Bounded action log + single-step & 2-cycle oscillation detection
 */
@Serializable
class WorkingMemory internal constructor(
    private val visited: MutableList<VisitedPage> = mutableListOf(),
    private val fetched: MutableList<PageRead> = mutableListOf(),
    private val facts: MutableMap<String, String> = linkedMapOf(),
    private val provenanced: MutableList<ProvenancedFact> = mutableListOf(),
    private val hubs: MutableList<HubRecord> = mutableListOf(),
    var currentPlan: String? = null,
    private val notes: MutableList<String> = mutableListOf(),
    private val actionLog: MutableList<ActionLogEntry> = mutableListOf(),
    private var lastMove: String? = null,
    private var circled: Boolean = false,
    private val tried: MutableMap<String, Int> = linkedMapOf(),
    private val transitions: MutableList<PageTransition> = mutableListOf(),
) {
    constructor() : this(visited = mutableListOf())

    fun clear() {
        visited.clear(); fetched.clear(); facts.clear(); provenanced.clear()
        hubs.clear(); currentPlan = null; notes.clear(); actionLog.clear()
        lastMove = null; circled = false; tried.clear(); transitions.clear()
    }

    internal fun copyInto(target: WorkingMemory) {
        target.clear()
        target.visited.addAll(visited); target.fetched.addAll(fetched)
        target.facts.putAll(facts); target.provenanced.addAll(provenanced)
        target.hubs.addAll(hubs.map { it.copy(candidates = it.candidates.toList()) })
        target.currentPlan = currentPlan; target.notes.addAll(notes)
        target.actionLog.addAll(actionLog.map { it.copy() })
        target.lastMove = lastMove; target.circled = circled
        target.tried.putAll(tried); target.transitions.addAll(transitions)
    }

    fun updatePlan(raw: String?) {
        val clean = raw?.let { oneLine(it, 200) }?.takeIf { it.isNotEmpty() } ?: return
        currentPlan = clean
    }

    /** Record a page being left on navigation, preserving hubs & fact-bearing pages under eviction. */
    fun recordLeftPage(page: ObservationMessage) {
        val text = page.text.joinToString("\n") { oneLine(it.text) }.take(8000)
        val fp = domFingerprint(page)
        val existingCount = visited.firstOrNull { it.url == page.url }?.visitCount ?: 0
        val extracted = MemoryExtractor.extract(text, page.url, page.title)
        extracted.forEach(::addProvenancedFact)
        val flat = extracted.associate { it.key to it.value }
        visited.removeAll { it.url == page.url }
        visited += VisitedPage(page.url, oneLine(page.title, 120), fp, existingCount + 1, text, flat)
        evictVisited(MAX_VISITED_PAGES)
        fetched.removeAll { it.url == page.url }
        fetched += PageRead(page.url, page.title, text)
        evictFetched(MAX_NAV_READS)
    }

    fun onCurrentUrl(url: String) { fetched.removeAll { it.url == url } }

    /** Record a background `get` result or tool output. */
    fun recordFetched(url: String, title: String, text: String, maxChars: Int = 8000) {
        val clipped = text.take(maxChars)
        val cleanTitle = oneLine(title, 120)
        MemoryExtractor.extract(clipped, url, cleanTitle).forEach(::addProvenancedFact)
        fetched.removeAll { it.url == url }
        fetched += PageRead(url, cleanTitle, clipped)
        evictFetched(MAX_FETCH_READS)
    }

    fun addProvenancedFact(fact: ProvenancedFact) {
        val k = oneLine(fact.key, 60)
        val v = oneLine(fact.value, 140)
        if (k.isEmpty() || v.isEmpty()) return
        provenanced.removeAll { it.sourceUrl == fact.sourceUrl && it.key.equals(k, ignoreCase = true) }
        provenanced += fact.copy(key = k, value = v)
        while (provenanced.size > MAX_PROVENANCED) provenanced.removeAt(0)
        putFact(k, v)
    }

    fun putFact(key: String, value: String) {
        val cleanKey = oneLine(key, 80)
        val cleanVal = oneLine(value, 160)
        if (cleanKey.isEmpty() || cleanVal.isEmpty()) return
        facts[cleanKey] = cleanVal
        while (facts.size > MAX_FACTS) { facts.keys.firstOrNull()?.let { facts.remove(it) } ?: break }
    }

    fun keepNote(rawNote: String?) {
        val note = rawNote?.let { oneLine(it, 200) }?.takeIf { it.isNotEmpty() } ?: return
        if (note in notes) return
        notes += note
        while (notes.size > MAX_NOTES) notes.removeAt(0)
    }

    fun appendAction(entry: ActionLogEntry) {
        actionLog += entry
        while (actionLog.size > MAX_ACTION_LOG) actionLog.removeAt(0)
    }

    /** Register navigational candidates on a hub/catalog page (>= 2 candidate links). */
    fun registerHub(obs: ObservationMessage) {
        val links = obs.elements.filter { el ->
            el.enabled && el.role == "link" && el.submits != "yes" && el.name.isNotBlank() &&
                !needsThePerson(el.name, false) && el.name.lowercase() !in GENERIC_NAV_LABELS
        }
        if (links.size !in 2..12) return
        val existingIdx = hubs.indexOfFirst { it.url == obs.url }
        if (existingIdx < 0) {
            val candidates = links.map { HubCandidate(oneLine(it.name, 80), it.group?.let { g -> oneLine(g, 80) }) }
            hubs += HubRecord(obs.url, oneLine(obs.title, 100), candidates)
            while (hubs.size > MAX_HUBS) hubs.removeAt(0)
        } else {
            val existing = hubs[existingIdx]
            val updated = existing.candidates.toMutableList()
            for (el in links) {
                val label = oneLine(el.name, 80)
                val grp = el.group?.let { oneLine(it, 80) }
                if (updated.none { it.label == label && it.group == grp }) {
                    updated += HubCandidate(label, grp)
                }
            }
            hubs[existingIdx] = existing.copy(candidates = updated)
        }
    }

    /** Mark a hub candidate visited ONLY after a verified navigation or usable `get_result`. */
    fun markCandidateVisited(label: String?, group: String?, visitedUrl: String? = null, summary: String? = null) {
        val cleanLabel = label?.let { oneLine(it, 80) }?.takeIf { it.isNotEmpty() }
        val cleanGroup = group?.let { oneLine(it, 80) }?.takeIf { it.isNotEmpty() }
        for (h in hubs.indices) {
            val hub = hubs[h]
            val updated = hub.candidates.map { c ->
                val matchesUrl = visitedUrl != null && c.visitedUrl == visitedUrl
                val matchesGroup = if (cleanGroup == null) c.group == null else c.group.equals(cleanGroup, ignoreCase = true)
                val matchesTarget = cleanLabel != null && c.label.equals(cleanLabel, ignoreCase = true) && matchesGroup
                val matchesGroupOnly = cleanLabel == null && cleanGroup != null && c.group.equals(cleanGroup, ignoreCase = true)
                if (matchesUrl || matchesTarget || matchesGroupOnly) {
                    c.copy(visited = true, visitedUrl = visitedUrl ?: c.visitedUrl, summary = summary ?: c.summary)
                } else c
            }
            hubs[h] = hub.copy(candidates = updated)
        }
    }

    fun recordTransition(fromUrl: String, fromTitle: String, toUrl: String, toTitle: String, label: String) {
        if (fromUrl == toUrl) return
        transitions += PageTransition(fromUrl, oneLine(fromTitle, 60), toUrl, oneLine(toTitle, 60), oneLine(label, 80))
        while (transitions.size > MAX_TRANSITIONS) transitions.removeAt(0)
    }

    /** Detect 2-cycle oscillation `A -> B -> A -> B` across the last 4 page transitions. */
    fun detectOscillation(): OscillationAlert? {
        if (transitions.size < 4) return null
        val t = transitions.takeLast(4)
        val a = t[0].fromUrl; val b = t[0].toUrl
        if (a != b && t[1].fromUrl == b && t[1].toUrl == a && t[2].fromUrl == a && t[2].toUrl == b && t[3].fromUrl == b && t[3].toUrl == a) {
            val titleA = t[0].fromTitle.ifEmpty { site(a) }
            val titleB = t[0].toTitle.ifEmpty { site(b) }
            return OscillationAlert(
                titleA, titleB,
                "Oscillating between \"$titleA\" and \"$titleB\" twice already (${t[2].label} / ${t[3].label}). Try a different path, finish, or ask.",
            )
        }
        return null
    }

    fun recentPagesRead(): List<PageRead> = fetched.toList()
    fun visitedPages(): List<VisitedPage> = visited.toList()
    fun allFacts(): Map<String, String> = facts.toMap()
    fun provenancedFacts(): List<ProvenancedFact> = provenanced.toList()
    fun hubRecords(): List<HubRecord> = hubs.map { it.copy(candidates = it.candidates.toList()) }
    fun allNotes(): List<String> = notes.toList()
    fun allActions(): List<ActionLogEntry> = actionLog.toList()
    fun lastAction(): ActionLogEntry? = actionLog.lastOrNull()
    fun doneLines(withLastExpectation: Boolean): List<String> = actionLog.mapIndexed { i, e -> e.line(withLastExpectation && i == actionLog.lastIndex) }
    fun readLines(task: String): List<String> = fetched.map { it.line(task) }
    fun visitCount(url: String): Int = visited.firstOrNull { it.url == url }?.visitCount ?: 0

    fun clearLoopTracking(clearTried: Boolean = true) { lastMove = null; circled = false; if (clearTried) { tried.clear(); transitions.clear() } }
    fun clearLastMove() { lastMove = null }

    fun checkAndRecordSingleMove(fingerprint: String, action: String, key: String, group: String?, stillLoading: Boolean): LoopDecision {
        val move = "$fingerprint$key|${oneLine(group ?: "", 120)}"
        val times = if (action == "scroll" || action == "wait") 0 else tried[move] ?: 0
        val often = times >= 2
        if ((move == lastMove && !stillLoading) || often) {
            if (circled || times > 2) return LoopDecision.Stuck("Repeating the same step without progress.", "I keep taking the same step and it gets me no further. What should I do?")
            circled = true
            if (often) tried[move] = times + 1
            return LoopDecision.WarnOnce(
                if (often) "You have taken that same step from this same page twice already. Take a different step, finish, or ask."
                else "You tried that step and the page did not change. Try something else.",
            )
        }
        circled = false; lastMove = move; tried[move] = (tried[move] ?: 0) + 1
        return LoopDecision.Proceed
    }

    fun checkAndRecordCompoundMove(fingerprint: String, key: String, kindLabel: String, stuckQuestion: String): LoopDecision {
        val move = fingerprint + key
        if (move == lastMove) {
            if (circled) return LoopDecision.Stuck("Repeating the same $kindLabel without progress.", stuckQuestion)
            circled = true
            return LoopDecision.WarnOnce("You tried that same $kindLabel and the page did not change. Try something else.")
        }
        circled = false; lastMove = move
        return LoopDecision.Proceed
    }

    private fun evictVisited(max: Int) {
        val protectedUrls = hubs.map { it.url }.toSet()
        while (visited.size > max) {
            val idx = visited.indexOfFirst { it.url !in protectedUrls && it.facts.isEmpty() }.takeIf { it >= 0 } ?: 0
            visited.removeAt(idx)
        }
    }

    private fun evictFetched(max: Int) {
        val protectedUrls = hubs.map { it.url }.toSet() + provenanced.map { it.sourceUrl }.toSet()
        while (fetched.size > max) {
            val idx = fetched.indexOfFirst { it.url !in protectedUrls }.takeIf { it >= 0 } ?: 0
            fetched.removeAt(idx)
        }
    }

    companion object {
        private const val MAX_VISITED_PAGES = 16
        private const val MAX_NAV_READS = 6
        private const val MAX_FETCH_READS = 8
        private const val MAX_FACTS = 24
        private const val MAX_PROVENANCED = 32
        private const val MAX_HUBS = 6
        private const val MAX_NOTES = 8
        private const val MAX_ACTION_LOG = 64
        private const val MAX_TRANSITIONS = 12
        private val GENERIC_NAV_LABELS = setOf(
            "back", "home", "close", "cancel", "skip", "privacy", "terms", "help", "back to the shop",
            "next", "previous", "prev", "next page", "previous page", "first", "last",
            "sign in", "log in", "login", "logout", "sign out", "cart", "menu", "about", "contact", "faq",
        )

        /** Rich DOM fingerprint covering URL, barrier, dialogs, control states, scroll box buckets, and text. */
        fun domFingerprint(page: ObservationMessage): String = buildString {
            append(page.url).append('|').append(page.barrier.kind).append('|')
            page.dialogs?.joinTo(this, ",") { "${it.kind}:${it.text}" }
            append('|')
            page.elements.joinTo(this, ",") { el ->
                "${el.role}:${el.name}:${el.enabled}:${el.filled}:${el.checked}:${el.selected}"
            }
            append('|')
            page.boxes?.entries?.sortedBy { it.key }?.take(12)?.joinTo(this, ",") { (ref, box) ->
                val bucket = box.getOrNull(1)?.let { (it / 100.0).toInt() } ?: 0
                "$ref:$bucket"
            }
            append('|')
            page.text.joinTo(this, ",") { it.text }
            append('|')
        }
    }
}

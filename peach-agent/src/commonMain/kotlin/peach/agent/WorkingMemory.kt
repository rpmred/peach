package peach.agent

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Backward-compatible view of one page read and left during a task.
 * Kept for [writeJudge] and existing callers/tests.
 */
@Serializable
data class PageRead(val url: String, val title: String, val text: String) {
    /** The lines of the page that bear on the task, or its first lines, short enough to show every step. */
    fun line(task: String, most: Int = 300): String {
        val wanted = meaningfulWords(task)
        val blocks = text.split('\n').filter { it.isNotBlank() }
        val bearing = blocks.filter { block -> meaningfulWords(block).any { it in wanted } }
        return quoted(title) + ": " + oneLine((bearing.ifEmpty { blocks }).joinToString(" "), most)
    }
}

/** A page as kept from a raw JSON observation: address, title, and sanitized text blocks. */
fun pageRead(page: JsonObject): PageRead = PageRead(
    page.text("url") ?: "",
    page.text("title") ?: "",
    objects(page["text"]).mapNotNull { it.text("text") }.joinToString("\n") { oneLine(it) }.take(8000),
)

/** One step recorded in the task's bounded action log. */
@Serializable
data class ActionLogEntry(
    val action: String,
    val target: String? = null,
    val value: String? = null,
    val expect: String? = null,
    val group: String? = null,
    var note: String? = null,
) {
    fun line(withExpectation: Boolean = false): String =
        writeStep(action, target, value, note, expect.takeIf { withExpectation }, group)
}

/** Structured record for a page visited or fetched during a task. */
@Serializable
data class VisitedPage(
    val url: String,
    val title: String,
    val domFingerprint: String,
    val visitCount: Int = 1,
    val text: String = "",
    val facts: Map<String, String> = emptyMap(),
) {
    fun toPageRead(): PageRead = PageRead(url, title, text)
}

/** Result of checking whether a proposed move repeats a previous move without progress. */
sealed class LoopDecision {
    data object Proceed : LoopDecision()
    data class WarnOnce(val message: String) : LoopDecision()
    data class Stuck(val reason: String, val question: String) : LoopDecision()
}

/**
 * Structured per-task working memory:
 * - Visited URLs with DOM fingerprints and visit counts
 * - Cross-page extracted key-value facts + bounded model notes
 * - Bounded action log (`ActionLogEntry`)
 * - Deterministic loop detection across single-step and multi-step revisits
 */
@Serializable
class WorkingMemory(
    private val visited: MutableList<VisitedPage> = mutableListOf(),
    private val fetched: MutableList<PageRead> = mutableListOf(),
    private val facts: MutableMap<String, String> = linkedMapOf(),
    private val notes: MutableList<String> = mutableListOf(),
    private val actionLog: MutableList<ActionLogEntry> = mutableListOf(),
    private var lastMove: String? = null,
    private var circled: Boolean = false,
    private val tried: MutableMap<String, Int> = linkedMapOf(),
) {
    fun clear() {
        visited.clear()
        fetched.clear()
        facts.clear()
        notes.clear()
        actionLog.clear()
        lastMove = null
        circled = false
        tried.clear()
    }

    /** Record a page that is being left on navigation (bounded to 6 newest distinct URLs). */
    fun recordLeftPage(page: ObservationMessage) {
        val text = page.text.joinToString("\n") { oneLine(it.text) }.take(8000)
        val fp = domFingerprint(page)
        val existingCount = visited.firstOrNull { it.url == page.url }?.visitCount ?: 0
        val extracted = extractKeyValueFacts(text)
        extracted.forEach { (k, v) -> putFact(k, v) }
        visited.removeAll { it.url == page.url }
        visited += VisitedPage(page.url, oneLine(page.title, 120), fp, existingCount + 1, text, extracted)
        while (visited.size > MAX_VISITED_PAGES) visited.removeAt(0)

        fetched.removeAll { it.url == page.url }
        fetched += PageRead(page.url, page.title, text)
        while (fetched.size > MAX_NAV_READS) fetched.removeAt(0)
    }

    /** Record the currently visible URL (removes any stale older copy from `read` summary). */
    fun onCurrentUrl(url: String) {
        fetched.removeAll { it.url == url }
    }

    /** Record a background `get` result or tool output (bounded to 8 entries). */
    fun recordFetched(url: String, title: String, text: String, maxChars: Int = 8000) {
        val clipped = text.take(maxChars)
        val cleanTitle = oneLine(title, 120)
        extractKeyValueFacts(clipped).forEach { (k, v) -> putFact(k, v) }
        fetched.removeAll { it.url == url }
        fetched += PageRead(url, cleanTitle, clipped)
        while (fetched.size > MAX_FETCH_READS) fetched.removeAt(0)
    }

    /** Store one sanitized cross-page key-value fact (bounded to 24 entries). */
    fun putFact(key: String, value: String) {
        val cleanKey = oneLine(key, 80)
        val cleanVal = oneLine(value, 160)
        if (cleanKey.isEmpty() || cleanVal.isEmpty()) return
        facts[cleanKey] = cleanVal
        if (facts.size > MAX_FACTS) {
            val oldest = facts.keys.firstOrNull()
            if (oldest != null) facts.remove(oldest)
        }
    }

    /** Keep a model-authored note once (bounded to 8 entries). */
    fun keepNote(rawNote: String?) {
        val note = rawNote?.let { oneLine(it, 200) }?.takeIf { it.isNotEmpty() } ?: return
        if (note in notes) return
        notes += note
        if (notes.size > MAX_NOTES) notes.removeAt(0)
    }

    /** Append a step to the bounded action log. */
    fun appendAction(entry: ActionLogEntry) {
        actionLog += entry
        if (actionLog.size > MAX_ACTION_LOG) actionLog.removeAt(0)
    }

    fun recentPagesRead(): List<PageRead> = fetched.toList()
    fun visitedPages(): List<VisitedPage> = visited.toList()
    fun allFacts(): Map<String, String> = facts.toMap()
    fun allNotes(): List<String> = notes.toList()
    fun allActions(): List<ActionLogEntry> = actionLog.toList()
    fun lastAction(): ActionLogEntry? = actionLog.lastOrNull()

    fun doneLines(withLastExpectation: Boolean): List<String> =
        actionLog.mapIndexed { idx, entry -> entry.line(withExpectation = withLastExpectation && idx == actionLog.lastIndex) }

    fun readLines(task: String): List<String> = fetched.map { it.line(task) }

    fun visitCount(url: String): Int = visited.firstOrNull { it.url == url }?.visitCount ?: 0

    /** Clear loop state after user intervention, reply, or page scroll/stale reset. */
    fun clearLoopTracking(clearTried: Boolean = true) {
        lastMove = null
        circled = false
        if (clearTried) tried.clear()
    }

    fun clearLastMove() {
        lastMove = null
    }

    /** Check and record a single-action move against immediate & multi-step loops. */
    fun checkAndRecordSingleMove(
        fingerprint: String,
        action: String,
        key: String,
        group: String?,
        stillLoading: Boolean,
    ): LoopDecision {
        val move = "$fingerprint$key|${oneLine(group ?: "", 120)}"
        val times = if (action == "scroll" || action == "wait") 0 else tried[move] ?: 0
        val often = times >= 2
        if ((move == lastMove && !stillLoading) || often) {
            if (circled || times > 2) {
                return LoopDecision.Stuck(
                    reason = "Repeating the same step without progress.",
                    question = "I keep taking the same step and it gets me no further. What should I do?",
                )
            }
            circled = true
            if (often) tried[move] = times + 1
            return LoopDecision.WarnOnce(
                if (often) "You have taken that same step from this same page twice already. Take a different step, finish, or ask."
                else "You tried that step and the page did not change. Try something else.",
            )
        }
        circled = false
        lastMove = move
        tried[move] = (tried[move] ?: 0) + 1
        return LoopDecision.Proceed
    }

    /** Check and record a batch or tool move against immediate repetition loops. */
    fun checkAndRecordCompoundMove(
        fingerprint: String,
        key: String,
        kindLabel: String,
        stuckQuestion: String,
    ): LoopDecision {
        val move = fingerprint + key
        if (move == lastMove) {
            if (circled) {
                return LoopDecision.Stuck(
                    reason = "Repeating the same $kindLabel without progress.",
                    question = stuckQuestion,
                )
            }
            circled = true
            return LoopDecision.WarnOnce("You tried that same $kindLabel and the page did not change. Try something else.")
        }
        circled = false
        lastMove = move
        return LoopDecision.Proceed
    }

    companion object {
        private const val MAX_VISITED_PAGES = 16
        private const val MAX_NAV_READS = 6
        private const val MAX_FETCH_READS = 8
        private const val MAX_FACTS = 24
        private const val MAX_NOTES = 8
        private const val MAX_ACTION_LOG = 64

        /** Deterministic structural DOM fingerprint for loop and change detection. */
        fun domFingerprint(page: ObservationMessage): String = buildString {
            append(page.url).append('|')
            page.elements.joinTo(this, ",") { el ->
                "${el.role}:${el.name}:${el.enabled}:${el.filled}"
            }
            append('|')
            page.text.joinTo(this, ",") { it.text }
            append('|')
        }

        /** Extract conservative `Label: Value` pairs from short page lines (never treats whole paragraphs as keys). */
        fun extractKeyValueFacts(text: String): Map<String, String> {
            val out = linkedMapOf<String, String>()
            for (rawLine in text.split('\n')) {
                val idx = rawLine.indexOf(':')
                if (idx !in 2..40) continue
                val key = oneLine(rawLine.substring(0, idx), 60)
                val value = oneLine(rawLine.substring(idx + 1), 120)
                if (key.isNotEmpty() && value.isNotEmpty() && !key.contains("http", ignoreCase = true) && key.split(' ').size <= 5) {
                    out[key] = value
                }
            }
            return out
        }
    }
}

/** Portable word tokenizer (4+ letter/digit tokens) that avoids platform-specific Unicode regex classes. */
private fun meaningfulWords(text: String): Set<String> {
    val result = mutableSetOf<String>()
    val current = StringBuilder()
    for (c in text.lowercase()) {
        if (c.isLetterOrDigit()) {
            current.append(c)
        } else {
            if (current.length >= 4) result += current.toString()
            current.clear()
        }
    }
    if (current.length >= 4) result += current.toString()
    return result
}

package peach.agent

import kotlinx.serialization.json.JsonObject

// What Peach keeps of the pages a job has left, in code, so that it does not depend on the model
// choosing to write a good note. In run 52356576613 a model wrote plans where facts were wanted,
// went round in a circle and made two prices up.

/** One page that was read and left. */
class PageRead(val url: String, val title: String, val text: String, val names: String = "") {
    /** The lines of the page that bear on the task, or its first lines, short enough to show every step. */
    fun line(task: String, most: Int = 300): String {
        val wanted = words(task)
        val blocks = text.split('\n').filter { it.isNotBlank() }
        val bearing = blocks.filter { block -> words(block).any { it in wanted } }
        return quoted(title) + ": " + oneLine((bearing.ifEmpty { blocks }).joinToString(" "), most)
    }
}

/** A page as kept: its address, title and all its text, one block to a line. */
fun pageRead(page: JsonObject) = PageRead(
    page.text("url") ?: "", page.text("title") ?: "",
    objects(page["text"]).mapNotNull { it.text("text") }.joinToString("\n") { oneLine(it) }.take(8000),
    // What its controls are called can be quoted too: "Gift wrap" stands on the page as a tick box.
    objects(page["elements"]).mapNotNull { it.text("name") }.joinToString(" ") { oneLine(it, 120) }.take(4000),
)

/** The words of a text that say something: four letters or more, in lower case. */
private fun words(text: String): Set<String> =
    text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 4 }.toSet()

/** Words as they are compared: lower case, one space between them, plain quote marks. */
private fun level(text: String): String = oneLine(text, 8000).lowercase()
    .replace('\u2019', '\'').replace('\u2018', '\'').replace('\u201c', '"').replace('\u201d', '"')

/** Words the model says an answer rests on, and the page they really stand on. */
class Quote(val text: String, val page: PageRead)

/** The page, newest first, on which these words stand, or null if they stand on none. */
fun standsOn(words: String, pages: List<PageRead>): PageRead? {
    val wanted = level(words)
    if (wanted.length < 3) return null
    return pages.lastOrNull { wanted in level(it.title + " " + it.text.replace('\n', ' ') + " " + it.names) }
}

private val COMPARES = Regex("\\b(cheap|cheaper|cheapest|dearer|dearest|most|least|best|worst|lowest|highest|fastest|slowest|compare|which of|than)\\b")

/**
 * Why an answer may not be given, or null if it may. It must rest on words that really stand on
 * a page the job read. Every figure in it must be in those words, or come from the person. And a
 * task that compares things needs words about more than one of them.
 *
 * An answer can pass this and still be wrong: the model may misread the words it quotes. So the
 * person is always shown the words beside the answer.
 */
fun unfounded(answer: String, quotes: List<String>, pages: List<PageRead>, task: String, heard: List<String>): String? {
    if (quotes.isEmpty()) return "A finish needs quotes: the exact words on a page that your answer rests on."
    quotes.firstOrNull { standsOn(it, pages) == null }?.let {
        return "The quote ${quoted(it)} is on no page you have read. Quote the page word for word, or open the page that says it."
    }
    val known = (quotes + task + heard).flatMap { text -> NUMBER.findAll(text).map { it.value.trimEnd('.', ',') } }.toSet()
    NUMBER.findAll(answer).map { it.value.trimEnd('.', ',') }.firstOrNull { it !in known }?.let {
        return "Your answer has $it, which is in none of your quotes."
    }
    if (COMPARES.containsMatchIn(task.lowercase()) && quotes.map { level(it) }.distinct().size < 2)
        return "The task compares things. Open each one and give a quote for each."
    return null
}

private val NUMBER = Regex("\\d+(?:[.,]\\d+)*")

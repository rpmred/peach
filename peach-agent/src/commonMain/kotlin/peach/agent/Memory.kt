package peach.agent

import kotlinx.serialization.json.JsonObject

// What Peach keeps of the pages a job has left, in code, so that it does not depend on the model
// choosing to write a good note. In run 52356576613 a model wrote plans where facts were wanted,
// went round in a circle and made two prices up.

/** One page that was read and left. */
class PageRead(val url: String, val title: String, val text: String) {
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
)

/** The words of a text that say something: four letters or more, in lower case. */
private fun words(text: String): Set<String> =
    text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 4 }.toSet()

private val NUMBER = Regex("\\d+(?:[.,]\\d+)*")

/**
 * The first number in an answer that stands on no page that was read, nor in anything the person
 * said, or null if every number does. An answer may still be wrong when this finds nothing: it
 * catches a figure that was made up, not one that was misread.
 */
fun unfounded(answer: String, seen: List<String>): String? {
    val known = seen.flatMap { text -> NUMBER.findAll(text).map { it.value.trimEnd('.', ',') } }.toSet()
    return NUMBER.findAll(answer).map { it.value.trimEnd('.', ',') }.firstOrNull { it !in known }
}

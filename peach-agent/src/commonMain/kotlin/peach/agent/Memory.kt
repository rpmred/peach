package peach.agent

import kotlinx.serialization.json.JsonObject

// What Peach keeps of the pages a job has left, in code, so that it does not depend on the model
// choosing to write a good note. In run 52356576613 a model wrote plans where facts were wanted,
// went round in a circle and made two prices up.

/** One page that was read and left. */
class PageRead(val url: String, val title: String, val text: String, val links: List<Pair<String, String>> = emptyList()) {
    /**
     * What the job did not open on this page, among links that share a name with one it did open:
     * "Details" in three groups, one of them opened. A plain fact for the judge, in the code's own
     * words, or null when there is nothing of the kind. Mobile's suggestion after run 52372816210,
     * where a judge on the device passed "the cheapest is" after one plan of three, nine times of nine.
     */
    fun notOpened(opened: Set<Pair<String, String>>): String? {
        val names = opened.map { it.first }.toSet()
        val left = links.filter { it.first in names && it !in opened }.distinct()
        if (left.isEmpty()) return null
        return "Not opened from ${quoted(oneLine(title, 80))}: " + left.take(8).joinToString(", ") { (name, group) ->
            quoted(oneLine(name, 60)) + if (group.isEmpty()) "" else " in ${quoted(oneLine(group, 60))}"
        }
    }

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
    objects(page["elements"]).filter { it.text("role") == "link" || it.text("role") == "button" }
        .mapNotNull { each -> each.text("name")?.takeIf { it.isNotEmpty() }?.let { it to (each.text("group") ?: "") } }.take(200),
)

/** The words of a text that say something: four letters or more, in lower case. */
private fun words(text: String): Set<String> =
    text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 4 }.toSet()

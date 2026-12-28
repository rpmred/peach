package peach.agent

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class Heading(val text: String, val ref: String? = null)

@Serializable
private data class Observation(
    val version: Int,
    val id: String,
    val kind: String,
    val headings: List<Heading>,
    val capabilities: List<String>,
    val title: String? = null,
    val excerpt: String? = null,
)

private val identifier = Regex("[A-Za-z0-9_-]{1,64}")

// JSON Schema counts Unicode code points. Kotlin strings count UTF-16 code units.
private fun String.fits(limit: Int): Boolean {
    var i = 0
    var count = 0
    while (i < length) {
        if (++count > limit) return false
        if (this[i++].isHighSurrogate() && i < length && this[i].isLowSurrogate()) i++
    }
    return true
}

/**
 * One context per browser surface. Deliver observations and invalidations in order
 * on the host's event loop. The browser remains responsible for dispatch and consent.
 */
class PageContext {
    private var currentId: String? = null
    private var scrollTargets: Set<String> = emptySet()

    fun invalidate() {
        currentId = null
        scrollTargets = emptySet()
    }

    // Fail closed. A malformed replacement must not leave the previous page actionable.
    fun observe(json: String): Boolean {
        invalidate()
        if (json.length > 65536) return false
        val page = try {
            Json.decodeFromString<Observation>(json)
        } catch (_: IllegalArgumentException) {
            return false
        }
        if (page.version != 1 || !identifier.matches(page.id) || page.headings.size > 24 ||
            page.headings.any { it.text.isEmpty() || !it.text.fits(120) }) return false
        when (page.kind) {
            "preview" -> {
                if (page.title?.fits(160) != true || page.excerpt?.fits(600) != true ||
                    page.headings.size > 12 || page.capabilities.isNotEmpty() ||
                    page.headings.any { it.ref != null }) return false
            }
            "live" -> {
                if (page.title != null || page.excerpt != null) return false
                val refs = page.headings.mapNotNull { it.ref }.toSet()
                if (refs.size != page.headings.size || refs.any { !identifier.matches(it) }) return false
                if (page.capabilities.isNotEmpty()) {
                    if (refs.isEmpty() || page.capabilities != listOf("scrollToHeading")) return false
                    scrollTargets = refs
                }
            }
            else -> return false
        }
        currentId = page.id
        return true
    }

    /** "ready" only permits proposing the action. It never reports execution. */
    fun checkHeading(id: String, ref: String): String = when {
        id != currentId -> "stale"
        ref !in scrollTargets -> "unavailable"
        else -> "ready"
    }
}

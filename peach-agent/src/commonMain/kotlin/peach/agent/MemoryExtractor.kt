package peach.agent

import kotlinx.serialization.Serializable

/** One fact extracted from a specific page with full URL and entity provenance. */
@Serializable
data class ProvenancedFact(
    val entity: String,
    val key: String,
    val value: String,
    val sourceUrl: String,
    val sourceTitle: String,
    val origin: String = "observed",
)

private val STOPWORDS = setOf(
    "the", "and", "for", "with", "that", "this", "from", "are", "was", "has", "have",
    "your", "into", "page", "start", "say", "what", "which", "how", "can", "not", "you",
    "our", "out", "now", "does", "will", "when", "where", "who", "its", "they", "them",
)

private val PRICE_PATTERN = Regex("""(?:[$£€]\s?\d+(?:[.,]\d{1,2})?|(?:costs?|priced? at)\s+\d+(?:[.,]\d{1,2})?|\b\d+(?:[.,]\d{1,2})?\s*(?:a\s+(?:month|day|year|week)|/\s*(?:mo|month|yr|year)|per\s+(?:month|day|year)|usd|eur|gbp)\b)""", RegexOption.IGNORE_CASE)
private val RATING_PATTERN = Regex("""\b\d(?:\.\d)?\s*(?:out of 5|/\s*5|stars?)\b""", RegexOption.IGNORE_CASE)
private val DURATION_PATTERN = Regex("""\b\d+\s*(?:days?|weeks?|months?|hours?|business days?)\b""", RegexOption.IGNORE_CASE)
private val STATUS_PATTERN = Regex("""\b(?:in stock|out of stock|waiting at [^.,;\n]{2,40}|delivered [^.,;\n]{2,30}|arrives? [^.,;\n]{2,30})\b""", RegexOption.IGNORE_CASE)

/** Portable tokenizer keeping digits (len >= 1) and content words (len >= 2) minus stopwords. */
fun taskTokens(text: String): Set<String> {
    val result = linkedSetOf<String>()
    val current = StringBuilder()
    fun flush() {
        if (current.isEmpty()) return
        val tok = current.toString()
        val hasDigit = tok.any { it.isDigit() }
        if ((hasDigit && tok.isNotEmpty()) || (tok.length >= 2 && tok !in STOPWORDS)) result += tok
        current.clear()
    }
    for (c in text.lowercase()) {
        if (c.isLetterOrDigit()) current.append(c) else flush()
    }
    flush()
    return result
}

/**
 * Extract structured, source-provenanced facts from page text:
 * - Short `Label: Value` lines
 * - Entity-scoped price, rating, duration, and status snippets
 */
internal object MemoryExtractor {
    fun extract(text: String, sourceUrl: String, sourceTitle: String): List<ProvenancedFact> {
        val entity = oneLine(sourceTitle, 80).ifEmpty { site(sourceUrl) }
        val byKey = linkedMapOf<String, ProvenancedFact>()

        fun add(key: String, value: String) {
            val k = oneLine(key, 60)
            val v = oneLine(value, 140)
            if (k.isNotEmpty() && v.isNotEmpty()) {
                byKey[k] = ProvenancedFact(entity, k, v, sourceUrl, entity)
            }
        }

        for (rawLine in text.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val colon = line.indexOf(':')
            if (colon in 2..40) {
                val key = oneLine(line.substring(0, colon), 60)
                val value = oneLine(line.substring(colon + 1), 120)
                if (key.isNotEmpty() && value.isNotEmpty() && !key.contains("http", ignoreCase = true) && key.split(' ').size <= 5) {
                    add(key, value)
                }
            }
            PRICE_PATTERN.find(line)?.let { m -> if ("Price" !in byKey) add("Price", m.value) }
            RATING_PATTERN.find(line)?.let { m -> if ("Rating" !in byKey) add("Rating", m.value) }
            DURATION_PATTERN.find(line)?.let { m -> if ("Duration" !in byKey) add("Duration", m.value) }
            STATUS_PATTERN.find(line)?.let { m -> if ("Status" !in byKey) add("Status", m.value) }
        }
        return byKey.values.toList()
    }
}

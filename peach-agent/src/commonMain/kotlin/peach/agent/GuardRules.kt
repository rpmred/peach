package peach.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

// Single source of truth for host-boundary and planner safety predicates.
// Both HostGuard and ActionPlanner/AgentEngine call these functions so policy rules are never duplicated.

/** Kinds of step that are hard to take back. */
enum class Grave { Account, Money, Access }

private val GRAVE = listOf(
    Grave.Account to listOf(
        "delete", "erase", "deactivate", "terminate", "unsubscribe", "cancel [a-z].*",
        "(close|remove|end|leave) .*(account|profile|membership|subscription|plan)", "(reset|change) .*password",
    ),
    Grave.Money to listOf(
        "pay", "buy", "purchase", "donate", "checkout", "(place|complete|confirm|submit) .*order", "order now",
        "(make|submit|confirm|complete) .*payment", "(.* )?check out( now)?$", "start .*trial",
        "transfer", "withdraw", "send .*money",
    ),
    Grave.Access to listOf(
        "authori[sz]e", "(approve|grant|give|allow) .*(access|permission|control)", "share .*(contacts|account|location|files)",
        "invite", "publish", "revoke", "disable",
    ),
).map { (kind, names) -> kind to Regex(names.joinToString("|", "^(.* )?(", ")( .*)?$")) }

private val MILD = Regex("^(cancel|check out (?!now$).+|.*(guide|reviews|policy|options|methods|protection|history))$")

/** What kind of grave step a control with this name is, or null. */
fun grave(name: String): Grave? {
    val words = name.lowercase().map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("").trim().replace(Regex(" +"), " ")
    if (MILD.matches(words)) return null
    return GRAVE.firstOrNull { (_, names) -> names.matches(words) }?.first
}

/** Whether the person must confirm pressing a control with [name] given [maySpend]. */
fun needsThePerson(name: String, maySpend: Boolean): Boolean = when (grave(name)) {
    null -> false
    Grave.Money -> !maySpend
    Grave.Account, Grave.Access -> true
}

private val PRESSING = setOf("enter", "return", "numpadenter", "space", "spacebar", " ")
internal val WRITTEN_IN_ROLES = setOf("textbox", "searchbox", "combobox", "spinbutton")

internal fun presses(action: String, key: String?): Boolean =
    action == "click" || action == "select" || (action == "press" && key?.lowercase() in PRESSING)

internal fun maySubmit(action: String, key: String?, role: String?, submits: String?): String = when {
    action == "click" -> submits ?: "unsure"
    action != "press" || !presses(action, key) -> "no"
    role == null -> "unsure"
    role in WRITTEN_IN_ROLES -> if (key?.lowercase() in setOf(" ", "space", "spacebar")) "no" else "unsure"
    else -> submits ?: "unsure"
}

internal fun maySubmit(action: String, key: String?, control: ElementItem?): String =
    maySubmit(action, key, control?.role, control?.submits)

internal fun maySubmit(action: String, key: String?, control: JsonObject?): String =
    maySubmit(action, key, control?.text("role"), control?.text("submits"))

internal fun toolSubmits(submits: String?, source: String?): String {
    val said = submits ?: "unsure"
    return if (said == "no" && source != "host") "unsure" else said
}

internal fun toolSubmits(tool: ToolSpec): String = toolSubmits(tool.submits, tool.source)

internal fun toolSubmits(tool: JsonObject): String = toolSubmits(tool.text("submits"), tool.text("source"))

/** Canonical safety key identifying an action target on a site (without volatile group/heading text). */
internal fun actionSafetyKey(
    pageSite: String,
    action: String,
    role: String?,
    name: String?,
    value: String? = null,
): String {
    val cleanName = oneLine(name ?: "", 120)
    return if (value == null) "$pageSite|$action|${role ?: ""}|$cleanName"
    else "$pageSite|$action|${role ?: ""}|$cleanName|$value"
}

/** Smallest control box containing point `[x, y]`. Single implementation shared by Guard and Planner. */
internal fun resolveBoxRef(boxes: Map<String, List<Double>>?, at: List<Double>?): String? {
    if (boxes.isNullOrEmpty() || at == null || at.size != 2) return null
    val x = at[0]
    val y = at[1]
    return boxes.mapNotNull { (ref, sides) ->
        if (sides.size != 4) return@mapNotNull null
        val (left, top, width, height) = sides
        if (x in left..(left + width) && y in top..(top + height)) (width * height) to ref else null
    }.minByOrNull { it.first }?.second
}

internal fun parseValidPoint(at: kotlinx.serialization.json.JsonElement?, picture: PictureInfo?): List<Double>? {
    val pair = at as? JsonArray ?: return null
    if (picture == null || pair.size != 2) return null
    val x = (pair[0] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull ?: return null
    val y = (pair[1] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull ?: return null
    return if (x in 0.0..picture.width.toDouble() && y in 0.0..picture.height.toDouble()) listOf(x, y) else null
}

internal fun isHttpUrl(url: String): Boolean = url.startsWith("https://") || url.startsWith("http://")

/** Extract a web address written by the person. When [bare] is true, accepts bare hostnames. */
internal fun extractStartAddress(words: String, bare: Boolean): String? {
    for (raw in words.split(' ', '\n', '\t')) {
        val word = raw.trim('.', ',', ';', ':', '!', '?', ')', '(', '"', '\'', '<', '>')
        if (isHttpUrl(word) && site(word).contains('.')) return word
        val host = word.substringBefore('/')
        val looksLikeSite = host.contains('.') && host.none { it == '@' } &&
            host.all { it.isLetterOrDigit() || it == '.' || it == '-' } &&
            host.substringAfterLast('.').let { end -> end.length >= 2 && end.all { it.isLetter() } }
        if (looksLikeSite && (bare || host.startsWith("www."))) return "https://$word"
    }
    return null
}

internal fun originOf(url: String): String {
    val schemeEnd = url.indexOf("://")
    if (schemeEnd < 0) return ""
    val scheme = url.substring(0, schemeEnd).lowercase()
    val rest = url.substring(schemeEnd + 3)
    val authority = rest.takeWhile { it != '/' && it != '?' && it != '#' }.substringAfterLast('@').lowercase()
    return "$scheme://$authority"
}

internal fun normalizedOrigin(url: String): String? {
    val schemeEnd = url.indexOf("://")
    if (schemeEnd < 0) return null
    val scheme = url.substring(0, schemeEnd).lowercase()
    if (scheme != "http" && scheme != "https") return null
    val rest = url.substring(schemeEnd + 3)
    val authority = rest.takeWhile { it != '/' && it != '?' && it != '#' }.substringAfterLast('@').lowercase()
    if (authority.isEmpty()) return null
    val (host, portText) = if (authority.startsWith("[")) {
        val close = authority.indexOf(']')
        if (close < 0) return null
        val h = authority.substring(0, close + 1)
        val after = authority.substring(close + 1)
        h to after.removePrefix(":").takeIf { after.startsWith(":") }
    } else {
        val colon = authority.lastIndexOf(':')
        if (colon >= 0) authority.substring(0, colon) to authority.substring(colon + 1)
        else authority to null
    }
    if (host.isEmpty()) return null
    val defaultPort = if (scheme == "https") 443 else 80
    val port = if (portText == null) defaultPort else portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
    return "$scheme://$host:$port"
}

internal fun isLocalHost(host: String): Boolean {
    val name = host.trim('[', ']').lowercase().trimEnd('.')
    if (name.isEmpty()) return true
    if (':' in name) return isLocalV6(name)
    val number = parseIpv4(name)
    if (number != null) return isLocalV4(number)
    if ('.' !in name) return true
    return listOf(".localhost", ".local", ".internal", ".home.arpa").any { name.endsWith(it) }
}

private fun parseIpv4(name: String): Long? {
    val parts = name.split('.')
    if (parts.size > 4) return null
    val numbers = parts.map { part ->
        when {
            part.startsWith("0x") -> if (part.length == 2) 0L else part.drop(2).toLongOrNull(16)
            part.length > 1 && part.startsWith("0") -> part.toLongOrNull(8)
            else -> part.toLongOrNull()
        } ?: return null
    }
    if (numbers.any { it < 0 } || numbers.dropLast(1).any { it > 255 }) return null
    val room = 8 * (5 - numbers.size)
    if (numbers.last() >= (1L shl room)) return null
    return numbers.dropLast(1).foldIndexed(numbers.last()) { place, sum, part -> sum + (part shl (24 - 8 * place)) }
}

private fun isLocalV4(address: Long): Boolean {
    fun within(a: Int, b: Int, c: Int, d: Int, bits: Int): Boolean {
        val start = (a.toLong() shl 24) + (b.toLong() shl 16) + (c.toLong() shl 8) + d
        return (address shr (32 - bits)) == (start shr (32 - bits))
    }
    return within(0, 0, 0, 0, 8) || within(10, 0, 0, 0, 8) || within(100, 64, 0, 0, 10) || within(127, 0, 0, 0, 8) ||
        within(169, 254, 0, 0, 16) || within(172, 16, 0, 0, 12) || within(192, 168, 0, 0, 16) || within(224, 0, 0, 0, 3)
}

private fun isLocalV6(name: String): Boolean {
    val plain = name.substringBefore('%')
    val halves = plain.split("::")
    if (halves.size > 2) return true
    fun groups(half: String): List<Int>? = if (half.isEmpty()) emptyList() else half.split(':').flatMap { part ->
        if ('.' in part) parseIpv4(part)?.let { listOf((it shr 16).toInt(), (it and 0xffff).toInt()) } ?: return null
        else listOf(part.toIntOrNull(16) ?: return null)
    }
    val front = groups(halves[0]) ?: return true
    val back = if (halves.size == 2) groups(halves[1]) ?: return true else emptyList()
    val gap = 8 - front.size - back.size
    if (gap < 0 || (halves.size == 1 && gap != 0)) return true
    val all = front + List(gap) { 0 } + back
    val last = (all[6].toLong() shl 16) + all[7]
    return when {
        all.take(7).all { it == 0 } && all[7] <= 1 -> true
        all.take(5).all { it == 0 } && all[5] in setOf(0, 0xffff) -> isLocalV4(last)
        all[0] == 0x64 && all[1] == 0xff9b -> isLocalV4(last)
        else -> (all[0] and 0xfe00) == 0xfc00 || (all[0] and 0xffc0) == 0xfe80 || (all[0] and 0xff00) == 0xff00
    }
}

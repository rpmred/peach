package peach.mobile

import java.net.URI

/** The web address a person typed, or null when it is not one. A bare name gets https. */
fun address(typed: String): String? {
    val text = typed.trim()
    if (text.isEmpty() || text.any { it.isWhitespace() }) return null
    val scheme = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*)://").find(text)?.groupValues?.get(1)?.lowercase()
    if (scheme != null && scheme != "http" && scheme != "https") return null
    val whole = if (scheme == null) "https://$text" else text
    val host = runCatching { URI(whole).host }.getOrNull() ?: return null
    return whole.takeIf { '.' in host.trim('.') || host == "localhost" || host.startsWith("[") }
}

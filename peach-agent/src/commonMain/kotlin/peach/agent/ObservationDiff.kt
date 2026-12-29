package peach.agent

import kotlinx.serialization.Serializable

@Serializable
data class ControlChange(val ref: String, val role: String, val name: String, val detail: String)

@Serializable
data class ObservationDelta(
    val sameUrl: Boolean, val urlChanged: Boolean, val titleChanged: Boolean, val scrolled: Boolean,
    val addedControls: List<String> = emptyList(), val removedControls: List<String> = emptyList(),
    val changedControls: List<ControlChange> = emptyList(), val newTextCount: Int = 0, val summaryLine: String = "",
)

/** Computes compact observation diffs, post-action outcome classifications, and concrete recovery hints. */
object ObservationDiff {
    fun compute(prev: ObservationMessage?, curr: ObservationMessage, receipt: ReceiptMessage? = null): ObservationDelta {
        if (prev == null) return ObservationDelta(false, true, true, false, summaryLine = "Initial page loaded.")
        val sameUrl = prev.url == curr.url
        val titleChanged = prev.title != curr.title
        if (!sameUrl) return ObservationDelta(false, true, titleChanged, false, summaryLine = "Navigated from ${quoted(oneLine(prev.title, 60))} to ${quoted(oneLine(curr.title, 60))}.")
        val prevBySig = prev.elements.associateBy { "${it.role}|${it.name}|${it.group ?: ""}" }
        val currBySig = curr.elements.associateBy { "${it.role}|${it.name}|${it.group ?: ""}" }
        val added = currBySig.filterKeys { it !in prevBySig }.values.map { "${it.ref} ${it.role} ${quoted(it.name)}" }
        val removed = prevBySig.filterKeys { it !in currBySig }.values.map { "${it.role} ${quoted(it.name)}" }
        val changed = currBySig.mapNotNull { (sig, c) ->
            val p = prevBySig[sig] ?: return@mapNotNull null
            val diffs = listOfNotNull(
                "enabled=${c.enabled}".takeIf { p.enabled != c.enabled }, "filled=${c.filled}".takeIf { p.filled != c.filled },
                "checked=${c.checked}".takeIf { p.checked != c.checked }, "selected=${c.selected}".takeIf { p.selected != c.selected },
            )
            if (diffs.isEmpty()) null else ControlChange(c.ref, c.role, c.name, diffs.joinToString(", "))
        }
        val prevTexts = prev.text.map { it.text }.toSet()
        val newTextCount = curr.text.count { it.text !in prevTexts }
        val scrolled = receipt?.effect == "scrolled" || scrollBucketsChanged(prev.boxes, curr.boxes)
        val parts = listOfNotNull(
            "title changed to ${quoted(oneLine(curr.title, 60))}".takeIf { titleChanged },
            "viewport scrolled".takeIf { scrolled },
            "+${added.size} control(s): ${added.take(4).joinToString(", ")}".takeIf { added.isNotEmpty() },
            "-${removed.size} control(s)".takeIf { removed.isNotEmpty() },
            changed.take(4).joinToString("; ") { "${it.ref} ${quoted(it.name)} (${it.detail})" }.takeIf { changed.isNotEmpty() },
            "+$newTextCount new text block(s)".takeIf { newTextCount > 0 },
        )
        return ObservationDelta(true, false, titleChanged, scrolled, added, removed, changed, newTextCount, parts.joinToString("; ").ifEmpty { "No visible page change." })
    }

    fun classifyOutcome(prev: ObservationMessage?, curr: ObservationMessage, receipt: ReceiptMessage?): String {
        if (receipt == null) return if (prev != null && prev.url != curr.url) "NAVIGATED" else "DOM_CHANGED"
        if (receipt.result == "applied" && receipt.matches == false) return "INPUT_MISMATCH"
        if (receipt.effect == "scrolled") return "SCROLLED"
        if (prev != null && prev.url != curr.url) return "NAVIGATED"
        if (receipt.effect == "navigated") return "NAVIGATED"
        val sameFp = prev != null && WorkingMemory.domFingerprint(prev) == WorkingMemory.domFingerprint(curr)
        if (receipt.result == "applied" && receipt.effect == "none" && sameFp) return "NO_OP"
        return if (receipt.result == "applied") "DOM_CHANGED" else "NO_OP"
    }

    fun recoveryHint(outcome: String?, curr: ObservationMessage, lastAction: String? = null): String? = when {
        curr.barrier.kind == "missing" -> "Dead link (HTTP ${curr.barrier.status ?: 404}). Use \"back\" to return and try another link."
        outcome == "INPUT_MISMATCH" -> "The field did not keep the typed text. Retry with \"clear\": true, choose an option with \"select\", or ask if the format is unclear."
        outcome == "NO_OP" && lastAction == "scroll" -> "Scrolling did not move the page (already at the edge). Do not scroll again; click a link/button (such as Next page), go back, finish, or ask."
        outcome == "NO_OP" -> "The last step caused no page change. Check if a modal/overlay blocks the page, scroll to reveal controls, or pick a different control."
        outcome == "STALE" -> "The page changed before the step ran. Re-read the current refs below and try again."
        outcome == "DENIED" -> "The previous step was not allowed or was declined by the person. Do not repeat it; continue the original task."
        else -> null
    }

    private fun scrollBucketsChanged(prev: Map<String, List<Double>>?, curr: Map<String, List<Double>>?): Boolean {
        if (prev.isNullOrEmpty() || curr.isNullOrEmpty()) return false
        val shared = prev.keys.intersect(curr.keys).take(6)
        return shared.any { ref ->
            val py = prev[ref]?.getOrNull(1) ?: return@any false
            val cy = curr[ref]?.getOrNull(1) ?: return@any false
            kotlin.math.abs(py - cy) >= 40.0
        }
    }
}

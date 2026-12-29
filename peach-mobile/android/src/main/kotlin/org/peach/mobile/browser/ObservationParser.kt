package org.peach.mobile.browser

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import peach.agent.BarrierInfo
import peach.agent.CompleteInfo
import peach.agent.DialogInfo
import peach.agent.ElementItem
import peach.agent.FrameInfo
import peach.agent.ObservationMessage
import peach.agent.TextItem
import peach.agent.ToolSpec

/** Pure JVM parser turning isolated-world extractor JSON into a schema-valid v2.1 [ObservationMessage]. */
object ObservationParser {
    private val VALID_BARRIERS = setOf("none", "denied", "missing", "challenge", "captcha", "login", "interstitial", "unsupported", "unknown")

    fun parse(
        observationId: String,
        surfaceId: String,
        seen: JsonObject,
        httpStatus: Int,
        challenge: Boolean,
        dialogs: List<DialogInfo> = emptyList(),
        hostTools: List<ToolSpec> = emptyList(),
    ): SurfaceLook {
        val rawUrl = seen.str("url").orEmpty()
        val isWeb = rawUrl.startsWith("https://") || rawUrl.startsWith("http://")
        val status = if (httpStatus != 0) httpStatus else seen.num("status").toInt()
        val barrierAttr = seen.str("barrierAttr")?.takeIf { it in VALID_BARRIERS }
        val barrier = when {
            !isWeb -> BarrierInfo("unknown")
            challenge -> BarrierInfo("challenge")
            status == 404 || status == 410 -> BarrierInfo("missing", status)
            status >= 400 -> BarrierInfo("denied", status)
            barrierAttr != null && barrierAttr != "none" -> BarrierInfo(barrierAttr)
            seen.flag("captcha") -> BarrierInfo("captcha")
            else -> BarrierInfo("none")
        }
        val text = if (!isWeb) emptyList() else seen.objs("text").map {
            TextItem(ref = it.str("ref").orEmpty(), role = it.str("role").orEmpty(), text = it.str("text").orEmpty().take(500), level = it.intVal("level"))
        }
        val elements = if (!isWeb) emptyList() else seen.objs("elements").map {
            ElementItem(
                ref = it.str("ref").orEmpty(), role = it.str("role").orEmpty(), name = it.str("name").orEmpty().take(500),
                enabled = it.flag("enabled"), filled = it.boolOrNull("filled"), secret = it.boolOrNull("secret"),
                submits = it.str("submits"), checked = it.boolOrNull("checked"), group = it.str("group"),
                options = it.strs("options").takeIf { list -> list.isNotEmpty() }, selected = it.str("selected"),
            )
        }
        val frames = if (!isWeb) emptyList() else seen.objs("frames").map {
            FrameInfo(id = it.str("id").orEmpty(), origin = it.str("origin").orEmpty(), readable = it.flag("readable"))
        }
        val hostNames = hostTools.map { it.name }.toSet()
        // Defense-in-depth: force source="site" on every page-declared tool and block shadowing host tools.
        val siteTools = if (!isWeb) emptyList() else seen.objs("tools").mapNotNull { t ->
            val name = t.str("name")?.takeIf { it.isNotBlank() && it !in hostNames } ?: return@mapNotNull null
            val desc = t.str("description")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ToolSpec(
                name = name.take(128), description = desc.take(500),
                submits = t.str("submits")?.takeIf { it in setOf("yes", "no", "unsure") } ?: "unsure",
                parameters = t["parameters"] as? JsonObject, source = "site",
            )
        }
        val mergedTools = (hostTools + siteTools).take(50).takeIf { it.isNotEmpty() }
        val comp = seen["complete"] as? JsonObject
        val complete = CompleteInfo(
            text = comp?.flag("text") ?: true,
            elements = comp?.flag("elements") ?: true,
            frames = comp?.flag("frames") ?: frames.isEmpty(),
        )
        val observation = ObservationMessage(
            spec = 2, id = observationId, surface = surfaceId,
            url = if (isWeb) rawUrl.take(4096) else "https://unknown.invalid/",
            title = seen.str("title").orEmpty().take(500),
            load = if (!isWeb) "failed" else if (seen.str("ready") == "complete") "settled" else "loading",
            barrier = barrier, text = text, elements = elements,
            frames = frames.takeIf { it.isNotEmpty() }, tools = mergedTools,
            dialogs = dialogs.take(10).takeIf { it.isNotEmpty() },
            complete = complete, picture = null, boxes = null,
        )
        val searchRefs = seen.strs("search").toSet()
        return SurfaceLook(observation, searchRefs, seen.num("width"), seen.num("height"))
    }
}

internal fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
internal fun JsonObject.num(key: String): Double = (this[key] as? JsonPrimitive)?.doubleOrNull ?: 0.0
internal fun JsonObject.intVal(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
internal fun JsonObject.boolOrNull(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
internal fun JsonObject.flag(key: String): Boolean = boolOrNull(key) == true
internal fun JsonObject.objs(key: String): List<JsonObject> = (this[key] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
internal fun JsonObject.strs(key: String): List<String> = (this[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }

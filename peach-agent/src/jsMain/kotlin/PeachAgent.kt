import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import peach.agent.Agent

/**
 * The agent for a JavaScript host. Messages cross as JSON text, one event in and a list out,
 * so the host needs to know nothing about Kotlin.
 */
@OptIn(ExperimentalJsExport::class)
@JsExport
class PeachAgent(limit: Int, picture: Boolean) {
    private val agent = Agent(limit, picture)

    fun on(event: String): Array<String> =
        agent.on(Json.parseToJsonElement(event).jsonObject).map { it.toString() }.toTypedArray()
}

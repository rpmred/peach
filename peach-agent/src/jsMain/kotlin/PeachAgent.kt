import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import peach.agent.Agent
import peach.agent.HostGuard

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

/**
 * Standalone host-side policy guard for JavaScript hosts (Chrome extension, Electron, Chromium).
 * Evaluates every proposal—whether from PeachAgent or an external agent—with the shared rules.
 */
@OptIn(ExperimentalJsExport::class)
@JsExport
class PeachGuard {
    private val guard = HostGuard()

    fun evaluate(
        proposalJson: String,
        observationJson: String?,
        supportedActions: Array<String>,
        grantJson: String? = null,
        searchRefs: Array<String> = emptyArray(),
        allowLocalNetwork: Boolean = false,
    ): String = guard.evaluateJson(
        proposalJson,
        observationJson,
        supportedActions.toSet(),
        grantJson,
        searchRefs.toSet(),
        allowLocalNetwork,
    )

    fun recordReceipt(
        proposalJson: String,
        observationJson: String,
        receiptJson: String,
        grantJson: String? = null,
    ) {
        val proposal = Json.parseToJsonElement(proposalJson).jsonObject
        val observation = Json.parseToJsonElement(observationJson).jsonObject
        val receipt = Json.parseToJsonElement(receiptJson).jsonObject
        val grant = grantJson?.let { Json.parseToJsonElement(it).jsonObject }
        guard.recordReceipt(proposal, observation, receipt, grant)
    }

    /** What the person did themselves, so that the agent does not send it a second time. */
    fun recordUserAction(eventJson: String, observationJson: String) = guard.recordUserAction(
        Json.parseToJsonElement(eventJson).jsonObject,
        Json.parseToJsonElement(observationJson).jsonObject,
    )

    /** The person agreed to clicks on this site that may send something. */
    fun recordApproval(observationJson: String) = guard.recordApproval(Json.parseToJsonElement(observationJson).jsonObject)

    /** Whether an address may be opened at all. For `open` and `get`, which carry no observation. */
    fun address(url: String, allowLocalNetwork: Boolean = false): String =
        guard.address(url, allowLocalNetwork).toJson().toString()

    fun reset() = guard.reset()
}

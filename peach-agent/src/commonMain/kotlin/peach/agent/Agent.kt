package peach.agent

import kotlinx.serialization.json.JsonObject

/**
 * Backward-compatible entrypoint over [AgentEngine] for spec v2 (section 16).
 *
 * Uses [AgentConfig.LEGACY_COMPAT] to preserve exact legacy prompt/format assertions in `AgentTest`,
 * while new hosts (`PeachHostBridge`, `AgentEngine()`) run [AgentConfig.DEFAULT] with all v2.1 R&D upgrades.
 */
class Agent(limit: Int = 6000, modelLooks: Boolean = false) {
    val engine: AgentEngine = AgentEngine(limit, modelLooks, AgentConfig.LEGACY_COMPAT)

    val state: AgentState get() = engine.state
    val memory: WorkingMemory get() = engine.memory

    fun on(event: JsonObject): List<JsonObject> = engine.on(event)
    fun onMessage(event: PeachMessage): List<PeachMessage> = engine.onMessage(event)
    fun encodeCheckpoint(): String = engine.encodeCheckpoint()
    fun restoreCheckpoint(checkpointJson: String): Boolean = engine.restoreCheckpoint(checkpointJson)
}

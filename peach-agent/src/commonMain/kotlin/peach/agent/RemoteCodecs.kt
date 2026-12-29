package peach.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Pure KMP JSON wire builders & response extractors for OpenAI-compatible, Gemini, and Anthropic
 * remote providers, plus defense-in-depth [RemoteModelBackend] enforcing [RemoteEgressConsent].
 */
object RemoteCodecs {
    fun buildHeaders(config: RemoteBackendConfig): Map<String, String> {
        val headers = linkedMapOf("Content-Type" to "application/json")
        when (config.provider) {
            RemoteProvider.OPENAI_COMPATIBLE -> if (config.apiKey.isNotBlank()) headers["Authorization"] = "Bearer ${config.apiKey}"
            RemoteProvider.ANTHROPIC -> {
                headers["x-api-key"] = config.apiKey
                headers["anthropic-version"] = "2023-06-01"
            }
            RemoteProvider.GEMINI -> if (config.apiKey.isNotBlank()) headers["x-goog-api-key"] = config.apiKey
        }
        headers.putAll(config.extraHeaders)
        return headers
    }

    fun buildRequestBody(config: RemoteBackendConfig, request: ModelRequest): String = when (config.provider) {
        RemoteProvider.OPENAI_COMPATIBLE -> buildOpenAiBody(config.model, request)
        RemoteProvider.GEMINI -> buildGeminiBody(request)
        RemoteProvider.ANTHROPIC -> buildAnthropicBody(config.model, request)
    }.toString()

    fun extractResponseText(provider: RemoteProvider, rawJson: String): String? {
        val root = try { PeachJson.parseToJsonElement(rawJson).jsonObject } catch (_: Exception) { return null }
        return when (provider) {
            RemoteProvider.OPENAI_COMPATIBLE -> extractOpenAi(root)
            RemoteProvider.GEMINI -> extractGemini(root)
            RemoteProvider.ANTHROPIC -> extractAnthropic(root)
        }
    }

    private fun buildOpenAiBody(model: String, req: ModelRequest): JsonObject = buildJsonObject {
        put("model", model)
        put("max_tokens", req.maxOutputTokens)
        put("temperature", 0)
        putJsonArray("messages") {
            req.messages.forEach { m ->
                add(buildJsonObject {
                    put("role", m.role.name.lowercase())
                    put("content", m.content)
                })
            }
        }
        if (req.structuredOutputJsonSchema != null) {
            val schemaObj = runCatching { PeachJson.parseToJsonElement(req.structuredOutputJsonSchema).jsonObject }.getOrNull()
            if (schemaObj != null) {
                putJsonObject("response_format") {
                    put("type", "json_schema")
                    putJsonObject("json_schema") {
                        put("name", "peach_action")
                        put("schema", schemaObj)
                    }
                }
            }
        }
        if (req.actionSchemas.isNotEmpty() && !req.isJudge) {
            putJsonArray("tools") {
                req.actionSchemas.forEach { t ->
                    val params = runCatching { PeachJson.parseToJsonElement(t.parametersJson).jsonObject }.getOrNull() ?: buildJsonObject { put("type", "object") }
                    add(buildJsonObject {
                        put("type", "function")
                        putJsonObject("function") { put("name", t.name); put("description", t.description); put("parameters", params) }
                    })
                }
            }
        }
    }

    private fun buildGeminiBody(req: ModelRequest): JsonObject = buildJsonObject {
        val sys = req.messages.filter { it.role == ModelRole.SYSTEM }.joinToString("\n\n") { it.content }
        if (sys.isNotBlank()) {
            putJsonObject("system_instruction") { putJsonArray("parts") { add(buildJsonObject { put("text", sys) }) } }
        }
        putJsonArray("contents") {
            coalesceByRole(req.messages.filter { it.role != ModelRole.SYSTEM }).forEach { (role, group) ->
                add(buildJsonObject {
                    put("role", if (role == ModelRole.ASSISTANT) "model" else "user")
                    putJsonArray("parts") { group.forEach { m -> add(buildJsonObject { put("text", m.content) }) } }
                })
            }
        }
        val useGeminiTools = !req.isJudge && (req.actionSchemas.any { it.name != "peach_action" } || (req.structuredOutputJsonSchema == null && req.actionSchemas.isNotEmpty()))
        putJsonObject("generationConfig") {
            put("temperature", 0)
            put("maxOutputTokens", req.maxOutputTokens)
            if (!useGeminiTools) put("responseMimeType", "application/json")
        }
        if (useGeminiTools) {
            putJsonArray("tools") {
                add(buildJsonObject {
                    putJsonArray("functionDeclarations") {
                        req.actionSchemas.forEach { t ->
                            val params = runCatching { PeachJson.parseToJsonElement(t.parametersJson).jsonObject }.getOrNull() ?: buildJsonObject { put("type", "object") }
                            add(buildJsonObject { put("name", t.name); put("description", t.description); put("parameters", params) })
                        }
                    }
                })
            }
        }
    }

    private fun buildAnthropicBody(model: String, req: ModelRequest): JsonObject = buildJsonObject {
        put("model", model)
        put("max_tokens", req.maxOutputTokens)
        put("temperature", 0)
        val sysMsgs = req.messages.filter { it.role == ModelRole.SYSTEM }
        if (sysMsgs.isNotEmpty()) {
            putJsonArray("system") {
                sysMsgs.forEach { m ->
                    add(buildJsonObject {
                        put("type", "text"); put("text", m.content)
                        if (m.cacheable) putJsonObject("cache_control") { put("type", "ephemeral") }
                    })
                }
            }
        }
        if (req.actionSchemas.isNotEmpty() && !req.isJudge) {
            putJsonArray("tools") {
                req.actionSchemas.forEach { t ->
                    val schema = runCatching { PeachJson.parseToJsonElement(t.parametersJson).jsonObject }.getOrNull() ?: buildJsonObject { put("type", "object") }
                    add(buildJsonObject { put("name", t.name); put("description", t.description); put("input_schema", schema) })
                }
            }
        }
        putJsonArray("messages") {
            coalesceByRole(req.messages.filter { it.role != ModelRole.SYSTEM }).forEach { (role, group) ->
                add(buildJsonObject {
                    put("role", if (role == ModelRole.ASSISTANT) "assistant" else "user")
                    putJsonArray("content") {
                        group.forEach { m ->
                            add(buildJsonObject {
                                put("type", "text"); put("text", m.content)
                                if (m.cacheable) putJsonObject("cache_control") { put("type", "ephemeral") }
                            })
                        }
                    }
                })
            }
        }
    }

    private fun coalesceByRole(messages: List<ChatMessage>): List<Pair<ModelRole, List<ChatMessage>>> {
        val grouped = mutableListOf<Pair<ModelRole, MutableList<ChatMessage>>>()
        for (m in messages) {
            val last = grouped.lastOrNull()
            if (last != null && last.first == m.role) last.second += m else grouped += m.role to mutableListOf(m)
        }
        return grouped
    }

    private fun extractOpenAi(root: JsonObject): String? {
        val msg = objects(root["choices"]).firstOrNull()?.get("message") as? JsonObject ?: return null
        val toolCall = objects(msg["tool_calls"]).firstOrNull()?.get("function") as? JsonObject
        toolCall?.text("arguments")?.takeIf { it.isNotBlank() }?.let { return wrapToolCall(toolCall.text("name"), it) }
        return msg.text("content")?.takeIf { it.isNotBlank() }
    }

    private fun extractGemini(root: JsonObject): String? {
        val content = objects(root["candidates"]).firstOrNull()?.get("content") as? JsonObject ?: return null
        val parts = objects(content["parts"])
        parts.firstNotNullOfOrNull { it["functionCall"] as? JsonObject }?.let { fc ->
            val args = fc["args"] as? JsonObject
            if (args != null) return wrapToolCall(fc.text("name"), args.toString())
        }
        return parts.mapNotNull { it.text("text") }.joinToString("").takeIf { it.isNotBlank() }
    }

    private fun extractAnthropic(root: JsonObject): String? {
        val blocks = objects(root["content"])
        blocks.firstOrNull { it.text("type") == "tool_use" }?.let { tu ->
            tu["input"]?.let { return wrapToolCall(tu.text("name"), it.toString()) }
        }
        return blocks.filter { it.text("type") == "text" }.mapNotNull { it.text("text") }.joinToString("").takeIf { it.isNotBlank() }
    }

    private fun wrapToolCall(name: String?, argsJson: String): String {
        if (name.isNullOrBlank() || name == "peach_action") return argsJson
        val argsObj = runCatching { PeachJson.parseToJsonElement(argsJson).jsonObject }.getOrNull() ?: buildJsonObject {}
        return buildJsonObject {
            put("action", "invoke_tool"); put("tool", name); put("arguments", argsObj)
        }.toString()
    }
}

/** Remote model backend enforcing explicit [RemoteEgressConsent] before every network dispatch. */
class RemoteModelBackend(
    private val config: RemoteBackendConfig,
    private val consent: RemoteEgressConsent,
    private val transport: RemoteModelTransport,
) : ModelBackend {
    override val kind: BackendKind = BackendKind.REMOTE
    override val name: String get() = "${config.provider.name.lowercase()}:${config.model}"
    override fun isAvailable(): Boolean = config.endpointUrl.isNotBlank() && config.model.isNotBlank() && consent.granted && consent.consentId.isNotBlank()

    override fun invoke(request: ModelRequest, context: RouteContext): ModelResult {
        if (!consent.permits(context.pageOrigin, context.hasAccount)) {
            return ModelResult.Failure(FailureCode.EGRESS_NOT_AUTHORIZED, "Remote model egress denied by user consent policy.")
        }
        if (config.endpointUrl.isBlank() || config.model.isBlank()) {
            return ModelResult.Failure(FailureCode.BACKEND_UNAVAILABLE, "Remote backend endpoint or model is unconfigured.")
        }
        return try {
            val raw = transport.postJson(config.endpointUrl, RemoteCodecs.buildHeaders(config), RemoteCodecs.buildRequestBody(config, request))
            val text = RemoteCodecs.extractResponseText(config.provider, raw)
                ?: return ModelResult.Failure(FailureCode.INVALID_RESPONSE, "Remote provider response contained no text or tool arguments.")
            ModelResult.Success(ModelResponse(request.observationId, text, BackendKind.REMOTE, name, context.trigger, escalated = false))
        } catch (t: Throwable) {
            ModelResult.Failure(FailureCode.PROVIDER_ERROR, t.message ?: "Remote transport error.")
        }
    }
}

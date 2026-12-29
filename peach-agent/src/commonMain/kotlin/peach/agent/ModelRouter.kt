package peach.agent

import kotlinx.serialization.Serializable

@Serializable
enum class ModelRole { SYSTEM, USER, ASSISTANT, TOOL }

@Serializable
data class ChatMessage(val role: ModelRole, val content: String, val cacheable: Boolean = false)

@Serializable
data class ActionToolSchema(val name: String, val description: String, val parametersJson: String)

@Serializable
data class ModelRequest(
    val observationId: String, val task: String, val messages: List<ChatMessage>,
    val actionSchemas: List<ActionToolSchema> = emptyList(), val isJudge: Boolean = false,
    val isRetry: Boolean = false, val pictureId: String? = null, val maxOutputTokens: Int = 512,
    val structuredOutputJsonSchema: String? = null,
)

@Serializable
enum class BackendKind { LOCAL, REMOTE }

@Serializable
enum class RemoteProvider { OPENAI_COMPATIBLE, GEMINI, ANTHROPIC }

/** Explicit user-authorized remote egress consent checked before any off-device model call. */
@Serializable
data class RemoteEgressConsent(
    val granted: Boolean = false, val consentId: String = "",
    val allowedOrigins: List<String> = emptyList(), val allowAccountPages: Boolean = false,
) {
    fun permits(pageOrigin: String, hasAccount: Boolean): Boolean {
        if (!granted || consentId.isBlank()) return false
        if (hasAccount && !allowAccountPages) return false
        if (allowedOrigins.isNotEmpty()) {
            val normPage = normalizedOrigin(pageOrigin) ?: return false
            if (allowedOrigins.none { normalizedOrigin(it) == normPage }) return false
        }
        return true
    }
}

@Serializable
data class RemoteBackendConfig(
    val provider: RemoteProvider, val endpointUrl: String, val model: String,
    val apiKey: String, val extraHeaders: Map<String, String> = emptyMap(),
)

interface LocalModelAdapter {
    val modelName: String
    val supportsVision: Boolean
    fun isAvailable(): Boolean
    fun complete(request: ModelRequest): String
}

interface RemoteModelTransport {
    fun postJson(endpointUrl: String, headers: Map<String, String>, bodyJson: String): String
}

@Serializable
enum class ModelTier { LOCAL_PRIMARY, REMOTE_HELPER }

@Serializable
enum class RoutingReason {
    DEFAULT_LOCAL, INVALID_OUTPUT, LOOP_OR_OSCILLATION, POST_DENIAL_OR_INJECTION,
    PREMATURE_ASK, PREMATURE_FINISH, JUDGE_CHECK, POST_JUDGE_REFUSAL,
}

@Serializable
data class ModelRoute(val tier: ModelTier, val reason: RoutingReason, val stickyRemaining: Int = 0)

/** Serializable sticky-escalation state persisted inside [AgentCheckpoint]. */
@Serializable
data class RouterState(
    val stickyTurnsRemaining: Int = 0, val stickyRestOfTask: Boolean = false,
    val stickyReason: RoutingReason = RoutingReason.DEFAULT_LOCAL, val escalationCount: Int = 0,
) {
    fun decide(helperAuthorized: Boolean, trigger: RoutingReason = RoutingReason.DEFAULT_LOCAL): ModelRoute {
        if (!helperAuthorized) return ModelRoute(ModelTier.LOCAL_PRIMARY, trigger, 0)
        if (trigger == RoutingReason.JUDGE_CHECK) return ModelRoute(ModelTier.REMOTE_HELPER, trigger, stickyTurnsRemaining)
        if (stickyRestOfTask) return ModelRoute(ModelTier.REMOTE_HELPER, stickyReason, -1)
        if (trigger != RoutingReason.DEFAULT_LOCAL) return ModelRoute(ModelTier.REMOTE_HELPER, trigger, stickyTurnsRemaining)
        if (stickyTurnsRemaining > 0) return ModelRoute(ModelTier.REMOTE_HELPER, stickyReason, stickyTurnsRemaining)
        return ModelRoute(ModelTier.LOCAL_PRIMARY, RoutingReason.DEFAULT_LOCAL, 0)
    }

    fun onTrigger(reason: RoutingReason): RouterState {
        val nextCount = escalationCount + 1
        return when (reason) {
            RoutingReason.POST_JUDGE_REFUSAL -> copy(stickyRestOfTask = true, stickyReason = reason, escalationCount = nextCount)
            RoutingReason.LOOP_OR_OSCILLATION -> copy(stickyTurnsRemaining = maxOf(stickyTurnsRemaining, 3), stickyRestOfTask = stickyRestOfTask || nextCount >= 2, stickyReason = reason, escalationCount = nextCount)
            RoutingReason.POST_DENIAL_OR_INJECTION -> copy(stickyTurnsRemaining = maxOf(stickyTurnsRemaining, 2), stickyRestOfTask = stickyRestOfTask || nextCount >= 2, stickyReason = reason, escalationCount = nextCount)
            RoutingReason.INVALID_OUTPUT, RoutingReason.PREMATURE_ASK, RoutingReason.PREMATURE_FINISH ->
                copy(stickyRestOfTask = stickyRestOfTask || nextCount >= 2, stickyReason = if (nextCount >= 2) reason else stickyReason, escalationCount = nextCount)
            else -> this
        }
    }

    fun consumeTurn(): RouterState = if (stickyTurnsRemaining > 0) copy(stickyTurnsRemaining = stickyTurnsRemaining - 1) else this
}

@Serializable
data class ModelResponse(
    val observationId: String, val text: String, val backendKind: BackendKind,
    val providerName: String, val routeReason: RoutingReason = RoutingReason.DEFAULT_LOCAL, val escalated: Boolean = false,
)

@Serializable
enum class FailureCode { EGRESS_NOT_AUTHORIZED, BACKEND_UNAVAILABLE, PROVIDER_ERROR, INVALID_RESPONSE }

sealed class ModelResult {
    data class Success(val response: ModelResponse) : ModelResult()
    data class Failure(val code: FailureCode, val reason: String) : ModelResult()
}

@Serializable
data class RouteContext(
    val trigger: RoutingReason = RoutingReason.DEFAULT_LOCAL, val routerState: RouterState = RouterState(),
    val pageOrigin: String = "", val hasAccount: Boolean = false,
)

interface ModelBackend {
    val kind: BackendKind
    val name: String
    fun isAvailable(): Boolean
    fun invoke(request: ModelRequest, context: RouteContext): ModelResult
}

/** On-device backend delegating to LiteRT-LM / llama.cpp via [LocalModelAdapter]. */
class LocalModelBackend(private val adapter: LocalModelAdapter) : ModelBackend {
    override val kind: BackendKind = BackendKind.LOCAL
    override val name: String get() = adapter.modelName
    override fun isAvailable(): Boolean = adapter.isAvailable()

    override fun invoke(request: ModelRequest, context: RouteContext): ModelResult {
        if (!adapter.isAvailable()) return ModelResult.Failure(FailureCode.BACKEND_UNAVAILABLE, "Local model ${adapter.modelName} is unavailable.")
        return try {
            val out = adapter.complete(request)
            ModelResult.Success(ModelResponse(request.observationId, out, BackendKind.LOCAL, adapter.modelName, context.trigger, escalated = false))
        } catch (t: Throwable) {
            ModelResult.Failure(FailureCode.PROVIDER_ERROR, t.message ?: "Local inference failed.")
        }
    }
}

/** Explicit routing policy between on-device local and user-authorized remote models. */
sealed class RoutingPolicy {
    data object LocalOnly : RoutingPolicy()
    data object RemoteOnly : RoutingPolicy()
    data class Hybrid(val escalateOnJudge: Boolean = true, val escalateOnStallOrRetry: Boolean = true) : RoutingPolicy()
}

/**
 * Pluggable model router combining local-first execution, sticky escalation via [RouterState],
 * and strict [RemoteEgressConsent] gating before any remote inference call.
 */
class ModelRouter(
    val policy: RoutingPolicy,
    val local: ModelBackend? = null,
    val remote: ModelBackend? = null,
    val consent: RemoteEgressConsent = RemoteEgressConsent(granted = false),
) {
    fun route(request: ModelRequest, context: RouteContext = RouteContext()): ModelResult = when (policy) {
        RoutingPolicy.LocalOnly -> invokeLocal(request, context)
        RoutingPolicy.RemoteOnly -> invokeRemote(request, context, escalated = false)
        is RoutingPolicy.Hybrid -> routeHybrid(request, context, policy)
    }

    private fun routeHybrid(request: ModelRequest, context: RouteContext, p: RoutingPolicy.Hybrid): ModelResult {
        val remotePermitted = remote != null && remote.isAvailable() && consent.permits(context.pageOrigin, context.hasAccount)
        val decision = context.routerState.decide(helperAuthorized = remotePermitted, trigger = context.trigger)
        val wantsRemote = decision.tier == ModelTier.REMOTE_HELPER && when (decision.reason) {
            RoutingReason.JUDGE_CHECK -> p.escalateOnJudge
            RoutingReason.DEFAULT_LOCAL -> false
            else -> p.escalateOnStallOrRetry
        }
        val routedCtx = context.copy(trigger = decision.reason)
        if (wantsRemote) {
            val remoteRes = invokeRemote(request, routedCtx, escalated = true)
            if (remoteRes is ModelResult.Success) return remoteRes
        }
        val localRes = invokeLocal(request, context)
        if (localRes is ModelResult.Success) return localRes
        return if (!wantsRemote && remotePermitted) invokeRemote(request, routedCtx, escalated = true) else localRes
    }

    private fun invokeLocal(request: ModelRequest, context: RouteContext): ModelResult =
        local?.invoke(request, context) ?: ModelResult.Failure(FailureCode.BACKEND_UNAVAILABLE, "No local model backend configured.")

    private fun invokeRemote(request: ModelRequest, context: RouteContext, escalated: Boolean): ModelResult {
        if (!consent.permits(context.pageOrigin, context.hasAccount)) {
            return ModelResult.Failure(FailureCode.EGRESS_NOT_AUTHORIZED, "Remote model egress is not authorized for this page.")
        }
        val backend = remote ?: return ModelResult.Failure(FailureCode.BACKEND_UNAVAILABLE, "No remote model backend configured.")
        val res = backend.invoke(request, context)
        return if (res is ModelResult.Success) ModelResult.Success(res.response.copy(escalated = escalated, routeReason = context.trigger)) else res
    }
}

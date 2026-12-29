@file:OptIn(ExperimentalSerializationApi::class)

package peach.agent

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.EncodeDefault.Mode.ALWAYS
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/** Flat enum projection of [AgentState] for exhaustive `switch` statements in Swift and Kotlin. */
@Serializable
enum class AgentPhase {
    IDLE,
    OBSERVING,
    DECIDING,
    AWAITING_APPROVAL,
    AWAITING_PRESENCE,
    AWAITING_PERSON,
    EXECUTING,
    VERIFYING,
    FINISHED,
}

/** Why the agent is currently paused waiting on the person. */
@Serializable
enum class PersonWaitKind {
    START_ADDRESS,
    MODEL_ASK,
    WALL_HANDOFF,
    GRAVE_CONFIRM,
    UNKNOWN_CONFIRM,
    UNSURE_FOLLOW,
    CONTROL_HELD,
}

/**
 * Explicit sealed finite-state machine states for [AgentEngine].
 *
 * Every state is serializable so mobile/desktop hosts can persist [AgentCheckpoint] across
 * background kills and resume identically without losing safety invariants or in-flight tracking.
 */
@Serializable
sealed class AgentState {
    abstract val phase: AgentPhase

    @Serializable
    @SerialName("idle")
    data object Idle : AgentState() {
        override val phase: AgentPhase get() = AgentPhase.IDLE
    }

    @Serializable
    @SerialName("observing")
    data class Observing(val taskId: String, val surface: String) : AgentState() {
        override val phase: AgentPhase get() = AgentPhase.OBSERVING
    }

    @Serializable
    @SerialName("deciding")
    data class Deciding(val taskId: String, val observationId: String, val retryReason: String? = null) : AgentState() {
        override val phase: AgentPhase get() = AgentPhase.DECIDING
    }

    @Serializable
    @SerialName("awaiting_approval")
    data class AwaitingApproval(val taskId: String, val proposalId: String, val reason: String = "") : AgentState() {
        override val phase: AgentPhase get() = AgentPhase.AWAITING_APPROVAL
    }

    @Serializable
    @SerialName("awaiting_presence")
    data class AwaitingPresence(val taskId: String, val proposalId: String, val reason: String = "") : AgentState() {
        override val phase: AgentPhase get() = AgentPhase.AWAITING_PRESENCE
    }

    @Serializable
    @SerialName("awaiting_person")
    data class AwaitingPerson(
        val taskId: String,
        val kind: PersonWaitKind,
        val questionId: String? = null,
        val prompt: String? = null,
    ) : AgentState() {
        override val phase: AgentPhase get() = AgentPhase.AWAITING_PERSON
    }

    @Serializable
    @SerialName("executing")
    data class Executing(
        val taskId: String,
        val proposalId: String = "",
        val awaitingReceipt: Boolean = false,
        val pendingGetIds: List<String> = emptyList(),
    ) : AgentState() {
        override val phase: AgentPhase get() = AgentPhase.EXECUTING
    }

    @Serializable
    @SerialName("verifying")
    data class Verifying(
        val taskId: String,
        val observationId: String,
        val candidateAnswer: String,
    ) : AgentState() {
        override val phase: AgentPhase get() = AgentPhase.VERIFYING
    }

    @Serializable
    @SerialName("finished")
    data class Finished(
        val taskId: String,
        val outcome: String,
        val text: String,
        val from: List<String> = emptyList(),
    ) : AgentState() {
        override val phase: AgentPhase get() = AgentPhase.FINISHED
    }

    val isTerminalOrIdle: Boolean
        get() = this is Idle || this is Finished
}

/** Capabilities advertised by the host in `hello`. */
@Serializable
data class HostProfile(
    val hostPictures: Boolean = true,
    val canHandOver: Boolean = true,
    val canGet: Boolean = false,
    val canConfirm: Boolean = false,
    val parallelGet: Int = 1,
    val emitStatus: Boolean = false,
    val canFollow: Boolean = false,
    val hasHelper: Boolean = false,
    val actions: Set<String> = emptySet(),
) {
    companion object {
        fun fromHello(hello: HelloMessage): HostProfile = HostProfile(
            hostPictures = hello.picture,
            canHandOver = hello.handoff == "live",
            canGet = hello.get,
            canConfirm = hello.presence != "none",
            parallelGet = (hello.parallelGet ?: 1).coerceIn(1, 16),
            emitStatus = hello.status == true,
            canFollow = hello.follow == true,
            hasHelper = hello.helper == true,
            actions = hello.actions.toSet(),
        )
    }
}

/** Metadata for one step inside an in-flight batch proposal. */
@Serializable
data class BatchPart(val key: String, val submits: String, val line: String)

/** In-flight action/proposal tracking preserved across checkpoints. */
@Serializable
data class InFlightStep(
    val proposalId: String,
    val isOpen: Boolean = false,
    val step: ActionLogEntry,
    val stepKey: String,
    val stepSubmits: String = "no",
    val parts: List<BatchPart> = emptyList(),
    val personWasAsked: Boolean = false,
)

/**
 * Full serializable snapshot of an agent session (`encodeCheckpoint()` / `restoreCheckpoint()`).
 *
 * Captures host capabilities, active task budget, sealed FSM state, current observation, in-flight
 * proposal/batch tracking, safety sets (`mayHaveBeenSent`, `agreed`, `notAllowed`), and structured
 * [WorkingMemory] so process termination never loses task state or repeats ambiguous sends.
 */
@Serializable
data class AgentCheckpoint(
    @EncodeDefault(ALWAYS) val version: Int = CHECKPOINT_VERSION,
    val limit: Int = 6000,
    val modelLooks: Boolean = false,
    val host: HostProfile = HostProfile(),
    @EncodeDefault(ALWAYS) val state: AgentState = AgentState.Idle,
    val taskId: String? = null,
    val taskText: String = "",
    val written: String = "",
    val surface: String? = null,
    val stepsLeft: Int = 0,
    val lastLook: Boolean = false,
    val maySend: Boolean = false,
    val maySpend: Boolean = false,
    val maySendByTask: Map<String, Boolean> = emptyMap(),
    val maySpendByTask: Map<String, Boolean> = emptyMap(),
    val personHolds: Boolean = false,
    val lookAgain: Boolean = false,
    val currentObservation: ObservationMessage? = null,
    val previousObservation: ObservationMessage? = null,
    val currentPageRaw: JsonObject? = null,
    val routerState: RouterState = RouterState(),
    val preAskNudged: Boolean = false,
    val preFinishNudged: Boolean = false,
    val invalidAttempts: Int = 0,
    val lastRecoveryHint: String? = null,
    val inFlight: InFlightStep? = null,
    val pendingGets: Map<String, String> = emptyMap(),
    val wrongTurns: Int = 0,
    val notAllowed: Set<String> = emptySet(),
    val questionId: String? = null,
    val questionText: String = "",
    val questionKind: PersonWaitKind? = null,
    val owedQuestion: String? = null,
    val heldProposal: ProposalMessage? = null,
    val heldStep: ActionLogEntry? = null,
    val heldStepKey: String = "",
    val heldStepSubmits: String = "no",
    val heldParts: List<BatchPart> = emptyList(),
    val agreed: Set<String> = emptySet(),
    val askedAgain: Boolean = false,
    val mayHaveBeenSent: Set<String> = emptySet(),
    val sentSomething: Boolean = false,
    val refusals: Int = 0,
    val answerHeld: String? = null,
    val counter: Int = 0,
    val memory: WorkingMemory = WorkingMemory(),
) {
    fun encode(): String = PeachJson.encodeToString(serializer(), this)

    companion object {
        const val CHECKPOINT_VERSION: Int = 1

        fun decode(raw: String): AgentCheckpoint? = try {
            val obj = PeachJson.parseToJsonElement(raw).jsonObject
            val ver = (obj["version"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
            if (ver != CHECKPOINT_VERSION || "state" !in obj) null
            else PeachJson.decodeFromJsonElement(serializer(), obj)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

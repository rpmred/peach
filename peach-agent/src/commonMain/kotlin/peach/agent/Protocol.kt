@file:OptIn(ExperimentalSerializationApi::class)

package peach.agent

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.EncodeDefault.Mode.ALWAYS
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Marker interface for all typed spec v2 wire messages and model-adapter messages. */
sealed interface PeachMessage {
    val type: String
}

@Serializable
data class HelloMessage(
    @EncodeDefault(ALWAYS) val spec: Int = 2,
    @EncodeDefault(ALWAYS) val host: String = "",
    @EncodeDefault(ALWAYS) val actions: List<String> = emptyList(),
    @EncodeDefault(ALWAYS) val background: Boolean = false,
    @EncodeDefault(ALWAYS) val handoff: String = "none",
    @EncodeDefault(ALWAYS) val get: Boolean = false,
    @SerialName("parallel_get") val parallelGet: Int? = null,
    @EncodeDefault(ALWAYS) val scan: String = "none",
    val helper: Boolean? = null,
    val status: Boolean? = null,
    val follow: Boolean? = null,
    @EncodeDefault(ALWAYS) val picture: Boolean = false,
    @EncodeDefault(ALWAYS) val adaptation: Boolean = false,
    @EncodeDefault(ALWAYS) val presence: String = "none",
    @EncodeDefault(ALWAYS) val passkeys: Boolean = false,
    @EncodeDefault(ALWAYS) override val type: String = "hello",
) : PeachMessage

@Serializable
data class TaskLimits(@EncodeDefault(ALWAYS) val steps: Int = 0, @EncodeDefault(ALWAYS) val minutes: Double = 0.0)

@Serializable
data class TaskMessage(
    @EncodeDefault(ALWAYS) val id: String = "",
    @EncodeDefault(ALWAYS) val text: String = "",
    val surface: String? = null,
    val limits: TaskLimits? = null,
    @EncodeDefault(ALWAYS) override val type: String = "task",
) : PeachMessage

@Serializable
data class ObserveMessage(
    val surface: String,
    val limit: Int,
    @EncodeDefault(ALWAYS) val picture: Boolean = false,
    @EncodeDefault(ALWAYS) override val type: String = "observe",
) : PeachMessage

@Serializable
data class OpenMessage(val id: String, val task: String, val url: String, @EncodeDefault(ALWAYS) override val type: String = "open") : PeachMessage

@Serializable
data class CloseMessage(val id: String, val surface: String, @EncodeDefault(ALWAYS) override val type: String = "close") : PeachMessage

@Serializable
data class StopMessage(@EncodeDefault(ALWAYS) val task: String = "", @EncodeDefault(ALWAYS) val reason: String = "person", @EncodeDefault(ALWAYS) override val type: String = "stop") : PeachMessage

@Serializable
data class FinishedMessage(
    val task: String,
    val outcome: String,
    val text: String,
    val from: List<String>? = null,
    @EncodeDefault(ALWAYS) override val type: String = "finished",
) : PeachMessage

@Serializable
data class SurfaceMessage(
    @EncodeDefault(ALWAYS) val surface: String = "",
    @EncodeDefault(ALWAYS) val owner: String = "",
    @EncodeDefault(ALWAYS) val visible: Boolean = false,
    val grant: String? = null,
    val state: String? = null,
    @EncodeDefault(ALWAYS) override val type: String = "surface",
) : PeachMessage

@Serializable
data class BarrierInfo(@EncodeDefault(ALWAYS) val kind: String = "unknown", val status: Int? = null)

@Serializable
data class TextItem(@EncodeDefault(ALWAYS) val ref: String = "", @EncodeDefault(ALWAYS) val role: String = "", @EncodeDefault(ALWAYS) val text: String = "", val level: Int? = null)

@Serializable
data class ElementItem(
    @EncodeDefault(ALWAYS) val ref: String = "",
    @EncodeDefault(ALWAYS) val role: String = "",
    @EncodeDefault(ALWAYS) val name: String = "",
    @EncodeDefault(ALWAYS) val enabled: Boolean = false,
    val filled: Boolean? = null,
    val secret: Boolean? = null,
    val submits: String? = null,
    val checked: Boolean? = null,
    val group: String? = null,
    val options: List<String>? = null,
    val selected: String? = null,
    val frame: String? = null,
) {
    val isFilled: Boolean get() = filled == true
    val isSecret: Boolean get() = secret == true
}

@Serializable
data class FrameInfo(@EncodeDefault(ALWAYS) val id: String = "", @EncodeDefault(ALWAYS) val origin: String = "", @EncodeDefault(ALWAYS) val readable: Boolean = false)

@Serializable
data class ToolSpec(
    @EncodeDefault(ALWAYS) val name: String = "",
    @EncodeDefault(ALWAYS) val description: String = "",
    val submits: String? = null,
    val parameters: JsonObject? = null,
    val source: String? = null,
) {
    fun toolDescription(): String = description
}

@Serializable
data class DialogInfo(@EncodeDefault(ALWAYS) val kind: String = "alert", @EncodeDefault(ALWAYS) val text: String = "")

@Serializable
data class CompleteInfo(
    @EncodeDefault(ALWAYS) val text: Boolean = false,
    @EncodeDefault(ALWAYS) val elements: Boolean = false,
    @EncodeDefault(ALWAYS) val frames: Boolean = false,
)

@Serializable
data class PictureInfo(@EncodeDefault(ALWAYS) val id: String = "", @EncodeDefault(ALWAYS) val width: Int = 0, @EncodeDefault(ALWAYS) val height: Int = 0)

@Serializable
data class ObservationMessage(
    @EncodeDefault(ALWAYS) val spec: Int = 2,
    @EncodeDefault(ALWAYS) val id: String = "",
    @EncodeDefault(ALWAYS) val surface: String = "",
    @EncodeDefault(ALWAYS) val url: String = "",
    @EncodeDefault(ALWAYS) val title: String = "",
    @EncodeDefault(ALWAYS) val load: String = "settled",
    @EncodeDefault(ALWAYS) val barrier: BarrierInfo = BarrierInfo("none"),
    @EncodeDefault(ALWAYS) val text: List<TextItem> = emptyList(),
    @EncodeDefault(ALWAYS) val elements: List<ElementItem> = emptyList(),
    val frames: List<FrameInfo>? = null,
    val tools: List<ToolSpec>? = null,
    val dialogs: List<DialogInfo>? = null,
    @EncodeDefault(ALWAYS) val complete: CompleteInfo = CompleteInfo(),
    val picture: PictureInfo? = null,
    val boxes: Map<String, @Serializable(with = CoordinateListSerializer::class) List<Double>>? = null,
    @EncodeDefault(ALWAYS) override val type: String = "observation",
) : PeachMessage {
    fun findElement(ref: String): ElementItem? = elements.firstOrNull { it.ref == ref }
    fun findText(ref: String): TextItem? = text.firstOrNull { it.ref == ref }
    fun findTool(name: String): ToolSpec? = tools?.firstOrNull { it.name == name }
}

@Serializable
data class BatchStep(
    @EncodeDefault(ALWAYS) val action: String = "",
    val ref: String? = null,
    @Serializable(with = CoordinateListSerializer::class) val at: List<Double>? = null,
    val text: String? = null,
    val clear: Boolean? = null,
    val option: String? = null,
    val key: String? = null,
    val modifiers: List<String>? = null,
)

@Serializable
data class ProposalMessage(
    @EncodeDefault(ALWAYS) val id: String = "",
    @EncodeDefault(ALWAYS) val observation: String = "",
    val surface: String? = null,
    @EncodeDefault(ALWAYS) val action: String = "",
    val ref: String? = null,
    val by: String? = null,
    @SerialName("for") val waitFor: JsonPrimitive? = null,
    val url: String? = null,
    val text: String? = null,
    val clear: Boolean? = null,
    val option: String? = null,
    val key: String? = null,
    val modifiers: List<String>? = null,
    val tool: String? = null,
    val arguments: JsonObject? = null,
    @SerialName("file_id") val fileId: String? = null,
    val steps: List<BatchStep>? = null,
    @Serializable(with = CoordinateListSerializer::class) val at: List<Double>? = null,
    @EncodeDefault(ALWAYS) override val type: String = "proposal",
) : PeachMessage {
    fun argumentsJson(): String? = arguments?.toString()
    fun waitForText(): String? = waitFor?.content
}

@Serializable
data class SayMessage(val text: String, @EncodeDefault(ALWAYS) override val type: String = "say") : PeachMessage

@Serializable
data class SpendLimit(@EncodeDefault(ALWAYS) val max: String = "", @EncodeDefault(ALWAYS) val currency: String = "", val payments: Int? = null)

@Serializable
data class GrantSpec(
    @EncodeDefault(ALWAYS) val origins: List<String> = emptyList(),
    @EncodeDefault(ALWAYS) val allows: List<String> = emptyList(),
    @EncodeDefault(ALWAYS) val account: Boolean = false,
    val spend: SpendLimit? = null,
)

@Serializable
data class AskMessage(
    val id: String,
    val text: String,
    val wants: String? = null,
    val grant: GrantSpec? = null,
    @EncodeDefault(ALWAYS) override val type: String = "ask",
) : PeachMessage

@Serializable
data class ReplyMessage(@EncodeDefault(ALWAYS) val to: String = "", @EncodeDefault(ALWAYS) val answer: String = "", val text: String? = null, @EncodeDefault(ALWAYS) override val type: String = "reply") : PeachMessage

@Serializable
data class DecisionMessage(@EncodeDefault(ALWAYS) val proposal: String = "", @EncodeDefault(ALWAYS) val decision: String = "", @EncodeDefault(ALWAYS) override val type: String = "decision") : PeachMessage

@Serializable
data class StepReceipt(@EncodeDefault(ALWAYS) val index: Int = -1, @EncodeDefault(ALWAYS) val result: String = "", @EncodeDefault(ALWAYS) val effect: String = "none", val matches: Boolean? = null)

@Serializable
data class ReceiptMessage(
    @EncodeDefault(ALWAYS) val proposal: String = "",
    @EncodeDefault(ALWAYS) val result: String = "",
    @EncodeDefault(ALWAYS) val effect: String = "none",
    val observation: String? = null,
    val matches: Boolean? = null,
    val presence: String? = null,
    val adjustments: List<String>? = null,
    @SerialName("new_surface") val newSurface: String? = null,
    val output: String? = null,
    val steps: List<StepReceipt>? = null,
    @EncodeDefault(ALWAYS) override val type: String = "receipt",
) : PeachMessage

@Serializable
data class GrantMessage(
    @EncodeDefault(ALWAYS) val id: String = "",
    @EncodeDefault(ALWAYS) val task: String = "",
    @EncodeDefault(ALWAYS) val origins: List<String> = emptyList(),
    @EncodeDefault(ALWAYS) val allows: List<String> = emptyList(),
    @EncodeDefault(ALWAYS) val account: Boolean = false,
    val expires: String? = null,
    val surface: String? = null,
    val presence: String? = null,
    val spend: SpendLimit? = null,
    @EncodeDefault(ALWAYS) override val type: String = "grant",
) : PeachMessage

@Serializable
data class ControlMessage(@EncodeDefault(ALWAYS) val surface: String = "", @EncodeDefault(ALWAYS) val holder: String = "", @EncodeDefault(ALWAYS) val reason: String = "", @EncodeDefault(ALWAYS) override val type: String = "control") : PeachMessage

@Serializable
data class HandoffMessage(@EncodeDefault(ALWAYS) val surface: String = "", @EncodeDefault(ALWAYS) val to: String = "", @EncodeDefault(ALWAYS) val result: String = "", @EncodeDefault(ALWAYS) override val type: String = "handoff") : PeachMessage

@Serializable
data class GetMessage(
    val id: String,
    val task: String,
    val url: String? = null,
    val observation: String? = null,
    val ref: String? = null,
    @EncodeDefault(ALWAYS) override val type: String = "get",
) : PeachMessage

@Serializable
data class GetTransport(val status: Int? = null)

@Serializable
data class GetResultMessage(
    @EncodeDefault(ALWAYS) val id: String = "",
    @EncodeDefault(ALWAYS) val url: String = "",
    @EncodeDefault(ALWAYS) val outcome: String = "unknown",
    val observation: String? = null,
    val transport: GetTransport? = null,
    @EncodeDefault(ALWAYS) val adjustments: List<String> = emptyList(),
    val title: String? = null,
    val text: String? = null,
    @EncodeDefault(ALWAYS) override val type: String = "get_result",
) : PeachMessage

@Serializable
data class StatusMessage(
    val task: String,
    val state: String,
    val surface: String? = null,
    val reason: String? = null,
    @EncodeDefault(ALWAYS) override val type: String = "status",
) : PeachMessage

@Serializable
data class UserActionMessage(
    @EncodeDefault(ALWAYS) val surface: String = "",
    @EncodeDefault(ALWAYS) val action: String = "",
    val role: String? = null,
    val name: String? = null,
    val group: String? = null,
    val submitted: Boolean? = null,
    @EncodeDefault(ALWAYS) override val type: String = "user_action",
) : PeachMessage

@Serializable
data class ErrorMessage(val about: String, val code: String, val text: String, @EncodeDefault(ALWAYS) override val type: String = "error") : PeachMessage

@Serializable
data class AskModelMessage(
    val observation: String,
    val task: String,
    val rules: String,
    val prompt: String,
    val done: List<String>? = null,
    val page: JsonObject? = null,
    @SerialName("steps_left") val stepsLeft: Int? = null,
    val notes: List<String>? = null,
    val read: List<String>? = null,
    val again: String? = null,
    val judge: String? = null,
    val helper: Boolean? = null,
    @EncodeDefault(ALWAYS) override val type: String = "askModel",
) : PeachMessage

@Serializable
data class ModelAnswerMessage(@EncodeDefault(ALWAYS) val observation: String = "", @EncodeDefault(ALWAYS) val text: String = "", @EncodeDefault(ALWAYS) override val type: String = "modelAnswer") : PeachMessage

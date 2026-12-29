@file:OptIn(ExperimentalSerializationApi::class)

package peach.agent

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

/** Forward-compatible JSON codec matching spec v2 section 13 (unknown fields ignored). */
val PeachJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    explicitNulls = false
}

/** Encodes integral coordinates without `.0` while preserving fractional coordinates. */
object CompactNumberSerializer : KSerializer<Double> {
    override val descriptor: SerialDescriptor = JsonPrimitive.serializer().descriptor

    override fun serialize(encoder: Encoder, value: Double) {
        val asLong = value.toLong()
        val primitive = if (value == asLong.toDouble()) JsonPrimitive(asLong) else JsonPrimitive(value)
        encoder.encodeSerializableValue(JsonPrimitive.serializer(), primitive)
    }

    override fun deserialize(decoder: Decoder): Double {
        val primitive = decoder.decodeSerializableValue(JsonPrimitive.serializer())
        return primitive.doubleOrNull ?: throw SerializationException("Expected numeric coordinate, got $primitive")
    }
}

object CoordinateListSerializer : KSerializer<List<Double>> by ListSerializer(CompactNumberSerializer)

/** Type-safe encoder and decoder between spec v2 JSON wire objects and [PeachMessage]. */
object ProtocolCodec {
    fun decode(element: JsonObject): PeachMessage? {
        val type = element.text("type") ?: return null
        return try {
            when (type) {
                "hello" -> PeachJson.decodeFromJsonElement(HelloMessage.serializer(), element)
                "task" -> PeachJson.decodeFromJsonElement(TaskMessage.serializer(), element)
                "observe" -> PeachJson.decodeFromJsonElement(ObserveMessage.serializer(), element)
                "open" -> PeachJson.decodeFromJsonElement(OpenMessage.serializer(), element)
                "close" -> PeachJson.decodeFromJsonElement(CloseMessage.serializer(), element)
                "stop" -> PeachJson.decodeFromJsonElement(StopMessage.serializer(), element)
                "finished" -> PeachJson.decodeFromJsonElement(FinishedMessage.serializer(), element)
                "surface" -> PeachJson.decodeFromJsonElement(SurfaceMessage.serializer(), element)
                "observation" -> PeachJson.decodeFromJsonElement(ObservationMessage.serializer(), element)
                "proposal" -> PeachJson.decodeFromJsonElement(ProposalMessage.serializer(), element)
                "say" -> PeachJson.decodeFromJsonElement(SayMessage.serializer(), element)
                "ask" -> PeachJson.decodeFromJsonElement(AskMessage.serializer(), element)
                "reply" -> PeachJson.decodeFromJsonElement(ReplyMessage.serializer(), element)
                "decision" -> PeachJson.decodeFromJsonElement(DecisionMessage.serializer(), element)
                "receipt" -> PeachJson.decodeFromJsonElement(ReceiptMessage.serializer(), element)
                "grant" -> PeachJson.decodeFromJsonElement(GrantMessage.serializer(), element)
                "control" -> PeachJson.decodeFromJsonElement(ControlMessage.serializer(), element)
                "handoff" -> PeachJson.decodeFromJsonElement(HandoffMessage.serializer(), element)
                "get" -> PeachJson.decodeFromJsonElement(GetMessage.serializer(), element)
                "get_result" -> PeachJson.decodeFromJsonElement(GetResultMessage.serializer(), element)
                "status" -> PeachJson.decodeFromJsonElement(StatusMessage.serializer(), element)
                "user_action" -> PeachJson.decodeFromJsonElement(UserActionMessage.serializer(), element)
                "error" -> PeachJson.decodeFromJsonElement(ErrorMessage.serializer(), element)
                "askModel" -> PeachJson.decodeFromJsonElement(AskModelMessage.serializer(), element)
                "modelAnswer" -> PeachJson.decodeFromJsonElement(ModelAnswerMessage.serializer(), element)
                else -> null
            }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun decodeJson(raw: String): PeachMessage? = try {
        decode(PeachJson.parseToJsonElement(raw).jsonObject)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    fun encodeToJsonObject(message: PeachMessage): JsonObject = when (message) {
        is HelloMessage -> PeachJson.encodeToJsonElement(HelloMessage.serializer(), message).jsonObject
        is TaskMessage -> PeachJson.encodeToJsonElement(TaskMessage.serializer(), message).jsonObject
        is ObserveMessage -> PeachJson.encodeToJsonElement(ObserveMessage.serializer(), message).jsonObject
        is OpenMessage -> PeachJson.encodeToJsonElement(OpenMessage.serializer(), message).jsonObject
        is CloseMessage -> PeachJson.encodeToJsonElement(CloseMessage.serializer(), message).jsonObject
        is StopMessage -> PeachJson.encodeToJsonElement(StopMessage.serializer(), message).jsonObject
        is FinishedMessage -> PeachJson.encodeToJsonElement(FinishedMessage.serializer(), message).jsonObject
        is SurfaceMessage -> PeachJson.encodeToJsonElement(SurfaceMessage.serializer(), message).jsonObject
        is ObservationMessage -> PeachJson.encodeToJsonElement(ObservationMessage.serializer(), message).jsonObject
        is ProposalMessage -> PeachJson.encodeToJsonElement(ProposalMessage.serializer(), message).jsonObject
        is SayMessage -> PeachJson.encodeToJsonElement(SayMessage.serializer(), message).jsonObject
        is AskMessage -> PeachJson.encodeToJsonElement(AskMessage.serializer(), message).jsonObject
        is ReplyMessage -> PeachJson.encodeToJsonElement(ReplyMessage.serializer(), message).jsonObject
        is DecisionMessage -> PeachJson.encodeToJsonElement(DecisionMessage.serializer(), message).jsonObject
        is ReceiptMessage -> PeachJson.encodeToJsonElement(ReceiptMessage.serializer(), message).jsonObject
        is GrantMessage -> PeachJson.encodeToJsonElement(GrantMessage.serializer(), message).jsonObject
        is ControlMessage -> PeachJson.encodeToJsonElement(ControlMessage.serializer(), message).jsonObject
        is HandoffMessage -> PeachJson.encodeToJsonElement(HandoffMessage.serializer(), message).jsonObject
        is GetMessage -> PeachJson.encodeToJsonElement(GetMessage.serializer(), message).jsonObject
        is GetResultMessage -> PeachJson.encodeToJsonElement(GetResultMessage.serializer(), message).jsonObject
        is StatusMessage -> PeachJson.encodeToJsonElement(StatusMessage.serializer(), message).jsonObject
        is UserActionMessage -> PeachJson.encodeToJsonElement(UserActionMessage.serializer(), message).jsonObject
        is ErrorMessage -> PeachJson.encodeToJsonElement(ErrorMessage.serializer(), message).jsonObject
        is AskModelMessage -> PeachJson.encodeToJsonElement(AskModelMessage.serializer(), message).jsonObject
        is ModelAnswerMessage -> PeachJson.encodeToJsonElement(ModelAnswerMessage.serializer(), message).jsonObject
    }

    fun encodeJson(message: PeachMessage): String = encodeToJsonObject(message).toString()

    internal fun decodeObservation(raw: JsonObject?): ObservationMessage? = raw?.let { decode(it) as? ObservationMessage }
    internal fun decodeProposal(raw: JsonObject): ProposalMessage? = decode(raw) as? ProposalMessage
    internal fun decodeGrant(raw: JsonObject?): GrantMessage? = raw?.let { decode(it) as? GrantMessage }
    internal fun decodeReceipt(raw: JsonObject): ReceiptMessage? = decode(raw) as? ReceiptMessage
    internal fun decodeUserAction(raw: JsonObject): UserActionMessage? = decode(raw) as? UserActionMessage
}

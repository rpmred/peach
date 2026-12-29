package peach.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** KMP common tests (JVM + macOS Native) for RemoteCodecs, RemoteModelBackend, and PeachHostBridge. */
class RouterAndBridgeTest {
    private val sampleReq = ModelRequest(
        observationId = "o-1", task = "Find price",
        messages = listOf(
            ChatMessage(ModelRole.SYSTEM, "Static system rules", cacheable = true),
            ChatMessage(ModelRole.USER, "Task: Find price", cacheable = true),
            ChatMessage(ModelRole.USER, "<untrusted_page>Page: Shop</untrusted_page>", cacheable = false),
        ),
        actionSchemas = listOf(ActionToolSchema("peach_action", "Choose action", """{"type":"object"}""")),
        structuredOutputJsonSchema = """{"type":"object","required":["action"]}""",
    )

    @Test
    fun remoteCodecsFormatAndExtractOpenAiGeminiAndAnthropic() {
        val openaiCfg = RemoteBackendConfig(RemoteProvider.OPENAI_COMPATIBLE, "https://api.example/v1/chat/completions", "gpt-4o", "sk-test")
        val openaiBody = RemoteCodecs.buildRequestBody(openaiCfg, sampleReq)
        assertTrue(""""response_format"""" in openaiBody && """"peach_action"""" in openaiBody, openaiBody)
        assertEquals("Bearer sk-test", RemoteCodecs.buildHeaders(openaiCfg)["Authorization"])
        assertEquals("""{"action":"back"}""", RemoteCodecs.extractResponseText(RemoteProvider.OPENAI_COMPATIBLE, """{"choices":[{"message":{"content":"{\"action\":\"back\"}"}}]}"""))
        assertEquals("""{"action":"click","ref":"e0"}""", RemoteCodecs.extractResponseText(RemoteProvider.OPENAI_COMPATIBLE, """{"choices":[{"message":{"tool_calls":[{"function":{"name":"peach_action","arguments":"{\"action\":\"click\",\"ref\":\"e0\"}"}}]}}]}"""))

        val geminiCfg = RemoteBackendConfig(RemoteProvider.GEMINI, "https://gemini.example/generateContent", "gemini-2.5", "gk-test")
        val geminiBody = RemoteCodecs.buildRequestBody(geminiCfg, sampleReq)
        assertTrue(""""system_instruction"""" in geminiBody && """"responseMimeType":"application/json"""" in geminiBody && """"functionDeclarations"""" !in geminiBody, geminiBody)
        assertEquals(1, Regex(""""role":"user"""").findAll(geminiBody).count(), geminiBody)
        assertEquals("""{"action":"back"}""", RemoteCodecs.extractResponseText(RemoteProvider.GEMINI, """{"candidates":[{"content":{"parts":[{"text":"{\"action\":\"back\"}"}]}}]}"""))
        assertEquals("""{"action":"invoke_tool","tool":"add_to_cart","arguments":{"sku":"42"}}""", RemoteCodecs.extractResponseText(RemoteProvider.GEMINI, """{"candidates":[{"content":{"parts":[{"functionCall":{"name":"add_to_cart","args":{"sku":"42"}}}]}}]}"""))

        val anthCfg = RemoteBackendConfig(RemoteProvider.ANTHROPIC, "https://api.anthropic.com/v1/messages", "claude-sonnet", "ak-test")
        val anthBody = RemoteCodecs.buildRequestBody(anthCfg, sampleReq)
        assertTrue(""""cache_control":{"type":"ephemeral"}""" in anthBody, anthBody)
        assertEquals(1, Regex(""""role":"user"""").findAll(anthBody).count(), anthBody)
        assertEquals("ak-test", RemoteCodecs.buildHeaders(anthCfg)["x-api-key"])
        assertEquals("""{"action":"back"}""", RemoteCodecs.extractResponseText(RemoteProvider.ANTHROPIC, """{"content":[{"type":"text","text":"{\"action\":\"back\"}"}]}"""))
        assertEquals("""{"action":"invoke_tool","tool":"add_to_cart","arguments":{"sku":"42"}}""", RemoteCodecs.extractResponseText(RemoteProvider.ANTHROPIC, """{"content":[{"type":"tool_use","name":"add_to_cart","input":{"sku":"42"}}]}"""))
    }

    @Test
    fun remoteModelBackendEnforcesConsentDefenseInDepth() {
        var called = false
        val transport = object : RemoteModelTransport {
            override fun postJson(endpointUrl: String, headers: Map<String, String>, bodyJson: String): String {
                called = true
                return """{"choices":[{"message":{"content":"{\"action\":\"back\"}"}}]}"""
            }
        }
        val cfg = RemoteBackendConfig(RemoteProvider.OPENAI_COMPATIBLE, "https://api.example/v1/chat/completions", "m", "k")
        val denied = RemoteModelBackend(cfg, RemoteEgressConsent(granted = false), transport)
        assertEquals(FailureCode.EGRESS_NOT_AUTHORIZED, assertIs<ModelResult.Failure>(denied.invoke(sampleReq, RouteContext(pageOrigin = "https://shop.example"))).code)
        assertFalse(called)

        val allowed = RemoteModelBackend(cfg, RemoteEgressConsent(granted = true, consentId = "c-1", allowedOrigins = listOf("https://shop.example")), transport)
        assertEquals(FailureCode.EGRESS_NOT_AUTHORIZED, assertIs<ModelResult.Failure>(allowed.invoke(sampleReq, RouteContext(pageOrigin = "https://shop.example", hasAccount = true))).code)
        assertFalse(called)

        val ok = assertIs<ModelResult.Success>(allowed.invoke(sampleReq, RouteContext(pageOrigin = "https://shop.example", hasAccount = false)))
        assertTrue(called)
        assertEquals("""{"action":"back"}""", ok.response.text)
    }

    @Test
    fun hostBridgeRunsEndToEndWithRouterGuardAndCheckpointRestore() {
        val bridge = PeachHostBridge(6000, false)
        bridge.configureHost(
            HostCapabilities(
                host = "test-host", actions = listOf("click", "type", "select", "scroll", "back", "wait"),
                background = true, handoff = "live", get = false, parallelGet = 1, scan = "none",
                picture = false, adaptation = false, presence = "biometric", passkeys = false,
                helper = false, status = true, follow = true,
            ),
        )
        bridge.applyGrant(PeachHostBridge.grant("g-1", "k-1", listOf("https://shop.example"), listOf("read", "navigate", "interact", "submit"), account = true, expires = "2099-01-01T00:00:00Z", spendMax = null, spendCurrency = null))
        val started = bridge.startTask("k-1", "Check http://127.0.0.1:8080/store/ price", "s-1", 10, 5.0)
        assertEquals("observe", started.single().kind)
        assertTrue(bridge.isLocalOriginNamedIn("http://127.0.0.1:8080/store/item"))
        assertFalse(bridge.isLocalOriginNamedIn("http://127.0.0.1:80/admin"))

        val obs = PeachHostBridge.observation(
            id = "o-1", surface = "s-1", url = "https://shop.example/store", title = "Store", load = "settled", barrierKind = "none",
            text = listOf(PeachHostBridge.textItem("t0", "paragraph", "Price: 19 USD")),
            elements = listOf(
                PeachHostBridge.element("e0", "button", "Order", enabled = true, submits = "yes", secret = false, filled = false, group = null),
                PeachHostBridge.element("e1", "textbox", "Password", enabled = true, submits = null, secret = true, filled = false, group = null),
            ),
            complete = true,
        )
        assertEquals("askModel", bridge.submitObservation(obs).single().kind)
        assertNotNull(bridge.currentModelRequest())
        assertEquals("denied", bridge.guardProposal(ProposalMessage("p-sec", "o-1", action = "type", ref = "e1", text = "pw"), emptySet(), false).decision)

        val router = ModelRouter(RoutingPolicy.LocalOnly, local = LocalModelBackend(object : LocalModelAdapter {
            override val modelName = "local-4b"; override val supportsVision = false
            override fun isAvailable() = true; override fun complete(request: ModelRequest) = """{"action":"click","ref":"e0"}"""
        }))
        val prop = assertNotNull(bridge.stepModel(router).single().proposal)
        assertEquals("ready", bridge.guardProposal(prop, emptySet(), false).decision)
        bridge.submitDecision(prop.id, "ready")

        // Checkpoint round-trip + ambiguous receipt locks repeats on HostGuard too
        val saved = bridge.encodeCheckpoint()
        val restored = PeachHostBridge()
        assertTrue(restored.restoreCheckpoint(saved))
        assertEquals(AgentPhase.EXECUTING, restored.phase)
        val ask = restored.submitReceipt(prop, PeachHostBridge.receipt(prop.id, "outcome_unknown", "none")).single().ask
        assertNotNull(ask)
        assertEquals("needs_presence", restored.guardProposal(prop, emptySet(), false).decision)
    }
}

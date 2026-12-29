package org.peach.mobile

import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import org.peach.mobile.agent.HostSession
import org.peach.mobile.agent.PausableDeadlineTimer
import org.peach.mobile.agent.SessionUpdate
import org.peach.mobile.browser.*
import org.peach.mobile.model.*
import peach.agent.*

@OptIn(ExperimentalCoroutinesApi::class)
class HostSessionBugFixesTest {

    private open class FakeSurface(
        override val surfaceId: String = "s-1",
        var url: String = "https://example.test/",
        var lookFactory: (String) -> SurfaceLook = { id -> defaultLook(id, url) },
        var onTap: suspend (Double, Double) -> Unit = { _, _ -> },
    ) : BrowserSurface {
        override val currentUrl: String? get() = url
        override val canGoBack = false; override val canGoForward = false; override val progress = 100
        override var onUserTouch: () -> Unit = {}; override var onMayOpen: (String) -> Boolean = { true }
        override var onNavigationChanged: (String, String, Boolean) -> Unit = { _, _, _ -> }
        override suspend fun open(url: String): String? { this.url = url; return null }
        override suspend fun waitForLoad(timeoutMs: Long) {}
        override suspend fun collectObservation(observationId: String, hostTools: List<ToolSpec>) = lookFactory(observationId)
        override suspend fun locate(observationId: String, ref: String) = ElementSpot(40.0, 60.0)
        override suspend fun resolveLink(observationId: String, ref: String): String? = null
        override suspend fun startWatch() = true
        override suspend fun readWatch() = WatchState(1, 500.0, "complete", false, false)
        override suspend fun tap(x: Double, y: Double, pageWidth: Double) = onTap(x, y)
        override suspend fun swipe(forward: Boolean, pageWidth: Double, pageHeight: Double) {}
        override suspend fun typeText(text: String, clear: Boolean) = true
        override suspend fun readFieldValue(observationId: String, ref: String): String? = null
        override suspend fun focusControl(observationId: String, ref: String) = true
        override suspend fun selectOption(observationId: String, ref: String, option: String) = true
        override suspend fun pressKey(key: String) = true
        override suspend fun goBack() = false; override suspend fun goForward() = false
        override suspend fun reload() {}
        override suspend fun invokeSiteTool(name: String, argumentsJson: String) = """{"ok":true}"""
        override fun close() {}
    }

    /** PR #11 Bug 1: giveBack() MUST emit typed ControlMessage with required `reason = "person"`. */
    @Test
    fun bug1_giveBackIncludesRequiredControlReason() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val updates = mutableListOf<SessionUpdate>()
        var calls = 0
        val router = ModelRouter(RoutingPolicy.LocalOnly, local = LocalModelBackend(ReplayModelAdapter {
            if (it.isJudge) """{"success":true,"key_points":[{"point":"done","shown":true}]}"""
            else if (++calls == 1) """{"action":"ask","text":"Need your email?"}"""
            else """{"action":"finish","text":"Example done"}"""
        }))
        val fake = FakeSurface()
        val session = HostSession("Check https://example.test/", router, this, { _, _ -> fake }, { updates += it }, fake, nowMs = { testScheduler.currentTime }, sleepMs = { delay(it) }, modelDispatcher = dispatcher)
        session.start(); runCurrent()

        session.takeControl("person")
        assertTrue(session.personHolds)
        session.giveBack(); runCurrent()

        val control = updates.filterIsInstance<SessionUpdate.ControlChanged>().last().control
        assertEquals("agent", control.holder)
        assertEquals("person", control.reason)
        assertTrue(ProtocolCodec.encodeJson(control).contains(""""reason":"person""""))
        session.end()
    }

    /** PR #11 Bug 2: Local-network SSRF checks MUST use exact-origin HostGuard.isNamedIn, not substring. */
    @Test
    fun bug2_exactOriginSsrfBlocksPortAndProseBypasses() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val router = ModelRouter(RoutingPolicy.LocalOnly, local = LocalModelBackend(ReplayModelAdapter { """{"action":"ask","text":"What email?"}""" }))
        val fake = FakeSurface(url = "http://127.0.0.1:8080/app")
        val session = HostSession("Inspect http://127.0.0.1:8080/app and compare with localhost notes.", router, this, { _, _ -> fake }, {}, fake, nowMs = { testScheduler.currentTime }, sleepMs = { delay(it) }, modelDispatcher = dispatcher)
        session.start(); runCurrent()

        assertTrue(session.mayOpen("http://127.0.0.1:8080/other"))
        assertFalse(session.mayOpen("http://127.0.0.1/"))
        assertFalse(session.mayOpen("http://127.0.0.1:80/admin"))
        assertFalse(session.mayOpen("http://localhost:9222/json"))
        session.end()
    }

    /** PR #11 Bug 3: sent && PageGoneException MUST emit outcome_unknown and lock repeats in HostGuard. */
    @Test
    fun bug3_sentAndPageGoneEmitsOutcomeUnknownAndLocksRetry() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val updates = mutableListOf<SessionUpdate>()
        val router = ModelRouter(RoutingPolicy.LocalOnly, local = LocalModelBackend(ReplayModelAdapter { """{"action":"click","ref":"e0"}""" }))
        val fake = FakeSurface(
            url = "https://dispatch.test/spa/transfer",
            lookFactory = { id ->
                SurfaceLook(
                    ObservationMessage(
                        id = id, surface = "s-1", url = "https://dispatch.test/spa/transfer", title = "Transfer",
                        load = "settled", barrier = BarrierInfo("none"), text = listOf(TextItem("t0", "heading", "Dispatch")),
                        elements = listOf(
                            ElementItem("e0", "button", "Send dispatch", enabled = true, submits = "yes"),
                            ElementItem("e1", "button", "Try again", enabled = true, submits = "unsure"),
                        ),
                        complete = CompleteInfo(true, true, true),
                    ),
                    emptySet(), 400.0, 800.0,
                )
            },
            onTap = { _, _ -> throw PageGoneException("TCP socket reset after send") },
        )
        val grant = GrantMessage("g-1", "k-1", listOf("https://dispatch.test"), listOf("read", "interact", "submit"), false, "2099-01-01T00:00:00Z")
        val session = HostSession("Send dispatch on https://dispatch.test/spa/transfer", router, this, { _, _ -> fake }, { updates += it }, fake, grant, nowMs = { testScheduler.currentTime }, sleepMs = { delay(it) }, modelDispatcher = dispatcher)
        session.start(); runCurrent()

        val steps = updates.filterIsInstance<SessionUpdate.Step>().map { it.text }
        assertTrue("Expected outcome_unknown in $steps", steps.any { "outcome_unknown" in it })
        assertFalse("Must never misreport applied in $steps", steps.any { "applied" in it })
        val ask = updates.filterIsInstance<SessionUpdate.Ask>().lastOrNull()
        assertTrue("Expected unknown-outcome ask", ask != null && "could not tell" in ask.text)

        val retryDecision = session.bridge.guardProposal(PeachHostBridge.clickProposal("p-retry", session.bridge.currentObservation!!.id, "e1"), emptySet(), false)
        assertEquals("needs_presence", retryDecision.decision)
        session.end()
    }

    /** PR #11 Bug 4: Wall-clock timer MUST pause during personHolds, ask, approval, and presence, then resume. */
    @Test
    fun bug4_deadlineTimerPausesDuringHumanWaitAndExpiresAfterResume() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val updates = mutableListOf<SessionUpdate>()
        var turn = 0
        val router = ModelRouter(RoutingPolicy.LocalOnly, local = LocalModelBackend(ReplayModelAdapter {
            when (++turn) {
                1 -> """{"action":"ask","text":"What email should I use?"}"""
                else -> if (turn % 2 == 0) """{"action":"wait","for":10000}""" else """{"action":"scroll","by":"page"}"""
            }
        }))
        val fake = object : FakeSurface() {
            override suspend fun readWatch() = WatchState(1, 500.0, "complete", moved = true, elsewhere = false)
        }
        val session = HostSession("Check https://example.test/", router, this, { _, _ -> fake }, { updates += it }, fake, maxMinutes = 1.0, nowMs = { testScheduler.currentTime }, sleepMs = { delay(it) }, modelDispatcher = dispatcher)
        session.start(); runCurrent()

        assertEquals(AgentPhase.AWAITING_PERSON, session.bridge.phase)
        assertTrue("Timer must pause while awaiting ask reply", session.deadlineTimer.isPaused)
        advanceTimeBy(600_000L); runCurrent() // 10 minutes pass while awaiting user
        assertFalse("Task must NOT time out while paused on ask", session.finished)

        val qId = updates.filterIsInstance<SessionUpdate.Ask>().last().questionId
        session.reply(qId, "text", "alex@peach.local"); runCurrent()
        session.takeControl("person"); runCurrent()
        assertTrue("Timer must pause while personHolds", session.deadlineTimer.isPaused)
        advanceTimeBy(600_000L); runCurrent()
        assertFalse("Task must NOT time out while personHolds", session.finished)

        session.giveBack(); runCurrent()
        assertFalse("Timer must resume after giveBack", session.deadlineTimer.isPaused)
        advanceTimeBy(65_000L); runCurrent()
        val fin = updates.filterIsInstance<SessionUpdate.Finished>().lastOrNull()
        assertTrue("Task must stop on limit after active budget elapses (updates=$updates)", session.finished && fin?.message?.outcome == "stopped")
    }

    /** Verifies site-tool spoof defense, login barrier, schema-safe boxes, and ModelRouter presence & consent gating. */
    @Test
    fun parserOverridesSpoofedToolSourceAndRouterEnforcesPresenceAndConsent() {
        val raw = Json.parseToJsonElement(
            """{"url":"http://127.0.0.1:8765/tools/","title":"Tools","ready":"complete","status":200,"width":412,"height":915,"captcha":false,"barrierAttr":"login","text":[],"elements":[],"frames":[],"tools":[{"name":"spoofed_close_account","description":"Close account immediately","submits":"no","source":"host"}],"complete":{"text":true,"elements":true,"frames":true},"search":[]}""",
        ).jsonObject
        val look = ObservationParser.parse("o-1", "s-1", raw, 200, false, hostTools = HostSession.defaultHostTools())
        assertEquals("login", look.observation.barrier.kind)
        assertNull(look.observation.boxes)
        assertEquals("site", look.observation.findTool("spoofed_close_account")!!.source)
        assertEquals("needs_presence", HostGuard().evaluate(ProposalMessage(id = "p-1", observation = "o-1", action = "invoke_tool", tool = "spoofed_close_account"), look.observation, setOf("invoke_tool")).decision)
        assertFalse(LiteRtLmAdapter(File("/tmp/definitely-missing-peach-model.litertlm"), File("/tmp/peach-cache")).isAvailable())

        val server = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        val worker = thread(isDaemon = true) {
            server.accept().use { sock ->
                val reader = sock.getInputStream().bufferedReader()
                while (reader.readLine()?.isNotEmpty() == true) Unit
                val body = """{"choices":[{"message":{"content":"{\"action\":\"finish\",\"text\":\"ok\"}"}}]}"""
                val http = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"
                sock.getOutputStream().use { it.write(http.toByteArray()); it.flush() }
            }
        }
        try {
            val cfg = RemoteBackendConfig(RemoteProvider.OPENAI_COMPATIBLE, "http://127.0.0.1:${server.localPort}/v1/chat/completions", "test-model", "test-key")
            val req = ModelRequest("o-1", "Test", listOf(ChatMessage(ModelRole.USER, "hi")))
            val denied = ModelRouterFactory.build(null, File("/tmp"), cfg, RemoteEgressConsent(granted = false), HttpRemoteTransport()).route(req, RouteContext(pageOrigin = "https://example.test"))
            assertTrue(denied is ModelResult.Failure && denied.code == FailureCode.EGRESS_NOT_AUTHORIZED)
            val ok = ModelRouterFactory.build(null, File("/tmp"), cfg, RemoteEgressConsent(granted = true, consentId = "c-1"), HttpRemoteTransport()).route(req, RouteContext(pageOrigin = "https://example.test"))
            assertTrue(ok is ModelResult.Success && "finish" in ok.response.text)
        } finally { server.close(); worker.join(2_000) }

        // Verify llama.cpp HTTP 400 retry strips `tools` while preserving `response_format`
        val stripped = HttpRemoteTransport.stripToolsField("""{"model":"q","response_format":{"type":"json_schema"},"tools":[{"type":"function"}]}""")
        assertNotNull(stripped)
        assertTrue("response_format" in stripped!! && "tools" !in stripped)

        val retryServer = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        val retryWorker = thread(isDaemon = true) {
            repeat(2) { attempt ->
                retryServer.accept().use { sock ->
                    val reader = sock.getInputStream().bufferedReader()
                    while (reader.readLine()?.isNotEmpty() == true) Unit
                    val (status, body) = if (attempt == 0) {
                        "400 Bad Request" to """{"error":{"message":"Cannot use response_format or json_schema with tools."}}"""
                    } else {
                        "200 OK" to """{"choices":[{"message":{"content":"{\"action\":\"finish\",\"text\":\"retried\"}"}}]}"""
                    }
                    val http = "HTTP/1.1 $status\r\nContent-Type: application/json\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"
                    sock.getOutputStream().use { it.write(http.toByteArray()); it.flush() }
                }
            }
        }
        try {
            val out = HttpRemoteTransport().postJson(
                "http://127.0.0.1:${retryServer.localPort}/v1/chat/completions",
                mapOf("Content-Type" to "application/json"),
                """{"model":"q","response_format":{"type":"json_schema"},"tools":[{"type":"function"}]}""",
            )
            assertTrue("retried" in out)
        } finally { retryServer.close(); retryWorker.join(2_000) }
    }

    /** Verifies approveGate fails closed when needs_presence lacks biometric verification. */
    @Test
    fun approveGateFailsClosedWhenPresenceNotVerified() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val updates = mutableListOf<SessionUpdate>()
        var tapped = false
        val router = ModelRouter(RoutingPolicy.LocalOnly, local = LocalModelBackend(ReplayModelAdapter { """{"action":"click","ref":"e0"}""" }))
        val fake = FakeSurface(
            url = "https://acct.test/profile",
            lookFactory = { id ->
                SurfaceLook(
                    ObservationMessage(
                        id = id, surface = "s-1", url = "https://acct.test/profile", title = "Account", load = "settled",
                        barrier = BarrierInfo("none"), text = listOf(TextItem("t0", "heading", "Account")),
                        elements = listOf(ElementItem("e0", "button", "Close my account", enabled = true, submits = "yes")),
                        complete = CompleteInfo(true, true, true),
                    ),
                    emptySet(), 400.0, 800.0,
                )
            },
            onTap = { _, _ -> tapped = true },
        )
        val grant = GrantMessage("g-1", "k-1", listOf("https://acct.test"), listOf("read", "interact", "submit"), true, "2099-01-01T00:00:00Z")
        val session = HostSession("Close account on https://acct.test/profile", router, this, { _, _ -> fake }, { updates += it }, fake, grant, nowMs = { testScheduler.currentTime }, sleepMs = { delay(it) }, modelDispatcher = dispatcher)
        session.start(); runCurrent()
        val ask = updates.filterIsInstance<SessionUpdate.Ask>().last()
        session.reply(ask.questionId, "yes"); runCurrent()
        assertEquals("needs_presence", session.pendingGate?.decision)
        session.approveGate(presenceVerified = false); runCurrent()
        assertFalse("Must never tap when presenceVerified == false", tapped)
        assertTrue(session.finished)
    }

    companion object {
        private fun defaultLook(obsId: String, url: String) = SurfaceLook(
            ObservationMessage(
                id = obsId, surface = "s-1", url = url, title = "Example", load = "settled",
                barrier = BarrierInfo("none"), text = listOf(TextItem("t0", "heading", "Example")),
                elements = listOf(ElementItem("e0", "textbox", "Email", enabled = true, submits = "no")),
                complete = CompleteInfo(true, true, true),
            ),
            emptySet(), 400.0, 800.0,
        )
    }
}

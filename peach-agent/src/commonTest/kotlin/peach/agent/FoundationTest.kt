package peach.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonPrimitive

/** KMP common tests (JVM + macOS Native) for typed protocol models, checkpoints, and WorkingMemory. */
class FoundationTest {
    private val sampleObs = ObservationMessage(
        id = "o-1",
        surface = "s-1",
        url = "https://shop.example/kettles",
        title = "Kettles",
        text = listOf(
            TextItem("t0", "heading", "Blue Kettle", level = 1),
            TextItem("t1", "paragraph", "Price: \$29.99"),
            TextItem("t2", "paragraph", "Availability: In stock"),
        ),
        elements = listOf(
            ElementItem("e0", "button", "Buy now", enabled = true, submits = "yes"),
            ElementItem("e1", "textbox", "Password", enabled = true, secret = true),
            ElementItem("e2", "link", "Details", enabled = true, submits = "no", group = "Blue"),
        ),
        complete = CompleteInfo(text = true, elements = true, frames = true),
    )

    @Test
    fun protocolCodecRoundTripsTypedWireMessages() {
        val hello = HelloMessage(
            host = "macos-desktop",
            actions = listOf("click", "type", "batch"),
            handoff = "live",
            get = true,
            parallelGet = 4,
            presence = "biometric",
            status = true,
            follow = true,
        )
        val helloJson = ProtocolCodec.encodeJson(hello)
        assertTrue(""""spec":2""" in helloJson, helloJson)
        val decodedHello = assertIs<HelloMessage>(ProtocolCodec.decodeJson(helloJson))
        assertEquals(hello, decodedHello)

        val iconObs = ObservationMessage(
            id = "o-icon", surface = "s-1", url = "https://shop.example/",
            elements = listOf(ElementItem(ref = "e0", role = "button", name = "", enabled = true)),
            dialogs = listOf(DialogInfo()),
        )
        val iconJson = ProtocolCodec.encodeJson(iconObs)
        assertTrue(""""name":""""" in iconJson && """"kind":"alert"""" in iconJson, iconJson)
        val receiptJson = ProtocolCodec.encodeJson(ReceiptMessage(proposal = "p-1", result = "applied", steps = listOf(StepReceipt(0, "applied"))))
        assertTrue(""""effect":"none"""" in receiptJson, receiptJson)
        assertTrue(""""text":""""" in ProtocolCodec.encodeJson(ModelAnswerMessage("o-1", "")))

        val pointProposal = ProposalMessage(id = "p-1", observation = "o-1", action = "click", at = listOf(250.0, 20.0))
        val encodedJson = ProtocolCodec.encodeJson(pointProposal)
        assertTrue("[250,20]" in encodedJson, encodedJson)
        val decodedProposal = assertIs<ProposalMessage>(ProtocolCodec.decodeJson(encodedJson))
        assertEquals(listOf(250.0, 20.0), decodedProposal.at)

        val waitProposal = ProposalMessage(id = "p-2", observation = "o-1", action = "wait", waitFor = JsonPrimitive("settled"))
        val decodedWait = assertIs<ProposalMessage>(ProtocolCodec.decodeJson(ProtocolCodec.encodeJson(waitProposal)))
        assertEquals("settled", decodedWait.waitFor?.content)
        assertNull(ProtocolCodec.decodeJson("""{"type":"teleport","id":"x"}"""))
    }

    @Test
    fun agentCheckpointPreservesAllSealedStatesAndWorkingMemory() {
        val mem = WorkingMemory()
        mem.recordLeftPage(sampleObs)
        mem.putFact("cheapest", "Blue Kettle (\$29.99)")
        mem.keepNote("Blue kettle is in stock")
        mem.appendAction(ActionLogEntry("click", "Details", expect = "opens details", group = "Blue"))

        val states = listOf(
            AgentState.Idle,
            AgentState.Observing("k-1", "s-1"),
            AgentState.Deciding("k-1", "o-1", retryReason = "invalid ref"),
            AgentState.AwaitingApproval("k-1", "p-1", "outside grant"),
            AgentState.AwaitingPresence("k-1", "p-2", "payment"),
            AgentState.AwaitingPerson("k-1", PersonWaitKind.WALL_HANDOFF, "q-1", "Solve captcha"),
            AgentState.Executing("k-1", "p-3", awaitingReceipt = true),
            AgentState.Verifying("k-1", "o-1", "Blue is \$29.99"),
            AgentState.Finished("k-1", "done", "Blue is \$29.99", from = listOf("o-1")),
        )
        for (st in states) {
            val cp = AgentCheckpoint(
                state = st,
                taskId = "k-1",
                taskText = "Find cheapest kettle",
                surface = "s-1",
                stepsLeft = 7,
                currentObservation = sampleObs,
                mayHaveBeenSent = setOf("shop.example|click|button|Buy now|"),
                memory = mem,
            )
            val encoded = cp.encode()
            assertTrue(""""version":1""" in encoded, encoded)
            val restored = assertNotNull(AgentCheckpoint.decode(encoded))
            assertEquals(st, restored.state)
            assertEquals(st.phase, restored.state.phase)
            assertEquals("Blue Kettle (\$29.99)", restored.memory.allFacts()["cheapest"])
            assertEquals(1, restored.memory.visitCount("https://shop.example/kettles"))
        }
        assertNull(AgentCheckpoint.decode("{}"))
        assertNull(AgentCheckpoint.decode("""{"version":1}"""))
        assertNull(AgentCheckpoint.decode("""{"version":999,"state":{"type":"idle"}}"""))
    }

    @Test
    fun workingMemoryTracksVisitsFactsAndDetectsLoops() {
        val mem = WorkingMemory()
        mem.recordLeftPage(sampleObs)
        assertEquals(1, mem.visitCount("https://shop.example/kettles"))
        assertEquals("\$29.99", mem.allFacts()["Price"])
        assertEquals("In stock", mem.allFacts()["Availability"])

        val fp = WorkingMemory.domFingerprint(sampleObs)
        assertIs<LoopDecision.Proceed>(mem.checkAndRecordSingleMove(fp, "click", "k|click|e2", "Blue", stillLoading = false))
        assertIs<LoopDecision.WarnOnce>(mem.checkAndRecordSingleMove(fp, "click", "k|click|e2", "Blue", stillLoading = false))
        assertIs<LoopDecision.Stuck>(mem.checkAndRecordSingleMove(fp, "click", "k|click|e2", "Blue", stillLoading = false))

        mem.clearLoopTracking()
        assertIs<LoopDecision.Proceed>(mem.checkAndRecordSingleMove(fp, "click", "k|click|e2", "Blue", stillLoading = false))
        repeat(8) { i -> mem.recordFetched("https://shop.example/p$i", "P$i", "Item $i") }
        assertEquals(8, mem.recentPagesRead().size)
        mem.recordLeftPage(sampleObs.copy(url = "https://shop.example/next"))
        assertEquals(6, mem.recentPagesRead().size)
    }

    @Test
    fun typedHostGuardEnforcesSecretGraveAndUnclearSendPolicies() {
        val guard = HostGuard()
        val actions = setOf("click", "type", "navigate")
        assertEquals("denied", guard.evaluate(ProposalMessage("p-1", "o-1", action = "type", ref = "e1", text = "pw"), sampleObs, actions).decision)
        assertEquals("denied", guard.evaluate(ProposalMessage("p-2", "o-1", action = "click", ref = "e0"), sampleObs, actions).decision)
        val spendGrant = GrantMessage(
            id = "g-1", task = "k-1", origins = listOf("https://shop.example"),
            allows = listOf("read", "navigate", "interact", "submit"), account = true,
            expires = "2099-01-01T00:00:00Z", spend = SpendLimit("50.00", "USD"),
        )
        assertEquals("needs_presence", guard.evaluate(ProposalMessage("p-3", "o-1", action = "click", ref = "e0"), sampleObs, actions, spendGrant).decision)
        assertEquals("ready", guard.evaluate(ProposalMessage("p-4", "o-1", action = "click", ref = "e2"), sampleObs, actions, spendGrant).decision)
        guard.recordReceipt(ProposalMessage("p-3", "o-1", action = "click", ref = "e0"), sampleObs, ReceiptMessage("p-3", "outcome_unknown", "none"), spendGrant)
        assertEquals("needs_presence", guard.evaluate(ProposalMessage("p-5", "o-1", action = "click", ref = "e0"), sampleObs, actions, spendGrant).decision)
        val badGrant = guard.evaluateJson(ProtocolCodec.encodeJson(ProposalMessage("p-6", "o-1", action = "click", ref = "e2")), ProtocolCodec.encodeJson(sampleObs), actions, grantJson = "{broken")
        assertTrue(""""decision":"needs_approval"""" in badGrant, badGrant)
    }
}

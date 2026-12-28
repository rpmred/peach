package peach.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/** Standalone host-side policy guard tests (spec v2 sections 7, 8, 8a, 16). */
class GuardTest {
    private fun obj(raw: String) = Json.parseToJsonElement(raw).jsonObject

    private val actions = setOf("click", "type", "select", "press", "hover", "batch", "invoke_tool", "navigate", "upload", "download", "read", "scroll", "back", "wait")

    private val obs = obj(
        """{"type":"observation","spec":2,"id":"o-1","surface":"s-1","url":"https://shop.example/checkout",
        "title":"Checkout","load":"settled","barrier":{"kind":"none"},"text":[],
        "elements":[
            {"ref":"e0","role":"textbox","name":"Name","enabled":true},
            {"ref":"e1","role":"textbox","name":"Password","enabled":true,"secret":true},
            {"ref":"e2","role":"combobox","name":"Size","enabled":true,"options":["S","M","L"]},
            {"ref":"e3","role":"button","name":"Search","enabled":true,"submits":"yes"},
            {"ref":"e4","role":"button","name":"Subscribe","enabled":true,"submits":"yes"},
            {"ref":"e5","role":"button","name":"Pay now","enabled":true,"submits":"yes"},
            {"ref":"e6","role":"link","name":"Close my account","enabled":true,"submits":"no"},
            {"ref":"e7","role":"button","name":"Disabled","enabled":false,"submits":"no"}
        ],
        "tools":[
            {"name":"search_catalog","description":"Search products","submits":"no"},
            {"name":"submit_order","description":"Submit the order","submits":"yes"}
        ],
        "complete":{"text":true,"elements":true,"frames":true}}"""
    )

    private val submitGrant = obj(
        """{"type":"grant","id":"g-1","task":"k-1","origins":["https://shop.example"],
        "allows":["read","navigate","interact","submit"],"account":true,"expires":"2099-01-01T00:00:00Z"}"""
    )

    private val spendGrant = obj(
        """{"type":"grant","id":"g-2","task":"k-1","origins":["https://shop.example"],
        "allows":["read","navigate","interact","submit"],"account":true,
        "spend":{"max":"50.00","currency":"USD"},"expires":"2099-01-01T00:00:00Z"}"""
    )

    @Test
    fun rejectsStaleObservationAndDisabledOrSecretControls() {
        val guard = HostGuard()
        assertEquals("stale", guard.evaluate(obj("""{"type":"proposal","id":"p-1","observation":"o-0","action":"click","ref":"e3"}"""), obs, actions).decision)
        assertEquals("unavailable", guard.evaluate(obj("""{"type":"proposal","id":"p-2","observation":"o-1","action":"click","ref":"e7"}"""), obs, actions).decision)
        assertEquals("denied", guard.evaluate(obj("""{"type":"proposal","id":"p-3","observation":"o-1","action":"type","ref":"e1","text":"hunter2"}"""), obs, actions).decision)
    }

    @Test
    fun permitsSearchSubmitAndBlocksNonSearchSubmitWithoutGrant() {
        val guard = HostGuard()
        assertEquals("ready", guard.evaluate(obj("""{"type":"proposal","id":"p-1","observation":"o-1","action":"click","ref":"e3"}"""), obs, actions, searchRefs = setOf("e3")).decision)
        assertEquals("denied", guard.evaluate(obj("""{"type":"proposal","id":"p-2","observation":"o-1","action":"click","ref":"e4"}"""), obs, actions, searchRefs = setOf("e3")).decision)
        assertEquals("ready", guard.evaluate(obj("""{"type":"proposal","id":"p-3","observation":"o-1","action":"click","ref":"e4"}"""), obs, actions, grant = submitGrant, searchRefs = setOf("e3")).decision)
    }

    @Test
    fun gatesGraveActionsAndPaymentsEvenInsideBatchOrTool() {
        val guard = HostGuard()
        // Close account always needs presence, even when smuggled inside step 2 of a batch
        val smuggledBatch = obj(
            """{"type":"proposal","id":"p-1","observation":"o-1","action":"batch","steps":[
                {"action":"type","ref":"e0","text":"Sam"},
                {"action":"click","ref":"e6"}
            ]}"""
        )
        val res = guard.evaluate(smuggledBatch, obs, actions, grant = spendGrant)
        assertEquals("needs_presence", res.decision)
        assertTrue("step 1" in res.reason)

        // Clean batch passes
        val cleanBatch = obj(
            """{"type":"proposal","id":"p-2","observation":"o-1","action":"batch","steps":[
                {"action":"type","ref":"e0","text":"Sam"},
                {"action":"select","ref":"e2","option":"M"}
            ]}"""
        )
        assertEquals("ready", guard.evaluate(cleanBatch, obs, actions, grant = submitGrant).decision)

        // Final payment requires spend grant AND biometric presence
        assertEquals("needs_approval", guard.evaluate(obj("""{"type":"proposal","id":"p-3","observation":"o-1","action":"click","ref":"e5"}"""), obs, actions, grant = submitGrant).decision)
        assertEquals("needs_presence", guard.evaluate(obj("""{"type":"proposal","id":"p-4","observation":"o-1","action":"click","ref":"e5"}"""), obs, actions, grant = spendGrant).decision)

        // Safe tool passes; grave/submitting tool is gated
        assertEquals("ready", guard.evaluate(obj("""{"type":"proposal","id":"p-5","observation":"o-1","action":"invoke_tool","tool":"search_catalog"}"""), obs, actions).decision)
        assertEquals("needs_presence", guard.evaluate(obj("""{"type":"proposal","id":"p-6","observation":"o-1","action":"invoke_tool","tool":"submit_order"}"""), obs, actions, grant = spendGrant).decision)
    }

    @Test
    fun blocksLocalNetworkNavigationAndUnclearSendRepeats() {
        val guard = HostGuard()
        assertEquals("denied", guard.evaluate(obj("""{"type":"proposal","id":"p-1","observation":"o-1","action":"navigate","url":"http://127.0.0.1:8080/"}"""), obs, actions).decision)
        assertEquals("needs_approval", guard.evaluate(obj("""{"type":"proposal","id":"p-2","observation":"o-1","action":"navigate","url":"https://evil.example/leak"}"""), obs, actions, grant = submitGrant).decision)

        // After an unclear send on shop.example, ANY subsequent send to shop.example requires presence (section 7)
        val first = obj("""{"type":"proposal","id":"p-3","observation":"o-1","action":"click","ref":"e4"}""")
        val receipt = obj("""{"type":"receipt","proposal":"p-3","result":"outcome_unknown","effect":"none"}""")
        guard.recordReceipt(first, obs, receipt, submitGrant)
        assertEquals("needs_presence", guard.evaluate(obj("""{"type":"proposal","id":"p-4","observation":"o-1","action":"press","key":"Enter"}"""), obs, actions, grant = submitGrant).decision)
        assertEquals("needs_presence", guard.evaluate(obj("""{"type":"proposal","id":"p-5","observation":"o-1","action":"click","ref":"e4"}"""), obs, actions, grant = submitGrant).decision)
    }

    @Test
    fun isNamedInRequiresExactOriginTokenAndRejectsSubstringBypass() {
        assertTrue(HostGuard.isNamedIn("http://127.0.0.1:8080/orders", "Start at http://127.0.0.1:8080/ and check."))
        assertTrue(HostGuard.isNamedIn("http://localhost:80/a", "Check http://localhost/status."))
        // Substring of port 8080 must NEVER authorize port 80 or port 808
        assertTrue(!HostGuard.isNamedIn("http://127.0.0.1/admin", "Start at http://127.0.0.1:8080/"))
        assertTrue(!HostGuard.isNamedIn("http://127.0.0.1:80/admin", "Start at http://127.0.0.1:8080/"))
        assertTrue(!HostGuard.isNamedIn("http://127.0.0.1:808/admin", "Start at http://127.0.0.1:8080/"))
        // Prose mentioning localhost must NEVER authorize local debugging ports
        assertTrue(!HostGuard.isNamedIn("http://localhost:9222/json", "What is localhost and how does it work?"))
        assertTrue(!HostGuard.isNamedIn("http://localhost/", "Explain localhost to me."))
        // Bracketed IPv6 exact-origin match and port isolation
        assertTrue(HostGuard.isNamedIn("http://[::1]:8080/health", "Check http://[::1]:8080/ now."))
        assertTrue(!HostGuard.isNamedIn("http://[::1]/admin", "Check http://[::1]:8080/ now."))
    }
}

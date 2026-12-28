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
        "allows":["read","navigate","interact","submit"],"account":true,"expires":"2026-12-29T10:00:00Z"}"""
    )

    private val spendGrant = obj(
        """{"type":"grant","id":"g-2","task":"k-1","origins":["https://shop.example"],
        "allows":["read","navigate","interact","submit"],"account":true,
        "spend":{"max":"50.00","currency":"USD"},"expires":"2026-12-29T10:00:00Z"}"""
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

    private fun press(key: String, ref: String? = null) = obj(
        """{"type":"proposal","id":"p-9","observation":"o-1","action":"press","key":"$key"${ref?.let { ""","ref":"$it"""" } ?: ""}}"""
    )

    // Review of PR #7, finding 1: type then Enter sent a form with no grant to send.
    @Test
    fun enterInAFieldCountsAsSendingItsForm() {
        val guard = HostGuard()
        assertEquals("denied", guard.evaluate(press("Enter", "e0"), obs, actions).decision)
        // Nobody knows where the focus is, so Enter with no control named is a send too.
        assertEquals("denied", guard.evaluate(press("Enter"), obs, actions).decision)
        assertEquals("ready", guard.evaluate(press("Enter", "e0"), obs, actions, grant = submitGrant).decision)
        // A search box is free, as its button is.
        assertEquals("ready", guard.evaluate(press("Enter", "e0"), obs, actions, searchRefs = setOf("e0")).decision)
        // Keys that send nothing stay free.
        for (key in listOf("Tab", "Escape", "ArrowDown", "a")) {
            assertEquals("ready", guard.evaluate(press(key, "e0"), obs, actions).decision, key)
        }
    }

    // Finding 2: Enter or Space on a button presses it, so it is judged as that click.
    @Test
    fun aKeyOnAButtonIsJudgedAsAClickOnIt() {
        val guard = HostGuard()
        for (key in listOf("Enter", " ", "Space")) {
            assertEquals("needs_presence", guard.evaluate(press(key, "e6"), obs, actions, grant = submitGrant).decision, key)
            assertEquals("denied", guard.evaluate(press(key, "e4"), obs, actions).decision, key)
            assertEquals("unavailable", guard.evaluate(press(key, "e7"), obs, actions).decision, key)
        }
        assertEquals("ready", guard.evaluate(press("Enter", "e3"), obs, actions, searchRefs = setOf("e3")).decision)
        // The same inside a batch.
        val batch = obj("""{"type":"proposal","id":"p-8","observation":"o-1","action":"batch","steps":[
            {"action":"type","ref":"e0","text":"Sam"},{"action":"press","ref":"e6","key":"Enter"}]}""")
        assertEquals("needs_presence", guard.evaluate(batch, obs, actions, grant = submitGrant).decision)
    }

    // Finding 6: "fc" and "fd" at the start of a name are not an address inside the house.
    @Test
    fun onlyAddressesInsideTheHouseAreLocal() {
        val guard = HostGuard()
        fun go(url: String) = guard.evaluate(obj("""{"type":"proposal","id":"p-7","observation":"o-1","action":"navigate","url":"$url"}"""), obs, actions).decision
        for (url in listOf("https://fda.gov/", "https://fcbarcelona.com/", "https://fd.io/", "https://10.example.com/", "https://127.example.org/", "https://febreze.com/")) {
            assertEquals("ready", go(url), url)
        }
        for (url in listOf(
            "http://localhost/", "http://localhost./", "http://app.localhost:8080/", "http://printer.local/", "http://127.0.0.1:8080/", "http://10.0.0.5/",
            "http://192.168.1.1/", "http://172.16.0.1/", "http://169.254.169.254/", "http://0.0.0.0/", "http://[::1]/", "http://[::1]:8080/",
            "http://[fd00::1]/", "http://[fe80::1]/", "http://[::ffff:127.0.0.1]/", "http://2130706433/", "http://0x7f000001/", "http://user@127.0.0.1/",
        )) {
            assertEquals("denied", go(url), url)
        }
        assertEquals("ready", go("http://172.32.0.1/"))
    }
}

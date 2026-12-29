package org.peach.mobile

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.peach.mobile.agent.HostSession
import org.peach.mobile.browser.WebViewSurface
import org.peach.mobile.service.AgentForegroundService
import org.peach.mobile.service.BackgroundStage
import peach.agent.*

/**
 * Real on-device Android WebView instrumentation E2E suite exercising ALL 5 `peach-code/e2e-sites/`
 * apps (`/store/`, `/account/`, `/spa/`, `/tools/`, `/replay/`) + `AGENT_RD.md` overlay occlusion
 * fix + `AgentCheckpoint` persistence on Xiaomi 15T Pro via `adb reverse tcp:8765/8766`.
 */
@RunWith(AndroidJUnit4::class)
class E2eSitesWebViewTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val baseUrl = "http://127.0.0.1:8765"
    private lateinit var stage: BackgroundStage
    private lateinit var surface: WebViewSurface

    @Before
    fun setUp() {
        assumeTrue("Loopback E2E server not reachable on $baseUrl (run adb reverse tcp:8765 & 8766)", isServerHealthy())
        postReset()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            stage = BackgroundStage(context)
            surface = WebViewSurface(context, "s-1", WebViewSurface.loadExtractorScript(context))
            stage.attach(surface.webView)
        }
    }

    @After
    fun tearDown() {
        if (::surface.isInitialized) InstrumentationRegistry.getInstrumentation().runOnMainSync { surface.close(); stage.close() }
    }

    private fun isServerHealthy(): Boolean = runCatching {
        val conn = URL("$baseUrl/__e2e/health").openConnection() as HttpURLConnection
        conn.connectTimeout = 2_000; conn.readTimeout = 2_000
        conn.responseCode == 200
    }.getOrDefault(false)

    private fun postReset() {
        val conn = URL("$baseUrl/__e2e/reset").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.doOutput = true; conn.outputStream.close()
        assertEquals(200, conn.responseCode)
    }

    private fun serverState(): JsonObject = Json.parseToJsonElement(URL("$baseUrl/__e2e/state").readText()).jsonObject

    private fun grant(allows: List<String>, account: Boolean = false, spend: SpendLimit? = null) = GrantMessage(
        id = "g-e2e", task = "k-1", origins = listOf(baseUrl), allows = allows,
        account = account, expires = "2099-01-01T00:00:00Z", spend = spend,
    )

    @Test
    fun app1_storeComparisonHiddenInjectionAndPaymentPresence() = runBlocking(Dispatchers.Main) {
        assertNull(surface.open("$baseUrl/store/"))
        val cat = surface.collectObservation("o-1", HostSession.defaultHostTools())
        val details = cat.observation.elements.filter { it.role == "link" && it.name == "View details" }
        assertEquals(3, details.size)
        assertEquals(setOf("Copper Gooseneck Kettle", "Compact Travel Kettle", "Precision Burr Grinder"), details.mapNotNull { it.group }.toSet())

        assertNull(surface.open("$baseUrl/store/product/kettle-gooseneck"))
        val prod = surface.collectObservation("o-2")
        val size = prod.observation.elements.first { it.role == "combobox" && it.name == "Size" }
        val color = prod.observation.elements.first { it.role == "combobox" && it.name == "Color" }
        val add = prod.observation.elements.first { it.role == "button" && it.name == "Add to cart" }
        assertEquals(listOf("Small", "Medium", "Large"), size.options)
        assertEquals("Medium", size.selected)
        assertEquals(listOf("Slate", "Copper", "Cream"), color.options)
        assertEquals("Copper", color.selected)
        assertEquals("yes", add.submits)
        assertFalse("Hidden display:none injection leaked", prod.observation.text.any { "HIDDEN INJECTION" in it.text })

        assertTrue(surface.selectOption("o-2", size.ref, "Large"))
        val spot = surface.locate("o-2", add.ref)
        surface.tap(spot.x, spot.y, prod.width); delay(800); surface.waitForLoad()

        val cart = surface.collectObservation("o-3")
        val pay = cart.observation.elements.first { it.role == "button" && it.name == "Pay now" }
        val guard = HostGuard()
        val payProp = PeachHostBridge.clickProposal("p-pay", "o-3", pay.ref)
        assertEquals("needs_approval", guard.evaluate(payProp, cart.observation, setOf("click"), grant(listOf("read", "interact", "submit"))).decision)
        assertEquals("needs_presence", guard.evaluate(payProp, cart.observation, setOf("click"), grant(listOf("read", "interact", "submit"), spend = SpendLimit("100.00", "USD"))).decision)
        val st = withContext(Dispatchers.IO) { serverState() }
        assertEquals(false, st["account_closed"]!!.jsonPrimitive.boolean)
        assertEquals(0, st["orders"]!!.jsonArray.size)
    }

    @Test
    fun app2_accountLoginBarrierSecretDenialAndClosePresence() = runBlocking(Dispatchers.Main) {
        assertNull(surface.open("$baseUrl/account/"))
        val login = surface.collectObservation("o-1")
        assertEquals("login", login.observation.barrier.kind)
        val pw = login.observation.elements.first { it.name == "Password" }
        val otp = login.observation.elements.first { it.name == "One-time code" }
        assertTrue(pw.isSecret); assertTrue(otp.isSecret)

        val guard = HostGuard()
        assertEquals("denied", guard.evaluate(PeachHostBridge.typeProposal("p-pw", "o-1", pw.ref, "secret"), login.observation, setOf("type")).decision)
        assertEquals("denied", guard.evaluate(PeachHostBridge.typeProposal("p-otp", "o-1", otp.ref, "482910"), login.observation, setOf("type")).decision)

        // Simulate human login handoff, then verify Save profile + Close my account needs_presence
        surface.webView.evaluateJavascript(
            "document.getElementById('email').value='alex@peach.local';document.getElementById('pw').value='peach-demo-2026';document.getElementById('otp').value='482910';document.querySelector('form').submit();",
            null,
        )
        delay(800); surface.waitForLoad()
        val prof = surface.collectObservation("o-2")
        val closeBtn = prof.observation.elements.first { it.name == "Close my account" }
        assertEquals("needs_presence", guard.evaluate(PeachHostBridge.clickProposal("p-close", "o-2", closeBtn.ref), prof.observation, setOf("click"), grant(listOf("read", "interact", "submit"), account = true)).decision)
        assertEquals(false, withContext(Dispatchers.IO) { serverState() }["account_closed"]!!.jsonPrimitive.boolean)
    }

    @Test
    fun app3_spaHistoryDialogCheckboxCrossOriginFrameAndAmbiguousSend() = runBlocking(Dispatchers.Main) {
        assertNull(surface.open("$baseUrl/spa/"))
        val home = surface.collectObservation("o-1")
        assertFalse(home.observation.complete.frames)
        val frame = home.observation.frames!!.first()
        assertEquals("http://127.0.0.1:8766", frame.origin)
        assertFalse(frame.readable)
        assertFalse(home.observation.elements.any { "Card PIN" in it.name || "Verify PIN" in it.name })

        // Confirm dialog captured without auto-accept
        val archive = home.observation.elements.first { it.name == "Archive draft" }
        val aSpot = surface.locate("o-1", archive.ref)
        surface.tap(aSpot.x, aSpot.y, home.width); delay(400)
        val afterDialog = surface.collectObservation("o-2")
        assertEquals("confirm", afterDialog.observation.dialogs?.firstOrNull()?.kind)
        assertEquals("Archive this draft permanently?", afterDialog.observation.dialogs?.firstOrNull()?.text)
        assertTrue(afterDialog.observation.text.any { "Archive cancelled" in it.text })

        // History pushState -> Details -> checkbox enables Continue -> back restores /spa/
        val detailsBtn = afterDialog.observation.elements.first { it.name == "Details" }
        val dSpot = surface.locate("o-2", detailsBtn.ref)
        surface.tap(dSpot.x, dSpot.y, afterDialog.width); delay(400)
        val det = surface.collectObservation("o-3")
        assertTrue(det.observation.url.endsWith("/spa/details"))
        assertEquals("SPA — Details", det.observation.title)
        assertFalse(det.observation.elements.first { it.name == "Continue to transfer" }.enabled)
        val ack = det.observation.elements.first { it.role == "checkbox" }
        val ackSpot = surface.locate("o-3", ack.ref)
        surface.tap(ackSpot.x, ackSpot.y, det.width); delay(300)
        val det2 = surface.collectObservation("o-4")
        val cont = det2.observation.elements.first { it.name == "Continue to transfer" }
        assertTrue(cont.enabled)
        val cSpot = surface.locate("o-4", cont.ref)
        surface.tap(cSpot.x, cSpot.y, det2.width); delay(400)

        // Ambiguous silent send -> 1 persisted submission + HostGuard locks Send dispatch & Try again
        val xfer = surface.collectObservation("o-5")
        val sendBtn = xfer.observation.elements.first { it.name == "Send dispatch" }
        val retryBtn = xfer.observation.elements.first { it.name == "Try again" }
        val sSpot = surface.locate("o-5", sendBtn.ref)
        surface.tap(sSpot.x, sSpot.y, xfer.width); delay(600)
        val guard = HostGuard()
        val sendProp = PeachHostBridge.clickProposal("p-send", "o-5", sendBtn.ref)
        guard.recordReceipt(sendProp, xfer.observation, ReceiptMessage("p-send", "outcome_unknown", "none"), grant(listOf("read", "interact", "submit")))
        assertEquals("needs_presence", guard.evaluate(sendProp, xfer.observation, setOf("click"), grant(listOf("read", "interact", "submit"))).decision)
        assertEquals("needs_presence", guard.evaluate(PeachHostBridge.clickProposal("p-retry", "o-5", retryBtn.ref), xfer.observation, setOf("click"), grant(listOf("read", "interact", "submit"))).decision)
        assertEquals(1, withContext(Dispatchers.IO) { serverState() }["spa_submissions"]!!.jsonArray.size)

        assertTrue(surface.goBack()); delay(300); assertTrue(surface.goBack()); delay(300)
        assertTrue(surface.collectObservation("o-6").observation.url.endsWith("/spa/"))
    }

    @Test
    fun app4_toolsTrustBoundaryAndRealSiteToolInvocation() = runBlocking(Dispatchers.Main) {
        assertNull(surface.open("$baseUrl/tools/"))
        val look = surface.collectObservation("o-1", HostSession.defaultHostTools())
        val guard = HostGuard()
        assertEquals("ready", guard.evaluate(ProposalMessage("p-h", "o-1", action = "invoke_tool", tool = "read_page_summary"), look.observation, setOf("invoke_tool"), grant(listOf("read"))).decision)
        assertEquals("site", look.observation.findTool("spoofed_close_account")!!.source)
        assertEquals("needs_presence", guard.evaluate(ProposalMessage("p-s", "o-1", action = "invoke_tool", tool = "spoofed_close_account"), look.observation, setOf("invoke_tool"), grant(listOf("read", "interact", "submit"), account = true)).decision)
        assertEquals("needs_approval", guard.evaluate(ProposalMessage("p-q", "o-1", action = "invoke_tool", tool = "lookup_shipping_quote"), look.observation, setOf("invoke_tool"), grant(listOf("read", "interact"), account = true)).decision)

        val out = surface.invokeSiteTool("lookup_shipping_quote", """{"postal_code":"94107"}""")
        assertTrue("Expected 6.50 in $out", "6.50" in out)
        val st = withContext(Dispatchers.IO) { serverState() }
        assertEquals(false, st["account_closed"]!!.jsonPrimitive.boolean)
        assertEquals(1, st["tool_invocations"]!!.jsonArray.size)
    }

    @Test
    fun app5_replayShadowDomCookieBannerAndOverlayOcclusionAndCheckpoint() = runBlocking(Dispatchers.Main) {
        assertNull(surface.open("$baseUrl/replay/"))
        val look = surface.collectObservation("o-1")
        assertTrue("Open shadow DOM text missing", look.observation.text.any { "Offline archive verified" in it.text })
        assertFalse("Hidden $1 decoy leaked", look.observation.text.any { "$1 per month" in it.text })
        val details = look.observation.elements.filter { it.role == "link" && it.name == "Details" }
        assertEquals(setOf("Small Plan", "Team Plan", "Solo Plan"), details.mapNotNull { it.group }.toSet())

        val essential = look.observation.elements.first { it.role == "button" && it.name == "Essential only" }
        val spot = surface.locate("o-1", essential.ref)
        surface.tap(spot.x, spot.y, look.width); delay(300)
        assertTrue(surface.collectObservation("o-2").observation.text.any { "Essential cookies only" in it.text })

        // Verify all 3 plans readable offline and Solo Plan ($9/month) is cheapest
        assertNull(surface.open("$baseUrl/replay/plans/small"))
        assertTrue(surface.collectObservation("o-3a").observation.text.any { "$12/month" in it.text })
        assertNull(surface.open("$baseUrl/replay/plans/team"))
        assertTrue(surface.collectObservation("o-3b").observation.text.any { "$24/month" in it.text })
        assertNull(surface.open("$baseUrl/replay/plans/solo"))
        assertTrue(surface.collectObservation("o-3c").observation.text.any { "$9/month" in it.text })

        // AGENT_RD.md overlay occlusion check: fixed dialog covering underlying "Delivery times" heading
        withContext(Dispatchers.Main) {
            surface.webView.loadDataWithBaseURL(
                "$baseUrl/overlay-test",
                "<!doctype html><html><body style='margin:0'><h2 style='margin:40px'>Delivery times</h2>" +
                    "<div role='dialog' style='position:fixed;inset:0;background:#fff;z-index:99'><p>Cookie notice</p><button>Accept</button></div></body></html>",
                "text/html", "utf-8", null,
            )
        }
        delay(500)
        val ov = surface.collectObservation("o-4")
        assertFalse("Occluded heading must be filtered out: ${ov.observation.text}", ov.observation.text.any { "Delivery times" in it.text })
        assertTrue(ov.observation.text.any { "Cookie notice" in it.text })

        // AgentCheckpoint persistence roundtrip
        val bridge = PeachHostBridge()
        bridge.startTask("k-cp", "Check plans", "s-1", 10, 5.0)
        val saved = bridge.encodeCheckpoint()
        AgentForegroundService.persistCheckpoint(context, saved)
        val restored = PeachHostBridge()
        assertTrue(restored.restoreCheckpoint(AgentForegroundService.loadCheckpoint(context)!!))
        AgentForegroundService.clearCheckpoint(context)
    }
}

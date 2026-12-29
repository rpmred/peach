package org.peach.mobile

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.peach.mobile.model.ReplayModelAdapter
import org.peach.mobile.ui.MainActivity
import peach.agent.*

/**
 * Automated end-to-end Material 3 Compose UI test on Xiaomi 15T Pro verifying:
 * - Omnibox navigation, Back/Forward/Reload, working Tab Switcher (create/switch/close live WebView tabs)
 * - Mathematical WebView viewport dominance (>= 70% height AND >= 300px) in BOTH browser mode AND passive §8b follow bar mode
 * - Honest local-model status, persisted remote consent toggle, Agent Sheet, Take Over / Resume / Approve / Deny / Stop
 */
@RunWith(AndroidJUnit4::class)
class BrowserComposeUiTest {
    @get:Rule val composeRule = createEmptyComposeRule()
    private val baseUrl = "http://127.0.0.1:8765"
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        ctx.getSharedPreferences("peach_browser_prefs", 0).edit().clear().commit()
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("pm grant ${ctx.packageName} android.permission.POST_NOTIFICATIONS").close()
        assumeTrue("Loopback E2E server not reachable on $baseUrl", isHealthy())
        postReset()
        val intent = Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_URL, "$baseUrl/store/")
        scenario = ActivityScenario.launch(intent)
    }

    @After
    fun tearDown() { if (::scenario.isInitialized) scenario.close() }

    private fun isHealthy(): Boolean = runCatching {
        (URL("$baseUrl/__e2e/health").openConnection() as HttpURLConnection).apply { connectTimeout = 2_000; readTimeout = 2_000 }.responseCode == 200
    }.getOrDefault(false)

    private fun postReset() {
        (URL("$baseUrl/__e2e/reset").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; outputStream.close(); assertEquals(200, responseCode)
        }
    }

    private fun assertViewportDominance(label: String) {
        composeRule.waitForIdle()
        val root = composeRule.onNodeWithTag("browser_root").fetchSemanticsNode().boundsInRoot
        val web = composeRule.onNodeWithTag("webview_viewport").fetchSemanticsNode().boundsInRoot
        val ratio = web.height / root.height
        assertTrue("$label: WebView height ${web.height}px must be >= 300px", web.height >= 300f)
        assertTrue("$label: WebView height ratio $ratio (${web.height}/${root.height}) must be >= 0.70", ratio >= 0.70f)
    }

    private fun captureIfRequested(name: String) {
        val flag = InstrumentationRegistry.getArguments().getString("capture_screens")
        if (flag != "true") return
        composeRule.waitForIdle()
        val outDir = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "screenshots").apply { mkdirs() }
        var bmp: android.graphics.Bitmap? = null
        for (attempt in 1..6) {
            Thread.sleep(400)
            bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            if (bmp != null) break
        }
        assertNotNull("takeScreenshot() returned null for $name", bmp)
        File(outDir, "$name.png").outputStream().use { bmp!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        bmp!!.recycle()
    }

    @Test
    fun browserTabsViewportAgentSheetFollowBarAndGatesEndToEnd() {
        // 1. Browser mode: wait for /store/ load & mathematically assert >= 70% height and >= 300px
        composeRule.waitUntil(10_000) {
            var loaded = false
            scenario.onActivity { loaded = it.controller.activeTab?.url?.contains("/store/") == true && !it.controller.activeTab!!.loading }
            loaded
        }
        assertViewportDominance("Browser mode")
        captureIfRequested("android_browser")

        // 1b. Omnibox Go + Reload + Back + Forward real navigation verification
        composeRule.onNodeWithTag("btn_reload").performClick()
        composeRule.onNodeWithTag("omnibox_input").performTextReplacement("$baseUrl/account/")
        composeRule.onNodeWithTag("omnibox_input").performImeAction()
        composeRule.waitUntil(10_000) {
            var ok = false
            scenario.onActivity { ok = it.controller.activeTab?.url?.contains("/account/") == true && it.controller.activeTab?.canGoBack == true }
            ok
        }
        composeRule.onNodeWithTag("btn_back").performClick()
        composeRule.waitUntil(10_000) {
            var ok = false
            scenario.onActivity { ok = it.controller.activeTab?.url?.contains("/store/") == true && it.controller.activeTab?.canGoForward == true }
            ok
        }
        composeRule.onNodeWithTag("btn_forward").performClick()
        composeRule.waitUntil(10_000) {
            var ok = false; scenario.onActivity { ok = it.controller.activeTab?.url?.contains("/account/") == true }; ok
        }
        composeRule.onNodeWithTag("btn_back").performClick()
        composeRule.waitUntil(10_000) {
            var ok = false; scenario.onActivity { ok = it.controller.activeTab?.url?.contains("/store/") == true }; ok
        }

        // 2. Working Tab Switcher: create second real WebView tab, navigate to /replay/, switch back, close tab
        composeRule.onNodeWithTag("btn_tabs").performClick()
        composeRule.onNodeWithTag("tab_switcher_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_new_tab").performClick()
        composeRule.waitForIdle()
        var tabCount = 0; var tab2Id = ""
        scenario.onActivity { tabCount = it.controller.tabs.size; tab2Id = it.controller.activeTabId; it.controller.navigate("$baseUrl/replay/") }
        assertEquals(2, tabCount)
        composeRule.waitUntil(10_000) {
            var ok = false
            scenario.onActivity { ok = it.controller.activeTab?.url?.contains("/replay/") == true }
            ok
        }
        composeRule.onNodeWithTag("btn_tabs").performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("btn_close_$tab2Id").fetchSemanticsNodes().isNotEmpty() }
        captureIfRequested("android_tabs")
        composeRule.onNodeWithTag("btn_close_$tab2Id").performClick()
        composeRule.waitForIdle()
        scenario.onActivity { tabCount = it.controller.tabs.size }
        assertEquals(1, tabCount)
        // Dismiss tab switcher by tapping remaining tab
        var tab1Id = ""
        scenario.onActivity { tab1Id = it.controller.activeTabId }
        composeRule.onNodeWithTag("tab_item_$tab1Id").performClick()
        composeRule.waitForIdle()

        // 3. Agent Sheet: honest local model label + persisted remote consent switch
        composeRule.onNodeWithTag("btn_agent").performClick()
        composeRule.onNodeWithTag("agent_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("local_model_status").assertTextContains("No local model file installed", substring = true)
        composeRule.onNodeWithTag("switch_remote_consent").performClick()
        composeRule.waitForIdle()
        var consentSaved = false
        scenario.onActivity {
            consentSaved = it.controller.remoteConsentGranted &&
                it.getSharedPreferences("peach_browser_prefs", 0).getBoolean("remote_consent", false)
        }
        assertTrue("Remote consent switch must persist to SharedPreferences", consentSaved)
        captureIfRequested("android_agent_sheet")
        // Reset consent back to false & close sheet via back press
        composeRule.onNodeWithTag("switch_remote_consent").performClick()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        composeRule.waitForIdle()

        // 4. Passive §8b Follow Bar + Take Over / Resume + Viewport >= 70% & >= 300px
        val waitRouter = ModelRouter(RoutingPolicy.LocalOnly, local = LocalModelBackend(ReplayModelAdapter { """{"action":"wait","for":5000}""" }))
        scenario.onActivity { it.controller.startAgent("Browse store at $baseUrl/store/", routerOverride = waitRouter) }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("follow_bar").fetchSemanticsNodes().isNotEmpty() }
        assertViewportDominance("Passive §8b follow bar mode")

        composeRule.onNodeWithTag("btn_take_over").performClick()
        composeRule.waitForIdle()
        var holds = false
        scenario.onActivity { holds = it.controller.personHolds }
        assertTrue("Take Over must set personHolds = true", holds)
        composeRule.onNodeWithTag("btn_resume").assertIsDisplayed()
        captureIfRequested("android_takeover")
        composeRule.onNodeWithTag("btn_resume").performClick()
        composeRule.waitForIdle()
        scenario.onActivity { holds = it.controller.personHolds }
        assertFalse("Resume must clear personHolds", holds)
        composeRule.onNodeWithTag("btn_stop").performClick()
        composeRule.waitForIdle()

        // 5. Approval / Biometric Presence Prompt flow on /store/cart Pay now (needs_presence with spend grant)
        scenario.onActivity { it.controller.navigate("$baseUrl/store/product/kettle-gooseneck") }
        composeRule.waitUntil(10_000) {
            var ok = false
            scenario.onActivity { ok = it.controller.activeTab?.url?.contains("kettle-gooseneck") == true && !it.controller.activeTab!!.loading }
            ok
        }
        // Add item to cart and open /store/cart
        scenario.onActivity {
            it.controller.activeTab!!.surface.webView.evaluateJavascript("document.querySelector('form[action=\"/store/cart/add\"]').submit();", null)
        }
        composeRule.waitUntil(10_000) {
            var ok = false
            scenario.onActivity { ok = it.controller.activeTab?.url?.contains("/store/cart") == true && !it.controller.activeTab!!.loading }
            ok
        }
        val payRouter = ModelRouter(RoutingPolicy.LocalOnly, local = LocalModelBackend(ReplayModelAdapter { req ->
            val payRef = Regex("""(e\d+)\W+button "Pay now"""").find(req.messages.last().content)?.groupValues?.get(1) ?: "e0"
            """{"action":"click","ref":"$payRef"}"""
        }))
        val spendGrant = GrantMessage("g-pay", "k-1", listOf(baseUrl), listOf("read", "interact", "submit"), false, "2099-01-01T00:00:00Z", spend = SpendLimit("100.00", "USD"))
        scenario.onActivity { it.controller.startAgent("Pay for cart at $baseUrl/store/cart", grant = spendGrant, routerOverride = payRouter) }
        composeRule.waitUntil(10_000) {
            var ready = false
            scenario.onActivity { ready = it.controller.pendingAsk != null || it.controller.pendingGate != null }
            ready
        }
        var hasAsk = false
        scenario.onActivity { hasAsk = it.controller.pendingAsk != null }
        if (hasAsk) {
            composeRule.onNodeWithTag("btn_agent").performClick()
            composeRule.onNodeWithTag("btn_reply_yes").performClick()
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        }
        composeRule.waitUntil(10_000) { composeRule.onAllNodesWithTag("btn_approve").fetchSemanticsNodes().isNotEmpty() }
        assertViewportDominance("Biometric presence gate follow bar mode")
        captureIfRequested("android_approval_gate")
        composeRule.onNodeWithTag("btn_deny").performClick()
        composeRule.waitForIdle()
        // Verify real backend state: 0 orders created when denied
        val orders = URL("$baseUrl/__e2e/state").readText()
        assertTrue("Denied Pay now must leave orders empty: $orders", "\"orders\": []" in orders || "\"orders\":[]" in orders)
    }
}

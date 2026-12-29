package peach.smoke

import android.app.Application
import peach.agent.AgentPhase
import peach.agent.HostCapabilities
import peach.agent.PageContext
import peach.agent.PeachHostBridge
import peach.agent.ProposalMessage

class Consumer : Application() {
    override fun onCreate() {
        super.onCreate()
        // 1. Legacy v1 PageContext revocation smoke
        val page = PageContext()
        check(page.observe("""{"version":1,"id":"a","kind":"live","headings":[{"ref":"h","text":"Heading"}],"capabilities":["scrollToHeading"]}"""))
        check(page.checkHeading("a", "h") == "ready")
        page.invalidate()
        check(page.checkHeading("a", "h") == "stale")

        // 2. Frozen v2.1 PeachHostBridge + HostGuard + Checkpoint smoke
        val bridge = PeachHostBridge(6000, false)
        bridge.configureHost(
            HostCapabilities(
                host = "android-smoke",
                actions = listOf("click", "type", "select", "scroll", "back", "wait", "press", "batch"),
                background = true, handoff = "live", get = true, parallelGet = 4, scan = "none",
                picture = false, adaptation = false, presence = "biometric", passkeys = false,
                helper = false, status = true, follow = true,
            ),
        )
        bridge.applyGrant(
            PeachHostBridge.grant(
                "g-1", "k-1", listOf("https://shop.example"), listOf("read", "navigate", "interact", "submit"),
                account = true, expires = "2099-01-01T00:00:00Z", spendMax = "50.00", spendCurrency = "USD",
            ),
        )
        val started = bridge.startTask("k-1", "Check http://127.0.0.1:8080/store/ and buy kettle", "s-1", 10, 5.0)
        check(started.first().observe?.surface == "s-1")
        check(bridge.phase == AgentPhase.OBSERVING)
        check(bridge.isLocalOriginNamedIn("http://127.0.0.1:8080/store/cart"))
        check(!bridge.isLocalOriginNamedIn("http://127.0.0.1:80/admin"))

        val obs = PeachHostBridge.observation(
            id = "o-1", surface = "s-1", url = "https://shop.example/checkout", title = "Checkout",
            load = "settled", barrierKind = "none",
            text = listOf(PeachHostBridge.textItem("t0", "paragraph", "Price: 29.00 USD")),
            elements = listOf(
                PeachHostBridge.element("e0", "textbox", "Password", enabled = true, submits = null, secret = true, filled = false, group = null),
                PeachHostBridge.element("e1", "button", "Pay now", enabled = true, submits = "yes", secret = false, filled = false, group = null),
            ),
            complete = true,
        )
        check(bridge.submitObservation(obs).first().askModel != null)
        check(bridge.currentModelRequest()?.messages?.first()?.cacheable == true)
        check(bridge.guardProposal(ProposalMessage("p-s", "o-1", action = "type", ref = "e0", text = "pw"), emptySet(), false).decision == "denied")
        check(bridge.guardProposal(PeachHostBridge.typeProposal("p-s2", "o-1", "e0", "pw"), emptySet(), false).decision == "denied")
        val prop = bridge.submitModelAnswer("o-1", """{"action":"click","ref":"e1"}""").first().proposal!!
        check(bridge.guardProposal(prop, emptySet(), false).decision == "needs_presence")

        val checkpoint = bridge.encodeCheckpoint()
        val restored = PeachHostBridge()
        check(restored.restoreCheckpoint(checkpoint))
        check(restored.phase == AgentPhase.EXECUTING)
    }
}
